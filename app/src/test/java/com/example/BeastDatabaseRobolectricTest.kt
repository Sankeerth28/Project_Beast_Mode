package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.BeastRepository
import com.example.data.backup.BackupExportManager
import com.example.data.db.BeastDatabase
import com.example.data.db.BodyMeasurementEntity
import com.example.data.db.ExpenseEntity
import com.example.data.db.XpTransactionEntity
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BeastDatabaseRobolectricTest {

    private lateinit var db: BeastDatabase
    private lateinit var repo: BeastRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, BeastDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = BeastRepository(db.dao(), db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `seed once populates catalogs without duplicating or overwriting user profile`() = runTest {
        repo.ensureSeeded()
        val initialExercises = repo.dao.countExercises()
        val initialFoods = repo.dao.countFoods()
        assertTrue(initialExercises >= 25)
        assertTrue(initialFoods >= 30)
        assertTrue(repo.dao.getReminderConfigsOnce().size >= 13)
        assertTrue(repo.dao.getAchievementsOnce().size >= 21)
        assertTrue(repo.dao.getRecipesOnce().size >= 2)

        // Modify profile and re-seed: user profile must be preserved
        val p = repo.dao.getProfileOnce()!!
        repo.dao.upsertProfile(p.copy(name = "Synthetic Athlete", onboardingCompleted = true))
        repo.ensureSeeded()
        assertEquals("Synthetic Athlete", repo.dao.getProfileOnce()!!.name)
        assertEquals(initialExercises, repo.dao.countExercises())
    }

    @Test
    fun `duplicate XP event keys are strictly ignored`() = runTest {
        repo.ensureSeeded()
        val tx = XpTransactionEntity(
            eventKey = "xp_workout_2026-12-05",
            localDate = "2026-12-05",
            category = "Workout",
            xpAmount = 50,
            description = "Test Workout"
        )
        repo.dao.insertXpIgnore(tx)
        repo.dao.insertXpIgnore(tx) // duplicate
        val allXp = repo.dao.getXpTransactionsOnce()
        assertEquals(1, allXp.size)
        assertEquals(50, allXp.sumOf { it.xpAmount })
    }

    @Test
    fun `workout draft finish detects PR and full JSON backup restores synthetic records cleanly`() = runTest {
        repo.ensureSeeded()

        // Start Monday Push in BEAST mode with ramp-up (2 sets max)
        val templates = repo.dao.getTemplatesForProgram("greek_god_5day")
        val monPush = templates.first { it.id == "gg_mon_push" }
        val sessionId = repo.startWorkoutSession(monPush, "BEAST", firstTwoWeeksRampUp = true)
        val sets = repo.dao.getSetsForSessionOnce(sessionId)
        assertTrue(sets.isNotEmpty())

        // Complete first set with synthetic 20kg x 10
        repo.dao.updateSet(sets.first().copy(weightKg = 20.0, reps = 10, isCompleted = true))
        val finished = repo.finishWorkoutSession(sessionId, "Clean test lift")
        assertTrue(finished != null && finished.isCompleted)
        assertEquals(1, repo.dao.getPersonalRecordsOnce().size)

        // Add synthetic measurement & expense, export JSON backup, wipe, and restore
        repo.dao.insertMeasurement(BodyMeasurementEntity(localDate = "2026-12-05", weightKg = 99.5, waistCm = 92.0))
        repo.dao.insertExpense(ExpenseEntity(localDate = "2026-12-05", item = "Eggs Tray", category = "Eggs", amountInr = 220.0))

        val backupJson = BackupExportManager.exportFullBackupJson(repo.dao)
        assertTrue(backupJson.contains("PROJECT_BEAST_MODE"))

        repo.dao.clearMeasurements()
        repo.dao.clearExpenses()
        assertEquals(0, repo.dao.getMeasurementsOnce().size)

        val restore = BackupExportManager.restoreBackupJson(repo.dao, backupJson, db)
        assertTrue(restore.success)
        assertEquals(1, repo.dao.getMeasurementsOnce().size)
        assertEquals(99.5, repo.dao.getMeasurementsOnce().first().weightKg!!, 0.01)
        assertEquals(1, repo.dao.getExpensesOnce().size)
    }

    @Test
    fun `backup validation rejects corrupted files, prevents duplicates on re-import, and exports complete ZIP`() = runTest {
        repo.ensureSeeded()
        val context = ApplicationProvider.getApplicationContext<Context>()

        // Validation guards
        assertTrue(!BackupExportManager.validateBackupJson("").isValid)
        assertTrue(!BackupExportManager.validateBackupJson("{not valid json").isValid)
        assertTrue(!BackupExportManager.validateBackupJson("""{"app":"OTHER_APP","schemaVersion":2}""").isValid)
        assertTrue(!BackupExportManager.validateBackupJson("""{"app":"PROJECT_BEAST_MODE","schemaVersion":99}""").isValid)
        assertTrue(BackupExportManager.validateBackupJson("""{"app":"PROJECT_BEAST_MODE","schemaVersion":1}""").isValid)
        assertTrue(BackupExportManager.validateBackupJson("""{"app":"PROJECT_BEAST_MODE","schemaVersion":2}""").isValid)

        // Create records & export v2 JSON
        repo.dao.insertMeasurement(BodyMeasurementEntity(localDate = "2026-12-01", weightKg = 101.2, waistCm = 95.0))
        repo.dao.insertExpense(ExpenseEntity(localDate = "2026-12-01", item = "Soya 1kg", category = "Soya", amountInr = 180.0))
        val json = BackupExportManager.exportFullBackupJson(repo.dao)

        // Restore TWICE without wiping -> must skip duplicates cleanly
        val r1 = BackupExportManager.restoreBackupJson(repo.dao, json, db)
        assertTrue(r1.success)
        assertEquals(1, repo.dao.getMeasurementsOnce().size)
        assertEquals(1, repo.dao.getExpensesOnce().size)
        assertTrue("Expected duplicate skip count > 0", r1.skippedDuplicates > 0)

        // Export complete ZIP archive to memory and inspect entries
        val baos = java.io.ByteArrayOutputStream()
        val fileCount = BackupExportManager.exportCompleteZipArchive(context, repo.dao, baos)
        assertTrue("ZIP must contain JSON + CSVs + ICS", fileCount >= 6)
        val zipEntries = mutableSetOf<String>()
        java.util.zip.ZipInputStream(java.io.ByteArrayInputStream(baos.toByteArray())).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                zipEntries.add(entry.name)
                entry = zis.nextEntry
            }
        }
        assertTrue("beast_mode_full_backup.json" in zipEntries)
        assertTrue("csv/workouts.csv" in zipEntries)
        assertTrue("csv/nutrition.csv" in zipEntries)
        assertTrue("csv/measurements.csv" in zipEntries)
        assertTrue("csv/expenses.csv" in zipEntries)
        assertTrue("schedule/beast_schedule.ics" in zipEntries)
    }

    @Test
    fun `workout replace, reorder, duplicate set, and delete leave zero orphan sets or PRs`() = runTest {
        repo.ensureSeeded()
        val monPush = repo.dao.getTemplatesForProgram("greek_god_5day").first { it.id == "gg_mon_push" }
        val sessionId = repo.startWorkoutSession(monPush, "BEAST", firstTwoWeeksRampUp = true)
        val initialSets = repo.dao.getSetsForSessionOnce(sessionId)
        val firstExId = initialSets.first().exerciseId
        val secondExId = initialSets.first { it.exerciseId != firstExId }.exerciseId

        // Duplicate a set
        repo.duplicateWorkoutSet(initialSets.first())
        val afterDup = repo.dao.getSetsForSessionOnce(sessionId)
        assertEquals(initialSets.size + 1, afterDup.size)

        // Replace first exercise with another catalog exercise
        val replacement = repo.dao.getExercisesOnce().first { it.id == "incline_machine_press" }
        repo.replaceExerciseInSession(sessionId, firstExId, replacement)
        val afterReplace = repo.dao.getSetsForSessionOnce(sessionId)
        assertTrue(afterReplace.none { it.exerciseId == firstExId })
        assertTrue(afterReplace.any { it.exerciseId == "incline_machine_press" })

        // Reorder second exercise up
        repo.reorderExerciseInSession(sessionId, secondExId, moveUp = true)
        val afterReorder = repo.dao.getSetsForSessionOnce(sessionId).sortedBy { it.exerciseOrder }
        assertEquals(secondExId, afterReorder.first().exerciseId)

        // Complete a set, finish session (creating PR), then delete session atomically -> zero orphans
        repo.dao.updateSet(afterReorder.first().copy(weightKg = 50.0, reps = 10, isCompleted = true))
        repo.finishWorkoutSession(sessionId, "To be deleted")
        assertTrue(repo.dao.getPersonalRecordsOnce().isNotEmpty())

        repo.deleteCompletedSession(sessionId)
        assertEquals(0, repo.dao.getSetsForSessionOnce(sessionId).size)
        assertEquals(0, repo.dao.getPersonalRecordsOnce().size)
    }

    @Test
    fun `room food log retains historical macros when food catalog is later edited`() = runTest {
        repo.ensureSeeded()
        val soya = repo.dao.getFoodsOnce().first { it.id == "dry_soya_chunks" }
        repo.logFoodItem(soya, "Dinner", 50.0, entryIsRaw = true, localDate = "2026-12-05")
        val loggedBefore = repo.dao.getFoodLogsOnce().first()
        assertEquals(26.0, loggedBefore.proteinG, 0.5)

        // Edit food item protein in catalog
        repo.dao.upsertFood(soya.copy(proteinPer100g = 40.0, pricePerKgInr = 250.0))
        val loggedAfter = repo.dao.getFoodLogsOnce().first()
        assertEquals(26.0, loggedAfter.proteinG, 0.5)

        // Log a seeded recipe
        val recipe = repo.dao.getRecipesOnce().first()
        repo.logRecipe(recipe, servingsConsumed = 1.0, mealCategory = "Lunch", localDate = "2026-12-05")
        assertEquals(2, repo.dao.getFoodLogsOnce().size)
    }

    @Test
    fun `backup v3 preserves vision board, journal, comeback events, and 2_0 settings with duplicate protection`() = runTest {
        repo.ensureSeeded()
        val settings = repo.dao.getSettingsOnce()!!
        repo.dao.upsertSettings(
            settings.copy(
                selectedThemeId = "spartan_gold",
                motivationStyle = "Stoic",
                biometricLockEnabled = true,
                widgetPrivacyHideWeight = true
            )
        )
        repo.dao.upsertVisionBoardItem(
            com.example.data.db.VisionBoardItemEntity(
                itemType = "LETTER",
                title = "Letter to Day 90 Me",
                body = "Stay consistent even on busy weeks.",
                targetUnlockDay = 90
            )
        )
        repo.dao.upsertJournalEntry(
            com.example.data.db.JournalEntryEntity(
                localDate = "2026-12-05",
                wentWell = "Hit protein and morning push session.",
                challengedMe = "Late evening work call.",
                learned = "Prepping eggs at night saves 20 minutes.",
                improveTomorrow = "Lights out by 10:15 PM."
            )
        )
        repo.dao.upsertComebackEvent(
            com.example.data.db.ComebackEventEntity(
                triggeredDate = "2026-12-05",
                missedDays = 4,
                chosenMode = "SURVIVAL",
                xpAwarded = 50
            )
        )

        val v3Json = BackupExportManager.exportFullBackupJson(repo.dao)
        assertTrue(BackupExportManager.validateBackupJson(v3Json).isValid)
        assertTrue(v3Json.contains("spartan_gold"))
        assertTrue(v3Json.contains("Letter to Day 90 Me"))

        // Clear v3 tables and restore
        repo.dao.clearVisionBoardItems()
        repo.dao.clearJournalEntries()
        repo.dao.clearComebackEvents()
        assertEquals(0, repo.dao.getVisionBoardItemsOnce().size)
        assertEquals(0, repo.dao.getJournalEntriesOnce().size)

        val restore = BackupExportManager.restoreBackupJson(repo.dao, v3Json, db)
        assertTrue(restore.success)
        assertEquals(1, repo.dao.getVisionBoardItemsOnce().size)
        assertEquals(1, repo.dao.getJournalEntriesOnce().size)
        assertEquals(1, repo.dao.getComebackEventsOnce().size)
        assertEquals("spartan_gold", repo.dao.getSettingsOnce()!!.selectedThemeId)
        assertEquals("Stoic", repo.dao.getSettingsOnce()!!.motivationStyle)

        // Second restore skips duplicates cleanly
        val secondRestore = BackupExportManager.restoreBackupJson(repo.dao, v3Json, db)
        assertTrue(secondRestore.success)
        assertEquals(1, repo.dao.getVisionBoardItemsOnce().size)
        assertEquals(1, repo.dao.getJournalEntriesOnce().size)
    }

    @Test
    fun `widget snapshot loader reflects real room data and respects widget privacy toggles`() = runTest {
        repo.ensureSeeded()
        val today = com.example.core.DateUtils.todayIso()
        repo.dao.insertMeasurement(BodyMeasurementEntity(localDate = today, weightKg = 88.4, waistCm = 86.0))
        repo.dao.insertWaterLog(com.example.data.db.WaterLogEntity(localDate = today, amountMl = 750))
        val egg = repo.dao.getFoodsOnce().first { it.id == "large_egg" }
        repo.logFoodItem(egg, "Breakfast", 3.0, entryIsRaw = false, localDate = today)

        val publicSnap = com.example.widgets.BeastWidgetSnapshotLoader.loadFromDao(repo.dao)
        assertTrue(publicSnap.bodyWeightLine.contains("88.4"))
        assertEquals(750, publicSnap.waterMl)
        assertTrue(!publicSnap.kcalLine.contains("Privacy"))

        // Enable widget privacy toggles
        val s = repo.dao.getSettingsOnce()!!
        repo.dao.upsertSettings(s.copy(widgetPrivacyHideWeight = true, widgetPrivacyHideNutrition = true))
        val privateSnap = com.example.widgets.BeastWidgetSnapshotLoader.loadFromDao(repo.dao)
        assertTrue(privateSnap.bodyWeightLine.contains("Hidden"))
        assertTrue(privateSnap.kcalLine.contains("hidden", ignoreCase = true))
        assertTrue(privateSnap.proteinLine.contains("hidden", ignoreCase = true))
    }

    @Test
    fun `cult command centre backup v4, duplicate-safe attendance XP guard, widgets privacy, and launcher fallback`() = runTest {
        repo.ensureSeeded()
        val context = ApplicationProvider.getApplicationContext<Context>()
        val today = com.example.core.DateUtils.todayIso()

        // 1. Seeded gym bag defaults + 33+ achievements (original 21 + 12 new Cult gym achievements)
        assertTrue("Default gym bag items must be seeded", repo.dao.getGymBagItemsOnce().size >= 5)
        assertTrue("Gym achievements must be seeded", repo.dao.getAchievementsOnce().any { it.key == "ach_first_gym_visit" })
        assertTrue("Cult renewal reminder must be seeded", repo.dao.getReminderConfigsOnce().any { it.key == "cult_renewal" })

        // 2. Save Cult membership, equipment profile, class plan, and trainer feedback
        repo.dao.upsertCultMembership(
            com.example.data.db.CultMembershipEntity(
                membershipType = "Cultpass Elite",
                activationDate = "2026-01-01",
                expiryDate = "2026-12-31",
                purchasePriceInr = 15000.0,
                plannedWeeklyVisits = 5,
                preferredGymName = "Cult Koramangala"
            )
        )
        repo.dao.upsertGymEquipmentProfile(
            com.example.data.db.GymEquipmentProfileEntity(
                gymName = "Cult Koramangala",
                isPreferred = true,
                equipmentCsv = "dumbbells,barbells,cable_machines"
            )
        )
        repo.dao.upsertCultClassPlan(
            com.example.data.db.CultClassPlanEntity(
                localDate = today,
                startTime = "07:00",
                activityType = "Yoga",
                className = "Morning Mobility Flow",
                gymLocation = "Cult Koramangala"
            )
        )
        repo.dao.upsertTrainerFeedback(
            com.example.data.db.TrainerFeedbackEntity(
                localDate = today,
                trainerName = "Coach Vikram",
                exerciseId = "incline_db_press",
                exerciseName = "Incline Dumbbell Press",
                feedbackSummary = "Keep elbows at 45 degrees and pause at chest."
            )
        )

        // 3. Duplicate-safe attendance logging & no double XP when workout XP already exists
        repo.dao.insertXpIgnore(
            XpTransactionEntity(
                eventKey = "xp_workout_$today",
                localDate = today,
                category = "Workout",
                xpAmount = 50,
                description = "Existing Workout XP"
            )
        )
        val (firstSaved, _) = repo.saveGymAttendanceSafely(
            com.example.data.db.GymAttendanceEntity(
                localDate = today,
                checkInTime = "06:15",
                durationMin = 55,
                gymLocation = "Cult Koramangala"
            )
        )
        assertTrue(firstSaved)
        // Must NOT award duplicate daily workout/visit XP on same date (achievement XP is separate)
        val dailySessionXp = repo.dao.getXpTransactionsOnce().filter {
            it.eventKey == "xp_workout_$today" || it.eventKey == "xp_gym_visit_$today"
        }
        assertEquals(1, dailySessionXp.size)
        assertEquals(50, dailySessionXp.sumOf { it.xpAmount })
        assertTrue(repo.dao.getAchievementsOnce().first { it.key == "ach_first_gym_visit" }.isUnlocked)

        // Overlapping duplicate within 45 min is rejected cleanly
        val (dupSaved, _) = repo.saveGymAttendanceSafely(
            com.example.data.db.GymAttendanceEntity(
                localDate = today,
                checkInTime = "06:30",
                durationMin = 50,
                gymLocation = "Cult Koramangala"
            )
        )
        assertTrue(!dupSaved)
        assertEquals(1, repo.dao.getGymAttendanceOnce().size)

        // 4. Cult Widget Snapshot & Privacy Toggle for Membership Value
        val publicSnap = com.example.widgets.BeastWidgetSnapshotLoader.loadFromDao(repo.dao)
        assertEquals(1, publicSnap.cultTotalVisits)
        assertTrue(publicSnap.cultCostPerVisitLine.contains("₹"))

        val s = repo.dao.getSettingsOnce()!!
        repo.dao.upsertSettings(s.copy(widgetPrivacyHideCultValue = true))
        val privateSnap = com.example.widgets.BeastWidgetSnapshotLoader.loadFromDao(repo.dao)
        assertTrue(privateSnap.cultCostPerVisitLine.contains("Hidden", ignoreCase = true))

        // 5. Cult.fit official package check & graceful fallback when not installed in Robolectric
        assertTrue(!com.example.cult.CultIntegrationsHelper.isCultAppInstalled(context))

        // 6. Backup Schema v4 round-trip & ZIP archive includes Cult CSV/ICS files
        val v4Json = BackupExportManager.exportFullBackupJson(repo.dao)
        assertTrue(BackupExportManager.validateBackupJson(v4Json).isValid)
        assertTrue(v4Json.contains("Cult Koramangala"))
        assertTrue(v4Json.contains("Coach Vikram"))

        repo.dao.clearGymAttendance()
        repo.dao.clearCultClassPlans()
        repo.dao.clearTrainerFeedback()
        assertEquals(0, repo.dao.getGymAttendanceOnce().size)

        val restored = BackupExportManager.restoreBackupJson(repo.dao, v4Json, db)
        assertTrue(restored.success)
        assertEquals(1, repo.dao.getGymAttendanceOnce().size)
        assertEquals(1, repo.dao.getCultClassPlansOnce().size)
        assertEquals(1, repo.dao.getTrainerFeedbackOnce().size)

        // Re-importing skips duplicates cleanly
        val secondRestore = BackupExportManager.restoreBackupJson(repo.dao, v4Json, db)
        assertTrue(secondRestore.success)
        assertEquals(1, repo.dao.getGymAttendanceOnce().size)
        assertEquals(1, repo.dao.getCultClassPlansOnce().size)

        val baos = java.io.ByteArrayOutputStream()
        BackupExportManager.exportCompleteZipArchive(context, repo.dao, baos)
        val zipEntries = mutableSetOf<String>()
        java.util.zip.ZipInputStream(java.io.ByteArrayInputStream(baos.toByteArray())).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                zipEntries.add(entry.name)
                entry = zis.nextEntry
            }
        }
        assertTrue("csv/gym_attendance.csv" in zipEntries)
        assertTrue("csv/cult_classes.csv" in zipEntries)
        assertTrue("csv/trainer_feedback.csv" in zipEntries)
        assertTrue("schedule/cult_planned_classes.ics" in zipEntries)
    }

    @Test
    fun `room MIGRATION_3_4 executes cleanly on SQLite v3 schema without losing existing settings`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_migration_3_4_${System.currentTimeMillis()}.db"
        val helper = object : android.database.sqlite.SQLiteOpenHelper(context, dbName, null, 3) {
            override fun onCreate(db: android.database.sqlite.SQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS app_settings (
                        id INTEGER NOT NULL PRIMARY KEY,
                        darkTheme INTEGER NOT NULL DEFAULT 1,
                        selectedThemeId TEXT NOT NULL DEFAULT 'obsidian_lime'
                    )
                    """.trimIndent()
                )
                db.execSQL("INSERT INTO app_settings (id, darkTheme, selectedThemeId) VALUES (1, 1, 'spartan_gold')")
            }
            override fun onUpgrade(db: android.database.sqlite.SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        val writable = helper.writableDatabase
        // Run MIGRATION_3_4 directly via SupportSQLiteDatabase wrapper
        val supportDb = androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory()
            .create(
                androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
                    .name(dbName)
                    .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(4) {
                        override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) = Unit
                        override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                            BeastDatabase.MIGRATION_3_4.migrate(db)
                        }
                    })
                    .build()
            ).writableDatabase

        // Verify pre-existing v3 row preserved & new v4 columns + tables exist
        supportDb.query("SELECT selectedThemeId, cultLocationReminderEnabled, widgetPrivacyHideCultValue FROM app_settings WHERE id = 1").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("spartan_gold", c.getString(0))
            assertEquals(0, c.getInt(1)) // OFF by default
            assertEquals(0, c.getInt(2))
        }
        listOf(
            "cult_memberships",
            "gym_attendance",
            "cult_class_plans",
            "gym_equipment_profiles",
            "gym_bag_items",
            "trainer_feedback"
        ).forEach { table ->
            supportDb.query("SELECT name FROM sqlite_master WHERE type='table' AND name='$table'").use { c ->
                assertTrue("Expected v4 table $table to exist after MIGRATION_3_4", c.moveToFirst())
            }
        }
        supportDb.close()
        writable.close()
        context.deleteDatabase(dbName)
    }
}
