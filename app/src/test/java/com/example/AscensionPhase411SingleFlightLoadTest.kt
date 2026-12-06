package com.example

import com.example.ui.three_d.AssetLoadRequestDecision
import com.example.ui.three_d.Exercise3DAssetCache
import com.example.ui.three_d.RendererLifecycleController
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * Phase 4.1.1 Single-Flight, Idempotent 3D Asset Loading Regression Tests.
 *
 * Verifies deterministic per-session single-flight deduplication, cache-level IO coalescing,
 * explicit retry after recoverable failure, clean exercise replacement, stale callback
 * rejection, and safe disposal during in-flight loading.
 */
class AscensionPhase411SingleFlightLoadTest {

    @Before
    fun resetCache() {
        Exercise3DAssetCache.clear()
    }

    private fun readyController(id: String = "session_411"): RendererLifecycleController {
        return RendererLifecycleController(sessionId = id).apply {
            assertTrue(beginInitialize())
            assertTrue(completeInitialize(surfaceAlreadyAttached = true))
        }
    }

    @Test
    fun duplicateAssetRequest_whileInFlight_isDeduplicatedWithoutBumpingToken() {
        val ctrl = readyController("dedup_inflight")
        val assetPath = "models/incline_db_press.glb"

        val first = ctrl.beginAssetLoad(assetPath)
        assertTrue(first is AssetLoadRequestDecision.StartLoad)
        val token1 = (first as AssetLoadRequestDecision.StartLoad).token
        assertEquals(1L, token1)
        assertEquals(assetPath, ctrl.requestedAssetKey)
        assertEquals(assetPath, ctrl.loadingAssetKey)
        assertNull(ctrl.attachedAssetKey)

        // Second request for identical unchanged asset while first is still loading
        val second = ctrl.beginAssetLoad(assetPath)
        assertTrue(second is AssetLoadRequestDecision.AlreadyLoading)
        assertEquals(token1, (second as AssetLoadRequestDecision.AlreadyLoading).activeToken)
        assertEquals(assetPath, second.assetKey)

        // Generation counter must NOT advance on deduplicated request
        assertEquals(token1, ctrl.currentGeneration)
        assertTrue(ctrl.isTokenCurrent(token1))

        assertTrue(ctrl.onAssetAttached(assetPath, token1))
        assertEquals(assetPath, ctrl.attachedAssetKey)
        assertNull(ctrl.loadingAssetKey)
    }

    @Test
    fun sameAssetRequest_whileAlreadyAttached_returnsAlreadyAttachedAndSkipsReload() {
        val ctrl = readyController("already_attached")
        val assetPath = "models/lat_pulldown.glb"

        val start = ctrl.beginAssetLoad(assetPath) as AssetLoadRequestDecision.StartLoad
        assertTrue(ctrl.onAssetAttached(assetPath, start.token))
        assertEquals(assetPath, ctrl.attachedAssetKey)
        val generationAfterAttach = ctrl.currentGeneration

        // Repeat requests for the exact same already-attached asset (e.g. recomposition / surface events)
        repeat(5) {
            val decision = ctrl.beginAssetLoad(assetPath)
            assertTrue(decision is AssetLoadRequestDecision.AlreadyAttached)
            assertEquals(assetPath, (decision as AssetLoadRequestDecision.AlreadyAttached).assetKey)
        }

        // Token was never bumped and attached asset remained continuously attached
        assertEquals(generationAfterAttach, ctrl.currentGeneration)
        assertEquals(assetPath, ctrl.attachedAssetKey)
        assertNull(ctrl.loadingAssetKey)
    }

