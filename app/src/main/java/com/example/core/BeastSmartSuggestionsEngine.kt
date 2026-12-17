package com.example.core

import com.example.data.db.ExpenseEntity
import com.example.data.db.FoodItemEntity
import com.example.data.db.FoodLogEntity
import com.example.data.db.RecoveryLogEntity
import com.example.data.db.SavedMealComboEntity
import com.example.data.db.WaterLogEntity
import com.example.data.db.WorkoutSetEntity
import kotlin.math.roundToInt

/**
 * Phase 6D — Local Smart Personalization & Suggestions Engine.
 *
 * Learns from real user history (meals, hydration sizes, workout weights, expenses, recovery)
 * while strictly respecting dietary preferences, allergies, safety flags, and user control.
 * NEVER auto-logs or silently changes goals.
 */
object BeastSmartSuggestionsEngine {

    data class SmartSuggestion(
        val id: String,
        val category: String, // NUTRITION, HYDRATION, WORKOUT, RECOVERY, EXPENSE
        val title: String,
        val subtitle: String,
        val actionLabel: String,
        val commandPayload: String,
        val quickLogMode: String
    )

    fun buildSuggestions(
        foodLogs: List<FoodLogEntity>,
        savedCombos: List<SavedMealComboEntity>,
        foods: List<FoodItemEntity>,
        waterLogs: List<WaterLogEntity>,
        workoutSets: List<WorkoutSetEntity>,
        expenses: List<ExpenseEntity>,
        recoveryLogs: List<RecoveryLogEntity>,
        todayIso: String = DateUtils.todayIso(),
        hourOfDay: Int = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY),
        dietaryPreference: String = "",
        allergiesCsv: String = "",
        safetyFlagsCsv: String = "",
        remainingProteinG: Double = 0.0,
        remainingWaterMl: Int = 0,
        hideSensitiveNutrition: Boolean = false,
        ageYears: Int? = null
    ): List<SmartSuggestion> {
        val list = mutableListOf<SmartSuggestion>()
        val currentSlot = AiNutritionEngine.inferMealCategoryFromClock(hourOfDay)
        val safetyFlags = PersonalizationEngine.parseCsvSet(safetyFlagsCsv)
        val safety = PersonalizationEngine.evaluateSafetyGuardrails(ageYears ?: 25, safetyFlags)
        val edGuardrail = safety.blocksAutoCaloriePrescription || safety.isUnder18

        // 1. Typical Hydration Serving (learned from most frequent logged water size)
        if (remainingWaterMl > 150) {
            val typicalMl = waterLogs
                .filter { it.amountMl in 100..1500 }
                .groupingBy { it.amountMl }
                .eachCount()
                .maxByOrNull { it.value }
                ?.key ?: 250
            list.add(
                SmartSuggestion(
                    id = "sug_water_$typicalMl",
                    category = "HYDRATION",
                    title = "Quick Hydrate +$typicalMl ml",
                    subtitle = "Your most frequent serving • ${remainingWaterMl} ml remaining today",
                    actionLabel = "+${typicalMl} ml",
                    commandPayload = "Log $typicalMl ml water",
                    quickLogMode = "HYDRATION"
                )
            )
        }

        // 2. Frequent / Saved Meal Combo for current meal slot
        if (!hideSensitiveNutrition) {
            val mealShortcuts = AiNutritionEngine.buildSmartMealShortcuts(
                foodLogs = foodLogs,
                savedCombos = savedCombos,
                todayIso = todayIso,
                currentMealCategory = currentSlot,
                dietaryPreference = dietaryPreference,
                allergiesCsv = allergiesCsv,
                limit = 2
            )
            mealShortcuts.firstOrNull()?.let { sc ->
                list.add(
                    SmartSuggestion(
                        id = "sug_${sc.id}",
                        category = "NUTRITION",
                        title = sc.title,
                        subtitle = if (edGuardrail) "Frequent $currentSlot • Review before saving" else sc.subtitle,
                        actionLabel = "Review",
                        commandPayload = "Repeat $currentSlot",
                        quickLogMode = "AI_MEAL"
                    )
                )
            }

            // 3. Diet- & Allergy-Safe Protein Gap Closer (never shown when ED guardrail active)
            if (!edGuardrail && remainingProteinG >= 15.0) {
                val proteinCloser = PersonalizedNutritionEngine.suggestProteinGapClosers(
                    foods = foods,
                    remainingProteinG = remainingProteinG,
                    remainingKcal = 600.0,
                    dietaryPreference = dietaryPreference,
                    allergiesCsv = allergiesCsv,
                    limit = 1
                ).firstOrNull()
                if (proteinCloser != null) {
                    list.add(
                        SmartSuggestion(
                            id = "sug_prot_${proteinCloser.food.id}",
                            category = "NUTRITION",
                            title = "Close Protein Gap: ${proteinCloser.food.name}",
                            subtitle = proteinCloser.reason,
                            actionLabel = "Preview",
                            commandPayload = "${proteinCloser.recommendedServings} ${proteinCloser.food.defaultUnit} ${proteinCloser.food.name}",
                            quickLogMode = "AI_MEAL"
                        )
                    )
                }
            }
        }

        // 4. Recent Exercise Working Weight Reference
        val latestCompletedSet = workoutSets
            .filter { it.isCompleted && !it.isWarmup && it.weightKg > 0.0 }
            .maxByOrNull { it.timestamp }
        if (latestCompletedSet != null) {
            list.add(
                SmartSuggestion(
                    id = "sug_set_${latestCompletedSet.exerciseId}",
                    category = "WORKOUT",
                    title = "Last Lift: ${latestCompletedSet.exerciseName}",
                    subtitle = "${latestCompletedSet.weightKg} kg × ${latestCompletedSet.reps} reps",
                    actionLabel = "Quick Set",
                    commandPayload = "${latestCompletedSet.reps} reps at ${latestCompletedSet.weightKg} kg",
                    quickLogMode = "WORKOUT_SET"
                )
            )
        }

        // 5. Frequent Fitness Expense Shortcut
        val frequentExpense = expenses
            .filter { it.amountInr > 0.0 }
            .groupBy { it.category }
            .maxByOrNull { it.value.size }
            ?.value
            ?.firstOrNull()
        if (frequentExpense != null) {
            list.add(
                SmartSuggestion(
                    id = "sug_exp_${frequentExpense.category}",
                    category = "EXPENSE",
                    title = "Quick Expense: ${frequentExpense.category}",
                    subtitle = "Recent: ₹${frequentExpense.amountInr.roundToInt()} (${frequentExpense.notes.ifBlank { frequentExpense.category }})",
                    actionLabel = "Log ₹",
                    commandPayload = "Spent ${frequentExpense.amountInr.roundToInt()} on ${frequentExpense.category}",
                    quickLogMode = "EXPENSE"
                )
            )
        }

        // 6. Recovery Check-In if not logged today
        val todayRecovery = recoveryLogs.firstOrNull { it.localDate == todayIso }
        if (todayRecovery == null) {
            list.add(
                SmartSuggestion(
                    id = "sug_recovery_today",
                    category = "RECOVERY",
                    title = "Log Sleep & Recovery",
                    subtitle = "1-tap soreness, fatigue, and sleep check-in",
                    actionLabel = "Check In",
                    commandPayload = "",
                    quickLogMode = "SLEEP_RECOVERY"
                )
            )
        }

        return list.take(5)
    }
}
