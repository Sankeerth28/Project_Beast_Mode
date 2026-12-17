# Ascension RPG Progression System — Project Beast Mode v2.4.0-beta

## 1. Design Philosophy
Ascension 4.0 integrates RPG progression deeply across workouts, nutrition, recovery, hydration, and character customization while enforcing strict health-first ethics:
- **Zero Pay-to-Win & Zero Loot Boxes:** All 24 cosmetics, 18 skill tree nodes, and 6 Boss Campaigns are earned strictly through verified real-life training, fuel, recovery, and consistency logs.
- **Core Fitness Features Never Locked:** Skill tree nodes unlock cosmetic finishes, auras, capes, pedestals, and RPG titles — never workouts, exercises, nutrition logging, safety guardrails, or recovery plans.
- **Rest-Protected Attributes:** Medical rest, active Beast Guardian injury alerts, Pregnancy Safety Mode, Postpartum Recovery Mode, and ED-Support Mode apply a protective floor (`>= 55`) with zero punitive decay or streak guilt.

## 2. Virtual RPG Attributes (7 Non-Clinical Gameplay Metrics)
Computed deterministically from Room history in `AscensionRpgEngine.computeVirtualAttributes(...)`:
1. **Strength** — 14-day completed lifting sessions + Personal Records
2. **Endurance** — 14-day cardio sessions + rolling step average
3. **Discipline** — 14-day completed habits + active check-in days
4. **Consistency** — 14-day active days ratio
5. **Mobility** — 14-day Prime / Reset / Recover lifecycle completions
6. **Recovery** — 14-day sleep alignment + recovery check-ins
7. **Fuel Adherence** — Balanced nourishment & hydration days (softened to guilt-free supportive check-ins when ED-Support Mode is active)

Users can toggle visibility of Virtual Attributes at any time (`character_equipment_loadout.hideVirtualAttributes`). Every attribute explicitly carries `isNonClinicalGameplayMetric = true`.

## 3. Ascension Skill Tree (6 Branches · 18 Nodes)
Stored in Room table `skill_tree_nodes` and synchronized deterministically by `BeastRepository.syncSkillTreeProgress(...)`:
- **Strength (`STRENGTH`):** 3 nodes (`str_1`, `str_2`, `str_3`)
- **Endurance (`ENDURANCE`):** 3 nodes (`end_1`, `end_2`, `end_3`)
- **Fuel (`FUEL`):** 3 nodes (`fuel_1`, `fuel_2`, `fuel_3`)
- **Mobility (`MOBILITY`):** 3 nodes (`mob_1`, `mob_2`, `mob_3`)
- **Recovery (`RECOVERY`):** 3 nodes (`rec_1`, `rec_2`, `rec_3`)
- **Discipline (`DISCIPLINE`):** 3 nodes (`disc_1`, `disc_2`, `disc_3`)

## 4. Progression-Earned 3D Cosmetics (24 Items)
Stored in `unlocked_cosmetics` and equipped live in `character_equipment_loadout`:
- **Armor Finishes (6):** Obsidian Gold, Titan Steel, Crimson Spartan, Solar Bronze, Lunar Silver, Emerald Vanguard
- **Auras (5):** Subtle Ember, Electric Lime, Solar Gold, Astral Violet, Guardian Blue
- **Capes / Cloaks (4):** Classic Drape, Crimson Spartan, Emerald Vanguard, Celestial Mantle
- **Headgear / Crowns (3):** Spartan Laurel, Olympian Diadem, Apex Halo
- **Pedestals (3):** Basalt Stone, Obsidian Runic, Sanctum Gold
- **Titles (3):** Iron Initiate, Relentless Vanguard, Ascension Legend

## 5. Dynamic Quests & Optional Boss Campaigns
- **Daily / Weekly Quests (`rpg_quests`):** Adapts automatically to active safety/injury flags and comeback gaps. Any active quest can be swapped via `replaceRpgQuest(...)` with **zero penalty**.
- **6 Optional Pausable Boss Campaigns (`rpg_campaigns`):** Multi-milestone challenges across Strength, Discipline, Consistency, Fuel, Mobility, and Recovery. Every campaign can be paused or resumed anytime with zero punishment.
- **Idempotent Reward Coordinator & Undo (`rpg_reward_events`):** Every quest, skill node, or campaign reward writes a deterministic `eventId` key (`AscensionRpgEngine.buildIdempotentRewardEventId`) inside a single Room transaction so duplicate taps never double-award XP and `undoRpgRewardEvent(eventId)` cleanly reverses both the event and its XP ledger row.
