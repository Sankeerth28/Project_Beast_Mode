package com.example

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import com.example.core.AscensionEngine
import com.example.data.db.WorkoutSessionEntity
import com.example.ui.character.AscensionRankUpCeremony
import com.example.ui.character.CharacterEvolutionAssetManifest
import com.example.ui.character.CharacterHeroStage
import com.example.ui.character.CharacterInspectionDialog
import com.example.ui.character.RankUpEventCoordinator
import com.example.ui.screens.ActiveWorkoutPriorityBanner
import com.example.ui.screens.CinematicCharacterHero
import com.example.ui.theme.AscensionGraphicsQuality
import com.example.ui.theme.BeastModeTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Phase 5 Stage B — Robolectric & Compose UI Verification Tests covering:
 * - All 10 bundled character drawable resources resolving cleanly via Android Resources
 * - Home Dashboard Hero active-rank synchronization & Active Workout Resume priority
 * - Cinematic Rank-Up Ceremony immediate Skip, Multi-Rank display, Reduced Motion, & Performance Mode
 * - Character Inspection accessible zoom controls & compact expandable Artwork Details panel
 * - Responsive wrapping at 320dp narrow viewport (Living Legacy long title & equipment tier)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AscensionPhase5StageBUiRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun allTenBundledCharacterDrawables_existAndLoadInAndroidResources() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals(10, CharacterEvolutionAssetManifest.stageSpecs.size)
        CharacterEvolutionAssetManifest.stageSpecs.forEach { spec ->
            val resId = spec.dedicatedDrawableRes
            assertNotNull("Missing drawable resId for ${spec.stageCode}", resId)
            val drawable = ContextCompat.getDrawable(context, resId!!)
            assertNotNull("Drawable resource failed to resolve for ${spec.stageCode}", drawable)
        }
    }

    @Test
    fun homeCharacterHero_synchronizesWithActiveRankAndPreservesWorkoutResumePriority() {
        var currentXp by mutableIntStateOf(0)
        val activeDraft = WorkoutSessionEntity(
            id = 42L,
            localDate = "2026-12-06",
            templateId = "upper_push",
            templateTitle = "Upper Push Hypertrophy",
            mode = "BEAST",
            startedAtMs = System.currentTimeMillis() - 120_000L,
            isCompleted = false
        )

        composeRule.setContent {
            BeastModeTheme(darkTheme = true, reducedMotion = true, graphicsQuality = AscensionGraphicsQuality.PERFORMANCE) {
                val rankState = AscensionEngine.computeCharacterRank(currentXp)
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    ActiveWorkoutPriorityBanner(activeDraft = activeDraft, onResume = {})
                    CinematicCharacterHero(
                        rankState = rankState,
                        equippedTitle = rankState.currentRank.unlockedTitle,
                        phaseLabel = "Phase 1: Foundation",
                        transformationDay = 14,
                        motivationLine = "Hold the standard.",
                        gamificationEnabled = true,
                        onOpenEvolution = {}
                    )
                }
            }
        }

        // Active workout resume banner stays present above hero
        composeRule.onNodeWithTag("home_active_workout_priority_banner").assertExists()
        composeRule.onNodeWithTag("home_resume_workout_btn").assertExists()
        composeRule.onNodeWithTag("home_hero_evolve_btn").assertExists()

        // Rank 1 (0 XP) -> Initiate artwork
        composeRule.onNodeWithTag(
            "home_hero_artwork_res_${R.drawable.img_warrior_initiate_1796556954491}",
            useUnmergedTree = true
        ).assertExists()

        // Advance active XP to 2,500 XP -> Spartan artwork updates automatically
        composeRule.runOnIdle { currentXp = 2500 }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(
            "home_hero_artwork_res_${R.drawable.img_warrior_spartan_1796558786690}",
            useUnmergedTree = true
        ).assertExists()

        // Advance active XP to 100,000 XP -> Living Legacy artwork updates automatically
        composeRule.runOnIdle { currentXp = 100_000 }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(
            "home_hero_artwork_res_${R.drawable.img_warrior_legacy_1796558849334}",
            useUnmergedTree = true
        ).assertExists()
    }

    @Test
    fun rankUpCeremony_supportsImmediateSkipMultiRankRewardsAndContinueAction() {
        val multiEvent = RankUpEventCoordinator.buildPreviewEvent(fromRankIndex = 0, toRankIndex = 3)
        var continued = false

        composeRule.setContent {
            BeastModeTheme(darkTheme = true, reducedMotion = false, graphicsQuality = AscensionGraphicsQuality.BALANCED) {
                AscensionRankUpCeremony(
                    event = multiEvent,
                    onInspectEvolution = {},
                    onContinue = { continued = true }
                )
            }
        }

        composeRule.onNodeWithTag("ascension_rankup_ceremony").assertExists()
        composeRule.onNodeWithTag("rankup_new_rank_name").assertTextEquals("SPARTAN")
        composeRule.onNodeWithTag("rankup_xp_summary").assertTextContains("+3 RANKS ASCENDED", substring = true)

        // Skip immediately reveals rewards panel without mandatory wait
        composeRule.onNodeWithTag("rankup_skip_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("rankup_rewards_panel").assertExists()
        composeRule.onNodeWithTag("rankup_continue_btn").performScrollTo().performClick()
        assertTrue(continued)
    }

    @Test
    fun rankUpCeremony_inReducedMotionAndPerformanceMode_showsImmediateConfirmationWithoutSkipGate() {
        val realEvent = RankUpEventCoordinator.buildTransitionEvent(
            eventId = "test_real_0_to_2",
            previousRankIndex = 0,
            newRankIndex = 2,
            totalXp = 1500,
            isPreviewOnly = false
        )

        composeRule.setContent {
            BeastModeTheme(darkTheme = true, reducedMotion = true, graphicsQuality = AscensionGraphicsQuality.PERFORMANCE) {
                AscensionRankUpCeremony(
                    event = realEvent,
                    onInspectEvolution = {},
                    onContinue = {}
                )
            }
        }

        composeRule.waitForIdle()
        // Directly in completed state: Skip button unnecessary and rewards + inspect/continue immediately visible
        composeRule.onNodeWithTag("rankup_skip_btn").assertDoesNotExist()
        composeRule.onNodeWithTag("rankup_rewards_panel").assertExists()
        composeRule.onNodeWithTag("rankup_continue_btn").assertExists()
        composeRule.onNodeWithTag("rankup_inspect_btn").assertExists()
    }

    @Test
    fun characterInspection_providesAccessibleZoomControlsAndExpandableDetailsWithoutFake360Rotation() {
        val spartanSpec = AscensionEngine.defaultRankSpecs[3]
        val plan = CharacterEvolutionAssetManifest.resolvePresentation(
            rankIndex = 3,
            graphicsQuality = AscensionGraphicsQuality.BALANCED,
            reducedMotion = false
        )

        composeRule.setContent {
            BeastModeTheme(darkTheme = true, reducedMotion = false, graphicsQuality = AscensionGraphicsQuality.BALANCED) {
                CharacterInspectionDialog(
                    rankSpec = spartanSpec,
                    renderPlan = plan,
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("character_inspection_dialog").assertExists()
        composeRule.onNodeWithTag("character_inspect_zoom_value").assertTextEquals("1.0x")

        // Accessible Zoom In & Reset View
        composeRule.onNodeWithTag("character_inspect_zoom_in_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("character_inspect_zoom_value").assertTextEquals("1.4x")

        composeRule.onNodeWithTag("character_inspect_reset_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("character_inspect_zoom_value").assertTextEquals("1.0x")

        // Technical info starts collapsed, expands cleanly on tap
        composeRule.onNodeWithTag("character_inspect_info_body").assertDoesNotExist()
        composeRule.onNodeWithTag("character_inspect_info_toggle").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("character_inspect_info_body").assertExists()

        // Must never claim fake 360-degree rotation
        composeRule.onAllNodesWithText("360", substring = true).assertCountEquals(0)
    }

    @Test
    fun narrow320dpViewport_rendersLivingLegacyLockedPreviewWithoutClippingOrCrashing() {
        val rankState = AscensionEngine.computeCharacterRank(0)
        val legacyPlan = CharacterEvolutionAssetManifest.resolvePresentation(
            rankIndex = 9,
            graphicsQuality = AscensionGraphicsQuality.PERFORMANCE,
            reducedMotion = true
        )

        composeRule.setContent {
            BeastModeTheme(darkTheme = true, reducedMotion = true, graphicsQuality = AscensionGraphicsQuality.PERFORMANCE) {
                Column(
                    modifier = Modifier
                        .width(320.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    CharacterHeroStage(
                        playerName = "Spartan",
                        transformationDay = 1,
                        phaseLabel = "Phase 1: Foundation",
                        rankState = rankState,
                        previewRankIndex = 9,
                        equippedTitle = "Iron Initiate",
                        renderPlan = legacyPlan,
                        onInspectCharacter = {},
                        onEditThresholds = {},
                        onClearPreview = {},
                        stageHeight = 420.dp
                    )
                }
            }
        }

        composeRule.onNodeWithTag("character_stage_rank_name").assertTextEquals("LIVING LEGACY")
        composeRule.onNodeWithTag("locked_rank_preview_banner").assertExists()
        composeRule.onNodeWithTag("clear_rank_preview_btn").assertExists()
        composeRule.onNodeWithTag("character_stage_equipment_tier").assertExists()
    }
}
