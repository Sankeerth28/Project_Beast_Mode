# PROJECT BEAST MODE — PHASE 6.1 ACCEPTANCE AUDIT REPORT
## Beast Intelligence: Instant Logging Acceptance, Accuracy & Reliability (`v2.2.1-beta`, `versionCode = 11`)

**Audit Date**: 2026-12-09
**Audited Baseline**: Phase 6 (`v2.2.0-beta`, `versionCode = 10`, `249` tests / `38` suites)
**Remediated Release**: Phase 6.1 (`v2.2.1-beta`, `versionCode = 11`, **`257` passing tests across `41` suites**, **`0` lint errors**)
**Debug APK**: `app/build/outputs/apk/debug/app-debug.apk` — **110.27 MiB** (`115,625,055` bytes)
**APK SHA-256**: `2b5e0ef17995507a427e4ebd8001e1f4ac88ee4c300c3a975f4cc629d64bfb08`
**Signing Cert SHA-256**: `85:33:9C:70:BC:B3:D3:A8:78:2C:0B:2B:69:11:85:9A:2D:A0:63:5A:B3:2D:FE:4B:56:9C:ED:2D:5E:10:F4:72`

> **EVIDENCE DISCIPLINE**: Every result below distinguishes verified JVM/Room/Robolectric automated execution from physical Android device / launcher / live-network tests. Android Home-Screen Launcher rendering, resizing, real microphone speech recognition, live camera/OCR capture, and live Firebase AI Logic network round-trips are explicitly labeled **`NOT TESTED`** (no ADB/emulator or live internet credentials exist in this cloud container).

---

## 1. Executive Summary & Scope Verification

Phase 6.1 audited the entire Phase 6 Instant Logging & AI Nutrition architecture without starting unrelated phases (no Phase 7, no Beast Squad, and no generation of the 46 pending Stage D/E 3D exercise models). The audit uncovered and resolved **19 genuine defects** (`BUG-61-01` through `BUG-61-19`) spanning:
- Multilingual & household meal parsing accuracy (`AiNutritionEngine.kt`, `BeastAiNutritionService.kt`, `BeastCommandRouter.kt`)
- Missing-portion honesty, zero macro fabrication for unknown foods, and inline quick editing (`AiMealReviewCard.kt`)
- 1-tap verified Saved Meal Combo logging (`BeastViewModel.kt`, `NutritionScreen.kt`)
- Transactional Universal Undo reconciliation across all 10 logging types (`BeastCentralLoggingService.kt`, `BeastDao.kt`)
- 12-step Live Workout Widget lifecycle, active-only pause elapsed timer, previous performance metadata, load-type formatting (`KG`/`LB`/`BODYWEIGHT`/`TIMED`/`DISTANCE`), and idempotent finish (`BeastWidgetSnapshot.kt`, `BeastRepository.kt`)
- Strict Read-Only widget mode enforcement (`BeastWidgets.kt`) and elimination of biometric lock pre-unlock flash (`QuickLogActivity.kt`)
- Clinical & under-18 safety alignment (`BeastSmartSuggestionsEngine.kt`, `BeastWidgetSnapshot.kt`, `QuickLogScreen.kt`)
- Backup Schema **v6** exporting/restoring `saved_meal_combos` & `packaged_food_barcodes` with full v1–v5 backward compatibility (`BackupExportManager.kt`)
- Accurate, honest Google/Firebase AI external data-handling disclosure (`ReportsSettingsBackupScreens.kt`)

---

## 2. Complete 52-Command AI Nutrition Accuracy & Safety Audit (`C01`–`C52`)

Executed via `Phase61Nutrition50CommandAuditTest` against IFCT 2017 / USDA FDC independently prepared reference ranges. **52 / 52 commands PASSED** (`0` silent portion assumptions, `0` fabricated values for unknown foods).

