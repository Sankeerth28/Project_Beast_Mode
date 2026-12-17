# Phase 7.1C — Stage C3.2B Warrior Mastercraft Refinement Report

**Status:** COMPLETE — PENDING VISUAL ACCEPTANCE (STOP GATE ACTIVE)  
**Art Direction:** 60% Obsidian Spartan · 25% Divine Guardian · 15% Bronze Titan  
**Helmet Configuration:** Approved Stage C3.1B Corinthian Helmet **ON by default** + modular `Helmet_*` hierarchy for **1-tap Helmet ON/OFF toggle**  
**Expenditure:** ₹0 (100% local Blender 4.2.9 LTS CPU, NumPy, ImageMagick, FFmpeg)  
**Guardrails Verified:** `app/` unmodified · No APK built · Remaining 29 ranks not started · Stage C3.1B helmet & Stage C3.2 baseline preserved untouched  

---

## 1. Executive Summary & Stop-Gate Status

Stage C3.2B completes a full anatomical, sculptural, material, rigging, and presentation overhaul of the **Level 3 Warrior** to bridge the quality gap identified between the Stage C3.2 prototype and the authoritative Stage C2 hybrid concept boards (`stage_c2_hybrid_warrior_turnaround_board.png` and `stage_c2_hybrid_warrior_details_board.png`).

All **3D assets**, **6 visual acceptance boards (Boards A–F)**, **3 animated Cycles previews (Turntable, Idle, Victory)**, and **3 technical audit sheets (Wireframe, Attachment/Clipping Audit, UV/Texture Inventory)** are generated directly from the actual `warrior_rank3_c3_2b.blend` 3D mesh and exported to Filament-compatible glTF 2.0 `.glb` bundles. Development is paused at the **Visual Acceptance Stop Gate** prior to any Android integration or rank expansion.

---

## 2. Authoritative Visual Comparison (C2 Concept vs C3.2 Prototype vs C3.2B Mastercraft)

Refer to `board_a_full_character_comparison.png` and `board_b_four_view_turnaround.png`:

| Aspect | Stage C3.2 Prototype | Stage C3.2B Mastercraft |
|---|---|---|
| **Silhouette & Stance** | Rigid near-A-pose leg stance; narrow shoulders | Heroic V-taper deltoids/traps, grounded contrapposto weight shift, boot soles locked at `z = 0.000` |
| **Cuirass & Relief** | Thin uniform shell with flat painted borders | Stepped pectoral plates, muscular abdominal segmentation, deep carved armhole rims, V-collar filigree, rear scapular plates + buckled X-straps |
| **Pauldrons & Waist** | Simple curved bands; flat-looking waist strips | 3-tier stepped overlapping pauldrons with engraved upper collar; buckled leather belt, convex pleated pteruges, 3-tier hip tassets |
| **Gauntlets & Boots** | Minimal cuff & smooth generic boot silhouette | Engraved vambrace filigree, dual buckled leather forearm straps, open-finger combat wraps, knuckle plates; anatomical knee cops, sculpted shin greaves, laced mythological boots |
| **Exposed Face & Head** | Flatter brow/jaw & rough ear-hair boundary | Sculpted brow ridge, upper/lower eyelids, angular Spartan jaw, anatomically masked skin ear, clean supra-auricular buzz-cut fade, subtle stubble |
| **Mobile GLB Efficiency** | `23.28 MiB` single GLB (`68` meshes) | `15.73 MiB` draw-call-consolidated Mobile GLB (`20` meshes, `49` primitives) + `32.74 MiB` Hero GLB + `75.4 KiB` decoupled Sanctuary GLB |

---

## 3. Armour Craftsmanship & Anatomical Sculpting Refinements

Implemented modularly across `scripts/ascension_character_3d_pipeline/c3_2b_warrior/`:

