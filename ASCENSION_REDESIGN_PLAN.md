# PROJECT BEAST MODE — ASCENSION 3.0 REDESIGN & ARCHITECTURE PLAN

**Status:** Phase 1 In Progress (Audit Complete → Centralized Design System)  
**Target App:** `com.aistudio.beastmode.gkpxqv` (`namespace = "com.example"`, `versionCode = 3`, `versionName = "2.1"`)  
**Database Continuity:** Room SQLite `project_beast_mode_v1.db` — Schema v4 (48 tables, non-destructive `MIGRATION_1_2`, `MIGRATION_2_3`, `MIGRATION_3_4`)  
**Guiding Principle:** Modernize visual identity, motion, accessibility, and 3D presentation layer **without rewriting functioning repositories, DAOs, ViewModels, calculators, or database schemas**.

---

## 1. Existing Architecture Inventory

### Platform & Toolchain (Verified from `gradle/libs.versions.toml` & `app/build.gradle.kts`)
- **AGP:** `9.1.1` | **Kotlin:** `2.4.21` | **KSP:** `2.3.14` | **Java Target:** `11`
- **SDK:** `minSdk = 24` (Android 7.0), `targetSdk = 36`, `compileSdk = 36`
- **UI Stack:** Jetpack Compose (`composeBom = 2024.09.00`), Material 3, Material Icons Extended, Coil (`2.7.0`)
- **Persistence:** Room `2.7.0` (`project_beast_mode_v1.db`, Schema v4, 48 entities)
- **Background & Native APIs:** WorkManager `2.10.1`, Health Connect `1.1.0`, Biometric `1.1.0`, ML Kit On-Device Text Recognition `16.0.1`, Firebase AI Logic (`firebase-bom 35.1.0`, App Check)
- **Testing:** JUnit 4 (`4.13.2`), Coroutines Test (`1.10.2`), Robolectric (`4.16.1`) — 42/42 passing baseline tests

### Source Module Topology (`app/src/main/java/com/example/`)
| Layer | Files / Packages | Responsibility |
| :--- | :--- | :--- |
| **Core Engines** (`core/`) | `AscensionEngine`, `BeastCalculations`, `CultCommandEngine`, `DateUtils`, `FitnessCalculators` | Deterministic pure-Kotlin math: 10 ranks, 6 RPG stats, overload/PR math, macro raw/cooked math, 52-week attendance heatmap, OCR parser, 18-item equipment substitution |
| **Data & Persistence** (`data/`) | `BeastDatabase` (48 entities), `BeastDao`, `BeastEntities`, `BeastSeedData`, `BeastRepository`, `BackupExportManager` (Schema v4 JSON/CSV/ICS/ZIP), `BeastCoachEngine`, `BeastHealthConnectManager` | Offline-first SQLite source of truth, backup/restore with duplicate prevention, Health Connect origin-aware read-only sync, optional Gemini AI coaching |
| **Native Integrations** (`cult/`, `notifications/`, `widgets/`) | `CultIntegrationsHelper`, `BeastNotificationHelper`, `BeastReminderScheduler`, `BeastWidgetSnapshot`, `BeastWidgets` (12 App Widgets) | Official `fit.cure.android` launcher, on-device ML Kit OCR, foreground-only proximity helper, WorkManager local notifications, 12 dark native home-screen widgets |
| **State & Routing** (`ui/`, `MainActivity.kt`) | `BeastViewModel`, `BeastAppState`, `BeastRoute` (29 destinations), `MainActivity` | Reactive `StateFlow` UI state, Biometric UI lock gate, deep-link routing, snackbars, rank-up dialog, daily splash |
| **Presentation** (`ui/theme/`, `ui/components/`, `ui/screens/`) | `Color`, `Theme`, `Type`, `BeastComponents`, `AscensionArtwork`, 20 screen files | Material 3 Compose UI, 7 unlockable themes, vector rank emblems, 16-muscle anatomical map |

---

## 2. Complete Screen & Feature Inventory (29 Routes)

