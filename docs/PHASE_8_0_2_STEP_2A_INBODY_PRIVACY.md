# Phase 8.0.2 Step 2A — InBody privacy

**Result.** No automatic route from an InBody scan to an external AI request was found in the reviewed application code. The scanner stays local. This is a source review with synthetic Android JVM tests. It cannot certify network behavior on a physical device, third-party SDK internals or data a person independently supplies to another feature.

Reviewed on 2026-12-20 against commit `5c3364d` on `fix/phase-8-0-2-verification`. Version 2.4.4-beta (21), Room 9. No real reports or external AI calls were used. No changes to cloud consent restoration, duration tracking, signing, dependencies, assets or database schema.

## Findings and corrections

| Finding | Change and evidence |
|---|---|
| The local preview copied arbitrary OCR lines after a blacklist pass. Unlabelled names and IDs survived. | The draft retains a locally reconstructed summary using a fixed device label and typed weight and height. No arbitrary OCR lines enter that summary. Tested four scanner sources with labelled and unlabelled canaries. |
| A date of birth could be selected before the test date. An empty weight could consume a numeric patient ID on the following line. | Exclude recognized identifier fields from extraction, preserve boundaries and prefer explicit test dates. Test missing weight, split DOB, mixed headers and separate history. Require an explicit review check before saving. |
| Saving an identifiable image and syncing measurements were initially selected. Synced weight and waist could later appear in an authorized Coach summary. | Both switches now start off. The review describes ZIP inclusion and possible Coach sharing. Earlier images and previously synced measurements remain unchanged. |
| Automatic cloud backup excluded `inbody_photos` while the scanner writes `filesDir/inbody_scans`. | Both Android cloud backup policies exclude the actual folder and retain the older exclusion. Tests inspect packaged XML for the folder and database exclusions. Device transfer policy is unchanged. |
| Widget feedback repeated the report date and editable device label. Camera errors echoed provider exception text. | The home-screen status now says only “InBody entry saved”. Camera failures show fixed recovery instructions. The synthetic save checks widget preferences and Android log entries. |
| Standard JSON and ZIP could leave the app without an InBody-specific warning. ZIP includes saved report copies. | Require confirmation for unencrypted backup or JSON sharing when reports are present. Warn about images for ZIP. Preserve existing sensitive wellness warnings. |
| The gallery decoder treated a bounds-only null bitmap as failure. Hashing and decoding also opened the provider separately. | Native graphics reproduced a null gallery result while the camera file decoded. InBody now hashes, reads EXIF and decodes a single local byte buffer. The same 32 × 16 synthetic PNG passed via both paths. No shared meal scanner changes. |

## Data flow and trust boundaries

1. **Acquisition.** `InBodyAndPhotosScreens.kt` and `QuickLogScreen.kt` use `rememberInBodyScannerWorkflow` in `InBodyScannerComponents.kt`. CameraX writes a temporary image under `cacheDir/inbody_scanner_temp`. Gallery and screenshot use the Android photo picker. PDF uses OpenDocument. A chosen provider may itself fetch a remote file. The scanner makes no AI request to obtain it.
2. **Extraction.** `InBodyDocumentPipeline.kt` uses local bitmap decoding, rotation and bundled ML Kit text recognition. PDF processing reads embedded text, renders pages with PdfRenderer and combines local OCR with embedded text when needed. Temporary PDF deletion runs in a finally block. Camera cleanup, cancel, save and stale-file sweeping cover normal cleanup. Raw text, images and PDF contents are sensitive while in memory. They are never treated as safe AI inputs.
3. **Parsing and review.** `InBodyScannerEngine.parseOcrText` separates history, parses measurements and segmental regions, validates and derives fields, and computes a fingerprint. The review supports corrections, duplicate handling and optional image storage. Onboarding also accepts manually confirmed values without scanner AI. The image preview itself can show identifiers. The summary is local and is not an outbound payload.
4. **Storage.** `draftToEntity` maps typed fields, history, segmental data, provenance, fingerprint, optional image path and editable notes into `InBodyReportEntity`. Room has no raw OCR column. `BeastViewModel` and Quick Log both call `BeastCentralLoggingService.saveInBodyScanAtomic`. User-selected synchronization writes a separate body measurement. The local undo event retains a summary. Saved attachments are compressed private JPEGs. Existing records remain editable via `entityToDraft`.
5. **Backups and sharing.** `BackupExportManager` exports structured reports, notes, fingerprints and optional paths to JSON. Encrypted backup encrypts that JSON. Neither embeds image bytes. Explicit complete ZIP includes photos, JSON and CSVs. Measurements CSV may include synced numbers and notes. `MainActivity.shareExportFile` writes to `cacheDir/exports` and grants a selected recipient read access through FileProvider. Shared exports can remain in cache. The beta feedback builder receives selected diagnostics and user-entered text, with no automatic scan attachment.
6. **AI boundary.** `BeastViewModel.buildCoachSnapshot` reads visceral fat and waist-to-hip ratio for offline guidance. `BeastCoachEngine.buildAuthorizedSummaryText` omits those fields and the user name. The model input is the user question and optional formatted context. The automation summary uses training, nutrition, recovery and profile inputs, not the report. The other generation paths in `BeastCoachEngine` and `BeastAiNutritionService` consume meal text or selected meal images. Quick Log keeps these separate from the InBody workflow. No scanner call site uses the dormant InBody AI flags. No OCR string, document URI, attachment, report notes or report identifier is automatically passed to these model calls.
7. **Diagnostics.** Reviewed application logging, scanner exceptions, backup errors, feedback and the merged debug manifest. No scanner Logcat writes or report-bearing analytics or crash-reporting hooks were found. General AI error logging exists outside the scanner. Core scanner errors use local messages. ML Kit and DataTransport components are present. Tests exercised application logs during synthetic parsing, save and restore, not third-party telemetry on a device.

