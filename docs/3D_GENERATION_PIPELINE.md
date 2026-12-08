# PROJECT BEAST MODE — Reusable 3D Generation Pipeline (`scripts/ascension_3d_pipeline/`)

**Pipeline Version:** Ascension 3.0 Procedural Skinned glTF 2.0 Pipeline v3 (Phase 5.8 Stage C)  
**Zero External Runtime Dependencies:** Runs on pure Python 3 standard library (`math`, `struct`, `json`, `zlib`, `pathlib`) — no Blender, PIL, or external binaries required to regenerate assets, thumbnails, contact sheets, or trajectory strips.

---

## 1. Module Architecture

| File | Responsibility |
|---|---|
| `math3d.py` | Pure-Python 3D vectors, normalized quaternions, axis-angle / Euler / matrix transforms, and analytical 2-bone limb IK (`solve_two_bone_ik`). |
| `mesh_builder.py` | Skinned & static PBR mesh primitives (`ellipsoid`, `tapered_limb`, `capsule`, `box`, `cylinder`, `torus`), smooth multi-joint vertex weight assignment, and bounding-box metrics. |
| `anatomical_rig.py` | Shared 21-joint humanoid skeletal rig (`JOINT_NAMES`, `JOINT_PARENTS`, `JOINT_REST_WORLD`), `ANATOMICAL_BUILD_PROFILES` (`neutral`, `masculine`, `feminine`), athletic skin/apparel meshes, and flush anatomically grouped muscle overlay primitives (`upper_chest`, `chest`, `lats`, `mid_back`, `lower_back`, `front_delts`, `lateral_delts`, `rear_delts`, `upper_traps`, `biceps`, `triceps`, `forearms`, `abs`, `obliques`, `hip_flexors`, `glutes`, `quads`, `hamstrings`, `calves`). |
| `equipment_library.py` | **27 modular PBR gym hardware builders** covering Stage A/B machines/cables/benches/barbells plus 9 Stage C builders (`build_flat_bench`, `build_bench_press_rack_with_bench`, `build_parallel_dip_station`, `build_pull_up_rig`, `build_assisted_pull_up_frame`, `build_assisted_knee_pad_sled`, `build_inverted_row_rack`, `build_band_anchor_post`, `build_elastic_band_segment`, `build_straight_cable_bar`), elastic band/cable PBR materials (`MAT_EQ_BAND`, `MAT_EQ_CABLE`), and `align_segment_transform()` for dynamic segment stretching. |
| `gltf_writer.py` | Spec-compliant binary glTF 2.0 (`.glb`) serializer writing 12-byte header, padded JSON & BIN chunks, `JOINTS_0`/`WEIGHTS_0`, `inverseBindMatrices`, and linear keyframe animation channels (`translation`, `rotation`, and `scale`). |
| `build_pilot_assets.py` | Core `ExerciseRecipe` / `FramePose` (extended in Stage C with `extra_node_scales: Dict[str, Vec3]`) and GLB assembly helpers plus the 6 baseline pilot recipes (`PILOT_RECIPES`). Preserved pilot `.glb` binaries are never overwritten. |
| `stage_b_recipes.py` | 21 unique biomechanical movement & equipment recipes covering the remaining original 27-exercise catalog. |
| `stage_c_recipes.py` | **23 unique biomechanical Stage C recipes** covering upper-body bodyweight, free-weight, cable, and elastic resistance-band movements with zero animation reuse, including 8 exercises driven by dynamic `align_segment_transform()` stretch tracks. |
| `validate_3d_assets.py` | Automated deep structural validator verifying GLB magic/version/length, 21-joint skin + IBMs, finite vertices & unit normals, unit-sum bone weights, unit quaternions, positive finite `"scale"` channels, smooth loop continuity (`pose(0) ≈ pose(1)` across translation, rotation, and scale), primary/secondary materials, and `240×150` `drawable-nodpi` PNG thumbnails. |
| `build_stage_ab_library.py` | Historical Stage A/B orchestrator (preserved for reference). |
| `build_stage_c_library.py` | **End-to-end Stage C orchestrator**: verifies the 6 preserved pilots & 21 Stage B GLBs remain intact, generates & validates all 23 Stage C GLBs + `240×150` PNG thumbnails, emits the machine-readable 96-exercise `exercise_3d_manifest.json` (`5.8-stage-c`) with four strictly separated verification flags, and writes `stage_c_manifest_metrics.json`. |
| `thumbnail_renderer.py` | Pure-Python software z-buffer PBR triangle rasterizer generating `240×150` model-derived PNG thumbnails and RGB frame buffers (supporting `extra_node_scales` for live band/cable stretch previewing). |
| `render_contact_sheets.py` | Pure-Python contact sheet & rep trajectory composer (embedded 5×7 bitmap typography) generating Front (`0°`), Side (`90°`), and Rear (`180°`) contact sheets, 3-profile anatomy comparisons, and 5-frame rep trajectory strips (`u = 0.00, 0.22, 0.48, 0.72, 0.96`) via `--stage-c-only` or full build. |

