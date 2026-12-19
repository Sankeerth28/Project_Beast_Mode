package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.data.db.BeastSeedData
import com.example.data.db.ExerciseEntity
import com.example.data.db.WorkoutSetEntity
import com.example.ui.BeastAppState
import com.example.ui.screens.*
import com.example.ui.theme.AscensionGraphicsQuality
import com.example.ui.theme.BeastModeTheme
import com.example.ui.three_d.FullscreenExercise3DDialog
import com.example.ui.three_d.nextSingleActive3DExerciseId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AscensionPhase4UiRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun librarySection_displaysModelThumbnailsAnd3DBadgesStrictlyOnMappedExercises() {
        val sample = BeastSeedData.exercises().filter {
            it.id in setOf("incline_db_press", "lat_pulldown", "romanian_deadlift", "flat_machine_chest_press", "push_up", "goblet_squat")
        } + ExerciseEntity(
            id = "custom_unmapped_ex",
            name = "Custom Unmapped Exercise",
            primaryMuscle = "Legs",
            secondaryMuscles = "",
            equipment = "Custom",
            loadType = "BODYWEIGHT",
            isCompound = false,
            defaultRestSec = 60,
            techniqueCues = "",
            commonMistakes = "",
            safetyNotes = "",
            alternatives = ""
        )

        composeRule.setContent {
            BeastModeTheme(darkTheme = true) {
                var filter by remember { mutableStateOf(ExerciseLibraryFilter()) }
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    TrainLibraryTabSection(
                        exercises = sample,
                        filter = filter,
                        onFilterChange = { filter = it },
                        onSelectExercise = {},
                        onRequestAddCustom = {}
                    )
                }
            }
        }

        listOf("incline_db_press", "lat_pulldown", "romanian_deadlift", "flat_machine_chest_press", "push_up", "goblet_squat").forEach { id ->
            composeRule.onNodeWithTag("lib_thumb_$id", useUnmergedTree = true).assertExists()
            composeRule.onNodeWithTag("lib_3d_badge_$id", useUnmergedTree = true).assertExists()
        }
        composeRule.onNodeWithTag("lib_thumb_custom_unmapped_ex", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("lib_3d_badge_custom_unmapped_ex", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun activeWorkoutSingleRendererPolicy_collapsesFirstCardWhenSecondCardExpands() {
        val exercises = BeastSeedData.exercises().associateBy { it.id }
        val ex1 = exercises.getValue("incline_db_press")
        val ex2 = exercises.getValue("lat_pulldown")
        val set1 = WorkoutSetEntity(
            id = 101L, sessionId = 1L, exerciseId = ex1.id, exerciseName = ex1.name,
            primaryMuscle = ex1.primaryMuscle, loadType = ex1.loadType, exerciseOrder = 0, setNumber = 1
        )
        val set2 = WorkoutSetEntity(
            id = 102L, sessionId = 1L, exerciseId = ex2.id, exerciseName = ex2.name,
            primaryMuscle = ex2.primaryMuscle, loadType = ex2.loadType, exerciseOrder = 1, setNumber = 1
        )
        val itemsList = listOf(ex1 to set1, ex2 to set2)

        composeRule.setContent {
            BeastModeTheme(
                darkTheme = true,
                reducedMotion = true,
                graphicsQuality = AscensionGraphicsQuality.PERFORMANCE
            ) {
                var expandedId by remember { mutableStateOf<String?>(null) }
                LazyColumn(modifier = Modifier.fillMaxSize().testTag("phase4_single_renderer_list")) {
                    itemsIndexed(itemsList) { idx, (ex, st) ->
                        Box(modifier = Modifier.testTag("card_wrapper_${ex.id}")) {
                            ActiveExerciseSectionCard(
                                index = idx,
                                totalExercises = 2,
                                exerciseId = ex.id,
                                exerciseName = ex.name,
                                exercise = ex,
                                setsForExercise = listOf(st),
                                previousBestBySetNum = emptyMap(),
                                overloadSuggestion = null,
                                equipmentSubstitution = null,
                                latestTrainerFeedback = null,
                                is3DExpanded = expandedId == ex.id,
                                onToggle3DExpanded = {
                                    expandedId = nextSingleActive3DExerciseId(expandedId, ex.id)
                                },
                                onMoveUp = {},
                                onMoveDown = {},
                                onReplace = {},
                                onQuickSwapEquipment = {},
                                onUpdateSet = {},
                                onToggleComplete = { _, _ -> },
                                onDuplicateSet = {},
                                onDeleteSet = {},
                                onAddWorkingSet = {},
                                onAddWarmupSet = {}
                            )
                        }
                    }
                }
            }
        }

        // Initially both collapsed
        composeRule.onNodeWithTag("exercise_3d_card_incline_db_press").assertDoesNotExist()
        composeRule.onNodeWithTag("exercise_3d_card_lat_pulldown").assertDoesNotExist()

        // Expand Exercise 1
        composeRule.onNodeWithTag("toggle_3d_ex_incline_db_press").performScrollTo().performClick()
        composeRule.onNodeWithTag("exercise_3d_card_incline_db_press").assertExists()
        composeRule.onNodeWithTag("exercise_3d_card_lat_pulldown").assertDoesNotExist()

        // Scroll vertically to Exercise 2 card, then expand Exercise 2 -> Exercise 1 must automatically collapse!
        composeRule.onNodeWithTag("phase4_single_renderer_list")
            .performScrollToNode(hasTestTag("card_wrapper_lat_pulldown"))
        composeRule.onNodeWithTag("toggle_3d_ex_lat_pulldown").performScrollTo().performClick()
        composeRule.onNodeWithTag("exercise_3d_card_lat_pulldown").assertExists()
        composeRule.onNodeWithTag("exercise_3d_card_incline_db_press").assertDoesNotExist()
    }

    @Test
    fun fullscreenExercise3DDialog_rendersLegendQualitySwitcherTechniqueDrawerAndDismisses() {
        var dismissed = false
        var selectedQuality: AscensionGraphicsQuality? = null

        composeRule.setContent {
            BeastModeTheme(
                darkTheme = true,
                reducedMotion = true,
                graphicsQuality = AscensionGraphicsQuality.PERFORMANCE
            ) {
                FullscreenExercise3DDialog(
                    exerciseId = "romanian_deadlift",
                    exerciseName = "Romanian Deadlift",
                    primaryMuscle = "Hamstrings",
                    secondaryMuscles = "Glutes, Lower Back",
                    equipment = "Barbell / Dumbbells",
                    techniqueCues = "Hinge hips straight back with neutral spine.",
                    commonMistakes = "Rounding lower back.",
                    safetyNotes = "Stop when hip hinge stops moving back.",
                    onGraphicsQualityChange = { selectedQuality = it },
                    onDismiss = { dismissed = true }
                )
            }
        }

        composeRule.onNodeWithText("Romanian Deadlift").assertIsDisplayed()
        composeRule.onNodeWithText("Primary: Hamstrings", substring = true).assertExists()
        composeRule.onNodeWithText("Secondary: Glutes, Lower Back", substring = true).assertExists()

        // Quality tier switcher updates callback
        composeRule.onNodeWithTag("fs_quality_ultra").performScrollTo().performClick()
        assertEquals(AscensionGraphicsQuality.ULTRA, selectedQuality)

        // Collapsible technique drawer expands real cues
        composeRule.onNodeWithTag("fs_toggle_technique_btn").performScrollTo().performClick()
        composeRule.onNodeWithText("Hinge hips straight back", substring = true).performScrollTo().assertIsDisplayed()

        // Honest preview notice displayed
        composeRule.onNodeWithTag("fs_honesty_notice").performScrollTo().assertIsDisplayed()

        // Close button dismisses cleanly
        composeRule.onNodeWithTag("fullscreen_3d_close_btn").performScrollTo().performClick()
        assertTrue(dismissed)
    }

    @Test
    fun weeklyMuscleSetsTab_showsVolumeDisclaimerAndNavigatesToFilteredLibrary() {
        var exploredMuscle: String? = null
        val appState = BeastAppState(
            isReady = true,
            exercises = BeastSeedData.exercises()
        )

        composeRule.setContent {
            BeastModeTheme(darkTheme = true, reducedMotion = true) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    TrainWeeklyMuscleSetsTabSection(
                        state = appState,
                        onExploreMuscleInLibrary = { exploredMuscle = it }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("muscle_volume_disclaimer")
            .performScrollTo()
            .assertIsDisplayed()

        // Selecting a muscle row reveals the "View Exercises" quick link to Library
        composeRule.onNodeWithText("Upper Chest").performScrollTo().performClick()
        composeRule.onNodeWithTag("muscle_map_view_exercises_btn").performScrollTo().performClick()
        assertEquals("Upper Chest", exploredMuscle)
    }
}
