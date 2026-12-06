package com.priyanshu.sevya.intelligence

enum class TaskKind { CONVERSATION, OPEN_APP, SCREEN_READ, SCREEN_TAP, SCREEN_TYPE, SCROLL, NAVIGATE_BACK, UNKNOWN }

data class RoutedTask(val kind: TaskKind, val appQuery: String? = null, val target: String? = null)

/**
 * Deterministic first-pass router. Complex natural-language planning remains
 * an LLM responsibility; this router never executes an action by itself.
 */
class TaskRouter {
    fun route(input: String): RoutedTask {
        val text = input.trim()
        val lower = text.lowercase()
        val open = Regex("^(?:open|launch|kholo|chalao)\\s+(.+)$", RegexOption.IGNORE_CASE).find(text)
        if (open != null) return RoutedTask(TaskKind.OPEN_APP, appQuery = open.groupValues[1].trim())
        if (lower in setOf("read screen", "screen padho", "ye screen padho", "what is on my screen")) {
            return RoutedTask(TaskKind.SCREEN_READ)
        }
        if (lower.startsWith("tap ") || lower.startsWith("click ") || lower.startsWith("dabao ")) {
            return RoutedTask(TaskKind.SCREEN_TAP, target = text.substringAfter(' ').trim())
        }
        if (lower.startsWith("type ") || lower.startsWith("likho ")) {
            return RoutedTask(TaskKind.SCREEN_TYPE, target = text.substringAfter(' ').trim())
        }
        if (lower in setOf("scroll down", "neeche scroll karo", "scroll up", "upar scroll karo")) {
            return RoutedTask(TaskKind.SCROLL, target = lower)
        }
        if (lower in setOf("back", "go back", "peeche jao")) return RoutedTask(TaskKind.NAVIGATE_BACK)
        return RoutedTask(TaskKind.CONVERSATION)
    }
}
