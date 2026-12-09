package com.priyanshu.sevya

import org.junit.Assert.assertEquals
import org.junit.Test

class SpeechChunksTest {
    @Test fun waitsForTheEndOfASentence() {
        assertEquals(emptyList<String>() to 0, SpeechChunks.next("Namaste Priyan", 0, false))
    }

    @Test fun speaksCompleteSentencesAsTheyArrive() {
        val text1 = "Namaste Priyanshu. Aaj mausam"
        val (chunks1, upTo1) = SpeechChunks.next(text1, 0, false)
        assertEquals(listOf("Namaste Priyanshu."), chunks1)
        val text2 = "Namaste Priyanshu. Aaj mausam accha hai! Bahar"
        val (chunks2, upTo2) = SpeechChunks.next(text2, upTo1, false)
        assertEquals(listOf("Aaj mausam accha hai!"), chunks2)
        val (chunks3, upTo3) = SpeechChunks.next(text2 + " jaoge?", upTo2, true)
        assertEquals(listOf("Bahar jaoge?"), chunks3)
        assertEquals((text2 + " jaoge?").length, upTo3)
    }

    @Test fun severalSentencesAtOnceAreOneChunk() {
        val (chunks, upTo) = SpeechChunks.next("Ek. Do. Teen. Char", 0, false)
        assertEquals(listOf("Ek. Do. Teen."), chunks)
        assertEquals("Ek. Do. Teen.".length, upTo)
    }

    @Test fun decimalPointsAndTrailingDotsDoNotCut() {
        assertEquals(emptyList<String>() to 0, SpeechChunks.next("Temperature 18.5", 0, false))
        assertEquals(emptyList<String>() to 0, SpeechChunks.next("Temperature 18.", 0, false))
        val (chunks, _) = SpeechChunks.next("Temperature 18.5 degree hai. Aur", 0, false)
        assertEquals(listOf("Temperature 18.5 degree hai."), chunks)
    }

    @Test fun hindiDandaAndNewlinesEndSentences() {
        assertEquals(listOf("नमस्ते प्रियांशु।"), SpeechChunks.next("नमस्ते प्रियांशु। आज", 0, false).first)
        assertEquals(listOf("Pehli line"), SpeechChunks.next("Pehli line\nDusri", 0, false).first)
    }

    @Test fun veryLongSentenceIsCutAtAComma() {
        val long = "a".repeat(60) + ", " + "b".repeat(60) + " baaki"
        val (chunks, _) = SpeechChunks.next(long, 0, false)
        assertEquals(listOf("a".repeat(60) + ","), chunks)
    }

    @Test fun finalReturnsEverythingLeft() {
        val text = "Pehla. baaki sab"
        assertEquals(listOf("baaki sab") to text.length, SpeechChunks.next(text, 7, true))
        assertEquals(emptyList<String>() to 5, SpeechChunks.next("Hello", 5, true))
        assertEquals(emptyList<String>() to 3, SpeechChunks.next("Hi.", 99, true))
    }

    @Test fun errorDescriptions() {
        assertEquals(true, VoiceErrors.isQuiet(7))
        assertEquals(true, VoiceErrors.isLanguageProblem(13))
        assertEquals(true, VoiceErrors.isOnlineProblem(2))
        assertEquals(false, VoiceErrors.isOnlineProblem(7))
        assertEquals("DID NOT HEAR YOU", VoiceErrors.status(6))
        assertEquals("VOICE ERROR 5", VoiceErrors.status(5))
        assertEquals(true, VoiceErrors.message(9).contains("permission"))
        assertEquals(true, VoiceErrors.message(99).contains("99"))
    }
}
