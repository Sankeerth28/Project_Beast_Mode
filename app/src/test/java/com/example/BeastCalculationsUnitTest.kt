package com.example

import com.example.core.BeastCalculations
import com.example.core.DateUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BeastCalculationsUnitTest {

    @Test
    fun `epley 1RM and dumbbell per-hand volume distinguish load types accurately`() {
        assertEquals(21.0, BeastCalculations.estimated1RmKg(15.0, 12), 0.1)
        assertEquals(60.0, BeastCalculations.estimated1RmKg(60.0, 1), 0.01)

        // 15kg dumbbell per hand * 2 hands * 10 reps = 300kg tonnage
        assertEquals(300.0, BeastCalculations.setVolumeKg(15.0, 10, "DUMBBELL_PER_HAND"), 0.01)
        // 60kg barbell total * 10 reps = 600kg tonnage
        assertEquals(600.0, BeastCalculations.setVolumeKg(60.0, 10, "BARBELL_TOTAL"), 0.01)
    }

    @Test
    fun `progressive overload suggests increase only on clean upper rep hit and holds on low sleep`() {
        val topHitSets = listOf(
            BeastCalculations.SetPerformance(15.0, 12, 2),
            BeastCalculations.SetPerformance(15.0, 12, 2),
            BeastCalculations.SetPerformance(15.0, 12, 1)
        )
        val recGoodSleep = BeastCalculations.evaluateOverload(
            recentWorkingSets = topHitSets,
            previousSessionTopWeight = 15.0,
            previousSessionTotalReps = 33,
            targetRepMin = 8,
            targetRepMax = 12,
            loadType = "DUMBBELL_PER_HAND",
            recentAvgSleepHours = 7.5
        )
        assertEquals("INCREASE", recGoodSleep.action)
        assertEquals(17.0, recGoodSleep.suggestedWeightKg!!, 0.01)

        val recLowSleep = BeastCalculations.evaluateOverload(
            recentWorkingSets = topHitSets,
            previousSessionTopWeight = 15.0,
            previousSessionTotalReps = 33,
            targetRepMin = 8,
            targetRepMax = 12,
            loadType = "DUMBBELL_PER_HAND",
            recentAvgSleepHours = 6.1
        )
        assertEquals("HOLD", recLowSleep.action)
    }

    @Test
    fun `raw and cooked food macro conversion uses cooking yield accurately`() {
        // Dry soya reference: 345 kcal, 52g P per 100g dry; cooked yield factor = 3.0x
        // 300g cooked soya == 100g dry soya -> 345 kcal, 52g P
        val cooked = BeastCalculations.computeFoodMacros(
            quantityAmount = 300.0,
            gramsPerUnit = 1.0,
            foodIsRawRef = true,
            entryIsRaw = false,
            cookedYieldFactor = 3.0,
            kcalPer100g = 345.0,
            proteinPer100g = 52.0,
            carbsPer100g = 33.0,
            fatPer100g = 0.5,
            fibrePer100g = 13.0
        )
        assertEquals(345.0, cooked.kcal, 0.1)
        assertEquals(52.0, cooked.proteinG, 0.1)
    }

    @Test
    fun `protein affordability formula computes exact cost per gram and cost per 25g`() {
        // Soya chunks ₹180/kg, 52% protein -> 520g protein/kg -> ₹0.35/g -> ₹8.7/25g
        val soya = BeastCalculations.computeProteinAffordability("Dry Soya", 180.0, 52.0, 345.0)
        assertEquals(520.0, soya.totalProteinPerKgG, 0.1)
        assertEquals(0.35, soya.costPerGramInr, 0.02)
        assertEquals(8.7, soya.costPer25gProteinInr, 0.1)
    }

    @Test
    fun `weekly discipline score applies exact weights and classifications`() {
        val perfect = BeastCalculations.computeWeeklyDiscipline(
            workoutsCompleted = 5, workoutsTarget = 5,
            proteinDaysHit = 7, proteinDaysEligible = 7,
            sleepDaysHit = 7, sleepDaysEligible = 7,
            stepsDaysHit = 7, stepsDaysEligible = 7,
            calorieLogDays = 7, calorieDaysEligible = 7,
            withinBudget = true,
            totalDaysWithAnyLog = 7
        )
        assertEquals(100, perfect.score)
        assertEquals("Exceptional", perfect.classification)

        val simplify = BeastCalculations.computeWeeklyDiscipline(
            workoutsCompleted = 1, workoutsTarget = 5,
            proteinDaysHit = 1, proteinDaysEligible = 7,
            sleepDaysHit = 1, sleepDaysEligible = 7,
            stepsDaysHit = 1, stepsDaysEligible = 7,
            calorieLogDays = 2, calorieDaysEligible = 7,
            withinBudget = false,
            totalDaysWithAnyLog = 2
        )
        assertTrue(simplify.score < 60)
        assertEquals("Simplify", simplify.classification)
    }

    @Test
    fun `rolling 7 day average ignores empty windows and computes exact mean`() {
        val weights = listOf(
            "2026-12-01" to 102.0,
            "2026-12-03" to 101.4,
            "2026-12-05" to 101.1,
            "2026-11-20" to 105.0 // outside 7d window
        )
        val avg = BeastCalculations.rolling7DayAverage(weights, "2026-12-05")
        assertNotNull(avg)
        assertEquals(101.5, avg!!, 0.05)

        val emptyAvg = BeastCalculations.rolling7DayAverage(emptyList(), "2026-12-05")
        assertNull(emptyAvg)
    }

    @Test
    fun `disposable income protects essential expenses and never returns negative`() {
        assertEquals(2500.0, BeastCalculations.disposableIncomeInr(10000.0, 7500.0), 0.01)
        assertEquals(0.0, BeastCalculations.disposableIncomeInr(8000.0, 9500.0), 0.01)
    }

    @Test
    fun `asia kolkata date arithmetic is deterministic`() {
        assertEquals("2026-12-04", DateUtils.addDays("2026-12-05", -1))
        assertEquals(7, DateUtils.daysBetweenInclusive("2026-12-01", "2026-12-07"))
        assertEquals("2026-11-30", DateUtils.weekStartMondayIso("2026-12-05"))
    }
}
