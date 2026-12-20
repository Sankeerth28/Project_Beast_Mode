package com.example.core

import com.example.data.db.FoodItemEntity
import com.example.data.db.FoodLogEntity
import com.example.data.db.PackagedFoodBarcodeEntity
import com.example.data.db.RecipeEntity
import com.example.data.db.SavedMealComboEntity
import kotlin.math.roundToInt

/**
 * Phase 6C — Deterministic Natural-Language Command Router.
 *
 * Parses everyday voice or typed commands into structured [CommandPlan] objects without requiring
 * any cloud call. Ambiguous, destructive, clinical-safety, or multi-item meal commands always set
 * [CommandPlan.requiresConfirmation] = true so nothing is silently mis-logged.
 */
object BeastCommandRouter {

    sealed class CommandPlan(
        open val title: String,
        open val summary: String,
        open val requiresConfirmation: Boolean
    ) {
        data class LogWater(
            val amountMl: Int,
            override val title: String = "Log Hydration",
            override val summary: String = "Add $amountMl ml water",
            override val requiresConfirmation: Boolean = false
        ) : CommandPlan(title, summary, requiresConfirmation)

        data class LogWorkoutSet(
            val weightKg: Double?,
            val reps: Int,
            val rir: Int? = null,
            override val title: String = "Log Active Set",
            override val summary: String,
            override val requiresConfirmation: Boolean = false
        ) : CommandPlan(title, summary, requiresConfirmation)

        data class StartWorkout(
            val mode: String = "BEAST",
            override val title: String = "Start Today's Workout",
            override val summary: String = "Start or resume today's workout ($mode mode)",
            override val requiresConfirmation: Boolean = false
        ) : CommandPlan(title, summary, requiresConfirmation)

        data class LogSleep(
            val durationHours: Double,
            val quality: Int = 4,
            override val title: String = "Log Sleep",
            override val summary: String = "Log ${BeastCalculations.round1(durationHours)} hours of sleep",
            override val requiresConfirmation: Boolean = false
        ) : CommandPlan(title, summary, requiresConfirmation)

        data class LogCardio(
            val minutes: Int,
            val activityType: String,
            override val title: String = "Log Cardio / Activity",
            override val summary: String = "Log $minutes min $activityType",
            override val requiresConfirmation: Boolean = false
        ) : CommandPlan(title, summary, requiresConfirmation)

        data class LogExpense(
            val amountInr: Double,
            val category: String,
            val description: String,
            override val title: String = "Log Fitness Expense",
            override val summary: String = "Log ₹${amountInr.roundToInt()} ($category)",
            override val requiresConfirmation: Boolean = true
        ) : CommandPlan(title, summary, requiresConfirmation)

        data class LogSupplement(
            val supplementQuery: String,
            override val title: String = "Mark Supplement Taken",
            override val summary: String = "Mark '$supplementQuery' taken today",
            override val requiresConfirmation: Boolean = false
        ) : CommandPlan(title, summary, requiresConfirmation)

        data class ReviewMeal(
            val review: AiNutritionEngine.ParsedMealReview,
            override val title: String = "Review Meal (${review.mealCategory})",
            override val summary: String,
            override val requiresConfirmation: Boolean = true
        ) : CommandPlan(title, summary, requiresConfirmation)

        data class OpenQuickLogMode(
            val mode: String,
            val prefillText: String = "",
            override val title: String,
            override val summary: String,
            override val requiresConfirmation: Boolean = true
        ) : CommandPlan(title, summary, requiresConfirmation)
    }

