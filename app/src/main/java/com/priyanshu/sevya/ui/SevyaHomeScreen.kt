package com.priyanshu.sevya.ui

import android.annotation.SuppressLint
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ScreenSearchDesktop
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.priyanshu.sevya.HologramAvatarView
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

private object Sevya {
    val Background = Color(0xFF050B18)
    val BackgroundMid = Color(0xFF091A2A)
    val Card = Color(0xFF0A1928)
    val CardRaised = Color(0xFF0D1B2B)
    val Stroke = Color(0xFF203D52)
    val StrokeBright = Color(0xFF285D83)
    val Cyan = Color(0xFF55E7FF)
    val CyanDeep = Color(0xFF1FA9D6)
    val Muted = Color(0xFF8CA5BC)
    val Soft = Color(0xFFB8D5E7)
    val Text = Color(0xFFEAF6FF)
    val Gold = Color(0xFFD1B779)
    val Ink = Color(0xFF03111D)
    val Ready = Color(0xFF4CF0B5)
    val Speaking = Color(0xFFB792FF)
}

private val SevyaColors = darkColorScheme(
    primary = Sevya.Cyan,
    onPrimary = Sevya.Ink,
    background = Sevya.Background,
    surface = Sevya.Card,
    onSurface = Sevya.Text,
    onBackground = Sevya.Text,
)

@Composable
fun SevyaHomeScreen(ui: SevyaUiState, actions: SevyaActions) {
    MaterialTheme(colorScheme = SevyaColors) {
        val scroll = rememberScrollState()
        val scope = rememberCoroutineScope()
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Sevya.Background, Sevya.BackgroundMid, Sevya.Background)))
        ) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                Column(
                    Modifier
                        .weight(1f)
                        .verticalScroll(scroll)
                        .padding(horizontal = 16.dp)
                ) {
                    Header(ui, actions)
                    Spacer(Modifier.height(10.dp))
                    HeroCard(ui, actions)
                    Spacer(Modifier.height(12.dp))
                    TalkControls(ui, actions)
                    Spacer(Modifier.height(16.dp))
                    SectionTitle("QUICK ACTIONS")
                    QuickActionsGrid(actions)
                    Spacer(Modifier.height(14.dp))
                    LiveStrip(ui, actions)
                    Spacer(Modifier.height(10.dp))
                    RecentStrip(ui, actions)
                    Spacer(Modifier.height(12.dp))
                }
                BottomNav(
                    listening = ui.listening,
                    onHome = { scope.launch { scroll.animateScrollTo(0) } },
                    onChat = actions.showChat,
                    onTalk = actions.toggleVoice,
                    onTools = actions.showTools,
                    onSettings = actions.showSettings,
                )
            }
        }
    }
}

@Composable
private fun Header(ui: SevyaUiState, actions: SevyaActions) {
    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text("SÉVYA", color = Sevya.Cyan, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            Text("PRIYANSHU'S ASSISTANT", color = Sevya.Gold, fontSize = 9.sp, letterSpacing = 1.6.sp)
        }
        StatusPill(ui.status.text, ui.listening, ui.speaking)
        IconButton(onClick = actions.showSettingsMenu) {
            Icon(Icons.Filled.MoreVert, contentDescription = "Settings menu", tint = Sevya.Cyan)
        }
    }
}

