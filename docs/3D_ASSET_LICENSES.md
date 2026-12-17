# 3D Asset Provenance & Licenses

**Release Checkpoint:** `v2.4.3-beta` (`versionCode = 20`)

---

## 1. Stage C4 Warrior Mastercraft & Sanctuary Environment (`god_ascension`, Level 3 Warrior)

- **Hero Mobile Character GLB:** `app/src/main/assets/models/characters/warrior_rank3_c3_2b_mobile.glb` (`16,490,184 B` / `15.73 MiB`, `154,760` triangles, `53` skeleton joints, `9` animations, `22` embedded PNG PBR textures).
- **Decoupled Sanctuary GLB:** `app/src/main/assets/models/characters/ascension_sanctuary_c3_2b.glb` (`77,160 B` / `75.35 KiB`, `5` meshes, `3` materials).
- **Provenance & Cost:** ₹0 total cost.
  - Anatomical base mesh topology derived from Apache 2.0 / CC0 MakeHuman (`hm08` lineage) and sculpted in Blender 4.2.9 LTS.
  - Corinthian helmet seeded locally via MIT-licensed TripoSR (`Stage C3.1`) and precision-retopologized in Blender 4.2.9 LTS (`Stage C3.1B`).
  - All Stage C3.2B armour (`Chestplate`, `Pauldrons`, `Gauntlets`, `Waist Belt/Pteruges/Tassets`, `Knee Cops/Greaves/Boots`), Sanctuary architecture, skinning, 9 animation clips, and 22 texture maps are original in-repo project assets covered under the root MIT License (`/LICENSE`).
- **Scope Restriction (Stage C4):** Enabled exclusively for `GOD_ASCENSION` Level 3 Warrior (`rankIndex == 2`). All remaining `29` rank/style configurations retain the preserved 2D portraits and legacy fallback GLBs.

## 2. Preserved Exercise GLBs & Legacy Character Fallbacks

- **123 Bundled Exercise GLBs** (`app/src/main/assets/models/*.glb`, `20.80 MiB`), **123 thumbnails** (`res/drawable-nodpi/thumb_*.png`), **3 base character GLBs** (`god_ascension_character.glb`, `goddess_ascension_character.glb`, `neutral_warrior_character.glb`), and the Phase 7.1B vertical slice (`warrior_rank3_vertical_slice.glb`) remain `100%` preserved under the repository's root MIT License (`/LICENSE`, Copyright (c) 2026 Sankerth).
- **Phase 5.8H Anatomical Asset Policy:** Detailed vetting of external anatomical datasets (`MakeHuman CC0`, `MPFB2`, `BodyParts3D CC-BY-SA` exclusion, `Z-Anatomy CC-BY-SA` exclusion) is documented in `docs/HUMAN_ANATOMICAL_ASSET_LICENSES.md`.

## 3. Runtime 3D Engine Dependencies

- **Google Filament `1.56.0`** (`filament-android`, `gltfio-android`, `filament-utils-android` — Apache License 2.0): runtime PBR rendering, PCF shadows, glTF 2.0 skinning, and `RenderableManager` layer masking.
