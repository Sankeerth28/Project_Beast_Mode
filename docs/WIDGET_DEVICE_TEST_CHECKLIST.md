# Physical-Device & Android Launcher Verification Checklist (Phase 6.1)

> **HONEST VERIFICATION STATUS**: All automated JVM/Robolectric unit tests, Room migrations, Backup v6 checks, lint checks, and debug APK compilation have passed in CI/container (`257/257` tests across `41` suites, `0` lint errors, `v2.2.1-beta` / `versionCode = 11`). **Physical Android device rendering, home-screen launcher widget placement, real microphone voice recognition, live camera/OCR capture, biometric hardware prompts, and live Firebase AI Logic network round-trips are `NOT TESTED` in this cloud container (no ADB/emulator access) and MUST be executed on physical hardware before public release.**

---

## 1. Native Android Widgets (15 Widgets) — `NOT TESTED ON DEVICE`
- [ ] Long-press Android home screen → Widgets → **Project Beast Mode** shows all **15** widgets with clean previews.
- [ ] **Live Interactive Workout Widget (12-Step Lifecycle)**:
  - [ ] Idle mode shows today's workout title and `START` button (or `OPEN SAFETY GUIDANCE` when Pregnancy / Postpartum / Medical Supervision is active).
  - [ ] Tapping `START` starts active draft session and switches widget into live set mode showing previous performance (`Last ...`) and load-type format (`KG`/`LB`/`BW`/`TIMED`/`DIST`).
  - [ ] Tapping `-W` / `+W` increments by configured `1.25 / 2.5 / 5.0 kg` (or `LB`) and updates display immediately.
  - [ ] Tapping `-R` / `+R` adjusts reps/seconds/distance cleanly.
  - [ ] Tapping `LOG SET` records set, starts rest timer, updates set count, and posts/updates ongoing workout notification.
  - [ ] Tapping `UNDO` reverts last set cleanly and clears active rest timer.
  - [ ] Tapping `NEXT` advances exercise; `PAUSE` toggles pause state without inflating elapsed time after app background/kill; `FINISH` opens confirmed finish sheet and stays idempotent on double-tap.
  - [ ] Resizing widget (`4×2` ↔ `4×3`) via launcher triggers `onAppWidgetOptionsChanged` without clipping.
- [ ] **Fuel Command Nutrition Widget**:
  - [ ] Displays kcal/protein progress (or safe masked mode when `widgetPrivacyHideNutrition`, `ED_SUPPORT`, or `age < 18` is active).
  - [ ] `AI LOG` opens `QuickLogActivity` in `AI_MEAL`; `VOICE` opens `VOICE_MEAL`; `REPEAT` repeats last meal; `UNDO` reverts meal + side water + dependent habits/XP cleanly.
- [ ] **Hydration, Supplements, Recovery & Command Centre Read-Only Mode**:
  - [ ] With `Widget Quick Actions` ON: Hydration `+100/+250/+500/+Bottle/UNDO`, Supplements `LOG/UNDO`, Recovery `REST DAY/UNDO`, and Command Centre work directly.
  - [ ] With `Widget Quick Actions` OFF (Read-Only Mode): verify direct write buttons disappear on Hydration, Supplements, Recovery, and Command Centre routes to Quick Log instead of writing directly.
- [ ] **Discipline, Body, Rank, Transformation, Motivation, and 4 Cult Widgets**:
  - [ ] Verify crisp typography, contrast, touch target spacing, and deep-link navigation on at least two launchers (Pixel Launcher + Samsung One UI / MIUI).
  - [ ] Verify zero menstrual/cycle strings appear anywhere on any widget even when Women's Health module is enabled with active logs.

---

## 2. Ongoing Active Workout Notification — `NOT TESTED ON DEVICE`
- [ ] Start workout → verify ongoing notification displays exercise name, weight/reps, and 3 action buttons (`Log Set`, `Pause/Resume`, `Next`).
- [ ] Tap `Log Set` from notification shade → verify Room updates and both notification + widget reflect the next set.
- [ ] Finish workout → verify ongoing notification dismisses automatically.

---

## 3. Universal Quick Log, Voice, Share Sheet & Biometric Gate — `NOT TESTED ON DEVICE`
- [ ] Long-press app icon → verify all 4 static app shortcuts (`AI Meal Log`, `Voice Log`, `Instant Command`, `+250ml Water`).
- [ ] Share plain text (e.g., `"2 boiled eggs and 1 katori dal"`) from WhatsApp/Notes to Project Beast Mode → opens `QuickLogActivity` with parsed preview, inline `g`/`kcal`/`P` edit fields, and missing-portion clarification chips when quantities are omitted.
- [ ] Share a meal photo from Gallery to Project Beast Mode → opens `QuickLogActivity` photo flow (respects opt-in consent gate).
- [ ] Voice button → launches Android `RecognizerIntent` and populates multi-item meal review without requesting `RECORD_AUDIO`.
- [ ] Barcode / Label OCR → scans packaged food label via ML Kit and extracts macros cleanly.
- [ ] Enable `Biometric Lock` + `Require Unlock for Sensitive Quick Log` → tapping Body / Journal / Expense Quick Log shows lock gate immediately with **zero** pre-unlock flash of sensitive content.

---

## 4. Optional Firebase AI Logic, Backup v6 & Upgrade Integrity — `NOT TESTED ON DEVICE`
- [ ] Install `v2.2.1-beta` (`versionCode 11`) directly over `v2.1.6-beta` (`versionCode 9`) or `v2.2.0-beta` (`versionCode 10`) → verify Room `MIGRATION_5_6` preserves all existing workouts, meals, measurements, XP, portraits, and settings.
- [ ] Export Backup v6 (plain & AES-256-GCM encrypted) → verify `savedMealCombos` and `packagedFoodBarcodes` survive restore, and verify an older v5 backup still restores cleanly.
- [ ] Verify AI Text & AI Photo default OFF on fresh install and honest Google/Firebase external data-handling disclosure displays in Settings.
- [ ] Opt in to AI Text & AI Photo on a device with internet → verify Gemini (`gemini-4-hydrogen` / `gemini-3.5-flash-lite`) structured JSON preview appears with uncertainty range, daily quota increments, and offline fallback activates cleanly in Airplane Mode.
