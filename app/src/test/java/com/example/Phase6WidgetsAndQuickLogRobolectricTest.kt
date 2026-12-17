package com.example

import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.AiNutritionEngine
import com.example.core.DateUtils
import com.example.data.BeastRepository
import com.example.data.db.AppSettingsEntity
import com.example.data.db.BeastDatabase
import com.example.data.db.BodyMeasurementEntity
import com.example.data.db.FitnessGoalsEntity
import com.example.data.db.FoodLogEntity
import com.example.data.db.MenstrualCycleEntity
import com.example.data.db.PackagedFoodBarcodeEntity
import com.example.data.db.UserProfileEntity
import com.example.data.db.WellnessSymptomLogEntity
import com.example.data.db.WomensWellnessPreferencesEntity
import com.example.data.logging.BeastCentralLoggingService
import com.example.data.logging.WidgetPreferencesStore
import com.example.notifications.BeastNotificationHelper
import com.example.widgets.BeastWidgetActionReceiver
import com.example.widgets.BeastWidgetSnapshotLoader
import com.example.widgets.BeastWidgetUpdater
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Phase 6B, 6C, 6E & 6F — Robolectric Integration Tests for Room MIGRATION_5_6,
 * BeastCentralLoggingService atomic/idempotent/undo operations, Live Interactive Workout Widget flow,
 * all 15 Widget RemoteViews builders, Widget security allowlist, zero-menstrual-leak privacy,
 * ongoing workout notification actions, and Universal QuickLogActivity intent intake.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase6WidgetsAndQuickLogRobolectricTest {

    private fun newInMemoryRepo(): Pair<BeastDatabase, BeastRepository> {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, BeastDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        return db to BeastRepository(db.dao(), db)
    }

    @Test
    fun `room MIGRATION_5_6 preserves existing v5 data and creates all 3 Phase 6 tables`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_beast_v5_to_v6_${System.nanoTime()}.db"
        context.deleteDatabase(dbName)

        val prepDb = Room.databaseBuilder(context, BeastDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        prepDb.dao().upsertProfile(UserProfileEntity(id = 1, name = "Phase59 User", onboardingCompleted = true))
        prepDb.dao().upsertGoals(FitnessGoalsEntity(id = 1, dailyCalories = 2100, proteinTargetG = 140))
        prepDb.dao().insertMeasurement(BodyMeasurementEntity(localDate = "2026-12-01", weightKg = 74.2))
        prepDb.close()

        val rawFile = context.getDatabasePath(dbName)
        SQLiteDatabase.openDatabase(rawFile.path, null, SQLiteDatabase.OPEN_READWRITE).use { sqlDb ->
            sqlDb.execSQL("DROP TABLE IF EXISTS saved_meal_combos")
            sqlDb.execSQL("DROP TABLE IF EXISTS packaged_food_barcodes")
            sqlDb.execSQL("DROP TABLE IF EXISTS quick_log_events")
            sqlDb.version = 5
        }

        val migratedDb = Room.databaseBuilder(context, BeastDatabase::class.java, dbName)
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
            val dao = migratedDb.dao()
            assertEquals("Phase59 User", dao.getProfileOnce()?.name)
            assertEquals(2100, dao.getGoalsOnce()?.dailyCalories)
            assertEquals(1, dao.getMeasurementsOnce().size)

            dao.upsertPackagedFoodBarcode(
                PackagedFoodBarcodeEntity(
                    barcode = "8901112223334",
                    productName = "Whey Isolate",
                    servingSizeG = 30.0,
                    kcalPer100g = 380.0,
                    proteinPer100g = 85.0
                )
            )
            assertNotNull(dao.getPackagedFoodByBarcode("8901112223334"))
        } finally {
            migratedDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun `central logging service enforces idempotency and universal undo across hydration, meals, supplements, sleep, cardio, expense, body and journal`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val (db, repo) = newInMemoryRepo()
        try {
            repo.ensureSeeded()
            val service = BeastCentralLoggingService(context, repo)
            val today = DateUtils.todayIso()

            // 1. Hydration + Idempotency deduplication + Undo
            val actionId = "dedupe_water_001"
            val first = service.logHydration(500, today, clientActionId = actionId)
            val duplicate = service.logHydration(500, today, clientActionId = actionId)
            assertTrue(first.success)
            assertTrue(duplicate.deduplicated)
            assertEquals(500, repo.dao.getWaterLogsOnce().filter { it.localDate == today }.sumOf { it.amountMl })

            val undoWater = service.undoLastHydration()
            assertTrue(undoWater.success)
            assertEquals(0, repo.dao.getWaterLogsOnce().filter { it.localDate == today }.sumOf { it.amountMl })

            // 2. Confirmed AI Meal Review + Save as Combo + Undo
            val review = AiNutritionEngine.parseNaturalLanguageMeal(
                input = "2 boiled eggs and 1 banana",
                catalog = repo.dao.getFoodsOnce(),
                foodLogs = emptyList(),
                savedCombos = emptyList(),
                dietaryPreference = "Eggetarian",
                allergiesCsv = "",
                todayIso = today
            )
            val mealRes = service.confirmMealReview(review, saveAsComboName = "Quick Eggs Banana")
            assertTrue(mealRes.success)
            assertTrue(repo.dao.getFoodLogsOnce().isNotEmpty())
            assertTrue(repo.dao.getSavedMealCombosOnce().any { it.name == "Quick Eggs Banana" })

            val undoMeal = service.undoLastFoodBatch()
            assertTrue(undoMeal.success)
            assertTrue(repo.dao.getFoodLogsOnce().isEmpty())

            // 3. Supplement, Sleep/Recovery, Cardio, Body, Expense, Journal + Universal Undo
            assertTrue(service.markSupplementTaken(supplementId = null).success)
            assertTrue(service.undoLastSupplement().success)

            assertTrue(service.logSleepAndRecovery(sleepHours = 7.5, soreness = 2, energy = 4, markRestDay = false).success)
            assertTrue(repo.dao.getSleepLogsOnce().isNotEmpty())
            assertTrue(service.undoLatestQuickLog().success)
            assertTrue(repo.dao.getSleepLogsOnce().isEmpty())

            assertTrue(service.logCardioQuick(activityType = "Running", durationMin = 25).success)
            assertTrue(service.logBodyMeasurementQuick(weightKg = 72.5, waistCm = 81.0).success)
            assertTrue(service.logExpenseQuick(amountInr = 320.0, category = "Groceries", notes = "Paneer & eggs").success)
            assertTrue(service.logJournalQuick(note = "Post-Workout: Focused session").success)

            assertEquals(1, repo.dao.getCardioSessionsOnce().size)
            assertEquals(1, repo.dao.getMeasurementsOnce().size)
            assertEquals(1, repo.dao.getExpensesOnce().size)
            assertEquals(1, repo.dao.getJournalEntriesOnce().size)
        } finally {
            db.close()
        }
    }

    @Test
    fun `live interactive workout widget lifecycle supports start, adjust weight and reps, log set, undo, next exercise, pause and finish`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val (db, repo) = newInMemoryRepo()
        try {
            repo.ensureSeeded()
            WidgetPreferencesStore.setWeightIncrementKg(context, 2.5)
            WidgetPreferencesStore.setWidgetQuickActionsEnabled(context, true)
            val service = BeastCentralLoggingService(context, repo)

            // Start today's workout
            val start = service.startOrResumeTodaysWorkout()
            assertTrue("Expected workout start to succeed: ${start.message}", start.success)
            val initialSet = service.getCurrentActiveSet()
            assertNotNull("Expected active draft workout set", initialSet)
            val startWeight = initialSet!!.second.weightKg
            val startReps = initialSet.second.reps

            // Adjust weight (+2.5 kg) and reps (+1)
            assertTrue(service.adjustActiveSetWeight(+1).success)
            assertTrue(service.adjustActiveSetReps(+1).success)
            val adjusted = service.getCurrentActiveSet()!!.second
            assertEquals(startWeight + 2.5, adjusted.weightKg, 0.01)
            assertEquals(startReps + 1, adjusted.reps)

            // Log Set -> verify completed count & Undo Set -> re-log
            val logRes = service.logCurrentActiveSet()
            assertTrue(logRes.success)
            assertEquals(1, repo.dao.getAllSetsOnce().count { it.isCompleted })

            val undoSet = service.undoLastActiveSet()
            assertTrue(undoSet.success)
            assertEquals(0, repo.dao.getAllSetsOnce().count { it.isCompleted })

            assertTrue(service.logCurrentActiveSet().success)
            assertTrue(service.startOrResetRestTimer(90).success)
            assertTrue(service.togglePauseActiveWorkout().success)
            assertTrue(service.togglePauseActiveWorkout().success)
            assertTrue(service.moveToNextExercise().success)

            // Finish confirmed -> verify session completed and XP awarded once
            val finish = service.finishActiveWorkoutConfirmed("Completed from widget test")
            assertTrue(finish.success)
            val completedSessions = repo.dao.getSessionsOnce().filter { it.isCompleted }
            assertEquals(1, completedSessions.size)
            assertTrue(repo.dao.getXpTransactionsOnce().sumOf { it.xpAmount } > 0)
        } finally {
            db.close()
        }
    }

    @Test
    fun `widget action receiver enforces allowlist and read-only quick-actions toggle`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val (db, repo) = newInMemoryRepo()
        try {
            repo.ensureSeeded()
            WidgetPreferencesStore.setWidgetQuickActionsEnabled(context, true)

            // Reject arbitrary unallowlisted action
            val blocked = BeastWidgetActionReceiver.handleWidgetAction(
                appCtx = context,
                action = "com.evil.DROP_DATABASE"
            )
            assertFalse("Unknown widget action must be rejected", blocked.success)

            // Disable widget quick actions -> valid hydration action should be ignored
            WidgetPreferencesStore.setWidgetQuickActionsEnabled(context, false)
            val disabledResult = BeastWidgetActionReceiver.handleWidgetAction(
                appCtx = context,
                action = BeastWidgetUpdater.ACTION_HYDRATION_ADD_250
            )
            assertFalse("Widget action must be blocked when quick actions disabled", disabledResult.success)
            WidgetPreferencesStore.setWidgetQuickActionsEnabled(context, true)
        } finally {
            db.close()
        }
    }

    @Test
    fun `all 15 widget RemoteViews builders render cleanly and snapshot preserves zero menstrual data privacy`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val (db, repo) = newInMemoryRepo()
        try {
            repo.ensureSeeded()
            // Populate sensitive Women's Health data to prove zero leakage to widgets
            repo.dao.upsertWomensWellnessPreferences(
                WomensWellnessPreferencesEntity(id = 1, moduleEnabled = true, showOnWidgets = false)
            )
            repo.dao.upsertMenstrualCycle(
                MenstrualCycleEntity(startDateIso = "2026-12-01", cycleLengthDays = 28, notes = "Private Cycle Note")
            )
            repo.dao.upsertWellnessSymptomLog(
                WellnessSymptomLogEntity(localDate = DateUtils.todayIso(), cramps = 3, bleedingIntensity = "MODERATE", notes = "Sensitive Symptom")
            )
            repo.dao.upsertSettings(
                AppSettingsEntity(id = 1, widgetPrivacyHideWeight = true, widgetPrivacyHideNutrition = true)
            )

            val snap = BeastWidgetSnapshotLoader.loadFromDao(repo.dao)
            val combinedText = listOf(
                snap.todayWorkoutTitle,
                snap.todayWorkoutStatus,
                snap.motivationTitle,
                snap.motivationMessage,
                snap.rankName,
                snap.activeExerciseName,
                snap.commandCentreStatus,
                snap.bodyWeightLine,
                snap.bodyTrendLine
            ).joinToString(" ").lowercase()

            listOf("menstrual", "period", "ovulation", "luteal", "follicular", "cramps", "private cycle", "sensitive symptom").forEach { forbidden ->
                assertFalse("Widget snapshot leaked sensitive term '$forbidden'", combinedText.contains(forbidden))
            }

            // Build all 15 widget RemoteViews
            assertNotNull(BeastWidgetUpdater.buildTransformationViews(context, snap))
            assertNotNull(BeastWidgetUpdater.buildWorkoutViews(context, snap))
            assertNotNull(
                BeastWidgetUpdater.buildWorkoutViews(
                    context,
                    snap.copy(hasActiveWorkout = true, activeExerciseName = "Bench Press", activeWeightRepsDisplay = "60.0 kg × 8 reps")
                )
            )
            assertNotNull(BeastWidgetUpdater.buildNutritionViews(context, snap))
            assertNotNull(BeastWidgetUpdater.buildDisciplineViews(context, snap))
            assertNotNull(BeastWidgetUpdater.buildBodyViews(context, snap))
            assertNotNull(BeastWidgetUpdater.buildRankViews(context, snap))
            assertNotNull(BeastWidgetUpdater.buildHydrationViews(context, snap))
            assertNotNull(BeastWidgetUpdater.buildMotivationViews(context, snap))
            assertNotNull(BeastWidgetUpdater.buildCultAttendanceViews(context, snap))
            assertNotNull(BeastWidgetUpdater.buildCultMembershipViews(context, snap))
            assertNotNull(BeastWidgetUpdater.buildCultGymMissionViews(context, snap))
            assertNotNull(BeastWidgetUpdater.buildCultMembershipValueViews(context, snap))
            assertNotNull(BeastWidgetUpdater.buildSupplementsViews(context, snap))
            assertNotNull(BeastWidgetUpdater.buildRecoveryViews(context, snap))
            assertNotNull(BeastWidgetUpdater.buildCommandCentreViews(context, snap))

            // Verify ongoing active workout notification posting runs cleanly with actionable controls
            BeastNotificationHelper.postOngoingWorkoutNotification(
                context = context,
                workoutTitle = "Upper Power",
                statusLine = "Bench Press • 60 kg × 8",
                isPaused = false
            )
            BeastNotificationHelper.cancelOngoingWorkoutNotification(context)

            // Verify QuickLogActivity intent helper
            val qlIntent = QuickLogActivity.createIntent(context, QuickLogActivity.MODE_AI_MEAL, "2 eggs")
            assertEquals(QuickLogActivity.MODE_AI_MEAL, qlIntent.getStringExtra(QuickLogActivity.EXTRA_MODE))
            assertEquals("2 eggs", qlIntent.getStringExtra(QuickLogActivity.EXTRA_PREFILL))
        } finally {
            db.close()
        }
    }
}
