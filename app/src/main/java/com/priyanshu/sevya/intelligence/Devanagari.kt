package com.priyanshu.sevya.intelligence

import java.text.Normalizer

/**
 * The phone's Hindi speech recognition writes what you say in Devanagari ("अलार्म लगाओ"), but SÉVYA's local
 * commands are written in Roman letters ("alarm lagao"). [toRoman] converts word by word, so the number of
 * words never changes, and leaves Roman text untouched.
 */
object Devanagari {
    private const val NUKTA = '़'
    private const val HALANT = '्'

    fun containsDevanagari(text: String): Boolean = text.any { it in 'ऀ'..'ॿ' }

    fun toRoman(text: String): String {
        if (!containsDevanagari(text)) return text
        val out = StringBuilder()
        val run = StringBuilder()
        fun flush() {
            if (run.isNotEmpty()) { out.append(word(run.toString())); run.setLength(0) }
        }
        for (c in text) {
            when {
                c in '०'..'९' -> { flush(); out.append('0' + (c - '०')) }
                c == '।' -> { flush(); out.append('.') }
                c in 'ऀ'..'ॿ' || c == '‍' || c == '‌' -> run.append(c)
                else -> { flush(); out.append(c) }
            }
        }
        flush()
        return out.toString()
    }

    private fun strip(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFD).filter { it != NUKTA && it != '‍' && it != '‌' }

    private fun word(raw: String): String {
        val key = strip(raw)
        return WORDS[key] ?: transliterate(key)
    }

    private val CONSONANTS = mapOf(
        'क' to "k", 'ख' to "kh", 'ग' to "g", 'घ' to "gh", 'ङ' to "n",
        'च' to "ch", 'छ' to "chh", 'ज' to "j", 'झ' to "jh", 'ञ' to "n",
        'ट' to "t", 'ठ' to "th", 'ड' to "d", 'ढ' to "dh", 'ण' to "n",
        'त' to "t", 'थ' to "th", 'द' to "d", 'ध' to "dh", 'न' to "n",
        'प' to "p", 'फ' to "ph", 'ब' to "b", 'भ' to "bh", 'म' to "m",
        'य' to "y", 'र' to "r", 'ल' to "l", 'व' to "v", 'श' to "sh", 'ष' to "sh", 'स' to "s", 'ह' to "h",
        'ळ' to "l"
    )
    private val VOWELS = mapOf(
        'अ' to "a", 'आ' to "a", 'इ' to "i", 'ई' to "i", 'उ' to "u", 'ऊ' to "u", 'ऋ' to "ri",
        'ए' to "e", 'ऐ' to "ai", 'ओ' to "o", 'औ' to "au", 'ऑ' to "o", 'ऍ' to "e"
    )
    private val MATRAS = mapOf(
        'ा' to "a", 'ि' to "i", 'ी' to "i", 'ु' to "u", 'ू' to "u", 'ृ' to "ri",
        'े' to "e", 'ै' to "ai", 'ो' to "o", 'ौ' to "au", 'ॉ' to "o", 'ॅ' to "e"
    )
    private const val INHERENT = "\u0000"

    private class Token(val consonants: String, var vowel: String?)

    /** Rule based fallback for names and unknown words: long vowels become short, and the silent "a" is dropped. */
    internal fun transliterate(word: String): String {
        val tokens = mutableListOf<Token>()
        var i = 0
        while (i < word.length) {
            val c = word[i]
            val base = CONSONANTS[c]
            when {
                base != null -> {
                    var cluster = base
                    var j = i + 1
                    var vowel: String? = INHERENT
                    while (j < word.length) {
                        val d = word[j]
                        if (d == HALANT) {
                            val next = word.getOrNull(j + 1)?.let { CONSONANTS[it] }
                            if (next != null) { cluster += next; j += 2; continue }
                            vowel = null; j++; break
                        }
                        val matra = MATRAS[d]
                        if (matra != null) { vowel = matra; j++ }
                        break
                    }
                    tokens += Token(cluster.replace("jn", "gy"), vowel)
                    i = j
                }
                c in VOWELS -> { tokens += Token("", VOWELS.getValue(c)); i++ }
                c == 'ं' || c == 'ँ' -> {
                    val next = word.getOrNull(i + 1)
                    tokens += Token(if (next != null && next in "पफबभम") "m" else "n", null)
                    i++
                }
                c == 'ः' -> { tokens += Token("h", null); i++ }
                else -> i++
            }
        }
        // Silent "a": drop it at the end of a word and between two syllables (हरप्रीत -> harpreet).
        fun hasVowel(t: Token?) = t != null && t.vowel != null
        for (index in tokens.indices.reversed()) {
            val token = tokens[index]
            if (token.vowel != INHERENT) continue
            val last = index == tokens.lastIndex
            val drop = if (last) index > 0 else
                index > 0 && hasVowel(tokens[index - 1]) && hasVowel(tokens[index + 1])
            if (drop) token.vowel = null
        }
        return buildString {
            for (t in tokens) { append(t.consonants); append(if (t.vowel == INHERENT) "a" else t.vowel ?: "") }
        }
    }

