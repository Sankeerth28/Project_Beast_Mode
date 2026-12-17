# Prep, Cooldown & Recovery Movement Catalog (Strict Deduplication)

**Release Checkpoint:** `v2.3.0-beta` (`versionCode = 14`)  
**Manifest Schema:** `5.8F-deduplicated-123`

## 1. Strict Zero-Duplicate Accounting

Stage F4 prep, activation, mobility, and recovery movements follow a strict reuse-first deduplication rule:

- **12 movements reused directly from the original 96-exercise catalog** (no duplicate GLB or thumbnail generated): e.g., `dead_bug`, `bird_dog`, `bodyweight_glute_bridge`, `face_pull`, `band_pull_apart`, `incline_treadmill_walk`, `forearm_plank`, `side_plank`, `bodyweight_squat`, `reverse_lunge`, `lateral_lunge`, `farmers_walk` (exact reuse map verified in `RecoveryMovementCatalog.kt` & `Phase58FPrimeTrainRecoverGuardianTest`).
- **27 genuinely new Stage F4 animated 3D models** (`status = "COMPLETED_STAGE_F_PREP_RECOVERY"`):
  - **GLB footprint:** `4,316,476` bytes (`4.12 MiB`)
  - **Thumbnail footprint (`240×150`):** `404,628` bytes (`395.1 KiB`)
  - **Duplicate GLBs created:** `0`

## 2. Combined Expanded Library Accounting

| Bucket | Count | GLB Bytes | Thumbnail Bytes |
|---|---:|---:|---:|
| Original Catalog (Stages A–E) | 96 | `17,495,620` (`16.69 MiB`) | `1,394,304` (`1,361.6 KiB`) |
| Stage F4 Prep & Recovery (New) | 27 | `4,316,476` (`4.12 MiB`) | `404,628` (`395.1 KiB`) |
| **Expanded Unique Total** | **123** | **`21,812,096` (`20.80 MiB`)** | **`1,798,932` (`1,756.8 KiB`)** |

## 3. Preview Artifacts

- `docs/previews/stage_f_contact_sheet_1.png` through `stage_f_contact_sheet_4.png`
- `docs/previews/stage_f_trajectory_preview_1.png` through `stage_f_trajectory_preview_3.png`
- `docs/previews/expanded_123_three_frame_verification.png`
