package com.example.data

import androidx.room.withTransaction
import com.example.core.BeastCalculations
import com.example.core.BodySide
import com.example.core.CultCommandEngine
import com.example.core.DateUtils
import com.example.core.ExerciseTrackingTypes
import com.example.core.ExerciseTimerEngine
import com.example.core.PrMetricKind
import com.example.data.db.*
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class TemplateExerciseSpec(
    val exerciseId: String,
    val sets: Int,
    val repMin: Int,
    val repMax: Int,
    val restSec: Int,
    val priority: Int = 2,
    val trackingType: String? = null,
    val targetDurationSec: Int? = null,
    val targetDistanceMeters: Double? = null
)

class BeastRepository(
    val dao: BeastDao,
    val db: BeastDatabase? = null
) {

    suspend fun <T> runInTransaction(block: suspend () -> T): T {
        return if (db != null) db.withTransaction { block() } else block()
    }

    // Reactive Streams
    val profile: Flow<UserProfileEntity?> = dao.observeProfile()
    val goals: Flow<FitnessGoalsEntity?> = dao.observeGoals()
    val settings: Flow<AppSettingsEntity?> = dao.observeSettings()
    val measurements: Flow<List<BodyMeasurementEntity>> = dao.observeMeasurements()
    val inBodyReports: Flow<List<InBodyReportEntity>> = dao.observeInBodyReports()
    val progressPhotos: Flow<List<ProgressPhotoEntity>> = dao.observeProgressPhotos()
    val exercises: Flow<List<ExerciseEntity>> = dao.observeExercises()
    val programs: Flow<List<WorkoutProgramEntity>> = dao.observePrograms()
    val templates: Flow<List<WorkoutTemplateEntity>> = dao.observeTemplates()
    val sessions: Flow<List<WorkoutSessionEntity>> = dao.observeSessions()
    val activeDraftSession: Flow<WorkoutSessionEntity?> = dao.observeActiveDraftSession()
    val allSets: Flow<List<WorkoutSetEntity>> = dao.observeAllSets()
    val personalRecords: Flow<List<PersonalRecordEntity>> = dao.observePersonalRecords()
    val cardioSessions: Flow<List<CardioSessionEntity>> = dao.observeCardioSessions()
    val foods: Flow<List<FoodItemEntity>> = dao.observeFoods()
    val foodLogs: Flow<List<FoodLogEntity>> = dao.observeFoodLogs()
    val mealTemplates: Flow<List<MealTemplateEntity>> = dao.observeMealTemplates()
    val waterLogs: Flow<List<WaterLogEntity>> = dao.observeWaterLogs()
    val sleepLogs: Flow<List<SleepLogEntity>> = dao.observeSleepLogs()
    val stepLogs: Flow<List<StepLogEntity>> = dao.observeStepLogs()
    val recoveryLogs: Flow<List<RecoveryLogEntity>> = dao.observeRecoveryLogs()
    val habitDefinitions: Flow<List<HabitDefinitionEntity>> = dao.observeHabitDefinitions()
    val habitLogs: Flow<List<HabitLogEntity>> = dao.observeHabitLogs()
    val expenses: Flow<List<ExpenseEntity>> = dao.observeExpenses()
    val budgets: Flow<List<BudgetEntity>> = dao.observeBudgets()
    val groceryItems: Flow<List<GroceryItemEntity>> = dao.observeGroceryItems()
    val kitchenAppliances: Flow<List<KitchenApplianceEntity>> = dao.observeKitchenAppliances()
    val supplements: Flow<List<SupplementEntity>> = dao.observeSupplements()
    val supplementLogs: Flow<List<SupplementLogEntity>> = dao.observeSupplementLogs()
    val challenges: Flow<List<ChallengeEntity>> = dao.observeChallenges()
    val achievements: Flow<List<AchievementEntity>> = dao.observeAchievements()
    val xpTransactions: Flow<List<XpTransactionEntity>> = dao.observeXpTransactions()
    val weeklyReviews: Flow<List<WeeklyReviewEntity>> = dao.observeWeeklyReviews()
    val scheduleBlocks: Flow<List<ScheduleBlockEntity>> = dao.observeScheduleBlocks()
    val coachMessages: Flow<List<CoachMessageEntity>> = dao.observeCoachMessages()
    val actionPlanTasks: Flow<List<ActionPlanTaskEntity>> = dao.observeActionPlanTasks()
    val roadmapMilestones: Flow<List<RoadmapMilestoneEntity>> = dao.observeRoadmapMilestones()
    val recipes: Flow<List<RecipeEntity>> = dao.observeRecipes()
    val reminderConfigs: Flow<List<ReminderConfigEntity>> = dao.observeReminderConfigs()
    val missionOverrides: Flow<List<DailyMissionOverrideEntity>> = dao.observeMissionOverrides()
    val visionBoardItems: Flow<List<VisionBoardItemEntity>> = dao.observeVisionBoardItems()
    val journalEntries: Flow<List<JournalEntryEntity>> = dao.observeJournalEntries()
    val comebackEvents: Flow<List<ComebackEventEntity>> = dao.observeComebackEvents()
    // 2.1 Cult Command Centre streams
    val cultMembership: Flow<CultMembershipEntity?> = dao.observeCultMembership()
    val gymAttendance: Flow<List<GymAttendanceEntity>> = dao.observeGymAttendance()
    val cultClassPlans: Flow<List<CultClassPlanEntity>> = dao.observeCultClassPlans()
    val gymEquipmentProfiles: Flow<List<GymEquipmentProfileEntity>> = dao.observeGymEquipmentProfiles()
    val gymBagItems: Flow<List<GymBagItemEntity>> = dao.observeGymBagItems()
    val trainerFeedback: Flow<List<TrainerFeedbackEntity>> = dao.observeTrainerFeedback()
    // Phase 5.5 Universal Personalization & Opt-In Women's Health streams
    val personalizationProfile: Flow<UserPersonalizationProfileEntity?> = dao.observePersonalizationProfile()
    val nutritionTargetHistory: Flow<List<NutritionTargetHistoryEntity>> = dao.observeNutritionTargetHistory()
    val menstrualCycles: Flow<List<MenstrualCycleEntity>> = dao.observeMenstrualCycles()
    val wellnessSymptomLogs: Flow<List<WellnessSymptomLogEntity>> = dao.observeWellnessSymptomLogs()
    val womensWellnessPreferences: Flow<WomensWellnessPreferencesEntity?> = dao.observeWomensWellnessPreferences()
    // Phase 6 Beast Intelligence & Universal Quick Log streams
    val savedMealCombos: Flow<List<SavedMealComboEntity>> = dao.observeSavedMealCombos()
    val packagedFoodBarcodes: Flow<List<PackagedFoodBarcodeEntity>> = dao.observePackagedFoodBarcodes()
    val quickLogEvents: Flow<List<QuickLogEventEntity>> = dao.observeQuickLogEvents()
    // Phase 5.8F Prime, Train, Recover & Beast Guardian streams (Room v7)
    val bodyDiscomfortReports: Flow<List<BodyDiscomfortReportEntity>> = dao.observeBodyDiscomfortReports()
    val workoutReadinessCheckins: Flow<List<WorkoutReadinessCheckinEntity>> = dao.observeWorkoutReadinessCheckins()
    val workoutLifecycleLogs: Flow<List<WorkoutLifecycleLogEntity>> = dao.observeWorkoutLifecycleLogs()
    // Phase 7 Ascension 4.0 Living 3D Characters, RPG Engine & Automation streams (Room v8)
    val characterLoadout: Flow<CharacterEquipmentLoadoutEntity?> = dao.observeCharacterLoadout()
    val unlockedCosmetics: Flow<List<UnlockedCosmeticEntity>> = dao.observeUnlockedCosmetics()
    val skillTreeNodes: Flow<List<SkillTreeNodeEntity>> = dao.observeSkillTreeNodes()
    val rpgQuests: Flow<List<RpgQuestEntity>> = dao.observeRpgQuests()
    val rpgCampaigns: Flow<List<RpgCampaignEntity>> = dao.observeRpgCampaigns()
    val rpgRewardEvents: Flow<List<RpgRewardEventEntity>> = dao.observeRpgRewardEvents()
    val automationPreferences: Flow<AutomationPreferencesEntity?> = dao.observeAutomationPreferences()
    // Phase 6.3 Persistent Exercise Timer States
    val exerciseTimerStates: Flow<List<ExerciseTimerStateEntity>> = dao.observeExerciseTimerStates()

    suspend fun ensureSeeded() {
        BeastSeedData.seedReferenceDataIfNeeded(dao)
        ensurePhase7RpgSeeded()
    }

    fun parseTemplateExercises(json: String): List<TemplateExerciseSpec> {
        val list = mutableListOf<TemplateExerciseSpec>()
        runCatching {
            val arr = JSONArray(json)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    TemplateExerciseSpec(
                        exerciseId = obj.getString("exerciseId"),
                        sets = obj.optInt("sets", 3),
                        repMin = obj.optInt("repMin", 8),
                        repMax = obj.optInt("repMax", 12),
                        restSec = obj.optInt("restSec", 120),
                        priority = obj.optInt("priority", 2),
                        trackingType = obj.optString("trackingType", "").takeIf { it.isNotBlank() },
                        targetDurationSec = if (obj.has("targetDurationSec") && !obj.isNull("targetDurationSec")) obj.optInt("targetDurationSec") else null,
                        targetDistanceMeters = if (obj.has("targetDistanceMeters") && !obj.isNull("targetDistanceMeters")) obj.optDouble("targetDistanceMeters") else null
                    )
                )
            }
        }
        return list
    }

    /**
     * Starts a draft workout session adapted to BEAST / BUSY / SURVIVAL mode
     * and the First-Two-Weeks 2-set ramp-up rule (Section 9 & 12).
     * Pre-fills exercise-specific targets & prior weight only where appropriate.
     */
    suspend fun startWorkoutSession(
        template: WorkoutTemplateEntity,
        mode: String,
        firstTwoWeeksRampUp: Boolean
    ): Long {
        val existingDraft = dao.getActiveDraftSessionOnce()
        if (existingDraft != null) return existingDraft.id

        val allExercises = dao.getExercisesOnce().associateBy { it.id }
        val rawSpecs = parseTemplateExercises(template.exercisesJson)
        val filteredSpecs = when (mode) {
            "SURVIVAL" -> rawSpecs.filter { it.priority == 1 }.take(3).ifEmpty { rawSpecs.take(3) }
            "BUSY" -> rawSpecs.filter { it.priority <= 2 }.ifEmpty { rawSpecs.take(4) }
            else -> rawSpecs
        }

        val today = DateUtils.todayIso()
        val sessionId = dao.insertSession(
            WorkoutSessionEntity(
                localDate = today,
                templateId = template.id,
                templateTitle = template.title,
                mode = mode,
                startedAtMs = System.currentTimeMillis(),
                isCompleted = false,
                isDraft = true
            )
        )

        val generatedSets = mutableListOf<WorkoutSetEntity>()
        filteredSpecs.forEachIndexed { idx, spec ->
            val ex = allExercises[spec.exerciseId] ?: return@forEachIndexed
            val resolvedType = spec.trackingType?.let {
                com.example.core.ExerciseTrackingType.fromKey(it)
            } ?: ExerciseTrackingTypes.resolveForExercise(ex)
            val desc = ExerciseTrackingTypes.descriptorFor(resolvedType)
            val targetDuration = spec.targetDurationSec
                ?: ex.defaultDurationSec
                ?: ExerciseTrackingTypes.defaultDurationFor(ex, resolvedType)
            val defaultSide = if (ExerciseTrackingTypes.defaultUnilateralFor(ex, resolvedType)) {
                BodySide.BOTH.key
            } else {
                BodySide.NONE.key
            }
            val targetSets = when {
                mode == "SURVIVAL" -> min(2, max(1, spec.sets - 1))
                mode == "BUSY" -> min(2, spec.sets)
                firstTwoWeeksRampUp -> min(2, spec.sets)
                else -> spec.sets
            }
            for (sNum in 1..targetSets) {
                generatedSets.add(
                    WorkoutSetEntity(
                        sessionId = sessionId,
                        exerciseId = ex.id,
                        exerciseName = ex.name,
                        primaryMuscle = ex.primaryMuscle,
                        loadType = ex.loadType,
                        exerciseOrder = idx,
                        setNumber = sNum,
                        isWarmup = false,
                        targetRepMin = if (desc.usesReps) spec.repMin else 0,
                        targetRepMax = if (desc.usesReps) spec.repMax else 0,
                        rir = null,
                        isCompleted = false,
                        trackingType = resolvedType.key,
                        durationSec = null,
                        targetDurationSec = targetDuration,
                        targetDistanceMeters = spec.targetDistanceMeters,
                        side = defaultSide
                    )
                )
            }
        }
        if (generatedSets.isNotEmpty()) {
            dao.insertSets(generatedSets)
        }
        return sessionId
    }

    /** Finishes an active workout atomically, calculates totals, detects PRs, awards duplicate-safe XP & unlocks achievements. */
    suspend fun finishWorkoutSession(sessionId: Long, notes: String = ""): WorkoutSessionEntity? = runInTransaction {
        val sessions = dao.getSessionsOnce()
        val session = sessions.find { it.id == sessionId } ?: return@runInTransaction null
        if (session.isCompleted) return@runInTransaction session
        val exercisesById = dao.getExercisesOnce().associateBy { it.id }
        val sets = dao.getSetsForSessionOnce(sessionId)
        val completedWorking = sets.filter {
            it.isCompleted && !it.isWarmup && ExerciseTrackingTypes.hasLoggedEffort(it, exercisesById[it.exerciseId])
        }

        if (!session.isDraft || completedWorking.isEmpty()) return@runInTransaction null
        dao.clearExerciseTimerStatesForSession(sessionId)
        val totalVolume = completedWorking.sumOf {
            ExerciseTrackingTypes.computeSetTonnageKg(it, exercisesById[it.exerciseId])
        }
        val totalReps = completedWorking.sumOf {
            val type = ExerciseTrackingTypes.resolveForSet(it, exercisesById[it.exerciseId])
            ExerciseTrackingTypes.effectiveRepsCount(it, type)
        }

        // Detect legitimate modality-specific PRs per exercise (never computes 1RM on planks/stretches/cardio)
        val existingPrs = dao.getPersonalRecordsOnce()
        var newPrsCount = 0
        completedWorking.groupBy { it.exerciseId to ExerciseTrackingTypes.resolveForSet(it, exercisesById[it.exerciseId]) }
            .forEach { (group, exSets) ->
            val exId = group.first
            val exercise = exercisesById[exId]
            val candidates = exSets.mapNotNull { set ->
                ExerciseTrackingTypes.computePrCandidate(set, exercise)?.let { (kind, value) ->
                    Triple(set, kind, value)
                }
            }
            val bestTriple = candidates.maxByOrNull { it.third } ?: return@forEach
            val (bestSet, prKind, bestValue) = bestTriple
            if (prKind == PrMetricKind.NONE || bestValue <= 0.0) return@forEach

            val prevBest = existingPrs
                .filter { it.exerciseId == exId && it.recordType == prKind.dbKey }
                .maxOfOrNull { it.value } ?: 0.0

            if (bestValue > prevBest) {
                dao.updateSet(bestSet.copy(isPr = true))
                dao.insertPersonalRecord(
                    PersonalRecordEntity(
                        exerciseId = exId,
                        exerciseName = bestSet.exerciseName,
                        loadType = bestSet.loadType,
                        recordType = prKind.dbKey,
                        value = bestValue,
                        weightKg = bestSet.weightKg,
                        reps = bestSet.reps,
                        localDate = session.localDate,
                        sessionId = sessionId,
                        unit = prKind.unitLabel,
                        secondaryValue = ExerciseTrackingTypes.effectiveDurationSec(bestSet).takeIf { it > 0 }?.toDouble()
                            ?: bestSet.distanceMeters,
                        summaryLabel = ExerciseTrackingTypes.formatLoggedSet(bestSet, "KG", exercise)
                    )
                )
                newPrsCount++
            }
        }

        val now = System.currentTimeMillis()
        val finalPausedMs = session.totalPausedMs + (session.pausedAtMs?.let { max(0L, now - it) } ?: 0L)
        val updated = session.copy(
            finishedAtMs = now,
            pausedAtMs = null,
            totalPausedMs = finalPausedMs,
            isCompleted = true,
            isDraft = false,
            restTimerEndAtMs = null,
            totalWorkingSets = completedWorking.size,
            totalReps = totalReps,
            totalVolumeKg = BeastCalculations.round1(totalVolume),
            notes = notes
        )
        dao.updateSession(updated)

        // Duplicate-safe XP awarding (Section 22)
        val xpAmount = when (session.mode) {
            "BUSY" -> 35
            "SURVIVAL" -> 25
            else -> 50
        }
        awardXpOnce(
            eventKey = "xp_workout_${session.localDate}",
            localDate = session.localDate,
            category = "Workout",
            xpAmount = xpAmount,
            description = "Completed ${session.templateTitle} (${session.mode} Mode)"
        )
        if (newPrsCount > 0) {
            awardXpOnce(
                eventKey = "xp_pr_${session.localDate}_$sessionId",
                localDate = session.localDate,
                category = "PR",
                xpAmount = 30,
                description = "Set $newPrsCount new Personal Record(s)"
            )
            unlockAchievement("ach_first_pr", session.localDate)
        }

        // Auto-mark workout habit for today
        dao.upsertHabitLog(
            HabitLogEntity(
                localDate = session.localDate,
                habitKey = "workout_or_recovery",
                isCompleted = true
            )
        )

        // Check workout count & weekly frequency achievements
        val completedSessions = dao.getSessionsOnce().filter { it.isCompleted }
        val completedCount = completedSessions.size
        if (completedCount >= 1) unlockAchievement("ach_first_workout", session.localDate)
        if (completedCount >= 10) unlockAchievement("ach_10_workouts", session.localDate)
        if (completedCount >= 25) unlockAchievement("ach_25_workouts", session.localDate)
        if (completedCount >= 50) unlockAchievement("ach_50_workouts", session.localDate)
        if (completedCount >= 100) unlockAchievement("ach_100_workouts", session.localDate)
        if (completedCount >= 250) unlockAchievement("ach_250_workouts", session.localDate)
        if (completedCount >= 500) unlockAchievement("ach_500_workouts", session.localDate)
        val weekStart = DateUtils.startOfWeekIso(session.localDate)
        val thisWeekWorkouts = completedSessions.count { DateUtils.startOfWeekIso(it.localDate) == weekStart }
        if (thisWeekWorkouts >= 5) unlockAchievement("ach_iron_warrior", session.localDate)

        updated
    }

    /** Atomically replaces an exercise inside an active session while preserving exercise order and set count. */
    suspend fun replaceExerciseInSession(sessionId: Long, oldExerciseId: String, newExercise: ExerciseEntity) = runInTransaction {
        val currentSets = dao.getSetsForSessionOnce(sessionId).filter { it.exerciseId == oldExerciseId }
        if (currentSets.isEmpty()) return@runInTransaction
        val newType = ExerciseTrackingTypes.resolveForExercise(newExercise)
        val desc = ExerciseTrackingTypes.descriptorFor(newType)
        val defaultDuration = ExerciseTrackingTypes.defaultDurationFor(newExercise, newType)
        val defaultSide = if (ExerciseTrackingTypes.defaultUnilateralFor(newExercise, newType)) BodySide.BOTH.key else BodySide.NONE.key
        if (!activeDraft(sessionId)) return@runInTransaction
        currentSets.filterNot { it.isCompleted }.forEach { set ->
            dao.deleteExerciseTimerState(ExerciseTimerEngine.createKey(sessionId, set.id))
            dao.updateSet(WorkoutSetEntity(
                id = set.id, sessionId = sessionId, exerciseId = newExercise.id,
                exerciseName = newExercise.name, primaryMuscle = newExercise.primaryMuscle,
                loadType = newExercise.loadType, exerciseOrder = set.exerciseOrder,
                setNumber = set.setNumber, isWarmup = set.isWarmup, trackingType = newType.key,
                targetRepMin = if (desc.usesReps) set.targetRepMin else 0,
                targetRepMax = if (desc.usesReps) set.targetRepMax else 0,
                targetDurationSec = defaultDuration, side = defaultSide, rir = null
            ))
        }
    }

    /** Atomically swaps exercise order up or down inside an active session. */
    suspend fun reorderExerciseInSession(sessionId: Long, exerciseId: String, moveUp: Boolean) = runInTransaction {
        val all = dao.getSetsForSessionOnce(sessionId)
        val distinctOrders = all.groupBy { it.exerciseId }
            .mapValues { (_, sets) -> sets.minOf { it.exerciseOrder } }
            .entries.sortedBy { it.value }
        val idx = distinctOrders.indexOfFirst { it.key == exerciseId }
        if (idx == -1) return@runInTransaction
        val targetIdx = if (moveUp) idx - 1 else idx + 1
        if (targetIdx !in distinctOrders.indices) return@runInTransaction

        val currentExId = distinctOrders[idx].key
        val currentOrder = distinctOrders[idx].value
        val swapExId = distinctOrders[targetIdx].key
        val swapOrder = distinctOrders[targetIdx].value

        all.filter { it.exerciseId == currentExId }.forEach { dao.updateSet(it.copy(exerciseOrder = swapOrder)) }
        all.filter { it.exerciseId == swapExId }.forEach { dao.updateSet(it.copy(exerciseOrder = currentOrder)) }
    }

    /** Ignore callbacks for removed, replaced, finished or already toggled sets. */
    suspend fun saveDraftSet(
        input: WorkoutSetEntity, toggle: Boolean = false, restSec: Int = 0,
        timerKey: String? = null, actualSec: Int = 0, leftSec: Int? = null, rightSec: Int? = null
    ): Boolean = runInTransaction {
        val draft = dao.getActiveDraftSessionOnce()?.takeIf { it.id == input.sessionId }
            ?: return@runInTransaction false
        val row = dao.getSetsForSessionOnce(draft.id).find {
            it.id == input.id && it.exerciseId == input.exerciseId && it.isCompleted == input.isCompleted
        } ?: return@runInTransaction false
        val key = ExerciseTimerEngine.createKey(draft.id, row.id)
        var edited = input
        if (timerKey != null) {
            if (!toggle || row.isCompleted || timerKey != key || actualSec <= 0) return@runInTransaction false
            val state = dao.getExerciseTimerStateByKey(key)?.takeIf {
                it.sessionId == draft.id && it.setId == row.id && it.exerciseId == row.exerciseId
            } ?: return@runInTransaction false
            val snap = ExerciseTimerEngine.computeSnapshot(state)
            if (snap.activeSide == BodySide.LEFT || snap.activeSide == BodySide.RIGHT) {
                val left = leftSec ?: 0
                val right = rightSec ?: 0
                if (left !in 0..snap.leftElapsedSec || right !in 0..snap.rightElapsedSec ||
                    actualSec != left + right) return@runInTransaction false
                edited = row.copy(durationSec = actualSec, leftDurationSec = left.takeIf { it > 0 },
                    rightDurationSec = right.takeIf { it > 0 })
            } else {
                if (actualSec > snap.elapsedSec) return@runInTransaction false
                edited = row.copy(durationSec = actualSec)
            }
        }
        val complete = if (toggle) !row.isCompleted else row.isCompleted
        val exercise = dao.getExercisesOnce().find { it.id == row.exerciseId }
        if (complete && !ExerciseTrackingTypes.hasLoggedEffort(edited, exercise)) return@runInTransaction false
        val now = System.currentTimeMillis()
        dao.updateSet(edited.copy(isCompleted = complete, isPr = false, timestamp = now))
        if (toggle) {
            dao.deleteExerciseTimerState(key)
            dao.updateSession(draft.copy(
                restTimerEndAtMs = if (complete && restSec > 0) now + restSec * 1000L else null,
                restTimerDurationSec = if (complete && restSec > 0) restSec else draft.restTimerDurationSec
            ))
        }
        true
    }

    private suspend fun activeDraft(id: Long) =
        dao.getSessionsOnce().any { it.id == id && it.isDraft && !it.isCompleted }

    // Allow-list planning fields so future performance columns cannot leak into duplicates.
    suspend fun duplicateWorkoutSet(set: WorkoutSetEntity, warmup: Boolean = set.isWarmup) = runInTransaction {
        if (!activeDraft(set.sessionId)) return@runInTransaction
        val siblings = dao.getSetsForSessionOnce(set.sessionId).filter { it.exerciseId == set.exerciseId }
        val source = siblings.find { it.id == set.id } ?: return@runInTransaction
        with(source) {
            dao.insertSet(WorkoutSetEntity(
                sessionId = sessionId, exerciseId = exerciseId, exerciseName = exerciseName,
                primaryMuscle = primaryMuscle, loadType = loadType, exerciseOrder = exerciseOrder,
                setNumber = siblings.maxOf { it.setNumber } + 1, isWarmup = warmup,
                targetRepMin = targetRepMin, targetRepMax = targetRepMax, rir = null,
                trackingType = trackingType, targetDurationSec = targetDurationSec,
                targetDistanceMeters = targetDistanceMeters, side = side,
                workSec = workSec, restSecInterval = restSecInterval
            ))
        }
        Unit
    }

    /** Timestamp-based pause/resume for active workout session. */
    suspend fun togglePauseSession(session: WorkoutSessionEntity) {
        val now = System.currentTimeMillis()
        val updated = if (session.pausedAtMs == null) {
            session.copy(pausedAtMs = now)
        } else {
            val addedPause = max(0L, now - session.pausedAtMs)
            session.copy(pausedAtMs = null, totalPausedMs = session.totalPausedMs + addedPause)
        }
        dao.updateSession(updated)
    }

    /** Atomically recalculates a completed workout session's totals after editing its sets or notes. */
    suspend fun updateCompletedSessionTotals(sessionId: Long, notes: String) = runInTransaction {
        val session = dao.getSessionsOnce().find { it.id == sessionId } ?: return@runInTransaction
        val exercisesById = dao.getExercisesOnce().associateBy { it.id }
        val sets = dao.getSetsForSessionOnce(sessionId)
        val working = sets.filter {
            it.isCompleted && !it.isWarmup && ExerciseTrackingTypes.hasLoggedEffort(it, exercisesById[it.exerciseId])
        }
        val totalVol = working.sumOf { ExerciseTrackingTypes.computeSetTonnageKg(it, exercisesById[it.exerciseId]) }
        val totalReps = working.sumOf {
            val type = ExerciseTrackingTypes.resolveForSet(it, exercisesById[it.exerciseId])
            ExerciseTrackingTypes.effectiveRepsCount(it, type)
        }
        dao.updateSession(
            session.copy(
                totalWorkingSets = working.size,
                totalReps = totalReps,
                totalVolumeKg = BeastCalculations.round1(totalVol),
                notes = notes
            )
        )
    }

    /** Atomically deletes a completed workout session along with its sets, timers, and PRs so no orphan records remain. */
    suspend fun deleteCompletedSession(sessionId: Long) = runInTransaction {
        dao.clearExerciseTimerStatesForSession(sessionId)
        dao.deletePersonalRecordsForSession(sessionId)
        dao.deleteSetsForSession(sessionId)
        dao.deleteSessionById(sessionId)
    }

    suspend fun awardXpOnce(
        eventKey: String,
        localDate: String,
        category: String,
        xpAmount: Int,
        description: String
    ) {
        val settings = dao.getSettingsOnce()
        if (settings != null && !settings.gamificationEnabled) return
        dao.insertXpIgnore(
            XpTransactionEntity(
                eventKey = eventKey,
                localDate = localDate,
                category = category,
                xpAmount = xpAmount,
                description = description
            )
        )
    }

    suspend fun unlockAchievement(key: String, dateIso: String) {
        // Check current state via direct query or ignore if already unlocked
        val existing = dao.getXpTransactionsOnce().any { it.eventKey == "xp_ach_$key" }
        if (existing) return
        val defaults = BeastSeedData.defaultAchievements().find { it.key == key } ?: return
        dao.upsertAchievement(defaults.copy(isUnlocked = true, unlockedDate = dateIso))
        awardXpOnce(
            eventKey = "xp_ach_$key",
            localDate = dateIso,
            category = "Achievement",
            xpAmount = defaults.xpReward,
            description = "Unlocked: ${defaults.title}"
        )
    }

    /**
     * Records or updates a local gym attendance visit with duplicate protection.
     * Prevents duplicate XP if the user already received workout XP (`xp_workout_<date>`) on the same day.
     */
    suspend fun saveGymAttendanceSafely(entry: GymAttendanceEntity): Pair<Boolean, String> = runInTransaction {
        val existing = dao.getGymAttendanceOnce()
        if (entry.id == 0L && CultCommandEngine.isDuplicateAttendance(existing, entry)) {
            return@runInTransaction false to "A similar gym visit is already logged for ${entry.localDate} around ${entry.checkInTime}. Edit it or log a separate time slot (>45 min apart)."
        }
        dao.upsertGymAttendance(entry)

        // Prevent double XP for completing a workout + recording the same gym visit on the same day
        val existingXp = dao.getXpTransactionsOnce()
        val alreadyAwardedWorkoutXp = existingXp.any { it.eventKey == "xp_workout_${entry.localDate}" }
        if (!alreadyAwardedWorkoutXp) {
            awardXpOnce(
                eventKey = "xp_gym_visit_${entry.localDate}",
                localDate = entry.localDate,
                category = "Gym Attendance",
                xpAmount = 25,
                description = "Logged local gym visit (${entry.visitType})"
            )
        }
        evaluateAndUnlockGymAchievements(entry.localDate)
        true to if (alreadyAwardedWorkoutXp) {
            "Local gym visit saved (no duplicate XP since workout XP was already awarded today)."
        } else {
            "Local gym visit saved (+25 XP)."
        }
    }

    suspend fun evaluateAndUnlockGymAchievements(dateIso: String = DateUtils.todayIso()) {
        val attendance = dao.getGymAttendanceOnce()
        val profiles = dao.getGymEquipmentProfilesOnce()
        val sets = dao.getAllSetsOnce()
        val prs = dao.getPersonalRecordsOnce()
        val comebacks = dao.getComebackEventsOnce()
        val unlockedKeys = CultCommandEngine.evaluateGymAchievementKeys(
            attendance = attendance,
            equipmentProfiles = profiles,
            workoutSets = sets,
            prs = prs,
            comebackEvents = comebacks
        )
        unlockedKeys.forEach { key -> unlockAchievement(key, dateIso) }
    }

    /** Logs a food entry with deterministic macro calculation and historical nutrient snapshot. */
    suspend fun logFoodItem(
        food: FoodItemEntity,
        mealCategory: String,
        quantityAmount: Double,
        entryIsRaw: Boolean,
        localDate: String = DateUtils.todayIso(),
        notes: String = ""
    ) {
        val computed = BeastCalculations.computeFoodMacros(
            quantityAmount = quantityAmount,
            gramsPerUnit = food.gramsPerUnit,
            foodIsRawRef = food.isRawRef,
            entryIsRaw = entryIsRaw,
            cookedYieldFactor = food.cookedYieldFactor,
            kcalPer100g = food.kcalPer100g,
            proteinPer100g = food.proteinPer100g,
            carbsPer100g = food.carbsPer100g,
            fatPer100g = food.fatPer100g,
            fibrePer100g = food.fibrePer100g
        )
        val estCost = if (food.pricePerKgInr > 0) {
            BeastCalculations.round1((computed.gramsEquivalent / 1000.0) * food.pricePerKgInr)
        } else 0.0

        dao.insertFoodLog(
            FoodLogEntity(
                localDate = localDate,
                mealCategory = mealCategory,
                foodId = food.id,
                foodName = food.name,
                quantityAmount = quantityAmount,
                unitLabel = food.defaultUnit,
                gramsEquivalent = computed.gramsEquivalent,
                isRawEntry = entryIsRaw,
                kcal = computed.kcal,
                proteinG = computed.proteinG,
                carbsG = computed.carbsG,
                fatG = computed.fatG,
                fibreG = computed.fibreG,
                costInr = estCost,
                isHousehold = food.isHouseholdStaple,
                notes = notes
            )
        )

        // Check if daily protein floor reached -> award duplicate-safe XP once/day
        val goals = dao.getGoalsOnce() ?: FitnessGoalsEntity()
        val dayProtein = dao.getFoodLogsOnce().filter { it.localDate == localDate }.sumOf { it.proteinG }
        if (dayProtein >= goals.proteinMinG) {
            awardXpOnce(
                eventKey = "xp_protein_$localDate",
                localDate = localDate,
                category = "Protein",
                xpAmount = 20,
                description = "Hit protein floor (${dayProtein.roundToInt()}g) on $localDate"
            )
            dao.upsertHabitLog(HabitLogEntity(localDate = localDate, habitKey = "protein_floor", isCompleted = true))
        }
        dao.upsertHabitLog(HabitLogEntity(localDate = localDate, habitKey = "calorie_logging", isCompleted = true))
    }

    /** Logs all items inside a MealTemplate in one tap (fast <2 min daily logging!). */
    suspend fun logMealTemplate(template: MealTemplateEntity, localDate: String = DateUtils.todayIso()) {
        runCatching {
            val arr = JSONArray(template.itemsJson)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                dao.insertFoodLog(
                    FoodLogEntity(
                        localDate = localDate,
                        mealCategory = template.mealCategory,
                        foodId = obj.optString("foodId", template.id),
                        foodName = obj.optString("foodName", template.name),
                        quantityAmount = obj.optDouble("qty", 1.0),
                        unitLabel = obj.optString("unit", "serving"),
                        gramsEquivalent = obj.optDouble("qty", 100.0),
                        isRawEntry = false,
                        kcal = obj.optDouble("kcal", 0.0),
                        proteinG = obj.optDouble("protein", 0.0),
                        carbsG = obj.optDouble("carbs", 0.0),
                        fatG = obj.optDouble("fat", 0.0),
                        fibreG = obj.optDouble("fibre", 0.0),
                        costInr = if (i == 0) template.estExtraCostInr else 0.0,
                        isHousehold = template.isHouseholdOnly,
                        notes = "From template: ${template.name}"
                    )
                )
            }
        }
        val goals = dao.getGoalsOnce() ?: FitnessGoalsEntity()
        val dayProtein = dao.getFoodLogsOnce().filter { it.localDate == localDate }.sumOf { it.proteinG }
        if (dayProtein >= goals.proteinMinG) {
            awardXpOnce("xp_protein_$localDate", localDate, "Protein", 20, "Hit protein floor on $localDate")
            dao.upsertHabitLog(HabitLogEntity(localDate = localDate, habitKey = "protein_floor", isCompleted = true))
        }
        dao.upsertHabitLog(HabitLogEntity(localDate = localDate, habitKey = "calorie_logging", isCompleted = true))
    }

    /** Logs a custom multi-ingredient recipe with per-serving macro snapshot preserved historically. */
    suspend fun logRecipe(
        recipe: RecipeEntity,
        servingsConsumed: Double = 1.0,
        mealCategory: String = recipe.mealCategory,
        localDate: String = DateUtils.todayIso()
    ) {
        val ratio = servingsConsumed / max(1, recipe.servings).toDouble()
        dao.insertFoodLog(
            FoodLogEntity(
                localDate = localDate,
                mealCategory = mealCategory,
                foodId = recipe.id,
                foodName = "${recipe.name} (${BeastCalculations.round1(servingsConsumed)} srv)",
                quantityAmount = servingsConsumed,
                unitLabel = "serving",
                gramsEquivalent = BeastCalculations.round1(servingsConsumed * 250.0),
                isRawEntry = false,
                kcal = BeastCalculations.round1(recipe.totalKcal * ratio),
                proteinG = BeastCalculations.round1(recipe.totalProteinG * ratio),
                carbsG = BeastCalculations.round1(recipe.totalCarbsG * ratio),
                fatG = BeastCalculations.round1(recipe.totalFatG * ratio),
                fibreG = BeastCalculations.round1(recipe.totalFibreG * ratio),
                costInr = BeastCalculations.round1(recipe.totalCostInr * ratio),
                isHousehold = true,
                notes = "Recipe: ${recipe.name}"
            )
        )
        val goals = dao.getGoalsOnce() ?: FitnessGoalsEntity()
        val dayProtein = dao.getFoodLogsOnce().filter { it.localDate == localDate }.sumOf { it.proteinG }
        if (dayProtein >= goals.proteinMinG) {
            awardXpOnce("xp_protein_$localDate", localDate, "Protein", 20, "Hit protein floor on $localDate")
            dao.upsertHabitLog(HabitLogEntity(localDate = localDate, habitKey = "protein_floor", isCompleted = true))
        }
        dao.upsertHabitLog(HabitLogEntity(localDate = localDate, habitKey = "calorie_logging", isCompleted = true))
    }

    suspend fun copyYesterdayMeals(targetDate: String = DateUtils.todayIso()): Int {
        val yesterday = DateUtils.addDays(targetDate, -1)
        val yLogs = dao.getFoodLogsOnce().filter { it.localDate == yesterday }
        yLogs.forEach { log ->
            dao.insertFoodLog(log.copy(id = 0, localDate = targetDate, timestamp = System.currentTimeMillis()))
        }
        return yLogs.size
    }

    /** Generates and saves a real-data Automatic Weekly Review (Section 29). */
    suspend fun generateWeeklyReview(anchorDate: String = DateUtils.todayIso()): WeeklyReviewEntity {
        val weekStart = DateUtils.weekStartMondayIso(anchorDate)
        val weekEnd = DateUtils.addDays(weekStart, 6)
        val prevWeekStart = DateUtils.addDays(weekStart, -7)
        val prevWeekEnd = DateUtils.addDays(weekStart, -1)

        val goals = dao.getGoalsOnce() ?: FitnessGoalsEntity()
        val profile = dao.getProfileOnce() ?: UserProfileEntity()
        val measurements = dao.getMeasurementsOnce()
        val sessions = dao.getSessionsOnce().filter { it.isCompleted }
        val foodLogs = dao.getFoodLogsOnce()
        val sleepLogs = dao.getSleepLogsOnce()
        val stepLogs = dao.getStepLogsOnce()
        val expenses = dao.getExpensesOnce()

        val thisWeekWeights = measurements.filter { it.localDate in weekStart..weekEnd }.mapNotNull { it.weightKg }
        val prevWeekWeights = measurements.filter { it.localDate in prevWeekStart..prevWeekEnd }.mapNotNull { it.weightKg }
        val avgWeight = if (thisWeekWeights.isNotEmpty()) BeastCalculations.round2(thisWeekWeights.average()) else null
        val prevAvgWeight = if (prevWeekWeights.isNotEmpty()) BeastCalculations.round2(prevWeekWeights.average()) else null

        val thisWeekWaists = measurements.filter { it.localDate in weekStart..weekEnd }.mapNotNull { it.waistCm }
        val prevWeekWaists = measurements.filter { it.localDate in prevWeekStart..prevWeekEnd }.mapNotNull { it.waistCm }
        val waistChange = if (thisWeekWaists.isNotEmpty() && prevWeekWaists.isNotEmpty()) {
            BeastCalculations.round1(thisWeekWaists.average() - prevWeekWaists.average())
        } else null

        val workoutsDone = sessions.count { it.localDate in weekStart..weekEnd }

        val foodByDay = foodLogs.filter { it.localDate in weekStart..weekEnd }.groupBy { it.localDate }
        val avgCal = if (foodByDay.isNotEmpty()) BeastCalculations.round1(foodByDay.values.map { d -> d.sumOf { it.kcal } }.average()) else null
        val avgProt = if (foodByDay.isNotEmpty()) BeastCalculations.round1(foodByDay.values.map { d -> d.sumOf { it.proteinG } }.average()) else null
        val proteinDaysHit = foodByDay.values.count { d -> d.sumOf { it.proteinG } >= goals.proteinMinG }

        val weekSleep = sleepLogs.filter { it.localDate in weekStart..weekEnd }
        val avgSleep = if (weekSleep.isNotEmpty()) BeastCalculations.round1(weekSleep.map { it.durationHours }.average()) else null
        val sleepDaysHit = weekSleep.count { it.durationHours >= goals.sleepHoursTarget }

        val weekSteps = stepLogs.filter { it.localDate in weekStart..weekEnd }
        val avgSteps = if (weekSteps.isNotEmpty()) weekSteps.map { it.steps }.average().roundToInt() else null
        val stepsDaysHit = weekSteps.count { it.steps >= goals.stepsTarget }

        val monthKey = DateUtils.monthKey(anchorDate)
        val monthSpent = expenses.filter { it.localDate.startsWith(monthKey) && it.payerType == "Personal" }.sumOf { it.amountInr }
        val weekSpent = expenses.filter { it.localDate in weekStart..weekEnd }.sumOf { it.amountInr }
        val withinBudget = if (profile.monthlyFitnessBudgetInr > 0) monthSpent <= profile.monthlyFitnessBudgetInr else true

        val activeDates = buildSet {
            foodByDay.keys.forEach { add(it) }
            weekSleep.forEach { add(it.localDate) }
            weekSteps.forEach { add(it.localDate) }
            sessions.filter { it.localDate in weekStart..weekEnd }.forEach { add(it.localDate) }
        }

        val discipline = BeastCalculations.computeWeeklyDiscipline(
            workoutsCompleted = workoutsDone,
            workoutsTarget = goals.weeklyLiftingDaysTarget,
            proteinDaysHit = proteinDaysHit,
            proteinDaysEligible = max(1, foodByDay.size),
            sleepDaysHit = sleepDaysHit,
            sleepDaysEligible = max(1, weekSleep.size),
            stepsDaysHit = stepsDaysHit,
            stepsDaysEligible = max(1, weekSteps.size),
            calorieLogDays = foodByDay.size,
            calorieDaysEligible = 7,
            withinBudget = withinBudget,
            totalDaysWithAnyLog = activeDates.size
        )

        val prsThisWeek = dao.getPersonalRecordsOnce().count { it.localDate in weekStart..weekEnd }

        val pers = dao.getPersonalizationProfileOnce()
        val recs = BeastCalculations.generateWeeklyReviewRecommendations(
            currentAvgWeightKg = avgWeight,
            previousAvgWeightKg = prevAvgWeight,
            waistChangeCm = waistChange,
            strengthTrendingUp = prsThisWeek > 0,
            workoutsCompleted = workoutsDone,
            workoutsTarget = goals.weeklyLiftingDaysTarget,
            avgProteinG = avgProt,
            proteinMinG = goals.proteinMinG.toDouble(),
            proteinTargetG = goals.proteinTargetG.toDouble(),
            avgSleepHours = avgSleep,
            monthlySpentInr = monthSpent,
            monthlyBudgetInr = profile.monthlyFitnessBudgetInr,
            primaryGoal = pers?.primaryGoal ?: com.example.core.PersonalizationEngine.GOAL_FAT_LOSS,
            safetyFlagsCsv = pers?.safetyFlagsCsv.orEmpty(),
            dietaryPreference = profile.dietaryPreference,
            allergiesCsv = pers?.allergiesCsv?.ifBlank { profile.allergies } ?: profile.allergies
        )

        val recsJson = JSONArray().apply {
            recs.forEach { r ->
                put(JSONObject().apply {
                    put("category", r.category)
                    put("headline", r.headline)
                    put("action", r.action)
                })
            }
        }.toString()

        val wentWell = buildList {
            if (workoutsDone >= 3) add("$workoutsDone workout(s) completed")
            if (prsThisWeek > 0) add("$prsThisWeek new strength PR(s)")
            if ((avgProt ?: 0.0) >= goals.proteinMinG) add("Protein floor hit (${avgProt}g avg)")
            if ((avgSleep ?: 0.0) >= goals.sleepHoursTarget) add("Strong sleep (${avgSleep}h avg)")
            if (withinBudget) add("Fitness spend stayed inside monthly cap")
        }.ifEmpty { listOf("Started tracking real data—consistency compounds from here.") }.joinToString(" • ")

        val bottleneck = recs.firstOrNull { it.category in listOf("Recovery", "Protein", "Training Consistency", "Finance") }?.headline
            ?: "Keep building daily logging completeness (${discipline.dataCompletenessPct}% logged)."

        val review = WeeklyReviewEntity(
            weekStartDate = weekStart,
            weekEndDate = weekEnd,
            avgWeightKg = avgWeight,
            prevAvgWeightKg = prevAvgWeight,
            workoutsCompleted = workoutsDone,
            workoutsTarget = goals.weeklyLiftingDaysTarget,
            avgCalories = avgCal,
            avgProteinG = avgProt,
            avgSleepHours = avgSleep,
            avgSteps = avgSteps,
            disciplineScore = discipline.score,
            totalSpentInr = BeastCalculations.round1(weekSpent),
            wentWell = wentWell,
            bottleneck = bottleneck,
            prioritiesText = recs.take(3).mapIndexed { i, r -> "${i + 1}. ${r.category}: ${r.action}" }.joinToString("\n"),
            suggestionsJson = recsJson,
            decisionStatus = "PENDING"
        )
        dao.upsertWeeklyReview(review)
        awardXpOnce("xp_weekly_review_$weekStart", anchorDate, "Weekly Review", 50, "Completed Automatic Weekly Review ($weekStart)")
        return review
    }

    /** Builds a clean real-data Monthly Transformation Report (Section 30). */
    suspend fun buildMonthlyReportText(monthKey: String = DateUtils.monthKey()): String {
        val measurements = dao.getMeasurementsOnce().filter { it.localDate.startsWith(monthKey) }.sortedBy { it.localDate }
        val sessions = dao.getSessionsOnce().filter { it.isCompleted && it.localDate.startsWith(monthKey) }
        val prs = dao.getPersonalRecordsOnce().filter { it.localDate.startsWith(monthKey) }
        val foods = dao.getFoodLogsOnce().filter { it.localDate.startsWith(monthKey) }
        val sleep = dao.getSleepLogsOnce().filter { it.localDate.startsWith(monthKey) }
        val steps = dao.getStepLogsOnce().filter { it.localDate.startsWith(monthKey) }
        val expenses = dao.getExpensesOnce().filter { it.localDate.startsWith(monthKey) }
        val inbody = dao.getInBodyReportsOnce().firstOrNull()

        val weights = measurements.mapNotNull { it.weightKg }
        val waists = measurements.mapNotNull { it.waistCm }
        val foodDays = foods.groupBy { it.localDate }

        return buildString {
            appendLine("PROJECT BEAST MODE — MONTHLY TRANSFORMATION REPORT ($monthKey)")
            appendLine("=============================================================")
            appendLine("BODY COMPOSITION (REAL LOGGED DATA ONLY)")
            appendLine("• Starting Weight: ${weights.firstOrNull()?.let { "$it kg" } ?: "No data"}")
            appendLine("• Ending Weight: ${weights.lastOrNull()?.let { "$it kg" } ?: "No data"}")
            appendLine("• Average Weight: ${if (weights.isNotEmpty()) "${BeastCalculations.round2(weights.average())} kg (${weights.size} logs)" else "No data"}")
            appendLine("• Waist Trend: ${if (waists.size >= 2) "${waists.first()} cm → ${waists.last()} cm" else waists.firstOrNull()?.let { "$it cm" } ?: "No data"}")
            if (inbody != null) {
                appendLine("• Latest InBody (${inbody.testDate}): ${inbody.bodyFatPct ?: "?"}% BF | ${inbody.skeletalMuscleKg ?: "?"} kg SMM | Visceral ${inbody.visceralFatLevel ?: "?"}")
            }
            appendLine()
            appendLine("TRAINING & STRENGTH")
            appendLine("• Completed Sessions: ${sessions.size}")
            appendLine("• Total Working Sets: ${sessions.sumOf { it.totalWorkingSets }} | Total Tonnage: ${BeastCalculations.round1(sessions.sumOf { it.totalVolumeKg })} kg")
            appendLine("• New Personal Records: ${prs.size}")
            appendLine()
            appendLine("NUTRITION & RECOVERY")
            appendLine("• Days Logged: ${foodDays.size}")
            appendLine("• Avg Calories: ${if (foodDays.isNotEmpty()) "${foodDays.values.map { d -> d.sumOf { it.kcal } }.average().roundToInt()} kcal" else "No data"}")
            appendLine("• Avg Protein: ${if (foodDays.isNotEmpty()) "${BeastCalculations.round1(foodDays.values.map { d -> d.sumOf { it.proteinG } }.average())} g" else "No data"}")
            appendLine("• Avg Sleep: ${if (sleep.isNotEmpty()) "${BeastCalculations.round1(sleep.map { it.durationHours }.average())} hrs (${sleep.size} nights)" else "No data"}")
            appendLine("• Avg Steps: ${if (steps.isNotEmpty()) "${steps.map { it.steps }.average().roundToInt()} steps (${steps.size} days)" else "No data"}")
            appendLine()
            appendLine("PERSONAL FITNESS FINANCE")
            appendLine("• Total Logged Spend: ₹${expenses.sumOf { it.amountInr }.roundToInt()}")
            appendLine("• Personal Spend: ₹${expenses.filter { it.payerType == "Personal" }.sumOf { it.amountInr }.roundToInt()}")
        }
    }

    // =========================================================================
    // PHASE 5.8F — PRIME, TRAIN, RECOVER & BEAST GUARDIAN PERSISTENCE & GUARDS
    // =========================================================================

    suspend fun saveBodyDiscomfortReport(report: BodyDiscomfortReportEntity): Long =
        dao.upsertBodyDiscomfortReport(report)

    suspend fun resolveBodyDiscomfortReport(id: Long) {
        dao.resolveBodyDiscomfortReport(id)
    }

    suspend fun saveWorkoutReadinessCheckin(checkin: WorkoutReadinessCheckinEntity): Long =
        dao.insertWorkoutReadinessCheckin(checkin)

    /**
     * Inserts generated ramp-up sets (`isWarmup = true`) for an exercise inside an active session.
     * Strictly tagged `isWarmup = true` so they NEVER affect PRs, working tonnage, progressive overload,
     * XP, or achievements. Avoids duplicating existing ramp-up sets for the same exercise.
     */
    suspend fun insertRampUpSetsForExercise(
        sessionId: Long,
        exercise: ExerciseEntity,
        plan: com.example.core.PrimeWarmupEngine.RampUpPlan
    ): Int = runInTransaction {
        if (plan.sets.isEmpty()) return@runInTransaction 0
        val existing = dao.getSetsForSessionOnce(sessionId).filter { it.exerciseId == exercise.id }
        if (existing.any { it.isWarmup }) return@runInTransaction 0
        val exerciseOrder = existing.firstOrNull()?.exerciseOrder ?: 0
        val entities = com.example.core.PrimeWarmupEngine.toWarmupSetEntities(
            sessionId = sessionId,
            exercise = exercise,
            exerciseOrder = exerciseOrder,
            plan = plan
        )
        dao.insertSets(entities)
        entities.size
    }

    /**
     * Records a PRIME warm-up, RESET cooldown, or RECOVER active-recovery / rest-day completion
     * with strict anti-XP-farming daily caps:
     * - Max 1 PRIME XP reward (+15 XP) per localDate
     * - Max 1 RESET XP reward (+15 XP) per localDate
     * - Max 1 RECOVER XP reward (+20 XP) per localDate
     * - 0 XP if skipped or stopped for safety/pain
     */
    suspend fun recordLifecyclePhaseCompletion(
        sessionId: Long?,
        phase: String,
        status: String,
        durationSec: Int,
        planSummary: String,
        completedMovementIdsCsv: String,
        localDate: String = DateUtils.todayIso(),
        stopReason: String = ""
    ): Int = runInTransaction {
        val normalizedPhase = phase.uppercase()
        val normalizedStatus = status.uppercase()
        val existingXp = dao.getXpTransactionsOnce()

        val xpEventKey = when (normalizedPhase) {
            "PRIME" -> "xp_prime_$localDate"
            "RESET" -> "xp_reset_$localDate"
            "RECOVER" -> "xp_recover_$localDate"
            else -> null
        }
        val candidateXp = when {
            normalizedStatus != "COMPLETED" -> 0
            normalizedPhase == "PRIME" -> 15
            normalizedPhase == "RESET" -> 15
            normalizedPhase == "RECOVER" -> 20
            else -> 0
        }
        val alreadyAwardedToday = xpEventKey != null && existingXp.any { it.eventKey == xpEventKey }
        val awardedXp = if (candidateXp > 0 && !alreadyAwardedToday && xpEventKey != null) {
            awardXpOnce(
                eventKey = xpEventKey,
                localDate = localDate,
                category = when (normalizedPhase) {
                    "PRIME" -> "Warm-Up"
                    "RESET" -> "Cooldown"
                    else -> "Active Recovery"
                },
                xpAmount = candidateXp,
                description = "$normalizedPhase completed ($localDate)"
            )
            candidateXp
        } else 0

        dao.insertWorkoutLifecycleLog(
            WorkoutLifecycleLogEntity(
                sessionId = sessionId,
                localDate = localDate,
                phase = normalizedPhase,
                status = normalizedStatus,
                durationSec = durationSec.coerceAtLeast(0),
                completedItemsCsv = completedMovementIdsCsv,
                stopReason = stopReason,
                xpAwarded = awardedXp
            )
        )

        if (normalizedPhase == "RECOVER" && normalizedStatus == "COMPLETED") {
            val existingRec = dao.getRecoveryLogsOnce().firstOrNull { it.localDate == localDate }
            dao.upsertRecoveryLog(
                (existingRec ?: RecoveryLogEntity(localDate = localDate, energyRating = 3, sorenessRating = 3, stressRating = 3))
                    .copy(
                        isPlannedOrMedicalRest = true,
                        readinessNote = planSummary.take(120),
                        updatedAt = System.currentTimeMillis()
                    )
            )
        }

        evaluateAndUnlockPhase58FAchievements(localDate)
        awardedXp
    }

    /**
     * Evaluates and unlocks the 5 Phase 5.8F achievements using distinct-day counts so same-day
     * spamming cannot farm XP or badges, and conservative Guardian adherence is rewarded honestly.
     */
    suspend fun evaluateAndUnlockPhase58FAchievements(dateIso: String = DateUtils.todayIso()) {
        val logs = dao.getWorkoutLifecycleLogsOnce()
        val checkins = dao.getWorkoutReadinessCheckinsOnce()
        val recoveryLogs = dao.getRecoveryLogsOnce()

        val completedPrimeDays = logs
            .filter { it.phase == "PRIME" && it.status == "COMPLETED" }
            .map { it.localDate }
            .distinct()
        val completedResetDays = logs
            .filter { it.phase == "RESET" && it.status == "COMPLETED" }
            .map { it.localDate }
            .distinct()
        val completedMobilityDays = logs
            .filter { it.phase == "RECOVER" && it.status == "COMPLETED" }
            .map { it.localDate }
            .distinct()
        val protectedRestDays = recoveryLogs
            .filter { it.isPlannedOrMedicalRest }
            .map { it.localDate }
            .distinct()
        val recoveryDisciplineDays = (completedResetDays + protectedRestDays).distinct()
        val followedGuardianConservatively = logs.any { it.status == "STOPPED_SAFETY" } ||
            checkins.any {
                it.guardianDecisionState in setOf(
                    com.example.core.BeastGuardianSafetyEngine.GuardianDecisionState.MODIFICATION_SUGGESTED.name,
                    com.example.core.BeastGuardianSafetyEngine.GuardianDecisionState.STOP_AFFECTED_ACTIVITY.name,
                    com.example.core.BeastGuardianSafetyEngine.GuardianDecisionState.SEEK_MEDICAL_ASSESSMENT.name,
                    com.example.core.BeastGuardianSafetyEngine.GuardianDecisionState.EMERGENCY_GUIDANCE.name
                )
            }

        if (completedPrimeDays.isNotEmpty()) {
            unlockAchievement("ach_preparation_protocol", dateIso)
        }
        if (completedMobilityDays.size >= 3) {
            unlockAchievement("ach_mobility_master", dateIso)
        }
        if (recoveryDisciplineDays.size >= 3) {
            unlockAchievement("ach_recovery_discipline", dateIso)
        }
        if (followedGuardianConservatively) {
            unlockAchievement("ach_smart_training", dateIso)
        }
        if (completedPrimeDays.size >= 5) {
            unlockAchievement("ach_consistent_preparation", dateIso)
        }
    }

    // =========================================================================
    // PHASE 7 — LIVING 3D CHARACTER LOADOUT, RPG ENGINE & AUTOMATION (ROOM v8)
    // =========================================================================

    suspend fun ensurePhase7RpgSeeded(todayIso: String = DateUtils.todayIso()) {
        if (dao.getCharacterLoadoutOnce() == null) {
            dao.upsertCharacterLoadout(CharacterEquipmentLoadoutEntity())
        }
        if (dao.getAutomationPreferencesOnce() == null) {
            dao.upsertAutomationPreferences(AutomationPreferencesEntity())
        }
        if (dao.getSkillTreeNodesOnce().isEmpty()) {
            dao.upsertSkillTreeNodes(com.example.core.AscensionRpgEngine.defaultSkillTreeSeed())
        }
        if (dao.getRpgCampaignsOnce().isEmpty()) {
            dao.upsertRpgCampaigns(com.example.core.AscensionRpgEngine.defaultCampaignSeed())
        }
        val existingQuests = dao.getRpgQuestsOnce()
        val hasTodayDaily = existingQuests.any { it.createdDateIso == todayIso && it.status == "ACTIVE" }
        if (!hasTodayDaily) {
            val activeDiscomfort = dao.getActiveBodyDiscomfortReportsOnce().any { it.severity >= 3 || it.isClinicianRestriction }
            val lastSessionDate = dao.getSessionsOnce().filter { it.isCompleted }.maxOfOrNull { it.localDate }
            val gapDays = if (lastSessionDate != null) DateUtils.daysBetweenIso(lastSessionDate, todayIso) else 0
            val fresh = com.example.core.AscensionRpgEngine.generateFreshQuestsForDate(
                todayIso = todayIso,
                hasActiveSafetyOrInjury = activeDiscomfort,
                isReturningAfterGap = gapDays >= 4
            )
            val existingIds = existingQuests.map { it.questId }.toSet()
            val toInsert = fresh.filter { it.questId !in existingIds }
            if (toInsert.isNotEmpty()) {
                dao.upsertRpgQuests(toInsert)
            }
        }
    }

    suspend fun saveCharacterLoadout(loadout: CharacterEquipmentLoadoutEntity) {
        dao.upsertCharacterLoadout(loadout.copy(id = 1, updatedAt = System.currentTimeMillis()))
    }

    suspend fun saveAutomationPreferences(prefs: AutomationPreferencesEntity) {
        dao.upsertAutomationPreferences(prefs.copy(id = 1, updatedAt = System.currentTimeMillis()))
    }

    /**
     * Idempotent RPG reward awarder — guarantees duplicate taps/retries never double-award XP
     * and integrates cleanly with Undo by reversing both the reward event and its XP ledger entry.
     */
    suspend fun awardIdempotentRpgReward(
        sourceType: String,
        sourceRefId: String,
        xpAwarded: Int,
        cosmeticAwardedId: String? = null,
        reactionClip: String = "",
        description: String = "",
        localDate: String = DateUtils.todayIso()
    ): Boolean = runInTransaction {
        val eventId = com.example.core.AscensionRpgEngine.buildIdempotentRewardEventId(sourceType, sourceRefId)
        val existing = dao.getRpgRewardEventById(eventId)
        if (existing != null && !existing.undone) {
            return@runInTransaction false
        }
        val inserted = dao.insertRpgRewardEvent(
            RpgRewardEventEntity(
                eventId = eventId,
                sourceType = sourceType,
                sourceRefId = sourceRefId,
                xpAwarded = xpAwarded.coerceAtLeast(0),
                cosmeticAwardedId = cosmeticAwardedId,
                reactionClip = reactionClip,
                createdAt = System.currentTimeMillis(),
                undone = false
            )
        )
        if (inserted == -1L) return@runInTransaction false

        if (xpAwarded > 0) {
            awardXpOnce(
                eventKey = eventId,
                localDate = localDate,
                category = "Ascension RPG",
                xpAmount = xpAwarded,
                description = description.ifBlank { "$sourceType reward ($sourceRefId)" }
            )
        }
        if (!cosmeticAwardedId.isNullOrBlank()) {
            val spec = com.example.core.AscensionRpgEngine.COSMETIC_CATALOG
                .firstOrNull { it.cosmeticId == cosmeticAwardedId }
            if (spec != null) {
                dao.insertUnlockedCosmetic(
                    UnlockedCosmeticEntity(
                        cosmeticId = spec.cosmeticId,
                        slotType = spec.slot.key,
                        displayName = spec.displayName,
                        unlockSource = description.ifBlank { sourceType }
                    )
                )
            }
        }
        true
    }

    suspend fun undoRpgRewardEvent(eventId: String) = runInTransaction {
        dao.markRpgRewardEventUndone(eventId)
        dao.deleteXpByEventKey(eventId)
    }

    suspend fun completeRpgQuest(questId: String, todayIso: String = DateUtils.todayIso()): RpgQuestEntity? = runInTransaction {
        val quest = dao.getRpgQuestsOnce().firstOrNull { it.questId == questId } ?: return@runInTransaction null
        if (quest.status == "COMPLETED") return@runInTransaction quest
        val updated = quest.copy(
            currentProgress = quest.targetCount,
            status = "COMPLETED",
            completedAt = System.currentTimeMillis()
        )
        dao.upsertRpgQuest(updated)
        awardIdempotentRpgReward(
            sourceType = "QUEST",
            sourceRefId = quest.questId,
            xpAwarded = quest.rewardXp,
            cosmeticAwardedId = quest.rewardCosmeticId,
            reactionClip = "victory_celebration",
            description = "Quest completed: ${quest.title}",
            localDate = todayIso
        )
        updated
    }

    suspend fun replaceRpgQuest(questId: String, todayIso: String = DateUtils.todayIso()): RpgQuestEntity? = runInTransaction {
        val existing = dao.getRpgQuestsOnce().firstOrNull { it.questId == questId } ?: return@runInTransaction null
        dao.upsertRpgQuest(existing.copy(status = "REPLACED"))
        val replacementId = "daily_alt_${todayIso}_${System.currentTimeMillis() % 10000}"
        val replacement = RpgQuestEntity(
            questId = replacementId,
            cadence = existing.cadence,
            category = "RECOVERY",
            title = "Mindful Mobility & Hydration Swap",
            description = "Replacement quest (zero penalty): log 1 recovery/mobility check-in or 1,000 ml hydration today.",
            targetCount = 1,
            currentProgress = 0,
            rewardXp = 45,
            status = "ACTIVE",
            createdDateIso = todayIso,
            expiresDateIso = todayIso
        )
        dao.upsertRpgQuest(replacement)
        replacement
    }

    suspend fun toggleCampaignActiveOrPaused(
        campaignId: String,
        pause: Boolean? = null,
        todayIso: String = DateUtils.todayIso()
    ): RpgCampaignEntity? = runInTransaction {
        val campaign = dao.getRpgCampaignsOnce().firstOrNull { it.campaignId == campaignId } ?: return@runInTransaction null
        val updated = when {
            pause != null -> campaign.copy(isPaused = pause)
            campaign.status == "NOT_STARTED" -> campaign.copy(status = "ACTIVE", isPaused = false, startedDateIso = todayIso)
            campaign.status == "ACTIVE" -> campaign.copy(isPaused = !campaign.isPaused)
            else -> campaign
        }
        dao.upsertRpgCampaign(updated)
        updated
    }

    suspend fun advanceCampaignMilestone(campaignId: String, todayIso: String = DateUtils.todayIso()): RpgCampaignEntity? = runInTransaction {
        val campaign = dao.getRpgCampaignsOnce().firstOrNull { it.campaignId == campaignId } ?: return@runInTransaction null
        if (campaign.isPaused || campaign.status == "COMPLETED") return@runInTransaction campaign
        val nextCompleted = (campaign.completedMilestones + 1).coerceAtMost(campaign.totalMilestones)
        val finished = nextCompleted >= campaign.totalMilestones
        val updated = campaign.copy(
            status = if (finished) "COMPLETED" else "ACTIVE",
            completedMilestones = nextCompleted,
            startedDateIso = campaign.startedDateIso.ifBlank { todayIso },
            completedAt = if (finished) System.currentTimeMillis() else null
        )
        dao.upsertRpgCampaign(updated)
        if (finished) {
            awardIdempotentRpgReward(
                sourceType = "CAMPAIGN",
                sourceRefId = campaign.campaignId,
                xpAwarded = 250,
                cosmeticAwardedId = when (campaign.campaignId) {
                    "camp_strength" -> "armor_obsidian_gold"
                    "camp_discipline" -> "crown_spartan_laurel"
                    "camp_consistency" -> "aura_solar_gold"
                    else -> "cape_emerald_vanguard"
                },
                reactionClip = "rank_evolution",
                description = "Boss Campaign Cleared: ${campaign.title} (${campaign.bossTitle})",
                localDate = todayIso
            )
        }
        updated
    }

    /**
     * Synchronizes Skill Tree node unlocks against verified local Room data without ever locking
     * essential workouts, nutrition, or safety features.
     */
    suspend fun syncSkillTreeProgress(todayIso: String = DateUtils.todayIso()): Int = runInTransaction {
        ensurePhase7RpgSeeded(todayIso)
        val nodes = dao.getSkillTreeNodesOnce()
        val totalXp = dao.getXpTransactionsOnce().sumOf { it.xpAmount }
        val completedQuests = dao.getRpgQuestsOnce().count { it.status == "COMPLETED" }
        val goals = dao.getGoalsOnce() ?: FitnessGoalsEntity()
        val eligible = com.example.core.AscensionRpgEngine.evaluateEligibleSkillNodeIds(
            totalXp = totalXp,
            sessions = dao.getSessionsOnce(),
            prs = dao.getPersonalRecordsOnce(),
            cardioSessions = dao.getCardioSessionsOnce(),
            stepLogs = dao.getStepLogsOnce(),
            foodLogs = dao.getFoodLogsOnce(),
            waterLogs = dao.getWaterLogsOnce(),
            sleepLogs = dao.getSleepLogsOnce(),
            recoveryLogs = dao.getRecoveryLogsOnce(),
            habitLogs = dao.getHabitLogsOnce(),
            lifecycleLogs = dao.getWorkoutLifecycleLogsOnce(),
            completedQuestsCount = completedQuests,
            waterTargetMl = goals.waterTargetMl
        )
        var newlyUnlocked = 0
        nodes.forEach { node ->
            if (!node.unlocked && node.nodeId in eligible) {
                dao.upsertSkillTreeNode(node.copy(unlocked = true, unlockedAt = System.currentTimeMillis()))
                newlyUnlocked++
            }
        }
        newlyUnlocked
    }
}

