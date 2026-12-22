package com.aman.auramusic.ui.applemusic

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aman.auramusic.data.model.ThemeMode
import com.aman.auramusic.ui.theme.engine.AuraNavStyle
import com.aman.auramusic.ui.theme.engine.NavBarStyle
import com.aman.auramusic.ui.theme.engine.NavigationStudioSettings
import com.aman.auramusic.ui.theme.engine.ThemePaletteFactory
import com.aman.auramusic.ui.theme.engine.ThemePreset
import com.aman.auramusic.ui.theme.engine.ThemeProvider
import com.aman.auramusic.ui.theme.engine.ThemeTokens
import com.aman.auramusic.ui.theme.engine.resolveUsesLiquidCapsule
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private val ThemeDeckOrder = listOf(
    ThemePreset.AURA_DEFAULT,
    ThemePreset.APPLE_MUSIC,
    ThemePreset.SPOTIFY,
    ThemePreset.YOUTUBE_MUSIC
)

@Composable
fun ThemeChangerDeck(
    selectedPreset: ThemePreset,
    themeMode: ThemeMode,
    navBarStyle: NavBarStyle,
    navStudioSettings: NavigationStudioSettings = NavigationStudioSettings(),
    onSelectPreset: (ThemePreset) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onNavBarStyleChange: (NavBarStyle) -> Unit,
    onSelectAuraNavStyle: (AuraNavStyle) -> Unit = {},
    onOpenNavigationStudio: () -> Unit = {},
    glassLookLevel: Int,
    onGlassLookLevelChange: (Int) -> Unit,
    glassRefractionEnabled: Boolean,
    onGlassRefractionChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeTokens = ThemeProvider.tokens
    val isPreviewDark = when (themeMode) {
        ThemeMode.SYSTEM -> androidx.compose.foundation.isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val initialIndex = ThemeDeckOrder.indexOf(selectedPreset).coerceAtLeast(0)
    val pager = rememberPagerState(initialPage = initialIndex) { ThemeDeckOrder.size }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current

    LaunchedEffect(selectedPreset) {
        val targetIndex = ThemeDeckOrder.indexOf(selectedPreset)
        if (targetIndex >= 0 && targetIndex != pager.currentPage && !pager.isScrollInProgress) {
            pager.animateScrollToPage(targetIndex)
        }
    }

    val focusedPreset = ThemeDeckOrder[pager.currentPage.coerceIn(0, ThemeDeckOrder.lastIndex)]
    val focusedTokens = remember(focusedPreset, isPreviewDark) {
        ThemePaletteFactory.tokensFor(focusedPreset, isPreviewDark)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        AppearancePreview(themeMode, onThemeModeChange, activeTokens)

        // Overlapping Phone Preview Deck Stage
        SkinPhoneDeckStage(
            pager = pager,
            selectedPreset = selectedPreset,
            isPreviewDark = isPreviewDark,
            navBarStyle = navBarStyle,
            stageTokens = activeTokens,
            focusedTokens = focusedTokens,
            onCardTap = { pageIndex, tappedPreset ->
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                if (pageIndex == pager.currentPage) {
                    onSelectPreset(tappedPreset)
                } else {
                    scope.launch { pager.animateScrollToPage(pageIndex) }
                }
            }
        )

        // Interactive Gem Indicator Pills
        ThemeGemRow(
            focusedPreset = focusedPreset,
            selectedPreset = selectedPreset,
            isPreviewDark = isPreviewDark,
            tokens = activeTokens,
            onJump = { index, preset ->
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                scope.launch { pager.animateScrollToPage(index) }
                onSelectPreset(preset)
            }
        )

        // Focused Theme Copy + Apply CTA
        ThemeCopyAndApplyCard(
            focusedPreset = focusedPreset,
            isActive = focusedPreset == selectedPreset,
            focusedTokens = focusedTokens,
            activeTokens = activeTokens,
            navBarStyle = navBarStyle,
            onApply = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onSelectPreset(focusedPreset)
            }
        )

        // Navigation Bar Style Switcher + Levyra Navigation Studio launcher
        NavigationStyleSelectorCard(
            selectedStyle = navBarStyle,
            navStudioSettings = navStudioSettings,
            activeTokens = activeTokens,
            onSelectStyle = { style ->
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onNavBarStyleChange(style)
            },
            onSelectAuraStyle = { auraStyle ->
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onSelectAuraNavStyle(auraStyle)
            },
            onOpenStudio = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onOpenNavigationStudio()
            }
        )

        // Liquid Glass Clarity & Refraction Controls
        LiquidGlassTuningCard(
            activeTokens = activeTokens,
            navBarStyle = navBarStyle,
            glassLookLevel = glassLookLevel,
            onGlassLookLevelChange = onGlassLookLevelChange,
            glassRefractionEnabled = glassRefractionEnabled,
            onGlassRefractionChange = onGlassRefractionChange
        )
    }
}

