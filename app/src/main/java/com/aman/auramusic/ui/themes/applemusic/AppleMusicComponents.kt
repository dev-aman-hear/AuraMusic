package com.aman.auramusic.ui.themes.applemusic

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.snapping.SnapPosition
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import coil.compose.AsyncImage
import com.aman.auramusic.R
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.aman.auramusic.online.model.OnlineSong
import kotlin.math.absoluteValue

@Immutable
data class AppleMusicCardModel(
    val key: String,
    val title: String,
    val subtitle: String,
    val artworkUrl: String,
    val circular: Boolean = false,
    val fallbackColors: List<Color> = emptyList(),
    val onClick: () -> Unit
)

@Immutable
data class AppleMusicHeroModel(
    val key: String,
    val heading: String,
    val title: String,
    val subtitle: String,
    val description: String,
    val imageUrl: String,
    val coverUrl: String,
    val backgroundColor: Color? = null,
    val onClick: () -> Unit
)

@Immutable
data class AppleMusicChartCardModel(
    val key: String,
    val badge: String,
    val name: String,
    val title: String,
    val subtitle: String,
    val onClick: () -> Unit
)

@Composable
fun appleMusicViewportWidth(): Dp = LocalConfiguration.current.screenWidthDp.dp

@Composable
fun AppleMusicArtworkFrame(
    artworkUrl: String?,
    contentDescription: String?,
    shape: Shape,
    modifier: Modifier = Modifier,
    fallbackColors: List<Color> = emptyList()
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                if (fallbackColors.size >= 2) Brush.linearGradient(fallbackColors)
                else Brush.linearGradient(listOf(AppleMusicDesign.placeholder, AppleMusicDesign.groupedBackground))
            )
            .border(0.5.dp, AppleMusicDesign.artworkStroke, shape),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.foundation.Image(
            painter = painterResource(R.drawable.aura_logo),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = 0.86f,
            modifier = Modifier.fillMaxSize(0.56f).clip(CircleShape)
        )
        if (!artworkUrl.isNullOrBlank()) {
            AsyncImage(
                model = artworkUrl,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

internal val LocalAuraProfilePhoto = androidx.compose.runtime.compositionLocalOf { "" }

@Composable
internal fun AuraProfileAvatarCircle(
    photoUrl: String?,
    contentDescription: String,
    modifier: Modifier = Modifier,
    size: Dp = 34.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(AppleMusicDesign.raised)
            .border(0.5.dp, AppleMusicDesign.chromeStroke, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (!photoUrl.isNullOrBlank()) {
            AsyncImage(
                model = photoUrl,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(CircleShape)
            )
        } else {
            androidx.compose.foundation.Image(
                painter = painterResource(R.drawable.aura_logo),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(CircleShape)
            )
        }
    }
}

@Composable
fun AppleMusicLargeTitle(
    title: String,
    moreLabel: String,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
    trailingAction: (@Composable () -> Unit)? = null,
    leadingAction: (@Composable () -> Unit)? = null,
    useProfileAvatar: Boolean = true,
    profilePhotoUrl: String? = LocalAuraProfilePhoto.current
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = AppleMusicDesign.gutter)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leadingAction != null) {
                leadingAction()
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = title,
                color = AppleMusicDesign.label,
                fontSize = 34.sp,
                lineHeight = 38.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() }
            )
            if (trailingAction != null) {
                trailingAction()
            }
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClickLabel = moreLabel, onClick = onMore),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(AppleMusicDesign.raised)
                        .border(0.5.dp, AppleMusicDesign.chromeStroke, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (useProfileAvatar) {
                        if (!profilePhotoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = profilePhotoUrl,
                                contentDescription = moreLabel,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize().clip(CircleShape)
                            )
                        } else {
                            androidx.compose.foundation.Image(
                                painter = painterResource(R.drawable.aura_logo),
                                contentDescription = moreLabel,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize().clip(CircleShape)
                            )
                        }
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = moreLabel,
                            tint = AppleMusicDesign.label,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
        HorizontalDivider(
            modifier = Modifier.padding(top = 8.dp),
            thickness = 0.5.dp,
            color = AppleMusicDesign.opaqueSeparator
        )
    }
}

