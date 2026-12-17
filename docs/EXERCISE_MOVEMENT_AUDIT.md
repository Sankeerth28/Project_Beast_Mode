# Complete 123-Exercise 3D Movement & Anatomical Defect Audit (Phase 5.8H)

**Audited Baseline:** `123` GLBs in `app/src/main/assets/models/*.glb` (`21,812,096` bytes / `20.80 MiB`)  
**Sources Cross-Checked:** Direct glTF 2.0 binary inspection + `app/src/main/assets/models/exercise_3d_manifest.json` + `scripts/ascension_3d_pipeline/phase58g_123_kinematic_audit.json`

---

## 1. Executive Audit Summary (`123 / 123` Verified)

| Classification | Count | Definition |
|---|---|---|
| **Grade A (Anatomical Target)** | **0** | Requires sculpted CC0 `MakeHuman hm08` musculature, UVs/normal maps, `42`-joint IK grip/foot locking, and `y >= 0.00 m` grounding |
| **Grade B-Legacy** | **99** | Loop continuity `<= 1.0°`, foot vertical drift `<= 5 mm`, wrist lateral shift `< 2.0 cm`, plinth `minY >= -0.098 m`, **still uses procedural capsule mannequin with `0` UV/normal/image maps** |
| **Grade C (Moderate Kinematic Drift)** | **5** | Elevated FK lateral wrist drift (`2.00–2.27 cm`) plus procedural capsule mannequin |
| **Grade D (Severe Grounding / Loop / Drift Defect)** | **19** | Deep sub-floor geometry (`minY = -0.110 m` to `-0.458 m`, `16` exercises), foot vertical drift (`> 5 mm`, `2` exercises), or loop discontinuity (`8.756°`, `1` exercise) |

### Defect Frequency Breakdown Across All 123 GLBs
- `UNTEX_SOLID_PBR` / `NO_UV_NO_NORMAL_MAP` / `LOWPOLY_MANNEQUIN_BODY`: **123 / 123** (`3,732–6,156` tris, median `4,560` tris; `21` joints; `0` embedded images)
- `FLOOR_OFFSET_NEGATIVE_Y` (`-0.02 m` to `-0.098 m` plinth/capsule overhang): **107 / 123**
- `DEEP_SUBFLOOR_Y_PENETRATION` (`minY < -0.10 m`): **16 / 123** (`leg_extension` `-0.458 m`, `seated_leg_curl` `-0.458 m`, `kettlebell_db_swing` `-0.240 m`, `barbell_back_squat` `-0.205 m`, `conventional_deadlift` `-0.205 m`, `barbell_bench_press` `-0.205 m`, `barbell_front_squat` `-0.205 m`, `barbell_bent_over_row` `-0.205 m`, `standing_barbell_ohp` `-0.205 m`, `romanian_deadlift` `-0.205 m`, `hip_thrust` `-0.205 m`, `leg_press_hack_squat` `-0.205 m`, `trap_bar_deadlift` `-0.204 m`, `preacher_curl` `-0.125 m`, `ez_bar_bicep_curl` `-0.125 m`, `standing_calf_raise` `-0.110 m`)
- `FK_HAND_GRIP_DRIFT_GE2CM` (`>= 2.0 cm`): **7 / 123** (`band_pull_apart` `2.27 cm`, `barbell_bench_press` `2.23 cm`, `cable_face_pull` `2.21 cm`, `incline_db_press` `2.20 cm`, `flat_db_bench_press` `2.13 cm`, `romanian_deadlift` `2.02 cm`, `inverted_row` `2.00 cm`)
- `FOOT_VERTICAL_DRIFT` (`> 5 mm`): **2 / 123** (`thoracic_open_book` `6.16 mm`, `side_plank` `6.10 mm`)
- `LOOP_CONTINUITY_JUMP` (`> 1.0°`): **1 / 123** (`warmup_leg_swings_lat` `8.756°`)

