package com.aman.auramusic.ui.applemusic

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.border
import androidx.compose.ui.draw.blur
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material3.IconButton
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import com.aman.auramusic.R
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.AccountCircle
import com.aman.auramusic.online.player.playbackOptions
import com.aman.auramusic.online.player.OnlinePlaybackManagerHolder
import com.aman.auramusic.online.player.DeviceEqState
import com.aman.auramusic.online.player.autoEq
import com.aman.auramusic.online.player.ReplayMode
import com.aman.auramusic.online.player.REPLAY_MODE
import com.aman.auramusic.online.player.REPLAY_TRIM
import com.aman.auramusic.online.player.REPLAY_PROTECT
import com.aman.auramusic.online.player.replayMode
import coil.imageLoader
import com.aman.auramusic.online.player.CacheManager
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aman.auramusic.auth.AuraAuthState
import com.aman.auramusic.data.model.ThemeMode
import com.aman.auramusic.online.model.OnlineSong
import com.aman.auramusic.ui.theme.engine.AuraGlassLook
import com.aman.auramusic.ui.theme.engine.AuraNavStyle
import com.aman.auramusic.ui.theme.engine.CustomColorBuilder
import com.aman.auramusic.ui.theme.engine.NavBarStyle
import com.aman.auramusic.ui.theme.engine.NavigationStudioSettings
import com.aman.auramusic.ui.theme.engine.ThemePreset
import com.aman.auramusic.ui.theme.engine.ThemeProvider
import com.aman.auramusic.ui.theme.engine.ThemeTokens

internal fun usesSettingsSidebar(width: Int, height: Int) =
    width >= 840 || (width > height && width >= 600)

internal enum class AuraMusicSettingsRoute(val title: String) {
    ROOT("Settings"),
    PLAYER("Player & Lyrics"),
    PROFILE("Account"),
    DESIGN("Player design"),
    COLLECTION_DESIGN("Playlist & Album"),
    GLASS("Glass effects"),
    FOLDERS("Audio folders"),
    LOCAL("Local Only Mode"),
    PARTY("Listen Together"),
    SPOTIFY("Spotify"),
    PLAYER_LYRICS("Playback & Audio"),
    EQUALIZER("Equalizer"),
    AUDIO_QUALITY("Quality & Sound"),
    AUDIO_TRANSITIONS("Song Transitions"),
    AUDIO_QUEUE("Queue & Autoplay"),
    AUDIO_BEHAVIOUR("Playback & Output"),
    APPEARANCE("Theme"),
    NAV_BAR("Navigation Bar"),
    MINI_PLAYER("Media player bar"),
    LIBRARY_CONTENT("Library & Content"),
    BACKUP("Backup & Restore"),
    LYRICS("Lyrics"),
    HISTORY("History"),
    STATS("Stats"),
    ABOUT("About")
}

@Composable
fun AuraMusicSettingsScreen(
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    handleSettingsBack: Boolean = true,
    startInFolders: Boolean = false,
    audioFolders: Map<String, Int>,
    scanAudio: () -> Unit,
    previewArtwork: String,
    // Local Only Mode
    localOnlyMode: Boolean,
    onLocalOnlyModeChange: (Boolean) -> Unit,

    // Player & Lyrics
    audioQualityBitrate: String,
    onAudioQualityBitrateChange: (String) -> Unit,
    crossfadeEnabled: Boolean,
    onCrossfadeChange: (Boolean) -> Unit,
    gaplessEnabled: Boolean,
    onGaplessChange: (Boolean) -> Unit,
    skipSilenceEnabled: Boolean,
    onSkipSilenceChange: (Boolean) -> Unit,
    lyricBlurEnabled: Boolean,
    onLyricBlurChange: (Boolean) -> Unit,
    lyricSize: String,
    onLyricSizeChange: (String) -> Unit,
    animatedArt: Boolean,
    onAnimatedArtChange: (Boolean) -> Unit,
    squareArtwork: Boolean,
    onSquareArtworkChange: (Boolean) -> Unit,
    // Appearance
    dynamicColorsEnabled: Boolean,
    onDynamicColorsChange: (Boolean) -> Unit,
    appSkin: AuraAppSkin,
    onAppSkinChange: (AuraAppSkin) -> Unit,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    navBarStyle: NavBarStyle,
    onNavBarStyleChange: (NavBarStyle) -> Unit,
    navStudioSettings: NavigationStudioSettings,
    onSelectAuraNavStyle: (AuraNavStyle) -> Unit,
    onOpenNavigationStudio: () -> Unit,
    glassLookLevel: Int = AuraGlassLook.DEFAULT,
    onGlassLookLevelChange: (Int) -> Unit,
    glassRefractionEnabled: Boolean = true,
    onGlassRefractionChange: (Boolean) -> Unit,
    glassConfig: com.aman.auramusic.ui.theme.AuraGlassConfig = com.aman.auramusic.ui.theme.LocalAuraGlassConfig.current,
    onGlassConfigChange: (com.aman.auramusic.ui.theme.AuraGlassConfig) -> Unit = {},
    // Connections and party mode
    authState: AuraAuthState,
    onContinueWithGoogle: () -> Unit,
    onSwitchAccount: () -> Unit,
    onSignOut: () -> Unit,
    onConnectYouTube: () -> Unit,
    onDisconnectYouTube: () -> Unit,

    onDownloadFolder: () -> Unit,
    onClearAllDownloads: () -> Unit = {},
    localSongs: List<com.aman.auramusic.data.model.Song> = emptyList(),
    onBackupRestored: (Set<com.aman.auramusic.backup.BackupSection>) -> Unit = {},
    onAppleImport: () -> Unit,
    onSpotifyImport: () -> Unit,
    onImportSpotifyPlaylist: (com.aman.auramusic.spotify.SpotifyPlaylist) -> Unit = {},
    onOpenPartyMode: () -> Unit,
    partyState: com.aman.auramusic.party.PartyUiState = com.aman.auramusic.party.PartyUiState(),
    // History & Stats
    recentlyPlayedSongs: List<OnlineSong>,
    likedCount: Int,
    libraryCount: Int,
    downloadedCount: Int,
    downloadedBytes: Long = 0L,
    onPlaySong: (OnlineSong, List<OnlineSong>) -> Unit,
    onRemoveHistoryItem: (OnlineSong) -> Unit = {},
    onClearHistory: () -> Unit = {},
    historyTimestamps: Map<String, Long> = emptyMap(),
    listenDetails: Map<String, ListenDetail> = emptyMap(),
    currentTrackId: String? = null,
    modifier: Modifier = Modifier
) {
    val tokens = ThemeProvider.tokens
    var routeName by rememberSaveable { mutableStateOf(if (startInFolders) AuraMusicSettingsRoute.FOLDERS.name else AuraMusicSettingsRoute.ROOT.name) }
    val route = remember(routeName) {
        runCatching { AuraMusicSettingsRoute.valueOf(routeName) }.getOrDefault(AuraMusicSettingsRoute.ROOT)
    }


    var query by rememberSaveable { mutableStateOf("") }
    var parent by rememberSaveable { mutableStateOf(AuraMusicSettingsRoute.ROOT.name) }
    var anchor by rememberSaveable { mutableStateOf(0) }
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val spotifyReturned by com.aman.auramusic.spotify.SpotifyAccount.returned.collectAsState()
    LaunchedEffect(spotifyReturned) {
        if (spotifyReturned) {
            if (!localOnlyMode) { parent = AuraMusicSettingsRoute.PROFILE.name; routeName = AuraMusicSettingsRoute.SPOTIFY.name }
            com.aman.auramusic.spotify.SpotifyAccount.consumeReturn()
        }
    }
    val rootState = rememberLazyListState()
    val searchState = rememberLazyListState()
    LaunchedEffect(query) { if (query.isNotBlank()) searchState.scrollToItem(0) }

    BoxWithConstraints(modifier.fillMaxSize().background(tokens.background).statusBarsPadding()
        .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))) {
        val split = usesSettingsSidebar(maxWidth.value.toInt(), maxHeight.value.toInt())
        val sidebarWidth = (maxWidth * .36f).coerceIn(300.dp, 400.dp)
        val root = AuraMusicSettingsRoute.ROOT
        val selected = if (split && route == root) AuraMusicSettingsRoute.PLAYER_LYRICS else route
        fun dismissInput() {
            focus.clearFocus()
            keyboard?.hide()
        }
        fun navigate(target: AuraMusicSettingsRoute, index: Int = 0, from: AuraMusicSettingsRoute = root) {
            dismissInput()
            if (target == AuraMusicSettingsRoute.PARTY) {
                onOpenPartyMode()
                return
            }
            if (target == AuraMusicSettingsRoute.NAV_BAR) {
                onOpenNavigationStudio()
                return
            }
            parent = from.name
            anchor = index
            routeName = target.name
        }
        fun back() {
            dismissInput()
            when {
                split && query.isNotEmpty() -> query = ""
                route != root && (!split || parent != root.name) -> navigate(AuraMusicSettingsRoute.valueOf(parent))
                query.isNotEmpty() -> query = ""
                else -> onBack()
            }
        }
        androidx.activity.compose.BackHandler(enabled = handleSettingsBack) { back() }

        @Composable
        fun header(title: String, showBack: Boolean) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = if (split) 6.dp else 10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                if (showBack) {
                    GlassIconButton(icon = Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back",
                        onClick = { back() }, size = 38.dp, iconSize = 20.dp)
                    Spacer(Modifier.width(12.dp))
                }
                Text(title, color = tokens.primaryText, fontWeight = FontWeight.Bold,
                    fontSize = if (split) 22.sp else 27.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        @Composable
        fun directory() {
            val links = remember(localOnlyMode) { settingsLinks(localOnlyMode) }
            val searching = query.isNotBlank()
            val groups = remember(links, query) { settingsGroups(links, query) }
            val bottom = contentPadding.calculateBottomPadding()
            Column(Modifier.fillMaxSize().imePadding()) {
                header("Settings", true)
                LazyColumn(Modifier.weight(1f).fillMaxWidth(),
                    state = if (searching) searchState else rootState,
                    verticalArrangement = Arrangement.spacedBy(if (split) 14.dp else 20.dp),
                    contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, if (split) bottom + 16.dp else 12.dp)) {
                    if (!searching) item("profile") {
                        AuraMusicSettingsCard(tokens) {
                            Row(Modifier.fillMaxWidth().clickable { navigate(AuraMusicSettingsRoute.PROFILE) }
                                .padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                                val avatar = Modifier.size(if (split) 46.dp else 60.dp).clip(CircleShape)
                                if (authState.photoUrl.isNotBlank()) {
                                    coil.compose.AsyncImage(authState.photoUrl, null, avatar, contentScale = ContentScale.Crop)
                                } else {
                                    Box(avatar.background(tokens.accent.copy(alpha = .16f)), contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.Person, null, Modifier.size(30.dp), tint = tokens.accent)
                                    }
                                }
                                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                    Text("Account",
                                        color = tokens.primaryText, fontWeight = FontWeight.SemiBold, fontSize = 19.sp,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(if (localOnlyMode) "Google and YouTube Music" else "Google, YouTube Music, Spotify & Apple Music", fontSize = 13.sp, color = tokens.secondaryText)
                                }
                                Icon(Icons.Rounded.ChevronRight, null, tint = tokens.tertiaryText)
                            }
                        }
                    }
                    if (!searching || groups.flatten().any { it.route == AuraMusicSettingsRoute.LOCAL }) {
                    item("local_only") {
                        AuraMusicSettingsCard(tokens) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onLocalOnlyModeChange(!localOnlyMode) }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AuraMusicSettingsGlyph(Icons.Rounded.Smartphone, Color(0xFF8E8E93))
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Local Only Mode", color = tokens.primaryText, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                                    Text(
                                        if (localOnlyMode) "Showing device music only" else "Play only from your device storage",
                                        color = tokens.secondaryText,
                                        fontSize = 12.5.sp
                                    )
                                }
                                Switch(
                                    checked = localOnlyMode,
                                    onCheckedChange = onLocalOnlyModeChange,
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = tokens.onAccent,
                                        checkedTrackColor = tokens.accent
                                    )
                                )
                            }
                        }
                    }


                    }
                    groups.forEachIndexed { groupIndex, rows ->
                        val visible = rows.filterNot { it.route == AuraMusicSettingsRoute.LOCAL }
                        if (visible.isNotEmpty()) item("group" + groupIndex) {
                            AuraMusicSettingsCard(tokens) {
                                visible.forEachIndexed { index, link ->
                                    if (index > 0) HorizontalDivider(Modifier.padding(start = 58.dp), color = tokens.divider)
                                    SettingsLinkRow(link, tokens, split && selected == link.route, searching) {
                                        navigate(link.route, link.anchor)
                                    }
                                }
                            }
                        }
                    }
                    if (groups.isEmpty()) item {
                        Text("No matching settings", color = tokens.secondaryText, modifier = Modifier.padding(12.dp))
                    }
                }
            }
        }
        @Composable
        fun details(current: AuraMusicSettingsRoute) {
            val isGlassPage = current == AuraMusicSettingsRoute.GLASS
            val glassPalette = rememberLiquidGlassPalette(tokens)
            Column(
                if (isGlassPage) Modifier.fillMaxSize().background(glassPalette.pageBackground)
                else Modifier.fillMaxSize()
            ) {
                if (isGlassPage) {
                    LiquidGlassHeader(
                        showBack = !split || parent != root.name,
                        onBack = { back() },
                        tokens = tokens
                    )
                } else if (!split || current != AuraMusicSettingsRoute.SPOTIFY) {
                    header(if (current == AuraMusicSettingsRoute.SPOTIFY) "" else current.title, !split || parent != root.name)
                }
                val listState = rememberLazyListState(initialFirstVisibleItemIndex = anchor)
                LaunchedEffect(current, anchor) { listState.scrollToItem(anchor) }
                when (current) {
                    AuraMusicSettingsRoute.ROOT, AuraMusicSettingsRoute.LOCAL, AuraMusicSettingsRoute.PARTY, AuraMusicSettingsRoute.NAV_BAR -> Unit
                    AuraMusicSettingsRoute.DESIGN, AuraMusicSettingsRoute.GLASS -> StudioPage(
                        current == AuraMusicSettingsRoute.GLASS, contentPadding, previewArtwork, squareArtwork,
                        onSquareArtworkChange, animatedArt, onAnimatedArtChange, dynamicColorsEnabled,
                        onDynamicColorsChange, glassRefractionEnabled, onGlassRefractionChange,
                        glassConfig, onGlassConfigChange,
                        previewSongs = if (current == AuraMusicSettingsRoute.GLASS) recentlyPlayedSongs else emptyList(),
                        localOnlyMode = localOnlyMode)
                    AuraMusicSettingsRoute.COLLECTION_DESIGN -> CollectionDesignPage(contentPadding, previewArtwork)
                    AuraMusicSettingsRoute.MINI_PLAYER -> MiniPlayerBarSettingsPage(tokens, contentPadding, previewArtwork)
                    AuraMusicSettingsRoute.FOLDERS -> FolderPicker(audioFolders, contentPadding, scanAudio)
                    AuraMusicSettingsRoute.PROFILE -> AccountSettingsPage(
                        tokens = tokens,
                        contentPadding = contentPadding,
                        authState = authState,
                        localOnlyMode = localOnlyMode,
                        likedCount = likedCount,
                        libraryCount = libraryCount,
                        downloadedCount = downloadedCount,
                        historyCount = recentlyPlayedSongs.size,
                        onContinueWithGoogle = onContinueWithGoogle,
                        onSwitchAccount = onSwitchAccount,
                        onSignOut = onSignOut,
                        onConnectYouTube = onConnectYouTube,
                        onDisconnectYouTube = onDisconnectYouTube,
                        onOpenSpotify = { navigate(AuraMusicSettingsRoute.SPOTIFY, from = current) },
                        onAppleImport = onAppleImport,
                        onOpenStats = { navigate(AuraMusicSettingsRoute.STATS, from = current) },
                        onOpenHistory = { navigate(AuraMusicSettingsRoute.HISTORY, from = current) },
                        onOpenDownloads = onDownloadFolder
                    )
                    AuraMusicSettingsRoute.PLAYER -> LazyColumn(
                        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, contentPadding.calculateBottomPadding() + 28.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        item {
                            AuraMusicSettingsCard(tokens) {
                                playerLinks.forEachIndexed { i, link ->
                                    if (i > 0) HorizontalDivider(Modifier.padding(start = 58.dp), color = tokens.divider)
                                    SettingsLinkRow(link, tokens, false, false) { navigate(link.route, link.anchor, current) }
                                }
                            }
                        }
                    }
                AuraMusicSettingsRoute.SPOTIFY -> if (!localOnlyMode) {
                    SpotifyPage(tokens, contentPadding, onSpotifyImport, onImportSpotifyPlaylist)
                } else Text("Turn off Local Only Mode to use Spotify.", color = tokens.secondaryText)
                AuraMusicSettingsRoute.PLAYER_LYRICS -> PlaybackAudioHubPage(
                    tokens = tokens,
                    contentPadding = contentPadding,
                    audioQualityBitrate = audioQualityBitrate,
                    crossfadeEnabled = crossfadeEnabled,
                    gaplessEnabled = gaplessEnabled,
                    skipSilenceEnabled = skipSilenceEnabled,
                    localOnlyMode = localOnlyMode,
                    scanAudio = scanAudio,
                    onDownloadFolder = onDownloadFolder,
                    onOpen = { target -> navigate(target, from = AuraMusicSettingsRoute.PLAYER_LYRICS) }
                )
                AuraMusicSettingsRoute.EQUALIZER -> EqualizerSettingsPage(tokens, contentPadding)
                AuraMusicSettingsRoute.AUDIO_QUALITY -> AudioQualitySettingsPage(
                    tokens = tokens,
                    contentPadding = contentPadding,
                    audioQualityBitrate = audioQualityBitrate,
                    onAudioQualityBitrateChange = onAudioQualityBitrateChange,
                    skipSilenceEnabled = skipSilenceEnabled,
                    onSkipSilenceChange = onSkipSilenceChange
                )
                AuraMusicSettingsRoute.AUDIO_TRANSITIONS -> AudioTransitionsSettingsPage(
                    tokens = tokens,
                    contentPadding = contentPadding,
                    crossfadeEnabled = crossfadeEnabled,
                    onCrossfadeChange = onCrossfadeChange,
                    gaplessEnabled = gaplessEnabled,
                    onGaplessChange = onGaplessChange
                )
                AuraMusicSettingsRoute.AUDIO_QUEUE -> AudioQueueSettingsPage(
                    tokens = tokens,
                    contentPadding = contentPadding,
                    localOnlyMode = localOnlyMode
                )
                AuraMusicSettingsRoute.AUDIO_BEHAVIOUR -> AudioBehaviourSettingsPage(
                    tokens = tokens,
                    contentPadding = contentPadding
                )
                AuraMusicSettingsRoute.LYRICS -> LyricsSettingsPage(
                    tokens = tokens,
                    contentPadding = contentPadding,
                    previewArtwork = previewArtwork,
                    lyricSize = lyricSize,
                    onLyricSizeChange = onLyricSizeChange,
                    lyricBlurEnabled = lyricBlurEnabled,
                    onLyricBlurChange = onLyricBlurChange
                )

                AuraMusicSettingsRoute.APPEARANCE -> LazyColumn(state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, contentPadding.calculateBottomPadding() + 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item("customColors") {
                        AuraMusicSettingsCard(tokens) { CustomColorBuilder() }
                    }
                    item("deck") {
                        AuraMusicSettingsCard(tokens) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                ThemeChangerDeck(
                                    selectedPreset = ThemePreset.fromLegacySkin(appSkin),
                                    themeMode = themeMode,
                                    navBarStyle = navBarStyle,
                                    navStudioSettings = navStudioSettings,
                                    onSelectPreset = { preset -> onAppSkinChange(preset.legacySkin) },
                                    onThemeModeChange = onThemeModeChange,
                                    onNavBarStyleChange = onNavBarStyleChange,
                                    onSelectAuraNavStyle = onSelectAuraNavStyle,
                                    onOpenNavigationStudio = onOpenNavigationStudio,
                                    glassLookLevel = glassLookLevel,
                                    onGlassLookLevelChange = onGlassLookLevelChange,
                                    glassRefractionEnabled = glassRefractionEnabled,
                                    onGlassRefractionChange = onGlassRefractionChange
                                )
                            }
                        }
                    }
                }

                AuraMusicSettingsRoute.LIBRARY_CONTENT -> LibraryContentSettingsPage(
                    tokens = tokens,
                    contentPadding = contentPadding,
                    audioFolders = audioFolders,
                    scanAudio = scanAudio,
                    localOnlyMode = localOnlyMode,
                    onLocalOnlyModeChange = onLocalOnlyModeChange,
                    downloadedCount = downloadedCount,
                    onDownloadFolder = onDownloadFolder,
                    onClearAllDownloads = onClearAllDownloads,
                    onOpenFolders = { navigate(AuraMusicSettingsRoute.FOLDERS, from = current) }
                )

                AuraMusicSettingsRoute.BACKUP -> BackupRestoreSettingsPage(
                    contentPadding = contentPadding,
                    localSongs = localSongs,
                    onRestored = onBackupRestored,
                    tokens = tokens
                )

                AuraMusicSettingsRoute.HISTORY -> HistorySettingsPage(
                    tokens = tokens,
                    contentPadding = contentPadding,
                    history = recentlyPlayedSongs,
                    historyTimestamps = historyTimestamps,
                    listenDetails = listenDetails,
                    currentTrackId = currentTrackId,
                    onPlaySong = onPlaySong,
                    onRemoveItem = onRemoveHistoryItem,
                    onClearAll = onClearHistory
                )

                AuraMusicSettingsRoute.STATS -> StatsSettingsPage(
                    tokens = tokens,
                    contentPadding = contentPadding,
                    recentlyPlayedSongs = recentlyPlayedSongs,
                    likedCount = likedCount,
                    libraryCount = libraryCount,
                    downloadedCount = downloadedCount,
                    onOpenDownloads = onDownloadFolder
                )

                AuraMusicSettingsRoute.ABOUT -> AboutSettingsPage(
                    tokens = tokens,
                    contentPadding = contentPadding,
                    localOnlyMode = localOnlyMode,
                    partyState = partyState,
                    downloadedBytes = downloadedBytes,
                    onOpenAudio = { navigate(AuraMusicSettingsRoute.PLAYER_LYRICS, from = current) },
                    onOpenStorage = { navigate(AuraMusicSettingsRoute.LIBRARY_CONTENT, from = current) },
                    onOpenPartyMode = onOpenPartyMode
                )
                }
            }
        }
        if (split) {
            Row(Modifier.fillMaxSize()) {
                Box(Modifier.width(sidebarWidth).fillMaxHeight()) { directory() }
                Box(Modifier.width(1.dp).fillMaxHeight().background(tokens.divider))
                Box(Modifier.weight(1f)) {
                    AnimatedContent(selected, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "settings_detail") {
                        details(it)
                    }
                }
            }
        } else {
            AnimatedContent(route, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "settings_page") {
                if (it == root) directory() else details(it)
            }
        }
    }
}

