package com.example.ui.three_d

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async

/**
 * Bounded byte-budget LRU cache for glTF/GLB assets read from APK `assets/`.
 *
 * Pure Kotlin synchronized LinkedHashMap (zero Android framework coupling in core cache logic)
 * so it can be unit-tested on the JVM without Robolectric.
 */
class BoundedByteArrayLruCache(
    private val maxBytes: Int = 8 * 1024 * 1024
) {
    private val map = LinkedHashMap<String, ByteArray>(16, 0.75f, true)
    private var currentBytes: Int = 0

    @Synchronized
    fun get(key: String): ByteArray? = map[key]

    @Synchronized
    fun put(key: String, value: ByteArray) {
        if (value.size > maxBytes) {
            // Single entry exceeds cache budget; do not evict everything for an oversized payload
            return
        }
        val previous = map.remove(key)
        if (previous != null) {
            currentBytes -= previous.size
        }
        map[key] = value
        currentBytes += value.size
        trimToBudget()
    }

    @Synchronized
    fun clear() {
        map.clear()
        currentBytes = 0
    }

    @Synchronized
    fun entryCount(): Int = map.size

    @Synchronized
    fun totalBytes(): Int = currentBytes

    private fun trimToBudget() {
        val iterator = map.entries.iterator()
        while (currentBytes > maxBytes && iterator.hasNext()) {
            val eldest = iterator.next()
            currentBytes -= eldest.value.size
            iterator.remove()
        }
    }
}

object Exercise3DAssetCache {
    private val cache = BoundedByteArrayLruCache(maxBytes = 8 * 1024 * 1024)
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val inFlightLock = Any()
    private val inFlightLoads = HashMap<String, Deferred<Result<ByteArray>>>()

    /**
     * Loads and validates GLB asset bytes using both the bounded LRU cache and single-flight
     * in-flight deduplication so concurrent cold requests for the same [assetPath] perform
     * at most one disk read.
     */
    suspend fun loadAssetBytes(context: Context, assetPath: String): Result<ByteArray> {
        val appContext = context.applicationContext
        return loadSingleFlight(assetPath) {
            appContext.assets.open(assetPath).use { stream ->
                val bytes = stream.readBytes()
                require(bytes.size >= 12) { "Asset payload too small: $assetPath" }
                // Verify binary glTF 2.0 magic header ("glTF" = 0x46546C67 little-endian)
                val isGlb = bytes[0] == 'g'.code.toByte() &&
                    bytes[1] == 'l'.code.toByte() &&
                    bytes[2] == 'T'.code.toByte() &&
                    bytes[3] == 'F'.code.toByte()
                require(isGlb) { "Invalid GLB header in $assetPath" }
                bytes
            }
        }
    }

    internal suspend fun loadSingleFlight(
        assetPath: String,
        loader: suspend () -> ByteArray
    ): Result<ByteArray> {
        cache.get(assetPath)?.let { return Result.success(it) }

        val deferred = synchronized(inFlightLock) {
            cache.get(assetPath)?.let { return Result.success(it) }
            inFlightLoads[assetPath] ?: ioScope.async {
                try {
                    runCatching {
                        val bytes = loader()
                        cache.put(assetPath, bytes)
                        bytes
                    }
                } finally {
                    synchronized(inFlightLock) {
                        inFlightLoads.remove(assetPath)
                    }
                }
            }.also { created ->
                inFlightLoads[assetPath] = created
            }
        }

        return deferred.await()
    }

    fun clear() {
        cache.clear()
        synchronized(inFlightLock) {
            inFlightLoads.clear()
        }
    }

    fun cachedEntryCount(): Int = cache.entryCount()

    fun cachedBytes(): Int = cache.totalBytes()

    internal fun inFlightCount(): Int = synchronized(inFlightLock) { inFlightLoads.size }
}
