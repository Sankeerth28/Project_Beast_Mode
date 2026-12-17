package com.example.core

import com.example.data.db.BeastSeedData
import com.example.data.db.ExerciseEntity
import com.example.data.db.WorkoutProgramEntity
import com.example.data.db.WorkoutTemplateEntity

/**
 * Deterministic, offline Personalized Workout Generator (Phase 5.5).
 *
 * Adapts the verified 27-exercise catalog (preserving the 6 animated 3D pilot IDs whenever
 * equipment & injury constraints permit) across:
 * - 2 to 6 training days/week
 * - Gym, Home, or Hybrid equipment setups
 * - All 7 transformation paths (Greek God, Goddess Ascension, Athlete, Foundation, Strength,
 *   Fat Loss & Recomposition, Custom)
 * - Muscle priority weighting (Balanced, Upper Body, Lower & Glutes, Core & Posture, Compounds)
 * - Injury / joint restriction exclusions and pregnancy/postpartum safety adaptations
 */
object PersonalizedWorkoutGenerator {

    const val PERSONALIZED_PROGRAM_ID = "personalized_active_plan"

    data class WorkoutGenerationRequest(
        val transformationPath: String = PersonalizationEngine.PATH_FOUNDATION,
        val primaryGoal: String = PersonalizationEngine.GOAL_GENERAL,
        val experienceLevel: String = "BEGINNER",
        val daysPerWeek: Int = 4,
        val sessionDurationMin: Int = 45,
        val trainingLocation: String = "GYM", // GYM, HOME, HYBRID
        val availableEquipmentCsv: String = "GYM_FULL",
        val musclePrioritiesCsv: String = "BALANCED",
        val injuriesRestrictionsCsv: String = "",
        val safetyFlagsCsv: String = ""
    )

    data class GeneratedWorkoutPlan(
        val program: WorkoutProgramEntity,
        val templates: List<WorkoutTemplateEntity>,
        val summary: String,
        val excludedExerciseIds: List<String>,
        val safetyNotes: List<String>,
        val requiresClinicianClearance: Boolean = false
    )

    private data class ExerciseSlotSpec(
        val exerciseId: String,
        val sets: Int,
        val repMin: Int,
        val repMax: Int,
        val restSec: Int,
        val priority: Int,
        val trackingType: String = "",
        val targetDurationSec: Int? = null
    )

    private enum class MovementSlot {
        UPPER_PUSH,
        UPPER_SHOULDER,
        UPPER_PULL_VERT,
        UPPER_PULL_HORIZ,
        REAR_DELT_POSTURE,
        ARM_BICEPS,
        ARM_TRICEPS,
        LOWER_QUAD,
        LOWER_HINGE,
        LOWER_GLUTE,
        LOWER_HAM_ISO,
        CALVES,
        CORE,
        MOBILITY
    }

