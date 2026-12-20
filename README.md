<div align="center">

<img src="docs/readme/readme_hero_banner.jpg" alt="Project Beast Mode — Ascension 3.0 Hero Banner" width="100%" />

<br />

# PROJECT BEAST MODE — ASCENSION 4.0

### **Your Offline-First, Living 3D RPG Personal Fitness Operating System**
*Interactive 3D Characters & 123 3D Exercises · CameraX + ML Kit Fuel Scanner · Ascension RPG & Automation · Zero-Cloud Privacy*

<p>
  <img src="https://img.shields.io/badge/Release-v2.4.4--beta_(code_21)-F5C451?style=for-the-badge&logo=android&logoColor=08090D" alt="Release v2.4.4-beta" />
  <img src="https://img.shields.io/badge/Kotlin-Jetpack_Compose_M3-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin Jetpack Compose M3" />
  <img src="https://img.shields.io/badge/3D_Engine-Filament_1.56.0_(123_Ex_%2B_3D_Chars)-C8FF2E?style=for-the-badge&logo=opengl&logoColor=08090D" alt="Filament 1.56.0 3D" />
  <img src="https://img.shields.io/badge/Database-Room_v9-38BDF8?style=for-the-badge&logo=sqlite&logoColor=08090D" alt="Room v9" />
</p>
<p>
  <img src="https://img.shields.io/badge/Widgets-15_Interactive_Native_Widgets-38BDF8?style=flat-square" alt="15 Interactive Native Widgets" />
  <img src="https://img.shields.io/badge/Privacy-100%25_Offline--First_%26_AES--256--GCM-F43F5E?style=flat-square" alt="Offline-First AES-256-GCM" />
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-F5C451?style=flat-square" alt="MIT License" /></a>
  <img src="https://img.shields.io/badge/Device_QA-Ascension_4.0_Field_Test_Ready_(Pending_Hardware)-F59E0B?style=flat-square" alt="Pending Physical Device Sign-Off" />
</p>

