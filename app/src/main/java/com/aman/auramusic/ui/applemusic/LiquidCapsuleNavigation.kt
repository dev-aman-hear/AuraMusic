package com.aman.auramusic.ui.applemusic

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import com.aman.auramusic.R
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aman.auramusic.ui.theme.engine.GlassBackdropState
import com.aman.auramusic.ui.theme.LocalAuraGlassConfig
import com.aman.auramusic.ui.theme.exhaleDockGlass
import com.aman.auramusic.ui.theme.rememberExhaleDockGlassStyle
import com.aman.auramusic.ui.theme.engine.LocalAuraGlassStyle
import com.aman.auramusic.ui.theme.engine.LocalGlassBackdrop
import com.aman.auramusic.ui.theme.engine.ThemePreset
import com.aman.auramusic.ui.theme.engine.ThemeProvider
import com.aman.auramusic.ui.theme.engine.ThemeTokens
import com.aman.auramusic.ui.theme.engine.glassFrost
import com.aman.auramusic.ui.themes.applemusic.exhaleSpecularRim
import kotlin.math.abs
import kotlin.math.roundToInt

private val LiquidCapsuleFullHeight = 58.dp
private val LiquidCapsuleCompactHeight = 54.dp
private val LiquidCapsuleCorner = 32.dp
private val LiquidCapsuleOrbGap = 10.dp
private val LiquidCapsuleHorizontalPadding = 16.dp
private val LiquidCapsuleBottomPadding = 8.dp
private val LiquidCapsuleBlur = 8.dp
private val MiniCapsuleBlur = 8.dp

