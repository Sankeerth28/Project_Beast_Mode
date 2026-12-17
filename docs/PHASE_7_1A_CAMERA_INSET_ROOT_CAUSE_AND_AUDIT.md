# Phase 7.1A — Camera Overlay & App-Wide Edge-to-Edge Inset Root-Cause Audit

**Target Defects:** `BUG-71-01` (Nutrition Label Scanner bottom controls clipped by screen edge & Android navigation bar) and `BUG-71-02` (Meal Photo Capture screen bottom controls clipped & overlapping gesture/3-button navigation)  
**Target Build:** `v2.4.1-beta` (`versionCode = 18`, `targetSdk = 36`, `compileSdk = 36`, `minSdk = 24`)  
**Date:** 2026-12-15

---

## 1. Exact Root-Cause Analysis (Android 14–16 Edge-to-Edge Dialogs)

Inspection of `FuelScannerCameraOverlay.kt` and app-wide modal/dialog composables in `v2.4.0-beta` revealed **four compounding root causes**:

1. **Fullscreen `Dialog` with `decorFitsSystemWindows = true` (default) on `targetSdk = 36`:**
   - `FuelScannerCameraOverlay` (and 4 other fullscreen dialogs) used `Dialog(properties = DialogProperties(usePlatformDefaultWidth = false))` without setting `decorFitsSystemWindows = false` and without configuring `WindowCompat.setDecorFitsSystemWindows(window, false)`, `MATCH_PARENT` layout, transparent system bars, and `LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES`.
   - On Android 14–16 physical devices where edge-to-edge is enforced, a `Dialog` window with default `decorFitsSystemWindows = true` mis-dispatches `WindowInsets` to Compose children—causing bottom controls (`Gallery`, circular Shutter button, `Cancel`) to shift downward behind the 3-button or gesture navigation bar and clip at the bottom screen edge.
2. **Unconstrained `Box` Stacking + Hardcoded `260.dp` Reticle & Hardcoded `140.dp` Review Offset:**
   - The previous camera overlay stacked the top bar, a fixed `260.dp` reticle, and the bottom shutter panel inside a flat `Box`, while `CaptureReview` used hardcoded `padding(bottom = 140.dp)`. On compact displays, landscape orientations, or `1.5x–2.0x` accessibility font scales, the center reticle/image competed with or pushed past the bottom panel.
3. **Unscrollable Fallback State Card:**
   - `CameraFallbackStateCard` lacked `.verticalScroll(rememberScrollState())` and `WindowInsets.safeDrawing` padding, risking clipped buttons at large font scales or in landscape.
4. **Double-Applied `ModalBottomSheet` Bottom Insets:**
   - `AscensionOverlays.kt` and `AscensionDesignComponents.kt` applied `.navigationBarsPadding()` inside Material 3 `ModalBottomSheet` content while leaving `contentWindowInsets` at its default (which already adds navigation bar insets), creating double bottom padding or clipped sheet height on smaller screens.

---

## 2. Implemented Architectural Fix

### 2.1 Shared Inset Infrastructure (`EdgeToEdgeDialogSupport.kt`)
Created `app/src/main/java/com/example/ui/components/EdgeToEdgeDialogSupport.kt`:
- **`EdgeToEdgeFullscreenDialog(...)`**: Enforces `DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)` and configures the host `DialogWindowProvider.window` with `MATCH_PARENT`, `WindowCompat.setDecorFitsSystemWindows(window, false)`, transparent status/navigation bars, `LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES`, and explicit status/navigation icon appearance.
- **Reusable Safe Modifiers**: `safeTopBarInsets(safeInsets)`, `safeBottomBarInsets(safeInsets)`, and `safeFullscreenInsets(safeInsets)` built exclusively on `WindowInsets.safeDrawing` (which unifies `statusBars`, `navigationBars`, `displayCutout`, and `ime`).

