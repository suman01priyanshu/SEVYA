package com.priyanshu.sevya.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

object Neon {
    val bgTop = Color(0xFF02050F)
    val bgMid = Color(0xFF071536)
    val bgBottom = Color(0xFF020611)
    val cyan = Color(0xFF3DE3FF)
    val blue = Color(0xFF3A86FF)
    val purple = Color(0xFFB04DFF)
    val green = Color(0xFF39E58C)
    val red = Color(0xFFFF4D6A)
    val card = Color(0xE6081631)
    val bubbleUser = Color(0xFF0E2A5C)
    val text = Color(0xFFEAF6FF)
    val muted = Color(0xFF8CA5BC)
    val dark = Color(0xFF03111D)
}

/** A soft coloured halo just outside the edge of a rounded shape. */
fun Modifier.glow(color: Color = Neon.cyan, radius: Dp = 20.dp, strength: Float = 1f): Modifier =
    this.drawBehind {
        val r = radius.toPx()
        for (i in 1..4) {
            val grow = i * 2.dp.toPx()
            drawRoundRect(
                color = color.copy(alpha = (0.12f * strength / i).coerceIn(0f, 1f)),
                topLeft = Offset(-grow, -grow),
                size = Size(size.width + grow * 2, size.height + grow * 2),
                cornerRadius = CornerRadius(r + grow),
                style = Stroke(width = 2.dp.toPx())
            )
        }
    }

/** A dark translucent panel with a glowing gradient outline. */
fun Modifier.neon(
    color: Color = Neon.cyan,
    radius: Dp = 20.dp,
    fill: Color = Neon.card,
    strength: Float = 1f
): Modifier = this
    .glow(color, radius, strength)
    .clip(RoundedCornerShape(radius))
    .background(fill)
    .border(
        1.dp,
        Brush.linearGradient(listOf(color.copy(alpha = 0.95f), color.copy(alpha = 0.35f))),
        RoundedCornerShape(radius)
    )
