package com.example

import com.example.core.AscensionEngine
import com.example.data.db.FitnessGoalsEntity
import com.example.data.db.UserProfileEntity
import com.example.ui.character.CharacterAssetPresentationType
import com.example.ui.character.CharacterEvolutionAssetManifest
import com.example.ui.theme.AscensionGraphicsQuality
import com.example.ui.theme.BeastThemeCatalog
import org.junit.Assert.*
import org.junit.Test

/**
 * Phase 5 Stage A — Pure JVM Unit Tests for Character Evolution Asset Manifest,
 * Rank Threshold Preservation, Boundary Accuracy, Graphics/Reduced-Motion Fallback,
 * Theme Compatibility, and Real-Data Baseline Attributes.
 */
class AscensionPhase5StageAUnitTest {

    @Test
    fun rankThresholdsAndNames_matchPreservedSourceOfTruthAtEveryBoundary() {
        val expectedRanks = listOf(
            "Initiate" to 0,
            "Recruit" to 500,
            "Warrior" to 1500,
            "Spartan" to 2500,
            "Titan" to 5000,
            "Olympian" to 10000,
            "Ascendant" to 20000,
            "Demigod" to 35000,
            "Greek God" to 50000,
            "Living Legacy" to 100000
        )
        assertEquals(10, AscensionEngine.defaultRankSpecs.size)
        expectedRanks.forEachIndexed { idx, (name, xp) ->
            val spec = AscensionEngine.defaultRankSpecs[idx]
            assertEquals(idx, spec.index)
            assertEquals(idx + 1, spec.level)
            assertEquals(name, spec.name)
            assertEquals(xp, spec.defaultXp)
        }

        // Exact boundary checks (below and at every threshold)
        assertEquals("Initiate", AscensionEngine.computeCharacterRank(0).currentRank.name)
        assertEquals("Initiate", AscensionEngine.computeCharacterRank(499).currentRank.name)
        assertEquals(1, AscensionEngine.computeCharacterRank(499).xpNeededForNext)
        assertEquals("Recruit", AscensionEngine.computeCharacterRank(500).currentRank.name)
        assertEquals("Recruit", AscensionEngine.computeCharacterRank(1499).currentRank.name)
        assertEquals("Warrior", AscensionEngine.computeCharacterRank(1500).currentRank.name)
        assertEquals("Spartan", AscensionEngine.computeCharacterRank(2500).currentRank.name)
        assertEquals("Titan", AscensionEngine.computeCharacterRank(5000).currentRank.name)
        assertEquals("Olympian", AscensionEngine.computeCharacterRank(10000).currentRank.name)
        assertEquals("Ascendant", AscensionEngine.computeCharacterRank(20000).currentRank.name)
        assertEquals("Demigod", AscensionEngine.computeCharacterRank(35000).currentRank.name)
        assertEquals("Greek God", AscensionEngine.computeCharacterRank(50000).currentRank.name)
        assertEquals("Greek God", AscensionEngine.computeCharacterRank(99999).currentRank.name)
        val maxState = AscensionEngine.computeCharacterRank(100000)
        assertEquals("Living Legacy", maxState.currentRank.name)
        assertNull(maxState.nextRank)
        assertEquals(0, maxState.xpNeededForNext)
        assertEquals(1f, maxState.progressFraction, 0.0001f)
    }

    @Test
    fun stageAManifest_containsOnlyInitiatePilotAndNeverFalselyClaimsRealtime3D() {
        assertEquals(10, CharacterEvolutionAssetManifest.stageSpecs.size)

        val initiate = CharacterEvolutionAssetManifest.specForRankIndex(0)
        assertEquals("STAGE_01_INITIATE", initiate.stageCode)
        assertNotNull(initiate.dedicatedDrawableRes)
        assertEquals(R.drawable.img_warrior_initiate_1796556954491, initiate.dedicatedDrawableRes)
        assertFalse(initiate.basePresentationType.isRealtime3D)
        assertFalse(initiate.deviceVerified)

        // Stage B expands all 10 ranks to dedicated reference-conditioned 2D illustrations (never fake 3D)
        for (idx in 1..9) {
            val stage = CharacterEvolutionAssetManifest.specForRankIndex(idx)
            assertNotNull("Stage $idx must register its dedicated Stage B 2D artwork", stage.dedicatedDrawableRes)
            assertEquals(CharacterAssetPresentationType.ANIMATED_2D_ILLUSTRATION, stage.basePresentationType)
            assertFalse(stage.basePresentationType.isRealtime3D)
            assertFalse(stage.deviceVerified)
        }
    }

