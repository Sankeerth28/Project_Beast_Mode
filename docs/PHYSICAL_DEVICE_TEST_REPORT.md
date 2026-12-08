# PROJECT BEAST MODE — Physical-Device Acceptance Test Report

**Target Release:** `v2.1.6-beta` (`versionCode = 9`, Phase 5.9.1 Residual Corrections & Complete User Journey Verification)  
**Application ID:** `com.aistudio.beastmode.gkpxqv`  
**APK Path:** `app/build/outputs/apk/debug/app-debug.apk` (`109.82 MiB` / `115,153,067` bytes)  
**APK SHA-256:** `fb2b7b333e9b5cd34f9a1816ef4df8e41926528ae5d722e6c2a3ed3ac5ec125d`  
**Signing Certificate SHA-256:** `85:33:9C:70:BC:B3:D3:A8:78:2C:0B:2B:69:11:85:9A:2D:A0:63:5A:B3:2D:FE:4B:56:9C:ED:2D:5E:10:F4:72`  
**Overall Execution Status:** **1 PHYSICAL-DEVICE BUG LOGGED (`PD-BUG-01` — AWAITING MANUAL RETEST IN `v2.1.6-beta`)**; **0 of 32** full checklist cases signed off on physical hardware. Also pair with `docs/3D_DEVICE_TEST_CHECKLIST.md` (`0 of 50` 3D exercises verified on physical GPU).

---

## Reported Physical-Device Findings

| Bug ID | Reported On Build | Severity | Reported Issue | Root Cause Confirmed in Code | Fix Applied In | Retest Status |
|---|---|---|---|---|---|---|
| `PD-BUG-01` | `v2.1.1-beta` (`code 4`) | `P1 Major` | Headings not visible when initially entering the app (startup / onboarding). | 1) `BeastModeTheme` omitted `LocalContentColor`, `MainActivity` lacked a root `Surface`, and `OnboardingScreen` rendered inside a raw `Column`, leaving uncolored headings pure black (`#000000`) on Obsidian (`#08090D`, ~1.02:1 contrast). 2) `OnboardingScreen` did not reset `scrollState` between steps, scrolling next-step headings off-screen. 3) Unstyled `themes.xml` cold-start window, bare `!state.isReady` spinner without heading, missing M3 `surfaceContainer*` dialog roles, missing `ActiveWorkoutScreen` system insets, and `AnimatedVisibility(visible = false)` gate in `AscensionStaggeredReveal`. | `v2.1.2-beta` (`versionCode = 5`) | **AWAITING MANUAL RETEST** (do not mark resolved until verified on physical phone) |

---

## Execution Instructions
- Follow the detailed step-by-step guide in `docs/FRIENDS_BETA_DEVICE_CHECKLIST.md`.
- Fill in **Device Model**, **Android Version**, **Actual Result**, **Pass / Fail**, and any **Bug Description / Severity / Retest Status** as you test each case on real Android hardware.
- **Severity Scale:** `P0 Blocker` (crash/data loss/privacy leak) | `P1 Major` (broken core workflow) | `P2 Minor` (visual/ergonomic glitch) | `P3 Cosmetic`.
- **NEVER** run `BS-04` (destructive restore) on the owner's primary device containing real fitness history.

---

## Section 1: Existing Installation (Owner In-Place Upgrade)

