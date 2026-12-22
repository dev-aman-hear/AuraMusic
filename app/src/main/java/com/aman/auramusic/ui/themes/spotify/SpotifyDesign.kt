// Adapted from Levyra DeepSound's Spotify skin (GPL-3.0).
package com.aman.auramusic.ui.themes.spotify

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.selection.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import coil.compose.AsyncImage
import com.aman.auramusic.online.model.*
import com.aman.auramusic.ui.applemusic.AppleMusicTrackUi
import com.aman.auramusic.ui.applemusic.AppleMusicTab
import com.aman.auramusic.ui.applemusic.ArtworkSmartCache
import com.aman.auramusic.ui.applemusic.rememberArtworkPalette
import kotlin.math.abs

internal object SpotifyDesign {
    val base = Color(0xFF121212)
    val elevated = Color(0xFF1F1F1F)
    val highlight = Color(0xFF2A2A2A)
    val card = Color(0xFF181818)
    val tinted = Color(0x1AFFFFFF)
    val tintedHighlight = Color(0x24FFFFFF)
    val decorative = Color(0xFF292929)
    val text = Color(0xFFFFFFFF)
    val subdued = Color(0xFFB3B3B3)
    val faint = Color(0xFF7C7C7C)
    val green = Color(0xFF1ED760)
    val greenPress = Color(0xFF1ABC54)
    val greenText = Color(0xFF1ED760)
    val negative = Color(0xFFED2C3F)
    val negativeStrong = Color(0xFFD71E33)
    val sheet = Color(0xFF282828)
    val placeholder = Color(0xFF282828)
    val searchField = Color(0xFFFFFFFF)
    val searchFieldText = Color(0xFF121212)
    val chip = Color(0xFF333333)
    val navScrim = Color(0xD9000000)

    val gutter = 16.dp
    val cornerSmall = 4.dp
    val corner = 6.dp
    val cornerLarge = 8.dp
    val cardSize = 176.dp
    val compactCard = 112.dp
    val radioCard = 176.dp
    val shortcutHeight = 56.dp
    val chipHeight = 32.dp
    val filterRowHeight = 48.dp
    val rowCover = 48.dp
    val libraryCover = 64.dp
    val playButton = 56.dp
    val heroArtwork = 248.dp
    val miniHeight = 56.dp
    val navHeight = 64.dp
    val dockGap = 12.dp

    val coverShape: Shape = RoundedCornerShape(cornerSmall)
    val tileShape: Shape = RoundedCornerShape(corner)
    val chipShape: Shape = CircleShape

    fun wash(seed: Color, amount: Float = 0.42f): Color = lerp(base, seed.copy(alpha = 1f), amount.coerceIn(0f, 1f))

    fun miniSurface(seed: Color): Color = toned(seed, 40.0, 24.0)

    fun heroSurface(seed: Color): Color = toned(seed, 48.0, 36.0)

    fun lyricsSurface(seed: Color): Color = toned(seed, 64.0, 48.0)

    private fun toned(seed: Color, maxChroma: Double, tone: Double): Color {
        val lab = DoubleArray(3)
        androidx.core.graphics.ColorUtils.colorToLAB(seed.toArgb(), lab)
        val scale = (maxChroma / kotlin.math.hypot(lab[1], lab[2]).coerceAtLeast(1.0)).coerceAtMost(1.0)
        return Color(androidx.core.graphics.ColorUtils.LABToColor(tone, lab[1] * scale, lab[2] * scale))
    }
}

private val SpotifyShapeScale = Shapes(
    extraSmall = RoundedCornerShape(4.dp), small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp), large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(16.dp)
)

internal val SpotifyShapes: Shapes get() = SpotifyShapeScale

private fun TextStyle.encore(size: TextUnit, weight: FontWeight, lineHeight: TextUnit, tracking: TextUnit = 0.sp): TextStyle =
    copy(fontSize = size, fontWeight = weight, lineHeight = lineHeight, letterSpacing = tracking)

