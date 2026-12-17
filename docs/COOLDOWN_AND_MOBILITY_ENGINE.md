# Cooldown, Mobility & Heuristic Recovery Engine Specification

**Source:** `app/src/main/java/com/example/core/CooldownAndMobilityEngine.kt`  
**Release Checkpoint:** `v2.3.0-beta` (`versionCode = 14`)

## 1. Completed-Work RESET Cooldowns

`CooldownAndMobilityEngine.generateResetCooldown` inspects only **completed non-warmup working sets** (`isCompleted && !isWarmup`) from the current session rather than the originally planned template:

- If a user finished only upper-body sets before ending early, RESET offers upper-body decompression and breathing—never unworked lower-body stretches.
- **Safety Suppression:** If `BeastGuardianSafetyEngine` reports `EMERGENCY_GUIDANCE`, `SEEK_MEDICAL_ASSESSMENT`, or an acute painful/clinician-restricted region, automated stretching for affected regions is suppressed (never recommending stretching a painful joint as self-treatment).
- **Zero Pseudoscience:** Cooldown copy focuses exclusively on gradual heart-rate down-regulation, breathing cadence, and comfortable post-session range-of-motion—never claiming toxin removal, lactic-acid flushing, or guaranteed soreness elimination.

## 2. Active Recovery vs. Complete Rest Day

`RecoveryScreen` and `CooldownAndMobilityEngine.recommendRecoveryDayMode` distinguish clearly between:

- **Complete Rest Day (Recommended):** Triggered by poor sleep (`< 5.5 h`), high fatigue/soreness (`≥ 4/5`), active red flags, or recent safety stops. Protects streaks without demanding physical output.
- **Gentle Active Recovery:** Optional `10–20 min` low-intensity walking, breathing, and gentle mobility when readiness is moderate and no pain/medical flags are active.

## 3. Heuristic Muscle Recovery Estimates

`CooldownAndMobilityEngine.estimateMuscleRecovery` computes directional per-muscle load snapshots (`Fresh`, `Recovering`, `Recently Loaded`) from recent completed working sets (`!isWarmup`), self-reported soreness, and body-map discomfort reports:

- **Mandatory Labeling:** Every UI card and report explicitly displays **`Heuristic Estimate`** and clarifies that recovery timing varies individually and is **not** a biological readiness guarantee or fixed 24/48/72-hour countdown.
- **Pain/Restriction Override:** Any region with an active `PAIN` or `CLINICIAN_RESTRICTION` report is never shown as `Fresh` or `Cleared`.
