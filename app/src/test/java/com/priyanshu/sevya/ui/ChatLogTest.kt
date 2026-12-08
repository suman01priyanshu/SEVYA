package com.priyanshu.sevya.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatLogTest {
    @Test fun userLinesBecomeUserBubbles() {
        val m = ChatLog.fromLogLine("Aap: kya time hua hai", 5L)
        assertTrue(m.fromUser)
        assertEquals("kya time hua hai", m.text)
        assertEquals(5L, m.timeMs)
    }

    @Test fun assistantAndOtherLinesBecomeAssistantBubbles() {
        val reply = ChatLog.fromLogLine("SEVYA: Ji Priyanshu, boliye.", 1L)
        assertFalse(reply.fromUser)
        assertEquals("Ji Priyanshu, boliye.", reply.text)
        val ocr = ChatLog.fromLogLine("OCR TEXT:\nHello", 1L)
        assertFalse(ocr.fromUser)
        assertEquals("OCR TEXT:\nHello", ocr.text)
    }

    @Test fun veryLongTextIsShortened() {
        val m = ChatLog.fromLogLine("SEVYA: " + "x".repeat(10_000), 1L)
        assertEquals(4000, m.text.length)
    }

    @Test fun roundTripKeepsOrderAndSkipsWeatherCards() {
        val messages = listOf(
            ChatMessage(true, "hello", 1L),
            ChatMessage(false, "", 2L, weather = WeatherUi()),
            ChatMessage(false, "namaste \"Priyanshu\"\nline two", 3L)
        )
        val decoded = ChatLog.decode(ChatLog.encode(messages))
        assertEquals(2, decoded.size)
        assertEquals(messages[0], decoded[0])
        assertEquals(messages[2], decoded[1])
    }

    @Test fun badOrEmptyJsonGivesAnEmptyList() {
        assertTrue(ChatLog.decode(null).isEmpty())
        assertTrue(ChatLog.decode("").isEmpty())
        assertTrue(ChatLog.decode("not json").isEmpty())
        assertTrue(ChatLog.decode("{\"a\":1}").isEmpty())
    }
}
