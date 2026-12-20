package com.aman.auramusic.ui.themes.spotify

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.aman.auramusic.ui.applemusic.AppleMusicTokens

/**
 * Dedicated design tokens for the Spotify theme package (`ui/themes/spotify/`).
 * Proportions match Levyra's Spotify-style layout while respecting AuraMusic's light/dark modes.
 */
object SpotifyDesignTokens {
    private val isDark: Boolean get() = AppleMusicTokens.isDarkMode

    val background: Color get() = if (isDark) Color(0xFF121212) else Color(0xFFF5F7F5)
    val surface: Color get() = if (isDark) Color(0xFF181818) else Color(0xFFFFFFFF)
    val elevated: Color get() = if (isDark) Color(0xFF282828) else Color(0xFFE7ECE9)
    val textPrimary: Color get() = if (isDark) Color.White else Color(0xFF121212)
    val textSecondary: Color get() = if (isDark) Color(0xFFB3B3B3) else Color(0xFF535353)
    val accent: Color get() = Color(0xFF1DB954)
    val accentBright: Color get() = Color(0xFF1ED760)
    val divider: Color get() = if (isDark) Color(0x1AFFFFFF) else Color(0x1A000000)

    val gutter = 16.dp
    val cornerSmall = 4.dp
    val cornerMedium = 8.dp
    val cardSize = 156.dp
    val shortcutHeight = 54.dp
    val playButtonSize = 54.dp

    val coverShape: Shape = RoundedCornerShape(cornerSmall)
    val cardShape: Shape = RoundedCornerShape(cornerMedium)
    val chipShape: Shape = CircleShape
}
