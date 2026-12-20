package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        UserProfileEntity::class,
        FitnessGoalsEntity::class,
        AppSettingsEntity::class,
        BodyMeasurementEntity::class,
        InBodyReportEntity::class,
        ProgressPhotoEntity::class,
        ExerciseEntity::class,
        WorkoutProgramEntity::class,
        WorkoutTemplateEntity::class,
        WorkoutSessionEntity::class,
        WorkoutSetEntity::class,
        PersonalRecordEntity::class,
        CardioSessionEntity::class,
        FoodItemEntity::class,
        FoodLogEntity::class,
        MealTemplateEntity::class,
        WaterLogEntity::class,
        SleepLogEntity::class,
        StepLogEntity::class,
        RecoveryLogEntity::class,
        HabitDefinitionEntity::class,
        HabitLogEntity::class,
        ExpenseEntity::class,
        BudgetEntity::class,
        GroceryItemEntity::class,
        KitchenApplianceEntity::class,
        SupplementEntity::class,
        SupplementLogEntity::class,
        ChallengeEntity::class,
        AchievementEntity::class,
        XpTransactionEntity::class,
        WeeklyReviewEntity::class,
        ScheduleBlockEntity::class,
        CoachMessageEntity::class,
        ActionPlanTaskEntity::class,
        RoadmapMilestoneEntity::class,
        RecipeEntity::class,
        ReminderConfigEntity::class,
        DailyMissionOverrideEntity::class,
        VisionBoardItemEntity::class,
        JournalEntryEntity::class,
        ComebackEventEntity::class,
        CultMembershipEntity::class,
        GymAttendanceEntity::class,
        CultClassPlanEntity::class,
        GymEquipmentProfileEntity::class,
        GymBagItemEntity::class,
        TrainerFeedbackEntity::class,
        // Phase 5.5 — Universal Personalization & Opt-In Women's Health
        UserPersonalizationProfileEntity::class,
        NutritionTargetHistoryEntity::class,
        MenstrualCycleEntity::class,
        WellnessSymptomLogEntity::class,
        WomensWellnessPreferencesEntity::class,
        // Phase 6 — AI Nutrition, Saved Meal Combos, Barcodes & Universal Quick Log
        SavedMealComboEntity::class,
        PackagedFoodBarcodeEntity::class,
        QuickLogEventEntity::class,
        // Phase 5.8F — Prime, Train, Recover & Beast Guardian Safety
        BodyDiscomfortReportEntity::class,
        WorkoutReadinessCheckinEntity::class,
        WorkoutLifecycleLogEntity::class,
        // Phase 7 — Ascension 4.0 Living 3D Characters, RPG Engine & Automation (Room v8)
        CharacterEquipmentLoadoutEntity::class,
        UnlockedCosmeticEntity::class,
        SkillTreeNodeEntity::class,
        RpgQuestEntity::class,
        RpgCampaignEntity::class,
        RpgRewardEventEntity::class,
        AutomationPreferencesEntity::class,
        // Phase 6.3 — Intelligent Workout Logging, Exercise Timers & InBody Scanner (Room v9)
        ExerciseTimerStateEntity::class
    ],
    version = 9,
    exportSchema = false
)
abstract class BeastDatabase : RoomDatabase() {
    abstract fun dao(): BeastDao

