package com.priyanshu.sevya

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.AlarmClock
import com.priyanshu.sevya.intelligence.ActionText
import com.priyanshu.sevya.intelligence.PhoneNumbers
import com.priyanshu.sevya.intelligence.VolumeAction
import kotlin.math.roundToInt

/**
 * Everyday phone actions: timer, alarm, torch, volume and WhatsApp. Every function returns the sentence
 * SÉVYA should say; it never speaks by itself so the caller decides how to show the result.
 */
class PhoneActions(private val activity: Activity) {
    private val camera = activity.getSystemService(CameraManager::class.java)
    private val audio = activity.getSystemService(AudioManager::class.java)
    private var torchOn = false

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId == torchId) torchOn = enabled
        }
    }
    private val torchId: String? by lazy { findTorchId() }

    init {
        try { camera?.registerTorchCallback(torchCallback, Handler(Looper.getMainLooper())) } catch (_: Exception) {}
    }

    fun close() {
        try { camera?.unregisterTorchCallback(torchCallback) } catch (_: Exception) {}
    }

    fun timer(seconds: Int, label: String): String {
        val note = label.ifBlank { "SÉVYA timer" }
        val intent = Intent(AlarmClock.ACTION_SET_TIMER)
            .putExtra(AlarmClock.EXTRA_LENGTH, seconds.coerceIn(1, 86400))
            .putExtra(AlarmClock.EXTRA_MESSAGE, note)
            .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
        return try {
            activity.startActivity(intent)
            "Theek hai, " + ActionText.duration(seconds) + " ka timer laga diya" + if (label.isBlank()) "." else ": $label."
        } catch (_: Exception) {
            "Is phone ka clock app timer set nahi kar paaya."
        }
    }

    fun alarm(hour: Int, minute: Int, label: String): String {
        val note = label.ifBlank { "SÉVYA alarm" }
        val intent = Intent(AlarmClock.ACTION_SET_ALARM)
            .putExtra(AlarmClock.EXTRA_HOUR, hour)
            .putExtra(AlarmClock.EXTRA_MINUTES, minute)
            .putExtra(AlarmClock.EXTRA_MESSAGE, note)
            .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
        return try {
            activity.startActivity(intent)
            "Alarm " + ActionText.clock(hour, minute) + " ke liye set kar diya" + if (label.isBlank()) "." else ": $label."
        } catch (_: Exception) {
            "Is phone ka clock app alarm set nahi kar paaya."
        }
    }

    /** [on] = null flips the torch. */
    fun torch(on: Boolean?): String {
        val id = torchId ?: return "Is phone mein torch nahi mili."
        val target = on ?: !torchOn
        return try {
            camera?.setTorchMode(id, target)
            torchOn = target
            if (target) "Torch chalu kar di." else "Torch band kar di."
        } catch (_: CameraAccessException) {
            "Torch abhi use nahi ho paayi. Camera kisi aur app mein khula ho sakta hai."
        } catch (_: IllegalArgumentException) {
            "Torch abhi use nahi ho paayi."
        }
    }

    fun volume(action: VolumeAction, percent: Int): String {
        val stream = AudioManager.STREAM_MUSIC
        val max = audio?.getStreamMaxVolume(stream) ?: 0
        if (audio == null || max <= 0) return "Is phone ka volume badal nahi paaya."
        try {
            when (action) {
                VolumeAction.UP -> audio.adjustStreamVolume(stream, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                VolumeAction.DOWN -> audio.adjustStreamVolume(stream, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                VolumeAction.MUTE -> audio.setStreamVolume(stream, 0, AudioManager.FLAG_SHOW_UI)
                VolumeAction.MAX -> audio.setStreamVolume(stream, max, AudioManager.FLAG_SHOW_UI)
                VolumeAction.SET -> audio.setStreamVolume(stream, (percent.coerceIn(0, 100) * max / 100f).roundToInt(), AudioManager.FLAG_SHOW_UI)
            }
        } catch (_: SecurityException) {
            return "Volume badalne ki permission nahi mili. Do Not Disturb band karke dekhiye."
        }
        val now = audio.getStreamVolume(stream) * 100 / max
        return if (action == VolumeAction.MUTE) "Volume mute kar diya." else "Volume ab $now% hai."
    }

    /** Opens the chat with [message] already typed; the user still has to press send. */
    fun whatsApp(name: String, number: String, message: String): String {
        val digits = PhoneNumbers.forWhatsApp(number) ?: return "$name ka number WhatsApp ke liye sahi nahi lag raha."
        val uri = Uri.parse(PhoneNumbers.whatsAppUrl(digits, message))
        for (pkg in listOf("com.whatsapp", "com.whatsapp.w4b")) {
            try {
                activity.startActivity(Intent(Intent.ACTION_VIEW, uri).setPackage(pkg))
                return if (message.isBlank()) "WhatsApp mein $name ka chat khol diya."
                else "WhatsApp mein $name ka chat khol diya, message likha hua hai. Bas send dabaiye."
            } catch (_: ActivityNotFoundException) {
                // try the next WhatsApp package
            }
        }
        return "Is phone mein WhatsApp install nahi mila."
    }

    private fun findTorchId(): String? {
        val manager = camera ?: return null
        return try {
            val withFlash = manager.cameraIdList.filter {
                manager.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            withFlash.firstOrNull {
                manager.getCameraCharacteristics(it).get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
            } ?: withFlash.firstOrNull()
        } catch (_: Exception) { null }
    }
}
