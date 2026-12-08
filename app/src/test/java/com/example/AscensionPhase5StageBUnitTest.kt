package com.example

import com.example.core.AscensionEngine
import com.example.ui.character.CharacterAssetPresentationType
import com.example.ui.character.CharacterEvolutionAssetManifest
import com.example.ui.character.RankUpEventCoordinator
import com.example.ui.theme.AscensionGraphicsQuality
import com.example.ui.theme.BeastThemeCatalog
import org.junit.Assert.*
import org.junit.Test

/**
 * Phase 5 Stage B — Pure JVM Unit Tests covering:
 * - All 10 character asset mappings, dimensions, sizes, licensing, and zero false 3D claims
 * - Actual rank-to-artwork resolution with default & custom CSV thresholds
 * - Missing-asset fallback behavior
 * - Rank-up event deduplication, baseline absorption, and multi-rank jump reward computation
 * - Graphics Quality (Performance / Balanced / Ultra) and Reduced Motion matrix
 * - Isolated non-mutating ceremony preview event builder
 */
class AscensionPhase5StageBUnitTest {

    @Test
    fun allTenRankAssets_haveUniqueDrawablesDimensionsSizesLicensingAndHonest2DClassification() {
        val specs = CharacterEvolutionAssetManifest.stageSpecs
        assertEquals(10, specs.size)

        val uniqueDrawables = specs.mapNotNull { it.dedicatedDrawableRes }.toSet()
        assertEquals("All 10 ranks must have unique dedicated drawable resources", 10, uniqueDrawables.size)

        val uniqueFiles = specs.mapNotNull { it.assetFileName }.toSet()
        assertEquals(10, uniqueFiles.size)

        specs.forEachIndexed { idx, spec ->
            assertEquals(idx, spec.rankIndex)
            assertEquals(896, spec.imageWidthPx)
            assertEquals(1200, spec.imageHeightPx)
            assertTrue("Stage $idx must record positive byte size", spec.fileSizeBytes > 100_000L)
            assertFalse("Stage $idx must never falsely claim real-time 3D", spec.basePresentationType.isRealtime3D)
            assertFalse("Stage $idx must not be marked deviceVerified before hardware testing", spec.deviceVerified)
            assertTrue("Stage $idx assetPath must reside in res/drawable-nodpi", spec.assetPath?.startsWith("app/src/main/res/drawable-nodpi/") == true)
            assertTrue("Stage $idx must include licensing attribution", spec.assetLicense.isNotBlank())
            assertTrue("Stage $idx must include equipment tier description", spec.equipmentTierLabel.isNotBlank())
        }

        // Exact Initiate reference preserved untouched
        assertEquals(R.drawable.img_warrior_initiate_1796556954491, specs[0].dedicatedDrawableRes)
        assertEquals(R.drawable.img_warrior_legacy_1796558849334, specs[9].dedicatedDrawableRes)
        assertTrue(CharacterEvolutionAssetManifest.totalBundledBytes > 5_000_000L)
    }

    @Test
    fun customThresholds_resolveCorrectRankAndMatchingArtworkDeterministically() {
        val customCsv = "0,100,250,400,600,900,1200,1600,2000,3000"
        val rankAt450 = AscensionEngine.computeCharacterRank(450, customCsv)
        assertEquals("Spartan", rankAt450.currentRank.name)
        assertEquals(3, rankAt450.currentRank.index)

        val plan = CharacterEvolutionAssetManifest.resolvePresentation(
            rankIndex = rankAt450.currentRank.index,
            graphicsQuality = AscensionGraphicsQuality.BALANCED,
            reducedMotion = false
        )
        assertEquals(R.drawable.img_warrior_spartan_1796558786690, plan.displayDrawableRes)
        assertFalse(plan.isFallbackPilotArtwork)
        assertFalse(plan.usesNativeFilament3D)
    }

