package com.example.core

import com.example.data.db.ExerciseEntity
import com.example.data.db.WorkoutSetEntity
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Phase 6.3A — Authoritative Exercise Tracking Type taxonomy.
 *
 * Covers all 13 movement measurement categories across the 123 exercises/movements
 * in BeastSeedData (27), UniversalExerciseCatalog (69), and PrepRecoveryCatalog (27 unique + 12 shared),
 * plus custom user exercises.
 */
enum class ExerciseTrackingType(
    val key: String,
    val displayName: String,
    val shortLabel: String
) {
    WEIGHTED_STRENGTH("WEIGHTED_STRENGTH", "Weighted Strength", "Wt × Reps"),
    INDEPENDENT_WEIGHTS("INDEPENDENT_WEIGHTS", "Independent Weights (Per Hand)", "Per-Hand × Reps"),
    BODYWEIGHT_REPS("BODYWEIGHT_REPS", "Bodyweight Repetitions", "BW Reps"),
    ISOMETRIC_HOLD("ISOMETRIC_HOLD", "Isometric Hold", "Hold Timer"),
    UNILATERAL_REPS("UNILATERAL_REPS", "Unilateral Repetitions (L/R)", "L/R Reps"),
    UNILATERAL_TIMED("UNILATERAL_TIMED", "Unilateral Timed (L/R)", "L/R Timer"),
    STATIC_STRETCH("STATIC_STRETCH", "Static Stretching", "Stretch Hold"),
    DYNAMIC_MOBILITY("DYNAMIC_MOBILITY", "Dynamic Mobility", "Mobility"),
    CARDIO_DURATION_DISTANCE("CARDIO_DURATION_DISTANCE", "Cardiovascular Training", "Cardio"),
    LOADED_CARRY("LOADED_CARRY", "Loaded Carry", "Carry Wt × Dist/Time"),
    RESISTANCE_BAND("RESISTANCE_BAND", "Resistance Band", "Band + Reps"),
    BREATHING_RECOVERY("BREATHING_RECOVERY", "Breathing & Recovery", "Breath / Recov"),
    CONDITIONING("CONDITIONING", "Conditioning & Intervals", "Rounds / Timer");

    companion object {
        fun fromKey(raw: String?): ExerciseTrackingType? =
            entries.firstOrNull { it.key.equals(raw?.trim(), ignoreCase = true) }
    }
}

enum class ExerciseTimerMode(val key: String, val label: String) {
    COUNTDOWN("COUNTDOWN", "Countdown"),
    COUNTUP("COUNTUP", "Stopwatch")
}

enum class BodySide(val key: String, val shortLabel: String, val fullLabel: String) {
    NONE("NONE", "—", "Bilateral"),
    LEFT("LEFT", "L", "Left"),
    RIGHT("RIGHT", "R", "Right"),
    ALTERNATING("ALTERNATING", "ALT", "Alternating L/R"),
    BOTH("BOTH", "L+R", "Both Sides (L & R)");

    val label: String get() = shortLabel

    companion object {
        fun fromKey(raw: String?): BodySide =
            entries.firstOrNull { it.key.equals(raw?.trim(), ignoreCase = true) } ?: NONE
    }
}

enum class BandTensionLevel(val key: String, val label: String, val equivalentKgApprox: Double?) {
    LIGHT("LIGHT", "Light (Yellow)", 5.0),
    MEDIUM("MEDIUM", "Medium (Red)", 10.0),
    HEAVY("HEAVY", "Heavy (Green)", 16.0),
    X_HEAVY("X_HEAVY", "X-Heavy (Blue/Black)", 24.0),
    XX_HEAVY("XX_HEAVY", "XX-Heavy (Monster)", 35.0);

    companion object {
        fun fromKey(raw: String?): BandTensionLevel? =
            entries.firstOrNull {
                it.key.equals(raw?.trim(), ignoreCase = true) ||
                    it.label.equals(raw?.trim(), ignoreCase = true)
            }
    }
}

enum class PrMetricKind(val dbKey: String, val displayName: String, val unitLabel: String) {
    ESTIMATED_1RM("ESTIMATED_1RM", "Estimated 1RM", "kg"),
    WEIGHT("WEIGHT", "Max Load", "kg"),
    MAX_HOLD_SEC("MAX_HOLD_SEC", "Best Hold Time", "s"),
    MAX_REPS("MAX_REPS", "Max Reps", "reps"),
    BEST_DISTANCE_M("BEST_DISTANCE_M", "Best Distance", "m"),
    BEST_CARRY_SCORE("BEST_CARRY_SCORE", "Best Carry Work", "kg·m"),
    NONE("NONE", "No Competitive PR", "");

    val displayLabel: String get() = displayName
}

data class TrackingTypeDescriptor(
    val type: ExerciseTrackingType,
    val usesWeight: Boolean,
    val weightPerHand: Boolean = false,
    val weightIsAddedOrAssistanceOptional: Boolean = false,
    val usesReps: Boolean,
    val repsOptional: Boolean = false,
    val usesDuration: Boolean,
    val durationIsPrimary: Boolean = false,
    val supportsTimer: Boolean,
    val defaultTimerMode: ExerciseTimerMode = ExerciseTimerMode.COUNTDOWN,
    val defaultTargetDurationSec: Int? = null,
    val usesDistance: Boolean = false,
    val usesSpeedIncline: Boolean = false,
    val usesBandTension: Boolean = false,
    val usesRoundsWorkRest: Boolean = false,
    val usesBreathingCycles: Boolean = false,
    val supportsUnilateralSide: Boolean = false,
    val supportsTonnage: Boolean = false,
    val supports1Rm: Boolean = false,
    val primaryPrKind: PrMetricKind = PrMetricKind.NONE
) {
    val displayName: String get() = type.displayName
    val shortBadge: String get() = type.shortLabel
    val usesRir: Boolean
        get() = usesReps && type in setOf(
            ExerciseTrackingType.WEIGHTED_STRENGTH,
            ExerciseTrackingType.INDEPENDENT_WEIGHTS,
            ExerciseTrackingType.BODYWEIGHT_REPS,
            ExerciseTrackingType.UNILATERAL_REPS
        )
    val progressionRuleLabel: String
        get() = when (type) {
            ExerciseTrackingType.WEIGHTED_STRENGTH -> "Double progression (reps → load)"
            ExerciseTrackingType.INDEPENDENT_WEIGHTS -> "Per-hand load + reps progression"
            ExerciseTrackingType.BODYWEIGHT_REPS -> "Reps → added load progression"
            ExerciseTrackingType.ISOMETRIC_HOLD -> "Hold duration progression"
            ExerciseTrackingType.UNILATERAL_REPS -> "L/R balanced reps & load"
            ExerciseTrackingType.UNILATERAL_TIMED -> "L/R hold duration progression"
            ExerciseTrackingType.STATIC_STRETCH -> "Relaxed hold consistency"
            ExerciseTrackingType.DYNAMIC_MOBILITY -> "Controlled flow & ROM"
            ExerciseTrackingType.CARDIO_DURATION_DISTANCE -> "Duration, distance & pace"
            ExerciseTrackingType.LOADED_CARRY -> "Load × carry distance/time"
            ExerciseTrackingType.RESISTANCE_BAND -> "Band tension + clean reps"
            ExerciseTrackingType.BREATHING_RECOVERY -> "Slow cadence & recovery duration"
            ExerciseTrackingType.CONDITIONING -> "Rounds & interval density"
        }
}

data class ExerciseTrackingManifestEntry(
    val id: String,
    val name: String,
    val sourceCatalog: String, // BEAST_SEED, UNIVERSAL_69, PREP_RECOVERY
    val primaryMuscle: String,
    val legacyLoadType: String,
    val trackingType: ExerciseTrackingType,
    val isUnilateral: Boolean = false,
    val defaultDurationSec: Int? = null,
    val defaultRepMin: Int = 8,
    val defaultRepMax: Int = 12,
    val defaultSide: BodySide = BodySide.NONE,
    val notes: String = ""
)

data class TargetSummarySpec(
    val trackingType: ExerciseTrackingType,
    val targetRepMin: Int = 8,
    val targetRepMax: Int = 12,
    val targetDurationSec: Int? = null,
    val targetDistanceMeters: Double? = null,
    val isUnilateral: Boolean = false
)

object ExerciseTrackingTypes {

