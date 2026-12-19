package com.example.ui.three_d

import androidx.compose.ui.graphics.Color
import com.example.R
import com.example.ui.theme.AscensionGraphicsQuality
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Isolated 3D domain models, asset manifest, unified anatomical highlight palette, and
 * deterministic camera/viewer state helpers for Project Beast Mode — Ascension 3.0.
 *
 * Strictly decoupled from Room entities and workout business logic.
 */

enum class Exercise3DAssetTier(val label: String) {
    PROCEDURAL_ARTICULATED_MANNEQUIN("Procedural Articulated Mannequin (Phase 3 PoC)"),
    PROCEDURAL_SKINNED_ANATOMICAL("Procedural Rigged & Skinned Anatomical Model (Phase 4 Pilot)"),
    ARTIST_SCULPTED_RIGGED("Artist-Sculpted Rigged Character")
}

/**
 * Unified Ascension 3D Anatomical Muscle Palette (Phase 4).
 * Always paired with explicit text labels for color-blind / WCAG accessibility.
 */
object Exercise3DMusclePalette {
    val PrimaryAmber: Color = Color(0xFFF59E0B)       // Warm Amber (#F59E0B)
    val SecondaryBlue: Color = Color(0xFF38BDF8)      // System Blue (#38BDF8)
    val NeutralGraphite: Color = Color(0xFF2A2F36)    // Matte Neutral Graphite (#2A2F36)

    // Linear / sRGB PBR factors applied to Filament MaterialInstance at runtime
    val primaryBaseRgb = floatArrayOf(0.96f, 0.62f, 0.04f)
    val primaryEmissiveRgb = floatArrayOf(0.34f, 0.18f, 0.01f)
    val secondaryBaseRgb = floatArrayOf(0.22f, 0.74f, 0.97f)
    val secondaryEmissiveRgb = floatArrayOf(0.06f, 0.24f, 0.38f)
    val neutralBaseRgb = floatArrayOf(0.24f, 0.27f, 0.32f)
    val neutralEmissiveRgb = floatArrayOf(0.0f, 0.0f, 0.0f)
}

enum class CameraPreset(
    val label: String,
    val yawDeg: Float,
    val pitchDeg: Float,
    val distance: Float
) {
    THREE_QUARTER("3/4", 36f, 18f, 2.28f),
    FRONT("Front", 0f, 15f, 2.32f),
    SIDE("Side", 86f, 14f, 2.28f),
    BACK("Back", 172f, 18f, 2.38f)
}

enum class PlaybackSpeed(val multiplier: Float, val label: String) {
    HALF(0.5f, "0.5x"),
    THREE_QUARTER(0.75f, "0.75x"),
    NORMAL(1.0f, "1.0x");

    fun next(): PlaybackSpeed = when (this) {
        NORMAL -> HALF
        HALF -> THREE_QUARTER
        THREE_QUARTER -> NORMAL
    }
}

enum class MuscleHighlightMode(val label: String) {
    PRIMARY_AND_SECONDARY("All Muscles"),
    PRIMARY_ONLY("Primary Only"),
    OFF("Natural");

    fun next(): MuscleHighlightMode = when (this) {
        PRIMARY_AND_SECONDARY -> PRIMARY_ONLY
        PRIMARY_ONLY -> OFF
        OFF -> PRIMARY_AND_SECONDARY
    }
}

data class OrbitCameraState(
    val yawDeg: Float = CameraPreset.THREE_QUARTER.yawDeg,
    val pitchDeg: Float = CameraPreset.THREE_QUARTER.pitchDeg,
    val distance: Float = CameraPreset.THREE_QUARTER.distance,
    val activePreset: CameraPreset? = CameraPreset.THREE_QUARTER
) {
    fun withDelta(deltaYawDeg: Float, deltaPitchDeg: Float, zoomFactor: Float = 1f): OrbitCameraState =
        copy(
            yawDeg = ((yawDeg + deltaYawDeg) % 360f + 360f) % 360f,
            pitchDeg = (pitchDeg + deltaPitchDeg).coerceIn(-10f, 68f),
            distance = (distance / zoomFactor.coerceIn(0.65f, 1.5f)).coerceIn(1.55f, 4.2f),
            activePreset = null
        )

    fun withPreset(preset: CameraPreset): OrbitCameraState = OrbitCameraState(
        yawDeg = preset.yawDeg,
        pitchDeg = preset.pitchDeg,
        distance = preset.distance,
        activePreset = preset
    )
}

data class CameraEyePosition(
    val x: Double,
    val y: Double,
    val z: Double
)

fun computeOrbitCameraPosition(state: OrbitCameraState): CameraEyePosition {
    val yawRad = state.yawDeg.toDouble() * PI / 180.0
    val pitchRad = state.pitchDeg.toDouble() * PI / 180.0
    val horiz = state.distance.toDouble() * cos(pitchRad)
    return CameraEyePosition(
        x = horiz * sin(yawRad),
        y = state.distance.toDouble() * sin(pitchRad),
        z = horiz * cos(yawRad)
    )
}

data class Exercise3DAssetSpec(
    val exerciseId: String,
    val displayName: String,
    val majorGroup: String,
    val assetPath: String,
    val assetTier: Exercise3DAssetTier,
    val source: String,
    val license: String,
    val attribution: String,
    val redistributionTerms: String,
    val modificationTerms: String,
    val fileSizeBytes: Int,
    val triangleCount: Int,
    val nodeCount: Int,
    val skinnedJointCount: Int,
    val textureCount: Int,
    val animationClips: List<String>,
    val animationChannelCount: Int,
    val defaultDurationSec: Float,
    val primaryMuscleMaterials: Set<String>,
    val secondaryMuscleMaterials: Set<String>,
    val thumbnailDrawableName: String?,
    val thumbnailSizeBytes: Int,
    val defaultCameraPreset: CameraPreset = CameraPreset.THREE_QUARTER,
    val cameraTargetY: Float = 0.04f,
    val stageScaleExtent: Float = 1.92f,
    val stageStatus: StageCoverageStatus = StageCoverageStatus.COMPLETED_STAGE_B,
    val sharedAnimationFrom: String? = null,
    val structurallyValidated: Boolean = true,
    val visualPreviewReviewed: Boolean = false,
    val deviceRenderedVerified: Boolean = false,
    val techniqueValidated: Boolean = false
)

