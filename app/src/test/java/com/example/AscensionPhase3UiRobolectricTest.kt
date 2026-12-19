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
import com.example.data.db.ExerciseEntity
import com.example.data.db.WorkoutSetEntity
import com.example.ui.screens.*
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AscensionPhase3UiRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun exercise3DCard_gracefullyFallsBackInJvmPerformanceAndUnmappedModes() {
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
                        equipment = "Dumbbells & Bench",
                        techniqueCues = "Set bench 25-30 deg."
                    )
                    AscensionExercise3DCard(
                        exerciseId = "machine_hip_abduction",
                        exerciseName = "Machine Hip Abduction",
                        primaryMuscle = "Glutes",
                        secondaryMuscles = "Hip Abductors",
                        equipment = "Hip Abduction Machine",
                        techniqueCues = "Press knees outward smoothly against pads."
                    )
                }
            }
        }

        composeRule.onNodeWithTag("exercise_3d_status_incline_db_press")
            .performScrollTo()
            .assertTextContains("PERFORMANCE MODE", substring = true)

        composeRule.onNodeWithTag("exercise_3d_fallback_incline_db_press")
            .performScrollTo()
            .assertIsDisplayed()

        composeRule.onNodeWithTag("exercise_3d_status_machine_hip_abduction")
            .performScrollTo()
            .assertTextContains("NO 3D MODEL", substring = true)
    }

    @Test
    fun trainLibrarySection_shows3DBadgeStrictlyOnMappedAssetAndFiltersCategory() {
        val sampleExercises = listOf(
            ExerciseEntity(
                id = "incline_db_press",
                name = "Incline Dumbbell Press",
                primaryMuscle = "Upper Chest",
                secondaryMuscles = "Front Delts, Triceps",
                equipment = "Dumbbells & Bench",
                loadType = "DUMBBELL_PER_HAND",
                isCompound = true,
                defaultRestSec = 150,
                techniqueCues = "Control descent.",
                commonMistakes = "",
                safetyNotes = "",
                alternatives = ""
            ),
            ExerciseEntity(
                id = "machine_hip_abduction",
                name = "Machine Hip Abduction",
                primaryMuscle = "Glutes",
                secondaryMuscles = "Hip Abductors",
                equipment = "Hip Abduction Machine",
                loadType = "MACHINE_STACK",
                isCompound = false,
                defaultRestSec = 60,
                techniqueCues = "Press knees outward smoothly.",
                commonMistakes = "",
                safetyNotes = "",
                alternatives = ""
            )
        )

        composeRule.setContent {
            BeastModeTheme(darkTheme = true) {
                var filter by remember { mutableStateOf(ExerciseLibraryFilter()) }
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    TrainLibraryTabSection(
                        exercises = sampleExercises,
                        filter = filter,
                        onFilterChange = { filter = it },
                        onSelectExercise = {},
                        onRequestAddCustom = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("lib_exercise_incline_db_press")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("lib_3d_badge_incline_db_press", useUnmergedTree = true)
            .assertExists()
        composeRule.onNodeWithTag("lib_3d_badge_machine_hip_abduction", useUnmergedTree = true)
            .assertDoesNotExist()

        composeRule.onNodeWithTag("lib_cat_isolation")
            .performScrollTo()
            .performClick()

        composeRule.onNodeWithTag("lib_exercise_machine_hip_abduction")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("lib_exercise_incline_db_press")
            .assertDoesNotExist()
    }

    @Test
    fun activeExerciseCard_startsCollapsedAt320dpAndAllowsIndependentSetCompletion() {
        var completedTriggered = false
        val exercise = ExerciseEntity(
            id = "incline_db_press",
            name = "Incline Dumbbell Press",
            primaryMuscle = "Upper Chest",
            secondaryMuscles = "Front Delts, Triceps",
            equipment = "Dumbbells & Bench",
            loadType = "DUMBBELL_PER_HAND",
            isCompound = true,
            defaultRestSec = 150,
            techniqueCues = "Control descent.",
            commonMistakes = "",
            safetyNotes = "",
            alternatives = ""
        )
        val setItem = WorkoutSetEntity(
            id = 42L,
            sessionId = 1L,
            exerciseId = "incline_db_press",
            exerciseName = "Incline Dumbbell Press",
            primaryMuscle = "Upper Chest",
            loadType = "DUMBBELL_PER_HAND",
            exerciseOrder = 0,
            setNumber = 1,
            weightKg = 20.0,
            reps = 10,
            rir = 2
        )

        composeRule.setContent {
            BeastModeTheme(darkTheme = true, reducedMotion = true) {
                Column(
                    modifier = Modifier
                        .width(320.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    ActiveExerciseSectionCard(
                        index = 0,
                        totalExercises = 4,
                        exerciseId = exercise.id,
                        exerciseName = exercise.name,
                        exercise = exercise,
                        setsForExercise = listOf(setItem),
                        previousBestBySetNum = emptyMap(),
                        overloadSuggestion = "Add 1 rep to beat last week.",
                        equipmentSubstitution = null,
                        latestTrainerFeedback = null,
                        onMoveUp = {},
                        onMoveDown = {},
                        onReplace = {},
                        onQuickSwapEquipment = {},
                        onUpdateSet = {},
                        onToggleComplete = { _, _ -> completedTriggered = true },
                        onDuplicateSet = {},
                        onDeleteSet = {},
                        onAddWorkingSet = {},
                        onAddWarmupSet = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("exercise_3d_card_incline_db_press").assertDoesNotExist()
        composeRule.onNodeWithTag("complete_set_42")
            .performScrollTo()
            .performClick()
        assertTrue("Set completion must work independently of 3D demo", completedTriggered)

        composeRule.onNodeWithTag("toggle_3d_ex_incline_db_press")
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithTag("exercise_3d_card_incline_db_press")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun completionSummaryDialog_displaysMetricsAndInvokesConfirmOnce() {
        var confirmCalls = 0
        val preview = WorkoutCompletionPreview(
            completedWorkingSets = 12,
            totalWorkingSets = 12,
            totalReps = 114,
            totalVolumeKg = 4250.0,
            elapsedSec = 2820L,
            estimatedNewPrCount = 1,
            newPrExerciseNames = listOf("Incline Dumbbell Press"),
            expectedBaseXp = 50,
            expectedPrXp = 30,
            alreadyAwardedTodayWorkoutXp = false
        )

        composeRule.setContent {
            BeastModeTheme(darkTheme = true, reducedMotion = true) {
                WorkoutCompletionSummaryDialog(
                    sessionTitle = "Upper A — Strength",
                    preview = preview,
                    notes = "",
                    onNotesChange = {},
                    onDismiss = {},
                    onConfirmFinish = { confirmCalls++ }
                )
            }
        }

        composeRule.onNodeWithText("+80 XP Reward Preview", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("Incline Dumbbell Press", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("confirm_finish_workout_btn").performClick()
        assertEquals(1, confirmCalls)
    }
}