/** "System Ready" when idle, otherwise the activity's live status (Listening, Speaking, Thinking...). */
@Composable
private fun StatusPill(raw: String, listening: Boolean, speaking: Boolean) {
    val label = statusLabel(raw)
    val dot by animateColorAsState(
        when {
            speaking -> Sevya.Speaking
            label == "System Ready" -> Sevya.Ready
            else -> Sevya.Cyan
        }, label = "statusDot"
    )
    val pulse = rememberInfiniteTransition(label = "pulse")
    val alpha by pulse.animateFloat(
        0.35f, 1f, infiniteRepeatable(tween(800, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pulseAlpha"
    )
    val busy = listening || speaking || label != "System Ready"
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0xFF102B38))
            .border(1.dp, Color(0xFF24556A), RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(8.dp).graphicsLayer { this.alpha = if (busy) alpha else 1f }.clip(CircleShape).background(dot))
        Spacer(Modifier.width(6.dp))
        Text(label, color = Sevya.Text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

internal fun statusLabel(raw: String): String {
    val clean = raw.removePrefix("●").trim()
    if (clean.isEmpty() || clean.equals("READY", true)) return "System Ready"
    return clean.lowercase().split(" ").joinToString(" ") { word ->
        if (word == "·") word else word.replaceFirstChar { it.uppercase() }
    }
}

/** Latest thing SÉVYA said, newest entry first in the saved log. */
internal fun latestAssistantLine(log: String): String {
    val entry = log.split("\n\n").map { it.trim() }.firstOrNull { it.startsWith("SEVYA:") || it.startsWith("SÉVYA:") }
    return entry?.substringAfter(":")?.trim()?.takeIf { it.isNotEmpty() }
        ?: "Namaste Priyanshu! Main SÉVYA hoon. Aaj kya karna hai?"
}

@Composable
private fun HeroCard(ui: SevyaUiState, actions: SevyaActions) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(
                Brush.verticalGradient(listOf(Color(0xFF0C2236), Sevya.Card, Color(0xFF071321)))
            )
            .border(1.dp, Sevya.StrokeBright.copy(alpha = 0.7f), RoundedCornerShape(26.dp))
            .padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AssistantBubble(latestAssistantLine(ui.log.text), onClick = actions.showChat)
        Box(Modifier.fillMaxWidth().height(236.dp), contentAlignment = Alignment.Center) {
            AvatarGlow(ui.listening, ui.speaking)
            FeatheredAvatar(Modifier.size(228.dp))
        }
        VoiceWaveform(
            listening = ui.listening,
            speaking = ui.speaking,
            level = ui.voiceLevel,
            modifier = Modifier.fillMaxWidth().height(46.dp)
        )
        Spacer(Modifier.height(4.dp))
        Text(
            when {
                ui.speaking -> "SÉVYA is speaking…"
                ui.listening -> "Listening — boliye, main sun rahi hoon"
                else -> "Your AI companion · tap to talk"
            },
            color = Sevya.Muted, fontSize = 11.sp
        )
    }
}

