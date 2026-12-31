package com.aman.auramusic.ui.applemusic

import android.os.Build
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.aman.auramusic.ui.theme.AuraGlassConfig
import com.aman.auramusic.ui.theme.AuraMusicDockGlassTone
import com.aman.auramusic.ui.theme.GlassStylePreset
import com.aman.auramusic.ui.theme.LocalAuraGlassConfig
import com.aman.auramusic.ui.theme.auratokens.AuraTheme
import com.aman.auramusic.ui.theme.auraMusicDockGlass
import com.aman.auramusic.ui.themes.applemusic.auraMusicSpecularRim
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

internal const val MENU_CONTRAST_KEY = "g.menuContrast"

internal data class MenuGlassFilm(
    val pigment: Color,
    val liveTopAlpha: Float,
    val liveBottomAlpha: Float,
    val fallbackTopAlpha: Float,
    val fallbackBottomAlpha: Float,
    val isOpaque: Boolean
)

internal fun computeMenuGlassFilm(
    config: AuraGlassConfig,
    neutral: Color,
    dark: Boolean,
    overPlayer: Boolean,
    increasedContrast: Boolean,
    isGlassActive: Boolean
): MenuGlassFilm {
    val cfg = config.normalized()
    if (!isGlassActive || !cfg.isTranslucent) {
        return MenuGlassFilm(
            pigment = neutral.copy(alpha = 1f),
            liveTopAlpha = 1f,
            liveBottomAlpha = 1f,
            fallbackTopAlpha = 1f,
            fallbackBottomAlpha = 1f,
            isOpaque = true
        )
    }

    val tint = cfg.customTint
    val pigment = if (tint.isChromaticTint()) lerp(neutral, tint, 0.18f) else neutral
    val base = when {
        overPlayer -> 0.60f
        dark -> 0.46f
        else -> 0.49f
    }
    val liveBoost = if (increasedContrast) 0.12f else 0f
    val liveMin = if (overPlayer) 0.60f else 0.46f
    val liveTop = (base + (0.96f - base) * cfg.opacity + liveBoost).coerceIn(liveMin, 0.98f)
    val liveBottom = (liveTop - 0.03f).coerceAtLeast(if (overPlayer) 0.56f else 0.42f)

    val fallbackBase = if (overPlayer) 0.88f else 0.84f
    val fallbackBoost = if (increasedContrast) 0.04f else 0f
    val fallbackTop = (fallbackBase + (0.98f - fallbackBase) * cfg.opacity + fallbackBoost).coerceIn(0.84f, 0.98f)
    val fallbackBottom = (fallbackTop - 0.02f).coerceAtLeast(0.82f)

    return MenuGlassFilm(
        pigment = pigment,
        liveTopAlpha = liveTop,
        liveBottomAlpha = liveBottom,
        fallbackTopAlpha = fallbackTop,
        fallbackBottomAlpha = fallbackBottom,
        isOpaque = false
    )
}

