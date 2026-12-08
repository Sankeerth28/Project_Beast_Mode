# PRODUCT REQUIREMENTS — PROJECT BEAST MODE (ASCENSION 3.0)

## 1. Product Vision

Project Beast Mode is a **private, offline-first, universal personal fitness operating system** for Android that unites evidence-based strength training, household-friendly nutrition, honest progress analytics, RPG character evolution, and optional women's health & performance support—without forced accounts, ads, subscriptions, or invasive trackers.

## 2. Non-Negotiable Core Principles

1. **Offline-First & Private**: Core workouts, nutrition, measurements, RPG progression, widgets, and Offline Coach operate with zero internet requirement.
2. **Universal & Inclusive (Phase 5.5)**: Zero hardcoded personal owner metrics for new users. Equal progression, XP, ranks, and design craft for male, female, and non-binary users across 7 transformation paths and 3 character styles (`God Ascension`, `Goddess Ascension`, `Neutral Warrior`).
3. **Clinical & Ethical Safety**:
   - Adult-only (`>=18`) auto-calorie prescription guardrails.
   - Automatic blocking of calorie deficits for under-18, Pregnancy, Eating Disorder Support, and Medical Supervision flags, plus aggressive-deficit blocking for Postpartum and Breastfeeding.
   - Zero medical diagnosis, zero medicinal dosing, zero contraception/fertility claims.
   - Strictly symptom-driven workout adaptation—never auto-restricting workouts purely by predicted menstrual cycle phase.
4. **Strict Sensitive Data Isolation**: Menstrual and reproductive wellness data is strictly opt-in (`OFF` by default), excluded from all 12 home-screen widgets, excluded from standard notifications, excluded from Gemini AI prompts unless separately consented, warned/excludable during backup exports, and deletable in one tap.
5. **Non-Destructive Continuity**: Existing users upgrading from Room v4 retain 100% of historical workouts, logs, measurements, XP, achievements, and settings.

## 3. Phase 5.5 Requirements Traceability Matrix

| ID | Requirement | Implementation | Verification |
|---|---|---|---|
| P5.5-01 | Zero hardcoded personal owner defaults (`190`, `97`, `2500`, `110`, `150`) in onboarding | `OnboardingScreen.kt` (blank inputs + live `PersonalizationEngine`) | `Phase55MigrationAndUiRobolectricTest.onboardingScreen_startsWithZeroHardcodedPersonalOwnerMetrics` |
| P5.5-02 | Separate `genderIdentity` from `physiologicalSexForEquations` (`MALE`/`FEMALE`/`UNSPECIFIED`) | `UserPersonalizationProfileEntity`, `PersonalizationEngine.kt`, `OnboardingScreen.kt`, `PersonalizationCenterScreen.kt` | `Phase55PersonalizationUnitTest.mifflin st jeor equations separate physiological sex from gender identity with exact math` |
| P5.5-03 | Adult (`<18`) & clinical safety guardrails (Pregnancy, Breastfeeding, Postpartum, ED, Medical) | `PersonalizationEngine.evaluateSafetyGuardrails`, `PersonalizedWorkoutGenerator.kt` | `Phase55PersonalizationUnitTest` profiles 05, 09, 10, 11 |
| P5.5-04 | Transparent BMR, TDEE, BMI (with skeletal muscle disclaimer), macros, fibre, water, milestones | `PersonalizationEngine.calculateTargets`, `PersonalizationCenterScreen.kt` | `Phase55PersonalizationUnitTest` profiles 01–12 |
| P5.5-05 | Advisory-only progress calibration (never auto-mutates targets) | `PersonalizationEngine.evaluateProgressAdjustment`, `BeastViewModel.applyProgressTargetAdjustment`, `NutritionTargetHistoryEntity` | `Phase55PersonalizationUnitTest.progress adjustment is strictly advisory and requires explicit user confirmation` |
| P5.5-06 | Personalized 2–6 day Gym/Home/Hybrid workout generator with injury & prenatal filtering | `PersonalizedWorkoutGenerator.kt`, `BeastViewModel.savePersonalizationAndRecalculate` | `Phase55PersonalizationUnitTest` profiles 01, 02, 04, 05, 06 |
| P5.5-07 | Strict dietary preference & allergy filtering + household-first nutrition | `PersonalizedNutritionEngine.kt`, `BeastCoachEngine.kt` | `Phase55PersonalizationUnitTest` profiles 01, 02, 04, Coach test |
| P5.5-08 | Opt-in Goddess Health & Performance Centre (OFF by default, Obsidian & Gold theme) | `WomensHealthEngine.kt`, `GoddessHealthScreen.kt`, `WomensWellnessPreferencesEntity` | `Phase55MigrationAndUiRobolectricTest.goddessHealthScreen_showsOptInGateByDefaultAndMandatoryDisclaimerWhenEnabled` |
| P5.5-09 | Symptom-driven training adaptation (never phase-only auto-restriction) & irregular cycle windows | `WomensHealthEngine.analyzeCycles`, `WomensHealthEngine.buildAdaptiveTrainingRecommendation` | `Phase55PersonalizationUnitTest` profiles 02, 03, 08, 12 |
| P5.5-10 | Inclusive Character Evolution (God / Goddess / Neutral, equal XP & ranks 0..9) | `AscensionEngine.CharacterAppearanceStyle`, `CharacterEvolutionScreen.kt` | `Phase55PersonalizationUnitTest.inclusive character evolution preserves identical xp thresholds across all three styles` |
| P5.5-11 | Room v4 → v5 explicit non-destructive migration (53 tables) | `BeastDatabase.MIGRATION_4_5`, `BeastEntities.kt`, `BeastDao.kt` | `Phase55MigrationAndUiRobolectricTest.room migration 4 to 5 preserves existing v4 user data and creates all 5 new tables` |
| P5.5-12 | Backup schema v5 with v4 restore compatibility, sensitive export warning/exclude toggle & one-tap wipe | `BackupExportManager.kt`, `ReportsSettingsBackupScreens.kt`, `BeastViewModel.deleteAllSensitiveWomensHealthData` | `Phase55MigrationAndUiRobolectricTest.backup schema v5 supports sensitive health exclusion, v4 backward restore, and one-tap deletion` |
| P5.5-13 | Strict exclusion of menstrual/reproductive data from all 12 widgets & Gemini AI prompts by default | `BeastWidgetSnapshot.kt`, `BeastCoachEngine.kt`, `BeastViewModel.buildCoachSnapshot` | `Phase55MigrationAndUiRobolectricTest.widget snapshot excludes menstrual wellness data...`, `Phase55PersonalizationUnitTest.gemini prompt context strictly excludes...` |

## 4. Explicit Scope Exclusions (Current Release `v2.1.6-beta`)

- Phase 5.8 Stages D (`25` exercises) and E (`21` exercises) — remaining 46 animated 3D models (explicitly tracked as pending instructional guides).
- **Phase 6 — Nutrition, Progress, and Beast Coach Redesign** (not started; scheduled after physical-device acceptance).
- **Beast Squad — Separate Future Social Development Phase** (cloud accounts, backend sync, leaderboards, social groups — distinct from Phase 6).
- Medical-grade diagnostic claims, fertility/contraception prediction, or third-party ad networks.