    val descriptors: Map<ExerciseTrackingType, TrackingTypeDescriptor> = mapOf(
        ExerciseTrackingType.WEIGHTED_STRENGTH to TrackingTypeDescriptor(
            type = ExerciseTrackingType.WEIGHTED_STRENGTH,
            usesWeight = true,
            usesReps = true,
            usesDuration = false,
            supportsTimer = false,
            supportsTonnage = true,
            supports1Rm = true,
            primaryPrKind = PrMetricKind.ESTIMATED_1RM
        ),
        ExerciseTrackingType.INDEPENDENT_WEIGHTS to TrackingTypeDescriptor(
            type = ExerciseTrackingType.INDEPENDENT_WEIGHTS,
            usesWeight = true,
            weightPerHand = true,
            usesReps = true,
            usesDuration = false,
            supportsTimer = false,
            supportsTonnage = true,
            supports1Rm = true,
            primaryPrKind = PrMetricKind.ESTIMATED_1RM
        ),
        ExerciseTrackingType.BODYWEIGHT_REPS to TrackingTypeDescriptor(
            type = ExerciseTrackingType.BODYWEIGHT_REPS,
            usesWeight = true,
            weightIsAddedOrAssistanceOptional = true,
            usesReps = true,
            usesDuration = false,
            supportsTimer = false,
            supportsTonnage = false,
            supports1Rm = false,
            primaryPrKind = PrMetricKind.MAX_REPS
        ),
        ExerciseTrackingType.ISOMETRIC_HOLD to TrackingTypeDescriptor(
            type = ExerciseTrackingType.ISOMETRIC_HOLD,
            usesWeight = false,
            weightIsAddedOrAssistanceOptional = true,
            usesReps = false,
            usesDuration = true,
            durationIsPrimary = true,
            supportsTimer = true,
            defaultTimerMode = ExerciseTimerMode.COUNTDOWN,
            defaultTargetDurationSec = 45,
            supportsTonnage = false,
            supports1Rm = false,
            primaryPrKind = PrMetricKind.MAX_HOLD_SEC
        ),
        ExerciseTrackingType.UNILATERAL_REPS to TrackingTypeDescriptor(
            type = ExerciseTrackingType.UNILATERAL_REPS,
            usesWeight = true,
            weightIsAddedOrAssistanceOptional = false,
            usesReps = true,
            usesDuration = false,
            supportsTimer = false,
            supportsUnilateralSide = true,
            supportsTonnage = true,
            supports1Rm = false,
            primaryPrKind = PrMetricKind.WEIGHT
        ),
        ExerciseTrackingType.UNILATERAL_TIMED to TrackingTypeDescriptor(
            type = ExerciseTrackingType.UNILATERAL_TIMED,
            usesWeight = false,
            usesReps = false,
            usesDuration = true,
            durationIsPrimary = true,
            supportsTimer = true,
            defaultTimerMode = ExerciseTimerMode.COUNTDOWN,
            defaultTargetDurationSec = 30,
            supportsUnilateralSide = true,
            supportsTonnage = false,
            supports1Rm = false,
            primaryPrKind = PrMetricKind.MAX_HOLD_SEC
        ),
        ExerciseTrackingType.STATIC_STRETCH to TrackingTypeDescriptor(
            type = ExerciseTrackingType.STATIC_STRETCH,
            usesWeight = false,
            usesReps = false,
            usesDuration = true,
            durationIsPrimary = true,
            supportsTimer = true,
            defaultTimerMode = ExerciseTimerMode.COUNTDOWN,
            defaultTargetDurationSec = 30,
            supportsUnilateralSide = true,
            supportsTonnage = false,
            supports1Rm = false,
            primaryPrKind = PrMetricKind.NONE
        ),
        ExerciseTrackingType.DYNAMIC_MOBILITY to TrackingTypeDescriptor(
            type = ExerciseTrackingType.DYNAMIC_MOBILITY,
            usesWeight = false,
            usesReps = true,
            repsOptional = true,
            usesDuration = true,
            durationIsPrimary = true,
            supportsTimer = true,
            defaultTimerMode = ExerciseTimerMode.COUNTDOWN,
            defaultTargetDurationSec = 45,
            supportsUnilateralSide = true,
            supportsTonnage = false,
            supports1Rm = false,
            primaryPrKind = PrMetricKind.NONE
        ),
        ExerciseTrackingType.CARDIO_DURATION_DISTANCE to TrackingTypeDescriptor(
            type = ExerciseTrackingType.CARDIO_DURATION_DISTANCE,
            usesWeight = false,
            usesReps = false,
            usesDuration = true,
            durationIsPrimary = true,
            supportsTimer = true,
            defaultTimerMode = ExerciseTimerMode.COUNTUP,
            defaultTargetDurationSec = 900,
            usesDistance = true,
            usesSpeedIncline = true,
            supportsTonnage = false,
            supports1Rm = false,
            primaryPrKind = PrMetricKind.BEST_DISTANCE_M
        ),
        ExerciseTrackingType.LOADED_CARRY to TrackingTypeDescriptor(
            type = ExerciseTrackingType.LOADED_CARRY,
            usesWeight = true,
            weightPerHand = true,
            usesReps = false,
            usesDuration = true,
            durationIsPrimary = false,
            supportsTimer = true,
            defaultTimerMode = ExerciseTimerMode.COUNTUP,
            defaultTargetDurationSec = 40,
            usesDistance = true,
            supportsTonnage = false,
            supports1Rm = false,
            primaryPrKind = PrMetricKind.BEST_CARRY_SCORE
        ),
        ExerciseTrackingType.RESISTANCE_BAND to TrackingTypeDescriptor(
            type = ExerciseTrackingType.RESISTANCE_BAND,
            usesWeight = false,
            usesReps = true,
            usesDuration = true,
            durationIsPrimary = false,
            supportsTimer = false,
            usesBandTension = true,
            supportsUnilateralSide = true,
            supportsTonnage = false,
            supports1Rm = false,
            primaryPrKind = PrMetricKind.MAX_REPS
        ),
        ExerciseTrackingType.BREATHING_RECOVERY to TrackingTypeDescriptor(
            type = ExerciseTrackingType.BREATHING_RECOVERY,
            usesWeight = false,
            usesReps = false,
            usesDuration = true,
            durationIsPrimary = true,
            supportsTimer = true,
            defaultTimerMode = ExerciseTimerMode.COUNTDOWN,
            defaultTargetDurationSec = 120,
            usesBreathingCycles = true,
            supportsTonnage = false,
            supports1Rm = false,
            primaryPrKind = PrMetricKind.NONE
        ),
        ExerciseTrackingType.CONDITIONING to TrackingTypeDescriptor(
            type = ExerciseTrackingType.CONDITIONING,
            usesWeight = true,
            weightIsAddedOrAssistanceOptional = true,
            usesReps = true,
            repsOptional = true,
            usesDuration = true,
            durationIsPrimary = true,
            supportsTimer = true,
            defaultTimerMode = ExerciseTimerMode.COUNTDOWN,
            defaultTargetDurationSec = 40,
            usesRoundsWorkRest = true,
            supportsTonnage = false,
            supports1Rm = false,
            primaryPrKind = PrMetricKind.MAX_HOLD_SEC
        )
    )

    fun descriptorFor(type: ExerciseTrackingType): TrackingTypeDescriptor =
        descriptors[type] ?: descriptors.getValue(ExerciseTrackingType.WEIGHTED_STRENGTH)

