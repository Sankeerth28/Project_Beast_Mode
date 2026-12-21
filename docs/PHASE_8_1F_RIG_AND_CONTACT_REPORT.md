# Phase 8.1F · rig and contact review

Local branch `codex/phase-8-1f-rig-contact` from `f4d63e2e405f8b2c2c6bcf71b0a14a94d14c3732`. Android source checkpoint `8d74f5a579ddcf4338f16d236c6842a136390e13`, diagnostic tools `05d22ed`. **Squat accepted for DEV inspection only. Deadlift correction withheld. Plank motion retained.** No release, technique or anatomy approval.

## Recovery and reproducibility

Windows laptop, i5-1135G7, MX350 and Iris Xe, about 15.75 GiB visible RAM (3.06 GiB free at inspection), 152 GiB free on D. Python 3.10.11, NumPy, Pillow and OpenCV available. No Blender executable found on PATH or in the standard Blender Foundation location. No bpy, SciPy or trimesh. No installs or GPU generation.

The checkout has eight Human53 action libraries and JSON rest bindings under gpu_handoff/actions, two additional atlas libraries, editable squat and plank trials, Pulldown and Ergometer equipment, eight exchange humans, two atlas GLBs and eight mobile LODs. The separate Warrior files are character sources. The complete editable natural deadlift master was not located. [Recovery notes](../gpu_handoff/RESTORE_INSTRUCTIONS.md) place base motion scenes in the private final handoff. Only the independently editable baked TRS, mesh and inverse bind data were needed for the trials. No private recovery archives fetched. No atlas rebinds, overlays or RPG changes.

Run from the repository root with a fresh directory outside the checkout.

```powershell
python -B tools/local_gpu_pipeline/production/test_contact_audit.py
python -B tools/local_gpu_pipeline/production/contact_audit.py "$env:LOCALAPPDATA/Beast81/rig-review-new" --render
```

The second command emits one JSON per ID, two experimental GLBs and five PNG strips. Omit --render to avoid OpenCV. Use --only followed by stable IDs for a subset. The tool never promotes a trial automatically. [Machine-readable evidence](phase_8_1f/contacts.json) combines the reports by ID. Rejected candidates stay outside Android. Local runs are under %LOCALAPPDATA%/Beast81/rig81f, rig81f_final and rig81f_faces. The latter resampled handle, pad and footplate distances against triangle faces to avoid sparse vertex artifacts.

## What was measured

- Evaluated all 612 source keys plus 604 half-frames across eight baseline clips. Added 153 squat and 145 deadlift trial samples. Linear translation/scale and shortest-arc quaternion midpoints, constant dual keys, hierarchy, inverse binds, four-weight skinning and equipment transforms. Endpoint displacement rounds to 0 mm for every run. This does not certify velocity continuity or exclude collisions between samples.
- Measurements in mm unless explicitly labelled. For the central shaft, subtract the measured 14 mm radius from the nearest YZ-projected triangle distance. Use faces wholly inside X ±230 to exclude intended hands. This is a radial overlap metric capped at 14 mm when the axis pierces the mesh. It cannot estimate full tissue depth. A separate wider check included the entire shirt and shorts within ±650. Frame numbers are zero-based at 24 Hz. JSON ranges are minima and maxima, not time-aligned vectors.
- Engineering bins for shaft gaps are below −2 penetrating, −2 through +3 near, above +3 separated. Near is potentially legitimate support. For support surfaces flag gaps above 3 and overlaps beyond 2 for review. Flag planted shoe horizontal displacement above 3, grip-anchor drift above 5 and endpoint mismatch above 1. These are conservative inspection thresholds, not clinical standards. A wrist offset changing with rotation is not necessarily finger sliding. Treat near-zero unsigned vertex-to-triangle distances, plane gaps, control origins, joint angles and silhouette overlap as proxies. A −1 nearest-distance sentinel means no query point in the search region.
- The solver retains each arm's segment lengths, uses the source elbow plane, preserves wrist world orientation and the existing per-frame hand-to-bar offset. It updates both upper arms, forearms, hands and bar as a unit. Neither lower-body animation nor individual finger curls are solved. It rejects unreachable geometry and writes separate trial files. The tests cover triangle interiors, tangency, support distances, IK lengths, rotations and reach rejection.

