package com.example

import com.example.core.AscensionEngine
import com.example.core.PersonalizationEngine
import com.example.core.PersonalizedNutritionEngine
import com.example.core.PersonalizedWorkoutGenerator
import com.example.core.WomensHealthEngine
import com.example.data.ai.BeastCoachEngine
import com.example.data.ai.CoachContextSnapshot
import com.example.data.db.BeastSeedData
import com.example.data.db.BodyMeasurementEntity
import com.example.data.db.FitnessGoalsEntity
import com.example.data.db.MenstrualCycleEntity
import com.example.data.db.WellnessSymptomLogEntity
import com.example.data.db.WomensWellnessPreferencesEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Phase 5.5 — Comprehensive JVM Unit Test Suite.
 *
 * Covers:
 * - 12 distinct synthetic user profiles across PersonalizationEngine, PersonalizedWorkoutGenerator,
 *   PersonalizedNutritionEngine, WomensHealthEngine, AscensionEngine, and BeastCoachEngine
 * - Exact Mifflin-St Jeor BMR separation (MALE +5, FEMALE -161, UNSPECIFIED midpoint -78)
 * - Gender identity independence from BMR equation input and transformation paths
 * - Adult-only (<18) and clinical safety guardrails (pregnancy, breastfeeding, postpartum, ED, medical)
 * - Strict dietary preference and allergy exclusions across foods & meal templates
 * - Injury-aware and prenatal/postpartum-safe workout generation across 2..6 days & Gym/Home
 * - Symptom-driven women's health recommendations (NEVER auto-restricted purely by predicted cycle phase)
 * - Irregular cycle wider uncertainty windows & mandatory non-contraception/non-diagnostic disclaimers
 * - Inclusive Character Evolution XP parity across God Ascension, Goddess Ascension, Neutral Warrior
 * - Strict Gemini AI prompt exclusion of menstrual/reproductive wellness data unless separately consented
 */
class Phase55PersonalizationUnitTest {

    private val seedExercises = BeastSeedData.exercises()
    private val seedFoods = BeastSeedData.foods()
    private val seedMeals = BeastSeedData.mealTemplates()
    private val coach = BeastCoachEngine()

    @Test
    fun `mifflin st jeor equations separate physiological sex from gender identity with exact math`() {
        // 30y, 175 cm, 75 kg -> base = 10*75 + 6.25*175 - 5*30 = 750 + 1093.75 - 150 = 1693.75
        val maleRef = PersonalizationEngine.calculateTargets(
            PersonalizationEngine.PersonalizationInput(
                ageYears = 30,
                heightCm = 175.0,
                currentWeightKg = 75.0,
                targetWeightKg = 75.0,
                physiologicalSexForEquations = PersonalizationEngine.SEX_EQ_MALE,
                genderIdentity = "MALE",
                primaryGoal = PersonalizationEngine.GOAL_MAINTENANCE
            )
        )
        val femaleRef = PersonalizationEngine.calculateTargets(
            PersonalizationEngine.PersonalizationInput(
                ageYears = 30,
                heightCm = 175.0,
                currentWeightKg = 75.0,
                targetWeightKg = 75.0,
                physiologicalSexForEquations = PersonalizationEngine.SEX_EQ_FEMALE,
                genderIdentity = "FEMALE",
                primaryGoal = PersonalizationEngine.GOAL_MAINTENANCE
            )
        )
        val unspecifiedAsMale = PersonalizationEngine.calculateTargets(
            PersonalizationEngine.PersonalizationInput(
                ageYears = 30,
                heightCm = 175.0,
                currentWeightKg = 75.0,
                targetWeightKg = 75.0,
                physiologicalSexForEquations = PersonalizationEngine.SEX_EQ_UNSPECIFIED,
                genderIdentity = "MALE",
                primaryGoal = PersonalizationEngine.GOAL_MAINTENANCE
            )
        )
        val unspecifiedAsNonBinary = PersonalizationEngine.calculateTargets(
            PersonalizationEngine.PersonalizationInput(
                ageYears = 30,
                heightCm = 175.0,
                currentWeightKg = 75.0,
                targetWeightKg = 75.0,
                physiologicalSexForEquations = PersonalizationEngine.SEX_EQ_UNSPECIFIED,
                genderIdentity = "NON_BINARY",
                primaryGoal = PersonalizationEngine.GOAL_MAINTENANCE
            )
        )

        assertEquals(1699, maleRef.bmrKcal) // 1693.75 + 5 = 1698.75 -> 1699
        assertEquals(1533, femaleRef.bmrKcal) // 1693.75 - 161 = 1532.75 -> 1533
        assertEquals(1616, unspecifiedAsMale.bmrKcal) // 1693.75 - 78 = 1615.75 -> 1616
        assertEquals(
            "Gender identity must NEVER alter BMR when physiological equation sex is UNSPECIFIED",
            unspecifiedAsMale.bmrKcal,
            unspecifiedAsNonBinary.bmrKcal
        )
        assertNotNull(maleRef.bmi)
        assertTrue(maleRef.bmiLimitationNote.contains("muscle", ignoreCase = true))
    }

