package com.example.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.core.AscensionEngine
import com.example.core.DateUtils
import com.example.data.db.BeastDatabase
import java.util.Calendar

/**
 * Battery-respectful WorkManager worker for Project Beast Mode native reminders.
 * Honors quiet hours, daily notification frequency caps, sound/vibration toggles,
 * and deep-links directly into the relevant module.
 */
class BeastReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val key = inputData.getString(KEY_REMINDER_ID) ?: return Result.success()
        val dao = BeastDatabase.getInstance(applicationContext).dao()
        val settings = dao.getSettingsOnce()
        val config = dao.getReminderConfigsOnce().find { it.key == key } ?: return Result.success()

        if (settings?.remindersEnabled == true && config.enabled) {
            val currentHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            val inQuietHours = AscensionEngine.isWithinQuietHours(
                hourOfDay = currentHour,
                startHour = settings.quietHoursStartHour,
                endHour = settings.quietHoursEndHour
            )

            val prefs = applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val today = DateUtils.todayIso()
            val storedDate = prefs.getString(PREF_DATE, "")
            val sentToday = if (storedDate == today) prefs.getInt(PREF_COUNT, 0) else 0
            val underCap = sentToday < settings.maxDailyNotifications.coerceIn(1, 20)

            if (!inQuietHours && underCap) {
                val posted = BeastNotificationHelper.postReminderNotification(
                    context = applicationContext,
                    notificationId = key.hashCode(),
                    title = config.title,
                    message = config.message,
                    targetRoute = BeastNotificationHelper.routeForReminderKey(key),
                    silent = !settings.notificationSoundEnabled,
                    vibrate = settings.notificationVibrateEnabled
                )
                if (posted) {
                    prefs.edit()
                        .putString(PREF_DATE, today)
                        .putInt(PREF_COUNT, sentToday + 1)
                        .apply()
                }
            }

            BeastReminderScheduler.scheduleSingleReminder(
                context = applicationContext,
                config = config,
                minDelayMs = 60_000L
            )
        }
        return Result.success()
    }

    companion object {
        const val KEY_REMINDER_ID = "reminder_key"
        private const val PREFS_NAME = "beast_notification_quota"
        private const val PREF_DATE = "quota_date"
        private const val PREF_COUNT = "quota_count"
    }
}
