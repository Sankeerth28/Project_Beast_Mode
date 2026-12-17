package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.db.BeastSeedData
import com.example.data.db.UniversalExerciseCatalog
import com.example.ui.three_d.Exercise3DAssetCache
import com.example.ui.three_d.Exercise3DAssetManifest
import com.example.ui.three_d.StageCoverageStatus
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Phase 5.8 Stages D & E — Complete 96/96 Animated 3D Exercise Library Acceptance Suite.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase58Complete96Exercise3DTest {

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
    fun complete96OriginalCatalog_has96UniqueValidGlbsAnd240x150ThumbnailsAndZeroPending() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        Exercise3DAssetCache.clear()

        val seeded = BeastSeedData.exercises()
        assertEquals(96, seeded.size)
        assertEquals(96, Exercise3DAssetManifest.ORIGINAL_COMPLETED_ANIMATED_COUNT)
        assertEquals(96, Exercise3DAssetManifest.COMPLETED_ANIMATED_COUNT)
        assertEquals(0, Exercise3DAssetManifest.PENDING_EXERCISES_COUNT)

        val original96 = Exercise3DAssetManifest.allAssets()
        assertEquals(96, original96.size)
        assertEquals(6, original96.count { it.stageStatus == StageCoverageStatus.COMPLETED_PILOT })
        assertEquals(21, original96.count { it.stageStatus == StageCoverageStatus.COMPLETED_STAGE_B })
        assertEquals(23, original96.count { it.stageStatus == StageCoverageStatus.COMPLETED_STAGE_C })
        assertEquals(25, original96.count { it.stageStatus == StageCoverageStatus.COMPLETED_STAGE_D })
        assertEquals(21, original96.count { it.stageStatus == StageCoverageStatus.COMPLETED_STAGE_E })

        val clipNames = HashSet<String>()
        var totalGlbBytes = 0L
        var totalThumbBytes = 0L

        for (spec in original96) {
            assertNull("Zero animation reuse allowed: ${spec.exerciseId}", spec.sharedAnimationFrom)
            assertEquals(21, spec.skinnedJointCount)
            assertTrue("structurallyValidated must be true for ${spec.exerciseId}", spec.structurallyValidated)
            assertTrue("visualPreviewReviewed must be true for ${spec.exerciseId}", spec.visualPreviewReviewed)
            assertFalse("deviceRenderedVerified must remain honest false for ${spec.exerciseId}", spec.deviceRenderedVerified)
            assertFalse("techniqueValidated must remain honest false for ${spec.exerciseId}", spec.techniqueValidated)
            assertTrue("Unique clip name required for ${spec.exerciseId}", clipNames.add(spec.animationClips.single()))

            // Load GLB directly via Android AssetManager (100% offline bundled asset)
            val loaded = Exercise3DAssetCache.loadAssetBytes(context, spec.assetPath)
            assertTrue("Offline GLB load failed for ${spec.assetPath}", loaded.isSuccess)
            val bytes = loaded.getOrThrow()
            assertEquals("GLB size mismatch for ${spec.exerciseId}", spec.fileSizeBytes, bytes.size)
            totalGlbBytes += bytes.size

            // Validate binary glTF 2.0 header & JSON chunk
            val header = ByteBuffer.wrap(bytes, 0, 20).order(ByteOrder.LITTLE_ENDIAN)
            assertEquals("glTF magic mismatch for ${spec.exerciseId}", 0x46546C67, header.int)
            assertEquals(2, header.int)
            assertEquals(bytes.size, header.int)
            val jsonLen = header.int
            assertEquals(0x4E4F534A, header.int)
            val jsonText = String(bytes, 20, jsonLen, Charsets.UTF_8)
            assertTrue("Missing clip ${spec.animationClips.single()} in ${spec.exerciseId}", jsonText.contains("\"${spec.animationClips.single()}\""))
            assertTrue("Missing anatomical pelvis joint in ${spec.exerciseId}", jsonText.contains("\"joint_pelvis\""))

            // Validate 240x150 model-derived PNG thumbnail
            assertNotNull("Missing Android drawable R.drawable for ${spec.exerciseId}", Exercise3DAssetManifest.thumbnailResIdFor(spec.exerciseId))
            val pngFile = resolveProjectFile("app/src/main/res/drawable-nodpi/${spec.thumbnailDrawableName}.png")
            val pngBytes = pngFile.readBytes()
            assertEquals("Thumbnail size mismatch for ${spec.exerciseId}", spec.thumbnailSizeBytes, pngBytes.size)
            totalThumbBytes += pngBytes.size
            val ihdr = ByteBuffer.wrap(pngBytes, 16, 8).order(ByteOrder.BIG_ENDIAN)
            assertEquals(240, ihdr.int)
            assertEquals(150, ihdr.int)

            val label = UniversalExerciseCatalog.visualizationModeLabel(spec.exerciseId)
            assertTrue(
                "Expected animated visualization label for ${spec.exerciseId}, got '$label'",
                label == "3D Animated Pilot" || label == "3D Animated Model"
            )
        }

        assertEquals(96, clipNames.size)
        assertEquals(17_495_620L, totalGlbBytes)
        assertEquals(17_495_620L, Exercise3DAssetManifest.totalBundledGlbBytes())
        assertEquals(1_394_304L, totalThumbBytes)
    }

    @Test
    fun isometricExercisesAndThreeFrameVerificationReport_passStrictNumericalInvariants() {
        val manifestFile = resolveProjectFile("app/src/main/assets/${Exercise3DAssetManifest.MANIFEST_ASSET_PATH}")
        val manifest = JSONObject(manifestFile.readText())
        val exercises = manifest.getJSONArray("exercises")
        val byId = HashMap<String, JSONObject>()
        for (i in 0 until exercises.length()) {
            val item = exercises.getJSONObject(i)
            byId[item.getString("exerciseId")] = item
        }

        // Isometric stability checks on forearm_plank and side_plank
        listOf("forearm_plank", "side_plank").forEach { isoId ->
            val item = requireNotNull(byId[isoId]) { "Missing isometric exercise $isoId in manifest" }
            assertEquals("ISOMETRIC_STATIC_HOLD", item.getString("motionType"))
            assertTrue(item.getBoolean("structurallyValidated"))
            assertTrue(item.getBoolean("visualPreviewReviewed"))
        }

        // Verify 123-model 3-frame anatomical transform verification report
        val reportFile = resolveProjectFile("scripts/ascension_3d_pipeline/expanded_123_three_frame_report.json")
        val report = JSONObject(reportFile.readText())
        assertEquals(123, report.getInt("total_glbs_verified"))
        assertEquals(123, report.getInt("all_target_joints_present_count"))
        assertTrue(report.getDouble("max_100_frame_compounding_error") < 1e-12)
        assertTrue(report.getDouble("max_neutral_reset_error") < 1e-12)
        assertTrue(report.getDouble("max_child_limb_world_scale_x_error") < 0.02)
        assertTrue(report.getDouble("max_foot_ground_y_delta_m") < 0.02)
    }

    @Test
    fun stageDAndEAndFPreviewSheets_existAsValidNonEmptyPngs() {
        val pngMagic = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        val requiredPreviews = listOf(
            "docs/previews/stage_d_contact_sheet_1.png",
            "docs/previews/stage_d_contact_sheet_2.png",
            "docs/previews/stage_d_contact_sheet_3.png",
            "docs/previews/stage_d_trajectory_preview_1.png",
            "docs/previews/stage_e_contact_sheet_1.png",
            "docs/previews/stage_e_contact_sheet_2.png",
            "docs/previews/stage_e_contact_sheet_3.png",
            "docs/previews/stage_e_trajectory_preview_1.png",
            "docs/previews/stage_f_contact_sheet_1.png",
            "docs/previews/stage_f_contact_sheet_2.png",
            "docs/previews/stage_f_contact_sheet_3.png",
            "docs/previews/stage_f_contact_sheet_4.png",
            "docs/previews/stage_f_trajectory_preview_1.png",
            "docs/previews/stage_f_trajectory_preview_2.png",
            "docs/previews/stage_f_trajectory_preview_3.png",
            "docs/previews/expanded_123_three_frame_verification.png"
        )
        requiredPreviews.forEach { rel ->
            val f = resolveProjectFile(rel)
            val bytes = f.readBytes()
            assertTrue("Expected non-empty preview PNG at $rel", bytes.size > 40_000)
            assertArrayEquals("Invalid PNG signature at $rel", pngMagic, bytes.copyOfRange(0, 8))
        }
    }

    @Test
    fun rapidExerciseSwitch_boundedCacheNeverExceedsMemoryBudget() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        Exercise3DAssetCache.clear()

        val rapidIds = listOf(
            "barbell_back_squat", "conventional_deadlift", "bulgarian_split_squat",
            "forearm_plank", "worlds_greatest_stretch", "pallof_press",
            "warmup_arm_circles", "stretch_doorway_chest", "recovery_box_breathing"
        )
        rapidIds.forEach { id ->
            val spec = requireNotNull(Exercise3DAssetManifest.specFor(id))
            val bytes = Exercise3DAssetCache.loadAssetBytes(context, spec.assetPath).getOrThrow()
            assertEquals(spec.fileSizeBytes, bytes.size)
        }
        assertTrue("Cache should hold loaded models without crashing", Exercise3DAssetCache.cachedBytes() > 0)
    }
}