    @Test
    fun `profile 01 male greek god 5-day gym eggetarian fat loss produces safe deficit and 5 lifting days`() {
        val calc = PersonalizationEngine.calculateTargets(
            PersonalizationEngine.PersonalizationInput(
                ageYears = 29,
                heightCm = 182.0,
                currentWeightKg = 94.0,
                targetWeightKg = 82.0,
                physiologicalSexForEquations = PersonalizationEngine.SEX_EQ_MALE,
                genderIdentity = "MALE",
                occupationActivityLevel = "SEDENTARY",
                trainingDaysPerWeek = 5,
                experienceLevel = "INTERMEDIATE",
                primaryGoal = PersonalizationEngine.GOAL_FAT_LOSS
            )
        )
        assertFalse(calc.safety.blocksAutoCaloriePrescription)
        assertTrue(calc.recommendedCalories < calc.tdeeKcal)
        assertTrue(calc.recommendedCalories >= 1500)
        assertTrue(calc.proteinTargetG in 130..200)

        val plan = PersonalizedWorkoutGenerator.generatePlan(
            PersonalizedWorkoutGenerator.WorkoutGenerationRequest(
                transformationPath = PersonalizationEngine.PATH_GREEK_GOD,
                primaryGoal = PersonalizationEngine.GOAL_FAT_LOSS,
                experienceLevel = "INTERMEDIATE",
                daysPerWeek = 5,
                trainingLocation = "GYM",
                availableEquipmentCsv = "GYM_FULL",
                musclePrioritiesCsv = "UPPER_BODY"
            ),
            seedExercises
        )
        assertEquals(5, plan.templates.count { !it.isRestDay && !it.isOptionalCardio })

        val allowedFoods = PersonalizedNutritionEngine.filterFoods(seedFoods, "Eggetarian", "")
        assertTrue(allowedFoods.any { it.name.contains("egg", ignoreCase = true) })
        assertTrue(allowedFoods.none { it.name.contains("chicken", ignoreCase = true) })
    }

    @Test
    fun `profile 02 female goddess ascension 4-day glute priority vegetarian with opt-in regular cycle`() {
        val calc = PersonalizationEngine.calculateTargets(
            PersonalizationEngine.PersonalizationInput(
                ageYears = 27,
                heightCm = 164.0,
                currentWeightKg = 63.0,
                targetWeightKg = 59.0,
                physiologicalSexForEquations = PersonalizationEngine.SEX_EQ_FEMALE,
                genderIdentity = "FEMALE",
                occupationActivityLevel = "LIGHT",
                trainingDaysPerWeek = 4,
                experienceLevel = "INTERMEDIATE",
                primaryGoal = PersonalizationEngine.GOAL_RECOMP
            )
        )
        assertFalse(calc.isInformationalOnly)
        assertTrue(calc.recommendedCalories >= 1200)
        assertTrue(calc.proteinTargetG >= 95)

        val plan = PersonalizedWorkoutGenerator.generatePlan(
            PersonalizedWorkoutGenerator.WorkoutGenerationRequest(
                transformationPath = PersonalizationEngine.PATH_GODDESS,
                primaryGoal = PersonalizationEngine.GOAL_RECOMP,
                daysPerWeek = 4,
                trainingLocation = "GYM",
                availableEquipmentCsv = "GYM_FULL",
                musclePrioritiesCsv = "LOWER_GLUTES"
            ),
            seedExercises
        )
        assertEquals(4, plan.templates.count { !it.isRestDay && !it.isOptionalCardio })
        assertTrue(plan.templates.any { it.exercisesJson.contains("romanian_deadlift") || it.exercisesJson.contains("hip") || it.exercisesJson.contains("split_squat") })

        val cycles = listOf(
            MenstrualCycleEntity(startDateIso = "2026-09-01", endDateIso = "2026-09-05"),
            MenstrualCycleEntity(startDateIso = "2026-09-29", endDateIso = "2026-10-03"),
            MenstrualCycleEntity(startDateIso = "2026-10-27", endDateIso = "2026-10-31")
        )
        val analysis = WomensHealthEngine.analyzeCycles(
            cycles = cycles,
            prefs = WomensWellnessPreferencesEntity(moduleEnabled = true),
            todayIso = "2026-11-10"
        )
        assertEquals(28, analysis.averageCycleLengthDays)
        assertFalse(analysis.isIrregularPattern)
        assertTrue(analysis.disclaimer.contains("NOT for contraception", ignoreCase = true))
        assertEquals("2026-11-24", analysis.estimatedNextStartIso)

        val vegFoods = PersonalizedNutritionEngine.filterFoods(seedFoods, "Vegetarian", "")
        assertTrue(vegFoods.none { it.name.contains("egg", ignoreCase = true) })
        assertTrue(vegFoods.none { it.name.contains("chicken", ignoreCase = true) })
    }

