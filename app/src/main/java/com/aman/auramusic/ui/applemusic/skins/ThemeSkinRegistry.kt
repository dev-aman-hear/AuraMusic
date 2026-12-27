package com.aman.auramusic.ui.applemusic.skins

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aman.auramusic.ui.applemusic.AuraAppSkin

/**
 * Immutable design specification for an Aura Music interface skin.
 * Each of the 4 supported themes (Aura, Apple Music, YouTube Music, Spotify)
 * defines its own isolated spec in its own dedicated file.
 */
data class ThemeSkinSpec(
    val skin: AuraAppSkin,
    val displayName: String,
    val subtitle: String,
    val backgroundPrimary: Color,
    val backgroundElevated: Color,
    val surfaceCard: Color,
    val surfaceChip: Color,
    val accentPrimary: Color,
    val accentSecondary: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val glassFillTop: Color,
    val glassFillBottom: Color,
    val glassDarkFillTop: Color,
    val glassDarkFillBottom: Color,
    val glassBorderHighlight: Color,
    val glassBorderSubtle: Color,
    val cornerRadiusCard: Dp,
    val cornerRadiusArtworkLarge: Dp,
    val cornerRadiusArtworkSmall: Dp,
    val cornerRadiusChip: Dp,
    val usesDockedChrome: Boolean,
    val supportsIosPlayerStyleToggle: Boolean
)

/**
 * Central registry mapping [AuraAppSkin] to its dedicated theme file spec.
 */
object ThemeSkinRegistry {
    val allSpecs: List<ThemeSkinSpec> = listOf(
        AuraThemeSkinSpec,
        AppleMusicSkinSpec,
        YouTubeMusicSkinSpec,
        SpotifySkinSpec
    )

    fun specFor(skin: AuraAppSkin): ThemeSkinSpec = when (skin) {
        AuraAppSkin.AURA -> AuraThemeSkinSpec
        AuraAppSkin.APPLE_MUSIC -> AppleMusicSkinSpec
        AuraAppSkin.YOUTUBE_MUSIC -> YouTubeMusicSkinSpec
        AuraAppSkin.SPOTIFY -> SpotifySkinSpec
    }
}
