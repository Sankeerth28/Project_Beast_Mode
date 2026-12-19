package com.example

import com.example.data.db.BeastSeedData
import com.example.ui.theme.AscensionGraphicsQuality
import com.example.ui.three_d.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

class AscensionPhase4UnitTest {

    private fun resolveProjectFile(relativeFromApp: String): File {
        val candidates = listOf(
            File(relativeFromApp),
            File("app/$relativeFromApp")
        )
        return candidates.firstOrNull { it.exists() }
            ?: fail("Expected file to exist at $relativeFromApp or app/$relativeFromApp").let { error("unreachable") }
    }

    @Test
    fun manifestCoverageAudit_matchesExact27StageABModelsAnd69HonestFallbacksAcross96Exercises() {
        val seededExercises = BeastSeedData.exercises()
        assertEquals("Expected all 96 seeded universal exercises (27 original + 69 Phase 5.6)", 96, seededExercises.size)

        val seededIds = seededExercises.map { it.id }.toSet()
        val animatedAssets = Exercise3DAssetManifest.allAssets()
        assertEquals("Phase 5.8 Stage C checkpoint must register 50 animated exercises (6 pilots + 21 Stage B + 23 Stage C)", 50, animatedAssets.size)
        assertTrue(
            "All 6 original pilot exercises must remain preserved in manifest",
            Exercise3DAssetManifest.originalPilotIds.all { Exercise3DAssetManifest.hasAsset(it) }
        )

        val expectedGroups = setOf("Chest", "Back", "Shoulders", "Arms", "Legs", "Core")
        assertEquals(expectedGroups, animatedAssets.map { it.majorGroup }.toSet())

        animatedAssets.forEach { spec ->
            assertTrue("Animated ID ${spec.exerciseId} must exist in BeastSeedData", spec.exerciseId in seededIds)
            assertEquals(Exercise3DAssetTier.PROCEDURAL_SKINNED_ANATOMICAL, spec.assetTier)
            assertEquals(21, spec.skinnedJointCount)
            assertTrue("Structural validation must be true for bundled GLB", spec.structurallyValidated)
            assertFalse("Device render verification must remain false until hardware review", spec.deviceRenderedVerified)
            assertFalse("Technique validation must remain false until coach/human sign-off", spec.techniqueValidated)
            assertNotNull("Asset ${spec.exerciseId} must map to a model-derived thumbnail drawable", Exercise3DAssetManifest.thumbnailResIdFor(spec.exerciseId))
        }

        val unmappedIds = seededIds - animatedAssets.map { it.exerciseId }.toSet()
        assertEquals("Exactly 46 remaining universal exercises must honestly remain static instructional fallback (Stages D-E)", 46, unmappedIds.size)
        unmappedIds.forEach { id ->
            assertFalse(Exercise3DAssetManifest.hasAsset(id))
            assertNull(Exercise3DAssetManifest.specFor(id))
            assertNull(Exercise3DAssetManifest.thumbnailResIdFor(id))
            val state = resolveInitialViewerState(id, AscensionGraphicsQuality.ULTRA, deviceSupported = true)
            assertTrue("Unmapped $id must resolve to MissingAsset", state is ViewerRenderState.MissingAsset)
        }
    }

