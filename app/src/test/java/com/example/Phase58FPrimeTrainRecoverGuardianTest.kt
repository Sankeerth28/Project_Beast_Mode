package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.core.BeastGuardianSafetyEngine
import com.example.core.BeastGuardianSafetyEngine.BodyMapRegion
import com.example.core.BeastGuardianSafetyEngine.BodyRegionVisualState
import com.example.core.BeastGuardianSafetyEngine.GuardianDecisionState
import com.example.core.BeastGuardianSafetyEngine.SafetyRedFlag
import com.example.core.DateUtils
import com.example.core.PrepRecoveryCatalog
import com.example.core.PrimeWarmupEngine
import com.example.core.ResetCooldownAndRecoveryEngine
import com.example.data.BeastRepository
import com.example.data.backup.BackupExportManager
import com.example.data.db.*
import com.example.data.logging.BeastCentralLoggingService
import com.example.data.logging.WidgetPreferencesStore
import com.example.ui.three_d.Exercise3DAssetCache
import com.example.ui.three_d.Exercise3DAssetManifest
import com.example.ui.three_d.StageCoverageStatus
import com.example.widgets.BeastWidgetActionReceiver
import com.example.widgets.BeastWidgetSnapshotLoader
import com.example.widgets.BeastWidgetUpdater
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Phase 5.8F — PRIME, TRAIN, RECOVER & BEAST GUARDIAN Complete Acceptance Suite.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase58FPrimeTrainRecoverGuardianTest {

    private fun resolveProjectFile(relativeFromRepoRoot: String): File {
        val candidates = listOf(
            File(relativeFromRepoRoot),
            File("../$relativeFromRepoRoot"),
            File(relativeFromRepoRoot.removePrefix("app/"))
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("Expected project file at $relativeFromRepoRoot")
    }

    private fun buildInMemoryDb(): BeastDatabase {
        val context = ApplicationProvider.getApplicationContext<Context>()
        return Room.inMemoryDatabaseBuilder(context, BeastDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @Test
    fun beastGuardian_redFlagsImmediatelyBlockTrainingAndSuppressAutoCooldown() {
        val exercises = BeastSeedData.exercises()
        val pushSample = exercises.filter { it.id in setOf("barbell_bench_press", "overhead_barbell_press") }

        val eval = BeastGuardianSafetyEngine.evaluateReadinessAndSafety(
            input = BeastGuardianSafetyEngine.ReadinessInput(
                localDate = "2026-12-14",
                energyRating = 3,
                sorenessRating = 2,
                fatigueRating = 2,
                reportedRedFlags = listOf(SafetyRedFlag.CHEST_PAIN_OR_PRESSURE)
            ),
            plannedExercises = pushSample,
            allExercises = exercises
        )

        assertEquals(GuardianDecisionState.EMERGENCY_GUIDANCE, eval.decisionState)
        assertFalse("Emergency red flag MUST NOT allow proceeding with training", eval.allowProceedWithTraining)
        assertFalse("Emergency red flag MUST NOT allow auto cooldown stretching", eval.allowAutoCooldownStretch)
        assertTrue("Stopping for safety MUST protect streak", eval.streakProtected)
        assertNotNull(eval.urgentActionNotice)
        assertTrue(eval.disclaimer.contains("not a medical diagnosis", ignoreCase = true))

        // Verify RESET cooldown strictly suppresses stretches on safety stop
        val cooldown = ResetCooldownAndRecoveryEngine.generateCooldownPlan(
            completedSets = emptyList(),
            exercisesById = exercises.associateBy { it.id },
            stoppedForSafety = true,
            guardianDecision = eval.decisionState
        )
        assertFalse(cooldown.autoTriggerAllowed)
        assertTrue(cooldown.steps.isEmpty())
        assertNotNull(cooldown.suppressionReason)
    }

    @Test
    fun interactiveBodyMap_has15RegionsZeroClearedStateAndConservativeKneeFiltering() {
        assertEquals(15, BodyMapRegion.entries.size)
        val exercises = BeastSeedData.exercises()
        val kneeReport = BodyDiscomfortReportEntity(
            localDate = "2026-12-14",
            bodyRegion = BodyMapRegion.KNEES.key,
            side = "LEFT",
            reportKind = "PAIN",
            severity = 4,
            onset = "SUDDEN",
            notes = "Sharp anterior knee pinch on descent",
            isActive = true
        )

        val legAndCardio = exercises.filter {
            it.id in setOf("barbell_back_squat", "walking_lunge", "incline_treadmill_walk", "rowing_ergometer_intervals")
        }
        val eval = BeastGuardianSafetyEngine.evaluateReadinessAndSafety(
            input = BeastGuardianSafetyEngine.ReadinessInput(
                localDate = "2026-12-14",
                activeDiscomfortReports = listOf(kneeReport)
            ),
            plannedExercises = legAndCardio,
            allExercises = exercises
        )

        // Unreported regions MUST be UNKNOWN_UNREPORTED (never "cleared")
        assertEquals(BodyRegionVisualState.REPORTED_PAIN, eval.regionStates[BodyMapRegion.KNEES])
        assertEquals(BodyRegionVisualState.UNKNOWN_UNREPORTED, eval.regionStates[BodyMapRegion.SHOULDERS])
        assertTrue(BodyRegionVisualState.UNKNOWN_UNREPORTED.label.contains("Not Cleared", ignoreCase = true))

        // Conservative knee flagging catches squats, lunges, incline treadmill AND rowing ergometer
        assertTrue("barbell_back_squat" in eval.flaggedExerciseIds)
        assertTrue("walking_lunge" in eval.flaggedExerciseIds)
        assertTrue("incline_treadmill_walk" in eval.flaggedExerciseIds)
        assertTrue("rowing_ergometer_intervals" in eval.flaggedExerciseIds)

        // Privacy sanitization for widgets NEVER exposes body region or notes
        val sanitized = BeastGuardianSafetyEngine.sanitizeForWidgetOrNotification(eval.decisionState)
        assertFalse(sanitized.contains("knee", ignoreCase = true))
        assertFalse(sanitized.contains("pinch", ignoreCase = true))
    }

    @Test
    fun primeWarmupEngine_isStrictlyGenderNeutralAndAdaptsAcrossSplitsEquipmentAndRestrictions() {
        val exercises = BeastSeedData.exercises()
        val pushExercises = exercises.filter { it.id in setOf("barbell_bench_press", "incline_db_press", "triceps_rope_pushdown") }
        val legExercises = exercises.filter { it.id in setOf("barbell_back_squat", "romanian_deadlift", "standing_calf_raise") }

        val maleProfile = UserPersonalizationProfileEntity(
            genderIdentity = "MALE",
            characterAppearanceStyle = "GOD_ASCENSION",
            trainingLocation = "GYM",
            availableEquipmentCsv = "GYM_FULL"
        )
        val femaleProfile = maleProfile.copy(
            genderIdentity = "FEMALE",
            characterAppearanceStyle = "GODDESS_ASCENSION"
        )
        val neutralProfile = maleProfile.copy(
            genderIdentity = "NON_BINARY",
            characterAppearanceStyle = "NEUTRAL_WARRIOR"
        )

        val malePlan = PrimeWarmupEngine.generateWarmupPlan(pushExercises, "Monday — Push", 45, maleProfile)
        val femalePlan = PrimeWarmupEngine.generateWarmupPlan(pushExercises, "Monday — Push", 45, femaleProfile)
        val neutralPlan = PrimeWarmupEngine.generateWarmupPlan(pushExercises, "Monday — Push", 45, neutralProfile)

        assertEquals(malePlan.steps.map { it.movement.id }, femalePlan.steps.map { it.movement.id })
        assertEquals(malePlan.steps.map { it.movement.id }, neutralPlan.steps.map { it.movement.id })
        assertEquals(PrimeWarmupEngine.WorkoutSplitPattern.PUSH, malePlan.splitPattern)

        // Home bodyweight plan excludes band exercises cleanly
        val homeBodyweightProfile = maleProfile.copy(trainingLocation = "HOME", availableEquipmentCsv = "BODYWEIGHT")
        val homePlan = PrimeWarmupEngine.generateWarmupPlan(pushExercises, "Home Push", 25, homeBodyweightProfile)
        assertTrue(homePlan.steps.none { it.movement.requiredEquipment == "BANDS" })
        assertTrue(homePlan.estimatedMinutes in 5..10)

        // Leg split with clinician shoulder/knee restriction filters knee-loading warmups
        val kneeRestriction = BodyDiscomfortReportEntity(
            localDate = "2026-12-14",
            bodyRegion = BodyMapRegion.KNEES.key,
            reportKind = "CLINICIAN_RESTRICTION",
            isClinicianRestriction = true,
            isActive = true
        )
        val legPlanSafe = PrimeWarmupEngine.generateWarmupPlan(legExercises, "Legs", 45, maleProfile, listOf(kneeRestriction))
        assertTrue(legPlanSafe.excludedForSafetyCount > 0)
        assertTrue(legPlanSafe.steps.none { BodyMapRegion.KNEES in it.movement.loadedRegions })
    }

    @Test
    fun rampUpSets_areStrictlyTaggedWarmupAndExcludedFromPrVolumeAndOverload() {
        val bench = BeastSeedData.exercises().first { it.id == "barbell_bench_press" }
        val plan = PrimeWarmupEngine.generateRampUpSets(
            exercise = bench,
            plannedWorkingWeightKg = 80.0,
            experienceLevel = "INTERMEDIATE"
        )
        assertTrue("Heavy compound lift should produce multiple progressive ramp-up sets", plan.sets.size >= 3)
        assertTrue("All ramp-up loads must remain below working load", plan.sets.all { (it.loadKg ?: 0.0) < 80.0 })

        val warmupEntities = PrimeWarmupEngine.toWarmupSetEntities(1L, bench, 0, plan).map { it.copy(isCompleted = true) }
        assertTrue(warmupEntities.all { it.isWarmup })

        val workingSet = WorkoutSetEntity(
            sessionId = 1L,
            exerciseId = bench.id,
            exerciseName = bench.name,
            primaryMuscle = bench.primaryMuscle,
            loadType = bench.loadType,
            exerciseOrder = 0,
            setNumber = 1,
            isWarmup = false,
            weightKg = 80.0,
            reps = 8,
            rir = 2,
            isCompleted = true
        )

        val (workingCount, workingReps, workingVol) = PrimeWarmupEngine.computeWorkingOnlyStats(warmupEntities + workingSet)
        assertEquals(1, workingCount)
        assertEquals(8, workingReps)
        assertEquals(640.0, workingVol, 0.01)
        assertEquals(1, BeastGuardianSafetyEngine.countWorkingSetsOnly(warmupEntities + workingSet))
    }

    @Test
    fun resetCooldownAndHeuristicRecovery_matchCompletedMusclesAndMaintainScientificHonesty() {
        val exercisesById = BeastSeedData.exercises().associateBy { it.id }
        val completedChestSet = WorkoutSetEntity(
            sessionId = 1L,
            exerciseId = "barbell_bench_press",
            exerciseName = "Barbell Bench Press",
            primaryMuscle = "Chest",
            loadType = "BARBELL",
            exerciseOrder = 0,
            setNumber = 1,
            isWarmup = false,
            weightKg = 70.0,
            reps = 8,
            isCompleted = true
        )
        val cooldown = ResetCooldownAndRecoveryEngine.generateCooldownPlan(
            completedSets = listOf(completedChestSet),
            exercisesById = exercisesById,
            holdSeconds = 25
        )
        assertTrue(cooldown.autoTriggerAllowed)
        assertTrue("Chest" in cooldown.trainedMuscles)
        assertTrue(cooldown.steps.any { it.movement.id == "stretch_doorway_chest" })
        // Verify zero pseudoscientific claims
        val combinedText = (cooldown.honestGuidanceNote + " " + ResetCooldownAndRecoveryEngine.RECOVERY_HEURISTIC_DISCLAIMER).lowercase()
        assertFalse(combinedText.contains("flush toxins"))
        assertFalse(combinedText.contains("eliminates lactic acid"))
        assertFalse(combinedText.contains("guarantees zero soreness"))

        // Verify Active Recovery & Heuristic Muscle Recovery
        val restPlan = ResetCooldownAndRecoveryEngine.generateActiveRecoveryPlan(completeRestDay = true)
        assertTrue(restPlan.isCompleteRestDayOption)
        assertTrue(restPlan.streakProtectedMessage.contains("protected", ignoreCase = true))

        val summary = ResetCooldownAndRecoveryEngine.evaluateMuscleRecovery(
            recent72hSets = listOf(completedChestSet),
            latestSleep = SleepLogEntity(localDate = "2026-12-14", bedTime = "22:30", wakeTime = "06:00", durationHours = 7.5, qualityRating = 4),
            latestRecovery = null,
            activeDiscomfortReports = emptyList()
        )
        assertTrue(summary.muscleEstimates.all { it.isHeuristicEstimate })
        assertTrue(summary.disclaimer.contains("heuristic", ignoreCase = true))
    }

    @Test
    fun roomV7AntiXpFarmingUndoSafetyGuardBackupV7AndWidgetPrivacy_workEndToEnd() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = buildInMemoryDb()
        try {
            val repo = BeastRepository(db.dao(), db)
            repo.ensureSeeded()
            assertEquals(38, db.dao().getAchievementsOnce().size)

            val today = DateUtils.todayIso()
            // 1. Anti-XP-farming daily caps: 1st PRIME = +15 XP, 2nd PRIME same day = 0 XP
            val xp1 = repo.recordLifecyclePhaseCompletion(null, "PRIME", "COMPLETED", 360, "Push Warmup", "warmup_arm_circles", today)
            val xp2 = repo.recordLifecyclePhaseCompletion(null, "PRIME", "COMPLETED", 360, "Push Warmup", "warmup_arm_circles", today)
            val xpSkip = repo.recordLifecyclePhaseCompletion(null, "RESET", "SKIPPED", 0, "Skipped", "", today)
            assertEquals(15, xp1)
            assertEquals(0, xp2)
            assertEquals(0, xpSkip)

            // Achievement ach_preparation_protocol unlocked on first PRIME
            assertTrue(db.dao().getAchievementsOnce().first { it.key == "ach_preparation_protocol" }.isUnlocked)

            // 2. Safety stop cannot be undone via Universal Undo guard & protects streak
            val logger = BeastCentralLoggingService(context, repo)
            val stopRes = logger.recordSafetyStop(sessionId = null, reason = "Acute shoulder discomfort", dateIso = today)
            assertTrue(stopRes.success)
            assertFalse("Safety stop must mark undoAvailable=false", stopRes.undoAvailable)
            val undoBlocked = logger.undoLatestQuickLog()
            assertFalse("Universal Undo MUST refuse reversing a safety stop", undoBlocked.success)
            assertTrue(db.dao().getRecoveryLogsOnce().first { it.localDate == today }.isPlannedOrMedicalRest)
            repo.evaluateAndUnlockPhase58FAchievements(today)
            assertTrue(db.dao().getAchievementsOnce().first { it.key == "ach_smart_training" }.isUnlocked)

            // 3. Discomfort report stays private — NEVER leaked into BeastWidgetSnapshot
            repo.saveBodyDiscomfortReport(
                BodyDiscomfortReportEntity(
                    localDate = today,
                    bodyRegion = BodyMapRegion.LOWER_BACK.key,
                    reportKind = "PAIN",
                    severity = 4,
                    notes = "CONFIDENTIAL_LUMBAR_FLARE_SECRET",
                    isActive = true
                )
            )
            val snapshot = BeastWidgetSnapshotLoader.loadFromDao(
                dao = db.dao(),
                activeLifecyclePhase = "PRIME",
                preferredLifecycleExerciseId = "warmup_arm_circles"
            )
            assertEquals("PRIME", snapshot.activeLifecyclePhase)
            assertNotNull("Train Command Widget must resolve lightweight static thumbnail", snapshot.activeExerciseThumbResId)
            val snapshotDump = snapshot.toString()
            assertFalse("Private discomfort notes must NEVER appear in widget snapshot", snapshotDump.contains("CONFIDENTIAL_LUMBAR_FLARE_SECRET"))
            assertFalse("Private region name must NEVER appear in widget snapshot", snapshotDump.contains("LOWER_BACK"))

            // 4. Backup v9 round-trip preserves Room v7-v9 Guardian & Phase 6.3 tables cleanly
            assertEquals(9, BackupExportManager.BACKUP_SCHEMA_VERSION)
            val exported = BackupExportManager.exportFullBackupJson(db.dao(), includeSensitiveWomensHealth = true)
            val root = JSONObject(exported)
            assertEquals(9, root.getInt("schemaVersion"))
            assertTrue(root.getJSONArray("bodyDiscomfortReports").length() >= 1)
            assertTrue(root.getJSONArray("workoutLifecycleLogs").length() >= 3)

            // Verify Train Command Widget safety-stop broadcast is whitelisted
            assertTrue(BeastWidgetUpdater.ACTION_WORKOUT_SAFETY_STOP in BeastWidgetUpdater.ALLOWED_ACTIONS)
        } finally {
            db.close()
        }
    }

    @Test
    fun roomMigration6To7_preservesAllExistingDataAndAddsThreeGuardianTables() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_beast_mig_6_to_7.db"
        context.deleteDatabase(dbName)

        // Create a minimal v6 database file with a real v6 user record
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        val sqlite = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        sqlite.execSQL("CREATE TABLE IF NOT EXISTS user_profile (id INTEGER PRIMARY KEY NOT NULL, name TEXT NOT NULL, age INTEGER NOT NULL, heightCm REAL NOT NULL, startingWeightKg REAL NOT NULL, targetWeightKg REAL NOT NULL, startingBodyFatPct REAL NOT NULL, targetBodyFatPct REAL NOT NULL, startingWaistCm REAL NOT NULL, targetWaistCm REAL NOT NULL, targetMuscleGainKg REAL NOT NULL, transformationStartDate TEXT NOT NULL, goalStatement TEXT NOT NULL)")
        sqlite.execSQL("INSERT INTO user_profile VALUES (1, 'Alex', 28, 175.0, 80.0, 72.0, 22.0, 14.0, 90.0, 80.0, 3.0, '2026-01-01', 'Strong')")
        sqlite.version = 6
        sqlite.close()

        // Apply MIGRATION_6_7 directly via FrameworkSQLiteOpenHelper
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(7) {
                    override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {}
                    override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                        BeastDatabase.MIGRATION_6_7.migrate(db)
                    }
                })
                .build()
        )
        try {
            val migrated = helper.writableDatabase
            val tables = mutableSetOf<String>()
            migrated.query("SELECT name FROM sqlite_master WHERE type='table'").use { c ->
                while (c.moveToNext()) tables.add(c.getString(0))
            }
            assertTrue("body_discomfort_reports" in tables)
            assertTrue("workout_readiness_checkins" in tables)
            assertTrue("workout_lifecycle_logs" in tables)
            migrated.query("SELECT name FROM user_profile WHERE id=1").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Alex", c.getString(0))
            }
        } finally {
            helper.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun stageF4Deduplicated27PrepRecoveryModels_passOfflineLoadAnd123TotalParity() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        Exercise3DAssetCache.clear()

        assertEquals(96, PrepRecoveryCatalog.ORIGINAL_96_COUNT)
        assertEquals(12, PrepRecoveryCatalog.REUSED_FROM_ORIGINAL_96_COUNT)
        assertEquals(27, PrepRecoveryCatalog.NEW_STAGE_F_MOVEMENT_COUNT)
        assertEquals(123, PrepRecoveryCatalog.EXPANDED_DEDUPLICATED_TOTAL_COUNT)

        assertEquals(27, Exercise3DAssetManifest.STAGE_F_ADDED_COUNT)
        assertEquals(123, Exercise3DAssetManifest.EXPANDED_TOTAL_ANIMATED_COUNT)
        assertEquals(123, Exercise3DAssetManifest.allExpandedAssets().size)

        val stageFSpecs = Exercise3DAssetManifest.allExpandedAssets().filter { it.stageStatus == StageCoverageStatus.COMPLETED_STAGE_F_PREP_RECOVERY }
        assertEquals(27, stageFSpecs.size)

        var stageFBytes = 0L
        for (spec in stageFSpecs) {
            val loaded = Exercise3DAssetCache.loadAssetBytes(context, spec.assetPath).getOrThrow()
            assertEquals(spec.fileSizeBytes, loaded.size)
            stageFBytes += loaded.size

            val header = ByteBuffer.wrap(loaded, 0, 20).order(ByteOrder.LITTLE_ENDIAN)
            assertEquals(0x46546C67, header.int)
            assertEquals(2, header.int)

            assertNotNull("Missing Stage F thumbnail resource for ${spec.exerciseId}", Exercise3DAssetManifest.thumbnailResIdFor(spec.exerciseId))
            val png = resolveProjectFile("app/src/main/res/drawable-nodpi/${spec.thumbnailDrawableName}.png").readBytes()
            val ihdr = ByteBuffer.wrap(png, 16, 8).order(ByteOrder.BIG_ENDIAN)
            assertEquals(240, ihdr.int)
            assertEquals(150, ihdr.int)
        }
        assertEquals(4_316_476L, stageFBytes)
        assertEquals(21_812_096L, Exercise3DAssetManifest.totalExpandedBundledGlbBytes())
    }
}
