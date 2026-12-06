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
import com.example.data.db.AchievementEntity
import com.example.ui.character.AchievementUnlockCoordinator
import com.example.ui.character.AscensionAchievementReveal
import com.example.ui.character.CharacterEvolutionAssetManifest
import com.example.ui.character.CharacterHeroStage
import com.example.ui.character.CollectibleTitlesGridSection
import com.example.ui.character.CosmeticEvolutionGalleryCard
import com.example.ui.character.EquippedTitleShowcaseCard
import com.example.ui.character.MiniatureThemePreviewSection
import com.example.ui.screens.DailyQuestRpgSection
import com.example.ui.theme.AscensionGraphicsQuality
import com.example.ui.theme.BeastModeTheme
import com.example.ui.theme.BeastThemeCatalog
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Phase 5 Stage C — Compose Robolectric UI Tests covering:
 * - Stage B visual corrections (Return to Active Rank relocated off face + strict separation
 *   of Previewed Rank Requirements vs Actual Active Rank Progress)
 * - Premium Loadout (Equipped Title Showcase, Collectible Titles grid with locked protection,
 *   all 7 miniature Visual Theme Previews with unlock gating, 10-rank Cosmetic Evolution Gallery)
 * - Non-blocking AscensionAchievementReveal (dismissibility, Reduced Motion, Performance Mode)
 * - Home Daily Quests Stage C polish & 320dp narrow viewport resilience
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AscensionPhase5StageCUiRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun stageBCorrection_lockedRankPreviewSeparatesPreviewRequirementFromActivePlayerProgress() {
        val activeRankState = AscensionEngine.computeCharacterRank(0) // Level 1 Initiate (0 XP)
        val previewRankIndex = 2 // Level 3 Warrior (750 XP, locked)
        val previewPlan = CharacterEvolutionAssetManifest.resolvePresentation(
            rankIndex = previewRankIndex,
            graphicsQuality = AscensionGraphicsQuality.BALANCED,
            reducedMotion = true
        )

        var previewCleared = false

        composeRule.setContent {
            BeastModeTheme(darkTheme = true, reducedMotion = true) {
                CharacterHeroStage(
                    playerName = "Arjun",
                    transformationDay = 1,
                    phaseLabel = "Phase 1: Foundation",
                    rankState = activeRankState,
                    previewRankIndex = previewRankIndex,
                    equippedTitle = "Iron Initiate",
                    renderPlan = previewPlan,
                    onInspectCharacter = {},
                    onEditThresholds = {},
                    onClearPreview = { previewCleared = true }
                )
            }
        }

        // Preview banner & Return to Active Rank button anchored cleanly in lower HUD
        composeRule.onNodeWithTag("locked_rank_preview_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("clear_rank_preview_btn").assertIsDisplayed()
        // Previewed threshold XP separated cleanly from actual active player progress strip
        composeRule.onNodeWithTag("character_preview_threshold_xp").assertIsDisplayed()
        composeRule.onNodeWithTag("character_active_progress_strip").assertIsDisplayed()
        composeRule.onNodeWithTag("character_xp_progress_bar").assertDoesNotExist()

        composeRule.onNodeWithTag("clear_rank_preview_btn").performClick()
        assertTrue("Return to Active Rank must clear preview state", previewCleared)
    }

    @Test
    fun premiumLoadout_enforcesTitleAndThemeUnlockGatingAndRendersSevenThemeMiniPreviews() {
        // Level 2 Recruit (600 XP >= 500 XP threshold): has Initiate + Disciplined Recruit titles unlocked; only beast_lime theme unlocked
        val rankState = AscensionEngine.computeCharacterRank(600)
        var selectedTitle = "Iron Initiate"
        var selectedTheme = "beast_lime"
        var lockedMessage: String? = null
        var previewedCosmeticIdx: Int? = null

        composeRule.setContent {
            BeastModeTheme(darkTheme = true, reducedMotion = true) {
                var equipped by remember { mutableStateOf(selectedTitle) }
                var activeTheme by remember { mutableStateOf(selectedTheme) }
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    EquippedTitleShowcaseCard(
                        equippedTitle = equipped,
                        rankState = rankState
                    )
                    CollectibleTitlesGridSection(
                        rankState = rankState,
                        equippedTitle = equipped,
                        onSelectTitle = {
                            equipped = it
                            selectedTitle = it
                        },
                        onLockedTitleTap = { spec, xp ->
                            lockedMessage = "Locked ${spec.unlockedTitle} ($xp XP)"
                        }
                    )
                    MiniatureThemePreviewSection(
                        rankState = rankState,
                        selectedThemeId = activeTheme,
                        onSelectTheme = { id, _ ->
                            activeTheme = id
                            selectedTheme = id
                        },
                        onLockedThemeTap = { option ->
                            lockedMessage = "Locked ${option.name}"
                        }
                    )
                    CosmeticEvolutionGalleryCard(
                        rankState = rankState,
                        previewRankIndex = previewedCosmeticIdx,
                        onPreviewRank = { previewedCosmeticIdx = it }
                    )
                }
            }
        }

        // Equipped showcase displays current title
        composeRule.onNodeWithTag("equipped_title_showcase").assertIsDisplayed()
        composeRule.onNodeWithTag("equipped_title_value").assertTextEquals("Iron Initiate")

        // Tap earned title ("Disciplined Recruit") -> equips cleanly
        composeRule.onNodeWithTag("equip_title_disciplined_recruit").performScrollTo().performClick()
        assertEquals("Disciplined Recruit", selectedTitle)

        // Tap locked title ("Living Legacy") -> MUST NOT equip, triggers locked notice instead
        composeRule.onNodeWithTag("locked_title_living_legacy").performScrollTo().performClick()
        assertEquals("Disciplined Recruit", selectedTitle)
        assertNotNull(lockedMessage)

        // All 7 miniature theme preview compositions exist (inside clickable theme cards)
        BeastThemeCatalog.forEach { option ->
            composeRule.onNodeWithTag("theme_mini_preview_${option.id}", useUnmergedTree = true).assertExists()
        }

        // Tap locked theme ("spartan_gold" requires Level 3 Warrior) -> MUST NOT switch theme
        composeRule.onNodeWithTag("theme_option_spartan_gold").performScrollTo().performClick()
        assertEquals("beast_lime", selectedTheme)

        // Cosmetic gallery preview fires without unlocking
        composeRule.onNodeWithTag("cosmetic_evolution_gallery").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("cosmetic_gallery_item_0").performClick()
        assertEquals(0, previewedCosmeticIdx)
    }

    @Test
    fun achievementRevealBanner_isNonBlockingDismissibleAndRespectsReducedMotionPerformanceMode() {
        val sample = AchievementEntity(
            key = "ach_50_workouts",
            title = "50 Workouts",
            description = "Complete 50 logged lifting sessions.",
            xpReward = 400,
            rarity = "Rare",
            category = "Training"
        )
        val previewEvent = AchievementUnlockCoordinator.buildPreviewEvent(sample)
        var dismissed = false
        var inspected = false

        composeRule.setContent {
            BeastModeTheme(
                darkTheme = true,
                reducedMotion = true,
                graphicsQuality = AscensionGraphicsQuality.PERFORMANCE
            ) {
                AscensionAchievementReveal(
                    event = if (dismissed) null else previewEvent,
                    onInspectHall = { inspected = true },
                    onDismiss = { dismissed = true }
                )
            }
        }

        composeRule.onNodeWithTag("ascension_achievement_reveal_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("achievement_reveal_dismiss_btn").performClick()
        assertTrue("Dismiss button must dismiss banner immediately", dismissed)
        assertFalse(inspected)
    }

    @Test
    fun homeDailyQuests_rendersCleanlyAtNarrow320dpWithoutFakeClaimButtons() {
        val missions = listOf(
            AscensionEngine.DailyMission(
                key = "m_workout",
                category = "PRIMARY",
                title = "Complete Today's Upper Body Hypertrophy & Progressive Overload Session",
                subtitle = "Beast, Busy, or Survival mode all count",
                xpReward = 50,
                isCompleted = false,
                isSkipped = false,
                isRescheduled = false,
                actionRoute = "train",
                progressText = "Pending"
            ),
            AscensionEngine.DailyMission(
                key = "m_protein",
                category = "PRIMARY",
                title = "Hit Practical Protein Floor (110g+)",
                subtitle = "Real food protein sources",
                xpReward = 25,
                isCompleted = true,
                isSkipped = false,
                isRescheduled = false,
                actionRoute = "nutrition",
                progressText = "118 / 110g"
            )
        )

        composeRule.setContent {
            BeastModeTheme(darkTheme = true, reducedMotion = true) {
                DailyQuestRpgSection(
                    activeMissions = missions,
                    completedCount = 1,
                    streakDays = 5,
                    onOpenBriefings = {},
                    onOpenMissionRoute = {},
                    modifier = Modifier.width(320.dp)
                )
            }
        }

        composeRule.onNodeWithTag("home_daily_quests_card").assertIsDisplayed()
        composeRule.onNodeWithText("+25 / 75 daily mission XP · auto-verified").assertIsDisplayed()
        // Zero fake claim buttons!
        composeRule.onNodeWithText("Claim", substring = true, ignoreCase = true).assertDoesNotExist()
    }
}
