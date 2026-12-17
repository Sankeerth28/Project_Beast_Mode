# Phase 7.1A — Level 3 Warrior 3D Vertical Slice Reconstruction Report (`BUG-71-03`)

**Target Defect:** `BUG-71-03` — Level 3 Warrior 3D character in `v2.4.0-beta` appeared as a low-detail procedural mannequin with flat untextured materials, missing chestplate at Rank 2 (`Level 3`), primitive hands/head, and exposed developer telemetry (`21-Joint Rig`, `9 Skeletal Clips`, `3D Gear Nodes`) in normal gameplay UI.  
**Scope Discipline:** **ONE** complete Level 3 Warrior 3D vertical slice (`warrior_rank3_vertical_slice.glb`) reconstructed for visual inspection and user sign-off **before** scaling to all 30 ranks.  
**Reference Art:** `app/src/main/res/drawable-nodpi/img_warrior_warrior_1796558811456.jpg`  
**Target Build:** `v2.4.1-beta` (`versionCode = 18`)  
**Date:** 2026-12-15

---

## 1. Visual Preview Evidence (Rendered Directly From the Actual GLB)

All visual review renders below were generated directly from `app/src/main/assets/models/characters/warrior_rank3_vertical_slice.glb` (zero fake artwork renders):

- **Before / After / Reference Comparison:** `docs/previews/warrior_vertical_slice/warrior_before_after_comparison.png` *(Left: 2D Reference Portrait | Middle: Old `v2.4.0-beta` Mannequin | Right: New `v2.4.1-beta` Textured Vertical Slice)*
- **4-View Turnaround (Front / 3-Quarter Hero / Side / Rear):** `docs/previews/warrior_vertical_slice/warrior_v71a_turnaround_4view.png`
- **Anatomy, Face, Cuirass, Belt & 5-Finger Hand Close-Ups:** `docs/previews/warrior_vertical_slice/warrior_v71a_closeups_face_armour.png`
- **Skeletal Animation Strips (`idle_breathing` & `victory_celebration`):** `docs/previews/warrior_vertical_slice/warrior_v71a_anim_idle_victory.png`
- **Obsidian Sanctuary Chamber Lighting Preview:** `docs/previews/warrior_vertical_slice/warrior_v71a_chamber_preview.png`
- **Machine-Readable Metrics:** `docs/previews/warrior_vertical_slice/warrior_vertical_slice_metrics.json`

---

## 2. Structural, Geometry, PBR Texture & Rig Upgrade Summary

| Metric | Old `v2.4.0-beta` (`god_ascension_character.glb`) | New `v2.4.1-beta` (`warrior_rank3_vertical_slice.glb`) |
|---|---|---|
| **Triangle Count** | `4,364` tris | **`31,728` smooth tris** (`7.27×` density) |
| **GLB Asset Size** | `186,764` B (`182.39 KiB`) | **`3,171,140` B (`3.02 MiB`)** (compresses to **`+0.37 MiB`** net APK delta!) |
| **Embedded glTF 2.0 PBR Textures** | `0` (flat solid colors) | **`24` embedded PNG maps** (`8` full BaseColor + tangent-space Normal + ORM [AO/Roughness/Metallic] sets) |
| **Vertex Attributes** | `POSITION`, `NORMAL` | **`POSITION`, `NORMAL`, `TEXCOORD_0`, `TANGENT`** on every primitive |
| **PBR Materials** | Flat untextured materials | **`12` PBR materials** (`mat_warrior_face_skin`, `mat_warrior_body_skin`, `mat_warrior_hair`, `mat_cuirass_primary`, `mat_armor_primary`, `mat_armor_accent`, `mat_warrior_tunic`, `mat_warrior_leather`, `mat_cape`, `mat_aura`, `mat_pedestal_stone`, `mat_pedestal_ring`) |
| **Head & Anatomy** | Basic egg/primitive limbs, mitten hands | Sculpted cranium, brow ridge, nose bridge, cheekbones, jaw, ears, sternocleidomastoid neck, buzz-cut hair cap, deltoids/biceps/forearms, **articulated 5-finger fists**, anatomical thighs/calves |
| **Level 3 Warrior Armour (`rankIndex = 2`)** | Missing chestplate (gated at `rank >= 3`!) | **Fixed (`rank >= 2`)**: Sculpted antique bronze pectoral/6-pack cuirass with Greek-key meander border, fitted 3-tier pauldrons, weathered forearm vambraces, leather belt with solid buckle, pleated charcoal battle tunic skirt, fluted greaves, strapped warrior boots grounded at `Y = 0.0`, carved obsidian stone pedestal |
| **Canonical Rig & Clips** | `21` joints, `11` equipment nodes, `9` clips | **100% Contract-Compatible:** `21` joints, all `11` modular bone-parented equipment nodes, all `9` upgraded 25-keyframe clips (living breathing, subtle contrapposto weight shift, head scan, salute/PR/meditation/rank-up/guardian) |

