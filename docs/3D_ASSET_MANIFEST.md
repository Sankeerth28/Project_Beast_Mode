# PROJECT BEAST MODE — 96-Exercise 3D Asset Manifest (`5.8-stage-c`)

**Machine-Readable Source of Truth:** `app/src/main/assets/models/exercise_3d_manifest.json` (`108,952` bytes)  
**Kotlin Runtime Registry:** `app/src/main/java/com/example/ui/three_d/Exercise3DModels.kt` (`Exercise3DAssetManifest`)  
**Catalog Coverage:** **50 / 96** exercises animated (**6** `COMPLETED_PILOT` + **21** `COMPLETED_STAGE_B` + **23** `COMPLETED_STAGE_C`) | **46 / 96** honestly pending (**25** `PENDING_STAGE_D` + **21** `PENDING_STAGE_E`)  
**Total Bundled GLB Size:** `8,819,352` bytes (**8.41 MiB** raw; Stage C added `4,099,556` bytes / `3.91 MiB`) | **Total `drawable-nodpi` PNG Thumbnails:** `748,385` bytes (**730.8 KiB**; Stage C added `350,028` bytes / `341.8 KiB`)  
**Four Separate Verification Flags (All 50 Animated Models):**  
- `structurallyValidated`: **50 / 50** (`true`)  
- `visualPreviewReviewed`: **50 / 50** (`true`)  
- `deviceRenderedVerified`: **0 / 50** (`false` — pending physical hardware test)  
- `techniqueValidated`: **0 / 50** (`false` — pending coach / biomechanical review)

---

## 1. Completed Animated 3D Exercises (50 of 96 Catalog Exercises)

All 50 assets share the 21-joint skinned humanoid rig (`AscensionAthleteSkin`), support non-destructive runtime `Neutral` / `Masculine` / `Feminine` frame proportions, carry unique per-exercise animation clips (`sharedAnimationFrom = null`), and bundle `240×150` model-derived PNG thumbnails in `app/src/main/res/drawable-nodpi/`.