    private val WORDS: Map<String, String> = mapOf(
        // commands
        "अलार्म" to "alarm", "टाइमर" to "timer", "रिमाइंडर" to "reminder", "रिमाइंड" to "remind",
        "मिनट" to "minute", "मिनिट" to "minute", "घंटा" to "ghanta", "घंटे" to "ghante", "घण्टा" to "ghanta", "घण्टे" to "ghante",
        "सेकंड" to "second", "सेकेंड" to "second", "सेकण्ड" to "second",
        "बजे" to "baje", "सुबह" to "subah", "शाम" to "shaam", "दोपहर" to "dopahar", "रात" to "raat",
        "कल" to "kal", "आज" to "aaj", "बाद" to "baad", "आधा" to "aadha", "आधे" to "aadhe", "डेढ" to "dedh", "ढाई" to "dhai",
        "साढे" to "saade", "सवा" to "sava", "पौने" to "paune",
        "लगाओ" to "lagao", "लगा" to "laga", "लगाना" to "lagana", "लगाइए" to "lagao", "करो" to "karo", "कर" to "kar",
        "करना" to "karna", "भेजो" to "bhejo", "भेज" to "bhej", "बोलो" to "bolo", "बोल" to "bol", "खोलो" to "kholo", "खोल" to "khol",
        "बंद" to "band", "बन्द" to "band", "चालू" to "chalu", "चलाओ" to "chalao", "चला" to "chala",
        "बढाओ" to "badhao", "बढा" to "badha", "घटाओ" to "ghatao", "कम" to "kam", "ज्यादा" to "zyada", "तेज" to "tez", "धीरे" to "dheere",
        "उठाना" to "uthana", "उठा" to "utha", "जगाना" to "jagana", "जगाओ" to "jagao", "याद" to "yaad", "दिलाना" to "dilana",
        "दिलाओ" to "dilao", "सेट" to "set", "सुनो" to "suno", "बताओ" to "batao", "बता" to "bata", "सर्च" to "search",
        // things
        "व्हाट्सएप" to "whatsapp", "व्हाट्सऐप" to "whatsapp", "वॉट्सऐप" to "whatsapp", "वाट्सएप" to "whatsapp",
        "व्हाट्सअप" to "whatsapp", "वाट्सअप" to "whatsapp", "व्हॉट्सएप" to "whatsapp", "व्हाट्सएप्प" to "whatsapp",
        "वॉट्सएप" to "whatsapp", "वॉट्सअप" to "whatsapp", "व्हॉट्सऐप" to "whatsapp",
        "टॉर्च" to "torch", "टार्च" to "torch", "टोर्च" to "torch", "फ्लैशलाइट" to "flashlight", "फ्लैश" to "flash",
        "वॉल्यूम" to "volume", "वोल्यूम" to "volume", "वॉल्युम" to "volume", "म्यूट" to "mute", "आवाज" to "awaaz",
        "फुल" to "full", "मैक्स" to "max", "प्रतिशत" to "percent", "परसेंट" to "percent", "पर्सेंट" to "percent",
        "ऑन" to "on", "ऑफ" to "off", "मैसेज" to "message", "मेसेज" to "message", "मैसेज" to "message", "कॉल" to "call",
        "फोन" to "phone", "एसएमएस" to "sms", "मौसम" to "mausam", "खबर" to "khabar", "गूगल" to "google", "यूट्यूब" to "youtube",
        "इंस्टाग्राम" to "instagram", "कैमरा" to "camera", "सेव्या" to "sevya", "सेविया" to "sevya", "सेवा" to "sewa",
        "मम्मी" to "mummy", "पापा" to "papa", "भैया" to "bhaiya", "दीदी" to "didi",
        // small words
        "को" to "ko", "का" to "ka", "की" to "ki", "के" to "ke", "लिए" to "liye", "मेरे" to "mere", "मुझे" to "mujhe",
        "में" to "mein", "मैं" to "main", "है" to "hai", "हैं" to "hain", "हो" to "ho", "क्या" to "kya", "कैसे" to "kaise",
        "और" to "aur", "नहीं" to "nahi", "हाँ" to "haan", "हां" to "haan", "पर" to "par", "पे" to "pe", "से" to "se",
        "तुम" to "tum", "आप" to "aap", "यह" to "yeh", "वह" to "woh", "ये" to "ye", "वो" to "wo",
        // numbers
        "एक" to "ek", "दो" to "do", "तीन" to "teen", "चार" to "char", "पांच" to "paanch", "पाँच" to "paanch",
        "छह" to "chhe", "छः" to "chhe", "छे" to "chhe", "सात" to "saat", "आठ" to "aath", "नौ" to "nau", "दस" to "das",
        "ग्यारह" to "gyarah", "बारह" to "barah", "पंद्रह" to "pandrah", "पन्द्रह" to "pandrah", "बीस" to "bees",
        "पच्चीस" to "pachis", "तीस" to "tees", "चालीस" to "chalis", "पैंतालीस" to "paintalis", "पचास" to "pachas", "साठ" to "saath"
    ).mapKeys { strip(it.key) }

}
