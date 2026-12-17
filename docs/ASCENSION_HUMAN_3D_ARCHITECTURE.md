# Ascension Human 3D — Anatomical Exercise Architecture (Phase 5.8H)

**Target Codebase:** Project Beast Mode (`v2.4.3-beta`, Filament `1.56.0`)  
**Current Baseline:** `123` procedural exercise `.glb` files (`20.80 MiB` total in `app/src/main/assets/models/`)  
**Scope:** Architectural blueprint for replacing procedural capsule mannequins with anatomically accurate human + biomechanical skeletal/muscular exercise demonstrations without regressions or bloat.

---

## 1. Current Baseline Bottlenecks

Inspection of all `123` production exercise GLBs (`app/src/main/assets/models/*.glb`) and `FilamentExerciseViewport.kt` confirms four structural limits in the Phase 4–5.8G procedural system:

1. **Per-Exercise Body Duplication:** Each of the `123` GLBs embeds its own `21`-joint humanoid capsule mesh (`3,732–6,156` tris, median `4,560` tris) plus equipment rigid meshes (`20.80 MiB` aggregate). Upgrading to articulated `~25k–35k`-triangle anatomical meshes under the naive 1-GLB-per-exercise scheme would inflate the APK by `123 × ~3.5 MiB ≈ +430 MiB` (exceeding Play Store base APK limits).
2. **Zero UV / Normal / PBR Maps:** All `123` GLBs contain `0` embedded images, `0` `TEXCOORD_0` UV sets, and `0` `TANGENT` attributes; muscles are disconnected smoothed solid-color shells rather than contoured anatomical origins/insertions.
3. **21-Joint Under-Articulated Rig:** Lacks distinct `clavicle_l/r`, `spine_01..03`, `neck`, `toe_l/r`, and metacarpal/grip curl bones. Results in visible shoulder pinning during overhead press/lat pulldown and FK wrist drift (`>= 2.0 cm` on `7` exercises).
4. **Inconsistent World Grounding:** `16` exercises embed props/racks below `y = -0.10 m` (down to `-0.458 m` on `leg_extension` and `seated_leg_curl`) while `2` floor/mobility movements drift `> 5 mm` vertically during playback.

---

## 2. Shared-Anatomy Decoupled Runtime Architecture

Google Filament `1.56.0` (`AssetLoader` + `gltfio`) loads self-contained `FilamentAsset` instances whose `Animator` drives joints owned inside that asset's node hierarchy. Cross-asset bone sharing does **not** occur automatically in `gltfio` across separate GLBs; instead, the clean Android architecture separates **Shared Anatomical Meshes/Textures** from **Compact Animation + Prop Delta GLBs**, OR uses **Merged Runtime glTF Composition / Draco-Free Compact Clip Injection**:

### Recommended Split-Asset Strategy for Filament 1.56.0

1. **Layer A — Shared Human Anatomical Base (`app/src/main/assets/models/anatomy/ascension_human_base.glb`):**
   - Authoritative neutral-athletic CC0 human base (`MakeHuman hm08` lineage) sculpted cleanly to `~28,000` triangles (`~14,000` quads) with:
     - **Single unbroken skin mesh** + distinct anatomically masked material/UV atlas regions (not detached floating capsules).
     - **Optional Skeleton Overlay child hierarchy** (`26` articulated bones + simplified rigid bone proxies for spine, ribcage, pelvis, femurs, tibiae, humeri, forearms, hands, feet).
     - **Packed Texture Atlases (loaded once):**
       - `human_skin_albedo_roughness` (`1024×1024` WebP/PNG)
       - `human_skin_normal` (`1024×1024`)
       - `human_ecorche_muscle_albedo` (`1024×1024`, striated fiber directionality)
       - `muscle_group_id_mask.png` (indexed RGBA/palette mask encoding `16` major superficial muscle groups cleanly in shader or via UV-submesh primitives).
     - Estimated one-time footprint: **`~4.2–5.5 MiB`**.
