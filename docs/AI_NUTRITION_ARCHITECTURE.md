# AI Nutrition Intelligence Architecture (Phase 6A)

## 1. Design Philosophy: Offline-First, Human-Verified
PROJECT BEAST MODE treats cloud AI as an **optional enhancement**, never a hard dependency or an automatic writer:
1. **Deterministic Local Engine First (`AiNutritionEngine`)**: Runs synchronously on-device with zero network latency or cost.
2. **Optional Cloud AI (`BeastAiNutritionService`)**: Invoked via Firebase AI Logic (`Firebase.ai`) ONLY when the user explicitly opts in, grants consent, and remains under their daily cap (`aiDailyCap`, default `15/day`).
3. **Mandatory Confirmation (`AiMealReviewCard`)**: Neither offline NLP, voice input, label OCR, nor Gemini AI ever auto-saves a meal. Every estimate appears in an editable review card with source badge, portion scaling, clarification chips, uncertainty range (`kcalMin–kcalMax`), and dietary/allergy warnings.

---

## 2. Deterministic Local Parsing Pipeline (`AiNutritionEngine.kt`)
- **Multilingual Aliases**: Recognizes English, Hindi (`anda`, `roti`, `chapati`, `dal`, `dahi`, `chawal`, `paneer`, `kela`, `doodh`, `poha`, `upma`, `chana`, `rajma`, `soya`, `paratha`, `idli`, `dosa`), and Telugu (`guddu`, `pappu`, `annam`, `perugu`, `aratipandu`, `palu`, `pesarattu`, `ragi sangati`) food names and number words (`ek/do/teen/chaar`, `okati/rendu/moodu`).
- **Indian Household Measures**: Converts `katori`, `bowl`, `cup`, `glass`, `tbsp`, `tsp`, `spoon`, `plate`, `piece`, `slice`, `handful`, `scoop`, `g`, `kg`, `ml`, and `l` to gram/ml equivalents grounded against `FoodItemEntity` in Room.
- **Raw vs Cooked Awareness**: Detects `raw`, `dry`, `uncooked`, `boiled`, `cooked` keywords and surfaces interactive clarification chips when preparation oil, milk/sugar, or raw-vs-cooked ambiguity affects calorie estimates.
- **Relative Date & Meal Slot Detection**: Recognizes `yesterday` and meal slots (`Pre-Workout`, `Breakfast`, `Morning Snack`, `Lunch`, `Evening Snack`, `Dinner`, `Post-Workout`) or infers from clock time.
- **Side Hydration Extraction**: Automatically splits inline water mentions (e.g. `"2 boiled eggs and 500 ml water"`) into `sideWaterMl` logged alongside the meal.
- **Repeat-Meal & Saved Combo Resolution**: Resolves `"same breakfast as yesterday"` / `"repeat lunch"` from Room history and supports 1-tap `SavedMealComboEntity` reuse (`saved_meal_combos` table).

---

## 3. Optional Firebase AI Logic Integration (`BeastAiNutritionService.kt`)
- **Models & Failover**: Primary `gemini-4-hydrogen` (`ThinkingLevel.LOW`, 25s timeout) with automatic failover to `gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL`, 35s timeout), streaming structured JSON (`responseMimeType = "application/json"`, `Schema.obj(...)`) into a `StringBuilder`.
- **Local Verified Query Cache**: Repeated identical text prompts reuse cached parsed candidates with `0` quota spent.
- **Untrusted Output Validation (`validateAndBuildStructuredAiMeal`)**:
  - Rejects blank items, negative/NaN/infinite numbers, and out-of-bounds macros.
  - Clamps confidence (`0.0..1.0`) and grounds recognized items against the local verified catalog (`FoodItemEntity`).
  - Computes explicit uncertainty ranges (`kcalMin..kcalMax`) and flags hidden oil/gravy risks for meal photos.
- **Ephemeral Meal Photos**: Photos selected via Android `PickVisualMedia` (zero storage permission) are decoded and downscaled in memory (`maxDim = 768`), sent only if `aiMealPhotoEnabled && aiMealPhotoConsent`, and never saved to disk.

---

## 4. Barcode & ML Kit Nutrition Label OCR
- **Local Packaged Barcode Catalog (`packaged_food_barcodes`)**: Pre-seeded with common Indian fitness staples (whey, oats, paneer, curd, peanut butter, tofu) and user-extensible offline.
- **On-Device ML Kit Text Recognition**: Extracts `Energy (kcal)`, `Protein`, `Carbohydrates`, `Total Fat`, `Dietary Fibre`, `Serving Size`, and `Ingredients` from nutrition facts labels, automatically normalizing `Per Serving` labels to `Per 100g`.

---

## 5. Safety & Personalization Compliance
- **Dietary & Allergy Warnings**: Evaluates every parsed item against `UserProfileEntity.dietaryPreference` and `allergiesCsv` via `PersonalizedNutritionEngine.evaluateTextCompatibility(...)`.
- **Eating Disorder Support Guardrail (`FLAG_ED_SUPPORT`)**: Hides calorie numbers, calorie deficits, and macro targets in `AiMealReviewCard`, `NutritionScreen`, and `BeastSmartSuggestionsEngine`.
