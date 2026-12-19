package com.example.data

import androidx.room.withTransaction
import com.example.core.BeastCalculations
import com.example.core.CultCommandEngine
import com.example.core.DateUtils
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
    val priority: Int = 2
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

    suspend fun ensureSeeded() {
        BeastSeedData.seedReferenceDataIfNeeded(dao)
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
                        priority = obj.optInt("priority", 2)
                    )
                )
            }
        }
        return list
    }

    /**
     * Starts a draft workout session adapted to BEAST / BUSY / SURVIVAL mode
     * and the First-Two-Weeks 2-set ramp-up rule (Section 9 & 12).
     * Pre-fills previous logged weights for each exercise for instant tracking.
     */
    suspend fun startWorkoutSession(
        template: WorkoutTemplateEntity,
        mode: String,
        firstTwoWeeksRampUp: Boolean
    ): Long {
        val existingDraft = dao.getActiveDraftSessionOnce()
        if (existingDraft != null) return existingDraft.id

        val allExercises = dao.getExercisesOnce().associateBy { it.id }
        val priorSets = dao.getAllSetsOnce().filter { it.isCompleted && !it.isWarmup }
        val lastWeightByEx = priorSets.groupBy { it.exerciseId }.mapValues { (_, sets) ->
            sets.maxByOrNull { it.timestamp }?.weightKg ?: 0.0
        }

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
            val targetSets = when {
                mode == "SURVIVAL" -> min(2, max(1, spec.sets - 1))
                mode == "BUSY" -> min(2, spec.sets)
                firstTwoWeeksRampUp -> min(2, spec.sets)
                else -> spec.sets
            }
            val prevWeight = lastWeightByEx[ex.id] ?: 0.0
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
                        targetRepMin = spec.repMin,
                        targetRepMax = spec.repMax,
                        weightKg = prevWeight,
                        reps = spec.repMin,
                        rir = 2,
                        isCompleted = false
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
        val sets = dao.getSetsForSessionOnce(sessionId)
        val completedWorking = sets.filter { it.isCompleted && !it.isWarmup && it.reps > 0 }

        val totalVolume = completedWorking.sumOf {
            BeastCalculations.setVolumeKg(it.weightKg, it.reps, it.loadType)
        }
        val totalReps = completedWorking.sumOf { it.reps }

        // Detect legitimate PRs per exercise (never cross-comparing different machines!)
        val existingPrs = dao.getPersonalRecordsOnce()
        var newPrsCount = 0
        completedWorking.groupBy { it.exerciseId }.forEach { (exId, exSets) ->
            val bestSet = exSets.maxByOrNull { BeastCalculations.estimated1RmKg(it.weightKg, it.reps) } ?: return@forEach
            if (bestSet.weightKg <= 0.0) return@forEach
            val bestE1rm = BeastCalculations.estimated1RmKg(bestSet.weightKg, bestSet.reps)
            val prevBestE1rm = existingPrs
                .filter { it.exerciseId == exId && it.recordType == "ESTIMATED_1RM" }
                .maxOfOrNull { it.value } ?: 0.0

            if (bestE1rm > prevBestE1rm) {
                dao.updateSet(bestSet.copy(isPr = true))
                dao.insertPersonalRecord(
                    PersonalRecordEntity(
                        exerciseId = exId,
                        exerciseName = bestSet.exerciseName,
                        loadType = bestSet.loadType,
                        recordType = "ESTIMATED_1RM",
                        value = bestE1rm,
                        weightKg = bestSet.weightKg,
                        reps = bestSet.reps,
                        localDate = session.localDate,
                        sessionId = sessionId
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
        val priorSets = dao.getAllSetsOnce().filter { it.exerciseId == newExercise.id && it.isCompleted && !it.isWarmup }
        val prevWeight = priorSets.maxByOrNull { it.timestamp }?.weightKg ?: 0.0
        currentSets.forEach { set ->
            dao.updateSet(
                set.copy(
                    exerciseId = newExercise.id,
                    exerciseName = newExercise.name,
                    primaryMuscle = newExercise.primaryMuscle,
                    loadType = newExercise.loadType,
                    weightKg = if (set.isCompleted) set.weightKg else prevWeight,
                    isPr = false,
                    timestamp = System.currentTimeMillis()
                )
            )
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

    /** Duplicates a set immediately with the same weight/reps/RIR for fast logging. */
    suspend fun duplicateWorkoutSet(set: WorkoutSetEntity) {
        val siblingSets = dao.getSetsForSessionOnce(set.sessionId).filter { it.exerciseId == set.exerciseId }
        val nextNum = (siblingSets.maxOfOrNull { it.setNumber } ?: 0) + 1
        dao.insertSet(
            set.copy(
                id = 0,
                setNumber = nextNum,
                isCompleted = false,
                isPr = false,
                timestamp = System.currentTimeMillis()
            )
        )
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
        val sets = dao.getSetsForSessionOnce(sessionId)
        val working = sets.filter { it.isCompleted && !it.isWarmup && it.reps > 0 }
        val totalVol = working.sumOf { BeastCalculations.setVolumeKg(it.weightKg, it.reps, it.loadType) }
        val totalReps = working.sumOf { it.reps }
        dao.updateSession(
            session.copy(
                totalWorkingSets = working.size,
                totalReps = totalReps,
                totalVolumeKg = BeastCalculations.round1(totalVol),
                notes = notes
            )
        )
    }

    /** Atomically deletes a completed workout session along with its sets and PRs so no orphan records remain. */
    suspend fun deleteCompletedSession(sessionId: Long) = runInTransaction {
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
}
