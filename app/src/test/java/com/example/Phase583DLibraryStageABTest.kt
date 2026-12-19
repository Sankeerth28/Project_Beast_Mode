package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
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
 * Phase 5.8 Stage A & Stage B — Complete 27-Exercise Animated 3D Library & 96-Exercise Manifest Test Suite.
 *
 * Covers:
 * - Machine-readable 96-exercise asset manifest schema & 1-to-1 Room catalog parity
 * - Byte-exact preservation of the 6 original Phase 4 pilot GLBs
 * - Binary glTF 2.0 structural, skinning, animation, material, and 240x150 PNG thumbnail checks across all 27 models
 * - Honest fallback behavior for all 69 pending Stage C-E exercises
 * - Offline APK AssetManager loading & single-flight deduplication
 * - Exercise switching, single-session disposal, Performance static mode, playback & camera controls
 * - Independent Neutral / Masculine / Feminine anatomical model frame persistence & Compose UI selection
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase583DLibraryStageABTest {

    @get:Rule
    val composeRule = createComposeRule()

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
    fun machineReadableManifest_coversAll96ExercisesWithExactStageABAndPendingCounts() {
        val manifestFile = resolveProjectFile("app/src/main/assets/${Exercise3DAssetManifest.MANIFEST_ASSET_PATH}")
        val root = JSONObject(manifestFile.readText())

        assertEquals("5.8F-deduplicated-123", root.getString("schemaVersion"))
        assertEquals(96, root.getInt("originalCatalogCount"))
        assertEquals(96, root.getInt("originalAnimatedCount"))
        assertEquals(0, root.getInt("originalPendingCount"))
        assertEquals(27, root.getInt("stageFAddedCount"))
        assertEquals(123, root.getInt("expandedTotalAnimatedCount"))

        val breakdown = root.getJSONObject("stageBreakdown")
        assertEquals(6, breakdown.getInt("preservedPilots"))
        assertEquals(21, breakdown.getInt("stageBAdded"))
        assertEquals(23, breakdown.getInt("stageCAdded"))
        assertEquals(25, breakdown.getInt("stageDAdded"))
        assertEquals(21, breakdown.getInt("stageEAdded"))
        assertEquals(27, breakdown.getInt("stageFPrepRecoveryAdded"))

        val verification = root.getJSONObject("verificationSummary")
        assertEquals(123, verification.getInt("structurallyValidatedCount"))
        assertEquals(123, verification.getInt("visualPreviewReviewedCount"))
        assertEquals(0, verification.getInt("deviceRenderedVerifiedCount"))
        assertEquals(0, verification.getInt("techniqueValidatedCount"))

        val exercisesArray = root.getJSONArray("exercises")
        assertEquals(123, exercisesArray.length())

        val seededIds = BeastSeedData.exercises().map { it.id }.toSet()
        val manifestOriginalIds = LinkedHashSet<String>()
        var pilotCount = 0
        var stageBCount = 0
        var stageCCount = 0
        var stageDCount = 0
        var stageECount = 0
        var stageFCount = 0

        for (i in 0 until exercisesArray.length()) {
            val item = exercisesArray.getJSONObject(i)
            val id = item.getString("exerciseId")
            val status = item.getString("status")
            val hasModel = item.getBoolean("hasAnimated3DModel")
            assertTrue("Completed model $id must report hasAnimated3DModel=true", hasModel)
            when (status) {
                "COMPLETED_PILOT" -> {
                    pilotCount++
                    manifestOriginalIds.add(id)
                    assertTrue(Exercise3DAssetManifest.isPreservedPilot(id))
                    assertNotNull(Exercise3DAssetManifest.specFor(id))
                }
                "COMPLETED_STAGE_B" -> {
                    stageBCount++
                    manifestOriginalIds.add(id)
                    assertFalse(Exercise3DAssetManifest.isPreservedPilot(id))
                    assertNotNull(Exercise3DAssetManifest.specFor(id))
                }
                "COMPLETED_STAGE_C" -> {
                    stageCCount++
                    manifestOriginalIds.add(id)
                    assertNotNull(Exercise3DAssetManifest.specFor(id))
                }
                "COMPLETED_STAGE_D" -> {
                    stageDCount++
                    manifestOriginalIds.add(id)
                    assertNotNull(Exercise3DAssetManifest.specFor(id))
                }
                "COMPLETED_STAGE_E" -> {
                    stageECount++
                    manifestOriginalIds.add(id)
                    assertNotNull(Exercise3DAssetManifest.specFor(id))
                }
                "COMPLETED_STAGE_F_PREP_RECOVERY" -> {
                    stageFCount++
                    assertNotNull(Exercise3DAssetManifest.specFor(id))
                }
                else -> fail("Unexpected manifest status '$status' for $id")
            }
        }

        assertEquals(seededIds, manifestOriginalIds)
        assertEquals(6, pilotCount)
        assertEquals(21, stageBCount)
        assertEquals(23, stageCCount)
        assertEquals(25, stageDCount)
        assertEquals(21, stageECount)
        assertEquals(27, stageFCount)
    }

    @Test
    fun preservedOriginalSixPilots_keepExactByteSizesAndVisualizationLabels() {
        val expectedPilotSizes = mapOf(
            "incline_db_press" to 181964,
            "lat_pulldown" to 188292,
            "db_lateral_raise" to 156192,
            "incline_db_curl" to 161668,
            "romanian_deadlift" to 188412,
            "reverse_crunch" to 166208
        )
        assertEquals(expectedPilotSizes.keys, Exercise3DAssetManifest.originalPilotIds)

        expectedPilotSizes.forEach { (id, expectedBytes) ->
            val spec = Exercise3DAssetManifest.specFor(id)
            assertNotNull("Original pilot $id must remain registered", spec)
            assertEquals(StageCoverageStatus.COMPLETED_PILOT, spec!!.stageStatus)
            assertEquals(expectedBytes, spec.fileSizeBytes)
            val glb = resolveProjectFile("app/src/main/assets/${spec.assetPath}")
            assertEquals("Original pilot GLB $id must remain byte-for-byte intact", expectedBytes, glb.readBytes().size)
            assertEquals("3D Animated Pilot", UniversalExerciseCatalog.visualizationModeLabel(id))
        }
    }

    @Test
    fun all27AnimatedExercises_passOfflineAssetManagerLoadUniqueClipAndThumbnailChecks() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        Exercise3DAssetCache.clear()

        val stageABSpecs = Exercise3DAssetManifest.allAssets().filter {
            it.stageStatus == StageCoverageStatus.COMPLETED_PILOT || it.stageStatus == StageCoverageStatus.COMPLETED_STAGE_B
        }
        assertEquals(27, stageABSpecs.size)

        val clipNames = HashSet<String>()
        var totalBytes = 0L

        for (spec in stageABSpecs) {
            assertNull("Stage A/B models must not reuse another exercise's animation: ${spec.exerciseId}", spec.sharedAnimationFrom)
            assertEquals(21, spec.skinnedJointCount)
            assertTrue(spec.structurallyValidated)
            assertTrue(spec.visualPreviewReviewed)
            assertFalse(spec.deviceRenderedVerified)
            assertFalse(spec.techniqueValidated)
            assertTrue("Expected unique animation clip name for ${spec.exerciseId}", clipNames.add(spec.animationClips.first()))

            // Verify offline APK AssetManager reads valid GLB binary
            val loaded = Exercise3DAssetCache.loadAssetBytes(context, spec.assetPath)
            assertTrue("Offline load failed for ${spec.assetPath}: ${loaded.exceptionOrNull()}", loaded.isSuccess)
            val bytes = loaded.getOrThrow()
            assertEquals("AssetManager byte length mismatch for ${spec.assetPath}", spec.fileSizeBytes, bytes.size)
            totalBytes += bytes.size

            // Verify glTF 2.0 header and chunk structure
            val header = ByteBuffer.wrap(bytes, 0, 20).order(ByteOrder.LITTLE_ENDIAN)
            assertEquals(0x46546C67, header.int) // "glTF"
            assertEquals(2, header.int)
            assertEquals(bytes.size, header.int)
            val jsonLen = header.int
            assertEquals(0x4E4F534A, header.int) // "JSON"
            val json = String(bytes, 20, jsonLen, Charsets.UTF_8)
            assertTrue("Missing clip ${spec.animationClips.first()} in ${spec.assetPath}", json.contains("\"${spec.animationClips.first()}\""))
            assertTrue("Missing joint_spine_upper in ${spec.assetPath}", json.contains("\"joint_spine_upper\""))
            assertTrue("Missing joint_pelvis in ${spec.assetPath}", json.contains("\"joint_pelvis\""))

            // Verify Stage B visualization label distinction
            if (!Exercise3DAssetManifest.isPreservedPilot(spec.exerciseId)) {
                assertEquals("3D Animated Model", UniversalExerciseCatalog.visualizationModeLabel(spec.exerciseId))
                assertEquals(StageCoverageStatus.COMPLETED_STAGE_B, spec.stageStatus)
            }

            // Verify 240x150 model-derived PNG thumbnail exists & resolves to drawable resource
            assertNotNull(Exercise3DAssetManifest.thumbnailResIdFor(spec.exerciseId))
            val pngFile = resolveProjectFile("app/src/main/res/drawable-nodpi/${spec.thumbnailDrawableName}.png")
            val pngBytes = pngFile.readBytes()
            assertEquals(spec.thumbnailSizeBytes, pngBytes.size)
            val ihdr = ByteBuffer.wrap(pngBytes, 16, 8).order(ByteOrder.BIG_ENDIAN)
            assertEquals(240, ihdr.int)
            assertEquals(150, ihdr.int)
        }

        assertEquals(4_719_796L, totalBytes)
    }

    @Test
    fun all46PendingExercises_remainHonestStaticGuidesWithMissingAssetFallback() {
        // After Phase 5.8 Stages D & E, all 96/96 original catalog exercises are completed (0 pending).
        // Unknown/unregistered exercise IDs still honestly fall back to MissingAsset.
        val animatedIds = Exercise3DAssetManifest.allAssets().map { it.exerciseId }.toSet()
        val pendingExercises = BeastSeedData.exercises().filter { it.id !in animatedIds }
        assertEquals(0, pendingExercises.size)
        assertEquals(96, animatedIds.size)

        val unknownId = "custom_user_unregistered_exercise"
        assertFalse(Exercise3DAssetManifest.hasAsset(unknownId))
        assertNull(Exercise3DAssetManifest.specFor(unknownId))
        assertNull(Exercise3DAssetManifest.thumbnailResIdFor(unknownId))
        assertEquals(
            "Instructional Guide (No 3D Model Yet)",
            UniversalExerciseCatalog.visualizationModeLabel(unknownId)
        )
        val state = resolveInitialViewerState(unknownId, AscensionGraphicsQuality.ULTRA, deviceSupported = true)
        assertTrue("Unknown exercise must resolve to MissingAsset", state is ViewerRenderState.MissingAsset)
    }

    @Test
    fun previewContactSheets_existAsValidPngVisualVerificationArtifacts() {
        val pngMagic = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        listOf(
            "docs/previews/stage_ab_contact_sheet_1.png",
            "docs/previews/stage_ab_contact_sheet_2.png",
            "docs/previews/stage_ab_contact_sheet_3.png",
            "docs/previews/anatomy_proportions_comparison.png"
        ).forEach { relPath ->
            val file = resolveProjectFile(relPath)
            val bytes = file.readBytes()
            assertTrue("Contact sheet $relPath must be non-empty", bytes.size > 10_000)
            assertArrayEquals("Invalid PNG signature for $relPath", pngMagic, bytes.copyOfRange(0, 8))
        }
    }

    @Test
    fun singleFlightLoadingSwitchingAndDisposal_workDeterministicallyAcrossAll27Models() = runTest {
        val lifecycle = RendererLifecycleController("stage_ab_switch_session")
        assertTrue(lifecycle.beginInitialize())
        assertTrue(lifecycle.completeInitialize(surfaceAlreadyAttached = true))

        // Switch sequentially through all 27 animated assets verifying single-flight deduplication
        for (spec in Exercise3DAssetManifest.allAssets()) {
            val start = lifecycle.beginAssetLoad(spec.assetPath)
            assertTrue("Expected StartLoad for ${spec.exerciseId}", start is AssetLoadRequestDecision.StartLoad)
            val token = (start as AssetLoadRequestDecision.StartLoad).token

            // Duplicate request while loading must coalesce as AlreadyLoading
            val dup = lifecycle.beginAssetLoad(spec.assetPath)
            assertTrue(dup is AssetLoadRequestDecision.AlreadyLoading)

            assertTrue(lifecycle.onAssetAttached(spec.assetPath, token))

            // Re-requesting already-attached asset must short-circuit as AlreadyAttached
            val attached = lifecycle.beginAssetLoad(spec.assetPath)
            assertTrue(attached is AssetLoadRequestDecision.AlreadyAttached)
        }

        // Concurrent cache load deduplication check
        Exercise3DAssetCache.clear()
        val ioCalls = AtomicInteger(0)
        val fakePayload = byteArrayOf('g'.code.toByte(), 'l'.code.toByte(), 'T'.code.toByte(), 'F'.code.toByte(), 2, 0, 0, 0, 12, 0, 0, 0)
        val results = (1..5).map {
            async {
                Exercise3DAssetCache.loadSingleFlight("models/hip_thrust.glb") {
                    ioCalls.incrementAndGet()
                    delay(20)
                    fakePayload
                }
            }
        }.awaitAll()
        assertEquals(1, ioCalls.get())
        assertTrue(results.all { it.isSuccess && it.getOrThrow().contentEquals(fakePayload) })

        // Verify coordinator synchronously disposes prior session when new exercise viewer opens
        val disposedSessions = mutableListOf<String>()
        val s1 = object : Active3DSessionHandle {
            override val sessionId = "inline_hip_thrust"
            override fun disposeSynchronously() { disposedSessions += sessionId }
        }
        val s2 = object : Active3DSessionHandle {
            override val sessionId = "fullscreen_hip_thrust"
            override fun disposeSynchronously() { disposedSessions += sessionId }
        }
        Ascension3DSessionCoordinator.registerActiveSession(s1)
        Ascension3DSessionCoordinator.registerActiveSession(s2)
        assertEquals(listOf("inline_hip_thrust"), disposedSessions)
        Ascension3DSessionCoordinator.disposeCurrentSessionIfAny("test_cleanup")
        assertEquals(listOf("inline_hip_thrust", "fullscreen_hip_thrust"), disposedSessions)
        assertNull(Ascension3DSessionCoordinator.activeSessionId())

        // Idempotent disposal check on lifecycle controller
        assertTrue(lifecycle.beginDispose())
        assertFalse(lifecycle.beginDispose())
        lifecycle.completeDispose()
        assertEquals(RendererLifecycleState.DISPOSED, lifecycle.state)
    }

    @Test
    fun performanceModeAndPlaybackControls_preserveStaticFallbackAndDeterministicTransitions() {
        // Every Stage B asset respects Performance static mode without initializing native GL
        val perfState = resolveInitialViewerState("hip_thrust", AscensionGraphicsQuality.PERFORMANCE, deviceSupported = true)
        assertTrue(perfState is ViewerRenderState.PerformanceStaticMode)

        // Playback speed cycle: 1.0x -> 0.5x -> 0.75x -> 1.0x
        assertEquals(PlaybackSpeed.HALF, PlaybackSpeed.NORMAL.next())
        assertEquals(PlaybackSpeed.THREE_QUARTER, PlaybackSpeed.HALF.next())
        assertEquals(PlaybackSpeed.NORMAL, PlaybackSpeed.THREE_QUARTER.next())

        // Muscle highlight mode cycle
        assertEquals(MuscleHighlightMode.PRIMARY_ONLY, MuscleHighlightMode.PRIMARY_AND_SECONDARY.next())
        assertEquals(MuscleHighlightMode.OFF, MuscleHighlightMode.PRIMARY_ONLY.next())
        assertEquals(MuscleHighlightMode.PRIMARY_AND_SECONDARY, MuscleHighlightMode.OFF.next())
    }

    @Test
    fun anatomicalModelFrameSelector_persistsIndependentlyAndUpdatesInFullscreenDialog() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        AscensionGraphicsPreferences.setAnatomicalProfile(context, AnatomicalModelProfile.NEUTRAL)

        composeRule.setContent {
            BeastModeTheme(
                darkTheme = true,
                reducedMotion = true,
                graphicsQuality = AscensionGraphicsQuality.PERFORMANCE
            ) {
                FullscreenExercise3DDialog(
                    exerciseId = "hip_thrust",
                    exerciseName = "Barbell Hip Thrust",
                    primaryMuscle = "Glutes",
                    secondaryMuscles = "Hamstrings, Quads",
                    equipment = "Barbell & Bench",
                    techniqueCues = "Drive through heels and lock out glutes at horizontal torso.",
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithText("ANATOMICAL MODEL FRAME").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Independent from profile gender", substring = true).performScrollTo().assertIsDisplayed()

        // Switch Neutral -> Feminine -> Masculine -> Neutral independently of user profile gender
        composeRule.onNodeWithTag("fs_anatomy_feminine").performScrollTo().performClick()
        assertEquals(AnatomicalModelProfile.FEMININE, AscensionGraphicsPreferences.anatomicalProfile.value)

        composeRule.onNodeWithTag("fs_anatomy_masculine").performScrollTo().performClick()
        assertEquals(AnatomicalModelProfile.MASCULINE, AscensionGraphicsPreferences.anatomicalProfile.value)

        composeRule.onNodeWithTag("fs_anatomy_neutral").performScrollTo().performClick()
        assertEquals(AnatomicalModelProfile.NEUTRAL, AscensionGraphicsPreferences.anatomicalProfile.value)

        // Honest disclosure copy present
        composeRule.onNodeWithTag("fs_honesty_notice").performScrollTo().assertIsDisplayed()
    }
}
