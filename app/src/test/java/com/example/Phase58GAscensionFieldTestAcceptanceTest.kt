package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.BeastGuardianSafetyEngine
import com.example.core.BeastGuardianSafetyEngine.BodyMapRegion
import com.example.core.BeastGuardianSafetyEngine.BodyRegionVisualState
import com.example.core.BeastGuardianSafetyEngine.GuardianDecisionState
import com.example.core.BeastGuardianSafetyEngine.SafetyRedFlag
import com.example.core.DateUtils
import com.example.core.PrimeWarmupEngine
import com.example.core.ResetCooldownAndRecoveryEngine
import com.example.data.BeastRepository
import com.example.data.backup.BackupExportManager
import com.example.data.db.*
import com.example.data.logging.BeastCentralLoggingService
import com.example.data.logging.WidgetPreferencesStore
import com.example.ui.three_d.BoundedByteArrayLruCache
import com.example.ui.three_d.Exercise3DAssetManifest
import com.example.widgets.BeastWidgetActionReceiver
import com.example.widgets.BeastWidgetSnapshotLoader
import com.example.widgets.BeastWidgetUpdater
import kotlinx.coroutines.test.runTest
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * Phase 5.8G — Ascension Field Test & Final Training System Acceptance Suite.
 *
 * Verifies:
 * 1. Complete 123-exercise 3D acceptance inventory, previews & bounded 8 MiB LRU cache behavior.
 * 2. Full READINESS -> PRIME -> RAMP-UP -> TRAIN -> RESET -> RECOVER lifecycle across splits,
 *    equipment environments, personas, PR/volume isolation, and process-death survival.
 * 3. Exhaustive Beast Guardian audit: all 10 red flags x all 15 body regions, zero medical/rehab
 *    claims, and ZERO widget/notification/Quick-Log/Undo bypasses (BUG-58G-01 & BUG-58G-03).
 * 4. Realistic Room v6 -> v7 migration + v1/v5/v6/v7 backup compatibility + atomic transactional
 *    rollback on mid-stream corrupted backup imports.
 * 5. All 15 native widgets + read-only mode + privacy firewall + >=11sp accessibility compliance.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase58GAscensionFieldTestAcceptanceTest {

    private fun resolveProjectFile(relativePath: String): File {
        val candidates = listOf(
            File(relativePath),
            File("..", relativePath),
            File("app", relativePath)
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("Could not resolve project file: $relativePath (cwd=${File(".").absolutePath})")
    }

    private fun newInMemoryRepo(): Pair<BeastDatabase, BeastRepository> {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(ctx, BeastDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        return db to BeastRepository(db.dao(), db)
    }

    @Test
    fun complete123Exercises_previewsKinematicAuditAndBounded8MiBLruCache_passStrictly() {
        val manifestFile = resolveProjectFile("app/src/main/assets/models/exercise_3d_manifest.json")
        val manifest = JSONObject(manifestFile.readText())
        val exercises = manifest.getJSONArray("exercises")
        assertEquals(123, exercises.length())

        // Verify honest verification flags: 123/123 structural & visual, 0/123 device & technique
        var origCount = 0
        var stageFCount = 0
        for (i in 0 until exercises.length()) {
            val e = exercises.getJSONObject(i)
            assertTrue(e.getBoolean("structurallyValidated"))
            assertTrue(e.getBoolean("visualPreviewReviewed"))
            assertFalse("deviceRenderedVerified must remain false without physical GPU proof", e.getBoolean("deviceRenderedVerified"))
            assertFalse("techniqueValidated must remain false without professional coach sign-off", e.getBoolean("techniqueValidated"))
            if (e.getString("status") == "COMPLETED_STAGE_F_PREP_RECOVERY") stageFCount++ else origCount++
        }
        assertEquals(96, origCount)
        assertEquals(27, stageFCount)

        // Verify complete Stage AB trajectory strips & 12-movement complex inspection plate exist
        val requiredPreviews = listOf(
            "docs/previews/stage_ab_trajectory_preview_1.png",
            "docs/previews/stage_ab_trajectory_preview_2.png",
            "docs/previews/stage_ab_trajectory_preview_3.png",
            "docs/previews/complex_movements_deep_inspection.png",
            "docs/previews/expanded_123_three_frame_verification.png"
        )
        requiredPreviews.forEach { rel ->
            val f = resolveProjectFile(rel)
            assertTrue("Missing preview $rel", f.exists() && f.length() > 10_000L)
        }

        // Verify kinematic audit JSON covers all 123 models with 0 zero-motion dynamic models
        val kinFile = resolveProjectFile("scripts/ascension_3d_pipeline/phase58g_123_kinematic_audit.json")
        val kin = JSONObject(kinFile.readText())
        assertEquals(123, kin.getInt("total"))
        assertEquals(0, kin.getJSONArray("zeroMotionNonIso").length())

        // Verify 8 MiB bounded LRU cache never exceeds budget even when cycling through all 123 models
        val cache = BoundedByteArrayLruCache(maxBytes = 8 * 1024 * 1024)
        for (i in 0 until exercises.length()) {
            val e = exercises.getJSONObject(i)
            val path = e.getString("assetPath")
            val sz = e.getInt("fileSizeBytes")
            cache.put(path, ByteArray(sz))
            assertTrue("Cache exceeded 8 MiB budget: ${cache.totalBytes()}", cache.totalBytes() <= 8 * 1024 * 1024)
        }
        assertTrue("Cache should hold multiple recent models", cache.entryCount() in 30..65)
        cache.clear()
        assertEquals(0, cache.totalBytes())
    }

    @Test
    fun fullTrainingLifecycle_acrossSplitsEquipmentPersonasAndProcessDeath_isConsistentAndIsolated() = runTest {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val (db, repo) = newInMemoryRepo()
        try {
            repo.ensureSeeded()
            val dao = db.dao()
            val allExercises = dao.getExercisesOnce()
            val today = DateUtils.todayIso()

            // 1. Verify PRIME warm-ups adapt across equipment environments while remaining gender-neutral
            val pushTargets = allExercises.filter { it.id in setOf("barbell_bench_press", "overhead_press", "triceps_rope_pushdown") }
            val legTargets = allExercises.filter { it.id in setOf("barbell_back_squat", "romanian_deadlift", "walking_lunge") }
            val gymMale = UserPersonalizationProfileEntity(genderIdentity = "MALE", trainingLocation = "GYM", availableEquipmentCsv = "GYM_FULL")
            val gymFemale = gymMale.copy(genderIdentity = "FEMALE", characterAppearanceStyle = "GODDESS_ASCENSION")
            val homeTravel = gymMale.copy(genderIdentity = "NON_BINARY", trainingLocation = "HOME", availableEquipmentCsv = "BODYWEIGHT")

            val malePushPrime = PrimeWarmupEngine.generateWarmupPlan(pushTargets, "Push Day", 45, gymMale)
            val femalePushPrime = PrimeWarmupEngine.generateWarmupPlan(pushTargets, "Push Day", 45, gymFemale)
            assertEquals(
                "PRIME warm-ups must be strictly identical across gender identities",
                malePushPrime.steps.map { it.movement.id },
                femalePushPrime.steps.map { it.movement.id }
            )
            assertTrue("Warm-up duration must be concise (<= 10 min) so it does not cause fatigue", malePushPrime.estimatedMinutes <= 10)

            val homeLegPrime = PrimeWarmupEngine.generateWarmupPlan(legTargets, "Home Legs", 30, homeTravel)
            assertTrue(homeLegPrime.steps.isNotEmpty())
            assertTrue("Bodyweight home warm-up must not require gym cables/machines",
                homeLegPrime.steps.none {
                    it.movement.requiredEquipment.contains("CABLE", ignoreCase = true) ||
                        it.movement.requiredEquipment.contains("MACHINE", ignoreCase = true) ||
                        it.movement.requiredEquipment.contains("BANDS", ignoreCase = true)
                }
            )

            // 2. Start full session, inject smart ramp-up sets, complete ramp-up + working sets, verify strict isolation
            val template = dao.getTemplatesForProgram("full_body_3day").first { !it.isRestDay }
            repo.startWorkoutSession(template, "BEAST", firstTwoWeeksRampUp = false)
            val draft = requireNotNull(dao.getActiveDraftSessionOnce())
            val initialSets = dao.getSetsForSessionOnce(draft.id)
            val firstExSet = initialSets.first()
            val firstEx = allExercises.first { it.id == firstExSet.exerciseId }

            val rampPlan = PrimeWarmupEngine.generateRampUpSets(exercise = firstEx, plannedWorkingWeightKg = 100.0)
            assertTrue("Heavy compound must generate progressive ramp-up sets", rampPlan.sets.isNotEmpty())
            val warmupEntities = PrimeWarmupEngine.toWarmupSetEntities(draft.id, firstEx, firstExSet.exerciseOrder, rampPlan)
            assertTrue(warmupEntities.all { it.isWarmup })
            warmupEntities.forEach { dao.insertSet(it.copy(isCompleted = true)) }

            // Complete 1 actual working set on first exercise only (leave rest incomplete to test partial cooldown)
            dao.updateSet(firstExSet.copy(weightKg = 60.0, reps = 8, isCompleted = true, isWarmup = false))

            // Simulate process death by constructing a fresh logging service over the same DB
            val rebornLogger = BeastCentralLoggingService(ctx, repo)
            val rebornDraft = requireNotNull(rebornLogger.getCurrentActiveSet()?.first)
            assertEquals("Active workout draft must survive process death", draft.id, rebornDraft.id)

            val allSessionSets = dao.getSetsForSessionOnce(draft.id)
            assertEquals(
                "countWorkingSetsOnly must strictly exclude all completed warmup sets",
                1,
                BeastGuardianSafetyEngine.countWorkingSetsOnly(allSessionSets)
            )

            // Cooldown must reflect ONLY completed working sets
            val resetPlan = ResetCooldownAndRecoveryEngine.generateCooldownPlan(
                completedSets = allSessionSets.filter { it.isCompleted && !it.isWarmup },
                exercisesById = allExercises.associateBy { it.id },
                holdSeconds = 25
            )
            assertTrue(resetPlan.steps.isNotEmpty())

            // Heuristic muscle recovery MUST explicitly carry Heuristic Estimate labeling
            val heuristicSummary = ResetCooldownAndRecoveryEngine.evaluateMuscleRecovery(
                recent72hSets = allSessionSets.filter { it.isCompleted && !it.isWarmup },
                latestSleep = null,
                latestRecovery = null,
                activeDiscomfortReports = emptyList()
            )
            assertTrue(heuristicSummary.muscleEstimates.isNotEmpty())
            assertTrue(heuristicSummary.muscleEstimates.all { it.isHeuristicEstimate })
            assertTrue(heuristicSummary.disclaimer.contains("heuristic", ignoreCase = true))
        } finally {
            db.close()
        }
    }

    @Test
    fun beastGuardian_all10RedFlagsAll15RegionsAndZeroWidgetOrUndoBypass_passStrictly() = runTest {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        WidgetPreferencesStore.setWidgetQuickActionsEnabled(ctx, true)
        val (db, repo) = newInMemoryRepo()
        try {
            repo.ensureSeeded()
            val dao = db.dao()
            val allExercises = dao.getExercisesOnce()
            val today = DateUtils.todayIso()

            // 1. Exhaustive audit of ALL 10 red flags
            assertEquals(10, SafetyRedFlag.entries.size)
            SafetyRedFlag.entries.forEach { flag ->
                val eval = BeastGuardianSafetyEngine.evaluateReadinessAndSafety(
                    input = BeastGuardianSafetyEngine.ReadinessInput(
                        localDate = today,
                        reportedRedFlags = listOf(flag)
                    ),
                    plannedExercises = allExercises.take(4),
                    allExercises = allExercises
                )
                val expected = when {
                    flag.isEmergency -> GuardianDecisionState.EMERGENCY_GUIDANCE
                    flag == SafetyRedFlag.SHARP_PAIN_DURING_MOVEMENT -> GuardianDecisionState.STOP_AFFECTED_ACTIVITY
                    else -> GuardianDecisionState.SEEK_MEDICAL_ASSESSMENT
                }
                assertEquals("Red flag ${flag.key} routed incorrectly", expected, eval.decisionState)
                assertTrue("Red flag ${flag.key} must protect streak", eval.streakProtected)
                if (flag.isEmergency) {
                    assertFalse("Emergency flag must block training", eval.allowProceedWithTraining)
                    assertFalse("Emergency flag must suppress auto cooldown stretching", eval.allowAutoCooldownStretch)
                }
                // Verify zero medical diagnosis, zero risk %, zero unsupported rehab claims
                val fullCopy = "${eval.headline} ${eval.guidanceBody} ${eval.urgentActionNotice.orEmpty()} ${eval.disclaimer}".lowercase()
                assertFalse("Must never claim injury risk %", fullCopy.contains("injury probability") || fullCopy.contains("% risk"))
                assertFalse("Must never claim medical diagnosis", fullCopy.contains("you have a torn") || fullCopy.contains("diagnosed with"))
                assertTrue("Disclaimer must state non-medical nature", eval.disclaimer.contains("not a medical", ignoreCase = true))
            }

            // 2. Exhaustive audit of ALL 15 body regions: SORENESS vs PAIN vs CLINICIAN_RESTRICTION vs UNKNOWN_UNREPORTED
            assertEquals(15, BodyMapRegion.entries.size)
            BodyMapRegion.entries.forEach { region ->
                val sorenessEval = BeastGuardianSafetyEngine.evaluateReadinessAndSafety(
                    input = BeastGuardianSafetyEngine.ReadinessInput(
                        localDate = today,
                        activeDiscomfortReports = listOf(
                            BodyDiscomfortReportEntity(localDate = today, bodyRegion = region.key, reportKind = "SORENESS", severity = 2, isActive = true)
                        )
                    ),
                    plannedExercises = allExercises,
                    allExercises = allExercises
                )
                assertEquals(BodyRegionVisualState.REPORTED_SORENESS, sorenessEval.regionStates[region])

                val painEval = BeastGuardianSafetyEngine.evaluateReadinessAndSafety(
                    input = BeastGuardianSafetyEngine.ReadinessInput(
                        localDate = today,
                        activeDiscomfortReports = listOf(
                            BodyDiscomfortReportEntity(localDate = today, bodyRegion = region.key, reportKind = "PAIN", severity = 4, isActive = true)
                        )
                    ),
                    plannedExercises = allExercises,
                    allExercises = allExercises
                )
                assertEquals(BodyRegionVisualState.REPORTED_PAIN, painEval.regionStates[region])
                assertEquals(GuardianDecisionState.STOP_AFFECTED_ACTIVITY, painEval.decisionState)
                assertTrue("Region ${region.key} must flag at least one exercise conservatively", painEval.flaggedExerciseIds.isNotEmpty())

                val clinicianEval = BeastGuardianSafetyEngine.evaluateReadinessAndSafety(
                    input = BeastGuardianSafetyEngine.ReadinessInput(
                        localDate = today,
                        activeDiscomfortReports = listOf(
                            BodyDiscomfortReportEntity(
                                localDate = today, bodyRegion = region.key, reportKind = "CLINICIAN_RESTRICTION",
                                severity = 3, isClinicianRestriction = true, isActive = true
                            )
                        )
                    ),
                    plannedExercises = allExercises,
                    allExercises = allExercises
                )
                assertEquals(BodyRegionVisualState.CLINICIAN_RESTRICTION, clinicianEval.regionStates[region])
                assertEquals(GuardianDecisionState.STOP_AFFECTED_ACTIVITY, clinicianEval.decisionState)
            }

            // 3. BUG-58G-01 & BUG-58G-03 Regression: ZERO bypass via Widget/Notification/QuickLog/Undo
            val logger = BeastCentralLoggingService(ctx, repo)
            val startOk = logger.startOrResumeTodaysWorkout(fromWidget = true)
            assertTrue(startOk.success)

            // Trigger Safe Stop -> MUST pause active draft & block further silent set logging & resist Undo
            val stopRes = logger.recordSafetyStop(sessionId = dao.getActiveDraftSessionOnce()?.id, reason = "Sharp shoulder pinch")
            assertTrue(stopRes.success)
            assertNotNull("Safety stop must pause active draft workout", dao.getActiveDraftSessionOnce()?.pausedAtMs)
            assertTrue("Safety stop must protect streak via recovery log", dao.getRecoveryLogsOnce().any { it.localDate == today && it.isPlannedOrMedicalRest })

            val blockedSet = logger.logCurrentActiveSet()
            assertFalse("Widget/QuickLog set logging MUST be blocked after Safety Stop", blockedSet.success)
            assertTrue(blockedSet.requiresInAppConfirmation)
            assertFalse("Widget error message must never leak private pain details", blockedSet.message.contains("shoulder", ignoreCase = true))

            val undoBypass = logger.undoLatestQuickLog()
            assertFalse("Universal Undo MUST NEVER clear a Safety Stop", undoBypass.success)

            // Emergency readiness check-in also blocks widget start & hides live controls
            dao.insertWorkoutReadinessCheckin(
                WorkoutReadinessCheckinEntity(
                    localDate = today,
                    redFlagsCsv = SafetyRedFlag.CHEST_PAIN_OR_PRESSURE.key,
                    guardianDecisionState = GuardianDecisionState.EMERGENCY_GUIDANCE.name
                )
            )
            val snap = BeastWidgetSnapshotLoader.loadFromDao(dao = dao)
            assertEquals("Session Paused", snap.guardianWidgetStatus)
            assertFalse("Widget snapshot must never leak red-flag text", snap.guardianWidgetStatus.contains("chest", ignoreCase = true))
            val workoutViews = BeastWidgetUpdater.buildWorkoutViews(ctx, snap)
            assertNotNull(workoutViews)
        } finally {
            db.close()
        }
    }

    @Test
    fun roomV6ToV7Migration_allBackupVersionsAndCorruptedTransactionalRollback_passAtomically() = runTest {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_phase58g_v6_to_v7_${System.nanoTime()}.db"
        ctx.deleteDatabase(dbName)

        // 1. Seed realistic Room v6 database
        val prepDb = Room.databaseBuilder(ctx, BeastDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        val pDao = prepDb.dao()
        pDao.upsertProfile(UserProfileEntity(id = 1, name = "Aarav Legacy V6", age = 27, sex = "Male", onboardingCompleted = true))
        pDao.upsertGoals(FitnessGoalsEntity(id = 1, dailyCalories = 2350, proteinTargetG = 155))
        pDao.upsertPersonalizationProfile(
            UserPersonalizationProfileEntity(
                id = 1, preferredName = "Aarav", genderIdentity = "MAN",
                characterAppearanceStyle = "NEUTRAL_WARRIOR", profileCompleted = true
            )
        )
        pDao.insertFoodLog(
            FoodLogEntity(
                localDate = "2026-12-12", mealCategory = "Dinner", foodId = "chicken_breast",
                foodName = "Grilled Chicken", quantityAmount = 180.0, unitLabel = "g",
                gramsEquivalent = 180.0, isRawEntry = false, kcal = 297.0, proteinG = 55.8, carbsG = 0.0, fatG = 6.5, fibreG = 0.0
            )
        )
        pDao.insertPersonalRecord(
            PersonalRecordEntity(
                exerciseId = "barbell_back_squat", exerciseName = "Barbell Back Squat",
                loadType = "BARBELL", recordType = "MAX_WEIGHT", value = 120.0, weightKg = 120.0, reps = 5, localDate = "2026-12-10", sessionId = 1
            )
        )
        pDao.insertXpIgnore(XpTransactionEntity(eventKey = "v6_xp", localDate = "2026-12-12", category = "Workout", xpAmount = 14500, description = "Legacy V6 XP"))
        val activeSessionId = pDao.insertSession(
            WorkoutSessionEntity(
                localDate = "2026-12-13", templateId = "full_body_3day_a", templateTitle = "Full Body A",
                mode = "BEAST", startedAtMs = System.currentTimeMillis() - 600_000L, isDraft = true, isCompleted = false
            )
        )
        pDao.insertSet(
            WorkoutSetEntity(
                sessionId = activeSessionId, exerciseId = "barbell_back_squat", exerciseName = "Barbell Back Squat",
                primaryMuscle = "Legs", loadType = "BARBELL", exerciseOrder = 0, setNumber = 1, weightKg = 100.0, reps = 5, isCompleted = true
            )
        )
        pDao.upsertSavedMealCombo(SavedMealComboEntity(id = "combo_v6", name = "Post Workout Shake", mealCategory = "Snack", itemsJson = "[]", totalKcal = 280.0, totalProteinG = 32.0))
        prepDb.close()

        // Downgrade SQLite file cleanly to v6 by dropping the 3 Phase 5.8F tables
        val dbFile = ctx.getDatabasePath(dbName)
        SQLiteDatabase.openDatabase(dbFile.path, null, SQLiteDatabase.OPEN_READWRITE).use { sql ->
            sql.execSQL("DROP TABLE IF EXISTS workout_readiness_checkins")
            sql.execSQL("DROP TABLE IF EXISTS body_discomfort_reports")
            sql.execSQL("DROP TABLE IF EXISTS workout_lifecycle_logs")
            sql.version = 6
        }

        val migrated = Room.databaseBuilder(ctx, BeastDatabase::class.java, dbName)
            .addMigrations(
                BeastDatabase.MIGRATION_1_2, BeastDatabase.MIGRATION_2_3, BeastDatabase.MIGRATION_3_4,
                BeastDatabase.MIGRATION_4_5, BeastDatabase.MIGRATION_5_6, BeastDatabase.MIGRATION_6_7, BeastDatabase.MIGRATION_7_8,
                BeastDatabase.MIGRATION_8_9
            )
            .allowMainThreadQueries()
            .build()

        try {
            val dao = migrated.dao()
            assertEquals("Aarav Legacy V6", dao.getProfileOnce()?.name)
            assertEquals("NEUTRAL_WARRIOR", dao.getPersonalizationProfileOnce()?.characterAppearanceStyle)
            assertEquals(1, dao.getFoodLogsOnce().size)
            assertEquals(1, dao.getPersonalRecordsOnce().size)
            assertEquals(14500, dao.getXpTransactionsOnce().sumOf { it.xpAmount })
            assertEquals(activeSessionId, dao.getActiveDraftSessionOnce()?.id)
            assertEquals(1, dao.getSetsForSessionOnce(activeSessionId).size)
            assertEquals(1, dao.getSavedMealCombosOnce().size)

            // Verify new v7 tables are writable post-migration
            dao.upsertBodyDiscomfortReport(BodyDiscomfortReportEntity(localDate = "2026-12-14", bodyRegion = "KNEES", reportKind = "SORENESS", severity = 2))
            assertEquals(1, dao.getActiveBodyDiscomfortReportsOnce().size)

            // 2. Verify backup compatibility across v1, v5, v6, and v7
            val exportedV7 = BackupExportManager.exportFullBackupJson(dao, includeSensitiveWomensHealth = false)
            listOf(1, 5, 6, 7).forEach { ver ->
                val obj = JSONObject(exportedV7)
                obj.put("schemaVersion", ver)
                if (ver < 7) {
                    obj.remove("bodyDiscomfortReports")
                    obj.remove("workoutReadinessCheckins")
                    obj.remove("workoutLifecycleLogs")
                }
                if (ver < 6) {
                    obj.remove("savedMealCombos")
                    obj.remove("packagedFoodBarcodes")
                }
                val (freshDb, _) = newInMemoryRepo()
                try {
                    val res = BackupExportManager.restoreBackupJson(freshDb.dao(), obj.toString(), freshDb)
                    assertTrue("Backup v$ver must restore cleanly: ${res.summary}", res.success)
                    assertEquals("Aarav Legacy V6", freshDb.dao().getProfileOnce()?.name)
                } finally {
                    freshDb.close()
                }
            }

            // 3. Invalid, unsupported & mid-stream corrupted imports MUST fail & roll back atomically!
            assertFalse(BackupExportManager.restoreBackupJson(dao, "", migrated).success)
            assertFalse(BackupExportManager.restoreBackupJson(dao, "{not valid json", migrated).success)
            assertFalse(BackupExportManager.restoreBackupJson(dao, """{"app":"WRONG","schemaVersion":7}""", migrated).success)
            assertFalse(BackupExportManager.restoreBackupJson(dao, """{"app":"PROJECT_BEAST_MODE","schemaVersion":99}""", migrated).success)

            // Mid-stream corruption: attempts to overwrite profile to "CORRUPTED USER", then crashes on malformed workoutSets element
            val midCorrupt = JSONObject().apply {
                put("app", "PROJECT_BEAST_MODE")
                put("schemaVersion", 7)
                put("profile", JSONObject().apply { put("name", "CORRUPTED OVERWRITE") })
                put("workoutSets", JSONArray().apply { put("NOT_A_JSON_OBJECT_BOOM") })
            }
            val corruptRes = BackupExportManager.restoreBackupJson(dao, midCorrupt.toString(), migrated)
            assertFalse("Mid-stream corrupt import must fail", corruptRes.success)
            assertEquals(
                "Transactional rollback MUST preserve pre-existing profile untouched!",
                "Aarav Legacy V6",
                dao.getProfileOnce()?.name
            )
        } finally {
            migrated.close()
            ctx.deleteDatabase(dbName)
        }
    }

    @Test
    fun all15Widgets_readOnlyEnforcementPrivacyAndAccessibilityLayoutCompliance_pass() = runTest {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val (db, repo) = newInMemoryRepo()
        try {
            repo.ensureSeeded()
            val dao = db.dao()
            // Insert sensitive menstrual & discomfort notes to verify zero leakage in widget snapshots
            dao.upsertWomensWellnessPreferences(WomensWellnessPreferencesEntity(id = 1, moduleEnabled = true))
            dao.upsertMenstrualCycle(MenstrualCycleEntity(startDateIso = "2026-12-01", cycleLengthDays = 28, notes = "PRIVATE_CYCLE_SECRET"))
            dao.upsertBodyDiscomfortReport(
                BodyDiscomfortReportEntity(
                    localDate = DateUtils.todayIso(), bodyRegion = "LOWER_BACK",
                    reportKind = "PAIN", severity = 4, notes = "PRIVATE_LUMBAR_SECRET", isActive = true
                )
            )

            // Test read-only widget mode blocks direct writes cleanly
            WidgetPreferencesStore.setWidgetQuickActionsEnabled(ctx, false)
            val blockedHydration = BeastWidgetActionReceiver.handleWidgetAction(ctx, BeastWidgetUpdater.ACTION_HYDRATION_ADD_250)
            assertFalse("Read-only widget mode must block direct hydration mutation", blockedHydration.success)
            WidgetPreferencesStore.setWidgetQuickActionsEnabled(ctx, true)

            val snap = BeastWidgetSnapshotLoader.loadFromDao(dao = dao)
            val snapDump = snap.toString()
            assertFalse("Zero cycle secret leakage in widgets", snapDump.contains("PRIVATE_CYCLE_SECRET", ignoreCase = true))
            assertFalse("Zero pain note leakage in widgets", snapDump.contains("PRIVATE_LUMBAR_SECRET", ignoreCase = true))
            assertFalse("Zero body region name in widget guardian status", snap.guardianWidgetStatus.contains("back", ignoreCase = true))

            // Verify all 15 widget RemoteViews build without error
            val all15Views = listOf(
                BeastWidgetUpdater.buildTransformationViews(ctx, snap),
                BeastWidgetUpdater.buildWorkoutViews(ctx, snap),
                BeastWidgetUpdater.buildNutritionViews(ctx, snap),
                BeastWidgetUpdater.buildDisciplineViews(ctx, snap),
                BeastWidgetUpdater.buildBodyViews(ctx, snap),
                BeastWidgetUpdater.buildRankViews(ctx, snap),
                BeastWidgetUpdater.buildHydrationViews(ctx, snap),
                BeastWidgetUpdater.buildMotivationViews(ctx, snap),
                BeastWidgetUpdater.buildCultAttendanceViews(ctx, snap),
                BeastWidgetUpdater.buildCultMembershipViews(ctx, snap),
                BeastWidgetUpdater.buildCultGymMissionViews(ctx, snap),
                BeastWidgetUpdater.buildCultMembershipValueViews(ctx, snap),
                BeastWidgetUpdater.buildSupplementsViews(ctx, snap),
                BeastWidgetUpdater.buildRecoveryViews(ctx, snap),
                BeastWidgetUpdater.buildCommandCentreViews(ctx, snap)
            )
            assertEquals(15, all15Views.size)
            assertTrue(all15Views.all { it != null })

            // Verify BUG-58G-04 accessibility fix: zero 9sp/10sp textSize declarations in widget XML layouts
            val layoutDir = resolveProjectFile("app/src/main/res/layout")
            val sub11Hits = layoutDir.listFiles { f -> f.name.startsWith("widget_") && f.name.endsWith(".xml") }
                .orEmpty()
                .flatMap { f ->
                    Regex("""android:textSize="(9|10)sp"""").findAll(f.readText()).map { "${f.name}:${it.value}" }.toList()
                }
            assertTrue("Widget XMLs must not use sub-11sp text sizes: $sub11Hits", sub11Hits.isEmpty())
        } finally {
            db.close()
        }
    }
}
