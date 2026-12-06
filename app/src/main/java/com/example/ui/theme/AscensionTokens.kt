package com.example.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

// =============================================================================
// ASCENSION 3.0 — CENTRALIZED DESIGN SYSTEM TOKENS
// Spacing (8dp grid + 4dp subdivisions), Elevation, Icons, Gradients,
// Motion Durations & Easing, Graphics Quality Tiers, and WCAG Contrast Helpers.
// =============================================================================

@Immutable
data class AscensionSpacing(
    val xxs: Dp = 4.dp,
    val xs: Dp = 8.dp,
    val sm: Dp = 12.dp,
    val md: Dp = 16.dp,
    val lg: Dp = 24.dp,
    val xl: Dp = 32.dp,
    val xxl: Dp = 48.dp,
    val screenHorizontal: Dp = 16.dp,
    val cardPadding: Dp = 16.dp,
    val sectionGap: Dp = 16.dp,
    val itemGap: Dp = 12.dp,
    val minTouchTarget: Dp = 48.dp,
    val maxReadableWidth: Dp = 600.dp,
    /** Golden-ratio proportion (~1.618f) reserved selectively for hero artwork/banners. */
    val goldenRatio: Float = 1.618f
)

@Immutable
data class AscensionElevation(
    val flat: Dp = 0.dp,
    val surface: Dp = 1.dp,
    val raised: Dp = 3.dp,
    val overlay: Dp = 6.dp,
    val modal: Dp = 10.dp
)

@Immutable
data class AscensionIconSizes(
    val xs: Dp = 14.dp,
    val sm: Dp = 18.dp,
    val md: Dp = 22.dp,
    val lg: Dp = 28.dp,
    val hero: Dp = 40.dp
)

/**
 * Centralized Motion System obeying Section 20 duration budgets and Android reduced-motion settings.
 */
@Immutable
data class AscensionMotion(
    val reducedMotion: Boolean = false,
    val pressMs: Int = 100,          // 80–120ms
    val selectionMs: Int = 150,      // 120–180ms
    val tabMs: Int = 220,            // 180–250ms
    val cardExpandMs: Int = 250,     // 200–300ms
    val pageMs: Int = 280,           // 200–350ms
    val sheetMs: Int = 300,          // 250–350ms
    val progressMs: Int = 450,       // 300–600ms
    val xpMs: Int = 600,             // 400–800ms
    val celebrationMs: Int = 1100,   // 800–1,500ms
    val rankCinematicMs: Int = 2800, // 2–4 seconds (always skippable)
    val standardEasing: Easing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f),
    val decelerateEasing: Easing = CubicBezierEasing(0.0f, 0.0f, 0.2f, 1.0f),
    val accelerateEasing: Easing = CubicBezierEasing(0.3f, 0.0f, 1.0f, 1.0f)
) {
    /** Returns 0ms when reduced motion is active so UI remains instantaneous and comfortable. */
    fun duration(targetMs: Int): Int = if (reducedMotion) 0 else targetMs

    fun <T> standardTween(targetMs: Int) = tween<T>(
        durationMillis = duration(targetMs),
        easing = standardEasing
    )

    fun <T> progressTween() = tween<T>(
        durationMillis = duration(progressMs),
        easing = decelerateEasing
    )

    fun <T> xpTween() = tween<T>(
        durationMillis = duration(xpMs),
        easing = decelerateEasing
    )

    fun <T> snappySpring() = spring<T>(
        dampingRatio = if (reducedMotion) Spring.DampingRatioNoBouncy else Spring.DampingRatioMediumBouncy,
        stiffness = if (reducedMotion) Spring.StiffnessHigh else Spring.StiffnessMediumLow
    )
}

/**
 * 3D & Visual Performance Tiers (Section 21).
 * Balanced is the default; Performance uses static previews and simplified lighting.
 */
