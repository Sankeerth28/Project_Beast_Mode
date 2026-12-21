package com.example

import com.example.core.ExerciseTrackingTypes
import com.example.ui.three_d.*
import java.io.File
import org.junit.Assert.*
import org.junit.Test

class GpuPilotTest {
    private val ids = listOf(
        "forearm_plank",
        "barbell_back_squat",
        "conventional_deadlift",
        "incline_db_press",
        "lat_pulldown",
        "push_up",
        "bulgarian_split_squat",
        "rowing_ergometer_intervals",
    ) // ids

    @Test fun onlyExplicitDevSelectionCanLoadVerifiedCopies() {
        assertEquals(ids.toSet(), ExercisePilots.byId.keys)
        assertNull(ExercisePilots.select("dev", "unknown", true, false))
        for (id in ids) {
            val original = requireNotNull(Exercise3DAssetManifest.specFor(id))
            val pilot = requireNotNull(ExercisePilots.select("dev", id, true, false))
            val path = pilot.model(original).assetPath
            val folder = if (id == "conventional_deadlift" || id == "barbell_back_squat") "exercise_pilot/refined" else "exercise_pilot"
            assertEquals("$folder/$id.glb", path)
            val bytes = File("src/dev/assets/$path").readBytes()
            pilot.verify(bytes)
            assertTrue(runCatching { pilot.verify(bytes.apply { this[0] = 0 }) }.isFailure)
            assertFalse(File("src/main/assets/$path").exists())
            assertTrue(File("src/main/assets/${original.assetPath}").exists())
            assertNotNull(ExerciseTrackingTypes.manifestById[id])
            for (variant in listOf("debug", "release")) {
                assertNull(ExercisePilots.select(variant, id, true, false))
            }
            assertNull(ExercisePilots.select("dev", id, false, false))
            assertNull(ExercisePilots.select("dev", id, true, true))
        }
    }

    @Test fun pauseSeekAndStopStayWithinClip() {
        val clock = PreviewClock()
        var stopped = false
        clock.onEnd = { stopped = true }
        clock.seek(2f)
        assertEquals(3f, clock.advance(0f, 0f, 3f), 0f)
        assertEquals(3f, clock.advance(3f, 0f, 3f), 0f)
        assertEquals(0.5f, clock.advance(3f, 0.5f, 3f), 0f)
        assertFalse(stopped)
        clock.loop = false
        assertEquals(3f, clock.advance(2f, 2f, 3f), 0f)
        assertTrue(stopped)
        clock.seek(-1f)
        assertEquals(0f, clock.advance(3f, 0f, 3f), 0f)
    }

    @Test fun squatFailureRestoresExactOriginalClip() {
        val id = "barbell_back_squat"
        val original = requireNotNull(Exercise3DAssetManifest.specFor(id))
        val preview = ExercisePilots.byId.getValue(id).model(original)
        assertEquals(listOf(id), preview.animationClips)
        assertEquals(3.166667f, preview.defaultDurationSec, 0.001f)
        val restored = ExercisePilots.select("dev", id, true, true)?.model(original) ?: original
        assertEquals("models/barbell_back_squat.glb", restored.assetPath)
        assertEquals(3.2f, restored.defaultDurationSec, 0.001f)
    }

    @Test fun playbackNeverDeterminesPlankDuration() {
        val id = "forearm_plank"
        val tracking = ExerciseTrackingTypes.manifestById.getValue(id)
        assertEquals("ISOMETRIC_HOLD", tracking.trackingType.name)
        val duration = ExercisePilots.byId.getValue(id).seconds
        assertEquals(4f, duration, 0f)
        val clock = PreviewClock()
        assertEquals(0f, clock.advance(0f, 60f, duration), 0f)
        clock.loop = false
        assertEquals(4f, clock.advance(3f, 2f, duration), 0f)
        clock.seek(0.25f)
        assertEquals(1f, clock.advance(4f, 0f, duration), 0f)
        val planned = com.example.data.db.WorkoutSetEntity(
            sessionId = 1L, exerciseId = id, exerciseName = "Plank", primaryMuscle = "Core",
            loadType = "BODYWEIGHT", exerciseOrder = 1, setNumber = 1, targetDurationSec = 60
        )
        assertEquals(0, ExerciseTrackingTypes.effectiveDurationSec(planned))
        val performed = planned.copy(durationSec = 60, isCompleted = true)
        clock.seek(0f)
        clock.advance(1f, 0f, duration)
        assertEquals(60, ExerciseTrackingTypes.effectiveDurationSec(performed))
        assertEquals(tracking, ExerciseTrackingTypes.manifestById[id])
    }
}