    @Test
    fun `profile 03 female athlete 5-day non-veg irregular cycle widens uncertainty window`() {
        val cycles = listOf(
            MenstrualCycleEntity(startDateIso = "2026-07-01"),
            MenstrualCycleEntity(startDateIso = "2026-08-05"), // 35d
            MenstrualCycleEntity(startDateIso = "2026-08-29"), // 24d -> spread 11d >= 8 -> irregular!
            MenstrualCycleEntity(startDateIso = "2026-10-09")  // 41d
        )
        val analysis = WomensHealthEngine.analyzeCycles(
            cycles = cycles,
            prefs = WomensWellnessPreferencesEntity(moduleEnabled = true, irregularCycleMode = true),
            todayIso = "2026-10-20"
        )
        assertTrue(analysis.isIrregularPattern)
        assertTrue(analysis.statusSummary.contains("Irregular-cycle mode", ignoreCase = true))
        assertNotNull(analysis.estimatedWindowStartIso)
        assertNotNull(analysis.estimatedWindowEndIso)
    }

    @Test
    fun `profile 04 male home dumbbell-only vegan with soy and peanut allergies strictly excludes allergens`() {
        val plan = PersonalizedWorkoutGenerator.generatePlan(
            PersonalizedWorkoutGenerator.WorkoutGenerationRequest(
                transformationPath = PersonalizationEngine.PATH_FAT_LOSS_RECOMP,
                primaryGoal = PersonalizationEngine.GOAL_FAT_LOSS,
                daysPerWeek = 3,
                trainingLocation = "HOME",
                availableEquipmentCsv = "DUMBBELLS,BODYWEIGHT",
                musclePrioritiesCsv = "BALANCED"
            ),
            seedExercises
        )
        assertEquals(3, plan.templates.count { !it.isRestDay && !it.isOptionalCardio })
        // Must not schedule cable or machine-only exercises in home dumbbell setup
        val allJson = plan.templates.joinToString(" ") { it.exercisesJson }
        assertFalse(allJson.contains("lat_pulldown"))
        assertFalse(allJson.contains("leg_press_hack_squat"))

        val allowedFoods = PersonalizedNutritionEngine.filterFoods(seedFoods, "Vegan", "SOY,NUTS")
        assertTrue(allowedFoods.isNotEmpty())
        allowedFoods.forEach { food ->
            val lower = "${food.name} ${food.category}".lowercase()
            assertFalse("Vegan must exclude milk/paneer/curd/whey: ${food.name}", lower.contains("paneer") || lower.contains("curd") || lower.contains("milk") || lower.contains("whey"))
            assertFalse("Vegan must exclude eggs: ${food.name}", lower.contains("egg"))
            assertFalse("Vegan must exclude meat: ${food.name}", lower.contains("chicken") || lower.contains("fish"))
            assertFalse("Soy allergy must exclude soy/tofu: ${food.name}", lower.contains("soya") || lower.contains("tofu"))
            assertFalse("Nut allergy must exclude peanuts/almonds: ${food.name}", lower.contains("peanut") || lower.contains("almond"))
        }

        val mealTemplates = PersonalizedNutritionEngine.filterMealTemplates(seedMeals, "Vegan", "SOY,NUTS")
        mealTemplates.forEach { mt ->
            val lower = "${mt.name} ${mt.itemsJson}".lowercase()
            assertFalse(lower.contains("soya") || lower.contains("egg") || lower.contains("paneer") || lower.contains("peanut"))
        }
    }

