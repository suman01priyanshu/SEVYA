package com.priyanshu.sevya

import android.content.Context
import android.graphics.*
import android.view.View
import kotlin.math.min

/** Lightweight cyan holographic portrait rendered natively; no remote image or tracking. */
class HologramAvatarView(context: Context) : View(context) {
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(100, 226, 255); textAlign = Paint.Align.CENTER; textSize = 10f; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD) }

    init { setLayerType(LAYER_TYPE_SOFTWARE, null) }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height * .46f
        val unit = min(width, height) / 270f
        canvas.save()
        canvas.scale(unit, unit, cx, cy)
        val r = 104f
        fill.shader = RadialGradient(cx, cy, r * 1.3f,
            intArrayOf(0x4435DFFF, 0x1635DFFF, 0x0035DFFF.toInt()), null, Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, r * 1.3f, fill)
        fill.shader = null
        line.color = 0x6635DFFF
        line.strokeWidth = 1.2f
        canvas.drawCircle(cx, cy, r, line)
        line.color = 0xAA35DFFF.toInt()
        canvas.drawArc(cx-r+7, cy-r+7, cx+r-7, cy+r-7, 205f, 130f, false, line)
        canvas.drawArc(cx-r+7, cy-r+7, cx+r-7, cy+r-7, 25f, 130f, false, line)
        for (i in 0..5) {
            val rr = 68f + i * 7f
            line.color = 0x1835DFFF
            canvas.drawCircle(cx, cy, rr, line)
        }

        // Female head and shoulders in luminous wireframe style.
        val head = RectF(cx-39, cy-73, cx+39, cy+31)
        fill.color = 0x1835DFFF
        canvas.drawOval(head, fill)
        line.color = 0xDD72E9FF.toInt()
        line.strokeWidth = 2.0f
        line.setShadowLayer(10f, 0f, 0f, 0xAA24CFFF.toInt())
        canvas.drawOval(head, line)
        line.clearShadowLayer()

        val hair = Path().apply {
            moveTo(cx-39, cy-30); cubicTo(cx-54, cy-78, cx-21, cy-103, cx+8, cy-96)
            cubicTo(cx+52, cy-90, cx+52, cy-46, cx+39, cy-16)
            cubicTo(cx+33, cy+2, cx+39, cy+30, cx+51, cy+42)
        }
        line.color = 0xFF55DFFF.toInt(); line.strokeWidth = 3f
        line.setShadowLayer(12f, 0f, 0f, 0xAA20CFFF.toInt())
        canvas.drawPath(hair, line)
        line.clearShadowLayer()
        val hairLeft = Path().apply {
            moveTo(cx-39, cy-27); cubicTo(cx-49, cy+7, cx-48, cy+26, cx-54, cy+41)
        }
        canvas.drawPath(hairLeft, line)

        val neck = Path().apply {
            moveTo(cx-17, cy+21); lineTo(cx-17, cy+48)
            cubicTo(cx-47, cy+52, cx-68, cy+69, cx-75, cy+91)
            moveTo(cx+17, cy+21); lineTo(cx+17, cy+48)
            cubicTo(cx+47, cy+52, cx+68, cy+69, cx+75, cy+91)
        }
        line.color = 0xFF62E5FF.toInt(); line.strokeWidth = 2.5f
        canvas.drawPath(neck, line)
        val shoulders = Path().apply {
            moveTo(cx-75, cy+91); cubicTo(cx-69, cy+55, cx-39, cy+49, cx-17, cy+48)
            cubicTo(cx-4, cy+63, cx+4, cy+63, cx+17, cy+48)
            cubicTo(cx+39, cy+49, cx+69, cy+55, cx+75, cy+91)
        }
        line.strokeWidth = 2.8f
        line.setShadowLayer(12f, 0f, 0f, 0xAA20CFFF.toInt())
        canvas.drawPath(shoulders, line)
        line.clearShadowLayer()

        line.color = 0x8877EFFF.toInt(); line.strokeWidth = 1.1f
        canvas.drawArc(cx-23, cy-19, cx-7, cy-10, 190f, 150f, false, line)
        canvas.drawArc(cx+7, cy-19, cx+23, cy-10, 200f, 150f, false, line)
        canvas.drawLine(cx, cy-8, cx+2, cy+8, line)
        canvas.drawArc(cx-12, cy+7, cx+12, cy+23, 15f, 150f, false, line)

        line.color = 0x5535DFFF
        for (i in 0..10) {
            val y = cy - 84 + i * 16f
            canvas.drawLine(cx-92, y, cx+92, y, line)
        }
        text.textSize = 9f
        canvas.drawText("SÉVYA  •  AI CORE", cx, cy+122, text)
        canvas.restore()
    }
}
