# Ascension Native Widget System 2.0 (Phase 6B)

## 1. Complete 15-Widget Inventory

| # | Widget Provider | Status | Interactive Actions |
|---|---|---|---|
| 1 | `TransformationWidgetProvider` | Upgraded | Opens Home / Transformation Roadmap |
| 2 | `WorkoutWidgetProvider` | **Upgraded (Dual-Mode Live)** | Idle: `Start Today's Workout` (respects clinical safety gate). Active: `-Weight`, `+Weight`, `-Reps`, `+Reps`, `Log Set`, `Undo Set`, `Next Exercise`, `Pause/Resume`, `Finish` (opens confirmed finish sheet) |
| 3 | `NutritionWidgetProvider` | **Upgraded (Fuel Command)** | `AI Log`, `Voice`, `Repeat Last`, `Undo`, opens Nutrition (`ED` / privacy masking respected) |
| 4 | `HydrationWidgetProvider` | **Upgraded** | `+100 ml`, `+250 ml`, `+500 ml`, `+Bottle` (configurable 500/750/1000 ml), `Undo` |
| 5 | `DisciplineWidgetProvider` | **Upgraded** | 1-tap `Check Next Manual Habit`, opens Habits & Discipline |
| 6 | `BodyProgressWidgetProvider` | **Upgraded** | Quick Weight/Waist button (opens `QuickLogActivity` with biometric gate if enabled), respects `widgetPrivacyHideWeight` |
| 7 | `RankXpWidgetProvider` | Preserved | Displays authoritative Rank, Level, XP progress, opens Character Evolution |
| 8 | `MotivationWidgetProvider` | Preserved | Displays dynamic persona-appropriate motivation, opens Briefings |
| 9 | `CultAttendanceWidgetProvider` | Preserved | Displays weekly/monthly/total gym visits & milestone progress |
| 10 | `CultMembershipWidgetProvider` | Preserved | Displays membership status, days left & renewal reminder schedule |
| 11 | `CultGymMissionWidgetProvider` | Preserved | Combines today's workout mission with quick Cult companion launch |
| 12 | `CultMembershipValueWidgetProvider` | Preserved | Cost-per-visit analytics (masked when `widgetPrivacyHideCultValue = true`) |
| 13 | `SupplementsWidgetProvider` | **NEW** | Shows next pending user-configured supplement, `Mark Taken`, `Undo` |
| 14 | `RecoveryWidgetProvider` | **NEW** | Shows latest sleep & recovery status, `Log 7.5h Sleep`, `Mark Rest Day`, `Quick Check-In` |
| 15 | `CommandCentreWidgetProvider` | **NEW** | Configurable quick-launch hub (`AI Meal`, `Voice`, `+Water`, `Workout`, `Supplements`, `Sleep/Recovery`, plus optional discreet in-app Wellness shortcut) |

---

## 2. Live Interactive Workout Widget + Ongoing Notification Sync
- **Single Source of Truth**: Every widget button (`BeastWidgetActionReceiver`) and ongoing notification button (`Log Set`, `Pause/Resume`, `Next`) dispatches through `BeastCentralLoggingService`.
- **Atomic State Synchronization**: Logging a set updates Room `workout_sets` & `workout_sessions`, evaluates PRs and XP, starts the rest timer, refreshes the ongoing notification (`BeastNotificationHelper.postOngoingWorkoutNotification`), and refreshes all 15 widgets via `BeastWidgetUpdater.refreshAllSuspend`.
- **Destructive Action Safeguards**: Skipping an exercise or finishing a workout from a widget opens `QuickLogActivity` for explicit user confirmation rather than mutating irreversibly from a single accidental tap.
- **Clinical Safety Gate**: Users with `PREGNANCY`, `POSTPARTUM`, or `MEDICAL_SUPERVISION` safety flags cannot silently auto-start a workout via 1-tap widget click (`requiresInAppConfirmation = true`).

---

## 3. Security, Responsiveness & Privacy
- **Action Allowlist**: `BeastWidgetActionReceiver` rejects any Broadcast intent action outside `BeastWidgetUpdater.ALLOWED_ACTIONS` (`exported="false"` in `AndroidManifest.xml`).
- **Immutable PendingIntents**: All widget and notification `PendingIntent`s strictly use `FLAG_UPDATE_CURRENT or FLAG_IMMUTABLE`.
- **Read-Only Mode**: Users can disable direct widget actions in Settings (`widgetQuickActionsEnabled = false`) to convert widgets into pure display surfaces.
- **Responsive Sizing**: `BaseBeastWidgetProvider.onAppWidgetOptionsChanged(...)` adapts compact widget layouts dynamically when resized.
- **Zero Reproductive Data Leak**: `BeastWidgetSnapshotLoader` never queries `menstrual_cycles` or `wellness_symptom_logs`, guaranteeing zero reproductive data can ever render on any lock-screen or home-screen widget.