@Immutable
private data class LiquidNavTabEntry(
    val tab: AppleMusicTab,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

@Immutable
internal data class LiquidCapsuleColors(
    val isDark: Boolean,
    val surfaceTint: Color,
    val fallbackSurface: Color,
    val indicatorFill: Color,
    val activeContent: Color,
    val inactiveContent: Color,
    val rimBrush: Brush
)

internal fun liquidCapsuleRim(isDark: Boolean): Brush = Brush.linearGradient(
    0f to Color.White.copy(alpha = if (isDark) 0.56f else 0.92f),
    0.45f to Color.White.copy(alpha = if (isDark) 0.18f else 0.42f),
    1f to Color.White.copy(alpha = if (isDark) 0.34f else 0.70f)
)

@Composable
internal fun rememberLiquidCapsuleColors(tokens: ThemeTokens): LiquidCapsuleColors {
    val isDark = tokens.isDark
    val isSpotify = tokens.preset == ThemePreset.SPOTIFY
    val isYtm = tokens.preset == ThemePreset.YOUTUBE_MUSIC

    val activeTint = when {
        isSpotify -> if (isDark) Color(0xFF1ED760) else Color(0xFF169C46)
        isYtm -> if (isDark) Color(0xFFFF4E45) else Color(0xFFFF0033)
        else -> tokens.accent
    }

    val surfaceTint = when {
        !isDark -> Color(0xFFFAFAFA).copy(alpha = 0.50f)
        isSpotify -> Color(0xFF1A241E).copy(alpha = 0.34f)
        isYtm -> Color(0xFF1C1C20).copy(alpha = 0.34f)
        else -> Color(0xFF1C1C20).copy(alpha = 0.32f)
    }

    val fallbackSurface = when {
        !isDark -> Color(0xFFF8F8FC).copy(alpha = 0.94f)
        isSpotify -> Color(0xFF222B25).copy(alpha = 0.90f)
        isYtm -> Color(0xFF24242A).copy(alpha = 0.90f)
        else -> Color(0xFF262632).copy(alpha = 0.90f)
    }

    val indicatorFill = when {
        !isDark -> Color.White.copy(alpha = 0.95f)
        isSpotify -> Color(0xFF1ED760).copy(alpha = 0.24f)
        isYtm -> Color(0xFFFF0033).copy(alpha = 0.26f)
        else -> Color.White.copy(alpha = 0.20f)
    }

    val inactiveContent = if (isDark) {
        Color(0xFFD4D4DF)
    } else {
        Color(0xFF42424A)
    }

    val studio = LocalPlayerStudio.current
    val base = remember(isDark, activeTint, surfaceTint, fallbackSurface, indicatorFill, inactiveContent) {
        LiquidCapsuleColors(
            isDark = isDark,
            surfaceTint = surfaceTint,
            fallbackSurface = fallbackSurface,
            indicatorFill = indicatorFill,
            activeContent = activeTint,
            inactiveContent = inactiveContent,
            rimBrush = liquidCapsuleRim(isDark)
        )
    }
    val surface = studio.color("g.tint", surfaceTint).copy(alpha =
        if (studio.get("g.style") == 2) .06f else studio.get("g.opacity",(surfaceTint.alpha*100).toInt()) / 100f)
    val adaptive = studio.flag("g.contrast",true)
    val dark = if (surface.alpha > .55f) surface.red*.30f+surface.green*.59f+surface.blue*.11f < .5f else isDark
    val ink = if (adaptive) { if (dark) Color.White else Color.Black } else studio.color("g.text", Color.White)
    return base.copy(surfaceTint = surface,
        indicatorFill = studio.color("g.puck",indicatorFill).copy(alpha=studio.get("g.puckOpacity",(indicatorFill.alpha*100).toInt())/100f),
        activeContent = if (adaptive && dark == isDark) activeTint else ink,
        inactiveContent = if (adaptive && dark == isDark) inactiveContent else ink.copy(alpha=.74f))
}

@Composable
internal fun Modifier.liquidCapsuleGlass(
    colors: LiquidCapsuleColors,
    glass: GlassBackdropState?,
    shape: Shape,
    elevation: Dp = 14.dp,
    mini: Boolean = false
): Modifier {
    val studio = LocalPlayerStudio.current
    if (!studio.flag(if (mini) "g.mini" else "g.nav",true))
        return clip(shape).background(colors.fallbackSurface.copy(alpha=1f))
    val sheen = Brush.verticalGradient(
        0f to studio.color("g.rim",Color.White).copy(alpha = studio.get("g.highlight",55)/100f * (if (colors.isDark) .25f else .8f)),
        0.45f to Color.Transparent,
        1f to Color.Black.copy(alpha = if (colors.isDark) 0.10f else 0.03f)
    )
    val baseGlass = if (glass != null) {
        Modifier.glassFrost(
            state = glass,
            blurRadius = LiquidCapsuleBlur,
            refractionShape = shape,
            followsLook = true,
            allowOutsideThemePreset = true,
            onDrawFrosted = {
                drawRect(colors.surfaceTint)
                drawRect(sheen)
            },
            onDrawFallback = {
                drawRect(colors.fallbackSurface)
                drawRect(sheen)
            }
        )
    } else {
        Modifier
            .background(colors.fallbackSurface)
            .drawBehind { drawRect(sheen) }
    }

    return this
        .shadow(
            elevation = elevation,
            shape = shape,
            ambientColor = Color.Black.copy(alpha = if (colors.isDark) 0.28f else 0.12f),
            spotColor = Color.Black.copy(alpha = if (colors.isDark) 0.36f else 0.18f)
        )
        .clip(shape)
        .then(baseGlass)
        .exhaleSpecularRim(shape, strength = studio.get("g.highlight",55)/100f, width = 0.85.dp)
}

@Composable
private fun primaryTabEntries(preset: ThemePreset): List<LiquidNavTabEntry> = remember(preset) {
    val middleLabel = when (preset) {
        ThemePreset.YOUTUBE_MUSIC -> "Explore"
        ThemePreset.SPOTIFY -> "Browse"
        ThemePreset.AURA_DEFAULT, ThemePreset.APPLE_MUSIC -> "New"
    }
    listOf(
        LiquidNavTabEntry(
            tab = AppleMusicTab.HOME,
            label = "Home",
            selectedIcon = Icons.Rounded.Home,
            unselectedIcon = Icons.Outlined.Home
        ),
        LiquidNavTabEntry(
            tab = AppleMusicTab.NEW,
            label = middleLabel,
            selectedIcon = Icons.Rounded.Explore,
            unselectedIcon = Icons.Outlined.Explore
        ),
        LiquidNavTabEntry(
            tab = AppleMusicTab.LIBRARY,
            label = "Library",
            selectedIcon = Icons.Rounded.LibraryMusic,
            unselectedIcon = Icons.Outlined.LibraryMusic
        )
    )
}

@Composable
fun LiquidCapsuleBottomDock(
    selectedTab: AppleMusicTab,
    isMinimized: Boolean,
    onSelectTab: (AppleMusicTab) -> Unit,
    onExpandFromMinimized: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = ThemeProvider.tokens
    val glass = LocalGlassBackdrop.current
    val colors = rememberLiquidCapsuleColors(tokens)
    val entries = primaryTabEntries(tokens.preset)

    val capsuleHeight by animateDpAsState(
        targetValue = if (isMinimized) LiquidCapsuleCompactHeight else LiquidCapsuleFullHeight,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "liquid_capsule_height"
    )
    val compactionFraction by animateFloatAsState(
        targetValue = if (isMinimized) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
        label = "liquid_capsule_compaction"
    )

    val searchSelected = selectedTab == AppleMusicTab.SEARCH
    val restingIndex = entries.indexOfFirst { it.tab == selectedTab }.let { if (it >= 0) it else 0 }
    var lastRestingIndex by remember { mutableStateOf(restingIndex) }
    if (!searchSelected) {
        lastRestingIndex = restingIndex
    }

    val detachFraction by animateFloatAsState(
        targetValue = if (searchSelected) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMediumLow),
        label = "liquid_search_detach"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(
                start = LiquidCapsuleHorizontalPadding,
                end = LiquidCapsuleHorizontalPadding,
                bottom = LiquidCapsuleBottomPadding
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LiquidMainCapsule(
            modifier = Modifier
                .weight(1f)
                .height(capsuleHeight),
            entries = entries,
            selectedTab = selectedTab,
            restingIndex = if (searchSelected) lastRestingIndex else restingIndex,
            indicatorAlpha = { 1f - detachFraction.coerceIn(0f, 1f) },
            compaction = compactionFraction,
            colors = colors,
            glass = glass,
            onSelectTab = { tab ->
                if (isMinimized) onExpandFromMinimized()
                onSelectTab(tab)
            }
        )

        Spacer(modifier = Modifier.width(LiquidCapsuleOrbGap))

        LiquidSearchOrb(
            size = capsuleHeight,
            isSelected = searchSelected,
            colors = colors,
            glass = glass,
            onClick = {
                if (isMinimized) onExpandFromMinimized()
                onSelectTab(AppleMusicTab.SEARCH)
            }
        )
    }
}

@Composable
private fun LiquidMainCapsule(
    modifier: Modifier,
    entries: List<LiquidNavTabEntry>,
    selectedTab: AppleMusicTab,
    restingIndex: Int,
    indicatorAlpha: () -> Float,
    compaction: Float,
    colors: LiquidCapsuleColors,
    glass: GlassBackdropState?,
    onSelectTab: (AppleMusicTab) -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val capsuleShape = RoundedCornerShape(LiquidCapsuleCorner)

    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(restingIndex.toFloat()) }

    val animatedPosition by animateFloatAsState(
        targetValue = if (isDragging) dragFraction else restingIndex.toFloat(),
        animationSpec = spring(dampingRatio = 0.48f, stiffness = Spring.StiffnessMediumLow),
        label = "capsule_pill_pos"
    )
    val dragLift by animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
        label = "capsule_drag_lift"
    )

    val displayPosition = if (isDragging) dragFraction else animatedPosition

    BoxWithConstraints(
        modifier = modifier
            .liquidCapsuleGlass(
                colors = colors,
                glass = glass,
                shape = capsuleShape,
                elevation = 14.dp
            )
            .pointerInput(entries, selectedTab) {
                detectHorizontalDragGestures(
                    onDragStart = { startOffset ->
                        isDragging = true
                        val slot = (size.width / entries.size.toFloat()).coerceAtLeast(1f)
                        dragFraction = ((startOffset.x / slot) - 0.5f).coerceIn(0f, entries.lastIndex.toFloat())
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val slot = (size.width / entries.size.toFloat()).coerceAtLeast(1f)
                        dragFraction = ((change.position.x / slot) - 0.5f).coerceIn(0f, entries.lastIndex.toFloat())
                    },
                    onDragEnd = {
                        val targetIdx = dragFraction.roundToInt().coerceIn(0, entries.lastIndex)
                        isDragging = false
                        val picked = entries[targetIdx].tab
                        if (picked != selectedTab) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onSelectTab(picked)
                    },
                    onDragCancel = {
                        isDragging = false
                    }
                )
            }
    ) {
        val horizontalPad = 3.dp
        val spacing = 1.dp
        val slotWidth = ((maxWidth - horizontalPad * 2 - spacing * (entries.size - 1)) / entries.size).coerceAtLeast(0.dp)

        // Floating pill backdrop drawn behind tabs
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = indicatorAlpha() }
                .drawBehind {
                    val padPx = horizontalPad.toPx()
                    val gapPx = spacing.toPx()
                    val slotPx = slotWidth.toPx()
                    val travel = abs(displayPosition - restingIndex).coerceAtMost(1f)
                    val stretch = travel * 0.72f + dragLift * 0.14f
                    val centerX = padPx + displayPosition * (slotPx + gapPx) + slotPx / 2f
                    val inset = 5.dp.toPx()
                    val pillHeight = (size.height - inset * 2f).coerceAtLeast(32.dp.toPx())
                    val width = (slotPx - 4.dp.toPx()).coerceAtLeast(44.dp.toPx()) + slotPx * 0.24f * stretch
                    val topLeft = Offset(centerX - width / 2f, inset)
                    val pillSize = Size(width, pillHeight)
                    val radius = (pillHeight / 2f).coerceAtLeast(16.dp.toPx())
                    drawLiquidFloatingPill(
                        topLeft = topLeft,
                        pillSize = pillSize,
                        radius = radius,
                        colors = colors
                    )
                }
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = horizontalPad),
            horizontalArrangement = Arrangement.spacedBy(spacing),
            verticalAlignment = Alignment.CenterVertically
        ) {
            entries.forEach { entry ->
                val isSelected = entry.tab == selectedTab && !isDragging ||
                    (isDragging && dragFraction.roundToInt().coerceIn(0, entries.lastIndex) == entries.indexOf(entry))
                LiquidCapsuleTabButton(
                    entry = entry,
                    isSelected = isSelected,
                    compaction = compaction,
                    colors = colors,
                    onClick = {
                        if (entry.tab != selectedTab) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onSelectTab(entry.tab)
                    }
                )
            }
        }
    }
}