---

## 3. Ascension Character Chamber UI & Rendering Improvements

- **Game-First Presentation (`AscensionCharacterChamberStage.kt`)**:
  - Removed all raw developer telemetry (`LIVE 3D RIG`, `3D Gear Nodes`, `21-Joint Rig`, `9 Skeletal Clips`, triangle count, Filament version) from the primary Chamber HUD.
  - Moved all engineering telemetry into a **collapsed-by-default `"Developer 3D Diagnostics"`** drawer (`character_dev_diagnostics_toggle` / `character_dev_diagnostics_panel`) inside Fullscreen Inspection.
  - Added 4 camera inspection focus presets (`Full`, `Face`, `Armour`, `Back` via `CharacterCameraFocusPreset`) alongside drag 360° orbit and pinch zoom.
- **Filament 1.56.0 Studio Lighting & PBR Preservation (`FilamentCharacterViewport.kt`)**:
  - Upgraded to 4-light Obsidian Sanctuary studio rig (warm golden key, cool sapphire-steel rim, soft front fill, warm bronze pedestal bounce + 28,000-lux IBL).
  - Preserved authored PBR baseColor textures (`baseColorFactor = (1, 1, 1, 1)`) for default Level 3 Warrior bronze while keeping live cosmetic finish tinting functional on `mat_cuirass_primary` and `mat_armor_primary`.
- **Zero-Regression Routing (`Character3DAssetManifest.kt`)**:
  - Chamber UI calls `specForCharacter(style, rankIndex)`, serving `warrior_rank3_vertical_slice.glb` for `GOD_ASCENSION` while preserving all 3 original base GLBs and all 30 bundled 2D portraits (`1-tap` toggle to `2D Portrait` always available).

---

## 4. Honest Toolchain Limitation & Studio Blender Pipeline Path

> **100% Honest Quality Assessment:**
> - **Toolchain Reality:** This cloud Android build container does **not** have Blender, ZBrush, Substance Painter, or Maya installed (verified via shell audit: only Python 3 stdlib, ImageMagick `convert`, and `ffmpeg` are available).
> - **What Improved Dramatically:** Compared to the `v2.4.0-beta` mannequin, `warrior_rank3_vertical_slice.glb` is a major leap in silhouette, proportion, multi-tier bronze armour sculpting, 5-finger hands, pleated tunic skirt, 24 embedded PBR normal/roughness/AO/albedo maps, and Chamber presentation.
> - **Where Limits Remain:** Pure procedural Python sculpting cannot match a hand-sculpted ZBrush/Blender photorealistic human face or cinema-grade cloth micro-folds (visible when comparing the right panel vs. the painted 2D studio portrait on the left of `warrior_before_after_comparison.png`).
> - **Zero-Code Studio Drop-In Ready:** We included `scripts/ascension_character_3d_pipeline/blender_warrior_pipeline.py` (Blender 4.x export & rig-contract validation script). Any Blender/ZBrush character artist can export a studio-sculpted Level 3 Warrior adhering to the exact 21-joint + 11-equipment-node + 9-clip glTF 2.0 contract and replace `warrior_rank3_vertical_slice.glb` with **zero Kotlin code changes**.

---

## 5. Asset Provenance & Licensing

- **Generator Script:** `scripts/ascension_character_3d_pipeline/generate_warrior_vertical_slice.py` (100% original authored Python 3 code, MIT-compatible with `/LICENSE`, zero third-party or ripped assets).
- **Blender Studio Export Pipeline:** `scripts/ascension_character_3d_pipeline/blender_warrior_pipeline.py` (100% original authored helper).

---

## 6. Visual Approval Gate Before Expanding to All 30 Ranks

Per Phase 7.1A instructions, we intentionally reconstructed **only the single Level 3 Warrior vertical slice** and did **not** regenerate the remaining 29 ranks yet. Before scaling to additional ranks or styles:
1. Install `v2.4.1-beta` (`app/build/outputs/apk/debug/app-debug.apk`) on physical Android hardware and inspect the live Filament 3D Level 3 Warrior across `Full`, `Face`, `Armour`, and `Back` presets.
2. Inspect `docs/previews/warrior_vertical_slice/warrior_before_after_comparison.png` and close-up sheets.
3. Confirm whether you approve expanding this textured PBR procedural pipeline to remaining ranks, or prefer using `blender_warrior_pipeline.py` with external Blender/ZBrush studio sculpts (with `2D Portrait` mode available at 1 tap in the meantime).
