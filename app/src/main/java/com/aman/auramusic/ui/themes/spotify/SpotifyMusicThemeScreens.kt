// Third-party adaptation; see NOTICE and LICENSE.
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
import com.aman.auramusic.ui.applemusic.matchesLibraryQuery
import com.aman.auramusic.ui.applemusic.AppleMusicTrackUi
import com.aman.auramusic.ui.applemusic.AppleMusicTab
import com.aman.auramusic.ui.applemusic.ArtworkSmartCache
import com.aman.auramusic.ui.applemusic.rememberArtworkPalette
import com.aman.auramusic.ui.library.LibraryCategory
import kotlin.math.abs

import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.activity.compose.BackHandler
import kotlinx.coroutines.launch

private fun PaddingValues.feedPadding() = PaddingValues(top = 8.dp, bottom = calculateBottomPadding() + 12.dp)


@Composable
fun SpotifyHomeScreen(
    contentPadding: PaddingValues,
    onHeroClick: (String, String) -> Unit,
    onCardClick: (String, String) -> Unit,
    liveSongs: List<OnlineSong> = emptyList(),
    recentlyPlayedSongs: List<OnlineSong> = emptyList(),
    liveArtists: List<Pair<String, String?>> = emptyList(),
    homeFeed: AuraHomeFeed = AuraHomeFeed(),
    onOnlineSongClick: (OnlineSong, List<OnlineSong>) -> Unit = { _, _ -> },
    onMoreClick: (String, String) -> Unit = { _, _ -> },
    onArtistClick: (String) -> Unit = {},
    onSectionClick: (String) -> Unit = {},
    onScrollMinimizeChange: (Boolean) -> Unit = {},
    onProfileClick: () -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier
) = SpotifyFrame(modifier) {
    var filter by rememberSaveable { mutableStateOf("All") }
    val scope = rememberCoroutineScope()
    val current = LocalSpotifyId.current
    val all = remember(recentlyPlayedSongs, homeFeed.trendingSongs, liveSongs, homeFeed.newThisWeek) {
        (recentlyPlayedSongs.asSequence() + homeFeed.trendingSongs + liveSongs + homeFeed.newThisWeek)
            .distinctBy { it.id }.toList()
    }
    fun cards(songs: List<OnlineSong>) = songs.spotifyItems(current, onOnlineSongClick, onMoreClick)
    val playlists = homeFeed.updatedPlaylists.mapIndexed { index, item ->
        SpotifyItem("playlist" + index, item.title, item.subtitle, item.artworkUrl) { onCardClick(item.title, item.subtitle) }
    }
    val artists = liveArtists.mapIndexed { index, pair ->
        SpotifyItem("artist" + index, pair.first, "", pair.second, round = true) { onArtistClick(pair.first) }
    }
    val shortcuts = if (filter == "All") all.spotifyItems(current, onOnlineSongClick, onMoreClick, limit = 16) else emptyList()
    val palette = rememberArtworkPalette(all.firstOrNull()?.artworkUrl, true, true)
    val wash by animateColorAsState(SpotifyDesign.wash(palette.topBg, 0.45f), tween(420), label = "spotify-wash")
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(wash, SpotifyDesign.base),
        endY = with(androidx.compose.ui.platform.LocalDensity.current) { 320.dp.toPx() })).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            SpotifySettingsAvatar(onProfileClick)
            SpotifyChips(listOf("All", "Music", "Playlists", "Artists"), filter) {
                filter = if (it == filter) "All" else it
                scope.launch { listState.scrollToItem(0) }
            }
        }
        LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = contentPadding.feedPadding(),
            verticalArrangement = Arrangement.spacedBy(18.dp)) {
            if (filter == "All" && shortcuts.isNotEmpty()) item("shortcuts") {
                SpotifyShortcutGrid(shortcuts, LocalSpotifyPlaying.current, 16.dp, Modifier)
            }
            if (filter == "All" || filter == "Music") {
                spotifyShelf("Recently played", cards(recentlyPlayedSongs)) { onSectionClick("Recently Played") }
                spotifyShelf("Made for you", cards(homeFeed.bestNewSongs.ifEmpty { all })) { onSectionClick("Best New Songs") }
                spotifyShelf("New releases", cards(homeFeed.newThisWeek.ifEmpty { homeFeed.recentReleases })) { onSectionClick("New This Week") }
            }
            if (filter == "All" || filter == "Playlists") {
                spotifyShelf("Updated playlists", playlists) { onSectionClick("Updated Playlists") }
                if (playlists.isEmpty() && filter == "Playlists") item { SpotifyEmpty("No playlists available") }
            }
            if (filter == "All" || filter == "Artists") {
                spotifyShelf("Artists you love", artists) { onSectionClick("Artists You Love") }
                if (artists.isEmpty() && filter == "Artists") item { SpotifyEmpty("No artists available") }
            }
            if (filter == "All" || filter == "Music") {
                spotifyShelf("Trending songs", cards(homeFeed.trendingSongs.ifEmpty { liveSongs })) { onSectionClick("Trending Songs") }
                spotifyShelf("Top songs of " + homeFeed.year, cards(homeFeed.topSongsOfYear)) { onSectionClick("Top Songs of " + homeFeed.year) }
                spotifyShelf("New albums", cards(homeFeed.newAlbums)) { onSectionClick("New Albums") }
                spotifyShelf("Top 100: Global", cards(homeFeed.dailyTop100)) { onSectionClick("Top 100: Global") }
                if (all.isEmpty() && recentlyPlayedSongs.isEmpty()) item { SpotifyEmpty("Your music will appear here") }
            }
        }
    }
}

