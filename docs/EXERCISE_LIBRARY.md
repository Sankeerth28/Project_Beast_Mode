# PROJECT BEAST MODE — Universal Exercise Library (96 Exercises)

**Last Updated:** Phase 5.8 Stage C (`v2.1.4-beta`, 2026-12-08)  
**Source of Truth:** `app/src/main/java/com/example/data/db/BeastSeedData.kt` (27 original IDs) + `app/src/main/java/com/example/data/db/UniversalExerciseCatalog.kt` (69 Phase 5.6 universal exercises) + `app/src/main/assets/models/exercise_3d_manifest.json`  
**Schema Impact:** Zero Room schema migration (`exercises` table populated via `insertExercisesIgnore` so both fresh installs and existing v4/v5 upgrades seamlessly reach 96 unique exercises with zero duplicates and zero broken workout/PR history).

---

## Visualization Honesty Summary

| Visualization Mode | Count | Exercise IDs / Notes |
|---|---:|---|
| **3D Animated Pilot** (Preserved Phase 4 Filament GLB) | **6** | `incline_db_press`, `lat_pulldown`, `db_lateral_raise`, `incline_db_curl`, `romanian_deadlift`, `reverse_crunch` (preserved byte-for-byte) |
| **3D Animated Model (Stage B)** (Phase 5.8 Stage B Filament GLB) | **21** | All 21 remaining exercises from the original 27-exercise catalog (`#2–4, #6–7, #9–11, #13–14, #16–26`). `structurallyValidated = true`, `visualPreviewReviewed = true`, `deviceRenderedVerified = false`, `techniqueValidated = false`. |
| **3D Animated Model (Stage C)** (Phase 5.8 Stage C Filament GLB) | **23** | All 23 upper-body bodyweight, free-weight, cable, and elastic resistance-band additions (`#28–50`), including 8 dynamic band/cable stretch scale animations. `structurallyValidated = true`, `visualPreviewReviewed = true`, `deviceRenderedVerified = false`, `techniqueValidated = false`. |
| **Instructional Guide (No 3D Model Yet)** | **46** | Remaining Phase 5.6 universal exercises (`#51–96`), tracked in `exercise_3d_manifest.json` as `PENDING_STAGE_D` (`25`) and `PENDING_STAGE_E` (`21`). Explicitly labeled in `TrainExerciseDetailSheet` with structured cues, mistakes, safety notes, and alternatives (zero broken 3D frames). |

---

## Complete 96-Exercise Inventory

