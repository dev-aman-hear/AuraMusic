package com.aman.auramusic.ui.applemusic

import com.aman.auramusic.ui.themes.applemusic.AppleBrowse
import com.aman.auramusic.ui.themes.applemusic.AppleBrowsePage
import com.aman.auramusic.ui.themes.applemusic.albumPage
import com.aman.auramusic.ui.themes.applemusic.releaseName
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
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.LibraryAddCheck
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Timer
import com.aman.auramusic.ui.theme.MorphingGlassMenuItem
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.ui.platform.LocalDensity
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
import com.aman.auramusic.online.model.OnlinePlaylist
import com.aman.auramusic.online.network.piped.PipedService
import com.aman.auramusic.online.network.repository.OnlineMusicRepository
import com.aman.auramusic.online.network.repository.YouTubeArtistRepositoryImpl
import com.aman.auramusic.online.player.OnlinePlaybackManagerHolder
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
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
    val holderManager by OnlinePlaybackManagerHolder.instanceFlow.collectAsState()
    val playbackManager = holderManager ?: remember(context) { OnlinePlaybackManagerHolder.get(context) }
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
    val playbackTicks = playbackManager.playbackState.collectAsStateWithLifecycle()
    val musicViewModel: com.aman.auramusic.viewmodel.MusicViewModel = androidx.hilt.navigation.compose.hiltViewModel()
    val appSettings by musicViewModel.settings.collectAsStateWithLifecycle()
    LaunchedEffect(appSettings.skipSilence, appSettings.gaplessEnabled, appSettings.crossfadeEnabled) {
        playbackManager.applyPlaybackSettings(
            skipSilence = appSettings.skipSilence,
            gapless = appSettings.gaplessEnabled,
            crossfade = appSettings.crossfadeEnabled
        )
    }
    val studio = remember(context) { PlayerStudio(context) }
    val audioPermission = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
        android.Manifest.permission.READ_MEDIA_AUDIO
    } else {
        android.Manifest.permission.READ_EXTERNAL_STORAGE
    }
    fun canReadAudio() = androidx.core.content.ContextCompat.checkSelfPermission(context, audioPermission) ==
        android.content.pm.PackageManager.PERMISSION_GRANTED
    var audioGranted by remember { mutableStateOf(canReadAudio()) }
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
        val granted = canReadAudio()
        if (granted && !audioGranted) musicViewModel.loadSongs(forceRefresh = true)
        audioGranted = granted
    }
    val indexedSongs by musicViewModel.songs.collectAsStateWithLifecycle()
    val scannedSongs = if (audioGranted) indexedSongs else emptyList()
    val rawDeviceSongs = remember(scannedSongs, studio.hidden) {
        scannedSongs.filterNot { audioFolder(it.filePath) in studio.hidden }
    }
    val folders = remember(scannedSongs) {
        scannedSongs.groupingBy { audioFolder(it.filePath) }.eachCount().toSortedMap()
    }
    val deviceOnlineSongs = remember(rawDeviceSongs) {
        rawDeviceSongs.map { s ->
            val ext = s.filePath.substringAfterLast('.', "").lowercase()
            val mime = s.mimeType.lowercase()
            val (fmt, codec, br) = when {
                ext in setOf("dsf", "dff", "ape", "alac", "wma") -> Triple(ext.uppercase(), ext.uppercase(), "Local")
                mime.contains("alac") -> Triple("ALAC", "Apple Lossless (ALAC)", "Lossless")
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
                streamUrl = s.uri.takeIf { it.startsWith("content://") } ?: s.filePath.ifBlank { s.uri },
                bitrate = br,
                format = fmt,
                extractorTier = "Device Storage",
                audioCodec = codec
            )
        }
    }

    val likedSongs = remember { mutableStateListOf<OnlineSong>().apply { addAll(AppleMusicLibraryStore.loadSongs(context, "liked_songs")) } }
    val recentlyPlayedSongs = remember { mutableStateListOf<OnlineSong>().apply { addAll(AppleMusicLibraryStore.loadSongs(context, "recent_songs")) } }
    val recentTimestamps = remember { androidx.compose.runtime.mutableStateMapOf<String, Long>().apply { putAll(AppleMusicLibraryStore.loadRecentTimestamps(context)) } }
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
    var isPlayerExpanded by rememberSaveable { mutableStateOf(false) }
    var playerMode by rememberSaveable { mutableStateOf(PlayerSheetMode.PLAYER) }
    // Keep 150 ms playhead samples out of the screen tree behind the lyrics.
    val playhead = remember(playbackTicks) {
        androidx.compose.runtime.derivedStateOf { playbackTicks.value.currentPositionMs }
    }
    val playbackState by remember(playbackTicks) {
        androidx.compose.runtime.derivedStateOf(androidx.compose.runtime.structuralEqualityPolicy()) {
            val state = playbackTicks.value
            if (isPlayerExpanded && playerMode == PlayerSheetMode.LYRICS &&
                ThemePreset.fromLegacySkin(appSkin) == ThemePreset.APPLE_MUSIC) {
                state.copy(currentPositionMs = 0L, bufferedPositionMs = 0L, activeLyricsLineIndex = -1)
            } else state
        }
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
    var glassConfig by remember {
        mutableStateOf(ThemeRepository.loadAuraGlassConfig(context))
    }
    var dynamicColorsEnabled by remember { mutableStateOf(AppleMusicLibraryStore.loadDynamicColors(context)) }
    var animatedArtwork by remember { mutableStateOf(AppleMusicLibraryStore.animatedArtwork(context)) }
    var squareArtwork by remember { mutableStateOf(AppleMusicLibraryStore.squareArtwork(context)) }
    var localOnlyMode by remember { mutableStateOf(AppleMusicLibraryStore.loadLocalOnlyMode(context)) }
    val offlineTracks = remember(deviceOnlineSongs, allDownloads, localOnlyMode, studio.hidden, scannedSongs) {
        val indexed = scannedSongs.flatMap { listOf(it.uri, it.filePath) }.toHashSet()
        (deviceOnlineSongs + allDownloads.filter {
            it.statusEnum() == com.aman.auramusic.download.DownloadStatus.COMPLETED && it.localPathOrUri.isNotBlank() &&
                it.localPathOrUri !in indexed && audioFolder(it.localPathOrUri) !in studio.hidden
        }.map { d ->
            OnlineSong(id = d.songId, title = d.title, artist = d.artist, album = d.album,
                artworkUrl = d.artworkUrl.takeUnless { it.startsWith("http") }.orEmpty(),
                durationSeconds = d.durationMs / 1000L, source = AudioSource.LOCAL,
                streamUrl = d.localPathOrUri, format = d.fileExtension.uppercase(), extractorTier = "Offline Download")
        }).distinctBy { it.streamUrl }
    }
    LaunchedEffect(localOnlyMode) { playbackManager.setLocalOnly(localOnlyMode) }
    val setSquareArtwork: (Boolean) -> Unit = {
        if (!it) studio.set("shape", 0)
        squareArtwork = it
        AppleMusicLibraryStore.saveSquareArtwork(context, it)
    }
    var lyricBlurEnabled by remember { mutableStateOf(AppleMusicLibraryStore.loadLyricBlur(context)) }
    var lyricSize by remember { mutableStateOf(AppleMusicLibraryStore.loadLyricSize(context)) }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && !audioGranted) musicViewModel.loadSongs(forceRefresh = true)
        audioGranted = granted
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

    LaunchedEffect(likedSongs.toList()) {
        AppleMusicLibraryStore.saveSongs(context, "liked_songs", likedSongs)
    }
    LaunchedEffect(recentlyPlayedSongs.toList()) {
        AppleMusicLibraryStore.saveSongs(context, "recent_songs", recentlyPlayedSongs)
    }
    LaunchedEffect(recentTimestamps.toMap()) {
        AppleMusicLibraryStore.saveRecentTimestamps(context, recentTimestamps)
    }
    LaunchedEffect(librarySongs.toList()) {
        AppleMusicLibraryStore.saveSongs(context, "library_songs", librarySongs)
    }
    LaunchedEffect(libraryAlbums.toList()) {
        AppleMusicLibraryStore.savePairs(context, "library_albums", libraryAlbums)
    }
    LaunchedEffect(libraryPlaylists.toList()) {
        AppleMusicLibraryStore.savePairs(context, "library_playlists", libraryPlaylists)
    }
    LaunchedEffect(libraryArtists.toList()) {
        AppleMusicLibraryStore.savePairs(context, "library_artists", libraryArtists)
    }

    var liveTrendingSongs by remember { mutableStateOf<List<OnlineSong>>(emptyList()) }
    var randomArtists by remember { mutableStateOf<List<Pair<String, String?>>>(emptyList()) }
    var detailSongs by remember { mutableStateOf<List<OnlineSong>>(emptyList()) }
    var sectionSongs by remember { mutableStateOf<List<OnlineSong>>(emptyList()) }
    var artistAlbums by remember { mutableStateOf<List<com.aman.auramusic.online.model.OnlinePlaylist>>(emptyList()) }
    var artistBio by remember { mutableStateOf<com.aman.auramusic.online.network.repository.ArtistBioData?>(null) }
    var artistAudience by remember { mutableStateOf<String?>(null) }
    var artistSimilarArtists by remember { mutableStateOf<List<com.aman.auramusic.online.network.repository.YouTubeArtist>>(emptyList()) }
    var artistPortraitUrl by remember { mutableStateOf<String?>(null) }
    var artistPickerChoices by remember { mutableStateOf<List<String>?>(null) }
    var isDetailLoading by remember { mutableStateOf(false) }

    val playCounts = remember(context) { context.getSharedPreferences("library_play_counts",android.content.Context.MODE_PRIVATE) }
    val offlineFolderMap = remember(rawDeviceSongs) {
        rawDeviceSongs.associate { "local_" + it.id to audioFolder(it.filePath) }
    }
    val likedSnapshot = likedSongs.toList()
    val recentSnapshot = recentlyPlayedSongs.toList()
    val offlineData = remember(offlineTracks, likedSnapshot, recentSnapshot, offlineFolderMap) {
        buildOfflineLibraryData(
            offlineTracks = offlineTracks,
            likedSongs = likedSnapshot,
            recentlyPlayedSongs = recentSnapshot,
            playCounts = playCounts,
            folderMap = offlineFolderMap
        )
    }
    LaunchedEffect(localOnlyMode, offlineData) {
        if (!localOnlyMode) return@LaunchedEffect
        offlineData.albums.forEach { alb ->
            if (alb.artworkUrl.isNotBlank()) ArtworkSmartCache.put("playlist:${alb.title}", alb.artworkUrl)
        }
        offlineData.moodMixes.forEach { mix ->
            if (mix.artworkUrl.isNotBlank()) ArtworkSmartCache.put("playlist:${mix.title}", mix.artworkUrl)
        }
        offlineData.folders.forEach { folder ->
            if (folder.artworkUrl.isNotBlank()) ArtworkSmartCache.put("playlist:${folder.name}", folder.artworkUrl)
        }
        offlineData.artists.forEach { art ->
            if (art.artworkUrl.isNotBlank()) ArtworkSmartCache.put("artist:${art.name}", art.artworkUrl)
        }
    }
    var countedId by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(playbackState.currentSong?.id,playbackState.isPlaying) {
        val song = playbackState.currentSong ?: return@LaunchedEffect
        if (playbackState.isPlaying && song.id != countedId) {
            countedId = song.id
            playCounts.edit().putInt(song.id,playCounts.getInt(song.id,0)+1).apply()
        }
    }
    LaunchedEffect(playbackState.currentSong?.id) {
        val song = playbackState.currentSong ?: return@LaunchedEffect
        val now = System.currentTimeMillis()
        recentlyPlayedSongs.removeAll { it.id == song.id }
        recentlyPlayedSongs.add(0, song)
        recentTimestamps[song.id] = now
        if (recentlyPlayedSongs.size > 100) {
            val dropped = recentlyPlayedSongs.removeAt(recentlyPlayedSongs.lastIndex)
            recentTimestamps.remove(dropped.id)
        }
    }

    val pipedService = remember(repository) { com.aman.auramusic.online.network.piped.PipedService(repository.httpClient) }
    val appleChartsRepository = remember(repository, context) {
        com.aman.auramusic.online.network.apple.AppleChartsRepository(repository.httpClient, context.filesDir)
    }
    val chartStorefront = remember {
        com.aman.auramusic.online.network.apple.AppleStorefronts.normalize(java.util.Locale.getDefault().country)
    }
    val chartLanguage = remember {
        com.aman.auramusic.online.network.apple.AppleStorefronts.language(java.util.Locale.getDefault().language)
    }
    var dailyCharts by remember { mutableStateOf<List<com.aman.auramusic.online.network.apple.AppleDailyChart>>(emptyList()) }
    var cityCharts by remember { mutableStateOf<List<com.aman.auramusic.online.network.apple.AppleCityChart>>(emptyList()) }
    var openChart by remember { mutableStateOf<com.aman.auramusic.ui.themes.applemusic.AuraChartRef?>(null) }
    LaunchedEffect(Unit, localOnlyMode) {
        if (localOnlyMode) return@LaunchedEffect
        val updatedRecs = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val recs = recommendedLibraryPlaylists.map { rec ->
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
            AppleMusicLibraryStore.saveArtworkCache(context, ArtworkSmartCache.snapshot())
            recs
        }
        recommendedLibraryPlaylists = updatedRecs
    }
    val authManager = remember(context) { com.aman.auramusic.auth.AuraAuthManager(context) }
    val authState by authManager.state.collectAsState()

    var openSection by remember { mutableStateOf<String?>(null) }
    var reviewFolders by rememberSaveable { mutableStateOf(false) }
    var openSettings by rememberSaveable { mutableStateOf(false) }
    val spotifyReturned by com.aman.auramusic.spotify.SpotifyAccount.returned.collectAsState()
    LaunchedEffect(openSettings) { if (!openSettings) reviewFolders = false }
    LaunchedEffect(spotifyReturned) { if (spotifyReturned) openSettings = true }
    var openPartyMode by remember { mutableStateOf(false) }
    var showSleepTimerMenu by remember { mutableStateOf(false) }
    var selectedSleepPreset by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    var homeResetTrigger by remember { androidx.compose.runtime.mutableIntStateOf(0) }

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

    val options = remember(context) { context.getSharedPreferences("aura_playback_options", android.content.Context.MODE_PRIVATE) }
    if (isPlayerExpanded && options.getBoolean("screen",false)) {
        val playerView = androidx.compose.ui.platform.LocalView.current
        androidx.compose.runtime.DisposableEffect(playerView) {
            val previous = playerView.keepScreenOn
            playerView.keepScreenOn = true
            onDispose { playerView.keepScreenOn = previous }
        }
    }
    var pendingQueue by remember { mutableStateOf<Pair<OnlineSong,List<OnlineSong>>?>(null) }
    fun startSelection(song: OnlineSong, songs: List<OnlineSong>) {
        if (songs.isNotEmpty() && !options.getBoolean("keepShuffle",true))
            com.aman.auramusic.playback.PlaybackQueueCoordinator.setShuffle(false)
        playbackManager.playSong(song,songs)
    }
    fun requestPlayback(song: OnlineSong, songs: List<OnlineSong>) {
        val active = playbackManager.playbackState.value.queue
        if (options.getBoolean("ask",false) && active.size > 1 && songs.isNotEmpty() &&
            active.map { it.id } != songs.map { it.id }) pendingQueue = song to songs
        else startSelection(song,songs)
    }
    pendingQueue?.let { (song,songs) ->
        androidx.compose.material3.AlertDialog(onDismissRequest = { pendingQueue = null },
            title = { androidx.compose.material3.Text("Replace the current queue?") },
            text = { androidx.compose.material3.Text("Play " + song.title + " in a new queue of " + songs.size + " tracks.") },
            confirmButton = { androidx.compose.material3.TextButton({ pendingQueue = null; startSelection(song,songs) }) { androidx.compose.material3.Text("Replace") } },
            dismissButton = { androidx.compose.material3.TextButton({ pendingQueue = null }) { androidx.compose.material3.Text("Cancel") } })
    }
    fun downloadLiked(song: OnlineSong) {
        if (!localOnlyMode && song.source != AudioSource.LOCAL && options.getBoolean("download",false))
            coroutineScope.launch { downloadCoordinator.requestDownload(song) }
    }
    var importSheetApple by remember { mutableStateOf<Boolean?>(null) }
    var liveImportKey by remember { mutableStateOf<String?>(null) }
    var liveImportSubtitle by remember { mutableStateOf<String?>(null) }
    var liveImportProgress by remember { mutableStateOf<Float?>(null) }
    var liveImportJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { liveImportJob?.cancel() }
    }
    LaunchedEffect(localOnlyMode) {
        if (localOnlyMode) {
            importSheetApple = null
            liveImportJob?.cancel()
            liveImportKey = null
            liveImportSubtitle = null
            liveImportProgress = null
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

    LaunchedEffect(Unit, localOnlyMode) {
        if (localOnlyMode) return@LaunchedEffect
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

    LaunchedEffect(openSection, localOnlyMode) {
        if (localOnlyMode) return@LaunchedEffect
        val sec = openSection
        if (sec == null) {
            sectionSongs = emptyList()
            return@LaunchedEffect
        }
        val year = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
        sectionSongs = when (sec) {
            "Recently Played" -> recentlyPlayedSongs.toList()
            "New Albums" -> (effectiveHomeFeed.newAlbums + effectiveHomeFeed.recentReleases).distinctBy { it.albumPage().title to it.artist }.ifEmpty { runCatching { repository.search("New Albums $year", AudioSource.ALL) }.getOrDefault(emptyList()) }
            "Top Songs of $year" -> effectiveHomeFeed.topSongsOfYear.ifEmpty { runCatching { repository.search("Top Songs of $year", AudioSource.ALL) }.getOrDefault(emptyList()) }
            "Best New Songs" -> effectiveHomeFeed.bestNewSongs.ifEmpty { runCatching { repository.search("Best New Songs $year", AudioSource.ALL) }.getOrDefault(emptyList()) }
            "New This Week" -> effectiveHomeFeed.newThisWeek.ifEmpty { runCatching { repository.search("New This Week Music $year", AudioSource.ALL) }.getOrDefault(emptyList()) }
            "New Releases" -> (effectiveExploreFeed.newReleases + newLatestReleases).distinctBy { it.id }.ifEmpty { effectiveHomeFeed.recentReleases }
            "Recent Releases", "Latest Releases" -> effectiveHomeFeed.recentReleases.ifEmpty { newLatestReleases }.ifEmpty {
                runCatching { repository.search("Latest New Music Releases $year", AudioSource.ALL) }.getOrDefault(emptyList())
            }
            "Trending Songs" -> effectiveHomeFeed.trendingSongs
            "Everyone's Listening To" -> effectiveHomeFeed.everyoneListening
            "Shaadi Season" -> effectiveHomeFeed.shaadiSeason.ifEmpty { runCatching { repository.search("Shaadi Wedding Party Songs", AudioSource.ALL) }.getOrDefault(emptyList()) }
            "Samples", "Fresh Finds" -> effectiveExploreFeed.samples
            "Podcasts" -> effectiveExploreFeed.podcasts
            "Fresh Currents" -> (effectiveExploreFeed.freshCurrents + newFeaturedSongs + liveTrendingSongs).distinctBy { it.id }
            "Music Videos" -> newMusicVideos.ifEmpty { runCatching {
                repository.search("Official Music Video $year", AudioSource.YOUTUBE)
            }.getOrDefault(emptyList()) }
            "Daily Top 100", "City Charts" -> emptyList()
            "Top 100: Global" -> {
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
        if (trendingArtists.isNotEmpty()) {
            val sanitizer = com.aman.auramusic.ui.themes.applemusic.AuraArtistSanitizer
            val qualifiedArtists = trendingArtists
                .filter { sanitizer.hasEnoughFollowers(it.subscriberCountText, minFollowers = 100L) }
                .sortedByDescending { sanitizer.parseSubscriberCount(it.subscriberCountText) ?: 0L }
            val mappedArtists = sanitizer.filterAndDedupe(
                qualifiedArtists.map { it.name to it.profileImageUrl },
                limit = 16
            ).shuffled().take(12)
            if (mappedArtists.isNotEmpty()) {
                randomArtists = mappedArtists
                com.aman.auramusic.online.cache.AuraFeedSnapshotCache.saveArtists(context, mappedArtists)
            }
        }
    }

    val homeListState = androidx.compose.foundation.lazy.rememberLazyListState()
    val newListState = androidx.compose.foundation.lazy.rememberLazyListState()
    val libraryListState = androidx.compose.foundation.lazy.rememberLazyListState()
    val artistsListState = androidx.compose.foundation.lazy.rememberLazyListState()
    val searchListState = androidx.compose.foundation.lazy.rememberLazyListState()

    var selectedTab by rememberSaveable { mutableStateOf(AppleMusicTab.HOME) }
    val dockScrollState = rememberAuraDockScrollState()
    val dockCompaction by dockScrollState.animatedCompaction()
    var releases by remember { mutableStateOf<List<OnlinePlaylist>>(emptyList()) }
    var community by remember { mutableStateOf<List<OnlinePlaylist>>(emptyList()) }
    var moodCategories by remember { mutableStateOf<List<com.aman.auramusic.online.network.piped.MoodGenreCategory>>(emptyList()) }
    val categoryArtwork = remember { androidx.compose.runtime.mutableStateMapOf<String, String>() }
    val categoryArtInFlight = remember { mutableSetOf<String>() }
    val loadCategoryArtwork: (com.aman.auramusic.online.network.piped.MoodGenreCategory) -> Unit = { cat ->
        val key = cat.cacheKey
        if (!categoryArtwork.containsKey(key) && categoryArtInFlight.add(key)) {
            coroutineScope.launch {
                try {
                    val url = pipedService.fetchCategoryPreviewArtwork(cat.browseId, cat.params)
                    if (!url.isNullOrBlank()) categoryArtwork[key] = url
                } finally {
                    categoryArtInFlight.remove(key)
                }
            }
        }
    }
    LaunchedEffect(appSkin, localOnlyMode) {
        if (localOnlyMode) return@LaunchedEffect
        if (ThemePreset.fromLegacySkin(appSkin) != ThemePreset.APPLE_MUSIC) return@LaunchedEffect
        if (releases.isEmpty()) {
            launch {
                val rawReleases = pipedService.newReleases().ifEmpty { pipedService.searchAlbums("new music") }
                val initialFiltered = com.aman.auramusic.ui.themes.applemusic.filterHomeAlbums(rawReleases)
                releases = initialFiltered
                val counts = java.util.concurrent.ConcurrentHashMap<String, Int>()
                initialFiltered.forEach { album ->
                    pipedService.cachedCollectionTrackCount(album.id)?.let { counts[album.id] = it }
                }
                val toVerify = initialFiltered.filterNot { counts.containsKey(it.id) }.take(16)
                if (toVerify.isNotEmpty()) {
                    kotlinx.coroutines.coroutineScope {
                        toVerify.map { album ->
                            launch {
                                pipedService.getCollectionTrackCount(album)?.let { counts[album.id] = it }
                            }
                        }.forEach { it.join() }
                    }
                    releases = com.aman.auramusic.ui.themes.applemusic.filterHomeAlbums(rawReleases, counts)
                }
            }
        }
        if (community.isEmpty()) {
            launch {
                community = pipedService.communityPlaylists("trending hits").ifEmpty {
                    pipedService.communityPlaylists("viral songs")
                }
            }
        }
        if (moodCategories.isEmpty()) {
            launch {
                moodCategories = pipedService.fetchMoodAndGenres()
            }
        }
        if (dailyCharts.isEmpty()) {
            launch {
                dailyCharts = appleChartsRepository.dailyTop100(chartStorefront, chartLanguage)
            }
        }
        if (cityCharts.isEmpty()) {
            launch {
                cityCharts = appleChartsRepository.cityCharts(chartStorefront, chartLanguage)
            }
        }
    }
    var returnToSearch by remember { mutableStateOf(false) }
    val browseStack = remember(appSkin) { mutableStateListOf<AppleBrowse>() }
    fun leaveBrowse() {
        if (browseStack.isNotEmpty()) browseStack.removeAt(browseStack.lastIndex)
        if (returnToSearch && browseStack.isEmpty()) {
            selectedTab = AppleMusicTab.SEARCH
            returnToSearch = false
        }
    }
    var openPlaylist by remember { mutableStateOf<Pair<String, String>?>(null) }
    var openArtist by remember { mutableStateOf<String?>(null) }
    val artistBackStack = remember { mutableStateListOf<String>() }
    fun popArtist() {
        if (artistBackStack.isNotEmpty()) {
            openArtist = artistBackStack.removeAt(artistBackStack.lastIndex)
        } else {
            openArtist = null
        }
    }
    fun navigateToArtist(rawArtist: String) {
        val parts = rawArtist.split(",", "&", "feat.", "Feat.", "ft.", "Ft.")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
        if (parts.size > 1) {
            artistPickerChoices = parts
        } else {
            val target = parts.firstOrNull() ?: rawArtist
            val current = openArtist
            if (current != null && !current.equals(target, ignoreCase = true)) {
                artistBackStack.add(current)
            }
            openArtist = target
        }
    }
    var openLibraryCategory by remember { mutableStateOf<String?>(null) }
    fun openImportedPlaylist(item: Pair<String, String>, tracks: List<OnlineSong> = emptyList(), loading: Boolean = false) {
        detailSongs = tracks
        isDetailLoading = loading
        openSettings = false
        openPartyMode = false
        openArtist = null
        artistBackStack.clear()
        openSection = null
        openChart = null
        browseStack.clear()
        openLibraryCategory = null
        selectedTab = AppleMusicTab.LIBRARY
        openPlaylist = item
    }
    fun startLiveImportList(
        list: ImportList,
        isApple: Boolean,
        customTitle: String = "",
        artworkOverride: String = ""
    ) {
        liveImportJob?.cancel()
        val provider = if (isApple) "Apple Music" else "Spotify"
        val finalTitle = customTitle.ifBlank { list.title }.ifBlank { "$provider Playlist" }
        val coverArt = artworkOverride.ifBlank { list.artwork }
        if (coverArt.isNotBlank()) {
            ArtworkSmartCache.put("playlist:$finalTitle", coverArt)
            AppleMusicLibraryStore.saveArtworkCache(context, ArtworkSmartCache.snapshot())
        }
        val working = list.tracks.mapIndexed { i, track ->
            OnlineSong(
                id = "${IMPORT_PENDING_PREFIX}$i",
                title = track.title,
                artist = track.artist,
                album = finalTitle,
                artworkUrl = coverArt,
                durationSeconds = track.seconds,
                source = AudioSource.YOUTUBE,
                extractorTier = "Matching…"
            )
        }.toMutableList()
        val total = list.tracks.size
        liveImportKey = finalTitle
        liveImportSubtitle = if (total > 0) "$provider · Matching 0/$total…" else "$provider · 0 tracks"
        liveImportProgress = if (total > 0) 0f else null
        openImportedPlaylist(finalTitle to "$provider · $total tracks", working.toList(), loading = false)
        if (total == 0) return

        liveImportJob = coroutineScope.launch {
            var done = 0
            var matched = 0
            val matchedMap = linkedMapOf<Int, OnlineSong>()
            fun syncSavedIfPresent(finalPass: Boolean) {
                val idx = libraryPlaylists.indexOfFirst { it.first.equals(finalTitle, ignoreCase = true) }
                if (idx >= 0) {
                    val savedMatches = matchedMap.entries.sortedBy { it.key }.map { it.value }.distinctBy { it.id }
                    if (savedMatches.isNotEmpty()) {
                        AppleMusicLibraryStore.saveSongs(context, "custom_playlist_$finalTitle", savedMatches)
                        val label = if (finalPass) "$provider · ${savedMatches.size} tracks" else "$provider · Matching $done/$total…"
                        libraryPlaylists[idx] = finalTitle to label
                    }
                }
            }
            list.tracks.indices.chunked(3).forEach { batch ->
                val batchResults = batch.map { i ->
                    async(kotlinx.coroutines.Dispatchers.IO) {
                        val track = list.tracks[i]
                        val query = track.title + " " + track.artist.substringBefore(',').substringBefore(';')
                        val found = try {
                            SpotifyPlaylistSource.match(track, repository.searchImportCandidates(query))
                                ?: SpotifyPlaylistSource.match(track, repository.search(query, AudioSource.JIOSAAVN))
                        } catch (cancel: kotlinx.coroutines.CancellationException) {
                            throw cancel
                        } catch (_: Exception) {
                            null
                        }
                        i to found
                    }
                }.awaitAll()
                batchResults.forEach { (i, found) ->
                    done++
                    if (found != null) {
                        matched++
                        matchedMap[i] = found
                        working[i] = found
                    } else {
                        working[i] = working[i].copy(extractorTier = "Not found")
                    }
                }
                val isSavedNow = libraryPlaylists.any { it.first.equals(finalTitle, ignoreCase = true) }
                if (!isSavedNow && openPlaylist?.first != finalTitle) {
                    return@launch
                }
                if (liveImportKey == finalTitle) {
                    detailSongs = working.toList()
                    liveImportSubtitle = "$provider · Matching $done/$total… ($matched matched)"
                    liveImportProgress = done.toFloat() / total.coerceAtLeast(1)
                }
                syncSavedIfPresent(finalPass = false)
            }
            val finalArt = coverArt.ifBlank { matchedMap.values.firstOrNull { it.artworkUrl.isNotBlank() }?.artworkUrl.orEmpty() }
            if (finalArt.isNotBlank()) {
                ArtworkSmartCache.put("playlist:$finalTitle", finalArt)
                AppleMusicLibraryStore.saveArtworkCache(context, ArtworkSmartCache.snapshot())
            }
            if (liveImportKey == finalTitle) {
                detailSongs = working.toList()
                liveImportProgress = null
                liveImportSubtitle = "$provider · $matched of $total tracks"
            }
            syncSavedIfPresent(finalPass = true)
        }
    }
    fun handleSmartYtmImport(url: String, customTitle: String) {
        val trimmed = url.trim()
        if (isSpotifyImportLink(trimmed)) {
            if (SpotifyPlaylistSource.id(trimmed) == null) {
                importSheetApple = false
                android.widget.Toast.makeText(context, "Paste a public Spotify playlist link", android.widget.Toast.LENGTH_SHORT).show()
                return
            }
            liveImportJob?.cancel()
            val placeholder = customTitle.ifBlank { "Spotify Playlist" }
            liveImportKey = placeholder
            liveImportSubtitle = "Spotify · Loading tracks…"
            liveImportProgress = 0f
            openImportedPlaylist(placeholder to "Spotify", emptyList(), loading = true)
            liveImportJob = coroutineScope.launch {
                val loaded = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    runCatching { SpotifyPlaylistSource.preview(trimmed) }.getOrNull()
                }
                if (loaded != null && loaded.tracks.isNotEmpty()) {
                    startLiveImportList(loaded, isApple = false, customTitle = customTitle)
                } else {
                    liveImportKey = null
                    liveImportSubtitle = null
                    liveImportProgress = null
                    isDetailLoading = false
                    if (openPlaylist?.first == placeholder) openPlaylist = null
                    android.widget.Toast.makeText(context, "Couldn't load Spotify playlist. Make sure it's public.", android.widget.Toast.LENGTH_LONG).show()
                }
            }
            return
        }
        val appleParsed = applePlaylistLink(trimmed)
        if (appleParsed != null) {
            liveImportJob?.cancel()
            val placeholder = customTitle.ifBlank { "Apple Music Playlist" }
            liveImportKey = placeholder
            liveImportSubtitle = "Apple Music · Loading tracks…"
            liveImportProgress = 0f
            openImportedPlaylist(placeholder to "Apple Music", emptyList(), loading = true)
            liveImportJob = coroutineScope.launch {
                val page = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    runCatching { appleChartsRepository.fetchChartPlaylist(appleParsed.first, appleParsed.second) }.getOrNull()
                }
                if (page != null && page.tracks.isNotEmpty()) {
                    val list = ImportList(
                        title = page.title.ifBlank { "Apple Music Playlist" },
                        tracks = page.tracks.map { ImportTrack(it.title, it.artist, it.durationSeconds) },
                        skipped = 0,
                        preview = true,
                        artwork = page.artworkUrl
                    )
                    startLiveImportList(list, isApple = true, customTitle = customTitle)
                } else {
                    liveImportKey = null
                    liveImportSubtitle = null
                    liveImportProgress = null
                    isDetailLoading = false
                    if (openPlaylist?.first == placeholder) openPlaylist = null
                    android.widget.Toast.makeText(context, "Couldn't load Apple Music playlist. Make sure it's public.", android.widget.Toast.LENGTH_LONG).show()
                }
            }
            return
        }
        val parsed = pipedService.parseSmartYtmLink(trimmed)
        if (parsed == null) {
            android.widget.Toast.makeText(context, "Unrecognized Spotify, Apple Music, or YouTube link", android.widget.Toast.LENGTH_SHORT).show()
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
                    liveImportJob?.cancel()
                    val placeholder = customTitle.ifBlank { "YouTube Album" }
                    liveImportKey = placeholder
                    liveImportSubtitle = "YouTube Music · Loading tracks…"
                    liveImportProgress = null
                    openImportedPlaylist(placeholder to "YouTube Music Album", emptyList(), loading = true)
                    val (pl, tracks) = pipedService.fetchPlaylistDetails(parsed.browseId, null)
                    val finalTitle = customTitle.ifBlank { pl.title }.ifBlank { "YouTube Album" }
                    AppleMusicLibraryStore.saveImportedBrowseId(context, finalTitle, pl.id.ifBlank { parsed.browseId })
                    if (tracks.isNotEmpty()) {
                        AppleMusicLibraryStore.saveSongs(context, "custom_playlist_$finalTitle", tracks)
                    }
                    ArtworkSmartCache.put("playlist:$finalTitle", pl.artworkUrl.ifBlank { tracks.firstOrNull()?.artworkUrl })
                    AppleMusicLibraryStore.saveArtworkCache(context, ArtworkSmartCache.snapshot())
                    val item = finalTitle to if (tracks.isNotEmpty()) "YouTube Music Album · ${tracks.size} tracks" else "YouTube Music Album"
                    val idx = libraryAlbums.indexOfFirst { it.first.equals(finalTitle, ignoreCase = true) }
                    if (idx >= 0) libraryAlbums[idx] = item else libraryAlbums.add(0, item)
                    liveImportKey = null
                    liveImportSubtitle = null
                    liveImportProgress = null
                    openImportedPlaylist(item, tracks, loading = false)
                }
                is PipedService.SmartYtmLink.Playlist -> {
                    liveImportJob?.cancel()
                    val placeholder = customTitle.ifBlank { "YouTube Playlist" }
                    liveImportKey = placeholder
                    liveImportSubtitle = "YouTube Music · Loading tracks…"
                    liveImportProgress = null
                    openImportedPlaylist(placeholder to "YouTube Music", emptyList(), loading = true)
                    val (pl, tracks) = pipedService.fetchPlaylistDetails(parsed.browseId, null)
                    val finalTitle = customTitle.ifBlank { pl.title }.ifBlank { "YouTube Playlist" }
                    AppleMusicLibraryStore.saveImportedBrowseId(context, finalTitle, pl.id.ifBlank { parsed.browseId })
                    if (tracks.isNotEmpty()) {
                        AppleMusicLibraryStore.saveSongs(context, "custom_playlist_$finalTitle", tracks)
                    }
                    ArtworkSmartCache.put("playlist:$finalTitle", pl.artworkUrl.ifBlank { tracks.firstOrNull()?.artworkUrl })
                    AppleMusicLibraryStore.saveArtworkCache(context, ArtworkSmartCache.snapshot())
                    val item = finalTitle to if (tracks.isNotEmpty()) "YouTube Music · ${tracks.size} tracks" else "YouTube Music"
                    val idx = libraryPlaylists.indexOfFirst { it.first.equals(finalTitle, ignoreCase = true) }
                    if (idx >= 0) libraryPlaylists[idx] = item else libraryPlaylists.add(0, item)
                    liveImportKey = null
                    liveImportSubtitle = null
                    liveImportProgress = null
                    openImportedPlaylist(item, tracks, loading = false)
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
    var optionsTrack by remember { mutableStateOf<Pair<String, String>?>(null) }
    var optionsCollectionSongs by remember { mutableStateOf<List<OnlineSong>>(emptyList()) }
    var playlistPickerSong by remember { mutableStateOf<OnlineSong?>(null) }
    var newPlaylistPromptSong by remember { mutableStateOf<OnlineSong?>(null) }
    val downloadAllTracks: (List<OnlineSong>) -> Unit = { rawBatch ->
        val batch = rawBatch.filterNot(::isImportPendingSong)
        if (batch.isNotEmpty()) {
            android.widget.Toast.makeText(
                context,
                "Queueing ${batch.size} track${if (batch.size == 1) "" else "s"} in background…",
                android.widget.Toast.LENGTH_SHORT
            ).show()
            val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
            downloadCoordinator.enqueueAll(batch) { queued, skipped ->
                val msg = buildString {
                    if (queued > 0) append("Queued $queued track${if (queued == 1) "" else "s"}")
                    if (skipped > 0) {
                        if (isNotEmpty()) append(" · ")
                        append("$skipped unavailable")
                    }
                }.ifBlank { "All tracks already downloaded" }
                mainHandler.post {
                    android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    LaunchedEffect(openPlaylist, openArtist, localOnlyMode, offlineData) {
        val artist = openArtist
        val playlist = openPlaylist
        if (localOnlyMode) {
            isDetailLoading = false
            if (artist != null) {
                val matched = offlineData.artistSongs(artist)
                detailSongs = matched
                artistAlbums = matched
                    .groupBy { it.album.trim().ifBlank { "Unknown album" } }
                    .map { (alb, list) ->
                        OnlinePlaylist(
                            id = "offline_album:$alb",
                            title = alb,
                            subtitle = "${list.size} songs",
                            artworkUrl = list.firstOrNull { it.artworkUrl.isNotBlank() }?.artworkUrl.orEmpty()
                        )
                    }
                artistPortraitUrl = offlineData.artists.firstOrNull { it.name.equals(artist, ignoreCase = true) }?.artworkUrl?.ifBlank { null }
                    ?: matched.firstOrNull { it.artworkUrl.isNotBlank() }?.artworkUrl
                artistBio = null
                artistAudience = "${matched.size} offline song${if (matched.size == 1) "" else "s"} · ${artistAlbums.size} album${if (artistAlbums.size == 1) "" else "s"}"
                artistSimilarArtists = emptyList()
            } else if (playlist != null) {
                artistPortraitUrl = null
                val title = playlist.first
                val resolved = when (title) {
                    "Liked Songs" -> offlineData.liked
                    "Songs" -> offlineData.allTracks
                    "Recently Played" -> offlineData.recentlyPlayed
                    "Recently Added" -> offlineData.recentlyAdded
                    "Heavy Rotation" -> offlineData.heavyRotation
                    else -> offlineData.moodForTitle(title)?.songs
                        ?: offlineData.albumForTitle(title)?.songs
                        ?: offlineData.folderForName(title)?.songs
                        ?: run {
                            val saved = AppleMusicLibraryStore.loadSongs(context, "custom_playlist_$title")
                            val byId = offlineTracks.associateBy { it.id }
                            val byKey = offlineTracks.associateBy { "${it.title.trim().lowercase()}|${it.artist.trim().lowercase()}" }
                            saved.mapNotNull { s ->
                                byId[s.id] ?: byKey["${s.title.trim().lowercase()}|${s.artist.trim().lowercase()}"]
                            }
                        }
                }
                detailSongs = resolved
            }
            return@LaunchedEffect
        }
        if (artist != null) {
            isDetailLoading = true
            detailSongs = emptyList()
            artistAlbums = emptyList()
            artistBio = null
            artistAudience = null
            artistSimilarArtists = emptyList()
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
            artistBio = catalogue?.bio
            artistAudience = catalogue?.subscriberCountText
            artistSimilarArtists = catalogue?.similarArtists.orEmpty()
            artistAlbums.forEach { alb ->
                if (alb.id.isNotBlank()) AppleMusicLibraryStore.saveImportedBrowseId(context, alb.title, alb.id)
                if (alb.artworkUrl.isNotBlank()) ArtworkSmartCache.put("playlist:${alb.title}", alb.artworkUrl)
            }
            ArtworkSmartCache.put("artist:$artist", artistPortraitUrl ?: detailSongs.firstOrNull()?.artworkUrl)
            detailSongs.forEach { s -> ArtworkSmartCache.put("${s.title}|${s.artist}", s.artworkUrl) }
            AppleMusicLibraryStore.saveArtworkCache(context, ArtworkSmartCache.snapshot())
            isDetailLoading = false
        } else if (playlist != null) {
            if (liveImportKey == playlist.first) return@LaunchedEffect
            liveImportKey = null
            liveImportSubtitle = null
            liveImportProgress = null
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
            artistAlbums = emptyList()
            artistBio = null
            artistAudience = null
            artistSimilarArtists = emptyList()
            artistPortraitUrl = null
            isDetailLoading = false
        }
    }

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var searchFilter by rememberSaveable { mutableStateOf("All") }
    var searchResults by remember { mutableStateOf<List<OnlineSong>>(emptyList()) }
    var searchAlbumResults by remember { mutableStateOf<List<OnlinePlaylist>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }

    LaunchedEffect(searchQuery, localOnlyMode, offlineData) {
        if (localOnlyMode) {
            if (searchQuery.isBlank()) {
                searchResults = emptyList()
                searchAlbumResults = emptyList()
            } else {
                val matched = offlineData.songsForQuery(searchQuery, offlineFolderMap)
                searchResults = matched
                searchAlbumResults = offlineData.albums
                    .filter { alb ->
                        alb.title.contains(searchQuery, ignoreCase = true) ||
                            alb.artist.contains(searchQuery, ignoreCase = true) ||
                            alb.songs.any { s -> matched.any { it.id == s.id } }
                    }
                    .map { alb ->
                        OnlinePlaylist(
                            id = "offline_album:${alb.title}",
                            title = alb.title,
                            subtitle = listOfNotNull(alb.artist.takeIf { it.isNotBlank() }, "${alb.songs.size} songs").joinToString(" · "),
                            artworkUrl = alb.artworkUrl
                        )
                    }
            }
            isSearching = false
            return@LaunchedEffect
        }
        if (searchQuery.isBlank()) {
            searchResults = emptyList()
            searchAlbumResults = emptyList()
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
        val (fresh, albums) = kotlinx.coroutines.coroutineScope {
            val songsJob = async {
                runCatching {
                    repository.search(searchQuery, AudioSource.ALL)
                        .distinctBy { "${it.title.trim().lowercase()}|${it.artist.trim().lowercase()}" }
                        .take(50)
                }.getOrNull()
            }
            val albumsJob = async {
                runCatching { pipedService.searchAlbums(searchQuery) }.getOrNull()
            }
            songsJob.await() to albumsJob.await()
        }
        if (fresh != null) {
            if (fresh.isNotEmpty() || cached.isEmpty()) {
                searchResults = fresh
            }
            if (fresh.isNotEmpty()) {
                com.aman.auramusic.online.cache.AuraFeedSnapshotCache.saveSearchMemo(context, searchQuery, fresh)
            }
        }
        if (albums != null) {
            searchAlbumResults = albums
        }
        isSearching = false
    }

    val playYouTubeQuery: (String, String) -> Unit = { title, artist ->
        if (localOnlyMode) {
            val match = offlineTracks.firstOrNull {
                it.title.equals(title, ignoreCase = true) &&
                    (artist.isBlank() || it.artist.contains(artist, ignoreCase = true))
            } ?: offlineTracks.firstOrNull { it.title.contains(title, ignoreCase = true) }
            if (match != null) {
                requestPlayback(match, offlineTracks)
            } else {
                android.widget.Toast.makeText(context, "\"$title\" is not available offline", android.widget.Toast.LENGTH_SHORT).show()
            }
        } else {
            coroutineScope.launch {
                val query = "$title $artist".trim()
                val results = runCatching {
                    repository.search(query, AudioSource.YOUTUBE)
                }.getOrDefault(emptyList())
                val first = results.firstOrNull()
                if (first != null) {
                    requestPlayback(first, results)
                } else {
                    android.widget.Toast.makeText(context, "Could not find \"$title\" to play", android.widget.Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val handleNext: () -> Unit = {
        if (playbackState.queue.size > 1) {
            playbackManager.playNext(isManual = true)
        } else if (!localOnlyMode && liveTrendingSongs.isNotEmpty()) {
            val curIdx = liveTrendingSongs.indexOfFirst { it.id == playbackState.currentSong?.id }
            val nextIdx = if (curIdx >= 0) (curIdx + 1) % liveTrendingSongs.size else 0
            playbackManager.playSong(liveTrendingSongs[nextIdx], liveTrendingSongs)
        } else {
            playbackManager.playNext(isManual = true)
        }
    }

    val handlePrevious: () -> Unit = {
        if (playbackState.queue.size > 1) {
            playbackManager.playPrevious()
        } else if (!localOnlyMode && liveTrendingSongs.isNotEmpty()) {
            val curIdx = liveTrendingSongs.indexOfFirst { it.id == playbackState.currentSong?.id }
            val prevIdx = if (curIdx > 0) curIdx - 1 else liveTrendingSongs.lastIndex
            playbackManager.playSong(liveTrendingSongs[prevIdx], liveTrendingSongs)
        } else {
            playbackManager.playPrevious()
        }
    }

    val currentSong = playbackState.currentSong
    val currentSongId = currentSong?.id

    // Surface playback errors once per distinct failure message instead of failing silently.
    var lastShownPlaybackError by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(playbackState.errorMessage) {
        val msg = playbackState.errorMessage
        if (msg.isNullOrBlank()) {
            lastShownPlaybackError = null
        } else if (msg != lastShownPlaybackError) {
            lastShownPlaybackError = msg
            android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_LONG).show()
        }
    }

    // Party Mode Host & Guest playback sync (uses PartyPlaybackSyncPolicy without recomposing Shell every 150 ms)
    LaunchedEffect(partyState.connected, partyState.session?.role) {
        if (!partyState.connected || partyState.session?.role != PartyRole.HOST) return@LaunchedEffect
        var lastKey: Triple<String, Boolean, Long>? = null
        playbackManager.playbackState.collect { tick ->
            val song = tick.currentSong ?: return@collect
            val source = com.aman.auramusic.party.PartyPlaybackSyncPolicy.normalizeSource(song.source.name)
                ?: return@collect
            val key = Triple(song.id, tick.isPlaying, tick.currentPositionMs / 2000L)
            if (key == lastKey) return@collect
            lastKey = key
            partyRepository.sendPlayback(
                songId = song.id,
                title = song.title,
                artist = song.artist,
                artworkUrl = song.artworkUrl,
                source = source,
                positionMs = tick.currentPositionMs,
                isPlaying = tick.isPlaying
            )
        }
    }
    LaunchedEffect(
        partyState.connected,
        partyState.session?.role,
        partyState.playback?.songId,
        partyState.playback?.title,
        partyState.playback?.artist,
        partyState.playback?.source,
        partyState.playback?.isPlaying,
        partyState.playback?.positionMs,
        partyState.playback?.serverTimeMs
    ) {
        if (!partyState.connected || partyState.session?.role != PartyRole.GUEST) return@LaunchedEffect
        val remote = partyState.playback ?: return@LaunchedEffect
        if (remote.title.isBlank()) return@LaunchedEffect
        val normalizedSource = com.aman.auramusic.party.PartyPlaybackSyncPolicy.normalizeSource(remote.source)
            ?: return@LaunchedEffect
        val audioSource = if (normalizedSource == "JIOSAAVN") AudioSource.JIOSAAVN else AudioSource.YOUTUBE
        val elapsedMs = if (remote.serverTimeMs > 0L) (System.currentTimeMillis() - remote.serverTimeMs).coerceAtLeast(0L) else 0L
        val targetPosMs = com.aman.auramusic.party.PartyPlaybackSyncPolicy.targetPosition(
            positionMs = remote.positionMs,
            isPlaying = remote.isPlaying,
            elapsedSinceUpdateMs = elapsedMs
        )
        val localState = playbackManager.playbackState.value
        val localSong = localState.currentSong
        val localSource = localSong?.let { com.aman.auramusic.party.PartyPlaybackSyncPolicy.normalizeSource(it.source.name) }
        val same = com.aman.auramusic.party.PartyPlaybackSyncPolicy.sameTrack(
            currentSource = localSource,
            currentId = localSong?.id,
            currentTitle = localSong?.title,
            currentArtist = localSong?.artist,
            remoteSource = normalizedSource,
            remoteId = remote.songId,
            remoteTitle = remote.title,
            remoteArtist = remote.artist
        )
        if (!same) {
            val song = OnlineSong(
                id = remote.songId.ifBlank { "${remote.title}|${remote.artist}" },
                title = remote.title,
                artist = remote.artist,
                artworkUrl = remote.artworkUrl,
                source = audioSource
            )
            playbackManager.playSong(song, listOf(song), startPositionMs = targetPosMs)
            if (!remote.isPlaying) {
                playbackManager.setPlaying(false)
            }
        } else {
            if (kotlin.math.abs(localState.currentPositionMs - targetPosMs) > 3000L) {
                playbackManager.seekTo(targetPosMs)
            }
            if (localState.isPlaying != remote.isPlaying) {
                playbackManager.setPlaying(remote.isPlaying)
            }
        }
    }
    LaunchedEffect(partyState.connected, partyState.session?.role, partyState.hostCommand?.timestamp) {
        if (!partyState.connected || partyState.session?.role != PartyRole.GUEST) return@LaunchedEffect
        val cmd = partyState.hostCommand ?: return@LaunchedEffect
        when (cmd.command) {
            "play" -> {
                cmd.positionMs?.let { playbackManager.seekTo(it) }
                playbackManager.setPlaying(true)
            }
            "pause" -> {
                cmd.positionMs?.let { playbackManager.seekTo(it) }
                playbackManager.setPlaying(false)
            }
            "seek" -> cmd.positionMs?.let { playbackManager.seekTo(it) }
        }
    }
    LaunchedEffect(currentSongId) {
        val song = currentSong ?: return@LaunchedEffect
        runCatching { context.startService(Intent(context, PlaybackService::class.java)) }
        // Wait briefly for PlaybackService creation instead of polling every 150 ms in Compose.
        var svc = PlaybackService.currentInstance
        var attempts = 0
        while (svc == null && attempts < 20) {
            delay(50)
            svc = PlaybackService.currentInstance
            attempts++
        }
        if (svc != null && svc.currentOnlineSong?.id != song.id) {
            svc.startOnlinePlayback(
                song = song,
                isPlaying = playbackTicks.value.isPlaying,
                onPlayPause = { playbackManager.togglePlayPause() },
                onNext = handleNext,
                onPrevious = handlePrevious,
                onSeekTo = { pos -> playbackManager.seekTo(pos) }
            )
        }
    }
    LaunchedEffect(playbackManager, localOnlyMode) {
        if (playbackManager.playbackState.value.currentSong == null && options.getBoolean("persistent",true) && !localOnlyMode) {
            val store = com.aman.auramusic.online.util.LastPlayedStore
            if (store.getLastSourceType(context) == store.SOURCE_ONLINE) {
                val restored = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    store.getLastOnlineSong(context) to store.getLastOnlineQueue(context)
                }
                restored.first?.let { last ->
                    if (playbackManager.playbackState.value.currentSong == null && last.source != AudioSource.LOCAL &&
                        restored.second.any { it.id == last.id }) {
                        playbackManager.prepareSong(last,store.getLastPosition(context),restored.second)
                    }
                }
            }
        }
    }
    val displaySong = if (localOnlyMode) {
        currentSong?.takeIf { it.source == AudioSource.LOCAL || it.extractorTier == "Offline Download" }
    } else currentSong ?: recentlyPlayedSongs.firstOrNull()
    val handleTogglePlayPause: () -> Unit = {
        if (currentSong != null) {
            playbackManager.togglePlayPause()
        } else if (displaySong != null) {
            playbackManager.playSong(displaySong, if (options.getBoolean("persistent",true)) recentlyPlayedSongs.toList() else listOf(displaySong))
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
            else -> "HQ" to "256 kbps Opus / AAC • BitChord / RiPlay"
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
            qualityDetail = qDetail,
            availabilitySong = displaySong
        )
    } else {
        AppleMusicTrackUi(
            title = "Not Playing",
            artist = if (localOnlyMode) "Choose a song on this device" else "Search or tap a song on YouTube Music",
            isPlaying = false
        )
    }

    BackHandler(enabled = openChart != null || browseStack.isNotEmpty() || openNavigationStudio || isPlayerExpanded || openPlaylist != null || openArtist != null || openSection != null || openLibraryCategory != null || openSettings || openPartyMode) {
        when {
            openNavigationStudio -> openNavigationStudio = false
            isPlayerExpanded && playerMode != PlayerSheetMode.PLAYER -> playerMode = PlayerSheetMode.PLAYER
            isPlayerExpanded -> isPlayerExpanded = false
            openPartyMode -> openPartyMode = false
            openSettings -> openSettings = false
            openArtist != null -> popArtist()
            openPlaylist != null -> openPlaylist = null
            openChart != null -> openChart = null
            browseStack.isNotEmpty() -> leaveBrowse()
            openSection != null -> openSection = null
            openLibraryCategory != null -> openLibraryCategory = null
        }
    }

    val activeNavStyle = navStudioSettings.style
    val activeNavTuning = navStudioSettings.activeTuning()
    val effectiveGlassStyle = remember(activeNavStyle, activeNavTuning, glassRefractionEnabled) {
        if (activeNavStyle.floating) {
            AuraGlassStyle(
                blurDp = activeNavTuning.blurDp.toFloat(),
                vibrancy = activeNavTuning.vibrancy / 100f,
                lensHeightDp = (activeNavTuning.lensHeight / 100f) * 32f,
                lensAmountDp = (activeNavTuning.lensAmount / 100f) * 24f,
                depthEffect = activeNavTuning.depthEffect,
                chromaticAberration = activeNavTuning.chromaticAberration,
                rimOpacity = activeNavTuning.rimOpacity / 100f,
                refraction = glassRefractionEnabled && activeNavTuning.lensAmount > 0 && activeNavTuning.lensHeight > 0
            )
        } else {
            AuraGlassStyle(refraction = glassRefractionEnabled)
        }
    }

    androidx.compose.runtime.CompositionLocalProvider(
        LocalPlayerStudio provides studio,
        LocalMenuConfig provides glassConfig,
        LocalMenuRefraction provides glassRefractionEnabled
    ) {
    AuraThemeProvider(
        preset = ThemePreset.fromLegacySkin(appSkin),
        themeMode = themeMode,
        navBarStyle = navBarStyle,
        glassStyle = studio.glass(effectiveGlassStyle),
        glassConfig = glassConfig
    ) {
        val activeThemeTokens = ThemeProvider.tokens
        val view = androidx.compose.ui.platform.LocalView.current
        val window = (context as? Activity)?.window
        androidx.compose.runtime.SideEffect {
            if (window != null) {
                val systemBars = androidx.core.view.WindowCompat.getInsetsController(window, view)
                val lightBackground = !activeThemeTokens.isDark && !isPlayerExpanded &&
                    (activeThemeTokens.preset != ThemePreset.SPOTIFY || openSettings || openPartyMode)
                systemBars.isAppearanceLightStatusBars = lightBackground
                systemBars.isAppearanceLightNavigationBars = lightBackground
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                    window.isNavigationBarContrastEnforced = false
                }
                @Suppress("DEPRECATION")
                window.navigationBarColor = android.graphics.Color.TRANSPARENT
            }
        }
        val activeThemeShapes = ThemeProvider.shapes
        val appleDock = false
        val spotifyDock = activeThemeTokens.preset == ThemePreset.SPOTIFY && activeNavStyle == AuraNavStyle.YtMusic
        val themedDock = spotifyDock
        val hideThemedDock = themedDock && WindowInsets.ime.getBottom(LocalDensity.current) > 0
        val hideDock = hideThemedDock || openSettings
        val configuration = androidx.compose.ui.platform.LocalConfiguration.current
        val wideDock = themedDock && configuration.screenWidthDp >= 680 &&
            configuration.screenWidthDp > configuration.screenHeightDp
        var dockHeight by remember(appleDock, spotifyDock, wideDock) { mutableStateOf(0) }
        val reservedHeight = with(LocalDensity.current) {
            if (wideDock && !hideDock) dockHeight.toDp().coerceAtLeast(68.dp) else 0.dp
        }
        val usesFloatingNav = activeNavStyle.floating
        val canCollapseDock = activeNavStyle.floating && studio.flag("g.collapse", activeNavTuning.scrollCollapse)
        val needsBackdropGlass = activeNavStyle.floating ||
            activeNavTuning.background == NavBackground.Translucent ||
            activeThemeTokens.preset == ThemePreset.APPLE_MUSIC
        val menuCapture = studio.flag("g.popup", true) && glassConfig.isTranslucent && optionsTrack != null
        val captureScreen = ((!themedDock && needsBackdropGlass) || menuCapture) &&
            !isPlayerExpanded && !openNavigationStudio && !openSettings
        val glassBackdropState = rememberGlassBackdropState(
            enabled = captureScreen,
            allowOutsideThemePreset = menuCapture || activeNavStyle.floating || activeThemeTokens.preset == ThemePreset.APPLE_MUSIC
        )
        glassBackdropState.sampling = captureScreen
        var playerPopupOpen by remember { mutableStateOf(false) }
        val playerBackdropState = rememberGlassBackdropState(
            enabled = isPlayerExpanded && (activeThemeTokens.preset == ThemePreset.APPLE_MUSIC || menuCapture),
            allowOutsideThemePreset = true
        )
        playerBackdropState.sampling = isPlayerExpanded && (activeThemeTokens.preset == ThemePreset.APPLE_MUSIC || menuCapture) &&
            (optionsTrack != null || artistPickerChoices != null || playerPopupOpen)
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
    @Composable
    fun LocalLibraryDestination(activeLibraryCategory: String?, bottomOverlayPadding: PaddingValues) {
        androidx.compose.runtime.key(activeLibraryCategory) {
            val scanning by musicViewModel.isLoading.collectAsStateWithLifecycle()
            val pinned = activeLibraryCategory == "Pinned Folder"
            val isDeviceOnlyCategory = pinned || activeLibraryCategory in listOf("Local", "Local Songs")
            val pin = studio.pinnedFolder?.takeUnless { it in studio.hidden }
            val source = when {
                pinned -> remember(deviceOnlineSongs, offlineFolderMap, pin) {
                    pinnedTracks(deviceOnlineSongs, offlineFolderMap, pin)
                }
                isDeviceOnlyCategory -> deviceOnlineSongs
                activeLibraryCategory == "FLAC" -> offlineTracks.filter { it.format.equals("flac",true) }
                activeLibraryCategory == "History" -> if (localOnlyMode) offlineData.recentlyPlayed else recentlyPlayedSongs.toList()
                activeLibraryCategory == "Recently Liked" -> if (localOnlyMode) offlineData.liked else likedSongs.toList()
                activeLibraryCategory == "Top Artists" -> (if (localOnlyMode) offlineData.allTracks else (recentlyPlayedSongs + likedSongs + librarySongs + offlineTracks))
                    .distinctBy { it.id }
                    .sortedByDescending { playCounts.getInt(it.id, 0) }
                    .distinctBy { it.artist.trim().lowercase() }
                activeLibraryCategory == "Most Played" -> (if (localOnlyMode) offlineData.allTracks else (recentlyPlayedSongs + librarySongs + likedSongs + offlineTracks))
                    .distinctBy { it.id }.filter { playCounts.getInt(it.id,0)>0 }.sortedByDescending { playCounts.getInt(it.id,0) }
                else -> deviceOnlineSongs
            }
            LocalCollection(AppleMusicTab.LIBRARY, source,currentSong?.id,bottomOverlayPadding,
            folderMap = if (isDeviceOnlyCategory || activeLibraryCategory == "FLAC") offlineFolderMap else emptyMap(),
            heading = if (pinned && source.isNotEmpty()) pin?.substringAfterLast('/') else if (isDeviceOnlyCategory) "Local Songs" else activeLibraryCategory,
            back = { openLibraryCategory = null },
            access = if (isDeviceOnlyCategory) deviceAccess(audioGranted, scanning, scannedSongs.isNotEmpty(), pinned) else null,
            reviewFolders = { reviewFolders = true; openSettings = true },
            onRemovePin = if (pinned) ({ studio.pinFolder(null); openLibraryCategory = null }) else null,
            onPlayNext = { song ->
                val qTrack = com.aman.auramusic.playback.PlaybackQueueCoordinator.createTrack(song)
                val res = com.aman.auramusic.playback.PlaybackQueueCoordinator.playNext(qTrack)
                val msg = when (res) {
                    is com.aman.auramusic.playback.QueueActionResult.Added -> res.message
                    is com.aman.auramusic.playback.QueueActionResult.AlreadyQueued -> res.message
                }
                android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
            },
            onAddToQueue = { song ->
                val qTrack = com.aman.auramusic.playback.PlaybackQueueCoordinator.createTrack(song)
                val res = com.aman.auramusic.playback.PlaybackQueueCoordinator.addToQueue(qTrack)
                val msg = when (res) {
                    is com.aman.auramusic.playback.QueueActionResult.Added -> res.message
                    is com.aman.auramusic.playback.QueueActionResult.AlreadyQueued -> res.message
                }
                android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
            },
            settings = { openSettings = true },
            reload = {
                if (androidx.core.content.ContextCompat.checkSelfPermission(context, audioPermission) ==
                    android.content.pm.PackageManager.PERMISSION_GRANTED) musicViewModel.loadSongs(forceRefresh = true)
                else audioPermissionLauncher.launch(audioPermission)
            }, play = { song, queue -> requestPlayback(song, queue) })
        }
    }

    CompositionLocalProvider(
        com.aman.auramusic.ui.themes.spotify.LocalSpotifyId provides currentSong?.id,
        com.aman.auramusic.ui.themes.spotify.LocalSpotifyPlaying provides playbackState.isPlaying,
        LocalGlassBackdrop provides glassBackdropState,
        LocalNavArtworkSeed provides navArtworkSeed,
        com.aman.auramusic.ui.themes.applemusic.LocalAuraProfilePhoto provides authState.photoUrl,
        com.aman.auramusic.ui.themes.applemusic.LocalAppleDownloadedIds provides remember(allDownloads) {
            allDownloads.asSequence()
                .filter { it.statusEnum() == com.aman.auramusic.download.DownloadStatus.COMPLETED }
                .map { it.songId }
                .toHashSet()
        }
    ) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .recordAuraMusicMenuAnchor()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        activeThemeTokens.background,
                        activeThemeTokens.background
                    )
                )
            )
    ) {
        val navBarInsetBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val bottomOverlayPadding = PaddingValues(
            bottom = when {
                openSettings -> navBarInsetBottom
                hideThemedDock || wideDock -> 12.dp
                themedDock && dockHeight > 0 -> with(LocalDensity.current) { dockHeight.toDp() + 10.dp }
                else -> (activeNavTuning.heightDp + if (usesFloatingNav) 104 else 86).dp
            }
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
                .padding(bottom = reservedHeight)
                .then(if (themedDock) Modifier.windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)).imePadding() else Modifier)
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
                        val source = com.aman.auramusic.party.PartyPlaybackSyncPolicy.normalizeSource(song.source.name)
                        if (source == null) {
                            android.widget.Toast.makeText(
                                context,
                                "Party Mode supports online songs only (YouTube Music / JioSaavn).",
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                        } else {
                            partyRepository.sendPlayback(
                                songId = song.id,
                                title = song.title,
                                artist = song.artist,
                                artworkUrl = song.artworkUrl,
                                source = source,
                                positionMs = playbackTicks.value.currentPositionMs,
                                isPlaying = playbackState.isPlaying
                            )
                        }
                    }
                }
            )
            openSettings -> AuraMusicSettingsScreen(
                startInFolders = reviewFolders,
                contentPadding = bottomOverlayPadding,
                onBack = { openSettings = false },
                audioFolders = folders,
                scanAudio = {
                    if (androidx.core.content.ContextCompat.checkSelfPermission(context, audioPermission) ==
                        android.content.pm.PackageManager.PERMISSION_GRANTED) musicViewModel.loadSongs(forceRefresh = true)
                    else audioPermissionLauncher.launch(audioPermission)
                },
                previewArtwork = displaySong?.artworkUrl.orEmpty(),
                handleSettingsBack = !openNavigationStudio && !isPlayerExpanded,
                localOnlyMode = localOnlyMode,
                onLocalOnlyModeChange = {
                    localOnlyMode = it
                    playbackManager.setLocalOnly(it)
                    openArtist = null
                    artistBackStack.clear()
                    openPlaylist = null
                    openSection = null
                    openLibraryCategory = null
                    openChart = null
                    browseStack.clear()
                    selectedTab = AppleMusicTab.HOME
                    AppleMusicLibraryStore.saveLocalOnlyMode(context, it)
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
                onSkipSilenceChange = { musicViewModel.setSkipSilence(it) },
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
                animatedArt = animatedArtwork,
                onAnimatedArtChange = {
                    animatedArtwork = it
                    AppleMusicLibraryStore.saveAnimatedArtwork(context, it)
                },
                squareArtwork = squareArtwork,
                onSquareArtworkChange = setSquareArtwork,
                dynamicColorsEnabled = dynamicColorsEnabled,
                onDynamicColorsChange = {
                    dynamicColorsEnabled = it
                    AppleMusicLibraryStore.saveDynamicColors(context, it)
                },
                appSkin = appSkin,
                onAppSkinChange = changeSkin@{
                    if (appSkin == it) return@changeSkin
                    appSkin = it
                    val preset = ThemePreset.fromLegacySkin(it)
                    ThemeRepository.savePreset(context, preset)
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
                onSelectAuraNavStyle = { selectedStyle ->
                    val updated = navStudioSettings.withStyle(selectedStyle)
                    navStudioSettings = updated
                    navBarStyle = updated.toLegacyNavBarStyle()
                    ThemeRepository.saveNavBarStyle(context, navBarStyle)
                    ThemeRepository.saveNavStudioSettings(context, updated)
                },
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
                glassConfig = glassConfig,
                onGlassConfigChange = { next ->
                    glassConfig = next.normalized()
                    ThemeRepository.saveAuraGlassConfig(context, glassConfig)
                },
                authState = authState,
                onContinueWithGoogle = {
                    val act = context as? Activity ?: return@AuraMusicSettingsScreen
                    coroutineScope.launch { authManager.signInWithGoogle(act, switchAccount = false) }
                },
                onSwitchAccount = {
                    val act = context as? Activity ?: return@AuraMusicSettingsScreen
                    coroutineScope.launch { authManager.signInWithGoogle(act, switchAccount = true) }
                },
                onSignOut = {
                    coroutineScope.launch { authManager.signOut() }
                },
                onConnectYouTube = { startYouTubeAuthorization() },
                onDisconnectYouTube = { authManager.disconnectYouTube() },
                onDownloadFolder = { openSettings = false; selectedTab = AppleMusicTab.LIBRARY; openLibraryCategory = "Downloaded" },
                onClearAllDownloads = { downloadCoordinator.clearAllDownloads() },
                onAppleImport = { importSheetApple = true },
                onSpotifyImport = { importSheetApple = false },
                onImportSpotifyPlaylist = { playlist ->
                    if (playlist.tracks.isEmpty() && !playlist.tracksLoaded) {
                        handleSmartYtmImport("spotify:playlist:" + playlist.id, playlist.name)
                    } else {
                        val tracks = playlist.tracks.map { track ->
                            ImportTrack(
                                title = track.name,
                                artist = track.artistText,
                                seconds = track.durationSeconds
                            )
                        }
                        if (tracks.isNotEmpty()) {
                            startLiveImportList(
                                list = ImportList(
                                    title = playlist.name,
                                    tracks = tracks,
                                    skipped = 0,
                                    preview = false,
                                    artwork = playlist.imageUrl
                                ),
                                isApple = false,
                                customTitle = playlist.name,
                                artworkOverride = playlist.imageUrl
                            )
                        }
                    }
                },
                onOpenPartyMode = {
                    openPartyMode = true
                },
                partyState = partyState,
                recentlyPlayedSongs = recentlyPlayedSongs.toList(),
                likedCount = likedSongs.size,
                libraryCount = librarySongs.size,
                downloadedCount = allDownloads.count { it.statusEnum() == com.aman.auramusic.download.DownloadStatus.COMPLETED },
                downloadedBytes = remember(allDownloads) {
                    allDownloads
                        .filter { it.statusEnum() == com.aman.auramusic.download.DownloadStatus.COMPLETED }
                        .sumOf { it.totalBytes.coerceAtLeast(it.downloadedBytes) }
                },
                onPlaySong = { song, queue ->
                    requestPlayback(song, queue)
                },
                onRemoveHistoryItem = { item ->
                    recentlyPlayedSongs.removeAll { it.id == item.id }
                    recentTimestamps.remove(item.id)
                },
                onClearHistory = {
                    recentlyPlayedSongs.clear()
                    recentTimestamps.clear()
                },
                historyTimestamps = recentTimestamps.toMap(),
                currentTrackId = currentSong?.id
            )
            activeLibraryCategory == "Cached Audio" -> {
                AudioCacheBrowserPage(
                    padding = bottomOverlayPadding,
                    knownTracks = remember(recentlyPlayedSongs.size, likedSongs.size, librarySongs.size, offlineTracks.size) {
                        (recentlyPlayedSongs + likedSongs + librarySongs + offlineTracks).distinctBy { it.id }
                    },
                    onPlayTrack = { song -> requestPlayback(song, listOf(song)) },
                    onBack = { openLibraryCategory = null }
                )
            }
            activeLibraryCategory in listOf("Pinned Folder","Local","Local Songs","FLAC","History","Most Played","Recently Liked","Top Artists") -> LocalLibraryDestination(activeLibraryCategory, bottomOverlayPadding)
            activeArtist != null -> {
                val isArtistSaved = libraryArtists.any { it.first.equals(activeArtist, ignoreCase = true) }
                ArtistDetailPage(
                    artistName = activeArtist,
                    contentPadding = bottomOverlayPadding,
                    onBack = { popArtist() },
                    onSongClick = { title, artist ->
                        playYouTubeQuery(title, artist)
                    },
                    onPlaylistClick = { title, subtitle ->
                        openArtist = null
                        openPlaylist = title to subtitle
                    },
                    artistPortraitUrl = artistPortraitUrl,
                    animatedArt = animatedArtwork && !isPlayerExpanded,
                    currentArtistSong = currentSong,
                    artistPlaying = playbackState.isPlaying,
                    toggleArtistPlayback = handleTogglePlayPause,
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
                    artistBio = artistBio,
                    artistAudience = artistAudience,
                    similarArtists = artistSimilarArtists,
                    onArtistClick = { navigateToArtist(it) },
                    isLoading = isDetailLoading,
                    onOnlineSongClick = { song, queue ->
                        requestPlayback(song, queue)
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
                    "Liked Songs" -> if (localOnlyMode) offlineData.liked else likedSongs.toList()
                    "Songs" -> if (localOnlyMode) offlineData.allTracks else librarySongs.toList()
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
                                source = if (localOnlyMode) AudioSource.LOCAL else runCatching { AudioSource.valueOf(d.sourceName) }.getOrDefault(AudioSource.JIOSAAVN),
                                streamUrl = d.localPathOrUri,
                                format = d.fileExtension.uppercase(),
                                extractorTier = "Offline Download"
                            )
                        }
                    else -> detailSongs
                }
                PlaylistDetailPage(
                    title = activePlaylist.first,
                    subtitle = if (liveImportKey == activePlaylist.first && liveImportSubtitle != null) liveImportSubtitle!! else activePlaylist.second,
                    contentPadding = bottomOverlayPadding,
                    onBack = {
                        if (liveImportKey == activePlaylist.first && !isSaved) {
                            liveImportJob?.cancel()
                            liveImportKey = null
                            liveImportSubtitle = null
                            liveImportProgress = null
                        }
                        openPlaylist = null
                    },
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
                                val matched = folderSongs.filterNot(::isImportPendingSong)
                                if (matched.isNotEmpty()) {
                                    AppleMusicLibraryStore.saveSongs(context, "custom_playlist_${activePlaylist.first}", matched)
                                }
                                val savedSubtitle = if (liveImportKey == activePlaylist.first && matched.isNotEmpty()) {
                                    "${activePlaylist.second.substringBefore(" · ").ifBlank { "Playlist" }} · ${matched.size} tracks"
                                } else {
                                    activePlaylist.second
                                }
                                targetList.add(0, activePlaylist.first to savedSubtitle)
                                android.widget.Toast.makeText(context, "Saved to Library", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    onOnlineSongClick = { song, queue ->
                        if (isImportPendingSong(song)) {
                            playYouTubeQuery(song.title, song.artist)
                        } else {
                            val playable = queue.filterNot(::isImportPendingSong).ifEmpty { listOf(song) }
                            requestPlayback(song, playable)
                        }
                    },
                    onMoreClick = { title, artist ->
                        optionsTrack = title to artist
                    },
                    onArtistClick = { navigateToArtist(it) },
                    onDownloadAll = downloadAllTracks,
                    matchingProgress = if (liveImportKey == activePlaylist.first) liveImportProgress else null
                )
            }
            activeLibraryCategory != null -> LibraryCategoryContent(
                category = activeLibraryCategory,
                localOnlyMode = localOnlyMode,
                offlineData = offlineData,
                libraryAlbums = libraryAlbums,
                libraryPlaylists = libraryPlaylists,
                libraryArtists = libraryArtists,
                deviceOnlineSongs = deviceOnlineSongs,
                librarySongs = librarySongs,
                likedSongs = likedSongs,
                allDownloads = allDownloads,
                safDownloadUri = safDownloadUri,
                downloadCoordinator = downloadCoordinator,
                artistsListState = artistsListState,
                contentPadding = bottomOverlayPadding,
                onBack = { openLibraryCategory = null },
                onOpenPlaylist = { title, sub -> openPlaylist = title to sub },
                onOpenArtist = { artistName -> openArtist = artistName },
                onImportLink = { url, customTitle ->
                    if (localOnlyMode) android.widget.Toast.makeText(context, "Turn off Local Only Mode to import online links", android.widget.Toast.LENGTH_SHORT).show()
                    else handleSmartYtmImport(url, customTitle)
                },
                onPlayDownloaded = { target, queue -> requestPlayback(target, queue) },
                onSafUriChanged = { safDownloadUri = it },
                onSongClick = { title, artist -> playYouTubeQuery(title, artist) },
                onOnlineSongClick = { song, queue ->
                    requestPlayback(song, queue)
                },
                onMoreClick = { title, artist -> optionsTrack = title to artist }
            )
            openChart != null -> com.aman.auramusic.ui.themes.applemusic.AppleChartDetailScreen(
                chart = openChart!!,
                contentPadding = bottomOverlayPadding,
                loadPlaylist = { ref ->
                    appleChartsRepository.fetchChartPlaylist(
                        storefront = ref.storefrontHint.ifBlank { chartStorefront },
                        playlistId = ref.playlistId,
                        language = chartLanguage
                    )
                },
                onBack = { openChart = null },
                onPlayTrack = { track -> playYouTubeQuery(track.title, track.artist) },
                onMoreClick = { title, artist -> optionsTrack = title to artist }
            )
            browseStack.isNotEmpty() -> {
                val activeBrowse = browseStack.last()
                val browseIsAlbum = activeBrowse.album != null ||
                    activeBrowse.collection?.subtitle?.contains("Album", ignoreCase = true) == true ||
                    activeBrowse.collection?.subtitle?.contains("Single", ignoreCase = true) == true
                val browseIsRelease = activeBrowse.album != null || activeBrowse.collection != null
                val browseTargetList = if (browseIsAlbum) libraryAlbums else libraryPlaylists
                val browseSaved = browseIsRelease && browseTargetList.any { it.first.equals(activeBrowse.title, ignoreCase = true) }
                val browseSubtitle = activeBrowse.collection?.subtitle ?: activeBrowse.album?.artist.orEmpty()
                AppleBrowsePage(
                activeBrowse, bottomOverlayPadding, currentSong?.id,
                loadCollection = { pipedService.getMusicCollectionSongs(it) }, images = liveTrendingSongs,
                loadAlbum = { seed ->
                    try {
                        val albumTitle = seed.releaseName()
                        val entry = if (albumTitle.isNotBlank()) {
                            pipedService.findBestAlbum(albumTitle, seed.artist)
                        } else null
                        val resolved = entry ?: artistRepository.getArtistCatalogue(seed.artist)?.albums?.let { albums ->
                            pipedService.bestAlbumMatch(seed.albumPage().title, seed.artist, albums)
                        }
                        if (resolved == null) emptyList() else pipedService.getMusicCollectionSongs(
                            resolved, oauthAccessToken = authState.youtubeAccessToken.ifBlank { null })
                    } catch (cancel: kotlinx.coroutines.CancellationException) {
                        throw cancel
                    } catch (_: Exception) { emptyList() }
                },
                search = { repository.search(it, AudioSource.ALL) },
                loadCategoryPage = { bId, p -> pipedService.fetchCategoryBrowsePage(bId, p) },
                moodCategories = moodCategories,
                categoryArtwork = categoryArtwork,
                onLoadCategoryArtwork = loadCategoryArtwork,
                openCollection = { browseStack.add(AppleBrowse(it.title, collection = it)) },
                openArtist = { navigateToArtist(it) },
                onMoodCategoryClick = { cat ->
                    browseStack.add(
                        AppleBrowse(
                            title = cat.title,
                            browseId = cat.browseId,
                            params = cat.params,
                            tintColor = Color(cat.colorArgb)
                        )
                    )
                },
                back = { leaveBrowse() },
                category = { browseStack.add(AppleBrowse(it)) },
                play = { song, queue ->
                    requestPlayback(song, queue)
                },
                more = { optionsTrack = it.title to it.artist },
                saved = browseSaved,
                onToggleSave = if (browseIsRelease) ({
                    val idx = browseTargetList.indexOfFirst { it.first.equals(activeBrowse.title, ignoreCase = true) }
                    if (idx >= 0) {
                        browseTargetList.removeAt(idx)
                    } else {
                        val art = activeBrowse.collection?.artworkUrl?.ifBlank { activeBrowse.album?.artworkUrl.orEmpty() }
                            ?: activeBrowse.album?.artworkUrl.orEmpty()
                        if (art.isNotBlank()) ArtworkSmartCache.put("playlist:${activeBrowse.title}", art)
                        browseTargetList.add(0, activeBrowse.title to browseSubtitle.ifBlank { if (browseIsAlbum) "Album" else "Playlist" })
                    }
                }) else null,
                onMoreCollection = { title, sub ->
                    optionsCollectionSongs = emptyList()
                    optionsTrack = title to sub
                },
                onMoreCollectionSongs = { title, sub, list ->
                    optionsCollectionSongs = list
                    optionsTrack = title to sub
                },
                onDownloadAll = downloadAllTracks,
                onProfileClick = { openSettings = true }
            )
            }
            activeSection != null -> if (localOnlyMode && activeSection in setOf("Recently Played", "Recently Added", "Heavy Rotation", "Songs")) {
                val offSongs = when (activeSection) {
                    "Recently Played" -> offlineData.recentlyPlayed
                    "Recently Added" -> offlineData.recentlyAdded
                    "Heavy Rotation" -> offlineData.heavyRotation
                    else -> offlineData.allTracks
                }
                PlaylistDetailPage(
                    title = activeSection,
                    subtitle = "${offSongs.size} offline songs",
                    contentPadding = bottomOverlayPadding,
                    onBack = { openSection = null },
                    onSongClick = { title, artist -> playYouTubeQuery(title, artist) },
                    liveSongs = offSongs,
                    isLibraryFolder = true,
                    onOnlineSongClick = { song, queue ->
                        requestPlayback(song, queue)
                    },
                    onMoreClick = { title, artist -> optionsTrack = title to artist }
                )
            } else if (activeSection == "Daily Top 100") {
                com.aman.auramusic.ui.themes.applemusic.AppleDailyTop100GridScreen(
                    charts = dailyCharts,
                    contentPadding = bottomOverlayPadding,
                    onBack = { openSection = null },
                    onOpenChart = { openChart = it }
                )
            } else if (activeSection == "City Charts") {
                com.aman.auramusic.ui.themes.applemusic.AppleCityChartsGridScreen(
                    cities = cityCharts,
                    contentPadding = bottomOverlayPadding,
                    onBack = { openSection = null },
                    onOpenChart = { openChart = it }
                )
            } else if (activeSection == "Top 100: Global") {
                PlaylistDetailPage(
                    title = "Top 100: Global",
                    subtitle = "Global Top 100 • YouTube Music",
                    contentPadding = bottomOverlayPadding,
                    onBack = { openSection = null },
                    onSongClick = { title, artist -> playYouTubeQuery(title, artist) },
                    liveSongs = sectionSongs.ifEmpty { liveTrendingSongs },
                    onOnlineSongClick = { song, queue ->
                        requestPlayback(song, queue)
                    },
                    onMoreClick = { title, artist -> optionsTrack = title to artist }
                )
            } else if (activeThemeTokens.preset == ThemePreset.SPOTIFY) {
                com.aman.auramusic.ui.themes.spotify.SpotifyShelfScreen(
                    activeSection, bottomOverlayPadding, sectionSongs, currentSong?.id,
                    randomArtists, effectiveHomeFeed.updatedPlaylists, { openSection = null },
                    { song ->
                        requestPlayback(song, sectionSongs)
                    },
                    { optionsTrack = it.title to it.artist }, { openArtist = it },
                    { openPlaylist = it.title to it.subtitle }
                )
            } else if (activeThemeTokens.preset == ThemePreset.APPLE_MUSIC) {
                com.aman.auramusic.ui.themes.applemusic.AppleShelfScreen(
                    activeSection, bottomOverlayPadding, sectionSongs, currentSong?.id,
                    randomArtists, when (activeSection) {
                        "New Albums" -> releases
                        "Trending Community Playlists" -> community
                        else -> effectiveHomeFeed.updatedPlaylists
                    }, { openSection = null },
                    { song ->
                        if (activeSection == "New Albums") browseStack.add(song.albumPage())
                        else requestPlayback(song, sectionSongs)
                    },
                    { optionsTrack = it.title to it.artist }, { openArtist = it },
                    { if (activeSection == "New Albums" || activeSection == "Trending Community Playlists")
                        browseStack.add(AppleBrowse(it.title, collection = it))
                      else openPlaylist = it.title to it.subtitle }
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
                        requestPlayback(song, queue)
                    }
                )
            }
            selectedTab == AppleMusicTab.HOME -> if (localOnlyMode) LocalOfflineHomeScreen(
                data = offlineData,
                currentTrackId = playbackState.currentSong?.id,
                nowPlayingArtworkUrl = currentSong?.artworkUrl,
                profilePhotoUrl = authState.photoUrl,
                contentPadding = bottomOverlayPadding,
                onPlaySong = { song, queue ->
                    requestPlayback(song, queue)
                },
                onOpenAlbum = { alb -> openPlaylist = alb.title to "${alb.songs.size} songs" },
                onOpenArtist = { art -> openArtist = art.name },
                onOpenMood = { mix -> openPlaylist = mix.title to mix.subtitle },
                onOpenFolder = { folder -> openPlaylist = folder.name to "${folder.songs.size} tracks" },
                onOpenLiked = { openPlaylist = "Liked Songs" to "${offlineData.liked.size} Songs" },
                onOpenSection = { sec ->
                    when (sec) {
                        "Albums" -> { selectedTab = AppleMusicTab.LIBRARY; openLibraryCategory = "Albums" }
                        "Artists" -> { selectedTab = AppleMusicTab.LIBRARY; openLibraryCategory = "Artists" }
                        else -> openSection = sec
                    }
                },
                onMoreClick = { title, artist -> optionsTrack = title to artist },
                onProfileClick = { openSettings = true },
                onScan = {
                    if (androidx.core.content.ContextCompat.checkSelfPermission(context, audioPermission) ==
                        android.content.pm.PackageManager.PERMISSION_GRANTED) musicViewModel.loadSongs(forceRefresh = true)
                    else audioPermissionLauncher.launch(audioPermission)
                },
                listState = homeListState
            ) else com.aman.auramusic.ui.themes.ThemedHomeScreen(
                releaseAlbums = releases, community = community,
                openCollection = { browseStack.add(AppleBrowse(it.title, collection = it)) },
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
                nowPlayingArtworkUrl = currentSong?.artworkUrl,
                moodCategories = moodCategories,
                moodArtwork = categoryArtwork,
                onLoadMoodArtwork = loadCategoryArtwork,
                onMoodCategoryClick = { cat ->
                    browseStack.add(
                        AppleBrowse(
                            title = cat.title,
                            browseId = cat.browseId,
                            params = cat.params,
                            tintColor = Color(cat.colorArgb)
                        )
                    )
                },
                profilePhotoUrl = authState.photoUrl,
                homeResetTrigger = homeResetTrigger,
                onLoadMoodSongs = { query ->
                    runCatching { repository.search(query, AudioSource.ALL) }.getOrDefault(emptyList())
                },
                onLoadMoodCategoryPage = { bId, p ->
                    pipedService.fetchCategoryBrowsePage(bId, p)
                },
                dailyCharts = dailyCharts,
                onOpenChart = { openChart = it },
                onOnlineSongClick = { song, queue ->
                    requestPlayback(song, queue)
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
            selectedTab == AppleMusicTab.NEW -> if (localOnlyMode) LocalOfflineNewScreen(
                data = offlineData,
                currentTrackId = playbackState.currentSong?.id,
                profilePhotoUrl = authState.photoUrl,
                contentPadding = bottomOverlayPadding,
                onPlaySong = { song, queue ->
                    requestPlayback(song, queue)
                },
                onOpenAlbum = { alb -> openPlaylist = alb.title to "${alb.songs.size} songs" },
                onOpenArtist = { art -> openArtist = art.name },
                onOpenMood = { mix -> openPlaylist = mix.title to mix.subtitle },
                onOpenLiked = { openPlaylist = "Liked Songs" to "${offlineData.liked.size} Songs" },
                onOpenSection = { sec ->
                    when (sec) {
                        "Albums" -> { selectedTab = AppleMusicTab.LIBRARY; openLibraryCategory = "Albums" }
                        "Artists" -> { selectedTab = AppleMusicTab.LIBRARY; openLibraryCategory = "Artists" }
                        else -> openSection = sec
                    }
                },
                onMoreClick = { title, artist -> optionsTrack = title to artist },
                onProfileClick = { openSettings = true },
                onScan = {
                    if (androidx.core.content.ContextCompat.checkSelfPermission(context, audioPermission) ==
                        android.content.pm.PackageManager.PERMISSION_GRANTED) musicViewModel.loadSongs(forceRefresh = true)
                    else audioPermissionLauncher.launch(audioPermission)
                },
                listState = newListState
            ) else com.aman.auramusic.ui.themes.ThemedExploreScreen(
                appleHomeFeed = effectiveHomeFeed,
                appleHomeHistory = recentlyPlayedSongs,
                contentPadding = bottomOverlayPadding,
                onSongClick = { title, artist ->
                    playYouTubeQuery(title, artist)
                },
                onPlaylistClick = { title, subtitle ->
                    if (activeThemeTokens.preset == ThemePreset.APPLE_MUSIC && subtitle == "Mood & Genre") {
                        val matched = moodCategories.firstOrNull { it.title.equals(title, ignoreCase = true) }
                        if (matched != null) {
                            browseStack.add(
                                AppleBrowse(
                                    title = matched.title,
                                    browseId = matched.browseId,
                                    params = matched.params,
                                    tintColor = Color(matched.colorArgb)
                                )
                            )
                        } else {
                            browseStack.add(AppleBrowse(title))
                        }
                    }
                    else openPlaylist = title to subtitle
                },
                liveSongs = liveTrendingSongs,
                featuredSongs = newFeaturedSongs,
                latestReleaseSongs = newLatestReleases,
                musicVideoSongs = newMusicVideos,
                exploreFeed = effectiveExploreFeed,
                dailyCharts = dailyCharts,
                cityCharts = cityCharts,
                onOpenChart = { openChart = it },
                currentTrackId = playbackState.currentSong?.id,
                onOnlineSongClick = { song, queue ->
                    requestPlayback(song, queue)
                },
                onMoreClick = { title, artist ->
                    optionsTrack = title to artist
                },
                onSectionClick = { sectionTitle ->
                    if (sectionTitle == "Moods & Genres" && activeThemeTokens.preset == ThemePreset.APPLE_MUSIC)
                        browseStack.add(AppleBrowse(sectionTitle))
                    else openSection = sectionTitle
                },
                onScrollMinimizeChange = {},
                onProfileClick = { openSettings = true },
                listState = newListState
            )
            selectedTab == AppleMusicTab.LIBRARY -> com.aman.auramusic.ui.themes.ThemedLibraryScreen(
                deviceSongs = deviceOnlineSongs,
                deviceFolders = offlineFolderMap,
                playDevice = { song, queue -> requestPlayback(song, queue) },
                folderShortcut = studio.pinnedFolder?.takeUnless { it in studio.hidden || !audioGranted }?.let { path ->
                    { PinnedFolderShortcut(path, path in folders, { openLibraryCategory = "Pinned Folder" }, { studio.pinFolder(null) }) }
                },
                contentPadding = bottomOverlayPadding,
                onPlaylistClick = { title, subtitle ->
                    if (activeThemeTokens.preset == ThemePreset.APPLE_MUSIC && subtitle == "Mood & Genre") {
                        val matched = moodCategories.firstOrNull { it.title.equals(title, ignoreCase = true) }
                        if (matched != null) {
                            browseStack.add(
                                AppleBrowse(
                                    title = matched.title,
                                    browseId = matched.browseId,
                                    params = matched.params,
                                    tintColor = Color(matched.colorArgb)
                                )
                            )
                        } else {
                            browseStack.add(AppleBrowse(title))
                        }
                    }
                    else openPlaylist = title to subtitle
                },
                onCategoryClick = { category ->
                    openLibraryCategory = category
                },
                likedSongs = if (localOnlyMode) offlineData.liked else likedSongs,
                onOpenLikedSongs = {
                    val count = if (localOnlyMode) offlineData.liked.size else likedSongs.size
                    openPlaylist = "Liked Songs" to "$count Songs"
                },
                recentlyAddedItems = if (localOnlyMode) {
                    (offlineData.moodMixes.map { it.title to it.subtitle } +
                        offlineData.albums.map { it.title to listOfNotNull(it.artist.takeIf { a -> a.isNotBlank() }, "${it.songs.size} songs").joinToString(" · ") })
                        .distinctBy { it.first.lowercase() }
                        .take(12)
                } else (libraryPlaylists + libraryAlbums).distinctBy { it.first.lowercase() }
                    .let { if (activeThemeTokens.preset in listOf(ThemePreset.SPOTIFY,ThemePreset.APPLE_MUSIC)) it else it.take(12) },
                onRemoveRecentlyAdded = { item ->
                    if (!localOnlyMode) {
                        libraryPlaylists.remove(item)
                        libraryAlbums.remove(item)
                    }
                },
                recommendedItems = if (localOnlyMode) emptyList() else recommendedLibraryPlaylists.filter { rec ->
                    libraryPlaylists.none { it.first.equals(rec.title, ignoreCase = true) } &&
                        libraryAlbums.none { it.first.equals(rec.title, ignoreCase = true) }
                },
                onAddRecommended = { rec ->
                    if (localOnlyMode) return@ThemedLibraryScreen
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
                    if (localOnlyMode) android.widget.Toast.makeText(context, "Turn off Local Only Mode to import online links", android.widget.Toast.LENGTH_SHORT).show()
                    else handleSmartYtmImport(url, customTitle)
                },
                onProfileClick = { openSettings = true },
                listState = libraryListState
            )
            selectedTab == AppleMusicTab.SEARCH -> com.aman.auramusic.ui.themes.ThemedSearchScreen(
                onAlbumClick = { song ->
                    if (localOnlyMode) {
                        val alb = song.album.ifBlank { "Unknown album" }
                        openPlaylist = alb to "Offline Album"
                    } else {
                        browseStack.add(song.albumPage())
                    }
                },
                albumResults = searchAlbumResults,
                onAlbumCollectionClick = { pl ->
                    if (localOnlyMode) openPlaylist = pl.title to pl.subtitle
                    else browseStack.add(AppleBrowse(pl.title, collection = pl))
                },
                contentPadding = bottomOverlayPadding,
                onCategoryClick = { title, subtitle ->
                    if (localOnlyMode) {
                        openPlaylist = title to "Offline Mood Mix"
                    } else if (activeThemeTokens.preset == ThemePreset.APPLE_MUSIC && subtitle == "Mood & Genre") {
                        val matched = moodCategories.firstOrNull { it.title.equals(title, ignoreCase = true) }
                        if (matched != null) {
                            browseStack.add(
                                AppleBrowse(
                                    title = matched.title,
                                    browseId = matched.browseId,
                                    params = matched.params,
                                    tintColor = Color(matched.colorArgb)
                                )
                            )
                        } else {
                            browseStack.add(AppleBrowse(title))
                        }
                    }
                    else openPlaylist = title to subtitle
                },
                moodCategories = if (localOnlyMode) offlineData.moodMixes.map { it.toMoodCategory() } else moodCategories,
                categoryArtwork = if (localOnlyMode) {
                    offlineData.moodMixes.associate { it.toMoodCategory().cacheKey to it.artworkUrl }
                } else categoryArtwork,
                onLoadCategoryArtwork = { cat -> if (!localOnlyMode) loadCategoryArtwork(cat) },
                onMoodCategoryClick = { cat ->
                    if (localOnlyMode) {
                        openPlaylist = cat.title to "Offline Mood Mix"
                    } else {
                        browseStack.add(
                            AppleBrowse(
                                title = cat.title,
                                browseId = cat.browseId,
                                params = cat.params,
                                tintColor = Color(cat.colorArgb)
                            )
                        )
                    }
                },
                searchQuery = searchQuery,
                onSearchQueryChange = { searchQuery = it },
                searchResults = searchResults,
                searchFilter = searchFilter,
                onSearchFilterChange = { searchFilter = it },
                isSearching = isSearching,
                liveSongs = if (localOnlyMode) offlineTracks else liveTrendingSongs,
                currentTrackId = playbackState.currentSong?.id,
                onOnlineSongClick = { song, queue ->
                    requestPlayback(song, if (options.getBoolean("searchSingle",false)) listOf(song) else queue)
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
            returnToSearch = false
            browseStack.clear()
            val hadSubPage = openPlaylist != null || openArtist != null || openSection != null || openLibraryCategory != null || openSettings || openPartyMode
            openPlaylist = null
            openArtist = null
            openSection = null
            openLibraryCategory = null
            openSettings = false
            openPartyMode = false
            if (themedDock && tab == selectedTab && !hadSubPage) {
                val list = when (tab) {
                    AppleMusicTab.HOME -> homeListState
                    AppleMusicTab.NEW -> newListState
                    AppleMusicTab.LIBRARY -> libraryListState
                    AppleMusicTab.SEARCH -> searchListState
                }
                coroutineScope.launch { list.animateScrollToItem(0) }
            }
            if (tab == AppleMusicTab.HOME) homeResetTrigger++
            if (tab == selectedTab && !hadSubPage && canCollapseDock) {
                dockScrollState.toggle()
            } else {
                selectedTab = tab
                dockScrollState.expand()
            }
        }
        if (spotifyDock && !hideDock) {
            com.aman.auramusic.ui.themes.spotify.SpotifyDock(track, selectedTab,
                open = { playerMode = PlayerSheetMode.PLAYER; isPlayerExpanded = true },
                toggle = handleTogglePlayPause, next = handleNext, previous = handlePrevious,
                select = navSelectHandler, modifier = Modifier.align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                    .fillMaxWidth().onSizeChanged { dockHeight = it.height })
        } else if (appleDock && !hideDock) {
            val dock = Modifier.align(Alignment.BottomCenter)
                .displayCutoutPadding().widthIn(max = if (wideDock) 1100.dp else 670.dp)
                .fillMaxWidth().onSizeChanged { dockHeight = it.height }
            val mini: @Composable () -> Unit = {
                AppleMusicMiniPlayer(track = track, onExpand = {
                    playerMode = PlayerSheetMode.PLAYER
                    isPlayerExpanded = true
                }, onTogglePlayPause = handleTogglePlayPause, onNext = handleNext, onPrevious = handlePrevious)
            }
            val tabs: @Composable () -> Unit = {
                com.aman.auramusic.ui.themes.applemusic.AppleMusicBottomTabs(
                    selectedTab, onSelect = navSelectHandler
                )
            }
            val lyricStrip: @Composable () -> Unit = {
                LiveLyricStrip(
                    lyrics = playbackState.currentLyrics,
                    positionMs = playbackTicks.value.currentPositionMs,
                    onClick = {
                        playerMode = PlayerSheetMode.LYRICS
                        isPlayerExpanded = true
                    }
                )
            }
            if (wideDock) {
                Row(dock.navigationBarsPadding(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(bottom = 6.dp)) {
                        lyricStrip()
                        mini()
                    }
                    Box(Modifier.weight(1.15f)) { tabs() }
                }
            } else {
                Column(dock, horizontalAlignment = Alignment.CenterHorizontally) {
                    lyricStrip()
                    mini()
                    Spacer(Modifier.height(6.dp))
                    tabs()
                }
            }
        } else if (!hideDock && usesFloatingNav) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .widthIn(max = 670.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                LiveLyricStrip(
                    lyrics = playbackState.currentLyrics,
                    positionMs = playbackTicks.value.currentPositionMs,
                    onClick = {
                        playerMode = PlayerSheetMode.LYRICS
                        isPlayerExpanded = true
                    },
                    isDockCollapsed = canCollapseDock && dockCompaction >= 0.6f
                )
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
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else if (!hideDock) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
            ) {
                LiveLyricStrip(
                    lyrics = playbackState.currentLyrics,
                    positionMs = playbackTicks.value.currentPositionMs,
                    onClick = {
                        playerMode = PlayerSheetMode.LYRICS
                        isPlayerExpanded = true
                    }
                )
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
                AuraMusicStyledNavigationBar(
                    settings = navStudioSettings,
                    selectedTab = selectedTab,
                    isMinimized = false,
                    onSelectTab = navSelectHandler,
                    onExpandFromMinimized = { dockScrollState.expand() },
                    isConnectedToMiniPlayer = false
                )
            }
        }

        // Fullscreen Navigation Studio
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
                initialOffsetY = { (it * 0.24f).toInt() },
                animationSpec = tween(320, easing = androidx.compose.animation.core.FastOutSlowInEasing)
            ) + scaleIn(
                initialScale = 0.88f,
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.92f),
                animationSpec = tween(320, easing = androidx.compose.animation.core.FastOutSlowInEasing)
            ) + fadeIn(tween(220)),
            exit = slideOutVertically(
                targetOffsetY = { (it * 0.22f).toInt() },
                animationSpec = tween(250, easing = androidx.compose.animation.core.FastOutLinearInEasing)
            ) + scaleOut(
                targetScale = 0.90f,
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.92f),
                animationSpec = tween(250)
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
                            downloadLiked(active)
                        }
                    }
                },
                isShuffleEnabled = playbackState.isShuffleEnabled,
                isRepeatEnabled = playbackState.isRepeatEnabled,
                isRepeatOne = playbackState.repeatMode.name == "ONE",
                onToggleShuffle = { playbackManager.toggleShuffle() },
                onToggleRepeat = { playbackManager.toggleRepeat() },
                lyricsLines = remember(playbackState.currentLyrics) { playbackState.currentLyrics?.let { lyrics ->
                    if (lyrics.lines.isNotEmpty()) {
                        lyrics.lines.map { it.lineText }
                    } else {
                        lyrics.plainLyrics?.lines()?.filter { it.isNotBlank() }.orEmpty()
                    }
                }.orEmpty() },
                activeLyricsIndex = playbackState.activeLyricsLineIndex,
                lyricTimestampsMs = remember(playbackState.currentLyrics) { playbackState.currentLyrics?.lines?.map { it.startMs }.orEmpty() },
                isLoadingLyrics = playbackState.isLoadingLyrics,
                onSeekToLyricMs = { ms -> playbackManager.seekTo(ms) },
                lyricBlurEnabled = lyricBlurEnabled,
                lyricSize = lyricSize,
                clearQueue = playbackManager::clearQueueExceptCurrent,
                squareArtwork = squareArtwork,
                animatedArt = animatedArtwork && !localOnlyMode,
                currentQueueIndex = remember(playbackState.queue, currentSongId) {
                    playbackState.queue.indexOfFirst { it.id == currentSongId }
                },
                queueSongs = remember(playbackState.queue) { playbackState.queue.map {
                    AppleMusicTrackUi(
                        title = it.title,
                        artist = it.artist,
                        artworkUrl = it.artworkUrl
                    )
                } },
                lyrics = playbackState.currentLyrics,
                positionMs = playbackState.currentPositionMs,
                applePlayhead = playhead,
                durationMs = playbackState.durationMs,
                onMoveQueueItem = playbackManager::moveQueueItem,
                onQueueItemClick = { index ->
                    val target = playbackState.queue.getOrNull(index)
                    if (target != null) {
                        playbackManager.playSong(target)
                    }
                },
                onArtistClick = { artistName ->
                    isPlayerExpanded = false
                    if (localOnlyMode) selectedTab = AppleMusicTab.LIBRARY else navigateToArtist(artistName)
                },
                onMoreClick = {
                    optionsTrack = track.title to track.artist
                },
                dynamicColorsEnabled = dynamicColorsEnabled,
                playerBackdrop = playerBackdropState,
                playerMenuItems = rememberPlayerMorphMenuItems(
                    activeSong = currentSong,
                    isFavorite = isCurrentFavorite,
                    allDownloads = allDownloads,
                    downloadCoordinator = downloadCoordinator,
                    onToggleFavorite = {
                        val active = currentSong
                        if (active != null) {
                            val existingIdx = likedSongs.indexOfFirst { it.id == active.id }
                            if (existingIdx >= 0) likedSongs.removeAt(existingIdx)
                            else { likedSongs.add(0, active); downloadLiked(active) }
                        }
                    },
                    onAddToPlaylist = { song -> playlistPickerSong = song },
                    onOpenSleepTimer = { showSleepTimerMenu = true },
                    onGoToArtist = { artistName ->
                        isPlayerExpanded = false
                        if (localOnlyMode) selectedTab = AppleMusicTab.LIBRARY else navigateToArtist(artistName)
                    }
                ),
                onPopupOpenChange = { playerPopupOpen = it }
            )
        }

        if (!localOnlyMode && importSheetApple != null) {
            SpotifyPlaylistImport(
                defaultApple = importSheetApple!!,
                close = { importSheetApple = null },
                onOpenLink = { url, custom -> handleSmartYtmImport(url, custom) },
                onOpenList = { list, isApple, custom -> startLiveImportList(list, isApple, custom) }
            )
        }

        // Global 3-dot Track Options Sheet (works everywhere in the app)
        optionsTrack?.let { (optTitle, optArtist) ->
            fun matchesOption(song: OnlineSong): Boolean =
                song.title.equals(optTitle, ignoreCase = true) &&
                    song.artist.equals(optArtist, ignoreCase = true)

            val resolvedOnline = currentSong?.takeIf(::matchesOption)
                ?: liveTrendingSongs.firstOrNull(::matchesOption)
                ?: detailSongs.firstOrNull(::matchesOption)
                ?: sectionSongs.firstOrNull(::matchesOption)
                ?: searchResults.firstOrNull(::matchesOption)
                ?: recentlyPlayedSongs.firstOrNull(::matchesOption)
                ?: likedSongs.firstOrNull(::matchesOption)
                ?: librarySongs.firstOrNull(::matchesOption)
                ?: deviceOnlineSongs.firstOrNull(::matchesOption)
                ?: liveTrendingSongs.firstOrNull { it.title.equals(optTitle, ignoreCase = true) }
                ?: detailSongs.firstOrNull { it.title.equals(optTitle, ignoreCase = true) }
                ?: searchResults.firstOrNull { it.title.equals(optTitle, ignoreCase = true) }

            val matchedOnline = resolvedOnline ?: OnlineSong(
                id = "yt_${optTitle}_${optArtist}".hashCode().toString(),
                title = optTitle,
                artist = optArtist,
                artworkUrl = ArtworkSmartCache.get("$optTitle|$optArtist")
                    ?: ArtworkSmartCache.get(optTitle)
                    ?: ""
            )
            val optionSourceDetail = when (matchedOnline.source) {
                AudioSource.LOCAL -> "${matchedOnline.format.ifBlank { "Local" }} • Device Storage"
                AudioSource.JIOSAAVN -> "JioSaavn • ${matchedOnline.bitrate.ifBlank { "320 kbps" }}"
                else -> "YouTube Music • ${matchedOnline.format.ifBlank { "Stream" }}"
            }
            val enqueueTrack: (Boolean) -> Unit = { playNext ->
                fun apply(song: OnlineSong) {
                    val qTrack = com.aman.auramusic.playback.PlaybackQueueCoordinator.createTrack(song)
                    val result = if (playNext) {
                        com.aman.auramusic.playback.PlaybackQueueCoordinator.playNext(qTrack)
                    } else {
                        com.aman.auramusic.playback.PlaybackQueueCoordinator.addToQueue(qTrack)
                    }
                    val message = when (result) {
                        is com.aman.auramusic.playback.QueueActionResult.Added -> result.message
                        is com.aman.auramusic.playback.QueueActionResult.AlreadyQueued -> result.message
                    }
                    android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_SHORT).show()
                }
                if (resolvedOnline != null) {
                    apply(resolvedOnline)
                } else {
                    coroutineScope.launch {
                        val first = runCatching {
                            repository.search("$optTitle $optArtist".trim(), AudioSource.YOUTUBE)
                        }.getOrDefault(emptyList()).firstOrNull()
                        if (first != null) {
                            apply(first)
                        } else {
                            android.widget.Toast.makeText(context, "Could not find track to queue", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
            val isInSongs = librarySongs.any { it.title == optTitle && it.artist == optArtist }
            val isLiked = likedSongs.any { it.title == optTitle && it.artist == optArtist }
            val dlEntity = downloadsBySongId[matchedOnline.id]
            val dlStatus = dlEntity?.statusEnum() ?: com.aman.auramusic.download.DownloadStatus.NONE
            val isDownloaded = dlStatus == com.aman.auramusic.download.DownloadStatus.COMPLETED
            val activeBrowseForMenu = browseStack.lastOrNull()
            val isBrowseCollectionHeader = !isPlayerExpanded &&
                activeBrowseForMenu != null &&
                (activeBrowseForMenu.album != null || activeBrowseForMenu.collection != null) &&
                optTitle.equals(activeBrowseForMenu.title, ignoreCase = true)
            val isOpenPlaylistHeader = !isPlayerExpanded &&
                openPlaylist != null &&
                optTitle.equals(openPlaylist!!.first, ignoreCase = true)
            val isArtistMenu = !isPlayerExpanded &&
                openArtist != null &&
                optTitle.equals(openArtist, ignoreCase = true) &&
                optArtist.equals("Artist", ignoreCase = true)
            val isCollectionMenu = (isOpenPlaylistHeader && detailSongs.isNotEmpty()) ||
                (isBrowseCollectionHeader && optionsCollectionSongs.isNotEmpty())
            val collectionMenuSongs = when {
                isBrowseCollectionHeader -> optionsCollectionSongs
                isOpenPlaylistHeader -> detailSongs
                else -> emptyList()
            }
            val dismissOptions = {
                optionsTrack = null
                optionsCollectionSongs = emptyList()
            }
            val dlLabel = when {
                isCollectionMenu -> "Download All (${collectionMenuSongs.size} tracks)"
                dlStatus == com.aman.auramusic.download.DownloadStatus.NONE -> "Download"
                dlStatus == com.aman.auramusic.download.DownloadStatus.QUEUED -> "Queued • Cancel"
                dlStatus == com.aman.auramusic.download.DownloadStatus.DOWNLOADING -> "Downloading ${dlEntity?.progressPercent ?: 0}% • Cancel"
                dlStatus == com.aman.auramusic.download.DownloadStatus.PAUSED -> "Paused • Resume"
                dlStatus == com.aman.auramusic.download.DownloadStatus.COMPLETED -> "Downloaded • Delete"
                dlStatus == com.aman.auramusic.download.DownloadStatus.FAILED -> "Failed • Retry"
                else -> "File Missing • Retry"
            }
            val toggleDownloadAction: () -> Unit = {
                if (isCollectionMenu) {
                    val batch = collectionMenuSongs.toList()
                    android.widget.Toast.makeText(
                        context,
                        "Queueing ${batch.size} tracks in background…",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                    val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
                    downloadCoordinator.enqueueAll(batch) { queued, skipped ->
                        val msg = buildString {
                            if (queued > 0) append("Queued $queued track${if (queued == 1) "" else "s"}")
                            if (skipped > 0) {
                                if (isNotEmpty()) append(" · ")
                                append("$skipped unavailable")
                            }
                        }.ifBlank { "All tracks already downloaded" }
                        mainHandler.post {
                            android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_LONG).show()
                        }
                    }
                } else when (dlStatus) {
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
            }
            val toggleInSongsAction: () -> Unit = {
                val idx = librarySongs.indexOfFirst { it.title == optTitle && it.artist == optArtist }
                if (idx >= 0) librarySongs.removeAt(idx) else librarySongs.add(0, matchedOnline)
            }
            val toggleLikedAction: () -> Unit = {
                val idx = likedSongs.indexOfFirst { it.title == optTitle && it.artist == optArtist }
                if (idx >= 0) likedSongs.removeAt(idx) else { likedSongs.add(0, matchedOnline); downloadLiked(matchedOnline) }
            }
            val shareText: (String) -> Unit = { shareBody ->
                val send = android.content.Intent(android.content.Intent.ACTION_SEND)
                    .setType("text/plain")
                    .putExtra(android.content.Intent.EXTRA_TEXT, shareBody)
                context.startActivity(android.content.Intent.createChooser(send, "Share $optTitle"))
            }

            val sleepTimerLabel = rememberSleepTimerLabel()

            if (activeThemeTokens.preset == ThemePreset.APPLE_MUSIC) {
                val headerArt = when {
                    isArtistMenu -> artistPortraitUrl ?: ArtworkSmartCache.get("artist:$optTitle")
                    isBrowseCollectionHeader -> activeBrowseForMenu?.collection?.artworkUrl?.ifBlank {
                        activeBrowseForMenu.album?.artworkUrl.orEmpty()
                    } ?: activeBrowseForMenu?.album?.artworkUrl?.ifBlank {
                        collectionMenuSongs.firstOrNull()?.artworkUrl.orEmpty()
                    }
                    isOpenPlaylistHeader -> ArtworkSmartCache.get("playlist:$optTitle")
                        ?: collectionMenuSongs.firstOrNull()?.artworkUrl
                    else -> matchedOnline.artworkUrl.ifBlank {
                        ArtworkSmartCache.get("$optTitle|$optArtist") ?: ArtworkSmartCache.get(optTitle)
                    }
                }
                val isAlbumCollection = (isOpenPlaylistHeader || isBrowseCollectionHeader) && (
                    optArtist.contains("Album", ignoreCase = true) ||
                        optArtist.contains("Single", ignoreCase = true) ||
                        (isBrowseCollectionHeader && activeBrowseForMenu?.album != null)
                    )
                val collectionList = if (isAlbumCollection) libraryAlbums else libraryPlaylists
                val isCollectionSaved = (isOpenPlaylistHeader || isBrowseCollectionHeader) &&
                    collectionList.any { it.first.equals(optTitle, ignoreCase = true) }
                val toggleCollectionSave: () -> Unit = {
                    val idx = collectionList.indexOfFirst { it.first.equals(optTitle, ignoreCase = true) }
                    if (idx >= 0) {
                        collectionList.removeAt(idx)
                    } else {
                        if (!headerArt.isNullOrBlank()) ArtworkSmartCache.put("playlist:$optTitle", headerArt)
                        collectionList.add(0, optTitle to optArtist.ifBlank { if (isAlbumCollection) "Album" else "Playlist" })
                    }
                }
                val isArtistLibSaved = isArtistMenu &&
                    libraryArtists.any { it.first.equals(optTitle, ignoreCase = true) }
                val toggleArtistLibSave: () -> Unit = {
                    val idx = libraryArtists.indexOfFirst { it.first.equals(optTitle, ignoreCase = true) }
                    if (idx >= 0) libraryArtists.removeAt(idx)
                    else libraryArtists.add(0, optTitle to (artistPortraitUrl ?: ""))
                }
                val isLibFolderMenu = isOpenPlaylistHeader &&
                    optTitle in setOf("Liked Songs", "Songs", "Downloaded")

                val menuHeader = AuraMusicGlassMenuHeader(
                    title = optTitle,
                    subtitle = when {
                        isArtistMenu -> artistAudience?.takeIf {
                            it.isNotBlank() &&
                                !it.equals("YouTube Music", true) &&
                                !it.equals("YouTube Music Artist", true)
                        } ?: "Artist"
                        isCollectionMenu -> buildList {
                            if (optArtist.isNotBlank()) add(optArtist)
                            add("${collectionMenuSongs.size} tracks")
                        }.joinToString(" · ")
                        else -> optArtist
                    },
                    artworkUrl = headerArt,
                    infoRows = if (isArtistMenu || isCollectionMenu) {
                        emptyList()
                    } else {
                        buildList {
                            add("Title" to optTitle)
                            add("Artist" to optArtist)
                            if (matchedOnline.album.isNotBlank()) add("Album" to matchedOnline.album)
                            add("Source" to optionSourceDetail)
                        }
                    }
                )

                var expandPlayerFullMenu by remember(optTitle, optArtist, isPlayerExpanded) { mutableStateOf(false) }
                val isCollectionTrackMenu = !isPlayerExpanded &&
                    !isArtistMenu &&
                    !isOpenPlaylistHeader &&
                    !isBrowseCollectionHeader &&
                    (openPlaylist != null || openArtist != null || (activeBrowseForMenu != null && (activeBrowseForMenu.album != null || activeBrowseForMenu.collection != null)))
                val isSongQuickMenu = !isPlayerExpanded &&
                    !isArtistMenu &&
                    !isOpenPlaylistHeader &&
                    !isBrowseCollectionHeader
                val isPlayerQuickMenu = isPlayerExpanded && !expandPlayerFullMenu
                val useAuraMusicQuick = isPlayerQuickMenu || isSongQuickMenu

                val quickActions = when {
                    isArtistMenu || isOpenPlaylistHeader || isBrowseCollectionHeader || useAuraMusicQuick -> emptyList()
                    else -> listOf(
                        AuraMusicGlassMenuItem(
                            label = if (isLiked) "Liked" else "Like",
                            icon = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            selected = isLiked,
                            onClick = toggleLikedAction
                        ),
                        AuraMusicGlassMenuItem(
                            label = if (isInSongs) "In Songs" else "Save",
                            icon = if (isInSongs) Icons.Rounded.LibraryAddCheck else Icons.Rounded.LibraryAdd,
                            selected = isInSongs,
                            onClick = toggleInSongsAction
                        ),
                        AuraMusicGlassMenuItem("Share", Icons.Rounded.Share) {
                            shareText("$optTitle by $optArtist — https://music.youtube.com/search?q=${android.net.Uri.encode("$optTitle $optArtist")}")
                        }
                    )
                }

                val menuItems = when {
                    isArtistMenu -> buildList {
                        if (detailSongs.isNotEmpty()) {
                            add(
                                AuraMusicGlassMenuItem(
                                    label = "Shuffle",
                                    icon = Icons.Rounded.Shuffle,
                                    onClick = {
                                        val shuffled = detailSongs.shuffled()
                                        requestPlayback(shuffled.first(), shuffled)
                                    }
                                )
                            )
                        }
                        add(
                            AuraMusicGlassMenuItem(
                                label = if (isArtistLibSaved) "Remove from Library" else "Add to Library",
                                icon = if (isArtistLibSaved) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                selected = isArtistLibSaved,
                                dividerBefore = detailSongs.isNotEmpty(),
                                onClick = toggleArtistLibSave
                            )
                        )
                        add(
                            AuraMusicGlassMenuItem(
                                label = "Share",
                                icon = Icons.Rounded.Share,
                                dividerBefore = true,
                                onClick = {
                                    shareText("$optTitle on YouTube Music: https://music.youtube.com/search?q=${android.net.Uri.encode(optTitle)}")
                                }
                            )
                        )
                    }
                    isOpenPlaylistHeader || isBrowseCollectionHeader -> buildList {
                        if (collectionMenuSongs.isNotEmpty()) {
                            add(
                                AuraMusicGlassMenuItem(
                                    label = "Shuffle",
                                    icon = Icons.Rounded.Shuffle,
                                    onClick = {
                                        val shuffled = collectionMenuSongs.shuffled()
                                        requestPlayback(shuffled.first(), shuffled)
                                    }
                                )
                            )
                            add(
                                AuraMusicGlassMenuItem(
                                    label = dlLabel,
                                    icon = Icons.Rounded.Download,
                                    dividerBefore = true,
                                    onClick = toggleDownloadAction
                                )
                            )
                            add(
                                AuraMusicGlassMenuItem(
                                    label = "Add All to Queue",
                                    icon = Icons.AutoMirrored.Rounded.QueueMusic,
                                    dividerBefore = true,
                                    onClick = {
                                        var added = 0
                                        collectionMenuSongs.forEach { s ->
                                            val r = com.aman.auramusic.playback.PlaybackQueueCoordinator.addToQueue(
                                                com.aman.auramusic.playback.PlaybackQueueCoordinator.createTrack(s)
                                            )
                                            if (r is com.aman.auramusic.playback.QueueActionResult.Added) added++
                                        }
                                        android.widget.Toast.makeText(
                                            context,
                                            if (added > 0) "Added $added tracks to queue" else "Already in queue",
                                            android.widget.Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                )
                            )
                        }
                        if (!isLibFolderMenu) {
                            add(
                                AuraMusicGlassMenuItem(
                                    label = if (isCollectionSaved) "Remove from Library" else "Add to Library",
                                    icon = if (isCollectionSaved) Icons.Rounded.Check else Icons.Rounded.Add,
                                    selected = isCollectionSaved,
                                    dividerBefore = collectionMenuSongs.isNotEmpty(),
                                    onClick = toggleCollectionSave
                                )
                            )
                        }
                        val artistTarget = if (isBrowseCollectionHeader) activeBrowseForMenu?.album?.artist.orEmpty() else ""
                        if (artistTarget.isNotBlank()) {
                            add(
                                AuraMusicGlassMenuItem(
                                    label = "Go to Artist",
                                    icon = Icons.Rounded.Person,
                                    dividerBefore = true,
                                    onClick = { navigateToArtist(artistTarget) }
                                )
                            )
                        }
                        add(
                            AuraMusicGlassMenuItem(
                                label = "Share",
                                icon = Icons.Rounded.Share,
                                dividerBefore = true,
                                onClick = {
                                    shareText("$optTitle${if (optArtist.isNotBlank()) " • $optArtist" else ""} — https://music.youtube.com/search?q=${android.net.Uri.encode("$optTitle $optArtist".trim())}")
                                }
                            )
                        )
                    }
                    isPlayerQuickMenu -> buildList {
                        add(
                            AuraMusicGlassMenuItem(
                                label = "Add to Playlist",
                                icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                                onClick = { playlistPickerSong = matchedOnline }
                            )
                        )
                        add(
                            AuraMusicGlassMenuItem(
                                label = if (sleepTimerLabel != null) "Sleep Timer · $sleepTimerLabel" else "Sleep Timer",
                                icon = Icons.Rounded.Timer,
                                selected = sleepTimerLabel != null,
                                onClick = { showSleepTimerMenu = true }
                            )
                        )
                        if (optArtist.isNotBlank()) {
                            add(
                                AuraMusicGlassMenuItem(
                                    label = "Go to Artist",
                                    icon = Icons.Rounded.Person,
                                    onClick = {
                                        isPlayerExpanded = false
                                        navigateToArtist(optArtist)
                                    }
                                )
                            )
                        }
                        add(
                            AuraMusicGlassMenuItem(
                                label = "More options",
                                icon = Icons.Rounded.MoreHoriz,
                                dismissOnClick = false,
                                onClick = { expandPlayerFullMenu = true }
                            )
                        )
                    }
                    isSongQuickMenu -> buildList {
                        add(
                            AuraMusicGlassMenuItem(
                                label = if (isLiked) "Remove from Favorites" else "Add to Favorites",
                                icon = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                selected = isLiked,
                                onClick = toggleLikedAction
                            )
                        )
                        if (!isCollectionTrackMenu) {
                            add(
                                AuraMusicGlassMenuItem(
                                    label = if (isInSongs) "Remove from Songs" else "Add to Songs",
                                    icon = if (isInSongs) Icons.Rounded.LibraryAddCheck else Icons.Rounded.LibraryAdd,
                                    selected = isInSongs,
                                    onClick = toggleInSongsAction
                                )
                            )
                        }
                        add(
                            AuraMusicGlassMenuItem(
                                label = "Play Next",
                                icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                                onClick = { enqueueTrack(true) }
                            )
                        )
                        add(
                            AuraMusicGlassMenuItem(
                                label = "Add to Queue",
                                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                                onClick = { enqueueTrack(false) }
                            )
                        )
                        add(
                            AuraMusicGlassMenuItem(
                                label = "Add to Playlist",
                                icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                                onClick = { playlistPickerSong = matchedOnline }
                            )
                        )
                        add(
                            AuraMusicGlassMenuItem(
                                label = dlLabel,
                                icon = when (dlStatus) {
                                    com.aman.auramusic.download.DownloadStatus.COMPLETED -> Icons.Rounded.DeleteOutline
                                    com.aman.auramusic.download.DownloadStatus.FAILED,
                                    com.aman.auramusic.download.DownloadStatus.FILE_MISSING -> Icons.Rounded.Refresh
                                    else -> Icons.Rounded.Download
                                },
                                destructive = dlStatus == com.aman.auramusic.download.DownloadStatus.COMPLETED,
                                onClick = toggleDownloadAction
                            )
                        )
                        if (openArtist == null && optArtist.isNotBlank()) {
                            add(
                                AuraMusicGlassMenuItem(
                                    label = "Go to Artist",
                                    icon = Icons.Rounded.Person,
                                    onClick = { navigateToArtist(optArtist) }
                                )
                            )
                        }
                        add(
                            AuraMusicGlassMenuItem(
                                label = "Share",
                                icon = Icons.Rounded.Share,
                                onClick = {
                                    shareText("$optTitle by $optArtist — https://music.youtube.com/search?q=${android.net.Uri.encode("$optTitle $optArtist")}")
                                }
                            )
                        )
                    }
                    else -> buildList {
                        if (!isPlayerExpanded) {
                            add(AuraMusicGlassMenuItem("Play Next", Icons.AutoMirrored.Rounded.PlaylistPlay) { enqueueTrack(true) })
                            add(AuraMusicGlassMenuItem("Add to Queue", Icons.AutoMirrored.Rounded.QueueMusic) { enqueueTrack(false) })
                        }
                        add(
                            AuraMusicGlassMenuItem(
                                label = dlLabel,
                                icon = when (dlStatus) {
                                    com.aman.auramusic.download.DownloadStatus.COMPLETED -> Icons.Rounded.DeleteOutline
                                    com.aman.auramusic.download.DownloadStatus.FAILED,
                                    com.aman.auramusic.download.DownloadStatus.FILE_MISSING -> Icons.Rounded.Refresh
                                    else -> Icons.Rounded.Download
                                },
                                destructive = dlStatus == com.aman.auramusic.download.DownloadStatus.COMPLETED,
                                dividerBefore = !isPlayerExpanded,
                                onClick = toggleDownloadAction
                            )
                        )
                        if (openArtist == null) {
                            add(
                                AuraMusicGlassMenuItem(
                                    label = "Go to Artist",
                                    icon = Icons.Rounded.Person,
                                    dividerBefore = true,
                                    onClick = {
                                        isPlayerExpanded = false
                                        navigateToArtist(optArtist)
                                    }
                                )
                            )
                        }
                        if (isPlayerExpanded) {
                            add(
                                AuraMusicGlassMenuItem(
                                    label = if (sleepTimerLabel != null) "Sleep Timer · $sleepTimerLabel" else "Sleep Timer",
                                    icon = Icons.Rounded.Bedtime,
                                    selected = sleepTimerLabel != null,
                                    dividerBefore = true,
                                    onClick = { showSleepTimerMenu = true }
                                )
                            )
                        }
                    }
                }

                AuraMusicGlassContextMenu(
                    title = null,
                    header = if (useAuraMusicQuick) null else menuHeader,
                    quickActions = quickActions,
                    items = menuItems,
                    customContent = if (isPlayerExpanded && expandPlayerFullMenu) {
                        { ArtworkSelector(squareArtwork, { setSquareArtwork(it); dismissOptions() }, forceDark = true) }
                    } else null,
                    forceDark = isPlayerExpanded,
                    backdrop = if (isPlayerExpanded) playerBackdropState else glassBackdropState,
                    rightAlignedIcons = false,
                    showCloseButton = false,
                    auraMusicQuickStyle = useAuraMusicQuick,
                    onDismiss = dismissOptions
                )
            } else {
                AppleMusicTrackOptionsSheet(
                    menuBackdrop = if (isPlayerExpanded) playerBackdropState else glassBackdropState,
                    title = optTitle,
                    artist = optArtist,
                    isInSongs = isInSongs,
                    isLiked = isLiked,
                    isDownloaded = isDownloaded,
                    downloadLabel = dlLabel,
                    showQueueActions = !isPlayerExpanded,
                    artworkSelector = null,
                    showAddToSongs = !(openArtist != null && optArtist == "Artist") && openPlaylist == null,
                    showGoToArtist = (openArtist == null),
                    sourceDetail = optionSourceDetail,
                    sleepTimerLabel = if (isPlayerExpanded) sleepTimerLabel else null,
                    onSleepTimerClick = if (isPlayerExpanded) ({ showSleepTimerMenu = true }) else null,
                    onDismiss = dismissOptions,
                    onPlayNext = { enqueueTrack(true) },
                    onAddToQueue = { enqueueTrack(false) },
                    onToggleInSongs = toggleInSongsAction,
                    onToggleLiked = toggleLikedAction,
                    onToggleDownload = toggleDownloadAction,
                    onGoToArtist = {
                        isPlayerExpanded = false
                        navigateToArtist(optArtist)
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        if (showSleepTimerMenu) {
            SleepTimerOverlay(
                useGlassMenu = activeThemeTokens.preset == ThemePreset.APPLE_MUSIC,
                forceDark = isPlayerExpanded,
                backdrop = if (isPlayerExpanded) playerBackdropState else glassBackdropState,
                selectedPreset = selectedSleepPreset,
                onSelectPreset = { selectedSleepPreset = it },
                onDismiss = { showSleepTimerMenu = false }
            )
        }

        playlistPickerSong?.let { targetSong ->
            PlaylistPickerOverlay(
                targetSong = targetSong,
                libraryPlaylists = libraryPlaylists,
                backdrop = glassBackdropState,
                onNewPlaylist = { newPlaylistPromptSong = targetSong },
                onDismiss = { playlistPickerSong = null }
            )
        }

        newPlaylistPromptSong?.let { targetSong ->
            NewPlaylistPromptDialog(
                targetSong = targetSong,
                libraryPlaylists = libraryPlaylists,
                onDismiss = { newPlaylistPromptSong = null }
            )
        }

        artistPickerChoices?.let { choices ->
            ArtistPickerOverlay(
                choices = choices,
                useGlassMenu = activeThemeTokens.preset == ThemePreset.APPLE_MUSIC,
                backdrop = if (isPlayerExpanded) playerBackdropState else glassBackdropState,
                onSelectArtist = { singleArtist -> openArtist = singleArtist },
                onDismiss = { artistPickerChoices = null }
            )
        }
    }
    }
    }
    }
}

@Composable
private fun PlaylistPickerOverlay(
    targetSong: OnlineSong,
    libraryPlaylists: androidx.compose.runtime.snapshots.SnapshotStateList<Pair<String, String>>,
    backdrop: com.aman.auramusic.ui.theme.engine.GlassBackdropState,
    onNewPlaylist: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val addToPlaylistItems = buildList {
        add(
            AuraMusicGlassMenuItem(
                label = "New Playlist",
                icon = Icons.Rounded.Add,
                onClick = onNewPlaylist
            )
        )
        libraryPlaylists.forEachIndexed { idx, (plName, _) ->
            add(
                AuraMusicGlassMenuItem(
                    label = plName,
                    icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                    dividerBefore = idx == 0,
                    onClick = {
                        val existing = AppleMusicLibraryStore.loadSongs(context, "custom_playlist_$plName")
                        if (existing.any { it.id == targetSong.id || (it.title.equals(targetSong.title, true) && it.artist.equals(targetSong.artist, true)) }) {
                            android.widget.Toast.makeText(context, "Already in $plName", android.widget.Toast.LENGTH_SHORT).show()
                        } else {
                            val updated = listOf(targetSong) + existing
                            AppleMusicLibraryStore.saveSongs(context, "custom_playlist_$plName", updated)
                            val plIdx = libraryPlaylists.indexOfFirst { it.first.equals(plName, ignoreCase = true) }
                            if (plIdx >= 0) {
                                libraryPlaylists[plIdx] = plName to "Playlist · ${updated.size} tracks"
                            }
                            android.widget.Toast.makeText(context, "Added to $plName", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            )
        }
    }
    AuraMusicGlassContextMenu(
        title = "ADD TO PLAYLIST",
        items = addToPlaylistItems,
        rightAlignedIcons = true,
        showCloseButton = true,
        backdrop = backdrop,
        onDismiss = onDismiss
    )
}

@Composable
private fun NewPlaylistPromptDialog(
    targetSong: OnlineSong,
    libraryPlaylists: androidx.compose.runtime.snapshots.SnapshotStateList<Pair<String, String>>,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var name by remember(targetSong) { mutableStateOf("") }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Playlist") },
        text = {
            androidx.compose.material3.OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                placeholder = { Text("Playlist name") }
            )
        },
        confirmButton = {
            androidx.compose.material3.TextButton(
                enabled = name.trim().isNotEmpty(),
                onClick = {
                    val finalName = name.trim()
                    val existing = AppleMusicLibraryStore.loadSongs(context, "custom_playlist_$finalName")
                    val updated = listOf(targetSong) + existing.filterNot { it.id == targetSong.id }
                    AppleMusicLibraryStore.saveSongs(context, "custom_playlist_$finalName", updated)
                    if (targetSong.artworkUrl.isNotBlank()) {
                        ArtworkSmartCache.put("playlist:$finalName", targetSong.artworkUrl)
                        AppleMusicLibraryStore.saveArtworkCache(context, ArtworkSmartCache.snapshot())
                    }
                    val plIdx = libraryPlaylists.indexOfFirst { it.first.equals(finalName, ignoreCase = true) }
                    val entry = finalName to "Playlist · ${updated.size} tracks"
                    if (plIdx >= 0) libraryPlaylists[plIdx] = entry else libraryPlaylists.add(0, entry)
                    android.widget.Toast.makeText(context, "Added to $finalName", android.widget.Toast.LENGTH_SHORT).show()
                    onDismiss()
                }
            ) { Text("Create & Add") }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun ArtistPickerOverlay(
    choices: List<String>,
    useGlassMenu: Boolean,
    backdrop: com.aman.auramusic.ui.theme.engine.GlassBackdropState,
    onSelectArtist: (String) -> Unit,
    onDismiss: () -> Unit
) {
    if (useGlassMenu) {
        AuraMusicGlassContextMenu(
            title = "Select Artist",
            items = choices.map { singleArtist ->
                AuraMusicGlassMenuItem(
                    label = singleArtist,
                    icon = Icons.Rounded.Person,
                    onClick = { onSelectArtist(singleArtist) }
                )
            },
            backdrop = backdrop,
            onDismiss = onDismiss
        )
    } else {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.6f))
                .clickable(onClick = onDismiss),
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
                                    onDismiss()
                                    onSelectArtist(singleArtist)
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

@Composable
private fun LibraryCategoryContent(
    category: String,
    localOnlyMode: Boolean,
    offlineData: OfflineLibraryData,
    libraryAlbums: androidx.compose.runtime.snapshots.SnapshotStateList<Pair<String, String>>,
    libraryPlaylists: androidx.compose.runtime.snapshots.SnapshotStateList<Pair<String, String>>,
    libraryArtists: androidx.compose.runtime.snapshots.SnapshotStateList<Pair<String, String>>,
    deviceOnlineSongs: List<OnlineSong>,
    librarySongs: List<OnlineSong>,
    likedSongs: List<OnlineSong>,
    allDownloads: List<com.aman.auramusic.download.data.DownloadEntity>,
    safDownloadUri: android.net.Uri?,
    downloadCoordinator: com.aman.auramusic.download.DownloadCoordinator,
    artistsListState: androidx.compose.foundation.lazy.LazyListState,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onOpenPlaylist: (String, String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onImportLink: (String, String) -> Unit,
    onPlayDownloaded: (OnlineSong, List<OnlineSong>) -> Unit,
    onSafUriChanged: (android.net.Uri?) -> Unit,
    onSongClick: (String, String) -> Unit,
    onOnlineSongClick: (OnlineSong, List<OnlineSong>) -> Unit,
    onMoreClick: (String, String) -> Unit
) {
    when (category) {
        "Albums" -> LibraryCollectionPage(
            title = "Albums",
            itemsList = if (localOnlyMode) {
                offlineData.albums.map { alb ->
                    alb.title to listOfNotNull(alb.artist.takeIf { it.isNotBlank() }, "${alb.songs.size} songs").joinToString(" · ")
                }
            } else libraryAlbums.toList(),
            contentPadding = contentPadding,
            onBack = onBack,
            onItemClick = onOpenPlaylist,
            onRemoveItem = { if (!localOnlyMode) libraryAlbums.remove(it) },
            onImportLink = onImportLink
        )
        "Playlists" -> LibraryCollectionPage(
            title = "Playlists",
            itemsList = if (localOnlyMode) {
                (offlineData.moodMixes.map { it.title to it.subtitle } +
                    libraryPlaylists.filter { p -> offlineData.moodForTitle(p.first) == null })
            } else libraryPlaylists.toList(),
            contentPadding = contentPadding,
            onBack = onBack,
            onItemClick = onOpenPlaylist,
            onRemoveItem = { if (!localOnlyMode) libraryPlaylists.remove(it) },
            onImportLink = onImportLink
        )
        "Artists" -> {
            val allArtists = if (localOnlyMode) {
                offlineData.artists.map { it.name to "${it.songs.size} songs" }
            } else {
                val extractedArtists = (deviceOnlineSongs + librarySongs + likedSongs)
                    .flatMap { s ->
                        s.artist.split(",", "&", "feat.", "Feat.", "ft.", "Ft.")
                            .map { it.trim() }
                    }
                    .filter { it.isNotBlank() && !it.equals("Unknown Artist", ignoreCase = true) && !it.equals("Artist", ignoreCase = true) }
                    .map { it to "Library Artist" }
                (libraryArtists + extractedArtists)
                    .distinctBy { it.first.lowercase() }
            }
            LibraryCollectionPage(
                title = "Artists",
                itemsList = allArtists,
                contentPadding = contentPadding,
                onBack = onBack,
                onItemClick = { artistName, _ -> onOpenArtist(artistName) },
                onRemoveItem = { if (!localOnlyMode) libraryArtists.remove(it) },
                isArtistCollection = true,
                listState = artistsListState
            )
        }
        "Downloaded" -> {
            AuraDownloadsPage(
                downloads = allDownloads,
                safDirectoryUri = safDownloadUri,
                contentPadding = contentPadding,
                onBack = onBack,
                onPlayDownloaded = { entity, completedList ->
                    val toSong: (com.aman.auramusic.download.data.DownloadEntity) -> OnlineSong = { d ->
                        OnlineSong(
                            id = d.songId,
                            title = d.title,
                            artist = d.artist,
                            album = d.album,
                            artworkUrl = d.artworkUrl,
                            durationSeconds = d.durationMs / 1000L,
                            source = if (localOnlyMode) AudioSource.LOCAL else runCatching { AudioSource.valueOf(d.sourceName) }.getOrDefault(AudioSource.JIOSAAVN),
                            streamUrl = d.localPathOrUri,
                            format = d.fileExtension.uppercase(),
                            extractorTier = "Offline Download"
                        )
                    }
                    onPlayDownloaded(toSong(entity), completedList.map(toSong))
                },
                onPause = { downloadCoordinator.pauseDownload(it) },
                onResume = { downloadCoordinator.resumeDownload(it) },
                onRetry = { downloadCoordinator.retryDownload(it) },
                onDelete = { downloadCoordinator.cancelAndDelete(it) },
                onClearAll = { downloadCoordinator.clearAllDownloads() },
                onPauseAll = { downloadCoordinator.pauseAll() },
                onResumeAll = { downloadCoordinator.resumeAll() },
                onRetryAllFailed = { downloadCoordinator.retryAllFailed() },
                onPickSafDirectory = { uri ->
                    downloadCoordinator.setSafDownloadDirectory(uri)
                    onSafUriChanged(downloadCoordinator.getSafDownloadDirectory())
                }
            )
        }
        else -> {
            val catSongs = when (category) {
                "Songs" -> if (localOnlyMode) offlineData.allTracks else librarySongs.toList()
                else -> emptyList()
            }
            PlaylistDetailPage(
                title = category,
                subtitle = "${catSongs.size} Songs",
                contentPadding = contentPadding,
                onBack = onBack,
                onSongClick = onSongClick,
                liveSongs = catSongs,
                isLibraryFolder = true,
                onOnlineSongClick = onOnlineSongClick,
                onMoreClick = onMoreClick
            )
        }
    }
}

@Composable
private fun rememberPlayerMorphMenuItems(
    activeSong: OnlineSong?,
    isFavorite: Boolean,
    allDownloads: List<com.aman.auramusic.download.data.DownloadEntity>,
    downloadCoordinator: com.aman.auramusic.download.DownloadCoordinator,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: (OnlineSong) -> Unit,
    onOpenSleepTimer: () -> Unit,
    onGoToArtist: (String) -> Unit
): List<MorphingGlassMenuItem> {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val sleepTimerLabel = rememberSleepTimerLabel()
    val dlEntity = activeSong?.let { song -> allDownloads.firstOrNull { it.songId == song.id } }
    val dlStatus = dlEntity?.statusEnum() ?: com.aman.auramusic.download.DownloadStatus.NONE
    val dlLabel = when (dlStatus) {
        com.aman.auramusic.download.DownloadStatus.NONE -> "Download"
        com.aman.auramusic.download.DownloadStatus.QUEUED -> "Queued • Cancel"
        com.aman.auramusic.download.DownloadStatus.DOWNLOADING -> "Downloading ${dlEntity?.progressPercent ?: 0}% • Cancel"
        com.aman.auramusic.download.DownloadStatus.PAUSED -> "Paused • Resume"
        com.aman.auramusic.download.DownloadStatus.COMPLETED -> "Downloaded • Delete"
        com.aman.auramusic.download.DownloadStatus.FAILED -> "Failed • Retry"
        else -> "File Missing • Retry"
    }
    val dlIcon = when (dlStatus) {
        com.aman.auramusic.download.DownloadStatus.COMPLETED -> Icons.Rounded.DeleteOutline
        com.aman.auramusic.download.DownloadStatus.FAILED,
        com.aman.auramusic.download.DownloadStatus.FILE_MISSING -> Icons.Rounded.Refresh
        else -> Icons.Rounded.Download
    }
    val favTint = if (isFavorite) Color(0xFFFF375F) else null
    val timerTint = if (sleepTimerLabel != null) Color(0xFFFF375F) else null
    return buildList {
        add(
            MorphingGlassMenuItem(
                label = if (isFavorite) "Remove from Favorites" else "Add to Favorites",
                icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                tint = favTint,
                onClick = onToggleFavorite
            )
        )
        if (activeSong != null) {
            add(
                MorphingGlassMenuItem(
                    label = "Add to Playlist",
                    icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                    onClick = { onAddToPlaylist(activeSong) }
                )
            )
        }
        add(
            MorphingGlassMenuItem(
                label = if (sleepTimerLabel != null) "Sleep Timer · $sleepTimerLabel" else "Sleep Timer",
                icon = Icons.Rounded.Timer,
                tint = timerTint,
                onClick = onOpenSleepTimer
            )
        )
        if (activeSong != null && activeSong.artist.isNotBlank()) {
            add(
                MorphingGlassMenuItem(
                    label = "Go to Artist",
                    icon = Icons.Rounded.Person,
                    onClick = { onGoToArtist(activeSong.artist) }
                )
            )
        }
        if (activeSong != null) {
            add(
                MorphingGlassMenuItem(
                    label = dlLabel,
                    icon = dlIcon,
                    destructive = dlStatus == com.aman.auramusic.download.DownloadStatus.COMPLETED,
                    onClick = {
                        when (dlStatus) {
                            com.aman.auramusic.download.DownloadStatus.COMPLETED,
                            com.aman.auramusic.download.DownloadStatus.QUEUED,
                            com.aman.auramusic.download.DownloadStatus.DOWNLOADING -> {
                                downloadCoordinator.cancelAndDelete(activeSong.id)
                                android.widget.Toast.makeText(context, "Removed download", android.widget.Toast.LENGTH_SHORT).show()
                            }
                            com.aman.auramusic.download.DownloadStatus.PAUSED -> downloadCoordinator.resumeDownload(activeSong.id)
                            com.aman.auramusic.download.DownloadStatus.FAILED,
                            com.aman.auramusic.download.DownloadStatus.FILE_MISSING -> downloadCoordinator.retryDownload(activeSong.id)
                            com.aman.auramusic.download.DownloadStatus.NONE -> coroutineScope.launch {
                                val res = downloadCoordinator.requestDownload(activeSong)
                                val msg = res.getOrElse { it.localizedMessage ?: "Download unavailable" }
                                android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                )
            )
        }
    }
}