    @Test
    fun `profile 05 female beginner 2-day bodyweight postpartum blocks aggressive deficit and spinal flexion`() {
        val calc = PersonalizationEngine.calculateTargets(
            PersonalizationEngine.PersonalizationInput(
                ageYears = 31,
                heightCm = 160.0,
                currentWeightKg = 70.0,
                targetWeightKg = 60.0,
                physiologicalSexForEquations = PersonalizationEngine.SEX_EQ_FEMALE,
                genderIdentity = "FEMALE",
                trainingDaysPerWeek = 2,
                experienceLevel = "BEGINNER",
                primaryGoal = PersonalizationEngine.GOAL_FAT_LOSS,
                safetyFlags = setOf(PersonalizationEngine.FLAG_POSTPARTUM)
            )
        )
        assertTrue(calc.safety.hasPostpartumFlag)
        assertTrue(calc.safety.blocksAggressiveDeficit)
        assertTrue(calc.safety.banners.any { it.contains("postpartum", ignoreCase = true) })
        // Must not prescribe a steep >250 kcal deficit during postpartum
        assertTrue(calc.tdeeKcal - calc.recommendedCalories <= 250)

        val plan = PersonalizedWorkoutGenerator.generatePlan(
            PersonalizedWorkoutGenerator.WorkoutGenerationRequest(
                transformationPath = PersonalizationEngine.PATH_FOUNDATION,
                daysPerWeek = 2,
                trainingLocation = "HOME",
                availableEquipmentCsv = "BODYWEIGHT",
                safetyFlagsCsv = PersonalizationEngine.FLAG_POSTPARTUM
            ),
            seedExercises
        )
        assertEquals(2, plan.templates.count { !it.isRestDay && !it.isOptionalCardio })
        assertTrue(plan.safetyNotes.isNotEmpty())
        assertTrue(plan.excludedExerciseIds.contains("cable_crunch"))
    }

    @Test
    fun `profile 06 male strength 6-day ppl non-veg lean surplus sets surplus above tdee`() {
        val calc = PersonalizationEngine.calculateTargets(
            PersonalizationEngine.PersonalizationInput(
                ageYears = 25,
                heightCm = 178.0,
                currentWeightKg = 72.0,
                targetWeightKg = 80.0,
                physiologicalSexForEquations = PersonalizationEngine.SEX_EQ_MALE,
                genderIdentity = "MALE",
                occupationActivityLevel = "MODERATE",
                trainingDaysPerWeek = 6,
                experienceLevel = "ADVANCED",
                primaryGoal = PersonalizationEngine.GOAL_MUSCLE_GAIN
            )
        )
        assertTrue("Muscle gain surplus must exceed TDEE", calc.recommendedCalories > calc.tdeeKcal)
        assertTrue(calc.recommendedCalories - calc.tdeeKcal in 150..350)

        val plan = PersonalizedWorkoutGenerator.generatePlan(
            PersonalizedWorkoutGenerator.WorkoutGenerationRequest(
                transformationPath = PersonalizationEngine.PATH_STRENGTH,
                primaryGoal = PersonalizationEngine.GOAL_STRENGTH,
                experienceLevel = "ADVANCED",
                daysPerWeek = 6,
                trainingLocation = "GYM",
                availableEquipmentCsv = "GYM_FULL",
                musclePrioritiesCsv = "STRENGTH_COMPOUNDS"
            ),
            seedExercises
        )
        assertEquals(6, plan.templates.count { !it.isRestDay && !it.isOptionalCardio })
    }

