package com.example.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey val id: Int = 1,
    val name: String = "",
    val age: Int? = null,
    val sex: String = "Unspecified",
    val heightCm: Double? = null,
    val city: String = "",
    val country: String = "",
    val currency: String = "INR",
    val timezone: String = "",
    val experienceMonths: Int? = null,
    val trainingDaysPerWeek: Int = 4,
    val preferredWorkoutTime: String = "Flexible",
    val officeDepartureTime: String = "09:00",
    val officeReturnTime: String = "18:00",
    val commuteMinutes: Int = 30,
    val gymTravelMinutes: Int = 15,
    val livesWithFamily: Boolean = false,
    val dietaryPreference: String = "Balanced",
    val medicalConditions: String = "",
    val injuries: String = "",
    val allergies: String = "",
    val totalAvailableMonthlyInr: Double = 0.0,
    val essentialExpensesMonthlyInr: Double = 0.0,
    val monthlyFitnessBudgetInr: Double = 0.0,
    val onboardingCompleted: Boolean = false,
    val transformationStartDate: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "fitness_goals")
data class FitnessGoalsEntity(
    @PrimaryKey val id: Int = 1,
    val baselineWeightKg: Double? = null,
    val targetWeightKg: Double = 0.0,
    val targetBodyFatPct: Double = 0.0,
    val milestoneWeightsCsv: String = "",
    val dailyCalories: Int = 2000,
    val proteinMinG: Int = 90,
    val proteinTargetG: Int = 120,
    val proteinHighG: Int = 145,
    val carbsG: Int = 230,
    val fatG: Int = 65,
    val fibreG: Int = 28,
    val waterTargetMl: Int = 2500,
    val stepsTarget: Int = 8000,
    val sleepHoursTarget: Double = 7.5,
    val weeklyLossTargetKg: Double = 0.0,
    val weeklyLiftingDaysTarget: Int = 4,
    val activeProgramId: String = "full_body_3day",
    val preferredWorkoutMode: String = "BEAST", // BEAST, BUSY, SURVIVAL
    val firstTwoWeeksRampUp: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val darkTheme: Boolean = true,
    val aiCoachEnabled: Boolean = false, // OFF by default per Section 37!
    val aiConsentGranted: Boolean = false,
    val aiShareSummaryLogs: Boolean = false,
    val gamificationEnabled: Boolean = true,
    val hiddenDashboardCardsCsv: String = "",
    val dashboardCardOrderCsv: String = "mission,macros,hydration_steps,weight,discipline,finance,pr_milestones,recovery",
    val remindersEnabled: Boolean = true,
    val aiDailyRequestDate: String = "",
    val aiDailyRequestCount: Int = 0,
    val aiDailyCap: Int = 15,
    val healthConnectEnabled: Boolean = false,
    // Project Beast Mode 2.0 — The Ascension settings
    val selectedThemeId: String = "beast_lime",
    val motivationStyle: String = "Spartan", // Spartan, Stoic, Calm, Athletic, Minimal, Disabled
    val dailySplashEnabled: Boolean = true,
    val lastSplashDate: String = "",
    val reducedMotion: Boolean = false,
    val rankUpSoundEnabled: Boolean = true,
    val rankUpHapticsEnabled: Boolean = true,
    val biometricLockEnabled: Boolean = false,
    val privacyHideWeight: Boolean = false,
    val privacyHideNutrition: Boolean = false,
    val privacyHideFinance: Boolean = false,
    val privacyHidePhotos: Boolean = false,
    val privacyHideJournal: Boolean = false,
    val widgetPrivacyHideWeight: Boolean = false,
    val widgetPrivacyHideNutrition: Boolean = false,
    val widgetPrivacyHideFinance: Boolean = false,
    val quietHoursStartHour: Int = 22,
    val quietHoursEndHour: Int = 6,
    val maxDailyNotifications: Int = 6,
    val notificationSoundEnabled: Boolean = true,
    val notificationVibrateEnabled: Boolean = true,
    val comebackThresholdDays: Int = 4,
    val aiMealPhotoEnabled: Boolean = false,
    val aiMealPhotoConsent: Boolean = false,
    val lastHealthConnectSyncMs: Long = 0L,
    val customRankThresholdsCsv: String = "0,500,1500,2500,5000,10000,20000,35000,50000,100000",
    val selectedEmblemStyle: String = "classic",
    val selectedTitleOverride: String = "",
    val widgetThemeId: String = "match_app",
    // Cult Command Centre settings
    val cultLocationReminderEnabled: Boolean = false,
    val cultLocationRadiusMeters: Int = 250,
    val widgetPrivacyHideCultValue: Boolean = false,
    val lastHealthConnectOriginsCsv: String = "",
    val aiInBodyEnabled: Boolean = false,
    val aiInBodyConsent: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "body_measurements", indices = [Index("localDate")])
data class BodyMeasurementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val localDate: String,
    val weightKg: Double? = null,
    val bodyFatPct: Double? = null,
    val skeletalMuscleKg: Double? = null,
    val fatMassKg: Double? = null,
    val fatFreeMassKg: Double? = null,
    val waistCm: Double? = null,
    val hipCm: Double? = null,
    val chestCm: Double? = null,
    val shouldersCm: Double? = null,
    val upperArmCm: Double? = null,
    val forearmCm: Double? = null,
    val thighCm: Double? = null,
    val calfCm: Double? = null,
    val visceralFatLevel: Int? = null,
    val restingHr: Int? = null,
    val systolicBp: Int? = null,
    val diastolicBp: Int? = null,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "inbody_reports", indices = [Index("testDate")])
