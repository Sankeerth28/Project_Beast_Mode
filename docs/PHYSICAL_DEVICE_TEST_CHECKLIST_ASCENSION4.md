# Physical Device Acceptance Test Checklist — Project Beast Mode v2.4.3-beta (Ascension 4.0 / Stage C4)

> **Honesty & Verification Boundary:** Automated JVM/Robolectric unit tests, standalone GLB binary + texture + rig validation, and Android Lint (`0` errors) verify Compose safe-bounds inset layout math, duration/cardio/distance workout logging, InBody OCR parsing, Stage C4 single-character rank-2 gating, live helmet node/layer mask logic, glTF binary + embedded PNG PBR texture structure, 53-bone rig + 9-clip resolution, decoupled Sanctuary pedestal integration, Section 12 2D portrait gating, Room v8 migrations, GS1 barcode validation, and Beast Guardian safety rules. The hardware rendering, camera optics, frame-pacing, GPU memory, and thermal items below **CANNOT** be verified in a headless cloud container and **MUST** be executed on physical Android hardware before authorizing the remaining 29 character configurations or a public release.

## 0. Stage C4 Warrior Mastercraft Physical-Device Acceptance Gate (`GOD_ASCENSION` Level 3 Warrior Only)
- [ ] **`BUG-71-01` / `BUG-71-02` (Camera & Capture Insets):** Open **Scan Label (OCR)** and **Meal Photo** under **Gesture Navigation** and **3-Button Navigation** -> confirm controls stay cleanly inside safe insets across portrait, landscape, and `1.5x–2.0x` font scaling.
- [ ] **Stage C4 Warrior Mastercraft Visual & Filament 1.56.0 GPU Inspection (`warrior_rank3_c3_2b_mobile.glb` + `ascension_sanctuary_c3_2b.glb`):** Open **Character Evolution** on `GOD_ASCENSION` Level 3 Warrior (`rankIndex == 2`) -> verify:
  - Boots sit cleanly flush on the decoupled Sanctuary plinth (`no floating feet`, zero dark-floor bleed),
  - PCF key-light shadow casts naturally onto the Sanctuary pedestal without harsh shadow acne,
  - All 22 embedded PNG PBR textures render crisp obsidian plate, antique bronze trim, double-chevron forehead insignia, sculpted face, horsehair crest, shield, and pteruges without missing-texture fallback,
  - No visible armour clipping or unnatural bone stretching across all **9** animation clips (`idle_breathing`, `workout_prep`, `victory_celebration`, `pr_celebration`, `hydration_refresh`, `recovery_meditation`, `guardian_shield`, `level_up_ascend`, `comeback_rally`).
- [ ] **1-Tap Helmet ON/OFF Live Toggle & Persistence:** Tap the **Helmet ON/OFF** pill button in both Chamber and Fullscreen dialogs -> verify **Helmet is ON by default**, all 6 `Helmet_*` meshes hide/show cleanly in < 1 frame with **zero GLB reload or blink**, exposed Warrior face reads naturally with helmet OFF, and the chosen state persists across app restart.
- [ ] **Camera Orbit, Zoom, Presets & Adaptive Screen Framing:** Drag 360° orbit, pinch zoom, test **`Full`**, **`Face`**, **`Armour`**, and **`Back`** presets, and inspect on compact (`~360dp`), standard, and tablet widths -> confirm smooth zoom bounds and zero clipped controls.
- [ ] **Single-Character Gate & 2D/3D Fallbacks:** Switch to Rank 0/1/3 (`GOD_ASCENSION`), `Goddess Ascension`, or `Neutral Warrior` -> confirm all **29 non-authorized configurations** stay strictly on their preserved **2D Studio Portraits** (never exposing Stage C4 or unapproved legacy mannequins), and toggle **2D Portrait / Live 3D** preference on Rank 2 (`GOD_ASCENSION`).
- [ ] **Cold-Start, Lazy Load, Lifecycle & GPU Telemetry:** Record actual cold-start time, Chamber lazy-load duration, sustained GPU FPS, peak native RSS/GPU memory, and 5-minute thermal behavior on real OpenGL ES 3.0+ hardware; confirm clean Filament `Engine`/`AssetLoader`/`UiHelper` disposal across rapid navigation & background/foreground transitions.
- [ ] **Physical-Device Acceptance Decision:** Sign off Stage C4 Warrior Mastercraft (or log anatomical/artistic notes on chestplate, hands, and boots for a future Blender C3.3 polish pass) before authorizing any expansion beyond Level 3 Warrior.

