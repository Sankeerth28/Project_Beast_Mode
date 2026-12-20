# CHANGELOG — PROJECT BEAST MODE

All notable changes across phases are documented below with verified build/test metrics.

## Unreleased · Phase 8.0.2 stabilization

Version remains 2.4.4-beta (21), Room v9. Restored Windows wrapper, normalized handoff line endings, restricted InBody processing to local paths, enforced fresh sharing consent after restore and separated planned from confirmed exercise performance. Step 3 adds integration coverage for consent, workout history, timers and rollback. See the [current report](docs/PHASE_8_0_2_FINAL_REGRESSION_REPORT.md). Device acceptance and checkpoint approval remain open.

## v2.4.4-beta (21) — Phase 6.3.1

- Keep InBody OCR and manual review on device and discard external processing grants during backup import.
- Keep exercise targets separate from measured or entered duration when recording completion.
- Keep Room schema v9 and the existing production assets.

## [Ascension 4.0 — Phase 7.1B: Professional Blender 4.2 + CC0 Character Art Pipeline & Level 3 Warrior Vertical Slice (`v2.4.2-beta`)] (2026-12-15)
### Rebuilt & Upgraded
- **Replaced Procedural Character Pipeline with Headless Blender 4.2.9 LTS + CC0 1.0 Asset Pipeline (`build_warrior_blender.py`, `render_warrior_cycles_previews.py`, `blender_warrior_pipeline.py`, `warrior_rank3_source.blend`, `warrior_rank3_vertical_slice.glb`)**:
  - Built **one** studio-grade **Level 3 Warrior** vertical slice on MakeHuman/MPFB2 CC0 `hm08` anatomical human topology (`13,380` base quads), articulated MakeHuman high-poly eyes (`brown_eye.png`), MakeHuman **53-bone Game Engine Rig**, and photo-scanned Poly Haven CC0 1.0 PBR maps (`metal_plate_02`, `brown_leather`, `cotton_jersey`, `castle_wall_slates`) plus `1024×1024` skin/stubble/brow/lip maps (`73,812` smooth triangles, `4.80 MiB` GLB, `29` embedded JPEG PBR images, `13` Principled BSDF materials, `11` modular `equip_*` nodes, `9` animation clips, `0` tangent errors).
  - Delivered editable packed Blender source (`assets_src/characters/warrior_rank3_source.blend`) and 10 honest Cycles raytraced previews rendered directly from the exported `.glb` (`docs/previews/warrior_phase71b/`), including Front, 3/4, Side, Rear, Face close-up, Armour close-up, Chamber hero, Idle & Victory animation strips, and Before-and-After comparison.
  - Upgraded `blender_warrior_pipeline.py` with standalone zero-Blender `--validate-glb` verification for external artist/studio `.glb` imports alongside headless Blender `.blend -> .glb` export.
- **Obsidian Sanctuary Lighting & Section 12 Default Presentation Policy (`FilamentCharacterViewport.kt`, `Character3DAssetManifest.kt`, `AscensionCharacterChamberStage.kt`)**:
  - Added filmic ACES `ColorGrading` (`ToneMapping.ACES_LEGACY`) with deterministic native cleanup and tuned Obsidian Sanctuary 4-light + warm-obsidian IBL staging to showcase satin bronze, leather, and skin detail.
  - Enforced Section 12 default presentation policy via `hasApprovedProfessional3DAsset(style)`: unupgraded character styles (`GODDESS_ASCENSION`, `NEUTRAL_WARRIOR`) now default to their preserved high-quality **2D Studio Portraits** rather than showing legacy procedural mannequins. **Expansion to remaining 29 rank/style configurations remains strictly gated pending user visual approval.**

### Verified Metrics
- **Automated Tests**: **304 / 304 passing** across **48** suites (`0` failures, `0` errors, `0` skipped — updated Phase 7.1B Blender GLB validation + new Section 12 default presentation policy & 30-portrait integrity tests).
- **Android Lint**: **0 errors**, **191 warnings**.
- **Debug Beta APK**: `app/build/outputs/apk/debug/app-debug.apk` — **140.67 MiB** (`147,505,105` bytes; **`-0.37 MiB`** vs `v2.4.1-beta`), `versionCode = 19`, `versionName = "2.4.2-beta"`, SHA-256 `dec492304bf0468af352c9671e70d094c21b16a58ebe5661f207b89986f03e1b`.
- **Signing Cert SHA-256**: `85:33:9C:70:BC:B3:D3:A8:78:2C:0B:2B:69:11:85:9A:2D:A0:63:5A:B3:2D:FE:4B:56:9C:ED:2D:5E:10:F4:72` (identical — seamless in-place upgrade over `v2.4.1-beta`).
- **Physical Device Hardware QA**: Real-time Filament 1.56.0 GPU rendering of the 73,812-triangle Level 3 Warrior on physical Android hardware remains pending installation and user visual approval (`docs/PHASE_7_1B_PROFESSIONAL_CHARACTER_PIPELINE_REPORT.md`).

---

## [Ascension 4.0 — Phase 7.1A: Physical-Device Camera/Inset Hotfix (`BUG-71-01`/`02`) & Level 3 Warrior 3D Vertical Slice (`BUG-71-03`) (`v2.4.1-beta`)] (2026-12-15)
### Fixed & Reconstructed
- **Camera Overlay & App-Wide Edge-to-Edge Inset Hotfix (`BUG-71-01`, `BUG-71-02` — `EdgeToEdgeDialogSupport.kt`, `FuelScannerCameraOverlay.kt`, `QuickLogScreen.kt`, `MainActivity.kt`, `OnboardingScreen.kt`, `AscensionOverlays.kt`, `AscensionDesignComponents.kt`, fullscreen 3D/safety/ceremony dialogs)**:
  - Fixed Android 14–16 (`targetSdk = 36`) edge-to-edge clipping by replacing default `decorFitsSystemWindows = true` fullscreen `Dialog` windows with `EdgeToEdgeFullscreenDialog` (`decorFitsSystemWindows = false`, `MATCH_PARENT`, `LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES`, transparent system bars) and `WindowInsets.safeDrawing`.
  - Refactored `FuelScannerCameraOverlay` into a responsive 3-zone layout (`FuelCameraChromeLayout` & `FuelCaptureReviewLayout`) so targeting reticles and review previews scale flexibly inside `weight(1f)` and bottom shutter/gallery/cancel/retake/confirm controls sit strictly above gesture and 3-button navigation bars (`>= 48dp` touch targets) across compact, tall, landscape, cutout, and `1.5x–2.0x` font scales.
  - Eliminated double-applied bottom insets on `ModalBottomSheet` overlays (`contentWindowInsets = { WindowInsets(0) }`) and made `CameraFallbackStateCard` scrollable.
- **Level 3 Warrior 3D Vertical Slice & Ascension Chamber Redesign (`BUG-71-03` — `warrior_rank3_vertical_slice.glb`, `generate_warrior_vertical_slice.py`, `blender_warrior_pipeline.py`, `Character3DAssetManifest.kt`, `FilamentCharacterViewport.kt`, `AscensionCharacterChamberStage.kt`)**:
  - Reconstructed **one** Level 3 Warrior 3D vertical slice (`31,728` smooth triangles, `3.02 MiB` GLB, `24` embedded glTF 2.0 PNG PBR maps [BaseColor + tangent-space Normal + ORM] across 8 material sets, `TEXCOORD_0` + `TANGENT`, sculpted anatomy & 5-finger fists, antique bronze pectoral/6-pack cuirass with Greek-key border, 3-tier pauldrons, pleated charcoal tunic, fluted greaves, carved obsidian pedestal, canonical `21`-joint skeleton, `11` equipment nodes, and `9` upgraded 25-keyframe clips).
  - Fixed Level 3 Warrior (`rankIndex = 2`) armour progression so the full cuirass + pauldrons + greaves render at Level 3, upgraded Filament studio lighting (4-light Obsidian Sanctuary rig + preserved PBR textures), added 4 camera inspection focus presets (`Full`, `Face`, `Armour`, `Back`), and moved all raw engineering telemetry out of primary gameplay HUD into a collapsed-by-default `"Developer 3D Diagnostics"` panel.
  - Published real GLB-rendered visual previews (`docs/previews/warrior_vertical_slice/`), honest container toolchain documentation (no Blender/ZBrush in container), and zero-code-change Blender 4.x studio drop-in script (`blender_warrior_pipeline.py`). **Expansion to remaining 29 ranks is intentionally gated pending user visual approval.**

### Verified Metrics
- **Automated Tests**: **303 / 303 passing** across **48** suites (`0` failures, `0` errors, `0` skipped — includes 11 new Phase 7.1A Compose/Robolectric inset & Warrior GLB validation tests).
- **Android Lint**: **0 errors**, **191 warnings**.
- **Debug Beta APK**: `app/build/outputs/apk/debug/app-debug.apk` — **141.04 MiB** (`147,890,673` bytes; `+0.37 MiB` vs `v2.4.0-beta`), `versionCode = 18`, `versionName = "2.4.1-beta"`, SHA-256 `8ee4eafb3395423cb896f63a08cd8b212239411aa753c78ed9e93b7bb4f5e7c1`.
- **Signing Cert SHA-256**: `85:33:9C:70:BC:B3:D3:A8:78:2C:0B:2B:69:11:85:9A:2D:A0:63:5A:B3:2D:FE:4B:56:9C:ED:2D:5E:10:F4:72` (identical — seamless in-place upgrade over `v2.4.0-beta`).
- **Physical Device Hardware QA**: Live OEM camera inset rendering and Filament GPU rendering of the Level 3 Warrior vertical slice remain pending physical-device sign-off (`docs/PHYSICAL_DEVICE_TEST_CHECKLIST_ASCENSION4.md`).

