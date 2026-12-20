package com.aman.auramusic.ui.themes.youtubemusic

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.aman.auramusic.ui.applemusic.AppleMusicTokens

/**
 * Dedicated design tokens for the YouTube Music theme package (`ui/themes/youtubemusic/`).
 * Proportions match Levyra's YouTube Music-style layout while respecting AuraMusic's light/dark modes.
 */
object YouTubeMusicDesignTokens {
    private val isDark: Boolean get() = AppleMusicTokens.isDarkMode

    val background: Color get() = if (isDark) Color(0xFF030303) else Color(0xFFFAFAFA)
    val surface: Color get() = if (isDark) Color(0xFF141414) else Color(0xFFFFFFFF)
    val card: Color get() = if (isDark) Color(0xFF212121) else Color(0xFFEDEDED)
    val textPrimary: Color get() = if (isDark) Color.White else Color(0xFF0F0F0F)
    val textSecondary: Color get() = if (isDark) Color(0xFFAAAAAA) else Color(0xFF606060)
    val accent: Color get() = Color(0xFFFF0033)
    val divider: Color get() = if (isDark) Color(0x1FFFFFFF) else Color(0x1A000000)

    val gutter = 16.dp
    val sectionGap = 24.dp
    val cardSize = 165.dp
    val cardCorner = 4.dp
    val thumbCorner = 2.dp
    val chipCorner = 8.dp
    val listThumbSize = 48.dp

    val cardShape: Shape = RoundedCornerShape(cardCorner)
    val thumbShape: Shape = RoundedCornerShape(thumbCorner)
    val chipShape: Shape = RoundedCornerShape(chipCorner)
}
