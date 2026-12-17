# Beast Coach Intelligence — Project Beast Mode v2.4.0-beta

## 1. Grounded Architecture (`BeastCoachEngine.kt`)
Beast Coach operates offline-first with deterministic sports-science coaching rules and optional cloud enhancement via Firebase AI Logic (`Firebase.ai`), never relying on hardcoded mock chat strings or ungrounded claims.

## 2. Ascension 4.0 Upgrades
- **Verified Room Automation Context (`CoachContextSnapshot.verifiedAutomationContext`):** Injects deterministic 7-day training volume, protein pacing, sleep alignment, hydration, active quests, and comeback gap data computed by `BeastAutomationEngine.buildVerifiedCoachContext(...)`.
- **Active Beast Guardian Safety Alerts (`CoachContextSnapshot.guardianSafetyAlertsCsv`):** Injects any active body discomfort reports (`severity >= 3` or clinician restriction) directly into every offline and online prompt context.
- **Hard Non-Override Rule:** When `guardianSafetyAlertsCsv` is non-blank, `BeastCoachEngine.askOfflineCoach(...)` prepends a mandatory **BEAST GUARDIAN SAFETY PRIORITY** directive stating explicitly that Beast Coach **NEVER overrides** active Beast Guardian discomfort/injury/clinical safety restrictions, and refuses recommendations to "push through pain."

## 3. Privacy & Safety Boundaries
- Never fabricates missing workout, sleep, or nutrition logs.
- Never provides medical diagnoses, prescription advice, or guaranteed injury prevention claims.
- Respects Eating Disorder Support, Pregnancy Safety, Postpartum Recovery, and Breastfeeding Nutrition modes without calorie-deficit pressure.
- Verified end-to-end by `Phase7RoomV8MigrationAndAutomationTest.beastCoach_neverOverridesActiveBeastGuardianSafetyAlerts`.