@Composable
internal fun SpotifyEmpty(label: String) {
    Text(label, Modifier.fillMaxWidth().padding(24.dp), color = SpotifyDesign.subdued, textAlign = TextAlign.Center)
}

private val genres = listOf("Pop", "Hip-Hop", "Rock", "Indie", "Dance", "Chill", "Workout", "Focus",
    "R&B", "Electronic", "Jazz", "Classical", "K-Pop", "Latin", "Bollywood", "Acoustic")

@Composable
fun SpotifyExploreScreen(
    contentPadding: PaddingValues,
    onSongClick: (String, String) -> Unit,
    onPlaylistClick: (String, String) -> Unit,
    liveSongs: List<OnlineSong> = emptyList(),
    featuredSongs: List<OnlineSong> = emptyList(),
    latestReleaseSongs: List<OnlineSong> = emptyList(),
    musicVideoSongs: List<OnlineSong> = emptyList(),
    exploreFeed: AuraExploreFeed = AuraExploreFeed(),
    onOnlineSongClick: (OnlineSong, List<OnlineSong>) -> Unit = { _, _ -> },
    onMoreClick: (String, String) -> Unit = { _, _ -> },
    onSectionClick: (String) -> Unit = {},
    onScrollMinimizeChange: (Boolean) -> Unit = {},
    onProfileClick: () -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier
) = SpotifyFrame(modifier) {
    val current = LocalSpotifyId.current
    fun cards(songs: List<OnlineSong>) = songs.spotifyItems(current, onOnlineSongClick, onMoreClick)
    LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), state = listState, contentPadding = contentPadding.feedPadding(),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { SpotifyHeader("Browse", onProfileClick) }
        item {
            SpotifyBrowseGrid(listOf("New Releases", "Top 100: Global", "Music Videos", "Podcasts"), featuredSongs + liveSongs, onSectionClick)
        }
        spotifyShelf("Fresh currents", cards(exploreFeed.freshCurrents.ifEmpty { featuredSongs })) { onSectionClick("Fresh Currents") }
        spotifyShelf("New releases", cards(exploreFeed.newReleases.ifEmpty { latestReleaseSongs })) { onSectionClick("New Releases") }
        item {
            SpotifyTitle("Browse all")
            SpotifyBrowseGrid(genres, liveSongs) { onPlaylistClick(it, "Genre") }
        }
        spotifyShelf("Podcasts", cards(exploreFeed.podcasts)) { onSectionClick("Podcasts") }
        spotifyShelf("Music videos", cards(musicVideoSongs)) { onSectionClick("Music Videos") }
        spotifyShelf("Samples", cards(exploreFeed.samples)) { onSectionClick("Samples") }
    }
}

