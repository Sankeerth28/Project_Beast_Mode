package com.example.ui.three_d

import com.example.R

/**
 * Modular manifest entries for Phase 5.8 Stage D (25 strength exercises) and Stage E
 * (21 calves/core/full-body/mobility/conditioning exercises), completing the original
 * 96/96 animated 3D exercise catalog.
 *
 * Kept separate from Exercise3DModels.kt for modularity and file-size discipline.
 * Every byte count, triangle count, clip name, and verification boolean matches
 * `app/src/main/assets/models/exercise_3d_manifest.json`.
 */
internal object Exercise3DStageDEManifestEntries {

    fun buildStageDAndESpecs(
        specFactory: (
            exerciseId: String,
            displayName: String,
            majorGroup: String,
            assetPath: String,
            fileSizeBytes: Int,
            triangleCount: Int,
            nodeCount: Int,
            clipName: String,
            animationChannelCount: Int,
            defaultDurationSec: Float,
            primaryMuscleMaterials: Set<String>,
            secondaryMuscleMaterials: Set<String>,
            thumbnailDrawableName: String,
            thumbnailSizeBytes: Int,
            defaultCameraPreset: CameraPreset,
            cameraTargetY: Float,
            stageStatus: StageCoverageStatus
        ) -> Exercise3DAssetSpec
    ): Map<String, Exercise3DAssetSpec> = linkedMapOf(
        // ---------------- 25 PHASE 5.8 STAGE D ANIMATED EXERCISES ----------------
        "close_grip_push_up" to specFactory(
            "close_grip_push_up", "Close-Grip (Diamond) Push-Up", "Arms",
            "models/close_grip_push_up.glb", 200452, 5228, 24,
            "CloseGripPushUp_Rep", 15, 2.6f,
            setOf("mat_muscle_primary_triceps"),
            setOf("mat_muscle_secondary_chest", "mat_muscle_secondary_front_delts", "mat_muscle_secondary_abs"),
            "thumb_ex_close_grip_push_up", 13212, CameraPreset.SIDE, -0.22f,
            StageCoverageStatus.COMPLETED_STAGE_D
        ),
        "db_skullcrusher" to specFactory(
            "db_skullcrusher", "Dumbbell Lying Triceps Extension", "Arms",
            "models/db_skullcrusher.glb", 160052, 4064, 26,
            "DbSkullcrusher_Rep", 17, 2.8f,
            setOf("mat_muscle_primary_triceps"),
            setOf("mat_muscle_secondary_forearms"),
            "thumb_ex_db_skullcrusher", 15295, CameraPreset.THREE_QUARTER, -0.06f,
            StageCoverageStatus.COMPLETED_STAGE_D
        ),
        "band_triceps_pushdown" to specFactory(
            "band_triceps_pushdown", "Resistance Band Triceps Pushdown", "Arms",
            "models/band_triceps_pushdown.glb", 153424, 3940, 26,
            "BandTricepsPushdown_Rep", 17, 2.6f,
            setOf("mat_muscle_primary_triceps"),
            setOf("mat_muscle_secondary_forearms"),
            "thumb_ex_band_triceps_pushdown", 15401, CameraPreset.SIDE, 0.04f,
            StageCoverageStatus.COMPLETED_STAGE_D
        ),
        "bench_triceps_dip" to specFactory(
            "bench_triceps_dip", "Bench Triceps Dip", "Arms",
            "models/bench_triceps_dip.glb", 169052, 4424, 24,
            "BenchTricepsDip_Rep", 13, 2.7f,
            setOf("mat_muscle_primary_triceps"),
            setOf("mat_muscle_secondary_front_delts", "mat_muscle_secondary_chest"),
            "thumb_ex_bench_triceps_dip", 14203, CameraPreset.SIDE, -0.12f,
            StageCoverageStatus.COMPLETED_STAGE_D
        ),
        "bodyweight_glute_bridge" to specFactory(
            "bodyweight_glute_bridge", "Bodyweight Glute Bridge", "Legs",
            "models/bodyweight_glute_bridge.glb", 186132, 4908, 24,
            "BodyweightGluteBridge_Rep", 13, 2.8f,
            setOf("mat_muscle_primary_glutes"),
            setOf("mat_muscle_secondary_hamstrings", "mat_muscle_secondary_abs"),
            "thumb_ex_bodyweight_glute_bridge", 14536, CameraPreset.SIDE, -0.20f,
            StageCoverageStatus.COMPLETED_STAGE_D
        ),
        "single_leg_glute_bridge" to specFactory(
            "single_leg_glute_bridge", "Single-Leg Glute Bridge", "Legs",
            "models/single_leg_glute_bridge.glb", 186136, 4908, 24,
            "SingleLegGluteBridge_Rep", 13, 2.9f,
            setOf("mat_muscle_primary_glutes"),
            setOf("mat_muscle_secondary_hamstrings", "mat_muscle_secondary_abs"),
            "thumb_ex_single_leg_glute_bridge", 14623, CameraPreset.SIDE, -0.14f,
            StageCoverageStatus.COMPLETED_STAGE_D
        ),
        "db_hip_thrust" to specFactory(
            "db_hip_thrust", "Dumbbell Hip Thrust", "Legs",
            "models/db_hip_thrust.glb", 212196, 5516, 25,
            "DbHipThrust_Rep", 14, 3.0f,
            setOf("mat_muscle_primary_glutes"),
            setOf("mat_muscle_secondary_hamstrings", "mat_muscle_secondary_quads", "mat_muscle_secondary_abs"),
            "thumb_ex_db_hip_thrust", 13235, CameraPreset.SIDE, -0.12f,
            StageCoverageStatus.COMPLETED_STAGE_D
        ),
        "cable_glute_kickback" to specFactory(
            "cable_glute_kickback", "Cable Glute Kickback", "Legs",
            "models/cable_glute_kickback.glb", 203468, 5212, 26,
            "CableGluteKickback_Rep", 17, 2.8f,
            setOf("mat_muscle_primary_glutes"),
            setOf("mat_muscle_secondary_hamstrings", "mat_muscle_secondary_abs"),
            "thumb_ex_cable_glute_kickback", 15697, CameraPreset.SIDE, 0.02f,
            StageCoverageStatus.COMPLETED_STAGE_D
        ),
        "band_glute_kickback" to specFactory(
            "band_glute_kickback", "Resistance Band Glute Kickback", "Legs",
            "models/band_glute_kickback.glb", 191368, 4980, 25,
            "BandGluteKickback_Rep", 15, 2.7f,
            setOf("mat_muscle_primary_glutes"),
            setOf("mat_muscle_secondary_hamstrings", "mat_muscle_secondary_abs"),
            "thumb_ex_band_glute_kickback", 15200, CameraPreset.SIDE, 0.02f,
            StageCoverageStatus.COMPLETED_STAGE_D
        ),
        "band_lateral_walk" to specFactory(
            "band_lateral_walk", "Resistance Band Lateral Monster Walk", "Legs",
            "models/band_lateral_walk.glb", 188792, 4904, 25,
            "BandLateralWalk_Cycle", 19, 3.0f,
            setOf("mat_muscle_primary_glutes"),
            setOf("mat_muscle_secondary_quads", "mat_muscle_secondary_abs"),
            "thumb_ex_band_lateral_walk", 14319, CameraPreset.FRONT, -0.02f,
            StageCoverageStatus.COMPLETED_STAGE_D
        ),
        "machine_hip_abduction" to specFactory(
            "machine_hip_abduction", "Seated Machine Hip Abduction", "Legs",
            "models/machine_hip_abduction.glb", 175448, 4400, 26,
            "MachineHipAbduction_Rep", 15, 2.8f,
            setOf("mat_muscle_primary_glutes"),
            setOf("mat_muscle_secondary_quads"),
            "thumb_ex_machine_hip_abduction", 14154, CameraPreset.FRONT, -0.04f,
            StageCoverageStatus.COMPLETED_STAGE_D
        ),
        "step_up_glute_bias" to specFactory(
            "step_up_glute_bias", "Glute-Biased Step-Up", "Legs",
            "models/step_up_glute_bias.glb", 179400, 4628, 26,
            "StepUpGluteBias_Rep", 17, 3.0f,
            setOf("mat_muscle_primary_glutes"),
            setOf("mat_muscle_secondary_quads", "mat_muscle_secondary_hamstrings"),
            "thumb_ex_step_up_glute_bias", 13531, CameraPreset.THREE_QUARTER, 0.06f,
            StageCoverageStatus.COMPLETED_STAGE_D
        ),
        "bodyweight_squat" to specFactory(
            "bodyweight_squat", "Bodyweight Squat", "Legs",
            "models/bodyweight_squat.glb", 182720, 4872, 23,
            "BodyweightSquat_Rep", 13, 2.8f,
            setOf("mat_muscle_primary_quads"),
            setOf("mat_muscle_secondary_glutes", "mat_muscle_secondary_abs"),
            "thumb_ex_bodyweight_squat", 13143, CameraPreset.THREE_QUARTER, -0.02f,
            StageCoverageStatus.COMPLETED_STAGE_D
        ),
        "goblet_squat" to specFactory(
            "goblet_squat", "Dumbbell Goblet Squat", "Legs",
            "models/goblet_squat.glb", 205440, 5392, 24,
            "GobletSquat_Rep", 15, 2.9f,
            setOf("mat_muscle_primary_quads"),
            setOf("mat_muscle_secondary_glutes", "mat_muscle_secondary_abs", "mat_muscle_secondary_upper_back"),
            "thumb_ex_goblet_squat", 12833, CameraPreset.THREE_QUARTER, -0.02f,
            StageCoverageStatus.COMPLETED_STAGE_D
        ),
        "barbell_back_squat" to specFactory(
            "barbell_back_squat", "Barbell Back Squat", "Legs",
            "models/barbell_back_squat.glb", 229784, 6012, 25,
            "BarbellBackSquat_Rep", 14, 3.2f,
            setOf("mat_muscle_primary_quads"),
            setOf("mat_muscle_secondary_glutes", "mat_muscle_secondary_lower_back", "mat_muscle_secondary_abs"),
            "thumb_ex_barbell_back_squat", 15172, CameraPreset.THREE_QUARTER, 0.04f,
            StageCoverageStatus.COMPLETED_STAGE_D
        ),
        "barbell_front_squat" to specFactory(
            "barbell_front_squat", "Barbell Front Squat", "Legs",
            "models/barbell_front_squat.glb", 231268, 6060, 25,
            "BarbellFrontSquat_Rep", 14, 3.2f,
            setOf("mat_muscle_primary_quads"),
            setOf("mat_muscle_secondary_glutes", "mat_muscle_secondary_upper_back", "mat_muscle_secondary_abs"),
            "thumb_ex_barbell_front_squat", 15128, CameraPreset.THREE_QUARTER, 0.04f,
            StageCoverageStatus.COMPLETED_STAGE_D
        ),
        "bulgarian_split_squat" to specFactory(
            "bulgarian_split_squat", "Bulgarian Split Squat", "Legs",
            "models/bulgarian_split_squat.glb", 199408, 5104, 26,
            "BulgarianSplitSquat_Rep", 17, 3.0f,
            setOf("mat_muscle_primary_quads"),
            setOf("mat_muscle_secondary_glutes", "mat_muscle_secondary_abs"),
            "thumb_ex_bulgarian_split_squat", 13501, CameraPreset.SIDE, -0.02f,
            StageCoverageStatus.COMPLETED_STAGE_D
        ),
        "walking_lunge" to specFactory(
            "walking_lunge", "Dumbbell Walking Lunge", "Legs",
            "models/walking_lunge.glb", 188864, 4928, 25,
            "WalkingLunge_Alternating", 17, 3.6f,
            setOf("mat_muscle_primary_quads"),
            setOf("mat_muscle_secondary_glutes", "mat_muscle_secondary_hamstrings", "mat_muscle_secondary_calves"),
            "thumb_ex_walking_lunge", 13337, CameraPreset.SIDE, -0.02f,
            StageCoverageStatus.COMPLETED_STAGE_D
        ),
        "reverse_lunge" to specFactory(
            "reverse_lunge", "Reverse Lunge", "Legs",
            "models/reverse_lunge.glb", 175460, 4592, 25,
            "ReverseLunge_Rep", 17, 2.9f,
            setOf("mat_muscle_primary_quads"),
            setOf("mat_muscle_secondary_glutes", "mat_muscle_secondary_hamstrings"),
            "thumb_ex_reverse_lunge", 13145, CameraPreset.SIDE, -0.02f,
            StageCoverageStatus.COMPLETED_STAGE_D
        ),
        "band_squat" to specFactory(
            "band_squat", "Resistance Band Squat", "Legs",
            "models/band_squat.glb", 189808, 4904, 26,
            "BandSquat_Rep", 20, 2.9f,
            setOf("mat_muscle_primary_quads"),
            setOf("mat_muscle_secondary_glutes", "mat_muscle_secondary_abs"),
            "thumb_ex_band_squat", 13449, CameraPreset.THREE_QUARTER, -0.02f,
            StageCoverageStatus.COMPLETED_STAGE_D
        ),
        "db_romanian_deadlift" to specFactory(
            "db_romanian_deadlift", "Dumbbell Romanian Deadlift", "Legs",
            "models/db_romanian_deadlift.glb", 207120, 5392, 25,
            "DbRomanianDeadlift_Rep", 17, 3.0f,
            setOf("mat_muscle_primary_hamstrings"),
            setOf("mat_muscle_secondary_glutes", "mat_muscle_secondary_upper_back", "mat_muscle_secondary_abs"),
            "thumb_ex_db_romanian_deadlift", 13788, CameraPreset.SIDE, 0.00f,
            StageCoverageStatus.COMPLETED_STAGE_D
        ),
        "single_leg_db_rdl" to specFactory(
            "single_leg_db_rdl", "Single-Leg Dumbbell RDL", "Legs",
            "models/single_leg_db_rdl.glb", 205636, 5344, 25,
            "SingleLegDbRdl_Rep", 17, 3.2f,
            setOf("mat_muscle_primary_hamstrings"),
            setOf("mat_muscle_secondary_glutes", "mat_muscle_secondary_calves", "mat_muscle_secondary_abs"),
            "thumb_ex_single_leg_db_rdl", 14677, CameraPreset.SIDE, 0.00f,
            StageCoverageStatus.COMPLETED_STAGE_D
        ),
        "lying_leg_curl" to specFactory(
            "lying_leg_curl", "Lying Leg Curl", "Legs",
            "models/lying_leg_curl.glb", 164000, 4248, 25,
            "LyingLegCurl_Rep", 14, 2.8f,
            setOf("mat_muscle_primary_hamstrings"),
            setOf("mat_muscle_secondary_calves"),
            "thumb_ex_lying_leg_curl", 15449, CameraPreset.SIDE, -0.06f,
            StageCoverageStatus.COMPLETED_STAGE_D
        ),
        "back_extension_45" to specFactory(
            "back_extension_45", "45° Glute-Ham Back Extension", "Legs",
            "models/back_extension_45.glb", 171108, 4476, 24,
            "BackExtension45_Rep", 13, 3.0f,
            setOf("mat_muscle_primary_hamstrings"),
            setOf("mat_muscle_secondary_glutes", "mat_muscle_secondary_lower_back"),
            "thumb_ex_back_extension_45", 12555, CameraPreset.SIDE, -0.02f,
            StageCoverageStatus.COMPLETED_STAGE_D
        ),
        "slider_hamstring_curl" to specFactory(
            "slider_hamstring_curl", "Bodyweight Slider Hamstring Curl", "Legs",
            "models/slider_hamstring_curl.glb", 192040, 5020, 26,
            "SliderHamstringCurl_Rep", 15, 3.0f,
            setOf("mat_muscle_primary_hamstrings"),
            setOf("mat_muscle_secondary_glutes", "mat_muscle_secondary_abs"),
            "thumb_ex_slider_hamstring_curl", 13902, CameraPreset.SIDE, -0.20f,
            StageCoverageStatus.COMPLETED_STAGE_D
        ),

        // ---------------- 21 PHASE 5.8 STAGE E ANIMATED EXERCISES ----------------
        "single_leg_bw_calf_raise" to specFactory(
            "single_leg_bw_calf_raise", "Single-Leg Bodyweight Calf Raise", "Legs",
            "models/single_leg_bw_calf_raise.glb", 155468, 4008, 25,
            "SingleLegCalfRaise_Rep", 14, 2.6f,
            setOf("mat_muscle_primary_calves"),
            setOf("mat_muscle_secondary_quads"),
            "thumb_ex_single_leg_bw_calf_raise", 13766, CameraPreset.SIDE, 0.02f,
            StageCoverageStatus.COMPLETED_STAGE_E
        ),
        "db_standing_calf_raise" to specFactory(
            "db_standing_calf_raise", "Dumbbell Standing Calf Raise", "Legs",
            "models/db_standing_calf_raise.glb", 155472, 3956, 26,
            "DbStandingCalfRaise_Rep", 17, 2.6f,
            setOf("mat_muscle_primary_calves"),
            setOf("mat_muscle_secondary_forearms"),
            "thumb_ex_db_standing_calf_raise", 13406, CameraPreset.THREE_QUARTER, 0.02f,
            StageCoverageStatus.COMPLETED_STAGE_E
        ),
        "forearm_plank" to specFactory(
            "forearm_plank", "Forearm Plank", "Core",
            "models/forearm_plank.glb", 185532, 4844, 24,
            "ForearmPlank_IsometricHold", 15, 4.0f,
            setOf("mat_muscle_primary_abs"),
            setOf("mat_muscle_secondary_glutes", "mat_muscle_secondary_front_delts"),
            "thumb_ex_forearm_plank", 13642, CameraPreset.SIDE, -0.22f,
            StageCoverageStatus.COMPLETED_STAGE_E
        ),
        "side_plank" to specFactory(
            "side_plank", "Side Plank", "Core",
            "models/side_plank.glb", 165708, 4380, 24,
            "SidePlank_IsometricHold", 13, 4.0f,
            setOf("mat_muscle_primary_obliques"),
            setOf("mat_muscle_secondary_glutes", "mat_muscle_secondary_lateral_delts"),
            "thumb_ex_side_plank", 13951, CameraPreset.FRONT, -0.16f,
            StageCoverageStatus.COMPLETED_STAGE_E
        ),
        "dead_bug" to specFactory(
            "dead_bug", "Dead Bug", "Core",
            "models/dead_bug.glb", 164052, 4300, 24,
            "DeadBug_Alternating", 13, 3.6f,
            setOf("mat_muscle_primary_abs"),
            setOf("mat_muscle_secondary_hip_flexors"),
            "thumb_ex_dead_bug", 14402, CameraPreset.SIDE, -0.18f,
            StageCoverageStatus.COMPLETED_STAGE_E
        ),
        "bird_dog" to specFactory(
            "bird_dog", "Bird Dog", "Core",
            "models/bird_dog.glb", 197284, 5180, 24,
            "BirdDog_Alternating", 13, 3.6f,
            setOf("mat_muscle_primary_abs"),
            setOf("mat_muscle_secondary_glutes", "mat_muscle_secondary_lower_back", "mat_muscle_secondary_upper_back"),
            "thumb_ex_bird_dog", 13531, CameraPreset.SIDE, -0.16f,
            StageCoverageStatus.COMPLETED_STAGE_E
        ),
        "pallof_press" to specFactory(
            "pallof_press", "Anti-Rotation Pallof Press", "Core",
            "models/pallof_press.glb", 213224, 5444, 26,
            "PallofPress_Rep", 16, 3.0f,
            setOf("mat_muscle_primary_obliques"),
            setOf("mat_muscle_secondary_abs", "mat_muscle_secondary_glutes", "mat_muscle_secondary_front_delts"),
            "thumb_ex_pallof_press", 14190, CameraPreset.THREE_QUARTER, 0.02f,
            StageCoverageStatus.COMPLETED_STAGE_E
        ),
        "hanging_knee_raise" to specFactory(
            "hanging_knee_raise", "Hanging Knee Raise", "Core",
            "models/hanging_knee_raise.glb", 184608, 4812, 24,
            "HangingKneeRaise_Rep", 13, 2.8f,
            setOf("mat_muscle_primary_abs"),
            setOf("mat_muscle_secondary_hip_flexors", "mat_muscle_secondary_forearms"),
            "thumb_ex_hanging_knee_raise", 13299, CameraPreset.THREE_QUARTER, 0.14f,
            StageCoverageStatus.COMPLETED_STAGE_E
        ),
        "conventional_deadlift" to specFactory(
            "conventional_deadlift", "Conventional Barbell Deadlift", "Full Body",
            "models/conventional_deadlift.glb", 214852, 5752, 24,
            "ConventionalDeadlift_Rep", 14, 3.2f,
            setOf("mat_muscle_primary_hamstrings", "mat_muscle_primary_glutes"),
            setOf("mat_muscle_secondary_lower_back", "mat_muscle_secondary_upper_traps", "mat_muscle_secondary_quads"),
            "thumb_ex_conventional_deadlift", 13744, CameraPreset.THREE_QUARTER, 0.00f,
            StageCoverageStatus.COMPLETED_STAGE_E
        ),
        "trap_bar_deadlift" to specFactory(
            "trap_bar_deadlift", "Trap Bar (Hex) Deadlift", "Full Body",
            "models/trap_bar_deadlift.glb", 211092, 5688, 24,
            "TrapBarDeadlift_Rep", 14, 3.2f,
            setOf("mat_muscle_primary_quads", "mat_muscle_primary_glutes"),
            setOf("mat_muscle_secondary_hamstrings", "mat_muscle_secondary_upper_traps"),
            "thumb_ex_trap_bar_deadlift", 15131, CameraPreset.THREE_QUARTER, 0.00f,
            StageCoverageStatus.COMPLETED_STAGE_E
        ),
        "kettlebell_db_swing" to specFactory(
            "kettlebell_db_swing", "Kettlebell / Dumbbell Hinge Swing", "Full Body",
            "models/kettlebell_db_swing.glb", 210304, 5552, 24,
            "KettlebellSwing_Rep", 15, 2.4f,
            setOf("mat_muscle_primary_glutes"),
            setOf("mat_muscle_secondary_hamstrings", "mat_muscle_secondary_abs", "mat_muscle_secondary_front_delts"),
            "thumb_ex_kettlebell_db_swing", 13583, CameraPreset.SIDE, 0.00f,
            StageCoverageStatus.COMPLETED_STAGE_E
        ),
        "db_thruster" to specFactory(
            "db_thruster", "Dumbbell Squat-to-Press Thruster", "Full Body",
            "models/db_thruster.glb", 221784, 5776, 25,
            "DbThruster_Compound", 17, 3.4f,
            setOf("mat_muscle_primary_quads", "mat_muscle_primary_front_delts"),
            setOf("mat_muscle_secondary_glutes", "mat_muscle_secondary_triceps", "mat_muscle_secondary_abs"),
            "thumb_ex_db_thruster", 14459, CameraPreset.THREE_QUARTER, 0.08f,
            StageCoverageStatus.COMPLETED_STAGE_E
        ),
        "farmer_carry" to specFactory(
            "farmer_carry", "Dumbbell Farmer's Carry", "Full Body",
            "models/farmer_carry.glb", 201216, 5232, 25,
            "FarmerCarry_Gait", 16, 2.0f,
            setOf("mat_muscle_primary_upper_traps"),
            setOf("mat_muscle_secondary_forearms", "mat_muscle_secondary_abs", "mat_muscle_secondary_glutes"),
            "thumb_ex_farmer_carry", 14540, CameraPreset.THREE_QUARTER, 0.02f,
            StageCoverageStatus.COMPLETED_STAGE_E
        ),
        "thoracic_open_book" to specFactory(
            "thoracic_open_book", "Thoracic Open-Book Rotation", "Mobility",
            "models/thoracic_open_book.glb", 164916, 4364, 24,
            "ThoracicOpenBook_Mobility", 13, 3.6f,
            setOf("mat_muscle_primary_upper_back"),
            setOf("mat_muscle_secondary_chest", "mat_muscle_secondary_front_delts"),
            "thumb_ex_thoracic_open_book", 12318, CameraPreset.THREE_QUARTER, -0.22f,
            StageCoverageStatus.COMPLETED_STAGE_E
        ),
        "worlds_greatest_stretch" to specFactory(
            "worlds_greatest_stretch", "World's Greatest Mobility Flow", "Mobility",
            "models/worlds_greatest_stretch.glb", 179252, 4716, 24,
            "WorldsGreatestStretch_Flow", 13, 3.8f,
            setOf("mat_muscle_primary_hip_flexors"),
            setOf("mat_muscle_secondary_hamstrings", "mat_muscle_secondary_upper_back", "mat_muscle_secondary_glutes"),
            "thumb_ex_worlds_greatest_stretch", 13379, CameraPreset.THREE_QUARTER, -0.12f,
            StageCoverageStatus.COMPLETED_STAGE_E
        ),
        "cat_cow_mobility" to specFactory(
            "cat_cow_mobility", "Cat-Cow Spinal Mobility", "Mobility",
            "models/cat_cow_mobility.glb", 180316, 4732, 24,
            "CatCow_MobilityFlow", 13, 3.4f,
            setOf("mat_muscle_primary_lower_back"),
            setOf("mat_muscle_secondary_upper_back", "mat_muscle_secondary_abs"),
            "thumb_ex_cat_cow_mobility", 14332, CameraPreset.SIDE, -0.16f,
            StageCoverageStatus.COMPLETED_STAGE_E
        ),
        "hip_90_90_switches" to specFactory(
            "hip_90_90_switches", "Seated 90/90 Hip Mobility Switches", "Mobility",
            "models/hip_90_90_switches.glb", 146612, 3884, 24,
            "Hip9090_MobilitySwitch", 12, 3.6f,
            setOf("mat_muscle_primary_glutes"),
            setOf("mat_muscle_secondary_hip_flexors"),
            "thumb_ex_hip_90_90_switches", 12663, CameraPreset.FRONT, -0.18f,
            StageCoverageStatus.COMPLETED_STAGE_E
        ),
        "incline_treadmill_walk" to specFactory(
            "incline_treadmill_walk", "Brisk Incline Treadmill Walk", "Conditioning",
            "models/incline_treadmill_walk.glb", 175224, 4516, 26,
            "InclineTreadmillWalk_Gait", 15, 1.6f,
            setOf("mat_muscle_primary_glutes"),
            setOf("mat_muscle_secondary_calves", "mat_muscle_secondary_quads"),
            "thumb_ex_incline_treadmill_walk", 14541, CameraPreset.SIDE, 0.06f,
            StageCoverageStatus.COMPLETED_STAGE_E
        ),
        "jump_rope_conditioning" to specFactory(
            "jump_rope_conditioning", "Jump Rope Conditioning Intervals", "Conditioning",
            "models/jump_rope_conditioning.glb", 180420, 4344, 31,
            "JumpRope_Cycle", 35, 1.1f,
            setOf("mat_muscle_primary_calves"),
            setOf("mat_muscle_secondary_quads", "mat_muscle_secondary_forearms"),
            "thumb_ex_jump_rope_conditioning", 13601, CameraPreset.THREE_QUARTER, 0.04f,
            StageCoverageStatus.COMPLETED_STAGE_E
        ),
        "mountain_climber_controlled" to specFactory(
            "mountain_climber_controlled", "Controlled Mountain Climber", "Conditioning",
            "models/mountain_climber_controlled.glb", 178932, 4684, 24,
            "MountainClimber_Alternating", 13, 2.0f,
            setOf("mat_muscle_primary_abs"),
            setOf("mat_muscle_secondary_hip_flexors", "mat_muscle_secondary_front_delts"),
            "thumb_ex_mountain_climber_controlled", 14052, CameraPreset.SIDE, -0.18f,
            StageCoverageStatus.COMPLETED_STAGE_E
        ),
        "rowing_ergometer_intervals" to specFactory(
            "rowing_ergometer_intervals", "Rowing Ergometer Conditioning", "Conditioning",
            "models/rowing_ergometer_intervals.glb", 241424, 6156, 27,
            "RowingErgometer_Stroke", 17, 2.4f,
            setOf("mat_muscle_primary_lats", "mat_muscle_primary_quads"),
            setOf("mat_muscle_secondary_upper_back", "mat_muscle_secondary_hamstrings", "mat_muscle_secondary_abs"),
            "thumb_ex_rowing_ergometer_intervals", 15904, CameraPreset.SIDE, -0.04f,
            StageCoverageStatus.COMPLETED_STAGE_E
        )
    )

