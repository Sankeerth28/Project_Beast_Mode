package com.example.ui.three_d

import android.content.Context
import android.util.Log
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Explicit Filament 3D renderer lifecycle states (Ascension 3.0 Phase 4.1).
 *
 * Prevents use-after-free, double destruction, stale async asset attachment,
 * and rendering against detached/destroyed native surfaces.
 */
enum class RendererLifecycleState {
    UNINITIALIZED,
    INITIALIZING,
    WAITING_FOR_SURFACE,
    READY,
    RENDERING,
    SUSPENDED,
    DISPOSING,
    DISPOSED,
    ERROR
}

/**
 * Decision returned by [RendererLifecycleController.beginAssetLoad] enforcing single-flight,
 * idempotent asset loading per renderer session (Phase 4.1.1).
 */
sealed interface AssetLoadRequestDecision {
    /** Proceed with async loading and attachment using this monotonic generation [token]. */
    data class StartLoad(val assetKey: String, val token: Long) : AssetLoadRequestDecision

    /** Identical [assetKey] is already attached to this session; skip redundant reload and preserve animation. */
    data class AlreadyAttached(val assetKey: String) : AssetLoadRequestDecision

    /** Identical [assetKey] is already loading in-flight under [activeToken]; deduplicate concurrent request. */
    data class AlreadyLoading(val assetKey: String, val activeToken: Long) : AssetLoadRequestDecision

    /** Request cannot proceed (disposing/disposed, blank key, or failed asset awaiting explicit retry). */
    data class Rejected(val reason: String) : AssetLoadRequestDecision
}

/**
 * Thread-safe, pure-Kotlin renderer lifecycle & single-flight asset-loading state machine
 * with monotonic generation tokens and idempotent disposal semantics.
 *
 * Fully unit-testable on the JVM without native JNI or Robolectric.
 */
