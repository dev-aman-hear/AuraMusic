package com.aman.auramusic.ui.applemusic

import android.content.Context
import android.graphics.drawable.BitmapDrawable
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.palette.graphics.Palette
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SpeakerGroup
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.zIndex
import kotlinx.coroutines.launch
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class PlayerSheetMode {
    PLAYER,
    LYRICS,
    QUEUE
}

internal data class ArtworkPaletteColors(
    val topBg: Color,
    val midBg: Color,
    val bottomBg: Color,
    val accent: Color,
    val glow: Color
)

private object ArtworkPaletteCache {
    private const val MAX_ENTRIES = 64
    private val cache = object : LinkedHashMap<String, ArtworkPaletteColors>(MAX_ENTRIES, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ArtworkPaletteColors>?): Boolean =
            size > MAX_ENTRIES
    }

    @Synchronized
    fun get(url: String): ArtworkPaletteColors? = cache[url]

    @Synchronized
    fun put(url: String, colors: ArtworkPaletteColors) {
        cache[url] = colors
    }
}

@Composable
internal fun rememberArtworkPalette(
    artworkUrl: String?,
    dynamicColorsEnabled: Boolean,
    isDarkTheme: Boolean
): ArtworkPaletteColors {
    val context = LocalContext.current
    val tokens = com.aman.auramusic.ui.theme.engine.ThemeProvider.tokens
    val fallback = remember(dynamicColorsEnabled, isDarkTheme, tokens.preset) {
        when {
            !dynamicColorsEnabled && !isDarkTheme -> ArtworkPaletteColors(
                topBg = tokens.playerGradientTop,
                midBg = tokens.playerBackground,
                bottomBg = tokens.playerGradientBottom,
                accent = tokens.accent,
                glow = tokens.accent.copy(alpha = 0.08f)
            )
            !dynamicColorsEnabled -> ArtworkPaletteColors(
                topBg = tokens.playerGradientTop,
                midBg = tokens.playerBackground,
                bottomBg = tokens.playerGradientBottom,
                accent = tokens.accent,
                glow = tokens.accent.copy(alpha = 0.14f)
            )
            else -> ArtworkPaletteColors(
                topBg = tokens.playerGradientTop,
                midBg = tokens.playerBackground,
                bottomBg = tokens.playerGradientBottom,
                accent = tokens.accentSecondary,
                glow = tokens.accentSecondary.copy(alpha = 0.24f)
            )
        }
    }

    var target by remember(fallback) { mutableStateOf(fallback) }

    LaunchedEffect(artworkUrl, dynamicColorsEnabled, isDarkTheme) {
        if (!dynamicColorsEnabled || artworkUrl.isNullOrBlank()) {
            target = fallback
            return@LaunchedEffect
        }
        val cached = ArtworkPaletteCache.get(artworkUrl)
        if (cached != null) {
            target = cached
            return@LaunchedEffect
        }
        val extracted = withContext(Dispatchers.IO) {
            runCatching {
                val request = ImageRequest.Builder(context)
                    .data(artworkUrl)
                    .size(96)
                    .allowHardware(false)
                    .build()
                val result = context.imageLoader.execute(request) as? SuccessResult ?: return@runCatching null
                val bitmap = (result.drawable as? BitmapDrawable)?.bitmap ?: return@runCatching null
                val palette = Palette.from(bitmap).maximumColorCount(8).generate()
                val dom = Color(palette.getDominantColor(fallback.topBg.toArgb()))
                val darkMuted = Color(palette.getDarkMutedColor(fallback.midBg.toArgb()))
                val darkVibrant = Color(palette.getDarkVibrantColor(fallback.bottomBg.toArgb()))
                val vibrant = Color(palette.getVibrantColor(fallback.accent.toArgb()))
                val lightVibrant = Color(palette.getLightVibrantColor(vibrant.toArgb()))
                fun darken(c: Color, factor: Float): Color =
                    Color(c.red * factor, c.green * factor, c.blue * factor, 1f)
                ArtworkPaletteColors(
                    topBg = darken(dom, 0.38f),
                    midBg = darken(darkMuted, 0.28f),
                    bottomBg = darken(darkVibrant, 0.20f),
                    accent = lightVibrant.copy(alpha = 0.95f),
                    glow = vibrant.copy(alpha = 0.28f)
                )
            }.getOrNull()
        }
        if (extracted != null) {
            ArtworkPaletteCache.put(artworkUrl, extracted)
            target = extracted
        } else {
            target = fallback
        }
    }

    val top by animateColorAsState(target.topBg, tween(650), label = "topBg")
    val mid by animateColorAsState(target.midBg, tween(650), label = "midBg")
    val bottom by animateColorAsState(target.bottomBg, tween(650), label = "bottomBg")
    val accent by animateColorAsState(target.accent, tween(650), label = "accent")
    val glow by animateColorAsState(target.glow, tween(650), label = "glow")
    return ArtworkPaletteColors(top, mid, bottom, accent, glow)
}

/**
 * Reusable Fullscreen Apple Music–style Player with integrated Lyrics & Queue pages.
 */
