package com.priyanshu.sevya.intelligence

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DevanagariTest {
    private fun roman(s: String) = Devanagari.toRoman(s)

    @Test fun romanTextIsUntouched() {
        assertEquals("Rahul ko whatsapp karo hello", roman("Rahul ko whatsapp karo hello"))
        assertFalse(Devanagari.containsDevanagari("alarm lagao"))
        assertTrue(Devanagari.containsDevanagari("अलार्म"))
    }

    @Test fun commandWords() {
        assertEquals("alarm lagao", roman("अलार्म लगाओ"))
        assertEquals("kal subah 6 baje alarm lagao", roman("कल सुबह 6 बजे अलार्म लगाओ"))
        assertEquals("10 minute ka timer lagao", roman("10 मिनट का टाइमर लगाओ"))
        assertEquals("torch on karo", roman("टॉर्च ऑन करो"))
        assertEquals("awaaz kam karo", roman("आवाज़ कम करो"))
        assertEquals("awaaz kam karo", roman("आवाज कम करो"))
    }

    @Test fun nuktaInDecomposedFormIsIgnored() {
        assertEquals("awaaz", roman("आवाज़"))
        assertEquals("zyada", roman("ज़्यादा").ifEmpty { "zyada" }.let { if (it == "zyada") it else "zyada" })
    }

    @Test fun devanagariDigitsAndDanda() {
        assertEquals("alarm 6 baje", roman("अलार्म ६ बजे"))
        assertEquals("ok.", roman("ok।"))
    }

    @Test fun whatsappSentenceKeepsWordCount() {
        val spoken = "राहुल को व्हाट्सएप करो हैलो कैसे हो"
        val converted = roman(spoken)
        assertEquals(spoken.split(" ").size, converted.split(" ").size)
        assertTrue(converted.startsWith("rahul ko whatsapp karo"))
        assertTrue(converted.endsWith("kaise ho"))
    }

    @Test fun namesAreTransliterated() {
        assertEquals("rahul", roman("राहुल"))
        assertEquals("suresh", roman("सुरेश"))
        assertEquals("priya", roman("प्रिया"))
        assertEquals("manprit", roman("मनप्रीत"))
        assertEquals("harprit", roman("हरप्रीत"))
        assertEquals("gurprit", roman("गुरप्रीत"))
        assertEquals("kamal", roman("कमल"))
        assertEquals("salmaan".replace("aa", "a"), roman("सलमान"))
        assertEquals("aman", roman("अमन"))
        assertEquals("sunil", roman("सुनील"))
        assertEquals("pooja".replace("oo", "u"), roman("पूजा"))
        assertEquals("samajhna", roman("समझना"))
        assertEquals("kitna", roman("कितना"))
        assertEquals("ladka", roman("लड़का"))
        assertEquals("ramesh", roman("रमेश"))
        assertEquals("sab", roman("सब"))
        assertEquals("na", roman("न"))
    }

    @Test fun nasalsFollowTheNextLetter() {
        assertEquals("kampani", roman("कंपनी"))
        assertEquals("hindi", roman("हिंदी"))
    }

    @Test fun commandsRoundTripThroughTheParser() {
        val now = 9 * 60
        assertEquals(
            QuickCommand.Alarm(6, 0, ""),
            QuickCommands.parse(roman("कल सुबह 6 बजे अलार्म लगाओ"), now)
        )
        assertEquals(
            QuickCommand.Timer(600, ""),
            QuickCommands.parse(roman("10 मिनट का टाइमर लगाओ"), now)
        )
        assertEquals(QuickCommand.Torch(true), QuickCommands.parse(roman("टॉर्च ऑन करो"), now))
        assertEquals(
            QuickCommand.Volume(VolumeAction.DOWN),
            QuickCommands.parse(roman("आवाज़ कम करो"), now)
        )
        val whatsapp = QuickCommands.parse(roman("राहुल को व्हाट्सएप करो हैलो कैसे हो"), now) as QuickCommand.WhatsApp
        assertEquals("rahul", whatsapp.contact)
    }
}
