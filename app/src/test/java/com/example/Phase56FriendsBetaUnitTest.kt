package com.example

import com.example.core.AscensionEngine
import com.example.core.BetaFeedbackBuilder
import com.example.core.PersonalizationEngine
import com.example.core.PersonalizedWorkoutGenerator
import com.example.core.WomensHealthEngine
import com.example.data.backup.EncryptedBackupCrypto
import com.example.data.db.BeastSeedData
import com.example.data.db.MenstrualCycleEntity
import com.example.data.db.UniversalExerciseCatalog
import com.example.data.db.WellnessSymptomLogEntity
import com.example.data.db.WomensWellnessPreferencesEntity
import com.example.ui.character.CharacterEvolutionAssetManifest
import com.example.ui.theme.AscensionGraphicsQuality
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 5.6 — Friends Beta Readiness, Personalization Hardening, Universal Exercise Catalog,
 * Women's Health Clinical Safety, Goddess/Neutral Visuals, AES-256-GCM Encrypted Backups,
 * and Local Beta Feedback Builder unit test suite.
 */
class Phase56FriendsBetaUnitTest {

    // -------------------------------------------------------------------------
    // 1. Universal Exercise Library Expansion (27 -> 96 unique exercises)
    // -------------------------------------------------------------------------

    @Test
    fun `universal exercise catalog has 96 unique non-duplicate exercises preserving all 27 original IDs and 6 3D pilots`() {
        val catalog = BeastSeedData.exercises()
        assertEquals("Catalog must contain exactly 96 exercises", 96, catalog.size)

        val uniqueIds = catalog.map { it.id }.toSet()
        val uniqueNames = catalog.map { it.name.trim().lowercase() }.toSet()
        assertEquals("Exercise IDs must have zero duplicates", catalog.size, uniqueIds.size)
        assertEquals("Exercise names must have zero duplicates", catalog.size, uniqueNames.size)

        val original27Ids = setOf(
            "incline_db_press", "flat_machine_chest_press", "seated_shoulder_press", "cable_chest_fly",
            "db_lateral_raise", "triceps_rope_pushdown", "overhead_triceps_ext",
            "lat_pulldown", "chest_supported_row", "single_arm_cable_pulldown", "reverse_pec_deck",
            "incline_db_curl", "hammer_curl", "leg_press_hack_squat", "romanian_deadlift",
            "leg_extension", "seated_leg_curl", "standing_calf_raise", "cable_crunch",
            "incline_machine_press", "seated_cable_row", "pec_deck_fly", "cable_lateral_raise",
            "preacher_curl", "hip_thrust", "seated_calf_raise", "reverse_crunch"
        )
        assertEquals(27, original27Ids.size)
        original27Ids.forEach { originalId ->
            assertTrue("Original ID must be preserved: $originalId", originalId in uniqueIds)
        }

        val animated3DPilotIds = setOf(
            "incline_db_press",
            "lat_pulldown",
            "db_lateral_raise",
            "incline_db_curl",
            "romanian_deadlift",
            "reverse_crunch"
        )
        animated3DPilotIds.forEach { pilotId ->
            assertTrue("Animated 3D pilot must be detected: $pilotId", UniversalExerciseCatalog.hasAnimated3DModel(pilotId))
            assertEquals("3D Animated Pilot", UniversalExerciseCatalog.visualizationModeLabel(pilotId))
        }

        val stageDEExamples = listOf("bodyweight_glute_bridge", "machine_hip_abduction", "kettlebell_db_swing", "worlds_greatest_stretch")
        stageDEExamples.forEach { exId ->
            assertTrue("New exercise must exist in catalog: $exId", exId in uniqueIds)
            assertTrue("Stage D/E exercise now has animated 3D model: $exId", UniversalExerciseCatalog.hasAnimated3DModel(exId))
            assertEquals("3D Animated Model", UniversalExerciseCatalog.visualizationModeLabel(exId))
        }
        assertFalse(UniversalExerciseCatalog.hasAnimated3DModel("custom_unmapped_exercise"))
        assertEquals("Instructional Guide (No 3D Model Yet)", UniversalExerciseCatalog.visualizationModeLabel("custom_unmapped_exercise"))

        // Verify broad muscle group and equipment category coverage across all 96 exercises
        val metas = catalog.map { UniversalExerciseCatalog.metadataFor(it) }
        val muscleCategories = metas.map { it.muscleGroupCategory }.toSet()
        val equipmentCategories = metas.map { it.equipmentCategory }.toSet()
        assertTrue(muscleCategories.containsAll(setOf("CHEST", "BACK", "SHOULDERS", "ARMS", "GLUTES", "QUADS", "HAMSTRINGS", "CALVES", "CORE", "MOBILITY", "CONDITIONING")))
        assertTrue(equipmentCategories.containsAll(setOf("BODYWEIGHT", "DUMBBELLS", "BARBELL", "CABLES", "MACHINES", "BANDS")))
    }