data class InBodyReportEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val testDate: String, // yyyy-MM-dd
    val testTime: String = "",
    val deviceName: String = "InBody 260",
    val isConfirmed: Boolean = true,
    val weightKg: Double,
    val heightCm: Double? = null,
    val bmi: Double? = null,
    val bodyFatPct: Double? = null,
    val fatMassKg: Double? = null,
    val skeletalMuscleKg: Double? = null,
    val fatFreeMassKg: Double? = null,
    val totalBodyWaterL: Double? = null,
    val bodyProteinKg: Double? = null,
    val mineralsKg: Double? = null,
    val bmrKcal: Int? = null,
    val recommendedCalories: Int? = null,
    val inBodyScore: Int? = null,
    val waistHipRatio: Double? = null,
    val visceralFatLevel: Int? = null,
    val smi: Double? = null,
    val obesityDegreePct: Int? = null,
    val targetWeightKg: Double? = null,
    val suggestedFatReductionKg: Double? = null,
    val suggestedMuscleAdjustmentKg: Double? = null,
    val segLeanLeftArm: Double? = null,
    val segLeanRightArm: Double? = null,
    val segLeanTrunk: Double? = null,
    val segLeanLeftLeg: Double? = null,
    val segLeanRightLeg: Double? = null,
    val segFatLeftArm: Double? = null,
    val segFatRightArm: Double? = null,
    val segFatTrunk: Double? = null,
    val segFatLeftLeg: Double? = null,
    val segFatRightLeg: Double? = null,
    val photoPath: String? = null,
    val notes: String = "",
    val dataSource: String = "MANUAL",
    val reportType: String = "STANDARD",
    val originalUnits: String = "METRIC",
    val normalizedUnits: String = "METRIC",
    val fingerprintHash: String = "",
    val reportedAge: Int? = null,
    val icwL: Double? = null,
    val ecwL: Double? = null,
    val ecwTbwRatio: Double? = null,
    val dryLeanMassKg: Double? = null,
    val softLeanMassKg: Double? = null,
    val bodyCellMassKg: Double? = null,
    val boneMineralContentKg: Double? = null,
    val wholeBodyPhaseAngleDeg: Double? = null,
    val fmi: Double? = null,
    val ffmi: Double? = null,
    val visceralFatAreaCm2: Double? = null,
    val waistCircumferenceCm: Double? = null,
    val segmentalDetailsJson: String = "{}",
    val historicalSeriesJson: String = "[]",
    val provenanceJson: String = "{}",
    val aiAssistedFieldsCsv: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "progress_photos", indices = [Index("localDate")])
data class ProgressPhotoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val localDate: String,
    val pose: String, // Front, Side, Back, Flexed
    val filePath: String,
    val weightKg: Double? = null,
    val waistCm: Double? = null,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "exercise_library")
data class ExerciseEntity(
    @PrimaryKey val id: String,
    val name: String,
    val primaryMuscle: String,
    val secondaryMuscles: String,
    val equipment: String,
    val loadType: String, // DUMBBELL_PER_HAND, BARBELL_TOTAL, MACHINE, BODYWEIGHT
    val isCompound: Boolean,
    val defaultRestSec: Int,
    val techniqueCues: String,
    val commonMistakes: String,
    val safetyNotes: String,
    val alternatives: String,
    val isCustom: Boolean = false,
    val trackingType: String = "",
    val defaultDurationSec: Int? = null,
    val isUnilateral: Boolean = false,
    val defaultUnitPreference: String = ""
)

@Entity(tableName = "workout_programs")
data class WorkoutProgramEntity(
    @PrimaryKey val id: String,
    val name: String,
    val daysPerWeek: Int,
    val description: String,
    val isBuiltIn: Boolean = true
)

@Entity(tableName = "workout_templates", indices = [Index("programId")])
data class WorkoutTemplateEntity(
    @PrimaryKey val id: String,
    val programId: String,
    val dayOfWeek: Int, // 1=Mon..7=Sun
    val title: String,
    val subtitle: String,
    val isOptionalCardio: Boolean = false,
    val isRestDay: Boolean = false,
    val exercisesJson: String // JSON array of {exerciseId, sets, repMin, repMax, restSec, priority}
)

@Entity(tableName = "workout_sessions", indices = [Index("localDate")])
data class WorkoutSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val localDate: String,
    val templateId: String,
    val templateTitle: String,
    val mode: String, // BEAST, BUSY, SURVIVAL, CUSTOM
    val startedAtMs: Long,
    val finishedAtMs: Long? = null,
    val isCompleted: Boolean = false,
    val isDraft: Boolean = true,
    val restTimerEndAtMs: Long? = null,
    val restTimerDurationSec: Int = 120,
    val totalWorkingSets: Int = 0,
    val totalReps: Int = 0,
    val totalVolumeKg: Double = 0.0,
    val notes: String = "",
    val pausedAtMs: Long? = null,
    val totalPausedMs: Long = 0L
)

