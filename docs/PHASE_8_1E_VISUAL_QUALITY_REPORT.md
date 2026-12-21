# Phase 8.1E · physical feedback and DEV refinement

**Local inspection build. Physical acceptance and professional review remain open.** Source checkpoint 1fa1dbe0339cd82768dac37f3464dba27055787a on codex/phase-8-1e-refinement, based on 2ef776300715b95389570b317028c4705ca2e432. Viewer and corrected candidate checkpoint 30eeb5c. No push, installation or new exercise.

## Evidence boundary

The owner reports prior Android rendering for seven pilots. The attachment contained text only. No screenshots were available for direct comparison and push-up evidence is pending. No physical rendering failure, performance improvement or technique accuracy is inferred. Camera/lighting changes address implementation risks. Mesh results below are independent CPU measurements.

## Findings and corrections

- **Framing.** A shared extent applied to a load-time bounding box could miss moving props or leave uneven margins. The new DEV camera centers a fixed per-clip envelope of animated vertices and equipment. It fits the eight corners against a 36° vertical frustum, using the actual viewport aspect, orbit, a 9% projection margin and a near-zoom limit. Reset uses catalogue-linked pilot metadata. Side defaults for plank, push-up, split squat and rowing. Three-quarter for both barbell movements, incline press and pulldown. The box intentionally reserves room for the entire motion. Extreme aspect ratios, interpolation and device-specific culling still need inspection.
- **Viewer.** Existing expanded dialog retains safe insets, scrolling, loading, fallback and lifecycle management. Compact title, tracking type, persistent DEV warning, expandable limits, responsive stage, pause/play and replay icons, speed, elapsed/total seconds, loop, seek, four presets, orbit, zoom and reset. No mannequin frame controls in human mode. Limits are visible on demand. Bar defects remain visible without expanding. Split squat explicitly identifies the unloaded bodyweight variation. The catalogue and unilateral tracking stay unchanged.
- **Lighting.** Raised neutral sky background RGB from .052/.055/.065 to .17/.18/.20, raised ambient from 24k to 32k, reduced directional key and rim from 96k/50k to 75k/34k and increased fill from 30k to 37k. Existing exposure f/16, 1/125 s, ISO 100 and tone mapping retained. Named fabric materials request roughness .84 where the shader exposes roughnessFactor. Skin, eyes, steel and rubber retain authored materials. Check actual gltfio material names, optional specular response, skin contrast, metal edge detail and hair transparency on hardware. No new shadow pass, lights, ground geometry or textures. Mats and platforms remain the floor references. Contact shadows remain off, so apparent floating needs geometric checks.
- **Timer.** The original panel paused at the target when active, while delayed snapshots could show zero remaining with greater actual time. Non-unilateral DEV isometric holds now cue at the target and continue measuring until explicit pause or confirmation. The display changes to actual time, marks target reached and shows overtime separately. Example for 15 s target after 25 s gives +10 s and Complete set · 25 s. The manual numeric field has its own full-width row. The existing commit callback takes measured seconds. No automatic completion, database changes, historical rewrites or preview clock coupling. Other build types retain their prior timer policy.

## Asset evidence

Run `python -B tools/local_gpu_pipeline/production/pilot_bounds.py` from the root to emit the original measurements as JSON. This reuses the project GLB reader and transforms, applies each skin's inverse binds and four weights, and evaluates rigid equipment at each baked key. 612 poses at 24 Hz, including endpoints. The maximum endpoint vertex displacement rounds to 0.000 mm for all eight. This does not prove velocity continuity. Distances below are in mm. Joint origins are rig controls. Plane gaps and axis-aligned extents are screening proxies. Negative plane gaps alone do not prove collisions.

### Conventional deadlift · partial correction

Both hand origins are at X ±291. The bar center was X −291 throughout 73 poses. A separate DEV candidate centers X at zero in the default translation and all 73 translation keys. Plate and sleeve placement is now symmetric about the lifter. Original bounds X −1393.5 to +811.5 become ±1102.5 for the bar. The platform spans ±1230. Y/Z travel, human deformation and timing are unchanged.