### 2.2 Responsive 3-Zone Camera Chrome (`FuelScannerCameraOverlay.kt`)
Refactored `FuelScannerCameraOverlay` into:
- **`FuelCameraChromeLayout(...)`** (extracted & testable):
  - **Background Layer**: Edge-to-edge CameraX `PreviewView` (`fillMaxSize()`).
  - **Foreground Layer (`Column(fillMaxSize())`)**:
    1. **Zone 1 — Safe Top Control Bar**: Scrim extends edge-to-edge behind status bar/cutout; Close (`48dp`) & Torch (`48dp`) buttons + title/subtitle sit strictly inside `safeTopBarInsets(safeInsets)`.
    2. **Zone 2 — Flexible Center Stage (`weight(1f)` + `BoxWithConstraints`)**: Targeting reticle dynamically scales to available height (`coerceIn(84.dp, 156.dp)` for Barcode; `coerceIn(104.dp, 260.dp)` for Nutrition Label), guaranteeing it **never** overlaps or displaces the bottom panel.
    3. **Zone 3 — Fixed Safe Bottom Action Panel**: Dark translucent scrim extends cleanly behind the Android navigation bar, while every interactive button (`Gallery`, `68dp` Shutter, `Cancel`, `Enter Barcode`) sits strictly above `safeBottomBarInsets(safeInsets)` with `>= 48dp` touch height.
- **`FuelCaptureReviewLayout(...)`**: 3-zone `Column` (Safe Top Bar -> Flexible `weight(1f)` `Image` -> Safe Bottom Action Panel for `Retake` & `Read Label` / `Use Photo`), zero hardcoded bottom offsets.
- **`CameraFallbackStateCard(...)`**: Uses `safeFullscreenInsets()` + `verticalScroll(rememberScrollState())` + `heightIn(min = 48.dp)` buttons.

---

## 3. App-Wide Fullscreen Dialog, Bottom Sheet & Screen Inset Audit

| File / Component | Previous Risk | Phase 7.1A Resolution | Status |
|---|---|---|---|
| `FuelScannerCameraOverlay.kt` (Nutrition Label, Meal Photo, Barcode, Capture Review, Fallback) | `decorFitsSystemWindows = true`, flat `Box`, hardcoded `260dp`/`140dp` | `EdgeToEdgeFullscreenDialog` + 3-zone responsive `Column` + `WindowInsets.safeDrawing` + scrollable fallback | **Fixed & Tested** |
| `FullscreenCharacter3DChamberDialog` (`AscensionCharacterChamberStage.kt`) | `decorFitsSystemWindows = true`, `statusBarsPadding()`/`navigationBarsPadding()` only | `EdgeToEdgeFullscreenDialog` + `WindowInsets.safeDrawing` + `48dp` controls | **Fixed** |
| `FullscreenExercise3DDialog.kt` | `decorFitsSystemWindows = true`, missed display cutout | `EdgeToEdgeFullscreenDialog` + `WindowInsets.safeDrawing` | **Fixed** |
| `CharacterInspectionDialog` (`CharacterCommandCentreComponents.kt`) | `decorFitsSystemWindows = true`, missed cutout | `EdgeToEdgeFullscreenDialog` + `WindowInsets.safeDrawing` | **Fixed** |
| `AscensionRankUpCeremony.kt` | `decorFitsSystemWindows = true`, missed cutout | `EdgeToEdgeFullscreenDialog` + `WindowInsets.safeDrawing` | **Fixed** |
| `GuardianSafetyDialogAndRecovery.kt` | `decorFitsSystemWindows = true`, missed cutout | `EdgeToEdgeFullscreenDialog` + `WindowInsets.safeDrawing` | **Fixed** |
| `MainActivity.kt` (Biometric lock & startup loading) | Missing `safeDrawing` inset padding on full-screen surfaces | Added `windowInsetsPadding(WindowInsets.safeDrawing)` | **Fixed** |
| `QuickLogScreen.kt` (Lock overlay & quick-entry scroll) | Missing `safeDrawing` & `imePadding()` on quick-entry scroll; `MODE_SCAN_LABEL` label routing | Added `safeDrawing` + `imePadding()` + direct `MODE_SCAN_LABEL` camera launch | **Fixed** |
| `OnboardingScreen.kt` | Top/bottom bars risked cutout overlap on tall punch-hole devices | Applied `WindowInsets.safeDrawing` | **Fixed** |
| `AscensionOverlays.kt` (3 `ModalBottomSheet`s) & `AscensionDesignComponents.kt` (`AscensionBottomSheetContainer`) | Double-applied bottom navigation insets | Set `contentWindowInsets = { WindowInsets(0) }` with explicit `navigationBarsPadding().imePadding()` inside sheet body | **Fixed** |
| `TrophyRoomScreen.kt` & `TrainExerciseDetailSheet.kt` | Audited for double insets | Confirmed no inner `.navigationBarsPadding()`; single Material 3 sheet inset only | **Verified Clean** |

