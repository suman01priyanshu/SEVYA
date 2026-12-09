package com.priyanshu.sevya.agent

import com.priyanshu.sevya.intelligence.QuickCommand
import com.priyanshu.sevya.intelligence.VolumeAction
import org.json.JSONObject

/** Checks what the model asked for and turns it into a bounded [QuickCommand]. Anything unknown or odd is dropped. */
object ToolCalls {
    const val SET_TIMER = "set_timer"
    const val SET_ALARM = "set_alarm"
    const val SEND_WHATSAPP = "send_whatsapp"
    const val TORCH = "torch"
    const val VOLUME = "volume"
    const val OPEN_APP = "open_app"

    fun parse(call: ToolCall): QuickCommand? {
        val args = call.args
        return when (call.name) {
            SET_TIMER -> {
                val seconds = args.int("seconds") ?: return null
                if (seconds <= 0) return null
                QuickCommand.Timer(seconds.coerceAtMost(86400), args.text("label", 80))
            }
            SET_ALARM -> {
                val hour = args.int("hour") ?: return null
                val minute = args.int("minute") ?: 0
                if (hour !in 0..23 || minute !in 0..59) return null
                QuickCommand.Alarm(hour, minute, args.text("label", 80))
            }
            SEND_WHATSAPP -> {
                val contact = args.text("contact", 60)
                if (contact.isEmpty()) return null
                QuickCommand.WhatsApp(contact, args.text("message", 500))
            }
            TORCH -> when (args.text("state", 12).lowercase()) {
                "on", "true", "chalu" -> QuickCommand.Torch(true)
                "off", "false", "band" -> QuickCommand.Torch(false)
                "toggle", "" -> QuickCommand.Torch(null)
                else -> null
            }
            VOLUME -> when (args.text("action", 12).lowercase()) {
                "up", "increase" -> QuickCommand.Volume(VolumeAction.UP)
                "down", "decrease" -> QuickCommand.Volume(VolumeAction.DOWN)
                "mute" -> QuickCommand.Volume(VolumeAction.MUTE)
                "max", "full" -> QuickCommand.Volume(VolumeAction.MAX)
                "set" -> {
                    val percent = args.int("percent") ?: return null
                    QuickCommand.Volume(VolumeAction.SET, percent.coerceIn(0, 100))
                }
                else -> null
            }
            OPEN_APP -> args.text("name", 60).takeIf { it.isNotEmpty() }?.let { QuickCommand.OpenApp(it) }
            else -> null
        }
    }

    fun parseAll(calls: List<ToolCall>): List<QuickCommand> = calls.mapNotNull { parse(it) }

    /** The model may send numbers as 600, 600.0 or "600". */
    private fun JSONObject.int(key: String): Int? {
        if (!has(key) || isNull(key)) return null
        val value = optString(key).trim().toDoubleOrNull() ?: return null
        if (value.isNaN() || value.isInfinite()) return null
        return value.coerceIn(-1_000_000.0, 1_000_000.0).toInt()
    }

    private fun JSONObject.text(key: String, max: Int): String =
        if (isNull(key)) "" else optString(key).trim().take(max)
}
