package com.aman.auramusic.ui.applemusic

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class AuraAppSkin(val key: String, val displayName: String, val subtitle: String) {
    AURA("aura", "Aura Theme", "Aura Liquid Glass"),
    APPLE_MUSIC("apple_music", "Apple Music", "Crimson & iOS Glass"),
    YOUTUBE_MUSIC("youtube_music", "YouTube Music", "YTM Dark & Red"),
    SPOTIFY("spotify", "Spotify", "Emerald & Charcoal");

    companion object {
        fun fromKey(key: String?): AuraAppSkin =
            entries.firstOrNull { it.key == key } ?: AURA
    }
}

/**
 * Design tokens inspired by Apple Music on iOS 26 / 27 ("Liquid Glass"),
 * dynamically themed across Aura Theme, Apple Music, YouTube Music, and Spotify.
 */
object AppleMusicTokens {
    var activeSkin by mutableStateOf(AuraAppSkin.AURA)
        private set
    var isDarkMode by mutableStateOf(true)
        private set

    var BackgroundPrimary by mutableStateOf(Color(0xFF0A0A0C))
        private set
    var BackgroundElevated by mutableStateOf(Color(0xFF141418))
        private set

    var AccentRed by mutableStateOf(Color(0xFFFA2D48))
        private set
    var AccentPink by mutableStateOf(Color(0xFFFF375F))
        private set

    var TextPrimary by mutableStateOf(Color(0xFFFFFFFF))
        private set
    var TextSecondary by mutableStateOf(Color(0xB3EBEBF5)) // 70%
        private set
    var TextTertiary by mutableStateOf(Color(0x66EBEBF5))  // 40%
        private set

    // Liquid Glass surface colors
    var GlassFillTop by mutableStateOf(Color(0x42FFFFFF))
        private set
    var GlassFillBottom by mutableStateOf(Color(0x1EFFFFFF))
        private set
    var GlassDarkFillTop by mutableStateOf(Color(0xD924242C))
        private set
    var GlassDarkFillBottom by mutableStateOf(Color(0xBF16161C))
        private set

    var SurfaceCard by mutableStateOf(Color(0xFF1A1A22))
        private set
    var SurfaceChip by mutableStateOf(Color(0x26FFFFFF))
        private set

    var GlassBorderHighlight by mutableStateOf(Color(0x66FFFFFF))
        private set
    var GlassBorderSubtle by mutableStateOf(Color(0x26FFFFFF))
        private set

    val activeSpec
        get() = com.aman.auramusic.ui.applemusic.skins.ThemeSkinRegistry.specFor(activeSkin)

    var DividerColor by mutableStateOf(Color(0x1FFFFFFF))
        private set
    var MiniPlayerBackground by mutableStateOf(Color(0xD9202028))
        private set
    var NavBarBackground by mutableStateOf(Color(0xD918181E))
        private set
    var ButtonBackground by mutableStateOf(Color.White)
        private set
    var ButtonContent by mutableStateOf(Color.Black)
        private set
    var ChipSelectedBackground by mutableStateOf(Color.White)
        private set
    var ChipSelectedText by mutableStateOf(Color.Black)
        private set

    var NavBarStyleMode by mutableStateOf(com.aman.auramusic.ui.theme.engine.NavBarStyle.LIQUID_CAPSULE)
        private set
    var usesLiquidCapsule by mutableStateOf(true)
        private set

