// Adapted from Exhale Android (GPL-3.0): ArtistScreen, GlassCircleButton,
// SeededHeroChrome, SpecularRim, ArtworkColors, and ExpandableText.
package com.aman.auramusic.ui.themes.applemusic

import android.os.Build
import android.util.LruCache
import android.view.WindowManager
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.core.graphics.drawable.toBitmap
import androidx.palette.graphics.Palette
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.produceState
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.aman.auramusic.online.model.OnlinePlaylist
import com.aman.auramusic.online.model.OnlineSong
import com.aman.auramusic.online.network.repository.ArtistBioData
import com.aman.auramusic.online.network.repository.YouTubeArtist
import com.aman.auramusic.ui.applemusic.EmptyArtworkPlaceholder
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Exhale's ArtworkColors rules for adaptive tinted artist surfaces and glass controls.
 */
internal object ExhaleArtistColors {
    const val CONTROL_FILL_ALPHA = 0.08f
    private const val DARKEN_PER_LUMINANCE = 165.9
    private const val DARKEN_THRESHOLD = 0.1

    fun red(c: Int) = (c shr 16) and 0xFF
    fun green(c: Int) = (c shr 8) and 0xFF
    fun blue(c: Int) = c and 0xFF
    fun rgb(r: Int, g: Int, b: Int) =
        (r.coerceIn(0, 255) shl 16) or (g.coerceIn(0, 255) shl 8) or b.coerceIn(0, 255)

    private fun linear(v: Int): Double {
        val s = v / 255.0
        return if (s <= 0.04045) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
    }

    fun luminance(c: Int) =
        0.2126 * linear(red(c)) + 0.7152 * linear(green(c)) + 0.0722 * linear(blue(c))

    fun pageBackground(artworkBg: Int): Int {
        val y = luminance(artworkBg)
        if (y <= DARKEN_THRESHOLD) return artworkBg and 0xFFFFFF
        val d = DARKEN_PER_LUMINANCE * y
        return rgb(
            (red(artworkBg) - d).roundToInt(),
            (green(artworkBg) - d).roundToInt(),
            (blue(artworkBg) - d).roundToInt()
        )
    }

    fun mix(from: Int, to: Int, t: Double) = rgb(
        (red(from) + (red(to) - red(from)) * t).roundToInt(),
        (green(from) + (green(to) - green(from)) * t).roundToInt(),
        (blue(from) + (blue(to) - blue(from)) * t).roundToInt()
    )

    fun color(rgb: Int) = Color(rgb or 0xFF000000.toInt())

    fun playFill(keyColor: Int?) = keyColor ?: 0xFFFFFF

    fun playGlyph(pageBg: Int) = mix(pageBg, 0x000000, 0.30)

    fun cardFillAlpha(pageBg: Int): Float =
        (0.090 + 0.25 * luminance(pageBg)).toFloat().coerceIn(0.08f, 0.14f)
}

/**
 * Multi-step diagonal bevel highlight from Exhale's `SpecularRim.kt`.
 */
internal fun Modifier.exhaleSpecularRim(
    shape: Shape,
    strength: Float = 0.55f,
    width: Dp = 0.85.dp
): Modifier = drawWithCache {
    val outline = shape.createOutline(size, layoutDirection, this)
    val edge = Path().apply { addOutline(outline) }
    val light = Brush.linearGradient(
        0f to Color.White,
        0.30f to Color.White.copy(alpha = 0.16f),
        0.70f to Color.White.copy(alpha = 0.10f),
        1f to Color.White.copy(alpha = 0.72f),
        start = Offset.Zero,
        end = Offset(size.width, size.height)
    )
    onDrawWithContent {
        drawContent()
        clipPath(edge) {
            listOf(1f to 0.55f, 1.8f to 0.18f).forEach { (reach, share) ->
                drawPath(edge, light, alpha = strength * share, style = Stroke(width.toPx() * reach * 2f))
            }
        }
    }
}

/**
 * Soft chrome surface fill + specular rim + subtle vertical sheen matching Exhale's
 * floating top-bar glass controls (`GlassCircleButton` / `pillGlassBackground`).
 */