1. **Heroic Body & Exposed Spartan Face (`body_and_face_sculpt.py`, `warrior_materials.py`):**
   - Enhanced deltoid fullness, pectoral projection, lats, quadriceps/calf athletic definition, and shoulder-to-waist V-taper while keeping clean skinning topology (`26,756` tris body + `1,060` tris eyes).
   - Sculpted supraorbital brow, distinct upper/lower eyelids around forward-centered hazel-bronze eyes, defined nasal bridge, and strong angular jaw.
   - Painted 2048px skin/ORM/normal maps with exact coordinate masking around the ear pinna (`|x| > 0.0742`, `y = -0.041 ± 0.020`, `z = 1.696 ± 0.031`) to preserve clean skin ears and a sharp supra-auricular military buzz-cut hairline with subtle jawline stubble.
2. **Sculpted Muscle Cuirass & Back X-Straps (`chestplate_and_straps.py`):**
   - `Armour_Chestplate_Shell` (`8,640` tris) + `Armour_Chestplate_Trim` (`6,198` tris) with stepped pectoral/abdominal segments, raised antique-bronze filigree V-collar, lower-back extension (`z_bot_back = 1.060`) eliminating flank skin gaps, and `+9.5 mm` upper-outer pectoral dome clearance for extreme arm-raise poses.
   - `Armour_BackStraps` (`1,686` tris) featuring sculpted rear scapular plates and crossed buckled leather straps with zero collar/neck intersection.
3. **3-Tier Overlapping Pauldrons (`pauldrons.py`):**
   - Bilateral 3-lame cascading shoulder armour (`Armour_Pauldron_{L,R}_Lame0..2` + `Trim0..2`, `1,148` tris per lame) with antique-bronze engraved top collar trim and articulated deltoid-tracking weights.
4. **Engraved Gauntlets & Open-Finger Wraps (`gauntlets.py`):**
   - Sculpted obsidian vambrace with raised bronze scroll engraving (`Armour_Gauntlet_{L,R}_Trim`, `3,120` tris each), dual buckled leather forearm straps, protective knuckle plate (`756` tris each), and oiled-leather fingerless grip wraps (`640` tris each).
5. **Waist Belt, Convex Pteruges & 3-Tier Hip Tassets (`waist_armour.py`):**
   - Sculpted leather waist belt with cast bronze buckle hardware (`Armour_Waist_Belt` + `BeltHardware`, `4,412` tris combined), front & rear 3D convex pleated leather pteruges with bronze rivets/edge trim, and bilateral 3-tier stepped obsidian-and-bronze hip tassets (`Armour_HipTasset_{L,R}_Tier0..2` + `Trim0..2`).
6. **Knee Cops, Shin Greaves & Laced Combat Boots (`greaves_and_boots.py`):**
   - Separate articulated `Armour_KneeCop_{L,R}` (`860` tris + `636` tris trim each), smooth `88°`-span shin greaves (`Armour_Greave_{L,R}`, post-clearance Gaussian smoothing without border spikes), and multi-part leather combat boots (`Foot`, `Shaft`, `Straps`) with anterior strap tucking (`extra = 0.0012`) cleanly seated inside the greave shell.
7. **Preserved Stage C3.1B Corinthian Helmet (`build_warrior_c3_2b.py`):**
   - Imported directly from `assets_src/characters/stage_c3_1b_helmet/warrior_rank3_helmet_c3_1b.blend` across its 6 modular meshes (`Helmet_ObsidianShell`, `Helmet_BronzeTrim`, `Helmet_DoubleChevron`, `Helmet_LaurelBranches`, `Helmet_CrestHolder`, `Helmet_HorsehairCrest`) totaling `40,540` tris with `MASK` alpha horsehair crest.

---

## 4. Rigging, Poses, Grounding & Animation Audit

Refer to `board_e_pose_and_deformation.png` and animated previews (`idle`, `victory`, `turntable`):

