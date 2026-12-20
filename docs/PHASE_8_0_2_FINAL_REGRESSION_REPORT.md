# Phase 8.0.2 final regression report

**Automated checkpoint passed. Physical and release acceptance remain open.** Review branch `fix/phase-8-0-2-verification`, HEAD `5c3364d1c9486512f3e5cbde4f3226a402433a4e` plus the local changes in the [checkpoint inventory](PHASE_8_0_2_GIT_CHECKPOINT_PLAN.md). Windows run on 2026-12-20. All test data synthetic. No external AI request, phone action, publication or production code change in Step 3.

## Sequential build

Windows wrapper 9.3.1, JDK 21, compile SDK 36.1. Each task used `.\gradlew.bat :app:<task> --no-daemon`, maximum two workers, parallel Gradle execution disabled and process-only TEMP, TMP and java.io.tmpdir set to `D:\b802`. Incremental verification used existing caches. Wall durations include wrapper startup and shutdown.

| Task | Result | Seconds |
|---|---|---:|
| compileDebugKotlin | Pass, up-to-date | 42.341 |
| testDebugUnitTest | 352 total, 352 passed, 0 failures, 0 errors, 0 skipped | 448.437 |
| lintDebug | 0 errors, 197 warnings | 177.202 |
| assembleDebug | Pass | 204.033 |

Combined command time was 872.014 seconds (14 min 32 s). The SDK XML reader emitted a nonfatal metadata version warning. Local logs, APK inspection and migration probe output are under `%LOCALAPPDATA%\Beast802Final`. JUnit XML and lint reports were read from `app/build`. Local evidence stays outside the proposed commits.

## Verified development APK

- File `app/build/outputs/apk/debug/app-debug.apk`, 161,217,129 bytes (153.75 MiB)
- SHA-256 `8b0ebe00211d90a8bc94ebf1c91b612141bc96b171879b598df32e083e8b6c99`
- Build Tools 36.0.0 aapt2 identified `com.aistudio.beastmode.gkpxqv`, version `2.4.4-beta`, code 21, minimum API 24
- apksigner verify exited 0 with APK Signature Scheme v2, one Android Debug signer, matching Step 1
- Certificate SHA-256 `11c21af52255bb069f0c913d3cd6d04f75d846949dd3e826fde40bbe4fc305bb`
- Archive CRC checks passed. Exactly 129 packaged GLBs matched runtime source bytes. All 153 thumbnail and portrait paths were present. No gpu_handoff path appeared.

The original personal certificate is `85339c70bcb3d3a8782c0b2b6911859a2da0635ab32dfe4b569ced2d5e10f472`. The development build has the same package ID and a different certificate. It cannot update that installation. Do not uninstall the personal app. Use a disposable emulator only after approval.

## Combined evidence

Three new cases in ConsentRestorationTest extend the accepted 349-test baseline. Counts below are selected subsets of the full suite.

| Boundary | Evidence and scope |
|---|---|
| Local OCR and review → measurement sync → external access | InBodyPrivacyTest (9) and Phase631PrivacyBackupTest (4) cover synthetic privacy and backup behavior. Local retention and measurement sync remain separate opt-ins. Sync alone grants no cloud authority. Camera capture and live recognition accuracy remain unverified |
| Coach, summary, wellness and meal requests | ConsentRestorationTest (13 including the new cases) uses a fake transport. Current authority is checked at dispatch. Health inclusion is separate from general coach access. Revocation cannot recall already transmitted content |
| JSON and encrypted restore → new requests | Populated, minimal v1–9 fixtures retained confirmed reps with unknown time. Missing settings or restored grants cannot reauthorize sharing. Encrypted round trip joined local sync, an existing destination workout, a 42 s result on a 60 s target and a remapped paused 19 s timer. The fake coach stayed blocked. Finish credited one set and a 42 s record, then cleared timers |
| Atomicity | A malformed late timer entry rolled back inserted workout data and retained prior grants. The suite also covers cancellation and an incorrect password. Old backups without safe set mapping can lose transient timers. Saved historical measurements remain independent |
| TRAIN → history, records and rewards | ExerciseIntegrityTest (14) covers separation of targets and actuals, unequal sides, reset, repeat callbacks, corrections, duplication, mixed modalities, actual conditioning time, Undo and finish retries. No working reward from empty or warm-up-only sessions. Unknown load allows confirmed reps, excludes load PRs and tonnage |
| PRIME, RAMP-UP, RESET, RECOVER and Guardian | Phase58FPrimeTrainRecoverGuardianTest (8) plus tracking cases cover warm-up exclusion, phase timing, recovery and safety. Source review confirms checked phase timers, entered active recovery time and separate rest handling. Explicit protected rest can satisfy its own objectives |
| Quick Log, commands, notifications and widgets | Phase6WidgetsAndQuickLogRobolectricTest (5), Phase61WorkoutUndoMigrationPrivacyTest (4) and tracking cases exercise logging, action checks, retry IDs, Undo, rest and draft focus. Physical broadcast delivery, launcher refresh, rapid taps, all mission combinations and visible screens remain outside this proof |

