# Project Beast Mode — Standalone Linux GPU Pipeline (RTX 5070 Ti)

This standalone package lets you run **Ascension Human 3D** production on your local Linux workstation equipped with an **NVIDIA GeForce RTX 5070 Ti (16 GB GDDR7, Blackwell `sm_120`)** and **Blender 4.5 LTS**, without modifying your existing working **PyTorch `2.9.1+cu128`** + **`torchvision 0.24.1+cu128`** installation.

> **Important Status Note:** Only scripts, offline CC0 base source assets, Android manifest contracts, and setup/validation tools are included here. **No local human GLBs or GPU Cycles OptiX renders have been generated yet** — they will be created on your workstation when you run Steps 2–5 below.

---

## What Is Inside This Zip

- `README_LINUX_WORKSTATION.md` — This quickstart guide
- `tools/local_gpu_pipeline/setup.sh` — Linux setup script (preserves existing `cu128` PyTorch/torchvision)
- `tools/local_gpu_pipeline/check_environment.py` — Checks NVIDIA driver (`>= 570.86`), PyTorch `sm_120` CUDA matrix multiply kernel, Python helper deps, and Blender `4.5 LTS` `OPTIX` Cycles render probe
- `tools/local_gpu_pipeline/pipeline_config.py` — Cross-platform path & telemetry config (`BEAST_OUTPUT_DIR`, `BEAST_BLENDER_EXE`, etc.)
- `tools/local_gpu_pipeline/build_human.py` — Extracts the clean CC0 `MakeHuman hm08` organic human (`human_base.blend`, zero capsules)
- `tools/local_gpu_pipeline/build_anatomy.py` — Partitions 16 muscle zones, adds crimson striated Ecorché + 26-bone skeleton layer, and authors `barbell_back_squat` + `forearm_plank` POC GLBs
- `tools/local_gpu_pipeline/render_previews.py` — Renders 4-mode (`natural`, `muscle_highlight`, `ecorche`, `skeleton`) × 4-angle Cycles `OPTIX` contact sheets + `240x150` thumbnails
- `tools/local_gpu_pipeline/export_mobile_assets.py` — Mobile Filament `1.56.0` texture optimization (`<= 1024px` PNG/JPEG, zero WebP/Draco) + Exchange Bundle builder
- `tools/local_gpu_pipeline/validate_assets.py` — GLB geometry, grounding, isometric kinematics (`<= 12 deg`), license (`CC0/MIT`), and SHA-256 validator
- `tools/local_gpu_pipeline/requirements.txt` & `version_manifest.json` — Compatible dependency manifests
- `assets_src/characters/stage_c3_2b_warrior/warrior_rank3_c3_2b.blend` — Offline CC0 `hm08` anatomical human base source
- `app/src/main/assets/models/exercise_3d_manifest.json` — Canonical Android exercise ID catalog for validation
- `scripts/ascension_character_3d_pipeline/` & `scripts/ascension_3d_pipeline/` — Recovered character & exercise pipeline scripts
- `docs/LOCAL_GPU_WORKSTATION_SETUP.md`, `docs/ASCENSION_HUMAN_3D_GPU_PIPELINE.md`, `docs/HUMAN_ANATOMICAL_ASSET_LICENSES.md`, `docs/MUSCLE_AND_SKELETON_VISUALIZATION.md`

---

## Step-by-Step Terminal Commands (Linux)

### 1. Unzip and Enter the Folder
```bash
mkdir -p ~/beast_mode_gpu_pipeline
unzip -o Beast_Mode_Local_GPU_Pipeline_Linux.zip -d ~/beast_mode_gpu_pipeline
cd ~/beast_mode_gpu_pipeline
```

### 2. Activate Your Working PyTorch Environment & Verify Setup
Activate whichever conda or venv already has your working `PyTorch 2.9.1+cu128` + `torchvision 0.24.1+cu128`, then run `setup.sh --use-active-env`:

```bash
# If blender is not already in $PATH, tell the scripts where Blender 4.5 LTS lives:
export BEAST_BLENDER_EXE="/path/to/blender-4.5-linux-x64/blender"

bash tools/local_gpu_pipeline/setup.sh --use-active-env
```