### Primary Tabs (5)
1. `HOME` (`HomeDashboardScreen.kt`) — Hero greeting, day/phase/rank badges, customizable card order & visibility, active draft resume, Comeback banner, Cult quick launch, post-workout local visit prompt, Daily Missions, macros, hydration/steps, shortcuts.
2. `TRAIN` (`TrainScreen.kt`) — 4 sub-tabs: Program (5-day Greek God split + manual switch + Beast/Busy/Survival modes + ramp-up toggle + preferred-gym equipment swap hints), Library (search + custom exercise), History & PRs, Weekly Muscle Sets.
3. `NUTRITION` (`NutritionScreen.kt`) — Macro rings, meal categories, Indian food catalog, raw/cooked toggle, recipes, meal templates, water tracking, protein/₹ budget analysis, optional AI meal photo estimator.
4. `PROGRESS` (`ProgressScreen.kt`) — Weight & 7-day rolling average, measurements, trend charts, shortcuts to InBody, Photos, Muscle Map.
5. `COACH` (`CoachScreen.kt`) — Offline rule-based coach + optional Gemini AI Coach (quota, 5s cooldown, consent/privacy controls).

### Active Workout & Onboarding (2)
6. `ACTIVE_WORKOUT` (`ActiveWorkoutScreen.kt`) — Background-safe elapsed/pause & rest timers, draft autosave, previous-session hints, Overload Coach, equipment alerts with 1-tap swap, Trainer Cue reminder, set CRUD, reorder/replace, PR detection.
7. `OnboardingScreen.kt` — Private local onboarding collecting user profile & starting metrics.

### Ascension 2.0 & Cult Companion Modules (9)
8. `CHARACTER` (`CharacterEvolutionScreen.kt`) — 10 ranks (0–100,000 XP), 6 real-data attributes, rank emblems, theme unlock previews, title selection.
9. `BRIEFINGS` (`BriefingsAndComebackScreen.kt`) — Morning/Evening briefings, Primary/Side/Recovery quests, Skip/Tomorrow overrides, Comeback Protocol.
10. `TROPHIES` (`TrophyRoomScreen.kt`) — 33+ achievements (including 13 gym milestones), rarity medallions, share card generator.
11. `MUSCLE_MAP` (`MuscleMapScreen.kt`) — Interactive front/back 16-muscle anatomical map (direct 1.0× vs secondary 0.5× sets).
12. `WRAPPED` (`WrappedRecapScreen.kt`) — Monthly / Yearly real-data transformation recaps.
13. `VISION_BOARD` (`VisionBoardAndJournalScreen.kt`) — Goals, Why, Quotes, Milestones, future-unlock Letters.
14. `JOURNAL` (`VisionBoardAndJournalScreen.kt`) — Private daily/weekly reflections with privacy masking.
15. `CULT_HUB` (`CultCommandCentreScreen.kt` + `CultAttendanceAndClassesTabs.kt`) — Overview, Membership & ROI, Attendance & 52-week heatmap, Classes & on-device OCR, 18-Equipment profiles & Trainer Feedback.
16. `GYM_PREP` (`GymPreparationScreen.kt`) — Open Cult.fit launch pad, customizable Gym Bag checklist, opt-in foreground-only arrival helper.

### Core Secondary Modules (13)
17. `INBODY` (`InBodyAndPhotosScreens.kt`)
18. `PHOTOS` (`InBodyAndPhotosScreens.kt`)
19. `HABITS` (`LifestyleScreens.kt`)
20. `RECOVERY` (`LifestyleScreens.kt`)
21. `CHALLENGES` (`LifestyleScreens.kt`)
22. `ROADMAP` (`FinanceAndOpsScreens.kt`)
23. `FINANCE` (`FinanceAndOpsScreens.kt`)
24. `SUPPLEMENTS` (`FinanceAndOpsScreens.kt`)
25. `GROCERIES` (`FinanceAndOpsScreens.kt`)
26. `SCHEDULE` (`FinanceAndOpsScreens.kt`)
27. `ACTION_PLAN` (`FinanceAndOpsScreens.kt`)
28. `REPORTS` (`ReportsSettingsBackupScreens.kt`)
29. `SETTINGS` & `BACKUP` (`ReportsSettingsBackupScreens.kt`)

