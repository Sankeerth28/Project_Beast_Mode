package com.example.core

import com.example.data.db.FoodItemEntity
import com.example.data.db.FoodLogEntity
import com.example.data.db.PackagedFoodBarcodeEntity
import com.example.data.db.RecipeEntity
import com.example.data.db.SavedMealComboEntity
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Phase 6A / 6.1 — Offline-First AI Nutrition Intelligence Engine.
 *
 * Responsibilities:
 * 1. Deterministic multi-item natural-language meal parsing (English + Hindi + Telugu + mixed food aliases,
 *    Indian household measures like katori/bowl/cup/glass/spoon/plate/piece/handful/scoop/g/ml,
 *    homemade recipes, packaged foods, raw vs cooked handling, relative dates, repeat-meal resolution,
 *    and hydration side-items).
 * 2. Never fabricates unknown macros or silently assumes unspecified portions — missing quantities
 *    trigger explicit portion clarification, and unknown items appear unselected with 0 kcal for inline edit.
 * 3. Strict validation & normalization of untrusted Gemini AI JSON output (text or meal photo),
 *    prioritizing local verified catalog values and flagging estimates with uncertainty ranges.
 * 4. ML Kit Nutrition Label OCR text extraction & local barcode normalization.
 * 5. History-based repeat-meal & saved-combo suggestions (NEVER auto-saving).
 */
object AiNutritionEngine {

    enum class NutritionDataSource(val label: String) {
        VERIFIED_LOCAL_DB("Verified Local DB"),
        HOMEMADE_RECIPE("Homemade Recipe"),
        USER_SAVED_COMBO("Saved Combo"),
        REPEAT_HISTORY("Previous Meal"),
        BARCODE_LOCAL("Barcode / Pack Ref"),
        LABEL_OCR("Nutrition Label OCR"),
        AI_TEXT_ESTIMATE("AI Estimate"),
        AI_PHOTO_ESTIMATE("AI Photo Estimate"),
        OFFLINE_ESTIMATE("Offline Estimate"),
        UNKNOWN_NEEDS_INPUT("Unknown — Enter Macros")
    }

    enum class EstimationStatus(val label: String) {
        EXACT_LOG("Exact / Verified"),
        APPROXIMATE_ESTIMATE("Approximate Estimate"),
        NEEDS_CLARIFICATION("Needs Clarification")
    }

    data class ClarificationOption(
        val id: String,
        val label: String,
        val applyGrams: Double? = null,
        val applyIsRaw: Boolean? = null,
        val extraKcal: Double = 0.0,
        val extraFatG: Double = 0.0,
        val extraCarbsG: Double = 0.0,
        val extraProteinG: Double = 0.0
    )

    data class MealClarificationPrompt(
        val itemId: String,
        val question: String,
        val options: List<ClarificationOption>
    )

    data class ParsedMealItem(
        val itemId: String,
        val foodId: String?,
        val foodName: String,
        val rawPhrase: String,
        val mealCategory: String,
        val quantity: Double,
        val unit: String,
        val gramsEquivalent: Double,
        val isRaw: Boolean,
        val kcal: Double,
        val proteinG: Double,
        val carbsG: Double,
        val fatG: Double,
        val fibreG: Double,
        val dataSource: NutritionDataSource,
        val estimationStatus: EstimationStatus,
        val confidence: Float, // 0.0..1.0
        val kcalMin: Int,
        val kcalMax: Int,
        val preparationNote: String = "",
        val warnings: List<String> = emptyList(),
        val clarification: MealClarificationPrompt? = null,
        val isSelected: Boolean = true
    )

    data class ParsedMealReview(
        val originalInput: String,
        val targetDateIso: String,
        val mealCategory: String,
        val items: List<ParsedMealItem>,
        val sideWaterMl: Int = 0,
        val unresolvedTokens: List<String> = emptyList(),
        val isRepeatIntent: Boolean = false,
        val repeatSourceLabel: String? = null,
        val overallSource: NutritionDataSource = NutritionDataSource.VERIFIED_LOCAL_DB,
        val notes: List<String> = emptyList(),
        val requiresUserConfirmation: Boolean = true
    ) {
        val selectedItems: List<ParsedMealItem> get() = items.filter { it.isSelected }
        val totalKcal: Double get() = BeastCalculations.round1(selectedItems.sumOf { it.kcal })
        val totalProteinG: Double get() = BeastCalculations.round1(selectedItems.sumOf { it.proteinG })
        val totalCarbsG: Double get() = BeastCalculations.round1(selectedItems.sumOf { it.carbsG })
        val totalFatG: Double get() = BeastCalculations.round1(selectedItems.sumOf { it.fatG })
        val totalFibreG: Double get() = BeastCalculations.round1(selectedItems.sumOf { it.fibreG })
        val hasWarnings: Boolean get() = selectedItems.any { it.warnings.isNotEmpty() }
        val hasClarifications: Boolean get() = selectedItems.any { it.clarification != null }
    }

    data class RawAiFoodCandidate(
        val name: String,
        val quantity: Double,
        val unit: String,
        val estimatedGrams: Double,
        val isRaw: Boolean = false,
        val mealCategory: String = "",
        val kcal: Double? = null,
        val proteinG: Double? = null,
        val carbsG: Double? = null,
        val fatG: Double? = null,
        val fibreG: Double? = null,
        val confidence: Float = 0.65f,
        val preparationNote: String = "",
        val ambiguityNote: String = ""
    )

    data class ParsedNutritionLabel(
        val productNameHint: String,
        val servingSizeG: Double,
        val kcalPer100g: Double,
        val proteinPer100g: Double,
        val carbsPer100g: Double,
        val fatPer100g: Double,
        val fibrePer100g: Double,
        val ingredientsText: String,
        val detectedFieldsCount: Int,
        val basisWasPerServing: Boolean,
        val summary: String
    )

    data class SmartMealShortcut(
        val id: String,
        val title: String,
        val subtitle: String,
        val mealCategory: String,
        val estimatedKcal: Int,
        val estimatedProteinG: Int,
        val source: NutritionDataSource,
        val items: List<ParsedMealItem>,
        val comboId: String? = null
    )

    private data class FallbackMacroRef(
        val displayName: String,
        val defaultUnit: String,
        val gramsPerUnit: Double,
        val kcalPer100g: Double,
        val proteinPer100g: Double,
        val carbsPer100g: Double,
        val fatPer100g: Double,
        val fibrePer100g: Double,
        val clarificationKind: String? = null // "BEVERAGE_MILK_SUGAR", "CURRY_OIL", "COOKED_RAW"
    )

    private val numberWords = mapOf(
        "a" to 1.0, "an" to 1.0, "one" to 1.0, "two" to 2.0, "three" to 3.0,
        "four" to 4.0, "five" to 5.0, "six" to 6.0, "seven" to 7.0, "eight" to 8.0,
        "nine" to 9.0, "ten" to 10.0, "eleven" to 11.0, "twelve" to 12.0,
        "half" to 0.5, "quarter" to 0.25, "couple" to 2.0,
        // Hindi number words
        "ek" to 1.0, "do" to 2.0, "teen" to 3.0, "chaar" to 4.0, "char" to 4.0,
        "paanch" to 5.0, "panch" to 5.0, "chhe" to 6.0, "aadha" to 0.5, "adha" to 0.5,
        // Telugu number words
        "oka" to 1.0, "okati" to 1.0, "rendu" to 2.0, "moodu" to 3.0, "naalugu" to 4.0,
        "aidu" to 5.0, "aaru" to 6.0, "ara" to 0.5
    )

    /** Household unit conversion table to grams/ml. */
    private val householdUnitsGrams = mapOf(
        "g" to 1.0, "gm" to 1.0, "gms" to 1.0, "gram" to 1.0, "grams" to 1.0,
        "kg" to 1000.0,
        "ml" to 1.0, "l" to 1000.0, "litre" to 1000.0, "liter" to 1000.0, "litres" to 1000.0, "liters" to 1000.0,
        "katori" to 150.0, "katoris" to 150.0, "katora" to 150.0, "ginne" to 150.0,
        "bowl" to 200.0, "bowls" to 200.0,
        "cup" to 200.0, "cups" to 200.0,
        "glass" to 250.0, "glasses" to 250.0,
        "bottle" to 500.0, "bottles" to 500.0,
        "tbsp" to 15.0, "tablespoon" to 15.0, "tablespoons" to 15.0, "spoon" to 15.0, "spoons" to 15.0, "chamach" to 15.0, "chammach" to 15.0,
        "tsp" to 5.0, "teaspoon" to 5.0, "teaspoons" to 5.0,
        "plate" to 300.0, "plates" to 300.0,
        "handful" to 30.0, "handfuls" to 30.0, "mutthi" to 30.0,
        "scoop" to 33.0, "scoops" to 33.0,
        "slice" to 30.0, "slices" to 30.0,
        "serving" to -1.0, "servings" to -1.0, "pack" to -1.0, "packet" to -1.0, "bar" to -1.0,
        "piece" to -1.0, "pieces" to -1.0, "pc" to -1.0, "pcs" to -1.0, "medium" to -1.0, "large" to -1.0, "small" to -1.0
    )

