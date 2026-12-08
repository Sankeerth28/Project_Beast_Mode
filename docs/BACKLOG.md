# BACKLOG & ROADMAP — PROJECT BEAST MODE

## 1. Immediate Blocking Gates (Before Starting Stage D, Distributing Friends Beta APK, or Starting Phase 6)
- **Gate A — Manual Physical-Device GPU & Acceptance Testing (`docs/3D_DEVICE_TEST_CHECKLIST.md`, `docs/FRIENDS_BETA_DEVICE_CHECKLIST.md` & `docs/PHYSICAL_DEVICE_TEST_REPORT.md`)**:
  - Owner in-place upgrade over existing install (`v2.1.6-beta`, `versionCode = 9`) after taking an offline backup.
  - Visual & stability spot check of all **50 animated 3D exercises** (`6` preserved pilots + `21` Stage B + `23` Stage C), Neutral/Masculine/Feminine anatomical model frame switching (now using Phase 5.9.1 zero-compounding / pre-multiplied inverse row-0 math), lazy `8 MiB` LRU eviction, background/rotation handling, and Performance static fallback (`docs/3D_DEVICE_TEST_CHECKLIST.md`).
  - Visual review of all **30 character evolution artworks** (10 God + 10 Goddess + 10 Neutral) across Home Hero, Command Centre, Rank-Up Ceremony, and Widgets.
  - Clean-install walkthrough confirming Phase 5.7.1 heading visibility fix, zero owner defaults, 96 exercises, synthetic male/female/unspecified personalization, Recipes/Groceries/Supplements diet & allergy personalization, opt-in Women's Health privacy, and AES-256-GCM encrypted backup round-trip.
- **Gate B — Safe Local GitHub Sync (`docs/SOURCE_RECOVERY_GUIDE.md`)**:
  - Download `exports/Project_Beast_Mode_v2.1.6-beta_Phase591_source.zip`, verify zero secrets, and sync Phase 5D–5.9.1 onto `https://github.com/Sankeerth28/Project_Beast_Mode` via a clean branch/PR without overwriting history.

## 2. Planned Progressive Work (Strictly Not Started Yet)

### A. Phase 5.8 Stages D & E — Remaining 46 Universal 3D Exercise Models
- **Status**: Explicitly tracked in `app/src/main/assets/models/exercise_3d_manifest.json` (`50 / 96` complete; `46 / 96` pending).
- **Completed**:
  - Stage A (reusable 21-joint procedural pipeline + 96-exercise manifest)
  - Stage B (all 21 remaining original library exercises — **27/27 original exercises animated**)
  - Stage C (all 23 upper-body bodyweight, free-weight, cable, and elastic resistance-band additions — **50/96 total animated**)
- **Pending Stages**:
  - **Stage D (`PENDING_STAGE_D` — 25 exercises)**: Triceps bodyweight/band (`4`) & lower-body glute (`8`), quad (`8`), and hamstring (`5`) movements. See Stage D Implementation Readiness Report in `docs/PHASE_5_8_3D_EXPANSION.md`.
  - **Stage E (`PENDING_STAGE_E` — 21 exercises)**: Calves (`2`), core stabilization (`6`), full-body barbell/KB (`5`), mobility (`4`), and conditioning (`4`) movements.
- **Prerequisite to Resume**: Complete physical-device review of `v2.1.6-beta` (`docs/3D_DEVICE_TEST_CHECKLIST.md`) and explicitly authorize Stage D.

### B. Full 10-Stage Goddess & Neutral Evolution Art Packs — COMPLETED IN PHASE 5.9
- **Status**: **Completed (`v2.1.5-beta`, verified intact in `v2.1.6-beta`)** — all 10 Goddess Ascension and 10 unisex Neutral Warrior rank artworks (`896×1200` progressive JPEGs) generated, visually reviewed via contact sheets (`docs/phase59_*_contact_sheet.jpg`), and wired across every character surface alongside the 10 preserved God Ascension artworks.

### C. Phase 6 — Nutrition, Progress, and Beast Coach Redesign
- **Status**: **Not Started** (explicitly excluded from Phase 5.9.1).
- **Planned Scope When Authorized**:
  - Elevated Nutrition Command Centre UX (streamlined food logging, ingredient-level custom recipes, smart meal prep & budget planner, transparent hydration/macro telemetry).
  - Progress & Transformation Analytics redesign (honest rolling weight/measurement trend charts, body-composition & strength progression storytelling, unified weekly review experience).
  - Beast Coach redesign (context-aware offline & optional opt-in Gemini coaching cards with strict clinical safety and Women's Health privacy gates preserved).

### D. Beast Squad — Separate Future Social Development Phase (Post-Phase 6)
- **Status**: **Not Started — Separate Future Social Phase** (distinct from Phase 6; explicitly out of scope for Phase 5.9.1 and Phase 6).
- **Planned Guardrails When Started**:
  - Strictly opt-in; offline-first personal mode must remain 100% functional without an account.
  - Menstrual/reproductive health tables MUST NEVER sync to shared/social spaces or be visible to squad members.
  - Zero-trust Firestore security rules + Google Sign-In via Jetpack Credential Manager.

## 3. Technical Hygiene Backlog
- Optionally evaluate SQLCipher local SQLite encryption (note: portable encrypted backups via AES-256-GCM + PBKDF2-HMAC-SHA256 are already complete in Phase 5.6).
- Modernize remaining deprecated `Icons.Filled.*` references to `Icons.AutoMirrored.*` and migrate remaining widget preview XML strings to `@string/` resources to further reduce the 153 lint warnings.
- Expand Food Database regional cuisine packs beyond the current household-first seed set.
