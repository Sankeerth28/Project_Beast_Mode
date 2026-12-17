package com.example.ui.three_d

import com.example.R

/**
 * Phase 5.8F Stage F4 — Deduplicated Preparation, Cooldown Stretch & Active Recovery 3D Manifest Entries.
 *
 * Registers ALL 27 genuinely NEW unique animated GLB models not present in the original 96-exercise catalog
 * (while 12 overlapping movements reuse original 96 GLBs directly with zero duplication -> 123/123 total unique).
 *
 * Verification honesty:
 * - structurallyValidated = true (Python binary glTF 2.0 + animation + stability-envelope validator)
 * - visualPreviewReviewed = true (Front/Side/Rear contact sheets 1–4 + 5-frame trajectories 1–3 visually reviewed)
 * - deviceRenderedVerified = false (pending physical Android GPU run)
 * - techniqueValidated = false (pending qualified coach/clinician biomechanical sign-off)
 */
internal object Exercise3DStageFManifestEntries {

    fun buildStageFSpecs(
        factory: (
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
    ): Map<String, Exercise3DAssetSpec> {
        val status = StageCoverageStatus.COMPLETED_STAGE_F_PREP_RECOVERY
        return linkedMapOf(
            // 10 Dynamic Warm-Up Movements
            "warmup_gentle_march_flow" to factory(
                "warmup_gentle_march_flow", "Gentle Whole-Body March & Arm Reach", "STAGE F - WARMUP",
                "models/warmup_gentle_march_flow.glb", 158804, 4280, 23,
                "WarmupGentleMarch_Flow", 11, 2.4f,
                setOf("mat_muscle_primary_quads"),
                setOf("mat_muscle_secondary_front_delts", "mat_muscle_secondary_calves"),
                "thumb_ex_warmup_gentle_march_flow", 15567, CameraPreset.THREE_QUARTER, 0.04f, status
            ),
            "warmup_arm_circles" to factory(
                "warmup_arm_circles", "Controlled Arm Circles", "STAGE F - WARMUP",
                "models/warmup_arm_circles.glb", 159472, 4328, 23,
                "WarmupArmCircles_Flow", 10, 2.6f,
                setOf("mat_muscle_primary_lateral_delts"),
                setOf("mat_muscle_secondary_front_delts", "mat_muscle_secondary_upper_back"),
                "thumb_ex_warmup_arm_circles", 15923, CameraPreset.FRONT, 0.06f, status
            ),
            "warmup_shoulder_cars" to factory(
                "warmup_shoulder_cars", "Controlled Shoulder Mobility Circles (CARs)", "STAGE F - WARMUP",
                "models/warmup_shoulder_cars.glb", 158084, 4264, 23,
                "WarmupShoulderCars_Flow", 11, 3.4f,
                setOf("mat_muscle_primary_front_delts"),
                setOf("mat_muscle_secondary_rear_delts", "mat_muscle_secondary_upper_back"),
                "thumb_ex_warmup_shoulder_cars", 14520, CameraPreset.THREE_QUARTER, 0.06f, status
            ),
            "warmup_scapular_slides" to factory(
                "warmup_scapular_slides", "Wall / Standing Scapular Slides", "STAGE F - WARMUP",
                "models/warmup_scapular_slides.glb", 162656, 4324, 24,
                "WarmupScapularSlides_Flow", 11, 3.0f,
                setOf("mat_muscle_primary_upper_back"),
                setOf("mat_muscle_secondary_rear_delts", "mat_muscle_secondary_front_delts"),
                "thumb_ex_warmup_scapular_slides", 16752, CameraPreset.BACK, 0.08f, status
            ),
            "warmup_wrist_mobility" to factory(
                "warmup_wrist_mobility", "Gentle Wrist Circles & Flexor Prep", "STAGE F - WARMUP",
                "models/warmup_wrist_mobility.glb", 142608, 3832, 23,
                "WarmupWristMobility_Flow", 12, 2.4f,
                setOf("mat_muscle_primary_forearms"),
                setOf("mat_muscle_secondary_biceps"),
                "thumb_ex_warmup_wrist_mobility", 14674, CameraPreset.THREE_QUARTER, 0.06f, status
            ),
            "warmup_ankle_mobility" to factory(
                "warmup_ankle_mobility", "Half-Kneeling Ankle Mobility Rocks", "STAGE F - WARMUP",
                "models/warmup_ankle_mobility.glb", 147144, 3932, 24,
                "WarmupAnkleMobility_Flow", 11, 3.0f,
                setOf("mat_muscle_primary_calves"),
                setOf("mat_muscle_secondary_quads"),
                "thumb_ex_warmup_ankle_mobility", 15743, CameraPreset.SIDE, -0.10f, status
            ),
            "warmup_hip_circles" to factory(
                "warmup_hip_circles", "Standing Hip Mobility Circles", "STAGE F - WARMUP",
                "models/warmup_hip_circles.glb", 156708, 4184, 23,
                "WarmupHipCircles_Flow", 12, 2.8f,
                setOf("mat_muscle_primary_glutes"),
                setOf("mat_muscle_secondary_hip_flexors", "mat_muscle_secondary_lower_back"),
                "thumb_ex_warmup_hip_circles", 15846, CameraPreset.THREE_QUARTER, 0.02f, status
            ),
            "warmup_leg_swings_fb" to factory(
                "warmup_leg_swings_fb", "Controlled Front-to-Back Leg Swings", "STAGE F - WARMUP",
                "models/warmup_leg_swings_fb.glb", 162584, 4332, 24,
                "WarmupLegSwingsFB_Flow", 11, 2.4f,
                setOf("mat_muscle_primary_hamstrings"),
                setOf("mat_muscle_secondary_glutes", "mat_muscle_secondary_hip_flexors"),
                "thumb_ex_warmup_leg_swings_fb", 15239, CameraPreset.SIDE, 0.02f, status
            ),
            "warmup_leg_swings_lat" to factory(
                "warmup_leg_swings_lat", "Controlled Lateral Leg Swings", "STAGE F - WARMUP",
                "models/warmup_leg_swings_lat.glb", 163940, 4356, 24,
                "WarmupLegSwingsLat_Flow", 11, 2.4f,
                setOf("mat_muscle_primary_glutes"),
                setOf("mat_muscle_secondary_quads", "mat_muscle_secondary_hip_flexors"),
                "thumb_ex_warmup_leg_swings_lat", 15974, CameraPreset.BACK, 0.02f, status
            ),
            "warmup_marching_knee_lifts" to factory(
                "warmup_marching_knee_lifts", "Marching High-Knee Lifts", "STAGE F - WARMUP",
                "models/warmup_marching_knee_lifts.glb", 176184, 4712, 23,
                "WarmupMarchingKnees_Flow", 11, 2.0f,
                setOf("mat_muscle_primary_hip_flexors"),
                setOf("mat_muscle_secondary_quads", "mat_muscle_secondary_abs"),
                "thumb_ex_warmup_marching_knee_lifts", 15024, CameraPreset.THREE_QUARTER, 0.04f, status
            ),

            // 2 New Muscle Activation Movements (6 others reuse original 96 GLBs directly)
            "activation_scapular_pushup" to factory(
                "activation_scapular_pushup", "Scapular Push-Ups (Serratus Activation)", "STAGE F - ACTIVATION",
                "models/activation_scapular_pushup.glb", 197988, 5228, 24,
                "ActivationScapPushup_Rep", 12, 2.8f,
                setOf("mat_muscle_primary_upper_back"),
                setOf("mat_muscle_secondary_chest", "mat_muscle_secondary_front_delts", "mat_muscle_secondary_abs"),
                "thumb_ex_activation_scapular_pushup", 14009, CameraPreset.SIDE, -0.20f, status
            ),
            "activation_band_ext_rotation" to factory(
                "activation_band_ext_rotation", "Light Band Shoulder External Rotation", "STAGE F - ACTIVATION",
                "models/activation_band_ext_rotation.glb", 163132, 4284, 25,
                "ActivationBandExtRot_Rep", 13, 2.8f,
                setOf("mat_muscle_primary_rear_delts"),
                setOf("mat_muscle_secondary_upper_back", "mat_muscle_secondary_forearms"),
                "thumb_ex_activation_band_ext_rotation", 15800, CameraPreset.THREE_QUARTER, 0.04f, status
            ),

            // 12 Cooldown Static Stretch Holds
            "stretch_doorway_chest" to factory(
                "stretch_doorway_chest", "Doorway / Wall Chest Stretch", "STAGE F - STRETCH",
                "models/stretch_doorway_chest.glb", 148700, 3980, 24,
                "StretchDoorwayChest_Hold", 11, 4.0f,
                setOf("mat_muscle_primary_chest"),
                setOf("mat_muscle_secondary_front_delts"),
                "thumb_ex_stretch_doorway_chest", 15723, CameraPreset.THREE_QUARTER, 0.04f, status
            ),
            "stretch_cross_body_shoulder" to factory(
                "stretch_cross_body_shoulder", "Cross-Body Posterior Shoulder Stretch", "STAGE F - STRETCH",
                "models/stretch_cross_body_shoulder.glb", 160240, 4328, 23,
                "StretchCrossBodyShoulder_Hold", 11, 4.0f,
                setOf("mat_muscle_primary_rear_delts"),
                setOf("mat_muscle_secondary_lateral_delts", "mat_muscle_secondary_upper_back"),
                "thumb_ex_stretch_cross_body_shoulder", 14125, CameraPreset.FRONT, 0.06f, status
            ),
            "stretch_overhead_triceps" to factory(
                "stretch_overhead_triceps", "Overhead Triceps Stretch", "STAGE F - STRETCH",
                "models/stretch_overhead_triceps.glb", 147048, 4000, 23,
                "StretchOverheadTriceps_Hold", 11, 4.0f,
                setOf("mat_muscle_primary_triceps"),
                setOf("mat_muscle_secondary_lats"),
                "thumb_ex_stretch_overhead_triceps", 15125, CameraPreset.THREE_QUARTER, 0.08f, status
            ),
            "stretch_gentle_lat" to factory(
                "stretch_gentle_lat", "Gentle Standing / Kneeling Lat Stretch", "STAGE F - STRETCH",
                "models/stretch_gentle_lat.glb", 146428, 3952, 23,
                "StretchGentleLat_Hold", 12, 4.0f,
                setOf("mat_muscle_primary_lats"),
                setOf("mat_muscle_secondary_obliques"),
                "thumb_ex_stretch_gentle_lat", 15321, CameraPreset.FRONT, 0.08f, status
            ),
            "stretch_upper_back" to factory(
                "stretch_upper_back", "Upper-Back Protraction Reach Stretch", "STAGE F - STRETCH",
                "models/stretch_upper_back.glb", 144080, 3880, 23,
                "StretchUpperBack_Hold", 12, 4.0f,
                setOf("mat_muscle_primary_upper_back"),
                setOf("mat_muscle_secondary_mid_back"),
                "thumb_ex_stretch_upper_back", 14158, CameraPreset.THREE_QUARTER, 0.04f, status
            ),
            "stretch_biceps_wall" to factory(
                "stretch_biceps_wall", "Wall / Extended-Arm Biceps Stretch", "STAGE F - STRETCH",
                "models/stretch_biceps_wall.glb", 162064, 4316, 24,
                "StretchBicepsWall_Hold", 11, 4.0f,
                setOf("mat_muscle_primary_biceps"),
                setOf("mat_muscle_secondary_forearms", "mat_muscle_secondary_chest"),
                "thumb_ex_stretch_biceps_wall", 15644, CameraPreset.THREE_QUARTER, 0.04f, status
            ),
            "stretch_hip_flexor_kneel" to factory(
                "stretch_hip_flexor_kneel", "Half-Kneeling Hip Flexor Stretch", "STAGE F - STRETCH",
                "models/stretch_hip_flexor_kneel.glb", 162684, 4332, 24,
                "StretchHipFlexorKneel_Hold", 11, 4.0f,
                setOf("mat_muscle_primary_hip_flexors"),
                setOf("mat_muscle_secondary_quads", "mat_muscle_secondary_glutes"),
                "thumb_ex_stretch_hip_flexor_kneel", 15458, CameraPreset.SIDE, -0.10f, status
            ),
            "stretch_standing_quad" to factory(
                "stretch_standing_quad", "Supported Standing Quadriceps Stretch", "STAGE F - STRETCH",
                "models/stretch_standing_quad.glb", 147052, 3908, 24,
                "StretchStandingQuad_Hold", 11, 4.0f,
                setOf("mat_muscle_primary_quads"),
                setOf("mat_muscle_secondary_hip_flexors"),
                "thumb_ex_stretch_standing_quad", 15151, CameraPreset.SIDE, 0.02f, status
            ),
            "stretch_supine_hamstring" to factory(
                "stretch_supine_hamstring", "Gentle Supine / Seated Hamstring Stretch", "STAGE F - STRETCH",
                "models/stretch_supine_hamstring.glb", 164056, 4380, 24,
                "StretchSupineHamstring_Hold", 11, 4.0f,
                setOf("mat_muscle_primary_hamstrings"),
                setOf("mat_muscle_secondary_calves", "mat_muscle_secondary_glutes"),
                "thumb_ex_stretch_supine_hamstring", 14474, CameraPreset.SIDE, -0.14f, status
            ),
            "stretch_figure_four_glute" to factory(
                "stretch_figure_four_glute", "Supine / Seated Figure-Four Glute Stretch", "STAGE F - STRETCH",
                "models/stretch_figure_four_glute.glb", 150668, 4044, 24,
                "StretchFigureFourGlute_Hold", 11, 4.0f,
                setOf("mat_muscle_primary_glutes"),
                setOf("mat_muscle_secondary_hamstrings"),
                "thumb_ex_stretch_figure_four_glute", 12069, CameraPreset.THREE_QUARTER, -0.16f, status
            ),
            "stretch_standing_calf" to factory(
                "stretch_standing_calf", "Wall Standing Calf Stretch", "STAGE F - STRETCH",
                "models/stretch_standing_calf.glb", 148456, 3956, 24,
                "StretchStandingCalf_Hold", 11, 4.0f,
                setOf("mat_muscle_primary_calves"),
                setOf("mat_muscle_secondary_hamstrings"),
                "thumb_ex_stretch_standing_calf", 15583, CameraPreset.SIDE, 0.02f, status
            ),
            "stretch_gentle_adductor" to factory(
                "stretch_gentle_adductor", "Gentle Seated Butterfly Adductor Stretch", "STAGE F - STRETCH",
                "models/stretch_gentle_adductor.glb", 145700, 3884, 24,
                "StretchGentleAdductor_Hold", 11, 4.0f,
                setOf("mat_muscle_primary_glutes"),
                setOf("mat_muscle_secondary_hip_flexors"),
                "thumb_ex_stretch_gentle_adductor", 14393, CameraPreset.FRONT, -0.18f, status
            ),

            // 3 New Active Recovery / Breathing / Foam-Rolling Movements
            "recovery_box_breathing" to factory(
                "recovery_box_breathing", "Relaxed Breathing Down-Regulation (4-4-4-4)", "STAGE F - RECOVERY",
                "models/recovery_box_breathing.glb", 166944, 4396, 24,
                "RecoveryBoxBreathing_Calm", 13, 4.0f,
                setOf("mat_muscle_primary_abs"),
                setOf("mat_muscle_secondary_upper_back"),
                "thumb_ex_recovery_box_breathing", 14783, CameraPreset.THREE_QUARTER, -0.16f, status
            ),
            "recovery_foam_roll_upper_back" to factory(
                "recovery_foam_roll_upper_back", "Optional Gentle Foam Roll — Upper Back", "STAGE F - RECOVERY",
                "models/recovery_foam_roll_upper_back.glb", 176868, 4668, 25,
                "RecoveryFoamRollUpperBack_Flow", 14, 3.2f,
                setOf("mat_muscle_primary_upper_back"),
                setOf("mat_muscle_secondary_mid_back", "mat_muscle_secondary_lats"),
                "thumb_ex_recovery_foam_roll_upper_back", 13357, CameraPreset.SIDE, -0.18f, status
            ),
            "recovery_foam_roll_glutes_quads" to factory(
                "recovery_foam_roll_glutes_quads", "Optional Gentle Foam Roll — Glutes & Quads", "STAGE F - RECOVERY",
                "models/recovery_foam_roll_glutes_quads.glb", 196184, 5156, 25,
                "RecoveryFoamRollQuads_Flow", 14, 3.2f,
                setOf("mat_muscle_primary_quads"),
                setOf("mat_muscle_secondary_glutes", "mat_muscle_secondary_abs"),
                "thumb_ex_recovery_foam_roll_glutes_quads", 14193, CameraPreset.SIDE, -0.20f, status
            )
        )
    }

    fun thumbnailResIdForStageF(exerciseId: String): Int? = when (exerciseId) {
        "warmup_gentle_march_flow" -> R.drawable.thumb_ex_warmup_gentle_march_flow
        "warmup_arm_circles" -> R.drawable.thumb_ex_warmup_arm_circles
        "warmup_shoulder_cars" -> R.drawable.thumb_ex_warmup_shoulder_cars
        "warmup_scapular_slides" -> R.drawable.thumb_ex_warmup_scapular_slides
        "warmup_wrist_mobility" -> R.drawable.thumb_ex_warmup_wrist_mobility
        "warmup_ankle_mobility" -> R.drawable.thumb_ex_warmup_ankle_mobility
        "warmup_hip_circles" -> R.drawable.thumb_ex_warmup_hip_circles
        "warmup_leg_swings_fb" -> R.drawable.thumb_ex_warmup_leg_swings_fb
        "warmup_leg_swings_lat" -> R.drawable.thumb_ex_warmup_leg_swings_lat
        "warmup_marching_knee_lifts" -> R.drawable.thumb_ex_warmup_marching_knee_lifts
        "activation_scapular_pushup" -> R.drawable.thumb_ex_activation_scapular_pushup
        "activation_band_ext_rotation" -> R.drawable.thumb_ex_activation_band_ext_rotation
        "stretch_doorway_chest" -> R.drawable.thumb_ex_stretch_doorway_chest
        "stretch_cross_body_shoulder" -> R.drawable.thumb_ex_stretch_cross_body_shoulder
        "stretch_overhead_triceps" -> R.drawable.thumb_ex_stretch_overhead_triceps
        "stretch_gentle_lat" -> R.drawable.thumb_ex_stretch_gentle_lat
        "stretch_upper_back" -> R.drawable.thumb_ex_stretch_upper_back
        "stretch_biceps_wall" -> R.drawable.thumb_ex_stretch_biceps_wall
        "stretch_hip_flexor_kneel" -> R.drawable.thumb_ex_stretch_hip_flexor_kneel
        "stretch_standing_quad" -> R.drawable.thumb_ex_stretch_standing_quad
        "stretch_supine_hamstring" -> R.drawable.thumb_ex_stretch_supine_hamstring
        "stretch_figure_four_glute" -> R.drawable.thumb_ex_stretch_figure_four_glute
        "stretch_standing_calf" -> R.drawable.thumb_ex_stretch_standing_calf
        "stretch_gentle_adductor" -> R.drawable.thumb_ex_stretch_gentle_adductor
        "recovery_box_breathing" -> R.drawable.thumb_ex_recovery_box_breathing
        "recovery_foam_roll_upper_back" -> R.drawable.thumb_ex_recovery_foam_roll_upper_back
        "recovery_foam_roll_glutes_quads" -> R.drawable.thumb_ex_recovery_foam_roll_glutes_quads
        else -> null
    }
}
