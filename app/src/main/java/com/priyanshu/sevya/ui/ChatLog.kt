package com.priyanshu.sevya.ui

import org.json.JSONArray
import org.json.JSONObject

/** Conversion between the activity's log lines, chat bubbles and the saved JSON. */
object ChatLog {
    private const val MAX_TEXT = 4000

    fun fromLogLine(line: String, nowMs: Long): ChatMessage {
        val message = when {
            line.startsWith("Aap: ") -> ChatMessage(true, line.removePrefix("Aap: ").trim(), nowMs)
            line.startsWith("SEVYA: ") -> ChatMessage(false, line.removePrefix("SEVYA: ").trim(), nowMs)
            else -> ChatMessage(false, line.trim(), nowMs)
        }
        return message.copy(text = message.text.take(MAX_TEXT))
    }

    fun encode(messages: List<ChatMessage>): String {
        val array = JSONArray()
        for (m in messages) {
            if (m.weather != null) continue
            array.put(JSONObject().put("u", m.fromUser).put("t", m.text).put("ms", m.timeMs))
        }
        return array.toString()
    }

    fun decode(json: String?): List<ChatMessage> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(json)
            (0 until array.length()).mapNotNull { i ->
                val o = array.getJSONObject(i)
                val text = o.optString("t")
                if (text.isNullOrBlank()) null else ChatMessage(o.optBoolean("u", false), text, o.optLong("ms", 0L))
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