| Test ID | Device Model | Android Version | Test Procedure | Expected Result | Actual Result | Pass / Fail | Bug Description | Severity | Retest Status |
|---|---|---|---|---|---|---|---|---|---|
| `EX-01` | _TBD_ | _TBD_ | Create pre-upgrade backup in existing app and record XP, rank, workouts, weight, and meals. | Backup saves cleanly; baseline counts recorded safely offline. | _Pending_ | **NOT TESTED** | _None_ | _N/A_ | **NOT TESTED** |
| `EX-02` | _TBD_ | _TBD_ | Install `v2.1.1-beta` (`versionCode = 4`) APK directly over existing install without uninstalling. | Android offers in-place Update with matching signature; no uninstall needed. | _Pending_ | **NOT TESTED** | _None_ | _N/A_ | **NOT TESTED** |
| `EX-03` | _TBD_ | _TBD_ | Launch updated app and inspect Home, Train, Fuel, Progress, Photos, and Settings. | Room migrates non-destructively; all XP, achievements, workouts, meals, photos, and settings match `EX-01`. | _Pending_ | **NOT TESTED** | _None_ | _N/A_ | **NOT TESTED** |
| `EX-04` | _TBD_ | _TBD_ | Open Train -> Exercise Library after upgrade. | 96 unique exercises appear with zero duplicates; prior exercise logs remain linked. | _Pending_ | **NOT TESTED** | _None_ | _N/A_ | **NOT TESTED** |
| `EX-05` | _TBD_ | _TBD_ | Open Personalization Center and toggle manual calorie/macro preservation ON, then update training days. | Existing manual calorie & protein targets remain untouched. | _Pending_ | **NOT TESTED** | _None_ | _N/A_ | **NOT TESTED** |

---

## Section 2: Fresh Installation (Clean Neutrality & Personalization)

| Test ID | Device Model | Android Version | Test Procedure | Expected Result | Actual Result | Pass / Fail | Bug Description | Severity | Retest Status |
|---|---|---|---|---|---|---|---|---|---|
| `FI-01` | _TBD_ | _TBD_ | Clean install on disposable device/profile and inspect onboarding + initial screens. | Zero owner defaults (`190`, `97.0`, `110/105/100/97`, `2500`, `110–150g`); 0 XP, 0 logs, AI OFF, Goddess Health OFF. | _Pending_ | **NOT TESTED** | _None_ | _N/A_ | **NOT TESTED** |
| `FI-02` | _TBD_ | _TBD_ | Complete onboarding with synthetic male gym non-veg profile (5d/wk). | Male Mifflin–St Jeor BMR/TDEE range & macros calculate accurately; God Ascension artwork renders. | _Pending_ | **NOT TESTED** | _None_ | _N/A_ | **NOT TESTED** |
| `FI-03` | _TBD_ | _TBD_ | Clean reinstall and complete onboarding with synthetic female home vegetarian profile (4d/wk). | Female BMR/TDEE differs appropriately from `FI-02`; bespoke Goddess Ascension hero portrait renders cleanly. | _Pending_ | **NOT TESTED** | _None_ | _N/A_ | **NOT TESTED** |
| `FI-04` | _TBD_ | _TBD_ | Select `Unspecified` equation and test safety flag (e.g., Pregnancy or Age <18) in Personalization Center. | Unvalidated `-78` midpoint & wider range disclosed; automatic calorie deficits blocked with clinician banner. | _Pending_ | **NOT TESTED** | _None_ | _N/A_ | **NOT TESTED** |
| `FI-05` | _TBD_ | _TBD_ | Compare Vegetarian vs Non-Vegetarian recommendations and add a Dairy/Nut allergy filter. | Diet & allergy exclusions remove non-matching foods cleanly across Fuel suggestions. | _Pending_ | **NOT TESTED** | _None_ | _N/A_ | **NOT TESTED** |
| `FI-06` | _TBD_ | _TBD_ | Switch equipment between Home and Full Gym in Personalization Center and inspect generated plan. | Home plan uses bodyweight/dumbbell movements; Gym plan includes cables/machines. | _Pending_ | **NOT TESTED** | _None_ | _N/A_ | **NOT TESTED** |
| `FI-07` | _TBD_ | _TBD_ | Open 5 non-3D exercises and test all 6 animated 3D pilots (inline <-> full-screen 5x each). | Non-3D shows honest *"Instructional Guide (No 3D Model Yet)"*; all 6 3D pilots animate smoothly with zero crashes. | _Pending_ | **NOT TESTED** | _None_ | _N/A_ | **NOT TESTED** |

