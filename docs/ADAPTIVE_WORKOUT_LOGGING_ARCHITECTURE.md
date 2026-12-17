# Adaptive Workout Logging Architecture (Phase 6.3A)

## Overview
Phase 6.3A eliminates weight/repetition input mismatches across all 123 seeded, catalog, and recovery movements by introducing a first-class `ExerciseTrackingType` taxonomy persisted at both the exercise definition (`ExerciseEntity`) and individual set (`WorkoutSetEntity`) levels in Room schema v9.

## Key Architectural Components

### 1. Authoritative Taxonomy (`app/src/main/java/com/example/core/ExerciseTrackingTypes.kt`)
- **13 Modalities:** `WEIGHTED_STRENGTH`, `INDEPENDENT_WEIGHTS`, `BODYWEIGHT_REPS`, `ISOMETRIC_HOLD`, `UNILATERAL_REPS`, `UNILATERAL_TIMED`, `STATIC_STRETCH`, `DYNAMIC_MOBILITY`, `CARDIO_DURATION_DISTANCE`, `LOADED_CARRY`, `RESISTANCE_BAND`, `BREATHING_RECOVERY`, and `CONDITIONING`.
- **Fallback Resolution:** `ExerciseTrackingTypes.resolveForSet(set, exercise)` checks explicit `set.trackingType`, falls back to `exercise.trackingType`, looks up canonical IDs in the 123-movement manifest (`manifestById`), and finally maps legacy `loadType` strings cleanly so legacy Room v8 records continue working without data loss.
- **Honest Effort, Tonnage & PR Calculations:**
  - `hasLoggedEffort(...)`: Validates set completion based on the active modality (duration seconds for holds/stretches, L/R counts or holds for unilateral exercises, distance/duration for cardio & carries, band reps, breathing cycles, or weight × reps).
  - `computeSetTonnageKg(...)`: Restricts volume tonnage to modalities where `supportsTonnage == true` (`WEIGHTED_STRENGTH`, `INDEPENDENT_WEIGHTS` with 2× per-hand factor, `BODYWEIGHT_REPS` added load, `UNILATERAL_REPS`). Holds, stretches, mobility, breathing, bands, and cardio never report `0 kg tonnage` as misleading strength failures.
  - `computePrCandidate(...)`: Emits modality-aligned PR records (`ESTIMATED_1RM`, `WEIGHT`, `MAX_REPS`, `MAX_HOLD_SEC`, `BEST_DISTANCE_M`, `BEST_CARRY_SCORE`, or `NONE`) stored cleanly in `PersonalRecordEntity` (`metricValue`, `metricUnit`, `repsAtPr`).

### 2. Room Schema v9 Persistence (`BeastEntities.kt`, `BeastDatabase.kt`, `BeastDao.kt`)
- Added `trackingType`, `defaultDurationSec`, and `isUnilateral` to `ExerciseEntity`.
- Added `trackingType`, `durationSec`, `targetDurationSec`, `distanceMeters`, `speedKmh`, `inclinePct`, `resistanceLevel`, `bandColorOrTension`, `side`, `leftReps`, `rightReps`, `leftDurationSec`, `rightDurationSec`, `assistanceKg`, `rounds`, `workSec`, `restSecInterval`, `breathingCycles`, and `tempo` to `WorkoutSetEntity`.
- Non-destructive `MIGRATION_8_9` preserves all user history while upgrading existing tables and backfilling `trackingType` via `LegacyDataReconciler`.

### 3. Adaptive UI & Logging Entry Points
- **Active Workout (`AdaptiveExerciseSetRow` in `ExerciseTimerComponents.kt`):** Dynamically renders modality-specific inputs (e.g., hold seconds with inline timer for `ISOMETRIC_HOLD`, L/R split inputs for `UNILATERAL_REPS`/`UNILATERAL_TIMED`, band tension selector chips for `RESISTANCE_BAND`, speed/incline/distance for `CARDIO_DURATION_DISTANCE`, cycle counter + hold timer for `BREATHING_RECOVERY`).
- **Quick Log (`QuickWorkoutSetPanel` in `QuickLogPanels.kt`):** Adapts input fields to the active focused set via `QuickSetLogSubmission` and routes through `BeastCentralLoggingService.logCurrentActiveSet(...)`.
- **Train Library, Custom Exercise Dialog, History & Exercise Detail (`TrainScreen.kt`, `TrainScreenSections.kt`, `TrainExerciseDetailSheet.kt`):** Displays tracking-type badges, lets users pick tracking modality & default hold duration when creating custom exercises, and shows modality-accurate PRs and session summaries (`HOLD / TIME` vs `TONNAGE`).