    /**
     * Explicit, complete 123-movement manifest covering:
     * - 27 BeastSeedData exercises
     * - 69 UniversalExerciseCatalog exercises
     * - 27 unique PrepRecoveryCatalog movements (12 additional PrepRecovery movements share IDs above)
     */
    val manifestEntries: List<ExerciseTrackingManifestEntry> = listOf(
        // ==================== BEAST SEED DATA (27) ====================
        entry("incline_db_press", "Incline Dumbbell Press", "BEAST_SEED", "Upper Chest", "DUMBBELL_PER_HAND", ExerciseTrackingType.INDEPENDENT_WEIGHTS, repMin = 8, repMax = 12),
        entry("flat_machine_chest_press", "Flat Machine Chest Press", "BEAST_SEED", "Chest", "MACHINE", ExerciseTrackingType.WEIGHTED_STRENGTH, repMin = 8, repMax = 12),
        entry("seated_shoulder_press", "Seated Shoulder Press", "BEAST_SEED", "Shoulders", "DUMBBELL_PER_HAND", ExerciseTrackingType.INDEPENDENT_WEIGHTS, repMin = 8, repMax = 12),
        entry("cable_chest_fly", "Cable Chest Fly", "BEAST_SEED", "Chest", "MACHINE", ExerciseTrackingType.WEIGHTED_STRENGTH, repMin = 12, repMax = 15),
        entry("db_lateral_raise", "Dumbbell Lateral Raise", "BEAST_SEED", "Lateral Delts", "DUMBBELL_PER_HAND", ExerciseTrackingType.INDEPENDENT_WEIGHTS, repMin = 12, repMax = 20),
        entry("triceps_rope_pushdown", "Triceps Rope Pushdown", "BEAST_SEED", "Triceps", "MACHINE", ExerciseTrackingType.WEIGHTED_STRENGTH, repMin = 10, repMax = 15),
        entry("overhead_triceps_ext", "Overhead Triceps Extension", "BEAST_SEED", "Triceps", "MACHINE", ExerciseTrackingType.WEIGHTED_STRENGTH, repMin = 10, repMax = 15),
        entry("lat_pulldown", "Lat Pulldown", "BEAST_SEED", "Lats", "MACHINE", ExerciseTrackingType.WEIGHTED_STRENGTH, repMin = 8, repMax = 12),
        entry("chest_supported_row", "Chest-Supported Row", "BEAST_SEED", "Upper Back", "MACHINE", ExerciseTrackingType.WEIGHTED_STRENGTH, repMin = 8, repMax = 12),
        entry("single_arm_cable_pulldown", "Single-Arm Cable Pulldown", "BEAST_SEED", "Lats", "MACHINE", ExerciseTrackingType.UNILATERAL_REPS, unilateral = true, defaultSide = BodySide.BOTH, repMin = 10, repMax = 15),
        entry("reverse_pec_deck", "Reverse Pec Deck", "BEAST_SEED", "Rear Delts", "MACHINE", ExerciseTrackingType.WEIGHTED_STRENGTH, repMin = 12, repMax = 20),
        entry("incline_db_curl", "Incline Dumbbell Curl", "BEAST_SEED", "Biceps", "DUMBBELL_PER_HAND", ExerciseTrackingType.INDEPENDENT_WEIGHTS, repMin = 10, repMax = 15),
        entry("hammer_curl", "Hammer Curl", "BEAST_SEED", "Biceps", "DUMBBELL_PER_HAND", ExerciseTrackingType.INDEPENDENT_WEIGHTS, repMin = 10, repMax = 15),
        entry("leg_press_hack_squat", "Leg Press / Hack Squat", "BEAST_SEED", "Quads", "MACHINE", ExerciseTrackingType.WEIGHTED_STRENGTH, repMin = 8, repMax = 12),
        entry("romanian_deadlift", "Romanian Deadlift", "BEAST_SEED", "Hamstrings", "BARBELL_TOTAL", ExerciseTrackingType.WEIGHTED_STRENGTH, repMin = 8, repMax = 12),
        entry("leg_extension", "Leg Extension", "BEAST_SEED", "Quads", "MACHINE", ExerciseTrackingType.WEIGHTED_STRENGTH, repMin = 12, repMax = 15),
        entry("seated_leg_curl", "Seated Leg Curl", "BEAST_SEED", "Hamstrings", "MACHINE", ExerciseTrackingType.WEIGHTED_STRENGTH, repMin = 10, repMax = 15),
        entry("standing_calf_raise", "Standing Calf Raise", "BEAST_SEED", "Calves", "MACHINE", ExerciseTrackingType.WEIGHTED_STRENGTH, repMin = 12, repMax = 20),
        entry("cable_crunch", "Cable Crunch", "BEAST_SEED", "Abs", "MACHINE", ExerciseTrackingType.WEIGHTED_STRENGTH, repMin = 12, repMax = 15),
        entry("incline_machine_press", "Incline Machine Press", "BEAST_SEED", "Upper Chest", "MACHINE", ExerciseTrackingType.WEIGHTED_STRENGTH, repMin = 8, repMax = 12),
        entry("seated_cable_row", "Seated Cable Row", "BEAST_SEED", "Mid Back", "MACHINE", ExerciseTrackingType.WEIGHTED_STRENGTH, repMin = 8, repMax = 12),
        entry("pec_deck_fly", "Pec Deck Fly", "BEAST_SEED", "Chest", "MACHINE", ExerciseTrackingType.WEIGHTED_STRENGTH, repMin = 12, repMax = 15),
        entry("cable_lateral_raise", "Cable Lateral Raise", "BEAST_SEED", "Lateral Delts", "MACHINE", ExerciseTrackingType.UNILATERAL_REPS, unilateral = true, defaultSide = BodySide.BOTH, repMin = 12, repMax = 20),
        entry("preacher_curl", "Preacher Curl", "BEAST_SEED", "Biceps", "MACHINE", ExerciseTrackingType.WEIGHTED_STRENGTH, repMin = 10, repMax = 15),
        entry("hip_thrust", "Hip Thrust", "BEAST_SEED", "Glutes", "BARBELL_TOTAL", ExerciseTrackingType.WEIGHTED_STRENGTH, repMin = 10, repMax = 12),
        entry("seated_calf_raise", "Seated Calf Raise", "BEAST_SEED", "Calves", "MACHINE", ExerciseTrackingType.WEIGHTED_STRENGTH, repMin = 12, repMax = 20),
        entry("reverse_crunch", "Reverse Crunch", "BEAST_SEED", "Abs", "BODYWEIGHT", ExerciseTrackingType.BODYWEIGHT_REPS, repMin = 12, repMax = 15),

        // ==================== UNIVERSAL EXERCISE CATALOG (69) ====================
        entry("push_up", "Push-Up", "UNIVERSAL_69", "Chest", "BODYWEIGHT", ExerciseTrackingType.BODYWEIGHT_REPS, repMin = 8, repMax = 20),
        entry("incline_push_up", "Incline Push-Up", "UNIVERSAL_69", "Chest", "BODYWEIGHT", ExerciseTrackingType.BODYWEIGHT_REPS, repMin = 10, repMax = 20),
        entry("flat_db_bench_press", "Flat Dumbbell Bench Press", "UNIVERSAL_69", "Chest", "DUMBBELL_PER_HAND", ExerciseTrackingType.INDEPENDENT_WEIGHTS),
        entry("barbell_bench_press", "Barbell Bench Press", "UNIVERSAL_69", "Chest", "BARBELL_TOTAL", ExerciseTrackingType.WEIGHTED_STRENGTH, repMin = 5, repMax = 10),
        entry("band_chest_press", "Resistance Band Chest Press", "UNIVERSAL_69", "Chest", "BAND", ExerciseTrackingType.RESISTANCE_BAND, repMin = 12, repMax = 20),
        entry("chest_dips", "Chest Dips (Assisted or Weighted)", "UNIVERSAL_69", "Chest", "BODYWEIGHT", ExerciseTrackingType.BODYWEIGHT_REPS, repMin = 6, repMax = 15),
        entry("pull_up", "Pull-Up (Strict)", "UNIVERSAL_69", "Lats", "BODYWEIGHT", ExerciseTrackingType.BODYWEIGHT_REPS, repMin = 4, repMax = 12),
        entry("assisted_pull_up", "Machine / Band Assisted Pull-Up", "UNIVERSAL_69", "Lats", "MACHINE", ExerciseTrackingType.BODYWEIGHT_REPS, repMin = 6, repMax = 12),
        entry("inverted_row", "Inverted Bodyweight Row", "UNIVERSAL_69", "Upper Back", "BODYWEIGHT", ExerciseTrackingType.BODYWEIGHT_REPS, repMin = 8, repMax = 15),
        entry("single_arm_db_row", "Single-Arm Dumbbell Row", "UNIVERSAL_69", "Lats", "DUMBBELL_PER_HAND", ExerciseTrackingType.UNILATERAL_REPS, unilateral = true, defaultSide = BodySide.BOTH, repMin = 8, repMax = 12),
        entry("barbell_bent_over_row", "Barbell Bent-Over Row", "UNIVERSAL_69", "Mid Back", "BARBELL_TOTAL", ExerciseTrackingType.WEIGHTED_STRENGTH, repMin = 6, repMax = 10),
        entry("band_seated_row", "Resistance Band Seated Row", "UNIVERSAL_69", "Mid Back", "BAND", ExerciseTrackingType.RESISTANCE_BAND, repMin = 12, repMax = 20),
        entry("band_lat_pulldown", "Resistance Band Lat Pulldown", "UNIVERSAL_69", "Lats", "BAND", ExerciseTrackingType.RESISTANCE_BAND, repMin = 12, repMax = 20),
        entry("straight_arm_cable_pulldown", "Straight-Arm Cable Pulldown", "UNIVERSAL_69", "Lats", "MACHINE", ExerciseTrackingType.WEIGHTED_STRENGTH, repMin = 12, repMax = 15),
        entry("standing_barbell_ohp", "Standing Barbell Overhead Press", "UNIVERSAL_69", "Shoulders", "BARBELL_TOTAL", ExerciseTrackingType.WEIGHTED_STRENGTH, repMin = 5, repMax = 10),
        entry("arnold_db_press", "Arnold Dumbbell Press", "UNIVERSAL_69", "Shoulders", "DUMBBELL_PER_HAND", ExerciseTrackingType.INDEPENDENT_WEIGHTS, repMin = 8, repMax = 12),
        entry("pike_push_up", "Pike Push-Up", "UNIVERSAL_69", "Shoulders", "BODYWEIGHT", ExerciseTrackingType.BODYWEIGHT_REPS, repMin = 6, repMax = 12),
        entry("cable_face_pull", "Cable Face Pull", "UNIVERSAL_69", "Rear Delts", "MACHINE", ExerciseTrackingType.WEIGHTED_STRENGTH, repMin = 12, repMax = 20),
        entry("band_pull_apart", "Band Pull-Apart", "UNIVERSAL_69", "Rear Delts", "BAND", ExerciseTrackingType.RESISTANCE_BAND, repMin = 15, repMax = 25),
        entry("bent_over_db_rear_delt_fly", "Bent-Over Dumbbell Rear Delt Fly", "UNIVERSAL_69", "Rear Delts", "DUMBBELL_PER_HAND", ExerciseTrackingType.INDEPENDENT_WEIGHTS, repMin = 12, repMax = 20),
        entry("ez_bar_bicep_curl", "EZ-Bar Bicep Curl", "UNIVERSAL_69", "Biceps", "BARBELL_TOTAL", ExerciseTrackingType.WEIGHTED_STRENGTH, repMin = 8, repMax = 12),
        entry("cable_bicep_curl", "Cable Bicep Curl", "UNIVERSAL_69", "Biceps", "MACHINE", ExerciseTrackingType.WEIGHTED_STRENGTH, repMin = 10, repMax = 15),
        entry("band_bicep_curl", "Resistance Band Bicep Curl", "UNIVERSAL_69", "Biceps", "BAND", ExerciseTrackingType.RESISTANCE_BAND, repMin = 12, repMax = 20),
        entry("close_grip_push_up", "Close-Grip Push-Up", "UNIVERSAL_69", "Triceps", "BODYWEIGHT", ExerciseTrackingType.BODYWEIGHT_REPS, repMin = 8, repMax = 15),
        entry("db_skullcrusher", "Dumbbell Skullcrusher", "UNIVERSAL_69", "Triceps", "DUMBBELL_PER_HAND", ExerciseTrackingType.INDEPENDENT_WEIGHTS, repMin = 10, repMax = 15),
        entry("band_triceps_pushdown", "Resistance Band Triceps Pushdown", "UNIVERSAL_69", "Triceps", "BAND", ExerciseTrackingType.RESISTANCE_BAND, repMin = 12, repMax = 20),
        entry("bench_triceps_dip", "Bench Triceps Dip", "UNIVERSAL_69", "Triceps", "BODYWEIGHT", ExerciseTrackingType.BODYWEIGHT_REPS, repMin = 8, repMax = 15),
        entry("bodyweight_glute_bridge", "Bodyweight Glute Bridge", "UNIVERSAL_69", "Glutes", "BODYWEIGHT", ExerciseTrackingType.BODYWEIGHT_REPS, repMin = 12, repMax = 20),
        entry("single_leg_glute_bridge", "Single-Leg Glute Bridge", "UNIVERSAL_69", "Glutes", "BODYWEIGHT", ExerciseTrackingType.UNILATERAL_REPS, unilateral = true, defaultSide = BodySide.BOTH, repMin = 10, repMax = 15),
        entry("db_hip_thrust", "Dumbbell Hip Thrust", "UNIVERSAL_69", "Glutes", "DUMBBELL_TOTAL", ExerciseTrackingType.WEIGHTED_STRENGTH, repMin = 10, repMax = 15),
        entry("cable_glute_kickback", "Cable Glute Kickback", "UNIVERSAL_69", "Glutes", "MACHINE", ExerciseTrackingType.UNILATERAL_REPS, unilateral = true, defaultSide = BodySide.BOTH, repMin = 12, repMax = 18),
        entry("band_glute_kickback", "Band Glute Kickback", "UNIVERSAL_69", "Glutes", "BAND", ExerciseTrackingType.RESISTANCE_BAND, unilateral = true, defaultSide = BodySide.BOTH, repMin = 15, repMax = 20),
        entry("band_lateral_walk", "Banded Lateral Monster Walk", "UNIVERSAL_69", "Glutes", "BAND", ExerciseTrackingType.RESISTANCE_BAND, unilateral = true, defaultSide = BodySide.ALTERNATING, repMin = 12, repMax = 20),
        entry("machine_hip_abduction", "Seated Machine Hip Abduction", "UNIVERSAL_69", "Glutes", "MACHINE", ExerciseTrackingType.WEIGHTED_STRENGTH, repMin = 12, repMax = 20),
        entry("step_up_glute_bias", "Glute-Biased Step-Up", "UNIVERSAL_69", "Glutes", "DUMBBELL_PER_HAND", ExerciseTrackingType.UNILATERAL_REPS, unilateral = true, defaultSide = BodySide.BOTH, repMin = 8, repMax = 12),
        entry("bodyweight_squat", "Bodyweight Squat", "UNIVERSAL_69", "Quads", "BODYWEIGHT", ExerciseTrackingType.BODYWEIGHT_REPS, repMin = 12, repMax = 20),
        entry("goblet_squat", "Dumbbell Goblet Squat", "UNIVERSAL_69", "Quads", "DUMBBELL_TOTAL", ExerciseTrackingType.WEIGHTED_STRENGTH, repMin = 8, repMax = 15),
        entry("barbell_back_squat", "Barbell Back Squat", "UNIVERSAL_69", "Quads", "BARBELL_TOTAL", ExerciseTrackingType.WEIGHTED_STRENGTH, repMin = 5, repMax = 10),
        entry("barbell_front_squat", "Barbell Front Squat", "UNIVERSAL_69", "Quads", "BARBELL_TOTAL", ExerciseTrackingType.WEIGHTED_STRENGTH, repMin = 5, repMax = 10),
        entry("bulgarian_split_squat", "Bulgarian Split Squat", "UNIVERSAL_69", "Quads", "DUMBBELL_PER_HAND", ExerciseTrackingType.UNILATERAL_REPS, unilateral = true, defaultSide = BodySide.BOTH, repMin = 8, repMax = 12),
        entry("walking_lunge", "Dumbbell Walking Lunge", "UNIVERSAL_69", "Quads", "DUMBBELL_PER_HAND", ExerciseTrackingType.UNILATERAL_REPS, unilateral = true, defaultSide = BodySide.ALTERNATING, repMin = 8, repMax = 12),
        entry("reverse_lunge", "Dumbbell Reverse Lunge", "UNIVERSAL_69", "Quads", "DUMBBELL_PER_HAND", ExerciseTrackingType.UNILATERAL_REPS, unilateral = true, defaultSide = BodySide.BOTH, repMin = 8, repMax = 12),
        entry("band_squat", "Resistance Band Squat", "UNIVERSAL_69", "Quads", "BAND", ExerciseTrackingType.RESISTANCE_BAND, repMin = 12, repMax = 20),
        entry("db_romanian_deadlift", "Dumbbell Romanian Deadlift", "UNIVERSAL_69", "Hamstrings", "DUMBBELL_PER_HAND", ExerciseTrackingType.INDEPENDENT_WEIGHTS, repMin = 8, repMax = 12),
        entry("single_leg_db_rdl", "Single-Leg Dumbbell RDL", "UNIVERSAL_69", "Hamstrings", "DUMBBELL_PER_HAND", ExerciseTrackingType.UNILATERAL_REPS, unilateral = true, defaultSide = BodySide.BOTH, repMin = 8, repMax = 12),
        entry("lying_leg_curl", "Lying Leg Curl", "UNIVERSAL_69", "Hamstrings", "MACHINE", ExerciseTrackingType.WEIGHTED_STRENGTH, repMin = 10, repMax = 15),
        entry("back_extension_45", "45° Back Extension", "UNIVERSAL_69", "Lower Back", "BODYWEIGHT", ExerciseTrackingType.BODYWEIGHT_REPS, repMin = 10, repMax = 15),
        entry("slider_hamstring_curl", "Floor Slider / Towel Hamstring Curl", "UNIVERSAL_69", "Hamstrings", "BODYWEIGHT", ExerciseTrackingType.BODYWEIGHT_REPS, repMin = 8, repMax = 15),
        entry("single_leg_bw_calf_raise", "Single-Leg Bodyweight Calf Raise", "UNIVERSAL_69", "Calves", "BODYWEIGHT", ExerciseTrackingType.UNILATERAL_REPS, unilateral = true, defaultSide = BodySide.BOTH, repMin = 12, repMax = 20),
        entry("db_standing_calf_raise", "Dumbbell Standing Calf Raise", "UNIVERSAL_69", "Calves", "DUMBBELL_PER_HAND", ExerciseTrackingType.INDEPENDENT_WEIGHTS, repMin = 12, repMax = 20),
        entry("forearm_plank", "Forearm Plank", "UNIVERSAL_69", "Core", "BODYWEIGHT", ExerciseTrackingType.ISOMETRIC_HOLD, durationSec = 45, notes = "Duration-only isometric hold — never ask for weight or reps"),
        entry("side_plank", "Side Plank", "UNIVERSAL_69", "Obliques", "BODYWEIGHT", ExerciseTrackingType.UNILATERAL_TIMED, unilateral = true, durationSec = 30, defaultSide = BodySide.BOTH, notes = "Unilateral timed hold per side"),
        entry("dead_bug", "Dead Bug (Core Stability)", "UNIVERSAL_69", "Core", "BODYWEIGHT", ExerciseTrackingType.DYNAMIC_MOBILITY, unilateral = true, durationSec = 45, defaultSide = BodySide.ALTERNATING, repMin = 8, repMax = 12),
        entry("bird_dog", "Bird-Dog", "UNIVERSAL_69", "Core", "BODYWEIGHT", ExerciseTrackingType.DYNAMIC_MOBILITY, unilateral = true, durationSec = 45, defaultSide = BodySide.ALTERNATING, repMin = 8, repMax = 12),
        entry("pallof_press", "Cable / Band Pallof Press", "UNIVERSAL_69", "Obliques", "MACHINE", ExerciseTrackingType.UNILATERAL_REPS, unilateral = true, defaultSide = BodySide.BOTH, repMin = 10, repMax = 15),
        entry("hanging_knee_raise", "Hanging / Captain's Chair Knee Raise", "UNIVERSAL_69", "Abs", "BODYWEIGHT", ExerciseTrackingType.BODYWEIGHT_REPS, repMin = 10, repMax = 15),
        entry("conventional_deadlift", "Conventional Barbell Deadlift", "UNIVERSAL_69", "Posterior Chain", "BARBELL_TOTAL", ExerciseTrackingType.WEIGHTED_STRENGTH, repMin = 3, repMax = 6),
        entry("trap_bar_deadlift", "Trap Bar / Hex Bar Deadlift", "UNIVERSAL_69", "Quads", "BARBELL_TOTAL", ExerciseTrackingType.WEIGHTED_STRENGTH, repMin = 5, repMax = 8),
        entry("kettlebell_db_swing", "Kettlebell / Dumbbell Swing", "UNIVERSAL_69", "Glutes", "DUMBBELL_TOTAL", ExerciseTrackingType.CONDITIONING, durationSec = 40, repMin = 15, repMax = 20),
        entry("db_thruster", "Dumbbell Squat-to-Press Thruster", "UNIVERSAL_69", "Full Body", "DUMBBELL_PER_HAND", ExerciseTrackingType.INDEPENDENT_WEIGHTS, repMin = 8, repMax = 12),
        entry("farmer_carry", "Dumbbell Farmer's Carry", "UNIVERSAL_69", "Upper Traps", "DUMBBELL_PER_HAND", ExerciseTrackingType.LOADED_CARRY, durationSec = 40, notes = "Track per-hand load + distance and/or carry duration"),
        entry("thoracic_open_book", "Thoracic Open-Book Rotation", "UNIVERSAL_69", "Upper Back", "BODYWEIGHT", ExerciseTrackingType.DYNAMIC_MOBILITY, unilateral = true, durationSec = 40, defaultSide = BodySide.BOTH),
        entry("worlds_greatest_stretch", "World's Greatest Stretch", "UNIVERSAL_69", "Hip Flexors", "BODYWEIGHT", ExerciseTrackingType.DYNAMIC_MOBILITY, unilateral = true, durationSec = 45, defaultSide = BodySide.BOTH),
        entry("cat_cow_mobility", "Cat-Cow Thoracic Mobility", "UNIVERSAL_69", "Upper Back", "BODYWEIGHT", ExerciseTrackingType.DYNAMIC_MOBILITY, durationSec = 45),
        entry("hip_90_90_switches", "90/90 Hip Capsule Switches", "UNIVERSAL_69", "Hips", "BODYWEIGHT", ExerciseTrackingType.DYNAMIC_MOBILITY, unilateral = true, durationSec = 45, defaultSide = BodySide.ALTERNATING),
        entry("incline_treadmill_walk", "Incline Treadmill Brisk Walk", "UNIVERSAL_69", "Cardio", "BODYWEIGHT", ExerciseTrackingType.CARDIO_DURATION_DISTANCE, durationSec = 900, notes = "Track duration, distance, incline %, speed"),
        entry("jump_rope_conditioning", "Jump Rope Intervals", "UNIVERSAL_69", "Cardio", "BODYWEIGHT", ExerciseTrackingType.CONDITIONING, durationSec = 60, notes = "Track rounds, work/rest intervals, duration"),
        entry("mountain_climber_controlled", "Controlled Mountain Climber", "UNIVERSAL_69", "Core", "BODYWEIGHT", ExerciseTrackingType.CONDITIONING, durationSec = 40),
        entry("rowing_ergometer_intervals", "Rowing Ergometer Intervals", "UNIVERSAL_69", "Cardio", "MACHINE", ExerciseTrackingType.CARDIO_DURATION_DISTANCE, durationSec = 300, notes = "Track duration, distance, pace/speed"),

        // ==================== PREP & RECOVERY CATALOG UNIQUE (27) ====================
        entry("warmup_gentle_march_flow", "Gentle Walk & Arm Swing Flow", "PREP_RECOVERY", "Full Body", "BODYWEIGHT", ExerciseTrackingType.DYNAMIC_MOBILITY, durationSec = 60),
        entry("warmup_arm_circles", "Shoulder Arm Circles", "PREP_RECOVERY", "Shoulders", "BODYWEIGHT", ExerciseTrackingType.DYNAMIC_MOBILITY, durationSec = 35),
        entry("warmup_shoulder_cars", "Controlled Shoulder CARs", "PREP_RECOVERY", "Shoulders", "BODYWEIGHT", ExerciseTrackingType.DYNAMIC_MOBILITY, unilateral = true, durationSec = 40, defaultSide = BodySide.BOTH),
        entry("warmup_scapular_slides", "Standing Scapular Wall Slides", "PREP_RECOVERY", "Upper Back", "BODYWEIGHT", ExerciseTrackingType.DYNAMIC_MOBILITY, durationSec = 40),
        entry("warmup_wrist_mobility", "Wrist & Forearm Mobility Prep", "PREP_RECOVERY", "Forearms", "BODYWEIGHT", ExerciseTrackingType.DYNAMIC_MOBILITY, durationSec = 35),
        entry("warmup_ankle_mobility", "Knee-to-Wall Ankle Dorsiflexion", "PREP_RECOVERY", "Calves", "BODYWEIGHT", ExerciseTrackingType.DYNAMIC_MOBILITY, unilateral = true, durationSec = 35, defaultSide = BodySide.BOTH),
        entry("warmup_hip_circles", "Standing Hip Circles", "PREP_RECOVERY", "Hips", "BODYWEIGHT", ExerciseTrackingType.DYNAMIC_MOBILITY, durationSec = 40),
        entry("warmup_leg_swings_fb", "Forward / Back Leg Swings", "PREP_RECOVERY", "Hamstrings", "BODYWEIGHT", ExerciseTrackingType.DYNAMIC_MOBILITY, unilateral = true, durationSec = 30, defaultSide = BodySide.BOTH),
        entry("warmup_leg_swings_lat", "Lateral Adductor Leg Swings", "PREP_RECOVERY", "Adductors", "BODYWEIGHT", ExerciseTrackingType.DYNAMIC_MOBILITY, unilateral = true, durationSec = 30, defaultSide = BodySide.BOTH),
        entry("warmup_marching_knee_lifts", "Controlled Marching Knee Lifts", "PREP_RECOVERY", "Hip Flexors", "BODYWEIGHT", ExerciseTrackingType.DYNAMIC_MOBILITY, durationSec = 45),
        entry("activation_scapular_pushup", "Scapular Push-Up Plus", "PREP_RECOVERY", "Serratus / Chest", "BODYWEIGHT", ExerciseTrackingType.BODYWEIGHT_REPS, repMin = 10, repMax = 15),
        entry("activation_band_ext_rotation", "Band External Rotation", "PREP_RECOVERY", "Rotator Cuff", "BAND", ExerciseTrackingType.RESISTANCE_BAND, unilateral = true, defaultSide = BodySide.BOTH, repMin = 10, repMax = 15),
        entry("stretch_doorway_chest", "Gentle Doorway Chest Stretch", "PREP_RECOVERY", "Chest", "BODYWEIGHT", ExerciseTrackingType.STATIC_STRETCH, durationSec = 25),
        entry("stretch_cross_body_shoulder", "Cross-Body Posterior Shoulder Stretch", "PREP_RECOVERY", "Shoulders", "BODYWEIGHT", ExerciseTrackingType.STATIC_STRETCH, unilateral = true, durationSec = 25, defaultSide = BodySide.BOTH),
        entry("stretch_overhead_triceps", "Gentle Overhead Triceps Stretch", "PREP_RECOVERY", "Triceps", "BODYWEIGHT", ExerciseTrackingType.STATIC_STRETCH, unilateral = true, durationSec = 25, defaultSide = BodySide.BOTH),
        entry("stretch_gentle_lat", "Supported Side Lat Stretch", "PREP_RECOVERY", "Lats", "BODYWEIGHT", ExerciseTrackingType.STATIC_STRETCH, unilateral = true, durationSec = 25, defaultSide = BodySide.BOTH),
        entry("stretch_upper_back", "Clasp-Hands Upper Back Stretch", "PREP_RECOVERY", "Upper Back", "BODYWEIGHT", ExerciseTrackingType.STATIC_STRETCH, durationSec = 25),
        entry("stretch_biceps_wall", "Wall Biceps & Forearm Stretch", "PREP_RECOVERY", "Biceps", "BODYWEIGHT", ExerciseTrackingType.STATIC_STRETCH, unilateral = true, durationSec = 25, defaultSide = BodySide.BOTH),
        entry("stretch_hip_flexor_kneel", "Half-Kneeling Hip Flexor Stretch", "PREP_RECOVERY", "Hip Flexors", "BODYWEIGHT", ExerciseTrackingType.STATIC_STRETCH, unilateral = true, durationSec = 30, defaultSide = BodySide.BOTH),
        entry("stretch_standing_quad", "Supported Standing Quad Stretch", "PREP_RECOVERY", "Quads", "BODYWEIGHT", ExerciseTrackingType.STATIC_STRETCH, unilateral = true, durationSec = 25, defaultSide = BodySide.BOTH),
        entry("stretch_supine_hamstring", "Supine Strap / Towel Hamstring Stretch", "PREP_RECOVERY", "Hamstrings", "BODYWEIGHT", ExerciseTrackingType.STATIC_STRETCH, unilateral = true, durationSec = 30, defaultSide = BodySide.BOTH),
        entry("stretch_figure_four_glute", "Figure-Four Glute Stretch", "PREP_RECOVERY", "Glutes", "BODYWEIGHT", ExerciseTrackingType.STATIC_STRETCH, unilateral = true, durationSec = 30, defaultSide = BodySide.BOTH),
        entry("stretch_standing_calf", "Wall Calf & Achilles Stretch", "PREP_RECOVERY", "Calves", "BODYWEIGHT", ExerciseTrackingType.STATIC_STRETCH, unilateral = true, durationSec = 25, defaultSide = BodySide.BOTH),
        entry("stretch_gentle_adductor", "Seated Butterfly Adductor Stretch", "PREP_RECOVERY", "Adductors", "BODYWEIGHT", ExerciseTrackingType.STATIC_STRETCH, durationSec = 30),
        entry("recovery_box_breathing", "Downregulation Box Breathing (4-4-6)", "PREP_RECOVERY", "Recovery", "BODYWEIGHT", ExerciseTrackingType.BREATHING_RECOVERY, durationSec = 120),
        entry("recovery_foam_roll_upper_back", "Thoracic Foam Roller Extension", "PREP_RECOVERY", "Upper Back", "BODYWEIGHT", ExerciseTrackingType.DYNAMIC_MOBILITY, durationSec = 45),
        entry("recovery_foam_roll_glutes_quads", "Slow Glute & Quad Foam Roll", "PREP_RECOVERY", "Legs", "BODYWEIGHT", ExerciseTrackingType.DYNAMIC_MOBILITY, durationSec = 45)
    )

