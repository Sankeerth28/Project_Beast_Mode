# Project Beast Mode — Phase 5.8G Classified Lint Warning & Performance / Technical Debt Report

- **Release:** `v2.3.1-beta` (`versionCode = 15`)
- **Android Lint Result:** **0 errors, 190 warnings** *(down by **74 genuine warnings** from `v2.3.0-beta` baseline of 0 errors, 264 warnings — achieved with **ZERO** blanket `@Suppress` or `tools:ignore` additions!)*

---

## 1. Classified Android Lint Warning Inventory (264 Baseline -> 190 Post-Fix)

| Lint Check ID | Domain | `v2.3.0-beta` Count | `v2.3.1-beta` Count | Delta | Classification & Resolution Rationale |
|---|---|---:|---:|---:|---|
| `SmallSp` | Accessibility | 59 | **0** | **-59** | **FIXED (`BUG-58G-04`):** Raised all 59 `9sp`/`10sp` widget XML text declarations across 14 `widget_*.xml` layouts to `11sp`. |
| `UseKtx` | Maintainability / Kotlin | 11 | **0** | **-11** | **FIXED (`BUG-58G-05`):** Migrated all 11 manual `SharedPreferences.edit()...apply()` chains in `WidgetPreferencesStore.kt` to idiomatic `androidx.core.content.edit { ... }`. |
| `UnusedResources` | Dead Resources | 5 | **1** | **-4** | **FIXED (`BUG-58G-06`):** Removed 4 orphaned pre-Phase-6 shortcut strings from `strings.xml`. Remaining 1 (`recaptcha_site_key` in `firebase_applet_config.xml`) is intentionally preserved for Firebase App Check configuration. |
| `HardcodedText` | Widget XML Preview Strings | 101 | 101 | 0 | **Low-Priority / Non-User-Facing:** Static placeholder preview labels inside `widget_*.xml` layouts that are dynamically overwritten at runtime by `BeastWidgetUpdater`. Left untouched to avoid unnecessary churn in 15 working widget layouts. |
| `UnusedAttribute` | API Progressive Enhancement | 42 | 42 | 0 | **Intentional Compatibility:** 12 API 25+ attributes in `res/xml/shortcuts.xml` + 30 API 31+ `targetCellWidth`/`targetCellHeight` attributes across 15 widget info XMLs paired with API 24 `minWidth`/`minHeight` fallbacks. |
| `GradleDependency` | Pinned Dependency Matrix | 26 | 26 | 0 | **Intentionally Pinned:** Verified compatible AndroidX / Compose / Room / Material 3 matrix (`compileSdk 36`, `minSdk 24`). Upgrading blindly risks build/runtime regressions. |
| `NewerVersionAvailable` | Pinned Tooling/SDK Matrix | 12 | 12 | 0 | **Intentionally Pinned:** Kotlin, Coroutines, Retrofit, OkHttp, Robolectric `4.16.1`, Filament `1.56.0` pinned for stability. |
| `IconLauncherShape` | Legacy Mipmap Notice | 5 | 5 | 0 | **Cosmetic / Legacy API <26:** Adaptive icon (`mipmap-anydpi-v26`) renders cleanly on Android 8+; legacy fallback PNGs trigger shape notice only. |
| `AndroidGradlePluginVersion` | Pinned AGP | 2 | 2 | 0 | **Intentionally Pinned:** Managed by AI Studio Android build container toolchain. |
| `DiscouragedApi` | Runtime Resource Lookup | 1 | 1 | 0 | **Intentional Safety Fallback:** `AppCheckInit.kt:52` uses `resources.getIdentifier("recaptcha_site_key", ...)` so release builds without a site key compile cleanly without crashing. |
| **Security / Data Integrity / Lifecycle / Permissions / Battery / Rendering** | **Critical** | **0** | **0** | **0** | **Zero critical static-analysis issues.** |
| **TOTAL** | | **264** | **190** | **-74** | **0 Errors / 190 Classified Warnings** |

---

## 2. Performance, Storage & Memory Audit (Actual Measurements vs. Hardware Estimates)