@Composable
fun SpotifySearchScreen(
    contentPadding: PaddingValues,
    onCategoryClick: (String, String) -> Unit,
    searchQuery: String = "",
    onSearchQueryChange: (String) -> Unit = {},
    searchResults: List<OnlineSong> = emptyList(),
    searchFilter: String = "All",
    onSearchFilterChange: (String) -> Unit = {},
    isSearching: Boolean = false,
    liveSongs: List<OnlineSong> = emptyList(),
    onOnlineSongClick: (OnlineSong, List<OnlineSong>) -> Unit = { _, _ -> },
    onMoreClick: (String, String) -> Unit = { _, _ -> },
    onArtistClick: (String) -> Unit = {},
    onScrollMinimizeChange: (Boolean) -> Unit = {},
    onProfileClick: () -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier
) = SpotifyFrame(modifier) {
    val focus = LocalFocusManager.current
    val results = when (searchFilter) {
        "Artists" -> searchResults.distinctBy { it.artist.lowercase() }
        "Albums" -> searchResults.filter { it.album.isNotBlank() }.distinctBy { it.album.lowercase() to it.artist }
        else -> searchResults
    }
    LaunchedEffect(searchQuery, searchFilter) { if (searchQuery.isNotEmpty()) listState.scrollToItem(0) }
    BackHandler(searchQuery.isNotEmpty()) { onSearchQueryChange(""); onSearchFilterChange("All"); focus.clearFocus() }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        AnimatedVisibility(searchQuery.isEmpty()) { SpotifyHeader("Search", onProfileClick) }
        SpotifyInput(searchQuery, onSearchQueryChange, "What do you want to listen to?")
        if (searchQuery.isNotEmpty()) SpotifyChips(listOf("All", "Songs", "Artists", "Albums"), searchFilter, onSearchFilterChange)
        LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = contentPadding.feedPadding()) {
            when {
                searchQuery.isBlank() -> item {
                    SpotifyTitle("Browse all")
                    SpotifyBrowseGrid(genres, liveSongs) { focus.clearFocus(); onCategoryClick(it, "Genre") }
                }
                isSearching && results.isEmpty() -> item { SpotifyEmpty("Searching…") }
                results.isEmpty() -> item { SpotifyEmpty("No results found") }
                else -> itemsIndexed(results) { _, song ->
                    val artist = searchFilter == "Artists"
                    val album = searchFilter == "Albums"
                    SpotifySong(song, {
                        focus.clearFocus()
                        when {
                            artist -> onArtistClick(song.artist)
                            album -> onCategoryClick(song.album, song.artist)
                            else -> onOnlineSongClick(song, results)
                        }
                    }, if (artist || album) null else ({ onMoreClick(song.title, song.artist) }),
                        name = when { artist -> song.artist; album -> song.album; else -> song.title },
                        subtitle = if (artist) "Artist" else song.artist, round = artist)
                }
            }
        }
    }
}

@Composable
internal fun SpotifyInput(value: String, change: (String) -> Unit, hint: String) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).height(48.dp)
        .clip(SpotifyDesign.coverShape).background(Color.White).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(Icons.Rounded.Search, null, tint = SpotifyDesign.base)
        BasicTextField(value, change, Modifier.weight(1f).semantics { contentDescription = hint },
            singleLine = true, textStyle = MaterialTheme.typography.bodyLarge.copy(color = SpotifyDesign.base),
            decorationBox = { field ->
                Box {
                    if (value.isEmpty()) Text(hint, color = Color(0xFF535353), maxLines = 1,
                        overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                    field()
                }
            })
        if (value.isNotEmpty()) IconButton({ change("") }) { Icon(Icons.Rounded.Close, "Clear", tint = Color.Black) }
    }
}

