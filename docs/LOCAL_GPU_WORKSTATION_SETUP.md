# Local GPU Workstation Setup — RTX 5070 Ti (Phase 5.8H-L)

**Target Workstation:** Linux x86_64 or Windows 10/11 with **NVIDIA GeForce RTX 5070 Ti (16 GB GDDR7, Blackwell `sm_120`)**  
**Goal:** Reproducible, zero-cost local 3D asset production completely isolated from the AI Studio cloud container.

---

## 1. Compatible Software Stack (Blackwell `sm_120` Safe)

Old PyTorch CUDA wheels (`cu118`, `cu121`, `cu124`) do **not** include native Blackwell `sm_120` kernels and will fail with `no kernel image is available for execution on the device`.

| Component | Supported / Verified Versions | Notes |
|---|---|---|
| **NVIDIA Driver (Linux)** | `>= 570.86` | Required for CUDA 12.8+ & OptiX Blackwell `sm_120`. |
| **NVIDIA Driver (Windows)** | `>= 572.16` | Required for CUDA 12.8+ & OptiX Blackwell `sm_120`. |
| **Blender** | **4.5 LTS** (`>= 4.5.0`, `< 5.0`) | Cycles NVIDIA `OPTIX` + `OPENIMAGEDENOISE` + glTF 2.0 exporter. |
| **Python** | `3.11`–`3.13` (`3.11.x` matches Blender 4.5 ABI) | Active conda/venv or system Python supported. |
| **PyTorch + TorchVision** | `torch >= 2.7.0`, `torchvision >= 0.22.0` (`cu128+`) | **Tested workstation stack: `PyTorch 2.9.1+cu128` + `torchvision 0.24.1+cu128` (`sm_120`). Automatically preserved if already installed.** |
| **Helper Python Packages** | `numpy`, `pillow`, `trimesh`, `pygltflib`, `jsonschema` | Installed with `--upgrade-strategy only-if-needed` in `requirements.txt`. |

---

## 2. Quickstart for Standalone Linux Package (`Beast_Mode_Local_GPU_Pipeline_Linux.zip`)

### Step 1 — Unzip the package and enter the folder
```bash
mkdir -p ~/beast_mode_gpu_pipeline
unzip -o Beast_Mode_Local_GPU_Pipeline_Linux.zip -d ~/beast_mode_gpu_pipeline
cd ~/beast_mode_gpu_pipeline
```

### Step 2 — Run the Linux Setup Script (Preserves Existing `PyTorch 2.9.1+cu128`)

If your terminal already has your working PyTorch `2.9.1+cu128` + `torchvision 0.24.1+cu128` environment active (conda or venv), activate it first and run `--use-active-env` (or simply run `setup.sh`, which auto-detects active environments and base `--system-site-packages` `cu128` PyTorch without downgrading or reinstalling):

```bash
# Option A (Recommended when your conda/venv already has PyTorch 2.9.1+cu128):
bash tools/local_gpu_pipeline/setup.sh --use-active-env

# Option B (Auto-detect & preserve system/base cu128 PyTorch inside a .venv):
bash tools/local_gpu_pipeline/setup.sh

# Option C (Explicitly skip PyTorch checks and specify custom Blender 4.5 path):
bash tools/local_gpu_pipeline/setup.sh --use-active-env --skip-torch --blender /path/to/blender
```

### Step 3 — Verify Blender 4.5 LTS + RTX 5070 Ti OptiX + `sm_120` CUDA
If you skipped the check during setup or installed Blender in a custom folder:
```bash
export BEAST_BLENDER_EXE="/path/to/blender-4.5/blender"   # only needed if 'blender' is not on PATH
python3 tools/local_gpu_pipeline/check_environment.py
```

#### Expected Output (`check_environment.py`):
- Exit code `0` and `"workstation_gpu_ready": true` printed in JSON + saved to `workstation_artifacts/telemetry/environment_check.json`
- `"torch_version": "2.9.1+cu128"`, `"torchvision_version": "0.24.1+cu128"`, `"compute_capability": "12.0"`, `"cuda_kernel_executed": true`
- `"cycles_backend": "OPTIX"`, `"cycles_devices": ["NVIDIA GeForce RTX 5070 Ti"]`, `"gltf_exporter_available": true`

