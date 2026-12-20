package com.example.ui.screens

import com.example.core.BeastCalculations
import com.example.core.ExerciseTrackingTypes
import com.example.core.PrMetricKind
import com.example.data.db.ExerciseEntity
import com.example.data.db.PersonalRecordEntity
import com.example.data.db.WorkoutSessionEntity
import com.example.data.db.WorkoutSetEntity
import com.example.data.db.XpTransactionEntity
import kotlin.math.max

// =============================================================================
// ASCENSION 3.0 — PHASE 3 PURE TRAINING & ACTIVE WORKOUT PRESENTERS
// Strictly presentation-layer helpers over existing Room entities.
// Zero database schema modifications, zero business-logic mutations.
// =============================================================================

enum class ExerciseCategoryFilter(val label: String) {
    ALL("All"),
    COMPOUND("Compound"),
    ISOLATION("Isolation")
}

data class ExerciseLibraryFilter(
    val query: String = "",
    val muscleGroup: String = "All",
    val equipmentGroup: String = "All",
    val category: ExerciseCategoryFilter = ExerciseCategoryFilter.ALL
)

data class DirectWeeklyMuscleCount(
    val muscle: String,
    val directWorkingSets: Int,
    val targetSets: Int
)

data class WorkoutCompletionPreview(
    val completedWorkingSets: Int,
    val totalWorkingSets: Int,
    val totalReps: Int,
    val totalVolumeKg: Double,
    val totalTimedSec: Int,
    val elapsedSec: Long,
    val estimatedNewPrCount: Int,
    val newPrExerciseNames: List<String>,
    val expectedBaseXp: Int,
    val expectedPrXp: Int,
    val alreadyAwardedTodayWorkoutXp: Boolean
) {
    val totalExpectedXp: Int
        get() = (if (alreadyAwardedTodayWorkoutXp) 0 else expectedBaseXp) + expectedPrXp
}

object TrainPresenters {