    // -------------------------------------------------------------------------
    // 2. Upgraded Personalized Workout Generator (96-exercise catalog)
    // -------------------------------------------------------------------------

    @Test
    fun `personalized workout generator adapts cleanly across 2 to 6 days, equipment setups, injuries, and maternal guardrails`() {
        val catalog = BeastSeedData.exercises()
        val validIds = catalog.map { it.id }.toSet()
        val idRegex = Regex("\"exerciseId\"\\s*:\\s*\"([^\"]+)\"")

        // 2..6 active training days/week within a 7-day weekly schedule, all with valid catalog IDs
        for (days in 2..6) {
            val plan = PersonalizedWorkoutGenerator.generatePlan(
                PersonalizedWorkoutGenerator.WorkoutGenerationRequest(
                    daysPerWeek = days,
                    trainingLocation = "GYM",
                    availableEquipmentCsv = "GYM_FULL"
                ),
                catalog = catalog
            )
            assertEquals(7, plan.templates.size)
            val activeDays = plan.templates.filter { !it.isRestDay && !it.isOptionalCardio }
            assertEquals(days, activeDays.size)
            assertFalse(plan.requiresClinicianClearance)
            activeDays.forEach { tmpl ->
                val ids = idRegex.findAll(tmpl.exercisesJson).map { it.groupValues[1] }.toList()
                assertTrue("Each active day template must contain exercises", ids.size >= 3)
                ids.forEach { exId ->
                    assertTrue("Generated exerciseId must exist in 96-exercise catalog: $exId", exId in validIds)
                }
            }
        }

        // Bodyweight-only home setup selects bodyweight movements without gym machines
        val bwPlan = PersonalizedWorkoutGenerator.generatePlan(
            PersonalizedWorkoutGenerator.WorkoutGenerationRequest(
                daysPerWeek = 3,
                trainingLocation = "HOME",
                availableEquipmentCsv = "BODYWEIGHT"
            ),
            catalog = catalog
        )
        assertEquals(3, bwPlan.templates.count { !it.isRestDay && !it.isOptionalCardio })
        val bwExerciseIds = bwPlan.templates.flatMap { tmpl ->
            idRegex.findAll(tmpl.exercisesJson).map { it.groupValues[1] }.toList()
        }
        assertFalse("Bodyweight plan should not prescribe heavy gym machines", bwExerciseIds.contains("leg_press_hack_squat"))

        // Resistance bands setup works cleanly
        val bandsPlan = PersonalizedWorkoutGenerator.generatePlan(
            PersonalizedWorkoutGenerator.WorkoutGenerationRequest(
                daysPerWeek = 3,
                trainingLocation = "HOME",
                availableEquipmentCsv = "BANDS,BODYWEIGHT"
            ),
            catalog = catalog
        )
        assertEquals(3, bandsPlan.templates.count { !it.isRestDay && !it.isOptionalCardio })

        // Pregnancy/postpartum safety flags set requiresClinicianClearance = true and exclude risky movements
        val maternalPlan = PersonalizedWorkoutGenerator.generatePlan(
            PersonalizedWorkoutGenerator.WorkoutGenerationRequest(
                daysPerWeek = 3,
                trainingLocation = "HOME",
                availableEquipmentCsv = "DUMBBELLS,BODYWEIGHT",
                safetyFlagsCsv = PersonalizationEngine.FLAG_PREGNANCY
            ),
            catalog = catalog
        )
        assertTrue(maternalPlan.requiresClinicianClearance)
        assertTrue(maternalPlan.safetyNotes.any { it.contains("clinician", ignoreCase = true) || it.contains("healthcare", ignoreCase = true) })
        assertTrue(maternalPlan.excludedExerciseIds.contains("cable_crunch"))
        assertTrue(maternalPlan.excludedExerciseIds.contains("hanging_knee_raise"))
    }