## Barbell trials

| Metric | Baseline | Trial | Decision |
|---|---:|---:|---|
| Deadlift central skin, penetration samples | 79/145 (39/73 keys) | 0/145 | minimum gap −14 → +8.642 |
| Deadlift shorts | 76/145 (38/73 keys) | 0/145 | minimum gap −14 → +6.689 |
| Deadlift grip-band worst radial gap | −12.975 | −13.140 | unresolved |
| Deadlift plate clearance at bottom | 14.055 | 14.055 | floating |
| Squat shirt | 153/153 | 0/153 | −14 → +0.686 to +0.761 |
| Squat central skin | 0/153 | 0/153 | minimum gap +35.136 → +51.872 |
| Squat grip-band minimum | −0.803 | −0.803 | near |

**Deadlift · BLOCKED.** The previous 30/73 result counted axis intersections. Radius-aware testing also catches surface overlap without an axis crossing. Affected skin spans keys 16.5–55.5 in the thigh/knee/shin sweep. Shorts overlap at 0–18.5 and 53.5–72. No tee penetration. Shaft starts high, descends to key 36 and returns high at 72. This is a looping rep from standing, without a complete floor setup. Left knee Z ranges 104–221 and pelvis Y 644–995. Shoes clear the platform by 0.765–0.899 with 0.186 maximum slide.

The surface-constrained trial has center Z 135–286 versus constant 118, Y 257–848 versus 257–844. Peak half-step rises from 13.45 to 16.50. Left elbow control angle changes from 155–163° to 155–173°. Both wrist anchors drift about 0.30. The trial clears the central meshes but the bar detours roughly 151 in depth, fingers are visibly open, lateral skin still overlaps and plates never ground. This fails the overall gate. Retain the Phase 8.1E centered file and warning. Recover the editable scene, coordinate pelvis, knee retreat, shoulder reach and floor height, then close fingers around a measured shaft and reassess both grip surfaces. Do not translate the bar independently.

**Squat · DEV only.** Initial broad surface trial (local rig81f/barbell_back_squat.glb, SHA-256 2444853215bbaef4bf06c4c300bd3de720f7f92c42cb046edad9b2441a57a9f5) left an 8.34–17.57 gap and was rejected. Bisection against the outer shirt surface plus coordinated arm IK brought all 153 samples into the support band. Full shirt check agrees. Shaft Z now −58.53 to −52.46. Vertical path 1053–1517, peak half-step 9.67. Descend to key 38, ascend through 76. Pelvis Y 589–1014 and knee Z 36–224 retained. Shoe gap 0.505–0.653, maximum slide 0.107. Both grip-band minima remain near contact. Wrist-origin drift 15.61 is unchanged and exceeds the investigation threshold. Elbow control angles move from 43–47° to 48–50°. Shirt thickness and shoulder inflation remain suspect. Near contact with fabric does not prove support by the underlying back. No verified rack dimensions, setup sequence or safety-pin clearances available. No rack fabricated. Explicit rep-only warning retained.

### Provenance and hashes

Project-authored motion and equipment with MakeHuman CC0 inputs. [Rights and lineage](../gpu_handoff/licenses/README.md) and [packaged credits](../app/src/dev/assets/exercise_pilot/CREDITS.txt) apply to both derivatives and the diagnostic strips. No additional geometry sources. Both candidates passed the project GLB validator. All prior assets remain intact.