---

## 2. Spotlight Deep Dive: 8 Vertical-Slice Representative Exercises

| Exercise ID | Current GLB | Tris | `minY` | Max Rot / Trans | Loop Err | Wrist Shift | Foot Drift | Grade | Specific Biomechanical Defects Observed |
|---|---|---|---|---|---|---|---|---|---|
| `barbell_back_squat` | `models/barbell_back_squat.glb` | `6,012` | **`-0.205m`** | `101.77° / 0.483m` | `0.039°` | `1.72cm` | `0.0m` | **D** | Rack base/plates sink `-20.5cm` below `y=0`; lacks clavicle scapular shelf & thoracic bracing curvature; `0` UVs/textures. |
| `conventional_deadlift` | `models/conventional_deadlift.glb` | `5,752` | **`-0.205m`** | `111.41° / 0.530m` | `0.033°` | `1.72cm` | `0.0m` | **D** | Plates/bar geometry extends `-20.5cm` below ground plane; FK bar tracking shows `1.72cm` lateral hand drift; hinge lacks spinal erector contour & lat wedge tension. |
| `incline_db_press` | `models/incline_dumbbell_press.glb` | `4,572` | `-0.072m` | `128.92° / 0.000m` | `0.026°` | **`2.20cm`** | `0.0m` | **C** | **Severe FK wrist lateral drift (`2.20cm`)** + `maxTransM = 0.0` (dumbbells rigidly welded/static or un-decomposed); upper pectoral/anterior deltoid capsule lacks clavicular origin separation. |
| `lat_pulldown` | `models/lat_pulldown.glb` | `4,832` | `-0.083m` | `92.28° / 0.546m` | `0.039°` | `1.71cm` | `0.0m` | **B-Legacy** | Thigh pad & bench base sit at `-8.3cm`; lacks scapular upward/downward rotation (`clavicle_l/r` missing in 21-joint rig) & elbow-flare plane precision. |
| `push_up` | `models/push_up.glb` | `4,364` | `-0.030m` | `72.12° / 0.212m` | `0.036°` | `1.90cm` | `0.0m` | **B-Legacy** | Floor mat pedestal at `-3.0cm`; `1.90cm` wrist drift during descent despite floor plant; hands lack flat palm/finger contact rig (`toe_l/r` pivot missing). |
| `bulgarian_split_squat` | `models/bulgarian_split_squat.glb` | `5,104` | `-0.068m` | `82.92° / 0.388m` | `0.036°` | `1.72cm` | `0.0m` | **B-Legacy** | Bench frame extends `-6.8cm`; rear ankle/instep lacks articulated `toe_l/r` bench-crest wrap; front quad teardrop / glute medius activation not contoured. |
| `forearm_plank` | `models/forearm_plank.glb` | `4,844` | `-0.030m` | `1.00° / 0.004m` | `0.029°` | `1.72cm` | `0.0m` | **B-Legacy** | Only `1.0°` micro-motion; procedural mat `-3.0cm`; cannot visualize transverse abdominis / serratus / lumbar bracing line cleanly on untextured capsule torso. |
| `rowing_ergometer_intervals` | `models/rowing_ergometer_intervals.glb` | `6,156` | `-0.050m` | `115.81° / 0.826m` | `0.041°` | `1.72cm` | `0.0m` | **B-Legacy** | Strong drive-recovery stroke (`0.826m` seat/handle travel), but ergometer rail sits at `-5.0cm` and handle strap/cable line lacks articulated ankle strap & hip-catch angle precision. |

---

## 3. Complete 123-Exercise Quantitative Defect Matrix

