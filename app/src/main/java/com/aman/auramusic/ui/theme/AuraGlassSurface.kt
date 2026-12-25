package com.aman.auramusic.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aman.auramusic.ui.theme.auratokens.AuraTheme
import com.aman.auramusic.ui.theme.engine.GlassBackdropState
import com.aman.auramusic.ui.theme.engine.LocalAuraGlassStyle
import com.aman.auramusic.ui.theme.engine.LocalGlassBackdrop
import com.aman.auramusic.ui.theme.engine.glassFrost

@Composable
fun AuraGlassSurface(
    shape: Shape,
    modifier: Modifier = Modifier,
    config: AuraGlassConfig = LocalAuraGlassConfig.current,
    backdrop: GlassBackdropState? = LocalGlassBackdrop.current,
    shadowElevation: Dp = 14.dp,
    allowOpaqueConfig: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val tokens = AuraTheme.tokens
    val glassAllowed = tokens.isGlassEnabled || allowOpaqueConfig
    val effectiveConfig = if (glassAllowed) config else AuraGlassConfig.OpaqueFallback
    val useGlass = tokens.isGlassEnabled && effectiveConfig.isTranslucent
    val baseStyle = LocalAuraGlassStyle.current
    val resolvedStyle = remember(baseStyle, effectiveConfig, useGlass) {
        effectiveConfig.toGlassStyle(baseStyle, isGlassAllowed = useGlass)
    }

    CompositionLocalProvider(LocalAuraGlassStyle provides resolvedStyle) {
        Box(
            modifier = modifier.auraGlassSurface(
                shape = shape,
                config = effectiveConfig,
                backdrop = backdrop,
                shadowElevation = shadowElevation,
                forceOpaque = !useGlass
            ),
            content = content
        )
    }
}

@Composable
fun Modifier.auraGlassSurface(
    shape: Shape,
    config: AuraGlassConfig = LocalAuraGlassConfig.current,
    backdrop: GlassBackdropState? = LocalGlassBackdrop.current,
    shadowElevation: Dp = 14.dp,
    borderWidth: Dp = 1.dp,
    forceOpaque: Boolean = false
): Modifier {
    val tokens = AuraTheme.tokens
    val isGlassAllowed = !forceOpaque && tokens.isGlassEnabled && config.isTranslucent
    if (!isGlassAllowed) {
        val opaqueFill = if (tokens.isGlassEnabled && config.preset == GlassStylePreset.OPAQUE_FALLBACK) {
            config.customTint.copy(alpha = 1f)
        } else {
            tokens.elevatedSurface.copy(alpha = 1f)
        }
        return this
            .clip(shape)
            .background(opaqueFill)
    }

    val topAlpha = (config.opacity + 0.08f).coerceIn(0f, 0.94f)
    val bottomAlpha = config.opacity.coerceIn(0f, 0.90f)
    val tintFill = Brush.verticalGradient(
        0f to config.customTint.copy(alpha = topAlpha),
        1f to config.customTint.copy(alpha = bottomAlpha)
    )
    val fallbackFill = Brush.verticalGradient(
        0f to config.customTint.copy(alpha = (topAlpha + 0.16f).coerceAtMost(0.92f)),
        1f to config.customTint.copy(alpha = (bottomAlpha + 0.14f).coerceAtMost(0.88f))
    )
    val isBrightTint = config.customTint.luminance() > 0.72f
    val borderBrush = Brush.verticalGradient(
        0f to Color.White.copy(alpha = (config.borderAlpha * 1.15f).coerceIn(0f, 0.85f)),
        0.5f to Color.White.copy(alpha = (config.borderAlpha * 0.55f).coerceIn(0f, 0.55f)),
        1f to Color.White.copy(alpha = (config.borderAlpha * 0.85f).coerceIn(0f, 0.65f))
    )
    val glassLayer = if (backdrop != null && config.blurRadius > 0.dp) {
        Modifier.glassFrost(
            state = backdrop,
            blurRadius = config.blurRadius.coerceAtMost(32.dp),
            refractionShape = shape,
            followsLook = false,
            allowOutsideThemePreset = true,
            onDrawFrosted = {
                drawRect(tintFill)
                if (isBrightTint) {
                    drawRect(Color.White.copy(alpha = 0.06f))
                }
            },
            onDrawFallback = {
                drawRect(fallbackFill)
            }
        )
    } else {
        Modifier.background(if (config.blurRadius <= 0.dp) tintFill else fallbackFill)
    }

    return this
        .then(
            if (shadowElevation > 0.dp) {
                Modifier.shadow(
                    elevation = shadowElevation,
                    shape = shape,
                    ambientColor = Color.Black.copy(alpha = 0.34f),
                    spotColor = Color.Black.copy(alpha = 0.48f)
                )
            } else Modifier
        )
        .clip(shape)
        .then(glassLayer)
        .then(
            if (config.borderAlpha > 0.01f && borderWidth > 0.dp) {
                Modifier
                    .border(borderWidth, borderBrush, shape)
                    .drawWithCache {
                        val outline = shape.createOutline(size, layoutDirection, this)
                        val path = Path().apply { addOutline(outline) }
                        val sheen = Brush.linearGradient(
                            0f to Color.White.copy(alpha = (config.borderAlpha * 0.9f).coerceAtMost(0.55f)),
                            0.35f to Color.Transparent,
                            0.72f to Color.Transparent,
                            1f to Color.White.copy(alpha = (config.borderAlpha * 0.45f).coerceAtMost(0.32f)),
                            start = Offset.Zero,
                            end = Offset(size.width, size.height)
                        )
                        onDrawWithContent {
                            drawContent()
                            clipPath(path) {
                                drawPath(path, sheen, style = Stroke(borderWidth.toPx() * 2.2f))
                            }
                        }
                    }
            } else Modifier
        )
}
