package com.aman.auramusic.ui.theme.engine

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.aman.auramusic.ui.theme.AuraGlassConfig
import com.aman.auramusic.ui.theme.LocalAuraGlassConfig
import com.aman.auramusic.ui.theme.auratokens.LocalAuraThemeTokens
import com.aman.auramusic.ui.theme.auratokens.componentTokens
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aman.auramusic.data.model.ThemeMode
import com.aman.auramusic.ui.applemusic.AuraAppSkin

enum class ThemePreset(
    val legacySkin: AuraAppSkin,
    val title: String,
    val tagline: String,
    val description: String = tagline
) {
    AURA_DEFAULT(
        legacySkin = AuraAppSkin.AURA,
        title = "Aura Music",
        tagline = "Editorial Darkroom & Iris Glass",
        description = "Charcoal room canvas with soft lavender-iris accents and floating glass controls."
    ),
    APPLE_MUSIC(
        legacySkin = AuraAppSkin.APPLE_MUSIC,
        title = "Apple Music",
        tagline = "Pure Canvas & iOS Glass",
        description = "Crisp editorial galleries, translucent frosted glass docks, and vibrant vermilion highlights."
    ),
    YOUTUBE_MUSIC(
        legacySkin = AuraAppSkin.YOUTUBE_MUSIC,
        title = "YouTube Music",
        tagline = "Mood Chips & Speed Dial",
        description = "Obsidian streaming stage with quick mood pills, stacked picks, and punchy crimson accents."
    ),
    SPOTIFY(
        legacySkin = AuraAppSkin.SPOTIFY,
        title = "Spotify",
        tagline = "Charcoal Grid & Emerald Green",
        description = "High-contrast charcoal surfaces, compact mix tiles, and signature vivid emerald controls."
    );

    companion object {
        fun fromLegacySkin(skin: AuraAppSkin): ThemePreset = when (skin) {
            AuraAppSkin.AURA -> AURA_DEFAULT
            AuraAppSkin.APPLE_MUSIC -> APPLE_MUSIC
            AuraAppSkin.YOUTUBE_MUSIC -> YOUTUBE_MUSIC
            AuraAppSkin.SPOTIFY -> SPOTIFY
        }

        fun fromKey(key: String?): ThemePreset = entries.firstOrNull {
            it.name.equals(key, ignoreCase = true) || it.legacySkin.name.equals(key, ignoreCase = true)
        } ?: AURA_DEFAULT
    }
}

@Immutable
data class ThemeTokens(
    val preset: ThemePreset,
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val elevatedSurface: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val tertiaryText: Color,
    val accent: Color,
    val accentSecondary: Color,
    val onAccent: Color,
    val activeNavigation: Color,
    val inactiveNavigation: Color,
    val navBarBackground: Color,
    val divider: Color,
    val cardBackground: Color,
    val cardBorder: Color,
    val buttonBackground: Color,
    val buttonContent: Color,
    val playbackControlTint: Color,
    val playbackPrimaryButton: Color,
    val playbackPrimaryContent: Color,
    val progressActive: Color,
    val progressTrack: Color,
    val miniPlayerBackground: Color,
    val playerBackground: Color,
    val playerGradientTop: Color,
    val playerGradientBottom: Color,
    val inputBackground: Color,
    val chipSelectedBackground: Color,
    val chipSelectedText: Color,
    val chipUnselectedBackground: Color,
    val chipUnselectedText: Color,
    val dialogBackground: Color,
    val bottomSheetBackground: Color,
    val glassFillTop: Color,
    val glassFillBottom: Color,
    val glassDarkFillTop: Color,
    val glassDarkFillBottom: Color,
    val glassBorderHighlight: Color,
    val glassBorderSubtle: Color,
    val usesDockedChrome: Boolean,
    val supportsIosPlayerStyleToggle: Boolean
)

@Immutable
data class ThemeShapes(
    val cardCorner: Dp,
    val artworkLargeCorner: Dp,
    val artworkSmallCorner: Dp,
    val chipCorner: Dp,
    val cardShape: Shape = RoundedCornerShape(cardCorner),
    val artworkLargeShape: Shape = RoundedCornerShape(artworkLargeCorner),
    val artworkSmallShape: Shape = RoundedCornerShape(artworkSmallCorner),
    val chipShape: Shape = RoundedCornerShape(chipCorner),
    val buttonShape: Shape = RoundedCornerShape(24.dp),
    val bottomSheetShape: Shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
)

@Immutable
data class ThemeTypography(
    val screenHeader: TextStyle,
    val sectionTitle: TextStyle,
    val cardTitle: TextStyle,
    val cardSubtitle: TextStyle,
    val label: TextStyle
) {
    fun toMaterialTypography(): Typography = Typography(
        headlineLarge = screenHeader,
        titleLarge = sectionTitle,
        titleMedium = cardTitle,
        bodyMedium = cardSubtitle,
        labelMedium = label
    )
}

val LocalThemeTokens = staticCompositionLocalOf<ThemeTokens> {
    ThemePaletteFactory.tokensFor(ThemePreset.AURA_DEFAULT, isDark = true)
}

val LocalThemeShapes = staticCompositionLocalOf<ThemeShapes> {
    ThemePaletteFactory.shapesFor(ThemePreset.AURA_DEFAULT)
}

val LocalThemeTypography = staticCompositionLocalOf<ThemeTypography> {
    ThemePaletteFactory.typographyFor(ThemePreset.AURA_DEFAULT)
}

