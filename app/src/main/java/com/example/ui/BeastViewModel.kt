package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AiNutritionEngine
import com.example.core.AscensionEngine
import com.example.core.BeastCalculations
import com.example.core.BodySide
import com.example.core.CultCommandEngine
import com.example.core.DateUtils
import com.example.core.ExerciseTimerEngine
import com.example.core.ExerciseTimerMode
import com.example.core.ExerciseTrackingType
import com.example.core.ExerciseTrackingTypes
import com.example.core.FuelScannerIntelligence
import com.example.core.InBodyScannerEngine
import com.example.core.PersonalizationEngine
import com.example.core.PersonalizedWorkoutGenerator
import com.example.core.WomensHealthEngine
import com.example.data.BeastRepository
import com.example.data.ai.BeastAiInBodyService
import com.example.data.ai.BeastAiNutritionService
import com.example.data.ai.BeastCoachEngine
import com.example.data.ai.CoachContextSnapshot
import com.example.data.backup.BackupExportManager
import com.example.data.db.*
import com.example.data.health.BeastHealthConnectManager
import com.example.data.logging.BeastCentralLoggingService
import com.example.data.nutrition.BarcodeProductLookupService
import com.example.notifications.BeastNotificationHelper
import com.example.notifications.BeastReminderScheduler
import com.example.ui.scanner.FuelImagePipeline
import com.example.ui.scanner.InBodyDocumentPipeline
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
    WOMENS_HEALTH("Goddess Health & Performance"),
    // 7.0 Ascension 4.0 Automation Control Centre
    AUTOMATION_CENTRE("Automation & Controls")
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
    val womensWellnessPreferences: WomensWellnessPreferencesEntity? = null,
    // 6.0 Beast Intelligence, AI Nutrition & Instant Logging state
    val savedMealCombos: List<SavedMealComboEntity> = emptyList(),
    val packagedFoodBarcodes: List<PackagedFoodBarcodeEntity> = emptyList(),
    // 5.8F Prime, Train, Recover & Beast Guardian state
    val bodyDiscomfortReports: List<BodyDiscomfortReportEntity> = emptyList(),
    val workoutReadinessCheckins: List<WorkoutReadinessCheckinEntity> = emptyList(),
    val workoutLifecycleLogs: List<WorkoutLifecycleLogEntity> = emptyList(),
    val activeLifecyclePhase: String = "READINESS",
    val activeSessionStoppedForSafety: Boolean = false,
    // 7.0 Ascension 4.0 Living 3D Characters, RPG Progression & Intelligent Automation state
    val characterLoadout: CharacterEquipmentLoadoutEntity = CharacterEquipmentLoadoutEntity(),
    val warriorHelmetEnabled: Boolean = true,
    val unlockedCosmetics: List<UnlockedCosmeticEntity> = emptyList(),
    val skillTreeNodes: List<SkillTreeNodeEntity> = emptyList(),
    val rpgQuests: List<RpgQuestEntity> = emptyList(),
    val rpgCampaigns: List<RpgCampaignEntity> = emptyList(),
    val rpgRewardEvents: List<RpgRewardEventEntity> = emptyList(),
    val automationPreferences: AutomationPreferencesEntity = AutomationPreferencesEntity(),
    // 6.3 Persistent Exercise Timers
    val exerciseTimerStates: List<ExerciseTimerStateEntity> = emptyList()
)

class BeastViewModel(application: Application) : AndroidViewModel(application) {

    private val database = BeastDatabase.getInstance(application)
    val repository = BeastRepository(database.dao(), database)
    private val coachEngine = BeastCoachEngine()
    private val aiNutritionService = BeastAiNutritionService()
    private val aiInBodyService = BeastAiInBodyService()
    val centralLoggingService = BeastCentralLoggingService(application, repository)
    private var lastAiCallAtMs: Long = 0L

    private val _state = MutableStateFlow(
        BeastAppState(
            warriorHelmetEnabled = com.example.data.logging.WidgetPreferencesStore.isWarriorHelmetEnabled(application)
        )
    )
    val state: StateFlow<BeastAppState> = _state.asStateFlow()

    private val _coachUiState = MutableStateFlow<CoachUiState>(CoachUiState.Idle)
    val coachUiState: StateFlow<CoachUiState> = _coachUiState.asStateFlow()

    // Phase 6 AI Meal Preview & Quick Undo UI state
    private val _pendingAiMealReview = MutableStateFlow<AiNutritionEngine.ParsedMealReview?>(null)
    val pendingAiMealReview: StateFlow<AiNutritionEngine.ParsedMealReview?> = _pendingAiMealReview.asStateFlow()

    private val _aiMealStatusMessage = MutableStateFlow("")
    val aiMealStatusMessage: StateFlow<String> = _aiMealStatusMessage.asStateFlow()

    private val _aiMealLoading = MutableStateFlow(false)
    val aiMealLoading: StateFlow<Boolean> = _aiMealLoading.asStateFlow()
    private val _pendingBarcodeLookup = MutableStateFlow<BarcodeProductLookupService.ProductLookupResult?>(null)
    val pendingBarcodeLookup: StateFlow<BarcodeProductLookupService.ProductLookupResult?> = _pendingBarcodeLookup.asStateFlow()
    private val _pendingDetailedOcrLabel = MutableStateFlow<FuelScannerIntelligence.DetailedNutritionLabel?>(null)
    val pendingDetailedOcrLabel: StateFlow<FuelScannerIntelligence.DetailedNutritionLabel?> = _pendingDetailedOcrLabel.asStateFlow()

    // Phase 7A — Confirmed event-driven 3D character animation reaction trigger
    private val _activeCharacterReactionClip = MutableStateFlow<com.example.ui.character.Character3DAnimationClip?>(null)
    val activeCharacterReactionClip: StateFlow<com.example.ui.character.Character3DAnimationClip?> = _activeCharacterReactionClip.asStateFlow()

