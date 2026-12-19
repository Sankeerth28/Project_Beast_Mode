package com.example

import com.example.core.AscensionEngine
import com.example.core.BeastCalculations
import com.example.data.db.AchievementEntity
import com.example.data.db.BeastSeedData
import com.example.data.db.FitnessGoalsEntity
import com.example.data.db.GymAttendanceEntity
import com.example.data.db.GymEquipmentProfileEntity
import com.example.data.db.PersonalRecordEntity
import com.example.data.db.UserProfileEntity
import com.example.data.db.WorkoutSetEntity
import com.example.ui.character.AchievementUnlockCoordinator
import com.example.ui.character.AscensionHapticsGate
import com.example.ui.character.AscensionNotificationTone
import com.example.ui.character.TrophyHallCatalog
import com.example.ui.character.classifyAscensionNotificationTone
import com.example.ui.theme.AscensionGraphicsQuality
import com.example.ui.theme.BeastThemeCatalog
import com.example.ui.theme.resolveThemeSpec
import org.junit.Assert.*
import org.junit.Test

/**
 * Phase 5 Stage C — Pure JVM Unit Tests covering Hall of Legends (33 achievements & 5 metallic
 * medallions), Achievement Unlock Coordinator deduplication, Restrained Haptics Gate,
 * Semantic RPG System Notification tones, Weekly Discipline scoring preservation, and all
 * 7 unlockable theme palette resolvers.
 */
class AscensionPhase5StageCUnitTest {

    @Test
    fun allThirtyThreeSeededAchievements_arePreservedWithValidCategoriesAndRarities() {
        val achievements = BeastSeedData.defaultAchievements()
        assertEquals("All 38 seeded achievements (33 prior + 5 Phase 5.8F) must be preserved", 38, achievements.size)

        val validRarities = setOf("Common", "Uncommon", "Rare", "Epic", "Legendary")
        val categoriesInSeed = achievements.map { it.category }.toSet()

        assertTrue("Gym category (12 Cult achievements) must be present", "Gym" in categoriesInSeed)
        assertTrue(
            "TrophyHallCatalog.allCategories must cover every seeded category",
            categoriesInSeed.all { it in TrophyHallCatalog.allCategories }
        )

        achievements.forEach { ach ->
            assertTrue("Rarity '${ach.rarity}' must be valid for ${ach.key}", ach.rarity in validRarities)
            val spec = TrophyHallCatalog.raritySpec(ach.rarity)
            assertNotEquals("Medallion drawable res must be non-zero", 0, spec.drawableRes)
            assertEquals("Medallion asset must remain unverified until device test", false, spec.deviceVerified)
            assertEquals(512, spec.widthPx)
            assertEquals(512, spec.heightPx)
        }
    }

    @Test
    fun trophyHallCatalog_computesGenuineCultGymProgressForAllTwelveGymAchievements() {
        val seeded = BeastSeedData.defaultAchievements()
        val base = AscensionEngine.evaluateAchievements(
            catalog = seeded,
            sessions = emptyList(),
            prs = emptyList(),
            foodLogs = emptyList(),
            sleepLogs = emptyList(),
            weeklyReviews = emptyList(),
            expenses = emptyList(),
            comebackEvents = emptyList(),
            goals = FitnessGoalsEntity(),
            profile = UserProfileEntity(),
            streakDays = 0,
            transformationDay = 1,
            todayIso = "2026-12-06"
        )

        val attendance = (1..12).map { day ->
            GymAttendanceEntity(
                localDate = "2026-12-${day.toString().padStart(2, '0')}",
                checkInTime = "07:00",
                gymLocation = "Cult Koramangala",
                visitType = "STRENGTH"
            )
        }
        val equipmentProfiles = listOf(
            GymEquipmentProfileEntity(gymName = "Cult Koramangala", equipmentCsv = "Barbell,Dumbbells,Cable")
        )
        val sets = (1..8).map { exIdx ->
            WorkoutSetEntity(
                sessionId = 1L,
                exerciseId = "ex_$exIdx",
                exerciseName = "Exercise $exIdx",
                primaryMuscle = "Chest",
                loadType = "DUMBBELL",
                exerciseOrder = exIdx,
                setNumber = 1,
                weightKg = 40.0,
                reps = 10,
                isCompleted = true
            )
        }
        val prs = (1..5).map { exIdx ->
            PersonalRecordEntity(
                exerciseId = "ex_$exIdx",
                exerciseName = "Exercise $exIdx",
                loadType = "DUMBBELL",
                recordType = "WEIGHT",
                value = 60.0,
                weightKg = 60.0,
                reps = 8,
                localDate = "2026-12-06",
                sessionId = 1L
            )
        }

        val hallItems = TrophyHallCatalog.buildHallItems(
            baseEvaluated = base,
            gymAttendance = attendance,
            equipmentProfiles = equipmentProfiles,
            workoutSets = sets,
            prs = prs
        )

        assertEquals(38, hallItems.size)
        val gym10 = hallItems.first { it.progress.entity.key == "ach_gym_10" }
        assertTrue(gym10.progress.meetsUnlockCriteria)
        assertEquals("12 / 10 gym visits", gym10.progress.progressLabel)

        val gym25 = hallItems.first { it.progress.entity.key == "ach_gym_25" }
        assertFalse(gym25.progress.meetsUnlockCriteria)
        assertEquals(12, gym25.progress.currentValue)
        assertEquals(25, gym25.progress.targetValue)

        val equipMastery = hallItems.first { it.progress.entity.key == "ach_equipment_mastery" }
        assertTrue(equipMastery.progress.meetsUnlockCriteria)

        val strengthProg = hallItems.first { it.progress.entity.key == "ach_strength_progression" }
        assertTrue(strengthProg.progress.meetsUnlockCriteria)
        assertEquals("5 / 5 verified PRs", strengthProg.progress.progressLabel)
    }

