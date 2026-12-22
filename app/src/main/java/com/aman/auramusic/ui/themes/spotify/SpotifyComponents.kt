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

internal data class SpotifyItem(
    val key: String, val title: String, val subtitle: String, val url: String?,
    val round: Boolean = false, val current: Boolean = false,
    val onLongClick: (() -> Unit)? = null, val onClick: () -> Unit
) {
    @Composable
    fun artwork(modifier: Modifier, round: Boolean) = SpotifyCover(url, modifier, round)
}

private val SpotifyBrowseColors = listOf(
    Color(0xFFE13300), Color(0xFF1E3264), Color(0xFF8D67AB), Color(0xFFE8115B),
    Color(0xFF148A08), Color(0xFFBA5D07), Color(0xFF27856A), Color(0xFF509BF5),
    Color(0xFFDC148C), Color(0xFF477D95), Color(0xFFAF2896), Color(0xFF0D73EC),
    Color(0xFF8C1932), Color(0xFF503750), Color(0xFF7D4B32), Color(0xFFE91429)
)

internal fun spotifyBrowseColor(seed: String): Color = SpotifyBrowseColors[Math.floorMod(seed.hashCode(), SpotifyBrowseColors.size)]
@Composable
internal fun SpotifyAvatar(name: String, size: Dp, modifier: Modifier = Modifier) {
    val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "L"
    Box(modifier.size(size).clip(CircleShape).background(spotifyBrowseColor(name.ifBlank { "levyra" })), contentAlignment = Alignment.Center) {
        Text(initial, color = Color.Black, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.44f).sp, maxLines = 1)
    }
}
@Composable
internal fun SpotifyShortcutGrid(items: List<SpotifyItem>, isPlaying: Boolean, inset: Dp, modifier: Modifier) {
    if (items.isEmpty()) return
    val pages = remember(items) { items.chunked(8) }
    if (pages.size == 1) {
        SpotifyShortcutPage(pages.first(), isPlaying, modifier.padding(horizontal = inset))
        return
    }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val pageWidth = maxWidth - inset * 2
        LazyRow(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = inset), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            itemsIndexed(pages, key = { index, page -> "$index:${page.first().key}" }, contentType = { _, _ -> "SpotifySkin-pages" }) { _, page ->
                SpotifyShortcutPage(page, isPlaying, Modifier.width(pageWidth))
            }
        }
    }
}

@Composable
private fun SpotifyShortcutPage(page: List<SpotifyItem>, isPlaying: Boolean, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        page.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { item -> SpotifyShortcutTile(item, isPlaying, Modifier.weight(1f)) }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun SpotifyShortcutTile(item: SpotifyItem, isPlaying: Boolean, modifier: Modifier) {
    Row(
        modifier.height(SpotifyDesign.shortcutHeight).clip(SpotifyDesign.coverShape).background(SpotifyDesign.tinted)
            .spotifyPress(onClick = item.onClick, onLongClick = item.onLongClick, onClickLabel = item.title, role = Role.Button),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(SpotifyDesign.shortcutHeight).background(SpotifyDesign.placeholder)) {
            if (item.round) Box(Modifier.padding(4.dp).fillMaxSize().clip(CircleShape)) { item.artwork(Modifier.fillMaxSize(), true) }
            else item.artwork(Modifier.fillMaxSize(), false)
        }
        Text(
            item.title, color = if (item.current) SpotifyDesign.greenText else SpotifyDesign.text,
            style = MaterialTheme.typography.labelLarge, fontSize = 13.sp, lineHeight = 16.sp,
            maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
        )
        if (item.current) SpotifyIndicator(playing = isPlaying, color = SpotifyDesign.green, size = 12.dp, modifier = Modifier.padding(end = 10.dp))
    }
}

@Composable
internal fun SpotifyCarousel(items: List<SpotifyItem>, isPlaying: Boolean, inset: Dp, modifier: Modifier) {
    LazyRow(modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = inset), horizontalArrangement = Arrangement.spacedBy(SpotifyDesign.gutter)) {
        itemsIndexed(items, key = { _, item -> item.key }, contentType = { _, _ -> "SpotifySkin-items" }) { _, item -> SpotifyCard(item, isPlaying) }
    }
}

