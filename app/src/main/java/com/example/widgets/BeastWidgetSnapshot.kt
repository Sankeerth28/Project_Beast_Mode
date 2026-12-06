package com.example.widgets

import android.content.Context
import com.example.core.AscensionEngine
import com.example.core.CultCommandEngine
import com.example.core.DateUtils
import com.example.core.FitnessCalculators
import com.example.data.db.*
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pure read-only snapshot loaded from Room SQLite for all 8 home-screen widgets.
 * Strictly honors widget privacy flags (hides weight, nutrition, or finance when enabled).
 */
data class BeastWidgetSnapshot(
    val transformationDay: Int,
    val phaseLabel: String,
    val rankName: String,
    val rankLevel: Int,
    val totalXp: Int,
    val rankProgressPct: Int,
    val nextRankLine: String,
    val latestAchievementTitle: String,
    val nextMilestoneLine: String,
    val milestoneProgressPct: Int,
    val motivationTitle: String,
    val motivationMessage: String,
    val primaryMissionTitle: String,
    val todayWorkoutTitle: String,
    val todayWorkoutMuscles: String,
    val todayWorkoutDuration: String,
    val todayWorkoutStatus: String,
    val todayWorkoutCta: String,
    val kcalLine: String,
    val kcalProgressPct: Int,
    val proteinLine: String,
    val proteinProgressPct: Int,
    val disciplineScore: Int,
    val streakDays: Int,
    val missionsAndHabitsLine: String,
    val bodyWeightLine: String,
    val bodyTrendLine: String,
    val bodyMilestoneLine: String,
    val bodyProgressPct: Int,
    val waterMl: Int,
    val waterTargetMl: Int,
    val waterProgressPct: Int,
    // 4 Native Cult.fit Companion Widget fields
    val cultWeeklyVisits: Int = 0,
    val cultMonthlyVisits: Int = 0,
    val cultTotalVisits: Int = 0,
    val cultNextMilestoneLine: String = "Next milestone: 10 visits",
    val cultMilestoneProgressPct: Int = 0,
    val cultMembershipTypeLabel: String = "CULT MEMBERSHIP",
    val cultMembershipStatusLabel: String = "SETUP",
    val cultDaysRemainingLine: String = "Tap to configure plan",
    val cultExpiryLine: String = "Expiry: --",
    val cultRenewalNoteLine: String = "Reminders: 60 / 30 / 15 / 7 / 1d",
    val cultPreferredGymLabel: String = "Cult Gym",
    val cultValueVisitsLine: String = "0 visits",
    val cultCostPerVisitLine: String = "Cost/visit: --",
    val cultPlannedVsActualLine: String = "Planned pace: --",
    val cultValueProgressPct: Int = 0
)

object BeastWidgetSnapshotLoader {

    suspend fun load(context: Context): BeastWidgetSnapshot {
        val dao = BeastDatabase.getInstance(context).dao()
        return loadFromDao(dao)
    }

