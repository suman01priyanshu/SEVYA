package com.priyanshu.sevya.intelligence

import java.util.Locale

/** Short Hinglish phrases used to confirm what SÉVYA just did. */
object ActionText {
    fun duration(totalSeconds: Int): String {
        val seconds = totalSeconds.coerceAtLeast(0)
        val hours = seconds / 3600
        val minutes = seconds % 3600 / 60
        val rest = seconds % 60
        val parts = mutableListOf<String>()
        if (hours > 0) parts += if (hours == 1) "1 ghanta" else "$hours ghante"
        if (minutes > 0) parts += "$minutes minute"
        if (rest > 0 || parts.isEmpty()) parts += "$rest second"
        return parts.joinToString(" ")
    }

    fun clock(hour: Int, minute: Int): String {
        val h12 = when (val h = hour % 12) { 0 -> 12; else -> h }
        return String.format(Locale.US, "%d:%02d %s", h12, minute, if (hour < 12) "AM" else "PM")
    }
}
