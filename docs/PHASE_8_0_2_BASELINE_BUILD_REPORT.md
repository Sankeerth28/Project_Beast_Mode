# Phase 8.0.2 — Windows build baseline

**Step 1 passed with a process-local Windows temporary directory adjustment.** The debug APK uses a new certificate and cannot update the existing personal installation.

On 2026-12-20 the checkout was `D:\Project_Beast_Mode`, branch `fix/phase-8-0-2-verification`, HEAD `5c3364d1c9486512f3e5cbde4f3226a402433a4e`. The application remains `com.aistudio.beastmode.gkpxqv`, version `2.4.4-beta` (21), Room v9, minimum API 24, target 36 and compile API 36.1. APK metadata confirmed the ID and version. No changes to application sources, tests, schemas, dependencies, features or signing configuration.

## Environment

- Windows 11, existing Temurin JDK 21.0.4 and restored Gradle 9.3.1 wrapper. Each build process inherited JAVA_HOME from the Windows user setting. Two workers, parallel projects disabled, existing 4 GB Gradle heap. No persistent environment changes.
- Installed Google command-line tools 24.0 under the user SDK at `%LOCALAPPDATA%\Android\Sdk\cmdline-tools\latest`. Verified the Windows archive against Google's repository checksum. The sdkmanager compatibility wrapper split the package name and failed. Google's bundled Android CLI installed `platforms;android-36.1` directly. Verified revision 1, API 36.1 and android.jar. The existing Platform 36 remains installed.
- Gradle installed Build Tools 36.0.0 alongside 36.1.0 using the existing license. No new license accepted, no system-wide changes or Android Studio installation. The SDK XML v4 reader warning was nonfatal. Missing optional google-services.json triggered the project's configured warning. Cloud functionality was not tested.

## Sequential Gradle results

| Command | Exit | Elapsed | Result |
|---|---:|---:|---|
| `.\gradlew.bat :app:compileDebugKotlin --no-daemon` | 0 | 11m 53s | Passed |
| `.\gradlew.bat :app:testDebugUnitTest --no-daemon` | 1 | 9m 22s | 316 total, 311 passed, 5 failed, 0 skipped |
| `.\gradlew.bat :app:lintDebug --no-daemon` | 0 | 8m 53s | 0 errors, 197 warnings |
| `.\gradlew.bat :app:assembleDebug --no-daemon` | 0 | 5m 40s | Signed debug APK produced |
| `.\gradlew.bat :app:testDebugUnitTest --no-daemon` | 0 | 2m 45s | 316 total, 316 passed, 0 failed, 0 skipped |

The four original tasks took 35m 49s wall time. From first Gradle start to retry completion took 38m 43s. From environment setup log directory creation to retry completion took 42m 31s (13:35:14–14:17:45 local time, UTC+05:30).

### Windows SQLite failures and reproduction

Five Robolectric tests failed opening synthetic database files with SQLite code 14 (SQLITE_CANTOPEN). Their original paths were 264–271 characters long. The affected suites were BeastDatabaseRobolectricTest, Phase55MigrationAndUiRobolectricTest, Phase58GAscensionFieldTestAcceptanceTest, Phase61WorkoutUndoMigrationPrivacyTest and Phase6WidgetsAndQuickLogRobolectricTest.

Changing only the process temporary paths resolved all five failures. Both XML result sets contained the same 316 test identities, including four Phase631PrivacyBackupTest and two Phase631WorkoutDurationTest cases. No tests were edited, filtered or skipped. Default Windows temp paths may reproduce the failures. For another run on this laptop use a fresh PowerShell process from the repository root.

```powershell
$env:JAVA_HOME = [Environment]::GetEnvironmentVariable('JAVA_HOME','User')
$env:GRADLE_OPTS = '-Dorg.gradle.workers.max=2 -Dorg.gradle.parallel=false -Dorg.gradle.console=plain'
$env:TEMP = 'D:\b802'
$env:TMP = $env:TEMP
$env:JAVA_TOOL_OPTIONS = '-Djava.io.tmpdir=D:\b802'
.\gradlew.bat :app:testDebugUnitTest --no-daemon
```