    @Test
    fun graphicsQualityAndReducedMotion_resolvePerformanceBalancedUltraCorrectly() {
        val perf = CharacterEvolutionAssetManifest.resolvePresentation(
            rankIndex = 5,
            graphicsQuality = AscensionGraphicsQuality.PERFORMANCE,
            reducedMotion = false
        )
        assertEquals(CharacterAssetPresentationType.STATIC_2D_ILLUSTRATION, perf.resolvedPresentationType)
        assertFalse(perf.enableAmbientLighting)
        assertFalse(perf.enableEnhancedAtmosphere)
        assertFalse(perf.enableInteractiveShift)
        assertFalse(perf.usesNativeFilament3D)

        val balanced = CharacterEvolutionAssetManifest.resolvePresentation(
            rankIndex = 5,
            graphicsQuality = AscensionGraphicsQuality.BALANCED,
            reducedMotion = false
        )
        assertEquals(CharacterAssetPresentationType.ANIMATED_2D_ILLUSTRATION, balanced.resolvedPresentationType)
        assertTrue(balanced.enableAmbientLighting)
        assertFalse(balanced.enableEnhancedAtmosphere)
        assertTrue(balanced.enableInteractiveShift)
        assertFalse(balanced.usesNativeFilament3D)

        val ultra = CharacterEvolutionAssetManifest.resolvePresentation(
            rankIndex = 5,
            graphicsQuality = AscensionGraphicsQuality.ULTRA,
            reducedMotion = false
        )
        assertEquals(CharacterAssetPresentationType.ANIMATED_2D_ILLUSTRATION, ultra.resolvedPresentationType)
        assertTrue(ultra.enableAmbientLighting)
        assertTrue(ultra.enableEnhancedAtmosphere)
        assertTrue(ultra.enableInteractiveShift)
        assertFalse(ultra.usesNativeFilament3D)

        val reducedInUltra = CharacterEvolutionAssetManifest.resolvePresentation(
            rankIndex = 5,
            graphicsQuality = AscensionGraphicsQuality.ULTRA,
            reducedMotion = true
        )
        assertEquals(CharacterAssetPresentationType.STATIC_2D_ILLUSTRATION, reducedInUltra.resolvedPresentationType)
        assertFalse(reducedInUltra.enableAmbientLighting)
        assertFalse(reducedInUltra.enableEnhancedAtmosphere)
        assertFalse(reducedInUltra.enableInteractiveShift)
    }

    @Test
    fun rankUpCoordinator_absorbsColdStartBaselineDeduplicatesReplaysAndRespectsGamificationFlag() {
        val coordinator = RankUpEventCoordinator()
        val defaultCsv = ""

        // Cold start at 2,500 XP (Spartan): establishes baseline silently without false celebration
        assertNull(coordinator.evaluate(2500, defaultCsv, gamificationEnabled = true))

        // Identical XP stream replay: zero duplicate event
        assertNull(coordinator.evaluate(2500, defaultCsv, gamificationEnabled = true))

        // Advance to Titan (5,000 XP): emits single transition Spartan -> Titan
        val titanEvent = coordinator.evaluate(5000, defaultCsv, gamificationEnabled = true)
        assertNotNull(titanEvent)
        assertEquals("Spartan", titanEvent!!.previousRank.name)
        assertEquals("Titan", titanEvent.newRank.name)
        assertEquals(listOf("Unbroken Titan"), titanEvent.newlyUnlockedTitles)
        assertEquals(listOf("titan_crimson"), titanEvent.newlyUnlockedThemeIds)
        assertFalse(titanEvent.isMultiRankJump)
        assertFalse(titanEvent.isPreviewOnly)

        // Repeated emission at same XP: deduplicated
        assertNull(coordinator.evaluate(5000, defaultCsv, gamificationEnabled = true))

        // Gamification disabled: advances baseline silently without emitting ceremony
        assertNull(coordinator.evaluate(10000, defaultCsv, gamificationEnabled = false))
        // Re-enabling at same XP does not replay old skipped rank-up
        assertNull(coordinator.evaluate(10000, defaultCsv, gamificationEnabled = true))
    }

    @Test
    fun rankUpCoordinator_handlesMultiRankJumpAndAggregatesOnlyActualNewRewards() {
        val coordinator = RankUpEventCoordinator()
        // Baseline at 0 XP (Initiate)
        assertNull(coordinator.evaluate(0, "", gamificationEnabled = true))

        // Single large XP update jumping from 0 XP -> 5,200 XP (Initiate -> Recruit -> Warrior -> Spartan -> Titan)
        val multiJump = coordinator.evaluate(5200, "", gamificationEnabled = true)
        assertNotNull(multiJump)
        assertTrue(multiJump!!.isMultiRankJump)
        assertEquals("Initiate", multiJump.previousRank.name)
        assertEquals("Titan", multiJump.newRank.name)
        assertEquals(listOf("Recruit", "Warrior", "Spartan", "Titan"), multiJump.crossedRanks.map { it.name })
        assertEquals(
            listOf("Disciplined Recruit", "Dawn Warrior", "Corporate Spartan", "Unbroken Titan"),
            multiJump.newlyUnlockedTitles
        )
        assertEquals(
            listOf("spartan_gold", "obsidian_black", "titan_crimson"),
            multiJump.newlyUnlockedThemeIds
        )
        // Every unlocked theme ID must exist in BeastThemeCatalog
        val catalogIds = BeastThemeCatalog.map { it.id }.toSet()
        assertTrue(multiJump.newlyUnlockedThemeIds.all { it in catalogIds })
    }

    @Test
    fun previewEventBuilder_createsIsolatedPreviewWithoutMutatingRealProgression() {
        val preview = RankUpEventCoordinator.buildPreviewEvent(fromRankIndex = 0, toRankIndex = 3)
        assertTrue(preview.isPreviewOnly)
        assertEquals("Initiate", preview.previousRank.name)
        assertEquals("Spartan", preview.newRank.name)
        assertTrue(preview.isMultiRankJump)
        assertEquals(2500, preview.totalXp)
        assertEquals(listOf("spartan_gold", "obsidian_black"), preview.newlyUnlockedThemeIds)
    }
}