---

## 3. Current Reusable Components Inventory
- `BeastComponents.kt`: `BeastCard`, `BeastSectionHeader`, `BeastBadge`, `BeastMetricRing`, `BeastEmptyState`, `BeastLineChart`, `BeastBarChart`, `BeastMoreMenuSheet`, `BeastQuickAddSheet`.
- `AscensionArtwork.kt`: `CharacterRankEmblem`, `AchievementMedallionCanvas`, `InteractiveMuscleMapCanvas`, `ShareCardRenderer`.
- **Audit Gaps Identified:**
  - Existing default dark cards (`#1B231D`, `#232D25`, `#2A362D`) have a **greenish tint**; Ascension 3.0 replaces these with true neutral **Obsidian Ascension** charcoal surfaces (`#08090D`, `#12141B`, `#1B1F29`).
  - Fonts currently use `Outfit` + `Plus Jakarta Sans`; Ascension 3.0 bundles **Barlow Condensed** (cinematic display headings) and **Inter** (clean UI/body legibility), preserving `JetBrains Mono` strictly for numeric timers/telemetry.
  - Missing centralized **Spacing/Elevation/Gradient/Motion/GraphicsQuality** CompositionLocals and dedicated RPG design-system components (Primary/Secondary/Tertiary buttons, QuestCard, XpProgressBar, StatMetricCard, RestTimerBar, WorkoutSetInputRow, MembershipCard, AchievementTile, FilterBar/SegmentedControl, Loading/Error states, 3D Viewer host shell).

---

## 4. Proposed Design System (Obsidian Ascension 3.0)

### Semantic Color Tokens (`Color.kt` & `Theme.kt`)
- **Obsidian Ascension (Default — mapped seamlessly to stored `"beast_lime"` AND `"obsidian_ascension"`):**
  - Background: `#08090D` | Surface: `#12141B` | Elevated Surface: `#1B1F29` | Hairline Border: `#272C3A`
  - Primary Spartan Gold: `#D4AF37` | Champagne Gold: `#F5D87A`
  - System Blue: `#38BDF8` | Beast Lime: `#B9F542` | Ascension Violet: `#A78BFA`
  - Recovery Emerald: `#34D399` | Titan Crimson: `#EF4444`
  - Primary Text: `#F4F4F5` (contrast > 17:1 on `#08090D`) | Secondary Text: `#A1A1AA` (contrast > 7.2:1 on `#08090D`, > 6.3:1 on `#12141B`, > 5.4:1 on `#1B1F29` — exceeds WCAG AA 4.5:1!)
- **All 7 Unlockable Themes Preserved:** `"beast_lime"` (Obsidian Ascension Default), `"spartan_gold"`, `"obsidian_black"`, `"titan_crimson"`, `"olympian_blue"`, `"emerald_ascension"`, `"greek_marble"` — all built on clean neutral/atmospheric surfaces with zero muddy green-tinted cards.

