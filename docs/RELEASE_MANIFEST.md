# PROJECT BEAST MODE — Release Manifest (`v2.1.1-beta`)

**Checkpoint:** Phase 5.7 — Beta Release Checkpoint & Device Acceptance  
**Build Date:** 2026-12-07  
**Release Classification:** Internal Physical-Device Acceptance Beta (**NOT YET APPROVED FOR FRIENDS DISTRIBUTION**)

---

## 1. Beta APK Artifact Metadata

| Field | Verified Value |
|---|---|
| APK Artifact Path | `app/build/outputs/apk/debug/app-debug.apk` |
| Application ID | `com.aistudio.beastmode.gkpxqv` |
| Namespace | `com.example` |
| `versionName` | `2.1.1-beta` |
| `versionCode` | `4` (upgradable in place over `versionCode = 1..3`) |
| `minSdk` | `24` (Android 7.0) |
| `targetSdk` | `36` (Android 16) |
| `compileSdk` | `36.1` |
| APK Size (Bytes) | `109,695,155` bytes |
| APK Size (MiB) | `104.61 MiB` |
| **APK File SHA-256** | `06ea08fb38604533760596cbc53c288f70b946278bc551abc6a587987ff6dc9a` |
| **Room Schema Version** | `v5` (**53 tables**, non-destructive `MIGRATION_1_2`..`MIGRATION_4_5`; defined in Kotlin entities/migrations, no auto-exported JSON `app/schemas/` directory configured) |
| **Seeded Exercise Library** | `96` unique exercises (`6` animated 3D GLB pilots + `90` honest instructional guides) |
| **Navigation Destinations** | `31` routes |
| **Native Android Widgets** | `12` widgets (strictly excluding menstrual/reproductive data) |

---

## 2. Signing Certificate Verification (`apksigner verify --print-certs`)

| Field | Verified Value |
|---|---|
| Keystore Preserved | `debug.keystore` + `debug.keystore.base64` (unmodified; excluded from source export) |
| Signer DN | `CN=Android Debug, O=Android, C=US` |
| Signature Algorithm | `SHA256withRSA` (APK Signature Scheme v2/v3 verified) |
| **Certificate SHA-256 Fingerprint** | `85:33:9C:70:BC:B3:D3:A8:78:2C:0B:2B:69:11:85:9A:2D:A0:63:5A:B3:2D:FE:4B:56:9C:ED:2D:5E:10:F4:72` |
| Certificate SHA-256 (Hex) | `85339c70bcb3d3a8782c0b2b6911859a2da0635ab32dfe4b569ced2d5e10f472` |
| Certificate SHA-1 Fingerprint | `26:04:F0:AF:DA:A3:26:6F:68:84:73:3E:DD:07:0B:20:34:12:A6:0F` |

---

## 3. Automated Verification Summary

| Verification Gate | Command / Tool | Verified Result |
|---|---|---|
| Unit & Robolectric Tests | `gradle :app:testDebugUnitTest --no-daemon` | **179 / 179 PASS** across **30 suites** (`0` failures, `0` errors, `0` skipped) |
| Android Lint | `gradle :app:lintDebug --no-daemon` | **0 errors**, **153 warnings** |
| Debug Beta APK Assembly | `gradle :app:assembleDebug --no-daemon` | **BUILD SUCCESSFUL** (`104.61 MiB`) |
| Platform Build Verification | `compile_applet` | **BUILD SUCCEEDED** |
| Clean-Install Neutrality Audit | `Phase57ReleaseCheckpointRobolectricTest` | **5 / 5 PASS** (zero owner data, zero prohibited permissions, cloud Auto-Backup exclusions verified) |
| Physical-Device Acceptance | `docs/FRIENDS_BETA_DEVICE_CHECKLIST.md` | **NOT TESTED** (`0 / 32` hardware cases executed) |

---

## 4. Sanitized Source Export Specification

| Field | Value |
|---|---|
| Archive Path | `exports/Project_Beast_Mode_v2.1.1-beta_source.zip` |
| Sidecar Checksum File | `exports/Project_Beast_Mode_v2.1.1-beta_source.zip.sha256` |
| Included Categories | All Kotlin sources (`app/src/main/java/`), Gradle configuration (`build.gradle.kts`, `app/build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, `app/proguard-rules.pro`), Gradle wrapper (`gradlew`, `gradle/wrapper/`), Android manifests, Room entities/DAOs/migrations, approved artwork (10 God Ascension portraits, Goddess & Neutral hero portraits, 5 trophy medallions, UI drawables), 6 animated 3D GLB models (`app/src/main/assets/`), 5 bundled fonts (`app/src/main/res/font/`) + `docs/FONT_LICENSES.md`, all 30 unit/Robolectric test suites (`app/src/test/`) + instrumentation harness (`app/src/androidTest/`), `scripts/`, `.env.example`, `.gitignore`, `metadata.json`, and all documentation (`docs/`, `README.md`, `CHANGELOG.md`, `DOCUMENTATION.md`, `ASCENSION_REDESIGN_PLAN.md`, `PHASE4_EXERCISE_ASSET_INVENTORY.md`). |
| Strictly Excluded (Verified 0 Matches) | `debug.keystore`, `debug.keystore.base64`, `*.jks`, `*.keystore`, `app/google-services.json`, `app/src/main/res/values/firebase_applet_config.xml`, `.env`, `local.properties`, `*.db`, `*.db-wal`, `*.db-shm`, `*.beastenc.json`, `*.apk`, `build/`, `app/build/`, `.gradle/`, `.build-outputs/`, `.aistudio/`, `public/`, `src/`, `exports/`. |

---

## 5. GitHub Repository Comparison (Read-Only Check)

| Field | Verified Value |
|---|---|
| Remote URL | `https://github.com/Sankeerth28/Project_Beast_Mode` |
| Remote `main` HEAD | `216f2cbf20a1c50b5cf11880b294346bc25d81bf` (`2026-12-06T14:30:37Z`) |
| Remote Content Level | Phase 5 Stage C (`270` files) — **missing Phase 5D, 5.5, 5.6, and 5.7** |
| Sync Status | **Not pushed** (container has no `.git` repo or credentials). Follow `docs/SOURCE_RECOVERY_GUIDE.md` locally. |