enum class NavBarStyle(
    val key: String,
    val title: String,
    val subtitle: String
) {
    LIQUID_CAPSULE(
        key = "liquid_capsule",
        title = "Glass Dock",
        subtitle = "Floating refractive glass capsule & Search orb across every theme"
    ),
    DOCKED_CLASSIC(
        key = "docked_classic",
        title = "Classic Docked",
        subtitle = "Edge-to-edge traditional docked navigation bar"
    );

    companion object {
        fun fromKey(key: String?): NavBarStyle = entries.firstOrNull {
            it.key.equals(key, ignoreCase = true) || it.name.equals(key, ignoreCase = true)
        } ?: LIQUID_CAPSULE
    }
}

fun resolveUsesLiquidCapsule(navBarStyle: NavBarStyle, tokens: ThemeTokens): Boolean = when (navBarStyle) {
    NavBarStyle.LIQUID_CAPSULE -> true
    NavBarStyle.DOCKED_CLASSIC -> false
}

val LocalThemeMode = staticCompositionLocalOf { ThemeMode.DARK }

val LocalNavBarStyle = staticCompositionLocalOf { NavBarStyle.LIQUID_CAPSULE }

object ThemeProvider {
    val tokens: ThemeTokens
        @Composable
        @ReadOnlyComposable
        get() = LocalThemeTokens.current

    val shapes: ThemeShapes
        @Composable
        @ReadOnlyComposable
        get() = LocalThemeShapes.current

    val typography: ThemeTypography
        @Composable
        @ReadOnlyComposable
        get() = LocalThemeTypography.current

    val mode: ThemeMode
        @Composable
        @ReadOnlyComposable
        get() = LocalThemeMode.current

    val navBarStyle: NavBarStyle
        @Composable
        @ReadOnlyComposable
        get() = LocalNavBarStyle.current

    val usesLiquidCapsule: Boolean
        @Composable
        @ReadOnlyComposable
        get() = resolveUsesLiquidCapsule(LocalNavBarStyle.current, LocalThemeTokens.current)
}

@Composable
fun AuraThemeProvider(
    preset: ThemePreset,
    themeMode: ThemeMode,
    navBarStyle: NavBarStyle = NavBarStyle.LIQUID_CAPSULE,
    glassStyle: AuraGlassStyle = AuraGlassStyle(),
    glassConfig: AuraGlassConfig = AuraGlassConfig.Clear,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val store = rememberPaletteStore()
    val library = store.library
    val palette = library.selections[preset]?.let(library.colors::get)
    val tokens = androidx.compose.runtime.remember(preset, isDark, palette) {
        ThemePaletteFactory.tokensFor(preset, isDark).withPalette(palette)
    }
    val componentTokens = tokens.componentTokens()
    val resolvedGlassConfig = if (componentTokens.isGlassEnabled) {
        glassConfig.normalized()
    } else {
        AuraGlassConfig.OpaqueFallback
    }
    val resolvedGlassStyle = if (componentTokens.isGlassEnabled) {
        resolvedGlassConfig.toGlassStyle(glassStyle, isGlassAllowed = true)
    } else {
        glassStyle.copy(blurDp = 0f, refraction = false, lensHeightDp = 0f, lensAmountDp = 0f, rimOpacity = 0f)
    }
    val shapes = ThemePaletteFactory.shapesFor(preset)
    val typography = ThemePaletteFactory.typographyFor(preset)

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = tokens.accent,
            onPrimary = tokens.onAccent,
            secondary = tokens.accentSecondary,
            onSecondary = tokens.accentSecondary.contrastingInk(),
            background = tokens.background,
            onBackground = tokens.primaryText,
            surface = tokens.surface,
            onSurface = tokens.primaryText,
            surfaceVariant = tokens.elevatedSurface,
            onSurfaceVariant = tokens.secondaryText,
            surfaceContainerLowest = tokens.background,
            surfaceContainerLow = tokens.surface,
            surfaceContainer = tokens.surface,
            surfaceContainerHigh = tokens.dialogBackground,
            surfaceContainerHighest = tokens.elevatedSurface,
            error = Color(0xFFFF6961),
            onError = Color.Black,
            outline = tokens.tertiaryText,
            outlineVariant = tokens.divider
        )
    } else {
        lightColorScheme(
            primary = tokens.accent,
            onPrimary = tokens.onAccent,
            secondary = tokens.accentSecondary,
            onSecondary = tokens.accentSecondary.contrastingInk(),
            background = tokens.background,
            onBackground = tokens.primaryText,
            surface = tokens.surface,
            onSurface = tokens.primaryText,
            surfaceVariant = tokens.elevatedSurface,
            onSurfaceVariant = tokens.secondaryText,
            surfaceContainerLowest = tokens.background,
            surfaceContainerLow = tokens.surface,
            surfaceContainer = tokens.surface,
            surfaceContainerHigh = tokens.dialogBackground,
            surfaceContainerHighest = tokens.elevatedSurface,
            error = Color(0xFFB91C1C),
            onError = Color.White,
            outline = tokens.tertiaryText,
            outlineVariant = tokens.divider
        )
    }

    CompositionLocalProvider(
        LocalPaletteStore provides store,
        LocalThemeTokens provides tokens,
        LocalAuraThemeTokens provides componentTokens,
        LocalThemeShapes provides shapes,
        LocalThemeTypography provides typography,
        LocalThemeMode provides themeMode,
        LocalNavBarStyle provides navBarStyle,
        LocalAuraGlassStyle provides resolvedGlassStyle,
        LocalAuraGlassConfig provides resolvedGlassConfig
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography.toMaterialTypography(),
            content = content
        )
    }
}