internal data class SettingsEntry(
    val route: AuraMusicSettingsRoute, val icon: Int, val tint: Color,
    val title: String = route.title, val keywords: String = "", val anchor: Int = 0,
    val searchOnly: Boolean = false
)

private val playerLinks = listOf(
    SettingsEntry(AuraMusicSettingsRoute.DESIGN, R.drawable.aura_settings_glyph_main_display,
        Color(0xfffa2d55), "Player design", "artwork cover square animated"),
    SettingsEntry(AuraMusicSettingsRoute.LYRICS, R.drawable.aura_settings_glyph_lyrics,
        Color(0xffaf52de), "Lyrics"),
    SettingsEntry(
        AuraMusicSettingsRoute.GLASS,
        R.drawable.aura_settings_glyph_main_style,
        Color(0xff458dfa),
        keywords = "liquid glass clear tinted frosted opaque refraction menu contrast popup"
    ),
    SettingsEntry(AuraMusicSettingsRoute.COLLECTION_DESIGN, R.drawable.aura_settings_glyph_library,
        Color(0xfffa2d55), "Playlist & Album", "playlist album full bleed dynamic background artwork shuffle metadata track numbers")
)

internal fun settingsLinks(local: Boolean): List<List<SettingsEntry>> {
    val audio = SettingsEntry(AuraMusicSettingsRoute.PLAYER_LYRICS, R.drawable.aura_settings_glyph_main_sound, Color(0xffff3b30))
    val look = SettingsEntry(AuraMusicSettingsRoute.APPEARANCE, R.drawable.aura_settings_glyph_main_style, Color(0xffaf52de))
    val profile = SettingsEntry(AuraMusicSettingsRoute.PROFILE, R.drawable.aura_settings_glyph_main_accounts,
        Color(0xff34c759), keywords = "apple music import google sign in account switch sign out disconnect youtube music sync likes playlists", searchOnly = true)
    fun SettingsEntry.option(name: String, terms: String, index: Int = 0) =
        copy(title = name, keywords = terms, anchor = index, searchOnly = true)
    return listOf(
        // 1. Social & Accounts
        if (local) emptyList() else listOf(SettingsEntry(AuraMusicSettingsRoute.PARTY,
            R.drawable.aura_settings_party, Color(0xff32ade6), keywords = "party mode wifi online group")),
        // 2. Appearance & Customization (single home for every visual/layout toggle — zero duplicates)
        listOf(
            look,
            SettingsEntry(
                AuraMusicSettingsRoute.NAV_BAR,
                R.drawable.aura_settings_glyph_main_style,
                Color(0xff007aff),
                keywords = "navigation bar dock liquid capsule glass collapse studio"
            ),
            SettingsEntry(
                AuraMusicSettingsRoute.MINI_PLAYER,
                R.drawable.aura_settings_glyph_main_display,
                Color(0xffff2d55),
                keywords = "mini player bar media progress line previous next play pause buttons artwork radius"
            ),
            playerLinks[0], // Player design (Card / Vinyl / Clover)
            playerLinks[2], // Glass & Navigation
            playerLinks[3], // Playlist & Album design
            playerLinks[1]  // Lyrics & Live Strip
        ),
        // 3. Audio & Playback (EQ, fades, gapless, 8D, queue)
        listOf(audio),
        // 4. Library, Storage & Activity
        listOfNotNull(
            SettingsEntry(AuraMusicSettingsRoute.LIBRARY_CONTENT, R.drawable.aura_settings_glyph_library,
                Color(0xffff9500), keywords = "offline downloads storage dashboard usage quality bitrate cache limit partials folder local music unmetered wifi lyrics cache"),
            SettingsEntry(AuraMusicSettingsRoute.BACKUP, R.drawable.aura_settings_glyph_library,
                Color(0xff5856d6), keywords = "backup restore export import m3u m3u8 playlist json encrypt password portable migrate transfer settings library"),
            if (local) null else SettingsEntry(AuraMusicSettingsRoute.SPOTIFY, R.drawable.aura_settings_glyph_spotify,
                Color(0xff1db954), keywords = "spotify import playlist made for you login", searchOnly = true),
            SettingsEntry(AuraMusicSettingsRoute.HISTORY, R.drawable.aura_settings_glyph_history,
                Color(0xff007aff), keywords = "recently played songs"),
            SettingsEntry(AuraMusicSettingsRoute.STATS, R.drawable.aura_settings_stats_book,
                Color(0xffff9500), keywords = "statistics top artists liked songs")
        ),
        // 5. About
        listOf(SettingsEntry(AuraMusicSettingsRoute.ABOUT, R.drawable.aura_settings_glyph_info,
            Color(0xff8e8e93), keywords = "version aura music engine vlc exoplayer license developer github source connect party storage build device android package installed")),
        listOf(profile, SettingsEntry(AuraMusicSettingsRoute.LOCAL, 0, Color.Gray, keywords = "device offline storage", searchOnly = true),
            SettingsEntry(AuraMusicSettingsRoute.PLAYER, R.drawable.aura_settings_glyph_main_display, Color(0xffff2d55), searchOnly = true),
            audio.copy(route = AuraMusicSettingsRoute.EQUALIZER, title = "Equalizer", keywords = "eq bass treble midrange circular bands presets flat device profiles headphones bluetooth speaker autoeq headphone correction audio pro parametric peq stereo width crossfeed balance signal path hi-res sample rate headroom limiter import export", searchOnly = true),
            audio.copy(route = AuraMusicSettingsRoute.AUDIO_QUALITY, title = "Audio Quality", keywords = "quality & sound audio quality bitrate kbps playback streaming skip silence normalization replaygain replay gain album track clipping preamp 8d spatial headphones", searchOnly = true),
            audio.copy(route = AuraMusicSettingsRoute.AUDIO_TRANSITIONS, title = "Song Transitions", keywords = "crossfade fade duration gapless transition album", searchOnly = true),
            audio.copy(route = AuraMusicSettingsRoute.AUDIO_QUEUE, title = "Queue & Autoplay", keywords = "shuffle repeat queue persistent skip error autoplay similar search", searchOnly = true),
            audio.copy(route = AuraMusicSettingsRoute.AUDIO_BEHAVIOUR, title = "Playback & Output", keywords = "bluetooth resume mute pause screen duration recents stop smart match offline local lossless flac media button headset skip seek sleep timer fade", searchOnly = true),
            playerLinks[1].option("Lyrics & Alignment", "font serif mono sans text small medium large left center right align focus blur live strip above scrubber next line karaoke word sweep motion reduced timing offset sync lrc ttml import lyrics cache", 0),
            playerLinks[1].option("Live Lyric Strip", "mini player strip pill glass next line auto hide", 0),
            look.option("Animated Cover Art", "motion live artwork player"),
            look.option("Square Artwork", "cover full bleed player"),
            look.option("Theme", "custom colors accent secondary palette presets light dark system skin apple music spotify youtube", 2),
            look.option("Navigation Studio", "bar dock style navigation", 3),
            playerLinks[0].option("Player design", "vinyl studio clover shadow controls background thumbnail gradient quality badge artwork slider waveform"),
            playerLinks[2].option("Glass customization", "liquid tint lens mini vibrancy opacity refraction blur"),
            playerLinks[3].option("Playlist & Album design", "full bleed dynamic background color artwork card subtitle metadata search shuffle save more track numbers"),
            SettingsEntry(AuraMusicSettingsRoute.FOLDERS, R.drawable.aura_settings_glyph_library, Color(0xffff9500),
                keywords = "scan directory exclude hide visible files", searchOnly = true),
            look.option("Dynamic Artwork Colors", "dynamic colours palette", 5))
    )
}

internal fun settingsGroups(groups: List<List<SettingsEntry>>, query: String): List<List<SettingsEntry>> {
    if (query.isBlank()) return groups.map { group -> group.filterNot { it.searchOnly } }.filter { it.isNotEmpty() }
    val terms = query.trim().lowercase().split(Regex("\\s+"))
    return groups.map { group -> group.filter { link ->
        val text = (link.title + " " + link.keywords + " " + link.route.title).lowercase()
        terms.all { it in text }
    } }.filter { it.isNotEmpty() }
}

@Composable
private fun SettingsLinkRow(link: SettingsEntry, tokens: ThemeTokens, selected: Boolean, search: Boolean, click: () -> Unit) {
    Row(Modifier.fillMaxWidth().background(if (selected) tokens.accent.copy(alpha = .14f) else Color.Transparent)
        .clickable(onClick = click).padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)).background(link.tint), contentAlignment = Alignment.Center) {
            Icon(painterResource(link.icon), null, Modifier.size(20.dp), tint = Color.White)
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(link.title, color = tokens.primaryText, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            if (search && link.title != link.route.title) Text(link.route.title, color = tokens.secondaryText, fontSize = 12.sp)
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = tokens.tertiaryText)
    }
}

