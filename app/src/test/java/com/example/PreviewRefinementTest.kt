package com.example

import com.example.core.ExerciseTimerEngine
import com.example.data.db.ExerciseTimerStateEntity
import com.example.ui.screens.holdDisplay
import com.example.ui.three_d.*
import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test

class PreviewRefinementTest {
    @Test fun actualTimeSurvivesTargetAndPause() {
        val state = ExerciseTimerStateEntity(timerKey = "test", targetSec = 15, isRunning = true, startedAtMs = 1000L)
        for (seconds in listOf(0, 14, 15, 25)) {
            val snap = ExerciseTimerEngine.computeSnapshot(state, 1000L + seconds * 1000)
            val display = holdDisplay(state.targetSec, snap.elapsedSec)
            assertEquals(seconds, display.actual)
            assertEquals(seconds >= 15, display.reached)
            assertEquals(max(0, seconds - 15), display.overtime)
            assertEquals(max(0, 15 - seconds), snap.remainingSec)
        }
        val paused = state.copy(isRunning = false, startedAtMs = null, elapsedBeforePauseMs = 25000L)
        assertEquals(25, ExerciseTimerEngine.computeSnapshot(paused, 90000L).elapsedSec)
        assertFalse(holdDisplay(0, 25).reached)
    }

    @Test fun allViewingAnglesKeepEquipmentInsideFrustum() {
        assertEquals(ExercisePilots.byId.keys, pilotFrames.keys)
        for (frame in pilotFrames.values) {
            for (aspect in listOf(.6, 1.0, 2.2)) for (yaw in 0..345 step 15) for (pitch in listOf(-10, 0, 18, 68)) {
                val state = OrbitCameraState(yaw.toFloat(), pitch.toFloat(), 1.55f)
                val distance = frame.distance(state, aspect)
                val y = Math.toRadians(yaw.toDouble())
                val p = Math.toRadians(pitch.toDouble())
                for (i in 0..7) {
                    val x = frame.halfWidth * if (i and 1 == 0) 1 else -1
                    val h = frame.halfHeight * if (i and 2 == 0) 1 else -1
                    val z = frame.halfDepth * if (i and 4 == 0) 1 else -1
                    val depth = distance - sin(p)*h - cos(p)*(sin(y)*x + cos(y)*z)
                    val half = depth * tan(Math.toRadians(18.0))
                    assertTrue(depth in .05..40.0)
                    assertTrue(abs(x*cos(y) - z*sin(y)) < half * aspect)
                    assertTrue(abs(h*cos(p) - sin(p)*(sin(y)*x + cos(y)*z)) < half)
                }
            }
        }
    }

    @Test fun resetRestoresSideViewAndVariantIsExplicit() {
        val frame = pilotFrames.getValue("bulgarian_split_squat")
        val initial = OrbitCameraState().withPreset(frame.preset)
        assertEquals(initial, initial.withDelta(55f, 20f, 1.4f).withPreset(frame.preset))
        assertEquals(CameraPreset.SIDE, frame.preset)
        assertTrue(ExercisePilots.byId.getValue("bulgarian_split_squat").inspection.contains("Unloaded"))
    }

    @Test fun plankKeepsSideResetAndHasDedicatedObliqueView() {
        val start = OrbitCameraState()
        val preset = CameraPreset.THREE_QUARTER
        val plank = start.previewPreset("forearm_plank", preset)
        assertEquals(start.withPreset(preset), start.previewPreset(null, preset))
        assertTrue(plank.yawDeg > preset.yawDeg)
        val side = pilotFrames.getValue("forearm_plank").preset
        assertEquals(CameraPreset.SIDE, side)
        assertEquals(start.withPreset(side), plank.previewPreset("forearm_plank", side))
    }

    @Test fun barbellBoundsKeepTheSleevesButExcludeExcessPlatform() {
        for (id in listOf("conventional_deadlift", "barbell_back_squat")) {
            val frame = pilotFrames.getValue(id)
            assertTrue(frame.halfWidth in 1.103f..1.15f)
            assertTrue(frame.halfDepth < 0.5f)
        }
    }
}
