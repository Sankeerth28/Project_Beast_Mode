package com.example.ui.theme

import android.provider.Settings
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

data class BeastThemeOption(
    val id: String,
    val name: String,
    val subtitle: String,
    val requiredRankName: String,
    val requiredRankLevel: Int,
    val previewAccent: Color,
    val previewSecondary: Color
)

/**
 * Preserves all 7 existing theme IDs so stored Room settings & rank unlocks stay 100% compatible,
 * upgrading the default (`beast_lime`) to Obsidian Ascension with neutral charcoal surfaces & metallic gold.
 */
val BeastThemeCatalog: List<BeastThemeOption> = listOf(
    BeastThemeOption(
        id = "beast_lime",
        name = "Obsidian Ascension",
        subtitle = "Obsidian charcoal + Spartan Gold & Beast Lime (Default)",
        requiredRankName = "Initiate",
        requiredRankLevel = 1,
        previewAccent = SpartanGold,
        previewSecondary = BeastLime
    ),
    BeastThemeOption(
        id = "spartan_gold",
        name = "Spartan Gold",
        subtitle = "Deep obsidian bronze + brushed champagne gold",
        requiredRankName = "Warrior",
        requiredRankLevel = 3,
        previewAccent = ChampagneGold,
        previewSecondary = SpartanGold
    ),
    BeastThemeOption(
        id = "obsidian_black",
        name = "Obsidian Black",
        subtitle = "Pure AMOLED stealth + crisp platinum & gold",
        requiredRankName = "Spartan",
        requiredRankLevel = 4,
        previewAccent = Color(0xFFE4E4E7),
        previewSecondary = SpartanGold
    ),
    BeastThemeOption(
        id = "titan_crimson",
        name = "Titan Crimson",
        subtitle = "Carbon obsidian + Titan crimson ember & gold",
        requiredRankName = "Titan",
        requiredRankLevel = 5,
        previewAccent = Color(0xFFF87171),
        previewSecondary = ChampagneGold
    ),
    BeastThemeOption(
        id = "olympian_blue",
        name = "Olympian Blue",
        subtitle = "Midnight Aegean obsidian + System Blue & gold",
        requiredRankName = "Olympian",
        requiredRankLevel = 6,
        previewAccent = SystemBlue,
        previewSecondary = SpartanGold
    ),
    BeastThemeOption(
        id = "emerald_ascension",
        name = "Emerald Ascension",
        subtitle = "Neutral obsidian + Recovery Emerald & Spartan Gold",
        requiredRankName = "Ascendant",
        requiredRankLevel = 7,
        previewAccent = RecoveryEmerald,
        previewSecondary = SpartanGold
    ),
    BeastThemeOption(
        id = "greek_marble",
        name = "Greek Marble",
        subtitle = "Classical obsidian slate + warm antique gold",
        requiredRankName = "Demigod",
        requiredRankLevel = 8,
        previewAccent = Color(0xFFE3BE69),
        previewSecondary = BeastLime
    )
)

@Immutable
data class BeastExtendedColors(
    // Preserved legacy semantic fields (100% compatible across all 29 routes)
    val lime: Color,
    val gold: Color,
    val hydration: Color,
    val recovery: Color,
    val warning: Color,
    val success: Color,
    val cardBg: Color,
    val cardElevated: Color,
    val border: Color,
    val textMuted: Color,
    val isDark: Boolean,
    // Ascension 3.0 extended semantic tokens
    val background: Color = ObsidianBackground,
    val surface: Color = cardBg,
    val spartanGold: Color = SpartanGold,
    val champagneGold: Color = ChampagneGold,
    val systemBlue: Color = SystemBlue,
    val violet: Color = AscensionViolet,
    val emerald: Color = RecoveryEmerald,
    val crimson: Color = TitanCrimson,
    val textPrimary: Color = if (isDark) ObsidianTextPrimary else BeastTextPrimaryLight,
    val borderAccent: Color = SpartanGold.copy(alpha = 0.42f)
)

