# Phase 8.0.2 Step 2B — Cloud consent and restoration integrity

**Automated result.** Successful imports now revoke all app-managed AI permissions in the same transaction as the data merge. Model dispatch checks current Room grants for each attempt. Local processing, retention and synchronization cannot grant model access. The operating-system restore guard passed a database simulation. Physical transfer and provider behavior remain unverified.

Reviewed 2026-12-20 on `fix/phase-8-0-2-verification`, HEAD `5c3364d`, with accepted Step 2A changes present. Application version 2.4.4-beta (21), Room v9. No migration, version, signing, dependency, exercise timing, GPU or BEAST PRIME changes. No live AI calls, personal fixtures, device operations or publication.

## Permission and data-flow inventory

| Capability | Activation and persistence | Revocation and boundary |
|---|---|---|
| On-device InBody OCR, PDF parsing, review and history | Camera permission or a selected document. Manual entry also works. No AI switch required. Reviewed records persist in Room. | Cancel acquisition or review. No model payload for the scanner. `aiInBodyEnabled` and `aiInBodyConsent` are dormant, default false and confer no transport access. |
| Save a local report image | Per-review unchecked switch. A retained copy resides in the private scan folder. | Leave off to avoid saving a new image. Existing copies are unaffected by AI revocation. Android cloud exclusions remain in force. An explicitly exported ZIP can include images. |
| Synchronize a measurement locally | Separate unchecked review switch. Creates a local measurement row. | Leave off for future scans. Historical rows remain. Neither switch grants AI access. The disclosure explains the separate per-question choice. |
| AI Coach and requested meal text | `app_settings.aiCoachEnabled` AND `aiConsentGranted`. Explicit onboarding choice, Coach confirmation or Settings. Quick start defaults off. Shared grant is disclosed in each location. | Turn off in Settings or Coach. This also clears summary and wellness AI consent. Typed questions and explicit AI meal parsing require current authority. Voice, incoming text and unresolved local food parsing no longer automatically escalate to Gemini. |
| Numeric summary | `aiShareSummaryLogs`, default off, selected in onboarding, Coach confirmation or Settings. Requires Coach consent and a request for a summary. | Uncheck in Settings or disable Coach. Only nutrition, hydration, steps, training totals and PR count are in the basic summary. |
| Sensitive health context | Additional unchecked Compose state for one Coach question. Requires the numeric summary. Allows weight, rolling averages, waist, sleep, diet, allergy information and Guardian alerts. | Cleared on submission and mode or summary changes. Never persisted or imported. InBody reports, images, visceral fat, waist-to-hip ratio, journal text, finances and free-form automation context are excluded. |
| Women's wellness | `womens_wellness_preferences.moduleEnabled` and `shareWithAiConsent` plus all preceding Coach, summary and one-question health checks. Explicit Goddess Health privacy switch. | Switch off, disable module, disable Coach or restore. Only the consented readiness headline can be included. Raw cycle and symptom records, offline notes, combined safety flags and automation text are excluded from the outgoing summary. |
| AI meal photos | Independent `aiMealPhotoEnabled` AND `aiMealPhotoConsent` in Room. Explicit Settings or meal photo confirmation. Includes selected meal image and associated meal note when supplied. | Revoke in Settings. Camera callbacks cannot enable it. Incoming Android shares require a send confirmation even with an active grant. Quick Log no longer attaches the general command field to images. Legacy photo estimation and nutrition analysis use the same gate. |
| Local recovery, journal and automation | Local history and `coachContextEnabled` support local calculations. App lock, display privacy, widget visibility, private reminders and `showOnWidgets` govern local presentation. | None authorizes AI. Composite automation strings, raw injury notes, names, spending and private journals stay outside generated summaries. Offline Guardian checks remain in place. |

### Other boundaries

