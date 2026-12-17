# Fuel Scanner Architecture (Phase 6.2)

## 1. Unified Capture & Privacy Architecture

All nutrition image and barcode workflows flow through four explicit user-initiated paths:

1. **Capture Meal Photo (`FuelCaptureMode.MEAL_PHOTO`)** — Live CameraX 1.5.0 `Preview` + `ImageCapture` (rear camera default, tap-to-focus `FocusMeteringAction`, flash/torch toggle) → Capture Review (`Retake` / `Use Photo` / `Cancel`) → EXIF-aware bounded decode (`maxDimensionPx = 1280`) → automatic deletion of `cacheDir/fuel_scanner_temp/*.jpg` → opt-in ephemeral AI Meal Photo analysis → mandatory editable `AiMealReviewCard` confirmation.
2. **Scan Product Barcode (`FuelCaptureMode.BARCODE`)** — Live CameraX `Preview` + `ImageAnalysis` (`STRATEGY_KEEP_ONLY_LATEST`) → on-device ML Kit Barcode Scanning (`EAN-13`, `EAN-8`, `UPC-A`, `UPC-E`, `CODE-128`, `ITF`) → strict `imageProxy.close()` in `addOnCompleteListener` → thread-safe `DuplicateScanGuard` → `BarcodeProductLookupService`.
3. **Scan Nutrition Label (`FuelCaptureMode.NUTRITION_LABEL`)** — Live CameraX `ImageCapture` → Capture Review → EXIF-corrected bitmap → 100% on-device ML Kit Latin Text Recognition (`FuelImagePipeline.recognizeLabelTextOnDevice`) → `FuelScannerIntelligence.parseDetailedNutritionLabel` → `DetailedNutritionLabelReviewCard`.
4. **Select Image from Gallery** — Explicit zero-permission Android Photo Picker (`ActivityResultContracts.PickVisualMedia`), strictly separate from camera buttons.

### Permission Hygiene
- Declares `android.permission.CAMERA` (runtime-requested only when user taps a camera action) plus `android:required="false"` camera features.
- Declares **zero** broad storage permissions (`READ_EXTERNAL_STORAGE`, `WRITE_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`).
- Denied camera permission displays an explicit rationale card with Retry, Manual Barcode Entry, or explicit Gallery choice — never silently redirects to gallery.

---

## 2. Barcode Lookup Pipeline (`BarcodeProductLookupService`)

```
Scanned / Typed Digits
  │
  ▼
1. GS1 Mod-10 Validation (EAN-13 / EAN-8 / UPC-A / UPC-E / ITF-14)
   ├─ Invalid check digit ──► INVALID_BARCODE card (re-scan / verify digits)
   ▼
2. Local Room Cache (`packaged_food_barcodes`)
   ├─ Hit ──► Editable Meal Review Card (`LOCAL_USER_CACHE`)
   ▼
3. Bundled Offline Indian Pack Catalog (10 GS1-verified staples)
   ├─ Hit ──► Cache in Room + Editable Meal Review Card (`OFFLINE_INDIAN_CATALOG`)
   ▼
4. Optional Open Food Facts API v2 (ODbL v1.0, 4s timeout, zero PII)
   ├─ Valid JSON + name + kcal/kJ ──► Cache in Room + Editable Meal Review Card
   ▼
5. UNKNOWN (NEVER invents nutrition values from barcode digits)
   └─► Offers "Scan Label" (Camera OCR) or "Enter Manually" to save locally
```

---

## 3. Physical Device Acceptance Checklist (Pending Hardware Run)

- [ ] Tap **Meal Camera** on `NutritionScreen` and Nutrition Widget → verify live rear preview, tap-to-focus, torch, capture review, retake, and temp file cleanup.
- [ ] Deny `CAMERA` permission → verify explicit denied card appears and gallery does NOT silently open.
- [ ] Scan real Indian retail EAN-13 pack (e.g., Amul milk / Pintola / Britannia) → verify single detection (no duplicates) and accurate lookup.
- [ ] Scan unknown local retail barcode offline → verify honest Unknown state + smooth transition to Label Camera OCR.
- [ ] Scan real Indian FSSAI Nutrition Facts table with `kJ` and `Per Serving` → verify editable review card preserves blank missing fields and allergen notice.