private fun DrawScope.drawLiquidFloatingPill(
    topLeft: Offset,
    pillSize: Size,
    radius: Float,
    colors: LiquidCapsuleColors
) {
    val corner = CornerRadius(radius)
    // Soft contact shadow below floating pill
    drawRoundRect(
        color = Color.Black.copy(alpha = if (colors.isDark) 0.24f else 0.09f),
        topLeft = topLeft + Offset(0f, 2.dp.toPx()),
        size = pillSize,
        cornerRadius = corner
    )
    // Main raised pill body
    drawRoundRect(
        color = colors.indicatorFill,
        topLeft = topLeft,
        size = pillSize,
        cornerRadius = corner
    )
    // Specular crown highlight
    drawRoundRect(
        brush = Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = if (colors.isDark) 0.14f else 0.34f),
                Color.Transparent
            ),
            startY = topLeft.y,
            endY = topLeft.y + pillSize.height * 0.62f
        ),
        topLeft = topLeft,
        size = pillSize,
        cornerRadius = corner
    )
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.LiquidCapsuleTabButton(
    entry: LiquidNavTabEntry,
    isSelected: Boolean,
    compaction: Float,
    colors: LiquidCapsuleColors,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val tint by animateColorAsState(
        targetValue = if (isSelected) colors.activeContent else colors.inactiveContent,
        animationSpec = tween(220),
        label = "liquid_tab_tint"
    )
    val scale by animateFloatAsState(
        targetValue = when {
            pressed -> 0.91f
            isSelected -> 1.07f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessMediumLow),
        label = "liquid_tab_scale"
    )
    val iconSize = if (compaction > 0.5f) 24.dp else 22.dp
    val showLabel = compaction < 0.65f

    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .semantics(mergeDescendants = true) {
                role = Role.Tab
                selected = isSelected
                contentDescription = entry.label
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
        ) {
            Icon(
                imageVector = if (isSelected) entry.selectedIcon else entry.unselectedIcon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(iconSize)
            )
            AnimatedVisibility(
                visible = showLabel,
                enter = fadeIn(tween(150)) + expandVertically(tween(160)),
                exit = fadeOut(tween(110)) + shrinkVertically(tween(140))
            ) {
                Text(
                    text = entry.label,
                    color = tint,
                    fontSize = 10.5.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    letterSpacing = 0.1.sp,
                    style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)),
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun LiquidSearchOrb(
    size: Dp,
    isSelected: Boolean,
    colors: LiquidCapsuleColors,
    glass: GlassBackdropState?,
    onClick: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val tint by animateColorAsState(
        targetValue = if (isSelected) colors.activeContent else colors.inactiveContent,
        animationSpec = tween(220),
        label = "search_orb_tint"
    )
    val scale by animateFloatAsState(
        targetValue = when {
            pressed -> 0.90f
            isSelected -> 1.10f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.40f, stiffness = Spring.StiffnessMediumLow),
        label = "search_orb_scale"
    )
    val tilt by animateFloatAsState(
        targetValue = if (isSelected) -10f else 0f,
        animationSpec = spring(dampingRatio = 0.46f, stiffness = Spring.StiffnessMediumLow),
        label = "search_orb_tilt"
    )
    val bloom by animateFloatAsState(
        targetValue = if (isSelected) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.56f, stiffness = Spring.StiffnessMediumLow),
        label = "search_orb_bloom"
    )

    Box(
        modifier = Modifier
            .size(size)
            .semantics(mergeDescendants = true) {
                role = Role.Tab
                selected = isSelected
                contentDescription = "Search"
            }
            .liquidCapsuleGlass(
                colors = colors,
                glass = glass,
                shape = CircleShape,
                elevation = 14.dp
            )
            .drawBehind {
                val presence = bloom.coerceIn(0f, 1f)
                if (presence > 0.01f) {
                    val radius = (this.size.minDimension / 2f - 5.dp.toPx()).coerceAtLeast(12.dp.toPx())
                    val animatedRadius = radius * (0.60f + 0.40f * presence)
                    drawCircle(
                        color = colors.indicatorFill,
                        radius = animatedRadius,
                        alpha = presence
                    )
                    drawCircle(
                        brush = Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = if (colors.isDark) 0.14f else 0.34f),
                                Color.Transparent
                            ),
                            startY = center.y - animatedRadius,
                            endY = center.y + animatedRadius * 0.25f
                        ),
                        radius = animatedRadius,
                        alpha = presence
                    )
                }
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    if (!isSelected) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onClick()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (isSelected) Icons.Rounded.Search else Icons.Outlined.Search,
            contentDescription = null,
            tint = tint,
            modifier = Modifier
                .size(23.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    rotationZ = tilt
                }
        )
    }
}

