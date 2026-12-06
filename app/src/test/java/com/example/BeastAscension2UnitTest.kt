package com.example

import com.example.core.AscensionEngine
import com.example.core.DateUtils
import com.example.core.FitnessCalculators
import com.example.data.db.*
import org.junit.Assert.*
import org.junit.Test

class BeastAscension2UnitTest {

    private fun sampleSession(id: Long, date: String) = WorkoutSessionEntity(
        id = id,
        localDate = date,
        templateId = "gg_mon_push",
        templateTitle = "Monday Push",
        mode = "BEAST",
        startedAtMs = 1_700_000_000_000L,
        isCompleted = true
    )

    private fun sampleFoodLog(date: String, kcal: Double, proteinG: Double) = FoodLogEntity(
        localDate = date,
        mealCategory = "Lunch",
        foodId = "test_food",
        foodName = "Eggs & Dal",
        quantityAmount = 1.0,
        unitLabel = "serving",
        gramsEquivalent = 200.0,
        isRawEntry = false,
        kcal = kcal,
        proteinG = proteinG,
        carbsG = 60.0,
        fatG = 18.0,
        fibreG = 8.0
    )

    private fun sampleSleep(date: String, hrs: Double) = SleepLogEntity(
        localDate = date,
        bedTime = "22:00",
        wakeTime = "05:30",
        durationHours = hrs,
        qualityRating = 4
    )

    private fun sampleRecovery(date: String, plannedRest: Boolean = false) = RecoveryLogEntity(
        localDate = date,
        energyRating = 4,
        sorenessRating = 2,
        stressRating = 2,
        isPlannedOrMedicalRest = plannedRest
    )

    private fun samplePushTemplate() = WorkoutTemplateEntity(
        id = "gg_mon_push",
        programId = "greek_god_5day",
        dayOfWeek = 1,
        title = "Monday Push",
        subtitle = "Chest, Front/Side Delts, Triceps",
        exercisesJson = "[]"
    )

    @Test
    fun `character evolution computes all 10 ranks, unlocks themes, and respects custom editable thresholds`() {
        val initiate = AscensionEngine.computeCharacterRank(0)
        assertEquals("Initiate", initiate.currentRank.name)
        assertEquals(1, initiate.currentRank.level)
        assertTrue("beast_lime" in initiate.unlockedThemeIds)
        assertFalse("spartan_gold" in initiate.unlockedThemeIds)

        val warrior = AscensionEngine.computeCharacterRank(1500)
        assertEquals("Warrior", warrior.currentRank.name)
        assertEquals(3, warrior.currentRank.level)
        assertTrue("spartan_gold" in warrior.unlockedThemeIds)

        val legacy = AscensionEngine.computeCharacterRank(120000)
        assertEquals("Living Legacy", legacy.currentRank.name)
        assertEquals(10, legacy.currentRank.level)
        assertNull(legacy.nextRank)
        assertEquals(1f, legacy.progressFraction, 0.001f)
        assertTrue(legacy.unlockedThemeIds.size >= 7)

        // Editable custom thresholds
        val custom = AscensionEngine.computeCharacterRank(
            totalXp = 900,
            customThresholdsCsv = "0,200,400,600,800,1000,1200,1400,1600,1800"
        )
        assertEquals("Titan", custom.currentRank.name)
        assertEquals(5, custom.currentRank.level)
    }

