package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.example.core.AscensionEngine
import com.example.data.db.FitnessGoalsEntity
import com.example.data.db.UserProfileEntity
import com.example.ui.character.CharacterAttributeRadarCanvas
import com.example.ui.character.CharacterEvolutionAssetManifest
import com.example.ui.character.CharacterHeroStage
import com.example.ui.character.CharacterInspectionDialog
import com.example.ui.theme.AscensionGraphicsQuality
import com.example.ui.theme.BeastModeTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Phase 5 Stage A — Compose Robolectric UI Tests for Character Command Centre Hero Stage,
 * Locked Rank Preview Safety, Full-Screen Inspection Dialog, Performance Mode Disclosure,
 * and 320dp Narrow Viewport Resilience.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AscensionPhase5StageAUiRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun characterHeroStage_displaysRealRankXpHonest2DDisclosureAndSupportsInspection() {
        val rankState = AscensionEngine.computeCharacterRank(320)
        val renderPlan = CharacterEvolutionAssetManifest.resolvePresentation(
            rankIndex = rankState.currentRank.index,
            graphicsQuality = AscensionGraphicsQuality.BALANCED,
            reducedMotion = false
        )
        var thresholdEditorOpened = false

        composeRule.setContent {
            BeastModeTheme(
                darkTheme = true,
                reducedMotion = false,
                graphicsQuality = AscensionGraphicsQuality.BALANCED
            ) {
                var showInspect by remember { mutableStateOf(false) }
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    CharacterHeroStage(
                        playerName = "Arjun",
                        transformationDay = 12,
                        phaseLabel = "Phase 1: Foundation",
                        rankState = rankState,
                        previewRankIndex = null,
                        equippedTitle = "Iron Initiate",
                        renderPlan = renderPlan,
                        onInspectCharacter = { showInspect = true },
                        onEditThresholds = { thresholdEditorOpened = true },
                        onClearPreview = {}
                    )
                }
                if (showInspect) {
                    CharacterInspectionDialog(
                        rankSpec = rankState.currentRank,
                        renderPlan = renderPlan,
                        onDismiss = { showInspect = false }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("character_command_hero_stage").assertExists()
        composeRule.onNodeWithTag("character_stage_rank_name").assertTextEquals("INITIATE")
        composeRule.onNodeWithTag("character_total_xp_value").assertTextEquals("320")
        composeRule.onNodeWithTag("character_asset_disclosure_badge")
            .assertTextContains("2D ART", substring = true)
        // Must NEVER falsely claim to be real-time 3D
        composeRule.onAllNodesWithText("REAL-TIME 3D", substring = true).assertCountEquals(0)

        // Open and close full-screen character inspection dialog cleanly
        composeRule.onNodeWithTag("character_inspect_btn").performClick()
        composeRule.onNodeWithTag("character_inspection_dialog").assertExists()
        composeRule.onNodeWithTag("character_inspect_close_btn").performClick()
        composeRule.onNodeWithTag("character_inspection_dialog").assertDoesNotExist()

        // Edit thresholds action remains wired
        composeRule.onNodeWithTag("edit_rank_thresholds_button").performClick()
        assertTrue(thresholdEditorOpened)
    }

    @Test
    fun lockedRankPreview_showsLockedBannerWithoutMutatingActualRankAndClearsCleanly() {
        val rankState = AscensionEngine.computeCharacterRank(320) // Actual rank = Initiate (index 0)

        composeRule.setContent {
            BeastModeTheme(
                darkTheme = true,
                reducedMotion = true,
                graphicsQuality = AscensionGraphicsQuality.PERFORMANCE
            ) {
                var previewRank by remember { mutableStateOf<Int?>(3) } // Previewing Spartan (2,500 XP)
                val activeIndex = previewRank ?: rankState.currentRank.index
                val plan = CharacterEvolutionAssetManifest.resolvePresentation(
                    rankIndex = activeIndex,
                    graphicsQuality = AscensionGraphicsQuality.PERFORMANCE,
                    reducedMotion = true
                )
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    CharacterHeroStage(
                        playerName = "Arjun",
                        transformationDay = 12,
                        phaseLabel = "Phase 1: Foundation",
                        rankState = rankState,
                        previewRankIndex = previewRank,
                        equippedTitle = "Iron Initiate",
                        renderPlan = plan,
                        onInspectCharacter = {},
                        onEditThresholds = {},
                        onClearPreview = { previewRank = null }
                    )
                }
            }
        }

        // Locked preview banner is clearly shown and actual XP remains unchanged (320)
        composeRule.onNodeWithTag("locked_rank_preview_banner").assertExists()
        composeRule.onNodeWithTag("character_stage_rank_name").assertTextEquals("SPARTAN")
        composeRule.onNodeWithTag("character_total_xp_value").assertTextEquals("320")
        composeRule.onNodeWithTag("character_asset_disclosure_badge")
            .assertTextContains("STATIC 2D", substring = true)

        // Returning to active rank clears locked banner and shows Performance static 2D badge
        composeRule.onNodeWithTag("clear_rank_preview_btn").performClick()
        composeRule.onNodeWithTag("locked_rank_preview_banner").assertDoesNotExist()
        composeRule.onNodeWithTag("character_stage_rank_name").assertTextEquals("INITIATE")
        composeRule.onNodeWithTag("character_asset_disclosure_badge")
            .assertTextContains("STATIC 2D", substring = true)
    }

    @Test
    fun characterHeroAndRadar_renderCleanlyAt320dpNarrowViewport() {
        val rankState = AscensionEngine.computeCharacterRank(1500) // Warrior
        val renderPlan = CharacterEvolutionAssetManifest.resolvePresentation(
            rankIndex = 0,
            graphicsQuality = AscensionGraphicsQuality.PERFORMANCE,
            reducedMotion = true
        )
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
            profile = UserProfileEntity(),
            todayIso = "2026-12-06"
        )

        composeRule.setContent {
            BeastModeTheme(
                darkTheme = true,
                reducedMotion = true,
                graphicsQuality = AscensionGraphicsQuality.PERFORMANCE
            ) {
                Column(
                    modifier = Modifier
                        .width(320.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    CharacterHeroStage(
                        playerName = "Spartan",
                        transformationDay = 45,
                        phaseLabel = "Phase 1: Foundation",
                        rankState = rankState,
                        previewRankIndex = null,
                        equippedTitle = "Dawn Warrior",
                        renderPlan = renderPlan,
                        onInspectCharacter = {},
                        onEditThresholds = {},
                        onClearPreview = {},
                        stageHeight = 404.dp
                    )
                    CharacterAttributeRadarCanvas(attributes = attrs)
                }
            }
        }

        composeRule.onNodeWithTag("character_command_hero_stage").assertExists()
        composeRule.onNodeWithTag("character_attribute_radar").assertExists()
        composeRule.onNodeWithTag("character_stage_rank_name").assertTextEquals("WARRIOR")
        composeRule.onNodeWithTag("character_total_xp_value").assertTextEquals("1500")
    }
}
