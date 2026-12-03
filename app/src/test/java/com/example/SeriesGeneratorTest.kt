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
    fun button1GeneratesExactAbababSequence() {
        assertEquals("010101", SeriesGenerator.queryAt(SeriesMode.SERIES_1, 0, Series5Variant.TRIPLE_222, ""))
        assertEquals("020202", SeriesGenerator.queryAt(SeriesMode.SERIES_1, 1, Series5Variant.TRIPLE_222, ""))
        assertEquals("989898", SeriesGenerator.queryAt(SeriesMode.SERIES_1, 89, Series5Variant.TRIPLE_222, ""))
    }

    @Test
    fun button2GeneratesExactAbmababSequence() {
        assertEquals("0100101", SeriesGenerator.queryAt(SeriesMode.SERIES_2, 0, Series5Variant.TRIPLE_222, ""))
        assertEquals("0110101", SeriesGenerator.queryAt(SeriesMode.SERIES_2, 1, Series5Variant.TRIPLE_222, ""))
        assertEquals("0120101", SeriesGenerator.queryAt(SeriesMode.SERIES_2, 2, Series5Variant.TRIPLE_222, ""))
        assertEquals("0190101", SeriesGenerator.queryAt(SeriesMode.SERIES_2, 9, Series5Variant.TRIPLE_222, ""))
        assertEquals("0200202", SeriesGenerator.queryAt(SeriesMode.SERIES_2, 10, Series5Variant.TRIPLE_222, ""))
        assertEquals("0210202", SeriesGenerator.queryAt(SeriesMode.SERIES_2, 11, Series5Variant.TRIPLE_222, ""))
        assertEquals("9899898", SeriesGenerator.queryAt(SeriesMode.SERIES_2, 899, Series5Variant.TRIPLE_222, ""))
    }

    @Test
    fun button3GeneratesExactAbabmabSequence() {
        assertEquals("0101001", SeriesGenerator.queryAt(SeriesMode.SERIES_3, 0, Series5Variant.TRIPLE_222, ""))
        assertEquals("0101101", SeriesGenerator.queryAt(SeriesMode.SERIES_3, 1, Series5Variant.TRIPLE_222, ""))
        assertEquals("0101201", SeriesGenerator.queryAt(SeriesMode.SERIES_3, 2, Series5Variant.TRIPLE_222, ""))
        assertEquals("0101901", SeriesGenerator.queryAt(SeriesMode.SERIES_3, 9, Series5Variant.TRIPLE_222, ""))
        assertEquals("0202002", SeriesGenerator.queryAt(SeriesMode.SERIES_3, 10, Series5Variant.TRIPLE_222, ""))
        assertEquals("0202102", SeriesGenerator.queryAt(SeriesMode.SERIES_3, 11, Series5Variant.TRIPLE_222, ""))
        assertEquals("9898998", SeriesGenerator.queryAt(SeriesMode.SERIES_3, 899, Series5Variant.TRIPLE_222, ""))
    }

    @Test
    fun button4GeneratesExactDddxyxySequence() {
        assertEquals("1110101", SeriesGenerator.queryAt(SeriesMode.SERIES_4, 0, Series5Variant.TRIPLE_222, ""))
        assertEquals("1110202", SeriesGenerator.queryAt(SeriesMode.SERIES_4, 1, Series5Variant.TRIPLE_222, ""))
        assertEquals("1110909", SeriesGenerator.queryAt(SeriesMode.SERIES_4, 8, Series5Variant.TRIPLE_222, ""))
        assertEquals("1111010", SeriesGenerator.queryAt(SeriesMode.SERIES_4, 9, Series5Variant.TRIPLE_222, ""))
        assertEquals("1111212", SeriesGenerator.queryAt(SeriesMode.SERIES_4, 10, Series5Variant.TRIPLE_222, ""))
        assertEquals("2220101", SeriesGenerator.queryAt(SeriesMode.SERIES_4, 90, Series5Variant.TRIPLE_222, ""))
        assertEquals("9999898", SeriesGenerator.queryAt(SeriesMode.SERIES_4, 809, Series5Variant.TRIPLE_222, ""))
    }

    @Test
    fun button5GeneratesExactTripleEndingSequence() {
        assertEquals("0101222", SeriesGenerator.queryAt(SeriesMode.SERIES_5, 0, Series5Variant.TRIPLE_222, ""))
        assertEquals("0101333", SeriesGenerator.queryAt(SeriesMode.SERIES_5, 1, Series5Variant.TRIPLE_222, ""))
        assertEquals("0101999", SeriesGenerator.queryAt(SeriesMode.SERIES_5, 7, Series5Variant.TRIPLE_222, ""))
        assertEquals("0202000", SeriesGenerator.queryAt(SeriesMode.SERIES_5, 8, Series5Variant.TRIPLE_222, ""))
        assertEquals("9898999", SeriesGenerator.queryAt(SeriesMode.SERIES_5, 897, Series5Variant.TRIPLE_222, ""))

        assertEquals("0101000", SeriesGenerator.queryAt(SeriesMode.SERIES_5, 0, Series5Variant.TRIPLE_000, ""))
        assertEquals("0101111", SeriesGenerator.queryAt(SeriesMode.SERIES_5, 1, Series5Variant.TRIPLE_000, ""))
    }

    @Test
    fun button6AutoPlusOneIncrementsContinuously() {
        assertEquals("2324", SeriesGenerator.queryAt(SeriesMode.SERIES_6, 0, Series5Variant.TRIPLE_222, "2324"))
        assertEquals("2325", SeriesGenerator.queryAt(SeriesMode.SERIES_6, 1, Series5Variant.TRIPLE_222, "2324"))
        assertEquals("2326", SeriesGenerator.queryAt(SeriesMode.SERIES_6, 2, Series5Variant.TRIPLE_222, "2324"))
        assertEquals("2330", SeriesGenerator.queryAt(SeriesMode.SERIES_6, 6, Series5Variant.TRIPLE_222, "2324"))
    }

    @Test
    fun strictFilterMatchesOnlyAvailableActiveSearchDigits() {
        assertTrue(SeriesGenerator.matchesActiveSearch("03330110101", SeriesMode.SERIES_2, "0110101", true))
        assertFalse(SeriesGenerator.matchesActiveSearch("03335555555", SeriesMode.SERIES_2, "0110101", true))

        assertTrue(SeriesGenerator.matchesActiveSearch("03339232400", SeriesMode.SERIES_6, "2324", true))
        assertTrue(SeriesGenerator.matchesActiveSearch("03319002324", SeriesMode.SERIES_6, "2324", true))
        assertFalse(SeriesGenerator.matchesActiveSearch("03338232400", SeriesMode.SERIES_6, "2324", true))
        assertTrue(SeriesGenerator.matchesActiveSearch("03338232400", SeriesMode.SERIES_6, "2324", false))
    }
}
