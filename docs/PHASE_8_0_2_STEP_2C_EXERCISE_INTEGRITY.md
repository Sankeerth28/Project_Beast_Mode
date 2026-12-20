# Phase 8.0.2 Step 2C â€” Exercise performance integrity

Branch `fix/phase-8-0-2-verification` Â· v2.4.4-beta (21) Â· Room v9

## Findings and corrections

- Template generation, Add Exercise and ramp-up creation put target reps, previous or prescribed loads and assumed RIR into actual fields. New rows start empty. Ramp-up load remains a labelled plan in notes. Add Set and Duplicate use one allow-list. Replacing an exercise leaves completed rows under their original identity and clears pending measurements and timers.
- Logged summaries used target seconds or hard-coded durations for missing results. Conditioning copied planned work into actual time and assumed a round. The editor now separates work/rest plans, completed rounds and actual work. Manual seconds can be entered directly.
- Quick Log supplied missing reps and resistance. Decrementing an empty field could add performance. Cardio entry and restore could assume 20 minutes. Defaults were removed and the central logger checks the exercise contract. A previous-lift suggestion now opens review. The strength command requires an explicit rep count and load with units and rejects incompatible modalities.
- Direct edits, timer confirmation and rest updates could race against a completed or replaced set. Repository confirmation re-reads the active draft and set inside a Room transaction. It verifies the timer identity and elapsed bounds, consumes the timer and changes rest once. The central logger retains Guardian checks, validates actual effort and records its event atomically. Quick Log binds the displayed set ID. Notification and widget Log Set broadcasts share a receiver and carry a per-action retry ID.
- PRIME and RESET summed prescriptions. Their timers no longer check movements automatically. Completion requires a checked movement and stopped phase timers. Only measured time for checked movements contributes. Untimed checkmarks supply no seconds. Active recovery requires entered seconds and does not assume every planned movement was performed. Explicit complete rest stays separate.
- Empty and warm-up-only workouts could reach finish rewards. Finish now requires valid confirmed working effort. Duplicate finish returns the completed session. Undo on a draft revokes completion and PR status and clears rest. Values remain editable and require confirmation again. Universal Undo checks the event target.
- Restored sets and sessions with missing completion flags default to unconfirmed. Backups now include original set IDs for timer remapping. Restore pauses timers, drops start anchors, preserves accumulated intervals and avoids overwriting existing timers. Legacy timers without a reliable set mapping are omitted. Historical rows already on the device were not rewritten.

## Field contract and future calculator readiness

Use `WorkoutSetEntity` joined by session and exercise ID. Resolve the stored tracking type first, then exercise metadata. Treat `isCompleted` as confirmation and `hasLoggedEffort` as a separate measurement check. Use finished sessions for longitudinal comparisons. Exclude warm-ups from working statistics. A draft can contain actual entries without confirmation. The timestamp alone does not prove completion.

| Planning or context | Actual performance |
|---|---|
| targetRepMin, targetRepMax | reps or leftReps and rightReps |
| targetDurationSec, timer targetSec | durationSec and measured leftDurationSec and rightDurationSec |
| targetDistanceMeters | distanceMeters, speedKmh, paceSecPerKm, inclinePct when entered |
| workSec, restSecInterval | completed rounds and active durationSec, excluding rest |
| loadType, planned ramp-up note | weightKg, assistanceKg, bandColorOrTension, resistanceLevel, rir when supplied |
| session restTimerEndAtMs, session start and pause data | rest and session clock time never supply exercise seconds |

Nullable fields retain unknown separately from zero in storage. Non-null v9 reps and weight use zero as an empty draft value. No dedicated target weight, per-measurement provenance or unknown state exists for those columns. Lifecycle seconds and cardio minutes are also non-null. Zero can mean no measured time. Existing prefilled drafts, historical inferred values and aggregate records cannot be reliably distinguished or repaired automatically. No retroactive recalculation. Future calculator work should gate history by confirmation, modality, load convention and completeness. No calculator was implemented.

## Exercise matrix

| Type | Evidence required and downstream behavior |
|---|---|
| Loaded strength | Confirmed positive reps count. Tonnage and estimated 1RM require positive load |
| Independent dumbbells | Confirmed reps count even when load is unknown. Per-hand kg count twice in bilateral volume only when supplied |
| Bodyweight and assisted | Positive reps. No body-mass estimate or assisted rep PR |
| Unilateral reps | Required side counts. Sum recorded sides once for volume |
| Isometric | Positive seconds. Actual hold PR |
| Unilateral timed | Both durations unless explicitly single-sided. Best side for hold PR |
| Static stretch | Actual time or required sides. No tonnage |
| Dynamic mobility | Reps or time. No tonnage |
| Cardio | Distance or time. Distance records require measured distance |
| Carry | Distance or time. Score requires actual load and distance, never kg times seconds |
| Band | Reps or recorded time. No invented kg or cross-tension PR |
| Conditioning | Actual active seconds. Work, rest and rounds alone cannot qualify |
| Breathing | Cycles or seconds. No strength PR |

## Timer evidence

| Scenario | Automated coverage or review |
|---|---|
| 60-second countdown | 12 seconds plus 30 after pause. Confirmation stores 42 and leaves target 60. Manual correction to 41 |
| Count-up and side switch | 17 left and 23 right. Repeated switch ignored. Missing side rejected |
| Delayed cue, pause, cancellation | 65 measured seconds at a 60-second cue. No automatic set completion. Reset invalidates stale confirmation |
| Duplicate callback and rest | Repeated confirmation rejected. Existing rest deadline unchanged |
| Draft recovery | Room reload of paused state. Backup into occupied IDs. No resumed clock on restore |
| Rotation, background, process recreation | Code review only. Persisted elapsed-realtime anchor survives same-boot UI recreation. Physical testing pending |