@Composable
fun AppleMusicPlayerSheet(
    track: AppleMusicTrackUi,
    mode: PlayerSheetMode,
    onModeChange: (PlayerSheetMode) -> Unit,
    onDismiss: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Float) -> Unit = {},
    isFavorite: Boolean = false,
    onToggleFavorite: () -> Unit = {},
    isShuffleEnabled: Boolean = false,
    isRepeatEnabled: Boolean = false,
    isRepeatOne: Boolean = false,
    onToggleShuffle: () -> Unit = {},
    onToggleRepeat: () -> Unit = {},
    lyricsLines: List<String> = emptyList(),
    lyricTimestampsMs: List<Long> = emptyList(),
    activeLyricsIndex: Int = -1,
    isLoadingLyrics: Boolean = false,
    onSeekToLyricMs: (Long) -> Unit = {},
    lyricBlurEnabled: Boolean = true,
    lyricSize: String = "Medium",
    queueSongs: List<AppleMusicTrackUi> = emptyList(),
    onQueueItemClick: (Int) -> Unit = {},
    onArtistClick: (String) -> Unit = {},
    onMoreClick: () -> Unit = {},
    dynamicColorsEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val sheetDragY = remember { Animatable(0f) }
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val dismissThresholdPx = with(density) { 120.dp.toPx() }
    val screenHeightPx = with(density) { LocalConfiguration.current.screenHeightDp.dp.toPx() }

    val dragModifier = Modifier.pointerInput(mode) {
        detectVerticalDragGestures(
            onDragEnd = {
                coroutineScope.launch {
                    if (sheetDragY.value > dismissThresholdPx) {
                        sheetDragY.animateTo(screenHeightPx, tween(180, easing = FastOutSlowInEasing))
                        onDismiss()
                    } else {
                        sheetDragY.animateTo(
                            0f,
                            spring(
                                dampingRatio = 0.85f,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                    }
                }
            },
            onDragCancel = {
                coroutineScope.launch {
                    sheetDragY.animateTo(0f, tween(180, easing = FastOutSlowInEasing))
                }
            },
            onVerticalDrag = { _, dragAmount ->
                coroutineScope.launch {
                    sheetDragY.snapTo((sheetDragY.value + dragAmount).coerceAtLeast(0f))
                }
            }
        )
    }

    val activeTokens = com.aman.auramusic.ui.theme.engine.ThemeProvider.tokens
    val activePreset = activeTokens.preset
    val isAppleSkin = activePreset == com.aman.auramusic.ui.theme.engine.ThemePreset.APPLE_MUSIC
    val isAtelierSkin = activePreset == com.aman.auramusic.ui.theme.engine.ThemePreset.AURA_DEFAULT
    val isEdgeToEdgeIos27 = isAppleSkin && mode == PlayerSheetMode.PLAYER
    val isDarkTheme = activeTokens.isDark
    val palette = rememberArtworkPalette(track.artworkUrl, dynamicColorsEnabled, isDarkTheme)
    val haptics = LocalHapticFeedback.current
    var showQualitySheet by remember { mutableStateOf(false) }
    var showOutputSheet by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                translationY = sheetDragY.value.coerceAtLeast(0f)
            }
            .then(if (mode == PlayerSheetMode.PLAYER) dragModifier else Modifier)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        palette.topBg,
                        palette.midBg,
                        palette.bottomBg
                    )
                )
            )
    ) {
        if (isEdgeToEdgeIos27) {
            AnimatedContent(
                targetState = track.artworkUrl to track.title,
                transitionSpec = { fadeIn(tween(320)) togetherWith fadeOut(tween(240)) },
                label = "ios27_artwork_morph"
            ) { (artUrl, _) ->
                SeamlessMirrorHeroBackdrop(
                    artworkUrl = artUrl,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        if (isAtelierSkin && mode == PlayerSheetMode.PLAYER) {
            com.aman.auramusic.ui.applemusic.atelier.AtelierTurntableFullscreenPlayer(
                track = track,
                ambientTint = palette.topBg,
                isFavorite = isFavorite,
                isShuffleEnabled = isShuffleEnabled,
                isRepeatEnabled = isRepeatEnabled,
                isRepeatOne = isRepeatOne,
                onDismiss = onDismiss,
                onTogglePlayPause = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onTogglePlayPause()
                },
                onPrevious = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onPrevious()
                },
                onNext = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onNext()
                },
                onSeek = onSeek,
                onToggleFavorite = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleFavorite()
                },
                onToggleShuffle = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleShuffle()
                },
                onToggleRepeat = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleRepeat()
                },
                onOpenLyrics = { onModeChange(PlayerSheetMode.LYRICS) },
                onOpenOutput = { showOutputSheet = true },
                onOpenQueue = { onModeChange(PlayerSheetMode.QUEUE) },
                onArtistClick = onArtistClick,
                onMoreClick = onMoreClick
            )
        } else if (activePreset == com.aman.auramusic.ui.theme.engine.ThemePreset.YOUTUBE_MUSIC && mode == PlayerSheetMode.PLAYER) {
            YouTubeMusicFullscreenPlayer(
                track = track,
                topTint = palette.topBg,
                bottomTint = palette.bottomBg,
                isFavorite = isFavorite,
                isShuffleEnabled = isShuffleEnabled,
                isRepeatEnabled = isRepeatEnabled,
                isRepeatOne = isRepeatOne,
                onDismiss = onDismiss,
                onTogglePlayPause = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onTogglePlayPause()
                },
                onPrevious = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onPrevious()
                },
                onNext = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onNext()
                },
                onSeek = onSeek,
                onToggleFavorite = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleFavorite()
                },
                onToggleShuffle = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleShuffle()
                },
                onToggleRepeat = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleRepeat()
                },
                onOpenLyrics = { onModeChange(PlayerSheetMode.LYRICS) },
                onOpenQueue = { onModeChange(PlayerSheetMode.QUEUE) },
                onArtistClick = onArtistClick,
                onMoreClick = onMoreClick
            )
        } else if (activePreset == com.aman.auramusic.ui.theme.engine.ThemePreset.SPOTIFY && mode == PlayerSheetMode.PLAYER) {
            SpotifyFullscreenPlayer(
                track = track,
                topTint = palette.topBg,
                lyricsLines = lyricsLines,
                activeLyricsIndex = activeLyricsIndex,
                isFavorite = isFavorite,
                isShuffleEnabled = isShuffleEnabled,
                isRepeatEnabled = isRepeatEnabled,
                isRepeatOne = isRepeatOne,
                onDismiss = onDismiss,
                onTogglePlayPause = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onTogglePlayPause()
                },
                onPrevious = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onPrevious()
                },
                onNext = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onNext()
                },
                onSeek = onSeek,
                onToggleFavorite = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleFavorite()
                },
                onToggleShuffle = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleShuffle()
                },
                onToggleRepeat = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleRepeat()
                },
                onOpenLyrics = { onModeChange(PlayerSheetMode.LYRICS) },
                onOpenOutput = { showOutputSheet = true },
                onOpenQueue = { onModeChange(PlayerSheetMode.QUEUE) },
                onArtistClick = onArtistClick,
                onMoreClick = onMoreClick
            )
        } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top drag-to-dismiss zone (also active in Lyrics & Queue modes)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (mode != PlayerSheetMode.PLAYER) dragModifier else Modifier)
                    .padding(top = 8.dp, bottom = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // iOS drag-down pill handle
                Box(
                    modifier = Modifier
                        .width(40.dp)
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.34f))
                        .clickable { onDismiss() }
                )
            }

            // Main content area: Player / Lyrics / Queue
            Box(modifier = Modifier.weight(1f)) {
                AnimatedContent(
                    targetState = mode,
                    transitionSpec = {
                        fadeIn(tween(220)) togetherWith fadeOut(tween(180))
                    },
                    label = "player_mode_transition"
                ) { currentMode ->
                    when (currentMode) {
                        PlayerSheetMode.PLAYER -> FullscreenPlayerContent(
                            track = track,
                            isFavorite = isFavorite,
                            onToggleFavorite = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleFavorite()
                            },
                            onArtistClick = onArtistClick,
                            onMoreClick = onMoreClick,
                            accentColor = palette.accent,
                            glowColor = palette.glow,
                            isDarkTheme = isDarkTheme
                        )
                        PlayerSheetMode.LYRICS -> SecondaryPlayerLayout(
                            track = track,
                            isFavorite = isFavorite,
                            onToggleFavorite = onToggleFavorite,
                            onMoreClick = onMoreClick
                        ) {
                            LyricsPageContent(
                                liveLines = lyricsLines,
                                lyricTimestampsMs = lyricTimestampsMs,
                                liveActiveIndex = activeLyricsIndex,
                                isLoadingLyrics = isLoadingLyrics,
                                onSeekToLyricMs = { ms ->
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSeekToLyricMs(ms)
                                },
                                lyricBlurEnabled = lyricBlurEnabled,
                                lyricSize = lyricSize
                            )
                        }
                        PlayerSheetMode.QUEUE -> SecondaryPlayerLayout(
                            track = track,
                            isFavorite = isFavorite,
                            onToggleFavorite = onToggleFavorite,
                            onMoreClick = onMoreClick
                        ) {
                            QueuePageContent(
                                isShuffleEnabled = isShuffleEnabled,
                                isRepeatEnabled = isRepeatEnabled,
                                isRepeatOne = isRepeatOne,
                                onToggleShuffle = onToggleShuffle,
                                onToggleRepeat = onToggleRepeat,
                                liveQueue = queueSongs,
                                onQueueItemClick = onQueueItemClick,
                                onMoreClick = onMoreClick
                            )
                        }
                    }
                }
            }

            // Unified Controls pinned at the exact same position across Artwork, Lyrics, and Queue
            PlayerControlsBlock(
                track = track,
                onSeek = onSeek,
                onPrevious = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onPrevious()
                },
                onTogglePlayPause = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onTogglePlayPause()
                },
                onNext = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onNext()
                },
                isShuffleEnabled = isShuffleEnabled,
                isRepeatEnabled = isRepeatEnabled,
                isRepeatOne = isRepeatOne,
                onToggleShuffle = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleShuffle()
                },
                onToggleRepeat = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleRepeat()
                },
                accentColor = palette.accent,
                isDarkTheme = isDarkTheme,
                onQualityClick = { showQualitySheet = !showQualitySheet },
                showQualityBadge = true,
                qualityBadgeLabel = track.qualityBadge
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Clean iOS 27 bottom icon row (Lyrics | Output | Queue)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp, top = 2.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val inactiveTint = if (isDarkTheme) AppleMusicTokens.TextSecondary else Color(0xFF5A5A60)
                GlassIconButton(
                    icon = Icons.Rounded.FormatQuote,
                    contentDescription = "Lyrics",
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onModeChange(
                            if (mode == PlayerSheetMode.LYRICS) PlayerSheetMode.PLAYER
                            else PlayerSheetMode.LYRICS
                        )
                    },
                    showGlassBackground = false,
                    size = 42.dp,
                    tint = if (mode == PlayerSheetMode.LYRICS) palette.accent else inactiveTint
                )

                GlassIconButton(
                    icon = Icons.Rounded.SpeakerGroup,
                    contentDescription = "Audio Output",
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showOutputSheet = true
                    },
                    showGlassBackground = false,
                    size = 42.dp,
                    tint = if (showOutputSheet) palette.accent else inactiveTint
                )

                GlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.QueueMusic,
                    contentDescription = "Queue",
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onModeChange(
                            if (mode == PlayerSheetMode.QUEUE) PlayerSheetMode.PLAYER
                            else PlayerSheetMode.QUEUE
                        )
                    },
                    showGlassBackground = false,
                    size = 42.dp,
                    tint = if (mode == PlayerSheetMode.QUEUE) palette.accent else inactiveTint
                )
            }
        }
        }

        if (showQualitySheet) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable(
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null,
                        onClick = { showQualitySheet = false }
                    ),
                contentAlignment = Alignment.Center
            ) {
                LiquidGlassSurface(
                    modifier = Modifier
                        .fillMaxWidth(0.78f)
                        .clickable(
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                            indication = null,
                            onClick = { showQualitySheet = false }
                        ),
                    shape = RoundedCornerShape(22.dp),
                    darkTint = true,
                    elevation = 18.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        androidx.compose.material3.Icon(
                            imageVector = Icons.Rounded.HighQuality,
                            contentDescription = null,
                            tint = AppleMusicTokens.TextPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (track.qualityBadge.equals("Lossless", ignoreCase = true) || track.qualityBadge.equals("Hi-Res", ignoreCase = true)) {
                                "Lossless Audio"
                            } else {
                                "Audio Quality • ${track.qualityBadge}"
                            },
                            color = AppleMusicTokens.TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = track.qualityDetail,
                            color = AppleMusicTokens.TextSecondary,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = track.title,
                            color = AppleMusicTokens.TextTertiary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        if (showOutputSheet) {
            val ctx = LocalContext.current
            val am = remember(ctx) { ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
            val outputs = remember(am, showOutputSheet) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                        .map { d ->
                            val label = when (d.type) {
                                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                                AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> d.productName?.toString()?.ifBlank { "Bluetooth Audio" } ?: "Bluetooth Audio"
                                AudioDeviceInfo.TYPE_WIRED_HEADSET,
                                AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "Wired Headphones"
                                AudioDeviceInfo.TYPE_USB_HEADSET,
                                AudioDeviceInfo.TYPE_USB_DEVICE -> "USB Audio"
                                else -> "Phone Speaker"
                            }
                            label
                        }
                        .distinct()
                        .ifEmpty { listOf("Phone Speaker") }
                } else listOf("Phone Speaker")
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable(
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null,
                        onClick = { showOutputSheet = false }
                    ),
                contentAlignment = Alignment.Center
            ) {
                LiquidGlassSurface(
                    modifier = Modifier.fillMaxWidth(0.78f),
                    shape = RoundedCornerShape(22.dp),
                    darkTint = true,
                    elevation = 18.dp
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Audio Output", color = AppleMusicTokens.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        outputs.forEach { device ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .clickable { showOutputSheet = false }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                androidx.compose.material3.Icon(Icons.Rounded.SpeakerGroup, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                                Text(device, color = AppleMusicTokens.TextPrimary, fontSize = 14.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FullscreenPlayerContent(
    track: AppleMusicTrackUi,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onArtistClick: (String) -> Unit,
    onMoreClick: () -> Unit,
    accentColor: Color = AppleMusicTokens.AccentPink,
    glowColor: Color = AppleMusicTokens.AccentPink.copy(alpha = 0.24f),
    isDarkTheme: Boolean = true
) {
    val artworkScale by animateFloatAsState(
        targetValue = if (track.isPlaying) 1.0f else 0.94f,
        animationSpec = tween(260),
        label = "artwork_scale"
    )

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
        Spacer(modifier = Modifier.height(4.dp))

        val isLandscape = androidx.compose.ui.platform.LocalConfiguration.current.orientation ==
            android.content.res.Configuration.ORIENTATION_LANDSCAPE
        val isIos27 = true
        val primaryText = if (isDarkTheme) AppleMusicTokens.TextPrimary else Color(0xFF111114)
        val secondaryText = if (isDarkTheme) AppleMusicTokens.TextSecondary else Color(0xFF55555C)

        if (isLandscape) {
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyArtworkPlaceholder(
                        modifier = Modifier
                            .fillMaxSize(0.86f)
                            .aspectRatio(1f)
                            .scale(artworkScale),
                        artworkUrl = track.artworkUrl,
                        cornerRadius = if (isIos27) 22.dp else 14.dp,
                        iconSize = 56.dp
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.Bottom
                ) {
                    TrackTitleFavoriteRow(
                        track = track,
                        isFavorite = isFavorite,
                        onToggleFavorite = onToggleFavorite,
                        onArtistClick = onArtistClick,
                        onMoreClick = onMoreClick,
                        primaryText = primaryText,
                        secondaryText = secondaryText,
                        accentColor = accentColor
                    )
                }
            }
        } else if (isIos27) {
            // PLAYER B – iOS 27: Full-bleed edge-to-edge top artwork dissolves into frosted lower controls
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom
            ) {
                Spacer(modifier = Modifier.weight(1f))
                TrackTitleFavoriteRow(
                    track = track,
                    isFavorite = isFavorite,
                    onToggleFavorite = onToggleFavorite,
                    onArtistClick = onArtistClick,
                    onMoreClick = onMoreClick,
                    primaryText = primaryText,
                    secondaryText = secondaryText,
                    accentColor = accentColor
                )
                Spacer(modifier = Modifier.height(10.dp))
            }
        } else {
            // PLAYER A – iOS 26: Centered large square artwork with rounded corners over gradient
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedContent(
                        targetState = track.artworkUrl to track.title,
                        transitionSpec = { fadeIn(tween(320)) togetherWith fadeOut(tween(240)) },
                        label = "ios26_artwork_morph"
                    ) { (artUrl, _) ->
                        EmptyArtworkPlaceholder(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .scale(artworkScale)
                                .shadow(
                                    elevation = if (track.isPlaying) 22.dp else 8.dp,
                                    shape = RoundedCornerShape(14.dp),
                                    ambientColor = Color.Black.copy(alpha = 0.42f),
                                    spotColor = Color.Black.copy(alpha = 0.50f)
                                ),
                            artworkUrl = artUrl,
                            cornerRadius = 14.dp,
                            iconSize = 72.dp
                        )
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
                TrackTitleFavoriteRow(
                    track = track,
                    isFavorite = isFavorite,
                    onToggleFavorite = onToggleFavorite,
                    onArtistClick = onArtistClick,
                    onMoreClick = onMoreClick,
                    primaryText = primaryText,
                    secondaryText = secondaryText,
                    accentColor = accentColor
                )
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
        }
    }
}

@Composable
private fun TrackTitleFavoriteRow(
    track: AppleMusicTrackUi,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onArtistClick: (String) -> Unit,
    onMoreClick: () -> Unit,
    primaryText: Color,
    secondaryText: Color,
    accentColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = track.title,
                color = primaryText,
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 25.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = track.artist,
                color = secondaryText,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clickable { onArtistClick(track.artist) }
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassIconButton(
                icon = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                contentDescription = "Favorite",
                onClick = onToggleFavorite,
                size = 34.dp,
                iconSize = 18.dp,
                tint = if (isFavorite) accentColor else primaryText
            )
            GlassIconButton(
                icon = Icons.Rounded.MoreHoriz,
                contentDescription = "More options",
                onClick = onMoreClick,
                size = 34.dp,
                iconSize = 18.dp,
                tint = primaryText
            )
        }
    }
}