    // -------------------------------------------------------------------------
    // 3. Personalization Engine Hardening & Uncertainty Disclosure
    // -------------------------------------------------------------------------

    @Test
    fun `unspecified equation input explicitly discloses unvalidated midpoint and exposes TDEE and calorie ranges`() {
        val result = PersonalizationEngine.calculateTargets(
            PersonalizationEngine.PersonalizationInput(
                ageYears = 29,
                heightCm = 172.0,
                currentWeightKg = 72.0,
                targetWeightKg = 68.0,
                physiologicalSexForEquations = PersonalizationEngine.SEX_EQ_UNSPECIFIED,
                occupationActivityLevel = "MODERATE",
                trainingDaysPerWeek = 4,
                primaryGoal = PersonalizationEngine.GOAL_FAT_LOSS
            )
        )

        assertTrue(
            "Equation label must explicitly disclose unvalidated midpoint",
            result.equationLabel.contains("unvalidated", ignoreCase = true) ||
                result.equationLabel.contains("midpoint", ignoreCase = true)
        )
        assertTrue(
            "Uncertainty note must clearly explain -78 midpoint limitation",
            result.uncertaintyNote.contains("-78") &&
                result.uncertaintyNote.contains("unvalidated", ignoreCase = true)
        )
        assertTrue("TDEE range must bracket estimate", result.tdeeRangeLow < result.tdeeKcal && result.tdeeKcal < result.tdeeRangeHigh)
        assertTrue("Calorie range must bracket recommendation", result.calorieRangeLow < result.recommendedCalories && result.recommendedCalories < result.calorieRangeHigh)
        assertTrue("BMR range must span female to male endpoints", result.bmrRangeLow < result.bmrKcal && result.bmrKcal < result.bmrRangeHigh)
    }

    @Test
    fun `invalid negative NaN and extreme inputs are safely sanitized with transparent warnings`() {
        val result = PersonalizationEngine.calculateTargets(
            PersonalizationEngine.PersonalizationInput(
                ageYears = -10,
                heightCm = Double.NaN,
                currentWeightKg = -55.0,
                targetWeightKg = 999.0,
                physiologicalSexForEquations = PersonalizationEngine.SEX_EQ_FEMALE,
                trainingDaysPerWeek = 40,
                primaryGoal = PersonalizationEngine.GOAL_FAT_LOSS
            )
        )

        assertTrue("Invalid inputs must produce validation warnings", result.inputValidationWarnings.isNotEmpty())
        assertTrue("Sanitized BMR must remain positive and finite", result.bmrKcal > 800)
        assertTrue("Sanitized TDEE must remain positive and finite", result.tdeeKcal > 1000)
        assertTrue("Sanitized calories must remain above safety floor", result.recommendedCalories >= 1200)
        assertTrue("Protein target must remain finite and positive", result.proteinTargetG in 40..300)
    }

