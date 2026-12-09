package com.example.telemetry

import android.app.AppOpsManager
import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.TrafficStats
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.repository.QuotaRepository
import com.example.domain.DataFormatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

private val Context.telemetryDataStore by preferencesDataStore(name = "quotapulse_telemetry")

data class AppMobileUsage(
    val uid: Int,
    val packageName: String,
    val appName: String,
    val mobileMb: Double
)

data class TelemetryReading(
    val todayMobileMb: Double,
    val sourceLabel: String,
    val hasUsageAccessPermission: Boolean
)

class UsageTelemetryProvider(context: Context) {
    private val context: Context = context.applicationContext

    companion object {
        private val KEY_BASELINE_DATE = stringPreferencesKey("traffic_baseline_date")
        private val KEY_BASELINE_BYTES = longPreferencesKey("traffic_baseline_bytes")
        private val KEY_ACCUMULATED_MB = doublePreferencesKey("traffic_accumulated_mb")
        private const val BYTES_PER_MB = 1024.0 * 1024.0
    }

    fun hasUsageStatsPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
            ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun buildUsageAccessSettingsIntent(): Intent =
        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun buildAppInfoSettingsIntent(): Intent =
        Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun buildDataSaverSettingsIntent(): Intent =
        Intent(Settings.ACTION_DATA_USAGE_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    suspend fun readTodayMobileUsage(resetHour: Int = 0): TelemetryReading = withContext(Dispatchers.IO) {
        val granted = hasUsageStatsPermission()
        if (granted) {
            val statsMb = queryNetworkStatsMobileTodayMb(resetHour)
            if (statsMb != null) {
                return@withContext TelemetryReading(
                    todayMobileMb = statsMb,
                    sourceLabel = "Usage Access",
                    hasUsageAccessPermission = true
                )
            }
        }
        val fallbackMb = readTrafficStatsFallbackMb()
        TelemetryReading(
            todayMobileMb = fallbackMb,
            sourceLabel = if (granted) "Device Counter" else "Device Counter",
            hasUsageAccessPermission = granted
        )
    }

    /**
     * Automatically fetches pre-install OS-stored cellular history day-by-day using
     * NetworkStatsManager.querySummaryForDevice() across local day boundaries
     * (Android typically retains 30–90 days of historical cellular buckets).
     */
    @Suppress("DEPRECATION")
    suspend fun queryDailyMobileHistory(
        startEpochMs: Long,
        endEpochMs: Long = System.currentTimeMillis()
    ): Map<String, Double> = withContext(Dispatchers.IO) {
        if (!hasUsageStatsPermission() || startEpochMs >= endEpochMs) return@withContext emptyMap()
        val networkStatsManager =
            context.getSystemService(Context.NETWORK_STATS_SERVICE) as? NetworkStatsManager
                ?: return@withContext emptyMap()

        val result = linkedMapOf<String, Double>()
        val dayMs = 24L * 60L * 60L * 1000L
        val earliestAllowed = (endEpochMs - 90L * dayMs).coerceAtLeast(startEpochMs)
        var cursor = DataFormatters.startOfTodayEpochMs(earliestAllowed, 0)

        try {
            while (cursor < endEpochMs) {
                val windowStart = cursor.coerceAtLeast(earliestAllowed)
                val windowEnd = (cursor + dayMs).coerceAtMost(endEpochMs)
                if (windowEnd > windowStart) {
                    val bucket = networkStatsManager.querySummaryForDevice(
                        ConnectivityManager.TYPE_MOBILE,
                        null,
                        windowStart,
                        windowEnd
                    )
                    val bytes = (bucket.rxBytes + bucket.txBytes).coerceAtLeast(0L)
                    if (bytes > 0L) {
                        val dateKey = QuotaRepository.todayDateKey(windowStart)
                        result[dateKey] = bytes / BYTES_PER_MB
                    }
                }
                cursor += dayMs
            }
        } catch (_: Exception) {
            return@withContext emptyMap()
        }

        result
    }

    @Suppress("DEPRECATION")
    private fun queryNetworkStatsMobileTodayMb(resetHour: Int): Double? {
        return try {
            val networkStatsManager =
                context.getSystemService(Context.NETWORK_STATS_SERVICE) as? NetworkStatsManager
                    ?: return null
            val now = System.currentTimeMillis()
            val start = DataFormatters.startOfTodayEpochMs(now, resetHour)
            val bucket = networkStatsManager.querySummaryForDevice(
                ConnectivityManager.TYPE_MOBILE,
                null,
                start,
                now
            )
            val totalBytes = (bucket.rxBytes + bucket.txBytes).coerceAtLeast(0L)
            totalBytes / BYTES_PER_MB
        } catch (_: SecurityException) {
            null
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun readTrafficStatsFallbackMb(): Double {
        val rx = TrafficStats.getMobileRxBytes()
        val tx = TrafficStats.getMobileTxBytes()
        if (rx == TrafficStats.UNSUPPORTED.toLong() || tx == TrafficStats.UNSUPPORTED.toLong()) {
            return 0.0
        }
        val currentTotalBytes = (rx + tx).coerceAtLeast(0L)
        val todayKey = QuotaRepository.todayDateKey()
        val prefs = context.telemetryDataStore.data.first()
        val savedDate = prefs[KEY_BASELINE_DATE]
        val savedBaseline = prefs[KEY_BASELINE_BYTES] ?: currentTotalBytes
        val savedAccMb = prefs[KEY_ACCUMULATED_MB] ?: 0.0

        return if (savedDate != todayKey) {
            context.telemetryDataStore.edit { editPrefs ->
                editPrefs[KEY_BASELINE_DATE] = todayKey
                editPrefs[KEY_BASELINE_BYTES] = currentTotalBytes
                editPrefs[KEY_ACCUMULATED_MB] = 0.0
            }
            0.0
        } else {
            val deltaBytes = if (currentTotalBytes >= savedBaseline) {
                currentTotalBytes - savedBaseline
            } else {
                currentTotalBytes
            }
            val totalMb = savedAccMb + (deltaBytes / BYTES_PER_MB)
            if (currentTotalBytes < savedBaseline) {
                context.telemetryDataStore.edit { editPrefs ->
                    editPrefs[KEY_BASELINE_BYTES] = currentTotalBytes
                    editPrefs[KEY_ACCUMULATED_MB] = totalMb
                }
            }
            totalMb.coerceAtLeast(0.0)
        }
    }

    @Suppress("DEPRECATION")
    suspend fun readPerAppMobileUsage(daysBack: Int = 1): List<AppMobileUsage> = withContext(Dispatchers.IO) {
        if (!hasUsageStatsPermission()) return@withContext emptyList()
        val networkStatsManager =
            context.getSystemService(Context.NETWORK_STATS_SERVICE) as? NetworkStatsManager
                ?: return@withContext emptyList()

        val now = System.currentTimeMillis()
        val start = if (daysBack <= 1) {
            DataFormatters.startOfTodayEpochMs(now)
        } else {
            now - daysBack.toLong() * 24L * 60L * 60L * 1000L
        }

        val bytesByUid = mutableMapOf<Int, Long>()
        try {
            val stats = networkStatsManager.querySummary(
                ConnectivityManager.TYPE_MOBILE,
                null,
                start,
                now
            )
            try {
                val bucket = NetworkStats.Bucket()
                while (stats.hasNextBucket()) {
                    stats.getNextBucket(bucket)
                    val uid = bucket.uid
                    val bytes = (bucket.rxBytes + bucket.txBytes).coerceAtLeast(0L)
                    if (bytes > 0L) {
                        bytesByUid[uid] = (bytesByUid[uid] ?: 0L) + bytes
                    }
                }
            } finally {
                stats.close()
            }
        } catch (_: Exception) {
            return@withContext emptyList()
        }

        val pm = context.packageManager
        bytesByUid.entries
            .filter { it.value >= 1024L * 100L }
            .sortedByDescending { it.value }
            .take(15)
            .map { (uid, bytes) ->
                val (pkgName, label) = resolveUidLabel(pm, uid)
                AppMobileUsage(
                    uid = uid,
                    packageName = pkgName,
                    appName = label,
                    mobileMb = bytes / BYTES_PER_MB
                )
            }
    }

    private fun resolveUidLabel(pm: PackageManager, uid: Int): Pair<String, String> {
        return when (uid) {
            NetworkStats.Bucket.UID_REMOVED -> "removed" to "Removed Apps"
            NetworkStats.Bucket.UID_TETHERING -> "tethering" to "Hotspot"
            Process.SYSTEM_UID -> "android" to "Android OS"
            else -> {
                val packages = pm.getPackagesForUid(uid)
                val pkg = packages?.firstOrNull() ?: "uid_$uid"
                val label = try {
                    val info = pm.getApplicationInfo(pkg, 0)
                    pm.getApplicationLabel(info).toString()
                } catch (_: Exception) {
                    if (pkg.contains(".")) pkg.substringAfterLast(".").replaceFirstChar { it.uppercase() }
                    else "System ($uid)"
                }
                pkg to label
            }
        }
    }
}
