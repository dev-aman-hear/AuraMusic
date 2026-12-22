// Apple theme adaptation of Exhale Android Player_v2 (Hero).
package com.aman.auramusic.ui.applemusic

import android.media.AudioManager
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlin.math.roundToInt

@Composable
internal fun AppleMusicDeck(
    track: AppleMusicTrackUi, positionMs: Long, durationMs: Long, mode: PlayerSheetMode, changeMode: (PlayerSheetMode) -> Unit,
    dismiss: () -> Unit, play: () -> Unit, previous: () -> Unit, next: () -> Unit,
    seek: (Float) -> Unit, hasLyrics: Boolean, playhead: State<Long>?, animatedArt: Boolean, popupOpen: Boolean, square: Boolean, accent: Color, quality: () -> Unit, output: () -> Unit, drag: Modifier,
    favorite: Boolean, toggleFavorite: () -> Unit, artist: (String) -> Unit, more: () -> Unit,
    secondary: @Composable (PlayerSheetMode, (Boolean) -> Unit) -> Unit
) {
    val squared by animateFloatAsState(if (square) 1f else 0f, tween(400), label = "artwork-style")
    val panel = mode != PlayerSheetMode.PLAYER
    val foreground = rememberIsForeground()
    val motion = animatedArt && android.animation.ValueAnimator.areAnimatorsEnabled()
    val drift = rememberCoverDrift(track.isPlaying && foreground && motion, !panel && !square && !popupOpen)
    val scale = animateFloatAsState(
        if (track.isPlaying || !square) 1f else .729f,
        spring(dampingRatio = if (track.isPlaying || !square) .6f else .95f, stiffness = 160f),
        label = "square-cover-scale")
    val pauseDepth = animateFloatAsState(if (!square && !track.isPlaying) 1f else 0f,
        spring(dampingRatio = .86f, stiffness = 170f), label = "hero-pause-depth")
    val outputName = rememberAppleOutputName()
    val lyricsPage = mode == PlayerSheetMode.LYRICS && hasLyrics
    var reading by remember(mode, hasLyrics) { mutableStateOf(false) }
    var touching by remember(mode) { mutableStateOf(false) }
    var interaction by remember(mode) { mutableIntStateOf(0) }
    LaunchedEffect(mode, lyricsPage, touching, popupOpen, interaction, reading, foreground) {
        if (!touching && !popupOpen && foreground && (lyricsPage && !reading || !lyricsPage && reading)) {
            kotlinx.coroutines.delay(4000)
            reading = lyricsPage
        }
    }
    // Observe gestures before child consumption. The list and sliders keep their own gestures.
    val controlsGesture = if (!lyricsPage) Modifier else Modifier.pointerInput(mode) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            touching = true
            try {
                while (awaitPointerEvent(PointerEventPass.Initial).changes.any { it.pressed }) Unit
            } finally {
                touching = false
                interaction++
            }
        }
    }
    val immersive by animateFloatAsState(if (lyricsPage && reading) 1f else 0f, tween(280), label = "lyrics-fullscreen")
    val progress by animateFloatAsState(if (panel) 1f else 0f, tween(420, easing = FastOutSlowInEasing), label = "cover-flight")
    val back by rememberUpdatedState(previous)
    val forward by rememberUpdatedState(next)
    BoxWithConstraints(Modifier.fillMaxSize().then(controlsGesture).then(if (popupOpen) Modifier.blur(12.dp) else Modifier).navigationBarsPadding().windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))) {
        val wide = maxWidth > maxHeight && maxWidth >= 520.dp
        val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 40.dp
        val gutter = if (maxWidth < 370.dp || wide) 20.dp else 32.dp
        val compact = maxHeight < 680.dp || wide
        val pane = if (wide) maxWidth * 0.48f else maxWidth
        val pageWidth = lerp(pane, maxWidth, immersive)
        val controlWidth = (if (wide) maxWidth - pane else maxWidth) - gutter * 2
        // Share the skip-button centres across the three pages. SpaceAround leaves
        // half a gap before the first button, whose touch target is 53 dp.
        val rowInset = ((controlWidth - 106.dp - if (compact) 76.dp else 92.dp) / 6 + 2.5.dp).coerceAtLeast(0.dp)
        val hide = reading && panel && !wide
        val bottomPad = if (wide) 0.dp else (31.dp - WindowInsets.navigationBars.asPaddingValues()
            .calculateBottomPadding()).coerceAtLeast(4.dp)
        val controlsHeight = (if (compact) 222.dp else 288.dp) + if (wide) 0.dp else bottomPad + 22.dp
        val space by animateDpAsState(if (hide || wide) 0.dp else controlsHeight, tween(260), label = "reader-space")
        val heroHeight = if (wide) maxHeight else (maxHeight - controlsHeight).coerceAtLeast(96.dp)
        val header = top + 76.dp
        val anchor = (heroHeight - 78.dp).coerceAtLeast(0.dp)
        val edge = minOf(pane - gutter * 2, anchor - top - 12.dp, 520.dp).coerceAtLeast(1.dp)
        val width = lerp(lerp(pane, edge, squared), 60.dp, progress)
        val height = lerp(lerp(heroHeight, edge, squared), 60.dp, progress)
        val left = lerp((pane - edge) / 2 * squared, gutter, progress)
        val artTop = lerp((top + (anchor - top - edge) / 2) * squared, top, progress)
        val radius = lerp(12.dp * squared, 7.dp, progress)
        val compactTitle = squared + (1f - squared) * progress
        val dissolve = (1f - progress) * (1f - squared)
        val textX = lerp(gutter, gutter + 72.dp, progress)
        val textY = lerp(anchor, top, progress)
        Box(Modifier.fillMaxSize()) {
            if (!wide && dissolve > 0f) {
                Box(Modifier.fillMaxSize().alpha(dissolve).background(Brush.verticalGradient(
                    0f to Color.Transparent, .67f to Color.Black.copy(alpha = .44f), 1f to Color.Black.copy(alpha = .16f))))
            }
            Box(Modifier.offset(left, artTop).size(width, height)
                .graphicsLayer {
                    scaleX = 1f + (scale.value - 1f) * (1f - progress)
                    scaleY = scaleX
                }
                .shadow(14.dp * squared * (1f - progress), RoundedCornerShape(radius), clip = true)
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    if (!wide && dissolve > 0f) {
                        drawRect(Brush.verticalGradient(.55f to Color.Black, 1f to Color.Black.copy(alpha = 1f - dissolve)),
                            blendMode = BlendMode.DstIn)
                    }
                }
                .then(if (lyricsPage && reading) Modifier.clickable { reading = false } else Modifier)
                .pointerInput(track.artworkUrl, panel) {
                    var dx = 0f
                    detectHorizontalDragGestures(onDragStart = { dx = 0f }, onDragEnd = {
                        if (dx < -64.dp.toPx()) forward() else if (dx > 64.dp.toPx()) back()
                    }) { change, amount -> change.consume(); dx += amount }
                }) {
                Crossfade(track.artworkUrl, animationSpec = tween(320), label = "hero-art") { url ->
                    EmptyArtworkPlaceholder(Modifier.fillMaxSize().graphicsLayer {
                        coverDrift(drift.value, (if (motion) dissolve else 0f) * (1f - pauseDepth.value.coerceIn(0f, 1f)))
                    }, url, 0.dp)
                }
                EditorialVideo(track.artist, track.title, track.album,
                    enabled = motion && track.isPlaying && !panel && !popupOpen)
                Box(Modifier.fillMaxSize().graphicsLayer {
                    alpha = pauseDepth.value.coerceIn(0f, 1f) * dissolve
                }.background(Color.Black.copy(alpha = COVER_PAUSE_DIM)))
                Box(Modifier.fillMaxSize().alpha(dissolve).background(Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = .32f), .34f to Color.Transparent,
                    .64f to Color.Black.copy(alpha = .14f), 1f to Color.Black.copy(alpha = .86f))))
            }
            Box(Modifier.fillMaxWidth().height(top).then(if (panel) drag else Modifier)
                .clickable(onClickLabel = "Minimize player", onClick = dismiss).statusBarsPadding(), contentAlignment = Alignment.Center) {
                Box(Modifier.size(40.dp, 5.dp).clip(CircleShape).background(Color.White.copy(alpha = .65f)))
            }
            Row(Modifier.offset(textX, textY).width((pageWidth - textX - gutter).coerceAtLeast(1.dp)).height(60.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).then(if (lyricsPage && reading) Modifier.clickable { reading = false } else Modifier)) {
                    Text(track.title, Modifier.basicMarquee(), maxLines = 1, color = Color.White,
                        fontWeight = FontWeight.SemiBold, fontSize = (22 - 5 * compactTitle).sp, letterSpacing = (-.35).sp)
                    Text(track.artist, Modifier.clickable { artist(track.artist) }.basicMarquee(), maxLines = 1,
                        color = Color.White.copy(alpha = .76f), fontSize = (18 - 2 * compactTitle).sp)
                }
                IconButton(toggleFavorite, Modifier.size(46.dp)) {
                    Icon(if (favorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        if (favorite) "Remove favorite" else "Favorite", Modifier.size(36.dp).playerGlass(CircleShape).padding(6.dp), Color.White)
                }
                IconButton(more, Modifier.size(46.dp)) {
                    Icon(ExhaleIcons.Ellipsis, "More", Modifier.size(36.dp).playerGlass(CircleShape).padding(7.dp), Color.White)
                }
            }
        }
        if (panel || progress > 0f) {
            Box(Modifier.width(pageWidth).fillMaxHeight()
                .padding(top = header, bottom = space)
                .alpha(((progress - .45f) / .55f).coerceIn(0f, 1f))) {
                Crossfade(mode, animationSpec = tween(200), label = "auxiliary-page") { page ->
                    if (page != PlayerSheetMode.PLAYER) secondary(page) { if (mode == page) reading = it }
                }
            }
        }
        if (immersive < 1f) Column(Modifier.alpha(1f - immersive).align(if (wide) Alignment.CenterEnd else Alignment.BottomCenter)
            .width(if (wide) maxWidth - pane else maxWidth)
            .offset(x = if (wide) maxWidth * immersive else 0.dp, y = if (wide) 0.dp else controlsHeight - space)
            .heightIn(max = controlsHeight).verticalScroll(rememberScrollState()).padding(horizontal = gutter),
            horizontalAlignment = Alignment.CenterHorizontally) {
            ExhaleScrubber(track, positionMs, durationMs, seek, accent, quality, playhead)
            if (!compact) Spacer(Modifier.height(16.dp))
            ExhaleTransport(track.isPlaying, track.isBuffering, compact, previous, play, next)
            if (!compact) Spacer(Modifier.height(18.dp))
            AppleDeckVolume(accent)
            if (!compact) Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth().height(if (compact) 48.dp else 56.dp).padding(horizontal = rowInset),
                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                AppleDeckIcon(ExhaleIcons.LyricsQuote, "Lyrics", mode == PlayerSheetMode.LYRICS) {
                    changeMode(if (mode == PlayerSheetMode.LYRICS) PlayerSheetMode.PLAYER else PlayerSheetMode.LYRICS)
                }
                ExhaleOutput(outputName, output)
                AppleDeckIcon(ExhaleIcons.Queue, "Queue", mode == PlayerSheetMode.QUEUE) {
                    changeMode(if (mode == PlayerSheetMode.QUEUE) PlayerSheetMode.PLAYER else PlayerSheetMode.QUEUE)
                }
            }
            if (!wide) {
                Text(outputName, Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                    .clickable(onClickLabel = "Audio output", onClick = output).padding(vertical = 2.dp),
                    color = Color.White.copy(alpha = .68f), fontSize = 12.sp, lineHeight = 16.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Spacer(Modifier.height(bottomPad))
            }
        }
    }
}

