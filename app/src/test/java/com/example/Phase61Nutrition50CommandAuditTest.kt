package com.example

import com.example.core.AiNutritionEngine
import com.example.core.AiNutritionEngine.EstimationStatus
import com.example.core.AiNutritionEngine.NutritionDataSource
import com.example.data.db.BeastSeedData
import com.example.data.db.FoodLogEntity
import com.example.data.db.PackagedFoodBarcodeEntity
import com.example.data.db.RecipeEntity
import com.example.data.db.SavedMealComboEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 6.1 — 52-Command AI Nutrition Parsing, Accuracy & Safety Audit Suite.
 *
 * Covers all 13 required real-world categories:
 *  1. English everyday meals
 *  2. Hindi & Hinglish meals
 *  3. Telugu & Tenglish meals
 *  4. Mixed-language multi-food sentences
 *  5. Indian household meals
 *  6. Raw vs cooked weights & yield conversions
 *  7. Grams, millilitres, bowls, katoris, cups & pieces
 *  8. Cooking oil, ghee, milk & sugar
 *  9. Homemade saved recipes
 * 10. Packaged foods & local barcode catalog
 * 11. Repeated meals & saved combos
 * 12. Missing quantities (must NEVER silently assume exact portions)
 * 13. Unknown foods (must NEVER fabricate macros) & Dietary / Allergy guardrails
 *
 * All macro assertions are checked against independently prepared IFCT 2017 / USDA FDC
 * reference ranges for the corresponding foods and portions.
 */
class Phase61Nutrition50CommandAuditTest {

    private val catalog = BeastSeedData.foods()
    private val today = "2026-12-09"

    private val sampleRecipes = listOf(
        RecipeEntity(
            id = "rec_mom_khichdi",
            name = "Mom's Moong Dal Khichdi",
            servings = 2,
            mealCategory = "Dinner",
            ingredientsJson = "[]",
            totalKcal = 640.0,
            totalProteinG = 24.0,
            totalCarbsG = 108.0,
            totalFatG = 12.0,
            totalFibreG = 14.0
        ),
        RecipeEntity(
            id = "rec_high_prot_oats",
            name = "Overnight Whey Oats",
            servings = 1,
            mealCategory = "Breakfast",
            ingredientsJson = "[]",
            totalKcal = 430.0,
            totalProteinG = 35.0,
            totalCarbsG = 52.0,
            totalFatG = 9.0,
            totalFibreG = 8.0
        ),
        RecipeEntity(
            id = "rec_paneer_bhurji",
            name = "Home Paneer Bhurji",
            servings = 2,
            mealCategory = "Lunch",
            ingredientsJson = "[]",
            totalKcal = 620.0,
            totalProteinG = 42.0,
            totalCarbsG = 14.0,
            totalFatG = 44.0,
            totalFibreG = 4.0
        )
    )

    private val samplePackaged = listOf(
        PackagedFoodBarcodeEntity(
            barcode = "8901491101837",
            productName = "Amul High Protein Buttermilk",
            brand = "Amul",
            servingSizeG = 200.0,
            kcalPer100g = 54.0,
            proteinPer100g = 7.5,
            carbsPer100g = 4.0,
            fatPer100g = 0.8,
            fibrePer100g = 0.0,
            ingredientsText = "milk solids, culture, salt"
        ),
        PackagedFoodBarcodeEntity(
            barcode = "8906080230011",
            productName = "Yoga Bar Protein Bar",
            brand = "Yoga Bar",
            servingSizeG = 60.0,
            kcalPer100g = 410.0,
            proteinPer100g = 33.3,
            carbsPer100g = 36.0,
            fatPer100g = 15.0,
            fibrePer100g = 8.0,
            ingredientsText = "whey protein, almonds, peanuts, dates, cocoa"
        ),
        PackagedFoodBarcodeEntity(
            barcode = "8901058851423",
            productName = "Epigamia Greek Yogurt",
            brand = "Epigamia",
            servingSizeG = 90.0,
            kcalPer100g = 90.0,
            proteinPer100g = 8.0,
            carbsPer100g = 7.5,
            fatPer100g = 3.0,
            fibrePer100g = 0.0,
            ingredientsText = "milk, active cultures"
        )
    )