    /** Multilingual aliases (English, Hindi, Telugu, Indian dishes) -> canonical local FoodItemEntity.id */
    private val aliasToCatalogId: List<Pair<String, String>> = listOf(
        // Egg whites before whole eggs (longest match first!)
        "egg whites" to "egg_white",
        "egg white" to "egg_white",
        "boiled egg white" to "egg_white",
        "boiled eggs" to "large_egg",
        "boiled egg" to "large_egg",
        "whole eggs" to "large_egg",
        "whole egg" to "large_egg",
        "egg omelette" to "large_egg",
        "omelette" to "large_egg",
        "omelet" to "large_egg",
        "egg bhurji" to "large_egg",
        "scrambled eggs" to "large_egg",
        "eggs" to "large_egg",
        "egg" to "large_egg",
        "ande" to "large_egg",
        "anda" to "large_egg",
        "gudlu" to "large_egg",
        "guddu" to "large_egg",
        // Soya
        "soya chunks" to "dry_soya_chunks",
        "soy chunks" to "dry_soya_chunks",
        "meal maker" to "dry_soya_chunks",
        "mealmaker" to "dry_soya_chunks",
        "nutrela" to "dry_soya_chunks",
        "soya" to "dry_soya_chunks",
        // Milk & Dairy
        "buttermilk" to "buttermilk_chaas",
        "chaas" to "buttermilk_chaas",
        "majjiga" to "buttermilk_chaas",
        "toned milk" to "milk_toned",
        "milk" to "milk_toned",
        "doodh" to "milk_toned",
        "dudh" to "milk_toned",
        "paalu" to "milk_toned",
        "palu" to "milk_toned",
        "curd" to "curd_dahi",
        "dahi" to "curd_dahi",
        "yogurt" to "curd_dahi",
        "yoghurt" to "curd_dahi",
        "perugu" to "curd_dahi",
        "paneer" to "paneer_lowfat",
        "cottage cheese" to "paneer_lowfat",
        "tofu" to "tofu_firm",
        "ghee" to "ghee",
        "neyyi" to "ghee",
        // Dal & Pulses
        "roasted chana" to "roasted_chana",
        "bhuna chana" to "roasted_chana",
        "chana sattu" to "chana_sattu",
        "sattu" to "chana_sattu",
        "rajma" to "rajma_cooked",
        "kidney beans" to "rajma_cooked",
        "chole" to "cooked_chana",
        "chana" to "cooked_chana",
        "chickpeas" to "cooked_chana",
        "senagalu" to "cooked_chana",
        "urad dal" to "urad_dal_dry",
        "sambar" to "sambar",
        "sambhar" to "sambar",
        "toor dal" to "cooked_dal_katori",
        "moong dal" to "cooked_dal_katori",
        "masoor dal" to "cooked_dal_katori",
        "dal" to "cooked_dal_katori",
        "daal" to "cooked_dal_katori",
        "pappu" to "cooked_dal_katori",
        // Rice, Roti, Breakfast
        "cooked rice" to "cooked_rice",
        "white rice" to "cooked_rice",
        "brown rice" to "cooked_rice",
        "steamed rice" to "cooked_rice",
        "rice" to "cooked_rice",
        "chawal" to "cooked_rice",
        "bhat" to "cooked_rice",
        "annam" to "cooked_rice",
        "phulka" to "roti_wheat",
        "pulka" to "roti_wheat",
        "chapati" to "roti_wheat",
        "chapathi" to "roti_wheat",
        "chapatis" to "roti_wheat",
        "rotis" to "roti_wheat",
        "roti" to "roti_wheat",
        "oats" to "oats_rolled",
        "oatmeal" to "oats_rolled",
        "poha" to "poha_cooked",
        "atukulu" to "poha_cooked",
        "upma" to "upma_cooked",
        "idlis" to "idli_steamed",
        "idli" to "idli_steamed",
        "idly" to "idli_steamed",
        "dosas" to "dosa_plain",
        "dosa" to "dosa_plain",
        "dose" to "dosa_plain",
        // Meat & Fish
        "chicken breast" to "chicken_breast_raw",
        "grilled chicken" to "chicken_breast_raw",
        "chicken curry" to "chicken_breast_raw",
        "chicken" to "chicken_breast_raw",
        "murgi" to "chicken_breast_raw",
        "kodi" to "chicken_breast_raw",
        "fish" to "fish_rohu_raw",
        "machli" to "fish_rohu_raw",
        "chepa" to "fish_rohu_raw",
        // Fruit, Veggies, Nuts, Oil, Whey
        "sweet potato" to "sweet_potato_boiled",
        "potato" to "potato_boiled",
        "aloo" to "potato_boiled",
        "bananas" to "banana",
        "banana" to "banana",
        "kela" to "banana",
        "aratipandu" to "banana",
        "apple" to "apple_fresh",
        "seb" to "apple_fresh",
        "peanuts" to "peanuts_raw",
        "peanut" to "peanuts_raw",
        "groundnuts" to "peanuts_raw",
        "groundnut" to "peanuts_raw",
        "moongfali" to "peanuts_raw",
        "palli" to "peanuts_raw",
        "salad" to "cucumber_salad",
        "cucumber" to "cucumber_salad",
        "sabzi" to "mixed_veg_sabzi",
        "subzi" to "mixed_veg_sabzi",
        "bhaji" to "mixed_veg_sabzi",
        "kura" to "mixed_veg_sabzi",
        "curry" to "mixed_veg_sabzi",
        "cooking oil" to "cooking_oil",
        "olive oil" to "cooking_oil",
        "mustard oil" to "cooking_oil",
        "sunflower oil" to "cooking_oil",
        "oil" to "cooking_oil",
        "tel" to "cooking_oil",
        "nune" to "cooking_oil",
        "whey isolate" to "whey_isolate",
        "whey protein" to "whey_concentrate",
        "protein shake" to "whey_concentrate",
        "whey" to "whey_concentrate"
    )

    /** Extra offline dishes/beverages/ingredients not in the core 36 catalog so everyday Indian/global meals still work offline. */
    private val extraFallbackRefs: List<Pair<String, FallbackMacroRef>> = listOf(
        "masala dosa" to FallbackMacroRef("Masala Dosa (Est)", "piece", 150.0, 215.0, 4.8, 34.0, 6.8, 2.2, "CURRY_OIL"),
        "pesarattu" to FallbackMacroRef("Pesarattu / Green Moong Dosa (Est)", "piece", 90.0, 165.0, 7.2, 24.0, 4.2, 3.8, "CURRY_OIL"),
        "uttapam" to FallbackMacroRef("Veg Uttapam (Est)", "piece", 110.0, 175.0, 4.6, 30.0, 3.8, 2.5, "CURRY_OIL"),
        "medu vada" to FallbackMacroRef("Medu Vada (Est)", "piece", 55.0, 290.0, 8.2, 32.0, 14.5, 3.2, "CURRY_OIL"),
        "vada" to FallbackMacroRef("Medu Vada (Est)", "piece", 55.0, 290.0, 8.2, 32.0, 14.5, 3.2, "CURRY_OIL"),
        "rasam" to FallbackMacroRef("Tomato / Pepper Rasam (Est)", "katori", 150.0, 32.0, 1.1, 5.2, 0.7, 0.8, null),
        "pongal" to FallbackMacroRef("Ven Pongal (Est)", "bowl", 200.0, 148.0, 4.5, 22.5, 4.5, 1.8, "CURRY_OIL"),
        "pulao" to FallbackMacroRef("Veg Pulao (Est)", "bowl", 220.0, 155.0, 3.6, 26.0, 4.0, 2.0, "CURRY_OIL"),
        "pulav" to FallbackMacroRef("Veg Pulao (Est)", "bowl", 220.0, 155.0, 3.6, 26.0, 4.0, 2.0, "CURRY_OIL"),
        "aloo paratha" to FallbackMacroRef("Aloo Paratha (Est)", "piece", 110.0, 255.0, 5.8, 38.0, 8.8, 4.0, "CURRY_OIL"),
        "paratha" to FallbackMacroRef("Wheat Paratha (Est)", "piece", 70.0, 290.0, 7.5, 45.0, 9.0, 5.5, "CURRY_OIL"),
        "poori" to FallbackMacroRef("Wheat Poori (Est)", "piece", 35.0, 310.0, 7.0, 42.0, 13.0, 4.5, "CURRY_OIL"),
        "puri" to FallbackMacroRef("Wheat Poori (Est)", "piece", 35.0, 310.0, 7.0, 42.0, 13.0, 4.5, "CURRY_OIL"),
        "paneer bhurji" to FallbackMacroRef("Paneer Bhurji (Est)", "katori", 150.0, 235.0, 14.5, 5.5, 17.5, 1.2, "CURRY_OIL"),
        "besan chilla" to FallbackMacroRef("Besan Chilla (Est)", "piece", 75.0, 175.0, 8.5, 22.0, 5.8, 4.0, "CURRY_OIL"),
        "moong dal chilla" to FallbackMacroRef("Moong Dal Chilla (Est)", "piece", 75.0, 168.0, 9.2, 21.0, 5.0, 3.8, "CURRY_OIL"),
        "chilla" to FallbackMacroRef("Lentil / Besan Chilla (Est)", "piece", 75.0, 172.0, 8.6, 21.5, 5.4, 3.8, "CURRY_OIL"),
        "moong sprouts" to FallbackMacroRef("Moong Sprouts (Est)", "katori", 100.0, 65.0, 5.8, 10.0, 0.4, 3.5, null),
        "sprouts" to FallbackMacroRef("Mixed Sprouts (Est)", "katori", 100.0, 65.0, 5.8, 10.0, 0.4, 3.5, null),
        "makhana" to FallbackMacroRef("Roasted Makhana / Fox Nuts (Est)", "cup", 30.0, 347.0, 9.7, 76.9, 0.1, 14.5, null),
        "chicken biryani" to FallbackMacroRef("Chicken Biryani (Est)", "plate", 300.0, 178.0, 9.5, 22.0, 5.8, 1.2, "CURRY_OIL"),
        "veg biryani" to FallbackMacroRef("Veg Biryani (Est)", "plate", 280.0, 152.0, 3.6, 25.5, 4.2, 2.0, "CURRY_OIL"),
        "biryani" to FallbackMacroRef("Biryani (Est)", "plate", 300.0, 172.0, 8.0, 23.0, 5.5, 1.4, "CURRY_OIL"),
        "khichdi" to FallbackMacroRef("Dal Khichdi (Est)", "bowl", 220.0, 128.0, 4.8, 21.5, 2.4, 2.2, "CURRY_OIL"),
        "chutney" to FallbackMacroRef("Coconut / Mint Chutney (Est)", "tbsp", 30.0, 140.0, 2.2, 8.5, 10.5, 3.0, null),
        "peanut butter" to FallbackMacroRef("Peanut Butter (Est)", "tbsp", 16.0, 600.0, 26.0, 20.0, 48.0, 8.0, null),
        "bread" to FallbackMacroRef("Whole Wheat Bread Slice (Est)", "slice", 30.0, 255.0, 9.5, 47.0, 3.2, 6.0, null),
        "toast" to FallbackMacroRef("Whole Wheat Toast (Est)", "slice", 30.0, 255.0, 9.5, 47.0, 3.2, 6.0, null),
        "sugar" to FallbackMacroRef("Table Sugar / Chini", "tsp", 5.0, 400.0, 0.0, 100.0, 0.0, 0.0, null),
        "chini" to FallbackMacroRef("Table Sugar / Chini", "tsp", 5.0, 400.0, 0.0, 100.0, 0.0, 0.0, null),
        "chekkera" to FallbackMacroRef("Table Sugar / Chekkera", "tsp", 5.0, 400.0, 0.0, 100.0, 0.0, 0.0, null),
        "jaggery" to FallbackMacroRef("Jaggery / Gud / Bellam", "tbsp", 15.0, 383.0, 0.4, 95.0, 0.1, 0.0, null),
        "gud" to FallbackMacroRef("Jaggery / Gud", "tbsp", 15.0, 383.0, 0.4, 95.0, 0.1, 0.0, null),
        "bellam" to FallbackMacroRef("Jaggery / Bellam", "tbsp", 15.0, 383.0, 0.4, 95.0, 0.1, 0.0, null),
        "butter" to FallbackMacroRef("Butter / Makkhan", "tsp", 5.0, 717.0, 0.9, 0.1, 81.0, 0.0, null),
        "makkhan" to FallbackMacroRef("Butter / Makkhan", "tsp", 5.0, 717.0, 0.9, 0.1, 81.0, 0.0, null),
        "honey" to FallbackMacroRef("Honey / Shahad", "tsp", 7.0, 304.0, 0.3, 82.4, 0.0, 0.2, null),
        "almonds" to FallbackMacroRef("Almonds / Badam (Est)", "handful", 20.0, 579.0, 21.2, 21.6, 49.9, 12.5, null),
        "almond" to FallbackMacroRef("Almonds / Badam (Est)", "piece", 1.2, 579.0, 21.2, 21.6, 49.9, 12.5, null),
        "badam" to FallbackMacroRef("Almonds / Badam (Est)", "piece", 1.2, 579.0, 21.2, 21.6, 49.9, 12.5, null),
        "walnuts" to FallbackMacroRef("Walnuts (Est)", "handful", 20.0, 654.0, 15.2, 13.7, 65.2, 6.7, null),
        "cashews" to FallbackMacroRef("Cashews / Kaju (Est)", "handful", 20.0, 553.0, 18.2, 30.2, 43.8, 3.3, null),
        "kaju" to FallbackMacroRef("Cashews / Kaju (Est)", "handful", 20.0, 553.0, 18.2, 30.2, 43.8, 3.3, null),
        "black coffee" to FallbackMacroRef("Black Coffee (No Sugar)", "cup", 200.0, 2.0, 0.1, 0.2, 0.0, 0.0, null),
        "coffee" to FallbackMacroRef("Coffee (Milk & Light Sugar Est)", "cup", 180.0, 48.0, 1.8, 6.2, 1.7, 0.0, "BEVERAGE_MILK_SUGAR"),
        "chai" to FallbackMacroRef("Chai / Milk Tea (Est)", "cup", 150.0, 52.0, 1.7, 7.2, 1.7, 0.0, "BEVERAGE_MILK_SUGAR"),
        "tea" to FallbackMacroRef("Tea / Chai (Est)", "cup", 150.0, 48.0, 1.5, 6.8, 1.5, 0.0, "BEVERAGE_MILK_SUGAR"),
        "green tea" to FallbackMacroRef("Green Tea (Unsweetened)", "cup", 200.0, 1.0, 0.0, 0.2, 0.0, 0.0, null),
        "protein bar" to FallbackMacroRef("Protein Bar (Check Label)", "piece", 60.0, 370.0, 30.0, 38.0, 11.0, 6.0, null)
    )