    val manifestById: Map<String, ExerciseTrackingManifestEntry> =
        manifestEntries.associateBy { it.id }

    private fun entry(
        id: String,
        name: String,
        sourceCatalog: String,
        primaryMuscle: String,
        legacyLoadType: String,
        trackingType: ExerciseTrackingType,
        unilateral: Boolean = false,
        durationSec: Int? = null,
        repMin: Int = 8,
        repMax: Int = 12,
        defaultSide: BodySide = BodySide.NONE,
        notes: String = ""
    ) = ExerciseTrackingManifestEntry(
        id = id,
        name = name,
        sourceCatalog = sourceCatalog,
        primaryMuscle = primaryMuscle,
        legacyLoadType = legacyLoadType,
        trackingType = trackingType,
        isUnilateral = unilateral,
        defaultDurationSec = durationSec,
        defaultRepMin = repMin,
        defaultRepMax = repMax,
        defaultSide = defaultSide,
        notes = notes
    )

    fun resolveForExercise(ex: ExerciseEntity): ExerciseTrackingType {
        ExerciseTrackingType.fromKey(ex.trackingType)?.let { return it }
        manifestById[ex.id]?.let { return it.trackingType }
        return inferFromMetadata(
            exerciseId = ex.id,
            name = ex.name,
            loadType = ex.loadType,
            primaryMuscle = ex.primaryMuscle,
            equipment = ex.equipment
        )
    }

