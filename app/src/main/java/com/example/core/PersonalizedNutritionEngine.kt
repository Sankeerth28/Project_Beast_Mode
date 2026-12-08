package com.example.core

import com.example.data.db.FoodItemEntity
import com.example.data.db.GroceryItemEntity
import com.example.data.db.MealTemplateEntity
import com.example.data.db.RecipeEntity
import com.example.data.db.SupplementEntity
import org.json.JSONArray
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Deterministic, offline Personalized Nutrition Engine (Phase 5.5 + Phase 5.9.1).
 *
 * Centralizes dietary preference (Vegetarian, Eggetarian, Non-Veg, Vegan, Other) and strict
 * allergy/intolerance filtering across foods, meal templates, recipes (with ingredient-level
 * JSON inspection and unknown-ingredient honesty), groceries, shopping suggestions,
 * protein gap closers, meal blueprints, and supplements.
 */
object PersonalizedNutritionEngine {

    data class DietaryCompatibilityResult(
        val isCompatible: Boolean,
        val hasUnknownIngredients: Boolean,
        val conflicts: List<String>,
        val summary: String
    ) {
        val requiresUserVerification: Boolean
            get() = !isCompatible || hasUnknownIngredients
    }

    data class ProteinGapSuggestion(
        val food: FoodItemEntity,
        val recommendedServings: Double,
        val proteinGainG: Double,
        val kcalAdded: Double,
        val estimatedCostInr: Double,
        val reason: String
    )

    data class DailyMealSuggestion(
        val slotTitle: String,
        val itemsSummary: String,
        val estimatedKcal: Int,
        val estimatedProteinG: Int,
        val estimatedCostInr: Int,
        val prepNote: String
    )

    private val meatFishKeywords = listOf(
        "chicken", "fish", "mutton", "tuna", "salmon", "prawn", "shrimp",
        "meat", "keema", "turkey", "beef", "pork", "cod liver", "krill"
    )
    private val seafoodKeywords = listOf("fish", "tuna", "salmon", "prawn", "shrimp", "seafood", "cod liver", "krill", "shellfish")
    private val eggKeywords = listOf("egg", "omelette", "bhurji")
    private val dairyKeywords = listOf(
        "paneer", "curd", "dahi", "yogurt", "yoghurt", "milk", "whey",
        "casein", "ghee", "butter", "cheese", "lassi", "buttermilk", "chaas", "cream"
    )
    private val soyKeywords = listOf("soya", "soy", "tofu", "edamame", "tempeh", "miso")
    private val nutKeywords = listOf("peanut", "almond", "walnut", "cashew", "pistachio", "hazelnut", "pecan", "macadamia", "nut butter", "mixed nuts")
    private val glutenKeywords = listOf(
        "roti", "chapati", "wheat", "paratha", "bread", "dalia", "pasta",
        "seitan", "semolina", "suji", "rava", "barley", "rye", "maida", "naan", "kulcha", "upma"
    )

    val SEEDED_RECIPE_IDS: Set<String> = setOf(
        "rcp_soya_rice_bowl",
        "rcp_egg_bhurji_roti",
        "rcp_dal_chana_rice_bowl"
    )

    val SEEDED_GROCERY_NAMES: Set<String> = setOf(
        "eggs (30 tray)",
        "dry soya chunks",
        "toor / moong dal",
        "kala / kabuli chana",
        "roasted chana (bhuna)",
        "milk (daily)",
        "curd / dahi",
        "peanuts (raw)",
        "bananas (weekly)",
        "seasonal vegetables & salad"
    )

    val SEEDED_SUPPLEMENT_NAMES: Set<String> = setOf(
        "creatine monohydrate",
        "whey protein concentrate",
        "vitamin d3",
        "omega-3 fish oil"
    )

    fun parseAllergyTokens(allergiesCsv: String): List<String> =
        allergiesCsv.split(",")
            .map { it.trim().lowercase() }
            .filter { it.isNotBlank() }