| # | ID | Name | Primary Muscle | Equipment | Load Type | Origin | Visualization |
|---:|---|---|---|---|---|---|---|
| 1 | `incline_db_press` | Incline Dumbbell Press | Upper Chest | Dumbbells & Bench | DUMBBELL_PER_HAND | Original 27 | **3D Animated Pilot** |
| 2 | `flat_machine_chest_press` | Flat Machine Chest Press | Chest | Chest Press Machine | MACHINE | Original 27 | **3D Animated Model (Stage B)** |
| 3 | `seated_shoulder_press` | Seated Shoulder Press | Shoulders | Dumbbells / Machine | DUMBBELL_PER_HAND | Original 27 | **3D Animated Model (Stage B)** |
| 4 | `cable_chest_fly` | Cable Chest Fly | Chest | Cable Crossover | MACHINE | Original 27 | **3D Animated Model (Stage B)** |
| 5 | `db_lateral_raise` | Dumbbell Lateral Raise | Lateral Delts | Dumbbells | DUMBBELL_PER_HAND | Original 27 | **3D Animated Pilot** |
| 6 | `triceps_rope_pushdown` | Triceps Rope Pushdown | Triceps | Cable Stack | MACHINE | Original 27 | **3D Animated Model (Stage B)** |
| 7 | `overhead_triceps_ext` | Overhead Triceps Extension | Triceps | Cable / Dumbbell | MACHINE | Original 27 | **3D Animated Model (Stage B)** |
| 8 | `lat_pulldown` | Lat Pulldown | Lats | Cable Pulldown | MACHINE | Original 27 | **3D Animated Pilot** |
| 9 | `chest_supported_row` | Chest-Supported Row | Upper Back | Row Machine / Incline Bench | MACHINE | Original 27 | **3D Animated Model (Stage B)** |
| 10 | `single_arm_cable_pulldown` | Single-Arm Cable Pulldown | Lats | Single Cable Handle | MACHINE | Original 27 | **3D Animated Model (Stage B)** |
| 11 | `reverse_pec_deck` | Reverse Pec Deck | Rear Delts | Pec Deck Machine | MACHINE | Original 27 | **3D Animated Model (Stage B)** |
| 12 | `incline_db_curl` | Incline Dumbbell Curl | Biceps | Dumbbells & Incline Bench | DUMBBELL_PER_HAND | Original 27 | **3D Animated Pilot** |
| 13 | `hammer_curl` | Hammer Curl | Biceps | Dumbbells | DUMBBELL_PER_HAND | Original 27 | **3D Animated Model (Stage B)** |
| 14 | `leg_press_hack_squat` | Leg Press / Hack Squat | Quads | Leg Press / Hack Machine | MACHINE | Original 27 | **3D Animated Model (Stage B)** |
| 15 | `romanian_deadlift` | Romanian Deadlift | Hamstrings | Barbell / Dumbbells | BARBELL_TOTAL | Original 27 | **3D Animated Pilot** |
| 16 | `leg_extension` | Leg Extension | Quads | Leg Extension Machine | MACHINE | Original 27 | **3D Animated Model (Stage B)** |
| 17 | `seated_leg_curl` | Seated Leg Curl | Hamstrings | Seated Leg Curl Machine | MACHINE | Original 27 | **3D Animated Model (Stage B)** |
| 18 | `standing_calf_raise` | Standing Calf Raise | Calves | Calf Machine / Smith | MACHINE | Original 27 | **3D Animated Model (Stage B)** |
| 19 | `cable_crunch` | Cable Crunch | Abs | Cable Rope | MACHINE | Original 27 | **3D Animated Model (Stage B)** |
| 20 | `incline_machine_press` | Incline Machine Press | Upper Chest | Incline Chest Machine | MACHINE | Original 27 | **3D Animated Model (Stage B)** |
| 21 | `seated_cable_row` | Seated Cable Row | Mid Back | Cable Row | MACHINE | Original 27 | **3D Animated Model (Stage B)** |
| 22 | `pec_deck_fly` | Pec Deck Fly | Chest | Pec Deck Machine | MACHINE | Original 27 | **3D Animated Model (Stage B)** |
| 23 | `cable_lateral_raise` | Cable Lateral Raise | Lateral Delts | Single Cable | MACHINE | Original 27 | **3D Animated Model (Stage B)** |
| 24 | `preacher_curl` | Preacher Curl | Biceps | Preacher Bench / Machine | MACHINE | Original 27 | **3D Animated Model (Stage B)** |
| 25 | `hip_thrust` | Hip Thrust | Glutes | Barbell / Machine | BARBELL_TOTAL | Original 27 | **3D Animated Model (Stage B)** |
| 26 | `seated_calf_raise` | Seated Calf Raise | Calves | Seated Calf Machine | MACHINE | Original 27 | **3D Animated Model (Stage B)** |
| 27 | `reverse_crunch` | Reverse Crunch | Abs | Bench / Mat | BODYWEIGHT | Original 27 | **3D Animated Pilot** |
| 28 | `push_up` | Standard Push-Up | Chest | Bodyweight | BODYWEIGHT | Phase 5.6 | **3D Animated Model (Stage C)** |
| 29 | `incline_push_up` | Incline Push-Up | Chest | Bodyweight & Bench | BODYWEIGHT | Phase 5.6 | **3D Animated Model (Stage C)** |
| 30 | `flat_db_bench_press` | Flat Dumbbell Bench Press | Chest | Dumbbells & Bench | DUMBBELL_PER_HAND | Phase 5.6 | **3D Animated Model (Stage C)** |
| 31 | `barbell_bench_press` | Barbell Bench Press | Chest | Barbell & Bench | BARBELL_TOTAL | Phase 5.6 | **3D Animated Model (Stage C)** |
| 32 | `band_chest_press` | Resistance Band Chest Press | Chest | Resistance Bands | BAND | Phase 5.6 | **3D Animated Model (Stage C)** |
| 33 | `chest_dips` | Parallel Bar Chest Dip | Chest | Dip Bars / Bodyweight | BODYWEIGHT | Phase 5.6 | **3D Animated Model (Stage C)** |
| 34 | `pull_up` | Pull-Up | Lats | Pull-Up Bar / Bodyweight | BODYWEIGHT | Phase 5.6 | **3D Animated Model (Stage C)** |
| 35 | `assisted_pull_up` | Assisted Pull-Up | Lats | Assisted Pull-Up Machine / Band | MACHINE | Phase 5.6 | **3D Animated Model (Stage C)** |
| 36 | `inverted_row` | Inverted Bodyweight Row | Upper Back | Bodyweight & Bar/Rings | BODYWEIGHT | Phase 5.6 | **3D Animated Model (Stage C)** |
| 37 | `single_arm_db_row` | Single-Arm Dumbbell Row | Lats | Dumbbells & Bench | DUMBBELL_PER_HAND | Phase 5.6 | **3D Animated Model (Stage C)** |
| 38 | `barbell_bent_over_row` | Barbell Bent-Over Row | Upper Back | Barbell | BARBELL_TOTAL | Phase 5.6 | **3D Animated Model (Stage C)** |
| 39 | `band_seated_row` | Resistance Band Seated Row | Mid Back | Resistance Bands | BAND | Phase 5.6 | **3D Animated Model (Stage C)** |
| 40 | `band_lat_pulldown` | Resistance Band Lat Pulldown | Lats | Resistance Bands | BAND | Phase 5.6 | **3D Animated Model (Stage C)** |
| 41 | `straight_arm_cable_pulldown` | Straight-Arm Cable Pulldown | Lats | Cable Stack | MACHINE | Phase 5.6 | **3D Animated Model (Stage C)** |
| 42 | `standing_barbell_ohp` | Standing Barbell Overhead Press | Shoulders | Barbell | BARBELL_TOTAL | Phase 5.6 | **3D Animated Model (Stage C)** |
| 43 | `arnold_db_press` | Arnold Dumbbell Press | Shoulders | Dumbbells & Bench | DUMBBELL_PER_HAND | Phase 5.6 | **3D Animated Model (Stage C)** |
| 44 | `pike_push_up` | Pike Push-Up | Shoulders | Bodyweight | BODYWEIGHT | Phase 5.6 | **3D Animated Model (Stage C)** |
| 45 | `cable_face_pull` | Cable Face Pull | Rear Delts | Cable Rope | MACHINE | Phase 5.6 | **3D Animated Model (Stage C)** |
| 46 | `band_pull_apart` | Resistance Band Pull-Apart | Rear Delts | Resistance Bands | BAND | Phase 5.6 | **3D Animated Model (Stage C)** |
| 47 | `bent_over_db_rear_delt_fly` | Bent-Over Dumbbell Rear Delt Fly | Rear Delts | Dumbbells | DUMBBELL_PER_HAND | Phase 5.6 | **3D Animated Model (Stage C)** |
| 48 | `ez_bar_bicep_curl` | EZ-Bar Bicep Curl | Biceps | Barbell / EZ-Bar | BARBELL_TOTAL | Phase 5.6 | **3D Animated Model (Stage C)** |
| 49 | `cable_bicep_curl` | Cable Bicep Curl | Biceps | Cable Stack | MACHINE | Phase 5.6 | **3D Animated Model (Stage C)** |
| 50 | `band_bicep_curl` | Resistance Band Bicep Curl | Biceps | Resistance Bands | BAND | Phase 5.6 | **3D Animated Model (Stage C)** |
| 51 | `close_grip_push_up` | Close-Grip (Diamond) Push-Up | Triceps | Bodyweight | BODYWEIGHT | Phase 5.6 | Instructional Guide |
| 52 | `db_skullcrusher` | Dumbbell Lying Triceps Extension | Triceps | Dumbbells & Bench | DUMBBELL_PER_HAND | Phase 5.6 | Instructional Guide |
| 53 | `band_triceps_pushdown` | Resistance Band Triceps Pushdown | Triceps | Resistance Bands | BAND | Phase 5.6 | Instructional Guide |
| 54 | `bench_triceps_dip` | Bench Triceps Dip | Triceps | Bodyweight & Bench | BODYWEIGHT | Phase 5.6 | Instructional Guide |
| 55 | `bodyweight_glute_bridge` | Bodyweight Glute Bridge | Glutes | Bodyweight / Mat | BODYWEIGHT | Phase 5.6 | Instructional Guide |
| 56 | `single_leg_glute_bridge` | Single-Leg Glute Bridge | Glutes | Bodyweight / Mat | BODYWEIGHT | Phase 5.6 | Instructional Guide |
| 57 | `db_hip_thrust` | Dumbbell Hip Thrust | Glutes | Dumbbells & Bench | DUMBBELL_PER_HAND | Phase 5.6 | Instructional Guide |
| 58 | `cable_glute_kickback` | Cable Glute Kickback | Glutes | Cable Stack & Ankle Strap | MACHINE | Phase 5.6 | Instructional Guide |
| 59 | `band_glute_kickback` | Resistance Band Glute Kickback | Glutes | Resistance Bands | BAND | Phase 5.6 | Instructional Guide |
| 60 | `band_lateral_walk` | Resistance Band Lateral Monster Walk | Glutes | Resistance Bands | BAND | Phase 5.6 | Instructional Guide |
| 61 | `machine_hip_abduction` | Seated Machine Hip Abduction | Glutes | Hip Abduction Machine | MACHINE | Phase 5.6 | Instructional Guide |
| 62 | `step_up_glute_bias` | Glute-Biased Step-Up | Glutes | Dumbbells & Box/Bench | DUMBBELL_PER_HAND | Phase 5.6 | Instructional Guide |
| 63 | `bodyweight_squat` | Bodyweight Squat | Quads | Bodyweight | BODYWEIGHT | Phase 5.6 | Instructional Guide |
| 64 | `goblet_squat` | Dumbbell Goblet Squat | Quads | Dumbbells | DUMBBELL_TOTAL | Phase 5.6 | Instructional Guide |
| 65 | `barbell_back_squat` | Barbell Back Squat | Quads | Barbell & Squat Rack | BARBELL_TOTAL | Phase 5.6 | Instructional Guide |
| 66 | `barbell_front_squat` | Barbell Front Squat | Quads | Barbell & Squat Rack | BARBELL_TOTAL | Phase 5.6 | Instructional Guide |
| 67 | `bulgarian_split_squat` | Bulgarian Split Squat | Quads | Dumbbells & Bench | DUMBBELL_PER_HAND | Phase 5.6 | Instructional Guide |
| 68 | `walking_lunge` | Dumbbell Walking Lunge | Quads | Dumbbells | DUMBBELL_PER_HAND | Phase 5.6 | Instructional Guide |
| 69 | `reverse_lunge` | Reverse Lunge | Quads | Bodyweight / Dumbbells | DUMBBELL_PER_HAND | Phase 5.6 | Instructional Guide |
| 70 | `band_squat` | Resistance Band Squat | Quads | Resistance Bands | BAND | Phase 5.6 | Instructional Guide |
| 71 | `db_romanian_deadlift` | Dumbbell Romanian Deadlift | Hamstrings | Dumbbells | DUMBBELL_PER_HAND | Phase 5.6 | Instructional Guide |
| 72 | `single_leg_db_rdl` | Single-Leg Dumbbell RDL | Hamstrings | Dumbbells | DUMBBELL_PER_HAND | Phase 5.6 | Instructional Guide |
| 73 | `lying_leg_curl` | Lying Leg Curl | Hamstrings | Lying Leg Curl Machine | MACHINE | Phase 5.6 | Instructional Guide |
| 74 | `back_extension_45` | 45° Glute-Ham Back Extension | Hamstrings | 45° Hyperextension Bench | BODYWEIGHT | Phase 5.6 | Instructional Guide |
| 75 | `slider_hamstring_curl` | Bodyweight Slider Hamstring Curl | Hamstrings | Bodyweight / Towel or Sliders | BODYWEIGHT | Phase 5.6 | Instructional Guide |
| 76 | `single_leg_bw_calf_raise` | Single-Leg Bodyweight Calf Raise | Calves | Bodyweight & Step | BODYWEIGHT | Phase 5.6 | Instructional Guide |
| 77 | `db_standing_calf_raise` | Dumbbell Standing Calf Raise | Calves | Dumbbells & Step | DUMBBELL_PER_HAND | Phase 5.6 | Instructional Guide |
| 78 | `forearm_plank` | Forearm Plank | Core | Bodyweight / Mat | BODYWEIGHT | Phase 5.6 | Instructional Guide |
| 79 | `side_plank` | Side Plank | Core | Bodyweight / Mat | BODYWEIGHT | Phase 5.6 | Instructional Guide |
| 80 | `dead_bug` | Dead Bug | Core | Bodyweight / Mat | BODYWEIGHT | Phase 5.6 | Instructional Guide |
| 81 | `bird_dog` | Bird Dog | Core | Bodyweight / Mat | BODYWEIGHT | Phase 5.6 | Instructional Guide |
| 82 | `pallof_press` | Anti-Rotation Pallof Press | Core | Cable / Resistance Bands | BAND | Phase 5.6 | Instructional Guide |
| 83 | `hanging_knee_raise` | Hanging Knee Raise | Abs | Pull-Up Bar / Captain's Chair | BODYWEIGHT | Phase 5.6 | Instructional Guide |
| 84 | `conventional_deadlift` | Conventional Barbell Deadlift | Full Body | Barbell | BARBELL_TOTAL | Phase 5.6 | Instructional Guide |
| 85 | `trap_bar_deadlift` | Trap Bar (Hex) Deadlift | Full Body | Trap Bar / Barbell | BARBELL_TOTAL | Phase 5.6 | Instructional Guide |
| 86 | `kettlebell_db_swing` | Kettlebell / Dumbbell Hinge Swing | Full Body | Dumbbells / Kettlebell | DUMBBELL_TOTAL | Phase 5.6 | Instructional Guide |
| 87 | `db_thruster` | Dumbbell Squat-to-Press Thruster | Full Body | Dumbbells | DUMBBELL_PER_HAND | Phase 5.6 | Instructional Guide |
| 88 | `farmer_carry` | Dumbbell Farmer's Carry | Full Body | Dumbbells | DUMBBELL_PER_HAND | Phase 5.6 | Instructional Guide |
| 89 | `thoracic_open_book` | Thoracic Open-Book Rotation | Mobility | Bodyweight / Mat | BODYWEIGHT | Phase 5.6 | Instructional Guide |
| 90 | `worlds_greatest_stretch` | World's Greatest Mobility Flow | Mobility | Bodyweight / Mat | BODYWEIGHT | Phase 5.6 | Instructional Guide |
| 91 | `cat_cow_mobility` | Cat-Cow Spinal Mobility | Mobility | Bodyweight / Mat | BODYWEIGHT | Phase 5.6 | Instructional Guide |
| 92 | `hip_90_90_switches` | Seated 90/90 Hip Mobility Switches | Mobility | Bodyweight / Mat | BODYWEIGHT | Phase 5.6 | Instructional Guide |
| 93 | `incline_treadmill_walk` | Brisk Incline Treadmill Walk | Conditioning | Treadmill / Outdoor Walk | BODYWEIGHT | Phase 5.6 | Instructional Guide |
| 94 | `jump_rope_conditioning` | Jump Rope Conditioning Intervals | Conditioning | Jump Rope / Bodyweight | BODYWEIGHT | Phase 5.6 | Instructional Guide |
| 95 | `mountain_climber_controlled` | Controlled Mountain Climber | Conditioning | Bodyweight / Mat | BODYWEIGHT | Phase 5.6 | Instructional Guide |
| 96 | `rowing_ergometer_intervals` | Rowing Ergometer Conditioning | Conditioning | Rowing Machine | MACHINE | Phase 5.6 | Instructional Guide |
