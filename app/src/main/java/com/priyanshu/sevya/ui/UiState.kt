package com.priyanshu.sevya.ui

import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf

/** Everything the Compose screens draw. The activity updates it, the screens only read it. */
object UiState {
    val screen = mutableStateOf(Screen.HOME)
    val status = mutableStateOf("READY")
    val voiceOn = mutableStateOf(false)
    val muted = mutableStateOf(false)
    val level = mutableFloatStateOf(0f)
    val date = mutableStateOf("")
    val clockTime = mutableStateOf("--:--:--")
    val clockSuffix = mutableStateOf("")
    val network = mutableStateOf("↓ --  ↑ --")
    val weather = mutableStateOf(WeatherUi())
    val messages = mutableStateListOf<ChatMessage>()
    val recent = mutableStateListOf<RecentItem>()
    val aiReady = mutableStateOf(false)
}

/** What a tap on the screens does. Implemented by the activity. */
class UiActions(
    val toggleVoice: () -> Unit,
    val send: (String) -> Unit,
    val replay: (String) -> Unit,
    val toggleMute: () -> Unit,
    val attach: () -> Unit,
    val openImage: () -> Unit,
    val openPdf: () -> Unit,
    val openDocument: () -> Unit,
    val readScreen: () -> Unit,
    val phoneControl: () -> Unit,
    val callSms: () -> Unit,
    val reminders: () -> Unit,
    val tools: () -> Unit,
    val settings: () -> Unit,
    val menu: () -> Unit,
    val history: () -> Unit,
    val changeCity: () -> Unit,
    val refreshWeather: () -> Unit
)
