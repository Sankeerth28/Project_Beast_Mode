package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.AscensionEngine
import com.example.core.PersonalizationEngine
import com.example.data.BeastRepository
import com.example.data.backup.BackupExportManager
import com.example.data.backup.EncryptedBackupCrypto
import com.example.data.db.BeastDatabase
import com.example.data.db.BodyMeasurementEntity
import com.example.data.db.FitnessGoalsEntity
import com.example.data.db.MenstrualCycleEntity
import com.example.data.db.UserPersonalizationProfileEntity
import com.example.data.db.UserProfileEntity
import com.example.data.db.WellnessSymptomLogEntity
import com.example.data.db.WomensWellnessPreferencesEntity
import com.example.data.db.WorkoutSessionEntity
import com.example.ui.BeastAppState
import com.example.ui.BeastViewModel
import com.example.ui.screens.GoddessHealthScreen
import com.example.ui.screens.PersonalizationCenterScreen
import com.example.ui.theme.BeastModeTheme
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Phase 5.6 — Robolectric Friends Beta Security, Fresh-Install Neutrality,
 * Atomic Encrypted Backup Restore, Manual Target Preservation & UI Test Suite.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase56SecurityAndUiRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `fresh install database contains zero residual owner metrics and seeds all 96 exercises`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, BeastDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = BeastRepository(db.dao(), db)
            repo.ensureSeeded()
            val dao = db.dao()

            // Verify all 96 universal exercises are seeded cleanly
            val exercises = dao.getExercisesOnce()
            assertEquals(96, exercises.size)

            // Verify zero owner personal metrics in fresh profile & goals
            val profile = dao.getProfileOnce()
            assertNotNull(profile)
            assertEquals("Unspecified", profile!!.sex)
            assertFalse(profile.onboardingCompleted)

            val goals = dao.getGoalsOnce()
            assertNotNull(goals)
            assertTrue("Target weight must not default to owner 97.0 kg", goals!!.targetWeightKg == 0.0)
            assertEquals("Milestone CSV must not default to owner weights", "", goals.milestoneWeightsCsv)
            assertTrue("Daily calories must not default to owner 2500 kcal", goals.dailyCalories != 2500)
            assertTrue("Protein min must not default to owner 110g", goals.proteinMinG != 110)

            // Verify action plans and roadmap milestones contain zero owner-specific calorie/weight strings
            val actionTasksText = dao.getActionPlanTasksOnce().joinToString(" ") { it.toString() }
            assertFalse("Action plans must not leak owner 2500 kcal", actionTasksText.contains("2500"))
            assertFalse("Action plans must not leak owner 140–150g protein", actionTasksText.contains("140–150"))
            assertFalse("Action plans must not leak owner 110–150g protein", actionTasksText.contains("110–150"))

            val roadmapText = dao.getRoadmapMilestonesOnce().joinToString(" ") { it.toString() }
            assertFalse("Roadmap must not leak owner 97.0 kg target", roadmapText.contains("97.0"))
            assertFalse("Roadmap must not leak owner 110.0 kg milestone", roadmapText.contains("110.0"))

            // Verify clean fresh-user state (zero user records, AI off, Women's Health off)
            assertEquals(0, dao.getXpTransactionsOnce().size)
            assertEquals(0, dao.getSessionsOnce().size)
            assertEquals(0, dao.getMeasurementsOnce().size)
            assertEquals(0, dao.getProgressPhotosOnce().size)
            assertFalse(dao.getSettingsOnce()!!.aiCoachEnabled)
            assertNull(dao.getWomensWellnessPreferencesOnce())
        } finally {
            db.close()
        }
    }

    @Test
    fun `ordinary backup export excludes sensitive womens health data by default unless explicitly opted in`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, BeastDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = BeastRepository(db.dao(), db)
            repo.ensureSeeded()
            val dao = db.dao()

            dao.upsertWomensWellnessPreferences(WomensWellnessPreferencesEntity(moduleEnabled = true))
            dao.upsertMenstrualCycle(MenstrualCycleEntity(startDateIso = "2026-12-01", notes = "CONFIDENTIAL_CYCLE"))
            dao.upsertWellnessSymptomLog(WellnessSymptomLogEntity(localDate = "2026-12-06", cramps = 4, notes = "CONFIDENTIAL_SYMPTOM"))

            // Default call (no explicit includeSensitiveWomensHealth argument) MUST exclude sensitive data
            val defaultExport = BackupExportManager.exportFullBackupJson(dao)
            val defaultRoot = JSONObject(defaultExport)
            assertFalse(defaultRoot.getBoolean("includesSensitiveWomensHealth"))
            assertFalse(defaultRoot.has("menstrualCycles"))
            assertFalse(defaultRoot.has("wellnessSymptomLogs"))
            assertFalse(defaultRoot.has("womensWellnessPreferences"))
            assertFalse(defaultExport.contains("CONFIDENTIAL_CYCLE"))
            assertFalse(defaultExport.contains("CONFIDENTIAL_SYMPTOM"))

            // Explicit opt-in includes sensitive health records
            val optInExport = BackupExportManager.exportFullBackupJson(dao, includeSensitiveWomensHealth = true)
            val optInRoot = JSONObject(optInExport)
            assertTrue(optInRoot.getBoolean("includesSensitiveWomensHealth"))
            assertEquals(1, optInRoot.getJSONArray("menstrualCycles").length())
            assertEquals(1, optInRoot.getJSONArray("wellnessSymptomLogs").length())
        } finally {
            db.close()
        }
    }

    @Test
    fun `encrypted backup round-trips full database atomically and leaves existing DB intact on wrong password or tampering`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, BeastDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = BeastRepository(db.dao(), db)
            repo.ensureSeeded()
            val dao = db.dao()

            dao.upsertProfile(UserProfileEntity(name = "Priya", age = 27, heightCm = 164.0, onboardingCompleted = true))
            dao.upsertPersonalizationProfile(
                UserPersonalizationProfileEntity(
                    preferredName = "Priya",
                    transformationPath = PersonalizationEngine.PATH_GODDESS,
                    characterAppearanceStyle = AscensionEngine.CharacterAppearanceStyle.GODDESS_ASCENSION.name,
                    usesManualMacroOverrides = true
                )
            )
            dao.upsertGoals(FitnessGoalsEntity(dailyCalories = 1850, proteinTargetG = 125))
            dao.insertMeasurement(BodyMeasurementEntity(localDate = "2026-12-06", weightKg = 61.5))
            dao.insertSession(
                WorkoutSessionEntity(
                    localDate = "2026-12-06",
                    templateId = "goddess_lower",
                    templateTitle = "Lower & Glutes",
                    mode = "BEAST",
                    startedAtMs = 1_765_000_000_000L,
                    isCompleted = true,
                    isDraft = false,
                    totalWorkingSets = 14
                )
            )
            dao.upsertWomensWellnessPreferences(WomensWellnessPreferencesEntity(moduleEnabled = true))
            dao.upsertMenstrualCycle(MenstrualCycleEntity(startDateIso = "2026-12-01", bleedingIntensity = "MODERATE"))

            val pw = "MyGoddessVault#2026"
            val encResult = BackupExportManager.exportEncryptedBackup(
                dao = dao,
                password = pw.toCharArray(),
                includeSensitiveWomensHealth = true
            )
            assertTrue(encResult is EncryptedBackupCrypto.EncryptResult.Success)
            val encryptedEnvelope = (encResult as EncryptedBackupCrypto.EncryptResult.Success).envelopeJson
            assertTrue(EncryptedBackupCrypto.isEncryptedBackupPayload(encryptedEnvelope))
            assertFalse("Encrypted file must not leak plaintext user name", encryptedEnvelope.contains("Priya"))

            // Overwrite DB with sentinel profile so we can prove failed restores leave DB 100% untouched
            dao.upsertProfile(UserProfileEntity(name = "Sentinel Existing User", onboardingCompleted = true))
            dao.clearMenstrualCycles()
            dao.clearWorkoutSessions()

            // 1. Wrong password must fail without mutating existing DB
            val wrongRes = BackupExportManager.restoreEncryptedBackupAtomic(
                dao = dao,
                encryptedEnvelope = encryptedEnvelope,
                password = "WrongPassword#2026".toCharArray(),
                db = db
            )
            assertFalse(wrongRes.success)
            assertEquals("Sentinel Existing User", dao.getProfileOnce()!!.name)

            // 2. Tampered envelope must fail without mutating existing DB
            val tampered = encryptedEnvelope.replace("\"iterations\": 210000", "\"iterations\": 210001")
            val tamperedRes = BackupExportManager.restoreEncryptedBackupAtomic(
                dao = dao,
                encryptedEnvelope = tampered,
                password = pw.toCharArray(),
                db = db
            )
            assertFalse(tamperedRes.success)
            assertEquals("Sentinel Existing User", dao.getProfileOnce()!!.name)

            // 3. Correct password restores everything atomically
            val okRes = BackupExportManager.restoreEncryptedBackupAtomic(
                dao = dao,
                encryptedEnvelope = encryptedEnvelope,
                password = pw.toCharArray(),
                db = db
            )
            assertTrue(okRes.success)
            assertEquals("Priya", dao.getProfileOnce()!!.name)
            assertEquals(1850, dao.getGoalsOnce()!!.dailyCalories)
            assertEquals(1, dao.getSessionsOnce().size)
            assertEquals(1, dao.getMenstrualCyclesOnce().size)
            assertTrue(dao.getPersonalizationProfileOnce()!!.usesManualMacroOverrides)
        } finally {
            db.close()
        }
    }

    @Test
    fun `historical cycle and symptom edits update existing records in place without duplicating rows`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, BeastDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.dao()
            dao.upsertMenstrualCycle(MenstrualCycleEntity(startDateIso = "2026-11-28", bleedingIntensity = "LIGHT", notes = "Initial"))
            val savedCycle = dao.getMenstrualCyclesOnce().single()

            // Edit same record ID in place
            dao.upsertMenstrualCycle(
                savedCycle.copy(
                    endDateIso = "2026-12-03",
                    bleedingIntensity = "MODERATE",
                    notes = "Updated dates"
                )
            )
            val allCycles = dao.getMenstrualCyclesOnce()
            assertEquals(1, allCycles.size)
            assertEquals("2026-12-03", allCycles.single().endDateIso)
            assertEquals("MODERATE", allCycles.single().bleedingIntensity)
            assertEquals("Updated dates", allCycles.single().notes)

            // Same for symptom log
            dao.upsertWellnessSymptomLog(WellnessSymptomLogEntity(localDate = "2026-12-06", cramps = 2, energyLevel = 4, notes = "Morning"))
            val savedSymptom = dao.getWellnessSymptomLogsOnce().single()
            dao.upsertWellnessSymptomLog(savedSymptom.copy(cramps = 4, energyLevel = 2, notes = "Afternoon update"))
            val allSymptoms = dao.getWellnessSymptomLogsOnce()
            assertEquals(1, allSymptoms.size)
            assertEquals(4, allSymptoms.single().cramps)
            assertEquals("Afternoon update", allSymptoms.single().notes)
        } finally {
            db.close()
        }
    }

    @Test
    fun `encrypted backup crypto uses unique random salt and IV per export and rejects wrong password or ciphertext and AAD tampering`() {
        val sampleJson = """{"schemaVersion":5,"profile":{"name":"Beta Friend"},"workouts":[{"id":1,"sets":12}]}"""
        val password = "StrongBetaPassword!2026"

        val enc1 = EncryptedBackupCrypto.encryptJsonPayload(sampleJson, password.toCharArray(), iterations = 100_000)
        val enc2 = EncryptedBackupCrypto.encryptJsonPayload(sampleJson, password.toCharArray(), iterations = 100_000)
        assertTrue(enc1 is EncryptedBackupCrypto.EncryptResult.Success)
        assertTrue(enc2 is EncryptedBackupCrypto.EncryptResult.Success)

        val env1 = (enc1 as EncryptedBackupCrypto.EncryptResult.Success).envelopeJson
        val env2 = (enc2 as EncryptedBackupCrypto.EncryptResult.Success).envelopeJson
        assertTrue(EncryptedBackupCrypto.isEncryptedBackupPayload(env1))
        assertFalse(EncryptedBackupCrypto.isEncryptedBackupPayload(sampleJson))

        val obj1 = JSONObject(env1)
        val obj2 = JSONObject(env2)
        assertNotEquals("Salt must be unique per export", obj1.getString("saltB64"), obj2.getString("saltB64"))
        assertNotEquals("IV must be unique per export", obj1.getString("ivB64"), obj2.getString("ivB64"))
        assertFalse("Ciphertext must not expose plaintext", env1.contains("Beta Friend"))

        val decOk = EncryptedBackupCrypto.decryptJsonPayload(env1, password.toCharArray())
        assertTrue(decOk is EncryptedBackupCrypto.DecryptResult.Success)
        assertEquals(sampleJson, (decOk as EncryptedBackupCrypto.DecryptResult.Success).plaintextJson)

        val decWrong = EncryptedBackupCrypto.decryptJsonPayload(env1, "WrongPassword!2026".toCharArray())
        assertTrue(decWrong is EncryptedBackupCrypto.DecryptResult.WrongPasswordOrCorrupted)

        val ctBytes = EncryptedBackupCrypto.base64Decode(obj1.getString("ciphertextB64"))
        ctBytes[0] = (ctBytes[0].toInt() xor 0xFF).toByte()
        val tamperedCt = JSONObject(env1).apply {
            put("ciphertextB64", EncryptedBackupCrypto.base64Encode(ctBytes))
        }.toString()
        assertTrue(EncryptedBackupCrypto.decryptJsonPayload(tamperedCt, password.toCharArray()) is EncryptedBackupCrypto.DecryptResult.WrongPasswordOrCorrupted)

        val tamperedHeader = JSONObject(env1).apply { put("iterations", 100_001) }.toString()
        assertTrue(EncryptedBackupCrypto.decryptJsonPayload(tamperedHeader, password.toCharArray()) is EncryptedBackupCrypto.DecryptResult.WrongPasswordOrCorrupted)
    }

    @Test
    fun goddessHealthScreen_rendersConcerningSymptomAlertAndEditControls() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val viewModel = BeastViewModel(context.applicationContext as android.app.Application)
        val activeState = BeastAppState(
            womensWellnessPreferences = WomensWellnessPreferencesEntity(moduleEnabled = true),
            menstrualCycles = listOf(
                MenstrualCycleEntity(id = 10L, startDateIso = "2026-11-26", endDateIso = "2026-12-05", bleedingIntensity = "HEAVY")
            ),
            wellnessSymptomLogs = listOf(
                WellnessSymptomLogEntity(id = 20L, localDate = "2026-12-06", cramps = 5, fatigue = 4, bleedingIntensity = "HEAVY", notes = "Feeling dizzy")
            )
        )

        composeRule.setContent {
            BeastModeTheme(darkTheme = true, reducedMotion = true) {
                GoddessHealthScreen(
                    state = activeState,
                    viewModel = viewModel,
                    onNavigate = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("goddess_health_active_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("goddess_health_active_screen").performScrollToNode(hasTestTag("concerning_symptom_alert_headline"))
        composeRule.onNodeWithTag("concerning_symptom_alert_headline").assertExists()
        composeRule.onNodeWithTag("goddess_health_active_screen").performScrollToNode(hasTestTag("edit_cycle_btn_10"))
        composeRule.onNodeWithTag("edit_cycle_btn_10").assertExists()
        composeRule.onNodeWithTag("goddess_health_active_screen").performScrollToNode(hasTestTag("edit_symptom_btn_20"))
        composeRule.onNodeWithTag("edit_symptom_btn_20").assertExists()
    }

    @Test
    fun personalizationCenterScreen_rendersManualTargetProtectionSwitchAndUncertaintyRange() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val viewModel = BeastViewModel(context.applicationContext as android.app.Application)
        val state = BeastAppState(
            profile = UserProfileEntity(name = "Alex", age = 28, heightCm = 174.0),
            personalizationProfile = UserPersonalizationProfileEntity(
                preferredName = "Alex",
                physiologicalSexForEquations = PersonalizationEngine.SEX_EQ_UNSPECIFIED,
                primaryGoal = PersonalizationEngine.GOAL_RECOMP,
                usesManualMacroOverrides = true
            )
        )

        composeRule.setContent {
            BeastModeTheme(darkTheme = true, reducedMotion = true) {
                PersonalizationCenterScreen(
                    state = state,
                    viewModel = viewModel,
                    onNavigate = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("personalization_center_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("personalization_center_screen")
            .performScrollToNode(hasTestTag("personalization_uncertainty_note"))
        composeRule.onNodeWithTag("personalization_uncertainty_note").assertExists()
        composeRule.onNodeWithTag("personalization_center_screen")
            .performScrollToNode(hasTestTag("preserve_manual_targets_switch"))
        composeRule.onNodeWithTag("preserve_manual_targets_switch").assertExists()
    }
}