### A. Preserved Pilots & Stage B Models (Exercises #1–#27 — All 27 Original Library Exercises)
| # | Exercise ID | Display Name | Primary Muscle | Stage | Asset Path | Clip Name | Dur (s) | GLB Bytes | Tris | Nodes | Ch | Thumb Bytes | Camera |
|---:|---|---|---|---|---|---|---:|---:|---:|---:|---:|---:|---|
| 1 | `incline_db_press` | Incline Dumbbell Press | Upper Chest | `COMPLETED_PILOT` | `models/incline_dumbbell_press.glb` | `incline_press_cycle` | 3.2 | 181,964 | 4,572 | 26 | 20 | 16,834 | `THREE_QUARTER` |
| 2 | `flat_machine_chest_press` | Flat Machine Chest Press | Chest | `COMPLETED_STAGE_B` | `models/flat_machine_chest_press.glb` | `flat_machine_chest_press_cycle` | 3.0 | 186,112 | 4,712 | 26 | 17 | 14,107 | `THREE_QUARTER` |
| 3 | `seated_shoulder_press` | Seated Shoulder Press | Shoulders | `COMPLETED_STAGE_B` | `models/seated_shoulder_press.glb` | `seated_shoulder_press_cycle` | 3.0 | 194,716 | 5,020 | 26 | 15 | 15,919 | `THREE_QUARTER` |
| 4 | `cable_chest_fly` | Cable Chest Fly | Chest | `COMPLETED_STAGE_B` | `models/cable_chest_fly.glb` | `cable_chest_fly_cycle` | 3.0 | 172,668 | 4,380 | 26 | 17 | 15,468 | `FRONT` |
| 5 | `db_lateral_raise` | Dumbbell Lateral Raise | Lateral Delts | `COMPLETED_PILOT` | `models/db_lateral_raise.glb` | `lateral_raise_cycle` | 2.8 | 156,192 | 4,032 | 25 | 18 | 15,561 | `FRONT` |
| 6 | `triceps_rope_pushdown` | Triceps Rope Pushdown | Triceps | `COMPLETED_STAGE_B` | `models/triceps_rope_pushdown.glb` | `triceps_rope_pushdown_cycle` | 2.8 | 159,348 | 4,116 | 26 | 15 | 13,951 | `SIDE` |
| 7 | `overhead_triceps_ext` | Overhead Triceps Extension | Triceps | `COMPLETED_STAGE_B` | `models/overhead_triceps_ext.glb` | `overhead_triceps_ext_cycle` | 2.8 | 179,672 | 4,644 | 26 | 15 | 15,553 | `SIDE` |
| 8 | `lat_pulldown` | Lat Pulldown | Lats | `COMPLETED_PILOT` | `models/lat_pulldown.glb` | `lat_pulldown_cycle` | 3.0 | 188,292 | 4,832 | 25 | 17 | 14,030 | `THREE_QUARTER` |
| 9 | `chest_supported_row` | Chest-Supported Row | Upper Back | `COMPLETED_STAGE_B` | `models/chest_supported_row.glb` | `chest_supported_row_cycle` | 3.0 | 197,376 | 5,084 | 26 | 17 | 14,511 | `THREE_QUARTER` |
| 10 | `single_arm_cable_pulldown` | Single-Arm Cable Pulldown | Lats | `COMPLETED_STAGE_B` | `models/single_arm_cable_pulldown.glb` | `single_arm_cable_pulldown_cycle` | 3.0 | 202,092 | 5,168 | 26 | 15 | 14,833 | `THREE_QUARTER` |
| 11 | `reverse_pec_deck` | Reverse Pec Deck | Rear Delts | `COMPLETED_STAGE_B` | `models/reverse_pec_deck.glb` | `reverse_pec_deck_cycle` | 2.8 | 181,592 | 4,624 | 26 | 17 | 13,983 | `REAR` |
| 12 | `incline_db_curl` | Incline Dumbbell Curl | Biceps | `COMPLETED_PILOT` | `models/incline_db_curl.glb` | `incline_curl_cycle` | 3.0 | 161,668 | 4,076 | 26 | 18 | 15,696 | `THREE_QUARTER` |
| 13 | `hammer_curl` | Hammer Curl | Biceps | `COMPLETED_STAGE_B` | `models/hammer_curl.glb` | `hammer_curl_cycle` | 2.8 | 148,372 | 3,968 | 25 | 11 | 14,999 | `THREE_QUARTER` |
| 14 | `leg_press_hack_squat` | Leg Press / Hack Squat | Quads | `COMPLETED_STAGE_B` | `models/leg_press_hack_squat.glb` | `leg_press_hack_squat_cycle` | 3.2 | 173,768 | 4,500 | 25 | 16 | 16,879 | `SIDE` |
| 15 | `romanian_deadlift` | Romanian Deadlift | Hamstrings | `COMPLETED_PILOT` | `models/romanian_deadlift.glb` | `rdl_hinge_cycle` | 3.4 | 188,412 | 4,968 | 24 | 19 | 15,238 | `SIDE` |
| 16 | `leg_extension` | Leg Extension | Quads | `COMPLETED_STAGE_B` | `models/leg_extension.glb` | `leg_extension_cycle` | 2.8 | 150,256 | 3,884 | 25 | 14 | 14,287 | `SIDE` |
| 17 | `seated_leg_curl` | Seated Leg Curl | Hamstrings | `COMPLETED_STAGE_B` | `models/seated_leg_curl.glb` | `seated_leg_curl_cycle` | 2.8 | 166,804 | 4,312 | 25 | 14 | 13,755 | `SIDE` |
| 18 | `standing_calf_raise` | Standing Calf Raise | Calves | `COMPLETED_STAGE_B` | `models/standing_calf_raise.glb` | `standing_calf_raise_cycle` | 3.0 | 142,628 | 3,756 | 25 | 9 | 15,845 | `SIDE` |
| 19 | `cable_crunch` | Cable Crunch | Abs | `COMPLETED_STAGE_B` | `models/cable_crunch.glb` | `cable_crunch_cycle` | 2.8 | 181,340 | 4,632 | 27 | 15 | 14,912 | `SIDE` |
| 20 | `incline_machine_press` | Incline Machine Press | Upper Chest | `COMPLETED_STAGE_B` | `models/incline_machine_press.glb` | `incline_machine_press_cycle` | 3.0 | 184,504 | 4,712 | 26 | 15 | 15,345 | `THREE_QUARTER` |
| 21 | `seated_cable_row` | Seated Cable Row | Mid Back | `COMPLETED_STAGE_B` | `models/seated_cable_row.glb` | `seated_cable_row_cycle` | 3.0 | 198,492 | 5,084 | 25 | 16 | 13,698 | `SIDE` |
| 22 | `pec_deck_fly` | Pec Deck Fly | Chest | `COMPLETED_STAGE_B` | `models/pec_deck_fly.glb` | `pec_deck_fly_cycle` | 3.0 | 167,240 | 4,304 | 26 | 15 | 13,409 | `FRONT` |
| 23 | `cable_lateral_raise` | Cable Lateral Raise | Lateral Delts | `COMPLETED_STAGE_B` | `models/cable_lateral_raise.glb` | `cable_lateral_raise_cycle` | 2.8 | 162,360 | 4,164 | 25 | 15 | 14,866 | `FRONT` |
| 24 | `preacher_curl` | Preacher Curl | Biceps | `COMPLETED_STAGE_B` | `models/preacher_curl.glb` | `preacher_curl_cycle` | 3.0 | 169,920 | 4,448 | 25 | 14 | 13,513 | `THREE_QUARTER` |
| 25 | `hip_thrust` | Hip Thrust | Glutes | `COMPLETED_STAGE_B` | `models/hip_thrust.glb` | `hip_thrust_cycle` | 3.0 | 211,192 | 5,604 | 25 | 13 | 12,656 | `SIDE` |
| 26 | `seated_calf_raise` | Seated Calf Raise | Calves | `COMPLETED_STAGE_B` | `models/seated_calf_raise.glb` | `seated_calf_raise_cycle` | 3.0 | 146,608 | 3,732 | 25 | 16 | 15,042 | `SIDE` |
| 27 | `reverse_crunch` | Reverse Crunch | Abs | `COMPLETED_PILOT` | `models/reverse_crunch.glb` | `reverse_crunch_cycle` | 2.8 | 166,208 | 4,300 | 24 | 16 | 13,467 | `SIDE` |