@Composable
fun AppleMusicSectionHeader(
    title: String,
    onSeeAll: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .padding(horizontal = AppleMusicDesign.gutter)
            .heightIn(min = AppleMusicDesign.headerHeight)
            .then(
                if (onSeeAll != null) {
                    Modifier
                        .clip(RoundedCornerShape(AppleMusicDesign.cornerS))
                        .clickable(role = Role.Button, onClick = onSeeAll)
                } else {
                    Modifier
                }
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = AppleMusicDesign.label,
            fontSize = 22.sp,
            lineHeight = 26.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.3).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f, fill = false)
                .semantics { heading() }
        )
        if (onSeeAll != null) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = AppleMusicDesign.secondaryLabel,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppleMusicHeroCarousel(items: List<AppleMusicHeroModel>) {
    if (items.isEmpty()) return
    val width = AppleMusicDesign.heroWidth(appleMusicViewportWidth())
    val listState = rememberLazyListState()
    LazyRow(
        state = listState,
        flingBehavior = rememberSnapFlingBehavior(listState, SnapPosition.Start),
        contentPadding = PaddingValues(horizontal = AppleMusicDesign.gutter),
        horizontalArrangement = Arrangement.spacedBy(AppleMusicDesign.itemGap)
    ) {
        items(items, key = { it.key }) { hero ->
            AppleMusicHeroCard(hero, Modifier.width(width))
        }
    }
}