internal fun Modifier.exhaleGlassSurface(
    shape: Shape,
    dark: Boolean = true,
    fillAlpha: Float = if (dark) 0.28f else 0.74f,
    rimStrength: Float = if (dark) 0.58f else 0.45f,
    shadowElevation: Dp = 10.dp
): Modifier {
    val baseFill = if (dark) Color(0xFF18181B).copy(alpha = fillAlpha) else Color.White.copy(alpha = fillAlpha)
    val sheen = Brush.verticalGradient(
        if (dark) {
            listOf(
                Color.White.copy(alpha = 0.22f),
                Color.White.copy(alpha = 0.05f),
                Color.White.copy(alpha = 0.12f)
            )
        } else {
            listOf(
                Color.White.copy(alpha = 0.55f),
                Color.White.copy(alpha = 0.15f),
                Color.Black.copy(alpha = 0.04f)
            )
        }
    )
    return shadow(
        elevation = shadowElevation,
        shape = shape,
        ambientColor = Color.Black.copy(alpha = if (dark) 0.28f else 0.12f),
        spotColor = Color.Black.copy(alpha = if (dark) 0.36f else 0.18f)
    )
        .clip(shape)
        .background(baseFill)
        .background(sheen)
        .exhaleSpecularRim(shape, strength = rimStrength)
}

/**
 * Elastic spring scale press modifier adapted from Exhale's `bounceClick`.
 */
@OptIn(ExperimentalFoundationApi::class)
internal fun Modifier.exhaleBounceClick(
    enabled: Boolean = true,
    pressedScale: Float = 0.92f,
    onLongClick: (() -> Unit)? = null,
    role: Role = Role.Button,
    onClick: () -> Unit
): Modifier = composed {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMediumLow),
        label = "exhale-bounce"
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }.combinedClickable(
        enabled = enabled,
        interactionSource = interaction,
        indication = null,
        role = role,
        onLongClick = onLongClick,
        onClick = onClick
    )
}

/**
 * Exhale floating circular glass button (`44.dp` capsule with rim, sheen, shadow, bounce).
 */
@Composable
internal fun ExhaleGlassCircleButton(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    size: Dp = 44.dp,
    dark: Boolean = true,
    content: @Composable () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .exhaleGlassSurface(shape = CircleShape, dark = dark)
            .exhaleBounceClick(onLongClick = onLongClick, onClick = onClick)
            .semantics { this.contentDescription = contentDescription }
    ) {
        content()
    }
}

/**
 * Exhale floating capsule pill holding action icons (e.g. More & Share on the Artist screen).
 */