    @Test
    fun concurrentRequestsForSameAsset_allowExactlyOneStartLoadAndOneCacheRead() {
        // 1. Concurrent thread-safety verification on RendererLifecycleController
        val ctrl = readyController("concurrent_ctrl")
        val assetPath = "models/db_lateral_raise.glb"
        val threadCount = 12
        val pool = Executors.newFixedThreadPool(threadCount)
        val startGate = CountDownLatch(1)
        val doneGate = CountDownLatch(threadCount)
        val startLoads = AtomicInteger(0)
        val alreadyLoadings = AtomicInteger(0)

        try {
            repeat(threadCount) {
                pool.execute {
                    startGate.await(2, TimeUnit.SECONDS)
                    when (ctrl.beginAssetLoad(assetPath)) {
                        is AssetLoadRequestDecision.StartLoad -> startLoads.incrementAndGet()
                        is AssetLoadRequestDecision.AlreadyLoading -> alreadyLoadings.incrementAndGet()
                        else -> Unit
                    }
                    doneGate.countDown()
                }
            }
            startGate.countDown()
            assertTrue(doneGate.await(5, TimeUnit.SECONDS))
        } finally {
            pool.shutdownNow()
        }

        assertEquals("Exactly one caller may initiate load", 1, startLoads.get())
        assertEquals("All other concurrent callers must deduplicate", threadCount - 1, alreadyLoadings.get())
        assertEquals(1L, ctrl.currentGeneration)

        // 2. Concurrent coroutine coalescing verification on Exercise3DAssetCache
        runBlocking {
            val diskReadCount = AtomicInteger(0)
            val payload = ByteArray(64) { idx -> idx.toByte() }
            val jobs = (1..8).map {
                async {
                    Exercise3DAssetCache.loadSingleFlight(assetPath) {
                        diskReadCount.incrementAndGet()
                        delay(40)
                        payload
                    }
                }
            }
            val results = jobs.awaitAll()
            assertEquals(8, results.size)
            results.forEach { res ->
                assertTrue(res.isSuccess)
                assertEquals(64, res.getOrThrow().size)
            }
            assertEquals("Cold concurrent reads must coalesce to 1 IO read", 1, diskReadCount.get())
            assertEquals(0, Exercise3DAssetCache.inFlightCount())
            assertEquals(1, Exercise3DAssetCache.cachedEntryCount())
        }
    }

    @Test
    fun explicitRetryFollowingRecoverableFailure_succeedsWhileUnforcedDuplicateIsBlocked() {
        val ctrl = readyController("retry_after_failure")
        val assetPath = "models/romanian_deadlift.glb"

        val attempt1 = ctrl.beginAssetLoad(assetPath) as AssetLoadRequestDecision.StartLoad
        assertTrue(ctrl.onAssetLoadFailed(assetPath, attempt1.token))
        assertNull(ctrl.loadingAssetKey)
        assertNull(ctrl.attachedAssetKey)
        assertEquals(assetPath, ctrl.failedAssetKey)

        // Unforced duplicate re-request for the failed asset must NOT loop automatically
        val duplicateUnforced = ctrl.beginAssetLoad(assetPath, forceReload = false)
        assertTrue(duplicateUnforced is AssetLoadRequestDecision.Rejected)

        // Explicit retry with forceReload = true issues a new token and succeeds
        val attempt2 = ctrl.beginAssetLoad(assetPath, forceReload = true)
        assertTrue(attempt2 is AssetLoadRequestDecision.StartLoad)
        val token2 = (attempt2 as AssetLoadRequestDecision.StartLoad).token
        assertTrue(token2 > attempt1.token)
        assertNull(ctrl.failedAssetKey)
        assertEquals(assetPath, ctrl.loadingAssetKey)

        assertTrue(ctrl.onAssetAttached(assetPath, token2))
        assertEquals(assetPath, ctrl.attachedAssetKey)
        assertNull(ctrl.failedAssetKey)
    }

    @Test
    fun exerciseAssetReplacement_invalidatesPreviousLoadAndTracksNewAttachedAsset() {
        val ctrl = readyController("asset_replace")
        val assetA = "models/incline_db_press.glb"
        val assetB = "models/incline_db_curl.glb"

        // Attach A first
        val loadA = ctrl.beginAssetLoad(assetA) as AssetLoadRequestDecision.StartLoad
        assertTrue(ctrl.onAssetAttached(assetA, loadA.token))
        assertEquals(assetA, ctrl.attachedAssetKey)

        // Replace with B
        val loadB = ctrl.beginAssetLoad(assetB)
        assertTrue(loadB is AssetLoadRequestDecision.StartLoad)
        val tokenB = (loadB as AssetLoadRequestDecision.StartLoad).token
        assertTrue(tokenB > loadA.token)
        assertEquals(assetB, ctrl.requestedAssetKey)
        assertEquals(assetB, ctrl.loadingAssetKey)
        // A remains marked attached until native destroyActiveAssetOnly() clears it
        assertEquals(assetA, ctrl.attachedAssetKey)

        // Simulate native destroyActiveAssetOnly() + attach B
        ctrl.clearAttachedAsset()
        assertNull(ctrl.attachedAssetKey)
        assertTrue(ctrl.onAssetAttached(assetB, tokenB))
        assertEquals(assetB, ctrl.attachedAssetKey)
        assertNull(ctrl.loadingAssetKey)

        // Subsequent request for unchanged B is now deduplicated
        assertTrue(ctrl.beginAssetLoad(assetB) is AssetLoadRequestDecision.AlreadyAttached)
    }

