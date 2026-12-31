package com.aman.auramusic.ui.applemusic

import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aman.auramusic.online.model.OnlinePlaylist
import com.aman.auramusic.online.model.OnlineSong
import com.aman.auramusic.online.network.piped.MoodGenreCategory
import com.aman.auramusic.ui.theme.engine.ThemeProvider
import com.aman.auramusic.ui.themes.applemusic.AppleMusicArtworkFrame
import com.aman.auramusic.ui.themes.applemusic.AppleMusicDesign
import com.aman.auramusic.ui.themes.applemusic.AppleMusicHeroCarousel
import com.aman.auramusic.ui.themes.applemusic.AppleMusicHeroModel
import com.aman.auramusic.ui.themes.applemusic.AppleMusicLargeTitle
import com.aman.auramusic.ui.themes.applemusic.AppleMusicSectionHeader
import com.aman.auramusic.ui.themes.applemusic.AppleMusicSongColumns
import com.aman.auramusic.ui.themes.applemusic.AppleMusicHomeAmbientArtwork

internal data class OfflineAlbumGroup(
    val title: String,
    val artist: String,
    val artworkUrl: String,
    val songs: List<OnlineSong>
)

internal data class OfflineArtistGroup(
    val name: String,
    val artworkUrl: String,
    val songs: List<OnlineSong>,
    val albumCount: Int
)

internal data class OfflineMoodMix(
    val id: String,
    val title: String,
    val subtitle: String,
    val tint: Color,
    val artworkUrl: String,
    val songs: List<OnlineSong>
) {
    fun toMoodCategory(): MoodGenreCategory = MoodGenreCategory(
        title = title,
        colorArgb = tint.toArgb().toLong() and 0xFFFFFFFFL,
        browseId = "offline_mood:$id",
        params = null
    )
}

internal data class OfflineFolderGroup(
    val path: String,
    val name: String,
    val artworkUrl: String,
    val songs: List<OnlineSong>
)

internal data class OfflineLibraryData(
    val allTracks: List<OnlineSong>,
    val recentlyPlayed: List<OnlineSong>,
    val liked: List<OnlineSong>,
    val recentlyAdded: List<OnlineSong>,
    val heavyRotation: List<OnlineSong>,
    val albums: List<OfflineAlbumGroup>,
    val artists: List<OfflineArtistGroup>,
    val moodMixes: List<OfflineMoodMix>,
    val folders: List<OfflineFolderGroup>
) {
    companion object {
        val Empty = OfflineLibraryData(
            allTracks = emptyList(), recentlyPlayed = emptyList(), liked = emptyList(),
            recentlyAdded = emptyList(), heavyRotation = emptyList(), albums = emptyList(),
            artists = emptyList(), moodMixes = emptyList(), folders = emptyList()
        )
    }

    fun albumPlaylists(): List<OnlinePlaylist> = albums.map {
        OnlinePlaylist(
            id = "offline_album:${it.title}",
            title = it.title,
            subtitle = listOfNotNull(it.artist.takeIf { a -> a.isNotBlank() }, "${it.songs.size} songs").joinToString(" · "),
            artworkUrl = it.artworkUrl
        )
    }

    fun moodForTitle(title: String): OfflineMoodMix? =
        moodMixes.firstOrNull { it.title.equals(title, ignoreCase = true) }

    fun albumForTitle(title: String): OfflineAlbumGroup? =
        albums.firstOrNull { it.title.equals(title, ignoreCase = true) }

    fun artistSongs(artistName: String): List<OnlineSong> {
        val needle = artistName.trim().lowercase()
        return allTracks.filter { s ->
            splitOfflineArtists(s.artist).any { it.lowercase() == needle } ||
                s.artist.contains(artistName, ignoreCase = true)
        }
    }

    fun folderForName(name: String): OfflineFolderGroup? =
        folders.firstOrNull { it.name.equals(name, ignoreCase = true) || it.path.equals(name, ignoreCase = true) }

    fun songsForQuery(query: String, folderMap: Map<String, String>): List<OnlineSong> {
        val q = query.trim()
        if (q.isBlank()) return emptyList()
        return allTracks.filter { s ->
            s.title.contains(q, ignoreCase = true) ||
                s.artist.contains(q, ignoreCase = true) ||
                s.album.contains(q, ignoreCase = true) ||
                s.format.contains(q, ignoreCase = true) ||
                folderMap[s.id]?.contains(q, ignoreCase = true) == true
        }
    }
}

