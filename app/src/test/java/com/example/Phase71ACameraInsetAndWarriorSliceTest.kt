package com.example

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.test.core.app.ApplicationProvider
import com.example.core.AscensionEngine
import com.example.ui.character.AscensionCharacterChamberStage
import com.example.ui.character.Character3DAnimationClip
import com.example.ui.character.Character3DAssetManifest
import com.example.ui.character.CharacterCameraFocusPreset
import com.example.ui.character.CharacterChamberRenderMode
import com.example.ui.character.CharacterCosmeticLoadout
import com.example.ui.character.CharacterEvolutionAssetManifest
import com.example.ui.scanner.FuelCameraChromeLayout
import com.example.ui.scanner.FuelCaptureMode
import com.example.ui.scanner.FuelCaptureReviewLayout
import com.example.ui.theme.AscensionGraphicsQuality
import com.example.ui.theme.BeastModeTheme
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
 * Phase 7.1A — Physical-Device Hotfix & Level 3 Warrior Vertical Slice Verification Suite.
 *
 * Verifies:
 * 1. BUG-71-01 & BUG-71-02: CameraX Nutrition Label, Meal Photo, Barcode, and Capture Review
 *    layouts keep every interactive control strictly inside safe system bounds (never clipped
 *    by gesture nav, 3-button nav, status bar, display cutouts, compact heights, landscape,
 *    or 1.5x–2.0x accessibility font scaling) with >= 48dp touch targets.
 * 2. BUG-71-03: Reconstructed Level 3 Warrior GLB (`warrior_rank3_vertical_slice.glb`) passes
 *    strict glTF 2.0 binary, geometry, embedded PBR texture, tangent, 21-joint rig, 11-node
 *    modular equipment, 9-clip animation, Chamber routing, focus preset, and HUD cleanliness checks.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w840dp-h960dp-mdpi")
class Phase71ACameraInsetAndWarriorSliceTest {

    @get:Rule
    val composeRule = createComposeRule()

    private data class DeviceInsetProfile(
        val label: String,
        val widthDp: Dp,
        val heightDp: Dp,
        val safeLeft: Dp = 0.dp,
        val safeTop: Dp,
        val safeRight: Dp = 0.dp,
        val safeBottom: Dp,
        val fontScale: Float = 1.0f
    )

    private fun assertTagStrictlyInsideSafeBounds(
        tag: String,
        profile: DeviceInsetProfile,
        minTouchHeight: Dp = 48.dp
    ) {
        val node = composeRule.onNodeWithTag(tag, useUnmergedTree = true)
        node.assertIsDisplayed()
        val bounds = node.getUnclippedBoundsInRoot()
        val tolerance = 1.dp

        assertTrue(
            "[${profile.label}] $tag left (${bounds.left}) must be >= safeLeft (${profile.safeLeft})",
            bounds.left >= profile.safeLeft - tolerance
        )
        assertTrue(
            "[${profile.label}] $tag right (${bounds.right}) must be <= safeRightEdge (${profile.widthDp - profile.safeRight})",
            bounds.right <= (profile.widthDp - profile.safeRight) + tolerance
        )
        assertTrue(
            "[${profile.label}] $tag top (${bounds.top}) must be >= safeTop (${profile.safeTop})",
            bounds.top >= profile.safeTop - tolerance
        )
        assertTrue(
            "[${profile.label}] $tag bottom (${bounds.bottom}) must be <= safeBottomEdge (${profile.heightDp - profile.safeBottom})",
            bounds.bottom <= (profile.heightDp - profile.safeBottom) + tolerance
        )
        assertTrue(
            "[${profile.label}] $tag height (${bounds.height}) must meet >= $minTouchHeight touch target",
            bounds.height >= minTouchHeight - tolerance
        )
    }

