# GODDESS HEALTH & PERFORMANCE MODULE SPECIFICATION (PHASE 5.5C + 5.6 SAFETY HARDENING)

Implemented in `com.example.core.WomensHealthEngine` and `com.example.ui.screens.GoddessHealthScreen`.

## 1. Opt-In & Non-Stereotypical Design Philosophy

- **Strictly Opt-In (`moduleEnabled = false` by default)**: Never auto-enabled from `genderIdentity` or `physiologicalSexForEquations`. Users must explicitly opt in either during optional onboarding Step 0 or on the `GoddessHealthScreen` privacy gate.
- **Ascension 3.0 Obsidian & Gold Theme**: Uses the exact same Obsidian, Graphite, Spartan Gold, and System Blue design language as the rest of the app—zero stereotypical gendered color schemes.
- **Inclusive Progression Parity**: All character evolution ranks (`0..9`) and XP thresholds (`0..100,000 XP`) are identical across `God Ascension`, `Goddess Ascension`, and `Neutral Warrior`.

## 2. Clinical Safety & Evidence-Based Boundaries (Hardened in Phase 5.6)

1. **Mandatory Cycle Disclaimer (`MANDATORY_CYCLE_DISCLAIMER`)**:
   > *"Informational estimates only — predicted cycle or ovulation windows are NOT for contraception, avoiding pregnancy, fertility planning, or diagnosing PCOS, endometriosis, or any medical condition. Consult a qualified healthcare professional for severe pain, very heavy bleeding, missed periods, or cycle concerns."*
2. **Mandatory Nutrition Disclaimer (`MANDATORY_NUTRITION_DISCLAIMER`)**:
   > *"Educational fitness nutrition notes only — not a deficiency diagnosis or medical prescription. Confirm lab work and any therapeutic dosing with a qualified clinician."*
3. **Concerning-Symptom Red-Flag Clinical Guidance (`evaluateConcerningSymptoms`, Phase 5.6)**:
   - Evaluates severe cramps (`5/5`), severe headache (`5/5`), heavy bleeding combined with high fatigue (`>=4/5`), red-flag symptom note terms (`faint`, `dizzy`, `dizziness`, `chest pain`, `soaking`, `clot`, `fever`, `shortness of breath`), and bleeding duration `> 7 days`.
   - Surfaces a crimson clinical guidance card (`concerning_symptom_alert_headline`) urging prompt evaluation by a qualified gynecologist or healthcare professional (strictly non-diagnostic).
4. **Clinician-Cleared-Only Maternal Modes (Phase 5.6)**:
   - `pregnancySafetyMode`, `postpartumRecoveryMode`, and `breastfeedingNutritionMode` all set `requiresClinicianClearance = true`, disable automatic calorie deficits/prescriptions, and explicitly direct users to manual clinician-approved plans only.
5. **Symptom-Driven Training Adaptation (NEVER Phase-Only Auto-Restriction)**:
   - Evaluates logged symptoms (`cramps`, `fatigue`, `headache`, `bloating`, `energyLevel`, `sleepQuality`, `stressLevel`, `bleedingIntensity`). Mild/absent symptoms recommend full **BEAST Mode** (`0%` reduction); moderate symptoms suggest **BUSY Mode** (`-25%`); severe symptoms suggest **Penalty-Free Recovery (`REST`)** with zero streak or XP penalty.
6. **Historical Editing & Irregular-Cycle Support (Phase 5.6)**:
   - Users can **Edit** any previously logged cycle (`edit_cycle_btn_*`) or daily symptom (`edit_symptom_btn_*`) in place without duplicating rows.
   - Irregular-cycle mode widens uncertainty windows (`±5+ days`) when cycle spread `>= 8 days`, average `< 21` or `> 38 days`, or user opts in.
7. **Water & Cycle Weight Fluctuation Reassurance (`buildWeightFluctuationInsight`)**:
   - Calmly contextualizes normal `0.5–2.0 kg` scale shifts around bleeding or bloating as temporary water retention—never fat gain.

## 3. Nutrition Education & Condition Support Guides

- **5 Evidence-Based Nutrition Education Topics**: Iron & Energy, Calcium & Vitamin D, Vitamin B12 & Folate, Protein & Avoiding Under-Fueling (LEA), and Hydration/Electrolytes (food-first examples with explicit non-diagnostic cautions).
- **Optional Condition Support Guides**: Dynamically surfaces educational notes when opted into: **PCOS**, **Endometriosis**, **Perimenopause**, **Menopause**, and **Pregnancy / Postpartum / Breastfeeding Safety**.

## 4. Hard Privacy Boundaries & Honest Disclosures

- **Widgets**: All 12 home-screen widgets (`BeastWidgetSnapshotLoader`) NEVER query `menstrual_cycles`, `wellness_symptom_logs`, or `womens_wellness_preferences`.
- **Private Cycle Reminders Toggle (Phase 5.6)**: Exposed in Goddess Health Privacy (`privateCycleRemindersEnabled`) alongside neutral reminder copy.
- **Gemini AI Coach**: Strictly excluded unless the user enables BOTH global AI log sharing AND the separate `shareWithAiConsent` toggle inside Goddess Health Privacy.
- **Backup Export (Phase 5.6 Default-Exclude + Encryption)**: Ordinary JSON/ZIP exports and encrypted backups default to `includeSensitiveWomensHealth = false`. Users opting in are guided to use **AES-256-GCM Encrypted Backups**.
- **One-Tap Deletion & Honest Storage Disclosures**: `BeastViewModel.deleteAllSensitiveWomensHealthData()` atomically wipes all menstrual/symptom/preferences records while preserving workouts, nutrition, and XP. The Privacy tab explicitly discloses that Biometric Lock is UI access control (not SQLite encryption) and that previously exported backup files cannot be remotely deleted.
