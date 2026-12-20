package com.aman.auramusic.ui.applemusic

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import com.aman.auramusic.data.model.ThemeMode
import com.aman.auramusic.party.PartyConnectionMode
import com.aman.auramusic.party.PartyModeRepository
import com.aman.auramusic.party.PartyRole
import com.aman.auramusic.playback.PlaybackService
import com.aman.auramusic.ui.theme.engine.AuraGlassLook
import com.aman.auramusic.ui.theme.engine.AuraGlassStyle
import com.aman.auramusic.ui.theme.engine.AuraNavStyle
import com.aman.auramusic.ui.theme.engine.AuraThemeProvider
import com.aman.auramusic.ui.theme.engine.LocalGlassBackdrop
import com.aman.auramusic.ui.theme.engine.NavBackground
import com.aman.auramusic.ui.theme.engine.NavBarStyle
import com.aman.auramusic.ui.theme.engine.NavColorSource
import com.aman.auramusic.ui.theme.engine.NavigationStudioSettings
import com.aman.auramusic.ui.theme.engine.ThemePreset
import com.aman.auramusic.ui.theme.engine.ThemeProvider
import com.aman.auramusic.ui.theme.engine.ThemeRepository
import com.aman.auramusic.ui.theme.engine.glassBackdropSource
import com.aman.auramusic.ui.theme.engine.rememberGlassBackdropState
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.input.nestedscroll.nestedScroll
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
import kotlinx.coroutines.async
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
    val downloadCoordinator = remember(context) { com.aman.auramusic.download.DownloadCoordinator(context) }
    val allDownloads by downloadCoordinator.allDownloads.collectAsStateWithLifecycle(initialValue = emptyList())
    val downloadsBySongId by downloadCoordinator.downloadsBySongId.collectAsStateWithLifecycle(initialValue = emptyMap())
    var safDownloadUri by remember { mutableStateOf(downloadCoordinator.getSafDownloadDirectory()) }
    var recommendedLibraryPlaylists by remember {
        mutableStateOf(
            listOf(
                com.aman.auramusic.online.model.OnlinePlaylist(
                    id = "RDCLAK5uy_kmPRjHDECIcuVwnKsx2Ng7fyNgFKWNJFs",
                    title = "Today's Biggest Hits",
                    subtitle = "YouTube Music",
                    source = AudioSource.YOUTUBE
                ),
                com.aman.auramusic.online.model.OnlinePlaylist(
                    id = "RDCLAK5uy_n9Fbdw7e6ap-98_A-8JYBmPv64v-Uaq1g",
                    title = "Bollywood Hitlist",
                    subtitle = "YouTube Music",
                    source = AudioSource.YOUTUBE
                ),
                com.aman.auramusic.online.model.OnlinePlaylist(
                    id = "RDCLAK5uy_kset8DisdE7LSD4TNjUqsK7_8X3X5-1Q4",
                    title = "Chill Vibes",
                    subtitle = "YouTube Music",
                    source = AudioSource.YOUTUBE
                )
            )
        )
    }
    val repository = remember(playbackManager) { playbackManager.sharedRepository }
    val artistRepository = remember(repository) {
        YouTubeArtistRepositoryImpl(PipedService(repository.httpClient), repository)
    }
    val playbackState by playbackManager.playbackState.collectAsStateWithLifecycle()
    val musicViewModel: com.aman.auramusic.viewmodel.MusicViewModel = androidx.hilt.navigation.compose.hiltViewModel()
    val appSettings by musicViewModel.settings.collectAsStateWithLifecycle()
    LaunchedEffect(appSettings.skipSilence, appSettings.gaplessEnabled, appSettings.crossfadeEnabled) {
        playbackManager.applyPlaybackSettings(
            skipSilence = appSettings.skipSilence,
            gapless = appSettings.gaplessEnabled,
            crossfade = appSettings.crossfadeEnabled
        )
    }
    val rawDeviceSongs by musicViewModel.songs.collectAsStateWithLifecycle()
    val deviceOnlineSongs = remember(rawDeviceSongs) {
        rawDeviceSongs.map { s ->
            val ext = s.filePath.substringAfterLast('.', "").lowercase()
            val mime = s.mimeType.lowercase()
            val (fmt, codec, br) = when {
                ext == "flac" || mime.contains("flac") -> Triple("FLAC", "Lossless FLAC", "Lossless")
                ext == "wav" || mime.contains("wav") -> Triple("WAV", "Hi-Res PCM", "Uncompressed")
                ext == "alac" || ext == "m4a" || mime.contains("mp4") -> Triple("AAC / ALAC", "M4A / ALAC", "Lossless / 256k")
                ext == "opus" || ext == "ogg" || mime.contains("ogg") || mime.contains("opus") -> Triple("OPUS", "Opus / OGG", "256 kbps")
                else -> Triple("MP3", "MP3 Audio", "320 kbps")
            }
            OnlineSong(
                id = "local_${s.id}",
                title = s.title,
                artist = s.artist,
                album = s.album,
                artworkUrl = s.artworkUri.orEmpty(),
                durationSeconds = (s.duration / 1000L).coerceAtLeast(0L),
                source = AudioSource.LOCAL,
                streamUrl = s.filePath.ifBlank { s.uri },
                bitrate = br,
                format = fmt,
                extractorTier = "Device Storage",
                audioCodec = codec
            )
        }
    }

    val likedSongs = remember { mutableStateListOf<OnlineSong>().apply { addAll(AppleMusicLibraryStore.loadSongs(context, "liked_songs")) } }
    val recentlyPlayedSongs = remember { mutableStateListOf<OnlineSong>().apply { addAll(AppleMusicLibraryStore.loadSongs(context, "recent_songs")) } }
    val librarySongs = remember { mutableStateListOf<OnlineSong>().apply { addAll(AppleMusicLibraryStore.loadSongs(context, "library_songs")) } }
    val libraryAlbums = remember { mutableStateListOf<Pair<String, String>>().apply { addAll(AppleMusicLibraryStore.loadPairs(context, "library_albums")) } }
    val libraryPlaylists = remember { mutableStateListOf<Pair<String, String>>().apply { addAll(AppleMusicLibraryStore.loadPairs(context, "library_playlists")) } }
    val libraryArtists = remember { mutableStateListOf<Pair<String, String>>().apply { addAll(AppleMusicLibraryStore.loadPairs(context, "library_artists")) } }
    var appSkin by remember {
        mutableStateOf(ThemeRepository.loadPreset(context).legacySkin)
    }
    var themeMode by remember {
        mutableStateOf(ThemeRepository.loadThemeMode(context))
    }
    var navBarStyle by remember {
        mutableStateOf(ThemeRepository.loadNavBarStyle(context))
    }
    var navStudioSettings by remember {
        mutableStateOf(ThemeRepository.loadNavStudioSettings(context))
    }
    var openNavigationStudio by rememberSaveable { mutableStateOf(false) }
    var glassLookLevel by remember {
        val loaded = ThemeRepository.loadGlassLookLevel(context)
        AuraGlassLook.sync(loaded)
        mutableStateOf(loaded)
    }
    var glassRefractionEnabled by remember {
        mutableStateOf(ThemeRepository.loadGlassRefraction(context))
    }
    var dynamicColorsEnabled by remember { mutableStateOf(AppleMusicLibraryStore.loadDynamicColors(context)) }
    var lyricBlurEnabled by remember { mutableStateOf(AppleMusicLibraryStore.loadLyricBlur(context)) }
    var lyricSize by remember { mutableStateOf(AppleMusicLibraryStore.loadLyricSize(context)) }

    val audioPermission = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
        android.Manifest.permission.READ_MEDIA_AUDIO
    } else {
        android.Manifest.permission.READ_EXTERNAL_STORAGE
    }
    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) musicViewModel.loadSongs()
    }
    LaunchedEffect(Unit) {
        val savedBitrate = AppleMusicLibraryStore.loadAudioQualityBitrate(context)
        playbackManager.setPreferredBitrate(savedBitrate)
        downloadCoordinator.recoverAndVerifyOnStartup()
        ArtworkSmartCache.loadFrom(AppleMusicLibraryStore.loadArtworkCache(context))
        val hasPerm = androidx.core.content.ContextCompat.checkSelfPermission(
            context,
            audioPermission
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            musicViewModel.loadSongs()
        } else {
            audioPermissionLauncher.launch(audioPermission)
        }
    }

    LaunchedEffect(
        likedSongs.toList(),
        recentlyPlayedSongs.toList(),
        librarySongs.toList(),
        libraryAlbums.toList(),
        libraryPlaylists.toList(),
        libraryArtists.toList()
    ) {
        AppleMusicLibraryStore.saveSongs(context, "liked_songs", likedSongs)
        AppleMusicLibraryStore.saveSongs(context, "recent_songs", recentlyPlayedSongs)
        AppleMusicLibraryStore.saveSongs(context, "library_songs", librarySongs)
        AppleMusicLibraryStore.savePairs(context, "library_albums", libraryAlbums)
        AppleMusicLibraryStore.savePairs(context, "library_playlists", libraryPlaylists)
        AppleMusicLibraryStore.savePairs(context, "library_artists", libraryArtists)
        AppleMusicLibraryStore.saveArtworkCache(context, ArtworkSmartCache.snapshot())
    }

    var liveTrendingSongs by remember { mutableStateOf<List<OnlineSong>>(emptyList()) }
    var randomArtists by remember { mutableStateOf<List<Pair<String, String?>>>(emptyList()) }
    var detailSongs by remember { mutableStateOf<List<OnlineSong>>(emptyList()) }
    var sectionSongs by remember { mutableStateOf<List<OnlineSong>>(emptyList()) }
    var artistAlbums by remember { mutableStateOf<List<com.aman.auramusic.online.model.OnlinePlaylist>>(emptyList()) }
    var artistPortraitUrl by remember { mutableStateOf<String?>(null) }
    var artistPickerChoices by remember { mutableStateOf<List<String>?>(null) }
    var isDetailLoading by remember { mutableStateOf(false) }

    LaunchedEffect(playbackState.currentSong?.id) {
        val song = playbackState.currentSong ?: return@LaunchedEffect
        recentlyPlayedSongs.removeAll { it.id == song.id }
        recentlyPlayedSongs.add(0, song)
        if (recentlyPlayedSongs.size > 20) {
            recentlyPlayedSongs.removeAt(recentlyPlayedSongs.lastIndex)
        }
    }

    val pipedService = remember { com.aman.auramusic.online.network.piped.PipedService() }
    LaunchedEffect(Unit) {
        coroutineScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val updatedRecs = recommendedLibraryPlaylists.map { rec ->
                val cached = ArtworkSmartCache.get("playlist:${rec.title}")
                if (!cached.isNullOrBlank()) {
                    rec.copy(artworkUrl = cached)
                } else {
                    val (pl, tracks) = runCatching { pipedService.fetchPlaylistDetails(rec.id, null) }
                        .getOrDefault(rec to emptyList())
                    val art = pl.artworkUrl.ifBlank { tracks.firstOrNull()?.artworkUrl.orEmpty() }
                    if (art.isNotBlank()) ArtworkSmartCache.put("playlist:${rec.title}", art)
                    rec.copy(artworkUrl = art)
                }
            }
            recommendedLibraryPlaylists = updatedRecs
            AppleMusicLibraryStore.saveArtworkCache(context, ArtworkSmartCache.snapshot())
        }
    }
    val authManager = remember(context) { com.aman.auramusic.auth.AuraAuthManager(context) }
    val authState by authManager.state.collectAsState()

    var openSection by remember { mutableStateOf<String?>(null) }
    var openSettings by remember { mutableStateOf(false) }
    var openPartyMode by remember { mutableStateOf(false) }

    fun syncYouTubeAccountLibrary(accessToken: String) {
        coroutineScope.launch {
            val fetchedPlaylists = runCatching {
                pipedService.fetchYouTubeDataApiPlaylists(accessToken)
            }.getOrDefault(emptyList())
            fetchedPlaylists.forEach { pl ->
                AppleMusicLibraryStore.saveImportedBrowseId(context, pl.title, pl.id)
                ArtworkSmartCache.put("playlist:${pl.title}", pl.artworkUrl)
                val pair = pl.title to "YouTube Account"
                if (libraryPlaylists.none { it.first.equals(pl.title, ignoreCase = true) }) {
                    libraryPlaylists.add(0, pair)
                }
            }
            val fetchedLikes = runCatching {
                pipedService.fetchYouTubeDataApiLikedMusic(accessToken)
            }.getOrDefault(emptyList())
            fetchedLikes.forEach { song ->
                ArtworkSmartCache.put("${song.title}|${song.artist}", song.artworkUrl)
                if (likedSongs.none { it.id == song.id }) {
                    likedSongs.add(song)
                }
            }
            AppleMusicLibraryStore.saveArtworkCache(context, ArtworkSmartCache.snapshot())
            android.widget.Toast.makeText(
                context,
                "Synced ${fetchedPlaylists.size} playlists & ${fetchedLikes.size} liked tracks",
                android.widget.Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun handleSmartYtmImport(url: String, customTitle: String) {
        val parsed = pipedService.parseSmartYtmLink(url)
        if (parsed == null) {
            android.widget.Toast.makeText(context, "Unrecognized YouTube / YTM link", android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        coroutineScope.launch {
            when (parsed) {
                is PipedService.SmartYtmLink.Song -> {
                    val song = OnlineSong(
                        id = parsed.videoId,
                        title = customTitle.ifBlank { "YouTube Track (${parsed.videoId})" },
                        artist = "YouTube Music",
                        artworkUrl = "https://i.ytimg.com/vi/${parsed.videoId}/hqdefault.jpg",
                        source = AudioSource.YOUTUBE
                    )
                    if (librarySongs.none { it.id == song.id }) {
                        librarySongs.add(0, song)
                    }
                    android.widget.Toast.makeText(context, "Added song to Library", android.widget.Toast.LENGTH_SHORT).show()
                }
                is PipedService.SmartYtmLink.Album -> {
                    val (pl, tracks) = pipedService.fetchPlaylistDetails(parsed.browseId, null)
                    val finalTitle = customTitle.ifBlank { pl.title }
                    AppleMusicLibraryStore.saveImportedBrowseId(context, finalTitle, pl.id)
                    ArtworkSmartCache.put("playlist:$finalTitle", pl.artworkUrl.ifBlank { tracks.firstOrNull()?.artworkUrl })
                    AppleMusicLibraryStore.saveArtworkCache(context, ArtworkSmartCache.snapshot())
                    val item = finalTitle to "YouTube Music Album"
                    if (libraryAlbums.none { it.first.equals(finalTitle, ignoreCase = true) }) {
                        libraryAlbums.add(0, item)
                    }
                    android.widget.Toast.makeText(context, "Added album: $finalTitle", android.widget.Toast.LENGTH_SHORT).show()
                }
                is PipedService.SmartYtmLink.Playlist -> {
                    val (pl, tracks) = pipedService.fetchPlaylistDetails(parsed.browseId, null)
                    val finalTitle = customTitle.ifBlank { pl.title }
                    AppleMusicLibraryStore.saveImportedBrowseId(context, finalTitle, pl.id)
                    ArtworkSmartCache.put("playlist:$finalTitle", pl.artworkUrl.ifBlank { tracks.firstOrNull()?.artworkUrl })
                    AppleMusicLibraryStore.saveArtworkCache(context, ArtworkSmartCache.snapshot())
                    val item = finalTitle to "YouTube Music"
                    if (libraryPlaylists.none { it.first.equals(finalTitle, ignoreCase = true) }) {
                        libraryPlaylists.add(0, item)
                    }
                    android.widget.Toast.makeText(context, "Added playlist: $finalTitle", android.widget.Toast.LENGTH_SHORT).show()
                }
                is PipedService.SmartYtmLink.Artist -> {
                    val name = customTitle.ifBlank { parsed.idOrHandle }
                    val item = name to "YouTube Music Artist"
                    if (libraryArtists.none { it.first.equals(name, ignoreCase = true) }) {
                        libraryArtists.add(0, item)
                    }
                    android.widget.Toast.makeText(context, "Added artist: $name", android.widget.Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val youtubeAuthLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { res ->
        val act = context as? Activity ?: return@rememberLauncherForActivityResult
        if (res.resultCode == Activity.RESULT_OK) {
            authManager.handleYouTubeResolutionResult(
                activity = act,
                data = res.data,
                onTokenReady = { token -> syncYouTubeAccountLibrary(token) },
                onError = { msg ->
                    android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_LONG).show()
                }
            )
        } else {
            authManager.handleYouTubeResolutionResult(act, null, {}, { msg ->
                android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
            })
        }
    }

    fun startYouTubeAuthorization() {
        val act = context as? Activity ?: return
        if (authManager.hasValidYouTubeToken()) {
            syncYouTubeAccountLibrary(authState.youtubeAccessToken)
            return
        }
        authManager.authorizeYouTube(
            activity = act,
            onNeedsResolution = { result ->
                result.pendingIntent?.intentSender?.let { sender ->
                    youtubeAuthLauncher.launch(IntentSenderRequest.Builder(sender).build())
                }
            },
            onTokenReady = { token -> syncYouTubeAccountLibrary(token) },
            onError = { msg ->
                android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_LONG).show()
            }
        )
    }

    val partyRepository = remember(context) { PartyModeRepository(context = context) }
    val partyState by partyRepository.state.collectAsState()
    androidx.compose.runtime.DisposableEffect(partyRepository) {
        onDispose { partyRepository.close() }
    }
    var newFeaturedSongs by remember { mutableStateOf<List<OnlineSong>>(emptyList()) }
    var newLatestReleases by remember { mutableStateOf<List<OnlineSong>>(emptyList()) }
    var newMusicVideos by remember { mutableStateOf<List<OnlineSong>>(emptyList()) }
    var homeFeed by remember { mutableStateOf(com.aman.auramusic.online.model.AuraHomeFeed()) }
    var exploreFeed by remember { mutableStateOf(com.aman.auramusic.online.model.AuraExploreFeed()) }

    LaunchedEffect(Unit) {
        val year = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
        val cache = com.aman.auramusic.online.cache.AuraFeedSnapshotCache

        val cachedFeatured = cache.loadSongs(context, cache.BUCKET_NEW_FEATURED)
        val cachedLatest = cache.loadSongs(context, cache.BUCKET_NEW_LATEST)
        val cachedVideos = cache.loadSongs(context, cache.BUCKET_NEW_VIDEOS)
        val cachedNewAlbums = cache.loadSongs(context, cache.BUCKET_HOME_NEW_ALBUMS)
        val cachedTopYear = cache.loadSongs(context, cache.BUCKET_HOME_TOP_YEAR)
        val cachedBestNew = cache.loadSongs(context, cache.BUCKET_HOME_BEST_NEW)
        val cachedNewWeek = cache.loadSongs(context, cache.BUCKET_HOME_NEW_THIS_WEEK)
        val cachedRecent = cache.loadSongs(context, cache.BUCKET_HOME_RECENT_RELEASES)
        val cachedEveryone = cache.loadSongs(context, cache.BUCKET_HOME_EVERYONE)
        val cachedShaadi = cache.loadSongs(context, cache.BUCKET_HOME_SHAADI)
        val cachedPlaylists = cache.loadPlaylists(context, cache.BUCKET_HOME_UPDATED_PLAYLISTS)
        val cachedSamples = cache.loadSongs(context, cache.BUCKET_EXPLORE_SAMPLES)
        val cachedPodcasts = cache.loadSongs(context, cache.BUCKET_EXPLORE_PODCASTS)
        val cachedFresh = cache.loadSongs(context, cache.BUCKET_EXPLORE_FRESH_CURRENTS)

        if (newFeaturedSongs.isEmpty() && cachedFeatured.isNotEmpty()) newFeaturedSongs = cachedFeatured
        if (newLatestReleases.isEmpty() && cachedLatest.isNotEmpty()) newLatestReleases = cachedLatest
        if (newMusicVideos.isEmpty() && cachedVideos.isNotEmpty()) newMusicVideos = cachedVideos
        homeFeed = homeFeed.copy(
            year = year,
            newAlbums = cachedNewAlbums,
            topSongsOfYear = cachedTopYear,
            bestNewSongs = cachedBestNew,
            newThisWeek = cachedNewWeek,
            recentReleases = cachedRecent,
            updatedPlaylists = cachedPlaylists,
            everyoneListening = cachedEveryone,
            shaadiSeason = cachedShaadi
        )
        exploreFeed = exploreFeed.copy(
            newReleases = cachedLatest,
            samples = cachedSamples,
            podcasts = cachedPodcasts,
            freshCurrents = cachedFresh,
            trackOfTheMoment = cachedFeatured.firstOrNull() ?: cachedFresh.firstOrNull()
        )

        suspend fun fetchAndCacheSongs(bucket: String, query: String, current: List<OnlineSong>): List<OnlineSong> {
            if (current.isNotEmpty() && cache.isFresh(context, bucket)) return current
            val fresh = runCatching {
                val combined = repository.search(query, AudioSource.ALL)
                combined.distinctBy { "${it.title.trim().lowercase()}|${it.artist.trim().lowercase()}" }.take(24)
            }.getOrDefault(emptyList())
            if (fresh.isNotEmpty()) {
                cache.saveSongs(context, bucket, fresh)
                return fresh
            }
            return current
        }

        kotlinx.coroutines.supervisorScope {
            val dFeatured = async { fetchAndCacheSongs(cache.BUCKET_NEW_FEATURED, "New Music Friday $year", newFeaturedSongs) }
            val dLatest = async { fetchAndCacheSongs(cache.BUCKET_NEW_LATEST, "Latest New Songs Releases $year", newLatestReleases) }
            val dVideos = async { fetchAndCacheSongs(cache.BUCKET_NEW_VIDEOS, "Official Music Video $year", newMusicVideos) }
            val dNewAlbums = async { fetchAndCacheSongs(cache.BUCKET_HOME_NEW_ALBUMS, "New Albums $year", cachedNewAlbums) }
            val dTopYear = async { fetchAndCacheSongs(cache.BUCKET_HOME_TOP_YEAR, "Top Songs of $year", cachedTopYear) }
            val dBestNew = async { fetchAndCacheSongs(cache.BUCKET_HOME_BEST_NEW, "Best New Songs $year", cachedBestNew) }
            val dNewWeek = async { fetchAndCacheSongs(cache.BUCKET_HOME_NEW_THIS_WEEK, "New This Week Music $year", cachedNewWeek) }
            val dRecent = async { fetchAndCacheSongs(cache.BUCKET_HOME_RECENT_RELEASES, "Recent Releases Hits $year", cachedRecent) }
            val dEveryone = async { fetchAndCacheSongs(cache.BUCKET_HOME_EVERYONE, "Viral Everyone Listening Hits $year", cachedEveryone) }
            val dShaadi = async { fetchAndCacheSongs(cache.BUCKET_HOME_SHAADI, "Shaadi Wedding Party Songs Bollywood", cachedShaadi) }
            val dSamples = async { fetchAndCacheSongs(cache.BUCKET_EXPLORE_SAMPLES, "Trending Shorts Viral Hooks $year", cachedSamples) }
            val dPodcasts = async { fetchAndCacheSongs(cache.BUCKET_EXPLORE_PODCASTS, "Music Podcast Interview Episode", cachedPodcasts) }
            val dFresh = async { fetchAndCacheSongs(cache.BUCKET_EXPLORE_FRESH_CURRENTS, "Fresh Indie Pop Releases $year", cachedFresh) }
            val dPlaylists = async {
                if (cachedPlaylists.isNotEmpty() && cache.isFresh(context, cache.BUCKET_HOME_UPDATED_PLAYLISTS)) cachedPlaylists
                else {
                    val fetchedPlaylists = runCatching { repository.getCuratedPlaylists(AudioSource.ALL) }.getOrDefault(emptyList())
                    if (fetchedPlaylists.isNotEmpty()) {
                        cache.savePlaylists(context, cache.BUCKET_HOME_UPDATED_PLAYLISTS, fetchedPlaylists)
                        fetchedPlaylists
                    } else cachedPlaylists
                }
            }

            val featured = dFeatured.await()
            val latest = dLatest.await()
            val videos = dVideos.await()
            val albums = dNewAlbums.await()
            val topYear = dTopYear.await()
            val bestNew = dBestNew.await()
            val newWeek = dNewWeek.await()
            val recent = dRecent.await()
            val everyone = dEveryone.await()
            val shaadi = dShaadi.await()
            val samples = dSamples.await()
            val podcasts = dPodcasts.await()
            val fresh = dFresh.await()
            val playlists = dPlaylists.await()

            if (featured.isNotEmpty()) newFeaturedSongs = featured
            if (latest.isNotEmpty()) newLatestReleases = latest
            if (videos.isNotEmpty()) newMusicVideos = videos
            homeFeed = homeFeed.copy(
                year = year,
                newAlbums = albums,
                topSongsOfYear = topYear,
                bestNewSongs = bestNew,
                newThisWeek = newWeek,
                recentReleases = recent,
                updatedPlaylists = playlists,
                everyoneListening = everyone,
                shaadiSeason = shaadi
            )
            exploreFeed = exploreFeed.copy(
                newReleases = latest,
                samples = samples,
                podcasts = podcasts,
                freshCurrents = fresh,
                trackOfTheMoment = featured.firstOrNull() ?: fresh.firstOrNull() ?: topYear.firstOrNull()
            )
        }
    }

    val effectiveHomeFeed = remember(homeFeed, liveTrendingSongs) {
        val dailyPool = (liveTrendingSongs + homeFeed.topSongsOfYear).distinctBy { it.id }
        homeFeed.copy(
            trendingSongs = liveTrendingSongs.ifEmpty { homeFeed.topSongsOfYear },
            dailyTop100 = dailyPool
        )
    }
    val effectiveExploreFeed = remember(exploreFeed, newLatestReleases, liveTrendingSongs) {
        exploreFeed.copy(
            newReleases = exploreFeed.newReleases.ifEmpty { newLatestReleases },
            trackOfTheMoment = exploreFeed.trackOfTheMoment ?: liveTrendingSongs.firstOrNull()
        )
    }

    LaunchedEffect(openSection) {
        val sec = openSection
        if (sec == null) {
            sectionSongs = emptyList()
            return@LaunchedEffect
        }
        val year = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
        sectionSongs = when (sec) {
            "Recently Played" -> recentlyPlayedSongs.toList()
            "New Albums" -> effectiveHomeFeed.newAlbums.ifEmpty { runCatching { repository.search("New Albums $year", AudioSource.ALL) }.getOrDefault(emptyList()) }
            "Top Songs of $year" -> effectiveHomeFeed.topSongsOfYear.ifEmpty { runCatching { repository.search("Top Songs of $year", AudioSource.ALL) }.getOrDefault(emptyList()) }
            "Best New Songs" -> effectiveHomeFeed.bestNewSongs.ifEmpty { runCatching { repository.search("Best New Songs $year", AudioSource.ALL) }.getOrDefault(emptyList()) }
            "New This Week" -> effectiveHomeFeed.newThisWeek.ifEmpty { runCatching { repository.search("New This Week Music $year", AudioSource.ALL) }.getOrDefault(emptyList()) }
            "Recent Releases", "Latest Releases", "New Releases" -> effectiveHomeFeed.recentReleases.ifEmpty { newLatestReleases }.ifEmpty {
                runCatching { repository.search("Latest New Music Releases $year", AudioSource.ALL) }.getOrDefault(emptyList())
            }
            "Trending Songs" -> effectiveHomeFeed.trendingSongs
            "Everyone's Listening To" -> effectiveHomeFeed.everyoneListening
            "Shaadi Season" -> effectiveHomeFeed.shaadiSeason.ifEmpty { runCatching { repository.search("Shaadi Wedding Party Songs", AudioSource.ALL) }.getOrDefault(emptyList()) }
            "Samples" -> effectiveExploreFeed.samples
            "Podcasts" -> effectiveExploreFeed.podcasts
            "Fresh Currents" -> effectiveExploreFeed.freshCurrents
            "Music Videos" -> runCatching {
                repository.search("Official Music Video $year", AudioSource.YOUTUBE)
            }.getOrDefault(emptyList())
            "Top 100: Global", "Daily Top 100" -> {
                val queries = listOf(
                    "Top 100 Global Hits $year",
                    "Billboard Hot 100 $year",
                    "Top Global Songs $year",
                    "Viral 50 Global $year",
                    "Most Played Songs $year"
                )
                val combined = mutableListOf<OnlineSong>()
                for (q in queries) {
                    val res = runCatching { repository.search(q, AudioSource.ALL) }.getOrDefault(emptyList())
                    combined.addAll(res)
                    if (combined.distinctBy { it.id }.size >= 100) break
                }
                combined.distinctBy { it.id }.take(100)
            }
            else -> runCatching {
                val cleanQuery = sec.removePrefix("City Charts: ").removePrefix("Mood Journey: ")
                repository.search("$cleanQuery Top Hits $year", AudioSource.ALL)
            }.getOrDefault(emptyList())
        }
    }

    LaunchedEffect(playbackManager) {
        playbackManager.setStreamingEngine(StreamingEngine.RIPLAY)
        val cachedHome = com.aman.auramusic.online.cache.AuraFeedSnapshotCache.loadSongs(
            context, com.aman.auramusic.online.cache.AuraFeedSnapshotCache.BUCKET_HOME_TRENDING
        )
        if (liveTrendingSongs.isEmpty() && cachedHome.isNotEmpty()) {
            liveTrendingSongs = cachedHome
            cachedHome.forEach { song ->
                ArtworkSmartCache.put("${song.title}|${song.artist}", song.artworkUrl)
                ArtworkSmartCache.put(song.title, song.artworkUrl)
            }
        }
        val cachedArtists = com.aman.auramusic.online.cache.AuraFeedSnapshotCache.loadArtists(context)
        if (randomArtists.isEmpty() && cachedArtists.isNotEmpty()) {
            randomArtists = cachedArtists
        }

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
            com.aman.auramusic.online.cache.AuraFeedSnapshotCache.saveSongs(
                context, com.aman.auramusic.online.cache.AuraFeedSnapshotCache.BUCKET_HOME_TRENDING, fetched
            )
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
            val mappedArtists = trendingArtists
                .mapNotNull { artist ->
                    val cleaned = cleanArtistName(artist.name)
                    if (isValidArtistName(cleaned) && !artist.profileImageUrl.isNullOrBlank()) {
                        cleaned to artist.profileImageUrl
                    } else null
                }
                .distinctBy { artistKey(it.first) }
                .shuffled()
                .take(8)
            randomArtists = mappedArtists
            com.aman.auramusic.online.cache.AuraFeedSnapshotCache.saveArtists(context, mappedArtists)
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
    val artistsListState = androidx.compose.foundation.lazy.rememberLazyListState()
    val searchListState = androidx.compose.foundation.lazy.rememberLazyListState()

    var selectedTab by rememberSaveable { mutableStateOf(AppleMusicTab.HOME) }
    var isPlayerExpanded by rememberSaveable { mutableStateOf(false) }
    var playerMode by rememberSaveable { mutableStateOf(PlayerSheetMode.PLAYER) }
    val dockScrollState = rememberAuraDockScrollState()
    val dockCompaction by dockScrollState.animatedCompaction()
    var openPlaylist by remember { mutableStateOf<Pair<String, String>?>(null) }
    var openArtist by remember { mutableStateOf<String?>(null) }
    fun navigateToArtist(rawArtist: String) {
        val parts = rawArtist.split(",", "&", "feat.", "Feat.", "ft.", "Ft.")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
        if (parts.size > 1) {
            artistPickerChoices = parts
        } else {
            openArtist = parts.firstOrNull() ?: rawArtist
        }
    }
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
            artistAlbums = catalogue?.albums.orEmpty()
            artistAlbums.forEach { alb ->
                if (alb.id.isNotBlank()) AppleMusicLibraryStore.saveImportedBrowseId(context, alb.title, alb.id)
                if (alb.artworkUrl.isNotBlank()) ArtworkSmartCache.put("playlist:${alb.title}", alb.artworkUrl)
            }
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
                val savedCustomSongs = AppleMusicLibraryStore.loadSongs(context, "custom_playlist_${playlist.first}")
                if (savedCustomSongs.isNotEmpty()) {
                    detailSongs = savedCustomSongs
                    isDetailLoading = false
                } else {
                    isDetailLoading = true
                    detailSongs = emptyList()
                    val importedBrowseId = AppleMusicLibraryStore.getImportedBrowseId(context, playlist.first)
                    detailSongs = if (importedBrowseId != null) {
                        runCatching {
                            pipedService.getMusicCollectionSongs(
                                com.aman.auramusic.online.model.OnlinePlaylist(
                                    id = importedBrowseId,
                                    title = playlist.first,
                                    subtitle = playlist.second,
                                    artworkUrl = "",
                                    source = AudioSource.YOUTUBE
                                ),
                                oauthAccessToken = authState.youtubeAccessToken.ifBlank { null }
                            )
                        }.getOrDefault(emptyList())
                    } else {
                        runCatching {
                            repository.search(playlist.first, AudioSource.YOUTUBE)
                        }.getOrDefault(emptyList())
                    }
                    isDetailLoading = false
                }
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
    var searchFilter by rememberSaveable { mutableStateOf("All") }
    var searchResults by remember { mutableStateOf<List<OnlineSong>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }

    LaunchedEffect(searchQuery) {
        if (searchQuery.isBlank()) {
            searchResults = emptyList()
            isSearching = false
            return@LaunchedEffect
        }
        val cached = com.aman.auramusic.online.cache.AuraFeedSnapshotCache.loadSearchMemo(context, searchQuery)
        if (cached.isNotEmpty()) {
            searchResults = cached
            isSearching = false
        } else {
            isSearching = true
        }
        delay(350)
        val fresh = runCatching {
            repository.search(searchQuery, AudioSource.ALL)
                .distinctBy { "${it.title.trim().lowercase()}|${it.artist.trim().lowercase()}" }
                .take(50)
        }.getOrNull()
        if (fresh != null) {
            if (fresh.isNotEmpty() || cached.isEmpty()) {
                searchResults = fresh
            }
            if (fresh.isNotEmpty()) {
                com.aman.auramusic.online.cache.AuraFeedSnapshotCache.saveSearchMemo(context, searchQuery, fresh)
            }
        }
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
        val (qBadge, qDetail) = when (displaySong.source) {
            AudioSource.LOCAL -> {
                val badge = when {
                    displaySong.format.contains("FLAC", true) || displaySong.format.contains("ALAC", true) -> "Lossless"
                    displaySong.format.contains("WAV", true) -> "Hi-Res"
                    else -> displaySong.format.ifBlank { "LOCAL" }
                }
                badge to "${displaySong.audioCodec} • ${displaySong.bitrate} • Device Storage"
            }
            AudioSource.JIOSAAVN -> "320k" to "320 kbps AAC • JioSaavn Direct"
            else -> "HQ" to "256 kbps Opus / AAC • RiPlay Engine"
        }
        AppleMusicTrackUi(
            title = displaySong.title,
            artist = displaySong.artist,
            album = displaySong.album,
            artworkUrl = displaySong.artworkUrl,
            progress = if (currentSong != null) playbackState.progress else 0f,
            currentFormatted = if (currentSong != null) playbackState.currentPositionFormatted else "0:00",
            durationFormatted = if (currentSong != null) playbackState.durationFormatted else "0:00",
            isPlaying = currentSong != null && playbackState.isPlaying,
            isBuffering = currentSong != null && playbackState.isBuffering,
            qualityBadge = qBadge,
            qualityDetail = qDetail
        )
    } else {
        AppleMusicTrackUi(
            title = "Not Playing",
            artist = "Search or tap a song on YouTube Music",
            isPlaying = false
        )
    }

    BackHandler(enabled = openNavigationStudio || isPlayerExpanded || openPlaylist != null || openArtist != null || openSection != null || openLibraryCategory != null || openSettings || openPartyMode) {
        when {
            openNavigationStudio -> openNavigationStudio = false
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

    AuraThemeProvider(
        preset = ThemePreset.fromLegacySkin(appSkin),
        themeMode = themeMode,
        navBarStyle = navBarStyle,
        glassStyle = AuraGlassStyle(refraction = glassRefractionEnabled)
    ) {
        val activeThemeTokens = ThemeProvider.tokens
        val activeThemeShapes = ThemeProvider.shapes
        val activeNavStyle = navStudioSettings.style
        val activeNavTuning = navStudioSettings.activeTuning()
        val usesFloatingNav = activeNavStyle.floating
        val canCollapseDock = activeNavStyle == AuraNavStyle.LiquidCapsule
        val needsBackdropGlass = activeNavStyle == AuraNavStyle.LiquidCapsule ||
            activeNavStyle == AuraNavStyle.LiquidGlass ||
            activeNavTuning.background == NavBackground.Translucent
        val glassBackdropState = rememberGlassBackdropState(enabled = needsBackdropGlass && !isPlayerExpanded && !openNavigationStudio)
        glassBackdropState.sampling = needsBackdropGlass && !isPlayerExpanded && !openNavigationStudio
        val navArtworkPalette = rememberArtworkPalette(
            artworkUrl = track.artworkUrl,
            dynamicColorsEnabled = activeNavTuning.colorSource == NavColorSource.Artwork && !track.artworkUrl.isNullOrBlank(),
            isDarkTheme = activeThemeTokens.isDark
        )
        val navArtworkSeed = if (activeNavTuning.colorSource == NavColorSource.Artwork && !track.artworkUrl.isNullOrBlank()) {
            NavArtworkSeed(primary = navArtworkPalette.accent, secondary = navArtworkPalette.topBg)
        } else {
            null
        }
        androidx.compose.runtime.SideEffect {
            AppleMusicTokens.applyTheme(activeThemeTokens, activeThemeShapes, navBarStyle)
        }
    CompositionLocalProvider(
        LocalGlassBackdrop provides glassBackdropState,
        LocalNavArtworkSeed provides navArtworkSeed
    ) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        activeThemeTokens.background,
                        activeThemeTokens.background
                    )
                )
            )
    ) {
        val bottomOverlayPadding = PaddingValues(
            bottom = (activeNavTuning.heightDp + if (usesFloatingNav) 104 else 86).dp
        )
        val activeArtist = openArtist
        val activePlaylist = openPlaylist
        val activeSection = openSection
        val activeLibraryCategory = openLibraryCategory

        LaunchedEffect(canCollapseDock, openSettings, openPartyMode, openArtist, openPlaylist, openLibraryCategory, openSection) {
            dockScrollState.expand()
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (canCollapseDock) Modifier.nestedScroll(dockScrollState) else Modifier)
                .glassBackdropSource(glassBackdropState)
        ) {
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
                appSkin = appSkin,
                onAppSkinChange = {
                    appSkin = it
                    val preset = ThemePreset.fromLegacySkin(it)
                    ThemeRepository.savePreset(context, preset)
                    AppleMusicLibraryStore.saveAppSkin(context, it)
                    val navBinding = com.aman.auramusic.ui.themes.defaultNavBindingFor(preset)
                    navBarStyle = navBinding.navBarStyle
                    ThemeRepository.saveNavBarStyle(context, navBinding.navBarStyle)
                    val updatedNav = navStudioSettings.withStyle(navBinding.auraNavStyle)
                    navStudioSettings = updatedNav
                    ThemeRepository.saveNavStudioSettings(context, updatedNav)
                },
                themeMode = themeMode,
                onThemeModeChange = {
                    themeMode = it
                    ThemeRepository.saveThemeMode(context, it)
                },
                navBarStyle = navBarStyle,
                onNavBarStyleChange = {
                    navBarStyle = it
                    ThemeRepository.saveNavBarStyle(context, it)
                    val mapped = when (it) {
                        NavBarStyle.LIQUID_CAPSULE -> AuraNavStyle.LiquidCapsule
                        NavBarStyle.DOCKED_CLASSIC -> AuraNavStyle.YtMusic
                    }
                    val updated = navStudioSettings.withStyle(mapped)
                    navStudioSettings = updated
                    ThemeRepository.saveNavStudioSettings(context, updated)
                },
                navStudioSettings = navStudioSettings,
                onOpenNavigationStudio = { openNavigationStudio = true },
                glassLookLevel = glassLookLevel,
                onGlassLookLevelChange = {
                    glassLookLevel = it
                    ThemeRepository.saveGlassLookLevel(context, it)
                },
                glassRefractionEnabled = glassRefractionEnabled,
                onGlassRefractionChange = {
                    glassRefractionEnabled = it
                    ThemeRepository.saveGlassRefraction(context, it)
                },
                authState = authState,
                onContinueWithGoogle = {
                    val act = context as? Activity ?: return@AppleMusicSettingsPage
                    coroutineScope.launch { authManager.signInWithGoogle(act, switchAccount = false) }
                },
                onSwitchAccount = {
                    val act = context as? Activity ?: return@AppleMusicSettingsPage
                    coroutineScope.launch { authManager.signInWithGoogle(act, switchAccount = true) }
                },
                onSignOut = {
                    coroutineScope.launch { authManager.signOut() }
                },
                onConnectYouTube = { startYouTubeAuthorization() },
                onDisconnectYouTube = { authManager.disconnectYouTube() },
                onOpenPartyMode = {
                    openSettings = false
                    openPartyMode = true
                },
                audioQualityBitrate = playbackState.selectedBitrate,
                onAudioQualityBitrateChange = {
                    AppleMusicLibraryStore.saveAudioQualityBitrate(context, it)
                    playbackManager.changeBitrate(it)
                },
                crossfadeEnabled = appSettings.crossfadeEnabled,
                onCrossfadeChange = { musicViewModel.setCrossfadeEnabled(it) },
                gaplessEnabled = appSettings.gaplessEnabled,
                onGaplessChange = { musicViewModel.setGaplessEnabled(it) },
                skipSilenceEnabled = appSettings.skipSilence,
                onSkipSilenceChange = { musicViewModel.setSkipSilence(it) }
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
                    liveAlbums = artistAlbums,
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
                    "Downloaded" -> allDownloads
                        .filter { it.statusEnum() == com.aman.auramusic.download.DownloadStatus.COMPLETED }
                        .map { d ->
                            OnlineSong(
                                id = d.songId,
                                title = d.title,
                                artist = d.artist,
                                album = d.album,
                                artworkUrl = d.artworkUrl,
                                durationSeconds = d.durationMs / 1000L,
                                source = runCatching { AudioSource.valueOf(d.sourceName) }.getOrDefault(AudioSource.JIOSAAVN),
                                streamUrl = d.localPathOrUri,
                                format = d.fileExtension.uppercase(),
                                extractorTier = "Offline Download"
                            )
                        }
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
                        handleSmartYtmImport(url, customTitle)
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
                        handleSmartYtmImport(url, customTitle)
                    }
                )
                "Artists" -> {
                    val extractedArtists = (deviceOnlineSongs + librarySongs + likedSongs)
                        .flatMap { s ->
                            s.artist.split(",", "&", "feat.", "Feat.", "ft.", "Ft.")
                                .map { it.trim() }
                        }
                        .filter { it.isNotBlank() && !it.equals("Unknown Artist", ignoreCase = true) && !it.equals("Artist", ignoreCase = true) }
                        .map { it to "Library Artist" }
                    val allArtists = (libraryArtists + extractedArtists)
                        .distinctBy { it.first.lowercase() }
                    LibraryCollectionPage(
                        title = "Artists",
                        itemsList = allArtists,
                        contentPadding = bottomOverlayPadding,
                        onBack = { openLibraryCategory = null },
                        onItemClick = { artistName, _ -> openArtist = artistName },
                        onRemoveItem = { libraryArtists.remove(it) },
                        isArtistCollection = true,
                        listState = artistsListState
                    )
                }
                "Downloaded" -> {
                    AuraDownloadsPage(
                        downloads = allDownloads,
                        safDirectoryUri = safDownloadUri,
                        contentPadding = bottomOverlayPadding,
                        onBack = { openLibraryCategory = null },
                        onPlayDownloaded = { entity, completedList ->
                            val toSong: (com.aman.auramusic.download.data.DownloadEntity) -> OnlineSong = { d ->
                                OnlineSong(
                                    id = d.songId,
                                    title = d.title,
                                    artist = d.artist,
                                    album = d.album,
                                    artworkUrl = d.artworkUrl,
                                    durationSeconds = d.durationMs / 1000L,
                                    source = runCatching { AudioSource.valueOf(d.sourceName) }.getOrDefault(AudioSource.JIOSAAVN),
                                    streamUrl = d.localPathOrUri,
                                    format = d.fileExtension.uppercase(),
                                    extractorTier = "Offline Download"
                                )
                            }
                            val queue = completedList.map(toSong)
                            val target = toSong(entity)
                            playbackManager.playSong(target, queue)
                        },
                        onPause = { downloadCoordinator.pauseDownload(it) },
                        onResume = { downloadCoordinator.resumeDownload(it) },
                        onRetry = { downloadCoordinator.retryDownload(it) },
                        onDelete = { downloadCoordinator.cancelAndDelete(it) },
                        onPauseAll = { downloadCoordinator.pauseAll() },
                        onResumeAll = { downloadCoordinator.resumeAll() },
                        onRetryAllFailed = { downloadCoordinator.retryAllFailed() },
                        onPickSafDirectory = { uri ->
                            downloadCoordinator.setSafDownloadDirectory(uri)
                            safDownloadUri = downloadCoordinator.getSafDownloadDirectory()
                        }
                    )
                }
                else -> {
                    val catSongs = when (activeLibraryCategory) {
                        "Songs" -> (librarySongs + deviceOnlineSongs).distinctBy { it.id }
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
            selectedTab == AppleMusicTab.HOME -> com.aman.auramusic.ui.themes.ThemedHomeScreen(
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
                homeFeed = effectiveHomeFeed,
                currentTrackId = playbackState.currentSong?.id,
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
                onSectionClick = { sectionTitle ->
                    openSection = sectionTitle
                },
                onScrollMinimizeChange = {},
                onProfileClick = { openSettings = true },
                listState = homeListState
            )
            selectedTab == AppleMusicTab.NEW -> com.aman.auramusic.ui.themes.ThemedExploreScreen(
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
                exploreFeed = effectiveExploreFeed,
                currentTrackId = playbackState.currentSong?.id,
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
                onScrollMinimizeChange = {},
                onProfileClick = { openSettings = true },
                listState = newListState
            )
            selectedTab == AppleMusicTab.LIBRARY -> com.aman.auramusic.ui.themes.ThemedLibraryScreen(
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
                recentlyAddedItems = (libraryPlaylists + libraryAlbums).distinctBy { it.first.lowercase() }.take(12),
                onRemoveRecentlyAdded = { item ->
                    libraryPlaylists.remove(item)
                    libraryAlbums.remove(item)
                },
                recommendedItems = recommendedLibraryPlaylists.filter { rec ->
                    libraryPlaylists.none { it.first.equals(rec.title, ignoreCase = true) } &&
                        libraryAlbums.none { it.first.equals(rec.title, ignoreCase = true) }
                },
                onAddRecommended = { rec ->
                    AppleMusicLibraryStore.saveImportedBrowseId(context, rec.title, rec.id)
                    ArtworkSmartCache.put("playlist:${rec.title}", rec.artworkUrl)
                    AppleMusicLibraryStore.saveArtworkCache(context, ArtworkSmartCache.snapshot())
                    val item = rec.title to rec.subtitle.ifBlank { "Recommended" }
                    if (libraryPlaylists.none { it.first.equals(rec.title, ignoreCase = true) }) {
                        libraryPlaylists.add(0, item)
                    }
                    android.widget.Toast.makeText(context, "Added ${rec.title} to Playlists", android.widget.Toast.LENGTH_SHORT).show()
                },
                onImportSmartLink = { url, customTitle ->
                    handleSmartYtmImport(url, customTitle)
                },
                onProfileClick = { openSettings = true },
                listState = libraryListState
            )
            selectedTab == AppleMusicTab.SEARCH -> com.aman.auramusic.ui.themes.ThemedSearchScreen(
                contentPadding = bottomOverlayPadding,
                onCategoryClick = { title, subtitle ->
                    openPlaylist = title to subtitle
                },
                searchQuery = searchQuery,
                onSearchQueryChange = { searchQuery = it },
                searchResults = searchResults,
                searchFilter = searchFilter,
                onSearchFilterChange = { searchFilter = it },
                isSearching = isSearching,
                liveSongs = liveTrendingSongs,
                currentTrackId = playbackState.currentSong?.id,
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
                onScrollMinimizeChange = {},
                onProfileClick = { openSettings = true },
                listState = searchListState
            )
        }
        }

        val navSelectHandler: (AppleMusicTab) -> Unit = { tab ->
            val hadSubPage = openPlaylist != null || openArtist != null || openSection != null || openLibraryCategory != null || openSettings || openPartyMode
            openPlaylist = null
            openArtist = null
            openSection = null
            openLibraryCategory = null
            openSettings = false
            openPartyMode = false
            if (tab == selectedTab && !hadSubPage && canCollapseDock) {
                dockScrollState.toggle()
            } else {
                selectedTab = tab
                dockScrollState.expand()
            }
        }
        if (usesFloatingNav) {
            LiquidCapsuleDockMorphContainer(
                settings = navStudioSettings,
                track = track,
                selectedTab = selectedTab,
                compactionFraction = if (canCollapseDock) dockCompaction else 0f,
                onExpandDock = { dockScrollState.expand() },
                onSelectTab = navSelectHandler,
                onExpandPlayer = {
                    playerMode = PlayerSheetMode.PLAYER
                    isPlayerExpanded = true
                },
                onTogglePlayPause = handleTogglePlayPause,
                onNext = handleNext,
                onPrevious = handlePrevious,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        } else {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
            ) {
                AppleMusicMiniPlayer(
                    track = track,
                    onExpand = {
                        playerMode = PlayerSheetMode.PLAYER
                        isPlayerExpanded = true
                    },
                    onTogglePlayPause = handleTogglePlayPause,
                    onNext = handleNext,
                    onPrevious = handlePrevious
                )
                if (activeThemeTokens.preset == ThemePreset.SPOTIFY) {
                    Spacer(modifier = Modifier.height(4.dp))
                }
                LevyraStyledNavigationBar(
                    settings = navStudioSettings,
                    selectedTab = selectedTab,
                    isMinimized = false,
                    onSelectTab = navSelectHandler,
                    onExpandFromMinimized = { dockScrollState.expand() },
                    isConnectedToMiniPlayer = false
                )
            }
        }

        // Fullscreen Levyra-inspired Navigation Studio
        AnimatedVisibility(
            visible = openNavigationStudio,
            enter = slideInVertically(initialOffsetY = { it }, animationSpec = tween(260)) + fadeIn(tween(180)),
            exit = slideOutVertically(targetOffsetY = { it }, animationSpec = tween(220)) + fadeOut(tween(150))
        ) {
            NavigationStudioOverlay(
                settings = navStudioSettings,
                onUpdate = { next ->
                    navStudioSettings = next
                    navBarStyle = next.toLegacyNavBarStyle()
                    ThemeRepository.saveNavStudioSettings(context, next)
                },
                onClose = { openNavigationStudio = false }
            )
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
                    navigateToArtist(artistName)
                },
                onMoreClick = {
                    optionsTrack = track.title to track.artist
                },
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
            val dlEntity = downloadsBySongId[matchedOnline.id]
            val dlStatus = dlEntity?.statusEnum() ?: com.aman.auramusic.download.DownloadStatus.NONE
            val isDownloaded = dlStatus == com.aman.auramusic.download.DownloadStatus.COMPLETED
            val dlLabel = when (dlStatus) {
                com.aman.auramusic.download.DownloadStatus.NONE -> "Download"
                com.aman.auramusic.download.DownloadStatus.QUEUED -> "Queued • Cancel"
                com.aman.auramusic.download.DownloadStatus.DOWNLOADING -> "Downloading ${dlEntity?.progressPercent ?: 0}% • Cancel"
                com.aman.auramusic.download.DownloadStatus.PAUSED -> "Paused • Resume"
                com.aman.auramusic.download.DownloadStatus.COMPLETED -> "Downloaded • Delete"
                com.aman.auramusic.download.DownloadStatus.FAILED -> "Failed • Retry"
                com.aman.auramusic.download.DownloadStatus.FILE_MISSING -> "File Missing • Retry"
            }

            AppleMusicTrackOptionsSheet(
                title = optTitle,
                artist = optArtist,
                isInSongs = isInSongs,
                isLiked = isLiked,
                isDownloaded = isDownloaded,
                downloadLabel = dlLabel,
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
                    when (dlStatus) {
                        com.aman.auramusic.download.DownloadStatus.COMPLETED,
                        com.aman.auramusic.download.DownloadStatus.QUEUED,
                        com.aman.auramusic.download.DownloadStatus.DOWNLOADING -> {
                            downloadCoordinator.cancelAndDelete(matchedOnline.id)
                            android.widget.Toast.makeText(context, "Removed download", android.widget.Toast.LENGTH_SHORT).show()
                        }
                        com.aman.auramusic.download.DownloadStatus.PAUSED -> {
                            downloadCoordinator.resumeDownload(matchedOnline.id)
                        }
                        com.aman.auramusic.download.DownloadStatus.FAILED,
                        com.aman.auramusic.download.DownloadStatus.FILE_MISSING -> {
                            downloadCoordinator.retryDownload(matchedOnline.id)
                        }
                        com.aman.auramusic.download.DownloadStatus.NONE -> {
                            coroutineScope.launch {
                                val res = downloadCoordinator.requestDownload(matchedOnline)
                                val msg = res.getOrElse { it.localizedMessage ?: "Download unavailable" }
                                android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                },
                onGoToArtist = {
                    isPlayerExpanded = false
                    navigateToArtist(optArtist)
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        artistPickerChoices?.let { choices ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.6f))
                    .clickable { artistPickerChoices = null },
                contentAlignment = Alignment.Center
            ) {
                LiquidGlassSurface(
                    shape = RoundedCornerShape(22.dp),
                    darkTint = true,
                    elevation = 16.dp,
                    modifier = Modifier
                        .fillMaxWidth(0.84f)
                        .clickable(enabled = false) {}
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Select Artist",
                            color = AppleMusicTokens.TextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        choices.forEach { singleArtist ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(AppleMusicTokens.SurfaceChip)
                                    .clickable {
                                        artistPickerChoices = null
                                        openArtist = singleArtist
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = singleArtist,
                                    color = AppleMusicTokens.TextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    }
    }
}
