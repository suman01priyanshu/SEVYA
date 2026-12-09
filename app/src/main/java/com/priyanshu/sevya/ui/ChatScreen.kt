package com.priyanshu.sevya.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.priyanshu.sevya.R
import kotlin.random.Random

@Composable
fun ChatScreen(actions: UiActions) {
    val messages = UiState.messages
    val listState = rememberLazyListState()
    // A reply that is still streaming in grows without adding a message, so follow its length too.
    val lastLength = messages.lastOrNull()?.text?.length ?: 0
    var shownCount by remember { mutableIntStateOf(messages.size) }
    LaunchedEffect(messages.size, lastLength) {
        if (messages.isEmpty()) return@LaunchedEffect
        if (messages.size != shownCount) {
            shownCount = messages.size
            listState.animateScrollToItem(messages.size - 1)
        } else {
            listState.scrollToItem(messages.size - 1)
        }
    }
    Column(Modifier.fillMaxSize().imePadding()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Txt(UiState.clockTime.value + " " + UiState.clockSuffix.value, 15f, bold = true)
            Spacer(Modifier.weight(1f))
            Txt(UiState.network.value, 12.5f, color = Neon.cyan)
        }
        ChatTopBar(actions)
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            state = listState,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(messages.toList()) { message -> MessageRow(message, actions) }
        }
        Composer(actions)
        VoiceBar(actions)
    }
}

@Composable
private fun Face(size: Dp, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.sevya_avatar_face),
        contentDescription = "SÉVYA",
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(size)
            .glow(Neon.cyan, size / 2, 0.8f)
            .clip(CircleShape)
            .border(2.dp, Brush.linearGradient(listOf(Neon.cyan, Neon.purple)), CircleShape)
    )
}

@Composable
private fun ChatTopBar(actions: UiActions) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Face(58.dp)
        Column(Modifier.padding(start = 12.dp).weight(1f)) {
            Txt("SÉVYA", 24f, color = Neon.cyan, bold = true, glow = Neon.cyan, spacing = 1.5f)
            Row(verticalAlignment = Alignment.CenterVertically) {
                PulseDot(Neon.green, size = 8.dp)
                Txt(
                    if (UiState.aiReady.value) "Online · Gemini AI" else "Online",
                    12.5f, Modifier.padding(start = 8.dp), Neon.text
                )
            }
        }
        NeonIconButton(
            if (UiState.muted.value) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
            actions.toggleMute, description = "Mute voice"
        )
        NeonIconButton(Icons.Filled.MoreVert, actions.menu, Modifier.padding(start = 8.dp), description = "Menu")
    }
}

@Composable
private fun MessageRow(message: ChatMessage, actions: UiActions) {
    val weather = message.weather
    when {
        weather != null -> WeatherBubble(weather, actions)
        message.fromUser -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Column(
                Modifier
                    .widthIn(max = 300.dp)
                    .neon(Neon.blue, 18.dp, Neon.bubbleUser)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Txt(message.text, 16f, lineHeight = 22f)
                Row(Modifier.align(Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                    Txt(UiText.clock(message.timeMs), 11.5f, color = Neon.muted)
                    Icon(Icons.Filled.DoneAll, null, Modifier.padding(start = 6.dp).size(16.dp), Neon.cyan)
                }
            }
        }
        else -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Face(40.dp, Modifier.padding(end = 8.dp))
            Column(
                Modifier
                    .widthIn(max = 300.dp)
                    .neon(Neon.cyan, 18.dp, Color(0xE6081631))
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Txt(message.text, 16f, lineHeight = 22f)
                Row(Modifier.align(Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                    Txt(UiText.clock(message.timeMs), 11.5f, color = Neon.muted)
                    Icon(
                        Icons.Filled.VolumeUp, "Read aloud",
                        Modifier.padding(start = 8.dp).size(20.dp).clickable { actions.replay(message.text) },
                        Neon.cyan
                    )
                }
            }
        }
    }
}

@Composable
private fun WeatherBubble(w: WeatherUi, actions: UiActions) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(190.dp)
            .neon(Neon.cyan, 18.dp, Color(0xFF071530))
    ) {
        Canvas(Modifier.matchParentSize()) { drawNightLandscape() }
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Txt(w.city + " Weather", 16f, bold = true, maxLines = 1)
            Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Txt(WeatherCodes.emoji(w.code, w.isDay), 44f)
                Column(Modifier.padding(start = 8.dp).weight(1f)) {
                    Txt((w.tempC?.toString() ?: "--") + "°C", 32f, bold = true, maxLines = 1)
                    Txt(WeatherCodes.describe(w.code), 14f, maxLines = 1)
                }
                Box(Modifier.size(1.dp, 54.dp).background(Neon.cyan.copy(alpha = 0.3f)))
                Column(Modifier.padding(start = 12.dp)) {
                    WeatherFact(Icons.Filled.WaterDrop, "Humidity", (w.humidity?.toString() ?: "--") + "%")
                    Spacer(Modifier.height(6.dp))
                    WeatherFact(Icons.Filled.Air, "Wind", (w.windKmh?.toString() ?: "--") + " km/h")
                }
            }
        }
        Row(
            Modifier.align(Alignment.BottomEnd).padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Txt("Updated: " + UiText.clock(w.updatedMs), 12f)
            Icon(
                Icons.Filled.Refresh, "Refresh",
                Modifier.padding(start = 8.dp).size(22.dp).clickable(onClick = actions.refreshWeather),
                Neon.text
            )
        }
    }
}

