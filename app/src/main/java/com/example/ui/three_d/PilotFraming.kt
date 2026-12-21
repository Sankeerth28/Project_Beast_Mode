package com.example.ui.three_d

import kotlin.math.*

/** Full-cycle subject and equipment envelope in metres. Decorative floor edges excluded. Outward-rounded from pilot_bounds.py. */
internal data class PilotFrame(
    val x: Float, val y: Float, val z: Float,
    val halfWidth: Float, val halfHeight: Float, val halfDepth: Float,
    val preset: CameraPreset
) {
    // Fit all eight corners against the four planes. No frame-dependent tracking.
    fun distance(orbit: OrbitCameraState, aspect: Double): Float {
        val yaw = Math.toRadians(orbit.yawDeg.toDouble())
        val pitch = Math.toRadians(orbit.pitchDeg.toDouble())
        val sy = sin(yaw)
        val cy = cos(yaw)
        val sp = sin(pitch)
        val cp = cos(pitch)
        val slope = tan(Math.toRadians(18.0)) * 0.91
        var fit = 0.0
        for (corner in 0..7) {
            val dx = if (corner and 1 == 0) halfWidth else -halfWidth
            val dy = if (corner and 2 == 0) halfHeight else -halfHeight
            val dz = if (corner and 4 == 0) halfDepth else -halfDepth
            val along = dx * sy + dz * cy
            val depth = along * cp + dy * sp
            val horizontal = abs(dx * cy - dz * sy) / aspect.coerceAtLeast(0.1)
            val vertical = abs(dy * cp - along * sp)
            fit = max(fit, depth + max(horizontal, vertical) / slope)
        }
        return (fit * max(1.0, orbit.distance / 2.10)).toFloat()
    }
}

internal val pilotFrames by lazy {
    val side = CameraPreset.SIDE
    val angled = CameraPreset.THREE_QUARTER
    mapOf(
        "forearm_plank" to PilotFrame(0f, .222f, .109f, .321f, .226f, .985f, side),
        "push_up" to PilotFrame(0f, .346f, .130f, .411f, .348f, 1.101f, side),
        "conventional_deadlift" to PilotFrame(0f, .917f, .119f, 1.110f, .922f, .427f, angled),
        "barbell_back_squat" to PilotFrame(0f, .928f, -.008f, 1.110f, .934f, .305f, angled),
        "incline_db_press" to PilotFrame(0f, .790f, .129f, .632f, .792f, .713f, angled),
        "lat_pulldown" to PilotFrame(0f, 1.155f, -.102f, .596f, 1.157f, .705f, angled),
        "bulgarian_split_squat" to PilotFrame(.001f, .863f, -.548f, .321f, .865f, 1.144f, side),
        "rowing_ergometer_intervals" to PilotFrame(0f, .675f, .015f, .333f, .674f, 1.156f, side)
    )
}

// More lateral than the standing preset so the mat's depth does not dominate the hold.
internal fun OrbitCameraState.previewPreset(id: String?, preset: CameraPreset): OrbitCameraState =
    if (id == "forearm_plank" && preset == CameraPreset.THREE_QUARTER) {
        withPreset(preset).copy(yawDeg = 54f, pitchDeg = 12f, distance = 2.10f)
    } else withPreset(preset)
