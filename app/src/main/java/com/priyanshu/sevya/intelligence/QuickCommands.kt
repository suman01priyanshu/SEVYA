package com.priyanshu.sevya.intelligence

/**
 * Understands short Hindi / English / Hinglish commands for timers, alarms, WhatsApp, torch
 * and volume. Returns null when the sentence is something else, so it can go to the AI.
 */
object QuickCommands {
    private val NUMBER_WORDS = mapOf(
        "ek" to 1, "one" to 1, "do" to 2, "two" to 2, "teen" to 3, "three" to 3, "char" to 4, "chaar" to 4, "four" to 4,
        "paanch" to 5, "panch" to 5, "five" to 5, "chhe" to 6, "chhah" to 6, "che" to 6, "six" to 6,
        "saat" to 7, "seven" to 7, "aath" to 8, "eight" to 8, "nau" to 9, "nine" to 9, "das" to 10, "ten" to 10,
        "gyarah" to 11, "eleven" to 11, "barah" to 12, "twelve" to 12, "pandrah" to 15, "fifteen" to 15,
        "bees" to 20, "twenty" to 20, "pachis" to 25, "tees" to 30, "thirty" to 30, "chalis" to 40, "forty" to 40,
        "paintalis" to 45, "pachas" to 50, "fifty" to 50, "saath" to 60, "sixty" to 60
    )

    private val WA = "(?:whatsapp|whats app|watsapp|whatsap)"
    private val WA_KO = Regex(
        "^(.+?)\\s+ko\\s+" + WA + "(?:\\s+(?:par|pe|per))?" +
            "(?:\\s+(?:karo|kar do|bhejo|bhej do|message karo|msg karo|message bhejo|likho|bolo|bol do))?(?:\\s+ki)?\\s*(.*)$",
        RegexOption.IGNORE_CASE
    )
    private val WA_TO = Regex(
        "^(?:send\\s+)?(?:a\\s+)?" + WA + "(?:\\s+(?:message|msg))?\\s+(?:to\\s+|par\\s+)?(.+?)(?:\\s+(?:saying|say|that|message|msg|ki)\\s+|\\s*:\\s*)(.+)$",
        RegexOption.IGNORE_CASE
    )
    private val WA_CHAT = Regex(
        "^(?:open\\s+)?" + WA + "\\s+(?:chat\\s+)?(?:with\\s+|to\\s+|par\\s+)(.+)$",
        RegexOption.IGNORE_CASE
    )
    private val REMINDER_WORDS = Regex("\\b(alarm|timer|remind(?:er)?|wake|uth\\w*|jag(?:ao|ana)|yaad\\s+dil\\w*)\\b")
    private val WAKE_WORDS = Regex("\\b(uth\\w*|jag(?:ao|ana)|wake)\\b")
    private val DURATION = Regex("(\\d+(?:\\.\\d+)?|[a-z]+)\\s*(hours?|hrs?|ghante|ghanta|ghantey|minutes?|mins?|mint|minat|seconds?|secs?)\\b")
    private val CLOCK_HM = Regex("\\b(\\d{1,2})[:.](\\d{2})\\s*(am|pm)?\\b")
    private val CLOCK_AMPM = Regex("\\b(\\d{1,2})\\s*(am|pm)\\b")
    private val CLOCK_BAJE = Regex("\\b(saade|sade|sava|savva|paune|poune)?\\s*(\\d{1,2}|[a-z]+)\\s*baje\\b")
    private val LABEL_BEFORE = Regex("\\bremind me to\\s+(.+?)(?:\\s+(?:at|in|by|after)\\s+.*)?$", RegexOption.IGNORE_CASE)
    private val LABEL_AFTER = Regex("\\b(?:ki|ke liye|that|to)\\s+(.+)$", RegexOption.IGNORE_CASE)
    private val LABEL_TAIL = Regex("\\s*\\b(yaad dilana|yaad dilao|yaad dila do|yaad rakhna|bata dena|batana|please|pls)\\W*$", RegexOption.IGNORE_CASE)

    /** [nowMinuteOfDay] is hour * 60 + minute; it decides between AM and PM for "6 baje". */
    fun parse(input: String, nowMinuteOfDay: Int): QuickCommand? {
        val text = input.trim().replace(Regex("\\s+"), " ")
        if (text.isEmpty()) return null
        val lower = text.lowercase()
        val short = looksLikeCommand(lower)
        return whatsApp(text)
            ?: (if (short) torch(lower) else null)
            ?: (if (short) volume(lower) else null)
            ?: reminder(text, lower, nowMinuteOfDay)
    }