@Entity(tableName = "workout_sets", indices = [Index("sessionId"), Index("exerciseId")])
data class WorkoutSetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val exerciseId: String,
    val exerciseName: String,
    val primaryMuscle: String,
    val loadType: String,
    val exerciseOrder: Int,
    val setNumber: Int,
    val isWarmup: Boolean = false,
    val targetRepMin: Int = 8,
    val targetRepMax: Int = 12,
    val weightKg: Double = 0.0,
    val reps: Int = 0,
    val rir: Int? = 2,
    val isCompleted: Boolean = false,
    val isPr: Boolean = false,
    val notes: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val trackingType: String = "",
    val durationSec: Int? = null,
    val targetDurationSec: Int? = null,
    val targetDistanceMeters: Double? = null,
    val side: String = "NONE",
    val leftReps: Int? = null,
    val rightReps: Int? = null,
    val leftDurationSec: Int? = null,
    val rightDurationSec: Int? = null,
    val distanceMeters: Double? = null,
    val speedKmh: Double? = null,
    val inclinePct: Double? = null,
    val paceSecPerKm: Int? = null,
    val resistanceLevel: String? = null,
    val bandColorOrTension: String? = null,
    val assistanceKg: Double? = null,
    val rounds: Int? = null,
    val workSec: Int? = null,
    val restSecInterval: Int? = null,
    val breathingCycles: Int? = null,
    val metricsJson: String = ""
)

@Entity(
    tableName = "exercise_timer_states",
    indices = [Index("sessionId"), Index("setId")]
)
data class ExerciseTimerStateEntity(
    @PrimaryKey val timerKey: String,
    val sessionId: Long = 0L,
    val setId: Long = 0L,
    val exerciseId: String = "",
    val mode: String = "COUNTDOWN", // COUNTDOWN, COUNTUP
    val targetSec: Int = 45,
    val elapsedBeforePauseMs: Long = 0L,
    val startedAtMs: Long? = null,
    val isRunning: Boolean = false,
    val currentSide: String = "NONE", // NONE, LEFT, RIGHT
    val leftElapsedSec: Int = 0,
    val rightElapsedSec: Int = 0,
    val autoSwitchSide: Boolean = false,
    val soundEnabled: Boolean = false,
    val hapticEnabled: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "personal_records", indices = [Index("exerciseId")])
data class PersonalRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val exerciseId: String,
    val exerciseName: String,
    val loadType: String,
    val recordType: String, // WEIGHT, ESTIMATED_1RM, VOLUME, MAX_HOLD_SEC, MAX_REPS, BEST_DISTANCE_M, BEST_CARRY_SCORE
    val value: Double,
    val weightKg: Double,
    val reps: Int,
    val localDate: String,
    val sessionId: Long,
    val unit: String = "kg",
    val secondaryValue: Double? = null,
    val summaryLabel: String = ""
)

@Entity(tableName = "cardio_sessions", indices = [Index("localDate")])
data class CardioSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val localDate: String,
    val activityType: String, // Incline Walk, Cycling, Walking, Treadmill, Elliptical, Mobility
    val durationMin: Int,
    val distanceKm: Double? = null,
    val intensity: String = "Moderate",
    val avgHr: Int? = null,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "food_database")
data class FoodItemEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String,
    val isHouseholdStaple: Boolean,
    val availabilityStatus: String = "FAMILY", // FAMILY, PERSONAL, HOME, UNAVAILABLE
    val defaultUnit: String, // g, ml, piece, katori, tbsp, scoop
    val gramsPerUnit: Double,
    val isRawRef: Boolean,
    val cookedYieldFactor: Double = 1.0,
    val kcalPer100g: Double,
    val proteinPer100g: Double,
    val carbsPer100g: Double,
    val fatPer100g: Double,
    val fibrePer100g: Double,
    val pricePerKgInr: Double,
    val sourceLabel: String = "IFCT/USDA Ref",
    val isFavourite: Boolean = false,
    val isCustom: Boolean = false
)

@Entity(tableName = "food_logs", indices = [Index("localDate")])
data class FoodLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val localDate: String,
    val mealCategory: String, // Pre-Workout, Breakfast, Morning Snack, Lunch, Evening Snack, Dinner, Other
    val foodId: String,
    val foodName: String,
    val quantityAmount: Double,
    val unitLabel: String,
    val gramsEquivalent: Double,
    val isRawEntry: Boolean,
    val kcal: Double,
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double,
    val fibreG: Double,
    val costInr: Double = 0.0,
    val isHousehold: Boolean = true,
    val notes: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "meal_templates")
data class MealTemplateEntity(
    @PrimaryKey val id: String,
    val name: String,
    val mealCategory: String,
    val dietType: String, // Veg, Eggetarian, Non-Veg
    val prepTimeMin: Int,
    val isHouseholdOnly: Boolean,
    val isNoCook: Boolean,
    val isOfficeFriendly: Boolean,
    val itemsJson: String, // JSON array of {foodId, foodName, qty, unit, grams, kcal, protein, carbs, fat, fibre}
    val totalKcal: Double,
    val totalProteinG: Double,
    val totalCarbsG: Double,
    val totalFatG: Double,
    val totalFibreG: Double,
    val estExtraCostInr: Double,
    val notes: String = ""
)

