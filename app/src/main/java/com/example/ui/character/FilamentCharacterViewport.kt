package com.example.ui.character

import android.content.Context
import android.os.Looper
import android.view.Choreographer
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.theme.AscensionGraphicsQuality
import com.example.ui.three_d.Active3DSessionHandle
import com.example.ui.three_d.Ascension3DCrashGuard
import com.example.ui.three_d.Ascension3DDiagnostics
import com.example.ui.three_d.Ascension3DSessionCoordinator
import com.example.ui.three_d.AssetLoadRequestDecision
import com.example.ui.three_d.Exercise3DAssetCache
import com.example.ui.three_d.OrbitCameraState
import com.example.ui.three_d.RendererLifecycleController
import com.example.ui.three_d.computeOrbitCameraPosition
import com.example.ui.three_d.frameIntervalNanosForTier
import com.google.android.filament.*
import com.google.android.filament.android.DisplayHelper
import com.google.android.filament.android.UiHelper
import com.google.android.filament.gltfio.AssetLoader
import com.google.android.filament.gltfio.FilamentAsset
import com.google.android.filament.gltfio.MaterialProvider
import com.google.android.filament.gltfio.ResourceLoader
import com.google.android.filament.gltfio.UbershaderProvider
import kotlinx.coroutines.CancellationException
import java.nio.ByteBuffer
import kotlin.math.max

sealed interface Character3DRenderState {
    data object Loading : Character3DRenderState
    data class Ready(val spec: Character3DPathSpec) : Character3DRenderState
    data class Fallback2D(val reason: String) : Character3DRenderState
}

/**
 * Self-contained, single-owner Google Filament 1.56.0 character chamber session.
 *
 * Reuses [Ascension3DSessionCoordinator], [RendererLifecycleController], [Exercise3DAssetCache],
 * and [Ascension3DCrashGuard] so it NEVER competes with exercise 3D viewports, pauses immediately
 * on `ON_PAUSE`/`ON_STOP`, and destroys native GPU resources deterministically on `onDispose`.
 *
 * Supports:
 * - Real-time 9-clip skeletal playback (looping idles + one-shot reaction/celebration clips that
 *   smoothly return to the user's selected idle clip upon completion).
 * - Live modular bone-parented equipment visibility across all 10 ranks and equipped cosmetics
 *   with zero GLB reload.
 * - Live Filament PBR material updates (`mat_armor_primary`, `mat_armor_accent`, `mat_cape`,
 *   `mat_aura`, `mat_pedestal_ring`).
 * - 360° touch drag orbit, vertical tilt, and pinch zoom.
 */
