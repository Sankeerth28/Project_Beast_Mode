# PROJECT BEAST MODE — ASCENSION 4.0
## Phase 7.1B — Professional Character Art Pipeline Report (`v2.4.2-beta`, `versionCode = 19`)

**Date:** 2026-12-15  
**Scope:** Replace primitive Python-procedural character generation with a real **Blender 4.2.9 LTS + CC0 MakeHuman `hm08` Anatomical Base Mesh + Photo-Scanned Poly Haven PBR** character art pipeline, delivering **ONE** studio-grade **Level 3 Warrior** vertical slice for user visual approval before touching the remaining 29 rank/style configurations.

---

## 1. Executive Summary & Formal Rejection Root Cause

After physical-device testing of `v2.4.1-beta`, the previous Python-procedural Level 3 Warrior (`31,728` triangles, `24` procedural PNGs, `21` joints) was formally rejected because procedural primitives (ellipsoids, swept tubes, and mathematically drawn face features) cannot achieve believable human cranial/facial anatomy, natural shoulder/deltoid silhouette, realistic cloth/armour layering, or organic skin/metal micro-surface quality.

**Phase 7.1B fundamentally replaces that pipeline:**
1. **Real 3D DCC Toolchain:** Installed headless **Blender 4.2.9 LTS** (with Cycles raytracer & native glTF 2.0 MikkTSpace exporter) in the build container.
2. **Real Anatomical Human Base Mesh (CC0 1.0):** Built directly on MakeHuman / MPFB2 `hm08` (`13,380` artist-authored anatomical quads with real facial edge loops, brow ridge, nose bridge, lips, ears, collarbone, ribcage, deltoids, forearms, 5-finger hands, legs, and feet) + MakeHuman high-poly articulated eyes (`brown_eye.png`) + MakeHuman 53-bone Game Engine Rig (`rig.game_engine.json` + exact anatomical vertex weights `weights.game_engine.json`).
3. **Photo-Scanned PBR Materials (CC0 1.0):** Authored Principled BSDF materials driven by Poly Haven CC0 1.0 photo-scanned PBR maps (`metal_plate_02` for antique forged bronze cuirass/pauldrons/vambraces/greaves, `brown_leather` for under-vest/straps/boots/gloves, `cotton_jersey` for dark charcoal battle tunic/undershirt/trousers/cloak, and `castle_wall_slates` for carved Obsidian Sanctuary stone plinth), paired with custom `1024×1024` Mediterranean/South-Asian skin albedo/normal/roughness maps using real MakeHuman anatomical UV masks (`mpfb_lips.jpg`, `mpfb_eyelids.jpg`, `mpfb_ears.jpg`) and seeded stochastic 3-day stubble + feathered brows.
4. **Iterative Artistic Visual QA (4 Cycles Passes):** Every build pass was rendered directly from the **exported `.glb`** via Cycles raytracing and visually inspected across 10 views to catch and eliminate collar clipping, jagged necklines, opaque cornea shells, exposed toes, rear skirt shelves, synthetic brow stripes, and victory arm-to-torso intersections.
5. **Obsidian Sanctuary Chamber & Section 12 Default Presentation Policy:** Upgraded `FilamentCharacterViewport.kt` with ACES filmic `ColorGrading`, warm golden key + obsidian-steel rim + gilded pedestal bounce lighting, and gated unupgraded character styles (`GODDESS_ASCENSION`, `NEUTRAL_WARRIOR`) to default to their preserved high-quality **2D Studio Portraits** rather than displaying unfinished legacy procedural mannequins.

---

## 2. Container 3D Toolchain Feasibility & Licensing Audit (100% CC0 / MIT Safe)

Zero GPL code, zero unlicensed meshes, and zero runtime external downloads are included in the repository or APK.

