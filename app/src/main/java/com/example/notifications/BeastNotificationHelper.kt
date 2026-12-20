package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object BeastNotificationHelper {

    const val CHANNEL_ID = "beast_mode_reminders"
    const val CHANNEL_WORKOUT_ONGOING = "beast_mode_active_workout"
    const val CHANNEL_MILESTONES = "beast_mode_milestones"
    const val EXTRA_BEAST_ROUTE = "beast_route"
    const val ONGOING_WORKOUT_NOTIFICATION_ID = 4099

    private const val CHANNEL_NAME = "Project Beast Mode Reminders"
    private const val CHANNEL_DESC = "Configurable workout, meal, hydration, sleep, weekly review, monthly recap, and backup reminders."

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                manager.createNotificationChannel(
                    NotificationChannel(CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_DEFAULT).apply {
                        description = CHANNEL_DESC
                    }
                )
            }
            if (manager.getNotificationChannel(CHANNEL_WORKOUT_ONGOING) == null) {
                manager.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_WORKOUT_ONGOING,
                        "Active Workout Session",
                        NotificationManager.IMPORTANCE_LOW
                    ).apply {
                        description = "Ongoing quick-return notification while a workout or rest timer is active."
                        setShowBadge(false)
                    }
                )
            }
            if (manager.getNotificationChannel(CHANNEL_MILESTONES) == null) {
                manager.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_MILESTONES,
                        "Milestones & Achievements",
                        NotificationManager.IMPORTANCE_DEFAULT
                    ).apply {
                        description = "Rank-up and Trophy Room unlock notifications."
                    }
                )
            }
        }
    }

    fun ensureChannel(context: Context) = ensureChannels(context)

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun routeForReminderKey(key: String): String = when (key) {
        "morning_motivation", "meal_prep" -> "briefings"
        "morning_workout" -> "workout"
        "meal_reminder", "protein_gap" -> "nutrition"
        "hydration", "creatine" -> "home"
        "bedtime" -> "recovery"
        "weekly_review" -> "reports"
        "monthly_recap" -> "wrapped"
        "monthly_photos" -> "photos"
        "milestone_alert" -> "trophies"
        "data_backup" -> "backup"
        "private_wellness_checkin" -> "womens_health"
        else -> "home"
    }

    fun postReminderNotification(
        context: Context,
        notificationId: Int,
        title: String,
        message: String,
        targetRoute: String = "home",
        channelId: String = CHANNEL_ID,
        silent: Boolean = false,
        vibrate: Boolean = true
    ): Boolean {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return false

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_BEAST_ROUTE, targetRoute)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setSilent(silent)
            .setContentIntent(pendingIntent)

        if (!vibrate) {
            builder.setVibrate(longArrayOf(0L))
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }

        return try {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun postOngoingWorkoutNotification(
        context: Context,
        workoutTitle: String,
        statusLine: String,
        isPaused: Boolean = false
    ): Boolean {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return false

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_BEAST_ROUTE, "workout")
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            ONGOING_WORKOUT_NOTIFICATION_ID,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        fun actionPendingIntent(action: String, code: Int): PendingIntent {
            val actIntent = Intent(context, com.example.widgets.BeastWidgetActionReceiver::class.java).apply {
                this.action = action
                if (action == com.example.widgets.BeastWidgetUpdater.ACTION_WORKOUT_LOG_SET) {
                    putExtra(com.example.widgets.BeastWidgetUpdater.EXTRA_SET_ACTION_ID,
                        com.example.data.logging.BeastCentralLoggingService.newActionId("notificationSet"))
                }
            }
            return PendingIntent.getBroadcast(
                context,
                code,
                actIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_WORKOUT_ONGOING)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Active Workout · $workoutTitle")
            .setContentText(statusLine)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(pendingIntent)
            .addAction(
                0,
                "Log Set",
                actionPendingIntent(com.example.widgets.BeastWidgetUpdater.ACTION_WORKOUT_LOG_SET, 4101)
            )
            .addAction(
                0,
                if (isPaused) "Resume" else "Pause",
                actionPendingIntent(com.example.widgets.BeastWidgetUpdater.ACTION_WORKOUT_TOGGLE_PAUSE, 4102)
            )
            .addAction(
                0,
                "Next Exercise",
                actionPendingIntent(com.example.widgets.BeastWidgetUpdater.ACTION_WORKOUT_NEXT_EXERCISE, 4103)
            )
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }

        return try {
            NotificationManagerCompat.from(context).notify(ONGOING_WORKOUT_NOTIFICATION_ID, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun cancelOngoingWorkoutNotification(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(ONGOING_WORKOUT_NOTIFICATION_ID)
        }
    }
}
