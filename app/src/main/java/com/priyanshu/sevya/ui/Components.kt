package com.priyanshu.sevya.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/** Text with the neon look: explicit colour (no theme dependence), optional glow. */
@Composable
fun Txt(
    text: String,
    size: Float,
    modifier: Modifier = Modifier,
    color: Color = Neon.text,
    bold: Boolean = false,
    glow: Color? = null,
    maxLines: Int = Int.MAX_VALUE,
    align: TextAlign? = null,
    spacing: Float = 0f,
    lineHeight: Float = 0f
) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        fontSize = size.sp,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        letterSpacing = spacing.sp,
        lineHeight = if (lineHeight > 0f) lineHeight.sp else TextUnit.Unspecified,
        textAlign = align,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        style = if (glow != null) {
            TextStyle(shadow = Shadow(glow.copy(alpha = 0.85f), Offset.Zero, 16f))
        } else {
            TextStyle.Default
        }
    )
}

/** Deep-blue night background with a faint glow and a few stars. */
@Composable
fun NeonBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Neon.bgTop, Neon.bgMid, Neon.bgBottom)))
            .drawBehind {
                val center = Offset(size.width * 0.35f, size.height * 0.42f)
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Neon.blue.copy(alpha = 0.26f), Color.Transparent),
                        center = center,
                        radius = size.width * 0.95f
                    ),
                    radius = size.width * 0.95f,
                    center = center
                )
                val random = Random(7)
                repeat(42) {
                    drawCircle(
                        Color.White.copy(alpha = 0.18f + random.nextFloat() * 0.4f),
                        radius = 0.8.dp.toPx() + random.nextFloat() * 0.8.dp.toPx(),
                        center = Offset(random.nextFloat() * size.width, random.nextFloat() * size.height)
                    )
                }
            },
        content = content
    )
}

/** "—— Quick Actions ——" heading with fading lines on both sides. */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .weight(1f)
                .height(1.dp)
                .background(Brush.horizontalGradient(listOf(Color.Transparent, Neon.cyan)))
        )
        Txt(text, 18f, Modifier.padding(horizontal = 12.dp), Neon.cyan, bold = true, glow = Neon.cyan)
        Box(
            Modifier
                .weight(1f)
                .height(1.dp)
                .background(Brush.horizontalGradient(listOf(Neon.cyan, Color.Transparent)))
        )
    }
}

@Composable
fun PulseDot(color: Color, modifier: Modifier = Modifier, size: Dp = 10.dp) {
    Box(
        modifier
            .size(size)
            .drawBehind {
                drawCircle(color.copy(alpha = 0.28f), radius = this.size.minDimension)
            }
            .background(color, CircleShape)
    )
}

@Composable
fun NeonIconButton(
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Neon.cyan,
    size: Dp = 46.dp,
    description: String? = null
) {
    Box(
        modifier
            .size(size)
            .neon(tint, size / 2, Color(0xE6071226))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, description, Modifier.size(size * 0.5f), tint)
    }
}

/** Vertical bars that move gently and grow with the microphone level while listening. */
@Composable
fun Waveform(
    level: Float,
    active: Boolean,
    modifier: Modifier = Modifier,
    bars: Int = 24,
    color: Color = Neon.cyan
) {
    val transition = rememberInfiniteTransition(label = "wave")
    val phase = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing)),
        label = "wavePhase"
    )
    Canvas(modifier) {
        val slot = size.width / bars
        val stroke = slot * 0.42f
        for (i in 0 until bars) {
            val position = i / (bars - 1f).coerceAtLeast(1f)
            val envelope = sin(position * PI.toFloat())
            val wobble = 0.5f + 0.5f * sin(position * 9f + phase.value * 2f * PI.toFloat())
            val base = 0.14f + 0.62f * envelope * (0.3f + 0.7f * wobble)
            val amplitude = if (active) (base * (0.55f + level.coerceIn(0f, 1f) * 1.2f)) else base * 0.7f
            val barHeight = (size.height * amplitude).coerceIn(size.height * 0.1f, size.height)
            val x = slot * i + slot / 2f
            drawLine(
                color = color.copy(alpha = 0.45f + 0.55f * envelope),
                start = Offset(x, (size.height - barHeight) / 2f),
                end = Offset(x, (size.height + barHeight) / 2f),
                strokeWidth = stroke,
                cap = StrokeCap.Round
            )
        }
    }
}
