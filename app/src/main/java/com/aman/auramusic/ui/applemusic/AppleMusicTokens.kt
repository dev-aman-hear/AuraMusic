package com.aman.auramusic.ui.applemusic

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Design tokens inspired by Apple Music on iOS 26 / 27 ("Liquid Glass").
 * Centralized here so every component and page stays consistent and reusable.
 */
object AppleMusicTokens {
    val BackgroundPrimary = Color(0xFF0A0A0C)
    val BackgroundElevated = Color(0xFF141418)

    val AccentRed = Color(0xFFFA2D48)
    val AccentPink = Color(0xFFFF375F)

    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xB3EBEBF5) // 70%
    val TextTertiary = Color(0x66EBEBF5)  // 40%

    // Liquid Glass surface colors
    val GlassFillTop = Color(0x42FFFFFF)
    val GlassFillBottom = Color(0x1EFFFFFF)
    val GlassDarkFillTop = Color(0xD924242C)
    val GlassDarkFillBottom = Color(0xBF16161C)

    val GlassBorderHighlight = Color(0x66FFFFFF)
    val GlassBorderSubtle = Color(0x26FFFFFF)

    val CornerRadiusPill = 28.dp
    val CornerRadiusCard = 24.dp
    val CornerRadiusArtworkLarge = 20.dp
    val CornerRadiusArtworkSmall = 8.dp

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
    val isBuffering: Boolean = false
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
