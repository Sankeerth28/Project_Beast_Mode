# BUILD & RECOVERY GUIDE — PROJECT BEAST MODE

## 1. Environment & Preservation Rules (CRITICAL)

- **Application ID**: `com.aistudio.beastmode.gkpxqv` (NEVER change — preserves upgrade compatibility over installed APKs).
- **Namespace**: `com.example` (NEVER change).
- **Signing Configs & Keystore**: NEVER delete or alter `signingConfigs` (`release`, `debugConfig`), `buildTypes` signing assignments in `app/build.gradle.kts`, `debug.keystore`, or `debug.keystore.base64`.
- **No `local.properties`**: Never create or commit a `local.properties` file in this cloud environment (`ANDROID_SDK_ROOT` is pre-configured).
- **Use `gradle` (NOT `./gradlew`)**: Always invoke `gradle <task> --no-daemon`.
- **API 24+ Rule**: `minSdk = 24`. Do NOT use `java.time.*` in `app/src/main/` without core library desugaring—use `com.example.core.DateUtils` (`SimpleDateFormat` + `java.util.Calendar`) instead.

## 2. Standard Verification Commands

Run tasks sequentially (never overlap multiple Gradle processes):

```bash
# 1. Run all JVM unit tests and Robolectric tests (174 tests across 29 suites)
gradle :app:testDebugUnitTest --no-daemon

# 2. Run Android Lint (verified: 0 errors, 153 warnings)
gradle :app:lintDebug --no-daemon

# 3. Assemble signed debug APK
gradle :app:assembleDebug --no-daemon
```

### Verified Artifact Output
- **APK Path**: `app/build/outputs/apk/debug/app-debug.apk`
- **APK Size**: `110,221,677` bytes (`105.12 MiB`)
- **Version**: `versionCode = 3`, `versionName = "2.1"`

## 3. Data & Upgrade Recovery

### Upgrading from Room v4 → v5 (and 27 → 96 Exercises)
- `BeastDatabase` registers explicit migrations: `MIGRATION_1_2`, `MIGRATION_2_3`, `MIGRATION_3_4`, `MIGRATION_4_5`.
- **No destructive migration** is used for upgrades; existing users keep all 48 v4 tables intact, and `insertExercisesIgnore` seamlessly expands the exercise catalog from 27 to 96 exercises without duplicating or overwriting existing records.
- Before installing a new debug APK on a physical device with live personal records, export a **Password-Protected Encrypted Backup (`.beastenc.json`)** from **Backup & Export**.

### Restoring Backups (Encrypted & Plaintext)
- **Encrypted Backups (Phase 5.6)**: `BackupScreen` auto-detects `BEAST_ENCRYPTED_BACKUP` files, prompts for the user password, authenticates AES-256-GCM + AAD in memory, and restores atomically inside a Room transaction (existing DB remains 100% untouched on wrong password or tampering).
- **Plaintext Schema v5 & v1–v4 Backups**: Remain 100% restorable via `BackupExportManager.restoreBackupJson(...)`.
- **Sensitive Health Exclusion Default**: Ordinary JSON/ZIP and encrypted exports default to `includeSensitiveWomensHealth = false` unless explicitly opted in.

### One-Tap Sensitive Data Wipe vs Full App Wipe
- **Goddess Health Privacy Tab**: Permanently deletes `menstrual_cycles`, `wellness_symptom_logs`, and resets `womens_wellness_preferences` without touching workouts, nutrition, or XP. (Cannot remotely delete previously exported files.)
- **Settings → Wipe All User Records**: Requires typed confirmation (`WIPE`) and clears all user tables (including all 5 Phase 5.5 tables) while preserving the 96-exercise and food catalogs.