    companion object {
        const val DB_NAME = "project_beast_mode_v1.db"

        /**
         * Explicit non-destructive Room migration v1 -> v2.
         * Preserves 100% of existing user records, workouts, food logs, measurements, and settings.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE app_settings ADD COLUMN aiDailyRequestDate TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN aiDailyRequestCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN aiDailyCap INTEGER NOT NULL DEFAULT 15")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN healthConnectEnabled INTEGER NOT NULL DEFAULT 0")

                db.execSQL("ALTER TABLE workout_sessions ADD COLUMN pausedAtMs INTEGER")
                db.execSQL("ALTER TABLE workout_sessions ADD COLUMN totalPausedMs INTEGER NOT NULL DEFAULT 0")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `recipes` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `servings` INTEGER NOT NULL,
                        `mealCategory` TEXT NOT NULL,
                        `ingredientsJson` TEXT NOT NULL,
                        `totalKcal` REAL NOT NULL,
                        `totalProteinG` REAL NOT NULL,
                        `totalCarbsG` REAL NOT NULL,
                        `totalFatG` REAL NOT NULL,
                        `totalFibreG` REAL NOT NULL,
                        `totalCostInr` REAL NOT NULL,
                        `notes` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `reminder_configs` (
                        `key` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `message` TEXT NOT NULL,
                        `hourOfDay` INTEGER NOT NULL,
                        `minute` INTEGER NOT NULL,
                        `frequency` TEXT NOT NULL,
                        `dayOfWeekOrMonth` INTEGER NOT NULL,
                        `enabled` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`key`)
                    )
                    """.trimIndent()
                )
            }
        }

        /**
         * Explicit non-destructive Room migration v2 -> v3 for Project Beast Mode 2.0 (The Ascension).
         * Preserves 100% of existing Room database records, user history, and settings.
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE app_settings ADD COLUMN selectedThemeId TEXT NOT NULL DEFAULT 'beast_lime'")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN motivationStyle TEXT NOT NULL DEFAULT 'Spartan'")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN dailySplashEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN lastSplashDate TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN reducedMotion INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN rankUpSoundEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN rankUpHapticsEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN biometricLockEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN privacyHideWeight INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN privacyHideNutrition INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN privacyHideFinance INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN privacyHidePhotos INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN privacyHideJournal INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN widgetPrivacyHideWeight INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN widgetPrivacyHideNutrition INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN widgetPrivacyHideFinance INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN quietHoursStartHour INTEGER NOT NULL DEFAULT 22")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN quietHoursEndHour INTEGER NOT NULL DEFAULT 6")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN maxDailyNotifications INTEGER NOT NULL DEFAULT 6")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN notificationSoundEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN notificationVibrateEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN comebackThresholdDays INTEGER NOT NULL DEFAULT 4")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN aiMealPhotoEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN aiMealPhotoConsent INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN lastHealthConnectSyncMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN customRankThresholdsCsv TEXT NOT NULL DEFAULT '0,500,1500,2500,5000,10000,20000,35000,50000,100000'")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN selectedEmblemStyle TEXT NOT NULL DEFAULT 'classic'")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN selectedTitleOverride TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN widgetThemeId TEXT NOT NULL DEFAULT 'match_app'")

                db.execSQL("ALTER TABLE achievements ADD COLUMN rarity TEXT NOT NULL DEFAULT 'Common'")
                db.execSQL("ALTER TABLE achievements ADD COLUMN category TEXT NOT NULL DEFAULT 'Training'")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `daily_mission_overrides` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `localDate` TEXT NOT NULL,
                        `missionKey` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `customTitle` TEXT NOT NULL,
                        `customXp` INTEGER NOT NULL,
                        `rescheduledToDate` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_daily_mission_overrides_localDate_missionKey` ON `daily_mission_overrides` (`localDate`, `missionKey`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `vision_board_items` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `itemType` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `body` TEXT NOT NULL,
                        `imagePath` TEXT,
                        `targetUnlockDay` INTEGER NOT NULL,
                        `isPinned` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_vision_board_items_itemType` ON `vision_board_items` (`itemType`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `journal_entries` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `localDate` TEXT NOT NULL,
                        `entryType` TEXT NOT NULL,
                        `wentWell` TEXT NOT NULL,
                        `challengedMe` TEXT NOT NULL,
                        `learned` TEXT NOT NULL,
                        `improveTomorrow` TEXT NOT NULL,
                        `mood` INTEGER NOT NULL,
                        `energy` INTEGER NOT NULL,
                        `motivation` INTEGER NOT NULL,
                        `stress` INTEGER NOT NULL,
                        `freeNotes` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_journal_entries_localDate` ON `journal_entries` (`localDate`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `comeback_events` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `triggeredDate` TEXT NOT NULL,
                        `missedDays` INTEGER NOT NULL,
                        `chosenMode` TEXT NOT NULL,
                        `completedDate` TEXT NOT NULL,
                        `xpAwarded` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_comeback_events_triggeredDate` ON `comeback_events` (`triggeredDate`)")
            }
        }

        /**
         * Explicit non-destructive Room migration v3 -> v4 for Cult Command Centre.
         * Preserves 100% of existing Room database records, user history, and settings.
         */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE app_settings ADD COLUMN cultLocationReminderEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN cultLocationRadiusMeters INTEGER NOT NULL DEFAULT 250")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN widgetPrivacyHideCultValue INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN lastHealthConnectOriginsCsv TEXT NOT NULL DEFAULT ''")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cult_memberships` (
                        `id` INTEGER NOT NULL,
                        `membershipType` TEXT NOT NULL,
                        `purchaseDate` TEXT NOT NULL,
                        `activationDate` TEXT NOT NULL,
                        `expiryDate` TEXT NOT NULL,
                        `purchasePriceInr` REAL NOT NULL,
                        `freezeDaysTotal` INTEGER NOT NULL,
                        `extensionDaysTotal` INTEGER NOT NULL,
                        `freezePeriodsJson` TEXT NOT NULL,
                        `extensionPeriodsJson` TEXT NOT NULL,
                        `renewalEstimateInr` REAL NOT NULL,
                        `plannedWeeklyVisits` INTEGER NOT NULL,
                        `preferredGymName` TEXT NOT NULL,
                        `preferredGymAddress` TEXT NOT NULL,
                        `preferredGymLat` REAL,
                        `preferredGymLng` REAL,
                        `alternateGymsCsv` TEXT NOT NULL,
                        `renewalRemindersCsv` TEXT NOT NULL,
                        `linkedExpenseId` INTEGER,
                        `notes` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `gym_attendance` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `localDate` TEXT NOT NULL,
                        `checkInTime` TEXT NOT NULL,
                        `checkOutTime` TEXT NOT NULL,
                        `durationMin` INTEGER NOT NULL,
                        `gymLocation` TEXT NOT NULL,
                        `visitType` TEXT NOT NULL,
                        `linkedSessionId` INTEGER,
                        `sourceLabel` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_gym_attendance_localDate` ON `gym_attendance` (`localDate`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_gym_attendance_linkedSessionId` ON `gym_attendance` (`linkedSessionId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cult_class_plans` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `localDate` TEXT NOT NULL,
                        `startTime` TEXT NOT NULL,
                        `durationMin` INTEGER NOT NULL,
                        `activityType` TEXT NOT NULL,
                        `className` TEXT NOT NULL,
                        `gymLocation` TEXT NOT NULL,
                        `instructor` TEXT NOT NULL,
                        `bookingStatus` TEXT NOT NULL,
                        `attendanceStatus` TEXT NOT NULL,
                        `recoveryNote` TEXT NOT NULL,
                        `reminderEnabled` INTEGER NOT NULL,
                        `sourceLabel` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cult_class_plans_localDate` ON `cult_class_plans` (`localDate`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `gym_equipment_profiles` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `gymName` TEXT NOT NULL,
                        `isPreferred` INTEGER NOT NULL,
                        `equipmentCsv` TEXT NOT NULL,
                        `busyEquipmentCsv` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_gym_equipment_profiles_gymName` ON `gym_equipment_profiles` (`gymName`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `gym_bag_items` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `label` TEXT NOT NULL,
                        `isChecked` INTEGER NOT NULL,
                        `isDefault` INTEGER NOT NULL,
                        `sortOrder` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `trainer_feedback` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `localDate` TEXT NOT NULL,
                        `trainerName` TEXT NOT NULL,
                        `exerciseId` TEXT NOT NULL,
                        `exerciseName` TEXT NOT NULL,
                        `sessionId` INTEGER,
                        `feedbackSummary` TEXT NOT NULL,
                        `formCorrections` TEXT NOT NULL,
                        `techniqueReminders` TEXT NOT NULL,
                        `suggestedAlternative` TEXT NOT NULL,
                        `personalNotes` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_trainer_feedback_localDate` ON `trainer_feedback` (`localDate`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_trainer_feedback_exerciseId` ON `trainer_feedback` (`exerciseId`)")
            }
        }

        /**
         * Explicit non-destructive Room migration v4 -> v5 for Phase 5.5 Universal Personalization
         * and Opt-In Women's Health & Performance Centre.
         * Preserves 100% of existing v4 tables, records, workouts, measurements, XP, and settings.
         */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `user_personalization_profiles` (
                        `id` INTEGER NOT NULL,
                        `preferredName` TEXT NOT NULL,
                        `dateOfBirthIso` TEXT NOT NULL,
                        `genderIdentity` TEXT NOT NULL,
                        `physiologicalSexForEquations` TEXT NOT NULL,
                        `unitSystem` TEXT NOT NULL,
                        `primaryGoal` TEXT NOT NULL,
                        `secondaryGoalsCsv` TEXT NOT NULL,
                        `experienceLevel` TEXT NOT NULL,
                        `availableTrainingDays` INTEGER NOT NULL,
                        `sessionDurationMin` INTEGER NOT NULL,
                        `trainingLocation` TEXT NOT NULL,
                        `availableEquipmentCsv` TEXT NOT NULL,
                        `preferredExercisesCsv` TEXT NOT NULL,
                        `musclePrioritiesCsv` TEXT NOT NULL,
                        `injuriesRestrictionsCsv` TEXT NOT NULL,
                        `occupationActivityLevel` TEXT NOT NULL,
                        `mealPrepMinutes` INTEGER NOT NULL,
                        `allergiesCsv` TEXT NOT NULL,
                        `householdFoodsCsv` TEXT NOT NULL,
                        `mealFrequency` INTEGER NOT NULL,
                        `regionalCuisine` TEXT NOT NULL,
                        `monthlyFoodBudgetInr` REAL NOT NULL,
                        `monthlySupplementBudgetInr` REAL NOT NULL,
                        `transformationPath` TEXT NOT NULL,
                        `characterAppearanceStyle` TEXT NOT NULL,
                        `usesManualMacroOverrides` INTEGER NOT NULL,
                        `safetyFlagsCsv` TEXT NOT NULL,
                        `profileCompleted` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `nutrition_target_history` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `effectiveDateIso` TEXT NOT NULL,
                        `calories` INTEGER NOT NULL,
                        `proteinMinG` INTEGER NOT NULL,
                        `proteinTargetG` INTEGER NOT NULL,
                        `proteinHighG` INTEGER NOT NULL,
                        `carbsG` INTEGER NOT NULL,
                        `fatG` INTEGER NOT NULL,
                        `fibreG` INTEGER NOT NULL,
                        `waterMl` INTEGER NOT NULL,
                        `source` TEXT NOT NULL,
                        `methodologySummary` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_nutrition_target_history_effectiveDateIso` ON `nutrition_target_history` (`effectiveDateIso`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `menstrual_cycles` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `startDateIso` TEXT NOT NULL,
                        `endDateIso` TEXT,
                        `cycleLengthDays` INTEGER,
                        `bleedingIntensity` TEXT NOT NULL,
                        `isIrregularFlag` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_menstrual_cycles_startDateIso` ON `menstrual_cycles` (`startDateIso`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `wellness_symptom_logs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `localDate` TEXT NOT NULL,
                        `cramps` INTEGER NOT NULL,
                        `headache` INTEGER NOT NULL,
                        `fatigue` INTEGER NOT NULL,
                        `bloating` INTEGER NOT NULL,
                        `moodScore` INTEGER NOT NULL,
                        `cravings` INTEGER NOT NULL,
                        `appetite` TEXT NOT NULL,
                        `sleepQuality` INTEGER NOT NULL,
                        `energyLevel` INTEGER NOT NULL,
                        `stressLevel` INTEGER NOT NULL,
                        `bleedingIntensity` TEXT NOT NULL,
                        `customSymptomsCsv` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_wellness_symptom_logs_localDate` ON `wellness_symptom_logs` (`localDate`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `womens_wellness_preferences` (
                        `id` INTEGER NOT NULL,
                        `moduleEnabled` INTEGER NOT NULL,
                        `irregularCycleMode` INTEGER NOT NULL,
                        `privateCycleRemindersEnabled` INTEGER NOT NULL,
                        `showOnWidgets` INTEGER NOT NULL,
                        `shareWithAiConsent` INTEGER NOT NULL,
                        `trackPcos` INTEGER NOT NULL,
                        `trackEndometriosis` INTEGER NOT NULL,
                        `trackPerimenopause` INTEGER NOT NULL,
                        `trackMenopause` INTEGER NOT NULL,
                        `pregnancySafetyMode` INTEGER NOT NULL,
                        `postpartumRecoveryMode` INTEGER NOT NULL,
                        `breastfeedingNutritionMode` INTEGER NOT NULL,
                        `adaptiveTrainingSuggestionsEnabled` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        /**
         * Explicit non-destructive Room migration v5 -> v6 for Phase 6 Beast Intelligence,
         * AI Nutrition saved meal combos, local packaged barcode cache, and universal quick-log
         * idempotency/undo ledger. Preserves 100% of existing v1–v5 tables and records.
         */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `saved_meal_combos` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `mealCategory` TEXT NOT NULL,
                        `itemsJson` TEXT NOT NULL,
                        `totalKcal` REAL NOT NULL,
                        `totalProteinG` REAL NOT NULL,
                        `totalCarbsG` REAL NOT NULL,
                        `totalFatG` REAL NOT NULL,
                        `totalFibreG` REAL NOT NULL,
                        `useCount` INTEGER NOT NULL,
                        `isFavourite` INTEGER NOT NULL,
                        `lastUsedAt` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_saved_meal_combos_mealCategory` ON `saved_meal_combos` (`mealCategory`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_saved_meal_combos_lastUsedAt` ON `saved_meal_combos` (`lastUsedAt`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `packaged_food_barcodes` (
                        `barcode` TEXT NOT NULL,
                        `productName` TEXT NOT NULL,
                        `brand` TEXT NOT NULL,
                        `servingSizeG` REAL NOT NULL,
                        `kcalPer100g` REAL NOT NULL,
                        `proteinPer100g` REAL NOT NULL,
                        `carbsPer100g` REAL NOT NULL,
                        `fatPer100g` REAL NOT NULL,
                        `fibrePer100g` REAL NOT NULL,
                        `ingredientsText` TEXT NOT NULL,
                        `sourceLabel` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`barcode`)
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `quick_log_events` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `clientActionId` TEXT NOT NULL,
                        `actionType` TEXT NOT NULL,
                        `targetIdsCsv` TEXT NOT NULL,
                        `summary` TEXT NOT NULL,
                        `isUndone` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_quick_log_events_clientActionId` ON `quick_log_events` (`clientActionId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_quick_log_events_actionType` ON `quick_log_events` (`actionType`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_quick_log_events_createdAt` ON `quick_log_events` (`createdAt`)")
            }
        }

        /**
         * Explicit non-destructive Room migration v6 -> v7 for Phase 5.8F Prime, Train, Recover &
         * Beast Guardian Safety. Preserves 100% of existing v1–v6 tables (56 tables) and records.
         */
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `body_discomfort_reports` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `localDate` TEXT NOT NULL,
                        `bodyRegion` TEXT NOT NULL,
                        `side` TEXT NOT NULL,
                        `reportKind` TEXT NOT NULL,
                        `severity` INTEGER NOT NULL,
                        `onset` TEXT NOT NULL,
                        `durationLabel` TEXT NOT NULL,
                        `triggeringMovement` TEXT NOT NULL,
                        `hasSwelling` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `isClinicianRestriction` INTEGER NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `timestamp` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_body_discomfort_reports_localDate` ON `body_discomfort_reports` (`localDate`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_body_discomfort_reports_bodyRegion` ON `body_discomfort_reports` (`bodyRegion`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_body_discomfort_reports_isActive` ON `body_discomfort_reports` (`isActive`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `workout_readiness_checkins` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `sessionId` INTEGER,
                        `localDate` TEXT NOT NULL,
                        `sleepHours` REAL,
                        `sleepDataSource` TEXT NOT NULL,
                        `energyRating` INTEGER NOT NULL,
                        `sorenessRating` INTEGER NOT NULL,
                        `fatigueRating` INTEGER NOT NULL,
                        `jointDiscomfortPresent` INTEGER NOT NULL,
                        `availableMinutes` INTEGER NOT NULL,
                        `redFlagsCsv` TEXT NOT NULL,
                        `affectedRegionsCsv` TEXT NOT NULL,
                        `guardianDecisionState` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_workout_readiness_checkins_localDate` ON `workout_readiness_checkins` (`localDate`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_workout_readiness_checkins_sessionId` ON `workout_readiness_checkins` (`sessionId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `workout_lifecycle_logs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `sessionId` INTEGER,
                        `localDate` TEXT NOT NULL,
                        `phase` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `durationSec` INTEGER NOT NULL,
                        `completedItemsCsv` TEXT NOT NULL,
                        `stopReason` TEXT NOT NULL,
                        `xpAwarded` INTEGER NOT NULL,
                        `timestamp` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_workout_lifecycle_logs_localDate` ON `workout_lifecycle_logs` (`localDate`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_workout_lifecycle_logs_sessionId` ON `workout_lifecycle_logs` (`sessionId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_workout_lifecycle_logs_phase` ON `workout_lifecycle_logs` (`phase`)")
            }
        }

        /**
         * Explicit non-destructive Room migration v7 -> v8 for Phase 7 Ascension 4.0
         * (Living 3D Character loadout, cosmetics, skill tree, dynamic quests, boss campaigns,
         * idempotent reward events, and automation preferences). Preserves 100% of v1–v7 records.
         */
        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `character_equipment_loadout` (
                        `id` INTEGER NOT NULL,
                        `armorFinishId` TEXT NOT NULL,
                        `crownStyleId` TEXT NOT NULL,
                        `capeStyleId` TEXT NOT NULL,
                        `auraColorId` TEXT NOT NULL,
                        `pedestalStyleId` TEXT NOT NULL,
                        `idlePoseId` TEXT NOT NULL,
                        `renderModePreference` TEXT NOT NULL,
                        `hideVirtualAttributes` INTEGER NOT NULL,
                        `compactDashboardMode` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `unlocked_cosmetics` (
                        `cosmeticId` TEXT NOT NULL,
                        `slotType` TEXT NOT NULL,
                        `displayName` TEXT NOT NULL,
                        `unlockSource` TEXT NOT NULL,
                        `unlockedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`cosmeticId`)
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `skill_tree_nodes` (
                        `nodeId` TEXT NOT NULL,
                        `branch` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `unlocked` INTEGER NOT NULL,
                        `unlockedAt` INTEGER,
                        `requiredXp` INTEGER NOT NULL,
                        `requiredCondition` TEXT NOT NULL,
                        PRIMARY KEY(`nodeId`)
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `rpg_quests` (
                        `questId` TEXT NOT NULL,
                        `cadence` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `targetCount` INTEGER NOT NULL,
                        `currentProgress` INTEGER NOT NULL,
                        `rewardXp` INTEGER NOT NULL,
                        `rewardCosmeticId` TEXT,
                        `status` TEXT NOT NULL,
                        `createdDateIso` TEXT NOT NULL,
                        `expiresDateIso` TEXT NOT NULL,
                        `completedAt` INTEGER,
                        PRIMARY KEY(`questId`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_rpg_quests_status` ON `rpg_quests` (`status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_rpg_quests_cadence` ON `rpg_quests` (`cadence`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `rpg_campaigns` (
                        `campaignId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `bossTitle` TEXT NOT NULL,
                        `themeBranch` TEXT NOT NULL,
                        `totalMilestones` INTEGER NOT NULL,
                        `completedMilestones` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `isPaused` INTEGER NOT NULL,
                        `startedDateIso` TEXT NOT NULL,
                        `completedAt` INTEGER,
                        PRIMARY KEY(`campaignId`)
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `rpg_reward_events` (
                        `eventId` TEXT NOT NULL,
                        `sourceType` TEXT NOT NULL,
                        `sourceRefId` TEXT NOT NULL,
                        `xpAwarded` INTEGER NOT NULL,
                        `cosmeticAwardedId` TEXT,
                        `reactionClip` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `undone` INTEGER NOT NULL,
                        PRIMARY KEY(`eventId`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_rpg_reward_events_createdAt` ON `rpg_reward_events` (`createdAt`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `automation_preferences` (
                        `id` INTEGER NOT NULL,
                        `morningBriefingEnabled` INTEGER NOT NULL,
                        `smartTrainingPrepEnabled` INTEGER NOT NULL,
                        `smartNutritionPrepEnabled` INTEGER NOT NULL,
                        `autoSummariesEnabled` INTEGER NOT NULL,
                        `coachContextEnabled` INTEGER NOT NULL,
                        `rpgMicroMotionEnabled` INTEGER NOT NULL,
                        `hapticsEnabled` INTEGER NOT NULL,
                        `soundFxEnabled` INTEGER NOT NULL,
                        `morningBriefingHour` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        /**
         * Explicit non-destructive Room migration v8 -> v9 for Phase 6.3 Intelligent Workout
         * Logging, Exercise Timers, and Automatic InBody Report Scanner.
         * Preserves 100% of existing v1-v8 records.
         */
        private fun addColumnIfMissing(
            db: SupportSQLiteDatabase,
            table: String,
            column: String,
            definition: String
        ) {
            val exists = db.query("PRAGMA table_info(`$table`)").use { cursor ->
                val nameCol = cursor.getColumnIndex("name")
                var found = false
                while (cursor.moveToNext()) {
                    if (nameCol >= 0 && cursor.getString(nameCol) == column) {
                        found = true
                        break
                    }
                }
                found
            }
            if (!exists) {
                db.execSQL("ALTER TABLE $table ADD COLUMN $column $definition")
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // AppSettings: separate InBody AI opt-in & consent
                addColumnIfMissing(db, "app_settings", "aiInBodyEnabled", "INTEGER NOT NULL DEFAULT 0")
                addColumnIfMissing(db, "app_settings", "aiInBodyConsent", "INTEGER NOT NULL DEFAULT 0")

                // InBodyReport: metadata, cellular/research BIA metrics, segmental details, history separation, provenance
                addColumnIfMissing(db, "inbody_reports", "dataSource", "TEXT NOT NULL DEFAULT 'MANUAL'")
                addColumnIfMissing(db, "inbody_reports", "reportType", "TEXT NOT NULL DEFAULT 'STANDARD'")
                addColumnIfMissing(db, "inbody_reports", "originalUnits", "TEXT NOT NULL DEFAULT 'METRIC'")
                addColumnIfMissing(db, "inbody_reports", "normalizedUnits", "TEXT NOT NULL DEFAULT 'METRIC'")
                addColumnIfMissing(db, "inbody_reports", "fingerprintHash", "TEXT NOT NULL DEFAULT ''")
                addColumnIfMissing(db, "inbody_reports", "reportedAge", "INTEGER")
                addColumnIfMissing(db, "inbody_reports", "icwL", "REAL")
                addColumnIfMissing(db, "inbody_reports", "ecwL", "REAL")
                addColumnIfMissing(db, "inbody_reports", "ecwTbwRatio", "REAL")
                addColumnIfMissing(db, "inbody_reports", "dryLeanMassKg", "REAL")
                addColumnIfMissing(db, "inbody_reports", "softLeanMassKg", "REAL")
                addColumnIfMissing(db, "inbody_reports", "bodyCellMassKg", "REAL")
                addColumnIfMissing(db, "inbody_reports", "boneMineralContentKg", "REAL")
                addColumnIfMissing(db, "inbody_reports", "wholeBodyPhaseAngleDeg", "REAL")
                addColumnIfMissing(db, "inbody_reports", "fmi", "REAL")
                addColumnIfMissing(db, "inbody_reports", "ffmi", "REAL")
                addColumnIfMissing(db, "inbody_reports", "visceralFatAreaCm2", "REAL")
                addColumnIfMissing(db, "inbody_reports", "waistCircumferenceCm", "REAL")
                addColumnIfMissing(db, "inbody_reports", "segmentalDetailsJson", "TEXT NOT NULL DEFAULT '{}'")
                addColumnIfMissing(db, "inbody_reports", "historicalSeriesJson", "TEXT NOT NULL DEFAULT '[]'")
                addColumnIfMissing(db, "inbody_reports", "provenanceJson", "TEXT NOT NULL DEFAULT '{}'")
                addColumnIfMissing(db, "inbody_reports", "aiAssistedFieldsCsv", "TEXT NOT NULL DEFAULT ''")

                // ExerciseEntity: explicit tracking taxonomy defaults
                addColumnIfMissing(db, "exercise_library", "trackingType", "TEXT NOT NULL DEFAULT ''")
                addColumnIfMissing(db, "exercise_library", "defaultDurationSec", "INTEGER")
                addColumnIfMissing(db, "exercise_library", "isUnilateral", "INTEGER NOT NULL DEFAULT 0")
                addColumnIfMissing(db, "exercise_library", "defaultUnitPreference", "TEXT NOT NULL DEFAULT ''")

                // WorkoutSetEntity: duration, unilateral L/R, cardio, carry, bands, conditioning, breathing
                addColumnIfMissing(db, "workout_sets", "trackingType", "TEXT NOT NULL DEFAULT ''")
                addColumnIfMissing(db, "workout_sets", "durationSec", "INTEGER")
                addColumnIfMissing(db, "workout_sets", "targetDurationSec", "INTEGER")
                addColumnIfMissing(db, "workout_sets", "targetDistanceMeters", "REAL")
                addColumnIfMissing(db, "workout_sets", "side", "TEXT NOT NULL DEFAULT 'NONE'")
                addColumnIfMissing(db, "workout_sets", "leftReps", "INTEGER")
                addColumnIfMissing(db, "workout_sets", "rightReps", "INTEGER")
                addColumnIfMissing(db, "workout_sets", "leftDurationSec", "INTEGER")
                addColumnIfMissing(db, "workout_sets", "rightDurationSec", "INTEGER")
                addColumnIfMissing(db, "workout_sets", "distanceMeters", "REAL")
                addColumnIfMissing(db, "workout_sets", "speedKmh", "REAL")
                addColumnIfMissing(db, "workout_sets", "inclinePct", "REAL")
                addColumnIfMissing(db, "workout_sets", "paceSecPerKm", "INTEGER")
                addColumnIfMissing(db, "workout_sets", "resistanceLevel", "TEXT")
                addColumnIfMissing(db, "workout_sets", "bandColorOrTension", "TEXT")
                addColumnIfMissing(db, "workout_sets", "assistanceKg", "REAL")
                addColumnIfMissing(db, "workout_sets", "rounds", "INTEGER")
                addColumnIfMissing(db, "workout_sets", "workSec", "INTEGER")
                addColumnIfMissing(db, "workout_sets", "restSecInterval", "INTEGER")
                addColumnIfMissing(db, "workout_sets", "breathingCycles", "INTEGER")
                addColumnIfMissing(db, "workout_sets", "metricsJson", "TEXT NOT NULL DEFAULT ''")

                // PersonalRecordEntity: tracking-type-aware units & secondary summary
                addColumnIfMissing(db, "personal_records", "unit", "TEXT NOT NULL DEFAULT 'kg'")
                addColumnIfMissing(db, "personal_records", "secondaryValue", "REAL")
                addColumnIfMissing(db, "personal_records", "summaryLabel", "TEXT NOT NULL DEFAULT ''")

                // Persistent Exercise Timer table
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `exercise_timer_states` (
                        `timerKey` TEXT NOT NULL,
                        `sessionId` INTEGER NOT NULL,
                        `setId` INTEGER NOT NULL,
                        `exerciseId` TEXT NOT NULL,
                        `mode` TEXT NOT NULL,
                        `targetSec` INTEGER NOT NULL,
                        `elapsedBeforePauseMs` INTEGER NOT NULL,
                        `startedAtMs` INTEGER,
                        `isRunning` INTEGER NOT NULL,
                        `currentSide` TEXT NOT NULL,
                        `leftElapsedSec` INTEGER NOT NULL,
                        `rightElapsedSec` INTEGER NOT NULL,
                        `autoSwitchSide` INTEGER NOT NULL,
                        `soundEnabled` INTEGER NOT NULL,
                        `hapticEnabled` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`timerKey`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_exercise_timer_states_sessionId` ON `exercise_timer_states` (`sessionId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_exercise_timer_states_setId` ON `exercise_timer_states` (`setId`)")
            }
        }

        val ALL_MIGRATIONS = arrayOf(
            MIGRATION_1_2,
            MIGRATION_2_3,
            MIGRATION_3_4,
            MIGRATION_4_5,
            MIGRATION_5_6,
            MIGRATION_6_7,
            MIGRATION_7_8,
            MIGRATION_8_9
        )

        @Volatile
        private var INSTANCE: BeastDatabase? = null

        fun getInstance(context: Context): BeastDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BeastDatabase::class.java,
                    DB_NAME
                )
                    .addMigrations(*ALL_MIGRATIONS)
                    .addCallback(com.example.data.backup.ConsentInstallGuard.callback(context.applicationContext))
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
