package com.example.ui.three_d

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

/**
 * Self-contained, 100%-owned Google Filament 1.56.0 rendering session for Jetpack Compose.
 *
 * Replaces `ModelViewer` (whose internal `OnAttachStateChangeListener.onViewDetachedFromWindow`
 * destroyed `filament::Engine` behind Compose's back and caused native SIGSEGV use-after-free
 * when transitioning inline <-> full-screen or collapsing Active Workout cards).
 *
 * All Filament Engine / Renderer / SwapChain / AssetLoader / ResourceLoader calls are strictly
 * serialized on the Android Main Thread and governed by [RendererLifecycleController] and
 * [Ascension3DSessionCoordinator].
 */
internal class AscensionFilamentSession(
    private val appContext: Context,
    private val textureView: TextureView,
    override val sessionId: String,
    private val initialExerciseId: String,
    private val onSessionError: (String) -> Unit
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
    private var activeSpec: Exercise3DAssetSpec? = null

    private var skybox: Skybox? = null
    private var indirectLight: IndirectLight? = null
    private var lightEntities: IntArray = intArrayOf()

    private var viewportWidth: Int = 0
    private var viewportHeight: Int = 0

    private var isFrameLoopScheduled: Boolean = false
    var previewClock: PreviewClock? = null
    private var animTimeSec: Float = 0f
    private var lastRenderNanos: Long = 0L

    // Latest UI-driven playback & camera parameters (mutated on main thread)
    var cameraState: OrbitCameraState = OrbitCameraState()
    var isPlaying: Boolean = true
    var playbackSpeed: PlaybackSpeed = PlaybackSpeed.NORMAL
    var highlightMode: MuscleHighlightMode = MuscleHighlightMode.PRIMARY_AND_SECONDARY
    var graphicsQuality: AscensionGraphicsQuality = AscensionGraphicsQuality.BALANCED
    var anatomicalProfile: AnatomicalModelProfile = AnatomicalModelProfile.NEUTRAL

    private val choreographer: Choreographer = Choreographer.getInstance()

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            isFrameLoopScheduled = false
            if (!lifecycle.canScheduleFrame()) {
                return
            }

            // Schedule next frame only while session remains active and surface-backed
            scheduleNextFrameIfAllowed()

            val intervalNanos = frameIntervalNanosForTier(graphicsQuality)
            if (lastRenderNanos != 0L && (frameTimeNanos - lastRenderNanos) < intervalNanos) {
                return
            }
            val dtSec = if (lastRenderNanos == 0L) {
                0f
            } else {
                ((frameTimeNanos - lastRenderNanos) / 1_000_000_000.0f).coerceIn(0f, 0.1f)
            }
            lastRenderNanos = frameTimeNanos

            renderSingleFrame(frameTimeNanos, dtSec)
        }
    }

    fun initialize(): Boolean {
        check(Looper.myLooper() == Looper.getMainLooper()) {
            "AscensionFilamentSession must initialize on Main thread"
        }
        if (!lifecycle.beginInitialize()) return false

        // Guarantee any prior native session (inline or fullscreen) is completely released first
        Ascension3DSessionCoordinator.registerActiveSession(this)
        Ascension3DCrashGuard.markNativeSessionActive(appContext, initialExerciseId)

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
                // Studio camera exposure matching Filament standard glTF calibration
                setExposure(16.0f, 1.0f / 125.0f, 100.0f)
                setProjection(STUDIO_VERTICAL_FOV_DEG, 16.0 / 9.0, 0.05, 40.0, Camera.Fov.VERTICAL)
            }
            camera = cam
            vw.scene = scn
            vw.camera = cam

            val matProv = UbershaderProvider(eng)
            materialProvider = matProv
            assetLoader = AssetLoader(eng, matProv, EntityManager.get())
            resourceLoader = ResourceLoader(eng, true)

            configureNeutralStudioLighting(eng, scn)

            val dispHelper = DisplayHelper(appContext)
            displayHelper = dispHelper

            val helper = UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK)
            helper.renderCallback = object : UiHelper.RendererCallback {
                override fun onNativeWindowChanged(surface: Surface) {
                    if (lifecycle.isDisposingOrDisposed) {
                        Ascension3DDiagnostics.logLifecycle(sessionId, "Ignoring late onNativeWindowChanged during disposal")
                        return
                    }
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
                    Ascension3DDiagnostics.logLifecycle(sessionId, "SwapChain created and DisplayHelper attached")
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
                    Ascension3DDiagnostics.logLifecycle(sessionId, "SwapChain detached and flushed")
                }

                override fun onResized(width: Int, height: Int) {
                    if (width <= 0 || height <= 0 || lifecycle.isDisposingOrDisposed) return
                    viewportWidth = width
                    viewportHeight = height
                    view?.viewport = Viewport(0, 0, width, height)
                    val aspect = width.toDouble() / height.toDouble()
                    camera?.setProjection(STUDIO_VERTICAL_FOV_DEG, aspect, 0.05, 40.0, Camera.Fov.VERTICAL)
                    engine?.let { synchronizePendingFrames(it) }
                    Ascension3DDiagnostics.logLifecycle(sessionId, "Viewport resized to ${width}x${height}")
                }
            }
            uiHelper = helper
            helper.attachTo(textureView)

            lifecycle.completeInitialize(surfaceAlreadyAttached = swapChain != null)
            scheduleNextFrameIfAllowed()
            true
        } catch (t: Throwable) {
            val msg = t.message ?: t.javaClass.simpleName
            Ascension3DDiagnostics.logError(sessionId, "Native Filament initialization failed: $msg", t)
            lifecycle.onError(msg)
            disposeSynchronously()
            onSessionError(msg)
            false
        }
    }

    fun resetAnimationClock() {
        animTimeSec = 0f
    }

    fun onActivityPaused() {
        cancelFrameLoop()
        if (lifecycle.onSuspend()) {
            Ascension3DCrashGuard.markNativeSessionInactive(appContext)
        }
    }

    fun onActivityResumed() {
        if (lifecycle.onResume()) {
            Ascension3DCrashGuard.markNativeSessionActive(appContext, activeSpec?.exerciseId ?: initialExerciseId)
            lastRenderNanos = 0L
            scheduleNextFrameIfAllowed()
        }
    }

    /**
     * Attaches a validated GLB payload to the Filament scene if and only if [loadToken] is still current.
     *
     * Safeguards:
     * - Replaces any previously attached asset cleanly before mounting the new asset.
     * - Rolls back and destroys a partially constructed [FilamentAsset] if resource loading or
     *   scene attachment fails, preventing native gltfio leaks.
     * - Confirms ownership via [RendererLifecycleController.onAssetAttached] before retaining [activeAsset].
     */
    fun attachGlbIfCurrent(
        spec: Exercise3DAssetSpec,
        bytes: ByteArray,
        loadToken: Long
    ): Result<Exercise3DAssetSpec> {
        check(Looper.myLooper() == Looper.getMainLooper()) {
            "attachGlbIfCurrent must execute on Main thread"
        }
        if (!lifecycle.isTokenCurrent(loadToken)) {
            Ascension3DDiagnostics.logAsset(sessionId, spec.exerciseId, "Rejected stale load token=$loadToken")
            return Result.failure(IllegalStateException("Stale asset load rejected"))
        }
        val eng = engine ?: return Result.failure(IllegalStateException("Renderer engine unavailable"))
        val scn = scene ?: return Result.failure(IllegalStateException("Renderer scene unavailable"))
        val loader = assetLoader ?: return Result.failure(IllegalStateException("AssetLoader unavailable"))
        val resLoader = resourceLoader ?: return Result.failure(IllegalStateException("ResourceLoader unavailable"))

        var newlyCreatedAsset: FilamentAsset? = null
        return runCatching {
            destroyActiveAssetOnly()

            val directBuf = ByteBuffer.allocateDirect(bytes.size).apply {
                put(bytes)
                rewind()
            }
            val asset = loader.createAsset(directBuf)
                ?: error("Filament failed to parse glTF binary for ${spec.exerciseId}")
            newlyCreatedAsset = asset

            resLoader.loadResources(asset)
            if (previewClock != null) {
                val animation = asset.instance.animator
                check(animation.animationCount == 1 && animation.getAnimationName(0) == spec.exerciseId)
                check(kotlin.math.abs(animation.getAnimationDuration(0) - spec.defaultDurationSec) < 0.02f)
            }
            asset.releaseSourceData()
            scn.addEntities(asset.entities)

            // Confirm token is still current right before committing native ownership
            if (!lifecycle.onAssetAttached(spec.assetPath, loadToken)) {
                error("Asset load superseded before commit (token=$loadToken)")
            }

            activeAsset = asset
            activeSpec = spec
            newlyCreatedAsset = null // ownership transferred to activeAsset
            animTimeSec = 0f

            // Apply initial frame 0 pose before framing so animation bounds match active exercise stance
            val animator = asset.instance.animator
            if (animator.animationCount > 0) {
                animator.applyAnimation(0, 0f)
                if (previewClock == null) applyAnatomicalProfileTransforms(eng, asset, anatomicalProfile)
                animator.updateBoneMatrices()
            }

            if (previewClock != null) {
                val fabrics = setOf("Core", "Grip", "Flex", "Binding", "short02")
                for (material in asset.instance.materialInstances) {
                    if (material.name.orEmpty().substringBefore(" ") in fabrics &&
                        material.material.hasParameter("roughnessFactor")
                    ) {
                        material.setParameter("roughnessFactor", 0.84f)
                    }
                }
            }
            normalizeAssetToStudioStage(eng, asset, spec)
            applyMuscleHighlighting(asset, spec, highlightMode)
            updateStudioOrbitCamera()

            Ascension3DDiagnostics.logAsset(
                sessionId,
                spec.exerciseId,
                "Attached GLB (${bytes.size} B, ${spec.skinnedJointCount}J, ${spec.triangleCount}T, ${animator.animationCount} clip(s))"
            )
            scheduleNextFrameIfAllowed()
            spec
        }.onFailure { err ->
            // Clean up any partially created native FilamentAsset to prevent native memory/entity leaks
            newlyCreatedAsset?.let { orphan ->
                runCatching { scn.removeEntities(orphan.entities) }
                runCatching { resLoader.asyncCancelLoad() }
                runCatching { resLoader.evictResourceData() }
                runCatching { loader.destroyAsset(orphan) }
            }
            if (previewClock != null && activeSpec == spec && lifecycle.isTokenCurrent(loadToken)) {
                onSessionError("Preview initialization failed")
            }
            Ascension3DDiagnostics.logError(sessionId, "Failed attaching GLB for ${spec.exerciseId}", err)
        }
    }

    fun applyHighlightModeNow(mode: MuscleHighlightMode) {
        highlightMode = mode
        if (lifecycle.isDisposingOrDisposed) return
        val asset = activeAsset ?: return
        val spec = activeSpec ?: return
        applyMuscleHighlighting(asset, spec, mode)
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
            val spec = activeSpec
            if (asset != null && spec != null) {
                val animator = asset.instance.animator
                if (animator.animationCount > 0) {
                    val clipDur = animator.getAnimationDuration(0).takeIf { it > 0.05f }
                        ?: spec.defaultDurationSec
                    val clock = previewClock
                    if (clock != null) {
                        val delta = if (isPlaying) dtSec * playbackSpeed.multiplier else 0f
                        animTimeSec = clock.advance(animTimeSec, delta, clipDur)
                    } else if (isPlaying) {
                        animTimeSec = (animTimeSec + dtSec * playbackSpeed.multiplier) % clipDur
                    }
                    animator.applyAnimation(0, animTimeSec)
                    engine?.let { eng ->
                        if (previewClock == null) applyAnatomicalProfileTransforms(eng, asset, anatomicalProfile)
                    }
                    animator.updateBoneMatrices()
                }
            }
            updateStudioOrbitCamera()
            if (rend.beginFrame(sc, frameTimeNanos)) {
                rend.render(vw)
                rend.endFrame()
            }
        } catch (t: Throwable) {
            val msg = t.message ?: t.javaClass.simpleName
            Ascension3DDiagnostics.logError(sessionId, "Recoverable render frame error: $msg", t)
            cancelFrameLoop()
            lifecycle.onError(msg)
            onSessionError(msg)
        }
    }

    private fun scheduleNextFrameIfAllowed() {
        if (isFrameLoopScheduled) return
        if (!lifecycle.canScheduleFrame()) return
        isFrameLoopScheduled = true
        choreographer.postFrameCallback(frameCallback)
    }

    private fun cancelFrameLoop() {
        choreographer.removeFrameCallback(frameCallback)
        isFrameLoopScheduled = false
        lastRenderNanos = 0L
    }

    private fun updateStudioOrbitCamera() {
        val cam = camera ?: return
        val targetY = (activeSpec?.cameraTargetY ?: 0.0f).toDouble()
        val frame = if (previewClock != null) pilotFrames[activeSpec?.exerciseId] else null
        val orbit = if (frame == null) cameraState else {
            val aspect = viewportWidth.coerceAtLeast(1).toDouble() / viewportHeight.coerceAtLeast(1)
            cameraState.copy(distance = frame.distance(cameraState, aspect))
        }
        val eye = computeOrbitCameraPosition(orbit)
        cam.lookAt(
            eye.x, eye.y + targetY, eye.z,
            0.0, targetY, 0.0,
            0.0, 1.0, 0.0
        )
    }

    /**
     * Normalizes the loaded glTF asset around the world origin `(0, 0, 0)` using its actual
     * bounding box so character + equipment consistently fill ~75–85% of the viewport height.
     */
    private fun normalizeAssetToStudioStage(
        eng: Engine,
        asset: FilamentAsset,
        spec: Exercise3DAssetSpec
    ) {
        val box = asset.boundingBox
        val frame = if (previewClock != null) pilotFrames.getValue(spec.exerciseId) else null
        val c = if (frame == null) box.center else floatArrayOf(frame.x, frame.y, frame.z)
        val h = box.halfExtent
        val maxHalf = max(max(h[0], h[1]), h[2]).coerceAtLeast(0.15f)
        val scale = if (frame != null) 1f else (spec.stageScaleExtent / (maxHalf * 2.0f)).coerceIn(0.45f, 2.2f)

        val tm = eng.transformManager
        val rootInstance = tm.getInstance(asset.root)
        if (rootInstance != 0) {
            val matrix = floatArrayOf(
                scale, 0f, 0f, 0f,
                0f, scale, 0f, 0f,
                0f, 0f, scale, 0f,
                -c[0] * scale, -c[1] * scale, -c[2] * scale, 1f
            )
            tm.setTransform(rootInstance, matrix)
        }
    }

    private fun destroyActiveAssetOnly() {
        val asset = activeAsset ?: return
        activeAsset = null
        activeSpec = null
        lifecycle.clearAttachedAsset()
        runCatching { scene?.removeEntities(asset.entities) }
        runCatching { resourceLoader?.asyncCancelLoad() }
        runCatching { resourceLoader?.evictResourceData() }
        runCatching { assetLoader?.destroyAsset(asset) }
    }

    /**
     * Official Filament 1.56.0 deterministic destruction order.
     * Strictly idempotent — calling multiple times is guaranteed safe and destroys native objects once.
     */
    override fun disposeSynchronously() {
        if (!lifecycle.beginDispose()) return

        cancelFrameLoop()

        // 1. Detach UiHelper -> detaches DisplayHelper and destroys SwapChain + flushAndWait()
        runCatching { uiHelper?.detach() }
        uiHelper = null
        runCatching { displayHelper?.detach() }
        displayHelper = null

        val eng = engine
        if (eng != null) {
            // Safety check in case SwapChain wasn't cleared via callback
            swapChain?.let { sc ->
                swapChain = null
                runCatching { eng.destroySwapChain(sc) }
                runCatching { eng.flushAndWait() }
            }

            // 2. Destroy loaded glTF asset and gltfio loaders
            destroyActiveAssetOnly()
            runCatching { assetLoader?.destroy() }
            assetLoader = null
            runCatching { materialProvider?.destroyMaterials() }
            runCatching { materialProvider?.destroy() }
            materialProvider = null
            runCatching { resourceLoader?.destroy() }
            resourceLoader = null

            // 3. Destroy custom studio lights, skybox, and indirect light BEFORE scene/engine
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

            // 4. Destroy renderer, view, scene, camera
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

            // 5. Flush all pending GPU commands and destroy Filament Engine exactly once
            runCatching { eng.flushAndWait() }
            runCatching { eng.destroy() }
            engine = null
        }

        lifecycle.completeDispose()
        Ascension3DCrashGuard.markNativeSessionInactive(appContext)
        Ascension3DSessionCoordinator.releaseActiveSession(this)
    }

    private fun configureNeutralStudioLighting(eng: Engine, scn: Scene) {
        // Premium neutral obsidian studio backdrop (eliminates muddy green cast)
        val inspection = previewClock != null
        val sb = Skybox.Builder()
            .apply {
                if (inspection) color(.17f, .18f, .20f, 1f)
                else color(0.052f, 0.055f, 0.065f, 1.0f)
            }
            .build(eng)
        scn.skybox = sb
        skybox = sb

        // Balanced spherical harmonic ambient illumination so musculature & contours read clearly
        val ibl = IndirectLight.Builder()
            .irradiance(1, floatArrayOf(0.68f, 0.70f, 0.74f))
            .intensity(if (inspection) 26_000f else 24_000f)
            .build(eng)
        scn.indirectLight = ibl
        indirectLight = ibl

        // Key light: crisp warm-white overhead studio softbox
        val shadow = inspection && graphicsQuality == AscensionGraphicsQuality.ULTRA
        val key = EntityManager.get().create()
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(1.0f, 0.98f, 0.95f)
            .intensity(if (inspection) 75_000f else 96_000f)
            .direction(-0.38f, -0.72f, -0.58f)
            .castShadows(shadow)
            .apply {
                if (shadow) shadowOptions(LightManager.ShadowOptions().apply {
                    mapSize = 512
                    shadowCascades = 1
                    shadowFar = 16f
                })
            }
            .build(eng, key)
        scn.addEntity(key)

        // Rim light: subtle cool steel edge separation along silhouette
        val rim = EntityManager.get().create()
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(0.74f, 0.86f, 1.0f)
            .intensity(if (inspection) 24_000f else 50_000f)
            .direction(0.54f, -0.26f, 0.80f)
            .castShadows(false)
            .build(eng, rim)
        scn.addEntity(rim)

        // Soft front fill light so chest/abs/quads never fall into pitch-black shadow
        val fill = EntityManager.get().create()
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(0.92f, 0.94f, 0.98f)
            .intensity(if (inspection) 29_000f else 30_000f)
            .direction(0.24f, -0.20f, -0.95f)
            .castShadows(false)
            .build(eng, fill)
        scn.addEntity(fill)

        lightEntities = intArrayOf(key, rim, fill)
    }

    private fun synchronizePendingFrames(eng: Engine) {
        runCatching {
            val fence = eng.createFence()
            fence.wait(Fence.Mode.FLUSH, Fence.WAIT_FOR_EVER)
            eng.destroyFence(fence)
        }
    }

    companion object {
        private const val STUDIO_VERTICAL_FOV_DEG = 36.0
    }
}

