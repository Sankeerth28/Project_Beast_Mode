package com.example.core

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pure, deterministic, evidence-based calculation engine for Project Beast Mode.
 * Zero network calls, 100% offline, strictly unit-tested.
 */
object BeastCalculations {

    // -------------------------------------------------------------------------
    // 1. STRENGTH & PROGRESSIVE OVERLOAD
    // -------------------------------------------------------------------------

    enum class LoadType(val label: String) {
        DUMBBELL_PER_HAND("Dumbbell (per hand)"),
        BARBELL_TOTAL("Barbell (total)"),
        MACHINE("Machine / Cable"),
        BODYWEIGHT("Bodyweight")
    }

    /** Epley estimated 1RM (clearly labelled estimate; valid for reps 1..12). */
    fun estimated1RmKg(weightKg: Double, reps: Int): Double {
        if (weightKg <= 0.0 || reps <= 0) return 0.0
        if (reps == 1) return round1(weightKg)
        return round1(weightKg * (1.0 + reps / 30.0))
    }

    /** Total tonnage for a working set, respecting per-hand dumbbell doubling. */
    fun setVolumeKg(weightKg: Double, reps: Int, loadType: String): Double {
        if (weightKg <= 0.0 || reps <= 0) return 0.0
        val multiplier = if (loadType == LoadType.DUMBBELL_PER_HAND.name) 2.0 else 1.0
        return round1(weightKg * multiplier * reps)
    }

    data class SetPerformance(
        val weightKg: Double,
        val reps: Int,
        val rir: Int?,
        val isWarmup: Boolean = false
    )

    data class OverloadRecommendation(
        val action: String, // "INCREASE", "HOLD", "DELOAD_REVIEW", "START"
        val suggestedWeightKg: Double?,
        val rationale: String
    )

    /**
     * Progressive overload logic (Section 11):
     * - Suggest small increase ONLY when all working sets hit repMax with 1..3 RIR.
     * - Repeated decline triggers recovery/sleep/nutrition review, never forced weekly increases.
     */
    fun evaluateOverload(
        recentWorkingSets: List<SetPerformance>,
        previousSessionTopWeight: Double?,
        previousSessionTotalReps: Int?,
        targetRepMin: Int,
        targetRepMax: Int,
        loadType: String,
        recentAvgSleepHours: Double? = null
    ): OverloadRecommendation {
        val working = recentWorkingSets.filter { !it.isWarmup && it.reps > 0 }
        if (working.isEmpty()) {
            return OverloadRecommendation(
                action = "START",
                suggestedWeightKg = null,
                rationale = "Log your baseline working sets with clean technique at 1–3 RIR."
            )
        }

        val currentTopWeight = working.maxOf { it.weightKg }
        val currentTotalReps = working.sumOf { it.reps }
        val allHitUpper = working.all { it.reps >= targetRepMax }
        val rirs = working.mapNotNull { it.rir }
        val safeRir = rirs.isEmpty() || rirs.all { it in 1..3 }
        val sleepLow = recentAvgSleepHours != null && recentAvgSleepHours < 7.0

        // Check for performance decline compared to previous session at >= same weight
        if (previousSessionTopWeight != null && previousSessionTotalReps != null &&
            currentTopWeight <= previousSessionTopWeight && currentTotalReps < previousSessionTotalReps - 2
        ) {
            return OverloadRecommendation(
                action = "DELOAD_REVIEW",
                suggestedWeightKg = currentTopWeight,
                rationale = "Performance dipped vs last session. Review sleep, protein, hydration, and fatigue before adding load. Hold or reduce load 5–10% if fatigued; never lift through sharp pain."
            )
        }

        if (allHitUpper && safeRir && !sleepLow) {
            val increment = when (loadType) {
                LoadType.DUMBBELL_PER_HAND.name -> 2.0 // or 1.25–2.5 kg dumbbell jump
                LoadType.BARBELL_TOTAL.name -> 2.5
                else -> 2.5
            }
            return OverloadRecommendation(
                action = "INCREASE",
                suggestedWeightKg = round1(currentTopWeight + increment),
                rationale = "All working sets reached $targetRepMax+ reps with controlled RIR. Try +${increment} kg next session and rebuild from $targetRepMin reps."
            )
        }

        if (allHitUpper && sleepLow) {
            return OverloadRecommendation(
                action = "HOLD",
                suggestedWeightKg = currentTopWeight,
                rationale = "Reps hit target, but recent sleep averaged ${round1(recentAvgSleepHours ?: 0.0)}h (<7h). Consolidate this weight and prioritize sleep before increasing load."
            )
        }

        return OverloadRecommendation(
            action = "HOLD",
            suggestedWeightKg = currentTopWeight,
            rationale = "Stay at ${round1(currentTopWeight)} kg and add 1–2 quality reps across sets toward $targetRepMax reps (1–3 RIR)."
        )
    }

