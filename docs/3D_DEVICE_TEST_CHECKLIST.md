# PROJECT BEAST MODE — Physical-Device 3D Library Test Checklist (Phase 5.8 Stage C)

**Target Build:** `v2.1.4-beta` (`versionCode = 7`, `applicationId = com.aistudio.beastmode.gkpxqv`)  
**APK Artifact:** `app/build/outputs/apk/debug/app-debug.apk` (`107.68 MiB`, SHA-256 `6365ca8060484727a9fd97813e29d3a803490f236f756226c9154906ec31713a`)  
**Execution Status:** **NOT TESTED** — Must be completed on physical Android hardware before marking `deviceRenderedVerified = true` or authorizing Stage D.

---

## Section 1 — Upgrade & Offline Integrity
- [ ] **3D-01 (In-Place Upgrade)**: Install `v2.1.4-beta` (`versionCode = 7`) over existing `v2.1.3-beta` (`versionCode = 6`) or earlier. Verify zero signature mismatch, zero DB crash, and all prior workouts/PRs/XP remain intact.
- [ ] **3D-02 (100% Airplane Mode)**: Enable Airplane Mode and open 8+ Stage C exercises (e.g., `Barbell Bench Press`, `Pull-Up`, `Assisted Pull-Up`, `Band Chest Press`, `Cable Face Pull`, `Arnold Dumbbell Press`, `Standing Barbell Overhead Press`, `Band Bicep Curl`). Confirm all load instantly offline with zero network calls.

## Section 2 — Visual & Biomechanical Spot Check Across All 50 Animated Exercises
Inspect each model on actual GPU in Full-Screen 3D Viewer (`Front`, `Side`, `3/4`, `Back`), confirming: smooth loop without popping, recognizable movement trajectory, limbs do not intersect solid frames/bars, dynamic elastic bands/cables stay anchored cleanly without exploding or detaching, and Primary (Warm Amber) / Secondary (System Blue) muscle highlights match intended target anatomy.

### A. 6 Preserved Phase 4 Pilots (Regression Check)
- [ ] **P-01** `incline_db_press` — Incline Dumbbell Press (`3D Animated Pilot`)
- [ ] **P-02** `lat_pulldown` — Lat Pulldown (`3D Animated Pilot`)
- [ ] **P-03** `db_lateral_raise` — Dumbbell Lateral Raise (`3D Animated Pilot`)
- [ ] **P-04** `incline_db_curl` — Incline Dumbbell Curl (`3D Animated Pilot`)
- [ ] **P-05** `romanian_deadlift` — Romanian Deadlift (`3D Animated Pilot`)
- [ ] **P-06** `reverse_crunch` — Reverse Crunch (`3D Animated Pilot`)

### B. 21 Phase 5.8 Stage B Models (Regression Check)
- [ ] **B-01** `flat_machine_chest_press` — Flat Machine Chest Press
- [ ] **B-02** `seated_shoulder_press` — Seated Shoulder Press
- [ ] **B-03** `cable_chest_fly` — Cable Chest Fly
- [ ] **B-04** `triceps_rope_pushdown` — Triceps Rope Pushdown
- [ ] **B-05** `overhead_triceps_ext` — Overhead Triceps Extension
- [ ] **B-06** `chest_supported_row` — Chest-Supported Row
- [ ] **B-07** `single_arm_cable_pulldown` — Single-Arm Cable Pulldown
- [ ] **B-08** `reverse_pec_deck` — Reverse Pec Deck
- [ ] **B-09** `hammer_curl` — Hammer Curl
- [ ] **B-10** `leg_press_hack_squat` — Leg Press / Hack Squat
- [ ] **B-11** `leg_extension` — Leg Extension
- [ ] **B-12** `seated_leg_curl` — Seated Leg Curl
- [ ] **B-13** `standing_calf_raise` — Standing Calf Raise
- [ ] **B-14** `cable_crunch` — Cable Crunch
- [ ] **B-15** `incline_machine_press` — Incline Machine Press
- [ ] **B-16** `seated_cable_row` — Seated Cable Row
- [ ] **B-17** `pec_deck_fly` — Pec Deck Fly
- [ ] **B-18** `cable_lateral_raise` — Cable Lateral Raise
- [ ] **B-19** `preacher_curl` — Preacher Curl
- [ ] **B-20** `hip_thrust` — Hip Thrust
- [ ] **B-21** `seated_calf_raise` — Seated Calf Raise

