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

import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import com.aman.auramusic.ui.applemusic.PlayerSheetMode
import com.aman.auramusic.ui.applemusic.LyricLine
import com.aman.auramusic.ui.applemusic.appleLines
import com.aman.auramusic.online.lyrics.model.SongLyrics

internal enum class SpotifyRepeat { Off, All, One }

private fun formatSeekbarMillis(ms: Long): String {
    val seconds = ms.coerceAtLeast(0L) / 1000
    return (seconds / 60).toString() + ":" + (seconds % 60).toString().padStart(2, '0')
}

@Composable
internal fun SpotifyPlayerScene(
    track: AppleMusicTrackUi, page: PlayerSheetMode, change: (PlayerSheetMode) -> Unit,
    position: Long, duration: Long, lyrics: SongLyrics?, active: Int, loading: Boolean, dynamic: Boolean,
    favorite: Boolean, shuffle: Boolean, repeat: Boolean, one: Boolean, queue: List<AppleMusicTrackUi>,
    close: () -> Unit, toggle: () -> Unit, previous: () -> Unit, next: () -> Unit, seek: (Float) -> Unit,
    favoriteClick: () -> Unit, shuffleClick: () -> Unit, repeatClick: () -> Unit,
    seekLine: (Long) -> Unit, queueClick: (Int) -> Unit, move: (Int, Int) -> Unit,
    artist: (String) -> Unit, more: () -> Unit, output: () -> Unit, quality: () -> Unit, drag: Modifier
) = SpotifyFrame {
    val palette = rememberArtworkPalette(track.artworkUrl, dynamic, true)
    val seed = if (dynamic) palette.accent else Color(0xFF425565)
    val tone by animateColorAsState(SpotifyDesign.heroSurface(seed), tween(420), label = "spotify-hero")
    val lyricTone by animateColorAsState(SpotifyDesign.lyricsSurface(seed), tween(420), label = "spotify-lyrics")
    val lines = remember(lyrics, duration) { lyrics?.appleLines(duration).orEmpty() }
    val synced = lyrics?.isSynced == true
    val field = Brush.verticalGradient(0f to tone, 0.62f to lerp(tone, SpotifyDesign.base, 0.55f), 1f to lerp(tone, SpotifyDesign.base, 0.8f))
    val scroll = rememberScrollState()
    AnimatedContent(page, transitionSpec = {
        (slideInVertically(tween(260)) { it / 8 } + fadeIn(tween(220))) togetherWith fadeOut(tween(160))
    }, label = "spotify-page") { mode ->
        when (mode) {
            PlayerSheetMode.LYRICS -> SpotifyLyricsScreen(track, lines, synced, loading, active, lyricTone,
                position, 0, duration, track.isPlaying, track.isBuffering, false, { false },
                android.animation.ValueAnimator.areAnimatorsEnabled(),
                SpotifyLyricsActions({ _, line -> if (synced) seekLine(line.startMs) }, seek, toggle, null, more,
                    { change(PlayerSheetMode.PLAYER) }))
            PlayerSheetMode.QUEUE -> SpotifyQueue(track, queue, queueClick, move) { change(PlayerSheetMode.PLAYER) }
            PlayerSheetMode.PLAYER -> BoxWithConstraints(Modifier.fillMaxSize().background(field)
                .statusBarsPadding().navigationBarsPadding().displayCutoutPadding()) {
                val gutter = 24.dp
                val wide = maxWidth >= 580.dp && maxWidth > maxHeight
                val artSize = if (wide) minOf(maxWidth * 0.42f, maxHeight - 76.dp).coerceAtLeast(80.dp)
                    else minOf(maxWidth - gutter * 2, maxHeight * 0.46f, 520.dp).coerceAtLeast(60.dp)
                val viewport = maxHeight
                val openLyrics = { change(PlayerSheetMode.LYRICS) }
                val cover: @Composable () -> Unit = {
                    Box(Modifier.padding(horizontal = gutter, vertical = 8.dp), contentAlignment = Alignment.Center) {
                        Crossfade(track.artworkUrl, Modifier.size(artSize).clip(RoundedCornerShape(SpotifyDesign.cornerLarge)),
                            animationSpec = tween(320), label = "spotify-art") { url -> SpotifyCover(url, Modifier.fillMaxSize()) }
                    }
                }
                val controls: @Composable () -> Unit = {
                    Column(Modifier.fillMaxWidth().padding(horizontal = gutter), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(track.title, color = Color.White, style = MaterialTheme.typography.headlineMedium,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(track.artist, Modifier.spotifyPress({ artist(track.artist) }),
                                    color = SpotifyDesign.subdued, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            IconButton(favoriteClick) {
                                Icon(if (favorite) Icons.Rounded.CheckCircle else Icons.Rounded.AddCircleOutline,
                                    if (favorite) "Remove from liked songs" else "Like song", Modifier.size(30.dp),
                                    if (favorite) SpotifyDesign.green else Color.White)
                            }
                        }
                        SpotifySeekbar(position, 0, duration, seek)
                    }
                    CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides LayoutDirection.Ltr) {
                        SpotifyTransport(track.isPlaying, track.isBuffering, shuffle,
                            when { one -> SpotifyRepeat.One; repeat -> SpotifyRepeat.All; else -> SpotifyRepeat.Off },
                            shuffleClick, previous, toggle, next, repeatClick, Modifier.padding(horizontal = 12.dp))
                    }
                    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        IconButton(output) { Icon(Icons.Rounded.SpeakerGroup, "Audio output") }
                        Text(track.qualityBadge, Modifier.spotifyPress(quality, onClickLabel = "Audio quality").padding(8.dp),
                            style = MaterialTheme.typography.labelSmall, color = SpotifyDesign.subdued)
                        Spacer(Modifier.weight(1f))
                        IconButton(openLyrics) { Icon(Icons.Rounded.Mic, "Lyrics") }
                        IconButton({ change(PlayerSheetMode.QUEUE) }) { Icon(Icons.AutoMirrored.Rounded.QueueMusic, "Queue") }
                    }
                }
                Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
                    Column(Modifier.fillMaxWidth().heightIn(min = viewport), verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(Modifier.fillMaxWidth().then(drag).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconButton(close) { Icon(Icons.Rounded.KeyboardArrowDown, "Minimize", Modifier.size(34.dp)) }
                            Text(track.album.ifBlank { "Now playing" }, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall,
                                textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            IconButton(more) { Icon(Icons.Rounded.MoreVert, "More options") }
                        }
                        if (wide) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            cover()
                            Column(Modifier.weight(1f)) { controls() }
                        } else {
                            cover()
                            lines.getOrNull(active)?.text?.takeIf { synced && it.isNotBlank() }?.let {
                                Text(it, Modifier.fillMaxWidth().padding(horizontal = gutter, vertical = 8.dp).spotifyPress(openLyrics),
                                    color = Color.White, fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            controls()
                        }
                    }
                    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        if (lines.isNotEmpty()) SpotifyLyricsPreviewCard(lyricTone, lines, synced, openLyrics, active, Modifier)
                        SpotifyArtistPanel(track, artist)
                    }
                }
            }
        }
    }
}