@Entity(tableName = "water_logs", indices = [Index("localDate")])
data class WaterLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val localDate: String,
    val amountMl: Int,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "sleep_logs", indices = [Index("localDate")])
data class SleepLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val localDate: String,
    val bedTime: String,
    val wakeTime: String,
    val durationHours: Double,
    val qualityRating: Int, // 1..5
    val notes: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "step_logs")
data class StepLogEntity(
    @PrimaryKey val localDate: String,
    val steps: Int,
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "recovery_logs")
data class RecoveryLogEntity(
    @PrimaryKey val localDate: String,
    val energyRating: Int, // 1..5
    val sorenessRating: Int, // 1..5 (5 = very sore)
    val stressRating: Int, // 1..5 (5 = high stress)
    val readinessNote: String = "",
    val restingHr: Int? = null,
    val isPlannedOrMedicalRest: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "habit_definitions")
data class HabitDefinitionEntity(
    @PrimaryKey val key: String,
    val title: String,
    val category: String,
    val isActive: Boolean = true,
    val sortOrder: Int = 0
)

@Entity(tableName = "habit_logs", indices = [Index(value = ["localDate", "habitKey"], unique = true)])
data class HabitLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val localDate: String,
    val habitKey: String,
    val isCompleted: Boolean,
    val reflection: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "expenses", indices = [Index("localDate")])
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val localDate: String,
    val item: String,
    val category: String,
    val quantity: String = "",
    val amountInr: Double,
    val isRecurring: Boolean = false,
    val payerType: String = "Personal", // Personal, Household
    val notes: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "budgets")
data class BudgetEntity(
    @PrimaryKey val monthKey: String, // yyyy-MM
    val monthlyFitnessBudgetInr: Double,
    val totalAvailableInr: Double,
    val essentialExpensesInr: Double,
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "grocery_items")
data class GroceryItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val category: String,
    val quantityText: String,
    val estimatedCostInr: Double,
    val availability: String = "FAMILY", // HOME, FAMILY, PERSONAL, UNAVAILABLE
    val inStock: Boolean = true,
    val onShoppingList: Boolean = false
)

@Entity(tableName = "kitchen_appliances")
data class KitchenApplianceEntity(
    @PrimaryKey val name: String,
    val isOwned: Boolean = true,
    val usageTip: String
)

@Entity(tableName = "supplements")
data class SupplementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val doseText: String,
    val purchaseDate: String = "",
    val priceInr: Double = 0.0,
    val totalServings: Int = 60,
    val remainingServings: Int = 60,
    val evidenceTier: String = "Conditional",
    val isActive: Boolean = false,
    val notes: String = ""
)

@Entity(tableName = "supplement_logs", indices = [Index("localDate")])
data class SupplementLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val localDate: String,
    val supplementId: Long,
    val supplementName: String,
    val taken: Boolean = true,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "challenges")
data class ChallengeEntity(
    @PrimaryKey val key: String,
    val title: String,
    val description: String,
    val durationDays: Int,
    val startDate: String = "",
    val completedDays: Int = 0,
    val isActive: Boolean = false,
    val isCompleted: Boolean = false
)

@Entity(tableName = "achievements")
data class AchievementEntity(
    @PrimaryKey val key: String,
    val title: String,
    val description: String,
    val xpReward: Int,
    val isUnlocked: Boolean = false,
    val unlockedDate: String = "",
    val rarity: String = "Common", // Predefined difficulty tier: Common, Uncommon, Rare, Epic, Legendary
    val category: String = "Training" // Training, Nutrition, Consistency, Recovery, Finance, Milestone
)

@Entity(tableName = "xp_transactions", indices = [Index(value = ["eventKey"], unique = true)])
data class XpTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val eventKey: String, // Unique key prevents duplicate XP (Section 22)
    val localDate: String,
    val category: String,
    val xpAmount: Int,
    val description: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "weekly_reviews", indices = [Index(value = ["weekStartDate"], unique = true)])
data class WeeklyReviewEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val weekStartDate: String,
    val weekEndDate: String,
    val avgWeightKg: Double? = null,
    val prevAvgWeightKg: Double? = null,
    val workoutsCompleted: Int = 0,
    val workoutsTarget: Int = 5,
    val avgCalories: Double? = null,
    val avgProteinG: Double? = null,
    val avgSleepHours: Double? = null,
    val avgSteps: Int? = null,
    val disciplineScore: Int = 0,
    val totalSpentInr: Double = 0.0,
    val wentWell: String = "",
    val bottleneck: String = "",
    val prioritiesText: String = "",
    val suggestionsJson: String = "[]",
    val decisionStatus: String = "PENDING", // PENDING, ACCEPTED, EDITED, REJECTED
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "schedule_blocks")
data class ScheduleBlockEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timeLabel: String,
    val title: String,
    val category: String, // Sleep, Train, Fuel, Office, Prep, Recovery
    val durationMin: Int,
    val reminderEnabled: Boolean = true,
    val notes: String = "",
    val sortOrder: Int = 0
)

@Entity(tableName = "coach_messages")
data class CoachMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val role: String, // user, assistant
    val content: String,
    val engine: String, // OFFLINE_RULES, GEMINI_AI
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "action_plan_tasks")
data class ActionPlanTaskEntity(
    @PrimaryKey val id: String,
    val phaseKey: String, // NEXT_24H, WEEK_1, DAY_30
    val title: String,
    val detail: String,
    val isCompleted: Boolean = false,
    val sortOrder: Int = 0
)

