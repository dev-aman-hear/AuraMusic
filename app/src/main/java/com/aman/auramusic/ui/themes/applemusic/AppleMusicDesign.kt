package com.aman.auramusic.ui.themes.applemusic

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aman.auramusic.ui.applemusic.AppleMusicTokens

object AppleMusicDesign {
    private val light: Boolean get() = !AppleMusicTokens.isDarkMode

    val accent: Color get() = if (light) Color(0xFFFA233B) else Color(0xFFFC3C44)
    val background: Color get() = if (light) Color.White else Color.Black
    val groupedBackground: Color get() = if (light) Color(0xFFF2F2F7) else Color(0xFF1C1C1E)
    val raised: Color get() = if (light) Color(0xFFF2F2F7) else Color(0xFF2C2C2E)
    val label: Color get() = if (light) Color.Black else Color.White
    val secondaryLabel: Color get() = if (light) Color(0x993C3C43) else Color(0x99EBEBF5)
    val tertiaryLabel: Color get() = if (light) Color(0x4D3C3C43) else Color(0x4DEBEBF5)
    val separator: Color get() = if (light) Color(0x4A3C3C43) else Color(0xFF38383A)
    val opaqueSeparator: Color get() = if (light) Color(0xFFC6C6C8) else Color(0xFF38383A)
    val fill: Color get() = if (light) Color(0x1F767680) else Color(0x3D767680)
    val secondaryFill: Color get() = if (light) Color(0x29787880) else Color(0x52787880)
    val chrome: Color get() = if (light) Color(0xFFF5F5F7) else Color(0xFF262628)
    val chromeStroke: Color get() = if (light) Color(0x1A000000) else Color(0x33FFFFFF)
    val artworkStroke: Color get() = if (light) Color(0x1A000000) else Color(0x1AFFFFFF)
    val placeholder: Color get() = if (light) Color(0xFFE5E5EA) else Color(0xFF2C2C2E)
    val mutedText: Color get() = Color(0xFF8E8E93)

    val gutter = 20.dp
    val itemGap = 12.dp
    val sectionGap = 28.dp
    val headerHeight = 44.dp
    val heroAspect = 1.5f
    val heroPeek = 36.dp
    val songRow = 56.dp
    val songArtwork = 48.dp
    val listRow = 48.dp
    val navHeight = 62.dp
    val navIcon = 30.dp
    val categoryTileAspect = 1.777f
    val pillHeight = 44.dp

    val cornerS = 5.dp
    val cornerM = 7.dp
    val cornerL = 10.dp
    val cornerXl = 14.dp

    val artworkShape: Shape = RoundedCornerShape(cornerL)
    val categoryTileShape: Shape = RoundedCornerShape(cornerM)
    val thumbShape: Shape = RoundedCornerShape(cornerS)
    val pillShape: Shape = CircleShape

    fun cardWidth(viewportWidth: Dp): Dp =
        ((viewportWidth - gutter - itemGap * 2 - heroPeek) / 2).coerceIn(140.dp, 220.dp)

    fun heroWidth(viewportWidth: Dp): Dp =
        (viewportWidth - gutter - itemGap - heroPeek).coerceIn(280.dp, 520.dp)

    fun songColumnWidth(viewportWidth: Dp): Dp =
        (viewportWidth - gutter - itemGap - heroPeek).coerceIn(280.dp, 420.dp)
}
