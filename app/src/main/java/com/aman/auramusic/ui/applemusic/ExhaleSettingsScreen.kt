package com.aman.auramusic.ui.applemusic

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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

private enum class ExhaleSettingsRoute(val title: String) {
    ROOT("Settings"),
    SPOTIFY("Spotify"),
    PLAYER_LYRICS("Playback"),
    APPEARANCE("Appearance"),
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
    // Connections and party mode
    authState: AuraAuthState,
    onContinueWithGoogle: () -> Unit,
    onSwitchAccount: () -> Unit,
    onSignOut: () -> Unit,
    onConnectYouTube: () -> Unit,
    onDisconnectYouTube: () -> Unit,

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


    val navigateBack: () -> Unit = {
        if (route == ExhaleSettingsRoute.ROOT) onBack()
        else routeName = ExhaleSettingsRoute.ROOT.name
    }

    val spotifyReturned by com.aman.auramusic.spotify.SpotifyAccount.returned.collectAsState()
    LaunchedEffect(spotifyReturned) {
        if (spotifyReturned) {
            if (!localOnlyMode) routeName = ExhaleSettingsRoute.SPOTIFY.name
            com.aman.auramusic.spotify.SpotifyAccount.consumeReturn()
        }
    }
    androidx.activity.compose.BackHandler(enabled = route == ExhaleSettingsRoute.SPOTIFY) { navigateBack() }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(tokens.background)
            .statusBarsPadding()
    ) {
        // Header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                onClick = navigateBack,
                size = 38.dp,
                iconSize = 20.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            if (route != ExhaleSettingsRoute.SPOTIFY) Text(
                text = route.title,
                color = tokens.primaryText,
                fontSize = if (route == ExhaleSettingsRoute.ROOT) 28.sp else 22.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        AnimatedContent(
            targetState = route,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "exhale_settings_route"
        ) { current ->
            when (current) {
                ExhaleSettingsRoute.SPOTIFY -> if (!localOnlyMode) {
                    SpotifyPage(tokens, contentPadding, onSpotifyImport, onImportSpotifyPlaylist)
                } else Text("Turn off Local Only Mode to use Spotify.", color = tokens.secondaryText)
                ExhaleSettingsRoute.ROOT -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 4.dp,
                        bottom = contentPadding.calculateBottomPadding() + 28.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    item("google") {
                        ExhaleSettingsCard(tokens) {
                            val signedIn = authState.displayName.isNotBlank() || authState.email.isNotBlank()
                            if (signedIn) {
                                ExhaleValueRow("Google Account", authState.email.ifBlank { authState.displayName }, tokens) {}
                                HorizontalDivider(color = tokens.divider)
                                ExhaleValueRow("Switch Account", "Change", tokens, onSwitchAccount)
                                HorizontalDivider(color = tokens.divider)
                                ExhaleValueRow("Sign Out", "Disconnect", tokens, onSignOut)
                            } else {
                                ExhaleValueRow("Continue with Google", "Sign In", tokens, onContinueWithGoogle)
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
                                ExhaleValueRow("Connect YouTube Music", "Sync playlists & likes", tokens, onConnectYouTube)
                            }
                            if (!localOnlyMode) {
                                HorizontalDivider(color = tokens.divider)
                                ExhaleValueRow("Spotify", "Made for you  ›", tokens) { routeName = ExhaleSettingsRoute.SPOTIFY.name }
                            }
                        }
                    }
                    // Local Only Mode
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

                    // Group 1: Party Mode
                    if (!localOnlyMode) item("party") {
                        ExhaleSettingsCard(tokens) {
                            ExhaleNavRow(
                                icon = Icons.Rounded.Groups,
                                badgeColor = Color(0xFF32ADE6),
                                title = "Listen Together",
                                subtitle = "Party Mode • Local Wi-Fi & Online",
                                tokens = tokens,
                                onClick = onOpenPartyMode
                            )
                        }
                    }

                    // Group 2: Player & Lyrics, Appearance
                    item("core") {
                        ExhaleSettingsCard(tokens) {
                            ExhaleNavRow(
                                icon = Icons.Rounded.GraphicEq,
                                badgeColor = Color(0xFFFA2D48),
                                title = "Playback",
                                subtitle = "Audio quality, crossfade and gapless playback",
                                tokens = tokens,
                                onClick = { routeName = ExhaleSettingsRoute.PLAYER_LYRICS.name }
                            )
                            HorizontalDivider(modifier = Modifier.padding(start = 58.dp), color = tokens.divider)
                            ExhaleNavRow(icon = Icons.Rounded.MusicNote, badgeColor = Color(0xff9655da),
                                title = "Lyrics", subtitle = "Text size and focus blur", tokens = tokens,
                                onClick = { routeName = ExhaleSettingsRoute.LYRICS.name })
                            HorizontalDivider(modifier = Modifier.padding(start = 58.dp), color = tokens.divider)
                            ExhaleNavRow(
                                icon = Icons.Rounded.Palette,
                                badgeColor = Color(0xFFAF52DE),
                                title = "Appearance",
                                subtitle = "${appSkin.displayName} • ${navStudioSettings.style.title}",
                                tokens = tokens,
                                onClick = { routeName = ExhaleSettingsRoute.APPEARANCE.name }
                            )
                        }
                    }

                    // Group 3: Library & Content
                    item("library_account") {
                        ExhaleSettingsCard(tokens) {
                            ExhaleNavRow(
                                icon = Icons.Rounded.LibraryMusic,
                                badgeColor = Color(0xFFFF9500),
                                title = "Library & Content",
                                subtitle = "$downloadedCount offline downloads",
                                tokens = tokens,
                                onClick = { routeName = ExhaleSettingsRoute.LIBRARY_CONTENT.name }
                            )
                        }
                    }

                    // Group 4: History, Stats
                    item("insights") {
                        ExhaleSettingsCard(tokens) {
                            ExhaleNavRow(
                                icon = Icons.Rounded.History,
                                badgeColor = Color(0xFF5856D6),
                                title = "History",
                                subtitle = "${recentlyPlayedSongs.size} recently played",
                                tokens = tokens,
                                onClick = { routeName = ExhaleSettingsRoute.HISTORY.name }
                            )
                            HorizontalDivider(modifier = Modifier.padding(start = 58.dp), color = tokens.divider)
                            ExhaleNavRow(
                                icon = Icons.Rounded.BarChart,
                                badgeColor = Color(0xFFFF9F0A),
                                title = "Stats",
                                subtitle = "$likedCount liked • $libraryCount saved",
                                tokens = tokens,
                                onClick = { routeName = ExhaleSettingsRoute.STATS.name }
                            )
                        }
                    }

                    // Group 5: About
                    item("about") {
                        ExhaleSettingsCard(tokens) {
                            ExhaleNavRow(
                                icon = Icons.Rounded.Info,
                                badgeColor = Color(0xFF8E8E93),
                                title = "About",
                                subtitle = "Aura Music v1.1.0",
                                tokens = tokens,
                                onClick = { routeName = ExhaleSettingsRoute.ABOUT.name }
                            )
                        }
                    }
                }

                ExhaleSettingsRoute.PLAYER_LYRICS -> LazyColumn(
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
                            ExhaleSwitchRow("Crossfade", "Smooth transitions between tracks", crossfadeEnabled, tokens, onCrossfadeChange)
                            HorizontalDivider(color = tokens.divider)
                            ExhaleSwitchRow("Gapless Playback", "No silence between album tracks", gaplessEnabled, tokens, onGaplessChange)
                            HorizontalDivider(color = tokens.divider)
                            ExhaleSwitchRow("Skip Silence", "Trim silent intros and outros", skipSilenceEnabled, tokens, onSkipSilenceChange)
                        }
                    }
                }
                ExhaleSettingsRoute.LYRICS -> LazyColumn(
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

                ExhaleSettingsRoute.APPEARANCE -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, contentPadding.calculateBottomPadding() + 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item { ExhaleSectionLabel("NOW PLAYING", tokens) }
                    item { ExhaleSettingsCard(tokens) {
                            ExhaleSwitchRow("Animated Cover Art", "Motion artwork in player & heroes", animatedArt, tokens, onAnimatedArtChange)
                            if (tokens.preset == ThemePreset.APPLE_MUSIC) {
                                HorizontalDivider(color = tokens.divider)
                                ExhaleSwitchRow("Square Artwork", "Fit the cover inside the player", squareArtwork, tokens, onSquareArtworkChange)
                            }
                    } }
                    item("appearance_header") {
                        ExhaleSectionLabel("THEME & NAVIGATION", tokens)
                    }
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
                    item("colors_header") {
                        Spacer(Modifier.height(4.dp))
                        ExhaleSectionLabel("COLORS", tokens)
                    }
                    item("dynamic_colors") {
                        ExhaleSettingsCard(tokens) {
                            ExhaleSwitchRow(
                                title = "Dynamic Artwork Colors",
                                subtitle = "Adapt player & collection palettes to artwork",
                                checked = dynamicColorsEnabled,
                                tokens = tokens,
                                onCheckedChange = onDynamicColorsChange
                            )
                        }
                    }
                }

                ExhaleSettingsRoute.LIBRARY_CONTENT -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, contentPadding.calculateBottomPadding() + 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item("content_header") {
                        ExhaleSectionLabel("STORAGE", tokens)
                    }
                    item("content_card") {
                        ExhaleSettingsCard(tokens) {
                            ExhaleValueRow("Offline Downloads", "$downloadedCount tracks", tokens) {}
                        }
                    }
                }



                ExhaleSettingsRoute.HISTORY -> LazyColumn(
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
                                ExhaleValueRow("Offline Downloads", downloadedCount.toString(), tokens) {}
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

                ExhaleSettingsRoute.ABOUT -> LazyColumn(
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
private fun ExhaleNavRow(
    icon: ImageVector,
    badgeColor: Color,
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
        ExhaleSettingsGlyph(icon, badgeColor)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = tokens.primaryText, fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle.isNotBlank()) {
                Text(subtitle, color = tokens.secondaryText, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = tokens.tertiaryText)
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