    // -------------------------------------------------------------------------
    // 2. BODY COMPOSITION & ANTHROPOMETRY RATIOS
    // -------------------------------------------------------------------------

    fun bmi(weightKg: Double, heightCm: Double): Double? {
        if (weightKg <= 0 || heightCm <= 0) return null
        val hM = heightCm / 100.0
        return round1(weightKg / (hM * hM))
    }

    fun waistToHeightRatio(waistCm: Double?, heightCm: Double): Double? {
        if (waistCm == null || waistCm <= 0 || heightCm <= 0) return null
        return round2(waistCm / heightCm)
    }

    fun waistToHipRatio(waistCm: Double?, hipCm: Double?): Double? {
        if (waistCm == null || hipCm == null || waistCm <= 0 || hipCm <= 0) return null
        return round2(waistCm / hipCm)
    }

    fun shoulderToWaistRatio(shouldersCm: Double?, waistCm: Double?): Double? {
        if (shouldersCm == null || waistCm == null || shouldersCm <= 0 || waistCm <= 0) return null
        return round2(shouldersCm / waistCm)
    }

    /** 7-day rolling average from dated weights (only real logged days, never fabricated). */
    fun rolling7DayAverage(datedValues: List<Pair<String, Double>>, anchorDateIso: String): Double? {
        val windowStart = DateUtils.addDays(anchorDateIso, -6)
        val inWindow = datedValues
            .filter { (d, v) -> d >= windowStart && d <= anchorDateIso && v > 0.0 }
            .map { it.second }
        if (inWindow.isEmpty()) return null
        return round2(inWindow.average())
    }

    // -------------------------------------------------------------------------
    // 3. NUTRITION, RAW/COOKED CONVERSIONS & PROTEIN AFFORDABILITY
    // -------------------------------------------------------------------------

    data class ComputedNutrients(
        val gramsEquivalent: Double,
        val kcal: Double,
        val proteinG: Double,
        val carbsG: Double,
        val fatG: Double,
        val fibreG: Double
    )

    /**
     * Computes deterministic macros from per-100g food database values,
     * accurately converting between raw and cooked weights using cooking yield factor.
     */
    fun computeFoodMacros(
        quantityAmount: Double,
        gramsPerUnit: Double,
        foodIsRawRef: Boolean,
        entryIsRaw: Boolean,
        cookedYieldFactor: Double,
        kcalPer100g: Double,
        proteinPer100g: Double,
        carbsPer100g: Double,
        fatPer100g: Double,
        fibrePer100g: Double
    ): ComputedNutrients {
        val rawWeight = max(0.0, quantityAmount * gramsPerUnit)
        val yieldSafe = if (cookedYieldFactor > 0.0) cookedYieldFactor else 1.0
        val effectiveRefGrams = when {
            foodIsRawRef == entryIsRaw -> rawWeight
            foodIsRawRef && !entryIsRaw -> rawWeight / yieldSafe // entered cooked weight -> convert to raw ref
            else -> rawWeight * yieldSafe // entered raw weight -> convert to cooked ref
        }
        val factor = effectiveRefGrams / 100.0
        return ComputedNutrients(
            gramsEquivalent = round1(rawWeight),
            kcal = round1(kcalPer100g * factor),
            proteinG = round1(proteinPer100g * factor),
            carbsG = round1(carbsPer100g * factor),
            fatG = round1(fatPer100g * factor),
            fibreG = round1(fibrePer100g * factor)
        )
    }

