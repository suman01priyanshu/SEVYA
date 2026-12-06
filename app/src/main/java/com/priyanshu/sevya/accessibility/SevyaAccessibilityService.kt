package com.priyanshu.sevya.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Intent
import android.os.Bundle
import android.graphics.Bitmap
import android.os.Build
import android.view.Display
import com.google.mlkit.vision.common.InputImage
import com.priyanshu.sevya.ocr.MultiScriptOcr
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.priyanshu.sevya.agent.Action

/**
 * User-enabled accessibility bridge. It only performs explicitly requested,
 * allow-listed UI operations. It never sends messages or confirms purchases.
 */
class SevyaAccessibilityService : AccessibilityService() {
    override fun onServiceConnected() {
        serviceInfo = serviceInfo.apply {
            eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            flags = AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS or
                AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
            notificationTimeout = 100
        }
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) { /* screen is read on demand */ }
    override fun onInterrupt() { }
    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    fun readVisibleText(): String {
        val root = rootInActiveWindow ?: return "Screen content is unavailable."
        val lines = mutableListOf<String>()
        collectText(root, lines, 0)
        return lines.distinct().take(100).joinToString("\n").take(6000)
            .ifBlank { "No readable text on this screen." }
    }

    private fun collectText(node: AccessibilityNodeInfo, out: MutableList<String>, depth: Int) {
        if (depth > 20 || out.size >= 150) return
        val text = node.text?.toString()?.trim().orEmpty()
        val description = node.contentDescription?.toString()?.trim().orEmpty()
        if (text.isNotBlank()) out.add(text)
        if (description.isNotBlank() && description != text) out.add(description)
        for (i in 0 until node.childCount) node.getChild(i)?.let { child ->
            collectText(child, out, depth + 1)
            child.recycle()
        }
    }


    /** Takes a one-shot user-requested screenshot and runs on-device ML Kit OCR. */
    fun captureScreenText(onResult: (String) -> Unit) {
        if (Build.VERSION.SDK_INT < 30) {
            onResult("Screen OCR requires Android 11 or newer. Use Accessibility screen reading instead.")
            return
        }
        takeScreenshot(Display.DEFAULT_DISPLAY, mainExecutor, object : TakeScreenshotCallback {
            override fun onSuccess(result: ScreenshotResult) {
                // Copy the hardware screenshot into owned ARGB pixels before
                // closing the HardwareBuffer; ML Kit needs a stable image source.
                val bitmap = try {
                    Bitmap.wrapHardwareBuffer(result.hardwareBuffer, result.colorSpace)
                        ?.copy(Bitmap.Config.ARGB_8888, false)
                } catch (_: Exception) { null }
                result.hardwareBuffer.close()
                if (bitmap == null) {
                    onResult("Screenshot image could not be prepared.")
                    return
                }
                MultiScriptOcr.process(InputImage.fromBitmap(bitmap, 0), { text ->
                    onResult(text.trim().ifBlank { "No readable text found on this screen." }.take(6000))
                    bitmap.recycle()
                }, {
                    onResult("Screen OCR failed. Try again.")
                    bitmap.recycle()
                })
            }

            override fun onFailure(errorCode: Int) {
                onResult("Screen capture was denied or unavailable (code $errorCode).")
            }
        })
    }

    fun execute(action: Action): String {
        return when (action.action) {
            Action.OPEN_APP -> openApp(action.packageName)
            Action.TAP -> clickText(action.text ?: action.label ?: action.value.orEmpty())
            Action.TYPE, Action.CLEAR_TYPE -> typeIntoFocusedField(
                if (action.action == Action.CLEAR_TYPE) "" else action.text ?: action.value.orEmpty()
            )
            Action.SCROLL -> scroll(action.direction ?: "down")
            Action.PRESS_BACK -> if (performGlobalAction(GLOBAL_ACTION_BACK)) "Back pressed." else "Back action failed."
            Action.PRESS_HOME -> if (performGlobalAction(GLOBAL_ACTION_HOME)) "Home opened." else "Home action failed."
            Action.READ_SCREEN -> readVisibleText()
            else -> "This action is not enabled yet: ${action.action}"
        }
    }

    private fun openApp(packageName: String?): String {
        if (packageName.isNullOrBlank()) return "App package is missing."
        val launch = packageManager.getLaunchIntentForPackage(packageName)
            ?: return "That app is not installed or cannot be opened."
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(launch)
        return "Opened app."
    }

    private fun clickText(query: String): String {
        if (query.isBlank()) return "Button or label text is missing."
        val root = rootInActiveWindow ?: return "No active app screen."
        val matches = root.findAccessibilityNodeInfosByText(query)
        val target = matches.firstOrNull { it.isClickable && it.isEnabled }
            ?: matches.firstOrNull { it.isEnabled }
        val clicked = target?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
        matches.forEach { it.recycle() }
        root.recycle()
        return if (clicked) "Tapped matching screen item." else "Could not find a tappable item named $query."
    }

    private fun typeIntoFocusedField(value: String): String {
        val root = rootInActiveWindow ?: return "No active app screen."
        val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        val args = Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, value) }
        val ok = focused?.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args) == true
        focused?.recycle()
        root.recycle()
        return if (ok) "Text entered." else "No editable field is focused."
    }

    private fun scroll(direction: String): String {
        val root = rootInActiveWindow ?: return "No active app screen."
        val forward = direction.lowercase() !in setOf("up", "left", "backward")
        val nodes = mutableListOf<AccessibilityNodeInfo>()
        fun findScrollable(n: AccessibilityNodeInfo, depth: Int) {
            if (depth > 15) return
            if (n.isScrollable) nodes.add(AccessibilityNodeInfo.obtain(n))
            for (i in 0 until n.childCount) n.getChild(i)?.let { child ->
                try { findScrollable(child, depth + 1) } finally { child.recycle() }
            }
        }
        findScrollable(root, 0)
        val target = nodes.firstOrNull()
        val ok = target?.performAction(if (forward) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD) == true
        nodes.forEach { it.recycle() }
        root.recycle()
        return if (ok) "Screen scrolled." else "No scrollable area found."
    }

    companion object {
        @Volatile private var instance: SevyaAccessibilityService? = null
        fun isEnabled(): Boolean = instance != null
        fun current(): SevyaAccessibilityService? = instance
    }
}
