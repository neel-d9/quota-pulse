package com.example.telemetry

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.TrafficStats
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.QuotaDatabase
import com.example.data.model.FiveGVerificationMode
import com.example.data.repository.QuotaRepository
import com.example.domain.DataFormatters
import com.example.domain.StackedQuotaCalculator
import com.example.widget.QuotaWidgetProvider
import com.example.worker.QuotaAlertNotifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Calendar

/**
 * Opt-in Live 4G/5G Attribution Foreground Service.
 * Listens to live TelephonyDisplayInfo + CellSignalStrengthNr transitions (5G SA / 5G NR / 4G LTE)
 * and attributes real-time TrafficStats mobile byte deltas into separate 4G Metered vs
 * 5G Unlimited buckets on-device.
 */
class RadioSplitMonitorService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val flushMutex = Mutex()
    private var monitorJob: Job? = null
    private var collectorJob: Job? = null

    @Volatile
    private var lastMobileBytes: Long = -1L
    @Volatile
    private var activeRadioState: LiveRadioState = LiveRadioState()
    @Volatile
    private var lastWasUnlimited5g: Boolean = false
    @Volatile
    private var lastFallbackNotifiedAtMs: Long = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        RadioGenerationTracker.startListening(this)
        RadioGenerationTracker.setLiveGuardRunning(true)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        val initialNotif = buildOngoingNotification(
            title = "4G / 5G Split Guard",
            body = "Monitoring live NR cell signal on-device"
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIF_ID,
                initialNotif,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIF_ID, initialNotif)
        }

        startAttributionLoops()
        return START_STICKY
    }

    private fun startAttributionLoops() {
        val db = QuotaDatabase.getInstance(applicationContext)
        val repo = QuotaRepository(db.quotaDao())
        val notifier = QuotaAlertNotifier(applicationContext)

        lastMobileBytes = currentMobileBytes()
        activeRadioState = RadioGenerationTracker.radioState.value

        collectorJob?.cancel()
        collectorJob = serviceScope.launch {
            RadioGenerationTracker.radioState.collect { newState ->
                flushDelta(repo, notifier, attributedState = activeRadioState, nextState = newState)
                activeRadioState = newState
            }
        }

        monitorJob?.cancel()
        monitorJob = serviceScope.launch {
            while (isActive) {
                delay(15_000L)
                val state = RadioGenerationTracker.radioState.value
                flushDelta(repo, notifier, attributedState = state, nextState = state)
            }
        }
    }

    private suspend fun flushDelta(
        repo: QuotaRepository,
        notifier: QuotaAlertNotifier,
        attributedState: LiveRadioState,
        nextState: LiveRadioState
    ) = flushMutex.withLock {
        val nowBytes = currentMobileBytes()
        val deltaBytes = if (lastMobileBytes >= 0L && nowBytes >= lastMobileBytes) {
            nowBytes - lastMobileBytes
        } else {
            0L
        }
        lastMobileBytes = nowBytes

        val activePlan = repo.getActivePlansOnce().firstOrNull() ?: return@withLock
        val deltaMb = deltaBytes / (1024.0 * 1024.0)
        val mode = FiveGVerificationMode.fromString(activePlan.fiveGVerificationMode)

        val currentHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val isFreeWindow = StackedQuotaCalculator.isWithinHourWindow(
            currentHour = currentHour,
            startHour = activePlan.freeWindowStartHour,
            endHour = activePlan.freeWindowEndHour
        )

        val was5gUnlimited = RadioGenerationTracker.isCurrentRadioUnlimited5g(
            state = attributedState,
            planSupports5gUnlimited = activePlan.supports5gUnlimited,
            verificationMode = mode,
            manual5gOverride = activePlan.isUnmetered5gEnabled
        )

        if (deltaMb > 0.001) {
            repo.recordRadioSplitDelta(
                planId = activePlan.id,
                deltaMb = deltaMb,
                isFiveGUnlimited = was5gUnlimited,
                isOffPeakFreeWindow = isFreeWindow
            )
            QuotaWidgetProvider.requestUpdateAll(applicationContext)
        }

        val isNow5gUnlimited = RadioGenerationTracker.isCurrentRadioUnlimited5g(
            state = nextState,
            planSupports5gUnlimited = activePlan.supports5gUnlimited,
            verificationMode = mode,
            manual5gOverride = activePlan.isUnmetered5gEnabled
        )
        val isNow4gMetered = nextState.isCellularActive && !isNow5gUnlimited && !isFreeWindow
        val config = repo.getAlertConfigOnce()
        val nowMs = System.currentTimeMillis()
        if (lastWasUnlimited5g && isNow4gMetered &&
            config.alertsEnabled && config.warnOn4gFallback &&
            nowMs - lastFallbackNotifiedAtMs > 10 * 60 * 1000L
        ) {
            lastFallbackNotifiedAtMs = nowMs
            notifier.sendQuotaAlert(
                title = "Dropped to ${nextState.conciseStatusLabel(mode)}",
                message = "Active 5G NR lost. Traffic now drains your 4G quota.",
                isHighPriority = false
            )
        }
        lastWasUnlimited5g = isNow5gUnlimited

        val buckets = repo.getBucketsForPlanOnce(activePlan.id)
        val ledgers = repo.getLedgerForPlanOnce(activePlan.id)
        val snapshot = StackedQuotaCalculator.calculate(activePlan, buckets, ledgers, nextState)
        val statusLabel = nextState.conciseStatusLabel(mode)
        val body = "${DataFormatters.formatDataMb(snapshot.baseRemainingMb)} 4G left · ${DataFormatters.formatDataMb(snapshot.fiveGUnmeteredTodayMb)} 5G"
        val notif = buildOngoingNotification(title = "$statusLabel · ${snapshot.carrier.shortBadge}", body = body)
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        nm?.notify(NOTIF_ID, notif)
    }

    private fun currentMobileBytes(): Long {
        val rx = TrafficStats.getMobileRxBytes()
        val tx = TrafficStats.getMobileTxBytes()
        if (rx == TrafficStats.UNSUPPORTED.toLong() || tx == TrafficStats.UNSUPPORTED.toLong()) {
            return -1L
        }
        return (rx + tx).coerceAtLeast(0L)
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                CHANNEL_LIVE_GUARD,
                "Live 4G/5G Split Monitor",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Silently separates 5G Unlimited traffic from 4G Metered quota in real time."
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildOngoingNotification(title: String, body: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            this,
            301,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_LIVE_GUARD)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(pending)
            .build()
    }

    override fun onDestroy() {
        RadioGenerationTracker.setLiveGuardRunning(false)
        collectorJob?.cancel()
        monitorJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_LIVE_GUARD = "quotapulse_live_radio_guard"
        private const val NOTIF_ID = 4100
        private const val ACTION_STOP = "com.example.telemetry.ACTION_STOP_GUARD"

        fun start(context: Context) {
            val appCtx = context.applicationContext
            val intent = Intent(appCtx, RadioSplitMonitorService::class.java)
            ContextCompat.startForegroundService(appCtx, intent)
        }

        fun stop(context: Context) {
            val appCtx = context.applicationContext
            val intent = Intent(appCtx, RadioSplitMonitorService::class.java)
            appCtx.stopService(intent)
        }
    }
}