    fun applyTheme(
        tokens: com.aman.auramusic.ui.theme.engine.ThemeTokens,
        shapes: com.aman.auramusic.ui.theme.engine.ThemeShapes,
        navBarStyle: com.aman.auramusic.ui.theme.engine.NavBarStyle = NavBarStyleMode
    ) {
        activeSkin = tokens.preset.legacySkin
        isDarkMode = tokens.isDark
        NavBarStyleMode = navBarStyle
        usesLiquidCapsule = com.aman.auramusic.ui.theme.engine.resolveUsesLiquidCapsule(navBarStyle, tokens)
        BackgroundPrimary = tokens.background
        BackgroundElevated = tokens.elevatedSurface
        SurfaceCard = tokens.cardBackground
        SurfaceChip = tokens.chipUnselectedBackground
        AccentRed = tokens.accent
        AccentPink = tokens.accentSecondary
        TextPrimary = tokens.primaryText
        TextSecondary = tokens.secondaryText
        TextTertiary = tokens.tertiaryText
        GlassFillTop = tokens.glassFillTop
        GlassFillBottom = tokens.glassFillBottom
        GlassDarkFillTop = tokens.glassDarkFillTop
        GlassDarkFillBottom = tokens.glassDarkFillBottom
        GlassBorderHighlight = tokens.glassBorderHighlight
        GlassBorderSubtle = tokens.glassBorderSubtle
        DividerColor = tokens.divider
        MiniPlayerBackground = tokens.miniPlayerBackground
        NavBarBackground = tokens.navBarBackground
        ButtonBackground = tokens.buttonBackground
        ButtonContent = tokens.buttonContent
        ChipSelectedBackground = tokens.chipSelectedBackground
        ChipSelectedText = tokens.chipSelectedText
        CornerRadiusCard = shapes.cardCorner
        CornerRadiusArtworkLarge = shapes.artworkLargeCorner
        CornerRadiusArtworkSmall = shapes.artworkSmallCorner
        CornerRadiusChip = shapes.chipCorner
    }

    fun applySkin(skin: AuraAppSkin, isDark: Boolean = isDarkMode) {
        val preset = com.aman.auramusic.ui.theme.engine.ThemePreset.fromLegacySkin(skin)
        applyTheme(
            tokens = com.aman.auramusic.ui.theme.engine.ThemePaletteFactory.tokensFor(preset, isDark),
            shapes = com.aman.auramusic.ui.theme.engine.ThemePaletteFactory.shapesFor(preset)
        )
    }

    val usesDockedChrome: Boolean
        get() = activeSpec.usesDockedChrome

    val CornerRadiusPill = 28.dp
    var CornerRadiusCard by mutableStateOf(24.dp)
        private set
    var CornerRadiusArtworkLarge by mutableStateOf(20.dp)
        private set
    var CornerRadiusArtworkSmall by mutableStateOf(8.dp)
        private set
    var CornerRadiusChip by mutableStateOf(20.dp)
        private set

    val BottomBarHeight = 56.dp
    val MiniPlayerHeight = 58.dp
}

@Immutable
data class AppleMusicTrackUi(
    val title: String = "Not Playing",
    val artist: String = "Select a song to play",
    val album: String = "",
    val artworkUrl: String? = null,
    val progress: Float = 0f,
    val currentFormatted: String = "0:00",
    val durationFormatted: String = "--:--",
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val qualityBadge: String = "AAC",
    val qualityDetail: String = "320 kbps AAC • Direct Stream",
    val availabilitySong: com.aman.auramusic.online.model.OnlineSong? = null
)

/**
 * Reusable iOS 26 Liquid Glass surface modifier with translucent gradient fill
 * and a subtle specular top-edge border.
 */
fun Modifier.liquidGlass(
    shape: Shape = RoundedCornerShape(AppleMusicTokens.CornerRadiusCard),
    darkTint: Boolean = true,
    elevation: Dp = 12.dp
): Modifier {
    val fillBrush = if (darkTint) {
        Brush.verticalGradient(
            colors = listOf(
                AppleMusicTokens.GlassDarkFillTop,
                AppleMusicTokens.GlassDarkFillBottom
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                AppleMusicTokens.GlassFillTop,
                AppleMusicTokens.GlassFillBottom
            )
        )
    }

    val borderBrush = Brush.verticalGradient(
        colors = listOf(
            AppleMusicTokens.GlassBorderHighlight,
            AppleMusicTokens.GlassBorderSubtle
        )
    )

    return this
        .then(
            if (elevation > 0.dp) {
                Modifier.shadow(
                    elevation = elevation,
                    shape = shape,
                    ambientColor = Color.Black.copy(alpha = 0.45f),
                    spotColor = Color.Black.copy(alpha = 0.45f)
                )
            } else {
                Modifier
            }
        )
        .clip(shape)
        .background(fillBrush)
        .border(width = 0.8.dp, brush = borderBrush, shape = shape)
}
