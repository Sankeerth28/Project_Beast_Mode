# Release manifest — v2.4.4-beta (21)

Phase 6.3.1 candidate. Room remains at schema v9. The app identifier remains `com.aistudio.beastmode.gkpxqv`. The debug build is for isolated verification. Its temporary certificate may differ from the installed app certificate. Preserve the existing installation and compare certificate fingerprints before considering any update.

The prior checkpoint follows for reference.

# PROJECT BEAST MODE — Release Manifest (`v2.4.2-beta`)

**Checkpoint:** Ascension 4.0 — Phase 7.1B Professional Character Art Pipeline (Blender 4.2.9 LTS + CC0 MakeHuman `hm08` + Poly Haven PBR Level 3 Warrior Vertical Slice)  
**Build Date:** 2026-12-15  
**Release Classification:** Visual-Approval Beta Build (304/304 JVM/Robolectric tests, 0 Lint errors, and 10 Cycles `.glb` previews verified; physical-device Filament GPU rendering & user visual sign-off pending per `docs/PHYSICAL_DEVICE_TEST_CHECKLIST_ASCENSION4.md` before expanding to remaining 29 ranks)

---

## 1. Beta APK Artifact Metadata

| Field | Verified Value |
|---|---|
| APK Artifact Path | `app/build/outputs/apk/debug/app-debug.apk` |
| Application ID | `com.aistudio.beastmode.gkpxqv` |
| Namespace | `com.example` |
| `versionName` | `2.4.2-beta` |
| `versionCode` | `19` (upgradable in place over `versionCode = 1..18`) |
| `minSdk` / `targetSdk` / `compileSdk` | `24` / `36` / `36` |
| APK Size (Bytes / MiB) | `147,505,105` bytes (`140.67 MiB`, `-0.37 MiB` vs `v2.4.1-beta`) |
| **APK File SHA-256** | `dec492304bf0468af352c9671e70d094c21b16a58ebe5661f207b89986f03e1b` |
| **Room Schema Version** | `v8` (**66 tables**, unchanged from `v2.4.0-beta`/`v2.4.1-beta`, lossless `MIGRATION_1_2`..`MIGRATION_7_8`) |
| **Backup Schema Version** | `v8` (backward-compatible restore for v1–v7 + atomic transactional rollback verified) |
| **3D Exercise Library** | `123 / 123` unique animated GLBs + `123 / 123` thumbnails (`240×150`) |
| **Living 3D Character Library** | **`1` Phase 7.1B Blender 4.2 + CC0 Level 3 Warrior Vertical Slice** (`warrior_rank3_vertical_slice.glb`: `73,812` tris, `4.80 MiB`, `29` embedded JPEG PBR images, `53` MakeHuman Game Engine Rig joints, `11` equipment nodes, `9` clips) + editable `assets_src/characters/warrior_rank3_source.blend`; unupgraded styles default to preserved 2D portraits |
| **2D Character Artworks** | `30 / 30` unique rank portraits (1-tap toggle, automatic fallback & default for unupgraded paths) |
| **Native Android Widgets** | `15` interactive widgets (read-only RPG Quest line; zero Filament/3D; zero private health/injury data) |
| **Navigation Destinations** | `32` routes (`BeastRoute.AUTOMATION_CENTRE` included) |

---

## 2. Signing Certificate Continuity (`v2.4.1-beta` vs `v2.4.2-beta`)

| Field | `v2.4.1-beta` (`code 18`) | `v2.4.2-beta` (`code 19`) | Match? |
|---|---|---|---|
| Keystore | `debug.keystore` (unmodified) | `debug.keystore` (unmodified) | **IDENTICAL** |
| Signer DN | `CN=Android Debug, O=Android, C=US` | `CN=Android Debug, O=Android, C=US` | **IDENTICAL** |
| **SHA-256 Fingerprint** | `85:33:9C:70:BC:B3:D3:A8:78:2C:0B:2B:69:11:85:9A:2D:A0:63:5A:B3:2D:FE:4B:56:9C:ED:2D:5E:10:F4:72` | `85:33:9C:70:BC:B3:D3:A8:78:2C:0B:2B:69:11:85:9A:2D:A0:63:5A:B3:2D:FE:4B:56:9C:ED:2D:5E:10:F4:72` | **IDENTICAL** |
| **SHA-1 Fingerprint** | `26:04:F0:AF:DA:A3:26:6F:68:84:73:3E:DD:07:0B:20:34:12:A6:0F` | `26:04:F0:AF:DA:A3:26:6F:68:84:73:3E:DD:07:0B:20:34:12:A6:0F` | **IDENTICAL** |

---

## 3. Automated Verification Summary

| Verification Gate | Command / Tool | Verified Result |
|---|---|---|
| Standalone GLB Contract Validator | `python3 scripts/ascension_character_3d_pipeline/blender_warrior_pipeline.py --validate-glb ...` | **VALID** (`73,812` tris, `53` joints, `29` PBR JPEGs, `11` equip nodes, `9` clips, `0` tangent errors) |
| Unit & Robolectric Tests | `./gradlew :app:testDebugUnitTest --no-daemon` | **304 / 304 PASS** across **48 suites** (`0` failures, `0` errors, `0` skipped) |
| Android Lint | `./gradlew :app:lintDebug --no-daemon` | **0 errors**, **191 warnings** |
| Debug Beta APK Assembly | `./gradlew :app:assembleDebug --no-daemon` | **BUILD SUCCESSFUL** (`140.67 MiB`) |
| Platform Build Verification | `compile_applet` | **BUILD SUCCEEDED** |
| Physical-Device Acceptance | `docs/PHYSICAL_DEVICE_TEST_CHECKLIST_ASCENSION4.md` | **PENDING PHYSICAL HARDWARE** |

---

## 4. Sanitized Source Export & Preserved Checkpoints

- **Phase 7.1B Archive:** `exports/Project_Beast_Mode_v2.4.2-beta_Phase71B_source.zip` (+ `.sha256`)
- **Phase 7.1B APK Checksum:** `exports/app-debug_v2.4.2-beta_Phase71B.apk.sha256`
- **Preserved `v2.4.1-beta` Recovery Checkpoint:** `exports/Project_Beast_Mode_v2.4.1-beta_Phase71A_source.zip` (+ `.sha256`) and `exports/app-debug_v2.4.1-beta_Phase71A.apk.sha256` (untouched)
- **Preserved `v2.4.0-beta` Recovery Checkpoint:** `exports/Project_Beast_Mode_v2.4.0-beta_Ascension4_source.zip` (+ `.sha256`) and `exports/app-debug_v2.4.0-beta_Ascension4.apk.sha256` (untouched)
- **Sanitization:** Excludes `.env`, `*.keystore*`, `*.jks`, `*.base64`, `local.properties`, `build/`, `app/build/`, `.gradle/`, `.git/`, `__pycache__/`, and `exports/`.