---

## [Ascension 4.0 — Phase 6.2 (Nutrition Reliability & CameraX Fuel Scanner) & Phase 7 (Living 3D Characters, Ascension RPG & Intelligent Automation) (`v2.4.0-beta`)] (2026-12-15)
### Added & Resolved (All 7 User-Reported Defects Addressed)
- **Phase 6.2 — Nutrition Reliability & Live CameraX Fuel Scanner (`v2.3.2-beta` checkpoint -> `v2.4.0-beta`)**:
  - Replaced unreliable barcode scanning & gallery-redirected meal capture with a dedicated fullscreen **CameraX 1.5.0** live preview (`FuelScannerCameraOverlay.kt`), live **ML Kit** barcode analyzer, torch toggle, tap-to-focus, Capture Review, and EXIF-safe bounded decoding.
  - Built GS1 check-digit validation (`FuelScannerIntelligence.kt`) with deterministic lookup cascade: Local Room -> Offline Indian Catalog -> Optional Open Food Facts API v2 -> Honest Unknown manual entry.
  - Added Indian FSSAI OCR nutrition label extraction with editable pre-save confirmation and fixed exact `activeDate` propagation across quick logging, barcode logging, and OCR logging.
- **Phase 7A — Living 3D Characters (`FilamentCharacterViewport.kt`, `AscensionCharacterChamberStage.kt`, `Character3DAssetManifest.kt`)**:
  - Generated 3 rigged & animated glTF 2.0 character models (`god_ascension_character.glb`, `goddess_ascension_character.glb`, `neutral_warrior_character.glb` — 21 joints, 11 bone-parented modular equipment nodes, 9 animation clips each) plus visual 3-angle & animation review sheets.
  - Built interactive 3D Ascension Chamber & Fullscreen 3D Studio reusing the single-owner Filament 1.56.0 lifecycle, live equipment rank evolution, live PBR cosmetic tinting, 360° touch orbit/zoom, instant 1-tap toggle to all 30 preserved 2D portraits, and automatic fallback in Performance / Reduced Motion / low-end GPU environments.
- **Phase 7B–7C — Ascension RPG Engine, Room v8 (`66` tables) & Dashboard Upgrade (`AscensionRpgEngine.kt`, `AscensionRpgHubComponents.kt`, `HomeDashboardScreen.kt`, `CharacterEvolutionScreen.kt`)**:
  - Upgraded Room **v7 → v8** (`59 → 66` tables via lossless `MIGRATION_7_8`) and Backup Schema **v8** (backward-compatible with v1–v7).
  - Delivered 7 rest-protected non-clinical Virtual RPG Attributes (hideable, zero penalty during injury/pregnancy/ED-support), 6-branch / 18-node Skill Tree (cosmetic-only unlocks), 24 progression-earned 3D cosmetics (zero pay-to-win/loot boxes), swappable zero-penalty Dynamic Quests, 6 pausable Boss Campaigns, and idempotent Reward Coordinator + Undo.
  - Upgraded `HomeDashboardScreen` into the Ascension Command Centre (Offline Morning Briefing, Compact Mode toggle, Active RPG Quest/Campaign strip) and added the 4th `RPG` tab + Live 3D Cosmetic Wardrobe to `CharacterEvolutionScreen`.
- **Phase 7D–7E — Intelligent Automation, Coach Grounding & Motion Tokens (`BeastAutomationEngine.kt`, `AutomationControlCentreScreen.kt`, `BeastCoachEngine.kt`, `BeastMotion.kt`, `BeastWidgetSnapshot.kt`)**:
  - Built `BeastAutomationEngine` (Offline Morning Briefing, Smart Training Prep, plural/synonym allergy-safe Smart Nutrition Prep, Automatic 7d/30d Summaries, Verified Coach Context) and `AutomationControlCentreScreen` (`BeastRoute.AUTOMATION_CENTRE`, 32nd route) with independent toggles (haptics/SFX default OFF) and honest WorkManager/Doze disclosure.
  - Enforced hard Beast Guardian non-override safety priority inside `BeastCoachEngine` and surfaced lightweight read-only RPG Quest status in `BeastWidgetSnapshot`.

### Verified Metrics
- **Automated Tests**: **292 / 292 passing** across **47** suites (`0` failures, `0` errors, `0` skipped).
- **Android Lint**: **0 errors**, **191 warnings**.
- **Debug Beta APK**: `app/build/outputs/apk/debug/app-debug.apk` — **140.67 MiB** (`147,500,928` bytes), `versionCode = 17`, `versionName = "2.4.0-beta"`, SHA-256 `2b6edbe034d741d945ca98b45b400b514ebcf37ae7237786f45523de5e794f1c`.
- **Signing Cert SHA-256**: `85:33:9C:70:BC:B3:D3:A8:78:2C:0B:2B:69:11:85:9A:2D:A0:63:5A:B3:2D:FE:4B:56:9C:ED:2D:5E:10:F4:72` (identical).
- **Physical Device Hardware QA**: CameraX optical capture, Filament 3D GPU rendering, launcher widgets, and OEM WorkManager/Doze behavior remain pending physical-device testing (`docs/PHYSICAL_DEVICE_TEST_CHECKLIST_ASCENSION4.md`).

---

## [Ascension 3.0 — Phase 5.8G: Ascension Field Test & Final Training System Acceptance (`v2.3.1-beta`)] (2026-12-14)
### Audited, Hardened & Fixed (6 Genuine Defects Resolved: `BUG-58G-01` .. `BUG-58G-06`)
- **Zero Beast Guardian Safety Bypasses (`BUG-58G-01`, `BUG-58G-03` — `BeastCentralLoggingService.kt`, `BeastWidgets.kt`)**:
  - Added `activeGuardianBlockForWorkout(...)` blocking widget/Quick-Log workout starts and silent set logging whenever today's latest readiness check-in is `EMERGENCY_GUIDANCE` or `SEEK_MEDICAL_ASSESSMENT`, a same-day `STOPPED_SAFETY` lifecycle log is active, or the focused exercise loads an active `PAIN` / `CLINICIAN_RESTRICTION` body region — with strictly privacy-sanitized responses (zero region/note leakage).
  - Updated `recordSafetyStop(...)` to pause any active workout draft (`pausedAtMs = now`, `restTimerEndAtMs = null`) and cancel the ongoing workout notification.
  - Updated `BeastWidgetUpdater.buildWorkoutViews` to hide live set controls and display `"OPEN SAFETY GUIDANCE"` when `guardianWidgetStatus == "Session Paused"`.
- **Biometric App-Lock Hardening (`BUG-58G-02` — `QuickLogActivity.kt`)**: Re-evaluated `biometricLockEnabled` inside `onNewIntent(intent)` so switching from a non-sensitive Quick Log mode to a sensitive mode (`MODE_PRIVATE_WELLNESS`, `MODE_BODY`, `MODE_JOURNAL`, `MODE_EXPENSE`) cannot bypass biometric lock.
- **Accessibility & Clean Lint Reduction (`BUG-58G-04`, `BUG-58G-05`, `BUG-58G-06`)**:
  - Raised all **59** `9sp`/`10sp` text declarations across 14 `widget_*.xml` layouts to `11sp` (eliminating all 59 `SmallSp` Lint warnings).
  - Converted all **11** manual `SharedPreferences.edit()...apply()` calls in `WidgetPreferencesStore.kt` to `androidx.core.content.edit { ... }` (eliminating all 11 `UseKtx` Lint warnings).
  - Removed **4** orphaned pre-Phase-6 shortcut strings from `strings.xml` (reducing `UnusedResources` from 5 to 1).
  - Reduced total Android Lint warnings **`264 -> 190` (-74 warnings)** with **0 errors** and **0 blanket suppressions**.
- **Complete 123-Exercise Inspection & Acceptance Documentation**:
  - Generated missing 5-frame motion trajectory strips for the original 50 models (`docs/previews/stage_ab_trajectory_preview_1..3.png`) and a 12-movement complex spotlight inspection plate (`docs/previews/complex_movements_deep_inspection.png`), plus binary kinematic audit `scripts/ascension_3d_pipeline/phase58g_123_kinematic_audit.json` (0 zero-motion dynamic models; transparently documented minor `8.76°` loop seam on `warmup_leg_swings_lat`).
  - Published complete Phase 5.8G acceptance suite (`Phase58GAscensionFieldTestAcceptanceTest`, 5 comprehensive tests) and 7 formal acceptance/field-test documents (`COMPLETE_123_EXERCISE_ACCEPTANCE_MATRIX.md`, `PHASE_5_8G_TRAINING_LIFECYCLE_REGRESSION_REPORT.md`, `PHASE_5_8G_BEAST_GUARDIAN_SAFETY_REPORT.md`, `CLINICAL_AND_TECHNIQUE_REVIEW_CHECKLIST.md`, `PHASE_5_8G_DATABASE_MIGRATION_REPORT.md`, `PHASE_5_8G_WIDGET_ACCEPTANCE_REPORT.md`, `PHASE_5_8G_LINT_AND_PERFORMANCE_REPORT.md`, `SEVEN_DAY_PHYSICAL_DEVICE_FIELD_TEST_GUIDE.md`).
  - Bumped `versionCode` `14 -> 15` (`2.3.1-beta`) and exported sanitized source archive `exports/Project_Beast_Mode_v2.3.1-beta_Phase58G_source.zip` while preserving `v2.3.0-beta` checkpoint artifacts.

