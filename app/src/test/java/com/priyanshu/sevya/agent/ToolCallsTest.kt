package com.priyanshu.sevya.agent

import com.priyanshu.sevya.intelligence.QuickCommand
import com.priyanshu.sevya.intelligence.VolumeAction
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ToolCallsTest {
    private fun call(name: String, args: String) = ToolCall(name, JSONObject(args))
    private fun parse(name: String, args: String) = ToolCalls.parse(call(name, args))

    @Test fun timer() {
        assertEquals(QuickCommand.Timer(600, "chai"), parse("set_timer", "{\"seconds\":600,\"label\":\"chai\"}"))
        assertEquals(QuickCommand.Timer(90, ""), parse("set_timer", "{\"seconds\":\"90\"}"))
        assertEquals(QuickCommand.Timer(120, ""), parse("set_timer", "{\"seconds\":120.0}"))
        assertEquals(QuickCommand.Timer(86400, ""), parse("set_timer", "{\"seconds\":9999999}"))
        assertNull(parse("set_timer", "{\"seconds\":0}"))
        assertNull(parse("set_timer", "{\"seconds\":-5}"))
        assertNull(parse("set_timer", "{}"))
        assertNull(parse("set_timer", "{\"seconds\":\"soon\"}"))
    }

    @Test fun alarm() {
        assertEquals(QuickCommand.Alarm(6, 30, "gym"), parse("set_alarm", "{\"hour\":6,\"minute\":30,\"label\":\"gym\"}"))
        assertEquals(QuickCommand.Alarm(7, 0, ""), parse("set_alarm", "{\"hour\":7}"))
        assertNull(parse("set_alarm", "{\"hour\":24,\"minute\":0}"))
        assertNull(parse("set_alarm", "{\"hour\":6,\"minute\":60}"))
        assertNull(parse("set_alarm", "{\"minute\":10}"))
    }

    @Test fun whatsapp() {
        assertEquals(QuickCommand.WhatsApp("Rahul", "hi"), parse("send_whatsapp", "{\"contact\":\" Rahul \",\"message\":\"hi\"}"))
        assertEquals(QuickCommand.WhatsApp("Rahul", ""), parse("send_whatsapp", "{\"contact\":\"Rahul\"}"))
        assertNull(parse("send_whatsapp", "{\"message\":\"hi\"}"))
        assertNull(parse("send_whatsapp", "{\"contact\":\"  \"}"))
    }

    @Test fun torchAndVolume() {
        assertEquals(QuickCommand.Torch(true), parse("torch", "{\"state\":\"on\"}"))
        assertEquals(QuickCommand.Torch(false), parse("torch", "{\"state\":\"OFF\"}"))
        assertEquals(QuickCommand.Torch(null), parse("torch", "{\"state\":\"toggle\"}"))
        assertNull(parse("torch", "{\"state\":\"strobe\"}"))
        assertEquals(QuickCommand.Volume(VolumeAction.UP), parse("volume", "{\"action\":\"up\"}"))
        assertEquals(QuickCommand.Volume(VolumeAction.SET, 100), parse("volume", "{\"action\":\"set\",\"percent\":500}"))
        assertEquals(QuickCommand.Volume(VolumeAction.SET, 30), parse("volume", "{\"action\":\"set\",\"percent\":30}"))
        assertNull(parse("volume", "{\"action\":\"set\"}"))
        assertNull(parse("volume", "{\"action\":\"explode\"}"))
    }

    @Test fun openApp() {
        assertEquals(QuickCommand.OpenApp("YouTube"), parse("open_app", "{\"name\":\"YouTube\"}"))
        assertNull(parse("open_app", "{\"name\":\"\"}"))
    }

    @Test fun unknownToolsAreDropped() {
        assertNull(parse("make_call", "{\"number\":\"100\"}"))
        assertNull(parse("send_sms", "{\"number\":\"100\",\"text\":\"hi\"}"))
        assertNull(parse("delete_everything", "{}"))
        val all = ToolCalls.parseAll(listOf(call("torch", "{\"state\":\"on\"}"), call("make_call", "{}"), call("torch", "{\"state\":\"off\"}")))
        assertEquals(listOf(QuickCommand.Torch(true), QuickCommand.Torch(false)), all)
    }

    @Test fun longTextsAreCut() {
        val c = parse("send_whatsapp", "{\"contact\":\"" + "a".repeat(200) + "\",\"message\":\"" + "b".repeat(2000) + "\"}") as QuickCommand.WhatsApp
        assertEquals(60, c.contact.length)
        assertEquals(500, c.message.length)
    }
}
