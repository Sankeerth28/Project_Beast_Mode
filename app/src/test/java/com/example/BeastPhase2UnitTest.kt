package com.example

import com.example.core.BeastCalculations
import com.example.data.ai.BeastCoachEngine
import com.example.data.ai.CoachContextSnapshot
import com.example.data.db.AppSettingsEntity
import com.example.data.db.BeastSeedData
import com.example.data.db.FoodLogEntity
import com.example.data.db.RecipeEntity
import com.example.data.db.UserProfileEntity
import com.example.notifications.BeastReminderScheduler
import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar

/**
 * Pure JVM unit tests for Phase 2 Production Readiness verification:
 * - Complete 5-Day Greek God program + 3-Day Fallback verification
 * - Indian food database anchor macros & raw/cooked conversions
 * - Historical food log immutability & recipe macro math
 * - Progressive overload increase, sleep-shield hold, and 2-session decline detection
 * - Native WorkManager reminder delay calculations across DAILY/WEEKLY/MONTHLY
 * - Offline Beast Coach deterministic responses
 * - Privacy & AI-off-by-default invariants
 */
class BeastPhase2UnitTest {

    @Test
    fun greekGodFiveDayProgram_matchesSpecAndIncludesFallback() {
        val programs = BeastSeedData.programs()
        assertTrue(programs.any { it.id == "greek_god_5day" && it.daysPerWeek == 5 })
        assertTrue(programs.any { it.id == "full_body_3day" && it.daysPerWeek == 3 })

        val templates = BeastSeedData.templates().filter { it.programId == "greek_god_5day" }
        assertEquals(7, templates.size)

        // Mon, Tue, Wed, Fri, Sat are the 5 lifting days
        val liftingDays = templates.filter { !it.isRestDay && !it.isOptionalCardio }
        assertEquals(5, liftingDays.size)
        assertEquals(listOf(1, 2, 3, 5, 6), liftingDays.map { it.dayOfWeek }.sorted())

        // Thu is optional cardio/mobility, Sun is rest
        assertTrue(templates.first { it.dayOfWeek == 4 }.isOptionalCardio)
        assertTrue(templates.first { it.dayOfWeek == 7 }.isRestDay)

        // Verify all exerciseIds referenced in every template exist in the exercise catalog
        val exerciseIds = BeastSeedData.exercises().map { it.id }.toSet()
        val idRegex = Regex("\"exerciseId\"\\s*:\\s*\"([^\"]+)\"")
        BeastSeedData.templates().forEach { tpl ->
            idRegex.findAll(tpl.exercisesJson).forEach { match ->
                val exId = match.groupValues[1]
                assertTrue("Missing exercise ID '$exId' referenced in template '${tpl.id}'", exId in exerciseIds)
            }
        }
    }

    @Test
    fun indianFoodDatabase_anchorsAndRawCookedConversionAreAccurate() {
        val foods = BeastSeedData.foods().associateBy { it.id }

        // Spec anchor foods
        val soya = foods["dry_soya_chunks"]
        assertNotNull("Soya chunks dry must exist", soya)
        assertEquals(52.0, soya!!.proteinPer100g, 0.5)
        assertEquals(345.0, soya.kcalPer100g, 5.0)
        assertTrue(soya.isRawRef)
        assertEquals(3.0, soya.cookedYieldFactor, 0.2)

        // Logging 300g cooked soya chunks against a raw ref (3.0x yield) equals 100g dry soya macros
        val cooked300gSoya = BeastCalculations.computeFoodMacros(
            quantityAmount = 300.0,
            gramsPerUnit = 1.0,
            foodIsRawRef = soya.isRawRef,
            entryIsRaw = false,
            cookedYieldFactor = soya.cookedYieldFactor,
            kcalPer100g = soya.kcalPer100g,
            proteinPer100g = soya.proteinPer100g,
            carbsPer100g = soya.carbsPer100g,
            fatPer100g = soya.fatPer100g,
            fibrePer100g = soya.fibrePer100g
        )
        assertEquals(345.0, cooked300gSoya.kcal, 1.0)
        assertEquals(52.0, cooked300gSoya.proteinG, 0.5)

        val egg = foods["large_egg"]
        assertNotNull("Large egg must exist", egg)
        assertEquals(12.6, egg!!.proteinPer100g, 0.5)
        assertEquals(50.0, egg.gramsPerUnit, 0.1)

        val dal = foods["dry_dal_mixed"]
        assertNotNull("Dry dal must exist", dal)
        assertEquals(24.0, dal!!.proteinPer100g, 0.5)
        assertTrue(dal.isRawRef)

        val rice = foods["cooked_rice"]
        assertNotNull("Cooked white rice must exist", rice)
        assertEquals(130.0, rice!!.kcalPer100g, 2.0)

        val curd = foods["curd_dahi"]
        assertNotNull("Curd must exist", curd)
        assertEquals(3.5, curd!!.proteinPer100g, 0.2)

        val milk = foods["milk_toned"]
        assertNotNull("Milk must exist", milk)
        assertEquals(3.2, milk!!.proteinPer100g, 0.2)

        val peanuts = foods["peanuts_raw"]
        assertNotNull("Peanuts must exist", peanuts)
        assertEquals(26.0, peanuts!!.proteinPer100g, 0.5)

        val chana = foods["roasted_chana"]
        assertNotNull("Roasted chana must exist", chana)
        assertTrue(chana!!.proteinPer100g >= 20.0)

        assertTrue("Database must contain 35+ Indian/household foods", foods.size >= 35)
    }

