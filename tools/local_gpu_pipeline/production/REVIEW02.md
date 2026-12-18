# Ascension • Checkpoint 02

Open boards A–J. The first six cover proportions, face, garments, contact and movement. G uses the existing atlas at mid-cycle. H compares full and reduced mobile topology. I and J cover Warrior adaptations and equipment. The clips use actual OptiX renders. Squat previews sample every third frame and hold the last sample briefly at the loop. Use the GLB for precise timing. The 90° squat camera intentionally shows plate occlusion.

## Decisions

Review the body silhouette and face independently. Inspect hair edges, shared beard texture, sleeve gaps, shoe bends, shirt and waistband seams. Assess wrist, bar, elbow, knee, spine and support positions in motion. Decide whether to continue the guardian designs or change their silhouettes. No visual, clinical, technique or physical-device approval has been recorded. No public distribution or application integration is authorized here.

The male, female and neutral labels identify contour studies only. Body parameters, MPFB target weights, tint and kit are selected in refine.py. The current presets share underlying eyes, lip and skin textures. Garments are fitted mesh sections with thickness, not interchangeable garments over a complete body. Hair is a separate scalp shell. This is an art iteration. Further face, eyelid, hand, anatomical attachment, cloth and footwear work remains. Full texture baking, new normal maps, and independent hairstyles remain outstanding. Blender procedural shader details may differ in mobile exports. The squat retains the original rig motion. The plank has a corrected leg angle for the longer shoe. Neither is certified technique.

Armour uses the C4 modular parts and inherited action library. God retains the helmet. Goddess and neutral hide it. The exposed-head versions share the base armour fit. Idle clips exported, victory and evolution remain in source. The helmeted export reports −143 mm raw mesh Y. Keep it for inspection only. The seven equipment and stage studies have no mechanical certification. The cable, ergometer linkage and strap interactions still need rigging.

## Mobile decision

Filament 1.56.0 Animator applies an indexed animation to its own instance. Use a shared time in seconds modulo duration and update bone matrices after sampling. The grouped natural prototype checks joint identity and inverse binds before mapping plank channels onto the squat rig. Both clips imported into Blender. Toggle the bar, mat and platform separately by node name when switching. Merely selecting a clip will leave both props present. Filament source reference https://github.com/google/filament/blob/v1.56.0/libs/gltfio/include/gltfio/Animator.h . No Android execution was performed.

A standalone natural pair uses 7.448 MB. Extrapolating the pair average gives 29.79 MB for eight and 458.05 MB for 123. Three separate bodies triple those estimates. With three natural variants and one shared atlas per exercise covering the four other modes, the sampled pair totals 34.12 MB, about 136.5 MB for eight or 2.10 GB for 123. These are storage scenarios, not forecasts.

B shared geometry and detached channels needs explicit retargeting or a runtime loader. The baked plank sampler data added 10,020 binary bytes before JSON, gear and metadata. C grouped clips use 4.046 MB for this pair. Repeating the same pair as independent groups gives 16.18 MB for eight or 250.82 MB for 62 groups. Three bodies plus a standalone atlas pair per group give approximately 23.91, 95.66 and 1482.9 MB respectively. The atlas provides four material and visibility variants without four full geometry copies. The cutaway still needs side grouping at runtime.

D recommended hybrid uses grouped assets for compatible bodies and separate complex equipment exceptions. Cost depends on reuse. With half standalone and half paired by count, one-body estimates are roughly 5.75, 23 and 354 MB for 2, 8 and 123 exercises. Load a single group at a time. Each natural pilot texture set requires about 13 MiB at base RGBA8 or 17.3 MiB with full mipmaps, before geometry and driver allocations. Primitive counts approximate submissions, not measured draw calls. See mobile02.json and group02.json.

The atlas rest warning is from mesh-local positions before the skin transforms. Original sampled world-space data in animated-audit.json shows positive minima. Do not shift the already posed skeleton to compensate. Phase02.json compares raw world-space landmarks at every frame. Phase matches, positions differ. The cutaway and focus use actual catalogue selections. Gold conveys no physiological intensity.

## Provenance

Project C4 Warrior and hm08 derivative use the supplied project MIT license and existing lineage records. The original hm08 snapshot revision is unknown. MPFB 2.0.18 installed extension metadata declares GPL-3.0-or-later. Core graphics are CC0 according to https://static.makehumancommunity.org/about/license.html . Only target-derived edits are used. Extension code is excluded. Poly Haven assets are unused. https://polyhaven.com/license states CC0 for assets. No new model weights were used.

human-muscle-rig © 2026 Robin Neubauer, licensed under CC BY 4.0 (https://creativecommons.org/licenses/by/4.0/). Adapted from BodyParts3D, © The Database Center for Life Science licensed under CC Attribution 4.0 International (https://dbarchive.biosciencedbc.jp/en/bodyparts3d/).

Version 1.0.0 uses BodyParts3D release 4.0. Preserve the credit, links and modification notice in derivatives and eventual credits. Source geometry was remeshed upstream. Study adaptations remove the proxy, regroup tissues, change materials and animate the rig. CC BY 4.0 does not impose ShareAlike. Retain the separate Android exclusion until reviewed. Consult folder 15 for attribution, metadata and the earlier register.

## Portable work

Keep both ZIPs and their SHA-256 sidecars on owner-controlled storage. Verify with sha256sum -c on Linux or Get-FileHash on Windows. Extract into a fresh location. The master uses the same root name as review 01. Open *_02.blend with Blender 4.5.17. Packed editing is possible without OptiX. Files without the new suffix or mobile02 directory include the previous checkpoint. Treat the old README as review 01 history.

For regeneration use a separate copy. Place the extracted library under review02 alongside a working directory containing the tools tree from folder 13. In this working directory create workstation_artifacts/review02/candidate. Set BEAST_OUTPUT_DIR to the absolute workstation_artifacts/review02 path, BEAST_BLENDER_EXE to Blender, MPFB_TARGETS to the MPFB 2.0.18 data/targets folder and REVIEW_FONTS to DejaVu. Use Python and FFmpeg versions in folder 14. Run production/run.py refine guardian mobile02 through Python from tools/local_gpu_pipeline, using the working directory as current directory and the full relative script path. Next run compress02.py, group02.py, run.py studio02 sync02, then boards02.py. Rendering requires compatible OptiX hardware. Existing archives are sufficient for editing without the extension.

The jobs02 folder preserves 123 manifest IDs, original motion types and six preliminary movement specs. queue02.py resumes explicitly configured trusted jobs only. No new jobs are approved. The six still need authored IK and contact tests. Estimate one to two GPU minutes for another similar low-sample visual pass on this system once assets exist. Allow multiple artist review sessions for the remaining character, motion, equipment and anatomical work. No reliable date for production acceptance is established.
