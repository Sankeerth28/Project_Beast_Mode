package com.example.ui.three_d

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import com.google.android.filament.utils.Utils

data class FilamentCapabilityResult(
    val isSupported: Boolean,
    val reason: String
)

/**
 * Safely verifies OpenGL ES 3.0+ hardware capability and native Filament JNI availability.
 *
 * On unsupported low-end GPUs or JVM/Robolectric test environments where native `.so` binaries
 * are absent, this returns `isSupported = false` cleanly without crashing.
 */
object FilamentCapabilityChecker {

    @Volatile
    private var nativeInitAttempted: Boolean = false

    @Volatile
    private var nativeInitSucceeded: Boolean = false

    @Volatile
    private var nativeInitError: String = ""

    fun checkSupport(context: Context): FilamentCapabilityResult {
        // Detect Robolectric / non-Android JVM cleanly before touching native JNI
        if (Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
            return FilamentCapabilityResult(
                isSupported = false,
                reason = "JVM test environment without GPU surface"
            )
        }

        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val glEsVersion = activityManager?.deviceConfigurationInfo?.reqGlEsVersion ?: 0
        if (glEsVersion < 0x30000) {
            return FilamentCapabilityResult(
                isSupported = false,
                reason = "Requires OpenGL ES 3.0+ (detected 0x${glEsVersion.toString(16)})"
            )
        }

        if (!ensureNativeInitialized()) {
            return FilamentCapabilityResult(
                isSupported = false,
                reason = nativeInitError.ifBlank { "3D native renderer library unavailable on this ABI" }
            )
        }

        return FilamentCapabilityResult(
            isSupported = true,
            reason = "OpenGL ES 3.0+ & Filament native engine ready"
        )
    }

    @Synchronized
    fun ensureNativeInitialized(): Boolean {
        if (nativeInitAttempted) return nativeInitSucceeded
        nativeInitAttempted = true
        return try {
            Utils.init()
            nativeInitSucceeded = true
            Ascension3DDiagnostics.logLifecycle("capability", "Filament & gltfio native libraries initialized")
            true
        } catch (t: Throwable) {
            nativeInitSucceeded = false
            nativeInitError = t.message ?: t.javaClass.simpleName
            Ascension3DDiagnostics.logError("capability", "Filament native init failed: $nativeInitError", t)
            false
        }
    }
}