private data class OfflineMoodRule(
    val id: String,
    val title: String,
    val subtitle: String,
    val tint: Color,
    val keywords: List<String>
)

private val OfflineMoodRules = listOf(
    OfflineMoodRule(
        "chill", "Chill & Late Night", "Calm offline listening",
        Color(0xFF4A6CF7),
        listOf("chill", "night", "sleep", "calm", "lofi", "lo-fi", "slow", "rain", "ambient", "soft", "dream", "midnight", "moon", "relax", "quiet", "peace", "lullaby", "raat", "sukoon", "khamosh", "shaam")
    ),
    OfflineMoodRule(
        "energy", "Energy & Workout", "Upbeat tracks to move to",
        Color(0xFFFF3B30),
        listOf("workout", "gym", "run", "power", "beast", "hype", "party", "dance", "club", "bass", "phonk", "edm", "trap", "remix", "dj", "fast", "fire", "pump", "bhangra", "nach")
    ),
    OfflineMoodRule(
        "acoustic", "Acoustic & Soul", "Warm vocals and melodies",
        Color(0xFFFF9500),
        listOf("acoustic", "unplugged", "piano", "guitar", "live", "ballad", "vocal", "soul", "melody", "heart", "love", "ishq", "pyaar", "dil", "mohabbat", "sad", "dard", "yaad")
    ),
    OfflineMoodRule(
        "hiphop", "Hip-Hop & Vibes", "Beats, bars and grooves",
        Color(0xFFAF52DE),
        listOf("rap", "hip", "hop", "drip", "flow", "gang", "hood", "drill", "rnb", "r&b", "groove", "vibe", "swag", "badshah", "divine", "krsna")
    ),
    OfflineMoodRule(
        "focus", "Focus & Instrumental", "Background & scores",
        Color(0xFF0A84FF),
        listOf("focus", "study", "instrumental", "score", "ost", "theme", "bgm", "classical", "flute", "violin", "synth", "orchestra", "beats", "interlude", "intro", "outro")
    )
)

internal fun splitOfflineArtists(raw: String): List<String> =
    raw.split(",", "&", "feat.", "Feat.", "ft.", "Ft.", " x ", " X ")
        .map { it.trim() }
        .filter { it.isNotBlank() && !it.equals("Unknown artist", ignoreCase = true) && !it.equals("Artist", ignoreCase = true) }

private fun buildArtistGroups(offlineTracks: List<OnlineSong>): List<OfflineArtistGroup> {
    val artistMap = java.util.TreeMap<String, MutableList<OnlineSong>>(String.CASE_INSENSITIVE_ORDER)
    offlineTracks.forEach { song ->
        val names = splitOfflineArtists(song.artist)
        names.forEach { name ->
            artistMap.getOrPut(name) { mutableListOf() }.add(song)
        }
    }
    return artistMap.entries
        .sortedWith(compareByDescending<Map.Entry<String, MutableList<OnlineSong>>> { it.value.size }.thenBy { it.key.lowercase() })
        .map { (name, list) ->
            val unique = list.distinctBy { it.id }
            OfflineArtistGroup(
                name = name,
                artworkUrl = unique.firstOrNull { it.artworkUrl.isNotBlank() }?.artworkUrl.orEmpty(),
                songs = unique,
                albumCount = unique.mapTo(HashSet()) { it.album.trim().ifBlank { "Unknown album" } }.size
            )
        }
}

internal fun offlinePlaylistNames(tracks: List<OnlineSong>, folders: Map<String, String>): Set<String> = buildSet {
    addAll(listOf("Favorites Mix", "On Repeat", "Lossless Picks", "Deep Listens", "Quick Hits", "Aura Downloads"))
    OfflineMoodRules.forEach { add(it.title) }
    tracks.forEach { add(it.album.trim().ifBlank { "Unknown album" }) }
    folders.values.forEach { path -> add(path); add(path.substringAfterLast('/')) }
}

