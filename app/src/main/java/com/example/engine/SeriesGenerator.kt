package com.example.engine

import com.example.model.Series5Variant
import com.example.model.SeriesMode
import kotlin.math.pow

/**
 * Generates pure series digits WITHOUT any prefix code loop.
 * Ufone buysim.php accepts ONLY the search digits in its single box and returns full
 * 11-digit numbers (0330-0337 + 7 digits) itself.
 */
object SeriesGenerator {

    private val ufone11Regex = Regex("^033[0-7]\\d{7}$")

    private val series1List: List<String> by lazy {
        buildList {
            for (a in 0..9) {
                for (b in 0..9) {
                    if (a != b) add("$a$b$a$b$a$b")
                }
            }
        }
    }

    private val series2List: List<String> by lazy {
        buildList {
            for (a in 0..9) {
                for (b in 0..9) {
                    if (a != b) add("$a$b$a$a$b$a$b")
                }
            }
        }
    }

    private val series3List: List<String> by lazy {
        buildList {
            for (a in 0..9) {
                for (b in 0..9) {
                    if (a != b) add("$a$b$a$b$a$a$b")
                }
            }
        }
    }

    private val series4List: List<String> by lazy {
        buildList {
            for (a in 1..9) {
                for (b in 0..9) {
                    if (a != b) add("$a$a$a$b$a$b$a")
                }
            }
        }
    }

    private val series5From222: List<String> by lazy {
        buildList {
            for (a in 0..9) {
                for (b in 0..9) {
                    if (a != b) {
                        for (c in 2..9) {
                            add("$a$b$a$b$c$c$c")
                        }
                    }
                }
            }
        }
    }

    private val series5From000: List<String> by lazy {
        buildList {
            for (a in 0..9) {
                for (b in 0..9) {
                    if (a != b) {
                        for (c in 0..9) {
                            add("$a$b$a$b$c$c$c")
                        }
                    }
                }
            }
        }
    }

    fun totalCount(mode: SeriesMode, series5Variant: Series5Variant, series6Input: String): Int {
        return when (mode) {
            SeriesMode.SERIES_1 -> series1List.size
            SeriesMode.SERIES_2 -> series2List.size
            SeriesMode.SERIES_3 -> series3List.size
            SeriesMode.SERIES_4 -> series4List.size
            SeriesMode.SERIES_5 -> if (series5Variant == Series5Variant.TRIPLE_222) {
                series5From222.size
            } else {
                series5From000.size
            }
            SeriesMode.SERIES_6 -> {
                val clean = series6Input.filter { it.isDigit() }
                if (clean.length !in 4..7) 0 else {
                    val maxVal = 10.0.pow(clean.length).toLong() - 1L
                    val startVal = clean.toLongOrNull() ?: 0L
                    (maxVal - startVal + 1L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                }
            }
        }
    }

    /**
     * Returns the exact digits to enter into Ufone's single search box for [stepIndex].
     * Wraps cleanly when a finite series completes so continuous monitoring keeps running until STOP.
     */
    fun queryAt(
        mode: SeriesMode,
        stepIndex: Long,
        series5Variant: Series5Variant,
        series6Input: String
    ): String {
        val safeIndex = stepIndex.coerceAtLeast(0L)
        return when (mode) {
            SeriesMode.SERIES_1 -> series1List[(safeIndex % series1List.size).toInt()]
            SeriesMode.SERIES_2 -> series2List[(safeIndex % series2List.size).toInt()]
            SeriesMode.SERIES_3 -> series3List[(safeIndex % series3List.size).toInt()]
            SeriesMode.SERIES_4 -> series4List[(safeIndex % series4List.size).toInt()]
            SeriesMode.SERIES_5 -> {
                val list = if (series5Variant == Series5Variant.TRIPLE_222) {
                    series5From222
                } else {
                    series5From000
                }
                list[(safeIndex % list.size).toInt()]
            }
            SeriesMode.SERIES_6 -> {
                val clean = series6Input.filter { it.isDigit() }
                if (clean.length !in 4..7) return ""
                val width = clean.length
                val modulus = 10.0.pow(width).toLong()
                val startVal = clean.toLongOrNull() ?: 0L
                val current = (startVal + safeIndex) % modulus
                current.toString().padStart(width, '0')
            }
        }
    }

    /**
     * Preview next 3 sequential numbers for the 9-SERIES +1 inline bar.
     */
    fun previewSeries6(input: String): String {
        val clean = input.filter { it.isDigit() }
        if (clean.length !in 4..7) return "Enter 4–7 digits (e.g. 2324)"
        val q0 = queryAt(SeriesMode.SERIES_6, 0, Series5Variant.TRIPLE_222, clean)
        val q1 = queryAt(SeriesMode.SERIES_6, 1, Series5Variant.TRIPLE_222, clean)
        val q2 = queryAt(SeriesMode.SERIES_6, 2, Series5Variant.TRIPLE_222, clean)
        return "$q0 → $q1 → $q2 → ..."
    }

    /**
     * Normalizes a candidate phone number string into 11 digits starting with 0330-0337.
     * Supports formats like "0333-9232400", "0333 923 2400", "+92 333 9232400", "923339232400".
     */
    fun normalizeUfone11(raw: String): String? {
        val digits = raw.filter { it.isDigit() }
        val normalized = when {
            digits.length == 11 && digits.startsWith("033") -> digits
            digits.length == 12 && digits.startsWith("9233") -> "0" + digits.substring(2)
            digits.length == 10 && digits.startsWith("33") -> "0$digits"
            else -> return null
        }
        return if (ufone11Regex.matches(normalized)) normalized else null
    }

    fun formatUfone11(digits11: String): String {
        return if (digits11.length == 11) {
            "${digits11.substring(0, 4)}-${digits11.substring(4)}"
        } else {
            digits11
        }
    }

    /**
     * Strict category match rule:
     * - Candidate MUST be a valid 11-digit Ufone number (0330-0337 + 7 digits).
     * - The active searched query digits MUST appear ANYWHERE (start, middle, or end)
     *   inside the 11-digit number!
     * - For SERIES_6 when strictNineAfterCode is ON (default): the 5th digit (immediately
     *   after 0330-0337 code) MUST be '9' (03309..03379), AND the searched digits may appear
     *   anywhere inside the 11-digit number.
     */
    fun matchesActiveSearch(
        digits11: String,
        mode: SeriesMode,
        activeQuery: String,
        strictNineAfterCode: Boolean
    ): Boolean {
        if (!ufone11Regex.matches(digits11)) return false
        val query = activeQuery.filter { it.isDigit() }
        if (query.length < 4) return false

        // Ignore well-known Ufone customer care/boilerplate numbers unless actively searched
        if (digits11 == "03331234567" || digits11 == "03330000333") return false

        if (mode == SeriesMode.SERIES_6 && strictNineAfterCode) {
            // Code (0330..0337) immediately followed by '9'
            if (digits11[4] != '9') return false
        }

        // Exact user rule: searched digits appear ANYWHERE in the 11-digit number
        return digits11.contains(query)
    }
}
