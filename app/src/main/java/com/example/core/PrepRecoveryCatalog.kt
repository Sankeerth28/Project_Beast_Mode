package com.example.core

import com.example.core.BeastGuardianSafetyEngine.BodyMapRegion

/**
 * Phase 5.8F — Deduplicated Preparation, Cooldown & Active Recovery Movement Catalog.
 *
 * Strict Deduplication Policy:
 * - Movements already present in the original 96-exercise catalog (e.g., `walking_lunge`,
 *   `band_pull_apart`, `bodyweight_glute_bridge`, `band_lateral_walk`, `bird_dog`, `dead_bug`,
 *   `bodyweight_squat`, `cat_cow_mobility`, `thoracic_open_book`, `hip_90_90_switches`,
 *   `worlds_greatest_stretch`, `incline_treadmill_walk`) are REUSED directly via their canonical
 *   original exercise IDs and GLBs (zero duplicate IDs, zero duplicate GLB files).
 * - Only 27 genuinely NEW unique preparation, static stretch, breathing, and foam-rolling
 *   movements are introduced in Stage F4 (`NEW_STAGE_F_MOVEMENT_COUNT = 27`), bringing the
 *   deduplicated total to 96 original + 27 Phase 5.8F = 123 unique animated 3D movements.
 */
object PrepRecoveryCatalog {

    const val ORIGINAL_96_COUNT = 96
    const val REUSED_FROM_ORIGINAL_96_COUNT = 12
    const val NEW_STAGE_F_MOVEMENT_COUNT = 27
    const val EXPANDED_DEDUPLICATED_TOTAL_COUNT = ORIGINAL_96_COUNT + NEW_STAGE_F_MOVEMENT_COUNT // 123

    enum class MovementCategory(val label: String) {
        DYNAMIC_WARMUP("Dynamic Warm-Up"),
        MUSCLE_ACTIVATION("Muscle Activation"),
        COOLDOWN_STRETCH("Cooldown Static Stretch"),
        ACTIVE_RECOVERY("Active Recovery & Breathing")
    }

    data class PrepRecoveryMovement(
        val id: String,
        val displayName: String,
        val category: MovementCategory,
        val reusedFromOriginal96: Boolean,
        val defaultDurationSec: Int,
        val defaultRepsLabel: String,
        val isBilateralPerSide: Boolean,
        val requiredEquipment: String, // BODYWEIGHT, BANDS, FOAM_ROLLER, DOORWAY, TREADMILL
        val targetMuscles: Set<String>,
        val loadedRegions: Set<BodyMapRegion>,
        val coachingCue: String,
        val safetyPrecaution: String
    )

