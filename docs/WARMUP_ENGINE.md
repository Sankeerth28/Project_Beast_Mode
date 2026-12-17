# PRIME Warm-Up & Ramp-Up Engine Specification

**Source:** `app/src/main/java/com/example/core/PrimeWarmupEngine.kt`  
**Release Checkpoint:** `v2.3.0-beta` (`versionCode = 14`)

## 1. Design Principles

- **Strictly Gender-Neutral:** `PrimeWarmupEngine.generatePrimeRoutine` accepts training targets, available minutes, equipment profile, and active safety restrictions—never user gender identity or character theme. Male, female, and neutral profiles with identical splits and equipment receive identical warm-up prescriptions.
- **Equipment-Aware:** Filters warm-up drills by available equipment (`BODYWEIGHT`, `BAND`, `DUMBBELL`, `BARBELL`, `CABLE`, `GYM_FULL`) and falls back cleanly to zero-equipment drills for home/travel sessions.
- **Safety-Filtered:** Excludes any warm-up drill that loads a body region marked painful or clinician-restricted in `BeastGuardianSafetyEngine`. Suppressed completely under `EMERGENCY_GUIDANCE` or `SEEK_MEDICAL_ASSESSMENT`.
- **Time-Scaled:** Automatically scales drill count and hold/rep duration to fit `3–12 min` windows based on available session time.

## 2. Four-Stage PRIME Structure

1. **General Pulse Raiser (1–2 min):** Low-impact systemic elevation (e.g., brisk marching, jumping jacks when knee-safe, or upper-body ergometer/arm circles when lower-body restricted).
2. **Dynamic Joint Mobility (2–3 min):** Controlled active range-of-motion prep matched to session joints (thoracic openers, hip 90/90 switches, shoulder wall slides, ankle dorsiflexion rocks).
3. **Muscle Activation (1–2 min):** Light neural recruitment (band pull-aparts, scapular push-ups, glute bridge march, dead bug).
4. **Movement-Specific Rehearsal:** Light unloaded rehearsal of the opening primary pattern.

## 3. Exercise-Specific Ramp-Up Calculator (`isWarmup = true`)

`PrimeWarmupEngine.buildRampUpSets` generates progressive percentage-based warm-up sets based on the user's target working weight and equipment load type:

- **Heavy Barbell / Machine Compounds:** Progressive 3–4 ramp steps (e.g., `40% × 8`, `60% × 5`, `75% × 3`, `85–90% × 1–2`) rounded cleanly to practical plate increments (`2.5 kg` barbell, `2.0 kg` dumbbell).
- **Light Isolation / Bodyweight:** 1 light rehearsal set or skipped cleanly when unnecessary.
- **Strict Metric Isolation:** Every generated ramp-up `WorkoutSetEntity` is persisted with `isWarmup = true` and excluded from:
  - Total working volume (`kg`)
  - Working set counts & weekly workload spike ratios (`BeastGuardianSafetyEngine.countWorkingSetsOnly`)
  - Estimated 1RM (e1RM) and Personal Record (PR) detection
  - XP volume bonuses