private fun buildMoodMixes(offlineTracks: List<OnlineSong>, folderMap: Map<String, String>): List<OfflineMoodMix> = buildList {
    val lossless = offlineTracks.filter {
        val f = it.format.uppercase()
        f.contains("FLAC") || f.contains("ALAC") || f.contains("WAV") || f == "DSF" || f == "DFF" || f == "APE"
    }
    addMix("lossless", "Lossless Picks", "hi-res tracks", Color(0xFF34C759), lossless)
    val matches = List(OfflineMoodRules.size) { mutableListOf<OnlineSong>() }
    offlineTracks.forEach { song ->
        val blob = "${song.title} ${song.artist} ${song.album} ${folderMap[song.id].orEmpty()}".lowercase()
        OfflineMoodRules.forEachIndexed { index, rule ->
            if (rule.keywords.any { blob.contains(it) }) matches[index].add(song)
        }
    }
    OfflineMoodRules.forEachIndexed { index, rule ->
        addMix(rule.id, rule.title, "tracks", rule.tint, matches[index])
    }
    addMix("long", "Deep Listens", "extended cuts", Color(0xFF32ADE6), offlineTracks.filter { it.durationSeconds >= 270L })
    addMix("quick", "Quick Hits", "short & punchy", Color(0xFFFF2D55), offlineTracks.filter { it.durationSeconds in 60L..215L })
}

private fun MutableList<OfflineMoodMix>.addMix(id: String, title: String, label: String, tint: Color, songs: List<OnlineSong>) {
    if (songs.isNotEmpty()) {
        val artwork = songs.firstOrNull { it.artworkUrl.isNotBlank() }?.artworkUrl.orEmpty()
        add(OfflineMoodMix(id, title, "${songs.size} $label", tint, artwork, songs))
    }
}

internal fun groupOfflineAlbums(tracks: List<OnlineSong>): List<OfflineAlbumGroup> {
    val releases = tracks.groupBy { it.album.trim().ifBlank { "Unknown album" } }
    return releases.flatMap { (title, tracksOnAlbum) ->
        val artists = tracksOnAlbum.groupBy { it.albumArtist.orEmpty().trim().lowercase() }
        artists.values.map { songs ->
            val artist = songs.first().albumArtist?.trim()?.takeIf { it.isNotBlank() }
                ?: songs.firstOrNull { it.artist.isNotBlank() }?.artist.orEmpty()
            val ordered = if (songs.any { it.discNumber > 0 || it.trackNumber > 0 }) {
                songs.sortedWith(compareBy<OnlineSong> { it.discNumber.coerceAtLeast(1) }
                    .thenBy { it.trackNumber.takeIf { n -> n > 0 } ?: Int.MAX_VALUE })
            } else songs
            OfflineAlbumGroup(
                if (artists.size == 1) title else "$title \u00b7 ${artist.ifBlank { "Unknown artist" }}",
                artist, ordered.firstOrNull { it.artworkUrl.isNotBlank() }?.artworkUrl.orEmpty(), ordered
            )
        }
    }.sortedWith(compareByDescending<OfflineAlbumGroup> { it.songs.size }.thenBy { it.title.lowercase() })
}

internal class OfflineLibraryIndex(private val offlineTracks: List<OnlineSong>, folderMap: Map<String, String>) {
    private val byId = offlineTracks.associateBy { it.id }
    private val byStream by lazy { offlineTracks.associateBy { it.streamUrl } }
    private val byKey by lazy { offlineTracks.associateBy(::metadataKey) }
    private val staticMixes = buildMoodMixes(offlineTracks, folderMap)
    private val fallbackRotation by lazy { sortLibrarySongs(offlineTracks, 1, false).take(18) }

    private fun metadataKey(song: OnlineSong) = "${song.title.trim().lowercase()}|${song.artist.trim().lowercase()}"

    private fun matchOffline(song: OnlineSong): OnlineSong? = byId[song.id]
        ?: song.streamUrl.takeIf { it.isNotBlank() }?.let { byStream[it] }
        ?: byKey[metadataKey(song)]

    private val albums = groupOfflineAlbums(offlineTracks)

    private val artists = buildArtistGroups(offlineTracks)

    private val folders = offlineTracks
        .groupBy { folderMap[it.id] ?: "Aura Downloads" }
        .entries
        .sortedByDescending { it.value.size }
        .map { (path, list) ->
            OfflineFolderGroup(
                path = path,
                name = path.substringAfterLast('/').ifBlank { path },
                artworkUrl = list.firstOrNull { it.artworkUrl.isNotBlank() }?.artworkUrl.orEmpty(),
                songs = list
            )
        }

