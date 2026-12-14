package com.priyanshu.starshipkeyboard

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.inputmethodservice.InputMethodService
import android.view.MotionEvent
import android.view.View
import kotlin.math.min

class StarshipKeyboardView(
    context: Context,
    private val ime: InputMethodService
) : View(context) {

    private val density = resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var shifted = true
    private var symbols = false
    private var pressed = ""
    private val cyan = Color.rgb(47, 215, 255)
    private val blue = Color.rgb(35, 115, 255)
    private val purple = Color.rgb(155, 95, 255)
    private val white = Color.rgb(235, 248, 255)

    private data class Key(val label: String, val value: String, val weight: Float = 1f, val kind: String = "normal")
    private data class KeyBox(val key: Key, val rect: RectF)

    private val keyBoxes = mutableListOf<KeyBox>()
    private val rows: List<List<Key>>
        get() = if (!symbols) listOf(
            "qwertyuiop".map { Key(if (shifted) it.uppercase() else it.toString(), it.toString()) },
            "asdfghjkl".map { Key(if (shifted) it.uppercase() else it.toString(), it.toString()) },
            listOf(Key("⇧", "shift", 1.35f, "function")) +
                "zxcvbnm".map { Key(if (shifted) it.uppercase() else it.toString(), it.toString()) } +
                listOf(Key("⌫", "delete", 1.35f, "function")),
            listOf(
                Key("?123", "symbols", 1.35f, "function"),
                Key("☺", "emoji", 0.9f, "function"),
                Key(",", ",", 0.7f),
                Key("EN", "space", 3.8f, "space"),
                Key(".", ".", 0.7f),
                Key("↵", "enter", 1.35f, "function")
            )
        ) else listOf(
            "1234567890".map { Key(it.toString(), it.toString()) },
            listOf("@" ,"#", "$", "%", "&", "-", "+", "(", ")").map { Key(it, it) },
            listOf(Key("ABC", "letters", 1.35f, "function")) +
                listOf("*", "\"", "'", ":", ";", "!", "?", "/").map { Key(it, it) } +
                listOf(Key("⌫", "delete", 1.35f, "function")),
            listOf(
                Key("ABC", "letters", 1.35f, "function"),
                Key("☺", "emoji", 0.9f, "function"),
                Key(",", ",", 0.7f),
                Key("EN", "space", 3.8f, "space"),
                Key(".", ".", 0.7f),
                Key("↵", "enter", 1.35f, "function")
            )
        )

    init {
        isFocusable = true
        isFocusableInTouchMode = true
        setBackgroundColor(Color.TRANSPARENT)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val h = (306 * density).toInt()
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), h)
    }

    private fun d(v: Float) = v * density

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        p.shader = LinearGradient(0f, 0f, w, h, intArrayOf(Color.rgb(3, 9, 22), Color.rgb(5, 19, 39), Color.rgb(7, 8, 24)), null, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, p)
        p.shader = null
        drawCircuitFrame(canvas, w, h)
        drawPlanet(canvas, w)
        drawToolbar(canvas, w)
        drawKeys(canvas, w)
    }

    private fun drawCircuitFrame(c: Canvas, w: Float, h: Float) {
        p.style = Paint.Style.STROKE
        p.strokeWidth = d(1.2f)
        p.color = cyan
        c.drawRoundRect(RectF(d(5f), d(4f), w - d(5f), h - d(4f)), d(16f), d(16f), p)
        p.color = Color.argb(75, 60, 170, 255)
        p.strokeWidth = d(4f)
        c.drawRoundRect(RectF(d(10f), d(9f), w - d(10f), h - d(9f)), d(14f), d(14f), p)
        p.style = Paint.Style.FILL
        p.color = Color.argb(35, 55, 210, 255)
        c.drawRect(0f, d(94f), w, d(96f), p)
    }

    private fun drawPlanet(c: Canvas, w: Float) {
        val cx = w / 2f
        val cy = d(42f)
        val r = d(26f)
        p.style = Paint.Style.FILL
        p.shader = RadialGradient(cx - r * .28f, cy - r * .35f, r * 1.5f,
            intArrayOf(Color.rgb(225, 250, 255), Color.rgb(45, 165, 255), Color.rgb(30, 55, 150), Color.rgb(4, 13, 36)),
            floatArrayOf(0f, .32f, .72f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy, r, p)
        p.shader = null
        p.style = Paint.Style.STROKE
        p.strokeWidth = d(2.2f)
        p.color = cyan
        c.save()
        c.rotate(-17f, cx, cy)
        c.drawOval(RectF(cx - r * 1.8f, cy - r * .48f, cx + r * 1.8f, cy + r * .48f), p)
        p.color = purple
        p.strokeWidth = d(1f)
        c.drawOval(RectF(cx - r * 2.05f, cy - r * .58f, cx + r * 2.05f, cy + r * .58f), p)
        c.restore()
        p.style = Paint.Style.FILL
        p.color = Color.argb(160, 80, 225, 255)
        c.drawCircle(cx - r * .5f, cy - r * .55f, d(2f), p)
        c.drawCircle(cx + r * .65f, cy + r * .25f, d(1.5f), p)
        p.color = Color.argb(90, 65, 175, 255)
        c.drawRoundRect(RectF(cx - d(65f), d(76f), cx + d(65f), d(81f)), d(5f), d(5f), p)
    }

    private fun drawToolbar(c: Canvas, w: Float) {
        val labels = listOf("⌘", "☺", "GIF", "▤", "✧", "⚙", "◉")
        val gap = d(5f)
        val total = w - d(18f)
        val cell = (total - gap * (labels.size - 1)) / labels.size
        labels.forEachIndexed { i, label ->
            val left = d(9f) + i * (cell + gap)
            val rect = RectF(left, d(84f), left + cell, d(111f))
            p.style = Paint.Style.FILL
            p.color = Color.argb(210, 5, 19, 38)
            c.drawRoundRect(rect, d(8f), d(8f), p)
            p.style = Paint.Style.STROKE
            p.strokeWidth = d(1f)
            p.color = Color.argb(210, 45, 190, 255)
            c.drawRoundRect(rect, d(8f), d(8f), p)
            p.style = Paint.Style.FILL
            p.color = white
            p.textAlign = Paint.Align.CENTER
            p.textSize = d(if (label == "GIF") 11f else 17f)
            c.drawText(label, rect.centerX(), rect.centerY() + d(6f), p)
        }
    }

    private fun drawKeys(c: Canvas, w: Float) {
        keyBoxes.clear()
        val rowTop = d(118f)
        val rowGap = d(7f)
        val keyHeight = d(39f)
        rows.forEachIndexed { rowIndex, row ->
            val totalWeight = row.sumOf { it.weight.toDouble() }.toFloat()
            val side = d(if (rowIndex == 1) 20f else 8f)
            val gap = d(4f)
            val available = w - side * 2 - gap * (row.size - 1)
            var x = side
            val y = rowTop + rowIndex * (keyHeight + rowGap)
            row.forEach { key ->
                val kw = available * key.weight / totalWeight
                val rect = RectF(x, y, x + kw, y + keyHeight)
                keyBoxes.add(KeyBox(key, rect))
                drawKey(c, key, rect)
                x += kw + gap
            }
        }
    }

    private fun drawKey(c: Canvas, key: Key, rect: RectF) {
        val active = pressed == key.value
        p.style = Paint.Style.FILL
        p.shader = LinearGradient(rect.left, rect.top, rect.right, rect.bottom,
            intArrayOf(if (active) Color.rgb(24, 90, 135) else Color.rgb(16, 38, 62), Color.rgb(3, 12, 27)), null, Shader.TileMode.CLAMP)
        c.drawRoundRect(rect, d(8f), d(8f), p)
        p.shader = null
        p.style = Paint.Style.STROKE
        p.strokeWidth = d(if (active) 2.2f else 1.1f)
        p.color = if (active) Color.WHITE else cyan
        c.drawRoundRect(RectF(rect.left + d(1f), rect.top + d(1f), rect.right - d(1f), rect.bottom - d(1f)), d(8f), d(8f), p)
        p.color = Color.argb(65, 65, 180, 255)
        p.strokeWidth = d(3f)
        c.drawRoundRect(RectF(rect.left + d(3f), rect.top + d(3f), rect.right - d(3f), rect.bottom - d(3f)), d(7f), d(7f), p)
        p.style = Paint.Style.FILL
        p.color = if (key.kind == "space") Color.rgb(165, 225, 255) else white
        p.textAlign = Paint.Align.CENTER
        p.textSize = d(when {
            key.value == "space" -> 12f
            key.label.length > 3 -> 10f
            key.label.length > 1 -> 13f
            else -> 20f
        })
        c.drawText(key.label, rect.centerX(), rect.centerY() + d(6f), p)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                pressed = keyBoxes.firstOrNull { it.rect.contains(event.x, event.y) }?.key?.value.orEmpty()
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP -> {
                val key = keyBoxes.firstOrNull { it.rect.contains(event.x, event.y) }?.key
                pressed = ""
                if (key != null) handleKey(key.value)
                invalidate()
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                pressed = ""
                invalidate()
                return true
        }
        }
        return true
    }

    private fun handleKey(value: String) {
        val ic = ime.currentInputConnection ?: return
        when (value) {
            "shift" -> shifted = !shifted
            "delete" -> ic.deleteSurroundingText(1, 0)
            "space" -> { ic.commitText(" ", 1); shifted = false }
            "enter" -> {
                if (!ime.sendDefaultEditorAction(true)) ic.commitText("\n", 1)
            }
            "symbols" -> symbols = true
            "letters" -> symbols = false
            "emoji" -> ic.commitText("😊", 1)
            else -> {
                ic.commitText(value, 1)
                shifted = false
            }
        }
    }
}
