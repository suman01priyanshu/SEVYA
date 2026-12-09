package com.priyanshu.sevya.agent

import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Facts about "right now" that are added to the system prompt so SÉVYA answers with the real date, battery and weather. */
object AiContext {
    private val FORMAT = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy, h:mm a (VV)", Locale.ENGLISH)

    fun build(now: ZonedDateTime, batteryPercent: Int?, charging: Boolean, weather: String?): String {
        val lines = mutableListOf("Live phone context (use it when relevant; do not repeat it unprompted):")
        lines += "- Now: " + now.format(FORMAT)
        if (batteryPercent != null && batteryPercent in 0..100) {
            lines += "- Battery: $batteryPercent%" + if (charging) " (charging)" else ""
        }
        if (!weather.isNullOrBlank()) lines += "- Weather: " + weather.trim().take(120)
        return lines.joinToString("\n")
    }
}
