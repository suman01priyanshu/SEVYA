package com.priyanshu.sevya.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.priyanshu.sevya.R

@Composable
fun HomeScreen(actions: UiActions) {
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TopRow()
            ClockRow()
            WeatherStrip(actions)
            Hero()
            TalkButtons(actions)
            SectionTitle("Quick Actions")
            QuickActions(actions)
            RecentCard(actions)
            Spacer(Modifier.height(6.dp))
        }
        BottomNav(actions)
    }
}

@Composable
private fun TopRow() {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Txt(UiState.date.value, 14f, bold = true)
        Spacer(Modifier.weight(1f))
        Txt(UiState.network.value, 12.5f, color = Neon.cyan)
    }
}

@Composable
private fun ClockRow() {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.Bottom
    ) {
        Txt(UiState.clockTime.value, 54f, color = Neon.cyan, bold = true, glow = Neon.cyan, spacing = 1f)
        Txt(
            UiState.clockSuffix.value, 22f, Modifier.padding(start = 6.dp, bottom = 9.dp),
            color = Neon.cyan, bold = true, glow = Neon.cyan
        )
    }
}

@Composable
private fun WeatherStrip(actions: UiActions) {
    val w = UiState.weather.value
    Row(
        Modifier
            .fillMaxWidth()
            .neon(Neon.cyan, 18.dp)
            .clickable(onClick = actions.changeCity)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val temp = w.tempC
        if (temp == null) {
            Txt(
                if (w.error != null) "Weather unavailable · tap to change city" else "Loading weather…",
                14f, color = Neon.muted
            )
            return@Row
        }
        Txt(WeatherCodes.emoji(w.code, w.isDay), 40f)
        Column(Modifier.padding(start = 10.dp).weight(1.25f)) {
            Txt("$temp°C", 26f, bold = true)
            Txt(WeatherCodes.describe(w.code), 14f, maxLines = 1)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.LocationOn, null, Modifier.size(14.dp), Neon.cyan)
                Txt(w.place, 12f, Modifier.padding(start = 2.dp), Neon.muted, maxLines = 1)
            }
        }
        for (day in w.days) {
            Box(Modifier.width(1.dp).height(58.dp).background(Neon.cyan.copy(alpha = 0.3f)))
            Column(Modifier.weight(0.62f), horizontalAlignment = Alignment.CenterHorizontally) {
                Txt(day.label, 14f)
                Txt(WeatherCodes.emoji(day.code, true), 22f)
                Txt(day.low.toString() + "°/" + day.high + "°", 12.5f, maxLines = 1)
            }
        }
    }
}

@Composable
private fun Hero() {
    Box(Modifier.fillMaxWidth()) {
        Image(
            painter = painterResource(R.drawable.sevya_avatar_hero),
            contentDescription = "SÉVYA avatar",
            modifier = Modifier.fillMaxWidth(),
            contentScale = ContentScale.FillWidth
        )
        val listening = UiState.voiceOn.value
        Column(
            Modifier
                .align(Alignment.TopEnd)
                .fillMaxWidth(0.45f)
                .padding(top = 14.dp)
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .neon(Neon.cyan, 18.dp, Color(0xE6071226))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Txt(if (listening) "Listening…" else "Hello Priyanshu!", 15f, bold = true)
                    if (!listening) {
                        Icon(Icons.Filled.Favorite, null, Modifier.padding(start = 4.dp).size(15.dp), Neon.cyan)
                    }
                }
                Txt(
                    if (listening) "Boliye, main\nsun rahi hoon." else "I'm SÉVYA.\nHow can I help\nyou today?",
                    15f, lineHeight = 21f
                )
            }
            Waveform(
                level = UiState.level.floatValue,
                active = listening,
                modifier = Modifier.fillMaxWidth().height(28.dp).padding(top = 6.dp),
                bars = 22
            )
        }
        StatusPill(Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp))
    }
}

@Composable
private fun StatusPill(modifier: Modifier) {
    val raw = UiState.status.value
    val ready = UiText.isReady(raw)
    Row(
        modifier
            .neon(Neon.cyan, 22.dp, Color(0xF0030B1A))
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PulseDot(if (ready) Neon.green else Neon.cyan)
        Column(Modifier.padding(start = 10.dp)) {
            Txt(UiText.statusTitle(raw), 16f, color = if (ready) Neon.green else Neon.cyan, bold = true, maxLines = 1)
            Txt(
                if (UiState.aiReady.value) "Powered by Gemini AI" else "Add Gemini key in Settings",
                10.5f, color = Neon.muted, maxLines = 1
            )
        }
        Icon(Icons.Filled.AutoAwesome, null, Modifier.padding(start = 10.dp).size(22.dp), Neon.cyan)
    }
}