| # | Exercise ID | Display Name | Pipeline Stage | Tris | `minY` | Loop Err | Wrist Drift | Grade | Primary Defects |
|---:|---|---|---|---:|---:|---:|---:|---|---|
| 1 | `incline_db_press` | Incline Dumbbell Press | COMPLETED_PILOT | 4572 | -0.072m | 0.026° | 2.20cm | **C** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.072m); FK wrist drift (2.20cm) |
| 2 | `flat_machine_chest_press` | Flat Machine Chest Press | COMPLETED_STAGE_B | 4712 | -0.030m | 0.043° | 1.56cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 3 | `seated_shoulder_press` | Seated Shoulder Press | COMPLETED_STAGE_B | 5020 | -0.068m | 0.027° | 1.15cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.068m) |
| 4 | `cable_chest_fly` | Cable Chest Fly | COMPLETED_STAGE_B | 4380 | -0.030m | 0.000° | 1.26cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 5 | `db_lateral_raise` | Dumbbell Lateral Raise | COMPLETED_PILOT | 4032 | -0.060m | 0.036° | 1.79cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.060m) |
| 6 | `triceps_rope_pushdown` | Triceps Rope Pushdown | COMPLETED_STAGE_B | 4116 | -0.074m | 0.038° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.074m) |
| 7 | `overhead_triceps_ext` | Overhead Triceps Extension | COMPLETED_STAGE_B | 4644 | -0.074m | 0.037° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.074m) |
| 8 | `lat_pulldown` | Lat Pulldown | COMPLETED_PILOT | 4832 | -0.083m | 0.039° | 1.71cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.083m) |
| 9 | `chest_supported_row` | Chest-Supported Row | COMPLETED_STAGE_B | 5084 | -0.075m | 0.037° | 1.84cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.075m) |
| 10 | `single_arm_cable_pulldown` | Single-Arm Cable Pulldown | COMPLETED_STAGE_B | 5168 | -0.030m | 0.036° | 1.70cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 11 | `reverse_pec_deck` | Reverse Pec Deck | COMPLETED_STAGE_B | 4624 | -0.100m | 0.036° | 1.76cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.100m) |
| 12 | `incline_db_curl` | Incline Dumbbell Curl | COMPLETED_PILOT | 4076 | -0.064m | 0.037° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.064m) |
| 13 | `hammer_curl` | Hammer Curl | COMPLETED_STAGE_B | 3968 | -0.066m | 0.031° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.066m) |
| 14 | `leg_press_hack_squat` | Leg Press / Hack Squat | COMPLETED_STAGE_B | 4500 | -0.205m | 0.037° | 1.72cm | **D** | Low-poly capsule mannequin; no UV/PBR maps; Deep sub-floor Y (-0.205m) |
| 15 | `romanian_deadlift` | Romanian Deadlift | COMPLETED_PILOT | 4968 | -0.205m | 0.036° | 2.02cm | **D** | Low-poly capsule mannequin; no UV/PBR maps; Deep sub-floor Y (-0.205m); FK wrist drift (2.02cm) |
| 16 | `leg_extension` | Leg Extension | COMPLETED_STAGE_B | 3884 | -0.458m | 0.036° | 1.72cm | **D** | Low-poly capsule mannequin; no UV/PBR maps; Deep sub-floor Y (-0.458m) |
| 17 | `seated_leg_curl` | Seated Leg Curl | COMPLETED_STAGE_B | 4312 | -0.458m | 0.036° | 1.72cm | **D** | Low-poly capsule mannequin; no UV/PBR maps; Deep sub-floor Y (-0.458m) |
| 18 | `standing_calf_raise` | Standing Calf Raise | COMPLETED_STAGE_B | 3756 | -0.110m | 0.035° | 1.72cm | **D** | Low-poly capsule mannequin; no UV/PBR maps; Deep sub-floor Y (-0.110m) |
| 19 | `cable_crunch` | Cable Crunch | COMPLETED_STAGE_B | 4632 | -0.074m | 0.038° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.074m) |
| 20 | `incline_machine_press` | Incline Machine Press | COMPLETED_STAGE_B | 4712 | -0.030m | 0.035° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 21 | `seated_cable_row` | Seated Cable Row | COMPLETED_STAGE_B | 5084 | -0.070m | 0.039° | 1.97cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.070m) |
| 22 | `pec_deck_fly` | Pec Deck Fly | COMPLETED_STAGE_B | 4304 | -0.100m | 0.043° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.100m) |
| 23 | `cable_lateral_raise` | Cable Lateral Raise | COMPLETED_STAGE_B | 4164 | -0.030m | 0.037° | 1.71cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 24 | `preacher_curl` | Preacher Curl | COMPLETED_STAGE_B | 4448 | -0.125m | 0.036° | 1.72cm | **D** | Low-poly capsule mannequin; no UV/PBR maps; Deep sub-floor Y (-0.125m) |
| 25 | `hip_thrust` | Hip Thrust | COMPLETED_STAGE_B | 5604 | -0.205m | 0.033° | 1.72cm | **D** | Low-poly capsule mannequin; no UV/PBR maps; Deep sub-floor Y (-0.205m) |
| 26 | `seated_calf_raise` | Seated Calf Raise | COMPLETED_STAGE_B | 3732 | -0.055m | 0.036° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.055m) |
| 27 | `reverse_crunch` | Reverse Crunch | COMPLETED_PILOT | 4300 | -0.030m | 0.030° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 28 | `push_up` | Standard Push-Up | COMPLETED_STAGE_C | 4364 | -0.030m | 0.036° | 1.90cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 29 | `incline_push_up` | Incline Push-Up | COMPLETED_STAGE_C | 4424 | -0.030m | 0.037° | 1.86cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 30 | `flat_db_bench_press` | Flat Dumbbell Bench Press | COMPLETED_STAGE_C | 4560 | -0.070m | 0.024° | 2.13cm | **C** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.070m); FK wrist drift (2.13cm) |
| 31 | `barbell_bench_press` | Barbell Bench Press | COMPLETED_STAGE_C | 5156 | -0.205m | 0.043° | 2.23cm | **D** | Low-poly capsule mannequin; no UV/PBR maps; Deep sub-floor Y (-0.205m); FK wrist drift (2.23cm) |
| 32 | `band_chest_press` | Resistance Band Chest Press | COMPLETED_STAGE_C | 4524 | -0.030m | 0.036° | 1.36cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 33 | `chest_dips` | Parallel Bar Chest Dip | COMPLETED_STAGE_C | 4608 | -0.030m | 0.037° | 1.81cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 34 | `pull_up` | Pull-Up | COMPLETED_STAGE_C | 4596 | -0.030m | 0.028° | 1.85cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 35 | `assisted_pull_up` | Assisted Pull-Up | COMPLETED_STAGE_C | 4780 | -0.098m | 0.017° | 1.87cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.098m) |
| 36 | `inverted_row` | Inverted Bodyweight Row | COMPLETED_STAGE_C | 4560 | -0.030m | 0.036° | 2.00cm | **C** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m); FK wrist drift (2.00cm) |
| 37 | `single_arm_db_row` | Single-Arm Dumbbell Row | COMPLETED_STAGE_C | 4616 | -0.072m | 0.040° | 1.69cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.072m) |
| 38 | `barbell_bent_over_row` | Barbell Bent-Over Row | COMPLETED_STAGE_C | 5008 | -0.205m | 0.037° | 1.95cm | **D** | Low-poly capsule mannequin; no UV/PBR maps; Deep sub-floor Y (-0.205m) |
| 39 | `band_seated_row` | Resistance Band Seated Row | COMPLETED_STAGE_C | 4616 | -0.030m | 0.030° | 1.95cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 40 | `band_lat_pulldown` | Resistance Band Lat Pulldown | COMPLETED_STAGE_C | 4752 | -0.030m | 0.040° | 1.67cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 41 | `straight_arm_cable_pulldown` | Straight-Arm Cable Pulldown | COMPLETED_STAGE_C | 5228 | -0.030m | 0.036° | 1.44cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 42 | `standing_barbell_ohp` | Standing Barbell Overhead Press | COMPLETED_STAGE_C | 4840 | -0.205m | 0.022° | 0.99cm | **D** | Low-poly capsule mannequin; no UV/PBR maps; Deep sub-floor Y (-0.205m) |
| 43 | `arnold_db_press` | Arnold Dumbbell Press | COMPLETED_STAGE_C | 4572 | -0.066m | 0.041° | 1.10cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.066m) |
| 44 | `pike_push_up` | Pike Push-Up | COMPLETED_STAGE_C | 4364 | -0.030m | 0.037° | 1.97cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 45 | `cable_face_pull` | Cable Face Pull | COMPLETED_STAGE_C | 4532 | -0.074m | 0.036° | 2.21cm | **C** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.074m); FK wrist drift (2.21cm) |
| 46 | `band_pull_apart` | Resistance Band Pull-Apart | COMPLETED_STAGE_C | 4248 | -0.030m | 0.039° | 2.27cm | **C** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m); FK wrist drift (2.27cm) |
| 47 | `bent_over_db_rear_delt_fly` | Bent-Over Dumbbell Rear Delt Fly | COMPLETED_STAGE_C | 4352 | -0.058m | 0.036° | 1.87cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.058m) |
| 48 | `ez_bar_bicep_curl` | EZ-Bar Bicep Curl | COMPLETED_STAGE_C | 4352 | -0.125m | 0.039° | 1.72cm | **D** | Low-poly capsule mannequin; no UV/PBR maps; Deep sub-floor Y (-0.125m) |
| 49 | `cable_bicep_curl` | Cable Bicep Curl | COMPLETED_STAGE_C | 4196 | -0.030m | 0.028° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 50 | `band_bicep_curl` | Resistance Band Bicep Curl | COMPLETED_STAGE_C | 3952 | -0.030m | 0.030° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 51 | `close_grip_push_up` | Close-Grip (Diamond) Push-Up | COMPLETED_STAGE_D | 5228 | -0.030m | 0.035° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 52 | `db_skullcrusher` | Dumbbell Lying Triceps Extension | COMPLETED_STAGE_D | 4064 | -0.068m | 0.036° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.068m) |
| 53 | `band_triceps_pushdown` | Resistance Band Triceps Pushdown | COMPLETED_STAGE_D | 3940 | -0.030m | 0.037° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 54 | `bench_triceps_dip` | Bench Triceps Dip | COMPLETED_STAGE_D | 4424 | -0.030m | 0.036° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 55 | `bodyweight_glute_bridge` | Bodyweight Glute Bridge | COMPLETED_STAGE_D | 4908 | -0.030m | 0.029° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 56 | `single_leg_glute_bridge` | Single-Leg Glute Bridge | COMPLETED_STAGE_D | 4908 | -0.030m | 0.029° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 57 | `db_hip_thrust` | Dumbbell Hip Thrust | COMPLETED_STAGE_D | 5516 | -0.088m | 0.036° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.088m) |
| 58 | `cable_glute_kickback` | Cable Glute Kickback | COMPLETED_STAGE_D | 5212 | -0.040m | 0.036° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.040m) |
| 59 | `band_glute_kickback` | Resistance Band Glute Kickback | COMPLETED_STAGE_D | 4980 | -0.030m | 0.031° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 60 | `band_lateral_walk` | Resistance Band Lateral Monster Walk | COMPLETED_STAGE_D | 4904 | -0.030m | 0.044° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 61 | `machine_hip_abduction` | Seated Machine Hip Abduction | COMPLETED_STAGE_D | 4400 | -0.042m | 0.012° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.042m) |
| 62 | `step_up_glute_bias` | Glute-Biased Step-Up | COMPLETED_STAGE_D | 4628 | -0.068m | 0.038° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.068m) |
| 63 | `bodyweight_squat` | Bodyweight Squat | COMPLETED_STAGE_D | 4872 | -0.030m | 0.028° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 64 | `goblet_squat` | Dumbbell Goblet Squat | COMPLETED_STAGE_D | 5392 | -0.082m | 0.030° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.082m) |
| 65 | `barbell_back_squat` | Barbell Back Squat | COMPLETED_STAGE_D | 6012 | -0.205m | 0.039° | 1.72cm | **D** | Low-poly capsule mannequin; no UV/PBR maps; Deep sub-floor Y (-0.205m) |
| 66 | `barbell_front_squat` | Barbell Front Squat | COMPLETED_STAGE_D | 6060 | -0.205m | 0.035° | 1.72cm | **D** | Low-poly capsule mannequin; no UV/PBR maps; Deep sub-floor Y (-0.205m) |
| 67 | `bulgarian_split_squat` | Bulgarian Split Squat | COMPLETED_STAGE_D | 5104 | -0.068m | 0.036° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.068m) |
| 68 | `walking_lunge` | Dumbbell Walking Lunge | COMPLETED_STAGE_D | 4928 | -0.068m | 0.038° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.068m) |
| 69 | `reverse_lunge` | Reverse Lunge | COMPLETED_STAGE_D | 4592 | -0.068m | 0.030° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.068m) |
| 70 | `band_squat` | Resistance Band Squat | COMPLETED_STAGE_D | 4904 | -0.030m | 0.037° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 71 | `db_romanian_deadlift` | Dumbbell Romanian Deadlift | COMPLETED_STAGE_D | 5392 | -0.068m | 0.035° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.068m) |
| 72 | `single_leg_db_rdl` | Single-Leg Dumbbell RDL | COMPLETED_STAGE_D | 5344 | -0.068m | 0.037° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.068m) |
| 73 | `lying_leg_curl` | Lying Leg Curl | COMPLETED_STAGE_D | 4248 | -0.030m | 0.036° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 74 | `back_extension_45` | 45° Glute-Ham Back Extension | COMPLETED_STAGE_D | 4476 | -0.030m | 0.039° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 75 | `slider_hamstring_curl` | Bodyweight Slider Hamstring Curl | COMPLETED_STAGE_D | 5020 | -0.030m | 0.036° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 76 | `single_leg_bw_calf_raise` | Single-Leg Bodyweight Calf Raise | COMPLETED_STAGE_E | 4008 | -0.030m | 0.030° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 77 | `db_standing_calf_raise` | Dumbbell Standing Calf Raise | COMPLETED_STAGE_E | 3956 | -0.068m | 0.030° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.068m) |
| 78 | `forearm_plank` | Forearm Plank | COMPLETED_STAGE_E | 4844 | -0.030m | 0.029° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 79 | `side_plank` | Side Plank | COMPLETED_STAGE_E | 4380 | -0.030m | 0.039° | 0.35cm | **D** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m); Foot Y drift (6.1mm) |
| 80 | `dead_bug` | Dead Bug | COMPLETED_STAGE_E | 4300 | -0.030m | 0.037° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 81 | `bird_dog` | Bird Dog | COMPLETED_STAGE_E | 5180 | -0.030m | 0.038° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 82 | `pallof_press` | Anti-Rotation Pallof Press | COMPLETED_STAGE_E | 5444 | -0.030m | 0.036° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 83 | `hanging_knee_raise` | Hanging Knee Raise | COMPLETED_STAGE_E | 4812 | -0.030m | 0.025° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 84 | `conventional_deadlift` | Conventional Barbell Deadlift | COMPLETED_STAGE_E | 5752 | -0.205m | 0.033° | 1.72cm | **D** | Low-poly capsule mannequin; no UV/PBR maps; Deep sub-floor Y (-0.205m) |
| 85 | `trap_bar_deadlift` | Trap Bar (Hex) Deadlift | COMPLETED_STAGE_E | 5688 | -0.204m | 0.040° | 1.72cm | **D** | Low-poly capsule mannequin; no UV/PBR maps; Deep sub-floor Y (-0.204m) |
| 86 | `kettlebell_db_swing` | Kettlebell / Dumbbell Hinge Swing | COMPLETED_STAGE_E | 5552 | -0.240m | 0.034° | 1.72cm | **D** | Low-poly capsule mannequin; no UV/PBR maps; Deep sub-floor Y (-0.240m) |
| 87 | `db_thruster` | Dumbbell Squat-to-Press Thruster | COMPLETED_STAGE_E | 5776 | -0.068m | 0.035° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.068m) |
| 88 | `farmer_carry` | Dumbbell Farmer's Carry | COMPLETED_STAGE_E | 5232 | -0.068m | 0.030° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.068m) |
| 89 | `thoracic_open_book` | Thoracic Open-Book Rotation | COMPLETED_STAGE_E | 4364 | -0.030m | 0.036° | 1.61cm | **D** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m); Foot Y drift (6.2mm) |
| 90 | `worlds_greatest_stretch` | World's Greatest Mobility Flow | COMPLETED_STAGE_E | 4716 | -0.030m | 0.034° | 0.81cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 91 | `cat_cow_mobility` | Cat-Cow Spinal Mobility | COMPLETED_STAGE_E | 4732 | -0.030m | 0.027° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 92 | `hip_90_90_switches` | Seated 90/90 Hip Mobility Switches | COMPLETED_STAGE_E | 3884 | -0.030m | 0.033° | 1.63cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 93 | `incline_treadmill_walk` | Brisk Incline Treadmill Walk | COMPLETED_STAGE_E | 4516 | -0.030m | 0.037° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 94 | `jump_rope_conditioning` | Jump Rope Conditioning Intervals | COMPLETED_STAGE_E | 4344 | -0.030m | 0.033° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 95 | `mountain_climber_controlled` | Controlled Mountain Climber | COMPLETED_STAGE_E | 4684 | -0.030m | 0.029° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 96 | `rowing_ergometer_intervals` | Rowing Ergometer Conditioning | COMPLETED_STAGE_E | 6156 | -0.050m | 0.041° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.050m) |
| 97 | `warmup_gentle_march_flow` | Gentle Whole-Body March & Arm Reach | COMPLETED_STAGE_F_PREP_RECOVERY | 4280 | -0.030m | 0.031° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 98 | `warmup_arm_circles` | Controlled Arm Circles | COMPLETED_STAGE_F_PREP_RECOVERY | 4328 | -0.030m | 0.020° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 99 | `warmup_shoulder_cars` | Controlled Shoulder Mobility Circles (CARs) | COMPLETED_STAGE_F_PREP_RECOVERY | 4264 | -0.030m | 0.029° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 100 | `warmup_scapular_slides` | Wall / Standing Scapular Slides | COMPLETED_STAGE_F_PREP_RECOVERY | 4324 | -0.030m | 0.045° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 101 | `warmup_wrist_mobility` | Gentle Wrist Circles & Flexor Prep | COMPLETED_STAGE_F_PREP_RECOVERY | 3832 | -0.030m | 0.034° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 102 | `warmup_ankle_mobility` | Half-Kneeling Ankle Mobility Rocks | COMPLETED_STAGE_F_PREP_RECOVERY | 3932 | -0.030m | 0.032° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 103 | `warmup_hip_circles` | Standing Hip Mobility Circles | COMPLETED_STAGE_F_PREP_RECOVERY | 4184 | -0.030m | 0.036° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 104 | `warmup_leg_swings_fb` | Controlled Front-to-Back Leg Swings | COMPLETED_STAGE_F_PREP_RECOVERY | 4332 | -0.030m | 0.019° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 105 | `warmup_leg_swings_lat` | Controlled Lateral Leg Swings | COMPLETED_STAGE_F_PREP_RECOVERY | 4356 | -0.030m | 8.756° | 1.72cm | **D** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m); Loop jump (8.76°) |
| 106 | `warmup_marching_knee_lifts` | Marching High-Knee Lifts | COMPLETED_STAGE_F_PREP_RECOVERY | 4712 | -0.030m | 0.023° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 107 | `activation_scapular_pushup` | Scapular Push-Ups (Serratus Activation) | COMPLETED_STAGE_F_PREP_RECOVERY | 5228 | -0.030m | 0.037° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 108 | `activation_band_ext_rotation` | Light Band Shoulder External Rotation | COMPLETED_STAGE_F_PREP_RECOVERY | 4284 | -0.030m | 0.034° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 109 | `stretch_doorway_chest` | Doorway / Wall Chest Stretch | COMPLETED_STAGE_F_PREP_RECOVERY | 3980 | -0.030m | 0.037° | 1.57cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 110 | `stretch_cross_body_shoulder` | Cross-Body Posterior Shoulder Stretch | COMPLETED_STAGE_F_PREP_RECOVERY | 4328 | -0.030m | 0.043° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 111 | `stretch_overhead_triceps` | Overhead Triceps Stretch | COMPLETED_STAGE_F_PREP_RECOVERY | 4000 | -0.030m | 0.034° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 112 | `stretch_gentle_lat` | Gentle Standing / Kneeling Lat Stretch | COMPLETED_STAGE_F_PREP_RECOVERY | 3952 | -0.030m | 0.037° | 1.69cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 113 | `stretch_upper_back` | Upper-Back Protraction Reach Stretch | COMPLETED_STAGE_F_PREP_RECOVERY | 3880 | -0.030m | 0.024° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 114 | `stretch_biceps_wall` | Wall / Extended-Arm Biceps Stretch | COMPLETED_STAGE_F_PREP_RECOVERY | 4316 | -0.030m | 0.037° | 1.43cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 115 | `stretch_hip_flexor_kneel` | Half-Kneeling Hip Flexor Stretch | COMPLETED_STAGE_F_PREP_RECOVERY | 4332 | -0.030m | 0.042° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 116 | `stretch_standing_quad` | Supported Standing Quadriceps Stretch | COMPLETED_STAGE_F_PREP_RECOVERY | 3908 | -0.030m | 0.039° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 117 | `stretch_supine_hamstring` | Gentle Supine / Seated Hamstring Stretch | COMPLETED_STAGE_F_PREP_RECOVERY | 4380 | -0.030m | 0.028° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 118 | `stretch_figure_four_glute` | Supine / Seated Figure-Four Glute Stretch | COMPLETED_STAGE_F_PREP_RECOVERY | 4044 | -0.030m | 0.044° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 119 | `stretch_standing_calf` | Wall Standing Calf Stretch | COMPLETED_STAGE_F_PREP_RECOVERY | 3956 | -0.030m | 0.037° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 120 | `stretch_gentle_adductor` | Gentle Seated Butterfly Adductor Stretch | COMPLETED_STAGE_F_PREP_RECOVERY | 3884 | -0.030m | 0.036° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 121 | `recovery_box_breathing` | Relaxed Breathing Down-Regulation (4-4-4-4) | COMPLETED_STAGE_F_PREP_RECOVERY | 4396 | -0.030m | 0.040° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.030m) |
| 122 | `recovery_foam_roll_upper_back` | Optional Gentle Foam Roll — Upper Back | COMPLETED_STAGE_F_PREP_RECOVERY | 4668 | -0.078m | 0.029° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.078m) |
| 123 | `recovery_foam_roll_glutes_quads` | Optional Gentle Foam Roll — Glutes & Quads | COMPLETED_STAGE_F_PREP_RECOVERY | 5156 | -0.078m | 0.029° | 1.72cm | **B-Legacy** | Low-poly capsule mannequin; no UV/PBR maps; Floor offset (-0.078m) |