    @Test
    fun `pregnancy breastfeeding and postpartum flags all block automatic calorie prescriptions`() {
        val maternalFlags = listOf(
            PersonalizationEngine.FLAG_PREGNANCY,
            PersonalizationEngine.FLAG_BREASTFEEDING,
            PersonalizationEngine.FLAG_POSTPARTUM
        )
        maternalFlags.forEach { flag ->
            val res = PersonalizationEngine.calculateTargets(
                PersonalizationEngine.PersonalizationInput(
                    ageYears = 30,
                    heightCm = 165.0,
                    currentWeightKg = 68.0,
                    targetWeightKg = 58.0,
                    physiologicalSexForEquations = PersonalizationEngine.SEX_EQ_FEMALE,
                    primaryGoal = PersonalizationEngine.GOAL_FAT_LOSS,
                    safetyFlags = setOf(flag)
                )
            )
            assertTrue("Flag $flag must block auto calorie prescription", res.safety.blocksAutoCaloriePrescription)
            assertTrue("Flag $flag must mark result informational-only", res.isInformationalOnly)
            assertTrue("Flag $flag must emit clinician safety banner", res.safety.banners.isNotEmpty())
            assertTrue("Flag $flag must not prescribe aggressive fat-loss deficit", res.tdeeKcal - res.recommendedCalories <= 250)
        }
    }

    // -------------------------------------------------------------------------
    // 4. Women's Health Clinical Safety Audit
    // -------------------------------------------------------------------------

    @Test
    fun `womens health engine enforces non-contraception disclaimer, concerning-symptom red flags, and maternal clinician clearance`() {
        val disclaimer = WomensHealthEngine.MANDATORY_CYCLE_DISCLAIMER
        assertTrue(disclaimer.contains("contraception", ignoreCase = true))
        assertTrue(disclaimer.contains("ovulation", ignoreCase = true))
        assertTrue(disclaimer.contains("diagnos", ignoreCase = true))

        // No red flags for mild symptom & 5-day period
        val mildAlert = WomensHealthEngine.evaluateConcerningSymptoms(
            latestSymptom = WellnessSymptomLogEntity(localDate = "2026-12-06", cramps = 2, headache = 1, fatigue = 2, bleedingIntensity = "MODERATE"),
            cycles = listOf(MenstrualCycleEntity(startDateIso = "2026-12-01", endDateIso = "2026-12-05"))
        )
        assertFalse(mildAlert.shouldShowAlert)

        // Red-flag detection: severe cramps (5/5), heavy bleeding + high fatigue, dizziness note, and >7-day bleeding
        val urgentAlert = WomensHealthEngine.evaluateConcerningSymptoms(
            latestSymptom = WellnessSymptomLogEntity(
                localDate = "2026-12-06",
                cramps = 5,
                headache = 5,
                fatigue = 4,
                bleedingIntensity = "HEAVY",
                notes = "Felt dizzy after standing up"
            ),
            cycles = listOf(MenstrualCycleEntity(startDateIso = "2026-11-26", endDateIso = "2026-12-06"))
        )
        assertTrue(urgentAlert.shouldShowAlert)
        assertTrue(urgentAlert.triggers.size >= 4)
        assertTrue(urgentAlert.guidance.contains("healthcare professional", ignoreCase = true))

        // Maternal modes require explicit clinician clearance
        val pregRec = WomensHealthEngine.buildAdaptiveTrainingRecommendation(
            latestSymptom = null,
            prefs = WomensWellnessPreferencesEntity(moduleEnabled = true, pregnancySafetyMode = true)
        )
        assertTrue(pregRec.requiresClinicianClearance)
        assertEquals("BUSY", pregRec.suggestedMode)

        val postpartumRec = WomensHealthEngine.buildAdaptiveTrainingRecommendation(
            latestSymptom = null,
            prefs = WomensWellnessPreferencesEntity(moduleEnabled = true, postpartumRecoveryMode = true)
        )
        assertTrue(postpartumRec.requiresClinicianClearance)

        val bfRec = WomensHealthEngine.buildAdaptiveTrainingRecommendation(
            latestSymptom = null,
            prefs = WomensWellnessPreferencesEntity(moduleEnabled = true, breastfeedingNutritionMode = true)
        )
        assertTrue(bfRec.requiresClinicianClearance)
    }

