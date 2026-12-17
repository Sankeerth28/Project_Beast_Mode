# 3D Character Asset Matrix — Project Beast Mode v2.4.0-beta

## 1. Rigged Character Models (3 Identity Paths)

| Character Path | Asset File | File Size | Triangles | Joints | Equipment Nodes | Clips | Structural Validation | Preview Sheet Review | Device GPU Verification |
|---|---|---:|---:|---:|---:|---:|---|---|---|
| God Ascension (`GOD_ASCENSION`) | `assets/models/characters/god_ascension_character.glb` | 186,764 B (182.4 KiB) | 4,364 | 21 | 11 | 9 | Passed (glTF 2.0 binary + Robolectric) | Reviewed (`character_paths_3angle_sheet.png`) | Pending physical device |
| Goddess Ascension (`GODDESS_ASCENSION`) | `assets/models/characters/goddess_ascension_character.glb` | 194,112 B (189.6 KiB) | 4,580 | 21 | 11 | 9 | Passed (glTF 2.0 binary + Robolectric) | Reviewed (`character_paths_3angle_sheet.png`) | Pending physical device |
| Neutral Warrior (`NEUTRAL_WARRIOR`) | `assets/models/characters/neutral_warrior_character.glb` | 187,752 B (183.4 KiB) | 4,352 | 21 | 11 | 9 | Passed (glTF 2.0 binary + Robolectric) | Reviewed (`character_paths_3angle_sheet.png`) | Pending physical device |

Total bundled 3D character payload: **568,628 bytes (~0.54 MiB)** across all 3 paths combined.

## 2. Animation Clip Inventory (Identical Index Mapping Across All 3 Paths)

| Index | Clip Name | Playback Mode | Trigger / Context |
|---:|---|---|---|
| 0 | `idle_breathing` | Looping | Default chamber presence |
| 1 | `workout_prep` | Looping / Manual | Pre-workout readiness & manual preview |
| 2 | `victory_celebration` | One-shot -> idle | Workout or RPG Quest completion |
| 3 | `rank_evolution` | One-shot -> idle | Rank-up or Boss Campaign completion |
| 4 | `pr_celebration` | One-shot -> idle | New Personal Record logged |
| 5 | `hydration_refresh` | One-shot -> idle | Hydration target / quick water log |
| 6 | `recovery_meditation` | Looping | Rest day, sleep focus, or manual preview |
| 7 | `guardian_shield` | Looping | Active Beast Guardian discomfort/safety state |
| 8 | `comeback_rally` | One-shot -> idle | Comeback after multi-day absence |

## 3. Rank-to-Equipment Progression Matrix (Ranks 0–9)

| Rank Index | Active Modular Equipment Nodes |
|---:|---|
| 0 | `equip_pedestal` |
| 1 | `equip_pedestal`, `equip_belt`, `equip_bracer_l`, `equip_bracer_r` |
| 2 | + `equip_greave_l`, `equip_greave_r` |
| 3 | + `equip_chestplate`, `equip_cape` |
| 4–5 | + `equip_pauldron_l`, `equip_pauldron_r` |
| 6–8 | + `equip_aura_ring` |
| 9 | All 11 nodes (`equip_crown` unlocked at apex rank) |

## 4. Preserved 2D Portrait Library
All **30 pre-existing 2D rank portraits** (10 ranks × 3 appearance styles) remain intact and accessible via the 1-tap `2D Studio` / `3D Live` toggle in the Ascension Chamber, and serve as the automatic fallback in Performance mode, Reduced Motion mode, or on devices lacking OpenGL ES 3.0+ support.