    private val QUESTION_WORDS = setOf(
        "what", "why", "how", "who", "when", "where", "which", "kya", "kyun", "kyu", "kaun", "kaise", "kab", "kahan",
        "kitna", "kitni", "explain", "tell", "batao", "bata"
    )

    /** Torch and volume words appear in normal questions too, so only short orders count. */
    private fun looksLikeCommand(lower: String): Boolean {
        val words = lower.split(' ').map { it.trim('?', '.', ',', '!') }
        return words.size <= 9 && words.none { it in QUESTION_WORDS }
    }

    // ---- WhatsApp

    private fun whatsApp(text: String): QuickCommand? {
        val match = WA_KO.find(text)?.let { it.groupValues[1] to it.groupValues[2] }
            ?: WA_TO.find(text)?.let { it.groupValues[1] to it.groupValues[2] }
            ?: WA_CHAT.find(text)?.let { it.groupValues[1] to "" }
            ?: return null
        val contact = match.first.trim().removeSuffix(",").trim()
        if (contact.isEmpty() || REMINDER_WORDS.containsMatchIn(contact.lowercase())) return null
        return QuickCommand.WhatsApp(contact.take(60), match.second.trim().take(500))
    }

    // ---- Torch and volume

    private fun torch(lower: String): QuickCommand? {
        if (!Regex("\\b(torch|tourch|torchlight|flashlight|flash light)\\b").containsMatchIn(lower)) return null
        return when {
            Regex("\\b(off|band|bujha\\w*|stop|disable)\\b").containsMatchIn(lower) -> QuickCommand.Torch(false)
            Regex("\\b(on|chalu|jala\\w*|start|enable|chalao)\\b").containsMatchIn(lower) -> QuickCommand.Torch(true)
            else -> QuickCommand.Torch(null)
        }
    }

    private fun volume(lower: String): QuickCommand? {
        val mentionsVolume = Regex("\\b(volume|awaaz|awaz|aawaz|sound)\\b").containsMatchIn(lower)
        val mute = Regex("\\b(mute|silent)\\b").containsMatchIn(lower)
        if (!mentionsVolume && !mute) return null
        val percent = Regex("(\\d{1,3})\\s*(?:%|percent|pratishat)").find(lower)?.groupValues?.get(1)?.toIntOrNull()
        return when {
            percent != null -> QuickCommand.Volume(VolumeAction.SET, percent.coerceIn(0, 100))
            mute || Regex("\\b(zero|band)\\b").containsMatchIn(lower) -> QuickCommand.Volume(VolumeAction.MUTE)
            Regex("\\b(full|max|maximum|poori|pura)\\b").containsMatchIn(lower) -> QuickCommand.Volume(VolumeAction.MAX)
            Regex("\\b(badha\\w*|increase|up|zyada|tez|louder|high|higher)\\b").containsMatchIn(lower) -> QuickCommand.Volume(VolumeAction.UP)
            Regex("\\b(kam|ghata\\w*|decrease|down|dheere|lower|low|quieter)\\b").containsMatchIn(lower) -> QuickCommand.Volume(VolumeAction.DOWN)
            else -> null
        }
    }

    // ---- Timers, alarms and reminders

    private fun reminder(text: String, lower: String, nowMinuteOfDay: Int): QuickCommand? {
        if (!REMINDER_WORDS.containsMatchIn(lower)) return null
        val wake = WAKE_WORDS.containsMatchIn(lower)
        val clock = clockTime(lower, wake, nowMinuteOfDay)
        val seconds = durationSeconds(lower)
        val asksForTimer = lower.contains("timer") || Regex("\\b(baad|mein|me|after|in)\\b").containsMatchIn(lower)
        return when {
            seconds != null && (clock == null || asksForTimer) -> QuickCommand.Timer(seconds, label(text))
            clock != null -> QuickCommand.Alarm(clock.first, clock.second, label(text))
            lower.contains("timer") -> QuickCommand.Clarify("Kitni der ka timer lagaoon? Jaise: 10 minute ka timer lagao.")
            Regex("\\b(alarm|remind(?:er)?)\\b|yaad\\s+dil|\\buth\\w*|\\bjag(?:ao|ana)").containsMatchIn(lower) ->
                QuickCommand.Clarify("Kitne baje ka alarm lagaoon? Jaise: kal subah 6 baje alarm lagao.")
            else -> null
        }
    }

