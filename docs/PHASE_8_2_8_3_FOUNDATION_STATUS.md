# Exercise knowledge and anatomy contracts v1

**PARTIAL** — read-only design and catalogue joins. No new Room tables, anatomy renderer, health inference or training prescriptions.

## Knowledge view

Use the readiness CSV as a derived index. Join by exact `id` to `ExerciseEntity` in `data/db/BeastEntities.kt` for name, equipment, primaryMuscle, secondaryMuscles, techniqueCues, commonMistakes, safetyNotes and alternatives. Alternatives need review before classification as easier. Use `core/ExerciseTrackingTypes.kt` resolveForExercise for live overrides. CSV tracking uses the built-in manifest. Original clip and camera come from `assets/models/exercise_3d_manifest.json`. Pilot animation ID equals the catalogue ID. Job spec strings describe production intent only.

For future reviewed annotations use this sparse record, keyed by ID and revision. Omitted fields remain unknown. Preserve the original cues separately.

```json
{
  "id": "forearm_plank",
  "revision": 1,
  "aliases": [], "movementPattern": null, "stabilizers": [],
  "setup": null, "start": null, "phases": [], "breathing": null,
  "easierIds": [], "progressionCriteria": [], "risks": [],
  "sources": [], "evidence": "unverified", "review": "pending",
  "limitations": ["No reviewed mapping from clip time to movement phase"]
}
```

Each future phase needs clip hash, normalized start/end and reviewed label. Each claim needs a source ID, publication/version, exact location, population, limitations and reviewer decision. Distinguish project cues, engineering assumptions, unverified content and independently sourced guidance. Source register v1 has zero verified external exercise-specific entries. Internal evidence inspected includes `gpu_handoff/SCIENCE.md`, job reference fields and the catalogue. No inference of clearance, muscle recruitment or safe load. Professional review remains required.

## Layer contract

| Mode ID | Binding | Status |
|---|---|---|
| natural | Human53 mobile GLB, own clip | DEV inspection only |
| muscle, skeleton | corrected Atlas76 trial plus matched binding | blocked |
| target | reviewed region map and mesh selection | blocked |
| cutaway | registered geometry plus validated clipping and depth | blocked |

Region keys use pelvis, spine, shoulder, elbow, wrist, hip, knee, ankle, foot, toe with .L or .R on paired regions. Keep native landmarks separate from sockets. Never extrapolate appearance from InBody or reuse RPG character proportions.

Future synchronization requires matching exercise, rig revision, rest pose, inverse binds, scale, axes, root transform and contact events. Bind independently by named joints using the matching action revision. Drive validated phase maps from one normalized preview clock, including pause, speed, replay and seek. Reject missing mappings or drift. Never share raw joint indices or use the workout timer.

Only squat and plank have corrected trials under `gpu_handoff/exchange/*_atlas.glb` with corresponding trials and actions. See the 8.1A report and `gpu_handoff/reports/mobile_world.json`. Root agreement below 0.001 mm and surface change below 0.002 mm reflect origin compensation. Pelvis/wrist/foot/toe differences in mm remain about 4/13.5/30.75/43.52 for squat and 5.01/6/34/50.85 for plank. The 10 mm engineering target remains open. Correct mesh fit, weights and rest alignment, then remeasure native landmarks and surface distances across the full cycle, check bilateral contacts and occlusion, inspect on Android and require independent anatomy review.

Atlas derivatives require human-muscle-rig © 2026 Robin Neubauer and BodyParts3D © The Database Center for Life Science under CC BY 4.0, source links, change notices and attribution per `gpu_handoff/licenses/README.md` and `human-muscle-rig.NOTICE.md`. No atlas is included.

## Scaling the catalogue

`PHASE_8_1_READINESS.csv` is a snapshot joined to the 123 authoritative jobs, never an executable queue. Original paths are relative to app/src/main. Source and candidate paths are relative to gpu_handoff. Grouping by motion type, primary region and equipment is a scheduling heuristic. Confirm movement pattern and rig compatibility before sharing actions. Status flags refer to upgraded candidates only. False means acceptance evidence is absent.

For each batch verify ID uniqueness, original GLB and drawable, provenance, licence and digests. Validate GLB lengths, buffers, joint weights, bind matrices, clips, keys, endpoint drift, embedded textures, material support and equipment paths. Compare size, triangles and texture budget with pilots. Require contact inspection, DEV fallback, device measurements, visual and professional sign-off and explicit production approval separately.
