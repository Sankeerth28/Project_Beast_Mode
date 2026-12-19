package com.example

import com.example.data.db.ExerciseEntity
import com.example.data.db.WorkoutTemplateEntity
import com.example.ui.BeastRoute
import com.example.ui.components.AscensionModuleCatalog
import com.example.ui.components.AscensionNavigationSpec
import com.example.ui.components.ModuleCategory
import com.example.ui.screens.HomeDashboardOrderHelper
import com.example.ui.screens.HomeMissionPresenter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 2 verification tests:
 * - Primary navigation completeness & non-obstructive FAB visibility rules
 * - All Modules catalog completeness (all 23 secondary routes, zero duplicates, 7 categories, search)
 * - Dashboard customization order normalization, reordering, visibility toggles & Bento detection
 * - Real mission exercise/duration/muscle summary derivation
 */
class AscensionPhase2UnitTest {

    @Test
    fun `primary navigation preserves 5 tabs and hides quick add fab on coach and sub-screens`() {
        val routes = AscensionNavigationSpec.primaryDestinations.map { it.route }
        assertEquals(
            listOf(
                BeastRoute.HOME,
                BeastRoute.TRAIN,
                BeastRoute.NUTRITION,
                BeastRoute.PROGRESS,
                BeastRoute.COACH
            ),
            routes
        )

        assertTrue(AscensionNavigationSpec.shouldShowQuickAddFab(BeastRoute.HOME))
        assertTrue(AscensionNavigationSpec.shouldShowQuickAddFab(BeastRoute.TRAIN))
        assertTrue(AscensionNavigationSpec.shouldShowQuickAddFab(BeastRoute.NUTRITION))
        assertTrue(AscensionNavigationSpec.shouldShowQuickAddFab(BeastRoute.PROGRESS))

        // Must never obstruct Coach chat input or Active Workout logging controls
        assertFalse(AscensionNavigationSpec.shouldShowQuickAddFab(BeastRoute.COACH))
        assertFalse(AscensionNavigationSpec.shouldShowQuickAddFab(BeastRoute.ACTIVE_WORKOUT))
        assertFalse(AscensionNavigationSpec.shouldShowQuickAddFab(BeastRoute.SETTINGS))
    }

    @Test
    fun `all modules catalog covers every secondary route across 7 categories with zero duplicates`() {
        val primaryAndActive = setOf(
            BeastRoute.HOME,
            BeastRoute.TRAIN,
            BeastRoute.NUTRITION,
            BeastRoute.PROGRESS,
            BeastRoute.COACH,
            BeastRoute.ACTIVE_WORKOUT
        )
        val expectedSecondary = BeastRoute.entries.toSet() - primaryAndActive
        val catalogRoutes = AscensionModuleCatalog.allModules.map { it.route }

        assertEquals("Catalog must have zero duplicate routes", catalogRoutes.size, catalogRoutes.toSet().size)
        assertEquals("Catalog must cover all 25 secondary routes", expectedSecondary, catalogRoutes.toSet())
        assertEquals(25, catalogRoutes.size)

        // All 7 RPG categories must be populated
        val grouped = AscensionModuleCatalog.filterByQuery("")
        assertEquals(ModuleCategory.entries.size, grouped.size)

        // Search filtering works across title, subtitle, and category
        val cultMatches = AscensionModuleCatalog.filterByQuery("cult").flatMap { it.second }.map { it.route }
        assertTrue(BeastRoute.CULT_HUB in cultMatches)

        val backupMatches = AscensionModuleCatalog.filterByQuery("json").flatMap { it.second }.map { it.route }
        assertTrue(BeastRoute.BACKUP in backupMatches)

        assertTrue(AscensionModuleCatalog.filterByQuery("nonexistent_module_xyz").isEmpty())
    }