    fun project(likedSongs: List<OnlineSong>, recentSongs: List<OnlineSong>, count: (String) -> Int): OfflineLibraryData {
        val liked = likedSongs.mapNotNull(::matchOffline).distinctBy { it.id }
        val recent = recentSongs.mapNotNull(::matchOffline).distinctBy { it.id }
        val played = offlineTracks.mapNotNull { song ->
            val plays = count(song.id)
            if (plays > 0) song to plays else null
        }.sortedByDescending { it.second }.map { it.first }
        val mixes = buildList<OfflineMoodMix> {
            addMix("favorites", "Favorites Mix", "liked offline", Color(0xFFFA233B), liked)
            addMix("repeat", "On Repeat", "most played", Color(0xFF5856D6), played)
            addAll(staticMixes)
        }
        return OfflineLibraryData(
            allTracks = offlineTracks,
            recentlyPlayed = recent,
            liked = liked,
            recentlyAdded = offlineTracks.asReversed(),
            heavyRotation = played.ifEmpty { fallbackRotation },
            albums = albums,
            artists = artists,
            moodMixes = mixes,
            folders = folders
        )
    }
}

@Composable
internal fun rememberOfflineLibrary(
    tracks: List<OnlineSong>,
    folderMap: Map<String, String>,
    liked: List<OnlineSong>,
    recent: List<OnlineSong>,
    playCounts: SharedPreferences
): OfflineLibraryData {
    var index by remember(tracks, folderMap) { mutableStateOf<OfflineLibraryIndex?>(null) }
    androidx.compose.runtime.LaunchedEffect(tracks, folderMap) {
        index = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { OfflineLibraryIndex(tracks, folderMap) }
    }
    val ready = index ?: return OfflineLibraryData.Empty
    var result by remember(ready) { mutableStateOf(OfflineLibraryData.Empty) }
    androidx.compose.runtime.LaunchedEffect(ready, liked, recent, playCounts) {
        result = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            ready.project(liked, recent) { playCounts.getInt(it, 0) }
        }
    }
    return result
}

