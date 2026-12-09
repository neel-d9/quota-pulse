package com.example.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.local.QuotaDatabase
import com.example.data.model.FiveGVerificationMode
import com.example.data.model.RolloverMode
import com.example.data.repository.QuotaRepository
import com.example.domain.DataFormatters
import com.example.domain.StackedQuotaCalculator
import com.example.telemetry.RadioGenerationTracker
import com.example.telemetry.UsageTelemetryProvider
import com.example.widget.QuotaWidgetProvider
import java.util.Calendar
import java.util.concurrent.TimeUnit

class QuotaMonitorWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val db = QuotaDatabase.getInstance(applicationContext)
        val repo = QuotaRepository(db.quotaDao())
        val telemetry = UsageTelemetryProvider(applicationContext)
        val notifier = QuotaAlertNotifier(applicationContext)

        RadioGenerationTracker.startListening(applicationContext)
        val radio = RadioGenerationTracker.radioState.value

        val plans = repo.getActivePlansOnce()
        val primaryPlan = plans.firstOrNull() ?: return Result.success()

        val reading = telemetry.readTodayMobileUsage(primaryPlan.resetHourLocal)
        val currentHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val isFreeNow = StackedQuotaCalculator.isWithinHourWindow(
            currentHour = currentHour,
            startHour = primaryPlan.freeWindowStartHour,
            endHour = primaryPlan.freeWindowEndHour
        )
        val mode = FiveGVerificationMode.fromString(primaryPlan.fiveGVerificationMode)
        val is5gFreeNow = RadioGenerationTracker.isCurrentRadioUnlimited5g(
            state = radio,
            planSupports5gUnlimited = primaryPlan.supports5gUnlimited,
            verificationMode = mode,
            manual5gOverride = primaryPlan.isUnmetered5gEnabled
        )
        if (reading.todayMobileMb > 0.0 && !radio.isLiveGuardRunning) {
            repo.recordMeasuredMobileUsage(
                planId = primaryPlan.id,
                measuredMobileMb = reading.todayMobileMb,
                isFiveGUnlimitedNow = is5gFreeNow,
                isOffPeakFreeNow = isFreeNow
            )
        }

        val buckets = repo.getBucketsForPlanOnce(primaryPlan.id)
        val ledgers = repo.getLedgerForPlanOnce(primaryPlan.id)
        val snapshot = StackedQuotaCalculator.calculate(primaryPlan, buckets, ledgers, radio)
        val config = repo.getAlertConfigOnce()
        val todayKey = QuotaRepository.todayDateKey()

        if (config.alertsEnabled && !snapshot.isUnmeteredNow) {
            val triggeredKey: String?
            val alertTitle: String
            val alertMsg: String

            when {
                config.warnAt100Percent && snapshot.dailyPercentUsed >= 100 -> {
                    triggeredKey = "pct_100"
                    alertTitle = "${snapshot.carrier.shortBadge} Daily 4G Quota Exhausted"
                    alertMsg = if (snapshot.totalReserveRemainingMb > 1.0) {
                        "Base 4G cap hit 0 MB. Now draining ${DataFormatters.formatDataMb(snapshot.totalReserveRemainingMb)} from your reserve stack."
                    } else {
                        "Daily 4G quota exhausted. Enable Data Saver or log a top-up booster."
                    }
                }
                config.warnAt90Percent && snapshot.dailyPercentUsed >= 90 -> {
                    triggeredKey = "pct_90"
                    alertTitle = "${snapshot.carrier.shortBadge} 90% Daily 4G Data Used"
                    alertMsg = "Only ${DataFormatters.formatDataMb(snapshot.baseRemainingMb)} left before reserve or throttle."
                }
                config.warnAt80Percent && snapshot.dailyPercentUsed >= 80 -> {
                    triggeredKey = "pct_80"
                    alertTitle = "${snapshot.carrier.shortBadge} 80% Daily 4G Data Used"
                    alertMsg = "${DataFormatters.formatDataMb(snapshot.baseRemainingMb)} remaining today · ${snapshot.projectedDepletionLabel}."
                }
                config.warnAt50Percent && snapshot.dailyPercentUsed >= 50 -> {
                    triggeredKey = "pct_50"
                    alertTitle = "${snapshot.carrier.shortBadge} 50% Halfway Check"
                    alertMsg = "${DataFormatters.formatDataMb(snapshot.baseRemainingMb)} remaining for the next ${snapshot.hoursUntilReset}h."
                }
                config.enablePaceAlert &&
                    snapshot.projectedExhaustHour != null &&
                    snapshot.projectedExhaustHour < config.paceTargetHour -> {
                    triggeredKey = "pace_warn"
                    alertTitle = "Fast 4G Burn Detected"
                    alertMsg = "At current speed (${snapshot.burnRateMbPerHour.toInt()} MB/hr), daily 4G cap ${snapshot.projectedDepletionLabel}."
                }
                else -> {
                    triggeredKey = null
                    alertTitle = ""
                    alertMsg = ""
                }
            }

            if (triggeredKey != null &&
                !(config.lastAlertDateKey == todayKey && config.lastAlertSentKey == triggeredKey)
            ) {
                notifier.sendQuotaAlert(alertTitle, alertMsg)
                repo.saveAlertConfig(
                    config.copy(
                        lastAlertSentKey = triggeredKey,
                        lastAlertDateKey = todayKey
                    )
                )
            }

            if (config.enableExpiryReminder) {
                val remHoursPlan = TimeUnit.MILLISECONDS.toHours(
                    (primaryPlan.endDateEpochMs - System.currentTimeMillis()).coerceAtLeast(0L)
                )
                val expiryKey = "expiry_$todayKey"
                if (remHoursPlan in 1..config.expiryLeadHours.toLong() && config.lastAlertSentKey != expiryKey) {
                    notifier.sendReminder(
                        title = "${primaryPlan.planName} Expires Soon",
                        message = "Less than ${remHoursPlan}h remaining on your base plan."
                    )
                    repo.saveAlertConfig(config.copy(lastAlertSentKey = expiryKey, lastAlertDateKey = todayKey))
                } else if (snapshot.expiringSoonBucket != null) {
                    val b = snapshot.expiringSoonBucket
                    val bKey = "bucket_exp_${b.id}_$todayKey"
                    if (config.lastAlertSentKey != bKey) {
                        notifier.sendReminder(
                            title = "${b.title} Expiring Soon",
                            message = "${DataFormatters.formatDataMb(b.remainingMb)} unused · ${b.statusNote}."
                        )
                        repo.saveAlertConfig(config.copy(lastAlertSentKey = bKey, lastAlertDateKey = todayKey))
                    }
                }
            }

            if (config.enableRolloverNotice &&
                snapshot.rolloverMode == RolloverMode.WEEKEND_SAT_SUN &&
                snapshot.rolloverUnlockedNow &&
                snapshot.rolloverRemainingMb > 50.0
            ) {
                val rollKey = "rollover_$todayKey"
                if (config.lastAlertSentKey != rollKey) {
                    notifier.sendReminder(
                        title = "Weekend Rollover Unlocked",
                        message = "${DataFormatters.formatDataMb(snapshot.rolloverRemainingMb)} rollover data is now active for Saturday & Sunday."
                    )
                    repo.saveAlertConfig(config.copy(lastAlertSentKey = rollKey, lastAlertDateKey = todayKey))
                }
            }
        }

        QuotaWidgetProvider.requestUpdateAll(applicationContext)
        return Result.success()
    }
}

object QuotaMonitorScheduler {
    private const val WORK_NAME = "quotapulse_periodic_monitor"

    fun schedulePeriodic(context: Context) {
        val request = PeriodicWorkRequestBuilder<QuotaMonitorWorker>(
            15, TimeUnit.MINUTES
        ).build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }
}
