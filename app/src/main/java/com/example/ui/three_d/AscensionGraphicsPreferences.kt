package com.example.ui.three_d

import android.content.Context
import androidx.core.content.edit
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
    private const val KEY_ANATOMICAL_PROFILE = "anatomical_model_profile"

    private val _quality = MutableStateFlow(AscensionGraphicsQuality.BALANCED)
    val quality: StateFlow<AscensionGraphicsQuality> = _quality.asStateFlow()

    /**
     * Independently selectable anatomical model proportion frame (Neutral / Masculine / Feminine).
     * Never coupled to user gender identity or physiological equation settings.
     */
    private val _anatomicalProfile = MutableStateFlow(AnatomicalModelProfile.NEUTRAL)
    val anatomicalProfile: StateFlow<AnatomicalModelProfile> = _anatomicalProfile.asStateFlow()

    @Volatile
    private var initialized = false

    fun ensureLoaded(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            _quality.value = AscensionGraphicsQuality.fromId(prefs.getString(KEY_QUALITY, null))
            _anatomicalProfile.value = AnatomicalModelProfile.fromId(prefs.getString(KEY_ANATOMICAL_PROFILE, null))
            initialized = true
        }
    }

    fun setQuality(context: Context, tier: AscensionGraphicsQuality) {
        _quality.value = tier
        initialized = true
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit {
                putString(KEY_QUALITY, tier.id)
            }
    }

    fun setAnatomicalProfile(context: Context, profile: AnatomicalModelProfile) {
        _anatomicalProfile.value = profile
        initialized = true
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit {
                putString(KEY_ANATOMICAL_PROFILE, profile.id)
            }
    }
}