@Composable
private fun SpotifyQueue(
    track: AppleMusicTrackUi, songs: List<AppleMusicTrackUi>, play: (Int) -> Unit,
    move: (Int, Int) -> Unit, close: () -> Unit
) {
    Column(Modifier.fillMaxSize().background(SpotifyDesign.base).statusBarsPadding().navigationBarsPadding().displayCutoutPadding()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(close) { Icon(Icons.Rounded.KeyboardArrowDown, "Close queue") }
            Text("Queue", style = MaterialTheme.typography.headlineSmall)
        }
        if (songs.isEmpty()) SpotifyEmpty("Queue is empty")
        LazyColumn {
            itemsIndexed(songs) { index, item ->
                val current = item.title == track.title && item.artist == track.artist
                SpotifyLibraryRow(item.title, item.artist, item.artworkUrl, { play(index) }) {
                    if (current) SpotifyIndicator(track.isPlaying, SpotifyDesign.green, 16.dp)
                    IconButton({ move(index, index - 1) }, enabled = index > 0) { Icon(Icons.Rounded.KeyboardArrowUp, "Move up") }
                    IconButton({ move(index, index + 1) }, enabled = index < songs.lastIndex) { Icon(Icons.Rounded.KeyboardArrowDown, "Move down") }
                }
            }
        }
    }
}