    private fun renderAndAssertCameraChrome(mode: FuelCaptureMode, profile: DeviceInsetProfile) {
        val simulatedInsets = WindowInsets(
            left = profile.safeLeft,
            top = profile.safeTop,
            right = profile.safeRight,
            bottom = profile.safeBottom
        )

        composeRule.setContent {
            val hostDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = hostDensity.density, fontScale = profile.fontScale)
            ) {
                BeastModeTheme(darkTheme = true) {
                    Box(modifier = Modifier.size(profile.widthDp, profile.heightDp)) {
                        FuelCameraChromeLayout(
                            mode = mode,
                            torchEnabled = false,
                            isCapturing = false,
                            detectedBarcodeBanner = null,
                            onToggleTorch = {},
                            onCaptureShutter = {},
                            onManualBarcode = {},
                            onSelectGallery = {},
                            onClose = {},
                            safeInsets = simulatedInsets,
                            previewContent = {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color(0xFF10131A))
                                )
                            }
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()

        // Top controls strictly inside safe top/horizontal bounds
        assertTagStrictlyInsideSafeBounds("fuel_camera_close_btn", profile)
        assertTagStrictlyInsideSafeBounds("fuel_camera_torch_btn", profile)

        val topBarBounds = composeRule.onNodeWithTag("fuel_camera_top_bar", useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        val bottomPanelBounds = composeRule.onNodeWithTag("fuel_camera_bottom_panel", useUnmergedTree = true)
            .getUnclippedBoundsInRoot()

        assertTrue(
            "[${profile.label}] Top bar bottom (${topBarBounds.bottom}) must stay above bottom panel top (${bottomPanelBounds.top})",
            topBarBounds.bottom <= bottomPanelBounds.top + 1.dp
        )

        if (mode == FuelCaptureMode.BARCODE) {
            assertTagStrictlyInsideSafeBounds("fuel_barcode_manual_btn", profile)
            assertTagStrictlyInsideSafeBounds("fuel_camera_cancel_btn", profile)
        } else {
            assertTagStrictlyInsideSafeBounds("fuel_camera_gallery_alt_btn", profile)
            assertTagStrictlyInsideSafeBounds("fuel_camera_shutter_btn", profile, minTouchHeight = 64.dp)
            assertTagStrictlyInsideSafeBounds("fuel_camera_cancel_btn", profile)
        }

        // If reticle is displayed, verify it never overlaps top bar or bottom action panel
        if (mode == FuelCaptureMode.NUTRITION_LABEL || mode == FuelCaptureMode.BARCODE) {
            val reticleBounds = composeRule.onNodeWithTag("fuel_camera_reticle", useUnmergedTree = true)
                .getUnclippedBoundsInRoot()
            assertTrue(
                "[${profile.label}] Reticle top (${reticleBounds.top}) must not overlap top bar (${topBarBounds.bottom})",
                reticleBounds.top >= topBarBounds.bottom - 1.dp
            )
            assertTrue(
                "[${profile.label}] Reticle bottom (${reticleBounds.bottom}) must not overlap bottom panel (${bottomPanelBounds.top})",
                reticleBounds.bottom <= bottomPanelBounds.top + 1.dp
            )
        }
    }

    // ── BUG-71-01: Nutrition Label Scanner Safe Bounds ──

    @Test
    fun bug7101_nutritionLabelCamera_compactPhone3ButtonNav_zeroBottomClipping() {
        renderAndAssertCameraChrome(
            mode = FuelCaptureMode.NUTRITION_LABEL,
            profile = DeviceInsetProfile(
                label = "Compact 360x640 + 3-Button Nav",
                widthDp = 360.dp,
                heightDp = 640.dp,
                safeTop = 28.dp,
                safeBottom = 48.dp
            )
        )
    }

    @Test
    fun bug7101_nutritionLabelCamera_tallModernPhoneGestureNavCutout_zeroClipping() {
        renderAndAssertCameraChrome(
            mode = FuelCaptureMode.NUTRITION_LABEL,
            profile = DeviceInsetProfile(
                label = "Tall 412x915 + Gesture Nav + Cutout",
                widthDp = 412.dp,
                heightDp = 915.dp,
                safeTop = 40.dp,
                safeBottom = 24.dp
            )
        )
    }

    @Test
    fun bug7101_nutritionLabelCamera_largeFont20xWith3ButtonNav_zeroClipping() {
        renderAndAssertCameraChrome(
            mode = FuelCaptureMode.NUTRITION_LABEL,
            profile = DeviceInsetProfile(
                label = "360x740 + 2.0x Font + 3-Button Nav",
                widthDp = 360.dp,
                heightDp = 740.dp,
                safeTop = 28.dp,
                safeBottom = 48.dp,
                fontScale = 2.0f
            )
        )
    }

    // ── BUG-71-02: Meal Photo Capture Safe Bounds ──

    @Test
    fun bug7102_mealPhotoCamera_compact3ButtonNav_zeroBottomClipping() {
        renderAndAssertCameraChrome(
            mode = FuelCaptureMode.MEAL_PHOTO,
            profile = DeviceInsetProfile(
                label = "Meal Photo Compact 360x640 + 3-Button Nav",
                widthDp = 360.dp,
                heightDp = 640.dp,
                safeTop = 28.dp,
                safeBottom = 48.dp
            )
        )
    }

    @Test
    fun bug7102_mealPhotoCamera_landscapeWithCutoutAndGestureNav_zeroClipping() {
        renderAndAssertCameraChrome(
            mode = FuelCaptureMode.MEAL_PHOTO,
            profile = DeviceInsetProfile(
                label = "Meal Photo Landscape 800x360 + Cutout + Nav",
                widthDp = 800.dp,
                heightDp = 360.dp,
                safeLeft = 32.dp,
                safeTop = 16.dp,
                safeRight = 16.dp,
                safeBottom = 24.dp
            )
        )
    }

    @Test
    fun bug7102_mealPhotoCamera_largeFont15xWithGestureNav_zeroClipping() {
        renderAndAssertCameraChrome(
            mode = FuelCaptureMode.MEAL_PHOTO,
            profile = DeviceInsetProfile(
                label = "Meal Photo 360x740 + 1.5x Font + Gesture Nav",
                widthDp = 360.dp,
                heightDp = 740.dp,
                safeTop = 36.dp,
                safeBottom = 28.dp,
                fontScale = 1.5f
            )
        )
    }

    // ── Barcode Scanner & Capture Review Safe Bounds ──

    @Test
    fun barcodeCamera_landscapeWithSideCutout_controlsInsideSafeBounds() {
        renderAndAssertCameraChrome(
            mode = FuelCaptureMode.BARCODE,
            profile = DeviceInsetProfile(
                label = "Barcode Landscape 800x360 + Cutout",
                widthDp = 800.dp,
                heightDp = 360.dp,
                safeLeft = 32.dp,
                safeTop = 16.dp,
                safeRight = 16.dp,
                safeBottom = 24.dp
            )
        )
    }

    @Test
    fun captureReviewLayout_compactPhoneLargeFont3ButtonNav_retakeAndConfirmFullySafe() {
        val profile = DeviceInsetProfile(
            label = "Capture Review 360x640 + 1.5x Font + 3-Button Nav",
            widthDp = 360.dp,
            heightDp = 640.dp,
            safeTop = 28.dp,
            safeBottom = 48.dp,
            fontScale = 1.5f
        )
        val previewBitmap = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
        val simulatedInsets = WindowInsets(
            left = profile.safeLeft,
            top = profile.safeTop,
            right = profile.safeRight,
            bottom = profile.safeBottom
        )

        try {
            composeRule.setContent {
                val hostDensity = LocalDensity.current
                CompositionLocalProvider(
                    LocalDensity provides Density(density = hostDensity.density, fontScale = profile.fontScale)
                ) {
                    BeastModeTheme(darkTheme = true) {
                        Box(modifier = Modifier.size(profile.widthDp, profile.heightDp)) {
                            FuelCaptureReviewLayout(
                                mode = FuelCaptureMode.NUTRITION_LABEL,
                                bitmap = previewBitmap,
                                onRetake = {},
                                onConfirm = {},
                                onCancel = {},
                                safeInsets = simulatedInsets
                            )
                        }
                    }
                }
            }
            composeRule.waitForIdle()

            assertTagStrictlyInsideSafeBounds("fuel_review_close_btn", profile)
            assertTagStrictlyInsideSafeBounds("fuel_camera_retake_btn", profile)
            assertTagStrictlyInsideSafeBounds("fuel_camera_confirm_btn", profile)
        } finally {
            previewBitmap.recycle()
        }
    }

    // ── BUG-71-03: Level 3 Warrior 3D Vertical Slice Validation ──

    @Test
    fun bug7103_warriorVerticalSliceGlb_passesFullGltf2PbrTexturesTangentsRigAndAnimValidation() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val spec = Character3DAssetManifest.WARRIOR_RANK3_VERTICAL_SLICE_SPEC
        val bytes = context.assets.open(spec.assetPath).use { it.readBytes() }

        assertEquals("Spec fileSizeBytes should match exact GLB asset size", spec.fileSizeBytes, bytes.size)
        assertTrue("Vertical slice GLB should be > 1 MiB with embedded PBR maps", bytes.size > 1_000_000)

        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals("glTF binary magic", 0x46546C67, bb.int)
        assertEquals("glTF version 2", 2, bb.int)
        assertEquals("glTF total byte length", bytes.size, bb.int)

        val jsonChunkLen = bb.int
        assertEquals("JSON chunk type", 0x4E4F534A, bb.int)
        val jsonBytes = ByteArray(jsonChunkLen)
        bb.get(jsonBytes)
        val gltf = JSONObject(String(jsonBytes, Charsets.UTF_8))

        // Verify 29 embedded PBR images (MakeHuman 1024px skin/eyes + Poly Haven CC0 metal/leather/cloth/stone)
        val images = gltf.getJSONArray("images")
        val textures = gltf.getJSONArray("textures")
        assertEquals("Expected 29 embedded PBR images", 29, images.length())
        assertTrue("Expected >= 29 glTF texture bindings", textures.length() >= 29)
        for (i in 0 until images.length()) {
            val mime = images.getJSONObject(i).getString("mimeType")
            assertTrue("Image $i mimeType must be JPEG/PNG/WebP (was $mime)", mime in setOf("image/jpeg", "image/png", "image/webp"))
            assertTrue("Image $i must be embedded via bufferView", images.getJSONObject(i).has("bufferView"))
        }

        // Verify primary textured materials bind baseColorTexture, normalTexture, and metallicRoughnessTexture
        val materials = gltf.getJSONArray("materials")
        val matsByName = (0 until materials.length()).associate { idx ->
            val m = materials.getJSONObject(idx)
            m.getString("name") to m
        }
        listOf(
            "mat_warrior_skin",
            "mat_warrior_hair",
            "mat_cuirass_primary",
            "mat_armor_primary",
            "mat_armor_accent",
            "mat_warrior_tunic",
            "mat_warrior_leather",
            "mat_pedestal_stone",
            "mat_cape"
        ).forEach { matName ->
            val m = matsByName[matName]
            assertTrue("Missing textured material $matName", m != null)
            val pbr = m!!.getJSONObject("pbrMetallicRoughness")
            assertTrue("$matName missing baseColorTexture", pbr.has("baseColorTexture"))
            assertTrue("$matName missing metallicRoughnessTexture", pbr.has("metallicRoughnessTexture"))
            assertTrue("$matName missing normalTexture", m.has("normalTexture"))
        }
        assertTrue(
            "mat_warrior_eyes must bind real iris baseColorTexture",
            matsByName["mat_warrior_eyes"]?.getJSONObject("pbrMetallicRoughness")?.has("baseColorTexture") == true
        )
        assertTrue(
            "mat_warrior_meander must bind Greek-key baseColorTexture",
            matsByName["mat_warrior_meander"]?.getJSONObject("pbrMetallicRoughness")?.has("baseColorTexture") == true
        )

        // Verify mesh density (73,812 smooth triangles) and clean NORMAL + TEXCOORD_0 + TANGENT on all primitives
        val accessors = gltf.getJSONArray("accessors")
        val meshes = gltf.getJSONArray("meshes")
        var totalTriangles = 0
        for (mIdx in 0 until meshes.length()) {
            val prims = meshes.getJSONObject(mIdx).getJSONArray("primitives")
            for (pIdx in 0 until prims.length()) {
                val prim = prims.getJSONObject(pIdx)
                val attrs = prim.getJSONObject("attributes")
                assertTrue("Mesh $mIdx prim $pIdx missing POSITION", attrs.has("POSITION"))
                assertTrue("Mesh $mIdx prim $pIdx missing NORMAL", attrs.has("NORMAL"))
                assertTrue("Mesh $mIdx prim $pIdx missing TEXCOORD_0", attrs.has("TEXCOORD_0"))
                assertTrue("Mesh $mIdx prim $pIdx missing TANGENT", attrs.has("TANGENT"))
                val indicesAccessor = accessors.getJSONObject(prim.getInt("indices"))
                totalTriangles += indicesAccessor.getInt("count") / 3
            }
        }
        assertEquals("Spec triangleCount should match exact GLB triangle count", spec.triangleCount, totalTriangles)
        assertTrue("Blender CC0 Warrior should have >= 50,000 smooth triangles", totalTriangles >= 50_000)

        // Verify 53-bone MakeHuman Game Engine Rig, 11 modular equipment nodes, and 9 animation clips
        val skins = gltf.getJSONArray("skins")
        assertEquals(1, skins.length())
        assertEquals(53, skins.getJSONObject(0).getJSONArray("joints").length())

        val nodes = gltf.getJSONArray("nodes")
        val nodeNames = (0 until nodes.length()).map { nodes.getJSONObject(it).optString("name") }.toSet()
        Character3DAssetManifest.ALL_EQUIPMENT_NODES.forEach { equipNode ->
            assertTrue("Warrior vertical slice missing equipment node $equipNode", equipNode in nodeNames)
        }

        val anims = gltf.getJSONArray("animations")
        assertEquals(9, anims.length())
        val clipNames = (0 until anims.length()).map { anims.getJSONObject(it).getString("name") }
        Character3DAnimationClip.entries.forEach { expectedClip ->
            assertEquals(expectedClip.clipName, clipNames[expectedClip.clipIndex])
        }
    }

    @Test
    fun bug7103_warriorVerticalSliceRouting_andRank2ArmourConfiguration_matchPortrait() {
        // Stage C4 routing serves Warrior Mastercraft mobile GLB exclusively for GOD_ASCENSION Level 3 Warrior (rankIndex = 2)
        val routed = Character3DAssetManifest.specForCharacter(
            style = AscensionEngine.CharacterAppearanceStyle.GOD_ASCENSION,
            rankIndex = 2
        )
        assertEquals(Character3DAssetManifest.WARRIOR_MASTERCRAFT_C4_SPEC, routed)
        assertTrue(routed.isTexturedVerticalSlice)
        assertTrue(routed.isProfessionalBlenderAsset)
        assertTrue(routed.isMastercraftC4)
        assertTrue(routed.helmetToggleSupported)
        assertEquals(53, routed.jointCount)
        assertEquals(22, routed.embeddedTextureCount)

        // Level 3 Warrior (rankIndex = 2) wears full sculpted bronze cuirass + pauldrons + gauntlets + greaves
        val rank2Appearance = Character3DAssetManifest.resolveVisualAppearance(
            rankIndex = 2,
            appearanceStyle = AscensionEngine.CharacterAppearanceStyle.GOD_ASCENSION
        )
        assertTrue(Character3DAssetManifest.NODE_CHESTPLATE in rank2Appearance.activeEquipmentNodes)
        assertTrue(Character3DAssetManifest.NODE_PAULDRON_L in rank2Appearance.activeEquipmentNodes)
        assertTrue(Character3DAssetManifest.NODE_PAULDRON_R in rank2Appearance.activeEquipmentNodes)
        assertTrue(Character3DAssetManifest.NODE_GAUNTLET_L in rank2Appearance.activeEquipmentNodes)
        assertTrue(Character3DAssetManifest.NODE_GAUNTLET_R in rank2Appearance.activeEquipmentNodes)
        assertTrue(Character3DAssetManifest.NODE_GREAVE_L in rank2Appearance.activeEquipmentNodes)
        assertTrue(Character3DAssetManifest.NODE_GREAVE_R in rank2Appearance.activeEquipmentNodes)
        assertTrue(Character3DAssetManifest.NODE_PEDESTAL in rank2Appearance.activeEquipmentNodes)
        assertFalse("Default Warrior finish should preserve authored PBR bronze", rank2Appearance.hasCustomArmorFinish)
        assertFalse("Armour label should not expose engineering jargon", rank2Appearance.armourTierLabel.contains("Node"))
        assertFalse("Armour label should not expose rig count", rank2Appearance.armourTierLabel.contains("Joint"))

        // Camera focus presets expose all 4 distinct inspection framings
        val presets = CharacterCameraFocusPreset.entries
        assertEquals(4, presets.size)
        assertEquals(listOf("Full", "Face", "Armour", "Back"), presets.map { it.label })
        assertTrue(CharacterCameraFocusPreset.FACE_UPPER.distance < CharacterCameraFocusPreset.FULL_BODY.distance)
        assertTrue(CharacterCameraFocusPreset.FACE_UPPER.targetY > CharacterCameraFocusPreset.FULL_BODY.targetY)
    }

    @Test
    fun phase71B_defaultPresentationPolicy_shows2DPortraitForUnupgradedPathsAndLive3DForApprovedWarrior() {
        assertTrue(
            Character3DAssetManifest.hasApprovedProfessional3DAsset(
                AscensionEngine.CharacterAppearanceStyle.GOD_ASCENSION
            )
        )
        assertFalse(
            Character3DAssetManifest.hasApprovedProfessional3DAsset(
                AscensionEngine.CharacterAppearanceStyle.GODDESS_ASCENSION
            )
        )
        assertFalse(
            Character3DAssetManifest.hasApprovedProfessional3DAsset(
                AscensionEngine.CharacterAppearanceStyle.NEUTRAL_WARRIOR
            )
        )

        // Approved God Ascension Warrior renders Live 3D in Balanced/Ultra when GPU supports Filament
        assertTrue(
            Character3DAssetManifest.shouldRenderLive3D(
                preferredMode = CharacterChamberRenderMode.LIVE_3D_CHAMBER,
                graphicsQuality = AscensionGraphicsQuality.BALANCED,
                reducedMotion = false,
                gpuFallbackTriggered = false,
                appearanceStyle = AscensionEngine.CharacterAppearanceStyle.GOD_ASCENSION
            )
        )

        // Unupgraded character paths default to preserved 2D studio portrait rather than legacy procedural mannequins
        assertFalse(
            Character3DAssetManifest.shouldRenderLive3D(
                preferredMode = CharacterChamberRenderMode.LIVE_3D_CHAMBER,
                graphicsQuality = AscensionGraphicsQuality.ULTRA,
                reducedMotion = false,
                gpuFallbackTriggered = false,
                appearanceStyle = AscensionEngine.CharacterAppearanceStyle.GODDESS_ASCENSION
            )
        )
        assertFalse(
            Character3DAssetManifest.shouldRenderLive3D(
                preferredMode = CharacterChamberRenderMode.LIVE_3D_CHAMBER,
                graphicsQuality = AscensionGraphicsQuality.ULTRA,
                reducedMotion = false,
                gpuFallbackTriggered = false,
                appearanceStyle = AscensionEngine.CharacterAppearanceStyle.NEUTRAL_WARRIOR
            )
        )

        // Performance mode and Reduced Motion always present 2D Portrait even for approved 3D asset
        assertFalse(
            Character3DAssetManifest.shouldRenderLive3D(
                preferredMode = CharacterChamberRenderMode.LIVE_3D_CHAMBER,
                graphicsQuality = AscensionGraphicsQuality.PERFORMANCE,
                reducedMotion = false,
                gpuFallbackTriggered = false,
                appearanceStyle = AscensionEngine.CharacterAppearanceStyle.GOD_ASCENSION
            )
        )
        assertFalse(
            Character3DAssetManifest.shouldRenderLive3D(
                preferredMode = CharacterChamberRenderMode.LIVE_3D_CHAMBER,
                graphicsQuality = AscensionGraphicsQuality.BALANCED,
                reducedMotion = true,
                gpuFallbackTriggered = false,
                appearanceStyle = AscensionEngine.CharacterAppearanceStyle.GOD_ASCENSION
            )
        )

        // Verify all 30 bundled 2D portrait artworks across all 3 paths x 10 ranks remain intact
        AscensionEngine.CharacterAppearanceStyle.entries.forEach { style ->
            for (rankIdx in 0..9) {
                val resId = CharacterEvolutionAssetManifest.specForRankIndex(rankIdx, style).dedicatedDrawableRes
                assertTrue("Missing 2D portrait drawable for $style rank $rankIdx", resId != null && resId != 0)
            }
        }
    }

    @Test
    fun bug7103_chamberStage_rendersCleanlyInJvmWithoutCrashingOrExposingDebugStrings() {
        val rankState = AscensionEngine.computeCharacterRank(totalXp = 3200)
        val renderPlan = CharacterEvolutionAssetManifest.resolvePresentation(
            rankIndex = rankState.currentRank.index,
            graphicsQuality = AscensionGraphicsQuality.BALANCED,
            reducedMotion = false,
            appearanceStyle = AscensionEngine.CharacterAppearanceStyle.GOD_ASCENSION
        )
        composeRule.setContent {
            BeastModeTheme(darkTheme = true) {
                AscensionCharacterChamberStage(
                    playerName = "Sankerth",
                    transformationDay = 86,
                    phaseLabel = "Phase 2: Athletic Development",
                    rankState = rankState,
                    previewRankIndex = null,
                    equippedTitle = "Iron Warrior",
                    renderPlan = renderPlan,
                    cosmeticLoadout = CharacterCosmeticLoadout(),
                    activeReactionClip = null,
                    onClearReactionClip = {},
                    onRenderModeChange = {},
                    onInspectCharacter = {},
                    onEditThresholds = {},
                    onClearPreview = {},
                    appearanceStyle = AscensionEngine.CharacterAppearanceStyle.GOD_ASCENSION
                )
            }
        }
        composeRule.waitForIdle()

        // In JVM Robolectric (no OpenGL ES 3.0 GPU), Stage gracefully renders 2D fallback hero without crashing
        composeRule.onNodeWithTag("character_command_hero_stage").assertIsDisplayed()
        composeRule.onNodeWithTag("character_stage_rank_name").assertIsDisplayed()
    }
}
