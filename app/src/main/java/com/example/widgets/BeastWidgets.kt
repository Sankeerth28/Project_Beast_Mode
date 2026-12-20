package com.example.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.QuickLogActivity
import com.example.R
import com.example.data.BeastRepository
import com.example.data.db.BeastDatabase
import com.example.data.logging.BeastCentralLoggingService
import com.example.data.logging.WidgetPreferencesStore
import com.example.notifications.BeastNotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

/**
 * Phase 6B — Ascension Native Widget System 2.0.
 *
 * Manages 15 native Android home-screen widgets (12 upgraded + 3 new: Supplements, Sleep &
 * Recovery, Beast Command Centre), responsive resize adaptation, strict `FLAG_IMMUTABLE`
 * PendingIntents, and atomic dispatch through [BeastCentralLoggingService].
 */
object BeastWidgetUpdater {
    // Hydration actions
    const val ACTION_HYDRATION_ADD_100 = "com.example.widgets.ACTION_HYDRATION_ADD_100"
    const val ACTION_HYDRATION_ADD_250 = "com.example.widgets.ACTION_HYDRATION_ADD_250"
    const val ACTION_HYDRATION_ADD_500 = "com.example.widgets.ACTION_HYDRATION_ADD_500"
    const val ACTION_HYDRATION_ADD_BOTTLE = "com.example.widgets.ACTION_HYDRATION_ADD_BOTTLE"
    const val ACTION_HYDRATION_UNDO = "com.example.widgets.ACTION_HYDRATION_UNDO"

    // Nutrition actions
    const val ACTION_NUTRITION_REPEAT_LAST = "com.example.widgets.ACTION_NUTRITION_REPEAT_LAST"
    const val ACTION_NUTRITION_UNDO = "com.example.widgets.ACTION_NUTRITION_UNDO"

    // Live Workout actions (widget + ongoing workout notification)
    const val ACTION_WORKOUT_START_OR_RESUME = "com.example.widgets.ACTION_WORKOUT_START_OR_RESUME"
    const val ACTION_WORKOUT_WEIGHT_MINUS = "com.example.widgets.ACTION_WORKOUT_WEIGHT_MINUS"
    const val ACTION_WORKOUT_WEIGHT_PLUS = "com.example.widgets.ACTION_WORKOUT_WEIGHT_PLUS"
    const val ACTION_WORKOUT_REPS_MINUS = "com.example.widgets.ACTION_WORKOUT_REPS_MINUS"
    const val ACTION_WORKOUT_REPS_PLUS = "com.example.widgets.ACTION_WORKOUT_REPS_PLUS"
    const val EXTRA_SET_ACTION_ID = "setActionId"
    const val ACTION_WORKOUT_LOG_SET = "com.example.widgets.ACTION_WORKOUT_LOG_SET"
    const val ACTION_WORKOUT_UNDO_SET = "com.example.widgets.ACTION_WORKOUT_UNDO_SET"
    const val ACTION_WORKOUT_NEXT_EXERCISE = "com.example.widgets.ACTION_WORKOUT_NEXT_EXERCISE"
    const val ACTION_WORKOUT_TOGGLE_PAUSE = "com.example.widgets.ACTION_WORKOUT_TOGGLE_PAUSE"
    const val ACTION_WORKOUT_SAFETY_STOP = "com.example.widgets.ACTION_WORKOUT_SAFETY_STOP"

    // Supplements, Habits & Recovery actions
    const val ACTION_SUPPLEMENT_MARK_NEXT = "com.example.widgets.ACTION_SUPPLEMENT_MARK_NEXT"
    const val ACTION_SUPPLEMENT_UNDO = "com.example.widgets.ACTION_SUPPLEMENT_UNDO"
    const val ACTION_HABIT_CHECK_NEXT = "com.example.widgets.ACTION_HABIT_CHECK_NEXT"
    const val ACTION_SLEEP_LOG_75H = "com.example.widgets.ACTION_SLEEP_LOG_75H"
    const val ACTION_RECOVERY_REST_DAY = "com.example.widgets.ACTION_RECOVERY_REST_DAY"