*(If your `cu128` PyTorch lives in system Python instead of an active conda/venv, omit `--use-active-env`; `setup.sh` will automatically create `tools/local_gpu_pipeline/.venv --system-site-packages` so your PyTorch `2.9.1+cu128` is inherited without reinstalling or downgrading.)*

**Expected output from Step 2:**
- `Working Blackwell CUDA 12.8+ PyTorch stack detected — skipping reinstall/downgrade:`
- `Preserving PyTorch 2.9.1+cu128, torchvision 0.24.1+cu128 (CUDA 12.8, GPU: NVIDIA GeForce RTX 5070 Ti)`
- `"workstation_gpu_ready": true`, `"compute_capability": "12.0"`, `"cycles_backend": "OPTIX"`
- Saved telemetry JSON: `workstation_artifacts/telemetry/environment_check.json`

### 3. Generate the Organic Human Base (`human_base.blend`)
```bash
python3 tools/local_gpu_pipeline/build_human.py
```
**Expected output:**
- `workstation_artifacts/intermediate/human_base.blend`
- `workstation_artifacts/intermediate/human_base_stats.json` (`vertexCount`, `triangleCount`, `boneCount`, `boundsMeters`)

### 4. Generate 16 Muscle Regions, Ecorché, Skeleton & Squat/Plank POC GLBs
```bash
python3 tools/local_gpu_pipeline/build_anatomy.py --exercises barbell_back_squat forearm_plank
```
**Expected output:**
- `workstation_artifacts/hero_glb/barbell_back_squat.glb` (grounded rack `minGroundZ_m >= 0.000`, arm IK grip drift printed as `maxGripDriftMm`)
- `workstation_artifacts/hero_glb/forearm_plank.glb` (grounded mat `minGroundZ_m >= 0.000`, isometric hold stability)

### 5. Render GPU Cycles `OPTIX` Multi-Angle & 4-Mode Review Previews
```bash
python3 tools/local_gpu_pipeline/render_previews.py --exercises barbell_back_squat forearm_plank --device OPTIX --samples 32
```
**Expected output:**
- `workstation_artifacts/previews/barbell_back_squat/barbell_back_squat_4mode_contact_sheet.png` (+ 16 individual PNGs)
- `workstation_artifacts/previews/forearm_plank/forearm_plank_4mode_contact_sheet.png` (+ 16 individual PNGs)
- `workstation_artifacts/thumbnails/thumb_ex_barbell_back_squat.png` (`240x150`)
- `workstation_artifacts/thumbnails/thumb_ex_forearm_plank.png` (`240x150`)

### 6. Build & Validate the Filament `1.56.0` Asset Exchange Bundle
```bash
python3 tools/local_gpu_pipeline/export_mobile_assets.py --exercises barbell_back_squat forearm_plank
python3 tools/local_gpu_pipeline/validate_assets.py --bundle-dir workstation_artifacts/exchange_bundle/phase58hl_poc_bundle
```
**Expected output:**
- `workstation_artifacts/exchange_bundle/phase58hl_poc_bundle/exchange_manifest.json`
- `workstation_artifacts/exchange_bundle/phase58hl_poc_bundle/checksums.sha256`
- JSON validation output ending with `"passed": true` and exit code `0`.

---

## Troubleshooting

- **`Blender 4.5 LTS was not found`**: Set `export BEAST_BLENDER_EXE="/full/path/to/blender"` (pointing directly to the `blender` binary inside your extracted Blender 4.5 LTS folder) or pass `--blender-exe /full/path/to/blender`.
- **`externally-managed-environment` from pip**: Activate your conda/venv first and run `bash tools/local_gpu_pipeline/setup.sh --use-active-env` (or omit `--use-active-env` to let `setup.sh` manage `tools/local_gpu_pipeline/.venv`).
- **First Cycles `OPTIX` render takes 20–45s**: Normal first-run OptiX shader/kernel compilation for RTX 5070 Ti; subsequent renders hit cache.
- **Permission denied on `setup.sh`**: Always run with `bash tools/local_gpu_pipeline/setup.sh ...` or `chmod +x tools/local_gpu_pipeline/setup.sh`.
- **Full docs & licensing details**: See `docs/LOCAL_GPU_WORKSTATION_SETUP.md`, `docs/ASCENSION_HUMAN_3D_GPU_PIPELINE.md`, and `docs/HUMAN_ANATOMICAL_ASSET_LICENSES.md`.