    @Test
    fun staleAsyncCallbacks_areRejectedForBothAttachAndFailure() {
        val ctrl = readyController("stale_callbacks")
        val assetA = "models/incline_db_press.glb"
        val assetB = "models/reverse_crunch.glb"

        val loadA = ctrl.beginAssetLoad(assetA) as AssetLoadRequestDecision.StartLoad
        // Before A finishes IO, user switches to B
        val loadB = ctrl.beginAssetLoad(assetB) as AssetLoadRequestDecision.StartLoad

        // Late completion or failure from A MUST be rejected and must NOT disturb B
        assertFalse(ctrl.isTokenCurrent(loadA.token))
        assertFalse(ctrl.onAssetAttached(assetA, loadA.token))
        assertFalse(ctrl.onAssetLoadFailed(assetA, loadA.token))
        assertNull(ctrl.failedAssetKey)
        assertEquals(assetB, ctrl.loadingAssetKey)

        // B completes normally
        assertTrue(ctrl.isTokenCurrent(loadB.token))
        assertTrue(ctrl.onAssetAttached(assetB, loadB.token))
        assertEquals(assetB, ctrl.attachedAssetKey)
    }

    @Test
    fun disposalDuringLoading_cancelsInFlightTokenAndRejectsLateAttachAndNewLoads() {
        val ctrl = readyController("dispose_during_load")
        val assetPath = "models/incline_db_press.glb"

        val load = ctrl.beginAssetLoad(assetPath) as AssetLoadRequestDecision.StartLoad
        assertEquals(assetPath, ctrl.loadingAssetKey)

        // Session disposes while IO is still in flight
        assertTrue(ctrl.beginDispose())
        assertFalse(ctrl.isTokenCurrent(load.token))
        assertNull(ctrl.loadingAssetKey)
        assertNull(ctrl.attachedAssetKey)
        assertNull(ctrl.requestedAssetKey)

        // Late callbacks during DISPOSING are rejected
        assertFalse(ctrl.onAssetAttached(assetPath, load.token))
        assertFalse(ctrl.onAssetLoadFailed(assetPath, load.token))
        assertTrue(ctrl.beginAssetLoad(assetPath) is AssetLoadRequestDecision.Rejected)

        ctrl.completeDispose()
        assertFalse(ctrl.onAssetAttached(assetPath, load.token))
        assertTrue(ctrl.beginAssetLoad(assetPath, forceReload = true) is AssetLoadRequestDecision.Rejected)
    }

    @Test
    fun cancelledInFlightLoad_clearsLoadingStateWithoutMarkingFailure() {
        val ctrl = readyController("cancel_inflight")
        val assetPath = "models/lat_pulldown.glb"

        val load1 = ctrl.beginAssetLoad(assetPath) as AssetLoadRequestDecision.StartLoad
        ctrl.onAssetLoadCancelled(assetPath, load1.token)

        assertNull(ctrl.loadingAssetKey)
        assertNull(ctrl.failedAssetKey)
        assertFalse(ctrl.isTokenCurrent(load1.token))
        assertFalse(ctrl.onAssetAttached(assetPath, load1.token))

        // Session is still alive -> a subsequent request for the same asset starts cleanly
        val load2 = ctrl.beginAssetLoad(assetPath)
        assertTrue(load2 is AssetLoadRequestDecision.StartLoad)
        val token2 = (load2 as AssetLoadRequestDecision.StartLoad).token
        assertTrue(token2 > load1.token)
        assertTrue(ctrl.onAssetAttached(assetPath, token2))
        assertEquals(assetPath, ctrl.attachedAssetKey)
    }
}