@Entity(tableName = "roadmap_milestones")
data class RoadmapMilestoneEntity(
    @PrimaryKey val key: String,
    val timeframeLabel: String,
    val phaseName: String,
    val title: String,
    val targetWeightKg: Double? = null,
    val focusSummary: String,
    val isCompleted: Boolean = false,
    val completedDate: String = "",
    val sortOrder: Int = 0
)

@Entity(tableName = "recipes")
data class RecipeEntity(
    @PrimaryKey val id: String,
    val name: String,
    val servings: Int = 1,
    val mealCategory: String = "Lunch",
    val ingredientsJson: String, // JSON array of {foodId, foodName, grams, kcal, protein, carbs, fat, fibre, costInr}
    val totalKcal: Double = 0.0,
    val totalProteinG: Double = 0.0,
    val totalCarbsG: Double = 0.0,
    val totalFatG: Double = 0.0,
    val totalFibreG: Double = 0.0,
    val totalCostInr: Double = 0.0,
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "reminder_configs")
data class ReminderConfigEntity(
    @PrimaryKey val key: String,
    val title: String,
    val message: String,
    val hourOfDay: Int,
    val minute: Int,
    val frequency: String = "DAILY", // DAILY, WEEKLY, MONTHLY
    val dayOfWeekOrMonth: Int = 0, // 1..7 for WEEKLY (Mon..Sun), 1..28 for MONTHLY
    val enabled: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "daily_mission_overrides",
    indices = [Index(value = ["localDate", "missionKey"], unique = true)]
)
data class DailyMissionOverrideEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val localDate: String,
    val missionKey: String,
    val category: String = "PRIMARY", // PRIMARY, SIDE_QUEST, RECOVERY
    val status: String = "ACTIVE", // ACTIVE, SKIPPED, RESCHEDULED, COMPLETED
    val customTitle: String = "",
    val customXp: Int = 0,
    val rescheduledToDate: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "vision_board_items", indices = [Index("itemType")])
data class VisionBoardItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val itemType: String, // IMAGE, GOAL, WHY, QUOTE, MILESTONE, LETTER
    val title: String,
    val body: String = "",
    val imagePath: String? = null,
    val targetUnlockDay: Int = 0, // 0 = always visible; 30, 90, 180, 365, 730 for Letters to Future Self
    val isPinned: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "journal_entries", indices = [Index("localDate")])
data class JournalEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val localDate: String,
    val entryType: String = "DAILY", // DAILY, WEEKLY
    val wentWell: String = "",
    val challengedMe: String = "",
    val learned: String = "",
    val improveTomorrow: String = "",
    val mood: Int = 3, // 1..5
    val energy: Int = 3, // 1..5
    val motivation: Int = 3, // 1..5
    val stress: Int = 3, // 1..5
    val freeNotes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "comeback_events", indices = [Index("triggeredDate")])
data class ComebackEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val triggeredDate: String,
    val missedDays: Int,
    val chosenMode: String = "SURVIVAL", // SURVIVAL, BUSY, REDUCED_VOLUME
    val completedDate: String = "",
    val xpAwarded: Int = 0,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

// =========================================================================
// CULT COMMAND CENTRE — NATIVE CULT.FIT COMPANION ENTITIES (SCHEMA V4)
// =========================================================================

@Entity(tableName = "cult_memberships")
data class CultMembershipEntity(
    @PrimaryKey val id: Int = 1,
    val membershipType: String = "", // Never assumed; user enters e.g., Cultpass Elite / Pro / Home / Custom
    val purchaseDate: String = "",
    val activationDate: String = "",
    val expiryDate: String = "",
    val purchasePriceInr: Double = 0.0, // Never assumed
    val freezeDaysTotal: Int = 0,
    val extensionDaysTotal: Int = 0,
    val freezePeriodsJson: String = "[]", // JSON array of {startDate, endDate, days, reason}
    val extensionPeriodsJson: String = "[]", // JSON array of {addedDate, days, reason}
    val renewalEstimateInr: Double = 0.0,
    val plannedWeeklyVisits: Int = 5,
    val preferredGymName: String = "",
    val preferredGymAddress: String = "",
    val preferredGymLat: Double? = null,
    val preferredGymLng: Double? = null,
    val alternateGymsCsv: String = "",
    val renewalRemindersCsv: String = "60,30,15,7,1",
    val linkedExpenseId: Long? = null,
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "gym_attendance",
    indices = [Index("localDate"), Index("linkedSessionId")]
)
data class GymAttendanceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val localDate: String,
    val checkInTime: String, // HH:mm
    val checkOutTime: String = "",
    val durationMin: Int = 0,
    val gymLocation: String = "",
    val visitType: String = "STRENGTH", // STRENGTH, GROUP_CLASS, CARDIO, MOBILITY, MIXED
    val linkedSessionId: Long? = null,
    val sourceLabel: String = "Beast Mode Local", // Always clearly distinguished from official Cult check-in
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "cult_class_plans",
    indices = [Index("localDate")]
)
data class CultClassPlanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val localDate: String,
    val startTime: String, // HH:mm
    val durationMin: Int = 50,
    val activityType: String = "Strength", // Strength, Boxing, Yoga, Dance Fitness, Conditioning, Mobility, Other
    val className: String,
    val gymLocation: String = "",
    val instructor: String = "",
    val bookingStatus: String = "PLANNED_LOCAL", // PLANNED_LOCAL, BOOKED_EXTERNALLY, WAITLISTED, CANCELLED
    val attendanceStatus: String = "UPCOMING", // UPCOMING, ATTENDED, MISSED, REST_SWAPPED
    val recoveryNote: String = "",
    val reminderEnabled: Boolean = true,
    val sourceLabel: String = "Manually Entered", // Manually Entered | Screenshot OCR Confirmed
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "gym_equipment_profiles",
    indices = [Index("gymName")]
)
data class GymEquipmentProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val gymName: String,
    val isPreferred: Boolean = false,
    val equipmentCsv: String = "", // Comma-separated keys from the 18 Cult equipment items
    val busyEquipmentCsv: String = "", // Currently occupied items for real-time exercise swap hints
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "gym_bag_items")
data class GymBagItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val isChecked: Boolean = false,
    val isDefault: Boolean = false,
    val sortOrder: Int = 0
)