- Health Connect imports steps, sleep, weight and exercise through Android read permissions. `healthConnectEnabled` is an app preference, not a platform grant. The platform permission controller is checked on sync. Revoke via Health Connect. No Health Connect write or direct model transport was found. Imported values follow the same summary restrictions.
- Standard JSON, encrypted JSON, complete ZIP and selected CSV/calendar exports are user actions. JSON can contain journal entries, notes, report values, fingerprints and paths. ZIP can contain saved images. Standard wellness inclusion defaults off. The separate encrypted dialog initially selects it when wellness data exists. This existing export behavior was preserved. The user can turn it off or cancel. Neither export setting authorizes remote processing. Android share destinations and already exported copies remain outside app control.
- Other explicit Android shares include rank artwork, class information and beta feedback with optional diagnostics. Voice uses the system speech recognizer, which may use its provider's network. Cult links open external apps or pages. The existing Open Food Facts fallback can send an unmatched product barcode with a user agent by default, independently of AI permissions. It does not send a report. These paths were inventoried without changing their functionality.
- Firebase initialization and App Check provider registration are independent of model dispatch. No automatic Coach, report or meal model call from a worker was found. This audit does not certify zero SDK network traffic. A user can manually type or select sensitive content for an explicitly authorized request.

## Confirmed defects and enforcement

1. A merge that omitted settings or wellness preferences could retain active destination grants. Both tables are now reset unconditionally inside the import transaction. Legacy consent values can remain in backup files for compatibility but never authorize a restored profile. A missing or mismatched Room database fails before writes. Cancellation propagates through the transaction.
2. Generic settings updates, Health Connect writes and request counters could rewrite an old consent snapshot. Local writes now preserve current grants transactionally. Counters update only their own columns. Dedicated setters handle explicit changes. Disabling the wellness module clears its AI grant.
3. Capture callbacks silently enabled photo permissions. Incoming shares, speech and unresolved input could reach AI without an explicit send action. Removed these paths, unchecked the preselected Coach summary and separated the photo note from command text.
4. The old Coach formatter combined measurements, finances, safety flags and automation text. The latter could carry wellness data independently of the direct consent field. The new formatter uses the narrower permission matrix above.
5. `AuthorizedAi.kt` wraps each primary and fallback attempt. One Room query projects current grants. A second read after payload construction rejects changes before dispatch. An observer cancels the request coroutine on grant changes. Consent denial cannot initiate fallback. The model factory runs lazily behind the gate. Previously transmitted bytes cannot be recalled, and cancellation cannot guarantee a third-party server stops processing them.

## Android backup and transfer

Cloud backup rules exclude the database, preferences and scan folders. Device-to-device transfer intentionally includes the database and files. Room flags alone could therefore travel with records. `ConsentInstallGuard` clears grants in a transaction before exposing a database without its local no-backup marker. Only a completed reset creates that marker. `ConsentBackupAgent.onRestoreFinished` invalidates it for a subsequent open, including a restore over an existing installation. The merged manifest retains `allowBackup=true` and `fullBackupOnly=true`. The XML transfer policy is intact.