@Composable
internal fun ExhaleGlassPillRow(
    modifier: Modifier = Modifier,
    dark: Boolean = true,
    height: Dp = 44.dp,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.spacedBy(2.dp),
    content: @Composable RowScope.() -> Unit
) {
    Row(
        modifier = modifier
            .height(height)
            .exhaleGlassSurface(shape = CircleShape, dark = dark)
            .padding(horizontal = 4.dp),
        horizontalArrangement = horizontalArrangement,
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

/**
 * Exhale Artist Hero Action Row: Info (50dp glass), Play/Pause (73dp solid adaptive),
 * Favorite Star (50dp glass) with 24dp spacing.
 */
@Composable
internal fun ExhaleArtistActionRow(
    isPlaying: Boolean,
    playable: Boolean,
    isSaved: Boolean,
    pageTint: Color,
    accentTint: Color,
    dark: Boolean,
    onInfo: () -> Unit,
    onPlay: () -> Unit,
    onToggleSave: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pageBgRgb = pageTint.toArgb() and 0xFFFFFF
    val playFillColor = if (dark) Color.White else accentTint
    val playGlyphColor = if (dark) ExhaleArtistColors.color(ExhaleArtistColors.playGlyph(pageBgRgb)) else Color.White
    val sideFill = if (dark) {
        Color.White.copy(alpha = 0.14f)
    } else {
        Color.Black.copy(alpha = 0.08f)
    }
    val sideSheen = Brush.verticalGradient(
        if (dark) {
            listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.04f), Color.White.copy(alpha = 0.10f))
        } else {
            listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.10f), Color.Transparent)
        }
    )
    val sideTint = if (dark) Color.White else accentTint

    Row(
        horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth()
    ) {
        // Info (i) glass button
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(50.dp)
                .shadow(8.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.22f), spotColor = Color.Black.copy(alpha = 0.28f))
                .clip(CircleShape)
                .background(sideFill)
                .background(sideSheen)
                .exhaleSpecularRim(CircleShape, strength = if (dark) 0.55f else 0.42f, width = 0.9.dp)
                .exhaleBounceClick(onClick = onInfo)
                .semantics { contentDescription = "About artist" }
        ) {
            Icon(Icons.Rounded.Info, contentDescription = null, tint = sideTint, modifier = Modifier.size(23.dp))
        }

        // Play / Pause primary adaptive circle
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(73.dp)
                .shadow(14.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.26f), spotColor = Color.Black.copy(alpha = 0.34f))
                .clip(CircleShape)
                .background(playFillColor.copy(alpha = if (playable) 1f else 0.78f))
                .exhaleSpecularRim(CircleShape, strength = if (dark) 0.30f else 0.45f, width = 0.75.dp)
                .exhaleBounceClick(enabled = playable, pressedScale = 0.94f, onClick = onPlay)
                .semantics { contentDescription = if (isPlaying) "Pause" else "Play" }
        ) {
            Crossfade(targetState = isPlaying, label = "exhale-artist-play") { active ->
                Icon(
                    imageVector = if (active) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = playGlyphColor,
                    modifier = Modifier.size(40.dp)
                )
            }
        }

        // Favorite Star glass button
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(50.dp)
                .shadow(8.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.22f), spotColor = Color.Black.copy(alpha = 0.28f))
                .clip(CircleShape)
                .background(sideFill)
                .background(sideSheen)
                .exhaleSpecularRim(CircleShape, strength = if (dark) 0.55f else 0.42f, width = 0.9.dp)
                .exhaleBounceClick(onClick = onToggleSave)
                .semantics { contentDescription = if (isSaved) "Remove artist from favorites" else "Favorite artist" }
        ) {
            Icon(
                imageVector = if (isSaved) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                contentDescription = null,
                tint = if (isSaved) accentTint else sideTint,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

/**
 * Exhale Featured Release Card: 114dp tall, 22dp corners, 90dp art, translucent glass wash + hairline rim.
 */
@Composable
internal fun ExhaleFeaturedReleaseCard(
    album: OnlinePlaylist?,
    song: OnlineSong?,
    pageTint: Color,
    dark: Boolean,
    open: () -> Unit,
    modifier: Modifier = Modifier
) {
    val title = album?.title ?: song?.title ?: return
    val caption = album?.subtitle?.takeIf { it.isNotBlank() }?.let { "Featured Release" } ?: "Featured Track"
    val subtitle = album?.subtitle?.takeIf { it.isNotBlank() } ?: song?.artist.orEmpty()
    val shape = RoundedCornerShape(22.dp)
    val pageBgRgb = pageTint.toArgb() and 0xFFFFFF
    val cardFill = if (dark) {
        Color.White.copy(alpha = ExhaleArtistColors.cardFillAlpha(pageBgRgb))
    } else {
        AppleMusicDesign.fill
    }
    val primaryInk = if (dark) Color.White else AppleMusicDesign.label
    val secondaryInk = if (dark) Color.White.copy(alpha = 0.72f) else AppleMusicDesign.secondaryLabel
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .height(114.dp)
            .clip(shape)
            .background(cardFill)
            .exhaleSpecularRim(shape, strength = if (dark) 0.25f else 0.16f, width = 0.65.dp)
            .border(0.33.dp, Color.White.copy(alpha = if (dark) 0.12f else 0.08f), shape)
            .clickable(role = Role.Button, onClick = open)
            .padding(12.dp)
    ) {
        AppleMusicArtworkFrame(
            artworkUrl = album?.artworkUrl?.ifBlank { song?.artworkUrl.orEmpty() } ?: song?.artworkUrl.orEmpty(),
            contentDescription = title,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.size(90.dp)
        )
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(
                text = caption,
                color = secondaryInk,
                fontSize = 14.sp,
                lineHeight = 18.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = title,
                color = primaryInk,
                fontWeight = FontWeight.SemiBold,
                fontSize = 17.sp,
                lineHeight = 22.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    color = secondaryInk,
                    fontSize = 14.sp,
                    lineHeight = 18.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Icon(
            Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = AppleMusicDesign.secondaryLabel,
            modifier = Modifier.size(20.dp)
        )
    }
}

/**
 * Exhale "Biography" section with Origin / Born / Genre / Monthly Audience metadata pills
 * and expandable 6-line bio text.
 */
@Composable
internal fun ExhaleArtistBiographySection(
    artistName: String,
    bio: ArtistBioData?,
    audience: String?,
    dark: Boolean,
    modifier: Modifier = Modifier
) {
    val cleanAudience = audience?.takeIf {
        it.isNotBlank() &&
            !it.equals("YouTube Music", ignoreCase = true) &&
            !it.equals("YouTube Music Artist", ignoreCase = true)
    }
    val metaItems = remember(bio, cleanAudience) {
        buildList {
            if (!cleanAudience.isNullOrBlank()) add("Audience" to cleanAudience)
            if (!bio?.origin.isNullOrBlank()) add("Origin" to bio!!.origin!!)
            if (!bio?.born.isNullOrBlank()) add("Born" to bio!!.born!!)
            if (!bio?.genre.isNullOrBlank()) add("Genre" to bio!!.genre!!)
        }
    }
    val description = bio?.description?.trim().orEmpty()
    if (description.isBlank() && metaItems.isEmpty()) return

    var isExpanded by rememberSaveable(artistName) { mutableStateOf(false) }
    var hasOverflow by remember(artistName, description) { mutableStateOf(false) }

    val primaryInk = if (dark) Color.White else AppleMusicDesign.label
    val secondaryInk = if (dark) Color.White.copy(alpha = 0.74f) else AppleMusicDesign.secondaryLabel
    val dividerColor = if (dark) Color.White.copy(alpha = 0.14f) else AppleMusicDesign.separator.copy(alpha = 0.55f)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .animateContentSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "About $artistName",
            color = primaryInk,
            fontSize = 22.sp,
            lineHeight = 28.sp,
            letterSpacing = (-0.26).sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() }
        )

        if (metaItems.isNotEmpty()) {
            val cardShape = RoundedCornerShape(16.dp)
            val cardFill = if (dark) Color.White.copy(alpha = 0.08f) else AppleMusicDesign.fill
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(cardFill)
                    .exhaleSpecularRim(cardShape, strength = if (dark) 0.22f else 0.14f, width = 0.65.dp)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                metaItems.forEachIndexed { index, (label, value) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = label,
                            color = secondaryInk,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = value,
                            color = primaryInk,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.End,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (index < metaItems.lastIndex) {
                        HorizontalDivider(thickness = 0.5.dp, color = dividerColor)
                    }
                }
            }
        }

        if (description.isNotBlank()) {
            Text(
                text = description,
                color = secondaryInk,
                fontSize = 15.sp,
                lineHeight = 22.sp,
                maxLines = if (isExpanded) Int.MAX_VALUE else 6,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { result ->
                    if (!isExpanded) {
                        hasOverflow = result.hasVisualOverflow || result.lineCount > 6
                    }
                },
                modifier = Modifier.clickable(enabled = hasOverflow || isExpanded) { isExpanded = !isExpanded }
            )
            if (hasOverflow || isExpanded) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (dark) Color.White.copy(alpha = 0.12f) else AppleMusicDesign.fill)
                        .exhaleSpecularRim(RoundedCornerShape(50), strength = if (dark) 0.28f else 0.18f, width = 0.6.dp)
                        .clickable { isExpanded = !isExpanded }
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (isExpanded) "Show Less" else "Show More",
                        color = primaryInk,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

