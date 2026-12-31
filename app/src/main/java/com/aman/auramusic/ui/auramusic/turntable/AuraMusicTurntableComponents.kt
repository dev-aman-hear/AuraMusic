package com.aman.auramusic.ui.auramusic.turntable

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aman.auramusic.ui.applemusic.EmptyArtworkPlaceholder
import com.aman.auramusic.ui.theme.engine.ThemeProvider
import kotlin.math.abs

object AuraMusicTokens {
    val Room = Color(0xFF070708)
    val Cabinet = Color(0xFF0E0E10)
    val Panel = Color(0xFF151518)
    val PanelRaised = Color(0xFF1F1F23)
    val SettingsPanelFill = Color(0xFF111114)
    val Hairline = Color(0x1AFFFFFF)
    val HairlineStrong = Color(0x33FFFFFF)
    val SleeveCorner: Dp = 3.dp
    val CardCorner: Dp = 4.dp
    val PanelCorner: Dp = 16.dp
    val KeyFill = Brush.radialGradient(listOf(Color(0xFF34343A), Color(0xFF111114)))
}

fun Modifier.auraMusicPanelSegment(
    top: Boolean = true,
    bottom: Boolean = true,
    fillColor: Color = AuraMusicTokens.SettingsPanelFill,
    strokeColor: Color = AuraMusicTokens.Hairline
): Modifier = drawWithCache {
    val radius = AuraMusicTokens.PanelCorner.toPx().coerceAtMost(size.height / 2f)
    val stroke = 1.dp.toPx()
    val half = stroke / 2f
    val w = size.width
    val h = size.height
    val topCorner = if (top) CornerRadius(radius) else CornerRadius.Zero
    val bottomCorner = if (bottom) CornerRadius(radius) else CornerRadius.Zero
    val fill = Path().apply {
        addRoundRect(RoundRect(Rect(0f, 0f, w, h), topCorner, topCorner, bottomCorner, bottomCorner))
    }
    val edge = Path().apply {
        if (top) {
            moveTo(half, h)
            lineTo(half, radius)
            arcTo(Rect(half, half, half + radius * 2f, half + radius * 2f), 180f, 90f, false)
            lineTo(w - half - radius, half)
            arcTo(Rect(w - half - radius * 2f, half, w - half, half + radius * 2f), 270f, 90f, false)
            lineTo(w - half, h)
        }
        if (bottom) {
            moveTo(half, 0f)
            lineTo(half, h - radius)
            arcTo(Rect(half, h - half - radius * 2f, half + radius * 2f, h - half), 180f, -90f, false)
            lineTo(w - half - radius, h - half)
            arcTo(Rect(w - half - radius * 2f, h - half - radius * 2f, w - half, h - half), 90f, -90f, false)
            lineTo(w - half, 0f)
        }
        if (!top && !bottom) {
            moveTo(half, 0f)
            lineTo(half, h)
            moveTo(w - half, 0f)
            lineTo(w - half, h)
        }
    }
    onDrawBehind {
        drawPath(fill, color = fillColor)
        drawPath(edge, color = strokeColor, style = Stroke(width = stroke))
    }
}

@Composable
fun AuraMusicSettingsKey(
    icon: ImageVector,
    tint: Color = ThemeProvider.tokens.accentSecondary,
    size: Dp = 38.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(AuraMusicTokens.KeyFill)
            .border(1.dp, AuraMusicTokens.HairlineStrong, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(size * 0.48f)
        )
    }
}

@Composable
fun AuraMusicTurntableLabel(
    text: String,
    modifier: Modifier = Modifier
) {
    val tokens = ThemeProvider.tokens
    Text(
        text = text.uppercase(),
        color = tokens.tertiaryText,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.8.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

@Composable
fun AuraMusicHardwareSwitch(
    checked: Boolean,
    modifier: Modifier = Modifier
) {
    val tokens = ThemeProvider.tokens
    val thumbBias by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "aura_music_switch_bias"
    )
    val trackColor by animateColorAsState(
        targetValue = if (checked) tokens.accent else AuraMusicTokens.PanelRaised,
        animationSpec = tween(180),
        label = "aura_music_switch_track"
    )
    Box(
        modifier = modifier
            .size(width = 46.dp, height = 26.dp)
            .clip(CircleShape)
            .background(trackColor)
            .border(1.dp, if (checked) tokens.accentSecondary.copy(alpha = 0.5f) else AuraMusicTokens.HairlineStrong, CircleShape)
            .padding(3.dp)
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .graphicsLayer {
                    translationX = thumbBias * 20.dp.toPx()
                }
                .size(20.dp)
                .clip(CircleShape)
                .background(if (checked) tokens.onAccent else tokens.secondaryText)
        )
    }
}

