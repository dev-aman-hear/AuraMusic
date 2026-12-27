// Third-party adaptation; see NOTICE and LICENSE.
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.collectIsPressedAsState
import kotlin.math.roundToInt

@Composable
internal fun AppleMusicDeck(
    track: AppleMusicTrackUi, positionMs: Long, durationMs: Long, mode: PlayerSheetMode, changeMode: (PlayerSheetMode) -> Unit,
    dismiss: () -> Unit, play: () -> Unit, previous: () -> Unit, next: () -> Unit,
    seek: (Float) -> Unit, hasLyrics: Boolean, playhead: State<Long>?, animatedArt: Boolean, popupOpen: Boolean, square: Boolean, accent: Color, quality: () -> Unit, output: () -> Unit, drag: Modifier,
    favorite: Boolean, toggleFavorite: () -> Unit, artist: (String) -> Unit, more: () -> Unit,
    nextTitle: String?,
    lyrics: com.aman.auramusic.online.lyrics.model.SongLyrics? = null,
    blurWhenPopup: Boolean = true,
    hideFavoriteButton: Boolean = false,
    onMoreButtonAnchor: ((Offset) -> Unit)? = null,
    secondary: @Composable (PlayerSheetMode, (Boolean) -> Unit) -> Unit
) {
    val studio = LocalPlayerStudio.current
    val squared by animateFloatAsState(if (square) 1f else 0f, tween(400), label = "artwork-style")
    val panel = mode != PlayerSheetMode.PLAYER
    val foreground = rememberIsForeground()
    val motion = animatedArt && android.animation.ValueAnimator.areAnimatorsEnabled()
    val drift = rememberCoverDrift(track.isPlaying && foreground && motion, !panel && !square && !popupOpen && studio.flag("drift",true))
    val scale = animateFloatAsState(
        if (track.isPlaying || !square || !studio.flag("zoom",true)) 1f else .729f,
        spring(dampingRatio = if (track.isPlaying || !square) .6f else .95f, stiffness = 160f),
        label = "square-cover-scale")
    val pauseDepth = animateFloatAsState(if (!square && !track.isPlaying) 1f else 0f,
        spring(dampingRatio = .86f, stiffness = 170f), label = "hero-pause-depth")
    val activeOutput = rememberAppleOutput()
    val outputName = activeOutput.label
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
    val deviceDensity = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth > maxHeight && maxWidth >= 520.dp
        val refW = if (wide) 852f else 393f
        val refH = if (wide) 393f else 852f
        val viewportScale = minOf(maxWidth.value / refW, maxHeight.value / refH).coerceAtLeast(0.1f)
        val scaledDensity = remember(deviceDensity, viewportScale) {
            Density(deviceDensity.density * viewportScale, deviceDensity.fontScale)
        }
        CompositionLocalProvider(LocalDensity provides scaledDensity) {
    BoxWithConstraints(Modifier.fillMaxSize().then(controlsGesture).then(if (popupOpen && blurWhenPopup) Modifier.blur(12.dp) else Modifier).windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))) {
        val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val controlsBottomInset = if (wide) 0.dp else navBottom
        val handleStripTop = statusTop + 16.dp
        val handlePillOffsetTop = 12.dp
        val handleInsetTop = handleStripTop + handlePillOffsetTop
        val handleStripHeight = 41.dp
        val squarePaneTop = statusTop + handleStripHeight
        val pageHeaderTop = statusTop + if (!square) 51.dp else 24.dp
        val gutter = if (maxWidth < 370.dp || wide) 20.dp else 32.dp
        val headerGutter = if (wide) 20.dp else 30.dp
        val compact = maxHeight < 680.dp || wide
        val pane = if (wide) maxWidth * 0.48f else maxWidth
        val pageWidth = lerp(pane, maxWidth, immersive)
        val hide = reading && panel && !wide
        val bottomPad = if (wide) 0.dp else (31.dp - navBottom).coerceAtLeast(4.dp)
        val showNext = studio.flag("next") && nextTitle != null
        val showVolume = studio.flag("volume", true)
        val showDevice = !wide && studio.flag("device", true)
        val hasInlineLyrics = remember(mode, panel, lyrics, studio.flag("player.lyricStrip", true)) {
            mode == PlayerSheetMode.PLAYER && !panel && studio.flag("player.lyricStrip", true) &&
                lyrics?.lines?.any { it.lineText.isNotBlank() && it.startMs >= 0L } == true
        }
        val baseScrubberHeight = 50.dp
        val basePlayTouch = if (compact) 76.dp else 92.dp
        val baseGapScrubberToTransport = if (compact) 10.dp else 16.dp
        val baseGapTransportToVolume = if (compact) 12.dp else 23.dp
        val baseVolumeHeight = 32.dp
        val baseGapVolumeToActions = if (compact) 4.dp else 12.dp
        val actionsRowHeight = 44.dp
        val actionsBottomPad = if (wide) bottomPad else 2.dp
        val outputLabelHeight = if (wide) 0.dp else 20.dp
        val lockedControlsHeight = baseScrubberHeight +
            baseGapScrubberToTransport +
            basePlayTouch +
            baseGapTransportToVolume +
            baseVolumeHeight +
            baseGapVolumeToActions +
            actionsRowHeight +
            actionsBottomPad +
            outputLabelHeight +
            bottomPad
        val controlsHeight = lockedControlsHeight
        val lyricStripReserve = if (!hasInlineLyrics) 0.dp else if (studio.flag("player.lyricNext", false)) 46.dp else 26.dp
        val nextReserve = if (showNext) 20.dp else 0.dp
        val freedSpace = (if (!showVolume) baseVolumeHeight else 0.dp) +
            (if (!showDevice) outputLabelHeight + actionsBottomPad else 0.dp)
        val extraNeeded = (lyricStripReserve + nextReserve - freedSpace).coerceAtLeast(0.dp)
        val unusedHiddenSlot = (freedSpace - (lyricStripReserve + nextReserve)).coerceAtLeast(0.dp)
        val s2tAbsorb = minOf(extraNeeded, (baseGapScrubberToTransport - 4.dp).coerceAtLeast(0.dp))
        val remAfterS2t = (extraNeeded - s2tAbsorb).coerceAtLeast(0.dp)
        val t2vAbsorb = minOf(remAfterS2t, (baseGapTransportToVolume - 6.dp).coerceAtLeast(0.dp))
        val remAfterT2v = (remAfterS2t - t2vAbsorb).coerceAtLeast(0.dp)
        val v2aAbsorb = minOf(remAfterT2v, (baseGapVolumeToActions - 2.dp).coerceAtLeast(0.dp))
        val remAfterV2a = (remAfterT2v - v2aAbsorb).coerceAtLeast(0.dp)
        val playTouchAbsorb = minOf(remAfterV2a, (basePlayTouch - if (compact) 62.dp else 72.dp).coerceAtLeast(0.dp))
        val gapScrubberToTransport = baseGapScrubberToTransport - s2tAbsorb
        val gapTransportToVolume = baseGapTransportToVolume - t2vAbsorb
        val gapVolumeToActions = baseGapVolumeToActions - v2aAbsorb
        val playTouch = basePlayTouch - playTouchAbsorb
        val space by animateDpAsState(if (hide || wide) 0.dp else lockedControlsHeight, tween(260), label = "reader-space")
        val usableHeight = (maxHeight - controlsBottomInset).coerceAtLeast(120.dp)
        val heroHeight = if (wide) maxHeight else (usableHeight - lockedControlsHeight).coerceAtLeast(120.dp)
        val header = pageHeaderTop + 76.dp
        val textHeight = 52.dp
        val creditsBottomPad = 16.dp
        val heroCreditsTopPad = 8.dp
        val heroOverlap = pane * (33f / 393f)
        val fullBleedHeight = minOf(
            pane * (524f / 393f),
            (heroHeight - heroCreditsTopPad - textHeight - creditsBottomPad + heroOverlap).coerceAtLeast(1.dp)
        )
        val creditsTop = (heroHeight - creditsBottomPad - textHeight).coerceAtLeast(0.dp)
        val squarePaneAvail = (creditsTop - squarePaneTop).coerceAtLeast(1.dp)
        val squareBaseEdge = minOf(pane - gutter * 2, squarePaneAvail).coerceAtLeast(1.dp)
        val edge = squareBaseEdge * (studio.get("scale", 100) / 100f)
        val squareArtTop = squarePaneTop + (squarePaneAvail - edge) / 2
        val width = lerp(lerp(pane, edge, squared), 60.dp, progress)
        val height = lerp(lerp(fullBleedHeight, edge, squared), 60.dp, progress)
        val left = lerp((pane - edge) / 2 * squared, headerGutter, progress)
        val artTop = lerp(squareArtTop * squared, pageHeaderTop, progress)
        val radius = lerp(studio.get("radius", 12).dp * squared, 7.dp, progress)
        val dissolve = (1f - progress) * (1f - squared)
        val textX = lerp(gutter, headerGutter + 72.dp, progress)
        val textY = lerp(creditsTop, pageHeaderTop, progress)
        val isExtendedCard = square && !panel && studio.get("shape") == 0 && studio.get("cardStyle") == 1
        Box(Modifier.fillMaxSize()) {
            if (isExtendedCard) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.White.copy(alpha = 0.14f),
                                0.45f to Color.White.copy(alpha = 0.05f),
                                1f to Color.Black.copy(alpha = 0.22f)
                            )
                        )
                )
            }
            if (!wide && dissolve > 0f) {
                Box(Modifier.fillMaxSize().alpha(dissolve).background(Brush.verticalGradient(
                    0f to Color.Transparent, .67f to Color.Black.copy(alpha = .44f), 1f to Color.Black.copy(alpha = .16f))))
            }
            val artClipShape = if (square && !panel) studioShape(studio, radius) else RoundedCornerShape(radius)
            val artShadowShape = if (square && !panel && studio.get("shape") == 2) CircleShape else artClipShape
            Box(Modifier.offset(left, artTop).size(width, height)
                .graphicsLayer {
                    scaleX = 1f + (scale.value - 1f) * (1f - progress)
                    scaleY = scaleX
                }
                .shadow((if (studio.flag("shadow",true)) studio.get("elevation",14).dp else 0.dp) * squared * (1f - progress),
                    artShadowShape, clip = false)
                .clip(artClipShape)
                .studioRotation(studio, track.isPlaying && foreground && square && !panel)
                .then(
                    if (isExtendedCard) {
                        Modifier.border(
                            0.85.dp,
                            Brush.linearGradient(
                                listOf(Color.White.copy(alpha = 0.42f), Color.White.copy(alpha = 0.08f), Color.White.copy(alpha = 0.28f))
                            ),
                            RoundedCornerShape(radius)
                        )
                    } else Modifier
                )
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
                    enabled = motion && !panel && !popupOpen,
                    playing = track.isPlaying)
                if (square && !panel && studio.get("shape") == 1) VinylOverlay()
                Box(Modifier.fillMaxSize().graphicsLayer {
                    alpha = pauseDepth.value.coerceIn(0f, 1f) * dissolve
                }.background(Color.Black.copy(alpha = COVER_PAUSE_DIM)))
                Box(Modifier.fillMaxSize().alpha(dissolve).background(Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = .32f), .34f to Color.Transparent,
                    .64f to Color.Black.copy(alpha = .14f), 1f to Color.Black.copy(alpha = .86f))))
            }
            Box(Modifier.fillMaxWidth().height(handleInsetTop + 20.dp).then(if (panel) drag else Modifier)
                .then(
                    if (!square && !panel && dissolve > 0f) {
                        Modifier.background(
                            Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = 0.28f * dissolve),
                                1f to Color.Transparent
                            )
                        )
                    } else Modifier
                )
                .clickable(onClickLabel = "Minimize player", onClick = dismiss)
                .padding(top = handleInsetTop), contentAlignment = Alignment.TopCenter) {
                Box(Modifier.size(54.dp, 5.dp).clip(RoundedCornerShape(2.5.dp)).background(Color.White.copy(alpha = .30f)))
            }
            val titleSize = 20.sp
            val titleSpacing = (-0.35).sp
            val artistSize = 20.sp
            val artistAlpha = 0.55f
            Row(Modifier.offset(textX, textY).width((pageWidth - textX - lerp(gutter, headerGutter, progress)).coerceAtLeast(1.dp)).height(textHeight),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).then(if (lyricsPage && reading) Modifier.clickable { reading = false } else Modifier)) {
                    Text(track.title, Modifier.basicMarquee(), maxLines = 1, color = Color.White,
                        fontWeight = FontWeight.SemiBold, fontSize = titleSize, lineHeight = 24.sp, letterSpacing = titleSpacing)
                    Text(track.artist, Modifier.clickable { artist(track.artist) }.basicMarquee(), maxLines = 1,
                        color = Color.White.copy(alpha = artistAlpha), fontWeight = FontWeight.Medium, fontSize = artistSize, lineHeight = 24.sp)
                }
                Spacer(Modifier.width(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val favScale by animateFloatAsState(
                        targetValue = if (favorite) 1.08f else 1f,
                        animationSpec = spring(dampingRatio = 0.45f, stiffness = 420f),
                        label = "aura-music-fav-pop"
                    )
                    val favVisibility by animateFloatAsState(
                        targetValue = if (hideFavoriteButton) 0f else 1f,
                        animationSpec = tween(140),
                        label = "aura-music-fav-visibility"
                    )
                    AuraMusicPlayerCircleButton(
                        onClick = { if (!hideFavoriteButton) toggleFavorite() },
                        active = favorite,
                        contentDescription = if (favorite) "Remove favorite" else "Favorite",
                        modifier = Modifier.graphicsLayer {
                            scaleX = favScale
                            scaleY = favScale
                            alpha = favVisibility
                        }
                    ) {
                        Crossfade(targetState = favorite, animationSpec = tween(160), label = "aura-music-star") { isFav ->
                            Icon(
                                imageVector = if (isFav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                contentDescription = null,
                                tint = if (isFav) Color.White else Color.White.copy(alpha = 0.74f),
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                    if (onMoreButtonAnchor != null) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .onGloballyPositioned { coords ->
                                    val pos = coords.positionInWindow()
                                    onMoreButtonAnchor(Offset(pos.x + coords.size.width, pos.y))
                                }
                        )
                    } else {
                        AuraMusicPlayerCircleButton(
                            onClick = more,
                            active = false,
                            contentDescription = "More"
                        ) {
                            Icon(
                                imageVector = AuraMusicIcons.Ellipsis,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.74f),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }
        }
        if (panel || progress > 0f) {
            Box(Modifier.width(pageWidth).fillMaxHeight()
                .padding(top = header, bottom = space + controlsBottomInset)
                .alpha(((progress - .45f) / .55f).coerceIn(0f, 1f))) {
                Crossfade(mode, animationSpec = tween(200), label = "auxiliary-page") { page ->
                    if (page != PlayerSheetMode.PLAYER) secondary(page) { if (mode == page) reading = it }
                }
            }
        }
        if (immersive < 1f) Column(Modifier.alpha(1f - immersive).align(if (wide) Alignment.CenterEnd else Alignment.BottomCenter)
            .width(if (wide) maxWidth - pane else maxWidth)
            .padding(bottom = controlsBottomInset)
            .offset(x = if (wide) maxWidth * immersive else 0.dp, y = if (wide) 0.dp else controlsHeight - space)
            .then(if (wide) Modifier.heightIn(max = controlsHeight) else Modifier.height(controlsHeight))
            .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.fillMaxWidth().padding(horizontal = gutter), horizontalAlignment = Alignment.CenterHorizontally) {
                if (hasInlineLyrics) {
                    Box(Modifier.fillMaxWidth().height(lyricStripReserve).offset(y = 4.dp), contentAlignment = Alignment.BottomCenter) {
                        FullscreenPlayerLyricStrip(
                            lyrics = lyrics,
                            positionMs = playhead?.value ?: positionMs,
                            showNextLine = studio.flag("player.lyricNext", false),
                            smoothTransition = studio.flag("player.lyricFade", true),
                            onClick = { changeMode(PlayerSheetMode.LYRICS) }
                        )
                    }
                }
                AuraMusicScrubber(track, positionMs, durationMs, seek, accent, quality, playhead)
                Spacer(Modifier.height(gapScrubberToTransport))
                AppleMusicTransport(track.isPlaying, track.isBuffering, compact, previous, play, next, playTouchOverride = playTouch)
                if (showVolume) {
                    Spacer(Modifier.height(gapTransportToVolume))
                    AppleDeckVolume(accent)
                } else {
                    Spacer(Modifier.height(gapTransportToVolume))
                }
                if (showNext) {
                    Text(
                        "Up next · " + nextTitle.orEmpty(),
                        Modifier.height(20.dp).offset(y = if (showVolume) (-3).dp else 0.dp).clickable { changeMode(PlayerSheetMode.QUEUE) },
                        color = Color.White.copy(alpha = .8f),
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
                if (unusedHiddenSlot > 0.dp) {
                    Spacer(Modifier.height(unusedHiddenSlot))
                }
            }
            BoxWithConstraints(
                Modifier.fillMaxWidth()
                    .padding(horizontal = if (wide) gutter else 16.dp)
                    .padding(top = gapVolumeToActions, bottom = if (showDevice) 2.dp else bottomPad)
                    .height(actionsRowHeight)
            ) {
                val compactInset = ((maxWidth - 44.dp * 2 - 129.dp) / 4).coerceAtLeast(0.dp)
                Box(
                    Modifier.fillMaxSize().padding(horizontal = if (wide) 0.dp else compactInset),
                    contentAlignment = Alignment.Center
                ) {
                    Box(Modifier.align(Alignment.CenterStart)) {
                        AppleDeckIcon(AuraMusicIcons.LyricsQuote, "Lyrics", mode == PlayerSheetMode.LYRICS) {
                            changeMode(if (mode == PlayerSheetMode.LYRICS) PlayerSheetMode.PLAYER else PlayerSheetMode.LYRICS)
                        }
                    }
                    Box(Modifier.width(64.dp).height(44.dp), contentAlignment = Alignment.Center) {
                        AuraMusicOutput(activeOutput, output)
                    }
                    Box(Modifier.align(Alignment.CenterEnd)) {
                        AppleDeckIcon(AuraMusicIcons.Queue, "Queue", mode == PlayerSheetMode.QUEUE) {
                            changeMode(if (mode == PlayerSheetMode.QUEUE) PlayerSheetMode.PLAYER else PlayerSheetMode.QUEUE)
                        }
                    }
                }
            }
            if (showDevice) {
                Text(outputName, Modifier.fillMaxWidth().padding(horizontal = 48.dp)
                    .height(outputLabelHeight)
                    .clickable(onClickLabel = "Audio output", onClick = output)
                    .padding(vertical = 2.dp),
                    color = Color.White.copy(alpha = .68f), fontSize = 12.sp, lineHeight = 16.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                if (bottomPad > 0.dp) Spacer(Modifier.height(bottomPad))
            }
        }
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
private fun AuraMusicPlayerCircleButton(
    onClick: () -> Unit,
    active: Boolean,
    contentDescription: String,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.86f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 600f),
        label = "aura-music-btn-press"
    )
    Box(
        modifier = modifier
            .size(46.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = androidx.compose.ui.semantics.Role.Button,
                onClickLabel = contentDescription,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center,
        content = content
    )
}

@Composable
private fun FullscreenPlayerLyricStrip(
    lyrics: com.aman.auramusic.online.lyrics.model.SongLyrics?,
    positionMs: Long,
    showNextLine: Boolean,
    smoothTransition: Boolean,
    onClick: () -> Unit
) {
    val lines = remember(lyrics) {
        lyrics?.lines.orEmpty().filter { it.lineText.isNotBlank() && it.startMs >= 0L }
    }
    if (lines.isEmpty()) return
    val activeIndex = remember(lines, positionMs) {
        var idx = -1
        for (i in lines.indices) {
            if (lines[i].startMs <= positionMs + 140L) idx = i else break
        }
        if (idx < 0) 0 else idx
    }
    val activeLine = lines[activeIndex]
    val currentText = activeLine.lineText
    val nextText = if (showNextLine && activeIndex + 1 < lines.size) lines[activeIndex + 1].lineText else null
    val lyricAlign = LocalPlayerStudio.current.get("player.lyricAlign", 1).coerceIn(0, 2)
    val columnAlign = when (lyricAlign) {
        0 -> Alignment.Start
        2 -> Alignment.End
        else -> Alignment.CenterHorizontally
    }
    val textAlign = when (lyricAlign) {
        0 -> androidx.compose.ui.text.style.TextAlign.Start
        2 -> androidx.compose.ui.text.style.TextAlign.End
        else -> androidx.compose.ui.text.style.TextAlign.Center
    }
    val contentAlign = when (lyricAlign) {
        0 -> Alignment.CenterStart
        2 -> Alignment.CenterEnd
        else -> Alignment.Center
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        horizontalAlignment = columnAlign,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        if (activeLine.words.isNotEmpty()) {
            Text(
                text = buildWordSweepText(
                    line = activeLine,
                    positionMs = positionMs,
                    activeColor = Color.White,
                    dimColor = Color.White.copy(alpha = 0.45f)
                ),
                fontSize = 15.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                textAlign = textAlign,
                modifier = Modifier.fillMaxWidth()
            )
        } else if (smoothTransition) {
            androidx.compose.animation.AnimatedContent(
                targetState = currentText,
                contentAlignment = contentAlign,
                transitionSpec = {
                    ((androidx.compose.animation.slideInVertically(tween(240)) { it / 2 } +
                        androidx.compose.animation.fadeIn(tween(220))) togetherWith
                        (androidx.compose.animation.slideOutVertically(tween(200)) { -it / 2 } +
                            androidx.compose.animation.fadeOut(tween(180))))
                        .using(androidx.compose.animation.SizeTransform(clip = false))
                },
                label = "fullscreen-lyric-line",
                modifier = Modifier.fillMaxWidth()
            ) { line ->
                Text(
                    text = line,
                    color = Color.White.copy(alpha = 0.94f),
                    fontSize = 15.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    textAlign = textAlign,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
            Text(
                text = currentText,
                color = Color.White.copy(alpha = 0.94f),
                fontSize = 15.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                textAlign = textAlign,
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (!nextText.isNullOrBlank()) {
            Text(
                text = nextText,
                color = Color.White.copy(alpha = 0.48f),
                fontSize = 12.5.sp,
                lineHeight = 16.sp,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                textAlign = textAlign,
                modifier = Modifier.fillMaxWidth()
            )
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
        Icon(AuraMusicIcons.SpeakerLow, null, Modifier.size(20.dp), AppleLyricsTokens.secondary)
        AuraMusicBar(level, accent, "Media volume", {
            level = it
            audio.setStreamVolume(stream, (maximum * it).roundToInt().coerceIn(0, maximum), 0)
        }, Modifier.weight(1f), volume = true)
        Icon(AuraMusicIcons.SpeakerHigh, null, Modifier.size(20.dp), AppleLyricsTokens.secondary)
    }
}
