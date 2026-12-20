package com.aman.auramusic.ui.applemusic.skins

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.aman.auramusic.ui.applemusic.AuraAppSkin

/**
 * Spotify Theme — Charcoal #121212 canvas, #1DB954 green accents, quick-access grid, and circular artists.
 */
val SpotifySkinSpec = ThemeSkinSpec(
    skin = AuraAppSkin.SPOTIFY,
    displayName = "Spotify",
    subtitle = "Charcoal & Vibrant Green",
    backgroundPrimary = Color(0xFF121212),
    backgroundElevated = Color(0xFF1E1E1E),
    surfaceCard = Color(0xFF282828),
    surfaceChip = Color(0xFF2A2A2A),
    accentPrimary = Color(0xFF1DB954),
    accentSecondary = Color(0xFF1ED760),
    textPrimary = Color(0xFFFFFFFF),
    textSecondary = Color(0xFFB3B3B3),
    textTertiary = Color(0xFF727272),
    glassFillTop = Color(0x38FFFFFF),
    glassFillBottom = Color(0x1AFFFFFF),
    glassDarkFillTop = Color(0xE6222222),
    glassDarkFillBottom = Color(0xD9181818),
    glassBorderHighlight = Color(0x33FFFFFF),
    glassBorderSubtle = Color(0x1AFFFFFF),
    cornerRadiusCard = 8.dp,
    cornerRadiusArtworkLarge = 8.dp,
    cornerRadiusArtworkSmall = 4.dp,
    cornerRadiusChip = 24.dp,
    usesDockedChrome = true,
    supportsIosPlayerStyleToggle = false
)
