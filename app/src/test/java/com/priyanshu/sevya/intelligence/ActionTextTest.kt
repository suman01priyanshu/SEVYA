package com.priyanshu.sevya.intelligence

import org.junit.Assert.assertEquals
import org.junit.Test

class ActionTextTest {
    @Test fun durations() {
        assertEquals("45 second", ActionText.duration(45))
        assertEquals("1 minute", ActionText.duration(60))
        assertEquals("10 minute", ActionText.duration(600))
        assertEquals("1 ghanta 30 minute", ActionText.duration(5400))
        assertEquals("2 ghante", ActionText.duration(7200))
        assertEquals("1 ghanta 1 minute 1 second", ActionText.duration(3661))
        assertEquals("0 second", ActionText.duration(0))
        assertEquals("0 second", ActionText.duration(-5))
    }

    @Test fun clock() {
        assertEquals("6:30 AM", ActionText.clock(6, 30))
        assertEquals("12:00 AM", ActionText.clock(0, 0))
        assertEquals("12:05 PM", ActionText.clock(12, 5))
        assertEquals("6:00 PM", ActionText.clock(18, 0))
        assertEquals("11:59 PM", ActionText.clock(23, 59))
    }
}