| Component | Source / Provenance | License | Shipped in Repo / APK? |
|---|---|---|---|
| **Blender 4.2.9 LTS** | Official Blender Foundation Linux x64 binary (used offline during build in `/tmp/blender_env/`) | Tool output is unrestricted | Build-time tool only (not bundled in APK) |
| **Human Base Mesh (`hm08`) & Morphs** | MakeHuman / MPFB2 `data/3dobjs/base.obj`, `targets/` | **CC0 1.0 Public Domain** | Baked geometry in `.blend` & `.glb` |
| **Anatomical Eyes & Iris (`brown_eye.png`)** | MakeHuman / MPFB2 `data/eyes/high-poly/` | **CC0 1.0 Public Domain** | Baked geometry + color-graded iris JPEG in `.glb` |
| **53-Bone Game Engine Rig & Weights** | MakeHuman / MPFB2 `data/rigs/standard/rig.game_engine.json` & `weights.game_engine.json` | **CC0 1.0 Public Domain** | Exported armature & skinning in `.blend` & `.glb` |
| **Facial UV Masks (`lips`, `eyelids`, `ears`)** | MakeHuman / MPFB2 `data/skins/default/` | **CC0 1.0 Public Domain** | Used offline to composite `1024×1024` skin PBR maps |
| **Metal Plate PBR (`metal_plate_02`)** | Poly Haven (`dl.polyhaven.org`) | **CC0 1.0 Public Domain** | Pre-tinted & embedded as 512×512 PBR JPEGs in `.glb` |
| **Leather PBR (`brown_leather`)** | Poly Haven (`dl.polyhaven.org`) | **CC0 1.0 Public Domain** | Pre-tinted & embedded as 512×512 PBR JPEGs in `.glb` |
| **Fabric PBR (`cotton_jersey`)** | Poly Haven (`dl.polyhaven.org`) | **CC0 1.0 Public Domain** | Pre-tinted & embedded as 512×512 PBR JPEGs in `.glb` |
| **Obsidian Stone PBR (`castle_wall_slates`)** | Poly Haven (`dl.polyhaven.org`) | **CC0 1.0 Public Domain** | Pre-tinted & embedded as 512×512 PBR JPEGs in `.glb` |
| **Pipeline & App Source Code** | Authored in-repo by Sankerth (`@Sankeerth28`) | **MIT License** (`/LICENSE`) | Repo + APK |

---

## 3. Delivered Level 3 Warrior Vertical Slice Metrics

| Metric | Rejected `v2.4.1-beta` Procedural GLB | **New `v2.4.2-beta` Blender + CC0 GLB** |
|---|---|---|
| Production GLB Asset | `warrior_rank3_vertical_slice.glb` | `app/src/main/assets/models/characters/warrior_rank3_vertical_slice.glb` |
| Editable Source File | None (pure Python script only) | `assets_src/characters/warrior_rank3_source.blend` (`12,239,253` bytes, packed & compressed) |
| Build Pipeline Script | `generate_warrior_vertical_slice.py` | `scripts/ascension_character_3d_pipeline/build_warrior_blender.py` |
| Preview Renderer Script | OpenGL/Matplotlib software plot | `scripts/ascension_character_3d_pipeline/render_warrior_cycles_previews.py` (Cycles raytracer directly from `.glb`) |
| File Size | `3,171,140` bytes (`3.02 MiB`) | **`5,034,140` bytes (`4.80 MiB`)** |
| Triangle Count | `31,728` | **`73,812`** (smooth anatomical quads/tris) |
| Skeleton Rig | `21` custom Python joints | **`53`-bone MakeHuman Game Engine Rig** (full articulated spine, clavicles, limbs, and 5-finger hands) |
| Modular Equipment Nodes | `11` (`equip_*`) | **`11` (`equip_*`)** — 100% backward-compatible with live Filament rank/cosmetic toggles |
| Animation Clips | `9` clips | **`9` clips** (exact order `0..8`: `idle_breathing`, `idle_heroic_shift`, `entry_intro`, `training_prep`, `victory_celebration`, `pr_achievement`, `meditation_recovery`, `rank_evolution`, `protective_stance`) |
| PBR Materials | `14` procedural materials | **`13` Principled BSDF materials** (`mat_warrior_skin`, `mat_warrior_eyes`, `mat_warrior_hair`, `mat_cuirass_primary`, `mat_armor_primary`, `mat_armor_accent`, `mat_warrior_leather`, `mat_warrior_tunic`, `mat_warrior_meander`, `mat_pedestal_stone`, `mat_pedestal_ring`, `mat_cape`, `mat_aura`) |
| Embedded PBR Images | `24` procedural PNGs | **`29` embedded JPEG images** (`image/jpeg`, Q85, `30` glTF texture bindings, zero external URIs) |
| Vertex Attributes & Tangents | Custom tangents | **100% `POSITION`, `NORMAL`, `TEXCOORD_0`, `TANGENT`** (0 missing primitives, 0 MikkTSpace errors) |