    @Test
    fun allSixPilotGlbs_haveValidGltf2HeadersSkeletalSkinsAnimationsAndMuscleMaterials() {
        Exercise3DAssetManifest.allAssets().forEach { spec ->
            val glbFile = resolveProjectFile("src/main/assets/${spec.assetPath}")
            val bytes = glbFile.readBytes()
            assertEquals("Exact byte size mismatch for ${spec.assetPath}", spec.fileSizeBytes, bytes.size)

            val header = ByteBuffer.wrap(bytes, 0, 20).order(ByteOrder.LITTLE_ENDIAN)
            assertEquals("Magic header must be glTF for ${spec.assetPath}", 0x46546C67, header.int)
            assertEquals("glTF version must be 2 for ${spec.assetPath}", 2, header.int)
            assertEquals("Total GLB byte length must match header", bytes.size, header.int)
            val jsonLen = header.int
            assertEquals("First chunk must be JSON", 0x4E4F534A, header.int)

            val jsonText = String(bytes, 20, jsonLen, Charsets.UTF_8)
            assertTrue("Missing skeletal skins array in ${spec.assetPath}", jsonText.contains("\"skins\""))
            assertTrue("Missing JOINTS_0 attribute in ${spec.assetPath}", jsonText.contains("\"JOINTS_0\""))
            assertTrue("Missing WEIGHTS_0 attribute in ${spec.assetPath}", jsonText.contains("\"WEIGHTS_0\""))
            assertTrue("Missing inverseBindMatrices in ${spec.assetPath}", jsonText.contains("\"inverseBindMatrices\""))

            spec.animationClips.forEach { clip ->
                assertTrue("Missing animation clip $clip in ${spec.assetPath}", jsonText.contains("\"$clip\""))
            }
            spec.primaryMuscleMaterials.forEach { mat ->
                assertTrue("Missing primary material $mat in ${spec.assetPath}", jsonText.contains("\"$mat\""))
            }
            spec.secondaryMuscleMaterials.forEach { mat ->
                assertTrue("Missing secondary material $mat in ${spec.assetPath}", jsonText.contains("\"$mat\""))
            }
        }
    }

    @Test
    fun allSixModelDerivedThumbnails_existAsValid240x150Pngs() {
        val pngMagic = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        Exercise3DAssetManifest.allAssets().forEach { spec ->
            val drawableName = spec.thumbnailDrawableName
            assertNotNull("Expected thumbnailDrawableName for ${spec.exerciseId}", drawableName)
            val pngFile = resolveProjectFile("src/main/res/drawable-nodpi/${drawableName}.png")
            val bytes = pngFile.readBytes()
            assertEquals("Thumbnail byte size mismatch for $drawableName", spec.thumbnailSizeBytes, bytes.size)
            assertArrayEquals("Invalid PNG signature for $drawableName", pngMagic, bytes.copyOfRange(0, 8))

            val ihdr = ByteBuffer.wrap(bytes, 16, 8).order(ByteOrder.BIG_ENDIAN)
            assertEquals("Expected 240px width for $drawableName", 240, ihdr.int)
            assertEquals("Expected 150px height for $drawableName", 150, ihdr.int)
        }
    }

    @Test
    fun singleActive3DRendererPolicy_enforcesAtMostOneExpandedExercise() {
        var expanded: String? = null
        expanded = nextSingleActive3DExerciseId(expanded, "incline_db_press")
        assertEquals("incline_db_press", expanded)

        // Expanding a second exercise must collapse the first so only ONE Filament viewport exists
        expanded = nextSingleActive3DExerciseId(expanded, "lat_pulldown")
        assertEquals("lat_pulldown", expanded)

        // Tapping the already-expanded exercise collapses it cleanly
        expanded = nextSingleActive3DExerciseId(expanded, "lat_pulldown")
        assertNull(expanded)
    }

    @Test
    fun unifiedMusclePalette_providesDistinctNormalizedPbrFactors() {
        val p = Exercise3DMusclePalette.primaryBaseRgb
        val s = Exercise3DMusclePalette.secondaryBaseRgb
        val n = Exercise3DMusclePalette.neutralBaseRgb
        listOf(p, s, n).forEach { rgb ->
            assertEquals(3, rgb.size)
            rgb.forEach { c -> assertTrue("Channel $c must be in [0, 1]", c in 0f..1f) }
        }
        // Warm Amber has dominant R > B; System Blue has dominant B > R
        assertTrue("Primary Warm Amber must have R > B", p[0] > p[2])
        assertTrue("Secondary System Blue must have B > R", s[2] > s[0])
    }
}
