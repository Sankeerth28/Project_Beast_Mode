package com.example.core

import com.example.core.BeastGuardianSafetyEngine.BodyMapRegion
import com.example.core.PrepRecoveryCatalog.MovementCategory
import com.example.core.PrepRecoveryCatalog.PrepRecoveryMovement
import com.example.data.db.BodyDiscomfortReportEntity
import com.example.data.db.ExerciseEntity
import com.example.data.db.UserPersonalizationProfileEntity
import com.example.data.db.WorkoutSetEntity
import kotlin.math.max
import kotlin.math.round

/**
 * Phase 5.8F Stage F2 — PRIME Personalized Warm-Up Engine & Intelligent Ramp-Up Set Calculator.
 *
 * Guarantees:
 * - Generates tailored 5–10 minute pre-workout preparation (General Prep -> Dynamic Mobility ->
 *   Targeted Low-Fatigue Activation -> Movement Rehearsal) driven strictly by planned exercises,
 *   muscles, equipment, gym/home setting, experience, available time, and reported soreness/restrictions.
 * - NEVER assigns different warm-up routines based solely on gender identity or character appearance.
 * - Strictly filters out movements that stress reported painful or clinician-restricted body regions.
 * - Ramp-up sets are dynamically calculated ONLY from confirmed working load / history & equipment
 *   increments, NEVER taken to failure, and ALWAYS persisted with `isWarmup = true` so they NEVER
 *   pollute PRs, hypertrophy working-set counts, progressive overload, XP, or achievements.
 */
object PrimeWarmupEngine {

    enum class WorkoutSplitPattern(val label: String) {
        PUSH("Push"),
        PULL("Pull"),
        LEGS("Legs"),
        UPPER("Upper Body"),
        LOWER("Lower Body"),
        FULL_BODY("Full Body"),
        CARDIO_CONDITIONING("Cardio & Conditioning"),
        MOBILITY("Mobility & Recovery")
    }

    data class WarmupStep(
        val movement: PrepRecoveryMovement,
        val subPhase: String, // "1. General Prep", "2. Dynamic Mobility", "3. Targeted Activation", "4. Movement Rehearsal"
        val prescribedDurationSec: Int,
        val prescribedCue: String
    )

    data class WarmupPlan(
        val splitPattern: WorkoutSplitPattern,
        val environmentLabel: String, // "Gym", "Home", "Bands", "Bodyweight"
        val estimatedMinutes: Int,
        val steps: List<WarmupStep>,
        val excludedForSafetyCount: Int,
        val safetyAdaptationNote: String?,
        val rationaleSummary: String
    )

    data class RampUpSetSpec(
        val setNumber: Int,
        val loadKg: Double?, // null when bodyweight / insufficient history
        val reps: Int,
        val restSec: Int,
        val intensityCue: String,
        val percentOfWorking: Int?
    )

    data class RampUpPlan(
        val exerciseId: String,
        val exerciseName: String,
        val plannedWorkingWeightKg: Double?,
        val sets: List<RampUpSetSpec>,
        val infoNote: String
    )

    /** Infers the anatomical workout pattern purely from planned exercises (never from gender). */
    fun inferSplitPattern(plannedExercises: List<ExerciseEntity>, workoutTitle: String = ""): WorkoutSplitPattern {
        val title = workoutTitle.lowercase()
        val muscles = plannedExercises.map { it.primaryMuscle.lowercase() }
        val hasPush = muscles.any { it.contains("chest") || it.contains("shoulder") || it.contains("tricep") }
        val hasPull = muscles.any { it.contains("back") || it.contains("lat") || it.contains("bicep") }
        val hasLegs = muscles.any { it.contains("quad") || it.contains("hamstring") || it.contains("glute") || it.contains("leg") || it.contains("calf") }
        val allMobility = plannedExercises.isNotEmpty() && muscles.all { it.contains("mobility") || it.contains("core") }
        val allCardio = plannedExercises.isNotEmpty() && muscles.all { it.contains("conditioning") || it.contains("cardio") }

        return when {
            title.contains("mobility") || title.contains("recovery") || allMobility -> WorkoutSplitPattern.MOBILITY
            title.contains("cardio") || title.contains("conditioning") || allCardio -> WorkoutSplitPattern.CARDIO_CONDITIONING
            title.contains("push") || (hasPush && !hasPull && !hasLegs) -> WorkoutSplitPattern.PUSH
            title.contains("pull") || (hasPull && !hasPush && !hasLegs) -> WorkoutSplitPattern.PULL
            title.contains("leg") || (hasLegs && !hasPush && !hasPull) -> WorkoutSplitPattern.LEGS
            title.contains("lower") -> WorkoutSplitPattern.LOWER
            title.contains("upper") || (hasPush && hasPull && !hasLegs) -> WorkoutSplitPattern.UPPER
            else -> WorkoutSplitPattern.FULL_BODY
        }
    }

