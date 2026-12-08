package com.priyanshu.sevya.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Root of the Compose UI: neon background, system-bar padding and the Home / Chat switch. */
@Composable
fun SevyaApp(actions: UiActions) {
    val screen = UiState.screen.value
    BackHandler(enabled = screen == Screen.CHAT) { UiState.screen.value = Screen.HOME }
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Neon.cyan,
            background = Neon.bgTop,
            surface = Neon.bgMid,
            onSurface = Neon.text
        )
    ) {
        NeonBackground {
            Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars)) {
                when (screen) {
                    Screen.HOME -> HomeScreen(actions)
                    Screen.CHAT -> ChatScreen(actions)
                }
            }
        }
    }
}
