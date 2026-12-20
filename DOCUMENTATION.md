# PROJECT BEAST MODE — Application documentation

## Current review branch · 2.4.4-beta (21)

Room v9 and JSON backup v1–9 remain in use. InBody OCR and report review are local. Retaining a report image or synchronizing measurements grants no permission for external AI. Successful imports clear external grants. Coach and meal requests require live permission. Treat explicit exports as sensitive.

Workout targets are plans. Confirm actual measurements, exclude rest and check each side before saving. Warm-ups stay outside working volume and PRs. After reboot, reset interrupted running timers or enter the actual duration. Unknown load cannot support load progression.

See the [verification report](docs/PHASE_8_0_2_FINAL_REGRESSION_REPORT.md) and [device checklist](docs/PHASE_8_0_2_DEVICE_ACCEPTANCE_CHECKLIST.md). Physical acceptance is pending. GPU candidates are experimental. The separate BEAST PRIME calculator is planned only.

## Historical v2.1 guide

The following guide describes the earlier milestone. Current verification and privacy behavior are documented above.

> **Visual Previews Note:** Because the cloud build environment does not have live Android Emulator / ADB screenshot access, the four UI previews generated in this session are **illustrative UI mockups** representing the actual screens and dark obsidian / electric lime / metallic gold theme of the app. You can capture live screenshots directly from the Streaming Emulator preview or from your Android phone after installing the APK.

---

## 1. Application Overview

**PROJECT BEAST MODE — The Greek God Project (v2.1)** is a privacy-first, offline-first native Android personal transformation operating system built with **Kotlin**, **Jetpack Compose (Material 3)**, and **Room SQLite**. It unifies strength training, nutrition tracking, body composition, recovery, habit discipline, fitness budgeting, RPG-style gamification (*Ascension 2.0*), optional Gemini AI coaching, and a native **Cult.fit Companion Module (*Cult Command Centre*)** into a single private on-device application.

### Technical Identity & Compatibility
- **Platform:** Native Android (`minSdk 24` / Android 7.0+, `targetSdk 36`, `compileSdk 36`)
- **Application ID:** `com.aistudio.beastmode.gkpxqv`
- **Version:** `2.1` (`versionCode = 3`)
- **Database:** Local Room SQLite (`project_beast_mode_v1.db`, Schema `v4`, 48 tables) with explicit non-destructive migrations (`v1 → v2 → v3 → v4`)
- **Design System:** Near-black obsidian charcoal (`#0B0D10`), elevated slate cards (`#14181F`), electric lime green (`#C8FF00`) primary accents, restrained metallic gold (`#E0B84F`) highlights, and unlockable Ascension visual themes

---

## 2. Architecture & Navigation

### Primary Bottom Navigation (5 Core Tabs)
1. **Home (Command Dashboard):** Daily greeting, transformation day & phase badge, Character Rank emblem, customizable card order & visibility, active workout resume banner, Comeback Protocol alert, Cult Command Centre quick-launch strip, post-workout local gym visit confirmation card, daily missions strip, macro rings, hydration/steps, and quick-shortcut pills.
2. **Train (Training Engine):** Greek God 5-Day hypertrophy blueprint plus manual program switching, 3 workout modes (**Beast** 45–60 min, **Busy** 30 min, **Survival** 15 min), Weeks 1–2 ramp-up toggle, exercise library with custom exercise creation, workout history & labeled Est. 1RM PRs, weekly muscle-set tracker, and preferred-gym equipment alerts.
3. **Nutrition:** Indian + general food catalog, raw-vs-cooked macro conversion (preserving historical snapshots when catalog values change), reusable recipes & meal templates, calorie/protein/carbs/fat/fibre tracking, water logging, and optional opt-in AI meal photo macro estimator.
4. **Progress:** Body measurements (weight, 7-day rolling average, waist/chest/arms/shoulders), trend charts, and direct links to InBody & Progress Photos.
5. **Coach:** 100% offline rule-based evidence-based fitness coach + optional **Gemini AI Coach** (via Firebase AI Logic, disabled/opt-in by default with daily rate cap and cooldown).

