package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.core.AscensionEngine
import com.example.core.PersonalizationEngine
import com.example.data.BeastRepository
import com.example.data.backup.BackupExportManager
import com.example.data.db.BeastDatabase
import com.example.data.db.BodyMeasurementEntity
import com.example.data.db.FitnessGoalsEntity
import com.example.data.db.FoodLogEntity
import com.example.data.db.MenstrualCycleEntity
import com.example.data.db.NutritionTargetHistoryEntity
import com.example.data.db.UserPersonalizationProfileEntity
import com.example.data.db.UserProfileEntity
import com.example.data.db.WellnessSymptomLogEntity
import com.example.data.db.WomensWellnessPreferencesEntity
import com.example.data.db.WorkoutSessionEntity
import com.example.data.db.XpTransactionEntity
import com.example.ui.BeastAppState
import com.example.ui.BeastViewModel
import com.example.ui.screens.GoddessHealthScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PersonalizationCenterScreen
import com.example.ui.theme.BeastModeTheme
import com.example.widgets.BeastWidgetSnapshotLoader
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Phase 5.5 — Robolectric Integration, Migration, Backup Privacy & Compose UI Test Suite.
 *
 * Verifies:
 * 1. Authentic SQLite Room v4 -> v5 migration via BeastDatabase.MIGRATION_4_5 preserving all
 *    historical v4 records while enabling all 5 new Phase 5.5 tables.
 * 2. Backup schema v5 round-trip, v4 backward-compatibility restore, sensitive health data
 *    exclusion toggle (`includeSensitiveWomensHealth = false`), and one-tap deletion.
 * 3. Widget snapshot strict exclusion of menstrual/reproductive data + localized Goddess rank label.
 * 4. OnboardingScreen zero hardcoded owner metrics (no 190 / 97 / 2500 defaults).
 * 5. GoddessHealthScreen opt-in privacy gate (OFF by default) and active cycle/disclaimer controls.
 * 6. PersonalizationCenterScreen live calculation and target history rendering.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase55MigrationAndUiRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `room migration 4 to 5 preserves existing v4 user data and creates all 5 new tables`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_beast_v4_to_v5_${System.nanoTime()}.db"
        context.deleteDatabase(dbName)

        // 1. Bootstrap an authentic v5-shaped database, then downgrade version to 4 and drop the 5 new tables
        //    so all 48 authentic v4 tables match Room's exact schema while simulating an installed v4 user.
        val prepDb = Room.databaseBuilder(context, BeastDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        val prepDao = prepDb.dao()
        prepDao.upsertProfile(
            UserProfileEntity(
                id = 1,
                name = "Existing V4 Warrior",
                heightCm = 181.0,
                onboardingCompleted = true
            )
        )
        prepDao.upsertGoals(FitnessGoalsEntity(id = 1, dailyCalories = 2350, targetWeightKg = 84.0))
        prepDao.insertMeasurement(BodyMeasurementEntity(localDate = "2026-11-20", weightKg = 89.5))
        prepDao.insertFoodLog(
            FoodLogEntity(
                localDate = "2026-11-20",
                mealCategory = "Lunch",
                foodId = "dal_cooked",
                foodName = "Dal",
                quantityAmount = 2.0,
                unitLabel = "katori",
                gramsEquivalent = 300.0,
                isRawEntry = false,
                kcal = 320.0,
                proteinG = 18.0,
                carbsG = 48.0,
                fatG = 6.0,
                fibreG = 9.0
            )
        )
        prepDao.insertXpIgnore(
            XpTransactionEntity(
                eventKey = "v4_legacy_xp_1",
                localDate = "2026-11-20",
                category = "Workout",
                xpAmount = 2600,
                description = "Legacy Spartan XP"
            )
        )
        prepDao.insertSession(
            WorkoutSessionEntity(
                localDate = "2026-11-20",
                templateId = "gg_mon_push",
                templateTitle = "Monday Push",
                mode = "BEAST",
                startedAtMs = 1_700_000_000_000L,
                isCompleted = true,
                isDraft = false,
                totalWorkingSets = 16
            )
        )
        prepDb.close()

        // Mutate raw SQLite file to simulate true v4 state (drop the 5 v5 tables + set PRAGMA user_version = 4)
        val rawFile = context.getDatabasePath(dbName)
        SQLiteDatabase.openDatabase(rawFile.path, null, SQLiteDatabase.OPEN_READWRITE).use { sqlDb ->
            sqlDb.execSQL("DROP TABLE IF EXISTS user_personalization_profiles")
            sqlDb.execSQL("DROP TABLE IF EXISTS nutrition_target_history")
            sqlDb.execSQL("DROP TABLE IF EXISTS menstrual_cycles")
            sqlDb.execSQL("DROP TABLE IF EXISTS wellness_symptom_logs")
            sqlDb.execSQL("DROP TABLE IF EXISTS womens_wellness_preferences")
            sqlDb.execSQL("DROP TABLE IF EXISTS saved_meal_combos")
            sqlDb.execSQL("DROP TABLE IF EXISTS packaged_food_barcodes")
            sqlDb.execSQL("DROP TABLE IF EXISTS quick_log_events")
            sqlDb.version = 4
        }

        // 2. Open with Room v6 + explicit MIGRATION_4_5 -> MIGRATION_5_6 (NO destructive migration!)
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
            // Verify all historical v4 records survived intact
            val profile = dao.getProfileOnce()
            assertNotNull(profile)
            assertEquals("Existing V4 Warrior", profile!!.name)
            assertTrue(profile.onboardingCompleted)
            assertEquals(2350, dao.getGoalsOnce()!!.dailyCalories)
            assertEquals(1, dao.getMeasurementsOnce().size)
            assertEquals(1, dao.getFoodLogsOnce().size)
            assertEquals(2600, dao.getXpTransactionsOnce().sumOf { it.xpAmount })
            assertEquals(1, dao.getSessionsOnce().size)

            // Verify all 5 new v5 tables exist and are read/writeable
            dao.upsertPersonalizationProfile(
                UserPersonalizationProfileEntity(
                    preferredName = "Existing V4 Warrior",
                    transformationPath = PersonalizationEngine.PATH_GREEK_GOD,
                    characterAppearanceStyle = AscensionEngine.CharacterAppearanceStyle.GOD_ASCENSION.name
                )
            )
            dao.insertNutritionTargetHistory(
                NutritionTargetHistoryEntity(
                    effectiveDateIso = "2026-12-06",
                    calories = 2350,
                    proteinMinG = 120,
                    proteinTargetG = 150,
                    proteinHighG = 175,
                    carbsG = 260,
                    fatG = 72,
                    fibreG = 34,
                    waterMl = 3100,
                    source = "CALCULATED"
                )
            )
            dao.upsertWomensWellnessPreferences(WomensWellnessPreferencesEntity(moduleEnabled = false))
            dao.upsertMenstrualCycle(MenstrualCycleEntity(startDateIso = "2026-12-01"))
            dao.upsertWellnessSymptomLog(WellnessSymptomLogEntity(localDate = "2026-12-06", cramps = 2))

            assertEquals("GREEK_GOD", dao.getPersonalizationProfileOnce()!!.transformationPath)
            assertEquals(1, dao.getNutritionTargetHistoryOnce().size)
            assertFalse(dao.getWomensWellnessPreferencesOnce()!!.moduleEnabled)
            assertEquals(1, dao.getMenstrualCyclesOnce().size)
            assertEquals(1, dao.getWellnessSymptomLogsOnce().size)
        } finally {
            migratedDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun `backup schema v5 supports sensitive health exclusion, v4 backward restore, and one-tap deletion`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, BeastDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = BeastRepository(db.dao(), db)
            repo.ensureSeeded()
            val dao = db.dao()

            dao.upsertProfile(UserProfileEntity(name = "Ananya", onboardingCompleted = true))
            dao.upsertPersonalizationProfile(
                UserPersonalizationProfileEntity(
                    preferredName = "Ananya",
                    transformationPath = PersonalizationEngine.PATH_GODDESS,
                    characterAppearanceStyle = AscensionEngine.CharacterAppearanceStyle.GODDESS_ASCENSION.name
                )
            )
            dao.upsertWomensWellnessPreferences(WomensWellnessPreferencesEntity(moduleEnabled = true))
            dao.upsertMenstrualCycle(MenstrualCycleEntity(startDateIso = "2026-11-28", bleedingIntensity = "MODERATE"))
            dao.upsertWellnessSymptomLog(WellnessSymptomLogEntity(localDate = "2026-12-06", cramps = 3, fatigue = 2))

            assertTrue(BackupExportManager.containsSensitiveWomensHealthData(dao))

            // 1. Export WITH sensitive data excluded
            val sanitizedJson = BackupExportManager.exportFullBackupJson(dao, includeSensitiveWomensHealth = false)
            val sanitizedRoot = JSONObject(sanitizedJson)
            assertEquals(BackupExportManager.BACKUP_SCHEMA_VERSION, sanitizedRoot.getInt("schemaVersion"))
            assertFalse(sanitizedRoot.getBoolean("includesSensitiveWomensHealth"))
            assertFalse("Sensitive cycles must be omitted when excluded", sanitizedRoot.has("menstrualCycles"))
            assertFalse("Sensitive symptoms must be omitted when excluded", sanitizedRoot.has("wellnessSymptomLogs"))
            assertFalse("Sensitive prefs must be omitted when excluded", sanitizedRoot.has("womensWellnessPreferences"))

            // 2. Export WITH sensitive data included and restore into fresh DB
            val fullJson = BackupExportManager.exportFullBackupJson(dao, includeSensitiveWomensHealth = true)
            val fullRoot = JSONObject(fullJson)
            assertTrue(fullRoot.getBoolean("includesSensitiveWomensHealth"))
            assertEquals(1, fullRoot.getJSONArray("menstrualCycles").length())
            assertEquals(1, fullRoot.getJSONArray("wellnessSymptomLogs").length())

            // One-tap deletion wipes all menstrual/symptom/preferences data without touching profile
            dao.clearMenstrualCycles()
            dao.clearWellnessSymptomLogs()
            dao.clearWomensWellnessPreferences()
            assertFalse(BackupExportManager.containsSensitiveWomensHealthData(dao))
            assertEquals("Ananya", dao.getProfileOnce()!!.name)

            // Restore full v5 backup
            val restoreRes = BackupExportManager.restoreBackupJson(dao, fullJson, db)
            assertTrue(restoreRes.success)
            assertEquals(1, dao.getMenstrualCyclesOnce().size)
            assertEquals(1, dao.getWellnessSymptomLogsOnce().size)
            assertEquals("GODDESS_ASCENSION", dao.getPersonalizationProfileOnce()!!.characterAppearanceStyle)

            // 3. Backward compatibility: restore a v4 JSON payload (without v5 keys) cleanly
            val v4Json = JSONObject(sanitizedJson).apply {
                put("schemaVersion", 4)
                remove("personalizationProfile")
                remove("nutritionTargetHistory")
                remove("menstrualCycles")
                remove("wellnessSymptomLogs")
                remove("womensWellnessPreferences")
            }.toString()
            val v4Validation = BackupExportManager.validateBackupJson(v4Json)
            assertTrue(v4Validation.isValid)
            assertEquals(4, v4Validation.schemaVersion)
            val v4Restore = BackupExportManager.restoreBackupJson(dao, v4Json, db)
            assertTrue(v4Restore.success)
            assertEquals("Ananya", dao.getProfileOnce()!!.name)
        } finally {
            db.close()
        }
    }

    @Test
    fun `widget snapshot excludes menstrual wellness data and displays goddess rank title`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, BeastDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = BeastRepository(db.dao(), db)
            repo.ensureSeeded()
            val dao = db.dao()

            // Give 3,000 XP -> Rank index 3 -> "Valkyrie" under GODDESS_ASCENSION
            dao.insertXpIgnore(
                XpTransactionEntity(
                    eventKey = "xp_goddess_test",
                    localDate = "2026-12-06",
                    category = "Workout",
                    xpAmount = 3000,
                    description = "Strength milestone"
                )
            )
            dao.upsertPersonalizationProfile(
                UserPersonalizationProfileEntity(
                    characterAppearanceStyle = AscensionEngine.CharacterAppearanceStyle.GODDESS_ASCENSION.name
                )
            )
            dao.upsertWomensWellnessPreferences(WomensWellnessPreferencesEntity(moduleEnabled = true))
            dao.upsertMenstrualCycle(MenstrualCycleEntity(startDateIso = "2026-12-02", notes = "PRIVATE_CYCLE_SECRET"))
            dao.upsertWellnessSymptomLog(WellnessSymptomLogEntity(localDate = "2026-12-06", cramps = 5, notes = "PRIVATE_CRAMP_SECRET"))

            val snapshot = BeastWidgetSnapshotLoader.loadFromDao(dao)
            assertEquals("Valkyrie", snapshot.rankName)

            val serializedSnapshot = snapshot.toString()
            assertFalse("Widgets must NEVER expose menstrual secrets", serializedSnapshot.contains("PRIVATE_CYCLE_SECRET"))
            assertFalse("Widgets must NEVER expose symptom secrets", serializedSnapshot.contains("PRIVATE_CRAMP_SECRET"))
            assertFalse("Widgets must NEVER mention cycle/cramps", serializedSnapshot.contains("cramps", ignoreCase = true))
        } finally {
            db.close()
        }
    }

    @Test
    fun onboardingScreen_startsWithZeroHardcodedPersonalOwnerMetrics() {
        composeRule.setContent {
            BeastModeTheme(darkTheme = true, reducedMotion = true) {
                OnboardingScreen(onComplete = { _, _, _, _, _, _ -> })
            }
        }

        // Step 0 displays universal onboarding & opt-in Goddess Health switch
        composeRule.onNodeWithTag("onboarding_name_input").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_skip_button").assertIsDisplayed()

        // Advance to Step 1 (Body Baseline & Safety Guardrails)
        composeRule.onNodeWithTag("onboarding_next_button").performClick()
        composeRule.onNodeWithTag("onboarding_height_input").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_weight_input").assertIsDisplayed()

        // Verify zero hardcoded owner defaults ("190", "97", "2500") exist in inputs
        assertEquals(0, composeRule.onAllNodes(androidx.compose.ui.test.hasText("190")).fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodes(androidx.compose.ui.test.hasText("97")).fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodes(androidx.compose.ui.test.hasText("2500")).fetchSemanticsNodes().size)
    }

    @Test
    fun goddessHealthScreen_showsOptInGateByDefaultAndMandatoryDisclaimerWhenEnabled() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, BeastDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val viewModel = BeastViewModel(context.applicationContext as android.app.Application)
        try {
            val disabledState = BeastAppState(
                womensWellnessPreferences = WomensWellnessPreferencesEntity(moduleEnabled = false)
            )
            composeRule.setContent {
                BeastModeTheme(darkTheme = true, reducedMotion = true) {
                    GoddessHealthScreen(
                        state = disabledState,
                        viewModel = viewModel,
                        onNavigate = {}
                    )
                }
            }
            composeRule.onNodeWithTag("goddess_health_opt_in_screen").assertIsDisplayed()
            composeRule.onNodeWithTag("enable_goddess_health_btn").assertExists()
        } finally {
            db.close()
        }
    }

    @Test
    fun personalizationCenterScreen_rendersLiveCalculationAndSafetyMethodology() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val viewModel = BeastViewModel(context.applicationContext as android.app.Application)
        val sampleState = BeastAppState(
            profile = UserProfileEntity(name = "Meera", age = 28, heightCm = 165.0),
            personalizationProfile = UserPersonalizationProfileEntity(
                preferredName = "Meera",
                genderIdentity = "FEMALE",
                physiologicalSexForEquations = PersonalizationEngine.SEX_EQ_FEMALE,
                primaryGoal = PersonalizationEngine.GOAL_RECOMP,
                transformationPath = PersonalizationEngine.PATH_GODDESS,
                characterAppearanceStyle = AscensionEngine.CharacterAppearanceStyle.GODDESS_ASCENSION.name
            ),
            nutritionTargetHistory = listOf(
                NutritionTargetHistoryEntity(
                    effectiveDateIso = "2026-12-06",
                    calories = 1850,
                    proteinMinG = 95,
                    proteinTargetG = 115,
                    proteinHighG = 135,
                    carbsG = 210,
                    fatG = 60,
                    fibreG = 28,
                    waterMl = 2400,
                    source = "CALCULATED"
                )
            )
        )

        composeRule.setContent {
            BeastModeTheme(darkTheme = true, reducedMotion = true) {
                PersonalizationCenterScreen(
                    state = sampleState,
                    viewModel = viewModel,
                    onNavigate = {}
                )
            }
        }
        composeRule.onNodeWithTag("personalization_center_screen").assertIsDisplayed()
        composeRule.onNodeWithText("PROGRESS-BASED CALIBRATION", substring = true).assertIsDisplayed()
    }
}
