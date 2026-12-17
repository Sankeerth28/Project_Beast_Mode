# Living 3D Character Architecture — Project Beast Mode (Ascension 4.0)

## 1. Overview
Project Beast Mode v2.4.0-beta introduces interactive, rigged, real-time animated 3D characters inside the **Ascension Chamber** (`CharacterEvolutionScreen`) and full-screen inspection studio (`FullscreenCharacter3DChamberDialog`), while preserving 100% of all 30 existing 2D rank portraits via a 1-tap studio toggle and automatic safety/performance fallback.

## 2. Procedural glTF 2.0 Rigging Pipeline
- **Generator:** `scripts/ascension_character_3d_pipeline/generate_characters.py`
- **Output directory:** `app/src/main/assets/models/characters/`
- **Assets generated:**
  1. `god_ascension_character.glb` — 186,764 bytes · 4,364 triangles · 21 joints · 11 modular equipment nodes · 9 animation clips
  2. `goddess_ascension_character.glb` — 194,112 bytes · 4,580 triangles · 21 joints · 11 modular equipment nodes · 9 animation clips
  3. `neutral_warrior_character.glb` — 187,752 bytes · 4,352 triangles · 21 joints · 11 modular equipment nodes · 9 animation clips
  4. `character_3d_manifest.json` — structured asset metadata verified by Robolectric unit tests
- **Pre-rendered visual review sheets:**
  - `docs/previews/characters/character_paths_3angle_sheet.png` (front, 3/4, side views across all 3 paths)
  - `docs/previews/characters/character_animations_sheet.png` (unarmored initiate, prep, victory, PR, meditation, guardian poses)

## 3. Skeletal Hierarchy & Modular Equipment Nodes
- **21-Joint Humanoid Rig:** `root`, `pelvis`, `spine_lower`, `spine_upper`, `chest`, `neck`, `head`, `shoulder_l/r`, `upper_arm_l/r`, `forearm_l/r`, `hand_l/r`, `thigh_l/r`, `shin_l/r`, `foot_l/r`.
- **11 Bone-Parented Equipment Nodes:**
  - `equip_pedestal` (always visible baseline anchor)
  - `equip_belt`, `equip_bracer_l`, `equip_bracer_r`, `equip_greave_l`, `equip_greave_r`
  - `equip_chestplate`, `equip_pauldron_l`, `equip_pauldron_r`
  - `equip_cape`, `equip_crown`, `equip_aura_ring`
- **Lossless Live Toggling:** `FilamentCharacterViewport.kt` caches each equipment node's original local transform matrix on load and toggles visibility cleanly in real time by restoring or zero-scaling the local node transform without reloading the GLB or reallocating GPU buffers.
- **Live PBR Cosmetic Tinting:** Armor finish, aura color, cape hue, and pedestal material updates are applied via Filament material instance parameters (`baseColorFactor` / `emissiveFactor`) in real time.

## 4. Runtime Rendering Architecture (`FilamentCharacterViewport.kt`)
- **Single-Owner Filament Engine Policy:** Integrates directly with existing `Ascension3DSessionCoordinator`, `RendererLifecycleController`, `Exercise3DAssetCache`, and `Ascension3DCrashGuard` so only one native Filament `Engine` / `Renderer` / `SwapChain` is active at any time across the entire application (exercise 3D viewer and character 3D chamber never race for GPU contexts).
- **Interactive Camera Controls:** 360° touch orbit + pinch zoom + instant angle presets (`Front`, `3/4`, `Side`, `Back`, `Reset`).
- **9 Event-Driven & Manual Clips:**
  1. `idle_breathing` (default subtle alive loop)
  2. `workout_prep`
  3. `victory_celebration` (quest/workout completion one-shot -> smooth return to idle)
  4. `rank_evolution` (rank-up / boss campaign clear)
  5. `pr_celebration` (new Personal Record reaction)
  6. `hydration_refresh` (water log reaction)
  7. `recovery_meditation` (rest day / sleep / recovery mode)
  8. `guardian_shield` (active Beast Guardian / protected recovery state)
  9. `comeback_rally` (returning after multi-day gap)

## 5. Graceful Fallback & Accessibility Guarantees
`Character3DAssetManifest.shouldRenderLive3D(...)` automatically falls back to the preserved 30-artwork 2D Portrait Studio (`CharacterHeroStage`) whenever any of the following is true:
- User selects `2D Portrait Studio` via the 1-tap toggle (`character_equipment_loadout.renderModeKey == "PORTRAIT_2D"`).
- Graphics tier is set to `PERFORMANCE`.
- `reducedMotion` is enabled.
- `FilamentCapabilityChecker.checkSupport(context).isSupported` returns `false` (e.g., low-end GPU lacking OpenGL ES 3.0+, missing native ABI, or JVM Robolectric test runner).
- Native session initialization triggers `Ascension3DCrashGuard` fallback.

## 6. Verification Status
- **Automated (Verified on JVM/Robolectric):** Binary glTF 2.0 header/chunk parsing, 21-joint skin check, 11 equipment node check, 9 animation clip name/index verification, rank evolution matrix (ranks 0..9), live cosmetic override logic, and Performance/Reduced Motion/GPU fallback logic all pass in `Phase7Living3DCharacterAndRpgTest`.
- **Hardware-Pending (Physical Device Required):** Live OpenGL ES 3.0+ GPU shader output, 60fps thermal pacing, touch-orbit responsiveness, and background/foreground resume lifecycle require physical-device sign-off per `docs/PHYSICAL_DEVICE_TEST_CHECKLIST_ASCENSION4.md`.
