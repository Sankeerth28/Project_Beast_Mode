package com.example.core

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Clean facade delegating Ascension 2.0 & widget analytics to BeastCalculations
 * while providing deterministic streak, discipline, and rolling-weight calculations.
 */
object FitnessCalculators {

    fun estimated1RmEpley(weightKg: Double, reps: Int): Double =
        BeastCalculations.estimated1RmKg(weightKg, reps)

    fun rollingAverageWeight(
        datedWeights: List<Pair<String, Double>>,
        windowDays: Int = 7,
        anchorDateIso: String = DateUtils.todayIso()
    ): Double? {
        if (datedWeights.isEmpty()) return null
        val startIso = DateUtils.addDays(anchorDateIso, -(windowDays - 1).coerceAtLeast(0))
        val inWindow = datedWeights
            .filter { (d, v) -> d in startIso..anchorDateIso && v > 0.0 }
            .map { it.second }
        if (inWindow.isEmpty()) return null
        return BeastCalculations.round2(inWindow.average())
    }

    /**
     * Counts consecutive consistency days backwards from [todayIso].
     * Planned or medical rest days preserve the streak without inflating it as missed.
     */
    fun computeConsistencyStreak(
        activeDates: Set<String>,
        plannedRestDates: Set<String>,
        todayIso: String = DateUtils.todayIso()
    ): Int {
        var streak = 0
        var offset = 0
        // If today has not been logged yet, start checking from yesterday so an in-progress day doesn't show 0 prematurely
        if (todayIso !in activeDates && todayIso !in plannedRestDates) {
            offset = 1
        }
        while (offset < 3650) {
            val d = DateUtils.addDays(todayIso, -offset)
            when {
                d in activeDates -> streak++
                d in plannedRestDates -> {
                    // Planned/medical rest day protects continuity
                }
                else -> break
            }
            offset++
        }
        return streak
    }

    /**
     * Transparent 0..100 weekly discipline score built strictly from real logged data.
     * Weights: Training (30), Protein/Nutrition (30), Sleep (15), Steps (15), Habits (10).
     */
    fun weeklyDisciplineScore(
        sessionsThisWeek: Int,
        targetSessions: Int,
        proteinFloorDays: Int,
        loggedNutritionDays: Int,
        sleepGoodDays: Int,
        stepsGoodDays: Int,
        habitCompletionRate: Double
    ): Int {
        val trainScore = ((sessionsThisWeek.toDouble() / max(1, targetSessions)) * 30.0)
            .coerceIn(0.0, 30.0)
        val protScore = ((proteinFloorDays.toDouble() / 7.0) * 20.0).coerceIn(0.0, 20.0)
        val logScore = ((loggedNutritionDays.toDouble() / 7.0) * 10.0).coerceIn(0.0, 10.0)
        val sleepScore = ((sleepGoodDays.toDouble() / 7.0) * 15.0).coerceIn(0.0, 15.0)
        val stepsScore = ((stepsGoodDays.toDouble() / 7.0) * 15.0).coerceIn(0.0, 15.0)
        val habitScore = (habitCompletionRate.coerceIn(0.0, 1.0) * 10.0)
        return min(100, (trainScore + protScore + logScore + sleepScore + stepsScore + habitScore).roundToInt())
    }
}
