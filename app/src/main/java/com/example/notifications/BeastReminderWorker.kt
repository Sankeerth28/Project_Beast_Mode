package com.example.notifications

import android.content.Context
import androidx.core.content.edit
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

        if (key == BeastReminderScheduler.KEY_PRIVATE_WELLNESS_CHECKIN) {
            val womensPrefs = dao.getWomensWellnessPreferencesOnce()
            val allowPrivate = womensPrefs?.moduleEnabled == true && womensPrefs.privateCycleRemindersEnabled
            if (allowPrivate) {
                val currentHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                val inQuietHours = AscensionEngine.isWithinQuietHours(
                    hourOfDay = currentHour,
                    startHour = settings?.quietHoursStartHour ?: 22,
                    endHour = settings?.quietHoursEndHour ?: 6
                )
                val prefs = applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val today = DateUtils.todayIso()
                val storedDate = prefs.getString(PREF_DATE, "")
                val sentToday = if (storedDate == today) prefs.getInt(PREF_COUNT, 0) else 0
                val underCap = sentToday < (settings?.maxDailyNotifications ?: 6).coerceIn(1, 20)
                if (!inQuietHours && underCap) {
                    // Privacy invariant: strictly neutral lock-screen wording (zero menstrual/reproductive terms)
                    val posted = BeastNotificationHelper.postReminderNotification(
                        context = applicationContext,
                        notificationId = key.hashCode(),
                        title = "Daily Wellness Check-In",
                        message = "Open your private check-in log when convenient.",
                        targetRoute = BeastNotificationHelper.routeForReminderKey(key),
                        silent = settings?.notificationSoundEnabled == false,
                        vibrate = settings?.notificationVibrateEnabled != false
                    )
                    if (posted) {
                        prefs.edit {
                            putString(PREF_DATE, today)
                            putInt(PREF_COUNT, sentToday + 1)
                        }
                    }
                }
                BeastReminderScheduler.syncPrivateWellnessReminder(
                    context = applicationContext,
                    enabled = true,
                    minDelayMs = 60_000L
                )
            } else {
                BeastReminderScheduler.syncPrivateWellnessReminder(applicationContext, enabled = false)
            }
            return Result.success()
        }

        val config = dao.getReminderConfigsOnce().find { it.key == key } ?: return Result.success()

        if (settings?.remindersEnabled == true && config.enabled) {
            val personalization = dao.getPersonalizationProfileOnce()
            val safetyFlags = com.example.core.PersonalizationEngine.parseCsvSet(personalization?.safetyFlagsCsv.orEmpty())
            val edActive = com.example.core.PersonalizationEngine.FLAG_ED_SUPPORT in safetyFlags
            val maternalActive = com.example.core.PersonalizationEngine.FLAG_PREGNANCY in safetyFlags ||
                com.example.core.PersonalizationEngine.FLAG_POSTPARTUM in safetyFlags

            val (safeTitle, safeMessage) = resolveSafeReminderCopy(
                key = config.key,
                title = config.title,
                message = config.message,
                edSupportActive = edActive,
                maternalSafetyActive = maternalActive
            )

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
                    title = safeTitle,
                    message = safeMessage,
                    targetRoute = BeastNotificationHelper.routeForReminderKey(key),
                    silent = !settings.notificationSoundEnabled,
                    vibrate = settings.notificationVibrateEnabled
                )
                if (posted) {
                    prefs.edit {
                        putString(PREF_DATE, today)
                        putInt(PREF_COUNT, sentToday + 1)
                    }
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

        /**
         * Adapts reminder copy when clinical safety flags (Eating Disorder Support or
         * Pregnancy/Postpartum clearance mode) are active so scale/calorie/intense-workout
         * prompts are replaced with supportive neutral guidance.
         */
        fun resolveSafeReminderCopy(
            key: String,
            title: String,
            message: String,
            edSupportActive: Boolean,
            maternalSafetyActive: Boolean
        ): Pair<String, String> {
            val lowerKey = key.lowercase()
            val lowerCombined = "$title $message".lowercase()
            if (edSupportActive && (
                    "weight" in lowerKey || "scale" in lowerCombined || "weigh" in lowerCombined ||
                        "calorie" in lowerCombined || "kcal" in lowerCombined || "protein" in lowerKey || "meal" in lowerKey
                    )
            ) {
                return "Mindful Wellness Check-In" to "Take a calm moment to nourish yourself and check in with your energy — no scale or calorie pressure."
            }
            if (maternalSafetyActive && ("workout" in lowerKey || "gym" in lowerCombined || "lift" in lowerCombined)) {
                return "Clinician-Cleared Movement Check-In" to "Follow your obstetric or postpartum clinician's movement guidance today — gentle walking or rest both count."
            }
            return title to message
        }
    }
}
