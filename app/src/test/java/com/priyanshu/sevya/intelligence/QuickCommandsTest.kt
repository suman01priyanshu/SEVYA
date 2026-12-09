package com.priyanshu.sevya.intelligence

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickCommandsTest {
    private val morning = 9 * 60      // 09:00
    private val evening = 19 * 60     // 19:00
    private fun parse(text: String, now: Int = morning) = QuickCommands.parse(text, now)

    // ---- timers

    @Test fun timerInMinutes() {
        assertEquals(QuickCommand.Timer(600, ""), parse("10 minute ka timer lagao"))
        assertEquals(QuickCommand.Timer(300, ""), parse("set a timer for 5 minutes"))
    }

    @Test fun timerWithNumberWordsAndHours() {
        assertEquals(QuickCommand.Timer(600, ""), parse("das minute ka timer"))
        assertEquals(QuickCommand.Timer(7200, ""), parse("do ghante ka timer lagao"))
        assertEquals(QuickCommand.Timer(5400, ""), parse("1 ghanta 30 minute ka timer"))
    }

    @Test fun halfAndOneAndHalfHour() {
        assertEquals(QuickCommand.Timer(1800, ""), parse("aadha ghanta timer lagao"))
        assertEquals(QuickCommand.Timer(5400, ""), parse("dedh ghanta ka timer"))
    }

    @Test fun reminderAfterDurationBecomesTimerWithLabel() {
        assertEquals(QuickCommand.Timer(600, "chai band karni hai"), parse("10 minute baad yaad dilana ki chai band karni hai"))
        assertEquals(QuickCommand.Timer(1200, "call mom"), parse("remind me to call mom in 20 minutes"))
    }

    @Test fun timerWithoutDurationAsksBack() {
        assertTrue(parse("timer lagao") is QuickCommand.Clarify)
    }

    @Test fun longTimersAreCapped() {
        assertEquals(QuickCommand.Timer(86400, ""), parse("500 ghante ka timer"))
    }

    // ---- alarms

    @Test fun morningAlarmByDayPart() {
        assertEquals(QuickCommand.Alarm(6, 0, ""), parse("kal subah 6 baje alarm lagao"))
        assertEquals(QuickCommand.Alarm(17, 0, ""), parse("shaam 5 baje alarm lagao"))
        assertEquals(QuickCommand.Alarm(14, 0, ""), parse("dopahar 2 baje ka alarm"))
        assertEquals(QuickCommand.Alarm(22, 0, ""), parse("raat 10 baje alarm"))
        assertEquals(QuickCommand.Alarm(2, 0, ""), parse("raat 2 baje alarm"))
    }

    @Test fun amPmAndColonTimes() {
        assertEquals(QuickCommand.Alarm(7, 30, ""), parse("alarm 7:30 am"))
        assertEquals(QuickCommand.Alarm(18, 0, ""), parse("set alarm for 6 pm"))
        assertEquals(QuickCommand.Alarm(0, 15, ""), parse("alarm 12:15 am"))
        assertEquals(QuickCommand.Alarm(12, 0, ""), parse("alarm 12 pm"))
        assertEquals(QuickCommand.Alarm(18, 45, ""), parse("alarm 18:45 lagao"))
    }

    @Test fun hindiFractionalClockTimes() {
        assertEquals(QuickCommand.Alarm(15, 30, ""), parse("saade 3 baje alarm lagao", 14 * 60))
        assertEquals(QuickCommand.Alarm(6, 15, ""), parse("savva 6 baje ka alarm", 5 * 60))
        assertEquals(QuickCommand.Alarm(5, 45, ""), parse("subah paune 6 baje alarm"))
        assertEquals(QuickCommand.Alarm(1, 30, ""), parse("raat dedh baje alarm"))
    }

    @Test fun plainBajeChoosesTheNextOccurrence() {
        // 09:00 now: "6 baje" next happens at 18:00; "10 baje" next happens at 10:00
        assertEquals(QuickCommand.Alarm(18, 0, ""), parse("6 baje alarm lagao", morning))
        assertEquals(QuickCommand.Alarm(10, 0, ""), parse("10 baje alarm lagao", morning))
        // 19:00 now: "8 baje" next happens at 20:00; "6 baje" next happens at 06:00
        assertEquals(QuickCommand.Alarm(20, 0, ""), parse("8 baje alarm lagao", evening))
        assertEquals(QuickCommand.Alarm(6, 0, ""), parse("6 baje alarm lagao", evening))
    }

    @Test fun wakeMeUpMeansMorning() {
        assertEquals(QuickCommand.Alarm(6, 0, ""), parse("mujhe 6 baje uthana", evening))
        assertEquals(QuickCommand.Alarm(5, 30, ""), parse("wake me up at 5:30", evening))
    }

    @Test fun alarmLabel() {
        assertEquals(QuickCommand.Alarm(18, 0, "gym jana hai"), parse("shaam 6 baje alarm lagao ki gym jana hai"))
    }

    @Test fun alarmWithoutTimeAsksBack() {
        assertTrue(parse("alarm lagao") is QuickCommand.Clarify)
    }

    @Test fun twentyFourHourValuesAreKept() {
        assertEquals(QuickCommand.Alarm(0, 5, ""), parse("alarm 0:05"))
        assertTrue(parse("alarm 25:99") is QuickCommand.Clarify)
    }

    // ---- torch and volume

    @Test fun torch() {
        assertEquals(QuickCommand.Torch(true), parse("torch on karo"))
        assertEquals(QuickCommand.Torch(true), parse("torch chalu karo"))
        assertEquals(QuickCommand.Torch(false), parse("torch band karo"))
        assertEquals(QuickCommand.Torch(false), parse("turn off the flashlight"))
        assertEquals(QuickCommand.Torch(null), parse("torch"))
    }

    @Test fun volume() {
        assertEquals(QuickCommand.Volume(VolumeAction.UP), parse("volume badhao"))
        assertEquals(QuickCommand.Volume(VolumeAction.DOWN), parse("awaaz kam karo"))
        assertEquals(QuickCommand.Volume(VolumeAction.MUTE), parse("mute karo"))
        assertEquals(QuickCommand.Volume(VolumeAction.MAX), parse("volume full karo"))
        assertEquals(QuickCommand.Volume(VolumeAction.SET, 40), parse("volume 40 percent kar do"))
        assertEquals(QuickCommand.Volume(VolumeAction.SET, 100), parse("set volume to 250%"))
    }

    @Test fun questionsAboutTorchAndVolumeGoToTheAi() {
        assertNull(parse("olympic torch ka itihaas kya hai"))
        assertNull(parse("what is the speed of sound in water, explain it in detail please for me today"))
        assertNull(parse("kya volume badhana safe hai"))
    }

    // ---- WhatsApp

    @Test fun whatsappHindiForm() {
        assertEquals(QuickCommand.WhatsApp("Rahul", "hello kaise ho"), parse("Rahul ko whatsapp karo hello kaise ho"))
        assertEquals(QuickCommand.WhatsApp("mummy", "main late aaunga"), parse("mummy ko whatsapp par bolo ki main late aaunga"))
        assertEquals(QuickCommand.WhatsApp("Rahul Sharma", ""), parse("Rahul Sharma ko whatsapp karo"))
    }

    @Test fun whatsappEnglishForm() {
        assertEquals(QuickCommand.WhatsApp("Rahul", "hello there"), parse("send whatsapp message to Rahul saying hello there"))
        assertEquals(QuickCommand.WhatsApp("mom", "running late"), parse("send a whatsapp to mom: running late"))
        assertEquals(QuickCommand.WhatsApp("Rahul", ""), parse("open whatsapp chat with Rahul"))
    }

    @Test fun whatsappMessageKeepsOriginalCase() {
        val c = parse("Priya ko whatsapp karo Happy Birthday!") as QuickCommand.WhatsApp
        assertEquals("Happy Birthday!", c.message)
    }

    @Test fun plainWhatsappWordIsNotACommand() {
        assertNull(parse("whatsapp kholo"))
        assertNull(parse("whatsapp kya hai"))
    }

    // ---- everything else goes to the AI

    @Test fun ordinaryQuestionsReturnNull() {
        assertNull(parse("aaj ka mausam kaisa hai"))
        assertNull(parse("tum kaun ho"))
        assertNull(parse(""))
        assertNull(parse("   "))
    }

    @Test fun durationParserIgnoresPlainNumbers() {
        assertNull(QuickCommands.durationSeconds("6 baje"))
        assertEquals(90, QuickCommands.durationSeconds("1 minute 30 second"))
    }
}