enum class StageCoverageStatus(val label: String) {
    COMPLETED_PILOT("3D Animated Pilot"),
    COMPLETED_STAGE_B("3D Animated Model"),
    COMPLETED_STAGE_C("3D Animated Model"),
    COMPLETED_STAGE_D("3D Animated Model"),
    COMPLETED_STAGE_E("3D Animated Model"),
    COMPLETED_STAGE_F_PREP_RECOVERY("3D Prep & Recovery Model"),
    PENDING_STAGE_D("Planned — Stage D"),
    PENDING_STAGE_E("Planned — Stage E")
}

/**
 * Parametric anatomical proportion preset applied non-destructively on the shared 21-joint rig
 * at runtime so masculine, feminine, and neutral body frames share 100% of animation data with
 * zero GLB duplication. Explicitly independent from user gender identity.
 */
enum class AnatomicalModelProfile(
    val id: String,
    val label: String,
    val shoulderWidthScale: Float,
    val pelvisWidthScale: Float
) {
    NEUTRAL("neutral", "Neutral", 1.00f, 1.00f),
    MASCULINE("masculine", "Masculine", 1.07f, 0.96f),
    FEMININE("feminine", "Feminine", 0.92f, 1.06f);

    companion object {
        fun fromId(raw: String?): AnatomicalModelProfile =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) } ?: NEUTRAL
    }
}

sealed interface ViewerRenderState {
    data object Loading : ViewerRenderState
    data class Ready(val spec: Exercise3DAssetSpec) : ViewerRenderState
    data class PerformanceStaticMode(val spec: Exercise3DAssetSpec) : ViewerRenderState
    data class MissingAsset(val exerciseId: String) : ViewerRenderState
    data class UnsupportedDevice(val reason: String) : ViewerRenderState
    data class Error(val message: String) : ViewerRenderState
}

/**
 * Single source of truth mapping existing stable Room exercise IDs to real bundled glTF 2.0 (.glb) assets.
 *
 * Honesty & Quality Gate Rule (Phase 5.8 Stage C Checkpoint):
 * - Registers all 50 completed animated exercises:
 *   6 preserved Phase 4 pilots + 21 Stage B + 23 Stage C animated models, all backed by verified `.glb` binaries
 *   in `app/src/main/assets/models/` and 240x150 model-derived PNG thumbnails in `res/drawable-nodpi/`.
 * - The remaining 46 exercises (25 Stage D + 21 Stage E) from the 96-exercise universal catalog honestly resolve to
 *   `ViewerRenderState.MissingAsset` and render clean static instructional guides.
 * - Four verification states are tracked separately: `structurallyValidated`, `visualPreviewReviewed`,
 *   `deviceRenderedVerified` (false until tested on real Android hardware), and `techniqueValidated` (false until coach review).
 */
object Exercise3DAssetManifest {

    const val TOTAL_CATALOG_EXERCISES = 96
    const val PRESERVED_PILOT_COUNT = 6
    const val STAGE_B_ADDED_COUNT = 21
    const val STAGE_C_ADDED_COUNT = 23
    const val STAGE_D_ADDED_COUNT = 25
    const val STAGE_E_ADDED_COUNT = 21
    const val ORIGINAL_COMPLETED_ANIMATED_COUNT = 96
    const val COMPLETED_ANIMATED_COUNT = 96
    const val PENDING_EXERCISES_COUNT = 0
    const val STAGE_F_ADDED_COUNT = 27
    const val REUSED_ORIGINAL_96_COUNT = 12
    const val EXPANDED_TOTAL_ANIMATED_COUNT = 123
    const val MANIFEST_ASSET_PATH = "models/exercise_3d_manifest.json"

    val originalPilotIds: Set<String> = setOf(
        "incline_db_press",
        "lat_pulldown",
        "db_lateral_raise",
        "incline_db_curl",
        "romanian_deadlift",
        "reverse_crunch"
    )

    private const val PIPELINE_SOURCE =
        "Original procedurally rigged & smoothly skinned glTF 2.0 asset generated by scripts/ascension_3d_pipeline"
    private const val PIPELINE_LICENSE = "Original / Project-Owned (Zero external copyrighted assets)"
    private const val PIPELINE_ATTRIBUTION = "Project Beast Mode — Ascension 3.0 Skinned 3D Pipeline v2.1"
    private const val PIPELINE_REDISTRIBUTION = "Permitted as bundled app asset within Project Beast Mode"
    private const val PIPELINE_MODIFICATION = "Full source-script regeneration and rigging edits permitted"

    private fun buildSpec(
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
        stageStatus: StageCoverageStatus = StageCoverageStatus.COMPLETED_STAGE_B,
        structurallyValidated: Boolean = true,
        visualPreviewReviewed: Boolean = true
    ) = Exercise3DAssetSpec(
        exerciseId = exerciseId,
        displayName = displayName,
        majorGroup = majorGroup,
        assetPath = assetPath,
        assetTier = Exercise3DAssetTier.PROCEDURAL_SKINNED_ANATOMICAL,
        source = PIPELINE_SOURCE,
        license = PIPELINE_LICENSE,
        attribution = PIPELINE_ATTRIBUTION,
        redistributionTerms = PIPELINE_REDISTRIBUTION,
        modificationTerms = PIPELINE_MODIFICATION,
        fileSizeBytes = fileSizeBytes,
        triangleCount = triangleCount,
        nodeCount = nodeCount,
        skinnedJointCount = 21,
        textureCount = 0,
        animationClips = listOf(clipName),
        animationChannelCount = animationChannelCount,
        defaultDurationSec = defaultDurationSec,
        primaryMuscleMaterials = primaryMuscleMaterials,
        secondaryMuscleMaterials = secondaryMuscleMaterials,
        thumbnailDrawableName = thumbnailDrawableName,
        thumbnailSizeBytes = thumbnailSizeBytes,
        defaultCameraPreset = defaultCameraPreset,
        cameraTargetY = cameraTargetY,
        stageStatus = stageStatus,
        sharedAnimationFrom = null,
        structurallyValidated = structurallyValidated,
        visualPreviewReviewed = visualPreviewReviewed,
        deviceRenderedVerified = false,
        techniqueValidated = false
    )