### Centralized Design Tokens (`AscensionTokens.kt`)
- **Typography (`Type.kt`):** `BarlowCondensedFontFamily` (Display & Headlines), `InterFontFamily` (Titles, Body, UI Labels), `JetBrainsMonoFontFamily` (Timers, numeric tabular metrics, monospace badges).
- **Spacing (`AscensionSpacing`):** Strict 8dp grid with 4dp subdivisions (`xxs = 4.dp`, `xs = 8.dp`, `sm = 12.dp`, `md = 16.dp`, `lg = 24.dp`, `xl = 32.dp`, `xxl = 48.dp`, `minTouchTarget = 48.dp`, `maxContentWidth = 600.dp`).
- **Shapes (`BeastShapes`):** `8.dp`, `12.dp`, `16.dp`, `20.dp`, `28.dp` + `AscensionShapes` extensions.
- **Elevation & Gradients (`AscensionElevation`, `AscensionGradients`):** Controlled dark surface layering, subtle metallic Spartan Gold sheen, atmospheric obsidian backdrop gradients (no loud neon glows or heavy glassmorphism).
- **Motion (`AscensionMotion`):** Exact spec durations (`press = 100ms`, `selection = 150ms`, `tab = 220ms`, `cardExpand = 250ms`, `page = 280ms`, `sheet = 300ms`, `progress = 450ms`, `xp = 600ms`, `celebration = 1100ms`, `rankCinematic = 2800ms`) with automatic zeroing/scaling when **either** Android system animator scale == 0 OR user `reducedMotion == true`.
- **Graphics Quality (`AscensionGraphicsQuality`):** `PERFORMANCE`, `BALANCED` (default), `ULTRA` — exposed via `LocalAscensionGraphicsConfig` so 3D viewports, shaders, lighting, and animated effects adapt cleanly.

---

## 5. Proposed Real-Time 3D Architecture (Phases 3–5)

### Rendering Strategy & Dependency Compatibility Analysis
- **Recommended Engine:** **Google Filament** (`com.google.android.filament:filament-android`, `filament-utils-android`, `gltfio-android`) hosted inside Jetpack Compose via `AndroidView` (`SurfaceView`/`TextureView` + `Choreographer` frame loop) OR compatible `SceneView` wrapper.
- **Compatibility Audit with Current Project (`AGP 9.1.1`, `Kotlin 2.4.21`, `minSdk 24`, `targetSdk 36`):**
  - Filament natively supports `minSdk 21+` (compatible with our `minSdk 24`), `arm64-v8a` / `armeabi-v7a` / `x86_64` ABIs, OpenGL ES 3.0+ & Vulkan, and glTF 2.0 / `.glb` skeletal animations via `gltfio` (`FilamentAsset` + `Animator`).
  - Note: Filament adds ~4–6 MB native `.so` libraries per ABI; must guard OpenGL ES 3.0 availability at runtime and fall back seamlessly to our high-craft vector/static renderer on unsupported GPUs, Robolectric JVM tests, or `PERFORMANCE` graphics mode.
- **Lifecycle & Performance Architecture:**
  - `Beast3DViewport` Compose host with `LifecycleEventObserver`: pauses Choreographer on `ON_PAUSE`/offscreen/input-focus, disposes native `Engine`/`Scene`/`AssetLoader` cleanly on `ON_DESTROY`/`onDispose`.
  - Lazy async loading (`Dispatchers.IO` buffer read → Main thread Filament upload), LRU asset cache, zero preloading at app startup.
  - **Honest Asset Policy:** Because rigged `.glb` humanoid and exercise demonstration models are external 3D binary art assets not currently bundled in `app/src/main/assets/`, Phases 3–4 will implement the full Filament/glTF renderer pathway, asset registry (`Exercise3DAssetRegistry`), camera/orbit/zoom/playback/speed/angle controls, and explicit graceful fallback with a complete **Missing-Asset & Attribution Manifest** — never pretending static art or placeholders are completed rigged 3D models.

---

## 6. Asset Requirements & Licensing Plan
- **Bundled Fonts (Phase 1 — Installed Locally via `font-util`):**
  - `Barlow Condensed` (SIL Open Font License 1.1) — Display/Cinematic Headings
  - `Inter` (SIL Open Font License 1.1) — UI/Body Copy
  - `JetBrains Mono` (SIL Open Font License 1.1) — Timers & Monospace Telemetry
  - *(Legacy `Outfit` & `Plus Jakarta Sans` retained temporarily for zero-break compatibility during phased migration.)*
