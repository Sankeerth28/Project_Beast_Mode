package com.example.ui

import android.app.Application
import android.net.Uri
import android.util.Log
import android.graphics.BitmapFactory
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AscensionEngine
import com.example.core.BeastCalculations
import com.example.core.CultCommandEngine
import com.example.core.DateUtils
import com.example.core.PersonalizationEngine
import com.example.core.PersonalizedWorkoutGenerator
import com.example.core.WomensHealthEngine
import com.example.data.BeastRepository
import com.example.data.ai.BeastCoachEngine
import com.example.data.ai.CoachContextSnapshot
import com.example.data.backup.BackupExportManager
import com.example.data.db.*
import com.example.data.health.BeastHealthConnectManager
import com.example.notifications.BeastNotificationHelper
import com.example.notifications.BeastReminderScheduler
import com.example.widgets.BeastWidgetUpdater
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.roundToInt

private const val TAG = "BeastViewModel"

sealed interface CoachUiState {
    data object Idle : CoachUiState
    data object Loading : CoachUiState
    data class Streaming(val partialText: String) : CoachUiState
    data class Error(val message: String) : CoachUiState
}

enum class BeastRoute(val label: String) {
    HOME("Home"),
    TRAIN("Train"),
    NUTRITION("Nutrition"),
    PROGRESS("Progress"),
    COACH("Coach"),
    // Secondary modules accessible via More menu / cards
    INBODY("InBody & Body Comp"),
    PHOTOS("Progress Photos"),
    HABITS("Habits & Discipline"),
    RECOVERY("Sleep, Recovery & Cardio"),
    CHALLENGES("Challenges & Beast XP"),
    ROADMAP("Transformation Roadmap"),
    FINANCE("Fitness Finance & Budget"),
    SUPPLEMENTS("Supplements"),
    GROCERIES("Groceries & Meal Prep"),
    SCHEDULE("Daily Schedule"),
    REPORTS("Weekly & Monthly Reports"),
    ACTION_PLAN("Start Here & Golden Rules"),
    SETTINGS("Settings"),
    BACKUP("Backup & Export"),
    ACTIVE_WORKOUT("Active Workout"),
    // Project Beast Mode 2.0 — The Ascension modules
    CHARACTER("Character & Rank"),
    TROPHIES("Trophy Room"),
    MUSCLE_MAP("Muscle Development Map"),
    WRAPPED("Beast Mode Wrapped"),
    BRIEFINGS("Briefings & Missions"),
    VISION_BOARD("Vision Board"),
    JOURNAL("Future-Self Journal"),
    // 2.1 Cult Command Centre modules
    CULT_HUB("Cult Command Centre"),
    GYM_PREP("Gym Preparation"),
    // 5.5 Universal Personalization & Opt-In Women's Health
    PERSONALIZATION("Personalization Engine"),
    WOMENS_HEALTH("Goddess Health & Performance")
}

data class BeastAppState(
    val isReady: Boolean = false,
    val profile: UserProfileEntity = UserProfileEntity(),
    val goals: FitnessGoalsEntity = FitnessGoalsEntity(),
    val settings: AppSettingsEntity = AppSettingsEntity(),
    val measurements: List<BodyMeasurementEntity> = emptyList(),
    val inBodyReports: List<InBodyReportEntity> = emptyList(),
    val progressPhotos: List<ProgressPhotoEntity> = emptyList(),
    val exercises: List<ExerciseEntity> = emptyList(),
    val programs: List<WorkoutProgramEntity> = emptyList(),
    val templates: List<WorkoutTemplateEntity> = emptyList(),
    val sessions: List<WorkoutSessionEntity> = emptyList(),
    val activeDraftSession: WorkoutSessionEntity? = null,
    val allSets: List<WorkoutSetEntity> = emptyList(),
    val personalRecords: List<PersonalRecordEntity> = emptyList(),
    val cardioSessions: List<CardioSessionEntity> = emptyList(),
    val foods: List<FoodItemEntity> = emptyList(),
    val foodLogs: List<FoodLogEntity> = emptyList(),
    val mealTemplates: List<MealTemplateEntity> = emptyList(),
    val waterLogs: List<WaterLogEntity> = emptyList(),
    val sleepLogs: List<SleepLogEntity> = emptyList(),
    val stepLogs: List<StepLogEntity> = emptyList(),
    val recoveryLogs: List<RecoveryLogEntity> = emptyList(),
    val habitDefinitions: List<HabitDefinitionEntity> = emptyList(),
    val habitLogs: List<HabitLogEntity> = emptyList(),
    val expenses: List<ExpenseEntity> = emptyList(),
    val budgets: List<BudgetEntity> = emptyList(),
    val groceryItems: List<GroceryItemEntity> = emptyList(),
    val kitchenAppliances: List<KitchenApplianceEntity> = emptyList(),
    val supplements: List<SupplementEntity> = emptyList(),
    val supplementLogs: List<SupplementLogEntity> = emptyList(),
    val challenges: List<ChallengeEntity> = emptyList(),
    val achievements: List<AchievementEntity> = emptyList(),
    val xpTransactions: List<XpTransactionEntity> = emptyList(),
    val weeklyReviews: List<WeeklyReviewEntity> = emptyList(),
    val scheduleBlocks: List<ScheduleBlockEntity> = emptyList(),
    val coachMessages: List<CoachMessageEntity> = emptyList(),
    val actionPlanTasks: List<ActionPlanTaskEntity> = emptyList(),
    val roadmapMilestones: List<RoadmapMilestoneEntity> = emptyList(),
    val recipes: List<RecipeEntity> = emptyList(),
    val reminderConfigs: List<ReminderConfigEntity> = emptyList(),
    val missionOverrides: List<DailyMissionOverrideEntity> = emptyList(),
    val visionBoardItems: List<VisionBoardItemEntity> = emptyList(),
    val journalEntries: List<JournalEntryEntity> = emptyList(),
    val comebackEvents: List<ComebackEventEntity> = emptyList(),
    // 2.1 Cult Command Centre state
    val cultMembership: CultMembershipEntity? = null,
    val gymAttendance: List<GymAttendanceEntity> = emptyList(),
    val cultClassPlans: List<CultClassPlanEntity> = emptyList(),
    val gymEquipmentProfiles: List<GymEquipmentProfileEntity> = emptyList(),
    val gymBagItems: List<GymBagItemEntity> = emptyList(),
    val trainerFeedback: List<TrainerFeedbackEntity> = emptyList(),
    val pendingAttendanceSuggestion: WorkoutSessionEntity? = null,
    // 5.5 Universal Personalization & Opt-In Women's Health state
    val personalizationProfile: UserPersonalizationProfileEntity? = null,
    val nutritionTargetHistory: List<NutritionTargetHistoryEntity> = emptyList(),
    val menstrualCycles: List<MenstrualCycleEntity> = emptyList(),
    val wellnessSymptomLogs: List<WellnessSymptomLogEntity> = emptyList(),
    val womensWellnessPreferences: WomensWellnessPreferencesEntity? = null
)

class BeastViewModel(application: Application) : AndroidViewModel(application) {

    private val database = BeastDatabase.getInstance(application)
    val repository = BeastRepository(database.dao(), database)
    private val coachEngine = BeastCoachEngine()
    private var lastAiCallAtMs: Long = 0L

    private val _state = MutableStateFlow(BeastAppState())
    val state: StateFlow<BeastAppState> = _state.asStateFlow()

    private val _coachUiState = MutableStateFlow<CoachUiState>(CoachUiState.Idle)
    val coachUiState: StateFlow<CoachUiState> = _coachUiState.asStateFlow()

    private val _snackbarMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarMessage: SharedFlow<String> = _snackbarMessage.asSharedFlow()

    private val _rankUpEvent = MutableSharedFlow<AscensionEngine.CharacterRankSpec>(extraBufferCapacity = 2)
    val rankUpEvent: SharedFlow<AscensionEngine.CharacterRankSpec> = _rankUpEvent.asSharedFlow()

    private val rankUpCoordinator = com.example.ui.character.RankUpEventCoordinator()
    private val _pendingRankUpTransition = MutableStateFlow<com.example.ui.character.RankUpTransitionEvent?>(null)
    val pendingRankUpTransition: StateFlow<com.example.ui.character.RankUpTransitionEvent?> = _pendingRankUpTransition.asStateFlow()

    private val achievementUnlockCoordinator = com.example.ui.character.AchievementUnlockCoordinator()
    private val _pendingAchievementReveal = MutableStateFlow<com.example.ui.character.AchievementUnlockEvent?>(null)
    val pendingAchievementReveal: StateFlow<com.example.ui.character.AchievementUnlockEvent?> = _pendingAchievementReveal.asStateFlow()

    fun consumePendingRankUpTransition(eventId: String) {
        rankUpCoordinator.markConsumed(eventId)
        _pendingRankUpTransition.update { current ->
            if (current?.eventId == eventId) null else current
        }
    }

    fun consumePendingAchievementReveal(eventId: String) {
        val next = achievementUnlockCoordinator.markConsumed(eventId)
        _pendingAchievementReveal.update { current ->
            if (current?.eventId == eventId) next else current
        }
    }