---

## 2. Dynamic Elastic Band & Cable Segment Alignment (`align_segment_transform`)

For exercises involving resistance bands (`band_chest_press`, `band_seated_row`, `band_lat_pulldown`, `band_pull_apart`, `band_bicep_curl`) or straight steel cables (`straight_arm_cable_pulldown`, `cable_face_pull`, `cable_bicep_curl`):
1. A unit-length (`1.0 m` along `+Y`) cylinder mesh is attached to its own glTF scene node (`build_elastic_band_segment`).
2. On every animation keyframe, `align_segment_transform(anchor_world, grip_world)` computes:
   - `translation = (anchor_world + grip_world) * 0.5`
   - `rotation = quat_from_two_vectors((0, 1, 0), normalize(grip_world - anchor_world))`
   - `scale = (1.0, max(0.02, length(grip_world - anchor_world)), 1.0)`
3. `gltf_writer.py` exports the corresponding `"translation"`, `"rotation"`, and `"scale"` channels, and `validate_3d_assets.py` verifies all scale samples are finite, strictly positive, and loop-continuous.

---

## 3. Shared Rig & Inclusive Anatomical Profiles (Zero Animation Duplication)

- **Shared 21-Joint Skeleton**: `joint_pelvis` → `joint_spine_lower` → `joint_spine_upper` → `joint_neck` → `joint_head`, symmetric `shoulder`/`elbow`/`wrist` chains (`_l`, `_r`), and symmetric `hip`/`knee`/`ankle`/`toe` chains (`_l`, `_r`).
- **Build-Time & Runtime Parity**:
  - Offline inspection supports `build_profile = "neutral" | "masculine" | "feminine"` directly in `anatomical_rig.py`.
  - In Android Filament runtime (`FilamentExerciseViewport.kt`), selecting **Neutral**, **Masculine**, or **Feminine** applies non-destructive local-X proportion scaling to `joint_spine_upper` and `joint_pelvis` with exact inverse child-joint compensation — zero GLB duplication, zero Room migration, and complete independence from profile gender identity.

---

## 4. Reproducible Commands

```bash
# Regenerate all 23 Stage C GLBs, 23 thumbnails, and the 96-exercise JSON manifest
# (Preserves all 6 original pilots and all 21 Stage B GLBs intact)
python3 scripts/ascension_3d_pipeline/build_stage_c_library.py --mark-visual-reviewed

# Run standalone deep structural validation across all 50 GLBs and thumbnails
python3 scripts/ascension_3d_pipeline/validate_3d_assets.py

# Regenerate Stage C Front / Side / Rear contact sheets + 5-frame rep trajectory strips
python3 scripts/ascension_3d_pipeline/render_contact_sheets.py --stage-c-only
```

---

## 5. Extending to Stages D & E (Authorized Separately)

To execute Stage D (`25` exercises) or Stage E (`21` exercises) in a future authorized phase:
1. Add the 7 remaining lower-body equipment builders to `equipment_library.py` (squat rack, plyo box, hip abduction machine, lying leg curl bench/roller, 45° Roman chair, floor sliders, ankle cuff) and optional foot-pinning helper.
2. Author per-exercise biomechanical recipes in `stage_d_recipes.py` / `stage_e_recipes.py` (never aliasing distinct movements).
3. Run `validate_3d_assets.py` and `render_contact_sheets.py` (including 5-frame trajectory strips), inspect every sheet for clearance/kinematics, register verified specs in `Exercise3DModels.kt` + `exercise_3d_manifest.json`, and verify bounded `8.0 MiB` LRU memory + APK delta.
