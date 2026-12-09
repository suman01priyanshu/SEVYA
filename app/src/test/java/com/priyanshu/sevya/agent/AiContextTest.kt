package com.priyanshu.sevya.agent

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class AiContextTest {
    private val now = ZonedDateTime.of(2026, 12, 9, 14, 35, 0, 0, ZoneId.of("Asia/Kolkata"))

    @Test fun fullContext() {
        val text = AiContext.build(now, 80, true, "Sangrur 18°C, Partly Cloudy")
        assertEquals(
            "Live phone context (use it when relevant; do not repeat it unprompted):\n" +
                "- Now: Wednesday, 9 December 2026, 2:35 PM (Asia/Kolkata)\n" +
                "- Battery: 80% (charging)\n" +
                "- Weather: Sangrur 18°C, Partly Cloudy",
            text
        )
    }

    @Test fun missingPartsAreLeftOut() {
        val text = AiContext.build(now, null, false, null)
        assertTrue(text.contains("Now:"))
        assertFalse(text.contains("Battery"))
        assertFalse(text.contains("Weather"))
        assertFalse(AiContext.build(now, 20, false, "  ").contains("Weather"))
        assertTrue(AiContext.build(now, 20, false, null).contains("Battery: 20%\n").not())
    }

    @Test fun outOfRangeBatteryIsIgnored() {
        assertFalse(AiContext.build(now, -1, false, null).contains("Battery"))
        assertFalse(AiContext.build(now, 250, false, null).contains("Battery"))
    }
}
