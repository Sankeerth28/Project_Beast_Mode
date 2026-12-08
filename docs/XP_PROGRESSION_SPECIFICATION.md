# XP & RANK PROGRESSION SPECIFICATION — PROJECT BEAST MODE (ASCENSION 3.0)

**Version**: `v2.1.6-beta` (`versionCode = 9`)  
**Status**: **Authoritative Single Source of Truth (Verified Across Code, Room, Ceremonies, and Widgets)**

---

## 1. Authoritative 10-Rank Threshold Schedule

All character progression paths (**God Ascension**, **Goddess Ascension**, and **Neutral Warrior**) use the **exact same 10-rank XP curve** defined in `AscensionEngine.defaultRankSpecs` (`app/src/main/java/com/example/core/AscensionEngine.kt`):

| Rank Index (0-based) | Display Level (1-based) | Authoritative XP Threshold | XP Span to Next Rank | God Ascension Rank Name | Goddess Ascension Rank Name | Neutral Warrior Rank Name |
|---:|---:|---:|---:|---|---|---|
| `0` | `1` | **`0`** | `500` | Initiate | Initiate | Initiate |
| `1` | `2` | **`500`** | `1,000` | Recruit | Recruit | Recruit |
| `2` | `3` | **`1,500`** | `1,000` | Warrior | Warrior | Warrior |
| `3` | `4` | **`2,500`** | `2,500` | Spartan | Valkyrie | Vanguard |
| `4` | `5` | **`5,000`** | `5,000` | Titan | Titaness | Titan |
| `5` | `6` | **`10,000`** | `10,000` | Olympian | Olympian | Olympian |
| `6` | `7` | **`20,000`** | `15,000` | Ascendant | Ascendant | Ascendant |
| `7` | `8` | **`35,000`** | `15,000` | Demigod | Demigoddess | Paragon |
| `8` | `9` | **`50,000`** | `50,000` | Greek God | Greek Goddess | Sovereign |
| `9` | `10` | **`100,000`** | Max Rank | Living Legacy | Eternal Legacy | Eternal Legacy |

---

## 2. Progression Rules & Boundary Guarantees

1. **Inclusive Lower Bound**: A user with total XP `x` holds the highest rank `r` whose `threshold <= x`.
   - At `t - 1` XP (e.g., `499`, `1499`, `49999`, `99999`), the user remains at rank `r - 1` with `1 XP` remaining to rank `r`.
   - At `t` XP (e.g., `500`, `1500`, `50000`, `100000`), the user immediately unlocks rank `r` and triggers `RankUpEventCoordinator` transition detection.
   - At `t + 1` XP (e.g., `501`, `1501`, `50001`, `100001`), the user holds rank `r` cleanly with `1 XP` progress toward `r + 1` (or `100%` / Max Rank at `100,000+`).
2. **Equal Progression Across All Styles**: Switching between `GOD_ASCENSION`, `GODDESS_ASCENSION`, and `NEUTRAL_WARRIOR` never changes XP totals, rank index, or thresholds—only rank names, unlocked titles, phase names, and character portraits localize.
3. **Custom Threshold Sanitization (`AscensionEngine.rankProgress`)**: `AppSettingsEntity.rankThresholdsCsv` defaults to `"0,500,1500,2500,5000,10000,20000,35000,50000,100000"`. If a user supplies custom thresholds in Settings, `parseRankThresholds` enforces strictly ascending 10-element thresholds starting at `0` and falls back to `defaultRankSpecs` if malformed.

---

## 3. Codebase Reconciliation Audit (Resolving Phase 5.9 Documentation Contradiction)

During the Phase 5.9.1 audit, every XP and rank consumer in `app/src/main/java/` was inspected:

| Consumer | File | Verified Behavior |
|---|---|---|
| Core Progression Engine | `core/AscensionEngine.kt` (`defaultRankSpecs`, `rankProgress`) | Authoritative **`0, 500, 1500, 2500, 5000, 10000, 20000, 35000, 50000, 100000`** |
| Room Settings Default | `data/db/BeastEntities.kt` (`AppSettingsEntity.rankThresholdsCsv`) | Matches **`"0,500,1500,2500,5000,10000,20000,35000,50000,100000"`** |
| Character Asset Manifest | `ui/character/CharacterEvolutionAssetManifest.kt` | Uses `AscensionEngine.defaultRankSpecs` for all 30 portraits (Ranks 0..9 × 3 styles) |
| Rank-Up Ceremony Coordinator | `ui/character/RankUpEventCoordinator.kt` | Consumes `AscensionEngine.rankProgress` (`0..100000`) |
| Character Evolution & Command Centre | `ui/screens/CharacterEvolutionScreen.kt`, `CharacterCommandCentreComponents.kt` | Consumes `AscensionEngine.rankProgress` (`0..100000`) |
| Home Dashboard Hero | `ui/screens/HomeHeroAndMissionSection.kt` | Consumes `AscensionEngine.rankProgress` (`0..100000`) |
| Native Android Widgets (12 widgets) | `widgets/BeastWidgetSnapshot.kt` (`BeastWidgetSnapshotLoader`) | Reads `settings.rankThresholdsCsv` via `AscensionEngine.rankProgress` (`0..100000`) |
| Legacy Unused Helper | `core/BeastCalculations.kt` (`computeLevel`) | **0 production usages** across `app/src/main/java/`; retained only for historical unit test compatibility (`BeastCalculationsUnitTest`) and does not drive app ranks |

### Root Cause of Previous Contradiction
- The earlier Phase 5.9 acceptance audit summary mistakenly printed an unshipped sequence (`0, 500, 1300, 2500, 4500, 7500, 12000, 18000, 30000, 50000`). That sequence **never existed** in `AscensionEngine.defaultRankSpecs`, Room defaults, ceremonies, or widgets.
- **Persona 03 (`52,000 XP`)**: Under the authoritative schedule (`Rank 8 >= 50,000`, `Rank 9 >= 100,000`), `52,000 XP` is **Rank 8 (`Sovereign` / Level 9)**, with `48,000 XP` remaining to Rank 9 (`Eternal Legacy`).
- **Automated Verification**: `Phase591ResidualCorrectionsAndJourneysTest` tests every single threshold boundary (`t - 1`, `t`, `t + 1`) across all 10 ranks (`0 .. 100,000`) and all 3 character styles (`God`, `Goddess`, `Neutral`), plus Room-backed `BeastWidgetSnapshotLoader` parity (`1,500 XP` -> Rank 2 `Warrior`, `1000 XP to Vanguard`).