/**
 * Exhale-style Related Artist Row (`56dp` circle, `17sp` name, subtle chevron).
 */
@Composable
internal fun ExhaleRelatedArtistRow(
    artist: YouTubeArtist,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    dark: Boolean = false
) {
    val primaryInk = if (dark) Color.White else AppleMusicDesign.label
    val secondaryInk = if (dark) Color.White.copy(alpha = 0.70f) else AppleMusicDesign.secondaryLabel
    val chevronInk = if (dark) Color.White.copy(alpha = 0.45f) else AppleMusicDesign.tertiaryLabel
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .height(72.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp)
    ) {
        AppleMusicArtworkFrame(
            artworkUrl = artist.profileImageUrl.orEmpty(),
            contentDescription = artist.name,
            shape = CircleShape,
            modifier = Modifier.size(56.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = artist.name,
                color = primaryInk,
                fontSize = 17.sp,
                lineHeight = 22.sp,
                letterSpacing = (-0.3).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val sub = artist.subscriberCountText?.takeIf {
                it.isNotBlank() && !it.equals("YouTube Music Artist", ignoreCase = true)
            }
            if (!sub.isNullOrBlank()) {
                Text(
                    text = sub,
                    color = secondaryInk,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Icon(
            Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = chevronInk,
            modifier = Modifier.size(18.dp)
        )
    }
}

/**
 * Frosted glass About Artist popover dialog (adapted from Exhale's `ExhaleGlassPopup`),
 * used as fallback when `(i)` is tapped before/without a Biography section or from the menu.
 */
@Composable
internal fun ExhaleGlassAboutArtistDialog(
    artistName: String,
    portraitUrl: String?,
    bio: ArtistBioData?,
    audience: String?,
    trackCount: Int,
    albumCount: Int,
    isLoading: Boolean,
    accent: Color,
    onDismiss: () -> Unit
) {
    val muted = Color.White.copy(alpha = 0.68f)
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        DisposableEffect(window) {
            window?.setDimAmount(0.36f)
            if (Build.VERSION.SDK_INT >= 31 && window != null) {
                window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                window.attributes = window.attributes.apply { blurBehindRadius = 42 }
            }
            onDispose { }
        }
        val reveal = remember { Animatable(0f) }
        LaunchedEffect(Unit) { reveal.animateTo(1f, tween(210, easing = LinearOutSlowInEasing)) }
        val shape = RoundedCornerShape(28.dp)
        val config = LocalConfiguration.current
        val width = (minOf(config.screenWidthDp, config.screenHeightDp).dp * 0.86f).coerceIn(280.dp, 420.dp)
        val glassRim = Brush.linearGradient(
            listOf(Color.White.copy(alpha = 0.48f), Color.White.copy(alpha = 0.08f), Color.White.copy(alpha = 0.25f))
        )
        val glassLight = Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.19f), Color.White.copy(alpha = 0.055f), Color.White.copy(alpha = 0.11f))
        )
        Column(
            modifier = Modifier
                .width(width)
                .heightIn(max = (config.screenHeightDp * 0.72f).dp)
                .graphicsLayer {
                    alpha = reveal.value
                    scaleX = 0.92f + 0.08f * reveal.value
                    scaleY = scaleX
                }
                .clip(shape)
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color(0xE62C2C32),
                            accent.copy(alpha = 0.22f),
                            Color(0xEB1A1B20)
                        )
                    )
                )
                .background(glassLight)
                .border(1.dp, glassRim, shape)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                EmptyArtworkPlaceholder(
                    modifier = Modifier.size(56.dp),
                    artworkUrl = portraitUrl,
                    cornerRadius = 28.dp,
                    iconSize = 24.dp
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        artistName,
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitle = audience?.takeIf {
                        it.isNotBlank() && !it.equals("YouTube Music", ignoreCase = true)
                    } ?: buildList {
                        if (trackCount > 0) add("$trackCount tracks")
                        if (albumCount > 0) add("$albumCount releases")
                    }.joinToString(" • ").ifBlank { "Artist" }
                    Text(subtitle, color = muted, fontSize = 13.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = muted)
                }
            }

            val rows = buildList {
                if (!bio?.origin.isNullOrBlank()) add("Origin" to bio!!.origin!!)
                if (!bio?.born.isNullOrBlank()) add("Born" to bio!!.born!!)
                if (!bio?.genre.isNullOrBlank()) add("Genre" to bio!!.genre!!)
                if (trackCount > 0) add("Top Tracks" to trackCount.toString())
                if (albumCount > 0) add("Releases" to albumCount.toString())
            }
            if (rows.isNotEmpty()) {
                HorizontalDivider(color = Color.White.copy(alpha = 0.16f))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    rows.forEach { (label, value) ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(label, color = muted, fontSize = 14.sp)
                            Text(value, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }

            val desc = bio?.description?.trim().orEmpty()
            if (desc.isNotBlank()) {
                HorizontalDivider(color = Color.White.copy(alpha = 0.16f))
                Text(desc, color = Color.White.copy(alpha = 0.88f), fontSize = 14.5.sp, lineHeight = 21.sp)
            } else if (isLoading) {
                Text("Loading artist biography…", color = muted, fontSize = 14.sp)
            } else {
                Text("No biography available for this artist yet.", color = muted, fontSize = 14.sp)
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 46.dp)
                    .exhaleGlassSurface(RoundedCornerShape(50), dark = true, fillAlpha = 0.24f, shadowElevation = 0.dp)
                    .exhaleBounceClick(onClick = onDismiss)
                    .padding(10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Done", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/**
 * Exhale's AlbumPagePalette: paints an album or playlist screen in its artwork's true
 * dominant hue while preserving readable contrast on titles and hue-tinted subtitles.
 * Chromatic covers keep their hue; black-and-white covers stay grey.
 */
internal data class ExhaleAlbumPagePalette(
    val background: Color,
    val elevated: Color,
    val onBackground: Color,
    val onBackgroundVariant: Color,
    val accent: Color,
    val divider: Color,
    val tinted: Boolean = true
)

private const val ExhaleChromaticSaturation = 0.12f

private fun Float.exhaleInBandIfChromatic(minimum: Float, maximum: Float): Float {
    val s = coerceIn(0f, 1f)
    return if (s < ExhaleChromaticSaturation) s else s.coerceIn(minimum, maximum)
}

internal fun Color.exhaleToHsl(): Triple<Float, Float, Float> {
    val max = maxOf(red, green, blue)
    val min = minOf(red, green, blue)
    val l = (max + min) / 2f
    val d = max - min
    if (d == 0f) return Triple(0f, 0f, l)
    val s = d / (1f - kotlin.math.abs(2f * l - 1f))
    val h = when (max) {
        red -> 60f * (((green - blue) / d) % 6f)
        green -> 60f * (((blue - red) / d) + 2f)
        else -> 60f * (((red - green) / d) + 4f)
    }
    return Triple(if (h < 0f) h + 360f else h, s.coerceIn(0f, 1f), l)
}

internal fun exhaleHslColor(h: Float, s: Float, l: Float): Color {
    val c = (1f - kotlin.math.abs(2f * l - 1f)) * s
    val x = c * (1f - kotlin.math.abs((h / 60f) % 2f - 1f))
    val m = l - c / 2f
    val (r, g, b) = when {
        h < 60f -> Triple(c, x, 0f)
        h < 120f -> Triple(x, c, 0f)
        h < 180f -> Triple(0f, c, x)
        h < 240f -> Triple(0f, x, c)
        h < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color((r + m).coerceIn(0f, 1f), (g + m).coerceIn(0f, 1f), (b + m).coerceIn(0f, 1f))
}

private fun Color.withExhaleSl(saturation: (Float) -> Float, lightness: (Float) -> Float): Color {
    val (h, sat, light) = exhaleToHsl()
    return exhaleHslColor(h, saturation(sat).coerceIn(0f, 1f), lightness(light).coerceIn(0f, 1f))
}

internal fun exhaleAlbumPagePalette(seedRgb: Int): ExhaleAlbumPagePalette {
    val seed = Color(seedRgb or 0xFF000000.toInt())
    return ExhaleAlbumPagePalette(
        background = seed.withExhaleSl(saturation = { it.exhaleInBandIfChromatic(0.24f, 0.64f) }, lightness = { 0.13f }),
        elevated = seed.withExhaleSl(saturation = { it.exhaleInBandIfChromatic(0.22f, 0.62f) }, lightness = { 0.22f }),
        onBackground = Color.White,
        onBackgroundVariant = seed.withExhaleSl(saturation = { it.exhaleInBandIfChromatic(0.24f, 0.52f) }, lightness = { 0.80f }),
        accent = seed.withExhaleSl(saturation = { it.exhaleInBandIfChromatic(0.55f, 1f) }, lightness = { it.coerceIn(0.62f, 0.78f) }),
        divider = Color.White.copy(alpha = 0.12f),
        tinted = true
    )
}

private val exhaleDominantColorCache = LruCache<String, Int>(64)

/**
 * Dominant artwork color matching Exhale's `DominantArtworkColor.kt`:
 * most populous Palette swatch with filters cleared so dark/moody covers keep their true color.
 */
@Composable
internal fun rememberExhaleDominantColor(url: String?): Int? {
    val context = androidx.compose.ui.platform.LocalContext.current
    val cleanUrl = url?.trim()?.takeIf { it.isNotEmpty() }
    val color by produceState(cleanUrl?.let(exhaleDominantColorCache::get), cleanUrl) {
        if (cleanUrl == null || value != null) return@produceState
        value = withContext(Dispatchers.Default) {
            runCatching {
                val request = ImageRequest.Builder(context)
                    .data(cleanUrl)
                    .size(160)
                    .allowHardware(false)
                    .build()
                val result = context.imageLoader.execute(request)
                val drawable = (result as? SuccessResult)?.drawable ?: return@runCatching null
                val bitmap = drawable.toBitmap()
                Palette.from(bitmap)
                    .maximumColorCount(24)
                    .clearFilters()
                    .generate()
                    .swatches
                    .maxByOrNull { it.population }
                    ?.rgb
                    ?.and(0xFFFFFF)
            }.getOrNull()?.also { exhaleDominantColorCache.put(cleanUrl, it) }
        }
    }
    return color
}

/**
 * Animated Exhale Album / Playlist palette derived from [artworkUrl].
 * When [dynamicBackground] is false, returns the neutral theme surface palette.
 */
@Composable
internal fun rememberExhaleAlbumPagePalette(
    artworkUrl: String?,
    dynamicBackground: Boolean = true
): ExhaleAlbumPagePalette {
    val seed = if (dynamicBackground) rememberExhaleDominantColor(artworkUrl) else null
    val dark = AppleMusicDesign.background.let { (0.2126f * it.red + 0.7152f * it.green + 0.0722f * it.blue) < 0.5f }
    val target = remember(seed, dark, dynamicBackground) {
        if (dynamicBackground && seed != null) {
            exhaleAlbumPagePalette(seed)
        } else {
            val baseBg = AppleMusicDesign.background
            val baseElevated = if (dark) Color(0xFF222228) else Color(0xFFEAEAEF)
            ExhaleAlbumPagePalette(
                background = baseBg,
                elevated = baseElevated,
                onBackground = if (dark) Color.White else Color.Black,
                onBackgroundVariant = if (dark) Color(0xFFC8C8D2) else Color(0xFF4A4A52),
                accent = AppleMusicDesign.accent,
                divider = if (dark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.10f),
                tinted = false
            )
        }
    }
    val animSpec = tween<Color>(520)
    val bg by animateColorAsState(target.background, animSpec, label = "exhale-page-bg")
    val elevated by animateColorAsState(target.elevated, animSpec, label = "exhale-page-elevated")
    val onBg by animateColorAsState(target.onBackground, animSpec, label = "exhale-page-onbg")
    val onBgVar by animateColorAsState(target.onBackgroundVariant, animSpec, label = "exhale-page-onbg-var")
    val accent by animateColorAsState(target.accent, animSpec, label = "exhale-page-accent")
    return ExhaleAlbumPagePalette(
        background = bg,
        elevated = elevated,
        onBackground = onBg,
        onBackgroundVariant = onBgVar,
        accent = accent,
        divider = target.divider,
        tinted = target.tinted
    )
}

/**
 * Exhale-style Album / Playlist Detail Header adapted from `AppleDetailHeader.kt`,
 * `CollectionDetailHeader.kt`, and `AlbumPagePalette.kt`: uses the full-page [palette]
 * so artwork colors tint the entire screen harmoniously without flat black/white seams.
 */
@Composable
internal fun ExhaleCollectionDetailHeader(
    title: String,
    subtitle: String,
    metadata: String,
    artworkUrl: String?,
    palette: ExhaleAlbumPagePalette,
    playing: Boolean,
    enabled: Boolean,
    saved: Boolean,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onSave: (() -> Unit)?,
    onMore: (() -> Unit)?,
    searchQuery: String? = null,
    onSearchQueryChange: ((String) -> Unit)? = null,
    fullBleed: Boolean = false,
    showSubtitle: Boolean = true,
    showMetadata: Boolean = true,
    showShuffle: Boolean = true,
    showSave: Boolean = true,
    showMore: Boolean = true,
    modifier: Modifier = Modifier
) {
    val foreground = palette.onBackground
    val secondary = palette.onBackgroundVariant
    val isDarkPage = (0.2126f * palette.background.red + 0.7152f * palette.background.green + 0.0722f * palette.background.blue) < 0.5f
    val artShape = RoundedCornerShape(16.dp)
    val actionHeight = 52.dp

    val detailsAndActions: @Composable () -> Unit = {
        Text(
            text = title,
            color = foreground,
            fontSize = if (fullBleed) 26.sp else 23.sp,
            lineHeight = if (fullBleed) 31.sp else 28.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 24.dp).semantics { heading() }
        )
        if (showSubtitle && subtitle.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                color = palette.accent,
                fontSize = 18.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.Normal,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
        }
        if (showMetadata && metadata.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = metadata,
                color = secondary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
        }

        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showShuffle) {
                ExhaleGlassCircleButton(
                    onClick = onShuffle,
                    contentDescription = "Shuffle",
                    size = actionHeight,
                    dark = isDarkPage
                ) {
                    Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = foreground, modifier = Modifier.size(22.dp))
                }
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .height(actionHeight)
                    .shadow(12.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.28f), spotColor = Color.Black.copy(alpha = 0.34f))
                    .clip(CircleShape)
                    .background(foreground.copy(alpha = if (enabled) 1f else 0.42f))
                    .exhaleBounceClick(enabled = enabled, pressedScale = 0.96f, onClick = onPlay)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = palette.background,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (playing) "Pause" else "Play",
                        color = palette.background,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.3).sp
                    )
                }
            }

            if (showSave && onSave != null) {
                ExhaleGlassCircleButton(
                    onClick = onSave,
                    contentDescription = if (saved) "Remove from library" else "Add to library",
                    size = actionHeight,
                    dark = isDarkPage
                ) {
                    Icon(
                        imageVector = if (saved) Icons.Rounded.Check else Icons.Rounded.Add,
                        contentDescription = null,
                        tint = if (saved) palette.accent else foreground,
                        modifier = Modifier.size(24.dp)
                    )
                }
            } else if (showShuffle) {
                Spacer(Modifier.size(actionHeight))
            }
        }
    }

    val searchBar: @Composable () -> Unit = {
        if (searchQuery != null && onSearchQueryChange != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .height(40.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(foreground.copy(alpha = if (isDarkPage) 0.14f else 0.08f))
                    .exhaleSpecularRim(RoundedCornerShape(20.dp), strength = if (isDarkPage) 0.24f else 0.14f, width = 0.6.dp)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = secondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                androidx.compose.foundation.text.BasicTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(color = foreground, fontSize = 15.5.sp),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(foreground),
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (searchQuery.isEmpty()) {
                                Text("Filter tracks", color = secondary.copy(alpha = 0.72f), fontSize = 15.5.sp)
                            }
                            inner()
                        }
                    }
                )
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChange("") }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear filter", tint = secondary, modifier = Modifier.size(17.dp))
                    }
                }
            }
        }
    }

    if (fullBleed) {
        androidx.compose.foundation.layout.BoxWithConstraints(
            modifier = modifier.fillMaxWidth()
        ) {
            val side = maxWidth
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(side * 1.06f)
            ) {
                AppleMusicArtworkFrame(
                    artworkUrl = artworkUrl.orEmpty(),
                    contentDescription = title,
                    shape = RoundedCornerShape(0.dp),
                    modifier = Modifier.fillMaxWidth().height(side * 1.06f)
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = 0.34f),
                                0.30f to Color.Transparent,
                                0.56f to palette.background.copy(alpha = 0.25f),
                                0.80f to palette.background.copy(alpha = 0.82f),
                                1f to palette.background
                            )
                        )
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = (side * 0.74f).coerceAtLeast(220.dp), bottom = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                detailsAndActions()
                if (searchQuery != null && onSearchQueryChange != null) {
                    Spacer(Modifier.height(16.dp))
                    searchBar()
                }
            }
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    0f to palette.elevated.copy(alpha = 0.86f),
                    0.55f to palette.background.copy(alpha = 0.96f),
                    1f to palette.background
                )
            )
            .padding(top = 64.dp, bottom = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(22.dp))
        if (searchQuery != null && onSearchQueryChange != null) {
            searchBar()
            Spacer(Modifier.height(18.dp))
        }

        Box(
            modifier = Modifier
                .fillMaxWidth(0.66f)
                .heightIn(max = 280.dp)
                .layout { measurable, constraints ->
                    val size = minOf(constraints.maxWidth, constraints.maxHeight)
                    val placeable = measurable.measure(
                        constraints.copy(minWidth = size, maxWidth = size, minHeight = size, maxHeight = size)
                    )
                    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
                }
                .shadow(
                    elevation = 24.dp,
                    shape = artShape,
                    ambientColor = Color.Black.copy(alpha = 0.45f),
                    spotColor = Color.Black.copy(alpha = 0.52f)
                )
                .clip(artShape)
                .background(palette.elevated)
                .border(0.5.dp, Color.White.copy(alpha = 0.14f), artShape)
        ) {
            AppleMusicArtworkFrame(
                artworkUrl = artworkUrl.orEmpty(),
                contentDescription = title,
                shape = artShape,
                modifier = Modifier.size(280.dp)
            )
        }

        Spacer(Modifier.height(22.dp))
        detailsAndActions()
    }
}
