package com.priyanshu.sevya.agent

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LLMResponseValidatorTest {
    @Test fun planWithOnlySomeFieldsIsValid() {
        val result = LLMResponseValidator.validate("""[{"action":"open_app","package":"com.android.chrome","label":"Chrome"}]""")
        assertTrue(result.errors.toString(), result.isValid)
        val action = result.actions.single()
        assertEquals("com.android.chrome", action.packageName)
        assertEquals("Chrome", action.label)
        assertNull(action.text)
        assertNull(action.direction)
    }

    @Test fun fencedJsonIsAccepted() {
        val result = LLMResponseValidator.validate("```json\n[{\"action\":\"press_back\"}]\n```")
        assertTrue(result.errors.toString(), result.isValid)
    }

    @Test fun unknownActionRejectsWholePlan() {
        assertFalse(LLMResponseValidator.validate("""[{"action":"format_phone"}]""").isValid)
    }

    @Test fun moreThanFiveStepsIsRejected() {
        val step = """{"action":"press_back"}"""
        assertFalse(LLMResponseValidator.validate("[" + List(6) { step }.joinToString(",") + "]").isValid)
    }

    @Test fun nonJsonIsRejected() {
        assertFalse(LLMResponseValidator.validate("Sure, I will open it").isValid)
    }
}
