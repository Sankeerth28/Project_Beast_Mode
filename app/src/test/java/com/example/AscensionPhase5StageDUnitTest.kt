package com.example

import com.example.core.AscensionEngine
import com.example.data.db.AchievementEntity
import com.example.data.db.BeastSeedData
import com.example.data.db.FitnessGoalsEntity
import com.example.data.db.GymAttendanceEntity
import com.example.data.db.UserProfileEntity
import com.example.data.db.WorkoutSessionEntity
import com.example.ui.character.AchievementUnlockCoordinator
import com.example.ui.character.AscensionHapticsGate
import com.example.ui.character.CharacterEvolutionAssetManifest
import com.example.ui.character.RankUpEventCoordinator
import com.example.ui.character.TrophyHallCatalog
import com.example.ui.character.TrophyHallSortOption
import com.example.ui.screens.TrainPresenters
import com.example.ui.theme.AscensionGraphicsQuality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 5 Stage D — Targeted JVM Regression Tests:
 * - Workout elapsed timer pause/resume/background consistency (single source of truth)
 * - Trophy Hall differentiation sigils & presentation-only sorting (no fabricated progress)
 * - Resource ID resolution after drawable-nodpi migration
 * - Progression coordinator & haptic gate regression checks
 */
class AscensionPhase5StageDUnitTest {

    @Test
    fun workoutTimer_matchesActiveAndPausedSemanticsAcrossResumeAndBackground() {
        val startMs = 1_700_000_000_000L
        val activeSession = WorkoutSessionEntity(
            id = 42L,
            localDate = "2026-12-06",
            templateId = "tpl_upper",
            templateTitle = "Upper Body Strength",
            mode = "BEAST",
            startedAtMs = startMs,
            pausedAtMs = null,
            totalPausedMs = 0L,
            isCompleted = false
        )

        // 55 minutes elapsed while active/backgrounded -> wall-clock elapsed = 3300s
        val after55m = startMs + 55L * 60_000L
        assertEquals(3300L, TrainPresenters.computeLiveElapsedSeconds(activeSession, after55m))

        // Explicitly paused at minute 55 -> stays frozen at 3300s even 20 minutes later
        val pausedSession = activeSession.copy(pausedAtMs = after55m)
        val after20mPaused = after55m + 20L * 60_000L
        assertEquals(3300L, TrainPresenters.computeLiveElapsedSeconds(pausedSession, after20mPaused))

        // Resumed after 20 minutes paused (totalPausedMs = 20m, pausedAtMs = null), then 5 more active minutes
        val resumedSession = pausedSession.copy(
            pausedAtMs = null,
            totalPausedMs = 20L * 60_000L
        )
        val after5mMoreActive = after20mPaused + 5L * 60_000L
        assertEquals(3600L, TrainPresenters.computeLiveElapsedSeconds(resumedSession, after5mMoreActive))
    }

    @Test
    fun trophyHallCatalog_providesMeaningfulIconsAndUniqueMilestoneSigilsAcrossAll33Achievements() {
        val seeded = BeastSeedData.defaultAchievements()
        assertEquals(33, seeded.size)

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
        val items = TrophyHallCatalog.buildHallItems(
            baseEvaluated = base,
            gymAttendance = emptyList(),
            equipmentProfiles = emptyList(),
            workoutSets = emptyList(),
            prs = emptyList()
        )

        assertEquals(33, items.size)
        // Every seeded achievement has a concise, real-definition milestone sigil
        items.forEach { item ->
            assertTrue(
                "Missing milestone sigil for ${item.progress.entity.key}",
                item.milestoneSigil.isNotBlank()
            )
        }

        // Tiered workout milestones sharing FitnessCenter must have distinct sigils
        val workoutTiers = listOf("ach_10_workouts", "ach_25_workouts", "ach_50_workouts")
            .map { key -> items.first { it.progress.entity.key == key }.milestoneSigil }
        assertEquals(3, workoutTiers.distinct().size)

        // Tiered gym visit milestones sharing Storefront must have distinct sigils
        val gymTiers = listOf("ach_first_gym_visit", "ach_gym_10", "ach_gym_25", "ach_gym_50")
            .map { key -> items.first { it.progress.entity.key == key }.milestoneSigil }
        assertEquals(4, gymTiers.distinct().size)
    }

    @Test
    fun trophyHallSorting_usesOnlyRealProgressWithoutFabricatingValues() {
        val seeded = BeastSeedData.defaultAchievements().map { ach ->
            when (ach.key) {
                "ach_first_workout" -> ach.copy(isUnlocked = true, unlockedDate = "2026-12-01")
                else -> ach
            }
        }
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
        // 8 gym visits -> ach_gym_10 is 80% complete (closest locked achievement!)
        val attendance = (1..8).map { d ->
            GymAttendanceEntity(
                localDate = "2026-12-${d.toString().padStart(2, '0')}",
                checkInTime = "07:00",
                gymLocation = "Cult Koramangala"
            )
        }
        val items = TrophyHallCatalog.buildHallItems(
            baseEvaluated = base,
            gymAttendance = attendance,
            equipmentProfiles = emptyList(),
            workoutSets = emptyList(),
            prs = emptyList()
        )

        // Unmeasurable/zero-progress boolean achievements must remain strictly 0f (no fabricated values)
        val comeback = items.first { it.progress.entity.key == "ach_comeback" }
        assertEquals(0f, comeback.progress.progressFraction, 0.0001f)

        // DEFAULT preserves original catalog order
        val defaultSorted = TrophyHallCatalog.sortItems(items, TrophyHallSortOption.DEFAULT)
        assertEquals(seeded.map { it.key }, defaultSorted.map { it.progress.entity.key })

        // EARNED_FIRST places unlocked trophy first
        val earnedFirst = TrophyHallCatalog.sortItems(items, TrophyHallSortOption.EARNED_FIRST)
        assertEquals("ach_first_workout", earnedFirst.first().progress.entity.key)

        // CLOSEST places locked item with genuine highest fraction (ach_first_gym_visit 100% ready or ach_gym_10 80%) ahead of 0% & already earned
        val closest = TrophyHallCatalog.sortItems(items, TrophyHallSortOption.CLOSEST)
        assertFalse(closest.first().progress.entity.isUnlocked)
        assertTrue(closest.first().progress.progressFraction >= 0.8f)
        assertTrue(closest.last().progress.entity.isUnlocked)

        // RARITY places Legendary achievements first
        val byRarity = TrophyHallCatalog.sortItems(items, TrophyHallSortOption.RARITY)
        assertEquals("Legendary", byRarity.first().progress.entity.rarity)
    }

