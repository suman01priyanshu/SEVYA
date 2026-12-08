package com.priyanshu.sevya

/** Turns a chat reply into text that sounds natural when read aloud. */
object SpeechText {
    private val codeFence = Regex("```.*?```", RegexOption.DOT_MATCHES_ALL)
    private val link = Regex("\\[([^\\]]+)]\\([^)]*\\)")
    private val url = Regex("https?://\\S+")
    private val emoji = Regex(
        "[\\x{1F300}-\\x{1FAFF}\\x{2600}-\\x{27BF}\\x{2B00}-\\x{2BFF}\\x{1F1E6}-\\x{1F1FF}\\x{FE0F}\\x{200D}]"
    )
    private val heading = Regex("^\\s{0,3}#{1,6}\\s*")
    private val bullet = Regex("^\\s*[-*\u2022]\\s+")
    private val markers = Regex("[*`~]+")
    private val edgeUnderscores = Regex("(?<![A-Za-z0-9])_+|_+(?![A-Za-z0-9])")
    private val spaces = Regex("\\s+")

    fun forSpeech(text: String): String {
        var t = codeFence.replace(text, " ")
        t = link.replace(t, "\$1")
        t = url.replace(t, "link")
        t = emoji.replace(t, "")
        val lines = t.lines().map { line ->
            var l = heading.replace(line, "")
            l = bullet.replace(l, "")
            l = l.replace("|", ", ")
            l = markers.replace(l, "")
            l = edgeUnderscores.replace(l, "")
            spaces.replace(l, " ").trim()
        }.filter { it.isNotBlank() }
        return lines.joinToString(" ") { if (it.last() in ".!?\u0964,;:") it else "$it." }.trim()
    }
}