    data class ProteinAffordability(
        val foodName: String,
        val totalProteinPerKgG: Double,
        val costPerGramInr: Double,
        val costPer25gProteinInr: Double,
        val kcalPer25gProtein: Double,
        val monthlyCostFor25gDailyInr: Double
    )

    /**
     * Exact Section 16 formulas:
     * Total protein = quantity * concentration
     * Cost per gram = price / total protein
     * Cost per 25 g = cost per gram * 25
     */
    fun computeProteinAffordability(
        foodName: String,
        pricePerKgInr: Double,
        proteinPer100g: Double,
        kcalPer100g: Double
    ): ProteinAffordability {
        val totalProteinPerKg = max(0.1, 1000.0 * (proteinPer100g / 100.0))
        val costPerGram = if (pricePerKgInr > 0) pricePerKgInr / totalProteinPerKg else 0.0
        val costPer25g = costPerGram * 25.0
        val gramsNeededFor25g = (25.0 / max(0.1, proteinPer100g)) * 100.0
        val kcalPer25g = (gramsNeededFor25g / 100.0) * kcalPer100g
        return ProteinAffordability(
            foodName = foodName,
            totalProteinPerKgG = round1(totalProteinPerKg),
            costPerGramInr = round2(costPerGram),
            costPer25gProteinInr = round1(costPer25g),
            kcalPer25gProtein = round1(kcalPer25g),
            monthlyCostFor25gDailyInr = round1(costPer25g * 30.0)
        )
    }

    data class ProteinGapOption(
        val title: String,
        val tag: String,
        val proteinG: Double,
        val kcal: Double,
        val extraCostInr: Double,
        val prepMinutes: Int,
        val details: String
    )

    fun proteinGapSuggestions(gapGrams: Double): List<ProteinGapOption> {
        val target = max(0.0, gapGrams)
        if (target <= 1.0) return emptyList()
        return listOf(
            ProteinGapOption(
                title = "Dry Soya Chunks Stir-Fry / Curry",
                tag = "Cheapest & Household",
                proteinG = round1(min(52.0, max(26.0, target))),
                kcal = round1((min(52.0, max(26.0, target)) / 52.0) * 345.0),
                extraCostInr = round1((min(52.0, max(26.0, target)) / 52.0) * 18.0),
                prepMinutes = 12,
                details = "${((min(52.0, max(26.0, target)) / 52.0) * 100.0).roundToInt()}g dry soya chunks (boiled & squeezed) with spices."
            ),
            ProteinGapOption(
                title = "Boiled Eggs (Egg Boiler)",
                tag = "Quickest",
                proteinG = round1(min(37.8, max(18.9, (target / 6.3).roundToInt() * 6.3))),
                kcal = round1(min(432.0, max(216.0, (target / 6.3).roundToInt() * 72.0))),
                extraCostInr = round1(min(6, max(3, (target / 6.3).roundToInt())) * 7.5),
                prepMinutes = 8,
                details = "${min(6, max(3, (target / 6.3).roundToInt()))} large boiled eggs — zero oil, portable."
            ),
            ProteinGapOption(
                title = "Curd + Roasted Chana Bowl",
                tag = "No-Cook / Office",
                proteinG = 22.0,
                kcal = 340.0,
                extraCostInr = 22.0,
                prepMinutes = 2,
                details = "250g household curd (8.8g) + 60g roasted chana (13.2g). Easy office snack."
            ),
            ProteinGapOption(
                title = "Sattu + Milk / Water Shake",
                tag = "No-Cook / Budget",
                proteinG = 23.0,
                kcal = 315.0,
                extraCostInr = 18.0,
                prepMinutes = 2,
                details = "60g chana sattu (13.2g) + 300ml milk (9.6g) or spiced chaas."
            ),
            ProteinGapOption(
                title = "Egg Whites + 2 Whole Eggs Bhurji",
                tag = "Lowest Calorie",
                proteinG = 27.0,
                kcal = 225.0,
                extraCostInr = 38.0,
                prepMinutes = 10,
                details = "2 whole eggs + 4 egg whites with onion, tomato, and minimal oil."
            ),
            ProteinGapOption(
                title = "Household Dal + Curd + Milk",
                tag = "Household-Only (₹0 Extra)",
                proteinG = 24.5,
                kcal = 385.0,
                extraCostInr = 0.0,
                prepMinutes = 5,
                details = "Extra katori thick dal (50g dry = 12g) + 200g curd (7g) + 180ml milk (5.7g)."
            )
        )
    }