---

## 4. Visual Acceptance Preview Gallery (Cycles Raytraced Directly From Delivered `.glb`)

All previews in `docs/previews/warrior_phase71b/` were rendered by importing the **actual delivered `app/src/main/assets/models/characters/warrior_rank3_vertical_slice.glb`** into a fresh Blender Cycles scene (no cheating with unexported high-poly modifiers):

| Preview Artifact | Path | Purpose |
|---|---|---|
| **Front Hero** | `docs/previews/warrior_phase71b/warrior_front.png` | Full-body silhouette, proportions, V-neck bronze cuirass, tunic & Greek-key meander hem, greaves, combat boots, obsidian plinth |
| **Three-Quarter Hero** | `docs/previews/warrior_phase71b/warrior_three_quarter.png` | Primary Ascension Chamber presentation angle matching reference `img_warrior_warrior_1796558811456.jpg` |
| **Side Profile** | `docs/previews/warrior_phase71b/warrior_side.png` | Cranial/jaw profile, 3-tier pauldron layering, forearm vambrace, tunic drape, knee poleyn & calf greave contour |
| **Rear View** | `docs/previews/warrior_phase71b/warrior_rear.png` | Continuous 360° hip-fitted tunic skirt + meander trim, back cuirass lacing/straps, shoulder blade coverage |
| **Face Close-Up** | `docs/previews/warrior_phase71b/warrior_face_closeup.png` | Anatomical `hm08` face, dark espresso-umber eyes, feathered brows, natural MakeHuman lip tone, stochastic 3-day stubble, buzz-cut hairline |
| **Armour Close-Up** | `docs/previews/warrior_phase71b/warrior_armour_closeup.png` | Antique satin bronze V-neck pectoral & 6-panel ab relief, dark leather under-vest, ribbed shoulder straps, belt buckle & hanging strap |
| **Obsidian Sanctuary Chamber Hero** | `docs/previews/warrior_phase71b/warrior_chamber_hero.png` | Architectural dark obsidian chamber backdrop, carved plinth, warm gold key + steel rim + pedestal bounce |
| **Idle Breathing Animation Strip** | `docs/previews/warrior_phase71b/warrior_anim_idle_strip.png` | 4-frame chest expansion, relaxed shoulder sway & natural weight balance |
| **Victory Celebration Animation Strip** | `docs/previews/warrior_phase71b/warrior_anim_victory_strip.png` | 4-frame raised double-arm heroic salute with clean zero-clipping shoulder articulation |
| **Before-and-After Comparison** | `docs/previews/warrior_phase71b/warrior_before_after_comparison.png` | Direct side-by-side comparison: Rejected `v2.4.1-beta` procedural model vs. Phase 7.1B Blender + CC0 Warrior |

---

## 5. Obsidian Sanctuary Chamber & Section 12 Default Presentation Policy

1. **Filament 1.56.0 Obsidian Sanctuary Lighting & Tone Mapping (`FilamentCharacterViewport.kt`):**
   - Added filmic ACES `ColorGrading` (`ColorGrading.ToneMapping.ACES_LEGACY`, contrast `1.06`, saturation `1.03`) attached to `view.colorGrading` and deterministically destroyed in `disposeSynchronously()`.
   - Deepened skybox to Obsidian Sanctuary tone (`0.018, 0.020, 0.028`) paired with warm-obsidian IBL (`26,000` lux), warm antique-gold key light (`122,000` lux), cool obsidian-steel rim (`68,000` lux), controlled front-left fill (`32,000` lux), and gilded pedestal ground bounce (`24,000` lux).
   - Preserved all photo-scanned CC0 PBR texture sets at `1.0` neutral multiplier on the default Level 3 Warrior appearance while keeping live rank/cosmetic overrides functional.
