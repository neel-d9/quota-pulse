package com.example.data.repository

import com.example.data.local.AddonBucketEntity
import com.example.data.local.AlertConfigEntity
import com.example.data.local.IndianIspCatalogSeed
import com.example.data.local.IspPresetEntity
import com.example.data.local.QuotaDao
import com.example.data.local.UsageLedgerEntity
import com.example.data.local.UserPlanEntity
import com.example.data.model.BucketType
import com.example.data.model.FiveGVerificationMode
import com.example.data.model.RolloverMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class QuotaRepository(private val dao: QuotaDao) {

    val activePlans: Flow<List<UserPlanEntity>> = dao.observeActivePlans()
    val allPlans: Flow<List<UserPlanEntity>> = dao.observeAllPlans()
    val allBuckets: Flow<List<AddonBucketEntity>> = dao.observeAllBuckets()
    val allLedgers: Flow<List<UsageLedgerEntity>> = dao.observeAllLedgers()
    val allPresets: Flow<List<IspPresetEntity>> = dao.observeAllPresets()
    val alertConfig: Flow<AlertConfigEntity> = dao.observeAlertConfig().map { it ?: AlertConfigEntity() }

    suspend fun ensureSeeded() {
        if (dao.getPresetCount() == 0) {
            dao.insertPresets(IndianIspCatalogSeed.getInitialPresets())
        }
        if (dao.getAlertConfigOnce() == null) {
            dao.upsertAlertConfig(AlertConfigEntity())
        }
    }

    suspend fun getActivePlansOnce(): List<UserPlanEntity> = dao.getActivePlansOnce()

    suspend fun getBucketsForPlanOnce(planId: Long): List<AddonBucketEntity> =
        dao.getBucketsForPlanOnce(planId)

    suspend fun getLedgerForPlanOnce(planId: Long): List<UsageLedgerEntity> =
        dao.getLedgerForPlanOnce(planId)

    suspend fun getAlertConfigOnce(): AlertConfigEntity =
        dao.getAlertConfigOnce() ?: AlertConfigEntity().also { dao.upsertAlertConfig(it) }

    suspend fun activatePlan(
        plan: UserPlanEntity,
        initialBonusMb: Double = 0.0,
        bonusTitle: String = "Plan Bonus Data",
        initialUsedTodayMb: Double? = null,
        currentOsTodayMobileMb: Double = 0.0
    ): Long {
        dao.deactivatePlansForSim(plan.simSlot)
        val newPlanId = dao.insertPlan(plan.copy(isActive = true))

        if (initialBonusMb > 0.0) {
            dao.insertBucket(
                AddonBucketEntity(
                    planId = newPlanId,
                    title = bonusTitle,
                    bucketType = BucketType.BONUS_FREEBIE.name,
                    totalMb = initialBonusMb,
                    consumedMb = 0.0,
                    priceInr = 0,
                    purchasedAtEpochMs = plan.startDateEpochMs,
                    expiresAtEpochMs = plan.endDateEpochMs,
                    inheritsBaseValidity = true
                )
            )
        }

        // Anchor today's pre-install cellular traffic so it is never falsely dumped into the 4G cap.
        // If user entered their carrier app's 4G counter, use it; otherwise assume 0 MB 4G pre-install
        // for 5G-unlimited plans and compute 5G = Total today - 4G today.
        val safeOsTodayMb = currentOsTodayMobileMb.coerceAtLeast(0.0)
        if (initialUsedTodayMb != null || safeOsTodayMb > 0.0) {
            val todayKey = todayDateKey()
            val fourGMb = when {
                initialUsedTodayMb != null -> initialUsedTodayMb.coerceAtLeast(0.0)
                plan.supports5gUnlimited -> 0.0
                else -> safeOsTodayMb
            }
            val totalTodayMb = maxOf(safeOsTodayMb, fourGMb)
            val fiveGMb = if (plan.supports5gUnlimited) {
                (totalTodayMb - fourGMb).coerceAtLeast(0.0)
            } else {
                0.0
            }
            dao.upsertLedger(
                UsageLedgerEntity(
                    planId = newPlanId,
                    dateKey = todayKey,
                    measuredMobileMb = totalTodayMb,
                    fourGMeteredMb = fourGMb,
                    fiveGUnmeteredMb = fiveGMb,
                    calibrationUsedOverrideMb = initialUsedTodayMb?.coerceAtLeast(0.0),
                    calibrationMeasuredAtTimeMb = if (initialUsedTodayMb != null) totalTodayMb else 0.0,
                    isBackfilled = initialUsedTodayMb == null && safeOsTodayMb > 0.0 && plan.supports5gUnlimited,
                    updatedAtEpochMs = System.currentTimeMillis()
                )
            )
        }
        return newPlanId
    }

    suspend fun updatePlan(plan: UserPlanEntity) = dao.updatePlan(plan)

    suspend fun toggle5gUnmetered(plan: UserPlanEntity) {
        dao.updatePlan(plan.copy(isUnmetered5gEnabled = !plan.isUnmetered5gEnabled))
    }

    suspend fun togglePlan5gRule(plan: UserPlanEntity, supports5g: Boolean, mode: FiveGVerificationMode) {
        dao.updatePlan(
            plan.copy(
                supports5gUnlimited = supports5g,
                fiveGVerificationMode = mode.name
            )
        )
    }

    /**
     * Backfills past mid-cycle days prior to today from Android's OS-stored historical
     * NetworkStatsManager mobile buckets. Never overwrites live-tracked days.
     */
    suspend fun backfillCycleHistory(
        plan: UserPlanEntity,
        dailyMobileMbMap: Map<String, Double>
    ): Int {
        if (dailyMobileMbMap.isEmpty()) return 0
        val todayKey = todayDateKey()
        var importedCount = 0
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val nowCal = Calendar.getInstance()
        val currentWeek = nowCal.get(Calendar.WEEK_OF_YEAR)
        val currentYear = nowCal.get(Calendar.YEAR)
        var estimatedWeekdayRolloverMb = 0.0

        dailyMobileMbMap.forEach { (dateKey, totalMb) ->
            if (dateKey >= todayKey) return@forEach
            val existing = dao.getLedgerEntry(plan.id, dateKey)
            if (existing != null && !existing.isBackfilled) return@forEach
            if (existing != null && existing.measuredMobileMb >= totalMb - 0.5) return@forEach

            // Store past cycle days in the unified total cellular bucket only (never dump into 4G cap)
            dao.upsertLedger(
                UsageLedgerEntity(
                    planId = plan.id,
                    dateKey = dateKey,
                    measuredMobileMb = totalMb,
                    fourGMeteredMb = 0.0,
                    fiveGUnmeteredMb = 0.0,
                    unmeteredWindowMb = 0.0,
                    manualDeltaMb = 0.0,
                    isBackfilled = true,
                    updatedAtEpochMs = System.currentTimeMillis()
                )
            )
            importedCount++

            if (RolloverMode.fromString(plan.rolloverMode) == RolloverMode.WEEKEND_SAT_SUN) {
                try {
                    val parsed = sdf.parse(dateKey)
                    if (parsed != null) {
                        val dayCal = Calendar.getInstance().apply { time = parsed }
                        val dow = dayCal.get(Calendar.DAY_OF_WEEK)
                        val isWeekday = dow in Calendar.MONDAY..Calendar.FRIDAY
                        if (isWeekday &&
                            dayCal.get(Calendar.YEAR) == currentYear &&
                            dayCal.get(Calendar.WEEK_OF_YEAR) == currentWeek
                        ) {
                            estimatedWeekdayRolloverMb += (plan.quotaMb - totalMb).coerceAtLeast(0.0)
                        }
                    }
                } catch (_: Exception) {
                    // Ignore parse issue
                }
            }
        }

        if (importedCount > 0 &&
            plan.accumulatedRolloverMb <= 0.1 &&
            estimatedWeekdayRolloverMb > 1.0 &&
            RolloverMode.fromString(plan.rolloverMode) == RolloverMode.WEEKEND_SAT_SUN
        ) {
            updateRolloverPool(plan, estimatedWeekdayRolloverMb)
        }
        return importedCount
    }

    suspend fun addAddonBucket(
        planId: Long,
        title: String,
        bucketType: BucketType,
        totalMb: Double,
        priceInr: Int,
        validityDays: Int,
        inheritsBaseValidity: Boolean,
        basePlanEndEpochMs: Long
    ): Long {
        val now = System.currentTimeMillis()
        val expiresAt = if (inheritsBaseValidity) {
            basePlanEndEpochMs
        } else {
            now + TimeUnit.DAYS.toMillis(validityDays.coerceAtLeast(1).toLong())
        }
        return dao.insertBucket(
            AddonBucketEntity(
                planId = planId,
                title = title,
                bucketType = bucketType.name,
                totalMb = totalMb,
                consumedMb = 0.0,
                priceInr = priceInr,
                purchasedAtEpochMs = now,
                expiresAtEpochMs = expiresAt,
                inheritsBaseValidity = inheritsBaseValidity
            )
        )
    }

    suspend fun deleteBucket(bucketId: Long) = dao.deleteBucketById(bucketId)

    suspend fun logManualUsage(
        planId: Long,
        deltaMb: Double,
        asFiveGUnlimited: Boolean = false,
        dateKey: String = todayDateKey()
    ) {
        val existing = dao.getLedgerEntry(planId, dateKey)
            ?: UsageLedgerEntity(planId = planId, dateKey = dateKey)
        val updated = if (asFiveGUnlimited) {
            existing.copy(
                fiveGUnmeteredMb = (existing.fiveGUnmeteredMb + deltaMb).coerceAtLeast(0.0),
                updatedAtEpochMs = System.currentTimeMillis()
            )
        } else {
            existing.copy(
                manualDeltaMb = (existing.manualDeltaMb + deltaMb).coerceAtLeast(-(existing.measuredMobileMb + existing.fourGMeteredMb)),
                updatedAtEpochMs = System.currentTimeMillis()
            )
        }
        dao.upsertLedger(updated)
    }

    suspend fun calibrateRemainingToday(
        planId: Long,
        targetRemainingMb: Double,
        dailyOrCycleQuotaMb: Double,
        currentMeasuredMobileMb: Double,
        supports5gUnlimited: Boolean = true,
        dateKey: String = todayDateKey()
    ) {
        val usedOverride = (dailyOrCycleQuotaMb - targetRemainingMb).coerceAtLeast(0.0)
        calibrateFourGUsedToday(
            planId = planId,
            fourGUsedMb = usedOverride,
            currentMeasuredMobileMb = currentMeasuredMobileMb,
            supports5gUnlimited = supports5gUnlimited,
            dateKey = dateKey
        )
    }

    /**
     * Sets exact 4G metered usage from the user's carrier app (MyJio / Airtel Thanks / Vi)
     * and derives today's 5G Unlimited usage cleanly as (Total Cellular Today - 4G Today).
     */
    suspend fun calibrateFourGUsedToday(
        planId: Long,
        fourGUsedMb: Double,
        currentMeasuredMobileMb: Double,
        supports5gUnlimited: Boolean = true,
        dateKey: String = todayDateKey()
    ) {
        val safeFourG = fourGUsedMb.coerceAtLeast(0.0)
        val existing = dao.getLedgerEntry(planId, dateKey)
            ?: UsageLedgerEntity(planId = planId, dateKey = dateKey)
        val totalToday = maxOf(currentMeasuredMobileMb, existing.measuredMobileMb, safeFourG)
        val derivedFiveG = if (supports5gUnlimited) {
            (totalToday - safeFourG - existing.unmeteredWindowMb).coerceAtLeast(0.0)
        } else {
            0.0
        }
        dao.upsertLedger(
            existing.copy(
                measuredMobileMb = totalToday,
                fourGMeteredMb = safeFourG,
                fiveGUnmeteredMb = derivedFiveG,
                manualDeltaMb = 0.0,
                calibrationUsedOverrideMb = safeFourG,
                calibrationMeasuredAtTimeMb = totalToday,
                isBackfilled = false,
                updatedAtEpochMs = System.currentTimeMillis()
            )
        )
    }

    /**
     * Real-time attribution from RadioSplitMonitorService: routes exact mobile byte deltas
     * into either 5G Unlimited, Off-Peak Free Window, or 4G Metered quota.
     */
    suspend fun recordRadioSplitDelta(
        planId: Long,
        deltaMb: Double,
        isFiveGUnlimited: Boolean,
        isOffPeakFreeWindow: Boolean,
        dateKey: String = todayDateKey()
    ) {
        if (deltaMb <= 0.0) return
        val existing = dao.getLedgerEntry(planId, dateKey)
            ?: UsageLedgerEntity(planId = planId, dateKey = dateKey)

        val nextMeasured = existing.measuredMobileMb + deltaMb
        val updated = when {
            isFiveGUnlimited -> existing.copy(
                measuredMobileMb = nextMeasured,
                fiveGUnmeteredMb = existing.fiveGUnmeteredMb + deltaMb,
                updatedAtEpochMs = System.currentTimeMillis()
            )
            isOffPeakFreeWindow -> existing.copy(
                measuredMobileMb = nextMeasured,
                unmeteredWindowMb = existing.unmeteredWindowMb + deltaMb,
                updatedAtEpochMs = System.currentTimeMillis()
            )
            else -> existing.copy(
                measuredMobileMb = nextMeasured,
                fourGMeteredMb = existing.fourGMeteredMb + deltaMb,
                updatedAtEpochMs = System.currentTimeMillis()
            )
        }
        dao.upsertLedger(updated)
    }

    suspend fun recordMeasuredMobileUsage(
        planId: Long,
        measuredMobileMb: Double,
        isFiveGUnlimitedNow: Boolean,
        isOffPeakFreeNow: Boolean,
        dateKey: String = todayDateKey()
    ) {
        val existing = dao.getLedgerEntry(planId, dateKey)
            ?: UsageLedgerEntity(planId = planId, dateKey = dateKey)
        val delta = (measuredMobileMb - existing.measuredMobileMb).coerceAtLeast(0.0)
        if (delta <= 0.0 && existing.measuredMobileMb > 0.0) return

        val nextFourG = if (!isFiveGUnlimitedNow && !isOffPeakFreeNow) {
            existing.fourGMeteredMb + delta
        } else {
            existing.fourGMeteredMb
        }
        val nextFiveG = if (isFiveGUnlimitedNow) {
            existing.fiveGUnmeteredMb + delta
        } else {
            existing.fiveGUnmeteredMb
        }
        val nextOffPeak = if (!isFiveGUnlimitedNow && isOffPeakFreeNow) {
            existing.unmeteredWindowMb + delta
        } else {
            existing.unmeteredWindowMb
        }

        dao.upsertLedger(
            existing.copy(
                measuredMobileMb = measuredMobileMb.coerceAtLeast(existing.measuredMobileMb),
                fourGMeteredMb = nextFourG,
                fiveGUnmeteredMb = nextFiveG,
                unmeteredWindowMb = nextOffPeak,
                updatedAtEpochMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun updateRolloverPool(plan: UserPlanEntity, newRolloverMb: Double) {
        val capped = if (plan.rolloverCapMb > 0.0) {
            newRolloverMb.coerceIn(0.0, plan.rolloverCapMb)
        } else {
            newRolloverMb.coerceAtLeast(0.0)
        }
        dao.updatePlan(plan.copy(accumulatedRolloverMb = capped))
    }

    suspend fun saveCustomPreset(preset: IspPresetEntity): Long =
        dao.insertPreset(preset.copy(isCustomUserPreset = true, lastUpdatedLabel = "Custom"))

    suspend fun updatePreset(preset: IspPresetEntity) = dao.updatePreset(preset)

    suspend fun deletePreset(presetId: Long) = dao.deletePresetById(presetId)

    suspend fun saveAlertConfig(config: AlertConfigEntity) = dao.upsertAlertConfig(config)

    companion object {
        fun todayDateKey(epochMs: Long = System.currentTimeMillis()): String {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            return sdf.format(Date(epochMs))
        }
    }
}