The monotonic clock includes sleep. A running timer measures elapsed time until paused, including time away from the screen. Review active seconds before confirmation. A countdown cue cannot establish activity. Legacy wall-clock starts do not translate to elapsed realtime. Reboot changes the clock origin and v9 stores no boot identifier. Reset or manually correct interrupted timers after reboot.

## Downstream review

Train preview, repository finish and session total updates filter working effort. PR selection groups by exercise and modality. Recovery, muscle history, previous-set display and suggestions use valid completed entries. Automation and progress summaries consume completed session totals. Ascension daily missions, achievements and RPG attributes consume session completion or derived events. Existing protected rest, Guardian, habit and recovery routes remain independent. A PRIME quest can legitimately recognize phase completion. No new working volume follows from that. Existing imported aggregate totals, PR and XP records retain their historical meaning. The audit traced these consumers in source and did not simulate every quest or achievement.

## Verification

Windows wrapper runs used JDK 21, no daemon, two workers, parallel execution disabled and the Step 1 temporary directory `D:\b802`. Results below are from the final runs, with JUnit XML counts including failures and errors. Source baseline was `5c3364d` plus accepted local changes.

| Check | Total | Passed | Failed | Skipped | Gradle time |
|---|---:|---:|---:|---:|---|
| Targeted unit tests | 52 | 52 | 0 | 0 | 2m 23s |
| Complete debug unit tests | 349 | 349 | 0 | 0 | 2m 17s |

`:app:lintDebug` succeeded in 6m 18s with 0 errors and 197 warnings. Compared as a multiset of severity, issue ID, message and file against Step 2B, there were 0 additions and 0 removals. The full suite includes the prior InBody and consent tests.

Initial targeted run passed 43/43. The first full run passed 347/348. The existing AscensionPhase3UnitTest weekly primary-muscle count exposed an overly strict positive-load requirement for confirmed dumbbell reps. The corrected contract permits rep counts while withholding tonnage, load records and load progression where load is missing. The original test was unchanged. A new regression covers this distinction.

The 14 new ExerciseIntegrityTest cases cover generated targets and warm-up-only finish, paused/resumed countdown and manual correction, expiration and reset, independent sides, duplication, intervals, incomplete carry scores, confirmed reps without load, modality and warm-up exclusions, shared widget/notification logging with Undo and reward retries, Instant Command parsing and set binding, checked phase timing, timer ID remapping, and missing/zero/actual backup round trips. Tests use synthetic inputs, in-memory Room, Robolectric and production repository, parser and logging methods. The widget and notification case exercises the shared logging endpoint. It does not simulate launcher or OS broadcast delivery. The backup tests use JSON. Encrypted restoration shares the JSON import path.

Targeted filters included ExerciseIntegrityTest, Phase631WorkoutDurationTest, Phase6WidgetsAndQuickLogRobolectricTest, Phase61WorkoutUndoMigrationPrivacyTest, Phase58FPrimeTrainRecoverGuardianTest, Phase61PersonaEndToEndLoggingTest, Phase6AiNutritionEngineTest and AscensionPhase3UnitTest. Both test runs used `:app:testDebugUnitTest`. Local evidence is under `%LOCALAPPDATA%\Beast802Tracking` in target2.log, full2.log, lint.log, targeted-final-xml, full-final-xml and the before/final lint XML files.

## Files changed in Step 2C

Relative to `app/src/main/java/com/example/` unless shown otherwise.

- core â€” AscensionEngine.kt, BeastCommandRouter.kt, BeastGuardianSafetyEngine.kt, BeastSmartSuggestionsEngine.kt, ExerciseTimerEngine.kt, ExerciseTrackingTypes.kt, PrimeWarmupEngine.kt, ResetCooldownAndRecoveryEngine.kt
- data â€” BeastRepository.kt, backup/BackupExportManager.kt, logging/BeastCentralLoggingService.kt
- ui â€” BeastViewModel.kt
- ui/screens â€” ActiveWorkoutScreen.kt, ExerciseTimerComponents.kt, GuardianSafetyDialogAndRecovery.kt, LifestyleScreens.kt, PrimeRecoverGuardianComponents.kt, QuickLogPanels.kt, QuickLogScreen.kt, TrainPresenters.kt
- widgets â€” BeastWidgetSnapshot.kt, BeastWidgets.kt
- notifications â€” BeastNotificationHelper.kt
- `app/src/test/java/com/example/ExerciseIntegrityTest.kt`
- `docs/PHASE_8_0_2_STEP_2C_EXERCISE_INTEGRITY.md`

Earlier workstation, privacy and consent changes remain in the working tree. No migration, version, dependency, signing, GPU or device changes.

## Physical verification still required

Use synthetic drafts on a separately approved test device. Rotate during running and paused timers, lock and background across the target, kill and recreate the process, reboot, and verify independent sides and actual seconds before confirmation. Check input focus, exact corrections, accessibility and small-screen layouts. Exercise rapid taps, stale notifications, launcher refresh, Quick Log focus, Undo and rest cancellation. Confirm history, PRs, charts, rewards and restored drafts on-device. No phone installation or physical sign-off.