2. **Layer B — Compact Per-Exercise Animation & Prop Containers (`anim_<id>.glb` + `prop_<id>.bin`):**
   - **Option B1 (Zero Custom C++ Native Code — Pure Kotlin glTF Assembler):**
     Store the `5.5 MiB` shared base body GLB once in assets, plus lightweight **animation-and-prop-only glTF deltas** (`~35–65 KiB` per exercise containing keyframe tracks for the canonical `42`-joint rig + equipment primitive geometry/materials). Before passing the byte buffer to `AssetLoader.createAsset(ByteBuffer)`, `Exercise3DAssetCache` stitches the cached base body buffers + exercise animation/prop JSON/BIN chunks in memory (`< 4 ms` on background thread, zero disk bloat).
   - **Option B2 (Shared Base Skeleton + Retargeted `TransformManager` Pose Driver):**
     Load the single `ascension_human_base.glb` into `Scene` alongside an invisible skeleton-only or prop-only animation GLB, copying local joint `TRS` matrices each frame (`Animator` on clip GLB -> `TransformManager` on canonical bone entities).
   - **Chosen Path:** **Option B1 (In-Memory glTF 2.0 Container Assembly)** because `gltfio`'s `Animator.updateBoneMatrices()` computes GPU skinning matrices directly inside native C++ without JVM-to-JNI `TransformManager` overhead on `42` joints per frame.

### Projected Storage Budget Across All 123 Exercises

| Component | Per-Asset | Total (`123` Exercises) |
|---|---|---|
| Shared Human Anatomical Base + Ecorché + Skeleton + Atlases | `~5.20 MiB` (once) | `5.20 MiB` |
| Shared Equipment Props (Barbell/Plates, Dumbbells, Bench, Cable Stack, Rack, Mat, Ergometer) | `~1.80 MiB` (reused) | `1.80 MiB` |
| 123 Lightweight Exercise Keyframe Tracks (`animation` channels only, `24–30 fps`) | `~45 KiB` avg | `~5.54 MiB` |
| **Total Projected Footprint** | — | **`~12.54 MiB`** (**`-39.7%` smaller than existing `20.80 MiB` procedural pack!**) |

---

## 3. Canonical Anatomical Rig Standard (`42` Joints)

Expands the Phase 4 `21`-joint skeleton cleanly while maintaining crisp skin deformation on mobile GPUs (`<= 4` bone weights per vertex):

- **Core Spine & Head (`7`):** `root` (floor `y=0.0`), `pelvis`, `spine_01`, `spine_02`, `spine_03`, `neck`, `head`
- **Upper Extremity (`14` bilateral):** `clavicle_l/r`, `upper_arm_l/r`, `forearm_l/r`, `hand_l/r`, `grip_target_l/r` (IK attachment socket), `thumb_01_l/r`, `fingers_grip_l/r`
- **Lower Extremity (`12` bilateral):** `thigh_l/r`, `shin_l/r`, `foot_l/r`, `toe_l/r`, `patella_l/r`, `heel_anchor_l/r`
- **Prop/Machine Roots (`up to 9`):** `prop_root`, `prop_bar_or_handle`, `prop_bench_back`, `prop_cable_carriage`, `prop_pedal_l/r`, etc.

### Strict Biomechanical Grounding Rules
1. **Universal Ground Plane (`y = 0.000`):** Every floor-contact foot sole, bench leg, rack baseplate, and mat rests strictly at `y >= -0.002 m`. Sub-floor penetration (`minY < -0.01 m`) is a hard build failure.
2. **Closed-Loop Continuity:** First frame `t = 0` and last frame `t = T` match within `<= 0.5°` joint rotation and `<= 2 mm` root/prop translation (`warmup_leg_swings_lat`'s `8.756°` jump will be eliminated).
3. **Two-Bone IK Grip & Foot Locking:** Hands holding barbells/handles/ergometer bars solve via baked Blender IK constraints (`hand_l/r` -> `prop_bar_or_handle`), keeping wrist drift strictly `< 3 mm` (eliminating `>= 2.0 cm` drift seen on `7` FK exercises).

---

## 4. Compatibility with Existing Application Architecture

- `Exercise3DModels.kt`, `Exercise3DAssetCache.kt`, and `FilamentExerciseViewport.kt` remain backward-compatible during migration: manifest resolution checks whether an exercise is promoted to `ANATOMY_2_0` vs `LEGACY_PROCEDURAL`, preserving all `123` existing exercise GLBs, thumbnails, and UI controls (`ExerciseCard3DState`, `MuscleHighlightMode`, `OrbitCameraState`) intact until every batch is accepted.