### B. New Phase 5.8 Stage C Models (Exercises #28–#50 — 23 Upper-Body Bodyweight, Free-Weight, Cable & Band Exercises)
| # | Exercise ID | Display Name | Primary Muscle | Stage | Asset Path | Clip Name | Dur (s) | GLB Bytes | Tris | Nodes | Ch | Thumb Bytes | Camera |
|---:|---|---|---|---|---|---|---:|---:|---:|---:|---:|---:|---|
| 28 | `push_up` | Standard Push-Up | Chest | `COMPLETED_STAGE_C` | `models/push_up.glb` | `PushUp_Loop` | 2.6 | 170,740 | 4,364 | 24 | 20 | 13,661 | `SIDE` |
| 29 | `incline_push_up` | Incline Push-Up | Chest | `COMPLETED_STAGE_C` | `models/incline_push_up.glb` | `InclinePushUp_Loop` | 2.6 | 175,492 | 4,424 | 24 | 21 | 12,651 | `SIDE` |
| 30 | `flat_db_bench_press` | Flat Dumbbell Bench Press | Chest | `COMPLETED_STAGE_C` | `models/flat_db_bench_press.glb` | `FlatDbBenchPress_Loop` | 3.0 | 179,724 | 4,560 | 26 | 18 | 15,508 | `THREE_QUARTER` |
| 31 | `barbell_bench_press` | Barbell Bench Press | Chest | `COMPLETED_STAGE_C` | `models/barbell_bench_press.glb` | `BarbellBenchPress_Loop` | 3.1 | 199,864 | 5,156 | 25 | 17 | 17,304 | `THREE_QUARTER` |
| 32 | `band_chest_press` | Resistance Band Chest Press | Chest | `COMPLETED_STAGE_C` | `models/band_chest_press.glb` | `BandChestPress_Loop` | 2.8 | 182,332 | 4,524 | 28 | 24 | 14,971 | `THREE_QUARTER` |
| 33 | `chest_dips` | Parallel Bar Chest Dip | Chest | `COMPLETED_STAGE_C` | `models/chest_dips.glb` | `ChestDips_Loop` | 2.9 | 177,724 | 4,608 | 24 | 16 | 16,192 | `THREE_QUARTER` |
| 34 | `pull_up` | Pull-Up | Lats | `COMPLETED_STAGE_C` | `models/pull_up.glb` | `PullUp_Loop` | 3.0 | 176,424 | 4,596 | 24 | 16 | 15,114 | `THREE_QUARTER` |
| 35 | `assisted_pull_up` | Assisted Pull-Up | Lats | `COMPLETED_STAGE_C` | `models/assisted_pull_up.glb` | `AssistedPullUp_Loop` | 3.0 | 187,500 | 4,780 | 25 | 17 | 15,175 | `THREE_QUARTER` |
| 36 | `inverted_row` | Inverted Bodyweight Row | Upper Back | `COMPLETED_STAGE_C` | `models/inverted_row.glb` | `InvertedRow_Loop` | 2.8 | 174,464 | 4,560 | 24 | 16 | 16,021 | `SIDE` |
| 37 | `single_arm_db_row` | Single-Arm Dumbbell Row | Lats | `COMPLETED_STAGE_C` | `models/single_arm_db_row.glb` | `SingleArmDbRow_Loop` | 2.9 | 179,776 | 4,616 | 25 | 16 | 14,673 | `SIDE` |
| 38 | `barbell_bent_over_row` | Barbell Bent-Over Row | Upper Back | `COMPLETED_STAGE_C` | `models/barbell_bent_over_row.glb` | `BarbellBentOverRow_Loop` | 3.0 | 187,820 | 5,008 | 24 | 17 | 15,149 | `SIDE` |
| 39 | `band_seated_row` | Resistance Band Seated Row | Mid Back | `COMPLETED_STAGE_C` | `models/band_seated_row.glb` | `BandSeatedRow_Loop` | 2.8 | 186,288 | 4,616 | 29 | 23 | 15,083 | `SIDE` |
| 40 | `band_lat_pulldown` | Resistance Band Lat Pulldown | Lats | `COMPLETED_STAGE_C` | `models/band_lat_pulldown.glb` | `BandLatPulldown_Loop` | 2.9 | 190,044 | 4,752 | 29 | 21 | 16,102 | `THREE_QUARTER` |
| 41 | `straight_arm_cable_pulldown` | Straight-Arm Cable Pulldown | Lats | `COMPLETED_STAGE_C` | `models/straight_arm_cable_pulldown.glb` | `StraightArmPulldown_Loop` | 2.9 | 204,748 | 5,228 | 26 | 19 | 14,545 | `SIDE` |
| 42 | `standing_barbell_ohp` | Standing Barbell Overhead Press | Shoulders | `COMPLETED_STAGE_C` | `models/standing_barbell_ohp.glb` | `StandingBarbellOHP_Loop` | 3.0 | 181,580 | 4,840 | 24 | 16 | 14,917 | `THREE_QUARTER` |
| 43 | `arnold_db_press` | Arnold Dumbbell Press | Shoulders | `COMPLETED_STAGE_C` | `models/arnold_db_press.glb` | `ArnoldDbPress_Loop` | 3.0 | 180,272 | 4,572 | 26 | 18 | 16,684 | `FRONT` |
| 44 | `pike_push_up` | Pike Push-Up | Shoulders | `COMPLETED_STAGE_C` | `models/pike_push_up.glb` | `PikePushUp_Loop` | 2.7 | 170,716 | 4,364 | 24 | 20 | 15,062 | `SIDE` |
| 45 | `cable_face_pull` | Cable Face Pull | Rear Delts | `COMPLETED_STAGE_C` | `models/cable_face_pull.glb` | `CableFacePull_Loop` | 2.8 | 180,080 | 4,532 | 26 | 20 | 14,700 | `SIDE` |
| 46 | `band_pull_apart` | Resistance Band Pull-Apart | Rear Delts | `COMPLETED_STAGE_C` | `models/band_pull_apart.glb` | `BandPullApart_Loop` | 2.6 | 162,180 | 4,248 | 24 | 16 | 14,825 | `FRONT` |
| 47 | `bent_over_db_rear_delt_fly` | Bent-Over Dumbbell Rear Delt Fly | Rear Delts | `COMPLETED_STAGE_C` | `models/bent_over_db_rear_delt_fly.glb` | `BentOverRearDeltFly_Loop` | 2.8 | 167,328 | 4,352 | 25 | 16 | 15,829 | `THREE_QUARTER` |
| 48 | `ez_bar_bicep_curl` | EZ-Bar Bicep Curl | Biceps | `COMPLETED_STAGE_C` | `models/ez_bar_bicep_curl.glb` | `EzBarBicepCurl_Loop` | 2.8 | 162,208 | 4,352 | 24 | 14 | 15,431 | `THREE_QUARTER` |
| 49 | `cable_bicep_curl` | Cable Bicep Curl | Biceps | `COMPLETED_STAGE_C` | `models/cable_bicep_curl.glb` | `CableBicepCurl_Loop` | 2.8 | 164,208 | 4,196 | 26 | 17 | 14,654 | `SIDE` |
| 50 | `band_bicep_curl` | Resistance Band Bicep Curl | Biceps | `COMPLETED_STAGE_C` | `models/band_bicep_curl.glb` | `BandBicepCurl_Loop` | 2.8 | 158,044 | 3,952 | 28 | 23 | 15,777 | `THREE_QUARTER` |