@Composable
private fun SkinPhoneDeckStage(
    pager: PagerState,
    selectedPreset: ThemePreset,
    isPreviewDark: Boolean,
    navBarStyle: NavBarStyle,
    stageTokens: ThemeTokens,
    focusedTokens: ThemeTokens,
    onCardTap: (Int, ThemePreset) -> Unit
) {
    val spinTransition = rememberInfiniteTransition(label = "theme_stage_spin")
    val spinDegrees by spinTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 36_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "scallop_rotation"
    )
    val animatedGlow by animateColorAsState(
        targetValue = focusedTokens.accent,
        animationSpec = tween(320),
        label = "theme_stage_glow"
    )

    val stageShape = RoundedCornerShape(28.dp)
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(344.dp)
            .clip(stageShape)
            .background(
                if (stageTokens.isDark) stageTokens.elevatedSurface.copy(alpha = 0.72f)
                else Color(0xFFEEEEF3)
            )
            .border(1.dp, stageTokens.cardBorder, stageShape)
    ) {
        // Radial glow + subtle spinning scalloped halo
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                Brush.radialGradient(
                    colors = listOf(
                        animatedGlow.copy(alpha = if (stageTokens.isDark) 0.42f else 0.24f),
                        animatedGlow.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = Offset(size.width / 2f, size.height * 0.48f),
                    radius = size.width * 0.78f
                )
            )
            drawRotatingScallopHalo(
                color = animatedGlow.copy(alpha = if (stageTokens.isDark) 0.16f else 0.14f),
                center = Offset(size.width / 2f, size.height * 0.50f),
                radius = minOf(size.width, size.height) * 0.39f,
                rotationDeg = spinDegrees
            )
        }

        // Index indicator badge
        Text(
            text = "${pager.currentPage + 1} / ${ThemeDeckOrder.size}",
            color = stageTokens.secondaryText,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        )

        val phoneWidth = 146.dp
        val sidePadding = ((maxWidth - phoneWidth) / 2).coerceAtLeast(0.dp)

        HorizontalPager(
            state = pager,
            contentPadding = PaddingValues(horizontal = sidePadding),
            pageSpacing = (-22).dp,
            beyondViewportPageCount = 2,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val preset = ThemeDeckOrder[page]
            val pageTokens = remember(preset, isPreviewDark) {
                ThemePaletteFactory.tokensFor(preset, isPreviewDark)
            }
            val isApplied = preset == selectedPreset
            val cardLiquid = resolveUsesLiquidCapsule(navBarStyle, pageTokens)

            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(phoneWidth)
                        .aspectRatio(0.56f)
                        .graphicsLayer {
                            val offset = (pager.currentPage - page + pager.currentPageOffsetFraction).coerceIn(-2f, 2f)
                            val distance = abs(offset)
                            rotationZ = offset * 9f
                            translationY = distance * distance * 24.dp.toPx()
                            translationX = offset * 16.dp.toPx()
                            scaleX = 1f - 0.16f * distance.coerceAtMost(1.5f)
                            scaleY = scaleX
                            alpha = 1f - 0.38f * distance.coerceAtMost(1.6f)
                            shadowElevation = (1f - distance.coerceAtMost(1f)) * 28.dp.toPx()
                            shape = RoundedCornerShape(22.dp)
                            clip = true
                        }
                        .background(pageTokens.background)
                        .border(
                            width = if (isApplied) 2.dp else 1.dp,
                            color = if (isApplied) pageTokens.accent else pageTokens.cardBorder,
                            shape = RoundedCornerShape(22.dp)
                        )
                        .selectable(selected = isApplied, role = Role.RadioButton) {
                            onCardTap(page, preset)
                        }
                        .semantics { contentDescription = preset.title }
                ) {
                    SkinPhonePreviewCanvas(
                        preset = preset,
                        tokens = pageTokens,
                        usesLiquidCapsule = cardLiquid,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (isApplied) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(pageTokens.accent),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Active",
                                tint = pageTokens.onAccent,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawRotatingScallopHalo(
    color: Color,
    center: Offset,
    radius: Float,
    rotationDeg: Float
) {
    val lobes = 9
    val steps = lobes * 10
    val path = Path()
    val rotRad = rotationDeg * (PI / 180.0)
    for (i in 0..steps) {
        val angle = (i.toDouble() / steps) * 2.0 * PI
        val wave = 0.88f + 0.12f * cos(lobes * angle).toFloat()
        val r = radius * wave
        val theta = angle + rotRad
        val x = center.x + r * cos(theta).toFloat()
        val y = center.y + r * sin(theta).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path = path, color = color)
}

@Composable
private fun SkinPhonePreviewCanvas(
    preset: ThemePreset,
    tokens: ThemeTokens,
    usesLiquidCapsule: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        drawRect(tokens.background)
        when (preset) {
            ThemePreset.AURA_DEFAULT -> drawAuraPhonePreview(tokens, usesLiquidCapsule, w, h)
            ThemePreset.APPLE_MUSIC -> drawAppleMusicPhonePreview(tokens, usesLiquidCapsule, w, h)
            ThemePreset.SPOTIFY -> drawSpotifyPhonePreview(tokens, usesLiquidCapsule, w, h)
            ThemePreset.YOUTUBE_MUSIC -> drawYouTubeMusicPhonePreview(tokens, usesLiquidCapsule, w, h)
        }
    }
}

private fun DrawScope.drawPreviewLine(color: Color, x: Float, y: Float, width: Float, strokeHeight: Float) {
    drawRoundRect(
        color = color,
        topLeft = Offset(x, y),
        size = Size(width, strokeHeight),
        cornerRadius = CornerRadius(strokeHeight / 2f)
    )
}

private fun DrawScope.drawLiquidCapsulePreviewFooter(
    tokens: ThemeTokens,
    w: Float,
    h: Float,
    activeIndex: Int = 0
) {
    val pad = w * 0.06f
    val gap = w * 0.03f
    val miniY = h * 0.775f
    val miniH = h * 0.062f
    // Floating Liquid Capsule MiniPlayer
    drawRoundRect(
        color = if (tokens.isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.92f),
        topLeft = Offset(pad, miniY),
        size = Size(w - pad * 2, miniH),
        cornerRadius = CornerRadius(miniH / 2f)
    )
    drawRoundRect(
        color = tokens.accent.copy(alpha = 0.85f),
        topLeft = Offset(pad + 5.dp.toPx(), miniY + miniH * 0.22f),
        size = Size(miniH * 0.56f, miniH * 0.56f),
        cornerRadius = CornerRadius(3.dp.toPx())
    )
    drawPreviewLine(
        color = tokens.primaryText.copy(alpha = 0.85f),
        x = pad + 18.dp.toPx(),
        y = miniY + miniH * 0.40f,
        width = w * 0.36f,
        strokeHeight = 2.dp.toPx()
    )

    // Floating Liquid Capsule Pill + Detached Search Orb
    val navY = h * 0.855f
    val navH = h * 0.088f
    val orbDia = navH
    val capsuleW = w - pad * 2 - gap - orbDia
    val capsuleColor = if (tokens.isDark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.94f)
    drawRoundRect(
        color = capsuleColor,
        topLeft = Offset(pad, navY),
        size = Size(capsuleW, navH),
        cornerRadius = CornerRadius(navH / 2f)
    )
    // Specular rim stroke
    drawRoundRect(
        color = Color.White.copy(alpha = if (tokens.isDark) 0.30f else 0.70f),
        topLeft = Offset(pad, navY),
        size = Size(capsuleW, navH),
        cornerRadius = CornerRadius(navH / 2f),
        style = Stroke(width = 0.7.dp.toPx())
    )
    val slotW = capsuleW / 3f
    drawRoundRect(
        color = tokens.accent.copy(alpha = 0.24f),
        topLeft = Offset(pad + 3.dp.toPx() + activeIndex * slotW, navY + 3.dp.toPx()),
        size = Size((slotW - 6.dp.toPx()).coerceAtLeast(10f), navH - 6.dp.toPx()),
        cornerRadius = CornerRadius(navH / 2f)
    )
    repeat(3) { i ->
        drawCircle(
            color = if (i == activeIndex) tokens.accent else tokens.secondaryText.copy(alpha = 0.65f),
            radius = 2.4.dp.toPx(),
            center = Offset(pad + slotW * (i + 0.5f), navY + navH / 2f)
        )
    }
    // Search orb
    val orbCenterX = w - pad - orbDia / 2f
    drawCircle(
        color = capsuleColor,
        radius = orbDia / 2f,
        center = Offset(orbCenterX, navY + navH / 2f)
    )
    drawCircle(
        color = Color.White.copy(alpha = if (tokens.isDark) 0.30f else 0.70f),
        radius = orbDia / 2f,
        center = Offset(orbCenterX, navY + navH / 2f),
        style = Stroke(width = 0.7.dp.toPx())
    )
    drawCircle(
        color = tokens.secondaryText,
        radius = 2.4.dp.toPx(),
        center = Offset(orbCenterX, navY + navH / 2f),
        style = Stroke(width = 1.2.dp.toPx())
    )
}

private fun DrawScope.drawAuraPhonePreview(
    tokens: ThemeTokens,
    usesLiquidCapsule: Boolean,
    w: Float,
    h: Float
) {
    val pad = w * 0.08f
    drawRect(
        Brush.verticalGradient(
            listOf(tokens.accent.copy(alpha = if (tokens.isDark) 0.32f else 0.16f), Color.Transparent),
            endY = h * 0.52f
        )
    )
    drawPreviewLine(tokens.primaryText, pad, h * 0.075f, w * 0.34f, 4.5.dp.toPx())
    // Hero glass card
    drawRoundRect(
        Brush.linearGradient(listOf(tokens.accent.copy(alpha = 0.85f), Color(0xFF8E2DE2))),
        Offset(pad, h * 0.15f),
        Size(w - pad * 2, h * 0.28f),
        CornerRadius(9.dp.toPx())
    )
    drawPreviewLine(Color.White, pad + 8.dp.toPx(), h * 0.36f, w * 0.42f, 2.5.dp.toPx())
    drawPreviewLine(tokens.primaryText, pad, h * 0.48f, w * 0.32f, 3.dp.toPx())
    val tileW = (w - pad * 2 - 6.dp.toPx()) / 2f
    repeat(2) { i ->
        drawRoundRect(
            tokens.cardBackground,
            Offset(pad + i * (tileW + 6.dp.toPx()), h * 0.53f),
            Size(tileW, tileW * 0.95f),
            CornerRadius(7.dp.toPx())
        )
    }
    if (usesLiquidCapsule) {
        drawLiquidCapsulePreviewFooter(tokens, w, h, activeIndex = 0)
    } else {
        drawRect(tokens.navBarBackground, Offset(0f, h * 0.88f), Size(w, h * 0.12f))
        repeat(4) { i ->
            drawCircle(
                color = if (i == 0) tokens.accent else tokens.inactiveNavigation,
                radius = 2.4.dp.toPx(),
                center = Offset(w * (i + 0.5f) / 4f, h * 0.94f)
            )
        }
    }
}

private fun DrawScope.drawAppleMusicPhonePreview(
    tokens: ThemeTokens,
    usesLiquidCapsule: Boolean,
    w: Float,
    h: Float
) {
    val pad = w * 0.07f
    val gap = w * 0.04f
    drawPreviewLine(tokens.primaryText, pad, h * 0.075f, w * 0.34f, 4.8.dp.toPx())
    drawPreviewLine(tokens.divider, pad, h * 0.115f, w - pad * 2, 0.7.dp.toPx())
    val heroW = w - pad - gap - w * 0.12f
    val heroH = heroW / 1.48f
    drawPreviewLine(tokens.secondaryText, pad, h * 0.145f, w * 0.22f, 1.6.dp.toPx())
    drawPreviewLine(tokens.primaryText, pad, h * 0.17f, w * 0.48f, 2.5.dp.toPx())
    drawRoundRect(
        Brush.linearGradient(listOf(tokens.accent, Color(0xFF9C27B0))),
        Offset(pad, h * 0.205f),
        Size(heroW, heroH),
        CornerRadius(5.dp.toPx())
    )
    drawRoundRect(
        tokens.cardBackground,
        Offset(pad + heroW + gap, h * 0.205f),
        Size(w - (pad + heroW + gap), heroH),
        CornerRadius(5.dp.toPx())
    )
    val rowsTop = h * 0.205f + heroH + h * 0.045f
    drawPreviewLine(tokens.primaryText, pad, rowsTop, w * 0.40f, 3.dp.toPx())
    repeat(3) { i ->
        val y = rowsTop + h * 0.032f + i * h * 0.06f
        drawRoundRect(tokens.cardBackground, Offset(pad, y), Size(h * 0.044f, h * 0.044f), CornerRadius(2.dp.toPx()))
        drawPreviewLine(tokens.primaryText, pad + h * 0.056f, y + h * 0.012f, w * 0.36f, 1.8.dp.toPx())
        drawPreviewLine(tokens.secondaryText, pad + h * 0.056f, y + h * 0.030f, w * 0.24f, 1.2.dp.toPx())
    }
    if (usesLiquidCapsule) {
        drawLiquidCapsulePreviewFooter(tokens, w, h, activeIndex = 0)
    } else {
        drawRect(tokens.navBarBackground, Offset(0f, h * 0.88f), Size(w, h * 0.12f))
        repeat(4) { i ->
            drawCircle(
                color = if (i == 0) tokens.accent else tokens.inactiveNavigation,
                radius = 2.4.dp.toPx(),
                center = Offset(w * (i + 0.5f) / 4f, h * 0.94f)
            )
        }
    }
}

private fun DrawScope.drawSpotifyPhonePreview(
    tokens: ThemeTokens,
    usesLiquidCapsule: Boolean,
    w: Float,
    h: Float
) {
    val pad = w * 0.07f
    val gap = w * 0.038f
    drawRect(
        Brush.verticalGradient(
            listOf(Color(0xFF284D38), tokens.background),
            endY = h * 0.42f
        ),
        Offset.Zero,
        Size(w, h * 0.42f)
    )
    repeat(3) { idx ->
        val x = pad + idx * (w * 0.24f + gap * 0.5f)
        drawRoundRect(
            color = if (idx == 0) tokens.accent else tokens.elevatedSurface,
            topLeft = Offset(x, h * 0.075f),
            size = Size(w * 0.22f, h * 0.036f),
            cornerRadius = CornerRadius(h * 0.018f)
        )
    }
    val tileW = (w - pad * 2 - gap) / 2f
    val tileH = h * 0.056f
    repeat(6) { idx ->
        val x = pad + (idx % 2) * (tileW + gap)
        val y = h * 0.145f + (idx / 2) * (tileH + gap * 0.7f)
        drawRoundRect(
            color = if (tokens.isDark) Color.White.copy(alpha = 0.09f) else tokens.cardBackground,
            topLeft = Offset(x, y),
            size = Size(tileW, tileH),
            cornerRadius = CornerRadius(2.dp.toPx())
        )
        drawRect(tokens.elevatedSurface, Offset(x, y), Size(tileH, tileH))
    }
    drawPreviewLine(tokens.primaryText, pad, h * 0.43f, w * 0.48f, 3.dp.toPx())
    val card = (w - pad * 2 - gap) / 2.25f
    repeat(2) { idx ->
        drawRoundRect(
            color = tokens.elevatedSurface,
            topLeft = Offset(pad + idx * (card + gap), h * 0.475f),
            size = Size(card, card),
            cornerRadius = CornerRadius(3.dp.toPx())
        )
    }
    if (usesLiquidCapsule) {
        drawLiquidCapsulePreviewFooter(tokens, w, h, activeIndex = 0)
    } else {
        drawRoundRect(Color(0xFF284635), Offset(pad * 0.6f, h * 0.79f), Size(w - pad * 1.2f, h * 0.062f), CornerRadius(3.dp.toPx()))
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, tokens.navBarBackground), startY = h * 0.86f, endY = h), Offset(0f, h * 0.86f), Size(w, h * 0.14f))
        repeat(4) { i ->
            drawCircle(
                color = if (i == 0) tokens.accent else tokens.inactiveNavigation,
                radius = 2.4.dp.toPx(),
                center = Offset(w * (i + 0.5f) / 4f, h * 0.935f)
            )
        }
    }
}