    fun resolveForSet(set: WorkoutSetEntity, exercise: ExerciseEntity? = null): ExerciseTrackingType {
        ExerciseTrackingType.fromKey(set.trackingType)?.let { return it }
        if (exercise != null) return resolveForExercise(exercise)
        manifestById[set.exerciseId]?.let { return it.trackingType }
        return inferFromMetadata(
            exerciseId = set.exerciseId,
            name = set.exerciseName,
            loadType = set.loadType,
            primaryMuscle = set.primaryMuscle,
            equipment = ""
        )
    }

    fun inferFromMetadata(
        exerciseId: String,
        name: String,
        loadType: String,
        primaryMuscle: String = "",
        equipment: String = ""
    ): ExerciseTrackingType {
        manifestById[exerciseId]?.let { return it.trackingType }
        val n = name.lowercase(Locale.US)
        val l = loadType.uppercase(Locale.US)
        val eq = equipment.lowercase(Locale.US)
        val m = primaryMuscle.lowercase(Locale.US)
        return when {
            l == "ISOMETRIC" -> ExerciseTrackingType.ISOMETRIC_HOLD
            l == "TIMED" -> ExerciseTrackingType.DYNAMIC_MOBILITY
            l == "DISTANCE" -> ExerciseTrackingType.CARDIO_DURATION_DISTANCE
            "side plank" in n -> ExerciseTrackingType.UNILATERAL_TIMED
            "plank" in n || "wall sit" in n || "dead hang" in n || "hollow hold" in n -> ExerciseTrackingType.ISOMETRIC_HOLD
            "breath" in n -> ExerciseTrackingType.BREATHING_RECOVERY
            "stretch" in n -> ExerciseTrackingType.STATIC_STRETCH
            "mobility" in n || "cat-cow" in n || "open-book" in n || "90/90" in n || "car" in n || "warm" in n || "foam roll" in n ->
                ExerciseTrackingType.DYNAMIC_MOBILITY
            "carry" in n || "farmer" in n -> ExerciseTrackingType.LOADED_CARRY
            "treadmill" in n || "walk" in n || "run" in n || "jog" in n || "cycling" in n || "rowing" in n || m == "cardio" ->
                ExerciseTrackingType.CARDIO_DURATION_DISTANCE
            "jump rope" in n || "mountain climber" in n || "burpee" in n || "interval" in n || "swing" in n ->
                ExerciseTrackingType.CONDITIONING
            l == "BAND" || "band" in eq || "band" in n -> ExerciseTrackingType.RESISTANCE_BAND
            "single-arm" in n || "single arm" in n || "single-leg" in n || "single leg" in n ||
                "bulgarian" in n || "lunge" in n || "step-up" in n || "pallof" in n ->
                ExerciseTrackingType.UNILATERAL_REPS
            l == "DUMBBELL_PER_HAND" -> ExerciseTrackingType.INDEPENDENT_WEIGHTS
            l == "BODYWEIGHT" -> ExerciseTrackingType.BODYWEIGHT_REPS
            else -> ExerciseTrackingType.WEIGHTED_STRENGTH
        }
    }

