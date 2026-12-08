# PRIVACY & SECURITY ARCHITECTURE — PROJECT BEAST MODE (PHASE 5.6 HARDENED)

## 1. Local-First Privacy Posture

- **Zero Forced Accounts**: Full app functionality works offline with zero sign-in, zero remote analytics SDKs, zero ad networks, and zero background telemetry.
- **Zero Residual Owner Metrics (Verified in Phase 5.6)**: Fresh installations start with neutral defaults in `UserProfileEntity`, `FitnessGoalsEntity`, `BeastSeedData`, and `OnboardingScreen` (verified by automated fresh-install owner-leakage Robolectric test).
- **Strict Permission Minimization**: Media selection uses Android Photo Picker (`PickVisualMedia`) without broad storage permissions; notification, biometric, and Health Connect permissions are strictly optional and user-initiated.
- **Local Friends Beta Feedback (`BetaFeedbackBuilder.kt`)**: Generates plain-text reports strictly on-device for manual sharing via Android Share Sheet (zero automatic upload; zero weight, food, menstrual, photo, journal, AI, or credential records included).

## 2. Sensitive Women's Health & Reproductive Data Safeguards

| Surface | Policy | Technical Enforcement |
|---|---|---|
| **Module Activation** | Strictly opt-in (`OFF` by default); never inferred from gender | `WomensWellnessPreferencesEntity.moduleEnabled = false` |
| **12 Android Home Widgets** | Strictly excluded | `BeastWidgetSnapshotLoader` never queries `menstrual_cycles`, `wellness_symptom_logs`, or `womens_wellness_preferences` |
| **Standard Notifications** | Strictly excluded | Standard workout/meal/hydration/Cult reminders never expose cycle or symptom text |
| **Optional Gemini AI Coach** | Strictly excluded by default | `BeastViewModel.buildCoachSnapshot()` keeps `consentedAiWellnessSummary = null` unless BOTH global AI log sharing AND `shareWithAiConsent` are enabled |
| **Ordinary JSON & ZIP Backups** | **Excluded by default (`false`)** | `BackupExportManager.exportFullBackupJson` & `exportCompleteZipArchive` default `includeSensitiveWomensHealth = false` (opt-in required) |
| **Encrypted Backups (Phase 5.6)** | **AES-256-GCM + PBKDF2-HMAC-SHA256** | `EncryptedBackupCrypto` (210k iterations, 16B random salt, 12B random IV, 128-bit GCM tag, AAD header binding, in-memory GZIP, zero plaintext temp files, atomic Room restore/rollback; see `docs/BACKUP_SECURITY.md`) |
| **Deletion Control** | Instant one-tap deletion | `BeastViewModel.deleteAllSensitiveWomensHealthData()` atomically wipes menstrual/symptom/preferences tables without touching workouts, nutrition, or XP |

## 3. Optional Gemini AI Security Controls

- **OFF by Default**: `AppSettingsEntity.aiCoachEnabled = false`, `aiConsentGranted = false`, `aiMealPhotoEnabled = false`.
- **Firebase AI Logic (App Check)**: Uses `Firebase.ai` with zero hardcoded Gemini API keys in source code or `BuildConfig`.
- **Rate-Limiting & User Control**: Client-side cap (`aiDailyCap = 15/day`) + 5-second cooldown; progress photos and raw InBody images are never sent automatically; AI never auto-mutates calorie/macro targets or budgets.

## 4. Honest Security Limitations (Transparent Disclosure)

1. **Room SQLite Storage**: Data is stored inside Android's private app sandbox (`/data/data/com.aistudio.beastmode.gkpxqv/databases/`), protected by Android OS sandboxing and OS-level File-Based Encryption (FBE) when a screen lock is set. The SQLite database itself is **not** wrapped with SQLCipher database-level encryption.
2. **Optional Biometric Lock**: Android `BiometricPrompt` provides **UI-level access control** when opening or resuming the app; it does **not** encrypt the underlying SQLite database.
3. **Plaintext vs Encrypted Backups**: Use **Encrypted Backup (AES-256-GCM)** whenever exporting backups to cloud storage or including sensitive health data. Deleting data inside the app cannot remotely delete files previously exported outside the app.
4. **No Medical Device Claim**: Project Beast Mode is a personal fitness & wellness tracking tool—not a medical device, diagnostic system, contraceptive method, or substitute for licensed clinical care.
