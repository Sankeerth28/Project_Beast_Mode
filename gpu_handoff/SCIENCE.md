# Exercise evidence and uncertainty

The recovered documents below match the repository copies byte for byte. Read them in historical context.

- [Exercise library](../docs/EXERCISE_LIBRARY.md) describes a 96-exercise checkpoint. The [current manifest](../app/src/main/assets/models/exercise_3d_manifest.json) defines 123 IDs.
- [Acceptance matrix](../docs/COMPLETE_123_EXERCISE_ACCEPTANCE_MATRIX.md) records earlier structural and visual checks. The [movement audit](../docs/EXERCISE_MOVEMENT_AUDIT.md) records subsequent grounding, drift and articulation findings. Both concern the older runtime library.
- [Safety evidence register](../docs/EXERCISE_SAFETY_EVIDENCE_REGISTER.md) documents internal precautions and claims limits. It does not supply a traceable study for each recommendation.

Project-authored cues and muscle classifications live in BeastSeedData.kt, UniversalExerciseCatalog.kt and PrepRecoveryCatalog.kt under app/src/main/java/com/example. PrimeWarmupEngine.kt sets warm-up and ramp rules. PersonalizedWorkoutGenerator.kt encodes program heuristics. Treat thresholds, rest intervals, selection logic and muscle-load scoring as authored assumptions. The pilot job specs, AI-assisted poses, breathing motion and contact tolerances also need independent review.

No specific pilot recommendation was verified against a primary clinical or technique study in this transfer. An anatomical asset licence provides provenance for geometry only. Keep earlier source links intact and require a cited source, population, constraints and professional review before asserting a research-supported prescription.
