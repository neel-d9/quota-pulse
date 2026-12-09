package com.example.domain

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

object DataFormatters {

    fun formatDataMb(mb: Double): String {
        val safe = mb.coerceAtLeast(0.0)
        return when {
            safe >= 1024.0 -> String.format(Locale.US, "%.2f GB", safe / 1024.0)
            safe >= 100.0 -> String.format(Locale.US, "%.0f MB", safe)
            else -> String.format(Locale.US, "%.1f MB", safe)
        }
    }

    fun formatCompactDataMb(mb: Double): String {
        val safe = mb.coerceAtLeast(0.0)
        return when {
            safe >= 1024.0 -> {
                val gb = safe / 1024.0
                if (abs(gb - gb.roundToInt()) < 0.05) {
                    "${gb.roundToInt()} GB"
                } else {
                    String.format(Locale.US, "%.1f GB", gb)
                }
            }
            else -> "${safe.roundToInt()} MB"
        }
    }

    fun formatRupees(amountInr: Int): String = "₹$amountInr"

    fun formatHourRange(startHour: Int, endHour: Int): String {
        if (startHour < 0 || endHour < 0) return "Off"
        return "${formatHour12(startHour)} – ${formatHour12(endHour)}"
    }

    fun formatHour12(hour24: Int): String {
        val normalized = ((hour24 % 24) + 24) % 24
        return when {
            normalized == 0 -> "12 AM"
            normalized < 12 -> "$normalized AM"
            normalized == 12 -> "12 PM"
            else -> "${normalized - 12} PM"
        }
    }

    fun formatRemainingTime(targetEpochMs: Long, nowEpochMs: Long = System.currentTimeMillis()): String {
        val diffMs = (targetEpochMs - nowEpochMs).coerceAtLeast(0L)
        val hours = diffMs / (1000L * 60 * 60)
        val days = hours / 24
        val remHours = hours % 24
        return when {
            days >= 2 -> "${days}d left"
            days == 1L -> "1d ${remHours}h left"
            hours >= 1 -> "${hours}h left"
            diffMs > 0 -> "<1h left"
            else -> "Expired"
        }
    }

    fun formatShortDate(epochMs: Long): String {
        val sdf = SimpleDateFormat("dd MMM", Locale.US)
        return sdf.format(Date(epochMs))
    }

    fun formatDayLabel(dateKey: String): String {
        return try {
            val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dateKey)
            if (parsed != null) {
                SimpleDateFormat("EEE", Locale.US).format(parsed)
            } else {
                dateKey.takeLast(2)
            }
        } catch (_: Exception) {
            dateKey.takeLast(2)
        }
    }

    fun startOfTodayEpochMs(nowEpochMs: Long = System.currentTimeMillis(), resetHour: Int = 0): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowEpochMs
            if (get(Calendar.HOUR_OF_DAY) < resetHour) {
                add(Calendar.DAY_OF_YEAR, -1)
            }
            set(Calendar.HOUR_OF_DAY, resetHour)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun nextResetEpochMs(nowEpochMs: Long = System.currentTimeMillis(), resetHour: Int = 0): Long {
        val start = startOfTodayEpochMs(nowEpochMs, resetHour)
        return start + 24L * 60L * 60L * 1000L
    }
}
