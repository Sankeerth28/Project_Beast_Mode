package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.example.core.AscensionEngine
import com.example.data.db.FitnessGoalsEntity
import com.example.data.db.WorkoutSessionEntity
import com.example.data.db.WorkoutTemplateEntity
import com.example.ui.BeastRoute
import com.example.ui.components.AscensionPrimaryBottomBar
import com.example.ui.screens.ActiveWorkoutPriorityBanner
import com.example.ui.screens.CinematicCharacterHero
import com.example.ui.screens.DailyVitalsBentoSection
import com.example.ui.screens.HomeMissionSummary
import com.example.ui.screens.PrimaryMissionHeroCard
import com.example.ui.theme.AscensionGraphicsQuality
import com.example.ui.theme.BeastModeTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Phase 2 Robolectric Compose UI verification:
 * Validates bottom navigation selection, active workout resume priority,
 * quick water actions, nutrition privacy mask, compact 320dp width & reduced motion rendering.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AscensionPhase2UiRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `bottom navigation displays all 5 primary tabs and dispatches selection`() {
        var selectedRoute = BeastRoute.HOME
        composeRule.setContent {
            BeastModeTheme(darkTheme = true, reducedMotion = true) {
                AscensionPrimaryBottomBar(
                    currentRoute = selectedRoute,
                    onSelect = { selectedRoute = it }
                )
            }
        }
        composeRule.waitForIdle()

        listOf("nav_home", "nav_train", "nav_nutrition", "nav_progress", "nav_coach").forEach { tag ->
            composeRule.onNodeWithTag(tag).assertIsDisplayed()
        }
        composeRule.onNodeWithTag("nav_train").performClick()
        composeRule.waitForIdle()
        assertEquals(BeastRoute.TRAIN, selectedRoute)
    }

    @Test
    fun `active workout resume banner and primary mission mode switch work under 320dp and reduced motion`() {
        var resumed = false
        var startedMode = ""
        val sampleTemplate = WorkoutTemplateEntity(
            id = "gg_mon_push",
            programId = "greek_god_5day",
            dayOfWeek = 1,
            title = "Monday — Push A",
            subtitle = "Chest & Shoulders",
            exercisesJson = "[]"
        )
        val draft = WorkoutSessionEntity(
            id = 42L,
            localDate = "2026-12-05",
            templateId = "gg_mon_push",
            templateTitle = "Monday — Push A",
            mode = "BEAST",
            startedAtMs = System.currentTimeMillis() - 12 * 60_000L
        )
        val rankState = AscensionEngine.computeCharacterRank(2600)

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
                    ActiveWorkoutPriorityBanner(
                        activeDraft = draft,
                        onResume = { resumed = true }
                    )
                    CinematicCharacterHero(
                        rankState = rankState,
                        equippedTitle = "Corporate Spartan",
                        phaseLabel = "Foundation Phase",
                        transformationDay = 12,
                        motivationLine = "Execute with discipline.",
                        gamificationEnabled = true,
                        onOpenEvolution = {}
                    )
                    PrimaryMissionHeroCard(
                        template = sampleTemplate,
                        missionSummary = HomeMissionSummary(
                            exerciseCount = 6,
                            totalSets = 12,
                            targetMusclesLabel = "Upper Chest • Lateral Delts • Triceps",
                            beastDurationMin = 50,
                            busyDurationMin = 30,
                            survivalDurationMin = 15,
                            topExerciseNames = listOf("Incline DB Press", "Cable Lateral Raise")
                        ),
                        hasActiveDraft = false,
                        showRampUpBadge = true,
                        onStartWorkout = { _, mode -> startedMode = mode },
                        onResumeActiveWorkout = { resumed = true },
                        onOpenRecovery = {},
                        onOpenAllWorkouts = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_resume_workout_btn").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(resumed)

        composeRule.onNodeWithTag("home_character_hero").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Corporate Spartan").assertIsDisplayed()

        composeRule.onNodeWithTag("start_today_workout_btn").performScrollTo().assertIsDisplayed().performClick()
        assertEquals("BEAST", startedMode)
    }

    @Test
    fun `daily vitals bento triggers quick hydration buttons and displays macro breakdown strip`() {
        var addedWater = 0
        composeRule.setContent {
            BeastModeTheme(darkTheme = true, reducedMotion = true) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    DailyVitalsBentoSection(
                        todayKcal = 1450.0,
                        todayProtein = 122.0,
                        todayCarbs = 140.0,
                        todayFat = 42.0,
                        todayFibre = 24.0,
                        todayFoodCount = 3,
                        todayWaterMl = 2000,
                        todaySteps = 7200,
                        goals = FitnessGoalsEntity(),
                        privacyHideNutrition = false,
                        onOpenNutrition = {},
                        onAddWater = { addedWater += it },
                        onOpenQuickAdd = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_macro_breakdown_strip").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("home_water_250").performScrollTo().assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("home_water_500").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(750, addedWater)
    }

    @Test
    fun `daily vitals bento hides nutrition values cleanly when privacy mask is enabled`() {
        composeRule.setContent {
            BeastModeTheme(darkTheme = true, reducedMotion = true) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    DailyVitalsBentoSection(
                        todayKcal = 1850.0,
                        todayProtein = 155.0,
                        todayCarbs = 180.0,
                        todayFat = 50.0,
                        todayFibre = 28.0,
                        todayFoodCount = 4,
                        todayWaterMl = 2500,
                        todaySteps = 8400,
                        goals = FitnessGoalsEntity(),
                        privacyHideNutrition = true,
                        onOpenNutrition = {},
                        onAddWater = {},
                        onOpenQuickAdd = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Private").assertIsDisplayed()
        composeRule.onNodeWithText("Hidden").assertIsDisplayed()
        composeRule.onNodeWithTag("home_macro_breakdown_strip").assertDoesNotExist()
    }
}
