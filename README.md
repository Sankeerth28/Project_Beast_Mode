# PROJECT BEAST MODE — Ascension 3.0 (Phase 5.9.1 — `v2.1.6-beta`)

A private, offline-first, native Android personal fitness operating system built with **Kotlin**, **Jetpack Compose (Material 3)**, **Room SQLite (schema v5, 53 tables)**, **Filament 1.56.0 3D**, and optional **Firebase AI Logic (Gemini)**.

Originally born as *The Greek God Project*, Project Beast Mode evolved through **Phase 5.5** (Universal Personalization), **Phase 5.6** (Friends Beta Readiness & Security Hardening), **Phase 5.7 / 5.7.1** (Beta Release Checkpoint & Heading Visibility Fix), **Phase 5.8 Stages A–C** (**50 Animated 3D Exercises** + Independent Anatomical Model Frame Selector), **Phase 5.9** (Full-Codebase Universal Personalization Audit & **30 Unique 10-Rank Character Artworks**), and **Phase 5.9.1** (Residual Corrections, Authoritative XP Spec, Recipes/Groceries/Supplements Personalization, Non-Destructive Legacy Room Reconciliation, Clinical Safety Auto-Activation Guards, 3D Zero-Compounding/Zero-Shear Frame Math + Off-Device Visual Proof, and Complete Room-Backed 15-Persona Verification).

## Current Baseline (Verified Automated Checks — Phase 5.9.1)

| Metric | Value |
|---|---|
| Application ID | `com.aistudio.beastmode.gkpxqv` |
| Namespace | `com.example` |
| Version | `versionCode = 9`, `versionName = "2.1.6-beta"` |
| SDK | `minSdk = 24`, `targetSdk = 36`, `compileSdk = 36.1` |
| Room Database | Schema **v5** (**53 tables**, non-destructive `MIGRATION_1_2`..`MIGRATION_4_5` + idempotent `LegacyDataReconciler`) |
| Authoritative XP Thresholds | `0, 500, 1500, 2500, 5000, 10000, 20000, 35000, 50000, 100000` (`docs/XP_PROGRESSION_SPECIFICATION.md`) |
| Character Progression Art | **30** unique `896×1200` rank artworks (`30/30` unique SHA-256: **10** preserved God Ascension + **10** Goddess Ascension + **10** unisex Neutral Warrior) + 3 contact sheets |
| Exercise Library | **96** unique exercises (**50** animated 3D models: 6 preserved pilots + 21 Stage B + 23 Stage C; **46** pending instructional guides tracked across `PENDING_STAGE_D` [25] & `PENDING_STAGE_E` [21]) |
| 3D Verification Flags | `structurallyValidated = 50/50`, `visualPreviewReviewed = 50/50`, `deviceRenderedVerified = 0/50`, `techniqueValidated = 0/50` |
| Navigation Routes | **31** destinations (5 primary tabs, Active Workout, 25 secondary modules) |
| Native Widgets | **12** Android home-screen widgets (bidirectional goal math; clinical safety mode; strictly excluding menstrual/reproductive data) |
| Automated Tests | **233 / 233 passing** across **35** JVM & Robolectric test suites including complete Room-backed 15-persona lifecycle journeys (0 failures, 0 errors, 0 skipped) |
| Android Lint (`lintDebug`) | **0 errors**, **153 warnings** |
| Debug Beta APK | `app/build/outputs/apk/debug/app-debug.apk` (**109.82 MiB** / `115,153,067` bytes) |
| APK SHA-256 | `fb2b7b333e9b5cd34f9a1816ef4df8e41926528ae5d722e6c2a3ed3ac5ec125d` |
| Signing Cert SHA-256 | `85:33:9C:70:BC:B3:D3:A8:78:2C:0B:2B:69:11:85:9A:2D:A0:63:5A:B3:2D:FE:4B:56:9C:ED:2D:5E:10:F4:72` |
| Sanitized Source Export | `exports/Project_Beast_Mode_v2.1.6-beta_Phase591_source.zip` (zero signing/API secrets or build caches; clean extraction build verified) |
| Physical Device Verification | **NOT TESTED** (`docs/3D_DEVICE_TEST_CHECKLIST.md`, `docs/FRIENDS_BETA_DEVICE_CHECKLIST.md` & `docs/PHYSICAL_DEVICE_TEST_REPORT.md` — **do not distribute to friends until signed off**) |

## Core Capabilities

