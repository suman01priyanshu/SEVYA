package com.priyanshu.sevya.intelligence

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NameKeyTest {
    @Test fun differentSpellingsGiveTheSameKey() {
        assertEquals(NameKey.of("Manpreet"), NameKey.of("मनप्रीत"))
        assertEquals(NameKey.of("Harpreet Singh"), NameKey.of("हरप्रीत सिंह"))
        assertEquals(NameKey.of("Pooja"), NameKey.of("पूजा"))
        assertEquals(NameKey.of("Sunil"), NameKey.of("सुनील"))
        assertEquals("manprit", NameKey.of("Manpreet"))
    }

    @Test fun matchesPartOfAContactName() {
        assertTrue(NameKey.matches("राहुल", "Rahul Sharma"))
        assertTrue(NameKey.matches("rahul", "Rahul Sharma"))
        assertTrue(NameKey.matches("मनप्रीत", "Manpreet Kaur"))
        assertFalse(NameKey.matches("राहुल", "Suresh"))
        assertFalse(NameKey.matches("a", "Rahul"))
    }
}
