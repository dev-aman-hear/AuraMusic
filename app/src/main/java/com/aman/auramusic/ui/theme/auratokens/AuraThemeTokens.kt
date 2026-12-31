package com.aman.auramusic.ui.theme.auratokens

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

typealias AuraThemePreset = com.aman.auramusic.ui.theme.engine.ThemePreset

/**
 * Single centralized visual token schema.
 * Every color, blur radius, corner radius, elevation, spacing, and accent
 * must be sourced from the active [AuraThemeTokens] instance—no hardcoded theme bleed.
 */
@Immutable
data class AuraThemeTokens(
    val preset: AuraThemePreset,

    // Surfaces
    val background: Color,
    val surface: Color,
    val elevatedSurface: Color,
    val hoverSurface: Color,
    val cardBorder: Color,
    val cardBorderWidth: Dp,

    // Dynamic artwork glow (Apple Music Liquid Glass only)
    val usesDynamicArtworkGlow: Boolean,
    val artworkGlowAlpha: Float,

    // Glassmorphism / Blur (strictly 0.dp when switching away from Apple Music)
    val isGlassEnabled: Boolean,
    val backdropBlurRadius: Dp,

    // Accents & Controls
    val primaryAccent: Color,
    val progressBarAccent: Color,
    val activeTabAccent: Color,
    val primaryControlFill: Color,
    val primaryControlContent: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val tertiaryText: Color,
    val iconTint: Color,
    val inactiveIconTint: Color,
    val divider: Color,

    // Radii
    val cardCornerRadius: Dp,
    val thumbnailCornerRadius: Dp,
    val buttonCornerRadius: Dp,
    val capsuleCornerRadius: Dp,

    // Elevation & Spacing
    val cardElevation: Dp,
    val listItemVerticalPadding: Dp,
    val sectionSpacing: Dp,
    val horizontalGutter: Dp
) {
    val cardShape: Shape get() = RoundedCornerShape(cardCornerRadius)
    val thumbnailShape: Shape get() = RoundedCornerShape(thumbnailCornerRadius)
    val buttonShape: Shape get() = RoundedCornerShape(buttonCornerRadius)
    val capsuleShape: Shape get() = CircleShape
}

object AuraThemePresets {

    /**
     * APPLE_MUSIC (Default — iOS 27 Liquid Glass):
     * - Translucent dark glass with high backdrop blur (28.dp)
     * - Subtle white hairline borders (~14% alpha)
     * - Deep dark base tinted dynamically by album artwork glow
     * - Minimal monochrome/white primary controls
     * - Generous radii (20.dp cards, full-pill/capsule controls)
     */
    val AppleMusic = AuraThemeTokens(
        preset = AuraThemePreset.APPLE_MUSIC,
        background = Color(0xFF0A0A0D),
        surface = Color(0xB81C1C22),
        elevatedSurface = Color(0xCC24242C),
        hoverSurface = Color(0xD930303A),
        cardBorder = Color(0x24FFFFFF), // ~14% alpha white hairline
        cardBorderWidth = 0.75.dp,
        usesDynamicArtworkGlow = true,
        artworkGlowAlpha = 0.32f,
        isGlassEnabled = true,
        backdropBlurRadius = 28.dp,
        primaryAccent = Color(0xFFFFFFFF),
        progressBarAccent = Color(0xFFFFFFFF),
        activeTabAccent = Color(0xFFFFFFFF),
        primaryControlFill = Color(0xFFFFFFFF),
        primaryControlContent = Color(0xFF000000),
        primaryText = Color(0xFFFFFFFF),
        secondaryText = Color(0xB3EBEBF5),
        tertiaryText = Color(0x66EBEBF5),
        iconTint = Color(0xFFFFFFFF),
        inactiveIconTint = Color(0x8CEBEBF5),
        divider = Color(0x1FFFFFFF),
        cardCornerRadius = 20.dp,
        thumbnailCornerRadius = 16.dp,
        buttonCornerRadius = 999.dp,
        capsuleCornerRadius = 999.dp,
        cardElevation = 12.dp,
        listItemVerticalPadding = 10.dp,
        sectionSpacing = 24.dp,
        horizontalGutter = 20.dp
    )

