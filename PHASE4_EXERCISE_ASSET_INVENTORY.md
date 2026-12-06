# PROJECT BEAST MODE — ASCENSION 3.0
## Phase 4: Complete 27-Exercise 3D Asset Coverage Audit, Pipeline & Quality Checkpoint

---

## 1. Honest Asset Classification Taxonomy (4-Tier Distinction)

To maintain strict technical honesty with zero exaggerated claims, every 3D exercise asset in Project Beast Mode is classified into one of four distinct engineering tiers:

| Tier | Definition | Used in Project Beast Mode? |
|---|---|---|
| **Tier 1 — Procedural Articulated Mannequin** | Rigid disconnected primitives (capsules/boxes) parented to joint nodes with zero vertex skinning (`skins = 0`). | **Phase 3 PoC only** (`incline_dumbbell_press.glb` v1, 80,968 B — **replaced in Phase 4**). |
| **Tier 2 — Procedurally Rigged & Skinned Anatomical Model** | Standards-compliant glTF 2.0 `.glb` with 21-joint anatomical skeleton, `skins`, `inverseBindMatrices`, `JOINTS_0`, `WEIGHTS_0`, dual-bone smooth joint blending, sculpted bilateral muscle-region PBR primitives (`mat_muscle_*`), modular equipment, and analytic 2-bone IK keyframe animations generated programmatically via `scripts/ascension_3d_pipeline/`. | **Phase 4 Stage A & Stage B Pilots (6 representative major muscle groups)** — bundled and verified at build/test level. |
| **Tier 3 — Artist-Sculpted & Hand-Weighted Rigged Character** | High-poly organic character sculpted in Blender/ZBrush/Maya with baked normal maps and hand-keyed or motion-captured animation curves. | **Not available in this environment** (Blender is not installed in the container). |
| **Tier 4 — Human-Validated Exercise Animation** | Any 3D animation visually rendered on physical Android hardware and signed off by the user / qualified coach for biomechanical accuracy. | **0 of 27 exercises (`techniqueValidated = false`, `deviceRenderedVerified = false`)** — pending live hardware review. |

---

## 2. Phase 3 Proof of Concept vs. Phase 4 Stage A Pilot Quality Critique

### Phase 3 PoC (`incline_dumbbell_press.glb` v1 — 80,968 B, 2,708 tris, 27 nodes, 0 skins)
- **Strengths**: Proved real Google Filament `1.56.0` `.glb` loading, `TextureView` Compose integration, off-main-thread LRU caching, Choreographer throttling, and runtime PBR material highlighting.
- **Weaknesses Identified**:
  1. **No vertex skinning**: Used rigid disconnected capsules/ellipsoids parented to joint nodes, creating visible seams at shoulders, elbows, hips, and knees during flexion.
  2. **Inconsistent highlight palette**: Used lime-green primary highlighting instead of Phase 4's unified **Warm Amber (`#F59E0B`) / System Blue (`#38BDF8`) / Neutral Graphite (`#2A2F36`)** system.
  3. **No model-derived thumbnails**: Exercise Library rows showed generic icons rather than consistent previews derived from the actual 3D model.

### Phase 4 Stage A Upgraded Pilot (`incline_dumbbell_press.glb` v2 — 147,600 B, 3,404 tris, 26 nodes, 21 skinned joints)
- **Upgrades Applied**:
  1. **True glTF 2.0 Skeletal Skinning**: Full `skins` array (`21` anatomical joints, `inverseBindMatrices`, `JOINTS_0` `UNSIGNED_BYTE` VEC4, `WEIGHTS_0` `FLOAT` VEC4) with continuous lofted torso, arms, and legs smoothly dual-bone weighted across spine, clavicles, shoulders, elbows, wrists, hips, knees, and ankles.
  2. **Analytic 2-Bone IK Arm Solving**: Hands lock directly onto wrist-parented hex dumbbells along a scapular-plane converging arc (`45°` elbow tuck) above the 34° incline bench with zero wrist drift.
  3. **Unified Anatomical Palette & Model-Derived Thumbnail**: Warm Amber upper chest (`mat_muscle_primary_upper_chest`), System Blue front delts & triceps (`mat_muscle_secondary_front_delts`, `mat_muscle_secondary_triceps`), matte Neutral Graphite body, plus a `240×150` supersampled model-derived PNG thumbnail (`thumb_ex_incline_db_press.png`, `12,446` bytes).