@Composable
internal fun SpotifyCard(item: SpotifyItem, isPlaying: Boolean, width: Dp = SpotifyDesign.cardSize) {
    Column(
        Modifier.width(width).spotifyPress(onClick = item.onClick, onLongClick = item.onLongClick, onClickLabel = item.title, role = Role.Button),
        horizontalAlignment = if (item.round) Alignment.CenterHorizontally else Alignment.Start
    ) {
        SpotifyCardArtwork(item, isPlaying, width)
        Spacer(Modifier.height(if (item.round) 12.dp else 10.dp))
        Text(
            item.title, color = if (item.current) SpotifyDesign.greenText else SpotifyDesign.text,
            style = MaterialTheme.typography.titleSmall, textAlign = if (item.round) TextAlign.Center else TextAlign.Start,
            maxLines = if (item.round) 1 else 2, overflow = TextOverflow.Ellipsis,
            modifier = if (item.round) Modifier.fillMaxWidth() else Modifier
        )
        if (item.subtitle.isNotBlank() && !item.round) {
            Spacer(Modifier.height(4.dp))
            Text(item.subtitle, color = SpotifyDesign.subdued, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun SpotifyCardArtwork(item: SpotifyItem, isPlaying: Boolean, width: Dp) {
    Box(Modifier.size(width).clip(if (item.round) CircleShape else SpotifyDesign.coverShape).background(SpotifyDesign.placeholder)) {
        item.artwork(Modifier.fillMaxSize(), item.round)
        if (item.current) Box(
            Modifier.align(if (item.round) Alignment.BottomCenter else Alignment.BottomEnd).padding(8.dp).size(32.dp).clip(CircleShape).background(SpotifyDesign.green),
            contentAlignment = Alignment.Center
        ) { SpotifyIndicator(playing = isPlaying, color = Color.Black, size = 12.dp) }
    }
}
@Composable
internal fun SpotifyBrowseTile(
    title: String, artworkUrl: String, modifier: Modifier, active: Boolean? = null,
    onLongClick: (() -> Unit)? = null, onLongClickLabel: String? = null, onArtworkError: () -> Unit = {}, onClick: () -> Unit
) {
    Box(
        modifier.clip(SpotifyDesign.tileShape).background(spotifyBrowseColor(title))
            .then(if (active == true) Modifier.border(2.dp, Color.White, SpotifyDesign.tileShape) else Modifier)
            .then(if (active != null) Modifier.semantics { selected = active } else Modifier)
            .spotifyPress(onClick = onClick, onLongClick = onLongClick, onLongClickLabel = onLongClickLabel, onClickLabel = title, role = Role.Button)
    ) {
        if (artworkUrl.isNotBlank()) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val art = (maxHeight * 0.66f).coerceAtMost(maxWidth * 0.5f)
                AsyncImage(
                    artworkUrl, contentDescription = null, contentScale = ContentScale.Crop, onError = { onArtworkError() },
                    modifier = Modifier.align(Alignment.BottomEnd).offset(x = art * 0.18f, y = art * 0.06f).size(art)
                        .graphicsLayer { rotationZ = 25f; shadowElevation = 8f }.clip(RoundedCornerShape(SpotifyDesign.cornerSmall))
                )
            }
        }
        Text(
            title, color = Color.White, style = MaterialTheme.typography.titleMedium, fontSize = 16.sp,
            maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.TopStart).fillMaxWidth(0.72f).padding(12.dp)
        )
    }
}
@Composable
internal fun SpotifyFilterChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    role: Role = Role.Tab,
    horizontalPadding: androidx.compose.ui.unit.Dp = 16.dp,
    idle: Color = SpotifyDesign.chip,
    onClick: () -> Unit
) {
    val animate = android.animation.ValueAnimator.areAnimatorsEnabled()
    val spec = tween<Color>(if (animate) 300 else 0)
    val fill by animateColorAsState(if (selected) SpotifyDesign.green else idle, spec, label = "spotify-chip-fill")
    val ink by animateColorAsState(if (selected) Color.Black else SpotifyDesign.text, spec, label = "spotify-chip-ink")
    val interaction = remember { MutableInteractionSource() }
    val toggle = role == Role.Tab
    Box(
        modifier.minimumInteractiveComponentSize()
            .then(
                if (toggle) Modifier.selectable(selected = selected, interactionSource = interaction, indication = null, role = role, onClick = onClick)
                else Modifier.clickable(interactionSource = interaction, indication = null, role = role, onClick = onClick)
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.height(SpotifyDesign.chipHeight).clip(CircleShape).indication(interaction, ripple())
                .background(fill).padding(horizontal = horizontalPadding),
            contentAlignment = Alignment.Center
        ) {
            Text(label, color = ink, fontSize = 16.sp, lineHeight = 20.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
internal fun SpotifyTitle(title: String, onClick: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).then(
        if (onClick == null) Modifier else Modifier.spotifyPress(onClick)).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f).semantics { heading() }, color = SpotifyDesign.text,
            style = MaterialTheme.typography.headlineSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (onClick != null) Icon(Icons.Rounded.ChevronRight, "Show all", tint = SpotifyDesign.subdued)
    }
}

@Composable
internal fun SpotifyHeader(title: String, settings: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 4.dp).heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically) {
        SpotifyAvatar("Aura", 32.dp, Modifier.clip(CircleShape).spotifyPress(settings, onClickLabel = "Settings"))
        Text(title, Modifier.weight(1f).padding(start = 12.dp).semantics { heading() },
            color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1,
            overflow = TextOverflow.Ellipsis)
        actions()
    }
}