@Composable
internal fun Modifier.menuGlassPane(
    shape: Shape, backdrop: GlassBackdropState?, dark: Boolean, overPlayer: Boolean = false
): Modifier {
    val config = LocalMenuConfig.current ?: LocalAuraGlassConfig.current
    val style = LocalAuraGlassStyle.current
    val radius = style.blurDp ?: 0f
    val themeTokens = com.aman.auramusic.ui.theme.engine.ThemeProvider.tokens
    val neutral = if (dark) Color(0xff17171c) else themeTokens.elevatedSurface
    val increasedContrast = LocalPlayerStudio.current.flag(MENU_CONTRAST_KEY, false)
    val film = computeMenuGlassFilm(
        config = config,
        neutral = neutral,
        dark = dark,
        overPlayer = overPlayer,
        increasedContrast = increasedContrast,
        isGlassActive = radius > 0f && config.isTranslucent
    )
    val pane = shadow(if (style.depthEffect) 24.dp else 14.dp, shape, clip = false,
        ambientColor = Color.Black.copy(.18f), spotColor = Color.Black.copy(if (dark) .38f else .22f)).clip(shape)
    if (film.isOpaque) return pane.background(film.pigment)

    val veil = Brush.verticalGradient(listOf(
        film.pigment.copy(alpha = film.liveTopAlpha),
        film.pigment.copy(alpha = film.liveBottomAlpha)
    ))
    val fallbackVeil = Brush.verticalGradient(listOf(
        film.pigment.copy(alpha = film.fallbackTopAlpha),
        film.pigment.copy(alpha = film.fallbackBottomAlpha)
    ))
    val live = backdrop != null && backdrop.enabled && backdrop.sampling && backdrop.layer != null
    val surface = if (live && backdrop != null) {
        Modifier.menuFrost(
            backdrop, radius.dp, shape,
            onDrawFrosted = { drawRect(veil) },
            onDrawFallback = { drawRect(fallbackVeil) }
        )
    } else Modifier.background(fallbackVeil)

    return pane.then(surface).drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        val edge = Brush.linearGradient(
            0f to Color.White, .26f to Color.White.copy(.18f),
            .52f to Color.White.copy(.04f), .79f to Color.White.copy(.24f), 1f to Color.White.copy(.88f),
            start = Offset.Zero, end = Offset(size.width, size.height)
        )
        val glow = Brush.radialGradient(
            colors = listOf(Color.White.copy(if (dark) .055f else .18f), Color.Transparent),
            center = Offset(size.width * .22f, 0f), radius = size.maxDimension.coerceAtLeast(1f) * .72f
        )
        val bevel = Stroke(1.25.dp.toPx())
        val inner = Stroke(3.2.dp.toPx())
        val depth = Stroke(8.dp.toPx())
        onDrawWithContent {
            if (style.depthEffect) drawOutline(outline, Color.Black, alpha = if (dark) .09f else .04f, style = depth)
            drawRect(glow)
            drawContent()
            if (style.rimOpacity > 0f) {
                drawOutline(outline, edge, alpha = style.rimOpacity * .20f, style = inner)
                drawOutline(outline, edge, alpha = style.rimOpacity, style = bevel)
            }
        }
    }
}

private fun Color.isChromaticTint(): Boolean =
    maxOf(red, green, blue) - minOf(red, green, blue) > .08f

private fun Modifier.menuFrost(
    backdrop: GlassBackdropState,
    radius: Dp,
    shape: Shape,
    onDrawFrosted: DrawScope.() -> Unit,
    onDrawFallback: DrawScope.() -> Unit
): Modifier = glassFrost(
    state = backdrop,
    blurRadius = radius,
    refractionShape = shape,
    allowOutsideThemePreset = true,
    onDrawFrosted = onDrawFrosted,
    onDrawFallback = onDrawFallback
)

private val glassLight = Brush.verticalGradient(listOf(
    Color.White.copy(alpha = .14f), Color.White.copy(alpha = .03f), Color.White.copy(alpha = .06f)))

@Composable
internal fun rememberAuraMusicOverlayGlassStyle(
    studio: PlayerStudio,
    enabled: Boolean,
    defaultBlurDp: Float,
    lensHeightDp: Float,
    lensAmountDp: Float
): AuraGlassStyle {
    val base = LocalAuraGlassStyle.current
    val config = LocalAuraGlassConfig.current
    val glassAllowed = AuraTheme.tokens.isGlassEnabled && enabled && config.isTranslucent
    val transparentMode = studio.get("g.style") == 2
    val refracts = glassAllowed && !transparentMode && studio.get("g.style") == 0 && studio.flag("g.refraction", true)
    val blur = if (glassAllowed && !transparentMode) {
        maxOf(config.blurRadius.value, if (config.blurRadius.value < 6f) defaultBlurDp else config.blurRadius.value)
            .coerceIn(6f, 30f)
    } else 0f
    val vibrancy = if (glassAllowed) {
        ((config.saturation - 0.5f) / 0.5f).coerceIn(1.2f, 2.4f)
    } else 1f
    val resolvedRes = base.backdropResolution ?: 0.85f
    val resolvedLensHeight = if (refracts) maxOf(base.lensHeightDp, lensHeightDp) else 0f
    val resolvedLensAmount = if (refracts) maxOf(base.lensAmountDp, lensAmountDp) else 0f
    val resolvedRim = if (glassAllowed) maxOf(config.borderAlpha, 0.32f).coerceIn(0f, 0.72f) else 0f
    return remember(base, config, glassAllowed, blur, vibrancy, refracts, resolvedRes, resolvedLensHeight, resolvedLensAmount, resolvedRim) {
        base.copy(
            blurDp = blur,
            vibrancy = vibrancy,
            refraction = refracts,
            lensHeightDp = resolvedLensHeight,
            lensAmountDp = resolvedLensAmount,
            rimOpacity = resolvedRim,
            backdropResolution = resolvedRes
        )
    }
}

