# Phase 6.2 — Nutrition Reliability & Live Fuel Scanner Report

**Checkpoint Version:** `v2.3.2-beta` (`versionCode = 16`)  
**Verification:** `compile_applet` GREEN · **282 / 282** automated JVM & Robolectric tests passing across 45 suites.

---

## 1. Root-Cause Defect Audit & Verified Fixes

| Defect ID | User-Reported Issue | Root Cause Found in Source | Concrete Fix Implemented |
| --- | --- | --- | --- |
| `BUG-62-01` | Meal photo capture opened Gallery instead of a real camera | `CAMERA` permission absent from `AndroidManifest.xml`; CameraX 1.5.0 dependencies commented out in `app/build.gradle.kts`; `NutritionScreen.kt` & `QuickLogScreen.kt` routed photo buttons to `PickVisualMedia()`. | Enabled CameraX 1.5.0 (`camera-camera2`, `camera-core`, `camera-lifecycle`, `camera-view`), declared least-privilege `CAMERA` permission + optional camera hardware features, created fullscreen `FuelScannerCameraOverlay`, and separated **Meal Camera**, **Scan Barcode**, **Scan Label**, and **Gallery Image** into explicit controls. Denied camera permission NEVER silently opens gallery. |
| `BUG-62-02` | Barcode scanning did not work reliably | No `mlkit-barcode-scanning` dependency; `QuickLogPanels.kt` only offered manual text entry; no GS1 check-digit validation; no offline Indian pack catalog or optional Open Food Facts fallback. | Added `com.google.mlkit:barcode-scanning:17.3.0`, live CameraX `ImageAnalysis` barcode pipeline (`EAN-13`, `EAN-8`, `UPC-A`, `UPC-E`, `CODE-128`, `ITF`), strict `imageProxy.close()`, thread-safe `DuplicateScanGuard`, GS1 Mod-10 verification in `FuelScannerIntelligence`, and `BarcodeProductLookupService` (Local Room → 10-item Offline Indian Pack Catalog → Optional Open Food Facts API v2 ODbL v1.0 → Honest Unknown fallback). |
| `BUG-62-03` | Nutrition label OCR missed Indian FSSAI fields and zeroed missing values | `parseNutritionLabelOcr` lacked `kJ → kcal` conversion (`4.184`), `per 100ml` / `per package` basis, sugars/added sugars/sat fat/sodium/allergens; missing fields were silently converted to `0.0`; review card omitted editable carbs/fat/fibre/basis controls. | Built `FuelScannerIntelligence.parseDetailedNutritionLabel` (nullable missing fields, Indian FSSAI + `kJ → kcal`, `per 100g/100ml/serving/package`, allergen honesty notice) and `DetailedNutritionLabelReviewCard` with full editable fields and basis selector. |
| `BUG-62-04` | Nutrition logs saved to wrong date & raw unrotated bitmaps caused memory spikes | `NutritionScreen.kt` did not pass `activeDate` to text/photo/shortcut/custom logging methods; `BitmapFactory.decodeStream` decoded full-resolution images without `ExifInterface` or `inSampleSize`; photo consent dialog raced against async DB write. | Propagated `activeDate` through every `NutritionScreen` logging path; created `FuelImagePipeline` (`ExifInterface` orientation + `inSampleSize` bounding + ephemeral `fuel_scanner_temp/` cleanup); made photo consent persistence synchronous before analysis. |
| `BUG-62-05` | Home-screen Nutrition widget Photo/Scan buttons opened gallery/text UI | `QuickLogScreen.kt` did not auto-launch live CameraX for `MODE_PHOTO_MEAL` or `MODE_SCAN_BARCODE`. | Added `QuickLogActivity.MODE_SCAN_BARCODE`, pointed `btn_nutrition_scan` to `MODE_SCAN_BARCODE`, and wired auto-camera launch (respecting opt-in consent for AI meal photo). |
| `BUG-62-06` | Manual food logs, recipes, templates, and deletes drifted from widgets & XP habits | `BeastViewModel.logFood`, `deleteFoodLog`, `logRecipe`, `logMealTemplate`, and `logCustomParsedFood` skipped central habit/widget reconciliation. | Added `BeastCentralLoggingService.reconcileAndSyncNutritionForDate` and invoked it across all nutrition mutations. |

---

## 2. Honesty & Hardware Verification Notice

- **Verified Automatically (JVM/Robolectric):** GS1 Mod-10 check-digit math (catching and fixing 3 real typos in seeded Indian catalog barcodes), duplicate scan cooldown guard, offline Indian pack lookup + Room caching, Open Food Facts JSON v2 parsing + `kJ → kcal`, unknown barcode non-fabrication, Indian FSSAI label OCR + nullable missing fields + allergen warning, `inSampleSize` downsampling + ephemeral temp file deletion, and `activeDate` reconciliation.
- **Requires Physical Android Device Testing (Not Claimed Verified in Emulator-Free CI):** Live CameraX autofocus/torch hardware behavior, real-world retail EAN-13/UPC-A barcode lighting/glare capture, and physical FSSAI pack label OCR readability. See physical acceptance checklist in `docs/FUEL_SCANNER_ARCHITECTURE.md`.
