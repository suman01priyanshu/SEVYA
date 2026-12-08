package com.priyanshu.sevya

import org.junit.Assert.assertEquals
import org.junit.Test

class SpeechTextTest {
    private fun speak(s: String) = SpeechText.forSpeech(s)

    @Test fun boldAndItalicMarkersAreRemoved() {
        assertEquals("Hello world.", speak("**Hello** *world*"))
        assertEquals("नमस्ते दोस्त.", speak("नमस्ते **दोस्त**"))
    }

    @Test fun headingsAndBulletsBecomeSentences() {
        assertEquals("Title. one. two.", speak("# Title\n- one\n* two"))
    }

    @Test fun linksKeepTheirTextAndBareUrlsBecomeLink() {
        assertEquals("Check this now.", speak("Check [this](https://x.com/a) now"))
        assertEquals("Visit link today.", speak("Visit https://example.com/page today"))
    }

    @Test fun emojiAreDropped() {
        assertEquals("Great job.", speak("Great \uD83D\uDE00\uD83D\uDC4D job"))
    }

    @Test fun codeIsNotReadAloud() {
        assertEquals("use ls -l now.", speak("use `ls -l` now"))
        assertEquals("Done.", speak("```kotlin\nval x = 1\n``` Done"))
    }

    @Test fun plainTextIsKept() {
        assertEquals("Abhi 3:45 PM hua hai.", speak("Abhi 3:45 PM hua hai."))
        assertEquals("snake_case stays.", speak("snake_case stays"))
        assertEquals("", speak("   "))
    }

    @Test fun hindiSentenceEndingIsKept() {
        assertEquals("ठीक है\u0964", speak("ठीक है\u0964"))
    }
}