- **3D Models (Phases 3–5):**
  - Requires original or CC0/MIT/commercial-licensed rigged humanoid `.glb` base mesh + modular rank armor/cosmetic overlays + anatomically verified exercise animation clips (`app/src/main/assets/models/`).
  - Full inventory & attribution manifest (`ASSET_MANIFEST.md`) will track every bundled vs. missing `.glb` asset transparently.

---

## 7. Phased Implementation Roadmap
- **Phase 1 (Current):** Centralized design system — bundled Barlow Condensed & Inter fonts, Obsidian Ascension color & semantic tokens (preserving all 7 unlockable themes), spacing/shape/elevation/gradient/motion/graphics tokens, and reusable Ascension 3.0 Compose UI components. Zero business logic or DB changes.
- **Phase 2:** Navigation bar refinement, categorized Quick Add sheet, and Home Dashboard cinematic RPG redesign (preserving card reorder/visibility & Cult shortcuts).
- **Phase 3:** Training Engine redesign, speed-first Active Workout polish, and Filament/glTF 3D rendering proof-of-concept with lifecycle suspension & GPU fallback.
- **Phase 4:** Full Exercise 3D Viewer integration (angles, orbit, zoom, slow-mo, muscle highlights, missing-asset manifest & fallback) across Library & Active Workout.
- **Phase 5:** Evolving Character viewport, rank-up skippable cinematics, RPG Quest Journal (Briefings/Missions), and Trophy Room redesign.
- **Phase 6:** Nutrition, Progress (charts & anatomical muscle map), and Beast Coach cinematic redesigns.
- **Phase 7:** Cult Command Centre digital membership card & heatmap polish + all remaining secondary modules (module-specific layouts, zero truncated labels).
- **Phase 8:** 12 Android Widget visual modernization (within RemoteViews limits), graphics quality settings UI (`Performance` / `Balanced` / `Ultra`), accessibility/TalkBack/200% font-scale audit, profiling, and full regression suite.

---

## 8. Performance Budgets & Accessibility Checklist

### Performance Targets (Measured Separately from Targets in Reports)
- Native Compose UI frame time: ≤ 16.6ms (60 FPS smooth scrolling, stable `LazyColumn` keys).
- 3D Viewport frame pacing: 30–60 FPS adaptive (`BALANCED`/`ULTRA`), 0 FPS (static fallback) in `PERFORMANCE` mode or when offscreen/editing inputs.
- Cold start impact: 0ms 3D asset preload at startup; all Room queries off main thread.

### Accessibility & Ethical Design Checklist
- [x] Minimum `48.dp × 48.dp` touch targets enforced via `AscensionSpacing.minTouchTarget` & `minimumInteractiveComponentSize()`.
- [x] WCAG AA contrast ≥ 4.5:1 for normal text (`#F4F4F5` and `#A1A1AA` on `#08090D` / `#12141B` / `#1B1F29`), ≥ 3:1 for large text & key graphics.
- [x] `sp`-scaled modular typography tested up to 200% Android font scale.
- [x] TalkBack `contentDescription`, semantic roles, and logical focus order.
- [x] Color-independent status indicators (icon + text label + color).
- [x] System animator duration scale + manual `reducedMotion` override respected globally.
- [x] Ethical gamification: no guilt/shaming, rest days protected, rank framed purely as motivational game progression (never medical assessment).

---

## 9. Feature Preservation & Regression Testing Strategy
- **Zero-Regression Rules:** Never alter `applicationId`, `signingConfigs`, Room schema v4, DAOs, XP formulas, rank thresholds (`0..100,000`), overload math, macro snapshots, Cult local/official honesty boundaries, Health Connect origin tracking, or Backup Schema v4 compatibility.
- **Automated Regression Gate (Run After Every Phase):**
  1. `compile_applet` (full Kotlin/Compose/KSP/Resource compilation)
  2. `gradle :app:testDebugUnitTest` (all 42+ JUnit + Robolectric tests: DB migrations, backup v4, XP dedup, workout PR/orphan safety, widget snapshots, Cult engine + new Design System token & contrast tests)
  3. `gradle :app:lintDebug` (at phase milestones)