- **Remaining Honest Limitations**: Still a **Tier 2 procedural skinned model** (clean athletic low-poly topology rather than Blender-sculpted photorealistic anatomy), and **not yet verified on a physical Android GPU or human-validated for coach-grade technique (`deviceRenderedVerified = false`, `techniqueValidated = false`)**.

---

## 3. Reusable Asset Production Pipeline (`scripts/ascension_3d_pipeline/`)

| Module | Purpose |
|---|---|
| `gltf_builder.py` | Standards-compliant glTF 2.0 binary `.glb` exporter supporting `POSITION`, `NORMAL`, `JOINTS_0`, `WEIGHTS_0`, `skins` (`inverseBindMatrices`), PBR Metallic-Roughness materials, and quaternion/translation animations. |
| `anatomical_rig.py` | Shared 21-joint athletic humanoid skeleton, continuous smooth-blended lofted torso/limbs, bilateral sculpted muscle shells (`mat_muscle_*`), and exact analytic 2-bone IK solver (`solve_two_bone_ik_world`). |
| `equipment_library.py` | Reusable chamfered PBR gym equipment: obsidian studio plinth, 34°/46° adjustable incline bench, hex dumbbells, lat pulldown station & curved bar, Olympic barbell with bumper plates, and floor exercise mat. |
| `thumbnail_renderer.py` | Pure-Python standard-library z-buffered perspective software renderer (`zlib` + `struct` PNG encoder) evaluating the exact posed skinned GLB geometry to produce anti-aliased `240×150` model-derived thumbnails. |
| `build_pilot_assets.py` | Generates all 6 Stage A/B pilot `.glb` assets + 6 model-derived `.png` thumbnails, validates every binary header/skin/animation/PNG on disk, and writes `pilot_manifest_metrics.json`. |

---

## 4. Complete 27-Exercise Coverage Audit Inventory (`BeastSeedData.kt`)

All **27** existing seeded exercises in `app/src/main/java/com/example/data/db/BeastSeedData.kt` are active in the seeded workout templates (`Greek God Hypertrophy` / program templates).

**Phase 4 Checkpoint Status (Mandatory Quality Gate — Stopped After Stage A + Stage B)**:
- **Total existing exercises**: `27`
- **Exercises with real bundled 3D `.glb` assets**: `6` (1 per major muscle group: Chest, Back, Shoulders, Arms, Legs, Core)
- **Exercises with functioning skeletal animation clips**: `6` (verified in binary glTF JSON + unit tests)
- **Exercises with model-derived static `.png` thumbnails**: `6` (`res/drawable/thumb_ex_*.png`)
- **Exercises verified rendering on physical Android device/emulator**: `0` (**Pending hardware/emulator review**)
- **Exercises with human-validated exercise technique**: `0` (**Pending user/coach sign-off**)
- **Exercises using honest static fallback (`ViewerRenderState.MissingAsset`)**: `21` (queued for Stage C/D only *after* Stage A/B visual checkpoint sign-off)