    /** Isolated read-only preview of an achievement unlock reveal (never grants XP or mutates Room). */
    fun previewAchievementUnlock(achievement: AchievementEntity) {
        _pendingAchievementReveal.value = com.example.ui.character.AchievementUnlockCoordinator.buildPreviewEvent(achievement)
    }

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
            _state.update { it.copy(isReady = true) }
            BeastWidgetUpdater.schedulePeriodicRefresh(application)
            BeastWidgetUpdater.refreshAllAsync(application)
        }
        observeDatabaseStreams()
    }

    private fun observeDatabaseStreams() {
        viewModelScope.launch { repository.profile.collect { v -> if (v != null) _state.update { it.copy(profile = v) } } }
        viewModelScope.launch { repository.goals.collect { v -> if (v != null) _state.update { it.copy(goals = v) } } }
        viewModelScope.launch { repository.settings.collect { v -> if (v != null) _state.update { it.copy(settings = v) } } }
        viewModelScope.launch { repository.measurements.collect { v -> _state.update { it.copy(measurements = v) } } }
        viewModelScope.launch { repository.inBodyReports.collect { v -> _state.update { it.copy(inBodyReports = v) } } }
        viewModelScope.launch { repository.progressPhotos.collect { v -> _state.update { it.copy(progressPhotos = v) } } }
        viewModelScope.launch { repository.exercises.collect { v -> _state.update { it.copy(exercises = v) } } }
        viewModelScope.launch { repository.programs.collect { v -> _state.update { it.copy(programs = v) } } }
        viewModelScope.launch { repository.templates.collect { v -> _state.update { it.copy(templates = v) } } }
        viewModelScope.launch { repository.sessions.collect { v -> _state.update { it.copy(sessions = v) } } }
        viewModelScope.launch { repository.activeDraftSession.collect { v -> _state.update { it.copy(activeDraftSession = v) } } }
        viewModelScope.launch { repository.allSets.collect { v -> _state.update { it.copy(allSets = v) } } }
        viewModelScope.launch { repository.personalRecords.collect { v -> _state.update { it.copy(personalRecords = v) } } }
        viewModelScope.launch { repository.cardioSessions.collect { v -> _state.update { it.copy(cardioSessions = v) } } }
        viewModelScope.launch { repository.foods.collect { v -> _state.update { it.copy(foods = v) } } }
        viewModelScope.launch { repository.foodLogs.collect { v -> _state.update { it.copy(foodLogs = v) } } }
        viewModelScope.launch { repository.mealTemplates.collect { v -> _state.update { it.copy(mealTemplates = v) } } }
        viewModelScope.launch { repository.waterLogs.collect { v -> _state.update { it.copy(waterLogs = v) } } }
        viewModelScope.launch { repository.sleepLogs.collect { v -> _state.update { it.copy(sleepLogs = v) } } }
        viewModelScope.launch { repository.stepLogs.collect { v -> _state.update { it.copy(stepLogs = v) } } }
        viewModelScope.launch { repository.recoveryLogs.collect { v -> _state.update { it.copy(recoveryLogs = v) } } }
        viewModelScope.launch { repository.habitDefinitions.collect { v -> _state.update { it.copy(habitDefinitions = v) } } }
        viewModelScope.launch { repository.habitLogs.collect { v -> _state.update { it.copy(habitLogs = v) } } }
        viewModelScope.launch { repository.expenses.collect { v -> _state.update { it.copy(expenses = v) } } }
        viewModelScope.launch { repository.budgets.collect { v -> _state.update { it.copy(budgets = v) } } }
        viewModelScope.launch { repository.groceryItems.collect { v -> _state.update { it.copy(groceryItems = v) } } }
        viewModelScope.launch { repository.kitchenAppliances.collect { v -> _state.update { it.copy(kitchenAppliances = v) } } }
        viewModelScope.launch { repository.supplements.collect { v -> _state.update { it.copy(supplements = v) } } }
        viewModelScope.launch { repository.supplementLogs.collect { v -> _state.update { it.copy(supplementLogs = v) } } }
        viewModelScope.launch { repository.challenges.collect { v -> _state.update { it.copy(challenges = v) } } }
        viewModelScope.launch {
            repository.achievements.collect { v ->
                _state.update { it.copy(achievements = v) }
                val pending = achievementUnlockCoordinator.evaluate(
                    achievements = v,
                    gamificationEnabled = _state.value.settings.gamificationEnabled
                )
                if (pending != null && _pendingAchievementReveal.value == null) {
                    _pendingAchievementReveal.value = pending
                }
            }
        }
        viewModelScope.launch {
            repository.xpTransactions.collect { v ->
                _state.update { it.copy(xpTransactions = v) }
                val totalXp = v.sumOf { it.xpAmount }
                val transition = rankUpCoordinator.evaluate(
                    totalXp = totalXp,
                    customThresholdsCsv = _state.value.settings.customRankThresholdsCsv,
                    gamificationEnabled = _state.value.settings.gamificationEnabled,
                    appearanceStyle = AscensionEngine.resolveAppearanceStyle(_state.value.personalizationProfile)
                )
                if (transition != null) {
                    _pendingRankUpTransition.value = transition
                    _rankUpEvent.tryEmit(transition.newRank)
                }
            }
        }
        viewModelScope.launch { repository.weeklyReviews.collect { v -> _state.update { it.copy(weeklyReviews = v) } } }
        viewModelScope.launch { repository.scheduleBlocks.collect { v -> _state.update { it.copy(scheduleBlocks = v) } } }
        viewModelScope.launch { repository.coachMessages.collect { v -> _state.update { it.copy(coachMessages = v) } } }
        viewModelScope.launch { repository.actionPlanTasks.collect { v -> _state.update { it.copy(actionPlanTasks = v) } } }
        viewModelScope.launch { repository.roadmapMilestones.collect { v -> _state.update { it.copy(roadmapMilestones = v) } } }
        viewModelScope.launch { repository.recipes.collect { v -> _state.update { it.copy(recipes = v) } } }
        viewModelScope.launch { repository.reminderConfigs.collect { v -> _state.update { it.copy(reminderConfigs = v) } } }
        viewModelScope.launch { repository.missionOverrides.collect { v -> _state.update { it.copy(missionOverrides = v) } } }
        viewModelScope.launch { repository.visionBoardItems.collect { v -> _state.update { it.copy(visionBoardItems = v) } } }
        viewModelScope.launch { repository.journalEntries.collect { v -> _state.update { it.copy(journalEntries = v) } } }
        viewModelScope.launch { repository.comebackEvents.collect { v -> _state.update { it.copy(comebackEvents = v) } } }
        viewModelScope.launch { repository.cultMembership.collect { v -> _state.update { it.copy(cultMembership = v) } } }
        viewModelScope.launch { repository.gymAttendance.collect { v -> _state.update { it.copy(gymAttendance = v) } } }
        viewModelScope.launch { repository.cultClassPlans.collect { v -> _state.update { it.copy(cultClassPlans = v) } } }
        viewModelScope.launch { repository.gymEquipmentProfiles.collect { v -> _state.update { it.copy(gymEquipmentProfiles = v) } } }
        viewModelScope.launch { repository.gymBagItems.collect { v -> _state.update { it.copy(gymBagItems = v) } } }
        viewModelScope.launch { repository.trainerFeedback.collect { v -> _state.update { it.copy(trainerFeedback = v) } } }
        viewModelScope.launch { repository.personalizationProfile.collect { v -> _state.update { it.copy(personalizationProfile = v) } } }
        viewModelScope.launch { repository.nutritionTargetHistory.collect { v -> _state.update { it.copy(nutritionTargetHistory = v) } } }
        viewModelScope.launch { repository.menstrualCycles.collect { v -> _state.update { it.copy(menstrualCycles = v) } } }
        viewModelScope.launch { repository.wellnessSymptomLogs.collect { v -> _state.update { it.copy(wellnessSymptomLogs = v) } } }
        viewModelScope.launch { repository.womensWellnessPreferences.collect { v -> _state.update { it.copy(womensWellnessPreferences = v) } } }
    }

    private fun refreshWidgets() {
        BeastWidgetUpdater.refreshAllAsync(getApplication())
    }

    fun notify(msg: String) {
        _snackbarMessage.tryEmit(msg)
    }

    // -------------------------------------------------------------------------
    // ONBOARDING, PROFILE, GOALS & SETTINGS
    // -------------------------------------------------------------------------

    fun completeOnboarding(
        profile: UserProfileEntity,
        goals: FitnessGoalsEntity,
        settings: AppSettingsEntity,
        freshWeightKg: Double?,
        waistCm: Double?,
        optionalInBody: InBodyReportEntity?
    ) {
        viewModelScope.launch {
            val today = DateUtils.todayIso()
            repository.dao.upsertProfile(
                profile.copy(
                    onboardingCompleted = true,
                    transformationStartDate = profile.transformationStartDate.ifBlank { today },
                    updatedAt = System.currentTimeMillis()
                )
            )
            repository.dao.upsertGoals(
                goals.copy(
                    baselineWeightKg = freshWeightKg ?: goals.baselineWeightKg,
                    updatedAt = System.currentTimeMillis()
                )
            )
            repository.dao.upsertSettings(settings.copy(updatedAt = System.currentTimeMillis()))

            if (freshWeightKg != null || waistCm != null) {
                repository.dao.insertMeasurement(
                    BodyMeasurementEntity(
                        localDate = today,
                        weightKg = freshWeightKg,
                        waistCm = waistCm,
                        notes = "Onboarding baseline check-in"
                    )
                )
            }
            if (optionalInBody != null) {
                repository.dao.insertInBodyReport(optionalInBody)
            }
            if (profile.monthlyFitnessBudgetInr > 0 || profile.totalAvailableMonthlyInr > 0) {
                repository.dao.upsertBudget(
                    BudgetEntity(
                        monthKey = DateUtils.monthKey(today),
                        monthlyFitnessBudgetInr = profile.monthlyFitnessBudgetInr,
                        totalAvailableInr = profile.totalAvailableMonthlyInr,
                        essentialExpensesInr = profile.essentialExpensesMonthlyInr
                    )
                )
            }
            notify("Welcome to Project Beast Mode. Your private OS is ready.")
        }
    }

    fun saveProfile(profile: UserProfileEntity) = viewModelScope.launch {
        repository.dao.upsertProfile(profile.copy(updatedAt = System.currentTimeMillis()))
        notify("Profile saved.")
    }

    fun saveGoals(goals: FitnessGoalsEntity) = viewModelScope.launch {
        repository.dao.upsertGoals(goals.copy(updatedAt = System.currentTimeMillis()))
        notify("Targets updated.")
    }

    fun saveManualNutritionGoals(goals: FitnessGoalsEntity) = viewModelScope.launch {
        val today = DateUtils.todayIso()
        repository.runInTransaction {
            repository.dao.upsertGoals(goals.copy(updatedAt = System.currentTimeMillis()))
            val currentPers = repository.dao.getPersonalizationProfileOnce()
                ?: UserPersonalizationProfileEntity(preferredName = _state.value.profile.name)
            repository.dao.upsertPersonalizationProfile(
                currentPers.copy(
                    id = 1,
                    usesManualMacroOverrides = true,
                    updatedAt = System.currentTimeMillis()
                )
            )
            repository.dao.insertNutritionTargetHistory(
                NutritionTargetHistoryEntity(
                    effectiveDateIso = today,
                    calories = goals.dailyCalories,
                    proteinMinG = goals.proteinMinG,
                    proteinTargetG = goals.proteinTargetG,
                    proteinHighG = goals.proteinHighG,
                    carbsG = goals.carbsG,
                    fatG = goals.fatG,
                    fibreG = goals.fibreG,
                    waterMl = goals.waterTargetMl,
                    source = "MANUAL",
                    methodologySummary = "Manual target override saved in Settings (protected from silent recalculation)"
                )
            )
        }
        refreshWidgets()
        notify("Manual targets saved and protected from silent recalculation.")
    }

    fun saveSettings(settings: AppSettingsEntity) = viewModelScope.launch {
        repository.dao.upsertSettings(settings.copy(updatedAt = System.currentTimeMillis()))
        refreshWidgets()
    }

    // -------------------------------------------------------------------------
    // PHASE 5.5 — UNIVERSAL PERSONALIZATION, WORKOUT GENERATOR & WOMEN'S HEALTH
    // -------------------------------------------------------------------------

    fun completeUniversalOnboarding(
        profile: UserProfileEntity,
        personalization: UserPersonalizationProfileEntity,
        goals: FitnessGoalsEntity,
        settings: AppSettingsEntity,
        freshWeightKg: Double?,
        waistCm: Double?,
        optionalInBody: InBodyReportEntity?,
        enableGoddessHealthModule: Boolean
    ) {
        viewModelScope.launch {
            val today = DateUtils.todayIso()
            val generatedPlan = PersonalizedWorkoutGenerator.generatePlan(
                request = PersonalizedWorkoutGenerator.WorkoutGenerationRequest(
                    transformationPath = personalization.transformationPath,
                    primaryGoal = personalization.primaryGoal,
                    experienceLevel = personalization.experienceLevel,
                    daysPerWeek = personalization.availableTrainingDays,
                    sessionDurationMin = personalization.sessionDurationMin,
                    trainingLocation = personalization.trainingLocation,
                    availableEquipmentCsv = personalization.availableEquipmentCsv,
                    musclePrioritiesCsv = personalization.musclePrioritiesCsv,
                    injuriesRestrictionsCsv = personalization.injuriesRestrictionsCsv,
                    safetyFlagsCsv = personalization.safetyFlagsCsv
                ),
                catalog = repository.dao.getExercisesOnce().ifEmpty { BeastSeedData.exercises() }
            )

            val calc = PersonalizationEngine.calculateTargetsForProfile(
                profile = profile,
                personalization = personalization,
                currentWeightKg = freshWeightKg ?: goals.baselineWeightKg,
                targetWeightKg = goals.targetWeightKg,
                todayIso = today
            )
            val safeActivation = PersonalizationEngine.resolveSafeGoalsForActivation(
                baseGoals = goals,
                personalization = personalization,
                calc = calc,
                currentWeightKg = freshWeightKg ?: goals.baselineWeightKg,
                requestedTargetWeightKg = goals.targetWeightKg,
                keepManual = personalization.usesManualMacroOverrides
            )
            val workoutAutoActivationBlocked = generatedPlan.requiresClinicianClearance

            repository.runInTransaction {
                repository.dao.upsertProfile(
                    profile.copy(
                        onboardingCompleted = true,
                        transformationStartDate = profile.transformationStartDate.ifBlank { today },
                        trainingDaysPerWeek = personalization.availableTrainingDays,
                        updatedAt = System.currentTimeMillis()
                    )
                )
                repository.dao.upsertPersonalizationProfile(
                    personalization.copy(
                        id = 1,
                        profileCompleted = true,
                        updatedAt = System.currentTimeMillis()
                    )
                )
                repository.dao.upsertProgram(generatedPlan.program)
                repository.dao.deleteTemplatesForProgram(generatedPlan.program.id)
                repository.dao.upsertTemplates(generatedPlan.templates)

                val finalGoals = safeActivation.goals.copy(
                    activeProgramId = if (workoutAutoActivationBlocked) {
                        "clinician_clearance_required"
                    } else {
                        generatedPlan.program.id
                    },
                    updatedAt = System.currentTimeMillis()
                )
                repository.dao.upsertGoals(finalGoals)
                repository.dao.insertNutritionTargetHistory(
                    NutritionTargetHistoryEntity(
                        effectiveDateIso = today,
                        calories = finalGoals.dailyCalories,
                        proteinMinG = finalGoals.proteinMinG,
                        proteinTargetG = finalGoals.proteinTargetG,
                        proteinHighG = finalGoals.proteinHighG,
                        carbsG = finalGoals.carbsG,
                        fatG = finalGoals.fatG,
                        fibreG = finalGoals.fibreG,
                        waterMl = finalGoals.waterTargetMl,
                        source = safeActivation.sourceTag,
                        methodologySummary = "${safeActivation.methodologySummary} (${personalization.transformationPath})"
                    )
                )
                repository.dao.upsertSettings(settings.copy(updatedAt = System.currentTimeMillis()))

                val safetySet = PersonalizationEngine.parseCsvSet(personalization.safetyFlagsCsv)
                repository.dao.upsertWomensWellnessPreferences(
                    WomensWellnessPreferencesEntity(
                        id = 1,
                        moduleEnabled = enableGoddessHealthModule,
                        pregnancySafetyMode = PersonalizationEngine.FLAG_PREGNANCY in safetySet,
                        postpartumRecoveryMode = PersonalizationEngine.FLAG_POSTPARTUM in safetySet,
                        breastfeedingNutritionMode = PersonalizationEngine.FLAG_BREASTFEEDING in safetySet,
                        showOnWidgets = false,
                        shareWithAiConsent = false,
                        updatedAt = System.currentTimeMillis()
                    )
                )

                if (freshWeightKg != null || waistCm != null) {
                    repository.dao.insertMeasurement(
                        BodyMeasurementEntity(
                            localDate = today,
                            weightKg = freshWeightKg,
                            waistCm = waistCm,
                            notes = "Onboarding baseline check-in"
                        )
                    )
                }
                if (optionalInBody != null) {
                    repository.dao.insertInBodyReport(optionalInBody)
                }
                if (profile.monthlyFitnessBudgetInr > 0 || profile.totalAvailableMonthlyInr > 0) {
                    repository.dao.upsertBudget(
                        BudgetEntity(
                            monthKey = DateUtils.monthKey(today),
                            monthlyFitnessBudgetInr = profile.monthlyFitnessBudgetInr,
                            totalAvailableInr = profile.totalAvailableMonthlyInr,
                            essentialExpensesInr = profile.essentialExpensesMonthlyInr
                        )
                    )
                }
            }
            refreshWidgets()
            notify(
                when {
                    workoutAutoActivationBlocked ->
                        "Profile saved in Clinical Safety Mode: auto calorie deficits and prenatal/postpartum workout activation are paused pending clinician clearance."
                    safeActivation.blockedAutoDeficit ->
                        "Profile saved in Clinical Safety Mode: automatic calorie deficits and weight-loss milestones are paused."
                    else ->
                        "Welcome to Project Beast Mode. Your personalized plan is ready."
                }
            )
        }
    }

    fun savePersonalizationAndRecalculate(
        profile: UserProfileEntity,
        personalization: UserPersonalizationProfileEntity,
        currentWeightKg: Double?,
        targetWeightKg: Double?,
        regenerateWorkoutPlan: Boolean,
        preserveManualTargets: Boolean = personalization.usesManualMacroOverrides
    ) = viewModelScope.launch {
        val today = DateUtils.todayIso()
        val calc = PersonalizationEngine.calculateTargetsForProfile(
            profile = profile,
            personalization = personalization,
            currentWeightKg = currentWeightKg,
            targetWeightKg = targetWeightKg,
            todayIso = today
        )
        val curGoals = _state.value.goals
        val keepManual = preserveManualTargets && personalization.usesManualMacroOverrides
        val safeActivation = PersonalizationEngine.resolveSafeGoalsForActivation(
            baseGoals = curGoals,
            personalization = personalization,
            calc = calc,
            currentWeightKg = currentWeightKg,
            requestedTargetWeightKg = targetWeightKg,
            keepManual = keepManual
        )
        val updatedGoals = safeActivation.goals
        var workoutAutoActivationBlocked = false

        repository.runInTransaction {
            repository.dao.upsertProfile(profile.copy(updatedAt = System.currentTimeMillis()))
            repository.dao.upsertPersonalizationProfile(personalization.copy(id = 1, profileCompleted = true, updatedAt = System.currentTimeMillis()))
            if (regenerateWorkoutPlan) {
                val plan = PersonalizedWorkoutGenerator.generatePlan(
                    request = PersonalizedWorkoutGenerator.WorkoutGenerationRequest(
                        transformationPath = personalization.transformationPath,
                        primaryGoal = personalization.primaryGoal,
                        experienceLevel = personalization.experienceLevel,
                        daysPerWeek = personalization.availableTrainingDays,
                        sessionDurationMin = personalization.sessionDurationMin,
                        trainingLocation = personalization.trainingLocation,
                        availableEquipmentCsv = personalization.availableEquipmentCsv,
                        musclePrioritiesCsv = personalization.musclePrioritiesCsv,
                        injuriesRestrictionsCsv = personalization.injuriesRestrictionsCsv,
                        safetyFlagsCsv = personalization.safetyFlagsCsv
                    ),
                    catalog = repository.dao.getExercisesOnce().ifEmpty { BeastSeedData.exercises() }
                )
                repository.dao.upsertProgram(plan.program)
                repository.dao.deleteTemplatesForProgram(plan.program.id)
                repository.dao.upsertTemplates(plan.templates)
                workoutAutoActivationBlocked = plan.requiresClinicianClearance
                repository.dao.upsertGoals(
                    updatedGoals.copy(
                        activeProgramId = if (plan.requiresClinicianClearance) {
                            "clinician_clearance_required"
                        } else {
                            plan.program.id
                        }
                    )
                )
            } else {
                repository.dao.upsertGoals(updatedGoals)
            }
            repository.dao.insertNutritionTargetHistory(
                NutritionTargetHistoryEntity(
                    effectiveDateIso = today,
                    calories = updatedGoals.dailyCalories,
                    proteinMinG = updatedGoals.proteinMinG,
                    proteinTargetG = updatedGoals.proteinTargetG,
                    proteinHighG = updatedGoals.proteinHighG,
                    carbsG = updatedGoals.carbsG,
                    fatG = updatedGoals.fatG,
                    fibreG = updatedGoals.fibreG,
                    waterMl = updatedGoals.waterTargetMl,
                    source = safeActivation.sourceTag,
                    methodologySummary = safeActivation.methodologySummary
                )
            )
        }
        refreshWidgets()
        notify(
            when {
                workoutAutoActivationBlocked ->
                    "Personalization saved in Clinical Safety Mode: prenatal/postpartum workout activation requires clinician clearance."
                safeActivation.blockedAutoDeficit ->
                    "Personalization saved in Clinical Safety Mode: automatic calorie deficits paused."
                keepManual && regenerateWorkoutPlan -> "Personalization saved, manual nutrition targets preserved, and workout plan updated."
                keepManual -> "Personalization saved (manual nutrition targets preserved)."
                regenerateWorkoutPlan -> "Personalization saved, targets logged to history, and workout plan updated."
                else -> "Personalization and targets updated (history logged)."
            }
        )
    }

    fun applyProgressTargetAdjustment(suggestion: PersonalizationEngine.ProgressAdjustmentSuggestion) = viewModelScope.launch {
        if (!suggestion.shouldSuggestAdjustment) return@launch
        val today = DateUtils.todayIso()
        val cur = _state.value.goals
        val updated = cur.copy(
            dailyCalories = suggestion.suggestedCalories,
            carbsG = max(90, cur.carbsG + (suggestion.deltaKcal / 4)),
            updatedAt = System.currentTimeMillis()
        )
        repository.runInTransaction {
            repository.dao.upsertGoals(updated)
            repository.dao.insertNutritionTargetHistory(
                NutritionTargetHistoryEntity(
                    effectiveDateIso = today,
                    calories = updated.dailyCalories,
                    proteinMinG = updated.proteinMinG,
                    proteinTargetG = updated.proteinTargetG,
                    proteinHighG = updated.proteinHighG,
                    carbsG = updated.carbsG,
                    fatG = updated.fatG,
                    fibreG = updated.fibreG,
                    waterMl = updated.waterTargetMl,
                    source = "PROGRESS_ADJUSTMENT",
                    methodologySummary = suggestion.headline
                )
            )
        }
        refreshWidgets()
        notify("Applied confirmed calibration (${updated.dailyCalories} kcal) and recorded in Target History.")
    }

    fun setCharacterAppearanceStyle(styleKey: String) = viewModelScope.launch {
        val current = _state.value.personalizationProfile ?: UserPersonalizationProfileEntity(
            preferredName = _state.value.profile.name
        )
        val style = AscensionEngine.CharacterAppearanceStyle.fromKey(styleKey)
        val currentSettings = _state.value.settings
        val remappedTitle = AscensionEngine.remapTitleForStyle(currentSettings.selectedTitleOverride, style)
        repository.runInTransaction {
            repository.dao.upsertPersonalizationProfile(
                current.copy(
                    id = 1,
                    characterAppearanceStyle = style.key,
                    updatedAt = System.currentTimeMillis()
                )
            )
            if (remappedTitle != currentSettings.selectedTitleOverride) {
                repository.dao.upsertSettings(
                    currentSettings.copy(
                        selectedTitleOverride = remappedTitle,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            }
        }
        refreshWidgets()
        notify("Character style set to ${style.label}. XP and unlocked rewards unchanged.")
    }

    fun saveWomensWellnessPreferences(prefs: WomensWellnessPreferencesEntity) = viewModelScope.launch {
        val sanitized = prefs.copy(
            id = 1,
            showOnWidgets = false, // Strict privacy invariant: never expose sensitive health data on widgets
            updatedAt = System.currentTimeMillis()
        )
        repository.runInTransaction {
            repository.dao.upsertWomensWellnessPreferences(sanitized)
            // Keep safety flags synchronized if pregnancy/postpartum/breastfeeding toggled
            val currentPers = repository.dao.getPersonalizationProfileOnce()
            if (currentPers != null) {
                val flags = PersonalizationEngine.parseCsvSet(currentPers.safetyFlagsCsv).toMutableSet()
                if (sanitized.pregnancySafetyMode) flags.add(PersonalizationEngine.FLAG_PREGNANCY) else flags.remove(PersonalizationEngine.FLAG_PREGNANCY)
                if (sanitized.postpartumRecoveryMode) flags.add(PersonalizationEngine.FLAG_POSTPARTUM) else flags.remove(PersonalizationEngine.FLAG_POSTPARTUM)
                if (sanitized.breastfeedingNutritionMode) flags.add(PersonalizationEngine.FLAG_BREASTFEEDING) else flags.remove(PersonalizationEngine.FLAG_BREASTFEEDING)
                repository.dao.upsertPersonalizationProfile(
                    currentPers.copy(safetyFlagsCsv = flags.sorted().joinToString(","), updatedAt = System.currentTimeMillis())
                )
            }
        }
        BeastReminderScheduler.syncPrivateWellnessReminder(
            context = getApplication(),
            enabled = sanitized.moduleEnabled && sanitized.privateCycleRemindersEnabled
        )
        notify("Goddess Health preferences saved privately on-device.")
    }

    fun logMenstrualCycle(cycle: MenstrualCycleEntity) = viewModelScope.launch {
        repository.dao.upsertMenstrualCycle(cycle)
        notify("Cycle entry saved privately on this device.")
    }

    fun deleteMenstrualCycle(cycle: MenstrualCycleEntity) = viewModelScope.launch {
        repository.dao.deleteMenstrualCycle(cycle)
        notify("Cycle entry deleted.")
    }

    fun logWellnessSymptoms(log: WellnessSymptomLogEntity) = viewModelScope.launch {
        repository.dao.upsertWellnessSymptomLog(log)
        notify("Symptom check-in saved privately on this device.")
    }

    fun deleteWellnessSymptomLog(log: WellnessSymptomLogEntity) = viewModelScope.launch {
        repository.dao.deleteWellnessSymptomLog(log)
        notify("Symptom entry deleted.")
    }

    fun logSymptomRecoveryRestDay(notes: String) = viewModelScope.launch {
        val today = DateUtils.todayIso()
        repository.dao.upsertRecoveryLog(
            RecoveryLogEntity(
                localDate = today,
                energyRating = 2,
                sorenessRating = 3,
                stressRating = 3,
                readinessNote = notes,
                isPlannedOrMedicalRest = true
            )
        )
        refreshWidgets()
        notify("Logged penalty-free symptom recovery rest day. Your consistency streak is protected.")
    }

    fun deleteAllSensitiveWomensHealthData() = viewModelScope.launch {
        repository.runInTransaction {
            repository.dao.clearMenstrualCycles()
            repository.dao.clearWellnessSymptomLogs()
            repository.dao.clearWomensWellnessPreferences()
        }
        BeastReminderScheduler.syncPrivateWellnessReminder(
            context = getApplication(),
            enabled = false
        )
        notify("All menstrual cycles, symptom logs, and Goddess Health preferences permanently deleted.")
    }

    // -------------------------------------------------------------------------
    // TRAINING & ACTIVE WORKOUT ENGINE
    // -------------------------------------------------------------------------

    fun startWorkout(template: WorkoutTemplateEntity, mode: String, onStarted: () -> Unit) {
        viewModelScope.launch {
            val goals = _state.value.goals
            repository.startWorkoutSession(template, mode, goals.firstTwoWeeksRampUp)
            BeastNotificationHelper.postOngoingWorkoutNotification(
                context = getApplication(),
                workoutTitle = template.title,
                statusLine = "$mode Mode active · Tap to return to your session"
            )
            refreshWidgets()
            onStarted()
        }
    }

    fun updateWorkoutSet(set: WorkoutSetEntity) = viewModelScope.launch {
        repository.dao.updateSet(set.copy(timestamp = System.currentTimeMillis()))
    }

    fun completeSetAndStartRest(set: WorkoutSetEntity, session: WorkoutSessionEntity, restSeconds: Int) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val newCompleted = !set.isCompleted
            repository.dao.updateSet(set.copy(isCompleted = newCompleted, timestamp = now))
            if (newCompleted) {
                repository.dao.updateSession(
                    session.copy(
                        restTimerEndAtMs = now + restSeconds * 1000L,
                        restTimerDurationSec = restSeconds
                    )
                )
            }
        }
    }

    fun setRestTimer(session: WorkoutSessionEntity, durationSec: Int?) = viewModelScope.launch {
        val endAt = if (durationSec != null && durationSec > 0) {
            System.currentTimeMillis() + durationSec * 1000L
        } else null
        repository.dao.updateSession(
            session.copy(
                restTimerEndAtMs = endAt,
                restTimerDurationSec = durationSec ?: session.restTimerDurationSec
            )
        )
    }

    fun addSetToExercise(sessionId: Long, templateSet: WorkoutSetEntity, isWarmup: Boolean = false) {
        viewModelScope.launch {
            val current = repository.dao.getSetsForSessionOnce(sessionId)
                .filter { it.exerciseId == templateSet.exerciseId }
            val nextNum = (current.maxOfOrNull { it.setNumber } ?: 0) + 1
            repository.dao.insertSet(
                templateSet.copy(
                    id = 0,
                    setNumber = nextNum,
                    isWarmup = isWarmup,
                    isCompleted = false,
                    isPr = false,
                    timestamp = System.currentTimeMillis()
                )
            )
        }
    }

    fun addExerciseToActiveSession(sessionId: Long, exercise: ExerciseEntity) {
        viewModelScope.launch {
            val current = repository.dao.getSetsForSessionOnce(sessionId)
            val nextOrder = (current.maxOfOrNull { it.exerciseOrder } ?: -1) + 1
            val sets = (1..2).map { s ->
                WorkoutSetEntity(
                    sessionId = sessionId,
                    exerciseId = exercise.id,
                    exerciseName = exercise.name,
                    primaryMuscle = exercise.primaryMuscle,
                    loadType = exercise.loadType,
                    exerciseOrder = nextOrder,
                    setNumber = s,
                    targetRepMin = 8,
                    targetRepMax = 12,
                    weightKg = 0.0,
                    reps = 10,
                    rir = 2
                )
            }
            repository.dao.insertSets(sets)
            notify("Added ${exercise.name} to workout.")
        }
    }

    fun deleteWorkoutSet(set: WorkoutSetEntity) = viewModelScope.launch {
        repository.dao.deleteSet(set)
    }

    fun duplicateWorkoutSet(set: WorkoutSetEntity) = viewModelScope.launch {
        repository.duplicateWorkoutSet(set)
    }

    fun replaceExerciseInSession(sessionId: Long, oldExerciseId: String, newExercise: ExerciseEntity) = viewModelScope.launch {
        repository.replaceExerciseInSession(sessionId, oldExerciseId, newExercise)
        notify("Swapped exercise to ${newExercise.name}.")
    }

    fun reorderExerciseInSession(sessionId: Long, exerciseId: String, moveUp: Boolean) = viewModelScope.launch {
        repository.reorderExerciseInSession(sessionId, exerciseId, moveUp)
    }

    fun togglePauseWorkout(session: WorkoutSessionEntity) = viewModelScope.launch {
        repository.togglePauseSession(session)
    }

    fun saveSessionNotes(session: WorkoutSessionEntity, notes: String) = viewModelScope.launch {
        repository.dao.updateSession(session.copy(notes = notes))
    }

    fun saveEditedCompletedSession(sessionId: Long, notes: String) = viewModelScope.launch {
        repository.updateCompletedSessionTotals(sessionId, notes)
        notify("Completed workout updated & totals recalculated.")
    }

    fun deleteCompletedSession(sessionId: Long) = viewModelScope.launch {
        repository.deleteCompletedSession(sessionId)
        notify("Workout session deleted cleanly.")
    }

    fun discardActiveDraft(sessionId: Long) = viewModelScope.launch {
        repository.deleteCompletedSession(sessionId)
        BeastNotificationHelper.cancelOngoingWorkoutNotification(getApplication())
        refreshWidgets()
        notify("Draft workout discarded.")
    }

    fun finishActiveWorkout(sessionId: Long, notes: String, onFinished: (WorkoutSessionEntity?) -> Unit) {
        viewModelScope.launch {
            val finished = repository.finishWorkoutSession(sessionId, notes)
            BeastNotificationHelper.cancelOngoingWorkoutNotification(getApplication())
            if (finished != null) {
                repository.evaluateAndUnlockGymAchievements(finished.localDate)
                val existingAttendance = repository.dao.getGymAttendanceOnce()
                val alreadyLoggedForSession = existingAttendance.any {
                    it.linkedSessionId == finished.id || it.localDate == finished.localDate
                }
                if (!alreadyLoggedForSession) {
                    _state.update { it.copy(pendingAttendanceSuggestion = finished) }
                }
            }
            refreshWidgets()
            onFinished(finished)
            if (finished != null) {
                notify("Workout saved! ${finished.totalWorkingSets} sets • ${finished.totalVolumeKg.roundToInt()} kg tonnage.")
            }
        }
    }

    fun addCustomExercise(exercise: ExerciseEntity) = viewModelScope.launch {
        repository.dao.upsertExercise(exercise)
        notify("Added ${exercise.name} to Exercise Library.")
    }

    fun logCardio(activity: String, durationMin: Int, distanceKm: Double?, intensity: String, avgHr: Int?, notes: String) {
        viewModelScope.launch {
            val today = DateUtils.todayIso()
            repository.dao.insertCardioSession(
                CardioSessionEntity(
                    localDate = today,
                    activityType = activity,
                    durationMin = durationMin,
                    distanceKm = distanceKm,
                    intensity = intensity,
                    avgHr = avgHr,
                    notes = notes
                )
            )
            repository.awardXpOnce("xp_cardio_$today", today, "Recovery", 20, "Logged $activity ($durationMin min)")
            repository.dao.upsertHabitLog(HabitLogEntity(localDate = today, habitKey = "workout_or_recovery", isCompleted = true))
            notify("Cardio / mobility session logged.")
        }
    }

    fun deleteCardio(session: CardioSessionEntity) = viewModelScope.launch {
        repository.dao.deleteCardioSession(session)
    }

    // -------------------------------------------------------------------------
    // NUTRITION, FOODS, TEMPLATES & GROCERIES
    // -------------------------------------------------------------------------

    fun logFood(food: FoodItemEntity, mealCategory: String, quantity: Double, isRaw: Boolean, dateIso: String = DateUtils.todayIso()) {
        viewModelScope.launch {
            repository.logFoodItem(food, mealCategory, quantity, isRaw, dateIso)
            notify("Logged ${food.name}.")
        }
    }

    fun deleteFoodLog(log: FoodLogEntity) = viewModelScope.launch {
        repository.dao.deleteFoodLog(log)
    }

    fun toggleFoodFavourite(food: FoodItemEntity) = viewModelScope.launch {
        repository.dao.upsertFood(food.copy(isFavourite = !food.isFavourite))
    }

    fun saveCustomFood(food: FoodItemEntity) = viewModelScope.launch {
        repository.dao.upsertFood(food)
        notify("Saved ${food.name} to Indian Food Database.")
    }

    fun saveRecipe(recipe: RecipeEntity) = viewModelScope.launch {
        repository.dao.upsertRecipe(recipe.copy(updatedAt = System.currentTimeMillis()))
        notify("Saved recipe: ${recipe.name}.")
    }

    fun deleteRecipe(recipe: RecipeEntity) = viewModelScope.launch {
        repository.dao.deleteRecipe(recipe)
        notify("Deleted recipe: ${recipe.name}.")
    }

    fun logRecipe(recipe: RecipeEntity, servings: Double = 1.0, mealCategory: String = recipe.mealCategory, dateIso: String = DateUtils.todayIso()) {
        viewModelScope.launch {
            repository.logRecipe(recipe, servings, mealCategory, dateIso)
            notify("Logged ${recipe.name} (${servings} srv).")
        }
    }

    fun logMealTemplate(template: MealTemplateEntity, dateIso: String = DateUtils.todayIso()) {
        viewModelScope.launch {
            repository.logMealTemplate(template, dateIso)
            notify("Logged ${template.name} (+${template.totalProteinG.roundToInt()}g protein).")
        }
    }

    fun copyYesterdayMeals(dateIso: String = DateUtils.todayIso()) {
        viewModelScope.launch {
            val count = repository.copyYesterdayMeals(dateIso)
            if (count > 0) notify("Copied $count food item(s) from yesterday.")
            else notify("No meals logged yesterday to copy.")
        }
    }

    fun upsertGroceryItem(item: GroceryItemEntity) = viewModelScope.launch {
        repository.dao.upsertGroceryItem(item)
    }

    fun deleteGroceryItem(item: GroceryItemEntity) = viewModelScope.launch {
        repository.dao.deleteGroceryItem(item)
    }

    fun toggleApplianceOwned(item: KitchenApplianceEntity) = viewModelScope.launch {
        repository.dao.upsertKitchenAppliance(item.copy(isOwned = !item.isOwned))
    }

    // -------------------------------------------------------------------------
    // BODY MEASUREMENTS, INBODY, PROGRESS PHOTOS & ROADMAP
    // -------------------------------------------------------------------------

    fun logMeasurement(m: BodyMeasurementEntity) = viewModelScope.launch {
        repository.dao.insertMeasurement(m)
        notify("Measurement saved for ${DateUtils.shortDate(m.localDate)}.")
    }

    fun deleteMeasurement(m: BodyMeasurementEntity) = viewModelScope.launch {
        repository.dao.deleteMeasurement(m)
    }

    fun saveInBodyReport(report: InBodyReportEntity) = viewModelScope.launch {
        repository.dao.insertInBodyReport(report)
        notify("InBody report saved (${report.testDate}).")
    }

    fun attachInBodyPhoto(uri: Uri, onSaved: (String) -> Unit) = viewModelScope.launch {
        val path = withContext(Dispatchers.IO) {
            BackupExportManager.saveCompressedPrivatePhoto(getApplication(), uri, folder = "inbody_scans")
        }
        if (path != null) {
            onSaved(path)
            notify("InBody scan photo attached privately.")
        } else {
            notify("Could not save scan photo.")
        }
    }

    fun deleteInBodyReport(report: InBodyReportEntity) = viewModelScope.launch {
        report.photoPath?.let { path -> runCatching { java.io.File(path).delete() } }
        repository.dao.deleteInBodyReport(report)
    }

    fun addProgressPhoto(uri: Uri, pose: String, weightKg: Double?, waistCm: Double?, notes: String) {
        viewModelScope.launch {
            val path = BackupExportManager.saveCompressedPrivatePhoto(getApplication(), uri)
            if (path != null) {
                repository.dao.insertProgressPhoto(
                    ProgressPhotoEntity(
                        localDate = DateUtils.todayIso(),
                        pose = pose,
                        filePath = path,
                        weightKg = weightKg,
                        waistCm = waistCm,
                        notes = notes
                    )
                )
                notify("Private progress photo saved locally.")
            } else {
                notify("Could not save photo. Try another image.")
            }
        }
    }

    fun deleteProgressPhoto(photo: ProgressPhotoEntity) = viewModelScope.launch {
        runCatching { java.io.File(photo.filePath).delete() }
        repository.dao.deleteProgressPhoto(photo)
        notify("Progress photo deleted.")
    }

    fun toggleRoadmapMilestone(m: RoadmapMilestoneEntity) = viewModelScope.launch {
        val nowDone = !m.isCompleted
        repository.dao.upsertRoadmapMilestone(
            m.copy(
                isCompleted = nowDone,
                completedDate = if (nowDone) DateUtils.todayIso() else ""
            )
        )
    }

    // -------------------------------------------------------------------------
    // HYDRATION, STEPS, SLEEP, RECOVERY, HABITS, SUPPLEMENTS, CHALLENGES
    // -------------------------------------------------------------------------

    fun addWater(amountMl: Int, dateIso: String = DateUtils.todayIso()) = viewModelScope.launch {
        if (amountMl <= 0) return@launch
        repository.dao.insertWaterLog(WaterLogEntity(localDate = dateIso, amountMl = amountMl))
        val total = repository.dao.getWaterLogsOnce().filter { it.localDate == dateIso }.sumOf { it.amountMl }
        val target = _state.value.goals.waterTargetMl
        // No XP rewards for excess water; award once on reaching healthy target
        if (total >= target) {
            repository.awardXpOnce("xp_water_$dateIso", dateIso, "Hydration", 10, "Hit hydration target on $dateIso")
            repository.dao.upsertHabitLog(HabitLogEntity(localDate = dateIso, habitKey = "hydration", isCompleted = true))
        }
        notify("+${amountMl} ml water logged (Total: ${total} ml).")
    }

    fun saveSteps(steps: Int, dateIso: String = DateUtils.todayIso(), notes: String = "") = viewModelScope.launch {
        repository.dao.upsertStepLog(StepLogEntity(localDate = dateIso, steps = max(0, steps), notes = notes))
        if (steps >= _state.value.goals.stepsTarget) {
            repository.awardXpOnce("xp_steps_$dateIso", dateIso, "Steps", 15, "Hit $steps steps on $dateIso")
            repository.dao.upsertHabitLog(HabitLogEntity(localDate = dateIso, habitKey = "steps_target", isCompleted = true))
        }
        notify("Steps updated: $steps.")
    }

    fun logSleep(bedTime: String, wakeTime: String, durationHours: Double, quality: Int, notes: String, dateIso: String = DateUtils.todayIso()) {
        viewModelScope.launch {
            repository.dao.insertSleepLog(
                SleepLogEntity(
                    localDate = dateIso,
                    bedTime = bedTime,
                    wakeTime = wakeTime,
                    durationHours = durationHours,
                    qualityRating = quality.coerceIn(1, 5),
                    notes = notes
                )
            )
            if (durationHours >= _state.value.goals.sleepHoursTarget) {
                repository.awardXpOnce("xp_sleep_$dateIso", dateIso, "Sleep", 20, "Slept ${durationHours}h on $dateIso")
                repository.dao.upsertHabitLog(HabitLogEntity(localDate = dateIso, habitKey = "sleep_target", isCompleted = true))
            }
            notify("Sleep logged: ${durationHours}h.")
        }
    }

    fun deleteSleep(log: SleepLogEntity) = viewModelScope.launch {
        repository.dao.deleteSleepLog(log)
    }

    fun saveRecovery(energy: Int, soreness: Int, stress: Int, restingHr: Int?, isPlannedRest: Boolean, note: String, dateIso: String = DateUtils.todayIso()) {
        viewModelScope.launch {
            repository.dao.upsertRecoveryLog(
                RecoveryLogEntity(
                    localDate = dateIso,
                    energyRating = energy,
                    sorenessRating = soreness,
                    stressRating = stress,
                    restingHr = restingHr,
                    isPlannedOrMedicalRest = isPlannedRest,
                    readinessNote = note
                )
            )
            if (isPlannedRest) {
                repository.awardXpOnce("xp_recovery_$dateIso", dateIso, "Recovery", 20, "Honored planned/medical rest day")
            }
            notify("Recovery check-in saved.")
        }
    }

    fun toggleHabit(habitKey: String, completed: Boolean, dateIso: String = DateUtils.todayIso()) = viewModelScope.launch {
        repository.dao.upsertHabitLog(
            HabitLogEntity(localDate = dateIso, habitKey = habitKey, isCompleted = completed)
        )
        if (completed && habitKey == "meal_prep") {
            repository.awardXpOnce("xp_prep_$dateIso", dateIso, "Meal Prep", 10, "Completed meal prep on $dateIso")
        }
    }

    fun logSupplementTaken(supplement: SupplementEntity, dateIso: String = DateUtils.todayIso()) = viewModelScope.launch {
        repository.dao.insertSupplementLog(
            SupplementLogEntity(localDate = dateIso, supplementId = supplement.id, supplementName = supplement.name, taken = true)
        )
        if (supplement.remainingServings > 0) {
            repository.dao.upsertSupplement(supplement.copy(remainingServings = supplement.remainingServings - 1))
        }
        if ("creatine" in supplement.name.lowercase()) {
            repository.dao.upsertHabitLog(HabitLogEntity(localDate = dateIso, habitKey = "creatine", isCompleted = true))
        }
        notify("Logged ${supplement.name}.")
    }

    fun saveSupplement(supplement: SupplementEntity) = viewModelScope.launch {
        repository.dao.upsertSupplement(supplement)
        notify("Supplement saved.")
    }

    fun deleteSupplement(supplement: SupplementEntity) = viewModelScope.launch {
        repository.dao.deleteSupplement(supplement)
    }

    fun toggleChallenge(challenge: ChallengeEntity) = viewModelScope.launch {
        val activating = !challenge.isActive
        repository.dao.upsertChallenge(
            challenge.copy(
                isActive = activating,
                startDate = if (activating && challenge.startDate.isBlank()) DateUtils.todayIso() else challenge.startDate
            )
        )
    }

    fun advanceChallengeDay(challenge: ChallengeEntity) = viewModelScope.launch {
        val next = (challenge.completedDays + 1).coerceAtMost(challenge.durationDays)
        repository.dao.upsertChallenge(
            challenge.copy(completedDays = next, isCompleted = next >= challenge.durationDays)
        )
        if (next >= challenge.durationDays) {
            notify("Challenge completed: ${challenge.title}!")
        }
    }

    // -------------------------------------------------------------------------
    // FINANCE, SCHEDULE, ACTION PLAN, REVIEWS & BACKUP
    // -------------------------------------------------------------------------

    fun addExpense(item: String, category: String, quantity: String, amountInr: Double, isRecurring: Boolean, payerType: String, notes: String, dateIso: String = DateUtils.todayIso()) {
        viewModelScope.launch {
            repository.dao.insertExpense(
                ExpenseEntity(
                    localDate = dateIso,
                    item = item,
                    category = category,
                    quantity = quantity,
                    amountInr = amountInr,
                    isRecurring = isRecurring,
                    payerType = payerType,
                    notes = notes
                )
            )
            notify("Expense logged: ₹${amountInr.roundToInt()} ($item).")
        }
    }

    fun deleteExpense(expense: ExpenseEntity) = viewModelScope.launch {
        repository.dao.deleteExpense(expense)
    }

    fun saveMonthlyBudget(monthlyFitnessBudgetInr: Double, totalAvailableInr: Double, essentialExpensesInr: Double) {
        viewModelScope.launch {
            val today = DateUtils.todayIso()
            repository.dao.upsertBudget(
                BudgetEntity(
                    monthKey = DateUtils.monthKey(today),
                    monthlyFitnessBudgetInr = monthlyFitnessBudgetInr,
                    totalAvailableInr = totalAvailableInr,
                    essentialExpensesInr = essentialExpensesInr
                )
            )
            val p = _state.value.profile
            repository.dao.upsertProfile(
                p.copy(
                    monthlyFitnessBudgetInr = monthlyFitnessBudgetInr,
                    totalAvailableMonthlyInr = totalAvailableInr,
                    essentialExpensesMonthlyInr = essentialExpensesInr
                )
            )
            notify("Monthly budget updated.")
        }
    }

    fun saveScheduleBlock(block: ScheduleBlockEntity) = viewModelScope.launch {
        repository.dao.upsertScheduleBlock(block)
        notify("Schedule block saved.")
    }

    fun deleteScheduleBlock(block: ScheduleBlockEntity) = viewModelScope.launch {
        repository.dao.deleteScheduleBlock(block)
    }

    fun toggleActionPlanTask(task: ActionPlanTaskEntity) = viewModelScope.launch {
        repository.dao.upsertActionPlanTask(task.copy(isCompleted = !task.isCompleted))
    }

    fun runWeeklyReview() = viewModelScope.launch {
        repository.generateWeeklyReview(DateUtils.todayIso())
        notify("Automatic Weekly Review generated from real logged data.")
    }

    fun updateWeeklyReviewDecision(review: WeeklyReviewEntity, status: String) = viewModelScope.launch {
        if (status == "ACCEPTED") {
            val s = _state.value
            val activeDiet = s.profile.dietaryPreference
            val activeAllergies = s.personalizationProfile?.allergiesCsv ?: ""
            val activeSafety = s.personalizationProfile?.safetyFlagsCsv ?: ""
            val effectiveAge = s.personalizationProfile?.dateOfBirthIso?.let {
                PersonalizationEngine.computeAgeFromDob(it)
            } ?: s.profile.age
            val audit = LegacyDataReconciler.auditHistoricalWeeklyReview(
                review = review,
                ageYears = effectiveAge,
                activeSafetyFlagsCsv = activeSafety,
                dietaryPreference = activeDiet,
                allergiesCsv = activeAllergies
            )
            if (audit.blocksPlanAcceptance) {
                notify("Blocked: historical weekly review conflicts with your active safety or dietary settings.")
                return@launch
            }
        }
        repository.dao.upsertWeeklyReview(review.copy(decisionStatus = status))
        notify("Review marked as $status.")
    }

    // -------------------------------------------------------------------------
    // BEAST COACH (OFFLINE RULE-BASED + OPTIONAL GEMINI AI LOGIC)
    // -------------------------------------------------------------------------

    fun buildCoachSnapshot(): CoachContextSnapshot {
        val s = _state.value
        val today = DateUtils.todayIso()
        val weekStart = DateUtils.weekStartMondayIso(today)
        val monthKey = DateUtils.monthKey(today)

        val todayFood = s.foodLogs.filter { it.localDate == today }
        val todayCal = todayFood.sumOf { it.kcal }
        val todayProt = todayFood.sumOf { it.proteinG }
        val todayWater = s.waterLogs.filter { it.localDate == today }.sumOf { it.amountMl }
        val todaySteps = s.stepLogs.find { it.localDate == today }?.steps ?: 0

        val last7Sleep = s.sleepLogs.take(7)
        val avgSleep = if (last7Sleep.isNotEmpty()) last7Sleep.map { it.durationHours }.average() else null

        val datedWeights = s.measurements.mapNotNull { m -> m.weightKg?.let { m.localDate to it } }
        val latestWeight = datedWeights.firstOrNull()?.second
        val rolling7 = BeastCalculations.rolling7DayAverage(datedWeights, today)
        val prev7 = BeastCalculations.rolling7DayAverage(datedWeights, DateUtils.addDays(today, -7))
        val latestWaist = s.measurements.firstOrNull { it.waistCm != null }?.waistCm

        val weekWorkouts = s.sessions.count { it.isCompleted && it.localDate >= weekStart }
        val monthPersonalSpend = s.expenses
            .filter { it.localDate.startsWith(monthKey) && it.payerType == "Personal" }
            .sumOf { it.amountInr }

        val discipline = computeCurrentWeekDiscipline(s)
        val latestInBody = s.inBodyReports.firstOrNull()
        val pers = s.personalizationProfile
        val womensPrefs = s.womensWellnessPreferences
        val latestSymptom = s.wellnessSymptomLogs.firstOrNull { it.localDate == today }
            ?: s.wellnessSymptomLogs.firstOrNull()
        val offlineReadiness = if (womensPrefs?.moduleEnabled == true && latestSymptom != null) {
            WomensHealthEngine.buildAdaptiveTrainingRecommendation(latestSymptom, womensPrefs).headline
        } else null
        // Privacy gate: NEVER attach menstrual/reproductive summary to Gemini unless user separately enabled shareWithAiConsent
        val consentedAiWellness = if (womensPrefs?.moduleEnabled == true && womensPrefs.shareWithAiConsent) {
            offlineReadiness
        } else null

        return CoachContextSnapshot(
            userName = pers?.preferredName?.ifBlank { s.profile.name }?.ifBlank { "Athlete" } ?: s.profile.name.ifBlank { "Athlete" },
            todayCalories = todayCal,
            calorieTarget = s.goals.dailyCalories,
            todayProteinG = todayProt,
            proteinMinG = s.goals.proteinMinG,
            proteinTargetG = s.goals.proteinTargetG,
            todayWaterMl = todayWater,
            waterTargetMl = s.goals.waterTargetMl,
            todaySteps = todaySteps,
            stepsTarget = s.goals.stepsTarget,
            recentAvgSleepHours = avgSleep,
            latestWeightKg = latestWeight,
            rolling7dWeightKg = rolling7,
            prev7dWeightKg = prev7,
            latestWaistCm = latestWaist,
            workoutsThisWeek = weekWorkouts,
            workoutsTarget = s.goals.weeklyLiftingDaysTarget,
            disciplineScore = discipline.score,
            disciplineLabel = discipline.classification,
            monthSpentInr = monthPersonalSpend,
            monthlyBudgetInr = s.profile.monthlyFitnessBudgetInr,
            disposableIncomeInr = BeastCalculations.disposableIncomeInr(
                s.profile.totalAvailableMonthlyInr,
                s.profile.essentialExpensesMonthlyInr
            ),
            latestVisceralFat = latestInBody?.visceralFatLevel,
            latestWhr = latestInBody?.waistHipRatio,
            prCount = s.personalRecords.size,
            isFirstTwoWeeksRampUp = s.goals.firstTwoWeeksRampUp,
            transformationPath = pers?.transformationPath ?: "FOUNDATION",
            primaryGoal = pers?.primaryGoal ?: "GENERAL_FITNESS",
            dietaryPreference = s.profile.dietaryPreference.ifBlank { "Vegetarian" },
            allergiesCsv = pers?.allergiesCsv?.ifBlank { s.profile.allergies } ?: s.profile.allergies,
            trainingLocation = pers?.trainingLocation ?: "GYM",
            injuriesCsv = pers?.injuriesRestrictionsCsv?.ifBlank { s.profile.injuries } ?: s.profile.injuries,
            safetyFlagsCsv = pers?.safetyFlagsCsv.orEmpty(),
            physiologicalSexForEquations = pers?.physiologicalSexForEquations
                ?: PersonalizationEngine.SEX_EQ_UNSPECIFIED,
            offlineSymptomReadinessNote = offlineReadiness,
            consentedAiWellnessSummary = consentedAiWellness
        )
    }

    fun computeCurrentWeekDiscipline(s: BeastAppState = _state.value): BeastCalculations.DisciplineResult {
        val today = DateUtils.todayIso()
        val weekStart = DateUtils.weekStartMondayIso(today)
        val monthKey = DateUtils.monthKey(today)

        val workoutsDone = s.sessions.count { it.isCompleted && it.localDate >= weekStart }
        val foodByDay = s.foodLogs.filter { it.localDate >= weekStart }.groupBy { it.localDate }
        val proteinDaysHit = foodByDay.values.count { logs -> logs.sumOf { it.proteinG } >= s.goals.proteinMinG }
        val weekSleep = s.sleepLogs.filter { it.localDate >= weekStart }
        val sleepHit = weekSleep.count { it.durationHours >= s.goals.sleepHoursTarget }
        val weekSteps = s.stepLogs.filter { it.localDate >= weekStart }
        val stepsHit = weekSteps.count { it.steps >= s.goals.stepsTarget }
        val monthSpend = s.expenses.filter { it.localDate.startsWith(monthKey) && it.payerType == "Personal" }.sumOf { it.amountInr }
        val withinBudget = if (s.profile.monthlyFitnessBudgetInr > 0) monthSpend <= s.profile.monthlyFitnessBudgetInr else true

        val activeDates = buildSet {
            foodByDay.keys.forEach { add(it) }
            weekSleep.forEach { add(it.localDate) }
            weekSteps.forEach { add(it.localDate) }
            s.sessions.filter { it.isCompleted && it.localDate >= weekStart }.forEach { add(it.localDate) }
        }

        return BeastCalculations.computeWeeklyDiscipline(
            workoutsCompleted = workoutsDone,
            workoutsTarget = s.goals.weeklyLiftingDaysTarget,
            proteinDaysHit = proteinDaysHit,
            proteinDaysEligible = max(1, foodByDay.size),
            sleepDaysHit = sleepHit,
            sleepDaysEligible = max(1, weekSleep.size),
            stepsDaysHit = stepsHit,
            stepsDaysEligible = max(1, weekSteps.size),
            calorieLogDays = foodByDay.size,
            calorieDaysEligible = DateUtils.dayOfWeekMon1Sun7(today),
            withinBudget = withinBudget,
            totalDaysWithAnyLog = activeDates.size
        )
    }

    fun aiRequestsUsedToday(settings: AppSettingsEntity = _state.value.settings): Int {
        val today = DateUtils.todayIso()
        return if (settings.aiDailyRequestDate == today) settings.aiDailyRequestCount else 0
    }

    fun askCoach(question: String, useGeminiIfEnabled: Boolean) {
        val trimmed = question.trim()
        if (trimmed.isEmpty()) return

        viewModelScope.launch {
            repository.dao.insertCoachMessage(
                CoachMessageEntity(role = "user", content = trimmed, engine = "USER")
            )
            val snapshot = buildCoachSnapshot()
            val settings = _state.value.settings

            if (useGeminiIfEnabled && settings.aiCoachEnabled && settings.aiConsentGranted) {
                // Cost & Abuse Protection: 5-second cooldown + daily client-side quota cap
                val now = System.currentTimeMillis()
                val today = DateUtils.todayIso()
                val usedToday = if (settings.aiDailyRequestDate == today) settings.aiDailyRequestCount else 0
                if (now - lastAiCallAtMs < 5_000L) {
                    _coachUiState.value = CoachUiState.Error("Please wait 5 seconds between Gemini requests (cooldown protection).")
                    return@launch
                }
                if (usedToday >= settings.aiDailyCap) {
                    val offlineFallback = coachEngine.askOfflineCoach(trimmed, snapshot)
                    repository.dao.insertCoachMessage(
                        CoachMessageEntity(
                            role = "assistant",
                            content = "Daily Gemini cap (${settings.aiDailyCap}/day) reached for cost protection. Answered via Offline Beast Coach:\n\n$offlineFallback",
                            engine = "OFFLINE_RULES"
                        )
                    )
                    _coachUiState.value = CoachUiState.Idle
                    notify("Daily Gemini quota reached — answered with Offline Coach.")
                    return@launch
                }

                lastAiCallAtMs = now
                _coachUiState.value = CoachUiState.Loading
                try {
                    val reply = coachEngine.askGeminiStream(
                        question = trimmed,
                        snapshot = snapshot,
                        shareSummaryLogs = settings.aiShareSummaryLogs,
                        onChunk = { partial ->
                            _coachUiState.value = CoachUiState.Streaming(partial)
                        }
                    )
                    if (reply.isNotBlank()) {
                        repository.dao.insertCoachMessage(
                            CoachMessageEntity(role = "assistant", content = reply, engine = "GEMINI_AI")
                        )
                        repository.dao.upsertSettings(
                            settings.copy(
                                aiDailyRequestDate = today,
                                aiDailyRequestCount = usedToday + 1,
                                updatedAt = System.currentTimeMillis()
                            )
                        )
                        _coachUiState.value = CoachUiState.Idle
                    } else {
                        _coachUiState.value = CoachUiState.Error("Gemini returned an empty response. You can retry or switch to Offline Coach.")
                    }
                } catch (e: TimeoutCancellationException) {
                    Log.e(TAG, "Gemini AI timed out after fallback", e)
                    _coachUiState.value = CoachUiState.Error("Gemini AI timed out. Check connection or switch to Offline Beast Coach.")
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e(TAG, "Gemini AI call failed", e)
                    _coachUiState.value = CoachUiState.Error(
                        "Gemini AI unavailable: ${e.localizedMessage ?: "Network/App Check error"}. Your core app & Offline Coach remain 100% functional."
                    )
                }
            } else {
                val offlineReply = coachEngine.askOfflineCoach(trimmed, snapshot)
                repository.dao.insertCoachMessage(
                    CoachMessageEntity(role = "assistant", content = offlineReply, engine = "OFFLINE_RULES")
                )
                _coachUiState.value = CoachUiState.Idle
            }
        }
    }

    fun clearCoachHistory() = viewModelScope.launch {
        repository.dao.clearCoachMessages()
        _coachUiState.value = CoachUiState.Idle
        notify("Coach conversation cleared.")
    }

    // -------------------------------------------------------------------------
    // NATIVE WORKMANAGER REMINDERS & OPTIONAL HEALTH CONNECT
    // -------------------------------------------------------------------------

    fun updateReminderConfig(config: ReminderConfigEntity) = viewModelScope.launch {
        val updated = config.copy(updatedAt = System.currentTimeMillis())
        repository.dao.upsertReminderConfig(updated)
        val masterEnabled = _state.value.settings.remindersEnabled
        if (masterEnabled && updated.enabled) {
            BeastReminderScheduler.scheduleSingleReminder(getApplication(), updated)
            notify("Scheduled: ${updated.title} (${String.format(java.util.Locale.US, "%02d:%02d", updated.hourOfDay, updated.minute)}).")
        } else {
            BeastReminderScheduler.scheduleSingleReminder(getApplication(), updated.copy(enabled = false))
            notify("Reminder paused: ${updated.title}.")
        }
    }

    fun setMasterRemindersEnabled(enabled: Boolean) = viewModelScope.launch {
        val cur = _state.value.settings
        repository.dao.upsertSettings(cur.copy(remindersEnabled = enabled, updatedAt = System.currentTimeMillis()))
        val configs = repository.dao.getReminderConfigsOnce()
        BeastReminderScheduler.syncAllReminders(getApplication(), enabled, configs)
        notify(if (enabled) "Native reminders enabled." else "All scheduled reminders paused.")
    }

    fun sendTestNotification() {
        val posted = BeastNotificationHelper.postReminderNotification(
            context = getApplication(),
            notificationId = 9001,
            title = "Project Beast Mode Active",
            message = "Your local reminders are working cleanly. Stay consistent!"
        )
        notify(if (posted) "Test notification sent!" else "Grant notification permission in Android settings first.")
    }

    fun syncHealthConnect(onFinished: (BeastHealthConnectManager.SyncSummary) -> Unit = {}) = viewModelScope.launch {
        val summary = withContext(Dispatchers.IO) {
            BeastHealthConnectManager.syncLast7Days(getApplication(), repository.dao)
        }
        val cur = _state.value.settings
        repository.dao.upsertSettings(
            cur.copy(
                lastHealthConnectSyncMs = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
        )
        refreshWidgets()
        notify(summary.message)
        onFinished(summary)
    }

    // -------------------------------------------------------------------------
    // PROJECT BEAST MODE 2.0 — ASCENSION ACTIONS
    // -------------------------------------------------------------------------

    fun completeMonthlyReview(monthKey: String) = viewModelScope.launch {
        val today = DateUtils.todayIso()
        val key = "xp_monthly_review_$monthKey"
        val alreadyAwarded = repository.dao.getXpTransactionsOnce().any { it.eventKey == key }
        repository.awardXpOnce(
            eventKey = key,
            localDate = today,
            category = "Review",
            xpAmount = 100,
            description = "Completed Monthly Beast Mode Wrapped review ($monthKey)"
        )
        refreshWidgets()
        notify(if (!alreadyAwarded) "+100 XP awarded for $monthKey Monthly Review!" else "Monthly Review XP for $monthKey was already claimed.")
    }

    fun completeComebackProtocol(missedDays: Int, chosenMode: String) = viewModelScope.launch {
        val today = DateUtils.todayIso()
        repository.dao.upsertComebackEvent(
            ComebackEventEntity(
                triggeredDate = today,
                missedDays = missedDays,
                chosenMode = chosenMode,
                completedDate = today,
                xpAwarded = 50,
                notes = "Returned cleanly via $chosenMode Mode"
            )
        )
        repository.awardXpOnce(
            eventKey = "xp_comeback_$today",
            localDate = today,
            category = "Comeback",
            xpAmount = 50,
            description = "Completed Comeback Protocol ($chosenMode Mode)"
        )
        repository.unlockAchievement("ach_comeback", today)
        refreshWidgets()
        notify("Welcome back! Comeback Protocol logged (+50 XP, 'The Comeback' unlocked).")
    }

    fun updateMissionOverride(
        localDate: String,
        missionKey: String,
        category: String,
        status: String,
        customTitle: String,
        customXp: Int
    ) = viewModelScope.launch {
        repository.dao.upsertMissionOverride(
            DailyMissionOverrideEntity(
                localDate = localDate,
                missionKey = missionKey,
                category = category,
                status = status,
                customTitle = customTitle,
                customXp = customXp,
                rescheduledToDate = if (status == "RESCHEDULED") DateUtils.todayIso() else ""
            )
        )
        if (status == "COMPLETED" && missionKey.startsWith("custom_")) {
            repository.awardXpOnce(
                eventKey = "xp_custom_mission_${localDate}_$missionKey",
                localDate = localDate,
                category = "Mission",
                xpAmount = customXp.coerceIn(5, 30),
                description = "Completed custom mission: $customTitle"
            )
        }
        refreshWidgets()
    }

    fun saveVisionBoardItem(item: VisionBoardItemEntity) = viewModelScope.launch {
        repository.dao.upsertVisionBoardItem(item)
        notify("Saved to your private Vision Board.")
    }

    fun addVisionBoardPhoto(sourceUri: Uri, title: String) = viewModelScope.launch {
        val path = withContext(Dispatchers.IO) {
            BackupExportManager.saveCompressedPrivatePhoto(getApplication(), sourceUri, folder = "vision_board")
        }
        if (path != null) {
            repository.dao.upsertVisionBoardItem(
                VisionBoardItemEntity(
                    itemType = "IMAGE",
                    title = title,
                    imagePath = path
                )
            )
            notify("Private Vision Board image saved locally.")
        } else {
            notify("Could not import image.")
        }
    }

    fun deleteVisionBoardItem(item: VisionBoardItemEntity) = viewModelScope.launch {
        repository.dao.deleteVisionBoardItem(item)
        notify("Vision Board item removed.")
    }

    fun saveJournalEntry(entry: JournalEntryEntity) = viewModelScope.launch {
        repository.dao.upsertJournalEntry(entry)
        repository.awardXpOnce(
            eventKey = "xp_journal_${entry.localDate}_${entry.entryType}",
            localDate = entry.localDate,
            category = "Journal",
            xpAmount = 15,
            description = "Logged ${entry.entryType.lowercase()} Future-Self Journal reflection"
        )
        refreshWidgets()
        notify("Private journal entry saved (+15 XP).")
    }

    fun deleteJournalEntry(entry: JournalEntryEntity) = viewModelScope.launch {
        repository.dao.deleteJournalEntry(entry)
        notify("Journal entry deleted.")
    }

    fun logCustomParsedFood(
        foodName: String,
        mealCategory: String,
        kcal: Double,
        proteinG: Double,
        carbsG: Double,
        fatG: Double,
        fibreG: Double,
        notes: String
    ) = viewModelScope.launch {
        val today = DateUtils.todayIso()
        repository.dao.insertFoodLog(
            FoodLogEntity(
                localDate = today,
                mealCategory = mealCategory,
                foodId = "custom_quick",
                foodName = foodName,
                quantityAmount = 1.0,
                unitLabel = "serving",
                gramsEquivalent = 100.0,
                isRawEntry = false,
                kcal = kcal,
                proteinG = proteinG,
                carbsG = carbsG,
                fatG = fatG,
                fibreG = fibreG,
                costInr = 0.0,
                isHousehold = true,
                notes = notes
            )
        )
        refreshWidgets()
        notify("Logged $foodName (${kcal.roundToInt()} kcal, ${proteinG.roundToInt()}g P).")
    }

    fun analyzeMealPhotoWithAi(
        sourceUri: Uri,
        onResult: (BeastCoachEngine.MealPhotoEstimate) -> Unit,
        onError: (String) -> Unit
    ) = viewModelScope.launch {
        val settings = _state.value.settings
        if (!settings.aiMealPhotoEnabled || !settings.aiMealPhotoConsent) {
            onError("Enable AI Meal Photo Analysis and accept consent in Settings first.")
            return@launch
        }
        val today = DateUtils.todayIso()
        val used = if (settings.aiDailyRequestDate == today) settings.aiDailyRequestCount else 0
        if (used >= settings.aiDailyCap) {
            onError("Daily AI request cap (${settings.aiDailyCap}/day) reached. Log food manually or try tomorrow.")
            return@launch
        }
        try {
            val bitmap = withContext(Dispatchers.IO) {
                getApplication<Application>().contentResolver.openInputStream(sourceUri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            } ?: run {
                onError("Could not read selected meal image.")
                return@launch
            }
            val estimate = withContext(Dispatchers.IO) {
                coachEngine.analyzeMealPhoto(bitmap)
            }
            repository.dao.upsertSettings(
                settings.copy(
                    aiDailyRequestDate = today,
                    aiDailyRequestCount = used + 1,
                    updatedAt = System.currentTimeMillis()
                )
            )
            onResult(estimate)
        } catch (e: Exception) {
            onError("AI meal estimate unavailable: ${e.localizedMessage ?: "Network/App Check error"}. You can log manually anytime.")
        }
    }

    // -------------------------------------------------------------------------
    // CULT COMMAND CENTRE — MEMBERSHIP, ATTENDANCE, CLASSES, EQUIPMENT & TRAINER JOURNAL
    // -------------------------------------------------------------------------

    fun saveCultMembership(membership: CultMembershipEntity) = viewModelScope.launch {
        repository.dao.upsertCultMembership(membership.copy(id = 1, updatedAt = System.currentTimeMillis()))
        refreshWidgets()
        notify("Cult membership saved locally.")
    }

    /**
     * Syncs Cult membership purchase cost into Fitness Finance while strictly preventing duplicates
     * by updating/reusing `linkedExpenseId`.
     */
    fun syncCultMembershipToFinance() = viewModelScope.launch {
        val m = repository.dao.getCultMembershipOnce()
        if (m == null || m.purchasePriceInr <= 0.0) {
            notify("Enter your actual membership purchase price first before syncing to Fitness Finance.")
            return@launch
        }
        val existingExpenses = repository.dao.getExpensesOnce()
        val linked = m.linkedExpenseId?.let { id -> existingExpenses.firstOrNull { it.id == id } }
        val date = m.purchaseDate.ifBlank { m.activationDate.ifBlank { DateUtils.todayIso() } }
        val label = "Cult Membership — ${m.membershipType.ifBlank { "Gym Plan" }}"
        if (linked != null) {
            repository.dao.insertExpense(
                linked.copy(
                    localDate = date,
                    item = label,
                    category = "Gym Membership",
                    amountInr = m.purchasePriceInr,
                    notes = "Linked from Cult Command Centre (no duplicate)"
                )
            )
            notify("Updated linked Cult membership expense in Fitness Finance (no duplicate created).")
        } else {
            val newId = repository.dao.insertExpense(
                ExpenseEntity(
                    localDate = date,
                    item = label,
                    category = "Gym Membership",
                    quantity = "1 plan",
                    amountInr = m.purchasePriceInr,
                    isRecurring = false,
                    payerType = "Personal",
                    notes = "Synced from Cult Command Centre"
                )
            )
            repository.dao.upsertCultMembership(m.copy(linkedExpenseId = newId, updatedAt = System.currentTimeMillis()))
            notify("Recorded ₹${m.purchasePriceInr.roundToInt()} Cult membership in Fitness Finance.")
        }
        refreshWidgets()
    }

    fun checkInLocalGym(gymLocation: String, visitType: String = "STRENGTH", notes: String = "") = viewModelScope.launch {
        val today = DateUtils.todayIso()
        val nowTime = CultCommandEngine.formatCurrentTime24h()
        val loc = gymLocation.ifBlank { _state.value.cultMembership?.preferredGymName.orEmpty().ifBlank { "Cult Gym" } }
        val (ok, msg) = repository.saveGymAttendanceSafely(
            GymAttendanceEntity(
                localDate = today,
                checkInTime = nowTime,
                checkOutTime = "",
                durationMin = 0,
                gymLocation = loc,
                visitType = visitType,
                sourceLabel = CultCommandEngine.SOURCE_LOCAL_ATTENDANCE,
                notes = notes
            )
        )
        refreshWidgets()
        notify(msg)
    }

    fun checkOutLocalGym(entry: GymAttendanceEntity) = viewModelScope.launch {
        val outTime = CultCommandEngine.formatCurrentTime24h()
        val computedMin = CultCommandEngine.computeDurationMinutes(entry.checkInTime, outTime).coerceAtLeast(15)
        repository.dao.upsertGymAttendance(
            entry.copy(checkOutTime = outTime, durationMin = computedMin)
        )
        refreshWidgets()
        notify("Checked out locally at $outTime ($computedMin min recorded).")
    }

    fun saveGymAttendance(entry: GymAttendanceEntity) = viewModelScope.launch {
        val computedMin = if (entry.durationMin > 0) entry.durationMin
        else CultCommandEngine.computeDurationMinutes(entry.checkInTime, entry.checkOutTime)
        val (ok, msg) = repository.saveGymAttendanceSafely(entry.copy(durationMin = computedMin))
        refreshWidgets()
        notify(msg)
    }

    fun deleteGymAttendance(entry: GymAttendanceEntity) = viewModelScope.launch {
        repository.dao.deleteGymAttendance(entry)
        refreshWidgets()
        notify("Local gym visit removed.")
    }

    fun confirmPostWorkoutAttendance(gymLocation: String = "") = viewModelScope.launch {
        val s = _state.value.pendingAttendanceSuggestion ?: return@launch
        val durMin = (((s.finishedAtMs ?: System.currentTimeMillis()) - s.startedAtMs) / 60_000L).toInt().coerceIn(15, 240)
        val startTime = CultCommandEngine.formatCurrentTime24h(s.startedAtMs)
        val endTime = CultCommandEngine.formatCurrentTime24h(s.finishedAtMs ?: System.currentTimeMillis())
        val loc = gymLocation.ifBlank { _state.value.cultMembership?.preferredGymName.orEmpty().ifBlank { "Cult Gym" } }
        val (_, msg) = repository.saveGymAttendanceSafely(
            GymAttendanceEntity(
                localDate = s.localDate,
                checkInTime = startTime,
                checkOutTime = endTime,
                durationMin = durMin,
                gymLocation = loc,
                visitType = "STRENGTH",
                linkedSessionId = s.id,
                sourceLabel = CultCommandEngine.SOURCE_LOCAL_ATTENDANCE,
                notes = "Linked to ${s.templateTitle} (${s.mode} Mode)"
            )
        )
        _state.update { it.copy(pendingAttendanceSuggestion = null) }
        refreshWidgets()
        notify(msg)
    }

    fun dismissPostWorkoutAttendanceSuggestion() {
        _state.update { it.copy(pendingAttendanceSuggestion = null) }
    }

    fun saveCultClassPlan(plan: CultClassPlanEntity) = viewModelScope.launch {
        repository.dao.upsertCultClassPlan(plan)
        if (plan.attendanceStatus == "ATTENDED") {
            repository.saveGymAttendanceSafely(
                GymAttendanceEntity(
                    localDate = plan.localDate,
                    checkInTime = plan.startTime,
                    durationMin = plan.durationMin,
                    gymLocation = plan.gymLocation.ifBlank { _state.value.cultMembership?.preferredGymName.orEmpty().ifBlank { "Cult Center" } },
                    visitType = "GROUP_CLASS",
                    sourceLabel = CultCommandEngine.SOURCE_LOCAL_ATTENDANCE,
                    notes = "Cult Class: ${plan.className} (${plan.activityType})"
                )
            )
        }
        refreshWidgets()
        notify("Saved Cult class plan: ${plan.className}.")
    }

    fun deleteCultClassPlan(plan: CultClassPlanEntity) = viewModelScope.launch {
        repository.dao.deleteCultClassPlan(plan)
        notify("Cult class plan removed.")
    }

    fun saveEquipmentProfile(profile: GymEquipmentProfileEntity) = viewModelScope.launch {
        if (profile.isPreferred) {
            repository.dao.getGymEquipmentProfilesOnce()
                .filter { it.id != profile.id && it.isPreferred }
                .forEach { repository.dao.upsertGymEquipmentProfile(it.copy(isPreferred = false)) }
        }
        repository.dao.upsertGymEquipmentProfile(profile.copy(updatedAt = System.currentTimeMillis()))
        repository.evaluateAndUnlockGymAchievements(DateUtils.todayIso())
        notify("Saved equipment profile for ${profile.gymName}.")
    }

    fun toggleEquipmentBusy(profile: GymEquipmentProfileEntity, equipmentKey: String) = viewModelScope.launch {
        val current = profile.busyEquipmentCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }.toMutableSet()
        if (equipmentKey in current) current.remove(equipmentKey) else current.add(equipmentKey)
        repository.dao.upsertGymEquipmentProfile(
            profile.copy(busyEquipmentCsv = current.joinToString(","), updatedAt = System.currentTimeMillis())
        )
    }

    fun deleteEquipmentProfile(profile: GymEquipmentProfileEntity) = viewModelScope.launch {
        repository.dao.deleteGymEquipmentProfile(profile)
        notify("Removed equipment profile for ${profile.gymName}.")
    }

    fun toggleGymBagItem(item: GymBagItemEntity) = viewModelScope.launch {
        repository.dao.upsertGymBagItem(item.copy(isChecked = !item.isChecked))
    }

    fun addGymBagItem(label: String) = viewModelScope.launch {
        val trimmed = label.trim()
        if (trimmed.isBlank()) return@launch
        val nextOrder = (_state.value.gymBagItems.maxOfOrNull { it.sortOrder } ?: 0) + 1
        repository.dao.upsertGymBagItem(GymBagItemEntity(label = trimmed, isChecked = false, isDefault = false, sortOrder = nextOrder))
        notify("Added '$trimmed' to Gym Bag Checklist.")
    }

    fun deleteGymBagItem(item: GymBagItemEntity) = viewModelScope.launch {
        repository.dao.deleteGymBagItem(item)
    }

    fun resetGymBagChecklist() = viewModelScope.launch {
        repository.dao.resetGymBagChecklist()
        notify("Gym bag checklist reset for your next session.")
    }

    fun saveTrainerFeedback(feedback: TrainerFeedbackEntity) = viewModelScope.launch {
        repository.dao.upsertTrainerFeedback(feedback)
        notify("Trainer feedback note saved (your workout program remains untouched).")
    }

    fun deleteTrainerFeedback(feedback: TrainerFeedbackEntity) = viewModelScope.launch {
        repository.dao.deleteTrainerFeedback(feedback)
        notify("Trainer note deleted.")
    }

    // -------------------------------------------------------------------------
    // BACKUP, SAF EXPORT, COMPLETE ZIP ARCHIVE, RESTORE & DESTRUCTIVE RESET
    // -------------------------------------------------------------------------

    fun exportJsonBackup(
        includeSensitiveWomensHealth: Boolean = false,
        onReady: (String) -> Unit
    ) = viewModelScope.launch {
        val json = withContext(Dispatchers.IO) {
            BackupExportManager.exportFullBackupJson(repository.dao, includeSensitiveWomensHealth)
        }
        onReady(json)
    }

    fun writeBackupJsonToUri(uri: Uri, includeSensitiveWomensHealth: Boolean = false) = viewModelScope.launch {
        val ok = withContext(Dispatchers.IO) {
            runCatching {
                val json = BackupExportManager.exportFullBackupJson(repository.dao, includeSensitiveWomensHealth)
                getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                } ?: error("Cannot open destination")
            }.isSuccess
        }
        notify(if (ok) "Complete JSON backup (v5) saved to your chosen folder!" else "Could not write JSON backup file.")
    }

    fun writeCompleteZipToUri(uri: Uri, includeSensitiveWomensHealth: Boolean = false) = viewModelScope.launch {
        val result = withContext(Dispatchers.IO) {
            runCatching {
                getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                    BackupExportManager.exportCompleteZipArchive(
                        getApplication(),
                        repository.dao,
                        out,
                        includeSensitiveWomensHealth
                    )
                } ?: error("Cannot open destination")
            }
        }
        if (result.isSuccess) {
            notify("Complete ZIP archive saved (${result.getOrNull()} files: JSON, CSVs, ICS & private photos).")
        } else {
            notify("Could not export ZIP archive: ${result.exceptionOrNull()?.localizedMessage ?: "I/O error"}")
        }
    }

    fun exportEncryptedBackup(
        password: String,
        includeSensitiveWomensHealth: Boolean = false,
        onResult: (com.example.data.backup.EncryptedBackupCrypto.EncryptResult) -> Unit
    ) = viewModelScope.launch {
        val chars = password.toCharArray()
        val res = withContext(Dispatchers.IO) {
            try {
                BackupExportManager.exportEncryptedBackup(repository.dao, chars, includeSensitiveWomensHealth)
            } finally {
                chars.fill('\u0000')
            }
        }
        onResult(res)
    }

    fun writeEncryptedBackupToUri(
        uri: Uri,
        password: String,
        includeSensitiveWomensHealth: Boolean = false,
        onResult: (Boolean, String) -> Unit = { _, _ -> }
    ) = viewModelScope.launch {
        val chars = password.toCharArray()
        val (ok, msg) = withContext(Dispatchers.IO) {
            try {
                when (val enc = BackupExportManager.exportEncryptedBackup(repository.dao, chars, includeSensitiveWomensHealth)) {
                    is com.example.data.backup.EncryptedBackupCrypto.EncryptResult.Success -> {
                        val written = runCatching {
                            getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                                out.write(enc.envelopeJson.toByteArray(Charsets.UTF_8))
                            } ?: error("Cannot open destination")
                        }.isSuccess
                        if (written) true to "AES-256-GCM encrypted backup saved cleanly!"
                        else false to "Could not write encrypted backup to destination."
                    }
                    is com.example.data.backup.EncryptedBackupCrypto.EncryptResult.WeakPassword -> false to enc.reason
                    is com.example.data.backup.EncryptedBackupCrypto.EncryptResult.Failure -> false to enc.reason
                }
            } finally {
                chars.fill('\u0000')
            }
        }
        notify(msg)
        onResult(ok, msg)
    }

    fun restoreJsonBackup(jsonText: String, onResult: (BackupExportManager.RestoreResult) -> Unit) = viewModelScope.launch {
        val res = withContext(Dispatchers.IO) {
            BackupExportManager.restoreBackupJson(repository.dao, jsonText, database)
        }
        refreshWidgets()
        notify(res.summary)
        onResult(res)
    }

    fun restoreEncryptedBackup(
        encryptedPayload: String,
        password: String,
        onResult: (BackupExportManager.RestoreResult) -> Unit
    ) = viewModelScope.launch {
        val chars = password.toCharArray()
        val res = withContext(Dispatchers.IO) {
            try {
                BackupExportManager.restoreEncryptedBackupAtomic(repository.dao, encryptedPayload, chars, database)
            } finally {
                chars.fill('\u0000')
            }
        }
        if (res.success) refreshWidgets()
        notify(res.summary)
        onResult(res)
    }

    fun exportCsv(type: String, onReady: (String, String) -> Unit) = viewModelScope.launch {
        val date = DateUtils.todayIso()
        val (fileName, content) = withContext(Dispatchers.IO) {
            when (type) {
                "MEASUREMENTS" -> "beast_measurements_$date.csv" to BackupExportManager.exportMeasurementsCsv(repository.dao)
                "NUTRITION" -> "beast_nutrition_$date.csv" to BackupExportManager.exportNutritionCsv(repository.dao)
                "WORKOUTS" -> "beast_workouts_$date.csv" to BackupExportManager.exportWorkoutsCsv(repository.dao)
                "EXPENSES" -> "beast_expenses_$date.csv" to BackupExportManager.exportExpensesCsv(repository.dao)
                "GYM_ATTENDANCE" -> "beast_gym_attendance_$date.csv" to BackupExportManager.exportAttendanceCsv(repository.dao)
                "CULT_CLASSES" -> "beast_cult_classes_$date.csv" to BackupExportManager.exportCultClassesCsv(repository.dao)
                "CULT_CLASSES_ICS" -> "beast_cult_classes_$date.ics" to BackupExportManager.exportCultClassesIcs(repository.dao.getCultClassPlansOnce())
                "TRAINER_FEEDBACK" -> "beast_trainer_feedback_$date.csv" to BackupExportManager.exportTrainerFeedbackCsv(repository.dao)
                "MONTHLY_REPORT" -> "beast_monthly_report_${DateUtils.monthKey(date)}.txt" to repository.buildMonthlyReportText(DateUtils.monthKey(date))
                else -> "beast_schedule_$date.ics" to BackupExportManager.exportScheduleIcs(_state.value.scheduleBlocks)
            }
        }
        onReady(fileName, content)
    }

    fun wipeAllUserRecordsConfirmed() = viewModelScope.launch {
        repository.runInTransaction {
            repository.dao.clearMeasurements()
            repository.dao.clearInBodyReports()
            repository.dao.clearProgressPhotos()
            repository.dao.clearWorkoutSets()
            repository.dao.clearWorkoutSessions()
            repository.dao.clearPersonalRecords()
            repository.dao.clearCardioSessions()
            repository.dao.clearFoodLogs()
            repository.dao.clearWaterLogs()
            repository.dao.clearSleepLogs()
            repository.dao.clearStepLogs()
            repository.dao.clearRecoveryLogs()
            repository.dao.clearHabitLogs()
            repository.dao.clearExpenses()
            repository.dao.clearBudgets()
            repository.dao.clearSupplementLogs()
            repository.dao.clearXpTransactions()
            repository.dao.clearWeeklyReviews()
            repository.dao.clearCoachMessages()
            repository.dao.clearMissionOverrides()
            repository.dao.clearVisionBoardItems()
            repository.dao.clearJournalEntries()
            repository.dao.clearComebackEvents()
            repository.dao.clearCultMemberships()
            repository.dao.clearGymAttendance()
            repository.dao.clearCultClassPlans()
            repository.dao.clearGymEquipmentProfiles()
            repository.dao.clearTrainerFeedback()
            repository.dao.clearNutritionTargetHistory()
            repository.dao.clearMenstrualCycles()
            repository.dao.clearWellnessSymptomLogs()
            repository.dao.clearWomensWellnessPreferences()
            repository.dao.clearPersonalizationProfiles()
        }
        refreshWidgets()
        notify("All personal logs erased atomically. Reference catalogs preserved.")
    }
}