    /**
     * Offline deterministic parser for natural-language meals & repeat intents.
     * Always returns an editable [ParsedMealReview] and NEVER auto-saves.
     */
    fun parseNaturalLanguageMeal(
        input: String,
        catalog: List<FoodItemEntity>,
        foodLogs: List<FoodLogEntity>,
        savedCombos: List<SavedMealComboEntity> = emptyList(),
        dietaryPreference: String = "",
        allergiesCsv: String = "",
        todayIso: String = DateUtils.todayIso(),
        defaultMealCategory: String? = null,
        recipes: List<RecipeEntity> = emptyList(),
        packagedFoods: List<PackagedFoodBarcodeEntity> = emptyList()
    ): ParsedMealReview {
        val cleaned = input.trim()
        if (cleaned.isBlank()) {
            return ParsedMealReview(
                originalInput = input,
                targetDateIso = todayIso,
                mealCategory = defaultMealCategory ?: inferMealCategoryFromClock(),
                items = emptyList(),
                notes = listOf("Enter or speak what you ate to preview macros before saving.")
            )
        }

        val lower = cleaned.lowercase()
        val targetDate = detectTargetDate(lower, todayIso)
        val mealCategory = detectMealCategory(lower) ?: defaultMealCategory ?: inferMealCategoryFromClock()

        // 1. Check repeat-meal intents ("same breakfast as yesterday", "repeat yesterday's dinner", "log my usual lunch")
        val repeatResult = tryResolveRepeatIntent(
            lower = lower,
            originalInput = cleaned,
            targetDateIso = targetDate,
            mealCategory = mealCategory,
            foodLogs = foodLogs,
            savedCombos = savedCombos,
            dietaryPreference = dietaryPreference,
            allergiesCsv = allergiesCsv,
            todayIso = todayIso
        )
        if (repeatResult != null) return repeatResult

        // 2. Check exact saved combo name match
        val matchedCombo = savedCombos.firstOrNull { combo ->
            val cname = combo.name.trim().lowercase()
            cname.length >= 4 && lower.contains(cname)
        }
        if (matchedCombo != null) {
            val comboItems = deserializeComboItems(matchedCombo, mealCategory, dietaryPreference, allergiesCsv)
            if (comboItems.isNotEmpty()) {
                return ParsedMealReview(
                    originalInput = cleaned,
                    targetDateIso = targetDate,
                    mealCategory = mealCategory,
                    items = comboItems,
                    isRepeatIntent = true,
                    repeatSourceLabel = "Saved Combo: ${matchedCombo.name}",
                    overallSource = NutritionDataSource.USER_SAVED_COMBO,
                    notes = listOf("Loaded from your saved combo '${matchedCombo.name}'. Edit portions if needed before saving.")
                )
            }
        }

        // 3. Split multi-item natural language sentence into clauses
        val stripped = stripLeadingFiller(cleaned)
        val rawSegments = splitIntoFoodSegments(stripped)

        var sideWaterMl = 0
        val parsedItems = mutableListOf<ParsedMealItem>()
        val unresolved = mutableListOf<String>()

        rawSegments.forEachIndexed { idx, segment ->
            val segLower = segment.lowercase().trim()
            if (segLower.isBlank()) return@forEachIndexed

            // Detect water side-item inside a meal sentence ("Add 500 ml water and one banana")
            val waterMl = parseWaterOnlySegment(segLower)
            if (waterMl != null) {
                sideWaterMl += waterMl
                return@forEachIndexed
            }

            val parsed = parseSingleFoodSegment(
                index = idx,
                segment = segment,
                mealCategory = mealCategory,
                catalog = catalog,
                recipes = recipes,
                packagedFoods = packagedFoods,
                dietaryPreference = dietaryPreference,
                allergiesCsv = allergiesCsv
            )
            if (parsed != null) {
                parsedItems.add(parsed)
            } else {
                unresolved.add(segment)
                // Add an UNSELECTED inline-editable placeholder with 0 fabricated macros
                parsedItems.add(
                    ParsedMealItem(
                        itemId = "unk_$idx",
                        foodId = null,
                        foodName = segment.trim(),
                        rawPhrase = segment,
                        mealCategory = mealCategory,
                        quantity = 1.0,
                        unit = "serving",
                        gramsEquivalent = 100.0,
                        isRaw = false,
                        kcal = 0.0,
                        proteinG = 0.0,
                        carbsG = 0.0,
                        fatG = 0.0,
                        fibreG = 0.0,
                        dataSource = NutritionDataSource.UNKNOWN_NEEDS_INPUT,
                        estimationStatus = EstimationStatus.NEEDS_CLARIFICATION,
                        confidence = 0.0f,
                        kcalMin = 0,
                        kcalMax = 0,
                        preparationNote = "Unrecognized item",
                        warnings = listOf("Unknown food — nutrition NOT fabricated. Enter kcal/protein inline or use AI Assist before selecting."),
                        clarification = null,
                        isSelected = false
                    )
                )
            }
        }

        val resolvedSelected = parsedItems.filter { it.dataSource != NutritionDataSource.UNKNOWN_NEEDS_INPUT }
        val overallSource = when {
            resolvedSelected.isEmpty() -> NutritionDataSource.UNKNOWN_NEEDS_INPUT
            resolvedSelected.all { it.dataSource == NutritionDataSource.VERIFIED_LOCAL_DB } -> NutritionDataSource.VERIFIED_LOCAL_DB
            resolvedSelected.all { it.dataSource == NutritionDataSource.HOMEMADE_RECIPE } -> NutritionDataSource.HOMEMADE_RECIPE
            resolvedSelected.all { it.dataSource == NutritionDataSource.BARCODE_LOCAL } -> NutritionDataSource.BARCODE_LOCAL
            else -> NutritionDataSource.OFFLINE_ESTIMATE
        }

        val notes = mutableListOf<String>()
        if (unresolved.isNotEmpty()) {
            notes.add("Unrecognized items (${unresolved.joinToString(", ")}) left unselected with 0 fabricated macros — edit inline or use AI Assist.")
        }
        if (sideWaterMl > 0) {
            notes.add("Detected +$sideWaterMl ml water alongside your meal — will be logged to Hydration when you confirm.")
        }

        return ParsedMealReview(
            originalInput = cleaned,
            targetDateIso = targetDate,
            mealCategory = mealCategory,
            items = parsedItems,
            sideWaterMl = sideWaterMl,
            unresolvedTokens = unresolved,
            overallSource = overallSource,
            notes = notes
        )
    }

