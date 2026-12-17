# ARCHITECTURE — PROJECT BEAST MODE (ASCENSION 4.0)

## 1. Architectural Pattern

Project Beast Mode uses a clean, offline-first **MVVM + Deterministic Domain Engine** architecture built on **Kotlin**, **Jetpack Compose (Material 3)**, **Coroutines / StateFlow**, **Room SQLite v8**, **Filament 1.56.0**, and **CameraX 1.5.0 + ML Kit**.

```
┌────────────────────────────────────────────────────────────────────┐
│                       UI Layer (Jetpack Compose)                   │
│  MainActivity • QuickLogActivity • 32 Routes • 15 Native Widgets   │
│  HomeDashboard (Ascension Command) • AutomationControlCentre       │
│  CharacterEvolution (Live 3D Chamber + RPG Hub) • Filament 3D      │
│  NutritionScreen + FuelScannerCameraOverlay (CameraX + ML Kit)     │
│  PersonalizationCenterScreen • GoddessHealthScreen • Guardian      │
└───────────────────────────────┬────────────────────────────────────┘
                                │ StateFlow<BeastAppState> / Central Service
┌───────────────────────────────▼────────────────────────────────────┐
│           Presentation & Central Logging Coordination              │
│   BeastViewModel • BeastCentralLoggingService (atomic/idempotent   │
│   Room writes + universal Undo + widget/notification sync)         │
└───────────────────────────────┬────────────────────────────────────┘
                                │
        ┌───────────────────────┴────────────────────────┐
        ▼                                                ▼
┌───────────────────────────────┐      ┌─────────────────────────────┐
│  Pure Deterministic Engines   │      │    Data & Integration Layer │
│  • AscensionRpgEngine         │      │  • BeastRepository          │
│  • BeastAutomationEngine      │      │  • BeastDatabase (Room v8)  │
│  • FuelScannerIntelligence    │      │    66 entities / BeastDao   │
│  • AiNutritionEngine (NLP/OCR)│      │  • BackupExportManager (v8) │
│  • BeastGuardianSafetyEngine  │      │  • BeastAiNutritionService  │
│  • PersonalizationEngine      │      │  • BeastCoachEngine         │
│  • WomensHealthEngine         │      │  • BeastHealthConnectMgr    │
│  • AscensionEngine / DateUtils│      │  • BeastWidgetSnapshotLoader│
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
  - `AiNutritionEngine.kt`: Offline-first EN/HI/TE multi-item meal parser, Indian household measures, raw/cooked clarifications, untrusted AI JSON validator, ML Kit Nutrition Label OCR parser, local barcode mapper, and repeat/saved-combo shortcuts.
  - `BeastCommandRouter.kt`: Deterministic natural-language command router across water, workout sets, sleep, cardio, supplements, expenses, and meals.
  - `BeastSmartSuggestionsEngine.kt`: History-driven local suggestions honoring diet, allergies, and ED guardrails.
  - `DateUtils.kt`: API 24+ compatible `Asia/Kolkata` (IST) calendar utilities (`parseIso`, `addDays`, `signedDaysBetween`, `daysBetweenInclusive`).
- `data/db/` — Room v6 persistence (`BeastDatabase.kt` with `MIGRATION_1_2`..`MIGRATION_5_6`, `BeastEntities.kt` with 56 entities, `BeastDao.kt`, `BeastSeedData.kt`, `UniversalExerciseCatalog.kt` — 96 unique seeded exercises).
- `data/logging/` — `BeastCentralLoggingService.kt` (single atomic source of truth for widgets, notifications, Quick Log, and AI reviews with `clientActionId` idempotency and universal Undo) + `WidgetPreferencesStore.kt`.
- `data/BeastRepository.kt` — Unified reactive flow accessors, one-time idempotent seeding, transactional workout lifecycle.
- `data/backup/` — `BackupExportManager.kt` (Schema v5 JSON/ZIP/encrypted export & atomic restore, default `includeSensitiveWomensHealth = false`) + `EncryptedBackupCrypto.kt` (AES-256-GCM + PBKDF2-HMAC-SHA256 210k iterations + AAD header binding).
- `data/ai/` — `BeastCoachEngine.kt` + `BeastAiNutritionService.kt` (Optional Firebase AI Logic `gemini-4-hydrogen` / `gemini-3.5-flash-lite` failover with separate text vs photo consent gates, daily quota, local cache, and minimal privacy-scrubbed payloads).
- `ui/` — `BeastViewModel.kt`, `QuickLogActivity.kt`, `QuickLogScreen.kt`, `QuickLogPanels.kt`, `AiMealReviewCard.kt`, `BeastRoute` (31 routes), `theme/`, `character/` (30 unique portraits), `three_d/` (Filament 1.56.0 renderer, 50 animated GLBs), `components/`, and `screens/`.
- `widgets/` — **15** native home-screen widgets backed by `BeastWidgetSnapshotLoader` (zero menstrual/reproductive table reads; allowlisted `BeastWidgetActionReceiver`; guarded WorkManager refresh).

## 3. Navigation Topology (31 Routes)

- **5 Primary Bottom Tabs**: `HOME`, `TRAIN`, `NUTRITION`, `PROGRESS`, `COACH`.
- **1 Full-Screen Active Session**: `ACTIVE_WORKOUT` (with embedded/expandable 3D viewer).
- **25 Secondary Modules (`AscensionModuleCatalog` across 7 RPG categories)**:
  All 23 preserved Phase 1–5D modules plus Phase 5.5 `PERSONALIZATION` (Personalization Engine) and `WOMENS_HEALTH` (Goddess Health & Performance Centre). Every secondary screen is hosted inside `AscensionSubScreenScaffold` or dedicated `Scaffold` with explicit `BackHandler` support.

## 4. Key Architectural Invariants

1. **Zero `java.time.*` in `src/main`**: Guarantees full Android API 24+ compatibility without core-library desugaring regressions (verified by `lintDebug` = 0 errors).
2. **Single-Owner Filament 1.56.0 Lifecycle**: SwapChain detachment and engine flush precede disposal; single-flight loader eliminates duplicate async GLB loads per session.
3. **Privacy-by-Construction**: `BeastWidgetSnapshotLoader` never queries `menstrual_cycles`, `wellness_symptom_logs`, or `womens_wellness_preferences`. `BeastViewModel.buildCoachSnapshot()` only populates `consentedAiWellnessSummary` when `womensWellnessPreferences.moduleEnabled && shareWithAiConsent && settings.aiShareSummaryLogs`.