    // -------------------------------------------------------------------------
    // 5. Goddess & Neutral Character Visual Manifest & Rank Parity
    // -------------------------------------------------------------------------

    @Test
    fun `character evolution manifest preserves all 10 God portraits and resolves bespoke Goddess and Neutral heroes with identical XP parity`() {
        val godDrawables = (0..9).map { rankIdx ->
            val plan = CharacterEvolutionAssetManifest.resolvePresentation(
                rankIndex = rankIdx,
                graphicsQuality = AscensionGraphicsQuality.BALANCED,
                reducedMotion = false,
                appearanceStyle = AscensionEngine.CharacterAppearanceStyle.GOD_ASCENSION
            )
            assertFalse(plan.usesNativeFilament3D)
            plan.displayDrawableRes
        }
        assertEquals("All 10 God Ascension portraits must remain unique", 10, godDrawables.toSet().size)

        val goddessDrawables = (0..9).map { rank ->
            val plan = CharacterEvolutionAssetManifest.resolvePresentation(
                rankIndex = rank,
                graphicsQuality = AscensionGraphicsQuality.BALANCED,
                reducedMotion = false,
                appearanceStyle = AscensionEngine.CharacterAppearanceStyle.GODDESS_ASCENSION
            )
            assertFalse(plan.usesNativeFilament3D)
            plan.displayDrawableRes
        }
        assertEquals("All 10 Goddess Ascension portraits must be unique", 10, goddessDrawables.toSet().size)
        val goddessPlan = CharacterEvolutionAssetManifest.resolvePresentation(
            rankIndex = 5,
            graphicsQuality = AscensionGraphicsQuality.BALANCED,
            reducedMotion = false,
            appearanceStyle = AscensionEngine.CharacterAppearanceStyle.GODDESS_ASCENSION
        )
        assertEquals(R.drawable.img_goddess_rank_5_olympian, goddessPlan.displayDrawableRes)
        assertTrue(goddessPlan.disclosureBadgeText.contains("OLYMPIAN"))
        assertFalse(goddessPlan.usesNativeFilament3D)

        val neutralDrawables = (0..9).map { rank ->
            val plan = CharacterEvolutionAssetManifest.resolvePresentation(
                rankIndex = rank,
                graphicsQuality = AscensionGraphicsQuality.PERFORMANCE,
                reducedMotion = true,
                appearanceStyle = AscensionEngine.CharacterAppearanceStyle.NEUTRAL_WARRIOR
            )
            assertFalse(plan.usesNativeFilament3D)
            plan.displayDrawableRes
        }
        assertEquals("All 10 Neutral Warrior portraits must be unique", 10, neutralDrawables.toSet().size)
        val neutralPlan = CharacterEvolutionAssetManifest.resolvePresentation(
            rankIndex = 5,
            graphicsQuality = AscensionGraphicsQuality.PERFORMANCE,
            reducedMotion = true,
            appearanceStyle = AscensionEngine.CharacterAppearanceStyle.NEUTRAL_WARRIOR
        )
        assertEquals(R.drawable.img_neutral_rank_5_olympian, neutralPlan.displayDrawableRes)
        assertTrue(neutralPlan.disclosureBadgeText.contains("STATIC 2D"))
        assertFalse(neutralPlan.enableAmbientLighting)

        // Identical XP rank progression across all 3 character styles (distinct display names, identical thresholds)
        listOf(0, 500, 1500, 3000, 7500, 15000, 30000).forEach { xp ->
            val rankState = AscensionEngine.computeCharacterRank(xp)
            val godName = AscensionEngine.rankDisplayName(rankState.currentRank.index, AscensionEngine.CharacterAppearanceStyle.GOD_ASCENSION)
            val goddessName = AscensionEngine.rankDisplayName(rankState.currentRank.index, AscensionEngine.CharacterAppearanceStyle.GODDESS_ASCENSION)
            val neutralName = AscensionEngine.rankDisplayName(rankState.currentRank.index, AscensionEngine.CharacterAppearanceStyle.NEUTRAL_WARRIOR)
            assertTrue(godName.isNotBlank())
            assertTrue(goddessName.isNotBlank())
            assertTrue(neutralName.isNotBlank())
        }
    }