    internal fun durationSeconds(lower: String): Int? {
        var total = 0.0
        var found = false
        for (m in DURATION.findAll(lower)) {
            val number = m.groupValues[1].toDoubleOrNull() ?: NUMBER_WORDS[m.groupValues[1]]?.toDouble() ?: continue
            val unit = m.groupValues[2]
            total += when {
                unit.startsWith("h") || unit.startsWith("g") -> number * 3600
                unit.startsWith("m") -> number * 60
                else -> number
            }
            found = true
        }
        when {
            Regex("\\b(aadha|aadhe|half an?)\\s+(ghanta|ghante|hour)\\b").containsMatchIn(lower) -> { total += 1800; found = true }
            Regex("\\bdedh\\s+(ghanta|ghante|hour)\\b").containsMatchIn(lower) -> { total += 5400; found = true }
            Regex("\\bdhai\\s+(ghanta|ghante|hour)\\b").containsMatchIn(lower) -> { total += 9000; found = true }
        }
        if (!found || total <= 0.0) return null
        return total.coerceAtMost(86400.0).toInt()
    }

    private enum class Part { MORNING, AFTERNOON, EVENING, NIGHT }

    private fun dayPart(lower: String): Part? = when {
        Regex("\\b(subah|savere|sawere|morning)\\b").containsMatchIn(lower) -> Part.MORNING
        Regex("\\b(dopahar|dophar|dupahar|afternoon)\\b").containsMatchIn(lower) -> Part.AFTERNOON
        Regex("\\b(shaam|sham|evening|sandhya)\\b").containsMatchIn(lower) -> Part.EVENING
        Regex("\\b(raat|night|midnight)\\b").containsMatchIn(lower) -> Part.NIGHT
        else -> null
    }

    /** Returns (hour in 24h, minute) or null when no clock time is spoken. */
    internal fun clockTime(lower: String, wake: Boolean, nowMinuteOfDay: Int): Pair<Int, Int>? {
        var hour: Int
        var minute = 0
        var ampm: String? = null
        val hm = CLOCK_HM.find(lower)
        val ap = CLOCK_AMPM.find(lower)
        val baje = CLOCK_BAJE.find(lower)
        when {
            hm != null -> {
                hour = hm.groupValues[1].toInt(); minute = hm.groupValues[2].toInt()
                ampm = hm.groupValues[3].ifEmpty { null }
            }
            ap != null -> { hour = ap.groupValues[1].toInt(); ampm = ap.groupValues[2] }
            baje != null -> {
                val prefix = baje.groupValues[1]
                val word = baje.groupValues[2]
                val special = when (word) { "dedh" -> 1 to 30; "dhai" -> 2 to 30; else -> null }
                if (special != null) { hour = special.first; minute = special.second }
                else {
                    hour = word.toIntOrNull() ?: NUMBER_WORDS[word] ?: return null
                    when (prefix) {
                        "saade", "sade" -> minute = 30
                        "sava", "savva" -> minute = 15
                        "paune", "poune" -> { minute = 45; hour = if (hour == 1) 12 else hour - 1 }
                    }
                }
            }
            else -> return null
        }
        if (hour !in 0..23 || minute !in 0..59) return null
        return resolveHour(hour, minute, ampm, dayPart(lower), wake, nowMinuteOfDay) to minute
    }

    private fun resolveHour(hour: Int, minute: Int, ampm: String?, part: Part?, wake: Boolean, nowMinuteOfDay: Int): Int {
        if (hour >= 13 || hour == 0) return hour
        if (ampm == "pm") return if (hour == 12) 12 else hour + 12
        if (ampm == "am") return if (hour == 12) 0 else hour
        return when (part) {
            Part.MORNING -> if (hour == 12) 0 else hour
            Part.AFTERNOON -> if (hour in 1..6) hour + 12 else hour
            Part.EVENING -> if (hour < 12) hour + 12 else hour
            Part.NIGHT -> when {
                hour == 12 -> 0
                hour >= 6 -> hour + 12
                else -> hour
            }
            null -> {
                val am = hour % 12
                if (wake) am else {
                    val pm = am + 12
                    val amWait = ((am * 60 + minute - nowMinuteOfDay) + 1440) % 1440
                    val pmWait = ((pm * 60 + minute - nowMinuteOfDay) + 1440) % 1440
                    if ((if (amWait == 0) 1440 else amWait) <= (if (pmWait == 0) 1440 else pmWait)) am else pm
                }
            }
        }
    }

    private fun label(text: String): String {
        val raw = LABEL_BEFORE.find(text)?.groupValues?.get(1)
            ?: LABEL_AFTER.find(text)?.groupValues?.get(1)
            ?: return ""
        val cleaned = raw.replace(LABEL_TAIL, "").trim().trimEnd('.', '!', '?', ',')
        if (cleaned.isEmpty() || cleaned.first().isDigit()) return ""
        return cleaned.take(80)
    }
}