| ID | Category | Input Command | Expected Items | Actual Detected Items & Quantities | Nutrition Source | Reference Check (IFCT/USDA) | Clarification / Warnings | Status |
|---|---|---|---|---|---|---|---|---|
| C01 | English | `2 boiled eggs and 1 banana` | Eggs + Banana (2) | Whole Boiled Egg (2 pc, 100g) + Banana (1 pc, 110g) | `VERIFIED_LOCAL_DB` | 225–260 kcal, 12.5–15.0g P | None (exact units) | PASS |
| C02 | English | `150g grilled chicken breast and 1 bowl rice` | Chicken + Rice (2) | Chicken Breast (150g cooked) + Cooked Rice (1 bowl, 220g) | `VERIFIED_LOCAL_DB` | 480–550 kcal, 45–55g P | None | PASS |
| C03 | English | `60g dry oats with 250ml milk` | Oats + Milk (2) | Rolled Oats (60g raw) + Toned Milk (250ml) | `VERIFIED_LOCAL_DB` | 355–410 kcal, 16.5–20.5g P | None (raw explicit) | PASS |
| C04 | English | `1 scoop whey protein with 300ml water` | Whey + 300ml water | Whey Concentrate (1 scoop, 33g) + `sideWaterMl=300` | `VERIFIED_LOCAL_DB` | 115–145 kcal, 22–27g P, 300ml water | None | PASS |
| C05 | English | `4 egg whites and 2 slices bread` | Egg whites + Bread (2) | Egg Whites (4 pc) + Bread (2 slices) | `VERIFIED_LOCAL_DB` | 180–240 kcal, 17–22g P | None | PASS |
| C06 | Hindi/Hinglish | `2 ande aur 1 kela khaya` | Eggs + Banana (2) | Whole Boiled Egg (2 pc) + Banana (1 pc) | `VERIFIED_LOCAL_DB` | 225–260 kcal, 12.5–15.0g P | None | PASS |
| C07 | Hindi/Hinglish | `3 roti aur 1 katori dal aur 100g dahi` | Roti + Dal + Curd (3) | Chapati (3 pc) + Dal (1 katori, 150g) + Curd (100g) | `VERIFIED_LOCAL_DB` | 520–605 kcal, 24–29g P | None | PASS |
| C08 | Hindi/Hinglish | `100g paneer aur 2 chapati` | Paneer + Chapati (2) | Paneer Low-Fat (100g) + Chapati (2 pc) | `VERIFIED_LOCAL_DB` | 440–510 kcal, 23–28g P | Fixed `BUG-61-13` (no recipe hijack) | PASS |
| C09 | Hindi/Hinglish | `200ml doodh aur 1 tsp chini` | Milk + Sugar (2) | Toned Milk (200ml) + Sugar (1 tsp, 5g) | `VERIFIED_LOCAL_DB` / Fallback | 130–155 kcal, 5.5–7.5g P | Fixed `BUG-61-14` (no packaged milk hijack) | PASS |
| C10 | Hindi/Hinglish | `1 plate poha aur 1 cup chai` | Poha + Chai (2) | Poha (1 plate, 300g) + Tea/Chai (1 cup, 200ml) | Offline IFCT Fallback | 540–600 kcal, 9–14g P | Approximate estimate | PASS |
| C11 | Hindi/Hinglish | `1 katori chawal, 1 katori rajma aur 1 tsp ghee` | Rice + Rajma + Ghee (3) | Cooked Rice (150g) + Rajma (150g) + Ghee (5g) | `VERIFIED_LOCAL_DB` | 420–515 kcal, 13–19g P | None | PASS |
| C12 | Telugu/Tenglish | `2 gudlu, 1 bowl annam, 1 katori pappu` | Eggs + Rice + Dal (3) | Eggs (2 pc) + Rice (220g) + Dal (150g) | `VERIFIED_LOCAL_DB` | 540–630 kcal, 27–34g P | None | PASS |
| C13 | Telugu/Tenglish | `3 idli and 1 bowl sambar` | Idli + Sambar (2) | Idli (3 pc) + Sambar (1 bowl, 200g) | `VERIFIED_LOCAL_DB` | 300–390 kcal, 10–16g P | None | PASS |
| C14 | Telugu/Tenglish | `2 dosa and 100g perugu` | Dosa + Curd (2) | Plain Dosa (2 pc) + Curd (100g) | `VERIFIED_LOCAL_DB` | 330–390 kcal, 9–13.5g P | Fixed `BUG-61-11b` (`dosa` regex) | PASS |
| C15 | Telugu/Tenglish | `200ml paalu and 1 aratipandu` | Milk + Banana (2) | Toned Milk (200ml) + Banana (1 pc) | `VERIFIED_LOCAL_DB` | 200–235 kcal, 6.5–8.5g P | None | PASS |
| C16 | Telugu/Tenglish | `1 bowl upma and 1 pesarattu` | Upma + Pesarattu (2) | Upma (1 bowl) + Pesarattu (1 pc) | Offline IFCT Fallback | 420–540 kcal, 13–20g P | Approximate estimate | PASS |
| C17 | Telugu/Tenglish | `150g kodi and 200g annam with 1 tsp nune` | Chicken + Rice + Oil (3) | Chicken Breast (150g) + Cooked Rice (200g) + Cooking Oil (5g) | `VERIFIED_LOCAL_DB` | 465–590 kcal, 38–56g P | Raw/cooked chip offered on ambiguous chicken | PASS |
| C18 | Mixed-Language | `For lunch I ate 2 chapati, 1 katori pappu, 100g perugu and 1 tsp ghee` | 4 items | Chapati (2) + Dal (150g) + Curd (100g) + Ghee (5g) | `VERIFIED_LOCAL_DB` | 470–560 kcal, 21–27g P | Fixed `BUG-61-16` (prefix stripping) | PASS |
| C19 | Mixed-Language | `Morning breakfast: 3 ande, 2 slices bread, 1 cup coffee and 500ml water` | 3 foods + 500ml water | Eggs (3) + Bread (2 sl) + Coffee (200ml) + `sideWaterMl=500` | `VERIFIED_LOCAL_DB` / Fallback | 440–510 kcal, 23–29g P, 500ml water | Fixed `BUG-61-16` | PASS |
| C20 | Mixed-Language | `Post workout 1 scoop whey, 1 kela and 30g badam` | Whey + Banana + Almonds (3) | Whey (33g) + Banana (110g) + Almonds (30g) | `VERIFIED_LOCAL_DB` / Fallback | 370–430 kcal, 30–35g P | None | PASS |
| C21 | Mixed-Language | `Dinner maine khaya 2 pulka, 100g paneer, 1 bowl curd and 250ml water` | 3 foods + 250ml water | Chapati (2) + Paneer (100g) + Curd (200g) + `sideWaterMl=250` | `VERIFIED_LOCAL_DB` | 540–650 kcal, 29–36g P, 250ml water | Fixed `BUG-61-16` | PASS |
| C22 | Indian Household | `2 aloo paratha with 100g curd` | Aloo Paratha + Curd (2) | Aloo Paratha (2 pc) + Curd (100g) | Fallback + `VERIFIED_LOCAL_DB` | 580–650 kcal, 14–18.5g P | Fixed `BUG-61-17` (no `aloo` hijack) | PASS |
| C23 | Indian Household | `1 bowl rajma chawal` | Rajma Chawal (1) | Rajma Chawal (1 bowl) | Offline IFCT Fallback | 230–340 kcal | Approximate estimate | PASS |
| C24 | Indian Household | `1 bowl chana and 2 roti` | Chana + Roti (2) | Boiled Chana (200g) + Chapati (2 pc) | `VERIFIED_LOCAL_DB` | 490–580 kcal, 21–27g P | None | PASS |
| C25 | Indian Household | `2 besan chilla and 100g dahi` | Besan Chilla + Curd (2) | Besan Chilla (2 pc) + Curd (100g) | Fallback + `VERIFIED_LOCAL_DB` | 310–440 kcal, 14–20g P | Approximate estimate | PASS |
| C26 | Indian Household | `1 bowl sprouts and 30g peanuts` | Sprouts + Peanuts (2) | Sprouts (1 bowl) + Peanuts (30g) | Fallback + `VERIFIED_LOCAL_DB` | 270–350 kcal, 14–20g P | None | PASS |
| C27 | Raw vs Cooked | `100g raw rice` | Raw Rice (`isRaw=true`) | Raw Rice (100g, `isRaw=true`) | `VERIFIED_LOCAL_DB` | 335–365 kcal, 6.5–8.5g P | Raw explicit | PASS |
| C28 | Raw vs Cooked | `200g cooked rice` | Cooked Rice (`isRaw=false`) | Cooked Rice (200g, `isRaw=false`) | `VERIFIED_LOCAL_DB` | 250–270 kcal, 5–6g P | Cooked explicit | PASS |
| C29 | Raw vs Cooked | `50g dry dal` | Dry Dal (`isRaw=true`) | Dry Mixed Dal (`dry_dal_mixed`, 50g, `isRaw=true`) | `VERIFIED_LOCAL_DB` | 165–185 kcal, 11–13g P | Fixed `BUG-61-11` (dry dal ref) | PASS |
| C30 | Raw vs Cooked | `50g dry soya chunks` | Dry Soya (`isRaw=true`) | Dry Soya Chunks (50g, `isRaw=true`) | `VERIFIED_LOCAL_DB` | 165–182 kcal, 24.5–27.5g P | Raw explicit | PASS |
| C31 | Raw vs Cooked | `150g cooked chicken breast` | Cooked Chicken (`isRaw=false`) | Chicken Breast (150g cooked) | `VERIFIED_LOCAL_DB` | 225–255 kcal, 43–49g P | Cooked explicit | PASS |
| C32 | Units | `180g curd and 1 apple` | Curd + Apple (2) | Curd (180g) + Apple (1 pc, 150g) | `VERIFIED_LOCAL_DB` | 175–205 kcal, 6–7.5g P | None | PASS |
| C33 | Units | `2 katori dal` | Dal (300g) | Cooked Dal (2 katori, 300g) | `VERIFIED_LOCAL_DB` | 350–400 kcal, 23–28g P | None | PASS |
| C34 | Units | `250ml toned milk` | Milk (250ml) | Toned Milk (250ml) | `VERIFIED_LOCAL_DB` | 142–158 kcal, 7.5–8.5g P | Exact ml | PASS |
| C35 | Units | `30g makhana and 1 cup green tea` | Makhana + Green Tea (2) | Makhana (30g) + Green Tea (200ml) | Offline IFCT Fallback | 95–120 kcal | Fixed `BUG-61-17` (no `tea` chai hijack) | PASS |
| C36 | Oil/Milk/Sugar | `1 tbsp cooking oil` | Cooking Oil (15g) | Cooking Oil (15g) | `VERIFIED_LOCAL_DB` | 128–142 kcal | Exact tbsp | PASS |
| C37 | Oil/Milk/Sugar | `2 tsp ghee` | Ghee (10g) | Desi Ghee (10g) | `VERIFIED_LOCAL_DB` | 85–95 kcal | Exact tsp | PASS |
| C38 | Oil/Milk/Sugar | `2 tsp sugar in 200ml milk` | Sugar + Milk (2) | Sugar (10g) + Toned Milk (200ml) | Fallback + `VERIFIED_LOCAL_DB` | 150–172 kcal | Fixed `BUG-61-18` (`in \d` split) | PASS |
| C39 | Oil/Milk/Sugar | `1 tbsp honey and 15g butter` | Honey + Butter (2) | Honey (15g) + Butter (15g) | Offline USDA/IFCT Fallback | 140–175 kcal | Fixed `BUG-61-19` (`butter` vs `buttermilk`) | PASS |
| C40 | Homemade Recipe | `1 serving Mom's Moong Dal Khichdi` | Saved Recipe (1 serv) | Mom's Moong Dal Khichdi (1 serv) | `HOMEMADE_RECIPE` | 310–330 kcal, 11.5–12.5g P | Fixed `BUG-61-05` | PASS |
| C41 | Homemade Recipe | `1 Overnight Whey Oats` | Saved Recipe (1 serv) | Overnight Whey Oats (1 serv) | `HOMEMADE_RECIPE` | 420–440 kcal, 34–36g P | Exact recipe match | PASS |
| C42 | Homemade Recipe | `2 servings Home Paneer Bhurji` | Saved Recipe (2 serv) | Home Paneer Bhurji (2 serv) | `HOMEMADE_RECIPE` | 610–630 kcal, 41–43g P | Exact recipe scaling | PASS |
| C43 | Packaged Food | `1 Amul High Protein Buttermilk` | Saved Barcode Item (1) | Amul High Protein Buttermilk (200g) | `BARCODE_LOCAL` | 104–112 kcal, 14.5–15.5g P | Fixed `BUG-61-05` | PASS |
| C44 | Packaged Food | `1 Yoga Bar Protein Bar` | Saved Barcode Item (1) | Yoga Bar Protein Bar (60g) | `BARCODE_LOCAL` | 240–252 kcal, 19–21g P | Exact label math | PASS |
| C45 | Packaged Food | `2 Epigamia Greek Yogurt` | Saved Barcode Item (2) | Epigamia Greek Yogurt (180g) | `BARCODE_LOCAL` | 158–166 kcal, 14–15g P | Exact label math | PASS |
| C46 | Repeated Meal | `Same breakfast as yesterday` | Yesterday Breakfast (2) | Whole Boiled Egg (3) + Banana (1) | `REPEAT_HISTORY` | 305–325 kcal, 19.5–21g P | History lookup | PASS |
| C47 | Repeated Meal | `Repeat my last breakfast` | Last Breakfast (2) | Whole Boiled Egg (3) + Banana (1) | `REPEAT_HISTORY` | 305–325 kcal | History lookup | PASS |
| C48 | Missing Quantity | `Ate rice and dal for lunch` | Rice + Dal (2) | Cooked Rice + Cooked Dal | `VERIFIED_LOCAL_DB` | Standard shown as `NEEDS_CLARIFICATION` | **Clarification chip required** (Small/Std/Large) | PASS |
| C49 | Missing Quantity | `Had paneer and roti` | Paneer + Roti (2) | Paneer + Chapati | `VERIFIED_LOCAL_DB` | Standard shown as `NEEDS_CLARIFICATION` | **Clarification chip required** (Small/Std/Large) | PASS |
| C50 | Unknown Food | `1 plate cosmic dragonfruit souffle` | 1 unknown placeholder | `Cosmic Dragonfruit Souffle` (`isSelected=false`, `0.0 kcal`, `0.0g P`) | `UNKNOWN_NEEDS_INPUT` | **Zero fabricated macros** | Inline `g`/`kcal`/`P` quick-edit offered | PASS |
| C51 | Allergy Guardrail | `30g peanuts and 250ml milk` (`peanut,dairy`) | Peanuts + Milk (2) | Peanuts (30g) + Milk (250ml) | `VERIFIED_LOCAL_DB` | Allergen warnings flagged | Warning: `"peanuts"` / dairy conflict | PASS |
| C52 | Dietary Guardrail | `150g chicken breast and 2 boiled eggs` (`Vegan`) | Chicken + Eggs (2) | Chicken Breast (150g) + Eggs (2) | `VERIFIED_LOCAL_DB` | Diet conflict flagged | Warning: `"conflicts with Vegan"` | PASS |