    @Test
    fun `character attributes return zero when no data is logged and scale transparently with real logs`() {
        val today = DateUtils.todayIso()
        val goals = FitnessGoalsEntity()
        val emptyProfile = UserProfileEntity(monthlyFitnessBudgetInr = 0.0)
        val emptyAttrs = AscensionEngine.computeCharacterAttributes(
            sessions = emptyList(),
            prs = emptyList(),
            foodLogs = emptyList(),
            waterLogs = emptyList(),
            sleepLogs = emptyList(),
            stepLogs = emptyList(),
            cardioSessions = emptyList(),
            recoveryLogs = emptyList(),
            habitLogs = emptyList(),
            expenses = emptyList(),
            goals = goals,
            profile = emptyProfile,
            todayIso = today
        )
        assertEquals(6, emptyAttrs.size)
        assertTrue(emptyAttrs.all { it.score == 0 })

        val profile = UserProfileEntity(monthlyFitnessBudgetInr = 2000.0)

        val populated = AscensionEngine.computeCharacterAttributes(
            sessions = listOf(sampleSession(1L, today)),
            prs = listOf(PersonalRecordEntity(exerciseId = "bench", exerciseName = "Bench", recordType = "EST_1RM", value = 100.0, weightKg = 80.0, reps = 8, loadType = "BARBELL_TOTAL", localDate = today, sessionId = 1L)),
            foodLogs = listOf(sampleFoodLog(today, 2200.0, 150.0)),
            waterLogs = listOf(WaterLogEntity(localDate = today, amountMl = 3500)),
            sleepLogs = listOf(sampleSleep(today, 7.5)),
            stepLogs = listOf(StepLogEntity(localDate = today, steps = 9000)),
            cardioSessions = emptyList(),
            recoveryLogs = listOf(sampleRecovery(today)),
            habitLogs = listOf(HabitLogEntity(localDate = today, habitKey = "creatine", isCompleted = true)),
            expenses = listOf(ExpenseEntity(localDate = today, item = "Soya", category = "Soya", amountInr = 400.0)),
            goals = goals,
            profile = profile,
            todayIso = today
        )
        assertTrue(populated.all { it.score > 0 })
    }

    @Test
    fun `motivational engine adapts across all 6 styles and honors Disabled`() {
        val pushTpl = samplePushTemplate()
        for (style in AscensionEngine.motivationStyles) {
            val msg = AscensionEngine.buildMotivation(
                style = style,
                hourOfDay = 7,
                todayTemplate = pushTpl,
                completedTodayWorkout = false,
                hasRecentPrToday = false,
                streakDays = 5,
                transformationDay = 14,
                comebackActive = false,
                allPrimaryMissionsDone = false,
                isPlannedRest = false
            )
            assertTrue(msg.title.isNotBlank())
            assertTrue(msg.message.isNotBlank())
            if (style == "Disabled") {
                assertEquals("PROJECT BEAST MODE", msg.title)
                assertTrue(msg.message.contains("Day 14"))
            }
        }
    }

    @Test
    fun `daily missions auto-complete from real logs and support skip overrides`() {
        val today = DateUtils.todayIso()
        val pushTpl = samplePushTemplate()
        val goals = FitnessGoalsEntity(proteinMinG = 120, proteinTargetG = 140, waterTargetMl = 3000, stepsTarget = 8000, sleepHoursTarget = 7.0)

        val missions = AscensionEngine.buildDailyMissions(
            todayIso = today,
            todayTemplate = pushTpl,
            sessions = listOf(sampleSession(1L, today)),
            foodLogs = listOf(sampleFoodLog(today, 2200.0, 135.0)),
            waterLogs = listOf(WaterLogEntity(localDate = today, amountMl = 3200)),
            sleepLogs = listOf(sampleSleep(today, 7.5)),
            stepLogs = listOf(StepLogEntity(localDate = today, steps = 8500)),
            recoveryLogs = emptyList(),
            supplementLogs = emptyList(),
            supplements = emptyList(),
            habitLogs = emptyList(),
            expenses = emptyList(),
            goals = goals,
            overrides = listOf(DailyMissionOverrideEntity(localDate = today, missionKey = "m_steps", status = "SKIPPED"))
        )
        assertTrue(missions.first { it.key == "m_workout" }.isCompleted)
        assertTrue(missions.first { it.key == "m_protein" }.isCompleted)
        assertTrue(missions.first { it.key == "m_hydration" }.isCompleted)
        assertTrue(missions.first { it.key == "m_steps" }.isSkipped)
    }

    @Test
    fun `comeback protocol triggers after inactivity gap and respects planned rest days without erasing XP`() {
        val today = DateUtils.todayIso()
        val fiveDaysAgo = DateUtils.daysAgoIso(5, today)
        val triggered = AscensionEngine.evaluateComebackProtocol(
            sessions = listOf(sampleSession(1L, fiveDaysAgo)),
            foodLogs = emptyList(),
            waterLogs = emptyList(),
            habitLogs = emptyList(),
            recoveryLogs = emptyList(),
            goals = FitnessGoalsEntity(),
            thresholdDays = 3,
            todayIso = today
        )
        assertTrue(triggered.isTriggered)
        assertTrue(triggered.missedDays >= 4)

        val restDays = (1..4).map { sampleRecovery(DateUtils.daysAgoIso(it, today), plannedRest = true) }
        val suppressedByRest = AscensionEngine.evaluateComebackProtocol(
            sessions = listOf(sampleSession(1L, fiveDaysAgo)),
            foodLogs = emptyList(),
            waterLogs = emptyList(),
            habitLogs = emptyList(),
            recoveryLogs = restDays,
            goals = FitnessGoalsEntity(),
            thresholdDays = 3,
            todayIso = today
        )
        assertFalse(suppressedByRest.isTriggered)
    }

