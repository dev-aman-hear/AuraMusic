package com.aman.auramusic.ui.applemusic

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aman.auramusic.online.model.OnlineSong
import com.aman.auramusic.ui.theme.engine.ThemePreset
import com.aman.auramusic.ui.theme.engine.ThemeProvider

data class HomeShelfCard(
    val title: String,
    val subtitle: String,
    val colors: List<Color>,
    val artworkUrl: String? = null
)

data class HomeScreenState(
    val playlistsMadeForYou: List<HomeShelfCard>,
    val stationsForYou: List<HomeShelfCard>,
    val recentlyPlayedDemos: List<HomeShelfCard>,
    val playlistsWeLove: List<HomeShelfCard>,
    val liveSongs: List<OnlineSong>,
    val recentlyPlayedSongs: List<OnlineSong>,
    val artistsYouLove: List<Pair<String, String?>>,
    val onHeroClick: (title: String, subtitle: String) -> Unit,
    val onCardClick: (title: String, subtitle: String) -> Unit,
    val onOnlineSongClick: (OnlineSong, List<OnlineSong>) -> Unit,
    val onArtistClick: (String) -> Unit,
    val onSectionClick: (String) -> Unit,
    val onProfileClick: () -> Unit
)

@Composable
fun HomeLayoutForPreset(
    preset: ThemePreset,
    state: HomeScreenState,
    contentPadding: PaddingValues,
    listState: LazyListState,
    modifier: Modifier = Modifier
) {
    when (preset) {
        ThemePreset.YOUTUBE_MUSIC -> YouTubeMusicHomeLayout(state, contentPadding, listState, modifier)
        ThemePreset.APPLE_MUSIC -> AppleMusicEditorialHomeLayout(state, contentPadding, listState, modifier)
        ThemePreset.SPOTIFY -> SpotifyHomeLayout(state, contentPadding, listState, modifier)
        ThemePreset.AURA_DEFAULT -> AuraDefaultHomeLayout(state, contentPadding, listState, modifier)
    }
}

@Composable
private fun AuraDefaultHomeLayout(
    state: HomeScreenState,
    contentPadding: PaddingValues,
    listState: LazyListState,
    modifier: Modifier = Modifier
) {
    val tokens = ThemeProvider.tokens
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(tokens.background)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            tokens.accent.copy(alpha = if (tokens.isDark) 0.18f else 0.14f),
                            tokens.accentSecondary.copy(alpha = if (tokens.isDark) 0.06f else 0.04f),
                            Color.Transparent
                        )
                    )
                )
        )
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(top = 12.dp, bottom = contentPadding.calculateBottomPadding()),
            verticalArrangement = Arrangement.spacedBy(26.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "AURA MUSIC",
                        color = tokens.accentSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 2.sp,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                    StandardHomeHeader(title = "Home", onProfileClick = state.onProfileClick)
                }
            }
            item {
                val shelfItems = remember(state.playlistsMadeForYou, state.liveSongs, state.recentlyPlayedSongs) {
                    val songPool = state.recentlyPlayedSongs.ifEmpty { state.liveSongs }
                    val fromSongs = songPool.take(10).mapIndexed { idx, song ->
                        com.aman.auramusic.ui.auramusic.turntable.AuraMusicShelfEntry(
                            id = "song_${song.id}_$idx",
                            title = song.title,
                            subtitle = song.artist,
                            artworkUrl = song.artworkUrl
                        )
                    }
                    if (fromSongs.size >= 3) {
                        fromSongs
                    } else {
                        state.playlistsMadeForYou.mapIndexed { idx, card ->
                            val clean = card.title.replace("\n", " ")
                            com.aman.auramusic.ui.auramusic.turntable.AuraMusicShelfEntry(
                                id = "pl_${clean}_$idx",
                                title = clean,
                                subtitle = card.subtitle,
                                artworkUrl = card.artworkUrl ?: state.liveSongs.getOrNull(idx)?.artworkUrl,
                                fallbackColors = card.colors
                            )
                        }
                    }
                }
                com.aman.auramusic.ui.auramusic.turntable.AuraMusicRecordShelf(
                    items = shelfItems,
                    onItemClick = { entry ->
                        val matchedSong = (state.recentlyPlayedSongs + state.liveSongs).firstOrNull {
                            entry.id.startsWith("song_${it.id}_")
                        }
                        if (matchedSong != null) {
                            state.onOnlineSongClick(matchedSong, state.recentlyPlayedSongs.ifEmpty { state.liveSongs })
                        } else {
                            state.onHeroClick(entry.title, "Made for You")
                        }
                    }
                )
            }
            item { MadeForYouEditorialShelf(state, title = "Playlists Made for You") }
            item { StationsShelf(state, cardWidth = 160.dp, cornerRadius = 4.dp) }
            item { RecentlyPlayedShelf(state, title = "Recently Played", cardWidth = 160.dp, cornerRadius = 4.dp) }
            item { ArtistsShelf(state) }
            item { PlaylistsWeLoveShelf(state, cardWidth = 160.dp, cornerRadius = 4.dp) }
        }
    }
}