| File | SHA-256 |
|---|---|
| gpu_handoff/lod/barbell_back_squat.glb | c5de8ca50c2cb880caa011e576bcaf449d56d2d3cf336be5688a40fbf94eed78 |
| app/src/dev/assets/exercise_pilot/refined/barbell_back_squat.glb | bb85de3e3d64acedb672a6b17edafde416d6fc64f074bb7bca78075aa70715b7 |
| app/src/dev/assets/exercise_pilot/refined/conventional_deadlift.glb (retained) | 2e0b6c596d695e40dbaea382ddaf4ba3f2da6bff21aa31e2ce87fbf58f435042 |
| rig81f_final/conventional_deadlift.glb (rejected) | 3b05e75bfb71939dd33c3798b93fc4320f38ac34a85ea3a3c3da158315db5926 |

## Support and remaining pilots

| Pilot | Findings and open review |
|---|---|
| Forearm plank | 193 samples. Elbow-region 0.07–1.93 and hand-region 1.58–3.45 above 18 mm reference. Shoe minimum Y about 19, no tracked slide. Pelvis Y 273 constant, neck Y 342–344, head Y 320–322. Elbow control angle about 89°. Small breathing movement. Check palm pressure, toe roll, visible neck and trunk on hardware. No evidence for rebaking the four-second hold. Workout time remains independent. |
| Incline dumbbell press | 30° backrest, head proxy −0.33 and shirt proxy −59 to −56. Seat plane −150 may include legs. Shoe Y 1.04. Both hand samples 0.15–0.23 from grip surfaces, left anchor drift 0.18. Inner hub X ranges overlap by up to 2. Check cap clearance and bench fit using the editable assembly. |
| Lat pulldown | Seat proxy −4 to −3.2, thigh-pad distances 0.001–0.65, shoe Y 92 over 90 platform. Hand proximity 0.15–0.23. Handle descends 440 as stack rises 440. Cable vertices about 11 from handle surface, pulley center and live cable Z differ by 54. Inspect attachment depth and wrap. |
| Push-up | Palm proxy 0.99–1.01, shoe Y about 19, traced shoe point shifts 8.52. Distinguish toe pivot from sliding. Tee clearance 120–288, elbow control 53–116°, pelvis Y 271–413. Check trunk and chest visually. |
| Bulgarian split squat | Unloaded bodyweight variation retained. Lead shoe about 1 above ground, rear shoe 0.94–0.96 above seat proxy. Slide below 0.06. Rear knee descends, hands lack loaded grip. No verified weighted variant. |
| Rowing | Catch to drive, finish near key 36 and recovery to 72. Seat travel 471 along rail, handle travel 980. Footplate proximity 0.001–0.20, handle 0.18–0.21, cable about 11 from handle surface. Seat plane gap 12–16.5. Check hip support, cable socket and phase sequencing. |

## Shared rig and viewer

All sampled weight sums were within 0.000001 of unity. This checks normalization, not correct assignment. Preserve the current Human53 rig while reviewing shoulder and sleeve weight gradients, elbow and knee collapse, hand curl and wrist poles, shoe pivots and garment intersections. Distinguish anti-clipping gaps from inflated clothing. Check hair alpha and skin highlights separately from geometry. No mass reweighting or body variants. The previous fabric roughness override remains. No anatomy overlays.

DEV human mode suppresses the procedural footer and retains the visible unverified warning. Plank keeps side reset and gains a more lateral three-quarter view. Full-cycle bounds retain the human, bar and plates, excluding excess platform and mat borders. Sampled extrema fit the new boxes. Frustum margin remains 9%. Lower ambient, fill and rim intensities target washout. Ultra alone requests one 512² key-light shadow map. Balanced adds no shadow pass. Switching quality recreates the human viewport. Check cost, caster flags, acne and contact fidelity on hardware. No performance or visual improvement inferred from compilation.

## Visual evidence and guidance limits