@Composable
fun AppleMusicHeroCard(hero: AppleMusicHeroModel, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(AppleMusicDesign.cornerL))
            .applePress(hero.onClick)
    ) {
        if (hero.heading.isNotBlank()) {
            Text(
                text = hero.heading.uppercase(),
                color = AppleMusicDesign.secondaryLabel,
                fontSize = 11.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.2.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = hero.title,
            color = AppleMusicDesign.label,
            fontSize = 20.sp,
            lineHeight = 24.sp,
            fontWeight = FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = hero.subtitle,
            color = AppleMusicDesign.secondaryLabel,
            fontSize = 20.sp,
            lineHeight = 24.sp,
            fontWeight = FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(AppleMusicDesign.heroAspect)
                .clip(AppleMusicDesign.artworkShape)
                .background(hero.backgroundColor ?: AppleMusicDesign.placeholder)
                .border(0.5.dp, AppleMusicDesign.artworkStroke, AppleMusicDesign.artworkShape)
        ) {
            if (hero.imageUrl.isNotBlank()) {
                AsyncImage(
                    model = hero.imageUrl,
                    contentDescription = hero.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.55f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.62f)
                        )
                    )
            )
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = hero.description,
                    color = Color.White,
                    fontSize = 13.sp,
                    lineHeight = 17.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (hero.coverUrl.isNotBlank()) {
                    Spacer(Modifier.width(12.dp))
                    AsyncImage(
                        model = hero.coverUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(58.dp)
                            .clip(RoundedCornerShape(AppleMusicDesign.cornerS))
                            .border(0.5.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(AppleMusicDesign.cornerS))
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppleMusicSongColumns(
    tracks: List<OnlineSong>,
    rows: Int = 4,
    currentId: String? = null,
    onPlay: (OnlineSong) -> Unit,
    onMore: (OnlineSong) -> Unit
) {
    if (tracks.isEmpty()) return
    val columns = remember(tracks, rows) { tracks.chunked(rows.coerceIn(1, 4)) }
    val width = AppleMusicDesign.songColumnWidth(appleMusicViewportWidth())
    val listState = rememberLazyListState()
    LazyRow(
        state = listState,
        flingBehavior = rememberSnapFlingBehavior(listState, SnapPosition.Start),
        contentPadding = PaddingValues(horizontal = AppleMusicDesign.gutter),
        horizontalArrangement = Arrangement.spacedBy(AppleMusicDesign.itemGap)
    ) {
        items(columns, key = { column -> column.first().id + ":" + column.size }) { column ->
            Column(Modifier.width(width)) {
                column.forEachIndexed { index, track ->
                    AppleMusicSongRow(
                        track = track,
                        current = track.id == currentId,
                        divider = index < column.lastIndex,
                        onPlay = { onPlay(track) },
                        onMore = { onMore(track) }
                    )
                }
            }
        }
    }
}

@Composable
fun AppleMusicSongRow(
    track: OnlineSong,
    current: Boolean,
    divider: Boolean,
    onPlay: () -> Unit,
    onMore: () -> Unit,
    leading: (@Composable () -> Unit)? = null
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(AppleMusicDesign.songRow)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .applePress(onPlay),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leading != null) {
                leading()
            } else {
                AppleMusicArtworkFrame(
                    artworkUrl = track.artworkUrl,
                    contentDescription = track.title,
                    shape = AppleMusicDesign.thumbShape,
                    modifier = Modifier.size(AppleMusicDesign.songArtwork)
                )
            }
            Spacer(Modifier.width(AppleMusicDesign.itemGap))
            Column(Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    color = if (current) AppleMusicDesign.accent else AppleMusicDesign.label,
                    fontSize = 16.sp,
                    lineHeight = 20.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = track.artist,
                    color = AppleMusicDesign.secondaryLabel,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .size(width = 38.dp, height = 48.dp)
                    .clickable(role = Role.Button, onClick = onMore),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "More",
                    tint = AppleMusicDesign.label,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        if (divider) {
            HorizontalDivider(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(start = AppleMusicDesign.songArtwork + AppleMusicDesign.itemGap),
                thickness = 0.5.dp,
                color = AppleMusicDesign.separator
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppleMusicCardCarousel(cards: List<AppleMusicCardModel>, rows: Int = 1) {
    if (cards.isEmpty()) return
    val width = AppleMusicDesign.cardWidth(appleMusicViewportWidth())
    val columns = remember(cards, rows) { cards.chunked(rows.coerceIn(1, 2)) }
    val listState = rememberLazyListState()
    LazyRow(
        state = listState,
        flingBehavior = rememberSnapFlingBehavior(listState, SnapPosition.Start),
        contentPadding = PaddingValues(horizontal = AppleMusicDesign.gutter),
        horizontalArrangement = Arrangement.spacedBy(AppleMusicDesign.itemGap)
    ) {
        items(columns, key = { column -> column.first().key }) { column ->
            Column(
                modifier = Modifier.width(width),
                verticalArrangement = Arrangement.spacedBy(AppleMusicDesign.itemGap)
            ) {
                column.forEach { card -> AppleMusicSquareCard(card) }
            }
        }
    }
}

@Composable
fun AppleMusicSquareCard(card: AppleMusicCardModel, modifier: Modifier = Modifier) {
    val shape = if (card.circular) CircleShape else AppleMusicDesign.artworkShape
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(AppleMusicDesign.cornerS))
            .applePress(card.onClick)
    ) {
        AppleMusicArtworkFrame(
            artworkUrl = card.artworkUrl,
            contentDescription = card.title,
            shape = shape,
            fallbackColors = card.fallbackColors,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
        )
        Spacer(Modifier.height(5.dp))
        Text(
            text = card.title,
            color = AppleMusicDesign.label,
            fontSize = 13.sp,
            lineHeight = 16.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (card.subtitle.isNotBlank()) {
            Text(
                text = card.subtitle,
                color = AppleMusicDesign.secondaryLabel,
                fontSize = 13.sp,
                lineHeight = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppleMusicChartCarousel(cards: List<AppleMusicChartCardModel>) {
    if (cards.isEmpty()) return
    val width = AppleMusicDesign.cardWidth(appleMusicViewportWidth())
    val listState = rememberLazyListState()
    LazyRow(
        state = listState,
        flingBehavior = rememberSnapFlingBehavior(listState, SnapPosition.Start),
        contentPadding = PaddingValues(horizontal = AppleMusicDesign.gutter),
        horizontalArrangement = Arrangement.spacedBy(AppleMusicDesign.itemGap)
    ) {
        items(cards, key = { it.key }) { card ->
            AppleMusicChartCard(card, Modifier.width(width))
        }
    }
}

@Composable
fun AppleMusicChartCard(card: AppleMusicChartCardModel, modifier: Modifier = Modifier) {
    val seed = remember(card.name) { card.name.hashCode().absoluteValue }
    val accent = AppleMusicDesign.accent
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(AppleMusicDesign.cornerS))
            .applePress(card.onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(AppleMusicDesign.artworkShape)
                .background(AppleMusicDesign.groupedBackground)
                .border(0.5.dp, AppleMusicDesign.artworkStroke, AppleMusicDesign.artworkShape)
                .padding(start = 9.dp, end = 9.dp, top = 6.dp, bottom = 9.dp)
        ) {
            Text(
                text = card.badge,
                color = AppleMusicDesign.label,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Text(
                text = card.name,
                color = AppleMusicDesign.label,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(6.dp))
            Canvas(Modifier.fillMaxWidth().weight(1f)) {
                val columns = 6
                val rows = 4
                val cell = Size(size.width / columns, size.height / rows)
                for (row in 0 until rows) {
                    for (column in 0 until columns) {
                        val noise = ((seed shr (row * columns + column) % 24) and 0x7) / 7f
                        val fade = column.toFloat() / (columns - 1) * 0.7f
                        val alpha = (1f - fade - noise * 0.18f + row * 0.03f).coerceIn(0.12f, 1f)
                        drawRect(
                            color = accent.copy(alpha = alpha),
                            topLeft = Offset(column * cell.width, row * cell.height),
                            size = cell
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(
            text = card.title,
            color = AppleMusicDesign.label,
            fontSize = 13.sp,
            lineHeight = 16.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = card.subtitle,
            color = AppleMusicDesign.secondaryLabel,
            fontSize = 13.sp,
            lineHeight = 16.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun AppleMusicCategoryTile(
    label: String,
    artworkUrl: String?,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ground = tint.copy(alpha = 1f)
    val shape = RoundedCornerShape(15.dp)
    val grayscale = remember {
        ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
    }
    Box(
        modifier = modifier
            .aspectRatio(181f / 105f)
            .clip(shape)
            .background(ground)
            .border(0.25.dp, Color.Black.copy(alpha = 0.1f), shape)
            .applePress(onClick)
    ) {
        if (!artworkUrl.isNullOrBlank()) {
            AsyncImage(
                model = artworkUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                colorFilter = grayscale,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .fillMaxWidth(0.8f)
                    .graphicsLayer {
                        compositingStrategy = CompositingStrategy.Offscreen
                        blendMode = BlendMode.Multiply
                    }
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            Brush.horizontalGradient(
                                0f to Color.White,
                                0.5f to Color.White.copy(alpha = 0f)
                            )
                        )
                    }
            )
            Canvas(Modifier.fillMaxSize()) {
                drawRect(ground.copy(alpha = 0.25f), blendMode = BlendMode.Screen)
            }
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.45f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.28f)
                    )
                )
        )
        Text(
            text = label,
            color = Color.White,
            fontSize = 15.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.23).sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
        )
    }
}

@Composable
fun AppleMusicLinkRow(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .applePress(onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = AppleMusicDesign.accent,
                modifier = Modifier.size(26.dp)
            )
            Text(
                text = label,
                color = AppleMusicDesign.accent,
                fontSize = 20.sp,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 14.dp)
            )
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = AppleMusicDesign.tertiaryLabel,
                modifier = Modifier.size(24.dp)
            )
        }
        HorizontalDivider(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(start = 40.dp),
            thickness = 0.5.dp,
            color = AppleMusicDesign.separator
        )
    }
}

private fun Modifier.applePress(action: () -> Unit): Modifier = composed {
    val interaction = remember { MutableInteractionSource() }
    val pressed = interaction.collectIsPressedAsState()
    val scale = animateFloatAsState(if (pressed.value) 0.965f else 1f,
        spring(dampingRatio = 0.8f, stiffness = 620f), label = "apple-press")
    graphicsLayer { scaleX = scale.value; scaleY = scale.value }
        .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = action)
}