@Composable
fun LiquidCapsuleMiniPlayer(
    track: AppleMusicTrackUi,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit = {},
    morphFraction: () -> Float = { 0f },
    modifier: Modifier = Modifier
) {
    val tokens = ThemeProvider.tokens
    val glass = LocalGlassBackdrop.current
    val colors = rememberLiquidCapsuleColors(tokens)
    val haptics = LocalHapticFeedback.current
    val studio = LocalPlayerStudio.current
    val morph = morphFraction().coerceIn(0f, 1f)
    val isCollapsed = morph > 0.5f
    val capsuleShape = RoundedCornerShape(28.dp)
    var dragOffsetX by remember(track.title) { mutableFloatStateOf(0f) }
    val horizontalPad = androidx.compose.ui.unit.lerp(LiquidCapsuleHorizontalPadding, 0.dp, morph)
    val playerHeight = androidx.compose.ui.unit.lerp(60.dp, 54.dp, morph)
    val artSize = androidx.compose.ui.unit.lerp(42.dp, 36.dp, morph)
    val secondaryAlpha = (1f - morph * 1.75f).coerceIn(0f, 1f)
    val showArtwork = !studio.flag("hideThumb")
    val showCompactArtist = studio.flag("mini.compact.artist", false)
    val showArtist = track.artist.isNotBlank() && (secondaryAlpha > 0.03f || (isCollapsed && showCompactArtist))
    val artistAlpha = if (isCollapsed && showCompactArtist) 1f else secondaryAlpha
    val showPrevExpanded = studio.flag("mini.prev", false)
    val showPrevCompact = studio.flag("mini.compact.prev", false)
    val showNextExpanded = studio.flag("mini.next", true)
    val showNextCompact = studio.flag("mini.compact.next", false)
    val showPrev = (showPrevExpanded && secondaryAlpha > 0.05f) || (isCollapsed && showPrevCompact)
    val showNext = (showNextExpanded && secondaryAlpha > 0.05f) || (isCollapsed && showNextCompact)
    val prevAlpha = if (isCollapsed && showPrevCompact) 1f else secondaryAlpha
    val nextAlpha = if (isCollapsed && showNextCompact) 1f else secondaryAlpha
    val showPlayPause = if (isCollapsed) studio.flag("mini.compact.playPause", true) else studio.flag("mini.playPause", true)
    val showProgress = studio.flag("mini.progress", false)

    val miniGlassStyle = rememberExhaleDockGlassStyle(
        transparentMode = studio.get("g.style") == 2,
        refractEnabled = studio.get("g.style") == 0 && studio.flag("g.refraction", true),
        enabled = studio.flag("g.mini", true)
    )
    androidx.compose.runtime.CompositionLocalProvider(LocalAuraGlassStyle provides miniGlassStyle) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPad)
            .height(playerHeight)
            .exhaleDockGlass(
                shape = capsuleShape,
                backdrop = glass,
                isDark = colors.isDark,
                shadowElevation = 16.dp,
                transparentMode = studio.get("g.style") == 2,
                enabled = studio.flag("g.mini", true)
            )
            .pointerInput(track.title) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        dragOffsetX = (dragOffsetX + dragAmount).coerceIn(-120f, 120f)
                    },
                    onDragEnd = {
                        when {
                            dragOffsetX <= -56f -> {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onNext()
                            }
                            dragOffsetX >= 56f -> {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onPrevious()
                            }
                        }
                        dragOffsetX = 0f
                    },
                    onDragCancel = { dragOffsetX = 0f }
                )
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onExpand
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = androidx.compose.ui.unit.lerp(10.dp, 8.dp, morph), end = 8.dp)
                .graphicsLayer { translationX = dragOffsetX * 0.25f },
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showArtwork) {
            if (tokens.preset == ThemePreset.AURA_DEFAULT) {
                com.aman.auramusic.ui.applemusic.atelier.AtelierMiniVinylSleeve(
                    artworkUrl = track.artworkUrl,
                    isPlaying = track.isPlaying,
                    size = artSize
                )
                Spacer(modifier = Modifier.width(4.dp))
            } else {
                EmptyArtworkPlaceholder(
                    modifier = Modifier.size(artSize),
                    artworkUrl = track.artworkUrl,
                    cornerRadius = studio.get("thumbRadius", 11).dp,
                    iconSize = 18.dp
                )
                Spacer(modifier = Modifier.width(androidx.compose.ui.unit.lerp(10.dp, 8.dp, morph)))
            }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    color = if (colors.isDark) Color(0xFFF5F5FA) else Color(0xFF141418),
                    fontSize = androidx.compose.ui.unit.lerp(14.sp, 13.sp, morph),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
                )
                if (showArtist) {
                    Text(
                        text = track.artist,
                        color = if (colors.isDark) Color(0xFFC4C4D0) else Color(0xFF565660),
                        fontSize = if (isCollapsed) 11.sp else 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)),
                        modifier = Modifier
                            .padding(top = 1.dp)
                            .graphicsLayer { alpha = artistAlpha }
                    )
                }
            }

            if (showPrev) {
                Box(
                    modifier = Modifier
                        .size(width = (32.dp * prevAlpha), height = 34.dp)
                        .graphicsLayer { alpha = prevAlpha }
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onPrevious
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FastRewind,
                        contentDescription = "Previous",
                        tint = if (colors.isDark) Color.White else Color(0xFF141418),
                        modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(modifier = Modifier.width((2.dp * prevAlpha)))
            }

            if (showPlayPause) {
                Box(
                    modifier = Modifier
                        .size(androidx.compose.ui.unit.lerp(38.dp, 34.dp, morph))
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onTogglePlayPause
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(
                            if (track.isPlaying) R.drawable.exhale_player_ic_player_pause
                            else R.drawable.exhale_player_ic_player_play
                        ),
                        contentDescription = if (track.isPlaying) "Pause" else "Play",
                        tint = if (colors.isDark) Color.White else Color(0xFF141418),
                        modifier = Modifier.size(androidx.compose.ui.unit.lerp(24.dp, 21.dp, morph))
                    )
                }
            }

            if (showNext) {
                Spacer(modifier = Modifier.width((4.dp * nextAlpha)))
                Box(
                    modifier = Modifier
                        .size(width = (34.dp * nextAlpha), height = 34.dp)
                        .graphicsLayer { alpha = nextAlpha }
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onNext
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FastForward,
                        contentDescription = "Next",
                        tint = if (colors.isDark) Color.White else Color(0xFF141418),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        if (showProgress) {
            // Sleek inset progress hairline along the bottom rim
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = androidx.compose.ui.unit.lerp(24.dp, 18.dp, morph), vertical = 2.dp)
                    .height(2.dp)
                    .clip(CircleShape)
                    .background(tokens.progressTrack.copy(alpha = 0.25f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(track.progress.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .background(colors.activeContent)
                )
            }
        }
    }
    }
}