| # | Exercise ID | Name | Primary Muscle | Secondary Muscles | Equipment | Instructions Present | 3D Asset Path | Animation Clip | Thumbnail Path | Asset Tier | Technique Validation | Render Validation | Source & License |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| 1 | `incline_db_press` | Incline Dumbbell Press | Upper Chest | Front Delts, Triceps | Dumbbells & Bench | Yes (Cues, Mistakes, Safety) | `models/incline_dumbbell_press.glb` (147,600 B, 3,404 tris) | `incline_press_cycle` (3.2s, 20 ch) | `res/drawable/thumb_ex_incline_db_press.png` (12,446 B) | Tier 2: Procedural Skinned (Stage A) | Pending (`false`) | Pending (`false`) | Original / Project-Owned (`ascension_3d_pipeline`) |
| 2 | `lat_pulldown` | Lat Pulldown | Lats | Biceps, Mid Back | Cable Pulldown | Yes | `models/lat_pulldown.glb` (153,716 B, 3,656 tris) | `lat_pulldown_cycle` (3.0s, 17 ch) | `res/drawable/thumb_ex_lat_pulldown.png` (10,143 B) | Tier 2: Procedural Skinned (Stage B) | Pending (`false`) | Pending (`false`) | Original / Project-Owned (`ascension_3d_pipeline`) |
| 3 | `db_lateral_raise` | Dumbbell Lateral Raise | Lateral Delts | Upper Traps | Dumbbells | Yes | `models/db_lateral_raise.glb` (124,900 B, 2,968 tris) | `lateral_raise_cycle` (2.8s, 18 ch) | `res/drawable/thumb_ex_db_lateral_raise.png` (11,432 B) | Tier 2: Procedural Skinned (Stage B) | Pending (`false`) | Pending (`false`) | Original / Project-Owned (`ascension_3d_pipeline`) |
| 4 | `incline_db_curl` | Incline Dumbbell Curl | Biceps | Forearms | Dumbbells & Incline Bench | Yes | `models/incline_db_curl.glb` (132,512 B, 3,076 tris) | `incline_curl_cycle` (3.0s, 18 ch) | `res/drawable/thumb_ex_incline_db_curl.png` (11,490 B) | Tier 2: Procedural Skinned (Stage B) | Pending (`false`) | Pending (`false`) | Original / Project-Owned (`ascension_3d_pipeline`) |
| 5 | `romanian_deadlift` | Romanian Deadlift | Hamstrings | Glutes, Lower Back | Barbell / Dumbbells | Yes | `models/romanian_deadlift.glb` (155,188 B, 3,840 tris) | `rdl_hinge_cycle` (3.4s, 19 ch) | `res/drawable/thumb_ex_romanian_deadlift.png` (11,321 B) | Tier 2: Procedural Skinned (Stage B) | Pending (`false`) | Pending (`false`) | Original / Project-Owned (`ascension_3d_pipeline`) |
| 6 | `reverse_crunch` | Reverse Crunch | Abs | Hip Flexors | Bench / Mat | Yes | `models/reverse_crunch.glb` (134,308 B, 3,228 tris) | `reverse_crunch_cycle` (2.8s, 16 ch) | `res/drawable/thumb_ex_reverse_crunch.png` (9,539 B) | Tier 2: Procedural Skinned (Stage B) | Pending (`false`) | Pending (`false`) | Original / Project-Owned (`ascension_3d_pipeline`) |
| 7 | `flat_machine_chest_press` | Flat Machine Chest Press | Chest | Front Delts, Triceps | Chest Press Machine | Yes | Static Fallback (Stage C queued) | None | Icon fallback | Static Fallback | N/A | N/A | Room Seed Metadata |
| 8 | `seated_shoulder_press` | Seated Shoulder Press | Shoulders | Triceps, Upper Chest | Dumbbells / Machine | Yes | Static Fallback (Stage C queued) | None | Icon fallback | Static Fallback | N/A | N/A | Room Seed Metadata |
| 9 | `cable_chest_fly` | Cable Chest Fly | Chest | Front Delts | Cable Crossover | Yes | Static Fallback (Stage C queued) | None | Icon fallback | Static Fallback | N/A | N/A | Room Seed Metadata |
| 10 | `triceps_rope_pushdown` | Triceps Rope Pushdown | Triceps | Forearms | Cable Stack | Yes | Static Fallback (Stage C queued) | None | Icon fallback | Static Fallback | N/A | N/A | Room Seed Metadata |
| 11 | `overhead_triceps_ext` | Overhead Triceps Extension | Triceps | Core | Cable / Dumbbell | Yes | Static Fallback (Stage C queued) | None | Icon fallback | Static Fallback | N/A | N/A | Room Seed Metadata |
| 12 | `chest_supported_row` | Chest-Supported Row | Upper Back | Lats, Rear Delts, Biceps | Row Machine / Incline Bench | Yes | Static Fallback (Stage C queued) | None | Icon fallback | Static Fallback | N/A | N/A | Room Seed Metadata |
| 13 | `single_arm_cable_pulldown` | Single-Arm Cable Pulldown | Lats | Biceps, Core | Single Cable Handle | Yes | Static Fallback (Stage D queued) | None | Icon fallback | Static Fallback | N/A | N/A | Room Seed Metadata |
| 14 | `reverse_pec_deck` | Reverse Pec Deck | Rear Delts | Rhomboids, Mid Traps | Pec Deck Machine | Yes | Static Fallback (Stage C queued) | None | Icon fallback | Static Fallback | N/A | N/A | Room Seed Metadata |
| 15 | `hammer_curl` | Hammer Curl | Biceps | Brachialis, Forearms | Dumbbells | Yes | Static Fallback (Stage C queued) | None | Icon fallback | Static Fallback | N/A | N/A | Room Seed Metadata |
| 16 | `leg_press_hack_squat` | Leg Press / Hack Squat | Quads | Glutes, Adductors | Leg Press / Hack Machine | Yes | Static Fallback (Stage C queued) | None | Icon fallback | Static Fallback | N/A | N/A | Room Seed Metadata |
| 17 | `leg_extension` | Leg Extension | Quads | None | Leg Extension Machine | Yes | Static Fallback (Stage D queued) | None | Icon fallback | Static Fallback | N/A | N/A | Room Seed Metadata |
| 18 | `seated_leg_curl` | Seated Leg Curl | Hamstrings | Calves | Seated Leg Curl Machine | Yes | Static Fallback (Stage D queued) | None | Icon fallback | Static Fallback | N/A | N/A | Room Seed Metadata |
| 19 | `standing_calf_raise` | Standing Calf Raise | Calves | None | Calf Machine / Smith | Yes | Static Fallback (Stage D queued) | None | Icon fallback | Static Fallback | N/A | N/A | Room Seed Metadata |
| 20 | `cable_crunch` | Cable Crunch | Abs | Obliques | Cable Rope | Yes | Static Fallback (Stage C queued) | None | Icon fallback | Static Fallback | N/A | N/A | Room Seed Metadata |
| 21 | `incline_machine_press` | Incline Machine Press | Upper Chest | Front Delts, Triceps | Incline Chest Machine | Yes | Static Fallback (Stage D queued) | None | Icon fallback | Static Fallback | N/A | N/A | Room Seed Metadata |
| 22 | `seated_cable_row` | Seated Cable Row | Mid Back | Lats, Rear Delts, Biceps | Cable Row | Yes | Static Fallback (Stage C queued) | None | Icon fallback | Static Fallback | N/A | N/A | Room Seed Metadata |
| 23 | `pec_deck_fly` | Pec Deck Fly | Chest | Front Delts | Pec Deck Machine | Yes | Static Fallback (Stage D queued) | None | Icon fallback | Static Fallback | N/A | N/A | Room Seed Metadata |
| 24 | `cable_lateral_raise` | Cable Lateral Raise | Lateral Delts | Upper Traps | Single Cable | Yes | Static Fallback (Stage D queued) | None | Icon fallback | Static Fallback | N/A | N/A | Room Seed Metadata |
| 25 | `preacher_curl` | Preacher Curl | Biceps | Brachialis, Forearms | Preacher Bench / Machine | Yes | Static Fallback (Stage D queued) | None | Icon fallback | Static Fallback | N/A | N/A | Room Seed Metadata |
| 26 | `hip_thrust` | Hip Thrust | Glutes | Hamstrings, Core | Barbell / Machine | Yes | Static Fallback (Stage C queued) | None | Icon fallback | Static Fallback | N/A | N/A | Room Seed Metadata |
| 27 | `seated_calf_raise` | Seated Calf Raise | Calves | Soleus | Seated Calf Machine | Yes | Static Fallback (Stage D queued) | None | Icon fallback | Static Fallback | N/A | N/A | Room Seed Metadata |