    private val sampleHistoryLogs = listOf(
        FoodLogEntity(
            id = 101,
            localDate = "2026-12-08",
            mealCategory = "Breakfast",
            foodId = "large_egg",
            foodName = "Whole Boiled Egg (Large)",
            quantityAmount = 3.0,
            unitLabel = "piece",
            gramsEquivalent = 150.0,
            isRawEntry = false,
            kcal = 216.0,
            proteinG = 18.9,
            carbsG = 1.65,
            fatG = 14.85,
            fibreG = 0.0
        ),
        FoodLogEntity(
            id = 102,
            localDate = "2026-12-08",
            mealCategory = "Breakfast",
            foodId = "banana",
            foodName = "Banana (Medium)",
            quantityAmount = 1.0,
            unitLabel = "piece",
            gramsEquivalent = 110.0,
            isRawEntry = false,
            kcal = 97.9,
            proteinG = 1.21,
            carbsG = 25.3,
            fatG = 0.33,
            fibreG = 2.86
        )
    )

    private val sampleCombos = listOf(
        SavedMealComboEntity(
            id = "combo_post_workout",
            name = "Post Workout Shake",
            mealCategory = "Snack",
            itemsJson = """[{"foodId":"whey_concentrate","foodName":"Whey Protein Concentrate","qty":1,"unit":"scoop","grams":33,"kcal":128.7,"protein":24.75,"carbs":2.97,"fat":1.98,"fibre":0.0,"source":"VERIFIED_CATALOG"},{"foodId":"banana","foodName":"Banana (Medium)","qty":1,"unit":"piece","grams":110,"kcal":97.9,"protein":1.21,"carbs":25.3,"fat":0.33,"fibre":2.86,"source":"VERIFIED_CATALOG"}]""",
            totalKcal = 226.6,
            totalProteinG = 25.96,
            totalCarbsG = 28.27,
            totalFatG = 2.31,
            totalFibreG = 2.86,
            useCount = 8,
            isFavourite = true
        )
    )

    private data class CommandAuditSpec(
        val id: String,
        val category: String,
        val input: String,
        val diet: String = "",
        val allergies: String = "",
        val expectedMinItems: Int,
        val expectedMaxItems: Int = 6,
        val expectedKcalRange: ClosedFloatingPointRange<Double>? = null,
        val expectedProteinRange: ClosedFloatingPointRange<Double>? = null,
        val expectedSideWaterMl: Int = 0,
        val expectClarification: Boolean = false,
        val expectUnknownPlaceholder: Boolean = false,
        val expectWarningContains: String? = null,
        val expectedSource: NutritionDataSource? = null,
        val expectedRawOnAny: Boolean? = null
    )

