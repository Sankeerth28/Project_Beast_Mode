package com.example.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R
import com.example.core.DateUtils
import com.example.data.db.BeastDatabase
import com.example.data.db.WaterLogEntity
import com.example.data.db.XpTransactionEntity
import com.example.notifications.BeastNotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

object BeastWidgetUpdater {
    const val ACTION_HYDRATION_ADD_250 = "com.example.widgets.ACTION_HYDRATION_ADD_250"
    const val ACTION_HYDRATION_ADD_500 = "com.example.widgets.ACTION_HYDRATION_ADD_500"
    const val ACTION_HYDRATION_UNDO = "com.example.widgets.ACTION_HYDRATION_UNDO"
    const val ACTION_OPEN_CULT_APP = "com.example.widgets.ACTION_OPEN_CULT_APP"
    private const val PERIODIC_WORK_NAME = "beast_widgets_periodic_refresh"

    fun schedulePeriodicRefresh(context: Context) {
        runCatching {
            val request = PeriodicWorkRequestBuilder<BeastWidgetRefreshWorker>(30, TimeUnit.MINUTES).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }

    fun refreshAllAsync(context: Context) {
        val appCtx = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            runCatching { refreshAllSuspend(appCtx) }
        }
    }

    suspend fun refreshAllSuspend(context: Context) {
        val appWidgetManager = AppWidgetManager.getInstance(context)
        val snapshot = BeastWidgetSnapshotLoader.load(context)

        updateProvider(context, appWidgetManager, TransformationWidgetProvider::class.java) {
            buildTransformationViews(context, snapshot)
        }
        updateProvider(context, appWidgetManager, TodaysWorkoutWidgetProvider::class.java) {
            buildWorkoutViews(context, snapshot)
        }
        updateProvider(context, appWidgetManager, NutritionWidgetProvider::class.java) {
            buildNutritionViews(context, snapshot)
        }
        updateProvider(context, appWidgetManager, DisciplineWidgetProvider::class.java) {
            buildDisciplineViews(context, snapshot)
        }
        updateProvider(context, appWidgetManager, BodyProgressWidgetProvider::class.java) {
            buildBodyViews(context, snapshot)
        }
        updateProvider(context, appWidgetManager, RankXpWidgetProvider::class.java) {
            buildRankViews(context, snapshot)
        }
        updateProvider(context, appWidgetManager, HydrationWidgetProvider::class.java) {
            buildHydrationViews(context, snapshot)
        }
        updateProvider(context, appWidgetManager, DailyMotivationWidgetProvider::class.java) {
            buildMotivationViews(context, snapshot)
        }
        updateProvider(context, appWidgetManager, CultAttendanceWidgetProvider::class.java) {
            buildCultAttendanceViews(context, snapshot)
        }
        updateProvider(context, appWidgetManager, CultMembershipWidgetProvider::class.java) {
            buildCultMembershipViews(context, snapshot)
        }
        updateProvider(context, appWidgetManager, CultGymMissionWidgetProvider::class.java) {
            buildCultGymMissionViews(context, snapshot)
        }
        updateProvider(context, appWidgetManager, CultMembershipValueWidgetProvider::class.java) {
            buildCultMembershipValueViews(context, snapshot)
        }
    }

    private fun updateProvider(
        context: Context,
        manager: AppWidgetManager,
        cls: Class<*>,
        builder: () -> RemoteViews
    ) {
        val ids = manager.getAppWidgetIds(ComponentName(context, cls))
        if (ids.isEmpty()) return
        val views = builder()
        ids.forEach { id -> manager.updateAppWidget(id, views) }
    }

