package com.example.notifications

import android.content.Context
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.example.data.db.ReminderConfigEntity
import java.util.Calendar
import java.util.concurrent.TimeUnit
import kotlin.math.max

/**
 * Schedules and cancels configurable native WorkManager reminders cleanly.
 * Avoids exact-alarm battery drain and requires zero special alarm permissions.
 */
object BeastReminderScheduler {

    /** Pure delay calculation helper (also unit-testable on JVM). */
    fun computeNextDelayMillis(
        hourOfDay: Int,
        minute: Int,
        frequency: String,
        dayOfWeekOrMonth: Int,
        nowMillis: Long = System.currentTimeMillis(),
        minDelayMs: Long = 10_000L
    ): Long {
        val target = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, hourOfDay.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        when (frequency.uppercase()) {
            "WEEKLY" -> {
                // dayOfWeekOrMonth: 1=Mon..7=Sun -> Calendar: Sun=1, Mon=2..Sat=7
                val calDow = when (dayOfWeekOrMonth) {
                    7 -> Calendar.SUNDAY
                    in 1..6 -> dayOfWeekOrMonth + 1
                    else -> Calendar.SUNDAY
                }
                target.set(Calendar.DAY_OF_WEEK, calDow)
                if (target.timeInMillis <= nowMillis + minDelayMs) {
                    target.add(Calendar.WEEK_OF_YEAR, 1)
                }
            }
            "MONTHLY" -> {
                val dom = dayOfWeekOrMonth.coerceIn(1, 28)
                target.set(Calendar.DAY_OF_MONTH, dom)
                if (target.timeInMillis <= nowMillis + minDelayMs) {
                    target.add(Calendar.MONTH, 1)
                    target.set(Calendar.DAY_OF_MONTH, dom)
                }
            }
            else -> { // DAILY
                if (target.timeInMillis <= nowMillis + minDelayMs) {
                    target.add(Calendar.DAY_OF_YEAR, 1)
                }
            }
        }
        return max(minDelayMs, target.timeInMillis - nowMillis)
    }

    fun uniqueWorkName(key: String): String = "beast_reminder_$key"

    fun scheduleSingleReminder(
        context: Context,
        config: ReminderConfigEntity,
        minDelayMs: Long = 10_000L
    ) {
        val wm = WorkManager.getInstance(context)
        if (!config.enabled) {
            wm.cancelUniqueWork(uniqueWorkName(config.key))
            return
        }
        val delayMs = computeNextDelayMillis(
            hourOfDay = config.hourOfDay,
            minute = config.minute,
            frequency = config.frequency,
            dayOfWeekOrMonth = config.dayOfWeekOrMonth,
            minDelayMs = minDelayMs
        )
        val input = Data.Builder()
            .putString(BeastReminderWorker.KEY_REMINDER_ID, config.key)
            .build()

        val req = OneTimeWorkRequestBuilder<BeastReminderWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setInputData(input)
            .addTag("beast_reminders")
            .build()

        wm.enqueueUniqueWork(uniqueWorkName(config.key), ExistingWorkPolicy.REPLACE, req)
    }

    const val KEY_PRIVATE_WELLNESS_CHECKIN = "private_wellness_checkin"

    fun syncPrivateWellnessReminder(
        context: Context,
        enabled: Boolean,
        minDelayMs: Long = 10_000L
    ) {
        runCatching {
            val wm = WorkManager.getInstance(context)
            val workName = uniqueWorkName(KEY_PRIVATE_WELLNESS_CHECKIN)
            if (!enabled) {
                wm.cancelUniqueWork(workName)
                return
            }
            BeastNotificationHelper.ensureChannel(context)
            val delayMs = computeNextDelayMillis(
                hourOfDay = 20,
                minute = 0,
                frequency = "DAILY",
                dayOfWeekOrMonth = 1,
                minDelayMs = minDelayMs
            )
            val input = Data.Builder()
                .putString(BeastReminderWorker.KEY_REMINDER_ID, KEY_PRIVATE_WELLNESS_CHECKIN)
                .build()
            val req = OneTimeWorkRequestBuilder<BeastReminderWorker>()
                .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                .setInputData(input)
                .addTag("beast_reminders")
                .build()
            wm.enqueueUniqueWork(workName, ExistingWorkPolicy.REPLACE, req)
        }
    }

    fun syncAllReminders(
        context: Context,
        masterEnabled: Boolean,
        configs: List<ReminderConfigEntity>
    ) {
        val wm = WorkManager.getInstance(context)
        if (!masterEnabled) {
            configs.forEach { wm.cancelUniqueWork(uniqueWorkName(it.key)) }
            return
        }
        BeastNotificationHelper.ensureChannel(context)
        configs.forEach { config ->
            scheduleSingleReminder(context, config)
        }
    }
}
