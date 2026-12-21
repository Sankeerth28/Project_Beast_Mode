package com.example.ui.three_d

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import java.security.MessageDigest

internal data class Pilot(
    val id: String, val digest: String, val bytes: Int, val seconds: Float,
    val triangles: Int, val nodes: Int, val textures: Int, val channels: Int
) {
    fun verify(data: ByteArray) {
        require(data.size == bytes)
        val hash = MessageDigest.getInstance("SHA-256").digest(data)
        require(hash.joinToString("") { "%02x".format(it) } == digest)
    }

    fun model(base: Exercise3DAssetSpec): Exercise3DAssetSpec {
        require(base.exerciseId == id)
        return base.copy(
            assetPath = "exercise_pilot/$id.glb", source = "GPU mobile LOD",
            license = "Project and CC0 inputs", attribution = "See exercise_pilot/CREDITS.txt",
            redistributionTerms = "Internal review only", modificationTerms = "See handoff licences",
            fileSizeBytes = bytes, triangleCount = triangles, nodeCount = nodes,
            skinnedJointCount = 53, textureCount = textures, animationClips = listOf(id),
            animationChannelCount = channels, defaultDurationSec = seconds,
            primaryMuscleMaterials = emptySet(), secondaryMuscleMaterials = emptySet(),
            sharedAnimationFrom = null, visualPreviewReviewed = false,
            deviceRenderedVerified = false, techniqueValidated = false
        )
    }
}

internal object ExercisePilots {
    val byId = listOf(
        Pilot("forearm_plank", "b7358da4273eb127489e6602ab70a15c4b860c74a825cbc5a2dfa94991d74914", 2015760, 4.000000f, 21783, 63, 6, 159),
        Pilot("barbell_back_squat", "c5de8ca50c2cb880caa011e576bcaf449d56d2d3cf336be5688a40fbf94eed78", 2564304, 3.166667f, 33611, 64, 6, 160),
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