    /**
     * Core centralized dietary & allergy compatibility evaluator.
     *
     * Honesty rule: if [hasDetailedIngredients] is false and the user has active allergies
     * (or strict Vegan/Vegetarian restrictions), never claim the item is verified safe —
     * explicitly flag [DietaryCompatibilityResult.hasUnknownIngredients].
     */
    private val explicitFreeFromPattern = Regex(
        "\\b(soya|soy|dairy|lactose|milk|nut|peanut|egg|gluten|wheat|fish|seafood|meat|animal)[-\\s]+free\\b"
    )

    fun evaluateTextCompatibility(
        text: String,
        dietaryPreference: String,
        allergiesCsv: String,
        hasDetailedIngredients: Boolean = true
    ): DietaryCompatibilityResult {
        val lower = text.lowercase().replace(explicitFreeFromPattern, " ")
        val diet = dietaryPreference.trim().lowercase()
        val allergyTokens = parseAllergyTokens(allergiesCsv)
        val conflicts = mutableListOf<String>()

        // 1. Dietary preference checks
        when {
            diet.contains("vegan") -> {
                if (containsAny(lower, meatFishKeywords)) conflicts.add("Contains meat/fish (conflicts with Vegan)")
                if (containsAny(lower, eggKeywords)) conflicts.add("Contains egg (conflicts with Vegan)")
                if (containsAny(lower, dairyKeywords)) conflicts.add("Contains dairy (conflicts with Vegan)")
            }
            diet.contains("veg") && !diet.contains("non") && !diet.contains("egg") -> {
                if (containsAny(lower, meatFishKeywords)) conflicts.add("Contains meat/fish (conflicts with Vegetarian)")
                if (containsAny(lower, eggKeywords)) conflicts.add("Contains egg (conflicts with Vegetarian)")
            }
            diet.contains("egg") -> {
                if (containsAny(lower, meatFishKeywords)) conflicts.add("Contains meat/fish (conflicts with Eggetarian)")
            }
        }

        // 2. Strict allergy / intolerance checks
        for (token in allergyTokens) {
            when {
                token.contains("dairy") || token.contains("lactose") || token.contains("milk") -> {
                    if (containsAny(lower, dairyKeywords)) conflicts.add("Contains dairy/lactose")
                }
                token.contains("soy") -> {
                    if (containsAny(lower, soyKeywords)) conflicts.add("Contains soy")
                }
                token.contains("nut") || token.contains("peanut") -> {
                    if (containsAny(lower, nutKeywords)) conflicts.add("Contains peanuts/nuts")
                }
                token.contains("egg") -> {
                    if (containsAny(lower, eggKeywords)) conflicts.add("Contains egg")
                }
                token.contains("gluten") || token.contains("wheat") -> {
                    if (containsAny(lower, glutenKeywords)) conflicts.add("Contains gluten/wheat")
                }
                token.contains("fish") || token.contains("seafood") -> {
                    if (containsAny(lower, seafoodKeywords)) conflicts.add("Contains fish/seafood")
                }
                else -> {
                    if (lower.contains(token)) conflicts.add("Matches restricted ingredient '$token'")
                }
            }
        }

        val distinctConflicts = conflicts.distinct()
        val unknownRisk = !hasDetailedIngredients && (allergyTokens.isNotEmpty() || diet.contains("vegan") || (diet.contains("veg") && !diet.contains("non")))
        val summary = when {
            distinctConflicts.isNotEmpty() -> distinctConflicts.joinToString(" • ")
            unknownRisk -> "Ingredient metadata incomplete — cannot verify allergy/diet safety automatically. Check ingredients manually."
            else -> "Compatible with $dietaryPreference" + if (allergyTokens.isNotEmpty()) " (excludes ${allergyTokens.joinToString(", ").uppercase()})" else ""
        }
        return DietaryCompatibilityResult(
            isCompatible = distinctConflicts.isEmpty(),
            hasUnknownIngredients = unknownRisk,
            conflicts = distinctConflicts,
            summary = summary
        )
    }