    fun defaultDurationFor(exerciseId: String, type: ExerciseTrackingType): Int? {
        manifestById[exerciseId]?.defaultDurationSec?.let { return it }
        return descriptorFor(type).defaultTargetDurationSec
    }

    fun defaultDurationFor(exercise: ExerciseEntity?, type: ExerciseTrackingType): Int? =
        exercise?.defaultDurationSec ?: defaultDurationFor(exercise?.id.orEmpty(), type)

    fun defaultUnilateralFor(exerciseId: String, type: ExerciseTrackingType): Boolean {
        manifestById[exerciseId]?.let { return it.isUnilateral }
        return descriptorFor(type).supportsUnilateralSide &&
            (type == ExerciseTrackingType.UNILATERAL_REPS || type == ExerciseTrackingType.UNILATERAL_TIMED)
    }

    fun defaultUnilateralFor(exercise: ExerciseEntity?, type: ExerciseTrackingType): Boolean =
        if (exercise != null) exercise.isUnilateral || defaultUnilateralFor(exercise.id, type)
        else defaultUnilateralFor("", type)

    // -------------------------------------------------------------------------
    // DETERMINISTIC UNIT CONVERSIONS & HONEST TARGET / LOG FORMATTING
    // -------------------------------------------------------------------------

    fun kgToLb(kg: Double): Double = (kg * 2.20462262 * 10.0).roundToInt() / 10.0
    fun lbToKg(lb: Double): Double = (lb / 2.20462262 * 10.0).roundToInt() / 10.0
    fun metersToKm(m: Double): Double = (m / 10.0).roundToInt() / 100.0
    fun metersToMiles(m: Double): Double = (m / 1609.344 * 100.0).roundToInt() / 100.0

    fun formatDuration(seconds: Int?): String {
        if (seconds == null) return "—"
        val safe = max(0, seconds)
        val hrs = safe / 3600
        val mins = (safe % 3600) / 60
        val secs = safe % 60
        return when {
            hrs > 0 -> String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
            mins > 0 -> String.format(Locale.US, "%d:%02d", mins, secs)
            else -> "${secs}s"
        }
    }