- **Skeleton:** `53`-bone `WarriorRig` supporting full-body motion, natural finger curls, and dedicated hip-tasset / pteruges / pauldron articulation.
- **Foot Grounding:** Pelvis root elevation dynamically grounded so boot soles rest flush on the Sanctuary pedestal plane (`z = 0.000`) across poses without floating or floor sinking.
- **9 Exported glTF Animations (`407,736 B` / `398.2 KiB`):**
  - `entry_intro`, `idle_breathing`, `idle_heroic_shift`, `meditation_recovery`, `pr_achievement`, `protective_stance`, `rank_evolution`, `training_prep`, `victory_celebration`.
- **Rank 3 Silhouette Guardrails Enforced:** `0` capes, `0` crowns, `0` aura rings.

---

## 5. Ascension Sanctuary Environment & Headless Renderer Disclosure

- **Decoupled Architecture:** The Sanctuary (`ascension_sanctuary_c3_2b.glb`, `75.4 KiB` / `77,096 B`) is built and exported separately from the character GLB (`sanctuary_environment.py`). It includes the carved obsidian octagonal pedestal, fluted columns with antique bronze bases/capitals, concentric bronze medallion floor rings, and golden sanctuary directional/key/rim lighting setup.
- **Filament 1.56.0 Lighting Parity Note:** The Sanctuary key, fill, and warm rim lights are authored to mirror Filament's runtime directional + IBL lighting rig for the Ascension Chamber without baking environment geometry into every character rank asset.
- **Headless Container Rendering Limitation (Transparent Disclosure):** `BLENDER_EEVEE_NEXT` fails in this headless Linux container with exit code `134` (`Couldn't open libEGL.so.1`). Accordingly, all visual boards and animation previews are genuine 3D renders executed with **Cycles CPU + OIDN Denoising + AgX (`AgX - Medium High Contrast`, `exposure = 0.14`)**. On Android devices, Google Filament 1.56.0 renders the exact glTF PBR textures and tangent-space normal maps natively in real time.

---

## 6. GLB Byte Breakdown, Draw-Call Optimization & Filament 1.56.0 Audit

All figures below are verified from `/assets_src/characters/stage_c3_2b_warrior/warrior_c3_2b_stats.json`:

| Metric | Hero GLB (`warrior_rank3_c3_2b_hero.glb`) | Mobile GLB (`warrior_rank3_c3_2b_mobile.glb`) | Sanctuary GLB (`ascension_sanctuary_c3_2b.glb`) |
|---|---|---|---|
| **Total File Size** | `34,330,776 B` (**32.74 MiB**) | `16,490,184 B` (**15.73 MiB**) | `77,096 B` (**75.4 KiB**) |
| **JSON Chunk** | `469,308 B` | `397,916 B` | — |
| **Images Chunk (22 PNGs)** | `23,182,190 B` (`22.11 MiB`, 2048px skin / 1024px armor) | `5,390,616 B` (`5.14 MiB`, 1024px skin / 512px armor) | Procedural/material only |
| **Animations Chunk (9 clips)** | `407,736 B` (`398.2 KiB`) | `407,736 B` (`398.2 KiB`) | Static |
| **Geometry & Skins Chunk** | `10,271,514 B` (`9.80 MiB`) | `10,293,888 B` (`9.82 MiB`) | — |
| **Exported Meshes / Primitives** | `64` meshes / `104` primitives | `20` meshes / `49` primitives | Standalone environment |
| **Triangles / glTF Vertices** | `154,760` tris / `148,276` verts (`79,488` Blender verts) | `154,760` tris / `148,276` verts | Lightweight architectural geometry |
| **Skeleton Joints** | `53` | `53` | — |
| **Normals & Tangents** | `100%` present | `100%` present | — |
| **glTF Extensions Required** | `[]` (`KHR_materials_specular` in `extensionsUsed`) | `[]` (`KHR_materials_specular` in `extensionsUsed`) | `[]` |
| **WebP Used** | `false` (`image/png` only) | `false` (`image/png` only) | `false` |
| **Filament 1.56.0 Compatible** | `true` | `true` | `true` |

