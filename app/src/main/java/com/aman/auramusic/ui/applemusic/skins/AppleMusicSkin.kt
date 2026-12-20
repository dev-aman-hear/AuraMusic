package com.aman.auramusic.ui.applemusic.skins

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.aman.auramusic.ui.applemusic.AuraAppSkin

/**
 * Apple Music Theme — Pure OLED black canvas, Apple Red accents, and floating glass pills.
 */
val AppleMusicSkinSpec = ThemeSkinSpec(
    skin = AuraAppSkin.APPLE_MUSIC,
    displayName = "Apple Music",
    subtitle = "Pure Black & Floating Glass",
    backgroundPrimary = Color(0xFF000000),
    backgroundElevated = Color(0xFF1C1C1E),
    surfaceCard = Color(0xFF1C1C1E),
    surfaceChip = Color(0x24FFFFFF),
    accentPrimary = Color(0xFFFA233B),
    accentSecondary = Color(0xFFFC3C44),
    textPrimary = Color(0xFFFFFFFF),
    textSecondary = Color(0xB3EBEBF5),
    textTertiary = Color(0x66EBEBF5),
    glassFillTop = Color(0x47FFFFFF),
    glassFillBottom = Color(0x21FFFFFF),
    glassDarkFillTop = Color(0xDE1C1C1E),
    glassDarkFillBottom = Color(0xCC121214),
    glassBorderHighlight = Color(0x59FFFFFF),
    glassBorderSubtle = Color(0x24FFFFFF),
    cornerRadiusCard = 24.dp,
    cornerRadiusArtworkLarge = 20.dp,
    cornerRadiusArtworkSmall = 8.dp,
    cornerRadiusChip = 20.dp,
    usesDockedChrome = false,
    supportsIosPlayerStyleToggle = true
)