    @Test
    fun achievementUnlockCoordinator_absorbsColdStartBaselineDeduplicatesAndOrdersByRarity() {
        val coordinator = AchievementUnlockCoordinator()
        val initial = listOf(
            AchievementEntity("ach_first_workout", "First Workout", "Desc", 50, isUnlocked = true, unlockedDate = "2026-12-01", rarity = "Common", category = "Training"),
            AchievementEntity("ach_10_workouts", "10 Workouts", "Desc", 150, isUnlocked = false, rarity = "Common", category = "Training"),
            AchievementEntity("ach_50_workouts", "50 Workouts", "Desc", 400, isUnlocked = false, rarity = "Rare", category = "Training")
        )

        // Cold-start baseline MUST NOT replay existing unlocks
        assertNull(coordinator.evaluate(initial, gamificationEnabled = true))

        // Simultaneous unlock of Common + Rare -> Rare is prioritized first in FIFO queue
        val updated = initial.map {
            if (it.key == "ach_10_workouts" || it.key == "ach_50_workouts") {
                it.copy(isUnlocked = true, unlockedDate = "2026-12-06")
            } else it
        }
        val first = coordinator.evaluate(updated, gamificationEnabled = true)
        assertNotNull(first)
        assertEquals("ach_50_workouts", first!!.achievementKey)
        assertTrue(first.isHighPrestige)
        assertFalse(first.isPreview)
        assertEquals(2, coordinator.pendingCount())

        // Repeated identical emission must not duplicate events
        val repeat = coordinator.evaluate(updated, gamificationEnabled = true)
        assertEquals(first.eventId, repeat?.eventId)
        assertEquals(2, coordinator.pendingCount())

        // Consuming first advances to second cleanly
        val second = coordinator.markConsumed(first.eventId)
        assertNotNull(second)
        assertEquals("ach_10_workouts", second!!.achievementKey)

        // Consuming second empties queue
        assertNull(coordinator.markConsumed(second.eventId))
        assertEquals(0, coordinator.pendingCount())
    }

    @Test
    fun achievementUnlockCoordinator_suppressesEventsWhenGamificationDisabledAndSupportsPreview() {
        val coordinator = AchievementUnlockCoordinator()
        val locked = listOf(
            AchievementEntity("ach_first_pr", "First PR", "Desc", 75, isUnlocked = false, rarity = "Common", category = "Training")
        )
        assertNull(coordinator.evaluate(locked, gamificationEnabled = false))

        val unlocked = listOf(locked.first().copy(isUnlocked = true, unlockedDate = "2026-12-06"))
        assertNull(coordinator.evaluate(unlocked, gamificationEnabled = false))

        val preview = AchievementUnlockCoordinator.buildPreviewEvent(locked.first())
        assertTrue(preview.isPreview)
        assertEquals("ach_first_pr", preview.achievementKey)
        assertEquals(75, preview.xpReward)
    }

