package com.example

import com.example.core.AiNutritionEngine
import com.example.core.BeastCommandRouter
import com.example.core.BeastSmartSuggestionsEngine
import com.example.core.DateUtils
import com.example.core.PersonalizationEngine
import com.example.data.db.BeastSeedData
import com.example.data.db.ExpenseEntity
import com.example.data.db.FoodLogEntity
import com.example.data.db.PackagedFoodBarcodeEntity
import com.example.data.db.RecoveryLogEntity
import com.example.data.db.SavedMealComboEntity
import com.example.data.db.WaterLogEntity
import com.example.data.db.WorkoutSetEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Phase 6A, 6C & 6D — Automated Tests for AI Nutrition Intelligence Engine,
 * Deterministic Command Router, Label OCR Parser, Barcode Lookup, and Smart Suggestions.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase6AiNutritionEngineTest {

    private val catalog = BeastSeedData.foods()
    private val today = "2026-12-09"

    @Test
    fun `parses multi-item English and Indian household meal with katori and roti measures`() {
        val review = AiNutritionEngine.parseNaturalLanguageMeal(
            input = "For lunch I ate 2 chapatis, 1 katori dal, 100g paneer and 1 banana",
            catalog = catalog,
            foodLogs = emptyList(),
            savedCombos = emptyList(),
            dietaryPreference = "Vegetarian",
            allergiesCsv = "",
            todayIso = today
        )
        assertEquals("Lunch", review.mealCategory)
        assertEquals(today, review.targetDateIso)
        assertTrue("Expected at least 4 parsed items, got ${review.items.size}", review.items.size >= 4)
        assertTrue(review.totalKcal > 450.0)
        assertTrue(review.totalProteinG > 20.0)
        assertTrue(review.requiresUserConfirmation)
    }

    @Test
    fun `parses Hindi and Telugu multilingual food aliases and number words`() {
        val hindiReview = AiNutritionEngine.parseNaturalLanguageMeal(
            input = "do uble ande aur ek katori dahi",
            catalog = catalog,
            foodLogs = emptyList(),
            savedCombos = emptyList(),
            dietaryPreference = "Eggetarian",
            allergiesCsv = "",
            todayIso = today
        )
        assertTrue("Expected eggs and curd from Hindi input, got ${hindiReview.items.map { it.foodName }}", hindiReview.items.size >= 2)
        assertTrue(hindiReview.totalProteinG >= 12.0)

        val teluguReview = AiNutritionEngine.parseNaturalLanguageMeal(
            input = "rendu guddu and 1 bowl pappu annam",
            catalog = catalog,
            foodLogs = emptyList(),
            savedCombos = emptyList(),
            dietaryPreference = "Eggetarian",
            allergiesCsv = "",
            todayIso = today
        )
        assertTrue("Expected Telugu food aliases to parse, got ${teluguReview.items.map { it.foodName }}", teluguReview.items.isNotEmpty())
        assertTrue(teluguReview.totalKcal > 100.0)
    }

    @Test
    fun `extracts side hydration ml and handles relative date yesterday`() {
        val review = AiNutritionEngine.parseNaturalLanguageMeal(
            input = "Yesterday dinner 2 boiled eggs and 500 ml water",
            catalog = catalog,
            foodLogs = emptyList(),
            savedCombos = emptyList(),
            dietaryPreference = "Non-Vegetarian",
            allergiesCsv = "",
            todayIso = today
        )
        assertEquals(DateUtils.addDays(today, -1), review.targetDateIso)
        assertEquals("Dinner", review.mealCategory)
        assertEquals(500, review.sideWaterMl)
        assertTrue(review.items.any { it.foodName.contains("Egg", ignoreCase = true) })
    }

    @Test
    fun `scales review item grams proportionally and applies clarification options accurately`() {
        val review = AiNutritionEngine.parseNaturalLanguageMeal(
            input = "100g paneer",
            catalog = catalog,
            foodLogs = emptyList(),
            savedCombos = emptyList(),
            dietaryPreference = "Vegetarian",
            allergiesCsv = "",
            todayIso = today
        )
        val item = review.items.first()
        val doubled = AiNutritionEngine.scaleReviewItemGrams(item, item.gramsEquivalent * 2.0)
        assertEquals(item.gramsEquivalent * 2.0, doubled.gramsEquivalent, 0.5)
        assertEquals(item.kcal * 2.0, doubled.kcal, 3.0)
        assertEquals(item.proteinG * 2.0, doubled.proteinG, 1.0)

        val option = AiNutritionEngine.ClarificationOption(
            id = "with_oil",
            label = "Restaurant gravy (+1 tbsp oil)",
            extraKcal = 120.0,
            extraFatG = 13.5
        )
        val clarified = AiNutritionEngine.applyClarificationToItem(item, option, catalog)
        assertTrue(clarified.kcal >= item.kcal + 115.0)
        assertTrue(clarified.fatG >= item.fatG + 13.0)
    }

    @Test
    fun `resolves repeat meal intent from yesterday history and saved meal combo round-trip`() {
        val yesterday = DateUtils.addDays(today, -1)
        val history = listOf(
            FoodLogEntity(
                localDate = yesterday,
                mealCategory = "Breakfast",
                foodId = "oats_raw",
                foodName = "Rolled Oats",
                quantityAmount = 60.0,
                unitLabel = "g",
                gramsEquivalent = 60.0,
                isRawEntry = true,
                kcal = 230.0,
                proteinG = 8.0,
                carbsG = 40.0,
                fatG = 4.0,
                fibreG = 6.0
            ),
            FoodLogEntity(
                localDate = yesterday,
                mealCategory = "Breakfast",
                foodId = "banana",
                foodName = "Banana",
                quantityAmount = 1.0,
                unitLabel = "piece",
                gramsEquivalent = 118.0,
                isRawEntry = false,
                kcal = 105.0,
                proteinG = 1.3,
                carbsG = 27.0,
                fatG = 0.4,
                fibreG = 3.1
            )
        )

        val repeatReview = AiNutritionEngine.parseNaturalLanguageMeal(
            input = "Same breakfast as yesterday",
            catalog = catalog,
            foodLogs = history,
            savedCombos = emptyList(),
            dietaryPreference = "Vegetarian",
            allergiesCsv = "",
            todayIso = today
        )
        assertTrue(repeatReview.isRepeatIntent)
        assertEquals(2, repeatReview.items.size)
        assertEquals(335.0, repeatReview.totalKcal, 1.0)

        // Combo serialization round-trip
        val json = AiNutritionEngine.serializeItemsToComboJson(repeatReview.items)
        val combo = SavedMealComboEntity(
            id = "combo_oats",
            name = "Morning Power Oats",
            mealCategory = "Breakfast",
            itemsJson = json,
            totalKcal = 335.0,
            totalProteinG = 9.3,
            useCount = 4
        )
        val restored = AiNutritionEngine.deserializeComboItems(combo, "Breakfast")
        assertEquals(2, restored.size)
        assertEquals("Rolled Oats", restored.first().foodName)
        val shortcuts = AiNutritionEngine.buildSmartMealShortcuts(
            foodLogs = history,
            savedCombos = listOf(combo),
            todayIso = today,
            currentMealCategory = "Breakfast",
            dietaryPreference = "Vegetarian",
            allergiesCsv = ""
        )
        assertTrue(shortcuts.any { it.title == "Morning Power Oats" })
    }

    @Test
    fun `sanitizes untrusted AI JSON candidates and grounds against local verified catalog`() {
        val candidates = listOf(
            // Valid item matching local catalog
            AiNutritionEngine.RawAiFoodCandidate(
                name = "Boiled Eggs",
                quantity = 3.0,
                unit = "piece",
                estimatedGrams = 150.0,
                kcal = 230.0,
                proteinG = 19.0,
                carbsG = 1.5,
                fatG = 16.0,
                confidence = 0.85f
            ),
            // Malformed negative / NaN / extreme values should be safely sanitized
            AiNutritionEngine.RawAiFoodCandidate(
                name = "Unknown Street Chaat",
                quantity = -5.0,
                unit = "plate",
                estimatedGrams = 200.0,
                kcal = Double.NaN,
                proteinG = -12.0,
                carbsG = 99999.0,
                fatG = 15.0,
                confidence = 9.5f
            ),
            // Blank name should be dropped
            AiNutritionEngine.RawAiFoodCandidate(
                name = "   ",
                quantity = 1.0,
                unit = "serving",
                estimatedGrams = 100.0
            )
        )

        val review = AiNutritionEngine.validateAndBuildStructuredAiMeal(
            originalInput = "3 eggs and chaat photo",
            candidates = candidates,
            catalog = catalog,
            isPhotoSource = true,
            dietaryPreference = "Vegetarian",
            allergiesCsv = "egg",
            targetDateIso = today,
            defaultMealCategory = "Evening Snack"
        )
        assertEquals(2, review.items.size)
        assertTrue(review.requiresUserConfirmation)
        review.items.forEach { item ->
            assertFalse(item.kcal.isNaN())
            assertTrue(item.kcal >= 0.0)
            assertTrue(item.proteinG >= 0.0)
            assertTrue(item.carbsG <= 500.0)
            assertTrue(item.confidence in 0.0f..1.0f)
            assertTrue(item.kcalMax >= item.kcalMin)
        }
        // Egg allergy + Vegetarian diet should trigger warning
        val eggItem = review.items.first { it.foodName.contains("Egg", ignoreCase = true) }
        assertTrue("Expected diet/allergy warning on egg item", eggItem.warnings.isNotEmpty())
    }

    @Test
    fun `parses ML Kit Nutrition Label OCR text for both per-100g and per-serving labels`() {
        val per100gLabel = """
            NUTRITION INFORMATION
            Serving Size: 30 g
            Per 100 g
            Energy: 390 kcal
            Protein: 76.5 g
            Total Carbohydrate: 8.2 g
            Dietary Fibre: 2.0 g
            Total Fat: 5.5 g
            Ingredients: Whey Protein Concentrate, Cocoa Powder, Soy Lecithin
        """.trimIndent()
        val parsed100 = AiNutritionEngine.parseNutritionLabelOcr(per100gLabel)
        assertFalse(parsed100.basisWasPerServing)
        assertEquals(30.0, parsed100.servingSizeG, 0.5)
        assertEquals(390.0, parsed100.kcalPer100g, 1.0)
        assertEquals(76.5, parsed100.proteinPer100g, 0.5)
        assertTrue(parsed100.detectedFieldsCount >= 4)

        val perServingLabel = """
            Nutrition Facts
            Serving Size 50g
            Amount Per Serving
            Energy 200 kcal
            Protein 15 g
            Carbohydrates 20 g
            Total Fat 6 g
        """.trimIndent()
        val parsedServing = AiNutritionEngine.parseNutritionLabelOcr(perServingLabel)
        assertTrue(parsedServing.basisWasPerServing)
        assertEquals(400.0, parsedServing.kcalPer100g, 2.0)
        assertEquals(30.0, parsedServing.proteinPer100g, 0.5)
    }

    @Test
    fun `normalizes barcodes and converts local packaged food into review item with allergy warnings`() {
        assertEquals("8901234567890", AiNutritionEngine.normalizeBarcode(" 890-1234 567890 "))
        val pack = PackagedFoodBarcodeEntity(
            barcode = "8901234567890",
            productName = "Natural Peanut Butter",
            brand = "Pintola",
            servingSizeG = 32.0,
            kcalPer100g = 620.0,
            proteinPer100g = 30.0,
            carbsPer100g = 18.0,
            fatPer100g = 49.0,
            fibrePer100g = 9.0,
            ingredientsText = "100% Roasted Peanuts"
        )
        val item = AiNutritionEngine.reviewItemFromPackagedBarcode(
            barcodeItem = pack,
            servings = 1.0,
            mealCategory = "Breakfast",
            dietaryPreference = "Vegan",
            allergiesCsv = "peanut"
        )
        assertEquals(AiNutritionEngine.NutritionDataSource.BARCODE_LOCAL, item.dataSource)
        assertEquals(32.0, item.gramsEquivalent, 0.5)
        assertTrue("Expected peanut allergy warning", item.warnings.any { it.contains("peanut", ignoreCase = true) })
    }

    @Test
    fun `command router deterministically routes water, workout set, sleep, cardio, supplement, expense and meal`() {
        val water = BeastCommandRouter.route("Add 500ml water", catalog, emptyList(), emptyList(), "", "", today)
        assertTrue(water is BeastCommandRouter.CommandPlan.LogWater)
        assertEquals(500, (water as BeastCommandRouter.CommandPlan.LogWater).amountMl)

        val set = BeastCommandRouter.route("Log 8 reps at 62.5 kg", catalog, emptyList(), emptyList(), "", "", today)
        assertTrue(set is BeastCommandRouter.CommandPlan.LogWorkoutSet)
        assertEquals(8, (set as BeastCommandRouter.CommandPlan.LogWorkoutSet).reps)
        assertEquals(62.5, set.weightKg!!, 0.01)

        val sleep = BeastCommandRouter.route("Slept 7.5 hours", catalog, emptyList(), emptyList(), "", "", today)
        assertTrue(sleep is BeastCommandRouter.CommandPlan.LogSleep)
        assertEquals(7.5, (sleep as BeastCommandRouter.CommandPlan.LogSleep).durationHours, 0.01)

        val cardio = BeastCommandRouter.route("30 min running", catalog, emptyList(), emptyList(), "", "", today)
        assertTrue(cardio is BeastCommandRouter.CommandPlan.LogCardio)
        assertEquals(30, (cardio as BeastCommandRouter.CommandPlan.LogCardio).minutes)

        val supp = BeastCommandRouter.route("Took creatine", catalog, emptyList(), emptyList(), "", "", today)
        assertTrue(supp is BeastCommandRouter.CommandPlan.LogSupplement)

        val exp = BeastCommandRouter.route("Spent 450 on groceries", catalog, emptyList(), emptyList(), "", "", today)
        assertTrue(exp is BeastCommandRouter.CommandPlan.LogExpense)
        assertEquals(450.0, (exp as BeastCommandRouter.CommandPlan.LogExpense).amountInr, 0.01)

        val meal = BeastCommandRouter.route("2 boiled eggs and 1 banana", catalog, emptyList(), emptyList(), "", "", today)
        assertTrue(meal is BeastCommandRouter.CommandPlan.ReviewMeal)
        assertTrue((meal as BeastCommandRouter.CommandPlan.ReviewMeal).review.items.size >= 2)
    }

    @Test
    fun `smart suggestions respect diet, allergies, hydration history, and ED safety guardrail`() {
        val waterHistory = listOf(
            WaterLogEntity(localDate = today, amountMl = 750),
            WaterLogEntity(localDate = today, amountMl = 750),
            WaterLogEntity(localDate = today, amountMl = 250)
        )
        val normalSuggestions = BeastSmartSuggestionsEngine.buildSuggestions(
            foodLogs = emptyList(),
            savedCombos = emptyList(),
            foods = catalog,
            waterLogs = waterHistory,
            workoutSets = listOf(
                WorkoutSetEntity(
                    sessionId = 1L,
                    exerciseId = "bench_press",
                    exerciseName = "Barbell Bench Press",
                    primaryMuscle = "Chest",
                    loadType = "BARBELL",
                    exerciseOrder = 0,
                    setNumber = 1,
                    weightKg = 70.0,
                    reps = 8,
                    isCompleted = true
                )
            ),
            expenses = listOf(ExpenseEntity(localDate = today, item = "Weekly Groceries", category = "Groceries", amountInr = 350.0)),
            recoveryLogs = emptyList(),
            todayIso = today,
            hourOfDay = 13,
            dietaryPreference = "Vegan",
            allergiesCsv = "peanut,soy",
            safetyFlagsCsv = "",
            remainingProteinG = 40.0,
            remainingWaterMl = 1500
        )
        assertTrue(normalSuggestions.any { it.title.contains("750 ml") })
        val proteinSug = normalSuggestions.firstOrNull { it.id.startsWith("sug_prot_") }
        if (proteinSug != null) {
            assertFalse(proteinSug.title.contains("Egg", ignoreCase = true))
            assertFalse(proteinSug.title.contains("Chicken", ignoreCase = true))
            assertFalse(proteinSug.title.contains("Paneer", ignoreCase = true))
            assertFalse(proteinSug.title.contains("Peanut", ignoreCase = true))
            assertFalse(proteinSug.title.contains("Soya", ignoreCase = true))
        }

        // ED support mode must NEVER suggest calorie/protein gap closer
        val edSuggestions = BeastSmartSuggestionsEngine.buildSuggestions(
            foodLogs = emptyList(),
            savedCombos = emptyList(),
            foods = catalog,
            waterLogs = waterHistory,
            workoutSets = emptyList(),
            expenses = emptyList(),
            recoveryLogs = listOf(RecoveryLogEntity(localDate = today, energyRating = 4, sorenessRating = 2, stressRating = 2)),
            todayIso = today,
            dietaryPreference = "Vegetarian",
            allergiesCsv = "",
            safetyFlagsCsv = PersonalizationEngine.FLAG_ED_SUPPORT,
            remainingProteinG = 60.0,
            remainingWaterMl = 1000
        )
        assertFalse(edSuggestions.any { it.id.startsWith("sug_prot_") })
    }
}
