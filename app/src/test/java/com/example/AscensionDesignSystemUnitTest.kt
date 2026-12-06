package com.example

import androidx.compose.ui.graphics.Color
import com.example.core.AscensionEngine
import com.example.ui.theme.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AscensionDesignSystemUnitTest {

    @Test
    fun `obsidian ascension default theme matches exact specification tokens with zero green-tinted cards`() {
        val spec = resolveThemeSpec(themeId = "beast_lime", darkTheme = true)
        assertEquals(Color(0xFF08090D), spec.scheme.background)
        assertEquals(Color(0xFF12141B), spec.extended.cardBg)
        assertEquals(Color(0xFF1B1F29), spec.extended.cardElevated)
        assertEquals(Color(0xFFD4AF37), spec.extended.spartanGold)
        assertEquals(Color(0xFFF5D87A), spec.extended.champagneGold)
        assertEquals(Color(0xFF38BDF8), spec.extended.systemBlue)
        assertEquals(Color(0xFFB9F542), spec.extended.lime)
        assertEquals(Color(0xFFA78BFA), spec.extended.violet)
        assertEquals(Color(0xFF34D399), spec.extended.emerald)
        assertEquals(Color(0xFFEF4444), spec.extended.crimson)
        assertEquals(Color(0xFFF4F4F5), spec.extended.textPrimary)
        assertEquals(Color(0xFFA1A1AA), spec.extended.textMuted)

        // Ensure neutral obsidian slate cards are NOT green-tinted (blue channel >= green channel)
        assertTrue(spec.extended.cardBg.blue >= spec.extended.cardBg.green)
        assertTrue(spec.extended.cardElevated.blue >= spec.extended.cardElevated.green)
    }

    @Test
    fun `all 7 unlockable themes satisfy WCAG AA contrast ratios in both dark and light modes`() {
        assertEquals(7, BeastThemeCatalog.size)
        BeastThemeCatalog.forEach { option ->
            listOf(true, false).forEach { isDark ->
                val spec = resolveThemeSpec(option.id, darkTheme = isDark)
                val primaryOnBg = AscensionAccessibility.contrastRatio(spec.extended.textPrimary, spec.scheme.background)
                val primaryOnCard = AscensionAccessibility.contrastRatio(spec.extended.textPrimary, spec.extended.cardBg)
                val mutedOnBg = AscensionAccessibility.contrastRatio(spec.extended.textMuted, spec.scheme.background)
                val mutedOnCard = AscensionAccessibility.contrastRatio(spec.extended.textMuted, spec.extended.cardBg)
                val accentOnCard = AscensionAccessibility.contrastRatio(spec.scheme.primary, spec.extended.cardBg)

                assertTrue(
                    "Theme ${option.id} (dark=$isDark) primary text on bg failed WCAG AA: $primaryOnBg",
                    primaryOnBg >= 4.5
                )
                assertTrue(
                    "Theme ${option.id} (dark=$isDark) primary text on card failed WCAG AA: $primaryOnCard",
                    primaryOnCard >= 4.5
                )
                assertTrue(
                    "Theme ${option.id} (dark=$isDark) secondary text on bg failed WCAG AA: $mutedOnBg",
                    mutedOnBg >= 4.5
                )
                assertTrue(
                    "Theme ${option.id} (dark=$isDark) secondary text on card failed WCAG AA: $mutedOnCard",
                    mutedOnCard >= 4.5
                )
                assertTrue(
                    "Theme ${option.id} (dark=$isDark) primary accent control on card failed 3:1: $accentOnCard",
                    accentOnCard >= 3.0
                )
            }
        }
    }

    @Test
    fun `motion tokens respect duration budgets and collapse to 0ms when reduced motion is enabled`() {
        val normal = AscensionMotion(reducedMotion = false)
        assertTrue(normal.pressMs in 80..120)
        assertTrue(normal.selectionMs in 120..180)
        assertTrue(normal.tabMs in 180..250)
        assertTrue(normal.cardExpandMs in 200..300)
        assertTrue(normal.pageMs in 200..350)
        assertTrue(normal.sheetMs in 250..350)
        assertTrue(normal.progressMs in 300..600)
        assertTrue(normal.xpMs in 400..800)
        assertTrue(normal.celebrationMs in 800..1500)
        assertTrue(normal.rankCinematicMs in 2000..4000)
        assertEquals(normal.xpMs, normal.duration(normal.xpMs))

        val reduced = AscensionMotion(reducedMotion = true)
        assertEquals(0, reduced.duration(reduced.pressMs))
        assertEquals(0, reduced.duration(reduced.xpMs))
        assertEquals(0, reduced.duration(reduced.rankCinematicMs))
    }

    @Test
    fun `graphics quality tiers default to balanced and disable realtime 3D in performance mode`() {
        assertEquals(AscensionGraphicsQuality.BALANCED, AscensionGraphicsQuality.fromId(null))
        assertEquals(AscensionGraphicsQuality.BALANCED, AscensionGraphicsQuality.fromId("unknown"))
        assertFalse(AscensionGraphicsConfig(AscensionGraphicsQuality.PERFORMANCE).allowRealtime3D)
        assertTrue(AscensionGraphicsConfig(AscensionGraphicsQuality.BALANCED).allowRealtime3D)
        assertEquals(60, AscensionGraphicsQuality.ULTRA.target3dFps)
        assertFalse(AscensionGraphicsConfig(AscensionGraphicsQuality.ULTRA, reducedMotion = true).allowAmbientEffects)
    }

    @Test
    fun `all 10 character ranks and XP thresholds remain untouched`() {
        val expected = listOf(0, 500, 1500, 2500, 5000, 10000, 20000, 35000, 50000, 100000)
        assertEquals(expected, AscensionEngine.defaultRankSpecs.map { it.defaultXp })
        assertEquals(10, AscensionEngine.defaultRankSpecs.size)
        assertEquals("Initiate", AscensionEngine.defaultRankSpecs.first().name)
        assertEquals("Living Legacy", AscensionEngine.defaultRankSpecs.last().name)
    }
}