private fun DrawScope.drawYouTubeMusicPhonePreview(
    tokens: ThemeTokens,
    usesLiquidCapsule: Boolean,
    w: Float,
    h: Float
) {
    val pad = w * 0.065f
    drawRect(
        Brush.verticalGradient(
            listOf(Color(0xFF421928), tokens.background),
            endY = h * 0.34f
        ),
        size = Size(w, h * 0.34f)
    )
    drawCircle(Color(0xFFFF0033), 4.2.dp.toPx(), Offset(pad + 4.dp.toPx(), h * 0.078f))
    drawPreviewLine(tokens.primaryText, pad + 11.dp.toPx(), h * 0.072f, w * 0.22f, 3.dp.toPx())
    repeat(3) { i ->
        drawRoundRect(
            tokens.chipUnselectedBackground,
            Offset(pad + i * w * 0.27f, h * 0.12f),
            Size(w * 0.24f, h * 0.036f),
            CornerRadius(2.dp.toPx())
        )
    }
    drawPreviewLine(tokens.primaryText, pad, h * 0.185f, w * 0.38f, 3.5.dp.toPx())
    repeat(4) { i ->
        val y = h * 0.215f + i * h * 0.064f
        drawRect(tokens.elevatedSurface, Offset(pad, y), Size(h * 0.048f, h * 0.048f))
        drawPreviewLine(tokens.primaryText, pad + h * 0.062f, y + h * 0.014f, w * 0.42f, 1.8.dp.toPx())
        drawPreviewLine(tokens.secondaryText, pad + h * 0.062f, y + h * 0.033f, w * 0.28f, 1.2.dp.toPx())
    }
    drawPreviewLine(tokens.primaryText, pad, h * 0.50f, w * 0.34f, 3.dp.toPx())
    val tile = w * 0.28f
    repeat(3) { i ->
        drawRoundRect(
            tokens.elevatedSurface,
            Offset(pad + i * (tile + 4.dp.toPx()), h * 0.535f),
            Size(tile, tile),
            CornerRadius(2.dp.toPx())
        )
    }
    if (usesLiquidCapsule) {
        drawLiquidCapsulePreviewFooter(tokens, w, h, activeIndex = 0)
    } else {
        val miniTop = h * 0.79f
        drawRect(tokens.miniPlayerBackground, Offset(0f, miniTop), Size(w, h * 0.064f))
        drawRect(tokens.accent, Offset(0f, miniTop + h * 0.064f - 1.4.dp.toPx()), Size(w * 0.45f, 1.4.dp.toPx()))
        drawRect(tokens.navBarBackground, Offset(0f, h * 0.854f), Size(w, h * 0.146f))
        repeat(4) { i ->
            drawCircle(
                color = if (i == 0) tokens.primaryText else tokens.inactiveNavigation,
                radius = 2.4.dp.toPx(),
                center = Offset(w * (i + 0.5f) / 4f, h * 0.925f)
            )
        }
    }
}