### Verified Metrics
- **Automated Tests**: **274 / 274 passing** across **44** suites (`0` failures, `0` errors, `0` skipped).
- **Android Lint**: **0 errors**, **190 warnings** *(down 74 from 264, zero suppressions)*.
- **Debug Beta APK**: `app/build/outputs/apk/debug/app-debug.apk` — **115.49 MiB** (`121,102,666` bytes), SHA-256 `ae8bbc18c68cb87572d70b6d69da224f2c4eb919a7b4e3652a5ead0b944f76f5`.
- **Signing Cert SHA-256**: `85:33:9C:70:BC:B3:D3:A8:78:2C:0B:2B:69:11:85:9A:2D:A0:63:5A:B3:2D:FE:4B:56:9C:ED:2D:5E:10:F4:72` (identical).
- **Physical Device GPU, Launcher, 7-Day Field Test & Clinical Sign-Off**: **NOT YET EXECUTED ON HARDWARE** (`deviceRenderedVerified = 0/123`, `techniqueValidated = 0/123`).

---

## [Ascension 3.0 — Phase 5.8D/E (96/96 Complete 3D Library) & Phase 5.8F (PRIME, TRAIN, RECOVER & Beast Guardian) (`v2.3.0-beta`)] (2026-12-14)
### Added & Completed
- **Phase 5.8 Stages D & E — Complete 96/96 Original Animated 3D Exercise Library (`scripts/ascension_3d_pipeline/`, `app/src/main/assets/models/`, `Exercise3DAssetManifest.kt`)**:
  - Generated **25** Stage D (lower-body/glute/unilateral) + **21** Stage E (core/conditioning/mobility) animated procedural skinned glTF 2.0 GLB models and `240×150` thumbnails, bringing the original catalog to **96 / 96 animated exercises** (`17,495,620` B / `16.69 MiB` GLBs, `1,394,304` B thumbnails, `0` remaining non-animated original exercises) while preserving all 50 prior Stage A/B/C GLBs & thumbnails byte-for-byte.
  - Added isometric `ISOMETRIC_STATIC_HOLD` tagging, Front/Side/Rear contact sheets, 5-frame motion trajectories, and 3-frame anatomical transform verification (`max_child_limb_world_scale_x_error = 0.0159`, `max_foot_ground_y_delta_m = 0.00616 m`, `max_100_frame_compounding_error = 2.22e-16`).
- **Phase 5.8F — PRIME, TRAIN, RECOVER & Beast Guardian (`BeastGuardianSafetyEngine.kt`, `PrimeWarmupEngine.kt`, `CooldownAndMobilityEngine.kt`, `RecoveryMovementCatalog.kt`, `ActiveWorkoutScreen.kt`, `PrimeRecoverGuardianComponents.kt`, `GuardianSafetyDialogAndRecovery.kt`, `LifestyleScreens.kt`)**:
  - Implemented the unified 6-stage training lifecycle **`READINESS → PRIME → RAMP-UP → TRAIN → RESET → RECOVER`** with non-destructive phase-bar switching, gender-neutral equipment-aware PRIME warm-ups, 1-tap `isWarmup = true` progressive ramp-up sets (isolated from working volume/e1RM/PRs/XP), completed-work RESET cooldowns (suppressed on active pain/red flags), Active Recovery vs. Complete Rest Day modes, and explicitly labeled **Heuristic Muscle Recovery Estimates**.
  - Built deterministic offline **Beast Guardian** safety engine: 5-level conservative decision hierarchy, 10 explicit red flags, 15-region Front/Back `InteractiveBodyMap` (zero green "cleared" state), conservative exercise-loading filter (including treadmill/cycling/rowing), streak-protected Safe Stops, non-undoable Quick Log safety guard, and privacy-sanitized widget/notification labels.
  - Added **27** deduplicated Stage F4 prep/recovery animated 3D models (`4,316,476` B / `4.12 MiB` GLBs, `404,628` B thumbnails) + **12** reused original-96 IDs = **123 / 123** expanded unique 3D models (`21,812,096` B / `20.80 MiB` GLBs, `0` duplicates).
  - Upgraded **Room Schema v6 → v7** (`56 → 59` tables via lossless `MIGRATION_6_7`), **Backup Schema v7** (v5/v6 backward compatible), **38** total achievements (`+5` Phase 5.8F), and upgraded the **Train Command Widget** with phase badge, lightweight `56dp×36dp` static thumbnail, non-destructive 3D demo overlay deep-link (`MainActivity`), and whitelisted `ACTION_WORKOUT_SAFETY_STOP` broadcast.
- **Verification & Documentation**: Added `Phase58Complete96Exercise3DTest` (4 tests) and `Phase58FPrimeTrainRecoverGuardianTest` (8 tests), bumped `versionCode` `11 -> 14` (`2.3.0-beta`), published 11 new Phase 5.8D/E & 5.8F docs, and exported sanitized source archive `exports/Project_Beast_Mode_v2.3.0-beta_Phase58F_Complete_source.zip`.

### Verified Metrics
- **Automated Tests**: **269 / 269 passing** across **43** suites (`0` failures, `0` errors, `0` skipped).
- **Android Lint**: **0 errors**, **264 warnings**.
- **Debug Beta APK**: `app/build/outputs/apk/debug/app-debug.apk` — **115.48 MiB** (`121,087,990` bytes), SHA-256 `5767a0bf15c939798e08c4ddd46b4702574988894a4084d9e20dac176f03d37c`.
- **Signing Cert SHA-256**: `85:33:9C:70:BC:B3:D3:A8:78:2C:0B:2B:69:11:85:9A:2D:A0:63:5A:B3:2D:FE:4B:56:9C:ED:2D:5E:10:F4:72` (identical).
- **Physical Device GPU & Clinical Sign-Off**: **NOT TESTED** (`deviceRenderedVerified = 0/123`, `techniqueValidated = 0/123`).

---

## [Ascension 3.0 — Phase 6.1: Beast Intelligence — Instant Logging Acceptance & Reliability (`v2.2.1-beta`)] (2026-12-09)
### Audited & Fixed (19 Genuine Defects Resolved: `BUG-61-01` .. `BUG-61-19`)
- **AI Nutrition Accuracy, Portion Honesty & Convenience (`AiNutritionEngine.kt`, `BeastAiNutritionService.kt`, `BeastCommandRouter.kt`, `AiMealReviewCard.kt`, `BeastViewModel.kt`, `NutritionScreen.kt`)**:
  - Audited **52 realistic multilingual nutrition commands** (English, Hindi/Hinglish, Telugu/Tenglish, mixed-language, Indian household meals, raw/cooked weights, units, oils/milk/sugar, homemade recipes, packaged foods, repeat meals, missing quantities, unknown foods, allergies & vegan guardrails) against IFCT 2017 / USDA FDC references (**52/52 passing**).
  - Wired saved user `recipes` (`HOMEMADE_RECIPE`) and `packagedFoodBarcodes` (`BARCODE_LOCAL`) into natural-language parsing with exact full-name / whole-word matching (`BUG-61-05`, `BUG-61-13`, `BUG-61-14`, `BUG-61-19`).
  - Fixed dry dal resolution (`dry_dal_mixed`), word-number regex (`dosa`/`aloo`/`annam`), iterative conversational prefix stripping (`"For lunch I ate..."`), compound multi-word dish priority (`"aloo paratha"`, `"green tea"`), and `"in <qty>"` splitting (`BUG-61-11`..`BUG-61-18`).
  - Added missing-quantity clarification prompts (never silently assumes unspecified portions), unselected `0 kcal` `UNKNOWN_NEEDS_INPUT` placeholders (never fabricates macros), inline `g`/`kcal`/`P` editing in `AiMealReviewCard`, 1-tap `quickLogSavedShortcut` for allergy-clean combos, and raised `BeastAiNutritionService` `maxOutputTokens` to `4096`.
- **Transactional Universal Undo Across All 10 Action Types (`BeastCentralLoggingService.kt`, `BeastDao.kt`)**: Reconciled dependent daily habits (`hydration`, `calorie_logging`, `protein_floor`, `creatine`, `sleep_target`, `workout_or_recovery`), daily XP (`xp_water_`, `xp_protein_`, `xp_sleep_`), `sideWaterMl`, `remainingServings`, manual habits, recovery/rest-day snapshots, and active workout `restTimerEndAtMs`, while preserving completed historical sessions & milestone achievements (`BUG-61-01`).
- **12-Step Live Workout Widget & Safety Hardening (`BeastWidgetSnapshot.kt`, `BeastRepository.kt`, `BeastWidgets.kt`, `QuickLogActivity.kt`, `BeastSmartSuggestionsEngine.kt`, `QuickLogScreen.kt`, `QuickLogPanels.kt`)**: Added previous performance (`Last ...`), active-only elapsed duration across pauses/process death (`Paused · Xm`), load-type formatting (`KG`/`LB`/`BODYWEIGHT`/`TIMED`/`DISTANCE`), idempotent `finishWorkoutSession`, valid `"full_body_3day"` fallback (`BUG-61-12`), `FLAG_MEDICAL_SUPERVISION` + under-18 (`age < 18`) guardrails, strict read-only widget button hiding (`BUG-61-08`), and elimination of `QuickLogActivity` biometric pre-unlock flash.
- **Backup Schema v6 & Honest Cloud AI Disclosure (`BackupExportManager.kt`, `ReportsSettingsBackupScreens.kt`)**: Upgraded backups to `BACKUP_SCHEMA_VERSION = 6` exporting/restoring `savedMealCombos` & `packagedFoodBarcodes` with full v1–v5 backward compatibility (`BUG-61-07`); added accurate Google/Firebase AI Logic external data-handling disclosure in Settings (`BUG-61-10`).
- **Verification & Artifacts (`Phase61Nutrition50CommandAuditTest`, `Phase61WorkoutUndoMigrationPrivacyTest`, `Phase61PersonaEndToEndLoggingTest`, `docs/PHASE_6_1_ACCEPTANCE_AUDIT_REPORT.md`)**: Bumped `versionCode` `10 -> 11` (`2.2.1-beta`) preserving package ID, signing key, 30 character portraits, and 50 animated 3D models; exported sanitized source archive `exports/Project_Beast_Mode_v2.2.1-beta_Phase61_source.zip`.