    // -------------------------------------------------------------------------
    // 4. WEEKLY DISCIPLINE SCORE (Section 21)
    // -------------------------------------------------------------------------

    data class DisciplineResult(
        val score: Int,
        val classification: String,
        val dataCompletenessPct: Int,
        val breakdown: Map<String, Double>
    )

    /**
     * Weekly score weights:
     * Workouts 30, Protein 20, Sleep 20, Walking 10, Calories 10, Budget 10.
     * Proportional over eligible days; rest/medical rest days not penalized; missing != completed.
     */
    fun computeWeeklyDiscipline(
        workoutsCompleted: Int,
        workoutsTarget: Int,
        proteinDaysHit: Int,
        proteinDaysEligible: Int,
        sleepDaysHit: Int,
        sleepDaysEligible: Int,
        stepsDaysHit: Int,
        stepsDaysEligible: Int,
        calorieLogDays: Int,
        calorieDaysEligible: Int,
        withinBudget: Boolean?,
        totalDaysWithAnyLog: Int
    ): DisciplineResult {
        val wScore = if (workoutsTarget <= 0) 30.0 else min(1.0, workoutsCompleted.toDouble() / workoutsTarget) * 30.0
        val pScore = if (proteinDaysEligible <= 0) 0.0 else min(1.0, proteinDaysHit.toDouble() / proteinDaysEligible) * 20.0
        val sScore = if (sleepDaysEligible <= 0) 0.0 else min(1.0, sleepDaysHit.toDouble() / sleepDaysEligible) * 20.0
        val stepScore = if (stepsDaysEligible <= 0) 0.0 else min(1.0, stepsDaysHit.toDouble() / stepsDaysEligible) * 10.0
        val calScore = if (calorieDaysEligible <= 0) 0.0 else min(1.0, calorieLogDays.toDouble() / calorieDaysEligible) * 10.0
        val budScore = when (withinBudget) {
            true -> 10.0
            false -> 3.0
            null -> 0.0
        }

        val total = (wScore + pScore + sScore + stepScore + calScore + budScore).roundToInt().coerceIn(0, 100)
        val classification = when {
            total >= 90 -> "Exceptional"
            total >= 80 -> "Strong"
            total >= 70 -> "Foundation"
            total >= 60 -> "Adjust"
            else -> "Simplify"
        }
        val completeness = ((min(7, totalDaysWithAnyLog) / 7.0) * 100).roundToInt()
        return DisciplineResult(
            score = total,
            classification = classification,
            dataCompletenessPct = completeness,
            breakdown = mapOf(
                "Workouts" to round1(wScore),
                "Protein" to round1(pScore),
                "Sleep" to round1(sScore),
                "Steps" to round1(stepScore),
                "Calories" to round1(calScore),
                "Budget" to round1(budScore)
            )
        )
    }

    // -------------------------------------------------------------------------
    // 5. GAMIFICATION LEVELS & XP (Section 22)
    // -------------------------------------------------------------------------

    data class LevelInfo(
        val name: String,
        val levelIndex: Int,
        val currentXp: Int,
        val levelMinXp: Int,
        val nextLevelXp: Int?,
        val progressFraction: Float
    )

    private val levels = listOf(
        "Initiate" to 0,
        "Recruit" to 250,
        "Warrior" to 750,
        "Spartan" to 1600,
        "Titan" to 3000,
        "Olympian" to 5000,
        "Ascendant" to 8000,
        "Legacy" to 12500
    )

    fun levelForXp(totalXp: Int): LevelInfo {
        val safeXp = max(0, totalXp)
        var currentIdx = 0
        for (i in levels.indices) {
            if (safeXp >= levels[i].second) currentIdx = i
        }
        val (name, minXp) = levels[currentIdx]
        val nextXp = levels.getOrNull(currentIdx + 1)?.second
        val fraction = if (nextXp == null) 1f else {
            ((safeXp - minXp).toFloat() / (nextXp - minXp).toFloat()).coerceIn(0f, 1f)
        }
        return LevelInfo(name, currentIdx + 1, safeXp, minXp, nextXp, fraction)
    }

