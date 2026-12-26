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

import androidx.compose.material.icons.automirrored.rounded.ArrowBack

@Composable
internal fun SpotifyLibraryRow(
    title: String, subtitle: String, url: String?, open: () -> Unit,
    remove: (() -> Unit)? = null, liked: Boolean = false, round: Boolean = false,
    trailing: @Composable () -> Unit = {}
) {
    Row(Modifier.fillMaxWidth().spotifyPress(open, remove).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (liked) Box(Modifier.size(64.dp).clip(SpotifyDesign.coverShape)
            .background(Brush.linearGradient(listOf(Color(0xFF450AF5), Color(0xFFC4EFD9)))), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Favorite, null, tint = Color.White)
        } else SpotifyCover(url, Modifier.size(64.dp), round)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, color = Color.White, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = SpotifyDesign.subdued, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        trailing()
    }
}

@Composable
internal fun SpotifyImport(close: () -> Unit, submit: (String, String) -> Unit) {
    var url by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    AlertDialog(onDismissRequest = close, title = { Text("Import playlist or album") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(url, { url = it }, label = { Text("Spotify or YouTube Music link") }, singleLine = true)
            OutlinedTextField(name, { name = it }, label = { Text("Title (optional)") }, singleLine = true)
        }
    }, confirmButton = {
        TextButton({ submit(url.trim(), name.trim()); close() }, enabled = url.isNotBlank()) { Text("Import") }
    }, dismissButton = { TextButton(close) { Text("Cancel") } })
}

@Composable
internal fun SpotifyRemove(title: String, close: () -> Unit, remove: () -> Unit) {
    AlertDialog(onDismissRequest = close, title = { Text("Remove from Your Library?") }, text = { Text(title) },
        confirmButton = { TextButton(remove) { Text("Remove") } }, dismissButton = { TextButton(close) { Text("Cancel") } })
}

@Composable
private fun SpotifyBack(title: String, back: () -> Unit, trailing: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(back) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White) }
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        trailing()
    }
}

@Composable
internal fun SpotifyFolder(
    title: String, entries: List<Pair<String, String>>, padding: PaddingValues, back: () -> Unit,
    open: (String, String) -> Unit, remove: (Pair<String, String>) -> Unit,
    artists: Boolean, importLink: ((String, String) -> Unit)?, state: LazyListState, modifier: Modifier
) = SpotifyFrame(modifier) {
    var adding by rememberSaveable { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Pair<String,String>?>(null) }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        SpotifyBack(title, back) {
            if (importLink != null) IconButton({ adding = true }) { Icon(Icons.Rounded.Add, "Import") }
        }
        LazyColumn(Modifier.fillMaxSize(), state = state, contentPadding = padding) {
            if (entries.isEmpty()) item { SpotifyEmpty("Nothing saved yet") }
            items(entries) { entry ->
                SpotifyLibraryRow(entry.first, if (artists) "Artist" else entry.second,
                    if (artists) entry.second else ArtworkSmartCache.get("playlist:" + entry.first),
                    { open(entry.first, entry.second) }, { selected = entry }, round = artists) {
                    IconButton({ selected = entry }) { Icon(Icons.Rounded.MoreVert, "Remove from library") }
                }
            }
        }
    }
    if (adding && importLink != null) SpotifyImport({ adding = false }, importLink)
    selected?.let { item -> SpotifyRemove(item.first, { selected = null }) { remove(item); selected = null } }
}

