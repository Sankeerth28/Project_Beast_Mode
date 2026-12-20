package com.example.widgets

import android.content.Context
import com.example.core.AscensionEngine
import com.example.core.CultCommandEngine
import com.example.core.DateUtils
import com.example.core.ExerciseTrackingType
import com.example.core.ExerciseTrackingTypes
import com.example.core.FitnessCalculators
import com.example.core.PersonalizationEngine
import com.example.core.TargetSummarySpec
import com.example.data.db.*
import kotlin.math.abs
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
    val cultValueProgressPct: Int = 0,
    // Phase 6 Interactive Widget System 2.0 fields (zero sensitive reproductive data)
    val hasActiveWorkout: Boolean = false,
    val activeExerciseName: String = "",
    val activeSetMetaLine: String = "",
    val activeWeightRepsDisplay: String = "",
    val activeWorkoutPaused: Boolean = false,
    val nutritionMacroSummary: String = "C 0g · F 0g · Fibre 0g",
    val nutritionHiddenOrSafe: Boolean = false,
    val bodyHiddenOrSafe: Boolean = false,
    val hydrationBottleMl: Int = 750,
    val nextManualHabitKey: String = "homemade_meals",
    val nextManualHabitLabel: String = "✓ CHECK NEXT HABIT",
    val nextSupplementName: String = "No active supplements",
    val supplementsRemainingLine: String = "0 left",
    val supplementsSubLine: String = "User-configured active stack only",
    val latestSleepLine: String = "Sleep: -- h logged",
    val recoverySubLine: String = "Tap to log sleep, soreness or rest day",
    val recoveryBadge: String = "READY",
    val commandCentreStatus: String = "Less Logging. More Living.",
    val widgetQuickActionsEnabled: Boolean = true,
    val showDiscreetWellnessShortcut: Boolean = false,
    // Phase 5.8F Train Command Widget fields (static thumbnail only; ZERO private injury details)
    val activeLifecyclePhase: String = "MAIN",
    val activeExerciseId: String = "",
    val activeExerciseThumbResId: Int? = null,
    val guardianWidgetStatus: String = "Ready",
    // Phase 7 Ascension RPG widget summary (lightweight read-only text; zero Filament, zero sensitive tables)
    val activeRpgQuestLine: String = "",
    // Phase 6.3 Tracking-type-aware Train Command Widget controls
    val activeControlPrimaryMinusLabel: String = "-Wt",
    val activeControlPrimaryPlusLabel: String = "+Wt",
    val activeControlSecondaryMinusLabel: String = "-R",
    val activeControlSecondaryPlusLabel: String = "+R",
    val activeShowSecondaryControls: Boolean = true
)

object BeastWidgetSnapshotLoader {

    suspend fun load(context: Context): BeastWidgetSnapshot {
        val dao = BeastDatabase.getInstance(context).dao()
        val widgetCfg = com.example.data.logging.WidgetPreferencesStore.loadConfig(context)
        val activeOrder = com.example.data.logging.WidgetPreferencesStore.getActiveExerciseOrder(context)
        val lastFeedback = com.example.data.logging.WidgetPreferencesStore.getLastFeedback(context)
        val lifecyclePhase = com.example.data.logging.WidgetPreferencesStore.getActiveLifecyclePhase(context)
        val lifecycleExId = com.example.data.logging.WidgetPreferencesStore.getActiveLifecycleExerciseId(context)
        return loadFromDao(dao, widgetCfg, activeOrder, lastFeedback, lifecyclePhase, lifecycleExId)
    }

