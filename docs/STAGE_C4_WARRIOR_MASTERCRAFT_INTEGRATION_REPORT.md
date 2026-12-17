# Stage C4 — Warrior Mastercraft: Experimental Android Integration Report

**Version:** `v2.4.3-beta` (`versionCode = 20`)  
**Scope:** Single-Character Experimental Android Integration (**`GOD_ASCENSION` Level 3 Warrior, `rankIndex == 2` only**)  
**Status:** **Compiled, Linted & Automated-Verified — Stopped at Physical-Device Acceptance Gate**

---

## 1. Strict Single-Character Gate (29 Other Configurations Untouched)

Stage C4 enables the live Warrior Mastercraft GLB (`WARRIOR_MASTERCRAFT_C4_SPEC`) **exclusively** for `GOD_ASCENSION` at Rank Index `2` (`Level 3 — Warrior`):

- `Character3DAssetManifest.hasApprovedProfessional3DAsset(style, rankIndex)` returns `true` **only** when `style == GOD_ASCENSION && rankIndex == 2`.
- `Character3DAssetManifest.shouldRenderLive3D(..., appearanceStyle, rankIndex)` refuses Live 3D for all **29** non-authorized rank/style combinations (forcing their preserved **2D Studio Portraits** instead).
- Exhaustively tested across all `3 × 10 = 30` configurations in `StageC4WarriorAndPhase58HAuditTest`.

---

## 2. Bundled Assets & Fallback Preservation

| Asset | Path | Size (Bytes) | Role |
|---|---|---:|---|
| Warrior Mastercraft Mobile GLB | `app/src/main/assets/models/characters/warrior_rank3_c3_2b_mobile.glb` | `16,490,184` (`15.73 MiB`) | Experimental single-character (`154,760` tris, `20` meshes, `53` joints, `22` PNG PBR maps, `9` animations) |
| Decoupled Sanctuary GLB | `app/src/main/assets/models/characters/ascension_sanctuary_c3_2b.glb` | `77,160` (`75.35 KiB`) | Dedicated Ascension Sanctuary backdrop + plinth (`5` meshes, `3` materials) |
| Manifest Schema | `app/src/main/assets/models/characters/character_3d_manifest.json` | Schema v2 | Declares `experimentalSingleCharacter` & fallback inventory |
| Legacy 3D Fallbacks (4) | `god_ascension_character.glb`, `goddess_ascension_character.glb`, `neutral_warrior_character.glb`, `warrior_rank3_vertical_slice.glb` | Preserved intact | Preserved as non-destructive fallbacks |
| 2D Portraits (30) | `res/drawable/` (`3 paths × 10 ranks`) | Preserved intact | Default display for 29 non-authorized configs + 2D toggle preference |

Zero modifications were made to source masters under `assets_src/characters/stage_c3_2b_warrior/` or any of the `123` production exercise GLBs.

---

## 3. Implemented Android Chamber Features (`Filament 1.56.0`)

1. **Decoupled Sanctuary Composition:** `FilamentCharacterViewport` loads both `warrior_rank3_c3_2b_mobile.glb` (`activeAsset`) and `ascension_sanctuary_c3_2b.glb` (`sanctuaryAsset`) inside a single Filament `Engine`/`Scene`, applying a shared normalization `(scale = 0.88f, y = -0.82f, z = -0.04f)` so the Warrior's boots rest flush on the Sanctuary plinth with zero floating or sunken geometry. Both assets destroy cleanly in `onDispose`.
2. **1-Tap Persisted Helmet ON/OFF (`ON` by Default):**
   - `WidgetPreferencesStore.isWarriorHelmetEnabled` defaults to `true` and persists toggles via `SharedPreferences` (avoiding any unnecessary Room schema bump).
   - `FilamentCharacterViewport.applyHelmetVisibility` toggles layer visibility (`RenderableManager.setLayerMask(..., 0xFF, 0x01 / 0x00)` + `view.setVisibleLayers(0xFF, 0x01)`) across `WarriorRank3_Helmet_C3_1B_Root` and all 6 modular helmet nodes (`Helmet_ObsidianShell`, `Helmet_BronzeTrim`, `Helmet_DoubleChevron`, `Helmet_LaurelBranches`, `Helmet_CrestHolder`, `Helmet_HorsehairCrest`) **live without reloading the GLB**.
