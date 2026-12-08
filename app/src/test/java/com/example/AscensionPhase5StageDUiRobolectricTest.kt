package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.data.db.WorkoutSessionEntity
import com.example.data.db.WorkoutTemplateEntity
import com.example.ui.character.AscensionRankUpCeremony
import com.example.ui.character.RankUpEventCoordinator
import com.example.ui.screens.ActiveWorkoutPriorityBanner
import com.example.ui.screens.HomeMissionSummary
import com.example.ui.screens.PrimaryMissionHeroCard
import com.example.ui.theme.AscensionGraphicsQuality
import com.example.ui.theme.BeastModeTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Phase 5 Stage D — Compose Robolectric UI Regression Tests:
 * 1. Home active workout CTA de-duplication & paused timer banner parity
 * 2. Rank-Up Ceremony preview-specific vs genuine earned wording
 * 3. Accessibility large-font & narrow-viewport (320dp) resilience in Light & Dark modes
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AscensionPhase5StageDUiRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleTemplate() = WorkoutTemplateEntity(
        id = "tpl_push",
        programId = "prog_greek_god",
        dayOfWeek = 1,
        title = "Upper Strength A",
        subtitle = "Chest, Shoulders & Arms",
        exercisesJson = "[]"
    )

    private fun sampleSummary() = HomeMissionSummary(
        exerciseCount = 6,
        totalSets = 18,
        beastDurationMin = 55,
        busyDurationMin = 30,
        survivalDurationMin = 15,
        targetMusclesLabel = "Chest • Shoulders • Triceps",
        topExerciseNames = listOf("Incline DB Press", "Lat Pulldown")
    )

    @Test
    fun homeActiveWorkout_deduplicatesPrimaryCtaWhenTopBannerVisibleAndShowsPausedTimerState() {
        val now = System.currentTimeMillis()
        val pausedDraft = WorkoutSessionEntity(
            id = 10L,
            localDate = "2026-12-06",
            templateId = "tpl_push",
            templateTitle = "Upper Strength A",
            mode = "BEAST",
            startedAtMs = now - 40L * 60_000L,
            pausedAtMs = now - 10L * 60_000L, // 30m active, paused for 10m
            totalPausedMs = 0L,
            isCompleted = false
        )
        var resumedFromTop = false
        var resumedFromMission = false

        composeRule.setContent {
            BeastModeTheme(darkTheme = true, reducedMotion = true) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    ActiveWorkoutPriorityBanner(
                        activeDraft = pausedDraft,
                        onResume = { resumedFromTop = true }
                    )
                    PrimaryMissionHeroCard(
                        template = sampleTemplate(),
                        missionSummary = sampleSummary(),
                        hasActiveDraft = true,
                        showRampUpBadge = false,
                        topResumeBannerVisible = true,
                        onStartWorkout = { _, _ -> },
                        onResumeActiveWorkout = { resumedFromMission = true },
                        onOpenRecovery = {},
                        onOpenAllWorkouts = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // Top banner reflects PAUSED state and subtracts active pause duration (30m, not 40m)
        composeRule.onNodeWithTag("home_active_workout_priority_banner").assertIsDisplayed()
        composeRule.onNodeWithText("SESSION PAUSED • BEAST", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("home_active_workout_elapsed", useUnmergedTree = true).assertTextContains("30m • paused")

        // Primary Mission avoids duplicate prominent Resume Active Workout button & mode selector
        composeRule.onNodeWithTag("home_mission_active_session_note").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("home_mission_mode_selector").assertDoesNotExist()
        composeRule.onNodeWithText("Resume Active Workout").assertDoesNotExist()

        // Both top dominant Resume CTA and subtle Open Log jump remain functional
        composeRule.onNodeWithTag("home_resume_workout_btn").performScrollTo().performClick()
        composeRule.onNodeWithTag("start_today_workout_btn").performScrollTo().performClick()
        assertTrue(resumedFromTop)
        assertTrue(resumedFromMission)
    }

    @Test
    fun homePrimaryMission_retainsProminentResumeFallbackWhenTopBannerUnavailable() {
        var resumed = false
        composeRule.setContent {
            BeastModeTheme(darkTheme = false, reducedMotion = true) {
                PrimaryMissionHeroCard(
                    template = sampleTemplate(),
                    missionSummary = sampleSummary(),
                    hasActiveDraft = true,
                    showRampUpBadge = false,
                    topResumeBannerVisible = false,
                    onStartWorkout = { _, _ -> },
                    onResumeActiveWorkout = { resumed = true },
                    onOpenRecovery = {},
                    onOpenAllWorkouts = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_mission_active_session_note").assertDoesNotExist()
        composeRule.onNodeWithText("Resume Active Workout").assertIsDisplayed()
        composeRule.onNodeWithTag("start_today_workout_btn").performClick()
        assertTrue(resumed)
    }

    @Test
    fun rankUpCeremonyPreview_usesStrictlyPreviewWordingWithoutClaimingEarnedRewards() {
        val previewEvent = RankUpEventCoordinator.buildPreviewEvent(
            fromRankIndex = 1,
            toRankIndex = 2 // Warrior unlocks Spartan Gold theme + Dawn Warrior title
        )

        composeRule.setContent {
            BeastModeTheme(
                darkTheme = true,
                reducedMotion = true,
                graphicsQuality = AscensionGraphicsQuality.PERFORMANCE
            ) {
                AscensionRankUpCeremony(
                    event = previewEvent,
                    onInspectEvolution = {},
                    onContinue = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Strictly preview wording everywhere
        composeRule.onNodeWithTag("rankup_xp_summary").assertTextContains("PREVIEW ONLY", substring = true)
        composeRule.onNodeWithTag("rankup_artwork_caption").assertTextContains("CHARACTER APPEARANCE PREVIEW", substring = true)
        composeRule.onNodeWithTag("rankup_rewards_header").assertTextContains("PREVIEW REWARDS", substring = true)
        composeRule.onNodeWithTag("rankup_title_reward_label").assertTextContains("Unlockable Title Preview", substring = true)
        composeRule.onNodeWithTag("rankup_theme_reward_label").assertTextContains("Unlockable Theme Preview", substring = true)
        composeRule.onNodeWithTag("rankup_portrait_notice")
            .assertTextContains("becomes active when the rank is earned", substring = true)

        // Must NEVER imply real earned rewards during preview
        composeRule.onNodeWithText("UNLOCKED REWARDS").assertDoesNotExist()
        composeRule.onNodeWithText("Equipable Title Earned").assertDoesNotExist()
        composeRule.onNodeWithText("Equipable Accent Theme Unlocked").assertDoesNotExist()
    }

    @Test
    fun rankUpCeremonyGenuine_preservesEarnedRewardWordingUnderLargeFontAnd320dpViewport() {
        val realEvent = RankUpEventCoordinator.buildTransitionEvent(
            eventId = "real_1_to_2_xp_1550",
            previousRankIndex = 1,
            newRankIndex = 2,
            totalXp = 1550,
            isPreviewOnly = false
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 2f, fontScale = 1.45f)) {
                BeastModeTheme(
                    darkTheme = true,
                    reducedMotion = true,
                    graphicsQuality = AscensionGraphicsQuality.PERFORMANCE
                ) {
                    Column(modifier = Modifier.width(320.dp)) {
                        AscensionRankUpCeremony(
                            event = realEvent,
                            onInspectEvolution = {},
                            onContinue = {}
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("rankup_rewards_header").assertTextContains("UNLOCKED REWARDS", substring = true)
        composeRule.onNodeWithTag("rankup_title_reward_label").assertTextContains("Equipable Title Earned", substring = true)
        composeRule.onNodeWithTag("rankup_theme_reward_label").assertTextContains("Equipable Accent Theme Unlocked", substring = true)
        composeRule.onNodeWithTag("rankup_continue_btn").assertExists()
    }
}
