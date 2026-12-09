package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AddonBucketEntity
import com.example.data.local.AlertConfigEntity
import com.example.data.local.IspPresetEntity
import com.example.data.local.QuotaDatabase
import com.example.data.local.UserPlanEntity
import com.example.data.model.BucketType
import com.example.data.model.Carrier
import com.example.data.model.FiveGVerificationMode
import com.example.data.model.QuotaCadence
import com.example.data.model.RolloverMode
import com.example.data.repository.QuotaRepository
import com.example.domain.DataFormatters
import com.example.domain.QuotaSnapshot
import com.example.domain.StackedQuotaCalculator
import com.example.telemetry.AppMobileUsage
import com.example.telemetry.LiveRadioState
import com.example.telemetry.RadioGenerationTracker
import com.example.telemetry.RadioSplitMonitorService
import com.example.telemetry.UsageTelemetryProvider
import com.example.widget.QuotaWidgetProvider
import com.example.worker.QuotaAlertNotifier
import com.example.worker.QuotaMonitorScheduler
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.concurrent.TimeUnit

data class QuotaPulseUiState(
    val isLoading: Boolean = true,
    val activePlans: List<UserPlanEntity> = emptyList(),
    val selectedSimSlot: Int = 1,
    val currentSnapshot: QuotaSnapshot? = null,
    val presets: List<IspPresetEntity> = emptyList(),
    val alertConfig: AlertConfigEntity = AlertConfigEntity(),
    val liveRadioState: LiveRadioState = LiveRadioState(),
    val hasUsageAccessPermission: Boolean = false,
    val telemetrySourceLabel: String = "Device Counter",
    val perAppUsage: List<AppMobileUsage> = emptyList(),
    val perAppDaysFilter: Int = 1,
    val isRefreshingTelemetry: Boolean = false
)

class QuotaPulseViewModel(application: Application) : AndroidViewModel(application) {

    private val database = QuotaDatabase.getInstance(application)
    private val repository = QuotaRepository(database.quotaDao())
    val telemetryProvider = UsageTelemetryProvider(application)
    private val notifier = QuotaAlertNotifier(application)

    private val selectedSimSlot = MutableStateFlow(1)
    private val hasUsagePermission = MutableStateFlow(telemetryProvider.hasUsageStatsPermission())
    private val telemetrySource = MutableStateFlow("Device Counter")
    private val perAppList = MutableStateFlow<List<AppMobileUsage>>(emptyList())
    private val perAppDays = MutableStateFlow(1)
    private val isRefreshing = MutableStateFlow(false)
    private val seeded = MutableStateFlow(false)

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarEvents = _snackbarEvents.asSharedFlow()

    private val telemetryMetaFlow = combine(
        hasUsagePermission,
        telemetrySource,
        perAppList,
        perAppDays,
        isRefreshing
    ) { hasPerm, source, apps, days, refreshing ->
        TelemetryUiMeta(hasPerm, source, apps, days, refreshing)
    }

    private val databaseCoreFlow = combine(
        repository.activePlans,
        repository.allBuckets,
        repository.allLedgers,
        repository.allPresets,
        repository.alertConfig
    ) { plans, buckets, ledgers, presets, alerts ->
        DbCoreBundle(plans, buckets, ledgers, presets, alerts)
    }