### Verified Metrics
- **Automated Tests**: **257 / 257 passing** across **41** suites (`146` Engine Unit + `38` Room SQLite Integration + `73` Robolectric UI/Asset/Release; `0` failures, `0` skipped).
- **Android Lint**: **0 errors**, **255 warnings**.
- **Debug Beta APK**: `app/build/outputs/apk/debug/app-debug.apk` — **110.27 MiB** (`115,625,055` bytes), SHA-256 `2b5e0ef17995507a427e4ebd8001e1f4ac88ee4c300c3a975f4cc629d64bfb08`.
- **Signing Cert SHA-256**: `85:33:9C:70:BC:B3:D3:A8:78:2C:0B:2B:69:11:85:9A:2D:A0:63:5A:B3:2D:FE:4B:56:9C:ED:2D:5E:10:F4:72` (identical).
- **Physical Device, Launcher & Live Firebase AI Verification**: **NOT TESTED** — awaiting manual physical-device acceptance testing via `docs/WIDGET_DEVICE_TEST_CHECKLIST.md` and `docs/3D_DEVICE_TEST_CHECKLIST.md`.

---

## [Ascension 3.0 — Phase 6: Beast Intelligence, AI Nutrition & Instant Logging System (`v2.2.0-beta`)] (2026-12-09)
### Added & Upgraded ("LESS LOGGING. MORE LIVING.")
- **Phase 6A — Offline-First AI Nutrition Intelligence (`AiNutritionEngine.kt`, `BeastAiNutritionService.kt`, `AiMealReviewCard.kt`, `NutritionScreen.kt`)**: Added deterministic multi-item EN/HI/TE natural-language meal parser with Indian household measures (`katori`, `bowl`, `cup`, `glass`, `spoon`, `plate`, `piece`, `handful`, `scoop`, `g`, `ml`), raw-vs-cooked awareness, interactive clarification chips, relative-date (`yesterday`) & repeat-meal resolution, inline hydration extraction, saved meal combos (`saved_meal_combos`), local packaged barcode catalog (`packaged_food_barcodes`), on-device ML Kit Nutrition Label OCR, and optional Firebase AI Logic (`gemini-4-hydrogen` -> `gemini-3.5-flash-lite` failover) for structured JSON text & ephemeral meal photo previews (strictly OFF by default with separate consents, daily cap, local verified cache, uncertainty ranges, and zero auto-saving).
- **Phase 6B — Ascension Native Widget System 2.0 (`BeastWidgets.kt`, `BeastWidgetSnapshot.kt`, `WidgetPreferencesStore.kt`, `BeastNotificationHelper.kt`)**: Upgraded all 12 existing widgets and added 3 new interactive widgets (**15 total**: Live Dual-Mode Interactive Workout with weight/reps/log set/undo/next/pause/finish, Fuel Command Nutrition, Hydration `+100/+250/+500/Bottle/Undo`, Discipline 1-tap habit check, Privacy-aware Body Progress, Supplements Quick Log, Sleep & Recovery, and Beast Command Centre), responsive `onAppWidgetOptionsChanged`, security action allowlist, `FLAG_IMMUTABLE` PendingIntents, and 3-action ongoing active workout notification (`Log Set`, `Pause/Resume`, `Next`).
- **Phase 6C — Universal Quick Log & Command Router (`QuickLogActivity.kt`, `QuickLogScreen.kt`, `QuickLogPanels.kt`, `BeastCommandRouter.kt`, `shortcuts.xml`)**: Added lightweight contextual logging activity launched from widgets, app shortcuts, notifications, Home Dashboard, and Android Share Sheet (`ACTION_SEND` text/image) with deterministic command routing across water, sets, workouts, sleep, cardio, supplements, expenses, and meals, plus `BiometricPrompt` gate for sensitive modes.
- **Phase 6D–6F — Local Smart Suggestions, Central Logging Service, Room v6 & Privacy Controls (`BeastSmartSuggestionsEngine.kt`, `BeastCentralLoggingService.kt`, `BeastDatabase.kt`, `HomeDashboardScreen.kt`, `ReportsSettingsBackupScreens.kt`)**: Added Room schema **v6** (**56 tables**) with non-destructive `MIGRATION_5_6`, atomic `clientActionId`-deduplicated logging + universal Undo, history-driven smart suggestions honoring diet/allergies/ED guardrails, clinical safety workout widget blocks, zero-menstrual widget privacy firewall, and Settings controls for widget increments, bottle size, read-only mode, sensitive unlock gate, and AI quotas.
- **Phase 6G — Automated Verification & Documentation**: Added 3 test suites (`Phase6AiNutritionEngineTest`, `Phase6WidgetsAndQuickLogRobolectricTest`, `Phase6PersonaRegressionTest` covering all 15 synthetic personas `P01`–`P15`), bumped `versionCode` `9 -> 10` (`2.2.0-beta`), published 7 new Phase 6 docs (`docs/PHASE_6_BEAST_INTELLIGENCE.md`, `AI_NUTRITION_ARCHITECTURE.md`, `INTERACTIVE_WIDGET_SYSTEM.md`, `QUICK_LOG_SYSTEM.md`, `AI_PRIVACY_AND_SECURITY.md`, `WIDGET_DEVICE_TEST_CHECKLIST.md`, `PHASE_6_TEST_REPORT.md`), and exported sanitized archive `exports/Project_Beast_Mode_v2.2.0-beta_Phase6_source.zip`.

### Verified Metrics
- **Automated Tests**: **249 / 249 passing** across **38** suites (`0` failures, `0` errors, `0` skipped).
- **Android Lint**: **0 errors**, **255 warnings**.
- **Debug Beta APK**: `app/build/outputs/apk/debug/app-debug.apk` — **110.22 MiB** (`115,575,903` bytes), SHA-256 `83fae3834c73e041183c9af8e4b4495e148341043970364778c6aa8088c72b28`.
- **Signing Cert SHA-256**: `85:33:9C:70:BC:B3:D3:A8:78:2C:0B:2B:69:11:85:9A:2D:A0:63:5A:B3:2D:FE:4B:56:9C:ED:2D:5E:10:F4:72` (identical).
- **Physical Device & Launcher Verification**: **NOT TESTED** — awaiting manual physical-device acceptance testing via `docs/WIDGET_DEVICE_TEST_CHECKLIST.md` and `docs/3D_DEVICE_TEST_CHECKLIST.md`.

---

