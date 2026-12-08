package com.priyanshu.sevya.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeScreenTextTest {
    @Test fun readyShowsSystemReady() {
        assertEquals("System Ready", statusLabel("READY"))
        assertEquals("System Ready", statusLabel("● READY"))
    }

    @Test fun busyStatusIsTitleCased() {
        assertEquals("Listening · On-device", statusLabel("LISTENING · ON-DEVICE"))
        assertEquals("Speaking", statusLabel("SPEAKING"))
    }

    @Test fun bubbleShowsNewestAssistantLine() {
        val log = "SEVYA: Delhi mein 18°C hai.\n\nAap: delhi ka mausam\n\nSEVYA: Ji Priyanshu, boliye."
        assertEquals("Delhi mein 18°C hai.", latestAssistantLine(log))
    }

    @Test fun bubbleFallsBackToGreeting() {
        assertEquals("Namaste Priyanshu! Main SÉVYA hoon. Aaj kya karna hai?", latestAssistantLine("Aap: hello"))
    }
}