3. **2D / 3D Preference, Lazy Loading & Safe Fallback:**
   - 2D Studio vs Live 3D segmented pill persists via `beastViewModel`.
   - Asset loading streams lazily inside `remember { ... }` on IO/render callback without blocking cold startup (`Application` / `MainActivity` unaffected), falling back to the 2D portrait if OpenGL ES 3.0+ is unavailable or initialization fails.
4. **All 9 Skeletal Animation Clips Fixed by Name:**
   - `Character3DAnimationClip.resolveIndexForAsset(assetClipNames)` resolves clip indices by glTF animation name (`idle_breathing`, `workout_prep`, `victory_celebration`, `pr_celebration`, `hydration_refresh`, `recovery_meditation`, `guardian_shield`, `level_up_ascend`, `comeback_rally`), fixing alphabetical vs declaration-order mismatches and exposing all 9 clips in the pose strip.
5. **Lighting, PCF Shadows, Orbit/Zoom & Adaptive Framing:**
   - Enabled `vw.setShadowingEnabled(true)` and `vw.setShadowType(View.ShadowType.PCF)` with directional key-light `ShadowOptions`, caster/receiver flags, preserved authored PNG PBR maps (`if (isMastercraftC4) return`), aspect-ratio-adaptive FOV (`28°–40°`), `360°` orbit drag, `1.05f–5.20f` pinch zoom, and tuned presets (`Full`, `Face`, `Armour`, `Back`).

---

## 4. Build, Test, Lint & APK Comparison

| Metric | Prior Checkpoint (`v2.4.2-beta` / Phase 7.1B) | Current Build (`v2.4.3-beta` / Stage C4 + Phase 6.3 + 5.8H) |
|---|---:|---:|
| Version Code / Name | `19` / `v2.4.2-beta` | `20` / `v2.4.3-beta` |
| Unit + Robolectric Tests | `304 / 304` across `48` suites | **`309 / 309` passing across `49` suites** (`0` failures, `0` skipped) |
| Android Lint (`lintDebug`) | `0` errors (`191` warnings) | **`0` errors** (`198` warnings) |
| Debug APK Size | `147,505,105` B (`140.67 MiB`) | **`161,191,175` B (`153.72 MiB`)** (`+13,686,070` B / `+13.05 MiB`) |
| Debug APK SHA-256 | `dec49230...6f03e1b` | `80a0e5037a60486a609a9996f70fe97dc548a5d3dbbe6820e06b21119f09d276` |
| Signing Certificate SHA-256 | `85:33:9C:70:BC:B3:...10:F4:72` | Identical (`85339c70bcb3d3a8782c0b2b6911859a2da0635ab32dfe4b569ced2d5e10f472`) |
| Release Build (`assembleRelease`) | Keystore external | `:app:compileReleaseKotlin`, `:app:mergeDexRelease`, `:app:lintVitalRelease` passed; `:app:packageRelease` requires external `my-upload-key.jks` absent in container |

---

## 5. Honest Disclosures & Physical-Device Acceptance Gate

- **No Fabricated Runtime Device Metrics:** This container has no physical Android GPU or ADB emulator; therefore sustained FPS, GPU memory (PSS/native RSS), cold-start timing, thermal stability, and visual surface screenshots are **not** fabricated and remain **pending on physical hardware** via `docs/PHYSICAL_DEVICE_TEST_CHECKLIST_ASCENSION4.md` Section 0.
- **Known Artistic Notes Retained for Future Stage C3.3:** Human posture remains slightly static/mannequin-like in rest pose, chestplate abs/pecs relief can be heightened further, hands can adopt a more expressive resting pose, and boots can receive finer leather/brass sculpting before scaling to the remaining 29 configurations.
- **Stop Gate Honored:** Only `GOD_ASCENSION` Rank 2 (`Level 3 Warrior`) is enabled in Live 3D. Expansion to the remaining 29 character configurations requires physical-device sign-off first.