    suspend fun loadFromDao(
        dao: BeastDao,
        widgetCfg: com.example.data.logging.WidgetPreferencesStore.WidgetConfig = com.example.data.logging.WidgetPreferencesStore.WidgetConfig(),
        preferredActiveExerciseOrder: Int = -1,
        lastFeedback: String = "",
        activeLifecyclePhase: String = "MAIN",
        preferredLifecycleExerciseId: String = ""
    ): BeastWidgetSnapshot {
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
        val personalization = dao.getPersonalizationProfileOnce()
        // Privacy invariant: NEVER read menstrual_cycles, wellness_symptom_logs, or womens_wellness_preferences in widgets.
        val safetyFlagsSet = PersonalizationEngine.parseCsvSet(personalization?.safetyFlagsCsv.orEmpty())
        val effectiveAge = personalization?.dateOfBirthIso?.let { PersonalizationEngine.computeAgeFromDob(it, today) } ?: profile.age
        val safety = PersonalizationEngine.evaluateSafetyGuardrails(effectiveAge, safetyFlagsSet)
        val edSafetyActive = PersonalizationEngine.FLAG_ED_SUPPORT in safetyFlagsSet
        val nutritionSafeMode = edSafetyActive || safety.isUnder18
        val clearanceBlocked = goals.activeProgramId == "clinician_clearance_required" ||
            PersonalizationEngine.FLAG_PREGNANCY in safetyFlagsSet ||
            PersonalizationEngine.FLAG_POSTPARTUM in safetyFlagsSet ||
            PersonalizationEngine.FLAG_MEDICAL_SUPERVISION in safetyFlagsSet

        val dayNum = DateUtils.transformationDayNumber(profile.transformationStartDate)
        val totalXp = xpTx.sumOf { it.xpAmount }
        val rankState = AscensionEngine.computeCharacterRank(totalXp, settings.customRankThresholdsCsv)
        val appearanceStyle = AscensionEngine.resolveAppearanceStyle(personalization)
        val phase = AscensionEngine.transformationPhase(dayNum, appearanceStyle)
        val currentRankLabel = AscensionEngine.rankDisplayName(rankState.currentRank.index, appearanceStyle)
        val nextRankLabel = rankState.nextRank?.let { AscensionEngine.rankDisplayName(it.index, appearanceStyle) }
        val maxRankLabel = AscensionEngine.rankDisplayName(9, appearanceStyle)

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
            goals = goals, overrides = overrides, personalization = personalization, profile = profile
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
            clearanceBlocked -> "CLINICIAN CLEARANCE MODE"
            activeDraft != null -> "IN PROGRESS · ${activeDraft.mode}"
            completedTodayWorkout -> "COMPLETED TODAY"
            todayTemplate?.isRestDay == true -> "RECOVERY DAY"
            todayTemplate?.isOptionalCardio == true -> "OPTIONAL CARDIO"
            else -> "TODAY'S WORKOUT"
        }
        val workoutCta = when {
            clearanceBlocked -> "OPEN SAFETY GUIDANCE"
            activeDraft != null -> "RESUME ACTIVE WORKOUT"
            completedTodayWorkout -> "VIEW LOGGED WORKOUT"
            todayTemplate?.isRestDay == true -> "OPEN RECOVERY & PREP"
            else -> "START WORKOUT"
        }
        val workoutDuration = when {
            clearanceBlocked -> "Gentle / Cleared"
            activeDraft != null -> {
                val now = System.currentTimeMillis()
                val currentPauseMs = activeDraft.pausedAtMs?.let { max(0L, now - it) } ?: 0L
                val activeMs = max(0L, now - activeDraft.startedAtMs - activeDraft.totalPausedMs - currentPauseMs)
                val activeMin = (activeMs / 60_000L).toInt()
                if (activeDraft.pausedAtMs != null) "Paused · ${activeMin}m" else "Active ${activeMin}m"
            }
            todayTemplate?.isRestDay == true -> "Rest & Prep"
            todayTemplate?.isOptionalCardio == true -> "15–30 min"
            goals.preferredWorkoutMode == "SURVIVAL" -> "~15–20 min"
            goals.preferredWorkoutMode == "BUSY" -> "~30–35 min"
            else -> "~45–60 min"
        }

