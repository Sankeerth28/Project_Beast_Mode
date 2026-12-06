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
    val deviceRenderedVerified: Boolean = false,
    val techniqueValidated: Boolean = false
)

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
 * Honesty & Quality Gate Rule (Phase 4 Stage A/B Checkpoint):
 * - ONLY the 6 verified Stage A/B pilot exercises (1 per major muscle group) with actual bundled
 *   rigged & skinned `.glb` files in `app/src/main/assets/models/` are registered here.
 * - The remaining 21 seeded exercises honestly resolve to `ViewerRenderState.MissingAsset` and render
 *   clean static fallbacks until human visual & technique sign-off approves Stage C/D expansion.
 * - `deviceRenderedVerified` and `techniqueValidated` remain `false` until verified on actual Android hardware.
 */
object Exercise3DAssetManifest {

    private const val PIPELINE_SOURCE =
        "Original procedurally rigged & smoothly skinned glTF 2.0 asset generated by scripts/ascension_3d_pipeline"
    private const val PIPELINE_LICENSE = "Original / Project-Owned (Zero external copyrighted assets)"
    private const val PIPELINE_ATTRIBUTION = "Project Beast Mode — Ascension 3.0 Skinned 3D Pipeline v2"
    private const val PIPELINE_REDISTRIBUTION = "Permitted as bundled app asset within Project Beast Mode"
    private const val PIPELINE_MODIFICATION = "Full source-script regeneration and rigging edits permitted"

