package com.aman.auramusic.ui.applemusic.skins

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.aman.auramusic.ui.applemusic.AuraAppSkin

/**
 * Aura Theme — Signature Liquid Glass editorial interface with crimson-pink highlights.
 */
val AuraThemeSkinSpec = ThemeSkinSpec(
    skin = AuraAppSkin.AURA,
    displayName = "Aura Theme",
    subtitle = "Liquid Glass & Editorial Glow",
    backgroundPrimary = Color(0xFF0A0A0C),
    backgroundElevated = Color(0xFF141418),
    surfaceCard = Color(0xFF1A1A22),
    surfaceChip = Color(0x26FFFFFF),
    accentPrimary = Color(0xFFFA2D48),
    accentSecondary = Color(0xFFFF375F),
    textPrimary = Color(0xFFFFFFFF),
    textSecondary = Color(0xB3EBEBF5),
    textTertiary = Color(0x66EBEBF5),
    glassFillTop = Color(0x42FFFFFF),
    glassFillBottom = Color(0x1EFFFFFF),
    glassDarkFillTop = Color(0xD924242C),
    glassDarkFillBottom = Color(0xBF16161C),
    glassBorderHighlight = Color(0x66FFFFFF),
    glassBorderSubtle = Color(0x26FFFFFF),
    cornerRadiusCard = 24.dp,
    cornerRadiusArtworkLarge = 20.dp,
    cornerRadiusArtworkSmall = 8.dp,
    cornerRadiusChip = 20.dp,
    usesDockedChrome = false,
    supportsIosPlayerStyleToggle = true
)
