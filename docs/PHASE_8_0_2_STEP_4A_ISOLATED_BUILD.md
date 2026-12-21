# Step 4A — Beast Mode DEV

**Build and static isolation checks passed. No installation or device test.** Local changes on `fix/phase-8-0-2-verification` at `0566f54dd1c9126ac04022d2342a97140b271ff3`.

| Verified APK property | Value |
|---|---|
| Path | `D:\Project_Beast_Mode\app\build\outputs\apk\dev\app-dev.apk` |
| Package and label | `com.aistudio.beastmode.gkpxqv.dev` · Beast Mode DEV |
| Version | 2.4.4-beta (21), Room v9, min API 24, target 36 |
| Size | 147,221,351 bytes (140.40 MiB) |
| SHA-256 | `39c010c3b30815ff4e45a328b7d10d37315b33829aa2288217d53b90dabce97e` |
| Certificate SHA-256 | `11c21af52255bb069f0c913d3cd6d04f75d846949dd3e826fde40bbe4fc305bb` |

## Isolation evidence

- Build Tools 36.0.0 apksigner verified one Android Debug signer, v2. The new non-debuggable dev build type inherits existing debug signing. Production ID `com.aistudio.beastmode.gkpxqv`, version, signing blocks, entities and migrations remain unchanged. The Step 3 debug APK hash still matches.
- aapt2 inspection of both APKs confirmed different package IDs, no shared UID and disjoint provider authorities. Normal Android installation treats DEV as a separate app with its own UID, database directory, files and preferences. It cannot replace the personal package or directly open its private storage under standard Android sandboxing. FileProvider, ML Kit and AndroidX Startup use the DEV prefix. No broad storage permissions or Health Connect read permissions.
- DEV disables OS backup, removes the backup agent and excludes all nine storage domains from both cloud backup and device transfer. Manual export, user-selected documents and explicit URI grants remain possible. Do not select real data.
- All four shortcut targets point to DEV. No URI scheme or host filters. Quick Log is private and DEV does not receive share-sheet imports. All 15 widget labels identify DEV. Widget and notification actions use explicit package-scoped components. Channel and notification IDs are scoped by Android to the app.
- No Internet permission, Firebase initialization provider, Firebase discovery service or generated Google service identifiers. DEV skips Google Services processing and blanks the App Check site key. Compiled App Check returns immediately and Firebase transport throws before model creation. External voice recognition is guarded in DEV. Shared SDK libraries and some controls remain present. AI consent cannot enable network processing. External apps opened manually can have their own connectivity.

## Checks

JDK 21, SDK 36.1, two workers, temporary directory `D:\b802`. Both wrapper commands used `--offline --no-daemon`.

- `:app:assembleDev` passed in 13m 55s including lintVitalDev. Full lint was not repeated.
- `:app:testDebugUnitTest` passed in 9m 19s, 352/352 with zero errors, failures or skips. These are existing debug regression tests. DEV was verified by artifact inspection.
- ZIP integrity passed. All 129 GLBs match Step 3 byte for byte, including 123 exercises and six character/sanctuary files. All 123 thumbnail and 30 portrait resources present. Original GPU verifier passed, 187/187 checksums matched, 18 experimental candidates remain outside runtime.

Changes are limited to the app Gradle build type and Google Services task guard, DEV manifest and resource overlays, DEV-only checks in AppCheckInit, AuthorizedAi, NutritionScreen and QuickLogScreen, and this report.

## Installation and acceptance checklist — after approval only

1. Prefer a disposable emulator or dedicated clean device. Verify the target serial, APK digest and signer. Check that the exact DEV package is absent. Stop on any conflict, unexpected installer label or update prompt. Never clear, uninstall or replace the personal app.
2. Only after approval, install this file without a replacement flag using `adb -s <approved-serial> install app/build/outputs/apk/dev/app-dev.apk`. No installation command was executed here.
3. Verify Beast Mode DEV opens empty and has a distinct UID and data directory. Use synthetic records only. Check that shortcuts, widgets, notifications and file exports stay within the intended app. Test offline OCR, backup import, consent denial and timer recovery using the [device checklist](PHASE_8_0_2_DEVICE_ACCEPTANCE_CHECKLIST.md). Its same-package warning applies to the earlier debug APK.
4. Record physical evidence separately. Stop on unexpected data, routing or network activity. Live AI, OS transfer, Health Connect and external voice acceptance cannot be established with this restricted build.
