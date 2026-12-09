package com.example.domain

import com.example.data.local.AddonBucketEntity
import com.example.data.local.UsageLedgerEntity
import com.example.data.local.UserPlanEntity
import com.example.data.model.BucketType
import com.example.data.model.Carrier
import com.example.data.model.FiveGVerificationMode
import com.example.data.model.QuotaCadence
import com.example.data.model.RolloverMode
import com.example.data.repository.QuotaRepository
import com.example.telemetry.LiveRadioState
import com.example.telemetry.RadioGenerationTracker
import java.util.Calendar
import java.util.concurrent.TimeUnit
import kotlin.math.ceil

enum class QuotaHealth {
    UNMETERED,
    SAFE,
    MODERATE,
    WARNING,
    CRITICAL
}

data class ActiveBucketState(
    val id: Long,
    val title: String,
    val bucketType: BucketType,
    val totalMb: Double,
    val remainingMb: Double,
    val usedMb: Double,
    val priceInr: Int,
    val expiresAtEpochMs: Long,
    val isUnlockedNow: Boolean,
    val statusNote: String
)

data class DailyUsagePoint(
    val dateKey: String,
    val dayLabel: String,
    val totalMobileMb: Double,
    val usedMb: Double,
    val fiveGUnmeteredMb: Double,
    val quotaMb: Double,
    val unmeteredMb: Double,
    val showRadioSplit: Boolean = false
)

data class QuotaSnapshot(
    val plan: UserPlanEntity,
    val carrier: Carrier,
    val cadence: QuotaCadence,
    val rolloverMode: RolloverMode,
    val verificationMode: FiveGVerificationMode,
    val radioStatusLabel: String,
    val baseQuotaMb: Double,
    val baseUsedMb: Double,
    val baseRemainingMb: Double,
    val rolloverTotalMb: Double,
    val rolloverRemainingMb: Double,
    val rolloverUnlockedNow: Boolean,
    val bonusRemainingMb: Double,
    val boosterRemainingMb: Double,
    val totalReserveRemainingMb: Double,
    val totalAvailableNowMb: Double,
    val totalCapacityNowMb: Double,
    val effectiveUsedTodayMb: Double,
    val fourGMeteredTodayMb: Double,
    val fiveGUnmeteredTodayMb: Double,
    val todayTotalMobileMb: Double,
    val hasUncalibratedPreInstallToday: Boolean,
    val unmeteredUsedTodayMb: Double,
    val dailyFractionRemaining: Float,
    val dailyPercentUsed: Int,
    val isFreeWindowActiveNow: Boolean,
    val isFiveGUnlimitedActiveNow: Boolean,
    val isUnmeteredNow: Boolean,
    val activeWindowBanner: String?,
    val burnRateMbPerHour: Double,
    val projectedDepletionLabel: String,
    val projectedExhaustHour: Int?,
    val health: QuotaHealth,
    val cycleDayIndex: Int,
    val cycleDaysRemaining: Int,
    val hoursUntilReset: Int,
    val activeBuckets: List<ActiveBucketState>,
    val expiringSoonBucket: ActiveBucketState?,
    val last7Days: List<DailyUsagePoint>
)

object StackedQuotaCalculator {