@Composable
internal fun SpotifyCollection(
    title: String, subtitle: String, art: String?, songs: List<OnlineSong>, loading: Boolean,
    padding: PaddingValues, back: () -> Unit, saved: Boolean, save: (() -> Unit)?,
    play: (OnlineSong, List<OnlineSong>) -> Unit, more: (String, String) -> Unit,
    modifier: Modifier, albums: List<OnlinePlaylist> = emptyList(),
    openAlbum: ((String, String) -> Unit)? = null, info: (() -> Unit)? = null,
    matchingProgress: Float? = null
) = SpotifyFrame(modifier) {
    val artist = openAlbum != null
    val palette = rememberArtworkPalette(art, true, true)
    val tone by animateColorAsState(SpotifyDesign.heroSurface(palette.accent), tween(420), label = "spotify-detail")
    val state = rememberLazyListState()
    val collapsed by remember { derivedStateOf { state.firstVisibleItemIndex > 0 } }
    val compact = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp < 500
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(tone, SpotifyDesign.base),
        endY = with(androidx.compose.ui.platform.LocalDensity.current) { 460.dp.toPx() })).statusBarsPadding()) {
        SpotifyBack(if (collapsed) title else "", back)
        LazyColumn(Modifier.fillMaxSize(), state = state, contentPadding = padding) {
            item {
                if (artist) Box(Modifier.fillMaxWidth().height(if (compact) 160.dp else 300.dp)) {
                    AsyncImage(art, title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)))))
                    Text(title, Modifier.align(Alignment.BottomStart).padding(16.dp), color = Color.White, fontSize = 44.sp,
                        lineHeight = 46.sp, letterSpacing = (-1.4).sp, fontWeight = FontWeight.Black, maxLines = 2, overflow = TextOverflow.Ellipsis)
                } else {
                    Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                        val size = if (compact) 148.dp else SpotifyDesign.heroArtwork
                        if (title == "Liked Songs") Box(Modifier.size(size).background(Brush.linearGradient(
                            listOf(Color(0xFF450AF5), Color(0xFFC4EFD9)))), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Favorite, null, Modifier.size(72.dp), Color.White)
                        } else SpotifyCover(art, Modifier.size(size).shadow(16.dp, SpotifyDesign.coverShape))
                    }
                    Text(title, Modifier.padding(horizontal = 16.dp, vertical = 8.dp), style = MaterialTheme.typography.headlineLarge)
                }
                Text(if (artist) songs.size.toString() + " tracks" else subtitle, Modifier.padding(horizontal = 16.dp),
                    style = MaterialTheme.typography.bodyMedium, color = SpotifyDesign.subdued)
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (save != null) {
                        if (artist) Text(if (saved) "Following" else "Follow", Modifier.padding(start = 4.dp)
                            .border(1.dp, SpotifyDesign.faint, CircleShape).spotifyPress(save).padding(horizontal = 16.dp, vertical = 7.dp),
                            fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        else IconButton(save) { Icon(if (saved) Icons.Rounded.CheckCircle else Icons.Rounded.AddCircleOutline,
                            if (saved) "Remove from library" else "Save to library", tint = if (saved) SpotifyDesign.green else Color.White) }
                    }
                    if (info != null) IconButton(info) { Icon(Icons.Rounded.MoreVert, "Artist details") }
                    Spacer(Modifier.weight(1f))
                    IconButton({ val queue = songs.shuffled(); queue.firstOrNull()?.let { play(it, queue) } }, enabled = songs.isNotEmpty()) {
                        Icon(Icons.Rounded.Shuffle, "Shuffle")
                    }
                    IconButton({ songs.firstOrNull()?.let { play(it, songs) } }, enabled = songs.isNotEmpty(),
                        modifier = Modifier.size(56.dp).background(if (songs.isEmpty()) SpotifyDesign.faint else SpotifyDesign.green, CircleShape)) {
                        Icon(Icons.Rounded.PlayArrow, "Play", Modifier.size(32.dp), Color.Black)
                    }
                }
                if (matchingProgress != null) {
                    androidx.compose.material3.LinearProgressIndicator(
                        progress = { matchingProgress.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .height(3.dp)
                            .clip(CircleShape),
                        color = SpotifyDesign.green,
                        trackColor = Color.White.copy(alpha = 0.16f)
                    )
                }
                if (artist && songs.isNotEmpty()) SpotifyTitle("Popular")
            }
            if (songs.isEmpty()) item { SpotifyEmpty(if (loading) "Loading…" else "No songs available") }
            itemsIndexed(songs) { index, song ->
                SpotifySong(song, { play(song, songs) }, { more(song.title, song.artist) }, if (artist) index + 1 else null)
            }
            if (albums.isNotEmpty() && openAlbum != null) {
                item { SpotifyTitle("Discography") }
                items(albums) { album ->
                    SpotifyLibraryRow(album.title, album.subtitle, album.artworkUrl, { openAlbum(album.title, album.subtitle.ifBlank { title }) })
                }
            }
        }
    }
}

@Composable
internal fun SpotifyShelfScreen(
    title: String, padding: PaddingValues, songs: List<OnlineSong>, currentId: String?,
    artists: List<Pair<String, String?>>, playlists: List<OnlinePlaylist>, back: () -> Unit,
    play: (OnlineSong) -> Unit, more: (OnlineSong) -> Unit, artist: (String) -> Unit, playlist: (OnlinePlaylist) -> Unit
) = SpotifyFrame {
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        SpotifyBack(title, back)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
            when (title) {
                "Artists You Love" -> items(artists) { entry ->
                    SpotifyLibraryRow(entry.first, "Artist", entry.second, { artist(entry.first) }, round = true)
                }
                "Updated Playlists", "Trending Community Playlists" -> items(playlists) { item ->
                    SpotifyLibraryRow(item.title, item.subtitle, item.artworkUrl, { playlist(item) })
                }
                else -> itemsIndexed(songs) { i, song ->
                    SpotifySong(song, { play(song) }, { more(song) }, if (title.startsWith("Top")) i + 1 else null)
                }
            }
        }
    }
}