/**
 * Reusable iOS 27 capsule-style glass scrubber / volume slider (grows when touched).
 */
@Composable
fun AppleMusicGlassSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var isDragging by remember { mutableStateOf(false) }
    val trackHeight by animateDpAsState(
        targetValue = if (isDragging) 10.dp else 6.dp,
        label = "slider_height"
    )
    val clamped = value.coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .height(26.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val fraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    onValueChange(fraction)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { isDragging = true },
                    onDragEnd = { isDragging = false },
                    onDragCancel = { isDragging = false },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val fraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                        onValueChange(fraction)
                    }
                )
            },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(trackHeight)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.22f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction = clamped)
                    .height(trackHeight)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = if (isDragging) 1f else 0.88f))
            )
        }
    }
}
/**
 * Reusable iOS 27 Compact Now Playing Header shared by Lyrics & Queue views.
 */
@Composable
private fun CompactNowPlayingHeader(
    track: AppleMusicTrackUi,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onMoreClick: () -> Unit
) {

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        EmptyArtworkPlaceholder(
            modifier = Modifier.size(48.dp),
            artworkUrl = track.artworkUrl,
            cornerRadius = 10.dp,
            iconSize = 22.dp
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                color = AppleMusicTokens.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = track.artist,
                color = AppleMusicTokens.TextSecondary,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        GlassIconButton(
            icon = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
            contentDescription = "Favorite",
            onClick = onToggleFavorite,
            size = 34.dp,
            iconSize = 19.dp,
            showGlassBackground = false,
            tint = if (isFavorite) AppleMusicTokens.AccentPink else AppleMusicTokens.TextSecondary
        )
        GlassIconButton(
            icon = Icons.Rounded.MoreHoriz,
            contentDescription = "More",
            onClick = onMoreClick,
            size = 34.dp,
            iconSize = 19.dp,
            showGlassBackground = false,
            tint = AppleMusicTokens.TextSecondary
        )
    }
}

