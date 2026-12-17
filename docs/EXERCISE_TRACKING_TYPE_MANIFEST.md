# Exercise Tracking Type Manifest (Phase 6.3A)

Authoritative mapping of all **123 movements** across `BeastSeedData` (27), `UniversalExerciseCatalog` (69), and `PrepRecoveryCatalog` (27 unique movements + 12 shared catalog IDs) into **13 explicit `ExerciseTrackingType` modalities**.

Source of truth in code: `com.example.core.ExerciseTrackingTypes` (`/app/src/main/java/com/example/core/ExerciseTrackingTypes.kt`).

---

## 1. Taxonomy & Calculation Rules

| Tracking Type | Key | Required Inputs | Optional Inputs | Timer Support | Tonnage Calculation | PR Metric |
|---|---|---|---|---|---|---|
| Weighted Strength | `WEIGHTED_STRENGTH` | Weight (`kg`/`lb`), Reps | RIR | No | `weightKg × reps` | `ESTIMATED_1RM` (Epley) |
| Independent Weights | `INDEPENDENT_WEIGHTS` | Per-hand Weight, Reps | RIR | No | `2 × weightKg × reps` | `ESTIMATED_1RM` (Epley) |
| Bodyweight Reps | `BODYWEIGHT_REPS` | Reps | `+Added Load` / `-Assist`, RIR | No | Excluded (`0.0`) | `MAX_REPS` |
| Isometric Hold | `ISOMETRIC_HOLD` | Hold Duration (`sec`) | `+Added Weight`, RIR | Countdown (45s) | Excluded (`0.0`) | `MAX_HOLD_SEC` |
| Unilateral Reps | `UNILATERAL_REPS` | Weight, L/R or Side Reps | Side (`L`, `R`, `ALT`, `L+R`), RIR | No | `weightKg × effectiveReps` | `WEIGHT` (fallback `MAX_REPS`) |
| Unilateral Timed | `UNILATERAL_TIMED` | L & R Hold Duration (`sec`) | Auto L→R Switch | Countdown (30s/side) | Excluded (`0.0`) | `MAX_HOLD_SEC` |
| Static Stretching | `STATIC_STRETCH` | Hold Duration (`sec`, optional L/R) | Comfort / Side | Countdown (25–30s) | Excluded (`0.0`) | `NONE` (no 1RM/PR) |
| Dynamic Mobility | `DYNAMIC_MOBILITY` | Duration (`sec`) or L/R Duration | Optional Reps, Side | Countdown (30–60s) | Excluded (`0.0`) | `NONE` (no 1RM/PR) |
| Cardiovascular | `CARDIO_DURATION_DISTANCE` | Duration (`sec`) and/or Distance (`m`/`km`) | Speed (`km/h`), Incline `%` | Stopwatch / Countdown | Excluded (`0.0`) | `BEST_DISTANCE_M` (fallback `MAX_HOLD_SEC`) |
| Loaded Carry | `LOADED_CARRY` | Weight/hand (`kg`/`lb`) + Dist (`m`) or Time | Both Dist & Time | Stopwatch | Excluded (`0.0`) | `BEST_CARRY_SCORE` (`weight × dist/time`) |
| Resistance Band | `RESISTANCE_BAND` | Band Tension Level (`LIGHT`..`XX_HEAVY`), Reps | Side (`L+R`/`ALT`), Duration, RIR | No | Excluded (`0.0`) | `MAX_REPS` |
| Breathing & Recovery | `BREATHING_RECOVERY` | Duration (`sec`) | Breath Cycles | Countdown (120s) | Excluded (`0.0`) | `NONE` (no 1RM/PR) |
| Conditioning & Intervals | `CONDITIONING` | Rounds, Work/Rest (`s/s`) or Duration/Reps | Optional Load | Countdown / Interval | Excluded (`0.0`) | `MAX_HOLD_SEC` |

---

## 2. Complete 123-Movement Manifest

### A. BeastSeedData Core Program Library (27 Movements)