@Entity(
    tableName = "trainer_feedback",
    indices = [Index("localDate"), Index("exerciseId")]
)
data class TrainerFeedbackEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val localDate: String,
    val trainerName: String,
    val exerciseId: String = "",
    val exerciseName: String = "",
    val sessionId: Long? = null,
    val feedbackSummary: String,
    val formCorrections: String = "",
    val techniqueReminders: String = "",
    val suggestedAlternative: String = "",
    val personalNotes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

// =============================================================================
// PHASE 5.5 — UNIVERSAL PERSONALIZATION, TARGET HISTORY & OPT-IN WOMEN'S HEALTH
// =============================================================================

@Entity(tableName = "user_personalization_profiles")
data class UserPersonalizationProfileEntity(
    @PrimaryKey val id: Int = 1,
    val preferredName: String = "",
    val dateOfBirthIso: String = "", // Optional YYYY-MM-DD (used to compute adult age safely)
    val genderIdentity: String = "PREFER_NOT_TO_SAY", // MALE, FEMALE, NON_BINARY, SELF_DESCRIBE, PREFER_NOT_TO_SAY
    val physiologicalSexForEquations: String = "UNSPECIFIED", // UNSPECIFIED, MALE, FEMALE (strictly separate from gender identity)
    val unitSystem: String = "METRIC", // METRIC, IMPERIAL
    val primaryGoal: String = "GENERAL_FITNESS", // FAT_LOSS, BODY_RECOMPOSITION, MUSCLE_GAIN, STRENGTH, ATHLETIC_PERFORMANCE, GENERAL_FITNESS, MAINTENANCE
    val secondaryGoalsCsv: String = "",
    val experienceLevel: String = "BEGINNER", // BEGINNER, INTERMEDIATE, ADVANCED
    val availableTrainingDays: Int = 4, // 2..6
    val sessionDurationMin: Int = 45, // 15..90
    val trainingLocation: String = "GYM", // GYM, HOME, HYBRID
    val availableEquipmentCsv: String = "GYM_FULL", // GYM_FULL, DUMBBELLS, BODYWEIGHT, BARBELL, MACHINES, CABLES, BANDS
    val preferredExercisesCsv: String = "",
    val musclePrioritiesCsv: String = "BALANCED", // BALANCED, UPPER_BODY, LOWER_GLUTES, CORE_POSTURE, STRENGTH_COMPOUNDS
    val injuriesRestrictionsCsv: String = "",
    val occupationActivityLevel: String = "MODERATE", // SEDENTARY, LIGHT, MODERATE, ACTIVE, VERY_ACTIVE
    val mealPrepMinutes: Int = 30,
    val allergiesCsv: String = "",
    val householdFoodsCsv: String = "",
    val mealFrequency: Int = 3,
    val regionalCuisine: String = "Indian",
    val monthlyFoodBudgetInr: Double = 0.0,
    val monthlySupplementBudgetInr: Double = 0.0,
    val transformationPath: String = "FOUNDATION", // GREEK_GOD, GODDESS_ASCENSION, ATHLETE, FOUNDATION, STRENGTH, FAT_LOSS_RECOMP, CUSTOM
    val characterAppearanceStyle: String = "NEUTRAL_WARRIOR", // GOD_ASCENSION, GODDESS_ASCENSION, NEUTRAL_WARRIOR
    val usesManualMacroOverrides: Boolean = false,
    val safetyFlagsCsv: String = "", // PREGNANCY, BREASTFEEDING, POSTPARTUM, EATING_DISORDER_SUPPORT, MEDICAL_SUPERVISION
    val profileCompleted: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "nutrition_target_history",
    indices = [Index("effectiveDateIso")]
)
data class NutritionTargetHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val effectiveDateIso: String,
    val calories: Int,
    val proteinMinG: Int,
    val proteinTargetG: Int,
    val proteinHighG: Int,
    val carbsG: Int,
    val fatG: Int,
    val fibreG: Int,
    val waterMl: Int,
    val source: String = "CALCULATED", // CALCULATED, MANUAL, PROGRESS_ADJUSTMENT
    val methodologySummary: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "menstrual_cycles",
    indices = [Index("startDateIso")]
)
data class MenstrualCycleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startDateIso: String,
    val endDateIso: String? = null,
    val cycleLengthDays: Int? = null,
    val bleedingIntensity: String = "MODERATE", // LIGHT, MODERATE, HEAVY, SPOTTING
    val isIrregularFlag: Boolean = false,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "wellness_symptom_logs",
    indices = [Index("localDate")]
)
data class WellnessSymptomLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val localDate: String,
    val cramps: Int = 0, // 0..5
    val headache: Int = 0, // 0..5
    val fatigue: Int = 0, // 0..5
    val bloating: Int = 0, // 0..5
    val moodScore: Int = 3, // 1..5
    val cravings: Int = 0, // 0..5
    val appetite: String = "NORMAL", // LOW, NORMAL, HIGH
    val sleepQuality: Int = 3, // 1..5
    val energyLevel: Int = 3, // 1..5
    val stressLevel: Int = 3, // 1..5
    val bleedingIntensity: String = "NONE", // NONE, SPOTTING, LIGHT, MODERATE, HEAVY
    val customSymptomsCsv: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "womens_wellness_preferences")