## Reproducible verification

Used JDK 21.0.4, Gradle 9.3.1, two workers, parallel projects disabled and the Step 1 short Windows temp directory.

```powershell
$env:JAVA_HOME = [Environment]::GetEnvironmentVariable('JAVA_HOME','User')
$env:TEMP = 'D:\b802'
$env:TMP = $env:TEMP
$env:JAVA_TOOL_OPTIONS = '-Djava.io.tmpdir=D:\b802'
$env:GRADLE_OPTS = '-Dorg.gradle.workers.max=2 -Dorg.gradle.parallel=false -Dorg.gradle.console=plain'
.\gradlew.bat :app:testDebugUnitTest --no-daemon --tests com.example.InBodyPrivacyTest --tests com.example.Phase631PrivacyBackupTest
.\gradlew.bat :app:testDebugUnitTest --no-daemon
.\gradlew.bat :app:lintDebug --no-daemon
```

| Check | Result |
|---|---|
| Final targeted run | 13 passed, 0 failed, 0 skipped (9 new and 4 existing) |
| Full debug unit suite | 325 passed, 0 failed, 0 skipped (316 baseline plus 9) |
| Android lint | 0 errors, 197 warnings. No additions or removals compared by severity, issue ID, message and file against Step 1. |

The initial default-graphics run passed 12 tests. Switching the synthetic image test to native graphics reproduced the gallery failure. The corrected implementation passed with the native assertion retained. No test was disabled or weakened.

Synthetic tests cover identifiers, ambiguous ranges, malformed OCR, invalid and encrypted PDF rejection, manual correction, Room persistence, segmental lean and fat values, historical series, JSON round trip, log canaries, widget feedback, cloud exclusion rules and both states of the Coach summary formatter. The existing suite also exercises database upgrades. No live AI model was invoked.

Local evidence is in `%LOCALAPPDATA%\Beast802Privacy`. See `native-before.xml`, `native.log`, `target2.log`, `targeted-xml`, `full.log`, `full-xml`, `lint.log`, `lint-before.xml` and `lint-after.xml`. Standard reports are in `app/build/reports/tests/testDebugUnitTest/` and `app/build/reports/lint-results-debug.*`.

## Limits and follow-up

- OCR cannot reliably distinguish every unlabelled numeric ID or birth date from a measurement or report date. Check the original before confirming. User-entered notes and labels may also be sensitive. This change does not sanitize old rows, previously exported files, existing widget state or prior backups.
- A user can independently paste identifying text into Coach, choose a report as a meal photo, or send a backup to another app. Those separate inputs are outside the scanner boundary. The changes do not claim a general personal-data filter.
- No phone, camera hardware, valid multi-page PDF rendering, live OCR accuracy, Compose interaction, process-death cleanup, network capture, device transfer or real backup transport was verified. A physical-device review with synthetic documents remains necessary. No clinical or release sign-off is implied.

## Files changed

- `app/src/main/java/com/example/core/InBodyScannerEngine.kt`
- `app/src/main/java/com/example/data/logging/BeastCentralLoggingService.kt`
- `app/src/main/java/com/example/ui/scanner/InBodyDocumentPipeline.kt`
- `app/src/main/java/com/example/ui/screens/InBodyScannerComponents.kt`
- `app/src/main/java/com/example/ui/screens/ReportsSettingsBackupScreens.kt`
- `app/src/main/res/xml/backup_rules.xml`
- `app/src/main/res/xml/data_extraction_rules.xml`
- `app/src/test/java/com/example/InBodyPrivacyTest.kt` (new)
- `docs/PHASE_8_0_2_STEP_2A_INBODY_PRIVACY.md` (this report)

The separately requested BEAST PRIME specification is recorded in `docs/BACKLOG.md` only. Implementation remains gated on completion of stabilization and approval of the detailed methodology.