**Upgrade behavior.** The first database open after adopting this guard requires fresh AI consent once, including on an existing installation. Subsequent ordinary opens retain explicitly renewed grants. Local history stays intact. The design follows [Android Auto Backup exclusions and restore callbacks](https://developer.android.com/identity/data/autobackup).

## Backup and restoration test matrix

| Scenario | Evidence and result |
|---|---|
| Fresh database, missing row, incomplete flag pairs and dormant InBody flags | Fake transports observed zero unauthorized sends. |
| JSON v1 through v9 with no settings or wellness object over active grants | Every import succeeded, reset grants and preserved existing workout and InBody rows. These are minimal fixtures, supplemented by existing migration and backup tests. |
| Non-object settings, empty settings, wrong types and formerly enabled permissions | Successful imports ended with all external grants off. |
| Enabled standard and encrypted exports over an active profile | Both reset permissions. Coach stayed blocked until a fresh explicit grant. |
| Missing transaction context, wrong password, tampered envelope and corrupt nested records | Failed safely. Existing records and grants were preserved in the applicable tests. |
| Cancellation before commit | An enclosing Room transaction was cancelled after the merge. Settings and wellness grants rolled back. No UI cancellation or process kill was simulated. |
| Device transfer and ordinary reopen | Seeded an on-disk database with active grants and history. The guarded open reset grants and kept history. A normal reopen retained renewed consent. Simulated marker invalidation reset grants again. |
| Automatic backup | Packaged XML exclusions tested, merged manifest inspected. Real transport and restore callbacks require device verification. |

## Execution evidence

| Check | Total | Passed | Failed | Skipped |
|---|---:|---:|---:|---:|
| Targeted consent, privacy and backup security | 30 | 30 | 0 | 0 |
| Complete debug unit suite | 335 | 335 | 0 | 0 |

**Lint passed with 0 errors and 197 warnings.** Comparison by severity, issue ID, message and affected files found no added or removed warnings versus Step 2A. Final targeted tests took 6m 24s, the full suite took 3m 11s and lint took 12m 3s.

The targeted run includes 10 new ConsentRestorationTest cases, 9 InBodyPrivacyTest cases, 4 Phase631PrivacyBackupTest cases and 7 Phase56SecurityAndUiRobolectricTest cases. It exercised fake text and photo transports, independent grants, summary filtering, local sync, stale writes, revocation during a suspended request and restoration. The fallback path uses the same checked dispatch by code inspection. No live provider retry was performed. An initial test compilation error from using Closeable.use on Room was corrected with explicit cleanup. No tests were filtered from the full run or weakened.

Used JDK 21.0.4, Gradle 9.3.1, two workers, parallel projects off, and `D:\b802` for TEMP, TMP and java.io.tmpdir.

```powershell
.\gradlew.bat :app:testDebugUnitTest --no-daemon --tests com.example.ConsentRestorationTest --tests com.example.InBodyPrivacyTest --tests com.example.Phase631PrivacyBackupTest --tests com.example.Phase56SecurityAndUiRobolectricTest
.\gradlew.bat :app:testDebugUnitTest --no-daemon
.\gradlew.bat :app:lintDebug --no-daemon
```

Local evidence under `%LOCALAPPDATA%\Beast802Consent` includes compile.log, target1.log, target2.log, targeted-xml, full.log, full-xml, manifest-check.txt, lint.log and lint-before.xml / lint-after.xml. Standard HTML reports are under `app/build/reports`.

## Files changed in Step 2B

- `app/src/main/AndroidManifest.xml`
- Under `app/src/main/java/com/example/data/` — `ai/AuthorizedAi.kt` (new), `ai/BeastCoachEngine.kt`, `ai/BeastAiNutritionService.kt`, `backup/BackupExportManager.kt`, `backup/ConsentBackupAgent.kt` (new), `db/BeastDao.kt`, `db/BeastDatabase.kt`, `db/ExternalGrants.kt` (new), `health/BeastHealthConnectManager.kt`
- Under `app/src/main/java/com/example/ui/` — `BeastViewModel.kt` and `screens/` files `CoachScreen.kt`, `GoddessHealthScreen.kt`, `InBodyScannerComponents.kt`, `NutritionScreen.kt`, `OnboardingScreen.kt`, `QuickLogScreen.kt`, `ReportsSettingsBackupScreens.kt`
- `app/src/test/java/com/example/ConsentRestorationTest.kt` (new)
- `docs/PHASE_8_0_2_STEP_2B_CONSENT_RESTORATION.md` (this report)

## Physical verification still required

Use only synthetic profiles and a controlled test environment. Verify cloud backup exclusion, clean and existing-target transfer, first launch via Quick Log or widget, normal restart, failed and cancelled restore, screen rotation, capture followed by revocation, incoming shares, and revocation while offline or in flight. Confirm grants stay off after OS transfer and verify the actual network boundary with a controlled transport. Test OEM callback behavior, especially an existing target where the marker could survive if the OS bypasses the callback. No physical-device or release sign-off is claimed.