enum class AscensionGraphicsQuality(
    val id: String,
    val label: String,
    val subtitle: String,
    val target3dFps: Int,
    val enableRealtime3D: Boolean,
    val enableDynamicLighting: Boolean,
    val enableAmbientEffects: Boolean
) {
    PERFORMANCE(
        id = "PERFORMANCE",
        label = "Performance",
        subtitle = "Reduced animations, static previews, lowest battery & thermal load",
        target3dFps = 0,
        enableRealtime3D = false,
        enableDynamicLighting = false,
        enableAmbientEffects = false
    ),
    BALANCED(
        id = "BALANCED",
        label = "Balanced",
        subtitle = "Default — smooth 60 FPS UI with adaptive 30–60 FPS 3D rendering",
        target3dFps = 45,
        enableRealtime3D = true,
        enableDynamicLighting = true,
        enableAmbientEffects = true
    ),
    ULTRA(
        id = "ULTRA",
        label = "Ultra",
        subtitle = "High-refresh 60 FPS 3D rendering, enhanced metallic lighting & cosmetics",
        target3dFps = 60,
        enableRealtime3D = true,
        enableDynamicLighting = true,
        enableAmbientEffects = true
    );

    companion object {
        fun fromId(raw: String?): AscensionGraphicsQuality =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) } ?: BALANCED
    }
}

@Immutable
data class AscensionGraphicsConfig(
    val quality: AscensionGraphicsQuality = AscensionGraphicsQuality.BALANCED,
    val reducedMotion: Boolean = false
) {
    val allowRealtime3D: Boolean get() = quality.enableRealtime3D
    val allowAmbientEffects: Boolean get() = quality.enableAmbientEffects && !reducedMotion
    val allowDynamicLighting: Boolean get() = quality.enableDynamicLighting
}

/**
 * Controlled cinematic gradients — zero muddy green tints, zero noisy neon glow.
 */
object AscensionGradients {
    fun heroSurface(colors: BeastExtendedColors): Brush = Brush.linearGradient(
        colors = if (colors.isDark) {
            listOf(
                colors.cardElevated,
                colors.cardBg,
                colors.background
            )
        } else {
            listOf(
                colors.cardBg,
                colors.cardElevated
            )
        }
    )

    fun metallicGoldSheen(colors: BeastExtendedColors): Brush = Brush.linearGradient(
        colors = listOf(
            colors.champagneGold,
            colors.spartanGold,
            colors.spartanGold.copy(alpha = 0.85f)
        )
    )

    fun metallicCardBorder(colors: BeastExtendedColors, accent: Color = colors.spartanGold): Brush =
        Brush.linearGradient(
            colors = listOf(
                accent.copy(alpha = 0.55f),
                colors.border,
                colors.border.copy(alpha = 0.4f)
            )
        )

    fun xpBarFill(colors: BeastExtendedColors): Brush = Brush.horizontalGradient(
        colors = listOf(
            colors.spartanGold,
            colors.champagneGold,
            colors.lime
        )
    )

    fun systemAccentBar(colors: BeastExtendedColors): Brush = Brush.horizontalGradient(
        colors = listOf(
            colors.systemBlue,
            colors.violet
        )
    )

    fun membershipCardSurface(colors: BeastExtendedColors): Brush = Brush.linearGradient(
        colors = if (colors.isDark) {
            listOf(
                Color(0xFF1D212D),
                Color(0xFF12141B),
                Color(0xFF1A160E)
            )
        } else {
            listOf(
                Color(0xFFFFFFFF),
                Color(0xFFF3EFE2)
            )
        }
    )
}

/**
 * WCAG 2.1 contrast ratio utilities for automated accessibility verification in unit tests.
 */
object AscensionAccessibility {
    fun relativeLuminance(color: Color): Double {
        fun channel(v: Float): Double {
            val d = v.toDouble()
            return if (d <= 0.03928) d / 12.92 else ((d + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(color.red) +
            0.7152 * channel(color.green) +
            0.0722 * channel(color.blue)
    }

    fun contrastRatio(foreground: Color, background: Color): Double {
        val l1 = relativeLuminance(foreground)
        val l2 = relativeLuminance(background)
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    fun meetsNormalTextAa(foreground: Color, background: Color): Boolean =
        contrastRatio(foreground, background) >= 4.5

    fun meetsLargeTextOrControlAa(foreground: Color, background: Color): Boolean =
        contrastRatio(foreground, background) >= 3.0
}

val LocalAscensionSpacing = staticCompositionLocalOf { AscensionSpacing() }
val LocalAscensionElevation = staticCompositionLocalOf { AscensionElevation() }
val LocalAscensionIconSizes = staticCompositionLocalOf { AscensionIconSizes() }
val LocalAscensionMotion = staticCompositionLocalOf { AscensionMotion() }
val LocalAscensionGraphicsConfig = staticCompositionLocalOf { AscensionGraphicsConfig() }
