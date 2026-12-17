# Human Anatomical Asset Provenance & License Audit (Phase 5.8H)

**Cost Constraint:** ₹0 (Zero paid commercial anatomical packs, zero proprietary mocap/SaaS subscriptions)  
**Target Distribution:** Open-source MIT app codebase + Android APK/AAB distribution (compatible with Google Play Store policies and Play Creator Track)

---

## 1. Candidate Sources Evaluated

| Candidate Source | Stated License | Commercial / App Redistribution Compatibility | Verdict for Bundled Android APK |
|---|---|---|---|
| **MakeHuman Base Mesh (`hm08` topology / asset pack)** | **CC0 1.0 Public Domain** (human base meshes exported from MakeHuman; CC-BY / CC0 depending on exact community asset) | Fully compatible with MIT codebase and closed/Play APK binaries. Zero attribution or copyleft ShareAlike obligation for CC0 base mesh. | **APPROVED (Primary Base Body Topology)** |
| **MPFB2 (MakeHuman Plugin for Blender 4.2+)** | **AGPLv3** (tooling script) / **CC0 1.0** (generated mesh outputs when using CC0 assets) | Using an open-source Blender addon to generate CC0 geometry offline does NOT taint the generated 3D `.glb` mesh outputs, provided only CC0 base data packs are selected (`mpfb_system_assets` CC0). Tool scripts remain build-time only and are never linked into Android. | **APPROVED (Build-Time Tooling Only with CC0 Data Pack Verification)** |
| **In-Repo Sculpted Human Base (`warrior_rank3_c3_2b.blend` stripped of armour)** | **Project MIT** (original project derivative on Apache 2.0 / CC0 MakeHuman lineage) | Zero external license conflict; already validated in Filament `1.56.0` (`26,756` tris athletic human mesh, clean UV layout, `53`-bone armature). | **APPROVED (Immediate Zero-Dependency Reference & Sculpt Base)** |
| **BodyParts3D (DBCLS, University of Tokyo)** | **CC-BY-SA 2.1 JP** (Creative Commons Attribution-ShareAlike) | **RISK / COPYPEFT TRIGGER:** ShareAlike (`SA`) requires any derivative 3D anatomy atlas/mesh compiled into the app's bundled binary assets to be shared/licensed under compatible `CC-BY-SA` terms with mandatory attribution. Incompatible with clean MIT-only uniform asset licensing unless strictly isolated and legally reviewed. | **EXCLUDED from Bundled APK** (Reference Study Only — Never Bundle Meshes Directly) |
| **Z-Anatomy (Blender Human Anatomy Atlas)** | **CC-BY-SA 4.0** (built on BodyParts3D) | Inherits **CC-BY-SA 4.0** ShareAlike reciprocity on bundled mesh/texture derivatives, plus extremely high clinical mesh density (`> 2M` triangles unoptimized). | **EXCLUDED from Bundled APK** (Reference Study Only) |
| **Open3DModel / Mixamo / Sketchfab Free Editorial Packs** | Mixed (CC-BY, CC-NC, or Adobe EULA non-redistributable) | Mixamo Terms forbid standalone asset redistribution in open-source repositories; CC-NC blocks Play monetization/store compliance. | **REJECTED** |
| **Poly Haven Textures (Skin/Fabric/Metal reference PBR)** | **CC0 1.0 Public Domain** | 100% compatible for bundled mobile textures (`512px–1024px`). | **APPROVED** |

---

## 2. Exact License Boundary & Mitigation Strategy

1. **Why BodyParts3D & Z-Anatomy Must NOT Be Bundled Directly:**
   - Although BodyParts3D (`CC-BY-SA 2.1 JP`) and Z-Anatomy (`CC-BY-SA 4.0`) offer remarkable multi-organ/muscle anatomical accuracy inside desktop Blender, embedding their meshes (or simplified remeshes derived directly from their vertex topology) into `app/src/main/assets/` triggers **ShareAlike copyleft** obligations across modified 3D asset packs and conflicts with our repository's clean MIT-all-assets release goal.
2. **Compliant ₹0 Clean-Room Alternative:**
   - Start from **CC0 `MakeHuman hm08`** / in-repo athletic human topology (`MIT / CC0`) as the sole vertex source.
   - Author superficial muscle group subdivisions, striated ecorché normal/albedo maps, and simplified rigid biomechanical skeleton bones **procedurally/cleanly in Blender 4.2.9 LTS** (using anatomical proportions as visual study reference, never copy-pasting BodyParts3D vertex buffers).
   - Store all Blender source `.blend` files and generation scripts under `assets_src/` + `scripts/ascension_3d_pipeline/` (excluded from Android APK; only clean exported runtime assets enter `app/src/main/assets/`).

---

## 3. Runtime & Build Dependency Licensing

| Dependency | License | Usage | Compliance |
|---|---|---|---|
| **Google Filament `1.56.0` (`filament-android`, `gltfio`, `filament-utils`)** | Apache License 2.0 | On-device glTF 2.0 PBR rendering | Compliant |
| **Blender `4.2.9 LTS`** | GPLv3 (offline CLI workstation tool) | Offline `.blend` modeling/baking -> `.glb` export | Compliant (exported `.glb` data is not GPL) |
| **Python / NumPy / Pillow / Pygltflib** | BSD / HPND / MIT | Offline GLB assembly & validation | Compliant |