internal class AscensionCharacterFilamentSession(
    private val appContext: Context,
    private val textureView: TextureView,
    override val sessionId: String,
    private val initialAssetId: String,
    private val onSessionError: (String) -> Unit,
    private val onOneShotClipCompleted: (Character3DAnimationClip) -> Unit
) : Active3DSessionHandle {

    val lifecycle = RendererLifecycleController(sessionId)

    private var engine: Engine? = null
    private var renderer: Renderer? = null
    private var scene: Scene? = null
    private var view: View? = null
    private var camera: Camera? = null
    private var cameraEntity: Int = 0
    private var swapChain: SwapChain? = null
    private var uiHelper: UiHelper? = null
    private var displayHelper: DisplayHelper? = null

    private var materialProvider: MaterialProvider? = null
    private var assetLoader: AssetLoader? = null
    private var resourceLoader: ResourceLoader? = null
    private var activeAsset: FilamentAsset? = null
    private var sanctuaryAsset: FilamentAsset? = null
    private var activeSpec: Character3DPathSpec? = null
    private var assetClipNames: List<String> = emptyList()

    private var skybox: Skybox? = null
    private var indirectLight: IndirectLight? = null
    private var colorGrading: ColorGrading? = null
    private var lightEntities: IntArray = intArrayOf()

    private var isFrameLoopScheduled: Boolean = false
    private var animTimeSec: Float = 0f
    private var lastRenderNanos: Long = 0L

    // Cached original local transforms for modular equipment nodes so toggling visibility is 100% lossless
    private val originalEquipmentTransforms = HashMap<String, FloatArray>()

    // Reactive UI controls updated on Main thread
    var cameraState: OrbitCameraState = DEFAULT_CHARACTER_CAMERA
    var cameraTargetY: Double = CharacterCameraFocusPreset.FULL_BODY.targetY
    var isPlaying: Boolean = true
    var activeClip: Character3DAnimationClip = Character3DAnimationClip.IDLE_BREATHING
    var idleReturnClip: Character3DAnimationClip = Character3DAnimationClip.IDLE_BREATHING
    var graphicsQuality: AscensionGraphicsQuality = AscensionGraphicsQuality.BALANCED
    var visualAppearance: Character3DVisualAppearance? = null

    private val choreographer: Choreographer = Choreographer.getInstance()

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            isFrameLoopScheduled = false
            if (!lifecycle.canScheduleFrame()) return
            scheduleNextFrameIfAllowed()

            val intervalNanos = frameIntervalNanosForTier(graphicsQuality)
            if (lastRenderNanos != 0L && (frameTimeNanos - lastRenderNanos) < intervalNanos) {
                return
            }
            val dtSec = if (lastRenderNanos == 0L) 0f
            else ((frameTimeNanos - lastRenderNanos) / 1_000_000_000.0f).coerceIn(0f, 0.1f)
            lastRenderNanos = frameTimeNanos

            renderSingleFrame(frameTimeNanos, dtSec)
        }
    }

    fun initialize(): Boolean {
        check(Looper.myLooper() == Looper.getMainLooper()) {
            "AscensionCharacterFilamentSession must initialize on Main thread"
        }
        if (!lifecycle.beginInitialize()) return false

        Ascension3DSessionCoordinator.registerActiveSession(this)
        Ascension3DCrashGuard.markNativeSessionActive(appContext, initialAssetId)

        return try {
            val eng = Engine.create()
            engine = eng
            val rend = eng.createRenderer()
            renderer = rend
            val scn = eng.createScene()
            scene = scn
            val vw = eng.createView()
            view = vw

            val camEnt = EntityManager.get().create()
            cameraEntity = camEnt
            val cam = eng.createCamera(camEnt).apply {
                setExposure(16.0f, 1.0f / 125.0f, 100.0f)
                setProjection(CHAMBER_VERTICAL_FOV_DEG, 3.0 / 4.0, 0.05, 40.0, Camera.Fov.VERTICAL)
            }
            camera = cam
            vw.scene = scn
            vw.camera = cam

            val matProv = UbershaderProvider(eng)
            materialProvider = matProv
            assetLoader = AssetLoader(eng, matProv, EntityManager.get())
            resourceLoader = ResourceLoader(eng, true)

            configureSanctuaryLighting(eng, scn, vw)

            val dispHelper = DisplayHelper(appContext)
            displayHelper = dispHelper

            val helper = UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK)
            helper.renderCallback = object : UiHelper.RendererCallback {
                override fun onNativeWindowChanged(surface: Surface) {
                    if (lifecycle.isDisposingOrDisposed) return
                    val currentEng = engine ?: return
                    val currentRend = renderer ?: return
                    swapChain?.let { oldSc ->
                        swapChain = null
                        currentEng.destroySwapChain(oldSc)
                        currentEng.flushAndWait()
                    }
                    swapChain = currentEng.createSwapChain(surface)
                    textureView.display?.let { display ->
                        displayHelper?.attach(currentRend, display)
                    }
                    lifecycle.onSurfaceAttached()
                    scheduleNextFrameIfAllowed()
                }

                override fun onDetachedFromSurface() {
                    cancelFrameLoop()
                    displayHelper?.detach()
                    val currentEng = engine
                    val currentSc = swapChain
                    swapChain = null
                    if (currentEng != null && currentSc != null) {
                        currentEng.destroySwapChain(currentSc)
                        currentEng.flushAndWait()
                    }
                    lifecycle.onSurfaceDetached()
                }

                override fun onResized(width: Int, height: Int) {
                    if (width <= 0 || height <= 0 || lifecycle.isDisposingOrDisposed) return
                    view?.viewport = Viewport(0, 0, width, height)
                    val aspect = width.toDouble() / height.toDouble()
                    val adaptiveFov = when {
                        aspect < 0.65 -> 39.0
                        aspect > 1.25 -> 33.0
                        else -> CHAMBER_VERTICAL_FOV_DEG
                    }
                    camera?.setProjection(adaptiveFov, aspect, 0.05, 45.0, Camera.Fov.VERTICAL)
                    engine?.let { synchronizePendingFrames(it) }
                }
            }
            uiHelper = helper
            helper.attachTo(textureView)

            lifecycle.completeInitialize(surfaceAlreadyAttached = swapChain != null)
            scheduleNextFrameIfAllowed()
            true
        } catch (t: Throwable) {
            val msg = t.message ?: t.javaClass.simpleName
            Ascension3DDiagnostics.logError(sessionId, "Character Filament init failed: $msg", t)
            lifecycle.onError(msg)
            disposeSynchronously()
            onSessionError(msg)
            false
        }
    }

    fun selectClip(clip: Character3DAnimationClip, restartClock: Boolean = true) {
        activeClip = clip
        if (restartClock) {
            animTimeSec = 0f
        }
    }

    fun applyVisualAppearanceNow(appearance: Character3DVisualAppearance) {
        visualAppearance = appearance
        if (lifecycle.isDisposingOrDisposed) return
        val eng = engine ?: return
        val asset = activeAsset ?: return
        applyModularEquipmentVisibility(eng, asset, appearance)
        applyHelmetVisibility(eng, asset, appearance.helmetEnabled)
        applyCharacterPbrPalette(asset, appearance)
    }

    fun onActivityPaused() {
        cancelFrameLoop()
        if (lifecycle.onSuspend()) {
            Ascension3DCrashGuard.markNativeSessionInactive(appContext)
        }
    }

    fun onActivityResumed() {
        if (lifecycle.onResume()) {
            Ascension3DCrashGuard.markNativeSessionActive(appContext, activeSpec?.assetId ?: initialAssetId)
            lastRenderNanos = 0L
            scheduleNextFrameIfAllowed()
        }
    }

    fun attachGlbIfCurrent(
        spec: Character3DPathSpec,
        bytes: ByteArray,
        sanctuaryBytes: ByteArray?,
        loadToken: Long
    ): Result<Character3DPathSpec> {
        check(Looper.myLooper() == Looper.getMainLooper()) {
            "attachGlbIfCurrent must execute on Main thread"
        }
        if (!lifecycle.isTokenCurrent(loadToken)) {
            return Result.failure(IllegalStateException("Stale character load token rejected"))
        }
        val eng = engine ?: return Result.failure(IllegalStateException("Engine unavailable"))
        val scn = scene ?: return Result.failure(IllegalStateException("Scene unavailable"))
        val loader = assetLoader ?: return Result.failure(IllegalStateException("AssetLoader unavailable"))
        val resLoader = resourceLoader ?: return Result.failure(IllegalStateException("ResourceLoader unavailable"))

        var createdAsset: FilamentAsset? = null
        var createdSanctuary: FilamentAsset? = null
        return runCatching {
            val attachStartNanos = System.nanoTime()
            destroyActiveAssetOnly()

            val directBuf = ByteBuffer.allocateDirect(bytes.size).apply {
                put(bytes)
                rewind()
            }
            val asset = loader.createAsset(directBuf)
                ?: error("Filament failed to parse character glTF binary ${spec.assetPath}")
            createdAsset = asset

            resLoader.loadResources(asset)
            asset.releaseSourceData()
            scn.addEntities(asset.entities)

            if (sanctuaryBytes != null) {
                val sanctuaryBuf = ByteBuffer.allocateDirect(sanctuaryBytes.size).apply {
                    put(sanctuaryBytes)
                    rewind()
                }
                val sAsset = loader.createAsset(sanctuaryBuf)
                if (sAsset != null) {
                    createdSanctuary = sAsset
                    resLoader.loadResources(sAsset)
                    sAsset.releaseSourceData()
                    scn.addEntities(sAsset.entities)
                }
            }

            if (!lifecycle.onAssetAttached(spec.assetPath, loadToken)) {
                error("Character load superseded before commit")
            }

            activeAsset = asset
            sanctuaryAsset = createdSanctuary
            activeSpec = spec
            createdAsset = null
            createdSanctuary = null
            animTimeSec = 0f

            cacheOriginalEquipmentTransforms(eng, asset)
            normalizeCharacterAndSanctuaryToChamber(eng, spec, asset, sanctuaryAsset)
            configureShadowReceiversAndCasters(eng, asset, sanctuaryAsset, visualAppearance?.helmetEnabled ?: true)

            val animator = asset.instance.animator
            assetClipNames = (0 until animator.animationCount).map { idx ->
                runCatching { animator.getAnimationName(idx).orEmpty() }.getOrDefault("")
            }
            if (animator.animationCount > 0) {
                val safeIdx = activeClip.resolveIndexForAsset(assetClipNames)
                animator.applyAnimation(safeIdx, 0f)
                animator.updateBoneMatrices()
            }

            visualAppearance?.let { appearance ->
                applyModularEquipmentVisibility(eng, asset, appearance)
                applyHelmetVisibility(eng, asset, appearance.helmetEnabled)
                applyCharacterPbrPalette(asset, appearance)
            }
            updateOrbitCamera()
            scheduleNextFrameIfAllowed()
            val attachMs = (System.nanoTime() - attachStartNanos) / 1_000_000.0
            Ascension3DDiagnostics.logLifecycle(
                sessionId,
                "Attached ${spec.assetId} (${bytes.size / 1024} KiB + sanctuary=${sanctuaryBytes?.size ?: 0} B) in ${"%.1f".format(attachMs)} ms"
            )
            spec
        }.onFailure { err ->
            createdAsset?.let { orphan ->
                runCatching { scn.removeEntities(orphan.entities) }
                runCatching { loader.destroyAsset(orphan) }
            }
            createdSanctuary?.let { orphanSanctuary ->
                runCatching { scn.removeEntities(orphanSanctuary.entities) }
                runCatching { loader.destroyAsset(orphanSanctuary) }
            }
            runCatching { resLoader.asyncCancelLoad() }
            runCatching { resLoader.evictResourceData() }
            Ascension3DDiagnostics.logError(sessionId, "Failed attaching character GLB ${spec.assetPath}", err)
        }
    }

    private fun renderSingleFrame(frameTimeNanos: Long, dtSec: Float) {
        if (!lifecycle.beginRenderFrame()) return
        val helper = uiHelper ?: return
        val sc = swapChain ?: return
        val rend = renderer ?: return
        val vw = view ?: return
        if (!helper.isReadyToRender) return

        try {
            val asset = activeAsset
            val eng = engine
            if (asset != null && eng != null) {
                val animator = asset.instance.animator
                if (animator.animationCount > 0) {
                    val clipIdx = activeClip.resolveIndexForAsset(assetClipNames)
                    val clipDur = animator.getAnimationDuration(clipIdx).takeIf { it > 0.05f }
                        ?: activeClip.durationSec
                    if (isPlaying) {
                        animTimeSec += dtSec
                        if (animTimeSec >= clipDur) {
                            if (activeClip.isLooping) {
                                animTimeSec %= clipDur
                            } else {
                                val finished = activeClip
                                activeClip = idleReturnClip
                                animTimeSec = 0f
                                onOneShotClipCompleted(finished)
                            }
                        }
                    }
                    val activeIdx = activeClip.resolveIndexForAsset(assetClipNames)
                    animator.applyAnimation(activeIdx, animTimeSec)
                    animator.updateBoneMatrices()
                }
                visualAppearance?.let { appearance ->
                    applyModularEquipmentVisibility(eng, asset, appearance)
                    applyHelmetVisibility(eng, asset, appearance.helmetEnabled)
                }
            }
            updateOrbitCamera()
            if (rend.beginFrame(sc, frameTimeNanos)) {
                rend.render(vw)
                rend.endFrame()
            }
        } catch (t: Throwable) {
            val msg = t.message ?: t.javaClass.simpleName
            Ascension3DDiagnostics.logError(sessionId, "Character render frame error: $msg", t)
            cancelFrameLoop()
            lifecycle.onError(msg)
            onSessionError(msg)
        }
    }

    private fun cacheOriginalEquipmentTransforms(eng: Engine, asset: FilamentAsset) {
        originalEquipmentTransforms.clear()
        val tm = eng.transformManager
        for (nodeName in Character3DAssetManifest.ALL_EQUIPMENT_NODES) {
            val entity = asset.getFirstEntityByName(nodeName)
            if (entity == 0) continue
            val inst = tm.getInstance(entity)
            if (inst == 0) continue
            val mat = FloatArray(16)
            tm.getTransform(inst, mat)
            originalEquipmentTransforms[nodeName] = mat
        }
    }

    private fun applyModularEquipmentVisibility(
        eng: Engine,
        asset: FilamentAsset,
        appearance: Character3DVisualAppearance
    ) {
        val tm = eng.transformManager
        val hiddenScale = 0.0001f
        for (nodeName in Character3DAssetManifest.ALL_EQUIPMENT_NODES) {
            val entity = asset.getFirstEntityByName(nodeName)
            if (entity == 0) continue
            val inst = tm.getInstance(entity)
            if (inst == 0) continue
            val base = originalEquipmentTransforms[nodeName] ?: continue
            val visible = nodeName in appearance.activeEquipmentNodes
            if (visible) {
                tm.setTransform(inst, base)
            } else {
                val hiddenMat = base.copyOf()
                // Scale basis columns down to near-zero while preserving parent translation
                for (col in 0..2) {
                    val o = col * 4
                    hiddenMat[o] *= hiddenScale
                    hiddenMat[o + 1] *= hiddenScale
                    hiddenMat[o + 2] *= hiddenScale
                }
                tm.setTransform(inst, hiddenMat)
            }
        }
    }

    private fun applyHelmetVisibility(
        eng: Engine,
        asset: FilamentAsset,
        helmetEnabled: Boolean
    ) {
        if (activeSpec?.helmetToggleSupported != true) return
        val rm = eng.renderableManager
        val layerMask = if (helmetEnabled) 0x01 else 0x00
        for (nodeName in Character3DAssetManifest.HELMET_MESH_NODES) {
            val entity = asset.getFirstEntityByName(nodeName)
            if (entity == 0) continue
            val inst = rm.getInstance(entity)
            if (inst != 0) {
                rm.setLayerMask(inst, 0xFF, layerMask)
                rm.setCastShadows(inst, helmetEnabled)
                rm.setReceiveShadows(inst, helmetEnabled)
            }
        }
    }

    private fun configureShadowReceiversAndCasters(
        eng: Engine,
        characterAsset: FilamentAsset,
        sanctuary: FilamentAsset?,
        helmetEnabled: Boolean
    ) {
        val rm = eng.renderableManager
        val helmetEntities = Character3DAssetManifest.HELMET_MESH_NODES
            .mapNotNull { characterAsset.getFirstEntityByName(it).takeIf { id -> id != 0 } }
            .toSet()

        characterAsset.entities.forEach { entity ->
            val inst = rm.getInstance(entity)
            if (inst != 0) {
                val isHelmet = entity in helmetEntities
                val active = !isHelmet || helmetEnabled
                rm.setCastShadows(inst, active)
                rm.setReceiveShadows(inst, active)
            }
        }

        sanctuary?.entities?.forEach { entity ->
            val inst = rm.getInstance(entity)
            if (inst != 0) {
                rm.setReceiveShadows(inst, true)
                val name = runCatching { sanctuary.getName(entity) }.getOrNull().orEmpty()
                rm.setCastShadows(inst, name.contains("Column") || name.contains("Pedestal"))
            }
        }
    }

    private fun applyCharacterPbrPalette(
        asset: FilamentAsset,
        appearance: Character3DVisualAppearance
    ) {
        // Stage C4 Mastercraft GLB carries dedicated authored PNG PBR maps (Mat_ObsidianSteel,
        // Mat_AntiqueBronze, Mat_WarriorSkin, etc.) — leave 100% intact with zero factor overrides.
        if (activeSpec?.isMastercraftC4 == true) return
        val isTexturedSlice = activeSpec?.isTexturedVerticalSlice == true
        val preserveAuthoredBronze = isTexturedSlice && !appearance.hasCustomArmorFinish && appearance.rankIndex == 2
        val materials = asset.instance.materialInstances
        for (mat in materials) {
            runCatching {
                when (mat.name) {
                    "mat_cuirass_primary", "mat_armor_primary" -> {
                        if (preserveAuthoredBronze) {
                            mat.setParameter("baseColorFactor", 1.0f, 1.0f, 1.0f, 1.0f)
                            mat.setParameter("metallicFactor", 1.0f)
                            mat.setParameter("roughnessFactor", 1.0f)
                        } else {
                            val c = appearance.armorPrimaryRgb
                            val lift = if (isTexturedSlice) 1.35f else 1.0f
                            mat.setParameter(
                                "baseColorFactor",
                                (c[0] * lift).coerceIn(0.18f, 1.15f),
                                (c[1] * lift).coerceIn(0.18f, 1.15f),
                                (c[2] * lift).coerceIn(0.18f, 1.15f),
                                1.0f
                            )
                            mat.setParameter("metallicFactor", if (isTexturedSlice) 1.0f else appearance.armorMetallic)
                            mat.setParameter("roughnessFactor", if (isTexturedSlice) 1.0f else appearance.armorRoughness)
                        }
                    }
                    "mat_armor_accent" -> {
                        if (preserveAuthoredBronze) {
                            mat.setParameter("baseColorFactor", 1.0f, 1.0f, 1.0f, 1.0f)
                            mat.setParameter("metallicFactor", 1.0f)
                            mat.setParameter("roughnessFactor", 1.0f)
                        } else {
                            val c = appearance.armorAccentRgb
                            mat.setParameter("baseColorFactor", c[0], c[1], c[2], 1.0f)
                            mat.setParameter("metallicFactor", 0.90f)
                            mat.setParameter("roughnessFactor", 0.24f)
                        }
                    }
                    "mat_cape" -> {
                        if (isTexturedSlice && appearance.rankIndex == 2) {
                            mat.setParameter("baseColorFactor", 1.0f, 1.0f, 1.0f, 1.0f)
                        } else {
                            val c = appearance.capeRgb
                            mat.setParameter("baseColorFactor", c[0], c[1], c[2], 1.0f)
                        }
                    }
                    "mat_aura" -> {
                        val c = appearance.auraRgb
                        val e = appearance.auraEmissiveRgb
                        mat.setParameter("baseColorFactor", c[0], c[1], c[2], 1.0f)
                        mat.setParameter("emissiveFactor", e[0], e[1], e[2])
                    }
                    "mat_pedestal_ring" -> {
                        val c = appearance.pedestalRingRgb
                        mat.setParameter("baseColorFactor", c[0], c[1], c[2], 1.0f)
                        mat.setParameter("emissiveFactor", c[0] * 0.28f, c[1] * 0.28f, c[2] * 0.28f)
                    }
                }
            }
        }
    }

    private fun normalizeCharacterAndSanctuaryToChamber(
        eng: Engine,
        spec: Character3DPathSpec,
        asset: FilamentAsset,
        sanctuary: FilamentAsset?
    ) {
        val tm = eng.transformManager
        val matrix = if (spec.isMastercraftC4) {
            // Fixed world-to-chamber normalization derived from Stage C3.2B calibrated meters:
            // boots rest at GLB y = 0.000 (Sanctuary pedestal top = 0.000), face ~ 1.66, crest ~ 1.98.
            // Scaling by 0.88 and shifting -0.82 keeps pedestal + full crest balanced even during helmet toggle.
            val s = 0.88f
            floatArrayOf(
                s, 0f, 0f, 0f,
                0f, s, 0f, 0f,
                0f, 0f, s, 0f,
                0f, -0.82f, -0.04f, 1f
            )
        } else {
            val box = asset.boundingBox
            val c = box.center
            val h = box.halfExtent
            val maxHalf = max(max(h[0], h[1]), h[2]).coerceAtLeast(0.20f)
            val scale = (1.92f / (maxHalf * 2.0f)).coerceIn(0.60f, 1.85f)
            floatArrayOf(
                scale, 0f, 0f, 0f,
                0f, scale, 0f, 0f,
                0f, 0f, scale, 0f,
                -c[0] * scale, -c[1] * scale + 0.06f, -c[2] * scale, 1f
            )
        }

        val rootInstance = tm.getInstance(asset.root)
        if (rootInstance != 0) {
            tm.setTransform(rootInstance, matrix)
        }
        sanctuary?.let { sAsset ->
            val sRoot = tm.getInstance(sAsset.root)
            if (sRoot != 0) {
                tm.setTransform(sRoot, matrix)
            }
        }
    }

    private fun updateOrbitCamera() {
        val cam = camera ?: return
        val eye = computeOrbitCameraPosition(cameraState)
        val targetY = cameraTargetY
        cam.lookAt(
            eye.x, eye.y + targetY, eye.z,
            0.0, targetY, 0.0,
            0.0, 1.0, 0.0
        )
    }

    private fun configureSanctuaryLighting(eng: Engine, scn: Scene, vw: View) {
        runCatching {
            vw.setVisibleLayers(0xFF, 0x01)
            vw.setShadowingEnabled(true)
            vw.setShadowType(View.ShadowType.PCF)
        }

        // Phase 7.1B/C4: Deep Obsidian Sanctuary Chamber atmosphere with filmic ACES tone mapping
        runCatching {
            val cg = ColorGrading.Builder()
                .toneMapping(ColorGrading.ToneMapping.ACES_LEGACY)
                .contrast(1.06f)
                .saturation(1.03f)
                .build(eng)
            vw.colorGrading = cg
            colorGrading = cg
        }

        val sb = Skybox.Builder()
            .color(0.016f, 0.018f, 0.026f, 1.0f)
            .build(eng)
        scn.skybox = sb
        skybox = sb

        // Warm-obsidian sanctuary IBL so satin antique bronze, obsidian steel, and oiled leather separate cleanly
        val ibl = IndirectLight.Builder()
            .irradiance(1, floatArrayOf(0.84f, 0.77f, 0.70f))
            .intensity(28_000f)
            .build(eng)
        scn.indirectLight = ibl
        indirectLight = ibl

        // Warm golden sanctuary key light with Filament PCF directional shadow map for pedestal & floor grounding
        val key = EntityManager.get().create()
        val keyShadowOpts = LightManager.ShadowOptions().apply {
            mapSize = if (graphicsQuality == AscensionGraphicsQuality.ULTRA) 1024 else 512
            shadowCascades = 1
            shadowFarHint = 10.0f
            stable = true
        }
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(1.0f, 0.88f, 0.68f)
            .intensity(126_000f)
            .direction(-0.34f, -0.66f, -0.67f)
            .castShadows(true)
            .shadowOptions(keyShadowOpts)
            .build(eng, key)
        scn.addEntity(key)

        // Cool obsidian-steel rim light for heroic silhouette separation against dark chamber depth
        val rim = EntityManager.get().create()
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(0.62f, 0.82f, 1.0f)
            .intensity(72_000f)
            .direction(0.60f, -0.18f, 0.78f)
            .castShadows(false)
            .build(eng, rim)
        scn.addEntity(rim)

        // Controlled front-left fill so face, eyes, stubble, and embossed bronze filigree read cleanly
        val fill = EntityManager.get().create()
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(0.95f, 0.91f, 0.87f)
            .intensity(34_000f)
            .direction(0.30f, -0.14f, -0.94f)
            .castShadows(false)
            .build(eng, fill)
        scn.addEntity(fill)

        // Warm gilded sanctuary pedestal bounce (grounds laced boots & shin greaves onto bronze inlay)
        val bounce = EntityManager.get().create()
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(1.0f, 0.76f, 0.36f)
            .intensity(26_000f)
            .direction(-0.10f, 0.90f, -0.42f)
            .castShadows(false)
            .build(eng, bounce)
        scn.addEntity(bounce)

        lightEntities = intArrayOf(key, rim, fill, bounce)
    }

    private fun scheduleNextFrameIfAllowed() {
        if (isFrameLoopScheduled || !lifecycle.canScheduleFrame()) return
        isFrameLoopScheduled = true
        choreographer.postFrameCallback(frameCallback)
    }

    private fun cancelFrameLoop() {
        choreographer.removeFrameCallback(frameCallback)
        isFrameLoopScheduled = false
        lastRenderNanos = 0L
    }

    private fun destroyActiveAssetOnly() {
        val asset = activeAsset
        val sAsset = sanctuaryAsset
        activeAsset = null
        sanctuaryAsset = null
        activeSpec = null
        assetClipNames = emptyList()
        originalEquipmentTransforms.clear()
        lifecycle.clearAttachedAsset()
        if (asset != null) {
            runCatching { scene?.removeEntities(asset.entities) }
            runCatching { assetLoader?.destroyAsset(asset) }
        }
        if (sAsset != null) {
            runCatching { scene?.removeEntities(sAsset.entities) }
            runCatching { assetLoader?.destroyAsset(sAsset) }
        }
        runCatching { resourceLoader?.asyncCancelLoad() }
        runCatching { resourceLoader?.evictResourceData() }
    }

    override fun disposeSynchronously() {
        if (!lifecycle.beginDispose()) return
        cancelFrameLoop()

        runCatching { uiHelper?.detach() }
        uiHelper = null
        runCatching { displayHelper?.detach() }
        displayHelper = null

        val eng = engine
        if (eng != null) {
            swapChain?.let { sc ->
                swapChain = null
                runCatching { eng.destroySwapChain(sc) }
                runCatching { eng.flushAndWait() }
            }
            destroyActiveAssetOnly()
            runCatching { assetLoader?.destroy() }
            assetLoader = null
            runCatching { materialProvider?.destroyMaterials() }
            runCatching { materialProvider?.destroy() }
            materialProvider = null
            runCatching { resourceLoader?.destroy() }
            resourceLoader = null

            lightEntities.forEach { entity ->
                runCatching { scene?.removeEntity(entity) }
                runCatching { eng.destroyEntity(entity) }
                runCatching { EntityManager.get().destroy(entity) }
            }
            lightEntities = intArrayOf()

            skybox?.let { sb ->
                runCatching { scene?.skybox = null }
                runCatching { eng.destroySkybox(sb) }
            }
            skybox = null

            indirectLight?.let { ibl ->
                runCatching { scene?.indirectLight = null }
                runCatching { eng.destroyIndirectLight(ibl) }
            }
            indirectLight = null

            colorGrading?.let { cg ->
                runCatching { view?.colorGrading = null }
                runCatching { eng.destroyColorGrading(cg) }
            }
            colorGrading = null

            renderer?.let { r -> runCatching { eng.destroyRenderer(r) } }
            renderer = null
            view?.let { v -> runCatching { eng.destroyView(v) } }
            view = null
            scene?.let { s -> runCatching { eng.destroyScene(s) } }
            scene = null
            if (cameraEntity != 0) {
                runCatching { eng.destroyCameraComponent(cameraEntity) }
                runCatching { EntityManager.get().destroy(cameraEntity) }
                cameraEntity = 0
            }
            camera = null

            runCatching { eng.flushAndWait() }
            runCatching { eng.destroy() }
            engine = null
        }

        lifecycle.completeDispose()
        Ascension3DCrashGuard.markNativeSessionInactive(appContext)
        Ascension3DSessionCoordinator.releaseActiveSession(this)
    }

    private fun synchronizePendingFrames(eng: Engine) {
        runCatching {
            val fence = eng.createFence()
            fence.wait(Fence.Mode.FLUSH, Fence.WAIT_FOR_EVER)
            eng.destroyFence(fence)
        }
    }

    companion object {
        private const val CHAMBER_VERTICAL_FOV_DEG = 35.0
        val DEFAULT_CHARACTER_CAMERA = OrbitCameraState(
            yawDeg = CharacterCameraFocusPreset.FULL_BODY.yawDeg,
            pitchDeg = CharacterCameraFocusPreset.FULL_BODY.pitchDeg,
            distance = CharacterCameraFocusPreset.FULL_BODY.distance,
            activePreset = null
        )
    }
}