@Composable
internal fun LocalOfflineHomeScreen(
    data: OfflineLibraryData,
    currentTrackId: String?,
    nowPlayingArtworkUrl: String?,
    profilePhotoUrl: String,
    contentPadding: PaddingValues,
    onPlaySong: (OnlineSong, List<OnlineSong>) -> Unit,
    onOpenAlbum: (OfflineAlbumGroup) -> Unit,
    onOpenArtist: (OfflineArtistGroup) -> Unit,
    onOpenMood: (OfflineMoodMix) -> Unit,
    onOpenFolder: (OfflineFolderGroup) -> Unit,
    onOpenLiked: () -> Unit,
    onOpenSection: (String) -> Unit,
    onMoreClick: (String, String) -> Unit,
    onProfileClick: () -> Unit,
    onScan: () -> Unit,
    listState: LazyListState = rememberLazyListState()
) {
    val inset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val scrolledPx: () -> Float = remember(listState) {
        { if (listState.firstVisibleItemIndex == 0) listState.firstVisibleItemScrollOffset.toFloat() else 1200f }
    }
    var selectedMoodId by remember { mutableStateOf<String?>(null) }
    val activeMood = remember(selectedMoodId, data.moodMixes) {
        data.moodMixes.firstOrNull { it.id == selectedMoodId }
    }
    val heroes = remember(data) { buildOfflineHeroes(data, onPlaySong, onOpenLiked, onOpenAlbum, onOpenMood) }

    Box(Modifier.fillMaxSize().background(AppleMusicDesign.background)) {
        AppleMusicHomeAmbientArtwork(
            artworkUrl = nowPlayingArtworkUrl ?: data.recentlyPlayed.firstOrNull()?.artworkUrl ?: data.allTracks.firstOrNull()?.artworkUrl,
            pageBackground = AppleMusicDesign.background,
            scrolledPx = scrolledPx
        )
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = inset + 8.dp, bottom = contentPadding.calculateBottomPadding() + 24.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            item("offline-home-title") {
                AppleMusicLargeTitle(
                    title = "Home",
                    moreLabel = "Settings",
                    onMore = onProfileClick,
                    useProfileAvatar = true,
                    profilePhotoUrl = profilePhotoUrl
                )
            }
            if (data.allTracks.isEmpty()) {
                item("offline-empty") {
                    OfflineEmptyStateCard(
                        onScan = onScan,
                        onSettings = onProfileClick,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
            } else {
                if (data.moodMixes.isNotEmpty()) {
                    item("offline-mood-chips") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OfflineFilterChip("All", activeMood == null) { selectedMoodId = null }
                            data.moodMixes.forEach { mix ->
                                OfflineFilterChip(mix.title, activeMood?.id == mix.id) {
                                    selectedMoodId = if (selectedMoodId == mix.id) null else mix.id
                                }
                            }
                        }
                    }
                }
                if (activeMood != null) {
                    item("offline-mood-filtered") {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            OfflineMoodBanner(
                                mix = activeMood,
                                onPlay = { onPlaySong(activeMood.songs.first(), activeMood.songs) },
                                onShuffle = {
                                    val shuffled = activeMood.songs.shuffled()
                                    onPlaySong(shuffled.first(), shuffled)
                                },
                                modifier = Modifier.padding(horizontal = 20.dp)
                            )
                            AppleMusicSongColumns(
                                tracks = activeMood.songs.take(24),
                                currentId = currentTrackId,
                                onPlay = { onPlaySong(it, activeMood.songs) },
                                onMore = { onMoreClick(it.title, it.artist) }
                            )
                        }
                    }
                } else {
                    if (heroes.isNotEmpty()) {
                        item("offline-home-heroes") {
                            AppleMusicHeroCarousel(heroes)
                        }
                    }
                    if (data.recentlyPlayed.isNotEmpty()) {
                        item("offline-home-recent") {
                            OfflineSongCoverShelf(
                                title = "Recently Played",
                                songs = data.recentlyPlayed.take(16),
                                currentId = currentTrackId,
                                onHeaderClick = { onOpenSection("Recently Played") },
                                onPlay = { song -> onPlaySong(song, data.recentlyPlayed) }
                            )
                        }
                    }
                    if (data.liked.isNotEmpty()) {
                        item("offline-home-liked") {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                AppleMusicSectionHeader("Liked Songs", onOpenLiked)
                                AppleMusicSongColumns(
                                    tracks = data.liked.take(12),
                                    currentId = currentTrackId,
                                    onPlay = { onPlaySong(it, data.liked) },
                                    onMore = { onMoreClick(it.title, it.artist) }
                                )
                            }
                        }
                    }
                    if (data.albums.isNotEmpty()) {
                        item("offline-home-albums") {
                            OfflineAlbumShelf(
                                title = "Albums",
                                albums = data.albums.take(16),
                                onHeaderClick = { onOpenSection("Albums") },
                                onOpenAlbum = onOpenAlbum
                            )
                        }
                    }
                    if (data.artists.isNotEmpty()) {
                        item("offline-home-artists") {
                            OfflineArtistShelf(
                                title = "Artists",
                                artists = data.artists.take(16),
                                onHeaderClick = { onOpenSection("Artists") },
                                onOpenArtist = onOpenArtist
                            )
                        }
                    }
                    if (data.moodMixes.isNotEmpty()) {
                        item("offline-home-moods") {
                            OfflineMoodShelf(
                                title = "Moods & Mixes",
                                mixes = data.moodMixes,
                                onOpenMood = onOpenMood
                            )
                        }
                    }
                    if (data.folders.size > 1) {
                        item("offline-home-folders") {
                            OfflineFolderShelf(
                                title = "Device Folders",
                                folders = data.folders.take(12),
                                onOpenFolder = onOpenFolder
                            )
                        }
                    }
                    item("offline-home-all") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            AppleMusicSectionHeader("Your Offline Songs", onSeeAll = { onOpenSection("Songs") })
                            AppleMusicSongColumns(
                                tracks = data.allTracks.take(18),
                                currentId = currentTrackId,
                                onPlay = { onPlaySong(it, data.allTracks) },
                                onMore = { onMoreClick(it.title, it.artist) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun LocalOfflineNewScreen(
    data: OfflineLibraryData,
    currentTrackId: String?,
    profilePhotoUrl: String,
    contentPadding: PaddingValues,
    onPlaySong: (OnlineSong, List<OnlineSong>) -> Unit,
    onOpenAlbum: (OfflineAlbumGroup) -> Unit,
    onOpenArtist: (OfflineArtistGroup) -> Unit,
    onOpenMood: (OfflineMoodMix) -> Unit,
    onOpenLiked: () -> Unit,
    onOpenSection: (String) -> Unit,
    onMoreClick: (String, String) -> Unit,
    onProfileClick: () -> Unit,
    onScan: () -> Unit,
    listState: LazyListState = rememberLazyListState()
) {
    val inset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val heroes = remember(data) { buildOfflineHeroes(data, onPlaySong, onOpenLiked, onOpenAlbum, onOpenMood) }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().background(AppleMusicDesign.background),
        contentPadding = PaddingValues(top = inset + 8.dp, bottom = contentPadding.calculateBottomPadding() + 24.dp),
        verticalArrangement = Arrangement.spacedBy(AppleMusicDesign.sectionGap)
    ) {
        item("offline-new-title") {
            AppleMusicLargeTitle(
                title = "New",
                moreLabel = "Settings",
                onMore = onProfileClick,
                useProfileAvatar = true,
                profilePhotoUrl = profilePhotoUrl
            )
        }
        if (data.allTracks.isEmpty()) {
            item("offline-new-empty") {
                OfflineEmptyStateCard(
                    onScan = onScan,
                    onSettings = onProfileClick,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }
        } else {
            if (heroes.isNotEmpty()) {
                item("offline-new-heroes") {
                    AppleMusicHeroCarousel(heroes)
                }
            }
            if (data.recentlyPlayed.isNotEmpty()) {
                item("offline-new-recent") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppleMusicSectionHeader("Recently Played", onSeeAll = { onOpenSection("Recently Played") })
                        AppleMusicSongColumns(
                            tracks = data.recentlyPlayed.take(12),
                            currentId = currentTrackId,
                            onPlay = { onPlaySong(it, data.recentlyPlayed) },
                            onMore = { onMoreClick(it.title, it.artist) }
                        )
                    }
                }
            }
            if (data.albums.isNotEmpty()) {
                item("offline-new-albums") {
                    OfflineAlbumShelf(
                        title = "By Album",
                        albums = data.albums.take(16),
                        onHeaderClick = { onOpenSection("Albums") },
                        onOpenAlbum = onOpenAlbum
                    )
                }
            }
            if (data.artists.isNotEmpty()) {
                item("offline-new-artists") {
                    OfflineArtistShelf(
                        title = "By Artist",
                        artists = data.artists.take(16),
                        onHeaderClick = { onOpenSection("Artists") },
                        onOpenArtist = onOpenArtist
                    )
                }
            }
            if (data.moodMixes.isNotEmpty()) {
                item("offline-new-moods") {
                    OfflineMoodShelf(
                        title = "Songs by Mood",
                        mixes = data.moodMixes,
                        onOpenMood = onOpenMood
                    )
                }
            }
            if (data.liked.isNotEmpty()) {
                item("offline-new-liked") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppleMusicSectionHeader("Liked Songs", onOpenLiked)
                        AppleMusicSongColumns(
                            tracks = data.liked.take(12),
                            currentId = currentTrackId,
                            onPlay = { onPlaySong(it, data.liked) },
                            onMore = { onMoreClick(it.title, it.artist) }
                        )
                    }
                }
            }
            item("offline-new-added") {
                OfflineSongCoverShelf(
                    title = "Recently Added",
                    songs = data.recentlyAdded.take(16),
                    currentId = currentTrackId,
                    onHeaderClick = { onOpenSection("Recently Added") },
                    onPlay = { onPlaySong(it, data.recentlyAdded) }
                )
            }
            if (data.heavyRotation.isNotEmpty()) {
                item("offline-new-rotation") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppleMusicSectionHeader("Rediscover Offline", onSeeAll = { onOpenSection("Heavy Rotation") })
                        AppleMusicSongColumns(
                            tracks = data.heavyRotation.take(15),
                            currentId = currentTrackId,
                            onPlay = { onPlaySong(it, data.heavyRotation) },
                            onMore = { onMoreClick(it.title, it.artist) }
                        )
                    }
                }
            }
        }
    }
}