| Candidate | Bytes | SHA-256 |
|---|---:|---|
| gpu_handoff/lod/conventional_deadlift.glb and original DEV copy | 2,564,184 | 5117308d85118e638fb5f0d75479a588156ae77d1b64acc90c7429c76054066e |
| app/src/dev/assets/exercise_pilot/refined/conventional_deadlift.glb | 2,564,148 | 2e0b6c596d695e40dbaea382ddaf4ba3f2da6bff21aa31e2ce87fbf58f435042 |

`python -B tools/local_gpu_pipeline/production/center_deadlift.py` reproduces or verifies the derivative. Source hash pinned. Validator passed without warnings. Before/after checks include all bar extrema, other sampled geometry metrics, grips and endpoint continuity. Original DEV copy retained for comparison, increasing packaged size. The viewer selects only the corrected candidate for this ID. Existing project and MakeHuman CC0 credits in exercise_pilot/CREDITS.txt apply to the derivative.

**Blocked for technique use.** Shaft radius measured from triangles spanning the shaft midpoint is 14. Shaft center Y 257.3–843.7 at fixed Z 118. Lowest plate remains 14.06 above the highest platform plane. Shoes clear it by about 0.79. Pelvis Y 644–995, left knee control Y 512–557 and Z 104–220. The shaft axis intersects central skin triangles at 30/73 samples (zero-based 17–20, 22–32, 40–50, 52–55) and shorts at 36/73. The central test limits X to ±230 to exclude hands. Minimum sampled vertex radial clearance is −12.62 for skin and −9.95 for shorts. Lateral skin bands at absolute X 245–550 reach about −12.9 on both sides consistently, suggesting grip penetration. This is not isolated finger contact evidence. Shift of the bar alone in depth would break grip registration. Re-solve the wrists, grip, knees and hip trajectory together, then retest swept shaft, sleeves and floor contact.

### Other seven pilots

| Pilot | Measurements and remaining work |
|---|---|
| Forearm plank | 97 poses. Skin at elbow and hand depth bands clears the 18 mm reference by 0.07–1.93 and 1.58–3.45. Shoe minimum Y 18.95. Head/neck control heights near 322/344 at start, pelvis 273. Small breathing motion. Inspect actual forearm loading, fingers, toes, neck and trunk. |
| Back squat | 77 poses. Shaft Y 1053–1517, Z −37 to −23. Shoes 0.62–0.65 over platform. Pelvis Y 589–1015 and left knee Z 36–224. Central shaft crosses Tee triangles in 77/77 poses, central skin vertices at least 35 mm outside the shaft radius. Grip bands reach −0.8. Check bar support, wrist rotation, shoulder volume and shirt weights. No rack or setup demonstrated. |
| Incline press | Backrest principal slope 30°. Head-region plane proxy −0.33. Tee proxy about −59 to −56. Seat footprint minimum −150 may include legs. Shoe minimum Y 1.04. Paired grip centers move from X ±405 to ±225 and Y 1044 to 1441. Left elbow control rises from 806 to 1091. Inner hub X gap 358 to −2. Inspect the two end caps, wrist orientation, backrest intersections, seat and shoulder weights. |
| Lat pulldown | Seat plane proxy −4 to −3. Shoe minimum 92 over 90-high platform. Thigh pad spans Y 588–752. Grip descends 440 while upper stack rises 440. Live cable reaches Y 2220 at Z 124, pulley center near Z 70. Check routing, tangency, pad overlap and grasp. |
| Push-up | Palm-region minimum 1.01 over nominal mat, shoe minimum Y 19.17. Left middle finger tip control extends forward from hand Z 604 to 786. Elbow Y 330 to 275. Tee minimum clears nominal mat by 120–288. Pelvis Y 413 to 271. Check palms, toe roll, neck and chest clearance. Screenshot pending. |
| Bulgarian split squat | Bench and unloaded human. No dumbbell meshes. Lead shoe minimum Y 1.04, rear shoe 0.94 above seat proxy. Foot origins stay fixed, pelvis Y 894 to 606. Rear knee Y 468 to 245. Inspect fingertips and unilateral stance. A loaded version requires new validated grips. |
| Rowing | Seat travels 471 along the rail while handle travels 980. Both reach opposite extrema at frame 36 and return by 72. Seat proxy +12 to +16.5. Foot control Y/Z 378/315, footplate Y 232–464. Check actual strap contact, rail clearance, cable connection and order of leg drive, trunk and recovery. |