@Composable
internal fun Modifier.auraMusicOverlayGlass(
    shape: Shape,
    backdrop: GlassBackdropState?,
    isDark: Boolean,
    enabled: Boolean,
    blurDp: Dp,
    rimStrength: Float,
    isDialog: Boolean = false,
    minTintAlpha: Float? = null
): Modifier {
    val tokens = AuraTheme.tokens
    val config = LocalAuraGlassConfig.current
    val useGlass = tokens.isGlassEnabled && enabled && config.isTranslucent
    if (!useGlass) {
        val opaqueFill = if (tokens.isGlassEnabled && config.preset == GlassStylePreset.OPAQUE_FALLBACK) {
            config.customTint.copy(alpha = 1f)
        } else {
            tokens.elevatedSurface.copy(alpha = 1f)
        }
        return this
            .clip(shape)
            .background(opaqueFill)
    }
    val transparentMode = LocalPlayerStudio.current.get("g.style") == 2
    val effectiveBlur = if (transparentMode) 0.dp else maxOf(config.blurRadius, blurDp.coerceAtLeast(6.dp)).coerceIn(6.dp, 30.dp)
    val baseTint = when {
        config.customTint.isChromaticTint() -> config.customTint
        isDark -> Color(0xFF121212)
        else -> Color(0xFFFAFAFA)
    }
    val defaultFloor = if (isDark) 0.40f else 0.56f
    val resolvedFloor = minTintAlpha ?: defaultFloor
    val topAlpha = when {
        transparentMode -> .16f
        else -> maxOf(config.opacity, resolvedFloor).coerceIn(if (minTintAlpha != null) .16f else .32f,.88f)
    }
    val bottomAlpha = if (transparentMode) .12f else (topAlpha - .04f).coerceIn(.14f,.90f)
    val depthSheen = Brush.verticalGradient(
        0f to Color.White.copy(alpha = if (isDark) 0.08f else 0.22f),
        0.45f to Color.Transparent,
        1f to Color.Black.copy(alpha = if (isDark) 0.12f else 0.04f)
    )
    val frostedFilm = Brush.verticalGradient(
        0f to baseTint.copy(alpha = topAlpha),
        1f to baseTint.copy(alpha = bottomAlpha)
    )
    val fallbackFilm = if (transparentMode) frostedFilm else Brush.verticalGradient(
        0f to baseTint.copy(alpha = (topAlpha + 0.18f).coerceAtMost(0.92f)),
        1f to baseTint.copy(alpha = (bottomAlpha + 0.16f).coerceAtMost(0.88f))
    )
    val surface = if (backdrop != null && effectiveBlur > 0.dp) {
        Modifier.menuFrost(
            backdrop, effectiveBlur, shape,
            onDrawFrosted = {
                drawRect(frostedFilm)
                if (!transparentMode) drawRect(depthSheen)
            },
            onDrawFallback = {
                drawRect(fallbackFilm)
                if (!transparentMode) drawRect(depthSheen)
            }
        )
    } else {
        Modifier
            .background(if (effectiveBlur <= 0.dp) frostedFilm else fallbackFilm)
            .then(if (!transparentMode) Modifier.background(depthSheen) else Modifier)
    }
    val resolvedRim = maxOf(config.borderAlpha, rimStrength).coerceIn(0.32f, 0.65f)
    val elevation = if (transparentMode) 0.dp else if (isDialog) 22.dp else 18.dp
    return this
        .then(
            if (elevation > 0.dp) {
                Modifier.shadow(
                    elevation = elevation,
                    shape = shape,
                    ambientColor = Color.Black.copy(alpha = if (isDark) 0.28f else 0.12f),
                    spotColor = Color.Black.copy(alpha = if (isDark) 0.28f else 0.16f)
                )
            } else Modifier
        )
        .clip(shape)
        .then(surface)
        .then(
            if (resolvedRim > 0.01f) {
                Modifier.auraMusicSpecularRim(
                    shape = shape,
                    strength = resolvedRim,
                    width = 0.8.dp
                )
            } else Modifier
        )
}