/**
 * Lifecycle-safe Jetpack Compose host for [AscensionFilamentSession].
 *
 * Guarantees:
 * - Zero `ModelViewer` detach use-after-free bugs.
 * - Generation-token rejection of cancelled/stale async GLB loads.
 * - Immediate pause on `ON_PAUSE`/`ON_STOP` and deterministic idempotent native disposal on `onDispose`.
 * - Smooth drag-to-orbit and pinch-to-zoom camera interaction without external manipulator override.
 */
@Composable
fun FilamentExerciseViewport(
    spec: Exercise3DAssetSpec,
    graphicsQuality: AscensionGraphicsQuality,
    cameraState: OrbitCameraState,
    onCameraStateChange: (OrbitCameraState) -> Unit,
    isPlaying: Boolean,
    playbackSpeed: PlaybackSpeed,
    highlightMode: MuscleHighlightMode,
    replayNonce: Int,
    onRenderStateChange: (ViewerRenderState) -> Unit,
    modifier: Modifier = Modifier,
    sessionScopeTag: String = "inline",
    reloadNonce: Int = 0,
    previewClock: PreviewClock? = null,
    anatomicalProfile: AnatomicalModelProfile = AnatomicalModelProfile.NEUTRAL
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val currentCamera by rememberUpdatedState(cameraState)
    var activeSession by remember { mutableStateOf<AscensionFilamentSession?>(null) }
    val session = activeSession

    // Synchronize reactive Compose controls into the active Filament session on main thread
    SideEffect {
        session?.let { s ->
            s.cameraState = cameraState
            s.previewClock = previewClock
            s.isPlaying = isPlaying
            s.playbackSpeed = playbackSpeed
            s.graphicsQuality = graphicsQuality
            s.anatomicalProfile = anatomicalProfile
        }
    }

    // Gate all session-bound LaunchedEffects behind the captured non-null `session` snapshot.
    // Prevents the Phase 4.1 race where a LaunchedEffect(key1 = null) registered during initial
    // composition read `activeSession` mutated inside AndroidView.factory, causing a duplicate
    // load one VSync frame later when key1 transitioned null -> session.
    if (session != null) {
        var handledReloadNonce by remember(session) { mutableIntStateOf(reloadNonce) }

        LaunchedEffect(session, replayNonce) {
            if (replayNonce > 0) {
                session.resetAnimationClock()
            }
        }

        LaunchedEffect(session, highlightMode) {
            session.applyHighlightModeNow(highlightMode)
        }

        // Single-flight, idempotent off-main-thread GLB loader with generation-token cancellation
        LaunchedEffect(session, spec.assetPath, reloadNonce) {
            val isExplicitRetry = reloadNonce != handledReloadNonce
            if (isExplicitRetry) {
                handledReloadNonce = reloadNonce
            }

            when (
                val decision = session.lifecycle.beginAssetLoad(
                    assetKey = spec.assetPath,
                    forceReload = isExplicitRetry
                )
            ) {
                is AssetLoadRequestDecision.AlreadyAttached -> {
                    onRenderStateChange(ViewerRenderState.Ready(spec))
                    return@LaunchedEffect
                }
                is AssetLoadRequestDecision.AlreadyLoading -> {
                    return@LaunchedEffect
                }
                is AssetLoadRequestDecision.Rejected -> {
                    return@LaunchedEffect
                }
                is AssetLoadRequestDecision.StartLoad -> {
                    val token = decision.token
                    onRenderStateChange(ViewerRenderState.Loading)
                    Ascension3DDiagnostics.logAsset(
                        session.sessionId,
                        spec.exerciseId,
                        "Async load started (token=$token)"
                    )

                    try {
                        val raw = Exercise3DAssetCache.loadAssetBytes(context, spec.assetPath)
                        val bytesResult = if (previewClock == null) raw else {
                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                                raw.mapCatching { bytes ->
                                    ExercisePilots.byId.getValue(spec.exerciseId).verify(bytes)
                                    bytes
                                }
                            }
                        }
                        if (!session.lifecycle.isTokenCurrent(token)) {
                            Ascension3DDiagnostics.logAsset(
                                session.sessionId,
                                spec.exerciseId,
                                "Async load discarded (stale token=$token)"
                            )
                            return@LaunchedEffect
                        }

                        bytesResult.onSuccess { bytes ->
                            session.attachGlbIfCurrent(spec, bytes, token)
                                .onSuccess { readySpec ->
                                    onRenderStateChange(ViewerRenderState.Ready(readySpec))
                                }
                                .onFailure { err ->
                                    if (session.lifecycle.onAssetLoadFailed(spec.assetPath, token)) {
                                        onRenderStateChange(
                                            ViewerRenderState.Error(
                                                err.message ?: "Failed to initialize 3D model"
                                            )
                                        )
                                    }
                                }
                        }.onFailure { err ->
                            if (session.lifecycle.onAssetLoadFailed(spec.assetPath, token)) {
                                onRenderStateChange(
                                    ViewerRenderState.Error(
                                        err.message ?: "Unable to read 3D asset"
                                    )
                                )
                            }
                        }
                    } catch (ce: CancellationException) {
                        session.lifecycle.onAssetLoadCancelled(spec.assetPath, token)
                        throw ce
                    }
                }
            }
        }

        // Pause/resume GPU rendering immediately with Android Activity lifecycle
        DisposableEffect(lifecycleOwner, session) {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> session.onActivityResumed()
                    Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> session.onActivityPaused()
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
            }
        }
    }

    // Deterministic, idempotent native teardown when this composable leaves composition
    DisposableEffect(Unit) {
        onDispose {
            activeSession?.disposeSynchronously()
            activeSession = null
        }
    }

    Box(
        modifier = modifier
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val updated = currentCamera.withDelta(
                        deltaYawDeg = -pan.x * 0.42f,
                        deltaPitchDeg = pan.y * 0.34f,
                        zoomFactor = zoom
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
                    val sid = Ascension3DSessionCoordinator.nextSessionId("${sessionScopeTag}_${spec.exerciseId}")
                    val session = AscensionFilamentSession(
                        appContext = ctx.applicationContext,
                        textureView = this,
                        sessionId = sid,
                        initialExerciseId = spec.exerciseId,
                        onSessionError = { reason ->
                            onRenderStateChange(ViewerRenderState.Error(reason))
                        }
                    )
                    session.cameraState = cameraState
                    session.previewClock = previewClock
                    session.isPlaying = isPlaying
                    session.playbackSpeed = playbackSpeed
                    session.highlightMode = highlightMode
                    session.graphicsQuality = graphicsQuality
                    session.anatomicalProfile = anatomicalProfile
                    if (session.initialize()) {
                        activeSession = session
                    } else {
                        onRenderStateChange(
                            ViewerRenderState.UnsupportedDevice("Unable to initialize 3D GPU surface")
                        )
                    }
                }
            }
        )
    }
}