@Composable
private fun MiniPlayerBarSettingsPage(
    tokens: ThemeTokens,
    contentPadding: PaddingValues,
    previewArtwork: String
) {
    val studio = LocalPlayerStudio.current
    val showArtwork = !studio.flag("hideThumb")
    val thumbRadius = studio.get("thumbRadius", 11).coerceIn(8, 24)
    val showProgress = studio.flag("mini.progress", false)
    val showPrev = studio.flag("mini.prev", false)
    val showPlayPause = studio.flag("mini.playPause", true)
    val showNext = studio.flag("mini.next", true)
    val compactArtist = studio.flag("mini.compact.artist", false)
    val compactPrev = studio.flag("mini.compact.prev", false)
    val compactPlayPause = studio.flag("mini.compact.playPause", true)
    val compactNext = studio.flag("mini.compact.next", false)
    val supportsCollapsed = com.aman.auramusic.ui.theme.engine.ThemeProvider.usesLiquidCapsule
    var previewCollapsed by remember { mutableStateOf(false) }
    val demoTrack = remember(previewArtwork) {
        AppleMusicTrackUi(
            title = "Midnight Echoes",
            artist = "Luna",
            artworkUrl = previewArtwork,
            progress = 0.44f,
            isPlaying = true
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AuraMusicSectionLabel("LIVE PREVIEW", tokens)
                if (supportsCollapsed) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(tokens.inputBackground)
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        listOf(false to "Expanded", true to "Collapsed").forEach { (collapsed, label) ->
                            val active = previewCollapsed == collapsed
                            Text(
                                text = label,
                                color = if (active) tokens.onAccent else tokens.secondaryText,
                                fontSize = 11.5.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (active) tokens.accent else Color.Transparent)
                                    .clickable { previewCollapsed = collapsed }
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        androidx.compose.ui.graphics.Brush.verticalGradient(
                            listOf(tokens.elevatedSurface, tokens.cardBackground)
                        )
                    )
                    .border(0.6.dp, tokens.cardBorder, RoundedCornerShape(22.dp))
                    .padding(horizontal = if (previewCollapsed && supportsCollapsed) 14.dp else 0.dp, vertical = 20.dp),
                contentAlignment = Alignment.Center
            ) {
                androidx.compose.runtime.CompositionLocalProvider(
                    com.aman.auramusic.ui.theme.engine.LocalGlassBackdrop provides null
                ) {
                    if (previewCollapsed && supportsCollapsed) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .background(tokens.inputBackground),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Home, null, tint = tokens.accent, modifier = Modifier.size(21.dp))
                            }
                            AppleMusicMiniPlayer(
                                track = demoTrack,
                                isCompact = true,
                                modifier = Modifier.weight(1f),
                                onExpand = {},
                                onTogglePlayPause = {},
                                onNext = {},
                                onPrevious = {}
                            )
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .background(tokens.inputBackground),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Search, null, tint = tokens.secondaryText, modifier = Modifier.size(21.dp))
                            }
                        }
                    } else {
                        AppleMusicMiniPlayer(
                            track = demoTrack,
                            onExpand = {},
                            onTogglePlayPause = {},
                            onNext = {},
                            onPrevious = {}
                        )
                    }
                }
            }
        }
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, contentPadding.calculateBottomPadding() + 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
        item("mini_layout") {
            AuraMusicSectionLabel("APPEARANCE", tokens)
            Spacer(Modifier.height(8.dp))
            AuraMusicSettingsCard(tokens) {
                AuraMusicSwitchRow(
                    "Show artwork",
                    "Applies to expanded and collapsed mini-player",
                    showArtwork,
                    tokens
                ) { studio.setFlag("hideThumb", !it) }
                if (showArtwork) {
                    HorizontalDivider(color = tokens.divider)
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Artwork corner radius", color = tokens.primaryText, fontSize = 15.sp)
                            Text("${thumbRadius} dp", color = tokens.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                        androidx.compose.material3.Slider(
                            value = thumbRadius.toFloat(),
                            onValueChange = { studio.set("thumbRadius", it.toInt().coerceIn(8, 24)) },
                            valueRange = 8f..24f,
                            colors = androidx.compose.material3.SliderDefaults.colors(
                                thumbColor = tokens.accent,
                                activeTrackColor = tokens.accent
                            )
                        )
                    }
                }
                HorizontalDivider(color = tokens.divider)
                AuraMusicSwitchRow(
                    "Show progress bar",
                    "Applies to expanded and collapsed mini-player",
                    showProgress,
                    tokens
                ) { studio.setFlag("mini.progress", it) }
            }
        }
        item("mini_buttons") {
            AuraMusicSectionLabel("EXPANDED BUTTONS", tokens)
            Spacer(Modifier.height(8.dp))
            AuraMusicSettingsCard(tokens) {
                AuraMusicSwitchRow(
                    "Previous button",
                    "Show skip-back control on the bar",
                    showPrev,
                    tokens
                ) { studio.setFlag("mini.prev", it) }
                HorizontalDivider(color = tokens.divider)
                AuraMusicSwitchRow(
                    "Play / Pause button",
                    "Show main playback toggle",
                    showPlayPause,
                    tokens
                ) { studio.setFlag("mini.playPause", it) }
                HorizontalDivider(color = tokens.divider)
                AuraMusicSwitchRow(
                    "Next button",
                    "Show skip-forward control on the bar",
                    showNext,
                    tokens
                ) { studio.setFlag("mini.next", it) }
            }
        }
        if (supportsCollapsed) {
            item("mini_collapsed") {
                AuraMusicSectionLabel("COLLAPSED MINI BAR", tokens)
                Spacer(Modifier.height(8.dp))
                AuraMusicSettingsCard(tokens) {
                    AuraMusicSwitchRow(
                        "Show artist subtitle",
                        "Keep artist name visible under the title",
                        compactArtist,
                        tokens
                    ) { studio.setFlag("mini.compact.artist", it) }
                    HorizontalDivider(color = tokens.divider)
                    AuraMusicSwitchRow(
                        "Previous button",
                        "Show skip-back control in the collapsed bar",
                        compactPrev,
                        tokens
                    ) { studio.setFlag("mini.compact.prev", it) }
                    HorizontalDivider(color = tokens.divider)
                    AuraMusicSwitchRow(
                        "Play / Pause button",
                        "Show main playback toggle when collapsed",
                        compactPlayPause,
                        tokens
                    ) { studio.setFlag("mini.compact.playPause", it) }
                    HorizontalDivider(color = tokens.divider)
                    AuraMusicSwitchRow(
                        "Next button",
                        "Show skip-forward control when collapsed",
                        compactNext,
                        tokens
                    ) { studio.setFlag("mini.compact.next", it) }
                }
            }
        }
        item("mini_reset") {
            TextButton(
                onClick = {
                    studio.setFlag("hideThumb", false)
                    studio.set("thumbRadius", 11)
                    studio.setFlag("mini.progress", false)
                    studio.setFlag("mini.prev", false)
                    studio.setFlag("mini.playPause", true)
                    studio.setFlag("mini.next", true)
                    studio.setFlag("mini.compact.artist", false)
                    studio.setFlag("mini.compact.prev", false)
                    studio.setFlag("mini.compact.playPause", true)
                    studio.setFlag("mini.compact.next", false)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Reset media player bar", color = tokens.accent, fontWeight = FontWeight.SemiBold)
            }
        }
        }
    }
}

