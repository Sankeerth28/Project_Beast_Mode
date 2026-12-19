# Ascension 03 • development review

Open review/motion1.png and motion2.png for eight motion and equipment panels. Use the squat and plank boards for the other two motions and their five visualizations. MP4s run at 12 fps. Only natural and muscle views have full pilot loops. UV cell labels in reports identify structures. Color does not measure activation. Do not release or replace existing assets.

The owner accepted 02 human foundations conditionally for development. Faces, hair, clothing edges, footwear, fingers and modular equipment need review. The three appearance studies share underlying eyes and topology. Smoothed body-derived clothing is temporary. Socks are part of the footwear. The four 2K material studies are separate tiles. The armour studies use head and body attachment points. Explore rank changes through replaceable crests, shoulder sets and trim after silhouette approval.

## Open issues

Only ten of sixteen GLBs pass the current structural check. Three static humans deliberately require no clip. Both atlas files, both bench exercises and both cable machines fail mesh-local bounds. Consult reports/world-floor-mm.json for separate evaluated world minima per object at 24 Hz. A low point alone cannot verify contact, balance, equipment mechanics or technique. The split squat backrest dips below ground and the squat atlas loses contact. Trials in the master archive reset the backrest and retain the original foot height. These are unrendered, unexported experiments. Joint-head alignment by translation cannot prove correct articulated deformation. Check hands, neck, shoulder and hip contacts, finger closure, fabric clearance and load paths before expansion. No device, professional or final visual approval.

## Editing and reconstruction

Use Blender 4.5.17 LTS on Linux or Windows to open masters directly from the extracted master ZIP. Check SHA256SUMS from review03. Use the inputs folder for reconstruction. Work on a scratch copy. Place inputs/review02 alongside review03 and create a sibling work directory containing scripts/tools copied as tools. From work set MPFB_TARGETS to the absolute inputs/mpfb/targets directory, BEAST_OUTPUT_DIR to absolute work/workstation_artifacts/r3 and BEAST_BLENDER_EXE to Blender. Create raw and candidate under that output. Python 3.14 with Pillow and NumPy, FFmpeg, ffprobe and DejaVu fonts are used for checks and boards. Set REVIEW_FONTS if needed. Use the prior environment record in inputs/review02 and the current CSV telemetry. Linux packaging also uses zstd and the installed MPFB data tree.

Run python tools/local_gpu_pipeline/production/run.py followed by one stage name at a time. Order is drive03, look03, pilots03, six03, register03, layers03, forged03, bake03, exchange03. Several stages render during generation and require working Cycles OptiX. Use TEST_GROUND_LOCK=1 only with register03 to produce the alternative geometry, then run trial03. Run check03.py and publish03.py directly with Python, world03 through run.py. Use reports/queues.json for work allocation. Resume at a stage boundary. Capture skips existing frames, so move affected frame folders aside in scratch before changing poses. Do not mix stale renders with new geometry. Reopen03 checks an extracted archive under workstation_artifacts/r3/reopen. Windows can edit directly, use Linux for the original telemetry and packaging scripts.

## Credits

MakeHuman system assets and MPFB core mesh and morph data, CC0. https://static.makehumancommunity.org/assets/assetpacks/makehuman_system_assets.html
Source archive SHA256 b542127a8e25547c7c29c19f2d1d2adb9a664c80396ecd694095dbc8028a0107. No MPFB plugin code included.

human-muscle-rig © 2026 Robin Neubauer, licensed under CC BY 4.0 (https://creativecommons.org/licenses/by/4.0/). Adapted from BodyParts3D, © The Database Center for Life Science licensed under CC Attribution 4.0 International (https://dbarchive.biosciencedbc.jp/en/bodyparts3d/).
https://github.com/robin38n/human-muscle-rig/releases/tag/v1.0.0
Changes include motion retargeting, alignment, material selections, rendering and mobile conversion. Retain credits and notices in derivative works. See licenses for inherited records. Public distribution remains pending review.