### Mobile Draw-Call Consolidation & Modular Helmet Toggle
- `warrior_rank3_c3_2b_mobile.glb` consolidates non-helmet armour sub-meshes from `64` objects (`104` primitives) down to **`20` meshes (`49` primitives)** while keeping all **`6` `Helmet_*` nodes** independently toggleable for 1-tap Helmet ON/OFF customization and downscaling textures to 1024px (skin) / 512px (armour/cloth) RGB PNGs (cutting image payload by **76.7%**, from `22.11 MiB` to `5.14 MiB`).

---

## 7. 30-Rank Modular Asset Reuse Architecture

From `modular_30_rank_projection` in `warrior_c3_2b_stats.json`:

| Projection Metric | Size / Impact |
|---|---|
| Naive Stage C3.2 duplication (`30` full monolithic GLBs × `23.28 MiB`) | `698.40 MiB` |
| Shared Base (`warrior_body`, `warrior_eyes`, `warrior_trousers`, 53-bone rig, 9 animations, skin/cloth textures) | `7.82 MiB` (stored once) |
| Average Per-Rank Modular Equipment Delta (rank-specific armour/helmet geometry & material swaps) | `7.91 MiB` / rank |
| **Projected 30-Rank Total Footprint** (`7.82 + 30 × 7.91 MiB`) | **`245.12 MiB`** (**64.9% storage savings**) |

---

## 8. Licensing, Provenance & Zero-Cost Compliance

- **Total Financial Cost:** **₹0** (zero paid APIs, zero paid GPU credits, zero commercial asset packs).
- **Toolchain Licenses:** Blender 4.2.9 LTS (GPLv3 tooling; outputs owned by project), Python / NumPy (BSD), ImageMagick (ImageMagick License), FFmpeg (LGPL/GPL CLI).
- **Asset Lineage:**
  - Base anatomical topology lineage from Apache 2.0 MakeHuman (`v2.4.2-beta` / Anatomy 2.0 preserved).
  - Corinthian helmet from approved Stage C3.1B (`warrior_rank3_helmet_c3_1b.blend`, MIT TripoSR-seeded + procedural Blender retopology/PBR).
  - All Stage C3.2B armour meshes, Sanctuary environment, 22 PBR texture maps, skinning, and 9 animations generated procedurally in-repo with clean original provenance.

---

## 9. Complete Deliverable File Paths

### 3D Master Sources, GLBs & Audit Telemetry (`/assets_src/characters/stage_c3_2b_warrior/`)
- Master Blender Scene: `/assets_src/characters/stage_c3_2b_warrior/warrior_rank3_c3_2b.blend`
- Hero Quality GLB (`32.74 MiB`): `/assets_src/characters/stage_c3_2b_warrior/warrior_rank3_c3_2b_hero.glb`
- Mobile Optimized GLB (`15.73 MiB`): `/assets_src/characters/stage_c3_2b_warrior/warrior_rank3_c3_2b_mobile.glb`
- Sanctuary Blender Scene: `/assets_src/characters/stage_c3_2b_warrior/ascension_sanctuary_c3_2b.blend`
- Sanctuary Environment GLB (`75.4 KiB`): `/assets_src/characters/stage_c3_2b_warrior/ascension_sanctuary_c3_2b.glb`
- Exact Audit & Byte Stats JSON: `/assets_src/characters/stage_c3_2b_warrior/warrior_c3_2b_stats.json`

