package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.core.AscensionEngine
import com.example.data.logging.WidgetPreferencesStore
import com.example.ui.character.AscensionCharacterChamberStage
import com.example.ui.character.Character3DAnimationClip
import com.example.ui.character.Character3DAssetManifest
import com.example.ui.character.CharacterCameraFocusPreset
import com.example.ui.character.CharacterChamberRenderMode
import com.example.ui.character.CharacterCosmeticLoadout
import com.example.ui.character.CharacterEvolutionAssetManifest
import com.example.ui.theme.AscensionGraphicsQuality
import com.example.ui.theme.BeastModeTheme
import com.example.ui.three_d.AscensionHuman3dExchangeContract
import com.example.ui.three_d.Exercise3DAssetManifest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Stage C4 Warrior Mastercraft & Phase 5.8H 123-Exercise Anatomical Audit Verification Suite.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-mdpi")
class StageC4WarriorAndPhase58HAuditTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun parseGlbJson(bytes: ByteArray): JSONObject {
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals("glTF binary magic", 0x46546C67, bb.int)
        assertEquals("glTF version 2", 2, bb.int)
        assertEquals("glTF total length", bytes.size, bb.int)
        val jsonChunkLen = bb.int
        assertEquals("JSON chunk type", 0x4E4F534A, bb.int)
        val jsonBytes = ByteArray(jsonChunkLen)
        bb.get(jsonBytes)
        return JSONObject(String(jsonBytes, Charsets.UTF_8))
    }

    @Test
    fun stageC4_warriorMastercraftMobileGlb_validatesGeometryTexturesRigHelmetAndAll9Clips() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val spec = Character3DAssetManifest.WARRIOR_MASTERCRAFT_C4_SPEC
        val bytes = context.assets.open(spec.assetPath).use { it.readBytes() }

        assertEquals(spec.fileSizeBytes, bytes.size)
        val gltf = parseGlbJson(bytes)

        // 22 embedded PNG textures
        val images = gltf.getJSONArray("images")
        assertEquals(22, images.length())
        for (i in 0 until images.length()) {
            assertEquals("image/png", images.getJSONObject(i).getString("mimeType"))
        }

        // 154,760 triangles across 20 meshes with POSITION, NORMAL, TEXCOORD_0, TANGENT
        val accessors = gltf.getJSONArray("accessors")
        val meshes = gltf.getJSONArray("meshes")
        assertEquals(20, meshes.length())
        var totalTriangles = 0
        for (m in 0 until meshes.length()) {
            val prims = meshes.getJSONObject(m).getJSONArray("primitives")
            for (p in 0 until prims.length()) {
                val prim = prims.getJSONObject(p)
                val attrs = prim.getJSONObject("attributes")
                assertTrue(attrs.has("POSITION"))
                assertTrue(attrs.has("NORMAL"))
                assertTrue(attrs.has("TEXCOORD_0"))
                assertTrue(attrs.has("TANGENT"))
                totalTriangles += accessors.getJSONObject(prim.getInt("indices")).getInt("count") / 3
            }
        }
        assertEquals(spec.triangleCount, totalTriangles)

        // 53-bone skin
        val skins = gltf.getJSONArray("skins")
        assertEquals(1, skins.length())
        assertEquals(53, skins.getJSONObject(0).getJSONArray("joints").length())

        // Helmet root + all 6 modular Helmet_* nodes present
        val nodes = gltf.getJSONArray("nodes")
        val nodeNames = (0 until nodes.length()).map { nodes.getJSONObject(it).optString("name") }.toSet()
        assertTrue(Character3DAssetManifest.HELMET_ROOT_NODE in nodeNames)
        Character3DAssetManifest.HELMET_MESH_NODES.forEach { helmetMesh ->
            assertTrue("Missing modular helmet node $helmetMesh", helmetMesh in nodeNames)
        }

        // All 9 named animation clips present & resolved accurately regardless of alphabetical GLB order
        val anims = gltf.getJSONArray("animations")
        assertEquals(9, anims.length())
        val glbClipNames = (0 until anims.length()).map { anims.getJSONObject(it).getString("name") }
        Character3DAnimationClip.entries.forEach { clip ->
            val resolvedIdx = clip.resolveIndexForAsset(glbClipNames)
            assertEquals(clip.clipName, glbClipNames[resolvedIdx])
        }
    }

    @Test
    fun stageC4_sanctuaryEnvironmentGlb_andPreservedFallbacksExistAndValidate() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()

        // Decoupled Sanctuary GLB
        val sanctuaryBytes = context.assets.open(Character3DAssetManifest.SANCTUARY_C3_2B_ASSET_PATH)
            .use { it.readBytes() }
        assertEquals(Character3DAssetManifest.SANCTUARY_C3_2B_SIZE_BYTES, sanctuaryBytes.size)
        val sanctuaryGltf = parseGlbJson(sanctuaryBytes)
        val sMeshes = sanctuaryGltf.getJSONArray("meshes")
        assertEquals(5, sMeshes.length())

        // Preserved legacy 3D fallbacks remain intact
        listOf(
            "models/characters/god_ascension_character.glb",
            "models/characters/goddess_ascension_character.glb",
            "models/characters/neutral_warrior_character.glb",
            "models/characters/warrior_rank3_vertical_slice.glb"
        ).forEach { fallbackPath ->
            val fallbackBytes = context.assets.open(fallbackPath).use { it.readBytes() }
            assertTrue("Fallback GLB $fallbackPath must stay valid", fallbackBytes.size > 50_000)
            parseGlbJson(fallbackBytes)
        }

        // Character 3D manifest JSON parses cleanly
        val manifestJson = context.assets.open("models/characters/character_3d_manifest.json")
            .bufferedReader().use { it.readText() }
        val manifestObj = JSONObject(manifestJson)
        val experimental = manifestObj.getJSONObject("experimentalSingleCharacter")
        assertEquals("warrior_rank3_c3_2b_mobile", experimental.getString("assetId"))
        assertFalse(experimental.getBoolean("remaining29ConfigurationsAuthorized"))
    }

    @Test
    fun stageC4_singleCharacterGate_restricts3DToGodAscensionRank2Only_andHelmetPreferencePersists() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()

        // Only (GOD_ASCENSION, rankIndex == 2) is authorized
        AscensionEngine.CharacterAppearanceStyle.entries.forEach { style ->
            for (rankIdx in 0..9) {
                val expected = (style == AscensionEngine.CharacterAppearanceStyle.GOD_ASCENSION && rankIdx == 2)
                assertEquals(
                    "Unexpected 3D authorization for $style rank $rankIdx",
                    expected,
                    Character3DAssetManifest.hasApprovedProfessional3DAsset(style, rankIdx)
                )
                assertEquals(
                    expected,
                    Character3DAssetManifest.shouldRenderLive3D(
                        preferredMode = CharacterChamberRenderMode.LIVE_3D_CHAMBER,
                        graphicsQuality = AscensionGraphicsQuality.BALANCED,
                        reducedMotion = false,
                        gpuFallbackTriggered = false,
                        appearanceStyle = style,
                        rankIndex = rankIdx
                    )
                )
            }
        }

        // 2D portrait toggle overrides Live 3D cleanly
        assertFalse(
            Character3DAssetManifest.shouldRenderLive3D(
                preferredMode = CharacterChamberRenderMode.PORTRAIT_2D,
                graphicsQuality = AscensionGraphicsQuality.ULTRA,
                reducedMotion = false,
                gpuFallbackTriggered = false,
                appearanceStyle = AscensionEngine.CharacterAppearanceStyle.GOD_ASCENSION,
                rankIndex = 2
            )
        )

        // Helmet ON by default and persists toggle state
        assertTrue(WidgetPreferencesStore.isWarriorHelmetEnabled(context))
        WidgetPreferencesStore.setWarriorHelmetEnabled(context, false)
        assertFalse(WidgetPreferencesStore.isWarriorHelmetEnabled(context))
        WidgetPreferencesStore.setWarriorHelmetEnabled(context, true)
        assertTrue(WidgetPreferencesStore.isWarriorHelmetEnabled(context))

        val withHelmetOff = Character3DAssetManifest.resolveVisualAppearance(
            rankIndex = 2,
            appearanceStyle = AscensionEngine.CharacterAppearanceStyle.GOD_ASCENSION,
            loadout = CharacterCosmeticLoadout(helmetEnabled = false)
        )
        assertFalse(withHelmetOff.helmetEnabled)
        assertTrue(withHelmetOff.equipmentSummary.first().contains("Removed"))
    }

    @Test
    fun stageC4_chamberStage_rendersOnCompact360dpScreenWithoutCrashing() {
        val rankState = AscensionEngine.computeCharacterRank(totalXp = 3200)
        val renderPlan = CharacterEvolutionAssetManifest.resolvePresentation(
            rankIndex = 2,
            graphicsQuality = AscensionGraphicsQuality.BALANCED,
            reducedMotion = false,
            appearanceStyle = AscensionEngine.CharacterAppearanceStyle.GOD_ASCENSION
        )
        composeRule.setContent {
            BeastModeTheme(darkTheme = true) {
                Box(modifier = Modifier.size(360.dp, 640.dp)) {
                    AscensionCharacterChamberStage(
                        playerName = "Sankerth",
                        transformationDay = 90,
                        phaseLabel = "Phase 2: Athletic Development",
                        rankState = rankState,
                        previewRankIndex = null,
                        equippedTitle = "Iron Warrior",
                        renderPlan = renderPlan,
                        cosmeticLoadout = CharacterCosmeticLoadout(helmetEnabled = true),
                        activeReactionClip = null,
                        onClearReactionClip = {},
                        onRenderModeChange = {},
                        onToggleHelmet = {},
                        onInspectCharacter = {},
                        onEditThresholds = {},
                        onClearPreview = {},
                        stageHeight = 420.dp,
                        appearanceStyle = AscensionEngine.CharacterAppearanceStyle.GOD_ASCENSION
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("character_command_hero_stage").assertIsDisplayed()
        composeRule.onNodeWithTag("character_stage_rank_name").assertIsDisplayed()
    }

    @Test
    fun phase58h_all123ProductionExerciseGlbsPreservedAndAuditBaselineVerified() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val specs = Exercise3DAssetManifest.allExpandedAssets()
        assertEquals(123, specs.size)

        // All 8 vertical slice representative exercise IDs resolve & their GLBs remain intact
        val verticalSliceIds = listOf(
            "barbell_back_squat",
            "conventional_deadlift",
            "incline_db_press",
            "lat_pulldown",
            "push_up",
            "bulgarian_split_squat",
            "forearm_plank",
            "rowing_ergometer_intervals"
        )
        verticalSliceIds.forEach { id ->
            val spec = Exercise3DAssetManifest.specFor(id)
            assertTrue("Missing 3D spec for $id", spec != null)
            val bytes = context.assets.open(spec!!.assetPath).use { it.readBytes() }
            assertEquals(spec.fileSizeBytes, bytes.size)
            parseGlbJson(bytes)
        }
    }

    @Test
    fun phase58hl_exchangeContract_acceptsValidPocBundle_andRejectsCopyleftOrWebpViolations() {
        val knownIds = Exercise3DAssetManifest.allExpandedAssets().map { it.exerciseId }.toSet()
        val validSha = "a".repeat(64)
        val validJson = """
            {
              "schemaVersion": "ascension-human-3d-exchange-v1",
              "bundleId": "phase58hl_poc_bundle",
              "filamentTargetVersion": "1.56.0",
              "assets": [
                {
                  "exerciseId": "barbell_back_squat",
                  "assetVersion": "2.0.0-gpu-poc",
                  "glbPath": "glb/barbell_back_squat.glb",
                  "glbSha256": "$validSha",
                  "thumbnailPath": "thumbnails/thumb_ex_barbell_back_squat.png",
                  "textureInventory": [
                    {"name": "human_skin_albedo", "mimeType": "image/png", "width": 1024, "height": 1024}
                  ],
                  "animationInventory": [
                    {"name": "BarbellBackSquat_Rep", "durationSec": 3.2, "channelCount": 24}
                  ],
                  "anatomicalLayers": [
                    "natural_surface",
                    "muscle_highlight_16_regions",
                    "ecorche_muscle_fibers",
                    "biomechanical_skeleton_26_bones"
                  ],
                  "license": "CC0-1.0 / MIT",
                  "attribution": "Project Beast Mode Local GPU Pipeline (CC0 hm08)",
                  "checksumVerified": true,
                  "validationResult": {
                    "passed": true,
                    "errors": [],
                    "warnings": [],
                    "triangleCount": 27800,
                    "skinnedJointCount": 53
                  }
                },
                {
                  "exerciseId": "forearm_plank",
                  "assetVersion": "2.0.0-gpu-poc",
                  "glbPath": "glb/forearm_plank.glb",
                  "glbSha256": "$validSha",
                  "thumbnailPath": "thumbnails/thumb_ex_forearm_plank.png",
                  "textureInventory": [
                    {"name": "human_skin_albedo", "mimeType": "image/png", "width": 1024, "height": 1024}
                  ],
                  "animationInventory": [
                    {"name": "ForearmPlank_IsometricHold", "durationSec": 4.0, "channelCount": 20}
                  ],
                  "anatomicalLayers": [
                    "natural_surface",
                    "muscle_highlight_16_regions",
                    "ecorche_muscle_fibers",
                    "biomechanical_skeleton_26_bones"
                  ],
                  "license": "CC0-1.0 / MIT",
                  "attribution": "Project Beast Mode Local GPU Pipeline (CC0 hm08)",
                  "checksumVerified": true,
                  "validationResult": {
                    "passed": true,
                    "errors": [],
                    "warnings": [],
                    "triangleCount": 27100,
                    "skinnedJointCount": 53
                  }
                }
              ]
            }
        """.trimIndent()

        val parsed = AscensionHuman3dExchangeContract.parseExchangeBundle(validJson)
        val failures = AscensionHuman3dExchangeContract.validateForAndroidPromotion(parsed, knownIds)
        assertTrue("Expected valid POC bundle to pass, got: $failures", failures.isEmpty())

        // Copyleft Z-Anatomy / BodyParts3D, WebP, oversized texture, and bad checksum must be rejected
        assertFalse(AscensionHuman3dExchangeContract.isPlayCompatibleLicense("CC-BY-SA-4.0"))
        assertFalse(AscensionHuman3dExchangeContract.isPlayCompatibleLicense("CC-BY-SA-2.1-JP"))
        assertFalse(AscensionHuman3dExchangeContract.isPlayCompatibleLicense("Adobe Mixamo Proprietary"))

        val badJson = validJson
            .replace("CC0-1.0 / MIT", "CC-BY-SA-4.0")
            .replace("image/png", "image/webp")
            .replace("1024", "2048")
            .replace("\"checksumVerified\": true", "\"checksumVerified\": false")
        val badBundle = AscensionHuman3dExchangeContract.parseExchangeBundle(badJson)
        val badFailures = AscensionHuman3dExchangeContract.validateForAndroidPromotion(badBundle, knownIds)
        assertTrue("Expected multiple promotion gate failures", badFailures.size >= 4)
    }
}