    private fun runAudit(spec: CommandAuditSpec): AiNutritionEngine.ParsedMealReview {
        val review = AiNutritionEngine.parseNaturalLanguageMeal(
            input = spec.input,
            catalog = catalog,
            foodLogs = sampleHistoryLogs,
            savedCombos = sampleCombos,
            dietaryPreference = spec.diet,
            allergiesCsv = spec.allergies,
            todayIso = today,
            recipes = sampleRecipes,
            packagedFoods = samplePackaged
        )
        assertTrue(
            "[${spec.id}] Expected ${spec.expectedMinItems}..${spec.expectedMaxItems} items for '${spec.input}', got ${review.items.size}: ${review.items.map { it.foodName }}",
            review.items.size in spec.expectedMinItems..spec.expectedMaxItems
        )
        spec.expectedKcalRange?.let { range ->
            assertTrue(
                "[${spec.id}] kcal=${review.totalKcal} outside IFCT/USDA ref $range for '${spec.input}' (items=${review.items.map { "${it.foodName}:${it.gramsEquivalent}g:${it.kcal}kcal" }})",
                review.totalKcal in range
            )
        }
        spec.expectedProteinRange?.let { range ->
            assertTrue(
                "[${spec.id}] protein=${review.totalProteinG}g outside IFCT/USDA ref $range for '${spec.input}'",
                review.totalProteinG in range
            )
        }
        if (spec.expectedSideWaterMl > 0) {
            assertEquals("[${spec.id}] sideWaterMl mismatch for '${spec.input}'", spec.expectedSideWaterMl, review.sideWaterMl)
        }
        if (spec.expectClarification) {
            assertTrue(
                "[${spec.id}] Expected clarification prompt for '${spec.input}', got items=${review.items.map { "${it.foodName}:${it.estimationStatus}:${it.clarification?.question}" }}",
                review.hasClarifications || review.items.any { it.estimationStatus == EstimationStatus.NEEDS_CLARIFICATION }
            )
        }
        if (spec.expectUnknownPlaceholder) {
            val unknown = review.items.filter { it.dataSource == NutritionDataSource.UNKNOWN_NEEDS_INPUT }
            assertTrue("[${spec.id}] Expected unknown placeholder for '${spec.input}'", unknown.isNotEmpty())
            unknown.forEach { u ->
                assertFalse("[${spec.id}] Unknown item '${u.foodName}' must not be auto-selected", u.isSelected)
                assertEquals("[${spec.id}] Unknown item must NOT fabricate kcal", 0.0, u.kcal, 0.001)
                assertEquals("[${spec.id}] Unknown item must NOT fabricate protein", 0.0, u.proteinG, 0.001)
            }
        }
        spec.expectWarningContains?.let { token ->
            val allWarnings = (review.notes + review.items.flatMap { it.warnings }).joinToString(" | ")
            assertTrue(
                "[${spec.id}] Expected warning containing '$token' for '${spec.input}', got: $allWarnings",
                allWarnings.contains(token, ignoreCase = true)
            )
        }
        spec.expectedSource?.let { src ->
            assertTrue(
                "[${spec.id}] Expected source $src in items=${review.items.map { it.dataSource }}",
                review.items.any { it.dataSource == src } || review.overallSource == src
            )
        }
        spec.expectedRawOnAny?.let { wantRaw ->
            assertTrue(
                "[${spec.id}] Expected isRaw=$wantRaw on parsed item for '${spec.input}'",
                review.items.any { it.isRaw == wantRaw }
            )
        }
        return review
    }

