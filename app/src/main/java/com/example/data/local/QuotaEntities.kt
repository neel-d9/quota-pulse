package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.BucketType
import com.example.data.model.FiveGVerificationMode
import com.example.data.model.QuotaCadence
import com.example.data.model.RolloverMode

@Entity(tableName = "user_plans")
data class UserPlanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val simSlot: Int = 1,
    val simLabel: String = "SIM 1",
    val carrier: String,
    val planName: String,
    val priceInr: Int,
    val cadenceType: String = QuotaCadence.DAILY_RESET.name,
    val quotaMb: Double,
    val validityDays: Int,
    val startDateEpochMs: Long,
    val endDateEpochMs: Long,
    val resetHourLocal: Int = 0,
    val rolloverMode: String = RolloverMode.NONE.name,
    val rolloverCapMb: Double = 0.0,
    val accumulatedRolloverMb: Double = 0.0,
    val freeWindowStartHour: Int = -1,
    val freeWindowEndHour: Int = -1,
    val supports5gUnlimited: Boolean = false,
    val fiveGVerificationMode: String = FiveGVerificationMode.NR_CELL_VERIFIED.name,
    val isUnmetered5gEnabled: Boolean = false,
    val isActive: Boolean = true,
    val notes: String = ""
)

@Entity(tableName = "addon_buckets")
data class AddonBucketEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val planId: Long,
    val title: String,
    val bucketType: String = BucketType.TOPUP_BOOSTER.name,
    val totalMb: Double,
    val consumedMb: Double = 0.0,
    val priceInr: Int = 0,
    val purchasedAtEpochMs: Long = System.currentTimeMillis(),
    val expiresAtEpochMs: Long,
    val inheritsBaseValidity: Boolean = false
)

@Entity(
    tableName = "usage_ledger",
    primaryKeys = ["planId", "dateKey"]
)
data class UsageLedgerEntity(
    val planId: Long,
    val dateKey: String,
    val measuredMobileMb: Double = 0.0,
    val fourGMeteredMb: Double = 0.0,
    val fiveGUnmeteredMb: Double = 0.0,
    val manualDeltaMb: Double = 0.0,
    val calibrationUsedOverrideMb: Double? = null,
    val calibrationMeasuredAtTimeMb: Double = 0.0,
    val unmeteredWindowMb: Double = 0.0,
    val rolloverEarnedMb: Double = 0.0,
    val isBackfilled: Boolean = false,
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "isp_presets")
data class IspPresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val carrier: String,
    val category: String,
    val name: String,
    val priceInr: Int,
    val quotaMb: Double,
    val cadenceType: String,
    val validityDays: Int,
    val rolloverMode: String = RolloverMode.NONE.name,
    val rolloverCapMb: Double = 0.0,
    val freeWindowStartHour: Int = -1,
    val freeWindowEndHour: Int = -1,
    val supports5gUnlimited: Boolean = false,
    val bonusMb: Double = 0.0,
    val perksSummary: String,
    val isCustomUserPreset: Boolean = false,
    val lastUpdatedLabel: String = "2026"
)

@Entity(tableName = "alert_config")
data class AlertConfigEntity(
    @PrimaryKey val id: Int = 1,
    val alertsEnabled: Boolean = true,
    val warnAt50Percent: Boolean = false,
    val warnAt80Percent: Boolean = true,
    val warnAt90Percent: Boolean = true,
    val warnAt100Percent: Boolean = true,
    val enablePaceAlert: Boolean = true,
    val paceTargetHour: Int = 21,
    val warnOn4gFallback: Boolean = true,
    val enableRolloverNotice: Boolean = true,
    val enableExpiryReminder: Boolean = true,
    val expiryLeadHours: Int = 24,
    val lastAlertSentKey: String = "",
    val lastAlertDateKey: String = ""
)
