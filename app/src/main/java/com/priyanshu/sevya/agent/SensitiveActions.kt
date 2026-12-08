package com.priyanshu.sevya.agent

/**
 * Button labels that can trigger an external side effect (sending, paying, deleting, calling...).
 * The agent never taps these automatically. One list is shared by planning and execution and
 * covers English, Hinglish and Devanagari labels.
 */
object SensitiveActions {
    private val latin = Regex(
        "\\b(send|submit|pay|payment|buy|purchase|order|place order|delete|remove|transfer|confirm|post|publish|share|call|checkout|" +
            "bhejo|bhej do|bhejna|bhugtan|hatao|hata do|mitao|khareedo|kharido|order karo|transfer karo|confirm karo|share karo|call karo|post karo)\\b",
        RegexOption.IGNORE_CASE
    )

    // No word boundaries here: they are not reliable for Devanagari.
    private val devanagari = Regex(
        "भेज|भुगतान|पेमेंट|हटा|मिटा|खरीद|ऑर्डर|आर्डर|ट्रांसफर|कन्फर्म|पुष्टि|शेयर|कॉल|पोस्ट|पब्लिश|चेकआउट|डिलीट|सबमिट"
    )

    fun isSensitive(label: String?): Boolean {
        if (label.isNullOrBlank()) return false
        return latin.containsMatchIn(label) || devanagari.containsMatchIn(label)
    }
}
