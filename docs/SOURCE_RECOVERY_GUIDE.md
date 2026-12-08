# PROJECT BEAST MODE — Source Preservation & GitHub Recovery Guide

**Checkpoint:** Phase 5.9.1 (`v2.1.6-beta`, `versionCode = 9`)  
**Last Verified:** 2026-12-08

---

## 1. Verified GitHub Repository Status (Read-Only Inspection)

A read-only inspection of `https://github.com/Sankeerth28/Project_Beast_Mode` confirmed:

| Property | Verified Value |
|---|---|
| Repository URL | `https://github.com/Sankeerth28/Project_Beast_Mode` |
| Default Branch | `main` |
| Remote `HEAD` Commit | `216f2cbf20a1c50b5cf11880b294346bc25d81bf` |
| Remote `HEAD` Timestamp | `2026-12-06T14:30:37Z` |
| Remote `HEAD` Message | `feat(character): implement achievement unlock pipeline` |
| Remote File Count | `270` files (3 commits total: `82c17e925e84`, `110cd9333497`, `216f2cbf20a1`) |
| **Contains Phase 5D – 5.9.1?** | **NO** — GitHub stops at **Phase 5 Stage C**. None of Phase 5D, 5.5, 5.6, 5.7, 5.7.1, 5.8 (50 animated 3D models), 5.9 (30 character portraits), or 5.9.1 (`v2.1.6-beta`) are present on GitHub yet. |
| **Cloud Container Git State** | The AI Studio cloud container does **not** have a `.git` repository or GitHub push credentials. **No commit or push has been performed automatically.** |

---

## 2. Forensic Explanation: Archive Size Discrepancy (`87.53 MiB` -> `16.91 MiB`)

During the Phase 5.9.1 audit, the size drop between `Project_Beast_Mode_v2.1.4-beta_StageC_source.zip` and `Project_Beast_Mode_v2.1.5-beta_Phase59_source.zip` was inspected byte-by-byte:

| Archive | Total ZIP Size | File Count | Root Cause / Content Breakdown |
|---|---:|---:|---|
| `Project_Beast_Mode_v2.1.4-beta_StageC_source.zip` | `87.53 MiB` | `407` | **Accidentally bundled `.build-outputs/` (`70.49 MiB`) and `.aistudio/` (`3.05 MiB`)** build/platform artifacts; actual source + assets inside was only **`13.99 MiB`** (`app/` = `11.47 MiB`, `docs/` = `2.33 MiB`). |
| `Project_Beast_Mode_v2.1.5-beta_Phase59_source.zip` | `16.91 MiB` | `396` | Cleanly excluded `.build-outputs/` and `.aistudio/` while **growing** real project content (`app/` = `13.55 MiB` [+2.08 MiB for 20 character portraits], `docs/` = `3.10 MiB`). **Zero source or asset files were lost.** |
| `Project_Beast_Mode_v2.1.6-beta_Phase591_source.zip` | See `.sha256` | Verified clean | Latest Phase 5.9.1 sanitized archive; verified via isolated clean extraction build test in `/tmp` with zero secrets or build caches. All prior `v2.1.1-beta`..`v2.1.5-beta` archives in `exports/` are preserved untouched. |

---

## 3. How to Download the Latest Sanitized Source Export

### Option A — Download the Pre-Built Sanitized Archive (Recommended)
A verified, secret-scrubbed ZIP archive is generated directly in this project workspace at:
- **Path:** `exports/Project_Beast_Mode_v2.1.6-beta_Phase591_source.zip`
- **Checksum:** `exports/Project_Beast_Mode_v2.1.6-beta_Phase591_source.zip.sha256`
- **Download Steps in AI Studio:**
  1. Open the **File Explorer** panel in the AI Studio code editor.
  2. Expand the `exports/` folder.
  3. Right-click / select `Project_Beast_Mode_v2.1.6-beta_Phase591_source.zip` and download it to your local computer.
  4. Verify its SHA-256 checksum against `exports/Project_Beast_Mode_v2.1.6-beta_Phase591_source.zip.sha256`.

### What Is Explicitly Excluded From the Sanitized Source Export
- Signing secrets: `debug.keystore`, `debug.keystore.base64`, `*.jks`, `*.keystore`
- API keys / Firebase project credentials: `app/google-services.json`, `app/src/main/res/values/firebase_applet_config.xml`, `.env`
- Local machine config: `local.properties`
- Build artifacts & caches: `build/`, `app/build/`, `.gradle/`, `.build-outputs/`, `.aistudio/`, `exports/`, `*.apk`, `*.aab`
- User data: `*.db`, `*.db-wal`, `*.db-shm`, `*.beastenc.json`, user photos/backups

---

## 4. Safe Local GitHub Recovery & Push Procedure (Zero History Overwrite)

Run these commands on your **local machine** after downloading `Project_Beast_Mode_v2.1.6-beta_Phase591_source.zip`.  
**Never use `git push --force` on `main`.**

```bash
git clone https://github.com/Sankeerth28/Project_Beast_Mode.git
cd Project_Beast_Mode
git checkout -b release/v2.1.6-beta-phase591

mkdir -p ../beastmode_v216_export
unzip ~/Downloads/Project_Beast_Mode_v2.1.6-beta_Phase591_source.zip -d ../beastmode_v216_export

# Preview changes first (preserves .git!)
rsync -avnc --delete --exclude='.git' ../beastmode_v216_export/ ./
# Apply cleanly
rsync -av --delete --exclude='.git' ../beastmode_v216_export/ ./

# Mandatory secret audit (expected output: EMPTY)
git status --short | grep -iE 'keystore|google-services\.json|firebase_applet_config|\.env$|\.jks|local\.properties|\.apk$'

# Optional local build verification (place preserved debug.keystore in repo root for matching APK signature)
./gradlew :app:testDebugUnitTest --no-daemon
./gradlew :app:lintDebug --no-daemon
./gradlew :app:assembleDebug --no-daemon

git add -A
git commit -m "chore(release): sync Phase 5D through 5.9.1 beta checkpoint (v2.1.6-beta)"
git push -u origin release/v2.1.6-beta-phase591
```

> **Note on Building Without `google-services.json`:** `app/build.gradle.kts` configures `missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN`, and `AppCheckInit.kt` looks up `recaptcha_site_key` dynamically. Offline compilation (`:app:compileDebugKotlin`) and all 233 unit/Robolectric tests work cleanly without `google-services.json`. For signing an installable APK locally, place your offline-preserved `debug.keystore` in the repository root (already gitignored).

---

## 5. Signing Keystore Preservation & Room Schema Note

- **In-Place Upgrade Compatibility**: Back up `debug.keystore` offline (SHA-256 `85:33:9C:70:BC:B3:D3:A8:78:2C:0B:2B:69:11:85:9A:2D:A0:63:5A:B3:2D:FE:4B:56:9C:ED:2D:5E:10:F4:72`) — never commit it to GitHub.
- **Room Database Schema**: Schema **v5** (53 tables) is defined in `app/src/main/java/com/example/data/db/` with explicit migrations `MIGRATION_1_2`..`MIGRATION_4_5` (`docs/DATABASE_MIGRATIONS.md`) and idempotent `LegacyDataReconciler`.
