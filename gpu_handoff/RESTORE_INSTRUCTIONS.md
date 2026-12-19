# Restore the workstation handoff

## Public checkout

Use Git and Python 3.14 with NumPy 2.3.5 and Pillow 11.3.0. Run in a fresh location. Android development uses JDK 21, SDK platform 36.1 and Build Tools 36.0.0. The [root README](../README.md) covers the separate local debug key. Never replace an installation or an existing signing key.

```bash
git clone --branch sync/gpu-handoff-complete --single-branch https://github.com/Sankeerth28/Project_Beast_Mode.git gpu-production
cd gpu-production
git rev-parse HEAD
(cd gpu_handoff && sha256sum -c SHA256SUMS)
OPENBLAS_NUM_THREADS=1 python3 gpu_handoff/verify.py
```

Open trials and equipment directly in Blender 4.5.17 LTS. Append the Action datablocks from actions/*.blend onto matching rigs using the same-stem JSON maps. The 53-joint human and 76-joint atlas cannot share raw joint indices. The Android app uses neither trial. Do not overwrite a live GLB.

## Private reconstruction

Keep the owner's recovery directory outside the checkout. No authenticated Drive link is needed. Compare the local files with FILE_INVENTORY.csv and verify the supplied master checksum and all sidecars before extracting. Use a fresh disposable parent directory containing the public checkout as gpu-production. Replace the placeholder below with the local recovery directory.

```bash
set -e
KIT=/path/to/BEAST_DRIVE
(cd "$KIT" && sha256sum -c SHA256SUMS && sha256sum -c *.sha256)
git bundle verify "$KIT/BEAST_MODE_3D_GPU_HANDOFF.bundle"
cd ..
unzip -nq "$KIT/BEAST_MODE_3D_MASTER_G4_review02.zip" -d review02
unzip -nq "$KIT/BEAST_MODE_3D_MASTER_G4_review03.zip"
unzip -nq "$KIT/BEAST_MODE_3D_MASTER_FINAL_GPU_HANDOFF.zip"
unzip -nq "$KIT/BEAST_MODE_3D_GPU_EXIT_DELTA.zip"
for folder in review03 handoff exit_delta; do (cd "$folder" && sha256sum -c SHA256SUMS); done
cd gpu-production
export HANDOFF="$(cd ../handoff && pwd)"
export OPENBLAS_NUM_THREADS=1
python3 ../exit_delta/inventory.py
python3 tools/local_gpu_pipeline/production/rescue_jobs.py barbell_back_squat
```

Review01 is archival. Review02 supplies original models, equipment and atlas sources. Review03 supplies appearance studies and the 2K tiles. Final handoff supplies the base motion scenes and the 4K maps. Exit delta supersedes the two registration trials only. The bundle reconstructs the **older** GPU and sync checkpoints offline and excludes this integration branch. Inspect its refs with git bundle list-heads. Retain the original release notices.

## Reproduce the controls and export

Run from the checkout root in a disposable copy. Set BLENDER to your local executable. Output goes under gpu_handoff/registration, separate from tracked trials. Keep validation assertions enabled.

```bash
export BLENDER=/path/to/blender
R=gpu_handoff/registration
for step in fit rebase audit mobile; do
  "$BLENDER" -b --factory-startup --python-exit-code 1 -P "$R/$step.py"
done
python3 "$R/check_mobile.py"
python3 "$R/world.py"
```

Editing, checksum checks, registration, GLB export and inspection work on CPU. Existing materials are packed or embedded. Configured Cycles OptiX baking and rendering require compatible NVIDIA hardware. Optional diagnostic rendering uses the following additional commands and DejaVu Sans.

```bash
"$BLENDER" -b --factory-startup --python-exit-code 1 -P "$R/render.py"
python3 "$R/boards.py"
```

## Google AI Studio

In Build → New app use the prompt's + menu → Import from GitHub. Authorize Sankeerth28 and choose Project_Beast_Mode. If a branch picker is offered, select sync/gpu-handoff-complete. Confirm the imported revision against git rev-parse HEAD and check for gpu_handoff/ASSET_MANIFEST.json. If only the default branch is available, stop. Google's [Build guide](https://aistudio.google.com/docs/aistudio-build-mode) documents repository import but does not guarantee a branch picker. Use the exact checkout locally for branch-specific work. Avoid the older AI Studio project's push or automatic conversion. Never grant access to the private recovery directory.
