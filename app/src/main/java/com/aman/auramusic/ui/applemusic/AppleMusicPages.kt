package com.aman.auramusic.ui.applemusic

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import com.aman.auramusic.online.model.OnlineSong
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class AppleMusicTab(
    val label: String,
    val icon: ImageVector
) {
    HOME("Home", Icons.Rounded.Home),
    NEW("New", Icons.Rounded.AutoAwesome),
    LIBRARY("Library", Icons.Rounded.LibraryMusic),
    SEARCH("Search", Icons.Rounded.Search)
}

/**
 * Reusable iOS 26 Liquid Glass floating pill bottom navigation bar (Home, New & Library).
 */
@Composable
fun AppleMusicBottomBar(
    selectedTab: AppleMusicTab,
    isMinimized: Boolean,
    onSelectTab: (AppleMusicTab) -> Unit,
    onExpandFromMinimized: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val pillTabs = remember {
        listOf(AppleMusicTab.HOME, AppleMusicTab.NEW, AppleMusicTab.LIBRARY)
    }

    LiquidGlassSurface(
        modifier = modifier.height(AppleMusicTokens.BottomBarHeight),
        shape = RoundedCornerShape(AppleMusicTokens.CornerRadiusPill),
        darkTint = true,
        elevation = 16.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (isMinimized) 0.dp else 6.dp, vertical = if (isMinimized) 0.dp else 5.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val minimizedTab = if (selectedTab in pillTabs) selectedTab else AppleMusicTab.HOME
            pillTabs.forEach { tab ->
                val isSelected = tab == selectedTab
                if (!isMinimized || tab == minimizedTab) {
                    val contentColor by animateColorAsState(
                        targetValue = if (isSelected) AppleMusicTokens.AccentPink else AppleMusicTokens.TextSecondary,
                        label = "tab_color"
                    )
                    val pillBackground by animateColorAsState(
                        targetValue = if (isSelected && !isMinimized) Color.White.copy(alpha = 0.14f) else Color.Transparent,
                        label = "tab_bg"
                    )
                    val interactionSource = remember { MutableInteractionSource() }

                    Box(
                        modifier = Modifier
                            .then(if (isMinimized) Modifier.fillMaxSize() else Modifier.weight(1f).fillMaxSize())
                            .clip(RoundedCornerShape(26.dp))
                            .background(pillBackground)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                onClick = {
                                    if (isMinimized) {
                                        onExpandFromMinimized()
                                    } else {
                                        onSelectTab(tab)
                                    }
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                tint = contentColor,
                                modifier = Modifier.size(22.dp)
                            )
                            if (!isMinimized) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = tab.label,
                                    color = contentColor,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * iOS 26–27 circular Liquid Glass Search button sitting beside the pill bottom bar.
 */
@Composable
fun AppleMusicSearchCircleButton(
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.90f else 1f,
        animationSpec = spring(
            dampingRatio = 0.70f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "search_circle_scale"
    )
    val iconTint by animateColorAsState(
        targetValue = if (isSelected) AppleMusicTokens.AccentPink else AppleMusicTokens.TextPrimary,
        label = "search_circle_tint"
    )

    LiquidGlassSurface(
        modifier = modifier
            .size(AppleMusicTokens.BottomBarHeight)
            .scale(scale)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        shape = CircleShape,
        darkTint = true,
        elevation = 16.dp
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = "Search",
                tint = iconTint,
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

/**
 * Reusable tab page scaffold with empty playlists and empty songs for UI-first phase.
 */
@Composable
fun ReusableBlankTabPage(
    title: String,
    sectionTitle: String,
    contentPadding: PaddingValues,
    onSongClick: (title: String, artist: String) -> Unit,
    onPlaylistClick: (title: String, subtitle: String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
    onProfileClick: () -> Unit = {}
) {
    val emptyPlaylists = remember(title) {
        List(5) { index -> "Empty Playlist ${index + 1}" to "$title Mix" }
    }
    val emptySongs = remember(title) {
        List(8) { index -> "Empty Track ${index + 1}" to "Artist ${index + 1}" }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 12.dp,
            bottom = contentPadding.calculateBottomPadding()
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    color = AppleMusicTokens.TextPrimary,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp
                )

                GlassIconButton(
                    icon = Icons.Rounded.Person,
                    contentDescription = "Profile",
                    onClick = onProfileClick,
                    size = 38.dp,
                    iconSize = 20.dp
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = sectionTitle,
                color = AppleMusicTokens.TextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
        }

        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(emptyPlaylists) { (playlistTitle, subtitle) ->
                    EmptyPlaylistCard(
                        title = playlistTitle,
                        subtitle = subtitle,
                        onClick = { onPlaylistClick(playlistTitle, subtitle) }
                    )
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Songs",
                color = AppleMusicTokens.TextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
        }

        items(emptySongs) { (songTitle, artist) ->
            EmptySongRow(
                title = songTitle,
                artist = artist,
                onClick = { onSongClick(songTitle, artist) }
            )
        }
    }
}

/**
 * Reusable Playlist Opening Page with Liquid Glass header, Play/Shuffle pills, and track list.
 */
@Composable
fun PlaylistDetailPage(
    title: String,
    subtitle: String,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onSongClick: (title: String, artist: String) -> Unit,
    liveSongs: List<OnlineSong> = emptyList(),
    isLoading: Boolean = false,
    isLibraryFolder: Boolean = false,
    isSavedInLibrary: Boolean = false,
    onToggleSaveInLibrary: (() -> Unit)? = null,
    onOnlineSongClick: (OnlineSong, List<OnlineSong>) -> Unit = { _, _ -> },
    onMoreClick: (String, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val fallbackTracks = remember(title) {
        List(8) { index -> "$title Track ${index + 1}" to "Artist ${index + 1}" }
    }
    val heroArtwork = liveSongs.firstOrNull()?.artworkUrl
        ?: ArtworkSmartCache.get("playlist:$title")
        ?: ArtworkSmartCache.get(title)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF141110)),
        contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            val playPlaylist: (Boolean) -> Unit = { shuffled ->
                val list = if (shuffled) liveSongs.shuffled() else liveSongs
                if (list.isNotEmpty()) onOnlineSongClick(list.first(), list)
                else onSongClick(fallbackTracks.first().first, fallbackTracks.first().second)
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(410.dp)
            ) {
                SeamlessMirrorHeroBackdrop(
                    artworkUrl = heroArtwork,
                    modifier = Modifier.fillMaxSize(),
                    topPadding = 0.dp,
                    bottomScrimColor = Color(0xFF141110),
                    bottomScrimAlpha = 0.96f
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            androidx.compose.ui.graphics.Brush.verticalGradient(
                                0.0f to Color.Black.copy(alpha = 0.28f),
                                0.42f to Color.Transparent,
                                0.74f to Color(0xCC141110),
                                1.0f to Color(0xFF141110)
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassIconButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        onClick = onBack,
                        size = 40.dp,
                        iconSize = 22.dp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (onToggleSaveInLibrary != null) {
                            GlassIconButton(
                                icon = if (isSavedInLibrary) Icons.Rounded.Check else Icons.Rounded.Add,
                                contentDescription = if (isSavedInLibrary) "In Library" else "Add to Library",
                                onClick = onToggleSaveInLibrary,
                                size = 40.dp,
                                iconSize = 20.dp,
                                tint = if (isSavedInLibrary) AppleMusicTokens.AccentPink else AppleMusicTokens.TextPrimary
                            )
                        }
                        GlassIconButton(
                            icon = Icons.Rounded.MoreHoriz,
                            contentDescription = "More",
                            onClick = { onMoreClick(title, subtitle) },
                            size = 40.dp,
                            iconSize = 20.dp
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = title,
                        color = AppleMusicTokens.TextPrimary,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = subtitle,
                        color = AppleMusicTokens.AccentPink,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GlassIconButton(
                            icon = Icons.Rounded.Shuffle,
                            contentDescription = "Shuffle",
                            onClick = { playPlaylist(true) },
                            size = 44.dp,
                            iconSize = 20.dp
                        )
                        Row(
                            modifier = Modifier
                                .height(46.dp)
                                .clip(RoundedCornerShape(23.dp))
                                .background(Color.White)
                                .clickable { playPlaylist(false) }
                                .padding(horizontal = 36.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Play", tint = Color.Black, modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Play", color = Color.Black, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        }
                        if (onToggleSaveInLibrary != null) {
                            GlassIconButton(
                                icon = if (isSavedInLibrary) Icons.Rounded.Check else Icons.Rounded.Add,
                                contentDescription = if (isSavedInLibrary) "In Library" else "Add to Library",
                                onClick = onToggleSaveInLibrary,
                                size = 44.dp,
                                iconSize = 20.dp,
                                tint = if (isSavedInLibrary) AppleMusicTokens.AccentPink else AppleMusicTokens.TextPrimary
                            )
                        }
                    }
                }
            }
        }

        if (isLoading && liveSongs.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = AppleMusicTokens.AccentPink, modifier = Modifier.size(28.dp))
                }
            }
        } else if (liveSongs.isNotEmpty()) {
            items(liveSongs) { song ->
                EmptySongRow(
                    title = song.title,
                    artist = song.artist,
                    artworkUrl = song.artworkUrl,
                    onClick = { onOnlineSongClick(song, liveSongs) },
                    onMoreClick = { onMoreClick(song.title, song.artist) },
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }
        } else if (isLibraryFolder) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No songs added yet",
                        color = AppleMusicTokens.TextTertiary,
                        fontSize = 15.sp
                    )
                }
            }
        } else {
            items(fallbackTracks) { (songTitle, artist) ->
                EmptySongRow(
                    title = songTitle,
                    artist = artist,
                    onClick = { onSongClick(songTitle, artist) },
                    onMoreClick = { onMoreClick(songTitle, artist) },
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }
        }
    }
}

/**
 * iOS 26–27 Apple Music Artist Page with full-bleed portrait, centered title,
 * (i) / Play / Star controls, Latest Release, Top Songs, and Albums.
 */
@Composable
fun ArtistDetailPage(
    artistName: String,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onSongClick: (title: String, artist: String) -> Unit,
    onPlaylistClick: (title: String, subtitle: String) -> Unit,
    artistPortraitUrl: String? = null,
    isSavedArtist: Boolean = false,
    onToggleSaveArtist: () -> Unit = {},
    liveSongs: List<OnlineSong> = emptyList(),
    isLoading: Boolean = false,
    onOnlineSongClick: (OnlineSong, List<OnlineSong>) -> Unit = { _, _ -> },
    onMoreClick: (String, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val fallbackSongs = remember(artistName) {
        List(5) { index -> "Top Song ${index + 1}" to artistName }
    }
    val albums = remember(artistName) {
        List(4) { index -> "Album ${index + 1}" to artistName }
    }
    val heroPortrait = artistPortraitUrl
        ?: liveSongs.firstOrNull()?.artworkUrl
        ?: ArtworkSmartCache.get("artist:$artistName")
        ?: ArtworkSmartCache.get(artistName)
    var showArtistInfo by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF141110)),
        contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Full-bleed iOS 27 Artist Hero Portrait + Controls
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(410.dp)
            ) {
                SeamlessMirrorHeroBackdrop(
                    artworkUrl = heroPortrait,
                    modifier = Modifier.fillMaxSize(),
                    topPadding = 0.dp,
                    bottomScrimColor = Color(0xFF141110),
                    bottomScrimAlpha = 0.96f
                )

                // Multi-stop smooth fade into dark background
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            androidx.compose.ui.graphics.Brush.verticalGradient(
                                0.0f to Color.Black.copy(alpha = 0.25f),
                                0.45f to Color.Transparent,
                                0.78f to Color(0xCC141110),
                                1.0f to Color(0xFF141110)
                            )
                        )
                )

                // Top Floating Glass Bar (< Back | ☆ & ...)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassIconButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        onClick = onBack,
                        size = 40.dp,
                        iconSize = 22.dp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GlassIconButton(
                            icon = if (isSavedArtist) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            contentDescription = "Favorite Artist",
                            onClick = onToggleSaveArtist,
                            size = 40.dp,
                            iconSize = 20.dp,
                            tint = if (isSavedArtist) AppleMusicTokens.AccentPink else AppleMusicTokens.TextPrimary
                        )
                        GlassIconButton(
                            icon = Icons.Rounded.MoreHoriz,
                            contentDescription = "More",
                            onClick = { onMoreClick(artistName, "Artist") },
                            size = 40.dp,
                            iconSize = 20.dp
                        )
                    }
                }

                // Centered Artist Name + (i) / White Play / Shuffle Row
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = artistName,
                        color = AppleMusicTokens.TextPrimary,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.6).sp
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    val playTracks: (Boolean) -> Unit = { shuffled ->
                        val list = if (shuffled) liveSongs.shuffled() else liveSongs
                        if (list.isNotEmpty()) onOnlineSongClick(list.first(), list)
                        else onSongClick(fallbackSongs.first().first, artistName)
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GlassIconButton(
                            icon = Icons.Rounded.Info,
                            contentDescription = "Artist Info",
                            onClick = { showArtistInfo = true },
                            size = 44.dp,
                            iconSize = 20.dp
                        )
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                                .clickable { playTracks(false) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Play",
                                tint = Color.Black,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        GlassIconButton(
                            icon = Icons.Rounded.Shuffle,
                            contentDescription = "Shuffle Artist",
                            onClick = { playTracks(true) },
                            size = 44.dp,
                            iconSize = 20.dp
                        )
                    }
                }
            }
        }

        // Latest Release Compact Card (if live songs exist)
        liveSongs.firstOrNull()?.let { latest ->
            item {
                LiquidGlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .clickable { onOnlineSongClick(latest, liveSongs) },
                    shape = RoundedCornerShape(18.dp),
                    darkTint = true
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        EmptyArtworkPlaceholder(
                            modifier = Modifier.size(64.dp),
                            artworkUrl = latest.artworkUrl,
                            cornerRadius = 12.dp,
                            iconSize = 26.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "LATEST RELEASE",
                                color = AppleMusicTokens.TextTertiary,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp
                            )
                            Text(
                                text = latest.title,
                                color = AppleMusicTokens.TextPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                            Text(
                                text = latest.artist,
                                color = AppleMusicTokens.TextSecondary,
                                fontSize = 13.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        item {
            AppleMusicSectionHeader(
                title = "Top Songs",
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }

        if (isLoading && liveSongs.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = AppleMusicTokens.AccentPink, modifier = Modifier.size(28.dp))
                }
            }
        } else if (liveSongs.isNotEmpty()) {
            items(liveSongs) { song ->
                EmptySongRow(
                    title = song.title,
                    artist = song.artist,
                    artworkUrl = song.artworkUrl,
                    onClick = { onOnlineSongClick(song, liveSongs) },
                    onMoreClick = { onMoreClick(song.title, song.artist) },
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }
        } else {
            items(fallbackSongs) { (songTitle, artist) ->
                EmptySongRow(
                    title = songTitle,
                    artist = artist,
                    onClick = { onSongClick(songTitle, artist) },
                    onMoreClick = { onMoreClick(songTitle, artist) },
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(6.dp))
            AppleMusicSectionHeader(
                title = "Albums",
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }

        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(albums) { (albumTitle, artist) ->
                    EmptyPlaylistCard(
                        title = albumTitle,
                        subtitle = artist,
                        onClick = { onPlaylistClick(albumTitle, artist) }
                    )
                }
            }
        }
    }

        // iOS 27 Artist Info Popover
        if (showArtistInfo) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .clickable { showArtistInfo = false },
                contentAlignment = Alignment.Center
            ) {
                LiquidGlassSurface(
                    modifier = Modifier
                        .fillMaxWidth(0.84f)
                        .clickable { showArtistInfo = false },
                    shape = RoundedCornerShape(24.dp),
                    darkTint = true,
                    elevation = 20.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        EmptyArtworkPlaceholder(
                            modifier = Modifier.size(72.dp),
                            artworkUrl = heroPortrait,
                            cornerRadius = 36.dp,
                            iconSize = 30.dp
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = artistName,
                            color = AppleMusicTokens.TextPrimary,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (liveSongs.isNotEmpty()) {
                                "YouTube Music Artist • ${liveSongs.size} Top Tracks"
                            } else {
                                "YouTube Music Artist"
                            },
                            color = AppleMusicTokens.TextSecondary,
                            fontSize = 13.5.sp
                        )
                    }
                }
            }
        }
    }
}