| # | ID | Name | Primary Muscle | Legacy Load Type | Tracking Type | Unilateral | Default Timer | Default Reps |
|---:|---|---|---|---|---|---|---|---|
| 1 | `incline_db_press` | Incline Dumbbell Press | Upper Chest | `DUMBBELL_PER_HAND` | `INDEPENDENT_WEIGHTS` | No | — | 8–12 |
| 2 | `flat_machine_chest_press` | Flat Machine Chest Press | Chest | `MACHINE` | `WEIGHTED_STRENGTH` | No | — | 8–12 |
| 3 | `seated_shoulder_press` | Seated Shoulder Press | Shoulders | `DUMBBELL_PER_HAND` | `INDEPENDENT_WEIGHTS` | No | — | 8–12 |
| 4 | `cable_chest_fly` | Cable Chest Fly | Chest | `MACHINE` | `WEIGHTED_STRENGTH` | No | — | 12–15 |
| 5 | `db_lateral_raise` | Dumbbell Lateral Raise | Lateral Delts | `DUMBBELL_PER_HAND` | `INDEPENDENT_WEIGHTS` | No | — | 12–20 |
| 6 | `triceps_rope_pushdown` | Triceps Rope Pushdown | Triceps | `MACHINE` | `WEIGHTED_STRENGTH` | No | — | 10–15 |
| 7 | `overhead_triceps_ext` | Overhead Triceps Extension | Triceps | `MACHINE` | `WEIGHTED_STRENGTH` | No | — | 10–15 |
| 8 | `lat_pulldown` | Lat Pulldown | Lats | `MACHINE` | `WEIGHTED_STRENGTH` | No | — | 8–12 |
| 9 | `chest_supported_row` | Chest-Supported Row | Upper Back | `MACHINE` | `WEIGHTED_STRENGTH` | No | — | 8–12 |
| 10 | `single_arm_cable_pulldown` | Single-Arm Cable Pulldown | Lats | `MACHINE` | `UNILATERAL_REPS` | Yes (`L+R`) | — | 10–15 |
| 11 | `reverse_pec_deck` | Reverse Pec Deck | Rear Delts | `MACHINE` | `WEIGHTED_STRENGTH` | No | — | 12–20 |
| 12 | `incline_db_curl` | Incline Dumbbell Curl | Biceps | `DUMBBELL_PER_HAND` | `INDEPENDENT_WEIGHTS` | No | — | 10–15 |
| 13 | `hammer_curl` | Hammer Curl | Biceps | `DUMBBELL_PER_HAND` | `INDEPENDENT_WEIGHTS` | No | — | 10–15 |
| 14 | `leg_press_hack_squat` | Leg Press / Hack Squat | Quads | `MACHINE` | `WEIGHTED_STRENGTH` | No | — | 8–12 |
| 15 | `romanian_deadlift` | Romanian Deadlift | Hamstrings | `BARBELL_TOTAL` | `WEIGHTED_STRENGTH` | No | — | 8–12 |
| 16 | `leg_extension` | Leg Extension | Quads | `MACHINE` | `WEIGHTED_STRENGTH` | No | — | 12–15 |
| 17 | `seated_leg_curl` | Seated Leg Curl | Hamstrings | `MACHINE` | `WEIGHTED_STRENGTH` | No | — | 10–15 |
| 18 | `standing_calf_raise` | Standing Calf Raise | Calves | `MACHINE` | `WEIGHTED_STRENGTH` | No | — | 12–20 |
| 19 | `cable_crunch` | Cable Crunch | Abs | `MACHINE` | `WEIGHTED_STRENGTH` | No | — | 12–15 |
| 20 | `incline_machine_press` | Incline Machine Press | Upper Chest | `MACHINE` | `WEIGHTED_STRENGTH` | No | — | 8–12 |
| 21 | `seated_cable_row` | Seated Cable Row | Mid Back | `MACHINE` | `WEIGHTED_STRENGTH` | No | — | 8–12 |
| 22 | `pec_deck_fly` | Pec Deck Fly | Chest | `MACHINE` | `WEIGHTED_STRENGTH` | No | — | 12–15 |
| 23 | `cable_lateral_raise` | Cable Lateral Raise | Lateral Delts | `MACHINE` | `UNILATERAL_REPS` | Yes (`L+R`) | — | 12–20 |
| 24 | `preacher_curl` | Preacher Curl | Biceps | `MACHINE` | `WEIGHTED_STRENGTH` | No | — | 10–15 |
| 25 | `hip_thrust` | Hip Thrust | Glutes | `BARBELL_TOTAL` | `WEIGHTED_STRENGTH` | No | — | 10–12 |
| 26 | `seated_calf_raise` | Seated Calf Raise | Calves | `MACHINE` | `WEIGHTED_STRENGTH` | No | — | 12–20 |
| 27 | `reverse_crunch` | Reverse Crunch | Abs | `BODYWEIGHT` | `BODYWEIGHT_REPS` | No | — | 12–15 |

