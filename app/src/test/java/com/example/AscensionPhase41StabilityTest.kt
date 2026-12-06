package com.example

import com.example.ui.components.AnatomicalMuscleMapModel
import com.example.ui.components.resolveAnatomicalBadgeTarget
import com.example.ui.theme.AscensionGraphicsQuality
import com.example.ui.three_d.*
import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

/**
 * Phase 4.1 Stability & Anatomical Model JVM Unit Tests.
 *
 * NOTE: These JVM tests verify deterministic Kotlin lifecycle state transitions,
 * idempotent disposal guards, stale-token rejection, single-owner session coordination,
 * and anatomical polygon geometry/hit-testing. They do NOT replace physical-device
 * GPU/SurfaceTexture/OpenGL ES validation on actual Android hardware.
 */
class AscensionPhase41StabilityTest {

    @Test
    fun rendererLifecycleStateMachine_enforcesStrictTransitionsAndFrameGuards() {
        val ctrl = RendererLifecycleController(sessionId = "test_session_1")
        assertEquals(RendererLifecycleState.UNINITIALIZED, ctrl.state)
        assertFalse(ctrl.canScheduleFrame())
        assertFalse(ctrl.beginRenderFrame())

        assertTrue(ctrl.beginInitialize())
        assertEquals(RendererLifecycleState.INITIALIZING, ctrl.state)
        assertFalse(ctrl.beginInitialize()) // duplicate initialize rejected
        val loadToken = ctrl.nextAssetLoadToken()
        assertTrue(ctrl.isTokenCurrent(loadToken))
        assertFalse(ctrl.canScheduleFrame())

        assertTrue(ctrl.completeInitialize(surfaceAlreadyAttached = false))
        assertEquals(RendererLifecycleState.WAITING_FOR_SURFACE, ctrl.state)
        assertFalse(ctrl.canScheduleFrame())

        assertTrue(ctrl.onSurfaceAttached())
        assertEquals(RendererLifecycleState.READY, ctrl.state)
        assertTrue(ctrl.canScheduleFrame())

        assertTrue(ctrl.beginRenderFrame())
        assertEquals(RendererLifecycleState.RENDERING, ctrl.state)
        assertTrue(ctrl.canScheduleFrame())

        // Backgrounding / surface pause suspends rendering immediately
        assertTrue(ctrl.onSuspend())
        assertEquals(RendererLifecycleState.SUSPENDED, ctrl.state)
        assertFalse(ctrl.canScheduleFrame())
        assertFalse(ctrl.beginRenderFrame())

        // Resuming with attached surface restores READY state
        assertTrue(ctrl.onResume())
        assertEquals(RendererLifecycleState.READY, ctrl.state)
        assertTrue(ctrl.canScheduleFrame())

        // Surface detachment blocks rendering cleanly
        assertTrue(ctrl.onSurfaceDetached())
        assertEquals(RendererLifecycleState.WAITING_FOR_SURFACE, ctrl.state)
        assertFalse(ctrl.canScheduleFrame())
        assertFalse(ctrl.beginRenderFrame())

        // Idempotent atomic disposal
        assertTrue(ctrl.beginDispose())
        assertEquals(RendererLifecycleState.DISPOSING, ctrl.state)
        assertFalse(ctrl.canScheduleFrame())
        assertFalse(ctrl.beginRenderFrame())
        // Duplicate dispose call MUST be a no-op (prevents double-free SIGSEGV)
        assertFalse(ctrl.beginDispose())

        ctrl.completeDispose()
        assertEquals(RendererLifecycleState.DISPOSED, ctrl.state)
        assertFalse(ctrl.beginDispose())
        assertFalse(ctrl.isTokenCurrent(loadToken))
    }

    @Test
    fun rendererLifecycleStateMachine_rejectsStaleAsyncLoadTokensAfterDispose() {
        val ctrl = RendererLifecycleController(sessionId = "test_session_2")
        assertTrue(ctrl.beginInitialize())
        val staleToken = ctrl.nextAssetLoadToken()
        assertTrue(ctrl.isTokenCurrent(staleToken))

        // Simulate user closing dialog or collapsing card while GLB bytes are still loading on Dispatchers.IO
        assertTrue(ctrl.beginDispose())
        ctrl.completeDispose()

        // Late async completion callback MUST be rejected cleanly
        assertFalse(ctrl.isTokenCurrent(staleToken))
        assertEquals(-1L, ctrl.nextAssetLoadToken())
        assertFalse(ctrl.completeInitialize(surfaceAlreadyAttached = true))
        assertFalse(ctrl.onSurfaceAttached())
        assertEquals(RendererLifecycleState.DISPOSED, ctrl.state)
    }

