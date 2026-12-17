# Complete 96-Exercise 3D Library Acceptance Report

**Release Checkpoint:** `v2.3.0-beta` (`versionCode = 14`)  
**Manifest Schema:** `5.8F-deduplicated-123` (`app/src/main/assets/models/exercise_3d_manifest.json`)

## 1. Original 96-Exercise Target vs. Expanded Stage F4 Library

To maintain strict transparency between Phase 5.8D/E (original catalog completion) and Phase 5.8F (prep/recovery expansion), counts are reported separately:

| Scope | Unique GLB Models | GLB Footprint | `240×150` Thumbnails | Thumbnail Footprint | Pending Non-Animated |
|---|---:|---:|---:|---:|---:|
| **Original Catalog (Stages A–E)** | **96 / 96** | `17,495,620` B (`16.69 MiB`) | **96 / 96** | `1,394,304` B (`1,361.6 KiB`) | **0** |
| **Stage F4 Prep & Recovery (New)** | **27 / 27** | `4,316,476` B (`4.12 MiB`) | **27 / 27** | `404,628` B (`395.1 KiB`) | **0** |
| **Expanded Combined Library** | **123 / 123** | `21,812,096` B (`20.80 MiB`) | **123 / 123** | `1,798,932` B (`1,756.8 KiB`) | **0** |

*Note: Stage F4 additionally reuses **12** existing original-96 exercise IDs directly (`0` duplicate GLB files created).*

## 2. Stage Breakdown (Original 96)

| Stage | Count | Status | Byte-for-Byte Preserved |
|---|---:|---|---|
| Stage A (Pilots) | 6 | `COMPLETED_STAGE_A_PILOT` | Yes (100%) |
| Stage B (Upper & Lower Core) | 21 | `COMPLETED_STAGE_B` | Yes (100%) |
| Stage C (Pull/Push/Arms/Shoulders) | 23 | `COMPLETED_STAGE_C` | Yes (100%) |
| Stage D (Lower/Glute/Unilateral) | 25 | `COMPLETED_STAGE_D` | Newly generated |
| Stage E (Core/Conditioning/Mobility) | 21 | `COMPLETED_STAGE_E` | Newly generated |
| **Total Original Catalog** | **96** | **100% Complete** | **50/50 prior intact** |

## 3. Three-Frame Anatomical Proportion Verification (Neutral / Masculine / Feminine)

Automated verification across all **123/123** GLBs (`scripts/ascension_3d_pipeline/expanded_123_three_frame_report.json` & `docs/previews/expanded_123_three_frame_verification.png`):

- **Models verified:** `123 / 123` (`all_target_joints_present_count = 123`)
- **Max child-limb world X-scale error:** `0.015901` (threshold `< 0.02`)
- **Max foot ground Y-delta across frames:** `0.006160 m` (threshold `< 0.02 m`)
- **Max 100-frame compounding drift error:** `2.22e-16` (threshold `< 1e-12`)
- **Max neutral-reset error:** `2.22e-16` (threshold `< 1e-12`)
- **Max hand lateral shift across frames:** `2.27 cm`

## 4. Honest Verification Status & Limitations

- `structurallyValidated`: **96/96** original (**123/123** expanded) — Verified via Python glTF 2.0 binary parser and `Phase58Complete96Exercise3DTest`.
- `visualPreviewReviewed`: **96/96** original (**123/123** expanded) — Front/Side/Rear contact sheets and 5-frame trajectory strips generated and inspected.
- `deviceRenderedVerified`: **0/96** original (**0/123** expanded) — No physical Android GPU/emulator is attached in this build container; on-device Filament rendering must be signed off per `docs/3D_DEVICE_TEST_CHECKLIST.md`.
- `techniqueValidated`: **0/96** original (**0/123** expanded) — Certified strength coach / physical therapist review remains pending.
- `gltf_validator` CLI: Not installed in container; structural validation relies on our strict binary glTF 2.0 schema verifier + Kotlin unit tests.
