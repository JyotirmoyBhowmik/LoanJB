package com.jyotirmoyb.loan.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class IndianAmountWordsFormatterTest {

    @Test
    fun `formats Indian amounts in English with thousand, lakh, and crore units`() {
        assertEquals("", IndianAmountWordsFormatter.toWords(0.0, "en"))
        assertEquals("Five hundred", IndianAmountWordsFormatter.toWords(500.0, "en"))
        assertEquals("Fifty thousand", IndianAmountWordsFormatter.toWords(50_000.0, "en"))
        assertEquals("Twenty-eight lakh", IndianAmountWordsFormatter.toWords(28_00_000.0, "en"))
        assertEquals(
            "One crore twenty-five lakh fifty thousand",
            IndianAmountWordsFormatter.toWords(1_25_50_000.0, "en")
        )
        assertEquals(
            "Seventy-five lakh twenty-four thousand three hundred ten",
            IndianAmountWordsFormatter.toWords(75_24_310.0, "en")
        )
    }

    @Test
    fun `formats Indian amounts in Hindi with hazaar, lakh, and crore units`() {
        assertEquals("", IndianAmountWordsFormatter.toWords(0.0, "hi"))
        assertEquals("पाँच सौ", IndianAmountWordsFormatter.toWords(500.0, "hi"))
        assertEquals("पचास हज़ार", IndianAmountWordsFormatter.toWords(50_000.0, "hi"))
        assertEquals("अट्ठाईस लाख", IndianAmountWordsFormatter.toWords(28_00_000.0, "hi"))
        assertEquals(
            "एक करोड़ पच्चीस लाख पचास हज़ार",
            IndianAmountWordsFormatter.toWords(1_25_50_000.0, "hi")
        )
    }
}