---

## Section 3: Women's Health (Goddess Health)

| Test ID | Device Model | Android Version | Test Procedure | Expected Result | Actual Result | Pass / Fail | Bug Description | Severity | Retest Status |
|---|---|---|---|---|---|---|---|---|---|
| `WH-01` | _TBD_ | _TBD_ | Verify Goddess Health is OFF by default, enable it, read disclaimer, disable, and re-enable. | Opt-in only; mandatory non-contraception/non-ovulation/non-diagnostic disclaimer displays; toggling OFF keeps fitness data intact. | _Pending_ | **NOT TESTED** | _None_ | _N/A_ | **NOT TESTED** |
| `WH-02` | _TBD_ | _TBD_ | Log a synthetic cycle and daily symptom, then edit both saved records in place. | Records save cleanly and in-place edits update existing entries without creating duplicates. | _Pending_ | **NOT TESTED** | _None_ | _N/A_ | **NOT TESTED** |
| `WH-03` | _TBD_ | _TBD_ | Log synthetic irregular cycles (e.g., 24d and 41d spans) and review readiness guidance. | Irregularity detected with wider uncertainty window; training readiness remains symptom-driven. | _Pending_ | **NOT TESTED** | _None_ | _N/A_ | **NOT TESTED** |
| `WH-04` | _TBD_ | _TBD_ | Log severe cramps (`5/5`) or `"dizzy"` note and toggle Private Cycle Reminders. | Crimson Clinical Safety Alert card appears with medical evaluation guidance; reminders use neutral privacy phrasing. | _Pending_ | **NOT TESTED** | _None_ | _N/A_ | **NOT TESTED** |
| `WH-05` | _TBD_ | _TBD_ | Export an ordinary JSON backup with sensitive toggle left at default (OFF) and inspect file. | Exported JSON contains zero menstrual cycles, symptom logs, or women's wellness preferences. | _Pending_ | **NOT TESTED** | _None_ | _N/A_ | **NOT TESTED** |
| `WH-06` | _TBD_ | _TBD_ | Trigger one-tap Delete All Women's Health Data. | All cycle/symptom/preference entries are wiped; workouts, XP, and nutrition stay intact. | _Pending_ | **NOT TESTED** | _None_ | _N/A_ | **NOT TESTED** |

---

## Section 4: Backup & Security

| Test ID | Device Model | Android Version | Test Procedure | Expected Result | Actual Result | Pass / Fail | Bug Description | Severity | Retest Status |
|---|---|---|---|---|---|---|---|---|---|
| `BS-01` | _TBD_ | _TBD_ | Create AES-256-GCM encrypted backup (`.beastenc.json`) with strong password (`>= 8` chars) and inspect file text. | Short password rejected; `.beastenc.json` contains encrypted Base64 envelope and zero plaintext personal data. | _Pending_ | **NOT TESTED** | _None_ | _N/A_ | **NOT TESTED** |
| `BS-02` | _TBD_ | _TBD_ | Attempt restore of `.beastenc.json` using an incorrect password. | Clear error shown; existing in-app database remains completely untouched. | _Pending_ | **NOT TESTED** | _None_ | _N/A_ | **NOT TESTED** |
| `BS-03` | _TBD_ | _TBD_ | Alter 1 character in ciphertext or iterations of `.beastenc.json` and attempt restore with correct password. | GCM authentication rejects tampered file; existing in-app database remains untouched. | _Pending_ | **NOT TESTED** | _None_ | _N/A_ | **NOT TESTED** |
| `BS-04` | _TBD_ | _TBD_ | Wipe disposable test install and restore unmodified `.beastenc.json` using correct password. | All workouts, meals, XP, personalization, and opted-in cycles restore completely. | _Pending_ | **NOT TESTED** | _None_ | _N/A_ | **NOT TESTED** |
| `BS-05` | _TBD_ | _TBD_ | Enable Biometric Lock in Settings, read scope disclosure, background/close app, and reopen. | Honest UI-lock scope disclosure visible; Android biometric/PIN prompt gates entry cleanly. | _Pending_ | **NOT TESTED** | _None_ | _N/A_ | **NOT TESTED** |
| `BS-06` | _TBD_ | _TBD_ | Inspect all active Android home-screen widgets and notifications while Goddess Health has data. | Zero menstrual, cycle, or reproductive health terms appear on widgets or lock-screen notifications. | _Pending_ | **NOT TESTED** | _None_ | _N/A_ | **NOT TESTED** |