    /**
     * Validates untrusted structured JSON output from Gemini (text or photo) and grounds every
     * item in the local verified catalog whenever possible. Rejects negative/NaN/out-of-bounds values.
     */
    fun validateAndBuildStructuredAiMeal(
        originalInput: String,
        candidates: List<RawAiFoodCandidate>,
        catalog: List<FoodItemEntity>,
        isPhotoSource: Boolean,
        dietaryPreference: String,
        allergiesCsv: String,
        targetDateIso: String = DateUtils.todayIso(),
        defaultMealCategory: String = inferMealCategoryFromClock()
    ): ParsedMealReview {
        val items = mutableListOf<ParsedMealItem>()
        val notes = mutableListOf<String>()
        var rejectedCount = 0

        candidates.take(12).forEachIndexed { idx, cand ->
            val name = cand.name.trim()
            if (name.isBlank() || name.length > 100) {
                rejectedCount++
                return@forEachIndexed
            }
            val safeQty = cand.quantity.takeIf { it.isFinite() && it > 0.0 && it <= 5000.0 } ?: 1.0
            val safeGrams = cand.estimatedGrams.takeIf { it.isFinite() && it > 0.0 && it <= 5000.0 }
                ?: inferReasonableGrams(safeQty, cand.unit.lowercase())
            val safeConfidence = cand.confidence.takeIf { it.isFinite() }?.coerceIn(0.15f, 0.98f) ?: 0.65f
            val mealCat = normalizeMealCategory(cand.mealCategory).ifBlank { defaultMealCategory }

            val matchedFood = findCatalogMatch(name.lowercase(), catalog)
            if (matchedFood != null) {
                val computed = BeastCalculations.computeFoodMacros(
                    quantityAmount = safeGrams,
                    gramsPerUnit = 1.0,
                    foodIsRawRef = matchedFood.isRawRef,
                    entryIsRaw = cand.isRaw,
                    cookedYieldFactor = matchedFood.cookedYieldFactor,
                    kcalPer100g = matchedFood.kcalPer100g,
                    proteinPer100g = matchedFood.proteinPer100g,
                    carbsPer100g = matchedFood.carbsPer100g,
                    fatPer100g = matchedFood.fatPer100g,
                    fibrePer100g = matchedFood.fibrePer100g
                )
                val spreadPct = if (isPhotoSource) (1.0 - safeConfidence * 0.65).coerceIn(0.12, 0.35) else 0.12
                val kcalMin = max(0, (computed.kcal * (1.0 - spreadPct)).roundToInt())
                val kcalMax = max(kcalMin, (computed.kcal * (1.0 + spreadPct)).roundToInt())
                val compat = PersonalizedNutritionEngine.evaluateTextCompatibility(
                    text = "${matchedFood.name} ${matchedFood.category} ${cand.preparationNote}",
                    dietaryPreference = dietaryPreference,
                    allergiesCsv = allergiesCsv,
                    hasDetailedIngredients = true
                )
                val warnings = buildItemWarnings(compat, isPhotoSource, safeConfidence, cand.ambiguityNote)
                val clarification = buildClarificationForFood(
                    itemId = "ai_$idx",
                    foodName = matchedFood.name,
                    grams = safeGrams,
                    isRaw = cand.isRaw,
                    ambiguityHint = cand.ambiguityNote
                )
                items.add(
                    ParsedMealItem(
                        itemId = "ai_$idx",
                        foodId = matchedFood.id,
                        foodName = matchedFood.name,
                        rawPhrase = name,
                        mealCategory = mealCat,
                        quantity = BeastCalculations.round1(safeQty),
                        unit = cand.unit.ifBlank { "g" },
                        gramsEquivalent = computed.gramsEquivalent,
                        isRaw = cand.isRaw,
                        kcal = computed.kcal,
                        proteinG = computed.proteinG,
                        carbsG = computed.carbsG,
                        fatG = computed.fatG,
                        fibreG = computed.fibreG,
                        dataSource = if (isPhotoSource) NutritionDataSource.AI_PHOTO_ESTIMATE else NutritionDataSource.VERIFIED_LOCAL_DB,
                        estimationStatus = when {
                            clarification != null || cand.ambiguityNote.isNotBlank() -> EstimationStatus.NEEDS_CLARIFICATION
                            isPhotoSource -> EstimationStatus.APPROXIMATE_ESTIMATE
                            else -> EstimationStatus.EXACT_LOG
                        },
                        confidence = safeConfidence,
                        kcalMin = kcalMin,
                        kcalMax = kcalMax,
                        preparationNote = cand.preparationNote,
                        warnings = warnings,
                        clarification = clarification
                    )
                )
            } else {
                // Validate untrusted AI numeric macros strictly
                val rawKcal = cand.kcal?.takeIf { it.isFinite() && it in 0.0..4500.0 }
                val rawP = cand.proteinG?.takeIf { it.isFinite() && it in 0.0..300.0 } ?: 0.0
                val rawC = cand.carbsG?.takeIf { it.isFinite() && it in 0.0..600.0 } ?: 0.0
                val rawF = cand.fatG?.takeIf { it.isFinite() && it in 0.0..300.0 } ?: 0.0
                val rawFib = cand.fibreG?.takeIf { it.isFinite() && it in 0.0..150.0 } ?: 0.0
                val macroDerivedKcal = BeastCalculations.round1(rawP * 4.0 + rawC * 4.0 + rawF * 9.0)
                val finalKcal = when {
                    rawKcal == null -> macroDerivedKcal
                    rawKcal == 0.0 && macroDerivedKcal > 5.0 -> macroDerivedKcal
                    else -> BeastCalculations.round1(rawKcal)
                }
                if (finalKcal <= 0.0 && rawP == 0.0 && rawC == 0.0 && rawF == 0.0) {
                    rejectedCount++
                    return@forEachIndexed
                }
                val spreadPct = if (isPhotoSource) 0.25 else 0.18
                val kcalMin = max(0, (finalKcal * (1.0 - spreadPct)).roundToInt())
                val kcalMax = max(kcalMin, (finalKcal * (1.0 + spreadPct)).roundToInt())
                val compat = PersonalizedNutritionEngine.evaluateTextCompatibility(
                    text = "$name ${cand.preparationNote}",
                    dietaryPreference = dietaryPreference,
                    allergiesCsv = allergiesCsv,
                    hasDetailedIngredients = false
                )
                val warnings = buildItemWarnings(compat, isPhotoSource, safeConfidence, cand.ambiguityNote)
                items.add(
                    ParsedMealItem(
                        itemId = "ai_$idx",
                        foodId = null,
                        foodName = name,
                        rawPhrase = name,
                        mealCategory = mealCat,
                        quantity = BeastCalculations.round1(safeQty),
                        unit = cand.unit.ifBlank { "serving" },
                        gramsEquivalent = BeastCalculations.round1(safeGrams),
                        isRaw = cand.isRaw,
                        kcal = finalKcal,
                        proteinG = BeastCalculations.round1(rawP),
                        carbsG = BeastCalculations.round1(rawC),
                        fatG = BeastCalculations.round1(rawF),
                        fibreG = BeastCalculations.round1(rawFib),
                        dataSource = if (isPhotoSource) NutritionDataSource.AI_PHOTO_ESTIMATE else NutritionDataSource.AI_TEXT_ESTIMATE,
                        estimationStatus = EstimationStatus.APPROXIMATE_ESTIMATE,
                        confidence = safeConfidence,
                        kcalMin = kcalMin,
                        kcalMax = kcalMax,
                        preparationNote = cand.preparationNote,
                        warnings = warnings,
                        clarification = buildClarificationForFood("ai_$idx", name, safeGrams, cand.isRaw, cand.ambiguityNote)
                    )
                )
            }
        }

        if (isPhotoSource) {
            notes.add("Photo macros are visual estimates — hidden oil, ghee, sauces, and plate depth cannot be measured from an image. Review and edit before saving.")
        }
        if (rejectedCount > 0) {
            notes.add("Ignored $rejectedCount invalid/out-of-bounds AI field(s) for safety.")
        }

        return ParsedMealReview(
            originalInput = originalInput,
            targetDateIso = targetDateIso,
            mealCategory = defaultMealCategory,
            items = items,
            overallSource = if (isPhotoSource) NutritionDataSource.AI_PHOTO_ESTIMATE else NutritionDataSource.AI_TEXT_ESTIMATE,
            notes = notes,
            requiresUserConfirmation = true
        )
    }

    /**
     * Parses a ClarificationOption applied by the user to an item inside the review card.
     */
    fun applyClarificationToItem(
        item: ParsedMealItem,
        option: ClarificationOption,
        catalog: List<FoodItemEntity>
    ): ParsedMealItem {
        val newGrams = option.applyGrams ?: item.gramsEquivalent
        val newIsRaw = option.applyIsRaw ?: item.isRaw
        val catalogFood = item.foodId?.let { id -> catalog.firstOrNull { it.id == id } }

        val baseKcal: Double
        val baseP: Double
        val baseC: Double
        val baseF: Double
        val baseFib: Double

        if (catalogFood != null) {
            val computed = BeastCalculations.computeFoodMacros(
                quantityAmount = newGrams,
                gramsPerUnit = 1.0,
                foodIsRawRef = catalogFood.isRawRef,
                entryIsRaw = newIsRaw,
                cookedYieldFactor = catalogFood.cookedYieldFactor,
                kcalPer100g = catalogFood.kcalPer100g,
                proteinPer100g = catalogFood.proteinPer100g,
                carbsPer100g = catalogFood.carbsPer100g,
                fatPer100g = catalogFood.fatPer100g,
                fibrePer100g = catalogFood.fibrePer100g
            )
            baseKcal = computed.kcal
            baseP = computed.proteinG
            baseC = computed.carbsG
            baseF = computed.fatG
            baseFib = computed.fibreG
        } else {
            val scale = if (item.gramsEquivalent > 0.0) newGrams / item.gramsEquivalent else 1.0
            baseKcal = item.kcal * scale
            baseP = item.proteinG * scale
            baseC = item.carbsG * scale
            baseF = item.fatG * scale
            baseFib = item.fibreG * scale
        }

        val finalKcal = BeastCalculations.round1(max(0.0, baseKcal + option.extraKcal))
        val finalP = BeastCalculations.round1(max(0.0, baseP + option.extraProteinG))
        val finalC = BeastCalculations.round1(max(0.0, baseC + option.extraCarbsG))
        val finalF = BeastCalculations.round1(max(0.0, baseF + option.extraFatG))
        val finalFib = BeastCalculations.round1(max(0.0, baseFib))

        return item.copy(
            gramsEquivalent = BeastCalculations.round1(newGrams),
            isRaw = newIsRaw,
            kcal = finalKcal,
            proteinG = finalP,
            carbsG = finalC,
            fatG = finalF,
            fibreG = finalFib,
            kcalMin = max(0, (finalKcal * 0.92).roundToInt()),
            kcalMax = max(1, (finalKcal * 1.08).roundToInt()),
            estimationStatus = EstimationStatus.EXACT_LOG,
            preparationNote = listOf(item.preparationNote, option.label).filter { it.isNotBlank() }.joinToString(" • "),
            clarification = null
        )
    }

    /**
     * Scales an existing review item when the user adjusts quantity or grams in the review card.
     */
    fun scaleReviewItemGrams(item: ParsedMealItem, newGrams: Double): ParsedMealItem {
        val safeGrams = newGrams.coerceIn(1.0, 5000.0)
        val ratio = if (item.gramsEquivalent > 0.0) safeGrams / item.gramsEquivalent else 1.0
        val newKcal = BeastCalculations.round1(item.kcal * ratio)
        return item.copy(
            gramsEquivalent = BeastCalculations.round1(safeGrams),
            kcal = newKcal,
            proteinG = BeastCalculations.round1(item.proteinG * ratio),
            carbsG = BeastCalculations.round1(item.carbsG * ratio),
            fatG = BeastCalculations.round1(item.fatG * ratio),
            fibreG = BeastCalculations.round1(item.fibreG * ratio),
            kcalMin = max(0, (newKcal * 0.90).roundToInt()),
            kcalMax = max(1, (newKcal * 1.10).roundToInt())
        )
    }

    /**
     * Lets the user edit macros inline for an unknown or estimated item directly inside AiMealReviewCard
     * without leaving the screen or restarting entry.
     */
    fun updateItemMacrosInline(
        item: ParsedMealItem,
        kcal: Double,
        proteinG: Double,
        carbsG: Double = item.carbsG,
        fatG: Double = item.fatG,
        grams: Double = item.gramsEquivalent
    ): ParsedMealItem {
        val safeKcal = kcal.coerceIn(0.0, 5000.0)
        val safeP = proteinG.coerceIn(0.0, 350.0)
        val safeC = carbsG.coerceIn(0.0, 600.0)
        val safeF = fatG.coerceIn(0.0, 350.0)
        val safeG = grams.coerceIn(1.0, 5000.0)
        return item.copy(
            gramsEquivalent = BeastCalculations.round1(safeG),
            kcal = BeastCalculations.round1(safeKcal),
            proteinG = BeastCalculations.round1(safeP),
            carbsG = BeastCalculations.round1(safeC),
            fatG = BeastCalculations.round1(safeF),
            kcalMin = safeKcal.roundToInt(),
            kcalMax = safeKcal.roundToInt(),
            dataSource = if (item.dataSource == NutritionDataSource.UNKNOWN_NEEDS_INPUT) {
                NutritionDataSource.VERIFIED_LOCAL_DB
            } else item.dataSource,
            estimationStatus = EstimationStatus.EXACT_LOG,
            confidence = 1.0f,
            warnings = item.warnings.filterNot { it.startsWith("Unknown food") },
            clarification = null,
            isSelected = safeKcal > 0.0 || safeP > 0.0 || safeC > 0.0 || safeF > 0.0
        )
    }

