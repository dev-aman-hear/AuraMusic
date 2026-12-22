package com.aman.auramusic.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aman.auramusic.ui.theme.auratokens.AuraTheme

/**
 * Frosted glass overlay + subtle specular gradient border modifier.
 * Strictly gated by [AuraTheme.tokens.isGlassEnabled] so switching to
 * Spotify or YouTube Music removes glassmorphism completely.
 */
fun Modifier.auraGlassmorphism(
    shape: Shape,
    overlayColor: Color = Color(0x1AFFFFFF),
    borderGradient: Brush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.22f),
            Color.White.copy(alpha = 0.05f)
        )
    ),
    borderWidth: Dp = 0.75.dp
): Modifier = composed {
    val tokens = AuraTheme.tokens
    if (!tokens.isGlassEnabled) {
        this
            .clip(shape)
            .background(tokens.elevatedSurface)
    } else {
        this
            .clip(shape)
            .background(overlayColor)
            .border(
                width = borderWidth,
                brush = borderGradient,
                shape = shape
            )
    }
}