Lint reported 101 HardcodedText, 42 UnusedAttribute, 27 GradleDependency, 12 NewerVersionAvailable, 6 UnusedResources and 9 other warnings. Test compilation also flagged an always-true condition at Phase58GAscensionFieldTestAcceptanceTest.kt line 514. No warnings were suppressed.

## Handoff and assets

Global core.autocrlf remains true. Added repository .gitattributes for LF handoff text and shell scripts, CRLF Windows scripts, and binary assets. Restored 144 protected text files and SHA256SUMS from HEAD only after confirming the differences were CRLF-only. No digest regeneration or verifier edits. The full path list is in lf.txt. Git reports no content changes under gpu_handoff or app.

- **187/187 exact SHA-256 matches.** Unchanged `python -B gpu_handoff/verify.py` exited 0 with Python 3.10.11, NumPy 2.2.6 and Pillow 12.3.0.
- All 123 unique exercise IDs, asset paths, named animation clips and thumbnail references matched. Decoded 123 thumbnails and 30 portraits. Production and experimental binary assets matched HEAD. The production exercise manifest matched after in-memory line-ending normalization and was left untouched.
- All 18 experimental GLBs passed structural verification, including 10 exchange files and 8 LOD files. Of 123 job records, 8 have candidates, 115 are blocked and 0 approved. No jobs executed.
- APK inspection found 123 byte-matching exercise GLBs, 123 thumbnail paths, 30 rank portrait paths and no gpu_handoff path. No experimental integration or GPU regeneration.

## APK and signing

| Property | Verified value |
|---|---|
| APK | `D:\Project_Beast_Mode\app\build\outputs\apk\debug\app-debug.apk` |
| Size | 157,857,274 bytes (150.54 MiB) |
| APK SHA-256 | `b8ef8f7f0ed2e8d390fb74d0cb41aafb96c37bc71e0fb3afe946ad794eb20672` |
| APK signer SHA-256 | `11c21af52255bb069f0c913d3cd6d04f75d846949dd3e826fde40bbe4fc305bb` |
| Original certificate SHA-256 supplied by owner | `85339c70bcb3d3a8782c0b2b6911859a2da0635ab32dfe4b569ced2d5e10f472` |

The project and local Android debug locations contained no original key. Generated only the README development key at the Git-ignored repository root debug.keystore. Build Tools apksigner verified one signer and APK Signature Scheme v2. The certificate matched the new keystore. **Development only.** Updating the existing personal app requires the original compatible signing key. No phone installation, uninstall or user-data operation occurred.

## File and evidence inventory

- New repository files are .gitattributes and this report. The ignored debug.keystore stays local. Existing changes in .gitignore, AGENTS.md, gradlew, gradle/wrapper/gradle-wrapper.properties, gradlew.bat and .agents/skills/caveman were preserved. Nothing staged, committed, merged or pushed.
- Generated outputs include app/build, build, .gradle, .kotlin, temporary test files under D:\b802, SDK packages above and normal Gradle dependency and Robolectric caches. No release key. The local inventory.csv lists the build, project cache, short temp, installed SDK component and evidence directories, including pre-existing entries. It excludes shared user caches.
- Complete Gradle logs are under `%LOCALAPPDATA%\BeastBaseline802` in compileDebugKotlin.log, testDebugUnitTest.log, lintDebug.log, assembleDebug.log and testDebugUnitTest-retry.log. The same folder contains timing.log, first-test-xml, first-test-html, sdk.log, sdk2.log, repo.xml, tools.zip, lf.txt, verify.log, assets.log, apk-hash.log, apksigner.log and inventory.csv.
- Final test results are under app/build/test-results/testDebugUnitTest and app/build/reports/tests/testDebugUnitTest. Lint HTML, XML and text reports are under app/build/reports/lint-results-debug.*.

## Remaining gates

No remaining local build failure with the short temporary path. The original signing key is unavailable. Lint warnings remain. The Phase 8.0.1 patch provenance, InBody outbound privacy, fresh consent on restore, actual exercise duration integrity, device behavior, visual and professional acceptance remain separate verification tasks. Passing this baseline does not establish release readiness or personal-device upgrade compatibility. Work stopped at Step 1.