    @Test
    fun `profile 07 non-binary neutral warrior 3-day recomp uses midpoint bmr and sovereign titles`() {
        val calc = PersonalizationEngine.calculateTargets(
            PersonalizationEngine.PersonalizationInput(
                ageYears = 28,
                heightCm = 170.0,
                currentWeightKg = 70.0,
                targetWeightKg = 68.0,
                physiologicalSexForEquations = PersonalizationEngine.SEX_EQ_UNSPECIFIED,
                genderIdentity = "NON_BINARY",
                trainingDaysPerWeek = 3,
                primaryGoal = PersonalizationEngine.GOAL_RECOMP
            )
        )
        assertTrue(calc.equationLabel.contains("Midpoint", ignoreCase = true))
        assertEquals("Vanguard", AscensionEngine.rankDisplayName(3, AscensionEngine.CharacterAppearanceStyle.NEUTRAL_WARRIOR))
        assertEquals("Sovereign", AscensionEngine.rankDisplayName(8, AscensionEngine.CharacterAppearanceStyle.NEUTRAL_WARRIOR))
        assertEquals("Eternal Legacy", AscensionEngine.rankDisplayName(9, AscensionEngine.CharacterAppearanceStyle.NEUTRAL_WARRIOR))
    }

    @Test
    fun `profile 08 female pcos endometriosis with severe cramps and fatigue gets streak-free rest recommendation`() {
        val severeSymptom = WellnessSymptomLogEntity(
            localDate = "2026-12-06",
            cramps = 4,
            fatigue = 4,
            energyLevel = 2,
            bleedingIntensity = "HEAVY"
        )
        val prefs = WomensWellnessPreferencesEntity(
            moduleEnabled = true,
            trackPcos = true,
            trackEndometriosis = true
        )
        val rec = WomensHealthEngine.buildAdaptiveTrainingRecommendation(severeSymptom, prefs)
        assertEquals("REST", rec.suggestedMode)
        assertEquals(-100, rec.volumeAdjustmentPct)
        assertTrue(rec.isSymptomDriven)
        assertTrue(rec.streakPenaltyFree)

        val guides = WomensHealthEngine.wellnessSupportGuides(prefs)
        assertTrue(guides.any { it.id == "pcos" })
        assertTrue(guides.any { it.id == "endometriosis" })
        assertTrue(WomensHealthEngine.nutritionEducationTopics(prefs).size >= 5)
    }

    @Test
    fun `profile 09 under-18 teenager blocks automatic calorie deficit prescription`() {
        val calc = PersonalizationEngine.calculateTargets(
            PersonalizationEngine.PersonalizationInput(
                ageYears = 16,
                heightCm = 166.0,
                currentWeightKg = 62.0,
                targetWeightKg = 54.0,
                physiologicalSexForEquations = PersonalizationEngine.SEX_EQ_FEMALE,
                primaryGoal = PersonalizationEngine.GOAL_FAT_LOSS
            )
        )
        assertTrue(calc.safety.isUnder18)
        assertTrue(calc.safety.blocksAutoCaloriePrescription)
        assertTrue(calc.isInformationalOnly)
        assertTrue("Under-18 must stay at non-deficit maintenance estimate (rounded to 50 kcal)", abs(calc.recommendedCalories - calc.tdeeKcal) <= 25)
        assertTrue(calc.safety.banners.any { it.contains("18", ignoreCase = true) })
    }

    @Test
    fun `profile 10 pregnant user blocks calorie deficit and enables prenatal workout safety`() {
        val calc = PersonalizationEngine.calculateTargets(
            PersonalizationEngine.PersonalizationInput(
                ageYears = 30,
                heightCm = 165.0,
                currentWeightKg = 68.0,
                targetWeightKg = 60.0,
                physiologicalSexForEquations = PersonalizationEngine.SEX_EQ_FEMALE,
                primaryGoal = PersonalizationEngine.GOAL_FAT_LOSS,
                safetyFlags = setOf(PersonalizationEngine.FLAG_PREGNANCY)
            )
        )
        assertTrue(calc.safety.hasPregnancyFlag)
        assertTrue(calc.safety.blocksAutoCaloriePrescription)
        assertTrue(calc.isInformationalOnly)
        assertTrue("Pregnancy guardrail must stay at non-deficit maintenance estimate (rounded to 50 kcal)", abs(calc.recommendedCalories - calc.tdeeKcal) <= 25)

        val rec = WomensHealthEngine.buildAdaptiveTrainingRecommendation(
            latestSymptom = null,
            prefs = WomensWellnessPreferencesEntity(moduleEnabled = true, pregnancySafetyMode = true)
        )
        assertEquals("BUSY", rec.suggestedMode)
        assertTrue(rec.headline.contains("Prenatal", ignoreCase = true))
    }

