package com.priyanshu.sevya.intelligence

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PhoneNumbersTest {
    @Test fun indianTenDigitNumberGetsCountryCode() {
        assertEquals("919876543210", PhoneNumbers.forWhatsApp("98765 43210"))
        assertEquals("919876543210", PhoneNumbers.forWhatsApp("098765-43210"))
    }

    @Test fun internationalNumbersAreKept() {
        assertEquals("919876543210", PhoneNumbers.forWhatsApp("+91 98765 43210"))
        assertEquals("14155550123", PhoneNumbers.forWhatsApp("+1 (415) 555-0123"))
        assertEquals("919876543210", PhoneNumbers.forWhatsApp("00919876543210"))
    }

    @Test fun invalidNumbersReturnNull() {
        assertNull(PhoneNumbers.forWhatsApp(""))
        assertNull(PhoneNumbers.forWhatsApp("abc"))
        assertNull(PhoneNumbers.forWhatsApp("12345"))
        assertNull(PhoneNumbers.forWhatsApp("+1234567890123456789"))
    }

    @Test fun urlEncodesTheMessage() {
        assertEquals("https://wa.me/919876543210", PhoneNumbers.whatsAppUrl("919876543210", ""))
        assertEquals(
            "https://wa.me/919876543210?text=hello%20world%20%26%20more",
            PhoneNumbers.whatsAppUrl("919876543210", " hello world & more ")
        )
    }
}
