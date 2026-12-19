<div align="center">

<img src="docs/readme/readme_hero_banner.jpg" alt="Project Beast Mode — Ascension 3.0 Hero Banner" width="100%" />

<br />

# PROJECT BEAST MODE — ASCENSION 3.0

### **Your Offline-First, Inclusive Personal Fitness Operating System**
*Interactive 3D Biomechanics · 30-Artwork RPG Character Ascension · Clinical Safety Guardrails · Zero-Cloud Privacy*

<p>
  <img src="https://img.shields.io/badge/Release-v2.1.6--beta_(code_9)-F5C451?style=for-the-badge&logo=android&logoColor=08090D" alt="Release v2.1.6-beta" />
  <img src="https://img.shields.io/badge/Kotlin-Jetpack_Compose_M3-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin Jetpack Compose M3" />
  <img src="https://img.shields.io/badge/3D_Engine-Filament_1.56.0_(50_GLBs)-C8FF2E?style=for-the-badge&logo=opengl&logoColor=08090D" alt="Filament 1.56.0 3D" />
  <img src="https://img.shields.io/badge/Database-Room_v5_(53_Tables)-38BDF8?style=for-the-badge&logo=sqlite&logoColor=08090D" alt="Room v5 53 Tables" />
</p>
<p>
  <img src="https://img.shields.io/badge/Automated_Tests-233_Passing_(35_Suites)-10B981?style=flat-square" alt="233 Passing Tests" />
  <img src="https://img.shields.io/badge/Android_Lint-0_Errors-10B981?style=flat-square" alt="0 Lint Errors" />
  <img src="https://img.shields.io/badge/Privacy-100%25_Offline--First_%26_AES--256--GCM-F43F5E?style=flat-square" alt="Offline-First AES-256-GCM" />
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-F5C451?style=flat-square" alt="MIT License" /></a>
  <img src="https://img.shields.io/badge/Device_QA-Pending_Physical_Sign--Off-F59E0B?style=flat-square" alt="Pending Physical Device Sign-Off" />
</p>