data class WomensWellnessPreferencesEntity(
    @PrimaryKey val id: Int = 1,
    val moduleEnabled: Boolean = false, // Strictly opt-in; default OFF
    val irregularCycleMode: Boolean = false,
    val privateCycleRemindersEnabled: Boolean = false,
    val showOnWidgets: Boolean = false, // Always OFF by default; sensitive health data excluded from widgets
    val shareWithAiConsent: Boolean = false, // Separate explicit consent required before Gemini ever sees wellness summary
    val trackPcos: Boolean = false,
    val trackEndometriosis: Boolean = false,
    val trackPerimenopause: Boolean = false,
    val trackMenopause: Boolean = false,
    val pregnancySafetyMode: Boolean = false,
    val postpartumRecoveryMode: Boolean = false,
    val breastfeedingNutritionMode: Boolean = false,
    val adaptiveTrainingSuggestionsEnabled: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
)

// =============================================================================
// PHASE 6 — AI NUTRITION, SAVED MEAL COMBOS, BARCODES & UNIVERSAL QUICK LOG
// =============================================================================

@Entity(
    tableName = "saved_meal_combos",
    indices = [Index("mealCategory"), Index("lastUsedAt")]
)
data class SavedMealComboEntity(
    @PrimaryKey val id: String,
    val name: String,
    val mealCategory: String = "Lunch",
    val itemsJson: String, // JSON array of {foodId, foodName, qty, unit, grams, kcal, protein, carbs, fat, fibre, source}
    val totalKcal: Double = 0.0,
    val totalProteinG: Double = 0.0,
    val totalCarbsG: Double = 0.0,
    val totalFatG: Double = 0.0,
    val totalFibreG: Double = 0.0,
    val useCount: Int = 1,
    val isFavourite: Boolean = false,
    val lastUsedAt: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "packaged_food_barcodes")
data class PackagedFoodBarcodeEntity(
    @PrimaryKey val barcode: String,
    val productName: String,
    val brand: String = "",
    val servingSizeG: Double = 100.0,
    val kcalPer100g: Double = 0.0,
    val proteinPer100g: Double = 0.0,
    val carbsPer100g: Double = 0.0,
    val fatPer100g: Double = 0.0,
    val fibrePer100g: Double = 0.0,
    val ingredientsText: String = "",
    val sourceLabel: String = "Label OCR / Local",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "quick_log_events",
    indices = [
        Index(value = ["clientActionId"], unique = true),
        Index("actionType"),
        Index("createdAt")
    ]
)
data class QuickLogEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val clientActionId: String,
    val actionType: String, // FOOD, HYDRATION, WORKOUT_SET, SUPPLEMENT, HABIT, RECOVERY, SLEEP, BODY, EXPENSE, CARDIO, JOURNAL
    val targetIdsCsv: String = "",
    val summary: String = "",
    val isUndone: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

// =============================================================================
// PHASE 5.8F — PRIME, TRAIN, RECOVER & BEAST GUARDIAN SAFETY (ROOM SCHEMA v7)
// =============================================================================