@Composable
private fun SpotifyArtistPanel(track: AppleMusicTrackUi, artist: (String) -> Unit) {
    if (track.artist.isBlank()) return
    val portrait = ArtworkSmartCache.get("artist:" + track.artist)
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(SpotifyDesign.elevated)
        .spotifyPress({ artist(track.artist) })) {
        Box(Modifier.fillMaxWidth().height(176.dp)) {
            AsyncImage(portrait ?: track.artworkUrl, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.62f), Color.Transparent))))
            Text("About the artist", Modifier.padding(16.dp), style = MaterialTheme.typography.titleMedium)
        }
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(track.artist, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            Icon(Icons.Rounded.ChevronRight, "Artist page")
        }
    }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(SpotifyDesign.elevated).padding(16.dp)) {
        Text("Credits", style = MaterialTheme.typography.titleMedium)
        Text(track.artist, Modifier.padding(top = 16.dp), style = MaterialTheme.typography.bodyLarge)
        Text("Artist", color = SpotifyDesign.subdued, style = MaterialTheme.typography.bodySmall)
    }
}

private const val SpotifyPreviewWindow = 5
private const val SpotifyPreviewActiveScale = 1.18f

@Composable
private fun SpotifyLyricsPreviewCard(surface: Color, lines: List<LyricLine>, synced: Boolean, open: () -> Unit, activeLine: Int, modifier: Modifier) {
    val start = (activeLine - (SpotifyPreviewWindow - 2)).coerceAtLeast(0)
    val window = remember(lines, start) {
        lines.withIndex().drop(start).filter { it.value.text.isNotBlank() }.take(SpotifyPreviewWindow)
    }
    val animated = android.animation.ValueAnimator.areAnimatorsEnabled()
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(surface)
            .clickable(onClickLabel = "Show lyrics", role = Role.Button, onClick = open)
            .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 24.dp)
    ) {
        Text("Lyrics", color = SpotifyDesign.text, style = MaterialTheme.typography.titleMedium, maxLines = 1)
        Spacer(Modifier.height(20.dp))
        Box(Modifier.fillMaxWidth().heightIn(max = 280.dp).clipToBounds()) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                window.forEach { (index, line) ->
                    val active = index == activeLine
                    val passed = synced && activeLine >= 0 && index < activeLine
                    val scale by animateFloatAsState(if (active) SpotifyPreviewActiveScale else 1f, if (animated) tween(300) else snap(), label = "spotify-preview-scale")
                    Text(
                        line.text,
                        color = when {
                            active -> SpotifyDesign.text
                            passed || !synced -> SpotifyDesign.text.copy(alpha = 0.7f)
                            else -> Color.Black.copy(alpha = 0.55f)
                        },
                        fontSize = 18.sp, lineHeight = 24.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                        modifier = Modifier.fillMaxWidth(1f / SpotifyPreviewActiveScale).graphicsLayer {
                            scaleX = scale; scaleY = scale
                            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
                        }
                    )
                }
            }
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(56.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, surface)))
            )
        }
        Spacer(Modifier.height(16.dp))
        Box(
            Modifier.heightIn(min = 48.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(
                "Show lyrics", color = Color.Black, fontSize = 14.sp, lineHeight = 18.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, maxLines = 1,
                modifier = Modifier.clip(CircleShape).background(Color.White).padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
internal fun SpotifyTransport(
    playing: Boolean, resolving: Boolean, shuffle: Boolean, repeat: SpotifyRepeat,
    onShuffle: () -> Unit, onPrevious: () -> Unit,
    onToggle: () -> Unit, onNext: () -> Unit, onRepeat: () -> Unit, modifier: Modifier = Modifier
) {
    Row(modifier.fillMaxWidth().height(88.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        SpotifyModeToggle(Icons.Rounded.Shuffle, "Shuffle", shuffle, onShuffle)
        IconButton(onClick = onPrevious, modifier = Modifier.size(56.dp)) {
            Icon(Icons.Rounded.SkipPrevious, "Previous", tint = SpotifyDesign.text, modifier = Modifier.size(40.dp))
        }
        Box(
            Modifier.size(64.dp).clip(CircleShape).background(Color.White).clickable(role = Role.Button, onClick = onToggle)
                .semantics { contentDescription = if (playing) "Pause" else "Play" },
            contentAlignment = Alignment.Center
        ) {
            if (resolving) CircularProgressIndicator(color = Color.Black, modifier = Modifier.size(28.dp))
            else Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null, tint = Color.Black, modifier = Modifier.size(36.dp))
        }
        IconButton(onClick = onNext, modifier = Modifier.size(56.dp)) {
            Icon(Icons.Rounded.SkipNext, "Next", tint = SpotifyDesign.text, modifier = Modifier.size(40.dp))
        }
        SpotifyModeToggle(
            if (repeat == SpotifyRepeat.One) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat, "Repeat", repeat != SpotifyRepeat.Off, onRepeat,
            stateLabel = when (repeat) {
                SpotifyRepeat.All -> "Repeat all"
                SpotifyRepeat.One -> "Repeat one"
                else -> null
            }
        )
    }
}

@Composable
private fun SpotifyModeToggle(icon: ImageVector, label: String, active: Boolean, onClick: () -> Unit, stateLabel: String? = null) {
    Column(
        Modifier.size(48.dp).clip(CircleShape).toggleable(value = active, role = Role.Switch, onValueChange = { onClick() })
            .semantics {
                contentDescription = label
                if (stateLabel != null) stateDescription = stateLabel
            },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, null, tint = if (active) SpotifyDesign.green else SpotifyDesign.text, modifier = Modifier.size(26.dp))
        Box(Modifier.padding(top = 3.dp).size(4.dp).clip(CircleShape).background(if (active) SpotifyDesign.green else Color.Transparent))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SpotifySeekbar(positionMs: Long, bufferedMs: Long, durationMs: Long, onSeek: (Float) -> Unit, modifier: Modifier = Modifier) {
    var dragging by remember(durationMs) { mutableStateOf<Float?>(null) }
    val fraction = if (durationMs > 0L) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    val seekLabel = "Seek"
    val shape = RoundedCornerShape(2.dp)
    Column(modifier.fillMaxWidth()) {
        Slider(
            value = dragging ?: fraction, onValueChange = { dragging = it },
            onValueChangeFinished = { dragging?.let(onSeek); dragging = null },
            enabled = durationMs > 0L, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics { contentDescription = seekLabel },
            thumb = { Box(Modifier.size(if (dragging != null) 16.dp else 12.dp).clip(CircleShape).background(Color.White)) },
            track = { state ->
                Box(Modifier.fillMaxWidth().height(4.dp).clip(shape).background(Color.White.copy(alpha = 0.3f))) {
                    val buffered = if (durationMs > 0L) (bufferedMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
                    Box(Modifier.fillMaxWidth(buffered).fillMaxHeight().background(Color.White.copy(alpha = 0.12f)))
                    Box(Modifier.fillMaxWidth(state.value.coerceIn(0f, 1f)).fillMaxHeight().clip(shape).background(if (dragging != null) SpotifyDesign.green else Color.White))
                }
            }
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatSeekbarMillis(dragging?.let { (durationMs * it).toLong() } ?: positionMs), style = MaterialTheme.typography.labelSmall, fontSize = 12.sp, color = SpotifyDesign.subdued)
            Text(formatSeekbarMillis(durationMs), style = MaterialTheme.typography.labelSmall, fontSize = 12.sp, color = SpotifyDesign.subdued)
        }
    }
}