### B. Universal Exercise Catalog (69 Movements)

| # | ID | Name | Primary Muscle | Legacy Load Type | Tracking Type | Unilateral | Default Timer | Default Reps |
|---:|---|---|---|---|---|---|---|---|
| 28 | `push_up` | Push-Up | Chest | `BODYWEIGHT` | `BODYWEIGHT_REPS` | No | — | 8–20 |
| 29 | `incline_push_up` | Incline Push-Up | Chest | `BODYWEIGHT` | `BODYWEIGHT_REPS` | No | — | 10–20 |
| 30 | `flat_db_bench_press` | Flat Dumbbell Bench Press | Chest | `DUMBBELL_PER_HAND` | `INDEPENDENT_WEIGHTS` | No | — | 8–12 |
| 31 | `barbell_bench_press` | Barbell Bench Press | Chest | `BARBELL_TOTAL` | `WEIGHTED_STRENGTH` | No | — | 5–10 |
| 32 | `band_chest_press` | Resistance Band Chest Press | Chest | `BAND` | `RESISTANCE_BAND` | No | — | 12–20 |
| 33 | `chest_dips` | Chest Dips (Assisted or Weighted) | Chest | `BODYWEIGHT` | `BODYWEIGHT_REPS` | No | — | 6–15 |
| 34 | `pull_up` | Pull-Up (Strict) | Lats | `BODYWEIGHT` | `BODYWEIGHT_REPS` | No | — | 4–12 |
| 35 | `assisted_pull_up` | Machine / Band Assisted Pull-Up | Lats | `MACHINE` | `BODYWEIGHT_REPS` | No | — | 6–12 |
| 36 | `inverted_row` | Inverted Bodyweight Row | Upper Back | `BODYWEIGHT` | `BODYWEIGHT_REPS` | No | — | 8–15 |
| 37 | `single_arm_db_row` | Single-Arm Dumbbell Row | Lats | `DUMBBELL_PER_HAND` | `UNILATERAL_REPS` | Yes (`L+R`) | — | 8–12 |
| 38 | `barbell_bent_over_row` | Barbell Bent-Over Row | Mid Back | `BARBELL_TOTAL` | `WEIGHTED_STRENGTH` | No | — | 6–10 |
| 39 | `band_seated_row` | Resistance Band Seated Row | Mid Back | `BAND` | `RESISTANCE_BAND` | No | — | 12–20 |
| 40 | `band_lat_pulldown` | Resistance Band Lat Pulldown | Lats | `BAND` | `RESISTANCE_BAND` | No | — | 12–20 |
| 41 | `straight_arm_cable_pulldown` | Straight-Arm Cable Pulldown | Lats | `MACHINE` | `WEIGHTED_STRENGTH` | No | — | 12–15 |
| 42 | `standing_barbell_ohp` | Standing Barbell Overhead Press | Shoulders | `BARBELL_TOTAL` | `WEIGHTED_STRENGTH` | No | — | 5–10 |
| 43 | `arnold_db_press` | Arnold Dumbbell Press | Shoulders | `DUMBBELL_PER_HAND` | `INDEPENDENT_WEIGHTS` | No | — | 8–12 |
| 44 | `pike_push_up` | Pike Push-Up | Shoulders | `BODYWEIGHT` | `BODYWEIGHT_REPS` | No | — | 6–12 |
| 45 | `cable_face_pull` | Cable Face Pull | Rear Delts | `MACHINE` | `WEIGHTED_STRENGTH` | No | — | 12–20 |
| 46 | `band_pull_apart` | Band Pull-Apart | Rear Delts | `BAND` | `RESISTANCE_BAND` | No | — | 15–25 |
| 47 | `bent_over_db_rear_delt_fly` | Bent-Over Dumbbell Rear Delt Fly | Rear Delts | `DUMBBELL_PER_HAND` | `INDEPENDENT_WEIGHTS` | No | — | 12–20 |
| 48 | `ez_bar_bicep_curl` | EZ-Bar Bicep Curl | Biceps | `BARBELL_TOTAL` | `WEIGHTED_STRENGTH` | No | — | 8–12 |
| 49 | `cable_bicep_curl` | Cable Bicep Curl | Biceps | `MACHINE` | `WEIGHTED_STRENGTH` | No | — | 10–15 |
| 50 | `band_bicep_curl` | Resistance Band Bicep Curl | Biceps | `BAND` | `RESISTANCE_BAND` | No | — | 12–20 |
| 51 | `close_grip_push_up` | Close-Grip Push-Up | Triceps | `BODYWEIGHT` | `BODYWEIGHT_REPS` | No | — | 8–15 |
| 52 | `db_skullcrusher` | Dumbbell Skullcrusher | Triceps | `DUMBBELL_PER_HAND` | `INDEPENDENT_WEIGHTS` | No | — | 10–15 |
| 53 | `band_triceps_pushdown` | Resistance Band Triceps Pushdown | Triceps | `BAND` | `RESISTANCE_BAND` | No | — | 12–20 |
| 54 | `bench_triceps_dip` | Bench Triceps Dip | Triceps | `BODYWEIGHT` | `BODYWEIGHT_REPS` | No | — | 8–15 |
| 55 | `bodyweight_glute_bridge` | Bodyweight Glute Bridge | Glutes | `BODYWEIGHT` | `BODYWEIGHT_REPS` | No | — | 12–20 |
| 56 | `single_leg_glute_bridge` | Single-Leg Glute Bridge | Glutes | `BODYWEIGHT` | `UNILATERAL_REPS` | Yes (`L+R`) | — | 10–15 |
| 57 | `db_hip_thrust` | Dumbbell Hip Thrust | Glutes | `DUMBBELL_TOTAL` | `WEIGHTED_STRENGTH` | No | — | 10–15 |
| 58 | `cable_glute_kickback` | Cable Glute Kickback | Glutes | `MACHINE` | `UNILATERAL_REPS` | Yes (`L+R`) | — | 12–18 |
| 59 | `band_glute_kickback` | Band Glute Kickback | Glutes | `BAND` | `RESISTANCE_BAND` | Yes (`L+R`) | — | 15–20 |
| 60 | `band_lateral_walk` | Banded Lateral Monster Walk | Glutes | `BAND` | `RESISTANCE_BAND` | Yes (`ALT`) | — | 12–20 |
| 61 | `machine_hip_abduction` | Seated Machine Hip Abduction | Glutes | `MACHINE` | `WEIGHTED_STRENGTH` | No | — | 12–20 |
| 62 | `step_up_glute_bias` | Glute-Biased Step-Up | Glutes | `DUMBBELL_PER_HAND` | `UNILATERAL_REPS` | Yes (`L+R`) | — | 8–12 |
| 63 | `bodyweight_squat` | Bodyweight Squat | Quads | `BODYWEIGHT` | `BODYWEIGHT_REPS` | No | — | 12–20 |
| 64 | `goblet_squat` | Dumbbell Goblet Squat | Quads | `DUMBBELL_TOTAL` | `WEIGHTED_STRENGTH` | No | — | 8–15 |
| 65 | `barbell_back_squat` | Barbell Back Squat | Quads | `BARBELL_TOTAL` | `WEIGHTED_STRENGTH` | No | — | 5–10 |
| 66 | `barbell_front_squat` | Barbell Front Squat | Quads | `BARBELL_TOTAL` | `WEIGHTED_STRENGTH` | No | — | 5–10 |
| 67 | `bulgarian_split_squat` | Bulgarian Split Squat | Quads | `DUMBBELL_PER_HAND` | `UNILATERAL_REPS` | Yes (`L+R`) | — | 8–12 |
| 68 | `walking_lunge` | Dumbbell Walking Lunge | Quads | `DUMBBELL_PER_HAND` | `UNILATERAL_REPS` | Yes (`ALT`) | — | 8–12 |
| 69 | `reverse_lunge` | Dumbbell Reverse Lunge | Quads | `DUMBBELL_PER_HAND` | `UNILATERAL_REPS` | Yes (`L+R`) | — | 8–12 |
| 70 | `band_squat` | Resistance Band Squat | Quads | `BAND` | `RESISTANCE_BAND` | No | — | 12–20 |
| 71 | `db_romanian_deadlift` | Dumbbell Romanian Deadlift | Hamstrings | `DUMBBELL_PER_HAND` | `INDEPENDENT_WEIGHTS` | No | — | 8–12 |
| 72 | `single_leg_db_rdl` | Single-Leg Dumbbell RDL | Hamstrings | `DUMBBELL_PER_HAND` | `UNILATERAL_REPS` | Yes (`L+R`) | — | 8–12 |
| 73 | `lying_leg_curl` | Lying Leg Curl | Hamstrings | `MACHINE` | `WEIGHTED_STRENGTH` | No | — | 10–15 |
| 74 | `back_extension_45` | 45° Back Extension | Lower Back | `BODYWEIGHT` | `BODYWEIGHT_REPS` | No | — | 10–15 |
| 75 | `slider_hamstring_curl` | Floor Slider / Towel Hamstring Curl | Hamstrings | `BODYWEIGHT` | `BODYWEIGHT_REPS` | No | — | 8–15 |
| 76 | `single_leg_bw_calf_raise` | Single-Leg Bodyweight Calf Raise | Calves | `BODYWEIGHT` | `UNILATERAL_REPS` | Yes (`L+R`) | — | 12–20 |
| 77 | `db_standing_calf_raise` | Dumbbell Standing Calf Raise | Calves | `DUMBBELL_PER_HAND` | `INDEPENDENT_WEIGHTS` | No | — | 12–20 |
| 78 | `forearm_plank` | Forearm Plank | Core | `BODYWEIGHT` | `ISOMETRIC_HOLD` | No | 45s | N/A |
| 79 | `side_plank` | Side Plank | Obliques | `BODYWEIGHT` | `UNILATERAL_TIMED` | Yes (`L+R`) | 30s/side | N/A |
| 80 | `dead_bug` | Dead Bug (Core Stability) | Core | `BODYWEIGHT` | `DYNAMIC_MOBILITY` | Yes (`ALT`) | 45s | 8–12 |
| 81 | `bird_dog` | Bird-Dog | Core | `BODYWEIGHT` | `DYNAMIC_MOBILITY` | Yes (`ALT`) | 45s | 8–12 |
| 82 | `pallof_press` | Cable / Band Pallof Press | Obliques | `MACHINE` | `UNILATERAL_REPS` | Yes (`L+R`) | — | 10–15 |
| 83 | `hanging_knee_raise` | Hanging / Captain's Chair Knee Raise | Abs | `BODYWEIGHT` | `BODYWEIGHT_REPS` | No | — | 10–15 |
| 84 | `conventional_deadlift` | Conventional Barbell Deadlift | Posterior Chain | `BARBELL_TOTAL` | `WEIGHTED_STRENGTH` | No | — | 3–6 |
| 85 | `trap_bar_deadlift` | Trap Bar / Hex Bar Deadlift | Quads | `BARBELL_TOTAL` | `WEIGHTED_STRENGTH` | No | — | 5–8 |
| 86 | `kettlebell_db_swing` | Kettlebell / Dumbbell Swing | Glutes | `DUMBBELL_TOTAL` | `CONDITIONING` | No | 40s | 15–20 |
| 87 | `db_thruster` | Dumbbell Squat-to-Press Thruster | Full Body | `DUMBBELL_PER_HAND` | `INDEPENDENT_WEIGHTS` | No | — | 8–12 |
| 88 | `farmer_carry` | Dumbbell Farmer's Carry | Upper Traps | `DUMBBELL_PER_HAND` | `LOADED_CARRY` | No | 40s | N/A |
| 89 | `thoracic_open_book` | Thoracic Open-Book Rotation | Upper Back | `BODYWEIGHT` | `DYNAMIC_MOBILITY` | Yes (`L+R`) | 40s | Optional |
| 90 | `worlds_greatest_stretch` | World's Greatest Stretch | Hip Flexors | `BODYWEIGHT` | `DYNAMIC_MOBILITY` | Yes (`L+R`) | 45s | Optional |
| 91 | `cat_cow_mobility` | Cat-Cow Thoracic Mobility | Upper Back | `BODYWEIGHT` | `DYNAMIC_MOBILITY` | No | 45s | Optional |
| 92 | `hip_90_90_switches` | 90/90 Hip Capsule Switches | Hips | `BODYWEIGHT` | `DYNAMIC_MOBILITY` | Yes (`ALT`) | 45s | Optional |
| 93 | `incline_treadmill_walk` | Incline Treadmill Brisk Walk | Cardio | `BODYWEIGHT` | `CARDIO_DURATION_DISTANCE` | No | 15:00 | N/A |
| 94 | `jump_rope_conditioning` | Jump Rope Intervals | Cardio | `BODYWEIGHT` | `CONDITIONING` | No | 60s | N/A |
| 95 | `mountain_climber_controlled` | Controlled Mountain Climber | Core | `BODYWEIGHT` | `CONDITIONING` | No | 40s | N/A |
| 96 | `rowing_ergometer_intervals` | Rowing Ergometer Intervals | Cardio | `MACHINE` | `CARDIO_DURATION_DISTANCE` | No | 5:00 | N/A |

