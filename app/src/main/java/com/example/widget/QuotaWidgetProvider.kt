package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.local.QuotaDatabase
import com.example.data.model.FiveGVerificationMode
import com.example.data.repository.QuotaRepository
import com.example.domain.DataFormatters
import com.example.domain.StackedQuotaCalculator
import com.example.telemetry.RadioGenerationTracker
import com.example.telemetry.UsageTelemetryProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Calendar

class QuotaWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val appCtx = context.applicationContext
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                withTimeoutOrNull(8_000L) {
                    updateWidgets(appCtx, appWidgetManager, appWidgetIds)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH_WIDGET &&
            (intent.component == null || intent.component?.packageName == context.packageName)
        ) {
            val appCtx = context.applicationContext
            val manager = AppWidgetManager.getInstance(appCtx)
            val ids = manager.getAppWidgetIds(ComponentName(appCtx, QuotaWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                onUpdate(appCtx, manager, ids)
            }
        }
    }

    private suspend fun updateWidgets(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val db = QuotaDatabase.getInstance(context)
        val repo = QuotaRepository(db.quotaDao())
        val telemetry = UsageTelemetryProvider(context)
        RadioGenerationTracker.startListening(context)
        val radio = RadioGenerationTracker.radioState.value

        val activePlan = repo.getActivePlansOnce().firstOrNull()
        val views = RemoteViews(context.packageName, R.layout.widget_quota_oled)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openAppPending = PendingIntent.getActivity(
            context,
            101,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_root, openAppPending)

        val topUpIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_TOPUP, true)
        }
        val topUpPending = PendingIntent.getActivity(
            context,
            102,
            topUpIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_topup_btn, topUpPending)

        val refreshIntent = Intent(context, QuotaWidgetProvider::class.java).apply {
            action = ACTION_REFRESH_WIDGET
        }
        val refreshPending = PendingIntent.getBroadcast(
            context,
            103,
            refreshIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_refresh_btn, refreshPending)

        if (activePlan != null) {
            val reading = telemetry.readTodayMobileUsage(activePlan.resetHourLocal)
            val mode = FiveGVerificationMode.fromString(activePlan.fiveGVerificationMode)
            if (reading.todayMobileMb > 0.0 && !radio.isLiveGuardRunning) {
                val isFreeNow = StackedQuotaCalculator.isWithinHourWindow(
                    currentHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY),
                    startHour = activePlan.freeWindowStartHour,
                    endHour = activePlan.freeWindowEndHour
                )
                val is5gFreeNow = RadioGenerationTracker.isCurrentRadioUnlimited5g(
                    state = radio,
                    planSupports5gUnlimited = activePlan.supports5gUnlimited,
                    verificationMode = mode,
                    manual5gOverride = activePlan.isUnmetered5gEnabled
                )
                repo.recordMeasuredMobileUsage(
                    planId = activePlan.id,
                    measuredMobileMb = reading.todayMobileMb,
                    isFiveGUnlimitedNow = is5gFreeNow,
                    isOffPeakFreeNow = isFreeNow
                )
            }

            val buckets = repo.getBucketsForPlanOnce(activePlan.id)
            val ledgers = repo.getLedgerForPlanOnce(activePlan.id)
            val snapshot = StackedQuotaCalculator.calculate(activePlan, buckets, ledgers, radio)

            views.setTextViewText(
                R.id.widget_carrier_badge,
                "${snapshot.carrier.shortBadge} · ${snapshot.radioStatusLabel}"
            )
            views.setTextViewText(
                R.id.widget_cycle_label,
                "Day ${snapshot.cycleDayIndex}/${activePlan.validityDays}"
            )
            views.setTextViewText(
                R.id.widget_remaining_value,
                DataFormatters.formatDataMb(snapshot.baseRemainingMb)
            )
            views.setTextViewText(
                R.id.widget_remaining_sub,
                "4G left"
            )
            val rightHighlight = when {
                snapshot.fiveGUnmeteredTodayMb > 1.0 -> "5G ${DataFormatters.formatCompactDataMb(snapshot.fiveGUnmeteredTodayMb)}"
                snapshot.totalReserveRemainingMb > 1.0 -> "+${DataFormatters.formatCompactDataMb(snapshot.totalReserveRemainingMb)}"
                else -> ""
            }
            views.setTextViewText(R.id.widget_reserve_badge, rightHighlight)
            views.setProgressBar(
                R.id.widget_progress_bar,
                100,
                (100 - snapshot.dailyPercentUsed).coerceIn(0, 100),
                false
            )
            views.setTextViewText(R.id.widget_pace_status, snapshot.projectedDepletionLabel)
        } else {
            views.setTextViewText(R.id.widget_carrier_badge, "QuotaPulse")
            views.setTextViewText(R.id.widget_cycle_label, "")
            views.setTextViewText(R.id.widget_remaining_value, "Setup")
            views.setTextViewText(R.id.widget_remaining_sub, "Tap to select plan")
            views.setTextViewText(R.id.widget_reserve_badge, "")
            views.setProgressBar(R.id.widget_progress_bar, 100, 0, false)
            views.setTextViewText(R.id.widget_pace_status, "")
        }

        appWidgetIds.forEach { widgetId ->
            appWidgetManager.updateAppWidget(widgetId, views)
        }
    }

    companion object {
        const val ACTION_REFRESH_WIDGET = "com.example.widget.ACTION_REFRESH_WIDGET"

        fun requestUpdateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, QuotaWidgetProvider::class.java))
            if (ids.isEmpty()) return
            val intent = Intent(context, QuotaWidgetProvider::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            }
            context.sendBroadcast(intent)
        }
    }
}