class RendererLifecycleController(
    val sessionId: String
) {
    private val lock = Any()
    private var _state: RendererLifecycleState = RendererLifecycleState.UNINITIALIZED
    private var _hasValidSurface: Boolean = false
    private var _lastError: String? = null
    private var _requestedAssetKey: String? = null
    private var _loadingAssetKey: String? = null
    private var _loadingToken: Long = 0L
    private var _attachedAssetKey: String? = null
    private var _failedAssetKey: String? = null
    private val generationCounter = AtomicLong(0L)
    private val disposeClaimed = AtomicBoolean(false)

    val state: RendererLifecycleState
        get() = synchronized(lock) { _state }

    val hasValidSurface: Boolean
        get() = synchronized(lock) { _hasValidSurface }

    val lastError: String?
        get() = synchronized(lock) { _lastError }

    val requestedAssetKey: String?
        get() = synchronized(lock) { _requestedAssetKey }

    val loadingAssetKey: String?
        get() = synchronized(lock) { _loadingAssetKey }

    val attachedAssetKey: String?
        get() = synchronized(lock) { _attachedAssetKey }

    val failedAssetKey: String?
        get() = synchronized(lock) { _failedAssetKey }

    val currentGeneration: Long
        get() = generationCounter.get()

    val isDisposingOrDisposed: Boolean
        get() = synchronized(lock) {
            _state == RendererLifecycleState.DISPOSING || _state == RendererLifecycleState.DISPOSED
        }

    /**
     * Evaluates an asset load request against current session state using single-flight semantics:
     * - Returns [AssetLoadRequestDecision.AlreadyAttached] when the unchanged asset is already attached.
     * - Returns [AssetLoadRequestDecision.AlreadyLoading] when the same asset is already loading in-flight.
     * - Requires `forceReload = true` to retry the exact same asset after a recoverable failure.
     * - Issues a new monotonic generation token (cancelling any prior in-flight load) for a new asset,
     *   exercise replacement, or explicit retry.
     */
    fun beginAssetLoad(
        assetKey: String,
        forceReload: Boolean = false
    ): AssetLoadRequestDecision = synchronized(lock) {
        if (assetKey.isBlank()) {
            return AssetLoadRequestDecision.Rejected("Asset key must not be blank")
        }
        if (_state == RendererLifecycleState.DISPOSING || _state == RendererLifecycleState.DISPOSED) {
            return AssetLoadRequestDecision.Rejected("Renderer is $_state")
        }
        if (_state == RendererLifecycleState.ERROR && !forceReload) {
            return AssetLoadRequestDecision.Rejected("Renderer in ERROR state; explicit retry required")
        }

        _requestedAssetKey = assetKey

        if (!forceReload) {
            if (_attachedAssetKey == assetKey && _loadingAssetKey == null) {
                return AssetLoadRequestDecision.AlreadyAttached(assetKey)
            }
            if (_loadingAssetKey == assetKey && _loadingToken > 0L && generationCounter.get() == _loadingToken) {
                return AssetLoadRequestDecision.AlreadyLoading(assetKey, _loadingToken)
            }
            if (_failedAssetKey == assetKey) {
                return AssetLoadRequestDecision.Rejected("Previous load failed for $assetKey; explicit retry required")
            }
        } else if (_state == RendererLifecycleState.ERROR) {
            // Allow explicit retry to recover from a non-terminal error state when session is still alive
            _lastError = null
            _state = if (_hasValidSurface) {
                RendererLifecycleState.READY
            } else {
                RendererLifecycleState.WAITING_FOR_SURFACE
            }
        }

        val token = generationCounter.incrementAndGet()
        _loadingAssetKey = assetKey
        _loadingToken = token
        _failedAssetKey = null
        AssetLoadRequestDecision.StartLoad(assetKey = assetKey, token = token)
    }

    /**
     * Confirms that [assetKey] loaded under [token] is still the active in-flight load and records it as attached.
     * Returns `false` if the token is stale or the session is disposing/disposed/errored.
     */
    fun onAssetAttached(assetKey: String, token: Long): Boolean = synchronized(lock) {
        if (token <= 0L) return false
        if (_state == RendererLifecycleState.DISPOSING ||
            _state == RendererLifecycleState.DISPOSED ||
            _state == RendererLifecycleState.ERROR
        ) {
            return false
        }
        if (generationCounter.get() != token) return false
        if (_loadingAssetKey != null && (_loadingAssetKey != assetKey || _loadingToken != token)) {
            return false
        }
        _attachedAssetKey = assetKey
        _loadingAssetKey = null
        _loadingToken = 0L
        _failedAssetKey = null
        true
    }

    /**
     * Records a recoverable failure for the active in-flight load matching [assetKey] and [token].
     * Returns `true` if this failure belongs to the active load, or `false` if it was already superseded/stale.
     */
    fun onAssetLoadFailed(assetKey: String, token: Long): Boolean = synchronized(lock) {
        if (token <= 0L) return false
        if (_state == RendererLifecycleState.DISPOSING || _state == RendererLifecycleState.DISPOSED) {
            return false
        }
        if (generationCounter.get() != token) return false
        if (_loadingAssetKey != assetKey || _loadingToken != token) return false
        _loadingAssetKey = null
        _loadingToken = 0L
        _failedAssetKey = assetKey
        true
    }

    /**
     * Clears an in-flight load when its coroutine is cancelled (e.g., composition exit or key change)
     * without marking the asset as failed, and bumps the generation counter to reject late callbacks.
     */
    fun onAssetLoadCancelled(assetKey: String, token: Long) {
        synchronized(lock) {
            if (_loadingAssetKey == assetKey && _loadingToken == token) {
                _loadingAssetKey = null
                _loadingToken = 0L
                if (generationCounter.get() == token) {
                    generationCounter.incrementAndGet()
                }
            }
        }
    }

    /**
     * Clears the recorded attached asset identity when the native asset is explicitly destroyed
     * (e.g. during replacement or teardown).
     */
    fun clearAttachedAsset() {
        synchronized(lock) {
            _attachedAssetKey = null
        }
    }

    fun nextAssetLoadToken(): Long {
        synchronized(lock) {
            if (_state == RendererLifecycleState.DISPOSING || _state == RendererLifecycleState.DISPOSED) {
                return -1L
            }
            return generationCounter.incrementAndGet()
        }
    }

    fun invalidatePendingLoads(): Long = synchronized(lock) {
        _loadingAssetKey = null
        _loadingToken = 0L
        generationCounter.incrementAndGet()
    }

    fun isTokenCurrent(token: Long): Boolean {
        if (token <= 0L) return false
        synchronized(lock) {
            if (_state == RendererLifecycleState.DISPOSING ||
                _state == RendererLifecycleState.DISPOSED ||
                _state == RendererLifecycleState.ERROR
            ) {
                return false
            }
            return generationCounter.get() == token
        }
    }

    fun beginInitialize(): Boolean = synchronized(lock) {
        if (_state != RendererLifecycleState.UNINITIALIZED) return false
        _state = RendererLifecycleState.INITIALIZING
        Ascension3DDiagnostics.logLifecycle(sessionId, "UNINITIALIZED -> INITIALIZING")
        true
    }

    fun completeInitialize(surfaceAlreadyAttached: Boolean = false): Boolean = synchronized(lock) {
        if (_state != RendererLifecycleState.INITIALIZING) return false
        _hasValidSurface = surfaceAlreadyAttached
        _state = if (surfaceAlreadyAttached) {
            RendererLifecycleState.READY
        } else {
            RendererLifecycleState.WAITING_FOR_SURFACE
        }
        Ascension3DDiagnostics.logLifecycle(sessionId, "INITIALIZING -> $_state")
        true
    }

    fun onSurfaceAttached(): Boolean = synchronized(lock) {
        if (_state == RendererLifecycleState.DISPOSING ||
            _state == RendererLifecycleState.DISPOSED ||
            _state == RendererLifecycleState.ERROR
        ) {
            return false
        }
        _hasValidSurface = true
        if (_state == RendererLifecycleState.WAITING_FOR_SURFACE || _state == RendererLifecycleState.INITIALIZING) {
            _state = RendererLifecycleState.READY
            Ascension3DDiagnostics.logLifecycle(sessionId, "Surface attached -> READY")
        }
        true
    }

    fun onSurfaceDetached(): Boolean = synchronized(lock) {
        _hasValidSurface = false
        if (_state == RendererLifecycleState.DISPOSING ||
            _state == RendererLifecycleState.DISPOSED ||
            _state == RendererLifecycleState.ERROR
        ) {
            return false
        }
        if (_state != RendererLifecycleState.SUSPENDED) {
            _state = RendererLifecycleState.WAITING_FOR_SURFACE
        }
        Ascension3DDiagnostics.logLifecycle(sessionId, "Surface detached -> $_state")
        true
    }

    fun onSuspend(): Boolean = synchronized(lock) {
        if (_state == RendererLifecycleState.DISPOSING ||
            _state == RendererLifecycleState.DISPOSED ||
            _state == RendererLifecycleState.ERROR ||
            _state == RendererLifecycleState.UNINITIALIZED
        ) {
            return false
        }
        val prev = _state
        _state = RendererLifecycleState.SUSPENDED
        Ascension3DDiagnostics.logLifecycle(sessionId, "$prev -> SUSPENDED")
        true
    }

    fun onResume(): Boolean = synchronized(lock) {
        if (_state != RendererLifecycleState.SUSPENDED) return false
        _state = if (_hasValidSurface) {
            RendererLifecycleState.READY
        } else {
            RendererLifecycleState.WAITING_FOR_SURFACE
        }
        Ascension3DDiagnostics.logLifecycle(sessionId, "SUSPENDED -> $_state")
        true
    }

    fun beginRenderFrame(): Boolean = synchronized(lock) {
        if (!_hasValidSurface) return false
        if (_state == RendererLifecycleState.READY || _state == RendererLifecycleState.RENDERING) {
            _state = RendererLifecycleState.RENDERING
            return true
        }
        false
    }

    fun canScheduleFrame(): Boolean = synchronized(lock) {
        _hasValidSurface && (_state == RendererLifecycleState.READY || _state == RendererLifecycleState.RENDERING)
    }

    fun onError(reason: String) {
        synchronized(lock) {
            if (_state == RendererLifecycleState.DISPOSING || _state == RendererLifecycleState.DISPOSED) return
            _lastError = reason
            _state = RendererLifecycleState.ERROR
            _loadingAssetKey = null
            _loadingToken = 0L
            generationCounter.incrementAndGet()
        }
        Ascension3DDiagnostics.logError(sessionId, "Transition -> ERROR: $reason")
    }

    /**
     * Claims exclusive one-time disposal ownership.
     * Returns `true` ONLY on the very first call; subsequent duplicate calls safely return `false`.
     */
    fun beginDispose(): Boolean {
        if (!disposeClaimed.compareAndSet(false, true)) {
            Ascension3DDiagnostics.logLifecycle(sessionId, "Duplicate dispose ignored (already disposing/disposed)")
            return false
        }
        synchronized(lock) {
            val prev = _state
            _state = RendererLifecycleState.DISPOSING
            _hasValidSurface = false
            _requestedAssetKey = null
            _loadingAssetKey = null
            _loadingToken = 0L
            _attachedAssetKey = null
            _failedAssetKey = null
            generationCounter.incrementAndGet()
            Ascension3DDiagnostics.logLifecycle(sessionId, "$prev -> DISPOSING")
        }
        return true
    }

    fun completeDispose() {
        synchronized(lock) {
            _state = RendererLifecycleState.DISPOSED
            _hasValidSurface = false
            _requestedAssetKey = null
            _loadingAssetKey = null
            _loadingToken = 0L
            _attachedAssetKey = null
            _failedAssetKey = null
        }
        Ascension3DDiagnostics.logLifecycle(sessionId, "DISPOSING -> DISPOSED")
    }
}

