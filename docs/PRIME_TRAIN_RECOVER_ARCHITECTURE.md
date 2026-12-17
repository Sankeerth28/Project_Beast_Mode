# PRIME, TRAIN, RECOVER & Beast Guardian Architecture

**Release Checkpoint:** `v2.3.0-beta` (`versionCode = 14`)  
**Room Database Schema:** v7 (`59` tables; `MIGRATION_6_7`)  
**Backup Export Schema:** v7 (backward-compatible with v5/v6 backups)

## 1. Unified Six-Stage Training Lifecycle

Project Beast Mode structures every training day around a continuous, non-destructive lifecycle:

```
READINESS  →  PRIME  →  RAMP-UP  →  TRAIN  →  RESET  →  RECOVER
```

1. **READINESS (`BeastGuardianSafetyEngine`)**: Offline, deterministic pre-workout check-in separating *Self-Reported Inputs*, *Calculated Metrics*, and *Missing Data* (never assuming rested status when sleep/soreness data is absent).
2. **PRIME (`PrimeWarmupEngine`)**: Gender-neutral, equipment-aware, restriction-filtered dynamic warm-up tailored to the session's target muscle groups and available minutes.
3. **RAMP-UP (`PrimeWarmupEngine.buildRampUpSets`)**: Exercise-specific progressive warm-up sets inserted directly into the active session with `isWarmup = true` (strictly isolated from working volume, e1RM, PRs, and XP).
4. **TRAIN (`ActiveWorkoutScreen`)**: Full strength logging with live phase-bar switching (`READINESS / PRIME / MAIN / RESET`) that preserves active draft sets and timers, plus inline Guardian Safety Centre and 3D demos.
5. **RESET (`CooldownAndMobilityEngine`)**: Post-workout down-regulation and flexibility derived strictly from **actually completed** working sets—automatically suppressed whenever Beast Guardian reports an active emergency/medical/acute-pain state.
6. **RECOVER (`RecoveryScreen`)**: Active Recovery vs. Complete Rest Day guidance, breathing down-regulation, mobility library, and **Heuristic Muscle Recovery** estimates (explicitly labeled as non-biological approximations).

## 2. Persistence & Schema v7

Three new Room tables were added cleanly via `BeastDatabase.MIGRATION_6_7` (`56 → 59` tables):

- `workout_readiness_checkins`: Stores date, sleep hours + data source (`IMPORTED` / `SELF_REPORTED` / `MISSING`), energy/soreness/fatigue ratings, red flags CSV, affected regions CSV, and Guardian decision state.
- `body_discomfort_reports`: Stores 15-region Front/Back body-map entries (`SORENESS`, `PAIN`, `CLINICIAN_RESTRICTION`), side, severity `1..5`, onset, swelling flag, active status, and optional user notes (never exposed to widgets).
- `workout_lifecycle_logs`: Stores PRIME warm-up, RESET cooldown, and ACTIVE_RECOVERY completion records, duration, completed items CSV, and safety-stop flags (`streakProtected = true`).

## 3. Train Command Widget & Non-Destructive 3D Deep Link

- `widget_workout.xml` + `BeastWidgets.kt` + `BeastWidgetSnapshot.kt`:
  - Displays current lifecycle phase badge (`PRIME` / `TRAIN` / `RESET`), lightweight `56dp×36dp` static PNG exercise thumbnail (never embeds WebView or 3D GLB in RemoteViews), **3D Demo** launcher (`EXTRA_3D_DEMO_EXERCISE_ID` with `FLAG_ACTIVITY_SINGLE_TOP`), and **Safe Stop** broadcast (`ACTION_WORKOUT_SAFETY_STOP`, whitelisted in `ALLOWED_ACTIONS`).
  - `MainActivity` renders `FullscreenExercise3DDialog` as a non-destructive overlay over the current screen without altering navigation state or resetting active workout timers/draft sets.
  - All widget text passes through `BeastGuardianSafetyEngine.sanitizeForWidgetOrNotification` so private pain regions, severity, notes, or reproductive health details never appear on the home screen.