### A. Actual Measured Metrics (Verified in Container & Robolectric)

| Metric | Actual Measured Value | Source / Verification |
|---|---|---|
| **Debug APK Size (`v2.3.1-beta`)** | `115.49 MiB` (`121,102,666` B) | `:app:assembleDebug` (`+0.01 MiB` vs `v2.3.0-beta`) |
| **APK Breakdown — Native `.so` Libs (Filament 1.56.0 + SQLite)** | `67.06 MiB` (`70,320,620` B across `24` `.so` files, all ABIs) | Zip inspection of `app-debug.apk` (largest contributor; AAB Play delivery strips to ~16–20 MiB per ABI) |
| **APK Breakdown — DEX Bytecode** | `27.16 MiB` (`28,478,108` B across `11` unminified debug DEX files) | Zip inspection (`isMinifyEnabled = false` in debug; R8 shrinks release builds significantly) |
| **APK Breakdown — Drawables (30 Character Artworks + 123 Thumbnails)** | `11.65 MiB` (`12,211,953` B) | Zip inspection |
| **APK Breakdown — 123 Animated 3D GLB Models** | `6.58 MiB` compressed (`6,901,665` B) / `22.71 MiB` uncompressed | Zip inspection + `exercise_3d_manifest.json` (avg `~193 KiB` uncompressed per model) |
| **3D Asset In-Memory Cache Ceiling** | Strict `8 MiB` (`8,388,608` B) bounded LRU (`BoundedByteArrayLruCache`) | Stress-tested cycling all 123 models sequentially in `Phase58GAscensionFieldTestAcceptanceTest`: ceiling never exceeded; holds ~40–45 most recent models in RAM, `clear()` releases to `0 B`. |
| **Filament 1.56.0 Surface & Lifecycle Safety** | Single-owner Main-Thread `RendererLifecycleController` + `Ascension3DSessionCoordinator`; detaches/flushes `SwapChain` on surface destruction and pauses `Choreographer` in `onActivityPaused`. | Static code audit of `FilamentExerciseViewport.kt` & `Ascension3DSessionCoordinator.kt`. |
| **Full Automated Test Execution Time** | `44` suites, `274` tests (`Phase58G` 5 tests in `1.243 s`) | `./gradlew :app:testDebugUnitTest` |

### B. Hardware-Dependent Metrics (NOT YET MEASURED — Require Physical Android Devices)

- **Cold Start Time (TTID / TTFD):** Estimated `< 1.2 s` on mid-range Snapdragon 7-series; **NOT MEASURED** (no emulator/device).
- **Filament 3D Frame Rate & GPU Thermals:** Estimated `60 fps` given `~4.5k–5.5k` triangles per model; **NOT MEASURED** on Adreno / Mali / Xclipse GPUs.
- **Long-Session Memory & Battery Drain (45–60 min workout + 3D previews + rest timer):** **NOT MEASURED** on physical battery/Android Profiler.

---

## 3. Technical Debt Register (Tracked Honestly)

1. **Universal Debug APK Size (`115.49 MiB`):** Driven primarily by `67.06 MiB` of multi-ABI Filament native `.so` libraries + `27.16 MiB` unminified debug DEX. Release AAB builds with ABI splits + R8 shrinking will cut user download size by >60%, but Play App Signing / release R8 keep-rules must be smoke-tested on hardware before public Play launch.
2. **Stage F4 Minor Loop Seam (`warmup_leg_swings_lat`):** Quantitative kinematic audit detected an `8.76°` rotation delta at the loop wrap point (122/123 models are `< 0.05°`). Low visual severity; scheduled for cleanup if coach review flags it.
3. **Procedural FK Grip Shift (`~1.72–2.27 cm`):** Equipment-bearing procedural FK rigs exhibit minor lateral wrist/handle shift without full IK constraints. Acceptable for instructional guidance pending CSCS coach review.
4. **Hardcoded Preview Placeholders in Widget XML (`101` Lint warnings):** Low-priority refactor to `@string/` resources deferred to keep Phase 5.8G tightly scoped and avoid introducing layout regressions in 15 working widgets.
