# Phase 8.1A — GPU exercise integration readiness

**Decision: permit planning for a reversible DEV preview of the two natural LODs only.** Neither has Android visual, anatomical, technique or release approval. Both anatomical overlays remain blocked. No assets were integrated.

| Stable ID | Verdict | First acceptance gate |
|---|---|---|
| `forearm_plank` | First DEV pilot after approval. Smaller, fewer moving parts, no bar | Inspect elbows, forearms, wrists, hands and shoe support on the mat throughout breathing |
| `barbell_back_squat` | Conditional second DEV pilot after the first viewer passes | Inspect both soles, bar contact, grip, squat depth, equipment framing and loop under movement |

Scope is local branch `fix/phase-8-0-2-verification` at `0566f54` plus uncommitted Step 4A DEV work. Android 2.4.4-beta (21), Room v9. The unchanged `python -B gpu_handoff/verify.py` exited 0 with 187 checksum entries, 123 jobs and 18 experimental GLBs. Status records eight candidates, 115 blocked jobs and zero approved. No Gradle build, Blender run, asset regeneration, archive download, app edit or installation.

## What is actually present

All paths are repository relative. [ASSET_MANIFEST.json](../gpu_handoff/ASSET_MANIFEST.json) records hashes, archive members and provenance. [GPU_HANDOFF_STATUS.json](../gpu_handoff/GPU_HANDOFF_STATUS.json), [FILE_INVENTORY.csv](../gpu_handoff/FILE_INVENTORY.csv) and [restore notes](../gpu_handoff/RESTORE_INSTRUCTIONS.md) distinguish the synchronized subset from private recovery files.

For each exact ID below, the two paths are `gpu_handoff/exchange/<ID>.glb` and `gpu_handoff/lod/<ID>.glb`. Each contains a single clip named exactly as the ID. Sizes are file bytes. Duration is from animation input accessors.

| ID | Exchange | LOD | Seconds |
|---|---:|---:|---:|
| barbell_back_squat | 8,752,068 | 2,564,304 | 3.166667 |
| forearm_plank | 8,203,532 | 2,015,760 | 4 |
| bulgarian_split_squat | 8,275,240 | 2,087,468 | 3 |
| conventional_deadlift | 8,751,948 | 2,564,184 | 3 |
| incline_db_press | 8,828,012 | 2,640,244 | 3 |
| lat_pulldown | 8,615,644 | 2,427,880 | 3 |
| push_up | 8,222,268 | 2,034,496 | 3 |
| rowing_ergometer_intervals | 8,414,372 | 2,226,600 | 3 |

- Per-ID metadata lives in `gpu_handoff/jobs/<ID>.json`. These are unapproved records. Never execute their steps. The 10 paired Blender action libraries and JSON bindings use `gpu_handoff/actions/<stem>.blend` and `gpu_handoff/actions/<stem>.json` for the eight IDs and two additional stems ending in `_atlas`. Equipment sources are `gpu_handoff/equipment/Pulldown.blend` and `gpu_handoff/equipment/Ergometer.blend`.
- **Corrected trials present.** The final delta supplied `gpu_handoff/exchange/barbell_back_squat_atlas.glb` (6,179,776 bytes, 179,064 triangles) and `gpu_handoff/exchange/forearm_plank_atlas.glb` (5,611,620 bytes, 167,236 triangles). Matching editable files are `gpu_handoff/trials/barbell_back_squat.blend` and `gpu_handoff/trials/forearm_plank.blend`. Muscle, skeletal, connective and focus layers are inside these trials. No separate mobile anatomy LOD was found. The atlas clips use the unsuffixed IDs and natural clip durations. These are 76-joint control corrections. There is no evidence of a replacement natural-human pair with corrected contact.
- The checkout contains extracted delta members, including `gpu_handoff/registration/{fit,rebase,audit,mobile,check_mobile,world,boards,render}.py` and the two registration reports. The private archive `BEAST_MODE_3D_GPU_EXIT_DELTA.zip` (31,674,450 bytes) is inventory-listed, absent from the checkout. Its recorded SHA-256 is `7698d01dbdb3821c24ce7624d44aded5e5483c2a6d45097cc925acc1340af9dd`. No independent archive verification. Natural variants retain the earlier handoff provenance. Do not apply earlier Atlas76 actions to rebased trials.
- **Texture location.** The natural pilots embed PNGs for eyes, brows, lashes, shoes, hair and skin. There is no separate texture atlas package in the synchronized handoff. The restore notes place 2K tiles in `BEAST_MODE_3D_MASTER_G4_review03.zip` and 4K maps in `BEAST_MODE_3D_MASTER_FINAL_GPU_HANDOFF.zip`. Those private archives are unnecessary for loading the self-contained GLBs. The anatomical GLBs have no embedded images. An anatomical atlas is distinct from a texture atlas.