### Visual Acceptance Boards A–F, Animations & Audit Sheets (`/docs/concepts/phase_7_1c/stage_c3_2b_warrior/`)
- Board A (Comparison): `/docs/concepts/phase_7_1c/stage_c3_2b_warrior/board_a_full_character_comparison.png`
- Board B (4-View Turnaround): `/docs/concepts/phase_7_1c/stage_c3_2b_warrior/board_b_four_view_turnaround.png`
- Board C (Armour Craftsmanship): `/docs/concepts/phase_7_1c/stage_c3_2b_warrior/board_c_armour_craftsmanship.png`
- Board D (Face & Helmet ON/OFF): `/docs/concepts/phase_7_1c/stage_c3_2b_warrior/board_d_face_and_helmet.png`
- Board E (Pose & Deformation): `/docs/concepts/phase_7_1c/stage_c3_2b_warrior/board_e_pose_and_deformation.png`
- Board F (Sanctuary Presentation): `/docs/concepts/phase_7_1c/stage_c3_2b_warrior/board_f_cinematic_sanctuary.png`
- 360° Turntable: `/docs/concepts/phase_7_1c/stage_c3_2b_warrior/warrior_rank3_c3_2b_turntable.gif` | `.mp4` | `_filmstrip.png`
- Idle Breathing Animation: `/docs/concepts/phase_7_1c/stage_c3_2b_warrior/warrior_rank3_c3_2b_idle.gif` | `.mp4` | `_filmstrip.png`
- Victory Salute Animation: `/docs/concepts/phase_7_1c/stage_c3_2b_warrior/warrior_rank3_c3_2b_victory.gif` | `.mp4` | `_filmstrip.png`
- Actual Mesh Wireframe: `/docs/concepts/phase_7_1c/stage_c3_2b_warrior/actual_mesh_wireframe.png`
- Attachment & Clipping Audit: `/docs/concepts/phase_7_1c/stage_c3_2b_warrior/attachment_and_clipping_audit.png`
- UV & Texture Inventory: `/docs/concepts/phase_7_1c/stage_c3_2b_warrior/uv_and_texture_inventory.png`

### Pipeline Scripts (`/scripts/ascension_character_3d_pipeline/c3_2b_warrior/`)
- `build_warrior_c3_2b.py`, `body_and_face_sculpt.py`, `armour_sculpt_utils.py`, `chestplate_and_straps.py`, `pauldrons.py`, `gauntlets.py`, `waist_armour.py`, `greaves_and_boots.py`, `warrior_materials.py`, `refine_animations.py`, `sanctuary_environment.py`, `render_warrior_c3_2b_boards.py`

---

## 10. Honest Clearance Audit & Remaining Edge Notes

Evaluated across `16` sampled keyframes (`rest`, `idle_breathing`, `protective_stance`, `victory_celebration`, `training_prep`, `pr_achievement`) in `warrior_c3_2b_stats.json`:

- **`head_vs_helmet`:** **`0` breaches** across all `16` sampled keyframes (clean head-to-Corinthian-shell clearance with Helmet ON and clean scalp/ears with Helmet OFF).
- **`trousers_vs_tassets`:** **`0` breaches** in `rest`, `idle_breathing`, `victory_celebration`, and `pr_achievement`. Under deep thigh elevation (`protective_stance` `f17/f32/f48` and `training_prep` `f16/f30/f45`), the BVH proximity probe logs `1–21` sub-surface vertex contacts along the inner tasset hinge boundary; visually inspected in `audit_02_stance_tasset_boot.png` with zero exterior cloth poke-through on the outer obsidian tasset shell.
- **`torso_vs_cuirass`:** The BVH probe logs `38–71` interior contact points where the cuirass inner lining and lower belt collar seat flush against the ribcage/back skin; visually verified in `audit_01_victory_armpit.png`, `e_05_victory.png`, and `c_06_back_straps.png` with **zero visible skin poke-through** around the upper-outer pectoral dome, carved armholes, and rear flanks during the `105°` Victory arm raise.
- **Armhole Rim Proximity:** Because the Victory celebration lifts the arms to `105°` while maintaining a close-fitted anatomical cuirass silhouette, the outer pectoral rim maintains ~`9.5 mm` positive clearance over the deltoid/pec transition rather than a loose barrel gap—intentionally prioritized for authentic Spartan cuirass fit.
- **Next Gate:** Awaiting user visual approval of Boards A–F, animated previews, and technical audit sheets before touching `app/` or scaling modular equipment to the remaining 29 Ascension ranks.