@Entity(
    tableName = "body_discomfort_reports",
    indices = [Index("localDate"), Index("bodyRegion"), Index("isActive")]
)
data class BodyDiscomfortReportEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val localDate: String,
    val bodyRegion: String, // NECK, SHOULDERS, CHEST, UPPER_BACK, LOWER_BACK, ELBOWS, WRISTS, HIPS, GLUTES, QUADS, HAMSTRINGS, KNEES, CALVES, ANKLES, FEET
    val side: String = "BILATERAL", // LEFT, RIGHT, BILATERAL, CENTRAL
    val reportKind: String = "SORENESS", // SORENESS, PAIN, CLINICIAN_RESTRICTION
    val severity: Int = 2, // 1..5
    val onset: String = "GRADUAL", // SUDDEN, GRADUAL, POST_WORKOUT, UNKNOWN
    val durationLabel: String = "",
    val triggeringMovement: String = "",
    val hasSwelling: Boolean = false,
    val notes: String = "",
    val isClinicianRestriction: Boolean = false,
    val isActive: Boolean = true,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "workout_readiness_checkins",
    indices = [Index("localDate"), Index("sessionId")]
)
data class WorkoutReadinessCheckinEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long? = null,
    val localDate: String,
    val sleepHours: Double? = null,
    val sleepDataSource: String = "MISSING", // IMPORTED, SELF_REPORTED, MISSING
    val energyRating: Int = 3, // 1..5
    val sorenessRating: Int = 2, // 1..5 (5 = very sore)
    val fatigueRating: Int = 2, // 1..5 (5 = very fatigued)
    val jointDiscomfortPresent: Boolean = false,
    val availableMinutes: Int = 45,
    val redFlagsCsv: String = "",
    val affectedRegionsCsv: String = "",
    val guardianDecisionState: String = "NO_REPORTED_CONCERN",
    val notes: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "workout_lifecycle_logs",
    indices = [Index("localDate"), Index("sessionId"), Index("phase")]
)
data class WorkoutLifecycleLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long? = null,
    val localDate: String,
    val phase: String, // READINESS, PRIME, RAMP_UP, TRAIN, RESET, RECOVER
    val status: String, // COMPLETED, SKIPPED, STOPPED_SAFETY
    val durationSec: Int = 0,
    val completedItemsCsv: String = "",
    val stopReason: String = "",
    val xpAwarded: Int = 0,
    val timestamp: Long = System.currentTimeMillis()
)

// =============================================================================
// PHASE 7 — ASCENSION 4.0 LIVING 3D CHARACTERS, RPG ENGINE & AUTOMATION (ROOM v8)
// =============================================================================

@Entity(tableName = "character_equipment_loadout")
data class CharacterEquipmentLoadoutEntity(
    @PrimaryKey val id: Int = 1,
    val armorFinishId: String = "default_rank",
    val crownStyleId: String = "default_rank",
    val capeStyleId: String = "default_rank",
    val auraColorId: String = "default_rank",
    val pedestalStyleId: String = "default_rank",
    val idlePoseId: String = "idle_breathing",
    val renderModePreference: String = "live_3d",
    val hideVirtualAttributes: Boolean = false,
    val compactDashboardMode: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "unlocked_cosmetics")
data class UnlockedCosmeticEntity(
    @PrimaryKey val cosmeticId: String,
    val slotType: String, // ARMOR_FINISH, CROWN, CAPE, AURA, PEDESTAL, POSE
    val displayName: String,
    val unlockSource: String,
    val unlockedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "skill_tree_nodes")
data class SkillTreeNodeEntity(
    @PrimaryKey val nodeId: String,
    val branch: String, // STRENGTH, ENDURANCE, FUEL, MOBILITY, RECOVERY, CONSISTENCY
    val title: String,
    val description: String,
    val unlocked: Boolean = false,
    val unlockedAt: Long? = null,
    val requiredXp: Int = 0,
    val requiredCondition: String = ""
)

@Entity(
    tableName = "rpg_quests",
    indices = [Index("status"), Index("cadence")]
)
data class RpgQuestEntity(
    @PrimaryKey val questId: String,
    val cadence: String, // DAILY, WEEKLY, LONG_TERM, RECOVERY, COMEBACK
    val category: String,
    val title: String,
    val description: String,
    val targetCount: Int = 1,
    val currentProgress: Int = 0,
    val rewardXp: Int = 50,
    val rewardCosmeticId: String? = null,
    val status: String = "ACTIVE", // ACTIVE, COMPLETED, REPLACED, EXPIRED
    val createdDateIso: String = "",
    val expiresDateIso: String = "",
    val completedAt: Long? = null
)

@Entity(tableName = "rpg_campaigns")
data class RpgCampaignEntity(
    @PrimaryKey val campaignId: String,
    val title: String,
    val bossTitle: String,
    val themeBranch: String,
    val totalMilestones: Int = 5,
    val completedMilestones: Int = 0,
    val status: String = "NOT_STARTED", // NOT_STARTED, ACTIVE, COMPLETED
    val isPaused: Boolean = false,
    val startedDateIso: String = "",
    val completedAt: Long? = null
)

@Entity(
    tableName = "rpg_reward_events",
    indices = [Index("createdAt")]
)
data class RpgRewardEventEntity(
    @PrimaryKey val eventId: String,
    val sourceType: String, // WORKOUT, PR, QUEST, CAMPAIGN, SKILL_NODE, HABIT, NUTRITION, RECOVERY
    val sourceRefId: String,
    val xpAwarded: Int = 0,
    val cosmeticAwardedId: String? = null,
    val reactionClip: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val undone: Boolean = false
)

@Entity(tableName = "automation_preferences")
data class AutomationPreferencesEntity(
    @PrimaryKey val id: Int = 1,
    val morningBriefingEnabled: Boolean = true,
    val smartTrainingPrepEnabled: Boolean = true,
    val smartNutritionPrepEnabled: Boolean = true,
    val autoSummariesEnabled: Boolean = true,
    val coachContextEnabled: Boolean = true,
    val rpgMicroMotionEnabled: Boolean = true,
    val hapticsEnabled: Boolean = false,
    val soundFxEnabled: Boolean = false,
    val morningBriefingHour: Int = 7,
    val updatedAt: Long = System.currentTimeMillis()
)