@Composable
private fun AuraMusicSegmentedRow(
    options: List<String>,
    selectedIndex: Int,
    tokens: ThemeTokens,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    darkSurface: Boolean = false
) {
    val trackColor = if (darkSurface) Color.Black.copy(alpha = 0.28f) else tokens.divider.copy(alpha = 0.42f)
    val selectedColor = if (darkSurface) Color.White.copy(alpha = 0.24f) else tokens.accent
    val selectedInk = if (darkSurface) Color.White else tokens.onAccent
    val idleInk = if (darkSurface) Color.White.copy(alpha = 0.72f) else tokens.secondaryText
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(36.dp)
            .clip(CircleShape)
            .background(trackColor)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        options.forEachIndexed { idx, label ->
            val selected = idx == selectedIndex
            val bg by androidx.compose.animation.animateColorAsState(
                targetValue = if (selected) selectedColor else Color.Transparent,
                animationSpec = androidx.compose.animation.core.tween(180),
                label = "seg-bg"
            )
            val fg by androidx.compose.animation.animateColorAsState(
                targetValue = if (selected) selectedInk else idleInk,
                animationSpec = androidx.compose.animation.core.tween(180),
                label = "seg-fg"
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(bg)
                    .clickable { onSelect(idx) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = fg,
                    fontSize = 12.5.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun LyricsSettingsPage(
    tokens: ThemeTokens,
    contentPadding: PaddingValues,
    previewArtwork: String,
    lyricSize: String,
    onLyricSizeChange: (String) -> Unit,
    lyricBlurEnabled: Boolean,
    onLyricBlurChange: (Boolean) -> Unit
) {
    val studio = LocalPlayerStudio.current
    val align = studio.get("player.lyricAlign", 1).coerceIn(0, 2)
    val fullscreenStrip = studio.flag("player.lyricStrip", true)
    val fullscreenNext = studio.flag("player.lyricNext", false)
    val fullscreenFade = studio.flag("player.lyricFade", true)
    val liveStripEnabled = studio.flag("lyricStrip.enabled", false)
    val liveStripHideEmpty = studio.flag("lyricStrip.hideWhenEmpty", true)
    val liveStripNext = studio.flag("lyricStrip.showNextLine", false)
    val liveStripGlass = studio.flag("lyricStrip.glass", true)
    val liveStripShowCollapsed = studio.flag("lyricStrip.showWhenCollapsed", false)

    var previewTab by rememberSaveable { mutableStateOf(0) }
    val sizeIndex = when (lyricSize.lowercase()) {
        "small" -> 0
        "large" -> 2
        else -> 1
    }
    val previewFont = when (lyricSize.lowercase()) {
        "small" -> 19.sp
        "large" -> 27.sp
        else -> 23.sp
    }
    val colAlign = when (align) {
        0 -> Alignment.Start
        2 -> Alignment.End
        else -> Alignment.CenterHorizontally
    }
    val tAlign = when (align) {
        0 -> androidx.compose.ui.text.style.TextAlign.Start
        2 -> androidx.compose.ui.text.style.TextAlign.End
        else -> androidx.compose.ui.text.style.TextAlign.Center
    }

    Column(Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .height(216.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(
                    androidx.compose.ui.graphics.Brush.radialGradient(
                        0f to tokens.accent.copy(alpha = 0.55f),
                        1f to Color(0xFF15131E)
                    )
                )
                .border(0.6.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(24.dp))
        ) {
            if (previewArtwork.isNotBlank()) {
                EmptyArtworkPlaceholder(
                    modifier = Modifier.fillMaxSize().blur(28.dp),
                    artworkUrl = previewArtwork,
                    cornerRadius = 0.dp
                )
            }
            Box(
                Modifier.fillMaxSize().background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.36f),
                        0.5f to Color.Black.copy(alpha = 0.48f),
                        1f to Color.Black.copy(alpha = 0.72f)
                    )
                )
            )
            Column(
                modifier = Modifier.fillMaxSize().padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                AuraMusicSegmentedRow(
                    options = listOf("Fullscreen", "Scrubber", "Strip"),
                    selectedIndex = previewTab,
                    tokens = tokens,
                    darkSurface = true,
                    onSelect = { previewTab = it }
                )

                androidx.compose.animation.AnimatedContent(
                    targetState = previewTab,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "lyric-preview-tab",
                    modifier = Modifier.weight(1f).fillMaxWidth()
                ) { tab ->
                    when (tab) {
                        0 -> Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.Start
                        ) {
                            listOf(
                                "Lights fade across the floor",
                                "We sing beneath the glow",
                                "Into the quiet night"
                            ).forEachIndexed { idx, line ->
                                val active = idx == 1
                                Text(
                                    text = line,
                                    color = Color.White.copy(alpha = if (active) 1f else 0.48f),
                                    fontSize = if (active) previewFont else previewFont * 0.80f,
                                    lineHeight = (if (active) previewFont else previewFont * 0.80f) * 1.15f,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 2.dp)
                                        .then(if (!active && lyricBlurEnabled) Modifier.blur(1.6.dp) else Modifier)
                                )
                            }
                        }
                        1 -> Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Bottom,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                EmptyArtworkPlaceholder(
                                    modifier = Modifier.size(38.dp),
                                    artworkUrl = previewArtwork,
                                    cornerRadius = 9.dp,
                                    iconSize = 18.dp
                                )
                                Column(Modifier.weight(1f)) {
                                    Text("Midnight Echoes", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                    Text("Aura Preview", color = Color.White.copy(alpha = 0.62f), fontSize = 11.sp, maxLines = 1)
                                }
                                Text(
                                    text = if (fullscreenStrip) listOf("LEFT", "CENTER", "RIGHT")[align] else "HIDDEN",
                                    color = Color.White.copy(alpha = 0.9f),
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.6.sp,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.16f))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            if (fullscreenStrip) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                                    horizontalAlignment = colAlign,
                                    verticalArrangement = Arrangement.spacedBy(1.dp)
                                ) {
                                    Text(
                                        text = "We sing beneath the glow",
                                        color = Color.White.copy(alpha = 0.95f),
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        textAlign = tAlign,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    if (fullscreenNext) {
                                        Text(
                                            text = "Into the quiet night",
                                            color = Color.White.copy(alpha = 0.48f),
                                            fontSize = 11.5.sp,
                                            textAlign = tAlign,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.24f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.46f)
                                        .height(3.dp)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.SkipPrevious, null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(20.dp))
                                Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(26.dp))
                                Icon(Icons.Rounded.SkipNext, null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(20.dp))
                            }
                        }
                        else -> Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Bottom,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (liveStripEnabled) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 10.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(
                                            if (liveStripGlass) Color.White.copy(alpha = 0.16f)
                                            else Color(0xFF1A1A22).copy(alpha = 0.90f)
                                        )
                                        .border(
                                            0.7.dp,
                                            Color.White.copy(alpha = if (liveStripGlass) 0.30f else 0.10f),
                                            RoundedCornerShape(999.dp)
                                        )
                                        .padding(horizontal = 16.dp, vertical = 9.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = "♪  We sing beneath the glow",
                                            color = Color.White,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (liveStripNext) {
                                            Text(
                                                text = "Into the quiet night",
                                                color = Color.White.copy(alpha = 0.56f),
                                                fontSize = 10.5.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            } else {
                                Text(
                                    text = "Live lyric strip is turned off",
                                    color = Color.White.copy(alpha = 0.58f),
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(bottom = 16.dp)
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(Color.White.copy(alpha = 0.14f))
                                    .border(0.6.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(999.dp))
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                EmptyArtworkPlaceholder(
                                    modifier = Modifier.size(34.dp),
                                    artworkUrl = previewArtwork,
                                    cornerRadius = 8.dp,
                                    iconSize = 16.dp
                                )
                                Column(Modifier.weight(1f)) {
                                    Text("Midnight Echoes", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                    Text("Mini Player", color = Color.White.copy(alpha = 0.6f), fontSize = 10.5.sp, maxLines = 1)
                                }
                                Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(22.dp))
                                Icon(Icons.Rounded.SkipNext, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, contentPadding.calculateBottomPadding() + 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item("lyrics_style_label") { AuraMusicSectionLabel("FULLSCREEN LYRICS", tokens) }
            item("lyrics_style_card") {
                AuraMusicSettingsCard(tokens) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Text size", color = tokens.primaryText, fontSize = 15.5.sp, fontWeight = FontWeight.Medium)
                            Text(lyricSize, color = tokens.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                        AuraMusicSegmentedRow(
                            options = listOf("Small", "Medium", "Large"),
                            selectedIndex = sizeIndex,
                            tokens = tokens,
                            onSelect = { idx ->
                                previewTab = 0
                                onLyricSizeChange(listOf("Small", "Medium", "Large")[idx])
                            }
                        )
                    }
                    HorizontalDivider(color = tokens.divider)
                    AuraMusicSwitchRow(
                        title = "Duet lyrics",
                        subtitle = "Use singer tags or matching online timings. Local Only uses saved timings and file tags.",
                        checked = studio.flag("lyrics.duet", true),
                        tokens = tokens,
                        onCheckedChange = { studio.setFlag("lyrics.duet", it) }
                    )
                    HorizontalDivider(color = tokens.divider)
                    AuraMusicSwitchRow(
                        title = "Focus blur",
                        subtitle = "Soften inactive lines around the current lyric",
                        checked = lyricBlurEnabled,
                        tokens = tokens,
                        onCheckedChange = {
                            previewTab = 0
                            onLyricBlurChange(it)
                        }
                    )
                    HorizontalDivider(color = tokens.divider)
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        val fontIdx = studio.get("lyrics.font", 0).coerceIn(0, 2)
                        val fontChoices = listOf("Sans", "Serif", "Mono")
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Typography", color = tokens.primaryText, fontSize = 15.5.sp, fontWeight = FontWeight.Medium)
                            Text(fontChoices[fontIdx], color = tokens.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                        AuraMusicSegmentedRow(
                            options = fontChoices,
                            selectedIndex = fontIdx,
                            tokens = tokens,
                            onSelect = { studio.set("lyrics.font", it) }
                        )
                    }
                    HorizontalDivider(color = tokens.divider)
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        val motionIdx = studio.get("lyrics.motion", 0).coerceIn(0, 2)
                        val motionChoices = listOf("Smooth", "Snappy", "Reduced")
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Animation style", color = tokens.primaryText, fontSize = 15.5.sp, fontWeight = FontWeight.Medium)
                            Text(motionChoices[motionIdx], color = tokens.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                        AuraMusicSegmentedRow(
                            options = motionChoices,
                            selectedIndex = motionIdx,
                            tokens = tokens,
                            onSelect = { studio.set("lyrics.motion", it) }
                        )
                    }
                    HorizontalDivider(color = tokens.divider)
                    AuraMusicSwitchRow(
                        title = "Word-by-word highlight",
                        subtitle = "Sweep across words in synced and karaoke lyrics",
                        checked = studio.flag("lyrics.wordSweep", true),
                        tokens = tokens,
                        onCheckedChange = { studio.setFlag("lyrics.wordSweep", it) }
                    )
                }
            }
            item("lyrics_sync_label") { AuraMusicSectionLabel("LOCAL LRC & TIMING", tokens) }
            item("lyrics_sync_card") {
                val context = androidx.compose.ui.platform.LocalContext.current
                val manager by OnlinePlaybackManagerHolder.instanceFlow.collectAsState()
                val activeSong = manager?.playbackState?.collectAsState()?.value?.currentSong
                val syncOffsetMs = manager?.lyricsOffsetMs?.collectAsState()?.value ?: 0L
                val scope = rememberCoroutineScope()
                var hasImported by remember(activeSong?.id, activeSong?.source) { mutableStateOf(false) }
                var pendingLrcSong by remember { mutableStateOf<com.aman.auramusic.online.model.OnlineSong?>(null) }
                var cacheStats by remember { mutableStateOf(com.aman.auramusic.online.player.LyricsCacheStats(0, 0L, 0, 0L)) }
                var confirmClearCache by remember { mutableStateOf(false) }
                var statsRefresh by remember { mutableStateOf(0) }

                LaunchedEffect(manager, activeSong?.id, activeSong?.source, statsRefresh) {
                    val m = manager ?: return@LaunchedEffect
                    hasImported = activeSong?.let { m.hasLocalLyrics(it) } == true
                    cacheStats = m.lyricsCacheStats()
                }

                val lrcPicker = androidx.activity.compose.rememberLauncherForActivityResult(
                    contract = androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
                ) { uri ->
                    val target = pendingLrcSong
                    pendingLrcSong = null
                    val m = manager ?: return@rememberLauncherForActivityResult
                    if (uri == null || target == null) return@rememberLauncherForActivityResult
                    scope.launch {
                        val raw = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            runCatching {
                                val maxBytes = 512 * 1024
                                context.contentResolver.openInputStream(uri)?.use { input ->
                                    val buffer = ByteArray(maxBytes + 1)
                                    var total = 0
                                    while (total < buffer.size) {
                                        val read = input.read(buffer, total, buffer.size - total)
                                        if (read == -1) break
                                        total += read
                                    }
                                    if (total in 1..maxBytes) buffer.decodeToString(0, total) else null
                                }
                            }.getOrNull()
                        }
                        if (raw.isNullOrBlank()) {
                            android.widget.Toast.makeText(context, "Could not read LRC/TTML file (max 512 KB)", android.widget.Toast.LENGTH_SHORT).show()
                        } else {
                            val imported = m.importLocalLyrics(target, raw)
                            val msg = if (imported != null) "Imported lyrics for ${target.title}" else "Unsupported or empty lyrics file"
                            android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                            statsRefresh++
                        }
                    }
                }

                if (confirmClearCache) AlertDialog(
                    onDismissRequest = { confirmClearCache = false },
                    containerColor = tokens.cardBackground,
                    titleContentColor = tokens.primaryText,
                    textContentColor = tokens.secondaryText,
                    title = { Text("Clear lyrics cache?") },
                    text = { Text("Removes auto-cached lyrics. Your imported LRC and TTML files are kept.") },
                    confirmButton = {
                        TextButton({
                            confirmClearCache = false
                            val m = manager ?: return@TextButton
                            scope.launch {
                                val freed = m.clearLyricsCache()
                                statsRefresh++
                                android.widget.Toast.makeText(context, "Cleared ${com.aman.auramusic.download.formatDownloadBytes(freed)}", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        }) { Text("Clear", color = tokens.accent) }
                    },
                    dismissButton = {
                        TextButton({ confirmClearCache = false }) { Text("Cancel", color = tokens.secondaryText) }
                    }
                )

                AuraMusicSettingsCard(tokens) {
                    if (activeSong != null && manager != null) {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Sync offset · ${activeSong.title}", color = tokens.primaryText, fontSize = 14.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                Text(com.aman.auramusic.online.player.LyricsOffsets.formatOffset(syncOffsetMs), color = tokens.accent, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { manager?.setLyricsOffsetMs(activeSong, com.aman.auramusic.online.player.LyricsOffsets.step(syncOffsetMs, -200L)) }, modifier = Modifier.weight(1f)) {
                                    Text("−0.2s", color = tokens.primaryText)
                                }
                                OutlinedButton(onClick = { manager?.setLyricsOffsetMs(activeSong, 0L) }, modifier = Modifier.weight(1f)) {
                                    Text("Reset", color = tokens.secondaryText)
                                }
                                OutlinedButton(onClick = { manager?.setLyricsOffsetMs(activeSong, com.aman.auramusic.online.player.LyricsOffsets.step(syncOffsetMs, 200L)) }, modifier = Modifier.weight(1f)) {
                                    Text("+0.2s", color = tokens.primaryText)
                                }
                            }
                        }
                        HorizontalDivider(color = tokens.divider)
                        PlaybackHubRow(
                            icon = Icons.Rounded.Lyrics,
                            tint = Color(0xFFAF52DE),
                            title = if (hasImported) "Replace imported LRC / TTML" else "Import local LRC / TTML",
                            subtitle = "Assign synced or enhanced lyrics to ${activeSong.title}",
                            tokens = tokens
                        ) {
                            pendingLrcSong = activeSong
                            runCatching { lrcPicker.launch(arrayOf("text/*", "application/octet-stream", "application/ttml+xml")) }
                                .onFailure { pendingLrcSong = null }
                        }
                        if (hasImported) {
                            HorizontalDivider(Modifier.padding(start = 58.dp), color = tokens.divider)
                            PlaybackHubRow(
                                icon = Icons.Rounded.DeleteOutline,
                                tint = Color(0xFFFF3B30),
                                title = "Remove imported lyrics",
                                subtitle = "Restore automatic lyrics for ${activeSong.title}",
                                tokens = tokens
                            ) {
                                scope.launch {
                                    manager?.removeLocalLyrics(activeSong)
                                    statsRefresh++
                                }
                            }
                        }
                        HorizontalDivider(color = tokens.divider)
                    } else {
                        Text(
                            "Play a song to adjust its sync offset or import a local LRC / TTML file.",
                            color = tokens.secondaryText,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(16.dp)
                        )
                        HorizontalDivider(color = tokens.divider)
                    }
                    PlaybackHubRow(
                        icon = Icons.Rounded.Storage,
                        tint = Color(0xFF5856D6),
                        title = "Clear lyrics cache",
                        subtitle = "${cacheStats.cachedFiles} cached (${com.aman.auramusic.download.formatDownloadBytes(cacheStats.cachedBytes)}) · ${cacheStats.customFiles} imported",
                        tokens = tokens
                    ) {
                        if (cacheStats.cachedFiles > 0 || cacheStats.cachedBytes > 0L) confirmClearCache = true
                    }
                }
            }
            item("fullscreen_lyric_label") { AuraMusicSectionLabel("PLAYER ABOVE SCRUBBER", tokens) }
            item("fullscreen_lyric_card") {
                AuraMusicSettingsCard(tokens) {
                    AuraMusicSwitchRow(
                        title = "Show live lyric above scrubber",
                        subtitle = "Display the active synced line on the player screen",
                        checked = fullscreenStrip,
                        tokens = tokens,
                        onCheckedChange = {
                            previewTab = 1
                            studio.setFlag("player.lyricStrip", it)
                        }
                    )
                    if (fullscreenStrip) {
                        HorizontalDivider(color = tokens.divider)
                        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Alignment", color = tokens.primaryText, fontSize = 15.5.sp, fontWeight = FontWeight.Medium)
                                Text(listOf("Left", "Center", "Right")[align], color = tokens.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                            AuraMusicSegmentedRow(
                                options = listOf("Left", "Center", "Right"),
                                selectedIndex = align,
                                tokens = tokens,
                                onSelect = { idx ->
                                    previewTab = 1
                                    studio.set("player.lyricAlign", idx)
                                }
                            )
                        }
                        HorizontalDivider(color = tokens.divider)
                        AuraMusicSwitchRow(
                            title = "Show next line preview",
                            subtitle = "Show the upcoming lyric faintly underneath",
                            checked = fullscreenNext,
                            tokens = tokens,
                            onCheckedChange = {
                                previewTab = 1
                                studio.setFlag("player.lyricNext", it)
                            }
                        )
                        HorizontalDivider(color = tokens.divider)
                        AuraMusicSwitchRow(
                            title = "Smooth line transition",
                            subtitle = "Slide and fade gently as each line changes",
                            checked = fullscreenFade,
                            tokens = tokens,
                            onCheckedChange = {
                                previewTab = 1
                                studio.setFlag("player.lyricFade", it)
                            }
                        )
                    }
                }
            }
            item("live_strip_label") { AuraMusicSectionLabel("LIVE LYRIC STRIP", tokens) }
            item("live_strip_card") {
                AuraMusicSettingsCard(tokens) {
                    AuraMusicSwitchRow(
                        title = "Live lyric strip",
                        subtitle = "Show the current synced line above the mini-player",
                        checked = liveStripEnabled,
                        tokens = tokens,
                        onCheckedChange = {
                            previewTab = 2
                            studio.setFlag("lyricStrip.enabled", it)
                        }
                    )
                    if (liveStripEnabled) {
                        HorizontalDivider(color = tokens.divider)
                        AuraMusicSwitchRow(
                            title = "Auto-hide without lyrics",
                            subtitle = "Hide the strip when a song has no synced lyrics",
                            checked = liveStripHideEmpty,
                            tokens = tokens,
                            onCheckedChange = {
                                previewTab = 2
                                studio.setFlag("lyricStrip.hideWhenEmpty", it)
                            }
                        )
                        HorizontalDivider(color = tokens.divider)
                        AuraMusicSwitchRow(
                            title = "Show next line preview",
                            subtitle = "Display the upcoming lyric faintly underneath",
                            checked = liveStripNext,
                            tokens = tokens,
                            onCheckedChange = {
                                previewTab = 2
                                studio.setFlag("lyricStrip.showNextLine", it)
                            }
                        )
                        HorizontalDivider(color = tokens.divider)
                        AuraMusicSwitchRow(
                            title = "Glass pill background",
                            subtitle = "Use a translucent rounded pill surface",
                            checked = liveStripGlass,
                            tokens = tokens,
                            onCheckedChange = {
                                previewTab = 2
                                studio.setFlag("lyricStrip.glass", it)
                            }
                        )
                        HorizontalDivider(color = tokens.divider)
                        AuraMusicSwitchRow(
                            title = "Show when nav bar collapsed",
                            subtitle = "Keep the live lyric strip visible when the dock is minimized",
                            checked = liveStripShowCollapsed,
                            tokens = tokens,
                            onCheckedChange = {
                                previewTab = 2
                                studio.setFlag("lyricStrip.showWhenCollapsed", it)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun AuraMusicSectionLabel(text: String, tokens: ThemeTokens) {
    Text(
        text = text,
        color = tokens.secondaryText,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.6.sp,
        modifier = Modifier.padding(horizontal = 6.dp)
    )
}

@Composable
internal fun AuraMusicSettingsCard(
    tokens: ThemeTokens,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(tokens.cardBackground),
        content = content
    )
}

@Composable
internal fun AuraMusicSettingsGlyph(icon: ImageVector, color: Color) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(color),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun AuraMusicSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    tokens: ThemeTokens,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, color = tokens.primaryText, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = tokens.secondaryText, fontSize = 12.5.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = tokens.onAccent,
                checkedTrackColor = tokens.accent
            )
        )
    }
}

@Composable
internal fun AuraMusicValueRow(
    title: String,
    value: String,
    tokens: ThemeTokens,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, color = tokens.primaryText, fontSize = 16.sp, fontWeight = FontWeight.Medium)
        Text(value, color = tokens.secondaryText, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}


@Composable
private fun PlaybackHubRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    tokens: ThemeTokens,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AuraMusicSettingsGlyph(icon, tint)
        Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(title, color = tokens.primaryText, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = tokens.secondaryText, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = tokens.tertiaryText)
    }
}

@Composable
private fun PrefOptionSwitch(
    prefs: android.content.SharedPreferences,
    key: String,
    title: String,
    subtitle: String,
    tokens: ThemeTokens,
    default: Boolean = false
): Boolean {
    var value by remember(key) { mutableStateOf(prefs.getBoolean(key, default)) }
    AuraMusicSwitchRow(title, subtitle, value, tokens) {
        value = it
        prefs.edit().putBoolean(key, it).apply()
    }
    return value
}

@Composable
private fun PrefOptionSlider(
    prefs: android.content.SharedPreferences,
    key: String,
    title: String,
    default: Int,
    range: IntRange,
    unit: String,
    tokens: ThemeTokens
) {
    var value by remember(key) { mutableStateOf(prefs.getInt(key, default)) }
    val display = if (key == "frequency") "${value / 100f}$unit" else "$value$unit"
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, color = tokens.primaryText, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text(display, color = tokens.accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
        androidx.compose.material3.Slider(
            value = value.toFloat(),
            onValueChange = { value = it.toInt(); prefs.edit().putInt(key, value).apply() },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            onValueChangeFinished = { prefs.edit().putInt(key, value).apply() },
            colors = androidx.compose.material3.SliderDefaults.colors(
                thumbColor = tokens.accent,
                activeTrackColor = tokens.accent
            )
        )
    }
}

@Composable
private fun PlaybackAudioHubPage(
    tokens: ThemeTokens,
    contentPadding: PaddingValues,
    audioQualityBitrate: String,
    crossfadeEnabled: Boolean,
    gaplessEnabled: Boolean,
    skipSilenceEnabled: Boolean,
    localOnlyMode: Boolean,
    scanAudio: () -> Unit,
    onDownloadFolder: () -> Unit,
    onOpen: (AuraMusicSettingsRoute) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember(context) { context.playbackOptions() }
    val eqDevice by OnlinePlaybackManagerHolder.instanceFlow.collectAsState()
    val eqPrefix = eqDevice?.deviceEq?.collectAsState()?.value?.prefix.orEmpty()
    val eqEnabled = prefs.getBoolean(eqPrefix + "equalizer", false)
    val fadeSec = remember(prefs) { prefs.getInt("fade", 2).coerceIn(1, 12) }
    val transitionSubtitle = buildString {
        append(if (crossfadeEnabled) "Crossfade ${fadeSec}s" else "Crossfade off")
        append(" · ")
        append(if (gaplessEnabled) "Gapless on" else "Gapless off")
    }
    val qualitySubtitle = buildString {
        append(audioQualityBitrate)
        if (skipSilenceEnabled) append(" · Skip silence")
        else append(" · Normalization & 8D")
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, contentPadding.calculateBottomPadding() + 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item("sound_label") { AuraMusicSectionLabel("SOUND", tokens) }
        item("sound_card") {
            AuraMusicSettingsCard(tokens) {
                PlaybackHubRow(
                    icon = Icons.Rounded.GraphicEq,
                    tint = Color(0xFF34C759),
                    title = "Equalizer",
                    subtitle = if (eqEnabled) "On · 10-band EQ" else "Audio Pro, AutoEQ and signal path",
                    tokens = tokens
                ) { onOpen(AuraMusicSettingsRoute.EQUALIZER) }
                HorizontalDivider(Modifier.padding(start = 58.dp), color = tokens.divider)
                PlaybackHubRow(
                    icon = Icons.Rounded.HighQuality,
                    tint = Color(0xFF007AFF),
                    title = "Quality & Sound",
                    subtitle = qualitySubtitle,
                    tokens = tokens
                ) { onOpen(AuraMusicSettingsRoute.AUDIO_QUALITY) }
                HorizontalDivider(Modifier.padding(start = 58.dp), color = tokens.divider)
                PlaybackHubRow(
                    icon = Icons.Rounded.SwapHoriz,
                    tint = Color(0xFFAF52DE),
                    title = "Song Transitions",
                    subtitle = transitionSubtitle,
                    tokens = tokens
                ) { onOpen(AuraMusicSettingsRoute.AUDIO_TRANSITIONS) }
            }
        }
        item("behaviour_label") { AuraMusicSectionLabel("QUEUE & BEHAVIOUR", tokens) }
        item("behaviour_card") {
            AuraMusicSettingsCard(tokens) {
                PlaybackHubRow(
                    icon = Icons.AutoMirrored.Rounded.QueueMusic,
                    tint = Color(0xFFFF9500),
                    title = "Queue & Autoplay",
                    subtitle = "Persistent queue, shuffle & similar songs",
                    tokens = tokens
                ) { onOpen(AuraMusicSettingsRoute.AUDIO_QUEUE) }
                HorizontalDivider(Modifier.padding(start = 58.dp), color = tokens.divider)
                PlaybackHubRow(
                    icon = Icons.Rounded.BluetoothAudio,
                    tint = Color(0xFF5856D6),
                    title = "Playback & Output",
                    subtitle = "Bluetooth, mute, screen & app dismissal",
                    tokens = tokens
                ) { onOpen(AuraMusicSettingsRoute.AUDIO_BEHAVIOUR) }
            }
        }
        item("local_label") { AuraMusicSectionLabel("LOCAL & OFFLINE", tokens) }
        item("local_card") {
            AuraMusicSettingsCard(tokens) {
                AuraMusicValueRow("Scan local files", "Scan", tokens, scanAudio)
                if (!localOnlyMode) {
                    HorizontalDivider(color = tokens.divider)
                    AuraMusicValueRow("Download folder", "Manage", tokens, onDownloadFolder)
                    HorizontalDivider(color = tokens.divider)
                    PrefOptionSwitch(prefs, "download", "Download on like", "Queue newly liked online songs for download", tokens)
                }
            }
        }
    }
}

@Composable
private fun EqualizerSettingsPage(tokens: ThemeTokens, contentPadding: PaddingValues) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember(context) { context.playbackOptions() }
    val manager by OnlinePlaybackManagerHolder.instanceFlow.collectAsState()
    val device = manager?.deviceEq?.collectAsState()?.value ?: DeviceEqState()
    val prefix = device.prefix
    fun stillCurrent() = device.sameTarget(manager?.deviceEq?.value)
    LaunchedEffect(manager) { manager?.refreshEqOutput() }
    var correction by remember(prefix, manager) { mutableStateOf(prefs.autoEq(prefix)) }
    var eqEnabled by remember(prefix) { mutableStateOf(prefs.getBoolean(prefix + "equalizer", false)) }
    var mode by remember(prefix) { mutableStateOf(com.aman.auramusic.online.player.eqMode(prefs, prefix)) }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, contentPadding.calculateBottomPadding() + 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item("eq_device") {
            AuraMusicSettingsCard(tokens) {
                DeviceEqCard(device, tokens, create = { target -> manager?.createOutputEq(target) },
                    remove = { id -> manager?.removeOutputEq(id) })
            }
        }
        item("eq_pro") { AuraMusicSettingsCard(tokens) { AudioProCard(tokens) } }
        item("eq_signal_path") { AuraMusicSettingsCard(tokens) { SignalPathCard(manager, tokens) } }
        item("eq_correction") {
            AuraMusicSettingsCard(tokens) {
                androidx.compose.runtime.key(prefix, device.output?.key) {
                    AutoEqCard(device, correction, eqEnabled, tokens) { selected ->
                        if (manager?.selectAutoEq(device, selected) == true) correction = selected
                    }
                }
            }
        }
        item("eq_toggle") {
            AuraMusicSettingsCard(tokens) {
                AuraMusicSwitchRow(if (correction != null) "AutoEQ" else mode.replaceFirstChar { it.uppercase() } + " EQ", "Only the selected profile can play", eqEnabled, tokens) {
                    if (stillCurrent()) {
                        eqEnabled = it
                        prefs.edit().putBoolean(prefix + "equalizer", it).apply()
                    }
                }
                HorizontalDivider(color = tokens.divider)
                var bypass by remember(prefix) { mutableStateOf(prefs.getBoolean(prefix + "eq_bypass_lossless", false)) }
                AuraMusicSwitchRow("Bypass EQ on lossless", "Bypass graphic EQ, AutoEQ and Audio Pro. Keep normalization and 8D unchanged.", bypass, tokens) {
                    if (stillCurrent()) {
                        bypass = it
                        prefs.edit().putBoolean(prefix + "eq_bypass_lossless", it).apply()
                    }
                }
                if (correction == null) Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                    listOf("circular", "orbit", "sliders").forEach { key ->
                        FilterChip(selected = mode == key, onClick = {
                            if (mode != key && stillCurrent()) {
                                manager?.setEqPreview(null, device)
                                val current = com.aman.auramusic.online.player.loadEqBands(prefs, prefix).joinToString(",")
                                val saved = prefs.getString(prefix + "eq_profile_" + key, "0,0,0,0,0,0,0,0,0,0")
                                prefs.edit().putString(prefix + "eq_profile_" + mode, current)
                                    .putString(prefix + "eq_view_mode", key)
                                    .putString(prefix + "eq_bands", saved)
                                    .putBoolean(prefix + "eq_circular_view", key == "circular")
                                    .apply()
                                mode = key
                            }
                        }, label = { Text(key.replaceFirstChar { it.uppercase() }) }, shape = CircleShape)
                    }
                }
            }
        }
        if (correction == null) item("eq_panel") {
            AuraMusicSettingsCard(tokens) {
                androidx.compose.runtime.key(mode, prefix, device.output?.key) { AuraMusicEqualizerPanel(prefs, tokens, eqEnabled, mode, device) }
            }
        }
        item("eq_note") {
            Text(
                "Applies to Media3 and VLC, including local lossless tracks. Embedded video playback uses its own audio.",
                color = tokens.secondaryText,
                fontSize = 12.5.sp,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }
}

@Composable
private fun AudioQualitySettingsPage(
    tokens: ThemeTokens,
    contentPadding: PaddingValues,
    audioQualityBitrate: String,
    onAudioQualityBitrateChange: (String) -> Unit,
    skipSilenceEnabled: Boolean,
    onSkipSilenceChange: (Boolean) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember(context) { context.playbackOptions() }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, contentPadding.calculateBottomPadding() + 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item("quality_label") { AuraMusicSectionLabel("STREAMING QUALITY", tokens) }
        item("quality_card") {
            AuraMusicSettingsCard(tokens) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("96 kbps", "160 kbps", "320 kbps").forEach { option ->
                        val selected = audioQualityBitrate.contains(option.substringBefore(" "))
                        FilterChip(
                            selected = selected,
                            onClick = { onAudioQualityBitrateChange(option) },
                            label = {
                                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    Text(option, maxLines = 1, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium)
                                }
                            },
                            modifier = Modifier.weight(1f),
                            shape = CircleShape,
                            colors = androidx.compose.material3.FilterChipDefaults.filterChipColors(
                                selectedContainerColor = tokens.accent,
                                selectedLabelColor = tokens.onAccent
                            )
                        )
                    }
                }
            }
        }
        item("processing_label") { AuraMusicSectionLabel("SOUND PROCESSING", tokens) }
        item("processing_card") {
            AuraMusicSettingsCard(tokens) {
                AuraMusicSwitchRow("Skip Silence", "Shorten sustained quiet passages", skipSilenceEnabled, tokens, onSkipSilenceChange)
                HorizontalDivider(color = tokens.divider)
                PrefOptionSwitch(prefs, "normalize", "Audio normalization", "Reduce loud peaks without boosting quiet audio", tokens)
            }
        }
        item("replaygain_label") { AuraMusicSectionLabel("REPLAYGAIN", tokens) }
        item("replaygain") {
            var mode by remember { mutableStateOf(prefs.replayMode()) }
            AuraMusicSettingsCard(tokens) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                    ReplayMode.entries.forEach { option ->
                        FilterChip(selected = mode == option, onClick = {
                            mode = option
                            prefs.edit().putString(REPLAY_MODE, option.name).apply()
                        }, label = { Text(option.label) }, shape = CircleShape)
                    }
                }
                Text(when (mode) {
                    ReplayMode.OFF -> "Use loudness tags to balance playback volume. Untagged tracks stay unchanged."
                    ReplayMode.TRACK -> "Balance each song using its track gain tag. Untagged songs stay unchanged."
                    ReplayMode.ALBUM -> "Keep volume differences within an album. Uses track gain when album gain is missing."
                }, color = tokens.secondaryText, fontSize = 13.sp, modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp))
                if (mode != ReplayMode.OFF) {
                    HorizontalDivider(color = tokens.divider)
                    PrefOptionSlider(prefs, REPLAY_TRIM, "Gain adjustment", 0, -12..12, " dB", tokens)
                    PrefOptionSwitch(prefs, REPLAY_PROTECT, "Prevent clipping", "Limit boosts using peak tags. No boost without a valid peak.", tokens, default = true)
                }
            }
        }
        item("spatial_label") { AuraMusicSectionLabel("8D SPATIAL AUDIO", tokens) }
        item("spatial_card") {
            AuraMusicSettingsCard(tokens) {
                val rotate = PrefOptionSwitch(prefs, "rotate", "8D audio", "Rotate stereo sound between left and right", tokens)
                HorizontalDivider(color = tokens.divider)
                val auto = PrefOptionSwitch(prefs, "auto8", "Automatic 8D", "Also enable with headphones connected", tokens)
                if (rotate || auto) {
                    HorizontalDivider(color = tokens.divider)
                    PrefOptionSlider(prefs, "depth", "Rotation depth", 65, 5..100, "%", tokens)
                    PrefOptionSlider(prefs, "frequency", "Rotation speed", 10, 1..50, " Hz", tokens)
                }
            }
        }
        item("engine_note") {
            Text(
                "Streaming quality applies to supported online sources. Sound processing works on Media3 and VLC. Embedded video uses its own audio.",
                color = tokens.secondaryText,
                fontSize = 12.5.sp,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }
}