    fun formatTarget(spec: TargetSummarySpec): String {
        val desc = descriptorFor(spec.trackingType)
        val sideSuffix = if (spec.isUnilateral || desc.supportsUnilateralSide &&
            (spec.trackingType == ExerciseTrackingType.UNILATERAL_TIMED || spec.trackingType == ExerciseTrackingType.UNILATERAL_REPS)
        ) " / side" else ""

        return when (spec.trackingType) {
            ExerciseTrackingType.ISOMETRIC_HOLD ->
                "${formatDuration(spec.targetDurationSec ?: 45)} hold"
            ExerciseTrackingType.UNILATERAL_TIMED ->
                "${formatDuration(spec.targetDurationSec ?: 30)} / side"
            ExerciseTrackingType.STATIC_STRETCH ->
                "${formatDuration(spec.targetDurationSec ?: 30)}$sideSuffix stretch"
            ExerciseTrackingType.DYNAMIC_MOBILITY ->
                if (spec.targetDurationSec != null && spec.targetDurationSec > 0) {
                    "${formatDuration(spec.targetDurationSec)}$sideSuffix flow"
                } else {
                    "${spec.targetRepMin}–${spec.targetRepMax}$sideSuffix reps"
                }
            ExerciseTrackingType.CARDIO_DURATION_DISTANCE ->
                buildList {
                    spec.targetDurationSec?.let { add(formatDuration(it)) }
                    spec.targetDistanceMeters?.let { add("${metersToKm(it)} km") }
                }.joinToString(" · ").ifBlank { "15:00" }
            ExerciseTrackingType.LOADED_CARRY ->
                buildList {
                    add("Per hand kg")
                    spec.targetDurationSec?.let { add(formatDuration(it)) }
                    spec.targetDistanceMeters?.let { add("${it.roundToInt()}m") }
                }.joinToString(" · ")
            ExerciseTrackingType.RESISTANCE_BAND ->
                "Band · ${spec.targetRepMin}–${spec.targetRepMax}$sideSuffix reps"
            ExerciseTrackingType.BREATHING_RECOVERY ->
                "${formatDuration(spec.targetDurationSec ?: 120)} breathing"
            ExerciseTrackingType.CONDITIONING ->
                if (spec.targetDurationSec != null && spec.targetDurationSec > 0) {
                    "${formatDuration(spec.targetDurationSec)} work"
                } else {
                    "${spec.targetRepMin}–${spec.targetRepMax} reps"
                }
            ExerciseTrackingType.UNILATERAL_REPS ->
                "${spec.targetRepMin}–${spec.targetRepMax} reps / side"
            ExerciseTrackingType.BODYWEIGHT_REPS ->
                "${spec.targetRepMin}–${spec.targetRepMax} reps"
            ExerciseTrackingType.INDEPENDENT_WEIGHTS ->
                "${spec.targetRepMin}–${spec.targetRepMax} reps (per hand)"
            ExerciseTrackingType.WEIGHTED_STRENGTH ->
                "${spec.targetRepMin}–${spec.targetRepMax} reps"
        }
    }

    fun formatTarget(set: WorkoutSetEntity, exercise: ExerciseEntity? = null): String =
        formatTarget(
            TargetSummarySpec(
                trackingType = resolveForSet(set, exercise),
                targetRepMin = set.targetRepMin,
                targetRepMax = set.targetRepMax,
                targetDurationSec = set.targetDurationSec ?: exercise?.defaultDurationSec,
                targetDistanceMeters = set.targetDistanceMeters,
                isUnilateral = exercise?.isUnilateral == true ||
                    set.side == BodySide.BOTH.key ||
                    set.side == BodySide.LEFT.key ||
                    set.side == BodySide.RIGHT.key
            )
        )

    /**
     * Distinguishes blank/unlogged vs explicit 0 vs N/A and formats any [WorkoutSetEntity] cleanly.
     */
    fun formatLoggedSet(
        set: WorkoutSetEntity,
        weightUnit: String = "KG",
        exercise: ExerciseEntity? = null
    ): String {
        val type = resolveForSet(set, exercise)
        val unitSuffix = if (weightUnit.equals("LB", ignoreCase = true)) "lb" else "kg"
        fun fmtWeight(kg: Double): String {
            val v = if (unitSuffix == "lb") kgToLb(kg) else kg
            return if (v % 1.0 == 0.0) v.toInt().toString() else String.format(Locale.US, "%.1f", v)
        }

        return when (type) {
            ExerciseTrackingType.ISOMETRIC_HOLD -> {
                val dur = set.durationSec ?: set.targetDurationSec
                val hold = if (dur != null) "${formatDuration(dur)} hold" else "Not timed"
                val added = if (set.weightKg > 0.0) " · +${fmtWeight(set.weightKg)} $unitSuffix" else ""
                hold + added
            }
            ExerciseTrackingType.UNILATERAL_TIMED -> {
                val l = set.leftDurationSec
                val r = set.rightDurationSec
                if (l != null || r != null) {
                    "L ${formatDuration(l)} / R ${formatDuration(r)}"
                } else {
                    val dur = set.durationSec ?: set.targetDurationSec
                    val side = BodySide.fromKey(set.side)
                    if (side == BodySide.LEFT || side == BodySide.RIGHT) {
                        "${side.shortLabel} ${formatDuration(dur)}"
                    } else {
                        "${formatDuration(dur)} / side"
                    }
                }
            }
            ExerciseTrackingType.STATIC_STRETCH -> {
                val l = set.leftDurationSec
                val r = set.rightDurationSec
                if (l != null || r != null) {
                    "L ${formatDuration(l)} / R ${formatDuration(r)} stretch"
                } else {
                    "${formatDuration(set.durationSec ?: set.targetDurationSec)} stretch"
                }
            }
            ExerciseTrackingType.DYNAMIC_MOBILITY -> {
                val parts = mutableListOf<String>()
                set.durationSec?.takeIf { it > 0 }?.let { parts.add(formatDuration(it)) }
                if (set.leftDurationSec != null || set.rightDurationSec != null) {
                    parts.add("L ${formatDuration(set.leftDurationSec)} / R ${formatDuration(set.rightDurationSec)}")
                }
                if (set.leftReps != null || set.rightReps != null) {
                    parts.add("L ${set.leftReps ?: "—"} / R ${set.rightReps ?: "—"} reps")
                } else if (set.reps > 0 && parts.isEmpty()) {
                    parts.add("${set.reps} reps")
                }
                if (parts.isEmpty()) formatDuration(set.targetDurationSec ?: 45) else parts.joinToString(" · ")
            }
            ExerciseTrackingType.CARDIO_DURATION_DISTANCE -> {
                val parts = mutableListOf<String>()
                (set.durationSec ?: set.targetDurationSec)?.let { parts.add(formatDuration(it)) }
                set.distanceMeters?.takeIf { it > 0.0 }?.let {
                    parts.add(if (it >= 1000.0) "${metersToKm(it)} km" else "${it.roundToInt()} m")
                }
                set.inclinePct?.let { parts.add("${BeastCalculations.round1(it)}% incl") }
                set.speedKmh?.let { parts.add("${BeastCalculations.round1(it)} km/h") }
                parts.joinToString(" · ").ifBlank { "Cardio set" }
            }
            ExerciseTrackingType.LOADED_CARRY -> {
                val wt = if (set.weightKg > 0.0) "${fmtWeight(set.weightKg)} $unitSuffix/hand" else "BW carry"
                val parts = mutableListOf(wt)
                set.distanceMeters?.takeIf { it > 0.0 }?.let { parts.add("${it.roundToInt()}m") }
                set.durationSec?.takeIf { it > 0 }?.let { parts.add(formatDuration(it)) }
                parts.joinToString(" · ")
            }
            ExerciseTrackingType.RESISTANCE_BAND -> {
                val band = set.bandColorOrTension?.takeIf { it.isNotBlank() }
                    ?: set.resistanceLevel?.takeIf { it.isNotBlank() }
                    ?: "Band"
                val repsText = if (set.leftReps != null || set.rightReps != null) {
                    "L ${set.leftReps ?: "—"} / R ${set.rightReps ?: "—"} reps"
                } else if (set.reps > 0) {
                    "${set.reps} reps"
                } else if (set.durationSec != null && set.durationSec > 0) {
                    formatDuration(set.durationSec)
                } else "0 reps"
                "$band × $repsText"
            }
            ExerciseTrackingType.BREATHING_RECOVERY -> {
                val dur = formatDuration(set.durationSec ?: set.targetDurationSec)
                val cyc = set.breathingCycles?.let { " · $it cycles" } ?: ""
                "$dur$cyc"
            }
            ExerciseTrackingType.CONDITIONING -> {
                val parts = mutableListOf<String>()
                if (set.rounds != null && set.rounds > 0) parts.add("${set.rounds} rds")
                if (set.workSec != null && set.restSecInterval != null) {
                    parts.add("${set.workSec}s/${set.restSecInterval}s")
                } else {
                    set.durationSec?.takeIf { it > 0 }?.let { parts.add(formatDuration(it)) }
                }
                if (set.weightKg > 0.0) parts.add("${fmtWeight(set.weightKg)} $unitSuffix")
                if (set.reps > 0) parts.add("${set.reps} reps")
                parts.joinToString(" · ").ifBlank { formatDuration(set.targetDurationSec ?: 40) }
            }
            ExerciseTrackingType.UNILATERAL_REPS -> {
                val wt = if (set.weightKg > 0.0) "${fmtWeight(set.weightKg)} $unitSuffix × " else ""
                val repStr = if (set.leftReps != null || set.rightReps != null) {
                    "L ${set.leftReps ?: "—"} / R ${set.rightReps ?: "—"} reps"
                } else {
                    val side = BodySide.fromKey(set.side)
                    if (side == BodySide.LEFT || side == BodySide.RIGHT) "${side.shortLabel} ${set.reps} reps"
                    else "${set.reps} reps/side"
                }
                wt + repStr
            }
            ExerciseTrackingType.BODYWEIGHT_REPS -> {
                val added = when {
                    set.assistanceKg != null && set.assistanceKg > 0.0 -> " (-${fmtWeight(set.assistanceKg)} $unitSuffix assist)"
                    set.weightKg > 0.0 -> " (+${fmtWeight(set.weightKg)} $unitSuffix)"
                    else -> ""
                }
                "${set.reps} reps$added"
            }
            ExerciseTrackingType.INDEPENDENT_WEIGHTS ->
                "${fmtWeight(set.weightKg)} $unitSuffix/hand × ${set.reps} reps"
            ExerciseTrackingType.WEIGHTED_STRENGTH ->
                "${fmtWeight(set.weightKg)} $unitSuffix × ${set.reps} reps"
        }
    }

