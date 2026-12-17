# BACKLOG & ROADMAP — PROJECT BEAST MODE

## 1. Immediate Blocking Gates (Before Public Beta / Play Distribution or Beast Squad)
- **Gate A — Physical-Device Field Test (`docs/PHYSICAL_DEVICE_TEST_CHECKLIST_ASCENSION4.md` & `docs/SEVEN_DAY_PHYSICAL_DEVICE_FIELD_TEST_GUIDE.md`)**:
  - Execute in-place upgrade over `v2.3.x` to `v2.4.0-beta` (`17`) on physical Android devices (identical debug signing certificate SHA-256 verified).
  - Verify CameraX 1.5.0 live barcode scanning, torch/tap-to-focus, FSSAI label OCR, Capture Review, and EXIF-safe meal photo capture on physical camera hardware.
  - Verify Filament 1.56.0 GPU rendering, touch orbit, live cosmetic tinting, single-owner lifecycle resume, and frame stability across the **3 rigged 3D characters** and **123 animated 3D exercises**.
  - Verify all **15 native widgets**, Read-Only Mode, Biometric App-Lock, Beast Guardian Safe Stop, OEM WorkManager/Doze behavior, and corrupted backup rollback on real Android launchers.
- **Gate B — Qualified Clinical & Strength-Coach Review (`docs/CLINICAL_AND_TECHNIQUE_REVIEW_CHECKLIST.md`)**:
  - Independent professional review of 3D movement technique (`techniqueValidated = 0/123`) and Beast Guardian's 10 red flags, 15 body-region load mappings, and non-medical safety copy.
- **Gate C — Safe Local GitHub Sync**:
  - Verify `exports/Project_Beast_Mode_v2.4.0-beta_Ascension4_source.zip` (zero secrets/keystores/APKs) and push cleanly via branch/PR to `https://github.com/Sankeerth28/Project_Beast_Mode`.

## 2. Completed Phases (Preserved & Verified Through `v2.4.0-beta`)
- **Phases 1–5.9.1, 6 & 6.1**: Core Fitness OS, Filament 1.56.0 3D engine, 30 unique character evolution artworks, Universal Personalization, Opt-In Goddess Health, AES-256-GCM backups, authoritative XP progression (`0..100,000`), offline EN/HI/TE AI Nutrition NLP, 15 interactive widgets, and Universal Quick Log + Undo.
- **Phase 5.8D/E, 5.8F & 5.8G (`v2.3.1-beta`)**: Complete **123 / 123** animated 3D exercise library, unified `READINESS -> PRIME -> RAMP-UP -> TRAIN -> RESET -> RECOVER` lifecycle, offline **Beast Guardian** safety system, zero-bypass widget/app-lock hardening, and 7-day field test guide.
- **Phase 6.2 (`v2.3.2-beta` -> `v2.4.0-beta`)**: Reliable GS1 barcode validation & lookup, real fullscreen CameraX 1.5.0 + ML Kit live Fuel Scanner (barcode + FSSAI OCR + Capture Review + EXIF-safe meal photos), and exact `activeDate` logging propagation.
- **Phase 7 — Ascension 4.0 (`v2.4.0-beta`, `versionCode = 17`)**: 3 rigged & animated 3D character GLBs + interactive 3D Ascension Chamber & Fullscreen Studio, Room/Backup **v8** (`66` tables, `MIGRATION_7_8`), 7 rest-protected Virtual RPG Attributes, 6-branch / 18-node cosmetic-only Skill Tree, 24 progression-earned cosmetics, swappable Quests, 6 pausable Boss Campaigns, idempotent Reward Coordinator + Undo, `BeastAutomationEngine` + `AutomationControlCentreScreen` (32nd route), Beast Guardian non-override Coach grounding, and read-only RPG Quest widget summary (**292 / 292** passing tests across **47** suites, **0** lint errors).

## 3. Planned Future Work (Strictly Deferred Until Gates A & B Pass)
- **Release AAB + R8 Hardening**: Validate Play App Bundle per-ABI native `.so` splitting and R8 minification keep rules on physical hardware to cut user download size from `140.67 MiB` debug APK to `~45–55 MiB` AAB delivery.
- **Stage F5 Optional 3D Polish**: Address `warmup_leg_swings_lat` `8.76°` loop-wrap seam and any coach-flagged FK grip/posture adjustments from Gate B.
- **Beast Squad (Separate Future Social Phase)**: Strictly opt-in social accountability with zero-trust Firestore rules, Google Sign-In via Jetpack Credential Manager, and hard architectural exclusion of Women's Health & private Beast Guardian discomfort tables.
- **Technical Hygiene**: Migrate remaining `101` static XML widget preview placeholders to `@string/` resources; expand regional Indian/global food packs; optionally evaluate SQLCipher at-rest DB encryption.