@Composable
private fun AudioTransitionsSettingsPage(
    tokens: ThemeTokens,
    contentPadding: PaddingValues,
    crossfadeEnabled: Boolean,
    onCrossfadeChange: (Boolean) -> Unit,
    gaplessEnabled: Boolean,
    onGaplessChange: (Boolean) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember(context) { context.playbackOptions() }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, contentPadding.calculateBottomPadding() + 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item("fade_label") { AuraMusicSectionLabel("CROSSFADE", tokens) }
        item("fade_card") {
            AuraMusicSettingsCard(tokens) {
                AuraMusicSwitchRow("Track fades", "Fade out and in on supported Media3 tracks", crossfadeEnabled, tokens, onCrossfadeChange)
                if (crossfadeEnabled) {
                    HorizontalDivider(color = tokens.divider)
                    PrefOptionSlider(prefs, "fade", "Fade duration", 2, 1..12, " s", tokens)
                }
            }
        }
        item("gapless_label") { AuraMusicSectionLabel("GAPLESS", tokens) }
        item("gapless_card") {
            AuraMusicSettingsCard(tokens) {
                AuraMusicSwitchRow("Gapless Playback", "Preload the next supported stream", gaplessEnabled, tokens, onGaplessChange)
            }
        }
    }
}

@Composable
private fun AudioQueueSettingsPage(
    tokens: ThemeTokens,
    contentPadding: PaddingValues,
    localOnlyMode: Boolean
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember(context) { context.playbackOptions() }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, contentPadding.calculateBottomPadding() + 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item("queue_label") { AuraMusicSectionLabel("QUEUE", tokens) }
        item("queue_card") {
            AuraMusicSettingsCard(tokens) {
                PrefOptionSwitch(prefs, "persistent", "Persistent queue", "Restore the last queue when reopening Aura", tokens, true)
                HorizontalDivider(color = tokens.divider)
                PrefOptionSwitch(prefs, "remember", "Remember shuffle and repeat", "Keep playback modes across restarts", tokens)
                HorizontalDivider(color = tokens.divider)
                PrefOptionSwitch(prefs, "keepShuffle", "Keep shuffle across queues", "Continue shuffling when choosing another playlist", tokens, true)
                if (!localOnlyMode) {
                    HorizontalDivider(color = tokens.divider)
                    PrefOptionSwitch(prefs, "searchSingle", "Play only the selected search result", "Start a single-song queue from Search", tokens)
                }
                HorizontalDivider(color = tokens.divider)
                PrefOptionSwitch(prefs, "ask", "Confirm queue replacement", "Ask before replacing a multi-song queue", tokens)
                HorizontalDivider(color = tokens.divider)
                PrefOptionSwitch(prefs, "skip", "Skip on error", "Try the next song if playback fails", tokens)
            }
        }
        if (!localOnlyMode) {
            item("autoplay_label") { AuraMusicSectionLabel("AUTOPLAY", tokens) }
            item("autoplay_card") {
                AuraMusicSettingsCard(tokens) {
                    val more = PrefOptionSwitch(prefs, "more", "Autoplay similar songs", "Add more songs by the artist near the end of a queue", tokens)
                    if (more) {
                        HorizontalDivider(color = tokens.divider)
                        PrefOptionSwitch(prefs, "noRepeatMore", "Respect repeat all", "Keep the original queue when repeating", tokens, true)
                    }
                }
            }
        }
    }
}

@Composable
private fun AudioBehaviourSettingsPage(tokens: ThemeTokens, contentPadding: PaddingValues) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember(context) { context.playbackOptions() }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, contentPadding.calculateBottomPadding() + 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item("match_label") { AuraMusicSectionLabel("SMART MATCH", tokens) }
        item("match_card") {
            AuraMusicSettingsCard(tokens) {
                val enabled = PrefOptionSwitch(prefs, com.aman.auramusic.online.player.SMART_MATCH,
                    "Prefer local copies", "After Aura downloads, try a matching library file before streaming. Applies to the next song you play.", tokens)
                if (enabled) {
                    HorizontalDivider(color = tokens.divider)
                    PrefOptionSwitch(prefs, com.aman.auramusic.online.player.SMART_LOSSLESS,
                        "Prefer lossless", "Choose a matching FLAC, ALAC or other lossless copy first.", tokens, true)
                    Text("Checks title, artist, version and duration. Hidden folders are excluded. If a file is unavailable, Aura can stream the original song.",
                        color = tokens.secondaryText, fontSize = 13.sp, modifier = Modifier.padding(16.dp))
                }
            }
        }
        item("output_label") { AuraMusicSectionLabel("OUTPUT & BLUETOOTH", tokens) }
        item("output_card") {
            val ctx = androidx.compose.ui.platform.LocalContext.current
            var btMode by remember {
                mutableStateOf(
                    com.aman.auramusic.playback.BluetoothMediaButtonMode.fromKey(
                        prefs.getString(com.aman.auramusic.playback.BluetoothMediaButtonMode.PREF_KEY, null)
                    )
                )
            }
            var sleepFade by remember { mutableStateOf(com.aman.auramusic.playback.SleepTimerController.isFadeEnabled(ctx)) }
            AuraMusicSettingsCard(tokens) {
                PrefOptionSwitch(prefs, "bluetooth", "Resume on Bluetooth", "Resume a paused track when Bluetooth audio connects", tokens)
                HorizontalDivider(color = tokens.divider)
                PrefOptionSwitch(prefs, "mute", "Pause when muted", "Pause when media volume reaches zero", tokens)
                HorizontalDivider(color = tokens.divider)
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Headset & Bluetooth buttons", color = tokens.primaryText, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Text(btMode.description, color = tokens.secondaryText, fontSize = 12.5.sp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        com.aman.auramusic.playback.BluetoothMediaButtonMode.entries.forEach { option ->
                            val selected = btMode == option
                            androidx.compose.material3.FilterChip(
                                selected = selected,
                                onClick = {
                                    btMode = option
                                    prefs.edit().putString(com.aman.auramusic.playback.BluetoothMediaButtonMode.PREF_KEY, option.key).apply()
                                },
                                label = { Text(option.label, maxLines = 1, fontSize = 12.sp) },
                                modifier = Modifier.weight(1f),
                                shape = CircleShape,
                                colors = androidx.compose.material3.FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = tokens.accent,
                                    selectedLabelColor = tokens.onAccent
                                )
                            )
                        }
                    }
                }
                HorizontalDivider(color = tokens.divider)
                AuraMusicSwitchRow("Sleep timer fade-out", "10-second fade on local VLC playback", sleepFade, tokens) { enabled ->
                    sleepFade = enabled
                    com.aman.auramusic.playback.SleepTimerController.setFadeEnabled(ctx, enabled)
                }
            }
        }
        item("display_label") { AuraMusicSectionLabel("PLAYER BEHAVIOUR", tokens) }
        item("display_card") {
            AuraMusicSettingsCard(tokens) {
                PrefOptionSwitch(prefs, "screen", "Keep screen on", "While the full player is open", tokens)
                HorizontalDivider(color = tokens.divider)
                PrefOptionSwitch(prefs, "total", "Show total duration", "Use total time in the Apple Music player instead of remaining time", tokens)
                HorizontalDivider(color = tokens.divider)
                PrefOptionSwitch(prefs, "stop", "Stop on app dismissal", "Stop music when removing Aura from Recents", tokens, true)
            }
        }
    }
}