@Composable
private fun TalkButtons(actions: UiActions) {
    val listening = UiState.voiceOn.value
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            Modifier
                .weight(1f)
                .height(62.dp)
                .glow(Neon.cyan, 18.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF86F3FF), Color(0xFF29C3EE))))
                .clickable(onClick = actions.toggleVoice)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.Mic, "Voice", Modifier.size(32.dp), Neon.dark)
            Column(Modifier.padding(start = 8.dp)) {
                Txt(if (listening) "Listening…" else "Tap to Talk", 17f, color = Neon.dark, bold = true, maxLines = 1)
                Txt(if (listening) "Tap to stop" else "Voice Assistant", 12f, color = Neon.dark, maxLines = 1)
            }
        }
        Row(
            Modifier
                .weight(1f)
                .height(62.dp)
                .neon(Neon.cyan, 18.dp)
                .clickable { UiState.screen.value = Screen.CHAT }
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.Keyboard, "Chat", Modifier.size(32.dp), Neon.cyan)
            Column(Modifier.padding(start = 8.dp)) {
                Txt("Type Here", 17f, color = Neon.cyan, bold = true, maxLines = 1)
                Txt("Text Chat", 12f, color = Neon.cyan, maxLines = 1)
            }
        }
    }
}

private class Tile(val label: String, val icon: ImageVector, val color: Color, val onClick: () -> Unit)

@Composable
private fun QuickActions(actions: UiActions) {
    val blue = Color(0xFF3A9DFF)
    val rows = listOf(
        listOf(
            Tile("Image\nOCR", Icons.Filled.Image, Neon.purple, actions.openImage),
            Tile("Read\nPDF", Icons.Filled.PictureAsPdf, Neon.red, actions.openPdf),
            Tile("Documents", Icons.Filled.Folder, blue, actions.openDocument),
            Tile("Screen\nRead", Icons.Filled.CenterFocusStrong, Neon.green, actions.readScreen)
        ),
        listOf(
            Tile("Phone\nControl", Icons.Filled.Phone, blue, actions.phoneControl),
            Tile("Calls &\nSMS", Icons.Filled.Call, Neon.green, actions.callSms),
            Tile("Reminders", Icons.Filled.Notifications, blue, actions.reminders),
            Tile("More", Icons.Filled.Apps, blue, actions.tools)
        )
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (row in rows) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (tile in row) {
                    Column(
                        Modifier
                            .weight(1f)
                            .aspectRatio(0.95f)
                            .neon(tile.color, 16.dp, Color(0xCC061226))
                            .clickable(onClick = tile.onClick)
                            .padding(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(tile.icon, null, Modifier.size(32.dp), tile.color)
                        Spacer(Modifier.height(4.dp))
                        // Fixed two-line label area keeps the icons level when a label has only one line.
                        Box(Modifier.height(32.dp), contentAlignment = Alignment.Center) {
                            Txt(tile.label, 13f, align = TextAlign.Center, lineHeight = 15f, maxLines = 2)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentCard(actions: UiActions) {
    val item = UiState.recent.firstOrNull()
    Column(
        Modifier
            .fillMaxWidth()
            .neon(Neon.cyan, 18.dp)
            .clickable(onClick = actions.history)
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Schedule, null, Modifier.size(22.dp), Neon.cyan)
            Txt("Recent Activity", 17f, Modifier.padding(start = 8.dp).weight(1f), Neon.cyan, bold = true)
            Txt("View All", 13f)
            Icon(Icons.Filled.ArrowForward, null, Modifier.padding(start = 4.dp).size(16.dp), Neon.text)
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            val pdf = item?.title?.endsWith(".pdf", ignoreCase = true) == true
            Box(
                Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background((if (pdf) Neon.red else Neon.cyan).copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (pdf) Icons.Filled.PictureAsPdf else Icons.Filled.Description, null,
                    Modifier.size(26.dp), if (pdf) Neon.red else Neon.cyan
                )
            }
            Column(Modifier.padding(start = 10.dp).weight(1f)) {
                Txt(item?.title ?: "No recent activity yet", 16f, bold = true, maxLines = 1)
                Txt(item?.subtitle ?: "Your commands and reads will show up here", 13f, color = Neon.muted, maxLines = 1)
            }
            Icon(Icons.Filled.ChevronRight, null, Modifier.size(26.dp), Neon.cyan)
        }
    }
}

@Composable
private fun BottomNav(actions: UiActions) {
    Box(Modifier.fillMaxWidth().height(90.dp).padding(horizontal = 12.dp)) {
        Row(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(62.dp)
                .neon(Neon.cyan, 30.dp, Color(0xF0050E22)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NavItem(Modifier.weight(1f), Icons.Filled.Home, "Home", true) { }
            NavItem(Modifier.weight(1f), Icons.Filled.ChatBubble, "Chat", false) { UiState.screen.value = Screen.CHAT }
            Spacer(Modifier.weight(1.1f))
            NavItem(Modifier.weight(1f), Icons.Filled.Build, "Tools", false, actions.tools)
            NavItem(Modifier.weight(1f), Icons.Filled.Settings, "Settings", false, actions.settings)
        }
        val listening = UiState.voiceOn.value
        Image(
            painter = painterResource(R.drawable.sevya_orb),
            contentDescription = "Talk to SÉVYA",
            modifier = Modifier
                .align(Alignment.TopCenter)
                .size(82.dp)
                .glow(if (listening) Neon.green else Neon.cyan, 41.dp, if (listening) 2f else 1f)
                .clip(CircleShape)
                .clickable(onClick = actions.toggleVoice)
        )
    }
}

@Composable
private fun NavItem(
    modifier: Modifier,
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val tint = if (selected) Neon.cyan else Neon.text
    Column(
        modifier.clickable(onClick = onClick).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, label, Modifier.size(26.dp), tint)
        Txt(label, 12.5f, color = tint, bold = selected, maxLines = 1)
    }
}