    fun route(
        rawCommand: String,
        catalog: List<FoodItemEntity>,
        foodLogs: List<FoodLogEntity>,
        savedCombos: List<SavedMealComboEntity> = emptyList(),
        dietaryPreference: String = "",
        allergiesCsv: String = "",
        todayIso: String = DateUtils.todayIso(),
        recipes: List<RecipeEntity> = emptyList(),
        packagedFoods: List<PackagedFoodBarcodeEntity> = emptyList()
    ): CommandPlan {
        val text = rawCommand.trim()
        val lower = text.lowercase()
        if (text.isBlank()) {
            return CommandPlan.OpenQuickLogMode(
                mode = "COMMAND",
                title = "Quick Command",
                summary = "Type or speak a command like 'Log 500 ml water' or '2 boiled eggs and 1 banana'."
            )
        }

        // 1. Start workout command
        if (Regex("""\b(start|begin|resume|launch)\b.*\b(workout|training|session|gym)\b""").containsMatchIn(lower)) {
            val mode = when {
                "survival" in lower -> "SURVIVAL"
                "busy" in lower -> "BUSY"
                else -> "BEAST"
            }
            return CommandPlan.StartWorkout(mode = mode)
        }

        // 2. Active workout set logging ("I completed 10 reps at 22.5 kg", "log 12 reps 20kg", "8 reps at 60 kg")
        val setCommand = lower.removePrefix("i completed ").removePrefix("completed ").removePrefix("log ").trim()
        val setRegex1 = Regex("""(\d{1,3})\s*reps?\s*(?:at|@|with|x)?\s*(\d+(?:\.\d+)?)\s*(kg|kgs|lb|lbs)""", RegexOption.IGNORE_CASE)
        val setRegex2 = Regex("""(\d+(?:\.\d+)?)\s*(kg|kgs|lb|lbs)\s*(?:for|x|×)?\s*(\d{1,3})\s*reps?""", RegexOption.IGNORE_CASE)
        setRegex1.matchEntire(setCommand)?.let { m ->
            val reps = m.groupValues[1].toIntOrNull()?.takeIf { it in 1..200 } ?: return@let
            val rawW = m.groupValues[2].toDoubleOrNull() ?: 0.0
            val unit = m.groupValues[3]
            val weightKg = if (unit.startsWith("lb")) BeastCalculations.round1(rawW * 0.453592) else BeastCalculations.round1(rawW)
            return CommandPlan.LogWorkoutSet(
                weightKg = weightKg,
                reps = reps,
                summary = "Log $reps reps at $weightKg kg on active exercise"
            )
        }
        setRegex2.matchEntire(setCommand)?.let { m ->
            val rawW = m.groupValues[1].toDoubleOrNull() ?: 0.0
            val unit = m.groupValues[2]
            val reps = m.groupValues[3].toIntOrNull()?.takeIf { it in 1..200 } ?: return@let
            val weightKg = if (unit.startsWith("lb")) BeastCalculations.round1(rawW * 0.453592) else BeastCalculations.round1(rawW)
            return CommandPlan.LogWorkoutSet(
                weightKg = weightKg,
                reps = reps,
                summary = "Log $reps reps at $weightKg kg on active exercise"
            )
        }

        // 3. Sleep logging ("I slept for 7 hours", "slept 7.5h", "log 8 hours sleep")
        if (Regex("""\b(slept|sleep)\b""").containsMatchIn(lower)) {
            val hrsMatch = Regex("""(\d+(?:\.\d+)?)\s*(?:h|hr|hrs|hour|hours)""").find(lower)
            val hrs = hrsMatch?.groupValues?.get(1)?.toDoubleOrNull()?.coerceIn(1.0, 16.0)
            if (hrs != null) {
                return CommandPlan.LogSleep(durationHours = hrs)
            }
            return CommandPlan.OpenQuickLogMode(
                mode = "SLEEP_RECOVERY",
                prefillText = text,
                title = "Log Sleep & Recovery",
                summary = "Specify sleep duration and recovery rating"
            )
        }

        // 4. Expense logging ("spent 150 on groceries", "₹250 eggs", "expense 300 food")
        if (Regex("""\b(spent|spend|expense|paid|bought|rs\.?|inr)\b|₹""").containsMatchIn(lower)) {
            val amtMatch = Regex("""(?:₹|rs\.?|inr|spent|paid|expense)?\s*(\d+(?:\.\d+)?)""").find(lower)
            val amount = amtMatch?.groupValues?.get(1)?.toDoubleOrNull()?.takeIf { it in 1.0..200_000.0 }
            if (amount != null) {
                val category = when {
                    "supplement" in lower || "whey" in lower || "creatine" in lower -> "Supplements"
                    "gym" in lower || "cult" in lower || "membership" in lower -> "Gym"
                    "gear" in lower || "shoe" in lower -> "Equipment"
                    else -> "Food & Groceries"
                }
                return CommandPlan.LogExpense(
                    amountInr = amount,
                    category = category,
                    description = text
                )
            }
        }

        // 5. Cardio / Walking ("walked 25 min", "30 min cycling", "ran 20 minutes")
        if (Regex("""\b(walk|walked|walking|run|ran|running|jog|cycle|cycling|cardio|treadmill)\b""").containsMatchIn(lower)) {
            val minMatch = Regex("""(\d{1,3})\s*(?:m|min|mins|minute|minutes)""").find(lower)
            val mins = minMatch?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it in 1..360 }
            if (mins != null) {
                val activity = when {
                    "run" in lower || "ran" in lower || "jog" in lower -> "Running"
                    "cycl" in lower -> "Cycling"
                    "treadmill" in lower -> "Treadmill"
                    else -> "Brisk Walk"
                }
                return CommandPlan.LogCardio(minutes = mins, activityType = activity)
            }
        }

