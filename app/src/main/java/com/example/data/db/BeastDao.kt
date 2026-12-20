package com.example.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BeastDao {

    // Profile, Goals, Settings
    @Query("SELECT * FROM user_profile WHERE id = 1")
    fun observeProfile(): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profile WHERE id = 1")
    suspend fun getProfileOnce(): UserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: UserProfileEntity)

    @Query("SELECT * FROM fitness_goals WHERE id = 1")
    fun observeGoals(): Flow<FitnessGoalsEntity?>

    @Query("SELECT * FROM fitness_goals WHERE id = 1")
    suspend fun getGoalsOnce(): FitnessGoalsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGoals(goals: FitnessGoalsEntity)

    @Query("SELECT * FROM app_settings WHERE id = 1")
    fun observeSettings(): Flow<AppSettingsEntity?>

    @Query("SELECT * FROM app_settings WHERE id = 1")
    suspend fun getSettingsOnce(): AppSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(settings: AppSettingsEntity)

    // A cached screen or quota write must never grant (or undo revocation of) a permission.
    @Transaction
    suspend fun saveLocalSettings(settings: AppSettingsEntity) {
        val grants = getSettingsOnce() ?: AppSettingsEntity()
        upsertSettings(settings.copy(
            aiCoachEnabled = grants.aiCoachEnabled, aiConsentGranted = grants.aiConsentGranted,
            aiShareSummaryLogs = grants.aiShareSummaryLogs,
            aiMealPhotoEnabled = grants.aiMealPhotoEnabled, aiMealPhotoConsent = grants.aiMealPhotoConsent,
            aiInBodyEnabled = false, aiInBodyConsent = false
        ))
    }

    @Transaction
    suspend fun setCoachConsent(enabled: Boolean, summaries: Boolean = false) {
        val current = getSettingsOnce() ?: AppSettingsEntity()
        upsertSettings(current.copy(aiCoachEnabled = enabled, aiConsentGranted = enabled,
            aiShareSummaryLogs = enabled && summaries))
        if (!enabled) clearWellnessConsent()
    }

    @Query("UPDATE app_settings SET aiShareSummaryLogs = :enabled WHERE id = 1 AND aiCoachEnabled = 1 AND aiConsentGranted = 1")
    suspend fun setSummaryConsent(enabled: Boolean)

    @Transaction
    suspend fun setPhotoConsent(enabled: Boolean) {
        val current = getSettingsOnce() ?: AppSettingsEntity()
        upsertSettings(current.copy(aiMealPhotoEnabled = enabled, aiMealPhotoConsent = enabled))
    }

    @Query("UPDATE app_settings SET aiDailyRequestCount = CASE WHEN aiDailyRequestDate = :day THEN aiDailyRequestCount + 1 ELSE 1 END, aiDailyRequestDate = :day WHERE id = 1")
    suspend fun recordAiRequest(day: String)

    @Query("UPDATE app_settings SET aiCoachEnabled=0, aiConsentGranted=0, aiShareSummaryLogs=0, aiMealPhotoEnabled=0, aiMealPhotoConsent=0, aiInBodyEnabled=0, aiInBodyConsent=0")
    suspend fun clearAiConsent()

    @Query("UPDATE womens_wellness_preferences SET shareWithAiConsent=0")
    suspend fun clearWellnessConsent()

    @Transaction
    suspend fun saveLocalWellness(prefs: WomensWellnessPreferencesEntity) {
        val granted = prefs.moduleEnabled && getWomensWellnessPreferencesOnce()?.shareWithAiConsent == true
        upsertWomensWellnessPreferences(prefs.copy(shareWithAiConsent = granted))
    }

    @Query("UPDATE womens_wellness_preferences SET shareWithAiConsent = :enabled WHERE id = 1 AND (moduleEnabled = 1 OR :enabled = 0)")
    suspend fun setWellnessConsent(enabled: Boolean)

    @Query("""SELECT (aiCoachEnabled = 1 AND aiConsentGranted = 1) AS coach,
        (aiMealPhotoEnabled = 1 AND aiMealPhotoConsent = 1) AS photo,
        (aiShareSummaryLogs = 1) AS summaries,
        EXISTS(SELECT 1 FROM womens_wellness_preferences WHERE id=1 AND moduleEnabled=1 AND shareWithAiConsent=1) AS wellness
        FROM app_settings WHERE id=1""")
    fun observeExternalGrants(): Flow<ExternalGrants?>

    // Body Measurements & InBody & Photos
    @Query("SELECT * FROM body_measurements ORDER BY localDate DESC, createdAt DESC")
    fun observeMeasurements(): Flow<List<BodyMeasurementEntity>>

    @Query("SELECT * FROM body_measurements ORDER BY localDate DESC, createdAt DESC")
    suspend fun getMeasurementsOnce(): List<BodyMeasurementEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMeasurement(m: BodyMeasurementEntity): Long

    @Delete
    suspend fun deleteMeasurement(m: BodyMeasurementEntity)

    @Query("SELECT * FROM inbody_reports ORDER BY testDate DESC, createdAt DESC")
    fun observeInBodyReports(): Flow<List<InBodyReportEntity>>

    @Query("SELECT * FROM inbody_reports ORDER BY testDate DESC, createdAt DESC")
    suspend fun getInBodyReportsOnce(): List<InBodyReportEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInBodyReport(report: InBodyReportEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertInBodyReport(report: InBodyReportEntity): Long

    @Query("SELECT * FROM inbody_reports WHERE id = :id LIMIT 1")
    suspend fun getInBodyReportById(id: Long): InBodyReportEntity?

    @Query("SELECT * FROM inbody_reports WHERE fingerprintHash = :fingerprintHash AND fingerprintHash != '' LIMIT 1")
    suspend fun getInBodyReportByFingerprint(fingerprintHash: String): InBodyReportEntity?

    @Query("DELETE FROM inbody_reports WHERE id IN (:ids)")
    suspend fun deleteInBodyReportsByIds(ids: List<Long>)

    @Delete
    suspend fun deleteInBodyReport(report: InBodyReportEntity)

    @Query("SELECT * FROM progress_photos ORDER BY localDate DESC, createdAt DESC")
    fun observeProgressPhotos(): Flow<List<ProgressPhotoEntity>>

    @Query("SELECT * FROM progress_photos ORDER BY localDate DESC, createdAt DESC")
    suspend fun getProgressPhotosOnce(): List<ProgressPhotoEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProgressPhoto(photo: ProgressPhotoEntity): Long

    @Delete
    suspend fun deleteProgressPhoto(photo: ProgressPhotoEntity)

    // Exercises, Programs, Templates, Sessions, Sets, PRs, Cardio
    @Query("SELECT * FROM exercise_library ORDER BY name ASC")
    fun observeExercises(): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM exercise_library ORDER BY name ASC")
    suspend fun getExercisesOnce(): List<ExerciseEntity>

    @Query("SELECT COUNT(*) FROM exercise_library")
    suspend fun countExercises(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertExercisesIgnore(items: List<ExerciseEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExercise(exercise: ExerciseEntity)

    @Query("SELECT * FROM workout_programs ORDER BY daysPerWeek ASC")
    fun observePrograms(): Flow<List<WorkoutProgramEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertProgramsIgnore(items: List<WorkoutProgramEntity>)

    @Query("SELECT * FROM workout_templates ORDER BY dayOfWeek ASC")
    fun observeTemplates(): Flow<List<WorkoutTemplateEntity>>

    @Query("SELECT * FROM workout_templates WHERE programId = :programId ORDER BY dayOfWeek ASC")
    suspend fun getTemplatesForProgram(programId: String): List<WorkoutTemplateEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTemplatesIgnore(items: List<WorkoutTemplateEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTemplate(template: WorkoutTemplateEntity)

    @Query("SELECT * FROM workout_sessions ORDER BY startedAtMs DESC")
    fun observeSessions(): Flow<List<WorkoutSessionEntity>>

    @Query("SELECT * FROM workout_sessions ORDER BY startedAtMs DESC")
    suspend fun getSessionsOnce(): List<WorkoutSessionEntity>

    @Query("SELECT * FROM workout_sessions WHERE isDraft = 1 AND isCompleted = 0 ORDER BY startedAtMs DESC LIMIT 1")
    fun observeActiveDraftSession(): Flow<WorkoutSessionEntity?>

    @Query("SELECT * FROM workout_sessions WHERE isDraft = 1 AND isCompleted = 0 ORDER BY startedAtMs DESC LIMIT 1")
    suspend fun getActiveDraftSessionOnce(): WorkoutSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: WorkoutSessionEntity): Long

    @Update
    suspend fun updateSession(session: WorkoutSessionEntity)

    @Query("DELETE FROM workout_sessions WHERE id = :sessionId")
    suspend fun deleteSessionById(sessionId: Long)

    @Query("SELECT * FROM workout_sets WHERE sessionId = :sessionId ORDER BY exerciseOrder ASC, setNumber ASC")
    fun observeSetsForSession(sessionId: Long): Flow<List<WorkoutSetEntity>>

    @Query("SELECT * FROM workout_sets ORDER BY timestamp DESC")
    fun observeAllSets(): Flow<List<WorkoutSetEntity>>

    @Query("SELECT * FROM workout_sets ORDER BY timestamp DESC")
    suspend fun getAllSetsOnce(): List<WorkoutSetEntity>

    @Query("SELECT * FROM workout_sets WHERE sessionId = :sessionId ORDER BY exerciseOrder ASC, setNumber ASC")
    suspend fun getSetsForSessionOnce(sessionId: Long): List<WorkoutSetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSet(set: WorkoutSetEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSets(sets: List<WorkoutSetEntity>)

    @Update
    suspend fun updateSet(set: WorkoutSetEntity)

    @Delete
    suspend fun deleteSet(set: WorkoutSetEntity)

    @Query("DELETE FROM workout_sets WHERE sessionId = :sessionId")
    suspend fun deleteSetsForSession(sessionId: Long)

    @Query("SELECT * FROM personal_records ORDER BY localDate DESC, id DESC")
    fun observePersonalRecords(): Flow<List<PersonalRecordEntity>>

    @Query("SELECT * FROM personal_records ORDER BY localDate DESC, id DESC")
    suspend fun getPersonalRecordsOnce(): List<PersonalRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPersonalRecord(pr: PersonalRecordEntity): Long

    @Query("DELETE FROM personal_records WHERE sessionId = :sessionId")
    suspend fun deletePersonalRecordsForSession(sessionId: Long)

    @Query("SELECT * FROM cardio_sessions ORDER BY localDate DESC, createdAt DESC")
    fun observeCardioSessions(): Flow<List<CardioSessionEntity>>

    @Query("SELECT * FROM cardio_sessions ORDER BY localDate DESC, createdAt DESC")
    suspend fun getCardioSessionsOnce(): List<CardioSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCardioSession(session: CardioSessionEntity): Long

    @Delete
    suspend fun deleteCardioSession(session: CardioSessionEntity)

    // Nutrition
    @Query("SELECT * FROM food_database ORDER BY isFavourite DESC, isHouseholdStaple DESC, name ASC")
    fun observeFoods(): Flow<List<FoodItemEntity>>

    @Query("SELECT * FROM food_database ORDER BY name ASC")
    suspend fun getFoodsOnce(): List<FoodItemEntity>

    @Query("SELECT COUNT(*) FROM food_database")
    suspend fun countFoods(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertFoodsIgnore(items: List<FoodItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFood(food: FoodItemEntity)

    @Query("SELECT * FROM food_logs ORDER BY localDate DESC, timestamp DESC")
    fun observeFoodLogs(): Flow<List<FoodLogEntity>>

    @Query("SELECT * FROM food_logs ORDER BY localDate DESC, timestamp DESC")
    suspend fun getFoodLogsOnce(): List<FoodLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFoodLog(log: FoodLogEntity): Long

    @Delete
    suspend fun deleteFoodLog(log: FoodLogEntity)

    @Query("SELECT * FROM meal_templates ORDER BY isHouseholdOnly DESC, name ASC")
    fun observeMealTemplates(): Flow<List<MealTemplateEntity>>

    @Query("SELECT * FROM meal_templates")
    suspend fun getMealTemplatesOnce(): List<MealTemplateEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMealTemplatesIgnore(items: List<MealTemplateEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMealTemplate(template: MealTemplateEntity)

    // Recipes
    @Query("SELECT * FROM recipes ORDER BY updatedAt DESC, name ASC")
    fun observeRecipes(): Flow<List<RecipeEntity>>

    @Query("SELECT * FROM recipes ORDER BY name ASC")
    suspend fun getRecipesOnce(): List<RecipeEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertRecipesIgnore(items: List<RecipeEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecipe(recipe: RecipeEntity)

    @Delete
    suspend fun deleteRecipe(recipe: RecipeEntity)

    // Hydration, Sleep, Steps, Recovery
    @Query("SELECT * FROM water_logs ORDER BY localDate DESC, timestamp DESC")
    fun observeWaterLogs(): Flow<List<WaterLogEntity>>

    @Query("SELECT * FROM water_logs ORDER BY localDate DESC, timestamp DESC")
    suspend fun getWaterLogsOnce(): List<WaterLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWaterLog(log: WaterLogEntity): Long

    @Delete
    suspend fun deleteWaterLog(log: WaterLogEntity)

    @Query("SELECT * FROM sleep_logs ORDER BY localDate DESC, timestamp DESC")
    fun observeSleepLogs(): Flow<List<SleepLogEntity>>

    @Query("SELECT * FROM sleep_logs ORDER BY localDate DESC, timestamp DESC")
    suspend fun getSleepLogsOnce(): List<SleepLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSleepLog(log: SleepLogEntity): Long

    @Delete
    suspend fun deleteSleepLog(log: SleepLogEntity)

    @Query("SELECT * FROM step_logs ORDER BY localDate DESC")
    fun observeStepLogs(): Flow<List<StepLogEntity>>

    @Query("SELECT * FROM step_logs ORDER BY localDate DESC")
    suspend fun getStepLogsOnce(): List<StepLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStepLog(log: StepLogEntity)

    @Query("SELECT * FROM recovery_logs ORDER BY localDate DESC")
    fun observeRecoveryLogs(): Flow<List<RecoveryLogEntity>>

    @Query("SELECT * FROM recovery_logs ORDER BY localDate DESC")
    suspend fun getRecoveryLogsOnce(): List<RecoveryLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecoveryLog(log: RecoveryLogEntity)

    // Habits
    @Query("SELECT * FROM habit_definitions ORDER BY sortOrder ASC")
    fun observeHabitDefinitions(): Flow<List<HabitDefinitionEntity>>

    @Query("SELECT * FROM habit_definitions ORDER BY sortOrder ASC")
    suspend fun getHabitDefinitionsOnce(): List<HabitDefinitionEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertHabitDefinitionsIgnore(items: List<HabitDefinitionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHabitDefinition(item: HabitDefinitionEntity)

    @Query("SELECT * FROM habit_logs ORDER BY localDate DESC")
    fun observeHabitLogs(): Flow<List<HabitLogEntity>>

    @Query("SELECT * FROM habit_logs ORDER BY localDate DESC")
    suspend fun getHabitLogsOnce(): List<HabitLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHabitLog(log: HabitLogEntity)

    // Finance, Groceries, Kitchen, Supplements
    @Query("SELECT * FROM expenses ORDER BY localDate DESC, timestamp DESC")
    fun observeExpenses(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses ORDER BY localDate DESC, timestamp DESC")
    suspend fun getExpensesOnce(): List<ExpenseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpense(expense: ExpenseEntity): Long

    @Delete
    suspend fun deleteExpense(expense: ExpenseEntity)

    @Query("SELECT * FROM budgets ORDER BY monthKey DESC")
    fun observeBudgets(): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets ORDER BY monthKey DESC")
    suspend fun getBudgetsOnce(): List<BudgetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBudget(budget: BudgetEntity)

    @Query("SELECT * FROM grocery_items ORDER BY onShoppingList DESC, name ASC")
    fun observeGroceryItems(): Flow<List<GroceryItemEntity>>

    @Query("SELECT COUNT(*) FROM grocery_items")
    suspend fun countGroceryItems(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertGroceryItemsIgnore(items: List<GroceryItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGroceryItem(item: GroceryItemEntity): Long

    @Delete
    suspend fun deleteGroceryItem(item: GroceryItemEntity)

    @Query("SELECT * FROM kitchen_appliances ORDER BY name ASC")
    fun observeKitchenAppliances(): Flow<List<KitchenApplianceEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertKitchenAppliancesIgnore(items: List<KitchenApplianceEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertKitchenAppliance(item: KitchenApplianceEntity)

    @Query("SELECT * FROM supplements ORDER BY isActive DESC, name ASC")
    fun observeSupplements(): Flow<List<SupplementEntity>>

    @Query("SELECT * FROM supplements")
    suspend fun getSupplementsOnce(): List<SupplementEntity>

    @Query("SELECT COUNT(*) FROM supplements")
    suspend fun countSupplements(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSupplementsIgnore(items: List<SupplementEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSupplement(supplement: SupplementEntity): Long

    @Delete
    suspend fun deleteSupplement(supplement: SupplementEntity)

    @Query("SELECT * FROM supplement_logs ORDER BY localDate DESC, timestamp DESC")
    fun observeSupplementLogs(): Flow<List<SupplementLogEntity>>

    @Query("SELECT * FROM supplement_logs ORDER BY localDate DESC, timestamp DESC")
    suspend fun getSupplementLogsOnce(): List<SupplementLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSupplementLog(log: SupplementLogEntity): Long

    @Delete
    suspend fun deleteSupplementLog(log: SupplementLogEntity)

    // Challenges, Achievements, XP
    @Query("SELECT * FROM challenges ORDER BY isActive DESC, durationDays ASC")
    fun observeChallenges(): Flow<List<ChallengeEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertChallengesIgnore(items: List<ChallengeEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChallenge(challenge: ChallengeEntity)

    @Query("SELECT * FROM achievements ORDER BY isUnlocked DESC, xpReward ASC")
    fun observeAchievements(): Flow<List<AchievementEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAchievementsIgnore(items: List<AchievementEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAchievement(achievement: AchievementEntity)

    @Query("SELECT * FROM xp_transactions ORDER BY timestamp DESC")
    fun observeXpTransactions(): Flow<List<XpTransactionEntity>>

    @Query("SELECT * FROM xp_transactions ORDER BY timestamp DESC")
    suspend fun getXpTransactionsOnce(): List<XpTransactionEntity>

    /** IGNORE guarantees duplicate eventKeys never award double XP (Section 22). */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertXpIgnore(tx: XpTransactionEntity): Long

    // Weekly Reviews, Schedule, Coach, Action Plan, Roadmap
    @Query("SELECT * FROM weekly_reviews ORDER BY weekStartDate DESC")
    fun observeWeeklyReviews(): Flow<List<WeeklyReviewEntity>>

    @Query("SELECT * FROM weekly_reviews ORDER BY weekStartDate DESC")
    suspend fun getWeeklyReviewsOnce(): List<WeeklyReviewEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWeeklyReview(review: WeeklyReviewEntity): Long

    @Query("SELECT * FROM schedule_blocks ORDER BY sortOrder ASC")
    fun observeScheduleBlocks(): Flow<List<ScheduleBlockEntity>>

    @Query("SELECT COUNT(*) FROM schedule_blocks")
    suspend fun countScheduleBlocks(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertScheduleBlocksIgnore(items: List<ScheduleBlockEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertScheduleBlock(block: ScheduleBlockEntity): Long

    @Delete
    suspend fun deleteScheduleBlock(block: ScheduleBlockEntity)

    @Query("SELECT * FROM coach_messages ORDER BY timestamp ASC")
    fun observeCoachMessages(): Flow<List<CoachMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCoachMessage(msg: CoachMessageEntity): Long

    @Query("DELETE FROM coach_messages")
    suspend fun clearCoachMessages()

    @Query("SELECT * FROM action_plan_tasks ORDER BY sortOrder ASC")
    fun observeActionPlanTasks(): Flow<List<ActionPlanTaskEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertActionPlanTasksIgnore(items: List<ActionPlanTaskEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertActionPlanTask(task: ActionPlanTaskEntity)

    @Query("SELECT * FROM roadmap_milestones ORDER BY sortOrder ASC")
    fun observeRoadmapMilestones(): Flow<List<RoadmapMilestoneEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertRoadmapMilestonesIgnore(items: List<RoadmapMilestoneEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRoadmapMilestone(milestone: RoadmapMilestoneEntity)

    @Query("SELECT * FROM grocery_items ORDER BY onShoppingList DESC, name ASC")
    suspend fun getGroceryItemsOnce(): List<GroceryItemEntity>

    @Query("SELECT * FROM kitchen_appliances ORDER BY name ASC")
    suspend fun getKitchenAppliancesOnce(): List<KitchenApplianceEntity>

    @Query("SELECT * FROM challenges ORDER BY durationDays ASC")
    suspend fun getChallengesOnce(): List<ChallengeEntity>

    @Query("SELECT * FROM achievements ORDER BY xpReward ASC")
    suspend fun getAchievementsOnce(): List<AchievementEntity>

    @Query("SELECT * FROM schedule_blocks ORDER BY sortOrder ASC")
    suspend fun getScheduleBlocksOnce(): List<ScheduleBlockEntity>

    @Query("SELECT * FROM action_plan_tasks ORDER BY sortOrder ASC")
    suspend fun getActionPlanTasksOnce(): List<ActionPlanTaskEntity>

    @Query("SELECT * FROM roadmap_milestones ORDER BY sortOrder ASC")
    suspend fun getRoadmapMilestonesOnce(): List<RoadmapMilestoneEntity>

    // Native Reminders
    @Query("SELECT * FROM reminder_configs ORDER BY hourOfDay ASC, minute ASC")
    fun observeReminderConfigs(): Flow<List<ReminderConfigEntity>>

    @Query("SELECT * FROM reminder_configs ORDER BY hourOfDay ASC, minute ASC")
    suspend fun getReminderConfigsOnce(): List<ReminderConfigEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertReminderConfigsIgnore(items: List<ReminderConfigEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReminderConfig(config: ReminderConfigEntity)

    // 2.0 Daily Mission Overrides
    @Query("SELECT * FROM daily_mission_overrides ORDER BY localDate DESC, updatedAt DESC")
    fun observeMissionOverrides(): Flow<List<DailyMissionOverrideEntity>>

    @Query("SELECT * FROM daily_mission_overrides ORDER BY localDate DESC")
    suspend fun getMissionOverridesOnce(): List<DailyMissionOverrideEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMissionOverride(item: DailyMissionOverrideEntity): Long

    @Delete
    suspend fun deleteMissionOverride(item: DailyMissionOverrideEntity)

    // 2.0 Vision Board
    @Query("SELECT * FROM vision_board_items ORDER BY isPinned DESC, createdAt DESC")
    fun observeVisionBoardItems(): Flow<List<VisionBoardItemEntity>>

    @Query("SELECT * FROM vision_board_items ORDER BY createdAt DESC")
    suspend fun getVisionBoardItemsOnce(): List<VisionBoardItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVisionBoardItem(item: VisionBoardItemEntity): Long

    @Delete
    suspend fun deleteVisionBoardItem(item: VisionBoardItemEntity)

    // 2.0 Future-Self Journal
    @Query("SELECT * FROM journal_entries ORDER BY localDate DESC, createdAt DESC")
    fun observeJournalEntries(): Flow<List<JournalEntryEntity>>

    @Query("SELECT * FROM journal_entries ORDER BY localDate DESC, createdAt DESC")
    suspend fun getJournalEntriesOnce(): List<JournalEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertJournalEntry(entry: JournalEntryEntity): Long

    @Delete
    suspend fun deleteJournalEntry(entry: JournalEntryEntity)

    // 2.0 Comeback Events
    @Query("SELECT * FROM comeback_events ORDER BY triggeredDate DESC, createdAt DESC")
    fun observeComebackEvents(): Flow<List<ComebackEventEntity>>

    @Query("SELECT * FROM comeback_events ORDER BY triggeredDate DESC, createdAt DESC")
    suspend fun getComebackEventsOnce(): List<ComebackEventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertComebackEvent(event: ComebackEventEntity): Long

    // 2.1 Cult Command Centre — Membership, Attendance, Classes, Equipment, Bag, Trainer Feedback
    @Query("SELECT * FROM cult_memberships WHERE id = 1")
    fun observeCultMembership(): Flow<CultMembershipEntity?>

    @Query("SELECT * FROM cult_memberships WHERE id = 1")
    suspend fun getCultMembershipOnce(): CultMembershipEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCultMembership(membership: CultMembershipEntity)

    @Query("SELECT * FROM gym_attendance ORDER BY localDate DESC, checkInTime DESC, id DESC")
    fun observeGymAttendance(): Flow<List<GymAttendanceEntity>>

    @Query("SELECT * FROM gym_attendance ORDER BY localDate DESC, checkInTime DESC, id DESC")
    suspend fun getGymAttendanceOnce(): List<GymAttendanceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGymAttendance(entry: GymAttendanceEntity): Long

    @Delete
    suspend fun deleteGymAttendance(entry: GymAttendanceEntity)

    @Query("SELECT * FROM cult_class_plans ORDER BY localDate ASC, startTime ASC")
    fun observeCultClassPlans(): Flow<List<CultClassPlanEntity>>

    @Query("SELECT * FROM cult_class_plans ORDER BY localDate ASC, startTime ASC")
    suspend fun getCultClassPlansOnce(): List<CultClassPlanEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCultClassPlan(plan: CultClassPlanEntity): Long

    @Delete
    suspend fun deleteCultClassPlan(plan: CultClassPlanEntity)

    @Query("SELECT * FROM gym_equipment_profiles ORDER BY isPreferred DESC, gymName ASC")
    fun observeGymEquipmentProfiles(): Flow<List<GymEquipmentProfileEntity>>

    @Query("SELECT * FROM gym_equipment_profiles ORDER BY isPreferred DESC, gymName ASC")
    suspend fun getGymEquipmentProfilesOnce(): List<GymEquipmentProfileEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGymEquipmentProfile(profile: GymEquipmentProfileEntity): Long

    @Delete
    suspend fun deleteGymEquipmentProfile(profile: GymEquipmentProfileEntity)

    @Query("SELECT * FROM gym_bag_items ORDER BY sortOrder ASC, id ASC")
    fun observeGymBagItems(): Flow<List<GymBagItemEntity>>

    @Query("SELECT * FROM gym_bag_items ORDER BY sortOrder ASC, id ASC")
    suspend fun getGymBagItemsOnce(): List<GymBagItemEntity>

    @Query("SELECT COUNT(*) FROM gym_bag_items")
    suspend fun countGymBagItems(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertGymBagItemsIgnore(items: List<GymBagItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGymBagItem(item: GymBagItemEntity): Long

    @Delete
    suspend fun deleteGymBagItem(item: GymBagItemEntity)

    @Query("UPDATE gym_bag_items SET isChecked = 0")
    suspend fun resetGymBagChecklist()

    @Query("SELECT * FROM trainer_feedback ORDER BY localDate DESC, createdAt DESC")
    fun observeTrainerFeedback(): Flow<List<TrainerFeedbackEntity>>

    @Query("SELECT * FROM trainer_feedback ORDER BY localDate DESC, createdAt DESC")
    suspend fun getTrainerFeedbackOnce(): List<TrainerFeedbackEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTrainerFeedback(feedback: TrainerFeedbackEntity): Long

    @Delete
    suspend fun deleteTrainerFeedback(feedback: TrainerFeedbackEntity)

    // Phase 5.5 — Universal Personalization, Target History & Opt-In Women's Health
    @Query("SELECT * FROM user_personalization_profiles WHERE id = 1")
    fun observePersonalizationProfile(): Flow<UserPersonalizationProfileEntity?>

    @Query("SELECT * FROM user_personalization_profiles WHERE id = 1")
    suspend fun getPersonalizationProfileOnce(): UserPersonalizationProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPersonalizationProfile(profile: UserPersonalizationProfileEntity)

    @Query("SELECT * FROM nutrition_target_history ORDER BY effectiveDateIso DESC, createdAt DESC")
    fun observeNutritionTargetHistory(): Flow<List<NutritionTargetHistoryEntity>>

    @Query("SELECT * FROM nutrition_target_history ORDER BY effectiveDateIso DESC, createdAt DESC")
    suspend fun getNutritionTargetHistoryOnce(): List<NutritionTargetHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNutritionTargetHistory(entry: NutritionTargetHistoryEntity): Long

    @Query("SELECT * FROM menstrual_cycles ORDER BY startDateIso DESC, id DESC")
    fun observeMenstrualCycles(): Flow<List<MenstrualCycleEntity>>

    @Query("SELECT * FROM menstrual_cycles ORDER BY startDateIso DESC, id DESC")
    suspend fun getMenstrualCyclesOnce(): List<MenstrualCycleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMenstrualCycle(cycle: MenstrualCycleEntity): Long

    @Delete
    suspend fun deleteMenstrualCycle(cycle: MenstrualCycleEntity)

    @Query("SELECT * FROM wellness_symptom_logs ORDER BY localDate DESC, createdAt DESC")
    fun observeWellnessSymptomLogs(): Flow<List<WellnessSymptomLogEntity>>

    @Query("SELECT * FROM wellness_symptom_logs ORDER BY localDate DESC, createdAt DESC")
    suspend fun getWellnessSymptomLogsOnce(): List<WellnessSymptomLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWellnessSymptomLog(log: WellnessSymptomLogEntity): Long

    @Delete
    suspend fun deleteWellnessSymptomLog(log: WellnessSymptomLogEntity)

    @Query("SELECT * FROM womens_wellness_preferences WHERE id = 1")
    fun observeWomensWellnessPreferences(): Flow<WomensWellnessPreferencesEntity?>

    @Query("SELECT * FROM womens_wellness_preferences WHERE id = 1")
    suspend fun getWomensWellnessPreferencesOnce(): WomensWellnessPreferencesEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWomensWellnessPreferences(prefs: WomensWellnessPreferencesEntity)

    // Personalized workout program upsert helpers (preserve all historical sessions/sets)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgram(program: WorkoutProgramEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTemplates(templates: List<WorkoutTemplateEntity>)

    @Query("DELETE FROM workout_templates WHERE programId = :programId")
    suspend fun deleteTemplatesForProgram(programId: String)

    // Phase 6 — Saved Meal Combos, Packaged Barcodes, Quick Log Events & Undo Helpers
    @Query("SELECT * FROM saved_meal_combos ORDER BY isFavourite DESC, useCount DESC, lastUsedAt DESC")
    fun observeSavedMealCombos(): Flow<List<SavedMealComboEntity>>

    @Query("SELECT * FROM saved_meal_combos ORDER BY isFavourite DESC, useCount DESC, lastUsedAt DESC")
    suspend fun getSavedMealCombosOnce(): List<SavedMealComboEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSavedMealCombo(combo: SavedMealComboEntity)

    @Delete
    suspend fun deleteSavedMealCombo(combo: SavedMealComboEntity)

    @Query("SELECT * FROM packaged_food_barcodes ORDER BY updatedAt DESC, productName ASC")
    fun observePackagedFoodBarcodes(): Flow<List<PackagedFoodBarcodeEntity>>

    @Query("SELECT * FROM packaged_food_barcodes ORDER BY productName ASC")
    suspend fun getPackagedFoodBarcodesOnce(): List<PackagedFoodBarcodeEntity>

    @Query("SELECT * FROM packaged_food_barcodes WHERE barcode = :barcode LIMIT 1")
    suspend fun getPackagedFoodByBarcode(barcode: String): PackagedFoodBarcodeEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPackagedFoodBarcodesIgnore(items: List<PackagedFoodBarcodeEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPackagedFoodBarcode(item: PackagedFoodBarcodeEntity)

    @Query("SELECT * FROM quick_log_events ORDER BY createdAt DESC LIMIT 50")
    fun observeQuickLogEvents(): Flow<List<QuickLogEventEntity>>

    @Query("SELECT * FROM quick_log_events WHERE clientActionId = :clientActionId LIMIT 1")
    suspend fun getQuickLogEventByClientActionId(clientActionId: String): QuickLogEventEntity?

    @Query("SELECT * FROM quick_log_events WHERE isUndone = 0 ORDER BY createdAt DESC LIMIT 1")
    suspend fun getLatestUndoableQuickLogEvent(): QuickLogEventEntity?

    @Query("SELECT * FROM quick_log_events WHERE isUndone = 0 AND actionType = :actionType ORDER BY createdAt DESC LIMIT 1")
    suspend fun getLatestUndoableQuickLogEventByType(actionType: String): QuickLogEventEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertQuickLogEventIgnore(event: QuickLogEventEntity): Long

    @Query("UPDATE quick_log_events SET isUndone = 1 WHERE id = :eventId")
    suspend fun markQuickLogEventUndone(eventId: Long)

    @Query("DELETE FROM water_logs WHERE id IN (:ids)")
    suspend fun deleteWaterLogsByIds(ids: List<Long>)

    @Query("DELETE FROM food_logs WHERE id IN (:ids)")
    suspend fun deleteFoodLogsByIds(ids: List<Long>)

    @Query("DELETE FROM supplement_logs WHERE id IN (:ids)")
    suspend fun deleteSupplementLogsByIds(ids: List<Long>)

    @Query("DELETE FROM expenses WHERE id IN (:ids)")
    suspend fun deleteExpensesByIds(ids: List<Long>)

    @Query("DELETE FROM sleep_logs WHERE id IN (:ids)")
    suspend fun deleteSleepLogsByIds(ids: List<Long>)

    @Query("DELETE FROM cardio_sessions WHERE id IN (:ids)")
    suspend fun deleteCardioSessionsByIds(ids: List<Long>)

    @Query("DELETE FROM body_measurements WHERE id IN (:ids)")
    suspend fun deleteBodyMeasurementsByIds(ids: List<Long>)

    @Query("DELETE FROM journal_entries WHERE id IN (:ids)")
    suspend fun deleteJournalEntriesByIds(ids: List<Long>)

    @Query("DELETE FROM xp_transactions WHERE eventKey = :eventKey")
    suspend fun deleteXpByEventKey(eventKey: String)

    @Query("DELETE FROM recovery_logs WHERE localDate = :localDate")
    suspend fun deleteRecoveryLogByDate(localDate: String)

    @Query("DELETE FROM habit_logs WHERE localDate = :localDate AND habitKey = :habitKey")
    suspend fun deleteHabitLog(localDate: String, habitKey: String)

    // Destructive Reset Helpers (only invoked after explicit user confirmation)
    @Query("DELETE FROM body_measurements") suspend fun clearMeasurements()
    @Query("DELETE FROM inbody_reports") suspend fun clearInBodyReports()
    @Query("DELETE FROM progress_photos") suspend fun clearProgressPhotos()
    @Query("DELETE FROM workout_sessions") suspend fun clearWorkoutSessions()
    @Query("DELETE FROM workout_sets") suspend fun clearWorkoutSets()
    @Query("DELETE FROM personal_records") suspend fun clearPersonalRecords()
    @Query("DELETE FROM cardio_sessions") suspend fun clearCardioSessions()
    @Query("DELETE FROM food_logs") suspend fun clearFoodLogs()
    @Query("DELETE FROM water_logs") suspend fun clearWaterLogs()
    @Query("DELETE FROM sleep_logs") suspend fun clearSleepLogs()
    @Query("DELETE FROM step_logs") suspend fun clearStepLogs()
    @Query("DELETE FROM recovery_logs") suspend fun clearRecoveryLogs()
    @Query("DELETE FROM habit_logs") suspend fun clearHabitLogs()
    @Query("DELETE FROM expenses") suspend fun clearExpenses()
    @Query("DELETE FROM budgets") suspend fun clearBudgets()
    @Query("DELETE FROM supplement_logs") suspend fun clearSupplementLogs()
    @Query("DELETE FROM xp_transactions") suspend fun clearXpTransactions()
    @Query("DELETE FROM weekly_reviews") suspend fun clearWeeklyReviews()
    @Query("DELETE FROM recipes") suspend fun clearRecipes()
    @Query("DELETE FROM daily_mission_overrides") suspend fun clearMissionOverrides()
    @Query("DELETE FROM vision_board_items") suspend fun clearVisionBoardItems()
    @Query("DELETE FROM journal_entries") suspend fun clearJournalEntries()
    @Query("DELETE FROM comeback_events") suspend fun clearComebackEvents()
    @Query("DELETE FROM cult_memberships") suspend fun clearCultMemberships()
    @Query("DELETE FROM gym_attendance") suspend fun clearGymAttendance()
    @Query("DELETE FROM cult_class_plans") suspend fun clearCultClassPlans()
    @Query("DELETE FROM gym_equipment_profiles") suspend fun clearGymEquipmentProfiles()
    @Query("DELETE FROM trainer_feedback") suspend fun clearTrainerFeedback()
    @Query("DELETE FROM nutrition_target_history") suspend fun clearNutritionTargetHistory()
    @Query("DELETE FROM menstrual_cycles") suspend fun clearMenstrualCycles()
    @Query("DELETE FROM wellness_symptom_logs") suspend fun clearWellnessSymptomLogs()
    @Query("DELETE FROM womens_wellness_preferences") suspend fun clearWomensWellnessPreferences()
    @Query("DELETE FROM user_personalization_profiles") suspend fun clearPersonalizationProfiles()
    @Query("DELETE FROM saved_meal_combos") suspend fun clearSavedMealCombos()
    @Query("DELETE FROM quick_log_events") suspend fun clearQuickLogEvents()

    // Phase 5.8F — Prime, Train, Recover & Beast Guardian Safety (Room v7)
    @Query("SELECT * FROM body_discomfort_reports ORDER BY isActive DESC, timestamp DESC")
    fun observeBodyDiscomfortReports(): Flow<List<BodyDiscomfortReportEntity>>

    @Query("SELECT * FROM body_discomfort_reports ORDER BY isActive DESC, timestamp DESC")
    suspend fun getBodyDiscomfortReportsOnce(): List<BodyDiscomfortReportEntity>

    @Query("SELECT * FROM body_discomfort_reports WHERE isActive = 1 ORDER BY severity DESC, timestamp DESC")
    suspend fun getActiveBodyDiscomfortReportsOnce(): List<BodyDiscomfortReportEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBodyDiscomfortReport(report: BodyDiscomfortReportEntity): Long

    @Query("UPDATE body_discomfort_reports SET isActive = 0 WHERE id = :id")
    suspend fun resolveBodyDiscomfortReport(id: Long)

    @Delete
    suspend fun deleteBodyDiscomfortReport(report: BodyDiscomfortReportEntity)

    @Query("SELECT * FROM workout_readiness_checkins ORDER BY localDate DESC, timestamp DESC")
    fun observeWorkoutReadinessCheckins(): Flow<List<WorkoutReadinessCheckinEntity>>

    @Query("SELECT * FROM workout_readiness_checkins ORDER BY localDate DESC, timestamp DESC")
    suspend fun getWorkoutReadinessCheckinsOnce(): List<WorkoutReadinessCheckinEntity>

    @Query("SELECT * FROM workout_readiness_checkins WHERE localDate = :localDate ORDER BY timestamp DESC LIMIT 1")
    suspend fun getLatestReadinessForDate(localDate: String): WorkoutReadinessCheckinEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWorkoutReadinessCheckin(checkin: WorkoutReadinessCheckinEntity): Long

    @Query("SELECT * FROM workout_lifecycle_logs ORDER BY localDate DESC, timestamp DESC")
    fun observeWorkoutLifecycleLogs(): Flow<List<WorkoutLifecycleLogEntity>>

    @Query("SELECT * FROM workout_lifecycle_logs ORDER BY localDate DESC, timestamp DESC")
    suspend fun getWorkoutLifecycleLogsOnce(): List<WorkoutLifecycleLogEntity>

    @Query("SELECT * FROM workout_lifecycle_logs WHERE localDate = :localDate AND phase = :phase ORDER BY timestamp DESC")
    suspend fun getLifecycleLogsForDateAndPhase(localDate: String, phase: String): List<WorkoutLifecycleLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWorkoutLifecycleLog(log: WorkoutLifecycleLogEntity): Long

    @Query("DELETE FROM body_discomfort_reports") suspend fun clearBodyDiscomfortReports()
    @Query("DELETE FROM workout_readiness_checkins") suspend fun clearWorkoutReadinessCheckins()
    @Query("DELETE FROM workout_lifecycle_logs") suspend fun clearWorkoutLifecycleLogs()

    // Phase 7 — Ascension 4.0 Living 3D Characters, RPG Engine & Automation (Room v8)
    @Query("SELECT * FROM character_equipment_loadout WHERE id = 1")
    fun observeCharacterLoadout(): Flow<CharacterEquipmentLoadoutEntity?>

    @Query("SELECT * FROM character_equipment_loadout WHERE id = 1")
    suspend fun getCharacterLoadoutOnce(): CharacterEquipmentLoadoutEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCharacterLoadout(loadout: CharacterEquipmentLoadoutEntity)

    @Query("SELECT * FROM unlocked_cosmetics ORDER BY unlockedAt DESC")
    fun observeUnlockedCosmetics(): Flow<List<UnlockedCosmeticEntity>>

    @Query("SELECT * FROM unlocked_cosmetics ORDER BY unlockedAt DESC")
    suspend fun getUnlockedCosmeticsOnce(): List<UnlockedCosmeticEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertUnlockedCosmetic(cosmetic: UnlockedCosmeticEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUnlockedCosmetic(cosmetic: UnlockedCosmeticEntity)

    @Query("SELECT * FROM skill_tree_nodes ORDER BY branch ASC, requiredXp ASC")
    fun observeSkillTreeNodes(): Flow<List<SkillTreeNodeEntity>>

    @Query("SELECT * FROM skill_tree_nodes ORDER BY branch ASC, requiredXp ASC")
    suspend fun getSkillTreeNodesOnce(): List<SkillTreeNodeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSkillTreeNode(node: SkillTreeNodeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSkillTreeNodes(nodes: List<SkillTreeNodeEntity>)

    @Query("SELECT * FROM rpg_quests ORDER BY status ASC, cadence ASC, questId ASC")
    fun observeRpgQuests(): Flow<List<RpgQuestEntity>>

    @Query("SELECT * FROM rpg_quests ORDER BY status ASC, cadence ASC, questId ASC")
    suspend fun getRpgQuestsOnce(): List<RpgQuestEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRpgQuest(quest: RpgQuestEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRpgQuests(quests: List<RpgQuestEntity>)

    @Query("SELECT * FROM rpg_campaigns ORDER BY status ASC, campaignId ASC")
    fun observeRpgCampaigns(): Flow<List<RpgCampaignEntity>>

    @Query("SELECT * FROM rpg_campaigns ORDER BY status ASC, campaignId ASC")
    suspend fun getRpgCampaignsOnce(): List<RpgCampaignEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRpgCampaign(campaign: RpgCampaignEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRpgCampaigns(campaigns: List<RpgCampaignEntity>)

    @Query("SELECT * FROM rpg_reward_events ORDER BY createdAt DESC LIMIT 100")
    fun observeRpgRewardEvents(): Flow<List<RpgRewardEventEntity>>

    @Query("SELECT * FROM rpg_reward_events ORDER BY createdAt DESC")
    suspend fun getRpgRewardEventsOnce(): List<RpgRewardEventEntity>

    @Query("SELECT * FROM rpg_reward_events WHERE eventId = :eventId LIMIT 1")
    suspend fun getRpgRewardEventById(eventId: String): RpgRewardEventEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertRpgRewardEvent(event: RpgRewardEventEntity): Long

    @Query("UPDATE rpg_reward_events SET undone = 1 WHERE eventId = :eventId")
    suspend fun markRpgRewardEventUndone(eventId: String)

    @Query("SELECT * FROM automation_preferences WHERE id = 1")
    fun observeAutomationPreferences(): Flow<AutomationPreferencesEntity?>

    @Query("SELECT * FROM automation_preferences WHERE id = 1")
    suspend fun getAutomationPreferencesOnce(): AutomationPreferencesEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAutomationPreferences(prefs: AutomationPreferencesEntity)

    @Query("DELETE FROM character_equipment_loadout") suspend fun clearCharacterLoadout()
    @Query("DELETE FROM unlocked_cosmetics") suspend fun clearUnlockedCosmetics()
    @Query("DELETE FROM skill_tree_nodes") suspend fun clearSkillTreeNodes()
    @Query("DELETE FROM rpg_quests") suspend fun clearRpgQuests()
    @Query("DELETE FROM rpg_campaigns") suspend fun clearRpgCampaigns()
    @Query("DELETE FROM rpg_reward_events") suspend fun clearRpgRewardEvents()
    @Query("DELETE FROM automation_preferences") suspend fun clearAutomationPreferences()

    // Phase 6.3 — Persistent Exercise Timers
    @Query("SELECT * FROM exercise_timer_states ORDER BY updatedAt DESC")
    fun observeExerciseTimerStates(): Flow<List<ExerciseTimerStateEntity>>

    @Query("SELECT * FROM exercise_timer_states ORDER BY updatedAt DESC")
    suspend fun getExerciseTimerStatesOnce(): List<ExerciseTimerStateEntity>

    @Query("SELECT * FROM exercise_timer_states WHERE timerKey = :timerKey LIMIT 1")
    suspend fun getExerciseTimerStateByKey(timerKey: String): ExerciseTimerStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExerciseTimerState(state: ExerciseTimerStateEntity)

    @Query("DELETE FROM exercise_timer_states WHERE timerKey = :timerKey")
    suspend fun deleteExerciseTimerState(timerKey: String)

    @Query("DELETE FROM exercise_timer_states WHERE sessionId = :sessionId")
    suspend fun clearExerciseTimerStatesForSession(sessionId: Long)

    @Query("DELETE FROM exercise_timer_states")
    suspend fun clearAllExerciseTimerStates()
}