    suspend fun loadFromDao(dao: BeastDao): BeastWidgetSnapshot {
        val today = DateUtils.todayIso()
        val profile = dao.getProfileOnce() ?: UserProfileEntity()
        val goals = dao.getGoalsOnce() ?: FitnessGoalsEntity()
        val settings = dao.getSettingsOnce() ?: AppSettingsEntity()
        val sessions = dao.getSessionsOnce()
        val activeDraft = dao.getActiveDraftSessionOnce()
        val templates = dao.getTemplatesForProgram(goals.activeProgramId)
        val foodLogs = dao.getFoodLogsOnce()
        val waterLogs = dao.getWaterLogsOnce()
        val sleepLogs = dao.getSleepLogsOnce()
        val stepLogs = dao.getStepLogsOnce()
        val recoveryLogs = dao.getRecoveryLogsOnce()
        val habitLogs = dao.getHabitLogsOnce()
        val measurements = dao.getMeasurementsOnce()
        val xpTx = dao.getXpTransactionsOnce()
        val achievements = dao.getAchievementsOnce()
        val milestones = dao.getRoadmapMilestonesOnce()
        val prs = dao.getPersonalRecordsOnce()
        val supplements = dao.getSupplementsOnce()
        val suppLogs = dao.getSupplementLogsOnce()
        val expenses = dao.getExpensesOnce()
        val overrides = dao.getMissionOverridesOnce()
        val cultMembership = dao.getCultMembershipOnce()
        val gymAttendance = dao.getGymAttendanceOnce()

        val dayNum = DateUtils.transformationDayNumber(profile.transformationStartDate)
        val phase = AscensionEngine.transformationPhase(dayNum)
        val totalXp = xpTx.sumOf { it.xpAmount }
        val rankState = AscensionEngine.computeCharacterRank(totalXp, settings.customRankThresholdsCsv)

        val dow = DateUtils.dayOfWeekIso()
        val todayTemplate = templates.find { it.dayOfWeek == dow } ?: templates.firstOrNull()
        val completedTodayWorkout = sessions.any { it.localDate == today && it.isCompleted }
        val hasPrToday = prs.any { it.localDate == today }
        val last7 = (0 until 7).map { DateUtils.daysAgoIso(it) }.toSet()

        val activeDates = (
            sessions.filter { it.isCompleted }.map { it.localDate } +
                foodLogs.map { it.localDate } +
                waterLogs.map { it.localDate } +
                habitLogs.filter { it.isCompleted }.map { it.localDate }
            ).toSet()
        val restDates = recoveryLogs.filter { it.isPlannedOrMedicalRest }.map { it.localDate }.toSet()
        val streak = FitnessCalculators.computeConsistencyStreak(activeDates, restDates, today)

        val comeback = AscensionEngine.evaluateComebackProtocol(
            sessions = sessions, foodLogs = foodLogs, waterLogs = waterLogs,
            habitLogs = habitLogs, recoveryLogs = recoveryLogs, goals = goals,
            thresholdDays = settings.comebackThresholdDays, todayIso = today
        )
        val missions = AscensionEngine.buildDailyMissions(
            todayIso = today, todayTemplate = todayTemplate, sessions = sessions,
            foodLogs = foodLogs, waterLogs = waterLogs, sleepLogs = sleepLogs,
            stepLogs = stepLogs, recoveryLogs = recoveryLogs, supplementLogs = suppLogs,
            supplements = supplements, habitLogs = habitLogs, expenses = expenses,
            goals = goals, overrides = overrides
        )
        val activeMissions = missions.filter { !it.isSkipped }
        val primaryMissions = activeMissions.filter { it.category == "PRIMARY" }
        val allPrimaryDone = primaryMissions.isNotEmpty() && primaryMissions.all { it.isCompleted }
        val nextPrimary = primaryMissions.firstOrNull { !it.isCompleted }?.title ?: "All primary missions complete"

        val motivation = AscensionEngine.buildMotivation(
            style = settings.motivationStyle,
            hourOfDay = AscensionEngine.currentHourOfDay(),
            todayTemplate = todayTemplate,
            completedTodayWorkout = completedTodayWorkout,
            hasRecentPrToday = hasPrToday,
            streakDays = streak,
            transformationDay = dayNum,
            comebackActive = comeback.isTriggered,
            allPrimaryMissionsDone = allPrimaryDone,
            isPlannedRest = todayTemplate?.isRestDay == true
        )

        val nextMilestone = milestones.firstOrNull { !it.isCompleted }
        val doneMilestones = milestones.count { it.isCompleted }
        val milestonePct = if (milestones.isEmpty()) 0 else ((doneMilestones * 100f) / milestones.size).roundToInt()

        val workoutStatus = when {
            activeDraft != null -> "IN PROGRESS · ${activeDraft.mode}"
            completedTodayWorkout -> "COMPLETED TODAY"
            todayTemplate?.isRestDay == true -> "RECOVERY DAY"
            todayTemplate?.isOptionalCardio == true -> "OPTIONAL CARDIO"
            else -> "TODAY'S WORKOUT"
        }
        val workoutCta = when {
            activeDraft != null -> "RESUME ACTIVE WORKOUT"
            completedTodayWorkout -> "VIEW LOGGED WORKOUT"
            todayTemplate?.isRestDay == true -> "OPEN RECOVERY & PREP"
            else -> "START WORKOUT"
        }
        val workoutDuration = when {
            todayTemplate?.isRestDay == true -> "Rest & Prep"
            todayTemplate?.isOptionalCardio == true -> "15–30 min"
            goals.preferredWorkoutMode == "SURVIVAL" -> "~15–20 min"
            goals.preferredWorkoutMode == "BUSY" -> "~30–35 min"
            else -> "~45–60 min"
        }

        // Nutrition (privacy-aware)
        val todayFood = foodLogs.filter { it.localDate == today }
        val todayKcal = todayFood.sumOf { it.kcal }.roundToInt()
        val todayProtein = todayFood.sumOf { it.proteinG }.roundToInt()
        val kcalRem = max(0, goals.dailyCalories - todayKcal)
        val protRem = max(0, goals.proteinTargetG - todayProtein)
        val kcalPct = if (goals.dailyCalories > 0) min(100, (todayKcal * 100) / goals.dailyCalories) else 0
        val protPct = if (goals.proteinTargetG > 0) min(100, (todayProtein * 100) / goals.proteinTargetG) else 0
        val kcalLine = if (settings.widgetPrivacyHideNutrition) {
            "Calories hidden (Privacy ON)"
        } else {
            "$todayKcal / ${goals.dailyCalories} kcal · $kcalRem left"
        }
        val proteinLine = if (settings.widgetPrivacyHideNutrition) {
            "Protein hidden (Privacy ON)"
        } else {
            "Protein $todayProtein / ${goals.proteinTargetG}g · ${protRem}g left"
        }

        // Discipline
        val foodByDay7 = foodLogs.filter { it.localDate in last7 }.groupBy { it.localDate }
        val logs7Habits = habitLogs.filter { it.localDate in last7 }
        val habitRate = if (logs7Habits.isEmpty()) 0.0 else logs7Habits.count { it.isCompleted }.toDouble() / logs7Habits.size
        val discipline = FitnessCalculators.weeklyDisciplineScore(
            sessionsThisWeek = sessions.count { it.isCompleted && it.localDate in last7 },
            targetSessions = goals.weeklyLiftingDaysTarget,
            proteinFloorDays = foodByDay7.count { (_, l) -> l.sumOf { it.proteinG } >= goals.proteinMinG },
            loggedNutritionDays = foodByDay7.size,
            sleepGoodDays = sleepLogs.filter { it.localDate in last7 }.groupBy { it.localDate }
                .count { (_, l) -> l.maxOf { it.durationHours } >= 7.0 },
            stepsGoodDays = stepLogs.count { it.localDate in last7 && it.steps >= (goals.stepsTarget * 0.8).toInt() },
            habitCompletionRate = habitRate
        )
        val missionsDone = activeMissions.count { it.isCompleted }
        val missionsAndHabits = "Missions $missionsDone/${activeMissions.size} · Habits ${(habitRate * 100).roundToInt()}%"

        // Body progress (privacy-aware)
        val datedWeights = measurements.mapNotNull { m -> m.weightKg?.let { m.localDate to it } }
        val latestW = datedWeights.firstOrNull()?.second
        val avg7W = FitnessCalculators.rollingAverageWeight(datedWeights, 7)
        val parsedMilestones = goals.milestoneWeightsCsv.split(",").mapNotNull { it.trim().toDoubleOrNull() }.sortedDescending()
        val nextWeightMs = if (latestW != null) parsedMilestones.firstOrNull { it < latestW } ?: goals.targetWeightKg else goals.targetWeightKg
        val bodyPct = if (latestW != null && goals.baselineWeightKg != null && goals.baselineWeightKg > goals.targetWeightKg) {
            (((goals.baselineWeightKg - latestW) / (goals.baselineWeightKg - goals.targetWeightKg)) * 100.0)
                .roundToInt().coerceIn(0, 100)
        } else 0

        val bodyWeightLine = when {
            settings.widgetPrivacyHideWeight -> "Hidden (Privacy ON)"
            latestW != null -> "${"%.1f".format(latestW)} kg"
            else -> "No weight logged"
        }
        val bodyTrendLine = when {
            settings.widgetPrivacyHideWeight -> "Private"
            avg7W != null -> "7d avg ${"%.1f".format(avg7W)} kg"
            else -> "7d avg --"
        }
        val bodyMilestoneLine = when {
            settings.widgetPrivacyHideWeight -> "Tap to open Body Progress"
            latestW != null -> {
                val rem = max(0.0, latestW - nextWeightMs)
                "Next milestone ${"%.1f".format(nextWeightMs)} kg · ${"%.1f".format(rem)} kg to go"
            }
            else -> "Log morning fasted weight to track 7d trend"
        }

        // Hydration
        val waterMl = waterLogs.filter { it.localDate == today }.sumOf { it.amountMl }
        val waterTarget = max(500, goals.waterTargetMl)
        val waterPct = min(100, (waterMl * 100) / waterTarget)

        val latestAch = achievements.filter { it.isUnlocked }.maxByOrNull { it.unlockedDate }?.title
            ?: "Unlock First Workout trophy"
        val nextRankText = if (rankState.nextRank != null) {
            "${rankState.xpNeededForNext} XP to ${rankState.nextRank.name}"
        } else {
            "Max Rank Achieved · Living Legacy"
        }

        // Cult Companion Metrics (privacy-aware for financial value)
        val cultMetrics = CultCommandEngine.computeMembershipMetrics(cultMembership, gymAttendance, today)
        val cultAnalytics = CultCommandEngine.computeAttendanceAnalytics(
            attendance = gymAttendance,
            recoveryLogs = recoveryLogs,
            plannedWeeklyVisits = cultMembership?.plannedWeeklyVisits ?: goals.weeklyLiftingDaysTarget,
            todayIso = today
        )
        val cultMilestonePct = if (cultAnalytics.nextMilestoneVisits > 0) {
            min(100, ((cultAnalytics.totalVisits * 100f) / cultAnalytics.nextMilestoneVisits).roundToInt())
        } else 0
        val hideCultValue = settings.widgetPrivacyHideCultValue || settings.widgetPrivacyHideFinance
        val cultTypeLabel = cultMembership?.membershipType?.takeIf { it.isNotBlank() }?.uppercase() ?: "CULT MEMBERSHIP"
        val cultDaysLine = when (cultMetrics.status) {
            CultCommandEngine.MembershipStatus.NOT_CONFIGURED -> "Tap to configure membership"
            CultCommandEngine.MembershipStatus.EXPIRED -> "Expired ${kotlin.math.abs(cultMetrics.remainingDays)}d ago"
            CultCommandEngine.MembershipStatus.UPCOMING -> "Starts on ${DateUtils.shortDate(cultMetrics.startDate)}"
            else -> "${cultMetrics.remainingDays} days remaining"
        }
        val cultExpiryLine = if (cultMetrics.effectiveExpiryDate.isNotBlank()) {
            "Expiry: ${DateUtils.friendlyDate(cultMetrics.effectiveExpiryDate)}"
        } else "Expiry: Not set"
        val cultRenewalLine = when {
            cultMetrics.triggeredReminderMilestone != null -> "Renewal alert: <= ${cultMetrics.triggeredReminderMilestone}d left"
            cultMetrics.nextReminderMilestone != null -> "Next alert at ${cultMetrics.nextReminderMilestone}d left"
            else -> "Reminders: ${cultMembership?.renewalRemindersCsv ?: "60,30,15,7,1"}d"
        }
        val cultCostLine = when {
            hideCultValue -> "Cost/visit hidden (Privacy ON)"
            cultMetrics.actualCostPerVisitInr != null -> "₹${cultMetrics.actualCostPerVisitInr.roundToInt()} / visit (actual)"
            cultMetrics.projectedCostPerVisitInr != null -> "₹${cultMetrics.projectedCostPerVisitInr.roundToInt()} / visit (proj)"
            else -> "Enter price & visits to compute"
        }
        val cultPlannedLine = when {
            hideCultValue -> "Financial value hidden"
            cultMetrics.isConfigured -> "Pace: ${cultMetrics.membershipPeriodVisits} / ${cultMetrics.plannedTotalVisits} planned (${cultMetrics.attendanceVsPlanPct}%)"
            else -> "Configure plan in Cult Command"
        }

        return BeastWidgetSnapshot(
            transformationDay = dayNum,
            phaseLabel = phase,
            rankName = rankState.currentRank.name,
            rankLevel = rankState.currentRank.level,
            totalXp = totalXp,
            rankProgressPct = (rankState.progressFraction * 100f).roundToInt(),
            nextRankLine = nextRankText,
            latestAchievementTitle = latestAch,
            nextMilestoneLine = "Next: ${nextMilestone?.title ?: "Living Legacy"} (${nextMilestone?.timeframeLabel ?: "Active"})",
            milestoneProgressPct = milestonePct,
            motivationTitle = motivation.title,
            motivationMessage = motivation.message,
            primaryMissionTitle = "Primary: $nextPrimary",
            todayWorkoutTitle = todayTemplate?.title ?: "Greek God Session",
            todayWorkoutMuscles = todayTemplate?.subtitle ?: "Balanced Greek God Hypertrophy",
            todayWorkoutDuration = workoutDuration,
            todayWorkoutStatus = workoutStatus,
            todayWorkoutCta = workoutCta,
            kcalLine = kcalLine,
            kcalProgressPct = if (settings.widgetPrivacyHideNutrition) 0 else kcalPct,
            proteinLine = proteinLine,
            proteinProgressPct = if (settings.widgetPrivacyHideNutrition) 0 else protPct,
            disciplineScore = discipline,
            streakDays = streak,
            missionsAndHabitsLine = missionsAndHabits,
            bodyWeightLine = bodyWeightLine,
            bodyTrendLine = bodyTrendLine,
            bodyMilestoneLine = bodyMilestoneLine,
            bodyProgressPct = if (settings.widgetPrivacyHideWeight) 0 else bodyPct,
            waterMl = waterMl,
            waterTargetMl = waterTarget,
            waterProgressPct = waterPct,
            cultWeeklyVisits = cultAnalytics.weeklyVisits,
            cultMonthlyVisits = cultAnalytics.monthlyVisits,
            cultTotalVisits = cultAnalytics.totalVisits,
            cultNextMilestoneLine = "Next milestone: ${cultAnalytics.nextMilestoneVisits} visits (${cultAnalytics.visitsToNextMilestone} to go)",
            cultMilestoneProgressPct = cultMilestonePct,
            cultMembershipTypeLabel = cultTypeLabel,
            cultMembershipStatusLabel = cultMetrics.status.label.uppercase(),
            cultDaysRemainingLine = cultDaysLine,
            cultExpiryLine = cultExpiryLine,
            cultRenewalNoteLine = cultRenewalLine,
            cultPreferredGymLabel = cultMembership?.preferredGymName?.ifBlank { "Cult Gym" } ?: "Cult Gym",
            cultValueVisitsLine = "${cultMetrics.membershipPeriodVisits} visits",
            cultCostPerVisitLine = cultCostLine,
            cultPlannedVsActualLine = cultPlannedLine,
            cultValueProgressPct = if (hideCultValue) 0 else cultMetrics.attendanceVsPlanPct.coerceIn(0, 100)
        )
    }
}
