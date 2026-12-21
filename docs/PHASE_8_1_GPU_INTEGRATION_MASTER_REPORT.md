# Phase 8.1B–8.4A · local integration record

**COMPLETE for automated DEV packaging. Physical acceptance NOT TESTED. Production promotion BLOCKED.**

## Checkpoints and scope

Branch `feature/phase-8-1-gpu-exercise-dev` from `fix/phase-8-0-2-verification` at `0566f54dd1c9126ac04022d2342a97140b271ff3`. Expected origin Sankeerth28/Project_Beast_Mode confirmed locally. Initial index empty. Recorded original Git tree fingerprints and verified handoff before changes.

| Stage | Status and checkpoint |
|---|---|
| A | COMPLETE · 33fd9b9 preserved isolated DEV and prior reports |
| B | COMPLETE · 5b2c832 shared viewer and plank |
| C | COMPLETE · 5281ff8 squat |
| D | COMPLETE · 72e1dd3 six other mobile LODs |
| E | COMPLETE in code · 68c34af adjusted framing and tested timer independence. Physical rendering NOT TESTED |
| F–G | PARTIAL · [contracts, evidence and registration gates](PHASE_8_2_8_3_FOUNDATION_STATUS.md). Atlas integration BLOCKED. No exercise-specific scientific or professional sign-off |
| H | COMPLETE inventory · [123 catalogue rows](PHASE_8_1_READINESS.csv), eight DEV, 115 awaiting new candidates |
| I | COMPLETE byte accounting. Device performance NOT TESTED |
| J–K | COMPLETE automated verification and [device checklist](PHASE_8_1_GPU_DEVICE_ACCEPTANCE.md). All manual cases NOT TESTED |
| L | Local checkpoints only. No remote writes |

Final built source HEAD `68c34afe5c7eaec6088a557762ebe214b88606fd`. The final documentation-only HEAD is the commit adding this file. Resolve it with `git log -1 --diff-filter=A --format=%H -- docs/PHASE_8_1_GPU_INTEGRATION_MASTER_REPORT.md`. Its own hash cannot be embedded in its contents.

## Artifact

- `D:/Project_Beast_Mode/app/build/outputs/apk/dev/app-dev.apk` · Beast Mode DEV · `com.aistudio.beastmode.gkpxqv.dev` · 2.4.4-beta (21), Room v9.
- 161,473,368 bytes (153.99 MiB), previously 147,221,351 bytes. Increase 14,252,017 bytes. Eight LODs total 18,560,936 uncompressed bytes. LODs plus 795-byte credits occupy 14,234,200 compressed bytes.
- SHA-256 `6483bf630b512eff77a88d54f963091bbdea803601407009ac1caa88dd5dd18b`.
- apksigner verified certificate SHA-256 `11c21af52255bb069f0c913d3cd6d04f75d846949dd3e826fde40bbe4fc305bb`. DEV only, incompatible with personal app updates.

## Pilot manifest

