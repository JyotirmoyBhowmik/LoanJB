package com.jyotirmoyb.loan.domain

import java.util.Locale
import kotlin.math.roundToLong

/**
 * Converts Indian rupee amounts into human-readable words with thousand, lakh, and crore units
 * in both English ("Twenty-eight lakh") and Hindi ("अट्ठाईस लाख").
 */
object IndianAmountWordsFormatter {

    private val EN_ONES = arrayOf(
        "", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine",
        "ten", "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen",
        "seventeen", "eighteen", "nineteen"
    )

    private val EN_TENS = arrayOf(
        "", "", "twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety"
    )

    private val HI_NUMBERS = arrayOf(
        "", "एक", "दो", "तीन", "चार", "पाँच", "छह", "सात", "आठ", "नौ",
        "दस", "ग्यारह", "बारह", "तेरह", "चौदह", "पंद्रह", "सोलह", "सत्रह", "अठारह", "उन्नीस",
        "बीस", "इक्कीस", "बाईस", "तेईस", "चौबीस", "पच्चीस", "छब्बीस", "सत्ताईस", "अट्ठाईस", "उनतीस",
        "तीस", "इकतीस", "बत्तीस", "तैंतीस", "चौंतीस", "पैंतीस", "छत्तीस", "सैंतीस", "अड़तीस", "उनतालीस",
        "चालीस", "इकतालीस", "बयालीस", "तैंतालीस", "चवालीस", "पैंतालीस", "छियालीस", "सैंतालीस", "अड़तालीस", "उनचास",
        "पचास", "इक्यावन", "बावन", "तिरेपन", "चौवन", "पचपन", "छप्पन", "सत्तावन", "अट्ठावन", "उनसठ",
        "साठ", "इकसठ", "बासठ", "तिरेसठ", "चौंसठ", "पैंसठ", "छियासठ", "सड़सठ", "अड़सठ", "उनहत्तर",
        "सत्तर", "इकहत्तर", "बहत्तर", "तिहत्तर", "चौहत्तर", "पचहत्तर", "छिहत्तर", "सतहत्तर", "अठहत्तर", "उनासी",
        "अस्सी", "इक्यासी", "बयासी", "तिरासी", "चौरासी", "पचासी", "छियासी", "सतासी", "अठासी", "नवासी",
        "नब्बे", "इक्यानवे", "बानवे", "तिरानवे", "चौरानवे", "पचानवे", "छियानवे", "सत्तानवे", "अट्ठानवे", "निन्यानवे"
    )

    fun toWords(amount: Double, languageCode: String = Locale.getDefault().language): String {
        val rounded = amount.roundToLong()
        if (rounded <= 0L) return ""
        return if (languageCode.lowercase(Locale.ROOT).startsWith("hi")) {
            toHindiWords(rounded)
        } else {
            toEnglishWords(rounded)
        }
    }

    fun toEnglishWords(number: Long): String {
        if (number <= 0L) return ""
        val parts = mutableListOf<String>()
        var remaining = number

        val crores = remaining / 1_00_00_000L
        remaining %= 1_00_00_000L
        if (crores > 0) {
            parts += "${convertBelowThousandEn(crores)} crore"
        }

        val lakhs = (remaining / 1_00_000L).toInt()
        remaining %= 1_00_000L
        if (lakhs > 0) {
            parts += "${convertTwoDigitsEn(lakhs)} lakh"
        }

        val thousands = (remaining / 1_000L).toInt()
        remaining %= 1_000L
        if (thousands > 0) {
            parts += "${convertTwoDigitsEn(thousands)} thousand"
        }

        val hundreds = (remaining / 100L).toInt()
        val lastTwo = (remaining % 100L).toInt()
        if (hundreds > 0) {
            parts += "${EN_ONES[hundreds]} hundred"
        }
        if (lastTwo > 0) {
            parts += convertTwoDigitsEn(lastTwo)
        }

        val raw = parts.joinToString(" ").trim()
        return raw.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }
    }

    fun toHindiWords(number: Long): String {
        if (number <= 0L) return ""
        val parts = mutableListOf<String>()
        var remaining = number

        val crores = remaining / 1_00_00_000L
        remaining %= 1_00_00_000L
        if (crores > 0) {
            parts += "${convertBelowThousandHi(crores)} करोड़"
        }

        val lakhs = (remaining / 1_00_000L).toInt()
        remaining %= 1_00_000L
        if (lakhs > 0) {
            parts += "${HI_NUMBERS[lakhs.coerceIn(0, 99)]} लाख"
        }

        val thousands = (remaining / 1_000L).toInt()
        remaining %= 1_000L
        if (thousands > 0) {
            parts += "${HI_NUMBERS[thousands.coerceIn(0, 99)]} हज़ार"
        }

        val hundreds = (remaining / 100L).toInt()
        val lastTwo = (remaining % 100L).toInt()
        if (hundreds > 0) {
            parts += "${HI_NUMBERS[hundreds]} सौ"
        }
        if (lastTwo > 0) {
            parts += HI_NUMBERS[lastTwo]
        }

        return parts.joinToString(" ").trim()
    }

    private fun convertBelowThousandEn(n: Long): String {
        if (n <= 0L) return ""
        if (n >= 1000L) return toEnglishWords(n).lowercase(Locale.ROOT)
        val hundreds = (n / 100L).toInt()
        val lastTwo = (n % 100L).toInt()
        val sub = mutableListOf<String>()
        if (hundreds > 0) sub += "${EN_ONES[hundreds]} hundred"
        if (lastTwo > 0) sub += convertTwoDigitsEn(lastTwo)
        return sub.joinToString(" ")
    }

    private fun convertTwoDigitsEn(n: Int): String {
        val clamped = n.coerceIn(0, 99)
        return when {
            clamped == 0 -> ""
            clamped < 20 -> EN_ONES[clamped]
            clamped % 10 == 0 -> EN_TENS[clamped / 10]
            else -> "${EN_TENS[clamped / 10]}-${EN_ONES[clamped % 10]}"
        }
    }

    private fun convertBelowThousandHi(n: Long): String {
        if (n <= 0L) return ""
        if (n >= 1000L) return toHindiWords(n)
        val hundreds = (n / 100L).toInt()
        val lastTwo = (n % 100L).toInt()
        val sub = mutableListOf<String>()
        if (hundreds > 0) sub += "${HI_NUMBERS[hundreds]} सौ"
        if (lastTwo > 0) sub += HI_NUMBERS[lastTwo]
        return sub.joinToString(" ")
    }
}