@Composable
private fun CollectionDesignPage(padding: PaddingValues, previewArtwork: String) {
    val tokens = ThemeProvider.tokens
    val studio = LocalPlayerStudio.current
    val dynamicBg = studio.flag("c.dynamicBg", true)
    val fullBleed = studio.flag("c.fullBleed", true)
    val showSubtitle = studio.flag("c.showSubtitle", true)
    val showMetadata = studio.flag("c.showMetadata", true)
    val showSearch = studio.flag("c.showSearch", true)
    val showShuffle = studio.flag("c.showShuffle", true)
    val showSave = studio.flag("c.showSave", true)
    val showMore = studio.flag("c.showMore", true)
    val showTrackArt = studio.flag("c.showTrackArt", true)
    val showTrackNumbers = studio.flag("c.showTrackNumbers", false)
    val previewPalette = com.aman.auramusic.ui.themes.applemusic.rememberAppleMusicAlbumPagePalette(
        previewArtwork.ifBlank { null },
        dynamicBackground = dynamicBg
    )

    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 10.dp)
                .height(if (fullBleed) 232.dp else 218.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(previewPalette.background)
                .border(0.6.dp, tokens.cardBorder, RoundedCornerShape(22.dp))
        ) {
            if (fullBleed) {
                EmptyArtworkPlaceholder(Modifier.fillMaxSize(), previewArtwork.ifBlank { null }, 0.dp)
                Box(
                    Modifier.fillMaxSize().background(
                        androidx.compose.ui.graphics.Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.22f),
                            0.45f to previewPalette.background.copy(alpha = 0.45f),
                            0.72f to previewPalette.background.copy(alpha = 0.94f),
                            1f to previewPalette.background
                        )
                    )
                )
            }
            if (showMore) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("•••", color = previewPalette.onBackground, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom
            ) {
                if (!fullBleed) {
                    EmptyArtworkPlaceholder(
                        Modifier.size(62.dp),
                        previewArtwork.ifBlank { null },
                        10.dp
                    )
                    Spacer(Modifier.height(6.dp))
                }
                Text("Album Title", color = previewPalette.onBackground, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                if (showSubtitle) Text("Artist Name", color = previewPalette.accent, fontSize = 12.sp)
                if (showMetadata) Text("Album · 12 tracks · 42 min", color = previewPalette.onBackgroundVariant, fontSize = 10.5.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (showShuffle) Box(Modifier.size(24.dp).clip(CircleShape).background(previewPalette.onBackground.copy(alpha = 0.14f)))
                    Box(Modifier.width(74.dp).height(24.dp).clip(CircleShape).background(previewPalette.onBackground))
                    if (showSave) Box(Modifier.size(24.dp).clip(CircleShape).background(previewPalette.onBackground.copy(alpha = 0.14f)))
                }
                if (showSearch) {
                    Spacer(Modifier.height(7.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(22.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(previewPalette.onBackground.copy(alpha = 0.08f))
                            .padding(horizontal = 8.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text("Filter tracks", color = previewPalette.onBackgroundVariant.copy(alpha = 0.7f), fontSize = 9.5.sp)
                    }
                }
                Spacer(Modifier.height(6.dp))
                listOf("Midnight Echoes", "Velvet Horizon").forEachIndexed { idx, trackTitle ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (showTrackNumbers) {
                            Text("${idx + 1}", color = previewPalette.onBackgroundVariant, fontSize = 10.sp, modifier = Modifier.width(12.dp))
                        }
                        if (showTrackArt) {
                            EmptyArtworkPlaceholder(Modifier.size(20.dp), previewArtwork.ifBlank { null }, 4.dp, iconSize = 10.dp)
                        }
                        Text(
                            trackTitle,
                            color = previewPalette.onBackground,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, padding.calculateBottomPadding() + 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
        item("hdr_style") { AuraMusicSectionLabel("HEADER & BACKGROUND", tokens) }
        item("card_style") {
            AuraMusicSettingsCard(tokens) {
                AuraMusicSwitchRow(
                    title = "Dynamic background color",
                    subtitle = "Tint album and playlist pages from cover artwork",
                    checked = dynamicBg,
                    tokens = tokens
                ) { studio.setFlag("c.dynamicBg", it) }
                HorizontalDivider(color = tokens.divider)
                AuraMusicSwitchRow(
                    title = "Full-bleed artwork",
                    subtitle = if (fullBleed) "Edge-to-edge hero artwork fading into the page" else "Centered rounded artwork card",
                    checked = fullBleed,
                    tokens = tokens
                ) { studio.setFlag("c.fullBleed", it) }
            }
        }
        item("hdr_components") { AuraMusicSectionLabel("VISIBLE COMPONENTS", tokens) }
        item("card_components") {
            AuraMusicSettingsCard(tokens) {
                AuraMusicSwitchRow("Show artist / subtitle", "Display the line under the title", showSubtitle, tokens) { studio.setFlag("c.showSubtitle", it) }
                HorizontalDivider(color = tokens.divider)
                AuraMusicSwitchRow("Show metadata", "Display type, track count, and total duration", showMetadata, tokens) { studio.setFlag("c.showMetadata", it) }
                HorizontalDivider(color = tokens.divider)
                AuraMusicSwitchRow("Show filter bar", "Filter tracks inside larger playlists and albums", showSearch, tokens) { studio.setFlag("c.showSearch", it) }
                HorizontalDivider(color = tokens.divider)
                AuraMusicSwitchRow("Show shuffle button", "Display the shuffle circle next to Play", showShuffle, tokens) { studio.setFlag("c.showShuffle", it) }
                HorizontalDivider(color = tokens.divider)
                AuraMusicSwitchRow("Show add / save button", "Allow saving to Library from the header", showSave, tokens) { studio.setFlag("c.showSave", it) }
                HorizontalDivider(color = tokens.divider)
                AuraMusicSwitchRow("Show more button", "Display the options button on headers and tracks", showMore, tokens) { studio.setFlag("c.showMore", it) }
            }
        }
        item("hdr_tracks") { AuraMusicSectionLabel("TRACK LIST", tokens) }
        item("card_tracks") {
            AuraMusicSettingsCard(tokens) {
                AuraMusicSwitchRow("Show track artwork", "Display square cover thumbnails on track rows", showTrackArt, tokens) { studio.setFlag("c.showTrackArt", it) }
                HorizontalDivider(color = tokens.divider)
                AuraMusicSwitchRow("Show track numbers", "Display index numbers beside each track", showTrackNumbers, tokens) { studio.setFlag("c.showTrackNumbers", it) }
            }
        }
        item("reset") {
            TextButton(onClick = {
                studio.setFlag("c.dynamicBg", true)
                studio.setFlag("c.fullBleed", true)
                studio.setFlag("c.showSubtitle", true)
                studio.setFlag("c.showMetadata", true)
                studio.setFlag("c.showSearch", true)
                studio.setFlag("c.showShuffle", true)
                studio.setFlag("c.showSave", true)
                studio.setFlag("c.showMore", true)
                studio.setFlag("c.showTrackArt", true)
                studio.setFlag("c.showTrackNumbers", false)
            }) {
                Text("Reset playlist & album layout", color = tokens.accent)
            }
        }
        }
    }
}

internal data class AuraMusicEqPreset(
    val name: String,
    val bands: List<Int>,
    val orbitLayout: OrbitLayout? = null,
    val preampDb: Float? = null
)

private val EqBandLabels = listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")

private val AuraMusicEqPresets = listOf(
    AuraMusicEqPreset("Flat", listOf(0, 0, 0, 0, 0, 0, 0, 0, 0, 0)),
    AuraMusicEqPreset("Bass Boost", listOf(6, 5, 4, 2, 0, 0, 0, 1, 1, 1)),
    AuraMusicEqPreset("Vocal", listOf(-2, -2, -1, 1, 3, 4, 4, 2, 1, 0)),
    AuraMusicEqPreset("Acoustic", listOf(3, 3, 2, 1, 0, 1, 2, 3, 2, 1)),
    AuraMusicEqPreset("Pop", listOf(-1, 1, 3, 3, 1, 0, 1, 2, 3, 3)),
    AuraMusicEqPreset("Electronic", listOf(5, 4, 2, 0, -1, 0, 1, 3, 4, 5)),
    AuraMusicEqPreset("Rock", listOf(4, 3, 2, -1, -2, 0, 2, 3, 4, 4)),
    AuraMusicEqPreset("Jazz", listOf(2, 2, 1, 0, -1, 1, 2, 3, 2, 1)),
    AuraMusicEqPreset("Classical", listOf(3, 2, 1, 0, -1, -1, 0, 2, 3, 3)),
    AuraMusicEqPreset("Hip Hop", listOf(5, 5, 3, 0, -1, 1, 2, 1, 2, 3)),
    AuraMusicEqPreset("Warm", listOf(2, 3, 3, 2, 1, 0, -1, -1, -2, -2)),
    AuraMusicEqPreset("Podcast", listOf(-6, -4, -2, -1, 1, 3, 4, 2, 0, -2)),
    AuraMusicEqPreset("Metal", listOf(3, 4, 2, -1, -2, 1, 3, 4, 3, 2)),
    AuraMusicEqPreset("Late Night", listOf(3, 2, 1, 0, -1, -2, -2, -3, -3, -4))
)

internal fun encodeCustomEqPresets(list: List<AuraMusicEqPreset>): String {
    val enc = java.util.Base64.getUrlEncoder().withoutPadding()
    return list.joinToString(";") { preset ->
        val clampedBands = List(EqBandLabels.size) { i -> preset.bands.getOrElse(i) { 0 }.coerceIn(-12, 12) }
        val nameB64 = enc.encodeToString(preset.name.trim().toByteArray(Charsets.UTF_8))
        val preampToken = preset.preampDb?.takeIf(Float::isFinite)?.coerceIn(-12f, 0f)?.toString().orEmpty()
        val layoutToken = preset.orbitLayout?.let { enc.encodeToString(it.encoded().toByteArray(Charsets.UTF_8)) }.orEmpty()
        "v2|$nameB64|${clampedBands.joinToString(",")}|$preampToken|$layoutToken"
    }
}

internal fun decodeCustomEqPresets(raw: String?): List<AuraMusicEqPreset> {
    if (raw.isNullOrBlank()) return emptyList()
    val dec = java.util.Base64.getUrlDecoder()
    return raw.split(";").mapNotNull { entry ->
        if (entry.isBlank()) return@mapNotNull null
        if (entry.startsWith("v2|")) {
            val parts = entry.split("|")
            if (parts.size != 5) return@mapNotNull null
            val name = runCatching { String(dec.decode(parts[1]), Charsets.UTF_8).trim() }.getOrNull()
                ?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val bandTokens = parts[2].split(",")
            if (bandTokens.size != EqBandLabels.size) return@mapNotNull null
            val nums = bandTokens.map { it.toIntOrNull()?.coerceIn(-12, 12) ?: return@mapNotNull null }
            val preamp = if (parts[3].isBlank()) null else {
                parts[3].toFloatOrNull()?.takeIf(Float::isFinite)?.coerceIn(-12f, 0f) ?: return@mapNotNull null
            }
            val layout = if (parts[4].isBlank()) null else {
                val decoded = runCatching { String(dec.decode(parts[4]), Charsets.UTF_8) }.getOrNull() ?: return@mapNotNull null
                OrbitLayout.decode(decoded) ?: return@mapNotNull null
            }
            AuraMusicEqPreset(name, nums, layout, preamp)
        } else {
            val sep = entry.indexOf('=')
            if (sep <= 0) return@mapNotNull null
            val name = entry.substring(0, sep).trim()
            val bandTokens = entry.substring(sep + 1).split(",")
            if (name.isBlank() || bandTokens.size != EqBandLabels.size) return@mapNotNull null
            val nums = bandTokens.map { it.toIntOrNull()?.coerceIn(-12, 12) ?: return@mapNotNull null }
            AuraMusicEqPreset(name, nums)
        }
    }
}

private fun loadCustomEqPresets(prefs: android.content.SharedPreferences): List<AuraMusicEqPreset> =
    decodeCustomEqPresets(prefs.getString("eq_custom_presets", null))

private fun saveCustomEqPresets(prefs: android.content.SharedPreferences, list: List<AuraMusicEqPreset>) {
    prefs.edit().putString("eq_custom_presets", encodeCustomEqPresets(list)).apply()
}

internal fun sliderBandDraft(
    current: List<Int>,
    index: Int,
    y: Float,
    height: Float
): List<Int> {
    if (index !in current.indices) return current
    val norm = (1f - (y / height.coerceAtLeast(1f))).coerceIn(0f, 1f)
    val db = (norm * 24f - 12f).toInt().coerceIn(-12, 12)
    return if (current[index] == db) current else current.toMutableList().also { it[index] = db }
}

@Composable
private fun AuraMusicEqualizerPanel(
    prefs: android.content.SharedPreferences,
    tokens: com.aman.auramusic.ui.theme.engine.ThemeTokens,
    enabled: Boolean,
    eqMode: String,
    device: DeviceEqState
) {
    val prefix = device.prefix
    val playbackManager by com.aman.auramusic.online.player.OnlinePlaybackManagerHolder.instanceFlow.collectAsState()
    val latestManager by androidx.compose.runtime.rememberUpdatedState(playbackManager)
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    var bands by remember { mutableStateOf(com.aman.auramusic.online.player.loadEqBands(prefs, prefix)) }
    var draftBands by remember(bands) { mutableStateOf(bands) }
    var customPresets by remember { mutableStateOf(loadCustomEqPresets(prefs)) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var presetName by remember { mutableStateOf("") }
    var orbitReset by remember { mutableStateOf(0) }
    var orbitLayout by remember {
        mutableStateOf(OrbitLayout.decode(prefs.getString(prefix + "orbit_layout", null)) ?: OrbitLayout())
    }
    var pointCount by remember {
        mutableStateOf(prefs.getInt(prefix + "eq_circle_points", 7).takeIf { it in CircularEqPointCounts } ?: 7)
    }

    fun setPreview(next: List<Int>, headroom: Float = 0f) {
        if (!enabled) return
        latestManager?.setEqPreview(com.aman.auramusic.online.player.EqPreviewState(next, headroom), device)
    }

    fun clearPreview() {
        latestManager?.setEqPreview(null, device)
    }

    LaunchedEffect(enabled) {
        if (!enabled) {
            draftBands = bands
            clearPreview()
        }
    }

    DisposableEffect(eqMode, playbackManager) {
        onDispose {
            playbackManager?.setEqPreview(null, device)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP) {
                draftBands = bands
                latestManager?.setEqPreview(null, device)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    fun saveBands(next: List<Int>, headroom: Float = 0f, nextOrbitLayout: OrbitLayout? = null) {
        if (!device.sameTarget(latestManager?.deviceEq?.value)) return
        val clamped = next.map { it.coerceIn(-12, 12) }
        val safeHeadroom = if (headroom.isFinite()) headroom.coerceIn(-12f, 0f) else 0f
        bands = clamped
        draftBands = clamped
        val bassAvg = (clamped[0] + clamped[1] + clamped[2]) / 3
        val midAvg = (clamped[4] + clamped[5]) / 2
        val trebAvg = (clamped[7] + clamped[8] + clamped[9]) / 3
        val editor = prefs.edit()
            .putString(prefix + "eq_bands", clamped.joinToString(","))
            .putString(prefix + "eq_profile_" + eqMode, clamped.joinToString(","))
            .putFloat(prefix + "eq_preamp_" + eqMode, safeHeadroom)
            .putInt(prefix + "bass", bassAvg)
            .putInt(prefix + "middle", midAvg)
            .putInt(prefix + "treble", trebAvg)
        if (nextOrbitLayout != null) {
            editor.putString(prefix + "orbit_layout", nextOrbitLayout.encoded())
        }
        editor.apply()
        clearPreview()
    }

    if (showSaveDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Save EQ preset") },
            text = {
                androidx.compose.material3.OutlinedTextField(
                    value = presetName,
                    onValueChange = { presetName = it.take(20) },
                    singleLine = true,
                    placeholder = { Text("Preset name") }
                )
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    val clean = presetName.trim()
                    if (clean.isNotBlank()) {
                        val savedLayout = if (eqMode == "orbit") orbitLayout else null
                        val savedPreamp = savedLayout?.let { OrbitEqMath.shape(it.puck, it.poleAngles).preampDb }
                        val updated = customPresets.filterNot { it.name.equals(clean, true) } +
                            AuraMusicEqPreset(clean, bands, savedLayout, savedPreamp)
                        customPresets = updated
                        saveCustomEqPresets(prefs, updated)
                    }
                    presetName = ""
                    showSaveDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showSaveDialog = false }) { Text("Cancel") }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Frequency response", color = tokens.secondaryText, fontSize = 13.sp)
            Box(Modifier.height(48.dp)) {
                if (draftBands.any { it != 0 } || eqMode == "orbit")
                androidx.compose.material3.TextButton(
                    onClick = {
                        if (eqMode == "orbit") {
                            val reset = OrbitLayout()
                            orbitLayout = reset
                            orbitReset++
                            saveBands(List(EqBandLabels.size) { 0 }, 0f, reset)
                        } else {
                            saveBands(List(EqBandLabels.size) { 0 })
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text("Flat", color = tokens.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        if (eqMode == "orbit") {
            androidx.compose.runtime.key(orbitReset) { OrbitEqualizerControl(
                initialLayout = orbitLayout,
                enabled = enabled,
                tokens = tokens,
                onApply = { nextBands, nextLayout ->
                    orbitLayout = nextLayout
                    val preamp = OrbitEqMath.shape(nextLayout.puck, nextLayout.poleAngles).preampDb
                    saveBands(nextBands, preamp, nextLayout)
                },
                onPreview = { nextBands, nextPreamp ->
                    draftBands = nextBands
                    setPreview(nextBands, nextPreamp)
                },
                onClearPreview = {
                    draftBands = bands
                    clearPreview()
                },
                onAuditionFlat = { flat ->
                    if (flat) {
                        latestManager?.setEqPreview(com.aman.auramusic.online.player.FLAT_EQ_PREVIEW, device)
                    } else {
                        clearPreview()
                    }
                },
                onSavePreset = { nextBands, nextLayout ->
                    val existingNames = customPresets.map { it.name.lowercase() }.toSet()
                    var name = "Orbit"
                    var n = 2
                    while (name.lowercase() in existingNames) {
                        name = "Orbit $n"
                        n++
                    }
                    val preamp = OrbitEqMath.shape(nextLayout.puck, nextLayout.poleAngles).preampDb
                    val updated = customPresets + AuraMusicEqPreset(name, nextBands, nextLayout, preamp)
                    customPresets = updated
                    saveCustomEqPresets(prefs, updated)
                    orbitLayout = nextLayout
                    saveBands(nextBands, preamp, nextLayout)
                }
            ) }
        } else if (eqMode == "circular") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Points", color = tokens.secondaryText, fontSize = 12.5.sp, modifier = Modifier.padding(end = 2.dp))
                CircularEqPointCounts.forEach { count ->
                    val selected = pointCount == count
                    FilterChip(
                        selected = selected,
                        onClick = {
                            if (device.sameTarget(latestManager?.deviceEq?.value)) {
                                pointCount = count
                                prefs.edit().putInt(prefix + "eq_circle_points", count).apply()
                            }
                        },
                        label = { Text("$count") },
                        shape = CircleShape,
                        colors = androidx.compose.material3.FilterChipDefaults.filterChipColors(
                            selectedContainerColor = tokens.accent.copy(alpha = 0.2f),
                            selectedLabelColor = tokens.accent
                        )
                    )
                }
            }
            val bandIndices = remember(pointCount) { circularEqBandIndices(pointCount) }
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularEqControl(
                    bands = draftBands,
                    labels = EqBandLabels,
                    pointCount = pointCount,
                    enabled = enabled,
                    tokens = tokens,
                    onPointChange = { pointIdx, db ->
                        val next = applyCircularEqPoint(draftBands, bandIndices, pointIdx, db)
                        draftBands = next
                        setPreview(next, 0f)
                    },
                    onCommit = { saveBands(draftBands, 0f) },
                    onCancel = {
                        draftBands = bands
                        clearPreview()
                    }
                )
            }
        } else {
            androidx.compose.foundation.Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(98.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(tokens.divider.copy(alpha = 0.25f))
                    .padding(horizontal = 12.dp, vertical = 12.dp)
            ) {
                val midY = size.height / 2f
                drawLine(
                    color = tokens.secondaryText.copy(alpha = 0.28f),
                    start = androidx.compose.ui.geometry.Offset(0f, midY),
                    end = androidx.compose.ui.geometry.Offset(size.width, midY),
                    strokeWidth = 1.5f
                )
                fun yFor(db: Int): Float = (midY - (db / 12f) * (size.height * 0.44f)).coerceIn(4f, size.height - 4f)
                val pts = draftBands.mapIndexed { i, db ->
                    val x = if (draftBands.size > 1) i.toFloat() / (draftBands.size - 1) * size.width else size.width / 2f
                    androidx.compose.ui.geometry.Offset(x, yFor(db))
                }
                val path = androidx.compose.ui.graphics.Path().apply {
                    if (pts.isNotEmpty()) {
                        moveTo(pts.first().x, pts.first().y)
                        for (i in 1 until pts.size) {
                            val prev = pts[i - 1]
                            val curr = pts[i]
                            val cx = (prev.x + curr.x) / 2f
                            cubicTo(cx, prev.y, cx, curr.y, curr.x, curr.y)
                        }
                    }
                }
                val fill = androidx.compose.ui.graphics.Path().apply {
                    addPath(path)
                    lineTo(size.width, size.height)
                    lineTo(0f, size.height)
                    close()
                }
                drawPath(
                    path = fill,
                    brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                        listOf(tokens.accent.copy(alpha = 0.30f), Color.Transparent)
                    )
                )
                drawPath(
                    path = path,
                    color = tokens.accent.copy(alpha = if (enabled) 1f else 0.45f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                        width = 3.5f,
                        cap = androidx.compose.ui.graphics.StrokeCap.Round
                    )
                )
                pts.forEach { pt ->
                    drawCircle(color = tokens.accent, radius = 5f, center = pt)
                    drawCircle(color = Color.White, radius = 2.2f, center = pt)
                }
            }
            val latestDraftBands by androidx.compose.runtime.rememberUpdatedState(draftBands)
            val latestSavedBands by androidx.compose.runtime.rememberUpdatedState(bands)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                draftBands.forEachIndexed { idx, value ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.width(38.dp)
                    ) {
                        Text(
                            text = if (value > 0) "+$value" else "$value",
                            color = tokens.accent,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                        androidx.compose.foundation.Canvas(
                            modifier = Modifier
                                .width(28.dp)
                                .height(118.dp)
                                .pointerInput(idx, enabled) {
                                    if (!enabled) return@pointerInput
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        down.consume()
                                        var activeDraft = sliderBandDraft(latestDraftBands, idx, down.position.y, size.height.toFloat())
                                        draftBands = activeDraft
                                        setPreview(activeDraft, 0f)
                                        var cancelled = false
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val change = event.changes.firstOrNull { it.id == down.id }
                                            if (change == null) {
                                                cancelled = true
                                                break
                                            }
                                            if (!change.pressed) {
                                                if (change.isConsumed) cancelled = true else change.consume()
                                                break
                                            }
                                            change.consume()
                                            activeDraft = sliderBandDraft(activeDraft, idx, change.position.y, size.height.toFloat())
                                            draftBands = activeDraft
                                            setPreview(activeDraft, 0f)
                                        }
                                        if (cancelled) {
                                            draftBands = latestSavedBands
                                            clearPreview()
                                        } else {
                                            saveBands(activeDraft, 0f)
                                        }
                                    }
                                }
                        ) {
                            val cx = size.width / 2f
                            val pad = 8.dp.toPx()
                            val usable = (size.height - pad * 2f).coerceAtLeast(1f)
                            val midY = pad + usable / 2f
                            val norm = ((value + 12f) / 24f).coerceIn(0f, 1f)
                            val thumbY = pad + (1f - norm) * usable
                            drawLine(
                                color = tokens.secondaryText.copy(alpha = 0.25f),
                                start = androidx.compose.ui.geometry.Offset(cx, pad),
                                end = androidx.compose.ui.geometry.Offset(cx, size.height - pad),
                                strokeWidth = 4.dp.toPx(),
                                cap = androidx.compose.ui.graphics.StrokeCap.Round
                            )
                            drawLine(
                                color = tokens.accent.copy(alpha = if (enabled) 1f else 0.45f),
                                start = androidx.compose.ui.geometry.Offset(cx, midY),
                                end = androidx.compose.ui.geometry.Offset(cx, thumbY),
                                strokeWidth = 4.dp.toPx(),
                                cap = androidx.compose.ui.graphics.StrokeCap.Round
                            )
                            drawCircle(color = tokens.accent.copy(alpha = 0.24f), radius = 10.dp.toPx(), center = androidx.compose.ui.geometry.Offset(cx, thumbY))
                            drawCircle(color = Color.White, radius = 6.5.dp.toPx(), center = androidx.compose.ui.geometry.Offset(cx, thumbY))
                            drawCircle(color = tokens.accent, radius = 3.dp.toPx(), center = androidx.compose.ui.geometry.Offset(cx, thumbY))
                        }
                        Text(
                            text = EqBandLabels[idx],
                            color = tokens.secondaryText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            (AuraMusicEqPresets + customPresets).forEach { preset ->
                val active = bands == preset.bands && (preset.orbitLayout == null || eqMode != "orbit" || orbitLayout == preset.orbitLayout)
                FilterChip(
                    selected = active,
                    onClick = {
                        if (eqMode == "orbit") {
                            if (preset.orbitLayout != null) {
                                orbitLayout = preset.orbitLayout
                                orbitReset++
                                val preamp = preset.preampDb ?: OrbitEqMath.shape(preset.orbitLayout.puck, preset.orbitLayout.poleAngles).preampDb
                                saveBands(preset.bands, preamp, preset.orbitLayout)
                            } else if (preset.bands.all { it == 0 }) {
                                val reset = OrbitLayout()
                                orbitLayout = reset
                                orbitReset++
                                saveBands(preset.bands, 0f, reset)
                            } else {
                                saveBands(preset.bands, preset.preampDb ?: 0f)
                            }
                        } else {
                            saveBands(preset.bands, preset.preampDb ?: 0f)
                        }
                    },
                    label = { Text(preset.name, maxLines = 1) },
                    shape = CircleShape,
                    colors = androidx.compose.material3.FilterChipDefaults.filterChipColors(
                        selectedContainerColor = tokens.accent,
                        selectedLabelColor = tokens.onAccent
                    )
                )
            }
            FilterChip(
                selected = false,
                onClick = { showSaveDialog = true },
                label = { Text("+ Save") },
                shape = CircleShape
            )
        }
        if (customPresets.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                androidx.compose.material3.TextButton(onClick = {
                    val activeCustom = customPresets.firstOrNull { it.bands == bands }
                    val updated = if (activeCustom != null) customPresets - activeCustom else customPresets.dropLast(1)
                    customPresets = updated
                    saveCustomEqPresets(prefs, updated)
                }) {
                    Text("Remove custom preset", color = tokens.secondaryText, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun AccountSettingsPage(
    tokens: ThemeTokens,
    contentPadding: PaddingValues,
    authState: AuraAuthState,
    localOnlyMode: Boolean,
    likedCount: Int,
    libraryCount: Int,
    downloadedCount: Int,
    historyCount: Int,
    onContinueWithGoogle: () -> Unit,
    onSwitchAccount: () -> Unit,
    onSignOut: () -> Unit,
    onConnectYouTube: () -> Unit,
    onDisconnectYouTube: () -> Unit,
    onOpenSpotify: () -> Unit,
    onAppleImport: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenDownloads: () -> Unit
) {
    val signedIn = authState.displayName.isNotBlank() || authState.email.isNotBlank()
    val ytConnected = authState.youtubeAccessToken.isNotBlank()
    val spotifyFeed by com.aman.auramusic.spotify.SpotifyAccount.feed.collectAsState()
    val dangerColor = androidx.compose.material3.MaterialTheme.colorScheme.error
    val successColor = if (tokens.isDark) Color(0xFF30D158) else Color(0xFF116932)
    var confirmSignOut by remember { mutableStateOf(false) }
    var confirmYtDisconnect by remember { mutableStateOf(false) }

    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            containerColor = tokens.dialogBackground,
            titleContentColor = tokens.primaryText,
            textContentColor = tokens.secondaryText,
            title = { Text("Sign out?") },
            text = { Text("You can sign back in anytime. Local songs and downloads stay on your device.") },
            confirmButton = {
                TextButton(onClick = { confirmSignOut = false; onSignOut() }) {
                    Text("Sign out", color = dangerColor, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmSignOut = false }) { Text("Cancel", color = tokens.secondaryText) }
            }
        )
    }
    if (confirmYtDisconnect) {
        AlertDialog(
            onDismissRequest = { confirmYtDisconnect = false },
            containerColor = tokens.dialogBackground,
            titleContentColor = tokens.primaryText,
            textContentColor = tokens.secondaryText,
            title = { Text("Disconnect YouTube Music?") },
            text = { Text("Account sync will stop until you reconnect YouTube Music.") },
            confirmButton = {
                TextButton(onClick = { confirmYtDisconnect = false; onDisconnectYouTube() }) {
                    Text("Disconnect", color = dangerColor, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmYtDisconnect = false }) { Text("Cancel", color = tokens.secondaryText) }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, contentPadding.calculateBottomPadding() + 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item("account_hero") {
            AuraMusicSettingsCard(tokens) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        val avatarMod = Modifier.size(58.dp).clip(CircleShape)
                        if (authState.photoUrl.isNotBlank()) {
                            coil.compose.AsyncImage(authState.photoUrl, null, avatarMod, contentScale = ContentScale.Crop)
                        } else {
                            Box(avatarMod.background(tokens.accent.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Person, null, Modifier.size(30.dp), tint = tokens.accent)
                            }
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (signedIn) authState.displayName.ifBlank { "Google Account" } else "Aura Account",
                                color = tokens.primaryText,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (signedIn) authState.email.ifBlank { "Signed in with Google" } else "Sign in to sync your profile",
                                color = tokens.secondaryText,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (signedIn) successColor.copy(alpha = 0.15f)
                                    else tokens.accent.copy(alpha = 0.14f)
                                )
                                .clickable { if (!signedIn) onContinueWithGoogle() }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = if (signedIn) "Active" else "Sign in",
                                color = if (signedIn) successColor else tokens.accent,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    if (signedIn) {
                        HorizontalDivider(color = tokens.divider)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(tokens.divider.copy(alpha = 0.45f))
                                    .clickable(onClick = onSwitchAccount),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Switch Account", color = tokens.primaryText, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(dangerColor.copy(alpha = 0.14f))
                                    .clickable { confirmSignOut = true },
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Sign Out", color = dangerColor, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
        item("services_label") { AuraMusicSectionLabel("STREAMING & SERVICES", tokens) }
        item("services_card") {
            AuraMusicSettingsCard(tokens) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { if (ytConnected) confirmYtDisconnect = true else onConnectYouTube() }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AuraMusicSettingsGlyph(Icons.Rounded.PlayCircle, Color(0xFFFF3B30))
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text("YouTube Music", color = tokens.primaryText, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        Text(
                            if (ytConnected) "Connected · Syncing enabled" else "Connect to sync likes & library",
                            color = tokens.secondaryText,
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                if (ytConnected) dangerColor.copy(alpha = 0.14f)
                                else tokens.accent.copy(alpha = 0.14f)
                            )
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = if (ytConnected) "Remove" else "Connect",
                            color = if (ytConnected) dangerColor else tokens.accent,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                if (!localOnlyMode) {
                    HorizontalDivider(Modifier.padding(start = 58.dp), color = tokens.divider)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenSpotify)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF1DB954)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(painterResource(R.drawable.aura_settings_glyph_spotify), null, Modifier.size(19.dp), tint = Color.White)
                        }
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text("Spotify", color = tokens.primaryText, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                            Text(
                                if (spotifyFeed.connected) "Connected · Browse & import" else "Sign in to import playlists",
                                color = tokens.secondaryText,
                                fontSize = 12.5.sp
                            )
                        }
                        Icon(Icons.Rounded.ChevronRight, null, tint = tokens.tertiaryText)
                    }
                    HorizontalDivider(Modifier.padding(start = 58.dp), color = tokens.divider)
                    PlaybackHubRow(
                        icon = Icons.Rounded.LibraryMusic,
                        tint = Color(0xFFFA2D55),
                        title = "Apple Music Import",
                        subtitle = "Import playlists from a shared link",
                        tokens = tokens,
                        onClick = onAppleImport
                    )
                }
            }
        }
        if (localOnlyMode) {
            item("local_note") {
                Text(
                    "Spotify and Apple Music import are hidden while Local Only Mode is active.",
                    color = tokens.secondaryText,
                    fontSize = 12.5.sp,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }
        item("activity_label") { AuraMusicSectionLabel("YOUR ACTIVITY", tokens) }
        item("activity_card") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(
                    Triple("$likedCount", "Liked", onOpenStats),
                    Triple("$libraryCount", "Library", onOpenStats),
                    Triple("$downloadedCount", "Offline", onOpenDownloads),
                    Triple("$historyCount", "History", onOpenHistory)
                ).forEach { (value, label, action) ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(tokens.cardBackground)
                            .clickable(onClick = action)
                            .padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(value, color = tokens.primaryText, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text(label, color = tokens.secondaryText, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}

@OptIn(coil.annotation.ExperimentalCoilApi::class)
@Composable
private fun LibraryContentSettingsPage(
    tokens: ThemeTokens,
    contentPadding: PaddingValues,
    audioFolders: Map<String, Int>,
    scanAudio: () -> Unit,
    localOnlyMode: Boolean,
    onLocalOnlyModeChange: (Boolean) -> Unit,
    downloadedCount: Int,
    onDownloadFolder: () -> Unit,
    onClearAllDownloads: () -> Unit,
    onOpenFolders: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val studio = LocalPlayerStudio.current
    val visible = remember(audioFolders, studio.folderSelection) {
        audioFolders.filterKeys { studio.folderSelection.isVisible(it) }
    }
    val prefs = remember(context) { context.getSharedPreferences("aura_download_storage", android.content.Context.MODE_PRIVATE) }
    val playbackPrefs = remember(context) { context.playbackOptions() }
    var quality by remember { mutableStateOf(prefs.getInt("bitrate", 320)) }
    var wifi by remember { mutableStateOf(prefs.getBoolean("unmetered", false)) }
    var downloadOnLike by remember { mutableStateOf(playbackPrefs.getBoolean("download", false)) }
    var cap by remember { mutableStateOf(prefs.getInt("cacheMb", 0)) }
    var breakdown by remember { mutableStateOf(StorageBreakdown()) }
    var confirm by remember { mutableStateOf("") }
    var clear by remember { mutableStateOf("") }
    var confirmClearDownloads by remember { mutableStateOf(false) }
    var pendingCap by remember { mutableStateOf<Int?>(null) }
    val capChoices = remember { listOf(0, 64, 128, 256, 384) }
    val audioBytes = breakdown.audioCacheBytes

    fun formatSize(bytes: Long): String = com.aman.auramusic.download.formatDownloadBytes(bytes)

    LaunchedEffect(clear, downloadedCount) {
        val result = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val loader = context.imageLoader
            if (clear == "audio") CacheManager.clearCache(context)
            if (clear == "artwork") {
                loader.memoryCache?.clear()
                loader.diskCache?.clear()
            }
            if (clear == "trim") CacheManager.applyCacheLimit(context)
            if (clear == "partials") {
                val repo = com.aman.auramusic.download.DownloadRepository(context)
                val keep = repo.getAll()
                    .filter { it.statusEnum() in setOf(
                        com.aman.auramusic.download.DownloadStatus.QUEUED,
                        com.aman.auramusic.download.DownloadStatus.DOWNLOADING,
                        com.aman.auramusic.download.DownloadStatus.PAUSED,
                        com.aman.auramusic.download.DownloadStatus.FAILED
                    ) }
                    .mapTo(HashSet()) { it.songId }
                repo.fileManager.cleanupOrphanedPartFiles(keep)
            }
            if (clear == "lyrics") {
                com.aman.auramusic.online.player.OnlinePlaybackManagerHolder.getIfCreated()?.clearLyricsCache()
                    ?: com.aman.auramusic.online.player.LocalLyricsLoader.clearDiskCache(context)
            }
            val dlRepo = com.aman.auramusic.download.DownloadRepository(context)
            val completed = dlRepo.getAll().filter { it.statusEnum() == com.aman.auramusic.download.DownloadStatus.COMPLETED }
            val dlBytes = completed.sumOf { it.totalBytes.coerceAtLeast(it.downloadedBytes) }
            val (partCount, partBytes) = dlRepo.fileManager.getPartDirUsage()
            val lyricStats = com.aman.auramusic.online.player.LocalLyricsLoader.cacheStats(context)
            val tagDir = java.io.File(context.noBackupFilesDir, "library-tags")
            val tagFiles = tagDir.listFiles()?.filter { it.isFile }.orEmpty()
            val tagBytes = tagFiles.sumOf { it.length() }
            val aBytes = CacheManager.getCacheUsageBytes(context)
            val aCount = CacheManager.getCachedEntries(context).size
            val aLimit = CacheManager.activeLimitBytes(context)
            val iBytes = (loader.diskCache?.size ?: 0L) + (loader.memoryCache?.size ?: 0)
            StorageBreakdown(
                downloadsBytes = dlBytes,
                downloadsCount = completed.size,
                audioCacheBytes = aBytes,
                audioCacheCount = aCount,
                audioCacheLimitBytes = aLimit,
                artworkBytes = iBytes,
                partialBytes = partBytes,
                partialCount = partCount,
                lyricsBytes = lyricStats.cachedBytes,
                lyricsCount = lyricStats.cachedFiles,
                customLyricsBytes = lyricStats.customBytes,
                customLyricsCount = lyricStats.customFiles,
                tagArtworkBytes = tagBytes,
                tagArtworkCount = tagFiles.size
            )
        }
        breakdown = result
        if (clear.isNotBlank()) clear = ""
    }

    if (confirm.isNotEmpty()) AlertDialog(
        onDismissRequest = { confirm = "" },
        containerColor = tokens.dialogBackground,
        titleContentColor = tokens.primaryText,
        textContentColor = tokens.secondaryText,
        title = { Text("Clear $confirm cache?") },
        text = { Text(if (confirm == "lyrics") "Auto-cached lyrics will be removed. Your imported LRC/TTML files stay safe." else "Downloaded songs and playlists will stay on your device.") },
        confirmButton = {
            TextButton({ clear = confirm; confirm = "" }) { Text("Clear", color = tokens.accent) }
        },
        dismissButton = {
            TextButton({ confirm = "" }) { Text("Cancel", color = tokens.secondaryText) }
        }
    )
    val dangerColor = androidx.compose.material3.MaterialTheme.colorScheme.error
    if (confirmClearDownloads) AlertDialog(
        onDismissRequest = { confirmClearDownloads = false },
        containerColor = tokens.dialogBackground,
        titleContentColor = tokens.primaryText,
        textContentColor = tokens.secondaryText,
        title = { Text("Clear all downloads?") },
        text = { Text("All downloaded offline songs and queued downloads will be removed. Local device audio files stay untouched.") },
        confirmButton = {
            TextButton({ confirmClearDownloads = false; onClearAllDownloads() }) { Text("Clear all", color = dangerColor) }
        },
        dismissButton = {
            TextButton({ confirmClearDownloads = false }) { Text("Cancel", color = tokens.secondaryText) }
        }
    )
    pendingCap?.let { nextCap ->
        AlertDialog(
            onDismissRequest = { pendingCap = null },
            containerColor = tokens.dialogBackground,
            titleContentColor = tokens.primaryText,
            textContentColor = tokens.secondaryText,
            title = { Text("Lower audio cache limit?") },
            text = { Text("Your current audio cache (${formatSize(audioBytes)}) is larger than $nextCap MB. Oldest cached streams will be trimmed immediately.") },
            confirmButton = {
                TextButton(onClick = {
                    cap = nextCap
                    prefs.edit().putInt("cacheMb", nextCap).apply()
                    clear = "trim"
                    pendingCap = null
                }) { Text("Apply", color = tokens.accent) }
            },
            dismissButton = {
                TextButton(onClick = { pendingCap = null }) { Text("Cancel", color = tokens.secondaryText) }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, contentPadding.calculateBottomPadding() + 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item("local_lib_label") { AuraMusicSectionLabel("LOCAL LIBRARY", tokens) }
        item("local_lib_card") {
            AuraMusicSettingsCard(tokens) {
                PlaybackHubRow(
                    icon = Icons.Rounded.Folder,
                    tint = Color(0xFFFF9500),
                    title = "Audio folders",
                    subtitle = "${visible.size} of ${audioFolders.size} folders visible",
                    tokens = tokens,
                    onClick = onOpenFolders
                )
                HorizontalDivider(Modifier.padding(start = 58.dp), color = tokens.divider)
                PlaybackHubRow(
                    icon = Icons.Rounded.Refresh,
                    tint = Color(0xFF34C759),
                    title = "Scan device",
                    subtitle = "${visible.values.sum()} indexed local tracks",
                    tokens = tokens,
                    onClick = scanAudio
                )
                HorizontalDivider(color = tokens.divider)
                AuraMusicSwitchRow("Grid layout", "Show cover tiles inside local collections",
                    studio.flag("grid", true), tokens) { studio.setFlag("grid", it) }
                HorizontalDivider(color = tokens.divider)
                AuraMusicSwitchRow("Local Only Mode", "Browse only offline & device music",
                    localOnlyMode, tokens, onLocalOnlyModeChange)
            }
        }
        item("downloads_label") { AuraMusicSectionLabel("DOWNLOADS", tokens) }
        item("downloads_card") {
            AuraMusicSettingsCard(tokens) {
                PlaybackHubRow(
                    icon = Icons.Rounded.DownloadDone,
                    tint = Color(0xFF007AFF),
                    title = "Offline Downloads",
                    subtitle = "$downloadedCount tracks saved",
                    tokens = tokens,
                    onClick = onDownloadFolder
                )
                HorizontalDivider(color = tokens.divider)
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Download quality", color = tokens.primaryText, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(96, 160, 320).forEach { br ->
                            val selected = quality == br
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    quality = br
                                    prefs.edit().putInt("bitrate", br).apply()
                                },
                                label = {
                                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                        Text("$br kbps", maxLines = 1, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium)
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                shape = CircleShape,
                                colors = androidx.compose.material3.FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = tokens.accent,
                                    selectedLabelColor = tokens.onAccent
                                )
                            )
                        }
                    }
                }
                HorizontalDivider(color = tokens.divider)
                AuraMusicSwitchRow("Unmetered only", "Wait for Wi-Fi for new downloads", wifi, tokens) {
                    wifi = it
                    prefs.edit().putBoolean("unmetered", it).apply()
                }
                HorizontalDivider(color = tokens.divider)
                AuraMusicSwitchRow("Download on like", "Auto-save newly liked online songs offline", downloadOnLike, tokens) {
                    downloadOnLike = it
                    playbackPrefs.edit().putBoolean("download", it).apply()
                }
                if (downloadedCount > 0) {
                    HorizontalDivider(color = tokens.divider)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { confirmClearDownloads = true }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Clear all downloads", color = dangerColor, fontSize = 15.5.sp, fontWeight = FontWeight.Medium)
                        Text("Remove", color = dangerColor, fontSize = 13.5.sp)
                    }
                }
            }
        }
        item("storage_label") { AuraMusicSectionLabel("STORAGE & CACHES", tokens) }
        item("storage_card") {
            AuraMusicSettingsCard(tokens) {
                val capBytes = breakdown.audioCacheLimitBytes.takeIf { it > 0L }
                    ?: if (cap == 0) 384L * 1048576L else cap * 1048576L
                Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Storage usage", color = tokens.primaryText, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold)
                        Text(formatSize(breakdown.totalManagedBytes), color = tokens.accent, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Row(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(tokens.divider)) {
                        val segments = listOf(
                            breakdown.downloadsBytes to Color(0xFF007AFF),
                            breakdown.audioCacheBytes to Color(0xFF5856D6),
                            breakdown.artworkBytes to Color(0xFFFF2D55),
                            breakdown.partialBytes to Color(0xFFFF9500),
                            (breakdown.lyricsBytes + breakdown.customLyricsBytes) to Color(0xFFAF52DE),
                            breakdown.tagArtworkBytes to Color(0xFF34C759)
                        )
                        segments.forEach { (bytes, color) ->
                            val frac = breakdown.fractionOf(bytes)
                            if (frac > 0.005f) Box(Modifier.fillMaxHeight().weight(frac).background(color))
                        }
                    }
                    Text(
                        "${breakdown.downloadsCount} downloads (${formatSize(breakdown.downloadsBytes)}) · ${breakdown.audioCacheCount} cached segments (${formatSize(breakdown.audioCacheBytes)}) · ${formatSize(breakdown.artworkBytes)} artwork",
                        fontSize = 12.sp,
                        color = tokens.secondaryText
                    )
                    Text(
                        "${breakdown.partialCount} partial (${formatSize(breakdown.partialBytes)}) · ${breakdown.lyricsCount} lyrics cache (${formatSize(breakdown.lyricsBytes)}) · ${breakdown.customLyricsCount} imported · ${breakdown.tagArtworkCount} tag files (${formatSize(breakdown.tagArtworkBytes)})",
                        fontSize = 12.sp,
                        color = tokens.secondaryText
                    )
                }
                HorizontalDivider(color = tokens.divider)
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Audio cache limit", color = tokens.primaryText, fontSize = 15.5.sp, fontWeight = FontWeight.Medium)
                        Text(if (cap == 0) "Automatic (${formatSize(capBytes)})" else "$cap MB", color = tokens.accent, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                    val selectedIdx = capChoices.indexOf(cap).coerceAtLeast(0)
                    androidx.compose.material3.Slider(
                        value = selectedIdx.toFloat(),
                        onValueChange = { raw ->
                            val next = capChoices[raw.toInt().coerceIn(0, capChoices.lastIndex)]
                            if (next != cap) {
                                val nextBytes = next * 1048576L
                                if (next > 0 && audioBytes > nextBytes) pendingCap = next
                                else {
                                    cap = next
                                    prefs.edit().putInt("cacheMb", next).apply()
                                    clear = "trim"
                                }
                            }
                        },
                        valueRange = 0f..capChoices.lastIndex.toFloat(),
                        steps = capChoices.size - 2,
                        modifier = Modifier.semantics {
                            contentDescription = "Audio cache limit"
                            stateDescription = if (cap == 0) "Automatic" else "$cap MB"
                        },
                        colors = androidx.compose.material3.SliderDefaults.colors(
                            thumbColor = tokens.accent,
                            activeTrackColor = tokens.accent
                        )
                    )
                    androidx.compose.material3.LinearProgressIndicator(
                        progress = { (audioBytes.toFloat() / capBytes.toFloat()).coerceIn(0f, 1f) },
                        color = tokens.accent,
                        trackColor = tokens.divider,
                        strokeCap = androidx.compose.ui.graphics.StrokeCap.Round,
                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
                    )
                    Text("Lowering the limit trims oldest streams right away.", fontSize = 12.sp, color = tokens.secondaryText)
                }
                HorizontalDivider(color = tokens.divider)
                PlaybackHubRow(Icons.Rounded.Storage, Color(0xFF5856D6), "Clear audio cache", formatSize(breakdown.audioCacheBytes), tokens) { confirm = "audio" }
                HorizontalDivider(Modifier.padding(start = 58.dp), color = tokens.divider)
                PlaybackHubRow(Icons.Rounded.Image, Color(0xFFFF2D55), "Clear artwork cache", formatSize(breakdown.artworkBytes), tokens) { confirm = "artwork" }
                HorizontalDivider(Modifier.padding(start = 58.dp), color = tokens.divider)
                PlaybackHubRow(Icons.Rounded.Lyrics, Color(0xFFAF52DE), "Clear lyrics cache", formatSize(breakdown.lyricsBytes), tokens) { confirm = "lyrics" }
                if (breakdown.partialCount > 0) {
                    HorizontalDivider(Modifier.padding(start = 58.dp), color = tokens.divider)
                    PlaybackHubRow(Icons.Rounded.DeleteSweep, Color(0xFFFF9500), "Clean orphaned partials", "${breakdown.partialCount} file(s) · ${formatSize(breakdown.partialBytes)}", tokens) {
                        clear = "partials"
                    }
                }
            }
        }
    }
}

private fun historyDateLabel(timestampMs: Long?, nowMs: Long): String {
    if (timestampMs == null || timestampMs <= 0L) return "Earlier"
    val calNow = java.util.Calendar.getInstance().apply {
        timeInMillis = nowMs
        set(java.util.Calendar.HOUR_OF_DAY, 0)
        set(java.util.Calendar.MINUTE, 0)
        set(java.util.Calendar.SECOND, 0)
        set(java.util.Calendar.MILLISECOND, 0)
    }
    val calThen = java.util.Calendar.getInstance().apply {
        timeInMillis = timestampMs
        set(java.util.Calendar.HOUR_OF_DAY, 0)
        set(java.util.Calendar.MINUTE, 0)
        set(java.util.Calendar.SECOND, 0)
        set(java.util.Calendar.MILLISECOND, 0)
    }
    val sameYear = calNow.get(java.util.Calendar.YEAR) == calThen.get(java.util.Calendar.YEAR)
    val dayDiff = kotlin.math.round((calNow.timeInMillis - calThen.timeInMillis) / 86_400_000.0).toLong()
    return when {
        dayDiff <= 0L -> "Today"
        dayDiff == 1L -> "Yesterday"
        dayDiff in 2L..6L -> "This Week"
        sameYear -> java.text.SimpleDateFormat("EEE, d MMM", java.util.Locale.getDefault()).format(java.util.Date(timestampMs))
        else -> java.text.SimpleDateFormat("d MMM yyyy", java.util.Locale.getDefault()).format(java.util.Date(timestampMs))
    }
}

private fun historyTimeLabel(timestampMs: Long?): String? {
    if (timestampMs == null || timestampMs <= 0L) return null
    return java.text.SimpleDateFormat("h:mm a", java.util.Locale.getDefault()).format(java.util.Date(timestampMs))
}

@Composable
private fun HistorySettingsPage(
    tokens: ThemeTokens,
    contentPadding: PaddingValues,
    history: List<OnlineSong>,
    historyTimestamps: Map<String, Long>,
    listenDetails: Map<String, ListenDetail>,
    currentTrackId: String?,
    onPlaySong: (OnlineSong, List<OnlineSong>) -> Unit,
    onRemoveItem: (OnlineSong) -> Unit,
    onClearAll: () -> Unit
) {
    var searchText by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("All") }
    var confirmClear by remember { mutableStateOf(false) }

    val filtered = remember(history, searchText, filter, listenDetails) {
        history.filter { s ->
            val matchFilter = when (filter) {
                "Completed" -> listenDetails[s.id]?.outcome == ListenOutcome.COMPLETED
                "Skipped" -> listenDetails[s.id]?.outcome == ListenOutcome.SKIPPED
                "Local" -> s.source == com.aman.auramusic.online.model.AudioSource.LOCAL || s.extractorTier == "Offline Download"
                "Online" -> s.source != com.aman.auramusic.online.model.AudioSource.LOCAL && s.extractorTier != "Offline Download"
                "Lossless" -> {
                    val f = s.format.uppercase()
                    f.contains("FLAC") || f.contains("ALAC") || f.contains("WAV")
                }
                else -> true
            }
            val matchQuery = searchText.isBlank() ||
                s.title.contains(searchText, ignoreCase = true) ||
                s.artist.contains(searchText, ignoreCase = true) ||
                s.album.contains(searchText, ignoreCase = true)
            matchFilter && matchQuery
        }
    }

    val dangerColor = androidx.compose.material3.MaterialTheme.colorScheme.error
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            containerColor = tokens.dialogBackground,
            titleContentColor = tokens.primaryText,
            textContentColor = tokens.secondaryText,
            title = { Text("Clear listening history?") },
            text = { Text("All ${history.size} items in Recently Played will be removed. Your saved songs and downloads stay untouched.") },
            confirmButton = {
                TextButton(onClick = { confirmClear = false; onClearAll() }) {
                    Text("Clear", color = dangerColor, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("Cancel", color = tokens.secondaryText) }
            }
        )
    }

    val nowMs = remember(filtered.size, historyTimestamps) { System.currentTimeMillis() }
    val grouped = remember(filtered, historyTimestamps, nowMs) {
        val map = linkedMapOf<String, MutableList<OnlineSong>>()
        filtered.forEach { song ->
            val label = historyDateLabel(historyTimestamps[song.id], nowMs)
            map.getOrPut(label) { mutableListOf() }.add(song)
        }
        map
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().imePadding(),
        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, contentPadding.calculateBottomPadding() + 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (history.isNotEmpty()) {
            item("hist_search") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(tokens.cardBackground)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Search, null, tint = tokens.secondaryText, modifier = Modifier.size(18.dp))
                    BasicTextField(
                        value = searchText,
                        onValueChange = { searchText = it },
                        singleLine = true,
                        textStyle = TextStyle(color = tokens.primaryText, fontSize = 15.sp),
                        cursorBrush = SolidColor(tokens.accent),
                        modifier = Modifier.weight(1f),
                        decorationBox = { inner ->
                            if (searchText.isEmpty()) Text("Search listening history", color = tokens.tertiaryText, fontSize = 15.sp)
                            inner()
                        }
                    )
                    if (searchText.isNotEmpty()) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Clear search",
                            tint = tokens.secondaryText,
                            modifier = Modifier.size(18.dp).clickable { searchText = "" }
                        )
                    }
                }
            }
            item("hist_filters") {
                val hasLocal = history.any { it.source == com.aman.auramusic.online.model.AudioSource.LOCAL || it.extractorTier == "Offline Download" }
                val hasOnline = history.any { it.source != com.aman.auramusic.online.model.AudioSource.LOCAL && it.extractorTier != "Offline Download" }
                val hasLossless = history.any {
                    val f = it.format.uppercase()
                    f.contains("FLAC") || f.contains("ALAC") || f.contains("WAV")
                }
                val chips = buildList {
                    add("All")
                    if (hasLocal) add("Local")
                    if (hasOnline) add("Online")
                    if (hasLossless) add("Lossless")
                    add("Completed")
                    add("Skipped")
                }
                if (chips.size > 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        chips.forEach { chip ->
                            val selected = filter == chip
                            FilterChip(
                                selected = selected,
                                onClick = { filter = chip },
                                label = { Text(chip, maxLines = 1) },
                                shape = CircleShape,
                                colors = androidx.compose.material3.FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = tokens.accent,
                                    selectedLabelColor = tokens.onAccent
                                )
                            )
                        }
                    }
                }
            }
            item("hist_actions") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (filtered.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(tokens.accent.copy(alpha = 0.14f))
                                .clickable { onPlaySong(filtered.first(), filtered) },
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.PlayArrow, null, tint = tokens.accent, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Play", color = tokens.accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(tokens.cardBackground)
                                .clickable {
                                    val shuffled = filtered.shuffled()
                                    onPlaySong(shuffled.first(), shuffled)
                                },
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Shuffle, null, tint = tokens.accent, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Shuffle", color = tokens.accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .height(42.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(dangerColor.copy(alpha = 0.12f))
                            .clickable { confirmClear = true }
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, "Clear history", tint = dangerColor, modifier = Modifier.size(19.dp))
                    }
                }
            }
            item("hist_count") {
                AuraMusicSectionLabel("${filtered.size} ${if (filtered.size == 1) "TRACK" else "TRACKS"}", tokens)
            }
        }

        if (filtered.isEmpty()) {
            item("hist_empty") {
                AuraMusicSettingsCard(tokens) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.History, null, tint = tokens.tertiaryText, modifier = Modifier.size(34.dp))
                        Text(
                            text = if (history.isEmpty()) "No listening history yet" else "No matching tracks",
                            color = tokens.primaryText,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (history.isEmpty()) "Songs you play will appear here for quick replay." else "Try another search or filter.",
                            color = tokens.secondaryText,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        } else {
            grouped.forEach { (dateLabel, dateSongs) ->
                item("hist_label_$dateLabel") {
                    AuraMusicSectionLabel(dateLabel.uppercase(java.util.Locale.getDefault()), tokens)
                }
                item("hist_group_$dateLabel") {
                    AuraMusicSettingsCard(tokens) {
                        dateSongs.forEachIndexed { index, song ->
                            val active = song.id == currentTrackId
                            val fmt = song.format.trim().uppercase().takeIf { it.isNotBlank() && it.length <= 5 }
                            val playedTime = historyTimeLabel(historyTimestamps[song.id])
                            val duration = if (song.durationSeconds > 0) "%d:%02d".format(song.durationSeconds / 60, song.durationSeconds % 60) else null
                            if (index > 0) HorizontalDivider(Modifier.padding(start = 74.dp), color = tokens.divider)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onPlaySong(song, filtered) }
                                    .padding(start = 14.dp, end = 6.dp, top = 9.dp, bottom = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                EmptyArtworkPlaceholder(
                                    modifier = Modifier.size(48.dp),
                                    artworkUrl = song.artworkUrl,
                                    cornerRadius = 10.dp,
                                    iconSize = 20.dp
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = song.title,
                                        color = if (active) tokens.accent else tokens.primaryText,
                                        fontSize = 15.sp,
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = listOfNotNull(
                                                song.artist.takeIf { it.isNotBlank() },
                                                playedTime ?: song.album.takeIf { it.isNotBlank() }
                                            ).joinToString(" · "),
                                            color = tokens.secondaryText,
                                            fontSize = 12.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (fmt != null) {
                                            Text(
                                                text = fmt,
                                                color = tokens.accent,
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(tokens.accent.copy(alpha = 0.12f))
                                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                    listenDetails[song.id]?.let { detail ->
                                        val elapsed = com.aman.auramusic.online.model.PlaybackState.formatTimeMs(detail.elapsedMs)
                                        val outcome = when (detail.outcome) {
                                            ListenOutcome.COMPLETED -> "Completed"
                                            ListenOutcome.SKIPPED -> "Skipped"
                                            ListenOutcome.PARTIAL -> null
                                        }
                                        Text(listOfNotNull("Listened $elapsed", outcome).joinToString(" · "),
                                            color = tokens.secondaryText, fontSize = 12.sp)
                                    }
                                }
                                if (duration != null) {
                                    Text(
                                        text = duration,
                                        color = tokens.tertiaryText,
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(horizontal = 4.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onRemoveItem(song) },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(Icons.Rounded.Close, "Remove from history", tint = tokens.tertiaryText, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
