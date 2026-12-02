package com.example

import com.example.engine.SeriesGenerator
import com.example.model.Series5Variant
import com.example.model.SeriesMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SeriesGeneratorTest {

    @Test
    fun series1Through5GenerateExactPureDigitsWithoutPrefixLoop() {
        assertEquals("010101", SeriesGenerator.queryAt(SeriesMode.SERIES_1, 0, Series5Variant.TRIPLE_222, ""))
        assertEquals("020202", SeriesGenerator.queryAt(SeriesMode.SERIES_1, 1, Series5Variant.TRIPLE_222, ""))
        assertEquals("989898", SeriesGenerator.queryAt(SeriesMode.SERIES_1, 89, Series5Variant.TRIPLE_222, ""))

        assertEquals("0100101", SeriesGenerator.queryAt(SeriesMode.SERIES_2, 0, Series5Variant.TRIPLE_222, ""))
        assertEquals("0200202", SeriesGenerator.queryAt(SeriesMode.SERIES_2, 1, Series5Variant.TRIPLE_222, ""))
        assertEquals("9899898", SeriesGenerator.queryAt(SeriesMode.SERIES_2, 89, Series5Variant.TRIPLE_222, ""))

        assertEquals("0101001", SeriesGenerator.queryAt(SeriesMode.SERIES_3, 0, Series5Variant.TRIPLE_222, ""))
        assertEquals("0202002", SeriesGenerator.queryAt(SeriesMode.SERIES_3, 1, Series5Variant.TRIPLE_222, ""))
        assertEquals("9898998", SeriesGenerator.queryAt(SeriesMode.SERIES_3, 89, Series5Variant.TRIPLE_222, ""))

        assertEquals("1110101", SeriesGenerator.queryAt(SeriesMode.SERIES_4, 0, Series5Variant.TRIPLE_222, ""))
        assertEquals("1112121", SeriesGenerator.queryAt(SeriesMode.SERIES_4, 1, Series5Variant.TRIPLE_222, ""))
        assertEquals("9998989", SeriesGenerator.queryAt(SeriesMode.SERIES_4, 80, Series5Variant.TRIPLE_222, ""))

        assertEquals("0101222", SeriesGenerator.queryAt(SeriesMode.SERIES_5, 0, Series5Variant.TRIPLE_222, ""))
        assertEquals("0101333", SeriesGenerator.queryAt(SeriesMode.SERIES_5, 1, Series5Variant.TRIPLE_222, ""))
        assertEquals("0101000", SeriesGenerator.queryAt(SeriesMode.SERIES_5, 0, Series5Variant.TRIPLE_000, ""))
        assertEquals("0101111", SeriesGenerator.queryAt(SeriesMode.SERIES_5, 1, Series5Variant.TRIPLE_000, ""))
    }

    @Test
    fun series6AutoPlusOneIncrementsWithoutSkipping() {
        assertEquals("2324", SeriesGenerator.queryAt(SeriesMode.SERIES_6, 0, Series5Variant.TRIPLE_222, "2324"))
        assertEquals("2325", SeriesGenerator.queryAt(SeriesMode.SERIES_6, 1, Series5Variant.TRIPLE_222, "2324"))
        assertEquals("2326", SeriesGenerator.queryAt(SeriesMode.SERIES_6, 2, Series5Variant.TRIPLE_222, "2324"))
        assertEquals("0199", SeriesGenerator.queryAt(SeriesMode.SERIES_6, 0, Series5Variant.TRIPLE_222, "0199"))
        assertEquals("0200", SeriesGenerator.queryAt(SeriesMode.SERIES_6, 1, Series5Variant.TRIPLE_222, "0199"))
    }

    @Test
    fun matchesActiveSearchChecksAnywhereIn11Digits() {
        // Series 1: 010101 anywhere in 11-digit Ufone number with ANY valid 0330-0337 code
        assertTrue(SeriesGenerator.matchesActiveSearch("03335010101", SeriesMode.SERIES_1, "010101", true))
        assertTrue(SeriesGenerator.matchesActiveSearch("03370101019", SeriesMode.SERIES_1, "010101", true))
        assertFalse(SeriesGenerator.matchesActiveSearch("03339999999", SeriesMode.SERIES_1, "010101", true))
        // Non-Ufone rejected
        assertFalse(SeriesGenerator.matchesActiveSearch("03005010101", SeriesMode.SERIES_1, "010101", true))

        // Series 6 strict 03309-03379 + digits anywhere (start, middle, end)
        assertTrue(SeriesGenerator.matchesActiveSearch("03339232400", SeriesMode.SERIES_6, "2324", true))
        assertTrue(SeriesGenerator.matchesActiveSearch("03319002324", SeriesMode.SERIES_6, "2324", true))
        assertTrue(SeriesGenerator.matchesActiveSearch("03359823241", SeriesMode.SERIES_6, "2324", true))
        // Without 9 after code rejected when strictNine = true, accepted when strictNine = false
        assertFalse(SeriesGenerator.matchesActiveSearch("03338232400", SeriesMode.SERIES_6, "2324", true))
        assertTrue(SeriesGenerator.matchesActiveSearch("03338232400", SeriesMode.SERIES_6, "2324", false))
    }
}
