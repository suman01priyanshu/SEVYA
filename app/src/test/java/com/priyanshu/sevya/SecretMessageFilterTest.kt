package com.priyanshu.sevya

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SecretMessageFilterTest {
    @Test fun codesAndPinsAreSensitive() {
        listOf("Your OTP is 123456", "Aapka OTP 4821 hai", "आपका ओटीपी 4821 है", "UPI PIN daalo", "CVV 123").forEach {
            assertTrue(it, SecretMessageFilter.looksSensitive(it))
        }
    }

    @Test fun ordinaryMessagesAreNot() {
        listOf("Kal milte hain", "Dinner at 8?", "Chai peene chalein?").forEach {
            assertFalse(it, SecretMessageFilter.looksSensitive(it))
        }
    }
}
