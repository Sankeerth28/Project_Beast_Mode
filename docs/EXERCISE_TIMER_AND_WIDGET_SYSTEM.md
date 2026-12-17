# Exercise Timer & Adaptive Widget System (Phase 6.3A)

## Persistent Timestamp-Based Timer Engine (`ExerciseTimerEngine.kt`)
- **Drift-Free Persistence:** Timers are persisted in Room (`exercise_timer_states` table via `ExerciseTimerStateEntity`) using `startedAtEpochMs` and `accumulatedPausedElapsedMs` rather than fragile in-memory counters. Backgrounding, rotating the screen, or navigating across app tabs preserves exact elapsed/remaining time.
- **Dual Modes:** Supports both `COUNTDOWN` (against `targetSec`) and `COUNTUP` (stopwatch).
- **Controls:** Start/Pause/Resume, Reset, live target edits (`-5s`, `+5s`, `+15s`), muteable sound/haptic completion cues, and automatic or 1-tap `L → R` side progression for unilateral timed movements and stretches.
- **Direct Set Commit:** Tapping `"Apply Time & Complete Set"` writes elapsed/held seconds (`durationSec`, or `leftDurationSec` + `rightDurationSec` on unilateral holds) straight into the active `WorkoutSetEntity`, triggers optional post-set rest timer countdown, and pauses the timer atomically.

## PRIME Warm-Up & RESET Cooldown Integration (`PrimeRecoverGuardianComponents.kt`)
- Both `PrimeWarmupPanel` and `ResetCooldownPanel` use `ExerciseTimerEngine.createMovementKey(sessionId, phase, movementId)` to persist step timers per session phase in `exercise_timer_states`.
- Bilateral prep/cooldown movements show `L → R` progress and auto-advance from Left to Right side with optional tone/vibration feedback and `+5s`/`+10s`/Reset buttons.

## Adaptive Train Command Widget & Ongoing Workout Notification
- **`BeastCentralLoggingService.kt`:**
  - `adjustActiveSetWeight` and `adjustActiveSetReps` resolve `ExerciseTrackingTypes.resolveForSet(...)`:
    - Timed holds/stretches/breathing adjust `durationSec` in `5s` steps.
    - Cardio/carries adjust `distanceMeters` (`50m`) or `durationSec` (`30s`).
    - Resistance bands cycle `bandColorOrTension` (`LIGHT` → `MEDIUM` → `HEAVY` → `X_HEAVY` → `XX_HEAVY`).
  - `logCurrentActiveSet` and `repeatPreviousSetInActiveWorkout` preserve duration, distance, band tension, and L/R splits instead of clamping timed sets to `reps >= 1`.
  - `finishActiveWorkoutConfirmed` checks `ExerciseTrackingTypes.hasLoggedEffort(...)` and omits `0 kg` tonnage on non-tonnage sessions.
- **`BeastWidgetSnapshot.kt` & `BeastWidgets.kt`:**
  - Train Command Widget displays tracking-type-aware summaries via `ExerciseTrackingTypes.formatLoggedSet(...)` and `formatTarget(...)`.
  - Control labels dynamically switch to `-5s / +5s` (hiding irrelevant `-R / +R` pills) on isometric/stretch/breathing sets, `-30s / +30s` + `-50m / +50m` on cardio, and `-Band / +Band` on resistance band sets.
- **Ongoing Workout Notification:** Status text uses `BeastWidgetSnapshotLoader.formatSetSummary(...)` so lock-screen and shade notifications match the active movement modality.