See the preserved [privacy](PHASE_8_0_2_STEP_2A_INBODY_PRIVACY.md), [consent](PHASE_8_0_2_STEP_2B_CONSENT_RESTORATION.md) and [tracking](PHASE_8_0_2_STEP_2C_EXERCISE_INTEGRITY.md) reports for the detailed contracts. OS restore uses backup exclusions and an install guard. Cloud restore and device transfer require separate platform tests.

## Database and compatibility

Room remains v9. No entity or migration definitions changed. The only BeastDatabase change registers the install guard. The generated debug schema contains 67 application tables. Existing tests include SQLite 3→4 and simulated older Room openings through the registered chain. A supplemental in-memory SQLite probe reversed the added columns, indexes and tables from generated v9 DDL to construct a minimal v1 fixture. It replayed the source SQL for all eight consecutive upgrades, with synthetic settings, session and set rows. Integrity checks passed at every step. Final table names, column names, types, nullability, primary key positions and 48 explicit index names matched the generated schema. Seven recorded reps survived and actual duration remained null.

This probe uses reconstructed input and reproduces the add-if-missing operations on absent columns. It does not prove every OEM database, schema default, archived variant or partially migrated installation. JSON versions 1–9 are accepted. Version-labelled fixtures exercise shared fields, not every historical export combination. No migration, destructive reset or historical repair was applied.

## Reliability of historical performance

Records created before the Step 2C changes, restored older drafts and imports without clear origin can include copied loads, assumed reps and RIR, interval length used as elapsed time, or repeated side and distance measurements. A previous display fallback could also show a target despite a null stored result. A completed flag establishes recorded confirmation only. Neither that flag, timestamp, app version, matching target and actual, nor a nonzero number proves how the value was obtained. Room v9 has no dependable per-value provenance boundary. Earlier aggregate totals, PRs, rewards and recommendations can inherit uncertainty.

For future BEAST PRIME, first require a finished session, confirmed working set, appropriate modality, units and valid actual fields. Treat this as eligibility only. Keep incomplete rows and plans separate. Require independent user confirmation of ambiguous history before basing capacity or progression on it. Missing duration remains unknown, non-null load and rep zeroes can be placeholders, and assistance or band data must not be converted into unassisted load. Avoid relying on aggregate PRs alone. No historic row was changed. The separate calculator remains [planned and gated](BACKLOG.md).

## Asset integrity

Unchanged `python -B gpu_handoff/verify.py` exited 0, checking 123 jobs and 18 experimental GLBs. An independent binary pass matched all 187/187 SHA-256 entries. Verifier and checksum list matched HEAD. The 123 unique exercise manifest paths and IDs resolved to 123 GLBs. Every specified clip had channels and samplers. All 123 thumbnails and 30 portraits decoded. All binary assets checked matched HEAD, including five character models, one sanctuary and all 18 candidates. Both manifests matched after in-memory LF normalization. No asset regeneration or candidate promotion. Structural checks do not validate motion quality or rendering.

## Lint assessment

All 197 findings have severity Warning. Compared with Step 2C by issue ID, severity, message and file including repetitions, 0 appeared and 0 disappeared.

| Category | Issue | Count | Priority | Review |
|---|---|---:|---:|---|
| Internationalization | HardcodedText | 101 | 5 | Widget text localization and assistive reading review |
| Correctness | UnusedAttribute | 42 | 6 | 30 widget cell sizing and 12 shortcut attributes ignored on earlier APIs. Check fallback layout and labels |
| Correctness | GradleDependency | 27 | 4 | Version suggestions |
| Correctness | NewerVersionAvailable | 12 | 4 | Version suggestions |
| Correctness | AndroidGradlePluginVersion | 2 | 4 | Toolchain suggestions |
| Correctness | DiscouragedApi | 1 | 2 | AppCheckInit.kt dynamic resource lookup |
| Performance | UnusedResources | 6 | 3 | Five chamber strings and the dynamically referenced reCAPTCHA resource |
| Usability / Icons | IconLauncherShape | 5 | 6 | Launcher presentation |
| Productivity | UseKtx | 1 | 6 | Bitmap construction in local InBody processing |

No direct privacy, security, data-loss, accessibility, lifecycle or crash diagnostic appeared. Indirect risks include widget readability and API compatibility, plus resource shrinking of the dynamically resolved App Check configuration. Retain that resource and verify initialization and packaging before any minified release. Dependency notices do not constitute a vulnerability audit. No release-critical defect was established by these warnings. No lint cleanup performed.

## Decision

Implemented locally and automatically verified within the limits above. Step 3 changed ConsentRestorationTest.kt, README.md, DOCUMENTATION.md, CHANGELOG.md, docs/BACKLOG.md and the three Step 3 reports. Previous milestone reports remain intact. No checkpoint was created. Review the [file and commit plan](PHASE_8_0_2_GIT_CHECKPOINT_PLAN.md).

Physical sign-off remains blocked on the [acceptance checklist](PHASE_8_0_2_DEVICE_ACCEPTANCE_CHECKLIST.md), including real camera and launcher behavior, OS transfer, timer recovery across reboot, Guardian interactions, rendering and memory. A running timer anchor cannot establish elapsed time across reboot. The original signer is unavailable for personal updates. Professional safety and technique review remains separate. Warrior Mastercraft and GPU candidates retain experimental status. Historical AI Studio patch provenance is unconfirmed. No BEAST PRIME implementation or Phase 8.1 work is approved.
