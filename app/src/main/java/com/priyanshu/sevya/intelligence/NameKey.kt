package com.priyanshu.sevya.intelligence

/**
 * Spelling-insensitive key for matching a spoken name with a saved contact:
 * "Manpreet", "manprit" and "मनप्रीत" all give "manprit"; "Pooja" and "पूजा" both give "puja".
 */
object NameKey {
    fun of(name: String): String =
        Devanagari.toRoman(name).lowercase()
            .filter { it.isLetter() }
            .replace("ee", "i").replace("oo", "u").replace("aa", "a")
            .replace("ph", "f").replace("w", "v").replace("ngh", "nh")

    /** True when [query] is part of [contact] once both are reduced to keys. */
    fun matches(query: String, contact: String): Boolean {
        val q = of(query)
        return q.length >= 2 && of(contact).contains(q)
    }
}