Each filename below has the same bytes under **gpu_handoff/lod/** and **app/src/dev/assets/exercise_pilot/**. APK prefix **assets/exercise_pilot/**. Each has one clip named exactly as its stem. No candidate blocked from controlled inspection.

| File | Bytes | Seconds | Triangles | Channels | SHA-256 |
|---|---:|---:|---:|---:|---|
| forearm_plank.glb | 2015760 | 4.000000 | 21783 | 159 | `b7358da4273eb127489e6602ab70a15c4b860c74a825cbc5a2dfa94991d74914` |
| barbell_back_squat.glb | 2564304 | 3.166667 | 33611 | 160 | `c5de8ca50c2cb880caa011e576bcaf449d56d2d3cf336be5688a40fbf94eed78` |
| bulgarian_split_squat.glb | 2087468 | 3.000000 | 22887 | 159 | `0acafe1cf4b97d6b68c4cd7efeca19fac0fad5720d742920d31b49e69c438d66` |
| conventional_deadlift.glb | 2564184 | 3.000000 | 33611 | 160 | `5117308d85118e638fb5f0d75479a588156ae77d1b64acc90c7429c76054066e` |
| incline_db_press.glb | 2640244 | 3.000000 | 37167 | 173 | `7b46ba416d189e4b4f9c660dfa7ca6721c22e65a565e5cb5b62c4af3f6ae39bd` |
| lat_pulldown.glb | 2427880 | 3.000000 | 29687 | 167 | `da9d0f25290751f1b66f922a1a933158f19f55111926ecc95c681b3e8d70a371` |
| push_up.glb | 2034496 | 3.000000 | 21927 | 159 | `cdbe14298eb32cb4bc04d5b28153712a570f688b6c93f13c148b04f8156e5f01` |
| rowing_ergometer_intervals.glb | 2226600 | 3.000000 | 25947 | 164 | `226e433613f200eb048c852e5d2ad50e60fdab6e9cd3bc0583f9d227f82f8003` |

GLB 2 headers, lengths, job mappings, clip accessors, 53-joint skins, inverse bind counts, weight/joint attributes, primitive materials and equipment nodes inspected. Each has six embedded 512 × 512 PNG images. Optional KHR_materials_specular, no required extension. Filament 1.56.0 UbershaderProvider remains unchanged. See [8.1A](PHASE_8_1A_GPU_EXERCISE_READINESS.md) for compatibility limits. Check highlights, transparency sorting, eyes, garment seams and deformation in motion. Structural checks cannot establish shader fidelity or proper skin deformation.

## Viewer and risks

Expanded 3D opens the catalogue original. Choose **Inspect human preview** with supported graphics. The inline viewer, production mappings and tracking are unchanged. The DEV action requires the build type, exact ID and opt-in. One keyed Filament viewport loads on demand. SHA-256 and size are checked off the UI thread before attachment. Animation name, count and duration are checked at attachment. Recoverable errors select the original, then the existing static/error path. Native crashes and silent visual defects cannot be caught this way.

Existing play/pause, replay, 0.5/0.75/1×, orbit, pinch, zoom buttons, four presets and reset are reused. Preview adds seek while paused, loop toggle and stop at end. Presets come from existing camera metadata. A smaller normalized extent allows margin at the 36° field of view. Verify clipping at every pose. Human mode bypasses mannequin transforms and coloring. Existing technique cues remain project guidance. No phases or workout time derived from playback.

Lifecycle observers pause on stop, surface callbacks recreate swap chains, disposal releases assets, materials, loaders and engine. Reuse the 8 MiB byte cache. Estimated RGBA8 texture payload is 6 MiB per active pilot, about 8 MiB with full mipmaps. Heap GLB, direct copy, decoded images, native geometry and driver memory are additional. No measured peak, FPS or battery claim.

## Contact and motion review

Handoff contact diagnostics end with zero drift for all eight. This does not guarantee smooth velocities. Distances below are diagnostic proxies in mm, not validated contact gaps.

- Plank mat, 4 s breathing motion. Upper body to mat 1.934 at endpoint, shoe minimum 19. Check hands, elbows, toes and neck. Independent workout hold.
- Squat platform and 2200 mm bar, no rack shown. Sampled GLB world transforms at start, midpoint and end show pelvis Y 1.014 → 0.589 → 1.014 m. Midpoint thigh/calf joint Y 0.590/0.522 m. Root Y/Z 0.040/−0.064 → −0.238/−0.740 m and back. Left foot origin stays near Y 0.114 m. Hand origins at X ±0.39 m descend from Y 1.427 to 0.970 m. Shoe minimum about 19, knuckle-to-shaft proxy 53.84. Inspect wrist angle, depth, support and floating feet. No depth certification.
- Deadlift platform/bar. Check grip, shin clearance and plates at floor.
- Incline press paired bells and bench. Check independent grips, head, back and pelvis.
- Pulldown pads, grip and stack. Check seated feet and cable path, cable proxy 5.
- Push-up mat. Check palms, toes and trunk, upper-body proxy about 1.01.
- Split squat bench support, no separate dumbbell nodes despite catalogue equipment. Check side, rear shoe and lead sole. Shoe-to-seat proxy about 0.995.
- Rowing sliding seat, rail, footplates, handle and cable. Check timing and cable proxy 5. Clip does not record distance or time.

The corrected squat/plank control origins leave anatomical surfaces practically unchanged. Native wrist, foot and toe discrepancies persist. No atlas, anatomical action, hero LOD, archive or review footage added. Natural credits accompany assets in CREDITS.txt. Retain project and MakeHuman CC0 lineage per [rights record](../gpu_handoff/licenses/README.md). Review redistribution independently.

## Verification evidence

- Gradle exposes testDebugUnitTest, no testDevUnitTest. Initial unsupported task lookup failed before execution. Focused debug GpuPilotTest passed 2/2 plank, 3/3 squat, 4/4 eight pilots and 4/4 after refinement. Tests exercise explicit variant selection, missing/failed choice, byte corruption, catalogue fallbacks, timing and synthetic planned versus performed 60 s hold. Actual native error injection remains manual.
- Offline Gradle 9.3.1, JDK 21, D:\b802 temporary directory, two workers, no parallel projects. Combined `:app:testDebugUnitTest :app:lintDebug :app:assembleDev --offline --no-daemon` succeeded in 11m 8s. XML totals 356 passed, 0 failed, 0 errors, 0 skipped. Lint 0 errors, 197 warnings unchanged. SDK XML version warning nonfatal.
- ZIP integrity passed. All 129 baseline GLBs byte-identical to verified Step 3 debug APK, 137 total. Extra assets versus debug are the eight verified pilots, credits and two Android dexopt profiles. Existing MP4 hash identical. Original Git trees unchanged, 123 exercise models, 123 thumbnails, 30 portraits, 18 handoff GLBs. Unmodified verifier passed before and after, independently rehashed 187/187 entries.
- aapt2 confirms non-debuggable isolated package, no shared UID, Internet, Health read, Firebase init provider, cloud config strings, broad storage, SEND or deep-link schemes. Backup flags false, 18 transfer/backup exclusions. Three DEV authorities (fileprovider, mlkitinitprovider, androidx-startup) disjoint from production, 15 widget receivers and four DEV shortcut targets. DEV bytecode guards cloud transport and returns from AppCheck setup. No live requests.
- Production ID com.aistudio.beastmode.gkpxqv, signing, version, database and original assets unchanged. Shared viewer code is compiled into other variants with previews gated off. No production install or runtime acceptance.
- Reviewed explicit staged paths and added text for secrets, private data, storage links and generated files. No flagged material. Git diff checks and fsck passed on source checkpoint. Workstation exclusions remain local. No device use, external publication or release approval.
