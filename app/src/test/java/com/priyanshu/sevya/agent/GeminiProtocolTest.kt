package com.priyanshu.sevya.agent

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GeminiProtocolTest {
    private fun chunk(vararg parts: String, finish: String? = null): JSONObject {
        val arr = parts.joinToString(",")
        val fin = if (finish != null) ",\"finishReason\":\"$finish\"" else ""
        return JSONObject("{\"candidates\":[{\"content\":{\"role\":\"model\",\"parts\":[$arr]}$fin}]}")
    }
    private fun text(t: String) = "{\"text\":${JSONObject.quote(t)}}"

    @Test fun sseDataExtractsPayloadOnly() {
        assertEquals("{\"a\":1}", GeminiProtocol.sseData("data: {\"a\":1}"))
        assertEquals("{\"a\":1}", GeminiProtocol.sseData("data:{\"a\":1}"))
        assertNull(GeminiProtocol.sseData(""))
        assertNull(GeminiProtocol.sseData(": keep-alive"))
        assertNull(GeminiProtocol.sseData("data: [DONE]"))
        assertNull(GeminiProtocol.sseData("event: message"))
    }

    @Test fun textChunksAreJoinedWithoutLosingSpaces() {
        val acc = GeminiProtocol.Accumulator()
        assertEquals("Namaste", acc.add(chunk(text("Namaste"))))
        assertEquals(" Priyanshu", acc.add(chunk(text(" Priyanshu"))))
        assertEquals("\n\n", acc.add(chunk(text("\n\n"))))
        acc.add(chunk(text("Kaise ho?"), finish = "STOP"))
        assertEquals("Namaste Priyanshu\n\nKaise ho?", acc.text)
        val reply = acc.reply()
        assertEquals("Namaste Priyanshu\n\nKaise ho?", reply.text)
        assertNull(reply.problem)
        assertTrue(reply.calls.isEmpty())
    }

    @Test fun functionCallIsCollectedWithArguments() {
        val acc = GeminiProtocol.Accumulator()
        acc.add(chunk("{\"functionCall\":{\"name\":\"set_timer\",\"args\":{\"seconds\":600,\"label\":\"chai\"}}}", finish = "STOP"))
        val reply = acc.reply()
        assertEquals("", reply.text)
        assertNull(reply.problem)
        assertEquals(1, reply.calls.size)
        assertEquals("set_timer", reply.calls[0].name)
        assertEquals(600, reply.calls[0].args.optInt("seconds"))
        assertEquals("chai", reply.calls[0].args.optString("label"))
    }

    @Test fun textAndCallInOneChunk() {
        val acc = GeminiProtocol.Accumulator()
        acc.add(chunk(text("Theek hai."), "{\"functionCall\":{\"name\":\"torch\",\"args\":{\"state\":\"on\"}}}"))
        val reply = acc.reply()
        assertEquals("Theek hai.", reply.text)
        assertEquals("torch", reply.calls.single().name)
    }

    @Test fun callWithoutArgsGetsEmptyObject() {
        val acc = GeminiProtocol.Accumulator()
        acc.add(chunk("{\"functionCall\":{\"name\":\"torch\"}}"))
        assertNotNull(acc.reply().calls.single().args)
    }

    @Test fun thoughtPartsAreIgnored() {
        val acc = GeminiProtocol.Accumulator()
        acc.add(chunk("{\"text\":\"thinking...\",\"thought\":true}", text("Hello")))
        assertEquals("Hello", acc.reply().text)
    }

    @Test fun callsAreCapped() {
        val acc = GeminiProtocol.Accumulator()
        val one = "{\"functionCall\":{\"name\":\"torch\",\"args\":{\"state\":\"on\"}}}"
        acc.add(chunk(*Array(9) { one }))
        assertEquals(GeminiProtocol.MAX_CALLS, acc.reply().calls.size)
    }

    @Test fun blockedPromptBecomesAProblem() {
        val acc = GeminiProtocol.Accumulator()
        acc.add(JSONObject("{\"promptFeedback\":{\"blockReason\":\"SAFETY\"}}"))
        val reply = acc.reply()
        assertNotNull(reply.problem)
        assertTrue(reply.text.contains("SAFETY"))
    }

    @Test fun emptyAnswersGetSpecificMessages() {
        assertTrue(GeminiProtocol.emptyMessage(null, "MAX_TOKENS").contains("MAX_TOKENS"))
        assertTrue(GeminiProtocol.emptyMessage(null, "STOP").contains("khaali"))
        assertTrue(GeminiProtocol.emptyMessage(null, null).contains("khaali"))
        val acc = GeminiProtocol.Accumulator()
        acc.add(chunk(finish = "STOP"))
        assertNotNull(acc.reply().problem)
    }

    @Test fun wholeResponseWorksLikeOneChunk() {
        val acc = GeminiProtocol.Accumulator()
        acc.add(JSONObject("{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"Hi\"}]},\"finishReason\":\"STOP\"}],\"usageMetadata\":{}}"))
        assertEquals("Hi", acc.reply().text)
    }

    @Test fun errorMessagesAreMapped() {
        assertTrue(GeminiProtocol.errorMessage(429, "").contains("limit"))
        assertTrue(GeminiProtocol.errorMessage(503, "").contains("busy"))
        assertTrue(GeminiProtocol.errorMessage(404, "").contains("model"))
        val withDetail = GeminiProtocol.errorMessage(400, "{\"error\":{\"message\":\"API key not valid\"}}")
        assertTrue(withDetail.contains("API key not valid"))
        assertTrue(GeminiProtocol.errorMessage(418, "not json").contains("418"))
        assertTrue(GeminiProtocol.errorMessage(400, "x".repeat(2000)).length <= 500)
    }

    @Test fun bodyHasSystemPromptContextAndRecentHistory() {
        val history = JSONArray()
        for (i in 0 until 20) {
            history.put(JSONObject().put("role", if (i % 2 == 0) "user" else "model")
                .put("parts", JSONArray().put(JSONObject().put("text", "m$i"))))
        }
        val body = GeminiProtocol.buildBody(history, "kal ka plan", "Live phone context:\n- Battery: 50%", withTools = false)
        val system = body.getJSONObject("system_instruction").getJSONArray("parts").getJSONObject(0).getString("text")
        assertTrue(system.startsWith("You are SÉVYA"))
        assertTrue(system.contains("Battery: 50%"))
        val contents = body.getJSONArray("contents")
        assertEquals(13, contents.length())
        assertEquals("m8", contents.getJSONObject(0).getJSONArray("parts").getJSONObject(0).getString("text"))
        val last = contents.getJSONObject(12)
        assertEquals("user", last.getString("role"))
        assertEquals("kal ka plan", last.getJSONArray("parts").getJSONObject(0).getString("text"))
        assertFalse(body.has("tools"))
    }

    @Test fun toolsAreDeclaredOnlyWhenAsked() {
        val body = GeminiProtocol.buildBody(JSONArray(), "hi", "", withTools = true)
        val decls = body.getJSONArray("tools").getJSONObject(0).getJSONArray("functionDeclarations")
        val names = (0 until decls.length()).map { decls.getJSONObject(it).getString("name") }
        assertEquals(listOf("set_timer", "set_alarm", "send_whatsapp", "torch", "volume", "open_app"), names)
        // calls and SMS stay out on purpose
        assertFalse(names.any { it.contains("call") || it.contains("sms") })
        for (i in 0 until decls.length()) {
            val params = decls.getJSONObject(i).getJSONObject("parameters")
            assertEquals("OBJECT", params.getString("type"))
            assertTrue(params.getJSONArray("required").length() >= 1)
        }
    }

    @Test fun urls() {
        assertEquals(
            "https://generativelanguage.googleapis.com/v1beta/models/m1:streamGenerateContent?alt=sse",
            GeminiProtocol.streamUrl("m1")
        )
        assertTrue(GeminiProtocol.generateUrl("m1").endsWith("m1:generateContent"))
    }
}