    fun calculate(
        plan: UserPlanEntity,
        buckets: List<AddonBucketEntity>,
        ledgers: List<UsageLedgerEntity>,
        liveRadioState: LiveRadioState = LiveRadioState(),
        nowEpochMs: Long = System.currentTimeMillis()
    ): QuotaSnapshot {
        val carrier = Carrier.fromString(plan.carrier)
        val cadence = QuotaCadence.fromString(plan.cadenceType)
        val rolloverMode = RolloverMode.fromString(plan.rolloverMode)
        val verificationMode = FiveGVerificationMode.fromString(plan.fiveGVerificationMode)

        val cal = Calendar.getInstance().apply { timeInMillis = nowEpochMs }
        val currentHour = cal.get(Calendar.HOUR_OF_DAY)
        val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
        val isWeekend = dayOfWeek == Calendar.SATURDAY || dayOfWeek == Calendar.SUNDAY

        val isFreeWindowActive = isWithinHourWindow(
            currentHour = currentHour,
            startHour = plan.freeWindowStartHour,
            endHour = plan.freeWindowEndHour
        )
        val isFiveGUnlimitedNow = RadioGenerationTracker.isCurrentRadioUnlimited5g(
            state = liveRadioState,
            planSupports5gUnlimited = plan.supports5gUnlimited,
            verificationMode = verificationMode,
            manual5gOverride = plan.isUnmetered5gEnabled
        )
        val isUnmeteredNow = isFreeWindowActive || isFiveGUnlimitedNow
        val radioStatusLabel = if (plan.isUnmetered5gEnabled) {
            "5G Override"
        } else {
            liveRadioState.conciseStatusLabel(verificationMode)
        }

        val todayKey = QuotaRepository.todayDateKey(nowEpochMs)
        val ledgerByDate = ledgers.associateBy { it.dateKey }
        val todayLedger = ledgerByDate[todayKey]

        val effectiveUsedTodayMb = computeEffectiveUsed(todayLedger)
        val offPeakTodayMb = todayLedger?.unmeteredWindowMb ?: 0.0
        val todayTotalMobileMb = maxOf(
            todayLedger?.measuredMobileMb ?: 0.0,
            effectiveUsedTodayMb + (todayLedger?.fiveGUnmeteredMb ?: 0.0) + offPeakTodayMb
        )
        // 5G usage today is strictly Total Today - 4G Today (minus any off-peak window) when plan supports 5G Unlimited
        val fiveGTodayMb = if (plan.supports5gUnlimited) {
            (todayTotalMobileMb - effectiveUsedTodayMb - offPeakTodayMb).coerceAtLeast(0.0)
        } else {
            0.0
        }
        val unmeteredTodayMb = fiveGTodayMb + offPeakTodayMb
        val hasUncalibratedPreInstallToday = todayLedger != null &&
            todayLedger.isBackfilled &&
            todayLedger.calibrationUsedOverrideMb == null &&
            todayTotalMobileMb > 10.0 &&
            plan.supports5gUnlimited

        val effectiveBasePoolUsedMb = when (cadence) {
            QuotaCadence.DAILY_RESET -> effectiveUsedTodayMb
            QuotaCadence.BULK_LUMPSUM, QuotaCadence.BILLING_CYCLE -> {
                ledgers.sumOf { computeEffectiveUsed(it) }
            }
        }

        val baseQuotaMb = plan.quotaMb.coerceAtLeast(1.0)
        val baseUsedMb = effectiveBasePoolUsedMb.coerceAtMost(baseQuotaMb)
        val baseRemainingMb = (baseQuotaMb - baseUsedMb).coerceAtLeast(0.0)
        var overflowMb = (effectiveBasePoolUsedMb - baseQuotaMb).coerceAtLeast(0.0)

        val rolloverUnlockedNow = when (rolloverMode) {
            RolloverMode.NONE -> false
            RolloverMode.WEEKEND_SAT_SUN -> isWeekend
            RolloverMode.MONTHLY_CAP -> true
        }
        val rolloverTotalMb = plan.accumulatedRolloverMb.coerceAtLeast(0.0)
        val rolloverConsumedMb = if (rolloverUnlockedNow && rolloverTotalMb > 0.0) {
            val drained = overflowMb.coerceAtMost(rolloverTotalMb)
            overflowMb -= drained
            drained
        } else {
            0.0
        }
        val rolloverRemainingMb = (rolloverTotalMb - rolloverConsumedMb).coerceAtLeast(0.0)

        val validBuckets = buckets
            .filter { it.expiresAtEpochMs > nowEpochMs && it.totalMb > 0.0 }
            .sortedWith(
                compareBy<AddonBucketEntity>(
                    { bucketPriority(BucketType.fromString(it.bucketType)) },
                    { it.expiresAtEpochMs }
                )
            )

        val resolvedBuckets = mutableListOf<ActiveBucketState>()
        var bonusRemainingSum = 0.0
        var boosterRemainingSum = 0.0

        for (bucket in validBuckets) {
            val type = BucketType.fromString(bucket.bucketType)
            val preRemaining = (bucket.totalMb - bucket.consumedMb).coerceAtLeast(0.0)
            val drainedNow = overflowMb.coerceAtMost(preRemaining)
            overflowMb -= drainedNow
            val remaining = (preRemaining - drainedNow).coerceAtLeast(0.0)
            val used = (bucket.totalMb - remaining).coerceAtLeast(0.0)

            when (type) {
                BucketType.BONUS_FREEBIE, BucketType.CARRYOVER -> bonusRemainingSum += remaining
                BucketType.TOPUP_BOOSTER -> boosterRemainingSum += remaining
            }

            resolvedBuckets.add(
                ActiveBucketState(
                    id = bucket.id,
                    title = bucket.title,
                    bucketType = type,
                    totalMb = bucket.totalMb,
                    remainingMb = remaining,
                    usedMb = used,
                    priceInr = bucket.priceInr,
                    expiresAtEpochMs = bucket.expiresAtEpochMs,
                    isUnlockedNow = true,
                    statusNote = DataFormatters.formatRemainingTime(bucket.expiresAtEpochMs, nowEpochMs)
                )
            )
        }

        val totalReserveRemainingMb =
            (if (rolloverUnlockedNow) rolloverRemainingMb else 0.0) +
                bonusRemainingSum +
                boosterRemainingSum

        val totalAvailableNowMb = baseRemainingMb + totalReserveRemainingMb
        val totalCapacityNowMb = baseQuotaMb +
            (if (rolloverUnlockedNow) rolloverTotalMb else 0.0) +
            resolvedBuckets.sumOf { it.totalMb }

        val dailyFractionRemaining = (baseRemainingMb / baseQuotaMb).toFloat().coerceIn(0f, 1f)
        val dailyPercentUsed = ((baseUsedMb / baseQuotaMb) * 100.0).toInt().coerceIn(0, 100)

        val startOfDayMs = DataFormatters.startOfTodayEpochMs(nowEpochMs, plan.resetHourLocal)
        val nextResetMs = DataFormatters.nextResetEpochMs(nowEpochMs, plan.resetHourLocal)
        val elapsedHours = ((nowEpochMs - startOfDayMs).toDouble() / (1000.0 * 60.0 * 60.0))
            .coerceAtLeast(0.25)
        val hoursUntilReset = ceil((nextResetMs - nowEpochMs).toDouble() / (1000.0 * 60.0 * 60.0))
            .toInt()
            .coerceIn(1, 24)

        val burnRateMbPerHour = if (effectiveUsedTodayMb > 1.0) {
            effectiveUsedTodayMb / elapsedHours
        } else {
            0.0
        }

        val (projectedLabel, projectedHour) = when {
            isFiveGUnlimitedNow -> "$radioStatusLabel · 0 MB/h" to null
            isFreeWindowActive -> "Free window" to null
            baseRemainingMb <= 0.5 && totalReserveRemainingMb <= 0.5 -> "Exhausted" to currentHour
            baseRemainingMb <= 0.5 -> "Reserve · ${DataFormatters.formatCompactDataMb(totalReserveRemainingMb)}" to currentHour
            burnRateMbPerHour < 5.0 -> "Resets in ${hoursUntilReset}h" to null
            else -> {
                val hoursLeftAtPace = baseRemainingMb / burnRateMbPerHour
                if (hoursLeftAtPace >= hoursUntilReset) {
                    "Resets in ${hoursUntilReset}h" to null
                } else {
                    val exhaustEpoch = nowEpochMs + (hoursLeftAtPace * 3600_000.0).toLong()
                    val exhaustCal = Calendar.getInstance().apply { timeInMillis = exhaustEpoch }
                    val exhaustH = exhaustCal.get(Calendar.HOUR_OF_DAY)
                    val exhaustM = exhaustCal.get(Calendar.MINUTE)
                    val amPm = if (exhaustH < 12) "AM" else "PM"
                    val h12 = when {
                        exhaustH == 0 -> 12
                        exhaustH > 12 -> exhaustH - 12
                        else -> exhaustH
                    }
                    String.format("Ends ~%d:%02d %s", h12, exhaustM, amPm) to exhaustH
                }
            }
        }

        val health = when {
            isUnmeteredNow -> QuotaHealth.UNMETERED
            dailyPercentUsed >= 95 -> QuotaHealth.CRITICAL
            dailyPercentUsed >= 80 -> QuotaHealth.WARNING
            dailyPercentUsed >= 55 -> QuotaHealth.MODERATE
            else -> QuotaHealth.SAFE
        }

        val activeWindowBanner = when {
            isFiveGUnlimitedNow -> "$radioStatusLabel · Unmetered"
            isFreeWindowActive -> "Free · ${DataFormatters.formatHourRange(plan.freeWindowStartHour, plan.freeWindowEndHour)}"
            else -> null
        }

        val totalDays = plan.validityDays.coerceAtLeast(1)
        val elapsedDays = TimeUnit.MILLISECONDS.toDays((nowEpochMs - plan.startDateEpochMs).coerceAtLeast(0L)).toInt() + 1
        val cycleDayIndex = elapsedDays.coerceIn(1, totalDays)
        val cycleDaysRemaining = TimeUnit.MILLISECONDS.toDays((plan.endDateEpochMs - nowEpochMs).coerceAtLeast(0L)).toInt()

        val expiringSoonBucket = resolvedBuckets.firstOrNull { bucket ->
            val remHours = TimeUnit.MILLISECONDS.toHours((bucket.expiresAtEpochMs - nowEpochMs).coerceAtLeast(0L))
            remHours in 1..48 && bucket.remainingMb > 10.0
        }

        val last7Days = (6 downTo 0).map { daysAgo ->
            val dayEpoch = nowEpochMs - TimeUnit.DAYS.toMillis(daysAgo.toLong())
            val key = QuotaRepository.todayDateKey(dayEpoch)
            val entry = ledgerByDate[key]
            val isToday = daysAgo == 0
            val entryTotalMb = if (isToday) {
                todayTotalMobileMb
            } else {
                maxOf(
                    entry?.measuredMobileMb ?: 0.0,
                    (entry?.fourGMeteredMb ?: 0.0) + (entry?.fiveGUnmeteredMb ?: 0.0) + (entry?.unmeteredWindowMb ?: 0.0)
                )
            }
            DailyUsagePoint(
                dateKey = key,
                dayLabel = if (isToday) "Today" else DataFormatters.formatDayLabel(key),
                totalMobileMb = entryTotalMb,
                usedMb = if (isToday) effectiveUsedTodayMb else 0.0,
                fiveGUnmeteredMb = if (isToday) fiveGTodayMb else 0.0,
                quotaMb = if (cadence == QuotaCadence.DAILY_RESET) baseQuotaMb else (baseQuotaMb / totalDays),
                unmeteredMb = if (isToday) unmeteredTodayMb else 0.0,
                showRadioSplit = isToday && plan.supports5gUnlimited
            )
        }

        return QuotaSnapshot(
            plan = plan,
            carrier = carrier,
            cadence = cadence,
            rolloverMode = rolloverMode,
            verificationMode = verificationMode,
            radioStatusLabel = radioStatusLabel,
            baseQuotaMb = baseQuotaMb,
            baseUsedMb = baseUsedMb,
            baseRemainingMb = baseRemainingMb,
            rolloverTotalMb = rolloverTotalMb,
            rolloverRemainingMb = rolloverRemainingMb,
            rolloverUnlockedNow = rolloverUnlockedNow,
            bonusRemainingMb = bonusRemainingSum,
            boosterRemainingMb = boosterRemainingSum,
            totalReserveRemainingMb = totalReserveRemainingMb,
            totalAvailableNowMb = totalAvailableNowMb,
            totalCapacityNowMb = totalCapacityNowMb,
            effectiveUsedTodayMb = effectiveUsedTodayMb,
            fourGMeteredTodayMb = effectiveUsedTodayMb,
            fiveGUnmeteredTodayMb = fiveGTodayMb,
            todayTotalMobileMb = todayTotalMobileMb,
            hasUncalibratedPreInstallToday = hasUncalibratedPreInstallToday,
            unmeteredUsedTodayMb = unmeteredTodayMb,
            dailyFractionRemaining = dailyFractionRemaining,
            dailyPercentUsed = dailyPercentUsed,
            isFreeWindowActiveNow = isFreeWindowActive,
            isFiveGUnlimitedActiveNow = isFiveGUnlimitedNow,
            isUnmeteredNow = isUnmeteredNow,
            activeWindowBanner = activeWindowBanner,
            burnRateMbPerHour = burnRateMbPerHour,
            projectedDepletionLabel = projectedLabel,
            projectedExhaustHour = projectedHour,
            health = health,
            cycleDayIndex = cycleDayIndex,
            cycleDaysRemaining = cycleDaysRemaining,
            hoursUntilReset = hoursUntilReset,
            activeBuckets = resolvedBuckets,
            expiringSoonBucket = expiringSoonBucket,
            last7Days = last7Days
        )
    }