/**
 * Reusable Library Collection Page for saved Albums, Playlists, and Artists.
 */
@Composable
fun LibraryCollectionPage(
    title: String,
    itemsList: List<Pair<String, String>>,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onItemClick: (String, String) -> Unit,
    onRemoveItem: (Pair<String, String>) -> Unit,
    isArtistCollection: Boolean = false,
    onImportLink: ((url: String, customTitle: String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val rows = remember(itemsList) { itemsList.chunked(2) }
    var showImportDialog by remember { mutableStateOf(false) }
    var importUrl by remember { mutableStateOf("") }
    var importTitle by remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 12.dp,
            bottom = contentPadding.calculateBottomPadding()
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    onClick = onBack,
                    size = 40.dp,
                    iconSize = 22.dp
                )
                if (onImportLink != null) {
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(20.dp),
                        darkTint = false,
                        elevation = 0.dp,
                        modifier = Modifier.clickable { showImportDialog = !showImportDialog }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = AppleMusicTokens.TextPrimary, modifier = Modifier.size(18.dp))
                            Text("Import YT Link", color = AppleMusicTokens.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = title,
                color = AppleMusicTokens.TextPrimary,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold
            )
        }

        if (showImportDialog && onImportLink != null) {
            item {
                LiquidGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    darkTint = true,
                    elevation = 0.dp
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Import from YouTube Music Link",
                            color = AppleMusicTokens.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        androidx.compose.material3.OutlinedTextField(
                            value = importUrl,
                            onValueChange = { importUrl = it },
                            placeholder = { Text("Paste music.youtube.com link", fontSize = 13.sp) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        androidx.compose.material3.OutlinedTextField(
                            value = importTitle,
                            onValueChange = { importTitle = it },
                            placeholder = { Text("Name (optional)", fontSize = 13.sp) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Cancel",
                                color = AppleMusicTokens.TextSecondary,
                                fontSize = 14.sp,
                                modifier = Modifier
                                    .clickable { showImportDialog = false }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                            LiquidGlassSurface(
                                shape = RoundedCornerShape(16.dp),
                                darkTint = false,
                                elevation = 0.dp,
                                modifier = Modifier.clickable {
                                    if (importUrl.isNotBlank()) {
                                        onImportLink(importUrl.trim(), importTitle.trim())
                                        importUrl = ""
                                        importTitle = ""
                                        showImportDialog = false
                                    }
                                }
                            ) {
                                Text(
                                    text = "Import",
                                    color = AppleMusicTokens.TextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (itemsList.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No $title added yet",
                        color = AppleMusicTokens.TextTertiary,
                        fontSize = 15.sp
                    )
                }
            }
        } else {
            items(rows) { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    pair.forEach { itemPair ->
                        val (itemTitle, itemSub) = itemPair
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onItemClick(itemTitle, itemSub) },
                            horizontalAlignment = if (isArtistCollection) Alignment.CenterHorizontally else Alignment.Start
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                            ) {
                                EmptyArtworkPlaceholder(
                                    modifier = Modifier.fillMaxSize(),
                                    artworkUrl = (if (isArtistCollection) itemSub.takeIf { it.startsWith("http") } else null)
                                        ?: ArtworkSmartCache.get(if (isArtistCollection) "artist:$itemTitle" else "playlist:$itemTitle")
                                        ?: ArtworkSmartCache.get(itemTitle),
                                    cornerRadius = if (isArtistCollection) 100.dp else 12.dp,
                                    iconSize = 48.dp
                                )
                                GlassIconButton(
                                    icon = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Remove",
                                    onClick = { onRemoveItem(itemPair) },
                                    size = 32.dp,
                                    iconSize = 17.dp,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = itemTitle,
                                color = AppleMusicTokens.TextPrimary,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                            if (!isArtistCollection) {
                                Text(
                                    text = itemSub,
                                    color = AppleMusicTokens.TextSecondary,
                                    fontSize = 12.5.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/**
 * Reusable Apple Music "See All" Page opened when tapping any `>` section header.
 */
@Composable
fun SectionSeeAllPage(
    sectionTitle: String,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onItemClick: (title: String, subtitle: String) -> Unit,
    liveSongs: List<OnlineSong> = emptyList(),
    liveArtists: List<Pair<String, String?>> = emptyList(),
    onOnlineSongClick: (OnlineSong, List<OnlineSong>) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val isArtistSection = sectionTitle.contains("Artist", ignoreCase = true)
    val isPlaylistSection = sectionTitle.contains("Playlist", ignoreCase = true) ||
        sectionTitle.contains("Station", ignoreCase = true) ||
        sectionTitle.contains("Mood", ignoreCase = true)
    val displayItems: List<Triple<String, String, String?>> = remember(sectionTitle, liveSongs, liveArtists) {
        when {
            isArtistSection && liveArtists.isNotEmpty() ->
                liveArtists.map { (name, url) -> Triple(name, "Artist", url) }
            isPlaylistSection -> {
                val playlistTitles = when {
                    sectionTitle.contains("Made for You", ignoreCase = true) -> listOf(
                        "Chill Mix", "Favorites Mix", "New Music Mix", "Get Up! Mix",
                        "Focus Flow", "Late Night Vibes", "Acoustic Mornings", "Feel Good Mix",
                        "Deep Cuts", "Weekend Replay"
                    )
                    sectionTitle.contains("Station", ignoreCase = true) -> listOf(
                        "Pop Hits Radio", "Chillwave Radio", "Hip-Hop Beats Radio", "Indie Rock Radio",
                        "Lo-Fi Study Radio", "Workout Energy Radio", "90s Throwback Radio", "R&B Soul Radio",
                        "Electronic Dance Radio", "Acoustic Cafe Radio"
                    )
                    sectionTitle.contains("Updated", ignoreCase = true) -> listOf(
                        "Today's Hits", "New Music Daily", "Viral Hits", "A-List Pop",
                        "Rap Life", "R&B Now", "Alpha", "alt.ctrl",
                        "danceXL", "Pure Throwback"
                    )
                    sectionTitle.contains("Mood", ignoreCase = true) -> listOf(
                        "Chill", "Focus", "Workout", "Party",
                        "Sleep", "Romance", "Feel Good", "Commute",
                        "Sad", "Energize"
                    )
                    else -> listOf(
                        "Essential Pop", "Midnight Drive", "Pure Focus", "Golden Hour",
                        "Sunday Morning", "Gym Motivation", "Indie Essentials", "Classic Rock",
                        "Acoustic Sessions", "Summer Anthems"
                    )
                }
                val subtitleLabel = when {
                    sectionTitle.contains("Station", ignoreCase = true) -> "Station • YouTube Music"
                    sectionTitle.contains("Mood", ignoreCase = true) -> "Mood & Genre • YouTube Music"
                    else -> "Playlist • YouTube Music"
                }
                playlistTitles.mapIndexed { index, name ->
                    val art = liveSongs.getOrNull(index)?.artworkUrl
                    Triple(name, subtitleLabel, art)
                }
            }
            !isArtistSection && liveSongs.isNotEmpty() ->
                liveSongs.map { song -> Triple(song.title, song.artist, song.artworkUrl) }
            else -> List(10) { index ->
                if (isArtistSection) Triple("Artist ${index + 1}", "Artist", null)
                else Triple("$sectionTitle ${index + 1}", "Apple Music", null)
            }
        }
    }
    val rows = remember(displayItems) { displayItems.chunked(2) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 12.dp,
            bottom = contentPadding.calculateBottomPadding()
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    onClick = onBack,
                    size = 40.dp,
                    iconSize = 22.dp
                )
            }
        }

        item {
            Text(
                text = sectionTitle,
                color = AppleMusicTokens.TextPrimary,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.4).sp
            )
        }

        items(rows) { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                pair.forEach { (title, subtitle, artworkUrl) ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                val matchedSong = if (!isArtistSection && !isPlaylistSection) {
                                    liveSongs.firstOrNull { it.title == title && it.artist == subtitle }
                                } else null
                                if (matchedSong != null) {
                                    onOnlineSongClick(matchedSong, liveSongs)
                                } else {
                                    onItemClick(title, subtitle)
                                }
                            },
                        horizontalAlignment = if (isArtistSection) Alignment.CenterHorizontally else Alignment.Start
                    ) {
                        EmptyArtworkPlaceholder(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f),
                            artworkUrl = artworkUrl,
                            cornerRadius = if (isArtistSection) 100.dp else 12.dp,
                            iconSize = 48.dp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = title,
                            color = AppleMusicTokens.TextPrimary,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                        if (!isArtistSection) {
                            Text(
                                text = subtitle,
                                color = AppleMusicTokens.TextSecondary,
                                fontSize = 12.5.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
                if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
fun AppleMusicSettingsPage(
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    playerStyle: String = "iOS 27",
    onPlayerStyleChange: (String) -> Unit = {},
    dynamicColorsEnabled: Boolean = true,
    onDynamicColorsChange: (Boolean) -> Unit = {},
    lyricBlurEnabled: Boolean = true,
    onLyricBlurChange: (Boolean) -> Unit = {},
    lyricSize: String = "Medium",
    onLyricSizeChange: (String) -> Unit = {},
    onOpenPartyMode: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var audioQuality by remember { mutableStateOf("Lossless (ALAC)") }
    var dolbyAtmos by remember { mutableStateOf(true) }
    var animatedArt by remember { mutableStateOf(true) }
    var crossfade by remember { mutableStateOf(false) }
    var styleMenuExpanded by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 12.dp,
            bottom = contentPadding.calculateBottomPadding()
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    onClick = onBack,
                    size = 40.dp,
                    iconSize = 22.dp
                )
            }
        }

        item {
            Text(
                text = "Settings",
                color = AppleMusicTokens.TextPrimary,
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp
            )
        }

        item {
            LiquidGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Playback",
                        color = AppleMusicTokens.TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                audioQuality = if (audioQuality == "Lossless (ALAC)") "High Quality (AAC)" else "Lossless (ALAC)"
                            }
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Audio Quality", color = AppleMusicTokens.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        Text(audioQuality, color = AppleMusicTokens.TextSecondary, fontSize = 14.sp)
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(Color.White.copy(alpha = 0.12f)))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { dolbyAtmos = !dolbyAtmos }
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Dolby Atmos", color = AppleMusicTokens.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        Text(if (dolbyAtmos) "Automatic" else "Off", color = AppleMusicTokens.TextSecondary, fontSize = 14.sp)
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(Color.White.copy(alpha = 0.12f)))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { crossfade = !crossfade }
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Crossfade", color = AppleMusicTokens.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        Text(if (crossfade) "On" else "Off", color = AppleMusicTokens.TextSecondary, fontSize = 14.sp)
                    }
                }
            }
        }

        item {
            LiquidGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Appearance & Streaming",
                        color = AppleMusicTokens.TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { animatedArt = !animatedArt }
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Animated Cover Art", color = AppleMusicTokens.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        Text(if (animatedArt) "On" else "Off", color = AppleMusicTokens.TextSecondary, fontSize = 14.sp)
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(Color.White.copy(alpha = 0.12f)))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { styleMenuExpanded = !styleMenuExpanded }
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Fullscreen Player", color = AppleMusicTokens.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        Text(
                            text = if (styleMenuExpanded) "$playerStyle ▴" else "$playerStyle ▾",
                            color = AppleMusicTokens.AccentPink,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (styleMenuExpanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.06f))
                                .padding(4.dp)
                        ) {
                            listOf("iOS 27" to "iOS 27 Immersive", "iOS 26" to "iOS 26 Classic").forEach { (key, label) ->
                                val selected = playerStyle == key
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (selected) AppleMusicTokens.AccentPink.copy(alpha = 0.18f) else Color.Transparent)
                                        .clickable {
                                            onPlayerStyleChange(key)
                                            styleMenuExpanded = false
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = label,
                                        color = if (selected) AppleMusicTokens.AccentPink else AppleMusicTokens.TextPrimary,
                                        fontSize = 14.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                    if (selected) {
                                        Icon(Icons.Rounded.Check, contentDescription = null, tint = AppleMusicTokens.AccentPink, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(Color.White.copy(alpha = 0.12f)))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onDynamicColorsChange(!dynamicColorsEnabled) }
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Dynamic Artwork Colors", color = AppleMusicTokens.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        Text(if (dynamicColorsEnabled) "On" else "Off", color = AppleMusicTokens.TextSecondary, fontSize = 14.sp)
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(Color.White.copy(alpha = 0.12f)))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onLyricBlurChange(!lyricBlurEnabled) }
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Lyric Blur", color = AppleMusicTokens.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        Text(if (lyricBlurEnabled) "On" else "Off", color = AppleMusicTokens.TextSecondary, fontSize = 14.sp)
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(Color.White.copy(alpha = 0.12f)))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val next = when (lyricSize) {
                                    "Small" -> "Medium"
                                    "Medium" -> "Large"
                                    else -> "Small"
                                }
                                onLyricSizeChange(next)
                            }
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Lyric Display Size", color = AppleMusicTokens.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        Text(lyricSize, color = AppleMusicTokens.AccentPink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(Color.White.copy(alpha = 0.12f)))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenPartyMode() }
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Party Mode", color = AppleMusicTokens.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        Text("Offline & Online ›", color = AppleMusicTokens.AccentPink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(Color.White.copy(alpha = 0.12f)))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Streaming Source", color = AppleMusicTokens.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        Text("YouTube Music", color = AppleMusicTokens.TextSecondary, fontSize = 14.sp)
                    }
                }
            }
        }

        item {
            LiquidGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "About",
                        color = AppleMusicTokens.TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("App", color = AppleMusicTokens.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        Text("Aura Music", color = AppleMusicTokens.TextSecondary, fontSize = 14.sp)
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(Color.White.copy(alpha = 0.12f)))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Version", color = AppleMusicTokens.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        Text(com.aman.auramusic.BuildConfig.VERSION_NAME, color = AppleMusicTokens.TextSecondary, fontSize = 14.sp)
                    }
                }
            }
        }
    }
}