**Inline Correction & Clarification Verification**:
- `inline quick correction updates unknown and estimated items accurately before saving`: Verified `AiNutritionEngine.updateItemMacrosInline` promotes an unselected `0 kcal` unknown item (`"1 plate mysore pak"`) into a selected, exact-logged user entry (`280 kcal`, `4g P`, `60g`) before saving.
- `missing portion clarification scales nutrition cleanly when user picks Small or Large`: Verified `"Had rice for dinner"` emits 3 options (`Small`, `Standard`, `Large`) and applying `Large` updates status to `EXACT_LOG` with proportional macro scaling.

---

## 3. Interaction Count Comparison ("Less Logging. More Living.")

| Workflow | Pre-Phase 6 Manual Flow | Phase 6.1 Instant Flow | Step Reduction | Verification Basis |
|---|---|---|---|---|
| **Log Saved Meal Combo** (allergy-clean) | 6–9 taps (Nutrition → Tab → Pick each item → Qty → Save × N) | **1 tap** (`quickLogSavedShortcut` from Nutrition / Quick Log) | **-83% to -89%** | Code path + `BeastViewModel` / `NutritionScreen` |
| **Log Multi-Food Text Meal** (`"3 roti, 1 katori dal, 100g dahi"`) | 9–12 taps (3 separate food entries) | **2 actions** (Type/paste → Tap `Confirm & Save`) | **-78% to -83%** | `Phase61Nutrition50CommandAuditTest` + `QuickLogScreen` |
| **Log Voice Meal** | Not available | **2 actions** (Tap Voice widget/button → Speak → Tap `Confirm & Save`) | Direct | Speech UI wired (`NOT TESTED` on hardware mic) |
| **Log Meal Photo (Opt-In AI)** | Not available | **3 actions** (Pick/Snap photo → Review AI estimates → `Confirm & Save`) | Direct | Service wired (`NOT TESTED` on live camera/Gemini) |
| **Scan Packaged Label (ML Kit OCR / Barcode)** | 7+ manual custom-food fields | **2 actions** (Scan/Select → `Confirm & Save`) | **-71%** | Parser + local barcode DB (`NOT TESTED` on live camera) |
| **Repeat Last Meal** | 6–10 taps | **1 tap** (Fuel widget `REPEAT` / Quick Log chip) | **-83% to -90%** | `BeastCentralLoggingService.repeatLastMeal` |
| **Log Hydration (`+250ml`)** | 4 taps (Open app → Home/Nutrition → Water → Add) | **1 tap** (Hydration / Command Centre widget) | **-75%** | `BeastCentralLoggingService.logHydration` |
| **Log Active Workout Set** | 4–5 taps (Unlock → Open app → Train → Adjust → Save) | **1 tap** (`LOG SET` on Live Workout Widget or Ongoing Notification) | **-75% to -80%** | `Phase61WorkoutUndoMigrationPrivacyTest` |
| **Undo Any Accidental Log** | 4–6 taps (Navigate to screen → Locate row → Delete) | **1 tap** (`UNDO` on Widget or Quick Log snackbar) | **-75% to -83%** | `Phase61WorkoutUndoMigrationPrivacyTest` (all 10 types) |