[App Screenshots](#app-gallery--live-compose-ui) · [Step-by-Step Workflow](#how-project-beast-mode-works--complete-app-workflow) · [30-Artwork & Living 3D RPG](#inclusive-30-artwork-character-evolution) · [3D Exercise Engine](#interactive-offline-3d-exercise-library-123--123) · [Privacy & Safety](#clinical-guardrails--zero-trust-privacy) · [Quick Start](#quick-start--local-build) · [License](#author--license)

</div>

---

## Workstation build · v2.4.4-beta (21)
> **Review branch only.** See the [GPU handoff](gpu_handoff/README.md) for eight experimental exercise pairs, two registration trials and 123 job records. No Android runtime assets changed. Phase 8.0.2 implements local InBody extraction, fresh consent after restore and actual exercise tracking. See the [final regression evidence](docs/PHASE_8_0_2_FINAL_REGRESSION_REPORT.md) and [pending device checks](docs/PHASE_8_0_2_DEVICE_ACCEPTANCE_CHECKLIST.md). Release remains blocked. The development signer cannot update the personal installation.

[Warrior Mastercraft](docs/STAGE_C4_WARRIOR_MASTERCRAFT_INTEGRATION_REPORT.md) is experimental and limited to the Level 3 Warrior in God Ascension. The other 29 configurations retain their fallback artwork. Physical device approval is pending.

The [RTX 5070 Ti workstation guide](docs/LOCAL_GPU_WORKSTATION_SETUP.md) covers Phase 5.8H-L. In a checkout, start with [the pipeline tools](tools/local_gpu_pipeline/README_LINUX_WORKSTATION.md). Review [asset provenance](docs/3D_ASSET_LICENSES.md) and [anatomical licensing](docs/HUMAN_ANATOMICAL_ASSET_LICENSES.md) before reusing assets.

## Why Project Beast Mode Exists

Most fitness apps force an uncomfortable trade-off: pay recurring subscriptions, upload intimate body and cycle telemetry to remote servers, endure rigid binary gender templates, and settle for static GIF exercises.

**Project Beast Mode — Ascension 4.0** reimagines personal transformation as a **private, local-first Living 3D RPG native Android operating system** built around six uncompromising pillars:

| Pillar | What Typical Apps Do | How Project Beast Mode Delivers |
|---|---|---|
| **Offline-First & Private** | Mandatory accounts, cloud telemetry, ad SDKs | **Room SQLite v9** on-device, zero mandatory login, **AES-256-GCM** encrypted backups (v1–v8 backward-compatible), strict Women's Health & Guardian privacy firewalls |
| **Reliable Fuel Scanner & Less Logging** | Broken barcode scanners or meal buttons opening gallery | **Phase 6.2 Fuel Scanner** (fullscreen **CameraX 1.5.0** live preview, **ML Kit** GS1 barcode scanner + Indian FSSAI label OCR + Capture Review + exact `activeDate` logging), **15 Interactive Native Widgets**, **Universal Quick Log** & **Instant Command** bar |
| **Living 3D Characters & Ascension RPG** | Static avatars & pay-to-win loot boxes | **3 rigged Filament 3D Character Paths** (21 joints, 11 live modular equipment nodes, 9 animation clips, 360° orbit + 1-tap toggle to 30 2D portraits), **7 rest-protected Virtual RPG Attributes**, **6-branch / 18-node Skill Tree**, **24 earned cosmetics**, swappable Quests & **6 pausable Boss Campaigns** |
| **Intelligent Offline Automation** | Repetitive check-ins & hallucinated AI advice | **Automation Control Centre** (`AUTOMATION_CENTRE`): Offline Morning Briefing, Smart Training Prep, allergy-safe Smart Nutrition Prep, Automatic 7d/30d Summaries, and **Beast Coach** grounded in verified Room data with hard **Beast Guardian** non-override protection |
| **PRIME · TRAIN · RECOVER & Beast Guardian** | Skip warm-ups/cooldowns or push through joint pain | Full **READINESS → PRIME → RAMP-UP → TRAIN → RESET → RECOVER** lifecycle, deterministic offline **Beast Guardian** (10 red flags, 15-region Front/Back Body Map, streak-protected Safe Stops), and **Heuristic Muscle Recovery** estimates |
| **Interactive Offline 3D Form & Personalization** | Low-res looping GIFs & hardcoded binary presets | **Filament 1.56.0** PBR 3D viewer with **123 animated exercise GLBs**, runtime **Neutral / Masculine / Feminine** anatomical scaling, decoupled physiological vs. gender inputs, and clinical auto-activation safety guardrails |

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
| **2. Check Your Daily Plan** | Glance at your Home Command Dashboard each morning to see today's workout or active recovery day, remaining calories/protein, step count, water intake, and XP bar. | Aggregates live Room SQLite totals, syncs your rank portrait & daily missions, and updates all **15 native home-screen widgets** offline. Tap `+250ml` or `+500ml` to log hydration in one touch. | *Home Command Dashboard* |
| **3. Train With 3D Form** | Follow the full **`READINESS → PRIME → RAMP-UP → TRAIN → RESET → RECOVER`** lifecycle across **123 animated offline 3D exercises** (`96/96` original catalog + `27` prep/mobility/recovery). Orbit the 3D demonstrator, check highlighted target muscles, and let **Beast Guardian** flag red flags or discomfort. | **Filament 1.56.0** streams local GLBs from a bounded `8 MiB` LRU cache with single-flight loading, isolates warm-up ramp-up sets from PR/volume calculations, runs your rest timer, and awards training XP automatically. | *Training Arena, 3D Viewer & Active Workout* |
| **4. Fuel Smart & Safely** | Log Indian & household meals by quick tap, **Voice Log**, **EN/HI/TE AI Nutrition NLP**, label OCR, or optional **AI Meal Photo**. Browse allergy-aware recipes, meal plans, and grocery lists. | Updates live calorie rings, protein floor gaps, fibre, and 7-day rolling averages. Unknown ingredients are flagged transparently rather than guessed, and manual targets are never silently overwritten. | *Household Nutrition Engine* |
| **5. Recover & Track Private Health** | Log sleep duration/quality, soreness, body discomfort, and body measurements. If you explicitly opt in, log cycle dates and symptoms privately in **Goddess Health** and take streak-protected Safe Stops or rest days. | Stores sensitive cycle/symptom and discomfort logs in isolated on-device tables (`menstrual_cycles`, `wellness_symptom_logs`, `body_discomfort_reports`) strictly blocked from widgets, ordinary CSV/PDF exports, and default AI prompts. | *Recovery Hub & Opt-In Goddess Health* |
| **6. Evolve & Back Up Privately** | Review your weekly trends, watch your character rank up from **Rank 0 → Rank 9**, unlock themes & trophies, and export a password-protected backup whenever you switch phones. | **AscensionEngine** resolves deterministic XP (`0 → 100,000`), unlocks 30 unique portraits & **38 achievements**, and encrypts backups in-memory using **AES-256-GCM + PBKDF2-HMAC-SHA256** (`210,000` iterations) with atomic transactional rollback on corrupt imports. | *Character Evolution, Weekly Review & Backup Vault* |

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

## Interactive Offline 3D Exercise Library (123 / 123)

Powered by **Google Filament 1.56.0** with a reusable 21-joint procedural skeletal rig and modular equipment builders, **all 96/96 original catalog exercises plus 27 deduplicated Stage F4 prep, mobility, and recovery movements (123 / 123 total)** ship with offline interactive 3D demonstrations (`6.58 MiB` APK-compressed / `22.71 MiB` uncompressed GLB payload, bounded `8 MiB` LRU cache, single-flight loader, and dynamic resistance-band/cable glTF animation tracks).

Users can switch the 3D demonstrator's build independently of their profile via a runtime **Neutral / Masculine / Feminine** anatomical frame selector engineered with zero-compounding normalized transforms and inverse limb-shear compensation.

<p align="center">
  <img src="docs/previews/expanded_123_three_frame_verification.png" alt="Three Anatomical Frame Verification across 123 3D Exercises" width="100%" /><br />
  <sub><b>Off-Device 3-Frame Proof:</b> Runtime Neutral, Masculine, and Feminine anatomical proportions verified across all 123 animated GLB models</sub>
</p>

<p align="center">
  <img src="docs/previews/complex_movements_deep_inspection.png" alt="12 Complex Movements Deep Inspection Multi-Frame Plate" width="100%" /><br />
  <sub><b>5-Frame Rep Trajectories (12 Complex Spotlight Movements):</b> Full-range biomechanical motion paths across squats, deadlifts, swings, conditioning &amp; mobility</sub>
</p>

> **Honest 3D Verification Status (`v2.3.1-beta`):**
> `structurallyValidated = 123/123` · `visualPreviewReviewed = 123/123` · `deviceRenderedVerified = 0/123` · `techniqueValidated = 0/123`.
> See the complete 123-row audit table in [`docs/COMPLETE_123_EXERCISE_ACCEPTANCE_MATRIX.md`](docs/COMPLETE_123_EXERCISE_ACCEPTANCE_MATRIX.md) (including transparent documentation of a minor `8.76°` loop-wrap seam on `warmup_leg_swings_lat`).

---

## Clinical Guardrails & Zero-Trust Privacy

Project Beast Mode is engineered to protect real users—not optimize engagement metrics at the expense of health or dignity.

- **Beast Guardian Offline Safety Engine**: Evaluates **10 explicit red flags** and a **15-region Front/Back Body Map** (zero green "cleared" state), blocks widget/Quick-Log set logging during active `EMERGENCY_GUIDANCE`, `SEEK_MEDICAL_ASSESSMENT`, `STOPPED_SAFETY`, or `PAIN`/`CLINICIAN_RESTRICTION` states, pauses active workout drafts & cancels ongoing notifications on Safe Stop, and resists Universal Undo reversal.
- **Clinical Safety Auto-Activation Blocks**: Profiles indicating age `< 18`, Pregnancy, Breastfeeding, Postpartum recovery, Eating-Disorder support, or Medical Supervision automatically disable aggressive calorie deficits, streak-shaming nudges, unsafe workout templates, and weight-loss widget deltas across goals, missions, reminders, weekly reviews, and offline coaching.
- **Science-Backed & Transparent Math**: Uses **Mifflin–St Jeor** BMR with explicit `±7–10%` metabolic variance ranges, transparent unvalidated midpoint disclosure for `UNSPECIFIED` physiological sex, WHO sex-specific waist-to-hip cutoffs (`>= 0.85` Female, `>= 0.90` Male, non-clinical neutral note for `UNSPECIFIED`), and explicitly labeled **Heuristic Muscle Recovery Estimates** with zero pseudoscientific claims.
- **Diet, Allergy & Unknown-Ingredient Honesty**: Filters foods, templates, recipes, grocery lists, appliances, supplements, and coaching prompts by dietary preference and allergies—explicitly flagging unknown ingredients instead of assuming safety.
- **Opt-In Goddess Health & Discomfort Privacy Firewall**: Strictly **OFF** by default (`womenHealthEnabled = false`) and never auto-enabled. Stored solely in local Room tables (`menstrual_cycles`, `wellness_symptom_logs`, `body_discomfort_reports`), blocked from all **15 native widgets** and notifications, omitted from ordinary JSON/CSV/PDF exports and AI prompts by default, paired with non-medical disclaimers and one-tap sensitive-data wipe.
- **Authenticated Encrypted Backups**: Password-protected **AES-256-GCM + PBKDF2-HMAC-SHA256 (`210,000` iterations)** with in-memory GZIP, AAD header binding, zero plaintext temp files, backward-compatible restore (`v1`/`v5`/`v6`/`v7`), and atomic transactional rollback on corrupted imports.

---

## Engineering Baseline & Tech Stack

| Dimension | Workstation source (`v2.4.4-beta`) |
|---|---|
| **Application ID / Namespace** | `com.aistudio.beastmode.gkpxqv` / `com.example` |
| **Version & Target SDK** | `versionCode = 21` · `versionName = "2.4.4-beta"` · `minSdk 24` · `targetSdk 36` · `compileSdk 36.1` |
| **UI & Widgets** | Jetpack Compose (Material 3) · **15 Interactive Native Widgets** (`>=11sp` accessible, Guardian-gated) · Universal Quick Log |
| **Local Database** | Room v9 with migrations through `MIGRATION_8_9` |
| **3D Engine & Assets** | **Filament 1.56.0** · **123 / 123 Animated GLBs** (`96` original + `27` prep/recovery) + `240×150` thumbnails · **30 Character Artworks** |
| **Optional Cloud AI** | **Firebase AI Logic (Gemini)** for Coach / Voice / Meal Photo (opt-in, OFF by default) + full offline EN/HI/TE deterministic parser |
| **Verification history** | [Test report](docs/TEST_REPORT.md) · [Device checklist](docs/PHYSICAL_DEVICE_TEST_CHECKLIST_ASCENSION4.md) |
| **Physical Device & Clinical Sign-Off** | **NOT YET EXECUTED ON HARDWARE** — execute [`docs/SEVEN_DAY_PHYSICAL_DEVICE_FIELD_TEST_GUIDE.md`](docs/SEVEN_DAY_PHYSICAL_DEVICE_FIELD_TEST_GUIDE.md) & [`docs/CLINICAL_AND_TECHNIQUE_REVIEW_CHECKLIST.md`](docs/CLINICAL_AND_TECHNIQUE_REVIEW_CHECKLIST.md) |

---

## Quick Start & Local Build

On Windows use `.\gradlew.bat` for the tasks below. The verified workstation uses a short existing local temporary directory `D:\b802` for process-scoped TEMP, TMP and Java's java.io.tmpdir, with two workers and Gradle parallel execution disabled. A new debug key cannot update an app signed by a different key. Follow the [isolated test checklist](docs/PHASE_8_0_2_DEVICE_ACCEPTANCE_CHECKLIST.md).

Use JDK 21 and Android SDK 36.1 with Build Tools 36.0.0. The first build downloads dependencies. Core features run offline. For a fresh checkout, generate the same local debug key type as the [build workflow](.github/workflows/build-apk.yml). Keep this file private and use a separate key for releases.

```bash
test -f debug.keystore || keytool -genkeypair -keystore debug.keystore -storepass android -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
```

```bash
# 1. Verify Kotlin compilation
./gradlew :app:compileDebugKotlin --no-daemon

# 2. Run JVM and Robolectric tests
./gradlew :app:testDebugUnitTest --no-daemon

# 3. Run Android Lint verification
./gradlew :app:lintDebug --no-daemon

# 4. Assemble installable debug APK
./gradlew :app:assembleDebug --no-daemon
```

> **Optional AI Setup:** All workouts, 123 3D demonstrations, Beast Guardian safety rules, nutrition tracking, personalization, RPG progression, 15 widgets, and encrypted backups work completely offline without cloud configuration. To enable live Gemini-powered Beast Coach responses or AI Meal Photo previews, provide your own Firebase project configuration (`app/google-services.json`) as documented in [`docs/SOURCE_RECOVERY_GUIDE.md`](docs/SOURCE_RECOVERY_GUIDE.md).

---

## Roadmap

- **Completed (`Phases 1 – 6.1 & 5.8D/E/F/G`, `v2.3.1-beta`)**: Core fitness & nutrition OS, Room v7 (59 tables), 15 interactive native widgets, Universal Quick Log, offline EN/HI/TE AI Nutrition + optional Firebase AI Logic, Universal Personalization Engine, Clinical Safety Guardrails, AES-256-GCM Backups, **123/123 Animated 3D Exercises**, 30 Unique Character Artworks, **PRIME · TRAIN · RECOVER & Beast Guardian**, and full Phase 5.8G acceptance hardening.
- **Immediate Blocking Gates**:
  1. Execute the **7-Day Physical-Device Field Test** ([`docs/SEVEN_DAY_PHYSICAL_DEVICE_FIELD_TEST_GUIDE.md`](docs/SEVEN_DAY_PHYSICAL_DEVICE_FIELD_TEST_GUIDE.md)) across physical Android hardware & launchers.
  2. Complete **Qualified Clinical & Strength-Coach Review** ([`docs/CLINICAL_AND_TECHNIQUE_REVIEW_CHECKLIST.md`](docs/CLINICAL_AND_TECHNIQUE_REVIEW_CHECKLIST.md)).
- **Next Planned Milestones (After Hardware & Clinical Sign-Off)**: Release AAB ABI-split + R8 hardening, optional Stage F5 3D loop/coach polish, and **Beast Squad** (separate opt-in social phase kept strictly decoupled from local-first health tables).

---

<details>
<summary><b>Documentation Index</b></summary>

| Category | Documents |
|---|---|
| **Phase 5.8G Acceptance & Field Test** | [`docs/COMPLETE_123_EXERCISE_ACCEPTANCE_MATRIX.md`](docs/COMPLETE_123_EXERCISE_ACCEPTANCE_MATRIX.md) · [`docs/PHASE_5_8G_TRAINING_LIFECYCLE_REGRESSION_REPORT.md`](docs/PHASE_5_8G_TRAINING_LIFECYCLE_REGRESSION_REPORT.md) · [`docs/PHASE_5_8G_BEAST_GUARDIAN_SAFETY_REPORT.md`](docs/PHASE_5_8G_BEAST_GUARDIAN_SAFETY_REPORT.md) · [`docs/CLINICAL_AND_TECHNIQUE_REVIEW_CHECKLIST.md`](docs/CLINICAL_AND_TECHNIQUE_REVIEW_CHECKLIST.md) · [`docs/PHASE_5_8G_DATABASE_MIGRATION_REPORT.md`](docs/PHASE_5_8G_DATABASE_MIGRATION_REPORT.md) · [`docs/PHASE_5_8G_WIDGET_ACCEPTANCE_REPORT.md`](docs/PHASE_5_8G_WIDGET_ACCEPTANCE_REPORT.md) · [`docs/PHASE_5_8G_LINT_AND_PERFORMANCE_REPORT.md`](docs/PHASE_5_8G_LINT_AND_PERFORMANCE_REPORT.md) · [`docs/SEVEN_DAY_PHYSICAL_DEVICE_FIELD_TEST_GUIDE.md`](docs/SEVEN_DAY_PHYSICAL_DEVICE_FIELD_TEST_GUIDE.md) |
| **Release & Status** | [`CHANGELOG.md`](CHANGELOG.md) · [`docs/PROJECT_STATUS.md`](docs/PROJECT_STATUS.md) · [`docs/RELEASE_MANIFEST.md`](docs/RELEASE_MANIFEST.md) · [`docs/NEW_CHAT_HANDOFF.md`](docs/NEW_CHAT_HANDOFF.md) · [`docs/BACKLOG.md`](docs/BACKLOG.md) |
| **Phase 5.9 / 6 / 5.8F Audits** | [`docs/XP_PROGRESSION_SPECIFICATION.md`](docs/XP_PROGRESSION_SPECIFICATION.md) · [`docs/PHASE_6_1_ACCEPTANCE_AUDIT_REPORT.md`](docs/PHASE_6_1_ACCEPTANCE_AUDIT_REPORT.md) · [`docs/PHASE_5_9_AUDIT_AND_BUG_REGISTER.md`](docs/PHASE_5_9_AUDIT_AND_BUG_REGISTER.md) · [`docs/PHASE_5_9_PERSONA_TEST_REPORT.md`](docs/PHASE_5_9_PERSONA_TEST_REPORT.md) |
| **3D Engine & Exercises** | [`docs/PHASE_5_8_3D_EXPANSION.md`](docs/PHASE_5_8_3D_EXPANSION.md) · [`docs/3D_ASSET_MANIFEST.md`](docs/3D_ASSET_MANIFEST.md) · [`docs/3D_GENERATION_PIPELINE.md`](docs/3D_GENERATION_PIPELINE.md) · [`docs/3D_ANIMATION_QUALITY_REPORT.md`](docs/3D_ANIMATION_QUALITY_REPORT.md) · [`docs/EXERCISE_LIBRARY.md`](docs/EXERCISE_LIBRARY.md) |
| **Personalization, Health & Security** | [`docs/PERSONALIZATION_ENGINE.md`](docs/PERSONALIZATION_ENGINE.md) · [`docs/WOMENS_HEALTH_MODULE.md`](docs/WOMENS_HEALTH_MODULE.md) · [`docs/BACKUP_SECURITY.md`](docs/BACKUP_SECURITY.md) · [`docs/PRIVACY_AND_SECURITY.md`](docs/PRIVACY_AND_SECURITY.md) · [`docs/AI_PRIVACY_AND_SECURITY.md`](docs/AI_PRIVACY_AND_SECURITY.md) |
| **Architecture & Build** | [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) · [`docs/DATABASE_MIGRATIONS.md`](docs/DATABASE_MIGRATIONS.md) · [`docs/FONT_LICENSES.md`](docs/FONT_LICENSES.md) · [`docs/BUILD_AND_RECOVERY.md`](docs/BUILD_AND_RECOVERY.md) · [`docs/SOURCE_RECOVERY_GUIDE.md`](docs/SOURCE_RECOVERY_GUIDE.md) |
| **Product and design** | [Requirements](docs/PRODUCT_REQUIREMENTS.md) · [Redesign plan](docs/ASCENSION_REDESIGN_PLAN.md) · [Asset inventory](docs/ASSET_INVENTORY.md) |
| **Earlier milestones** | [Beta notes](docs/BETA_RELEASE_NOTES.md) · [Phase 5.5](docs/PHASE_5_5_IMPLEMENTATION.md) · [Phase 5.6 audit](docs/PHASE_5_6_AUDIT.md) · [Phase 5.9 traceability](docs/PHASE_5_9_REQUIREMENTS_TRACEABILITY.md) |
| **Device testing** | [3D checklist](docs/3D_DEVICE_TEST_CHECKLIST.md) · [Friends beta](docs/FRIENDS_BETA_DEVICE_CHECKLIST.md) · [Device report](docs/PHYSICAL_DEVICE_TEST_REPORT.md) |

</details>

---

## Author & License

**Created by Sankerth (`@Sankeerth28`)**

- **Software License:** Licensed under the **[MIT License](LICENSE)** — `Copyright (c) 2026 Sankerth (@Sankeerth28)`. GitHub automatically recognizes the root [`LICENSE`](LICENSE) file for open-source repository licensing.
- **Bundled Typography & Third-Party Libraries:** Offline bundled Google Fonts (`Barlow Condensed`, `Inter`, `JetBrains Mono`, `Outfit`, `Plus Jakarta Sans`) are distributed under the **SIL Open Font License 1.1** (see [`docs/FONT_LICENSES.md`](docs/FONT_LICENSES.md)). AndroidX Jetpack, Material 3, Room, and Google Filament are used under their respective Apache-2.0 licenses.
- **Health Disclaimer:** Project Beast Mode is a personal fitness and wellness tracking tool—not a medical device, diagnostic platform, contraceptive method, or substitute for licensed clinical advice.