---

## 2. Pending Universal Exercises (46 of 96 — Honest Instructional Guides)

All 46 exercises below resolve to `ViewerRenderState.MissingAsset`, display `"Instructional Guide (No 3D Model Yet)"` in the app, and carry `structurallyValidated = false`, `visualPreviewReviewed = false`, `deviceRenderedVerified = false`, `techniqueValidated = false` until their respective expansion stages are authorized and completed.

### Pending Stage D — Triceps, Glutes, Quads & Hamstrings (25 Exercises)
| # | Exercise ID | Display Name | Primary Muscle | Equipment | Status |
|---:|---|---|---|---|---|
| 51 | `close_grip_push_up` | Close-Grip (Diamond) Push-Up | Triceps | Bodyweight | `PENDING_STAGE_D` |
| 52 | `db_skullcrusher` | Dumbbell Lying Triceps Extension | Triceps | Dumbbells & Bench | `PENDING_STAGE_D` |
| 53 | `band_triceps_pushdown` | Resistance Band Triceps Pushdown | Triceps | Resistance Bands | `PENDING_STAGE_D` |
| 54 | `bench_triceps_dip` | Bench Triceps Dip | Triceps | Bodyweight & Bench | `PENDING_STAGE_D` |
| 55 | `bodyweight_glute_bridge` | Bodyweight Glute Bridge | Glutes | Bodyweight / Mat | `PENDING_STAGE_D` |
| 56 | `single_leg_glute_bridge` | Single-Leg Glute Bridge | Glutes | Bodyweight / Mat | `PENDING_STAGE_D` |
| 57 | `db_hip_thrust` | Dumbbell Hip Thrust | Glutes | Dumbbells & Bench | `PENDING_STAGE_D` |
| 58 | `cable_glute_kickback` | Cable Glute Kickback | Glutes | Cable Stack & Ankle Strap | `PENDING_STAGE_D` |
| 59 | `band_glute_kickback` | Resistance Band Glute Kickback | Glutes | Resistance Bands | `PENDING_STAGE_D` |
| 60 | `band_lateral_walk` | Resistance Band Lateral Monster Walk | Glutes | Resistance Bands | `PENDING_STAGE_D` |
| 61 | `machine_hip_abduction` | Seated Machine Hip Abduction | Glutes | Hip Abduction Machine | `PENDING_STAGE_D` |
| 62 | `step_up_glute_bias` | Glute-Biased Step-Up | Glutes | Dumbbells & Box/Bench | `PENDING_STAGE_D` |
| 63 | `bodyweight_squat` | Bodyweight Squat | Quads | Bodyweight | `PENDING_STAGE_D` |
| 64 | `goblet_squat` | Dumbbell Goblet Squat | Quads | Dumbbells | `PENDING_STAGE_D` |
| 65 | `barbell_back_squat` | Barbell Back Squat | Quads | Barbell & Squat Rack | `PENDING_STAGE_D` |
| 66 | `barbell_front_squat` | Barbell Front Squat | Quads | Barbell & Squat Rack | `PENDING_STAGE_D` |
| 67 | `bulgarian_split_squat` | Bulgarian Split Squat | Quads | Dumbbells & Bench | `PENDING_STAGE_D` |
| 68 | `walking_lunge` | Dumbbell Walking Lunge | Quads | Dumbbells | `PENDING_STAGE_D` |
| 69 | `reverse_lunge` | Reverse Lunge | Quads | Bodyweight / Dumbbells | `PENDING_STAGE_D` |
| 70 | `band_squat` | Resistance Band Squat | Quads | Resistance Bands | `PENDING_STAGE_D` |
| 71 | `db_romanian_deadlift` | Dumbbell Romanian Deadlift | Hamstrings | Dumbbells | `PENDING_STAGE_D` |
| 72 | `single_leg_db_rdl` | Single-Leg Dumbbell RDL | Hamstrings | Dumbbells | `PENDING_STAGE_D` |
| 73 | `lying_leg_curl` | Lying Leg Curl | Hamstrings | Lying Leg Curl Machine | `PENDING_STAGE_D` |
| 74 | `back_extension_45` | 45° Glute-Ham Back Extension | Hamstrings | 45° Hyperextension Bench | `PENDING_STAGE_D` |
| 75 | `slider_hamstring_curl` | Bodyweight Slider Hamstring Curl | Hamstrings | Bodyweight / Towel or Sliders | `PENDING_STAGE_D` |

