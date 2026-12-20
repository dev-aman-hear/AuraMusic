package com.aman.auramusic.ui.applemusic.skins

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.aman.auramusic.ui.applemusic.AuraAppSkin

/**
 * YouTube Music Theme — Deep obsidian surfaces, #FF0033 accents, mood chips, and docked bars.
 */
val YouTubeMusicSkinSpec = ThemeSkinSpec(
    skin = AuraAppSkin.YOUTUBE_MUSIC,
    displayName = "YouTube Music",
    subtitle = "Obsidian Docked & Mood Chips",
    backgroundPrimary = Color(0xFF030303),
    backgroundElevated = Color(0xFF181818),
    surfaceCard = Color(0xFF212121),
    surfaceChip = Color(0xFF212121),
    accentPrimary = Color(0xFFFF0033),
    accentSecondary = Color(0xFFFF4E45),
    textPrimary = Color(0xFFFFFFFF),
    textSecondary = Color(0xB3FFFFFF),
    textTertiary = Color(0x66FFFFFF),
    glassFillTop = Color(0x33FFFFFF),
    glassFillBottom = Color(0x18FFFFFF),
    glassDarkFillTop = Color(0xE6181818),
    glassDarkFillBottom = Color(0xD9101010),
    glassBorderHighlight = Color(0x3DFFFFFF),
    glassBorderSubtle = Color(0x1FFFFFFF),
    cornerRadiusCard = 12.dp,
    cornerRadiusArtworkLarge = 8.dp,
    cornerRadiusArtworkSmall = 4.dp,
    cornerRadiusChip = 8.dp,
    usesDockedChrome = true,
    supportsIosPlayerStyleToggle = false
)