@Composable
fun AuraMusicChip(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = ThemeProvider.tokens
    Box(
        modifier = modifier
            .height(32.dp)
            .clip(RoundedCornerShape(AuraMusicTokens.CardCorner))
            .background(if (active) tokens.accent else AuraMusicTokens.Panel)
            .border(
                width = 1.dp,
                color = if (active) tokens.accentSecondary.copy(alpha = 0.55f) else AuraMusicTokens.HairlineStrong,
                shape = RoundedCornerShape(AuraMusicTokens.CardCorner)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label.uppercase(),
            color = if (active) tokens.onAccent else tokens.secondaryText,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.2.sp,
            maxLines = 1
        )
    }
}

@Composable
fun AuraMusicMiniVinylSleeve(
    artworkUrl: String?,
    isPlaying: Boolean,
    size: Dp = 40.dp,
    modifier: Modifier = Modifier
) {
    val tokens = ThemeProvider.tokens
    val rotation = remember { mutableFloatStateOf(0f) }
    val peek by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0.32f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 170f),
        label = "aura_music_mini_vinyl_peek"
    )
    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last != 0L) {
                    val dt = (now - last) / 1_000_000_000f
                    rotation.floatValue = (rotation.floatValue + dt * 165f) % 360f
                }
                last = now
            }
        }
    }
    Box(
        modifier = modifier.size(width = size + 14.dp, height = size),
        contentAlignment = Alignment.CenterStart
    ) {
        Canvas(
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    translationX = size.toPx() * (0.12f + peek * 0.24f)
                    rotationZ = rotation.floatValue
                }
        ) {
            val radius = this.size.minDimension * 0.46f
            drawCircle(Color(0xFF0C0B0D), radius)
            drawCircle(Color.White.copy(alpha = 0.08f), radius * 0.80f, style = Stroke(0.6.dp.toPx()))
            drawCircle(Color.White.copy(alpha = 0.06f), radius * 0.64f, style = Stroke(0.6.dp.toPx()))
            drawCircle(tokens.accent, radius * 0.34f)
            drawCircle(tokens.onAccent, radius * 0.08f)
            drawCircle(
                Color.White.copy(alpha = 0.55f),
                radius * 0.05f,
                center = center + Offset(radius * 0.21f, 0f)
            )
        }
        EmptyArtworkPlaceholder(
            modifier = Modifier
                .size(size)
                .border(0.7.dp, AuraMusicTokens.HairlineStrong, RoundedCornerShape(AuraMusicTokens.SleeveCorner)),
            artworkUrl = artworkUrl,
            cornerRadius = AuraMusicTokens.SleeveCorner,
            iconSize = 18.dp
        )
    }
}

data class AuraMusicShelfEntry(
    val id: String,
    val title: String,
    val subtitle: String,
    val artworkUrl: String?,
    val fallbackColors: List<Color> = emptyList()
)

@Composable
fun AuraMusicRecordShelf(
    items: List<AuraMusicShelfEntry>,
    onItemClick: (AuraMusicShelfEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    val tokens = ThemeProvider.tokens
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val centeredIndex = if (items.size == 1) {
            Box(
                modifier = Modifier.fillMaxWidth().height(216.dp),
                contentAlignment = Alignment.Center
            ) {
                RecordSleeve(items.single(), true, onItemClick)
            }
            0
        } else {
            val listState = rememberLazyListState()
            val fling = rememberSnapFlingBehavior(lazyListState = listState)
            val focusedIndex by remember(listState) {
                derivedStateOf {
                    val info = listState.layoutInfo
                    val center = info.viewportStartOffset + (info.viewportEndOffset - info.viewportStartOffset) / 2
                    info.visibleItemsInfo.minByOrNull { abs((it.offset + it.size / 2) - center) }?.index ?: 0
                }
            }
            LazyRow(
                state = listState,
                flingBehavior = fling,
                contentPadding = PaddingValues(horizontal = 88.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(216.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                itemsIndexed(items, key = { idx, item -> "${item.id}_$idx" }) { index, item ->
                    val isCenter = index == focusedIndex
                    val rotY by animateFloatAsState(
                        targetValue = when {
                            index < focusedIndex -> 18f
                            index > focusedIndex -> -18f
                            else -> 0f
                        },
                        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
                        label = "shelf_tilt"
                    )
                    val scale by animateFloatAsState(
                        targetValue = if (isCenter) 1.0f else 0.84f,
                        animationSpec = spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMediumLow),
                        label = "shelf_scale"
                    )
                    val alpha by animateFloatAsState(
                        targetValue = if (isCenter) 1f else 0.62f,
                        animationSpec = tween(220),
                        label = "shelf_alpha"
                    )
                    RecordSleeve(
                        item, isCenter, onItemClick,
                        Modifier.graphicsLayer {
                            rotationY = rotY
                            scaleX = scale
                            scaleY = scale
                            this.alpha = alpha
                            cameraDistance = 14f * density
                        }
                    )
                }
            }
            focusedIndex
        }

        val active = items.getOrNull(centeredIndex)
        if (active != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = active.title.replace("\n", " "),
                color = tokens.primaryText,
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 32.dp)
            )
            Text(
                text = active.subtitle.uppercase(),
                color = tokens.secondaryText,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 1.6.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 32.dp, vertical = 2.dp)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        // Tactile Shelf Dial ruler
        AuraMusicShelfDial(
            count = items.size,
            activeIndex = centeredIndex,
            accent = tokens.accent,
            inactive = AuraMusicTokens.HairlineStrong
        )
    }
}