### Pending Stage E — Calves, Core, Full-Body, Mobility & Conditioning (21 Exercises)
| # | Exercise ID | Display Name | Primary Muscle | Equipment | Status |
|---:|---|---|---|---|---|
| 76 | `single_leg_bw_calf_raise` | Single-Leg Bodyweight Calf Raise | Calves | Bodyweight & Step | `PENDING_STAGE_E` |
| 77 | `db_standing_calf_raise` | Dumbbell Standing Calf Raise | Calves | Dumbbells & Step | `PENDING_STAGE_E` |
| 78 | `forearm_plank` | Forearm Plank | Core | Bodyweight / Mat | `PENDING_STAGE_E` |
| 79 | `side_plank` | Side Plank | Core | Bodyweight / Mat | `PENDING_STAGE_E` |
| 80 | `dead_bug` | Dead Bug | Core | Bodyweight / Mat | `PENDING_STAGE_E` |
| 81 | `bird_dog` | Bird Dog | Core | Bodyweight / Mat | `PENDING_STAGE_E` |
| 82 | `pallof_press` | Anti-Rotation Pallof Press | Core | Cable / Resistance Bands | `PENDING_STAGE_E` |
| 83 | `hanging_knee_raise` | Hanging Knee Raise | Abs | Pull-Up Bar / Captain's Chair | `PENDING_STAGE_E` |
| 84 | `conventional_deadlift` | Conventional Barbell Deadlift | Full Body | Barbell | `PENDING_STAGE_E` |
| 85 | `trap_bar_deadlift` | Trap Bar (Hex) Deadlift | Full Body | Trap Bar / Barbell | `PENDING_STAGE_E` |
| 86 | `kettlebell_db_swing` | Kettlebell / Dumbbell Hinge Swing | Full Body | Dumbbells / Kettlebell | `PENDING_STAGE_E` |
| 87 | `db_thruster` | Dumbbell Squat-to-Press Thruster | Full Body | Dumbbells | `PENDING_STAGE_E` |
| 88 | `farmer_carry` | Dumbbell Farmer's Carry | Full Body | Dumbbells | `PENDING_STAGE_E` |
| 89 | `thoracic_open_book` | Thoracic Open-Book Rotation | Mobility | Bodyweight / Mat | `PENDING_STAGE_E` |
| 90 | `worlds_greatest_stretch` | World's Greatest Mobility Flow | Mobility | Bodyweight / Mat | `PENDING_STAGE_E` |
| 91 | `cat_cow_mobility` | Cat-Cow Spinal Mobility | Mobility | Bodyweight / Mat | `PENDING_STAGE_E` |
| 92 | `hip_90_90_switches` | Seated 90/90 Hip Mobility Switches | Mobility | Bodyweight / Mat | `PENDING_STAGE_E` |
| 93 | `incline_treadmill_walk` | Brisk Incline Treadmill Walk | Conditioning | Treadmill / Outdoor Walk | `PENDING_STAGE_E` |
| 94 | `jump_rope_conditioning` | Jump Rope Conditioning Intervals | Conditioning | Jump Rope / Bodyweight | `PENDING_STAGE_E` |
| 95 | `mountain_climber_controlled` | Controlled Mountain Climber | Conditioning | Bodyweight / Mat | `PENDING_STAGE_E` |
| 96 | `rowing_ergometer_intervals` | Rowing Ergometer Conditioning | Conditioning | Rowing Machine | `PENDING_STAGE_E` |
