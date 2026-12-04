package com.example.model

enum class SeriesMode(
    val numberBadge: String,
    val title: String,
    val rangeLabel: String,
    val shortName: String
) {
    SERIES_1(
        numberBadge = "1",
        title = "010101 → 989898",
        rangeLabel = "ABABAB",
        shortName = "S1: 010101"
    ),
    SERIES_2(
        numberBadge = "2",
        title = "0100101 → 9899898",
        rangeLabel = "ABMABAB",
        shortName = "S2: 0100101"
    ),
    SERIES_3(
        numberBadge = "3",
        title = "0101001 → 9898998",
        rangeLabel = "ABABMAB",
        shortName = "S3: 0101001"
    ),
    SERIES_4(
        numberBadge = "4",
        title = "1110101 → 9999898",
        rangeLabel = "DDDXYXY",
        shortName = "S4: 1110101"
    ),
    SERIES_5(
        numberBadge = "5",
        title = "0101222 → 9898999",
        rangeLabel = "ABABCCC",
        shortName = "S5: 0101222"
    ),
    SERIES_6(
        numberBadge = "6",
        title = "9-SERIES +1",
        rangeLabel = "4–7 DIGITS",
        shortName = "S6: 9-SERIES +1"
    )
}

enum class Series5Variant(val label: String, val startDigit: Int) {
    TRIPLE_222("222", 2),
    TRIPLE_000("000", 0)
}

enum class SpeedMode(
    val label: String,
    val subtitle: String,
    val minStepDelayMs: Long,
    val maxStepDelayMs: Long,
    val settleWaitMs: Long,
    val finalPassDelayMs: Long
) {
    NORMAL(
        label = "NORMAL",
        subtitle = "4.5–5.5s",
        minStepDelayMs = 4600L,
        maxStepDelayMs = 5600L,
        settleWaitMs = 1500L,
        finalPassDelayMs = 850L
    ),
    MEDIUM(
        label = "MEDIUM",
        subtitle = "2.8–3.5s",
        minStepDelayMs = 2800L,
        maxStepDelayMs = 3500L,
        settleWaitMs = 1100L,
        finalPassDelayMs = 600L
    ),
    HIGH(
        label = "HIGH",
        subtitle = "1.8–2.3s",
        minStepDelayMs = 1800L,
        maxStepDelayMs = 2300L,
        settleWaitMs = 850L,
        finalPassDelayMs = 450L
    )
}

data class MatchedNumber(
    val rawDigits: String,
    val formatted: String,
    val matchedQuery: String,
    val seriesId: String,
    val seriesLabel: String,
    val timestampMs: Long
)

data class AccessState(
    val userId: String = "HYD-0000",
    val deviceIdShort: String = "DEV-0000",
    val boundWhatsApp: String = "",
    val boundGmail: String = "",
    val hasGmailAppPassword: Boolean = false,
    val isLocked: Boolean = false,
    val lockTitle: String = "7-DAY TRIAL EXPIRED",
    val lockReason: String = "Your 7-day free trial has ended. Contact Admin to activate.",
    val daysRemaining: Int = 7,
    val isSubscribed: Boolean = false,
    val remoteStatusNote: String = "ACTIVE",
    val adminWhatsApp: String = DEFAULT_ADMIN_WHATSAPP,
    val remoteControlUrl: String = DEFAULT_REMOTE_CONTROL_URL
) {
    companion object {
        const val DEFAULT_ADMIN_WHATSAPP = "+923359005000"
        const val DEFAULT_REMOTE_CONTROL_URL =
            "https://raw.githubusercontent.com/mrpeshori1030/hidayat-bmn-app/main/bmn_control.json"
    }
}

enum class DateFilterPreset {
    ALL,
    TODAY,
    CUSTOM
}