    val uiState: StateFlow<QuotaPulseUiState> = combine(
        databaseCoreFlow,
        selectedSimSlot,
        telemetryMetaFlow,
        RadioGenerationTracker.radioState,
        seeded
    ) { db, simSlot, meta, radio, isSeeded ->
        val selectedPlan = db.plans.firstOrNull { it.simSlot == simSlot } ?: db.plans.firstOrNull()
        val effectiveSlot = selectedPlan?.simSlot ?: simSlot
        val snapshot = selectedPlan?.let { plan ->
            val planBuckets = db.buckets.filter { it.planId == plan.id }
            val planLedgers = db.ledgers.filter { it.planId == plan.id }
            StackedQuotaCalculator.calculate(
                plan = plan,
                buckets = planBuckets,
                ledgers = planLedgers,
                liveRadioState = radio
            )
        }
        QuotaPulseUiState(
            isLoading = !isSeeded,
            activePlans = db.plans,
            selectedSimSlot = effectiveSlot,
            currentSnapshot = snapshot,
            presets = db.presets,
            alertConfig = db.alerts,
            liveRadioState = radio,
            hasUsageAccessPermission = meta.hasUsagePermission,
            telemetrySourceLabel = meta.telemetrySource,
            perAppUsage = meta.perAppUsage,
            perAppDaysFilter = meta.perAppDays,
            isRefreshingTelemetry = meta.isRefreshing
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = QuotaPulseUiState()
    )

    init {
        RadioGenerationTracker.startListening(application)
        viewModelScope.launch {
            repository.ensureSeeded()
            seeded.value = true
            QuotaMonitorScheduler.schedulePeriodic(getApplication())
            refreshTelemetry()
        }
    }

    fun selectSimSlot(slot: Int) {
        selectedSimSlot.value = slot
        broadcastWidgetUpdate()
    }

    fun onPhoneStatePermissionUpdated() {
        RadioGenerationTracker.rebindTelephonyIfPermitted(getApplication())
        refreshTelemetry()
    }

    fun setLiveRadioGuardEnabled(enabled: Boolean) {
        val app = getApplication<Application>()
        if (enabled) {
            RadioGenerationTracker.rebindTelephonyIfPermitted(app)
            RadioSplitMonitorService.start(app)
            _snackbarEvents.tryEmit("4G/5G Split Guard active")
        } else {
            RadioSplitMonitorService.stop(app)
            _snackbarEvents.tryEmit("4G/5G Split Guard paused")
        }
    }

    fun updatePlan5gSettings(supports5gUnlimited: Boolean, mode: FiveGVerificationMode) {
        val currentPlan = uiState.value.currentSnapshot?.plan ?: return
        viewModelScope.launch {
            repository.togglePlan5gRule(currentPlan, supports5gUnlimited, mode)
            _snackbarEvents.tryEmit(
                if (supports5gUnlimited) "5G Mode · ${mode.shortLabel}" else "5G Unlimited off"
            )
            broadcastWidgetUpdate()
        }
    }

    fun setPerAppDaysFilter(days: Int) {
        perAppDays.value = days
        viewModelScope.launch {
            perAppList.value = telemetryProvider.readPerAppMobileUsage(days)
        }
    }

    private suspend fun backfillActivePlanHistory(plan: UserPlanEntity, announceIfImported: Boolean = false) {
        if (!telemetryProvider.hasUsageStatsPermission()) return
        val now = System.currentTimeMillis()
        val startOfToday = DataFormatters.startOfTodayEpochMs(now, plan.resetHourLocal)
        if (plan.startDateEpochMs >= startOfToday) return

        val dailyHistory = telemetryProvider.queryDailyMobileHistory(
            startEpochMs = plan.startDateEpochMs,
            endEpochMs = startOfToday
        )
        val count = repository.backfillCycleHistory(plan, dailyHistory)
        if (announceIfImported && count > 0) {
            _snackbarEvents.tryEmit("Imported $count past cycle ${if (count == 1) "day" else "days"} from device history")
        }
    }

    fun refreshTelemetry() {
        viewModelScope.launch {
            isRefreshing.value = true
            RadioGenerationTracker.rebindTelephonyIfPermitted(getApplication())
            val radio = RadioGenerationTracker.radioState.value
            val currentPlan = uiState.value.currentSnapshot?.plan
                ?: repository.getActivePlansOnce().firstOrNull()
            val reading = telemetryProvider.readTodayMobileUsage(currentPlan?.resetHourLocal ?: 0)
            hasUsagePermission.value = reading.hasUsageAccessPermission
            telemetrySource.value = reading.sourceLabel

            if (currentPlan != null && reading.hasUsageAccessPermission) {
                backfillActivePlanHistory(currentPlan, announceIfImported = false)
            }

            if (currentPlan != null && reading.todayMobileMb > 0.0 && !radio.isLiveGuardRunning) {
                val isFreeNow = StackedQuotaCalculator.isWithinHourWindow(
                    currentHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY),
                    startHour = currentPlan.freeWindowStartHour,
                    endHour = currentPlan.freeWindowEndHour
                )
                val mode = FiveGVerificationMode.fromString(currentPlan.fiveGVerificationMode)
                val is5gFreeNow = RadioGenerationTracker.isCurrentRadioUnlimited5g(
                    state = radio,
                    planSupports5gUnlimited = currentPlan.supports5gUnlimited,
                    verificationMode = mode,
                    manual5gOverride = currentPlan.isUnmetered5gEnabled
                )
                repository.recordMeasuredMobileUsage(
                    planId = currentPlan.id,
                    measuredMobileMb = reading.todayMobileMb,
                    isFiveGUnlimitedNow = is5gFreeNow,
                    isOffPeakFreeNow = isFreeNow
                )
            }

            if (reading.hasUsageAccessPermission) {
                perAppList.value = telemetryProvider.readPerAppMobileUsage(perAppDays.value)
            } else {
                perAppList.value = emptyList()
            }
            isRefreshing.value = false
            broadcastWidgetUpdate()
        }
    }