CPU orthographic, depth-tested flat colors at five source keys. Each strip shows front, side and three-quarter rows. Platforms and mats omitted from these diagnostic renders. They cannot establish floor contact, material fidelity or Android acceptance.

- Deadlift [prior](phase_8_1f/conventional_deadlift-baseline.png) and [rejected trial](phase_8_1f/conventional_deadlift-trial.png)
- Squat [prior](phase_8_1f/barbell_back_squat-baseline.png) and [DEV trial](phase_8_1f/barbell_back_squat-trial.png)
- [Plank, motion unchanged](phase_8_1f/forearm_plank-baseline.png)

[Foundation](PHASE_8_2_8_3_FOUNDATION_STATUS.md), [science scope](../gpu_handoff/SCIENCE.md) and [job intents](../gpu_handoff/jobs) are internal sources only. For review, follow the bar from both grips through the return, check both soles and avoid interpreting a floating shaft or missing setup as instruction. Squat requires a bar and appropriate rack for setup review. Deadlift requires a bar, plates and level support. Plank requires a mat and stable forearm/toe contacts. These are scene expectations, not published technique guidance. No independently verified exercise-specific study or professional approval claimed.

## Verification and delivery

- Python 3/3 tests passed. Focused Android 9/9 passed. Full debug XML 361 passed, 0 failed, 0 errors, 0 skipped. LintDebug passed with 0 errors, 172 warnings (report task up to date). Gradle testDebugUnitTest, lintDebug and assembleDev succeeded together offline in 15m 22s. No test exclusions in the full suite.
- Unchanged GPU verifier passed. Independent SHA-256 check 187/187. All 18 handoff GLBs, 123 original models and thumbnails, and 30 portraits preserved. Production mapping, production assets, data code, signing configuration and Room v9 unchanged.
- Beast Mode DEV, com.aistudio.beastmode.gkpxqv.dev, 2.4.4-beta (21). APK at `D:/Project_Beast_Mode/app/build/outputs/apk/dev/app-dev.apk`, 165,166,783 bytes (157.52 MiB). ZIP integrity passed. All 138 prior GLB hashes match. Only the accepted squat GLB added, for 139 total. Eight pilot identities. Credits present.
- APK SHA-256 `58f73ddf10f23630c419f978bea0e114b8cacc70062ffa4180c5adb628b76d3f`.
- Verified signing certificate SHA-256 `11c21af52255bb069f0c913d3cd6d04f75d846949dd3e826fde40bbe4fc305bb`.
- No Internet or Health read permission, shared UID, Firebase init provider or production authority. Three DEV providers, four isolated shortcut targets and 15 widget receivers. Automatic backup disabled and 18 extraction exclusions. DEV compiled cloud transport still rejects requests and AppCheck setup returns. No external AI call or installation.

## Physical acceptance · all NOT TESTED for this APK

1. Verify package, signature and checksum before owner-controlled testing. Confirm isolated data and original fallback.
2. Compare squat at keys 0, 19, 38, 57 and 76 from rear, front, side and oblique. Inspect shirt support, wrist roll, fingers, sleeves, shoes and loop. Confirm rack warning and remove any expectation of setup instruction.
3. Confirm the prior deadlift warning is visible. Do not use its bar path for instruction. Check the retained model against the baseline strip.
4. Compare plank side and three-quarter framing, orbit, pinch and reset. Inspect toes, elbows and head. Verify the hold timer remains independent of the four-second loop.
5. Check the human footer, skin and hair under rotation, all five remaining contacts, Balanced versus Ultra shadow stability, repeated navigation, cold load, memory, frame pacing, battery and temperature. No measured performance or professional acceptance yet.

**Next phase** — prioritize a whole-body deadlift solve on the editable Human53 master with a floor constraint, wrist and finger contact and hip/knee timing. Retest shaft and plate geometry at higher temporal resolution before considering DEV promotion. Keep the library at eight pilots pending review.