### Global Quick-Add FAB (`+`)
Accessible from all primary screens for sub-10-second logging of **Water (+250/+500/+750 ml)**, **Weight**, **Steps**, **Sleep**, **Expense**, **Meal**, **Workout**, **Supplement**, **Measurement**, **Photo**, and **InBody**.

### Secondary Modules (`More` Grid Menu)
- **Cult Command Centre** & **Gym Preparation**
- **Character & Rank**, **Briefings & Missions**, **Trophy Room**, **Muscle Dev Map**, **Beast Wrapped**, **Vision Board**, **Future-Self Journal**
- **InBody & Body Comp**, **Progress Photos**, **Habits & Discipline**, **Sleep & Recovery**, **Challenges & XP**, **12–24M Roadmap**, **Finance & Budget**, **Supplements**, **Groceries & Prep**, **Corporate Schedule**, **Weekly & Monthly Reports**, **Start Here & Golden Rules**, **Settings & Privacy**, and **Backup & Restore**

---

## 3. Core Feature Modules

### A. Active Workout Tracker & Progressive Overload Engine
- **Background-Safe Timers:** Timestamp-based elapsed workout timer, pause/resume support, and timestamp-synced rest timer (`60s / 90s / 120s / 180s`) that recover accurately after backgrounding.
- **Draft Autosave:** Every set, weight, rep, RIR, and session note autosaves to Room SQLite.
- **Overload Coach:** Compares your previous two sessions + 7-day average sleep to suggest load increases, rep progression, or deload checks.
- **Mid-Session Flexibility:** Add/duplicate/delete working or warmup sets, reorder exercises, or swap exercises mid-session with zero orphan records.
- **Cult Live Context:** Displays preferred-gym equipment availability/busy alerts with 1-tap muscle-preserving swaps, plus your latest **Trainer Feedback** form cue for the current exercise.

### B. Ascension 2.0 — Motivation, Gamification & Visual Identity
- **10 Character Ranks & 5 RPG Stats:** Earn duplicate-guarded XP across Strength, Discipline, Nutrition, Recovery, and Consistency to evolve across 10 ranks and unlock custom visual themes.
- **Daily Briefings & Missions:** Morning/evening briefings, primary + side quests, customizable mission overrides, and non-shaming **Comeback Protocol** after configurable inactivity windows.
- **Trophy Room & 16-Muscle Development Map:** 33+ achievements (including 13 gym-specific milestones), shareable achievement cards, and front/back visual muscle-volume mapping.
- **Private Reflection Suite:** Beast Mode Wrapped (monthly/yearly recaps), Vision Board with future-unlock Letters, and Future-Self Journal with optional privacy masking.

### C. Cult Command Centre — Native Cult.fit Companion (v2.1)
#### Honest Integration Boundary
Cult.fit (`fit.cure.android`) does **not** publish public developer APIs, OAuth, membership/booking/attendance APIs, or a guaranteed Health Connect write toggle. Therefore:
- **Officially Supported Integration:** Direct launch of the official Cult.fit Android app (`fit.cure.android`) with graceful Google Play Store (`market://`) and web (`https://www.cult.fit`) fallbacks from Home, Train, Gym Preparation, Cult Command Centre, and the Gym Mission widget.
- **Clearly Labeled Local Companion Data:** All membership details, visits, classes, equipment profiles, and trainer notes are explicitly badged as `Beast Mode Local`, `Manually Entered`, `Locally Calculated`, or `Health Connect Imported` (using real Android package origins so non-Cult records are never mislabeled as Cult.fit).