    /**
     * Converts a local [PackagedFoodBarcodeEntity] into a reviewable [ParsedMealItem] for user confirmation.
     */
    fun reviewItemFromPackagedBarcode(
        barcodeItem: PackagedFoodBarcodeEntity,
        servings: Double = 1.0,
        mealCategory: String = inferMealCategoryFromClock(),
        dietaryPreference: String = "",
        allergiesCsv: String = ""
    ): ParsedMealItem {
        val safeServings = servings.coerceIn(0.25, 20.0)
        val grams = BeastCalculations.round1(barcodeItem.servingSizeG * safeServings)
        val factor = grams / 100.0
        val kcal = BeastCalculations.round1(barcodeItem.kcalPer100g * factor)
        val compat = PersonalizedNutritionEngine.evaluateTextCompatibility(
            text = "${barcodeItem.productName} ${barcodeItem.brand} ${barcodeItem.ingredientsText}",
            dietaryPreference = dietaryPreference,
            allergiesCsv = allergiesCsv,
            hasDetailedIngredients = barcodeItem.ingredientsText.isNotBlank()
        )
        return ParsedMealItem(
            itemId = "bc_${barcodeItem.barcode}",
            foodId = null,
            foodName = if (barcodeItem.brand.isNotBlank()) "${barcodeItem.brand} ${barcodeItem.productName}" else barcodeItem.productName,
            rawPhrase = barcodeItem.barcode,
            mealCategory = mealCategory,
            quantity = safeServings,
            unit = "serving (${barcodeItem.servingSizeG.roundToInt()}g)",
            gramsEquivalent = grams,
            isRaw = false,
            kcal = kcal,
            proteinG = BeastCalculations.round1(barcodeItem.proteinPer100g * factor),
            carbsG = BeastCalculations.round1(barcodeItem.carbsPer100g * factor),
            fatG = BeastCalculations.round1(barcodeItem.fatPer100g * factor),
            fibreG = BeastCalculations.round1(barcodeItem.fibrePer100g * factor),
            dataSource = NutritionDataSource.BARCODE_LOCAL,
            estimationStatus = EstimationStatus.EXACT_LOG,
            confidence = 0.95f,
            kcalMin = kcal.roundToInt(),
            kcalMax = kcal.roundToInt(),
            preparationNote = barcodeItem.sourceLabel,
            warnings = if (compat.requiresUserVerification) listOf(compat.summary) else emptyList()
        )
    }

    fun normalizeBarcode(raw: String): String =
        raw.filter { it.isDigit() }.take(18)

    /**
     * Parses nutrition facts extracted via ML Kit OCR (local-first, zero cloud call).
     * Delegates to [FuelScannerIntelligence.parseDetailedNutritionLabel] for accurate kJ->kcal conversion,
     * Indian FSSAI label formats, and per-100g/100ml/serving basis handling.
     */
    fun parseNutritionLabelOcr(rawText: String): ParsedNutritionLabel =
        FuelScannerIntelligence.parseDetailedNutritionLabel(rawText).toLegacyParsedLabel()

    /**
     * Builds intelligent 1-tap repeat & saved-combo shortcuts from real user history.
     * Respects diet/allergies and NEVER auto-logs.
     */
    fun buildSmartMealShortcuts(
        foodLogs: List<FoodLogEntity>,
        savedCombos: List<SavedMealComboEntity>,
        todayIso: String = DateUtils.todayIso(),
        currentMealCategory: String = inferMealCategoryFromClock(),
        dietaryPreference: String = "",
        allergiesCsv: String = "",
        limit: Int = 6
    ): List<SmartMealShortcut> {
        val shortcuts = mutableListOf<SmartMealShortcut>()

        // 1. User's saved combos (favourites & most-used first)
        savedCombos.take(4).forEach { combo ->
            val items = deserializeComboItems(combo, currentMealCategory, dietaryPreference, allergiesCsv)
            if (items.isNotEmpty()) {
                shortcuts.add(
                    SmartMealShortcut(
                        id = "combo_${combo.id}",
                        title = combo.name,
                        subtitle = "Saved Combo • ${combo.useCount}x used • ${combo.totalKcal.roundToInt()} kcal • ${combo.totalProteinG.roundToInt()}g P",
                        mealCategory = combo.mealCategory,
                        estimatedKcal = combo.totalKcal.roundToInt(),
                        estimatedProteinG = combo.totalProteinG.roundToInt(),
                        source = NutritionDataSource.USER_SAVED_COMBO,
                        items = items,
                        comboId = combo.id
                    )
                )
            }
        }

        // 2. Yesterday's matching meal category
        val yesterdayIso = DateUtils.addDays(todayIso, -1)
        val yesterdayMeal = foodLogs.filter {
            it.localDate == yesterdayIso && it.mealCategory.equals(currentMealCategory, ignoreCase = true)
        }
        if (yesterdayMeal.isNotEmpty()) {
            val items = yesterdayMeal.mapIndexed { idx, log -> logToReviewItem("yest_$idx", log, currentMealCategory, dietaryPreference, allergiesCsv) }
            shortcuts.add(
                SmartMealShortcut(
                    id = "yesterday_$currentMealCategory",
                    title = "Yesterday's $currentMealCategory",
                    subtitle = "${yesterdayMeal.joinToString(", ") { it.foodName }.take(46)} • ${yesterdayMeal.sumOf { it.kcal }.roundToInt()} kcal",
                    mealCategory = currentMealCategory,
                    estimatedKcal = yesterdayMeal.sumOf { it.kcal }.roundToInt(),
                    estimatedProteinG = yesterdayMeal.sumOf { it.proteinG }.roundToInt(),
                    source = NutritionDataSource.REPEAT_HISTORY,
                    items = items
                )
            )
        }

        // 3. Most recent meal logged for any category (excluding today's exact current category if already added)
        val recentGroups = foodLogs
            .filter { it.localDate < todayIso }
            .groupBy { "${it.localDate}|${it.mealCategory}" }
            .entries
            .sortedByDescending { it.key }
            .take(4)

        for ((key, logs) in recentGroups) {
            if (shortcuts.size >= limit) break
            val (dateIso, cat) = key.split("|")
            if (dateIso == yesterdayIso && cat.equals(currentMealCategory, ignoreCase = true)) continue
            val items = logs.mapIndexed { idx, log -> logToReviewItem("hist_${dateIso}_$idx", log, cat, dietaryPreference, allergiesCsv) }
            shortcuts.add(
                SmartMealShortcut(
                    id = "hist_${dateIso}_$cat",
                    title = "Repeat $cat ($dateIso)",
                    subtitle = "${logs.size} item(s) • ${logs.sumOf { it.kcal }.roundToInt()} kcal • ${logs.sumOf { it.proteinG }.roundToInt()}g P",
                    mealCategory = cat,
                    estimatedKcal = logs.sumOf { it.kcal }.roundToInt(),
                    estimatedProteinG = logs.sumOf { it.proteinG }.roundToInt(),
                    source = NutritionDataSource.REPEAT_HISTORY,
                    items = items
                )
            )
        }

        return shortcuts.take(limit)
    }

