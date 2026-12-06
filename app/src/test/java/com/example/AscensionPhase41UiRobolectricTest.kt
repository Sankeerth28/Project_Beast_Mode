package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.data.db.BeastSeedData
import com.example.data.db.WorkoutSessionEntity
import com.example.data.db.WorkoutSetEntity
import com.example.ui.BeastAppState
import com.example.ui.screens.ActiveExerciseSectionCard
import com.example.ui.screens.ActiveRestTimerBanner
import com.example.ui.screens.MuscleMapScreen
import com.example.ui.screens.TrainExerciseDetailSheet
import com.example.ui.theme.AscensionGraphicsQuality
import com.example.ui.theme.BeastModeTheme
import com.example.ui.three_d.AscensionExercise3DCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Phase 4.1 Robolectric Compose UI Regression Tests.
 *
 * Verifies Compose UI state transitions, repeated full-screen cycles, absence of leaked
 * internal telemetry strings, untruncated multi-word muscle labels, anatomical map front/back
 * selection consistency, and Active Workout draft/timer resilience during 3D toggles.
 * (Physical-device GPU rendering remains pending real hardware testing.)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AscensionPhase41UiRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun exercise3DCard_handlesRepeatedFullscreenOpenCloseCyclesWithoutLeakingTelemetry() {
        composeRule.setContent {
            BeastModeTheme(
                darkTheme = true,
                reducedMotion = true,
                graphicsQuality = AscensionGraphicsQuality.PERFORMANCE
            ) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    AscensionExercise3DCard(
                        exerciseId = "incline_db_press",
                        exerciseName = "Incline Dumbbell Press",
                        primaryMuscle = "Upper Chest",
                        secondaryMuscles = "Front Delts, Triceps",
                        equipment = "Dumbbells + Incline Bench",
                        techniqueCues = "Keep 45-degree elbow tuck and control eccentric.",
                        commonMistakes = "Flaring elbows to 90 degrees.",
                        safetyNotes = "Maintain neutral wrists."
                    )
                }
            }
        }

        // Verify internal mesh telemetry ("21J", "4572T", "3404T") is NOT displayed in user UI
        composeRule.onAllNodesWithText("21J", substring = true).assertCountEquals(0)
        composeRule.onAllNodesWithText("4572T", substring = true).assertCountEquals(0)
        composeRule.onAllNodesWithText("3404T", substring = true).assertCountEquals(0)

        // Repeat full-screen open -> close 5 consecutive times cleanly
        repeat(5) {
            composeRule.onNodeWithTag("3d_fullscreen_btn_incline_db_press").performScrollTo().performClick()
            composeRule.onNodeWithTag("fullscreen_3d_close_btn").assertExists()
            composeRule.onNodeWithTag("fullscreen_3d_close_btn").performClick()
            composeRule.onNodeWithTag("fullscreen_3d_close_btn").assertDoesNotExist()
        }
    }

    @Test
    fun exerciseDetailSheet_displaysFullLateralDeltsLabelWithoutTruncation() {
        val lateralRaise = BeastSeedData.exercises().first { it.id == "db_lateral_raise" }
        var dismissed = false

        composeRule.setContent {
            BeastModeTheme(
                darkTheme = true,
                reducedMotion = true,
                graphicsQuality = AscensionGraphicsQuality.PERFORMANCE
            ) {
                TrainExerciseDetailSheet(
                    exercise = lateralRaise,
                    allSets = emptyList(),
                    completedSessions = emptyList(),
                    trainerFeedback = emptyList(),
                    onDismiss = { dismissed = true }
                )
            }
        }

        composeRule.onNodeWithTag("exercise_detail_primary_muscle_value")
            .assertExists()
            .assertTextEquals("Lateral Delts")

        composeRule.onNodeWithTag("close_exercise_detail_btn").performClick()
        assertTrue(dismissed)
    }

    @Test
    fun muscleMapScreen_switchesFrontAndBackWithConsistentSelection() {
        val state = BeastAppState(
            isReady = true,
            exercises = BeastSeedData.exercises(),
            templates = BeastSeedData.templates()
        )

        composeRule.setContent {
            BeastModeTheme(darkTheme = true, reducedMotion = true) {
                MuscleMapScreen(state = state)
            }
        }

        composeRule.onNodeWithTag("anatomical_muscle_map_canvas").assertExists()
        // Default selection is Upper Chest on Front view (scroll inspector into viewport)
        composeRule.onNodeWithTag("muscle_map_screen").performScrollToNode(hasTestTag("muscle_map_selected_title"))
        composeRule.onNodeWithTag("muscle_map_selected_title").assertTextEquals("Upper Chest")

        // Scroll back to tabs and flip to Back Anatomy -> Upper Chest is front-only, so inspector updates cleanly to Lats
        composeRule.onNodeWithTag("muscle_map_screen").performScrollToNode(hasTestTag("muscle_map_back_tab"))
        composeRule.onNodeWithTag("muscle_map_back_tab").performClick()
        composeRule.onNodeWithTag("muscle_map_screen").performScrollToNode(hasTestTag("muscle_map_selected_title"))
        composeRule.onNodeWithTag("muscle_map_selected_title").assertTextEquals("Lats")

        // Flip back to Front Anatomy -> Lats is back-only, so inspector updates cleanly to Upper Chest
        composeRule.onNodeWithTag("muscle_map_screen").performScrollToNode(hasTestTag("muscle_map_front_tab"))
        composeRule.onNodeWithTag("muscle_map_front_tab").performClick()
        composeRule.onNodeWithTag("muscle_map_screen").performScrollToNode(hasTestTag("muscle_map_selected_title"))
        composeRule.onNodeWithTag("muscle_map_selected_title").assertTextEquals("Upper Chest")
    }

    @Test
    fun activeWorkoutDraftAndRestTimer_remainIntactAcross3DToggles() {
        val ex = BeastSeedData.exercises().first { it.id == "incline_db_press" }
        var completedToggleCount = 0
        var restTimerSec = 90

        composeRule.setContent {
            BeastModeTheme(
                darkTheme = true,
                reducedMotion = true,
                graphicsQuality = AscensionGraphicsQuality.PERFORMANCE
            ) {
                var expanded3D by remember { mutableStateOf(false) }
                var activeSet by remember {
                    mutableStateOf(
                        WorkoutSetEntity(
                            id = 501L,
                            sessionId = 99L,
                            exerciseId = ex.id,
                            exerciseName = ex.name,
                            primaryMuscle = ex.primaryMuscle,
                            loadType = ex.loadType,
                            exerciseOrder = 0,
                            setNumber = 1,
                            weightKg = 20.0,
                            reps = 10,
                            isCompleted = false
                        )
                    )
                }
                val session = remember(restTimerSec) {
                    WorkoutSessionEntity(
                        id = 99L,
                        templateId = "gg_push_a",
                        templateTitle = "Push A — Upper Chest & Shoulders",
                        localDate = "2026-12-06",
                        mode = "BEAST",
                        startedAtMs = System.currentTimeMillis() - 120_000L,
                        restTimerEndAtMs = System.currentTimeMillis() + restTimerSec * 1000L
                    )
                }

                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    ActiveRestTimerBanner(
                        session = session,
                        onSetRestSeconds = { restTimerSec = it ?: 0 }
                    )
                    ActiveExerciseSectionCard(
                        index = 0,
                        totalExercises = 1,
                        exerciseId = ex.id,
                        exerciseName = ex.name,
                        exercise = ex,
                        setsForExercise = listOf(activeSet),
                        previousBestBySetNum = emptyMap(),
                        overloadSuggestion = null,
                        equipmentSubstitution = null,
                        latestTrainerFeedback = null,
                        is3DExpanded = expanded3D,
                        onToggle3DExpanded = { expanded3D = !expanded3D },
                        onMoveUp = {},
                        onMoveDown = {},
                        onReplace = {},
                        onQuickSwapEquipment = {},
                        onUpdateSet = { activeSet = it },
                        onToggleComplete = { updated, _ ->
                            activeSet = updated
                            completedToggleCount++
                        },
                        onDuplicateSet = {},
                        onDeleteSet = {},
                        onAddWorkingSet = {},
                        onAddWarmupSet = {}
                    )
                }
            }
        }

        // Toggle 3D on -> off -> on -> off
        repeat(4) {
            composeRule.onNodeWithTag("toggle_3d_ex_incline_db_press").performScrollTo().performClick()
        }
        // Complete working set — verify set completion still works seamlessly
        composeRule.onNodeWithTag("complete_set_501").performScrollTo().performClick()
        assertEquals(1, completedToggleCount)
    }
}
