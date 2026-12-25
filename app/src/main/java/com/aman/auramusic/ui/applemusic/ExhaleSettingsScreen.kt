package com.aman.auramusic.ui.applemusic

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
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
import androidx.compose.material.icons.rounded.AccountCircle
import com.aman.auramusic.online.player.playbackOptions
import coil.imageLoader
import com.aman.auramusic.online.player.CacheManager
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.aman.auramusic.ui.theme.engine.NavBarStyle
import com.aman.auramusic.ui.theme.engine.NavigationStudioSettings
import com.aman.auramusic.ui.theme.engine.ThemePreset
import com.aman.auramusic.ui.theme.engine.ThemeProvider
import com.aman.auramusic.ui.theme.engine.ThemeTokens

internal fun usesSettingsSidebar(width: Int, height: Int) =
    width >= 840 || (width > height && width >= 600)

internal enum class ExhaleSettingsRoute(val title: String) {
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
    APPEARANCE("Theme"),
    NAV_BAR("Navigation Bar"),
    LIBRARY_CONTENT("Library & Content"),
    LYRICS("Lyrics"),
    HISTORY("History"),
    STATS("Stats"),
    ABOUT("About")
}

@Composable
fun ExhaleSettingsScreen(
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    handleSettingsBack: Boolean = true,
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
    onAppleImport: () -> Unit,
    onSpotifyImport: () -> Unit,
    onImportSpotifyPlaylist: (com.aman.auramusic.spotify.SpotifyPlaylist) -> Unit = {},
    onOpenPartyMode: () -> Unit,
    // History & Stats
    recentlyPlayedSongs: List<OnlineSong>,
    likedCount: Int,
    libraryCount: Int,
    downloadedCount: Int,
    onPlaySong: (OnlineSong, List<OnlineSong>) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = ThemeProvider.tokens
    var routeName by rememberSaveable { mutableStateOf(ExhaleSettingsRoute.ROOT.name) }
    val route = remember(routeName) {
        runCatching { ExhaleSettingsRoute.valueOf(routeName) }.getOrDefault(ExhaleSettingsRoute.ROOT)
    }


    var query by rememberSaveable { mutableStateOf("") }
    var parent by rememberSaveable { mutableStateOf(ExhaleSettingsRoute.ROOT.name) }
    var anchor by rememberSaveable { mutableStateOf(0) }
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val spotifyReturned by com.aman.auramusic.spotify.SpotifyAccount.returned.collectAsState()
    LaunchedEffect(spotifyReturned) {
        if (spotifyReturned) {
            if (!localOnlyMode) { parent = ExhaleSettingsRoute.PROFILE.name; routeName = ExhaleSettingsRoute.SPOTIFY.name }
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
        val root = ExhaleSettingsRoute.ROOT
        val selected = if (split && route == root) ExhaleSettingsRoute.PLAYER_LYRICS else route
        fun dismissInput() {
            focus.clearFocus()
            keyboard?.hide()
        }
        fun navigate(target: ExhaleSettingsRoute, index: Int = 0, from: ExhaleSettingsRoute = root) {
            dismissInput()
            if (target == ExhaleSettingsRoute.PARTY) {
                onOpenPartyMode()
                return
            }
            if (target == ExhaleSettingsRoute.NAV_BAR) {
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
                route != root && (!split || parent != root.name) -> navigate(ExhaleSettingsRoute.valueOf(parent))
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
                        ExhaleSettingsCard(tokens) {
                            Row(Modifier.fillMaxWidth().clickable { navigate(ExhaleSettingsRoute.PROFILE) }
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
                    if (!searching || groups.flatten().any { it.route == ExhaleSettingsRoute.LOCAL }) {
                    item("local_only") {
                        ExhaleSettingsCard(tokens) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onLocalOnlyModeChange(!localOnlyMode) }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ExhaleSettingsGlyph(Icons.Rounded.Smartphone, Color(0xFF8E8E93))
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
                        val visible = rows.filterNot { it.route == ExhaleSettingsRoute.LOCAL }
                        if (visible.isNotEmpty()) item("group" + groupIndex) {
                            ExhaleSettingsCard(tokens) {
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
        fun details(current: ExhaleSettingsRoute) {
            Column(Modifier.fillMaxSize()) {
                if (!split || current != ExhaleSettingsRoute.SPOTIFY)
                    header(if (current == ExhaleSettingsRoute.SPOTIFY) "" else current.title, !split || parent != root.name)
                val listState = rememberLazyListState(initialFirstVisibleItemIndex = anchor)
                LaunchedEffect(current, anchor) { listState.scrollToItem(anchor) }
                when (current) {
                    ExhaleSettingsRoute.ROOT, ExhaleSettingsRoute.LOCAL, ExhaleSettingsRoute.PARTY, ExhaleSettingsRoute.NAV_BAR -> Unit
                    ExhaleSettingsRoute.DESIGN, ExhaleSettingsRoute.GLASS -> StudioPage(
                        current == ExhaleSettingsRoute.GLASS, contentPadding, previewArtwork, squareArtwork,
                        onSquareArtworkChange, animatedArt, onAnimatedArtChange, dynamicColorsEnabled,
                        onDynamicColorsChange, glassRefractionEnabled, onGlassRefractionChange,
                        glassConfig, onGlassConfigChange)
                    ExhaleSettingsRoute.COLLECTION_DESIGN -> CollectionDesignPage(contentPadding, previewArtwork)
                    ExhaleSettingsRoute.FOLDERS -> FolderPicker(audioFolders, contentPadding, scanAudio)
                    ExhaleSettingsRoute.PROFILE -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, contentPadding.calculateBottomPadding() + 28.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                    item("google") {
                        ExhaleSettingsCard(tokens) {
                            val signedIn = authState.displayName.isNotBlank() || authState.email.isNotBlank()
                            if (signedIn) {
                                ExhaleValueRow("Google", authState.email.ifBlank { authState.displayName }, tokens) {}
                                HorizontalDivider(color = tokens.divider)
                                ExhaleValueRow("Switch Account", "Change", tokens, onSwitchAccount)
                                HorizontalDivider(color = tokens.divider)
                                ExhaleValueRow("Sign Out", "Disconnect", tokens, onSignOut)
                            } else {
                                ExhaleValueRow("Google", "Sign in", tokens, onContinueWithGoogle)
                            }
                        }
                    }
                    item("youtube") {
                        ExhaleSettingsCard(tokens) {
                            val ytConnected = authState.youtubeAccessToken.isNotBlank()
                            if (ytConnected) {
                                ExhaleValueRow("YouTube Music", "Connected", tokens) {}
                                HorizontalDivider(color = tokens.divider)
                                ExhaleValueRow("Disconnect YouTube", "Remove", tokens, onDisconnectYouTube)
                            } else {
                                ExhaleValueRow("YouTube Music", "Sign in", tokens, onConnectYouTube)
                            }
                        }
                    }
                    if (!localOnlyMode) item("spotify") {
                        val feed by com.aman.auramusic.spotify.SpotifyAccount.feed.collectAsState()
                        ExhaleSettingsCard(tokens) {
                            ExhaleValueRow("Spotify", if (feed.connected) "Connected  >" else "Sign in  >", tokens) {
                                navigate(ExhaleSettingsRoute.SPOTIFY, from = current)
                            }
                        }
                    }
                    if (!localOnlyMode) item("apple") {
                        ExhaleSettingsCard(tokens) {
                            ExhaleValueRow("Apple Music", "Import playlist", tokens, onAppleImport)
                        }
                    }
                    }
                    ExhaleSettingsRoute.PLAYER -> LazyColumn(
                        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, contentPadding.calculateBottomPadding() + 28.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        item {
                            ExhaleSettingsCard(tokens) {
                                playerLinks.forEachIndexed { i, link ->
                                    if (i > 0) HorizontalDivider(Modifier.padding(start = 58.dp), color = tokens.divider)
                                    SettingsLinkRow(link, tokens, false, false) { navigate(link.route, link.anchor, current) }
                                }
                            }
                        }
                    }
                ExhaleSettingsRoute.SPOTIFY -> if (!localOnlyMode) {
                    SpotifyPage(tokens, contentPadding, onSpotifyImport, onImportSpotifyPlaylist)
                } else Text("Turn off Local Only Mode to use Spotify.", color = tokens.secondaryText)
                ExhaleSettingsRoute.PLAYER_LYRICS -> LazyColumn(state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, contentPadding.calculateBottomPadding() + 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item("playback_header") {
                        ExhaleSectionLabel("PLAYBACK & QUALITY", tokens)
                    }
                    item("audio_playback") {
                        ExhaleSettingsCard(tokens) {
                            ExhaleValueRow(
                                title = "Audio Quality",
                                value = audioQualityBitrate,
                                tokens = tokens,
                                onClick = {
                                    val next = when {
                                        audioQualityBitrate.contains("96") -> "160 kbps"
                                        audioQualityBitrate.contains("160") -> "320 kbps"
                                        else -> "96 kbps"
                                    }
                                    onAudioQualityBitrateChange(next)
                                }
                            )
                            HorizontalDivider(color = tokens.divider)
                            ExhaleSwitchRow("Track fades", "Fade out and in on supported Media3 tracks", crossfadeEnabled, tokens, onCrossfadeChange)
                            HorizontalDivider(color = tokens.divider)
                            ExhaleSwitchRow("Gapless Playback", "Preload the next supported stream", gaplessEnabled, tokens, onGaplessChange)
                            HorizontalDivider(color = tokens.divider)
                            ExhaleSwitchRow("Skip Silence", "Skip quiet sections on Media3 tracks", skipSilenceEnabled, tokens, onSkipSilenceChange)
                        }
                    }
                    item("audio_options") { PlaybackOptionsPanel(tokens, crossfadeEnabled, localOnlyMode, scanAudio, onDownloadFolder, animatedArt, onAnimatedArtChange) }
                }
                ExhaleSettingsRoute.LYRICS -> LazyColumn(state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, contentPadding.calculateBottomPadding() + 28.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item { LyricSettingsPreview(lyricSize, lyricBlurEnabled, tokens) }
                    item { ExhaleSectionLabel("LYRIC SIZE", tokens) }
                    item { ExhaleSettingsCard(tokens) {
                        listOf("Small", "Medium", "Large").forEachIndexed { i, size ->
                            if (i > 0) HorizontalDivider(color = tokens.divider)
                            ExhaleValueRow(size, if (lyricSize.equals(size, true)) "✓" else "", tokens) { onLyricSizeChange(size) }
                        }
                    } }
                    item { ExhaleSettingsCard(tokens) {
                        ExhaleSwitchRow("Focus blur", "Soften lines around the current lyric", lyricBlurEnabled, tokens, onLyricBlurChange)
                    } }
                }

                ExhaleSettingsRoute.APPEARANCE -> LazyColumn(state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, contentPadding.calculateBottomPadding() + 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item("deck") {
                        ExhaleSettingsCard(tokens) {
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

                ExhaleSettingsRoute.LIBRARY_CONTENT -> LazyColumn(state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, contentPadding.calculateBottomPadding() + 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item("device_music") {
                        val studio = LocalPlayerStudio.current
                        val visible = audioFolders.filterKeys { it !in studio.hidden }
                        ExhaleSectionLabel("DEVICE LIBRARY", tokens)
                        Spacer(Modifier.height(10.dp))
                        ExhaleSettingsCard(tokens) {
                            ExhaleValueRow("Audio folders", "${visible.size} of ${audioFolders.size} visible  ›", tokens) {
                                navigate(ExhaleSettingsRoute.FOLDERS, from = current)
                            }
                            HorizontalDivider(color = tokens.divider)
                            ExhaleValueRow("Scan device", "${visible.values.sum()} tracks", tokens, scanAudio)
                            HorizontalDivider(color = tokens.divider)
                            ExhaleSwitchRow("Grid layout", "Show cover tiles in Local Only Mode",
                                studio.flag("grid",true), tokens) { studio.setFlag("grid",it) }
                            HorizontalDivider(color = tokens.divider)
                            ExhaleSwitchRow("Local Only Mode", "Browse music on this device",
                                localOnlyMode, tokens, onLocalOnlyModeChange)
                        }
                    }
                    item("content_header") {
                        ExhaleSectionLabel("STORAGE", tokens)
                    }
                    item("content_card") {
                        ExhaleSettingsCard(tokens) {
                            StoragePanel(tokens, downloadedCount, onDownloadFolder, onClearAllDownloads)
                        }
                    }
                }



                ExhaleSettingsRoute.HISTORY -> LazyColumn(state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, contentPadding.calculateBottomPadding() + 28.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (recentlyPlayedSongs.isEmpty()) {
                        item("empty") {
                            ExhaleSettingsCard(tokens) {
                                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                    Text("No listening history yet.", color = tokens.secondaryText, fontSize = 14.5.sp)
                                }
                            }
                        }
                    } else {
                        items(recentlyPlayedSongs, key = { "hist_${it.id}" }) { song ->
                            ExhaleSettingsCard(tokens) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onPlaySong(song, recentlyPlayedSongs) }
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    EmptyArtworkPlaceholder(
                                        modifier = Modifier.size(44.dp),
                                        artworkUrl = song.artworkUrl,
                                        cornerRadius = 8.dp,
                                        iconSize = 18.dp
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(song.title, color = tokens.primaryText, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(song.artist, color = tokens.secondaryText, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }

                ExhaleSettingsRoute.STATS -> {
                    val topArtists = remember(recentlyPlayedSongs) {
                        recentlyPlayedSongs
                            .map { it.artist.substringBefore(",").trim() }
                            .filter { it.isNotBlank() }
                            .groupingBy { it }
                            .eachCount()
                            .entries
                            .sortedByDescending { it.value }
                            .take(5)
                    }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, contentPadding.calculateBottomPadding() + 28.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        item("counts") {
                            ExhaleSettingsCard(tokens) {
                                ExhaleValueRow("Recently Played", recentlyPlayedSongs.size.toString(), tokens) {}
                                HorizontalDivider(color = tokens.divider)
                                ExhaleValueRow("Liked Songs", likedCount.toString(), tokens) {}
                                HorizontalDivider(color = tokens.divider)
                                ExhaleValueRow("Library Songs", libraryCount.toString(), tokens) {}
                                HorizontalDivider(color = tokens.divider)
                                ExhaleValueRow("Offline Downloads", downloadedCount.toString(), tokens,onDownloadFolder)
                            }
                        }
                        if (topArtists.isNotEmpty()) {
                            item("top_artists") {
                                ExhaleSettingsCard(tokens) {
                                    topArtists.forEachIndexed { index, (artist, count) ->
                                        if (index > 0) HorizontalDivider(color = tokens.divider)
                                        ExhaleValueRow(artist, "$count plays", tokens) {}
                                    }
                                }
                            }
                        }
                    }
                }

                ExhaleSettingsRoute.ABOUT -> LazyColumn(state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, contentPadding.calculateBottomPadding() + 28.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item("about_info") {
                        ExhaleSettingsCard(tokens) {
                            ExhaleValueRow("App", "Aura Music", tokens) {}
                            HorizontalDivider(color = tokens.divider)
                            ExhaleValueRow("Version", "1.1.0", tokens) {}
                            HorizontalDivider(color = tokens.divider)
                            ExhaleValueRow("Engine", "ExoPlayer + LibVLC", tokens) {}
                        }
                    }
                }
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
    val route: ExhaleSettingsRoute, val icon: Int, val tint: Color,
    val title: String = route.title, val keywords: String = "", val anchor: Int = 0,
    val searchOnly: Boolean = false
)

private val playerLinks = listOf(
    SettingsEntry(ExhaleSettingsRoute.DESIGN, R.drawable.aura_settings_glyph_main_display,
        Color(0xfffa2d55), "Player design", "artwork cover square animated"),
    SettingsEntry(ExhaleSettingsRoute.LYRICS, R.drawable.aura_settings_glyph_lyrics,
        Color(0xffaf52de), "Lyrics"),
    SettingsEntry(ExhaleSettingsRoute.GLASS, R.drawable.aura_settings_glyph_main_style, Color(0xff458dfa)),
    SettingsEntry(ExhaleSettingsRoute.COLLECTION_DESIGN, R.drawable.aura_settings_glyph_library,
        Color(0xfffa2d55), "Playlist & Album", "playlist album full bleed dynamic background artwork shuffle metadata track numbers")
)

internal fun settingsLinks(local: Boolean): List<List<SettingsEntry>> {
    val audio = SettingsEntry(ExhaleSettingsRoute.PLAYER_LYRICS, R.drawable.aura_settings_glyph_main_sound, Color(0xffff3b30))
    val look = SettingsEntry(ExhaleSettingsRoute.APPEARANCE, R.drawable.aura_settings_glyph_main_style, Color(0xffaf52de))
    val profile = SettingsEntry(ExhaleSettingsRoute.PROFILE, R.drawable.aura_settings_glyph_main_accounts,
        Color(0xff34c759), keywords = "apple music import google sign in account switch sign out disconnect youtube music sync likes playlists", searchOnly = true)
    fun SettingsEntry.option(name: String, terms: String, index: Int = 0) =
        copy(title = name, keywords = terms, anchor = index, searchOnly = true)
    return listOf(
        // 1. Social & Accounts
        if (local) emptyList() else listOf(SettingsEntry(ExhaleSettingsRoute.PARTY,
            R.drawable.aura_settings_party, Color(0xff32ade6), keywords = "party mode wifi online group")),
        // 2. Appearance & Customization (single home for every visual/layout toggle — zero duplicates)
        listOf(
            look,
            SettingsEntry(
                ExhaleSettingsRoute.NAV_BAR,
                R.drawable.aura_settings_glyph_main_style,
                Color(0xff007aff),
                keywords = "navigation bar dock liquid capsule glass collapse studio"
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
            SettingsEntry(ExhaleSettingsRoute.LIBRARY_CONTENT, R.drawable.aura_settings_glyph_library,
                Color(0xffff9500), keywords = "offline downloads storage quality bitrate cache folder local music unmetered wifi"),
            if (local) null else SettingsEntry(ExhaleSettingsRoute.SPOTIFY, R.drawable.aura_settings_glyph_spotify,
                Color(0xff1db954), keywords = "spotify import playlist made for you login", searchOnly = true),
            SettingsEntry(ExhaleSettingsRoute.HISTORY, R.drawable.aura_settings_glyph_history,
                Color(0xff007aff), keywords = "recently played songs"),
            SettingsEntry(ExhaleSettingsRoute.STATS, R.drawable.aura_settings_stats_book,
                Color(0xffff9500), keywords = "statistics top artists liked songs")
        ),
        // 5. About
        listOf(SettingsEntry(ExhaleSettingsRoute.ABOUT, R.drawable.aura_settings_glyph_info,
            Color(0xff8e8e93), keywords = "version aura music engine vlc exoplayer")),
        listOf(profile, SettingsEntry(ExhaleSettingsRoute.LOCAL, 0, Color.Gray, keywords = "device offline storage", searchOnly = true),
            SettingsEntry(ExhaleSettingsRoute.PLAYER, R.drawable.aura_settings_glyph_main_display, Color(0xffff2d55), searchOnly = true),
            audio.option("Audio Quality", "bitrate kbps streaming"),
            audio.option("Crossfade", "transition fade"),
            audio.option("Gapless Playback", "gapless album"),
            audio.option("Audio effects", "normalization 8d spatial headphones fades equalizer bass treble", 2),
            audio.option("Queue & playback", "shuffle repeat queue bluetooth download skip error persistent muted duration screen search", 2),
            audio.option("Skip Silence", "trim silent"),
            playerLinks[1].option("Lyric size", "font text small medium large", 1),
            playerLinks[1].option("Focus blur", "lyrics soften inactive lines", 3),
            look.option("Animated Cover Art", "motion live artwork player"),
            look.option("Square Artwork", "cover full bleed player"),
            look.option("Theme", "colors light dark system skin apple music spotify youtube", 2),
            look.option("Navigation Studio", "bar dock style navigation", 3),
            playerLinks[0].option("Player design", "vinyl studio clover shadow controls background thumbnail gradient quality badge artwork slider waveform"),
            playerLinks[2].option("Glass customization", "liquid tint lens mini vibrancy opacity refraction blur"),
            playerLinks[3].option("Playlist & Album design", "full bleed dynamic background color artwork card subtitle metadata search shuffle save more track numbers"),
            SettingsEntry(ExhaleSettingsRoute.FOLDERS, R.drawable.aura_settings_glyph_library, Color(0xffff9500),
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
private fun ExhaleSectionLabel(text: String, tokens: ThemeTokens) {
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
private fun ExhaleSettingsCard(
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
private fun ExhaleSettingsGlyph(icon: ImageVector, color: Color) {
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
private fun ExhaleSwitchRow(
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
internal fun ExhaleValueRow(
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
private fun PlaybackOptionsPanel(tokens: ThemeTokens, fades: Boolean, local: Boolean, scan: () -> Unit, downloads: () -> Unit, motion: Boolean, changeMotion: (Boolean) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember(context) { context.playbackOptions() }
    @Composable fun option(key: String, title: String, subtitle: String, default: Boolean = false): Boolean {
        var value by remember(key) { mutableStateOf(prefs.getBoolean(key,default)) }
        ExhaleSwitchRow(title, subtitle, value, tokens) {
            value = it
            prefs.edit().putBoolean(key,it).apply()
        }
        return value
    }
    @Composable fun dial(key: String, title: String, default: Int, range: IntRange, unit: String) {
        var value by remember(key) { mutableStateOf(prefs.getInt(key,default)) }
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text(title + "   " + (if (key == "frequency") (value / 100f).toString() else value.toString()) + unit, color=tokens.primaryText)
            androidx.compose.material3.Slider(value.toFloat(), { value = it.toInt() },
                valueRange = range.first.toFloat()..range.last.toFloat(),
                onValueChangeFinished = { prefs.edit().putInt(key,value).apply() })
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        ExhaleSectionLabel("MEDIA3 AUDIO EFFECTS",tokens)
        ExhaleSettingsCard(tokens) {
            if (fades) dial("fade","Fade duration",2,1..12," s")
            if (option("equalizer","Equalizer","Adjust bass, midrange and treble")) {
                ExhaleEqualizerPanel(prefs = prefs, tokens = tokens)
            }
            option("normalize","Audio normalization","Reduce loud peaks without boosting quiet audio")
            HorizontalDivider(color=tokens.divider)
            val rotate = option("rotate","8D audio","Rotate stereo sound between left and right")
            val auto = option("auto8","Automatic 8D","Also enable with headphones connected")
            if (rotate || auto) {
                dial("depth","Rotation depth",65,5..100,"%")
                dial("frequency","Rotation speed",10,1..50," Hz")
            }
            Text("Applies to decoded Media3 audio. VLC and embedded video playback use their own audio paths.",
                Modifier.padding(16.dp),color=tokens.secondaryText,fontSize=13.sp)
        }
        ExhaleSectionLabel("QUEUE",tokens)
        ExhaleSettingsCard(tokens) {
            option("persistent","Persistent queue","Restore the last queue when reopening Aura",true)
            option("remember","Remember shuffle and repeat","Keep playback modes across restarts")
            option("keepShuffle","Keep shuffle across queues","Continue shuffling when choosing another playlist",true)
            if (!local) option("searchSingle","Play only the selected search result","Start a single-song queue from Search")
            option("ask","Confirm queue replacement","Ask before replacing a multi-song queue")
            option("skip","Skip on error","Try the next song if playback fails")
            if (!local) {
                val more = option("more","Autoplay similar songs","Add more songs by the artist near the end of a queue")
                if (more) option("noRepeatMore","Respect repeat all","Keep the original queue when repeating",true)
            }
        }
        ExhaleSectionLabel("PLAYBACK BEHAVIOUR",tokens)
        ExhaleSettingsCard(tokens) {
            option("mute","Pause when muted","Pause when media volume reaches zero")
            option("screen","Keep screen on","While the full player is open")
            option("total","Show total duration","Use total time in the Apple Music player instead of remaining time")
            option("bluetooth","Resume on Bluetooth","Resume a paused track when Bluetooth audio connects")
            option("stop","Stop on app dismissal","Stop music when removing Aura from Recents",true)
        }
        ExhaleSectionLabel("DOWNLOADS & LOCAL MUSIC", tokens)
        ExhaleSettingsCard(tokens) {
            ExhaleValueRow("Scan local files","Scan",tokens,scan)
            if (!local) ExhaleValueRow("Download folder","Manage",tokens,downloads)
            if (!local) option("download","Download on like","Queue newly liked online songs for download")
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
    val previewPalette = com.aman.auramusic.ui.themes.applemusic.rememberExhaleAlbumPagePalette(
        previewArtwork.ifBlank { null },
        dynamicBackground = dynamicBg
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, padding.calculateBottomPadding() + 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item("preview") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(previewPalette.background)
            ) {
                if (fullBleed) {
                    EmptyArtworkPlaceholder(Modifier.fillMaxSize(), previewArtwork.ifBlank { null }, 0.dp)
                    Box(
                        Modifier.fillMaxSize().background(
                            androidx.compose.ui.graphics.Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = 0.2f),
                                0.5f to previewPalette.background.copy(alpha = 0.4f),
                                1f to previewPalette.background
                            )
                        )
                    )
                } else {
                    EmptyArtworkPlaceholder(
                        Modifier.align(Alignment.TopCenter).padding(top = 18.dp).size(92.dp),
                        previewArtwork.ifBlank { null },
                        12.dp
                    )
                }
                Column(
                    modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text("Album Title", color = previewPalette.onBackground, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    if (showSubtitle) Text("Artist Name", color = previewPalette.accent, fontSize = 13.5.sp)
                    if (showMetadata) Text("Album · 12 tracks · 42 min", color = previewPalette.onBackgroundVariant, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (showShuffle) Box(Modifier.size(28.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.2f)))
                        Box(Modifier.width(92.dp).height(28.dp).clip(CircleShape).background(previewPalette.onBackground))
                        if (showSave) Box(Modifier.size(28.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.2f)))
                    }
                }
            }
        }
        item("hdr_style") { ExhaleSectionLabel("HEADER & BACKGROUND", tokens) }
        item("card_style") {
            ExhaleSettingsCard(tokens) {
                ExhaleSwitchRow(
                    title = "Dynamic background color",
                    subtitle = "Tint album and playlist pages from cover artwork",
                    checked = dynamicBg,
                    tokens = tokens
                ) { studio.setFlag("c.dynamicBg", it) }
                HorizontalDivider(color = tokens.divider)
                ExhaleSwitchRow(
                    title = "Full-bleed artwork",
                    subtitle = if (fullBleed) "Edge-to-edge hero artwork fading into the page" else "Centered rounded artwork card",
                    checked = fullBleed,
                    tokens = tokens
                ) { studio.setFlag("c.fullBleed", it) }
            }
        }
        item("hdr_components") { ExhaleSectionLabel("VISIBLE COMPONENTS", tokens) }
        item("card_components") {
            ExhaleSettingsCard(tokens) {
                ExhaleSwitchRow("Show artist / subtitle", "Display the line under the title", showSubtitle, tokens) { studio.setFlag("c.showSubtitle", it) }
                HorizontalDivider(color = tokens.divider)
                ExhaleSwitchRow("Show metadata", "Display type, track count, and total duration", showMetadata, tokens) { studio.setFlag("c.showMetadata", it) }
                HorizontalDivider(color = tokens.divider)
                ExhaleSwitchRow("Show filter bar", "Filter tracks inside larger playlists and albums", showSearch, tokens) { studio.setFlag("c.showSearch", it) }
                HorizontalDivider(color = tokens.divider)
                ExhaleSwitchRow("Show shuffle button", "Display the shuffle circle next to Play", showShuffle, tokens) { studio.setFlag("c.showShuffle", it) }
                HorizontalDivider(color = tokens.divider)
                ExhaleSwitchRow("Show add / save button", "Allow saving to Library from the header", showSave, tokens) { studio.setFlag("c.showSave", it) }
                HorizontalDivider(color = tokens.divider)
                ExhaleSwitchRow("Show more button", "Display the options button on headers and tracks", showMore, tokens) { studio.setFlag("c.showMore", it) }
            }
        }
        item("hdr_tracks") { ExhaleSectionLabel("TRACK LIST", tokens) }
        item("card_tracks") {
            ExhaleSettingsCard(tokens) {
                ExhaleSwitchRow("Show track artwork", "Display square cover thumbnails on track rows", showTrackArt, tokens) { studio.setFlag("c.showTrackArt", it) }
                HorizontalDivider(color = tokens.divider)
                ExhaleSwitchRow("Show track numbers", "Display index numbers beside each track", showTrackNumbers, tokens) { studio.setFlag("c.showTrackNumbers", it) }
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

private data class ExhaleEqPreset(
    val name: String,
    val bands: List<Int>
)

private val EqBandLabels = listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")

private val ExhaleEqPresets = listOf(
    ExhaleEqPreset("Flat", listOf(0, 0, 0, 0, 0, 0, 0, 0, 0, 0)),
    ExhaleEqPreset("Bass Boost", listOf(6, 5, 4, 2, 0, 0, 0, 1, 1, 1)),
    ExhaleEqPreset("Vocal", listOf(-2, -2, -1, 1, 3, 4, 4, 2, 1, 0)),
    ExhaleEqPreset("Acoustic", listOf(3, 3, 2, 1, 0, 1, 2, 3, 2, 1)),
    ExhaleEqPreset("Pop", listOf(-1, 1, 3, 3, 1, 0, 1, 2, 3, 3)),
    ExhaleEqPreset("Electronic", listOf(5, 4, 2, 0, -1, 0, 1, 3, 4, 5)),
    ExhaleEqPreset("Rock", listOf(4, 3, 2, -1, -2, 0, 2, 3, 4, 4)),
    ExhaleEqPreset("Late Night", listOf(3, 2, 1, 0, -1, -2, -2, -3, -3, -4))
)

private fun loadEqBands(prefs: android.content.SharedPreferences): List<Int> {
    val raw = prefs.getString("eq_bands", null)
    if (!raw.isNullOrBlank()) {
        val parsed = raw.split(",").mapNotNull { it.trim().toIntOrNull()?.coerceIn(-12, 12) }
        if (parsed.size == EqBandLabels.size) return parsed
    }
    val b = prefs.getInt("bass", 0)
    val m = prefs.getInt("middle", 0)
    val t = prefs.getInt("treble", 0)
    return listOf(b, b, b, (b + m) / 2, m, m, (m + t) / 2, t, t, t)
}

private fun loadCustomEqPresets(prefs: android.content.SharedPreferences): List<ExhaleEqPreset> {
    val raw = prefs.getString("eq_custom_presets", null).orEmpty()
    if (raw.isBlank()) return emptyList()
    return raw.split(";").mapNotNull { entry ->
        val name = entry.substringBefore("=", "").trim()
        val nums = entry.substringAfter("=", "").split(",").mapNotNull { it.toIntOrNull()?.coerceIn(-12, 12) }
        if (name.isNotBlank() && nums.size == EqBandLabels.size) ExhaleEqPreset(name, nums) else null
    }
}

private fun saveCustomEqPresets(prefs: android.content.SharedPreferences, list: List<ExhaleEqPreset>) {
    val encoded = list.joinToString(";") { "${it.name}=${it.bands.joinToString(",")}" }
    prefs.edit().putString("eq_custom_presets", encoded).apply()
}

@Composable
private fun ExhaleEqualizerPanel(
    prefs: android.content.SharedPreferences,
    tokens: com.aman.auramusic.ui.theme.engine.ThemeTokens
) {
    var bands by remember { mutableStateOf(loadEqBands(prefs)) }
    var customPresets by remember { mutableStateOf(loadCustomEqPresets(prefs)) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var presetName by remember { mutableStateOf("") }

    fun saveBands(next: List<Int>) {
        val clamped = next.map { it.coerceIn(-12, 12) }
        bands = clamped
        val bassAvg = (clamped[0] + clamped[1] + clamped[2]) / 3
        val midAvg = (clamped[4] + clamped[5]) / 2
        val trebAvg = (clamped[7] + clamped[8] + clamped[9]) / 3
        prefs.edit()
            .putString("eq_bands", clamped.joinToString(","))
            .putInt("bass", bassAvg)
            .putInt("middle", midAvg)
            .putInt("treble", trebAvg)
            .apply()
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
                    val clean = presetName.replace(";", "").replace("=", "").trim()
                    if (clean.isNotBlank()) {
                        val updated = customPresets.filterNot { it.name.equals(clean, true) } + ExhaleEqPreset(clean, bands)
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
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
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
            val pts = bands.mapIndexed { i, db ->
                val x = if (bands.size > 1) i.toFloat() / (bands.size - 1) * size.width else size.width / 2f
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
                color = tokens.accent,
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
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            (ExhaleEqPresets + customPresets).forEach { preset ->
                val active = bands == preset.bands
                FilterChip(
                    selected = active,
                    onClick = { saveBands(preset.bands) },
                    label = { Text(preset.name, maxLines = 1) }
                )
            }
            FilterChip(
                selected = false,
                onClick = { showSaveDialog = true },
                label = { Text("+ Save") }
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            bands.forEachIndexed { idx, value ->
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
                    var faderHeight by remember { mutableStateOf(1f) }
                    fun updateFromY(y: Float) {
                        val norm = (1f - (y / faderHeight.coerceAtLeast(1f))).coerceIn(0f, 1f)
                        val db = (norm * 24f - 12f).toInt().coerceIn(-12, 12)
                        val updated = bands.toMutableList()
                        updated[idx] = db
                        bands = updated
                    }
                    androidx.compose.foundation.Canvas(
                        modifier = Modifier
                            .width(28.dp)
                            .height(118.dp)
                            .pointerInput(idx) {
                                faderHeight = size.height.toFloat()
                                awaitPointerEventScope {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull() ?: continue
                                        if (change.pressed) {
                                            updateFromY(change.position.y)
                                            change.consume()
                                        } else {
                                            saveBands(bands)
                                        }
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
                            color = tokens.accent,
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

@OptIn(coil.annotation.ExperimentalCoilApi::class)
@Composable
private fun StoragePanel(tokens: ThemeTokens, count: Int, manage: () -> Unit, clearAllDownloads: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("aura_download_storage", android.content.Context.MODE_PRIVATE) }
    val playbackPrefs = remember(context) { context.playbackOptions() }
    var quality by remember { mutableStateOf(prefs.getInt("bitrate", 320)) }
    var wifi by remember { mutableStateOf(prefs.getBoolean("unmetered", false)) }
    var downloadOnLike by remember { mutableStateOf(playbackPrefs.getBoolean("download", false)) }
    var cap by remember { mutableStateOf(prefs.getInt("cacheMb", 0)) }
    var audioBytes by remember { mutableStateOf(0L) }
    var artworkBytes by remember { mutableStateOf(0L) }
    var sizes by remember { mutableStateOf("..." to "...") }
    var confirm by remember { mutableStateOf("") }
    var clear by remember { mutableStateOf("") }
    var confirmClearDownloads by remember { mutableStateOf(false) }

    fun formatSize(bytes: Long): String {
        val mb = bytes / 1048576.0
        return if (mb >= 1024.0) "%.2f GB".format(mb / 1024.0) else "%.1f MB".format(mb)
    }

    LaunchedEffect(clear) {
        val result = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val loader = context.imageLoader
            if (clear == "audio") CacheManager.clearCache(context)
            if (clear == "artwork") {
                loader.memoryCache?.clear()
                loader.diskCache?.clear()
            }
            val aBytes = CacheManager.getCacheUsageBytes(context)
            val iBytes = (loader.diskCache?.size ?: 0L) + (loader.memoryCache?.size ?: 0)
            aBytes to iBytes
        }
        audioBytes = result.first
        artworkBytes = result.second
        sizes = formatSize(result.first) to formatSize(result.second)
        if (clear.isNotBlank()) clear = ""
    }

    if (confirm.isNotEmpty()) AlertDialog(
        onDismissRequest = { confirm = "" },
        containerColor = tokens.cardBackground,
        titleContentColor = tokens.primaryText,
        textContentColor = tokens.secondaryText,
        title = { Text("Clear $confirm cache?") },
        text = { Text("Downloaded songs and playlists will stay on your device.") },
        confirmButton = {
            TextButton({ clear = confirm; confirm = "" }) { Text("Clear", color = tokens.accent) }
        },
        dismissButton = {
            TextButton({ confirm = "" }) { Text("Cancel", color = tokens.secondaryText) }
        }
    )

    if (confirmClearDownloads) AlertDialog(
        onDismissRequest = { confirmClearDownloads = false },
        containerColor = tokens.cardBackground,
        titleContentColor = tokens.primaryText,
        textContentColor = tokens.secondaryText,
        title = { Text("Clear all downloads?") },
        text = { Text("All downloaded offline songs and queued downloads will be removed. Local device audio files stay untouched.") },
        confirmButton = {
            TextButton({ confirmClearDownloads = false; clearAllDownloads() }) { Text("Clear all", color = tokens.accent) }
        },
        dismissButton = {
            TextButton({ confirmClearDownloads = false }) { Text("Cancel", color = tokens.secondaryText) }
        }
    )

    ExhaleValueRow("Offline Downloads", "$count tracks  ›", tokens, manage)
    HorizontalDivider(color = tokens.divider)
    ExhaleValueRow("Download quality", "$quality kbps", tokens) {
        quality = when (quality) { 320 -> 96; 96 -> 160; else -> 320 }
        prefs.edit().putInt("bitrate", quality).apply()
    }
    HorizontalDivider(color = tokens.divider)
    ExhaleSwitchRow("Unmetered only", "Wait for Wi-Fi / unmetered network for new downloads", wifi, tokens) {
        wifi = it
        prefs.edit().putBoolean("unmetered", it).apply()
    }
    HorizontalDivider(color = tokens.divider)
    ExhaleSwitchRow("Download on like", "Queue newly liked online songs for offline playback", downloadOnLike, tokens) {
        downloadOnLike = it
        playbackPrefs.edit().putBoolean("download", it).apply()
    }
    HorizontalDivider(color = tokens.divider)
    ExhaleValueRow("Download location", "Manage  ›", tokens, manage)
    if (count > 0) {
        HorizontalDivider(color = tokens.divider)
        ExhaleValueRow("Clear all downloads", "Remove", tokens) { confirmClearDownloads = true }
    }
    HorizontalDivider(color = tokens.divider)
    var pendingCap by remember { mutableStateOf<Int?>(null) }
    val capChoices = remember { listOf(0, 64, 128, 256, 384) }
    pendingCap?.let { nextCap ->
        AlertDialog(
            onDismissRequest = { pendingCap = null },
            containerColor = tokens.cardBackground,
            titleContentColor = tokens.primaryText,
            textContentColor = tokens.secondaryText,
            title = { Text("Lower audio cache limit?") },
            text = { Text("Your current audio cache (${sizes.first}) is larger than $nextCap MB. Older cached streams will be trimmed after restart.") },
            confirmButton = {
                TextButton(onClick = {
                    cap = nextCap
                    prefs.edit().putInt("cacheMb", nextCap).apply()
                    pendingCap = null
                }) { Text("Apply", color = tokens.accent) }
            },
            dismissButton = {
                TextButton(onClick = { pendingCap = null }) { Text("Cancel", color = tokens.secondaryText) }
            }
        )
    }
    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Audio cache limit", color = tokens.primaryText, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            Text(
                if (cap == 0) "Automatic" else "$cap MB",
                color = tokens.secondaryText,
                fontSize = 14.sp
            )
        }
        val selectedIdx = capChoices.indexOf(cap).coerceAtLeast(0)
        androidx.compose.material3.Slider(
            value = selectedIdx.toFloat(),
            onValueChange = { raw ->
                val next = capChoices[raw.toInt().coerceIn(0, capChoices.lastIndex)]
                if (next != cap) {
                    val nextBytes = next * 1048576L
                    if (next > 0 && audioBytes > nextBytes) {
                        pendingCap = next
                    } else {
                        cap = next
                        prefs.edit().putInt("cacheMb", next).apply()
                    }
                }
            },
            valueRange = 0f..capChoices.lastIndex.toFloat(),
            steps = capChoices.size - 2,
            colors = androidx.compose.material3.SliderDefaults.colors(
                thumbColor = tokens.accent,
                activeTrackColor = tokens.accent
            )
        )
        val capBytes = if (cap == 0) 384L * 1048576L else cap * 1048576L
        androidx.compose.material3.LinearProgressIndicator(
            progress = { (audioBytes.toFloat() / capBytes.toFloat()).coerceIn(0f, 1f) },
            color = tokens.accent,
            trackColor = tokens.divider,
            strokeCap = androidx.compose.ui.graphics.StrokeCap.Round,
            modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp))
        )
        Text(
            "${sizes.first} used · Applies after restart.",
            fontSize = 12.sp,
            color = tokens.secondaryText
        )
    }
    HorizontalDivider(color = tokens.divider)
    ExhaleValueRow("Clear audio cache", sizes.first, tokens) { confirm = "audio" }
    HorizontalDivider(color = tokens.divider)
    ExhaleValueRow("Clear artwork cache", sizes.second, tokens) { confirm = "artwork" }
}