    /**
     * Generates a personalized 5–10 minute PRIME warm-up tailored to today's actual workout,
     * equipment, setting, available minutes, experience, and Guardian discomfort/restrictions.
     *
     * Explicitly ignores `genderIdentity` and `characterAppearanceStyle` so two users with the
     * same training inputs receive identical biomechanically sound preparation.
     */
    fun generateWarmupPlan(
        plannedExercises: List<ExerciseEntity>,
        workoutTitle: String = "",
        availableTotalSessionMin: Int = 45,
        profile: UserPersonalizationProfileEntity? = null,
        activeDiscomfortReports: List<BodyDiscomfortReportEntity> = emptyList(),
        hasBandsOverride: Boolean? = null
    ): WarmupPlan {
        val split = inferSplitPattern(plannedExercises, workoutTitle)
        val location = profile?.trainingLocation?.uppercase() ?: "GYM"
        val equipCsv = profile?.availableEquipmentCsv?.uppercase() ?: "GYM_FULL"
        val hasBands = hasBandsOverride ?: (equipCsv.contains("BAND") || equipCsv.contains("GYM_FULL") || location == "GYM")
        val envLabel = when {
            location == "HOME" && equipCsv.contains("BODYWEIGHT") && !hasBands -> "Home Bodyweight"
            location == "HOME" && hasBands -> "Home + Bands"
            location == "HOME" -> "Home"
            else -> "Gym"
        }

        // Regions with reported PAIN or CLINICIAN_RESTRICTION must be excluded from warm-up stress
        val blockedRegions = activeDiscomfortReports
            .filter { it.isActive && (it.reportKind == "PAIN" || it.reportKind == "CLINICIAN_RESTRICTION" || it.isClinicianRestriction) }
            .mapNotNull { BodyMapRegion.fromKey(it.bodyRegion) }
            .toSet()

        val compactBudget = availableTotalSessionMin <= 30
        val desiredIds = mutableListOf<Pair<String, String>>() // (movementId, subPhase)

        // Step 1: General Prep
        desiredIds.add("warmup_gentle_march_flow" to "1. General Prep")

        // Step 2 & 3: Split-specific Dynamic Mobility + Targeted Activation
        when (split) {
            WorkoutSplitPattern.PUSH -> {
                desiredIds.add("warmup_arm_circles" to "2. Dynamic Mobility")
                desiredIds.add("warmup_shoulder_cars" to "2. Dynamic Mobility")
                desiredIds.add("warmup_scapular_slides" to "2. Dynamic Mobility")
                if (!compactBudget) desiredIds.add("warmup_wrist_mobility" to "2. Dynamic Mobility")
                desiredIds.add("activation_scapular_pushup" to "3. Targeted Activation")
                if (hasBands) {
                    desiredIds.add("band_pull_apart" to "3. Targeted Activation")
                    desiredIds.add("activation_band_ext_rotation" to "3. Targeted Activation")
                }
            }
            WorkoutSplitPattern.PULL -> {
                desiredIds.add("warmup_arm_circles" to "2. Dynamic Mobility")
                desiredIds.add("warmup_scapular_slides" to "2. Dynamic Mobility")
                desiredIds.add("thoracic_open_book" to "2. Dynamic Mobility")
                if (hasBands) {
                    desiredIds.add("band_pull_apart" to "3. Targeted Activation")
                    desiredIds.add("activation_band_ext_rotation" to "3. Targeted Activation")
                } else {
                    desiredIds.add("bird_dog" to "3. Targeted Activation")
                }
                if (!compactBudget) desiredIds.add("dead_bug" to "3. Targeted Activation")
            }
            WorkoutSplitPattern.LEGS, WorkoutSplitPattern.LOWER -> {
                desiredIds.add("warmup_hip_circles" to "2. Dynamic Mobility")
                desiredIds.add("warmup_leg_swings_fb" to "2. Dynamic Mobility")
                if (!compactBudget) desiredIds.add("warmup_leg_swings_lat" to "2. Dynamic Mobility")
                desiredIds.add("warmup_ankle_mobility" to "2. Dynamic Mobility")
                desiredIds.add("bodyweight_glute_bridge" to "3. Targeted Activation")
                if (hasBands) desiredIds.add("band_lateral_walk" to "3. Targeted Activation")
                desiredIds.add("bodyweight_squat" to "4. Movement Rehearsal")
            }
            WorkoutSplitPattern.UPPER -> {
                desiredIds.add("warmup_arm_circles" to "2. Dynamic Mobility")
                desiredIds.add("warmup_shoulder_cars" to "2. Dynamic Mobility")
                desiredIds.add("thoracic_open_book" to "2. Dynamic Mobility")
                desiredIds.add("activation_scapular_pushup" to "3. Targeted Activation")
                if (hasBands) desiredIds.add("band_pull_apart" to "3. Targeted Activation")
                if (!compactBudget) desiredIds.add("warmup_wrist_mobility" to "2. Dynamic Mobility")
            }
            WorkoutSplitPattern.FULL_BODY -> {
                desiredIds.add("warmup_arm_circles" to "2. Dynamic Mobility")
                desiredIds.add("warmup_hip_circles" to "2. Dynamic Mobility")
                desiredIds.add("warmup_ankle_mobility" to "2. Dynamic Mobility")
                desiredIds.add("bodyweight_glute_bridge" to "3. Targeted Activation")
                if (hasBands) desiredIds.add("band_pull_apart" to "3. Targeted Activation") else desiredIds.add("bird_dog" to "3. Targeted Activation")
                desiredIds.add("bodyweight_squat" to "4. Movement Rehearsal")
            }
            WorkoutSplitPattern.CARDIO_CONDITIONING -> {
                desiredIds.add("warmup_marching_knee_lifts" to "2. Dynamic Mobility")
                desiredIds.add("warmup_ankle_mobility" to "2. Dynamic Mobility")
                desiredIds.add("warmup_hip_circles" to "2. Dynamic Mobility")
                desiredIds.add("warmup_leg_swings_fb" to "2. Dynamic Mobility")
                if (!compactBudget) desiredIds.add("bodyweight_glute_bridge" to "3. Targeted Activation")
            }
            WorkoutSplitPattern.MOBILITY -> {
                desiredIds.add("cat_cow_mobility" to "2. Dynamic Mobility")
                desiredIds.add("thoracic_open_book" to "2. Dynamic Mobility")
                desiredIds.add("hip_90_90_switches" to "2. Dynamic Mobility")
                desiredIds.add("warmup_ankle_mobility" to "2. Dynamic Mobility")
                desiredIds.add("recovery_box_breathing" to "3. Targeted Activation")
            }
        }

        // Filter out movements incompatible with equipment or blocked by reported pain/restrictions
        var excludedCount = 0
        val steps = mutableListOf<WarmupStep>()
        val seenIds = HashSet<String>()
        desiredIds.forEach { (id, phase) ->
            if (!seenIds.add(id)) return@forEach
            val mov = PrepRecoveryCatalog.byId[id] ?: return@forEach
            if (mov.requiredEquipment == "BANDS" && !hasBands) return@forEach
            if (blockedRegions.isNotEmpty() && mov.loadedRegions.any { it in blockedRegions }) {
                excludedCount++
                return@forEach
            }
            steps.add(
                WarmupStep(
                    movement = mov,
                    subPhase = phase,
                    prescribedDurationSec = if (compactBudget) (mov.defaultDurationSec * 0.8).toInt().coerceAtLeast(25) else mov.defaultDurationSec,
                    prescribedCue = mov.defaultRepsLabel
                )
            )
        }

        // Always keep at least calm breathing if nearly everything was filtered for safety
        if (steps.isEmpty()) {
            PrepRecoveryCatalog.byId["recovery_box_breathing"]?.let { breath ->
                steps.add(WarmupStep(breath, "1. General Prep", 60, "60s gentle breathing"))
            }
        }

        val totalSec = steps.sumOf { it.prescribedDurationSec }
        val estMin = ((totalSec + 59) / 60).coerceIn(5, 10)
        val safetyNote = if (excludedCount > 0) {
            "Beast Guardian filtered out $excludedCount warm-up movement(s) overlapping your reported pain or clinician restriction."
        } else null

        val rationale = "${split.label} preparation ($envLabel) • ${steps.size} low-fatigue movements tailored to today's planned muscles."
        return WarmupPlan(
            splitPattern = split,
            environmentLabel = envLabel,
            estimatedMinutes = estMin,
            steps = steps,
            excludedForSafetyCount = excludedCount,
            safetyAdaptationNote = safetyNote,
            rationaleSummary = rationale
        )
    }

