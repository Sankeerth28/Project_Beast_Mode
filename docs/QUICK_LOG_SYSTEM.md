# Universal Quick Log & Command Router System (Phase 6C)

## 1. Architecture Overview
`QuickLogActivity` is a lightweight `FragmentActivity` designed to complete everyday fitness logging in **1–2 taps** without loading the full 31-destination navigation graph.

### Entry Points
1. **Home-Screen Widgets**: Action chips on Fuel Command, Live Workout, Body Progress, Recovery, Supplements, and Beast Command Centre widgets.
2. **Android App Shortcuts (`res/xml/shortcuts.xml`)**: Long-press launcher icon → `AI Meal Log`, `Voice Log`, `Instant Command`, `+250ml Water`.
3. **Home Dashboard**: Compact **Instant Command • Less Logging** strip (`Command`, `AI Meal`, `Voice`, `+Water`, `Quick Set`) + real-history Smart Suggestion actions.
4. **Android Share Sheet (`ACTION_SEND`)**:
   - `text/plain` → routes shared meal text or notes directly into `MODE_AI_MEAL` / `MODE_COMMAND`.
   - `image/*` → routes shared meal photo into `MODE_PHOTO_MEAL` (subject to opt-in photo consent; ephemeral in-memory).
5. **Settings & Nutrition Screen**: Direct launch for `MODE_SCAN_LABEL` (barcode + ML Kit Nutrition Label OCR) and `MODE_COMMAND`.

---

## 2. Supported Quick Log Modes (`QuickLogActivity`)
| Mode Constant | Purpose | Sensitive Lock Gate |
|---|---|---|
| `COMMAND` | Universal natural-language command bar (`BeastCommandRouter`) | No |
| `AI_MEAL` | Natural-language / repeat / saved combo meal preview & confirm | No |
| `VOICE_MEAL` | Android `RecognizerIntent` voice capture → multi-item meal review | No |
| `PHOTO_MEAL` | Ephemeral meal photo picker (`PickVisualMedia`) → AI range preview | No |
| `SCAN_LABEL` | Local barcode lookup + ML Kit Nutrition Label OCR extraction | No |
| `HYDRATION` | `+100 / +250 / +500 / +Bottle` water + Undo | No |
| `WORKOUT_SET` | Quick active-set weight/reps/log/undo/next control | No |
| `WORKOUT_FINISH` | Explicit confirmation to complete active workout session | No |
| `CARDIO` | Quick activity type + duration + optional steps | No |
| `SUPPLEMENTS` | 1-tap pending supplement check + Undo | No |
| `SLEEP_RECOVERY` | Sleep hours + soreness/energy ratings + Rest Day toggle | No |
| `HABITS` | Manual daily habit check-off | No |
| `BODY` | Weight (kg) & waist (cm) measurement entry | **Yes** (if Biometric Lock + Sensitive Gate enabled) |
| `EXPENSE` | Fitness expense amount (₹), category & note | **Yes** |
| `JOURNAL` | Quick future-self reflection entry | **Yes** |
| `PRIVATE_WELLNESS` | Discreet launcher into private in-app Wellness module | **Yes** |

---

## 3. Deterministic Command Router (`BeastCommandRouter.kt`)
Parses free-form text or voice locally without network calls:
- **Water**: `"Add 500ml water"`, `"Drank 1 L water"` → `CommandPlan.LogWater`
- **Workout Set**: `"Log 8 reps at 62.5 kg"`, `"10 reps 50kg"` → `CommandPlan.LogWorkoutSet`
- **Start Workout**: `"Start workout"`, `"Begin push day"` → `CommandPlan.StartWorkout`
- **Sleep**: `"Slept 7.5 hours"` → `CommandPlan.LogSleep`
- **Cardio**: `"30 min running"`, `"45 min brisk walk"` → `CommandPlan.LogCardio`
- **Supplements**: `"Took creatine"`, `"Had vitamin d"` → `CommandPlan.LogSupplement`
- **Expenses**: `"Spent 450 on groceries"` → `CommandPlan.LogExpense` (requires confirmation)
- **Meals (Default Fallback)**: `"2 boiled eggs and 1 banana"`, `"Same breakfast as yesterday"` → `CommandPlan.ReviewMeal` (always shows editable review card before saving)

---

## 4. Central Logging Service & Universal Undo (`BeastCentralLoggingService.kt`)
- Every write executes inside `repository.runInTransaction { ... }`.
- Every action records a `QuickLogEventEntity` with a unique `clientActionId` index, preventing accidental duplicate records on double-taps.
- `undoLatestQuickLog()`, `undoLastHydration()`, `undoLastFoodBatch()`, `undoLastActiveSet()`, and `undoLastSupplement()` delete exact inserted row IDs cleanly and re-sync widgets immediately.