    private val assetsByExerciseId: Map<String, Exercise3DAssetSpec> = linkedMapOf(
        // ---------------- 6 PRESERVED PHASE 4 PILOTS ----------------
        "incline_db_press" to buildSpec(
            "incline_db_press", "Incline Dumbbell Press", "Chest",
            "models/incline_dumbbell_press.glb", 181964, 4572, 26,
            "incline_press_cycle", 20, 3.2f,
            setOf("mat_muscle_primary_upper_chest"),
            setOf("mat_muscle_secondary_front_delts", "mat_muscle_secondary_triceps"),
            "thumb_ex_incline_db_press", 16834, CameraPreset.THREE_QUARTER, 0.05f,
            StageCoverageStatus.COMPLETED_PILOT
        ),
        "lat_pulldown" to buildSpec(
            "lat_pulldown", "Lat Pulldown", "Back",
            "models/lat_pulldown.glb", 188292, 4832, 25,
            "lat_pulldown_cycle", 17, 3.0f,
            setOf("mat_muscle_primary_lats"),
            setOf("mat_muscle_secondary_biceps", "mat_muscle_secondary_mid_back"),
            "thumb_ex_lat_pulldown", 14030, CameraPreset.BACK, 0.08f,
            StageCoverageStatus.COMPLETED_PILOT
        ),
        "db_lateral_raise" to buildSpec(
            "db_lateral_raise", "Dumbbell Lateral Raise", "Shoulders",
            "models/db_lateral_raise.glb", 156192, 4032, 25,
            "lateral_raise_cycle", 18, 2.8f,
            setOf("mat_muscle_primary_lateral_delts"),
            setOf("mat_muscle_secondary_upper_traps"),
            "thumb_ex_db_lateral_raise", 15561, CameraPreset.FRONT, 0.08f,
            StageCoverageStatus.COMPLETED_PILOT
        ),
        "incline_db_curl" to buildSpec(
            "incline_db_curl", "Incline Dumbbell Curl", "Arms",
            "models/incline_db_curl.glb", 161668, 4076, 26,
            "incline_curl_cycle", 18, 3.0f,
            setOf("mat_muscle_primary_biceps"),
            setOf("mat_muscle_secondary_forearms"),
            "thumb_ex_incline_db_curl", 15696, CameraPreset.THREE_QUARTER, 0.04f,
            StageCoverageStatus.COMPLETED_PILOT
        ),
        "romanian_deadlift" to buildSpec(
            "romanian_deadlift", "Romanian Deadlift", "Legs",
            "models/romanian_deadlift.glb", 188412, 4968, 24,
            "rdl_hinge_cycle", 19, 3.4f,
            setOf("mat_muscle_primary_hamstrings"),
            setOf("mat_muscle_secondary_glutes", "mat_muscle_secondary_lower_back"),
            "thumb_ex_romanian_deadlift", 15238, CameraPreset.SIDE, 0.04f,
            StageCoverageStatus.COMPLETED_PILOT
        ),
        "reverse_crunch" to buildSpec(
            "reverse_crunch", "Reverse Crunch", "Core",
            "models/reverse_crunch.glb", 166208, 4300, 24,
            "reverse_crunch_cycle", 16, 2.8f,
            setOf("mat_muscle_primary_abs"),
            setOf("mat_muscle_secondary_hip_flexors"),
            "thumb_ex_reverse_crunch", 13467, CameraPreset.SIDE, -0.10f,
            StageCoverageStatus.COMPLETED_PILOT
        ),

        // ---------------- 21 PHASE 5.8 STAGE B ANIMATED EXERCISES ----------------
        "flat_machine_chest_press" to buildSpec(
            "flat_machine_chest_press", "Flat Machine Chest Press", "Chest",
            "models/flat_machine_chest_press.glb", 186112, 4712, 26,
            "flat_machine_chest_press_cycle", 17, 3.0f,
            setOf("mat_muscle_primary_chest"),
            setOf("mat_muscle_secondary_front_delts", "mat_muscle_secondary_triceps"),
            "thumb_ex_flat_machine_chest_press", 14107, CameraPreset.THREE_QUARTER, 0.04f
        ),
        "seated_shoulder_press" to buildSpec(
            "seated_shoulder_press", "Seated Shoulder Press", "Shoulders",
            "models/seated_shoulder_press.glb", 194716, 5020, 26,
            "seated_shoulder_press_cycle", 15, 3.0f,
            setOf("mat_muscle_primary_front_delts", "mat_muscle_primary_lateral_delts"),
            setOf("mat_muscle_secondary_triceps", "mat_muscle_secondary_upper_chest"),
            "thumb_ex_seated_shoulder_press", 15919, CameraPreset.THREE_QUARTER, 0.06f
        ),
        "cable_chest_fly" to buildSpec(
            "cable_chest_fly", "Cable Chest Fly", "Chest",
            "models/cable_chest_fly.glb", 172668, 4380, 26,
            "cable_chest_fly_cycle", 17, 3.0f,
            setOf("mat_muscle_primary_chest"),
            setOf("mat_muscle_secondary_front_delts"),
            "thumb_ex_cable_chest_fly", 15468, CameraPreset.FRONT, 0.06f
        ),
        "triceps_rope_pushdown" to buildSpec(
            "triceps_rope_pushdown", "Triceps Rope Pushdown", "Arms",
            "models/triceps_rope_pushdown.glb", 159348, 4116, 26,
            "triceps_rope_pushdown_cycle", 15, 2.8f,
            setOf("mat_muscle_primary_triceps"),
            setOf("mat_muscle_secondary_forearms"),
            "thumb_ex_triceps_rope_pushdown", 13951, CameraPreset.SIDE, 0.06f
        ),
        "overhead_triceps_ext" to buildSpec(
            "overhead_triceps_ext", "Overhead Triceps Extension", "Arms",
            "models/overhead_triceps_ext.glb", 179672, 4644, 26,
            "overhead_triceps_ext_cycle", 15, 2.8f,
            setOf("mat_muscle_primary_triceps"),
            setOf("mat_muscle_secondary_abs"),
            "thumb_ex_overhead_triceps_ext", 15553, CameraPreset.SIDE, 0.08f
        ),
        "chest_supported_row" to buildSpec(
            "chest_supported_row", "Chest-Supported Row", "Back",
            "models/chest_supported_row.glb", 197376, 5084, 26,
            "chest_supported_row_cycle", 17, 3.0f,
            setOf("mat_muscle_primary_upper_back"),
            setOf("mat_muscle_secondary_lats", "mat_muscle_secondary_rear_delts", "mat_muscle_secondary_biceps"),
            "thumb_ex_chest_supported_row", 14511, CameraPreset.THREE_QUARTER, 0.03f
        ),
        "single_arm_cable_pulldown" to buildSpec(
            "single_arm_cable_pulldown", "Single-Arm Cable Pulldown", "Back",
            "models/single_arm_cable_pulldown.glb", 202092, 5168, 26,
            "single_arm_cable_pulldown_cycle", 15, 3.0f,
            setOf("mat_muscle_primary_lats"),
            setOf("mat_muscle_secondary_biceps", "mat_muscle_secondary_abs"),
            "thumb_ex_single_arm_cable_pulldown", 14833, CameraPreset.THREE_QUARTER, 0.05f
        ),
        "reverse_pec_deck" to buildSpec(
            "reverse_pec_deck", "Reverse Pec Deck", "Shoulders",
            "models/reverse_pec_deck.glb", 181592, 4624, 26,
            "reverse_pec_deck_cycle", 17, 2.8f,
            setOf("mat_muscle_primary_rear_delts"),
            setOf("mat_muscle_secondary_upper_back", "mat_muscle_secondary_mid_back"),
            "thumb_ex_reverse_pec_deck", 13983, CameraPreset.BACK, 0.05f
        ),
        "hammer_curl" to buildSpec(
            "hammer_curl", "Hammer Curl", "Arms",
            "models/hammer_curl.glb", 148372, 3968, 25,
            "hammer_curl_cycle", 11, 2.8f,
            setOf("mat_muscle_primary_biceps"),
            setOf("mat_muscle_secondary_forearms"),
            "thumb_ex_hammer_curl", 14999, CameraPreset.THREE_QUARTER, 0.06f
        ),
        "leg_press_hack_squat" to buildSpec(
            "leg_press_hack_squat", "Leg Press / Hack Squat", "Legs",
            "models/leg_press_hack_squat.glb", 173768, 4500, 25,
            "leg_press_hack_squat_cycle", 16, 3.2f,
            setOf("mat_muscle_primary_quads"),
            setOf("mat_muscle_secondary_glutes"),
            "thumb_ex_leg_press_hack_squat", 16879, CameraPreset.SIDE, 0.02f
        ),
        "leg_extension" to buildSpec(
            "leg_extension", "Leg Extension", "Legs",
            "models/leg_extension.glb", 150256, 3884, 25,
            "leg_extension_cycle", 14, 2.8f,
            setOf("mat_muscle_primary_quads"),
            emptySet(),
            "thumb_ex_leg_extension", 14287, CameraPreset.SIDE, 0.02f
        ),
        "seated_leg_curl" to buildSpec(
            "seated_leg_curl", "Seated Leg Curl", "Legs",
            "models/seated_leg_curl.glb", 166804, 4312, 25,
            "seated_leg_curl_cycle", 14, 2.8f,
            setOf("mat_muscle_primary_hamstrings"),
            setOf("mat_muscle_secondary_calves"),
            "thumb_ex_seated_leg_curl", 13755, CameraPreset.SIDE, 0.02f
        ),
        "standing_calf_raise" to buildSpec(
            "standing_calf_raise", "Standing Calf Raise", "Legs",
            "models/standing_calf_raise.glb", 142628, 3756, 25,
            "standing_calf_raise_cycle", 9, 3.0f,
            setOf("mat_muscle_primary_calves"),
            emptySet(),
            "thumb_ex_standing_calf_raise", 15845, CameraPreset.SIDE, 0.05f
        ),
        "cable_crunch" to buildSpec(
            "cable_crunch", "Cable Crunch", "Core",
            "models/cable_crunch.glb", 181340, 4632, 27,
            "cable_crunch_cycle", 15, 2.8f,
            setOf("mat_muscle_primary_abs"),
            setOf("mat_muscle_secondary_obliques"),
            "thumb_ex_cable_crunch", 14912, CameraPreset.SIDE, 0.01f
        ),
        "incline_machine_press" to buildSpec(
            "incline_machine_press", "Incline Machine Press", "Chest",
            "models/incline_machine_press.glb", 184504, 4712, 26,
            "incline_machine_press_cycle", 15, 3.0f,
            setOf("mat_muscle_primary_upper_chest"),
            setOf("mat_muscle_secondary_front_delts", "mat_muscle_secondary_triceps"),
            "thumb_ex_incline_machine_press", 15345, CameraPreset.THREE_QUARTER, 0.05f
        ),
        "seated_cable_row" to buildSpec(
            "seated_cable_row", "Seated Cable Row", "Back",
            "models/seated_cable_row.glb", 198492, 5084, 25,
            "seated_cable_row_cycle", 16, 3.0f,
            setOf("mat_muscle_primary_mid_back"),
            setOf("mat_muscle_secondary_lats", "mat_muscle_secondary_rear_delts", "mat_muscle_secondary_biceps"),
            "thumb_ex_seated_cable_row", 13698, CameraPreset.SIDE, 0.03f
        ),
        "pec_deck_fly" to buildSpec(
            "pec_deck_fly", "Pec Deck Fly", "Chest",
            "models/pec_deck_fly.glb", 167240, 4304, 26,
            "pec_deck_fly_cycle", 15, 3.0f,
            setOf("mat_muscle_primary_chest"),
            setOf("mat_muscle_secondary_front_delts"),
            "thumb_ex_pec_deck_fly", 13409, CameraPreset.FRONT, 0.05f
        ),
        "cable_lateral_raise" to buildSpec(
            "cable_lateral_raise", "Cable Lateral Raise", "Shoulders",
            "models/cable_lateral_raise.glb", 162360, 4164, 25,
            "cable_lateral_raise_cycle", 15, 2.8f,
            setOf("mat_muscle_primary_lateral_delts"),
            setOf("mat_muscle_secondary_upper_traps"),
            "thumb_ex_cable_lateral_raise", 14866, CameraPreset.FRONT, 0.06f
        ),
        "preacher_curl" to buildSpec(
            "preacher_curl", "Preacher Curl", "Arms",
            "models/preacher_curl.glb", 169920, 4448, 25,
            "preacher_curl_cycle", 14, 3.0f,
            setOf("mat_muscle_primary_biceps"),
            setOf("mat_muscle_secondary_forearms"),
            "thumb_ex_preacher_curl", 13513, CameraPreset.THREE_QUARTER, 0.03f
        ),
        "hip_thrust" to buildSpec(
            "hip_thrust", "Hip Thrust", "Legs",
            "models/hip_thrust.glb", 211192, 5604, 25,
            "hip_thrust_cycle", 13, 3.0f,
            setOf("mat_muscle_primary_glutes"),
            setOf("mat_muscle_secondary_hamstrings", "mat_muscle_secondary_abs"),
            "thumb_ex_hip_thrust", 12656, CameraPreset.SIDE, -0.06f
        ),
        "seated_calf_raise" to buildSpec(
            "seated_calf_raise", "Seated Calf Raise", "Legs",
            "models/seated_calf_raise.glb", 146608, 3732, 25,
            "seated_calf_raise_cycle", 16, 3.0f,
            setOf("mat_muscle_primary_calves"),
            emptySet(),
            "thumb_ex_seated_calf_raise", 15042, CameraPreset.SIDE, 0.01f
        ),

        // ---------------- 23 PHASE 5.8 STAGE C PRIORITY EXERCISES ----------------
        "push_up" to buildSpec(
            "push_up", "Standard Push-Up", "Chest",
            "models/push_up.glb", 170740, 4364, 24,
            "PushUp_Loop", 20, 2.6f,
            setOf("mat_muscle_primary_chest"),
            setOf("mat_muscle_secondary_triceps", "mat_muscle_secondary_front_delts"),
            "thumb_ex_push_up", 13661, CameraPreset.SIDE, -0.04f,
            StageCoverageStatus.COMPLETED_STAGE_C
        ),
        "incline_push_up" to buildSpec(
            "incline_push_up", "Incline Push-Up", "Chest",
            "models/incline_push_up.glb", 175492, 4424, 24,
            "InclinePushUp_Loop", 21, 2.6f,
            setOf("mat_muscle_primary_chest"),
            setOf("mat_muscle_secondary_triceps", "mat_muscle_secondary_front_delts"),
            "thumb_ex_incline_push_up", 12651, CameraPreset.SIDE, 0.02f,
            StageCoverageStatus.COMPLETED_STAGE_C
        ),
        "flat_db_bench_press" to buildSpec(
            "flat_db_bench_press", "Flat Dumbbell Bench Press", "Chest",
            "models/flat_db_bench_press.glb", 179724, 4560, 26,
            "FlatDbBenchPress_Loop", 18, 3.0f,
            setOf("mat_muscle_primary_chest"),
            setOf("mat_muscle_secondary_triceps", "mat_muscle_secondary_front_delts"),
            "thumb_ex_flat_db_bench_press", 15508, CameraPreset.THREE_QUARTER, 0.02f,
            StageCoverageStatus.COMPLETED_STAGE_C
        ),
        "barbell_bench_press" to buildSpec(
            "barbell_bench_press", "Barbell Bench Press", "Chest",
            "models/barbell_bench_press.glb", 199864, 5156, 25,
            "BarbellBenchPress_Loop", 17, 3.1f,
            setOf("mat_muscle_primary_chest"),
            setOf("mat_muscle_secondary_triceps", "mat_muscle_secondary_front_delts"),
            "thumb_ex_barbell_bench_press", 17304, CameraPreset.THREE_QUARTER, 0.03f,
            StageCoverageStatus.COMPLETED_STAGE_C
        ),
        "band_chest_press" to buildSpec(
            "band_chest_press", "Resistance Band Chest Press", "Chest",
            "models/band_chest_press.glb", 182332, 4524, 28,
            "BandChestPress_Loop", 24, 2.8f,
            setOf("mat_muscle_primary_chest"),
            setOf("mat_muscle_secondary_triceps", "mat_muscle_secondary_front_delts"),
            "thumb_ex_band_chest_press", 14971, CameraPreset.THREE_QUARTER, 0.05f,
            StageCoverageStatus.COMPLETED_STAGE_C
        ),
        "chest_dips" to buildSpec(
            "chest_dips", "Parallel Bar Chest Dip", "Chest",
            "models/chest_dips.glb", 177724, 4608, 24,
            "ChestDips_Loop", 16, 2.9f,
            setOf("mat_muscle_primary_chest"),
            setOf("mat_muscle_secondary_triceps", "mat_muscle_secondary_front_delts"),
            "thumb_ex_chest_dips", 16192, CameraPreset.THREE_QUARTER, 0.04f,
            StageCoverageStatus.COMPLETED_STAGE_C
        ),
        "pull_up" to buildSpec(
            "pull_up", "Pull-Up", "Back",
            "models/pull_up.glb", 176424, 4596, 24,
            "PullUp_Loop", 16, 3.0f,
            setOf("mat_muscle_primary_lats"),
            setOf("mat_muscle_secondary_biceps", "mat_muscle_secondary_upper_back"),
            "thumb_ex_pull_up", 15114, CameraPreset.THREE_QUARTER, 0.08f,
            StageCoverageStatus.COMPLETED_STAGE_C
        ),
        "assisted_pull_up" to buildSpec(
            "assisted_pull_up", "Assisted Pull-Up", "Back",
            "models/assisted_pull_up.glb", 187500, 4780, 25,
            "AssistedPullUp_Loop", 17, 3.0f,
            setOf("mat_muscle_primary_lats"),
            setOf("mat_muscle_secondary_biceps", "mat_muscle_secondary_upper_back"),
            "thumb_ex_assisted_pull_up", 15175, CameraPreset.THREE_QUARTER, 0.07f,
            StageCoverageStatus.COMPLETED_STAGE_C
        ),
        "inverted_row" to buildSpec(
            "inverted_row", "Inverted Bodyweight Row", "Back",
            "models/inverted_row.glb", 174464, 4560, 24,
            "InvertedRow_Loop", 16, 2.8f,
            setOf("mat_muscle_primary_upper_back"),
            setOf("mat_muscle_secondary_lats", "mat_muscle_secondary_biceps"),
            "thumb_ex_inverted_row", 16021, CameraPreset.SIDE, 0.00f,
            StageCoverageStatus.COMPLETED_STAGE_C
        ),
        "single_arm_db_row" to buildSpec(
            "single_arm_db_row", "Single-Arm Dumbbell Row", "Back",
            "models/single_arm_db_row.glb", 179776, 4616, 25,
            "SingleArmDbRow_Loop", 16, 2.9f,
            setOf("mat_muscle_primary_lats"),
            setOf("mat_muscle_secondary_upper_back", "mat_muscle_secondary_biceps"),
            "thumb_ex_single_arm_db_row", 14673, CameraPreset.SIDE, 0.02f,
            StageCoverageStatus.COMPLETED_STAGE_C
        ),
        "barbell_bent_over_row" to buildSpec(
            "barbell_bent_over_row", "Barbell Bent-Over Row", "Back",
            "models/barbell_bent_over_row.glb", 187820, 5008, 24,
            "BarbellBentOverRow_Loop", 17, 3.0f,
            setOf("mat_muscle_primary_upper_back"),
            setOf("mat_muscle_secondary_lats", "mat_muscle_secondary_biceps"),
            "thumb_ex_barbell_bent_over_row", 15149, CameraPreset.SIDE, 0.04f,
            StageCoverageStatus.COMPLETED_STAGE_C
        ),
        "band_seated_row" to buildSpec(
            "band_seated_row", "Resistance Band Seated Row", "Back",
            "models/band_seated_row.glb", 186288, 4616, 29,
            "BandSeatedRow_Loop", 23, 2.8f,
            setOf("mat_muscle_primary_mid_back"),
            setOf("mat_muscle_secondary_lats", "mat_muscle_secondary_biceps"),
            "thumb_ex_band_seated_row", 15083, CameraPreset.SIDE, -0.02f,
            StageCoverageStatus.COMPLETED_STAGE_C
        ),
        "band_lat_pulldown" to buildSpec(
            "band_lat_pulldown", "Resistance Band Lat Pulldown", "Back",
            "models/band_lat_pulldown.glb", 190044, 4752, 29,
            "BandLatPulldown_Loop", 21, 2.9f,
            setOf("mat_muscle_primary_lats"),
            setOf("mat_muscle_secondary_biceps", "mat_muscle_secondary_mid_back"),
            "thumb_ex_band_lat_pulldown", 16102, CameraPreset.THREE_QUARTER, 0.05f,
            StageCoverageStatus.COMPLETED_STAGE_C
        ),
        "straight_arm_cable_pulldown" to buildSpec(
            "straight_arm_cable_pulldown", "Straight-Arm Cable Pulldown", "Back",
            "models/straight_arm_cable_pulldown.glb", 204748, 5228, 26,
            "StraightArmPulldown_Loop", 19, 2.9f,
            setOf("mat_muscle_primary_lats"),
            setOf("mat_muscle_secondary_triceps", "mat_muscle_secondary_abs"),
            "thumb_ex_straight_arm_cable_pulldown", 14545, CameraPreset.SIDE, 0.05f,
            StageCoverageStatus.COMPLETED_STAGE_C
        ),
        "standing_barbell_ohp" to buildSpec(
            "standing_barbell_ohp", "Standing Barbell Overhead Press", "Shoulders",
            "models/standing_barbell_ohp.glb", 181580, 4840, 24,
            "StandingBarbellOHP_Loop", 16, 3.0f,
            setOf("mat_muscle_primary_front_delts"),
            setOf("mat_muscle_secondary_triceps", "mat_muscle_secondary_upper_traps"),
            "thumb_ex_standing_barbell_ohp", 14917, CameraPreset.THREE_QUARTER, 0.08f,
            StageCoverageStatus.COMPLETED_STAGE_C
        ),
        "arnold_db_press" to buildSpec(
            "arnold_db_press", "Arnold Dumbbell Press", "Shoulders",
            "models/arnold_db_press.glb", 180272, 4572, 26,
            "ArnoldDbPress_Loop", 18, 3.0f,
            setOf("mat_muscle_primary_front_delts"),
            setOf("mat_muscle_secondary_lateral_delts", "mat_muscle_secondary_triceps"),
            "thumb_ex_arnold_db_press", 16684, CameraPreset.FRONT, 0.05f,
            StageCoverageStatus.COMPLETED_STAGE_C
        ),
        "pike_push_up" to buildSpec(
            "pike_push_up", "Pike Push-Up", "Shoulders",
            "models/pike_push_up.glb", 170716, 4364, 24,
            "PikePushUp_Loop", 20, 2.7f,
            setOf("mat_muscle_primary_front_delts"),
            setOf("mat_muscle_secondary_triceps", "mat_muscle_secondary_upper_chest"),
            "thumb_ex_pike_push_up", 15062, CameraPreset.SIDE, -0.02f,
            StageCoverageStatus.COMPLETED_STAGE_C
        ),
        "cable_face_pull" to buildSpec(
            "cable_face_pull", "Cable Face Pull", "Shoulders",
            "models/cable_face_pull.glb", 180080, 4532, 26,
            "CableFacePull_Loop", 20, 2.8f,
            setOf("mat_muscle_primary_rear_delts"),
            setOf("mat_muscle_secondary_upper_traps", "mat_muscle_secondary_mid_back"),
            "thumb_ex_cable_face_pull", 14700, CameraPreset.SIDE, 0.06f,
            StageCoverageStatus.COMPLETED_STAGE_C
        ),
        "band_pull_apart" to buildSpec(
            "band_pull_apart", "Resistance Band Pull-Apart", "Shoulders",
            "models/band_pull_apart.glb", 162180, 4248, 24,
            "BandPullApart_Loop", 16, 2.6f,
            setOf("mat_muscle_primary_rear_delts"),
            setOf("mat_muscle_secondary_mid_back", "mat_muscle_secondary_upper_traps"),
            "thumb_ex_band_pull_apart", 14825, CameraPreset.FRONT, 0.06f,
            StageCoverageStatus.COMPLETED_STAGE_C
        ),
        "bent_over_db_rear_delt_fly" to buildSpec(
            "bent_over_db_rear_delt_fly", "Bent-Over Dumbbell Rear Delt Fly", "Shoulders",
            "models/bent_over_db_rear_delt_fly.glb", 167328, 4352, 25,
            "BentOverRearDeltFly_Loop", 16, 2.8f,
            setOf("mat_muscle_primary_rear_delts"),
            setOf("mat_muscle_secondary_upper_back", "mat_muscle_secondary_upper_traps"),
            "thumb_ex_bent_over_db_rear_delt_fly", 15829, CameraPreset.THREE_QUARTER, 0.03f,
            StageCoverageStatus.COMPLETED_STAGE_C
        ),
        "ez_bar_bicep_curl" to buildSpec(
            "ez_bar_bicep_curl", "EZ-Bar Bicep Curl", "Arms",
            "models/ez_bar_bicep_curl.glb", 162208, 4352, 24,
            "EzBarBicepCurl_Loop", 14, 2.8f,
            setOf("mat_muscle_primary_biceps"),
            setOf("mat_muscle_secondary_forearms"),
            "thumb_ex_ez_bar_bicep_curl", 15431, CameraPreset.THREE_QUARTER, 0.06f,
            StageCoverageStatus.COMPLETED_STAGE_C
        ),
        "cable_bicep_curl" to buildSpec(
            "cable_bicep_curl", "Cable Bicep Curl", "Arms",
            "models/cable_bicep_curl.glb", 164208, 4196, 26,
            "CableBicepCurl_Loop", 17, 2.8f,
            setOf("mat_muscle_primary_biceps"),
            setOf("mat_muscle_secondary_forearms"),
            "thumb_ex_cable_bicep_curl", 14654, CameraPreset.SIDE, 0.05f,
            StageCoverageStatus.COMPLETED_STAGE_C
        ),
        "band_bicep_curl" to buildSpec(
            "band_bicep_curl", "Resistance Band Bicep Curl", "Arms",
            "models/band_bicep_curl.glb", 158044, 3952, 28,
            "BandBicepCurl_Loop", 23, 2.8f,
            setOf("mat_muscle_primary_biceps"),
            setOf("mat_muscle_secondary_forearms"),
            "thumb_ex_band_bicep_curl", 15777, CameraPreset.THREE_QUARTER, 0.05f,
            StageCoverageStatus.COMPLETED_STAGE_C
        )
    ).apply {
        putAll(
            Exercise3DStageDEManifestEntries.buildStageDAndESpecs {
                    id, name, grp, path, size, tris, nodes, clip, ch, dur, prim, sec, thumb, tSize, cam, camY, status ->
                buildSpec(
                    id, name, grp, path, size, tris, nodes, clip, ch, dur, prim, sec, thumb, tSize, cam, camY, status
                )
            }
        )
    }

