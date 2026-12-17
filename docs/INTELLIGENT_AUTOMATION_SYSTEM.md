# Intelligent Automation System — Project Beast Mode v2.4.0-beta

## 1. Core Principle
Every automation in `BeastAutomationEngine.kt` is **offline-first, deterministic, user-controllable, allergy/safety-aware, and strictly honest**:
- **Zero Fabricated Logs:** The engine never invents completed workouts, sleep hours, meals, or hydration logs. If data is missing, it explicitly states that no log exists yet.
- **Independent User Controls:** Persisted in Room table `automation_preferences` and managed via `AutomationControlCentreScreen` (`BeastRoute.AUTOMATION_CENTRE`).

## 2. Automation Capabilities

### A. Offline Morning Briefing (`buildMorningBriefing`)
- Combines verified Room logs (sleep, recent workouts, food, hydration, active Beast Guardian discomfort reports, Women's Health safety flags, active RPG quest) into a concise daily readiness, training, and fuel directive.
- Automatically detects multi-day absence (`>= 4` days since last verified workout/meal/water log) and activates supportive **Comeback Mode** with a light 15-minute Prime + short session recommendation.

### B. Smart Training Prep (`buildSmartTrainingPrep`)
- Inspects the last completed workout and working sets' `rir` (Reps in Reserve) to suggest whether the athlete is ready for micro-progression (`+1 rep` or `+2.5 kg`) or should match prior load with crisp full-ROM technique.
- **Safety Priority:** Immediately suspends progression advice when an active Beast Guardian discomfort alert (`severity >= 3` or clinician restriction) or Pregnancy Safety Mode is active.

### C. Smart Nutrition Prep (`buildSmartNutritionPrep`)
- Computes remaining protein and calories for the active day (automatically hiding calorie countdowns in ED-Support Mode).
- Generates **Quick Repeat** suggestions from the user's real Room food history while filtering out declared allergies with plural-stem normalization and common allergen synonym expansion (`dairy` -> milk/paneer/curd/dahi/butter/cheese/whey/ghee/yogurt/lassi; `peanuts` -> peanut/groundnut; `nuts`, `eggs`, `gluten`/`wheat`, `soy`).

### D. Automatic 7-Day & 30-Day Summaries (`buildAutomaticPeriodSummary`)
- Computes verified totals and averages across completed sessions, PRs, calories, protein, hydration, sleep, Prime/Reset/Recover completions, and earned XP purely from local Room tables.

### E. Verified Coach Context (`buildVerifiedCoachContext`)
- Generates a compact structured summary string injected into `CoachContextSnapshot.verifiedAutomationContext` so both offline deterministic Coach and optional Firebase AI Logic Coach remain grounded in real Room history.

## 3. Honest Android OS & WorkManager Disclosure
`AutomationControlCentreScreen` explicitly informs users that scheduled background notifications use Android **WorkManager** without invasive exact-alarm permissions. Exact delivery timing may be deferred by Android Doze mode, App Standby Buckets, or manufacturer-specific battery optimizers (Xiaomi MIUI/HyperOS, OnePlus OxygenOS, Samsung One UI, Vivo/Oppo).

## 4. Verification
- Verified across **15 diverse synthetic personas** (including Peanut & Dairy Allergy Athlete, Lower Back Injury, Pregnancy Safety, Postpartum Recovery, Breastfeeding Nutrition, ED-Support Safe, Comeback After Break, Budget Student, Senior Mobility, Vegan Endurance, Home Bodyweight, Busy Shift Worker, Hypertrophy Lifter, Neutral Warrior, Beginner Fat Loss) in `Phase7RoomV8MigrationAndAutomationTest`.