@Composable
internal fun SpotifyChips(labels: List<String>, active: String, choose: (String) -> Unit) {
    LazyRow(Modifier.fillMaxWidth().selectableGroup(), contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(labels, key = { it }) { label ->
            SpotifyFilterChip(label, active == label) { choose(label) }
        }
    }
}

@Composable
internal fun SpotifySong(song: OnlineSong, play: () -> Unit, more: (() -> Unit)? = null,
    rank: Int? = null, name: String = song.title, subtitle: String = song.artist, round: Boolean = false) {
    val current = LocalSpotifyId.current == song.id
    Row(Modifier.fillMaxWidth().spotifyPress(play, more).padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (rank != null) Text(rank.toString(), Modifier.width(30.dp), color = SpotifyDesign.subdued, textAlign = TextAlign.Center)
        SpotifyCover(song.artworkUrl, Modifier.size(48.dp), round)
        Column(Modifier.weight(1f)) {
            Text(name, color = if (current) SpotifyDesign.green else Color.White, style = MaterialTheme.typography.bodyLarge,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = SpotifyDesign.subdued, style = MaterialTheme.typography.bodySmall,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (current) SpotifyIndicator(LocalSpotifyPlaying.current, SpotifyDesign.green, 14.dp)
        if (more != null) IconButton(more) { Icon(Icons.Rounded.MoreVert, "More for " + name, tint = SpotifyDesign.subdued) }
    }
}

internal fun List<OnlineSong>.spotifyItems(
    current: String?, play: (OnlineSong, List<OnlineSong>) -> Unit, more: (String, String) -> Unit
) = take(24).mapIndexed { i, song ->
    SpotifyItem(i.toString() + "-" + song.id, song.title, song.artist, song.artworkUrl,
        current = current == song.id, onLongClick = { more(song.title, song.artist) }) { play(song, this) }
}

internal fun LazyListScope.spotifyShelf(
    name: String, cards: List<SpotifyItem>, open: (() -> Unit)? = null
) {
    if (cards.isEmpty()) return
    item(key = name) {
        Column {
            SpotifyTitle(name, open)
            SpotifyCarousel(cards, LocalSpotifyPlaying.current, 16.dp, Modifier)
        }
    }
}

@Composable
internal fun SpotifyBrowseGrid(labels: List<String>, songs: List<OnlineSong>, onCategory: (String) -> Unit) {
    val columns = if (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 640) 4 else 2
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        labels.chunked(columns).forEachIndexed { i, group ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                group.forEachIndexed { j, name ->
                    val art = songs.getOrNull((i * columns + j) % songs.size.coerceAtLeast(1))
                    SpotifyBrowseTile(name, art?.artworkUrl.orEmpty(), Modifier.weight(1f).aspectRatio(1.56f)) { onCategory(name) }
                }
                repeat(columns - group.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
