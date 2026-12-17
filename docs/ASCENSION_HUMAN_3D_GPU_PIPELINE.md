# Ascension Human 3D — Local RTX 5070 Ti GPU Production Pipeline (Phase 5.8H-L)

**Status:** All scripts, Android tests (`310 / 310` passing across `49` suites), Exchange Contract (`AscensionHuman3dExchangeContract.kt`), and the standalone Linux package (`exports/Beast_Mode_Local_GPU_Pipeline_Linux.zip`) are verified in repository. **Local human models, GPU renders, and OptiX timings do NOT exist yet until you run Steps 1–5 on your physical RTX 5070 Ti workstation.**

---

## 1. Hybrid Development Architecture

- **Google AI Studio (Android App Track):** Maintains Jetpack Compose UI, Google Filament `1.56.0` mobile viewport, Room/Backup v9, Stage C4 Warrior preview, and `AscensionHuman3dExchangeContract.kt`. Zero desktop Python/PyTorch/Blender dependencies exist inside `app/`.
- **Local Workstation (RTX 5070 Ti 16 GB GDDR7, Blackwell `sm_120`):** Executes headless Blender `4.5 LTS` Cycles `OPTIX` + Python (`PyTorch 2.9.1+cu128` preserved cleanly) using `tools/local_gpu_pipeline/`.
- **Verified Asset Exchange Handoff:** Workstation outputs a self-contained **Asset Exchange Bundle** validated by `validate_assets.py` (checking glTF 2.0, Filament `1.56.0`, floor grounding `min_y >= -0.025 m`, `ISOMETRIC_STATIC_HOLD <= 12°`, CC0/MIT licensing, `<= 1024px` PNG/JPEG textures, and SHA-256 digests).

---

## 2. Step-by-Step Terminal Runbook (`barbell_back_squat` + `forearm_plank` POC)

Inside your unzipped standalone folder (`~/beast_mode_gpu_pipeline`) with your working Python/conda env activated:

### Step 1 — Setup & Environment Check
```bash
bash tools/local_gpu_pipeline/setup.sh --use-active-env --blender /path/to/blender
```
*(Omit `--blender ...` if `blender` 4.5 LTS is already on your `PATH`.)*

**Expected output:**
- Reports `Working Blackwell CUDA 12.8+ PyTorch stack detected — skipping reinstall/downgrade` showing `PyTorch 2.9.1+cu128, torchvision 0.24.1+cu128`.
- `check_environment.py` saves `workstation_artifacts/telemetry/environment_check.json` and prints `"workstation_gpu_ready": true`.

### Step 2 — Build CC0 Organic Human Base (`human_base.blend`)
Strips all Spartan armor/helmet from `warrior_rank3_c3_2b.blend` (`hm08` CC0 lineage, `26,756` tris — zero primitive capsules!), enables Armature Preserve Volume, and generates `1024px` PBR skin textures:
```bash
python3 tools/local_gpu_pipeline/build_human.py
```
**Expected output files:**
- `workstation_artifacts/intermediate/human_base.blend`
- `workstation_artifacts/intermediate/human_base_stats.json`
- `workstation_artifacts/telemetry/build_human_telemetry.json`

### Step 3 — Build 16 Muscle Regions, Ecorché, 26-Bone Skeleton & Author POC Exercises
Partitions the continuous skin mesh into 16 muscle material regions (`mat_muscle_*`), adds the striated crimson Ecorché layer + 26-bone skeleton hierarchy, and authors `barbell_back_squat` (grounded squat rack + 2-bone arm IK barbell grip) and `forearm_plank` (grounded exercise mat + true isometric hold):
```bash
python3 tools/local_gpu_pipeline/build_anatomy.py --exercises barbell_back_squat forearm_plank
```
**Expected output files:**
- `workstation_artifacts/intermediate/barbell_back_squat_anatomy.blend`
- `workstation_artifacts/intermediate/forearm_plank_anatomy.blend`
- `workstation_artifacts/hero_glb/barbell_back_squat.glb`
- `workstation_artifacts/hero_glb/forearm_plank.glb`
- `workstation_artifacts/telemetry/build_anatomy_telemetry.json` (includes `maxGripDriftMm`, `minGroundZ_m`, polygon counts)

