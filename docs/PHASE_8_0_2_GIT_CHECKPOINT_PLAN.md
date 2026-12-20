# Phase 8.0.2 checkpoint proposal

Review branch `fix/phase-8-0-2-verification` at `5c3364d`. This is an inventory only. No staging, commit, push or merge. Preserve the existing branch ancestry.

## Suggested review order

1. Windows wrapper and attributes together. Keep the official batch launcher and repository LF, CRLF and binary rules. The working tree can report gradlew and wrapper properties as modified due to normalization. Both have zero content delta against HEAD. Do not force a rewrite. No JDK, SDK or local properties in Git.
2. Optional workstation tooling separately. Check the Caveman license, project instructions and Graphify exclusions before sharing. Keep generated indexes out.
3. Local InBody extraction and local measurement sync with InBodyPrivacyTest.
4. External grant enforcement, Android transfer rules, restore transactions and consent tests. Keep the Room open callback with the grant guard.
5. Exercise tracking, timing, phase and reward corrections with ExerciseIntegrityTest. Include the cross-feature restore cases from ConsentRestorationTest here after timer mapping exists.
6. Documentation and acceptance evidence last. Retain the historical reports unchanged.

Split shared files by hunk only after approval. Review InBody controls and disclosures across 3–4, central logging across 3 and 5, and ViewModel, Quick Log and backup across 4–5. If those changes cannot build independently, combine 3–5 in one stabilization commit with all three test files. Run regression checks for each candidate tree. Inspect staged names, sizes and `git diff --cached --no-renames --stat`, run whitespace and secret checks and compare with this inventory before any approved commit. Publishing requires separate approval.

## Screening

Reviewed the HEAD delta and nonignored new files. Checked paths and binary markers, credential patterns, email, phone and identifying-field patterns. Matches were synthetic fixture passwords, dates and an invalid example address. No signing key, real credential, personal health export, APK, local DB, temporary artifact or private log identified. Public certificate fingerprints and local tool paths in prior evidence are documentation. Review workstation paths and redaction before any external publication. Pattern checks cannot establish absence of all sensitive content. Keystores, google-services.json and build outputs are ignored. Never bulk-add the workspace.

## Exact candidate inventory

45 tracked content changes and 18 new paths. M means tracked and A means proposed addition. Each path appears once.

### Windows wrapper

- A `gradlew.bat`

### Git line endings

- A `.gitattributes`

### Local tooling

- A `.agents/skills/caveman/LICENSE`
- A `.agents/skills/caveman/README.md`
- A `.agents/skills/caveman/SKILL.md`
- M `.gitignore`
- M `AGENTS.md`

### InBody privacy

- M `app/src/main/java/com/example/core/InBodyScannerEngine.kt`
- M `app/src/main/java/com/example/ui/scanner/InBodyDocumentPipeline.kt`

### Consent and restoration

- M `app/src/main/AndroidManifest.xml`
- A `app/src/main/java/com/example/data/ai/AuthorizedAi.kt`
- M `app/src/main/java/com/example/data/ai/BeastAiNutritionService.kt`
- M `app/src/main/java/com/example/data/ai/BeastCoachEngine.kt`
- A `app/src/main/java/com/example/data/backup/ConsentBackupAgent.kt`
- M `app/src/main/java/com/example/data/db/BeastDao.kt`
- M `app/src/main/java/com/example/data/db/BeastDatabase.kt`
- A `app/src/main/java/com/example/data/db/ExternalGrants.kt`
- M `app/src/main/java/com/example/data/health/BeastHealthConnectManager.kt`
- M `app/src/main/java/com/example/ui/screens/CoachScreen.kt`
- M `app/src/main/java/com/example/ui/screens/GoddessHealthScreen.kt`
- M `app/src/main/java/com/example/ui/screens/NutritionScreen.kt`
- M `app/src/main/java/com/example/ui/screens/OnboardingScreen.kt`
- M `app/src/main/res/xml/backup_rules.xml`
- M `app/src/main/res/xml/data_extraction_rules.xml`

### Exercise performance

- M `app/src/main/java/com/example/core/AscensionEngine.kt`
- M `app/src/main/java/com/example/core/BeastCommandRouter.kt`
- M `app/src/main/java/com/example/core/BeastGuardianSafetyEngine.kt`
- M `app/src/main/java/com/example/core/BeastSmartSuggestionsEngine.kt`
- M `app/src/main/java/com/example/core/ExerciseTimerEngine.kt`
- M `app/src/main/java/com/example/core/ExerciseTrackingTypes.kt`
- M `app/src/main/java/com/example/core/PrimeWarmupEngine.kt`
- M `app/src/main/java/com/example/core/ResetCooldownAndRecoveryEngine.kt`
- M `app/src/main/java/com/example/data/BeastRepository.kt`
- M `app/src/main/java/com/example/notifications/BeastNotificationHelper.kt`
- M `app/src/main/java/com/example/ui/screens/ActiveWorkoutScreen.kt`
- M `app/src/main/java/com/example/ui/screens/ExerciseTimerComponents.kt`
- M `app/src/main/java/com/example/ui/screens/GuardianSafetyDialogAndRecovery.kt`
- M `app/src/main/java/com/example/ui/screens/LifestyleScreens.kt`
- M `app/src/main/java/com/example/ui/screens/PrimeRecoverGuardianComponents.kt`
- M `app/src/main/java/com/example/ui/screens/QuickLogPanels.kt`
- M `app/src/main/java/com/example/ui/screens/TrainPresenters.kt`
- M `app/src/main/java/com/example/widgets/BeastWidgetSnapshot.kt`
- M `app/src/main/java/com/example/widgets/BeastWidgets.kt`

### Regression tests

- A `app/src/test/java/com/example/ConsentRestorationTest.kt`
- A `app/src/test/java/com/example/ExerciseIntegrityTest.kt`
- A `app/src/test/java/com/example/InBodyPrivacyTest.kt`

### Documentation

- M `CHANGELOG.md`
- M `DOCUMENTATION.md`
- M `README.md`
- M `docs/BACKLOG.md`
- A `docs/PHASE_8_0_2_BASELINE_BUILD_REPORT.md`
- A `docs/PHASE_8_0_2_DEVICE_ACCEPTANCE_CHECKLIST.md`
- A `docs/PHASE_8_0_2_FINAL_REGRESSION_REPORT.md`
- A `docs/PHASE_8_0_2_GIT_CHECKPOINT_PLAN.md`
- A `docs/PHASE_8_0_2_STEP_2A_INBODY_PRIVACY.md`
- A `docs/PHASE_8_0_2_STEP_2B_CONSENT_RESTORATION.md`
- A `docs/PHASE_8_0_2_STEP_2C_EXERCISE_INTEGRITY.md`

### Shared implementation files

- M `app/src/main/java/com/example/data/backup/BackupExportManager.kt`
- M `app/src/main/java/com/example/data/logging/BeastCentralLoggingService.kt`
- M `app/src/main/java/com/example/ui/BeastViewModel.kt`
- M `app/src/main/java/com/example/ui/screens/InBodyScannerComponents.kt`
- M `app/src/main/java/com/example/ui/screens/QuickLogScreen.kt`
- M `app/src/main/java/com/example/ui/screens/ReportsSettingsBackupScreens.kt`
