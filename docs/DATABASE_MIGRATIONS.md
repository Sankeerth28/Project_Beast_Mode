# DATABASE SCHEMA & MIGRATIONS — PROJECT BEAST MODE

**Engine**: AndroidX Room SQLite (`com.example.data.db.BeastDatabase`)
**Current Version**: **v5** (**53 Tables**)
**Migration Policy**: Strictly explicit, non-destructive `Migration(from, to)` classes. Never wipe user records on app update.

## 1. Migration History

| Migration | Schema Change | Policy & Verification |
|---|---|---|
| `v1 → v2` (`MIGRATION_1_2`) | Added Ascension 2.0 progression, missions, badges, vision/journal & customization tables | Explicit additive DDL (`CREATE TABLE IF NOT EXISTS` / `ALTER TABLE ADD COLUMN`) |
| `v2 → v3` (`MIGRATION_2_3`) | Added Cult Command Centre tables (memberships, gym check-ins, visits, milestones) & settings fields | Explicit additive DDL |
| `v3 → v4` (`MIGRATION_3_4`) | Added `pausedAtMs` and `totalPausedMs` columns to `workout_sessions` for accurate pause-aware session timers (48 tables total) | Explicit `ALTER TABLE` |
| **`v4 → v5` (`MIGRATION_4_5`)** | **Added 5 normalized Phase 5.5 tables (53 tables total) + date indexes** | **Explicit `CREATE TABLE IF NOT EXISTS` + `CREATE INDEX IF NOT EXISTS`; verified via authentic SQLite v4→v5 Robolectric upgrade test** |

## 2. Phase 5.5 New Tables (`v5`, Tables 49–53)

| # | Table Name | Entity Class | Key Columns & Purpose |
|---|---|---|---|
| 49 | `user_personalization_profiles` | `UserPersonalizationProfileEntity` | Singleton (`id = 1`). Stores `preferredName`, `dateOfBirthIso`, `genderIdentity`, separate `physiologicalSexForEquations`, `primaryGoal`, `experienceLevel`, `availableTrainingDays` (2..6), `trainingLocation`, `availableEquipmentCsv`, `musclePrioritiesCsv`, `injuriesRestrictionsCsv`, `occupationActivityLevel`, `allergiesCsv`, `regionalCuisine`, `monthlyFoodBudgetInr`, `transformationPath`, `characterAppearanceStyle`, `usesManualMacroOverrides`, `safetyFlagsCsv`, `profileCompleted`. |
| 50 | `nutrition_target_history` | `NutritionTargetHistoryEntity` | Indexed on `effectiveDateIso`. Audit log of calculated, manual, or user-confirmed progress-calibrated calorie, macro, fibre, and hydration targets with `source` and `methodologySummary`. |
| 51 | `menstrual_cycles` | `MenstrualCycleEntity` | Indexed on `startDateIso`. Strictly opt-in private cycle log (`startDateIso`, `endDateIso`, `cycleLengthDays`, `bleedingIntensity`, `isIrregularFlag`, `notes`). |
| 52 | `wellness_symptom_logs` | `WellnessSymptomLogEntity` | Indexed on `localDate`. Daily symptom readiness log (`cramps`, `headache`, `fatigue`, `bloating`, `moodScore`, `cravings`, `appetite`, `sleepQuality`, `energyLevel`, `stressLevel`, `bleedingIntensity`, `customSymptomsCsv`, `notes`). |
| 53 | `womens_wellness_preferences` | `WomensWellnessPreferencesEntity` | Singleton (`id = 1`). Opt-in flags (`moduleEnabled = false` by default, `irregularCycleMode`, `privateCycleRemindersEnabled`, `showOnWidgets = false`, `shareWithAiConsent = false`, condition support toggles for PCOS/Endometriosis/Perimenopause/Menopause/Pregnancy/Postpartum/Breastfeeding). |

## 3. Preserved v4 Tables (Tables 1–48)

All 48 v4 entities remain untouched in schema and data: `user_profile`, `fitness_goals`, `app_settings`, `body_measurements`, `inbody_reports`, `progress_photos`, `exercise_library`, `workout_programs`, `workout_templates`, `workout_sessions`, `workout_sets`, `personal_records`, `cardio_sessions`, `food_database`, `food_logs`, `meal_templates`, `water_logs`, `sleep_logs`, `step_logs`, `habit_definitions`, `habit_logs`, `expense_entries`, `budget_settings`, `wishlist_items`, `xp_transactions`, `achievements`, `weekly_reviews`, `coach_messages`, `reminder_configs`, `daily_checkins`, `recipes`, `milestone_definitions`, `daily_missions`, `journal_entries`, `vision_board_items`, `comeback_events`, `wrapped_snapshots`, `custom_themes`, `custom_titles`, `streak_freezes`, `cult_memberships`, `cult_checkins`, `cult_gyms`, `cult_goals`, `cult_milestones`, `cult_notes`, `health_connect_sync_logs`, `exercise_3d_preferences`.

## 4. Backup & Restore Compatibility (`BACKUP_SCHEMA_VERSION = 5`)

- **Forward Export**: Schema v5 exports all user tables plus `includesSensitiveWomensHealth` boolean metadata. When `includeSensitiveWomensHealth = false`, the three sensitive tables (`womensWellnessPreferences`, `menstrualCycles`, `wellnessSymptomLogs`) are completely omitted from the JSON/ZIP archive.
- **Backward Restore**: `BackupExportManager.restoreBackupJson(...)` accepts schema versions `1..5` transparently, preserving defaults for any v5 tables absent in older v1–v4 backup files.
