package com.example.data.db

import com.example.ui.three_d.Exercise3DAssetManifest

/**
 * Phase 5.6 — Universal Exercise Library Catalog (96 unique, non-duplicate exercises).
 *
 * Preservation guarantees:
 * - Preserves ALL 27 original BeastSeedData exercise IDs verbatim (zero broken workout history or PRs).
 * - Preserves ALL 6 animated 3D pilot GLB IDs (`incline_db_press`, `lat_pulldown`,
 *   `db_lateral_raise`, `incline_db_curl`, `romanian_deadlift`, `reverse_crunch`).
 * - Adds 69 carefully structured exercises across Chest, Back, Shoulders, Arms, Core, Glutes,
 *   Quadriceps, Hamstrings, Calves, Full-Body, Mobility, and Conditioning spanning Bodyweight,
 *   Dumbbells, Barbell, Cable, Machine, and Resistance Bands.
 * - Requires ZERO Room schema migration (uses existing `exercises` table with `insertExercisesIgnore`).
 */
object UniversalExerciseCatalog {

    data class ExerciseRichMetadata(
        val exerciseId: String,
        val muscleGroupCategory: String, // CHEST, BACK, SHOULDERS, ARMS, GLUTES, QUADS, HAMSTRINGS, CALVES, CORE, FULL_BODY, MOBILITY, CONDITIONING
        val equipmentCategory: String,   // BODYWEIGHT, DUMBBELLS, BARBELL, CABLES, MACHINES, BANDS
        val difficultyLevel: String,     // BEGINNER, INTERMEDIATE, ADVANCED
        val movementPattern: String      // HORIZONTAL_PUSH, VERTICAL_PUSH, HORIZONTAL_PULL, VERTICAL_PULL, HINGE, SQUAT, LUNGE, GLUTE_BRIDGE, ISOLATION, CORE_STABILITY, CORE_FLEXION, CARRY, MOBILITY, CONDITIONING
    )

    fun hasAnimated3DModel(exerciseId: String): Boolean =
        Exercise3DAssetManifest.specFor(exerciseId) != null

    fun visualizationModeLabel(exerciseId: String): String {
        val spec = Exercise3DAssetManifest.specFor(exerciseId) ?: return "Instructional Guide (No 3D Model Yet)"
        return spec.stageStatus.label
    }

    fun metadataFor(exercise: ExerciseEntity): ExerciseRichMetadata {
        return richMetadataById[exercise.id] ?: inferFallbackMetadata(exercise)
    }

    fun metadataForId(exerciseId: String): ExerciseRichMetadata? = richMetadataById[exerciseId]

    private fun inferFallbackMetadata(ex: ExerciseEntity): ExerciseRichMetadata {
        val m = ex.primaryMuscle.lowercase()
        val muscleCat = when {
            "chest" in m -> "CHEST"
            "lat" in m || "back" in m -> "BACK"
            "delt" in m || "shoulder" in m -> "SHOULDERS"
            "bicep" in m || "tricep" in m || "arm" in m -> "ARMS"
            "glute" in m -> "GLUTES"
            "quad" in m -> "QUADS"
            "hamstring" in m -> "HAMSTRINGS"
            "cal" in m -> "CALVES"
            "ab" in m || "core" in m -> "CORE"
            "mobil" in m -> "MOBILITY"
            "cond" in m || "cardio" in m -> "CONDITIONING"
            else -> "FULL_BODY"
        }
        val eq = ex.equipment.lowercase()
        val eqCat = when {
            ex.loadType == "BODYWEIGHT" || "bodyweight" in eq -> "BODYWEIGHT"
            "band" in eq -> "BANDS"
            "barbell" in eq || "ez-bar" in eq || "trap bar" in eq -> "BARBELL"
            "dumbbell" in eq || "kettlebell" in eq -> "DUMBBELLS"
            "cable" in eq -> "CABLES"
            else -> "MACHINES"
        }
        return ExerciseRichMetadata(
            exerciseId = ex.id,
            muscleGroupCategory = muscleCat,
            equipmentCategory = eqCat,
            difficultyLevel = if (ex.isCompound) "INTERMEDIATE" else "BEGINNER",
            movementPattern = if (ex.isCompound) "COMPOUND" else "ISOLATION"
        )
    }

    private fun ex(
        id: String,
        name: String,
        primaryMuscle: String,
        secondaryMuscles: String,
        equipment: String,
        loadType: String,
        isCompound: Boolean,
        defaultRestSec: Int,
        techniqueCues: String,
        commonMistakes: String,
        safetyNotes: String,
        alternatives: String
    ) = ExerciseEntity(
        id = id,
        name = name,
        primaryMuscle = primaryMuscle,
        secondaryMuscles = secondaryMuscles,
        equipment = equipment,
        loadType = loadType,
        isCompound = isCompound,
        defaultRestSec = defaultRestSec,
        techniqueCues = techniqueCues,
        commonMistakes = commonMistakes,
        safetyNotes = safetyNotes,
        alternatives = alternatives
    )

    /**
     * Complete 96-exercise catalog:
     * - First 27 entries are the exact original `BeastSeedData` exercises (IDs preserved verbatim).
     * - Remaining 69 entries expand universal coverage across all body parts & equipment types.
     */
    fun allExercises(original27: List<ExerciseEntity>): List<ExerciseEntity> =
        original27 + additional69Exercises()

