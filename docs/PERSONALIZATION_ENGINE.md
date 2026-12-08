# UNIVERSAL PERSONALIZATION ENGINE SPECIFICATION (PHASE 5.5 + 5.6 HARDENING)

Implemented in `com.example.core.PersonalizationEngine`, `PersonalizedWorkoutGenerator`, and `PersonalizedNutritionEngine`. All calculations run **100% offline** and deterministically on-device.

## 1. Gender Identity vs Physiological Equation Separation

`UserPersonalizationProfileEntity` strictly separates:
- **`genderIdentity`**: `MALE`, `FEMALE`, `NON_BINARY`, `SELF_DESCRIBE`, `PREFER_NOT_TO_SAY` — purely personal identity; **never** forces a transformation path, **never** auto-enables Goddess Health, and **never** changes BMR equations.
- **`physiologicalSexForEquations`**: `UNSPECIFIED` (default), `MALE`, `FEMALE` — optional physiological constant selector exclusively for the Mifflin–St Jeor BMR equation.

## 2. Energy, Uncertainty Ranges, BMI & Macro Methodology (`PersonalizationEngine.kt`)

### A. Mifflin–St Jeor BMR & Explicit Unvalidated Midpoint Disclosure
Given validated & safely clamped weight $W$ (kg), height $H$ (cm), and age $A$ (years):
$$\text{Base} = 10W + 6.25H - 5A$$
- `MALE`: $\text{Base} + 5$ (floor `1050 kcal`)
- `FEMALE`: $\text{Base} - 161$ (floor `1000 kcal`)
- `UNSPECIFIED` (Midpoint): $\text{Base} - 78$ (floor `1025 kcal`) — explicitly disclosed in both `equationLabel` and `uncertaintyNote` as an **unvalidated mathematical midpoint** between the Female (`-161`) and Male (`+5`) Mifflin–St Jeor constants, accompanied by the full Female–Male BMR span and widened TDEE uncertainty range.

### B. Activity Multiplier, TDEE & Uncertainty Ranges
- Occupation baseline: `SEDENTARY` (`1.20`), `LIGHT` (`1.32`), `MODERATE` (`1.44`), `ACTIVE` (`1.56`), `VERY_ACTIVE` (`1.68`).
- Training frequency adjustment: `trainingDaysPerWeek * 0.035`, total clamped to `1.20..1.85`.
- $\text{TDEE} = \text{round}(\text{BMR} \times \text{Multiplier})$.
- **Explicit Uncertainty Ranges (Phase 5.6)**: Surfaces `tdeeRangeLow..tdeeRangeHigh` (`±7%` standard, widened for `UNSPECIFIED`) and `calorieRangeLow..calorieRangeHigh` alongside `uncertaintyNote` and `inputValidationWarnings` for invalid/negative/NaN/out-of-range inputs.

### C. BMI & Mandatory Limitation Disclaimer
- Calculated when both height and weight are valid: $W / (H/100)^2$.
- Always displayed alongside an explicit disclaimer explaining that BMI is a simple height-weight ratio that does not distinguish skeletal muscle from body fat or reflect frame, age, or ethnicity.

### D. Adult & Clinical Safety Guardrails (`evaluateSafetyGuardrails`)
- **Blocks Automatic Calorie Prescription (`blocksAutoCaloriePrescription = true`, `isInformationalOnly = true`, zero automatic deficit)**:
  - Under-18 (`age < 18`)
  - `PREGNANCY`
  - `BREASTFEEDING` (adds conservative maintenance buffer; blocks automatic fat-loss deficit)
  - `POSTPARTUM` (Phase 5.6: blocks automatic fat-loss deficit; clinician-approved pacing only)
  - `EATING_DISORDER_SUPPORT` (also disables weight-loss milestone lists)
  - `MEDICAL_SUPERVISION`
- **Safe Calorie Floors**: `FEMALE >= 1250 kcal`, `UNSPECIFIED >= 1350 kcal`, `MALE >= 1500 kcal`.
- Final recommended calories round cleanly to nearest `50 kcal`.

### E. Manual Target Protection & Audit History (Phase 5.6)
- Editing calories/macros manually in Settings (`saveManualNutritionGoals`) sets `usesManualMacroOverrides = true`.
- `PersonalizationCenterScreen` defaults **"Preserve my existing manual calorie & macro targets"** (`preserveManualTargets`) to `usesManualMacroOverrides` so updating profile fields never silently overwrites custom targets.
- Every applied target change appends an audit row to `nutrition_target_history`.

### F. Macros, Fibre, Hydration & Advisory Calibration
- **Protein**: Lean-adjusted reference weight when BMI > 30; target `1.5–1.8 g/kg` (`60..210 g`), floor `1.2–1.45 g/kg`.
- **Fat**: `27%` of calories with hormonal-health minimum floor `0.65 g/kg` (`>= 40 g`), capped at `35%`.
- **Carbohydrates**: Remaining calories after protein & fat (minimum `90 g`).
- **Fibre**: `~14 g / 1000 kcal` (`22..45 g`).
- **Hydration**: Weight + training-day adjusted (`2000..4500 ml`).
- **Advisory Progress Calibration (`evaluateProgressAdjustment`)**: Requires 2+ weeks of rolling weigh-ins and `>= 8` food days; proposes `±100..±150 kcal` gated behind `requiresExplicitConfirmation = true`.

## 3. Personalized Workout Generation (`PersonalizedWorkoutGenerator.kt`)

- Adapts the expanded **96-exercise universal catalog** (`BeastSeedData` 27 original IDs + `UniversalExerciseCatalog` 69 Phase 5.6 exercises) across **2–6 lifting days/week** inside a 7-day schedule (`FULL_BODY`, `UPPER_LOWER`, `HYBRID`, `PPL`).
- Preserves the **6 animated 3D pilot exercise IDs** whenever compatible with equipment, injuries, and safety flags.
- **Equipment Filtering**: Supports Full Gym, Home Dumbbells, Bodyweight-Only, Resistance Bands, Barbell, Cables, and Machines cleanly.
- **Injury & Maternal Clearance**: Excludes knee-shearing, lumbar axial, shoulder-impingement, and high-IAP crunch/impact movements when flagged; sets `requiresClinicianClearance = true` for Pregnancy/Postpartum.

## 4. Personalized Nutrition Filtering (`PersonalizedNutritionEngine.kt`)

- Strictly filters `food_database` and `meal_templates` by diet (`Vegetarian`, `Eggetarian`, `Non-Veg`, `Vegan`, `Other`) and allergies (`DAIRY`, `SOY`, `NUTS`, `EGG`, `GLUTEN`, `SEAFOOD`, plus custom tokens).
- Budget-aware `suggestProteinGapClosers` deprioritizes supplements when monthly extra budget is tight (`<= ₹4000/mo`) and prioritizes household staples.
- Includes `buildDailyMealBlueprint` (2–4 meals/day) and `convertRawCookedGrams` for Indian & global staples.