    private val stageFAssetsByExerciseId: Map<String, Exercise3DAssetSpec> =
        Exercise3DStageFManifestEntries.buildStageFSpecs {
                id, name, grp, path, size, tris, nodes, clip, ch, dur, prim, sec, thumb, tSize, cam, camY, status ->
            buildSpec(
                id, name, grp, path, size, tris, nodes, clip, ch, dur, prim, sec, thumb, tSize, cam, camY, status
            )
        }

    private val expandedAssetsByExerciseId: Map<String, Exercise3DAssetSpec> =
        LinkedHashMap<String, Exercise3DAssetSpec>(assetsByExerciseId.size + stageFAssetsByExerciseId.size).apply {
            putAll(assetsByExerciseId)
            putAll(stageFAssetsByExerciseId)
        }

    val stageBExerciseIds: Set<String> = assetsByExerciseId.values
        .filter { it.stageStatus == StageCoverageStatus.COMPLETED_STAGE_B }
        .map { it.exerciseId }
        .toSet()

    val stageCExerciseIds: Set<String> = assetsByExerciseId.values
        .filter { it.stageStatus == StageCoverageStatus.COMPLETED_STAGE_C }
        .map { it.exerciseId }
        .toSet()

    val stageDExerciseIds: Set<String> = assetsByExerciseId.values
        .filter { it.stageStatus == StageCoverageStatus.COMPLETED_STAGE_D }
        .map { it.exerciseId }
        .toSet()

