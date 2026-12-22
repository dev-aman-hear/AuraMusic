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

import com.aman.auramusic.ui.applemusic.LyricLine

private const val SpotifyLyricsInactiveScale = 0.82f
private const val SpotifyLyricsManualHoldMs = 3_000L
private const val SpotifyLyricsAnchorFraction = 0.34f

internal class SpotifyLyricsActions(
    val onLineClick: (Int, LyricLine) -> Unit,
    val onSeekFraction: (Float) -> Unit,
    val onTogglePlay: () -> Unit,
    val onShare: (() -> Unit)?,
    val onOptions: () -> Unit,
    val onClose: () -> Unit
)
@Composable
internal fun SpotifyLyricsScreen(
    track: AppleMusicTrackUi,
    lines: List<LyricLine>,
    synced: Boolean,
    loading: Boolean,
    active: Int, tone: Color,
    positionMs: Long,
    bufferedMs: Long,
    durationMs: Long,
    playing: Boolean,
    resolving: Boolean,
    selectionMode: Boolean,
    isSelected: (Int) -> Boolean,
    animations: Boolean,
    actions: SpotifyLyricsActions
) {
    val listState = rememberSpotifyLyricScroll(active, animations)
    Box(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(tone, lerp(tone, Color.White, 0.06f))))
    ) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().displayCutoutPadding()) {
            Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = actions.onClose, modifier = Modifier.size(56.dp)) {
                    Icon(Icons.Rounded.KeyboardArrowDown, "Close lyrics", tint = SpotifyDesign.text, modifier = Modifier.size(34.dp))
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(track.title, color = SpotifyDesign.text, fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(track.artist, color = SpotifyDesign.text, fontSize = 14.sp, lineHeight = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.size(56.dp))
            }
            SpotifyLyricsBody(lines, synced, loading, active, listState, selectionMode, isSelected, animations, actions, tone, Modifier.weight(1f).fillMaxWidth())
            SpotifyLyricsControls(positionMs, bufferedMs, durationMs, playing, resolving, selectionMode, actions)
        }
    }
}

@Composable
private fun SpotifyLyricRow(
    line: LyricLine,
    current: Boolean,
    emphasized: Boolean,
    selected: Boolean,
    animations: Boolean,
    onClick: () -> Unit
) {
    val spec = if (animations) tween<Float>(300) else snap()
    val scale by animateFloatAsState(if (emphasized) 1f else SpotifyLyricsInactiveScale, spec, label = "spotify-lyric-scale")
    val color by animateColorAsState(
        if (emphasized || selected) SpotifyDesign.text else SpotifyDesign.text.copy(alpha = 0.7f),
        if (animations) tween(300) else snap(), label = "spotify-lyric-color"
    )
    Text(
        line.text,
        color = color, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .then(if (selected) Modifier.background(Color.White.copy(alpha = 0.14f)) else Modifier)
            .clickable(onClick = onClick)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(0f, 0f)
            }
    )
}

@Composable
private fun rememberSpotifyLyricScroll(active: Int, animations: Boolean): LazyListState {
    val listState = rememberLazyListState()
    var manualUntil by remember { mutableLongStateOf(0L) }
    var dragging by remember { mutableStateOf(false) }
    LaunchedEffect(listState) {
        listState.interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is DragInteraction.Start -> dragging = true
                is DragInteraction.Stop, is DragInteraction.Cancel -> {
                    dragging = false
                    manualUntil = android.os.SystemClock.elapsedRealtime() + SpotifyLyricsManualHoldMs
                }
                else -> Unit
            }
        }
    }
    LaunchedEffect(active, manualUntil, dragging) {
        if (active < 0 || dragging) return@LaunchedEffect
        val hold = manualUntil - android.os.SystemClock.elapsedRealtime()
        if (hold > 0) kotlinx.coroutines.delay(hold)
        val anchor = (listState.layoutInfo.viewportSize.height * SpotifyLyricsAnchorFraction).toInt()
        if (animations) listState.animateScrollToItem(active, -anchor) else listState.scrollToItem(active, -anchor)
    }
    return listState
}

@Composable
private fun SpotifyLyricsBody(lines: List<LyricLine>, synced: Boolean, loading: Boolean, active: Int, listState: LazyListState, selectionMode: Boolean, isSelected: (Int) -> Boolean, animations: Boolean, actions: SpotifyLyricsActions, tone: Color, modifier: Modifier) {
    Box(modifier) {
        when {
            lines.isNotEmpty() -> LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(lines, key = { index, line -> "$index-${line.startMs}" }, contentType = { _, _ -> "SpotifyLyrics-lines" }) { index, line ->
                    SpotifyLyricRow(
                        line = line,
                        current = synced && index == active,
                        emphasized = !synced || index == active,
                        selected = selectionMode && isSelected(index),
                        animations = animations,
                        onClick = { actions.onLineClick(index, line) }
                    )
                }
            }
            loading -> CircularProgressIndicator(color = SpotifyDesign.text, modifier = Modifier.align(Alignment.Center).size(32.dp))
            else -> Text(
                "No lyrics available", color = SpotifyDesign.text, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center, modifier = Modifier.align(Alignment.Center).padding(32.dp)
            )
        }
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(72.dp)
                .background(Brush.verticalGradient(listOf(Color.Transparent, lerp(tone, Color.White, 0.06f))))
        )
    }
}

@Composable
private fun SpotifyLyricsControls(positionMs: Long, bufferedMs: Long, durationMs: Long, playing: Boolean, resolving: Boolean, selectionMode: Boolean, actions: SpotifyLyricsActions) {
    if (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp < 500) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SpotifySeekbar(positionMs, bufferedMs, durationMs, actions.onSeekFraction, Modifier.weight(1f).padding(horizontal = 16.dp))
            IconButton(actions.onTogglePlay) { Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (playing) "Pause" else "Play") }
            IconButton(actions.onOptions) { Icon(Icons.Rounded.MoreVert, "Options") }
        }
        return
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        val share = actions.onShare
        if (share != null) IconButton(onClick = share, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Rounded.Share, "Share lyrics", tint = if (selectionMode) SpotifyDesign.green else SpotifyDesign.text, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.weight(1f))
        IconButton(onClick = actions.onOptions, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Rounded.MoreVert, "Options", tint = SpotifyDesign.text, modifier = Modifier.size(26.dp))
        }
    }
    SpotifySeekbar(positionMs, bufferedMs, durationMs, actions.onSeekFraction, Modifier.padding(horizontal = 24.dp))
    Box(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 16.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(64.dp).clip(CircleShape).background(Color.White)
                .clickable(role = Role.Button, onClick = actions.onTogglePlay)
                .semantics { contentDescription = if (playing) "Pause" else "Play" },
            contentAlignment = Alignment.Center
        ) {
            if (resolving) CircularProgressIndicator(color = Color.Black, modifier = Modifier.size(28.dp))
            else Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null, tint = Color.Black, modifier = Modifier.size(36.dp))
        }
    }
}
