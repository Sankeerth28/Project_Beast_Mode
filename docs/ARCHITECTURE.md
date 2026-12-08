# ARCHITECTURE — PROJECT BEAST MODE (ASCENSION 3.0)

## 1. Architectural Pattern

Project Beast Mode uses a clean, offline-first **MVVM + Deterministic Domain Engine** architecture built on **Kotlin**, **Jetpack Compose (Material 3)**, **Coroutines / StateFlow**, and **Room SQLite**.

```
┌────────────────────────────────────────────────────────────────────┐
│                       UI Layer (Jetpack Compose)                   │
│  MainActivity • AscensionTheme • 31 Routes • 12 Glance/AppWidgets  │
│  PersonalizationCenterScreen • GoddessHealthScreen • Onboarding    │
│  CharacterEvolutionScreen • ActiveWorkoutScreen (Filament 1.56.0)  │
└───────────────────────────────┬────────────────────────────────────┘
                                │ StateFlow<BeastAppState> / Events
┌───────────────────────────────▼────────────────────────────────────┐
│                    Presentation Layer (ViewModel)                  │
│   BeastViewModel (50+ reactive Room flows, privacy-gated AI        │
│   context builder, backup/export coordinator, XP & mission engine) │
└───────────────────────────────┬────────────────────────────────────┘
                                │
        ┌───────────────────────┴────────────────────────┐
        ▼                                                ▼
┌───────────────────────────────┐      ┌─────────────────────────────┐
│  Pure Deterministic Engines   │      │    Data & Integration Layer │
│  • PersonalizationEngine      │      │  • BeastRepository          │
│  • PersonalizedWorkoutGen     │      │  • BeastDatabase (Room v5)  │
│  • PersonalizedNutritionEng   │      │    53 entities / BeastDao   │
│  • WomensHealthEngine         │      │  • BackupExportManager (v5) │
│  • AscensionEngine            │      │  • BeastCoachEngine (Local  │
│  • BeastCalculations          │      │    + Optional Firebase AI)  │
│  • CultCommandEngine          │      │  • BeastHealthConnectMgr    │
│  • DateUtils (API 24+ IST)    │      │  • BeastWidgetSnapshotLoader│
└───────────────────────────────┘      └─────────────────────────────┘
```

## 2. Package Map (`app/src/main/java/com/example/`)

- `core/` — 100% pure, Android-minimal JVM-testable business engines:
  - `PersonalizationEngine.kt`: BMR/TDEE/BMI, explicit `-78` midpoint & uncertainty ranges, input sanitization, safety guardrails, macro/water/fibre/milestone calculation, advisory progress calibration.
  - `PersonalizedWorkoutGenerator.kt`: 2–6 day Gym/Home/Hybrid split generator over the **96-exercise** universal catalog with injury & maternal clinician-clearance guardrails.
  - `PersonalizedNutritionEngine.kt`: Dietary/allergy filtering, budget-aware protein-gap closers, daily meal blueprints, raw↔cooked conversions.
  - `WomensHealthEngine.kt`: Opt-in cycle trend analysis, irregular-cycle uncertainty windows, concerning-symptom red-flag alerts, symptom-driven workout recommendations, nutrition education & support guides, water-fluctuation context.
  - `BetaFeedbackBuilder.kt`: Lightweight local Friends Beta report builder with sanitized app diagnostics (zero auto-upload, zero personal health data).
  - `AscensionEngine.kt`: 10-rank progression, `CharacterAppearanceStyle` (`GOD_ASCENSION` / `GODDESS_ASCENSION` / `NEUTRAL_WARRIOR`), 6 attributes, 33 achievements, daily missions, comeback protocol, 16-muscle map.
  - `DateUtils.kt`: API 24+ compatible `Asia/Kolkata` (IST) calendar utilities (`parseIso`, `addDays`, `signedDaysBetween`, `daysBetweenInclusive`).
- `data/db/` — Room v5 persistence (`BeastDatabase.kt`, `BeastEntities.kt`, `BeastDao.kt`, `BeastSeedData.kt`, `UniversalExerciseCatalog.kt` — 96 unique seeded exercises).
- `data/BeastRepository.kt` — Unified reactive flow accessors, one-time idempotent seeding, transactional workout lifecycle.
- `data/backup/` — `BackupExportManager.kt` (Schema v5 JSON/ZIP/encrypted export & atomic restore, default `includeSensitiveWomensHealth = false`) + `EncryptedBackupCrypto.kt` (AES-256-GCM + PBKDF2-HMAC-SHA256 210k iterations + AAD header binding).
- `data/ai/BeastCoachEngine.kt` — Dual-mode Offline Coach + optional Firebase AI Logic (`gemini-4-hydrogen` / `gemini-3.5-flash-lite` failover) with strict prompt privacy gating.
- `ui/` — `BeastViewModel.kt`, `BeastRoute` (31 routes), `theme/` (Ascension 3.0 Obsidian & Gold tokens + 7 unlockable themes), `character/` (`CharacterEvolutionAssetManifest` with 10 God portraits + bespoke Goddess & Neutral heroes, Rank-Up Ceremony, trophy medallions), `three_d/` (single-owner Filament 1.56.0 renderer with single-flight GLB loader), `components/`, and `screens/`.
- `widgets/` — 12 native home-screen widgets backed by `BeastWidgetSnapshotLoader` (zero menstrual/reproductive table reads; guarded WorkManager refresh).

## 3. Navigation Topology (31 Routes)

- **5 Primary Bottom Tabs**: `HOME`, `TRAIN`, `NUTRITION`, `PROGRESS`, `COACH`.
- **1 Full-Screen Active Session**: `ACTIVE_WORKOUT` (with embedded/expandable 3D viewer).
- **25 Secondary Modules (`AscensionModuleCatalog` across 7 RPG categories)**:
  All 23 preserved Phase 1–5D modules plus Phase 5.5 `PERSONALIZATION` (Personalization Engine) and `WOMENS_HEALTH` (Goddess Health & Performance Centre). Every secondary screen is hosted inside `AscensionSubScreenScaffold` or dedicated `Scaffold` with explicit `BackHandler` support.

## 4. Key Architectural Invariants

1. **Zero `java.time.*` in `src/main`**: Guarantees full Android API 24+ compatibility without core-library desugaring regressions (verified by `lintDebug` = 0 errors).
2. **Single-Owner Filament 1.56.0 Lifecycle**: SwapChain detachment and engine flush precede disposal; single-flight loader eliminates duplicate async GLB loads per session.
3. **Privacy-by-Construction**: `BeastWidgetSnapshotLoader` never queries `menstrual_cycles`, `wellness_symptom_logs`, or `womens_wellness_preferences`. `BeastViewModel.buildCoachSnapshot()` only populates `consentedAiWellnessSummary` when `womensWellnessPreferences.moduleEnabled && shareWithAiConsent && settings.aiShareSummaryLogs`.