    // -------------------------------------------------------------------------
    // 6. FINANCE & DISPOSABLE MONEY (Section 25)
    // -------------------------------------------------------------------------

    fun disposableIncomeInr(totalAvailableInr: Double, essentialExpensesInr: Double): Double =
        max(0.0, round1(totalAvailableInr - essentialExpensesInr))

    // -------------------------------------------------------------------------
    // 7. AUTOMATIC WEEKLY REVIEW ENGINE (Section 29)
    // -------------------------------------------------------------------------

    data class WeeklyReviewRecommendation(
        val category: String,
        val headline: String,
        val action: String
    )

    fun generateWeeklyReviewRecommendations(
        currentAvgWeightKg: Double?,
        previousAvgWeightKg: Double?,
        waistChangeCm: Double?,
        strengthTrendingUp: Boolean,
        workoutsCompleted: Int,
        workoutsTarget: Int,
        avgProteinG: Double?,
        proteinMinG: Double,
        proteinTargetG: Double,
        avgSleepHours: Double?,
        monthlySpentInr: Double,
        monthlyBudgetInr: Double,
        primaryGoal: String = PersonalizationEngine.GOAL_FAT_LOSS,
        safetyFlagsCsv: String = "",
        dietaryPreference: String = "",
        allergiesCsv: String = ""
    ): List<WeeklyReviewRecommendation> {
        val recs = mutableListOf<WeeklyReviewRecommendation>()
        val hasSafetyGuardrail = PersonalizationEngine.parseCsvSet(safetyFlagsCsv).isNotEmpty()
        val proteinStaples = AscensionEngine.practicalProteinExamples(
            profile = com.example.data.db.UserProfileEntity(
                dietaryPreference = dietaryPreference.ifBlank { "Vegetarian" },
                allergies = allergiesCsv
            ),
            personalization = com.example.data.db.UserPersonalizationProfileEntity(
                allergiesCsv = allergiesCsv
            )
        )

        if (currentAvgWeightKg != null && previousAvgWeightKg != null) {
            val delta = round2(currentAvgWeightKg - previousAvgWeightKg)
            when {
                hasSafetyGuardrail -> recs.add(
                    WeeklyReviewRecommendation(
                        "Weight Trend",
                        "Weekly trend logged (${if (delta >= 0) "+$delta" else "$delta"} kg/wk)",
                        "Safety guardrail active — never cut calories automatically. Focus on nourishing meals, hydration, sleep, and clinician-cleared targets."
                    )
                )
                primaryGoal.equals(PersonalizationEngine.GOAL_MUSCLE_GAIN, ignoreCase = true) -> when {
                    delta in 0.10..0.45 -> recs.add(
                        WeeklyReviewRecommendation(
                            "Weight Trend",
                            "Steady lean-gain pace (+${delta} kg/wk)",
                            "Stay the course. Keep current surplus, protein consistency, and progressive overload steady."
                        )
                    )
                    delta < 0.0 -> recs.add(
                        WeeklyReviewRecommendation(
                            "Weight Trend",
                            "Unintended weight drop (${delta} kg/wk)",
                            "Weight dipped during a muscle-gain goal. Check meal consistency and consider +100–150 kcal if recovery or strength stalls."
                        )
                    )
                    delta > 0.55 -> recs.add(
                        WeeklyReviewRecommendation(
                            "Weight Trend",
                            "Fast weight gain (+${delta} kg/wk)",
                            "Review sodium, hydration, and surplus size over 2–3 weeks before adjusting so gains stay lean."
                        )
                    )
                    else -> recs.add(
                        WeeklyReviewRecommendation(
                            "Weight Trend",
                            "Weight trend steady (${if (delta >= 0) "+$delta" else "$delta"} kg)",
                            "If scale and strength stay flat for 2–3 weeks during a gain goal, review meal adherence before adding +100–150 kcal."
                        )
                    )
                }
                primaryGoal.equals(PersonalizationEngine.GOAL_MAINTENANCE, ignoreCase = true) ||
                    primaryGoal.equals(PersonalizationEngine.GOAL_GENERAL, ignoreCase = true) -> recs.add(
                    WeeklyReviewRecommendation(
                        "Weight Trend",
                        if (delta in -0.35..0.35) "Weight stable (${if (delta >= 0) "+$delta" else "$delta"} kg/wk)"
                        else "Weight shifted (${if (delta >= 0) "+$delta" else "$delta"} kg/wk)",
                        "Stay focused on performance, sleep, daily steps, and consistent meal quality over multi-week averages."
                    )
                )
                delta in -0.75..-0.25 -> recs.add(
                    WeeklyReviewRecommendation(
                        "Weight Trend",
                        "Optimal fat-loss pace (${delta} kg/wk)",
                        "Stay the course. Keep current calories and training volume steady."
                    )
                )
                delta < -0.75 -> recs.add(
                    WeeklyReviewRecommendation(
                        "Weight Trend",
                        "Rapid loss detected (${delta} kg/wk)",
                        "Review intake, hydration, sleep, and fatigue. Consider +100–150 kcal if recovery or strength drops."
                    )
                )
                waistChangeCm != null && waistChangeCm <= -0.5 && strengthTrendingUp -> recs.add(
                    WeeklyReviewRecommendation(
                        "Recomposition",
                        "Scale stable, waist down & strength up",
                        "Strong body recomposition signal. Do not slash calories aggressively."
                    )
                )
                else -> recs.add(
                    WeeklyReviewRecommendation(
                        "Weight Trend",
                        "Weight trend steady (${if (delta >= 0) "+$delta" else "$delta"} kg)",
                        "Never adjust off a single weigh-in. If flat for 2–3 consecutive weeks with solid tracking, review cooking oil/portions and step count before trimming 100–150 kcal."
                    )
                )
            }
        } else {
            recs.add(
                WeeklyReviewRecommendation(
                    "Data Sufficiency",
                    "Need 2 weeks of weigh-ins for trend analysis",
                    "Weigh in 3–4 mornings/week after waking to calculate reliable 7-day rolling averages."
                )
            )
        }

        if (avgSleepHours != null && avgSleepHours < 7.0) {
            recs.add(
                WeeklyReviewRecommendation(
                    "Recovery",
                    "Sleep averaged ${round1(avgSleepHours)}h (< 7h target)",
                    "Prioritize a consistent lights-out routine. Use Busy Mode (30 min) on low-sleep days and hold weights steady."
                )
            )
        }

        if (avgProteinG != null && avgProteinG < proteinMinG) {
            recs.add(
                WeeklyReviewRecommendation(
                    "Protein",
                    "Protein averaged ${round1(avgProteinG)}g (below ${proteinMinG.roundToInt()}g floor)",
                    "Close the gap with preferred household staples ($proteinStaples) before buying supplements."
                )
            )
        } else if (avgProteinG != null && avgProteinG < proteinTargetG) {
            recs.add(
                WeeklyReviewRecommendation(
                    "Protein",
                    "Solid base (${round1(avgProteinG)}g), room toward ${proteinTargetG.roundToInt()}g",
                    "Add 1 easy portable protein snack ($proteinStaples) to lift your daily average."
                )
            )
        }

        if (workoutsCompleted < max(3, workoutsTarget - 1)) {
            recs.add(
                WeeklyReviewRecommendation(
                    "Training Consistency",
                    "$workoutsCompleted/$workoutsTarget sessions completed",
                    "Switch to Busy (30 min) or Survival (15 min) mode on hectic days instead of skipping. Never double up missed sessions."
                )
            )
        }

        if (monthlyBudgetInr > 0 && monthlySpentInr > monthlyBudgetInr) {
            recs.add(
                WeeklyReviewRecommendation(
                    "Finance",
                    "Fitness spend ₹${monthlySpentInr.roundToInt()} exceeded ₹${monthlyBudgetInr.roundToInt()} cap",
                    "Protect essential bills first. Pause optional accessories/supplements and lean on household protein."
                )
            )
        }

        return recs
    }

    fun round1(v: Double): Double = (v * 10.0).roundToInt() / 10.0
    fun round2(v: Double): Double = (v * 100.0).roundToInt() / 100.0
}