@Composable
private fun AssistantBubble(text: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 4.dp)
    Column(Modifier.fillMaxWidth()) {
        Column(
            Modifier
                .fillMaxWidth(0.92f)
                .clip(shape)
                .background(Brush.horizontalGradient(listOf(Color(0xFF123049), Color(0xFF0E2438))))
                .border(1.dp, Sevya.Cyan.copy(alpha = 0.35f), shape)
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Text("SÉVYA", color = Sevya.Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Spacer(Modifier.height(3.dp))
            Text(
                text, color = Sevya.Text, fontSize = 13.sp, lineHeight = 18.sp,
                maxLines = 4, overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AvatarGlow(listening: Boolean, speaking: Boolean) {
    val pulse = rememberInfiniteTransition(label = "glow")
    val scale by pulse.animateFloat(
        0.92f, 1.06f, infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "glowScale"
    )
    val strength by animateFloatAsState(if (listening || speaking) 0.55f else 0.3f, label = "glowStrength")
    val tint = if (speaking) Sevya.Speaking else Sevya.Cyan
    Canvas(Modifier.size(236.dp)) {
        val r = size.minDimension / 2f * scale
        drawCircle(
            Brush.radialGradient(
                listOf(tint.copy(alpha = strength), tint.copy(alpha = strength * 0.25f), Color.Transparent),
                center = center, radius = r
            ),
            radius = r
        )
    }
}

/**
 * The avatar with softened, feathered edges. A picture saved as res/drawable/sevya_avatar
 * (png/jpg/webp) is used when present; otherwise the native HologramAvatarView is shown.
 */
@SuppressLint("DiscouragedApi")
@Composable
private fun FeatheredAvatar(modifier: Modifier) {
    val context = LocalContext.current
    val pictureId = remember {
        context.resources.getIdentifier("sevya_avatar", "drawable", context.packageName)
    }
    val feather = Modifier
        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            drawRect(
                Brush.radialGradient(
                    0.0f to Color.Black, 0.62f to Color.Black, 1.0f to Color.Transparent,
                    center = center, radius = size.minDimension / 2f
                ),
                blendMode = BlendMode.DstIn
            )
        }
    if (pictureId != 0) {
        Image(
            painterResource(pictureId), contentDescription = "SÉVYA avatar",
            contentScale = ContentScale.Crop, modifier = modifier.then(feather)
        )
    } else {
        AndroidView(
            factory = { HologramAvatarView(it).apply { contentDescription = "SÉVYA holographic avatar" } },
            modifier = modifier.then(feather)
        )
    }
}

/** Animated bars: gentle idle shimmer, live microphone level while listening, steady motion while speaking. */
@Composable
private fun VoiceWaveform(listening: Boolean, speaking: Boolean, level: Float, modifier: Modifier) {
    val wave = rememberInfiniteTransition(label = "wave")
    val phase by wave.animateFloat(
        0f, (2 * PI).toFloat(), infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "wavePhase"
    )
    val target = when {
        speaking -> 0.75f
        listening -> 0.25f + level * 0.75f
        else -> 0.12f
    }
    val amplitude by animateFloatAsState(target, tween(160), label = "waveAmp")
    val color = if (speaking) Sevya.Speaking else Sevya.Cyan
    Canvas(modifier) {
        val bars = 37
        val gap = size.width / bars
        val barWidth = gap * 0.45f
        val mid = size.height / 2f
        for (i in 0 until bars) {
            val x = i * gap + gap / 2f
            val centerWeight = 1f - abs(i - bars / 2f) / (bars / 2f)
            val motion = (sin(phase * 2 + i * 0.55f) * 0.5f + 0.5f) * 0.7f +
                (sin(phase * 3 - i * 0.9f) * 0.5f + 0.5f) * 0.3f
            val h = (size.height * (0.08f + amplitude * motion * (0.35f + 0.65f * centerWeight))).coerceAtMost(size.height)
            drawRoundRect(
                Brush.verticalGradient(listOf(color, Sevya.CyanDeep.copy(alpha = 0.6f)), startY = mid - h / 2, endY = mid + h / 2),
                topLeft = Offset(x - barWidth / 2, mid - h / 2),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(barWidth / 2)
            )
        }
    }
}

@Composable
private fun TalkControls(ui: SevyaUiState, actions: SevyaActions) {
    var typing by rememberSaveable { mutableStateOf(false) }
    var draft by rememberSaveable { mutableStateOf("") }
    Row(verticalAlignment = Alignment.CenterVertically) {
        val talkShape = RoundedCornerShape(18.dp)
        Row(
            Modifier
                .weight(1f)
                .height(56.dp)
                .clip(talkShape)
                .background(
                    if (ui.listening) Brush.horizontalGradient(listOf(Color(0xFFFF6B8B), Color(0xFFFF8E6B)))
                    else Brush.horizontalGradient(listOf(Sevya.Cyan, Color(0xFF39B8FF)))
                )
                .clickable(onClick = actions.toggleVoice),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(if (ui.listening) Icons.Filled.Stop else Icons.Filled.Mic, null, tint = Sevya.Ink)
            Spacer(Modifier.width(8.dp))
            Text(
                if (ui.listening) "Stop listening" else "Tap to Talk",
                color = Sevya.Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.width(10.dp))
        Box(
            Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF122538))
                .border(1.dp, Color(0xFF31556C), RoundedCornerShape(18.dp))
                .clickable { typing = !typing },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.Keyboard, contentDescription = "Type a message", tint = Sevya.Cyan)
        }
    }
    if (typing) {
        Spacer(Modifier.height(10.dp))
        val send = {
            val message = draft.trim()
            if (message.isNotEmpty()) { actions.sendMessage(message); draft = "" }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF0B1725))
                .border(1.dp, Color(0xFF29465B), RoundedCornerShape(20.dp)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = { Text("Message SÉVYA…", color = Color(0xFF71889D)) },
                maxLines = 3,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { send() }),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    cursorColor = Sevya.Cyan,
                ),
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = send) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = Sevya.Cyan)
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String, trailing: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(start = 2.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, color = Sevya.Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, modifier = Modifier.weight(1f))
        trailing?.invoke()
    }
}

private data class QuickAction(val label: String, val icon: ImageVector, val onClick: () -> Unit)