    fun additional69Exercises(): List<ExerciseEntity> = listOf(
        // ===================== CHEST (+6 -> 11 total) =====================
        ex(
            id = "push_up",
            name = "Standard Push-Up",
            primaryMuscle = "Chest",
            secondaryMuscles = "Front Delts, Triceps, Core",
            equipment = "Bodyweight",
            loadType = "BODYWEIGHT",
            isCompound = true,
            defaultRestSec = 90,
            techniqueCues = "Hands slightly wider than shoulders, body in rigid plank line, elbows ~45°, lower chest close to floor and press smoothly.",
            commonMistakes = "Sagging hips, flaring elbows out to 90°, half-range reps.",
            safetyNotes = "Elevate hands on a bench or sturdy counter if wrists or shoulders feel strained.",
            alternatives = "Incline Push-Up, Flat Dumbbell Bench Press, Band Chest Press"
        ),
        ex(
            id = "incline_push_up",
            name = "Incline Push-Up",
            primaryMuscle = "Chest",
            secondaryMuscles = "Triceps, Front Delts, Core",
            equipment = "Bodyweight & Bench",
            loadType = "BODYWEIGHT",
            isCompound = true,
            defaultRestSec = 75,
            techniqueCues = "Place hands on a stable bench or box, brace glutes and core, lower chest to edge with controlled 2s tempo.",
            commonMistakes = "Letting lower back arch or rushing reps.",
            safetyNotes = "Beginner-friendly and joint-friendly upper-body push; ensure bench cannot slide.",
            alternatives = "Standard Push-Up, Flat Machine Chest Press"
        ),
        ex(
            id = "flat_db_bench_press",
            name = "Flat Dumbbell Bench Press",
            primaryMuscle = "Chest",
            secondaryMuscles = "Front Delts, Triceps",
            equipment = "Dumbbells & Bench",
            loadType = "DUMBBELL_PER_HAND",
            isCompound = true,
            defaultRestSec = 150,
            techniqueCues = "Feet planted firmly, scapulae retracted on bench, lower dumbbells beside mid-chest with ~45° elbows, press smoothly together.",
            commonMistakes = "Bouncing dumbbells off chest, losing upper-back tightness.",
            safetyNotes = "Kick weights up safely with thighs; use spotter near maximal effort.",
            alternatives = "Flat Machine Chest Press, Barbell Bench Press, Push-Up"
        ),
        ex(
            id = "barbell_bench_press",
            name = "Barbell Bench Press",
            primaryMuscle = "Chest",
            secondaryMuscles = "Front Delts, Triceps",
            equipment = "Barbell & Bench",
            loadType = "BARBELL_TOTAL",
            isCompound = true,
            defaultRestSec = 180,
            techniqueCues = "Eyes under bar, retract shoulder blades, touch bar gently at lower chest/sternum with vertical forearms, drive evenly to lockout.",
            commonMistakes = "Flaring elbows early, lifting hips off bench, bouncing bar off sternum.",
            safetyNotes = "Always set safety arms or train with a spotter when lifting heavy.",
            alternatives = "Flat Dumbbell Bench Press, Flat Machine Chest Press"
        ),
        ex(
            id = "band_chest_press",
            name = "Resistance Band Chest Press",
            primaryMuscle = "Chest",
            secondaryMuscles = "Front Delts, Triceps, Core",
            equipment = "Resistance Bands",
            loadType = "BAND",
            isCompound = true,
            defaultRestSec = 75,
            techniqueCues = "Anchor band securely at chest height behind you, stagger stance, press handles straight ahead and squeeze inner chest 1s.",
            commonMistakes = "Letting band snap arms backward or shrugging shoulders.",
            safetyNotes = "Inspect band for tears before anchoring; ideal home and travel pressing option.",
            alternatives = "Push-Up, Cable Chest Fly, Flat Dumbbell Bench Press"
        ),
        ex(
            id = "chest_dips",
            name = "Parallel Bar Chest Dip",
            primaryMuscle = "Chest",
            secondaryMuscles = "Triceps, Front Delts",
            equipment = "Dip Bars / Bodyweight",
            loadType = "BODYWEIGHT",
            isCompound = true,
            defaultRestSec = 150,
            techniqueCues = "Lean torso ~20–30° forward, keep shoulders depressed, lower until upper arms reach parallel, drive smoothly up.",
            commonMistakes = "Dropping too deep into anterior shoulder impingement or shrugging at top.",
            safetyNotes = "Use assisted dip machine or band if shoulders feel sharp anterior tension.",
            alternatives = "Incline Push-Up, Flat Dumbbell Bench Press, Cable Chest Fly"
        ),

        // ===================== BACK (+8 -> 12 total) =====================
        ex(
            id = "pull_up",
            name = "Pull-Up",
            primaryMuscle = "Lats",
            secondaryMuscles = "Upper Back, Biceps, Core",
            equipment = "Pull-Up Bar / Bodyweight",
            loadType = "BODYWEIGHT",
            isCompound = true,
            defaultRestSec = 180,
            techniqueCues = "Start from active dead hang with depressed shoulders, pull chest toward bar driving elbows down and back, control full descent.",
            commonMistakes = "Kipping/swinging legs, craning chin over bar with rounded shoulders.",
            safetyNotes = "Use Assisted Pull-Up or Band Lat Pulldown until you can hit 5 clean strict reps.",
            alternatives = "Assisted Pull-Up, Lat Pulldown, Inverted Row"
        ),
        ex(
            id = "assisted_pull_up",
            name = "Assisted Pull-Up",
            primaryMuscle = "Lats",
            secondaryMuscles = "Upper Back, Biceps",
            equipment = "Assisted Pull-Up Machine / Band",
            loadType = "MACHINE",
            isCompound = true,
            defaultRestSec = 150,
            techniqueCues = "Select counter-weight that allows strict 8–12 reps, pull shoulder blades down first, bring upper chest toward handles.",
            commonMistakes = "Rushing the bottom stretch or shrugging ears toward shoulders.",
            safetyNotes = "Step smoothly off assistance pad to prevent sudden rebound.",
            alternatives = "Lat Pulldown, Band Lat Pulldown, Inverted Row"
        ),
        ex(
            id = "inverted_row",
            name = "Inverted Bodyweight Row",
            primaryMuscle = "Upper Back",
            secondaryMuscles = "Lats, Rear Delts, Biceps, Core",
            equipment = "Bodyweight & Bar/Rings",
            loadType = "BODYWEIGHT",
            isCompound = true,
            defaultRestSec = 90,
            techniqueCues = "Set bar at waist height, hold rigid plank underneath, pull chest to bar squeezing shoulder blades together for 1s.",
            commonMistakes = "Sagging hips or pulling with wrists instead of driving elbows back.",
            safetyNotes = "Bend knees to make easier or elevate feet to increase difficulty.",
            alternatives = "Chest-Supported Row, Single-Arm Dumbbell Row, Band Seated Row"
        ),
        ex(
            id = "single_arm_db_row",
            name = "Single-Arm Dumbbell Row",
            primaryMuscle = "Lats",
            secondaryMuscles = "Upper Back, Rear Delts, Biceps",
            equipment = "Dumbbells & Bench",
            loadType = "DUMBBELL_PER_HAND",
            isCompound = true,
            defaultRestSec = 120,
            techniqueCues = "Brace hand and knee on bench with flat back, sweep dumbbell back toward hip pocket in a controlled arc.",
            commonMistakes = "Twisting torso wildly to heave weight up, pulling straight to armpit.",
            safetyNotes = "Keep spine neutral and avoid rounding lumbar region.",
            alternatives = "Chest-Supported Row, Seated Cable Row, Band Seated Row"
        ),
        ex(
            id = "barbell_bent_over_row",
            name = "Barbell Bent-Over Row",
            primaryMuscle = "Upper Back",
            secondaryMuscles = "Lats, Rear Delts, Hamstrings, Lower Back",
            equipment = "Barbell",
            loadType = "BARBELL_TOTAL",
            isCompound = true,
            defaultRestSec = 180,
            techniqueCues = "Hinge hips to ~45° torso angle with braced core, row bar smoothly toward lower ribs/navel, pause briefly and lower controlled.",
            commonMistakes = "Standing nearly upright and shrugging, rounding lower back.",
            safetyNotes = "Swap to Chest-Supported Row if experiencing lower-back fatigue or pain.",
            alternatives = "Chest-Supported Row, Single-Arm Dumbbell Row, Seated Cable Row"
        ),
        ex(
            id = "band_seated_row",
            name = "Resistance Band Seated Row",
            primaryMuscle = "Mid Back",
            secondaryMuscles = "Lats, Rear Delts, Biceps",
            equipment = "Resistance Bands",
            loadType = "BAND",
            isCompound = true,
            defaultRestSec = 75,
            techniqueCues = "Loop band securely around midfoot or low anchor, sit tall, pull handles to ribs while squeezing scapulae cleanly.",
            commonMistakes = "Slouching lower back or letting band jerk forward.",
            safetyNotes = "Ensure band is firmly centered under shoes so it cannot slip toward face.",
            alternatives = "Seated Cable Row, Inverted Row, Single-Arm Dumbbell Row"
        ),
        ex(
            id = "band_lat_pulldown",
            name = "Resistance Band Lat Pulldown",
            primaryMuscle = "Lats",
            secondaryMuscles = "Biceps, Mid Back",
            equipment = "Resistance Bands",
            loadType = "BAND",
            isCompound = true,
            defaultRestSec = 75,
            techniqueCues = "Anchor band overhead, kneel tall with braced ribs, pull elbows downward toward flanks and hold 1s peak contraction.",
            commonMistakes = "Flaring ribcage or shrugging shoulders upward.",
            safetyNotes = "Verify door/overhead anchor security before leaning tension onto band.",
            alternatives = "Lat Pulldown, Assisted Pull-Up, Single-Arm Cable Pulldown"
        ),
        ex(
            id = "straight_arm_cable_pulldown",
            name = "Straight-Arm Cable Pulldown",
            primaryMuscle = "Lats",
            secondaryMuscles = "Core, Triceps Long Head",
            equipment = "Cable Stack",
            loadType = "MACHINE",
            isCompound = false,
            defaultRestSec = 75,
            techniqueCues = "Slight hip hinge, soft locked elbows, sweep bar/rope in a wide arc down to thighs using pure shoulder extension.",
            commonMistakes = "Bending elbows into a triceps pushdown or swinging torso.",
            safetyNotes = "Great lat isolation with minimal biceps fatigue.",
            alternatives = "Single-Arm Cable Pulldown, Band Lat Pulldown"
        ),

        // ===================== SHOULDERS (+6 -> 10 total) =====================
        ex(
            id = "standing_barbell_ohp",
            name = "Standing Barbell Overhead Press",
            primaryMuscle = "Shoulders",
            secondaryMuscles = "Triceps, Upper Chest, Core",
            equipment = "Barbell",
            loadType = "BARBELL_TOTAL",
            isCompound = true,
            defaultRestSec = 180,
            techniqueCues = "Squeeze glutes and ribs down, press bar vertically past face and tuck head gently through at lockout.",
            commonMistakes = "Excessive lumbar hyperextension or using knee bounce (push press) unintentionally.",
            safetyNotes = "Swap to Seated Shoulder Press if lower back or overhead mobility is limited.",
            alternatives = "Seated Shoulder Press, Arnold Dumbbell Press"
        ),
        ex(
            id = "arnold_db_press",
            name = "Arnold Dumbbell Press",
            primaryMuscle = "Shoulders",
            secondaryMuscles = "Lateral Delts, Triceps",
            equipment = "Dumbbells & Bench",
            loadType = "DUMBBELL_PER_HAND",
            isCompound = true,
            defaultRestSec = 120,
            techniqueCues = "Start with palms facing you at chin height, smoothly rotate palms outward as you press overhead in a controlled arc.",
            commonMistakes = "Rushing rotation or pressing behind plane of ears.",
            safetyNotes = "Keep weight lighter than standard seated press to protect rotator cuff.",
            alternatives = "Seated Shoulder Press, Dumbbell Lateral Raise"
        ),
        ex(
            id = "pike_push_up",
            name = "Pike Push-Up",
            primaryMuscle = "Shoulders",
            secondaryMuscles = "Triceps, Upper Chest, Core",
            equipment = "Bodyweight",
            loadType = "BODYWEIGHT",
            isCompound = true,
            defaultRestSec = 90,
            techniqueCues = "Form an inverted V with hips high, lower crown of head slightly forward of hands in a tripod, press cleanly back.",
            commonMistakes = "Flaring elbows straight out or letting hips collapse.",
            safetyNotes = "Bend knees slightly if hamstrings are tight; avoid if experiencing wrist or shoulder pain.",
            alternatives = "Seated Shoulder Press, Band Overhead Press"
        ),
        ex(
            id = "cable_face_pull",
            name = "Cable Face Pull",
            primaryMuscle = "Rear Delts",
            secondaryMuscles = "External Rotators, Mid Traps, Rhomboids",
            equipment = "Cable Rope",
            loadType = "MACHINE",
            isCompound = false,
            defaultRestSec = 75,
            techniqueCues = "Set pulley at eye height, pull rope toward forehead while externally rotating forearms so thumbs point back.",
            commonMistakes = "Pulling too heavy with lower-back lean or letting elbows drop below wrists.",
            safetyNotes = "Premier shoulder-health and posture movement for desk workers.",
            alternatives = "Reverse Pec Deck, Band Pull-Apart"
        ),
        ex(
            id = "band_pull_apart",
            name = "Resistance Band Pull-Apart",
            primaryMuscle = "Rear Delts",
            secondaryMuscles = "Rhomboids, Mid Traps",
            equipment = "Resistance Bands",
            loadType = "BAND",
            isCompound = false,
            defaultRestSec = 60,
            techniqueCues = "Hold light band at shoulder height with straight arms, pull apart cleanly until band taps chest, pause 1s.",
            commonMistakes = "Shrugging upper traps or arching ribs.",
            safetyNotes = "Excellent warm-up and home rear-delt builder.",
            alternatives = "Cable Face Pull, Reverse Pec Deck, Bent-Over Rear Delt Fly"
        ),
        ex(
            id = "bent_over_db_rear_delt_fly",
            name = "Bent-Over Dumbbell Rear Delt Fly",
            primaryMuscle = "Rear Delts",
            secondaryMuscles = "Mid Traps, Rhomboids",
            equipment = "Dumbbells",
            loadType = "DUMBBELL_PER_HAND",
            isCompound = false,
            defaultRestSec = 75,
            techniqueCues = "Hinge forward with flat back (or chest on incline bench), sweep light dumbbells wide in a T/Y arc leading with back of hands.",
            commonMistakes = "Using torso momentum or heavy dumbbells that turn movement into a row.",
            safetyNotes = "Support chest on an incline bench if lower back fatigues.",
            alternatives = "Reverse Pec Deck, Cable Face Pull, Band Pull-Apart"
        ),

        // ===================== ARMS (+7 -> 12 total) =====================
        ex(
            id = "ez_bar_bicep_curl",
            name = "EZ-Bar Bicep Curl",
            primaryMuscle = "Biceps",
            secondaryMuscles = "Brachialis, Forearms",
            equipment = "Barbell / EZ-Bar",
            loadType = "BARBELL_TOTAL",
            isCompound = false,
            defaultRestSec = 90,
            techniqueCues = "Stand tall, elbows anchored by ribs, curl smoothly with angled wrist grip, lower under full 2–3s control.",
            commonMistakes = "Rocking lower back to swing bar upward.",
            safetyNotes = "Angled EZ-bar grip reduces wrist strain compared to straight barbell.",
            alternatives = "Incline Dumbbell Curl, Cable Bicep Curl, Hammer Curl"
        ),
        ex(
            id = "cable_bicep_curl",
            name = "Cable Bicep Curl",
            primaryMuscle = "Biceps",
            secondaryMuscles = "Forearms",
            equipment = "Cable Stack",
            loadType = "MACHINE",
            isCompound = false,
            defaultRestSec = 75,
            techniqueCues = "Stand slightly back from low pulley for constant tension, keep elbows quiet at sides, curl to full peak squeeze.",
            commonMistakes = "Elbows drifting high in front of shoulders.",
            safetyNotes = "Smooth constant cable curve is gentle on elbow tendons.",
            alternatives = "Incline Dumbbell Curl, Band Bicep Curl, Preacher Curl"
        ),
        ex(
            id = "band_bicep_curl",
            name = "Resistance Band Bicep Curl",
            primaryMuscle = "Biceps",
            secondaryMuscles = "Forearms",
            equipment = "Resistance Bands",
            loadType = "BAND",
            isCompound = false,
            defaultRestSec = 60,
            techniqueCues = "Stand firmly on center of band with feet shoulder-width, elbows pinned, curl smoothly and control eccentric.",
            commonMistakes = "Letting wrists bend backward or shrugging shoulders.",
            safetyNotes = "Widen foot stance to increase tension smoothly.",
            alternatives = "Hammer Curl, Cable Bicep Curl, Incline Dumbbell Curl"
        ),
        ex(
            id = "close_grip_push_up",
            name = "Close-Grip (Diamond) Push-Up",
            primaryMuscle = "Triceps",
            secondaryMuscles = "Chest, Front Delts, Core",
            equipment = "Bodyweight",
            loadType = "BODYWEIGHT",
            isCompound = true,
            defaultRestSec = 90,
            techniqueCues = "Place hands close under chest, keep elbows tracking cleanly back alongside ribs, press smoothly to lockout.",
            commonMistakes = "Flaring elbows wide or collapsing hips.",
            safetyNotes = "Elevate hands on bench if wrists feel pinched.",
            alternatives = "Triceps Rope Pushdown, Bench Triceps Dip"
        ),
        ex(
            id = "db_skullcrusher",
            name = "Dumbbell Lying Triceps Extension",
            primaryMuscle = "Triceps",
            secondaryMuscles = "Forearms",
            equipment = "Dumbbells & Bench",
            loadType = "DUMBBELL_PER_HAND",
            isCompound = false,
            defaultRestSec = 75,
            techniqueCues = "Lie flat with arms angled slightly back behind vertical, hinge at elbows lowering dumbbells beside ears, extend smoothly.",
            commonMistakes = "Letting elbows flare wide or dropping weight rapidly.",
            safetyNotes = "Warm up elbows first; neutral dumbbell grip is easier on joints than straight bar.",
            alternatives = "Overhead Triceps Extension, Triceps Rope Pushdown"
        ),
        ex(
            id = "band_triceps_pushdown",
            name = "Resistance Band Triceps Pushdown",
            primaryMuscle = "Triceps",
            secondaryMuscles = "Forearms",
            equipment = "Resistance Bands",
            loadType = "BAND",
            isCompound = false,
            defaultRestSec = 60,
            techniqueCues = "Anchor band overhead, pin elbows tightly to ribs, press down to full extension and pause 1s.",
            commonMistakes = "Leaning body weight over band instead of isolating elbow extension.",
            safetyNotes = "Joint-friendly home alternative to cable rope pushdowns.",
            alternatives = "Triceps Rope Pushdown, Close-Grip Push-Up"
        ),
        ex(
            id = "bench_triceps_dip",
            name = "Bench Triceps Dip",
            primaryMuscle = "Triceps",
            secondaryMuscles = "Front Delts, Chest",
            equipment = "Bodyweight & Bench",
            loadType = "BODYWEIGHT",
            isCompound = false,
            defaultRestSec = 75,
            techniqueCues = "Hands gripping edge of sturdy bench behind hips, keep back close to bench, lower to 90° elbow bend and press up.",
            commonMistakes = "Dropping shoulders below elbows causing anterior shoulder strain.",
            safetyNotes = "Keep range of motion comfortable; stop if front of shoulder pinches.",
            alternatives = "Close-Grip Push-Up, Triceps Rope Pushdown"
        ),

        // ===================== GLUTES (+8 -> 9 total) =====================
        ex(
            id = "bodyweight_glute_bridge",
            name = "Bodyweight Glute Bridge",
            primaryMuscle = "Glutes",
            secondaryMuscles = "Hamstrings, Core",
            equipment = "Bodyweight / Mat",
            loadType = "BODYWEIGHT",
            isCompound = true,
            defaultRestSec = 60,
            techniqueCues = "Lie supine with knees bent and heels near glutes, brace ribs down, drive through heels squeezing glutes 2s at top.",
            commonMistakes = "Overarching lower back instead of extending hips.",
            safetyNotes = "Beginner-friendly and low-back-safe glute builder.",
            alternatives = "Single-Leg Glute Bridge, Dumbbell Hip Thrust, Hip Thrust"
        ),
        ex(
            id = "single_leg_glute_bridge",
            name = "Single-Leg Glute Bridge",
            primaryMuscle = "Glutes",
            secondaryMuscles = "Hamstrings, Core",
            equipment = "Bodyweight / Mat",
            loadType = "BODYWEIGHT",
            isCompound = true,
            defaultRestSec = 75,
            techniqueCues = "Keep pelvis level while one leg is elevated, drive through planted heel to full hip lock, pause 1s at top.",
            commonMistakes = "Letting unsupported hip drop sideways or pushing off toes.",
            safetyNotes = "Great unilateral bodyweight glute progression with zero lumbar shear.",
            alternatives = "Bodyweight Glute Bridge, Dumbbell Hip Thrust"
        ),
        ex(
            id = "db_hip_thrust",
            name = "Dumbbell Hip Thrust",
            primaryMuscle = "Glutes",
            secondaryMuscles = "Hamstrings, Quads, Core",
            equipment = "Dumbbells & Bench",
            loadType = "DUMBBELL_PER_HAND",
            isCompound = true,
            defaultRestSec = 120,
            techniqueCues = "Upper back on sturdy bench, place dumbbell (with pad/towel) across hip crease, tuck chin, drive hips level with knees.",
            commonMistakes = "Hyperextending lumbar spine at top or positioning feet too far out.",
            safetyNotes = "Ensure bench is braced against a wall so it cannot slide.",
            alternatives = "Hip Thrust, Bodyweight Glute Bridge, Bulgarian Split Squat"
        ),
        ex(
            id = "cable_glute_kickback",
            name = "Cable Glute Kickback",
            primaryMuscle = "Glutes",
            secondaryMuscles = "Hamstrings, Core",
            equipment = "Cable Stack & Ankle Strap",
            loadType = "MACHINE",
            isCompound = false,
            defaultRestSec = 60,
            techniqueCues = "Slight forward lean bracing cable tower, extend working leg back and slightly out without arching lower back, squeeze glute 1s.",
            commonMistakes = "Swinging leg high by cranking lower back.",
            safetyNotes = "Control tempo rather than chasing heavy stack weights.",
            alternatives = "Resistance Band Glute Kickback, Machine Hip Abduction"
        ),
        ex(
            id = "band_glute_kickback",
            name = "Resistance Band Glute Kickback",
            primaryMuscle = "Glutes",
            secondaryMuscles = "Hamstrings, Core",
            equipment = "Resistance Bands",
            loadType = "BAND",
            isCompound = false,
            defaultRestSec = 60,
            techniqueCues = "Loop mini-band around ankles or thighs, brace core upright or quadruped, press heel back smoothly squeezing glute.",
            commonMistakes = "Rotating hips open or rushing reps.",
            safetyNotes = "Home-friendly glute isolation with gentle joint load.",
            alternatives = "Cable Glute Kickback, Single-Leg Glute Bridge"
        ),
        ex(
            id = "band_lateral_walk",
            name = "Resistance Band Lateral Monster Walk",
            primaryMuscle = "Glutes",
            secondaryMuscles = "Glute Medius, Hip Stabilizers",
            equipment = "Resistance Bands",
            loadType = "BAND",
            isCompound = false,
            defaultRestSec = 60,
            techniqueCues = "Place mini-band above knees or ankles, hold quarter-squat athletic stance, step laterally keeping toes pointed forward.",
            commonMistakes = "Letting knees cave inward or standing upright between steps.",
            safetyNotes = "Strengthens hip stabilizers to protect knees during squats and running.",
            alternatives = "Machine Hip Abduction, Band Glute Kickback"
        ),
        ex(
            id = "machine_hip_abduction",
            name = "Seated Machine Hip Abduction",
            primaryMuscle = "Glutes",
            secondaryMuscles = "Glute Medius, Upper Glutes",
            equipment = "Hip Abduction Machine",
            loadType = "MACHINE",
            isCompound = false,
            defaultRestSec = 75,
            techniqueCues = "Sit tall or slightly hinged forward, press knees smoothly outward against pads, pause 1s at peak contraction.",
            commonMistakes = "Bouncing weight stack rapidly.",
            safetyNotes = "Targets upper glutes and lateral hip stability cleanly.",
            alternatives = "Resistance Band Lateral Monster Walk, Cable Glute Kickback"
        ),
        ex(
            id = "step_up_glute_bias",
            name = "Glute-Biased Step-Up",
            primaryMuscle = "Glutes",
            secondaryMuscles = "Quads, Hamstrings, Balance",
            equipment = "Dumbbells & Box/Bench",
            loadType = "DUMBBELL_PER_HAND",
            isCompound = true,
            defaultRestSec = 90,
            techniqueCues = "Place full foot on knee-height box, hinge torso slightly forward, drive up through lead heel without pushing off trailing toes.",
            commonMistakes = "Launching off back foot or letting front knee collapse inward.",
            safetyNotes = "Start bodyweight-only to master controlled eccentric lowering.",
            alternatives = "Bulgarian Split Squat, Reverse Lunge"
        ),

        // ===================== QUADRICEPS (+8 -> 10 total) =====================
        ex(
            id = "bodyweight_squat",
            name = "Bodyweight Squat",
            primaryMuscle = "Quads",
            secondaryMuscles = "Glutes, Core",
            equipment = "Bodyweight",
            loadType = "BODYWEIGHT",
            isCompound = true,
            defaultRestSec = 60,
            techniqueCues = "Feet shoulder-width with toes slightly turned out, brace core, sit hips down and back keeping heels flat, stand smoothly.",
            commonMistakes = "Heels lifting off floor or knees caving inward.",
            safetyNotes = "Use box/chair tap target if learning depth or managing knee sensitivity.",
            alternatives = "Goblet Squat, Band Squat, Leg Press / Hack Squat"
        ),
        ex(
            id = "goblet_squat",
            name = "Dumbbell Goblet Squat",
            primaryMuscle = "Quads",
            secondaryMuscles = "Glutes, Core, Upper Back",
            equipment = "Dumbbells",
            loadType = "DUMBBELL_TOTAL",
            isCompound = true,
            defaultRestSec = 120,
            techniqueCues = "Hold single dumbbell vertically tight to chest, elbows tucked, squat deep between knees with tall torso, drive through mid-foot.",
            commonMistakes = "Letting dumbbell pull torso forward into rounded back.",
            safetyNotes = "Highly intuitive squat pattern for beginners and home lifters.",
            alternatives = "Bodyweight Squat, Barbell Back Squat, Leg Press / Hack Squat"
        ),
        ex(
            id = "barbell_back_squat",
            name = "Barbell Back Squat",
            primaryMuscle = "Quads",
            secondaryMuscles = "Glutes, Adductors, Core, Back",
            equipment = "Barbell & Squat Rack",
            loadType = "BARBELL_TOTAL",
            isCompound = true,
            defaultRestSec = 180,
            techniqueCues = "Set bar securely across upper traps, brace 360° core breath, break hips and knees evenly to comfortable parallel depth, drive up.",
            commonMistakes = "Knees caving inward, rising hips faster than chest, skipping rack safeties.",
            safetyNotes = "Always set squat rack safety bars at bottom depth before loading heavy.",
            alternatives = "Leg Press / Hack Squat, Goblet Squat, Barbell Front Squat"
        ),
        ex(
            id = "barbell_front_squat",
            name = "Barbell Front Squat",
            primaryMuscle = "Quads",
            secondaryMuscles = "Glutes, Upper Back, Core",
            equipment = "Barbell & Squat Rack",
            loadType = "BARBELL_TOTAL",
            isCompound = true,
            defaultRestSec = 180,
            techniqueCues = "Rest bar across front delts with high elbows (clean or cross-arm grip), stay very upright while descending deep.",
            commonMistakes = "Dropping elbows forward causing bar to roll off shoulders.",
            safetyNotes = "Use cross-arm grip or lifting straps if wrist flexibility is limited.",
            alternatives = "Goblet Squat, Leg Press / Hack Squat, Barbell Back Squat"
        ),
        ex(
            id = "bulgarian_split_squat",
            name = "Bulgarian Split Squat",
            primaryMuscle = "Quads",
            secondaryMuscles = "Glutes, Adductors, Core",
            equipment = "Dumbbells & Bench",
            loadType = "DUMBBELL_PER_HAND",
            isCompound = true,
            defaultRestSec = 120,
            techniqueCues = "Rear instep resting on bench behind you, torso upright for quads (or slight lean for glutes), drop back knee smoothly toward floor.",
            commonMistakes = "Standing too close to bench or letting front heel peel up.",
            safetyNotes = "Master bodyweight balance first before adding dumbbells.",
            alternatives = "Reverse Lunge, Walking Lunge, Glute-Biased Step-Up"
        ),
        ex(
            id = "walking_lunge",
            name = "Dumbbell Walking Lunge",
            primaryMuscle = "Quads",
            secondaryMuscles = "Glutes, Hamstrings, Calves",
            equipment = "Dumbbells",
            loadType = "DUMBBELL_PER_HAND",
            isCompound = true,
            defaultRestSec = 120,
            techniqueCues = "Take controlled stride forward, keep front shin near vertical, tap rear knee softly near floor and drive smoothly into next step.",
            commonMistakes = "Walking on a tightrope (narrow stance) causing wobbling.",
            safetyNotes = "Swap to Reverse Lunge if anterior knees feel sensitive.",
            alternatives = "Reverse Lunge, Bulgarian Split Squat, Goblet Squat"
        ),
        ex(
            id = "reverse_lunge",
            name = "Reverse Lunge",
            primaryMuscle = "Quads",
            secondaryMuscles = "Glutes, Hamstrings, Balance",
            equipment = "Bodyweight / Dumbbells",
            loadType = "DUMBBELL_PER_HAND",
            isCompound = true,
            defaultRestSec = 90,
            techniqueCues = "Step smoothly backward onto ball of rear foot, keep front heel grounded, lower controlled and drive up through lead leg.",
            commonMistakes = "Slamming rear knee onto floor or leaning back.",
            safetyNotes = "Generally more knee-friendly than forward lunges.",
            alternatives = "Glute-Biased Step-Up, Bulgarian Split Squat, Goblet Squat"
        ),
        ex(
            id = "band_squat",
            name = "Resistance Band Squat",
            primaryMuscle = "Quads",
            secondaryMuscles = "Glutes, Core",
            equipment = "Resistance Bands",
            loadType = "BAND",
            isCompound = true,
            defaultRestSec = 75,
            techniqueCues = "Stand on long loop band and loop top safely over shoulders, brace core, squat smoothly against accommodating band tension.",
            commonMistakes = "Letting band snap torso forward at bottom.",
            safetyNotes = "Excellent progressive home squat when dumbbells are unavailable.",
            alternatives = "Bodyweight Squat, Goblet Squat"
        ),

        // ===================== HAMSTRINGS (+5 -> 7 total) =====================
        ex(
            id = "db_romanian_deadlift",
            name = "Dumbbell Romanian Deadlift",
            primaryMuscle = "Hamstrings",
            secondaryMuscles = "Glutes, Upper Back, Core",
            equipment = "Dumbbells",
            loadType = "DUMBBELL_PER_HAND",
            isCompound = true,
            defaultRestSec = 150,
            techniqueCues = "Soft knees, keep dumbbells skimming close to thighs/shins, push hips straight back until deep hamstring stretch, squeeze glutes upright.",
            commonMistakes = "Rounding lower back or squatting knees too far forward.",
            safetyNotes = "Ideal home/gym hinge alternative to Barbell RDL.",
            alternatives = "Romanian Deadlift, Single-Leg Dumbbell RDL, Seated Leg Curl"
        ),
        ex(
            id = "single_leg_db_rdl",
            name = "Single-Leg Dumbbell RDL",
            primaryMuscle = "Hamstrings",
            secondaryMuscles = "Glutes, Foot/Ankle Stabilizers, Core",
            equipment = "Dumbbells",
            loadType = "DUMBBELL_PER_HAND",
            isCompound = true,
            defaultRestSec = 90,
            techniqueCues = "Keep hips squared to floor, hinge smoothly on planted soft knee (kickstand rear toe for balance if needed), drive hip forward.",
            commonMistakes = "Opening trailing hip sideways toward ceiling.",
            safetyNotes = "Use B-stance/kickstand rear toe to maximize stability and load cleanly.",
            alternatives = "Dumbbell Romanian Deadlift, Single-Leg Glute Bridge"
        ),
        ex(
            id = "lying_leg_curl",
            name = "Lying Leg Curl",
            primaryMuscle = "Hamstrings",
            secondaryMuscles = "Calves",
            equipment = "Lying Leg Curl Machine",
            loadType = "MACHINE",
            isCompound = false,
            defaultRestSec = 75,
            techniqueCues = "Press hips firmly into bench pad throughout curl, bring heels smoothly toward glutes, lower under 2–3s control.",
            commonMistakes = "Lifting hips off pad as weight gets heavy.",
            safetyNotes = "Keep ankles neutral and avoid jerking from lower back.",
            alternatives = "Seated Leg Curl, Slider Hamstring Curl"
        ),
        ex(
            id = "back_extension_45",
            name = "45° Glute-Ham Back Extension",
            primaryMuscle = "Hamstrings",
            secondaryMuscles = "Glutes, Spinal Erectors",
            equipment = "45° Hyperextension Bench",
            loadType = "BODYWEIGHT",
            isCompound = true,
            defaultRestSec = 90,
            techniqueCues = "Set pad just below hip crease, hinge cleanly at hips with neutral spine, drive up squeezing glutes and hamstrings to body line.",
            commonMistakes = "Hyperextending lumbar spine past neutral at the top.",
            safetyNotes = "Start bodyweight-only before holding a plate or dumbbell.",
            alternatives = "Dumbbell Romanian Deadlift, Bodyweight Glute Bridge"
        ),
        ex(
            id = "slider_hamstring_curl",
            name = "Bodyweight Slider Hamstring Curl",
            primaryMuscle = "Hamstrings",
            secondaryMuscles = "Glutes, Core",
            equipment = "Bodyweight / Towel or Sliders",
            loadType = "BODYWEIGHT",
            isCompound = false,
            defaultRestSec = 75,
            techniqueCues = "Lie supine in glute bridge with heels on towel/sliders, extend legs smoothly out and curl heels back while keeping hips lifted.",
            commonMistakes = "Dropping hips to floor during leg extension.",
            safetyNotes = "Effective zero-equipment hamstring isolation; perform eccentrics only if cramping.",
            alternatives = "Seated Leg Curl, Lying Leg Curl, Single-Leg Glute Bridge"
        ),

        // ===================== CALVES (+2 -> 4 total) =====================
        ex(
            id = "single_leg_bw_calf_raise",
            name = "Single-Leg Bodyweight Calf Raise",
            primaryMuscle = "Calves",
            secondaryMuscles = "Foot/Ankle Stabilizers",
            equipment = "Bodyweight & Step",
            loadType = "BODYWEIGHT",
            isCompound = false,
            defaultRestSec = 60,
            techniqueCues = "Lightly hold wall/railing for balance, pause 2s in full bottom stretch off step edge, rise high onto big toe ball and pause 1s.",
            commonMistakes = "Bouncing quickly through half range.",
            safetyNotes = "Slow stretch pause builds resilient calves and Achilles tendons.",
            alternatives = "Standing Calf Raise, Dumbbell Standing Calf Raise"
        ),
        ex(
            id = "db_standing_calf_raise",
            name = "Dumbbell Standing Calf Raise",
            primaryMuscle = "Calves",
            secondaryMuscles = "Grip, Ankle Stabilizers",
            equipment = "Dumbbells & Step",
            loadType = "DUMBBELL_PER_HAND",
            isCompound = false,
            defaultRestSec = 60,
            techniqueCues = "Hold dumbbells at sides on elevated block, lower heels below step for 2s stretch, press tall and squeeze 1s.",
            commonMistakes = "Bending knees or rushing reps.",
            safetyNotes = "Use a stable low block or stair step.",
            alternatives = "Standing Calf Raise, Single-Leg Bodyweight Calf Raise"
        ),

        // ===================== CORE (+6 -> 8 total) =====================
        ex(
            id = "forearm_plank",
            name = "Forearm Plank",
            primaryMuscle = "Core",
            secondaryMuscles = "Abs, Glutes, Shoulders",
            equipment = "Bodyweight / Mat",
            loadType = "BODYWEIGHT",
            isCompound = false,
            defaultRestSec = 60,
            techniqueCues = "Elbows under shoulders, gently tuck pelvis and brace abs/glutes, breathe steadily while holding a straight line.",
            commonMistakes = "Holding breath, sagging lower back, or hiking hips high.",
            safetyNotes = "Drop to knees or incline on bench if lower back sags or feels pressured.",
            alternatives = "Dead Bug, Bird Dog, Pallof Press"
        ),
        ex(
            id = "side_plank",
            name = "Side Plank",
            primaryMuscle = "Core",
            secondaryMuscles = "Obliques, Glute Medius, Shoulders",
            equipment = "Bodyweight / Mat",
            loadType = "BODYWEIGHT",
            isCompound = false,
            defaultRestSec = 60,
            techniqueCues = "Elbow directly under shoulder, lift hips into straight lateral line, keep chest open and breathe calmly.",
            commonMistakes = "Rolling hips forward or letting bottom shoulder shrug.",
            safetyNotes = "Bend bottom knee to 90° for an easier joint-friendly regression.",
            alternatives = "Pallof Press, Forearm Plank"
        ),
        ex(
            id = "dead_bug",
            name = "Dead Bug",
            primaryMuscle = "Core",
            secondaryMuscles = "Deep Abs, Hip Flexors",
            equipment = "Bodyweight / Mat",
            loadType = "BODYWEIGHT",
            isCompound = false,
            defaultRestSec = 60,
            techniqueCues = "Lie supine pressing lower back gently to mat, exhale slowly while extending opposite arm and leg without rib flare.",
            commonMistakes = "Letting lower back arch off floor or moving too fast.",
            safetyNotes = "Spine-friendly, low-impact core stability drill suitable for beginners and recovery.",
            alternatives = "Bird Dog, Pallof Press"
        ),
        ex(
            id = "bird_dog",
            name = "Bird Dog",
            primaryMuscle = "Core",
            secondaryMuscles = "Glutes, Upper Back, Lumbar Stabilizers",
            equipment = "Bodyweight / Mat",
            loadType = "BODYWEIGHT",
            isCompound = false,
            defaultRestSec = 60,
            techniqueCues = "Start on hands and knees with neutral spine, smoothly extend opposite arm and leg while keeping hips completely level.",
            commonMistakes = "Kicking heel too high and arching lower back.",
            safetyNotes = "Gentle, low-intra-abdominal-pressure stability exercise safe for most backs.",
            alternatives = "Dead Bug, Pallof Press"
        ),
        ex(
            id = "pallof_press",
            name = "Anti-Rotation Pallof Press",
            primaryMuscle = "Core",
            secondaryMuscles = "Obliques, Glutes, Shoulders",
            equipment = "Cable / Resistance Bands",
            loadType = "BAND",
            isCompound = false,
            defaultRestSec = 60,
            techniqueCues = "Stand sideways to chest-height cable or band, brace abs and press handle straight out from sternum resisting rotation for 2s.",
            commonMistakes = "Letting torso twist toward anchor or shrugging shoulders.",
            safetyNotes = "Spine-sparing anti-rotation core work without spinal flexion.",
            alternatives = "Side Plank, Dead Bug, Bird Dog"
        ),
        ex(
            id = "hanging_knee_raise",
            name = "Hanging Knee Raise",
            primaryMuscle = "Abs",
            secondaryMuscles = "Hip Flexors, Forearms",
            equipment = "Pull-Up Bar / Captain's Chair",
            loadType = "BODYWEIGHT",
            isCompound = false,
            defaultRestSec = 75,
            techniqueCues = "Hang steady without swinging, curl pelvis and knees up toward chest, lower slowly under control.",
            commonMistakes = "Swinging legs with momentum instead of flexing pelvis.",
            safetyNotes = "Use Captain's Chair forearm pads if grip limits core work.",
            alternatives = "Reverse Crunch, Dead Bug, Cable Crunch"
        ),

        // ===================== FULL-BODY (+5 -> 5 total) =====================
        ex(
            id = "conventional_deadlift",
            name = "Conventional Barbell Deadlift",
            primaryMuscle = "Full Body",
            secondaryMuscles = "Hamstrings, Glutes, Back, Core, Grip",
            equipment = "Barbell",
            loadType = "BARBELL_TOTAL",
            isCompound = true,
            defaultRestSec = 180,
            techniqueCues = "Bar over mid-foot, brace lats and 360° core breath, push floor away keeping bar glued to shins, lock hips tall without leaning back.",
            commonMistakes = "Jerking bar off floor with rounded back or hyperextending at top.",
            safetyNotes = "Prioritize crisp technique over maximal loads; swap to Trap Bar Deadlift or RDL if lumbar feels irritated.",
            alternatives = "Trap Bar Deadlift, Romanian Deadlift, Dumbbell Romanian Deadlift"
        ),
        ex(
            id = "trap_bar_deadlift",
            name = "Trap Bar (Hex) Deadlift",
            primaryMuscle = "Full Body",
            secondaryMuscles = "Quads, Glutes, Hamstrings, Traps",
            equipment = "Trap Bar / Barbell",
            loadType = "BARBELL_TOTAL",
            isCompound = true,
            defaultRestSec = 180,
            techniqueCues = "Stand centered inside hex bar, neutral grip handles, chest proud, brace core and drive legs straight through floor.",
            commonMistakes = "Letting bar tilt forward/back or rounding upper back.",
            safetyNotes = "Centered load lowers spinal shear compared to straight-bar deadlifts.",
            alternatives = "Conventional Barbell Deadlift, Dumbbell Romanian Deadlift, Goblet Squat"
        ),
        ex(
            id = "kettlebell_db_swing",
            name = "Kettlebell / Dumbbell Hinge Swing",
            primaryMuscle = "Full Body",
            secondaryMuscles = "Glutes, Hamstrings, Core, Conditioning",
            equipment = "Dumbbells / Kettlebell",
            loadType = "DUMBBELL_TOTAL",
            isCompound = true,
            defaultRestSec = 90,
            techniqueCues = "Explosive hip hinge (not a squat), hike weight high between thighs, snap hips forward floating bell to chest height.",
            commonMistakes = "Lifting weight with front delts or rounding lower back.",
            safetyNotes = "Maintain tight lats and neutral spine; stop if grip or lower back fatigues.",
            alternatives = "Dumbbell Romanian Deadlift, Bodyweight Glute Bridge"
        ),
        ex(
            id = "db_thruster",
            name = "Dumbbell Squat-to-Press Thruster",
            primaryMuscle = "Full Body",
            secondaryMuscles = "Quads, Glutes, Shoulders, Triceps, Core",
            equipment = "Dumbbells",
            loadType = "DUMBBELL_PER_HAND",
            isCompound = true,
            defaultRestSec = 120,
            techniqueCues = "Hold dumbbells at shoulder front-rack, squat smoothly to depth, use leg drive to press dumbbells overhead in one fluid motion.",
            commonMistakes = "Pressing early before hips extend or collapsing knees inward.",
            safetyNotes = "Select moderate dumbbells for crisp athletic form.",
            alternatives = "Goblet Squat, Seated Shoulder Press"
        ),
        ex(
            id = "farmer_carry",
            name = "Dumbbell Farmer's Carry",
            primaryMuscle = "Full Body",
            secondaryMuscles = "Grip, Upper Traps, Core, Glutes",
            equipment = "Dumbbells",
            loadType = "DUMBBELL_PER_HAND",
            isCompound = true,
            defaultRestSec = 90,
            techniqueCues = "Pick up heavy dumbbells with flat back, walk tall with packed shoulders, level hips, and brisk controlled steps.",
            commonMistakes = "Leaning side to side, shrugging shoulders, or looking down.",
            safetyNotes = "Set weights down with a squat/hinge rather than rounding spine.",
            alternatives = "Forearm Plank, Side Plank"
        ),

        // ===================== MOBILITY (+4 -> 4 total) =====================
        ex(
            id = "thoracic_open_book",
            name = "Thoracic Open-Book Rotation",
            primaryMuscle = "Mobility",
            secondaryMuscles = "Upper Back, Chest, Shoulders",
            equipment = "Bodyweight / Mat",
            loadType = "BODYWEIGHT",
            isCompound = false,
            defaultRestSec = 45,
            techniqueCues = "Lie on side with top knee stacked on floor/block, slowly sweep top arm open across body following hand with eyes and slow exhale.",
            commonMistakes = "Letting knees lift off floor so lower back twists instead of upper back.",
            safetyNotes = "Move gently within pain-free range; great warm-up for desk stiffness.",
            alternatives = "Cat-Cow Spinal Mobility, World's Greatest Stretch"
        ),
        ex(
            id = "worlds_greatest_stretch",
            name = "World's Greatest Mobility Flow",
            primaryMuscle = "Mobility",
            secondaryMuscles = "Hips, Hamstrings, Thoracic Spine, Ankles",
            equipment = "Bodyweight / Mat",
            loadType = "BODYWEIGHT",
            isCompound = true,
            defaultRestSec = 45,
            techniqueCues = "Step into deep runner's lunge, plant opposite hand, rotate lead elbow down toward instep then open chest skyward smoothly.",
            commonMistakes = "Rushing through transitions or holding breath.",
            safetyNotes = "Lower back knee to mat anytime for extra comfort.",
            alternatives = "Hip 90/90 Switches, Thoracic Open-Book Rotation"
        ),
        ex(
            id = "cat_cow_mobility",
            name = "Cat-Cow Spinal Mobility",
            primaryMuscle = "Mobility",
            secondaryMuscles = "Spine, Core, Neck",
            equipment = "Bodyweight / Mat",
            loadType = "BODYWEIGHT",
            isCompound = false,
            defaultRestSec = 30,
            techniqueCues = "On hands and knees, inhale gently opening chest while tilting pelvis, exhale rounding mid-back smoothly with relaxed neck.",
            commonMistakes = "Forcing painful end-ranges or moving rapidly.",
            safetyNotes = "Gentle daily spinal mobility suitable for warm-ups and active recovery.",
            alternatives = "Bird Dog, Thoracic Open-Book Rotation"
        ),
        ex(
            id = "hip_90_90_switches",
            name = "Seated 90/90 Hip Mobility Switches",
            primaryMuscle = "Mobility",
            secondaryMuscles = "Hip Internal/External Rotators, Glutes",
            equipment = "Bodyweight / Mat",
            loadType = "BODYWEIGHT",
            isCompound = false,
            defaultRestSec = 45,
            techniqueCues = "Sit tall with both knees bent 90°, smoothly rotate knees side to side keeping heels planted (use hands behind you if needed).",
            commonMistakes = "Forcing knee pain instead of rotating smoothly from the hip joint.",
            safetyNotes = "Elevate hips on a folded mat if tight hips cause lower-back rounding.",
            alternatives = "World's Greatest Stretch, Bodyweight Glute Bridge"
        ),

        // ===================== CONDITIONING (+4 -> 4 total) =====================
        ex(
            id = "incline_treadmill_walk",
            name = "Brisk Incline Treadmill Walk",
            primaryMuscle = "Conditioning",
            secondaryMuscles = "Glutes, Calves, Heart & Lungs",
            equipment = "Treadmill / Outdoor Walk",
            loadType = "BODYWEIGHT",
            isCompound = true,
            defaultRestSec = 60,
            techniqueCues = "Walk upright at conversational Zone-2 pace (5–10% incline) without death-gripping handrails.",
            commonMistakes = "Leaning heavily on rails which cuts incline benefit in half.",
            safetyNotes = "Low-impact joint-friendly cardiovascular conditioning suitable for all levels.",
            alternatives = "Rowing Ergometer Intervals, Jump Rope Conditioning"
        ),
        ex(
            id = "jump_rope_conditioning",
            name = "Jump Rope Conditioning Intervals",
            primaryMuscle = "Conditioning",
            secondaryMuscles = "Calves, Coordination, Aerobic Fitness",
            equipment = "Jump Rope / Bodyweight",
            loadType = "BODYWEIGHT",
            isCompound = true,
            defaultRestSec = 60,
            techniqueCues = "Soft springy landings on balls of feet, elbows tucked, turn rope cleanly with wrists in 30–60s intervals.",
            commonMistakes = "Jumping excessively high or landing flat-footed.",
            safetyNotes = "Avoid high-impact jumping if managing knee/ankle injury or pelvic-floor recovery.",
            alternatives = "Brisk Incline Treadmill Walk, Rowing Ergometer Intervals"
        ),
        ex(
            id = "mountain_climber_controlled",
            name = "Controlled Mountain Climber",
            primaryMuscle = "Conditioning",
            secondaryMuscles = "Core, Shoulders, Hip Flexors",
            equipment = "Bodyweight / Mat",
            loadType = "BODYWEIGHT",
            isCompound = true,
            defaultRestSec = 60,
            techniqueCues = "Hold strong high plank, alternate driving knees steadily toward chest while keeping hips level and breath rhythmic.",
            commonMistakes = "Bouncing hips sky-high or rushing with sloppy form.",
            safetyNotes = "Elevate hands on bench for lower impact or wrist comfort.",
            alternatives = "Forearm Plank, Brisk Incline Treadmill Walk"
        ),
        ex(
            id = "rowing_ergometer_intervals",
            name = "Rowing Ergometer Conditioning",
            primaryMuscle = "Conditioning",
            secondaryMuscles = "Legs, Back, Core, Aerobic Fitness",
            equipment = "Rowing Machine",
            loadType = "MACHINE",
            isCompound = true,
            defaultRestSec = 90,
            techniqueCues = "Drive powerfully with legs first, hinge slightly back, pull handle to lower ribs, then reverse smoothly (arms -> hips -> knees).",
            commonMistakes = "Pulling with arms before legs finish extending or setting damper to 10.",
            safetyNotes = "Use damper setting 4–6 for smooth low-impact full-body conditioning.",
            alternatives = "Brisk Incline Treadmill Walk, Kettlebell / Dumbbell Hinge Swing"
        )
    )