## [Ascension 3.0 — Phase 5.9.1: Residual Corrections & Complete User Journey Verification (`v2.1.6-beta`)] (2026-12-08)
### Added & Fixed (7 Residual Defects Resolved: `BUG-591-01` .. `BUG-591-07`)
- **Authoritative XP Progression Spec (`docs/XP_PROGRESSION_SPECIFICATION.md`)**: Reconciled every XP & rank consumer across `AscensionEngine`, Room defaults, `RankUpEventCoordinator`, Character screens, and 12 widgets on the single authoritative curve (`0, 500, 1500, 2500, 5000, 10000, 20000, 35000, 50000, 100000`) and verified exact `t-1`, `t`, `t+1` boundaries across all 10 ranks × 3 styles + Room widget snapshots.
- **Recipes, Groceries, Appliances & Supplements Personalization (`PersonalizedNutritionEngine.kt`, `BeastSeedData.kt`, `NutritionScreen.kt`, `FinanceAndOpsScreens.kt`)**: Added ingredient-level JSON inspection, unknown-ingredient honesty warnings (never claiming unknown metadata allergy-safe), explicit `X-free` negation sanitizer (fixing `"soy-free"` false positives), 3rd universal plant-based starter recipe (`rcp_dal_chana_rice_bowl`), user-item preservation with explicit conflict/unknown badges, personalized meal-plan shopping suggestions, `Egg Boiler` hiding for Vegan/Vegetarian/Egg-allergic users, and Whey -> Plant Protein / Fish Oil -> Algae Omega-3 swaps.
- **Non-Destructive Legacy Room Reconciliation & Historical Review Safety (`LegacyDataReconciler.kt`, `BeastDao.kt`, `BeastSeedData.kt`, `ReportsSettingsBackupScreens.kt`, `BeastViewModel.kt`)**: Added idempotent reconciliation of unmodified pre-5.9 legacy defaults (`protein_floor`, meal templates, supplements, appliances, `ach_protein_7`) while preserving all user edits/counts/unlocks; flagged unsafe/outdated historical `WeeklyReviewEntity` rows with `"HISTORICAL RECORD — OUTDATED GUIDANCE"` and disabled `"Accept Plan"` in UI and ViewModel.
- **Clinical Safety Auto-Activation Blocks & Removal of Unvalidated `0.95` WHR Cutoff (`PersonalizationEngine.kt`, `BeastViewModel.kt`, `BeastWidgetSnapshot.kt`, `AscensionEngine.kt`, `BeastReminderWorker.kt`, `BeastCoachEngine.kt`, `InBodyAndPhotosScreens.kt`)**: Blocked auto-activated calorie deficits and prenatal/postpartum workout plans during active clinical safety flags; adapted widgets, daily missions, and reminder worker copy for `EATING_DISORDER_SUPPORT` and `PREGNANCY`/`POSTPARTUM`; removed the unvalidated `0.95` WHR threshold for `SEX_EQ_UNSPECIFIED` in favor of a neutral non-clinical disclosure while keeping WHO `>= 0.85` (Female) and `>= 0.90` (Male).
- **3D Anatomical Frame Matrix Fixes & Off-Device Visual Proof (`AnatomicalFrameTransformMath.kt`, `FilamentExerciseViewport.kt`, `scripts/ascension_3d_pipeline/verify_three_frames.py`, `docs/previews/phase591_3d_three_frame_verification.png`)**: Fixed 60 FPS `scale^N` compounding and `NEUTRAL` reset (`2.22e-16` max error across 50/50 byte-exact GLBs) and upgraded child inverse compensation from post-multiplied column-0 to pre-multiplied row-0, reducing child limb scale error `8.69% -> 1.59%` and foot Y drift `2.83 mm -> 0.32 mm`.
- **Complete Room-Backed 15-Persona Verification, Roadmap Correction & Clean ZIP Export (`Phase591ResidualCorrectionsAndJourneysTest.kt`, `app/build.gradle.kts`, `docs/`)**: Added 12 tests including complete Room-backed lifecycle journeys for all 15 personas (P01–P15) with independent textbook Mifflin–St Jeor reference math & backup round-trip, all 30 Android portrait bitmap decodes, corrected Phase 6 (`Nutrition, Progress, and Beast Coach Redesign`) vs `Beast Squad` (Separate Future Social Phase) across all roadmap docs, incremented `versionCode` `8 -> 9` (`2.1.6-beta`), and published sanitized archive `exports/Project_Beast_Mode_v2.1.6-beta_Phase591_source.zip` (verified via isolated clean extraction build test).

### Verified Metrics
- **Automated Tests**: **233 / 233 passing** across **35** suites (`0` failures, `0` errors, `0` skipped).
- **Android Lint**: **0 errors**, **153 warnings** (`0` new warnings).
- **Debug Beta APK**: `app/build/outputs/apk/debug/app-debug.apk` — **109.82 MiB** (`115,153,067` bytes), SHA-256 `fb2b7b333e9b5cd34f9a1816ef4df8e41926528ae5d722e6c2a3ed3ac5ec125d`.
- **Signing Cert SHA-256**: `85:33:9C:70:BC:B3:D3:A8:78:2C:0B:2B:69:11:85:9A:2D:A0:63:5A:B3:2D:FE:4B:56:9C:ED:2D:5E:10:F4:72` (identical).
- **Physical Device & Clinical Verification**: **NOT TESTED** — awaiting manual physical-device acceptance testing via `docs/3D_DEVICE_TEST_CHECKLIST.md`, `docs/FRIENDS_BETA_DEVICE_CHECKLIST.md`, and `docs/PHYSICAL_DEVICE_TEST_REPORT.md`.

---

## [Ascension 3.0 — Phase 5.9: Universal Personalization Audit, 30 Character Artworks & 15-Persona E2E Verification (`v2.1.5-beta`)] (2026-12-08)
### Added & Fixed (17 Defects Resolved: `BUG-59-01` .. `BUG-59-17`)
- **Complete 30-Artwork Character Progression (`CharacterEvolutionAssetManifest.kt`, `res/drawable-nodpi/`)**: Generated and visually verified 10 dedicated **Goddess Ascension** rank artworks (`img_goddess_rank_{0..9}_*.jpg`, `1,045,922` B) and 10 unisex flat-plated **Neutral Warrior** rank artworks (`img_neutral_rank_{0..9}_*.jpg`, `1,119,145` B) at `896×1200` progressive JPEG, preserving all 10 original **God Ascension** artworks byte-exact (`5,789,554` B) and publishing 3 visual contact sheets (`docs/phase59_goddess_ten_rank_contact_sheet.jpg`, `docs/phase59_neutral_ten_rank_contact_sheet.jpg`, `docs/phase59_master_30_artwork_showcase.jpg`).
- **Full Localization Across Ceremonies, Command Centre, Loadout, Home & Widgets (`RankUpEventCoordinator.kt`, `AscensionRankUpCeremony.kt`, `CharacterCommandCentreComponents.kt`, `PremiumLoadoutComponents.kt`, `CharacterEvolutionScreen.kt`, `HomeHeroAndMissionSection.kt`, `HomeDashboardScreen.kt`, `AscensionEngine.kt`, `BeastViewModel.kt`, `BeastWidgetSnapshot.kt`)**: Propagated `CharacterAppearanceStyle` through Rank-Up events/ceremonies, localized rank names/titles/phases/theme-unlock hints, standardized blank-name fallback to `"Athlete"`, auto-remapped `selectedTitleOverride` when switching styles, passed user diet/allergies to `buildDailyMissions`, and fixed bidirectional widget body-weight progress math for fat-loss, muscle-gain, and maintenance/recomposition goals.
- **Clinical Safety, WHR, BMI & Nutrition Personalization Fixes (`ProgressScreen.kt`, `BeastCoachEngine.kt`, `NutritionScreen.kt`, `BeastCalculations.kt`, `BeastRepository.kt`, `InBodyAndPhotosScreens.kt`)**: Removed residual `?: 190.0` cm BMI fallback in `ProgressScreen`; added WHO sex-specific WHR thresholds (`>= 0.85` Female, `>= 0.90` Male, `>= 0.95` Unspecified) in both `BeastCoachEngine` and `InBodyScreen` (`BUG-59-08`, `BUG-59-15`); guarded offline `"plateau"` replies AND `generateWeeklyReviewRecommendations` (`BUG-59-14`) against advising calorie cuts during any active clinical safety flag (`UNDER_18`, `PREGNANCY`, `BREASTFEEDING`, `POSTPARTUM`, `EATING_DISORDER_SUPPORT`, `MEDICAL_SUPERVISION`); added muscle-gain & maintenance weekly review logic and diet/allergy-safe protein suggestions; wired `PersonalizedNutritionEngine` into `NutritionScreen` Tab 1 (`My Diet` chip), Tab 3 (dynamic `state.goals.dailyCalories`), and Tab 4 (diet/allergy-safe ₹ budget combos).
- **Universal Copy, Discreet Private Wellness Reminders & Navigation Cleanup (`BeastSeedData.kt`, `AscensionOverlays.kt`, `BeastReminderScheduler.kt`, `BeastReminderWorker.kt`, `BeastNotificationHelper.kt`, `MainActivity.kt`, `CultCommandCentreScreen.kt`, `CultAttendanceAndClassesTabs.kt`, `TrainScreenSections.kt`, `FinanceAndOpsScreens.kt`, `LifestyleScreens.kt`, `ReportsSettingsBackupScreens.kt`, `BackupExportManager.kt`, `strings.xml`)**: Replaced residual owner/gendered copy (`"Greek God Session"`, `"Protein King"`, `"(110g+)"`, `"≥110g/150g"`, `"Corporate Schedule"`, `"Office Stress"`, `"Office Snack"`, `"Start Egg Boiler"`, `"Search 23 modules"`) with inclusive equivalents while preserving every stable Room entity ID (`BUG-59-10`, `BUG-59-16`); wired the `privateCycleRemindersEnabled` toggle in `GoddessHealthScreen` to WorkManager (`KEY_PRIVATE_WELLNESS_CHECKIN`) with strictly discreet lock-screen wording (`"Daily Wellness Check-In"`) and `"womens_health"` deep-link routing (`BUG-59-17`).
- **50 Animated 3D Models × 3 Anatomical Frames Verification**: Structurally verified all 50 existing Stage A/B/C GLBs (`8,819,352` B) and 50 thumbnails (`748,385` B) byte-exact with zero SHA-256 drift and 100% coverage of all 8 anatomical transform joints used by `Neutral` / `Masculine` / `Feminine` runtime frame scaling.
- **15-Persona Test Suite, Version Bump & Documentation (`Phase59UniversalPersonalization15PersonaTest.kt`, `app/build.gradle.kts`, `docs/PHASE_5_9_*.md`)**: Added 15 comprehensive tests covering 15 synthetic user personas (P01–P15), Compose UI regressions, and `BUG-59-14`..`17` audit fixes; incremented `versionCode` `7 -> 8` and `versionName` `"2.1.4-beta" -> "2.1.5-beta"` preserving package ID, signing certificate, Room v5 (53 tables), 31 routes, 12 widgets, and AES-256-GCM encrypted backup compatibility; exported `exports/Project_Beast_Mode_v2.1.5-beta_Phase59_source.zip`.