    fun isFoodAllowed(
        food: FoodItemEntity,
        dietaryPreference: String,
        allergiesCsv: String
    ): Boolean {
        val text = "${food.name} ${food.category} ${food.sourceLabel}"
        return evaluateTextCompatibility(text, dietaryPreference, allergiesCsv, hasDetailedIngredients = true).isCompatible
    }

    fun filterFoods(
        foods: List<FoodItemEntity>,
        dietaryPreference: String,
        allergiesCsv: String
    ): List<FoodItemEntity> = foods.filter { isFoodAllowed(it, dietaryPreference, allergiesCsv) }

    fun filterMealTemplates(
        templates: List<MealTemplateEntity>,
        dietaryPreference: String,
        allergiesCsv: String
    ): List<MealTemplateEntity> = templates.filter { mt ->
        val combined = "${mt.name} ${mt.mealCategory} ${mt.dietType} ${mt.notes} ${mt.itemsJson}"
        evaluateTextCompatibility(combined, dietaryPreference, allergiesCsv, hasDetailedIngredients = mt.itemsJson.length > 5).isCompatible
    }

    fun isSeededStarterRecipe(recipe: RecipeEntity): Boolean =
        recipe.id in SEEDED_RECIPE_IDS

    fun isSeededStarterGrocery(item: GroceryItemEntity): Boolean =
        item.name.trim().lowercase() in SEEDED_GROCERY_NAMES

    fun isSeededStarterSupplement(item: SupplementEntity): Boolean =
        item.name.trim().lowercase() in SEEDED_SUPPLEMENT_NAMES