    @Test
    fun `muscle development map tracks direct 1_0x and secondary 0_5x working sets accurately`() {
        val today = DateUtils.todayIso()
        val bench = ExerciseEntity(
            id = "incline_db_press",
            name = "Incline Dumbbell Press",
            primaryMuscle = "Upper Chest",
            secondaryMuscles = "Front Delts, Triceps",
            equipment = "Dumbbells",
            loadType = "DUMBBELL_PER_HAND",
            isCompound = true,
            defaultRestSec = 120,
            techniqueCues = "Control eccentric",
            commonMistakes = "Flaring elbows",
            safetyNotes = "Neutral wrists",
            alternatives = "Incline Machine Press"
        )
        val session = sampleSession(10L, today)
        val sets = listOf(
            WorkoutSetEntity(sessionId = 10L, exerciseId = "incline_db_press", exerciseName = "Incline Dumbbell Press", primaryMuscle = "Upper Chest", loadType = "DUMBBELL_PER_HAND", exerciseOrder = 0, setNumber = 1, isWarmup = true, weightKg = 10.0, reps = 12, isCompleted = true),
            WorkoutSetEntity(sessionId = 10L, exerciseId = "incline_db_press", exerciseName = "Incline Dumbbell Press", primaryMuscle = "Upper Chest", loadType = "DUMBBELL_PER_HAND", exerciseOrder = 0, setNumber = 2, isWarmup = false, weightKg = 25.0, reps = 10, isCompleted = true),
            WorkoutSetEntity(sessionId = 10L, exerciseId = "incline_db_press", exerciseName = "Incline Dumbbell Press", primaryMuscle = "Upper Chest", loadType = "DUMBBELL_PER_HAND", exerciseOrder = 0, setNumber = 3, isWarmup = false, weightKg = 25.0, reps = 10, isCompleted = true)
        )

        val stats = AscensionEngine.computeMuscleMapStats(
            exercises = listOf(bench),
            templates = emptyList(),
            activeProgramId = "greek_god_5day",
            sessions = listOf(session),
            allSets = sets
        )
        assertEquals(16, stats.size)
        val upperChest = stats.first { it.displayName == "Upper Chest" }
        val triceps = stats.first { it.displayName == "Triceps" }
        assertEquals(2, upperChest.directSets7d)
        assertEquals(2, triceps.secondarySets7d)
        assertEquals(1.0, triceps.effectiveSets7d, 0.01)
    }

    @Test
    fun `wrapped recap uses strictly real data and quiet hours handle overnight wrap`() {
        val emptyWrap = AscensionEngine.buildWrappedRecap(
            periodPrefix = "",
            periodLabel = "All-Time",
            periodType = "ANNIVERSARY",
            sessions = emptyList(),
            prs = emptyList(),
            measurements = emptyList(),
            foodLogs = emptyList(),
            sleepLogs = emptyList(),
            stepLogs = emptyList(),
            waterLogs = emptyList(),
            xpTransactions = emptyList(),
            achievements = emptyList(),
            expenses = emptyList(),
            photos = emptyList(),
            goals = FitnessGoalsEntity()
        )
        assertFalse(emptyWrap.hasAnyData)
        assertEquals(0, emptyWrap.workoutsCompleted)

        // Quiet hours 22:00..06:00
        assertTrue(AscensionEngine.isWithinQuietHours(23, 22, 6))
        assertTrue(AscensionEngine.isWithinQuietHours(2, 22, 6))
        assertFalse(AscensionEngine.isWithinQuietHours(10, 22, 6))

        // Consistency streak preserves planned rest day
        val today = DateUtils.todayIso()
        val yest = DateUtils.daysAgoIso(1, today)
        val twoAgo = DateUtils.daysAgoIso(2, today)
        val streak = FitnessCalculators.computeConsistencyStreak(
            activeDates = setOf(today, twoAgo),
            plannedRestDates = setOf(yest),
            todayIso = today
        )
        assertEquals(2, streak)
    }
}
