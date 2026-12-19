# Ascension • G4 review 01

This is a two-movement visual review. Keep the synchronized Android models, rank art, Warrior and Sanctuary unchanged. The existing application release block still applies. No exercise library expansion until visual acceptance.

## Start here

Open `12_rendered_previews/review.jpg`, then play each exercise's `natural_24fps.mp4` and `muscle_24fps.mp4`. Use `angles.jpg` for simultaneous views and `detail.jpg` to inspect contact. The 12 fps clips rotate the camera. The fixed-camera plank holds its position with a small breathing motion. The squat has a 76-frame period at 24 fps. Frame 77 closes the loop. The plank uses 96 frames with a closing key at 97.

Select any of the three studies in `01_human_foundations`. Select AscensionHumanBody and use the Hip and shoulder contour shape key. Values 0, 0.52 and 1 are exploratory proportions independent of identity. They share a face, hair, fitted materials and 53-joint bind pose. These silhouettes need additional art direction and joint tests, especially the shoulder and hip fit of the alternative contours. The new suit uses material boundaries on the skin mesh. Separate cloth simulation and footwear were outside this pass.

The editable movement scenes in `04_exercise_master_assets` contain rig and equipment keyframes. Switch visibility of the four Layer objects on the atlas using the Blender Outliner. Focus selects a subset of actual muscle geometry. Gold marks a selection, without implying activation, force, stress or recruitment. The cutaway hides whole tissues by catalogue side. The new skeleton uses the upstream bone meshes, including grouped structures. Catalogue entries and rig joints are different counts. The anatomy has separate proportions, a 76-joint armature and the same phase and timing as the natural rig. Do not superimpose the surfaces as a registered dissection.

Use File → Append → Action on the libraries in `11_animation_library`. Match each armature by name. The bar has its own equipment action in Blender. The GLBs bake it into the same clip as the body. The bar is 2.2 m long excluding the end caps. Plates are 450 mm in diameter. The reusable bar, platform and mat live in folder 08. Append the lighting, camera and floor from studio.blend for an OptiX preview or use another rendering engine for ordinary editing. Folder 09 and the Warrior files in 06 and 07 preserve the prior project work.

## Reconstruction on Linux or Windows

Use a writable extracted copy. Blender 4.5.17 LTS can open the packed scenes without Python setup or an RTX GPU. GLBs are self-contained. Set BEAST_BLENDER_EXE to the Blender executable, including blender.exe on Windows. In a separate Python environment use the NumPy and Pillow versions in folder 14. Install FFmpeg and ffprobe with H.264 support on PATH. Set REVIEW_FONTS to the directory containing DejaVuSans.ttf and DejaVuSans-Bold.ttf. On Windows set PYTHONUTF8=1. Source generation and GLB checks run on CPU. The rendering scripts explicitly require an NVIDIA device and OptiX. No AI model weights, network service, SDK or signing material is required.

In a fresh working directory copy the tools tree from folder 13. Copy `01_human_foundations/human_base.blend` to `workstation_artifacts/intermediate/human_base.blend`. Copy the whole human-muscle-rig-1.0.0 folder from 02 into `workstation_artifacts/atlas/`. Copy the preserved exercise_3d_manifest.json from 05 to `app/src/main/assets/models/` in this scratch directory for the canonical ID check. Run from that directory. Use python3 in place of python where needed.

```sh
python tools/local_gpu_pipeline/production/run.py scenes export foundations render master portable pack
python tools/local_gpu_pipeline/production/lod.py
python tools/local_gpu_pipeline/export_mobile_assets.py --output-dir workstation_artifacts/candidate --bundle-id G4-review01
python tools/local_gpu_pipeline/validate_assets.py --bundle-dir workstation_artifacts/candidate/exchange_bundle/G4-review01 --json-out workstation_artifacts/candidate/validation.json
python tools/local_gpu_pipeline/production/verify.py
python tools/local_gpu_pipeline/production/publish_review.py
```

The output is under workstation_artifacts/candidate. Each Blender stage is separately runnable. Use RENDER_EXERCISES and RENDER_LAYERS with space-separated names to rerender a subset with the render stage. The master stage writes all ten high-resolution stills and four full-cadence sequences. The original G1 scripts are diagnostic references. Their optional MPFB importer builds a simpler skeleton missing the finger and root contract. It cannot directly replace the packed hm08 source. Do not run any installation option.

## Review and integration

The natural exchange in folder 17 is for a future isolated Filament 1.56.0 trial. Verify checksums.sha256 inside that bundle. Use the two existing exercise IDs and the matching clip names. Load only one trial asset at a time. Check animation playback, floor, grip, texture orientation, shoulder deformation, timing, fallback and frame rate on physical hardware before proposing integration. No manifest or application files have been installed. The other GLBs are studies or historical backups. Exclude the CC BY anatomy from the Android exchange pending separate attribution and integration approval.

G1 failed with a 2,011 mm grip drift, cropped plank and negative mesh-local minima. Its 16 material regions and proxy bones do not substantiate detailed anatomy. The replacement uses bone-local rotations, constrained lengths, calibrated hand targets, forefoot weights, fitted ground contacts and independent motion checks. The exchange validator checks raw mesh coordinates. Both atlas files report a local rest-space minimum of −74.2 mm. Their skinned world positions in animated-audit.json pass the support checks. Keep both findings visible. A general-purpose player must apply the skin and the clip.

The independent audit uses all baked samples, not interpolated subframes. It checks support-zone minimum heights and hand vertices against a 14 mm radius shaft. It does not certify whole triangle collision clearance, soft tissue dynamics, grip quality, joint alignment, origins or insertions, or safe lifting technique. Blender exports the highest four influences per vertex and normalizes them. Its shared texture sampler warning and the difference between volume-preserving Blender skinning and mobile linear skinning warrant on-device review. Inspect elbows, toes, wrists, shirt seams and the bar path. Qualified anatomical and technique review is outstanding. No automated check grants visual acceptance.

## Attribution

human-muscle-rig © 2026 Robin Neubauer, licensed under CC BY 4.0 (https://creativecommons.org/licenses/by/4.0/). Adapted from BodyParts3D, © The Database Center for Life Science licensed under CC Attribution 4.0 International (https://dbarchive.biosciencedbc.jp/en/bodyparts3d/).

Source [release v1.0.0](https://github.com/robin38n/human-muscle-rig/releases/tag/v1.0.0). See the [DBCLS license change](https://dbarchive.biosciencedbc.jp/update_histories/180) and folder 15 for the original notice and project license records. The older Android register retains its exclusion. Retain the credit and indicate changes with any adapted model or image. This study removes the upstream surface proxy and clips, changes materials, groups structures, and adds new poses, equipment, lighting and cameras. Upstream generated and mixed structures are identified by origin. No clinical accuracy or endorsement is implied.