2. **Section 12 Default Presentation Policy (`Character3DAssetManifest.kt` & `AscensionCharacterChamberStage.kt`):**
   - Added `Character3DAssetManifest.hasApprovedProfessional3DAsset(style)` returning `true` **only** for `GOD_ASCENSION` (backed by the Phase 7.1B Blender + CC0 vertical slice).
   - Unupgraded character styles (`GODDESS_ASCENSION`, `NEUTRAL_WARRIOR`) now **default to their preserved high-quality 2D Studio Portraits** across both the main Ascension Chamber and Fullscreen Inspection Dialog instead of displaying older procedural mannequins.
   - All **30 bundled 2D portraits** remain untouched with 1-tap `2D Portrait` switching and automatic fallback in Performance Mode, Reduced Motion, or non-OpenGL ES 3.0 environments.

---

## 6. External Artist Asset Import & Standalone Validation Workflow

`scripts/ascension_character_3d_pipeline/blender_warrior_pipeline.py` now supports both headless Blender export and standalone zero-dependency Python validation for external artist-authored GLBs (Blender, ZBrush, Substance Painter, or licensed studio kits):

```bash
# 1. Validate any exported or external GLB against Filament 1.56.0 contract
python3 scripts/ascension_character_3d_pipeline/blender_warrior_pipeline.py \
    --validate-glb app/src/main/assets/models/characters/warrior_rank3_vertical_slice.glb

# 2. Export & validate from an edited .blend file via headless Blender 4.2 LTS
blender --background --python scripts/ascension_character_3d_pipeline/blender_warrior_pipeline.py -- \
    --source-blend assets_src/characters/warrior_rank3_source.blend \
    --out-glb app/src/main/assets/models/characters/warrior_rank3_vertical_slice.glb
```

Verified validator output on the delivered asset:
```json
{
  "status": "VALID",
  "path": "app/src/main/assets/models/characters/warrior_rank3_vertical_slice.glb",
  "fileSizeBytes": 5034140,
  "fileSizeMiB": 4.8,
  "triangleCount": 73812,
  "nodeCount": 69,
  "jointCount": 53,
  "rigProfile": "MakeHuman Game Engine Rig",
  "animationCount": 9,
  "materialCount": 13,
  "embeddedImageCount": 29,
  "imageMimeTypes": ["image/jpeg"],
  "equipmentNodesVerified": 11
}
```

---

## 7. Automated Verification, APK Size Analysis & Honest Hardware QA Disclosure

| Verification Gate | Command / Tool | Verified Result |
|---|---|---|
| Platform Compilation | `compile_applet` | **BUILD SUCCEEDED** |
| Unit & Robolectric Tests | `./gradlew :app:testDebugUnitTest --no-daemon` | **304 / 304 PASS** across **48 suites** (`0` failures, `0` errors, `0` skipped) |
| Android Lint | `./gradlew :app:lintDebug --no-daemon` | **0 errors**, **191 warnings** |
| Debug Beta APK | `./gradlew :app:assembleDebug --no-daemon` | **140.67 MiB** (`147,505,105` bytes; **`-0.37 MiB`** vs `v2.4.1-beta`'s `141.04 MiB` thanks to JPEG PBR compression) |
| APK SHA-256 | `exports/app-debug_v2.4.2-beta_Phase71B.apk.sha256` | `dec492304bf0468af352c9671e70d094c21b16a58ebe5661f207b89986f03e1b` |
| Signing Cert SHA-256 | `apksigner verify --print-certs` | `85:33:9C:70:BC:B3:D3:A8:78:2C:0B:2B:69:11:85:9A:2D:A0:63:5A:B3:2D:FE:4B:56:9C:ED:2D:5E:10:F4:72` (**IDENTICAL**) |
| Preserved Checkpoint | `exports/Project_Beast_Mode_v2.4.1-beta_Phase71A_source.zip` | Untouched (`v2.4.0-beta` and `v2.4.1-beta` checkpoints preserved) |

> **Honest Physical-Device Hardware Notice:** Real-time Filament 1.56.0 GPU rendering, frame pacing, thermal/memory footprint, and ACES color appearance of the 73,812-triangle Level 3 Warrior on physical Android hardware have **not** yet been tested in this headless container. Please install `v2.4.2-beta` (`app/build/outputs/apk/debug/app-debug.apk`) and inspect both the Cycles previews (`docs/previews/warrior_phase71b/`) and live device rendering before approving expansion to the remaining 29 rank/style configurations.
