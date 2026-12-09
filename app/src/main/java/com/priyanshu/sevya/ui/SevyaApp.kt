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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

private const val DESIGN_WIDTH_DP = 390f

/** Root of the Compose UI: neon background, system-bar padding and the Home / Chat switch. */
@Composable
fun SevyaApp(actions: UiActions) {
    val screen = UiState.screen.value
    BackHandler(enabled = screen == Screen.CHAT) { UiState.screen.value = Screen.HOME }
    // The layout is drawn for a 390dp-wide phone; on narrower screens everything is scaled down to fit.
    val base = LocalDensity.current
    val scale = (LocalConfiguration.current.screenWidthDp / DESIGN_WIDTH_DP).coerceIn(0.7f, 1f)
    CompositionLocalProvider(LocalDensity provides Density(base.density * scale, base.fontScale)) {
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
}