[App Screenshots](#app-gallery--live-compose-ui) · [Step-by-Step Workflow](#how-project-beast-mode-works--complete-app-workflow) · [30-Artwork RPG System](#inclusive-30-artwork-character-evolution) · [3D Exercise Engine](#interactive-offline-3d-exercise-library-50--96) · [Privacy & Safety](#clinical-guardrails--zero-trust-privacy) · [Quick Start](#quick-start--local-build) · [License](#author--license)

</div>

---

## Why Project Beast Mode Exists

Most fitness apps force an uncomfortable trade-off: pay recurring subscriptions, upload intimate body and cycle telemetry to remote servers, endure rigid binary gender templates, and settle for static GIF exercises.

**Project Beast Mode — Ascension 3.0** reimagines personal transformation as a **private, local-first native Android operating system** built around four uncompromising pillars:

| Pillar | What Typical Apps Do | How Project Beast Mode Delivers |
|---|---|---|
| **Offline-First & Private** | Mandatory accounts, cloud telemetry, ad SDKs | **Room SQLite v5 (53 tables)** on-device, zero mandatory login, **AES-256-GCM** encrypted backups, strict Women's Health privacy firewall |
| **True Universal Personalization** | Hardcoded male/female presets, hidden formulas | Decoupled physiological input vs. gender identity, transparent **Mifflin–St Jeor ±7–10% ranges**, diet/allergy filtering, and clinical auto-activation safety blocks |
| **Interactive Offline 3D Form** | Low-res looping GIFs requiring internet | **Filament 1.56.0** PBR 3D viewer with **50 animated GLB models**, muscle glow highlights, and runtime **Neutral / Masculine / Feminine** anatomical frame scaling |
| **Earned RPG Progression** | Gimmicky streaks that punish rest days | Deterministic **0 → 100,000 XP** curve across **10 Ranks × 3 Inclusive Paths (30 unique artworks)**, 33 achievements, 12 Glance widgets, and penalty-free symptom rest |

---

## App Gallery — Live Compose UI

> *All screens below are direct native Jetpack Compose renders from `v2.1.6-beta` using synthetic demo profiles (`412×915 dp`, Material 3 dark Obsidian/Gold/Lime themes). Physical-device hardware verification is tracked separately and remains pending before external beta distribution.*

<table align="center">
  <tr>
    <td align="center" width="33%">
      <img src="docs/readme/screenshots/01_home_dashboard.png" alt="Home Dashboard" width="265" /><br />
      <b>Home Command Dashboard</b><br />
      <sub>God Ascension hero, live XP bar, macro rings, hydration &amp; steps</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/readme/screenshots/02_character_evolution.png" alt="Character Evolution" width="265" /><br />
      <b>Character Evolution &amp; Ranks</b><br />
      <sub>Goddess Ascension Lvl 7 portrait, Trophy Room, Muscle Map &amp; RPG radar</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/readme/screenshots/03_train_3d_library.png" alt="Train and 3D Exercise Library" width="265" /><br />
      <b>Training Arena &amp; 3D Library</b><br />
      <sub>96 searchable exercises with muscle/equipment filters &amp; 3D model badges</sub>
    </td>
  </tr>
  <tr>
    <td align="center" width="33%">
      <img src="docs/readme/screenshots/04_nutrition_command.png" alt="Nutrition Command Engine" width="265" /><br />
      <b>Household Nutrition Engine</b><br />
      <sub>Indian &amp; household meal logging, Voice Log, AI Photo &amp; 7-day averages</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/readme/screenshots/05_personalization_engine.png" alt="Personalization Engine" width="265" /><br />
      <b>Personalization &amp; BMR Transparency</b><br />
      <sub>Live ±7–10% TDEE ranges, BMI context &amp; decoupled sex/gender inputs</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/readme/screenshots/06_goddess_health.png" alt="Opt-In Goddess Health Module" width="265" /><br />
      <b>Opt-In Goddess Health</b><br />
      <sub>On-device only badge, clinical disclaimers &amp; penalty-free rest mode</sub>
    </td>
  </tr>
</table>

---

## How Project Beast Mode Works — Complete App Workflow

Whether you are a **first-time gym beginner**, a **privacy-conscious athlete**, a **product reviewer**, or an **Android engineer**, the workflow below shows exactly how the app works from first launch to weekly mastery.

### Part 1 · Plain-Language 6-Step User Journey (For Every Audience)

<p align="center">
  <img src="docs/readme/user_journey_workflow.svg" alt="Plain-Language 6-Step App Workflow — From Day 1 to Rank 9" width="100%" />
</p>

| Step | What You Do | What Happens Inside the App | Where You See It |
| :---: | :--- | :--- | :--- |
| **1. Set Up Your Way** | Open the app (no account or login needed). Enter your name, age, height, weight, goals, diet, allergies, and preferred character path (**God**, **Goddess**, or **Neutral**). | Calculates transparent **Mifflin–St Jeor** calorie & macro ranges (`±7–10%`), filters recipes & groceries for your diet/allergies, and automatically enables clinical safety protections for `<18`, maternal, ED-support, or medical profiles. | *Onboarding & Personalization Center* |
| **2. Check Your Daily Plan** | Glance at your Home Command Dashboard each morning to see today's workout or active recovery day, remaining calories/protein, step count, water intake, and XP bar. | Aggregates live Room SQLite totals, syncs your rank portrait & daily missions, and updates all **12 home-screen widgets** offline. Tap `+250ml` or `+500ml` to log hydration in one touch. | *Home Command Dashboard* |
| **3. Train With 3D Form** | Open any of the **96 exercises** (`50` animated offline 3D models). Orbit the 3D demonstrator, check highlighted target muscles, switch between **Neutral / Masculine / Feminine** body frames, and log sets, reps, and weights. | **Filament 1.56.0** streams the local GLB from a bounded `8 MiB` cache with single-flight loading, runs your rest timer, detects new Personal Records (PRs), and awards training XP automatically. | *Training Arena, 3D Viewer & Active Workout* |
| **4. Fuel Smart & Safely** | Log Indian & household meals by quick tap, **Voice Log**, or optional **AI Meal Photo**. Browse allergy-aware recipes, meal plans, and grocery lists. | Updates live calorie rings, protein floor gaps, fibre, and 7-day rolling averages. Unknown ingredients are flagged transparently rather than guessed, and manual targets are never silently overwritten. | *Household Nutrition Engine* |
| **5. Recover & Track Private Health** | Log sleep duration/quality, soreness, energy, and body measurements. If you explicitly opt in, log cycle dates and symptoms privately in **Goddess Health** and take penalty-free symptom rest days. | Stores sensitive cycle/symptom logs in isolated on-device tables (`menstrual_cycles`, `wellness_symptom_logs`) strictly blocked from widgets, ordinary CSV/PDF exports, and default AI prompts. | *Recovery Hub & Opt-In Goddess Health* |
| **6. Evolve & Back Up Privately** | Review your weekly trends, watch your character rank up from **Rank 0 → Rank 9**, unlock themes & trophies, and export a password-protected backup whenever you switch phones. | **AscensionEngine** resolves deterministic XP (`0 → 100,000`), unlocks 30 unique portraits & 33 achievements, and encrypts backups in-memory using **AES-256-GCM + PBKDF2-HMAC-SHA256** (`210,000` iterations). | *Character Evolution, Weekly Review & Backup Vault* |

---

### Part 2 · System Architecture & Privacy Firewall (For Technical Reviewers)

Every layer runs natively on Android with unidirectional `StateFlow` state management, zero mandatory cloud dependencies, and a hard architectural firewall isolating sensitive health tables.

<p align="center">
  <img src="docs/readme/app_workflow_architecture.svg" alt="Project Beast Mode End-to-End Workflow and Local-First Architecture" width="100%" />
</p>

<details>
<summary><b>Explore Interactive Data Flow &amp; Privacy Firewall (Mermaid Diagram)</b></summary>

```mermaid
flowchart LR
    subgraph U["1. Daily User Command Loop"]
        ONB["Universal Onboarding<br/>Zero Owner Defaults"] --> PERS["Personalization Engine<br/>Mifflin–St Jeor · Diet/Allergy · Safety"]
        PERS --> TRAIN["Train + 3D Viewer<br/>96 Exercises · 50 GLBs"]
        PERS --> FUEL["Nutrition & Recipes<br/>Macros · Groceries · Budget"]
        PERS --> REC["Recovery & Habits<br/>Sleep · Hydration · Steps"]
    end

    subgraph RPG["2. Progression & Surfaces"]
        TRAIN & FUEL & REC --> XP["AscensionEngine<br/>Authoritative 0–100k XP"]
        XP --> ART["10 Ranks × 3 Paths<br/>30 Unique Artworks + 33 Trophies"]
        XP --> WID["12 Glance Widgets<br/>Bidirectional Goal Math"]
        XP --> REV["Weekly Review & Vault<br/>PDF/CSV + AES-256-GCM"]
    end

    subgraph FW["3. Opt-In Sensitive Health Firewall (On-Device Only)"]
        WH["Goddess Health Module<br/>menstrual_cycles &amp; wellness_symptom_logs"]
        WH -. "Explicit Opt-In Only<br/>Blocked from Widgets, Default Exports &amp; AI" .-> ROOM[("Room SQLite v5<br/>53 Tables")]
    end

    XP --> ROOM
    REV --> ROOM
```

</details>

---

## Inclusive 30-Artwork Character Evolution

Every athlete deserves progression artwork that reflects who they are without gating stats or XP curves behind gender. **God Ascension**, **Goddess Ascension**, and **Neutral Warrior** share the exact same authoritative 10-rank XP progression (`0 → 100,000 XP`), backed by **30 unique `896×1200` portraits** (`30/30` verified unique SHA-256) that sync across the Home Dashboard, Character Evolution screen, Rank-Up Ceremonies, Command Centre, and Home Widgets.

<p align="center">
  <img src="docs/phase59_master_30_artwork_showcase.jpg" alt="All 30 Character Progression Artworks across God, Goddess, and Neutral Warrior Paths" width="100%" />
</p>

| Rank | Authoritative XP | God Ascension | Goddess Ascension | Neutral Warrior |
| :---: | :---: | :--- | :--- | :--- |
| **0** | `0` | Recruit | Initiate | Initiate |
| **1** | `500` | Apprentice | Seeker | Seeker |
| **2** | `1,500` | Warrior | Valkyrie | Vanguard |
| **3** | `2,500` | Gladiator | Huntress | Sentinel |
| **4** | `5,000` | Spartan | Amazon | Warden |
| **5** | `10,000` | Titan | Empress | Champion |
| **6** | `20,000` | Olympian | Sovereign | Exemplar |
| **7** | `35,000` | Ascendant | Ascendant | Ascendant |
| **8** | `50,000` | Demigod | Demigoddess | Paragon |
| **9** | `100,000` | Greek God | Mythic Goddess | Apex Legend |

<details>
<summary><b>View 5 Trophy Rarity Medallions &amp; Individual Path Contact Sheets</b></summary>

<p align="center">
  <img src="docs/phase5_stagec_trophy_contact_sheet.jpg" alt="5 Trophy Rarity Medallions" width="90%" /><br />
  <sub>Five progression trophy rarity tiers across 33 unlockable achievements (Common → Mythic)</sub>
</p>

- God Ascension 10-Rank Sheet: [`docs/phase5_stageb_ten_rank_contact_sheet.jpg`](docs/phase5_stageb_ten_rank_contact_sheet.jpg)
- Goddess Ascension 10-Rank Sheet: [`docs/phase59_goddess_ten_rank_contact_sheet.jpg`](docs/phase59_goddess_ten_rank_contact_sheet.jpg)
- Neutral Warrior 10-Rank Sheet: [`docs/phase59_neutral_ten_rank_contact_sheet.jpg`](docs/phase59_neutral_ten_rank_contact_sheet.jpg)

</details>

---

## Interactive Offline 3D Exercise Library (50 / 96)

Powered by **Google Filament 1.56.0** with a reusable 21-joint procedural skeletal rig and 18 modular equipment builders, **50 of 96 exercises** ship with offline interactive 3D demonstrations (`8.41 MiB` total GLB payload, bounded `8 MiB` LRU cache, single-flight loader, and dynamic resistance-band/cable glTF `"scale"` animation tracks).

Users can switch the 3D demonstrator's build independently of their profile via a runtime **Neutral / Masculine / Feminine** anatomical frame selector engineered with zero-compounding normalized transforms and inverse limb-shear compensation.

<p align="center">
  <img src="docs/previews/phase591_3d_three_frame_verification.png" alt="Three Anatomical Frame Verification across 5 Showcase 3D Exercises" width="100%" /><br />
  <sub><b>Off-Device 3-Frame Proof:</b> Runtime Neutral, Masculine, and Feminine anatomical proportions across five animated GLB models</sub>
</p>

<p align="center">
  <img src="docs/previews/stage_c_trajectory_preview_1.png" alt="5-Frame Biomechanical Rep Trajectories" width="100%" /><br />
  <sub><b>5-Frame Rep Trajectories:</b> Full-range biomechanical motion paths with primary &amp; secondary muscle highlighting</sub>
</p>

> **Honest 3D Verification Status (`v2.1.6-beta`):**
> `structurallyValidated = 50/50` · `visualPreviewReviewed = 50/50` · `deviceRenderedVerified = 0/50` · `techniqueValidated = 0/50`.
> The remaining **46 exercises** (`25` queued for Stage D + `21` for Stage E) are transparently marked *"Instructional Guide (No 3D Model Yet)"* in-app until generated.

---

## Clinical Guardrails & Zero-Trust Privacy

Project Beast Mode is engineered to protect real users—not optimize engagement metrics at the expense of health or dignity.

- **Clinical Safety Auto-Activation Blocks**: Profiles indicating age `< 18`, Pregnancy, Breastfeeding, Postpartum recovery, Eating-Disorder support, or Medical Supervision automatically disable aggressive calorie deficits, streak-shaming nudges, unsafe workout templates, and weight-loss widget deltas across goals, missions, reminders, weekly reviews, and offline coaching.
- **Science-Backed & Transparent Math**: Uses **Mifflin–St Jeor** BMR with explicit `±7–10%` metabolic variance ranges, transparent unvalidated midpoint disclosure for `UNSPECIFIED` physiological sex, WHO sex-specific waist-to-hip cutoffs (`>= 0.85` Female, `>= 0.90` Male, non-clinical neutral note for `UNSPECIFIED`), and unset-height BMI protection.
- **Diet, Allergy & Unknown-Ingredient Honesty**: Filters foods, templates, recipes, grocery lists, appliances, supplements, and coaching prompts by dietary preference and allergies—explicitly flagging unknown ingredients instead of assuming safety.
- **Opt-In Goddess Health Privacy Firewall**: Strictly **OFF** by default (`womenHealthEnabled = false`) and never auto-enabled. Stored solely in local Room tables (`menstrual_cycles`, `wellness_symptom_logs`), blocked from all 12 widgets, omitted from ordinary JSON/CSV/PDF exports and AI prompts by default, paired with non-contraception/non-diagnostic disclaimers, discreet notification labels (*"Daily Wellness Check-In"*), and one-tap sensitive-data wipe.
- **Authenticated Encrypted Backups**: Password-protected **AES-256-GCM + PBKDF2-HMAC-SHA256 (`210,000` iterations)** with in-memory GZIP, AAD header binding, zero plaintext temp files, and atomic Room restore/rollback.

---

## Engineering Baseline & Tech Stack

| Dimension | Verified Baseline (`v2.1.6-beta`) |
|---|---|
| **Application ID / Namespace** | `com.aistudio.beastmode.gkpxqv` / `com.example` |
| **Version & Target SDK** | `versionCode = 9` · `versionName = "2.1.6-beta"` · `minSdk 24` · `targetSdk 36` · `compileSdk 36.1` |
| **UI & Widgets** | Jetpack Compose (Material 3) · **31 Navigation Routes** · **12 Native Glance Widgets** · 3 Themes |
| **Local Database** | **Room SQLite v5** (**53 tables**, non-destructive `MIGRATION_1_2`→`4_5` + idempotent `LegacyDataReconciler`) |
| **3D Engine & Assets** | **Filament 1.56.0** · **50 / 96 Animated GLBs** + `240×150` thumbnails · **30 Character Artworks** |
| **Optional Cloud AI** | **Firebase AI Logic (Gemini)** for Coach / Voice / Meal Photo with full offline deterministic fallback |
| **Automated Verification** | **233 / 233 passing** across **35** JVM & Robolectric suites (incl. full Room-backed 15-persona journeys) |
| **Static Analysis (`lintDebug`)** | **0 errors**, **153 warnings** |
| **Debug Beta APK** | `app/build/outputs/apk/debug/app-debug.apk` (**109.82 MiB**) · SHA-256 `fb2b7b333e9b5cd34f9a1816ef4df8e41926528ae5d722e6c2a3ed3ac5ec125d` |
| **Sanitized Source Export** | `exports/Project_Beast_Mode_v2.1.6-beta_Phase591_source.zip` (zero signing/API secrets; clean extraction build verified) |
| **Physical Device Sign-Off** | **NOT TESTED** — execute [`docs/3D_DEVICE_TEST_CHECKLIST.md`](docs/3D_DEVICE_TEST_CHECKLIST.md) & [`docs/FRIENDS_BETA_DEVICE_CHECKLIST.md`](docs/FRIENDS_BETA_DEVICE_CHECKLIST.md) before distributing to friends |

---

## Quick Start & Local Build

Project Beast Mode builds and runs **100% offline** with zero mandatory API keys or accounts.

```bash
# 1. Verify Kotlin compilation
./gradlew :app:compileDebugKotlin --no-daemon

# 2. Run all 233 JVM & Robolectric automated tests (35 suites)
./gradlew :app:testDebugUnitTest --no-daemon

# 3. Run Android Lint verification
./gradlew :app:lintDebug --no-daemon

# 4. Assemble installable debug APK
./gradlew :app:assembleDebug --no-daemon
```

> **Optional AI Setup:** All workouts, 3D demonstrations, nutrition tracking, personalization, RPG progression, widgets, and encrypted backups work completely offline without cloud configuration. To enable live Gemini-powered Beast Coach responses or AI Meal Photo parsing, provide your own Firebase project configuration (`app/google-services.json`) as documented in [`docs/SOURCE_RECOVERY_GUIDE.md`](docs/SOURCE_RECOVERY_GUIDE.md).

---

## Roadmap

- **Completed (`Phases 1 – 5.9.1`)**: Core fitness & nutrition OS, Room v5 (53 tables), 12 Glance widgets, Universal Personalization Engine, Clinical Safety Guardrails, AES-256-GCM Backups, 50 Animated 3D Exercises with 3 Anatomical Frames, 30 Unique Character Artworks (God / Goddess / Neutral), Authoritative XP Reconciliation, and 15-Persona Room-Backed Verification.
- **Immediate Gate**: Physical-device QA acceptance across Android hardware (Filament 3D rendering, frame switching, widgets, notifications, backup/restore).
- **Phase 5.8 Stages D & E**: Complete animated 3D demonstrations for the remaining **46** exercises (`25` Stage D + `21` Stage E) to reach `96/96` full 3D library coverage.
- **Phase 6 — Nutrition, Progress, and Beast Coach Redesign**: Upgraded daily fueling UX, deeper longitudinal progress visualizations, and next-generation coaching flows.
- **Beast Squad — Separate Future Social Development Phase**: Optional opt-in community accountability and group challenges kept cleanly decoupled from the local-first core.

---

<details>
<summary><b>Complete Documentation Index (32 Technical &amp; Audit Documents)</b></summary>

| Category | Documents |
|---|---|
| **Release & Status** | [`CHANGELOG.md`](CHANGELOG.md) · [`docs/PROJECT_STATUS.md`](docs/PROJECT_STATUS.md) · [`docs/BETA_RELEASE_NOTES.md`](docs/BETA_RELEASE_NOTES.md) · [`docs/RELEASE_MANIFEST.md`](docs/RELEASE_MANIFEST.md) · [`docs/NEW_CHAT_HANDOFF.md`](docs/NEW_CHAT_HANDOFF.md) |
| **Phase 5.9 / 5.9.1 Audits** | [`docs/XP_PROGRESSION_SPECIFICATION.md`](docs/XP_PROGRESSION_SPECIFICATION.md) · [`docs/PHASE_5_9_AUDIT_AND_BUG_REGISTER.md`](docs/PHASE_5_9_AUDIT_AND_BUG_REGISTER.md) · [`docs/PHASE_5_9_PERSONA_TEST_REPORT.md`](docs/PHASE_5_9_PERSONA_TEST_REPORT.md) · [`docs/PHASE_5_9_REQUIREMENTS_TRACEABILITY.md`](docs/PHASE_5_9_REQUIREMENTS_TRACEABILITY.md) · [`docs/PHASE_5_6_AUDIT.md`](docs/PHASE_5_6_AUDIT.md) |
| **3D Engine & Exercises** | [`docs/PHASE_5_8_3D_EXPANSION.md`](docs/PHASE_5_8_3D_EXPANSION.md) · [`docs/3D_ASSET_MANIFEST.md`](docs/3D_ASSET_MANIFEST.md) · [`docs/3D_GENERATION_PIPELINE.md`](docs/3D_GENERATION_PIPELINE.md) · [`docs/3D_ANIMATION_QUALITY_REPORT.md`](docs/3D_ANIMATION_QUALITY_REPORT.md) · [`docs/EXERCISE_LIBRARY.md`](docs/EXERCISE_LIBRARY.md) |
| **Personalization, Health & Security** | [`docs/PERSONALIZATION_ENGINE.md`](docs/PERSONALIZATION_ENGINE.md) · [`docs/WOMENS_HEALTH_MODULE.md`](docs/WOMENS_HEALTH_MODULE.md) · [`docs/BACKUP_SECURITY.md`](docs/BACKUP_SECURITY.md) · [`docs/PRIVACY_AND_SECURITY.md`](docs/PRIVACY_AND_SECURITY.md) · [`docs/PHASE_5_5_IMPLEMENTATION.md`](docs/PHASE_5_5_IMPLEMENTATION.md) |
| **Architecture & QA Checklists** | [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) · [`docs/DATABASE_MIGRATIONS.md`](docs/DATABASE_MIGRATIONS.md) · [`docs/TEST_REPORT.md`](docs/TEST_REPORT.md) · [`docs/3D_DEVICE_TEST_CHECKLIST.md`](docs/3D_DEVICE_TEST_CHECKLIST.md) · [`docs/FRIENDS_BETA_DEVICE_CHECKLIST.md`](docs/FRIENDS_BETA_DEVICE_CHECKLIST.md) · [`docs/PHYSICAL_DEVICE_TEST_REPORT.md`](docs/PHYSICAL_DEVICE_TEST_REPORT.md) |
| **Product, Assets & Build** | [`docs/PRODUCT_REQUIREMENTS.md`](docs/PRODUCT_REQUIREMENTS.md) · [`docs/ASCENSION_REDESIGN_PLAN.md`](docs/ASCENSION_REDESIGN_PLAN.md) · [`docs/BACKLOG.md`](docs/BACKLOG.md) · [`docs/ASSET_INVENTORY.md`](docs/ASSET_INVENTORY.md) · [`docs/FONT_LICENSES.md`](docs/FONT_LICENSES.md) · [`docs/BUILD_AND_RECOVERY.md`](docs/BUILD_AND_RECOVERY.md) · [`docs/SOURCE_RECOVERY_GUIDE.md`](docs/SOURCE_RECOVERY_GUIDE.md) |

</details>

---

## Author & License

**Created by Sankerth (`@Sankeerth28`)**

- **Software License:** Licensed under the **[MIT License](LICENSE)** — `Copyright (c) 2026 Sankerth (@Sankeerth28)`. GitHub automatically recognizes the root [`LICENSE`](LICENSE) file for open-source repository licensing.
- **Bundled Typography & Third-Party Libraries:** Offline bundled Google Fonts (`Barlow Condensed`, `Inter`, `JetBrains Mono`, `Outfit`, `Plus Jakarta Sans`) are distributed under the **SIL Open Font License 1.1** (see [`docs/FONT_LICENSES.md`](docs/FONT_LICENSES.md)). AndroidX Jetpack, Material 3, Room, and Google Filament are used under their respective Apache-2.0 licenses.
- **Health Disclaimer:** Project Beast Mode is a personal fitness and wellness tracking tool—not a medical device, diagnostic platform, contraceptive method, or substitute for licensed clinical advice.

