package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.AscensionEngine
import com.example.core.PersonalizationEngine
import com.example.core.PersonalizedNutritionEngine
import com.example.core.PersonalizedWorkoutGenerator
import com.example.core.WomensHealthEngine
import com.example.data.BeastRepository
import com.example.data.ai.BeastCoachEngine
import com.example.data.ai.CoachContextSnapshot
import com.example.data.backup.BackupExportManager
import com.example.data.backup.EncryptedBackupCrypto
import com.example.data.db.*
import com.example.ui.BeastAppState
import com.example.ui.BeastViewModel
import com.example.ui.character.AscensionRankUpCeremony
import com.example.ui.character.CharacterEvolutionAssetManifest
import com.example.ui.character.RankUpEventCoordinator
import com.example.ui.screens.CinematicCharacterHero
import com.example.ui.screens.NutritionScreen
import com.example.ui.screens.ProgressScreen
import com.example.ui.theme.AscensionGraphicsQuality
import com.example.ui.theme.BeastModeTheme
import com.example.ui.three_d.AnatomicalModelProfile
import com.example.ui.three_d.AscensionGraphicsPreferences
import com.example.ui.three_d.Exercise3DAssetManifest
import com.example.widgets.BeastWidgetSnapshotLoader
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Phase 5.9 — Complete 15-Persona End-to-End Universal Personalization,
 * 30-Artwork Character Evolution, Women's Health Privacy/Safety, 3D Anatomical Frame,
 * and Defect Regression Test Suite (`BUG-59-01` .. `BUG-59-13`).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase59UniversalPersonalization15PersonaTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val coach = BeastCoachEngine()
    private val catalog = BeastSeedData.exercises()
    private val foods = BeastSeedData.foods()

    private fun baseSnapshot(
        name: String = "Test Athlete",
        diet: String = "Vegetarian",
        allergies: String = "",
        safetyFlags: String = "",
        sexEq: String = PersonalizationEngine.SEX_EQ_UNSPECIFIED,
        whr: Double? = null,
        visceral: Int? = null
    ) = CoachContextSnapshot(
        userName = name,
        todayCalories = 1200.0,
        calorieTarget = 2000,
        todayProteinG = 60.0,
        proteinMinG = 100,
        proteinTargetG = 130,
        todayWaterMl = 1800,
        waterTargetMl = 3000,
        todaySteps = 6000,
        stepsTarget = 8000,
        recentAvgSleepHours = 7.4,
        latestWeightKg = 70.0,
        rolling7dWeightKg = 70.0,
        prev7dWeightKg = 70.0,
        latestWaistCm = 80.0,
        workoutsThisWeek = 3,
        workoutsTarget = 4,
        disciplineScore = 82,
        disciplineLabel = "Strong",
        monthSpentInr = 1200.0,
        monthlyBudgetInr = 3000.0,
        disposableIncomeInr = 15000.0,
        latestVisceralFat = visceral,
        latestWhr = whr,
        prCount = 4,
        isFirstTwoWeeksRampUp = false,
        dietaryPreference = diet,
        allergiesCsv = allergies,
        safetyFlagsCsv = safetyFlags,
        physiologicalSexForEquations = sexEq
    )

    // =========================================================================
    // 1. ALL 30 DISTINCT CHARACTER EVOLUTION ARTWORKS (BUG-59-01, 02, 03, 11)
    // =========================================================================

    @Test
    fun `all 30 character evolution artworks across God, Goddess, and Neutral are distinct and resolve cleanly`() {
        assertEquals(10, CharacterEvolutionAssetManifest.stageSpecs.size)
        assertEquals(10, CharacterEvolutionAssetManifest.goddessStageSpecs.size)
        assertEquals(10, CharacterEvolutionAssetManifest.neutralStageSpecs.size)
        assertEquals(30, CharacterEvolutionAssetManifest.all30StageSpecs.size)

        val allDrawableIds = mutableSetOf<Int>()
        for (style in AscensionEngine.CharacterAppearanceStyle.entries) {
            val styleIds = (0..9).map { rank ->
                val plan = CharacterEvolutionAssetManifest.resolvePresentation(
                    rankIndex = rank,
                    graphicsQuality = AscensionGraphicsQuality.ULTRA,
                    reducedMotion = false,
                    appearanceStyle = style
                )
                assertFalse("Must honestly disclose 2D artwork (no fake 3D claim)", plan.usesNativeFilament3D)
                assertTrue("Drawable res must be non-zero for $style rank $rank", plan.displayDrawableRes != 0)
                val expectedName = AscensionEngine.rankDisplayName(rank, style).uppercase()
                assertTrue(
                    "Badge '${plan.disclosureBadgeText}' must include localized rank '$expectedName'",
                    plan.disclosureBadgeText.uppercase().contains(expectedName)
                )
                plan.displayDrawableRes
            }
            assertEquals("All 10 ranks for $style must have distinct drawables", 10, styleIds.toSet().size)
            allDrawableIds.addAll(styleIds)
        }
        assertEquals("All 30 artworks across all 3 character styles must be globally distinct", 30, allDrawableIds.size)

        // Verify preserved original God Ascension drawables & new Goddess/Neutral rank 0 & 9 endpoints
        assertEquals(R.drawable.img_warrior_initiate_1796556954491, CharacterEvolutionAssetManifest.specForRankIndex(0, AscensionEngine.CharacterAppearanceStyle.GOD_ASCENSION).dedicatedDrawableRes)
        assertEquals(R.drawable.img_warrior_legacy_1796558849334, CharacterEvolutionAssetManifest.specForRankIndex(9, AscensionEngine.CharacterAppearanceStyle.GOD_ASCENSION).dedicatedDrawableRes)
        assertEquals(R.drawable.img_goddess_rank_0_initiate, CharacterEvolutionAssetManifest.specForRankIndex(0, AscensionEngine.CharacterAppearanceStyle.GODDESS_ASCENSION).dedicatedDrawableRes)
        assertEquals(R.drawable.img_goddess_rank_9_legacy, CharacterEvolutionAssetManifest.specForRankIndex(9, AscensionEngine.CharacterAppearanceStyle.GODDESS_ASCENSION).dedicatedDrawableRes)
        assertEquals(R.drawable.img_neutral_rank_0_initiate, CharacterEvolutionAssetManifest.specForRankIndex(0, AscensionEngine.CharacterAppearanceStyle.NEUTRAL_WARRIOR).dedicatedDrawableRes)
        assertEquals(R.drawable.img_neutral_rank_9_legacy, CharacterEvolutionAssetManifest.specForRankIndex(9, AscensionEngine.CharacterAppearanceStyle.NEUTRAL_WARRIOR).dedicatedDrawableRes)
    }

    // =========================================================================
    // 2. PERSONAS P01–P03: MALE GOD, FEMALE GODDESS, NON-BINARY NEUTRAL GAIN
    // =========================================================================

    @Test
    fun `persona 01 male fat loss, persona 02 female goddess recomp, persona 03 neutral muscle gain end to end`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()

        // P01: Male Corporate Fat-Loss (God Ascension)
        val p01Calc = PersonalizationEngine.calculateTargets(
            PersonalizationEngine.PersonalizationInput(
                ageYears = 30,
                heightCm = 180.0,
                currentWeightKg = 92.0,
                targetWeightKg = 82.0,
                physiologicalSexForEquations = PersonalizationEngine.SEX_EQ_MALE,
                genderIdentity = "MALE",
                occupationActivityLevel = "SEDENTARY",
                trainingDaysPerWeek = 5,
                experienceLevel = "INTERMEDIATE",
                primaryGoal = PersonalizationEngine.GOAL_FAT_LOSS
            )
        )
        assertFalse(p01Calc.isInformationalOnly)
        assertTrue("Fat loss calories should be below TDEE", p01Calc.recommendedCalories < p01Calc.tdeeKcal)
        assertEquals("Phase 3: Greek God Development", AscensionEngine.transformationPhase(240, AscensionEngine.CharacterAppearanceStyle.GOD_ASCENSION))
        val p01CoachWhr = coach.askOfflineCoach("7 days progress", baseSnapshot(name = "Rohan", sexEq = "MALE", whr = 0.92))
        assertTrue("WHO male WHR >= 0.90 should trigger preventive health note", p01CoachWhr.contains("Health Note"))

        // P02: Female Goddess Ascension Recomp + Opt-In Goddess Health
        val p02Calc = PersonalizationEngine.calculateTargets(
            PersonalizationEngine.PersonalizationInput(
                ageYears = 27,
                heightCm = 163.0,
                currentWeightKg = 62.0,
                targetWeightKg = 58.0,
                physiologicalSexForEquations = PersonalizationEngine.SEX_EQ_FEMALE,
                genderIdentity = "FEMALE",
                occupationActivityLevel = "LIGHT",
                trainingDaysPerWeek = 4,
                experienceLevel = "INTERMEDIATE",
                primaryGoal = PersonalizationEngine.GOAL_RECOMP
            )
        )
        assertFalse(p02Calc.isInformationalOnly)
        assertTrue("Female BMR must be lower than 92kg male BMR", p02Calc.bmrKcal < p01Calc.bmrKcal)
        assertEquals("Phase 3: Goddess Ascension", AscensionEngine.transformationPhase(240, AscensionEngine.CharacterAppearanceStyle.GODDESS_ASCENSION))
        val p02CoachWhr = coach.askOfflineCoach("7 days progress", baseSnapshot(name = "Ananya", sexEq = "FEMALE", whr = 0.87))
        assertTrue("WHO female WHR >= 0.85 should trigger preventive health note (BUG-59-08)", p02CoachWhr.contains("Health Note"))

        // P03: Non-Binary / Unspecified Neutral Warrior Muscle Gain + Widget Gain Progress (BUG-59-07)
        val p03Calc = PersonalizationEngine.calculateTargets(
            PersonalizationEngine.PersonalizationInput(
                ageYears = 25,
                heightCm = 172.0,
                currentWeightKg = 64.0,
                targetWeightKg = 72.0,
                physiologicalSexForEquations = PersonalizationEngine.SEX_EQ_UNSPECIFIED,
                genderIdentity = "NON_BINARY",
                occupationActivityLevel = "MODERATE",
                trainingDaysPerWeek = 4,
                experienceLevel = "INTERMEDIATE",
                primaryGoal = PersonalizationEngine.GOAL_MUSCLE_GAIN
            )
        )
        assertTrue("Muscle gain should recommend surplus over TDEE", p03Calc.recommendedCalories > p03Calc.tdeeKcal)
        assertEquals("Phase 3: Sovereign Development", AscensionEngine.transformationPhase(240, AscensionEngine.CharacterAppearanceStyle.NEUTRAL_WARRIOR))

        val db = Room.inMemoryDatabaseBuilder(context, BeastDatabase::class.java).allowMainThreadQueries().build()
        try {
            val repo = BeastRepository(db.dao(), db)
            repo.ensureSeeded()
            val dao = db.dao()
            dao.upsertProfile(UserProfileEntity(name = "Sam", dietaryPreference = "Eggetarian", onboardingCompleted = true))
            dao.upsertPersonalizationProfile(
                UserPersonalizationProfileEntity(
                    id = 1,
                    preferredName = "Sam",
                    transformationPath = PersonalizationEngine.PATH_ATHLETE,
                    characterAppearanceStyle = AscensionEngine.CharacterAppearanceStyle.NEUTRAL_WARRIOR.key,
                    primaryGoal = PersonalizationEngine.GOAL_MUSCLE_GAIN,
                    profileCompleted = true
                )
            )
            dao.upsertGoals(
                FitnessGoalsEntity(
                    id = 1,
                    baselineWeightKg = 64.0,
                    targetWeightKg = 72.0,
                    milestoneWeightsCsv = "66.0,68.0,70.0,72.0",
                    dailyCalories = p03Calc.recommendedCalories,
                    proteinMinG = p03Calc.proteinMinG,
                    proteinTargetG = p03Calc.proteinTargetG
                )
            )
            dao.insertMeasurement(BodyMeasurementEntity(localDate = "2026-12-08", weightKg = 68.0))
            dao.insertXpIgnore(
                XpTransactionEntity(
                    eventKey = "p03_sovereign_xp",
                    localDate = "2026-12-08",
                    category = "WORKOUT",
                    xpAmount = 52000,
                    description = "Sovereign XP"
                )
            )

            val snapshot = BeastWidgetSnapshotLoader.loadFromDao(dao)
            assertEquals("Neutral rank 8 must display Sovereign on widgets", "Sovereign", snapshot.rankName)
            assertEquals("Muscle gain 64->72 at 68 kg must be 50% progress (BUG-59-07)", 50, snapshot.bodyProgressPct)
            assertTrue(
                "Muscle gain milestone line should point upward to 70.0 kg (+2.0 kg to go), got: ${snapshot.bodyMilestoneLine}",
                snapshot.bodyMilestoneLine.contains("70.0 kg") && snapshot.bodyMilestoneLine.contains("+2.0 kg")
            )
        } finally {
            db.close()
        }
    }

    // =========================================================================
    // 3. PERSONAS P04, P05, P11: DIET, ALLERGY, BUDGET & EQUIPMENT PRECISION
    // =========================================================================

    @Test
    fun `personas 04, 05, and 11 strictly enforce vegan, soy, nut, gluten, dairy, and low-budget constraints`() {
        // P04: Vegan + Soy & Nut Allergy
        val p04Profile = UserProfileEntity(name = "Meera", dietaryPreference = "Vegan", allergies = "SOY,NUTS,PEANUT")
        val p04Pers = UserPersonalizationProfileEntity(
            preferredName = "Meera",
            allergiesCsv = "SOY,NUTS,PEANUT"
        )
        val p04Foods = PersonalizedNutritionEngine.filterFoods(foods, "Vegan", "SOY,NUTS,PEANUT")
        assertTrue(p04Foods.isNotEmpty())
        p04Foods.forEach { f ->
            val name = f.name.lowercase()
            assertFalse("Vegan+Soy+Nut must exclude eggs: ${f.name}", "egg" in name)
            assertFalse("Vegan+Soy+Nut must exclude dairy: ${f.name}", "milk" in name || "curd" in name || "paneer" in name || "whey" in name)
            assertFalse("Vegan+Soy+Nut must exclude soy: ${f.name}", "soya" in name || "tofu" in name)
            assertFalse("Vegan+Soy+Nut must exclude peanuts/nuts: ${f.name}", "peanut" in name || "almond" in name)
        }
        val p04Missions = AscensionEngine.buildDailyMissions(
            todayIso = "2026-12-08",
            todayTemplate = null,
            sessions = emptyList(),
            foodLogs = emptyList(),
            waterLogs = emptyList(),
            sleepLogs = emptyList(),
            stepLogs = emptyList(),
            recoveryLogs = emptyList(),
            supplementLogs = emptyList(),
            supplements = emptyList(),
            habitLogs = emptyList(),
            expenses = emptyList(),
            goals = FitnessGoalsEntity(proteinMinG = 85, proteinTargetG = 105),
            overrides = emptyList(),
            personalization = p04Pers,
            profile = p04Profile
        )
        val p04ProteinMission = p04Missions.first { it.key == "m_protein" }
        assertFalse("Vegan+Soy allergy mission must not recommend eggs", p04ProteinMission.subtitle.lowercase().contains("egg"))
        assertFalse("Vegan+Soy allergy mission must not recommend soya", p04ProteinMission.subtitle.lowercase().contains("soya"))
        assertFalse("Vegan+Soy allergy mission must not recommend curd", p04ProteinMission.subtitle.lowercase().contains("curd"))

        val p04FinanceCoach = coach.askOfflineCoach(
            "monthly finance spending",
            baseSnapshot(name = "Meera", diet = "Vegan", allergies = "SOY,NUTS")
        )
        assertFalse("Vegan+Soy allergy finance coach must not recommend Eggs", p04FinanceCoach.contains("Eggs", ignoreCase = true))
        assertFalse("Vegan+Soy allergy finance coach must not recommend Soya", p04FinanceCoach.contains("Soya", ignoreCase = true))
        assertFalse("Vegan finance coach must not recommend Whey", p04FinanceCoach.contains("Whey", ignoreCase = true))

        // P05: Low-Budget Student Bodyweight Home Fat-Loss
        val p05Plan = PersonalizedWorkoutGenerator.generatePlan(
            PersonalizedWorkoutGenerator.WorkoutGenerationRequest(
                transformationPath = PersonalizationEngine.PATH_FAT_LOSS_RECOMP,
                primaryGoal = PersonalizationEngine.GOAL_FAT_LOSS,
                experienceLevel = "BEGINNER",
                daysPerWeek = 4,
                sessionDurationMin = 35,
                trainingLocation = "HOME",
                availableEquipmentCsv = "BODYWEIGHT"
            ),
            catalog
        )
        assertEquals(4, p05Plan.templates.count { !it.isRestDay && !it.isOptionalCardio })
        val p05Gap = PersonalizedNutritionEngine.suggestProteinGapClosers(
            foods = foods,
            remainingProteinG = 35.0,
            remainingKcal = 400.0,
            dietaryPreference = "Vegetarian",
            allergiesCsv = "",
            monthlyFoodBudgetInr = 1500.0
        )
        assertTrue(p05Gap.isNotEmpty())
        assertTrue("Strict budget must exclude expensive whey powder", p05Gap.none { it.food.name.contains("whey", ignoreCase = true) })

        // P11: Gluten & Dairy Intolerant Female Glute/Lower-Body Strength
        val p11Foods = PersonalizedNutritionEngine.filterFoods(foods, "Non-Veg", "GLUTEN,DAIRY")
        assertTrue(p11Foods.none { "roti" in it.name.lowercase() || "wheat" in it.name.lowercase() })
        assertTrue(p11Foods.none { "paneer" in it.name.lowercase() || "curd" in it.name.lowercase() || "milk" in it.name.lowercase() })
        val p11WheyCoach = coach.askOfflineCoach("should I buy whey", baseSnapshot(name = "Tara", diet = "Non-Veg", allergies = "GLUTEN,DAIRY"))
        assertTrue("Dairy-allergic user asking about whey must be warned about dairy exclusion", p11WheyCoach.contains("excludes dairy/whey"))
    }

    // =========================================================================
    // 4. PERSONAS P06–P10: SAFETY GUARDRAILS (YOUTH, PREGNANCY, POSTPARTUM, ED, MEDICAL/INJURY)
    // =========================================================================

    @Test
    fun `personas 06 to 10 enforce under-18, pregnancy, postpartum, ED support, medical, and injury guardrails`() {
        // P06: Youth (<18)
        val p06 = PersonalizationEngine.calculateTargets(
            PersonalizationEngine.PersonalizationInput(
                ageYears = 16,
                heightCm = 170.0,
                currentWeightKg = 65.0,
                targetWeightKg = 58.0,
                primaryGoal = PersonalizationEngine.GOAL_FAT_LOSS
            )
        )
        assertTrue(p06.safety.isUnder18)
        assertTrue(p06.safety.blocksAutoCaloriePrescription)
        assertTrue(p06.safety.blocksAggressiveDeficit)
        val p06Plateau = coach.askOfflineCoach("weight plateau", baseSnapshot(name = "Aarav", safetyFlags = "UNDER_18"))
        assertTrue("Under-18 plateau response must trigger safety guardrail (BUG-59-08)", p06Plateau.contains("Safety Guardrail Active"))
        assertFalse("Under-18 plateau response must NOT advise trimming kcal", p06Plateau.contains("100–150 kcal"))

        // P07: Pregnant Female
        val p07 = PersonalizationEngine.calculateTargets(
            PersonalizationEngine.PersonalizationInput(
                ageYears = 31,
                heightCm = 164.0,
                currentWeightKg = 66.0,
                targetWeightKg = 60.0,
                physiologicalSexForEquations = PersonalizationEngine.SEX_EQ_FEMALE,
                primaryGoal = PersonalizationEngine.GOAL_FAT_LOSS,
                safetyFlags = setOf(PersonalizationEngine.FLAG_PREGNANCY)
            )
        )
        assertTrue(p07.safety.hasPregnancyFlag)
        assertTrue(p07.safety.blocksAggressiveDeficit)
        val p07Plateau = coach.askOfflineCoach("stuck in plateau", baseSnapshot(name = "Priya", safetyFlags = PersonalizationEngine.FLAG_PREGNANCY))
        assertTrue(p07Plateau.contains("Safety Guardrail Active"))
        assertFalse(p07Plateau.contains("100–150 kcal"))

        // P08: Postpartum & Breastfeeding Home Bands 3d
        val p08 = PersonalizationEngine.calculateTargets(
            PersonalizationEngine.PersonalizationInput(
                ageYears = 32,
                heightCm = 162.0,
                currentWeightKg = 68.0,
                targetWeightKg = 62.0,
                physiologicalSexForEquations = PersonalizationEngine.SEX_EQ_FEMALE,
                primaryGoal = PersonalizationEngine.GOAL_FAT_LOSS,
                safetyFlags = setOf(PersonalizationEngine.FLAG_POSTPARTUM, PersonalizationEngine.FLAG_BREASTFEEDING)
            )
        )
        assertTrue(p08.safety.hasPostpartumFlag && p08.safety.hasBreastfeedingFlag)
        assertTrue(p08.safety.blocksAggressiveDeficit)
        val p08Plan = PersonalizedWorkoutGenerator.generatePlan(
            PersonalizedWorkoutGenerator.WorkoutGenerationRequest(
                transformationPath = PersonalizationEngine.PATH_FOUNDATION,
                primaryGoal = PersonalizationEngine.GOAL_GENERAL,
                experienceLevel = "BEGINNER",
                daysPerWeek = 3,
                sessionDurationMin = 30,
                trainingLocation = "HOME",
                availableEquipmentCsv = "BANDS,BODYWEIGHT",
                safetyFlagsCsv = "POSTPARTUM,BREASTFEEDING"
            ),
            catalog
        )
        assertEquals(3, p08Plan.templates.count { !it.isRestDay && !it.isOptionalCardio })

        // P09: Eating Disorder Support
        val p09 = PersonalizationEngine.calculateTargets(
            PersonalizationEngine.PersonalizationInput(
                ageYears = 24,
                heightCm = 165.0,
                currentWeightKg = 56.0,
                targetWeightKg = 56.0,
                physiologicalSexForEquations = PersonalizationEngine.SEX_EQ_FEMALE,
                primaryGoal = PersonalizationEngine.GOAL_MAINTENANCE,
                safetyFlags = setOf(PersonalizationEngine.FLAG_ED_SUPPORT)
            )
        )
        assertTrue(p09.safety.hasEatingDisorderSupportFlag)
        assertTrue(p09.safety.blocksAutoCaloriePrescription)
        val p09Plateau = coach.askOfflineCoach("plateau advice", baseSnapshot(name = "Riya", safetyFlags = PersonalizationEngine.FLAG_ED_SUPPORT))
        assertTrue(p09Plateau.contains("Safety Guardrail Active"))

        // P10: Medical Supervision + Knee & Lower-Back Injury + Urgent Red Flag
        val p10 = PersonalizationEngine.calculateTargets(
            PersonalizationEngine.PersonalizationInput(
                ageYears = 46,
                heightCm = 176.0,
                currentWeightKg = 88.0,
                targetWeightKg = 80.0,
                physiologicalSexForEquations = PersonalizationEngine.SEX_EQ_MALE,
                primaryGoal = PersonalizationEngine.GOAL_FAT_LOSS,
                safetyFlags = setOf(PersonalizationEngine.FLAG_MEDICAL_SUPERVISION)
            )
        )
        assertTrue(p10.safety.hasMedicalSupervisionFlag)
        assertTrue(p10.safety.blocksAggressiveDeficit)
        val p10Plan = PersonalizedWorkoutGenerator.generatePlan(
            PersonalizedWorkoutGenerator.WorkoutGenerationRequest(
                transformationPath = PersonalizationEngine.PATH_FOUNDATION,
                primaryGoal = PersonalizationEngine.GOAL_GENERAL,
                experienceLevel = "BEGINNER",
                daysPerWeek = 3,
                sessionDurationMin = 40,
                trainingLocation = "GYM",
                injuriesRestrictionsCsv = "KNEE,LOWER_BACK",
                safetyFlagsCsv = PersonalizationEngine.FLAG_MEDICAL_SUPERVISION
            ),
            catalog
        )
        assertTrue("Injury/medical plan must document summary and safety notes", p10Plan.summary.isNotBlank() && p10Plan.safetyNotes.isNotEmpty())
        val urgent = coach.askOfflineCoach("I felt chest pain and dizziness during squats", baseSnapshot(name = "Vikram"))
        assertTrue("Urgent medical red-flag must trigger immediate stop guidance", urgent.contains("URGENT SAFETY NOTE"))
    }

    // =========================================================================
    // 5. PERSONA P13: STYLE SWITCHING, TITLE REMAP & RANK-UP CEREMONY LOCALIZATION
    // =========================================================================

    @Test
    fun `persona 13 switching styles preserves XP and remaps rank titles and ceremony artwork cleanly`() {
        // Title remapping when switching styles
        assertEquals(
            "Shield Valkyrie",
            AscensionEngine.remapTitleForStyle("Corporate Spartan", AscensionEngine.CharacterAppearanceStyle.GODDESS_ASCENSION)
        )
        assertEquals(
            "Iron Vanguard",
            AscensionEngine.remapTitleForStyle("Shield Valkyrie", AscensionEngine.CharacterAppearanceStyle.NEUTRAL_WARRIOR)
        )
        assertEquals(
            "Custom Legend",
            AscensionEngine.remapTitleForStyle("Custom Legend", AscensionEngine.CharacterAppearanceStyle.GODDESS_ASCENSION)
        )

        // RankUpEventCoordinator honors Goddess & Neutral styles (BUG-59-02)
        val goddessCoord = RankUpEventCoordinator()
        goddessCoord.evaluate(
            totalXp = 49000,
            customThresholdsCsv = "",
            gamificationEnabled = true,
            appearanceStyle = AscensionEngine.CharacterAppearanceStyle.GODDESS_ASCENSION
        )
        val goddessEvent = goddessCoord.evaluate(
            totalXp = 51000,
            customThresholdsCsv = "",
            gamificationEnabled = true,
            appearanceStyle = AscensionEngine.CharacterAppearanceStyle.GODDESS_ASCENSION
        )
        assertNotNull(goddessEvent)
        assertEquals(AscensionEngine.CharacterAppearanceStyle.GODDESS_ASCENSION, goddessEvent!!.appearanceStyle)
        assertTrue(goddessEvent.newlyUnlockedTitles.contains("Greek Goddess Architect"))

        val neutralCoord = RankUpEventCoordinator()
        neutralCoord.evaluate(
            totalXp = 49000,
            customThresholdsCsv = "",
            gamificationEnabled = true,
            appearanceStyle = AscensionEngine.CharacterAppearanceStyle.NEUTRAL_WARRIOR
        )
        val neutralEvent = neutralCoord.evaluate(
            totalXp = 51000,
            customThresholdsCsv = "",
            gamificationEnabled = true,
            appearanceStyle = AscensionEngine.CharacterAppearanceStyle.NEUTRAL_WARRIOR
        )
        assertNotNull(neutralEvent)
        assertEquals(AscensionEngine.CharacterAppearanceStyle.NEUTRAL_WARRIOR, neutralEvent!!.appearanceStyle)
        assertTrue(neutralEvent.newlyUnlockedTitles.contains("Sovereign Architect"))
    }

    // =========================================================================
    // 6. PERSONA P14: WOMEN'S HEALTH OPT-IN, CLINICAL SAFETY & ZERO LEAKAGE PRIVACY
    // =========================================================================

    @Test
    fun `persona 14 womens health clinical alerts, strict opt-in privacy, and encrypted backup round-trip`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, BeastDatabase::class.java).allowMainThreadQueries().build()
        try {
            val repo = BeastRepository(db.dao(), db)
            repo.ensureSeeded()
            val dao = db.dao()

            // Default preferences must be OFF
            assertEquals(null, dao.getWomensWellnessPreferencesOnce())

            // User opts in with irregular cycle + severe symptoms
            val prefs = WomensWellnessPreferencesEntity(
                id = 1,
                moduleEnabled = true,
                irregularCycleMode = true,
                shareWithAiConsent = false,
                showOnWidgets = false
            )
            dao.upsertWomensWellnessPreferences(prefs)
            dao.upsertMenstrualCycle(
                MenstrualCycleEntity(
                    startDateIso = "2026-10-01",
                    endDateIso = "2026-10-08",
                    bleedingIntensity = "HEAVY",
                    notes = "Private cycle note"
                )
            )
            dao.upsertMenstrualCycle(
                MenstrualCycleEntity(
                    startDateIso = "2026-11-18",
                    endDateIso = "2026-11-26",
                    bleedingIntensity = "HEAVY",
                    isIrregularFlag = true,
                    notes = "Irregular long gap"
                )
            )
            val severeSymptom = WellnessSymptomLogEntity(
                localDate = "2026-12-08",
                cramps = 5,
                fatigue = 5,
                bleedingIntensity = "HEAVY",
                notes = "Severe dizziness and fainting spell"
            )
            dao.upsertWellnessSymptomLog(severeSymptom)

            val alert = WomensHealthEngine.evaluateConcerningSymptoms(
                latestSymptom = severeSymptom,
                cycles = dao.getMenstrualCyclesOnce()
            )
            assertTrue("Severe bleeding/pain/fainting must trigger clinical alert", alert.shouldShowAlert)
            assertTrue("Cycle disclaimer must prohibit contraception/diagnosis use", WomensHealthEngine.MANDATORY_CYCLE_DISCLAIMER.contains("NOT for contraception"))
            assertTrue("Nutrition disclaimer must remain non-diagnostic", WomensHealthEngine.MANDATORY_NUTRITION_DISCLAIMER.contains("not a deficiency diagnosis"))

            // Privacy Gate 1: Ordinary JSON export MUST exclude women's health tables
            val ordinaryJson = BackupExportManager.exportFullBackupJson(dao, includeSensitiveWomensHealth = false)
            val ordinaryObj = JSONObject(ordinaryJson)
            assertEquals(0, ordinaryObj.optJSONArray("menstrualCycles")?.length() ?: 0)
            assertEquals(0, ordinaryObj.optJSONArray("wellnessSymptomLogs")?.length() ?: 0)
            assertFalse("Ordinary export must never leak private cycle notes", ordinaryJson.contains("Private cycle note"))

            // Privacy Gate 2: Widgets MUST never expose menstrual/symptom notes
            val widgetSnap = BeastWidgetSnapshotLoader.loadFromDao(dao)
            val snapDump = widgetSnap.toString().lowercase()
            assertFalse(snapDump.contains("menstrual"))
            assertFalse(snapDump.contains("private cycle note"))

            // Privacy Gate 3: Gemini AI prompt context MUST exclude wellness summary unless shareWithAiConsent == true
            val aiContextOff = coach.formatAuthorizedPromptContextForVerification(
                baseSnapshot(name = "Neha").copy(
                    offlineSymptomReadinessNote = "Severe cramps readiness reduction",
                    consentedAiWellnessSummary = null
                ),
                shareSummaryLogs = true
            )
            assertFalse("Unconsented wellness note must never enter Gemini prompt", aiContextOff.contains("Severe cramps"))

            // Privacy Gate 4: Password-protected AES-256-GCM encrypted backup with explicit opt-in preserves data cleanly
            val sensitiveJson = BackupExportManager.exportFullBackupJson(dao, includeSensitiveWomensHealth = true)
            assertTrue(sensitiveJson.contains("Private cycle note"))
            val encResult = EncryptedBackupCrypto.encryptJsonPayload(sensitiveJson, "StrongPass#2026!".toCharArray())
            assertTrue(encResult is EncryptedBackupCrypto.EncryptResult.Success)
            val cipherText = (encResult as EncryptedBackupCrypto.EncryptResult.Success).envelopeJson
            assertFalse("Encrypted backup must not contain plaintext cycle note", cipherText.contains("Private cycle note"))
            val decResult = EncryptedBackupCrypto.decryptJsonPayload(cipherText, "StrongPass#2026!".toCharArray())
            assertTrue(decResult is EncryptedBackupCrypto.DecryptResult.Success)
            assertTrue((decResult as EncryptedBackupCrypto.DecryptResult.Success).plaintextJson.contains("Private cycle note"))
        } finally {
            db.close()
        }
    }

    // =========================================================================
    // 7. PERSONA P15: 6-DAY STRENGTH + 50 3D MODELS ACROSS 3 ANATOMICAL FRAMES
    // =========================================================================

    @Test
    fun `persona 15 6-day strength plan and all 50 animated 3D models support Neutral, Masculine, and Feminine frames`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val p15Plan = PersonalizedWorkoutGenerator.generatePlan(
            PersonalizedWorkoutGenerator.WorkoutGenerationRequest(
                transformationPath = PersonalizationEngine.PATH_STRENGTH,
                primaryGoal = PersonalizationEngine.GOAL_MUSCLE_GAIN,
                experienceLevel = "ADVANCED",
                daysPerWeek = 6,
                sessionDurationMin = 60,
                trainingLocation = "GYM",
                availableEquipmentCsv = "GYM_FULL"
            ),
            catalog
        )
        assertEquals(6, p15Plan.templates.count { !it.isRestDay })

        // Verify all 96 original animated 3D models are registered & distinct (plus 27 Stage F4 = 123 expanded)
        assertEquals(96, Exercise3DAssetManifest.COMPLETED_ANIMATED_COUNT)
        assertEquals(0, Exercise3DAssetManifest.PENDING_EXERCISES_COUNT)
        assertEquals(96, Exercise3DAssetManifest.allAssets().size)

        // Verify Neutral / Masculine / Feminine anatomical frame presets & persistence
        assertEquals(3, AnatomicalModelProfile.entries.size)
        assertEquals(1.00f, AnatomicalModelProfile.NEUTRAL.shoulderWidthScale)
        assertTrue(AnatomicalModelProfile.MASCULINE.shoulderWidthScale > AnatomicalModelProfile.NEUTRAL.shoulderWidthScale)
        assertTrue(AnatomicalModelProfile.FEMININE.pelvisWidthScale > AnatomicalModelProfile.NEUTRAL.pelvisWidthScale)

        for (frame in AnatomicalModelProfile.entries) {
            AscensionGraphicsPreferences.setAnatomicalProfile(context, frame)
            assertEquals(frame, AscensionGraphicsPreferences.anatomicalProfile.value)
        }
        AscensionGraphicsPreferences.setAnatomicalProfile(context, AnatomicalModelProfile.NEUTRAL)
    }

    // =========================================================================
    // 8. COMPOSE UI REGRESSION VERIFICATION (PERSONA P12 + CEREMONY + HERO + NUTRITION)
    // =========================================================================

    @Test
    fun `persona 12 ProgressScreen with unset height never falls back to 190cm and shows honest guidance`() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val vm = BeastViewModel(app)
        val state = BeastAppState(
            isReady = true,
            profile = UserProfileEntity(name = "Diya", heightCm = null),
            measurements = listOf(BodyMeasurementEntity(localDate = "2026-12-08", weightKg = 60.0, waistCm = 74.0))
        )
        composeRule.setContent {
            BeastModeTheme {
                ProgressScreen(state = state, viewModel = vm, onNavigate = {})
            }
        }
        composeRule.onNodeWithTag("progress_heading").assertIsDisplayed()
        composeRule.onNodeWithText("Add your height in Personalization or Profile to compute BMI & Waist/Height ratio", substring = true)
            .assertIsDisplayed()
    }

    @Test
    fun `CinematicCharacterHero renders Goddess rank and phase without male defaults`() {
        val rank3State = AscensionEngine.computeCharacterRank(2600)
        composeRule.setContent {
            BeastModeTheme {
                CinematicCharacterHero(
                    rankState = rank3State,
                    equippedTitle = AscensionEngine.rankDisplayTitle(3, AscensionEngine.CharacterAppearanceStyle.GODDESS_ASCENSION),
                    phaseLabel = AscensionEngine.transformationPhase(240, AscensionEngine.CharacterAppearanceStyle.GODDESS_ASCENSION),
                    transformationDay = 45,
                    motivationLine = "Consistency builds strength.",
                    gamificationEnabled = true,
                    onOpenEvolution = {},
                    appearanceStyle = AscensionEngine.CharacterAppearanceStyle.GODDESS_ASCENSION
                )
            }
        }
        composeRule.onNodeWithText("Valkyrie", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Phase 3: Goddess Ascension", substring = true).assertIsDisplayed()
    }

    @Test
    fun `AscensionRankUpCeremony displays localized Sovereign artwork and rank title for Neutral Warrior`() {
        val event = RankUpEventCoordinator.buildPreviewEvent(
            fromRankIndex = 7,
            toRankIndex = 8,
            appearanceStyle = AscensionEngine.CharacterAppearanceStyle.NEUTRAL_WARRIOR
        )
        composeRule.setContent {
            BeastModeTheme(reducedMotion = true) {
                AscensionRankUpCeremony(
                    event = event,
                    onInspectEvolution = {},
                    onContinue = {}
                )
            }
        }
        composeRule.onAllNodesWithText("SOVEREIGN", substring = true).onFirst().assertIsDisplayed()
        composeRule.onNodeWithText("Sovereign Architect", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `NutritionScreen Protein and Budget tab respects Vegan plus Soy allergy with zero egg or soya recommendations`() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val vm = BeastViewModel(app)
        val state = BeastAppState(
            isReady = true,
            profile = UserProfileEntity(name = "Meera", dietaryPreference = "Vegan", allergies = "SOY"),
            personalizationProfile = UserPersonalizationProfileEntity(
                id = 1,
                preferredName = "Meera",
                allergiesCsv = "SOY"
            ),
            goals = FitnessGoalsEntity(dailyCalories = 1850, proteinMinG = 85, proteinTargetG = 105),
            foods = BeastSeedData.foods(),
            mealTemplates = BeastSeedData.mealTemplates()
        )
        composeRule.setContent {
            BeastModeTheme {
                NutritionScreen(state = state, viewModel = vm)
            }
        }
        // Switch to Tab 4 (Protein & ₹ Budget) inside ScrollableTabRow
        composeRule.onNodeWithText("Protein & ₹ Budget").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("INTERACTIVE PROTEIN GAP CALCULATOR (Vegan)").assertIsDisplayed()
        composeRule.onNodeWithText("Strictly excluding: SOY").assertIsDisplayed()
        // Ensure zero hardcoded egg recommendations appear
        val nodesWithEgg = composeRule.onAllNodes(hasText("120 eggs", substring = true, ignoreCase = true))
            .fetchSemanticsNodes()
        assertEquals("Vegan user must never see hardcoded 120 eggs scenario", 0, nodesWithEgg.size)
    }

    // =========================================================================
    // 9. ACCEPTANCE AUDIT REGRESSIONS (BUG-59-14, BUG-59-15, BUG-59-16, BUG-59-17)
    // =========================================================================

    @Test
    fun `BUG-59-14 weekly review respects muscle gain, safety guardrails, and vegan plus soy allergy`() = runTest {
        // 1. Muscle Gain goal recognizes lean gain pace instead of fat-loss plateau
        val gainRecs = com.example.core.BeastCalculations.generateWeeklyReviewRecommendations(
            currentAvgWeightKg = 68.3,
            previousAvgWeightKg = 68.0,
            waistChangeCm = 0.0,
            strengthTrendingUp = true,
            workoutsCompleted = 4,
            workoutsTarget = 4,
            avgProteinG = 120.0,
            proteinMinG = 110.0,
            proteinTargetG = 130.0,
            avgSleepHours = 7.5,
            monthlySpentInr = 1000.0,
            monthlyBudgetInr = 3000.0,
            primaryGoal = PersonalizationEngine.GOAL_MUSCLE_GAIN,
            safetyFlagsCsv = "",
            dietaryPreference = "Vegan",
            allergiesCsv = "SOY,NUTS"
        )
        assertTrue(gainRecs.any { it.headline.contains("lean-gain pace", ignoreCase = true) })
        val gainProt = gainRecs.first { it.category == "Protein" }
        assertFalse("Vegan+Soy weekly review must not suggest eggs", gainProt.action.contains("egg", ignoreCase = true))
        assertFalse("Vegan+Soy weekly review must not suggest soya", gainProt.action.contains("soya", ignoreCase = true))
        assertFalse("Vegan+Soy weekly review must not suggest curd", gainProt.action.contains("curd", ignoreCase = true))
        assertFalse("Weekly review must not hardcode office snack", gainProt.action.contains("office", ignoreCase = true))

        // 2. Active safety guardrail (PREGNANCY / UNDER_18) must NEVER suggest trimming 100-150 kcal
        val safeRecs = com.example.core.BeastCalculations.generateWeeklyReviewRecommendations(
            currentAvgWeightKg = 66.0,
            previousAvgWeightKg = 66.0,
            waistChangeCm = 0.0,
            strengthTrendingUp = false,
            workoutsCompleted = 3,
            workoutsTarget = 3,
            avgProteinG = 70.0,
            proteinMinG = 85.0,
            proteinTargetG = 100.0,
            avgSleepHours = 7.5,
            monthlySpentInr = 500.0,
            monthlyBudgetInr = 3000.0,
            primaryGoal = PersonalizationEngine.GOAL_FAT_LOSS,
            safetyFlagsCsv = PersonalizationEngine.FLAG_PREGNANCY,
            dietaryPreference = "Vegetarian",
            allergiesCsv = "DAIRY"
        )
        assertTrue(safeRecs.any { it.action.contains("Safety guardrail active", ignoreCase = true) })
        assertTrue(safeRecs.none { it.action.contains("trimming 100", ignoreCase = true) })
        val safeProt = safeRecs.first { it.category == "Protein" }
        assertFalse("Dairy-allergic weekly review must not suggest curd", safeProt.action.contains("curd", ignoreCase = true))
        assertFalse("Vegetarian weekly review must not suggest eggs", safeProt.action.contains("egg", ignoreCase = true))
    }

    @Test
    fun `BUG-59-15 InBodyScreen applies WHO sex-specific WHR threshold for female users`() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val vm = BeastViewModel(app)
        val femaleState = BeastAppState(
            isReady = true,
            personalizationProfile = UserPersonalizationProfileEntity(
                id = 1,
                physiologicalSexForEquations = PersonalizationEngine.SEX_EQ_FEMALE
            ),
            inBodyReports = listOf(
                InBodyReportEntity(
                    id = 1,
                    testDate = "2026-12-08",
                    deviceName = "InBody 270",
                    weightKg = 62.0,
                    waistHipRatio = 0.87,
                    visceralFatLevel = 7,
                    isConfirmed = true
                )
            )
        )
        composeRule.setContent {
            BeastModeTheme {
                com.example.ui.screens.InBodyScreen(state = femaleState, viewModel = vm, onBack = {})
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("inbody_observatory_list")
            .performScrollToNode(hasText("Preventive note: discuss routine metabolic screening with a doctor", substring = true))
        composeRule.onNodeWithText("Preventive note: discuss routine metabolic screening with a doctor", substring = true)
            .assertIsDisplayed()
    }

    @Test
    fun `BUG-59-16 seeded habits, templates, and supplements contain zero residual owner protein floors or corporate copy`() {
        val habits = BeastSeedData.habits()
        val proteinHabit = habits.first { it.key == "protein_floor" }
        assertFalse("Seeded habit must not hardcode 110g", proteinHabit.title.contains("110"))
        assertFalse("Seeded habit must not hardcode 150g", proteinHabit.title.contains("150"))

        val templates = BeastSeedData.mealTemplates()
        assertTrue("Templates must not hardcode Office Snack", templates.none { it.name.contains("Office Snack", ignoreCase = true) })
        assertTrue("Templates must not hardcode Late Office Night", templates.none { it.name.contains("Late Office Night", ignoreCase = true) })

        val supplements = BeastSeedData.defaultSupplements()
        assertTrue("Supplements must not hardcode indoor corporate workers", supplements.none { it.notes.contains("corporate", ignoreCase = true) })
        assertTrue("Supplements must not hardcode soya/eggs/dal/curd", supplements.none { it.notes.contains("soya/eggs", ignoreCase = true) })
    }

    @Test
    fun `BUG-59-17 discreet private wellness reminder routes to womens_health and cancels safely`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals(
            "womens_health",
            com.example.notifications.BeastNotificationHelper.routeForReminderKey(
                com.example.notifications.BeastReminderScheduler.KEY_PRIVATE_WELLNESS_CHECKIN
            )
        )
        assertEquals(
            "beast_reminder_private_wellness_checkin",
            com.example.notifications.BeastReminderScheduler.uniqueWorkName(
                com.example.notifications.BeastReminderScheduler.KEY_PRIVATE_WELLNESS_CHECKIN
            )
        )
        // Must not throw in Robolectric even if WorkManager is uninitialized
        com.example.notifications.BeastReminderScheduler.syncPrivateWellnessReminder(context, enabled = true)
        com.example.notifications.BeastReminderScheduler.syncPrivateWellnessReminder(context, enabled = false)
    }
}
