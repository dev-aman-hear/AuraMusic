package com.aman.auramusic.ui.applemusic

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import com.aman.auramusic.online.model.OnlineSong
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Rich Apple Music–style New tab with Featured Hero banners, Latest Releases,
 * Top 100 Charts, and Moods & Genres.
 */
@Composable
fun AppleMusicNewPage(
    contentPadding: PaddingValues,
    onSongClick: (title: String, artist: String) -> Unit,
    onPlaylistClick: (title: String, subtitle: String) -> Unit,
    liveSongs: List<OnlineSong> = emptyList(),
    featuredSongs: List<OnlineSong> = emptyList(),
    latestReleaseSongs: List<OnlineSong> = emptyList(),
    musicVideoSongs: List<OnlineSong> = emptyList(),
    onOnlineSongClick: (OnlineSong, List<OnlineSong>) -> Unit = { _, _ -> },
    onMoreClick: (String, String) -> Unit = { _, _ -> },
    onSectionClick: (String) -> Unit = {},
    onScrollMinimizeChange: (Boolean) -> Unit = {},
    onProfileClick: () -> Unit = {},
    listState: androidx.compose.foundation.lazy.LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) {
            keyboardController?.hide()
            focusManager.clearFocus()
        }
    }
    ScrollMinimizeEffect(listState = listState, onScrollMinimizeChange = onScrollMinimizeChange)
    val featuredBanners = remember {
        listOf(
            Triple("NEW ALBUM", "Hurry Up Tomorrow", "The Weeknd"),
            Triple("SPATIAL AUDIO", "Short n' Sweet", "Sabrina Carpenter"),
            Triple("LIVE SESSION", "Aura Acoustic Live", "Various Artists")
        )
    }

    val latestReleases = remember {
        listOf(
            Triple("Starlight", "Muse", listOf(Color(0xFF4A00E0), Color(0xFF8E2DE2))),
            Triple("Afterglow", "Ed Sheeran", listOf(Color(0xFFFF512F), Color(0xFFDD2476))),
            Triple("Blue Skies", "Lenka", listOf(Color(0xFF2193B0), Color(0xFF6DD5ED))),
            Triple("Horizon", "ODESZA", listOf(Color(0xFF134E5E), Color(0xFF71B280)))
        )
    }

    val chartSongs = remember {
        listOf(
            "Choosin' Texas" to "Ella Langley",
            "Jezus STFU" to "Drake",
            "Dead First" to "Lil Baby",
            "Spend It" to "Yung Miami",
            "Bittersweet" to "Sabrina Carpenter",
            "30 Cigarettes" to "Morgan Wallen"
        )
    }

    val updatedPlaylists = remember {
        listOf(
            Triple("New Music Daily", "Apple Music Pop", listOf(Color(0xFFFA2D48), Color(0xFFFF6B81))),
            Triple("Today's Hits", "Pop & Dance", listOf(Color(0xFF2E7CF6), Color(0xFF56CCF2))),
            Triple("R&B Now", "Smooth & Soulful", listOf(Color(0xFF8E2DE2), Color(0xFF4A00E0))),
            Triple("Rap Life", "Hip-Hop & Trap", listOf(Color(0xFFF5A623), Color(0xFFD06A12)))
        )
    }

    val musicVideos = remember {
        listOf(
            Triple("Midnight City (Official Video)", "M83", listOf(Color(0xFF141E30), Color(0xFF243B55))),
            Triple("Blinding Lights (Live)", "The Weeknd", listOf(Color(0xFFC31432), Color(0xFF240B36))),
            Triple("Levitating (Visual)", "Dua Lipa", listOf(Color(0xFF654EA3), Color(0xFFEAAFC8)))
        )
    }

    val moods = remember {
        listOf(
            "Feel Good" to listOf(Color(0xFFF7971E), Color(0xFFFFD200)),
            "Chill" to listOf(Color(0xFF11998E), Color(0xFF38EF7D)),
            "Party" to listOf(Color(0xFFFF416C), Color(0xFFFF4B2B)),
            "Workout" to listOf(Color(0xFF4776E6), Color(0xFF8E54E9))
        ).chunked(2)
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            top = 12.dp,
            bottom = contentPadding.calculateBottomPadding()
        ),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "New",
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

        // Featured Editorial Banners (exact Apple Music proportions)
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                val featuredFeed = featuredSongs.ifEmpty { liveSongs }
                if (featuredFeed.isNotEmpty()) {
                    items(featuredFeed.take(5)) { song ->
                        Column(
                            modifier = Modifier
                                .width(316.dp)
                                .clickable { onOnlineSongClick(song, featuredFeed) }
                        ) {
                            Text(
                                text = "NEW RELEASE",
                                color = AppleMusicTokens.TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp
                            )
                            Text(
                                text = song.title,
                                color = AppleMusicTokens.TextPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = song.artist,
                                color = AppleMusicTokens.TextSecondary,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            EmptyArtworkPlaceholder(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(200.dp),
                                artworkUrl = song.artworkUrl,
                                cornerRadius = 14.dp,
                                iconSize = 56.dp
                            )
                        }
                    }
                } else {
                    items(featuredBanners) { (badge, title, artist) ->
                        Column(
                            modifier = Modifier
                                .width(316.dp)
                                .clickable { onPlaylistClick(title, artist) }
                        ) {
                            Text(
                                text = badge,
                                color = AppleMusicTokens.TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp
                            )
                            Text(
                                text = title,
                                color = AppleMusicTokens.TextPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = artist,
                                color = AppleMusicTokens.TextSecondary,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            EmptyArtworkPlaceholder(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(200.dp),
                                cornerRadius = 14.dp,
                                iconSize = 56.dp
                            )
                        }
                    }
                }
            }
        }

        // Latest Releases
        item {
            Column {
                AppleMusicSectionHeader(
                    title = "Latest Releases",
                    onClick = { onSectionClick("Latest Releases") },
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    val latestFeed = latestReleaseSongs.ifEmpty { liveSongs }
                    if (latestFeed.isNotEmpty()) {
                        items(latestFeed.take(8)) { song ->
                            BigSquareArtworkCard(
                                title = song.title,
                                subtitle = song.artist,
                                artworkUrl = song.artworkUrl,
                                onClick = { onOnlineSongClick(song, latestFeed) }
                            )
                        }
                    } else {
                        items(latestReleases) { (title, artist, colors) ->
                            BigSquareArtworkCard(
                                title = title,
                                subtitle = artist,
                                gradientColors = colors,
                                onClick = { onSongClick(title, artist) }
                            )
                        }
                    }
                }
            }
        }

        // Top Charts Card (vibrant crimson-pink gradient like iOS 26/27 reference!)
        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xFFFA2D48),
                                    Color(0xFFD61E3A)
                                )
                            )
                        )
                        .padding(16.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onSectionClick("Top 100: Global") },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Top 100: Global",
                                color = Color.White,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "See All >",
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        val displayChart = if (liveSongs.isNotEmpty()) liveSongs.take(6) else emptyList()
                        if (displayChart.isNotEmpty()) {
                            displayChart.forEachIndexed { index, song ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onOnlineSongClick(song, liveSongs) }
                                        .padding(vertical = 7.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${index + 1}",
                                        color = Color.White.copy(alpha = 0.85f),
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.width(24.dp)
                                    )
                                    EmptyArtworkPlaceholder(
                                        modifier = Modifier.size(44.dp),
                                        artworkUrl = song.artworkUrl,
                                        cornerRadius = 8.dp,
                                        iconSize = 20.dp
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = song.title,
                                            color = Color.White,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = song.artist,
                                            color = Color.White.copy(alpha = 0.78f),
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    GlassIconButton(
                                        icon = Icons.Rounded.MoreHoriz,
                                        contentDescription = "More",
                                        onClick = { onMoreClick(song.title, song.artist) },
                                        size = 32.dp,
                                        iconSize = 18.dp,
                                        showGlassBackground = false,
                                        tint = Color.White.copy(alpha = 0.8f)
                                    )
                                }
                                if (index < displayChart.lastIndex) {
                                    HorizontalDivider(
                                        color = Color.White.copy(alpha = 0.18f),
                                        modifier = Modifier.padding(start = 80.dp)
                                    )
                                }
                            }
                        } else {
                            chartSongs.forEachIndexed { index, (songTitle, artist) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onSongClick(songTitle, artist) }
                                        .padding(vertical = 7.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${index + 1}",
                                        color = Color.White.copy(alpha = 0.85f),
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.width(24.dp)
                                    )
                                    EmptyArtworkPlaceholder(
                                        modifier = Modifier.size(44.dp),
                                        cornerRadius = 8.dp,
                                        iconSize = 20.dp
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = songTitle,
                                            color = Color.White,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = artist,
                                            color = Color.White.copy(alpha = 0.78f),
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (index < chartSongs.lastIndex) {
                                    HorizontalDivider(
                                        color = Color.White.copy(alpha = 0.18f),
                                        modifier = Modifier.padding(start = 80.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Updated Playlists
        item {
            Column {
                AppleMusicSectionHeader(
                    title = "Updated Playlists",
                    onClick = { onSectionClick("Updated Playlists") },
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(updatedPlaylists) { (title, subtitle, colors) ->
                        BigSquareArtworkCard(
                            title = title,
                            subtitle = subtitle,
                            gradientColors = colors,
                            onClick = { onPlaylistClick(title, subtitle) }
                        )
                    }
                }
            }
        }

        // Music Videos (16:9 wide cards)
        item {
            Column {
                AppleMusicSectionHeader(
                    title = "Music Videos",
                    onClick = { onSectionClick("Music Videos") },
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    val videoFeed = musicVideoSongs.ifEmpty { liveSongs }
                    if (videoFeed.isNotEmpty()) {
                        items(videoFeed.take(8)) { song ->
                            Column(
                                modifier = Modifier
                                    .width(248.dp)
                                    .clickable { onOnlineSongClick(song, videoFeed) }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(140.dp)
                                        .clip(RoundedCornerShape(14.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    EmptyArtworkPlaceholder(
                                        modifier = Modifier.fillMaxSize(),
                                        artworkUrl = song.artworkUrl,
                                        cornerRadius = 14.dp,
                                        iconSize = 44.dp
                                    )
                                    GlassIconButton(
                                        icon = Icons.Rounded.PlayArrow,
                                        contentDescription = "Play video",
                                        onClick = { onOnlineSongClick(song, liveSongs) },
                                        size = 44.dp,
                                        iconSize = 26.dp
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = song.title,
                                    color = AppleMusicTokens.TextPrimary,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = song.artist,
                                    color = AppleMusicTokens.TextSecondary,
                                    fontSize = 12.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    } else {
                        items(musicVideos) { (title, artist, colors) ->
                            Column(
                                modifier = Modifier
                                    .width(248.dp)
                                    .clickable { onSongClick(title, artist) }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(140.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Brush.linearGradient(colors)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    GlassIconButton(
                                        icon = Icons.Rounded.PlayArrow,
                                        contentDescription = "Play video",
                                        onClick = { onSongClick(title, artist) },
                                        size = 44.dp,
                                        iconSize = 26.dp
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = title,
                                    color = AppleMusicTokens.TextPrimary,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = artist,
                                    color = AppleMusicTokens.TextSecondary,
                                    fontSize = 12.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Moods & Genres
        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                AppleMusicSectionHeader(
                    title = "Moods & Genres",
                    onClick = { onSectionClick("Moods & Genres") }
                )
                Spacer(modifier = Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    moods.forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            pair.forEach { (title, colors) ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(84.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Brush.linearGradient(colors))
                                        .clickable { onPlaylistClick(title, "Mood & Genre") }
                                        .padding(14.dp)
                                ) {
                                    Text(
                                        text = title,
                                        color = Color.White,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.align(Alignment.BottomStart)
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

private data class LibraryCategoryRow(
    val label: String,
    val icon: ImageVector
)

/**
 * Rich Apple Music–style Library tab with category rows and a 2-column Recently Added grid.
 */
@Composable
fun AppleMusicLibraryPage(
    contentPadding: PaddingValues,
    onPlaylistClick: (title: String, subtitle: String) -> Unit,
    onCategoryClick: (String) -> Unit = {},
    likedSongs: List<OnlineSong> = emptyList(),
    onOpenLikedSongs: () -> Unit = {},
    onScrollMinimizeChange: (Boolean) -> Unit = {},
    onProfileClick: () -> Unit = {},
    listState: androidx.compose.foundation.lazy.LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier
) {
    ScrollMinimizeEffect(listState = listState, onScrollMinimizeChange = onScrollMinimizeChange)
    val categories = remember {
        listOf(
            LibraryCategoryRow("Playlists", Icons.AutoMirrored.Rounded.QueueMusic),
            LibraryCategoryRow("Artists", Icons.Rounded.Person),
            LibraryCategoryRow("Albums", Icons.Rounded.Album),
            LibraryCategoryRow("Songs", Icons.Rounded.MusicNote),
            LibraryCategoryRow("Downloaded", Icons.Rounded.DownloadDone)
        )
    }

    val defaultPlaylists = remember {
        androidx.compose.runtime.mutableStateListOf(
            Triple("Night Drive", "Playlist", listOf(Color(0xFF141E30), Color(0xFF243B55))),
            Triple("Workout Pump", "Playlist", listOf(Color(0xFFFF5F6D), Color(0xFFFFC371))),
            Triple("Acoustic Chill", "Album", listOf(Color(0xFF11998E), Color(0xFF38EF7D))),
            Triple("Indie Gems", "Playlist", listOf(Color(0xFF654EA3), Color(0xFFEAAFC8))),
            Triple("Focus Beats", "Playlist", listOf(Color(0xFF2193B0), Color(0xFF6DD5ED)))
        )
    }
    var isEditing by remember { mutableStateOf(false) }
    val rows = defaultPlaylists.chunked(2)

    LazyColumn(
        state = listState,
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
                Text(
                    text = "Library",
                    color = AppleMusicTokens.TextPrimary,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (defaultPlaylists.isNotEmpty()) {
                        LiquidGlassSurface(
                            shape = RoundedCornerShape(18.dp),
                            darkTint = false,
                            elevation = 0.dp,
                            modifier = Modifier.clickable { isEditing = !isEditing }
                        ) {
                            Text(
                                text = if (isEditing) "Done" else "Edit",
                                color = AppleMusicTokens.AccentPink,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                    GlassIconButton(
                        icon = Icons.Rounded.Person,
                        contentDescription = "Profile",
                        onClick = onProfileClick,
                        size = 38.dp,
                        iconSize = 20.dp
                    )
                }
            }
        }

        // Category Rows
        item {
            LiquidGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                darkTint = true
            ) {
                Column {
                    categories.forEachIndexed { index, category ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onCategoryClick(category.label) }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = category.icon,
                                contentDescription = category.label,
                                tint = AppleMusicTokens.AccentPink,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Text(
                                text = category.label,
                                color = AppleMusicTokens.TextPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = AppleMusicTokens.TextTertiary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        if (index < categories.lastIndex) {
                            HorizontalDivider(
                                color = Color.White.copy(alpha = 0.08f),
                                modifier = Modifier.padding(start = 54.dp)
                            )
                        }
                    }
                }
            }
        }

        // Liked Songs Folder (starts empty: 0 Songs)
        item {
            LiquidGlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenLikedSongs() },
                shape = RoundedCornerShape(20.dp),
                darkTint = true
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFFFA2D48), Color(0xFFFF375F))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = "Liked Songs",
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Liked Songs",
                            color = AppleMusicTokens.TextPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${likedSongs.size} Songs",
                            color = AppleMusicTokens.TextSecondary,
                            fontSize = 13.sp
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = AppleMusicTokens.TextTertiary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        if (defaultPlaylists.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Recently Added",
                    color = AppleMusicTokens.TextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // 2-Column Grid of Removable Playlists
            items(rows) { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    pair.forEach { itemTriple ->
                        val (title, subtitle, colors) = itemTriple
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    if (!isEditing) onPlaylistClick(title, subtitle)
                                }
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(166.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Brush.linearGradient(colors))
                            ) {
                                Text(
                                    text = "Aura Music",
                                    color = Color.White.copy(alpha = 0.8f),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(12.dp)
                                )
                                if (isEditing) {
                                    GlassIconButton(
                                        icon = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Remove playlist",
                                        onClick = { defaultPlaylists.remove(itemTriple) },
                                        size = 34.dp,
                                        iconSize = 18.dp,
                                        tint = Color.White,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(8.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = title,
                                color = AppleMusicTokens.TextPrimary,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = subtitle,
                                color = AppleMusicTokens.TextSecondary,
                                fontSize = 12.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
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
 * Apple Music–style Search tab with Liquid Glass search bar, scope pills, and 2-column Browse Categories.
 */
@Composable
fun AppleMusicSearchPage(
    contentPadding: PaddingValues,
    onCategoryClick: (title: String, subtitle: String) -> Unit,
    searchQuery: String = "",
    onSearchQueryChange: (String) -> Unit = {},
    searchResults: List<OnlineSong> = emptyList(),
    isSearching: Boolean = false,
    onOnlineSongClick: (OnlineSong, List<OnlineSong>) -> Unit = { _, _ -> },
    onMoreClick: (String, String) -> Unit = { _, _ -> },
    onArtistClick: (String) -> Unit = {},
    onScrollMinimizeChange: (Boolean) -> Unit = {},
    onProfileClick: () -> Unit = {},
    listState: androidx.compose.foundation.lazy.LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier
) {
    var searchFilter by remember { mutableStateOf("All") }
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) {
            keyboardController?.hide()
            focusManager.clearFocus()
        }
    }
    ScrollMinimizeEffect(listState = listState, onScrollMinimizeChange = onScrollMinimizeChange)
    val categories = remember {
        listOf(
            "Spatial Audio" to listOf(Color(0xFF4A00E0), Color(0xFF8E2DE2)),
            "Charts" to listOf(Color(0xFFFA2D48), Color(0xFFFF375F)),
            "Pop" to listOf(Color(0xFF2E7CF6), Color(0xFF56CCF2)),
            "Hip-Hop" to listOf(Color(0xFFF5A623), Color(0xFFD06A12)),
            "Chill" to listOf(Color(0xFF11998E), Color(0xFF38EF7D)),
            "R&B" to listOf(Color(0xFF8E2DE2), Color(0xFFE94057)),
            "Electronic" to listOf(Color(0xFF00B4DB), Color(0xFF0083B0)),
            "Indie" to listOf(Color(0xFF654EA3), Color(0xFFEAAFC8))
        )
    }
    val rows = remember(categories) { categories.chunked(2) }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 12.dp,
            bottom = contentPadding.calculateBottomPadding()
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Search",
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

        // Liquid Glass Search Bar (Live YouTube Music Search)
        item {
            LiquidGlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(14.dp),
                darkTint = false
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = AppleMusicTokens.TextTertiary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Search YouTube Music...",
                                color = AppleMusicTokens.TextTertiary,
                                fontSize = 15.sp
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = onSearchQueryChange,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = {
                                keyboardController?.hide()
                                focusManager.clearFocus()
                                onSearchQueryChange(searchQuery)
                            }),
                            textStyle = TextStyle(
                                color = AppleMusicTokens.TextPrimary,
                                fontSize = 15.sp
                            ),
                            cursorBrush = SolidColor(AppleMusicTokens.AccentPink),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (isSearching) {
                        CircularProgressIndicator(
                            color = AppleMusicTokens.AccentPink,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else if (searchQuery.isNotEmpty()) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear",
                            tint = AppleMusicTokens.TextSecondary,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { onSearchQueryChange("") }
                        )
                    }
                }
            }
        }

        if (searchQuery.isNotBlank()) {
            if (isSearching && searchResults.isEmpty()) {
                item {
                    Text(
                        text = "Searching YouTube Music...",
                        color = AppleMusicTokens.TextSecondary,
                        fontSize = 14.sp
                    )
                }
            } else if (!isSearching && searchResults.isEmpty()) {
                item {
                    Text(
                        text = "No results found for \"$searchQuery\"",
                        color = AppleMusicTokens.TextSecondary,
                        fontSize = 14.sp
                    )
                }
            }
        }

        if (searchQuery.isNotBlank() && searchResults.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("All", "Songs", "Artists", "Albums").forEach { tab ->
                        val active = searchFilter == tab
                        LiquidGlassSurface(
                            shape = RoundedCornerShape(16.dp),
                            darkTint = !active,
                            elevation = 0.dp,
                            modifier = Modifier.clickable { searchFilter = tab }
                        ) {
                            Text(
                                text = tab,
                                color = if (active) AppleMusicTokens.AccentPink else AppleMusicTokens.TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            if (searchFilter == "All" || searchFilter == "Artists") {
                val primaryArtistRegex = Regex("\\s*(?:,|&|feat\\.?|ft\\.?|\\bx\\b|/)\\s*", RegexOption.IGNORE_CASE)
                val matchedArtists = searchResults
                    .mapNotNull { s ->
                        val name = s.artist.split(primaryArtistRegex).firstOrNull()?.trim().orEmpty()
                        if (name.length in 2..30) name to s.artworkUrl else null
                    }
                    .distinctBy { it.first.lowercase() }
                    .take(if (searchFilter == "Artists") 12 else 4)
                if (matchedArtists.isNotEmpty()) {
                    item {
                        Text("Artists", color = AppleMusicTokens.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                    items(matchedArtists) { (artistName, artUrl) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onArtistClick(artistName) }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            EmptyArtworkPlaceholder(
                                modifier = Modifier.size(48.dp),
                                artworkUrl = artUrl,
                                cornerRadius = 24.dp,
                                iconSize = 22.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(artistName, color = AppleMusicTokens.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("Artist", color = AppleMusicTokens.TextSecondary, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }

            if (searchFilter == "All" || searchFilter == "Albums") {
                val matchedAlbums = (searchResults
                    .mapNotNull { s -> s.album.takeIf { it.isNotBlank() && !it.equals(s.title, true) }?.let { Triple(it, s.artist, s.artworkUrl) } }
                    .distinctBy { it.first.lowercase() } +
                    listOf(Triple("$searchQuery Mix", "Playlist • YouTube Music", searchResults.firstOrNull()?.artworkUrl)))
                    .take(if (searchFilter == "Albums") 12 else 4)
                item {
                    Text("Albums & Playlists", color = AppleMusicTokens.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                items(matchedAlbums) { (albTitle, albSub, artUrl) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onCategoryClick(albTitle, albSub) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        EmptyArtworkPlaceholder(
                            modifier = Modifier.size(48.dp),
                            artworkUrl = artUrl,
                            cornerRadius = 10.dp,
                            iconSize = 22.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(albTitle, color = AppleMusicTokens.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(albSub, color = AppleMusicTokens.TextSecondary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            if (searchFilter == "All" || searchFilter == "Songs") {
                item {
                    Text(
                        text = "Songs",
                        color = AppleMusicTokens.TextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(searchResults) { song ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onOnlineSongClick(song, searchResults) }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    EmptyArtworkPlaceholder(
                        modifier = Modifier.size(48.dp),
                        artworkUrl = song.artworkUrl,
                        cornerRadius = 10.dp,
                        iconSize = 22.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = song.title,
                            color = AppleMusicTokens.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = song.artist,
                            color = AppleMusicTokens.TextSecondary,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    GlassIconButton(
                        icon = Icons.Rounded.MoreHoriz,
                        contentDescription = "More",
                        onClick = { onMoreClick(song.title, song.artist) },
                        size = 32.dp,
                        iconSize = 18.dp,
                        showGlassBackground = false,
                        tint = AppleMusicTokens.TextTertiary
                    )
                }
            }
            }
        }

        if (searchQuery.isBlank()) {
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Browse Categories",
                    color = AppleMusicTokens.TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            items(rows) { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    pair.forEach { (title, colors) ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(106.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Brush.linearGradient(colors))
                                .clickable { onCategoryClick(title, "Browse Category") }
                                .padding(14.dp)
                        ) {
                            Text(
                                text = title,
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.align(Alignment.BottomStart)
                            )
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