    @Test
    fun `profile 11 eating disorder support flag blocks deficit and hides weight milestones`() {
        val calc = PersonalizationEngine.calculateTargets(
            PersonalizationEngine.PersonalizationInput(
                ageYears = 24,
                heightCm = 168.0,
                currentWeightKg = 58.0,
                targetWeightKg = 50.0,
                physiologicalSexForEquations = PersonalizationEngine.SEX_EQ_FEMALE,
                primaryGoal = PersonalizationEngine.GOAL_FAT_LOSS,
                safetyFlags = setOf(PersonalizationEngine.FLAG_ED_SUPPORT)
            )
        )
        assertTrue(calc.safety.hasEatingDisorderSupportFlag)
        assertTrue(calc.safety.blocksAutoCaloriePrescription)
        assertTrue(calc.isInformationalOnly)
        assertEquals("", calc.suggestedMilestonesCsv)
    }

    @Test
    fun `profile 12 female user with zero symptoms never gets auto-restricted purely by cycle phase`() {
        val mildOrNoSymptom = WellnessSymptomLogEntity(
            localDate = "2026-12-06",
            cramps = 0,
            fatigue = 1,
            headache = 0,
            bloating = 1,
            energyLevel = 5,
            sleepQuality = 4,
            stressLevel = 2,
            bleedingIntensity = "LIGHT"
        )
        val rec = WomensHealthEngine.buildAdaptiveTrainingRecommendation(
            latestSymptom = mildOrNoSymptom,
            prefs = WomensWellnessPreferencesEntity(moduleEnabled = true)
        )
        assertEquals("BEAST", rec.suggestedMode)
        assertEquals(0, rec.volumeAdjustmentPct)
        assertTrue(rec.isSymptomDriven)

        // Also verify weight fluctuation reassurance calmly explains water shifts
        val measurements = listOf(
            BodyMeasurementEntity(localDate = "2026-12-06", weightKg = 63.4),
            BodyMeasurementEntity(localDate = "2026-12-03", weightKg = 62.3)
        )
        val insight = WomensHealthEngine.buildWeightFluctuationInsight(
            measurements = measurements,
            cycles = emptyList(),
            symptomLogs = listOf(mildOrNoSymptom),
            todayIso = "2026-12-06"
        )
        assertTrue(insight.showCycleContextNote)
        assertTrue(insight.message.contains("water", ignoreCase = true))
    }

    @Test
    fun `inclusive character evolution preserves identical xp thresholds across all three styles`() {
        val styles = AscensionEngine.CharacterAppearanceStyle.entries
        assertEquals(3, styles.size)
        assertEquals(10, AscensionEngine.defaultRankSpecs.size)

        // Verify rank index 3 and 8 display names are distinct & inclusive while XP thresholds remain identical
        assertEquals("Spartan", AscensionEngine.rankDisplayName(3, AscensionEngine.CharacterAppearanceStyle.GOD_ASCENSION))
        assertEquals("Valkyrie", AscensionEngine.rankDisplayName(3, AscensionEngine.CharacterAppearanceStyle.GODDESS_ASCENSION))
        assertEquals("Vanguard", AscensionEngine.rankDisplayName(3, AscensionEngine.CharacterAppearanceStyle.NEUTRAL_WARRIOR))

        assertEquals("Greek God", AscensionEngine.rankDisplayName(8, AscensionEngine.CharacterAppearanceStyle.GOD_ASCENSION))
        assertEquals("Greek Goddess", AscensionEngine.rankDisplayName(8, AscensionEngine.CharacterAppearanceStyle.GODDESS_ASCENSION))
        assertEquals("Sovereign", AscensionEngine.rankDisplayName(8, AscensionEngine.CharacterAppearanceStyle.NEUTRAL_WARRIOR))

        // Verify identical rank evaluation for 50,000 XP regardless of style
        val eval = AscensionEngine.computeCharacterRank(totalXp = 50_000, customThresholdsCsv = "")
        assertEquals(8, eval.currentRank.index)
        assertEquals(9, eval.currentRank.level)
    }

