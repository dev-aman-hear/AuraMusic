package com.aman.auramusic.ui.applemusic

import android.content.Intent
import androidx.activity.compose.BackHandler
import com.aman.auramusic.party.PartyConnectionMode
import com.aman.auramusic.party.PartyModeRepository
import com.aman.auramusic.party.PartyRole
import com.aman.auramusic.playback.PlaybackService
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aman.auramusic.online.model.AudioSource
import com.aman.auramusic.online.model.OnlineSong
import com.aman.auramusic.online.model.StreamingEngine
import com.aman.auramusic.online.network.piped.PipedService
import com.aman.auramusic.online.network.repository.OnlineMusicRepository
import com.aman.auramusic.online.network.repository.YouTubeArtistRepositoryImpl
import com.aman.auramusic.online.player.OnlinePlaybackManagerHolder
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Root reusable shell for the iOS 26 / 27 Apple Music–inspired Aura Music UI.
 * Uses empty/dummy track state for the UI-first phase.
 */
@Composable
fun AppleMusicShell(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val playbackManager = remember(context) { OnlinePlaybackManagerHolder.get(context) }
    val repository = remember { OnlineMusicRepository() }
    val artistRepository = remember {
        YouTubeArtistRepositoryImpl(PipedService(), repository)
    }
    val playbackState by playbackManager.playbackState.collectAsStateWithLifecycle()

    val likedSongs = remember { mutableStateListOf<OnlineSong>().apply { addAll(AppleMusicLibraryStore.loadSongs(context, "liked_songs")) } }
    val recentlyPlayedSongs = remember { mutableStateListOf<OnlineSong>().apply { addAll(AppleMusicLibraryStore.loadSongs(context, "recent_songs")) } }
    val librarySongs = remember { mutableStateListOf<OnlineSong>().apply { addAll(AppleMusicLibraryStore.loadSongs(context, "library_songs")) } }
    val downloadedSongs = remember { mutableStateListOf<OnlineSong>().apply { addAll(AppleMusicLibraryStore.loadSongs(context, "downloaded_songs")) } }
    val libraryAlbums = remember { mutableStateListOf<Pair<String, String>>().apply { addAll(AppleMusicLibraryStore.loadPairs(context, "library_albums")) } }
    val libraryPlaylists = remember { mutableStateListOf<Pair<String, String>>().apply { addAll(AppleMusicLibraryStore.loadPairs(context, "library_playlists")) } }
    val libraryArtists = remember { mutableStateListOf<Pair<String, String>>().apply { addAll(AppleMusicLibraryStore.loadPairs(context, "library_artists")) } }
    var playerStyle by remember { mutableStateOf(AppleMusicLibraryStore.loadPlayerStyle(context)) }
    var dynamicColorsEnabled by remember { mutableStateOf(AppleMusicLibraryStore.loadDynamicColors(context)) }
    var lyricBlurEnabled by remember { mutableStateOf(AppleMusicLibraryStore.loadLyricBlur(context)) }
    var lyricSize by remember { mutableStateOf(AppleMusicLibraryStore.loadLyricSize(context)) }

    LaunchedEffect(Unit) {
        ArtworkSmartCache.loadFrom(AppleMusicLibraryStore.loadArtworkCache(context))
    }

    LaunchedEffect(
        likedSongs.toList(),
        recentlyPlayedSongs.toList(),
        librarySongs.toList(),
        downloadedSongs.toList(),
        libraryAlbums.toList(),
        libraryPlaylists.toList(),
        libraryArtists.toList()
    ) {
        AppleMusicLibraryStore.saveSongs(context, "liked_songs", likedSongs)
        AppleMusicLibraryStore.saveSongs(context, "recent_songs", recentlyPlayedSongs)
        AppleMusicLibraryStore.saveSongs(context, "library_songs", librarySongs)
        AppleMusicLibraryStore.saveSongs(context, "downloaded_songs", downloadedSongs)
        AppleMusicLibraryStore.savePairs(context, "library_albums", libraryAlbums)
        AppleMusicLibraryStore.savePairs(context, "library_playlists", libraryPlaylists)
        AppleMusicLibraryStore.savePairs(context, "library_artists", libraryArtists)
        AppleMusicLibraryStore.saveArtworkCache(context, ArtworkSmartCache.snapshot())
    }

    var liveTrendingSongs by remember { mutableStateOf<List<OnlineSong>>(emptyList()) }
    var randomArtists by remember { mutableStateOf<List<Pair<String, String?>>>(emptyList()) }
    var detailSongs by remember { mutableStateOf<List<OnlineSong>>(emptyList()) }
    var sectionSongs by remember { mutableStateOf<List<OnlineSong>>(emptyList()) }
    var artistPortraitUrl by remember { mutableStateOf<String?>(null) }
    var isDetailLoading by remember { mutableStateOf(false) }

    LaunchedEffect(playbackState.currentSong?.id) {
        val song = playbackState.currentSong ?: return@LaunchedEffect
        recentlyPlayedSongs.removeAll { it.id == song.id }
        recentlyPlayedSongs.add(0, song)
        if (recentlyPlayedSongs.size > 20) {
            recentlyPlayedSongs.removeAt(recentlyPlayedSongs.lastIndex)
        }
    }

    var openSection by remember { mutableStateOf<String?>(null) }
    var openSettings by remember { mutableStateOf(false) }
    var openPartyMode by remember { mutableStateOf(false) }

    val partyRepository = remember(context) { PartyModeRepository(context = context) }
    val partyState by partyRepository.state.collectAsState()
    androidx.compose.runtime.DisposableEffect(partyRepository) {
        onDispose { partyRepository.close() }
    }
    var newFeaturedSongs by remember { mutableStateOf<List<OnlineSong>>(emptyList()) }
    var newLatestReleases by remember { mutableStateOf<List<OnlineSong>>(emptyList()) }
    var newMusicVideos by remember { mutableStateOf<List<OnlineSong>>(emptyList()) }

    LaunchedEffect(Unit) {
        if (newFeaturedSongs.isEmpty()) {
            newFeaturedSongs = runCatching {
                repository.search("New Music Friday 2026", AudioSource.YOUTUBE)
            }.getOrDefault(emptyList())
        }
        if (newLatestReleases.isEmpty()) {
            newLatestReleases = runCatching {
                repository.search("Latest New Songs Releases 2026", AudioSource.YOUTUBE)
            }.getOrDefault(emptyList())
        }
        if (newMusicVideos.isEmpty()) {
            newMusicVideos = runCatching {
                repository.search("Official Music Video 2026", AudioSource.YOUTUBE)
            }.getOrDefault(emptyList())
        }
    }

    LaunchedEffect(openSection) {
        val sec = openSection
        if (sec == null) {
            sectionSongs = emptyList()
            return@LaunchedEffect
        }
        sectionSongs = when (sec) {
            "Recently Played" -> recentlyPlayedSongs.toList()
            "Latest Releases" -> runCatching {
                repository.search("Latest New Music Releases 2026", AudioSource.YOUTUBE)
            }.getOrDefault(emptyList())
            "Music Videos" -> runCatching {
                repository.search("Official Music Video 2026", AudioSource.YOUTUBE)
            }.getOrDefault(emptyList())
            "Top 100: Global" -> {
                val queries = listOf(
                    "Top 100 Global Hits 2026",
                    "Billboard Hot 100 2026",
                    "Top Global Songs 2026",
                    "Viral 50 Global 2026",
                    "Most Played Songs 2026"
                )
                val combined = mutableListOf<OnlineSong>()
                for (q in queries) {
                    val res = runCatching { repository.search(q, AudioSource.YOUTUBE) }.getOrDefault(emptyList())
                    combined.addAll(res)
                    if (combined.distinctBy { it.id }.size >= 100) break
                }
                combined.distinctBy { it.id }.take(100)
            }
            else -> runCatching {
                repository.search(sec, AudioSource.YOUTUBE)
            }.getOrDefault(emptyList())
        }
    }

    LaunchedEffect(playbackManager) {
        playbackManager.setStreamingEngine(StreamingEngine.RIPLAY)
        var fetched = runCatching {
            repository.getTrending(AudioSource.YOUTUBE)
        }.getOrDefault(emptyList())
        if (fetched.isEmpty()) {
            fetched = runCatching {
                repository.search("Top Global Hits", AudioSource.YOUTUBE)
            }.getOrDefault(emptyList())
        }
        if (fetched.isEmpty()) {
            fetched = runCatching {
                repository.search("Pop Hits", AudioSource.YOUTUBE)
            }.getOrDefault(emptyList())
        }
        if (fetched.isNotEmpty()) {
            liveTrendingSongs = fetched
            fetched.forEach { song ->
                ArtworkSmartCache.put("${song.title}|${song.artist}", song.artworkUrl)
                ArtworkSmartCache.put(song.title, song.artworkUrl)
            }
        }
        val trendingArtists = runCatching {
            artistRepository.getTrendingArtists()
        }.getOrDefault(emptyList())
        val invalidArtistKeywords = listOf(
            "various artists", "unknown", "vevo", "topic", "official",
            "records", "entertainment", "lyrics", "audio", "video",
            "playlist", "radio", "hits", "charts", "youtube", "studio",
            "channel", "soundtrack", "remix", "karaoke", "cover",
            "fan", "club", "lofi", "lo-fi", "slowed", "reverb",
            "mashup", "unplugged", "status", "shorts", "edit",
            "production", "network", "media", "films", "creation",
            "presents", "t-series", "sony", "zee", "saregama", "tips"
        )
        fun cleanArtistName(raw: String): String =
            raw.replace(Regex("\\s*-\\s*Topic$", RegexOption.IGNORE_CASE), "").trim()
        fun artistKey(name: String): String =
            name.lowercase().replace(Regex("[^a-z0-9]"), "")
        fun isValidArtistName(name: String): Boolean {
            if (name.length !in 2..28) return false
            if (name.split(Regex("\\s+")).size > 3) return false
            if (name.any { it in listOf('[', ']', '(', ')', '|', '/', '\\') }) return false
            if (name.all { it.isDigit() || !it.isLetterOrDigit() }) return false
            val lower = name.lowercase()
            return invalidArtistKeywords.none { lower.contains(it) }
        }
        if (trendingArtists.isNotEmpty()) {
            randomArtists = trendingArtists
                .mapNotNull { artist ->
                    val cleaned = cleanArtistName(artist.name)
                    if (isValidArtistName(cleaned) && !artist.profileImageUrl.isNullOrBlank()) {
                        cleaned to artist.profileImageUrl
                    } else null
                }
                .distinctBy { artistKey(it.first) }
                .shuffled()
                .take(8)
        }
        if (randomArtists.isEmpty() && fetched.isNotEmpty()) {
            val primaryArtistRegex = Regex("\\s*(?:,|&|feat\\.?|ft\\.?|\\bx\\b|/)\\s*", RegexOption.IGNORE_CASE)
            randomArtists = fetched
                .mapNotNull { song ->
                    val raw = song.artist.split(primaryArtistRegex).firstOrNull().orEmpty()
                    val singleArtist = cleanArtistName(raw)
                    if (isValidArtistName(singleArtist) && !song.artworkUrl.isNullOrBlank()) {
                        singleArtist to song.artworkUrl
                    } else null
                }
                .distinctBy { artistKey(it.first) }
                .shuffled()
                .take(8)
        }
    }

    val homeListState = androidx.compose.foundation.lazy.rememberLazyListState()
    val newListState = androidx.compose.foundation.lazy.rememberLazyListState()
    val libraryListState = androidx.compose.foundation.lazy.rememberLazyListState()
    val searchListState = androidx.compose.foundation.lazy.rememberLazyListState()

    var selectedTab by rememberSaveable { mutableStateOf(AppleMusicTab.HOME) }
    var isPlayerExpanded by rememberSaveable { mutableStateOf(false) }
    var playerMode by rememberSaveable { mutableStateOf(PlayerSheetMode.PLAYER) }
    var isBottomBarMinimized by rememberSaveable { mutableStateOf(false) }
    var openPlaylist by remember { mutableStateOf<Pair<String, String>?>(null) }
    var openArtist by remember { mutableStateOf<String?>(null) }
    var openLibraryCategory by remember { mutableStateOf<String?>(null) }
    var optionsTrack by remember { mutableStateOf<Pair<String, String>?>(null) }

    LaunchedEffect(openPlaylist, openArtist) {
        val artist = openArtist
        val playlist = openPlaylist
        if (artist != null) {
            isDetailLoading = true
            detailSongs = emptyList()
            artistPortraitUrl = randomArtists.firstOrNull { it.first.equals(artist, ignoreCase = true) }?.second
            val catalogue = runCatching {
                artistRepository.getArtistCatalogue(artist)
            }.getOrNull()
            val portrait = runCatching {
                artistRepository.resolveArtistPortrait(artist)
            }.getOrNull()
            if (!portrait.isNullOrBlank()) {
                artistPortraitUrl = portrait
            }
            detailSongs = catalogue?.songs?.takeIf { it.isNotEmpty() }
                ?: runCatching { repository.search(artist, AudioSource.YOUTUBE) }.getOrDefault(emptyList())
            ArtworkSmartCache.put("artist:$artist", artistPortraitUrl ?: detailSongs.firstOrNull()?.artworkUrl)
            detailSongs.forEach { s -> ArtworkSmartCache.put("${s.title}|${s.artist}", s.artworkUrl) }
            AppleMusicLibraryStore.saveArtworkCache(context, ArtworkSmartCache.snapshot())
            isDetailLoading = false
        } else if (playlist != null) {
            artistPortraitUrl = null
            if (playlist.first == "Liked Songs") {
                detailSongs = likedSongs.toList()
                isDetailLoading = false
            } else {
                isDetailLoading = true
                detailSongs = emptyList()
                detailSongs = runCatching {
                    repository.search(playlist.first, AudioSource.YOUTUBE)
                }.getOrDefault(emptyList())
                ArtworkSmartCache.put("playlist:${playlist.first}", detailSongs.firstOrNull()?.artworkUrl)
                detailSongs.forEach { s -> ArtworkSmartCache.put("${s.title}|${s.artist}", s.artworkUrl) }
                AppleMusicLibraryStore.saveArtworkCache(context, ArtworkSmartCache.snapshot())
                isDetailLoading = false
            }
        } else {
            detailSongs = emptyList()
            artistPortraitUrl = null
            isDetailLoading = false
        }
    }

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<OnlineSong>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }

    LaunchedEffect(searchQuery) {
        if (searchQuery.isBlank()) {
            searchResults = emptyList()
            isSearching = false
            return@LaunchedEffect
        }
        isSearching = true
        delay(350)
        searchResults = runCatching {
            repository.search(searchQuery, AudioSource.YOUTUBE)
        }.getOrDefault(emptyList())
        isSearching = false
    }

    val playYouTubeQuery: (String, String) -> Unit = { title, artist ->
        coroutineScope.launch {
            val query = "$title $artist".trim()
            val results = runCatching {
                repository.search(query, AudioSource.YOUTUBE)
            }.getOrDefault(emptyList())
            results.firstOrNull()?.let { first ->
                playbackManager.setStreamingEngine(StreamingEngine.RIPLAY)
                playbackManager.playSong(first, results)
            }
        }
    }

    val handleNext: () -> Unit = {
        val activeQueue = if (playbackState.queue.size > 1) playbackState.queue else liveTrendingSongs
        if (activeQueue.isNotEmpty()) {
            val curIdx = activeQueue.indexOfFirst { it.id == playbackState.currentSong?.id }
            val nextIdx = if (curIdx >= 0) (curIdx + 1) % activeQueue.size else 0
            playbackManager.setStreamingEngine(StreamingEngine.RIPLAY)
            playbackManager.playSong(activeQueue[nextIdx], activeQueue)
        } else {
            playbackManager.playNext(isManual = true)
        }
    }

    val handlePrevious: () -> Unit = {
        val activeQueue = if (playbackState.queue.size > 1) playbackState.queue else liveTrendingSongs
        if (activeQueue.isNotEmpty()) {
            val curIdx = activeQueue.indexOfFirst { it.id == playbackState.currentSong?.id }
            val prevIdx = if (curIdx > 0) curIdx - 1 else activeQueue.lastIndex
            playbackManager.setStreamingEngine(StreamingEngine.RIPLAY)
            playbackManager.playSong(activeQueue[prevIdx], activeQueue)
        } else {
            playbackManager.playPrevious()
        }
    }

    val currentSong = playbackState.currentSong
    val currentSongId = currentSong?.id

    // Party Mode Host & Guest playback sync
    LaunchedEffect(
        partyState.connected,
        partyState.session?.role,
        currentSongId,
        playbackState.isPlaying,
        playbackState.currentPositionMs / 2000L
    ) {
        if (partyState.connected && partyState.session?.role == PartyRole.HOST && currentSong != null) {
            partyRepository.sendPlayback(
                songId = currentSong.id,
                title = currentSong.title,
                artist = currentSong.artist,
                artworkUrl = currentSong.artworkUrl,
                source = "YOUTUBE",
                positionMs = playbackState.currentPositionMs,
                isPlaying = playbackState.isPlaying
            )
        }
    }
    LaunchedEffect(
        partyState.connected,
        partyState.session?.role,
        partyState.playback?.songId,
        partyState.playback?.title,
        partyState.playback?.isPlaying
    ) {
        if (!partyState.connected || partyState.session?.role != PartyRole.GUEST) return@LaunchedEffect
        val remote = partyState.playback ?: return@LaunchedEffect
        if (remote.title.isBlank()) return@LaunchedEffect
        val same = currentSong?.title.equals(remote.title, ignoreCase = true) &&
            currentSong?.artist.equals(remote.artist, ignoreCase = true)
        if (!same) {
            val song = OnlineSong(
                id = remote.songId.ifBlank { "${remote.title}|${remote.artist}" },
                title = remote.title,
                artist = remote.artist,
                artworkUrl = remote.artworkUrl,
                source = AudioSource.YOUTUBE
            )
            playbackManager.setStreamingEngine(StreamingEngine.RIPLAY)
            playbackManager.playSong(song, listOf(song))
        } else if (playbackState.isPlaying != remote.isPlaying) {
            playbackManager.togglePlayPause()
        }
    }
    LaunchedEffect(currentSongId) {
        val song = currentSong ?: return@LaunchedEffect
        runCatching { context.startService(Intent(context, PlaybackService::class.java)) }
        PlaybackService.currentInstance?.startOnlinePlayback(
            song = song,
            isPlaying = playbackState.isPlaying,
            onPlayPause = { playbackManager.togglePlayPause() },
            onNext = handleNext,
            onPrevious = handlePrevious,
            onSeekTo = { pos -> playbackManager.seekTo(pos) }
        )
    }
    LaunchedEffect(playbackState.isPlaying, playbackState.currentPositionMs) {
        val song = currentSong ?: return@LaunchedEffect
        val svc = PlaybackService.currentInstance ?: return@LaunchedEffect
        if (svc.currentOnlineSong?.id != song.id) {
            svc.startOnlinePlayback(
                song = song,
                isPlaying = playbackState.isPlaying,
                onPlayPause = { playbackManager.togglePlayPause() },
                onNext = handleNext,
                onPrevious = handlePrevious,
                onSeekTo = { pos -> playbackManager.seekTo(pos) }
            )
        } else {
            svc.updateOnlinePlaybackState(
                song = song,
                isPlaying = playbackState.isPlaying,
                positionMs = playbackState.currentPositionMs,
                durationMs = playbackState.durationMs
            )
        }
    }
    val displaySong = currentSong ?: recentlyPlayedSongs.firstOrNull()
    val handleTogglePlayPause: () -> Unit = {
        if (currentSong != null) {
            playbackManager.togglePlayPause()
        } else if (displaySong != null) {
            playbackManager.setStreamingEngine(StreamingEngine.RIPLAY)
            playbackManager.playSong(displaySong, recentlyPlayedSongs.toList())
        }
    }
    val track = if (displaySong != null) {
        AppleMusicTrackUi(
            title = displaySong.title,
            artist = displaySong.artist,
            artworkUrl = displaySong.artworkUrl,
            progress = if (currentSong != null) playbackState.progress else 0f,
            currentFormatted = if (currentSong != null) playbackState.currentPositionFormatted else "0:00",
            durationFormatted = if (currentSong != null) playbackState.durationFormatted else "0:00",
            isPlaying = currentSong != null && playbackState.isPlaying,
            isBuffering = currentSong != null && playbackState.isBuffering
        )
    } else {
        AppleMusicTrackUi(
            title = "Not Playing",
            artist = "Search or tap a song on YouTube Music",
            isPlaying = false
        )
    }

    BackHandler(enabled = isPlayerExpanded || openPlaylist != null || openArtist != null || openSection != null || openLibraryCategory != null || openSettings || openPartyMode) {
        when {
            isPlayerExpanded && playerMode != PlayerSheetMode.PLAYER -> playerMode = PlayerSheetMode.PLAYER
            isPlayerExpanded -> isPlayerExpanded = false
            openPartyMode -> openPartyMode = false
            openSettings -> openSettings = false
            openArtist != null -> openArtist = null
            openPlaylist != null -> openPlaylist = null
            openSection != null -> openSection = null
            openLibraryCategory != null -> openLibraryCategory = null
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF14141B),
                        AppleMusicTokens.BackgroundPrimary
                    )
                )
            )
    ) {
        val bottomOverlayPadding = PaddingValues(bottom = 160.dp)
        val activeArtist = openArtist
        val activePlaylist = openPlaylist
        val activeSection = openSection
        val activeLibraryCategory = openLibraryCategory

        when {
            openPartyMode -> AppleMusicPartyPage(
                partyState = partyState,
                isOnlineConfigured = partyRepository.isConfigured(),
                contentPadding = bottomOverlayPadding,
                onBack = { openPartyMode = false },
                onStartDiscovery = { partyRepository.startLocalDiscovery() },
                onStopDiscovery = { partyRepository.stopLocalDiscovery() },
                onCreateParty = { mode, name ->
                    coroutineScope.launch {
                        if (mode == PartyConnectionMode.LOCAL_WIFI) partyRepository.createLocalParty(name)
                        else partyRepository.createParty(name)
                    }
                },
                onJoinParty = { mode, hostIp, code, name ->
                    coroutineScope.launch {
                        if (mode == PartyConnectionMode.LOCAL_WIFI) partyRepository.joinLocalParty(hostIp, code, name)
                        else partyRepository.joinParty(code, name)
                    }
                },
                onLeaveParty = { partyRepository.leaveParty() },
                onRequestSong = { title, artist -> partyRepository.requestSong(title, artist, "YOUTUBE") },
                onRespondRequest = { req, approved ->
                    partyRepository.respondToRequest(req.requestId, approved)
                    if (approved) playYouTubeQuery(req.title, req.artist)
                },
                onSyncCurrentSong = {
                    val song = currentSong
                    if (song != null) {
                        partyRepository.sendPlayback(
                            songId = song.id,
                            title = song.title,
                            artist = song.artist,
                            artworkUrl = song.artworkUrl,
                            source = "YOUTUBE",
                            positionMs = playbackState.currentPositionMs,
                            isPlaying = playbackState.isPlaying
                        )
                    }
                }
            )
            openSettings -> AppleMusicSettingsPage(
                contentPadding = bottomOverlayPadding,
                onBack = { openSettings = false },
                playerStyle = playerStyle,
                onPlayerStyleChange = {
                    playerStyle = it
                    AppleMusicLibraryStore.savePlayerStyle(context, it)
                },
                dynamicColorsEnabled = dynamicColorsEnabled,
                onDynamicColorsChange = {
                    dynamicColorsEnabled = it
                    AppleMusicLibraryStore.saveDynamicColors(context, it)
                },
                lyricBlurEnabled = lyricBlurEnabled,
                onLyricBlurChange = {
                    lyricBlurEnabled = it
                    AppleMusicLibraryStore.saveLyricBlur(context, it)
                },
                lyricSize = lyricSize,
                onLyricSizeChange = {
                    lyricSize = it
                    AppleMusicLibraryStore.saveLyricSize(context, it)
                },
                onOpenPartyMode = {
                    openSettings = false
                    openPartyMode = true
                }
            )
            activeArtist != null -> {
                val isArtistSaved = libraryArtists.any { it.first.equals(activeArtist, ignoreCase = true) }
                ArtistDetailPage(
                    artistName = activeArtist,
                    contentPadding = bottomOverlayPadding,
                    onBack = { openArtist = null },
                    onSongClick = { title, artist ->
                        playYouTubeQuery(title, artist)
                    },
                    onPlaylistClick = { title, subtitle ->
                        openArtist = null
                        openPlaylist = title to subtitle
                    },
                    artistPortraitUrl = artistPortraitUrl,
                    isSavedArtist = isArtistSaved,
                    onToggleSaveArtist = {
                        val existing = libraryArtists.indexOfFirst { it.first.equals(activeArtist, ignoreCase = true) }
                        if (existing >= 0) {
                            libraryArtists.removeAt(existing)
                        } else {
                            libraryArtists.add(0, activeArtist to (artistPortraitUrl ?: ""))
                        }
                    },
                    liveSongs = detailSongs,
                    isLoading = isDetailLoading,
                    onOnlineSongClick = { song, queue ->
                        playbackManager.setStreamingEngine(StreamingEngine.RIPLAY)
                        playbackManager.playSong(song, queue)
                    },
                    onMoreClick = { title, artist ->
                        optionsTrack = title to artist
                    }
                )
            }
            activePlaylist != null -> {
                val isLibFolder = activePlaylist.first in setOf("Liked Songs", "Songs", "Downloaded")
                val isAlbum = activePlaylist.second.contains("Album", ignoreCase = true) ||
                    activePlaylist.second.contains("Single", ignoreCase = true)
                val targetList = if (isAlbum) libraryAlbums else libraryPlaylists
                val isSaved = targetList.any { it.first.equals(activePlaylist.first, ignoreCase = true) }
                val folderSongs = when (activePlaylist.first) {
                    "Liked Songs" -> likedSongs.toList()
                    "Songs" -> librarySongs.toList()
                    "Downloaded" -> downloadedSongs.toList()
                    else -> detailSongs
                }
                PlaylistDetailPage(
                    title = activePlaylist.first,
                    subtitle = activePlaylist.second,
                    contentPadding = bottomOverlayPadding,
                    onBack = { openPlaylist = null },
                    onSongClick = { title, artist ->
                        playYouTubeQuery(title, artist)
                    },
                    liveSongs = folderSongs,
                    isLoading = if (isLibFolder) false else isDetailLoading,
                    isLibraryFolder = isLibFolder,
                    isSavedInLibrary = isSaved,
                    onToggleSaveInLibrary = if (isLibFolder) null else {
                        {
                            val idx = targetList.indexOfFirst { it.first.equals(activePlaylist.first, ignoreCase = true) }
                            if (idx >= 0) {
                                targetList.removeAt(idx)
                            } else {
                                targetList.add(0, activePlaylist)
                            }
                        }
                    },
                    onOnlineSongClick = { song, queue ->
                        playbackManager.setStreamingEngine(StreamingEngine.RIPLAY)
                        playbackManager.playSong(song, queue)
                    },
                    onMoreClick = { title, artist ->
                        optionsTrack = title to artist
                    }
                )
            }
            activeLibraryCategory != null -> when (activeLibraryCategory) {
                "Albums" -> LibraryCollectionPage(
                    title = "Albums",
                    itemsList = libraryAlbums.toList(),
                    contentPadding = bottomOverlayPadding,
                    onBack = { openLibraryCategory = null },
                    onItemClick = { title, sub -> openPlaylist = title to sub },
                    onRemoveItem = { libraryAlbums.remove(it) },
                    onImportLink = { url, customTitle ->
                        val listId = Regex("[?&]list=([^&]+)").find(url)?.groupValues?.getOrNull(1)
                        val name = customTitle.ifBlank { listId?.let { "Album ($it)" } ?: "Imported Album" }
                        val item = name to "YouTube Music"
                        if (!libraryAlbums.contains(item)) libraryAlbums.add(0, item)
                    }
                )
                "Playlists" -> LibraryCollectionPage(
                    title = "Playlists",
                    itemsList = libraryPlaylists.toList(),
                    contentPadding = bottomOverlayPadding,
                    onBack = { openLibraryCategory = null },
                    onItemClick = { title, sub -> openPlaylist = title to sub },
                    onRemoveItem = { libraryPlaylists.remove(it) },
                    onImportLink = { url, customTitle ->
                        val listId = Regex("[?&]list=([^&]+)").find(url)?.groupValues?.getOrNull(1)
                        val name = customTitle.ifBlank { listId?.let { "Playlist ($it)" } ?: "Imported Playlist" }
                        val item = name to "YouTube Music"
                        if (!libraryPlaylists.contains(item)) libraryPlaylists.add(0, item)
                    }
                )
                "Artists" -> LibraryCollectionPage(
                    title = "Artists",
                    itemsList = libraryArtists.toList(),
                    contentPadding = bottomOverlayPadding,
                    onBack = { openLibraryCategory = null },
                    onItemClick = { artistName, _ -> openArtist = artistName },
                    onRemoveItem = { libraryArtists.remove(it) },
                    isArtistCollection = true
                )
                else -> {
                    val catSongs = when (activeLibraryCategory) {
                        "Songs" -> librarySongs.toList()
                        "Downloaded" -> downloadedSongs.toList()
                        else -> emptyList()
                    }
                    PlaylistDetailPage(
                        title = activeLibraryCategory,
                        subtitle = "${catSongs.size} Songs",
                        contentPadding = bottomOverlayPadding,
                        onBack = { openLibraryCategory = null },
                        onSongClick = { title, artist -> playYouTubeQuery(title, artist) },
                        liveSongs = catSongs,
                        isLibraryFolder = true,
                        onOnlineSongClick = { song, queue ->
                            playbackManager.setStreamingEngine(StreamingEngine.RIPLAY)
                            playbackManager.playSong(song, queue)
                        },
                        onMoreClick = { title, artist ->
                            optionsTrack = title to artist
                        }
                    )
                }
            }
            activeSection != null -> if (activeSection == "Top 100: Global") {
                PlaylistDetailPage(
                    title = "Top 100: Global",
                    subtitle = "Global Top 100 • YouTube Music",
                    contentPadding = bottomOverlayPadding,
                    onBack = { openSection = null },
                    onSongClick = { title, artist -> playYouTubeQuery(title, artist) },
                    liveSongs = sectionSongs.ifEmpty { liveTrendingSongs },
                    onOnlineSongClick = { song, queue ->
                        playbackManager.setStreamingEngine(StreamingEngine.RIPLAY)
                        playbackManager.playSong(song, queue)
                    },
                    onMoreClick = { title, artist -> optionsTrack = title to artist }
                )
            } else {
                SectionSeeAllPage(
                    sectionTitle = activeSection,
                    contentPadding = bottomOverlayPadding,
                    onBack = { openSection = null },
                    onItemClick = { title, subtitle ->
                        when {
                            activeSection.contains("Artist", ignoreCase = true) -> {
                                openArtist = title
                            }
                            activeSection == "Latest Releases" ||
                                activeSection == "Recently Played" ||
                                activeSection == "Music Videos" -> {
                                playYouTubeQuery(title, subtitle)
                            }
                            else -> {
                                openPlaylist = title to subtitle
                            }
                        }
                    },
                    liveSongs = sectionSongs.ifEmpty {
                        if (activeSection == "Recently Played") recentlyPlayedSongs.toList() else emptyList()
                    },
                    liveArtists = randomArtists,
                    onOnlineSongClick = { song, queue ->
                        playbackManager.setStreamingEngine(StreamingEngine.RIPLAY)
                        playbackManager.playSong(song, queue)
                    }
                )
            }
            selectedTab == AppleMusicTab.HOME -> AppleMusicHomePage(
                contentPadding = bottomOverlayPadding,
                onHeroClick = { title, subtitle ->
                    openPlaylist = title to subtitle
                },
                onCardClick = { title, subtitle ->
                    openPlaylist = title to subtitle
                },
                liveSongs = liveTrendingSongs,
                recentlyPlayedSongs = recentlyPlayedSongs,
                liveArtists = randomArtists,
                onOnlineSongClick = { song, queue ->
                    playbackManager.setStreamingEngine(StreamingEngine.RIPLAY)
                    playbackManager.playSong(song, queue)
                },
                onArtistClick = { artistName ->
                    openArtist = artistName
                },
                onSectionClick = { sectionTitle ->
                    openSection = sectionTitle
                },
                onScrollMinimizeChange = { minimized ->
                    isBottomBarMinimized = minimized
                },
                onProfileClick = { openSettings = true },
                listState = homeListState
            )
            selectedTab == AppleMusicTab.NEW -> AppleMusicNewPage(
                contentPadding = bottomOverlayPadding,
                onSongClick = { title, artist ->
                    playYouTubeQuery(title, artist)
                },
                onPlaylistClick = { title, subtitle ->
                    openPlaylist = title to subtitle
                },
                liveSongs = liveTrendingSongs,
                featuredSongs = newFeaturedSongs,
                latestReleaseSongs = newLatestReleases,
                musicVideoSongs = newMusicVideos,
                onOnlineSongClick = { song, queue ->
                    playbackManager.setStreamingEngine(StreamingEngine.RIPLAY)
                    playbackManager.playSong(song, queue)
                },
                onMoreClick = { title, artist ->
                    optionsTrack = title to artist
                },
                onSectionClick = { sectionTitle ->
                    openSection = sectionTitle
                },
                onScrollMinimizeChange = { minimized ->
                    isBottomBarMinimized = minimized
                },
                onProfileClick = { openSettings = true },
                listState = newListState
            )
            selectedTab == AppleMusicTab.LIBRARY -> AppleMusicLibraryPage(
                contentPadding = bottomOverlayPadding,
                onPlaylistClick = { title, subtitle ->
                    openPlaylist = title to subtitle
                },
                onCategoryClick = { category ->
                    openLibraryCategory = category
                },
                likedSongs = likedSongs,
                onOpenLikedSongs = {
                    openPlaylist = "Liked Songs" to "${likedSongs.size} Songs"
                },
                onScrollMinimizeChange = { minimized ->
                    isBottomBarMinimized = minimized
                },
                onProfileClick = { openSettings = true },
                listState = libraryListState
            )
            selectedTab == AppleMusicTab.SEARCH -> AppleMusicSearchPage(
                contentPadding = bottomOverlayPadding,
                onCategoryClick = { title, subtitle ->
                    openPlaylist = title to subtitle
                },
                searchQuery = searchQuery,
                onSearchQueryChange = { searchQuery = it },
                searchResults = searchResults,
                isSearching = isSearching,
                onOnlineSongClick = { song, queue ->
                    playbackManager.setStreamingEngine(StreamingEngine.RIPLAY)
                    playbackManager.playSong(song, queue)
                },
                onMoreClick = { title, artist ->
                    optionsTrack = title to artist
                },
                onArtistClick = { artistName ->
                    openArtist = artistName
                },
                onScrollMinimizeChange = { minimized ->
                    isBottomBarMinimized = minimized
                },
                onProfileClick = { openSettings = true },
                listState = searchListState
            )
        }

        // Floating MiniPlayer + Liquid Glass Bottom Bar + Circular Search Button (simple, zero-glitch transition)
        AnimatedContent(
            targetState = isBottomBarMinimized,
            transitionSpec = {
                fadeIn(tween(180)) togetherWith fadeOut(tween(120))
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            label = "bottom_chrome"
        ) { minimized ->
            Column(modifier = Modifier.fillMaxWidth()) {
                if (!minimized) {
                    AppleMusicMiniPlayer(
                        track = track,
                        onExpand = {
                            playerMode = PlayerSheetMode.PLAYER
                            isPlayerExpanded = true
                        },
                        onTogglePlayPause = handleTogglePlayPause,
                        onNext = handleNext
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppleMusicBottomBar(
                        selectedTab = selectedTab,
                        isMinimized = minimized,
                        onSelectTab = { tab ->
                            val hadSubPage = openPlaylist != null || openArtist != null || openSection != null || openLibraryCategory != null || openSettings || openPartyMode
                            openPlaylist = null
                            openArtist = null
                            openSection = null
                            openLibraryCategory = null
                            openSettings = false
                            openPartyMode = false
                            if (tab == selectedTab && !hadSubPage) {
                                isBottomBarMinimized = true
                            } else {
                                selectedTab = tab
                                isBottomBarMinimized = false
                            }
                        },
                        onExpandFromMinimized = {
                            if (selectedTab == AppleMusicTab.SEARCH) {
                                openPlaylist = null
                                openArtist = null
                                openSection = null
                                openLibraryCategory = null
                                openSettings = false
                                openPartyMode = false
                                selectedTab = AppleMusicTab.HOME
                            }
                            isBottomBarMinimized = false
                        },
                        modifier = if (minimized) {
                            Modifier.width(AppleMusicTokens.BottomBarHeight)
                        } else {
                            Modifier.weight(1f)
                        }
                    )

                    if (minimized) {
                        AppleMusicMiniPlayer(
                            track = track,
                            onExpand = {
                                playerMode = PlayerSheetMode.PLAYER
                                isPlayerExpanded = true
                            },
                            onTogglePlayPause = handleTogglePlayPause,
                            onNext = handleNext,
                            isCompact = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    AppleMusicSearchCircleButton(
                        isSelected = selectedTab == AppleMusicTab.SEARCH,
                        onClick = {
                            openPlaylist = null
                            openArtist = null
                            openSection = null
                            openLibraryCategory = null
                            openSettings = false
                            openPartyMode = false
                            selectedTab = AppleMusicTab.SEARCH
                            isBottomBarMinimized = false
                        }
                    )
                }
            }
        }

        // Fullscreen Player + Lyrics + Queue
        AnimatedVisibility(
            visible = isPlayerExpanded,
            enter = slideInVertically(
                initialOffsetY = { it },
                animationSpec = tween(280)
            ) + fadeIn(tween(200)),
            exit = slideOutVertically(
                targetOffsetY = { it },
                animationSpec = tween(240)
            ) + fadeOut(tween(180))
        ) {
            val isCurrentFavorite = currentSong != null && likedSongs.any { it.id == currentSong.id }
            AppleMusicPlayerSheet(
                track = track,
                mode = playerMode,
                onModeChange = { playerMode = it },
                onDismiss = { isPlayerExpanded = false },
                onTogglePlayPause = handleTogglePlayPause,
                onPrevious = handlePrevious,
                onNext = handleNext,
                onSeek = { fraction -> playbackManager.seekToFraction(fraction) },
                isFavorite = isCurrentFavorite,
                onToggleFavorite = {
                    val active = currentSong
                    if (active != null) {
                        val existingIdx = likedSongs.indexOfFirst { it.id == active.id }
                        if (existingIdx >= 0) {
                            likedSongs.removeAt(existingIdx)
                        } else {
                            likedSongs.add(0, active)
                        }
                    }
                },
                isShuffleEnabled = playbackState.isShuffleEnabled,
                isRepeatEnabled = playbackState.isRepeatEnabled,
                isRepeatOne = playbackState.repeatMode.name == "ONE",
                onToggleShuffle = { playbackManager.toggleShuffle() },
                onToggleRepeat = { playbackManager.toggleRepeat() },
                lyricsLines = playbackState.currentLyrics?.let { lyrics ->
                    if (lyrics.lines.isNotEmpty()) {
                        lyrics.lines.map { it.lineText }
                    } else {
                        lyrics.plainLyrics?.lines()?.filter { it.isNotBlank() }.orEmpty()
                    }
                }.orEmpty(),
                activeLyricsIndex = playbackState.activeLyricsLineIndex,
                lyricTimestampsMs = playbackState.currentLyrics?.lines?.map { it.startMs }.orEmpty(),
                isLoadingLyrics = playbackState.isLoadingLyrics,
                onSeekToLyricMs = { ms -> playbackManager.seekTo(ms) },
                lyricBlurEnabled = lyricBlurEnabled,
                lyricSize = lyricSize,
                queueSongs = playbackState.queue.map {
                    AppleMusicTrackUi(
                        title = it.title,
                        artist = it.artist,
                        artworkUrl = it.artworkUrl
                    )
                },
                onQueueItemClick = { index ->
                    val target = playbackState.queue.getOrNull(index)
                    if (target != null) {
                        playbackManager.playSong(target, playbackState.queue)
                    }
                },
                onArtistClick = { artistName ->
                    isPlayerExpanded = false
                    openArtist = artistName
                },
                onMoreClick = {
                    optionsTrack = track.title to track.artist
                },
                playerStyle = playerStyle,
                dynamicColorsEnabled = dynamicColorsEnabled
            )
        }

        // Global 3-dot Track Options Sheet (works everywhere in the app)
        optionsTrack?.let { (optTitle, optArtist) ->
            val matchedOnline = (if (currentSong?.title == optTitle) currentSong else null)
                ?: liveTrendingSongs.firstOrNull { it.title == optTitle }
                ?: detailSongs.firstOrNull { it.title == optTitle }
                ?: searchResults.firstOrNull { it.title == optTitle }
                ?: OnlineSong(
                    id = "yt_${optTitle}_${optArtist}".hashCode().toString(),
                    title = optTitle,
                    artist = optArtist,
                    artworkUrl = track.artworkUrl.orEmpty()
                )
            val isInSongs = librarySongs.any { it.title == optTitle && it.artist == optArtist }
            val isLiked = likedSongs.any { it.title == optTitle && it.artist == optArtist }
            val isDownloaded = downloadedSongs.any { it.title == optTitle && it.artist == optArtist }

            AppleMusicTrackOptionsSheet(
                title = optTitle,
                artist = optArtist,
                isInSongs = isInSongs,
                isLiked = isLiked,
                isDownloaded = isDownloaded,
                showQueueActions = !isPlayerExpanded,
                showAddToSongs = !(openArtist != null && optArtist == "Artist") && openPlaylist == null,
                showGoToArtist = (openArtist == null),
                onDismiss = { optionsTrack = null },
                onPlayNext = { playYouTubeQuery(optTitle, optArtist) },
                onAddToQueue = { playYouTubeQuery(optTitle, optArtist) },
                onToggleInSongs = {
                    val idx = librarySongs.indexOfFirst { it.title == optTitle && it.artist == optArtist }
                    if (idx >= 0) librarySongs.removeAt(idx) else librarySongs.add(0, matchedOnline)
                },
                onToggleLiked = {
                    val idx = likedSongs.indexOfFirst { it.title == optTitle && it.artist == optArtist }
                    if (idx >= 0) likedSongs.removeAt(idx) else likedSongs.add(0, matchedOnline)
                },
                onToggleDownload = {
                    val idx = downloadedSongs.indexOfFirst { it.title == optTitle && it.artist == optArtist }
                    if (idx >= 0) downloadedSongs.removeAt(idx) else {
                        ArtworkSmartCache.put("${matchedOnline.title}|${matchedOnline.artist}", matchedOnline.artworkUrl)
                        downloadedSongs.add(0, matchedOnline)
                    }
                },
                onGoToArtist = {
                    isPlayerExpanded = false
                    openArtist = optArtist
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