@Composable
private fun RecordSleeve(
    item: AuraMusicShelfEntry,
    isCenter: Boolean,
    onItemClick: (AuraMusicShelfEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = ThemeProvider.tokens
    val shape = RoundedCornerShape(AuraMusicTokens.SleeveCorner)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(196.dp).then(modifier).clickable { onItemClick(item) }
    ) {
        Box(
            modifier = Modifier
                .size(182.dp)
                .clip(shape)
                .background(
                    if (item.fallbackColors.size >= 2) {
                        Brush.linearGradient(item.fallbackColors)
                    } else {
                        Brush.linearGradient(listOf(AuraMusicTokens.PanelRaised, AuraMusicTokens.Cabinet))
                    }
                )
                .border(
                    width = if (isCenter) 1.dp else 0.6.dp,
                    color = if (isCenter) tokens.accentSecondary.copy(alpha = 0.45f) else AuraMusicTokens.Hairline,
                    shape = shape
                )
        ) {
            if (!item.artworkUrl.isNullOrBlank()) {
                EmptyArtworkPlaceholder(
                    modifier = Modifier.fillMaxSize(),
                    artworkUrl = item.artworkUrl,
                    cornerRadius = AuraMusicTokens.SleeveCorner,
                    iconSize = 48.dp
                )
            }
        }
        // Subtle reflective plinth hint
        Box(
            modifier = Modifier
                .width(172.dp)
                .height(10.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            tokens.accent.copy(alpha = if (isCenter) 0.14f else 0.04f),
                            Color.Transparent
                        )
                    )
                )
        )
    }
}

@Composable
private fun AuraMusicShelfDial(
    count: Int,
    activeIndex: Int,
    accent: Color,
    inactive: Color,
    modifier: Modifier = Modifier
) {
    if (count <= 1) return
    val visibleCount = count.coerceAtMost(14)
    val activeSlot = activeIndex.coerceIn(0, visibleCount - 1)
    Row(
        modifier = modifier.height(12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(visibleCount) { idx ->
            val isActive = idx == activeSlot
            Box(
                modifier = Modifier
                    .width(if (isActive) 18.dp else 4.dp)
                    .height(if (isActive) 3.dp else 6.dp)
                    .clip(CircleShape)
                    .background(if (isActive) accent else inactive)
            )
        }
    }
}

@Composable
fun AuraMusicLibraryRackBar(
    slots: List<Pair<String, Int>>,
    onSlotClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = ThemeProvider.tokens
    Row(
        modifier = modifier
            .fillMaxWidth()
            .auraMusicPanelSegment(
                top = true,
                bottom = true,
                fillColor = if (tokens.isDark) AuraMusicTokens.SettingsPanelFill else tokens.cardBackground,
                strokeColor = if (tokens.isDark) AuraMusicTokens.Hairline else tokens.cardBorder
            )
            .padding(horizontal = 12.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        slots.forEachIndexed { idx, (label, count) ->
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(AuraMusicTokens.CardCorner))
                    .clickable { onSlotClick(label) }
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = count.toString().padStart(2, '0'),
                    color = tokens.primaryText,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = label.uppercase(),
                    color = tokens.tertiaryText,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.2.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (idx < slots.lastIndex) {
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(30.dp)
                        .background(if (tokens.isDark) AuraMusicTokens.Hairline else tokens.divider)
                )
            }
        }
    }
}