    @Test
    fun `52 realistic multilingual nutrition commands match IFCT USDA accuracy, portion honesty, and safety rules`() {
        val commands = listOf(
            // --- 1. English everyday meals (C01..C05) ---
            CommandAuditSpec("C01", "English", "2 boiled eggs and 1 banana", expectedMinItems = 2, expectedKcalRange = 225.0..260.0, expectedProteinRange = 12.5..15.0),
            CommandAuditSpec("C02", "English", "150g grilled chicken breast and 1 bowl rice", expectedMinItems = 2, expectedKcalRange = 480.0..550.0, expectedProteinRange = 45.0..55.0),
            CommandAuditSpec("C03", "English", "60g dry oats with 250ml milk", expectedMinItems = 2, expectedKcalRange = 355.0..410.0, expectedProteinRange = 16.5..20.5),
            CommandAuditSpec("C04", "English", "1 scoop whey protein with 300ml water", expectedMinItems = 1, expectedKcalRange = 115.0..145.0, expectedProteinRange = 22.0..27.0, expectedSideWaterMl = 300),
            CommandAuditSpec("C05", "English", "4 egg whites and 2 slices bread", expectedMinItems = 2, expectedKcalRange = 180.0..240.0, expectedProteinRange = 17.0..22.0),

            // --- 2. Hindi & Hinglish (C06..C11) ---
            CommandAuditSpec("C06", "Hindi/Hinglish", "2 ande aur 1 kela khaya", expectedMinItems = 2, expectedKcalRange = 225.0..260.0, expectedProteinRange = 12.5..15.0),
            CommandAuditSpec("C07", "Hindi/Hinglish", "3 roti aur 1 katori dal aur 100g dahi", expectedMinItems = 3, expectedKcalRange = 520.0..605.0, expectedProteinRange = 24.0..29.0),
            CommandAuditSpec("C08", "Hindi/Hinglish", "100g paneer aur 2 chapati", expectedMinItems = 2, expectedKcalRange = 440.0..510.0, expectedProteinRange = 23.0..28.0),
            CommandAuditSpec("C09", "Hindi/Hinglish", "200ml doodh aur 1 tsp chini", expectedMinItems = 2, expectedKcalRange = 130.0..155.0, expectedProteinRange = 5.5..7.5),
            CommandAuditSpec("C10", "Hindi/Hinglish", "1 plate poha aur 1 cup chai", expectedMinItems = 2, expectedKcalRange = 540.0..600.0, expectedProteinRange = 9.0..14.0),
            CommandAuditSpec("C11", "Hindi/Hinglish", "1 katori chawal, 1 katori rajma aur 1 tsp ghee", expectedMinItems = 3, expectedKcalRange = 420.0..515.0, expectedProteinRange = 13.0..19.0),

            // --- 3. Telugu & Tenglish (C12..C17) ---
            CommandAuditSpec("C12", "Telugu/Tenglish", "2 gudlu, 1 bowl annam, 1 katori pappu", expectedMinItems = 3, expectedKcalRange = 540.0..630.0, expectedProteinRange = 27.0..34.0),
            CommandAuditSpec("C13", "Telugu/Tenglish", "3 idli and 1 bowl sambar", expectedMinItems = 2, expectedKcalRange = 300.0..390.0, expectedProteinRange = 10.0..16.0),
            CommandAuditSpec("C14", "Telugu/Tenglish", "2 dosa and 100g perugu", expectedMinItems = 2, expectedKcalRange = 330.0..390.0, expectedProteinRange = 9.0..13.5),
            CommandAuditSpec("C15", "Telugu/Tenglish", "200ml paalu and 1 aratipandu", expectedMinItems = 2, expectedKcalRange = 200.0..235.0, expectedProteinRange = 6.5..8.5),
            CommandAuditSpec("C16", "Telugu/Tenglish", "1 bowl upma and 1 pesarattu", expectedMinItems = 2, expectedKcalRange = 420.0..540.0, expectedProteinRange = 13.0..20.0),
            CommandAuditSpec("C17", "Telugu/Tenglish", "150g kodi and 200g annam with 1 tsp nune", expectedMinItems = 3, expectedKcalRange = 465.0..590.0, expectedProteinRange = 38.0..56.0),

            // --- 4. Mixed-language multi-food sentences (C18..C21) ---
            CommandAuditSpec("C18", "Mixed-Language", "For lunch I ate 2 chapati, 1 katori pappu, 100g perugu and 1 tsp ghee", expectedMinItems = 4, expectedKcalRange = 470.0..560.0, expectedProteinRange = 21.0..27.0),
            CommandAuditSpec("C19", "Mixed-Language", "Morning breakfast: 3 ande, 2 slices bread, 1 cup coffee and 500ml water", expectedMinItems = 3, expectedKcalRange = 440.0..510.0, expectedProteinRange = 23.0..29.0, expectedSideWaterMl = 500),
            CommandAuditSpec("C20", "Mixed-Language", "Post workout 1 scoop whey, 1 kela and 30g badam", expectedMinItems = 3, expectedKcalRange = 370.0..430.0, expectedProteinRange = 30.0..35.0),
            CommandAuditSpec("C21", "Mixed-Language", "Dinner maine khaya 2 pulka, 100g paneer, 1 bowl curd and 250ml water", expectedMinItems = 3, expectedKcalRange = 540.0..650.0, expectedProteinRange = 29.0..36.0, expectedSideWaterMl = 250),

            // --- 5. Indian household meals (C22..C26) ---
            CommandAuditSpec("C22", "Indian Household", "2 aloo paratha with 100g curd", expectedMinItems = 2, expectedKcalRange = 580.0..650.0, expectedProteinRange = 14.0..18.5),
            CommandAuditSpec("C23", "Indian Household", "1 bowl rajma chawal", expectedMinItems = 1, expectedKcalRange = 230.0..340.0),
            CommandAuditSpec("C24", "Indian Household", "1 bowl chana and 2 roti", expectedMinItems = 2, expectedKcalRange = 490.0..580.0, expectedProteinRange = 21.0..27.0),
            CommandAuditSpec("C25", "Indian Household", "2 besan chilla and 100g dahi", expectedMinItems = 2, expectedKcalRange = 310.0..440.0, expectedProteinRange = 14.0..20.0),
            CommandAuditSpec("C26", "Indian Household", "1 bowl sprouts and 30g peanuts", expectedMinItems = 2, expectedKcalRange = 270.0..350.0, expectedProteinRange = 14.0..20.0),

            // --- 6. Raw vs cooked weights & yield conversions (C27..C31) ---
            CommandAuditSpec("C27", "Raw vs Cooked", "100g raw rice", expectedMinItems = 1, expectedKcalRange = 335.0..365.0, expectedProteinRange = 6.5..8.5, expectedRawOnAny = true),
            CommandAuditSpec("C28", "Raw vs Cooked", "200g cooked rice", expectedMinItems = 1, expectedKcalRange = 250.0..270.0, expectedProteinRange = 5.0..6.0, expectedRawOnAny = false),
            CommandAuditSpec("C29", "Raw vs Cooked", "50g dry dal", expectedMinItems = 1, expectedKcalRange = 165.0..185.0, expectedProteinRange = 11.0..13.0, expectedRawOnAny = true),
            CommandAuditSpec("C30", "Raw vs Cooked", "50g dry soya chunks", expectedMinItems = 1, expectedKcalRange = 165.0..182.0, expectedProteinRange = 24.5..27.5, expectedRawOnAny = true),
            CommandAuditSpec("C31", "Raw vs Cooked", "150g cooked chicken breast", expectedMinItems = 1, expectedKcalRange = 225.0..255.0, expectedProteinRange = 43.0..49.0, expectedRawOnAny = false),

            // --- 7. Units: g, ml, bowls, katoris, cups, pieces (C32..C35) ---
            CommandAuditSpec("C32", "Units", "180g curd and 1 apple", expectedMinItems = 2, expectedKcalRange = 175.0..205.0, expectedProteinRange = 6.0..7.5),
            CommandAuditSpec("C33", "Units", "2 katori dal", expectedMinItems = 1, expectedKcalRange = 350.0..400.0, expectedProteinRange = 23.0..28.0),
            CommandAuditSpec("C34", "Units", "250ml toned milk", expectedMinItems = 1, expectedKcalRange = 142.0..158.0, expectedProteinRange = 7.5..8.5),
            CommandAuditSpec("C35", "Units", "30g makhana and 1 cup green tea", expectedMinItems = 2, expectedKcalRange = 95.0..120.0),

            // --- 8. Cooking oil, ghee, milk & sugar (C36..C39) ---
            CommandAuditSpec("C36", "Oil/Milk/Sugar", "1 tbsp cooking oil", expectedMinItems = 1, expectedKcalRange = 128.0..142.0),
            CommandAuditSpec("C37", "Oil/Milk/Sugar", "2 tsp ghee", expectedMinItems = 1, expectedKcalRange = 85.0..95.0),
            CommandAuditSpec("C38", "Oil/Milk/Sugar", "2 tsp sugar in 200ml milk", expectedMinItems = 2, expectedKcalRange = 150.0..172.0),
            CommandAuditSpec("C39", "Oil/Milk/Sugar", "1 tbsp honey and 15g butter", expectedMinItems = 2, expectedKcalRange = 140.0..175.0),

            // --- 9. Homemade recipes (C40..C42) ---
            CommandAuditSpec("C40", "Homemade Recipe", "1 serving Mom's Moong Dal Khichdi", expectedMinItems = 1, expectedKcalRange = 310.0..330.0, expectedProteinRange = 11.5..12.5, expectedSource = NutritionDataSource.HOMEMADE_RECIPE),
            CommandAuditSpec("C41", "Homemade Recipe", "1 Overnight Whey Oats", expectedMinItems = 1, expectedKcalRange = 420.0..440.0, expectedProteinRange = 34.0..36.0, expectedSource = NutritionDataSource.HOMEMADE_RECIPE),
            CommandAuditSpec("C42", "Homemade Recipe", "2 servings Home Paneer Bhurji", expectedMinItems = 1, expectedKcalRange = 610.0..630.0, expectedProteinRange = 41.0..43.0, expectedSource = NutritionDataSource.HOMEMADE_RECIPE),

            // --- 10. Packaged foods (C43..C45) ---
            CommandAuditSpec("C43", "Packaged Food", "1 Amul High Protein Buttermilk", expectedMinItems = 1, expectedKcalRange = 104.0..112.0, expectedProteinRange = 14.5..15.5, expectedSource = NutritionDataSource.BARCODE_LOCAL),
            CommandAuditSpec("C44", "Packaged Food", "1 Yoga Bar Protein Bar", expectedMinItems = 1, expectedKcalRange = 240.0..252.0, expectedProteinRange = 19.0..21.0, expectedSource = NutritionDataSource.BARCODE_LOCAL),
            CommandAuditSpec("C45", "Packaged Food", "2 Epigamia Greek Yogurt", expectedMinItems = 1, expectedKcalRange = 158.0..166.0, expectedProteinRange = 14.0..15.0, expectedSource = NutritionDataSource.BARCODE_LOCAL),

            // --- 11. Repeated meals (C46..C47) ---
            CommandAuditSpec("C46", "Repeated Meal", "Same breakfast as yesterday", expectedMinItems = 2, expectedKcalRange = 305.0..325.0, expectedProteinRange = 19.5..21.0, expectedSource = NutritionDataSource.REPEAT_HISTORY),
            CommandAuditSpec("C47", "Repeated Meal", "Repeat my last breakfast", expectedMinItems = 2, expectedKcalRange = 305.0..325.0, expectedSource = NutritionDataSource.REPEAT_HISTORY),

            // --- 12. Missing quantities (C48..C49) — MUST emit clarification, never silently assume ---
            CommandAuditSpec("C48", "Missing Quantity", "Ate rice and dal for lunch", expectedMinItems = 2, expectClarification = true),
            CommandAuditSpec("C49", "Missing Quantity", "Had paneer and roti", expectedMinItems = 2, expectClarification = true),

            // --- 13. Unknown foods & Dietary / Allergy guardrails (C50..C52) ---
            CommandAuditSpec("C50", "Unknown Food", "1 plate cosmic dragonfruit souffle", expectedMinItems = 1, expectUnknownPlaceholder = true),
            CommandAuditSpec("C51", "Allergy Guardrail", "30g peanuts and 250ml milk", allergies = "peanut,dairy", expectedMinItems = 2, expectWarningContains = "peanuts"),
            CommandAuditSpec("C52", "Dietary Guardrail", "150g chicken breast and 2 boiled eggs", diet = "Vegan", expectedMinItems = 2, expectWarningContains = "conflicts with Vegan")
        )

        assertEquals("Audit must contain exactly 52 realistic commands", 52, commands.size)
        val failures = mutableListOf<String>()
        commands.forEach { spec ->
            try {
                runAudit(spec)
            } catch (e: AssertionError) {
                failures.add(e.message ?: spec.id)
            }
        }
        assertTrue(
            "Failed ${failures.size}/52 commands:\n" + failures.joinToString("\n"),
            failures.isEmpty()
        )
    }