    fun deriveMuscleFilterOptions(exercises: List<ExerciseEntity>): List<String> =
        listOf("All") + exercises.map { it.primaryMuscle.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()

    fun deriveEquipmentFilterOptions(exercises: List<ExerciseEntity>): List<String> =
        listOf("All") + exercises.map { normalizeEquipmentCategory(it.equipment) }
            .distinct()
            .sorted()

    fun normalizeEquipmentCategory(rawEquipment: String): String {
        val lower = rawEquipment.lowercase()
        return when {
            "dumbbell" in lower -> "Dumbbells"
            "barbell" in lower || "ez" in lower -> "Barbell"
            "cable" in lower -> "Cable"
            "machine" in lower || "smith" in lower || "pec deck" in lower -> "Machine"
            "band" in lower -> "Bands"
            "bodyweight" in lower || "pull-up" in lower || "dip" in lower || "mat" in lower -> "Bodyweight"
            else -> rawEquipment.ifBlank { "Other" }
        }
    }

    fun filterExercises(
        exercises: List<ExerciseEntity>,
        filter: ExerciseLibraryFilter
    ): List<ExerciseEntity> {
        val q = filter.query.trim().lowercase()
        return exercises.filter { ex ->
            val matchesQuery = q.isBlank() ||
                ex.name.lowercase().contains(q) ||
                ex.primaryMuscle.lowercase().contains(q) ||
                ex.secondaryMuscles.lowercase().contains(q) ||
                ex.equipment.lowercase().contains(q)

            val matchesMuscle = filter.muscleGroup == "All" ||
                ex.primaryMuscle.equals(filter.muscleGroup, ignoreCase = true)

            val matchesEquipment = filter.equipmentGroup == "All" ||
                normalizeEquipmentCategory(ex.equipment).equals(filter.equipmentGroup, ignoreCase = true)

            val matchesCategory = when (filter.category) {
                ExerciseCategoryFilter.ALL -> true
                ExerciseCategoryFilter.COMPOUND -> ex.isCompound
                ExerciseCategoryFilter.ISOLATION -> !ex.isCompound
            }

            matchesQuery && matchesMuscle && matchesEquipment && matchesCategory
        }
    }

    /**
     * Direct working sets only (primary muscle ONLY — zero double-counting secondary muscles)
     * across completed sessions within `[weekStartIso, weekEndIso]`.
     */
    fun computeDirectWeeklyMuscleSets(
        sessions: List<WorkoutSessionEntity>,
        allSets: List<WorkoutSetEntity>,
        weekStartIso: String,
        weekEndIso: String,
        weeklyTargets: Map<String, Int> = defaultWeeklyMuscleTargets,
        exercisesById: Map<String, ExerciseEntity> = emptyMap()
    ): List<DirectWeeklyMuscleCount> {
        val sessionIdsInRange = sessions
            .filter { it.isCompleted && it.localDate >= weekStartIso && it.localDate <= weekEndIso }
            .map { it.id }
            .toSet()

        val counts = mutableMapOf<String, Int>()
        allSets.forEach { set ->
            if (set.sessionId in sessionIdsInRange && set.isCompleted && !set.isWarmup &&
                ExerciseTrackingTypes.hasLoggedEffort(set, exercisesById[set.exerciseId])
            ) {
                val muscle = set.primaryMuscle.trim().ifBlank { "Other" }
                counts[muscle] = (counts[muscle] ?: 0) + 1
            }
        }

        val orderedMuscles = (weeklyTargets.keys + counts.keys).distinct()
        return orderedMuscles.map { muscle ->
            DirectWeeklyMuscleCount(
                muscle = muscle,
                directWorkingSets = counts[muscle] ?: 0,
                targetSets = weeklyTargets[muscle] ?: 10
            )
        }
    }

    val defaultWeeklyMuscleTargets: Map<String, Int> = linkedMapOf(
        "Upper Chest" to 8,
        "Chest" to 12,
        "Lats" to 12,
        "Upper Back" to 10,
        "Shoulders" to 10,
        "Lateral Delts" to 12,
        "Rear Delts" to 8,
        "Biceps" to 10,
        "Triceps" to 10,
        "Quads" to 12,
        "Hamstrings" to 10,
        "Glutes" to 8,
        "Calves" to 8,
        "Abs" to 8
    )

    /**
     * Timestamp-driven live elapsed workout duration (never tied to UI frames).
     */
    fun computeLiveElapsedSeconds(session: WorkoutSessionEntity, nowMs: Long): Long {
        val activePauseMs = session.pausedAtMs?.let { max(0L, nowMs - it) } ?: 0L
        val elapsedMs = max(0L, nowMs - session.startedAtMs - session.totalPausedMs - activePauseMs)
        return elapsedMs / 1000L
    }

    /**
     * Timestamp-driven rest countdown seconds remaining (never tied to UI frames).
     */
    fun computeRestRemainingSeconds(session: WorkoutSessionEntity, nowMs: Long): Int {
        val endAt = session.restTimerEndAtMs ?: return 0
        return max(0L, (endAt - nowMs + 999L) / 1000L).toInt()
    }

    /**
     * Computes an honest preview of session stats, PRs, and expected XP before calling
     * `viewModel.finishActiveWorkout(...)` (which remains the single source of truth).
     */
    fun buildSessionCompletionPreview(
        session: WorkoutSessionEntity,
        sessionSets: List<WorkoutSetEntity>,
        existingPrs: List<PersonalRecordEntity>,
        existingXpTransactions: List<XpTransactionEntity>,
        nowMs: Long,
        exercisesById: Map<String, ExerciseEntity> = emptyMap()
    ): WorkoutCompletionPreview {
        val workingSets = sessionSets.filter { !it.isWarmup }
        val completedWorking = workingSets.filter {
            it.isCompleted && ExerciseTrackingTypes.hasLoggedEffort(it, exercisesById[it.exerciseId])
        }
        val totalReps = completedWorking.sumOf {
            val type = ExerciseTrackingTypes.resolveForSet(it, exercisesById[it.exerciseId])
            ExerciseTrackingTypes.effectiveRepsCount(it, type)
        }
        val totalVolume = completedWorking.sumOf {
            ExerciseTrackingTypes.computeSetTonnageKg(it, exercisesById[it.exerciseId])
        }
        val totalTimedSec = completedWorking.sumOf {
            ExerciseTrackingTypes.effectiveDurationSec(it)
        }

        val prExerciseNames = mutableListOf<String>()
        completedWorking.groupBy { it.exerciseId to ExerciseTrackingTypes.resolveForSet(it, exercisesById[it.exerciseId]) }
            .forEach { (group, exSets) ->
            val exId = group.first
            val exercise = exercisesById[exId]
            val best = exSets.mapNotNull { set ->
                ExerciseTrackingTypes.computePrCandidate(set, exercise)?.let { (kind, value) ->
                    Triple(set, kind, value)
                }
            }.maxByOrNull { it.third } ?: return@forEach
            val (bestSet, prKind, bestValue) = best
            if (prKind == PrMetricKind.NONE || bestValue <= 0.0) return@forEach
            val prevBest = existingPrs
                .filter { it.exerciseId == exId && it.recordType == prKind.dbKey }
                .maxOfOrNull { it.value } ?: 0.0
            if (bestValue > prevBest) {
                prExerciseNames.add(bestSet.exerciseName)
            }
        }

        val expectedBaseXp = if (completedWorking.isEmpty()) 0 else when (session.mode.uppercase()) {
            "BUSY" -> 35
            "SURVIVAL" -> 25
            else -> 50
        }
        val alreadyAwardedToday = existingXpTransactions.any { it.eventKey == "xp_workout_${session.localDate}" }
        val expectedPrXp = if (prExerciseNames.isNotEmpty()) 30 else 0

        return WorkoutCompletionPreview(
            completedWorkingSets = completedWorking.size,
            totalWorkingSets = workingSets.size,
            totalReps = totalReps,
            totalVolumeKg = BeastCalculations.round1(totalVolume),
            totalTimedSec = totalTimedSec,
            elapsedSec = computeLiveElapsedSeconds(session, nowMs),
            estimatedNewPrCount = prExerciseNames.size,
            newPrExerciseNames = prExerciseNames,
            expectedBaseXp = expectedBaseXp,
            expectedPrXp = expectedPrXp,
            alreadyAwardedTodayWorkoutXp = alreadyAwardedToday
        )
    }

    fun formatDurationClock(totalSec: Long): String {
        val safe = max(0L, totalSec)
        val hours = safe / 3600
        val mins = (safe % 3600) / 60
        val secs = safe % 60
        return if (hours > 0) {
            "%d:%02d:%02d".format(hours, mins, secs)
        } else {
            "%02d:%02d".format(mins, secs)
        }
    }

    fun formatPreviousSetHint(set: WorkoutSetEntity?, exercise: ExerciseEntity? = null): String? {
        if (set == null || !ExerciseTrackingTypes.hasLoggedEffort(set, exercise)) return null
        val summary = ExerciseTrackingTypes.formatLoggedSet(set, "KG", exercise)
        val rirSuffix = set.rir?.let {
            val type = ExerciseTrackingTypes.resolveForSet(set, exercise)
            if (ExerciseTrackingTypes.descriptorFor(type).usesRir) " @ RIR $it" else ""
        }.orEmpty()
        return "Prev: $summary$rirSuffix"
    }
}