    @Test
    fun drawableNodpiMigration_preservesAll10CharacterAnd5TrophyResourceIds() {
        val charAssets = CharacterEvolutionAssetManifest.stageSpecs
        assertEquals(10, charAssets.size)
        val charResIds = charAssets.mapNotNull { it.dedicatedDrawableRes }
        assertEquals(10, charResIds.size)
        assertTrue(charResIds.all { it != 0 })
        assertEquals(10, charResIds.distinct().size)
        assertTrue(charAssets.all { it.assetPath?.startsWith("app/src/main/res/drawable-nodpi/") == true })

        val trophyAssets = TrophyHallCatalog.medallionAssets
        assertEquals(5, trophyAssets.size)
        val trophyResIds = trophyAssets.map { it.drawableRes }
        assertTrue(trophyResIds.all { it != 0 })
        assertEquals(5, trophyResIds.distinct().size)

        // Zero collision between character portraits and trophy medallions
        assertTrue((charResIds.toSet() intersect trophyResIds.toSet()).isEmpty())
    }

    @Test
    fun coordinatorsAndHaptics_enforceDeduplicationColdStartAndPreviewIsolation() {
        // 1. RankUpEventCoordinator cold-start & custom threshold authority
        val rankCoord = RankUpEventCoordinator()
        val customCsv = "0,100,300,600,1000,2000,4000,7000,12000,25000"
        assertNull(rankCoord.evaluate(totalXp = 350, customThresholdsCsv = customCsv, gamificationEnabled = true))
        val jump = rankCoord.evaluate(totalXp = 1050, customThresholdsCsv = customCsv, gamificationEnabled = true)
        assertNotNull(jump)
        assertEquals("Titan", jump!!.newRank.name)
        assertTrue(jump.isMultiRankJump)
        assertFalse(jump.isPreviewOnly)
        // Re-evaluating identical XP never replays
        assertNull(rankCoord.evaluate(totalXp = 1050, customThresholdsCsv = customCsv, gamificationEnabled = true))

        // 2. AchievementUnlockCoordinator cold-start & FIFO rarity queue
        val achCoord = AchievementUnlockCoordinator()
        val baseList = listOf(
            AchievementEntity("a1", "One", "Desc", 50, isUnlocked = true, unlockedDate = "2026-12-01", rarity = "Common"),
            AchievementEntity("a2", "Two", "Desc", 150, isUnlocked = false, rarity = "Common"),
            AchievementEntity("a3", "Three", "Desc", 500, isUnlocked = false, rarity = "Epic")
        )
        assertNull(achCoord.evaluate(baseList, gamificationEnabled = true))
        val unlockedBoth = baseList.map { it.copy(isUnlocked = true, unlockedDate = "2026-12-06") }
        val firstQueued = achCoord.evaluate(unlockedBoth, gamificationEnabled = true)
        assertNotNull(firstQueued)
        assertEquals("a3", firstQueued!!.achievementKey) // Higher prestige Epic served first
        val secondQueued = achCoord.markConsumed(firstQueued.eventId)
        assertNotNull(secondQueued)
        assertEquals("a2", secondQueued!!.achievementKey)
        assertNull(achCoord.markConsumed(secondQueued.eventId))

        // 3. Haptics gate respects preview, Reduced Motion, Performance Mode, and event dedup
        val gate = AscensionHapticsGate()
        assertFalse(
            gate.shouldTrigger(
                eventId = "preview_evt",
                kind = AscensionHapticsGate.MilestoneKind.RANK_ADVANCEMENT,
                hapticsEnabled = true,
                reducedMotion = false,
                graphicsQuality = AscensionGraphicsQuality.BALANCED,
                isPreview = true
            )
        )
        assertFalse(
            gate.shouldTrigger(
                eventId = "perf_evt",
                kind = AscensionHapticsGate.MilestoneKind.SIGNIFICANT_ACHIEVEMENT,
                hapticsEnabled = true,
                reducedMotion = false,
                graphicsQuality = AscensionGraphicsQuality.PERFORMANCE,
                isPreview = false
            )
        )
        assertTrue(
            gate.shouldTrigger(
                eventId = "real_evt",
                kind = AscensionHapticsGate.MilestoneKind.RANK_ADVANCEMENT,
                hapticsEnabled = true,
                reducedMotion = false,
                graphicsQuality = AscensionGraphicsQuality.BALANCED,
                isPreview = false
            )
        )
        assertFalse(
            gate.shouldTrigger(
                eventId = "real_evt",
                kind = AscensionHapticsGate.MilestoneKind.RANK_ADVANCEMENT,
                hapticsEnabled = true,
                reducedMotion = false,
                graphicsQuality = AscensionGraphicsQuality.BALANCED,
                isPreview = false
            )
        )
        assertNotEquals(firstQueued.eventId, secondQueued.eventId)
    }
}