## Shared model refinement

The available action libraries, equipment sources and two registration trials are inventoried under gpu_handoff. No Blender edit or generation was attempted. Review the Human53 master across all eight clips before propagating changes. First compare neutral lighting with fabric roughness overrides. Then inspect shoulder and shirt weight gradients during pressing and pulling, hand curls around each grip and shoe deformation at support. Use corrective weights or poses where motion causes inflation. Rebuild missing finger, facial, hair or sole geometry only after confirming a topology defect. Hair alpha, face shading and seams need close device inspection. Preserve the shared skeleton and rerun contact tests after changes. Atlas registration remains blocked. No body variants or RPG changes.

## Acceptance checklist

Every physical check below is **NOT TESTED** on this build.

- Verify signature and separate DEV package before owner-controlled installation. No personal data. Confirm original model fallback and repeated navigation.
- For each pilot compare matched start, midpoint and endpoint views. Verify equipment margins at all presets, pinch limits, reset, rotation, landscape, insets and large text. Obtain the missing push-up screenshot.
- Inspect the contacts above, including slow motion at deadlift frames 17–32 and 40–55. Check the unloaded label, rack warning and fabric highlights. Keep expert technique review separate.
- Verify play, pause, replay, speed, loop, seek and limits. Check a 15 s hold through 25 s, pause/resume, background and rotation. No completion before confirmation. Verify saved 25 s, manual edits and animation independence.
- Compare cold/warm load, frame pacing, memory after ten cycles, battery and temperature against the prior DEV APK on the same hardware. No FPS, memory or thermal results claimed.

## Automated verification and delivery

- Seven focused debug tests passed. Full debug suite ran once, 359 passed, zero failures, errors or skips. Projection tests cover 8 pilots × 3 aspects × 24 yaw angles × 4 pitches at closest zoom. Reset and 15/25 hold tests passed. These tests exercise math and state, not a live Android surface.
- Offline Gradle with JDK 21, temporary directory D:/b802 and two workers. Combined testDebugUnitTest, lintDebug and assembleDev succeeded in 18m 56s. Lint report shows 0 errors and 172 warnings. The previous run reported 197 warnings. No lint configuration changes or claim of 25 fixes. Existing deprecated volume icons still generate compiler warnings.
- Original verifier passed, 187/187 SHA-256 entries independently checked. 18 handoff GLBs intact. All 123 catalogue models, matching thumbnails and 30 portraits preserved. Production mappings, app build settings, database code and Room v9 unchanged.
- APK at `D:/Project_Beast_Mode/app/build/outputs/apk/dev/app-dev.apk` · 163,319,049 bytes (155.75 MiB), up 1,845,681 bytes. ZIP verified. All 137 prior GLBs hash-identical plus one separate centered deadlift candidate, 138 total. Eight pilot IDs. Credits present.
- SHA-256 `4ae761661a5e80c31597ad53e662bf87b770b671f94b2b35f3bdbf203114773a`.
- Verified signing certificate SHA-256 `11c21af52255bb069f0c913d3cd6d04f75d846949dd3e826fde40bbe4fc305bb`.
- aapt2 confirmed Beast Mode DEV, com.aistudio.beastmode.gkpxqv.dev, 2.4.4-beta (21), non-debuggable, no shared UID, Internet or Health read permission. Three DEV authorities, 15 widget receivers, four DEV shortcut targets, backup off and 18 extraction exclusions. Firebase provider and cloud config absent. DEV bytecode retains the cloud transport rejection and AppCheck initialization guard. No live request or personal application access.