#### Companion Capabilities
1. **Editable Membership & ROI Dashboard:** Never assumes your plan or price. Enter membership type, start/expiry dates, freeze/extension days, purchase price, preferred & alternate gyms, and planned weekly visits. Calculates remaining days, effective expiry, 60/30/15/7/1-day renewal reminders, monthly equivalent cost, actual & projected cost per visit, renewal savings target, and optional duplicate-safe sync to Fitness Finance.
2. **Duplicate-Safe Local Attendance & 52-Week Heatmap:** Manual quick log or optional 1-tap post-workout prompt. Blocks exact linked-session or overlapping check-ins (≤ 45 min) while allowing separate morning + evening visits on the same day, prevents double daily XP, and tracks weekly/monthly charts, rest-day-protected streaks, and a 52-week heatmap.
3. **Class Planner, Recovery Conflict Analyzer & On-Device OCR:** Plan Cult group classes (Strength, Boxing, Yoga, Dance Fitness, Conditioning, Mobility) with automatic conflict detection against your 5-day Greek God split (e.g., leg-day overlap or late-night sleep conflicts). Import booking details from screenshots using **100% on-device Google ML Kit OCR** via the zero-permission Android Photo Picker (never uploaded to any server; always user-editable before saving).
4. **18-Item Gym Equipment Profiles & Trainer Feedback Journal:** Configure available and currently busy equipment across your preferred and alternate gyms for live muscle-preserving exercise substitutions, and log trainer form corrections/technique cues surfaced directly inside Active Workout.
5. **Gym Preparation & Arrival Helper:** Customizable gym bag checklist with reset + optional **foreground-only** gym proximity check (OFF by default, zero background location tracking, never auto-marks attendance).

---

## 4. Native Android Home-Screen Widgets (12 Widgets)

Long-press your Android home screen → **Widgets → Project Beast Mode** to add any of the 12 dark-themed widgets:
1. **Transformation** (Day, phase, rank, next milestone)
2. **Today's Workout** (Split, target muscles, start/resume deep-link)
3. **Nutrition** (Calories & protein progress with privacy toggle)
4. **Discipline** (Weekly /100 score, streak, missions)
5. **Body Progress** (Weight trend & milestone with privacy toggle)
6. **Rank & XP** (Current rank & XP progress)
7. **Hydration** (Interactive `+250 ml`, `+500 ml`, and `Undo` actions)
8. **Daily Motivation** (Contextual quote & daily focus)
9. **Cult Attendance** (Weekly, monthly, total visits & next milestone)
10. **Cult Membership** (Status, remaining days & renewal countdown)
11. **Gym Mission & Cult** (Today's workout + `START WORKOUT` & `OPEN CULT.FIT` buttons)
12. **Cult Membership Value** (Visits, cost/visit & pace with financial privacy toggle)

---

## 5. Privacy, Permissions, Health Connect & Backup

- **Local-First & Zero Trackers:** All health logs, InBody records, private progress photos, and journal entries stay in private on-device storage with zero ads or analytics SDKs.
- **Biometric UI Lock & Privacy Masking:** Optional Android Biometric / device credential lock, plus independent privacy toggles for Progress Photos, Journal, Home Weight/Finance, and Home-Screen Widgets.
- **Least-Privilege Permissions:**
  - Uses Android Photo Picker (`PickVisualMedia`) — **no** `READ_EXTERNAL_STORAGE` or `READ_MEDIA_IMAGES` permissions.
  - Optional Gym Arrival Helper uses foreground-only `ACCESS_COARSE_LOCATION` / `ACCESS_FINE_LOCATION` (OFF by default) — **no** `ACCESS_BACKGROUND_LOCATION`.
  - Optional Android WorkManager local reminders (`POST_NOTIFICATIONS` on Android 13+) with quiet hours and daily cap.
- **Optional Health Connect (Read-Only):** Imports Steps, Sleep, Weight, and Exercise sessions duplicate-safely and surfaces true source package origins (e.g., Samsung Health, Google Fit, or `fit.cure.android` if ever present).
- **Backup & Export (Schema v4):**
  - Save/restore complete JSON backups via Android Storage Access Framework (backward-compatible with v1, v2, and v3 backups with duplicate prevention).
  - Export complete ZIP archives bundling JSON + CSVs (Workouts, Nutrition, Measurements, Expenses, Gym Attendance, Cult Classes, Trainer Feedback) + `.ics` calendars (Corporate Schedule & Cult Planned Classes) + private photos.

---

## 6. Current development build

Use the [local wrapper workflow](README.md#quick-start--local-build) and [isolated acceptance checklist](docs/PHASE_8_0_2_DEVICE_ACCEPTANCE_CHECKLIST.md). The current development certificate cannot update the original installation. Leave the personal installation intact. Treat exported backups as private.
