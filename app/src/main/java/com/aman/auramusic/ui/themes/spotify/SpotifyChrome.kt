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

import androidx.compose.material.icons.outlined.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput

@Composable
internal fun SpotifyDock(
    track: AppleMusicTrackUi, selected: AppleMusicTab, open: () -> Unit, toggle: () -> Unit,
    next: () -> Unit, previous: () -> Unit, select: (AppleMusicTab) -> Unit, modifier: Modifier
) {
    val wide = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 680
    val mini: @Composable () -> Unit = {
        val latestNext by rememberUpdatedState(next)
        val latestPrevious by rememberUpdatedState(previous)
        SpotifyNowPlayingBar(track, track.isPlaying, track.isBuffering, track.progress, toggle, open,
            Modifier.padding(horizontal = 8.dp).pointerInput(track.title) {
                var distance = 0f
                detectHorizontalDragGestures(onDragStart = { distance = 0f }, onDragEnd = {
                    if (distance < -56.dp.toPx()) latestNext()
                    if (distance > 56.dp.toPx()) latestPrevious()
                }) { change, dx -> change.consume(); distance += dx }
            }, next)
    }
    if (wide) Row(modifier.background(SpotifyDesign.base).navigationBarsPadding(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { mini() }
        Box(Modifier.weight(1.15f)) { SpotifyBottomTabs(selected, false, Modifier, select) }
    } else Column(modifier) {
        Box(Modifier.zIndex(1f)) { mini() }
        SpotifyBottomTabs(selected, true, Modifier, select)
    }
}

@Composable
internal fun SpotifyNowPlayingBar(
    track: AppleMusicTrackUi, isPlaying: Boolean, isResolving: Boolean, progress: Float,
    onToggle: () -> Unit, onOpen: () -> Unit, modifier: Modifier = Modifier,
    onNext: (() -> Unit)? = null, nextEnabled: Boolean = true, nextLabel: String = ""
) {
    val palette = rememberArtworkPalette(track.artworkUrl, true, true)
    val surface by animateColorAsState(SpotifyDesign.miniSurface(palette.accent), tween(420), label = "spotify-mini")
    Box(
        modifier.fillMaxWidth().height(SpotifyDesign.miniHeight).clip(RoundedCornerShape(SpotifyDesign.cornerLarge)).background(surface)
            .spotifyPress(onClick = onOpen, onClickLabel = "Expand player", role = Role.Button)
    ) {
        Row(Modifier.fillMaxSize().padding(start = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(SpotifyDesign.coverShape).background(SpotifyDesign.placeholder)) { SpotifyCover(track.artworkUrl, Modifier.fillMaxSize()) }
            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                Text(track.title, color = SpotifyDesign.text, style = MaterialTheme.typography.labelLarge, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(track.artist, color = SpotifyDesign.subdued, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = onToggle, enabled = !isResolving) {
                if (isResolving) CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp))
                else Icon(if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (isPlaying) "Pause" else "Play", tint = Color.White, modifier = Modifier.size(28.dp))
            }
            if (onNext != null) IconButton(onClick = onNext, enabled = nextEnabled) {
                Icon(Icons.Rounded.SkipNext, nextLabel.ifBlank { "Next" }, tint = if (nextEnabled) Color.White else SpotifyDesign.faint)
            }
        }
        if (progress >= 0f) Box(Modifier.align(Alignment.BottomCenter).padding(horizontal = 8.dp).fillMaxWidth().height(2.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.3f))) {
            Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).fillMaxHeight().background(Color.White))
        }
    }
}

@Composable
private fun SpotifyBottomTabs(selected: AppleMusicTab, applySystemInset: Boolean, modifier: Modifier,
    onSelect: (AppleMusicTab) -> Unit) {
    val entries = listOf(AppleMusicTab.HOME, AppleMusicTab.SEARCH, AppleMusicTab.LIBRARY, AppleMusicTab.NEW)
    Column(
        modifier.fillMaxWidth().drawBehind {
            val reach = if (applySystemInset) SpotifyDesign.miniHeight.toPx() + SpotifyDesign.dockGap.toPx() * 2 else 0f
            drawRect(
                Brush.verticalGradient(
                    0f to Color.Transparent, 0.35f to SpotifyDesign.navScrim.copy(alpha = 0.45f),
                    0.7f to SpotifyDesign.navScrim, 1f to SpotifyDesign.navScrim,
                    startY = -reach, endY = size.height
                ),
                topLeft = Offset(0f, -reach), size = Size(size.width, size.height + reach)
            )
        }
    ) {
        Row(Modifier.fillMaxWidth().padding(top = 4.dp).height(SpotifyDesign.navHeight - 6.dp).selectableGroup(), verticalAlignment = Alignment.CenterVertically) {
            entries.forEach { entry ->
                val active = entry == selected
                Column(
                    Modifier.weight(1f).fillMaxHeight().selectable(active, role = Role.Tab, onClick = { onSelect(entry) }),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        when (entry) {
                            AppleMusicTab.HOME -> if (active) Icons.Rounded.Home else Icons.Outlined.Home
                            AppleMusicTab.SEARCH -> Icons.Rounded.Search
                            AppleMusicTab.LIBRARY -> if (active) Icons.Rounded.LibraryMusic else Icons.Outlined.LibraryMusic
                            AppleMusicTab.NEW -> if (active) Icons.Rounded.GridView else Icons.Outlined.GridView
                        }, null,
                        tint = if (active) SpotifyDesign.text else SpotifyDesign.subdued, modifier = Modifier.size(24.dp)
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        when (entry) { AppleMusicTab.NEW -> "Browse"; AppleMusicTab.LIBRARY -> "Your Library"; else -> entry.label },
                        style = TextStyle(
                            color = if (active) SpotifyDesign.text else SpotifyDesign.subdued,
                            fontSize = 11.sp, lineHeight = 13.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
                        ),
                        modifier = Modifier.padding(horizontal = 4.dp), maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (applySystemInset) Spacer(Modifier.navigationBarsPadding())
    }
}