### C. Prep & Recovery Catalog Unique Movements (27 Movements; 12 Shared IDs Listed in Section B)

| # | ID | Name | Primary Muscle | Legacy Load Type | Tracking Type | Unilateral | Default Timer | Default Reps |
|---:|---|---|---|---|---|---|---|---|
| 97 | `warmup_gentle_march_flow` | Gentle Walk & Arm Swing Flow | Full Body | `BODYWEIGHT` | `DYNAMIC_MOBILITY` | No | 60s | Optional |
| 98 | `warmup_arm_circles` | Shoulder Arm Circles | Shoulders | `BODYWEIGHT` | `DYNAMIC_MOBILITY` | No | 35s | Optional |
| 99 | `warmup_shoulder_cars` | Controlled Shoulder CARs | Shoulders | `BODYWEIGHT` | `DYNAMIC_MOBILITY` | Yes (`L+R`) | 40s | Optional |
| 100 | `warmup_scapular_slides` | Standing Scapular Wall Slides | Upper Back | `BODYWEIGHT` | `DYNAMIC_MOBILITY` | No | 40s | Optional |
| 101 | `warmup_wrist_mobility` | Wrist & Forearm Mobility Prep | Forearms | `BODYWEIGHT` | `DYNAMIC_MOBILITY` | No | 35s | Optional |
| 102 | `warmup_ankle_mobility` | Knee-to-Wall Ankle Dorsiflexion | Calves | `BODYWEIGHT` | `DYNAMIC_MOBILITY` | Yes (`L+R`) | 35s | Optional |
| 103 | `warmup_hip_circles` | Standing Hip Circles | Hips | `BODYWEIGHT` | `DYNAMIC_MOBILITY` | No | 40s | Optional |
| 104 | `warmup_leg_swings_fb` | Forward / Back Leg Swings | Hamstrings | `BODYWEIGHT` | `DYNAMIC_MOBILITY` | Yes (`L+R`) | 30s | Optional |
| 105 | `warmup_leg_swings_lat` | Lateral Adductor Leg Swings | Adductors | `BODYWEIGHT` | `DYNAMIC_MOBILITY` | Yes (`L+R`) | 30s | Optional |
| 106 | `warmup_marching_knee_lifts` | Controlled Marching Knee Lifts | Hip Flexors | `BODYWEIGHT` | `DYNAMIC_MOBILITY` | No | 45s | Optional |
| 107 | `activation_scapular_pushup` | Scapular Push-Up Plus | Serratus / Chest | `BODYWEIGHT` | `BODYWEIGHT_REPS` | No | — | 10–15 |
| 108 | `activation_band_ext_rotation` | Band External Rotation | Rotator Cuff | `BAND` | `RESISTANCE_BAND` | Yes (`L+R`) | — | 10–15 |
| 109 | `stretch_doorway_chest` | Gentle Doorway Chest Stretch | Chest | `BODYWEIGHT` | `STATIC_STRETCH` | No | 25s | N/A |
| 110 | `stretch_cross_body_shoulder` | Cross-Body Posterior Shoulder Stretch | Shoulders | `BODYWEIGHT` | `STATIC_STRETCH` | Yes (`L+R`) | 25s | N/A |
| 111 | `stretch_overhead_triceps` | Gentle Overhead Triceps Stretch | Triceps | `BODYWEIGHT` | `STATIC_STRETCH` | Yes (`L+R`) | 25s | N/A |
| 112 | `stretch_gentle_lat` | Supported Side Lat Stretch | Lats | `BODYWEIGHT` | `STATIC_STRETCH` | Yes (`L+R`) | 25s | N/A |
| 113 | `stretch_upper_back` | Clasp-Hands Upper Back Stretch | Upper Back | `BODYWEIGHT` | `STATIC_STRETCH` | No | 25s | N/A |
| 114 | `stretch_biceps_wall` | Wall Biceps & Forearm Stretch | Biceps | `BODYWEIGHT` | `STATIC_STRETCH` | Yes (`L+R`) | 25s | N/A |
| 115 | `stretch_hip_flexor_kneel` | Half-Kneeling Hip Flexor Stretch | Hip Flexors | `BODYWEIGHT` | `STATIC_STRETCH` | Yes (`L+R`) | 30s | N/A |
| 116 | `stretch_standing_quad` | Supported Standing Quad Stretch | Quads | `BODYWEIGHT` | `STATIC_STRETCH` | Yes (`L+R`) | 25s | N/A |
| 117 | `stretch_supine_hamstring` | Supine Strap / Towel Hamstring Stretch | Hamstrings | `BODYWEIGHT` | `STATIC_STRETCH` | Yes (`L+R`) | 30s | N/A |
| 118 | `stretch_figure_four_glute` | Figure-Four Glute Stretch | Glutes | `BODYWEIGHT` | `STATIC_STRETCH` | Yes (`L+R`) | 30s | N/A |
| 119 | `stretch_standing_calf` | Wall Calf & Achilles Stretch | Calves | `BODYWEIGHT` | `STATIC_STRETCH` | Yes (`L+R`) | 25s | N/A |
| 120 | `stretch_gentle_adductor` | Seated Butterfly Adductor Stretch | Adductors | `BODYWEIGHT` | `STATIC_STRETCH` | No | 30s | N/A |
| 121 | `recovery_box_breathing` | Downregulation Box Breathing (4-4-6) | Recovery | `BODYWEIGHT` | `BREATHING_RECOVERY` | No | 120s | N/A |
| 122 | `recovery_foam_roll_upper_back` | Thoracic Foam Roller Extension | Upper Back | `BODYWEIGHT` | `DYNAMIC_MOBILITY` | No | 45s | N/A |
| 123 | `recovery_foam_roll_glutes_quads` | Slow Glute & Quad Foam Roll | Legs | `BODYWEIGHT` | `DYNAMIC_MOBILITY` | No | 45s | N/A |