    private val _quickLogUndoAvailable = MutableStateFlow(false)
    val quickLogUndoAvailable: StateFlow<Boolean> = _quickLogUndoAvailable.asStateFlow()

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
        viewModelScope.launch { repository.savedMealCombos.collect { v -> _state.update { it.copy(savedMealCombos = v) } } }
        viewModelScope.launch { repository.packagedFoodBarcodes.collect { v -> _state.update { it.copy(packagedFoodBarcodes = v) } } }
        viewModelScope.launch { repository.bodyDiscomfortReports.collect { v -> _state.update { it.copy(bodyDiscomfortReports = v) } } }
        viewModelScope.launch { repository.workoutReadinessCheckins.collect { v -> _state.update { it.copy(workoutReadinessCheckins = v) } } }
        viewModelScope.launch { repository.workoutLifecycleLogs.collect { v -> _state.update { it.copy(workoutLifecycleLogs = v) } } }
        // Phase 7 Room v8 streams
        viewModelScope.launch { repository.characterLoadout.collect { v -> if (v != null) _state.update { it.copy(characterLoadout = v) } } }
        viewModelScope.launch { repository.unlockedCosmetics.collect { v -> _state.update { it.copy(unlockedCosmetics = v) } } }
        viewModelScope.launch { repository.skillTreeNodes.collect { v -> _state.update { it.copy(skillTreeNodes = v) } } }
        viewModelScope.launch { repository.rpgQuests.collect { v -> _state.update { it.copy(rpgQuests = v) } } }
        viewModelScope.launch { repository.rpgCampaigns.collect { v -> _state.update { it.copy(rpgCampaigns = v) } } }
        viewModelScope.launch { repository.rpgRewardEvents.collect { v -> _state.update { it.copy(rpgRewardEvents = v) } } }
        viewModelScope.launch { repository.automationPreferences.collect { v -> if (v != null) _state.update { it.copy(automationPreferences = v) } } }
        viewModelScope.launch { repository.exerciseTimerStates.collect { v -> _state.update { it.copy(exerciseTimerStates = v) } } }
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
            val type = ExerciseTrackingTypes.resolveForExercise(exercise)
            val desc = ExerciseTrackingTypes.descriptorFor(type)
            val defaultDur = ExerciseTrackingTypes.defaultDurationFor(exercise, type)
            val defaultSide = if (ExerciseTrackingTypes.defaultUnilateralFor(exercise, type)) {
                BodySide.BOTH.key
            } else {
                BodySide.NONE.key
            }
            val sets = (1..2).map { s ->
                WorkoutSetEntity(
                    sessionId = sessionId,
                    exerciseId = exercise.id,
                    exerciseName = exercise.name,
                    primaryMuscle = exercise.primaryMuscle,
                    loadType = exercise.loadType,
                    exerciseOrder = nextOrder,
                    setNumber = s,
                    targetRepMin = if (desc.usesReps) 8 else 0,
                    targetRepMax = if (desc.usesReps) 12 else 0,
                    weightKg = 0.0,
                    reps = if (desc.usesReps && !desc.repsOptional) 10 else 0,
                    rir = if (desc.usesRir) 2 else null,
                    trackingType = type.key,
                    targetDurationSec = defaultDur,
                    side = defaultSide
                )
            }
            repository.dao.insertSets(sets)
            notify("Added ${exercise.name} (${desc.shortBadge}) to workout.")
        }
    }

    fun deleteWorkoutSet(set: WorkoutSetEntity) = viewModelScope.launch {
        repository.dao.deleteExerciseTimerState(ExerciseTimerEngine.createKey(set.sessionId, set.id))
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
                repository.dao.clearExerciseTimerStatesForSession(sessionId)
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
                val summary = if (finished.totalVolumeKg > 0.0) {
                    "Workout saved! ${finished.totalWorkingSets} sets • ${finished.totalVolumeKg.roundToInt()} kg tonnage."
                } else {
                    "Workout saved! ${finished.totalWorkingSets} sets completed."
                }
                notify(summary)
            }
        }
    }

    // -------------------------------------------------------------------------
    // PHASE 6.3B — PERSISTENT TIMESTAMP-BASED EXERCISE TIMER ACTIONS
    // -------------------------------------------------------------------------

    private fun buildDefaultExerciseTimer(
        set: WorkoutSetEntity,
        exercise: ExerciseEntity?,
        modeOverride: ExerciseTimerMode? = null,
        targetSecOverride: Int? = null,
        autoSwitchSide: Boolean? = null,
        soundEnabled: Boolean? = null,
        hapticEnabled: Boolean? = null
    ): ExerciseTimerStateEntity {
        val type = ExerciseTrackingTypes.resolveForSet(set, exercise)
        val desc = ExerciseTrackingTypes.descriptorFor(type)
        val key = ExerciseTimerEngine.createKey(set.sessionId, set.id)
        val resolvedMode = modeOverride ?: if (!desc.supportsTimer) {
            ExerciseTimerMode.COUNTDOWN
        } else {
            desc.defaultTimerMode
        }
        val target = (targetSecOverride ?: set.targetDurationSec ?: set.durationSec
            ?: ExerciseTrackingTypes.defaultDurationFor(exercise, type)
            ?: 45).coerceAtLeast(5)
        val isUnilateral = type == ExerciseTrackingType.UNILATERAL_TIMED ||
            set.side == BodySide.LEFT.key || set.side == BodySide.RIGHT.key || set.side == BodySide.BOTH.key ||
            (exercise?.isUnilateral == true && desc.supportsTimer)
        val initialSide = if (isUnilateral) BodySide.LEFT.key else BodySide.NONE.key
        val settings = _state.value.settings
        return ExerciseTimerStateEntity(
            timerKey = key,
            sessionId = set.sessionId,
            setId = set.id,
            exerciseId = set.exerciseId,
            mode = resolvedMode.key,
            targetSec = target,
            elapsedBeforePauseMs = 0L,
            startedAtMs = null,
            isRunning = false,
            currentSide = initialSide,
            leftElapsedSec = set.leftDurationSec ?: 0,
            rightElapsedSec = set.rightDurationSec ?: 0,
            autoSwitchSide = autoSwitchSide ?: isUnilateral,
            soundEnabled = soundEnabled ?: settings.notificationSoundEnabled,
            hapticEnabled = hapticEnabled ?: settings.notificationVibrateEnabled
        )
    }

    fun startOrResumeExerciseTimer(
        set: WorkoutSetEntity,
        exercise: ExerciseEntity?,
        modeOverride: ExerciseTimerMode? = null,
        targetSecOverride: Int? = null
    ) = viewModelScope.launch {
        val key = ExerciseTimerEngine.createKey(set.sessionId, set.id)
        val existing = repository.dao.getExerciseTimerStateByKey(key)
            ?: buildDefaultExerciseTimer(set, exercise, modeOverride, targetSecOverride)
        val updatedBase = existing.copy(
            mode = modeOverride?.key ?: existing.mode,
            targetSec = targetSecOverride ?: existing.targetSec
        )
        repository.dao.upsertExerciseTimerState(ExerciseTimerEngine.startOrResume(updatedBase))
    }

    fun pauseExerciseTimer(timerKey: String) = viewModelScope.launch {
        val existing = repository.dao.getExerciseTimerStateByKey(timerKey) ?: return@launch
        repository.dao.upsertExerciseTimerState(ExerciseTimerEngine.pause(existing))
    }

    fun resetExerciseTimer(timerKey: String) = viewModelScope.launch {
        val existing = repository.dao.getExerciseTimerStateByKey(timerKey) ?: return@launch
        repository.dao.upsertExerciseTimerState(ExerciseTimerEngine.reset(existing))
    }

    fun setExerciseTimerMode(
        set: WorkoutSetEntity,
        exercise: ExerciseEntity?,
        mode: ExerciseTimerMode
    ) = viewModelScope.launch {
        val key = ExerciseTimerEngine.createKey(set.sessionId, set.id)
        val existing = repository.dao.getExerciseTimerStateByKey(key)
            ?: buildDefaultExerciseTimer(set, exercise, modeOverride = mode)
        val paused = if (existing.isRunning) ExerciseTimerEngine.pause(existing) else existing
        repository.dao.upsertExerciseTimerState(paused.copy(mode = mode.key, updatedAt = System.currentTimeMillis()))
    }

    fun adjustExerciseTimerTarget(
        set: WorkoutSetEntity,
        exercise: ExerciseEntity?,
        deltaSec: Int
    ) = viewModelScope.launch {
        val key = ExerciseTimerEngine.createKey(set.sessionId, set.id)
        val existing = repository.dao.getExerciseTimerStateByKey(key)
            ?: buildDefaultExerciseTimer(set, exercise)
        val nextTarget = (existing.targetSec + deltaSec).coerceIn(5, 7200)
        repository.dao.upsertExerciseTimerState(
            existing.copy(targetSec = nextTarget, updatedAt = System.currentTimeMillis())
        )
        repository.dao.updateSet(set.copy(targetDurationSec = nextTarget, timestamp = System.currentTimeMillis()))
    }

    fun switchExerciseTimerSide(timerKey: String, continueRunning: Boolean = true) = viewModelScope.launch {
        val existing = repository.dao.getExerciseTimerStateByKey(timerKey) ?: return@launch
        val next = ExerciseTimerEngine.switchLeftToRight(existing, continueRunning = continueRunning)
        repository.dao.upsertExerciseTimerState(next)
    }

    fun toggleExerciseTimerAutoSwitch(
        set: WorkoutSetEntity,
        exercise: ExerciseEntity?
    ) = viewModelScope.launch {
        val key = ExerciseTimerEngine.createKey(set.sessionId, set.id)
        val existing = repository.dao.getExerciseTimerStateByKey(key)
            ?: buildDefaultExerciseTimer(set, exercise)
        repository.dao.upsertExerciseTimerState(
            existing.copy(autoSwitchSide = !existing.autoSwitchSide, updatedAt = System.currentTimeMillis())
        )
    }

    fun toggleExerciseTimerSound(
        set: WorkoutSetEntity,
        exercise: ExerciseEntity?
    ) = viewModelScope.launch {
        val key = ExerciseTimerEngine.createKey(set.sessionId, set.id)
        val existing = repository.dao.getExerciseTimerStateByKey(key)
            ?: buildDefaultExerciseTimer(set, exercise)
        repository.dao.upsertExerciseTimerState(
            existing.copy(soundEnabled = !existing.soundEnabled, updatedAt = System.currentTimeMillis())
        )
    }

    fun commitExerciseTimerToSet(
        set: WorkoutSetEntity,
        session: WorkoutSessionEntity,
        timerKey: String,
        actualSec: Int,
        leftSec: Int? = null,
        rightSec: Int? = null,
        restSec: Int = 0
    ) = viewModelScope.launch {
        val now = System.currentTimeMillis()
        val existing = repository.dao.getExerciseTimerStateByKey(timerKey)
        if (existing != null) {
            repository.dao.upsertExerciseTimerState(ExerciseTimerEngine.pause(existing, now))
        }
        val cleanActual = actualSec.coerceAtLeast(0)
        val updatedSet = if (leftSec != null || rightSec != null) {
            val l = leftSec ?: set.leftDurationSec ?: 0
            val r = rightSec ?: set.rightDurationSec ?: 0
            set.copy(
                leftDurationSec = l.takeIf { it > 0 } ?: set.leftDurationSec,
                rightDurationSec = r.takeIf { it > 0 } ?: set.rightDurationSec,
                durationSec = (l + r).takeIf { it > 0 } ?: cleanActual,
                isCompleted = true,
                timestamp = now
            )
        } else {
            set.copy(
                durationSec = cleanActual.coerceAtLeast(1),
                isCompleted = true,
                timestamp = now
            )
        }
        repository.dao.updateSet(updatedSet)
        if (restSec > 0) {
            repository.dao.updateSession(
                session.copy(
                    restTimerEndAtMs = now + restSec * 1000L,
                    restTimerDurationSec = restSec
                )
            )
        }
    }

    fun upsertPhaseTimerState(state: ExerciseTimerStateEntity) = viewModelScope.launch {
        repository.dao.upsertExerciseTimerState(state)
    }

    fun deleteExerciseTimerState(timerKey: String) = viewModelScope.launch {
        repository.dao.deleteExerciseTimerState(timerKey)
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
            withContext(Dispatchers.IO) {
                centralLoggingService.reconcileAndSyncNutritionForDate(dateIso, "Logged ${food.name}")
            }
            notify("Logged ${food.name}.")
        }
    }

    fun deleteFoodLog(log: FoodLogEntity) = viewModelScope.launch {
        repository.dao.deleteFoodLog(log)
        withContext(Dispatchers.IO) {
            centralLoggingService.reconcileAndSyncNutritionForDate(log.localDate, "Deleted ${log.foodName}")
        }
        notify("Removed ${log.foodName}.")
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
            withContext(Dispatchers.IO) {
                centralLoggingService.reconcileAndSyncNutritionForDate(dateIso, "Logged ${recipe.name}")
            }
            notify("Logged ${recipe.name} (${servings} srv).")
        }
    }

    fun logMealTemplate(template: MealTemplateEntity, dateIso: String = DateUtils.todayIso()) {
        viewModelScope.launch {
            repository.logMealTemplate(template, dateIso)
            withContext(Dispatchers.IO) {
                centralLoggingService.reconcileAndSyncNutritionForDate(dateIso, "Logged ${template.name}")
            }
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

    fun setInBodyCloudAiConsent(enabled: Boolean) = viewModelScope.launch {
        withContext(Dispatchers.IO) {
            val cur = repository.dao.getSettingsOnce() ?: _state.value.settings
            repository.dao.upsertSettings(
                cur.copy(
                    aiInBodyEnabled = enabled,
                    aiInBodyConsent = enabled,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun enhanceInBodyDraftWithAi(
        rawOcrText: String,
        draft: InBodyScannerEngine.ParsedInBodyDraft,
        onResult: (InBodyScannerEngine.ParsedInBodyDraft, String) -> Unit
    ) = viewModelScope.launch {
        val redacted = InBodyScannerEngine.redactPiiForCloudAi(rawOcrText)
        val res = withContext(Dispatchers.IO) {
            aiInBodyService.enhanceMissingFields(redacted, draft, repository.dao)
        }
        onResult(res.draft, res.statusMessage)
    }

    fun checkInBodyConflict(
        candidate: InBodyReportEntity,
        ignoreId: Long = 0L
    ): InBodyScannerEngine.DuplicateCheckResult =
        InBodyScannerEngine.detectDuplicateOrConflict(
            candidate = candidate,
            existingReports = _state.value.inBodyReports,
            ignoreReportId = ignoreId
        )

    fun saveInBodyScanAtomic(
        report: InBodyReportEntity,
        attachBitmap: Bitmap? = null,
        syncToMeasurements: Boolean = false,
        replaceExistingId: Long? = null,
        onComplete: (BeastCentralLoggingService.LogActionResult) -> Unit = {}
    ) = viewModelScope.launch {
        val res = withContext(Dispatchers.IO) {
            val savedPhotoPath = if (attachBitmap != null) {
                BackupExportManager.saveCompressedPrivateBitmap(getApplication(), attachBitmap, folder = "inbody_scans")
            } else null
            val finalReport = if (savedPhotoPath != null) report.copy(photoPath = savedPhotoPath) else report
            val saveRes = centralLoggingService.saveInBodyScanAtomic(
                report = finalReport,
                syncToMeasurements = syncToMeasurements,
                replaceExistingId = replaceExistingId
            )
            InBodyDocumentPipeline.clearAllTempCache(getApplication())
            saveRes
        }
        if (res.success && res.undoAvailable) {
            _quickLogUndoAvailable.value = true
        }
        notify(res.message)
        onComplete(res)
    }

    fun clearInBodyTempCache(onCleared: (Int) -> Unit = {}) = viewModelScope.launch {
        val count = withContext(Dispatchers.IO) {
            InBodyDocumentPipeline.clearAllTempCache(getApplication())
        }
        notify(if (count > 0) "Cleared $count temporary InBody scan file(s)." else "InBody temp scan cache is already clean.")
        onCleared(count)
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
            consentedAiWellnessSummary = consentedAiWellness,
            verifiedAutomationContext = if (s.automationPreferences.coachContextEnabled) {
                val weekly = com.example.core.BeastAutomationEngine.buildAutomaticPeriodSummary(
                    periodLabel = "Last 7 Days",
                    daysWindow = 7,
                    sessions = s.sessions,
                    prs = s.personalRecords,
                    foodLogs = s.foodLogs,
                    waterLogs = s.waterLogs,
                    sleepLogs = s.sleepLogs,
                    lifecycleLogs = s.workoutLifecycleLogs,
                    xpTransactions = s.xpTransactions,
                    todayIso = today
                )
                com.example.core.BeastAutomationEngine.buildVerifiedCoachContext(
                    profile = s.profile,
                    goals = s.goals,
                    personalization = pers,
                    womensPrefs = womensPrefs,
                    activeDiscomfortReports = s.bodyDiscomfortReports.filter { it.isActive },
                    weeklySummary = weekly,
                    activeQuests = s.rpgQuests
                )
            } else "",
            guardianSafetyAlertsCsv = s.bodyDiscomfortReports
                .filter { it.isActive && (it.severity >= 3 || it.isClinicianRestriction) }
                .joinToString("; ") { "${it.bodyRegion} (${it.reportKind} sev ${it.severity}/5)" }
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
        notes: String,
        dateIso: String = DateUtils.todayIso()
    ) = viewModelScope.launch {
        repository.dao.insertFoodLog(
            FoodLogEntity(
                localDate = dateIso,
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
        withContext(Dispatchers.IO) {
            centralLoggingService.reconcileAndSyncNutritionForDate(dateIso, "Logged $foodName")
        }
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
                FuelImagePipeline.decodeOrientedBitmap(getApplication(), sourceUri, maxDimensionPx = 1280)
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
        notify(if (ok) "Complete JSON backup (v6) saved to your chosen folder!" else "Could not write JSON backup file.")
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
            repository.dao.clearSavedMealCombos()
            repository.dao.clearQuickLogEvents()
            repository.dao.clearAllExerciseTimerStates()
        }
        _pendingAiMealReview.value = null
        _quickLogUndoAvailable.value = false
        refreshWidgets()
        notify("All personal logs erased atomically. Reference catalogs preserved.")
    }

    // -------------------------------------------------------------------------
    // PHASE 6 — AI NUTRITION REVIEW, REPEAT MEALS & UNIVERSAL UNDO
    // -------------------------------------------------------------------------

    fun analyzeMealTextForReview(
        input: String,
        preferCloudAi: Boolean = false,
        mealCategory: String? = null,
        targetDateIso: String = DateUtils.todayIso()
    ) = viewModelScope.launch {
        val trimmed = input.trim()
        if (trimmed.isBlank()) {
            notify("Describe a meal first, e.g. '2 boiled eggs and 1 banana'.")
            return@launch
        }
        _aiMealLoading.value = true
        _aiMealStatusMessage.value = if (preferCloudAi) "Analyzing with AI Nutrition..." else "Matching nutrition catalog..."
        val snap = _state.value
        val diet = snap.profile.dietaryPreference
        val allergies = snap.personalizationProfile?.allergiesCsv?.ifBlank { snap.profile.allergies }
            ?: snap.profile.allergies
        val result = withContext(Dispatchers.IO) {
            aiNutritionService.analyzeMealText(
                input = trimmed,
                dao = repository.dao,
                catalog = snap.foods,
                foodLogs = snap.foodLogs,
                savedCombos = snap.savedMealCombos,
                dietaryPreference = diet,
                allergiesCsv = allergies,
                preferCloudAi = preferCloudAi,
                defaultMealCategory = mealCategory,
                recipes = snap.recipes,
                packagedFoods = snap.packagedFoodBarcodes
            )
        }
        // Preserve explicit relative-date keywords like "yesterday", otherwise honor the date selected in NutritionScreen
        val effectiveDate = if (trimmed.contains("yesterday", ignoreCase = true)) {
            result.review.targetDateIso
        } else {
            targetDateIso
        }
        _pendingAiMealReview.value = result.review.copy(targetDateIso = effectiveDate)
        _aiMealStatusMessage.value = result.statusMessage
        _aiMealLoading.value = false
    }

    /**
     * Phase 6.2: Analyzes a directly captured CameraX meal bitmap (EXIF-corrected, ephemeral in-memory).
     */
    fun analyzeMealPhotoBitmapForReview(
        bitmap: Bitmap,
        mealCategory: String = AiNutritionEngine.inferMealCategoryFromClock(),
        targetDateIso: String = DateUtils.todayIso(),
        optionalNote: String = "Meal Photo",
        ensurePhotoConsentEnabled: Boolean = false
    ) = viewModelScope.launch {
        _aiMealLoading.value = true
        _aiMealStatusMessage.value = "Inspecting captured meal photo (ephemeral in-memory)..."
        if (ensurePhotoConsentEnabled) {
            withContext(Dispatchers.IO) {
                val cur = repository.dao.getSettingsOnce() ?: _state.value.settings
                if (!cur.aiMealPhotoEnabled || !cur.aiMealPhotoConsent) {
                    repository.dao.upsertSettings(cur.copy(aiMealPhotoEnabled = true, aiMealPhotoConsent = true))
                }
            }
        }
        val snap = _state.value
        val diet = snap.profile.dietaryPreference
        val allergies = snap.personalizationProfile?.allergiesCsv?.ifBlank { snap.profile.allergies }
            ?: snap.profile.allergies
        val result = withContext(Dispatchers.IO) {
            aiNutritionService.analyzeMealPhoto(
                bitmap = bitmap,
                optionalNote = optionalNote,
                dao = repository.dao,
                catalog = snap.foods,
                dietaryPreference = diet,
                allergiesCsv = allergies,
                defaultMealCategory = mealCategory
            )
        }
        _pendingAiMealReview.value = result.review.copy(targetDateIso = targetDateIso)
        _aiMealStatusMessage.value = result.statusMessage
        _aiMealLoading.value = false
    }

    fun analyzeMealPhotoForReview(
        sourceUri: Uri,
        mealCategory: String = AiNutritionEngine.inferMealCategoryFromClock(),
        targetDateIso: String = DateUtils.todayIso()
    ) = viewModelScope.launch {
        _aiMealLoading.value = true
        _aiMealStatusMessage.value = "Reading selected meal photo (EXIF-corrected)..."
        val bitmap = withContext(Dispatchers.IO) {
            FuelImagePipeline.decodeOrientedBitmap(getApplication(), sourceUri, maxDimensionPx = 1280)
        }
        if (bitmap == null) {
            _aiMealLoading.value = false
            _aiMealStatusMessage.value = "Could not read selected meal image."
            notify("Could not open selected image.")
            return@launch
        }
        analyzeMealPhotoBitmapForReview(
            bitmap = bitmap,
            mealCategory = mealCategory,
            targetDateIso = targetDateIso
        )
    }

    fun lookupPackagedBarcodeForReview(
        rawBarcode: String,
        mealCategory: String = AiNutritionEngine.inferMealCategoryFromClock(),
        targetDateIso: String = DateUtils.todayIso(),
        allowExternalOpenFoodFacts: Boolean = true
    ) = viewModelScope.launch {
        _aiMealLoading.value = true
        _aiMealStatusMessage.value = "Validating & looking up barcode $rawBarcode..."
        val snap = _state.value
        val diet = snap.profile.dietaryPreference
        val allergies = snap.personalizationProfile?.allergiesCsv?.ifBlank { snap.profile.allergies }
            ?: snap.profile.allergies
        val lookup = BarcodeProductLookupService.lookupBarcode(
            rawBarcode = rawBarcode,
            dao = repository.dao,
            allowExternalOpenFoodFacts = allowExternalOpenFoodFacts
        )
        _pendingBarcodeLookup.value = lookup
        val found = lookup.product
        if (found != null) {
            val item = AiNutritionEngine.reviewItemFromPackagedBarcode(
                barcodeItem = found,
                servings = 1.0,
                mealCategory = mealCategory,
                dietaryPreference = diet,
                allergiesCsv = allergies
            )
            _pendingAiMealReview.value = AiNutritionEngine.ParsedMealReview(
                originalInput = found.productName,
                targetDateIso = targetDateIso,
                mealCategory = mealCategory,
                items = listOf(item),
                overallSource = AiNutritionEngine.NutritionDataSource.BARCODE_LOCAL
            )
        }
        _aiMealStatusMessage.value = lookup.message
        _aiMealLoading.value = false
    }

    fun dismissBarcodeLookup() {
        _pendingBarcodeLookup.value = null
    }

    fun parseNutritionLabelBitmapForReview(bitmap: Bitmap) = viewModelScope.launch {
        _aiMealLoading.value = true
        _aiMealStatusMessage.value = "Running on-device ML Kit OCR on nutrition label..."
        val ocrResult = runCatching {
            val text = FuelImagePipeline.recognizeLabelTextOnDevice(bitmap)
            FuelScannerIntelligence.parseDetailedNutritionLabel(text)
        }.getOrElse { err ->
            FuelScannerIntelligence.parseDetailedNutritionLabel("").copy(
                summary = "On-device OCR failed (${err.localizedMessage?.take(50) ?: "error"}). Enter pack values manually."
            )
        }
        _pendingDetailedOcrLabel.value = ocrResult
        _aiMealStatusMessage.value = ocrResult.summary
        _aiMealLoading.value = false
    }

    fun parseNutritionLabelUriForReview(sourceUri: Uri) = viewModelScope.launch {
        _aiMealLoading.value = true
        _aiMealStatusMessage.value = "Loading label image for on-device OCR..."
        val bmp = withContext(Dispatchers.IO) {
            FuelImagePipeline.decodeOrientedBitmap(getApplication(), sourceUri, maxDimensionPx = 1600)
        }
        if (bmp == null) {
            _aiMealLoading.value = false
            notify("Could not open selected label image.")
            return@launch
        }
        parseNutritionLabelBitmapForReview(bmp)
    }

    fun dismissDetailedOcrLabel() {
        _pendingDetailedOcrLabel.value = null
    }

    fun setManualDetailedOcrForm(barcode: String) {
        _pendingDetailedOcrLabel.value = FuelScannerIntelligence.parseDetailedNutritionLabel("").copy(
            productNameHint = "",
            summary = "Enter the nutrition facts printed on the package to save barcode $barcode locally for instant future scans."
        )
    }

    fun saveScannedPackagedFoodAndPreview(
        entity: PackagedFoodBarcodeEntity,
        mealCategory: String = AiNutritionEngine.inferMealCategoryFromClock(),
        targetDateIso: String = DateUtils.todayIso()
    ) = viewModelScope.launch {
        withContext(Dispatchers.IO) {
            centralLoggingService.savePackagedFoodBarcode(entity)
        }
        val snap = _state.value
        val diet = snap.profile.dietaryPreference
        val allergies = snap.personalizationProfile?.allergiesCsv?.ifBlank { snap.profile.allergies }
            ?: snap.profile.allergies
        val item = AiNutritionEngine.reviewItemFromPackagedBarcode(
            barcodeItem = entity,
            servings = 1.0,
            mealCategory = mealCategory,
            dietaryPreference = diet,
            allergiesCsv = allergies
        )
        _pendingAiMealReview.value = AiNutritionEngine.ParsedMealReview(
            originalInput = entity.productName,
            targetDateIso = targetDateIso,
            mealCategory = mealCategory,
            items = listOf(item),
            overallSource = AiNutritionEngine.NutritionDataSource.LABEL_OCR
        )
        _pendingDetailedOcrLabel.value = null
        _pendingBarcodeLookup.value = null
        _aiMealStatusMessage.value = "Saved '${entity.productName}' locally for future barcode scans. Review & confirm to log."
    }

    fun previewMealShortcut(
        shortcut: AiNutritionEngine.SmartMealShortcut,
        targetDateIso: String = DateUtils.todayIso()
    ) {
        _pendingAiMealReview.value = AiNutritionEngine.ParsedMealReview(
            originalInput = shortcut.title,
            targetDateIso = targetDateIso,
            mealCategory = shortcut.mealCategory,
            items = shortcut.items,
            isRepeatIntent = true,
            repeatSourceLabel = shortcut.title,
            overallSource = shortcut.source
        )
        _aiMealStatusMessage.value = "Loaded '${shortcut.title}' — review and confirm to log."
    }

    /**
     * 1-tap logging for user-verified Saved Combos that carry zero dietary/allergy warnings
     * and zero open clarifications; always falls back to preview card if any warning exists.
     */
    fun quickLogSavedShortcut(
        shortcut: AiNutritionEngine.SmartMealShortcut,
        targetDateIso: String = DateUtils.todayIso()
    ) = viewModelScope.launch {
        val review = AiNutritionEngine.ParsedMealReview(
            originalInput = shortcut.title,
            targetDateIso = targetDateIso,
            mealCategory = shortcut.mealCategory,
            items = shortcut.items,
            isRepeatIntent = true,
            repeatSourceLabel = shortcut.title,
            overallSource = shortcut.source
        )
        if (shortcut.comboId == null || review.hasWarnings || review.hasClarifications || review.selectedItems.isEmpty()) {
            previewMealShortcut(shortcut, targetDateIso)
            return@launch
        }
        val res = withContext(Dispatchers.IO) {
            centralLoggingService.confirmMealReview(review, saveAsComboName = null)
        }
        if (res.success) {
            _quickLogUndoAvailable.value = res.undoAvailable
        }
        notify(res.message)
    }

    fun togglePendingMealReviewItem(itemId: String) {
        _pendingAiMealReview.update { rev ->
            rev?.copy(items = rev.items.map { if (it.itemId == itemId) it.copy(isSelected = !it.isSelected) else it })
        }
    }

    fun scalePendingMealReviewItemGrams(itemId: String, newGrams: Double) {
        _pendingAiMealReview.update { rev ->
            rev?.copy(items = rev.items.map { item ->
                if (item.itemId == itemId) AiNutritionEngine.scaleReviewItemGrams(item, newGrams) else item
            })
        }
    }

    fun updatePendingMealReviewItemMacros(itemId: String, kcal: Double, proteinG: Double, grams: Double) {
        _pendingAiMealReview.update { rev ->
            rev?.copy(items = rev.items.map { item ->
                if (item.itemId == itemId) {
                    AiNutritionEngine.updateItemMacrosInline(item, kcal = kcal, proteinG = proteinG, grams = grams)
                } else item
            })
        }
    }

    fun applyPendingMealReviewClarification(itemId: String, option: AiNutritionEngine.ClarificationOption) {
        val catalog = _state.value.foods
        _pendingAiMealReview.update { rev ->
            rev?.copy(items = rev.items.map { item ->
                if (item.itemId == itemId) AiNutritionEngine.applyClarificationToItem(item, option, catalog) else item
            })
        }
    }

    fun dismissPendingMealReview() {
        _pendingAiMealReview.value = null
        _aiMealStatusMessage.value = ""
    }

    fun confirmPendingMealReview(saveAsComboName: String? = null) = viewModelScope.launch {
        val review = _pendingAiMealReview.value ?: return@launch
        val res = withContext(Dispatchers.IO) {
            centralLoggingService.confirmMealReview(review, saveAsComboName = saveAsComboName)
        }
        if (res.success) {
            _pendingAiMealReview.value = null
            _aiMealStatusMessage.value = ""
            _quickLogUndoAvailable.value = res.undoAvailable
        }
        notify(res.message)
    }

    fun undoLatestQuickLog() = viewModelScope.launch {
        val res = withContext(Dispatchers.IO) {
            centralLoggingService.undoLatestQuickLog()
        }
        _quickLogUndoAvailable.value = false
        notify(res.message)
    }

    fun refreshWidgetsNow() {
        refreshWidgets()
    }

    // -------------------------------------------------------------------------
    // PHASE 5.8F — PRIME, TRAIN, RECOVER & BEAST GUARDIAN ACTIONS
    // -------------------------------------------------------------------------

    fun setActiveLifecyclePhase(phase: String, focusedExerciseId: String? = null) {
        val normalized = phase.uppercase()
        _state.update { it.copy(activeLifecyclePhase = normalized) }
        com.example.data.logging.WidgetPreferencesStore.setActiveLifecyclePhase(getApplication(), normalized)
        if (!focusedExerciseId.isNullOrBlank()) {
            com.example.data.logging.WidgetPreferencesStore.setActiveLifecycleExerciseId(getApplication(), focusedExerciseId)
        }
        refreshWidgets()
    }

    fun submitReadinessCheckin(
        sessionId: Long?,
        energy: Int,
        soreness: Int,
        fatigue: Int,
        sleepHoursSelfReported: Double?,
        availableMinutes: Int,
        redFlags: Set<com.example.core.BeastGuardianSafetyEngine.SafetyRedFlag>,
        plannedExercises: List<ExerciseEntity>
    ) = viewModelScope.launch {
        val today = DateUtils.todayIso()
        val cur = _state.value
        val activeReports = cur.bodyDiscomfortReports.filter { it.isActive }
        val importedSleep = cur.sleepLogs.firstOrNull { it.localDate == today }
            ?: cur.sleepLogs.firstOrNull()
        val existingRecovery = cur.recoveryLogs.firstOrNull { it.localDate == today }
        val input = com.example.core.BeastGuardianSafetyEngine.ReadinessInput(
            localDate = today,
            sleepHoursSelfReported = sleepHoursSelfReported,
            importedSleepLog = importedSleep,
            existingRecoveryLog = existingRecovery,
            energyRating = energy.coerceIn(1, 5),
            sorenessRating = soreness.coerceIn(1, 5),
            fatigueRating = fatigue.coerceIn(1, 5),
            jointDiscomfortPresent = activeReports.isNotEmpty(),
            availableMinutes = availableMinutes.coerceIn(10, 120),
            reportedRedFlags = redFlags.toList(),
            activeDiscomfortReports = activeReports,
            profile = cur.personalizationProfile
        )
        val evaluation = com.example.core.BeastGuardianSafetyEngine.evaluateReadinessAndSafety(
            input = input,
            plannedExercises = plannedExercises,
            allExercises = cur.exercises
        )
        val checkinEntity = com.example.core.BeastGuardianSafetyEngine.toReadinessCheckinEntity(
            input = input,
            evaluation = evaluation,
            sessionId = sessionId
        )
        withContext(Dispatchers.IO) {
            repository.saveWorkoutReadinessCheckin(checkinEntity)
            repository.evaluateAndUnlockPhase58FAchievements(today)
        }
        val shouldStop = !evaluation.allowProceedWithTraining
        if (shouldStop) {
            _state.update { it.copy(activeSessionStoppedForSafety = true) }
        } else {
            setActiveLifecyclePhase("PRIME")
        }
        notify("Beast Guardian: ${evaluation.decisionState.label}")
        refreshWidgets()
    }

    fun saveBodyDiscomfortReport(
        bodyRegionKey: String,
        side: String,
        reportKind: String,
        severity: Int,
        onset: String,
        hasSwelling: Boolean,
        isClinicianRestriction: Boolean,
        notes: String
    ) = viewModelScope.launch {
        val today = DateUtils.todayIso()
        withContext(Dispatchers.IO) {
            repository.saveBodyDiscomfortReport(
                BodyDiscomfortReportEntity(
                    localDate = today,
                    bodyRegion = bodyRegionKey,
                    side = side,
                    reportKind = if (isClinicianRestriction) "CLINICIAN_RESTRICTION" else reportKind,
                    severity = severity.coerceIn(1, 5),
                    onset = onset,
                    hasSwelling = hasSwelling,
                    notes = notes.trim(),
                    isClinicianRestriction = isClinicianRestriction,
                    isActive = true
                )
            )
            repository.evaluateAndUnlockPhase58FAchievements(today)
        }
        notify("Body Map region updated conservatively (never shown on widgets).")
        refreshWidgets()
    }

    fun resolveBodyDiscomfortReport(reportId: Long) = viewModelScope.launch {
        withContext(Dispatchers.IO) {
            repository.resolveBodyDiscomfortReport(reportId)
        }
        notify("Discomfort report marked resolved.")
        refreshWidgets()
    }

    fun generateAndAddRampUpSets(
        sessionId: Long,
        exercise: ExerciseEntity,
        workingTargetWeightKg: Double?
    ) = viewModelScope.launch {
        val cur = _state.value
        val exp = cur.personalizationProfile?.experienceLevel ?: "INTERMEDIATE"
        val hasCaution = cur.bodyDiscomfortReports.any { it.isActive }
        val plan = com.example.core.PrimeWarmupEngine.generateRampUpSets(
            exercise = exercise,
            plannedWorkingWeightKg = workingTargetWeightKg,
            experienceLevel = exp,
            hasActiveSorenessOrCaution = hasCaution
        )
        val inserted = withContext(Dispatchers.IO) {
            repository.insertRampUpSetsForExercise(sessionId, exercise, plan)
        }
        if (inserted > 0) {
            setActiveLifecyclePhase("RAMP_UP", exercise.id)
            notify("Added $inserted warm-up ramp-up set(s) (excluded from PRs & volume).")
        } else {
            notify("Warm-up ramp-up sets already present or not needed for this movement.")
        }
    }

    fun completePrimeWarmup(
        sessionId: Long?,
        durationSec: Int,
        planSummary: String,
        completedMovementIds: List<String>,
        skipped: Boolean = false
    ) = viewModelScope.launch {
        val xp = withContext(Dispatchers.IO) {
            repository.recordLifecyclePhaseCompletion(
                sessionId = sessionId,
                phase = "PRIME",
                status = if (skipped) "SKIPPED" else "COMPLETED",
                durationSec = durationSec,
                planSummary = planSummary,
                completedMovementIdsCsv = completedMovementIds.joinToString(",")
            )
        }
        setActiveLifecyclePhase("MAIN")
        notify(
            when {
                skipped -> "PRIME warm-up skipped — moving to Main Training."
                xp > 0 -> "PRIME warm-up complete (+$xp XP) — ready to train!"
                else -> "PRIME warm-up complete (daily warm-up XP cap already earned today)."
            }
        )
    }

    fun completeResetCooldown(
        sessionId: Long?,
        durationSec: Int,
        planSummary: String,
        completedMovementIds: List<String>,
        skipped: Boolean = false
    ) = viewModelScope.launch {
        val xp = withContext(Dispatchers.IO) {
            repository.recordLifecyclePhaseCompletion(
                sessionId = sessionId,
                phase = "RESET",
                status = if (skipped) "SKIPPED" else "COMPLETED",
                durationSec = durationSec,
                planSummary = planSummary,
                completedMovementIdsCsv = completedMovementIds.joinToString(",")
            )
        }
        setActiveLifecyclePhase("RECOVER")
        notify(
            when {
                skipped -> "RESET cooldown skipped."
                xp > 0 -> "RESET cooldown complete (+$xp XP). Well earned!"
                else -> "RESET cooldown complete (daily cooldown XP cap already earned today)."
            }
        )
    }

    fun logActiveRecoveryOrRestDay(
        isCompleteRestDay: Boolean,
        durationSec: Int,
        planSummary: String,
        completedMovementIds: List<String>
    ) = viewModelScope.launch {
        val xp = withContext(Dispatchers.IO) {
            repository.recordLifecyclePhaseCompletion(
                sessionId = null,
                phase = "RECOVER",
                status = "COMPLETED",
                durationSec = durationSec,
                planSummary = planSummary,
                completedMovementIdsCsv = completedMovementIds.joinToString(",")
            )
        }
        setActiveLifecyclePhase("RECOVER")
        notify(
            when {
                isCompleteRestDay -> "Complete Rest Day logged — streak protected with zero penalty."
                xp > 0 -> "Active Recovery session logged (+$xp XP, streak protected)."
                else -> "Active Recovery session logged (streak protected)."
            }
        )
    }

    fun triggerGuardianSafetyStop(sessionId: Long?, reason: String) = viewModelScope.launch {
        val res = withContext(Dispatchers.IO) {
            val stopRes = centralLoggingService.recordSafetyStop(sessionId = sessionId, reason = reason)
            repository.evaluateAndUnlockPhase58FAchievements(DateUtils.todayIso())
            stopRes
        }
        _state.update {
            it.copy(
                activeSessionStoppedForSafety = true,
                activeLifecyclePhase = "RECOVER"
            )
        }
        com.example.data.logging.WidgetPreferencesStore.setActiveLifecyclePhase(getApplication(), "RECOVER")
        triggerCharacterReaction(com.example.ui.character.CharacterReactionEventType.GUARDIAN_SAFETY)
        notify(res.message)
        refreshWidgets()
    }

    // =========================================================================
    // PHASE 7 — LIVING 3D CHARACTERS, ASCENSION RPG ENGINE & AUTOMATION ACTIONS
    // =========================================================================

    fun triggerCharacterReaction(type: com.example.ui.character.CharacterReactionEventType) {
        _activeCharacterReactionClip.value = type.clip
    }

    fun clearCharacterReaction() {
        _activeCharacterReactionClip.value = null
    }

    fun updateCharacterLoadout(transform: (CharacterEquipmentLoadoutEntity) -> CharacterEquipmentLoadoutEntity) =
        viewModelScope.launch {
            val updated = transform(_state.value.characterLoadout)
            withContext(Dispatchers.IO) {
                repository.saveCharacterLoadout(updated)
            }
        }

    fun equipCosmetic(slot: com.example.core.AscensionRpgEngine.CosmeticSlot, cosmeticId: String, displayName: String) =
        viewModelScope.launch {
            val current = _state.value.characterLoadout
            val updated = when (slot) {
                com.example.core.AscensionRpgEngine.CosmeticSlot.ARMOR_FINISH -> current.copy(armorFinishId = cosmeticId)
                com.example.core.AscensionRpgEngine.CosmeticSlot.CROWN -> current.copy(crownStyleId = cosmeticId)
                com.example.core.AscensionRpgEngine.CosmeticSlot.CAPE -> current.copy(capeStyleId = cosmeticId)
                com.example.core.AscensionRpgEngine.CosmeticSlot.AURA -> current.copy(auraColorId = cosmeticId)
                com.example.core.AscensionRpgEngine.CosmeticSlot.PEDESTAL -> current.copy(pedestalStyleId = cosmeticId)
                com.example.core.AscensionRpgEngine.CosmeticSlot.POSE -> current.copy(idlePoseId = cosmeticId)
            }
            withContext(Dispatchers.IO) { repository.saveCharacterLoadout(updated) }
            notify("Equipped $displayName on your 3D Character.")
        }

    fun setCharacterChamberRenderMode(mode: com.example.ui.character.CharacterChamberRenderMode) {
        updateCharacterLoadout { it.copy(renderModePreference = mode.key) }
        notify("Character display switched to ${mode.label}.")
    }

    fun setWarriorHelmetEnabled(enabled: Boolean) {
        com.example.data.logging.WidgetPreferencesStore.setWarriorHelmetEnabled(getApplication(), enabled)
        _state.update { it.copy(warriorHelmetEnabled = enabled) }
        notify(if (enabled) "Corinthian helmet equipped." else "Corinthian helmet removed.")
    }

    fun setCompactDashboardMode(enabled: Boolean) {
        updateCharacterLoadout { it.copy(compactDashboardMode = enabled) }
    }

    fun setHideVirtualAttributes(hidden: Boolean) {
        updateCharacterLoadout { it.copy(hideVirtualAttributes = hidden) }
    }

    fun completeRpgQuest(questId: String) = viewModelScope.launch {
        val completed = withContext(Dispatchers.IO) {
            val q = repository.completeRpgQuest(questId)
            repository.syncSkillTreeProgress()
            q
        }
        if (completed != null) {
            triggerCharacterReaction(com.example.ui.character.CharacterReactionEventType.QUEST_COMPLETED)
            notify("Quest completed: ${completed.title} (+${completed.rewardXp} XP)!")
            refreshWidgets()
        }
    }

    fun replaceRpgQuest(questId: String) = viewModelScope.launch {
        val swapped = withContext(Dispatchers.IO) { repository.replaceRpgQuest(questId) }
        if (swapped != null) {
            notify("Quest replaced with zero penalty: ${swapped.title}.")
        }
    }

    fun toggleBossCampaign(campaignId: String) = viewModelScope.launch {
        val updated = withContext(Dispatchers.IO) { repository.toggleCampaignActiveOrPaused(campaignId) }
        if (updated != null) {
            val statusMsg = when {
                updated.isPaused -> "Campaign paused (zero penalty): ${updated.title}."
                updated.status == "ACTIVE" -> "Campaign active: ${updated.title} — ${updated.bossTitle}."
                else -> "${updated.title} updated."
            }
            notify(statusMsg)
        }
    }

    fun advanceBossCampaignMilestone(campaignId: String) = viewModelScope.launch {
        val updated = withContext(Dispatchers.IO) {
            val c = repository.advanceCampaignMilestone(campaignId)
            repository.syncSkillTreeProgress()
            c
        }
        if (updated != null) {
            if (updated.status == "COMPLETED") {
                triggerCharacterReaction(com.example.ui.character.CharacterReactionEventType.RANK_UP)
                notify("Boss Campaign cleared: ${updated.title} (+250 XP & Cosmetic unlocked)!")
            } else {
                triggerCharacterReaction(com.example.ui.character.CharacterReactionEventType.WORKOUT_COMPLETED)
                notify("Milestone ${updated.completedMilestones}/${updated.totalMilestones} logged for ${updated.title}.")
            }
            refreshWidgets()
        }
    }

    fun refreshSkillTreeUnlocks() = viewModelScope.launch {
        val count = withContext(Dispatchers.IO) { repository.syncSkillTreeProgress() }
        if (count > 0) {
            triggerCharacterReaction(com.example.ui.character.CharacterReactionEventType.PR_ACHIEVED)
            notify("Unlocked $count new Skill Tree milestone${if (count > 1) "s" else ""}!")
        } else {
            notify("Skill Tree is synced with your verified Room logs.")
        }
    }

    fun updateAutomationPreferences(transform: (AutomationPreferencesEntity) -> AutomationPreferencesEntity) =
        viewModelScope.launch {
            val updated = transform(_state.value.automationPreferences)
            withContext(Dispatchers.IO) {
                repository.saveAutomationPreferences(updated)
            }
            // Schedule or update WorkManager reminders cleanly without inventing impossible OS guarantees
            if (updated.morningBriefingEnabled) {
                val appState = _state.value
                val configs = withContext(Dispatchers.IO) { repository.dao.getReminderConfigsOnce() }
                runCatching {
                    com.example.notifications.BeastReminderScheduler.syncAllReminders(
                        context = getApplication(),
                        masterEnabled = appState.settings.remindersEnabled,
                        configs = configs
                    )
                }
            }
        }
}

