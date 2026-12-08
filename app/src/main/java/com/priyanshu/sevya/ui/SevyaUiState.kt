package com.priyanshu.sevya.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * A text value the activity writes with `.text = ...` (the same shape the old TextViews had)
 * and the Compose screen reads; every write recomposes whatever shows it.
 */
class UiText(initial: String) {
    var text: String by mutableStateOf(initial)
}

/** Everything the Compose home screen shows; MainActivity is the only writer. */
class SevyaUiState {
    val status = UiText("READY")
    val log = UiText(DEFAULT_GREETING)
    val weatherTitle = UiText("Sangrur · Loading…")
    val weatherDetails = UiText("Current temperature and forecast will appear here.")
    val recentActivity = UiText("")
    val liveDate = UiText("")
    val liveClock = UiText("--:--:--")
    val network = UiText("↓ --  ↑ --")

    /** Voice conversation switched on (the old `active` flag). */
    var listening by mutableStateOf(false)
    /** Text-to-speech is currently talking. */
    var speaking by mutableStateOf(false)
    /** Microphone loudness 0..1 from the recognizer, drives the waveform. */
    var voiceLevel by mutableFloatStateOf(0f)

    companion object {
        const val DEFAULT_GREETING =
            "Namaste Priyanshu! Main SÉVYA hoon.\n\nAap message type kar sakte hain ya voice se baat shuru kar sakte hain."
    }
}

/** Callbacks into the existing MainActivity features; the screen holds no logic of its own. */
class SevyaActions(
    val toggleVoice: () -> Unit,
    val sendMessage: (String) -> Unit,
    val openImageOcr: () -> Unit,
    val openDocument: () -> Unit,
    val readScreen: () -> Unit,
    val checkWeather: () -> Unit,
    val showApps: () -> Unit,
    val callContact: () -> Unit,
    val sendSms: () -> Unit,
    val showToolsMenu: () -> Unit,
    val showTools: () -> Unit,
    val showSettings: () -> Unit,
    val showSettingsMenu: () -> Unit,
    val showHistory: () -> Unit,
    val weatherCity: () -> Unit,
    val refreshWeather: () -> Unit,
    val showChat: () -> Unit,
)