@Composable
private fun AppleMusicEditorialHomeLayout(
    state: HomeScreenState,
    contentPadding: PaddingValues,
    listState: LazyListState,
    modifier: Modifier = Modifier
) {
    val tokens = ThemeProvider.tokens
    val featuredTrack = state.liveSongs.firstOrNull() ?: state.recentlyPlayedSongs.firstOrNull()
    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            tokens.accent.copy(alpha = 0.14f),
                            Color.Transparent
                        )
                    )
                )
        )
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(top = 14.dp, bottom = contentPadding.calculateBottomPadding()),
            verticalArrangement = Arrangement.spacedBy(28.dp)
        ) {
            item {
                StandardHomeHeader(title = "Home", onProfileClick = state.onProfileClick)
            }
            item { MadeForYouEditorialShelf(state, title = "Top Picks for You") }
            if (featuredTrack != null) {
                item {
                    Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                        AppleMusicSectionHeader(
                            title = "Featured Spotlight",
                            onClick = { state.onOnlineSongClick(featuredTrack, state.liveSongs.ifEmpty { listOf(featuredTrack) }) }
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        FeaturedSpotlightBanner(
                            badge = "FEATURED RELEASE",
                            title = featuredTrack.title,
                            subtitle = featuredTrack.artist,
                            artworkUrl = featuredTrack.artworkUrl,
                            cornerRadius = 22.dp,
                            onClick = { state.onOnlineSongClick(featuredTrack, state.liveSongs.ifEmpty { listOf(featuredTrack) }) }
                        )
                    }
                }
            }
            item { RecentlyPlayedShelf(state, title = "Recently Played", cardWidth = 172.dp, cornerRadius = 16.dp) }
            item { StationsShelf(state, cardWidth = 172.dp, cornerRadius = 16.dp) }
            item { PlaylistsWeLoveShelf(state, cardWidth = 172.dp, cornerRadius = 16.dp) }
            item { ArtistsShelf(state) }
        }
    }
}