/**
 * Single reusable iOS 27 Controls Block (Progress Bar + Transport Buttons + Volume Bar)
 * shared across Main Player, Lyrics, and Queue so button sizes and layout are identical.
 */
@Composable
private fun PlayerControlsBlock(
    track: AppleMusicTrackUi,
    onSeek: (Float) -> Unit,
    onPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    isShuffleEnabled: Boolean = false,
    isRepeatEnabled: Boolean = false,
    isRepeatOne: Boolean = false,
    onToggleShuffle: () -> Unit = {},
    onToggleRepeat: () -> Unit = {},
    accentColor: Color = AppleMusicTokens.AccentPink,
    isDarkTheme: Boolean = true,
    onQualityClick: () -> Unit = {},
    showQualityBadge: Boolean = false,
    qualityBadgeLabel: String = "Lossless"
) {
    val context = LocalContext.current
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    val maxVolume = remember(audioManager) {
        audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    }
    var volumePosition by remember(audioManager) {
        mutableFloatStateOf(
            audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume.toFloat()
        )
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        AppleMusicGlassSlider(
            value = track.progress,
            onValueChange = onSeek,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(4.dp))
        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = track.currentFormatted,
                color = AppleMusicTokens.TextTertiary,
                fontSize = 11.5.sp
            )
            if (showQualityBadge) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.White.copy(alpha = 0.12f))
                        .clickable { onQualityClick() }
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    androidx.compose.material3.Icon(
                        imageVector = Icons.Rounded.HighQuality,
                        contentDescription = "Audio Quality",
                        tint = AppleMusicTokens.TextPrimary,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = qualityBadgeLabel,
                        color = AppleMusicTokens.TextPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            Text(
                text = track.durationFormatted,
                color = AppleMusicTokens.TextTertiary,
                fontSize = 11.5.sp
            )
        }

        val primaryTint = if (isDarkTheme) AppleMusicTokens.TextPrimary else Color(0xFF111114)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassIconButton(
                icon = Icons.Rounded.FastRewind,
                contentDescription = "Previous",
                onClick = onPrevious,
                size = 56.dp,
                iconSize = 36.dp,
                showGlassBackground = false,
                tint = primaryTint
            )
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .clickable { onTogglePlayPause() },
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = track.isPlaying,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(150)) },
                    label = "play_pause_morph"
                ) { playing ->
                    androidx.compose.material3.Icon(
                        imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (playing) "Pause" else "Play",
                        tint = primaryTint,
                        modifier = Modifier.size(48.dp)
                    )
                }
            }
            GlassIconButton(
                icon = Icons.Rounded.FastForward,
                contentDescription = "Next",
                onClick = onNext,
                size = 56.dp,
                iconSize = 36.dp,
                showGlassBackground = false,
                tint = primaryTint
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            androidx.compose.material3.Icon(
                imageVector = Icons.AutoMirrored.Rounded.VolumeDown,
                contentDescription = "Volume Down",
                tint = AppleMusicTokens.TextTertiary,
                modifier = Modifier.size(17.dp)
            )
            AppleMusicGlassSlider(
                value = volumePosition,
                onValueChange = { fraction ->
                    volumePosition = fraction
                    val targetVol = (fraction * maxVolume).roundToInt().coerceIn(0, maxVolume)
                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                },
                modifier = Modifier.weight(1f)
            )
            androidx.compose.material3.Icon(
                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                contentDescription = "Volume Up",
                tint = AppleMusicTokens.TextTertiary,
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

/**
 * Unified layout shared by Lyrics and Queue: Compact Header + Scrollable Body + Unified Controls.
 */
@Composable
private fun SecondaryPlayerLayout(
    track: AppleMusicTrackUi,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onMoreClick: () -> Unit,
    content: @Composable BoxScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 4.dp)
    ) {
        CompactNowPlayingHeader(
            track = track,
            isFavorite = isFavorite,
            onToggleFavorite = onToggleFavorite,
            onMoreClick = onMoreClick
        )
        Spacer(modifier = Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            content = content
        )
    }
}