    @Test
    fun `progress adjustment is strictly advisory and requires explicit user confirmation`() {
        val today = "2026-12-21"
        val measurements = (0..20).map { offset ->
            val date = java.time.LocalDate.parse(today).minusDays(offset.toLong()).toString()
            BodyMeasurementEntity(localDate = date, weightKg = 74.0) // flat 21d plateau
        }
        val foodLogs = (0 until 12).map { offset ->
            val date = java.time.LocalDate.parse(today).minusDays(offset.toLong()).toString()
            com.example.data.db.FoodLogEntity(
                localDate = date,
                mealCategory = "Lunch",
                foodId = "dal_cooked",
                foodName = "Daily Meals",
                quantityAmount = 1.0,
                unitLabel = "day",
                gramsEquivalent = 500.0,
                isRawEntry = false,
                kcal = 2050.0,
                proteinG = 120.0,
                carbsG = 230.0,
                fatG = 65.0,
                fibreG = 30.0
            )
        }
        val suggestion = PersonalizationEngine.evaluateProgressAdjustment(
            profile = com.example.data.db.UserProfileEntity(age = 28, heightCm = 166.0),
            personalization = com.example.data.db.UserPersonalizationProfileEntity(
                primaryGoal = PersonalizationEngine.GOAL_FAT_LOSS,
                physiologicalSexForEquations = PersonalizationEngine.SEX_EQ_FEMALE
            ),
            goals = FitnessGoalsEntity(dailyCalories = 2100),
            measurements = measurements,
            foodLogs = foodLogs,
            sessions = emptyList(),
            sleepLogs = emptyList(),
            todayIso = today
        )
        assertTrue(suggestion.requiresExplicitConfirmation)
        assertTrue(suggestion.shouldSuggestAdjustment)
        assertTrue(abs(suggestion.deltaKcal) <= 150)
        assertTrue(suggestion.suggestedCalories >= 1200)
    }

    @Test
    fun `gemini prompt context strictly excludes menstrual and wellness data unless separately consented`() {
        val snapshotWithoutConsent = CoachContextSnapshot(
            userName = "Priya",
            todayCalories = 1650.0,
            calorieTarget = 1850,
            todayProteinG = 85.0,
            proteinMinG = 95,
            proteinTargetG = 115,
            todayWaterMl = 2200,
            waterTargetMl = 2500,
            todaySteps = 8200,
            stepsTarget = 8000,
            recentAvgSleepHours = 7.5,
            latestWeightKg = 62.0,
            rolling7dWeightKg = 61.9,
            prev7dWeightKg = 62.2,
            latestWaistCm = 74.0,
            workoutsThisWeek = 3,
            workoutsTarget = 4,
            disciplineScore = 84,
            disciplineLabel = "Strong",
            monthSpentInr = 1200.0,
            monthlyBudgetInr = 3000.0,
            disposableIncomeInr = 15000.0,
            latestVisceralFat = null,
            latestWhr = null,
            prCount = 4,
            isFirstTwoWeeksRampUp = false,
            transformationPath = PersonalizationEngine.PATH_GODDESS,
            primaryGoal = PersonalizationEngine.GOAL_RECOMP,
            dietaryPreference = "Vegan",
            allergiesCsv = "SOY,NUTS",
            trainingLocation = "HOME",
            offlineSymptomReadinessNote = "Cramps 4/5 — Penalty-Free Rest",
            consentedAiWellnessSummary = null
        )

        val promptNoConsent = coach.formatAuthorizedPromptContextForVerification(snapshotWithoutConsent, shareSummaryLogs = true)
        assertFalse("Gemini prompt MUST NOT contain offline symptom note without consent", promptNoConsent.contains("Cramps", ignoreCase = true))
        assertFalse("Gemini prompt MUST NOT mention wellness summary without consent", promptNoConsent.contains("Wellness", ignoreCase = true))
        assertTrue(promptNoConsent.contains("Vegan"))
        assertTrue(promptNoConsent.contains("SOY,NUTS"))

        val promptWithConsent = coach.formatAuthorizedPromptContextForVerification(
            snapshotWithoutConsent.copy(consentedAiWellnessSummary = "User-consented readiness: high fatigue today"),
            shareSummaryLogs = true
        )
        assertTrue(promptWithConsent.contains("User-consented readiness"))

        // Offline coach respects vegan + soy/nut allergy (never tells a vegan to eat eggs/soya)
        val offlineProteinReply = coach.askOfflineCoach("How much remaining protein do I need today?", snapshotWithoutConsent)
        assertFalse("Vegan offline coach must not suggest eggs", offlineProteinReply.contains("eggs", ignoreCase = true))
        assertFalse("Soy-allergic offline coach must not suggest soya", offlineProteinReply.contains("soya", ignoreCase = true))
    }
}