    /**
     * Returns true ONLY if the set carries real logged effort according to its tracking type.
     * Prevents dummy `weight=0, reps=0` rows from counting, while honoring timed holds,
     * distance, unilateral L/R reps, or breathing cycles cleanly!
     */
    fun requiresActualDuration(set: WorkoutSetEntity, exercise: ExerciseEntity? = null): Boolean {
        val type = resolveForSet(set, exercise)
        if (type == ExerciseTrackingType.UNILATERAL_TIMED) {
            return when (BodySide.fromKey(set.side)) {
                BodySide.LEFT -> (set.leftDurationSec ?: 0) <= 0
                BodySide.RIGHT -> (set.rightDurationSec ?: 0) <= 0
                else -> (set.leftDurationSec ?: 0) <= 0 || (set.rightDurationSec ?: 0) <= 0
            }
        }
        val required = descriptorFor(type).durationIsPrimary || when (type) {
            ExerciseTrackingType.CARDIO_DURATION_DISTANCE, ExerciseTrackingType.LOADED_CARRY ->
                (set.distanceMeters ?: 0.0) <= 0.0
            ExerciseTrackingType.DYNAMIC_MOBILITY -> set.reps <= 0
            else -> false
        }
        return required && (set.durationSec ?: 0) <= 0
    }

    fun hasLoggedEffort(set: WorkoutSetEntity, exercise: ExerciseEntity? = null): Boolean {
        val type = resolveForSet(set, exercise)
        return when (type) {
            ExerciseTrackingType.WEIGHTED_STRENGTH,
            ExerciseTrackingType.INDEPENDENT_WEIGHTS,
            ExerciseTrackingType.BODYWEIGHT_REPS -> set.reps > 0
            ExerciseTrackingType.UNILATERAL_REPS ->
                set.reps > 0 || (set.leftReps ?: 0) > 0 || (set.rightReps ?: 0) > 0
            ExerciseTrackingType.ISOMETRIC_HOLD ->
                (set.durationSec ?: 0) > 0
            ExerciseTrackingType.UNILATERAL_TIMED,
            ExerciseTrackingType.STATIC_STRETCH ->
                (set.durationSec ?: 0) > 0 || (set.leftDurationSec ?: 0) > 0 || (set.rightDurationSec ?: 0) > 0
            ExerciseTrackingType.DYNAMIC_MOBILITY ->
                (set.durationSec ?: 0) > 0 || (set.leftDurationSec ?: 0) > 0 || (set.rightDurationSec ?: 0) > 0 ||
                    set.reps > 0 || (set.leftReps ?: 0) > 0 || (set.rightReps ?: 0) > 0
            ExerciseTrackingType.CARDIO_DURATION_DISTANCE ->
                (set.durationSec ?: 0) > 0 || (set.distanceMeters ?: 0.0) > 0.0
            ExerciseTrackingType.LOADED_CARRY ->
                (set.durationSec ?: 0) > 0 || (set.distanceMeters ?: 0.0) > 0.0
            ExerciseTrackingType.RESISTANCE_BAND ->
                set.reps > 0 || (set.leftReps ?: 0) > 0 || (set.rightReps ?: 0) > 0 || (set.durationSec ?: 0) > 0
            ExerciseTrackingType.BREATHING_RECOVERY ->
                (set.durationSec ?: 0) > 0 || (set.breathingCycles ?: 0) > 0
            ExerciseTrackingType.CONDITIONING ->
                (set.durationSec ?: 0) > 0 || set.reps > 0 || (set.rounds ?: 0) > 0
        }
    }

    /**
     * Computes tonnage ONLY for strength/weight-rep sets (`supportsTonnage == true`).
     * Never inflates tonnage on planks, stretching, mobility, breathing, bands, or cardio!
     */
    fun computeSetTonnageKg(set: WorkoutSetEntity, exercise: ExerciseEntity? = null): Double {
        val type = resolveForSet(set, exercise)
        val desc = descriptorFor(type)
        if (!desc.supportsTonnage || set.weightKg <= 0.0) return 0.0
        val effectiveReps = when (type) {
            ExerciseTrackingType.UNILATERAL_REPS -> {
                val lr = (set.leftReps ?: 0) + (set.rightReps ?: 0)
                if (lr > 0) lr else if (set.side == BodySide.BOTH.key) set.reps * 2 else set.reps
            }
            else -> set.reps
        }
        if (effectiveReps <= 0) return 0.0
        val multiplier = if (type == ExerciseTrackingType.INDEPENDENT_WEIGHTS || set.loadType == "DUMBBELL_PER_HAND") 2.0 else 1.0
        return BeastCalculations.round2(set.weightKg * multiplier * effectiveReps)
    }

    /**
     * Computes PR candidate value ONLY when appropriate for the tracking type.
     * Never computes Epley 1RM for planks, stretches, mobility, breathing, bands, or cardio.
     */
    fun computePrCandidate(
        set: WorkoutSetEntity,
        exercise: ExerciseEntity? = null
    ): Pair<PrMetricKind, Double>? {
        val type = resolveForSet(set, exercise)
        val desc = descriptorFor(type)
        return when (desc.primaryPrKind) {
            PrMetricKind.ESTIMATED_1RM -> {
                if (set.weightKg <= 0.0 || set.reps <= 0) null
                else PrMetricKind.ESTIMATED_1RM to BeastCalculations.estimated1RmKg(set.weightKg, set.reps)
            }
            PrMetricKind.WEIGHT -> {
                val reps = maxOf(set.reps, set.leftReps ?: 0, set.rightReps ?: 0)
                if (set.weightKg > 0.0 && reps > 0) {
                    PrMetricKind.WEIGHT to set.weightKg
                } else if (reps > 0) {
                    PrMetricKind.MAX_REPS to reps.toDouble()
                } else null
            }
            PrMetricKind.MAX_REPS -> {
                val reps = maxOf(set.reps, set.leftReps ?: 0, set.rightReps ?: 0)
                if (reps <= 0) null else PrMetricKind.MAX_REPS to reps.toDouble()
            }
            PrMetricKind.MAX_HOLD_SEC -> {
                val holdSec = maxOf(
                    set.durationSec ?: 0,
                    set.leftDurationSec ?: 0,
                    set.rightDurationSec ?: 0
                )
                if (holdSec <= 0) null else PrMetricKind.MAX_HOLD_SEC to holdSec.toDouble()
            }
            PrMetricKind.BEST_DISTANCE_M -> {
                val dist = set.distanceMeters ?: 0.0
                if (dist > 0.0) PrMetricKind.BEST_DISTANCE_M to BeastCalculations.round1(dist)
                else {
                    val dur = set.durationSec ?: 0
                    if (dur > 0) PrMetricKind.MAX_HOLD_SEC to dur.toDouble() else null
                }
            }
            PrMetricKind.BEST_CARRY_SCORE -> {
                val dist = set.distanceMeters ?: 0.0
                val dur = (set.durationSec ?: 0).toDouble()
                val wt = if (set.weightKg > 0.0) set.weightKg else 1.0
                val work = when {
                    dist > 0.0 -> BeastCalculations.round1(wt * dist)
                    dur > 0.0 -> BeastCalculations.round1(wt * dur)
                    else -> 0.0
                }
                if (work > 0.0) PrMetricKind.BEST_CARRY_SCORE to work else null
            }
            PrMetricKind.NONE -> null
        }
    }

    fun effectiveDurationSec(set: WorkoutSetEntity): Int {
        val main = set.durationSec ?: 0
        if (main > 0) return main
        val l = set.leftDurationSec ?: 0
        val r = set.rightDurationSec ?: 0
        return l + r
    }

    fun effectiveRepsCount(set: WorkoutSetEntity, type: ExerciseTrackingType): Int {
        if (!descriptorFor(type).usesReps) return 0
        val lr = (set.leftReps ?: 0) + (set.rightReps ?: 0)
        if (lr > 0) return lr
        return max(0, set.reps)
    }
}
