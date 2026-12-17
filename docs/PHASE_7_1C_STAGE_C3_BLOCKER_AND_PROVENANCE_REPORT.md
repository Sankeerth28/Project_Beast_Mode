# PROJECT BEAST MODE — ASCENSION 4.0
## Phase 7.1C (Stage C3) — Proof-of-Sculpt Blocker & Licensing Provenance Report

**Status:** **STOPPED AT PROOF-OF-SCULPT BLOCKER GATE (Per Section 9 Failure Handling)**  
**Date:** 2026-12-15  
**Expenditure:** **₹0** (Zero paid services, zero subscriptions, zero commercial purchases enabled)  
**Recovery Checkpoint Preserved:** **`v2.4.2-beta` (`app/build/outputs/apk/debug/app-debug.apk`, SHA-256 `dec492304bf0468af352c9671e70d094c21b16a58ebe5661f207b89986f03e1b`) 100% untouched**  
**Silent Procedural Fallback:** **NONE** (strictly refused per Section 9)

---

## 1. Executive Blocker Summary (Empirically Verified)

Per Stage C3 authorization, we isolated all **five** individual armour components on pure `#FFFFFF` studio backgrounds (`docs/concepts/phase_7_1c/stage_c3_inputs/`) and executed our zero-cost Gradio 5.50.0 client (`scripts/ascension_character_3d_pipeline/instantmesh_client.py`) against the live `TencentARC/InstantMesh` Hugging Face ZeroGPU Space (`https://tencentarc-instantmesh.hf.space`).

### Verified Execution Result
1. **Upload & CPU Segmentation (`/preprocess` via `rembg`) — SUCCEEDED:**
   - Uploaded `01_corinthian_helmet.jpg` cleanly and received segmented output `assets_src/characters/stage_c3_sculpts/01_corinthian_helmet/01_corinthian_helmet_preprocessed.png` (`77 KiB`).
2. **GPU Multi-View Diffusion (`/generate_mvs` via `@spaces.GPU`) — BLOCKED BY ZEROGPU QUOTA:**
   - Exact verbatim response from `https://tencentarc-instantmesh.hf.space`:
     ```json
     {
       "error": "You have exceeded your ZeroGPU quota (60s requested vs. 0s left). Try again in 0:00:00. Authenticate with a Hugging Face token for more quota - https://huggingface.co/settings/tokens",
       "duration": 10,
       "visible": true,
       "title": "ZeroGPU quota exceeded"
     }
     ```
   - **Root Cause:** Hugging Face ZeroGPU tracks unauthenticated free GPU quota per outbound IP address. Because this cloud build container shares a public cloud egress IP, anonymous ZeroGPU quota is permanently exhausted (`0s left`) without an authenticated free Hugging Face user token (`HF_TOKEN`).
3. **Local Container Fallback for `InstantMesh` — PHYSICALLY IMPOSSIBLE ON CONTAINER HARDWARE:**
   - Verified container hardware: **4 vCPU**, **12 GiB RAM (`4.3 GiB` free)**, **NO NVIDIA/CUDA GPU (`NO_GPU_CUDA`)**, no PyTorch installed.
   - `TencentARC/InstantMesh` requires CUDA + **`NVlabs/nvdiffrast`** (`nvcc` compilation) + ~14–18 GiB VRAM/RAM for `sudo-ai/zero123plus-v1.2` + `instant_mesh_large.ckpt`. It cannot run locally on a CPU-only 4.3 GiB free-RAM container.

Per Section 9 (*"If ZeroGPU quotas are exhausted, report the blocker... Do not silently switch back to the rejected procedural character pipeline"*), Stage C3 execution was **halted immediately** without generating fake meshes, without reverting to Python-procedural geometry, and without building another APK.

---

## 2. Completed Stage C3 Pre-Reconstruction Deliverables

All 5 clean, isolated studio component concept inputs (zero text, zero backgrounds, zero fused human body parts) are ready for immediate 3D reconstruction once GPU access is unblocked:

| # | Component | Isolated Input Plate | Visual Overview Sheet |
|---|---|---|---|
| 1 | Corinthian-inspired Obsidian Warrior Helmet | `docs/concepts/phase_7_1c/stage_c3_inputs/01_corinthian_helmet.jpg` (+ verified `rembg` output `assets_src/characters/stage_c3_sculpts/01_corinthian_helmet/01_corinthian_helmet_preprocessed.png`) | `docs/concepts/phase_7_1c/stage_c3_isolated_inputs_sheet.png` |
| 2 | Sculpted Mythological Chestplate (Muscle Cuirass) | `docs/concepts/phase_7_1c/stage_c3_inputs/02_sculpted_chestplate.jpg` | `docs/concepts/phase_7_1c/stage_c3_isolated_inputs_sheet.png` |
| 3 | Layered Shoulder Pauldron (3-Tier Riveted) | `docs/concepts/phase_7_1c/stage_c3_inputs/03_layered_pauldron.jpg` | `docs/concepts/phase_7_1c/stage_c3_isolated_inputs_sheet.png` |
| 4 | Engraved Forearm Gauntlet (Vambrace) | `docs/concepts/phase_7_1c/stage_c3_inputs/04_engraved_gauntlet.jpg` | `docs/concepts/phase_7_1c/stage_c3_isolated_inputs_sheet.png` |
| 5 | Layered Waist Armour (Belt & Pteruges/Tassets) | `docs/concepts/phase_7_1c/stage_c3_inputs/05_layered_waist_armour.jpg` | `docs/concepts/phase_7_1c/stage_c3_isolated_inputs_sheet.png` |

- Reusable client ready for 1-command batch execution: `scripts/ascension_character_3d_pipeline/instantmesh_client.py --batch-c3` (reads `HF_TOKEN` from environment via `Authorization: Bearer`, zero hardcoded secrets).

---

## 3. Section 7 — Verified Asset Licensing & Provenance Register (Critical Compliance Findings)

Auditing the live `TencentARC/InstantMesh` Space `app.py` and upstream model cards uncovered **two important downstream license caveats** that must be explicitly weighed before open-source MIT repository redistribution:

| Component / Dependency | Exact Version / Source | Verified License | Open-Source MIT Repo / Commercial Redistribution Assessment |
|---|---|---|---|
| **`TencentARC/InstantMesh` Code & Weights** | `configs/instant-mesh-large.yaml`, `instant_mesh_large.ckpt` | **Apache 2.0** | Permissive (requires Apache 2.0 notice/attribution). |
| **`sudo-ai/zero123plus-v1.2`** (6-view diffusion stage inside InstantMesh) | `sudo-ai/zero123plus-v1.2` + `diffusion_pytorch_model.bin` | **Apache 2.0** (weights) derived from Stable Diffusion 2.1 (**CreativeML Open RAIL++-M**) | Generated image/3D outputs have no copyright claim by authors, but RAIL++-M use-based restrictions apply to the underlying diffusion model. |
| **`NVlabs/nvdiffrast`** (installed in `app.py` line 59 for FlexiCubes rasterization) | `git+https://github.com/NVlabs/nvdiffrast/` | **NVIDIA Source Code License (1-way Non-Commercial)** | **CRITICAL COMPLIANCE FINDING:** `nvdiffrast` itself is **Non-Commercial**! While exported `.obj`/`.glb` mesh files do not contain `nvdiffrast` source code, running `nvdiffrast` for commercial asset production may conflict with NVIDIA's non-commercial terms unless replaced by a pure MIT/Apache rasterizer (or commercial licensing is verified). |
| **`danielgatis/rembg`** | `u2net` background removal | **MIT License** | Fully compatible with MIT open-source redistribution. |
| **Isolated 2D Component Plates** | Generated via AI Studio image model from Project Beast Mode original portraits | Original Beast Mode concept references | Authored for Project Beast Mode; no third-party copyrighted game IP. |
| **MakeHuman / MPFB2 Base Mesh & 53-Bone Rig** | `base.obj` (`hm08`), `rig.game_engine.json`, `weights.game_engine.json`, `high-poly.obj`, `brown_eye.png` | **CC0 1.0 Public Domain** | 100% unrestricted open-source & commercial redistribution. |
| **Poly Haven PBR Maps** | `metal_plate_02`, `brown_leather`, `cotton_jersey`, `castle_wall_slates` | **CC0 1.0 Public Domain** | 100% unrestricted open-source & commercial redistribution. |
| **Blender 4.2.9 LTS** | Offline headless DCC tool | GPLv3 (tool only; **authored `.blend`/`.glb` outputs are unrestricted**) | Tool is NOT bundled in repo/APK; outputs are clean. |