@Composable
private fun WeatherFact(icon: ImageVector, label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(22.dp), Neon.cyan)
        Column(Modifier.padding(start = 6.dp)) {
            Txt(label, 11f, color = Neon.muted)
            Txt(value, 15f, bold = true, maxLines = 1)
        }
    }
}

/** Dark lake-and-pines scene behind the weather card, drawn in code. */
private fun DrawScope.drawNightLandscape() {
    val w = size.width
    val h = size.height
    drawRect(
        Brush.verticalGradient(listOf(Color(0xFF0A1A44), Color(0xFF1B2F7A), Color(0xFF3B2A78)), 0f, h * 0.75f)
    )
    val random = Random(11)
    repeat(34) {
        drawCircle(
            Color.White.copy(alpha = 0.25f + random.nextFloat() * 0.5f),
            radius = 1f + random.nextFloat() * 1.2f,
            center = Offset(random.nextFloat() * w, random.nextFloat() * h * 0.55f)
        )
    }
    val horizon = h * 0.8f
    drawRect(
        Brush.verticalGradient(listOf(Color.Transparent, Color(0x663DE3FF)), h * 0.5f, horizon),
        topLeft = Offset(0f, h * 0.5f),
        size = Size(w, horizon - h * 0.5f)
    )
    drawRect(
        Brush.verticalGradient(listOf(Color(0xFF16356B), Color(0xFF061126)), horizon, h),
        topLeft = Offset(0f, horizon),
        size = Size(w, h - horizon)
    )
    // Trees stay low on the right so the humidity and wind readings stay on clear sky.
    val trees = listOf(
        0.02f to 0.36f, 0.08f to 0.46f, 0.15f to 0.30f, 0.22f to 0.38f,
        0.58f to 0.16f, 0.66f to 0.20f, 0.74f to 0.22f, 0.82f to 0.18f, 0.90f to 0.24f, 0.97f to 0.18f
    )
    for ((fraction, heightFraction) in trees) {
        val x = w * fraction
        val treeHeight = h * heightFraction
        val treeWidth = treeHeight * 0.42f
        val tree = Path().apply {
            moveTo(x, horizon - treeHeight)
            lineTo(x + treeWidth / 2f, horizon)
            lineTo(x - treeWidth / 2f, horizon)
            close()
        }
        drawPath(tree, Color(0xFF04101F))
        val reflection = Path().apply {
            moveTo(x, horizon + treeHeight * 0.5f)
            lineTo(x + treeWidth / 2f, horizon)
            lineTo(x - treeWidth / 2f, horizon)
            close()
        }
        drawPath(reflection, Color(0x7704101F))
    }
}

@Composable
private fun Composer(actions: UiActions) {
    var text by remember { mutableStateOf("") }
    fun submit() {
        val message = text.trim()
        if (message.isNotEmpty()) {
            text = ""
            actions.send(message)
        }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .neon(Neon.cyan, 26.dp, Color(0xF0071226))
            .padding(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Filled.AttachFile, "Attach",
            Modifier.clip(CircleShape).clickable(onClick = actions.attach).padding(8.dp).size(26.dp),
            Neon.cyan
        )
        Box(Modifier.weight(1f).padding(horizontal = 4.dp), contentAlignment = Alignment.CenterStart) {
            BasicTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth(),
                textStyle = TextStyle(color = Neon.text, fontSize = 16.sp),
                cursorBrush = SolidColor(Neon.cyan),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { submit() }),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (text.isEmpty()) Txt("Message SÉVYA…", 16f, color = Neon.muted)
                        inner()
                    }
                }
            )
        }
        Box(
            Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Brush.linearGradient(listOf(Neon.cyan, Neon.blue)))
                .clickable { submit() },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.AutoMirrored.Filled.Send, "Send", Modifier.size(24.dp), Neon.dark)
        }
    }
}

@Composable
private fun VoiceBar(actions: UiActions) {
    val listening = UiState.voiceOn.value
    Row(
        Modifier.fillMaxWidth().height(88.dp).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Waveform(UiState.level.floatValue, listening, Modifier.weight(1f).height(46.dp), bars = 14)
        Box(
            Modifier
                .padding(horizontal = 14.dp)
                .size(72.dp)
                .glow(Neon.cyan, 36.dp, if (listening) 2f else 1f)
                .clip(CircleShape)
                .background(if (listening) Neon.cyan else Color(0xFF051226))
                .border(2.dp, Neon.cyan, CircleShape)
                .clickable(onClick = actions.toggleVoice),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.Mic, "Voice", Modifier.size(36.dp), if (listening) Neon.dark else Neon.cyan)
        }
        Waveform(UiState.level.floatValue, listening, Modifier.weight(1f).height(46.dp), bars = 14)
    }
}