    fun serializeItemsToComboJson(items: List<ParsedMealItem>): String {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("foodId", item.foodId ?: "")
                    put("foodName", item.foodName)
                    put("qty", item.quantity)
                    put("unit", item.unit)
                    put("grams", item.gramsEquivalent)
                    put("isRaw", item.isRaw)
                    put("kcal", item.kcal)
                    put("protein", item.proteinG)
                    put("carbs", item.carbsG)
                    put("fat", item.fatG)
                    put("fibre", item.fibreG)
                }
            )
        }
        return arr.toString()
    }

    fun deserializeComboItems(
        combo: SavedMealComboEntity,
        mealCategoryOverride: String? = null,
        dietaryPreference: String = "",
        allergiesCsv: String = ""
    ): List<ParsedMealItem> {
        val result = mutableListOf<ParsedMealItem>()
        val mealCat = mealCategoryOverride ?: combo.mealCategory
        runCatching {
            val arr = JSONArray(combo.itemsJson)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val name = o.optString("foodName").trim()
                if (name.isBlank()) continue
                val kcal = o.optDouble("kcal", 0.0)
                val compat = PersonalizedNutritionEngine.evaluateTextCompatibility(
                    text = name,
                    dietaryPreference = dietaryPreference,
                    allergiesCsv = allergiesCsv,
                    hasDetailedIngredients = true
                )
                result.add(
                    ParsedMealItem(
                        itemId = "combo_${combo.id}_$i",
                        foodId = o.optString("foodId").ifBlank { null },
                        foodName = name,
                        rawPhrase = name,
                        mealCategory = mealCat,
                        quantity = o.optDouble("qty", 1.0),
                        unit = o.optString("unit", "g"),
                        gramsEquivalent = o.optDouble("grams", 100.0),
                        isRaw = o.optBoolean("isRaw", false),
                        kcal = BeastCalculations.round1(kcal),
                        proteinG = BeastCalculations.round1(o.optDouble("protein", 0.0)),
                        carbsG = BeastCalculations.round1(o.optDouble("carbs", 0.0)),
                        fatG = BeastCalculations.round1(o.optDouble("fat", 0.0)),
                        fibreG = BeastCalculations.round1(o.optDouble("fibre", 0.0)),
                        dataSource = NutritionDataSource.USER_SAVED_COMBO,
                        estimationStatus = EstimationStatus.EXACT_LOG,
                        confidence = 0.98f,
                        kcalMin = kcal.roundToInt(),
                        kcalMax = kcal.roundToInt(),
                        warnings = if (compat.requiresUserVerification) listOf(compat.summary) else emptyList()
                    )
                )
            }
        }
        return result
    }

    fun inferMealCategoryFromClock(hourOfDay: Int = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)): String =
        when (hourOfDay) {
            in 4..10 -> "Breakfast"
            in 11..15 -> "Lunch"
            in 16..18 -> "Evening Snack"
            else -> "Dinner"
        }

    // -------------------------------------------------------------------------
    // INTERNAL DETERMINISTIC PARSING HELPERS
    // -------------------------------------------------------------------------

    private fun tryResolveRepeatIntent(
        lower: String,
        originalInput: String,
        targetDateIso: String,
        mealCategory: String,
        foodLogs: List<FoodLogEntity>,
        savedCombos: List<SavedMealComboEntity>,
        dietaryPreference: String,
        allergiesCsv: String,
        todayIso: String
    ): ParsedMealReview? {
        val isRepeat = listOf("same ", "repeat ", "usual ", "yesterday's ", "yesterdays ", "last ").any { it in lower } &&
            listOf("breakfast", "lunch", "dinner", "snack", "meal", "yesterday", "kal").any { it in lower }
        if (!isRepeat) return null

        val requestedCategory = detectMealCategory(lower) ?: mealCategory
        val sourceDate = if ("yesterday" in lower || "kal" in lower || "ninna" in lower) {
            DateUtils.addDays(todayIso, -1)
        } else {
            foodLogs
                .filter { it.localDate < todayIso && it.mealCategory.equals(requestedCategory, ignoreCase = true) }
                .maxOfOrNull { it.localDate }
                ?: foodLogs.filter { it.localDate < todayIso }.maxOfOrNull { it.localDate }
        }

        val matchingLogs = if (sourceDate != null) {
            foodLogs.filter { it.localDate == sourceDate && it.mealCategory.equals(requestedCategory, ignoreCase = true) }
                .ifEmpty { foodLogs.filter { it.localDate == sourceDate } }
        } else emptyList()

        if (matchingLogs.isNotEmpty()) {
            val items = matchingLogs.mapIndexed { idx, log ->
                logToReviewItem("rep_$idx", log, requestedCategory, dietaryPreference, allergiesCsv)
            }
            return ParsedMealReview(
                originalInput = originalInput,
                targetDateIso = todayIso, // "same breakfast as yesterday" logs for TODAY
                mealCategory = requestedCategory,
                items = items,
                isRepeatIntent = true,
                repeatSourceLabel = "Repeated from $sourceDate ($requestedCategory)",
                overallSource = NutritionDataSource.REPEAT_HISTORY,
                notes = listOf("Loaded ${items.size} item(s) from $sourceDate $requestedCategory for today. Confirm or edit before saving.")
            )
        }

        // Fall back to saved combo matching the requested category
        val combo = savedCombos.firstOrNull { it.mealCategory.equals(requestedCategory, ignoreCase = true) }
            ?: savedCombos.firstOrNull()
        if (combo != null) {
            val items = deserializeComboItems(combo, requestedCategory, dietaryPreference, allergiesCsv)
            return ParsedMealReview(
                originalInput = originalInput,
                targetDateIso = targetDateIso,
                mealCategory = requestedCategory,
                items = items,
                isRepeatIntent = true,
                repeatSourceLabel = "Saved Combo: ${combo.name}",
                overallSource = NutritionDataSource.USER_SAVED_COMBO,
                notes = listOf("No prior $requestedCategory log found; loaded your saved combo '${combo.name}'.")
            )
        }

        return ParsedMealReview(
            originalInput = originalInput,
            targetDateIso = todayIso,
            mealCategory = requestedCategory,
            items = emptyList(),
            isRepeatIntent = true,
            notes = listOf("No previous $requestedCategory logs found to repeat yet.")
        )
    }

    private fun logToReviewItem(
        id: String,
        log: FoodLogEntity,
        mealCategory: String,
        dietaryPreference: String,
        allergiesCsv: String
    ): ParsedMealItem {
        val compat = PersonalizedNutritionEngine.evaluateTextCompatibility(
            text = log.foodName,
            dietaryPreference = dietaryPreference,
            allergiesCsv = allergiesCsv,
            hasDetailedIngredients = true
        )
        return ParsedMealItem(
            itemId = id,
            foodId = log.foodId,
            foodName = log.foodName,
            rawPhrase = log.foodName,
            mealCategory = mealCategory,
            quantity = log.quantityAmount,
            unit = log.unitLabel,
            gramsEquivalent = log.gramsEquivalent,
            isRaw = log.isRawEntry,
            kcal = log.kcal,
            proteinG = log.proteinG,
            carbsG = log.carbsG,
            fatG = log.fatG,
            fibreG = log.fibreG,
            dataSource = NutritionDataSource.REPEAT_HISTORY,
            estimationStatus = EstimationStatus.EXACT_LOG,
            confidence = 0.98f,
            kcalMin = log.kcal.roundToInt(),
            kcalMax = log.kcal.roundToInt(),
            warnings = if (compat.requiresUserVerification) listOf(compat.summary) else emptyList()
        )
    }

    private fun detectTargetDate(lower: String, todayIso: String): String {
        // Note: "same breakfast as yesterday" targets today; explicit "yesterday I ate..." targets yesterday
        if (lower.contains("same ") && lower.contains("yesterday")) return todayIso
        if (lower.contains("repeat ") && lower.contains("yesterday")) return todayIso
        return when {
            Regex("""\b(yesterday|kal|ninna)\b""").containsMatchIn(lower) -> DateUtils.addDays(todayIso, -1)
            else -> todayIso
        }
    }

    private fun detectMealCategory(lower: String): String? = when {
        Regex("""\b(pre[-\s]?workout|before\s+gym|before\s+workout)\b""").containsMatchIn(lower) -> "Pre-Workout"
        Regex("""\b(post[-\s]?workout|after\s+gym|after\s+workout)\b""").containsMatchIn(lower) -> "Post-Workout"
        Regex("""\b(breakfast|nashta|tiffin|morning\s+meal)\b""").containsMatchIn(lower) -> "Breakfast"
        Regex("""\b(lunch|afternoon\s+meal|midday)\b""").containsMatchIn(lower) -> "Lunch"
        Regex("""\b(dinner|night\s+meal|supper)\b""").containsMatchIn(lower) -> "Dinner"
        Regex("""\b(snack|snacks|evening)\b""").containsMatchIn(lower) -> "Evening Snack"
        else -> null
    }

    private fun normalizeMealCategory(raw: String): String {
        val l = raw.trim().lowercase()
        return when {
            l.contains("breakfast") -> "Breakfast"
            l.contains("lunch") -> "Lunch"
            l.contains("dinner") -> "Dinner"
            l.contains("pre") -> "Pre-Workout"
            l.contains("post") -> "Post-Workout"
            l.contains("snack") -> "Evening Snack"
            else -> ""
        }
    }

    private fun stripLeadingFiller(input: String): String {
        var s = input.trim()
        // Repeatedly peel off leading meal-slot, time-of-day, and conversational prefixes
        val leadingPrefixRegex = Regex(
            """^(?:(?:morning|evening|afternoon|night|today|yesterday|for|my|at)\s+)*(?:breakfast|lunch|dinner|supper|nashta|tiffin|snack|snacks|post[-\s]?workout|pre[-\s]?workout|i\s+ate|i\s+had|ate|had|log|add|logged|eating|having|maine\s+khaya|maine\s+liya|maine|nenu\s+tinnanu|nenu\s+thinnanu|nenu)\b[:,\-\s]*""",
            RegexOption.IGNORE_CASE
        )
        repeat(4) {
            val next = s.replace(leadingPrefixRegex, "").trim()
            if (next == s) return@repeat
            s = next
        }
        val inlineFillerRegex = Regex(
            """\b(?:for\s+breakfast|for\s+lunch|for\s+dinner|for\s+evening\s+snack|for\s+snack|to\s+breakfast|to\s+lunch|to\s+dinner|to\s+snack|khaya|tinnanu|thinnanu|yesterday|today)\b""",
            RegexOption.IGNORE_CASE
        )
        s = s.replace(inlineFillerRegex, " ")
        return s.replace(Regex("""\s+"""), " ").trim()
    }

    private fun splitIntoFoodSegments(text: String): List<String> {
        return text
            .split(Regex("""\s*(?:,|;|&|\+|\band\b|\bwith\b|\bplus\b|\baur\b|\bmariyu\b|\bin\s+(?=\d)|\n)\s*""", RegexOption.IGNORE_CASE))
            .map { it.trim() }
            .filter { it.isNotBlank() }
    }

    private fun parseWaterOnlySegment(segLower: String): Int? {
        if (!Regex("""\b(water|paani|pani|neellu)\b""").containsMatchIn(segLower)) return null
        val extracted = extractQuantityAndUnit(segLower)
        val ml = when (extracted.unit) {
            "l", "litre", "liter", "litres", "liters" -> (extracted.qty * 1000.0).roundToInt()
            "glass", "glasses" -> (extracted.qty * 250.0).roundToInt()
            "bottle", "bottles" -> (extracted.qty * 500.0).roundToInt()
            "cup", "cups" -> (extracted.qty * 200.0).roundToInt()
            "ml" -> extracted.qty.roundToInt()
            else -> if (extracted.qty >= 50.0) extracted.qty.roundToInt() else (extracted.qty * 250.0).roundToInt()
        }
        return ml.coerceIn(50, 3000)
    }

    private data class ExtractedQuantity(
        val qty: Double,
        val unit: String,
        val rest: String,
        val quantityExplicit: Boolean
    )

    private fun parseSingleFoodSegment(
        index: Int,
        segment: String,
        mealCategory: String,
        catalog: List<FoodItemEntity>,
        recipes: List<RecipeEntity>,
        packagedFoods: List<PackagedFoodBarcodeEntity>,
        dietaryPreference: String,
        allergiesCsv: String
    ): ParsedMealItem? {
        val segLower = segment.lowercase().trim()
        val (qty, unit, remainingFoodText, quantityExplicit) = extractQuantityAndUnit(segLower)
        val isRawMentioned = Regex("""\b(raw|dry|uncooked|kachha|kacha)\b""").containsMatchIn(segLower)
        val isCookedMentioned = Regex("""\b(cooked|boiled|steamed|grilled|roasted|fried|paka)\b""").containsMatchIn(segLower)
        val prepNote = listOfNotNull(
            "Boiled".takeIf { "boiled" in segLower },
            "Grilled".takeIf { "grilled" in segLower },
            "Fried".takeIf { "fried" in segLower && "air" !in segLower },
            "Air-Fried".takeIf { "air fried" in segLower || "air-fried" in segLower },
            "Steamed".takeIf { "steamed" in segLower },
            "Raw/Dry".takeIf { isRawMentioned },
            "Unsweetened".takeIf { "no sugar" in segLower || "unsweetened" in segLower || "black" in segLower }
        ).joinToString(", ")

        val lookupText = remainingFoodText
            .replace(Regex("""\b(my|homemade|home\s+made|home-made)\b"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .ifBlank { segLower }

        // 0A. Check user Homemade Recipes first (exact or strong name match)
        val recipeMatch = findRecipeMatch(lookupText, recipes)
        if (recipeMatch != null) {
            val servingsCount = if (quantityExplicit) qty.coerceIn(0.25, 10.0) else 1.0
            val denom = recipeMatch.servings.coerceAtLeast(1).toDouble()
            val factor = servingsCount / denom
            val kcal = BeastCalculations.round1(recipeMatch.totalKcal * factor)
            val protein = BeastCalculations.round1(recipeMatch.totalProteinG * factor)
            val carbs = BeastCalculations.round1(recipeMatch.totalCarbsG * factor)
            val fat = BeastCalculations.round1(recipeMatch.totalFatG * factor)
            val fibre = BeastCalculations.round1(recipeMatch.totalFibreG * factor)
            val estGrams = BeastCalculations.round1(250.0 * servingsCount)
            val compat = PersonalizedNutritionEngine.evaluateTextCompatibility(
                text = "${recipeMatch.name} ${recipeMatch.ingredientsJson} ${recipeMatch.notes}",
                dietaryPreference = dietaryPreference,
                allergiesCsv = allergiesCsv,
                hasDetailedIngredients = recipeMatch.ingredientsJson.isNotBlank()
            )
            val clarification = if (!quantityExplicit) {
                buildMissingPortionClarification("nl_$index", recipeMatch.name, estGrams)
            } else null
            return ParsedMealItem(
                itemId = "nl_$index",
                foodId = recipeMatch.id,
                foodName = recipeMatch.name,
                rawPhrase = segment,
                mealCategory = mealCategory,
                quantity = BeastCalculations.round1(servingsCount),
                unit = "serving",
                gramsEquivalent = estGrams,
                isRaw = false,
                kcal = kcal,
                proteinG = protein,
                carbsG = carbs,
                fatG = fat,
                fibreG = fibre,
                dataSource = NutritionDataSource.HOMEMADE_RECIPE,
                estimationStatus = if (clarification != null) EstimationStatus.NEEDS_CLARIFICATION else EstimationStatus.EXACT_LOG,
                confidence = if (quantityExplicit) 0.96f else 0.62f,
                kcalMin = max(0, (kcal * 0.95).roundToInt()),
                kcalMax = max(1, (kcal * 1.05).roundToInt()),
                preparationNote = "Homemade Recipe (${recipeMatch.servings} serv total)",
                warnings = if (compat.requiresUserVerification) listOf(compat.summary) else emptyList(),
                clarification = clarification
            )
        }

        // 0B. Check saved/seeded Packaged Foods by brand or product name
        val packagedMatch = findPackagedFoodMatch(lookupText, packagedFoods)
        if (packagedMatch != null) {
            val explicitGrams = householdUnitsGrams[unit]?.takeIf { it > 0.0 }?.let { qty * it }
            val servings = if (explicitGrams != null && packagedMatch.servingSizeG > 0.0) {
                explicitGrams / packagedMatch.servingSizeG
            } else if (quantityExplicit) qty else 1.0
            val base = reviewItemFromPackagedBarcode(
                barcodeItem = packagedMatch,
                servings = servings,
                mealCategory = mealCategory,
                dietaryPreference = dietaryPreference,
                allergiesCsv = allergiesCsv
            )
            val clarification = if (!quantityExplicit) {
                buildMissingPortionClarification("nl_$index", base.foodName, base.gramsEquivalent)
            } else null
            return base.copy(
                itemId = "nl_$index",
                rawPhrase = segment,
                estimationStatus = if (clarification != null) EstimationStatus.NEEDS_CLARIFICATION else EstimationStatus.EXACT_LOG,
                confidence = if (quantityExplicit) 0.95f else 0.62f,
                clarification = clarification
            )
        }

        // 0C. Check multi-word compound dishes (e.g., "aloo paratha", "green tea", "besan chilla")
        //     BEFORE single-word catalog ingredients so "aloo paratha" isn't hijacked by "aloo" (potato).
        val multiWordExtra = extraFallbackRefs
            .filter { (alias, _) -> alias.contains(' ') }
            .sortedByDescending { it.first.length }
            .firstOrNull { (alias, _) ->
                Regex("""\b${Regex.escape(alias)}\b""").containsMatchIn(lookupText) ||
                    Regex("""\b${Regex.escape(alias)}\b""").containsMatchIn(segLower)
            }?.second
        if (multiWordExtra != null) {
            return buildExtraFallbackItem(
                index = index,
                segment = segment,
                segLower = segLower,
                mealCategory = mealCategory,
                qty = qty,
                unit = unit,
                quantityExplicit = quantityExplicit,
                extraMatch = multiWordExtra,
                prepNote = prepNote,
                dietaryPreference = dietaryPreference,
                allergiesCsv = allergiesCsv
            )
        }

        // 1. Try matching local verified catalog
        var catalogMatch = findCatalogMatch(lookupText, catalog)
        // Ensure raw/dry dal resolves to dry_dal_mixed (350 kcal/100g) instead of cooked_dal_katori (yield 1.0)
        if (isRawMentioned && catalogMatch?.id == "cooked_dal_katori") {
            catalog.firstOrNull { it.id == "dry_dal_mixed" }?.let { catalogMatch = it }
        }
        if (catalogMatch != null) {
            val matched = catalogMatch
            val effectiveIsRaw = when {
                isRawMentioned -> true
                isCookedMentioned -> false
                else -> matched.isRawRef
            }
            val (finalQty, finalUnit, gramsPerUnit) = resolvePortionForCatalogFood(
                qty = qty,
                unit = unit,
                food = matched,
                segLower = segLower
            )
            val computed = BeastCalculations.computeFoodMacros(
                quantityAmount = finalQty,
                gramsPerUnit = gramsPerUnit,
                foodIsRawRef = matched.isRawRef,
                entryIsRaw = effectiveIsRaw,
                cookedYieldFactor = matched.cookedYieldFactor,
                kcalPer100g = matched.kcalPer100g,
                proteinPer100g = matched.proteinPer100g,
                carbsPer100g = matched.carbsPer100g,
                fatPer100g = matched.fatPer100g,
                fibrePer100g = matched.fibrePer100g
            )
            val compat = PersonalizedNutritionEngine.evaluateTextCompatibility(
                text = "${matched.name} ${matched.category} $prepNote",
                dietaryPreference = dietaryPreference,
                allergiesCsv = allergiesCsv,
                hasDetailedIngredients = true
            )
            val missingQtyClarification = if (!quantityExplicit) {
                buildMissingPortionClarification("nl_$index", matched.name, computed.gramsEquivalent)
            } else null
            val foodClarification = if (!isRawMentioned && !isCookedMentioned) {
                buildClarificationForFood("nl_$index", matched.name, computed.gramsEquivalent, effectiveIsRaw, "")
            } else null
            val clarification = missingQtyClarification ?: foodClarification

            val isExactUnit = quantityExplicit && (
                unit in listOf("g", "gm", "gms", "gram", "grams", "ml", "piece", "pieces", "pc", "pcs", "scoop", "scoops", "tsp", "teaspoon", "teaspoons", "tbsp", "tablespoon", "tablespoons") ||
                    (unit.isBlank() && matched.defaultUnit == "piece")
                )
            val spread = when {
                !quantityExplicit -> 0.25
                isExactUnit -> 0.05
                else -> 0.14
            }
            val warnings = buildList {
                if (compat.requiresUserVerification) add(compat.summary)
                if (!quantityExplicit) add("Portion not specified — showing standard serving (${computed.gramsEquivalent.roundToInt()}g). Confirm or adjust before saving.")
            }
            return ParsedMealItem(
                itemId = "nl_$index",
                foodId = matched.id,
                foodName = matched.name,
                rawPhrase = segment,
                mealCategory = mealCategory,
                quantity = BeastCalculations.round1(finalQty),
                unit = finalUnit,
                gramsEquivalent = computed.gramsEquivalent,
                isRaw = effectiveIsRaw,
                kcal = computed.kcal,
                proteinG = computed.proteinG,
                carbsG = computed.carbsG,
                fatG = computed.fatG,
                fibreG = computed.fibreG,
                dataSource = NutritionDataSource.VERIFIED_LOCAL_DB,
                estimationStatus = when {
                    clarification != null || !quantityExplicit -> EstimationStatus.NEEDS_CLARIFICATION
                    isExactUnit -> EstimationStatus.EXACT_LOG
                    else -> EstimationStatus.APPROXIMATE_ESTIMATE
                },
                confidence = when {
                    !quantityExplicit -> 0.55f
                    isExactUnit -> 0.95f
                    else -> 0.82f
                },
                kcalMin = max(0, (computed.kcal * (1.0 - spread)).roundToInt()),
                kcalMax = max(1, (computed.kcal * (1.0 + spread)).roundToInt()),
                preparationNote = prepNote,
                warnings = warnings,
                clarification = clarification
            )
        }

        // 2. Try extra offline Indian/global dish fallbacks (longest alias first so specific dishes win)
        val extraMatch = extraFallbackRefs
            .sortedByDescending { it.first.length }
            .firstOrNull { (alias, _) ->
                Regex("""\b${Regex.escape(alias)}\b""").containsMatchIn(segLower)
            }?.second
        if (extraMatch != null) {
            return buildExtraFallbackItem(
                index = index,
                segment = segment,
                segLower = segLower,
                mealCategory = mealCategory,
                qty = qty,
                unit = unit,
                quantityExplicit = quantityExplicit,
                extraMatch = extraMatch,
                prepNote = prepNote,
                dietaryPreference = dietaryPreference,
                allergiesCsv = allergiesCsv
            )
        }

        return null
    }

    private fun buildExtraFallbackItem(
        index: Int,
        segment: String,
        segLower: String,
        mealCategory: String,
        qty: Double,
        unit: String,
        quantityExplicit: Boolean,
        extraMatch: FallbackMacroRef,
        prepNote: String,
        dietaryPreference: String,
        allergiesCsv: String
    ): ParsedMealItem {
        val gramsPerUnit = when {
            unit.isNotBlank() && (householdUnitsGrams[unit] ?: -1.0) > 0.0 -> householdUnitsGrams[unit]!!
            else -> extraMatch.gramsPerUnit
        }
        val finalUnit = unit.ifBlank { extraMatch.defaultUnit }
        val grams = BeastCalculations.round1(qty * gramsPerUnit)
        val factor = grams / 100.0
        val kcal = BeastCalculations.round1(extraMatch.kcalPer100g * factor)
        val compat = PersonalizedNutritionEngine.evaluateTextCompatibility(
            text = "${extraMatch.displayName} $segLower",
            dietaryPreference = dietaryPreference,
            allergiesCsv = allergiesCsv,
            hasDetailedIngredients = false
        )
        val missingQtyClarification = if (!quantityExplicit) {
            buildMissingPortionClarification("nl_$index", extraMatch.displayName, grams)
        } else null
        val clarification = missingQtyClarification ?: buildExtraClarification("nl_$index", extraMatch, grams, segLower)
        val warnings = buildList {
            if (compat.requiresUserVerification) add(compat.summary)
            if (!quantityExplicit) add("Portion not specified — showing 1 ${extraMatch.defaultUnit} (${grams.roundToInt()}g). Confirm or adjust.")
        }
        return ParsedMealItem(
            itemId = "nl_$index",
            foodId = null,
            foodName = extraMatch.displayName,
            rawPhrase = segment,
            mealCategory = mealCategory,
            quantity = BeastCalculations.round1(qty),
            unit = finalUnit,
            gramsEquivalent = grams,
            isRaw = false,
            kcal = kcal,
            proteinG = BeastCalculations.round1(extraMatch.proteinPer100g * factor),
            carbsG = BeastCalculations.round1(extraMatch.carbsPer100g * factor),
            fatG = BeastCalculations.round1(extraMatch.fatPer100g * factor),
            fibreG = BeastCalculations.round1(extraMatch.fibrePer100g * factor),
            dataSource = NutritionDataSource.OFFLINE_ESTIMATE,
            estimationStatus = if (clarification != null || !quantityExplicit) EstimationStatus.NEEDS_CLARIFICATION else EstimationStatus.APPROXIMATE_ESTIMATE,
            confidence = if (!quantityExplicit) 0.52f else 0.72f,
            kcalMin = max(0, (kcal * if (!quantityExplicit) 0.75 else 0.82).roundToInt()),
            kcalMax = max(1, (kcal * if (!quantityExplicit) 1.25 else 1.18).roundToInt()),
            preparationNote = prepNote,
            warnings = warnings,
            clarification = clarification
        )
    }

    private fun extractQuantityAndUnit(segLower: String): ExtractedQuantity {
        // 1. Leading numeric quantity (may attach directly to unit, e.g. "150g rice", "250ml milk", "1.5 katori dal")
        val numRegex = Regex("""^\s*(\d+(?:\.\d+)?|\d+/\d+)\s*([a-z]+)?\s*(?:of\s+)?(.*)$""")
        val wordRegex = Regex("""^\s*(${numberWords.keys.joinToString("|")})\s+([a-z]+)?\s*(?:of\s+)?(.*)$""")
        val m = numRegex.find(segLower) ?: wordRegex.find(segLower)
            ?: return ExtractedQuantity(1.0, "", segLower, quantityExplicit = false)
        val qtyToken = m.groupValues[1]
        val maybeUnit = m.groupValues[2]
        val rest = m.groupValues[3]

        val qty = when {
            qtyToken.contains("/") -> {
                val parts = qtyToken.split("/")
                val num = parts.getOrNull(0)?.toDoubleOrNull() ?: 1.0
                val den = parts.getOrNull(1)?.toDoubleOrNull()?.takeIf { it > 0.0 } ?: 1.0
                num / den
            }
            qtyToken.toDoubleOrNull() != null -> qtyToken.toDouble()
            else -> numberWords[qtyToken] ?: 1.0
        }.coerceIn(0.1, 3000.0)

        return if (maybeUnit in householdUnitsGrams) {
            ExtractedQuantity(qty, maybeUnit, rest.trim(), quantityExplicit = true)
        } else {
            val combinedRest = listOf(maybeUnit, rest).filter { it.isNotBlank() }.joinToString(" ").trim()
            ExtractedQuantity(qty, "", combinedRest, quantityExplicit = true)
        }
    }

    private fun findRecipeMatch(textLower: String, recipes: List<RecipeEntity>): RecipeEntity? {
        if (recipes.isEmpty() || textLower.length < 3) return null
        val cleanText = textLower.trim()
        // 1. Exact or full recipe-name containment (never substring-match single generic ingredient like "paneer")
        recipes.firstOrNull { r ->
            val rName = r.name.trim().lowercase()
            rName.isNotBlank() && (cleanText == rName || cleanText.contains(rName))
        }?.let { return it }
        // 2. Multi-word exact token match (requires >= 2 distinct words matching whole words in recipe name)
        val tokens = cleanText.split(Regex("""[^a-z0-9']+""")).filter { it.length >= 3 && it !in setOf("recipe", "meal", "dish", "bowl", "serving", "servings") }
        if (tokens.size < 2) return null
        return recipes.firstOrNull { r ->
            val rWords = r.name.lowercase().split(Regex("""[^a-z0-9']+""")).filter { it.isNotBlank() }.toSet()
            tokens.all { it in rWords }
        }
    }

    private fun findPackagedFoodMatch(textLower: String, packagedFoods: List<PackagedFoodBarcodeEntity>): PackagedFoodBarcodeEntity? {
        if (packagedFoods.isEmpty() || textLower.length < 4) return null
        val cleanText = textLower.trim()
        // 1. Full product-name or brand+product containment (never substring-match "milk"/"butter" inside "buttermilk")
        packagedFoods.firstOrNull { p ->
            val fullName = "${p.brand} ${p.productName}".trim().lowercase()
            val prod = p.productName.trim().lowercase()
            (fullName.length >= 5 && cleanText.contains(fullName)) ||
                (prod.length >= 5 && cleanText.contains(prod))
        }?.let { return it }
        // 2. Multi-word exact token match
        val tokens = cleanText.split(Regex("""[^a-z0-9']+""")).filter { it.length >= 3 }
        if (tokens.size < 2) return null
        return packagedFoods.firstOrNull { p ->
            val haystackWords = "${p.brand} ${p.productName}".lowercase().split(Regex("""[^a-z0-9']+""")).filter { it.isNotBlank() }.toSet()
            tokens.all { it in haystackWords }
        }
    }

    private fun buildMissingPortionClarification(
        itemId: String,
        foodName: String,
        defaultGrams: Double
    ): MealClarificationPrompt {
        val small = BeastCalculations.round1((defaultGrams * 0.65).coerceAtLeast(10.0))
        val std = BeastCalculations.round1(defaultGrams)
        val large = BeastCalculations.round1(defaultGrams * 1.5)
        return MealClarificationPrompt(
            itemId = itemId,
            question = "Portion size was not specified for $foodName — pick actual serving:",
            options = listOf(
                ClarificationOption("portion_small", "Small (~${small.roundToInt()}g)", applyGrams = small),
                ClarificationOption("portion_std", "Standard (~${std.roundToInt()}g)", applyGrams = std),
                ClarificationOption("portion_large", "Large (~${large.roundToInt()}g)", applyGrams = large)
            )
        )
    }

    private fun resolvePortionForCatalogFood(
        qty: Double,
        unit: String,
        food: FoodItemEntity,
        segLower: String
    ): Triple<Double, String, Double> {
        val explicitUnitGrams = householdUnitsGrams[unit]
        if (explicitUnitGrams != null && explicitUnitGrams > 0.0) {
            // Adjust katori/bowl/cup sensibly for light vs dense items
            val adjustedGramsPerUnit = when {
                unit in listOf("katori", "katoris", "katora", "ginne") && food.id == "cooked_rice" -> 150.0
                unit in listOf("katori", "katoris", "katora", "ginne") && food.id.contains("dal") -> 150.0
                unit in listOf("cup", "cups") && food.id == "oats_rolled" -> 80.0
                unit in listOf("cup", "cups") && food.id == "cooked_rice" -> 180.0
                unit in listOf("bowl", "bowls") && food.id == "cooked_rice" -> 220.0
                unit in listOf("scoop", "scoops") && food.id.contains("whey") -> food.gramsPerUnit
                else -> explicitUnitGrams
            }
            return Triple(qty, unit, adjustedGramsPerUnit)
        }

        // Piece / size / implicit default unit
        val sizeScale = when {
            "large" in segLower || unit == "large" -> 1.15
            "small" in segLower || unit == "small" -> 0.8
            else -> 1.0
        }
        return when {
            food.defaultUnit == "piece" || food.defaultUnit == "scoop" -> {
                Triple(qty, food.defaultUnit, food.gramsPerUnit * sizeScale)
            }
            food.id == "banana" -> Triple(qty, "piece", 110.0 * sizeScale)
            food.id == "apple_fresh" -> Triple(qty, "piece", 150.0 * sizeScale)
            food.id == "potato_boiled" || food.id == "sweet_potato_boiled" -> Triple(qty, "piece", 130.0 * sizeScale)
            food.id == "milk_toned" || food.id == "buttermilk_chaas" -> {
                if (qty >= 50.0) Triple(qty, "ml", 1.0) else Triple(qty, "glass", 250.0)
            }
            food.id == "cooking_oil" || food.id == "ghee" -> {
                if (qty >= 10.0) Triple(qty, "g", 1.0) else Triple(qty, "tsp", 5.0)
            }
            qty >= 15.0 -> Triple(qty, food.defaultUnit, 1.0)
            else -> {
                val defaultServingG = when (food.id) {
                    "cooked_rice" -> 200.0
                    "cooked_dal_katori", "sambar", "rajma_cooked", "cooked_chana" -> 150.0
                    "curd_dahi" -> 150.0
                    "paneer_lowfat", "tofu_firm", "chicken_breast_raw", "fish_rohu_raw" -> 100.0
                    "dry_soya_chunks", "oats_rolled", "roasted_chana", "chana_sattu" -> 50.0
                    "peanuts_raw" -> 30.0
                    else -> 100.0
                }
                Triple(qty, "serving", defaultServingG * sizeScale)
            }
        }
    }

    private fun findCatalogMatch(textLower: String, catalog: List<FoodItemEntity>): FoodItemEntity? {
        val byId = catalog.associateBy { it.id }
        // 1. Check alias table (ordered longest-first for disambiguation)
        for ((alias, id) in aliasToCatalogId) {
            if (Regex("""\b${Regex.escape(alias)}\b""").containsMatchIn(textLower)) {
                byId[id]?.let { return it }
            }
        }
        // 2. Whole-word match against user custom foods or catalog names (never match "butter" inside "buttermilk")
        val tokens = textLower.split(Regex("""[^a-z0-9']+""")).filter { it.length >= 3 }
        if (tokens.isEmpty()) return null
        return catalog.firstOrNull { food ->
            val fname = food.name.lowercase()
            Regex("""\b${Regex.escape(textLower.trim())}\b""").containsMatchIn(fname) ||
                tokens.all { tok -> Regex("""\b${Regex.escape(tok)}\b""").containsMatchIn(fname) }
        }
    }

    private fun buildClarificationForFood(
        itemId: String,
        foodName: String,
        grams: Double,
        isRaw: Boolean,
        ambiguityHint: String
    ): MealClarificationPrompt? {
        val lower = foodName.lowercase()
        return when {
            lower.contains("rice") || lower.contains("oats") || lower.contains("chicken") -> {
                MealClarificationPrompt(
                    itemId = itemId,
                    question = "Was ${grams.roundToInt()}g of $foodName measured cooked or raw/dry?",
                    options = listOf(
                        ClarificationOption("cooked", "Cooked (${grams.roundToInt()}g)", applyGrams = grams, applyIsRaw = false),
                        ClarificationOption("raw", "Raw / Dry (${grams.roundToInt()}g)", applyGrams = grams, applyIsRaw = true)
                    )
                )
            }
            lower.contains("sabzi") || lower.contains("dal") || lower.contains("curry") || ambiguityHint.contains("oil", ignoreCase = true) -> {
                MealClarificationPrompt(
                    itemId = itemId,
                    question = "How much oil/ghee was used for $foodName?",
                    options = listOf(
                        ClarificationOption("light", "Minimal / Home style", extraKcal = 0.0),
                        ClarificationOption("1tsp", "+1 tsp oil/ghee (+45 kcal)", extraKcal = 45.0, extraFatG = 5.0),
                        ClarificationOption("1tbsp", "+1 tbsp restaurant oil (+120 kcal)", extraKcal = 120.0, extraFatG = 13.5)
                    )
                )
            }
            else -> null
        }
    }

    private fun buildExtraClarification(
        itemId: String,
        ref: FallbackMacroRef,
        grams: Double,
        segLower: String
    ): MealClarificationPrompt? {
        return when (ref.clarificationKind) {
            "BEVERAGE_MILK_SUGAR" -> {
                if ("black" in segLower || "no sugar" in segLower) null
                else MealClarificationPrompt(
                    itemId = itemId,
                    question = "Did your ${ref.displayName} include milk and sugar?",
                    options = listOf(
                        ClarificationOption("black", "Black / No sugar (~5 kcal)", applyGrams = 10.0),
                        ClarificationOption("milk_no_sugar", "With milk, no sugar", extraKcal = -20.0, extraCarbsG = -5.0),
                        ClarificationOption("milk_sugar", "With milk + 1 tsp sugar", extraKcal = 0.0)
                    )
                )
            }
            "CURRY_OIL" -> MealClarificationPrompt(
                itemId = itemId,
                question = "Home-cooked (light oil) or restaurant style?",
                options = listOf(
                    ClarificationOption("home", "Home-cooked (light oil)", extraKcal = 0.0),
                    ClarificationOption("rest", "Restaurant style (+1 tsp oil/ghee)", extraKcal = 90.0, extraFatG = 10.0)
                )
            )
            else -> null
        }
    }

    private fun buildItemWarnings(
        compat: PersonalizedNutritionEngine.DietaryCompatibilityResult,
        isPhotoSource: Boolean,
        confidence: Float,
        ambiguityNote: String
    ): List<String> {
        val list = mutableListOf<String>()
        if (compat.requiresUserVerification) list.add(compat.summary)
        if (isPhotoSource && confidence < 0.70f) list.add("Low visual confidence (${(confidence * 100).roundToInt()}%) — verify portion weight.")
        if (ambiguityNote.isNotBlank()) list.add(ambiguityNote)
        return list.distinct()
    }

    private fun inferReasonableGrams(qty: Double, unitLower: String): Double {
        val gPerU = householdUnitsGrams[unitLower]?.takeIf { it > 0.0 } ?: 100.0
        return (qty * gPerU).coerceIn(5.0, 2500.0)
    }
}