### C. 23 New Phase 5.8 Stage C Models (Priority Hardware Verification)
- [ ] **C-01** `push_up` — Standard Push-Up (verify rigid plank line & hand-to-floor contact)
- [ ] **C-02** `incline_push_up` — Incline Push-Up (verify palms stay planted on flat bench edge)
- [ ] **C-03** `flat_db_bench_press` — Flat Dumbbell Bench Press
- [ ] **C-04** `barbell_bench_press` — Barbell Bench Press (verify bar clears rack uprights cleanly)
- [ ] **C-05** `band_chest_press` — Resistance Band Chest Press (**dynamic band scale track** — verify anchor-to-handle stretch)
- [ ] **C-06** `chest_dips` — Parallel Bar Chest Dip (verify slight forward torso lean & elbow depth)
- [ ] **C-07** `pull_up` — Pull-Up (verify hands remain locked on overhead bar while chin clears bar)
- [ ] **C-08** `assisted_pull_up` — Assisted Pull-Up (verify knee pad sled rises smoothly with knees)
- [ ] **C-09** `inverted_row` — Inverted Bodyweight Row (verify heels stay planted & chest pulls toward bar)
- [ ] **C-10** `single_arm_db_row` — Single-Arm Dumbbell Row (verify 3-point bench brace & unilateral row arc)
- [ ] **C-11** `barbell_bent_over_row` — Barbell Bent-Over Row (verify hip-hinge neutral spine & bar-to-navel path)
- [ ] **C-12** `band_seated_row` — Resistance Band Seated Row (**dynamic band scale track**)
- [ ] **C-13** `band_lat_pulldown` — Resistance Band Lat Pulldown (**dynamic band scale track**)
- [ ] **C-14** `straight_arm_cable_pulldown` — Straight-Arm Cable Pulldown (**dynamic cable scale track**)
- [ ] **C-15** `standing_barbell_ohp` — Standing Barbell Overhead Press (verify barbell clears top of viewport at lockout)
- [ ] **C-16** `arnold_db_press` — Arnold Dumbbell Press (verify smooth 180° shoulder/dumbbell rotation)
- [ ] **C-17** `pike_push_up` — Pike Push-Up (verify inverted V-hip posture & head-to-floor arc)
- [ ] **C-18** `cable_face_pull` — Cable Face Pull (**dynamic cable scale track** — verify rope pulls cleanly to temple height)
- [ ] **C-19** `band_pull_apart` — Resistance Band Pull-Apart (**dynamic band scale track** — verify band clears sternum)
- [ ] **C-20** `bent_over_db_rear_delt_fly` — Bent-Over Dumbbell Rear Delt Fly
- [ ] **C-21** `ez_bar_bicep_curl` — EZ-Bar Bicep Curl
- [ ] **C-22** `cable_bicep_curl` — Cable Bicep Curl (**dynamic cable scale track**)
- [ ] **C-23** `band_bicep_curl` — Resistance Band Bicep Curl (**dynamic band scale track** — verify handles sit cleanly in palms)

## Section 3 — Interactive Controls, Anatomical Model Frame & Honest Fallbacks
- [ ] **3D-03 (Orbit & Zoom)**: Drag smoothly 360° horizontally, pitch up/down, pinch-zoom in/out, and tap `3/4`, `Front`, `Side`, `Back`, and `Reset` presets across both standing and floor/bench Stage C models.
- [ ] **3D-04 (Playback Controls)**: Toggle `Pause` / `Play`, `Replay`, speed (`0.5x` / `0.75x` / `1.0x`), and highlight mode (`All Muscles` / `Primary Only` / `Natural`).
- [ ] **3D-05 (Anatomical Model Frame)**: In Full-Screen 3D Viewer, switch `ANATOMICAL MODEL FRAME` between **Neutral**, **Masculine**, and **Feminine** on a Stage C exercise (e.g., `Pull-Up` and `Barbell Bench Press`). Confirm proportions adjust smoothly with undistorted hands/equipment/feet and do NOT modify profile gender or nutrition equations.
- [ ] **3D-06 (Honest Pending Fallbacks — 46 Remaining Stage D & E Exercises)**: Open 4 pending exercises (`Barbell Back Squat`, `Bulgarian Split Squat`, `Forearm Plank`, `World's Greatest Mobility Flow`). Confirm clean `"Instructional Guide (No 3D Model Yet)"` labeling and zero broken 3D frames.

## Section 4 — Stability, Lazy 8 MiB LRU Cache, Thermal & Lifecycle Stress Test
- [ ] **3D-07 (Rapid 50-Model Switching & LRU Eviction)**: Browse and open 15+ different animated exercises back-to-back across Stages A–C (exceeding the `8 MiB` LRU cache ceiling to exercise eviction). Confirm zero OOM, zero freeze, zero duplicate loads in `Ascension3D` Logcat, and zero native SIGSEGV crash.
- [ ] **3D-08 (Inline ↔ Full-Screen Transitions)**: Expand an inline 3D card in Active Workout, enter Full-Screen, rotate/play, exit Full-Screen, expand a second exercise card (verify first collapses automatically). Repeat 5× — zero crash or black surface.
- [ ] **3D-09 (Background / Screen-Off / Rotation)**: With Full-Screen 3D playing on a dynamic-band Stage C exercise, press Home, lock screen, unlock, return to app, and rotate device. Confirm rendering pauses cleanly and resumes without stale SwapChain crash.
- [ ] **3D-10 (Performance Mode)**: Switch Rendering Quality Tier to `Performance`. Confirm native Filament stops immediately and lightweight `240×150` static model preview renders cleanly across Stage C exercises.
- [ ] **3D-11 (No Abnormal-Exit Notice)**: Close and relaunch the app after normal 3D usage; confirm `Ascension3DCrashGuard` does NOT trigger a false abnormal-exit banner.

---

## Sign-Off Record (Fill In After Physical Hardware Testing)

| Field | Value |
|---|---|
| Device Model & Android Version | *(Pending)* |
| GPU / SoC | *(Pending)* |
| Date Tested | *(Pending)* |
| Overall Result | **NOT TESTED** |
| Notes / Visual Adjustments Needed Before Stage D | *(Pending)* |
