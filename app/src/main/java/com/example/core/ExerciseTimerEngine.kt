package com.example.core

import com.example.data.db.ExerciseTimerStateEntity
import kotlin.math.max
import kotlin.math.min

/**
 * Phase 6.3B — Pure Timestamp-Based Exercise Timer Engine.
 *
 * Distinct from post-set rest timers (`WorkoutSessionEntity.restTimerEndAtMs`).
 * Calculates live elapsed/remaining seconds from `startedAtMs + elapsedBeforePauseMs`,
 * so timers remain accurate across backgrounding, screen navigation, and process death.
 * Supports:
 * - Countdown & Count-up (stopwatch) modes
 * - Unilateral Left -> Right automatic side transition
 * - Exact actual duration recording & pause/resume
 */
object ExerciseTimerEngine {

    data class TimerSnapshot(
        val elapsedSec: Int,
        val remainingSec: Int?,
        val progressFraction: Float,
        val isCompleted: Boolean,
        val activeSide: BodySide,
        val leftElapsedSec: Int,
        val rightElapsedSec: Int,
        val shouldSwitchToRight: Boolean
    )

    fun createKey(sessionId: Long, setId: Long): String = "set_${sessionId}_$setId"

    fun createMovementKey(sessionId: Long, phase: String, movementId: String): String =
        "phase_${sessionId}_${phase.uppercase()}_$movementId"

    fun computeSnapshot(
        state: ExerciseTimerStateEntity,
        nowMs: Long = System.currentTimeMillis()
    ): TimerSnapshot {
        val activeDeltaMs = if (state.isRunning && state.startedAtMs != null) {
            max(0L, nowMs - state.startedAtMs)
        } else {
            0L
        }
        val totalElapsedMs = max(0L, state.elapsedBeforePauseMs + activeDeltaMs)
        val totalElapsedSec = (totalElapsedMs / 1000L).toInt()
        val mode = if (state.mode.equals(ExerciseTimerMode.COUNTUP.key, ignoreCase = true)) {
            ExerciseTimerMode.COUNTUP
        } else {
            ExerciseTimerMode.COUNTDOWN
        }
        val target = state.targetSec.coerceAtLeast(0)
        val currentSide = BodySide.fromKey(state.currentSide)

        // When unilateral (LEFT -> RIGHT), each side gets targetSec if countdown, or manual split
        val isSideSplit = currentSide == BodySide.LEFT || currentSide == BodySide.RIGHT
        val perSideTarget = if (target > 0) target else 30

        return if (mode == ExerciseTimerMode.COUNTDOWN) {
            val clampedElapsed = if (target > 0) min(totalElapsedSec, target) else totalElapsedSec
            val remaining = if (target > 0) max(0, target - totalElapsedSec) else 0
            val progress = if (target > 0) (clampedElapsed.toFloat() / target.toFloat()).coerceIn(0f, 1f) else 0f
            val finishedCurrentPhase = target > 0 && totalElapsedSec >= target
            val autoSwitchRight = isSideSplit &&
                currentSide == BodySide.LEFT &&
                state.autoSwitchSide &&
                totalElapsedSec >= perSideTarget

            TimerSnapshot(
                elapsedSec = clampedElapsed,
                remainingSec = remaining,
                progressFraction = progress,
                isCompleted = finishedCurrentPhase && !autoSwitchRight,
                activeSide = currentSide,
                leftElapsedSec = if (currentSide == BodySide.LEFT) clampedElapsed else state.leftElapsedSec,
                rightElapsedSec = if (currentSide == BodySide.RIGHT) clampedElapsed else state.rightElapsedSec,
                shouldSwitchToRight = autoSwitchRight
            )
        } else {
            val progress = if (target > 0) {
                (totalElapsedSec.toFloat() / target.toFloat()).coerceIn(0f, 1f)
            } else {
                ((totalElapsedSec % 60).toFloat() / 60f)
            }
            TimerSnapshot(
                elapsedSec = totalElapsedSec,
                remainingSec = null,
                progressFraction = progress,
                isCompleted = false,
                activeSide = currentSide,
                leftElapsedSec = if (currentSide == BodySide.LEFT) totalElapsedSec else state.leftElapsedSec,
                rightElapsedSec = if (currentSide == BodySide.RIGHT) totalElapsedSec else state.rightElapsedSec,
                shouldSwitchToRight = false
            )
        }
    }

    fun startOrResume(
        state: ExerciseTimerStateEntity,
        nowMs: Long = System.currentTimeMillis()
    ): ExerciseTimerStateEntity {
        if (state.isRunning && state.startedAtMs != null) return state
        return state.copy(
            isRunning = true,
            startedAtMs = nowMs,
            updatedAt = nowMs
        )
    }

    fun pause(
        state: ExerciseTimerStateEntity,
        nowMs: Long = System.currentTimeMillis()
    ): ExerciseTimerStateEntity {
        if (!state.isRunning) return state
        val addedMs = state.startedAtMs?.let { max(0L, nowMs - it) } ?: 0L
        return state.copy(
            isRunning = false,
            elapsedBeforePauseMs = state.elapsedBeforePauseMs + addedMs,
            startedAtMs = null,
            updatedAt = nowMs
        )
    }

    fun reset(
        state: ExerciseTimerStateEntity,
        nowMs: Long = System.currentTimeMillis()
    ): ExerciseTimerStateEntity {
        val resetSide = if (BodySide.fromKey(state.currentSide) == BodySide.RIGHT) {
            BodySide.LEFT.key
        } else {
            state.currentSide
        }
        return state.copy(
            isRunning = false,
            elapsedBeforePauseMs = 0L,
            startedAtMs = null,
            currentSide = resetSide,
            leftElapsedSec = 0,
            rightElapsedSec = 0,
            updatedAt = nowMs
        )
    }

    /**
     * Transitions a running or completed LEFT-side timer into RIGHT-side countdown/countup
     * while preserving the exact recorded Left duration.
     */
    fun switchLeftToRight(
        state: ExerciseTimerStateEntity,
        continueRunning: Boolean = true,
        nowMs: Long = System.currentTimeMillis()
    ): ExerciseTimerStateEntity {
        val snap = computeSnapshot(state, nowMs)
        val recordedLeft = max(state.leftElapsedSec, snap.elapsedSec)
        return state.copy(
            currentSide = BodySide.RIGHT.key,
            leftElapsedSec = recordedLeft,
            elapsedBeforePauseMs = 0L,
            startedAtMs = if (continueRunning) nowMs else null,
            isRunning = continueRunning,
            updatedAt = nowMs
        )
    }
}