@Composable
internal fun Modifier.playerGlass(shape: Shape): Modifier {
    val studio = LocalPlayerStudio.current
    if (!studio.flag("g.player",true)) return clip(shape)
    val opacity = if (studio.get("g.style")==2) .06f else studio.get("g.opacity",32) / 100f
    val tint = studio.color("g.tint",Color.Black).copy(alpha=opacity)
    val rim = studio.color("g.rim",Color.White).copy(alpha=studio.get("g.highlight",55)/100f)
    return clip(shape).background(tint).background(glassLight)
        .border(1.dp, Brush.linearGradient(listOf(rim, Color.Transparent, rim)), shape)
}

@Composable
internal fun Modifier.auraMusicOutputCardSurface(
    shape: Shape,
    backdrop: GlassBackdropState?,
    glassEnabled: Boolean,
    glassConfig: AuraGlassConfig,
    transparentMode: Boolean,
    shadowElevation: Dp = 10.dp
): Modifier {
    val tokens = AuraTheme.tokens
    val useGlass = tokens.isGlassEnabled && glassEnabled && glassConfig.isTranslucent
    return if (useGlass) {
        this.auraMusicDockGlass(
            shape = shape,
            backdrop = backdrop,
            isDark = true,
            tone = AuraMusicDockGlassTone.AUTO,
            config = glassConfig,
            shadowElevation = shadowElevation,
            transparentMode = transparentMode,
            enabled = true
        )
    } else {
        val opaqueFill = if (tokens.isGlassEnabled && glassEnabled &&
            glassConfig.preset == GlassStylePreset.OPAQUE_FALLBACK &&
            glassConfig.customTint.luminance() < 0.45f
        ) {
            glassConfig.customTint.copy(alpha = 1f)
        } else {
            Color(0xFF1C1C1E)
        }
        this
            .shadow(
                elevation = shadowElevation,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.28f),
                spotColor = Color.Black.copy(alpha = 0.34f)
            )
            .clip(shape)
            .background(opaqueFill)
            .auraMusicSpecularRim(shape = shape, strength = 0.22f, width = 0.75.dp)
    }
}

@Composable
internal fun PlayerOverlayHost(
    backdrop: GlassBackdropState?,
    blurDp: Int,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    if (backdrop != null) {
        content()
    } else {
        val density = LocalContext.current.resources.displayMetrics.density
        BlurredDialogHost(
            onDismiss = onDismiss,
            blurRadiusPx = (blurDp * density).toInt(),
            dimAmount = 0f,
            decorFitsSystemWindows = false,
            content = content
        )
    }
}

@Composable
internal fun BlurredDialogHost(
    onDismiss: () -> Unit,
    blurRadiusPx: Int,
    dimAmount: Float,
    decorFitsSystemWindows: Boolean = true,
    content: @Composable () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = decorFitsSystemWindows
        )
    ) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        DisposableEffect(window, blurRadiusPx, dimAmount) {
            window?.setDimAmount(dimAmount)
            if (Build.VERSION.SDK_INT >= 31 && window != null && blurRadiusPx > 0) {
                window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                window.attributes = window.attributes.apply { blurBehindRadius = blurRadiusPx }
            }
            onDispose {
                if (Build.VERSION.SDK_INT >= 31 && blurRadiusPx > 0) window?.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            }
        }
        content()
    }
}
