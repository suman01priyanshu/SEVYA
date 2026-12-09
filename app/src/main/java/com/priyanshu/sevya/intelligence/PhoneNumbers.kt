package com.priyanshu.sevya.intelligence

object PhoneNumbers {
    /**
     * Turns a number as stored in the phone book into the digits-only form wa.me wants
     * (country code included, no plus sign). Returns null if it cannot be a phone number.
     */
    fun forWhatsApp(raw: String, defaultCountry: String = "91"): String? {
        val trimmed = raw.trim()
        var digits = trimmed.filter { it.isDigit() }
        if (digits.isEmpty()) return null
        if (!trimmed.startsWith("+")) {
            if (digits.startsWith("00")) digits = digits.removePrefix("00")
            else if (digits.startsWith("0") && digits.length == 11) digits = defaultCountry + digits.drop(1)
            else if (digits.length == 10) digits = defaultCountry + digits
        }
        return digits.takeIf { it.length in 8..15 }
    }

    fun whatsAppUrl(number: String, message: String): String {
        val base = "https://wa.me/$number"
        if (message.isBlank()) return base
        return base + "?text=" + java.net.URLEncoder.encode(message.trim(), "UTF-8").replace("+", "%20")
    }
}
