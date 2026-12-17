# AI, Widget & Instant Logging Privacy and Security Model (Phase 6F)

## Phase 6.3.1 InBody privacy

InBody OCR and editable review run on device. Cloud extraction is unavailable because validated measurements alone cannot recover missing or ambiguous entries. The outbound InBody payload is empty. The local OCR preview may contain identifiers. Keep it local and out of logs and crash metadata.

Backup import clears imported permissions for Coach, meal photo, InBody and wellness sharing. Restored health records and other settings remain supported. Room stays at version 9.

Any future InBody cloud operation requires a documented purpose, a strict measurement allowlist, exact payload preview and fresh consent. Measurements remain sensitive health information. Missing or ambiguous values require local review.


## 1. Strict Opt-In Consent Boundaries
- **Offline by Default**: Both AI Text Nutrition (`aiCoachEnabled && aiConsentGranted`) and AI Meal Photo Analysis (`aiMealPhotoEnabled && aiMealPhotoConsent`) default to **`false`**.
- **Separate Text vs Photo Consents**: Enabling text coaching/parsing does NOT enable photo analysis, and vice versa.
- **Daily Request Quota**: Enforced locally via `AppSettingsEntity.aiDailyRequestDate`, `aiDailyRequestCount`, and `aiDailyCap` (default `15/day`). Local verified cache hits consume `0` quota.

---

## 2. Minimal Payload & Data-Isolation Invariants
When optional Firebase AI Logic is invoked by `BeastAiNutritionService`:
- **Sent**: ONLY the user's explicit meal text (truncated to 400 chars), optional meal slot hint, or ephemeral downscaled meal photo bitmap (`<= 768 px` longest edge).
- **NEVER Sent**:
  - Menstrual cycle records or symptom logs (`menstrual_cycles`, `wellness_symptom_logs`)
  - Private progress photos (`progress_photos`) or Vision Board images
  - Future-Self Journal entries (`journal_entries`)
  - Body weight history, InBody reports, or medical notes
  - Personal expenses or financial budgets (`expenses`, `budgets`)
- **Ephemeral Photo Handling**: Selected meal photos are decoded transiently in RAM and never written to permanent storage or included in backups.

---

## 3. Untrusted AI Output Sanitization
All Gemini responses pass through `AiNutritionEngine.validateAndBuildStructuredAiMeal(...)`:
- Strict `Schema.obj(...)` structured JSON response constraint.
- Rejects NaN, Infinity, negative numbers, blank item names, and implausible macro values (`kcal`, `proteinG`, `carbsG`, `fatG`, `fibreG` bounded).
- Prioritizes verified local catalog values (`FoodItemEntity`) when matched.
- Always sets `requiresUserConfirmation = true` — **zero silent/automatic database writes from AI**.

---

## 4. Android Permissions & Play Policy Hygiene
- **Zero Broad Storage Permissions**: Photo selection uses Android's zero-permission Photo Picker (`ActivityResultContracts.PickVisualMedia`).
- **Zero Background Microphone Listening**: Voice logging uses Android's standard `RecognizerIntent.ACTION_RECOGNIZE_SPEECH` activity only when explicitly tapped by the user.
- **Internal Receivers Hardened**: `BeastWidgetActionReceiver` is declared `android:exported="false"` and validates every incoming action against `BeastWidgetUpdater.ALLOWED_ACTIONS`.
- **Immutable PendingIntents**: Every widget and notification `PendingIntent` enforces `PendingIntent.FLAG_IMMUTABLE`.
- **Sensitive Quick Log Biometric Gate**: When `biometricLockEnabled` and `requireUnlockForSensitive` are active, `QuickLogActivity` gates `BODY`, `EXPENSE`, `JOURNAL`, and `PRIVATE_WELLNESS` modes behind Android `BiometricPrompt` / device credential authentication.

---

## 5. Widget Privacy & Clinical Guardrails
- **Zero Menstrual Data on Widgets**: `BeastWidgetSnapshotLoader` has zero DAO calls to menstrual or wellness symptom tables (verified across all 15 synthetic personas in `Phase6PersonaRegressionTest`).
- **Optional Discreet Wellness Shortcut**: Hidden by default; even when enabled by a Women's Health user, it only shows a generic `"Wellness"` shortcut button on Command Centre and displays zero cycle/symptom text.
- **ED Support Mode (`FLAG_ED_SUPPORT`)**: Hides calorie totals/deficits on `NutritionScreen`, `AiMealReviewCard`, `BeastSmartSuggestionsEngine`, and `NutritionWidgetProvider`.
- **Clinical Workout Widget Safety**: Users flagged with `PREGNANCY`, `POSTPARTUM`, or `MEDICAL_SUPERVISION` cannot auto-start workouts via 1-tap widget action without in-app safety confirmation.