private fun buildOfflineHeroes(
    data: OfflineLibraryData,
    onPlaySong: (OnlineSong, List<OnlineSong>) -> Unit,
    onOpenLiked: () -> Unit,
    onOpenAlbum: (OfflineAlbumGroup) -> Unit,
    onOpenMood: (OfflineMoodMix) -> Unit
): List<AppleMusicHeroModel> = buildList {
    if (data.liked.isNotEmpty()) {
        val art = data.liked.firstOrNull { it.artworkUrl.isNotBlank() }?.artworkUrl.orEmpty()
        add(
            AppleMusicHeroModel(
                key = "off-hero-liked",
                heading = "YOUR FAVORITES",
                title = "Liked Songs",
                subtitle = "${data.liked.size} offline tracks",
                description = "Saved for offline listening",
                imageUrl = art,
                coverUrl = art,
                onClick = onOpenLiked
            )
        )
    }
    data.albums.firstOrNull()?.let { alb ->
        add(
            AppleMusicHeroModel(
                key = "off-hero-album-${alb.title}",
                heading = "TOP ALBUM",
                title = alb.title,
                subtitle = alb.artist.ifBlank { "${alb.songs.size} tracks" },
                description = "${alb.songs.size} tracks on device",
                imageUrl = alb.artworkUrl,
                coverUrl = alb.artworkUrl,
                onClick = { onOpenAlbum(alb) }
            )
        )
    }
    data.moodMixes.firstOrNull { it.id !in setOf("favorites") }?.let { mix ->
        add(
            AppleMusicHeroModel(
                key = "off-hero-mood-${mix.id}",
                heading = "OFFLINE MIX",
                title = mix.title,
                subtitle = mix.subtitle,
                description = "Built from your local library",
                imageUrl = mix.artworkUrl,
                coverUrl = mix.artworkUrl,
                onClick = { onOpenMood(mix) }
            )
        )
    }
    data.recentlyAdded.firstOrNull()?.let { song ->
        add(
            AppleMusicHeroModel(
                key = "off-hero-recent-${song.id}",
                heading = "RECENTLY ADDED",
                title = song.title,
                subtitle = song.artist.ifBlank { "Device Storage" },
                description = song.format.ifBlank { "Offline Audio" },
                imageUrl = song.artworkUrl,
                coverUrl = song.artworkUrl,
                onClick = { onPlaySong(song, data.recentlyAdded) }
            )
        )
    }
}