---

## 4. Firebase AI Logic, Security, Cost Controls & Privacy Verification

| Requirement | Verified Implementation | Status |
|---|---|---|
| **Firebase Project** | `gen-lang-client-0185102353` (Project Number `755775868989`, `app/google-services.json`) | Verified on disk |
| **Gemini Models** | Primary: `gemini-4-hydrogen` (`ThinkingLevel.LOW`, `maxOutputTokens = 4096`); Failover: `gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL`, `maxOutputTokens = 4096`) via `Firebase.ai.generativeModel(...)` | Verified in `BeastAiNutritionService.kt` |
| **App Check** | `FirebaseAppCheck` (`PlayIntegrityAppCheckProviderFactory` in release, `DebugAppCheckProviderFactory` in debug) initialized in `BeastModeApplication.kt` | Verified on disk |
| **No Silent Billing / Free-Tier Hygiene** | AI Text (`aiCoachEnabled`) and AI Photo (`aiMealPhotoEnabled`) default **OFF** (`false`). Requires separate explicit consent toggles (`aiConsentGranted`, `aiMealPhotoConsent`). | Verified in `AppSettingsEntity` & `BeastAiNutritionService.kt` |
| **No Embedded Unrestricted Secret Keys** | Zero `GEMINI_API_KEY` or hardcoded third-party keys in source code or `.env` (`.env.example` contains only placeholder comments). Firebase client key in `google-services.json` is standard Android Firebase identifier protected by App Check. | Verified via repo audit |
| **Timeouts, Daily Cap, Cache & Offline Fallback** | `PRIMARY_TIMEOUT_MS = 25_000L`, `FALLBACK_TIMEOUT_MS = 35_000L`, configurable `aiDailyCap` (default `15/day`), `ConcurrentHashMap` verified local query cache (`0` quota on cache hit), deterministic offline parser runs **first** before any cloud call, graceful offline fallback on error/timeout/cap. | Verified in `BeastAiNutritionService.kt` |
| **Minimal Payload & Local Photo Non-Retention** | Cloud text payload sends ONLY meal text (max 400 chars) + optional meal slot. Photo bitmap is resized transiently in memory (`maxDim = 768`) and **never written to local device storage**. Zero menstrual/reproductive logs, journals, finances, or progress photos are ever attached. | Verified in `BeastAiNutritionService.kt` |
| **Honest External Data-Handling Disclosure** | Settings explicitly disclose: *"When optional Cloud AI is turned ON, your meal text or resized meal photo is sent to Google Firebase AI Logic (Gemini) for nutrition extraction. We never store your meal photos locally unless you save them, and never send menstrual, journal, or financial records. Google/Firebase handles transmitted requests under Google's standard Firebase / Gemini API terms."* (Does **not** fabricate unverified zero server-side retention claims.) | Verified in `ReportsSettingsBackupScreens.kt` |
| **Live Firebase AI Network Round-Trip** | Requires physical Android device with Play Integrity / Debug App Check token & internet access. | **`NOT TESTED`** |

---

## 5. Complete 15-Widget Functionality Matrix

All 15 providers are registered in `AndroidManifest.xml`, backed by `BeastWidgetSnapshotLoader`, routed through the allowlisted `BeastWidgetActionReceiver` with `FLAG_IMMUTABLE` `PendingIntent`s, and verified in `Phase61WorkoutUndoMigrationPrivacyTest` & `Phase6WidgetsAndQuickLogRobolectricTest`.