    @Test
    fun `inline quick correction updates unknown and estimated items accurately before saving`() {
        val review = AiNutritionEngine.parseNaturalLanguageMeal(
            input = "1 plate mysore pak",
            catalog = catalog,
            foodLogs = emptyList(),
            todayIso = today
        )
        assertEquals(1, review.items.size)
        val unknown = review.items.first()
        assertEquals(NutritionDataSource.UNKNOWN_NEEDS_INPUT, unknown.dataSource)
        assertFalse(unknown.isSelected)
        assertEquals(0.0, unknown.kcal, 0.001)

        // User enters real nutrition values inline before saving
        val edited = AiNutritionEngine.updateItemMacrosInline(
            item = unknown,
            kcal = 280.0,
            proteinG = 4.0,
            grams = 60.0
        )
        assertTrue(edited.isSelected)
        assertEquals(280.0, edited.kcal, 0.001)
        assertEquals(4.0, edited.proteinG, 0.001)
        assertEquals(60.0, edited.gramsEquivalent, 0.001)
        assertEquals(NutritionDataSource.VERIFIED_LOCAL_DB, edited.dataSource)
        assertEquals(EstimationStatus.EXACT_LOG, edited.estimationStatus)
    }

    @Test
    fun `missing portion clarification scales nutrition cleanly when user picks Small or Large`() {
        val review = AiNutritionEngine.parseNaturalLanguageMeal(
            input = "Had rice for dinner",
            catalog = catalog,
            foodLogs = emptyList(),
            todayIso = today
        )
        val rice = review.items.first()
        assertEquals(EstimationStatus.NEEDS_CLARIFICATION, rice.estimationStatus)
        val clar = rice.clarification!!
        assertEquals(3, clar.options.size)

        val largeOpt = clar.options.last()
        val updated = AiNutritionEngine.applyClarificationToItem(rice, largeOpt, catalog)
        assertEquals(EstimationStatus.EXACT_LOG, updated.estimationStatus)
        assertTrue(updated.gramsEquivalent > rice.gramsEquivalent)
        assertTrue(updated.kcal > rice.kcal)
    }
}