@Composable
private fun OfflineFilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val t = ThemeProvider.tokens
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) t.accent else t.cardBackground)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) t.onAccent else t.primaryText,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
private fun OfflineMoodBanner(
    mix: OfflineMoodMix,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(listOf(mix.tint, mix.tint.copy(alpha = 0.72f))))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text("OFFLINE MOOD", color = Color.White.copy(alpha = 0.8f), fontSize = 10.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
            Text(mix.title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(mix.subtitle, color = Color.White.copy(alpha = 0.86f), fontSize = 12.5.sp)
        }
        Box(
            Modifier.size(40.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.24f)).clickable(onClick = onShuffle),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Rounded.Shuffle, "Shuffle", tint = Color.White, modifier = Modifier.size(20.dp)) }
        Box(
            Modifier.size(42.dp).clip(CircleShape).background(Color.White).clickable(onClick = onPlay),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Rounded.PlayArrow, "Play", tint = mix.tint, modifier = Modifier.size(24.dp)) }
    }
}

@Composable
private fun OfflineSongCoverShelf(
    title: String,
    songs: List<OnlineSong>,
    currentId: String?,
    onHeaderClick: () -> Unit,
    onPlay: (OnlineSong) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AppleMusicSectionHeader(title, onHeaderClick)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(songs, key = { "${title}_${it.id}" }) { song ->
                Column(Modifier.width(142.dp).clickable { onPlay(song) }) {
                    AppleMusicArtworkFrame(
                        artworkUrl = song.artworkUrl.ifBlank { null },
                        contentDescription = song.title,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(142.dp)
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = song.title,
                        color = if (song.id == currentId) AppleMusicDesign.accent else AppleMusicDesign.label,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = song.artist.ifBlank { "Unknown artist" },
                        color = AppleMusicDesign.secondaryLabel,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun OfflineAlbumShelf(
    title: String,
    albums: List<OfflineAlbumGroup>,
    onHeaderClick: () -> Unit,
    onOpenAlbum: (OfflineAlbumGroup) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AppleMusicSectionHeader(title, onHeaderClick)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(albums, key = { "${title}_${it.title}" }) { album ->
                Column(Modifier.width(152.dp).clickable { onOpenAlbum(album) }) {
                    AppleMusicArtworkFrame(
                        artworkUrl = album.artworkUrl.ifBlank { null },
                        contentDescription = album.title,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.size(152.dp)
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = album.title,
                        color = AppleMusicDesign.label,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = listOfNotNull(album.artist.takeIf { it.isNotBlank() }, "${album.songs.size} songs").joinToString(" · "),
                        color = AppleMusicDesign.secondaryLabel,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun OfflineArtistShelf(
    title: String,
    artists: List<OfflineArtistGroup>,
    onHeaderClick: () -> Unit,
    onOpenArtist: (OfflineArtistGroup) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AppleMusicSectionHeader(title, onHeaderClick)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            items(artists, key = { "${title}_${it.name}" }) { artist ->
                Column(
                    modifier = Modifier.width(108.dp).clickable { onOpenArtist(artist) },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AppleMusicArtworkFrame(
                        artworkUrl = artist.artworkUrl.ifBlank { null },
                        contentDescription = artist.name,
                        shape = CircleShape,
                        modifier = Modifier.size(104.dp)
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = artist.name,
                        color = AppleMusicDesign.label,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${artist.songs.size} songs",
                        color = AppleMusicDesign.secondaryLabel,
                        fontSize = 11.5.sp,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun OfflineMoodShelf(
    title: String,
    mixes: List<OfflineMoodMix>,
    onOpenMood: (OfflineMoodMix) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AppleMusicSectionHeader(title)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(mixes, key = { "${title}_${it.id}" }) { mix ->
                val shape = RoundedCornerShape(18.dp)
                Box(
                    modifier = Modifier
                        .width(176.dp)
                        .height(114.dp)
                        .shadow(8.dp, shape, spotColor = mix.tint.copy(alpha = 0.28f))
                        .clip(shape)
                        .background(mix.tint)
                        .clickable { onOpenMood(mix) }
                ) {
                    if (mix.artworkUrl.isNotBlank()) {
                        AppleMusicArtworkFrame(
                            artworkUrl = mix.artworkUrl,
                            contentDescription = null,
                            shape = shape,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.verticalGradient(
                                0f to mix.tint.copy(alpha = if (mix.artworkUrl.isNotBlank()) 0.42f else 0.90f),
                                1f to mix.tint.copy(alpha = if (mix.artworkUrl.isNotBlank()) 0.88f else 1f)
                            )
                        )
                    )
                    if (mix.id == "favorites") {
                        Icon(
                            Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.align(Alignment.TopEnd).padding(12.dp).size(20.dp)
                        )
                    }
                    Column(
                        modifier = Modifier.align(Alignment.BottomStart).padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(mix.title, color = Color.White, fontSize = 15.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(mix.subtitle, color = Color.White.copy(alpha = 0.86f), fontSize = 11.5.sp, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun OfflineFolderShelf(
    title: String,
    folders: List<OfflineFolderGroup>,
    onOpenFolder: (OfflineFolderGroup) -> Unit
) {
    val t = ThemeProvider.tokens
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AppleMusicSectionHeader(title)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(folders, key = { it.path }) { folder ->
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(t.cardBackground)
                        .clickable { onOpenFolder(folder) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.Folder, null, tint = t.accent, modifier = Modifier.size(22.dp))
                    Column {
                        Text(folder.name, color = t.primaryText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Text("${folder.songs.size} tracks", color = t.secondaryText, fontSize = 11.5.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun OfflineEmptyStateCard(
    onScan: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val t = ThemeProvider.tokens
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(t.cardBackground)
            .padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(Icons.Rounded.LibraryMusic, null, tint = t.accent, modifier = Modifier.size(36.dp))
        Text("No offline songs yet", color = t.primaryText, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        Text(
            "Scan your device and select folders in Settings → Audio folders to fill Home, New, Library, and Search offline.",
            color = t.secondaryText,
            fontSize = 13.sp,
            textAlign = TextAlign.Center
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilledTonalButton(onClick = onScan) { Text("Scan device") }
            TextButton(onClick = onSettings) { Text("Settings", color = t.accent) }
        }
    }
}