---

## 4. Mesh Quality Assessment & Estimated Mobile Budgets (Pending Reconstruction)

- **Measured Mesh Quality:** `N/A — 0 of 5 meshes reconstructed` due to ZeroGPU quota blocker (`0s left`).
- **Blender 4.2 Refinement Feasibility (Once Meshes Arrive):** Fully verified — Blender 4.2.9 LTS is installed and tested in `/tmp/blender_env/`, ready to perform symmetry cleanup, hollowing/solidifying armour thickness, quad-retopology, UV unwrapping, Cycles high-to-low Tangent-Space Normal + AO baking, and multi-angle Cycles + Filament previews.
- **Target Component Mobile Budgets (Once Reconstructed & Retopologized):**
  - Corinthian Helmet: `3,500 – 5,500` tris (`~0.4–0.6 MiB` baked texture share)
  - Sculpted Chestplate: `4,500 – 7,000` tris
  - Layered Pauldrons (L+R mirrored): `3,000 – 4,500` tris
  - Engraved Gauntlets (L+R mirrored): `2,500 – 4,000` tris
  - Layered Waist Armour (Belt + Pteruges): `4,000 – 6,000` tris
  - Combined 5 Armour Components Budget: **`17,500 – 27,000` tris** (leaving generous room for the heroic MakeHuman body & exposed face within the `28,000 – 45,000` total character budget and `2.8 – 4.2 MiB` GLB target).

---

## 5. Recommended ₹0 Unblock Paths (User Decision Required)

Please choose how you would like to unblock Stage C3 at **₹0 cost**:

1. **Option A (₹0 — Unblock ZeroGPU in Container via Free Personal `HF_TOKEN`):**
   - Create a free read-only token at `https://huggingface.co/settings/tokens` and add `HF_TOKEN` in the **AI Studio Secrets panel** (note: please review the `NVlabs/nvdiffrast` non-commercial notice in Section 3 above if commercial Play Store monetization is planned). Once set, we can immediately run `instantmesh_client.py --batch-c3` across all 5 isolated plates and deliver all 5 refined Blender meshes & visual comparisons.
2. **Option B (₹0 — Run Free Google Colab T4 / Local GPU & Upload the 5 Raw `.glb`/`.obj` Meshes):**
   - Run the 5 isolated plates from `docs/concepts/phase_7_1c/stage_c3_inputs/` on a free Google Colab T4 GPU (or local PC GPU) and upload the resulting 5 raw `.glb`/`.obj` files into `assets_src/characters/stage_c3_sculpts/`. We will immediately handle Blender 4.2 cleanup, retopology, UV unwrapping, high-to-low PBR baking, and visual comparison renders here.
3. **Option C (₹0 — 100% Pure CC0 / MIT Compliance Without `nvdiffrast`):**
   - Avoid `InstantMesh`/`nvdiffrast` entirely by supplying externally sculpted `.blend`/`.glb` components (e.g., from a local Blender/ZBrush session or verified CC0 1.0 artist-sculpted mythological helmet & armour meshes) for integration and baking in our Blender 4.2 pipeline.
