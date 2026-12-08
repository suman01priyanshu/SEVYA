package com.priyanshu.sevya.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UiTextTest {
    @Test fun statusTitles() {
        assertEquals("System Ready", UiText.statusTitle("READY"))
        assertEquals("System Ready", UiText.statusTitle(""))
        assertEquals("Thinking", UiText.statusTitle("THINKING"))
        assertEquals("Listening · On-device", UiText.statusTitle("LISTENING · ON-DEVICE"))
    }

    @Test fun readyDetection() {
        assertTrue(UiText.isReady("READY"))
        assertTrue(UiText.isReady(" ready "))
        assertFalse(UiText.isReady("SPEAKING"))
    }

    @Test fun networkRates() {
        assertEquals("512 B/s", UiText.rate(512))
        assertEquals("12.6 KB/s", UiText.rate(12_902))
        assertEquals("2.0 MB/s", UiText.rate(2L * 1024 * 1024))
    }

    @Test fun weatherCodesHaveTextAndIcons() {
        assertEquals("Partly Cloudy", WeatherCodes.describe(2))
        assertEquals("Clear Sky", WeatherCodes.describe(0))
        assertEquals("Unknown", WeatherCodes.describe(1234))
        for (code in listOf(0, 1, 2, 3, 45, 51, 61, 71, 80, 85, 95, 99, 1234)) {
            assertTrue(WeatherCodes.emoji(code, true).isNotBlank())
            assertTrue(WeatherCodes.emoji(code, false).isNotBlank())
        }
    }
}
