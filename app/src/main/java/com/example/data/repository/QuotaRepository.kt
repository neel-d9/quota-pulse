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
        initialUsedTodayMb: Double? = null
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

        if (initialUsedTodayMb != null && initialUsedTodayMb >= 0.0) {
            val todayKey = todayDateKey()
            dao.upsertLedger(
                UsageLedgerEntity(
                    planId = newPlanId,
                    dateKey = todayKey,
                    fourGMeteredMb = initialUsedTodayMb,
                    calibrationUsedOverrideMb = initialUsedTodayMb,
                    calibrationMeasuredAtTimeMb = 0.0,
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

            dao.upsertLedger(
                UsageLedgerEntity(
                    planId = plan.id,
                    dateKey = dateKey,
                    measuredMobileMb = totalMb,
                    fourGMeteredMb = totalMb,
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

    /**
     * Allows flipping a pre-install backfilled day between 4G Metered and 5G Unlimited
     * (since Android's historical OS buckets combine cellular bytes without a 4G/5G tag).
     */
    suspend fun toggleBackfilledDayAsFiveG(planId: Long, dateKey: String): Boolean {
        val existing = dao.getLedgerEntry(planId, dateKey) ?: return false
        if (!existing.isBackfilled) return false
        val total = maxOf(existing.measuredMobileMb, existing.fourGMeteredMb + existing.fiveGUnmeteredMb)
        val markAs5g = existing.fourGMeteredMb > existing.fiveGUnmeteredMb
        val updated = if (markAs5g) {
            existing.copy(
                fourGMeteredMb = 0.0,
                fiveGUnmeteredMb = total,
                updatedAtEpochMs = System.currentTimeMillis()
            )
        } else {
            existing.copy(
                fourGMeteredMb = total,
                fiveGUnmeteredMb = 0.0,
                updatedAtEpochMs = System.currentTimeMillis()
            )
        }
        dao.upsertLedger(updated)
        return markAs5g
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
        dateKey: String = todayDateKey()
    ) {
        val usedOverride = (dailyOrCycleQuotaMb - targetRemainingMb).coerceAtLeast(0.0)
        val existing = dao.getLedgerEntry(planId, dateKey)
            ?: UsageLedgerEntity(planId = planId, dateKey = dateKey)
        dao.upsertLedger(
            existing.copy(
                measuredMobileMb = currentMeasuredMobileMb.coerceAtLeast(existing.measuredMobileMb),
                fourGMeteredMb = usedOverride,
                manualDeltaMb = 0.0,
                calibrationUsedOverrideMb = usedOverride,
                calibrationMeasuredAtTimeMb = currentMeasuredMobileMb.coerceAtLeast(existing.measuredMobileMb),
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