/**
 * iOS 27 Time-Synced Lyrics Body.
 */
@Composable
fun LyricsPageContent(
    liveLines: List<String> = emptyList(),
    lyricTimestampsMs: List<Long> = emptyList(),
    liveActiveIndex: Int = -1,
    isLoadingLyrics: Boolean = false,
    onSeekToLyricMs: (Long) -> Unit = {},
    lyricBlurEnabled: Boolean = true,
    lyricSize: String = "Medium",
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    var tappedLine by remember { mutableIntStateOf(-1) }
    val activeLine = if (liveActiveIndex >= 0) liveActiveIndex else tappedLine

    LaunchedEffect(activeLine) {
        if (activeLine >= 0 && activeLine < liveLines.size) {
            listState.animateScrollToItem((activeLine - 1).coerceAtLeast(0))
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        when {
            isLoadingLyrics && liveLines.isEmpty() -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(
                            color = AppleMusicTokens.AccentPink,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Loading lyrics...",
                            color = AppleMusicTokens.TextSecondary,
                            fontSize = 14.sp
                        )
                    }
                }
            }
            liveLines.isEmpty() -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No Lyrics Available",
                        color = AppleMusicTokens.TextSecondary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            else -> {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(22.dp)
                ) {
                    val (activeSp, inactiveSp) = when (lyricSize) {
                        "Small" -> 24.sp to 19.sp
                        "Large" -> 33.sp to 26.sp
                        else -> 28.sp to 23.sp
                    }
                    itemsIndexed(liveLines) { index, line ->
                        val isActive = index == activeLine
                        val distance = if (activeLine >= 0) abs(index - activeLine).coerceIn(0, 4) else 1
                        val blurDp = if (!isActive && lyricBlurEnabled) (distance * 1.35f).dp else 0.dp
                        val alpha = if (isActive) 1f else (0.44f - (distance * 0.05f)).coerceAtLeast(0.22f)
                        Text(
                            text = line,
                            color = Color.White.copy(alpha = alpha),
                            style = TextStyle(
                                fontSize = if (isActive) activeSp else inactiveSp,
                                lineHeight = if (isActive) activeSp * 1.22f else inactiveSp * 1.25f,
                                fontWeight = FontWeight.Bold,
                                shadow = if (isActive) {
                                    Shadow(
                                        color = Color.White.copy(alpha = 0.42f),
                                        blurRadius = 18f
                                    )
                                } else null
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (blurDp > 0.dp) Modifier.blur(blurDp) else Modifier)
                                .clickable(
                                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                    indication = null
                                ) {
                                    tappedLine = index
                                    lyricTimestampsMs.getOrNull(index)?.let { ts ->
                                        if (ts >= 0L) onSeekToLyricMs(ts)
                                    }
                                }
                        )
                    }
                }
            }
        }
    }
}

/**
 * iOS 27 Queue Body: 4 glass pills + Continue Playing draggable list.
 */