    // Cult companion action
    const val ACTION_OPEN_CULT_APP = "com.example.widgets.ACTION_OPEN_CULT_APP"

    const val EXTRA_HABIT_KEY = "extra_habit_key"
    const val EXTRA_3D_DEMO_EXERCISE_ID = "extra_3d_demo_exercise_id"

    val ALLOWED_ACTIONS: Set<String> = setOf(
        ACTION_HYDRATION_ADD_100,
        ACTION_HYDRATION_ADD_250,
        ACTION_HYDRATION_ADD_500,
        ACTION_HYDRATION_ADD_BOTTLE,
        ACTION_HYDRATION_UNDO,
        ACTION_NUTRITION_REPEAT_LAST,
        ACTION_NUTRITION_UNDO,
        ACTION_WORKOUT_START_OR_RESUME,
        ACTION_WORKOUT_WEIGHT_MINUS,
        ACTION_WORKOUT_WEIGHT_PLUS,
        ACTION_WORKOUT_REPS_MINUS,
        ACTION_WORKOUT_REPS_PLUS,
        ACTION_WORKOUT_LOG_SET,
        ACTION_WORKOUT_UNDO_SET,
        ACTION_WORKOUT_NEXT_EXERCISE,
        ACTION_WORKOUT_TOGGLE_PAUSE,
        ACTION_WORKOUT_SAFETY_STOP,
        ACTION_SUPPLEMENT_MARK_NEXT,
        ACTION_SUPPLEMENT_UNDO,
        ACTION_HABIT_CHECK_NEXT,
        ACTION_SLEEP_LOG_75H,
        ACTION_RECOVERY_REST_DAY,
        ACTION_OPEN_CULT_APP
    )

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