@Composable
private fun QuickActionsGrid(actions: SevyaActions) {
    val items = listOf(
        QuickAction("Weather", Icons.Filled.Cloud, actions.checkWeather),
        QuickAction("Image OCR", Icons.Filled.Image, actions.openImageOcr),
        QuickAction("Documents", Icons.Filled.Description, actions.openDocument),
        QuickAction("Screen", Icons.Filled.ScreenSearchDesktop, actions.readScreen),
        QuickAction("Apps", Icons.Filled.Apps, actions.showApps),
        QuickAction("Call", Icons.Filled.Call, actions.callContact),
        QuickAction("SMS", Icons.Filled.Sms, actions.sendSms),
        QuickAction("Tools", Icons.Filled.Build, actions.showToolsMenu),
    )
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { QuickActionTile(it, Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun QuickActionTile(item: QuickAction, modifier: Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Sevya.CardRaised)
            .border(1.dp, Sevya.Stroke, RoundedCornerShape(18.dp))
            .clickable(onClick = item.onClick)
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(Sevya.Cyan.copy(alpha = 0.28f), Sevya.Cyan.copy(alpha = 0.06f)))),
            contentAlignment = Alignment.Center
        ) {
            Icon(item.icon, contentDescription = null, tint = Sevya.Cyan, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(item.label, color = Sevya.Text, fontSize = 11.sp, maxLines = 1, textAlign = TextAlign.Center)
    }
}

@Composable
private fun LiveStrip(ui: SevyaUiState, actions: SevyaActions) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Sevya.Card)
            .border(1.dp, Sevya.Stroke, RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(ui.liveDate.text, color = Sevya.Muted, fontSize = 10.sp)
                Text(ui.liveClock.text, color = Sevya.Cyan, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            }
            Text(ui.network.text, color = Sevya.Soft, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
        }
        Box(Modifier.fillMaxWidth().padding(vertical = 8.dp).height(1.dp).background(Sevya.Stroke))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).clickable(onClick = actions.weatherCity)) {
                Text("LIVE WEATHER", color = Sevya.Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Text(ui.weatherTitle.text, color = Sevya.Cyan, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(ui.weatherDetails.text, color = Sevya.Soft, fontSize = 10.sp)
            }
            IconButton(onClick = actions.refreshWeather) {
                Icon(Icons.Filled.Refresh, contentDescription = "Refresh weather", tint = Sevya.Cyan)
            }
        }
    }
}

@Composable
private fun RecentStrip(ui: SevyaUiState, actions: SevyaActions) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = actions.showHistory)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Filled.History, contentDescription = "Recent activity", tint = Sevya.Muted, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            ui.recentActivity.text.ifBlank { "No recent activity yet." },
            color = Sevya.Muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun BottomNav(
    listening: Boolean,
    onHome: () -> Unit,
    onChat: () -> Unit,
    onTalk: () -> Unit,
    onTools: () -> Unit,
    onSettings: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xFF081523))
            .border(1.dp, Color(0xFF1D394E), RoundedCornerShape(22.dp))
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        NavItem("Home", Icons.Filled.Home, selected = true, onClick = onHome, modifier = Modifier.weight(1f))
        NavItem("Chat", Icons.Filled.ChatBubble, onClick = onChat, modifier = Modifier.weight(1f))
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(
                        if (listening) Brush.radialGradient(listOf(Color(0xFFFF8E6B), Color(0xFFFF4F7B)))
                        else Brush.radialGradient(listOf(Sevya.Cyan, Color(0xFF1C8FD0)))
                    )
                    .clickable(onClick = onTalk),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (listening) Icons.Filled.Stop else Icons.Filled.Mic,
                    contentDescription = if (listening) "Stop voice" else "Talk to SÉVYA",
                    tint = Sevya.Ink
                )
            }
        }
        NavItem("Tools", Icons.Filled.Build, onClick = onTools, modifier = Modifier.weight(1f))
        NavItem("Settings", Icons.Filled.Settings, onClick = onSettings, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun NavItem(label: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier, selected: Boolean = false) {
    val tint = if (selected) Sevya.Cyan else Sevya.Muted
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
        Text(label, color = tint, fontSize = 10.sp)
    }
}
