package com.example.ui.three_d

import kotlin.math.sqrt

/**
 * Pure, idempotent, zero-shear 4x4 column-major transform math for non-destructive anatomical
 * frame scaling on the shared 21-joint procedural rig (Phase 5.9.1).
 *
 * Mathematical invariant (fixes BUG-591-01 & BUG-591-02):
 * 1. Parent frame joints (`joint_spine_upper`, `joint_pelvis`) scale their local-X axis
 *    (column 0: indices `0, 1, 2`) to `s` via normalized length replacement:
 *      `L_parent = T_p * R_p * diag(s, 1, 1)`
 * 2. Immediate child joints (`joint_shoulder_l/r`, `joint_neck`, `joint_spine_lower`,
 *    `joint_hip_l/r`) scale ROW 0 of their local 3x3 linear block (indices `0, 4, 8`) to `1/s`
 *    via normalized row-0 length replacement:
 *      `L_child  = T_c * diag(1/s, 1, 1) * R_c`
 * 3. Matrix product:
 *      `(R_p * diag(s, 1, 1)) * (diag(1/s, 1, 1) * R_c) = R_p * R_c`
 *    - Child translation `T_c.x` still widens/narrows cleanly by `s` (broader/narrower shoulders & pelvis).
 *    - Child world orientation is 100% pure orthonormal rotation `R_p * R_c` with ZERO shear at ANY
 *      3D parent or child joint rotation (bench press, overhead press, lateral raise, hip thrust, etc.).
 *    - Normalizing before scaling makes every call strictly idempotent across infinite 60 FPS frames
 *      and restores exact `1.0f` unit scale on reset to [AnatomicalModelProfile.NEUTRAL].
 */
object AnatomicalFrameTransformMath {

    enum class ScaleAxisMode {
        /** Parent joint: normalize & scale column 0 (indices 0, 1, 2) by targetScale. */
        PARENT_COLUMN_0,
        /** Child inverse-compensation joint: normalize & scale row 0 (indices 0, 4, 8) by targetScale. */
        CHILD_ROW_0
    }

    data class JointTransformRule(
        val jointName: String,
        val mode: ScaleAxisMode
    )

    val ALL_JOINT_RULES: List<JointTransformRule> = listOf(
        JointTransformRule("joint_spine_upper", ScaleAxisMode.PARENT_COLUMN_0),
        JointTransformRule("joint_shoulder_l", ScaleAxisMode.CHILD_ROW_0),
        JointTransformRule("joint_shoulder_r", ScaleAxisMode.CHILD_ROW_0),
        JointTransformRule("joint_neck", ScaleAxisMode.CHILD_ROW_0),
        JointTransformRule("joint_pelvis", ScaleAxisMode.PARENT_COLUMN_0),
        JointTransformRule("joint_spine_lower", ScaleAxisMode.CHILD_ROW_0),
        JointTransformRule("joint_hip_l", ScaleAxisMode.CHILD_ROW_0),
        JointTransformRule("joint_hip_r", ScaleAxisMode.CHILD_ROW_0)
    )

    val ALL_SCALED_JOINTS: List<String> = ALL_JOINT_RULES.map { it.jointName }

    fun targetJointScaleX(jointName: String, profile: AnatomicalModelProfile): Float {
        val sh = profile.shoulderWidthScale
        val pel = profile.pelvisWidthScale
        return when (jointName) {
            "joint_spine_upper" -> sh
            "joint_shoulder_l", "joint_shoulder_r", "joint_neck" -> 1.0f / sh
            "joint_pelvis" -> pel
            "joint_spine_lower", "joint_hip_l", "joint_hip_r" -> 1.0f / pel
            else -> 1.0f
        }
    }

    fun modeForJoint(jointName: String): ScaleAxisMode =
        ALL_JOINT_RULES.firstOrNull { it.jointName == jointName }?.mode ?: ScaleAxisMode.PARENT_COLUMN_0

    /** Computes Euclidean length of column 0 (indices 0, 1, 2) of a column-major 4x4 matrix. */
    fun column0Length(matrix: FloatArray): Float {
        require(matrix.size >= 16) { "Expected 4x4 matrix with at least 16 floats" }
        val x = matrix[0]
        val y = matrix[1]
        val z = matrix[2]
        return sqrt(x * x + y * y + z * z)
    }

    /** Computes Euclidean length of row 0 of the 3x3 linear block (indices 0, 4, 8). */
    fun row0Length(matrix: FloatArray): Float {
        require(matrix.size >= 16) { "Expected 4x4 matrix with at least 16 floats" }
        val a = matrix[0]
        val b = matrix[4]
        val c = matrix[8]
        return sqrt(a * a + b * b + c * c)
    }

    /** Idempotently scales column 0 (indices 0, 1, 2) of a column-major 4x4 matrix to [targetScale]. */
    fun applyColumn0ScaleNormalized(matrix: FloatArray, targetScale: Float): FloatArray {
        require(matrix.size >= 16) { "Expected 4x4 matrix with at least 16 floats" }
        val currentLen = column0Length(matrix)
        if (!currentLen.isFinite() || currentLen < 1e-6f || !targetScale.isFinite() || targetScale <= 0f) {
            return matrix
        }
        val factor = targetScale / currentLen
        matrix[0] *= factor
        matrix[1] *= factor
        matrix[2] *= factor
        return matrix
    }

    /** Idempotently scales row 0 of the 3x3 linear block (indices 0, 4, 8) to [targetScale]. */
    fun applyRow0ScaleNormalized(matrix: FloatArray, targetScale: Float): FloatArray {
        require(matrix.size >= 16) { "Expected 4x4 matrix with at least 16 floats" }
        val currentLen = row0Length(matrix)
        if (!currentLen.isFinite() || currentLen < 1e-6f || !targetScale.isFinite() || targetScale <= 0f) {
            return matrix
        }
        val factor = targetScale / currentLen
        matrix[0] *= factor
        matrix[4] *= factor
        matrix[8] *= factor
        return matrix
    }

    /**
     * Applies the exact idempotent zero-shear transform rule for [jointName] and [profile].
     */
    fun applyRuleForJoint(
        matrix: FloatArray,
        jointName: String,
        profile: AnatomicalModelProfile
    ): FloatArray {
        val target = targetJointScaleX(jointName, profile)
        return when (modeForJoint(jointName)) {
            ScaleAxisMode.PARENT_COLUMN_0 -> applyColumn0ScaleNormalized(matrix, target)
            ScaleAxisMode.CHILD_ROW_0 -> applyRow0ScaleNormalized(matrix, target)
        }
    }
}