---

## Section 5: Daily Usage, Offline & Accessibility

| Test ID | Device Model | Android Version | Test Procedure | Expected Result | Actual Result | Pass / Fail | Bug Description | Severity | Retest Status |
|---|---|---|---|---|---|---|---|---|---|
| `DU-01` | _TBD_ | _TBD_ | Start workout, log 2 sets, start rest timer, lock phone / switch apps for 2+ min, return to app. | Active workout banner, logged sets, and timer state resume without data loss. | _Pending_ | **NOT TESTED** | _None_ | _N/A_ | **NOT TESTED** |
| `DU-02` | _TBD_ | _TBD_ | Turn on Airplane Mode and log workout, meal, weight, personalization edit, and 3D preview. | 100% offline functionality with zero network errors or hangs. | _Pending_ | **NOT TESTED** | _None_ | _N/A_ | **NOT TESTED** |
| `DU-03` | _TBD_ | _TBD_ | Log, edit serving size, and delete meals in Fuel screen. | Daily calories, protein, carbs, fat, fibre, and hydration totals update accurately. | _Pending_ | **NOT TESTED** | _None_ | _N/A_ | **NOT TESTED** |
| `DU-04` | _TBD_ | _TBD_ | Verify notification permission prompt and reminder toggle behavior in Settings. | Notifications deliver only when enabled and respect privacy toggles. | _Pending_ | **NOT TESTED** | _None_ | _N/A_ | **NOT TESTED** |
| `DU-05` | _TBD_ | _TBD_ | Place native Android widgets on launcher home screen (up to 12 supported widgets) and tap quick-add hydration. | Widgets render cleanly with correct theme/XP/macros; hydration tap updates database. | _Pending_ | **NOT TESTED** | _None_ | _N/A_ | **NOT TESTED** |
| `DU-06` | _TBD_ | _TBD_ | Switch character appearance across God Ascension, Goddess Ascension, and Neutral Warrior. | Art updates smoothly on Home & Character screens while XP and Rank stay identical. | _Pending_ | **NOT TESTED** | _None_ | _N/A_ | **NOT TESTED** |
| `DU-07` | _TBD_ | _TBD_ | Set Android system Font Size to Large/Largest and inspect core screens (including narrow/split-screen). | No overlapping labels or cut-off buttons; all interactive targets remain accessible. | _Pending_ | **NOT TESTED** | _None_ | _N/A_ | **NOT TESTED** |
| `DU-08` | _TBD_ | _TBD_ | Background/reopen app across screens; run Settings -> Send Friends Beta Feedback and inspect share text. | Smooth resume; feedback share sheet contains only sanitized diagnostics and zero personal health/credential data. | _Pending_ | **NOT TESTED** | _None_ | _N/A_ | **NOT TESTED** |

---

## Summary Tally

| Section | Total Cases | Passed | Failed | Not Tested |
|---|---:|---:|---:|---:|
| 1. Existing Installation | 5 | 0 | 0 | 5 |
| 2. Fresh Installation | 7 | 0 | 0 | 7 |
| 3. Women's Health | 6 | 0 | 0 | 6 |
| 4. Backup & Security | 6 | 0 | 0 | 6 |
| 5. Daily Usage | 8 | 0 | 0 | 8 |
| **TOTAL** | **32** | **0** | **0** | **32** |