    fun generatePlan(
        request: WorkoutGenerationRequest,
        catalog: List<ExerciseEntity> = BeastSeedData.exercises()
    ): GeneratedWorkoutPlan {
        val days = request.daysPerWeek.coerceIn(2, 6)
        val equipmentTokens = parseTokens(request.availableEquipmentCsv)
        val priorityTokens = parseTokens(request.musclePrioritiesCsv)
        val injuryTokens = parseTokens(request.injuriesRestrictionsCsv)
        val safetyFlags = parseTokens(request.safetyFlagsCsv)
        val isPregnancyOrPostpartum = PersonalizationEngine.FLAG_PREGNANCY in safetyFlags ||
            PersonalizationEngine.FLAG_POSTPARTUM in safetyFlags

        val isHomeOrLimited = request.trainingLocation.equals("HOME", ignoreCase = true) ||
            ("GYM_FULL" !in equipmentTokens && "MACHINES" !in equipmentTokens && "CABLES" !in equipmentTokens)

        val excluded = mutableSetOf<String>()
        val safetyNotes = mutableListOf<String>()

        // Injury-aware filtering across expanded 96-exercise catalog
        if (injuryTokens.any { it.contains("KNEE") }) {
            excluded.addAll(listOf("leg_extension", "leg_press_hack_squat", "walking_lunge", "bulgarian_split_squat", "jump_rope_conditioning"))
            safetyNotes.add("Knee-friendly filter active: deep knee-shearing quad loads and high-impact jumps excluded; hip-dominant work prioritized.")
        }
        if (injuryTokens.any { it.contains("BACK") || it.contains("SPINE") || it.contains("LUMBAR") }) {
            excluded.addAll(listOf("romanian_deadlift", "conventional_deadlift", "barbell_bent_over_row", "cable_crunch", "kettlebell_db_swing"))
            safetyNotes.add("Lower-back-friendly filter active: heavy axial hip hinges and loaded spinal flexion excluded.")
        }
        if (injuryTokens.any { it.contains("SHOULDER") || it.contains("ROTATOR") }) {
            excluded.addAll(listOf("seated_shoulder_press", "standing_barbell_ohp", "arnold_db_press", "pike_push_up", "overhead_triceps_ext", "cable_chest_fly", "chest_dips", "bench_triceps_dip"))
            safetyNotes.add("Shoulder-friendly filter active: overhead pressing, deep dips, and deep pec-stretch flies replaced with joint-friendly angles.")
        }
        if (isPregnancyOrPostpartum) {
            excluded.addAll(
                listOf(
                    "cable_crunch", "reverse_crunch", "hanging_knee_raise", "mountain_climber_controlled",
                    "jump_rope_conditioning", "conventional_deadlift", "barbell_back_squat", "barbell_front_squat",
                    "kettlebell_db_swing", "db_thruster", "chest_dips"
                )
            )
            safetyNotes.add(
                "Pregnancy/Postpartum Conservative Safety Mode: Beast Mode does NOT prescribe specialized prenatal or postpartum exercise programs. High-impact jumps, maximal axial barbell lifts, and high-intra-abdominal-pressure crunches are excluded. Follow only clinician-cleared movements, avoid Valsalva breath-holding, and log your clinician-approved plan manually."
            )
        }

        val catalogById = catalog.associateBy { it.id }

        fun isEquipmentCompatible(ex: ExerciseEntity): Boolean {
            if (!isHomeOrLimited) return true
            val eqLower = ex.equipment.lowercase()
            val hasDb = "DUMBBELLS" in equipmentTokens || "GYM_FULL" in equipmentTokens
            val hasBarbell = "BARBELL" in equipmentTokens || "GYM_FULL" in equipmentTokens
            val hasBands = "BANDS" in equipmentTokens || "GYM_FULL" in equipmentTokens
            val hasCables = "CABLES" in equipmentTokens || "GYM_FULL" in equipmentTokens
            val hasMachines = "MACHINES" in equipmentTokens || "GYM_FULL" in equipmentTokens
            return when {
                ex.loadType == "BODYWEIGHT" -> true
                ex.loadType == "BAND" || eqLower.contains("band") -> hasBands || hasCables
                eqLower.contains("dumbbell") || eqLower.contains("kettlebell") -> hasDb
                eqLower.contains("barbell") || eqLower.contains("ez-bar") || eqLower.contains("trap bar") -> hasBarbell
                eqLower.contains("cable") -> hasCables
                eqLower.contains("machine") || eqLower.contains("treadmill") || eqLower.contains("rowing") -> hasMachines
                else -> false
            }
        }

        val candidatesBySlot: Map<MovementSlot, List<String>> = mapOf(
            // Keep the 6 animated 3D pilot IDs prioritized when equipment & safety permit,
            // followed by rich Barbell, Dumbbell, Cable, Machine, Resistance Band & Bodyweight coverage.
            MovementSlot.UPPER_PUSH to listOf(
                "incline_db_press", "flat_db_bench_press", "barbell_bench_press", "flat_machine_chest_press",
                "incline_machine_press", "push_up", "band_chest_press", "incline_push_up", "pec_deck_fly", "cable_chest_fly"
            ),
            MovementSlot.UPPER_SHOULDER to listOf(
                "db_lateral_raise", "seated_shoulder_press", "standing_barbell_ohp", "arnold_db_press",
                "cable_lateral_raise", "pike_push_up", "band_pull_apart"
            ),
            MovementSlot.UPPER_PULL_VERT to listOf(
                "lat_pulldown", "pull_up", "assisted_pull_up", "band_lat_pulldown",
                "single_arm_cable_pulldown", "straight_arm_cable_pulldown", "inverted_row"
            ),
            MovementSlot.UPPER_PULL_HORIZ to listOf(
                "chest_supported_row", "single_arm_db_row", "barbell_bent_over_row", "seated_cable_row",
                "band_seated_row", "inverted_row"
            ),
            MovementSlot.REAR_DELT_POSTURE to listOf(
                "cable_face_pull", "reverse_pec_deck", "bent_over_db_rear_delt_fly", "band_pull_apart", "inverted_row"
            ),
            MovementSlot.ARM_BICEPS to listOf(
                "incline_db_curl", "hammer_curl", "ez_bar_bicep_curl", "cable_bicep_curl",
                "band_bicep_curl", "preacher_curl", "inverted_row"
            ),
            MovementSlot.ARM_TRICEPS to listOf(
                "triceps_rope_pushdown", "db_skullcrusher", "overhead_triceps_ext", "band_triceps_pushdown",
                "close_grip_push_up", "bench_triceps_dip", "incline_push_up"
            ),
            MovementSlot.LOWER_QUAD to listOf(
                "leg_press_hack_squat", "goblet_squat", "barbell_back_squat", "bulgarian_split_squat",
                "reverse_lunge", "band_squat", "bodyweight_squat", "leg_extension", "walking_lunge"
            ),
            MovementSlot.LOWER_HINGE to listOf(
                "romanian_deadlift", "db_romanian_deadlift", "trap_bar_deadlift", "single_leg_db_rdl",
                "back_extension_45", "single_leg_glute_bridge", "bodyweight_glute_bridge", "seated_leg_curl"
            ),
            MovementSlot.LOWER_GLUTE to listOf(
                "hip_thrust", "db_hip_thrust", "step_up_glute_bias", "single_leg_glute_bridge",
                "bodyweight_glute_bridge", "band_glute_kickback", "cable_glute_kickback", "machine_hip_abduction", "band_lateral_walk"
            ),
            MovementSlot.LOWER_HAM_ISO to listOf(
                "seated_leg_curl", "lying_leg_curl", "slider_hamstring_curl", "single_leg_db_rdl", "band_glute_kickback"
            ),
            MovementSlot.CALVES to listOf(
                "standing_calf_raise", "db_standing_calf_raise", "single_leg_bw_calf_raise", "seated_calf_raise"
            ),
            MovementSlot.CORE to if (isPregnancyOrPostpartum) {
                listOf("bird_dog", "dead_bug", "pallof_press", "side_plank")
            } else {
                listOf("reverse_crunch", "dead_bug", "forearm_plank", "pallof_press", "cable_crunch", "side_plank", "hanging_knee_raise", "bird_dog")
            },
            MovementSlot.MOBILITY to listOf(
                "worlds_greatest_stretch", "thoracic_open_book", "cat_cow_mobility", "hip_90_90_switches"
            )
        )

        fun pickForSlot(slot: MovementSlot, alreadyUsed: MutableSet<String>): String? {
            val pool = candidatesBySlot[slot].orEmpty()
            // 1. Compatible equipment & not excluded & not used
            val strict = pool.firstOrNull { id ->
                id !in excluded && id !in alreadyUsed && catalogById[id]?.let { isEquipmentCompatible(it) } == true
            }
            if (strict != null) {
                alreadyUsed.add(strict)
                return strict
            }
            // 2. For Home/Limited setups, prefer ANY equipment-compatible exercise from the catalog before gym machines
            if (isHomeOrLimited) {
                val anyCompatible = catalog.firstOrNull { ex ->
                    ex.id !in excluded && ex.id !in alreadyUsed && isEquipmentCompatible(ex)
                }?.id
                if (anyCompatible != null) {
                    alreadyUsed.add(anyCompatible)
                    return anyCompatible
                }
            }
            // 3. Fallback: not excluded & not used
            val fallback = pool.firstOrNull { id -> id !in excluded && id !in alreadyUsed && id in catalogById }
            if (fallback != null) {
                alreadyUsed.add(fallback)
                return fallback
            }
            return null
        }

        val isStrengthFocus = request.transformationPath == PersonalizationEngine.PATH_STRENGTH ||
            request.primaryGoal == PersonalizationEngine.GOAL_STRENGTH
        val isGoddessOrGluteFocus = request.transformationPath == PersonalizationEngine.PATH_GODDESS ||
            priorityTokens.any { it.contains("LOWER") || it.contains("GLUTE") }
        val isUpperFocus = request.transformationPath == PersonalizationEngine.PATH_GREEK_GOD ||
            priorityTokens.any { it.contains("UPPER") }

        val baseSets = when {
            request.experienceLevel.equals("BEGINNER", ignoreCase = true) -> 2
            request.sessionDurationMin <= 30 -> 2
            request.experienceLevel.equals("ADVANCED", ignoreCase = true) && request.sessionDurationMin >= 55 -> 4
            else -> 3
        }
        val maxExercisesPerDay = when {
            request.sessionDurationMin <= 25 -> 4
            request.sessionDurationMin <= 40 -> 5
            else -> 6
        }

        val (compoundMin, compoundMax, compoundRest) = if (isStrengthFocus) Triple(5, 8, 180) else Triple(6, 10, 150)
        val (isoMin, isoMax, isoRest) = if (isStrengthFocus) Triple(8, 12, 90) else Triple(10, 15, 75)

        fun buildSessionJson(slots: List<MovementSlot>): String {
            val used = mutableSetOf<String>()
            val chosen = mutableListOf<ExerciseSlotSpec>()
            slots.take(maxExercisesPerDay).forEachIndexed { idx, slot ->
                val exId = pickForSlot(slot, used) ?: return@forEachIndexed
                val ex = catalogById[exId] ?: return@forEachIndexed
                val isPriorityLower = isGoddessOrGluteFocus && slot in setOf(MovementSlot.LOWER_GLUTE, MovementSlot.LOWER_HINGE, MovementSlot.LOWER_QUAD)
                val isPriorityUpper = isUpperFocus && slot in setOf(MovementSlot.UPPER_PUSH, MovementSlot.UPPER_SHOULDER, MovementSlot.UPPER_PULL_VERT)
                val sets = (baseSets + if (isPriorityLower || isPriorityUpper) 1 else 0).coerceIn(2, 4)
                val resolvedType = ExerciseTrackingTypes.resolveForExercise(ex)
                val targetDur = ex.defaultDurationSec ?: ExerciseTrackingTypes.defaultDurationFor(exId, resolvedType)
                val usesReps = ExerciseTrackingTypes.descriptorFor(resolvedType).usesReps
                chosen.add(
                    ExerciseSlotSpec(
                        exerciseId = exId,
                        sets = sets,
                        repMin = if (!usesReps) 0 else if (ex.isCompound) compoundMin else isoMin,
                        repMax = if (!usesReps) 0 else if (ex.isCompound) compoundMax else isoMax,
                        restSec = if (ex.isCompound) compoundRest else isoRest,
                        priority = when {
                            idx < 2 -> 1
                            idx < 4 -> 2
                            else -> 3
                        },
                        trackingType = resolvedType.key,
                        targetDurationSec = if (ExerciseTrackingTypes.descriptorFor(resolvedType).usesDuration) targetDur else null
                    )
                )
            }
            return chosen.joinToString(prefix = "[", postfix = "]") { s ->
                val durPart = s.targetDurationSec?.let { ""","targetDurationSec":$it""" } ?: ""
                val typePart = if (s.trackingType.isNotBlank()) ""","trackingType":"${s.trackingType}"""" else ""
                """{"exerciseId":"${s.exerciseId}","sets":${s.sets},"repMin":${s.repMin},"repMax":${s.repMax},"restSec":${s.restSec},"priority":${s.priority}$typePart$durPart}"""
            }
        }

        // Day blueprints by weekly frequency (2..6 training days across Mon..Sun)
        data class DayPlan(
            val dow: Int,
            val title: String,
            val subtitle: String,
            val slots: List<MovementSlot>,
            val isRest: Boolean = false,
            val isOptionalCardio: Boolean = false
        )

        val fullBodyA = if (isGoddessOrGluteFocus) {
            listOf(MovementSlot.LOWER_GLUTE, MovementSlot.LOWER_QUAD, MovementSlot.UPPER_PULL_VERT, MovementSlot.UPPER_PUSH, MovementSlot.UPPER_SHOULDER, MovementSlot.CORE)
        } else {
            listOf(MovementSlot.UPPER_PUSH, MovementSlot.UPPER_PULL_VERT, MovementSlot.LOWER_QUAD, MovementSlot.UPPER_SHOULDER, MovementSlot.LOWER_HINGE, MovementSlot.CORE)
        }
        val fullBodyB = if (isGoddessOrGluteFocus) {
            listOf(MovementSlot.LOWER_HINGE, MovementSlot.LOWER_GLUTE, MovementSlot.UPPER_PULL_HORIZ, MovementSlot.UPPER_SHOULDER, MovementSlot.REAR_DELT_POSTURE, MovementSlot.CORE)
        } else {
            listOf(MovementSlot.LOWER_HINGE, MovementSlot.UPPER_PULL_HORIZ, MovementSlot.UPPER_PUSH, MovementSlot.REAR_DELT_POSTURE, MovementSlot.ARM_BICEPS, MovementSlot.ARM_TRICEPS)
        }
        val upperA = listOf(MovementSlot.UPPER_PUSH, MovementSlot.UPPER_PULL_VERT, MovementSlot.UPPER_SHOULDER, MovementSlot.UPPER_PULL_HORIZ, MovementSlot.ARM_BICEPS, MovementSlot.ARM_TRICEPS)
        val upperB = listOf(MovementSlot.UPPER_SHOULDER, MovementSlot.UPPER_PULL_HORIZ, MovementSlot.UPPER_PUSH, MovementSlot.REAR_DELT_POSTURE, MovementSlot.ARM_TRICEPS, MovementSlot.ARM_BICEPS)
        val lowerGluteA = listOf(MovementSlot.LOWER_GLUTE, MovementSlot.LOWER_QUAD, MovementSlot.LOWER_HINGE, MovementSlot.LOWER_HAM_ISO, MovementSlot.CALVES, MovementSlot.CORE)
        val lowerBalancedB = listOf(MovementSlot.LOWER_HINGE, MovementSlot.LOWER_GLUTE, MovementSlot.LOWER_QUAD, MovementSlot.CALVES, MovementSlot.CORE)
        val pushDay = listOf(MovementSlot.UPPER_PUSH, MovementSlot.UPPER_SHOULDER, MovementSlot.UPPER_PUSH, MovementSlot.UPPER_SHOULDER, MovementSlot.ARM_TRICEPS, MovementSlot.ARM_TRICEPS)
        val pullDay = listOf(MovementSlot.UPPER_PULL_VERT, MovementSlot.UPPER_PULL_HORIZ, MovementSlot.UPPER_PULL_VERT, MovementSlot.REAR_DELT_POSTURE, MovementSlot.ARM_BICEPS, MovementSlot.ARM_BICEPS)

        val weekPlans: List<DayPlan> = when (days) {
            2 -> listOf(
                DayPlan(1, "Full Body Foundation A", "Compound Strength & Core", fullBodyA),
                DayPlan(2, "Active Recovery & Steps", "Mobility & Walking", emptyList(), isRest = true),
                DayPlan(3, "Optional Zone-2 Cardio", "Low-Impact Conditioning", emptyList(), isOptionalCardio = true),
                DayPlan(4, "Full Body Foundation B", "Posterior Chain & Upper Balance", fullBodyB),
                DayPlan(5, "Active Recovery", "Stretch & Hydrate", emptyList(), isRest = true),
                DayPlan(6, "Optional Walk / Mobility", "Light Movement", emptyList(), isOptionalCardio = true),
                DayPlan(7, "Full Rest Day", "Sleep & Meal Prep", emptyList(), isRest = true)
            )
            3 -> listOf(
                DayPlan(1, "Full Body A", "Primary Compounds & Core", fullBodyA),
                DayPlan(2, "Recovery & Steps", "Light Walking & Mobility", emptyList(), isRest = true),
                DayPlan(3, "Full Body B", "Posterior Chain & Posture", fullBodyB),
                DayPlan(4, "Optional Zone-2 Cardio", "20–30 min Conditioning", emptyList(), isOptionalCardio = true),
                DayPlan(5, "Full Body C", "Glutes, Shoulders & Arms", if (isGoddessOrGluteFocus) lowerGluteA.take(3) + upperA.take(3) else fullBodyA),
                DayPlan(6, "Active Recovery", "Steps & Mobility", emptyList(), isRest = true),
                DayPlan(7, "Full Rest Day", "Recovery & Weekly Review", emptyList(), isRest = true)
            )
            4 -> listOf(
                DayPlan(1, if (isGoddessOrGluteFocus) "Lower & Glute Power" else "Upper Strength A", if (isGoddessOrGluteFocus) "Glutes, Quads & Core" else "Chest, Back & Shoulders", if (isGoddessOrGluteFocus) lowerGluteA else upperA),
                DayPlan(2, if (isGoddessOrGluteFocus) "Upper Posture & Tone" else "Lower Strength A", if (isGoddessOrGluteFocus) "Back, Shoulders & Arms" else "Quads, Hamstrings & Glutes", if (isGoddessOrGluteFocus) upperA else lowerGluteA),
                DayPlan(3, "Optional Cardio & Mobility", "Zone-2 & Joint Prep", emptyList(), isOptionalCardio = true),
                DayPlan(4, if (isGoddessOrGluteFocus) "Posterior Chain & Glutes" else "Upper Hypertrophy B", if (isGoddessOrGluteFocus) "Hinge, Glutes & Core" else "Shoulders, Mid-Back & Arms", if (isGoddessOrGluteFocus) lowerBalancedB else upperB),
                DayPlan(5, if (isGoddessOrGluteFocus) "Upper & Athletic Core" else "Lower Hypertrophy B", if (isGoddessOrGluteFocus) "Upper Balance & Core" else "Posterior Chain & Calves", if (isGoddessOrGluteFocus) upperB else lowerBalancedB),
                DayPlan(6, "Active Recovery", "Steps & Stretching", emptyList(), isRest = true),
                DayPlan(7, "Full Rest Day", "Sleep & Meal Prep", emptyList(), isRest = true)
            )
            5 -> if (isGoddessOrGluteFocus) {
                listOf(
                    DayPlan(1, "Lower & Glute Focus A", "Glutes, Quads & Hamstrings", lowerGluteA),
                    DayPlan(2, "Upper Posture & Shoulders", "Back, Delts & Arms", upperA),
                    DayPlan(3, "Lower Posterior Chain", "RDL, Glutes & Core", lowerBalancedB),
                    DayPlan(4, "Optional Cardio & Mobility", "Zone-2 & Flexibility", emptyList(), isOptionalCardio = true),
                    DayPlan(5, "Upper Balance & Sculpt", "Push, Pull & Rear Delts", upperB),
                    DayPlan(6, "Glute, Core & Athletic Finisher", "Lower Volume & Core", lowerGluteA),
                    DayPlan(7, "Full Rest Day", "Recovery & Weekly Review", emptyList(), isRest = true)
                )
            } else {
                listOf(
                    DayPlan(1, "Push Focus", "Chest, Shoulders & Triceps", pushDay),
                    DayPlan(2, "Pull Focus", "Lats, Upper Back & Biceps", pullDay),
                    DayPlan(3, "Legs & Core", "Quads, Hamstrings, Glutes & Abs", lowerGluteA),
                    DayPlan(4, "Optional Zone-2 Cardio", "Mobility & Core", emptyList(), isOptionalCardio = true),
                    DayPlan(5, "Upper Balance", "Press, Row, Delts & Arms", upperA),
                    DayPlan(6, "Lower & Aesthetics", "Posterior Chain, Glutes & Calves", lowerBalancedB),
                    DayPlan(7, "Full Rest Day", "Recovery & Weekly Review", emptyList(), isRest = true)
                )
            }
            else -> listOf(
                DayPlan(1, "Push A", "Chest, Shoulders & Triceps", pushDay),
                DayPlan(2, "Pull A", "Lats, Upper Back & Biceps", pullDay),
                DayPlan(3, "Legs & Glutes A", "Quads, Glutes & Core", lowerGluteA),
                DayPlan(4, "Push / Upper B", "Shoulders, Upper Chest & Triceps", upperB),
                DayPlan(5, "Pull / Posture B", "Back Thickness, Rear Delts & Biceps", pullDay),
                DayPlan(6, "Legs & Posterior B", "Hamstrings, Glutes & Calves", lowerBalancedB),
                DayPlan(7, "Full Rest Day", "Sleep, Steps & Weekly Review", emptyList(), isRest = true)
            )
        }

        val pathLabel = PersonalizationEngine.allTransformationPaths
            .firstOrNull { it.first == request.transformationPath }?.second ?: "Custom Transformation"
        val locLabel = when (request.trainingLocation.uppercase()) {
            "HOME" -> "Home"
            "HYBRID" -> "Hybrid"
            else -> "Gym"
        }

        val program = WorkoutProgramEntity(
            id = PERSONALIZED_PROGRAM_ID,
            name = "$pathLabel • ${days}d ($locLabel)",
            daysPerWeek = days,
            description = "Personalized ${days}-day $locLabel blueprint for $pathLabel (${request.primaryGoal.replace('_', ' ').lowercase()}). Supports Beast, Busy, and Survival modes."
        )

        val templates = weekPlans.map { dp ->
            WorkoutTemplateEntity(
                id = "${PERSONALIZED_PROGRAM_ID}_day_${dp.dow}",
                programId = PERSONALIZED_PROGRAM_ID,
                dayOfWeek = dp.dow,
                title = dp.title,
                subtitle = dp.subtitle,
                exercisesJson = if (dp.slots.isEmpty()) "[]" else buildSessionJson(dp.slots),
                isRestDay = dp.isRest,
                isOptionalCardio = dp.isOptionalCardio
            )
        }

        val summary = buildString {
            append("Generated $days-day $pathLabel split ($locLabel, ~${request.sessionDurationMin} min/session). ")
            if (isHomeOrLimited) {
                append("Adapted for home/limited equipment; check exercise alternatives for dumbbell/band swaps. ")
            }
            if (excluded.isNotEmpty()) {
                append("${excluded.size} exercise(s) automatically filtered for joint/safety preferences.")
            }
        }

        return GeneratedWorkoutPlan(
            program = program,
            templates = templates,
            summary = summary.trim(),
            excludedExerciseIds = excluded.toList().sorted(),
            safetyNotes = safetyNotes,
            requiresClinicianClearance = isPregnancyOrPostpartum
        )
    }

    private fun parseTokens(csv: String): Set<String> =
        csv.split(",").map { it.trim().uppercase() }.filter { it.isNotBlank() }.toSet()
}
