package com.example.core

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

/**
 * Timezone-aware local date helpers locked to Asia/Kolkata (IST) by default,
 * compatible with Android API 24+.
 */
object DateUtils {
    private const val DEFAULT_TZ = "Asia/Kolkata"

    fun timeZone(tzId: String = DEFAULT_TZ): TimeZone = TimeZone.getTimeZone(tzId)

    private fun isoFormat(tzId: String = DEFAULT_TZ): SimpleDateFormat =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = timeZone(tzId)
            isLenient = false
        }

    fun todayIso(nowMs: Long = System.currentTimeMillis(), tzId: String = DEFAULT_TZ): String =
        isoFormat(tzId).format(Date(nowMs))

    fun currentTimeLabel(nowMs: Long = System.currentTimeMillis(), tzId: String = DEFAULT_TZ): String =
        SimpleDateFormat("hh:mm a", Locale.US).apply {
            timeZone = timeZone(tzId)
        }.format(Date(nowMs))

    fun friendlyDate(isoDate: String, tzId: String = DEFAULT_TZ): String {
        val date = parseIso(isoDate, tzId) ?: return isoDate
        return SimpleDateFormat("EEE, dd MMM yyyy", Locale.US).apply {
            timeZone = timeZone(tzId)
        }.format(date)
    }

    fun shortDate(isoDate: String, tzId: String = DEFAULT_TZ): String {
        val date = parseIso(isoDate, tzId) ?: return isoDate
        return SimpleDateFormat("dd MMM", Locale.US).apply {
            timeZone = timeZone(tzId)
        }.format(date)
    }

    fun parseIso(isoDate: String, tzId: String = DEFAULT_TZ): Date? = runCatching {
        isoFormat(tzId).parse(isoDate)
    }.getOrNull()

    fun addDays(isoDate: String, deltaDays: Int, tzId: String = DEFAULT_TZ): String {
        val date = parseIso(isoDate, tzId) ?: return isoDate
        val cal = Calendar.getInstance(timeZone(tzId)).apply {
            time = date
            add(Calendar.DAY_OF_YEAR, deltaDays)
        }
        return isoFormat(tzId).format(cal.time)
    }

    /** Returns 1 = Monday .. 7 = Sunday in Asia/Kolkata */
    fun dayOfWeekMon1Sun7(isoDate: String = todayIso(), tzId: String = DEFAULT_TZ): Int {
        val date = parseIso(isoDate, tzId) ?: Date()
        val cal = Calendar.getInstance(timeZone(tzId)).apply { time = date }
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            else -> 7
        }
    }

    fun dayName(dayOfWeek: Int): String = when (dayOfWeek) {
        1 -> "Monday"
        2 -> "Tuesday"
        3 -> "Wednesday"
        4 -> "Thursday"
        5 -> "Friday"
        6 -> "Saturday"
        else -> "Sunday"
    }

    fun weekStartMondayIso(isoDate: String = todayIso(), tzId: String = DEFAULT_TZ): String {
        val dow = dayOfWeekMon1Sun7(isoDate, tzId)
        return addDays(isoDate, -(dow - 1), tzId)
    }

    fun monthKey(isoDate: String = todayIso()): String =
        if (isoDate.length >= 7) isoDate.substring(0, 7) else isoDate

    fun daysBetweenInclusive(startIso: String, endIso: String, tzId: String = DEFAULT_TZ): Int {
        val start = parseIso(startIso, tzId) ?: return 1
        val end = parseIso(endIso, tzId) ?: return 1
        val diffDays = ((end.time - start.time) / (1000L * 60 * 60 * 24)).toInt()
        return (diffDays + 1).coerceAtLeast(1)
    }

    fun signedDaysBetween(startIso: String, endIso: String, tzId: String = DEFAULT_TZ): Int? {
        val start = parseIso(startIso, tzId) ?: return null
        val end = parseIso(endIso, tzId) ?: return null
        return kotlin.math.round((end.time - start.time) / (1000.0 * 60.0 * 60.0 * 24.0)).toInt()
    }

    fun daysBetweenIso(startIso: String, endIso: String, tzId: String = DEFAULT_TZ): Int =
        signedDaysBetween(startIso, endIso, tzId) ?: 0

    fun greetingForHour(nowMs: Long = System.currentTimeMillis(), tzId: String = DEFAULT_TZ): String {
        val cal = Calendar.getInstance(timeZone(tzId)).apply { timeInMillis = nowMs }
        return when (cal.get(Calendar.HOUR_OF_DAY)) {
            in 4..11 -> "Good Morning"
            in 12..16 -> "Good Afternoon"
            in 17..20 -> "Good Evening"
            else -> "Good Night"
        }
    }

    fun formatDurationSeconds(totalSeconds: Long): String {
        val safe = abs(totalSeconds)
        val hours = safe / 3600
        val mins = (safe % 3600) / 60
        val secs = safe % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs)
        } else {
            String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    }

    fun lastNDates(n: Int, endIso: String = todayIso(), tzId: String = DEFAULT_TZ): List<String> =
        (n - 1 downTo 0).map { offset -> addDays(endIso, -offset, tzId) }

    fun daysAgoIso(daysAgo: Int, endIso: String = todayIso(), tzId: String = DEFAULT_TZ): String =
        addDays(endIso, -daysAgo, tzId)

    fun startOfWeekIso(isoDate: String = todayIso(), tzId: String = DEFAULT_TZ): String =
        weekStartMondayIso(isoDate, tzId)

    fun dayOfWeekIso(isoDate: String = todayIso(), tzId: String = DEFAULT_TZ): Int =
        dayOfWeekMon1Sun7(isoDate, tzId)

    fun transformationDayNumber(
        startIso: String?,
        todayIso: String = todayIso(),
        tzId: String = DEFAULT_TZ
    ): Int {
        if (startIso.isNullOrBlank()) return 1
        return daysBetweenInclusive(startIso, todayIso, tzId)
    }

    fun formatTimestamp(epochMs: Long, tzId: String = DEFAULT_TZ): String {
        if (epochMs <= 0L) return "Never"
        return SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).apply {
            timeZone = timeZone(tzId)
        }.format(Date(epochMs))
    }
}