    @Test
    fun characterPresentationResolver_honorsPerformanceModeReducedMotionAndFallbackDisclosures() {
        // Balanced + full motion -> Animated 2D pilot, zero native Filament 3D
        val balanced = CharacterEvolutionAssetManifest.resolvePresentation(
            rankIndex = 0,
            graphicsQuality = AscensionGraphicsQuality.BALANCED,
            reducedMotion = false
        )
        assertEquals(CharacterAssetPresentationType.ANIMATED_2D_ILLUSTRATION, balanced.resolvedPresentationType)
        assertTrue(balanced.enableAmbientLighting)
        assertTrue(balanced.enableInteractiveShift)
        assertFalse(balanced.usesNativeFilament3D)
        assertFalse(balanced.isFallbackPilotArtwork)

        // Performance Mode -> Static 2D, zero ambient motion, zero native Filament 3D
        val perf = CharacterEvolutionAssetManifest.resolvePresentation(
            rankIndex = 0,
            graphicsQuality = AscensionGraphicsQuality.PERFORMANCE,
            reducedMotion = false
        )
        assertEquals(CharacterAssetPresentationType.STATIC_2D_ILLUSTRATION, perf.resolvedPresentationType)
        assertFalse(perf.enableAmbientLighting)
        assertFalse(perf.enableInteractiveShift)
        assertFalse(perf.usesNativeFilament3D)
        assertTrue(perf.disclosureBadgeText.contains("PERFORMANCE"))

        // Reduced Motion even in Ultra -> Static 2D, zero ambient motion
        val reduced = CharacterEvolutionAssetManifest.resolvePresentation(
            rankIndex = 0,
            graphicsQuality = AscensionGraphicsQuality.ULTRA,
            reducedMotion = true
        )
        assertEquals(CharacterAssetPresentationType.STATIC_2D_ILLUSTRATION, reduced.resolvedPresentationType)
        assertFalse(reduced.enableAmbientLighting)
        assertFalse(reduced.enableInteractiveShift)
        assertFalse(reduced.usesNativeFilament3D)

        // Higher stage (Spartan) resolves dedicated Stage B 2D artwork without initializing native Filament 3D
        val spartanPreview = CharacterEvolutionAssetManifest.resolvePresentation(
            rankIndex = 3,
            graphicsQuality = AscensionGraphicsQuality.BALANCED,
            reducedMotion = false
        )
        assertEquals(CharacterAssetPresentationType.ANIMATED_2D_ILLUSTRATION, spartanPreview.resolvedPresentationType)
        assertFalse(spartanPreview.isFallbackPilotArtwork)
        assertEquals(R.drawable.img_warrior_spartan_1796558786690, spartanPreview.displayDrawableRes)
        assertTrue(spartanPreview.disclosureBadgeText.contains("2D ART"))
        assertFalse(spartanPreview.usesNativeFilament3D)

        // Missing-asset spec safely falls back to Initiate reference illustration
        val missingAssetFallback = CharacterEvolutionAssetManifest.resolvePresentationForSpec(
            spec = CharacterEvolutionAssetManifest.specForRankIndex(3).copy(dedicatedDrawableRes = null),
            graphicsQuality = AscensionGraphicsQuality.BALANCED,
            reducedMotion = false
        )
        assertEquals(CharacterAssetPresentationType.CONCEPT_PLACEHOLDER, missingAssetFallback.resolvedPresentationType)
        assertTrue(missingAssetFallback.isFallbackPilotArtwork)
        assertEquals(R.drawable.img_warrior_initiate_1796556954491, missingAssetFallback.displayDrawableRes)
        assertTrue(missingAssetFallback.disclosureBadgeText.contains("ART PENDING"))
        assertFalse(missingAssetFallback.usesNativeFilament3D)
    }

    @Test
    fun unlockableThemes_preserveAllSevenIdsAndRealUnlockGating() {
        val expectedThemeIds = listOf(
            "beast_lime",
            "spartan_gold",
            "obsidian_black",
            "titan_crimson",
            "olympian_blue",
            "emerald_ascension",
            "greek_marble"
        )
        assertEquals(expectedThemeIds, BeastThemeCatalog.map { it.id })

        // Initiate (0 XP) unlocks only default theme + Iron Initiate title
        val initiate = AscensionEngine.computeCharacterRank(0)
        assertEquals(setOf("beast_lime"), initiate.unlockedThemeIds)
        assertEquals(listOf("Iron Initiate"), initiate.unlockedTitles)

        // Living Legacy (100,000 XP) unlocks all 7 themes and all 10 titles
        val legacy = AscensionEngine.computeCharacterRank(100_000)
        assertEquals(expectedThemeIds.toSet(), legacy.unlockedThemeIds)
        assertEquals(10, legacy.unlockedTitles.size)
    }

    @Test
    fun characterAttributes_remainHonestZeroBaselineWhenNoLogsExist() {
        val attrs = AscensionEngine.computeCharacterAttributes(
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
            goals = FitnessGoalsEntity(),
            profile = UserProfileEntity(monthlyFitnessBudgetInr = 0.0),
            todayIso = "2026-12-06"
        )
        assertEquals(6, attrs.size)
        attrs.forEach { attr ->
            assertEquals("Attribute ${attr.key} must not fabricate a score with empty logs", 0, attr.score)
        }
    }
}