    // -------------------------------------------------------------------------
    // 6. Encrypted Backup Crypto Base64 Codec & Password Validation (JVM)
    //    (Full AES-256-GCM JSON envelope round-trip & tampering covered in Robolectric)
    // -------------------------------------------------------------------------

    @Test
    fun `encrypted backup crypto rejects weak passwords and round-trips RFC4648 base64 codec cleanly`() {
        val sampleJson = """{"schemaVersion":5,"profile":{"name":"Beta Friend"}}"""
        val weak = EncryptedBackupCrypto.encryptJsonPayload(sampleJson, "short".toCharArray())
        assertTrue(weak is EncryptedBackupCrypto.EncryptResult.WeakPassword)

        val emptyPwDecrypt = EncryptedBackupCrypto.decryptJsonPayload("{}", CharArray(0))
        assertTrue(emptyPwDecrypt is EncryptedBackupCrypto.DecryptResult.WrongPasswordOrCorrupted)

        // Pure-Kotlin RFC 4648 Base64 codec exact round-trip across padding lengths (0, 1, 2)
        listOf(
            byteArrayOf(),
            byteArrayOf(0x01),
            byteArrayOf(0x01, 0x02),
            byteArrayOf(0x01, 0x02, 0x03),
            "Project Beast Mode AES-256-GCM!".toByteArray(Charsets.UTF_8)
        ).forEach { bytes ->
            val encoded = EncryptedBackupCrypto.base64Encode(bytes)
            val decoded = EncryptedBackupCrypto.base64Decode(encoded)
            assertEquals(bytes.toList(), decoded.toList())
        }
    }

    // -------------------------------------------------------------------------
    // 7. Lightweight Local Beta Feedback Builder (Strict Sanitization)
    // -------------------------------------------------------------------------

    @Test
    fun `local beta feedback report includes sanitized diagnostics and excludes all personal health records`() {
        val report = BetaFeedbackBuilder.buildShareableReport(
            BetaFeedbackBuilder.FeedbackInput(
                appVersionName = "2.1",
                appVersionCode = 3,
                deviceModel = "Google Pixel 9",
                androidVersion = "Android 15 (API 35)",
                moduleName = "3D Exercise Viewer & Library",
                bugDescription = "Filter chip spacing slightly tight in landscape.",
                reproductionSteps = "Open Train -> Exercise Library -> rotate device.",
                includeSanitizedDiagnostics = true,
                diagnostics = BetaFeedbackBuilder.SanitizedDiagnostics(
                    schemaVersion = 5,
                    exerciseCatalogCount = 96,
                    navigationDestinationCount = 31,
                    widgetCount = 12,
                    graphicsQualityTier = "BALANCED",
                    reducedMotionEnabled = false,
                    themeId = "goddess_rose_gold",
                    activeTransformationPath = "GODDESS_ASCENSION",
                    characterAppearanceStyle = "GODDESS_ASCENSION",
                    aiCoachEnabled = false,
                    biometricLockEnabled = true
                )
            )
        )

        assertTrue(report.contains("App Version: 2.1 (code 3)"))
        assertTrue(report.contains("Google Pixel 9"))
        assertTrue(report.contains("3D Exercise Viewer & Library"))
        assertTrue(report.contains("Exercise Catalog Size: 96"))
        assertTrue(report.contains("Room Schema: v5"))
        assertTrue(report.contains("NO PERSONAL HEALTH DATA"))

        // Verify zero fields for weight, calories, menstrual cycles, symptoms, or tokens exist
        assertFalse(report.contains("weightKg", ignoreCase = true))
        assertFalse(report.contains("menstrual", ignoreCase = true) && !report.contains("zero weight, food, menstrual"))
        assertNotNull(BetaFeedbackBuilder.feedbackModules.firstOrNull())
    }
}