    @Test
    fun historicalFoodLog_isImmutableWhenFoodDatabaseChanges() {
        val originalFood = BeastSeedData.foods().first { it.id == "dry_soya_chunks" }
        val computed = BeastCalculations.computeFoodMacros(
            quantityAmount = 50.0,
            gramsPerUnit = 1.0,
            foodIsRawRef = originalFood.isRawRef,
            entryIsRaw = true,
            cookedYieldFactor = originalFood.cookedYieldFactor,
            kcalPer100g = originalFood.kcalPer100g,
            proteinPer100g = originalFood.proteinPer100g,
            carbsPer100g = originalFood.carbsPer100g,
            fatPer100g = originalFood.fatPer100g,
            fibrePer100g = originalFood.fibrePer100g
        )
        val snapshotLog = FoodLogEntity(
            localDate = "2026-01-15",
            mealCategory = "Dinner",
            foodId = originalFood.id,
            foodName = originalFood.name,
            quantityAmount = 50.0,
            unitLabel = "g",
            isRawEntry = true,
            gramsEquivalent = computed.gramsEquivalent,
            kcal = computed.kcal,
            proteinG = computed.proteinG,
            carbsG = computed.carbsG,
            fatG = computed.fatG,
            fibreG = computed.fibreG
        )

        // Simulate user editing the database item later
        val editedFood = originalFood.copy(proteinPer100g = 48.0, kcalPer100g = 330.0)
        assertNotEquals(editedFood.proteinPer100g, originalFood.proteinPer100g)
        // Snapshot log retains exact original macros
        assertEquals(26.0, snapshotLog.proteinG, 0.5)
        assertEquals(172.5, snapshotLog.kcal, 1.0)
    }

    @Test
    fun recipePerServingCalculation_isDeterministic() {
        val recipes = BeastSeedData.defaultRecipes()
        assertTrue(recipes.size >= 2)
        val soyaBowl = recipes.first { it.id == "rcp_soya_rice_bowl" }
        assertTrue(soyaBowl.totalProteinG >= 35.0)
        assertTrue(soyaBowl.servings >= 1)

        val custom = RecipeEntity(
            id = "test_rec",
            name = "Soya + Curd",
            servings = 2,
            ingredientsJson = "[]",
            totalKcal = 500.0,
            totalProteinG = 60.0,
            totalCarbsG = 40.0,
            totalFatG = 10.0,
            totalFibreG = 12.0,
            totalCostInr = 40.0
        )
        val loggedServings = 1.0
        val factor = loggedServings / custom.servings.toDouble()
        assertEquals(250.0, BeastCalculations.round1(custom.totalKcal * factor), 0.1)
        assertEquals(30.0, BeastCalculations.round1(custom.totalProteinG * factor), 0.1)
    }

    @Test
    fun overloadEngine_handlesIncreaseHoldSleepShieldAndDecline() {
        val strongSets = listOf(
            BeastCalculations.SetPerformance(20.0, 12, 2),
            BeastCalculations.SetPerformance(20.0, 12, 2),
            BeastCalculations.SetPerformance(20.0, 12, 1)
        )
        // 1. All sets hit upper rep bound with good sleep -> INCREASE
        val inc = BeastCalculations.evaluateOverload(
            recentWorkingSets = strongSets,
            previousSessionTopWeight = 20.0,
            previousSessionTotalReps = 33,
            targetRepMin = 8,
            targetRepMax = 12,
            loadType = BeastCalculations.LoadType.DUMBBELL_PER_HAND.name,
            recentAvgSleepHours = 7.5
        )
        assertEquals("INCREASE", inc.action)
        assertEquals(22.0, inc.suggestedWeightKg!!, 0.01)

        // 2. Sleep < 7h -> HOLD despite hitting repMax
        val sleepHold = BeastCalculations.evaluateOverload(
            recentWorkingSets = strongSets,
            previousSessionTopWeight = 20.0,
            previousSessionTotalReps = 33,
            targetRepMin = 8,
            targetRepMax = 12,
            loadType = BeastCalculations.LoadType.DUMBBELL_PER_HAND.name,
            recentAvgSleepHours = 5.8
        )
        assertEquals("HOLD", sleepHold.action)
        assertEquals(20.0, sleepHold.suggestedWeightKg!!, 0.01)

        // 3. Dip vs previous session -> DELOAD_REVIEW
        val dippedSets = listOf(
            BeastCalculations.SetPerformance(20.0, 8, 1),
            BeastCalculations.SetPerformance(20.0, 7, 1),
            BeastCalculations.SetPerformance(20.0, 7, 0)
        )
        val decline = BeastCalculations.evaluateOverload(
            recentWorkingSets = dippedSets,
            previousSessionTopWeight = 20.0,
            previousSessionTotalReps = 30,
            targetRepMin = 8,
            targetRepMax = 12,
            loadType = BeastCalculations.LoadType.DUMBBELL_PER_HAND.name,
            recentAvgSleepHours = 7.5
        )
        assertEquals("DELOAD_REVIEW", decline.action)
    }