*(On Windows PowerShell, use `powershell -ExecutionPolicy Bypass -File tools\local_gpu_pipeline\setup.ps1 -UseActiveEnv`.)*

---

## 3. Permissively Licensed Anatomical & Texture Sources

By default, `build_human.py` runs **completely offline with zero extra downloads** using the bundled CC0 `MakeHuman hm08` anatomical base inside `assets_src/characters/stage_c3_2b_warrior/warrior_rank3_c3_2b.blend` (stripping all Spartan armour/helmet meshes cleanly).

If you optionally want fresh MakeHuman/MPFB2 morph packs or Poly Haven textures:
1. **MakeHuman / MPFB2 (`CC0-1.0` data packs):**
   - Download `mpfb2` and CC0 `mpfb_system_assets` + `hm08` base/targets packs from the official MPFB GitHub releases into a gitignored folder (e.g. `~/beast_mode_gpu_pipeline/mpfb_data`).
   - Pass `--mpfb-data-dir ~/beast_mode_gpu_pipeline/mpfb_data --prefer-mpfb` to `build_human.py`.
   - Note: MPFB2 Blender addon Python code is `AGPLv3` (build-time desktop tool only); generated `.glb` meshes from `hm08` CC0 packs carry `CC0-1.0` geometry.
2. **Poly Haven (`CC0-1.0` PBR maps):**
   - Download `1K` PNG maps into `~/beast_mode_gpu_pipeline/cc0_assets` (`CC0_ASSETS_DIR`) if customizing studio floors/equipment.
3. **Strictly Excluded from Bundled APK Assets:**
   - **BodyParts3D (`CC-BY-SA 2.1 JP`)**, **Z-Anatomy (`CC-BY-SA 4.0`)**, and **Mixamo** are **forbidden** for Play Store Android APK bundling. Both `validate_assets.py` and `AscensionHuman3dExchangeContract.kt` automatically fail any bundle containing them.

---

## 4. Troubleshooting (Beginner Guide)

| Symptom | Cause | Fix |
|---|---|---|
| `"Blender 4.5 LTS executable not found"` | `blender` is installed in a tarball folder not in `$PATH` | Run `export BEAST_BLENDER_EXE=/path/to/blender-4.5-linux-x64/blender` or pass `--blender-exe /path/to/blender` |
| Setup wants to touch PyTorch or install packages globally fails with `externally-managed-environment` | Ubuntu/Debian PEP 668 protects system Python | Activate your conda/venv with `PyTorch 2.9.1+cu128` first and run `bash tools/local_gpu_pipeline/setup.sh --use-active-env` |
| First Cycles `OPTIX` render pauses for 20–45 seconds | Normal first-run NVIDIA OptiX raytracing kernel compilation cache on RTX 5070 Ti | Wait once; subsequent renders reuse cached OptiX kernels and run in ~1–3 seconds |
| `cycles_backend` reports `"CUDA"` instead of `"OPTIX"` | Old driver `< 570.86` or OptiX preferences uninitialized | Update NVIDIA Linux driver `>= 570.86` (Open/Proprietary 570+) and re-run `check_environment.py` |
| `trimesh` / `pygltflib` missing inside your active env | Only `torch` was preinstalled | Run `python3 -m pip install --upgrade-strategy only-if-needed -r tools/local_gpu_pipeline/requirements.txt` |

---

## 5. Workstation Security & AI Studio Isolation

- Never expose workstation network ports or tunnel services to Google AI Studio.
- Never commit `.venv/`, `workstation_cache/`, `workstation_artifacts/`, downloaded `.ckpt`/`.safetensors` weights, `*.jks`, or `local.properties`.
- Transfer only validated lightweight Exchange Bundles back to the Android project (`exchange_manifest.json`, optimized mobile `.glb` `<= 1024px`, `240x150` thumbnails, and `checksums.sha256`).