### Step 4 — Render Cycles `OPTIX` 4-Mode × 4-Angle Previews & `240x150` Thumbnails
Renders Natural, Muscle Highlight, Ecorché, and Skeleton layers from Front, 3/4, Side, and Rear cameras + composite review contact sheets + Android thumbnails:
```bash
python3 tools/local_gpu_pipeline/render_previews.py --exercises barbell_back_squat forearm_plank --device OPTIX --samples 32
```
**Expected output files:**
- `workstation_artifacts/previews/barbell_back_squat/barbell_back_squat_4mode_contact_sheet.png` (+ 16 individual PNGs)
- `workstation_artifacts/previews/forearm_plank/forearm_plank_4mode_contact_sheet.png` (+ 16 individual PNGs)
- `workstation_artifacts/thumbnails/thumb_ex_barbell_back_squat.png` (`240x150`)
- `workstation_artifacts/thumbnails/thumb_ex_forearm_plank.png` (`240x150`)
- `workstation_artifacts/telemetry/render_previews_telemetry.json`

### Step 5 — Optimize for Mobile Filament `1.56.0` & Build Verified Exchange Bundle
Downscales any embedded textures exceeding `1024px`, confirms zero WebP / zero Draco, writes SHA-256 digests, and runs `validate_assets.py` automatically:
```bash
python3 tools/local_gpu_pipeline/export_mobile_assets.py --exercises barbell_back_squat forearm_plank
```
**Expected output bundle:**
```text
workstation_artifacts/exchange_bundle/phase58hl_poc_bundle/
├── exchange_manifest.json
├── checksums.sha256
├── glb/
│   ├── barbell_back_squat.glb
│   └── forearm_plank.glb
├── thumbnails/
│   ├── thumb_ex_barbell_back_squat.png
│   └── thumb_ex_forearm_plank.png
└── previews/
    ├── barbell_back_squat_4mode_contact_sheet.png
    └── forearm_plank_4mode_contact_sheet.png
```

### Step 6 — Standalone Validation & Optional Android Promotion
Run standalone validation at any time:
```bash
python3 tools/local_gpu_pipeline/validate_assets.py --bundle-dir workstation_artifacts/exchange_bundle/phase58hl_poc_bundle
```
Only **after** visually inspecting the contact sheets in `previews/` and reviewing telemetry, copy `workstation_artifacts/exchange_bundle/phase58hl_poc_bundle/` back to your Android repo clone (or run with `--install-to-android` inside the full repo) to test inside the app.

---

## 3. Troubleshooting Common Pipeline Issues

- **`FileNotFoundError: Missing human_base.blend`**: Run Step 2 (`build_human.py`) before `build_anatomy.py`.
- **`Blender 4.5 LTS was not found`**: Pass `--blender-exe /full/path/to/blender` to `build_human.py`, `build_anatomy.py`, and `render_previews.py`, or set `export BEAST_BLENDER_EXE=/full/path/to/blender`.
- **Legacy `barbell_back_squat.glb` fails `validate_assets.py`**: Expected — the old procedural Phase 5.8D `barbell_back_squat.glb` in `app/src/main/assets/models/` has a known `min_y = -0.205 m` sub-floor rack defect (`PHASE 5.8H` audit). The new Blender pipeline in `build_anatomy.py` fixes this (`minGroundZ_m >= 0.000`).
- **Slow Cycles renders / falling back to CPU**: Check `workstation_artifacts/telemetry/environment_check.json` and ensure `export BEAST_CYCLES_DEVICE=OPTIX` and NVIDIA driver `>= 570.86`.