    /**
     * Evaluates a recipe at the ingredient level by parsing [RecipeEntity.ingredientsJson]
     * alongside title/notes. If [ingredientsJson] has no structured ingredients, marks
     * [DietaryCompatibilityResult.hasUnknownIngredients] so unknown metadata is never
     * falsely claimed allergy-safe.
     */
    fun evaluateRecipeCompatibility(
        recipe: RecipeEntity,
        dietaryPreference: String,
        allergiesCsv: String
    ): DietaryCompatibilityResult {
        val ingredientTokens = mutableListOf<String>()
        var parsedIngredientCount = 0
        runCatching {
            val arr = JSONArray(recipe.ingredientsJson)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val fName = obj.optString("foodName", "")
                val fId = obj.optString("foodId", "")
                if (fName.isNotBlank() || fId.isNotBlank()) {
                    parsedIngredientCount++
                    ingredientTokens.add("$fName $fId")
                }
            }
        }
        val combined = buildString {
            append(recipe.name).append(' ')
            append(recipe.mealCategory).append(' ')
            append(recipe.notes).append(' ')
            append(ingredientTokens.joinToString(" "))
        }
        return evaluateTextCompatibility(
            text = combined,
            dietaryPreference = dietaryPreference,
            allergiesCsv = allergiesCsv,
            hasDetailedIngredients = parsedIngredientCount > 0
        )
    }

    /**
     * Filters automatically recommended starter recipes while preserving every user-created recipe
     * (returned with its compatibility result so the UI can display explicit conflict/unknown warnings).
     */
    fun partitionRecipesForUser(
        recipes: List<RecipeEntity>,
        dietaryPreference: String,
        allergiesCsv: String
    ): List<Pair<RecipeEntity, DietaryCompatibilityResult>> {
        return recipes.mapNotNull { recipe ->
            val compat = evaluateRecipeCompatibility(recipe, dietaryPreference, allergiesCsv)
            val isStarter = isSeededStarterRecipe(recipe)
            if (isStarter && (!compat.isCompatible || compat.hasUnknownIngredients)) {
                null // Automatically recommended incompatible starter recipe excluded
            } else {
                recipe to compat // Compatible starters + ALL user-created recipes (with warnings if conflicting)
            }
        }
    }

    fun evaluateGroceryCompatibility(
        item: GroceryItemEntity,
        dietaryPreference: String,
        allergiesCsv: String
    ): DietaryCompatibilityResult {
        val combined = "${item.name} ${item.category} ${item.quantityText}"
        val isGenericUnverified = item.name.trim().lowercase().let { n ->
            "mix" in n || "masala" in n || "sauce" in n || "snack" in n || "protein bar" in n || "packaged" in n
        }
        return evaluateTextCompatibility(
            text = combined,
            dietaryPreference = dietaryPreference,
            allergiesCsv = allergiesCsv,
            hasDetailedIngredients = !isGenericUnverified
        )
    }

    /**
     * Filters incompatible seeded starter grocery recommendations while preserving all user-saved
     * or actively-tracked shopping items (surfacing warnings when they conflict with current restrictions).
     */
    fun partitionGroceriesForUser(
        groceries: List<GroceryItemEntity>,
        dietaryPreference: String,
        allergiesCsv: String
    ): List<Pair<GroceryItemEntity, DietaryCompatibilityResult>> {
        return groceries.mapNotNull { item ->
            val compat = evaluateGroceryCompatibility(item, dietaryPreference, allergiesCsv)
            val isStarter = isSeededStarterGrocery(item)
            val userExplicitlyTracked = item.availability.equals("PERSONAL", ignoreCase = true) || item.onShoppingList
            if (isStarter && !userExplicitlyTracked && !compat.isCompatible) {
                null // Exclude incompatible default family starter suggestion
            } else {
                item to compat
            }
        }
    }

    /**
     * Generates diet- and allergy-safe shopping list recommendations derived from the user's
     * filtered food catalog and personalized daily meal blueprint.
     */
    fun generatePersonalizedShoppingSuggestions(
        foods: List<FoodItemEntity>,
        dietaryPreference: String,
        allergiesCsv: String,
        monthlyFoodBudgetInr: Double = 0.0,
        limit: Int = 6
    ): List<GroceryItemEntity> {
        val allowed = filterFoods(foods, dietaryPreference, allergiesCsv)
            .filter { !it.name.lowercase().contains("whey") && it.pricePerKgInr > 0.0 }
        val budgetStrict = monthlyFoodBudgetInr in 1.0..4000.0
        val rankedProtein = allowed
            .filter { it.proteinPer100g >= 7.0 }
            .sortedByDescending { f ->
                val eff = f.proteinPer100g / max(10.0, f.pricePerKgInr / 10.0)
                eff + (if (f.isHouseholdStaple) 1.5 else 0.0) - (if (budgetStrict && f.pricePerKgInr > 450.0) 3.0 else 0.0)
            }
            .take(max(2, limit - 2))
        val produceAndCarbs = allowed
            .filter { it.id !in rankedProtein.map { p -> p.id } && (it.fibrePer100g >= 2.0 || it.carbsPer100g >= 20.0) }
            .sortedByDescending { it.fibrePer100g + (if (it.isHouseholdStaple) 3.0 else 0.0) }
            .take(2)
        return (rankedProtein + produceAndCarbs).distinctBy { it.id }.take(limit).map { food ->
            GroceryItemEntity(
                name = food.name,
                category = food.category.ifBlank { "Staples" },
                quantityText = if (food.gramsPerUnit >= 100.0) "1 kg / weekly pack" else "500 g – 1 kg",
                estimatedCostInr = food.pricePerKgInr,
                availability = "PERSONAL",
                inStock = false,
                onShoppingList = true
            )
        }
    }

    fun evaluateSupplementCompatibility(
        name: String,
        notes: String,
        dietaryPreference: String,
        allergiesCsv: String
    ): DietaryCompatibilityResult = evaluateTextCompatibility(
        text = "$name $notes",
        dietaryPreference = dietaryPreference,
        allergiesCsv = allergiesCsv,
        hasDetailedIngredients = true
    )

    fun isKitchenApplianceRelevant(
        applianceName: String,
        dietaryPreference: String,
        allergiesCsv: String
    ): Boolean {
        if (applianceName.contains("egg", ignoreCase = true)) {
            return evaluateTextCompatibility("egg", dietaryPreference, allergiesCsv).isCompatible
        }
        return true
    }

    /**
     * Suggests practical, allergy-safe, budget-aware options to close today's protein gap
     * without pushing expensive supplements.
     */
    fun suggestProteinGapClosers(
        foods: List<FoodItemEntity>,
        remainingProteinG: Double,
        remainingKcal: Double,
        dietaryPreference: String,
        allergiesCsv: String,
        monthlyFoodBudgetInr: Double = 0.0,
        limit: Int = 5
    ): List<ProteinGapSuggestion> {
        if (remainingProteinG <= 2.0) return emptyList()
        val allowed = filterFoods(foods, dietaryPreference, allergiesCsv)
            .filter { it.proteinPer100g >= 7.0 && it.kcalPer100g > 0.0 }

        val budgetStrict = monthlyFoodBudgetInr in 1.0..4000.0
        val candidates = allowed.mapNotNull { food ->
            val unitGrams = food.gramsPerUnit.coerceAtLeast(25.0)
            val protPerServing = (food.proteinPer100g * unitGrams) / 100.0
            val kcalPerServing = (food.kcalPer100g * unitGrams) / 100.0
            val costPer100g = food.pricePerKgInr / 10.0
            val costPerServing = (costPer100g * unitGrams) / 100.0
            if (protPerServing < 3.0) return@mapNotNull null

            val isSupplement = food.name.lowercase().contains("whey") || food.category.lowercase().contains("supplement")
            if (budgetStrict && isSupplement) return@mapNotNull null

            val rawServings = (remainingProteinG / protPerServing).coerceIn(1.0, 3.0)
            val roundedServings = (rawServings * 2.0).roundToInt() / 2.0
            val kcalAdded = kcalPerServing * roundedServings
            val adjustedServings = if (remainingKcal > 120 && kcalAdded > remainingKcal * 1.25) {
                max(0.5, ((remainingKcal / kcalPerServing) * 2.0).toInt() / 2.0)
            } else roundedServings

            val finalProt = protPerServing * adjustedServings
            val finalKcal = kcalPerServing * adjustedServings
            val finalCost = costPerServing * adjustedServings
            val proteinPer100Kcal = (food.proteinPer100g / max(1.0, food.kcalPer100g)) * 100.0
            val score = proteinPer100Kcal * 2.5 - (finalCost * if (budgetStrict) 0.35 else 0.1) + if (food.isHouseholdStaple) 6.0 else 0.0

            val reason = buildString {
                if (food.isHouseholdStaple) append("Household-friendly • ")
                append("${"%.1f".format(finalProt)}g protein for ${finalKcal.roundToInt()} kcal")
                if (finalCost > 0.0) append(" (~₹${finalCost.roundToInt()})")
            }

            Pair(
                score,
                ProteinGapSuggestion(
                    food = food,
                    recommendedServings = adjustedServings,
                    proteinGainG = finalProt,
                    kcalAdded = finalKcal,
                    estimatedCostInr = finalCost,
                    reason = reason
                )
            )
        }

        return candidates.sortedByDescending { it.first }.take(limit).map { it.second }
    }

    /**
     * Generates a practical daily meal blueprint adapted to the user's dietary preference,
     * allergies, budget, prep time, and macro targets.
     */
    fun buildDailyMealBlueprint(
        foods: List<FoodItemEntity>,
        calorieTarget: Int,
        proteinTargetG: Int,
        dietaryPreference: String,
        allergiesCsv: String,
        mealFrequency: Int = 3,
        mealPrepMinutes: Int = 30,
        monthlyFoodBudgetInr: Double = 0.0
    ): List<DailyMealSuggestion> {
        val allowed = filterFoods(foods, dietaryPreference, allergiesCsv)
        if (allowed.isEmpty()) return emptyList()

        val highProtein = allowed.filter { it.proteinPer100g >= 10.0 && !it.name.lowercase().contains("whey") }
            .sortedByDescending { it.proteinPer100g / max(1.0, (it.pricePerKgInr / 10.0) + 5.0) }
        val carbStaples = allowed.filter { it.carbsPer100g >= 15.0 }
            .sortedByDescending { it.fibrePer100g + (if (it.isHouseholdStaple) 5.0 else 0.0) }
        val veggiesFruits = allowed.filter { it.kcalPer100g <= 95.0 && it.fibrePer100g >= 1.5 }

        val slots = mealFrequency.coerceIn(2, 4)
        val slotNames = when (slots) {
            2 -> listOf("Meal 1 (Late Morning / Lunch)", "Meal 2 (Evening / Dinner)")
            4 -> listOf("Breakfast", "Lunch", "Pre/Post-Workout Snack", "Dinner")
            else -> listOf("Breakfast", "Lunch", "Dinner")
        }

        val kcalPerSlot = calorieTarget / slots
        val protPerSlot = proteinTargetG / slots
        val quickPrepLabel = if (mealPrepMinutes <= 20) "Quick <=15 min assembly" else "Home-cooked / batch-prep friendly"
        val budgetLabel = if (monthlyFoodBudgetInr in 1.0..4000.0) "Budget-optimized" else "Balanced household"

        return slotNames.mapIndexed { idx, slotTitle ->
            val pFood = highProtein.getOrNull(idx % max(1, highProtein.size)) ?: allowed.first()
            val cFood = carbStaples.getOrNull(idx % max(1, carbStaples.size))
            val vFood = veggiesFruits.getOrNull(idx % max(1, veggiesFruits.size))

            val parts = buildList {
                add(pFood.name)
                if (cFood != null && cFood.id != pFood.id) add(cFood.name)
                if (vFood != null && vFood.id != pFood.id && vFood.id != cFood?.id) add(vFood.name)
            }
            val approxCost = (((pFood.pricePerKgInr / 10.0) * 1.2) + (((cFood?.pricePerKgInr ?: 100.0) / 10.0) * 0.8)).roundToInt()
            DailyMealSuggestion(
                slotTitle = slotTitle,
                itemsSummary = parts.joinToString(" + "),
                estimatedKcal = kcalPerSlot,
                estimatedProteinG = protPerSlot,
                estimatedCostInr = max(25, approxCost),
                prepNote = "$quickPrepLabel • $budgetLabel"
            )
        }
    }

    /**
     * Converts raw vs cooked weights for common Indian/global staples.
     */
    fun convertRawCookedGrams(foodName: String, grams: Double, rawToCooked: Boolean): Pair<Double, String> {
        val lower = foodName.lowercase()
        val factor = when {
            lower.contains("rice") -> 2.8
            lower.contains("dal") || lower.contains("lentil") || lower.contains("rajma") || lower.contains("chana") -> 2.5
            lower.contains("soya") -> 3.0
            lower.contains("oats") || lower.contains("dalia") -> 2.6
            lower.contains("chicken") || lower.contains("fish") || lower.contains("meat") -> 0.75
            else -> 1.0
        }
        val converted = if (rawToCooked) grams * factor else grams / max(0.25, factor)
        val label = if (rawToCooked) {
            "${grams.roundToInt()}g raw ≈ ${converted.roundToInt()}g cooked (×${"%.2f".format(factor)})"
        } else {
            "${grams.roundToInt()}g cooked ≈ ${converted.roundToInt()}g raw (÷${"%.2f".format(factor)})"
        }
        return converted to label
    }

    private fun containsAny(text: String, keywords: List<String>): Boolean =
        keywords.any { text.contains(it) }
}