        // Nutrition (privacy-aware & clinical-safety-aware)
        val todayFood = foodLogs.filter { it.localDate == today }
        val todayKcal = todayFood.sumOf { it.kcal }.roundToInt()
        val todayProtein = todayFood.sumOf { it.proteinG }.roundToInt()
        val kcalRem = max(0, goals.dailyCalories - todayKcal)
        val protRem = max(0, goals.proteinTargetG - todayProtein)
        val kcalPct = if (goals.dailyCalories > 0) min(100, (todayKcal * 100) / goals.dailyCalories) else 0
        val protPct = if (goals.proteinTargetG > 0) min(100, (todayProtein * 100) / goals.proteinTargetG) else 0
        val kcalLine = when {
            settings.widgetPrivacyHideNutrition -> "Calories hidden (Privacy ON)"
            edSafetyActive -> "Flexible mindful nourishment (Safety Mode)"
            safety.blocksAutoCaloriePrescription || safety.isUnder18 -> "$todayKcal kcal logged (Safety Mode)"
            else -> "$todayKcal / ${goals.dailyCalories} kcal · $kcalRem left"
        }
        val proteinLine = when {
            settings.widgetPrivacyHideNutrition -> "Protein hidden (Privacy ON)"
            edSafetyActive -> "Balanced meals focus (Safety Mode)"
            else -> "Protein $todayProtein / ${goals.proteinTargetG}g · ${protRem}g left"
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
        val activeRpgQuest = dao.getRpgQuestsOnce().firstOrNull { it.status == "ACTIVE" }
        val activeRpgQuestText = activeRpgQuest?.let { "Quest: ${it.title} (+${it.rewardXp} XP)" }.orEmpty()
        val missionsAndHabits = buildString {
            append("Missions $missionsDone/${activeMissions.size} · Habits ${(habitRate * 100).roundToInt()}%")
            if (activeRpgQuest != null) append(" · ⚔ ${activeRpgQuest.title}")
        }

        // Body progress (privacy-aware, supports fat-loss, muscle-gain, and maintenance/recomp goals)
        val datedWeights = measurements.mapNotNull { m -> m.weightKg?.let { m.localDate to it } }
        val latestW = datedWeights.firstOrNull()?.second
        val avg7W = FitnessCalculators.rollingAverageWeight(datedWeights, 7)
        val baselineW = goals.baselineWeightKg
        val targetW = goals.targetWeightKg
        val rawMilestones = goals.milestoneWeightsCsv.split(",").mapNotNull { it.trim().toDoubleOrNull() }
        val isGainGoal = (baselineW != null && targetW > baselineW + 0.5) ||
            (baselineW == null && latestW != null && targetW > latestW + 0.5)
        val isLossGoal = (baselineW != null && targetW < baselineW - 0.5) ||
            (baselineW == null && latestW != null && targetW < latestW - 0.5)

        val nextWeightMs = when {
            latestW == null -> targetW
            isGainGoal -> rawMilestones.sorted().firstOrNull { it > latestW + 0.05 } ?: targetW
            isLossGoal -> rawMilestones.sortedDescending().firstOrNull { it < latestW - 0.05 } ?: targetW
            else -> targetW
        }
        val bodyPct = when {
            latestW == null || baselineW == null -> 0
            isLossGoal && baselineW > targetW ->
                (((baselineW - latestW) / (baselineW - targetW)) * 100.0).roundToInt().coerceIn(0, 100)
            isGainGoal && targetW > baselineW ->
                (((latestW - baselineW) / (targetW - baselineW)) * 100.0).roundToInt().coerceIn(0, 100)
            else -> {
                // Maintenance / recomposition: proximity within ±2.5 kg band of target weight
                val drift = abs(latestW - targetW)
                ((1.0 - (drift / 2.5)).coerceIn(0.0, 1.0) * 100.0).roundToInt()
            }
        }

        val bodyWeightLine = when {
            settings.widgetPrivacyHideWeight -> "Hidden (Privacy ON)"
            edSafetyActive -> "Scale focus paused (Safety Mode)"
            latestW != null -> "${"%.1f".format(latestW)} kg"
            else -> "No weight logged"
        }
        val bodyTrendLine = when {
            settings.widgetPrivacyHideWeight -> "Private"
            edSafetyActive -> "Strength & wellbeing focus"
            avg7W != null -> "7d avg ${"%.1f".format(avg7W)} kg"
            else -> "7d avg --"
        }
        val bodyMilestoneLine = when {
            settings.widgetPrivacyHideWeight -> "Tap to open Body Progress"
            safety.blocksAutoCaloriePrescription -> "Wellness focus (Clinical Safety Mode active)"
            latestW != null && isGainGoal -> {
                val rem = max(0.0, nextWeightMs - latestW)
                if (rem <= 0.05) "Target ${"%.1f".format(targetW)} kg reached"
                else "Next milestone ${"%.1f".format(nextWeightMs)} kg · +${"%.1f".format(rem)} kg to go"
            }
            latestW != null && isLossGoal -> {
                val rem = max(0.0, latestW - nextWeightMs)
                if (rem <= 0.05) "Target ${"%.1f".format(targetW)} kg reached"
                else "Next milestone ${"%.1f".format(nextWeightMs)} kg · ${"%.1f".format(rem)} kg to go"
            }
            latestW != null -> {
                val diff = latestW - targetW
                if (abs(diff) <= 0.5) "Maintenance zone (${"%.1f".format(targetW)} kg)"
                else "Target ${"%.1f".format(targetW)} kg (${if (diff > 0) "+${"%.1f".format(diff)}" else "${"%.1f".format(diff)}"} kg)"
            }
            else -> "Log morning fasted weight to track 7d trend"
        }

        // Hydration
        val waterMl = waterLogs.filter { it.localDate == today }.sumOf { it.amountMl }
        val waterTarget = max(500, goals.waterTargetMl)
        val waterPct = min(100, (waterMl * 100) / waterTarget)

        val latestAch = achievements.filter { it.isUnlocked }.maxByOrNull { it.unlockedDate }?.title
            ?: "Unlock First Workout trophy"
        val nextRankText = if (nextRankLabel != null) {
            "${rankState.xpNeededForNext} XP to $nextRankLabel"
        } else {
            "Max Rank Achieved · $maxRankLabel"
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

        // Phase 6 / 6.1 / 6.3 Interactive Widget 2.0 derived state (tracking-type-aware)
        val exercisesById = dao.getExercisesOnce().associateBy { it.id }
        val draftSets = if (activeDraft != null) dao.getSetsForSessionOnce(activeDraft.id) else emptyList()
        val focusedSet = if (draftSets.isNotEmpty()) {
            (if (preferredActiveExerciseOrder >= 0) {
                draftSets.firstOrNull { it.exerciseOrder == preferredActiveExerciseOrder && !it.isCompleted }
            } else null) ?: draftSets.firstOrNull { !it.isCompleted }
        } else null
        val focusedExercise = focusedSet?.let { exercisesById[it.exerciseId] }
        val focusedType = focusedSet?.let { ExerciseTrackingTypes.resolveForSet(it, focusedExercise) }
        val focusedDesc = focusedType?.let { ExerciseTrackingTypes.descriptorFor(it) }
        val activeTotalForEx = if (focusedSet != null) draftSets.count { it.exerciseOrder == focusedSet.exerciseOrder } else 0
        val activeRestRemSec = activeDraft?.restTimerEndAtMs?.let { ((it - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L) } ?: 0L
        val lastPerfSet = if (focusedSet != null) {
            dao.getAllSetsOnce()
                .filter { it.exerciseId == focusedSet.exerciseId && it.isCompleted && !it.isWarmup && com.example.core.ExerciseTrackingTypes.hasLoggedEffort(it) && it.id != focusedSet.id }
                .maxByOrNull { it.timestamp }
        } else null
        val lastPerfText = lastPerfSet?.let { prev ->
            formatSetSummary(prev, widgetCfg.weightUnit, exercisesById[prev.exerciseId])
        }
        val activeSetMeta = if (focusedSet != null && focusedType != null) {
            val targetStr = ExerciseTrackingTypes.formatTarget(
                TargetSummarySpec(
                    trackingType = focusedType,
                    targetRepMin = focusedSet.targetRepMin,
                    targetRepMax = focusedSet.targetRepMax,
                    targetDurationSec = focusedSet.targetDurationSec ?: focusedExercise?.defaultDurationSec,
                    isUnilateral = focusedExercise?.isUnilateral == true
                )
            )
            buildString {
                append("Set ${focusedSet.setNumber}/$activeTotalForEx")
                if (lastPerfText != null) append(" · Last $lastPerfText")
                else append(" · Target $targetStr")
                if (activeRestRemSec > 0L) append(" · Rest ${activeRestRemSec}s")
            }
        } else ""
        val activeWeightReps = if (focusedSet != null) {
            formatSetSummary(focusedSet, widgetCfg.weightUnit, focusedExercise)
        } else ""
        val (pMinus, pPlus, sMinus, sPlus, showSec) = when (focusedType) {
            ExerciseTrackingType.ISOMETRIC_HOLD,
            ExerciseTrackingType.UNILATERAL_TIMED,
            ExerciseTrackingType.STATIC_STRETCH,
            ExerciseTrackingType.BREATHING_RECOVERY -> ControlLabels("-5s", "+5s", "-R", "+R", false)
            ExerciseTrackingType.CARDIO_DURATION_DISTANCE -> ControlLabels("-30s", "+30s", "-50m", "+50m", true)
            ExerciseTrackingType.LOADED_CARRY -> ControlLabels("-Wt", "+Wt", "-50m", "+50m", true)
            ExerciseTrackingType.RESISTANCE_BAND -> ControlLabels("-Band", "+Band", "-R", "+R", true)
            ExerciseTrackingType.BODYWEIGHT_REPS -> ControlLabels("-Add", "+Add", "-R", "+R", true)
            else -> ControlLabels("-Wt", "+Wt", "-R", "+R", true)
        }

        val todayCarbs = todayFood.sumOf { it.carbsG }.roundToInt()
        val todayFat = todayFood.sumOf { it.fatG }.roundToInt()
        val todayFibre = todayFood.sumOf { it.fibreG }.roundToInt()
        val nutritionHidden = settings.widgetPrivacyHideNutrition || nutritionSafeMode
        val macroSummary = if (nutritionHidden) "Macros hidden" else "C ${todayCarbs}g · F ${todayFat}g · Fibre ${todayFibre}g"

        // Next unchecked manual habit
        val manualHabitCandidates = listOf(
            "homemade_meals" to "Homemade Meals",
            "meal_prep" to "Next-Day Meal Prep",
            "gym_clothes" to "Gym Clothes Ready",
            "budget_discipline" to "Budget Discipline"
        )
        val todayHabitDone = habitLogs.filter { it.localDate == today && it.isCompleted }.map { it.habitKey }.toSet()
        val nextManual = manualHabitCandidates.firstOrNull { it.first !in todayHabitDone }
        val nextManualKey = nextManual?.first ?: "homemade_meals"
        val nextManualLabel = if (nextManual != null) "✓ CHECK: ${nextManual.second.uppercase()}" else "✓ MANUAL HABITS COMPLETE"

        // Supplements status (user-configured active stack only)
        val activeSupps = supplements.filter { it.isActive }
        val takenTodayIds = suppLogs.filter { it.localDate == today && it.taken }.map { it.supplementId }.toSet()
        val pendingSupps = activeSupps.filter { it.id !in takenTodayIds }
        val nextSuppName = when {
            activeSupps.isEmpty() -> "No active supplements configured"
            pendingSupps.isEmpty() -> "All ${activeSupps.size} taken today ✓"
            else -> pendingSupps.first().name
        }
        val suppRemLine = "${pendingSupps.size} / ${activeSupps.size} left"
        val suppSubLine = pendingSupps.firstOrNull()?.let { "${it.doseText} · ${it.remainingServings} servings left" }
            ?: "Configure optional supplements in app"

        // Sleep & Recovery status
        val latestSleepToday = sleepLogs.firstOrNull { it.localDate == today } ?: sleepLogs.firstOrNull()
        val todayRec = recoveryLogs.firstOrNull { it.localDate == today }
        val sleepLine = if (latestSleepToday != null) {
            "Sleep: ${"%.1f".format(latestSleepToday.durationHours)}h (${latestSleepToday.localDate})"
        } else {
            "Sleep: Not logged yet"
        }
        val recBadge = when {
            todayRec?.isPlannedOrMedicalRest == true -> "REST DAY"
            todayRec != null -> "E${todayRec.energyRating}/5"
            else -> "CHECK-IN"
        }
        val recSub = if (todayRec != null) {
            "Soreness ${todayRec.sorenessRating}/5 · Stress ${todayRec.stressRating}/5 · Energy ${todayRec.energyRating}/5"
        } else {
            "1-tap sleep log, soreness check-in, or rest day"
        }

        val cmdStatus = lastFeedback.ifBlank {
            if (activeDraft != null) "Active: ${focusedSet?.exerciseName ?: activeDraft.templateTitle}"
            else "$todayKcal kcal · ${waterMl} ml · Day $dayNum"
        }

        val resolvedActiveExId = preferredLifecycleExerciseId.ifBlank { focusedSet?.exerciseId.orEmpty() }
        val resolvedThumbResId = if (resolvedActiveExId.isNotBlank()) {
            com.example.ui.three_d.Exercise3DAssetManifest.thumbnailResIdFor(resolvedActiveExId)
        } else null
        // Privacy-safe Guardian status ONLY — NEVER read or expose discomfort region names/notes
        val latestReadiness = dao.getLatestReadinessForDate(today)
        val guardianStateEnum = latestReadiness?.guardianDecisionState?.let { raw ->
            com.example.core.BeastGuardianSafetyEngine.GuardianDecisionState.entries.firstOrNull { it.name == raw }
        } ?: com.example.core.BeastGuardianSafetyEngine.GuardianDecisionState.NO_REPORTED_CONCERN
        val sanitizedGuardian = com.example.core.BeastGuardianSafetyEngine.sanitizeForWidgetOrNotification(guardianStateEnum)

        return BeastWidgetSnapshot(
            transformationDay = dayNum,
            phaseLabel = phase,
            rankName = currentRankLabel,
            rankLevel = rankState.currentRank.level,
            totalXp = totalXp,
            rankProgressPct = (rankState.progressFraction * 100f).roundToInt(),
            nextRankLine = nextRankText,
            latestAchievementTitle = latestAch,
            nextMilestoneLine = "Next: ${nextMilestone?.title ?: maxRankLabel} (${nextMilestone?.timeframeLabel ?: "Active"})",
            milestoneProgressPct = milestonePct,
            motivationTitle = motivation.title,
            motivationMessage = motivation.message,
            primaryMissionTitle = "Primary: $nextPrimary",
            todayWorkoutTitle = if (activeDraft != null && focusedSet != null) focusedSet.exerciseName else (todayTemplate?.title ?: "Today's Training Session"),
            todayWorkoutMuscles = if (activeDraft != null) "${activeDraft.templateTitle} · ${draftSets.count { it.isCompleted }}/${draftSets.size} sets" else (todayTemplate?.subtitle ?: "Personalized Strength & Hypertrophy"),
            todayWorkoutDuration = workoutDuration,
            todayWorkoutStatus = workoutStatus,
            todayWorkoutCta = workoutCta,
            kcalLine = kcalLine,
            kcalProgressPct = if (settings.widgetPrivacyHideNutrition || edSafetyActive) 0 else kcalPct,
            proteinLine = proteinLine,
            proteinProgressPct = if (settings.widgetPrivacyHideNutrition || edSafetyActive) 0 else protPct,
            disciplineScore = discipline,
            streakDays = streak,
            missionsAndHabitsLine = missionsAndHabits,
            bodyWeightLine = bodyWeightLine,
            bodyTrendLine = bodyTrendLine,
            bodyMilestoneLine = bodyMilestoneLine,
            bodyProgressPct = if (settings.widgetPrivacyHideWeight || safety.blocksAutoCaloriePrescription) 0 else bodyPct,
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
            cultValueProgressPct = if (hideCultValue) 0 else cultMetrics.attendanceVsPlanPct.coerceIn(0, 100),
            hasActiveWorkout = activeDraft != null && focusedSet != null,
            activeExerciseName = focusedSet?.exerciseName.orEmpty(),
            activeSetMetaLine = activeSetMeta,
            activeWeightRepsDisplay = activeWeightReps,
            activeWorkoutPaused = activeDraft?.pausedAtMs != null,
            nutritionMacroSummary = macroSummary,
            nutritionHiddenOrSafe = nutritionHidden,
            bodyHiddenOrSafe = settings.widgetPrivacyHideWeight || edSafetyActive || safety.isUnder18,
            hydrationBottleMl = widgetCfg.bottleSizeMl,
            nextManualHabitKey = nextManualKey,
            nextManualHabitLabel = nextManualLabel,
            nextSupplementName = nextSuppName,
            supplementsRemainingLine = suppRemLine,
            supplementsSubLine = suppSubLine,
            latestSleepLine = sleepLine,
            recoverySubLine = recSub,
            recoveryBadge = recBadge,
            commandCentreStatus = cmdStatus,
            widgetQuickActionsEnabled = widgetCfg.widgetQuickActionsEnabled,
            showDiscreetWellnessShortcut = widgetCfg.showDiscreetWellnessShortcut,
            activeLifecyclePhase = activeLifecyclePhase.uppercase(),
            activeExerciseId = resolvedActiveExId,
            activeExerciseThumbResId = resolvedThumbResId,
            guardianWidgetStatus = sanitizedGuardian,
            activeRpgQuestLine = activeRpgQuestText,
            activeControlPrimaryMinusLabel = pMinus,
            activeControlPrimaryPlusLabel = pPlus,
            activeControlSecondaryMinusLabel = sMinus,
            activeControlSecondaryPlusLabel = sPlus,
            activeShowSecondaryControls = showSec
        )
    }

    private data class ControlLabels(
        val pMinus: String,
        val pPlus: String,
        val sMinus: String,
        val sPlus: String,
        val showSecondary: Boolean
    )

    internal fun formatSetSummary(set: WorkoutSetEntity, unit: String, exercise: ExerciseEntity? = null): String {
        return ExerciseTrackingTypes.formatLoggedSet(set = set, weightUnit = unit, exercise = exercise)
    }

    internal fun formatLoadReps(loadType: String, weightKg: Double, reps: Int, unit: String): String {
        val typeUpper = loadType.uppercase()
        return when {
            typeUpper == "TIMED" || typeUpper == "ISOMETRIC" -> "${reps}s hold"
            typeUpper == "DISTANCE" -> "${reps}m"
            typeUpper == "BODYWEIGHT" -> {
                if (weightKg <= 0.0) "BW × $reps"
                else if (unit == "LB") "BW+${(weightKg * 2.20462 * 10.0).roundToInt() / 10.0}lb × $reps"
                else "BW+${weightKg}kg × $reps"
            }
            unit == "LB" -> {
                val lb = (weightKg * 2.20462 * 10.0).roundToInt() / 10.0
                "${lb}lb × $reps"
            }
            else -> "${weightKg}kg × $reps"
        }
    }
}