val LocalBeastColors = staticCompositionLocalOf {
    BeastExtendedColors(
        lime = BeastLime,
        gold = SpartanGold,
        hydration = SystemBlue,
        recovery = RecoveryAmber,
        warning = TitanCrimson,
        success = RecoveryEmerald,
        cardBg = ObsidianSurface,
        cardElevated = ObsidianElevated,
        border = ObsidianBorder,
        textMuted = ObsidianTextSecondary,
        isDark = true,
        background = ObsidianBackground,
        surface = ObsidianSurface,
        spartanGold = SpartanGold,
        champagneGold = ChampagneGold,
        systemBlue = SystemBlue,
        violet = AscensionViolet,
        emerald = RecoveryEmerald,
        crimson = TitanCrimson,
        textPrimary = ObsidianTextPrimary,
        borderAccent = ObsidianBorderGold
    )
}

val BeastShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

data class ResolvedThemeSpec(
    val scheme: ColorScheme,
    val extended: BeastExtendedColors
)

/**
 * Pure deterministic theme resolver — exposed internally/publicly for WCAG contrast unit tests.
 * Uses strictly neutral obsidian charcoal surfaces (zero green-tinted cards).
 */
fun resolveThemeSpec(themeId: String, darkTheme: Boolean): ResolvedThemeSpec {
    val (
        primaryDark,
        onPrimaryDark,
        containerDark,
        primaryLight,
        containerLight,
        bgDark,
        surfaceDark,
        elevatedDark,
        borderDark,
        secondaryGoldDark,
        limeSignalDark
    ) = when (themeId) {
        "spartan_gold" -> ThemePaletteSpec(
            primaryDark = ChampagneGold,
            onPrimaryDark = Color(0xFF141004),
            containerDark = Color(0xFF2B2412),
            primaryLight = SpartanGoldOnLight,
            containerLight = BeastGoldContainerLight,
            bgDark = Color(0xFF09090C),
            surfaceDark = Color(0xFF13131A),
            elevatedDark = Color(0xFF1D1D26),
            borderDark = Color(0xFF332D1F),
            secondaryGoldDark = SpartanGold,
            limeSignalDark = BeastLime
        )
        "obsidian_black" -> ThemePaletteSpec(
            primaryDark = Color(0xFFE4E4E7),
            onPrimaryDark = Color(0xFF09090B),
            containerDark = Color(0xFF1F222A),
            primaryLight = Color(0xFF18181B),
            containerLight = Color(0xFFE4E4E7),
            bgDark = Color(0xFF040507),
            surfaceDark = Color(0xFF0E1015),
            elevatedDark = Color(0xFF171A22),
            borderDark = Color(0xFF262A35),
            secondaryGoldDark = SpartanGold,
            limeSignalDark = BeastLime
        )
        "titan_crimson" -> ThemePaletteSpec(
            primaryDark = Color(0xFFF87171),
            onPrimaryDark = Color(0xFF1F0707),
            containerDark = Color(0xFF341518),
            primaryLight = Color(0xFFB91C1C),
            containerLight = Color(0xFFFEE2E2),
            bgDark = Color(0xFF0A080A),
            surfaceDark = Color(0xFF141116),
            elevatedDark = Color(0xFF1F1A22),
            borderDark = Color(0xFF34242A),
            secondaryGoldDark = ChampagneGold,
            limeSignalDark = BeastLime
        )
        "olympian_blue" -> ThemePaletteSpec(
            primaryDark = SystemBlue,
            onPrimaryDark = Color(0xFF041724),
            containerDark = SystemBlueContainerDark,
            primaryLight = Color(0xFF0369A1),
            containerLight = Color(0xFFE0F2FE),
            bgDark = Color(0xFF070A10),
            surfaceDark = Color(0xFF101520),
            elevatedDark = Color(0xFF192130),
            borderDark = Color(0xFF253247),
            secondaryGoldDark = SpartanGold,
            limeSignalDark = BeastLime
        )
        "emerald_ascension" -> ThemePaletteSpec(
            primaryDark = RecoveryEmerald,
            onPrimaryDark = Color(0xFF041C14),
            containerDark = Color(0xFF122823),
            primaryLight = Color(0xFF047857),
            containerLight = Color(0xFFD1FAE5),
            // Strictly neutral obsidian slate surfaces — zero muddy green cards!
            bgDark = ObsidianBackground,
            surfaceDark = ObsidianSurface,
            elevatedDark = ObsidianElevated,
            borderDark = Color(0xFF253238),
            secondaryGoldDark = SpartanGold,
            limeSignalDark = RecoveryEmerald
        )
        "greek_marble" -> ThemePaletteSpec(
            primaryDark = Color(0xFFE3BE69),
            onPrimaryDark = Color(0xFF171206),
            containerDark = Color(0xFF2D2618),
            primaryLight = Color(0xFF845E0B),
            containerLight = Color(0xFFF6EBD2),
            bgDark = Color(0xFF0C0B0F),
            surfaceDark = Color(0xFF16151B),
            elevatedDark = Color(0xFF201F27),
            borderDark = Color(0xFF34313C),
            secondaryGoldDark = ChampagneGold,
            limeSignalDark = BeastLime
        )
        else -> ThemePaletteSpec( // Default: Obsidian Ascension ("beast_lime" / "obsidian_ascension")
            primaryDark = SpartanGold,
            onPrimaryDark = Color(0xFF0E0B03),
            containerDark = SpartanGoldContainerDark,
            primaryLight = SpartanGoldOnLight,
            containerLight = BeastGoldContainerLight,
            bgDark = ObsidianBackground,
            surfaceDark = ObsidianSurface,
            elevatedDark = ObsidianElevated,
            borderDark = ObsidianBorder,
            secondaryGoldDark = ChampagneGold,
            limeSignalDark = BeastLime
        )
    }

    return if (darkTheme) {
        ResolvedThemeSpec(
            scheme = darkColorScheme(
                primary = primaryDark,
                onPrimary = onPrimaryDark,
                primaryContainer = containerDark,
                onPrimaryContainer = if (themeId == "beast_lime" || themeId == "obsidian_ascension") ChampagneGold else primaryDark,
                secondary = secondaryGoldDark,
                onSecondary = Color(0xFF141004),
                secondaryContainer = SpartanGoldContainerDark,
                onSecondaryContainer = ChampagneGold,
                tertiary = SystemBlue,
                onTertiary = Color(0xFF031926),
                tertiaryContainer = SystemBlueContainerDark,
                onTertiaryContainer = SystemBlue,
                background = bgDark,
                onBackground = ObsidianTextPrimary,
                surface = surfaceDark,
                onSurface = ObsidianTextPrimary,
                surfaceVariant = elevatedDark,
                onSurfaceVariant = ObsidianTextSecondary,
                surfaceContainerLowest = bgDark,
                surfaceContainerLow = surfaceDark,
                surfaceContainer = surfaceDark,
                surfaceContainerHigh = elevatedDark,
                surfaceContainerHighest = elevatedDark,
                outline = borderDark,
                outlineVariant = borderDark.copy(alpha = 0.6f),
                error = TitanCrimson,
                onError = Color.White
            ),
            extended = BeastExtendedColors(
                lime = if (themeId == "beast_lime" || themeId == "obsidian_ascension") BeastLime else primaryDark,
                gold = secondaryGoldDark,
                hydration = SystemBlue,
                recovery = RecoveryAmber,
                warning = TitanCrimson,
                success = RecoveryEmerald,
                cardBg = surfaceDark,
                cardElevated = elevatedDark,
                border = borderDark,
                textMuted = ObsidianTextSecondary,
                isDark = true,
                background = bgDark,
                surface = surfaceDark,
                spartanGold = SpartanGold,
                champagneGold = ChampagneGold,
                systemBlue = SystemBlue,
                violet = AscensionViolet,
                emerald = RecoveryEmerald,
                crimson = TitanCrimson,
                textPrimary = ObsidianTextPrimary,
                borderAccent = primaryDark.copy(alpha = 0.42f)
            )
        )
    } else {
        val lightBg = if (themeId == "greek_marble") Color(0xFFF7F4EC) else BeastBgLight
        val lightCard = if (themeId == "greek_marble") Color(0xFFFFFDF8) else BeastCardLight
        val lightElev = if (themeId == "greek_marble") Color(0xFFEEE8DA) else BeastCardElevatedLight
        val lightBorder = if (themeId == "greek_marble") Color(0xFFDCD3BF) else BeastBorderLight
        ResolvedThemeSpec(
            scheme = lightColorScheme(
                primary = primaryLight,
                onPrimary = Color.White,
                primaryContainer = containerLight,
                onPrimaryContainer = BeastTextPrimaryLight,
                secondary = SpartanGoldOnLight,
                onSecondary = Color.White,
                secondaryContainer = BeastGoldContainerLight,
                onSecondaryContainer = Color(0xFF3E2D00),
                tertiary = Color(0xFF0284C7),
                onTertiary = Color.White,
                background = lightBg,
                onBackground = BeastTextPrimaryLight,
                surface = lightCard,
                onSurface = BeastTextPrimaryLight,
                surfaceVariant = lightElev,
                onSurfaceVariant = BeastTextMutedLight,
                surfaceContainerLowest = lightCard,
                surfaceContainerLow = lightBg,
                surfaceContainer = lightCard,
                surfaceContainerHigh = lightElev,
                surfaceContainerHighest = lightElev,
                outline = lightBorder,
                error = Color(0xFFDC2626),
                onError = Color.White
            ),
            extended = BeastExtendedColors(
                lime = if (themeId == "beast_lime" || themeId == "obsidian_ascension") BeastLimeOnLight else primaryLight,
                gold = SpartanGoldOnLight,
                hydration = Color(0xFF0284C7),
                recovery = Color(0xFFC2410C),
                warning = Color(0xFFDC2626),
                success = Color(0xFF047857),
                cardBg = lightCard,
                cardElevated = lightElev,
                border = lightBorder,
                textMuted = BeastTextMutedLight,
                isDark = false,
                background = lightBg,
                surface = lightCard,
                spartanGold = SpartanGoldOnLight,
                champagneGold = Color(0xFFB5891C),
                systemBlue = Color(0xFF0284C7),
                violet = Color(0xFF6D28D9),
                emerald = Color(0xFF047857),
                crimson = Color(0xFFDC2626),
                textPrimary = BeastTextPrimaryLight,
                borderAccent = primaryLight.copy(alpha = 0.35f)
            )
        )
    }
}