    val allMovements: List<PrepRecoveryMovement> = listOf(
        // =========================================================================
        // 1. DYNAMIC WARM-UP (10 genuinely new + 2 reused from original 96)
        // =========================================================================
        PrepRecoveryMovement(
            id = "warmup_gentle_march_flow",
            displayName = "Gentle Whole-Body March & Arm Reach",
            category = MovementCategory.DYNAMIC_WARMUP,
            reusedFromOriginal96 = false,
            defaultDurationSec = 60,
            defaultRepsLabel = "60 sec easy pace",
            isBilateralPerSide = false,
            requiredEquipment = "BODYWEIGHT",
            targetMuscles = setOf("Full Body", "Conditioning", "Shoulders", "Hips"),
            loadedRegions = setOf(BodyMapRegion.ANKLES, BodyMapRegion.FEET),
            coachingCue = "March lightly in place while gently sweeping arms overhead to gradually elevate body temperature.",
            safetyPrecaution = "Keep impact minimal; march gently or substitute seated arm circles if lower-limb discomfort exists."
        ),
        PrepRecoveryMovement(
            id = "warmup_arm_circles",
            displayName = "Controlled Arm Circles",
            category = MovementCategory.DYNAMIC_WARMUP,
            reusedFromOriginal96 = false,
            defaultDurationSec = 40,
            defaultRepsLabel = "10 forward + 10 backward",
            isBilateralPerSide = false,
            requiredEquipment = "BODYWEIGHT",
            targetMuscles = setOf("Shoulders", "Chest", "Upper Back"),
            loadedRegions = setOf(BodyMapRegion.SHOULDERS),
            coachingCue = "Start with small smooth circles and gradually widen range while keeping ribs stacked.",
            safetyPrecaution = "Stay strictly within pain-free shoulder range; stop if pinching occurs."
        ),
        PrepRecoveryMovement(
            id = "warmup_shoulder_cars",
            displayName = "Controlled Shoulder Mobility Circles (CARs)",
            category = MovementCategory.DYNAMIC_WARMUP,
            reusedFromOriginal96 = false,
            defaultDurationSec = 50,
            defaultRepsLabel = "4 slow reps / side",
            isBilateralPerSide = true,
            requiredEquipment = "BODYWEIGHT",
            targetMuscles = setOf("Shoulders", "Upper Back", "Chest"),
            loadedRegions = setOf(BodyMapRegion.SHOULDERS),
            coachingCue = "Trace the largest smooth, pain-free circle with one arm at a time without twisting the torso.",
            safetyPrecaution = "Avoid shrugging or forcing past any front-of-shoulder pinch."
        ),
        PrepRecoveryMovement(
            id = "warmup_scapular_slides",
            displayName = "Wall / Standing Scapular Slides",
            category = MovementCategory.DYNAMIC_WARMUP,
            reusedFromOriginal96 = false,
            defaultDurationSec = 45,
            defaultRepsLabel = "10 controlled reps",
            isBilateralPerSide = false,
            requiredEquipment = "BODYWEIGHT",
            targetMuscles = setOf("Upper Back", "Shoulders", "Back"),
            loadedRegions = setOf(BodyMapRegion.SHOULDERS, BodyMapRegion.UPPER_BACK),
            coachingCue = "Glide forearms smoothly upward in a Y/W arc while keeping lower ribs relaxed and neck tension-free.",
            safetyPrecaution = "Reduce overhead height if upper shoulder discomfort appears."
        ),
        PrepRecoveryMovement(
            id = "warmup_wrist_mobility",
            displayName = "Gentle Wrist Circles & Flexor Prep",
            category = MovementCategory.DYNAMIC_WARMUP,
            reusedFromOriginal96 = false,
            defaultDurationSec = 40,
            defaultRepsLabel = "10 slow circles each way",
            isBilateralPerSide = false,
            requiredEquipment = "BODYWEIGHT",
            targetMuscles = setOf("Arms", "Forearms", "Chest"),
            loadedRegions = setOf(BodyMapRegion.WRISTS),
            coachingCue = "Slowly flex, extend, and circle both wrists without bearing heavy bodyweight.",
            safetyPrecaution = "Keep pressure gentle; never force wrist extension into sharp pain."
        ),
        PrepRecoveryMovement(
            id = "warmup_ankle_mobility",
            displayName = "Half-Kneeling Ankle Mobility Rocks",
            category = MovementCategory.DYNAMIC_WARMUP,
            reusedFromOriginal96 = false,
            defaultDurationSec = 50,
            defaultRepsLabel = "8 slow rocks / side",
            isBilateralPerSide = true,
            requiredEquipment = "BODYWEIGHT",
            targetMuscles = setOf("Calves", "Quads", "Legs"),
            loadedRegions = setOf(BodyMapRegion.ANKLES, BodyMapRegion.KNEES),
            coachingCue = "Drive front knee smoothly forward over toes while keeping the entire front heel planted.",
            safetyPrecaution = "Stop immediately if anterior ankle pinching or knee pressure occurs."
        ),
        PrepRecoveryMovement(
            id = "warmup_hip_circles",
            displayName = "Standing Hip Mobility Circles",
            category = MovementCategory.DYNAMIC_WARMUP,
            reusedFromOriginal96 = false,
            defaultDurationSec = 45,
            defaultRepsLabel = "8 slow circles each way",
            isBilateralPerSide = false,
            requiredEquipment = "BODYWEIGHT",
            targetMuscles = setOf("Glutes", "Hips", "Lower Back", "Legs"),
            loadedRegions = setOf(BodyMapRegion.HIPS, BodyMapRegion.LOWER_BACK),
            coachingCue = "Trace smooth controlled hip circles with soft knees to lubricate the hip joints.",
            safetyPrecaution = "Keep range smooth and comfortable; avoid jerky lumbar hyperextension."
        ),
        PrepRecoveryMovement(
            id = "warmup_leg_swings_fb",
            displayName = "Controlled Front-to-Back Leg Swings",
            category = MovementCategory.DYNAMIC_WARMUP,
            reusedFromOriginal96 = false,
            defaultDurationSec = 50,
            defaultRepsLabel = "10 smooth swings / side",
            isBilateralPerSide = true,
            requiredEquipment = "BODYWEIGHT",
            targetMuscles = setOf("Hamstrings", "Glutes", "Quads", "Legs"),
            loadedRegions = setOf(BodyMapRegion.HIPS, BodyMapRegion.HAMSTRINGS),
            coachingCue = "Hold a stable support and swing one leg smoothly forward and back without rounding your lower back.",
            safetyPrecaution = "Control momentum—do not kick aggressively into tight hamstrings."
        ),
        PrepRecoveryMovement(
            id = "warmup_leg_swings_lat",
            displayName = "Controlled Lateral Leg Swings",
            category = MovementCategory.DYNAMIC_WARMUP,
            reusedFromOriginal96 = false,
            defaultDurationSec = 50,
            defaultRepsLabel = "10 smooth swings / side",
            isBilateralPerSide = true,
            requiredEquipment = "BODYWEIGHT",
            targetMuscles = setOf("Glutes", "Hips", "Legs"),
            loadedRegions = setOf(BodyMapRegion.HIPS, BodyMapRegion.GLUTES),
            coachingCue = "Brace lightly against a wall/rack and swing leg comfortably across midline and out to the side.",
            safetyPrecaution = "Keep torso upright and stop if groin or outer-hip pinching occurs."
        ),
        PrepRecoveryMovement(
            id = "warmup_marching_knee_lifts",
            displayName = "Marching High-Knee Lifts",
            category = MovementCategory.DYNAMIC_WARMUP,
            reusedFromOriginal96 = false,
            defaultDurationSec = 45,
            defaultRepsLabel = "16 alternating lifts",
            isBilateralPerSide = false,
            requiredEquipment = "BODYWEIGHT",
            targetMuscles = setOf("Legs", "Core", "Conditioning", "Quads"),
            loadedRegions = setOf(BodyMapRegion.HIPS, BodyMapRegion.KNEES, BodyMapRegion.ANKLES),
            coachingCue = "Lift one knee cleanly toward hip height with tall posture and opposite arm swing.",
            safetyPrecaution = "March at a controlled zero-impact cadence if knees or ankles feel sensitive."
        ),
        // Reused from Original 96 for Dynamic Warm-Up
        PrepRecoveryMovement(
            id = "walking_lunge",
            displayName = "Dynamic Bodyweight Walking Lunges",
            category = MovementCategory.DYNAMIC_WARMUP,
            reusedFromOriginal96 = true,
            defaultDurationSec = 50,
            defaultRepsLabel = "6 unloaded steps / side",
            isBilateralPerSide = false,
            requiredEquipment = "BODYWEIGHT",
            targetMuscles = setOf("Quads", "Glutes", "Legs", "Full Body"),
            loadedRegions = setOf(BodyMapRegion.KNEES, BodyMapRegion.HIPS, BodyMapRegion.QUADS, BodyMapRegion.ANKLES),
            coachingCue = "Take smooth, unloaded, controlled steps with torso tall and knee tracking comfortably over mid-foot.",
            safetyPrecaution = "Skip if knee pain is reported; keep depth shallow and fatigue-free."
        ),
        PrepRecoveryMovement(
            id = "thoracic_open_book",
            displayName = "Thoracic Rotations (Open-Book)",
            category = MovementCategory.DYNAMIC_WARMUP,
            reusedFromOriginal96 = true,
            defaultDurationSec = 60,
            defaultRepsLabel = "6 slow rotations / side",
            isBilateralPerSide = true,
            requiredEquipment = "BODYWEIGHT",
            targetMuscles = setOf("Back", "Upper Back", "Chest", "Shoulders", "Mobility"),
            loadedRegions = setOf(BodyMapRegion.UPPER_BACK, BodyMapRegion.SHOULDERS),
            coachingCue = "Keep stacked knees grounded while opening upper back smoothly with a calm exhale.",
            safetyPrecaution = "Move gently; stop if shoulder or neck tension develops."
        ),

        // =========================================================================
        // 2. MUSCLE ACTIVATION (2 genuinely new + 6 reused from original 96)
        // =========================================================================
        PrepRecoveryMovement(
            id = "activation_scapular_pushup",
            displayName = "Scapular Push-Ups (Serratus Activation)",
            category = MovementCategory.MUSCLE_ACTIVATION,
            reusedFromOriginal96 = false,
            defaultDurationSec = 45,
            defaultRepsLabel = "10 controlled reps",
            isBilateralPerSide = false,
            requiredEquipment = "BODYWEIGHT",
            targetMuscles = setOf("Chest", "Shoulders", "Upper Back", "Core"),
            loadedRegions = setOf(BodyMapRegion.SHOULDERS, BodyMapRegion.WRISTS, BodyMapRegion.CHEST),
            coachingCue = "Keep elbows straight and smoothly protract and retract shoulder blades without sagging hips.",
            safetyPrecaution = "Perform elevated on a wall/bench if wrists or shoulders feel sensitive."
        ),
        PrepRecoveryMovement(
            id = "activation_band_ext_rotation",
            displayName = "Light Band Shoulder External Rotation",
            category = MovementCategory.MUSCLE_ACTIVATION,
            reusedFromOriginal96 = false,
            defaultDurationSec = 50,
            defaultRepsLabel = "10 light reps / side",
            isBilateralPerSide = true,
            requiredEquipment = "BANDS",
            targetMuscles = setOf("Shoulders", "Upper Back", "Chest"),
            loadedRegions = setOf(BodyMapRegion.SHOULDERS, BodyMapRegion.ELBOWS),
            coachingCue = "Keep elbow tucked lightly at your ribs and rotate forearm outward smoothly with light resistance.",
            safetyPrecaution = "Keep resistance very light; stop well before fatigue or shoulder discomfort."
        ),
        // Reused from Original 96 for Muscle Activation
        PrepRecoveryMovement(
            id = "band_pull_apart",
            displayName = "Resistance-Band Pull-Aparts",
            category = MovementCategory.MUSCLE_ACTIVATION,
            reusedFromOriginal96 = true,
            defaultDurationSec = 45,
            defaultRepsLabel = "12 light crisp reps",
            isBilateralPerSide = false,
            requiredEquipment = "BANDS",
            targetMuscles = setOf("Back", "Upper Back", "Shoulders", "Chest"),
            loadedRegions = setOf(BodyMapRegion.SHOULDERS, BodyMapRegion.UPPER_BACK),
            coachingCue = "Pull band gently apart at chest height, squeezing shoulder blades cleanly without shrugging.",
            safetyPrecaution = "Use light tension—activation should feel crisp, never fatiguing."
        ),
        PrepRecoveryMovement(
            id = "bodyweight_glute_bridge",
            displayName = "Bodyweight Glute Bridges",
            category = MovementCategory.MUSCLE_ACTIVATION,
            reusedFromOriginal96 = true,
            defaultDurationSec = 45,
            defaultRepsLabel = "12 crisp reps",
            isBilateralPerSide = false,
            requiredEquipment = "BODYWEIGHT",
            targetMuscles = setOf("Glutes", "Hamstrings", "Legs", "Full Body"),
            loadedRegions = setOf(BodyMapRegion.GLUTES, BodyMapRegion.HIPS, BodyMapRegion.HAMSTRINGS),
            coachingCue = "Drive through heels and pause 1 second at top with ribs down and glutes engaged.",
            safetyPrecaution = "Avoid over-arching the lower back at lockout."
        ),
        PrepRecoveryMovement(
            id = "band_lateral_walk",
            displayName = "Lateral Band Walks",
            category = MovementCategory.MUSCLE_ACTIVATION,
            reusedFromOriginal96 = true,
            defaultDurationSec = 45,
            defaultRepsLabel = "8 steps each direction",
            isBilateralPerSide = false,
            requiredEquipment = "BANDS",
            targetMuscles = setOf("Glutes", "Quads", "Legs"),
            loadedRegions = setOf(BodyMapRegion.GLUTES, BodyMapRegion.HIPS, BodyMapRegion.KNEES),
            coachingCue = "Maintain a light athletic quarter-squat and step laterally keeping toes pointed forward.",
            safetyPrecaution = "Skip if outer hip or knee discomfort occurs."
        ),
        PrepRecoveryMovement(
            id = "bird_dog",
            displayName = "Controlled Bird Dogs",
            category = MovementCategory.MUSCLE_ACTIVATION,
            reusedFromOriginal96 = true,
            defaultDurationSec = 50,
            defaultRepsLabel = "6 slow reps / side",
            isBilateralPerSide = true,
            requiredEquipment = "BODYWEIGHT",
            targetMuscles = setOf("Core", "Lower Back", "Glutes", "Full Body"),
            loadedRegions = setOf(BodyMapRegion.LOWER_BACK, BodyMapRegion.WRISTS, BodyMapRegion.KNEES),
            coachingCue = "Extend opposite arm and leg long while keeping pelvis level and spine neutral.",
            safetyPrecaution = "Pad knees or perform standing if kneeling is uncomfortable."
        ),
        PrepRecoveryMovement(
            id = "dead_bug",
            displayName = "Controlled Dead Bugs",
            category = MovementCategory.MUSCLE_ACTIVATION,
            reusedFromOriginal96 = true,
            defaultDurationSec = 50,
            defaultRepsLabel = "6 slow reps / side",
            isBilateralPerSide = true,
            requiredEquipment = "BODYWEIGHT",
            targetMuscles = setOf("Core", "Abs", "Full Body"),
            loadedRegions = setOf(BodyMapRegion.LOWER_BACK, BodyMapRegion.HIPS),
            coachingCue = "Exhale gently and keep lower back lightly resting on the floor while extending opposite arm and leg.",
            safetyPrecaution = "Shorten leg extension range if lower back arches off the floor."
        ),
        PrepRecoveryMovement(
            id = "bodyweight_squat",
            displayName = "Controlled Bodyweight Squats (Rehearsal)",
            category = MovementCategory.MUSCLE_ACTIVATION,
            reusedFromOriginal96 = true,
            defaultDurationSec = 45,
            defaultRepsLabel = "8–10 smooth rehearsal reps",
            isBilateralPerSide = false,
            requiredEquipment = "BODYWEIGHT",
            targetMuscles = setOf("Quads", "Glutes", "Legs", "Full Body"),
            loadedRegions = setOf(BodyMapRegion.KNEES, BodyMapRegion.HIPS, BodyMapRegion.QUADS, BodyMapRegion.ANKLES),
            coachingCue = "Sit smoothly between hips to a comfortable depth and stand tall to rehearse squat alignment.",
            safetyPrecaution = "Skip if knee or hip pain is active; keep depth strictly pain-free."
        ),

        // =========================================================================
        // 3. COOLDOWN STATIC STRETCHES (12 genuinely new comfortable static holds)
        // =========================================================================
        PrepRecoveryMovement(
            id = "stretch_doorway_chest",
            displayName = "Doorway / Wall Chest Stretch",
            category = MovementCategory.COOLDOWN_STRETCH,
            reusedFromOriginal96 = false,
            defaultDurationSec = 25,
            defaultRepsLabel = "15–30s hold / side",
            isBilateralPerSide = true,
            requiredEquipment = "BODYWEIGHT",
            targetMuscles = setOf("Chest", "Upper Chest", "Front Delts"),
            loadedRegions = setOf(BodyMapRegion.CHEST, BodyMapRegion.SHOULDERS),
            coachingCue = "Place forearm lightly against a wall or doorway and lean gently forward until mild chest stretch is felt.",
            safetyPrecaution = "Keep stretch mild and comfortable; stop if front-shoulder pinching or tingling occurs."
        ),
        PrepRecoveryMovement(
            id = "stretch_cross_body_shoulder",
            displayName = "Cross-Body Posterior Shoulder Stretch",
            category = MovementCategory.COOLDOWN_STRETCH,
            reusedFromOriginal96 = false,
            defaultDurationSec = 25,
            defaultRepsLabel = "15–30s hold / side",
            isBilateralPerSide = true,
            requiredEquipment = "BODYWEIGHT",
            targetMuscles = setOf("Shoulders", "Rear Delts", "Upper Back"),
            loadedRegions = setOf(BodyMapRegion.SHOULDERS),
            coachingCue = "Draw one arm gently across chest while keeping the shoulder relaxed down away from your ear.",
            safetyPrecaution = "Never yank on the elbow joint; keep stretch strictly pain-free."
        ),
        PrepRecoveryMovement(
            id = "stretch_overhead_triceps",
            displayName = "Overhead Triceps Stretch",
            category = MovementCategory.COOLDOWN_STRETCH,
            reusedFromOriginal96 = false,
            defaultDurationSec = 25,
            defaultRepsLabel = "15–30s hold / side",
            isBilateralPerSide = true,
            requiredEquipment = "BODYWEIGHT",
            targetMuscles = setOf("Arms", "Triceps"),
            loadedRegions = setOf(BodyMapRegion.SHOULDERS, BodyMapRegion.ELBOWS),
            coachingCue = "Reach hand lightly behind upper back and support the elbow with opposite hand while breathing slowly.",
            safetyPrecaution = "Skip if overhead shoulder position causes discomfort."
        ),
        PrepRecoveryMovement(
            id = "stretch_gentle_lat",
            displayName = "Gentle Standing / Kneeling Lat Stretch",
            category = MovementCategory.COOLDOWN_STRETCH,
            reusedFromOriginal96 = false,
            defaultDurationSec = 25,
            defaultRepsLabel = "15–30s hold / side",
            isBilateralPerSide = true,
            requiredEquipment = "BODYWEIGHT",
            targetMuscles = setOf("Back", "Lats"),
            loadedRegions = setOf(BodyMapRegion.SHOULDERS, BodyMapRegion.UPPER_BACK),
            coachingCue = "Reach overhead and gently arc to the opposite side while breathing smoothly into the ribs.",
            safetyPrecaution = "Avoid forcing side-bend if lower back or shoulder is irritated."
        ),
        PrepRecoveryMovement(
            id = "stretch_upper_back",
            displayName = "Upper-Back Protraction Reach Stretch",
            category = MovementCategory.COOLDOWN_STRETCH,
            reusedFromOriginal96 = false,
            defaultDurationSec = 25,
            defaultRepsLabel = "20–30s comfortable hold",
            isBilateralPerSide = false,
            requiredEquipment = "BODYWEIGHT",
            targetMuscles = setOf("Back", "Upper Back", "Mid Back"),
            loadedRegions = setOf(BodyMapRegion.UPPER_BACK, BodyMapRegion.NECK),
            coachingCue = "Clasp hands in front of chest, reach gently forward, and let shoulder blades separate smoothly.",
            safetyPrecaution = "Keep neck relaxed without pulling chin down aggressively."
        ),
        PrepRecoveryMovement(
            id = "stretch_biceps_wall",
            displayName = "Wall / Extended-Arm Biceps Stretch",
            category = MovementCategory.COOLDOWN_STRETCH,
            reusedFromOriginal96 = false,
            defaultDurationSec = 25,
            defaultRepsLabel = "15–30s hold / side",
            isBilateralPerSide = true,
            requiredEquipment = "BODYWEIGHT",
            targetMuscles = setOf("Arms", "Biceps", "Forearms"),
            loadedRegions = setOf(BodyMapRegion.ELBOWS, BodyMapRegion.SHOULDERS, BodyMapRegion.WRISTS),
            coachingCue = "Extend arm gently behind with palm open and rotate torso slightly away until a mild stretch appears.",
            safetyPrecaution = "Stop immediately if nerve tingling in forearm or fingers occurs."
        ),
        PrepRecoveryMovement(
            id = "stretch_hip_flexor_kneel",
            displayName = "Half-Kneeling Hip Flexor Stretch",
            category = MovementCategory.COOLDOWN_STRETCH,
            reusedFromOriginal96 = false,
            defaultDurationSec = 25,
            defaultRepsLabel = "15–30s hold / side",
            isBilateralPerSide = true,
            requiredEquipment = "BODYWEIGHT",
            targetMuscles = setOf("Quads", "Legs", "Hip Flexors", "Core"),
            loadedRegions = setOf(BodyMapRegion.HIPS, BodyMapRegion.KNEES),
            coachingCue = "Gently tuck tailbone under in a half-kneeling stance and shift slightly forward without arching lower back.",
            safetyPrecaution = "Place a folded mat under the back knee; skip if knee pain is present."
        ),
        PrepRecoveryMovement(
            id = "stretch_standing_quad",
            displayName = "Supported Standing Quadriceps Stretch",
            category = MovementCategory.COOLDOWN_STRETCH,
            reusedFromOriginal96 = false,
            defaultDurationSec = 25,
            defaultRepsLabel = "15–30s hold / side",
            isBilateralPerSide = true,
            requiredEquipment = "BODYWEIGHT",
            targetMuscles = setOf("Quads", "Legs"),
            loadedRegions = setOf(BodyMapRegion.QUADS, BodyMapRegion.KNEES),
            coachingCue = "Hold a wall/rack for balance and draw heel gently toward glute while keeping knees aligned.",
            safetyPrecaution = "Do NOT force knee flexion if knee discomfort or swelling is reported."
        ),
        PrepRecoveryMovement(
            id = "stretch_supine_hamstring",
            displayName = "Gentle Supine / Seated Hamstring Stretch",
            category = MovementCategory.COOLDOWN_STRETCH,
            reusedFromOriginal96 = false,
            defaultDurationSec = 25,
            defaultRepsLabel = "15–30s hold / side",
            isBilateralPerSide = true,
            requiredEquipment = "BODYWEIGHT",
            targetMuscles = setOf("Hamstrings", "Legs", "Full Body"),
            loadedRegions = setOf(BodyMapRegion.HAMSTRINGS, BodyMapRegion.LOWER_BACK),
            coachingCue = "Keep knee slightly soft and hinge smoothly until mild back-of-thigh tension is felt.",
            safetyPrecaution = "Avoid aggressive pulling or rounding the lower back; stop on radiating leg symptoms."
        ),
        PrepRecoveryMovement(
            id = "stretch_figure_four_glute",
            displayName = "Supine / Seated Figure-Four Glute Stretch",
            category = MovementCategory.COOLDOWN_STRETCH,
            reusedFromOriginal96 = false,
            defaultDurationSec = 25,
            defaultRepsLabel = "15–30s hold / side",
            isBilateralPerSide = true,
            requiredEquipment = "BODYWEIGHT",
            targetMuscles = setOf("Glutes", "Legs", "Full Body"),
            loadedRegions = setOf(BodyMapRegion.GLUTES, BodyMapRegion.HIPS, BodyMapRegion.KNEES),
            coachingCue = "Rest ankle gently across opposite thigh and draw thigh lightly toward chest while breathing calmly.",
            safetyPrecaution = "Stop if outer knee torque or hip pinching is felt."
        ),
        PrepRecoveryMovement(
            id = "stretch_standing_calf",
            displayName = "Wall Standing Calf Stretch",
            category = MovementCategory.COOLDOWN_STRETCH,
            reusedFromOriginal96 = false,
            defaultDurationSec = 25,
            defaultRepsLabel = "15–30s hold / side",
            isBilateralPerSide = true,
            requiredEquipment = "BODYWEIGHT",
            targetMuscles = setOf("Calves", "Legs", "Conditioning"),
            loadedRegions = setOf(BodyMapRegion.CALVES, BodyMapRegion.ANKLES, BodyMapRegion.FEET),
            coachingCue = "Step one foot back with heel flat and lean gently forward into wall support.",
            safetyPrecaution = "Keep heel pressure comfortable; avoid bouncing on Achilles tendon."
        ),
        PrepRecoveryMovement(
            id = "stretch_gentle_adductor",
            displayName = "Gentle Seated Butterfly Adductor Stretch",
            category = MovementCategory.COOLDOWN_STRETCH,
            reusedFromOriginal96 = false,
            defaultDurationSec = 25,
            defaultRepsLabel = "20–30s comfortable hold",
            isBilateralPerSide = false,
            requiredEquipment = "BODYWEIGHT",
            targetMuscles = setOf("Legs", "Glutes", "Hips"),
            loadedRegions = setOf(BodyMapRegion.HIPS, BodyMapRegion.KNEES),
            coachingCue = "Sit tall with soles lightly together and allow knees to relax outward with steady breathing.",
            safetyPrecaution = "Never press forcefully down on the knees; stay in gentle comfort."
        ),

        // =========================================================================
        // 4. ACTIVE RECOVERY & BREATHING (3 genuinely new + 4 reused from original 96)
        // =========================================================================
        PrepRecoveryMovement(
            id = "recovery_box_breathing",
            displayName = "Relaxed Breathing Down-Regulation (4-4-4-4)",
            category = MovementCategory.ACTIVE_RECOVERY,
            reusedFromOriginal96 = false,
            defaultDurationSec = 90,
            defaultRepsLabel = "60–90s calm breathing",
            isBilateralPerSide = false,
            requiredEquipment = "BODYWEIGHT",
            targetMuscles = setOf("Core", "Full Body", "Mobility", "Conditioning"),
            loadedRegions = emptySet(),
            coachingCue = "Inhale softly for 4s, pause 4s, exhale slowly for 4s, pause 4s to settle heart rate and nervous system.",
            safetyPrecaution = "Skip breath holds if dizzy, pregnant, or short of breath—just breathe gently and naturally."
        ),
        PrepRecoveryMovement(
            id = "recovery_foam_roll_upper_back",
            displayName = "Optional Gentle Foam Roll — Upper Back",
            category = MovementCategory.ACTIVE_RECOVERY,
            reusedFromOriginal96 = false,
            defaultDurationSec = 60,
            defaultRepsLabel = "45–60s gentle slow rolls",
            isBilateralPerSide = false,
            requiredEquipment = "FOAM_ROLLER",
            targetMuscles = setOf("Upper Back", "Back", "Mobility"),
            loadedRegions = setOf(BodyMapRegion.UPPER_BACK, BodyMapRegion.LOWER_BACK),
            coachingCue = "Roll slowly across mid-to-upper back muscles with arms crossed over chest for temporary comfort.",
            safetyPrecaution = "OPTIONAL only. Avoid rolling directly over the lower spine, neck, joints, bones, bruises, or any injured/painful area."
        ),
        PrepRecoveryMovement(
            id = "recovery_foam_roll_glutes_quads",
            displayName = "Optional Gentle Foam Roll — Glutes & Quads",
            category = MovementCategory.ACTIVE_RECOVERY,
            reusedFromOriginal96 = false,
            defaultDurationSec = 60,
            defaultRepsLabel = "30s / side light pressure",
            isBilateralPerSide = true,
            requiredEquipment = "FOAM_ROLLER",
            targetMuscles = setOf("Glutes", "Quads", "Legs", "Mobility"),
            loadedRegions = setOf(BodyMapRegion.GLUTES, BodyMapRegion.QUADS, BodyMapRegion.KNEES),
            coachingCue = "Use light, tolerable pressure over muscle bellies only—never roll into sharp pain.",
            safetyPrecaution = "OPTIONAL only. Avoid bony prominences, knee/hip joints, acute strains, or inflamed areas. Foam rolling offers temporary comfort, not toxin flushing or structural fascia remodeling."
        ),
        // Reused from Original 96 for Active Recovery
        PrepRecoveryMovement(
            id = "cat_cow_mobility",
            displayName = "Cat-Cow Spinal Mobility Flow",
            category = MovementCategory.ACTIVE_RECOVERY,
            reusedFromOriginal96 = true,
            defaultDurationSec = 50,
            defaultRepsLabel = "8 slow breath-linked cycles",
            isBilateralPerSide = false,
            requiredEquipment = "BODYWEIGHT",
            targetMuscles = setOf("Back", "Lower Back", "Upper Back", "Mobility"),
            loadedRegions = setOf(BodyMapRegion.LOWER_BACK, BodyMapRegion.WRISTS, BodyMapRegion.KNEES),
            coachingCue = "Move gently between soft arch and smooth rounded upper back synced with calm exhales.",
            safetyPrecaution = "Keep range mild if lower back discomfort is active."
        ),
        PrepRecoveryMovement(
            id = "hip_90_90_switches",
            displayName = "Seated 90/90 Hip Mobility Switches",
            category = MovementCategory.ACTIVE_RECOVERY,
            reusedFromOriginal96 = true,
            defaultDurationSec = 60,
            defaultRepsLabel = "6 slow transitions / side",
            isBilateralPerSide = false,
            requiredEquipment = "BODYWEIGHT",
            targetMuscles = setOf("Glutes", "Hips", "Legs", "Mobility"),
            loadedRegions = setOf(BodyMapRegion.HIPS, BodyMapRegion.KNEES),
            coachingCue = "Support lightly with hands behind you and rotate both knees smoothly from side to side.",
            safetyPrecaution = "Keep motion inside a comfortable hip range; skip if knee or hip pinching occurs."
        ),
        PrepRecoveryMovement(
            id = "worlds_greatest_stretch",
            displayName = "World's Greatest Mobility Flow",
            category = MovementCategory.ACTIVE_RECOVERY,
            reusedFromOriginal96 = true,
            defaultDurationSec = 60,
            defaultRepsLabel = "4 slow controlled reps / side",
            isBilateralPerSide = true,
            requiredEquipment = "BODYWEIGHT",
            targetMuscles = setOf("Full Body", "Mobility", "Hips", "Upper Back"),
            loadedRegions = setOf(BodyMapRegion.HIPS, BodyMapRegion.KNEES, BodyMapRegion.SHOULDERS, BodyMapRegion.WRISTS),
            coachingCue = "Step smoothly into a supported lunge and rotate thoracic spine open slowly.",
            safetyPrecaution = "Skip or elevate hands on a bench if wrists, knees, or hips feel sore."
        ),
        PrepRecoveryMovement(
            id = "incline_treadmill_walk",
            displayName = "Easy Recovery Walk (Flat / Gentle Pace)",
            category = MovementCategory.ACTIVE_RECOVERY,
            reusedFromOriginal96 = true,
            defaultDurationSec = 300,
            defaultRepsLabel = "5–15 min conversational pace",
            isBilateralPerSide = false,
            requiredEquipment = "BODYWEIGHT",
            targetMuscles = setOf("Conditioning", "Legs", "Full Body"),
            loadedRegions = setOf(BodyMapRegion.KNEES, BodyMapRegion.ANKLES, BodyMapRegion.FEET),
            coachingCue = "Walk at an easy, conversational pace outdoors or flat indoors to promote blood flow without strain.",
            safetyPrecaution = "Keep incline flat and skip if foot, ankle, or knee pain is active."
        )
    )

    val byId: Map<String, PrepRecoveryMovement> = allMovements.associateBy { it.id }

    val newStageFMovementIds: Set<String> = allMovements
        .filter { !it.reusedFromOriginal96 }
        .map { it.id }
        .toSet()

    val reusedOriginal96MovementIds: Set<String> = allMovements
        .filter { it.reusedFromOriginal96 }
        .map { it.id }
        .toSet()

    fun byCategory(category: MovementCategory): List<PrepRecoveryMovement> =
        allMovements.filter { it.category == category }
}