## 1. Phase 6.2 — Fuel Scanner (CameraX & ML Kit)
- [ ] Launch **Scan Barcode** from Nutrition screen -> confirm live fullscreen rear camera preview opens (never opens system gallery).
- [ ] Scan real Indian packaged food barcodes (EAN-13 / EAN-8 / UPC-A) in normal & low light; toggle torch/flashlight and tap-to-focus.
- [ ] Verify local Room -> Offline Indian Catalog -> Optional Open Food Facts API v2 lookup, and confirm unknown barcodes show honest "Not Found" manual entry without fabricated macros.
- [ ] Launch **Scan Label (OCR)** -> photograph real Indian FSSAI nutrition label -> inspect Capture Review -> confirm extracted kcal/protein/carbs/fat/serving size are editable before saving.
- [ ] Launch **Meal Photo** -> take photo with CameraX -> verify EXIF upright rotation and bounded memory usage (no OOM on 12MP–50MP sensors).
- [ ] Deny `CAMERA` permission once and permanently -> confirm polite fallback with manual barcode entry & explicit opt-in Gallery picker.
- [ ] Switch active calendar date to yesterday, log via Barcode and OCR -> verify entry saves to yesterday's `activeDate` (not today).

## 2. Phase 7A — Living 3D Character Chamber (Filament 1.56.0)
- [ ] Open **Character Evolution** (`CHARACTER`) on an OpenGL ES 3.0+ device -> confirm rigged 3D character renders cleanly at smooth frame pacing (`idle_breathing`).
- [ ] Orbit 360° with touch drag, pinch to zoom, test camera presets (`Front`, `3/4`, `Side`, `Back`, `Reset`), and open **Fullscreen 3D Chamber**.
- [ ] Switch identity path between `God Ascension`, `Goddess Ascension`, and `Neutral Warrior` -> verify clean GLB swap without crash or GPU leak.
- [ ] Equip different unlocked armor finishes, auras, capes, crowns, and pedestals in **Live 3D Cosmetic Wardrobe** -> verify instant live updates on the 3D model.
- [ ] Trigger animation clips (`workout_prep`, `victory_celebration`, `pr_celebration`, `hydration_refresh`, `recovery_meditation`, `guardian_shield`, `comeback_rally`) -> verify one-shot clips return cleanly to idle.
- [ ] Navigate rapidly between **3D Exercise Viewer** and **3D Character Chamber**, and background/foreground the app 5 times -> confirm single-owner Filament lifecycle destroys/recreates cleanly with zero black screens or native crashes.
- [ ] Toggle **2D Studio**, **Performance Mode**, and **Reduced Motion** -> confirm immediate graceful switch to the preserved 30 2D portraits.

## 3. Phase 7B–7E — RPG Progression, Automation & Widgets
- [ ] Upgrade-install `v2.4.0-beta` (`versionCode 17`) directly over an existing `v2.3.x` install -> confirm Room `MIGRATION_7_8` preserves all workouts, meals, measurements, XP, achievements, and Women's Health records without data loss.
- [ ] Complete an RPG Quest -> tap **Undo** -> verify both the quest reward event and XP delta revert cleanly.
- [ ] Pause and resume an optional Boss Campaign -> confirm zero streak/attribute penalty.
- [ ] Test **Automation Control Centre** toggles (`Morning Briefing`, `Compact Mode`, `Haptics`, `SFX`) across app restarts.
- [ ] Verify WorkManager scheduled reminders under Android Doze / OEM battery savers (Samsung, Xiaomi, OnePlus, Pixel) and confirm honest disclosure matches actual OEM behavior.
- [ ] Place and refresh home-screen widgets -> verify read-only RPG Quest line displays cleanly and zero sensitive injury or Women's Health data ever appears.