    /**
     * Dynamically generates exercise-specific ramp-up warm-up sets before demanding working sets.
     *
     * Rules:
     * - Uses confirmed target working weight or recent historical working weight.
     * - NEVER invents heavy load percentages when working weight is unknown/missing or exercise is bodyweight.
     * - Respects barbell base weight (20 kg standard / configurable 15 kg) and practical plate/dumbbell increments.
     * - Keeps reps low and crisp (never near failure; rest 45–90 s).
     */
    fun generateRampUpSets(
        exercise: ExerciseEntity,
        plannedWorkingWeightKg: Double?,
        experienceLevel: String = "INTERMEDIATE",
        barbellBaseKg: Double = 20.0,
        hasActiveSorenessOrCaution: Boolean = false
    ): RampUpPlan {
        val loadType = exercise.loadType.uppercase()
        if (loadType == "BODYWEIGHT" || plannedWorkingWeightKg == null || plannedWorkingWeightKg <= 0.0) {
            return RampUpPlan(
                exerciseId = exercise.id,
                exerciseName = exercise.name,
                plannedWorkingWeightKg = null,
                sets = listOf(
                    RampUpSetSpec(
                        setNumber = 1,
                        loadKg = null,
                        reps = 6,
                        restSec = 45,
                        intensityCue = "Unloaded technique rehearsal (zero fatigue)",
                        percentOfWorking = null
                    )
                ),
                infoNote = "No confirmed external working load yet — start with 1 easy technique rehearsal set and add load conservatively."
            )
        }

        val increment = when {
            loadType.contains("BARBELL") -> 2.5
            loadType.contains("DUMBBELL") -> 2.0
            else -> 2.5
        }
        val minLoad = if (loadType.contains("BARBELL")) barbellBaseKg else increment

        fun roundToIncrement(raw: Double): Double {
            val snapped = round(raw / increment) * increment
            return max(minLoad, snapped).coerceAtMost(plannedWorkingWeightKg - increment).coerceAtLeast(minLoad)
        }

        val isHeavyCompound = exercise.isCompound && plannedWorkingWeightKg >= (if (loadType.contains("BARBELL")) 40.0 else 16.0)
        val isBeginner = experienceLevel.equals("BEGINNER", ignoreCase = true)

        val specs = mutableListOf<RampUpSetSpec>()
        if (isHeavyCompound) {
            // 3-step progressive ramp-up (or 4-step for heavy loads >= 80 kg barbell)
            val step1Load = if (loadType.contains("BARBELL")) barbellBaseKg else roundToIncrement(plannedWorkingWeightKg * 0.45)
            specs.add(RampUpSetSpec(1, step1Load, if (hasActiveSorenessOrCaution) 6 else 8, 45, "Groove pattern — crisp & easy", 45))

            val step2Load = roundToIncrement(plannedWorkingWeightKg * 0.65)
            if (step2Load > step1Load) {
                specs.add(RampUpSetSpec(specs.size + 1, step2Load, 5, 60, "Moderate prep — smooth tempo", 65))
            }

            if (!isBeginner && plannedWorkingWeightKg >= 80.0 && loadType.contains("BARBELL")) {
                val step3Load = roundToIncrement(plannedWorkingWeightKg * 0.80)
                if (step3Load > (specs.lastOrNull()?.loadKg ?: 0.0)) {
                    specs.add(RampUpSetSpec(specs.size + 1, step3Load, 3, 75, "Potentiation primer — 3 fast crisp reps", 80))
                }
            }

            val finalPrimerPct = if (isBeginner || hasActiveSorenessOrCaution) 80 else 85
            val finalLoad = roundToIncrement(plannedWorkingWeightKg * (finalPrimerPct / 100.0))
            if (finalLoad > (specs.lastOrNull()?.loadKg ?: 0.0) && finalLoad < plannedWorkingWeightKg) {
                specs.add(RampUpSetSpec(specs.size + 1, finalLoad, 2, 90, "Final primer — zero fatigue (RIR 5+)", finalPrimerPct))
            }
        } else {
            // 1–2 concise warm-up sets for accessories or lighter loads
            val w1 = roundToIncrement(plannedWorkingWeightKg * 0.55)
            specs.add(RampUpSetSpec(1, w1, 6, 45, "Light feeler set — smooth range", 55))
            if (plannedWorkingWeightKg >= increment * 4) {
                val w2 = roundToIncrement(plannedWorkingWeightKg * 0.78)
                if (w2 > w1 && w2 < plannedWorkingWeightKg) {
                    specs.add(RampUpSetSpec(2, w2, 3, 60, "Primer set — stop well before fatigue", 78))
                }
            }
        }

        return RampUpPlan(
            exerciseId = exercise.id,
            exerciseName = exercise.name,
            plannedWorkingWeightKg = plannedWorkingWeightKg,
            sets = specs,
            infoNote = "Warm-up ramp-up sets are stored separately (isWarmup = true) and excluded from PRs, working volume, progressive overload, XP, and achievements."
        )
    }

