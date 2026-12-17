package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.AiNutritionEngine
import com.example.core.BeastSmartSuggestionsEngine
import com.example.core.DateUtils
import com.example.core.PersonalizationEngine
import com.example.data.BeastRepository
import com.example.data.backup.BackupExportManager
import com.example.data.db.*
import com.example.data.logging.BeastCentralLoggingService
import com.example.data.logging.WidgetPreferencesStore
import com.example.widgets.BeastWidgetActionReceiver
import com.example.widgets.BeastWidgetSnapshotLoader
import com.example.widgets.BeastWidgetUpdater
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Phase 6.1 — Full 12-Step Workout Widget Lifecycle, Universal Undo Dependent-State Consistency,
 * Realistic Room v5 -> v6 Migration, Backup v6 & Legacy v5 Restore Compatibility, and
 * Privacy / Safety / Read-Only Widget Regression Suite.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase61WorkoutUndoMigrationPrivacyTest {

    private fun newRepo(): Pair<BeastDatabase, BeastRepository> {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, BeastDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        return db to BeastRepository(db.dao(), db)
    }

    @Test
    fun `workout widget 12-step lifecycle tracks previous performance, pause without inflated elapsed time, undo rest clear, and idempotent finish`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        WidgetPreferencesStore.setWidgetQuickActionsEnabled(context, true)
        WidgetPreferencesStore.setWeightUnit(context, "KG")
        WidgetPreferencesStore.setWeightIncrementKg(context, 2.5)
        WidgetPreferencesStore.setActiveExerciseOrder(context, -1)

        val (db, repo) = newRepo()
        try {
            repo.ensureSeeded()
            val dao = db.dao()
            val logger = BeastCentralLoggingService(context, repo)

            // Seed a completed historical session so "Last ..." previous performance exists
            val tpl = dao.getTemplatesForProgram("full_body_3day").first { !it.isRestDay }
            val histSessionId = dao.insertSession(
                WorkoutSessionEntity(
                    localDate = "2026-12-01",
                    templateId = tpl.id,
                    templateTitle = tpl.title,
                    mode = "BEAST",
                    startedAtMs = System.currentTimeMillis() - 7 * 86_400_000L,
                    finishedAtMs = System.currentTimeMillis() - 7 * 86_400_000L + 2_700_000L,
                    isCompleted = true,
                    isDraft = false,
                    totalWorkingSets = 1,
                    totalReps = 10,
                    totalVolumeKg = 600.0
                )
            )
            // Step 1: Start today's workout
            val startRes = logger.startOrResumeTodaysWorkout(fromWidget = true)
            assertTrue(startRes.success)
            val draft1 = dao.getActiveDraftSessionOnce()!!

            // Step 2 & 3: Load current exercise & insert prior completed performance for it
            val firstSet = logger.getCurrentActiveSet()!!.second
            dao.insertSet(
                WorkoutSetEntity(
                    sessionId = histSessionId,
                    exerciseId = firstSet.exerciseId,
                    exerciseName = firstSet.exerciseName,
                    primaryMuscle = firstSet.primaryMuscle,
                    loadType = firstSet.loadType,
                    exerciseOrder = 0,
                    setNumber = 1,
                    weightKg = 55.0,
                    reps = 10,
                    isCompleted = true,
                    timestamp = System.currentTimeMillis() - 7 * 86_400_000L
                )
            )
            val snapBefore = BeastWidgetSnapshotLoader.loadFromDao(dao, WidgetPreferencesStore.loadConfig(context))
            assertTrue(
                "Widget must display previous performance (was: ${snapBefore.activeSetMetaLine})",
                snapBefore.activeSetMetaLine.contains("Last 55 kg") && snapBefore.activeSetMetaLine.contains("× 10")
            )

            // Step 4: Adjust weight & reps via widget actions
            val origWeight = firstSet.weightKg
            val origReps = firstSet.reps
            assertTrue(logger.adjustActiveSetWeight(+1).success)
            assertTrue(logger.adjustActiveSetReps(+1).success)
            val adjusted = logger.getCurrentActiveSet()!!.second
            assertEquals(origWeight + 2.5, adjusted.weightKg, 0.01)
            assertEquals(origReps + 1, adjusted.reps)

            // Step 5 & 6: Log actual completed set & verify rest timer started
            val log1 = logger.logCurrentActiveSet(weightOverrideKg = 60.0, repsOverride = 10)
            assertTrue(log1.success)
            val draftAfterLog1 = dao.getActiveDraftSessionOnce()!!
            assertNotNull("Rest timer must start after logging set", draftAfterLog1.restTimerEndAtMs)
            assertTrue(draftAfterLog1.restTimerEndAtMs!! > System.currentTimeMillis())

            // Step 7: Next set auto-loads
            val secondSet = logger.getCurrentActiveSet()!!.second
            assertEquals(2, secondSet.setNumber)
            assertTrue(logger.logCurrentActiveSet(weightOverrideKg = 62.5, repsOverride = 8).success)

            // Step 8: Undo incorrect second set — restores set 2 incomplete AND clears stale rest timer
            val undoSet = logger.undoLastActiveSet()
            assertTrue(undoSet.success)
            val draftAfterUndo = dao.getActiveDraftSessionOnce()!!
            assertNull("Undoing set must clear rest timer", draftAfterUndo.restTimerEndAtMs)
            val refocused = logger.getCurrentActiveSet()!!.second
            assertEquals(secondSet.id, refocused.id)
            assertFalse(refocused.isCompleted)

            // Step 9: Switch exercises
            val beforeOrder = refocused.exerciseOrder
            val switchRes = logger.moveToNextExercise()
            assertTrue(switchRes.success)
            val afterSwitch = logger.getCurrentActiveSet()!!.second
            assertTrue(afterSwitch.exerciseOrder != beforeOrder)

            // Step 10 & 11: Pause workout, simulate process death + 30-min pause elapsed, verify elapsed time does NOT inflate
            val baseStart = System.currentTimeMillis() - 40 * 60_000L
            val pausedAt = System.currentTimeMillis() - 30 * 60_000L // Active time should be 10m, NOT 40m!
            dao.updateSession(draftAfterUndo.copy(startedAtMs = baseStart, pausedAtMs = pausedAt, totalPausedMs = 0L))
            // Simulate process restart by instantiating a fresh logging service & reading snapshot directly from SQLite
            val freshLogger = BeastCentralLoggingService(context, repo)
            val snapPaused = BeastWidgetSnapshotLoader.loadFromDao(dao, WidgetPreferencesStore.loadConfig(context))
            assertTrue(snapPaused.activeWorkoutPaused)
            assertEquals("Active elapsed time must exclude paused time", "Paused · 10m", snapPaused.todayWorkoutDuration)
            assertTrue(freshLogger.togglePauseActiveWorkout().success)
            val resumedDraft = dao.getActiveDraftSessionOnce()!!
            assertNull(resumedDraft.pausedAtMs)
            assertTrue("totalPausedMs must accumulate pause duration", resumedDraft.totalPausedMs >= 29 * 60_000L)

            // Step 12: Finish workout + verify idempotent double-finish creates zero duplicate PRs/sessions/XP
            val fin1 = freshLogger.finishActiveWorkoutConfirmed("Strong session")
            assertTrue(fin1.success)
            val prsAfter1 = dao.getPersonalRecordsOnce().size
            val xpAfter1 = dao.getXpTransactionsOnce().size
            val completedSessions1 = dao.getSessionsOnce().count { it.isCompleted }

            // Direct duplicate finish call on already-completed session must be a safe no-op
            repo.finishWorkoutSession(draft1.id, "Duplicate finish")
            assertEquals("Zero duplicate PRs on double finish", prsAfter1, dao.getPersonalRecordsOnce().size)
            assertEquals("Zero duplicate XP on double finish", xpAfter1, dao.getXpTransactionsOnce().size)
            assertEquals("Zero duplicate sessions on double finish", completedSessions1, dao.getSessionsOnce().count { it.isCompleted })

            // Verify bodyweight, timed & distance formatting
            assertEquals("BW × 15", BeastWidgetSnapshotLoader.formatLoadReps("BODYWEIGHT", 0.0, 15, "KG"))
            assertEquals("BW+10.0kg × 8", BeastWidgetSnapshotLoader.formatLoadReps("BODYWEIGHT", 10.0, 8, "KG"))
            assertEquals("45s hold", BeastWidgetSnapshotLoader.formatLoadReps("TIMED", 0.0, 45, "KG"))
            assertEquals("400m", BeastWidgetSnapshotLoader.formatLoadReps("DISTANCE", 0.0, 400, "KG"))
        } finally {
            db.close()
        }
    }

    @Test
    fun `universal undo cleanly reverts dependent habits, daily XP, side water, supplement servings, recovery and protects unrelated records`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val (db, repo) = newRepo()
        try {
            repo.ensureSeeded()
            val dao = db.dao()
            val logger = BeastCentralLoggingService(context, repo)
            val today = DateUtils.todayIso()
            val yesterday = DateUtils.daysAgoIso(1)

            // Seed unrelated yesterday records that MUST NEVER be touched by any Undo
            dao.insertWaterLog(WaterLogEntity(localDate = yesterday, amountMl = 1000))
            dao.insertFoodLog(
                FoodLogEntity(
                    localDate = yesterday, mealCategory = "Dinner", foodId = "large_egg",
                    foodName = "Whole Boiled Egg", quantityAmount = 2.0, unitLabel = "piece",
                    gramsEquivalent = 100.0, isRawEntry = false, kcal = 144.0,
                    proteinG = 12.6, carbsG = 1.1, fatG = 9.9, fibreG = 0.0
                )
            )
            dao.upsertGoals(FitnessGoalsEntity(id = 1, waterTargetMl = 500, proteinMinG = 25, proteinTargetG = 100))

            // 1. Hydration crossing goal -> earns hydration habit + xp_water_ -> Undo reverts BOTH!
            val wAction = "water_dedupe_test_1"
            val w1 = logger.logHydration(500, today, wAction)
            assertTrue(w1.success)
            // Rapid duplicate tap with same clientActionId must deduplicate
            val wDup = logger.logHydration(500, today, wAction)
            assertTrue(wDup.deduplicated)
            assertEquals(500, dao.getWaterLogsOnce().filter { it.localDate == today }.sumOf { it.amountMl })
            assertTrue(dao.getHabitLogsOnce().any { it.localDate == today && it.habitKey == "hydration" && it.isCompleted })
            assertTrue(dao.getXpTransactionsOnce().any { it.eventKey == "xp_water_$today" })

            assertTrue(logger.undoLatestQuickLog().success)
            assertEquals(0, dao.getWaterLogsOnce().filter { it.localDate == today }.sumOf { it.amountMl })
            assertFalse("hydration habit must revert", dao.getHabitLogsOnce().any { it.localDate == today && it.habitKey == "hydration" && it.isCompleted })
            assertFalse("daily water XP must revert", dao.getXpTransactionsOnce().any { it.eventKey == "xp_water_$today" })
            assertEquals("Yesterday water untouched", 1000, dao.getWaterLogsOnce().filter { it.localDate == yesterday }.sumOf { it.amountMl })

            // 2. Multi-food meal + sideWaterMl crossing protein & hydration targets -> Undo reverts ALL
            val mealReview = AiNutritionEngine.parseNaturalLanguageMeal(
                input = "2 scoops whey protein and 500ml water",
                catalog = dao.getFoodsOnce(),
                foodLogs = emptyList(),
                todayIso = today
            )
            assertTrue(logger.confirmMealReview(mealReview).success)
            assertTrue(dao.getFoodLogsOnce().any { it.localDate == today })
            assertEquals(500, dao.getWaterLogsOnce().filter { it.localDate == today }.sumOf { it.amountMl })
            assertTrue(dao.getXpTransactionsOnce().any { it.eventKey == "xp_protein_$today" })

            assertTrue(logger.undoLatestQuickLog().success)
            assertTrue("Today food logs cleared", dao.getFoodLogsOnce().none { it.localDate == today })
            assertEquals("Side water also reverted", 0, dao.getWaterLogsOnce().filter { it.localDate == today }.sumOf { it.amountMl })
            assertFalse("protein XP reverted", dao.getXpTransactionsOnce().any { it.eventKey == "xp_protein_$today" })
            assertFalse("calorie_logging habit reverted", dao.getHabitLogsOnce().any { it.localDate == today && it.habitKey == "calorie_logging" })
            assertEquals("Yesterday food untouched", 1, dao.getFoodLogsOnce().count { it.localDate == yesterday })

            // 3. Creatine supplement -> decrements servings + sets creatine habit -> Undo restores BOTH
            val creatineId = dao.upsertSupplement(
                SupplementEntity(name = "Creatine Monohydrate", doseText = "5g", remainingServings = 50, totalServings = 60, isActive = true)
            )
            assertTrue(logger.markSupplementTaken(supplementId = creatineId, dateIso = today).success)
            assertEquals(49, dao.getSupplementsOnce().first { it.id == creatineId }.remainingServings)
            assertTrue(dao.getHabitLogsOnce().any { it.localDate == today && it.habitKey == "creatine" && it.isCompleted })

            assertTrue(logger.undoLatestQuickLog().success)
            assertEquals(50, dao.getSupplementsOnce().first { it.id == creatineId }.remainingServings)
            assertFalse(dao.getHabitLogsOnce().any { it.localDate == today && it.habitKey == "creatine" && it.isCompleted })

            // 4. Manual habit toggle -> Undo restores exact prior absent state
            assertTrue(logger.toggleManualHabit("homemade_meals", today).success)
            assertTrue(dao.getHabitLogsOnce().any { it.localDate == today && it.habitKey == "homemade_meals" && it.isCompleted })
            assertTrue(logger.undoLatestQuickLog().success)
            assertFalse(dao.getHabitLogsOnce().any { it.localDate == today && it.habitKey == "homemade_meals" && it.isCompleted })

            // 5. Sleep 7.5h + Rest Day -> earns sleep XP + recovery row + workout_or_recovery habit -> Undo reverts ALL
            assertTrue(logger.logSleepAndRecovery(sleepHours = 7.5, soreness = 3, energy = 3, markRestDay = true, dateIso = today).success)
            assertTrue(dao.getSleepLogsOnce().any { it.localDate == today })
            assertTrue(dao.getRecoveryLogsOnce().any { it.localDate == today && it.isPlannedOrMedicalRest })
            assertTrue(dao.getXpTransactionsOnce().any { it.eventKey == "xp_sleep_$today" })
            assertTrue(dao.getHabitLogsOnce().any { it.localDate == today && it.habitKey == "workout_or_recovery" && it.isCompleted })

            // Simulate process death before Undo by instantiating a new service instance
            val rebornLogger = BeastCentralLoggingService(context, repo)
            assertTrue(rebornLogger.undoLatestQuickLog().success)
            assertTrue(dao.getSleepLogsOnce().none { it.localDate == today })
            assertNull(dao.getRecoveryLogsOnce().firstOrNull { it.localDate == today })
            assertFalse(dao.getXpTransactionsOnce().any { it.eventKey == "xp_sleep_$today" })
            assertFalse(dao.getHabitLogsOnce().any { it.localDate == today && it.habitKey == "workout_or_recovery" })

            // 6. Body, Expense, Cardio, Journal — log & undo each
            assertTrue(rebornLogger.logBodyMeasurementQuick(75.2, 82.0, dateIso = today).success)
            assertTrue(rebornLogger.undoLatestQuickLog().success)
            assertTrue(dao.getMeasurementsOnce().none { it.localDate == today })

            assertTrue(rebornLogger.logExpenseQuick(220.0, "Food & Groceries", "Eggs", dateIso = today).success)
            assertTrue(rebornLogger.undoLatestQuickLog().success)
            assertTrue(dao.getExpensesOnce().none { it.localDate == today })

            assertTrue(rebornLogger.logCardioQuick("Brisk Walk", 30, dateIso = today).success)
            assertTrue(rebornLogger.undoLatestQuickLog().success)
            assertTrue(dao.getCardioSessionsOnce().none { it.localDate == today })

            assertTrue(rebornLogger.logJournalQuick("Great focus", dateIso = today).success)
            assertTrue(rebornLogger.undoLatestQuickLog().success)
            assertTrue(dao.getJournalEntriesOnce().none { it.localDate == today })
        } finally {
            db.close()
        }
    }

    @Test
    fun `room v5 to v6 migration preserves full legacy user state and Backup v6 and legacy v5 restore cleanly`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_phase61_full_v5_v6_${System.nanoTime()}.db"
        context.deleteDatabase(dbName)

        // Create rich legacy v5 fixture: profile, goals, measurements, active draft workout + sets,
        // food logs, XP, achievements, personalization, character style, and Women's Health records
        val prepDb = Room.databaseBuilder(context, BeastDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        val pDao = prepDb.dao()
        pDao.upsertProfile(UserProfileEntity(id = 1, name = "Ananya V5", age = 29, sex = "Female", onboardingCompleted = true))
        pDao.upsertGoals(FitnessGoalsEntity(id = 1, dailyCalories = 1850, proteinTargetG = 115))
        pDao.upsertPersonalizationProfile(
            UserPersonalizationProfileEntity(
                id = 1, preferredName = "Ananya", genderIdentity = "WOMAN",
                characterAppearanceStyle = "GODDESS_ASCENSION", transformationPath = "STRENGTH_ATHLETIC",
                allergiesCsv = "peanuts", usesManualMacroOverrides = true, profileCompleted = true
            )
        )
        pDao.upsertWomensWellnessPreferences(WomensWellnessPreferencesEntity(id = 1, moduleEnabled = true))
        pDao.upsertMenstrualCycle(MenstrualCycleEntity(startDateIso = "2026-11-25", cycleLengthDays = 28))
        pDao.upsertWellnessSymptomLog(WellnessSymptomLogEntity(localDate = "2026-11-26", cramps = 3, fatigue = 2))
        pDao.insertMeasurement(BodyMeasurementEntity(localDate = "2026-11-28", weightKg = 62.4, waistCm = 71.0))
        val draftId = pDao.insertSession(
            WorkoutSessionEntity(localDate = "2026-12-09", templateId = "t1", templateTitle = "Upper Strength", mode = "BEAST", startedAtMs = System.currentTimeMillis(), isDraft = true, isCompleted = false)
        )
        pDao.insertSet(
            WorkoutSetEntity(sessionId = draftId, exerciseId = "bench_press", exerciseName = "Bench Press", primaryMuscle = "Chest", loadType = "BARBELL", exerciseOrder = 0, setNumber = 1, weightKg = 40.0, reps = 8, isCompleted = true)
        )
        pDao.insertFoodLog(
            FoodLogEntity(localDate = "2026-12-08", mealCategory = "Lunch", foodId = "paneer_lowfat", foodName = "Paneer", quantityAmount = 100.0, unitLabel = "g", gramsEquivalent = 100.0, isRawEntry = false, kcal = 265.0, proteinG = 18.3, carbsG = 3.5, fatG = 18.0, fibreG = 0.0)
        )
        pDao.insertXpIgnore(XpTransactionEntity(eventKey = "v5_xp_test", localDate = "2026-12-08", category = "Workout", xpAmount = 5200, description = "Legacy XP"))
        pDao.upsertAchievement(AchievementEntity(key = "ach_first_workout", title = "First Forge", description = "Completed first workout", xpReward = 100, isUnlocked = true))
        prepDb.close()

        // Downgrade SQLite file to schema v5 by dropping the 3 Phase 6 + 3 Phase 5.8F tables
        val dbFile = context.getDatabasePath(dbName)
        SQLiteDatabase.openDatabase(dbFile.path, null, SQLiteDatabase.OPEN_READWRITE).use { sql ->
            sql.execSQL("DROP TABLE IF EXISTS saved_meal_combos")
            sql.execSQL("DROP TABLE IF EXISTS packaged_food_barcodes")
            sql.execSQL("DROP TABLE IF EXISTS quick_log_events")
            sql.execSQL("DROP TABLE IF EXISTS workout_readiness_checkins")
            sql.execSQL("DROP TABLE IF EXISTS body_discomfort_reports")
            sql.execSQL("DROP TABLE IF EXISTS workout_lifecycle_logs")
            sql.execSQL("DROP TABLE IF EXISTS character_equipment_loadout")
            sql.execSQL("DROP TABLE IF EXISTS unlocked_cosmetics")
            sql.execSQL("DROP TABLE IF EXISTS skill_tree_nodes")
            sql.execSQL("DROP TABLE IF EXISTS rpg_quests")
            sql.execSQL("DROP TABLE IF EXISTS rpg_campaigns")
            sql.execSQL("DROP TABLE IF EXISTS rpg_reward_events")
            sql.execSQL("DROP TABLE IF EXISTS automation_preferences")
            sql.version = 5
        }

        // Migrate v5 -> v6 using real MIGRATION_5_6
        val migrated = Room.databaseBuilder(context, BeastDatabase::class.java, dbName)
            .addMigrations(
                BeastDatabase.MIGRATION_1_2,
                BeastDatabase.MIGRATION_2_3,
                BeastDatabase.MIGRATION_3_4,
                BeastDatabase.MIGRATION_4_5,
                BeastDatabase.MIGRATION_5_6,
                BeastDatabase.MIGRATION_6_7,
                BeastDatabase.MIGRATION_7_8,
                BeastDatabase.MIGRATION_8_9
            )
            .allowMainThreadQueries()
            .build()

        try {
            val dao = migrated.dao()
            assertEquals("Ananya V5", dao.getProfileOnce()?.name)
            assertEquals("GODDESS_ASCENSION", dao.getPersonalizationProfileOnce()?.characterAppearanceStyle)
            assertTrue(dao.getPersonalizationProfileOnce()?.usesManualMacroOverrides == true)
            assertEquals(1, dao.getMenstrualCyclesOnce().size)
            assertEquals(1, dao.getWellnessSymptomLogsOnce().size)
            assertNotNull("Active draft session must survive v5->v6", dao.getActiveDraftSessionOnce())
            assertEquals(1, dao.getSetsForSessionOnce(draftId).size)
            assertEquals(1, dao.getFoodLogsOnce().size)
            assertEquals(5200, dao.getXpTransactionsOnce().sumOf { it.xpAmount })
            assertTrue(dao.getAchievementsOnce().any { it.key == "ach_first_workout" && it.isUnlocked })

            // Add Phase 6 records and verify Backup v6 export & restore round-trip
            dao.upsertSavedMealCombo(
                SavedMealComboEntity(id = "combo_morning", name = "Morning Oats", mealCategory = "Breakfast", itemsJson = "[]", totalKcal = 350.0, totalProteinG = 22.0)
            )
            dao.upsertPackagedFoodBarcode(
                PackagedFoodBarcodeEntity(barcode = "8901491101837", productName = "Amul Protein Buttermilk", servingSizeG = 200.0, kcalPer100g = 54.0, proteinPer100g = 7.5)
            )
            val v6Json = BackupExportManager.exportFullBackupJson(dao, includeSensitiveWomensHealth = false)
            val rootV6 = JSONObject(v6Json)
            assertEquals(BackupExportManager.BACKUP_SCHEMA_VERSION, rootV6.getInt("schemaVersion"))
            assertFalse("Sensitive Women's Health excluded by default", rootV6.has("menstrualCycles"))
            assertEquals(1, rootV6.getJSONArray("savedMealCombos").length())
            assertEquals(1, rootV6.getJSONArray("packagedFoodBarcodes").length())

            // Restore v6 into a brand new DB
            val (dbRestoredV6, _) = newRepo()
            try {
                val resV6 = BackupExportManager.restoreBackupJson(dbRestoredV6.dao(), v6Json, dbRestoredV6)
                assertTrue(resV6.success)
                assertEquals(1, dbRestoredV6.dao().getSavedMealCombosOnce().size)
                assertEquals(1, dbRestoredV6.dao().getPackagedFoodBarcodesOnce().size)
                assertEquals("GODDESS_ASCENSION", dbRestoredV6.dao().getPersonalizationProfileOnce()?.characterAppearanceStyle)
            } finally {
                dbRestoredV6.close()
            }

            // Verify legacy v5 JSON backup (without savedMealCombos / packagedFoodBarcodes) still restores cleanly
            rootV6.put("schemaVersion", 5)
            rootV6.remove("savedMealCombos")
            rootV6.remove("packagedFoodBarcodes")
            val (dbRestoredV5, _) = newRepo()
            try {
                val resV5 = BackupExportManager.restoreBackupJson(dbRestoredV5.dao(), rootV6.toString(), dbRestoredV5)
                assertTrue("Legacy v5 backup must restore cleanly on v6", resV5.success)
                assertEquals("Ananya V5", dbRestoredV5.dao().getProfileOnce()?.name)
                assertEquals(5200, dbRestoredV5.dao().getXpTransactionsOnce().sumOf { it.xpAmount })
            } finally {
                dbRestoredV5.close()
            }
        } finally {
            migrated.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun `privacy firewall, medical clearance, under-18 safety, read-only widgets and all 15 widget RemoteViews pass cleanly`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val (db, repo) = newRepo()
        try {
            repo.ensureSeeded()
            val dao = db.dao()

            // Enable Women's Health with sensitive symptoms + Under-18 + Medical Supervision + Read-only widgets
            dao.upsertProfile(UserProfileEntity(id = 1, name = "Teen Athlete", age = 16, onboardingCompleted = true))
            dao.upsertPersonalizationProfile(
                UserPersonalizationProfileEntity(
                    id = 1,
                    preferredName = "Teen Athlete",
                    safetyFlagsCsv = PersonalizationEngine.FLAG_MEDICAL_SUPERVISION,
                    profileCompleted = true
                )
            )
            dao.upsertWomensWellnessPreferences(WomensWellnessPreferencesEntity(id = 1, moduleEnabled = true, showOnWidgets = true))
            dao.upsertMenstrualCycle(MenstrualCycleEntity(startDateIso = "2026-12-02", bleedingIntensity = "HEAVY", notes = "Private period note"))
            dao.upsertWellnessSymptomLog(WellnessSymptomLogEntity(localDate = "2026-12-09", cramps = 4, notes = "Private cramps"))
            WidgetPreferencesStore.setWidgetQuickActionsEnabled(context, false)

            val snap = BeastWidgetSnapshotLoader.loadFromDao(dao, WidgetPreferencesStore.loadConfig(context))
            // 1. Women's Health privacy firewall across every field of BeastWidgetSnapshot
            val dumped = snap.toString().lowercase()
            listOf("period", "menstru", "cramp", "luteal", "follicular", "ovulat", "bleed").forEach { forbidden ->
                assertFalse("Widget snapshot leaked reproductive token '$forbidden'", dumped.contains(forbidden))
            }

            // 2. Medical supervision clearance must block direct widget workout launch CTA
            assertEquals("OPEN SAFETY GUIDANCE", snap.todayWorkoutCta)
            val logger = BeastCentralLoggingService(context, repo)
            val blockedStart = logger.startOrResumeTodaysWorkout(fromWidget = true)
            assertFalse(blockedStart.success)
            assertTrue(blockedStart.requiresInAppConfirmation)

            // 3. Under-18 safety must mask aggressive calorie/weight framing on widgets & smart suggestions
            assertTrue(snap.nutritionHiddenOrSafe)
            assertTrue(snap.bodyHiddenOrSafe)
            val suggestions = BeastSmartSuggestionsEngine.buildSuggestions(
                foodLogs = emptyList(),
                savedCombos = emptyList(),
                foods = dao.getFoodsOnce(),
                waterLogs = emptyList(),
                workoutSets = emptyList(),
                expenses = emptyList(),
                recoveryLogs = emptyList(),
                todayIso = DateUtils.todayIso(),
                dietaryPreference = "",
                allergiesCsv = "",
                safetyFlagsCsv = "",
                remainingProteinG = 80.0,
                remainingWaterMl = 1000,
                ageYears = 16
            )
            assertTrue(
                "Under-18 smart suggestions must not push calorie/deficit protein targets",
                suggestions.none { it.title.contains("Close", ignoreCase = true) || it.subtitle.contains("kcal", ignoreCase = true) }
            )

            // 4. Read-only widget mode rejects direct broadcast writes
            val rejected = BeastWidgetActionReceiver.handleWidgetAction(context, BeastWidgetUpdater.ACTION_HYDRATION_ADD_250)
            assertFalse(rejected.success)

            // 5. All 15 native widgets build cleanly in read-only mode AND interactive mode
            listOf(false, true).forEach { interactive ->
                val testSnap = snap.copy(widgetQuickActionsEnabled = interactive)
                assertNotNull(BeastWidgetUpdater.buildTransformationViews(context, testSnap))
                assertNotNull(BeastWidgetUpdater.buildWorkoutViews(context, testSnap))
                assertNotNull(BeastWidgetUpdater.buildNutritionViews(context, testSnap))
                assertNotNull(BeastWidgetUpdater.buildDisciplineViews(context, testSnap))
                assertNotNull(BeastWidgetUpdater.buildBodyViews(context, testSnap))
                assertNotNull(BeastWidgetUpdater.buildRankViews(context, testSnap))
                assertNotNull(BeastWidgetUpdater.buildHydrationViews(context, testSnap))
                assertNotNull(BeastWidgetUpdater.buildMotivationViews(context, testSnap))
                assertNotNull(BeastWidgetUpdater.buildCultAttendanceViews(context, testSnap))
                assertNotNull(BeastWidgetUpdater.buildCultMembershipViews(context, testSnap))
                assertNotNull(BeastWidgetUpdater.buildCultGymMissionViews(context, testSnap))
                assertNotNull(BeastWidgetUpdater.buildCultMembershipValueViews(context, testSnap))
                assertNotNull(BeastWidgetUpdater.buildSupplementsViews(context, testSnap))
                assertNotNull(BeastWidgetUpdater.buildRecoveryViews(context, testSnap))
                assertNotNull(BeastWidgetUpdater.buildCommandCentreViews(context, testSnap))
            }
        } finally {
            WidgetPreferencesStore.setWidgetQuickActionsEnabled(context, true)
            db.close()
        }
    }
}