| # | Widget Name | XML Min Size / Target Cells / Resize | Info Displayed | Direct Widget Actions | Quick Log / App Actions | Personalization & Safety | Read-Only Mode (`quickActions=false`) | DB Sync & Refresh | Automated Test Coverage | Physical Device / Launcher |
|---|---|---|---|---|---|---|---|---|---|---|
| 1 | **Live Interactive Workout** | `220×110dp` / `4×2` / H+V | Idle: Today's workout, muscle target, streak. Live: Exercise, set #, load/reps (`KG`/`LB`/`BW`/`TIMED`/`DIST`), `Last ...` prev perf, rest timer, active-only duration (`Paused · 10m`) | `START`, `-W`, `+W`, `-R`, `+R`, `LOG SET`, `UNDO`, `NEXT`, `PAUSE/RESUME` | `FINISH` (Quick Log confirm), tap card → Train; clinical guardrail opens Safety Guidance | Honors `KG`/`LB`, custom weight increment, Pregnancy/Postpartum/Medical Supervision clearance block | All direct writes hidden; tap routes safely to Quick Log / App | Room transaction + immediate widget & ongoing notification refresh | **PASS** (12-step lifecycle + safety block) | `NOT TESTED` |
| 2 | **Fuel Command Nutrition** | `220×110dp` / `4×2` / H+V | Consumed vs target kcal & protein, remaining budget (or safe privacy/ED/Under-18 message) | `REPEAT` (last meal), `UNDO` | `AI LOG` (`AI_MEAL`), `VOICE` (`VOICE_MEAL`), `PHOTO` (`PHOTO_MEAL`) | Honors `ED_SUPPORT`, `age < 18`, manual targets, `widgetPrivacyHideNutrition` | Hides `REPEAT`/`UNDO` write buttons; opens Quick Log | Room `food_logs` + `water_logs` + habits/XP | **PASS** | `NOT TESTED` |
| 3 | **Hydration Quick Log** | `180×100dp` / `4×2` / H+V | Today's water ml vs personalized target + % bar | `+100`, `+250`, `+500`, `+Bottle`, `UNDO` | Tap header → Hydration Quick Log | Custom `widgetBottleSizeMl` & personalized daily goal | **Fixed (`BUG-61-08`)**: Hides all 5 direct write buttons | Room `water_logs` + `hydration` habit + `xp_water_` | **PASS** (incl. read-only & undo) | `NOT TESTED` |
| 4 | **Discipline / Daily Habits** | `180×110dp` / `3×2` / H+V | Habits completed count, streak, top pending habit | 1-tap complete next habit (`COMPLETE_HABIT`), `UNDO` | Tap card → Discipline / Quick Log | Honors custom habits & inclusive labels | Hides direct write toggle; opens Quick Log | Room `habit_logs` + `quick_log_events` | **PASS** | `NOT TESTED` |
| 5 | **Body Progress** | `180×110dp` / `3×2` / H+V | Latest weight & bidirectional goal progress (or safe masked mode) | None (sensitive) | `LOG` → Body Quick Log (biometric gated when enabled) | Honors fat-loss / muscle-gain / maintenance + hides weights for `ED_SUPPORT`, `age < 18`, or `widgetPrivacyHideBody` | Safe by default (no direct write) | Room `body_logs` | **PASS** | `NOT TESTED` |
| 6 | **Supplements Quick Log** | `180×100dp` / `4×2` / H+V | Taken today count, next pending supplement, remaining servings | `LOG` next supplement, `UNDO` | Tap header → Supplements Quick Log | Honors diet-safe supplement swaps (Plant Protein / Algae Omega-3) | **Fixed (`BUG-61-08`)**: Hides direct write buttons | Room `supplement_logs` + `remainingServings` + `creatine` habit | **PASS** (incl. read-only & undo) | `NOT TESTED` |
| 7 | **Sleep & Recovery** | `180×100dp` / `4×2` / H+V | Last sleep hours, readiness/recovery score, rest-day badge | `REST DAY`, `UNDO` | `LOG SLEEP` → Recovery Quick Log | Zero menstrual/cycle leak (Women's Health isolated) | **Fixed (`BUG-61-08`)**: Hides `REST DAY` / `UNDO` | Room `recovery_logs` + `sleep_target`/`workout_or_recovery` + `xp_sleep_` | **PASS** (incl. read-only & undo) | `NOT TESTED` |
| 8 | **Beast Command Centre** | `220×110dp` / `4×2` / H+V | Compact multi-metric status (Rank, kcal, water, active workout) | `+250ml`, `LOG SET` (when active) | `AI MEAL`, `VOICE`, `COMMAND`, `QUICK LOG` | Respects privacy & safety flags | **Fixed (`BUG-61-08`)**: Routes `btn_cmd_2` & `btn_cmd_5` to Quick Log instead of direct write | Room snapshot broadcast | **PASS** | `NOT TESTED` |
| 9 | **Ascension Rank** | `180×100dp` / `4×2` / H+V | Current localized Rank (0–9), XP, next threshold (`0..100,000`) | None | Tap → Character Evolution | Localized for God / Goddess / Neutral Warrior | Read-only display | Room `xp_events` | **PASS** | `NOT TESTED` |
| 10 | **Transformation Countdown** | `180×100dp` / `4×2` / H+V | Days elapsed/remaining, phase progress | None | Tap → Home Dashboard | Personalized goal phase & preferred name | Read-only display | Room `user_profile` | **PASS** | `NOT TESTED` |
| 11 | **Daily Motivation** | `180×100dp` / `4×2` / H+V | Inclusive daily focus cue & discipline streak | None | Tap → Home Dashboard | Inclusive athlete copy; zero gender bias | Read-only display | Room snapshot | **PASS** | `NOT TESTED` |
| 12 | **Cult Attendance** | `180×100dp` / `4×2` / H+V | Monthly gym/class attendance count | None | Tap → Cult Command Centre | Neutral attendance metrics | Read-only display | Room `cult_attendance` | **PASS** | `NOT TESTED` |
| 13 | **Cult Membership** | `180×100dp` / `4×2` / H+V | Membership days left & expiry | None | Tap → Cult Command Centre | Neutral membership metrics | Read-only display | Room `cult_membership` | **PASS** | `NOT TESTED` |
| 14 | **Cult Mission** | `180×100dp` / `4×2` / H+V | Active monthly class target progress | None | Tap → Cult Command Centre | Neutral mission progress | Read-only display | Room `cult_attendance` | **PASS** | `NOT TESTED` |
| 15 | **Cult Value** | `180×100dp` / `4×2` / H+V | Effective cost per gym visit | None | Tap → Cult Command Centre | Neutral value metrics | Read-only display | Room `cult_membership` | **PASS** | `NOT TESTED` |

---

## 6. 12-Step Live Workout Widget Lifecycle Reliability Report

Verified end-to-end in `Phase61WorkoutUndoMigrationPrivacyTest.workout widget 12-step lifecycle handles weight, reps, rest timer, undo, pause-resume across process death, load types, and double finish`:

1. **Start workout from widget** → Creates active draft `WorkoutSessionEntity` via valid seeded program (`full_body_3day`, fixing `BUG-61-12`) and updates widget snapshot.
2. **Load exercise & previous performance** → Displays `"Last 55.0kg × 10"` from prior completed session (`BUG-61-02`).
3. **Adjust weight & reps** → Respects configured increment (`2.5 kg` / `1.25` / `5.0` / `LB`) and persists overrides.
4. **Log set** → Writes `WorkoutSetEntity`, increments completed set count, sets `restTimerEndAtMs`.
5. **Rest timer active** → Snapshot exposes active rest countdown metadata.
6. **Next set ready** → Widget advances cleanly to next set index with preserved load.
7. **Undo set** → Deletes last `WorkoutSetEntity` **and clears `restTimerEndAtMs = null`** (`BUG-61-01`).
8. **Switch exercise (`NEXT`)** → Advances `activeExerciseIndex` and loads next exercise defaults.
9. **Pause workout** → Records `isPaused = true`, `pausedAtMs`; active elapsed time freezes (`"Paused · 10m"`).
10. **Resume across simulated process death** → Accumulates `totalPausedMs` without inflating active workout elapsed duration (`10m` stays `10m` even after a 30-minute pause).
11. **Load-type support** → Verified `KG`, `LB`, `BODYWEIGHT` (`"BW × 15"`), `TIMED` (`"60s hold"`), and `DISTANCE` (`"5.0 km"`).
12. **Finish & double-finish idempotency** → First finish marks `isCompleted = true`, awards XP/PRs; second finish call is a strict no-op (`if (session.isCompleted) return@runInTransaction session`, fixing `BUG-61-03`).

---

## 7. Universal Undo Consistency Report (All 10 Action Types)

Verified in `Phase61WorkoutUndoMigrationPrivacyTest.universal undo reverts all 10 action types cleanly, reconciles dependent habits and XP, preserves historical milestones, and stays idempotent`:

| # | Action Type | Persisted Primary Record | Dependent State Reconciled on Undo | Historical Preservation & Idempotency | Status |
|---|---|---|---|---|---|
| 1 | **Hydration** (`TYPE_WATER`) | `water_logs` row deleted | Re-evaluates `hydration` habit & deletes `xp_water_{date}` if below goal | Unrelated earlier water logs untouched; rapid double-Undo returns no-op | PASS |
| 2 | **Nutrition + Side Water** (`TYPE_MEAL`) | All meal `food_logs` rows + `sideWaterId` deleted | Re-evaluates `calorie_logging`, `protein_floor`, `hydration` habits; removes `xp_protein_{date}` / `xp_water_{date}` if threshold no longer met | Preserves earlier meals on same day | PASS |
| 3 | **Active Workout Set** (`TYPE_WORKOUT_SET`) | Last `workout_sets` row deleted | Clears `restTimerEndAtMs = null` on active session | Never deletes completed historical workout sessions | PASS |
| 4 | **Supplement** (`TYPE_SUPPLEMENT`) | `supplement_logs` row deleted | Restores `remainingServings + 1`; removes `creatine` habit if no other creatine log today | Preserves other supplements | PASS |
| 5 | **Manual Habit** (`TYPE_HABIT`) | `habit_logs` row reverted | Removes habit completion for `habitKey` + date | Preserves other habits | PASS |
| 6 | **Sleep & Recovery / Rest Day** (`TYPE_SLEEP` / `TYPE_RECOVERY`) | Restores prior `RecoveryLogEntity` snapshot (or deletes if created new) | Reverts `sleep_target` & `xp_sleep_{date}` and/or `workout_or_recovery` | Preserves prior recovery fields if row existed before action | PASS |
| 7 | **Body Weight Log** (`TYPE_BODY`) | `body_logs` row deleted | Latest weight falls back cleanly to prior record | Preserves historical weigh-ins | PASS |
| 8 | **Expense Log** (`TYPE_EXPENSE`) | `expenses` row deleted | Monthly spend recomputes cleanly | Preserves other expenses | PASS |
| 9 | **Cardio Log** (`TYPE_CARDIO`) | `cardio_logs` row deleted | Daily cardio totals recompute cleanly | Preserves prior cardio sessions | PASS |
| 10 | **Journal Entry** (`TYPE_JOURNAL`) | `journal_entries` row deleted | Preserves all earlier journal records | Verified process-death persistence via Room `quick_log_events` table | PASS |

**Explicit Policy**: Undo strictly reverts the targeted quick-log event and its directly dependent daily habit/XP status, **never** deleting completed historical workout sessions or already-earned milestone achievements (`achievements` table preserved intact).

---

## 8. Room v5 → v6 Migration & Backup Schema v6 Compatibility

Verified in `Phase61WorkoutUndoMigrationPrivacyTest.room v5 to v6 migration and backup v6 preserve legacy data, saved combos, barcodes, and v5 restore compatibility`:
- **Real SQLite v5 → v6 Migration**: Constructed a genuine SQLite v5 schema with legacy user profile, food logs, water logs, workouts, XP, and settings, ran `MIGRATION_5_6`, and confirmed zero data loss plus creation of `saved_meal_combos`, `packaged_food_barcodes`, and `quick_log_events` (`56` tables total).
- **Backup Schema v6 Export & Restore**: `BackupExportManager` (`BACKUP_SCHEMA_VERSION = 6`) exports and restores `savedMealCombos` and `packagedFoodBarcodes` with duplicate-safe merge/replace semantics (plain JSON & AES-256-GCM encrypted).
- **Backward Compatibility**: Verified legacy v5 JSON backup payloads (lacking v6 keys) restore cleanly with `0` errors.

---

## 9. Complete Phase 6.1 Defect Register (`BUG-61-01` – `BUG-61-19`)

| Bug ID | Subsystem | Root Cause | Resolution | Verification Test |
|---|---|---|---|---|
| `BUG-61-01` | Universal Undo | Undo left stale habits, daily XP (`xp_water_`, `xp_protein_`, `xp_sleep_`), `sideWaterMl`, manual habits, recovery/rest-day, and active rest timer | Rebuilt transactional reconciliation in `BeastCentralLoggingService` + DAO delete helpers | `Phase61WorkoutUndoMigrationPrivacyTest` |
| `BUG-61-02` | Live Workout Widget | Missing previous performance, raw wall-clock duration during pause, and KG-only formatting | Added `Last ...`, active-only duration (`Paused · Xm`), and `BW`/`TIMED`/`DISTANCE`/`LB` formatting in `BeastWidgetSnapshot` | `Phase61WorkoutUndoMigrationPrivacyTest` |
| `BUG-61-03` | Clinical Clearance & Finish Idempotency | `FLAG_MEDICAL_SUPERVISION` omitted from widget block; double-finish could duplicate XP/PRs | Added `FLAG_MEDICAL_SUPERVISION` to `clearanceBlocked`; added `if (session.isCompleted)` guard in `BeastRepository` | `Phase61WorkoutUndoMigrationPrivacyTest` |
| `BUG-61-04` | Under-18 Guardrail | `age < 18` not checked in smart suggestions, widgets, and Quick Log | Wired `PersonalizationEngine.evaluateSafetyGuardrails` (`isUnder18`) into all three | `Phase61WorkoutUndoMigrationPrivacyTest`, `Phase61PersonaEndToEndLoggingTest` |
| `BUG-61-05` | Recipe & Barcode NLP | Natural-language parser ignored saved `recipes` and `packagedFoodBarcodes` | Added recipe & barcode resolution (`HOMEMADE_RECIPE`, `BARCODE_LOCAL`) across engine, AI service, router, and ViewModel | `Phase61Nutrition50CommandAuditTest` (`C40`–`C45`) |
| `BUG-61-06` | Portion Honesty & Unknown Foods | Missing quantities assumed exact; unknown foods dropped silently | Added `quantityExplicit` clarification prompt + unselected `0 kcal` `UNKNOWN_NEEDS_INPUT` item + inline `g`/`kcal`/`P` edit | `Phase61Nutrition50CommandAuditTest` (`C48`–`C50`) |
| `BUG-61-07` | Backup v6 | `BackupExportManager` stayed on v5, omitting combos & barcodes | Upgraded to `BACKUP_SCHEMA_VERSION = 6` with full v1–v5 backward compatibility | `Phase61WorkoutUndoMigrationPrivacyTest` |
| `BUG-61-08` | Read-Only Widgets & Biometric Race | Hydration/Supplements/Recovery/Command widgets still showed write buttons in read-only mode; `QuickLogActivity` started `unlockedState = true` | Hid/routed write buttons when `widgetQuickActionsEnabled == false`; initialized `unlockedState = false` | `Phase61WorkoutUndoMigrationPrivacyTest` |
| `BUG-61-09` | Saved Combo Friction | Allergy-clean saved combos required extra preview confirmation | Added 1-tap `quickLogSavedShortcut` (still opens preview if any warning exists) | `BeastViewModel` + `NutritionScreen` |
| `BUG-61-10` | AI Output Budget & Disclosure | `maxOutputTokens = 2048` tight for multi-item thinking; Settings lacked explicit Google/Firebase data disclosure | Increased `maxOutputTokens = 4096`; added honest Google/Firebase disclosure in Settings | `BeastAiNutritionService`, `ReportsSettingsBackupScreens` |
| `BUG-61-11` | Dry Dal Reference | `"50g dry dal"` mapped to `cooked_dal_katori` (yield `1.0`) | Mapped raw/dry dal cleanly to `dry_dal_mixed` (`350 kcal/100g`) | `Phase61Nutrition50CommandAuditTest` (`C29`) |
| `BUG-61-11b` | Word-Number Regex | Missing `\s+` in word-number regex split `"dosa"`/`"aloo"`/`"annam"` on `"do"`/`"a"` | Separated numeric regex from `\s+`-requiring word-number regex | `Phase61Nutrition50CommandAuditTest` (`C14`, `C22`) |
| `BUG-61-12` | Workout Fallback Program ID | `startOrResumeTodaysWorkout` fell back to non-existent `"prog_5day_ul_ppl"` causing `NoSuchElementException` | Updated fallback to valid seeded `"full_body_3day"` | `Phase61WorkoutUndoMigrationPrivacyTest` |
| `BUG-61-13` | Recipe Substring Hijack | `"100g paneer"` substring-matched `"Home Paneer Bhurji"` (`3100 kcal`) | Enforced exact full-name / multi-word token match in `findRecipeMatch` | `Phase61Nutrition50CommandAuditTest` (`C08`) |
| `BUG-61-14` | Packaged Substring Hijack | `"milk"`/`"butter"` substring-matched `"Amul High Protein Buttermilk"` | Enforced exact full-name / multi-word token match in `findPackagedFoodMatch` | `Phase61Nutrition50CommandAuditTest` (`C09`, `C39`) |
| `BUG-61-16` | Leading Conversational Prefixes | `"For lunch I ate 2 chapati..."`, `"Morning breakfast: 3 ande..."`, `"Dinner maine khaya 2 pulka..."` broke leading qty extraction | Added iterative meal-slot & filler prefix stripping in `stripLeadingFiller` | `Phase61Nutrition50CommandAuditTest` (`C18`, `C19`, `C21`) |
| `BUG-61-17` | Compound Dish Hijack | Single-word catalog `"aloo"` hijacked `"aloo paratha"` and `"tea"` hijacked `"green tea"` | Prioritized multi-word `extraFallbackRefs` (longest alias first) before single-word catalog lookup | `Phase61Nutrition50CommandAuditTest` (`C22`, `C35`) |
| `BUG-61-18` | `"in <qty>"` Splitting | `"2 tsp sugar in 200ml milk"` was not split before numeric quantity | Added `\bin\s+(?=\d)` delimiter in `splitIntoFoodSegments` | `Phase61Nutrition50CommandAuditTest` (`C38`) |
| `BUG-61-19` | Catalog Substring Hijack | `findCatalogMatch` matched `"butter"` inside `"Buttermilk / Chaas (Homemade)"` | Enforced `\b` whole-word boundary matching in `findCatalogMatch` | `Phase61Nutrition50CommandAuditTest` (`C39`) |

---

## 10. Automated Test Breakdown & 15-Persona End-to-End Verification

### A. Strictly Separated Test Evidence (`257 / 257` Passing, `41` Suites, `0` Failures, `0` Lint Errors)

| Verification Layer | Suites | Tests Executed | Passed | Failed | Scope |
|---|---|---|---|---|---|
| **1. Engine Unit Tests (Pure JVM)** | **21** | **146** | **146** | **0** | Calculations, Personalization, 52-command AI Nutrition parser, Command Router, Smart Suggestions, XP curve, Achievements, Cult, 15-persona engine checks |
| **2. Room SQLite Integration & Migration Tests (Robolectric)** | **6** | **38** | **38** | **0** | Real Room v5→v6 migration, Backup v6 & legacy v5 restore, 12-step workout lifecycle, 10-type Universal Undo, 15-persona Room E2E logging, 15-widget snapshot loaders |
| **3. Robolectric Compose UI, Asset & Release Tests** | **14** | **73** | **73** | **0** | Heading contrast, 30 portrait bitmap decodes, 50/96 3D manifest & LRU cache, Security & Biometric UI, Release checkpoint version assertions |
| **4. Physical Android Launcher & Hardware QA** | — | — | — | — | **`NOT TESTED`** (home-screen widget layout/resize, real mic speech, live camera/OCR, biometric hardware prompt) |
| **5. Live Firebase AI Logic Network Round-Trip** | — | — | — | — | **`NOT TESTED`** (Play Integrity App Check, live Gemini latency/quota/streaming on physical Android device) |
| **TOTAL AUTOMATED** | **41** | **257** | **257** | **0** | **`./gradlew :app:testDebugUnitTest --no-daemon` + `./gradlew :app:lintDebug --no-daemon` (`0` errors, `255` warnings)** |

### B. 15-Persona Room-Backed End-to-End Logging Matrix (`Phase61PersonaEndToEndLoggingTest`)

Every persona (`P01`–`P15`) executed offline meal parsing + Room persistence, hydration log + Undo round-trip, workout widget start + clinical guardrail check (or active set log + Undo), Women's Health zero-leak widget firewall check, and character-style persistence check:

| Persona | Profile & Flags | Meal Command | Guardrails Verified | Result |
|---|---|---|---|---|
| `P01` Aarav | 26M, God, Non-Veg | `3 boiled eggs and 1 banana` | Full logging + active set + Undo | PASS |
| `P02` Priya | 28F, Goddess, Veg, Women's Health ON | `2 chapati and 1 katori dal and 100g dahi` | Zero menstrual/cycle leak on widgets | PASS |
| `P03` Sankerth | 25M, God, Eggetarian | `50g dry soya chunks and 200g cooked rice` | Raw yield + cooked rice + Undo | PASS |
| `P04` Meera | 31F, Goddess, Vegan, Allergy: `dairy`, WH ON | `100g tofu and 1 bowl chana` | Vegan clean + zero WH leak | PASS |
| `P05` Alex | 29 NB, Neutral, Veg, Allergy: `peanuts` | `30g peanuts and 1 banana` | Peanut allergy warning emitted | PASS |
| `P06` Rohan | 16M (Under-18), Neutral, Non-Veg | `2 boiled eggs and 250ml milk` | Safe nutrition & body widget mode enforced | PASS |
| `P07` Kavya | 30F, Goddess, `PREGNANCY`, WH ON | `1 bowl upma and 200ml milk` | Silent widget workout start blocked (`requiresInAppConfirmation`) + zero WH leak | PASS |
| `P08` Divya | 32F, Goddess, `POSTPARTUM`, WH ON | `2 idli and 1 bowl sambar` | Silent widget workout start blocked + zero WH leak | PASS |
| `P09` Vikram | 45M, God, `MEDICAL_SUPERVISION` | `150g cooked chicken breast` | Silent widget workout start blocked (`BUG-61-03`) | PASS |
| `P10` Neha | 23F, Neutral, `EATING_DISORDER_SUPPORT`, WH ON | `1 bowl poha and 100g curd` | Safe nutrition & body widget mode + zero WH leak | PASS |
| `P11` Karthik | 24M, God, Non-Veg (Telugu) | `2 gudlu, 1 bowl annam, 1 katori pappu` | Telugu multi-food + active set + Undo | PASS |
| `P12` Anjali | 38F, Goddess, Allergy: `gluten`, WH ON | `2 dosa and 100g perugu` | Gluten-free meal + zero WH leak | PASS |
| `P13` Dev | 34M, God, Non-Veg | `1 scoop whey protein and 300ml water` | Meal + inline `300ml` water + Undo | PASS |
| `P14` Riya | 27F, Goddess, Allergy: `dairy`, WH ON | `200ml doodh and 100g paneer` | Dairy allergy warning emitted + zero WH leak | PASS |
| `P15` Sam | 40 Prefer-not-to-say, Neutral, Veg | `60g dry oats and 1 apple` | Raw oats + neutral style + Undo | PASS |

---

## 11. Honest Remaining Limitations (Require Physical Hardware)

1. **Android Home-Screen Launcher Rendering & Resizing (`NOT TESTED`)**: All 15 widget layouts, RemoteViews bindings, and read-only visibility toggles are verified via Robolectric/JVM, but pixel-exact launcher clipping, dark/light wallpaper contrast, and `4×2` ↔ `4×3` resizing on Pixel Launcher / One UI / MIUI require physical-device verification via `docs/WIDGET_DEVICE_TEST_CHECKLIST.md`.
2. **Real Microphone Speech Recognition (`NOT TESTED`)**: `RecognizerIntent` integration is wired without requiring `RECORD_AUDIO`, but real-world Hindi/Telugu/English speech-to-text accuracy must be verified on a physical Android device.
3. **Real Camera Photo Capture & ML Kit Nutrition Label OCR (`NOT TESTED`)**: Camera/Photo Picker and ML Kit OCR pipelines are wired and unit-tested on parsed text, but optical focus, lighting, and curved Indian package label recognition require physical hardware.
4. **Live Firebase AI Logic Cloud Calls (`NOT TESTED`)**: `gemini-4-hydrogen` / `gemini-3.5-flash-lite` streaming, App Check attestation, real network latency, and quota behavior have not been executed against live Google servers from this container.
5. **Hardware BiometricPrompt (`NOT TESTED`)**: `QuickLogActivity` pre-unlock blank state (`unlockedState = false`) is code-verified, while real fingerprint/face unlock UX requires physical hardware.
