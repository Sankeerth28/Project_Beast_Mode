# Ascension 4.0 Release Report — Project Beast Mode v2.4.0-beta

## 1. Release Identity & Verified Artifacts
- **Application Name:** Project Beast Mode
- **Version Name:** `2.4.0-beta`
- **Version Code:** `17`
- **Application ID:** `com.aistudio.beastmode.gkpxqv` (unchanged)
- **Namespace:** `com.example` (unchanged)
- **Min SDK / Target SDK / Compile SDK:** `24` / `35` / `36` (unchanged)
- **Debug APK Output:** `app/build/outputs/apk/debug/app-debug.apk`
  - **Measured Size:** `147,500,928` bytes (**140.67 MiB**)
  - **APK SHA-256:** `2b6edbe034d741d945ca98b45b400b514ebcf37ae7237786f45523de5e794f1c`
  - **Debug Signing Certificate SHA-256:** `85:33:9C:70:BC:B3:D3:A8:78:2C:0B:2B:69:11:85:9A:2D:A0:63:5A:B3:2D:FE:4B:56:9C:ED:2D:5E:10:F4:72` (**100% identical** to prior releases — seamless in-place upgrade preserved)
- **License & Authorship:** MIT License (`/LICENSE`) — Author: `Sankerth (@Sankeerth28)`

## 2. Verified Automated Quality Metrics
- **Automated JVM & Robolectric Test Suite:** **292 / 292 passing** across **47 test suites** (`0 failures`, `0 errors`, `0 skipped`)
- **Android Lint (`:app:lintDebug`):** **0 errors**, **191 warnings** (down from 264 warnings in v2.3.0-beta)
- **Room Database Schema:** Version **8** (`66` tables) with explicit non-destructive `MIGRATION_7_8` tested alongside full `v4 -> v5 -> v6 -> v7 -> v8` migration chains
- **Backup & Restore Schema:** Version **8** (backward-compatible with v1–v7 JSON backups; sensitive Women's Health data excluded by default)
- **Navigation Destinations:** **32 routes** (added `BeastRoute.AUTOMATION_CENTRE`; all 26 secondary routes covered in `AscensionModuleCatalog` with zero duplicates)
- **Bundled 3D & Visual Assets:**
  - **123** animated 3D exercise GLB models + **123** model-derived thumbnails (100% preserved)
  - **3** rigged & animated 3D character GLB models (`god_ascension_character.glb`, `goddess_ascension_character.glb`, `neutral_warrior_character.glb`, 21 joints, 11 modular equipment nodes, 9 animation clips each)
  - **30** 2D character evolution portraits (100% preserved with 1-tap toggle & automatic fallback)
  - **15** native Android home-screen widgets (read-only RPG quest summary added; zero Filament/3D in widgets; zero private health/injury data leaked)

## 3. User-Reported Defects Resolved (Phase 6.2 & Phase 7)
1. **Unreliable Barcode Scanning (Fixed in Phase 6.2):** GS1 EAN-13/EAN-8/UPC-A/UPC-E check-digit validation + live ML Kit CameraX analyzer + Local Room -> Offline Indian Catalog -> Optional Open Food Facts API v2 -> Honest Unknown fallback.
2. **Nutrition Logging Date & Accuracy Defects (Fixed in Phase 6.2):** Exact `activeDate` propagation across quick logging, barcode logging, and FSSAI OCR nutrition label scanning; editable pre-save confirmation; upgraded plural/synonym allergy filtering in Smart Nutrition Prep.
3. **Meal Photo Opening Gallery Instead of Camera (Fixed in Phase 6.2):** Built real fullscreen CameraX 1.5.0 live camera surface with torch, tap-to-focus, Capture Review, and EXIF-safe bounded decoding; Gallery is now only an explicit secondary fallback.
4. **Static 2D Character Profile (Fixed in Phase 7A):** Implemented interactive Filament 1.56.0 3D Character Chamber (`AscensionCharacterChamberStage` + `FullscreenCharacter3DChamberDialog`) with 360° orbit/zoom, live modular equipment evolution, live PBR cosmetic customization, 9 animations, and 1-tap fallback to all 30 2D portraits.
5. **Ordinary Fitness Tracking Screens & Fragmented RPG Feel (Fixed in Phase 7B–7C):** Delivered 7 rest-protected non-clinical Virtual RPG Attributes, 6-branch / 18-node Skill Tree (cosmetic-only unlocks), 24 progression-earned 3D cosmetics, swappable Dynamic Quests, 6 pausable Boss Campaigns, idempotent Reward Coordinator + Undo, and upgraded `HomeDashboardScreen` into the Ascension Command Centre.
6. **Repetitive Manual Operations (Fixed in Phase 7D):** Built `BeastAutomationEngine` (Offline Morning Briefing, Smart Training Prep, Allergy-Safe Smart Nutrition Prep, Automatic 7d/30d Summaries, Verified Coach Context) and `AutomationControlCentreScreen` with independent toggles and Beast Guardian non-override enforcement.

## 4. Honest Hardware & Field-Test Disclaimer
All automated build, lint, schema migration, backup round-trip, glTF structural, allergy-filter, RPG reward idempotency, and safety-guardrail checks passed in the headless build environment. **Physical Android device testing** for CameraX optical autofocus/barcode/OCR capture, OpenGL ES 3.0+ Filament 3D GPU rendering & thermals, launcher widget layout, and OEM WorkManager/Doze behavior remains **pending** and must be completed using `docs/PHYSICAL_DEVICE_TEST_CHECKLIST_ASCENSION4.md`.