    /**
     * SPOTIFY:
     * - Flat matte charcoal (#121212 background, #181818 elevated cards, #282828 hover/active)
     * - Blur: 0.dp (glassmorphism completely disabled)
     * - #1DB954 active indicators/play button, #FFFFFF primary text, #B3B3B3 secondary text
     * - Tighter cards (8.dp), full-pill primary action buttons
     */
    val Spotify = AuraThemeTokens(
        preset = AuraThemePreset.SPOTIFY,
        background = Color(0xFF121212),
        surface = Color(0xFF121212),
        elevatedSurface = Color(0xFF181818),
        hoverSurface = Color(0xFF282828),
        cardBorder = Color.Transparent,
        cardBorderWidth = 0.dp,
        usesDynamicArtworkGlow = false,
        artworkGlowAlpha = 0f,
        isGlassEnabled = false,
        backdropBlurRadius = 0.dp,
        primaryAccent = Color(0xFF1DB954),
        progressBarAccent = Color(0xFF1DB954),
        activeTabAccent = Color(0xFF1DB954),
        primaryControlFill = Color(0xFF1DB954),
        primaryControlContent = Color(0xFF000000),
        primaryText = Color(0xFFFFFFFF),
        secondaryText = Color(0xFFB3B3B3),
        tertiaryText = Color(0xFF727272),
        iconTint = Color(0xFFFFFFFF),
        inactiveIconTint = Color(0xFFB3B3B3),
        divider = Color(0x14FFFFFF),
        cardCornerRadius = 8.dp,
        thumbnailCornerRadius = 4.dp,
        buttonCornerRadius = 999.dp,
        capsuleCornerRadius = 999.dp,
        cardElevation = 0.dp,
        listItemVerticalPadding = 8.dp,
        sectionSpacing = 20.dp,
        horizontalGutter = 16.dp
    )

    /**
     * YOUTUBE_MUSIC:
     * - Pure OLED black (#030303 background, #212121 sheet/card surface)
     * - Blur: 0.dp (crisp flat OLED look)
     * - #FF0000 strictly for progress bar & active tab indicators
     * - Pure #FFFFFF high-contrast icons and typography
     * - Sharp modern radii (6.dp thumbnails/rows), compact list spacing
     */
    val YouTubeMusic = AuraThemeTokens(
        preset = AuraThemePreset.YOUTUBE_MUSIC,
        background = Color(0xFF030303),
        surface = Color(0xFF030303),
        elevatedSurface = Color(0xFF212121),
        hoverSurface = Color(0xFF2C2C2C),
        cardBorder = Color(0x14FFFFFF),
        cardBorderWidth = 0.5.dp,
        usesDynamicArtworkGlow = false,
        artworkGlowAlpha = 0f,
        isGlassEnabled = false,
        backdropBlurRadius = 0.dp,
        primaryAccent = Color(0xFFFFFFFF),
        progressBarAccent = Color(0xFFFF0000),
        activeTabAccent = Color(0xFFFF0000),
        primaryControlFill = Color(0xFFFFFFFF),
        primaryControlContent = Color(0xFF000000),
        primaryText = Color(0xFFFFFFFF),
        secondaryText = Color(0xFFAAAAAA),
        tertiaryText = Color(0xFF717171),
        iconTint = Color(0xFFFFFFFF),
        inactiveIconTint = Color(0xFFAAAAAA),
        divider = Color(0x1AFFFFFF),
        cardCornerRadius = 8.dp,
        thumbnailCornerRadius = 4.dp,
        buttonCornerRadius = 6.dp,
        capsuleCornerRadius = 999.dp,
        cardElevation = 0.dp,
        listItemVerticalPadding = 6.dp,
        sectionSpacing = 18.dp,
        horizontalGutter = 16.dp
    )

    fun tokensFor(preset: AuraThemePreset): AuraThemeTokens = when (preset) {
        AuraThemePreset.AURA_DEFAULT -> AppleMusic.copy(
            preset = preset,
            cardCornerRadius = 10.dp,
            thumbnailCornerRadius = 3.dp,
            buttonCornerRadius = 6.dp,
            cardElevation = 0.dp
        )
        AuraThemePreset.APPLE_MUSIC -> AppleMusic
        AuraThemePreset.SPOTIFY -> Spotify
        AuraThemePreset.YOUTUBE_MUSIC -> YouTubeMusic
    }
}