    @Test
    fun sessionCoordinator_enforcesSingleOwnerAcrossRepeatedInlineFullscreenCycles() {
        Ascension3DSessionCoordinator.disposeCurrentSessionIfAny("test_reset")

        val activeCount = AtomicInteger(0)
        val maxSimultaneousActive = AtomicInteger(0)
        val totalDisposed = AtomicInteger(0)
        val doubleDisposeDetected = AtomicInteger(0)

        fun createFakeSession(id: String): Active3DSessionHandle {
            val disposed = java.util.concurrent.atomic.AtomicBoolean(false)
            return object : Active3DSessionHandle {
                override val sessionId: String = id
                override fun disposeSynchronously() {
                    if (!disposed.compareAndSet(false, true)) {
                        doubleDisposeDetected.incrementAndGet()
                        return
                    }
                    activeCount.decrementAndGet()
                    totalDisposed.incrementAndGet()
                }
            }
        }

        // Simulate 30 rapid transitions: inline -> fullscreen -> inline -> different exercise -> collapse
        for (cycle in 1..30) {
            val inline = createFakeSession("inline_$cycle")
            Ascension3DSessionCoordinator.registerActiveSession(inline)
            val nowInline = activeCount.incrementAndGet()
            maxSimultaneousActive.set(maxOf(maxSimultaneousActive.get(), nowInline))

            // Open fullscreen: coordinator MUST synchronously dispose inline BEFORE activating fullscreen
            val fs = createFakeSession("fullscreen_$cycle")
            Ascension3DSessionCoordinator.registerActiveSession(fs)
            val nowFs = activeCount.incrementAndGet()
            maxSimultaneousActive.set(maxOf(maxSimultaneousActive.get(), nowFs))

            // Close fullscreen explicitly
            Ascension3DSessionCoordinator.disposeCurrentSessionIfAny("close_fs_$cycle")
            // Duplicate close must be idempotent
            Ascension3DSessionCoordinator.disposeCurrentSessionIfAny("duplicate_close_$cycle")
        }

        assertEquals("Never more than ONE active Filament session allowed", 1, maxSimultaneousActive.get())
        assertEquals("Zero sessions should remain active at end", 0, activeCount.get())
        assertEquals("Every created session must be disposed exactly once", 60, totalDisposed.get())
        assertEquals("Double-dispose must NEVER occur", 0, doubleDisposeDetected.get())
        assertNull(Ascension3DSessionCoordinator.activeSessionId())
    }

    @Test
    fun performanceMode_resolvesToStaticFallbackWithoutNativeInit() {
        Exercise3DAssetManifest.allAssets().forEach { spec ->
            val state = resolveInitialViewerState(
                exerciseId = spec.exerciseId,
                graphicsQuality = AscensionGraphicsQuality.PERFORMANCE,
                deviceSupported = true
            )
            assertTrue(
                "Performance mode for ${spec.exerciseId} must resolve to PerformanceStaticMode",
                state is ViewerRenderState.PerformanceStaticMode
            )
        }
    }

    @Test
    fun anatomicalMuscleMapModel_supportsPolygonHitTestingAndConsistentFrontBackSelection() {
        // Every polygon centroid on Front and Back must hit-test back to a valid muscle group
        val frontHitNames = AnatomicalMuscleMapModel.frontPolygons.mapNotNull { poly ->
            AnatomicalMuscleMapModel.hitTest(showFront = true, normX = poly.centroid.x, normY = poly.centroid.y)
        }.toSet()
        assertTrue(frontHitNames.contains("Upper Chest"))
        assertTrue(frontHitNames.contains("Chest"))
        assertTrue(frontHitNames.contains("Lateral Delts"))
        assertTrue(frontHitNames.contains("Abs"))
        assertTrue(frontHitNames.contains("Quads"))

        val backHitNames = AnatomicalMuscleMapModel.backPolygons.mapNotNull { poly ->
            AnatomicalMuscleMapModel.hitTest(showFront = false, normX = poly.centroid.x, normY = poly.centroid.y)
        }.toSet()
        assertTrue(backHitNames.contains("Lats"))
        assertTrue(backHitNames.contains("Upper Back"))
        assertTrue(backHitNames.contains("Traps"))
        assertTrue(backHitNames.contains("Glutes"))
        assertTrue(backHitNames.contains("Hamstrings"))
        assertTrue(backHitNames.contains("Calves"))

        // Front <-> Back selection consistency:
        // "Lateral Delts" is visible on BOTH sides -> retained when flipping
        assertEquals("Lateral Delts", AnatomicalMuscleMapModel.resolveSelectionForSide("Lateral Delts", false))
        assertEquals("Lateral Delts", AnatomicalMuscleMapModel.resolveSelectionForSide("Lateral Delts", true))
        // "Upper Chest" is FRONT-only -> flipping to BACK maps cleanly to "Lats"
        assertEquals("Lats", AnatomicalMuscleMapModel.resolveSelectionForSide("Upper Chest", false))
        // "Glutes" is BACK-only -> flipping to FRONT maps cleanly to "Upper Chest"
        assertEquals("Upper Chest", AnatomicalMuscleMapModel.resolveSelectionForSide("Glutes", true))
    }

    @Test
    fun anatomicalBadgeTargetResolver_differentiatesPushPullLegsSplits() {
        val (pushFront, pushMuscles) = resolveAnatomicalBadgeTarget("Push A — Upper Chest & Shoulders")
        assertTrue(pushFront)
        assertTrue("Upper Chest" in pushMuscles)

        val (pullFront, pullMuscles) = resolveAnatomicalBadgeTarget("Pull A — Width & Back Thickness")
        assertFalse(pullFront)
        assertTrue("Lats" in pullMuscles)

        val (legsFront, legsMuscles) = resolveAnatomicalBadgeTarget("Legs — Quads & Posterior")
        assertTrue(legsFront)
        assertTrue("Quads" in legsMuscles)
    }
}