    val stageEExerciseIds: Set<String> = assetsByExerciseId.values
        .filter { it.stageStatus == StageCoverageStatus.COMPLETED_STAGE_E }
        .map { it.exerciseId }
        .toSet()

    val stageFExerciseIds: Set<String> = stageFAssetsByExerciseId.keys

    val originalCatalog96Ids: Set<String> = assetsByExerciseId.keys

    /** Resolves ANY of the 123 unique animated models (96 original catalog + 27 Stage F4 prep/recovery). */
    fun specFor(exerciseId: String): Exercise3DAssetSpec? = expandedAssetsByExerciseId[exerciseId]

    fun hasAsset(exerciseId: String): Boolean = expandedAssetsByExerciseId.containsKey(exerciseId)

    fun isPreservedPilot(exerciseId: String): Boolean = exerciseId in originalPilotIds

    /** Original 96/96 catalog assets (strictly separated from Stage F4 expansion). */
    fun allAssets(): List<Exercise3DAssetSpec> = assetsByExerciseId.values.toList()

    /** Full expanded 123/123 deduplicated animated library (96 original + 27 Stage F4 prep/recovery). */
    fun allExpandedAssets(): List<Exercise3DAssetSpec> = expandedAssetsByExerciseId.values.toList()

    /** Original 96/96 GLB storage footprint in bytes. */
    fun totalBundledGlbBytes(): Long = assetsByExerciseId.values.sumOf { it.fileSizeBytes.toLong() }

