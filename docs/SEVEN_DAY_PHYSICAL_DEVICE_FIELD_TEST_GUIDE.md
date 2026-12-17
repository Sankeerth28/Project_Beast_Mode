# Project Beast Mode — Seven-Day Physical-Device Field Test Guide (`v2.3.1-beta`)

> **EXECUTION STATUS: NOT YET EXECUTED ON PHYSICAL HARDWARE.**  
> This guide is ready for human field testers using `app-debug.apk` (`v2.3.1-beta`, `versionCode = 15`, SHA-256 `ae8bbc18c68cb87572d70b6d69da224f2c4eb919a7b4e3652a5ead0b944f76f5`). No result below may be marked PASS until performed on real Android devices.

---

## 1. Recommended Device Test Matrix

- **Device A (Mid-Range Android 13/14):** e.g., Pixel 6a / Samsung Galaxy A54 / OnePlus Nord (Mali or mid-range Adreno GPU, 6–8 GB RAM)
- **Device B (Budget / Older Android 10–12):** 4 GB RAM device to stress the `8 MiB` 3D LRU cache, Filament surface lifecycles, and OEM battery savers
- **Device C (Flagship Android 14/15/16):** High refresh rate (`120 Hz`), biometric hardware (Face/Fingerprint), foldable or tablet optional for adaptive layout verification

---

## 2. Seven-Day Field Test Schedule

| Day | Core Scenarios to Execute | Exact Verification Steps | Expected Result | Status |
|---|---|---|---|---|
| **Day 1** | **In-Place Upgrade, Onboarding & Widget Setup** | 1. Install `v2.3.0-beta` (`14`) or `v2.2.1-beta` (`11`), create profile + 1 workout + 1 food log + 1 discomfort entry. 2. Side-load `v2.3.1-beta` (`15`) WITHOUT uninstalling. 3. Pin Train Command, Hydration, Nutrition, Recovery, and Command Centre widgets on home screen. | Seamless OS upgrade (same signing cert), zero data loss, all 5 pinned widgets render legibly (`>=11sp`) with no clipped labels. | `[ ] NOT RUN` |
| **Day 2** | **Full Training Lifecycle (Gym Push/Upper)** | Complete `READINESS` (normal) -> `PRIME` warm-up -> `RAMP-UP` sets -> `TRAIN` working sets (open 3D demos for Bench Press, Overhead Press, Triceps Pushdown) -> `RESET` cooldown. | Warm-up sets excluded from PR/tonnage; 3D animations render smoothly with no black screens or freezes; cooldown matches only trained muscles; `+15 XP` awarded once for PRIME. | `[ ] NOT RUN` |
| **Day 3** | **3D Exercise Stress Test & Complex Movements** | Open and rotate/zoom all 12 spotlight movements (`barbell_back_squat`, `conventional_deadlift`, `trap_bar_deadlift`, `bulgarian_split_squat`, `walking_lunge`, `kettlebell_db_swing`, `jump_rope_conditioning`, `rowing_ergometer_intervals`, `incline_treadmill_walk`, `forearm_plank`, `worlds_greatest_stretch`, `stretch_hip_flexor_kneel`). Rapidly cycle 20+ exercises, background/foreground app 5 times, rotate screen. | Zero ANRs, zero GPU crashes, smooth loop playback, memory stays bounded, orientation/background resume restores Filament viewport cleanly. | `[ ] NOT RUN` |
| **Day 4** | **Beast Guardian Safety & Zero-Bypass Audit** | 1. Log Lower Back `PAIN` (severity 4) + private note `"TEST_SECRET_NOTE"`. 2. Attempt to start/log deadlift/squat from Train Command Widget. 3. Trigger **Safe Stop** mid-workout. 4. Tap **Undo** in Quick Log. 5. Log `CHEST_PAIN_OR_PRESSURE` red flag. | Active draft pauses, ongoing workout notification clears, Train Command Widget switches to `"OPEN SAFETY GUIDANCE"` and hides set buttons, Undo refuses reversing Safe Stop, streak protected, `"TEST_SECRET_NOTE"` and `"LOWER_BACK"` NEVER appear on widgets/notifications. | `[ ] NOT RUN` |
| **Day 5** | **Voice, AI Nutrition, Quick Log & App-Lock** | 1. Enable Biometric App-Lock. 2. Trigger Quick Log shortcuts for Food, Hydration, Body Metrics, Journal, and Private Wellness. 3. Test 10 real voice/text Indian + English meals (e.g., `"2 roti 1 katori dal 150g grilled chicken"`). 4. Enable Read-Only Widget Mode and tap `+250ml` on Hydration Widget. | Sensitive Quick Log modes prompt biometric auth (even via `onNewIntent` switch); food parsing logs cleanly; Read-Only Widget Mode blocks direct writes cleanly. | `[ ] NOT RUN` |
| **Day 6** | **Offline Mode, Process Death & Rest Day** | 1. Turn on Airplane Mode. 2. Start a workout, complete 2 working sets, force-stop app from Android Recents/Settings, reopen app. 3. Test 3D demos offline. 4. Switch to Complete Rest Day / Active Recovery flow. | Active draft recovers exact completed sets; all 123 3D GLBs load 100% offline; heuristic muscle recovery clearly shows `"Heuristic Estimate"` disclaimer; rest day preserves streak. | `[ ] NOT RUN` |
| **Day 7** | **Backup/Restore & Cross-Persona Verification** | 1. Export full backup JSON (both default & with Women's Health opt-in). 2. Import a deliberately truncated JSON file -> verify intact data. 3. Restore valid v7 backup on a clean install. 4. Verify Male, Female, and Neutral/Non-Binary preferences (character portraits, Women's Health visibility, unisex 3D rig). | Corrupted backup fails atomically with zero data loss; valid backup restores all 59 tables accurately; preferences respected cleanly across personas. | `[ ] NOT RUN` |

---

## 3. Field Defect-Reporting Template

Copy one block per issue discovered during physical testing:

```markdown
### FIELD-BUG-XX: <Short Title>
- **Device & OS:** <e.g., Pixel 6a / Android 14 / GPU Mali-G78>
- **Build:** `v2.3.1-beta` (`versionCode = 15`), APK SHA-256 `ae8bbc18...`
- **Day / Scenario:** <e.g., Day 3 — 3D Stress Test>
- **Severity:** Blocker / High / Medium / Low
- **Steps to Reproduce:**
  1. ...
  2. ...
- **Actual Behavior:** <What happened, including screenshot/screen recording/logcat if captured>
- **Expected Behavior:** <What should have happened>
- **Privacy / Safety Impact:** None / Safety Guardrail / Sensitive Data Exposure
```