    private val assetsByExerciseId: Map<String, Exercise3DAssetSpec> = mapOf(
        // Stage A Upgraded Pilot — Chest
        "incline_db_press" to Exercise3DAssetSpec(
            exerciseId = "incline_db_press",
            displayName = "Incline Dumbbell Press",
            majorGroup = "Chest",
            assetPath = "models/incline_dumbbell_press.glb",
            assetTier = Exercise3DAssetTier.PROCEDURAL_SKINNED_ANATOMICAL,
            source = PIPELINE_SOURCE,
            license = PIPELINE_LICENSE,
            attribution = PIPELINE_ATTRIBUTION,
            redistributionTerms = PIPELINE_REDISTRIBUTION,
            modificationTerms = PIPELINE_MODIFICATION,
            fileSizeBytes = 181964,
            triangleCount = 4572,
            nodeCount = 26,
            skinnedJointCount = 21,
            textureCount = 0,
            animationClips = listOf("incline_press_cycle"),
            animationChannelCount = 20,
            defaultDurationSec = 3.2f,
            primaryMuscleMaterials = setOf("mat_muscle_primary_upper_chest"),
            secondaryMuscleMaterials = setOf(
                "mat_muscle_secondary_front_delts",
                "mat_muscle_secondary_triceps"
            ),
            thumbnailDrawableName = "thumb_ex_incline_db_press",
            thumbnailSizeBytes = 16834,
            defaultCameraPreset = CameraPreset.THREE_QUARTER,
            cameraTargetY = 0.05f,
            deviceRenderedVerified = false,
            techniqueValidated = false
        ),
        // Stage B Pilot — Back
        "lat_pulldown" to Exercise3DAssetSpec(
            exerciseId = "lat_pulldown",
            displayName = "Lat Pulldown",
            majorGroup = "Back",
            assetPath = "models/lat_pulldown.glb",
            assetTier = Exercise3DAssetTier.PROCEDURAL_SKINNED_ANATOMICAL,
            source = PIPELINE_SOURCE,
            license = PIPELINE_LICENSE,
            attribution = PIPELINE_ATTRIBUTION,
            redistributionTerms = PIPELINE_REDISTRIBUTION,
            modificationTerms = PIPELINE_MODIFICATION,
            fileSizeBytes = 188292,
            triangleCount = 4832,
            nodeCount = 25,
            skinnedJointCount = 21,
            textureCount = 0,
            animationClips = listOf("lat_pulldown_cycle"),
            animationChannelCount = 17,
            defaultDurationSec = 3.0f,
            primaryMuscleMaterials = setOf("mat_muscle_primary_lats"),
            secondaryMuscleMaterials = setOf(
                "mat_muscle_secondary_biceps",
                "mat_muscle_secondary_mid_back"
            ),
            thumbnailDrawableName = "thumb_ex_lat_pulldown",
            thumbnailSizeBytes = 14030,
            defaultCameraPreset = CameraPreset.BACK,
            cameraTargetY = 0.08f,
            deviceRenderedVerified = false,
            techniqueValidated = false
        ),
        // Stage B Pilot — Shoulders
        "db_lateral_raise" to Exercise3DAssetSpec(
            exerciseId = "db_lateral_raise",
            displayName = "Dumbbell Lateral Raise",
            majorGroup = "Shoulders",
            assetPath = "models/db_lateral_raise.glb",
            assetTier = Exercise3DAssetTier.PROCEDURAL_SKINNED_ANATOMICAL,
            source = PIPELINE_SOURCE,
            license = PIPELINE_LICENSE,
            attribution = PIPELINE_ATTRIBUTION,
            redistributionTerms = PIPELINE_REDISTRIBUTION,
            modificationTerms = PIPELINE_MODIFICATION,
            fileSizeBytes = 156192,
            triangleCount = 4032,
            nodeCount = 25,
            skinnedJointCount = 21,
            textureCount = 0,
            animationClips = listOf("lateral_raise_cycle"),
            animationChannelCount = 18,
            defaultDurationSec = 2.8f,
            primaryMuscleMaterials = setOf("mat_muscle_primary_lateral_delts"),
            secondaryMuscleMaterials = setOf("mat_muscle_secondary_upper_traps"),
            thumbnailDrawableName = "thumb_ex_db_lateral_raise",
            thumbnailSizeBytes = 15561,
            defaultCameraPreset = CameraPreset.FRONT,
            cameraTargetY = 0.08f,
            deviceRenderedVerified = false,
            techniqueValidated = false
        ),
        // Stage B Pilot — Arms
        "incline_db_curl" to Exercise3DAssetSpec(
            exerciseId = "incline_db_curl",
            displayName = "Incline Dumbbell Curl",
            majorGroup = "Arms",
            assetPath = "models/incline_db_curl.glb",
            assetTier = Exercise3DAssetTier.PROCEDURAL_SKINNED_ANATOMICAL,
            source = PIPELINE_SOURCE,
            license = PIPELINE_LICENSE,
            attribution = PIPELINE_ATTRIBUTION,
            redistributionTerms = PIPELINE_REDISTRIBUTION,
            modificationTerms = PIPELINE_MODIFICATION,
            fileSizeBytes = 161668,
            triangleCount = 4076,
            nodeCount = 26,
            skinnedJointCount = 21,
            textureCount = 0,
            animationClips = listOf("incline_curl_cycle"),
            animationChannelCount = 18,
            defaultDurationSec = 3.0f,
            primaryMuscleMaterials = setOf("mat_muscle_primary_biceps"),
            secondaryMuscleMaterials = setOf("mat_muscle_secondary_forearms"),
            thumbnailDrawableName = "thumb_ex_incline_db_curl",
            thumbnailSizeBytes = 15696,
            defaultCameraPreset = CameraPreset.THREE_QUARTER,
            cameraTargetY = 0.04f,
            deviceRenderedVerified = false,
            techniqueValidated = false
        ),
        // Stage B Pilot — Legs
        "romanian_deadlift" to Exercise3DAssetSpec(
            exerciseId = "romanian_deadlift",
            displayName = "Romanian Deadlift",
            majorGroup = "Legs",
            assetPath = "models/romanian_deadlift.glb",
            assetTier = Exercise3DAssetTier.PROCEDURAL_SKINNED_ANATOMICAL,
            source = PIPELINE_SOURCE,
            license = PIPELINE_LICENSE,
            attribution = PIPELINE_ATTRIBUTION,
            redistributionTerms = PIPELINE_REDISTRIBUTION,
            modificationTerms = PIPELINE_MODIFICATION,
            fileSizeBytes = 188412,
            triangleCount = 4968,
            nodeCount = 24,
            skinnedJointCount = 21,
            textureCount = 0,
            animationClips = listOf("rdl_hinge_cycle"),
            animationChannelCount = 19,
            defaultDurationSec = 3.4f,
            primaryMuscleMaterials = setOf("mat_muscle_primary_hamstrings"),
            secondaryMuscleMaterials = setOf(
                "mat_muscle_secondary_glutes",
                "mat_muscle_secondary_lower_back"
            ),
            thumbnailDrawableName = "thumb_ex_romanian_deadlift",
            thumbnailSizeBytes = 15238,
            defaultCameraPreset = CameraPreset.SIDE,
            cameraTargetY = 0.04f,
            deviceRenderedVerified = false,
            techniqueValidated = false
        ),
        // Stage B Pilot — Core
        "reverse_crunch" to Exercise3DAssetSpec(
            exerciseId = "reverse_crunch",
            displayName = "Reverse Crunch",
            majorGroup = "Core",
            assetPath = "models/reverse_crunch.glb",
            assetTier = Exercise3DAssetTier.PROCEDURAL_SKINNED_ANATOMICAL,
            source = PIPELINE_SOURCE,
            license = PIPELINE_LICENSE,
            attribution = PIPELINE_ATTRIBUTION,
            redistributionTerms = PIPELINE_REDISTRIBUTION,
            modificationTerms = PIPELINE_MODIFICATION,
            fileSizeBytes = 166208,
            triangleCount = 4300,
            nodeCount = 24,
            skinnedJointCount = 21,
            textureCount = 0,
            animationClips = listOf("reverse_crunch_cycle"),
            animationChannelCount = 16,
            defaultDurationSec = 2.8f,
            primaryMuscleMaterials = setOf("mat_muscle_primary_abs"),
            secondaryMuscleMaterials = setOf("mat_muscle_secondary_hip_flexors"),
            thumbnailDrawableName = "thumb_ex_reverse_crunch",
            thumbnailSizeBytes = 13467,
            defaultCameraPreset = CameraPreset.SIDE,
            cameraTargetY = -0.10f,
            deviceRenderedVerified = false,
            techniqueValidated = false
        )
    )

    fun specFor(exerciseId: String): Exercise3DAssetSpec? = assetsByExerciseId[exerciseId]

    fun hasAsset(exerciseId: String): Boolean = assetsByExerciseId.containsKey(exerciseId)

    fun allAssets(): List<Exercise3DAssetSpec> = assetsByExerciseId.values.toList()

    /**
     * Maps ONLY exercises with an actual model-derived bundled PNG thumbnail in `res/drawable/`
     * to their Android drawable resource ID. Unmapped exercises return `null`.
     */
    fun thumbnailResIdFor(exerciseId: String): Int? = when (exerciseId) {
        "incline_db_press" -> R.drawable.thumb_ex_incline_db_press
        "lat_pulldown" -> R.drawable.thumb_ex_lat_pulldown
        "db_lateral_raise" -> R.drawable.thumb_ex_db_lateral_raise
        "incline_db_curl" -> R.drawable.thumb_ex_incline_db_curl
        "romanian_deadlift" -> R.drawable.thumb_ex_romanian_deadlift
        "reverse_crunch" -> R.drawable.thumb_ex_reverse_crunch
        else -> null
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