@Composable
private fun YouTubeMusicHomeLayout(
    state: HomeScreenState,
    contentPadding: PaddingValues,
    listState: LazyListState,
    modifier: Modifier = Modifier
) {
    val tokens = ThemeProvider.tokens
    var selectedMood by remember { mutableStateOf<String?>(null) }
    val moods = remember { listOf("Energize", "Relax", "Workout", "Focus", "Commute", "Party") }
    val featuredItem = state.liveSongs.firstOrNull() ?: state.recentlyPlayedSongs.firstOrNull()

    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            tokens.accent.copy(alpha = 0.20f),
                            tokens.elevatedSurface.copy(alpha = 0.35f),
                            Color.Transparent
                        )
                    )
                )
        )
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(top = 10.dp, bottom = contentPadding.calculateBottomPadding()),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Discover",
                        color = tokens.primaryText,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.4).sp
                    )
                    GlassIconButton(
                        icon = Icons.Rounded.Person,
                        contentDescription = "Profile",
                        onClick = state.onProfileClick,
                        size = 36.dp,
                        iconSize = 19.dp
                    )
                }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(moods) { mood ->
                        val isSelected = selectedMood == mood
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSelected) tokens.chipSelectedBackground else tokens.chipUnselectedBackground)
                                .border(
                                    0.5.dp,
                                    if (isSelected) tokens.chipSelectedBackground else tokens.cardBorder,
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable {
                                    selectedMood = if (isSelected) null else mood
                                    state.onHeroClick(mood, "Mood Mix")
                                }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = mood,
                                color = if (isSelected) tokens.chipSelectedText else tokens.chipUnselectedText,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        if (state.liveSongs.isNotEmpty() || state.recentlyPlayedSongs.isNotEmpty()) {
            val speedDialSongs = (state.recentlyPlayedSongs + state.liveSongs)
                .distinctBy { it.id }
                .take(9)
            if (speedDialSongs.isNotEmpty()) {
                item {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Speed dial",
                            color = tokens.primaryText,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            speedDialSongs.chunked(3).forEach { rowSongs ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rowSongs.forEach { song ->
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(1f)
                                                .clip(RoundedCornerShape(6.dp))
                                                .clickable { state.onOnlineSongClick(song, speedDialSongs) }
                                        ) {
                                            EmptyArtworkPlaceholder(
                                                modifier = Modifier.fillMaxSize(),
                                                artworkUrl = song.artworkUrl,
                                                cornerRadius = 6.dp,
                                                iconSize = 26.dp
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(
                                                        Brush.verticalGradient(
                                                            0.45f to Color.Transparent,
                                                            1.0f to Color.Black.copy(alpha = 0.78f)
                                                        )
                                                    )
                                            )
                                            Text(
                                                text = song.title,
                                                color = Color.White,
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier
                                                    .align(Alignment.BottomStart)
                                                    .padding(6.dp)
                                            )
                                        }
                                    }
                                    repeat(3 - rowSongs.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (state.liveSongs.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Quick picks",
                        color = tokens.primaryText,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(state.liveSongs.take(8).chunked(2)) { colSongs ->
                            Column(
                                modifier = Modifier.width(256.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                colSongs.forEach { song ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { state.onOnlineSongClick(song, state.liveSongs) }
                                            .padding(vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        EmptyArtworkPlaceholder(
                                            modifier = Modifier.size(48.dp),
                                            artworkUrl = song.artworkUrl,
                                            cornerRadius = 4.dp,
                                            iconSize = 20.dp
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = song.title,
                                                color = tokens.primaryText,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = song.artist,
                                                color = tokens.secondaryText,
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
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

        if (featuredItem != null) {
            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Text(
                        text = "Featured pick",
                        color = tokens.primaryText,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    FeaturedSpotlightBanner(
                        badge = "RECOMMENDED",
                        title = featuredItem.title,
                        subtitle = featuredItem.artist,
                        artworkUrl = featuredItem.artworkUrl,
                        cornerRadius = 10.dp,
                        onClick = { state.onOnlineSongClick(featuredItem, state.liveSongs.ifEmpty { listOf(featuredItem) }) }
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                YtmSectionHeader(title = "Listen again", onActionClick = { state.onSectionClick("Recently Played") })
                val recentDisplay = if (state.recentlyPlayedSongs.isNotEmpty()) state.recentlyPlayedSongs else state.liveSongs
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (recentDisplay.isNotEmpty()) {
                        items(recentDisplay.take(8)) { song ->
                            YtmSquareCard(
                                title = song.title,
                                subtitle = song.artist,
                                artworkUrl = song.artworkUrl,
                                onClick = { state.onOnlineSongClick(song, recentDisplay) }
                            )
                        }
                    } else {
                        items(state.recentlyPlayedDemos) { item ->
                            YtmSquareCard(
                                title = item.title,
                                subtitle = item.subtitle,
                                artworkUrl = null,
                                gradientColors = item.colors,
                                onClick = { state.onCardClick(item.title, item.subtitle) }
                            )
                        }
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                YtmSectionHeader(title = "Mixed for you", onActionClick = { state.onSectionClick("Playlists Made for You") })
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(state.playlistsMadeForYou.indices.toList()) { idx ->
                        val item = state.playlistsMadeForYou[idx]
                        val cleanTitle = item.title.replace("\n", " ")
                        val art = item.artworkUrl ?: state.liveSongs.getOrNull(idx)?.artworkUrl
                        YtmSquareCard(
                            title = cleanTitle,
                            subtitle = item.subtitle,
                            artworkUrl = art,
                            gradientColors = item.colors,
                            onClick = { state.onHeroClick(cleanTitle, "Made for You") }
                        )
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                YtmSectionHeader(title = "Radio & stations", onActionClick = { state.onSectionClick("Stations for You") })
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(state.stationsForYou.indices.toList()) { idx ->
                        val item = state.stationsForYou[idx]
                        val art = item.artworkUrl ?: state.liveSongs.getOrNull(idx + 3)?.artworkUrl
                        YtmSquareCard(
                            title = item.title,
                            subtitle = item.subtitle,
                            artworkUrl = art,
                            gradientColors = item.colors,
                            onClick = { state.onCardClick(item.title, item.subtitle) }
                        )
                    }
                }
            }
        }
        item {
            YtmArtistShelf(
                artists = state.artistsYouLove,
                onArtistClick = state.onArtistClick,
                onMoreClick = { state.onSectionClick("Artists You Love") }
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                YtmSectionHeader(title = "Community playlists", onActionClick = { state.onSectionClick("Playlists We Love") })
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(state.playlistsWeLove.indices.toList()) { idx ->
                        val item = state.playlistsWeLove[idx]
                        val art = item.artworkUrl ?: state.liveSongs.getOrNull(idx + 6)?.artworkUrl
                        YtmSquareCard(
                            title = item.title,
                            subtitle = item.subtitle,
                            artworkUrl = art,
                            gradientColors = item.colors,
                            onClick = { state.onCardClick(item.title, item.subtitle) }
                        )
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun SpotifyHomeLayout(
    state: HomeScreenState,
    contentPadding: PaddingValues,
    listState: LazyListState,
    modifier: Modifier = Modifier
) {
    val tokens = ThemeProvider.tokens
    var selectedFilter by remember { mutableStateOf("All") }
    val filters = remember { listOf("All", "Music", "Made for You", "Stations") }
    val quickItems = remember(state.recentlyPlayedSongs, state.playlistsMadeForYou, state.liveSongs) {
        if (state.recentlyPlayedSongs.isNotEmpty()) {
            state.recentlyPlayedSongs.take(6).map { Triple(it.title, it.artworkUrl, it) }
        } else {
            state.playlistsMadeForYou.take(4).mapIndexed { idx, item ->
                val cleanTitle = item.title.replace("\n", " ")
                val art = item.artworkUrl ?: state.liveSongs.getOrNull(idx)?.artworkUrl
                Triple(cleanTitle, art, null as OnlineSong?)
            }
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = 10.dp, bottom = contentPadding.calculateBottomPadding()),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Good evening",
                        color = tokens.primaryText,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.5).sp
                    )
                    GlassIconButton(
                        icon = Icons.Rounded.Person,
                        contentDescription = "Profile",
                        onClick = state.onProfileClick,
                        size = 36.dp,
                        iconSize = 19.dp
                    )
                }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filters) { chip ->
                        val isSelected = selectedFilter == chip
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (isSelected) tokens.chipSelectedBackground else tokens.chipUnselectedBackground)
                                .clickable {
                                    selectedFilter = chip
                                    if (chip == "Made for You" || chip == "Stations") {
                                        state.onSectionClick(if (chip == "Made for You") "Playlists Made for You" else "Stations for You")
                                    }
                                }
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = chip,
                                color = if (isSelected) tokens.chipSelectedText else tokens.chipUnselectedText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quickItems.chunked(2).forEach { rowPair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowPair.forEach { (title, art, song) ->
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(54.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(tokens.cardBackground)
                                        .clickable {
                                            if (song != null) state.onOnlineSongClick(song, state.recentlyPlayedSongs)
                                            else state.onHeroClick(title, "Made for You")
                                        },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    EmptyArtworkPlaceholder(
                                        modifier = Modifier.size(54.dp),
                                        artworkUrl = art,
                                        cornerRadius = 0.dp,
                                        iconSize = 20.dp
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = title,
                                        color = tokens.primaryText,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(end = 8.dp)
                                    )
                                }
                            }
                            if (rowPair.size == 1) Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        item { RecentlyPlayedShelf(state, title = "Jump back in", cardWidth = 148.dp, cornerRadius = 8.dp, horizontalPadding = 16.dp) }
        item { SquarePlaylistsMadeForYouShelf(state, title = "Made for You", cardWidth = 148.dp, cornerRadius = 8.dp, horizontalPadding = 16.dp) }
        item { ArtistsShelf(state, horizontalPadding = 16.dp) }
        item { SpotifyRadioStationsShelf(state, horizontalPadding = 16.dp) }
        item { PlaylistsWeLoveShelf(state, cardWidth = 148.dp, cornerRadius = 8.dp, horizontalPadding = 16.dp) }
    }
}

@Composable
private fun StandardHomeHeader(title: String, onProfileClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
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

@Composable
private fun FeaturedSpotlightBanner(
    badge: String,
    title: String,
    subtitle: String,
    artworkUrl: String?,
    cornerRadius: Dp,
    onClick: () -> Unit
) {
    val tokens = ThemeProvider.tokens
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(210.dp)
            .clip(RoundedCornerShape(cornerRadius))
            .clickable(onClick = onClick)
    ) {
        EmptyArtworkPlaceholder(
            modifier = Modifier.fillMaxSize(),
            artworkUrl = artworkUrl,
            cornerRadius = cornerRadius,
            iconSize = 64.dp
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.25f), Color.Black.copy(alpha = 0.85f))
                    )
                )
        )
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(badge, color = tokens.accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.9.sp)
                Spacer(modifier = Modifier.height(2.dp))
                Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, color = Color.White.copy(alpha = 0.78f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(tokens.accent),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = "Play", tint = tokens.onAccent, modifier = Modifier.size(24.dp))
            }
        }
    }
}

@Composable
private fun MadeForYouEditorialShelf(state: HomeScreenState, title: String) {
    Column {
        AppleMusicSectionHeader(
            title = title,
            onClick = { state.onSectionClick("Playlists Made for You") },
            modifier = Modifier.padding(horizontal = 20.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            items(state.playlistsMadeForYou.indices.toList()) { idx ->
                val item = state.playlistsMadeForYou[idx]
                val cleanTitle = item.title.replace("\n", " ")
                val art = item.artworkUrl ?: state.liveSongs.getOrNull(idx)?.artworkUrl
                MadeForYouTallCard(
                    title = item.title,
                    artists = item.subtitle,
                    colors = item.colors,
                    artworkUrl = art,
                    onClick = { state.onHeroClick(cleanTitle, "Made for You") }
                )
            }
        }
    }
}

@Composable
private fun SquarePlaylistsMadeForYouShelf(
    state: HomeScreenState,
    title: String,
    cardWidth: Dp,
    cornerRadius: Dp,
    horizontalPadding: Dp = 20.dp
) {
    Column {
        AppleMusicSectionHeader(
            title = title,
            onClick = { state.onSectionClick("Playlists Made for You") },
            modifier = Modifier.padding(horizontal = horizontalPadding)
        )
        Spacer(modifier = Modifier.height(12.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = horizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(state.playlistsMadeForYou.indices.toList()) { idx ->
                val item = state.playlistsMadeForYou[idx]
                val cleanTitle = item.title.replace("\n", " ")
                val art = item.artworkUrl ?: state.liveSongs.getOrNull(idx)?.artworkUrl
                BigSquareArtworkCard(
                    title = cleanTitle,
                    subtitle = item.subtitle,
                    artworkUrl = art,
                    gradientColors = item.colors,
                    onClick = { state.onHeroClick(cleanTitle, "Made for You") },
                    modifier = Modifier.width(cardWidth)
                )
            }
        }
    }
}

@Composable
private fun SpotifyRadioStationsShelf(
    state: HomeScreenState,
    horizontalPadding: Dp = 16.dp
) {
    val tokens = ThemeProvider.tokens
    Column {
        AppleMusicSectionHeader(
            title = "Stations for You",
            onClick = { state.onSectionClick("Stations for You") },
            modifier = Modifier.padding(horizontal = horizontalPadding)
        )
        Spacer(modifier = Modifier.height(12.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = horizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(state.stationsForYou.indices.toList()) { idx ->
                val item = state.stationsForYou[idx]
                val baseAccent = item.colors.firstOrNull() ?: tokens.accent
                val pastel = androidx.compose.ui.graphics.lerp(baseAccent, Color.White, 0.42f)
                val centerArt = item.artworkUrl ?: state.liveSongs.getOrNull(idx + 3)?.artworkUrl
                val leftArt = state.liveSongs.getOrNull(idx)?.artworkUrl ?: centerArt
                val rightArt = state.liveSongs.getOrNull(idx + 1)?.artworkUrl ?: centerArt

                Column(
                    modifier = Modifier
                        .width(154.dp)
                        .clickable { state.onCardClick(item.title, item.subtitle) }
                ) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .size(154.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(pastel)
                    ) {
                        val boxWidth = maxWidth
                        val circleSize = boxWidth * 0.48f
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(circleSize)
                                .align(Alignment.Center)
                                .offset(y = -(boxWidth * 0.06f)),
                            contentAlignment = Alignment.Center
                        ) {
                            EmptyArtworkPlaceholder(
                                modifier = Modifier
                                    .size(circleSize * 0.72f)
                                    .align(Alignment.CenterStart)
                                    .offset(x = boxWidth * 0.10f)
                                    .clip(CircleShape)
                                    .background(pastel)
                                    .padding(2.dp),
                                artworkUrl = leftArt,
                                cornerRadius = circleSize,
                                iconSize = 18.dp
                            )
                            EmptyArtworkPlaceholder(
                                modifier = Modifier
                                    .size(circleSize * 0.72f)
                                    .align(Alignment.CenterEnd)
                                    .offset(x = -(boxWidth * 0.10f))
                                    .clip(CircleShape)
                                    .background(pastel)
                                    .padding(2.dp),
                                artworkUrl = rightArt,
                                cornerRadius = circleSize,
                                iconSize = 18.dp
                            )
                            EmptyArtworkPlaceholder(
                                modifier = Modifier
                                    .size(circleSize)
                                    .clip(CircleShape)
                                    .background(pastel)
                                    .padding(2.5.dp),
                                artworkUrl = centerArt,
                                cornerRadius = circleSize,
                                iconSize = 24.dp
                            )
                        }
                        Text(
                            text = item.title,
                            color = Color.Black,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = (-0.5).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(horizontal = 10.dp, vertical = 10.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = item.subtitle,
                        color = tokens.secondaryText,
                        fontSize = 12.5.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun StationsShelf(
    state: HomeScreenState,
    cardWidth: Dp,
    cornerRadius: Dp,
    horizontalPadding: Dp = 20.dp
) {
    Column {
        AppleMusicSectionHeader(
            title = "Stations for You",
            onClick = { state.onSectionClick("Stations for You") },
            modifier = Modifier.padding(horizontal = horizontalPadding)
        )
        Spacer(modifier = Modifier.height(12.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = horizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(state.stationsForYou.indices.toList()) { idx ->
                val item = state.stationsForYou[idx]
                val art = item.artworkUrl ?: state.liveSongs.getOrNull(idx + 3)?.artworkUrl
                BigSquareArtworkCard(
                    title = item.title,
                    subtitle = item.subtitle,
                    artworkUrl = art,
                    gradientColors = item.colors,
                    onClick = { state.onCardClick(item.title, item.subtitle) },
                    modifier = Modifier.width(cardWidth)
                )
            }
        }
    }
}

@Composable
private fun RecentlyPlayedShelf(
    state: HomeScreenState,
    title: String,
    cardWidth: Dp,
    cornerRadius: Dp,
    horizontalPadding: Dp = 20.dp
) {
    Column {
        AppleMusicSectionHeader(
            title = title,
            onClick = { state.onSectionClick("Recently Played") },
            modifier = Modifier.padding(horizontal = horizontalPadding)
        )
        Spacer(modifier = Modifier.height(12.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = horizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val recentDisplay = if (state.recentlyPlayedSongs.isNotEmpty()) state.recentlyPlayedSongs else state.liveSongs
            if (recentDisplay.isNotEmpty()) {
                items(recentDisplay.take(8)) { song ->
                    BigSquareArtworkCard(
                        title = song.title,
                        subtitle = song.artist,
                        artworkUrl = song.artworkUrl,
                        onClick = { state.onOnlineSongClick(song, recentDisplay) },
                        modifier = Modifier.width(cardWidth)
                    )
                }
            } else {
                items(state.recentlyPlayedDemos) { item ->
                    BigSquareArtworkCard(
                        title = item.title,
                        subtitle = item.subtitle,
                        gradientColors = item.colors,
                        onClick = { state.onCardClick(item.title, item.subtitle) },
                        modifier = Modifier.width(cardWidth)
                    )
                }
            }
        }
    }
}

@Composable
private fun ArtistsShelf(
    state: HomeScreenState,
    horizontalPadding: Dp = 20.dp
) {
    Column {
        AppleMusicSectionHeader(
            title = "Artists You Love",
            onClick = { state.onSectionClick("Artists You Love") },
            modifier = Modifier.padding(horizontal = horizontalPadding)
        )
        Spacer(modifier = Modifier.height(12.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = horizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            items(state.artistsYouLove) { (artistName, artworkUrl) ->
                Column(
                    modifier = Modifier
                        .width(114.dp)
                        .clickable { state.onArtistClick(artistName) },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    EmptyArtworkPlaceholder(
                        modifier = Modifier.size(114.dp),
                        artworkUrl = artworkUrl,
                        cornerRadius = 57.dp,
                        iconSize = 40.dp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = artistName,
                        color = AppleMusicTokens.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaylistsWeLoveShelf(
    state: HomeScreenState,
    cardWidth: Dp,
    cornerRadius: Dp,
    horizontalPadding: Dp = 20.dp
) {
    Column {
        AppleMusicSectionHeader(
            title = "Playlists We Love",
            onClick = { state.onSectionClick("Playlists We Love") },
            modifier = Modifier.padding(horizontal = horizontalPadding)
        )
        Spacer(modifier = Modifier.height(12.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = horizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(state.playlistsWeLove.indices.toList()) { idx ->
                val item = state.playlistsWeLove[idx]
                val art = item.artworkUrl ?: state.liveSongs.getOrNull(idx + 6)?.artworkUrl
                BigSquareArtworkCard(
                    title = item.title,
                    subtitle = item.subtitle,
                    artworkUrl = art,
                    gradientColors = item.colors,
                    onClick = { state.onCardClick(item.title, item.subtitle) },
                    modifier = Modifier.width(cardWidth)
                )
            }
        }
    }
}
