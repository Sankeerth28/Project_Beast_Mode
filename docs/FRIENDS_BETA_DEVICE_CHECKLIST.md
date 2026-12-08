# PROJECT BEAST MODE — Physical-Device Acceptance Checklist (v2.1.1-beta)

**Document Status:** Pending Manual Physical-Device Execution (**NOT YET SIGNED OFF**)  
**Target Beta Artifact:** `app/build/outputs/apk/debug/app-debug.apk`  
**Version:** `2.1.1-beta` (`versionCode = 4`), Package `com.aistudio.beastmode.gkpxqv`, Room Schema `v5` (53 tables)  
**APK SHA-256:** `06ea08fb38604533760596cbc53c288f70b946278bc551abc6a587987ff6dc9a`  
**Signing Certificate SHA-256:** `85:33:9C:70:BC:B3:D3:A8:78:2C:0B:2B:69:11:85:9A:2D:A0:63:5A:B3:2D:FE:4B:56:9C:ED:2D:5E:10:F4:72`

> **IMPORTANT HONESTY & DISTRIBUTION GATE**  
> Automated JVM and Robolectric tests (**179 / 179 passing** across **30 suites**) validate calculations, Room migrations, encryption/decryption math, and Compose semantics, **NOT** real Android GPU 3D rendering, real hardware biometrics, real OEM share sheets, notification delivery, or battery/background behavior.  
> **Do NOT share this APK with friends until every blocking check below is completed on physical Android hardware and recorded in `docs/PHYSICAL_DEVICE_TEST_REPORT.md`.**

---

