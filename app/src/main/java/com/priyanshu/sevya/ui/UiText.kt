package com.priyanshu.sevya.ui

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Small text helpers for the screens. */
object UiText {
    /** "LISTENING · ON-DEVICE" becomes "Listening · On-device"; READY becomes "System Ready". */
    fun statusTitle(raw: String): String {
        val clean = raw.trim()
        if (clean.isEmpty() || clean.equals("READY", ignoreCase = true)) return "System Ready"
        return clean.lowercase().split(' ').filter { it.isNotEmpty() }
            .joinToString(" ") { word -> word.replaceFirstChar { it.uppercase() } }
    }

    fun isReady(raw: String): Boolean = raw.isBlank() || raw.trim().equals("READY", ignoreCase = true)

    fun rate(bytesPerSecond: Long): String = when {
        bytesPerSecond >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB/s", bytesPerSecond / 1048576.0)
        bytesPerSecond >= 1024L -> String.format(Locale.US, "%.1f KB/s", bytesPerSecond / 1024.0)
        else -> "$bytesPerSecond B/s"
    }

    fun clock(ms: Long): String = SimpleDateFormat("hh:mm a", Locale.US).format(Date(ms))
}