/**
 * Handle to a live native Filament session managed by [Ascension3DSessionCoordinator].
 */
interface Active3DSessionHandle {
    val sessionId: String
    fun disposeSynchronously()
}

/**
 * Process-wide coordinator enforcing STRICTLY ONE active native Filament session at any time.
 *
 * When transitioning from an inline 3D card to [FullscreenExercise3DDialog] or switching
 * between exercises in Active Workout, acquiring a new lease synchronously disposes any
 * previously registered native session before the new Filament Engine is created.
 */
object Ascension3DSessionCoordinator {
    private val lock = Any()
    private val leaseCounter = AtomicLong(0L)
    private var currentSession: Active3DSessionHandle? = null

    fun nextSessionId(prefix: String): String = "${prefix}_${leaseCounter.incrementAndGet()}"

    fun activeSessionId(): String? = synchronized(lock) { currentSession?.sessionId }

    fun registerActiveSession(handle: Active3DSessionHandle) {
        val previous: Active3DSessionHandle?
        synchronized(lock) {
            previous = if (currentSession !== handle) currentSession else null
            currentSession = handle
        }
        if (previous != null) {
            Ascension3DDiagnostics.logLifecycle(
                handle.sessionId,
                "Releasing prior active session '${previous.sessionId}' before activating '${handle.sessionId}'"
            )
            previous.disposeSynchronously()
        }
    }