    /** Converts generated ramp-up specs into Room WorkoutSetEntity rows strictly tagged `isWarmup = true`. */
    fun toWarmupSetEntities(
        sessionId: Long,
        exercise: ExerciseEntity,
        exerciseOrder: Int,
        plan: RampUpPlan
    ): List<WorkoutSetEntity> = plan.sets.map { spec ->
        WorkoutSetEntity(
            sessionId = sessionId,
            exerciseId = exercise.id,
            exerciseName = exercise.name,
            primaryMuscle = exercise.primaryMuscle,
            loadType = exercise.loadType,
            exerciseOrder = exerciseOrder,
            setNumber = spec.setNumber,
            isWarmup = true,
            targetRepMin = spec.reps,
            targetRepMax = spec.reps,
            weightKg = spec.loadKg ?: 0.0,
            reps = spec.reps,
            rir = 5,
            isCompleted = false,
            isPr = false,
            notes = "Ramp-Up: ${spec.intensityCue}"
        )
    }

    /**
     * Pure invariant helper ensuring working-set statistics strictly exclude `isWarmup = true` sets.
     */
    fun computeWorkingOnlyStats(sets: List<WorkoutSetEntity>): Triple<Int, Int, Double> {
        val working = sets.filter { it.isCompleted && !it.isWarmup }
        val workingSetCount = working.size
        val workingReps = working.sumOf { it.reps }
        val workingVolume = working.sumOf { set ->
            val multiplier = if (set.loadType.equals("DUMBBELL_PER_HAND", ignoreCase = true)) 2.0 else 1.0
            set.weightKg * multiplier * set.reps
        }
        return Triple(workingSetCount, workingReps, workingVolume)
    }
}