    fun thumbnailResIdForStageDAndE(exerciseId: String): Int? = when (exerciseId) {
        // 25 Stage D Models
        "close_grip_push_up" -> R.drawable.thumb_ex_close_grip_push_up
        "db_skullcrusher" -> R.drawable.thumb_ex_db_skullcrusher
        "band_triceps_pushdown" -> R.drawable.thumb_ex_band_triceps_pushdown
        "bench_triceps_dip" -> R.drawable.thumb_ex_bench_triceps_dip
        "bodyweight_glute_bridge" -> R.drawable.thumb_ex_bodyweight_glute_bridge
        "single_leg_glute_bridge" -> R.drawable.thumb_ex_single_leg_glute_bridge
        "db_hip_thrust" -> R.drawable.thumb_ex_db_hip_thrust
        "cable_glute_kickback" -> R.drawable.thumb_ex_cable_glute_kickback
        "band_glute_kickback" -> R.drawable.thumb_ex_band_glute_kickback
        "band_lateral_walk" -> R.drawable.thumb_ex_band_lateral_walk
        "machine_hip_abduction" -> R.drawable.thumb_ex_machine_hip_abduction
        "step_up_glute_bias" -> R.drawable.thumb_ex_step_up_glute_bias
        "bodyweight_squat" -> R.drawable.thumb_ex_bodyweight_squat
        "goblet_squat" -> R.drawable.thumb_ex_goblet_squat
        "barbell_back_squat" -> R.drawable.thumb_ex_barbell_back_squat
        "barbell_front_squat" -> R.drawable.thumb_ex_barbell_front_squat
        "bulgarian_split_squat" -> R.drawable.thumb_ex_bulgarian_split_squat
        "walking_lunge" -> R.drawable.thumb_ex_walking_lunge
        "reverse_lunge" -> R.drawable.thumb_ex_reverse_lunge
        "band_squat" -> R.drawable.thumb_ex_band_squat
        "db_romanian_deadlift" -> R.drawable.thumb_ex_db_romanian_deadlift
        "single_leg_db_rdl" -> R.drawable.thumb_ex_single_leg_db_rdl
        "lying_leg_curl" -> R.drawable.thumb_ex_lying_leg_curl
        "back_extension_45" -> R.drawable.thumb_ex_back_extension_45
        "slider_hamstring_curl" -> R.drawable.thumb_ex_slider_hamstring_curl
        // 21 Stage E Models
        "single_leg_bw_calf_raise" -> R.drawable.thumb_ex_single_leg_bw_calf_raise
        "db_standing_calf_raise" -> R.drawable.thumb_ex_db_standing_calf_raise
        "forearm_plank" -> R.drawable.thumb_ex_forearm_plank
        "side_plank" -> R.drawable.thumb_ex_side_plank
        "dead_bug" -> R.drawable.thumb_ex_dead_bug
        "bird_dog" -> R.drawable.thumb_ex_bird_dog
        "pallof_press" -> R.drawable.thumb_ex_pallof_press
        "hanging_knee_raise" -> R.drawable.thumb_ex_hanging_knee_raise
        "conventional_deadlift" -> R.drawable.thumb_ex_conventional_deadlift
        "trap_bar_deadlift" -> R.drawable.thumb_ex_trap_bar_deadlift
        "kettlebell_db_swing" -> R.drawable.thumb_ex_kettlebell_db_swing
        "db_thruster" -> R.drawable.thumb_ex_db_thruster
        "farmer_carry" -> R.drawable.thumb_ex_farmer_carry
        "thoracic_open_book" -> R.drawable.thumb_ex_thoracic_open_book
        "worlds_greatest_stretch" -> R.drawable.thumb_ex_worlds_greatest_stretch
        "cat_cow_mobility" -> R.drawable.thumb_ex_cat_cow_mobility
        "hip_90_90_switches" -> R.drawable.thumb_ex_hip_90_90_switches
        "incline_treadmill_walk" -> R.drawable.thumb_ex_incline_treadmill_walk
        "jump_rope_conditioning" -> R.drawable.thumb_ex_jump_rope_conditioning
        "mountain_climber_controlled" -> R.drawable.thumb_ex_mountain_climber_controlled
        "rowing_ergometer_intervals" -> R.drawable.thumb_ex_rowing_ergometer_intervals
        else -> null
    }
}
