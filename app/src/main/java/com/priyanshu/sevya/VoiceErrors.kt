package com.priyanshu.sevya

/** Plain-language reasons for the numeric errors of Android's SpeechRecognizer. */
object VoiceErrors {
    /** Nobody spoke, or nothing could be made out: normal, retry quietly. */
    fun isQuiet(code: Int) = code == 6 || code == 7

    /** The phone's offline voice pack for the chosen language is missing. */
    fun isLanguageProblem(code: Int) = code == 12 || code == 13

    /** The online service could not be reached. */
    fun isOnlineProblem(code: Int) = code == 1 || code == 2 || code == 4 || code == 10 || code == 11

    fun message(code: Int): String = when (code) {
        1, 2 -> "Internet ki dikkat ki wajah se awaaz samajh nahi paayi."
        3 -> "Microphone se awaaz nahi aa rahi. Koi aur app mic use kar rahi ho sakti hai."
        4, 11 -> "Google ki voice service abhi jawab nahi de rahi."
        5 -> "Voice recognition mein dikkat aayi."
        6 -> "Koi awaaz nahi suni."
        7 -> "Awaaz samajh nahi aayi."
        8 -> "Voice recognition abhi busy hai."
        9 -> "Microphone ki permission nahi hai."
        10 -> "Voice service par abhi bahut zyada requests hain."
        12, 13 -> "Is bhasha ka offline voice pack phone mein nahi hai."
        else -> "Voice recognition error ($code)."
    }

    /** Short text for the status pill. */
    fun status(code: Int): String = when {
        isQuiet(code) -> "DID NOT HEAR YOU"
        isLanguageProblem(code) -> "VOICE PACK MISSING"
        isOnlineProblem(code) -> "VOICE SERVICE OFFLINE"
        code == 3 -> "MICROPHONE BUSY"
        code == 9 -> "MIC PERMISSION NEEDED"
        else -> "VOICE ERROR $code"
    }
}
