# Beast Guardian Safety Specification

**Source:** `app/src/main/java/com/example/core/BeastGuardianSafetyEngine.kt`  
**Release Checkpoint:** `v2.3.0-beta` (`versionCode = 14`)

## 1. Non-Medical Scope & Disclaimer

Beast Guardian is an **offline, deterministic fitness training safety aid**. It is **not** a medical device and **never**:
- Diagnoses injuries or medical conditions
- Issues medical clearance ("green / cleared to train" status)
- Predicts injury probability percentages
- Prescribes rehabilitation protocols or return-to-sport timelines

## 2. Five-Level Conservative Decision Hierarchy

1. **`EMERGENCY_GUIDANCE`** — Immediate stop + urgent/emergency care guidance (chest pain, shortness of breath at rest, dizziness/fainting, numbness/tingling/loss of limb strength, head impact/concussion symptoms). Blocks training and cooldown stretching; protects streaks.
2. **`SEEK_MEDICAL_ASSESSMENT`** — Pause training and consult a qualified clinician (acute joint swelling/instability, audible pop/snap with pain, pain worsening at rest/night, inability to bear weight or move normally).
3. **`STOP_AFFECTED_ACTIVITY`** — Severe localized pain (`≥ 4/5`), sharp pain during movement, or an active clinician restriction. Blocks loading/stretching affected regions and offers safe stop or strictly unaffected swaps.
4. **`MODIFICATION_SUGGESTED`** — Moderate discomfort (`2–3/5`), low sleep (`< 5.5 h`), high fatigue/soreness (`≥ 4/5`), workload spike (`≥ 1.35×` 4-week average with `≥ 12` working sets), or clinical profile guardrails (pregnancy, postpartum, medical supervision).
5. **`NO_REPORTED_CONCERN`** — No red flags or discomfort reported today; reminds user to warm up and stop if sharp pain develops.

## 3. Ten Explicit Red Flags

- `CHEST_PAIN_OR_PRESSURE` (Emergency)
- `SHORTNESS_OF_BREATH_AT_REST` (Emergency)
- `DIZZINESS_OR_FAINTING` (Emergency)
- `NUMBNESS_TINGLING_OR_WEAKNESS` (Emergency)
- `HEAD_IMPACT_OR_CONCUSSION` (Emergency)
- `ACUTE_JOINT_SWELLING_OR_INSTABILITY` (Medical Assessment)
- `AUDIBLE_POP_OR_SNAP_WITH_PAIN` (Medical Assessment)
- `UNABLE_TO_BEAR_WEIGHT` (Medical Assessment)
- `REST_OR_NIGHT_PAIN_WORSENING` (Medical Assessment)
- `SHARP_PAIN_DURING_MOVEMENT` (Stop Affected Activity)

## 4. 15-Region Front/Back Interactive Body Map

Regions: `NECK`, `SHOULDERS`, `CHEST`, `UPPER_BACK`, `LOWER_BACK`, `ELBOWS`, `WRISTS`, `HIPS`, `GLUTES`, `QUADS`, `HAMSTRINGS`, `KNEES`, `CALVES`, `ANKLES`, `FEET`.

Visual states (explicitly **zero green "cleared" state**):
- `UNKNOWN_UNREPORTED` ("Unreported (Not Cleared)" — neutral slate)
- `REPORTED_SORENESS` (amber)
- `REPORTED_PAIN` (coral/red)
- `CLINICIAN_RESTRICTION` (crimson lock)

Conservative exercise loading filter (`exerciseLoadsRegion`) catches primary lifts AND lower-body conditioning (e.g., knee pain flags squats, lunges, leg press, leg extensions, incline treadmill walking, cycling, and rowing ergometer intervals).

## 5. Safety Invariants & Privacy

- **Streak Protection:** Stopping a workout for safety marks `streakProtected = true` and preserves daily streak/mission progress without penalty.
- **Universal Undo Safety Guard:** `BeastCentralLoggingService.undoLatestQuickLog()` refuses to silently erase a safety-stop event (`GUARDIAN_SAFETY_STOP` is non-undoable via Quick Log Undo) so safety history and streak protection remain intact.
- **Widget & Notification Privacy Sanitization:** `sanitizeForWidgetOrNotification` outputs only neutral labels (`Ready`, `Adapted Session`, `Safety Check Active`, `Session Paused`)—never leaking body regions, pain severity, user notes, or Women's Health data.