    /**
     * Computes ONLY the metered 4G usage that counts against the active daily/cycle cap.
     * Pre-install backfilled historical bytes and 5G Unlimited traffic are strictly excluded.
     */
    fun computeEffectiveUsed(ledger: UsageLedgerEntity?): Double {
        if (ledger == null) return 0.0
        val override = ledger.calibrationUsedOverrideMb
        return if (override != null) {
            val baseFromCalib = maxOf(override, ledger.fourGMeteredMb)
            (baseFromCalib + ledger.manualDeltaMb).coerceAtLeast(0.0)
        } else if (ledger.isBackfilled) {
            // Historical or uncalibrated pre-install ledger: only count live post-install 4G deltas & manual edits
            (ledger.fourGMeteredMb + ledger.manualDeltaMb).coerceAtLeast(0.0)
        } else {
            val meteredMeasured = if (ledger.fourGMeteredMb > 0.0 || ledger.fiveGUnmeteredMb > 0.0 || ledger.unmeteredWindowMb > 0.0) {
                ledger.fourGMeteredMb
            } else {
                ledger.measuredMobileMb.coerceAtLeast(0.0)
            }
            (meteredMeasured + ledger.manualDeltaMb).coerceAtLeast(0.0)
        }
    }

    private fun bucketPriority(type: BucketType): Int = when (type) {
        BucketType.CARRYOVER -> 0
        BucketType.BONUS_FREEBIE -> 1
        BucketType.TOPUP_BOOSTER -> 2
    }

    fun isWithinHourWindow(currentHour: Int, startHour: Int, endHour: Int): Boolean {
        if (startHour < 0 || endHour < 0 || startHour == endHour) return false
        return if (startHour < endHour) {
            currentHour in startHour until endHour
        } else {
            currentHour >= startHour || currentHour < endHour
        }
    }
}