    fun releaseActiveSession(handle: Active3DSessionHandle) {
        synchronized(lock) {
            if (currentSession === handle) {
                currentSession = null
            }
        }
    }

    fun disposeCurrentSessionIfAny(reason: String) {
        val previous: Active3DSessionHandle?
        synchronized(lock) {
            previous = currentSession
            currentSession = null
        }
        if (previous != null) {
            Ascension3DDiagnostics.logLifecycle(
                previous.sessionId,
                "Coordinator forced disposal ($reason)"
            )
            previous.disposeSynchronously()
        }
    }
}

/**
 * Dedicated `Ascension3D` diagnostic logger.
 * Never logs private user fitness records, weights, reps, notes, or personal health data.
 */
object Ascension3DDiagnostics {
    const val TAG = "Ascension3D"

    fun logLifecycle(sessionId: String, message: String) {
        safeLogInfo("[$sessionId] $message")
    }

    fun logAsset(sessionId: String, exerciseId: String, detail: String) {
        safeLogInfo("[$sessionId] asset($exerciseId): $detail")
    }

    fun logWarning(sessionId: String, message: String) {
        try {
            Log.w(TAG, "[$sessionId] $message")
        } catch (_: Throwable) {
            // Safe no-op in pure JVM unit tests where android.util.Log is stubbed
        }
    }