private data class ThemePaletteSpec(
    val primaryDark: Color,
    val onPrimaryDark: Color,
    val containerDark: Color,
    val primaryLight: Color,
    val containerLight: Color,
    val bgDark: Color,
    val surfaceDark: Color,
    val elevatedDark: Color,
    val borderDark: Color,
    val secondaryGoldDark: Color,
    val limeSignalDark: Color
)

/**
 * Convenience accessor for Ascension 3.0 design-system tokens inside any Composable.
 */
object AscensionTheme {
    val colors: BeastExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalBeastColors.current

    val spacing: AscensionSpacing
        @Composable
        @ReadOnlyComposable
        get() = LocalAscensionSpacing.current

    val elevation: AscensionElevation
        @Composable
        @ReadOnlyComposable
        get() = LocalAscensionElevation.current

    val icons: AscensionIconSizes
        @Composable
        @ReadOnlyComposable
        get() = LocalAscensionIconSizes.current

    val motion: AscensionMotion
        @Composable
        @ReadOnlyComposable
        get() = LocalAscensionMotion.current

    val graphics: AscensionGraphicsConfig
        @Composable
        @ReadOnlyComposable
        get() = LocalAscensionGraphicsConfig.current
}

@Composable
fun BeastModeTheme(
    darkTheme: Boolean = true,
    themeId: String = "beast_lime",
    reducedMotion: Boolean = false,
    graphicsQuality: AscensionGraphicsQuality = AscensionGraphicsQuality.BALANCED,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemAnimationsDisabled = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }
    val effectiveReducedMotion = reducedMotion || systemAnimationsDisabled
    val spec = remember(themeId, darkTheme) {
        resolveThemeSpec(themeId = themeId, darkTheme = darkTheme)
    }
    val motion = remember(effectiveReducedMotion) {
        AscensionMotion(reducedMotion = effectiveReducedMotion)
    }
    val graphicsConfig = remember(graphicsQuality, effectiveReducedMotion) {
        AscensionGraphicsConfig(quality = graphicsQuality, reducedMotion = effectiveReducedMotion)
    }

    CompositionLocalProvider(
        LocalBeastColors provides spec.extended,
        LocalAscensionSpacing provides AscensionSpacing(),
        LocalAscensionElevation provides AscensionElevation(),
        LocalAscensionIconSizes provides AscensionIconSizes(),
        LocalAscensionMotion provides motion,
        LocalAscensionGraphicsConfig provides graphicsConfig
    ) {
        MaterialTheme(
            colorScheme = spec.scheme,
            typography = BeastTypography,
            shapes = BeastShapes
        ) {
            CompositionLocalProvider(
                LocalContentColor provides spec.scheme.onBackground,
                content = content
            )
        }
    }
}
