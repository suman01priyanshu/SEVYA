package com.priyanshu.sevya

/**
 * Cuts a reply that is still being written into pieces that can be spoken right away, so SÉVYA starts talking
 * after the first sentence instead of after the whole answer.
 */
object SpeechChunks {
    private const val LONG_RUN = 100

    /**
     * Returns the text to speak now and the position up to which [text] has now been handed over.
     * With [final] = true everything that is left is returned.
     */
    fun next(text: String, spokenUpTo: Int, final: Boolean): Pair<List<String>, Int> {
        val start = spokenUpTo.coerceIn(0, text.length)
        if (final) {
            val rest = text.substring(start).trim()
            return (if (rest.isEmpty()) emptyList() else listOf(rest)) to text.length
        }
        var end = -1
        for (i in start until text.length) {
            val c = text[i]
            val boundary = when (c) {
                '!', '?', '।', '\n' -> true
                '.' -> i + 1 < text.length && text[i + 1].isWhitespace()
                else -> false
            }
            if (boundary) end = i + 1
        }
        if (end < 0 && text.length - start >= LONG_RUN) {
            // a very long sentence: speak up to the last comma, semicolon or colon
            for (i in start until text.length - 1) {
                if (text[i] in ",;:" && text[i + 1].isWhitespace()) end = i + 1
            }
        }
        if (end < 0) return emptyList<String>() to start
        val chunk = text.substring(start, end).trim()
        return (if (chunk.isEmpty()) emptyList() else listOf(chunk)) to end
    }
}
