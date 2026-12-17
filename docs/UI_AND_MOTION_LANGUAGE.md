# UI & Motion Language — Project Beast Mode v2.4.0-beta

## 1. Motion Philosophy (`BeastMotion.kt`)
Ascension 4.0 defines centralized, restrained motion tokens in `app/src/main/java/com/example/ui/theme/BeastMotion.kt` so transitions feel responsive, tactical, and purposeful without visual fatigue or battery waste:
- **Fast micro-feedback (`120 ms`):** Button state shifts, chip toggles, quest swaps.
- **Standard structural transition (`220 ms`):** Tab changes, card expansions, modal sheet entrances.
- **Celebration / milestone motion (`360 ms`):** Quest completion, rank milestone highlights, 3D reaction clip handoffs.
- **Zero-duration override (`0 ms`):** Applied automatically whenever `reducedMotion == true` or `microMotionEnabled == false`.

## 2. Sensory Restraint Defaults
Persisted in Room table `automation_preferences`:
- `microMotionEnabled = true` (user-toggleable in Automation Control Centre)
- `hapticsEnabled = false` (**Default OFF** — user opt-in only)
- `soundFxEnabled = false` (**Default OFF** — user opt-in only)

## 3. Adaptive Visual Hierarchy & Compact Dashboard Mode
- `HomeDashboardScreen` provides a 1-tap `Compact` / `Expand Hero` toggle persisted in `character_equipment_loadout.compactDashboardMode`, letting users prioritize quick logging and Morning Briefing directives without scrolling past a tall hero card.
- Color tokens strictly consume `LocalBeastColors` / `AscensionTheme.colors` (`gold`, `lime`, `systemBlue`, `textPrimary`, `textMuted`, `cardBg`) — zero hardcoded light-mode breakage.
- Touch targets meet Material 3 accessibility (`>= 48.dp` on primary interactive controls) with unique Compose `testTag` identifiers across every new Ascension 4.0 surface.