### Verified Metrics
- **Automated Tests**: **221 / 221 passing** across **34** suites (0 failures, 0 errors, 0 skipped).
- **Android Lint**: **0 errors**, **153 warnings** (0 new warnings).
- **Debug Beta APK**: `app/build/outputs/apk/debug/app-debug.apk` — **112.00 MiB** (`117,441,597` bytes), SHA-256 `00ee2fe0388b5adbe9983fb3013d758d38ab7fa9d175d1e2b254f640745f560e`.
- **Signing Cert SHA-256**: `85:33:9C:70:BC:B3:D3:A8:78:2C:0B:2B:69:11:85:9A:2D:A0:63:5A:B3:2D:FE:4B:56:9C:ED:2D:5E:10:F4:72` (identical).
- **Physical Device & Clinical Verification**: **NOT TESTED** — awaiting manual physical-device acceptance testing via `docs/3D_DEVICE_TEST_CHECKLIST.md` and `docs/FRIENDS_BETA_DEVICE_CHECKLIST.md`.

---

## [Ascension 3.0 — Phase 5.8 Stage C: Priority 3D Exercise Expansion (`v2.1.4-beta`, 50/96 Animated)] (2026-12-08)
### Added & Upgraded (Stage C Scope Only — Stages D & E Explicitly Tracked Pending)
- **23 New Animated Upper-Body 3D Exercises (`app/src/main/assets/models/`, `res/drawable-nodpi/`)**: Expanded animated 3D coverage from **27 / 96** to **50 / 96** while preserving all 6 original Phase 4 pilot GLBs byte-for-byte and all 21 Stage B GLBs intact (`4,719,796` B). Generated & structurally validated all 23 Stage C exercises (`push_up`, `incline_push_up`, `flat_db_bench_press`, `barbell_bench_press`, `band_chest_press`, `chest_dips`, `pull_up`, `assisted_pull_up`, `inverted_row`, `single_arm_db_row`, `barbell_bent_over_row`, `band_seated_row`, `band_lat_pulldown`, `straight_arm_cable_pulldown`, `standing_barbell_ohp`, `arnold_db_press`, `pike_push_up`, `cable_face_pull`, `band_pull_apart`, `bent_over_db_rear_delt_fly`, `ez_bar_bicep_curl`, `cable_bicep_curl`, `band_bicep_curl`) with unique animation clips (`sharedAnimationFrom == null`, `+4,099,556` B / `+3.91 MiB` raw GLBs -> `8.41 MiB` total; `+350,028` B / `+341.8 KiB` for 23 `240×150` thumbnails -> `730.8 KiB` total).
- **Dynamic Elastic Band & Steel Cable Stretch Pipeline (`build_pilot_assets.py`, `equipment_library.py`, `validate_3d_assets.py`, `stage_c_recipes.py`, `build_stage_c_library.py`)**: Added `FramePose.extra_node_scales`, `MAT_EQ_BAND`, `MAT_EQ_CABLE`, `align_segment_transform()`, 9 new Stage C modular equipment builders (flat bench, bench press rack, parallel dip station, pull-up rig, assisted pull-up frame + moving knee-pad sled, inverted row rack, band anchor post, dynamic elastic band segment, straight cable bar), and glTF `"scale"` finite/positive/loop-continuity validation across 8 dynamic band/cable exercises.
- **Contact Sheets & 5-Frame Rep Trajectory Previews (`render_contact_sheets.py`, `docs/previews/`)**: Generated & visually inspected 3 Stage C Front/Side/Rear contact sheets (`stage_c_contact_sheet_{1,2,3}.png`) and 2 five-frame rep trajectory strips (`stage_c_trajectory_preview_{1,2}.png` at `u = 0.00..0.96`); caught and fixed 4 visual defects (`band_pull_apart` sternum clearance, `cable_face_pull` temple rope alignment & yaw, `band_bicep_curl` palm handle seating, `standing_barbell_ohp` overhead headroom) before final packaging.
- **Four Strictly Separated Verification Flags (`Exercise3DModels.kt`, `exercise_3d_manifest.json` schema `5.8-stage-c`)**: Tracked `structurallyValidated` (`50/50`), `visualPreviewReviewed` (`50/50`), `deviceRenderedVerified` (`0/50`), and `techniqueValidated` (`0/50`) independently across all 96 exercises, keeping the remaining **46** exercises (`25` `PENDING_STAGE_D` + `21` `PENDING_STAGE_E`) explicitly pending with honest `"Instructional Guide (No 3D Model Yet)"` fallback.
- **Version Bump & Preservation (`app/build.gradle.kts`)**: Incremented `versionCode` `6 -> 7` and `versionName` `"2.1.3-beta" -> "2.1.4-beta"` preserving `applicationId`, `namespace`, signing certificate, Room v5 (53 tables), 31 routes, and 12 widgets.
- **Testing, Documentation & Source Export**: Added `Phase58StageC3DExpansionTest.kt` (7 new Robolectric tests including bounded `8 MiB` lazy LRU eviction across all 50 models), updated 7 regression test suites and 13 documentation files (including Stage D Implementation Readiness Report in `docs/PHASE_5_8_3D_EXPANSION.md`), and exported sanitized archive `exports/Project_Beast_Mode_v2.1.4-beta_StageC_source.zip`.

### Verified Metrics
- **Automated Tests**: **206 / 206 passing** across **33** suites (0 failures, 0 errors, 0 skipped).
- **Android Lint**: **0 errors**, **153 warnings** (0 new warnings).
- **Debug Beta APK**: `app/build/outputs/apk/debug/app-debug.apk` — **107.68 MiB** (`112,915,316` bytes; `+1.64 MiB` delta vs `v2.1.3-beta`), SHA-256 `6365ca8060484727a9fd97813e29d3a803490f236f756226c9154906ec31713a`.
- **Signing Cert SHA-256**: `85:33:9C:70:BC:B3:D3:A8:78:2C:0B:2B:69:11:85:9A:2D:A0:63:5A:B3:2D:FE:4B:56:9C:ED:2D:5E:10:F4:72` (identical).
- **Physical Device Verification**: **NOT TESTED** — awaiting manual GPU & visual inspection via `docs/3D_DEVICE_TEST_CHECKLIST.md`.

---

## [Ascension 3.0 — Phase 5.8 Stage A & Stage B: 27-Exercise Animated 3D Library & 96-Exercise Manifest (`v2.1.3-beta`)] (2026-12-07)
### Added & Upgraded (Stage A & Stage B Scope Only — Stages C–E Explicitly Tracked Pending)
- **Reusable Procedural 3D Pipeline (`scripts/ascension_3d_pipeline/`)**: Upgraded `anatomical_rig.py` with shared 21-joint `neutral`/`masculine`/`feminine` build profiles, `obliques` overlay zone, and refined pectoral/shorts geometry; expanded `equipment_library.py` with 18 modular PBR machine/cable/bench/barbell builders; created `stage_b_recipes.py` (21 unique 2-bone IK recipes, zero false animation reuse), `validate_3d_assets.py`, `build_stage_ab_library.py`, and pure-Python multi-angle contact-sheet renderer `render_contact_sheets.py`.
- **All 27 Original Library Exercises Animated (`app/src/main/assets/models/`, `res/drawable-nodpi/`)**: Preserved all 6 original Phase 4 pilot `.glb` binaries and PNG thumbnails byte-for-byte intact and generated + structurally validated all 21 remaining original exercises (`4,719,796` B / `4.50 MiB` total raw GLBs; `398,357` B / `389.0 KiB` for 27 `240x150` thumbnails).
- **Machine-Readable 96-Exercise Manifest (`app/src/main/assets/models/exercise_3d_manifest.json`)**: Tracks all 96 exercises 1-to-1 with Room `BeastSeedData` (`6` `COMPLETED_PILOT`, `21` `COMPLETED_STAGE_B`, `23` `PENDING_STAGE_C`, `25` `PENDING_STAGE_D`, `21` `PENDING_STAGE_E`) with explicit structural vs hardware/clinical validation disclosures.
- **Visual Verification Contact Sheets (`docs/previews/`)**: Generated & inspected Front (`0°`), Side (`90°`), and Rear (`180°`) sheets (`stage_ab_contact_sheet_{1,2,3}.png`) and 3-profile comparison (`anatomy_proportions_comparison.png`); caught and resolved 3 visual geometry clearance issues prior to packaging.
- **Independent Runtime Anatomical Model Frame (`Exercise3DModels.kt`, `AscensionGraphicsPreferences.kt`, `FilamentExerciseViewport.kt`, `FullscreenExercise3DDialog.kt`, `AscensionExercise3DCard.kt`)**: Added accessible 48dp **Neutral / Masculine / Feminine** selector independent of profile gender, applied non-destructively on `joint_spine_upper`/`joint_pelvis` with child-joint inverse compensation (zero GLB duplication, zero Room migration) while preserving Filament 1.56.0 single-owner lifecycle and single-flight loading.
- **Version Bump & Preservation (`app/build.gradle.kts`)**: Incremented `versionCode` `5 -> 6` and `versionName` `"2.1.2-beta" -> "2.1.3-beta"` preserving `applicationId`, `namespace`, signing certificate, Room v5 (53 tables), 31 routes, and 12 widgets.
- **Documentation & Testing**: Added `Phase583DLibraryStageABTest.kt` (8 new JVM/Robolectric suites checks), 5 new Phase 5.8 docs (`PHASE_5_8_3D_EXPANSION.md`, `3D_ASSET_MANIFEST.md`, `3D_GENERATION_PIPELINE.md`, `3D_ANIMATION_QUALITY_REPORT.md`, `3D_DEVICE_TEST_CHECKLIST.md`), and sanitized source archive `exports/Project_Beast_Mode_v2.1.3-beta_StageAB_source.zip`.

