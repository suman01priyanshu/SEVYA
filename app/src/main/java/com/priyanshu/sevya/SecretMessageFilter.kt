package com.priyanshu.sevya

/** Text that may hold a one-time code, PIN or password is never read aloud. */
object SecretMessageFilter {
    private val pattern = Regex(
        "otp|one.?time|password|passcode|pin|cvv|code|verification|ओटीपी|पासवर्ड|पिन|कोड|सीवीवी|वेरिफिकेशन|सत्यापन",
        RegexOption.IGNORE_CASE
    )

    fun looksSensitive(text: String): Boolean = pattern.containsMatchIn(text)
}
