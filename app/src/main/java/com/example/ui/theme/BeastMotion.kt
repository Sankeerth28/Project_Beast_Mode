package com.example.ui.theme

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween

/**
 * Phase 7E — Centralized Restrained Application-Wide Motion Language.
 *
 * Guidelines:
 * - Crisp, responsive springs & < 320ms transitions that feel tactical, never distracting.
 * - Strictly honors `reducedMotion` and `rpgMicroMotionEnabled` preferences (returns instant 0ms
 *   specs when reduced motion is enabled).
 * - Haptics & SFX remain opt-in and default OFF in `AutomationPreferencesEntity`.
 */
object BeastMotion {
    const val DURATION_INSTANT_MS = 0
    const val DURATION_MICRO_MS = 160
    const val DURATION_STANDARD_MS = 260
    const val DURATION_CEREMONY_MS = 420

    fun <T> standardTween(reducedMotion: Boolean, microMotionEnabled: Boolean = true) =
        tween<T>(
            durationMillis = if (reducedMotion || !microMotionEnabled) DURATION_INSTANT_MS else DURATION_STANDARD_MS,
            easing = FastOutSlowInEasing
        )

    fun <T> microTween(reducedMotion: Boolean, microMotionEnabled: Boolean = true) =
        tween<T>(
            durationMillis = if (reducedMotion || !microMotionEnabled) DURATION_INSTANT_MS else DURATION_MICRO_MS,
            easing = FastOutSlowInEasing
        )

    fun <T> tactileSpring(reducedMotion: Boolean, microMotionEnabled: Boolean = true) =
        if (reducedMotion || !microMotionEnabled) {
            tween<T>(durationMillis = 0)
        } else {
            spring<T>(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMedium
            )
        }
}
