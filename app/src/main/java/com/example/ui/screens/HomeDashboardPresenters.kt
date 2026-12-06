package com.example.ui.screens

import com.example.data.db.ExerciseEntity
import com.example.data.db.WorkoutTemplateEntity
import com.example.ui.BeastRoute
import kotlin.math.max
import kotlin.math.roundToInt

// =============================================================================
// ASCENSION 3.0 — HOME DASHBOARD PURE PRESENTATION HELPERS
// Strictly presentation-layer derivation from existing Room entities.
// Zero database mutations, zero business-logic changes, zero fabricated data.
// =============================================================================

data class HomeMissionSummary(
    val exerciseCount: Int,
    val totalSets: Int,
    val targetMusclesLabel: String,
    val beastDurationMin: Int,
    val busyDurationMin: Int,
    val survivalDurationMin: Int,
    val topExerciseNames: List<String>
) {
    fun durationForMode(mode: String): Int = when (mode.uppercase()) {
        "BUSY" -> busyDurationMin
        "SURVIVAL" -> survivalDurationMin
        else -> beastDurationMin
    }
}

object HomeMissionPresenter {

    private val objectRegex = Regex("""\{[^}]*\}""")
    private val exerciseIdRegex = Regex(""""exerciseId"\s*:\s*"([^"]+)"""")
    private val setsRegex = Regex(""""sets"\s*:\s*(\d+)""")
    private val restRegex = Regex(""""restSec"\s*:\s*(\d+)""")

    fun summarize(
        template: WorkoutTemplateEntity?,
        exercises: List<ExerciseEntity>,
        firstTwoWeeksRampUp: Boolean
    ): HomeMissionSummary {
        if (template == null || template.isRestDay || template.isOptionalCardio) {
            return HomeMissionSummary(
                exerciseCount = 0,
                totalSets = 0,
                targetMusclesLabel = if (template?.isOptionalCardio == true) "Cardio • Mobility • Recovery" else "Active Recovery & Mobility",
                beastDurationMin = 30,
                busyDurationMin = 20,
                survivalDurationMin = 15,
                topExerciseNames = emptyList()
            )
        }

        val exerciseById = exercises.associateBy { it.id }
        val muscles = linkedSetOf<String>()
        val names = mutableListOf<String>()
        var count = 0
        var totalSets = 0
        var totalSeconds = 0

        objectRegex.findAll(template.exercisesJson).forEach { match ->
            val block = match.value
            val exId = exerciseIdRegex.find(block)?.groupValues?.getOrNull(1) ?: return@forEach
            val rawSets = (setsRegex.find(block)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 3).coerceIn(1, 6)
            val effectiveSets = if (firstTwoWeeksRampUp) minOf(rawSets, 2) else rawSets
            val restSec = (restRegex.find(block)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 90).coerceIn(30, 240)

            count++
            totalSets += effectiveSets
            // Honest estimate: ~45s work per set + rest interval between sets + 60s transition
            totalSeconds += (effectiveSets * 45) + (max(0, effectiveSets - 1) * restSec) + 60

            val ex = exerciseById[exId]
            if (ex != null) {
                if (ex.primaryMuscle.isNotBlank()) muscles.add(ex.primaryMuscle)
                if (names.size < 3) names.add(ex.name)
            }
        }

        val beastMin = if (count > 0) {
            ((totalSeconds / 60.0) + 5.0).roundToInt().coerceIn(25, 85)
        } else {
            45
        }
        val busyMin = minOf(35, max(20, (beastMin * 0.58).roundToInt()))
        val survivalMin = 15

        val musclesLabel = if (muscles.isNotEmpty()) {
            muscles.take(4).joinToString(" • ")
        } else {
            template.subtitle.ifBlank { "Full Compound Session" }
        }

        return HomeMissionSummary(
            exerciseCount = count,
            totalSets = totalSets,
            targetMusclesLabel = musclesLabel,
            beastDurationMin = beastMin,
            busyDurationMin = busyMin,
            survivalDurationMin = survivalMin,
            topExerciseNames = names
        )
    }
}

/**
 * Normalizes and manipulates the persisted Home Dashboard card order and hidden set
 * without changing the underlying Room schema or CSV format.
 */
object HomeDashboardOrderHelper {
    val defaultCardOrder: List<String> = listOf(
        "mission",
        "macros",
        "hydration_steps",
        "weight",
        "discipline",
        "finance",
        "pr_milestones",
        "recovery"
    )

    fun parseHidden(csv: String): Set<String> =
        csv.split(",").map { it.trim() }.filter { it.isNotBlank() }.toSet()

    fun normalizeOrder(csv: String): List<String> {
        val parsed = csv.split(",").map { it.trim() }.filter { it in defaultCardOrder }
        return (parsed + defaultCardOrder).distinct()
    }

    fun moveUp(orderedIds: List<String>, index: Int): List<String> {
        if (index <= 0 || index > orderedIds.lastIndex) return orderedIds
        val mutable = orderedIds.toMutableList()
        val tmp = mutable[index - 1]
        mutable[index - 1] = mutable[index]
        mutable[index] = tmp
        return mutable
    }

    fun moveDown(orderedIds: List<String>, index: Int): List<String> {
        if (index < 0 || index >= orderedIds.lastIndex) return orderedIds
        val mutable = orderedIds.toMutableList()
        val tmp = mutable[index + 1]
        mutable[index + 1] = mutable[index]
        mutable[index] = tmp
        return mutable
    }

    fun toggleVisibility(hidden: Set<String>, cardId: String, visible: Boolean): Set<String> {
        val updated = hidden.toMutableSet()
        if (visible) updated.remove(cardId) else updated.add(cardId)
        return updated
    }

    /**
     * When both "macros" and "hydration_steps" are visible and adjacent in user order,
     * they render as the unified Daily Vitals Bento Grid for optimal scannability.
     */
    fun canRenderUnifiedVitalsBento(visibleOrderedIds: List<String>): Boolean {
        val mIdx = visibleOrderedIds.indexOf("macros")
        val hIdx = visibleOrderedIds.indexOf("hydration_steps")
        return mIdx >= 0 && hIdx >= 0 && kotlin.math.abs(mIdx - hIdx) == 1
    }

    fun routeFromMissionKey(actionRoute: String): BeastRoute = when (actionRoute.lowercase()) {
        "workout", "train" -> BeastRoute.TRAIN
        "nutrition" -> BeastRoute.NUTRITION
        "recovery" -> BeastRoute.RECOVERY
        "supplements" -> BeastRoute.SUPPLEMENTS
        "habits" -> BeastRoute.HABITS
        "finance" -> BeastRoute.FINANCE
        "progress", "body" -> BeastRoute.PROGRESS
        "cult" -> BeastRoute.CULT_HUB
        "gym_prep" -> BeastRoute.GYM_PREP
        else -> BeastRoute.BRIEFINGS
    }
}

/**
 * Ensures the subtle staggered Home Dashboard entrance runs at most once per app process,
 * so returning to Home from Train/Nutrition/Progress/Coach is always instantaneous.
 */
object HomeEntranceSessionTracker {
    @Volatile
    var hasPlayedInitialEntrance: Boolean = false
}
