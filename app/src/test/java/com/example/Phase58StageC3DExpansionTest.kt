package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.db.BeastSeedData
import com.example.data.db.UniversalExerciseCatalog
import com.example.ui.theme.AscensionGraphicsQuality
import com.example.ui.theme.BeastModeTheme
import com.example.ui.three_d.*
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicInteger

/**
 * Phase 5.8 Stage C — Priority 3D Exercise Expansion Test Suite (27 -> 50 / 96 Animated Models).
 *
 * Verifies:
 * - Exact 23 Stage C exercises registered cleanly without animation reuse (`sharedAnimationFrom == null`)
 * - Complete 50/96 manifest parity (6 preserved pilots + 21 Stage B + 23 Stage C; 46 pending: 25 Stage D + 21 Stage E)
 * - Four strictly separated verification booleans (`structurallyValidated`, `visualPreviewReviewed`,
 *   `deviceRenderedVerified == false`, `techniqueValidated == false`) in both JSON manifest and Kotlin specs
 * - Offline AssetManager GLB binary validation, glTF 2.0 headers, unique clips, skinning joints,
 *   dynamic band/cable scale tracks, and 240x150 model-derived PNG thumbnails across all 23 Stage C models
 * - Lazy LRU memory budget enforcement (8 MiB ceiling holds across rapid switching through all 50 models)
 * - Single-flight load deduplication, rapid exercise switching, synchronous session disposal,
 *   Performance static mode, playback speed/highlight cycles, and Neutral/Masculine/Feminine frames
 * - Stage C Front/Side/Rear contact sheets (3) and 5-frame animation trajectory preview strips (2)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase58StageC3DExpansionTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val expectedStageCIds = listOf(
        "push_up",
        "incline_push_up",
        "flat_db_bench_press",
        "barbell_bench_press",
        "band_chest_press",
        "chest_dips",
        "pull_up",
        "assisted_pull_up",
        "inverted_row",
        "single_arm_db_row",
        "barbell_bent_over_row",
        "band_seated_row",
        "band_lat_pulldown",
        "straight_arm_cable_pulldown",
        "standing_barbell_ohp",
        "arnold_db_press",
        "pike_push_up",
        "cable_face_pull",
        "band_pull_apart",
        "bent_over_db_rear_delt_fly",
        "ez_bar_bicep_curl",
        "cable_bicep_curl",
        "band_bicep_curl"
    )

    private fun resolveProjectFile(relativeFromRepoRoot: String): File {
        val candidates = listOf(
            File(relativeFromRepoRoot),
            File("../$relativeFromRepoRoot"),
            File(relativeFromRepoRoot.removePrefix("app/"))
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("Expected project file at $relativeFromRepoRoot")
    }

    @Test
    fun stageCExpansion_registersExact23UniqueExercisesAndPreserves50Of96ManifestParity() {
        assertEquals(96, Exercise3DAssetManifest.TOTAL_CATALOG_EXERCISES)
        assertEquals(6, Exercise3DAssetManifest.PRESERVED_PILOT_COUNT)
        assertEquals(21, Exercise3DAssetManifest.STAGE_B_ADDED_COUNT)
        assertEquals(23, Exercise3DAssetManifest.STAGE_C_ADDED_COUNT)
        assertEquals(50, Exercise3DAssetManifest.COMPLETED_ANIMATED_COUNT)
        assertEquals(46, Exercise3DAssetManifest.PENDING_EXERCISES_COUNT)

        assertEquals(50, Exercise3DAssetManifest.allAssets().size)
        assertEquals(6, Exercise3DAssetManifest.originalPilotIds.size)
        assertEquals(21, Exercise3DAssetManifest.stageBExerciseIds.size)
        assertEquals(expectedStageCIds.toSet(), Exercise3DAssetManifest.stageCExerciseIds)
        assertEquals(8_819_352L, Exercise3DAssetManifest.totalBundledGlbBytes())

        // All 50 animated exercises must have unique clip names and zero animation reuse
        val allClips = Exercise3DAssetManifest.allAssets().map { it.animationClips.single() }
        assertEquals("Every animated exercise must own a unique clip name", 50, allClips.toSet().size)
        Exercise3DAssetManifest.allAssets().forEach { spec ->
            assertNull("Animation reuse is forbidden: ${spec.exerciseId}", spec.sharedAnimationFrom)
            assertTrue(spec.structurallyValidated)
            assertTrue(spec.visualPreviewReviewed)
            assertFalse("deviceRenderedVerified must remain false without hardware proof", spec.deviceRenderedVerified)
            assertFalse("techniqueValidated must remain false without coach sign-off", spec.techniqueValidated)
        }
    }

    @Test
    fun machineReadableManifest_tracksFourSeparateVerificationFlagsAcrossAll96Exercises() {
        val manifestFile = resolveProjectFile("app/src/main/assets/${Exercise3DAssetManifest.MANIFEST_ASSET_PATH}")
        val root = JSONObject(manifestFile.readText())
        assertEquals("5.8-stage-c", root.getString("schemaVersion"))
        assertEquals(50, root.getInt("completedAnimatedCount"))
        assertEquals(23, root.getInt("stageCAddedCount"))
        assertEquals(46, root.getInt("pendingCount"))
        assertEquals(4_099_556, root.getInt("stageCAddedGlbBytes"))
        assertEquals(350_028, root.getInt("stageCAddedThumbnailBytes"))

        val disclosure = root.getJSONObject("validationDisclosure")
        assertEquals(50, disclosure.getInt("structurallyValidatedCount"))
        assertEquals(50, disclosure.getInt("visualPreviewReviewedCount"))
        assertEquals(0, disclosure.getInt("deviceRenderedVerifiedCount"))
        assertEquals(0, disclosure.getInt("techniqueValidatedCount"))

        val exercises = root.getJSONArray("exercises")
        assertEquals(96, exercises.length())

        var stageCCount = 0
        var stageDPending = 0
        var stageEPending = 0

        for (i in 0 until exercises.length()) {
            val item = exercises.getJSONObject(i)
            assertTrue(item.has("structurallyValidated"))
            assertTrue(item.has("visualPreviewReviewed"))
            assertTrue(item.has("deviceRenderedVerified"))
            assertTrue(item.has("techniqueValidated"))
            assertFalse("deviceRenderedVerified must be false for ${item.getString("exerciseId")}", item.getBoolean("deviceRenderedVerified"))
            assertFalse("techniqueValidated must be false for ${item.getString("exerciseId")}", item.getBoolean("techniqueValidated"))

            when (item.getString("status")) {
                "COMPLETED_STAGE_C" -> {
                    stageCCount++
                    assertTrue(item.getBoolean("hasAnimated3DModel"))
                    assertTrue(item.getBoolean("structurallyValidated"))
                    assertTrue(item.getBoolean("visualPreviewReviewed"))
                    assertEquals(64, item.getString("sha256").length)
                }
                "PENDING_STAGE_D" -> {
                    stageDPending++
                    assertFalse(item.getBoolean("hasAnimated3DModel"))
                    assertFalse(item.getBoolean("structurallyValidated"))
                    assertFalse(item.getBoolean("visualPreviewReviewed"))
                }
                "PENDING_STAGE_E" -> {
                    stageEPending++
                    assertFalse(item.getBoolean("hasAnimated3DModel"))
                    assertFalse(item.getBoolean("structurallyValidated"))
                    assertFalse(item.getBoolean("visualPreviewReviewed"))
                }
            }
        }
        assertEquals(23, stageCCount)
        assertEquals(25, stageDPending)
        assertEquals(21, stageEPending)
    }

    @Test
    fun all23StageCAssets_loadOfflineWithValidGltf2DynamicBandsCablesAnd240x150Thumbnails() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        Exercise3DAssetCache.clear()

        val dynamicStretchIds = setOf(
            "band_chest_press",
            "band_seated_row",
            "band_lat_pulldown",
            "band_pull_apart",
            "band_bicep_curl",
            "straight_arm_cable_pulldown",
            "cable_face_pull",
            "cable_bicep_curl"
        )

        var stageCGlbTotal = 0L
        for (id in expectedStageCIds) {
            val spec = Exercise3DAssetManifest.specFor(id)
                ?: fail("Missing Stage C spec for $id").let { error("unreachable") }
            assertEquals(StageCoverageStatus.COMPLETED_STAGE_C, spec.stageStatus)
            assertEquals("3D Animated Model", UniversalExerciseCatalog.visualizationModeLabel(id))

            // Offline APK AssetManager read
            val loaded = Exercise3DAssetCache.loadAssetBytes(context, spec.assetPath)
            assertTrue("Offline load failed for ${spec.assetPath}", loaded.isSuccess)
            val bytes = loaded.getOrThrow()
            assertEquals("Byte count mismatch for $id", spec.fileSizeBytes, bytes.size)
            stageCGlbTotal += bytes.size

            // Verify glTF 2.0 binary header & JSON chunk
            val header = ByteBuffer.wrap(bytes, 0, 20).order(ByteOrder.LITTLE_ENDIAN)
            assertEquals(0x46546C67, header.int)
            assertEquals(2, header.int)
            assertEquals(bytes.size, header.int)
            val jsonLen = header.int
            assertEquals(0x4E4F534A, header.int)
            val json = String(bytes, 20, jsonLen, Charsets.UTF_8)

            assertTrue("Missing clip ${spec.animationClips.first()} in $id", json.contains("\"${spec.animationClips.first()}\""))
            assertTrue("Missing 21-joint skin in $id", json.contains("\"AscensionAthleteSkin\""))
            spec.primaryMuscleMaterials.forEach { mat ->
                assertTrue("Missing primary muscle material $mat in $id", json.contains("\"$mat\""))
            }
            if (id in dynamicStretchIds) {
                assertTrue("Expected dynamic scale animation track for elastic band/cable in $id", json.contains("\"path\":\"scale\""))
            }

            // Verify 240x150 model-derived PNG thumbnail
            assertNotNull("Missing thumbnail res ID for $id", Exercise3DAssetManifest.thumbnailResIdFor(id))
            val pngFile = resolveProjectFile("app/src/main/res/drawable-nodpi/${spec.thumbnailDrawableName}.png")
            val pngBytes = pngFile.readBytes()
            assertEquals(spec.thumbnailSizeBytes, pngBytes.size)
            val ihdr = ByteBuffer.wrap(pngBytes, 16, 8).order(ByteOrder.BIG_ENDIAN)
            assertEquals(240, ihdr.int)
            assertEquals(150, ihdr.int)
        }
        assertEquals(4_099_556L, stageCGlbTotal)
    }

    @Test
    fun rapidSwitchingAcrossAll50Models_preservesBoundedLruMemoryAndSingleFlightLifecycle() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        Exercise3DAssetCache.clear()
        val lifecycle = RendererLifecycleController("stage_c_50_model_switch")
        assertTrue(lifecycle.beginInitialize())
        assertTrue(lifecycle.completeInitialize(surfaceAlreadyAttached = true))

        // Rapidly switch across ALL 50 bundled models and verify cache never exceeds 8 MiB lazy budget
        for (spec in Exercise3DAssetManifest.allAssets()) {
            val req = lifecycle.beginAssetLoad(spec.assetPath)
            assertTrue("Expected StartLoad for ${spec.exerciseId}", req is AssetLoadRequestDecision.StartLoad)
            val token = (req as AssetLoadRequestDecision.StartLoad).token

            // Load lazily into bounded cache
            val bytesRes = Exercise3DAssetCache.loadAssetBytes(context, spec.assetPath)
            assertTrue(bytesRes.isSuccess)
            assertTrue(
                "Lazy LRU cache must remain <= 8 MiB even when browsing all 50 models",
                Exercise3DAssetCache.cachedBytes() <= 8 * 1024 * 1024
            )

            assertTrue(lifecycle.onAssetAttached(spec.assetPath, token))
            assertTrue(lifecycle.beginAssetLoad(spec.assetPath) is AssetLoadRequestDecision.AlreadyAttached)
        }

        // Single-flight concurrent deduplication on a Stage C exercise
        Exercise3DAssetCache.clear()
        val ioCalls = AtomicInteger(0)
        val payload = byteArrayOf('g'.code.toByte(), 'l'.code.toByte(), 'T'.code.toByte(), 'F'.code.toByte(), 2, 0, 0, 0, 12, 0, 0, 0)
        val concurrent = (1..6).map {
            async {
                Exercise3DAssetCache.loadSingleFlight("models/pull_up.glb") {
                    ioCalls.incrementAndGet()
                    delay(15)
                    payload
                }
            }
        }.awaitAll()
        assertEquals(1, ioCalls.get())
        assertTrue(concurrent.all { it.isSuccess && it.getOrThrow().contentEquals(payload) })

        // Clean idempotent disposal
        assertTrue(lifecycle.beginDispose())
        assertFalse(lifecycle.beginDispose())
        lifecycle.completeDispose()
        assertEquals(RendererLifecycleState.DISPOSED, lifecycle.state)
    }

    @Test
    fun stageCFullscreenViewer_supportsPerformanceModeAndNeutralMasculineFeminineFrames() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        AscensionGraphicsPreferences.setAnatomicalProfile(context, AnatomicalModelProfile.NEUTRAL)

        // Stage C exercises respect Performance static fallback cleanly
        expectedStageCIds.forEach { id ->
            val perfState = resolveInitialViewerState(id, AscensionGraphicsQuality.PERFORMANCE, deviceSupported = true)
            assertTrue("Stage C $id must resolve to PerformanceStaticMode", perfState is ViewerRenderState.PerformanceStaticMode)
        }

        composeRule.setContent {
            BeastModeTheme(
                darkTheme = true,
                reducedMotion = true,
                graphicsQuality = AscensionGraphicsQuality.PERFORMANCE
            ) {
                FullscreenExercise3DDialog(
                    exerciseId = "pull_up",
                    exerciseName = "Pull-Up",
                    primaryMuscle = "Lats",
                    secondaryMuscles = "Biceps, Upper Back",
                    equipment = "Pull-Up Bar / Bodyweight",
                    techniqueCues = "Pull chest toward bar while driving elbows down toward ribs.",
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("fs_anatomy_feminine").performScrollTo().performClick()
        assertEquals(AnatomicalModelProfile.FEMININE, AscensionGraphicsPreferences.anatomicalProfile.value)

        composeRule.onNodeWithTag("fs_anatomy_masculine").performScrollTo().performClick()
        assertEquals(AnatomicalModelProfile.MASCULINE, AscensionGraphicsPreferences.anatomicalProfile.value)

        composeRule.onNodeWithTag("fs_anatomy_neutral").performScrollTo().performClick()
        assertEquals(AnatomicalModelProfile.NEUTRAL, AscensionGraphicsPreferences.anatomicalProfile.value)

        composeRule.onNodeWithTag("fs_honesty_notice").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun stageCPreviewArtifacts_existAsValidPngContactSheetsAndTrajectoryStrips() {
        val pngMagic = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        listOf(
            "docs/previews/stage_c_contact_sheet_1.png",
            "docs/previews/stage_c_contact_sheet_2.png",
            "docs/previews/stage_c_contact_sheet_3.png",
            "docs/previews/stage_c_trajectory_preview_1.png",
            "docs/previews/stage_c_trajectory_preview_2.png"
        ).forEach { relPath ->
            val file = resolveProjectFile(relPath)
            val bytes = file.readBytes()
            assertTrue("Preview artifact $relPath must be non-empty", bytes.size > 50_000)
            assertArrayEquals("Invalid PNG magic bytes in $relPath", pngMagic, bytes.copyOfRange(0, 8))
        }
    }

    @Test
    fun remaining46StageDAndEExercises_stayStrictlyPendingWithZeroFalse3DClaims() {
        val all96 = BeastSeedData.exercises()
        assertEquals(96, all96.size)
        val pending46 = all96.filterNot { Exercise3DAssetManifest.hasAsset(it.id) }
        assertEquals(46, pending46.size)

        // Spot-check key Stage D & Stage E exercises explicitly deferred beyond Stage C
        val expectedDeferred = listOf(
            "barbell_back_squat",
            "goblet_squat",
            "bulgarian_split_squat",
            "conventional_deadlift",
            "machine_hip_abduction",
            "forearm_plank",
            "worlds_greatest_stretch"
        )
        expectedDeferred.forEach { deferredId ->
            assertFalse("Deferred exercise $deferredId must not claim 3D model in Stage C", Exercise3DAssetManifest.hasAsset(deferredId))
            assertEquals("Instructional Guide (No 3D Model Yet)", UniversalExerciseCatalog.visualizationModeLabel(deferredId))
            assertTrue(resolveInitialViewerState(deferredId, AscensionGraphicsQuality.ULTRA, true) is ViewerRenderState.MissingAsset)
        }
    }
}