- **Audited Universal Personalization Engine (Phase 5.5 – 5.9.1)**: Zero residual owner defaults, Mifflin–St Jeor BMR with explicit unvalidated `-78` midpoint disclosure for `UNSPECIFIED`, WHO sex-specific WHR thresholds (`>= 0.85` Female, `>= 0.90` Male; neutral non-clinical disclosure for `UNSPECIFIED`), unset-height BMI protection, diet/allergy-filtered food/template/recipe/grocery/appliance/supplement/budget/coach recommendations with unknown-ingredient honesty, bidirectional widget goal math, and clinical safety auto-activation blocks across goals, prenatal/postpartum workouts, daily missions, widgets, reminders, weekly reviews, and offline coach for `<18`, Pregnancy, Breastfeeding, Postpartum, ED Support, and Medical Supervision.
- **Universal 96-Exercise Library & Phase 5.8 / 5.9.1 Animated 3D System**: 96 unique non-duplicate exercises across all muscle groups and equipment. **50 exercises** feature interactive, offline Filament 1.56.0 animated 3D GLB models (`6` preserved pilots + `21` Stage B + `23` Stage C, `8.41 MiB` raw), `240×150` thumbnails, dynamic glTF `"scale"` band/cable stretch tracks, single-owner lifecycle + bounded `8 MiB` lazy LRU cache + single-flight loading, and an independent runtime **Neutral / Masculine / Feminine** anatomical model frame selector upgraded in Phase 5.9.1 to zero-compounding normalized scaling and pre-multiplied inverse row-0 limb shear compensation (`docs/previews/phase591_3d_three_frame_verification.png`). The remaining **46** exercises are explicitly tracked (`PENDING_STAGE_D` [25] / `PENDING_STAGE_E` [21]) and labeled *"Instructional Guide (No 3D Model Yet)"*.
- **Full 30-Artwork Inclusive Character Evolution (Phase 5.9 / 5.9.1)**: 10 unique rank artworks (Ranks 0..9) with identical authoritative XP thresholds (`0..100,000`) and localized titles, phases, ceremonies, dashboard heroes, Command Centre, Loadout, and widgets across **God Ascension**, **Goddess Ascension**, and **Neutral Warrior**, plus 5 trophy rarity medallions, 33 achievements, 6 attributes, Hall of Legends, and Quest Command Centre.
- **Opt-In Goddess Health & Clinical Safety (Phase 5.5 – 5.9.1)**: Strictly opt-in (`OFF` by default), non-contraception / non-ovulation / non-diagnostic disclaimer, historical cycle & symptom editing, concerning-symptom clinical red-flag guidance, clinician-approved-only maternal guardrails, discreet private cycle reminders toggle (`"Daily Wellness Check-In"`), honest storage/biometric/export disclosures, and one-tap deletion.
- **Authenticated Encrypted Backups & Privacy Defaults (Phase 5.6)**: Ordinary JSON/ZIP exports default to `includeSensitiveWomensHealth = false`. Password-protected **AES-256-GCM + PBKDF2-HMAC-SHA256 (210,000 iterations)** encrypted backups with in-memory GZIP, AAD header binding, zero plaintext temp files, and atomic Room restore/rollback.
- **Local Friends Beta Feedback & Diagnostics (Phase 5.6)**: In-app `BetaFeedbackBuilder` in Settings sharing plain-text bug reports and sanitized app diagnostics via native Android Share Sheet (zero automatic upload, zero personal health/menstrual/photo/AI/credential data).

## Documentation Index

- `CHANGELOG.md` — Chronological release & phase history
- `docs/XP_PROGRESSION_SPECIFICATION.md` — Authoritative 10-rank XP curve (`0..100,000`) & codebase reconciliation
- `docs/PHASE_5_9_AUDIT_AND_BUG_REGISTER.md` — Phase 5.9 & 5.9.1 full-codebase audit & 24-defect remediation register (`BUG-59-01`..`17`, `BUG-591-01`..`07`)
- `docs/PHASE_5_9_PERSONA_TEST_REPORT.md` — Phase 5.9 / 5.9.1 complete Room-backed 15-persona verification report (P01–P15) with separated evidence buckets
- `docs/PHASE_5_9_REQUIREMENTS_TRACEABILITY.md` — Phase 5.9 / 5.9.1 mandatory priority traceability matrix
- `docs/phase59_{goddess,neutral}_ten_rank_contact_sheet.jpg` & `docs/phase59_master_30_artwork_showcase.jpg` — Visual verification contact sheets for all 30 character progression artworks
- `docs/previews/phase591_3d_three_frame_verification.png` — Phase 5.9.1 off-device 3-frame (`Neutral`/`Masculine`/`Feminine`) visual proof sheet
- `docs/PHASE_5_8_3D_EXPANSION.md` — Phase 5.8 Stage C 3D library summary, metrics, disclosures & **Stage D Implementation Readiness Report** (`v2.1.4-beta`)
- `docs/3D_ASSET_MANIFEST.md`, `docs/3D_GENERATION_PIPELINE.md`, `docs/3D_ANIMATION_QUALITY_REPORT.md`, `docs/3D_DEVICE_TEST_CHECKLIST.md`
- `docs/BETA_RELEASE_NOTES.md`, `docs/RELEASE_MANIFEST.md`, `docs/FRIENDS_BETA_DEVICE_CHECKLIST.md`, `docs/PHYSICAL_DEVICE_TEST_REPORT.md`, `docs/SOURCE_RECOVERY_GUIDE.md`
- `docs/FONT_LICENSES.md`, `docs/PHASE_5_6_AUDIT.md`, `docs/EXERCISE_LIBRARY.md`, `docs/BACKUP_SECURITY.md`
- `docs/PRODUCT_REQUIREMENTS.md`, `docs/ARCHITECTURE.md`, `docs/PROJECT_STATUS.md`, `docs/BACKLOG.md`
- `docs/ASCENSION_REDESIGN_PLAN.md`, `docs/ASSET_INVENTORY.md`, `docs/BUILD_AND_RECOVERY.md`, `docs/NEW_CHAT_HANDOFF.md`
- `docs/PERSONALIZATION_ENGINE.md`, `docs/WOMENS_HEALTH_MODULE.md`, `docs/PHASE_5_5_IMPLEMENTATION.md`, `docs/TEST_REPORT.md`, `docs/DATABASE_MIGRATIONS.md`, `docs/PRIVACY_AND_SECURITY.md`