### Verified Metrics
- **Automated Tests**: **199 / 199 passing** across **32** suites (0 failures, 0 errors, 0 skipped).
- **Android Lint**: **0 errors**, **153 warnings** (0 new warnings).
- **Debug Beta APK**: `app/build/outputs/apk/debug/app-debug.apk` — **106.05 MiB** (`111,198,471` bytes; `+1.43 MiB` delta vs `v2.1.2-beta`), SHA-256 `870c7433895d4e6d07b4eb3144a7b0491932eeb116fc2e265b55f35c09cabb80`.
- **Signing Cert SHA-256**: `85:33:9C:70:BC:B3:D3:A8:78:2C:0B:2B:69:11:85:9A:2D:A0:63:5A:B3:2D:FE:4B:56:9C:ED:2D:5E:10:F4:72` (identical).
- **Physical Device Verification**: **NOT TESTED** — awaiting manual GPU & visual inspection via `docs/3D_DEVICE_TEST_CHECKLIST.md`.

---

## [Ascension 3.0 — Phase 5.7.1 Startup & Onboarding Heading Visibility Hotfix (`v2.1.2-beta`)] (2026-12-07)
### Root Causes Identified (from Physical-Device Report)
1. **Missing `LocalContentColor` Provider & Root `Surface` (`Theme.kt`, `MainActivity.kt`, `OnboardingScreen.kt`)**: Material 3's `MaterialTheme` does not set `LocalContentColor` (defaulting to `Color.Black` `#000000`). Because `BeastModeTheme` did not provide `LocalContentColor provides spec.scheme.onBackground`, `MainActivity` did not wrap `BeastModeAppRoot` in a root `Surface`, and `OnboardingScreen` rendered inside a raw `Column` on Obsidian (`#08090D`), every uncolored onboarding heading and subheading rendered as pure black `#000000` on `#08090D` (~1.02:1 contrast — invisible).
2. **Onboarding Scroll Carryover Across Steps (`OnboardingScreen.kt`)**: Shared `rememberScrollState()` did not reset to `0` when advancing between Steps `0..4`, causing headings on subsequent steps to start scrolled off the top of the viewport.
3. **Unstyled Cold-Start Window & Edge-to-Edge System Bar Contrast (`themes.xml`, `MainActivity.kt`)**: `Theme.MyApplication` lacked dark `android:windowBackground`, `!state.isReady` rendered a bare `CircularProgressIndicator` with no heading, and `enableEdgeToEdge()` did not synchronize `SystemBarStyle` with `state.settings.darkTheme`.
4. **Missing M3 `surfaceContainer*` Tokens, Card `contentColor`, & Home Entrance Reveal (`Theme.kt`, `BeastComponents.kt`, `AscensionDesignComponents.kt`, `HomeDashboardSections.kt`, `ActiveWorkoutScreen.kt`)**: Omitted M3 `surfaceContainer*` roles affected `AlertDialog` contrast (including Daily Splash), `BeastCard`/`AscensionSurfaceCard` omitted explicit `contentColor`, `ActiveWorkoutScreen` omitted status/navigation bar insets, and `AscensionStaggeredReveal` previously gated hero sections behind `AnimatedVisibility(visible = false)`.

### Fixed
- Provided `LocalContentColor provides spec.scheme.onBackground` and full M3 `surfaceContainerLowest..Highest` roles across all 7 themes in Dark and Light modes in `BeastModeTheme`.
- Wrapped `BeastModeAppRoot` and `OnboardingScreen` in themed `Surface` containers, synchronized `enableEdgeToEdge` `SystemBarStyle` with `darkTheme`, styled `themes.xml` with Obsidian `#08090D` window chrome, and added a branded `BeastStartupLoadingScreen` heading (`PROJECT BEAST MODE`).
- Added explicit high-contrast heading colors, `semantics { heading() }`, `testTag`s, responsive tablet width (`widthIn(max = 640.dp)`), and `LaunchedEffect(step) { scrollState.scrollTo(0) }` across all 5 `OnboardingScreen` steps.
- Added explicit `contentColor = textPrimary` on `BeastCard` & `AscensionSurfaceCard`, explicit heading colors on Daily Splash, Biometric Lock, `AscensionScreenScaffold`, `AscensionSubScreenScaffold`, `NutritionScreen`, `ProgressScreen`, `CoachScreen`, `MuscleMapScreen`, `LifestyleScreens`, and `ActiveWorkoutComponents`, plus `statusBarsPadding()` + `navigationBarsPadding()` on `ActiveWorkoutScreen`.
- Hardened `AscensionStaggeredReveal` so Home Dashboard headings and hero cards always compose immediately at visible opacity (`alpha >= 0.92f -> 1f`).
- Incremented `versionCode` `4 -> 5` and `versionName` `"2.1.1-beta" -> "2.1.2-beta"` while preserving `applicationId`, `namespace`, signing key, Room v5 (53 tables), 96 exercises, 10 God Ascension portraits, Goddess/Neutral portraits, and 6 animated 3D pilots.

### Verified Metrics
- **Automated Tests**: **191 / 191 passing** across **31** suites (including 12 new `Phase571HeadingVisibilityRobolectricTest` UI/contrast/viewport/font-scale tests; 0 failures, 0 errors, 0 skipped).
- **Android Lint**: **0 errors**, **153 warnings**.
- **Debug Beta APK**: `app/build/outputs/apk/debug/app-debug.apk` — **104.61 MiB** (`109,695,191` bytes), SHA-256 `56a8a77e30ea5f60bf83b7cea404281c0cbe80daca8c4f05c34b6908d9831f01`.
- **Physical Device Verification**: **AWAITING MANUAL RETEST** on physical Android hardware (`PD-BUG-01` logged in `docs/PHYSICAL_DEVICE_TEST_REPORT.md`).

---

