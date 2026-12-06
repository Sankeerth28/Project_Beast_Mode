package com.example.ui.three_d

import android.content.Context
import com.example.ui.theme.AscensionGraphicsQuality
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Lightweight SharedPreferences-backed reactive store for the Ascension 3D Graphics Quality tier
 * (`PERFORMANCE` / `BALANCED` / `ULTRA`). Preserves Room schema v4 completely untouched while
 * propagating live quality switches from Full-Screen 3D Viewer and Settings across the app.
 */
object AscensionGraphicsPreferences {
    private const val PREFS_NAME = "ascension_graphics_prefs"
    private const val KEY_QUALITY = "graphics_quality_tier"

    private val _quality = MutableStateFlow(AscensionGraphicsQuality.BALANCED)
    val quality: StateFlow<AscensionGraphicsQuality> = _quality.asStateFlow()

    @Volatile
    private var initialized = false

    fun ensureLoaded(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val saved = prefs.getString(KEY_QUALITY, null)
            _quality.value = AscensionGraphicsQuality.fromId(saved)
            initialized = true
        }
    }

    fun setQuality(context: Context, tier: AscensionGraphicsQuality) {
        _quality.value = tier
        initialized = true
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_QUALITY, tier.id)
            .apply()
    }
}