internal val SpotifyTypography: Typography = Typography().let { base ->
    base.copy(
        displayLarge = base.displayLarge.encore(48.sp, FontWeight.Black, 52.sp, (-1.2).sp),
        displayMedium = base.displayMedium.encore(40.sp, FontWeight.Black, 44.sp, (-1.0).sp),
        displaySmall = base.displaySmall.encore(32.sp, FontWeight.Bold, 36.sp, (-0.8).sp),
        headlineLarge = base.headlineLarge.encore(28.sp, FontWeight.Bold, 32.sp, (-0.6).sp),
        headlineMedium = base.headlineMedium.encore(24.sp, FontWeight.Bold, 28.sp, (-0.4).sp),
        headlineSmall = base.headlineSmall.encore(20.sp, FontWeight.Bold, 24.sp, (-0.3).sp),
        titleLarge = base.titleLarge.encore(20.sp, FontWeight.Bold, 24.sp, (-0.2).sp),
        titleMedium = base.titleMedium.encore(16.sp, FontWeight.Bold, 20.sp),
        titleSmall = base.titleSmall.encore(14.sp, FontWeight.Bold, 18.sp),
        bodyLarge = base.bodyLarge.encore(16.sp, FontWeight.Normal, 20.sp),
        bodyMedium = base.bodyMedium.encore(14.sp, FontWeight.Normal, 18.sp),
        bodySmall = base.bodySmall.encore(13.sp, FontWeight.Normal, 16.sp),
        labelLarge = base.labelLarge.encore(14.sp, FontWeight.Bold, 18.sp),
        labelMedium = base.labelMedium.encore(13.sp, FontWeight.Medium, 16.sp),
        labelSmall = base.labelSmall.encore(11.sp, FontWeight.Medium, 14.sp, 0.1.sp)
    )
}


internal val LocalSpotifyPlaying = compositionLocalOf { false }
internal val LocalSpotifyId = compositionLocalOf<String?> { null }

@OptIn(ExperimentalFoundationApi::class)
internal fun Modifier.spotifyPress(
    onClick: () -> Unit, onLongClick: (() -> Unit)? = null, onClickLabel: String? = null,
    onLongClickLabel: String? = null, role: Role = Role.Button
): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val down by source.collectIsPressedAsState()
    val scale = animateFloatAsState(if (down) 0.96f else 1f, spring(0.8f, 630f), label = "spotify-press")
    graphicsLayer { scaleX = scale.value; scaleY = scale.value }.combinedClickable(
        interactionSource = source, indication = null, role = role, onClickLabel = onClickLabel,
        onLongClickLabel = onLongClickLabel, onLongClick = onLongClick, onClick = onClick)
}

@Composable
internal fun SpotifyFrame(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    MaterialTheme(typography = SpotifyTypography, shapes = SpotifyShapes, colorScheme = darkColorScheme(
        primary = SpotifyDesign.green, surface = SpotifyDesign.base, background = SpotifyDesign.base,
        onSurface = Color.White, onBackground = Color.White, onPrimary = Color.Black)) {
        Box(modifier.fillMaxSize().background(SpotifyDesign.base)) { content() }
    }
}

@Composable
internal fun SpotifyCover(url: String?, modifier: Modifier, round: Boolean = false) {
    Box(modifier.clip(if (round) CircleShape else SpotifyDesign.coverShape).background(SpotifyDesign.placeholder),
        contentAlignment = Alignment.Center) {
        Icon(if (round) Icons.Rounded.Person else Icons.Rounded.MusicNote, null, tint = SpotifyDesign.faint)
        if (!url.isNullOrBlank()) AsyncImage(url, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

@Composable
internal fun SpotifyIndicator(playing: Boolean, color: Color, size: Dp, modifier: Modifier = Modifier) {
    Row(modifier.size(size), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(1.dp)) {
        repeat(4) { index ->
            val level = if (!playing) 0.35f else {
                val transition = rememberInfiniteTransition(label = "equalizer")
                val height by transition.animateFloat(0.18f, 1f, infiniteRepeatable(
                    tween(240 + index * 55, easing = LinearEasing), RepeatMode.Reverse), label = "bar")
                height
            }
            Box(Modifier.weight(1f).fillMaxHeight(level).background(color))
        }
    }
}