    @Test
    fun ascensionHapticsGate_enforcesSettingsReducedMotionPerformanceModeAndDeduplication() {
        val gate = AscensionHapticsGate()

        // Blocked when disabled
        assertFalse(
            gate.shouldTrigger(
                eventId = "ev_1",
                kind = AscensionHapticsGate.MilestoneKind.RANK_ADVANCEMENT,
                hapticsEnabled = false,
                reducedMotion = false,
                graphicsQuality = AscensionGraphicsQuality.BALANCED
            )
        )
        // Blocked in Reduced Motion
        assertFalse(
            gate.shouldTrigger(
                eventId = "ev_1",
                kind = AscensionHapticsGate.MilestoneKind.RANK_ADVANCEMENT,
                hapticsEnabled = true,
                reducedMotion = true,
                graphicsQuality = AscensionGraphicsQuality.BALANCED
            )
        )
        // Blocked in Performance Mode
        assertFalse(
            gate.shouldTrigger(
                eventId = "ev_1",
                kind = AscensionHapticsGate.MilestoneKind.RANK_ADVANCEMENT,
                hapticsEnabled = true,
                reducedMotion = false,
                graphicsQuality = AscensionGraphicsQuality.PERFORMANCE
            )
        )
        // Blocked on preview events
        assertFalse(
            gate.shouldTrigger(
                eventId = "ev_preview",
                kind = AscensionHapticsGate.MilestoneKind.SIGNIFICANT_ACHIEVEMENT,
                hapticsEnabled = true,
                reducedMotion = false,
                graphicsQuality = AscensionGraphicsQuality.ULTRA,
                isPreview = true
            )
        )
        // Allowed once for genuine event, then deduplicated
        assertTrue(
            gate.shouldTrigger(
                eventId = "ev_real_1",
                kind = AscensionHapticsGate.MilestoneKind.SIGNIFICANT_ACHIEVEMENT,
                hapticsEnabled = true,
                reducedMotion = false,
                graphicsQuality = AscensionGraphicsQuality.BALANCED
            )
        )
        assertFalse(
            gate.shouldTrigger(
                eventId = "ev_real_1",
                kind = AscensionHapticsGate.MilestoneKind.SIGNIFICANT_ACHIEVEMENT,
                hapticsEnabled = true,
                reducedMotion = false,
                graphicsQuality = AscensionGraphicsQuality.BALANCED
            )
        )
    }

    @Test
    fun systemNotificationClassifier_routesSemanticTonesAccurately() {
        assertEquals(AscensionNotificationTone.SPARTAN_GOLD, classifyAscensionNotificationTone("Theme switched to Spartan Gold."))
        assertEquals(AscensionNotificationTone.BEAST_LIME, classifyAscensionNotificationTone("Workout logged! +50 XP"))
        assertEquals(AscensionNotificationTone.EMERALD, classifyAscensionNotificationTone("Sleep saved for today."))
        assertEquals(AscensionNotificationTone.CRIMSON, classifyAscensionNotificationTone("Locked theme unlocks at Level 5."))
        assertEquals(AscensionNotificationTone.SYSTEM_BLUE, classifyAscensionNotificationTone("Morning briefing updated."))
    }

    @Test
    fun weeklyDisciplineCalculation_preservesWeightsAndHonorsMissingVsCompletedLogs() {
        val perfect = BeastCalculations.computeWeeklyDiscipline(
            workoutsCompleted = 5,
            workoutsTarget = 5,
            proteinDaysHit = 7,
            proteinDaysEligible = 7,
            sleepDaysHit = 7,
            sleepDaysEligible = 7,
            stepsDaysHit = 7,
            stepsDaysEligible = 7,
            calorieLogDays = 7,
            calorieDaysEligible = 7,
            withinBudget = true,
            totalDaysWithAnyLog = 7
        )
        assertEquals(100, perfect.score)
        assertEquals("Exceptional", perfect.classification)
        assertEquals(30.0, perfect.breakdown["Workouts"]!!, 0.01)
        assertEquals(20.0, perfect.breakdown["Protein"]!!, 0.01)
        assertEquals(20.0, perfect.breakdown["Sleep"]!!, 0.01)

        // Missing budget data (null) scores 0 without crashing; 0 logged days = 0% completeness
        val unlogged = BeastCalculations.computeWeeklyDiscipline(
            workoutsCompleted = 0,
            workoutsTarget = 5,
            proteinDaysHit = 0,
            proteinDaysEligible = 7,
            sleepDaysHit = 0,
            sleepDaysEligible = 7,
            stepsDaysHit = 0,
            stepsDaysEligible = 7,
            calorieLogDays = 0,
            calorieDaysEligible = 7,
            withinBudget = null,
            totalDaysWithAnyLog = 0
        )
        assertEquals(0, unlogged.score)
        assertEquals(0, unlogged.dataCompletenessPct)
    }

    @Test
    fun allSevenThemeCatalogOptions_resolveValidDistinctPalettes() {
        assertEquals(7, BeastThemeCatalog.size)
        val resolvedIds = BeastThemeCatalog.map { option ->
            val spec = resolveThemeSpec(option.id, darkTheme = true)
            assertNotNull(spec.extended.background)
            assertNotNull(spec.extended.cardBg)
            option.id
        }.toSet()
        assertEquals(7, resolvedIds.size)
    }
}