    @Test
    fun reminderScheduler_computesValidFutureDelaysAndCoversAllEightReminders() {
        val defaults = BeastSeedData.defaultReminders()
        assertTrue("Expected 13 Ascension 2.0 reminders, got ${defaults.size}", defaults.size >= 13)
        val keys = defaults.map { it.key }.toSet()
        assertTrue("morning_workout" in keys)
        assertTrue("creatine" in keys)
        assertTrue("hydration" in keys)
        assertTrue("meal_prep" in keys)
        assertTrue("bedtime" in keys)
        assertTrue("weekly_review" in keys)
        assertTrue("data_backup" in keys)
        assertTrue("monthly_photos" in keys)

        val fixedNow = Calendar.getInstance().apply {
            set(2026, Calendar.MARCH, 15, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        // Future time today (18:30) -> 8.5 hours ahead
        val dailyFuture = BeastReminderScheduler.computeNextDelayMillis(18, 30, "DAILY", 0, fixedNow)
        assertEquals(8 * 3_600_000L + 30 * 60_000L, dailyFuture)

        // Past time today (05:30) -> schedules tomorrow (~19.5 hours ahead)
        val dailyNextDay = BeastReminderScheduler.computeNextDelayMillis(5, 30, "DAILY", 0, fixedNow)
        assertEquals(19 * 3_600_000L + 30 * 60_000L, dailyNextDay)

        // Weekly & Monthly always return positive future delays
        val weekly = BeastReminderScheduler.computeNextDelayMillis(19, 0, "WEEKLY", 7, fixedNow)
        assertTrue(weekly >= 10_000L)
        assertTrue(weekly <= 7L * 24 * 3_600_000L)

        val monthly = BeastReminderScheduler.computeNextDelayMillis(10, 0, "MONTHLY", 1, fixedNow)
        assertTrue(monthly >= 10_000L)
        assertTrue(monthly <= 32L * 24 * 3_600_000L)
    }

    @Test
    fun offlineCoach_usesRealDataWithoutFabrication() {
        val engine = BeastCoachEngine()
        val snap = CoachContextSnapshot(
            userName = "Athlete",
            todayCalories = 1400.0,
            calorieTarget = 2500,
            todayProteinG = 85.0,
            proteinMinG = 110,
            proteinTargetG = 150,
            todayWaterMl = 2000,
            waterTargetMl = 3500,
            todaySteps = 5000,
            stepsTarget = 7500,
            recentAvgSleepHours = 6.5,
            latestWeightKg = null,
            rolling7dWeightKg = null,
            prev7dWeightKg = null,
            latestWaistCm = null,
            workoutsThisWeek = 3,
            workoutsTarget = 5,
            disciplineScore = 74,
            disciplineLabel = "Foundation",
            monthSpentInr = 650.0,
            monthlyBudgetInr = 1500.0,
            disposableIncomeInr = 5000.0,
            latestVisceralFat = null,
            latestWhr = null,
            prCount = 0,
            isFirstTwoWeeksRampUp = true
        )

        val protReply = engine.askOfflineCoach("How much remaining protein do I need today?", snap)
        assertTrue("Expected remaining protein target 65g in reply: $protReply", "65" in protReply)
        assertTrue("Expected household food suggestion", "soya" in protReply.lowercase() || "egg" in protReply.lowercase())

        val missedReply = engine.askOfflineCoach("I missed a workout—what should I do?", snap)
        assertTrue("Should advise against doubling workouts", "never" in missedReply.lowercase() || "resume" in missedReply.lowercase())

        val wheyReply = engine.askOfflineCoach("Do I actually need whey protein?", snap)
        assertTrue("Should prioritize household food", "household" in wheyReply.lowercase() || "optional" in wheyReply.lowercase())
    }

    @Test
    fun privacyAndAiDefaults_haveNoPersonalHealthDataAndAiOffByDefault() {
        val defaultProfile = UserProfileEntity()
        assertEquals("", defaultProfile.name)
        assertNull(defaultProfile.age)
        assertNull(defaultProfile.heightCm)
        assertFalse(defaultProfile.onboardingCompleted)

        val defaultSettings = AppSettingsEntity()
        assertFalse("Gemini AI MUST be OFF by default", defaultSettings.aiCoachEnabled)
        assertFalse("AI consent MUST be false by default", defaultSettings.aiConsentGranted)
        assertEquals(15, defaultSettings.aiDailyCap)
    }
}