## Pilot file and motion checks

| Exact proposed input | SHA-256 |
|---|---|
| `gpu_handoff/lod/forearm_plank.glb` | `b7358da4273eb127489e6602ab70a15c4b860c74a825cbc5a2dfa94991d74914` |
| `gpu_handoff/lod/barbell_back_squat.glb` | `c5de8ca50c2cb880caa011e576bcaf449d56d2d3cf336be5688a40fbf94eed78` |

The live [exercise manifest](../app/src/main/assets/models/exercise_3d_manifest.json) and `app/src/main/java/com/example/ui/three_d/Exercise3DStageDEManifestEntries.kt` map the same IDs to these unchanged fallbacks.

| ID | Original path under app/src/main/assets | Bytes | Original clip | Seconds |
|---|---|---:|---|---:|
| forearm_plank | `models/forearm_plank.glb` | 185,532 | ForearmPlank_IsometricHold | 4 |
| barbell_back_squat | `models/barbell_back_squat.glb` | 229,784 | BarbellBackSquat_Rep | 3.2 |

Use stable IDs and explicit paths. Other IDs can differ from filenames, for example `incline_db_press` maps to `models/incline_dumbbell_press.glb`. The job's 3.2 s squat is catalog timing. Use the loaded clip's 76/24 s for playback. Plank loops over 96/24 s. Neither clip measures exercise duration.

Read-only inspection of the six pilot files confirmed GLB 2 headers, JSON/BIN lengths, in-range triangle indices, one skin per file, four or fewer nonzero influences per vertex, joint indices in range, weight sums within 0.000001 of one and finite nonsingular inverse bind matrices matching joint counts. Natural exchange and LOD joint order matches per exercise, and the 53 names match their JSON bindings. The existing 21-joint assets, Human53 and Atlas76 require their own clips, skin and bind matrices. No joint-index reuse. Matrix validity does not prove correct deformation.

Natural squat has 160 animation channels including bar motion, plank 159. Atlas variants have 229 and 228. Time keys increase and all sampled channel endpoints match exactly across the six files. Natural tracks use LINEAR and STEP. The [contact report](../gpu_handoff/reports/contact.json) ends at zero drift for both motions. Maximum inter-frame vertex steps are 23.274 mm squat and 0.084 mm plank. Matching endpoints do not establish smooth velocity, stable grip or absence of interpolation artifacts.

### Grounding and anatomical registration

The contact script reports absolute shoe height. The rubber surface is 18 mm high and decorative trim reaches 18.25 mm. A separate CPU check applied animated joint world transforms and inverse binds to LOD vertices at all 77 squat and 97 plank keyed frames. Values below use the rubber plane. They are vertical minima, not collision, pressure, sliding or force measurements.

- **Squat.** Handoff left/right shoe minima 18.976–19.014 mm correspond to roughly 1 mm clearance. The LOD shoe minimum is 0.866–0.903 mm above rubber. Exact planted contact remains unproven. Check heel and toe drift independently. The model contains the platform and 2,200 mm bar assembly. No rack mesh was identified despite the catalog equipment label. Knuckle-to-handle-center YZ distance 53.842–53.844 mm is a proxy, not the grip surface gap. Inspect shoulder support and both wrists at the bottom and during reversal.
- **Plank.** Handoff shoe height is 19 mm. LOD shoes clear rubber by 0.951 mm. Skin vertices grouped by dominant forearm joint reach 0.066–1.934 mm above it and dominant hand vertices 1.584–3.453 mm on both sides. Finger groups are distinct. Check mat border overlap, elbow and palm contact, toe support, neck and breathing. Small vertical gaps do not prove correct hand or foot registration.

[World-space glTF report](../gpu_handoff/reports/mobile_world.json) and [Blender summary](../gpu_handoff/reports/summary.json) compare the natural and anatomical trials. Measurements below are maxima in mm. Root, pelvis, hand and foot use mobile results. Toe proxies and maximum vertex drift use Blender results.

| Motion | Root before → after | Pelvis before → after | Native hand/wrist after | Native foot after | Toe proxy | Atlas surface drift |
|---|---|---|---:|---:|---:|---:|
| Squat | 182.016 → 0.00029 | 61.274 → 3.996 | 13.501 | 30.748 | 43.521 | 0.001255 |
| Plank | 165.975 → 0.00029 | 60.209 → 5.005 | 6.000 | 33.998 | 50.851 | 0.001301 |

Bind compensation moved control origins while leaving surfaces practically unchanged. Plank hands fall within the 10 mm landmark target, squat wrists and both exercises' feet exceed it. Tool sockets cannot substitute for native joints. Neither overlay meets the registration gate. No claim of anatomical fit, technique accuracy or measured muscle recruitment follows from these numbers. See [known defects](../gpu_handoff/KNOWN_DEFECTS.md) and [science scope](../gpu_handoff/SCIENCE.md).