@Composable
fun QueuePageContent(
    isShuffleEnabled: Boolean = false,
    isRepeatEnabled: Boolean = false,
    isRepeatOne: Boolean = false,
    onToggleShuffle: () -> Unit = {},
    onToggleRepeat: () -> Unit = {},
    liveQueue: List<AppleMusicTrackUi> = emptyList(),
    onQueueItemClick: (Int) -> Unit = {},
    onMoreClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var autoplayActive by remember { mutableStateOf(true) }
    var historyActive by remember { mutableStateOf(false) }

    val queueItems = remember(liveQueue) {
        mutableStateListOf<AppleMusicTrackUi>().apply {
            if (liveQueue.isNotEmpty()) {
                addAll(liveQueue)
            } else {
                addAll(
                    listOf(
                        AppleMusicTrackUi("Midnight Echoes", "Luna"),
                        AppleMusicTrackUi("Last Days", "Phoebe Bridgers"),
                        AppleMusicTrackUi("See Out Loud", "Alvvays"),
                        AppleMusicTrackUi("Baby Don't Hurt Me", "Emma Hayes")
                    )
                )
            }
        }
    }

    var draggedIndex by remember { mutableStateOf<Int?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val haptic = LocalHapticFeedback.current
    val itemHeightPx = with(LocalDensity.current) { 64.dp.toPx() }

    Column(modifier = modifier.fillMaxSize()) {

        // 4 Liquid Glass Pill Toggles (matching iOS 27 reference)
        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            listOf(
                Triple(Icons.Rounded.Shuffle, "Shuffle", isShuffleEnabled) to onToggleShuffle,
                Triple(if (isRepeatOne) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat, "Repeat", isRepeatEnabled) to onToggleRepeat,
                Triple(Icons.Rounded.AllInclusive, "Autoplay", autoplayActive) to { autoplayActive = !autoplayActive },
                Triple(Icons.Rounded.History, "History", historyActive) to { historyActive = !historyActive }
            ).forEach { (triple, toggle) ->
                val (icon, label, active) = triple
                LiquidGlassSurface(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clickable { toggle() },
                    shape = RoundedCornerShape(20.dp),
                    darkTint = !active,
                    elevation = 0.dp
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        androidx.compose.material3.Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = if (active) Color.White else AppleMusicTokens.TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = "Continue Playing",
            color = AppleMusicTokens.TextPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "From Your Queue",
            color = AppleMusicTokens.TextSecondary,
            fontSize = 13.sp
        )

        Spacer(modifier = Modifier.height(12.dp))

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(
                items = queueItems,
                key = { idx, item -> "${idx}_${item.title}_${item.artist}" }
            ) { index, item ->
                val isDragging = draggedIndex == index
                val rowScale by animateFloatAsState(
                    targetValue = if (isDragging) 1.03f else 1f,
                    label = "queue_drag_scale"
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .zIndex(if (isDragging) 1f else 0f)
                        .graphicsLayer {
                            translationY = if (isDragging) dragOffsetY else 0f
                            scaleX = rowScale
                            scaleY = rowScale
                        }
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (isDragging) Color.White.copy(alpha = 0.14f) else Color.Transparent
                        )
                        .pointerInput(queueItems.size) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    draggedIndex = index
                                    dragOffsetY = 0f
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                },
                                onDragEnd = {
                                    draggedIndex = null
                                    dragOffsetY = 0f
                                },
                                onDragCancel = {
                                    draggedIndex = null
                                    dragOffsetY = 0f
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    val cur = draggedIndex ?: return@detectDragGesturesAfterLongPress
                                    dragOffsetY += dragAmount.y
                                    val stepsMoved = (dragOffsetY / itemHeightPx).toInt()
                                    if (stepsMoved != 0) {
                                        val target = (cur + stepsMoved).coerceIn(0, queueItems.lastIndex)
                                        if (target != cur) {
                                            val item = queueItems.removeAt(cur)
                                            queueItems.add(target, item)
                                            draggedIndex = target
                                            dragOffsetY -= (target - cur) * itemHeightPx
                                        }
                                    }
                                }
                            )
                        }
                        .clickable { onQueueItemClick(index) }
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    EmptyArtworkPlaceholder(
                        modifier = Modifier.size(46.dp),
                        artworkUrl = item.artworkUrl,
                        cornerRadius = 8.dp,
                        iconSize = 20.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            color = AppleMusicTokens.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = item.artist,
                            color = AppleMusicTokens.TextSecondary,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    androidx.compose.material3.Icon(
                        imageVector = Icons.Rounded.DragHandle,
                        contentDescription = "Reorder",
                        tint = if (isDragging) Color.White else AppleMusicTokens.TextTertiary,
                        modifier = Modifier
                            .size(24.dp)
                            .pointerInput(queueItems.size) {
                                detectDragGestures(
                                    onDragStart = {
                                        draggedIndex = index
                                        dragOffsetY = 0f
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    },
                                    onDragEnd = {
                                        draggedIndex = null
                                        dragOffsetY = 0f
                                    },
                                    onDragCancel = {
                                        draggedIndex = null
                                        dragOffsetY = 0f
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        val cur = draggedIndex ?: return@detectDragGestures
                                        dragOffsetY += dragAmount.y
                                        val stepsMoved = (dragOffsetY / itemHeightPx).toInt()
                                        if (stepsMoved != 0) {
                                            val target = (cur + stepsMoved).coerceIn(0, queueItems.lastIndex)
                                            if (target != cur) {
                                                val item = queueItems.removeAt(cur)
                                                queueItems.add(target, item)
                                                draggedIndex = target
                                                dragOffsetY -= (target - cur) * itemHeightPx
                                            }
                                        }
                                    }
                                )
                            }
                    )
                }
            }
        }
    }
}

