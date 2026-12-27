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
import com.aman.auramusic.ui.theme.engine.AuraGlassStyle
import com.aman.auramusic.ui.theme.engine.GlassBackdropState
import com.aman.auramusic.ui.theme.engine.LocalAuraGlassStyle
import com.aman.auramusic.ui.theme.engine.LocalGlassBackdrop
import com.aman.auramusic.ui.theme.engine.glassFrost
import com.aman.auramusic.ui.themes.applemusic.auraMusicSpecularRim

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

    val transparentMode = LocalAuraGlassStyle.current.blurDp == 0f
    val effectiveBlur = if (transparentMode) 0.dp else config.blurRadius.coerceAtMost(32.dp)
    val topAlpha = if (transparentMode) 0.08f else (config.opacity + 0.08f).coerceIn(0f, 0.94f)
    val bottomAlpha = if (transparentMode) 0.04f else config.opacity.coerceIn(0f, 0.90f)
    val tintFill = Brush.verticalGradient(
        0f to config.customTint.copy(alpha = topAlpha),
        1f to config.customTint.copy(alpha = bottomAlpha)
    )
    val fallbackFill = if (transparentMode) tintFill else Brush.verticalGradient(
        0f to config.customTint.copy(alpha = (topAlpha + 0.16f).coerceAtMost(0.92f)),
        1f to config.customTint.copy(alpha = (bottomAlpha + 0.14f).coerceAtMost(0.88f))
    )
    val borderBrush = Brush.verticalGradient(
        0f to Color.White.copy(alpha = (config.borderAlpha * 1.15f).coerceIn(0f, 0.85f)),
        0.5f to Color.White.copy(alpha = (config.borderAlpha * 0.55f).coerceIn(0f, 0.55f)),
        1f to Color.White.copy(alpha = (config.borderAlpha * 0.85f).coerceIn(0f, 0.65f))
    )
    val glassLayer = if (backdrop != null && effectiveBlur > 0.dp) {
        Modifier.glassFrost(
            state = backdrop,
            blurRadius = effectiveBlur,
            refractionShape = shape,
            followsLook = false,
            allowOutsideThemePreset = true,
            onDrawFrosted = {
                drawRect(tintFill)
            },
            onDrawFallback = {
                drawRect(fallbackFill)
            }
        )
    } else {
        Modifier.background(if (effectiveBlur <= 0.dp) tintFill else fallbackFill)
    }

    val effectiveShadow = if (transparentMode) 0.dp else shadowElevation
    return this
        .then(
            if (effectiveShadow > 0.dp) {
                Modifier.shadow(
                    elevation = effectiveShadow,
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

internal enum class AuraMusicDockGlassTone { AUTO, LIGHT, DARK }

@Composable
internal fun rememberAuraMusicDockGlassStyle(
    config: AuraGlassConfig = LocalAuraGlassConfig.current,
    transparentMode: Boolean = false,
    refractEnabled: Boolean = true,
    lensHeightDp: Float? = null,
    lensAmountDp: Float? = null,
    enabled: Boolean = true
): AuraGlassStyle {
    val base = LocalAuraGlassStyle.current
    val tokens = AuraTheme.tokens
    val glassAllowed = tokens.isGlassEnabled && enabled && config.isTranslucent
    val blurDp = when {
        !glassAllowed || transparentMode -> 0f
        else -> config.blurRadius.value.coerceIn(0f, 32f)
    }
    val vibrancy = when {
        !glassAllowed -> 1f
        else -> ((config.saturation - 0.5f) / 0.5f).coerceIn(0.5f, 2.4f)
    }
    val refract = glassAllowed && !transparentMode && refractEnabled
    val resolvedLensHeight = lensHeightDp ?: base.lensHeightDp
    val resolvedLensAmount = lensAmountDp ?: base.lensAmountDp
    val resolvedRes = base.backdropResolution ?: 0.85f
    return remember(base, glassAllowed, blurDp, vibrancy, refract, resolvedLensHeight, resolvedLensAmount, resolvedRes, config.borderAlpha) {
        base.copy(
            blurDp = blurDp,
            vibrancy = vibrancy,
            refraction = refract,
            lensHeightDp = if (refract) resolvedLensHeight else 0f,
            lensAmountDp = if (refract) resolvedLensAmount else 0f,
            rimOpacity = if (glassAllowed) config.borderAlpha.coerceIn(0f, 1f) else 0f,
            backdropResolution = resolvedRes
        )
    }
}

@Composable
internal fun Modifier.auraMusicDockGlass(
    shape: Shape,
    backdrop: GlassBackdropState?,
    isDark: Boolean,
    tone: AuraMusicDockGlassTone = AuraMusicDockGlassTone.AUTO,
    config: AuraGlassConfig = LocalAuraGlassConfig.current,
    shadowElevation: Dp = 10.dp,
    transparentMode: Boolean = false,
    enabled: Boolean = true
): Modifier {
    val tokens = AuraTheme.tokens
    val glassAllowed = tokens.isGlassEnabled && enabled && config.isTranslucent
    if (!glassAllowed) {
        val opaqueFill = if (tokens.isGlassEnabled && config.preset == GlassStylePreset.OPAQUE_FALLBACK) {
            config.customTint.copy(alpha = 1f)
        } else {
            tokens.elevatedSurface.copy(alpha = 1f)
        }
        return this
            .clip(shape)
            .background(opaqueFill)
    }

    val effectiveDark = when (tone) {
        AuraMusicDockGlassTone.DARK -> true
        AuraMusicDockGlassTone.LIGHT -> false
        AuraMusicDockGlassTone.AUTO -> isDark
    }
    val blurDp = if (transparentMode) 0.dp else config.blurRadius.coerceIn(0.dp, 32.dp)
    val isChromaticTint = (maxOf(config.customTint.red, config.customTint.green, config.customTint.blue) -
        minOf(config.customTint.red, config.customTint.green, config.customTint.blue)) > 0.08f
    val baseTint = when (tone) {
        AuraMusicDockGlassTone.DARK -> Color(0xFF121212)
        AuraMusicDockGlassTone.LIGHT -> Color(0xFFFAFAFA)
        AuraMusicDockGlassTone.AUTO -> when {
            isChromaticTint -> config.customTint
            effectiveDark -> Color(0xFF121212)
            else -> Color(0xFFFAFAFA)
        }
    }
    val topAlpha = if (transparentMode) {
        config.opacity.coerceIn(0.05f, 0.25f)
    } else {
        config.opacity.coerceIn(0f, 0.94f)
    }
    val bottomAlpha = if (transparentMode) {
        (topAlpha * 0.65f).coerceAtLeast(0.03f)
    } else {
        (topAlpha - 0.04f).coerceIn(0f, 0.90f)
    }
    val filmBrush = Brush.verticalGradient(
        0f to baseTint.copy(alpha = topAlpha),
        1f to baseTint.copy(alpha = bottomAlpha)
    )
    val fallbackFill = if (transparentMode) filmBrush else Brush.verticalGradient(
        0f to baseTint.copy(alpha = (topAlpha + 0.16f).coerceAtMost(0.92f)),
        1f to baseTint.copy(alpha = (bottomAlpha + 0.14f).coerceAtMost(0.88f))
    )
    val rimStrength = config.borderAlpha.coerceIn(0f, 0.85f)

    val frostLayer = if (backdrop != null && blurDp > 0.dp) {
        Modifier.glassFrost(
            state = backdrop,
            blurRadius = blurDp,
            refractionShape = shape,
            followsLook = false,
            allowOutsideThemePreset = true,
            onDrawFrosted = {
                drawRect(filmBrush)
            },
            onDrawFallback = {
                drawRect(fallbackFill)
            }
        )
    } else {
        Modifier.background(if (blurDp <= 0.dp) filmBrush else fallbackFill)
    }

    val effectiveShadow = if (transparentMode) 0.dp else shadowElevation.coerceAtMost(10.dp)
    return this
        .then(
            if (effectiveShadow > 0.dp) {
                Modifier.shadow(
                    elevation = effectiveShadow,
                    shape = shape,
                    ambientColor = Color.Black.copy(alpha = if (effectiveDark) 0.20f else 0.08f),
                    spotColor = Color.Black.copy(alpha = if (effectiveDark) 0.26f else 0.11f)
                )
            } else Modifier
        )
        .clip(shape)
        .then(frostLayer)
        .then(
            if (rimStrength > 0.01f) {
                Modifier.auraMusicSpecularRim(shape = shape, strength = rimStrength, width = 0.8.dp)
            } else Modifier
        )
}

@Composable
internal fun AuraMusicDockGlassBox(
    shape: Shape,
    backdrop: GlassBackdropState?,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    tone: AuraMusicDockGlassTone = AuraMusicDockGlassTone.AUTO,
    config: AuraGlassConfig = LocalAuraGlassConfig.current,
    shadowElevation: Dp = 14.dp,
    transparentMode: Boolean = false,
    refractEnabled: Boolean = true,
    enabled: Boolean = true
) {
    val dockStyle = rememberAuraMusicDockGlassStyle(
        config = config,
        transparentMode = transparentMode,
        refractEnabled = refractEnabled,
        enabled = enabled
    )
    androidx.compose.runtime.CompositionLocalProvider(LocalAuraGlassStyle provides dockStyle) {
        Box(
            modifier = modifier.auraMusicDockGlass(
                shape = shape,
                backdrop = backdrop,
                isDark = isDark,
                tone = tone,
                config = config,
                shadowElevation = shadowElevation,
                transparentMode = transparentMode,
                enabled = enabled
            )
        )
    }
}