## Android compatibility and cost

The project pins Filament/gltfio 1.56.0. Under `app/src/main/java/com/example/ui/three_d/`, `FilamentExerciseViewport.kt` uses UbershaderProvider, ResourceLoader, animation index 0 and bone updates. Natural pilots use only optional `KHR_materials_specular` with scalar specularFactor and no required extension. The pinned [AssetLoader](https://github.com/google/filament/blob/v1.56.0/libs/gltfio/src/AssetLoader.cpp) and [UbershaderProvider](https://github.com/google/filament/blob/v1.56.0/libs/gltfio/src/UbershaderProvider.cpp) implement specular handling. The pilots have none of the conflicting unlit, specular-glossiness, sheen, volume or clearcoat combinations. Structural compatibility is plausible. Check highlights, skin and metal response, UVs, shadows and three BLEND materials per natural pilot for sorting or halos on-device. Do not strip the extension or assume visual equivalence. Atlas files declare no material extensions.

| Natural pilot | Exchange → LOD triangles | Exchange → LOD embedded texture estimate |
|---|---:|---|
| Squat | 106,266 → 33,611 | 15 → 6 MiB |
| Plank | 94,438 → 21,783 | 15 → 6 MiB |

Each exchange pilot has three 512² and three 1024² PNGs. Each LOD has six 512² PNGs. Estimates assume RGBA8, before mipmaps, roughly 20 or 8 MiB with full mip chains. Both LOD files total 4,580,064 bytes before packaging. The 8 MiB `Exercise3DAssetCache.kt` byte cache can hold the pair. The exchange squat alone exceeds it. Direct buffer copies, decoding, mesh buffers, skinning and GPU textures add costs outside the cache. No measured device budget yet.

## Rights and packaging gates

Follow [handoff rights](../gpu_handoff/licenses/README.md), [source records](../gpu_handoff/licenses/sources.json), [upstream notice](../gpu_handoff/licenses/human-muscle-rig.NOTICE.md), [project asset licenses](3D_ASSET_LICENSES.md) and [anatomical exclusions](HUMAN_ANATOMICAL_ASSET_LICENSES.md). Preserve Warrior base, eye and rig provenance, project-authored contributions and MakeHuman CC0 source records. Review the derivative as a whole before distribution.

Atlas lineage includes human-muscle-rig v1.0.0 © 2026 Robin Neubauer, adapted from BodyParts3D © The Database Center for Life Science under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). Carry source links, notices, license and descriptions of changes with derivatives including metadata, bindings and actions, and provide in-app credits before any approved redistribution. The local `AscensionHuman3dExchangeContract.kt` checks a specific schema, checksum, validation, animation, license tokens and a 1024 px texture ceiling. CC BY alone is outside its allowed tokens. The handoff manifest is not that exchange schema. Do not relabel assets or weaken the gate. Keep all anatomical data out pending rights, registration and compatibility review.

## Minimum proposed implementation after approval

1. Start with plank only. Use a DEV-only asset root such as `app/src/dev/assets/exercise_pilot/` with only the approved LOD and provenance. Add squat only after the first pilot passes. Never include the entire handoff as an asset source. Keep production, the 123 catalog identities, thumbnails, tracking and RPG Ascension character/sanctuary assets untouched.
2. Resolve an explicit DEV-only ID allow-list at the educational viewer boundary. Opt in to a labelled experimental preview. Supply variant-specific path, hash, size, clip, rig, triangle count and camera framing. Keep original spec accessible. Reuse the card and fullscreen session. No parallel renderer or workout engine.
3. Lazy-load on demand via the existing single-flight cache on IO. Reject stale load tokens. Validate integrity, clip count, expected name and duration before presentation. Use the loaded animator duration, pause/resume, speed and existing orbit/zoom controls. Add a normalized scrub control that pauses advancement, applies the chosen pose and updates bones. Test bounds over the entire motion because current framing uses the asset bounding box.
4. Keep one live model. On attach, resource, animation or recoverable rendering failure, release partial resources, retry the original once, then show its thumbnail and a clear error. Preserve performance mode. On navigation, background or disposal, stop frame callbacks and release resources through the existing session lifecycle. Avoid retry loops. Keep a preview-off switch for native crashes or memory pressure.
5. Verify DEV packaging and absence from production. On an approved isolated device compare original and pilot cold/warm load, frame-time percentiles, jank, PSS/native and GPU memory where available, thermal behavior and repeated open/close recovery. Exercise rotation, sleep, background, scrubbing, speed changes, full orbit, failure injection and fallback. Inspect side/front/rear views and loop boundaries in slow motion. Record hardware, OS, GPU, build and asset hashes. Require owner and independent technique review before instructional use.

**Next decision:** approve a single DEV-only natural plank preview with the original fallback and device measurements. No queue expansion or anatomical integration.