    private fun routePendingIntent(context: Context, route: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(BeastNotificationHelper.EXTRA_BEAST_ROUTE, route)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun widgetActionIntent(context: Context, action: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, BeastWidgetActionReceiver::class.java).apply {
            this.action = action
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    internal fun buildTransformationViews(context: Context, s: BeastWidgetSnapshot): RemoteViews {
        return RemoteViews(context.packageName, R.layout.widget_transformation).apply {
            setTextViewText(R.id.tv_day_badge, "DAY ${s.transformationDay} · ${s.rankName.uppercase()}")
            setTextViewText(R.id.tv_phase, s.phaseLabel.substringBefore(":"))
            setTextViewText(R.id.tv_motivation_title, s.motivationTitle)
            setTextViewText(R.id.tv_milestone, s.nextMilestoneLine)
            setProgressBar(R.id.progress_milestone, 100, s.milestoneProgressPct, false)
            setOnClickPendingIntent(R.id.widget_root, routePendingIntent(context, "home", 101))
        }
    }

    internal fun buildWorkoutViews(context: Context, s: BeastWidgetSnapshot): RemoteViews {
        return RemoteViews(context.packageName, R.layout.widget_workout).apply {
            setTextViewText(R.id.tv_status, s.todayWorkoutStatus)
            setTextViewText(R.id.tv_duration, s.todayWorkoutDuration)
            setTextViewText(R.id.tv_workout_title, s.todayWorkoutTitle)
            setTextViewText(R.id.tv_muscles, s.todayWorkoutMuscles)
            setTextViewText(R.id.btn_workout_action, s.todayWorkoutCta)
            val pi = routePendingIntent(context, "workout", 102)
            setOnClickPendingIntent(R.id.widget_root, pi)
            setOnClickPendingIntent(R.id.btn_workout_action, pi)
        }
    }

    internal fun buildNutritionViews(context: Context, s: BeastWidgetSnapshot): RemoteViews {
        return RemoteViews(context.packageName, R.layout.widget_nutrition).apply {
            setTextViewText(R.id.tv_kcal_line, s.kcalLine)
            setProgressBar(R.id.progress_kcal, 100, s.kcalProgressPct, false)
            setTextViewText(R.id.tv_protein_line, s.proteinLine)
            setProgressBar(R.id.progress_protein, 100, s.proteinProgressPct, false)
            val pi = routePendingIntent(context, "nutrition", 103)
            setOnClickPendingIntent(R.id.widget_root, pi)
            setOnClickPendingIntent(R.id.btn_quick_food, pi)
        }
    }

    internal fun buildDisciplineViews(context: Context, s: BeastWidgetSnapshot): RemoteViews {
        return RemoteViews(context.packageName, R.layout.widget_discipline).apply {
            setTextViewText(R.id.tv_streak, "${s.streakDays}d streak")
            setTextViewText(R.id.tv_score, "${s.disciplineScore} / 100")
            setTextViewText(R.id.tv_missions_habits, s.missionsAndHabitsLine)
            setProgressBar(R.id.progress_discipline, 100, s.disciplineScore, false)
            setOnClickPendingIntent(R.id.widget_root, routePendingIntent(context, "briefings", 104))
        }
    }

    internal fun buildBodyViews(context: Context, s: BeastWidgetSnapshot): RemoteViews {
        return RemoteViews(context.packageName, R.layout.widget_body).apply {
            setTextViewText(R.id.tv_weight, s.bodyWeightLine)
            setTextViewText(R.id.tv_trend, s.bodyTrendLine)
            setTextViewText(R.id.tv_milestone_body, s.bodyMilestoneLine)
            setProgressBar(R.id.progress_body, 100, s.bodyProgressPct, false)
            setOnClickPendingIntent(R.id.widget_root, routePendingIntent(context, "body", 105))
        }
    }

    internal fun buildRankViews(context: Context, s: BeastWidgetSnapshot): RemoteViews {
        return RemoteViews(context.packageName, R.layout.widget_rank).apply {
            setTextViewText(R.id.tv_rank_label, "LVL ${s.rankLevel} · ${s.rankName.uppercase()}")
            setTextViewText(R.id.tv_xp_total, "${s.totalXp} XP")
            setTextViewText(R.id.tv_next_rank, s.nextRankLine)
            setProgressBar(R.id.progress_xp, 100, s.rankProgressPct, false)
            setTextViewText(R.id.tv_latest_trophy, "Trophy: ${s.latestAchievementTitle}")
            setOnClickPendingIntent(R.id.widget_root, routePendingIntent(context, "character", 106))
        }
    }

    internal fun buildHydrationViews(context: Context, s: BeastWidgetSnapshot): RemoteViews {
        return RemoteViews(context.packageName, R.layout.widget_hydration).apply {
            setTextViewText(R.id.tv_water_total, "${s.waterMl} / ${s.waterTargetMl} ml")
            setTextViewText(R.id.tv_water_pct, "${s.waterProgressPct}%")
            setProgressBar(R.id.progress_water, 100, s.waterProgressPct, false)
            setOnClickPendingIntent(R.id.widget_root, routePendingIntent(context, "home", 107))
            setOnClickPendingIntent(R.id.btn_water_250, widgetActionIntent(context, ACTION_HYDRATION_ADD_250, 201))
            setOnClickPendingIntent(R.id.btn_water_500, widgetActionIntent(context, ACTION_HYDRATION_ADD_500, 202))
            setOnClickPendingIntent(R.id.btn_water_undo, widgetActionIntent(context, ACTION_HYDRATION_UNDO, 203))
        }
    }

    internal fun buildMotivationViews(context: Context, s: BeastWidgetSnapshot): RemoteViews {
        return RemoteViews(context.packageName, R.layout.widget_motivation).apply {
            setTextViewText(R.id.tv_day_tag, "DAY ${s.transformationDay} · BEAST MODE")
            setTextViewText(R.id.tv_headline, s.motivationTitle)
            setTextViewText(R.id.tv_quote, s.motivationMessage)
            setTextViewText(R.id.tv_primary_mission, s.primaryMissionTitle)
            setOnClickPendingIntent(R.id.widget_root, routePendingIntent(context, "briefings", 108))
        }
    }

    internal fun buildCultAttendanceViews(context: Context, s: BeastWidgetSnapshot): RemoteViews {
        return RemoteViews(context.packageName, R.layout.widget_cult_attendance).apply {
            setTextViewText(R.id.tv_cult_total, "${s.cultTotalVisits} total")
            setTextViewText(R.id.tv_cult_week_month, "Week: ${s.cultWeeklyVisits} · Month: ${s.cultMonthlyVisits}")
            setTextViewText(R.id.tv_cult_milestone, s.cultNextMilestoneLine)
            setProgressBar(R.id.progress_cult_milestone, 100, s.cultMilestoneProgressPct, false)
            setOnClickPendingIntent(R.id.widget_root, routePendingIntent(context, "cult", 109))
        }
    }

    internal fun buildCultMembershipViews(context: Context, s: BeastWidgetSnapshot): RemoteViews {
        return RemoteViews(context.packageName, R.layout.widget_cult_membership).apply {
            setTextViewText(R.id.tv_membership_type, s.cultMembershipTypeLabel)
            setTextViewText(R.id.tv_membership_status, s.cultMembershipStatusLabel)
            setTextViewText(R.id.tv_days_remaining, s.cultDaysRemainingLine)
            setTextViewText(R.id.tv_expiry_line, s.cultExpiryLine)
            setTextViewText(R.id.tv_renewal_note, s.cultRenewalNoteLine)
            setOnClickPendingIntent(R.id.widget_root, routePendingIntent(context, "cult", 110))
        }
    }

    internal fun buildCultGymMissionViews(context: Context, s: BeastWidgetSnapshot): RemoteViews {
        return RemoteViews(context.packageName, R.layout.widget_cult_mission).apply {
            setTextViewText(R.id.tv_mission_status, s.todayWorkoutStatus)
            setTextViewText(R.id.tv_mission_gym, s.cultPreferredGymLabel)
            setTextViewText(R.id.tv_mission_workout, s.todayWorkoutTitle)
            setTextViewText(R.id.tv_mission_muscles, s.todayWorkoutMuscles)
            setTextViewText(R.id.btn_start_beast, s.todayWorkoutCta)
            setOnClickPendingIntent(R.id.widget_root, routePendingIntent(context, "cult", 111))
            setOnClickPendingIntent(R.id.btn_start_beast, routePendingIntent(context, "workout", 112))
            setOnClickPendingIntent(R.id.btn_open_cult, widgetActionIntent(context, ACTION_OPEN_CULT_APP, 204))
        }
    }

    internal fun buildCultMembershipValueViews(context: Context, s: BeastWidgetSnapshot): RemoteViews {
        return RemoteViews(context.packageName, R.layout.widget_cult_value).apply {
            setTextViewText(R.id.tv_value_visits, s.cultValueVisitsLine)
            setTextViewText(R.id.tv_cost_per_visit, s.cultCostPerVisitLine)
            setTextViewText(R.id.tv_planned_vs_actual, s.cultPlannedVsActualLine)
            setProgressBar(R.id.progress_value_plan, 100, s.cultValueProgressPct, false)
            setOnClickPendingIntent(R.id.widget_root, routePendingIntent(context, "cult", 113))
        }
    }
}

class BeastWidgetRefreshWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        runCatching { BeastWidgetUpdater.refreshAllSuspend(applicationContext) }
        return Result.success()
    }
}

class BeastWidgetActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val pending = goAsync()
        val appCtx = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = BeastDatabase.getInstance(appCtx).dao()
                val today = DateUtils.todayIso()
                val goals = dao.getGoalsOnce()
                when (action) {
                    BeastWidgetUpdater.ACTION_HYDRATION_ADD_250,
                    BeastWidgetUpdater.ACTION_HYDRATION_ADD_500 -> {
                        val ml = if (action == BeastWidgetUpdater.ACTION_HYDRATION_ADD_250) 250 else 500
                        dao.insertWaterLog(WaterLogEntity(localDate = today, amountMl = ml))
                        val total = dao.getWaterLogsOnce().filter { it.localDate == today }.sumOf { it.amountMl }
                        val target = goals?.waterTargetMl ?: 3000
                        if (total in target..(target + 1500)) {
                            dao.insertXpIgnore(
                                XpTransactionEntity(
                                    eventKey = "hydration_target_$today",
                                    localDate = today,
                                    category = "Hydration",
                                    xpAmount = 15,
                                    description = "Reached daily hydration target"
                                )
                            )
                        }
                    }
                    BeastWidgetUpdater.ACTION_HYDRATION_UNDO -> {
                        val latestToday = dao.getWaterLogsOnce().firstOrNull { it.localDate == today }
                        if (latestToday != null) {
                            dao.deleteWaterLog(latestToday)
                        }
                    }
                    BeastWidgetUpdater.ACTION_OPEN_CULT_APP -> {
                        com.example.cult.CultIntegrationsHelper.openCultAppOrFallback(appCtx)
                    }
                }
                BeastWidgetUpdater.refreshAllSuspend(appCtx)
            } finally {
                pending.finish()
            }
        }
    }
}

abstract class BaseBeastWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        val appCtx = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                BeastWidgetUpdater.refreshAllSuspend(appCtx)
            } finally {
                pending.finish()
            }
        }
    }
}

class TransformationWidgetProvider : BaseBeastWidgetProvider()
class TodaysWorkoutWidgetProvider : BaseBeastWidgetProvider()
class NutritionWidgetProvider : BaseBeastWidgetProvider()
class DisciplineWidgetProvider : BaseBeastWidgetProvider()
class BodyProgressWidgetProvider : BaseBeastWidgetProvider()
class RankXpWidgetProvider : BaseBeastWidgetProvider()
class HydrationWidgetProvider : BaseBeastWidgetProvider()
class DailyMotivationWidgetProvider : BaseBeastWidgetProvider()
class CultAttendanceWidgetProvider : BaseBeastWidgetProvider()
class CultMembershipWidgetProvider : BaseBeastWidgetProvider()
class CultGymMissionWidgetProvider : BaseBeastWidgetProvider()
class CultMembershipValueWidgetProvider : BaseBeastWidgetProvider()