    fun logError(sessionId: String, message: String, error: Throwable? = null) {
        try {
            if (error != null) {
                Log.e(TAG, "[$sessionId] $message", error)
            } else {
                Log.e(TAG, "[$sessionId] $message")
            }
        } catch (_: Throwable) {
            // Safe no-op in pure JVM unit tests
        }
    }

    private fun safeLogInfo(msg: String) {
        try {
            Log.i(TAG, msg)
        } catch (_: Throwable) {
            // Safe no-op in pure JVM unit tests
        }
    }
}

/**
 * Local abnormal-exit diagnostic breadcrumb for native 3D renderer sessions.
 *
 * Sets an active-session marker before native Filament initialization and clears it cleanly
 * upon disposal or suspension. On app startup, if the marker was left open from a prior
 * process termination (e.g., native SIGSEGV or GPU OOM), records the diagnostic locally
 * without silently modifying any user settings.
 */
object Ascension3DCrashGuard {
    private const val PREFS_NAME = "ascension_3d_diagnostics"
    private const val KEY_ACTIVE_SESSION = "active_3d_session_open"
    private const val KEY_LAST_EXERCISE_ID = "last_3d_exercise_id"
    private const val KEY_ABNORMAL_EXIT_COUNT = "abnormal_3d_exit_count"
    private const val KEY_LAST_ABNORMAL_EXIT_MS = "last_abnormal_3d_exit_ms"

    private val _abnormalExitDetected = MutableStateFlow(false)
    val abnormalExitDetected: StateFlow<Boolean> = _abnormalExitDetected.asStateFlow()

    private val _abnormalExitCount = MutableStateFlow(0)
    val abnormalExitCount: StateFlow<Int> = _abnormalExitCount.asStateFlow()

    fun evaluatePreviousSessionOnStartup(context: Context) {
        runCatching {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val wasOpen = prefs.getBoolean(KEY_ACTIVE_SESSION, false)
            val prevCount = prefs.getInt(KEY_ABNORMAL_EXIT_COUNT, 0)
            if (wasOpen) {
                val updatedCount = prevCount + 1
                val lastEx = prefs.getString(KEY_LAST_EXERCISE_ID, "unknown").orEmpty()
                prefs.edit {
                    putBoolean(KEY_ACTIVE_SESSION, false)
                    putInt(KEY_ABNORMAL_EXIT_COUNT, updatedCount)
                    putLong(KEY_LAST_ABNORMAL_EXIT_MS, System.currentTimeMillis())
                }
                _abnormalExitCount.value = updatedCount
                _abnormalExitDetected.value = true
                Ascension3DDiagnostics.logWarning(
                    "startup",
                    "Detected unclean prior 3D renderer termination (exercise=$lastEx, count=$updatedCount). Settings preserved."
                )
            } else {
                _abnormalExitCount.value = prevCount
                _abnormalExitDetected.value = false
            }
        }
    }

    fun markNativeSessionActive(context: Context, exerciseId: String) {
        runCatching {
            context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit(commit = true) {
                    putBoolean(KEY_ACTIVE_SESSION, true)
                    putString(KEY_LAST_EXERCISE_ID, exerciseId)
                } // commit synchronously before native Engine.create()
        }
    }

    fun markNativeSessionInactive(context: Context) {
        runCatching {
            context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit {
                    putBoolean(KEY_ACTIVE_SESSION, false)
                }
        }
    }

    fun dismissAbnormalExitNotice() {
        _abnormalExitDetected.value = false
    }
}
