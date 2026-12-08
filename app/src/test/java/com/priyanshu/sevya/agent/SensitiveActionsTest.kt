package com.priyanshu.sevya.agent

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SensitiveActionsTest {
    @Test fun englishButtonsAreSensitive() {
        listOf("Send", "Place order", "Delete chat", "Pay now", "Post", "Share", "Call").forEach {
            assertTrue(it, SensitiveActions.isSensitive(it))
        }
    }

    @Test fun hinglishButtonsAreSensitive() {
        listOf("Message bhejo", "Notification hatao", "Bhugtan karo", "Order karo").forEach {
            assertTrue(it, SensitiveActions.isSensitive(it))
        }
    }

    @Test fun devanagariButtonsAreSensitive() {
        listOf("भेजें", "भुगतान करें", "डिलीट", "ऑर्डर करें", "कॉल करें").forEach {
            assertTrue(it, SensitiveActions.isSensitive(it))
        }
    }

    @Test fun ordinaryButtonsAreNotSensitive() {
        listOf("Search", "Settings", "Open camera", "Back", "खोजें", null, "").forEach {
            assertFalse(it ?: "null", SensitiveActions.isSensitive(it))
        }
    }
}