    @Test
    fun `dashboard customization order helper preserves persisted settings and detects bento adjacency`() {
        val defaultOrder = HomeDashboardOrderHelper.normalizeOrder("")
        assertEquals(8, defaultOrder.size)
        assertTrue(HomeDashboardOrderHelper.canRenderUnifiedVitalsBento(defaultOrder))

        // Move "macros" up to index 0 -> separates macros (0) from hydration_steps (2)
        val movedUp = HomeDashboardOrderHelper.moveUp(defaultOrder, 1)
        assertEquals("macros", movedUp[0])
        assertEquals("mission", movedUp[1])
        assertFalse(HomeDashboardOrderHelper.canRenderUnifiedVitalsBento(movedUp))

        // Move "macros" back down -> restores adjacency
        val movedBack = HomeDashboardOrderHelper.moveDown(movedUp, 0)
        assertEquals(defaultOrder, movedBack)
        assertTrue(HomeDashboardOrderHelper.canRenderUnifiedVitalsBento(movedBack))

        // Visibility toggle preserves other hidden cards
        val hidden1 = HomeDashboardOrderHelper.toggleVisibility(emptySet(), "finance", visible = false)
        assertTrue("finance" in hidden1)
        val hidden2 = HomeDashboardOrderHelper.toggleVisibility(hidden1, "finance", visible = true)
        assertTrue(hidden2.isEmpty())

        // Legacy partial CSV safely appends any missing default cards without losing custom order
        val legacy = HomeDashboardOrderHelper.normalizeOrder("recovery,weight")
        assertEquals("recovery", legacy[0])
        assertEquals("weight", legacy[1])
        assertEquals(8, legacy.size)
    }

    @Test
    fun `mission presenter derives real exercise count, muscles, and ramp-up duration from template json`() {
        fun stubExercise(id: String, name: String, muscle: String, equipment: String) = ExerciseEntity(
            id = id,
            name = name,
            primaryMuscle = muscle,
            secondaryMuscles = "",
            equipment = equipment,
            loadType = "DUMBBELL",
            isCompound = true,
            defaultRestSec = 90,
            techniqueCues = "",
            commonMistakes = "",
            safetyNotes = "",
            alternatives = ""
        )
        val exercises = listOf(
            stubExercise("incline_db_press", "Incline Dumbbell Press", "Upper Chest", "Dumbbells"),
            stubExercise("cable_lateral_raise", "Cable Lateral Raise", "Lateral Delts", "Cable"),
            stubExercise("tricep_pushdown", "Rope Tricep Pushdown", "Triceps", "Cable")
        )
        val template = WorkoutTemplateEntity(
            id = "gg_mon_push",
            programId = "greek_god_5day",
            dayOfWeek = 1,
            title = "Monday — Push A",
            subtitle = "Upper Chest, Lateral Delts & Triceps",
            exercisesJson = """
                [
                  {"exerciseId":"incline_db_press","sets":4,"repMin":8,"repMax":10,"restSec":120},
                  {"exerciseId":"cable_lateral_raise","sets":4,"repMin":12,"repMax":15,"restSec":75},
                  {"exerciseId":"tricep_pushdown","sets":3,"repMin":10,"repMax":12,"restSec":75}
                ]
            """.trimIndent()
        )

        val fullSummary = HomeMissionPresenter.summarize(template, exercises, firstTwoWeeksRampUp = false)
        val rampUpSummary = HomeMissionPresenter.summarize(template, exercises, firstTwoWeeksRampUp = true)

        assertEquals(3, fullSummary.exerciseCount)
        assertEquals(11, fullSummary.totalSets)
        assertEquals(6, rampUpSummary.totalSets) // capped at 2 sets per exercise during Weeks 1-2 ramp-up
        assertTrue(fullSummary.targetMusclesLabel.contains("Upper Chest"))
        assertTrue(fullSummary.targetMusclesLabel.contains("Lateral Delts"))
        assertTrue(fullSummary.beastDurationMin >= fullSummary.busyDurationMin)
        assertEquals(15, fullSummary.survivalDurationMin)
        assertTrue(rampUpSummary.beastDurationMin <= fullSummary.beastDurationMin)

        // Rest day summary stays honest
        val restTemplate = template.copy(isRestDay = true)
        val restSummary = HomeMissionPresenter.summarize(restTemplate, exercises, firstTwoWeeksRampUp = false)
        assertEquals(0, restSummary.exerciseCount)
        assertTrue(restSummary.targetMusclesLabel.contains("Recovery", ignoreCase = true))
    }

    @Test
    fun `mission action route mapping covers every primary destination cleanly`() {
        assertEquals(BeastRoute.TRAIN, HomeDashboardOrderHelper.routeFromMissionKey("workout"))
        assertEquals(BeastRoute.NUTRITION, HomeDashboardOrderHelper.routeFromMissionKey("nutrition"))
        assertEquals(BeastRoute.RECOVERY, HomeDashboardOrderHelper.routeFromMissionKey("recovery"))
        assertEquals(BeastRoute.CULT_HUB, HomeDashboardOrderHelper.routeFromMissionKey("cult"))
        assertEquals(BeastRoute.BRIEFINGS, HomeDashboardOrderHelper.routeFromMissionKey("unknown"))
    }
}