@Composable
private fun AppleDeckIcon(icon: ImageVector, label: String, selected: Boolean, click: () -> Unit) {
    IconButton(click, Modifier.size(44.dp)) {
        Box(Modifier.size(35.dp).clip(RoundedCornerShape(7.dp))
            .then(if (!selected) Modifier else Modifier
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(Color.White.copy(alpha = .62f), blendMode = BlendMode.SrcOut)
                }), contentAlignment = Alignment.Center) {
            Icon(icon, label, Modifier.size(26.dp), Color.White.copy(alpha = if (selected) 1f else .82f))
        }
    }
}

@Composable
internal fun AppleDeckVolume(accent: Color) {
    val context = LocalContext.current
    val audio = remember(context) { context.getSystemService(AudioManager::class.java) } ?: return
    val stream = AudioManager.STREAM_MUSIC
    val maximum = audio.getStreamMaxVolume(stream).coerceAtLeast(1)
    var level by remember(audio) { mutableFloatStateOf(audio.getStreamVolume(stream).toFloat() / maximum) }
    DisposableEffect(context, audio) {
        val observer = object : android.database.ContentObserver(android.os.Handler(android.os.Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { level = audio.getStreamVolume(stream).toFloat() / maximum }
        }
        context.contentResolver.registerContentObserver(android.provider.Settings.System.CONTENT_URI, true, observer)
        onDispose { context.contentResolver.unregisterContentObserver(observer) }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(ExhaleIcons.SpeakerLow, null, Modifier.size(20.dp), AppleLyricsTokens.secondary)
        ExhaleBar(level, accent, "Media volume", {
            level = it
            audio.setStreamVolume(stream, (maximum * it).roundToInt().coerceIn(0, maximum), 0)
        }, Modifier.weight(1f), volume = true)
        Icon(ExhaleIcons.SpeakerHigh, null, Modifier.size(20.dp), AppleLyricsTokens.secondary)
    }
}