    /** Expanded 123/123 GLB storage footprint in bytes. */
    fun totalExpandedBundledGlbBytes(): Long = expandedAssetsByExerciseId.values.sumOf { it.fileSizeBytes.toLong() }

    /**
     * Maps ONLY exercises with an actual model-derived bundled PNG thumbnail in `res/drawable-nodpi/`
     * to their Android drawable resource ID. Pending Stages D-E exercises return `null`.
     */
    fun thumbnailResIdFor(exerciseId: String): Int? = when (exerciseId) {
        // 6 Preserved Pilots
        "incline_db_press" -> R.drawable.thumb_ex_incline_db_press
        "lat_pulldown" -> R.drawable.thumb_ex_lat_pulldown
        "db_lateral_raise" -> R.drawable.thumb_ex_db_lateral_raise
        "incline_db_curl" -> R.drawable.thumb_ex_incline_db_curl
        "romanian_deadlift" -> R.drawable.thumb_ex_romanian_deadlift
        "reverse_crunch" -> R.drawable.thumb_ex_reverse_crunch
        // 21 Stage B Models
        "flat_machine_chest_press" -> R.drawable.thumb_ex_flat_machine_chest_press
        "seated_shoulder_press" -> R.drawable.thumb_ex_seated_shoulder_press
        "cable_chest_fly" -> R.drawable.thumb_ex_cable_chest_fly
        "triceps_rope_pushdown" -> R.drawable.thumb_ex_triceps_rope_pushdown
        "overhead_triceps_ext" -> R.drawable.thumb_ex_overhead_triceps_ext
        "chest_supported_row" -> R.drawable.thumb_ex_chest_supported_row
        "single_arm_cable_pulldown" -> R.drawable.thumb_ex_single_arm_cable_pulldown
        "reverse_pec_deck" -> R.drawable.thumb_ex_reverse_pec_deck
        "hammer_curl" -> R.drawable.thumb_ex_hammer_curl
        "leg_press_hack_squat" -> R.drawable.thumb_ex_leg_press_hack_squat
        "leg_extension" -> R.drawable.thumb_ex_leg_extension
        "seated_leg_curl" -> R.drawable.thumb_ex_seated_leg_curl
        "standing_calf_raise" -> R.drawable.thumb_ex_standing_calf_raise
        "cable_crunch" -> R.drawable.thumb_ex_cable_crunch
        "incline_machine_press" -> R.drawable.thumb_ex_incline_machine_press
        "seated_cable_row" -> R.drawable.thumb_ex_seated_cable_row
        "pec_deck_fly" -> R.drawable.thumb_ex_pec_deck_fly
        "cable_lateral_raise" -> R.drawable.thumb_ex_cable_lateral_raise
        "preacher_curl" -> R.drawable.thumb_ex_preacher_curl
        "hip_thrust" -> R.drawable.thumb_ex_hip_thrust
        "seated_calf_raise" -> R.drawable.thumb_ex_seated_calf_raise
        // 23 Stage C Models
        "push_up" -> R.drawable.thumb_ex_push_up
        "incline_push_up" -> R.drawable.thumb_ex_incline_push_up
        "flat_db_bench_press" -> R.drawable.thumb_ex_flat_db_bench_press
        "barbell_bench_press" -> R.drawable.thumb_ex_barbell_bench_press
        "band_chest_press" -> R.drawable.thumb_ex_band_chest_press
        "chest_dips" -> R.drawable.thumb_ex_chest_dips
        "pull_up" -> R.drawable.thumb_ex_pull_up
        "assisted_pull_up" -> R.drawable.thumb_ex_assisted_pull_up
        "inverted_row" -> R.drawable.thumb_ex_inverted_row
        "single_arm_db_row" -> R.drawable.thumb_ex_single_arm_db_row
        "barbell_bent_over_row" -> R.drawable.thumb_ex_barbell_bent_over_row
        "band_seated_row" -> R.drawable.thumb_ex_band_seated_row
        "band_lat_pulldown" -> R.drawable.thumb_ex_band_lat_pulldown
        "straight_arm_cable_pulldown" -> R.drawable.thumb_ex_straight_arm_cable_pulldown
        "standing_barbell_ohp" -> R.drawable.thumb_ex_standing_barbell_ohp
        "arnold_db_press" -> R.drawable.thumb_ex_arnold_db_press
        "pike_push_up" -> R.drawable.thumb_ex_pike_push_up
        "cable_face_pull" -> R.drawable.thumb_ex_cable_face_pull
        "band_pull_apart" -> R.drawable.thumb_ex_band_pull_apart
        "bent_over_db_rear_delt_fly" -> R.drawable.thumb_ex_bent_over_db_rear_delt_fly
        "ez_bar_bicep_curl" -> R.drawable.thumb_ex_ez_bar_bicep_curl
        "cable_bicep_curl" -> R.drawable.thumb_ex_cable_bicep_curl
        "band_bicep_curl" -> R.drawable.thumb_ex_band_bicep_curl
        else -> Exercise3DStageDEManifestEntries.thumbnailResIdForStageDAndE(exerciseId)
            ?: Exercise3DStageFManifestEntries.thumbnailResIdForStageF(exerciseId)
    }
}

