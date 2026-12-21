package com.example.ui.three_d

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import java.security.MessageDigest

internal data class Pilot(
    val id: String, val digest: String, val bytes: Int, val seconds: Float,
    val triangles: Int, val nodes: Int, val textures: Int, val channels: Int
) {
    val inspection: String get() = when (id) {
        "forearm_plank" -> "Check elbows, hands and toes against the mat. Clip length is not hold time."
        "barbell_back_squat" -> "Rep only. No rack or setup shown. Grip and bar support unverified."
        "conventional_deadlift" -> "Bar intersects legs and clothing. Do not copy the bar path."
        "incline_db_press" -> "Check both grips, head and backrest contact."
        "lat_pulldown" -> "Check thigh pads, feet, cable and stack travel."
        "push_up" -> "Check palms, toes, trunk and neck."
        "bulgarian_split_squat" -> "Unloaded bodyweight variation. Check rear foot support and lead sole."
        "rowing_ergometer_intervals" -> "Check footplates, seat travel and handle cable."
        else -> "Check contact and motion."
    }

    fun verify(data: ByteArray) {
        require(data.size == bytes)
        val hash = MessageDigest.getInstance("SHA-256").digest(data)
        require(hash.joinToString("") { "%02x".format(it) } == digest)
    }

    fun model(base: Exercise3DAssetSpec): Exercise3DAssetSpec {
        require(base.exerciseId == id)
        return base.copy(
            assetTier = Exercise3DAssetTier.ARTIST_SCULPTED_RIGGED,
            assetPath = if (id == "conventional_deadlift" || id == "barbell_back_squat") "exercise_pilot/refined/$id.glb"
                else "exercise_pilot/$id.glb", source = "GPU mobile LOD",
            license = "Project and CC0 inputs", attribution = "See exercise_pilot/CREDITS.txt",
            redistributionTerms = "Internal review only", modificationTerms = "See handoff licences",
            fileSizeBytes = bytes, triangleCount = triangles, nodeCount = nodes,
            skinnedJointCount = 53, textureCount = textures, animationClips = listOf(id),
            animationChannelCount = channels, defaultDurationSec = seconds,
            primaryMuscleMaterials = emptySet(), secondaryMuscleMaterials = emptySet(),
            defaultCameraPreset = pilotFrames.getValue(id).preset, cameraTargetY = 0f,
            sharedAnimationFrom = null, visualPreviewReviewed = false,
            deviceRenderedVerified = false, techniqueValidated = false
        )
    }
}

internal object ExercisePilots {
    val byId = listOf(
        Pilot("forearm_plank", "b7358da4273eb127489e6602ab70a15c4b860c74a825cbc5a2dfa94991d74914", 2015760, 4.000000f, 21783, 63, 6, 159),
        Pilot("barbell_back_squat", "bb85de3e3d64acedb672a6b17edafde416d6fc64f074bb7bca78075aa70715b7", 2564304, 3.166667f, 33611, 64, 6, 160),
        Pilot("bulgarian_split_squat", "0acafe1cf4b97d6b68c4cd7efeca19fac0fad5720d742920d31b49e69c438d66", 2087468, 3.000000f, 22887, 70, 6, 159),
        Pilot("conventional_deadlift", "2e0b6c596d695e40dbaea382ddaf4ba3f2da6bff21aa31e2ce87fbf58f435042", 2564148, 3.000000f, 33611, 64, 6, 160),
        Pilot("incline_db_press", "7b46ba416d189e4b4f9c660dfa7ca6721c22e65a565e5cb5b62c4af3f6ae39bd", 2640244, 3.000000f, 37167, 84, 6, 173),
        Pilot("lat_pulldown", "da9d0f25290751f1b66f922a1a933158f19f55111926ecc95c681b3e8d70a371", 2427880, 3.000000f, 29687, 92, 6, 167),
        Pilot("push_up", "cdbe14298eb32cb4bc04d5b28153712a570f688b6c93f13c148b04f8156e5f01", 2034496, 3.000000f, 21927, 65, 6, 159),
        Pilot("rowing_ergometer_intervals", "226e433613f200eb048c852e5d2ad50e60fdab6e9cd3bc0583f9d227f82f8003", 2226600, 3.000000f, 25947, 73, 6, 164),
    ).associateBy { it.id }

    fun select(build: String, id: String, requested: Boolean, failed: Boolean): Pilot? =
        if (build == "dev" && requested && !failed) byId[id] else null
}

// Main thread only. No workout clock, set or persistence references.
class PreviewClock {
    var loop by mutableStateOf(true)
    var position = 0f
        private set
    private var seekTo: Float? = null
    var onEnd: () -> Unit = {}

    fun seek(fraction: Float) {
        position = fraction.coerceIn(0f, 1f)
        seekTo = position
    }

    fun advance(current: Float, delta: Float, duration: Float): Float {
        val requested = seekTo
        seekTo = null
        val next = requested?.times(duration) ?: (current + delta)
        val time = when {
            requested != null || delta == 0f -> next
            loop -> next % duration
            next >= duration -> duration.also { onEnd() }
            else -> next
        }
        position = time / duration
        return time
    }
}