## Before You Start (Tester Setup)
1. **Use two separate test setups when possible**:
   - **Device A (Owner's Existing Install)**: Used ONLY for Section 1 (non-destructive in-place upgrade).
   - **Device B or Secondary Android User / Work Profile (Disposable Test Install)**: Used for Sections 2, 3, 4, and 5 (fresh install, synthetic profiles, Women's Health tests, and destructive backup restore).
2. **Verify the APK before installing** (optional desktop check):
   - Confirm the file size is `109,695,155` bytes (`104.61 MiB`) and SHA-256 matches `06ea08fb38604533760596cbc53c288f70b946278bc551abc6a587987ff6dc9a`.
3. **Record every result** in `docs/PHYSICAL_DEVICE_TEST_REPORT.md` using the matching Test ID (`EX-01` .. `DU-08`).

---

## Section 1: Existing Installation (Owner Upgrade Preservation)

> **CRITICAL SAFETY WARNING**  
> **NEVER** run a destructive backup restore or uninstall the app on the owner's device containing their only real historical fitness data. Always create an offline backup **before** installing the update.

- [ ] **`EX-01` — Pre-Upgrade Backup First**:
  1. Open your **existing** installed Project Beast Mode app.
  2. Go to **More / Settings -> Backup & Restore** and create a backup file (save it to Downloads or Google Drive/PC).
  3. Note down your current **Total XP**, **Character Rank**, **Workout count**, **Latest Body Weight**, and **Latest Meal Log** on paper or a screenshot.
- [ ] **`EX-02` — In-Place Upgrade Without Uninstalling**:
  1. Transfer `app-debug.apk` (`v2.1.1-beta`, `versionCode = 4`) to your Android device.
  2. Tap the APK file to install **directly over** the existing app (**do NOT uninstall first**).
  3. Confirm Android prompts **"Do you want to update this app?"** (not "Install" as a new app, and no signature conflict error).
- [ ] **`EX-03` — Database Migration & Full History Continuity (Room v4/v5 -> v5)**:
  1. Open the updated app and verify it launches straight to your dashboard without forcing a fresh reset.
  2. Confirm your **Total XP**, **Rank**, **Unlocked Achievements**, **Workouts**, **Nutrition Logs**, **Body Measurements**, **Progress Photos**, and **Settings** match the pre-upgrade notes from `EX-01`.
- [ ] **`EX-04` — Seamless Exercise Library Expansion (27 -> 96)**:
  1. Open **Train -> Exercise Library**.
  2. Confirm **96 unique exercises** are listed without duplicates and your previously logged workout exercises still display their history accurately.
- [ ] **`EX-05` — Manual Target & Settings Preservation**:
  1. Open **Settings -> Personalization Center**.
  2. Verify **"Preserve my existing manual calorie & macro targets"** is available and turning it ON prevents recalculation from overwriting your custom calorie/protein goals.

---

## Section 2: Fresh Installation (Clean Neutrality & Universal Personalization)

> Run Sections 2 through 5 on a **clean, disposable test device or secondary Android user profile** where uninstalling/reinstalling will never affect real user data.

- [ ] **`FI-01` — Zero Owner Leakage on Clean Launch**:
  1. Install `app-debug.apk` cleanly on the test device and launch it.
  2. Confirm the **Universal Onboarding** wizard opens immediately.
  3. Inspect onboarding inputs, summaries, and defaults — confirm **zero** personal owner values (`190`, `97.0`, `110/105/100/97`, `2500 kcal`, `110–150g` protein) appear anywhere.
  4. Confirm clean install starts at **0 XP**, **0 workouts**, **0 food logs**, **0 body measurements**, **0 progress photos**, **AI Coach OFF**, and **Goddess Health OFF**.
- [ ] **`FI-02` — Synthetic Male Profile Onboarding (Greek God Path)**:
  1. Enter a synthetic male profile (example: Age `26`, Height `178 cm`, Weight `82 kg`, Goal `76 kg`, Physiological Equation `Male`, Activity `Moderate`, `5` training days/week, `Gym`, `Non-Vegetarian`, Path `Lean Muscle`).
  2. Note the live calculated **BMR**, **TDEE range**, **Calorie target range**, **Protein target**, and **Hydration target**.
  3. Complete onboarding and verify Home Dashboard shows the **God Ascension** hero artwork and personalized targets.
- [ ] **`FI-03` — Synthetic Female Profile Onboarding & Calculation Comparison (Goddess Path)**:
  1. Clear app data (or reinstall on the disposable test profile) and complete onboarding with a synthetic female profile (example: Age `26`, Height `164 cm`, Weight `62 kg`, Goal `58 kg`, Physiological Equation `Female`, Activity `Moderate`, `4` training days/week, `Home`, `Vegetarian`, Path `Toning & Strength`).
  2. Compare the calculated BMR, TDEE range, calorie floor, and protein targets against `FI-02` and verify they reflect female Mifflin–St Jeor math and never use a male hardcoded template.
  3. Verify Home Dashboard and Character screen display the bespoke **Goddess Ascension** hero portrait cleanly with zero clipping.
- [ ] **`FI-04` — Unspecified Physiological Equation Disclosure & Safety Guardrails**:
  1. Open **Personalization Center**, switch physiological equation to `Unspecified`, and confirm the app explicitly discloses the unvalidated `-78` midpoint and wider uncertainty range.
  2. Toggle a safety flag (e.g., **Pregnancy** or **Age < 18**) and verify automatic calorie deficits are blocked with a clear clinician-clearance banner.
- [ ] **`FI-05` — Nutrition Filtering (Vegetarian vs Non-Vegetarian & Allergies)**:
  1. With `Vegetarian` diet active, open **Fuel / Nutrition** and verify non-vegetarian foods (chicken, eggs, fish) are filtered out of personalized recommendations.
  2. Add an allergy (e.g., `Dairy` or `Nuts`) in Personalization Center and verify matching items are excluded from suggested meals/gap-closers.
  3. Switch diet to `Non-Vegetarian` and confirm non-veg protein sources appear cleanly.
- [ ] **`FI-06` — Gym vs Home Workout Plan Generation**:
  1. Set equipment to **Home (Bodyweight / Dumbbells)** in Personalization Center and inspect the generated workout split in **Train**. Confirm cable/machine-only gym movements are excluded.
  2. Switch equipment to **Full Gym** and confirm gym movements (e.g., Lat Pulldown, Cable Row, Leg Press) appear.
- [ ] **`FI-07` — Exercise Instructions & All 6 Animated 3D Pilots**:
  1. Open at least 5 non-3D exercises (e.g., `Glute Bridge`, `Band Pull-Apart`, `World's Greatest Stretch`, `Barbell Back Squat`, `Goblet Squat`) and confirm each clearly states **"Instructional Guide (No 3D Model Yet)"** with readable cues, mistakes, and safety tips.
  2. Open each of the **6 animated 3D models** (`Incline DB Press`, `Lat Pulldown`, `DB Lateral Raise`, `Incline DB Curl`, `Romanian Deadlift`, `Reverse Crunch`):
     - Confirm smooth inline 3D rendering with zero crash.
     - Expand to **full-screen 3D**, rotate/zoom, change playback speed, and close back to inline at least 5 times without freezing or crashing.

---

## Section 3: Women's Health (Goddess Health — Opt-In & Clinical Safety)

- [ ] **`WH-01` — Strictly Opt-In Enable & Disable**:
  1. Verify **Goddess Health** is **OFF** by default even when Female gender is selected during onboarding.
  2. Open **Settings -> Personalization / Goddess Health** and enable it.
  3. Confirm the mandatory **non-contraception / non-ovulation / non-diagnostic** clinical disclaimer is prominently displayed.
  4. Toggle Goddess Health **OFF** and confirm the module hides cleanly without deleting workouts or XP, then toggle back **ON** for the remaining tests.
- [ ] **`WH-02` — Record & Edit Synthetic Cycles and Daily Symptoms**:
  1. Log a synthetic menstrual cycle (start date, duration, flow intensity) and verify it appears in cycle history.
  2. Log a daily symptom entry (energy, cramps, mood, notes).
  3. Tap **Edit** on both the saved cycle and the saved symptom entry, modify a value, save, and verify each record updates **in place** without creating duplicate rows.
- [ ] **`WH-03` — Irregular Cycle Handling**:
  1. Log two synthetic cycles with widely differing lengths (for example, `24` days and `41` days).
  2. Confirm the app detects irregularity, widens the forecast uncertainty window honestly, and avoids rigid phase-based workout restrictions.
- [ ] **`WH-04` — Clinical Safety / Red-Flag Alert & Privacy Controls**:
  1. Log a high-severity synthetic symptom (`cramps = 5/5`, or heavy flow + severe fatigue, or include `"dizzy"` in notes).
  2. Confirm the crimson **Clinical Safety Alert** card appears immediately recommending professional medical evaluation.
  3. Toggle **Private Cycle Reminders** and confirm reminder phrasing remains neutral/private.
- [ ] **`WH-05` — Exclusion From Ordinary Exports**:
  1. Open **Backup & Restore** and confirm **"Include Sensitive Women's Health Data"** is **OFF** by default.
  2. Export an ordinary JSON backup with the toggle OFF.
  3. Open the exported `.json` file in a text viewer and verify it contains **zero** `menstrualCycles`, `wellnessSymptomLogs`, or `womensWellnessPreferences` records.
- [ ] **`WH-06` — One-Tap Sensitive Data Deletion**:
  1. Return to **Goddess Health** and trigger **Delete All Women's Health Data**.
  2. Confirm all synthetic cycles, symptoms, and preferences are wiped while workouts, XP, and food logs remain completely intact.

---

## Section 4: Backup, Encryption & Security

- [ ] **`BS-01` — Create AES-256-GCM Encrypted Backup**:
  1. Add a sample workout, meal, and (optionally) a synthetic Goddess Health cycle on the disposable test device.
  2. Open **Backup & Restore -> Export Encrypted Backup (AES-256-GCM)**.
  3. Try a short password (<8 characters) and verify the app rejects it.
  4. Enter a strong password (`>= 8` characters), toggle sensitive data ON if testing full restore, and save the `.beastenc.json` file.
  5. Open `.beastenc.json` in a plain text viewer and verify you see only envelope metadata (`PBKDF2WithHmacSHA256`, `AES/GCM/NoPadding`, Base64 salt/iv/ciphertext) and **zero** readable personal names, weights, or cycle notes.
- [ ] **`BS-02` — Wrong Password Rejection (Non-Destructive)**:
  1. Attempt to restore the `.beastenc.json` file using the **wrong password**.
  2. Confirm a clear authentication error appears and the current in-app data remains **100% untouched**.
- [ ] **`BS-03` — Corrupted / Tampered Backup Rejection (Non-Destructive)**:
  1. Make a copy of the `.beastenc.json` file, edit 1 character inside the `ciphertext` or `iterations` field using a text editor, and save.
  2. Attempt to restore the tampered file with the **correct password**.
  3. Confirm GCM authentication immediately rejects the file and leaves existing in-app data untouched.
- [ ] **`BS-04` — Full Encrypted Restore Into Disposable Test Installation**:
  1. On the **disposable test device** (NEVER the owner's real install), clear app storage or reinstall cleanly.
  2. Open **Backup & Restore -> Restore Backup**, pick the unmodified `.beastenc.json`, and enter the **correct password**.
  3. Confirm all test workouts, meals, XP, personalization profile, and opted-in cycles restore cleanly.
- [ ] **`BS-05` — Biometric Lock & Honest Storage Disclosure**:
  1. Go to **Settings**, enable **Biometric Lock**, and confirm the screen honestly states that Biometric Lock protects UI entry (it does not encrypt local SQLite files).
  2. Background/close and reopen the app — confirm the Android system fingerprint/face/PIN prompt gates entry cleanly.
- [ ] **`BS-06` — Zero Widget & Notification Sensitive Disclosure**:
  1. Add widgets and trigger notifications while Women's Health has active entries.
  2. Confirm **zero** menstrual, cycle, or reproductive terms appear on any home-screen widget or lock-screen notification.

---

## Section 5: Daily Usage, Offline Reliability & Accessibility

- [ ] **`DU-01` — Active Workout Interruption & Restoration**:
  1. Start an active workout in **Train**, log 2 sets, start the rest timer, then press Home or lock the phone for 2+ minutes (or switch to another app).
  2. Return to Project Beast Mode and confirm the active workout banner, logged sets, and elapsed/paused timer state resume accurately without losing progress.
- [ ] **`DU-02` — 100% Airplane Mode Offline Operation**:
  1. Enable **Airplane Mode** (Wi-Fi and mobile data OFF).
  2. Log a workout, log a meal, log body weight, edit personalization settings, view Character portraits, and run a 3D exercise pilot.
  3. Confirm zero network crashes or blocking spin-loops.
- [ ] **`DU-03` — Nutrition Logging & Macro Totals**:
  1. Log breakfast, lunch, and dinner items in **Fuel**, edit a serving size, and delete one entry.
  2. Confirm daily calories, protein, carbs, fats, fibre, and hydration totals recalculate accurately.
- [ ] **`DU-04` — Notifications**:
  1. Grant notification permission when prompted and verify workout/hydration/daily reminders respect your Settings toggles and remain non-intrusive.
- [ ] **`DU-05` — Native Android Home-Screen Widgets (Up to 12 Widgets)**:
  1. Open your phone's Widgets picker and locate **Project Beast Mode**.
  2. Place key widgets on the home screen (Transformation Progress, Hydration Quick-Add, Rank/XP, Today's Mission, Calorie/Protein Ring, Streak, plus remaining supported widgets) and verify they render cleanly and quick-add hydration updates the app.
- [ ] **`DU-06` — Character Appearance Selection**:
  1. Open **Character** and switch between **God Ascension**, **Goddess Ascension**, and **Neutral Warrior**.
  2. Confirm portrait updates immediately on both Character and Home screens while total XP and Rank stay identical.
- [ ] **`DU-07` — Large Fonts & Smaller Screen Ergonomics**:
  1. In Android System Settings -> Display, increase **Font Size** to Large / Largest (and test split-screen or narrow viewport if available).
  2. Open Home, Train, Fuel, Personalization Center, Goddess Health, and Backup screens — confirm no text overlaps buttons and all primary controls remain tappable.
- [ ] **`DU-08` — App Backgrounding, Reopening & Beta Feedback Share**:
  1. Background the app across multiple screens and reopen from Recents; confirm smooth state recovery.
  2. Open **Settings -> Send Friends Beta Feedback**, enter a short test message, open the Android Share Sheet, and verify the generated plain-text report includes device/OS/app version diagnostics and **zero** personal health, weight, calorie, menstrual, photo, or credential data.

---

## Final Acceptance Sign-Off

| Role | Name | Device Model & Android Version | Date | Overall Result | Ready for Friends Beta? |
|---|---|---|---|---|---|
| Owner / Lead Tester | _Pending_ | _Pending_ | _Pending_ | **NOT TESTED** | **NO — Pending Physical-Device Execution** |