        // 6. Supplement quick log ("took creatine", "logged vitamin d")
        if (Regex("""\b(took|taken|take)\b.*\b(creatine|vitamin|omega|magnesium|zinc|electrolyte|supplement)\b""").containsMatchIn(lower)) {
            val suppName = listOf("creatine", "vitamin d", "omega", "magnesium", "zinc", "electrolyte")
                .firstOrNull { it in lower } ?: "supplement"
            return CommandPlan.LogSupplement(supplementQuery = suppName)
        }

        // 7. Pure water-only command ("Log 500 ml water", "drank 2 glasses of water", "1L water")
        val hasWaterWord = Regex("""\b(water|paani|pani|neellu|hydrate|hydration)\b""").containsMatchIn(lower)
        val hasFoodConjunction = Regex("""\b(and|with|plus|\+)\b""").containsMatchIn(lower)
        if (hasWaterWord && !hasFoodConjunction) {
            val ml = extractWaterMl(lower)
            if (ml != null) {
                return CommandPlan.LogWater(amountMl = ml)
            }
        }

        // 8. Default: Food / Meal / Mixed Water+Food natural-language parser (always requires confirmation!)
        val mealReview = AiNutritionEngine.parseNaturalLanguageMeal(
            input = text,
            catalog = catalog,
            foodLogs = foodLogs,
            savedCombos = savedCombos,
            dietaryPreference = dietaryPreference,
            allergiesCsv = allergiesCsv,
            todayIso = todayIso,
            recipes = recipes,
            packagedFoods = packagedFoods
        )
        if (mealReview.items.isNotEmpty() || mealReview.sideWaterMl > 0) {
            val summary = buildString {
                if (mealReview.items.isNotEmpty()) {
                    append("${mealReview.items.size} item(s) • ${mealReview.totalKcal.roundToInt()} kcal • ${mealReview.totalProteinG.roundToInt()}g P")
                }
                if (mealReview.sideWaterMl > 0) {
                    if (isNotEmpty()) append(" + ")
                    append("${mealReview.sideWaterMl} ml water")
                }
            }
            return CommandPlan.ReviewMeal(
                review = mealReview,
                summary = summary,
                requiresConfirmation = true
            )
        }

        // 9. Fallback: open AI meal review / quick command with user text preserved
        return CommandPlan.OpenQuickLogMode(
            mode = "AI_MEAL",
            prefillText = text,
            title = "Review in AI Meal Logger",
            summary = "Preview or refine '$text' before logging."
        )
    }

    private fun extractWaterMl(lower: String): Int? {
        val mlMatch = Regex("""(\d+(?:\.\d+)?)\s*(ml|l|litre|liter|litres|liters|glass|glasses|bottle|bottles|cup|cups)""").find(lower)
        if (mlMatch != null) {
            val v = mlMatch.groupValues[1].toDoubleOrNull() ?: return null
            val unit = mlMatch.groupValues[2]
            val ml = when {
                unit.startsWith("l") -> (v * 1000.0).roundToInt()
                unit.startsWith("glass") -> (v * 250.0).roundToInt()
                unit.startsWith("bottle") -> (v * 500.0).roundToInt()
                unit.startsWith("cup") -> (v * 200.0).roundToInt()
                else -> v.roundToInt()
            }
            return ml.coerceIn(50, 3000)
        }
        val bareNum = Regex("""(\d{2,4})""").find(lower)?.groupValues?.get(1)?.toIntOrNull()
        return bareNum?.coerceIn(50, 3000)
    }
}
