package com.priyanshu.sevya.ui

/**
 * The "Recent Activity" list. New entries are stored as `millis<TAB>verb<TAB>title`;
 * older entries (`dd MMM, hh:mm a · text`) are still shown.
 */
object RecentActivity {
    private const val MAX_ENTRIES = 20
    private const val MAX_TITLE = 80

    fun encode(verb: String, title: String, nowMs: Long): String =
        nowMs.toString() + "\t" + verb.replace('\t', ' ').trim() + "\t" +
            title.replace(Regex("\\s+"), " ").trim().take(MAX_TITLE)

    /** Puts [entry] first, drops the oldest beyond the limit and joins with newlines. */
    fun add(saved: String, entry: String): String =
        (listOf(entry) + saved.lineSequence().filter { it.isNotBlank() }).take(MAX_ENTRIES).joinToString("\n")

    fun parse(line: String, nowMs: Long): RecentItem? {
        if (line.isBlank()) return null
        val parts = line.split('\t')
        val ms = parts.firstOrNull()?.toLongOrNull()
        if (parts.size >= 3 && ms != null) {
            val title = parts.drop(2).joinToString(" ")
            return RecentItem(title, parts[1] + " · " + relative(ms, nowMs))
        }
        val dot = line.indexOf(" · ")
        if (dot > 0) return RecentItem(line.substring(dot + 3).trim(), line.substring(0, dot).trim())
        return RecentItem(line.trim(), "")
    }

    fun relative(thenMs: Long, nowMs: Long): String {
        val seconds = ((nowMs - thenMs) / 1000).coerceAtLeast(0)
        return when {
            seconds < 60 -> "just now"
            seconds < 3600 -> (seconds / 60).toString() + " min ago"
            seconds < 86400 -> (seconds / 3600).toString() + " h ago"
            else -> (seconds / 86400).toString() + " d ago"
        }
    }
}