@Composable
private fun ThemeGemRow(
    focusedPreset: ThemePreset,
    selectedPreset: ThemePreset,
    isPreviewDark: Boolean,
    tokens: ThemeTokens,
    onJump: (Int, ThemePreset) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectableGroup(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        ThemeDeckOrder.forEachIndexed { index, preset ->
            val presetTokens = remember(preset, isPreviewDark) {
                ThemePaletteFactory.tokensFor(preset, isPreviewDark)
            }
            val isFocused = preset == focusedPreset
            val isActive = preset == selectedPreset
            val gemWidth by animateDpAsState(
                targetValue = if (isFocused) 42.dp else 30.dp,
                animationSpec = tween(220),
                label = "gem_width"
            )
            Box(
                modifier = Modifier
                    .padding(horizontal = 6.dp)
                    .width(gemWidth)
                    .height(30.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(
                                presetTokens.accent,
                                presetTokens.elevatedSurface
                            )
                        )
                    )
                    .border(
                        width = if (isFocused) 2.dp else 1.dp,
                        color = if (isFocused) tokens.primaryText else tokens.divider,
                        shape = CircleShape
                    )
                    .selectable(selected = isFocused, role = Role.Tab) {
                        onJump(index, preset)
                    }
                    .semantics { contentDescription = preset.title },
                contentAlignment = Alignment.Center
            ) {
                if (isActive) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ThemeCopyAndApplyCard(
    focusedPreset: ThemePreset,
    isActive: Boolean,
    focusedTokens: ThemeTokens,
    activeTokens: ThemeTokens,
    navBarStyle: NavBarStyle,
    onApply: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(activeTokens.cardBackground)
            .border(1.dp, focusedTokens.accent.copy(alpha = if (isActive) 0.55f else 0.25f), RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AnimatedContent(
            targetState = focusedPreset,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(150)) },
            label = "theme_copy_block"
        ) { shown ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = shown.title,
                        color = activeTokens.primaryText,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                if (isActive) focusedTokens.accent.copy(alpha = 0.18f)
                                else activeTokens.inputBackground
                            )
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (isActive) "Active" else shown.tagline,
                            color = if (isActive) focusedTokens.accent else activeTokens.secondaryText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
                Text(
                    text = shown.description,
                    color = activeTokens.secondaryText,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
            }
        }

        val ctaColor by animateColorAsState(
            targetValue = if (isActive) focusedTokens.accent.copy(alpha = 0.16f) else focusedTokens.accent,
            animationSpec = tween(240),
            label = "apply_cta_bg"
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .clip(RoundedCornerShape(23.dp))
                .background(ctaColor)
                .border(
                    width = if (isActive) 1.dp else 0.dp,
                    color = if (isActive) focusedTokens.accent else Color.Transparent,
                    shape = RoundedCornerShape(23.dp)
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = !isActive,
                    onClick = onApply
                ),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isActive) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = focusedTokens.accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = if (isActive) "${focusedPreset.title} Applied" else "Apply ${focusedPreset.title}",
                    color = if (isActive) focusedTokens.accent else focusedTokens.onAccent,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun NavigationStyleSelectorCard(
    selectedStyle: NavBarStyle,
    navStudioSettings: NavigationStudioSettings,
    activeTokens: ThemeTokens,
    onSelectStyle: (NavBarStyle) -> Unit,
    onSelectAuraStyle: (AuraNavStyle) -> Unit,
    onOpenStudio: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(activeTokens.cardBackground)
            .border(1.dp, activeTokens.cardBorder, RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Navigation Bar Style",
                    color = activeTokens.primaryText,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = navStudioSettings.style.title,
                    color = activeTokens.accent,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = navStudioSettings.style.description,
                    color = activeTokens.secondaryText,
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Quick nav style selector chips (Exhale Glass / Liquid Capsule / Liquid Glass / Classic Dock)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AuraNavStyle.studioOrder.forEach { option ->
                val isSelected = navStudioSettings.style == option
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (isSelected) activeTokens.accent.copy(alpha = 0.20f)
                            else activeTokens.inputBackground
                        )
                        .border(
                            width = if (isSelected) 1.dp else 0.5.dp,
                            color = if (isSelected) activeTokens.accent else activeTokens.divider,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .clickable { onSelectAuraStyle(option) }
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = when (option) {
                            AuraNavStyle.ExhaleGlass -> "Exhale"
                            AuraNavStyle.LiquidCapsule -> "Capsule"
                            AuraNavStyle.LiquidGlass -> "Glass"
                            AuraNavStyle.YtMusic -> "Classic"
                        },
                        color = if (isSelected) activeTokens.accent else activeTokens.secondaryText,
                        fontSize = 11.5.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Launch full Levyra-inspired Navigation Studio overlay
        val activeTuning = navStudioSettings.activeTuning()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(activeTokens.accent.copy(alpha = 0.14f))
                .border(1.dp, activeTokens.accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                .clickable(onClick = onOpenStudio)
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(activeTokens.accent.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = null,
                    tint = activeTokens.accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Open Navigation Studio",
                    color = activeTokens.primaryText,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${navStudioSettings.style.title} • ${activeTuning.labels.label} • ${activeTuning.colorSource.label}",
                    color = activeTokens.secondaryText,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = activeTokens.accent,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun LiquidGlassTuningCard(
    activeTokens: ThemeTokens,
    navBarStyle: NavBarStyle,
    glassLookLevel: Int,
    onGlassLookLevelChange: (Int) -> Unit,
    glassRefractionEnabled: Boolean,
    onGlassRefractionChange: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(activeTokens.cardBackground)
            .border(1.dp, activeTokens.cardBorder, RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = activeTokens.accent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Liquid Glass Optical Look",
                    color = activeTokens.primaryText,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            val lookLabel = when {
                glassLookLevel < 30 -> "Clear"
                glassLookLevel > 70 -> "Frosted"
                else -> "Balanced"
            }
            Text(
                text = lookLabel,
                color = activeTokens.accent,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Slider(
            value = glassLookLevel.toFloat(),
            onValueChange = { onGlassLookLevelChange(it.toInt().coerceIn(0, 100)) },
            valueRange = 0f..100f,
            colors = SliderDefaults.colors(
                thumbColor = activeTokens.accent,
                activeTrackColor = activeTokens.accent,
                inactiveTrackColor = activeTokens.progressTrack
            )
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Clear Glass", color = activeTokens.tertiaryText, fontSize = 11.sp)
            Text(
                text = if (navBarStyle == NavBarStyle.DOCKED_CLASSIC) "Switch to Liquid Capsule to preview" else "Live on dock & mini-player",
                color = activeTokens.tertiaryText,
                fontSize = 11.sp
            )
            Text("Tinted Frost", color = activeTokens.tertiaryText, fontSize = 11.sp)
        }

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp)
                    .height(0.5.dp)
                    .background(activeTokens.divider)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onGlassRefractionChange(!glassRefractionEnabled) },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Optical Edge Refraction",
                        color = activeTokens.primaryText,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Subtle AGSL prism bend along glass capsule rims",
                        color = activeTokens.secondaryText,
                        fontSize = 11.5.sp
                    )
                }
                Switch(
                    checked = glassRefractionEnabled,
                    onCheckedChange = onGlassRefractionChange,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = activeTokens.onAccent,
                        checkedTrackColor = activeTokens.accent
                    )
                )
            }
        }
    }
}