@Composable
fun SpotifyLibraryScreen(
    contentPadding: PaddingValues,
    onPlaylistClick: (String, String) -> Unit,
    onCategoryClick: (String) -> Unit = {},
    folderShortcut: (@Composable () -> Unit)? = null,
    deviceSongs: List<OnlineSong> = emptyList(),
    deviceFolders: Map<String, String> = emptyMap(),
    playDevice: (OnlineSong, List<OnlineSong>) -> Unit = { _, _ -> },
    likedSongs: List<OnlineSong> = emptyList(),
    onOpenLikedSongs: () -> Unit = {},
    recentlyAddedItems: List<Pair<String, String>> = emptyList(),
    onRemoveRecentlyAdded: (Pair<String, String>) -> Unit = {},
    recommendedItems: List<OnlinePlaylist> = emptyList(),
    onAddRecommended: (OnlinePlaylist) -> Unit = {},
    onImportSmartLink: (String, String) -> Unit = { _, _ -> },
    onProfileClick: () -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier
) = SpotifyFrame(modifier) {
    var grid by rememberSaveable { mutableStateOf(false) }
    var alphabetical by rememberSaveable { mutableStateOf(false) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var importing by rememberSaveable { mutableStateOf(false) }
    var removing by remember { mutableStateOf<Pair<String, String>?>(null) }
    var expanded by remember(query) { mutableStateOf(false) }
    val term = query.trim()
    val deviceMatches = key(deviceSongs, deviceFolders, term) {
        produceState<List<OnlineSong>>(emptyList()) {
            if (term.isNotEmpty()) {
                value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                    deviceSongs.filter { it.matchesLibraryQuery(term, deviceFolders[it.id].orEmpty()) }
                }
            }
        }.value
    }
    val items = recentlyAddedItems.filter { it.first.contains(query, true) }.let { if (alphabetical) it.sortedBy { pair -> pair.first.lowercase() } else it }
    LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), state = listState, contentPadding = contentPadding.feedPadding()) {
        item {
            SpotifyHeader("Your Library", onProfileClick) {
                IconButton({ searching = !searching; query = "" }) { Icon(Icons.Rounded.Search, "Search library") }
                IconButton({ importing = true }) { Icon(Icons.Rounded.Add, "Import playlist or album") }
            }
            AnimatedVisibility(searching) { SpotifyInput(query, { query = it }, "Search your library") }
            SpotifyChips(LibraryCategory.spotifyLabels, "") { label ->
                onCategoryClick(LibraryCategory.spotifyId(label))
            }
            Row(Modifier.padding(horizontal = 16.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f).height(48.dp).clickable { alphabetical = !alphabetical },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.SwapVert, "Sort", Modifier.size(18.dp))
                    Text(if (alphabetical) "Alphabetical" else "Recents", style = MaterialTheme.typography.titleSmall)
                }
                IconButton({ grid = !grid }) { Icon(if (grid) Icons.AutoMirrored.Rounded.List else Icons.Rounded.GridView, "Change layout") }
            }
        }
        if (folderShortcut != null && query.isBlank()) item(key = "pinned-folder") { folderShortcut() }
        if (deviceMatches.isNotEmpty()) {
            item { SpotifyTitle("On this device") }
            items(if (expanded) deviceMatches else deviceMatches.take(4)) { song ->
                SpotifySong(song, play = { playDevice(song, deviceMatches) })
            }
            if (deviceMatches.size > 4) item {
                TextButton({ expanded = !expanded }, Modifier.padding(horizontal = 10.dp)) {
                    Text(if (expanded) "Show less" else "See all ${deviceMatches.size} tracks", color = SpotifyDesign.green)
                }
            }
        }
        if ("Liked Songs".contains(query, true)) item {
            SpotifyLibraryRow("Liked Songs", likedSongs.size.toString() + " songs", null, onOpenLikedSongs, liked = true)
        }
        if (grid) items(items.chunked(2)) { pair ->
            Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { entry ->
                    Column(Modifier.weight(1f).spotifyPress({ onPlaylistClick(entry.first, entry.second) }, { removing = entry })) {
                        SpotifyCover(ArtworkSmartCache.get("playlist:" + entry.first), Modifier.fillMaxWidth().aspectRatio(1f))
                        Text(entry.first, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium, maxLines = 2)
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        } else items(items) { entry ->
            SpotifyLibraryRow(entry.first, entry.second, ArtworkSmartCache.get("playlist:" + entry.first),
                { onPlaylistClick(entry.first, entry.second) }, { removing = entry })
        }
        if (recommendedItems.isNotEmpty() && query.isBlank()) {
            item { SpotifyTitle("Recommended for you") }
            items(recommendedItems) { rec ->
                SpotifyLibraryRow(rec.title, rec.subtitle, rec.artworkUrl, { onPlaylistClick(rec.title, rec.subtitle) }) {
                    IconButton({ onAddRecommended(rec) }) { Icon(Icons.Rounded.AddCircleOutline, "Add to library") }
                }
            }
        }
    }
    if (importing) SpotifyImport({ importing = false }, onImportSmartLink)
    removing?.let { item -> SpotifyRemove(item.first, { removing = null }) { onRemoveRecentlyAdded(item); removing = null } }
}