        updateProvider(context, appWidgetManager, TransformationWidgetProvider::class.java) { _ ->
            buildTransformationViews(context, snapshot)
        }
        updateProvider(context, appWidgetManager, TodaysWorkoutWidgetProvider::class.java) { opts ->
            buildWorkoutViews(context, snapshot, opts)
        }
        updateProvider(context, appWidgetManager, NutritionWidgetProvider::class.java) { opts ->
            buildNutritionViews(context, snapshot, opts)
        }
        updateProvider(context, appWidgetManager, DisciplineWidgetProvider::class.java) { _ ->
            buildDisciplineViews(context, snapshot)
        }
        updateProvider(context, appWidgetManager, BodyProgressWidgetProvider::class.java) { _ ->
            buildBodyViews(context, snapshot)
        }
        updateProvider(context, appWidgetManager, RankXpWidgetProvider::class.java) { _ ->
            buildRankViews(context, snapshot)
        }
        updateProvider(context, appWidgetManager, HydrationWidgetProvider::class.java) { _ ->
            buildHydrationViews(context, snapshot)
        }
        updateProvider(context, appWidgetManager, DailyMotivationWidgetProvider::class.java) { _ ->
            buildMotivationViews(context, snapshot)
        }
        updateProvider(context, appWidgetManager, CultAttendanceWidgetProvider::class.java) { _ ->
            buildCultAttendanceViews(context, snapshot)
        }
        updateProvider(context, appWidgetManager, CultMembershipWidgetProvider::class.java) { _ ->
            buildCultMembershipViews(context, snapshot)
        }
        updateProvider(context, appWidgetManager, CultGymMissionWidgetProvider::class.java) { _ ->
            buildCultGymMissionViews(context, snapshot)
        }
        updateProvider(context, appWidgetManager, CultMembershipValueWidgetProvider::class.java) { _ ->
            buildCultMembershipValueViews(context, snapshot)
        }
        updateProvider(context, appWidgetManager, SupplementsWidgetProvider::class.java) { _ ->
            buildSupplementsViews(context, snapshot)
        }
        updateProvider(context, appWidgetManager, RecoverySleepWidgetProvider::class.java) { _ ->
            buildRecoveryViews(context, snapshot)
        }
        updateProvider(context, appWidgetManager, BeastCommandCentreWidgetProvider::class.java) { opts ->
            buildCommandCentreViews(context, snapshot, opts)
        }
    }

    private fun updateProvider(
        context: Context,
        manager: AppWidgetManager,
        cls: Class<*>,
        builder: (Bundle?) -> RemoteViews
    ) {
        val ids = manager.getAppWidgetIds(ComponentName(context, cls))
        if (ids.isEmpty()) return
        ids.forEach { id ->
            val opts = runCatching { manager.getAppWidgetOptions(id) }.getOrNull()
            manager.updateAppWidget(id, builder(opts))
        }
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

    private fun quickLogPendingIntent(context: Context, mode: String, requestCode: Int): PendingIntent {
        val intent = QuickLogActivity.createIntent(context, mode)
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun widgetActionIntent(
        context: Context,
        action: String,
        requestCode: Int,
        extraHabitKey: String? = null
    ): PendingIntent {
        val intent = Intent(context, BeastWidgetActionReceiver::class.java).apply {
            this.action = action
            if (action == ACTION_WORKOUT_LOG_SET) putExtra(EXTRA_SET_ACTION_ID, BeastCentralLoggingService.newActionId("widgetSet"))
            if (extraHabitKey != null) putExtra(EXTRA_HABIT_KEY, extraHabitKey)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun isCompactHeight(options: Bundle?): Boolean {
        val minH = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 140) ?: 140
        return minH in 1..95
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

    private fun open3DDemoPendingIntent(context: Context, exerciseId: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_3D_DEMO_EXERCISE_ID, exerciseId)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    internal fun buildWorkoutViews(
        context: Context,
        s: BeastWidgetSnapshot,
        options: Bundle? = null
    ): RemoteViews {
        return RemoteViews(context.packageName, R.layout.widget_workout).apply {
            setTextViewText(R.id.tv_status, s.todayWorkoutStatus)
            setTextViewText(R.id.tv_duration, s.todayWorkoutDuration)
            setTextViewText(R.id.tv_workout_title, s.todayWorkoutTitle)
            setTextViewText(R.id.tv_muscles, s.todayWorkoutMuscles)
            setTextViewText(R.id.btn_workout_action, s.todayWorkoutCta)

            if (s.hasActiveWorkout) {
                val phaseBadge = when (s.activeLifecyclePhase) {
                    "READINESS" -> "CHECK-IN"
                    "PRIME" -> "PRIME"
                    "RAMP_UP" -> "RAMP-UP"
                    "RESET" -> "RESET"
                    "RECOVER" -> "RECOVER"
                    else -> "TRAIN"
                }
                setTextViewText(R.id.tv_lifecycle_phase, phaseBadge)
                setViewVisibility(R.id.tv_lifecycle_phase, View.VISIBLE)
            } else {
                setViewVisibility(R.id.tv_lifecycle_phase, View.GONE)
            }

            if (s.activeExerciseThumbResId != null && s.hasActiveWorkout) {
                setImageViewResource(R.id.iv_exercise_thumb, s.activeExerciseThumbResId)
                setViewVisibility(R.id.iv_exercise_thumb, View.VISIBLE)
            } else {
                setViewVisibility(R.id.iv_exercise_thumb, View.GONE)
            }

            val guardianPaused = s.guardianWidgetStatus.equals("Session Paused", ignoreCase = true)
            val showLiveControls = s.hasActiveWorkout && s.widgetQuickActionsEnabled && !guardianPaused && !isCompactHeight(options)
            setViewVisibility(R.id.container_active_controls, if (showLiveControls) View.VISIBLE else View.GONE)
            setViewVisibility(R.id.btn_workout_action, if (showLiveControls) View.GONE else View.VISIBLE)
            if (guardianPaused) {
                setTextViewText(R.id.tv_status, "SESSION PAUSED")
                setTextViewText(R.id.btn_workout_action, "OPEN SAFETY GUIDANCE")
            }

            val openWorkoutPi = routePendingIntent(context, "workout", 102)
            setOnClickPendingIntent(R.id.widget_root, openWorkoutPi)

            if (showLiveControls) {
                setTextViewText(R.id.tv_active_set_meta, s.activeSetMetaLine)
                setTextViewText(R.id.tv_active_weight_reps, s.activeWeightRepsDisplay)
                setTextViewText(R.id.btn_weight_minus, s.activeControlPrimaryMinusLabel)
                setTextViewText(R.id.btn_weight_plus, s.activeControlPrimaryPlusLabel)
                setTextViewText(R.id.btn_reps_minus, s.activeControlSecondaryMinusLabel)
                setTextViewText(R.id.btn_reps_plus, s.activeControlSecondaryPlusLabel)
                val secVis = if (s.activeShowSecondaryControls) View.VISIBLE else View.GONE
                setViewVisibility(R.id.btn_reps_minus, secVis)
                setViewVisibility(R.id.btn_reps_plus, secVis)
                setTextViewText(R.id.btn_pause_workout, if (s.activeWorkoutPaused) "RESUME" else "PAUSE")
                setOnClickPendingIntent(R.id.btn_weight_minus, widgetActionIntent(context, ACTION_WORKOUT_WEIGHT_MINUS, 301))
                setOnClickPendingIntent(R.id.btn_weight_plus, widgetActionIntent(context, ACTION_WORKOUT_WEIGHT_PLUS, 302))
                setOnClickPendingIntent(R.id.btn_reps_minus, widgetActionIntent(context, ACTION_WORKOUT_REPS_MINUS, 303))
                setOnClickPendingIntent(R.id.btn_reps_plus, widgetActionIntent(context, ACTION_WORKOUT_REPS_PLUS, 304))
                setOnClickPendingIntent(R.id.btn_log_set, widgetActionIntent(context, ACTION_WORKOUT_LOG_SET, 305))
                setOnClickPendingIntent(R.id.btn_set_undo, widgetActionIntent(context, ACTION_WORKOUT_UNDO_SET, 306))
                setOnClickPendingIntent(R.id.btn_next_exercise, widgetActionIntent(context, ACTION_WORKOUT_NEXT_EXERCISE, 307))
                setOnClickPendingIntent(R.id.btn_pause_workout, widgetActionIntent(context, ACTION_WORKOUT_TOGGLE_PAUSE, 308))
                // Finishing always opens confirmation in QuickLogActivity so a session is never accidentally ended
                setOnClickPendingIntent(R.id.btn_finish_workout, quickLogPendingIntent(context, QuickLogActivity.MODE_WORKOUT_FINISH, 309))
                val demoId = s.activeExerciseId.ifBlank { "barbell_bench_press" }
                setOnClickPendingIntent(R.id.btn_open_3d_demo, open3DDemoPendingIntent(context, demoId, 311))
                setOnClickPendingIntent(R.id.btn_stop_safely, widgetActionIntent(context, ACTION_WORKOUT_SAFETY_STOP, 312))
            } else {
                val startActionPi = if (s.todayWorkoutCta == "START WORKOUT" && s.widgetQuickActionsEnabled) {
                    widgetActionIntent(context, ACTION_WORKOUT_START_OR_RESUME, 310)
                } else {
                    openWorkoutPi
                }
                setOnClickPendingIntent(R.id.btn_workout_action, startActionPi)
            }
        }
    }

    internal fun buildNutritionViews(
        context: Context,
        s: BeastWidgetSnapshot,
        options: Bundle? = null
    ): RemoteViews {
        return RemoteViews(context.packageName, R.layout.widget_nutrition).apply {
            setTextViewText(R.id.tv_kcal_line, s.kcalLine)
            setProgressBar(R.id.progress_kcal, 100, s.kcalProgressPct, false)
            setTextViewText(R.id.tv_protein_line, s.proteinLine)
            setProgressBar(R.id.progress_protein, 100, s.proteinProgressPct, false)
            setTextViewText(R.id.tv_macro_summary, s.nutritionMacroSummary)

            val showActions = s.widgetQuickActionsEnabled && !isCompactHeight(options)
            setViewVisibility(R.id.row_nutrition_actions, if (showActions) View.VISIBLE else View.GONE)

            setOnClickPendingIntent(R.id.widget_root, routePendingIntent(context, "nutrition", 103))
            setOnClickPendingIntent(R.id.btn_quick_food, quickLogPendingIntent(context, QuickLogActivity.MODE_AI_MEAL, 320))
            setOnClickPendingIntent(R.id.btn_nutrition_voice, quickLogPendingIntent(context, QuickLogActivity.MODE_VOICE_MEAL, 321))
            setOnClickPendingIntent(R.id.btn_nutrition_photo, quickLogPendingIntent(context, QuickLogActivity.MODE_PHOTO_MEAL, 322))
            setOnClickPendingIntent(R.id.btn_nutrition_scan, quickLogPendingIntent(context, QuickLogActivity.MODE_SCAN_BARCODE, 323))
            setOnClickPendingIntent(R.id.btn_nutrition_repeat, widgetActionIntent(context, ACTION_NUTRITION_REPEAT_LAST, 324))
            setOnClickPendingIntent(R.id.btn_nutrition_undo, widgetActionIntent(context, ACTION_NUTRITION_UNDO, 325))
        }
    }

    internal fun buildDisciplineViews(context: Context, s: BeastWidgetSnapshot): RemoteViews {
        return RemoteViews(context.packageName, R.layout.widget_discipline).apply {
            setTextViewText(R.id.tv_streak, "${s.streakDays}d streak")
            setTextViewText(R.id.tv_score, "${s.disciplineScore} / 100")
            setTextViewText(R.id.tv_missions_habits, s.missionsAndHabitsLine)
            setProgressBar(R.id.progress_discipline, 100, s.disciplineScore, false)
            setTextViewText(R.id.btn_check_habit, s.nextManualHabitLabel)
            setViewVisibility(R.id.btn_check_habit, if (s.widgetQuickActionsEnabled) View.VISIBLE else View.GONE)
            setOnClickPendingIntent(R.id.widget_root, routePendingIntent(context, "briefings", 104))
            setOnClickPendingIntent(
                R.id.btn_check_habit,
                widgetActionIntent(context, ACTION_HABIT_CHECK_NEXT, 330, extraHabitKey = s.nextManualHabitKey)
            )
        }
    }

    internal fun buildBodyViews(context: Context, s: BeastWidgetSnapshot): RemoteViews {
        return RemoteViews(context.packageName, R.layout.widget_body).apply {
            setTextViewText(R.id.tv_weight, s.bodyWeightLine)
            setTextViewText(R.id.tv_trend, s.bodyTrendLine)
            setTextViewText(R.id.tv_milestone_body, s.bodyMilestoneLine)
            setProgressBar(R.id.progress_body, 100, s.bodyProgressPct, false)
            setViewVisibility(R.id.btn_quick_body, if (s.bodyHiddenOrSafe) View.GONE else View.VISIBLE)
            setOnClickPendingIntent(R.id.widget_root, routePendingIntent(context, "body", 105))
            setOnClickPendingIntent(R.id.btn_quick_body, quickLogPendingIntent(context, QuickLogActivity.MODE_BODY, 335))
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
            setTextViewText(R.id.btn_water_bottle, "+${s.hydrationBottleMl}")
            val vis = if (s.widgetQuickActionsEnabled) View.VISIBLE else View.GONE
            setViewVisibility(R.id.btn_water_100, vis)
            setViewVisibility(R.id.btn_water_250, vis)
            setViewVisibility(R.id.btn_water_500, vis)
            setViewVisibility(R.id.btn_water_bottle, vis)
            setViewVisibility(R.id.btn_water_undo, vis)
            setOnClickPendingIntent(R.id.widget_root, quickLogPendingIntent(context, QuickLogActivity.MODE_HYDRATION, 107))
            setOnClickPendingIntent(R.id.btn_water_100, widgetActionIntent(context, ACTION_HYDRATION_ADD_100, 200))
            setOnClickPendingIntent(R.id.btn_water_250, widgetActionIntent(context, ACTION_HYDRATION_ADD_250, 201))
            setOnClickPendingIntent(R.id.btn_water_500, widgetActionIntent(context, ACTION_HYDRATION_ADD_500, 202))
            setOnClickPendingIntent(R.id.btn_water_bottle, widgetActionIntent(context, ACTION_HYDRATION_ADD_BOTTLE, 205))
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

    internal fun buildSupplementsViews(context: Context, s: BeastWidgetSnapshot): RemoteViews {
        return RemoteViews(context.packageName, R.layout.widget_supplements).apply {
            setTextViewText(R.id.tv_supp_status, s.supplementsRemainingLine)
            setTextViewText(R.id.tv_supp_next, s.nextSupplementName)
            setTextViewText(R.id.tv_supp_sub, s.supplementsSubLine)
            val vis = if (s.widgetQuickActionsEnabled) View.VISIBLE else View.GONE
            setViewVisibility(R.id.btn_supp_take, vis)
            setViewVisibility(R.id.btn_supp_undo, vis)
            setOnClickPendingIntent(R.id.widget_root, quickLogPendingIntent(context, QuickLogActivity.MODE_SUPPLEMENTS, 114))
            setOnClickPendingIntent(R.id.btn_supp_take, widgetActionIntent(context, ACTION_SUPPLEMENT_MARK_NEXT, 340))
            setOnClickPendingIntent(R.id.btn_supp_undo, widgetActionIntent(context, ACTION_SUPPLEMENT_UNDO, 341))
        }
    }

    internal fun buildRecoveryViews(context: Context, s: BeastWidgetSnapshot): RemoteViews {
        return RemoteViews(context.packageName, R.layout.widget_recovery).apply {
            setTextViewText(R.id.tv_recovery_badge, s.recoveryBadge)
            setTextViewText(R.id.tv_sleep_line, s.latestSleepLine)
            setTextViewText(R.id.tv_recovery_sub, s.recoverySubLine)
            val vis = if (s.widgetQuickActionsEnabled) View.VISIBLE else View.GONE
            setViewVisibility(R.id.btn_log_sleep_7h, vis)
            setViewVisibility(R.id.btn_mark_rest_day, vis)
            setOnClickPendingIntent(R.id.widget_root, routePendingIntent(context, "recovery", 115))
            setOnClickPendingIntent(R.id.btn_log_sleep_7h, widgetActionIntent(context, ACTION_SLEEP_LOG_75H, 345))
            setOnClickPendingIntent(R.id.btn_recovery_checkin, quickLogPendingIntent(context, QuickLogActivity.MODE_SLEEP_RECOVERY, 346))
            setOnClickPendingIntent(R.id.btn_mark_rest_day, widgetActionIntent(context, ACTION_RECOVERY_REST_DAY, 347))
        }
    }

    internal fun buildCommandCentreViews(
        context: Context,
        s: BeastWidgetSnapshot,
        options: Bundle? = null
    ): RemoteViews {
        return RemoteViews(context.packageName, R.layout.widget_command_centre).apply {
            setTextViewText(R.id.tv_cmd_rank, "DAY ${s.transformationDay} · ${s.rankName.uppercase()}")
            setTextViewText(R.id.tv_cmd_status, s.commandCentreStatus)
            setViewVisibility(R.id.row_cmd_secondary, if (isCompactHeight(options)) View.GONE else View.VISIBLE)

            setOnClickPendingIntent(R.id.widget_root, quickLogPendingIntent(context, QuickLogActivity.MODE_COMMAND, 116))
            setOnClickPendingIntent(R.id.btn_cmd_1, quickLogPendingIntent(context, QuickLogActivity.MODE_AI_MEAL, 351))
            // Respect read-only widget mode: route to Quick Log instead of silent direct write
            setOnClickPendingIntent(
                R.id.btn_cmd_2,
                if (s.widgetQuickActionsEnabled) widgetActionIntent(context, ACTION_HYDRATION_ADD_250, 352)
                else quickLogPendingIntent(context, QuickLogActivity.MODE_HYDRATION, 352)
            )
            setOnClickPendingIntent(
                R.id.btn_cmd_3,
                if (s.hasActiveWorkout) quickLogPendingIntent(context, QuickLogActivity.MODE_WORKOUT_SET, 353)
                else routePendingIntent(context, "workout", 353)
            )
            setOnClickPendingIntent(R.id.btn_cmd_4, quickLogPendingIntent(context, QuickLogActivity.MODE_VOICE_MEAL, 354))
            setOnClickPendingIntent(
                R.id.btn_cmd_5,
                if (s.widgetQuickActionsEnabled) widgetActionIntent(context, ACTION_SUPPLEMENT_MARK_NEXT, 355)
                else quickLogPendingIntent(context, QuickLogActivity.MODE_SUPPLEMENTS, 355)
            )
            // Discreet optional Wellness shortcut ONLY if user explicitly opted in (still zero menstrual data displayed!)
            if (s.showDiscreetWellnessShortcut) {
                setTextViewText(R.id.btn_cmd_6, "WELLNESS")
                setOnClickPendingIntent(R.id.btn_cmd_6, quickLogPendingIntent(context, QuickLogActivity.MODE_PRIVATE_WELLNESS, 356))
            } else {
                setTextViewText(R.id.btn_cmd_6, "QUICK LOG")
                setOnClickPendingIntent(R.id.btn_cmd_6, quickLogPendingIntent(context, QuickLogActivity.MODE_COMMAND, 356))
            }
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
        if (action !in BeastWidgetUpdater.ALLOWED_ACTIONS) return
        val pending = goAsync()
        val appCtx = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                handleWidgetAction(appCtx, action, intent.getStringExtra(BeastWidgetUpdater.EXTRA_HABIT_KEY),
                    intent.getStringExtra(BeastWidgetUpdater.EXTRA_SET_ACTION_ID))
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        /** Exposed for direct deterministic Robolectric testing without background thread flakes. */
        suspend fun handleWidgetAction(
            appCtx: Context,
            action: String,
            habitKeyExtra: String? = null,
            setActionId: String? = null
        ): BeastCentralLoggingService.LogActionResult {
            if (action !in BeastWidgetUpdater.ALLOWED_ACTIONS) {
                return BeastCentralLoggingService.LogActionResult(false, "Rejected unknown widget action.")
            }
            val cfg = WidgetPreferencesStore.loadConfig(appCtx)
            if (!cfg.widgetQuickActionsEnabled && action != BeastWidgetUpdater.ACTION_OPEN_CULT_APP) {
                return BeastCentralLoggingService.LogActionResult(false, "Widget quick actions are disabled in Settings.")
            }

            val db = BeastDatabase.getInstance(appCtx)
            val repo = BeastRepository(db.dao(), db)
            val logger = BeastCentralLoggingService(appCtx, repo)

            val result = when (action) {
                BeastWidgetUpdater.ACTION_HYDRATION_ADD_100 -> logger.logHydration(100)
                BeastWidgetUpdater.ACTION_HYDRATION_ADD_250 -> logger.logHydration(250)
                BeastWidgetUpdater.ACTION_HYDRATION_ADD_500 -> logger.logHydration(500)
                BeastWidgetUpdater.ACTION_HYDRATION_ADD_BOTTLE -> logger.logHydration(cfg.bottleSizeMl)
                BeastWidgetUpdater.ACTION_HYDRATION_UNDO -> logger.undoLastHydration()
                BeastWidgetUpdater.ACTION_NUTRITION_REPEAT_LAST -> logger.repeatMostRecentMealForToday()
                BeastWidgetUpdater.ACTION_NUTRITION_UNDO -> logger.undoLastFoodBatch()
                BeastWidgetUpdater.ACTION_WORKOUT_START_OR_RESUME -> logger.startOrResumeTodaysWorkout(fromWidget = true)
                BeastWidgetUpdater.ACTION_WORKOUT_WEIGHT_MINUS -> logger.adjustActiveSetWeight(-1)
                BeastWidgetUpdater.ACTION_WORKOUT_WEIGHT_PLUS -> logger.adjustActiveSetWeight(+1)
                BeastWidgetUpdater.ACTION_WORKOUT_REPS_MINUS -> logger.adjustActiveSetReps(-1)
                BeastWidgetUpdater.ACTION_WORKOUT_REPS_PLUS -> logger.adjustActiveSetReps(+1)
                BeastWidgetUpdater.ACTION_WORKOUT_LOG_SET -> logger.logCurrentActiveSet(
                    clientActionId = setActionId ?: BeastCentralLoggingService.newActionId("widgetSet"))
                BeastWidgetUpdater.ACTION_WORKOUT_UNDO_SET -> logger.undoLastActiveSet()
                BeastWidgetUpdater.ACTION_WORKOUT_NEXT_EXERCISE -> logger.moveToNextExercise()
                BeastWidgetUpdater.ACTION_WORKOUT_TOGGLE_PAUSE -> logger.togglePauseActiveWorkout()
                BeastWidgetUpdater.ACTION_WORKOUT_SAFETY_STOP -> {
                    val activeDraft = db.dao().getActiveDraftSessionOnce()
                    WidgetPreferencesStore.setActiveLifecyclePhase(appCtx, "RECOVER")
                    logger.recordSafetyStop(
                        sessionId = activeDraft?.id,
                        reason = "Stopped safely from Train Command Widget."
                    )
                }
                BeastWidgetUpdater.ACTION_SUPPLEMENT_MARK_NEXT -> logger.markSupplementTaken()
                BeastWidgetUpdater.ACTION_SUPPLEMENT_UNDO -> logger.undoLastSupplement()
                BeastWidgetUpdater.ACTION_HABIT_CHECK_NEXT -> logger.toggleManualHabit(habitKeyExtra ?: "homemade_meals")
                BeastWidgetUpdater.ACTION_SLEEP_LOG_75H -> logger.logSleepAndRecovery(sleepHours = 7.5, sleepQuality = 4)
                BeastWidgetUpdater.ACTION_RECOVERY_REST_DAY -> logger.logSleepAndRecovery(markRestDay = true)
                BeastWidgetUpdater.ACTION_OPEN_CULT_APP -> {
                    com.example.cult.CultIntegrationsHelper.openCultAppOrFallback(appCtx)
                    BeastCentralLoggingService.LogActionResult(true, "Opened Cult companion")
                }
                else -> BeastCentralLoggingService.LogActionResult(false, "Unhandled action")
            }
            BeastWidgetUpdater.refreshAllSuspend(appCtx)
            return result
        }
    }
}

abstract class BaseBeastWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        triggerRefresh(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle?
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        triggerRefresh(context)
    }

    private fun triggerRefresh(context: Context) {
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
class SupplementsWidgetProvider : BaseBeastWidgetProvider()
class RecoverySleepWidgetProvider : BaseBeastWidgetProvider()
class BeastCommandCentreWidgetProvider : BaseBeastWidgetProvider()