/**
 * Deterministic single-active-renderer toggle rule for Active Workout:
 * guarantees at most ONE expanded 3D viewport exists in the workout list at any time.
 */
fun nextSingleActive3DExerciseId(currentExpandedId: String?, clickedExerciseId: String): String? =
    if (currentExpandedId == clickedExerciseId) null else clickedExerciseId

/**
 * Deterministic state resolver used by both the Compose 3D viewer and JVM unit tests.
 */
fun resolveInitialViewerState(
    exerciseId: String,
    graphicsQuality: AscensionGraphicsQuality,
    deviceSupported: Boolean,
    unsupportedReason: String = "OpenGL ES 3.0+ hardware acceleration unavailable"
): ViewerRenderState {
    val spec = Exercise3DAssetManifest.specFor(exerciseId)
        ?: return ViewerRenderState.MissingAsset(exerciseId)
    if (graphicsQuality == AscensionGraphicsQuality.PERFORMANCE) {
        return ViewerRenderState.PerformanceStaticMode(spec)
    }
    if (!deviceSupported) {
        return ViewerRenderState.UnsupportedDevice(unsupportedReason)
    }
    return ViewerRenderState.Loading
}

/**
 * Target frame interval in nanoseconds based on Ascension graphics quality tier.
 */
fun frameIntervalNanosForTier(tier: AscensionGraphicsQuality): Long = when (tier) {
    AscensionGraphicsQuality.ULTRA -> 16_000_000L // ~60 FPS
    AscensionGraphicsQuality.BALANCED -> 25_000_000L // ~40 FPS adaptive battery-friendly cap
    AscensionGraphicsQuality.PERFORMANCE -> Long.MAX_VALUE // Static fallback, no render loop
}