---

## 4. Automated Compose / Robolectric Layout Verification Matrix

All 8 camera & capture-review layout assertions in `app/src/test/java/com/example/Phase71ACameraInsetAndWarriorSliceTest.kt` passed (`0` failures):

| Test Case | Mode | Simulated Viewport | Simulated Insets | Font Scale | Verified Controls (`>= 48dp`, 0 Clipping, 0 Reticle Overlap) |
|---|---|---|---|---|---|
| `bug7101_nutritionLabelCamera_compactPhone3ButtonNav_zeroBottomClipping` | `NUTRITION_LABEL` | `360 × 640 dp` | Top `28dp`, Bottom `48dp` | `1.0x` | Close, Torch, Reticle, Gallery, Shutter (`68dp`), Cancel |
| `bug7101_nutritionLabelCamera_tallModernPhoneGestureNavCutout_zeroClipping` | `NUTRITION_LABEL` | `412 × 915 dp` | Top `40dp`, Bottom `24dp` | `1.0x` | Close, Torch, Reticle, Gallery, Shutter (`68dp`), Cancel |
| `bug7101_nutritionLabelCamera_largeFont20xWith3ButtonNav_zeroClipping` | `NUTRITION_LABEL` | `360 × 740 dp` | Top `28dp`, Bottom `48dp` | `2.0x` | Close, Torch, Reticle, Gallery, Shutter (`68dp`), Cancel |
| `bug7102_mealPhotoCamera_compact3ButtonNav_zeroBottomClipping` | `MEAL_PHOTO` | `360 × 640 dp` | Top `28dp`, Bottom `48dp` | `1.0x` | Close, Torch, Gallery, Shutter (`68dp`), Cancel |
| `bug7102_mealPhotoCamera_landscapeWithCutoutAndGestureNav_zeroClipping` | `MEAL_PHOTO` | `800 × 360 dp` | Left `32dp`, Top `16dp`, Right `16dp`, Bottom `24dp` | `1.0x` | Close, Torch, Gallery, Shutter (`68dp`), Cancel |
| `bug7102_mealPhotoCamera_largeFont15xWithGestureNav_zeroClipping` | `MEAL_PHOTO` | `360 × 740 dp` | Top `36dp`, Bottom `28dp` | `1.5x` | Close, Torch, Gallery, Shutter (`68dp`), Cancel |
| `barcodeCamera_landscapeWithSideCutout_controlsInsideSafeBounds` | `BARCODE` | `800 × 360 dp` | Left `32dp`, Top `16dp`, Right `16dp`, Bottom `24dp` | `1.0x` | Close, Torch, Reticle, Enter Barcode, Cancel |
| `captureReviewLayout_compactPhoneLargeFont3ButtonNav_retakeAndConfirmFullySafe` | Capture Review | `360 × 640 dp` | Top `28dp`, Bottom `48dp` | `1.5x` | Close, Retake, Read Label / Use Photo |

> **Physical-Device Confirmation Still Required:** Robolectric verifies Compose geometry under exact simulated insets, but live OEM window inset dispatch (Samsung One UI, Xiaomi HyperOS, OxygenOS, Pixel Android 15/16) and CameraX `PreviewView` surface alignment must be confirmed on physical hardware per `docs/PHYSICAL_DEVICE_TEST_CHECKLIST_ASCENSION4.md`.