## [Ascension 3.0 — Phase 5.7 Beta Release Checkpoint & Device Acceptance (`v2.1.1-beta`)] (2026-12-07)
### Added & Hardened
- **In-Place Beta Release Bump (`app/build.gradle.kts`)**: Incremented `versionCode` `3 -> 4` and `versionName` `"2.1" -> "2.1.1-beta"` while strictly preserving `applicationId = "com.aistudio.beastmode.gkpxqv"`, `namespace = "com.example"`, `minSdk = 24`, `targetSdk = 36`, and `debugConfig` signing certificate continuity (`SHA-256: 85:33:9C:70:BC:B3:D3:A8:78:2C:0B:2B:69:11:85:9A:2D:A0:63:5A:B3:2D:FE:4B:56:9C:ED:2D:5E:10:F4:72`).
- **Cloud Auto-Backup Hardening (`backup_rules.xml`, `data_extraction_rules.xml`)**: Added `<exclude domain="sharedpref" path="." />` alongside existing database, progress photo, vision board, and InBody photo exclusions to prevent unintended Android cloud Auto-Backup restoration on clean installs.
- **Clean-Install & Release Checkpoint Verification (`Phase57ReleaseCheckpointRobolectricTest.kt`)**: Added 5 automated Robolectric checks covering beta package/version metadata, fresh-install neutrality (zero owner metrics, 0 XP/logs, AI OFF, Women's Health OFF, 96 exercises), zero prohibited/unnecessary permissions, Android cloud Auto-Backup XML exclusions, and independent synthetic male/female onboarding profiles.
- **Sanitized Source Export & GitHub Recovery**: Prepared a secret-scrubbed source archive (`exports/Project_Beast_Mode_v2.1.1-beta_source.zip`) excluding signing keystores, Firebase configs, `.env`, and build caches; verified read-only GitHub state (`216f2cbf20a1c50b5cf11880b294346bc25d81bf` — Phase 5 Stage C) and documented safe local recovery instructions (`docs/SOURCE_RECOVERY_GUIDE.md`).
- **Release & Device Acceptance Documentation**: Created `docs/BETA_RELEASE_NOTES.md`, `docs/RELEASE_MANIFEST.md`, `docs/PHYSICAL_DEVICE_TEST_REPORT.md` (32 hardware cases marked `NOT TESTED`), `docs/SOURCE_RECOVERY_GUIDE.md`, and `docs/FONT_LICENSES.md`, and expanded `docs/FRIENDS_BETA_DEVICE_CHECKLIST.md` into a non-technical 5-section tester guide.

### Verified Metrics
- **Automated Tests**: **179 / 179 passing** across **30** suites (0 failures, 0 errors, 0 skipped).
- **Android Lint**: **0 errors**, **153 warnings**.
- **Debug Beta APK**: `app/build/outputs/apk/debug/app-debug.apk` — **104.61 MiB** (`109,695,155` bytes), SHA-256 `06ea08fb38604533760596cbc53c288f70b946278bc551abc6a587987ff6dc9a`.
- **Physical Device Verification**: **NOT TESTED** — awaiting owner physical-device execution before any friends distribution.

---

## [Ascension 3.0 — Phase 5.6 Friends Beta Readiness, Personalization Audit & Security Hardening] (2026-12-07)
### Added & Hardened
- **Authenticated Encrypted Backups (`EncryptedBackupCrypto.kt`, `BackupExportManager.kt`)**: Added password-protected **AES-256-GCM + PBKDF2-HMAC-SHA256 (210,000 iterations)** encrypted backup export & atomic Room restore with 16-byte random salt, 12-byte random IV, 128-bit GCM tag, AAD header binding, in-memory GZIP (zero plaintext temp files), auto-detection on import, and atomic rollback on wrong password or tampering.
- **Default-Exclude Sensitive Health Exports**: Changed ordinary JSON/ZIP and encrypted backup defaults to `includeSensitiveWomensHealth = false` unless explicitly opted in.
- **Universal Exercise Library Expansion (`UniversalExerciseCatalog.kt`, 27 → 96 exercises)**: Added 69 unique exercises across Chest, Back, Shoulders, Arms, Glutes, Quads, Hamstrings, Calves, Core, Full-Body, Mobility, and Conditioning spanning Bodyweight, Dumbbells, Barbell, Cables, Machines, and Resistance Bands—preserving all 27 original IDs and 6 animated 3D pilots with zero Room schema migration and explicit *"Instructional Guide (No 3D Model Yet)"* badges in `TrainExerciseDetailSheet`.
- **Bespoke Goddess & Neutral Hero Artwork**: Generated and wired `img_goddess_ascension_hero.jpg` and `img_neutral_warrior_hero.jpg` in `drawable-nodpi/` via `CharacterEvolutionAssetManifest`, preserving all 10 approved Stage B God Ascension portraits.
- **Personalization Engine & Fresh-Install Hardening**: Eliminated residual owner defaults (`97.0`, `110,105,100,97`, `2500`, `110–150g`) from `FitnessGoalsEntity`, `UserProfileEntity`, and `BeastSeedData`; disclosed unvalidated `-78` midpoint for `UNSPECIFIED`; surfaced TDEE/calorie uncertainty ranges & input sanitization warnings; blocked automatic calorie prescriptions for all three maternal flags (Pregnancy, Breastfeeding, Postpartum); protected manual macro targets (`preserveManualTargets` switch + `saveManualNutritionGoals`).
- **Women's Health Clinical Safety Upgrades**: Added historical cycle & symptom editing in place, concerning-symptom red-flag clinical alert card (`evaluateConcerningSymptoms`), strengthened non-contraception/non-ovulation disclaimer, clinician-cleared-only maternal phrasing, private cycle reminder toggle, and honest UI disclosures for Biometric Lock and prior exports.
- **Lightweight Local Friends Beta Feedback (`BetaFeedbackBuilder.kt`)**: Added Settings feedback builder sharing plain-text reports and sanitized app diagnostics via Android Share Sheet (zero automatic upload, zero personal health/menstrual/photo/AI/credential data).
- **Stability & Lint Cleanup**: Guarded `BeastWidgetUpdater.schedulePeriodicRefresh()` against uninitialized WorkManager contexts; eliminated 20 genuine lint warnings (`173 → 153`) with zero `@Suppress` hacks (`RedundantLabel`, unused template `colors.xml`, `DefaultLocale`, `ApplySharedPref`, `UseKtx`).
- **Testing & Documentation**: Added 16 new JVM & Robolectric tests (`Phase56FriendsBetaUnitTest`, `Phase56SecurityAndUiRobolectricTest`) and 4 new Phase 5.6 docs (`PHASE_5_6_AUDIT.md`, `FRIENDS_BETA_DEVICE_CHECKLIST.md`, `EXERCISE_LIBRARY.md`, `BACKUP_SECURITY.md`).

### Verified Metrics
- **Automated Tests**: **174 / 174 passing** across **29** suites (0 failures, 0 errors, 0 skipped).
- **Android Lint**: **0 errors**, **153 warnings**.
- **Debug APK**: `app/build/outputs/apk/debug/app-debug.apk` — **105.12 MiB** (`110,221,677` bytes).
- **Physical Device Verification**: Pending manual run of `docs/FRIENDS_BETA_DEVICE_CHECKLIST.md` before distribution.

---

## [Ascension 3.0 — Phase 5.5 Universal Personalization] (2026-12-07)
### Added
- **Room Database v5 (53 tables)**: Added 5 normalized entities (`user_personalization_profiles`, `nutrition_target_history`, `menstrual_cycles`, `wellness_symptom_logs`, `womens_wellness_preferences`) with explicit non-destructive `MIGRATION_4_5`.
- **Universal Onboarding (`OnboardingScreen.kt`)**: Replaced hardcoded personal owner defaults (`190 cm`, `97 kg`, `2500 kcal`, `110–150g`) with blank-by-default universal setup, gender-identity vs physiological-equation separation, 7 transformation paths, 3 character styles, live Mifflin–St Jeor preview, safety guardrails, and opt-in Goddess Health switch (OFF by default).
- **Deterministic Engines**:
  - `PersonalizationEngine.kt`: Mifflin–St Jeor BMR (`MALE`/`FEMALE`/`UNSPECIFIED` midpoint), TDEE, BMI with muscle-mass disclaimer, adult (`<18`) & clinical safety guardrails, safe calorie floors, reference-weight protein scaling, hydration, fibre, dynamic milestones, and user-confirmed progress calibration.
  - `PersonalizedWorkoutGenerator.kt`: Adapts 27-exercise catalog across 2–6 days/week, Gym/Home/Hybrid equipment, 7 paths, muscle priorities, injury filters, and pregnancy/postpartum safety adaptations.
  - `PersonalizedNutritionEngine.kt`: Filters foods & meal templates by diet (`Vegetarian`, `Eggetarian`, `Non-Veg`, `Vegan`, `Other`) and strict allergy exclusions (`Dairy`, `Soy`, `Nuts`, `Egg`, `Gluten`, `Seafood`), budget-aware protein-gap closers, daily blueprints, and raw↔cooked conversions.
  - `WomensHealthEngine.kt`: Opt-in cycle analysis, irregular-cycle wider uncertainty windows, strictly symptom-driven training readiness (never phase-only restrictions), mandatory non-contraception/non-diagnostic disclaimers, 5 women's nutrition topics, condition support guides, and water-fluctuation reassurance.
- **New Screens & Navigation (31 routes total)**:
  - `PersonalizationCenterScreen.kt` (`BeastRoute.PERSONALIZATION`)
  - `GoddessHealthScreen.kt` (`BeastRoute.WOMENS_HEALTH`)
  - Updated `AscensionModuleCatalog` (25 secondary modules across 7 categories) and `SettingsScreen` quick-access card.
- **Inclusive Character Evolution**: Added `CharacterAppearanceStyle` (`GOD_ASCENSION`, `GODDESS_ASCENSION`, `NEUTRAL_WARRIOR`) with equal XP thresholds across ranks 0..9 and interactive selector in `CharacterEvolutionScreen`.
- **Privacy, Backup v5 & Coach Personalization**:
  - Upgraded `BackupExportManager` to `BACKUP_SCHEMA_VERSION = 5` with v1–v4 restore compatibility, sensitive health data export warning dialog, `includeSensitiveWomensHealth` exclude toggle, and one-tap deletion.
  - Updated `BeastCoachEngine` so offline replies respect diet & allergies and Gemini prompts strictly exclude menstrual/reproductive wellness data unless separately consented.
  - Verified all 12 widgets exclude menstrual/reproductive data and display style-localized rank titles.
- **Testing**: Added 22 new JVM & Robolectric tests (`Phase55PersonalizationUnitTest`, `Phase55MigrationAndUiRobolectricTest`) covering 12 synthetic user profiles, Room v4→v5 migration, backup privacy, widget isolation, and Compose screens.

### Verified Metrics
- **Automated Tests**: 158 / 158 passing (0 failures, 0 skipped).
- **Android Lint**: 0 errors, 173 warnings.
- **Debug APK**: `app/build/outputs/apk/debug/app-debug.apk` — 103.55 MiB (108,579,453 bytes).

---

## [Ascension 3.0 — Phase 5 Stage D Final RPG Polish & Regression] (2026-12-06)
### Changed & Fixed
- Migrated 22 density-independent character/trophy/emblem bitmaps into `res/drawable-nodpi/` (reducing APK bloat by ~3.7 MiB and eliminating unnecessary runtime scaling).
- De-duplicated Home active-workout CTA when the top active-workout banner is visible and added paused-timer banner state parity.
- Separated preview-mode vs genuine earned wording in `AscensionRankUpCeremony`.
- Verified accessibility scaling (`fontScale` + narrow `320dp` layout) across light and dark modes.
- Cleaned up Kotlin compiler redundant null-check warnings in `HomeHeroAndMissionSection.kt`.
- Verified at **136 / 136 passing tests**, 0 lint errors prior to Phase 5.5.

---

## [Ascension 3.0 — Phase 5 Stages A, B & C] (2026-12-05 – 2026-12-06)
- **Stage A**: Character Command Centre, Obsidian & Gold Ascension 3.0 theme, approved Initiate hero artwork. (103/103 tests)
- **Stage B**: 10-rank character evolution illustrations, Cinematic Ascension Path, Rank-Up Ceremony. (115/115 tests)
- **Stage C**: Hall of Legends, Quest Command Centre, 5 trophy rarity medallion artworks, Premium Loadout & RPG feedback. (127/127 tests)

---

## [Ascension 3.0 — Phase 4, 4.1 & 4.1.1] (2026-12-04 – 2026-12-05)
- Integrated Filament 1.56.0 3D exercise engine with 6 animated GLB pilots.
- Fixed native SIGSEGV renderer crash with single-owner lifecycle and SwapChain detachment/flush before disposal.
- Implemented single-flight asset loading preventing duplicate async GLB requests per session. (95/95 tests)

---

## [Ascension 2.0 / 3.0 — Phases 1–3]
- Complete offline-first fitness OS: Room v4 (48 tables), 29 routes, 27 exercises, Indian household nutrition & INR budget engine, Cult Command Centre, 12 Android widgets, Health Connect sync, and optional Firebase AI Logic Coach. (68/68 tests)