/**
 * Lifecycle-safe Jetpack Compose host for the Living 3D Ascension Character Chamber.
 */
@Composable
fun FilamentCharacterViewport(
    spec: Character3DPathSpec,
    visualAppearance: Character3DVisualAppearance,
    activeClip: Character3DAnimationClip,
    idleReturnClip: Character3DAnimationClip,
    clipReplayNonce: Int,
    graphicsQuality: AscensionGraphicsQuality,
    cameraState: OrbitCameraState,
    onCameraStateChange: (OrbitCameraState) -> Unit,
    onOneShotClipCompleted: (Character3DAnimationClip) -> Unit,
    onRenderStateChange: (Character3DRenderState) -> Unit,
    modifier: Modifier = Modifier,
    sessionScopeTag: String = "character_chamber",
    cameraTargetY: Double = CharacterCameraFocusPreset.FULL_BODY.targetY
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val currentCamera by rememberUpdatedState(cameraState)
    val latestOnComplete by rememberUpdatedState(onOneShotClipCompleted)
    var activeSession by remember { mutableStateOf<AscensionCharacterFilamentSession?>(null) }
    val session = activeSession

    SideEffect {
        session?.let { s ->
            s.cameraState = cameraState
            s.cameraTargetY = cameraTargetY
            s.graphicsQuality = graphicsQuality
            s.idleReturnClip = idleReturnClip
        }
    }

    if (session != null) {
        LaunchedEffect(session, activeClip, clipReplayNonce) {
            session.selectClip(activeClip, restartClock = true)
        }

        LaunchedEffect(session, visualAppearance) {
            session.applyVisualAppearanceNow(visualAppearance)
        }

        LaunchedEffect(session, spec.assetPath, spec.sanctuaryAssetPath) {
            when (val decision = session.lifecycle.beginAssetLoad(spec.assetPath, forceReload = false)) {
                is AssetLoadRequestDecision.AlreadyAttached -> {
                    session.applyVisualAppearanceNow(visualAppearance)
                    onRenderStateChange(Character3DRenderState.Ready(spec))
                }
                is AssetLoadRequestDecision.AlreadyLoading,
                is AssetLoadRequestDecision.Rejected -> Unit
                is AssetLoadRequestDecision.StartLoad -> {
                    onRenderStateChange(Character3DRenderState.Loading)
                    try {
                        val bytesResult = Exercise3DAssetCache.loadAssetBytes(context, spec.assetPath)
                        val sanctuaryBytes = spec.sanctuaryAssetPath?.let { sPath ->
                            Exercise3DAssetCache.loadAssetBytes(context, sPath).getOrNull()
                        }
                        if (!session.lifecycle.isTokenCurrent(decision.token)) return@LaunchedEffect
                        bytesResult.onSuccess { bytes ->
                            session.attachGlbIfCurrent(spec, bytes, sanctuaryBytes, decision.token)
                                .onSuccess { readySpec ->
                                    onRenderStateChange(Character3DRenderState.Ready(readySpec))
                                }
                                .onFailure { err ->
                                    if (session.lifecycle.onAssetLoadFailed(spec.assetPath, decision.token)) {
                                        onRenderStateChange(
                                            Character3DRenderState.Fallback2D(
                                                err.message ?: "3D character attach failed"
                                            )
                                        )
                                    }
                                }
                        }.onFailure { err ->
                            if (session.lifecycle.onAssetLoadFailed(spec.assetPath, decision.token)) {
                                onRenderStateChange(
                                    Character3DRenderState.Fallback2D(
                                        err.message ?: "3D character asset unreadable"
                                    )
                                )
                            }
                        }
                    } catch (ce: CancellationException) {
                        session.lifecycle.onAssetLoadCancelled(spec.assetPath, decision.token)
                        throw ce
                    }
                }
            }
        }

        DisposableEffect(lifecycleOwner, session) {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> session.onActivityResumed()
                    Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> session.onActivityPaused()
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            activeSession?.disposeSynchronously()
            activeSession = null
        }
    }

    Box(
        modifier = modifier.pointerInput(Unit) {
            detectTransformGestures { _, pan, zoom, _ ->
                val updated = OrbitCameraState(
                    yawDeg = ((currentCamera.yawDeg - pan.x * 0.48f) % 360f + 360f) % 360f,
                    pitchDeg = (currentCamera.pitchDeg + pan.y * 0.28f).coerceIn(-10f, 68f),
                    distance = (currentCamera.distance / zoom.coerceIn(0.65f, 1.5f)).coerceIn(1.05f, 5.20f),
                    activePreset = null
                )
                onCameraStateChange(updated)
            }
        }
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                TextureView(ctx).apply {
                    isOpaque = true
                    val sid = Ascension3DSessionCoordinator.nextSessionId("${sessionScopeTag}_${spec.assetId}")
                    val created = AscensionCharacterFilamentSession(
                        appContext = ctx.applicationContext,
                        textureView = this,
                        sessionId = sid,
                        initialAssetId = spec.assetId,
                        onSessionError = { reason ->
                            onRenderStateChange(Character3DRenderState.Fallback2D(reason))
                        },
                        onOneShotClipCompleted = { finished ->
                            latestOnComplete(finished)
                        }
                    )
                    created.cameraState = currentCamera
                    created.cameraTargetY = cameraTargetY
                    created.graphicsQuality = graphicsQuality
                    created.activeClip = activeClip
                    created.idleReturnClip = idleReturnClip
                    created.visualAppearance = visualAppearance
                    if (created.initialize()) {
                        activeSession = created
                    } else {
                        onRenderStateChange(
                            Character3DRenderState.Fallback2D("GPU 3D surface unavailable on this device")
                        )
                    }
                }
            }
        )
    }
}