    fun activateFromPreset(
        preset: IspPresetEntity,
        simSlot: Int,
        daysElapsedAlready: Int = 0,
        startingRolloverMb: Double = 0.0,
        startingUsedTodayMb: Double? = null
    ) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val startEpoch = now - TimeUnit.DAYS.toMillis(daysElapsedAlready.coerceAtLeast(0).toLong())
            val endEpoch = startEpoch + TimeUnit.DAYS.toMillis(preset.validityDays.coerceAtLeast(1).toLong())
            val isJio = preset.carrier.equals(Carrier.JIO.name, ignoreCase = true)
            val defaultMode = if (isJio) FiveGVerificationMode.STRICT_SA_ONLY else FiveGVerificationMode.NR_CELL_VERIFIED
            val plan = UserPlanEntity(
                simSlot = simSlot,
                simLabel = "SIM $simSlot",
                carrier = preset.carrier,
                planName = preset.name,
                priceInr = preset.priceInr,
                cadenceType = preset.cadenceType,
                quotaMb = preset.quotaMb,
                validityDays = preset.validityDays,
                startDateEpochMs = startEpoch,
                endDateEpochMs = endEpoch,
                resetHourLocal = 0,
                rolloverMode = preset.rolloverMode,
                rolloverCapMb = preset.rolloverCapMb,
                accumulatedRolloverMb = startingRolloverMb.coerceAtLeast(0.0),
                freeWindowStartHour = preset.freeWindowStartHour,
                freeWindowEndHour = preset.freeWindowEndHour,
                supports5gUnlimited = preset.supports5gUnlimited,
                fiveGVerificationMode = defaultMode.name,
                isUnmetered5gEnabled = false,
                isActive = true,
                notes = preset.perksSummary
            )
            val osTodayReading = telemetryProvider.readTodayMobileUsage(plan.resetHourLocal)
            val newId = repository.activatePlan(
                plan = plan,
                initialBonusMb = preset.bonusMb,
                bonusTitle = "${preset.name} Bonus",
                initialUsedTodayMb = startingUsedTodayMb,
                currentOsTodayMobileMb = osTodayReading.todayMobileMb
            )
            selectedSimSlot.value = simSlot
            val savedPlan = plan.copy(id = newId)
            backfillActivePlanHistory(savedPlan, announceIfImported = true)
            _snackbarEvents.tryEmit("Activated ${preset.name}")
            refreshTelemetry()
        }
    }

    fun activateCustomPlan(
        simSlot: Int,
        carrier: Carrier,
        planName: String,
        priceInr: Int,
        cadence: QuotaCadence,
        quotaMb: Double,
        validityDays: Int,
        resetHour: Int,
        rolloverMode: RolloverMode,
        rolloverCapMb: Double,
        initialRolloverMb: Double,
        freeStartHour: Int,
        freeEndHour: Int,
        supports5gUnlimited: Boolean,
        verificationMode: FiveGVerificationMode,
        bonusMb: Double,
        saveAsPreset: Boolean,
        daysElapsedAlready: Int = 0
    ) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val safeDays = validityDays.coerceAtLeast(1)
            val startEpoch = now - TimeUnit.DAYS.toMillis(daysElapsedAlready.coerceAtLeast(0).toLong())
            val endEpoch = startEpoch + TimeUnit.DAYS.toMillis(safeDays.toLong())
            val perks = buildString {
                append("${DataFormatters.formatCompactDataMb(quotaMb)}/${cadence.shortLabel} · ${safeDays}d")
                if (supports5gUnlimited) append(" · 5G")
                if (rolloverMode != RolloverMode.NONE) append(" · Rollover")
            }
            val plan = UserPlanEntity(
                simSlot = simSlot,
                simLabel = "SIM $simSlot",
                carrier = carrier.name,
                planName = planName.ifBlank { "${carrier.shortBadge} Custom" },
                priceInr = priceInr.coerceAtLeast(0),
                cadenceType = cadence.name,
                quotaMb = quotaMb.coerceAtLeast(50.0),
                validityDays = safeDays,
                startDateEpochMs = startEpoch,
                endDateEpochMs = endEpoch,
                resetHourLocal = resetHour.coerceIn(0, 23),
                rolloverMode = rolloverMode.name,
                rolloverCapMb = rolloverCapMb.coerceAtLeast(0.0),
                accumulatedRolloverMb = initialRolloverMb.coerceAtLeast(0.0),
                freeWindowStartHour = freeStartHour,
                freeWindowEndHour = freeEndHour,
                supports5gUnlimited = supports5gUnlimited,
                fiveGVerificationMode = verificationMode.name,
                isUnmetered5gEnabled = false,
                isActive = true,
                notes = perks
            )
            val osTodayReading = telemetryProvider.readTodayMobileUsage(plan.resetHourLocal)
            val newId = repository.activatePlan(
                plan = plan,
                initialBonusMb = bonusMb.coerceAtLeast(0.0),
                bonusTitle = "Plan Bonus",
                currentOsTodayMobileMb = osTodayReading.todayMobileMb
            )
            if (saveAsPreset) {
                repository.saveCustomPreset(
                    IspPresetEntity(
                        carrier = carrier.name,
                        category = if (cadence == QuotaCadence.BILLING_CYCLE) "POSTPAID" else "DAILY_PACK",
                        name = plan.planName,
                        priceInr = plan.priceInr,
                        quotaMb = plan.quotaMb,
                        cadenceType = cadence.name,
                        validityDays = safeDays,
                        rolloverMode = rolloverMode.name,
                        rolloverCapMb = rolloverCapMb,
                        freeWindowStartHour = freeStartHour,
                        freeWindowEndHour = freeEndHour,
                        supports5gUnlimited = supports5gUnlimited,
                        bonusMb = bonusMb,
                        perksSummary = perks,
                        isCustomUserPreset = true,
                        lastUpdatedLabel = "Custom"
                    )
                )
            }
            selectedSimSlot.value = simSlot
            val savedPlan = plan.copy(id = newId)
            backfillActivePlanHistory(savedPlan, announceIfImported = true)
            _snackbarEvents.tryEmit("Activated ${plan.planName}")
            refreshTelemetry()
        }
    }

    fun addTopUpOrBonus(
        title: String,
        bucketType: BucketType,
        amountMb: Double,
        priceInr: Int,
        validityDays: Int,
        inheritsBaseValidity: Boolean
    ) {
        val currentPlan = uiState.value.currentSnapshot?.plan ?: return
        viewModelScope.launch {
            repository.addAddonBucket(
                planId = currentPlan.id,
                title = title.ifBlank { bucketType.displayName },
                bucketType = bucketType,
                totalMb = amountMb.coerceAtLeast(10.0),
                priceInr = priceInr.coerceAtLeast(0),
                validityDays = validityDays.coerceAtLeast(1),
                inheritsBaseValidity = inheritsBaseValidity,
                basePlanEndEpochMs = currentPlan.endDateEpochMs
            )
            _snackbarEvents.tryEmit("Added ${DataFormatters.formatCompactDataMb(amountMb)} ${bucketType.displayName}")
            broadcastWidgetUpdate()
        }
    }

    fun deleteBucket(bucketId: Long) {
        viewModelScope.launch {
            repository.deleteBucket(bucketId)
            _snackbarEvents.tryEmit("Bucket removed")
            broadcastWidgetUpdate()
        }
    }

    fun logManualUsageMb(deltaMb: Double, asFiveGUnlimited: Boolean = false) {
        val currentPlan = uiState.value.currentSnapshot?.plan ?: return
        viewModelScope.launch {
            repository.logManualUsage(currentPlan.id, deltaMb, asFiveGUnlimited)
            val tag = if (asFiveGUnlimited) "5G Unlimited" else "4G Metered"
            _snackbarEvents.tryEmit("Logged ${DataFormatters.formatCompactDataMb(kotlin.math.abs(deltaMb))} ($tag)")
            broadcastWidgetUpdate()
        }
    }

    fun calibrateRemainingBalanceMb(targetRemainingMb: Double) {
        val snapshot = uiState.value.currentSnapshot ?: return
        viewModelScope.launch {
            val reading = telemetryProvider.readTodayMobileUsage(snapshot.plan.resetHourLocal)
            repository.calibrateRemainingToday(
                planId = snapshot.plan.id,
                targetRemainingMb = targetRemainingMb.coerceAtLeast(0.0),
                dailyOrCycleQuotaMb = snapshot.baseQuotaMb,
                currentMeasuredMobileMb = reading.todayMobileMb,
                supports5gUnlimited = snapshot.plan.supports5gUnlimited
            )
            _snackbarEvents.tryEmit("Synced 4G balance to ${DataFormatters.formatDataMb(targetRemainingMb)}")
            broadcastWidgetUpdate()
        }
    }

    fun calibrateFourGUsedTodayMb(fourGUsedMb: Double) {
        val snapshot = uiState.value.currentSnapshot ?: return
        viewModelScope.launch {
            val reading = telemetryProvider.readTodayMobileUsage(snapshot.plan.resetHourLocal)
            repository.calibrateFourGUsedToday(
                planId = snapshot.plan.id,
                fourGUsedMb = fourGUsedMb.coerceAtLeast(0.0),
                currentMeasuredMobileMb = reading.todayMobileMb,
                supports5gUnlimited = snapshot.plan.supports5gUnlimited
            )
            _snackbarEvents.tryEmit("Synced 4G used today to ${DataFormatters.formatDataMb(fourGUsedMb)}")
            broadcastWidgetUpdate()
        }
    }

    fun updateRolloverPoolMb(newRolloverMb: Double) {
        val currentPlan = uiState.value.currentSnapshot?.plan ?: return
        viewModelScope.launch {
            repository.updateRolloverPool(currentPlan, newRolloverMb)
            _snackbarEvents.tryEmit("Rollover bank set to ${DataFormatters.formatDataMb(newRolloverMb)}")
            broadcastWidgetUpdate()
        }
    }

    fun toggle5gUnmetered() {
        val currentPlan = uiState.value.currentSnapshot?.plan ?: return
        viewModelScope.launch {
            repository.toggle5gUnmetered(currentPlan)
            broadcastWidgetUpdate()
        }
    }

    fun deleteCustomPreset(presetId: Long) {
        viewModelScope.launch {
            repository.deletePreset(presetId)
            _snackbarEvents.tryEmit("Custom preset removed")
        }
    }

    fun updateAlertConfig(transform: (AlertConfigEntity) -> AlertConfigEntity) {
        viewModelScope.launch {
            val current = repository.getAlertConfigOnce()
            repository.saveAlertConfig(transform(current))
        }
    }

    fun sendTestAlertNotification() {
        val snapshot = uiState.value.currentSnapshot
        val title = if (snapshot != null) {
            "${snapshot.carrier.shortBadge} · ${DataFormatters.formatDataMb(snapshot.baseRemainingMb)} 4G Left"
        } else {
            "QuotaPulse Alert Check"
        }
        val body = if (snapshot != null) {
            "5G Free today: ${DataFormatters.formatDataMb(snapshot.fiveGUnmeteredTodayMb)} · ${snapshot.projectedDepletionLabel}"
        } else {
            "4G fallback and data-saving alerts are active."
        }
        notifier.sendQuotaAlert(title = title, message = body, isHighPriority = false)
        _snackbarEvents.tryEmit("Test notification sent")
    }

    private fun broadcastWidgetUpdate() {
        QuotaWidgetProvider.requestUpdateAll(getApplication())
    }

    private data class TelemetryUiMeta(
        val hasUsagePermission: Boolean,
        val telemetrySource: String,
        val perAppUsage: List<AppMobileUsage>,
        val perAppDays: Int,
        val isRefreshing: Boolean
    )

    private data class DbCoreBundle(
        val plans: List<UserPlanEntity>,
        val buckets: List<AddonBucketEntity>,
        val ledgers: List<com.example.data.local.UsageLedgerEntity>,
        val presets: List<IspPresetEntity>,
        val alerts: AlertConfigEntity
    )
}