/**
 * Mutates Filament glTF PBR material instances at runtime to emphasize Primary (Warm Amber)
 * and Secondary (System Blue) muscles over matte Neutral Graphite musculature.
 */
private fun applyMuscleHighlighting(
    asset: FilamentAsset?,
    spec: Exercise3DAssetSpec,
    mode: MuscleHighlightMode
) {
    val instance = asset?.instance ?: return
    val materials = instance.materialInstances
    for (mat in materials) {
        val name = mat.name
        val isPrimary = name in spec.primaryMuscleMaterials
        val isSecondary = name in spec.secondaryMuscleMaterials
        if (!isPrimary && !isSecondary) continue

        runCatching {
            when {
                isPrimary && mode != MuscleHighlightMode.OFF -> {
                    val b = Exercise3DMusclePalette.primaryBaseRgb
                    val e = Exercise3DMusclePalette.primaryEmissiveRgb
                    mat.setParameter("baseColorFactor", b[0], b[1], b[2], 1.0f)
                    mat.setParameter("emissiveFactor", e[0], e[1], e[2])
                }
                isSecondary && mode == MuscleHighlightMode.PRIMARY_AND_SECONDARY -> {
                    val b = Exercise3DMusclePalette.secondaryBaseRgb
                    val e = Exercise3DMusclePalette.secondaryEmissiveRgb
                    mat.setParameter("baseColorFactor", b[0], b[1], b[2], 1.0f)
                    mat.setParameter("emissiveFactor", e[0], e[1], e[2])
                }
                else -> {
                    val b = Exercise3DMusclePalette.neutralBaseRgb
                    val e = Exercise3DMusclePalette.neutralEmissiveRgb
                    mat.setParameter("baseColorFactor", b[0], b[1], b[2], 1.0f)
                    mat.setParameter("emissiveFactor", e[0], e[1], e[2])
                }
            }
        }
    }
}

/**
 * Applies idempotent, non-destructive shoulder/pelvis frame proportion scaling on the shared
 * 21-joint rig immediately after `animator.applyAnimation(...)` and before
 * `animator.updateBoneMatrices()`.
 *
 * Uses [AnatomicalFrameTransformMath.applyScaleXNormalized] so static/un-animated joints never
 * compound scale across 60 FPS frames and switching back to [AnatomicalModelProfile.NEUTRAL]
 * always restores exact `1.0f` unit X-basis scale across all 8 joints.
 */
private fun applyAnatomicalProfileTransforms(
    engine: Engine,
    asset: FilamentAsset,
    profile: AnatomicalModelProfile
) {
    val tm = engine.transformManager
    val scratch = FloatArray(16)

    runCatching {
        for (rule in AnatomicalFrameTransformMath.ALL_JOINT_RULES) {
            val entity = asset.getFirstEntityByName(rule.jointName)
            if (entity == 0) continue
            val inst = tm.getInstance(entity)
            if (inst == 0) continue
            tm.getTransform(inst, scratch)
            AnatomicalFrameTransformMath.applyRuleForJoint(scratch, rule.jointName, profile)
            tm.setTransform(inst, scratch)
        }
    }
}