---

## 5. Stage C & Stage D Expansion Plan (Gated Behind Human Visual Sign-Off)

Only after the user inspects the 6 Stage A/B pilot models on an Android device/emulator and approves visual fidelity, lighting, camera framing, and biomechanical form:
- **Stage C (High-Frequency Greek God Compound & Cable Staples — 11 exercises)**: `flat_machine_chest_press`, `seated_shoulder_press`, `cable_chest_fly`, `triceps_rope_pushdown`, `overhead_triceps_ext`, `chest_supported_row`, `reverse_pec_deck`, `hammer_curl`, `leg_press_hack_squat`, `cable_crunch`, `seated_cable_row`, `hip_thrust`.
- **Stage D (Remaining 9 Isolation / Machine Variants)**: `single_arm_cable_pulldown`, `leg_extension`, `seated_leg_curl`, `standing_calf_raise`, `incline_machine_press`, `pec_deck_fly`, `cable_lateral_raise`, `preacher_curl`, `seated_calf_raise`.
- **Projected Asset Budget for All 27 Exercises**: At ~141 KB average per skinned `.glb` and ~11 KB per model-derived `.png`, full 27-exercise coverage stays under **~4.1 MB total compressed assets** — well within lean mobile APK budgets without needing Play Asset Delivery unless upgrading to Tier 3 artist-sculpted textured characters.
