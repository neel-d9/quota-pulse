package com.example.data.model

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.AirtelCrimson
import com.example.ui.theme.BsnlTeal
import com.example.ui.theme.CustomIndigo
import com.example.ui.theme.JioBlue
import com.example.ui.theme.ViMagenta

enum class Carrier(
    val displayName: String,
    val shortBadge: String,
    val monogram: String,
    val accentColor: Color
) {
    JIO("Reliance Jio", "Jio", "J", JioBlue),
    AIRTEL("Bharti Airtel", "Airtel", "A", AirtelCrimson),
    VI("Vodafone Idea", "Vi", "V", ViMagenta),
    BSNL("BSNL Mobile", "BSNL", "B", BsnlTeal),
    CUSTOM("Custom ISP", "Custom", "C", CustomIndigo);

    companion object {
        fun fromString(value: String): Carrier =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: CUSTOM
    }
}

enum class FiveGVerificationMode(val shortLabel: String) {
    NR_CELL_VERIFIED("NR Signal"),
    STRICT_SA_ONLY("5G SA Only"),
    OS_ICON_ONLY("OS Icon");

    companion object {
        fun fromString(value: String): FiveGVerificationMode =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: NR_CELL_VERIFIED
    }
}

enum class QuotaCadence(val displayName: String, val shortLabel: String) {
    DAILY_RESET("Daily", "day"),
    BULK_LUMPSUM("Bulk", "pack"),
    BILLING_CYCLE("Cycle", "cycle");

    companion object {
        fun fromString(value: String): QuotaCadence =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: DAILY_RESET
    }
}

enum class RolloverMode(val displayName: String, val description: String) {
    NONE("No Rollover", "Resets each cycle"),
    WEEKEND_SAT_SUN("Weekend Rollover", "Unlocks Sat–Sun"),
    MONTHLY_CAP("Cycle Rollover", "Carries over to cap");

    companion object {
        fun fromString(value: String): RolloverMode =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: NONE
    }
}

enum class BucketType(val displayName: String) {
    TOPUP_BOOSTER("Booster"),
    BONUS_FREEBIE("Bonus"),
    CARRYOVER("Rollover");

    companion object {
        fun fromString(value: String): BucketType =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: TOPUP_BOOSTER
    }
}

enum class PresetCategory(val displayName: String) {
    DAILY_PACK("Daily"),
    QUARTERLY_ANNUAL("Long"),
    BULK_ENTRY("Bulk"),
    DATA_BOOSTER("Boosters"),
    POSTPAID("Postpaid");

    companion object {
        fun fromString(value: String): PresetCategory =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: DAILY_PACK
    }
}