    private val richMetadataById: Map<String, ExerciseRichMetadata> = listOf(
        // Original 27
        ExerciseRichMetadata("incline_db_press", "CHEST", "DUMBBELLS", "INTERMEDIATE", "HORIZONTAL_PUSH"),
        ExerciseRichMetadata("flat_machine_chest_press", "CHEST", "MACHINES", "BEGINNER", "HORIZONTAL_PUSH"),
        ExerciseRichMetadata("seated_shoulder_press", "SHOULDERS", "DUMBBELLS", "INTERMEDIATE", "VERTICAL_PUSH"),
        ExerciseRichMetadata("cable_chest_fly", "CHEST", "CABLES", "BEGINNER", "ISOLATION"),
        ExerciseRichMetadata("db_lateral_raise", "SHOULDERS", "DUMBBELLS", "BEGINNER", "ISOLATION"),
        ExerciseRichMetadata("triceps_rope_pushdown", "ARMS", "CABLES", "BEGINNER", "ISOLATION"),
        ExerciseRichMetadata("overhead_triceps_ext", "ARMS", "CABLES", "INTERMEDIATE", "ISOLATION"),
        ExerciseRichMetadata("lat_pulldown", "BACK", "CABLES", "BEGINNER", "VERTICAL_PULL"),
        ExerciseRichMetadata("chest_supported_row", "BACK", "MACHINES", "BEGINNER", "HORIZONTAL_PULL"),
        ExerciseRichMetadata("single_arm_cable_pulldown", "BACK", "CABLES", "INTERMEDIATE", "VERTICAL_PULL"),
        ExerciseRichMetadata("reverse_pec_deck", "SHOULDERS", "MACHINES", "BEGINNER", "ISOLATION"),
        ExerciseRichMetadata("incline_db_curl", "ARMS", "DUMBBELLS", "INTERMEDIATE", "ISOLATION"),
        ExerciseRichMetadata("hammer_curl", "ARMS", "DUMBBELLS", "BEGINNER", "ISOLATION"),
        ExerciseRichMetadata("leg_press_hack_squat", "QUADS", "MACHINES", "BEGINNER", "SQUAT"),
        ExerciseRichMetadata("romanian_deadlift", "HAMSTRINGS", "BARBELL", "INTERMEDIATE", "HINGE"),
        ExerciseRichMetadata("leg_extension", "QUADS", "MACHINES", "BEGINNER", "ISOLATION"),
        ExerciseRichMetadata("seated_leg_curl", "HAMSTRINGS", "MACHINES", "BEGINNER", "ISOLATION"),
        ExerciseRichMetadata("standing_calf_raise", "CALVES", "MACHINES", "BEGINNER", "ISOLATION"),
        ExerciseRichMetadata("cable_crunch", "CORE", "CABLES", "INTERMEDIATE", "CORE_FLEXION"),
        ExerciseRichMetadata("incline_machine_press", "CHEST", "MACHINES", "BEGINNER", "HORIZONTAL_PUSH"),
        ExerciseRichMetadata("seated_cable_row", "BACK", "CABLES", "BEGINNER", "HORIZONTAL_PULL"),
        ExerciseRichMetadata("pec_deck_fly", "CHEST", "MACHINES", "BEGINNER", "ISOLATION"),
        ExerciseRichMetadata("cable_lateral_raise", "SHOULDERS", "CABLES", "BEGINNER", "ISOLATION"),
        ExerciseRichMetadata("preacher_curl", "ARMS", "MACHINES", "BEGINNER", "ISOLATION"),
        ExerciseRichMetadata("hip_thrust", "GLUTES", "BARBELL", "INTERMEDIATE", "GLUTE_BRIDGE"),
        ExerciseRichMetadata("seated_calf_raise", "CALVES", "MACHINES", "BEGINNER", "ISOLATION"),
        ExerciseRichMetadata("reverse_crunch", "CORE", "BODYWEIGHT", "BEGINNER", "CORE_FLEXION"),

        // Additional 69
        ExerciseRichMetadata("push_up", "CHEST", "BODYWEIGHT", "BEGINNER", "HORIZONTAL_PUSH"),
        ExerciseRichMetadata("incline_push_up", "CHEST", "BODYWEIGHT", "BEGINNER", "HORIZONTAL_PUSH"),
        ExerciseRichMetadata("flat_db_bench_press", "CHEST", "DUMBBELLS", "INTERMEDIATE", "HORIZONTAL_PUSH"),
        ExerciseRichMetadata("barbell_bench_press", "CHEST", "BARBELL", "INTERMEDIATE", "HORIZONTAL_PUSH"),
        ExerciseRichMetadata("band_chest_press", "CHEST", "BANDS", "BEGINNER", "HORIZONTAL_PUSH"),
        ExerciseRichMetadata("chest_dips", "CHEST", "BODYWEIGHT", "ADVANCED", "HORIZONTAL_PUSH"),

        ExerciseRichMetadata("pull_up", "BACK", "BODYWEIGHT", "ADVANCED", "VERTICAL_PULL"),
        ExerciseRichMetadata("assisted_pull_up", "BACK", "MACHINES", "BEGINNER", "VERTICAL_PULL"),
        ExerciseRichMetadata("inverted_row", "BACK", "BODYWEIGHT", "BEGINNER", "HORIZONTAL_PULL"),
        ExerciseRichMetadata("single_arm_db_row", "BACK", "DUMBBELLS", "BEGINNER", "HORIZONTAL_PULL"),
        ExerciseRichMetadata("barbell_bent_over_row", "BACK", "BARBELL", "INTERMEDIATE", "HORIZONTAL_PULL"),
        ExerciseRichMetadata("band_seated_row", "BACK", "BANDS", "BEGINNER", "HORIZONTAL_PULL"),
        ExerciseRichMetadata("band_lat_pulldown", "BACK", "BANDS", "BEGINNER", "VERTICAL_PULL"),
        ExerciseRichMetadata("straight_arm_cable_pulldown", "BACK", "CABLES", "INTERMEDIATE", "VERTICAL_PULL"),

        ExerciseRichMetadata("standing_barbell_ohp", "SHOULDERS", "BARBELL", "INTERMEDIATE", "VERTICAL_PUSH"),
        ExerciseRichMetadata("arnold_db_press", "SHOULDERS", "DUMBBELLS", "INTERMEDIATE", "VERTICAL_PUSH"),
        ExerciseRichMetadata("pike_push_up", "SHOULDERS", "BODYWEIGHT", "INTERMEDIATE", "VERTICAL_PUSH"),
        ExerciseRichMetadata("cable_face_pull", "SHOULDERS", "CABLES", "BEGINNER", "HORIZONTAL_PULL"),
        ExerciseRichMetadata("band_pull_apart", "SHOULDERS", "BANDS", "BEGINNER", "HORIZONTAL_PULL"),
        ExerciseRichMetadata("bent_over_db_rear_delt_fly", "SHOULDERS", "DUMBBELLS", "BEGINNER", "ISOLATION"),

        ExerciseRichMetadata("ez_bar_bicep_curl", "ARMS", "BARBELL", "BEGINNER", "ISOLATION"),
        ExerciseRichMetadata("cable_bicep_curl", "ARMS", "CABLES", "BEGINNER", "ISOLATION"),
        ExerciseRichMetadata("band_bicep_curl", "ARMS", "BANDS", "BEGINNER", "ISOLATION"),
        ExerciseRichMetadata("close_grip_push_up", "ARMS", "BODYWEIGHT", "INTERMEDIATE", "HORIZONTAL_PUSH"),
        ExerciseRichMetadata("db_skullcrusher", "ARMS", "DUMBBELLS", "INTERMEDIATE", "ISOLATION"),
        ExerciseRichMetadata("band_triceps_pushdown", "ARMS", "BANDS", "BEGINNER", "ISOLATION"),
        ExerciseRichMetadata("bench_triceps_dip", "ARMS", "BODYWEIGHT", "BEGINNER", "HORIZONTAL_PUSH"),

        ExerciseRichMetadata("bodyweight_glute_bridge", "GLUTES", "BODYWEIGHT", "BEGINNER", "GLUTE_BRIDGE"),
        ExerciseRichMetadata("single_leg_glute_bridge", "GLUTES", "BODYWEIGHT", "INTERMEDIATE", "GLUTE_BRIDGE"),
        ExerciseRichMetadata("db_hip_thrust", "GLUTES", "DUMBBELLS", "INTERMEDIATE", "GLUTE_BRIDGE"),
        ExerciseRichMetadata("cable_glute_kickback", "GLUTES", "CABLES", "BEGINNER", "ISOLATION"),
        ExerciseRichMetadata("band_glute_kickback", "GLUTES", "BANDS", "BEGINNER", "ISOLATION"),
        ExerciseRichMetadata("band_lateral_walk", "GLUTES", "BANDS", "BEGINNER", "ISOLATION"),
        ExerciseRichMetadata("machine_hip_abduction", "GLUTES", "MACHINES", "BEGINNER", "ISOLATION"),
        ExerciseRichMetadata("step_up_glute_bias", "GLUTES", "DUMBBELLS", "INTERMEDIATE", "LUNGE"),

        ExerciseRichMetadata("bodyweight_squat", "QUADS", "BODYWEIGHT", "BEGINNER", "SQUAT"),
        ExerciseRichMetadata("goblet_squat", "QUADS", "DUMBBELLS", "BEGINNER", "SQUAT"),
        ExerciseRichMetadata("barbell_back_squat", "QUADS", "BARBELL", "ADVANCED", "SQUAT"),
        ExerciseRichMetadata("barbell_front_squat", "QUADS", "BARBELL", "ADVANCED", "SQUAT"),
        ExerciseRichMetadata("bulgarian_split_squat", "QUADS", "DUMBBELLS", "INTERMEDIATE", "LUNGE"),
        ExerciseRichMetadata("walking_lunge", "QUADS", "DUMBBELLS", "INTERMEDIATE", "LUNGE"),
        ExerciseRichMetadata("reverse_lunge", "QUADS", "BODYWEIGHT", "BEGINNER", "LUNGE"),
        ExerciseRichMetadata("band_squat", "QUADS", "BANDS", "BEGINNER", "SQUAT"),

        ExerciseRichMetadata("db_romanian_deadlift", "HAMSTRINGS", "DUMBBELLS", "INTERMEDIATE", "HINGE"),
        ExerciseRichMetadata("single_leg_db_rdl", "HAMSTRINGS", "DUMBBELLS", "INTERMEDIATE", "HINGE"),
        ExerciseRichMetadata("lying_leg_curl", "HAMSTRINGS", "MACHINES", "BEGINNER", "ISOLATION"),
        ExerciseRichMetadata("back_extension_45", "HAMSTRINGS", "BODYWEIGHT", "BEGINNER", "HINGE"),
        ExerciseRichMetadata("slider_hamstring_curl", "HAMSTRINGS", "BODYWEIGHT", "INTERMEDIATE", "ISOLATION"),

        ExerciseRichMetadata("single_leg_bw_calf_raise", "CALVES", "BODYWEIGHT", "BEGINNER", "ISOLATION"),
        ExerciseRichMetadata("db_standing_calf_raise", "CALVES", "DUMBBELLS", "BEGINNER", "ISOLATION"),

        ExerciseRichMetadata("forearm_plank", "CORE", "BODYWEIGHT", "BEGINNER", "CORE_STABILITY"),
        ExerciseRichMetadata("side_plank", "CORE", "BODYWEIGHT", "BEGINNER", "CORE_STABILITY"),
        ExerciseRichMetadata("dead_bug", "CORE", "BODYWEIGHT", "BEGINNER", "CORE_STABILITY"),
        ExerciseRichMetadata("bird_dog", "CORE", "BODYWEIGHT", "BEGINNER", "CORE_STABILITY"),
        ExerciseRichMetadata("pallof_press", "CORE", "BANDS", "BEGINNER", "CORE_STABILITY"),
        ExerciseRichMetadata("hanging_knee_raise", "CORE", "BODYWEIGHT", "INTERMEDIATE", "CORE_FLEXION"),

        ExerciseRichMetadata("conventional_deadlift", "FULL_BODY", "BARBELL", "ADVANCED", "HINGE"),
        ExerciseRichMetadata("trap_bar_deadlift", "FULL_BODY", "BARBELL", "INTERMEDIATE", "HINGE"),
        ExerciseRichMetadata("kettlebell_db_swing", "FULL_BODY", "DUMBBELLS", "INTERMEDIATE", "HINGE"),
        ExerciseRichMetadata("db_thruster", "FULL_BODY", "DUMBBELLS", "INTERMEDIATE", "SQUAT"),
        ExerciseRichMetadata("farmer_carry", "FULL_BODY", "DUMBBELLS", "BEGINNER", "CARRY"),

        ExerciseRichMetadata("thoracic_open_book", "MOBILITY", "BODYWEIGHT", "BEGINNER", "MOBILITY"),
        ExerciseRichMetadata("worlds_greatest_stretch", "MOBILITY", "BODYWEIGHT", "BEGINNER", "MOBILITY"),
        ExerciseRichMetadata("cat_cow_mobility", "MOBILITY", "BODYWEIGHT", "BEGINNER", "MOBILITY"),
        ExerciseRichMetadata("hip_90_90_switches", "MOBILITY", "BODYWEIGHT", "BEGINNER", "MOBILITY"),

        ExerciseRichMetadata("incline_treadmill_walk", "CONDITIONING", "MACHINES", "BEGINNER", "CONDITIONING"),
        ExerciseRichMetadata("jump_rope_conditioning", "CONDITIONING", "BODYWEIGHT", "INTERMEDIATE", "CONDITIONING"),
        ExerciseRichMetadata("mountain_climber_controlled", "CONDITIONING", "BODYWEIGHT", "BEGINNER", "CONDITIONING"),
        ExerciseRichMetadata("rowing_ergometer_intervals", "CONDITIONING", "MACHINES", "INTERMEDIATE", "CONDITIONING")
    ).associateBy { it.exerciseId }
}