@Composable
private fun YouTubeMusicFullscreenPlayer(
    track: AppleMusicTrackUi,
    topTint: Color,
    bottomTint: Color,
    isFavorite: Boolean,
    isShuffleEnabled: Boolean,
    isRepeatEnabled: Boolean,
    isRepeatOne: Boolean,
    onDismiss: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Float) -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenQueue: () -> Unit,
    onArtistClick: (String) -> Unit,
    onMoreClick: () -> Unit
) {
    val tokens = com.aman.auramusic.ui.theme.engine.ThemeProvider.tokens
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubProgress by remember { mutableFloatStateOf(track.progress) }
    val sliderValue = if (isScrubbing) scrubProgress else track.progress.coerceIn(0f, 1f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                if (tokens.isDark) {
                    Brush.verticalGradient(0f to topTint, 0.6f to topTint, 1f to bottomTint)
                } else {
                    Brush.verticalGradient(0f to tokens.playerGradientTop, 1f to tokens.playerBackground)
                }
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top Bar: Down Arrow | Song/Video Pill | More
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassIconButton(
                icon = Icons.Rounded.KeyboardArrowDown,
                contentDescription = "Minimize",
                onClick = onDismiss,
                size = 38.dp,
                iconSize = 26.dp,
                showGlassBackground = false
            )
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(tokens.elevatedSurface)
                    .padding(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(tokens.cardBackground)
                        .padding(horizontal = 14.dp, vertical = 5.dp)
                ) {
                    Text("Song", color = tokens.primaryText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onOpenLyrics() }
                        .padding(horizontal = 14.dp, vertical = 5.dp)
                ) {
                    Text("Lyrics", color = tokens.secondaryText, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }
            GlassIconButton(
                icon = Icons.Rounded.MoreHoriz,
                contentDescription = "More",
                onClick = onMoreClick,
                size = 38.dp,
                iconSize = 22.dp,
                showGlassBackground = false
            )
        }

        Spacer(modifier = Modifier.weight(0.5f))

        // Large Square Artwork (8.dp corners) with smooth playing/paused scale & elevation
        val ytmArtworkScale by animateFloatAsState(
            targetValue = if (track.isPlaying) 1.0f else 0.94f,
            animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
            label = "ytm_artwork_scale"
        )
        EmptyArtworkPlaceholder(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .scale(ytmArtworkScale)
                .shadow(
                    elevation = if (track.isPlaying) 18.dp else 8.dp,
                    shape = RoundedCornerShape(10.dp),
                    ambientColor = Color.Black.copy(alpha = 0.45f),
                    spotColor = Color.Black.copy(alpha = 0.55f)
                ),
            artworkUrl = track.artworkUrl,
            cornerRadius = 10.dp,
            iconSize = 84.dp
        )

        Spacer(modifier = Modifier.weight(0.6f))

        // Title + Artist + Favorite
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    color = tokens.primaryText,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = track.artist,
                    color = tokens.secondaryText,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable { onArtistClick(track.artist) }
                )
            }
            GlassIconButton(
                icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = "Favorite",
                onClick = onToggleFavorite,
                size = 42.dp,
                iconSize = 24.dp,
                tint = if (isFavorite) tokens.accent else tokens.primaryText,
                showGlassBackground = false
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // YTM Horizontally Scrollable Action Pill Strip (Save | Lyrics | Up Next | More)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                (if (isFavorite) "Saved" else "Save") to onToggleFavorite,
                "Lyrics" to onOpenLyrics,
                "Up Next" to onOpenQueue,
                "More" to onMoreClick
            ).forEach { (label, action) ->
                val isSavedPill = label == "Saved"
                Box(
                    modifier = Modifier
                        .height(34.dp)
                        .clip(CircleShape)
                        .background(if (isSavedPill) tokens.accent.copy(alpha = 0.20f) else tokens.elevatedSurface)
                        .border(
                            width = 0.8.dp,
                            color = if (isSavedPill) tokens.accent.copy(alpha = 0.55f) else tokens.cardBorder,
                            shape = CircleShape
                        )
                        .clickable(onClick = action)
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = if (isSavedPill) tokens.accent else tokens.primaryText,
                        fontSize = 13.sp,
                        fontWeight = if (isSavedPill) FontWeight.SemiBold else FontWeight.Medium
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Scrubber
        Slider(
            value = sliderValue,
            onValueChange = {
                isScrubbing = true
                scrubProgress = it
            },
            onValueChangeFinished = {
                isScrubbing = false
                onSeek(scrubProgress)
            },
            colors = SliderDefaults.colors(
                thumbColor = tokens.playbackPrimaryButton,
                activeTrackColor = tokens.progressActive,
                inactiveTrackColor = tokens.progressTrack
            ),
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(track.currentFormatted, color = tokens.secondaryText, fontSize = 12.sp)
            Text(track.durationFormatted, color = tokens.secondaryText, fontSize = 12.sp)
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Transport Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassIconButton(
                icon = Icons.Rounded.Shuffle,
                contentDescription = "Shuffle",
                onClick = onToggleShuffle,
                size = 42.dp,
                iconSize = 24.dp,
                tint = if (isShuffleEnabled) tokens.accent else tokens.secondaryText,
                showGlassBackground = false
            )
            GlassIconButton(
                icon = Icons.Rounded.SkipPrevious,
                contentDescription = "Previous",
                onClick = onPrevious,
                size = 50.dp,
                iconSize = 36.dp,
                tint = tokens.playbackControlTint,
                showGlassBackground = false
            )
            val ytmPlayScale by animateFloatAsState(
                targetValue = if (track.isPlaying) 1.0f else 0.95f,
                animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
                label = "ytm_play_scale"
            )
            Box(
                modifier = Modifier
                    .size(68.dp)
                    .scale(ytmPlayScale)
                    .clip(CircleShape)
                    .background(tokens.playbackPrimaryButton)
                    .clickable(onClick = onTogglePlayPause),
                contentAlignment = Alignment.Center
            ) {
                androidx.compose.material3.Icon(
                    imageVector = if (track.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (track.isPlaying) "Pause" else "Play",
                    tint = tokens.playbackPrimaryContent,
                    modifier = Modifier.size(34.dp)
                )
            }
            GlassIconButton(
                icon = Icons.Rounded.SkipNext,
                contentDescription = "Next",
                onClick = onNext,
                size = 50.dp,
                iconSize = 36.dp,
                tint = tokens.playbackControlTint,
                showGlassBackground = false
            )
            GlassIconButton(
                icon = if (isRepeatOne) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                contentDescription = "Repeat",
                onClick = onToggleRepeat,
                size = 42.dp,
                iconSize = 24.dp,
                tint = if (isRepeatEnabled || isRepeatOne) tokens.accent else tokens.secondaryText,
                showGlassBackground = false
            )
        }

        Spacer(modifier = Modifier.weight(0.4f))

        // Bottom YTM Tabs: UP NEXT | LYRICS
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 14.dp, top = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Text(
                text = "UP NEXT",
                color = tokens.secondaryText,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { onOpenQueue() }
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            )
            Text(
                text = "LYRICS",
                color = tokens.secondaryText,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { onOpenLyrics() }
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun SpotifyFullscreenPlayer(
    track: AppleMusicTrackUi,
    topTint: Color,
    lyricsLines: List<String>,
    activeLyricsIndex: Int,
    isFavorite: Boolean,
    isShuffleEnabled: Boolean,
    isRepeatEnabled: Boolean,
    isRepeatOne: Boolean,
    onDismiss: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Float) -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenOutput: () -> Unit,
    onOpenQueue: () -> Unit,
    onArtistClick: (String) -> Unit,
    onMoreClick: () -> Unit
) {
    val tokens = com.aman.auramusic.ui.theme.engine.ThemeProvider.tokens
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubProgress by remember { mutableFloatStateOf(track.progress) }
    val sliderValue = if (isScrubbing) scrubProgress else track.progress.coerceIn(0f, 1f)
    val activeLyricText = lyricsLines.getOrNull(activeLyricsIndex)?.takeIf { it.isNotBlank() }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        if (tokens.isDark) topTint.copy(alpha = 0.88f) else tokens.playerGradientTop,
                        tokens.playerBackground,
                        tokens.playerBackground
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        val viewportHeight = maxHeight
        val artSize = minOf(maxWidth - 48.dp, maxHeight * 0.44f, 360.dp)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = viewportHeight)
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top Header: Down Chevron | PLAYING FROM | More
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassIconButton(
                        icon = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Minimize",
                        onClick = onDismiss,
                        size = 38.dp,
                        iconSize = 26.dp,
                        showGlassBackground = false
                    )
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "PLAYING FROM",
                            color = tokens.secondaryText,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = track.album.ifBlank { "Aura Music" },
                            color = tokens.primaryText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    GlassIconButton(
                        icon = Icons.Rounded.MoreHoriz,
                        contentDescription = "More",
                        onClick = onMoreClick,
                        size = 38.dp,
                        iconSize = 22.dp,
                        showGlassBackground = false
                    )
                }

                // Artwork sized per Levyra SpotifyPlayerScene with smooth playing scale & depth
                val spotifyArtworkScale by animateFloatAsState(
                    targetValue = if (track.isPlaying) 1.0f else 0.94f,
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
                    label = "spotify_artwork_scale"
                )
                EmptyArtworkPlaceholder(
                    modifier = Modifier
                        .size(artSize)
                        .scale(spotifyArtworkScale)
                        .shadow(
                            elevation = if (track.isPlaying) 20.dp else 8.dp,
                            shape = RoundedCornerShape(10.dp),
                            ambientColor = Color.Black.copy(alpha = 0.45f),
                            spotColor = Color.Black.copy(alpha = 0.55f)
                        ),
                    artworkUrl = track.artworkUrl,
                    cornerRadius = 10.dp,
                    iconSize = 84.dp
                )

                if (activeLyricText != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(tokens.elevatedSurface.copy(alpha = 0.72f))
                            .border(0.8.dp, tokens.cardBorder, RoundedCornerShape(14.dp))
                            .clickable { onOpenLyrics() }
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = activeLyricText,
                            color = tokens.primaryText,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Column(modifier = Modifier.fillMaxWidth()) {
                    // Title + Artist & Favorite
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                color = tokens.primaryText,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = track.artist,
                                color = tokens.secondaryText,
                                fontSize = 15.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.clickable { onArtistClick(track.artist) }
                            )
                        }
                        GlassIconButton(
                            icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Favorite",
                            onClick = onToggleFavorite,
                            size = 42.dp,
                            iconSize = 24.dp,
                            tint = if (isFavorite) tokens.accent else tokens.primaryText,
                            showGlassBackground = false
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Slider(
                        value = sliderValue,
                        onValueChange = {
                            isScrubbing = true
                            scrubProgress = it
                        },
                        onValueChangeFinished = {
                            isScrubbing = false
                            onSeek(scrubProgress)
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = tokens.primaryText,
                            activeTrackColor = tokens.primaryText,
                            inactiveTrackColor = tokens.progressTrack
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(track.currentFormatted, color = tokens.secondaryText, fontSize = 12.sp)
                        Text(track.durationFormatted, color = tokens.secondaryText, fontSize = 12.sp)
                    }
                }

                // Transport Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(contentAlignment = Alignment.BottomCenter) {
                        GlassIconButton(
                            icon = Icons.Rounded.Shuffle,
                            contentDescription = "Shuffle",
                            onClick = onToggleShuffle,
                            size = 42.dp,
                            iconSize = 24.dp,
                            tint = if (isShuffleEnabled) tokens.accent else tokens.secondaryText,
                            showGlassBackground = false
                        )
                        if (isShuffleEnabled) {
                            Box(
                                modifier = Modifier
                                    .padding(bottom = 2.dp)
                                    .size(4.dp)
                                    .clip(CircleShape)
                                    .background(tokens.accent)
                            )
                        }
                    }
                    GlassIconButton(
                        icon = Icons.Rounded.SkipPrevious,
                        contentDescription = "Previous",
                        onClick = onPrevious,
                        size = 50.dp,
                        iconSize = 36.dp,
                        tint = tokens.playbackControlTint,
                        showGlassBackground = false
                    )
                    val spotifyPlayScale by animateFloatAsState(
                        targetValue = if (track.isPlaying) 1.0f else 0.95f,
                        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
                        label = "spotify_play_scale"
                    )
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .scale(spotifyPlayScale)
                            .clip(CircleShape)
                            .background(tokens.playbackPrimaryButton)
                            .clickable(onClick = onTogglePlayPause),
                        contentAlignment = Alignment.Center
                    ) {
                        androidx.compose.material3.Icon(
                            imageVector = if (track.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (track.isPlaying) "Pause" else "Play",
                            tint = tokens.playbackPrimaryContent,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    GlassIconButton(
                        icon = Icons.Rounded.SkipNext,
                        contentDescription = "Next",
                        onClick = onNext,
                        size = 50.dp,
                        iconSize = 36.dp,
                        tint = tokens.playbackControlTint,
                        showGlassBackground = false
                    )
                    Box(contentAlignment = Alignment.BottomCenter) {
                        GlassIconButton(
                            icon = if (isRepeatOne) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                            contentDescription = "Repeat",
                            onClick = onToggleRepeat,
                            size = 42.dp,
                            iconSize = 24.dp,
                            tint = if (isRepeatEnabled || isRepeatOne) tokens.accent else tokens.secondaryText,
                            showGlassBackground = false
                        )
                        if (isRepeatEnabled || isRepeatOne) {
                            Box(
                                modifier = Modifier
                                    .padding(bottom = 2.dp)
                                    .size(4.dp)
                                    .clip(CircleShape)
                                    .background(tokens.accent)
                            )
                        }
                    }
                }

                // Bottom Utility Row: Output | Lyrics | Queue
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp, top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassIconButton(
                        icon = Icons.Rounded.SpeakerGroup,
                        contentDescription = "Audio Output",
                        onClick = onOpenOutput,
                        size = 40.dp,
                        iconSize = 21.dp,
                        tint = tokens.secondaryText,
                        showGlassBackground = false
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        GlassIconButton(
                            icon = Icons.Rounded.FormatQuote,
                            contentDescription = "Lyrics",
                            onClick = onOpenLyrics,
                            size = 40.dp,
                            iconSize = 22.dp,
                            tint = tokens.secondaryText,
                            showGlassBackground = false
                        )
                        GlassIconButton(
                            icon = Icons.AutoMirrored.Rounded.QueueMusic,
                            contentDescription = "Queue",
                            onClick = onOpenQueue,
                            size = 40.dp,
                            iconSize = 22.dp,
                            tint = tokens.secondaryText,
                            showGlassBackground = false
                        )
                    }
                }
            }

            // Below-the-fold Spotify Lyrics Preview Card & About the Artist Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (lyricsLines.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(tokens.accent.copy(alpha = 0.22f))
                            .clickable { onOpenLyrics() }
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Lyrics",
                                color = tokens.primaryText,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Show more",
                                color = tokens.primaryText.copy(alpha = 0.8f),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        val previewStart = activeLyricsIndex.coerceAtLeast(0)
                        lyricsLines.drop(previewStart).take(4).forEach { line ->
                            if (line.isNotBlank()) {
                                Text(
                                    text = line,
                                    color = tokens.primaryText,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    lineHeight = 22.sp
                                )
                            }
                        }
                    }
                }

                if (track.artist.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(tokens.cardBackground)
                            .clickable { onArtistClick(track.artist) }
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "About the artist",
                                color = tokens.secondaryText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = track.artist,
                                color = tokens.primaryText,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .border(1.dp, tokens.divider, CircleShape)
                                .padding(horizontal = 14.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = "Explore",
                                color = tokens.primaryText,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}
