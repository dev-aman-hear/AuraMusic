package com.aman.auramusic.ui.applemusic

import androidx.compose.foundation.background
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.aman.auramusic.ui.theme.AuraGlassConfig
import com.aman.auramusic.ui.theme.LocalAuraGlassConfig
import com.aman.auramusic.ui.theme.engine.*

/** Menus can use the saved glass settings independently of the theme's dock. */
internal val LocalMenuConfig = compositionLocalOf<AuraGlassConfig?> { null }
internal val LocalMenuRefraction = compositionLocalOf { true }

internal fun menuOptics(
    config: AuraGlassConfig, base: AuraGlassStyle, enabled: Boolean, mode: Int,
    refraction: Boolean, height: Int, amount: Int, depth: Boolean, prism: Boolean, resolution: Int
): AuraGlassStyle {
    val glass = enabled && config.isTranslucent
    val liquid = glass && mode == 0 && refraction && height > 0 && amount > 0
    // Even clear menus need a small amount of frost over text and album artwork.
    val radius = when {
        !glass -> 0f
        mode == 2 -> 6f
        else -> (6f + (config.blurRadius.value - 1f) * .67f).coerceIn(6f, 32f)
    }
    return base.copy(
        blurDp = radius,
        vibrancy = if (glass) 1f + (config.saturation - 1f) * .7f else 1f,
        refraction = liquid,
        lensHeightDp = if (liquid) height.toFloat() else 0f,
        lensAmountDp = if (liquid) 28f * amount / 18f else 0f,
        depthEffect = liquid && depth,
        chromaticAberration = liquid && prism,
        backdropResolution = resolution.coerceIn(30, 100) / 100f,
        rimOpacity = if (glass) (.86f * kotlin.math.sqrt(config.borderAlpha.coerceIn(0f, .6f))) else 0f
    )
}

@Composable
internal fun rememberMenuGlassStyle(studio: PlayerStudio, enabled: Boolean): AuraGlassStyle =
    menuOptics(LocalMenuConfig.current ?: LocalAuraGlassConfig.current, LocalAuraGlassStyle.current,
        enabled, studio.get("g.style"), LocalMenuRefraction.current, studio.get("g.height", 14),
        studio.get("g.lens", 18), studio.flag("g.depth", true), studio.flag("g.prism", true),
        studio.get("g.resolution", 85))

@Composable
internal fun Modifier.menuGlassPane(
    shape: Shape, backdrop: GlassBackdropState?, dark: Boolean, overPlayer: Boolean = false
): Modifier {
    val config = LocalMenuConfig.current ?: LocalAuraGlassConfig.current
    val style = LocalAuraGlassStyle.current
    val radius = style.blurDp ?: 0f
    val neutral = if (dark) Color(0xff17171c) else Color(0xfffafafc)
    val pane = shadow(if (style.depthEffect) 24.dp else 14.dp, shape, clip = false,
        ambientColor = Color.Black.copy(.18f), spotColor = Color.Black.copy(if (dark) .38f else .22f)).clip(shape)
    if (radius <= 0f || !config.isTranslucent) return pane.background(neutral)

    val tint = config.customTint
    val chroma = maxOf(tint.red, tint.green, tint.blue) - minOf(tint.red, tint.green, tint.blue)
    val pigment = lerp(neutral, tint, if (chroma > .08f) .22f else .065f)
    val floor = when {
        overPlayer -> .70f
        dark -> .51f
        else -> .65f
    }
    val alpha = floor + (.96f - floor) * config.opacity
    val veil = Brush.verticalGradient(listOf(
        pigment.copy(alpha = alpha), pigment.copy(alpha = (alpha - .055f).coerceAtLeast(.48f))
    ))
    val live = backdrop != null && backdrop.enabled && backdrop.sampling && backdrop.layer != null
    val surface = if (live && backdrop != null) {
        Modifier.glassFrost(
            state = backdrop, blurRadius = radius.dp, refractionShape = shape,
            allowOutsideThemePreset = true,
            onDrawFrosted = { drawRect(veil) },
            onDrawFallback = { drawRect(pigment.copy(alpha = .94f)) }
        )
    } else Modifier.background(pigment.copy(alpha = .94f))

    return pane.then(surface).drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        val edge = Brush.linearGradient(
            0f to Color.White, .26f to Color.White.copy(.18f),
            .52f to Color.White.copy(.04f), .79f to Color.White.copy(.24f), 1f to Color.White.copy(.88f),
            start = Offset.Zero, end = Offset(size.width, size.height)
        )
        val glow = Brush.radialGradient(
            colors = listOf(Color.White.copy(if (dark) .11f else .32f), Color.Transparent),
            center = Offset(size.width * .22f, 0f), radius = size.maxDimension.coerceAtLeast(1f) * .75f
        )
        val bevel = Stroke(1.6.dp.toPx())
        val inner = Stroke(4.dp.toPx())
        val depth = Stroke(8.dp.toPx())
        onDrawWithContent {
            if (style.depthEffect) drawOutline(outline, Color.Black, alpha = if (dark) .09f else .04f, style = depth)
            drawRect(glow)
            drawContent()
            if (style.rimOpacity > 0f) {
                drawOutline(outline, edge, alpha = style.rimOpacity * .22f, style = inner)
                drawOutline(outline, edge, alpha = style.rimOpacity, style = bevel)
            }
        }
    }
}
