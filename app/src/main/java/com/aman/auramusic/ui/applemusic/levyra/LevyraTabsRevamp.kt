package com.aman.auramusic.ui.applemusic.levyra

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Person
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aman.auramusic.online.model.AuraHomeFeed
import com.aman.auramusic.online.model.OnlineSong
import com.aman.auramusic.ui.applemusic.ArtworkSmartCache
import com.aman.auramusic.ui.applemusic.ScrollMinimizeEffect
import com.aman.auramusic.ui.applemusic.atelier.AtelierRecordShelf
import com.aman.auramusic.ui.applemusic.atelier.AtelierSectionLabel
import com.aman.auramusic.ui.applemusic.atelier.AtelierShelfEntry
import com.aman.auramusic.ui.applemusic.atelier.AtelierTokens
import com.aman.auramusic.ui.applemusic.atelier.atelierPanelSegment
import com.aman.auramusic.ui.theme.engine.ThemePreset
import com.aman.auramusic.ui.theme.engine.ThemeProvider
import java.util.Calendar

@Composable
fun LevyraHomeTab(
    contentPadding: PaddingValues,
    onHeroClick: (title: String, subtitle: String) -> Unit,
    onCardClick: (title: String, subtitle: String) -> Unit,
    liveSongs: List<OnlineSong> = emptyList(),
    recentlyPlayedSongs: List<OnlineSong> = emptyList(),
    liveArtists: List<Pair<String, String?>> = emptyList(),
    homeFeed: AuraHomeFeed = AuraHomeFeed(),
    onOnlineSongClick: (OnlineSong, List<OnlineSong>) -> Unit = { _, _ -> },
    onArtistClick: (String) -> Unit = {},
    onSectionClick: (String) -> Unit = {},
    onScrollMinimizeChange: (Boolean) -> Unit = {},
    onProfileClick: () -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier
) {
    ScrollMinimizeEffect(listState = listState, onScrollMinimizeChange = onScrollMinimizeChange)
    val tokens = ThemeProvider.tokens
    val preset = tokens.preset
    val isAtelier = preset == ThemePreset.AURA_DEFAULT
    val isSpotify = preset == ThemePreset.SPOTIFY
    val isYtm = preset == ThemePreset.YOUTUBE_MUSIC

    val corner: Dp = when {
        isAtelier -> 4.dp
        isSpotify -> 6.dp
        isYtm -> 4.dp
        else -> 10.dp
    }

    val mixes = remember {
        listOf(
            Triple("Heavy Rotation", "Your most spun tracks", listOf(Color(0xFFF5A623), Color(0xFFD06A12))),
            Triple("Friends Mix", "Popular picks around you", listOf(Color(0xFF2E7CF6), Color(0xFF15459E))),
            Triple("Chill Mix", "Downtempo & late-night cuts", listOf(Color(0xFF43B581), Color(0xFF1B5E42))),
            Triple("Get Up! Mix", "High-energy essentials", listOf(Color(0xFFE94057), Color(0xFF8A2387)))
        )
    }
    val stations = remember {
        listOf(
            Triple("Discovery Station", "Fresh daily cuts", listOf(Color(0xFF4776E6), Color(0xFF8E54E9))),
            Triple("Late Night Radio", "Ambient & atmospheric", listOf(Color(0xFF232526), Color(0xFF414345))),
            Triple("Pure Focus", "Instrumental sessions", listOf(Color(0xFF11998E), Color(0xFF38EF7D))),
            Triple("Aura Station", "Personalized flow", listOf(Color(0xFFFF416C), Color(0xFFFF4B2B)))
        )
    }
    val recentPool = remember(recentlyPlayedSongs, liveSongs) {
        recentlyPlayedSongs.ifEmpty { liveSongs }.take(12)
    }
    val quickPool = remember(liveSongs, recentlyPlayedSongs) {
        (recentlyPlayedSongs + liveSongs).distinctBy { it.id }.take(9)
    }
    val artists = remember(liveArtists) {
        liveArtists.ifEmpty {
            listOf("The Weeknd", "Taylor Swift", "Dua Lipa", "Frank Ocean", "SZA").map { it to null }
        }
    }
    val greeting = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            else -> "Good evening"
        }
    }
    var selectedMoodChip by remember { mutableStateOf("All") }
    val showSongShelves = !(isSpotify && selectedMoodChip == "Mixes")
    val showMixShelves = !(isSpotify && selectedMoodChip == "Music")
    val filteredRecentPool = remember(recentPool, selectedMoodChip, isYtm) {
        filterSongsForMood(recentPool, if (isYtm) selectedMoodChip else "All")
    }
    val filteredQuickPool = remember(quickPool, selectedMoodChip, isYtm) {
        filterSongsForMood(quickPool, if (isYtm) selectedMoodChip else "All")
    }
    val orderedStations = remember(stations, selectedMoodChip, isYtm) {
        if (!isYtm || selectedMoodChip == "All") stations
        else {
            val priority = when (selectedMoodChip) {
                "Relax" -> "Late Night Radio"
                "Focus" -> "Pure Focus"
                "Energize", "Workout" -> "Aura Station"
                else -> "Discovery Station"
            }
            stations.sortedByDescending { it.first == priority }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(tokens.background)
    ) {
        // Subtle ambient top wash matched per theme
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(240.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            tokens.accent.copy(alpha = if (tokens.isDark) 0.16f else 0.10f),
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
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // 1. Theme-Specific Header
            item(key = "home-header") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            if (isAtelier) {
                                AtelierSectionLabel(text = "ATELIER · LISTENING ROOM")
                            }
                            Text(
                                text = when {
                                    isSpotify -> greeting
                                    isYtm -> "Home"
                                    else -> "Home"
                                },
                                color = tokens.primaryText,
                                fontSize = when {
                                    isYtm -> 24.sp
                                    isSpotify -> 24.sp
                                    isAtelier -> 30.sp
                                    else -> 34.sp
                                },
                                fontWeight = when {
                                    isSpotify -> FontWeight.ExtraBold
                                    isAtelier -> FontWeight.Medium
                                    else -> FontWeight.Bold
                                },
                                letterSpacing = (-0.6).sp
                            )
                        }
                        LevyraIconCircleButton(
                            icon = Icons.Rounded.Person,
                            contentDescription = "Profile",
                            onClick = onProfileClick
                        )
                    }

                    // Theme-specific top chip strip (Spotify & YTM)
                    if (isSpotify || isYtm) {
                        val chips = if (isSpotify) listOf("All", "Music", "Mixes") else listOf("All", "Energize", "Relax", "Focus", "Workout")
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(chips) { chip ->
                                LevyraPillChip(
                                    label = chip,
                                    selected = selectedMoodChip == chip,
                                    onClick = { selectedMoodChip = chip }
                                )
                            }
                        }
                    }
                }
            }

            // 2. Theme-Specific Signature Hero Section
            when {
                isAtelier -> {
                    item(key = "home-atelier-shelf") {
                        val shelfEntries = remember(recentPool, mixes, liveSongs) {
                            val fromTracks = recentPool.take(10).mapIndexed { i, song ->
                                AtelierShelfEntry(
                                    id = "s_${song.id}_$i",
                                    title = song.title,
                                    subtitle = song.artist,
                                    artworkUrl = song.artworkUrl
                                )
                            }
                            fromTracks.ifEmpty {
                                mixes.mapIndexed { i, (t, s, c) ->
                                    AtelierShelfEntry(
                                        id = "m_$i",
                                        title = t,
                                        subtitle = s,
                                        artworkUrl = ArtworkSmartCache.get("playlist:$t") ?: liveSongs.getOrNull(i)?.artworkUrl,
                                        fallbackColors = c
                                    )
                                }
                            }
                        }
                        AtelierRecordShelf(
                            items = shelfEntries,
                            onItemClick = { entry ->
                                val song = recentPool.firstOrNull { entry.id.startsWith("s_${it.id}_") }
                                if (song != null) onOnlineSongClick(song, recentPool)
                                else onHeroClick(entry.title, "Made for You")
                            }
                        )
                    }
                }
                isSpotify -> {
                    item(key = "home-spotify-grid") {
                        val rows = remember(filteredQuickPool, mixes, selectedMoodChip) {
                            filteredQuickPool.take(6).chunked(2)
                        }
                        if (selectedMoodChip == "Mixes") {
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                mixes.chunked(2).forEachIndexed { rowIdx, pair ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        pair.forEachIndexed { colIdx, (title, _, colors) ->
                                            val art = ArtworkSmartCache.get("playlist:$title")
                                                ?: liveSongs.getOrNull(rowIdx * 2 + colIdx)?.artworkUrl
                                            Row(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(56.dp)
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(tokens.cardBackground)
                                                    .clickable { onHeroClick(title, "Made for You") },
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                LevyraArtworkImage(
                                                    artworkUrl = art,
                                                    contentDescription = title,
                                                    fallbackColors = colors,
                                                    shape = RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp),
                                                    modifier = Modifier.size(56.dp)
                                                )
                                                Text(
                                                    text = title,
                                                    color = tokens.primaryText,
                                                    fontSize = 12.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 2,
                                                    lineHeight = 15.sp,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.padding(horizontal = 10.dp)
                                                )
                                            }
                                        }
                                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        } else if (rows.isNotEmpty()) {
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rows.forEach { pair ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        pair.forEach { song ->
                                            Row(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(56.dp)
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(tokens.cardBackground)
                                                    .clickable { onOnlineSongClick(song, filteredQuickPool) },
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                LevyraArtworkImage(
                                                    artworkUrl = song.artworkUrl,
                                                    contentDescription = song.title,
                                                    shape = RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp),
                                                    modifier = Modifier.size(56.dp)
                                                )
                                                Text(
                                                    text = song.title,
                                                    color = tokens.primaryText,
                                                    fontSize = 12.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 2,
                                                    lineHeight = 15.sp,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.padding(horizontal = 10.dp)
                                                )
                                            }
                                        }
                                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
                isYtm -> {
                    item(key = "home-ytm-speed-dial") {
                        val rows = remember(filteredQuickPool) { filteredQuickPool.take(9).chunked(3) }
                        if (rows.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                LevyraSectionHeading(
                                    title = if (selectedMoodChip == "All") "Speed dial" else "$selectedMoodChip picks",
                                    onActionClick = { onSectionClick("Recently Played") }
                                )
                                Column(
                                    modifier = Modifier.padding(horizontal = 20.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rows.forEach { triple ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            triple.forEach { song ->
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(106.dp)
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .clickable { onOnlineSongClick(song, filteredQuickPool) }
                                                ) {
                                                    LevyraArtworkImage(
                                                        artworkUrl = song.artworkUrl,
                                                        contentDescription = song.title,
                                                        shape = RoundedCornerShape(8.dp),
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxSize()
                                                            .background(
                                                                Brush.verticalGradient(
                                                                    0.45f to Color.Transparent,
                                                                    1f to Color.Black.copy(alpha = 0.82f)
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
                                                            .padding(8.dp)
                                                    )
                                                }
                                            }
                                            repeat(3 - triple.size) { Spacer(modifier = Modifier.weight(1f)) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    item(key = "home-apple-picks") {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            LevyraSectionHeading(
                                title = "Top Picks for You",
                                onActionClick = { onSectionClick("Playlists Made for You") }
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                itemsIndexed(mixes) { idx, (title, subtitle, colors) ->
                                    val art = ArtworkSmartCache.get("playlist:$title")
                                        ?: liveSongs.getOrNull(idx)?.artworkUrl
                                    LevyraTallHeroCard(
                                        badge = "Made for You",
                                        title = title,
                                        subtitle = subtitle,
                                        artworkUrl = art,
                                        fallbackColors = colors,
                                        cornerRadius = 16.dp,
                                        onClick = { onHeroClick(title, "Made for You") }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. Recently Played / Quick Picks
            if (showSongShelves && filteredRecentPool.isNotEmpty()) {
                item(key = "home-recent") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        LevyraSectionHeading(
                            title = if (isYtm) "Quick picks" else "Recently Played",
                            eyebrow = if (isAtelier) "Rotation" else null,
                            onActionClick = { onSectionClick("Recently Played") }
                        )
                        if (isYtm) {
                            val columns = remember(filteredRecentPool) { filteredRecentPool.take(9).chunked(3) }
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(columns) { col ->
                                    Column(modifier = Modifier.width(300.dp)) {
                                        col.forEach { song ->
                                            LevyraTrackRow(
                                                title = song.title,
                                                subtitle = song.artist,
                                                artworkUrl = song.artworkUrl,
                                                cornerRadius = 6.dp,
                                                onClick = { onOnlineSongClick(song, filteredRecentPool) }
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(filteredRecentPool) { song ->
                                    LevyraEditorialCard(
                                        title = song.title,
                                        subtitle = song.artist,
                                        artworkUrl = song.artworkUrl,
                                        cornerRadius = corner,
                                        cardWidth = if (isAtelier) 148.dp else 156.dp,
                                        onClick = { onOnlineSongClick(song, filteredRecentPool) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (showMixShelves && isSpotify && selectedMoodChip == "Mixes") {
                item(key = "home-spotify-mixes") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        LevyraSectionHeading(
                            title = "Your daily mixes",
                            onActionClick = { onSectionClick("Playlists Made for You") }
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            itemsIndexed(mixes) { idx, (title, subtitle, colors) ->
                                val art = ArtworkSmartCache.get("playlist:$title")
                                    ?: liveSongs.getOrNull(idx)?.artworkUrl
                                LevyraEditorialCard(
                                    title = title,
                                    subtitle = subtitle,
                                    artworkUrl = art,
                                    fallbackColors = colors,
                                    cornerRadius = corner,
                                    cardWidth = 156.dp,
                                    onClick = { onHeroClick(title, "Made for You") }
                                )
                            }
                        }
                    }
                }
            }

            if (showMixShelves) {
                item(key = "home-stations") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        LevyraSectionHeading(
                            title = if (isSpotify) "Made for you" else "Stations for You",
                            eyebrow = if (isAtelier) "Curated" else null,
                            onActionClick = { onSectionClick("Stations for You") }
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            itemsIndexed(orderedStations) { idx, (title, subtitle, colors) ->
                                val art = ArtworkSmartCache.get("playlist:$title")
                                    ?: liveSongs.getOrNull(idx + 2)?.artworkUrl
                                LevyraEditorialCard(
                                    title = title,
                                    subtitle = subtitle,
                                    artworkUrl = art,
                                    fallbackColors = colors,
                                    cornerRadius = corner,
                                    cardWidth = if (isAtelier) 148.dp else 156.dp,
                                    onClick = { onCardClick(title, subtitle) }
                                )
                            }
                        }
                    }
                }
            }

            // 5. Extended Unified Editorial Compartments
            if (showSongShelves) {
                val extraSongShelves = listOf(
                    Triple("New Albums", homeFeed.newAlbums.ifEmpty { liveSongs.take(10) }, "Catalog"),
                    Triple("Top Songs of ${homeFeed.year}", homeFeed.topSongsOfYear.ifEmpty { liveSongs.take(12) }, "Charts"),
                    Triple("Best New Songs", homeFeed.bestNewSongs.ifEmpty { liveSongs.drop(2).take(10) }, "Curated"),
                    Triple("New This Week", homeFeed.newThisWeek.ifEmpty { liveSongs.drop(4).take(10) }, "Fresh"),
                    Triple("Recent Releases", homeFeed.recentReleases.ifEmpty { liveSongs.drop(1).take(10) }, "Pressings"),
                    Triple("Trending Songs", homeFeed.trendingSongs.ifEmpty { liveSongs.take(12) }, "Momentum"),
                    Triple("Everyone's Listening To", homeFeed.everyoneListening.ifEmpty { liveSongs.reversed().take(10) }, "Popular"),
                    Triple("Shaadi Season", homeFeed.shaadiSeason.ifEmpty { liveSongs.take(10) }, "Special"),
                    Triple("Daily Top 100", homeFeed.dailyTop100.ifEmpty { liveSongs.take(12) }, "Global")
                )
                extraSongShelves.forEach { (shelfTitle, songs, eyebrowText) ->
                    if (songs.isNotEmpty()) {
                        item(key = "home-extra-$shelfTitle") {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                LevyraSectionHeading(
                                    title = shelfTitle,
                                    eyebrow = if (isAtelier) eyebrowText else null,
                                    onActionClick = { onSectionClick(shelfTitle) }
                                )
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 20.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    itemsIndexed(songs.take(12), key = { idx, s -> "${shelfTitle}_${s.id}_$idx" }) { _, song ->
                                        LevyraEditorialCard(
                                            title = if (shelfTitle == "New Albums") song.album.ifBlank { song.title } else song.title,
                                            subtitle = song.artist,
                                            artworkUrl = song.artworkUrl,
                                            cornerRadius = corner,
                                            cardWidth = if (isAtelier) 148.dp else 156.dp,
                                            onClick = { onOnlineSongClick(song, songs) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (showMixShelves && homeFeed.updatedPlaylists.isNotEmpty()) {
                item(key = "home-updated-playlists") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        LevyraSectionHeading(
                            title = "Updated Playlists",
                            eyebrow = if (isAtelier) "Playlists" else null,
                            onActionClick = { onSectionClick("Updated Playlists") }
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            itemsIndexed(homeFeed.updatedPlaylists.take(10), key = { idx, p -> "upl_${p.id}_$idx" }) { idx, pl ->
                                LevyraEditorialCard(
                                    title = pl.title,
                                    subtitle = pl.subtitle.ifBlank { "Updated playlist" },
                                    artworkUrl = pl.artworkUrl.ifBlank { liveSongs.getOrNull(idx)?.artworkUrl },
                                    cornerRadius = corner,
                                    cardWidth = if (isAtelier) 148.dp else 156.dp,
                                    onClick = { onCardClick(pl.title, pl.subtitle.ifBlank { "Updated Playlist" }) }
                                )
                            }
                        }
                    }
                }
            }

            item(key = "home-city-charts") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    LevyraSectionHeading(
                        title = "City Charts",
                        eyebrow = if (isAtelier) "Cities" else null,
                        onActionClick = { onSectionClick("Top 100: Global") }
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val cityColors = listOf(
                            listOf(Color(0xFF8E2DE2), Color(0xFF4A00E0)),
                            listOf(Color(0xFFFA233B), Color(0xFFFF6B81)),
                            listOf(Color(0xFF11998E), Color(0xFF38EF7D)),
                            listOf(Color(0xFF2E7CF6), Color(0xFF56CCF2)),
                            listOf(Color(0xFFF5A623), Color(0xFFD06A12)),
                            listOf(Color(0xFF414345), Color(0xFF232526))
                        )
                        itemsIndexed(homeFeed.cityCharts, key = { _, c -> "city_$c" }) { idx, city ->
                            Box(
                                modifier = Modifier
                                    .width(if (isAtelier) 148.dp else 156.dp)
                                    .height(104.dp)
                                    .clip(RoundedCornerShape(corner))
                                    .background(Brush.linearGradient(cityColors[idx % cityColors.size]))
                                    .clickable { onSectionClick("City Charts: $city") }
                                    .padding(14.dp)
                            ) {
                                Text(
                                    text = "TOP 25",
                                    color = Color.White.copy(alpha = 0.78f),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.4.sp,
                                    modifier = Modifier.align(Alignment.TopStart)
                                )
                                Text(
                                    text = if (isAtelier) city.uppercase() else city,
                                    color = Color.White,
                                    fontSize = if (isAtelier) 15.sp else 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.align(Alignment.BottomStart)
                                )
                            }
                        }
                    }
                }
            }

            // 6. Artists Shelf
            item(key = "home-artists") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    LevyraSectionHeading(
                        title = "Artists You Love",
                        eyebrow = if (isAtelier) "Catalog" else null,
                        onActionClick = { onSectionClick("Artists You Love") }
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(artists) { (artistName, imageUrl) ->
                            Column(
                                modifier = Modifier
                                    .width(104.dp)
                                    .clickable { onArtistClick(artistName) },
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                LevyraArtworkImage(
                                    artworkUrl = imageUrl,
                                    contentDescription = artistName,
                                    shape = CircleShape,
                                    showBorder = isAtelier,
                                    modifier = Modifier.size(104.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = artistName,
                                    color = tokens.primaryText,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium,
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

@Composable
fun LevyraSearchTab(
    contentPadding: PaddingValues,
    onCategoryClick: (title: String, subtitle: String) -> Unit,
    searchQuery: String = "",
    onSearchQueryChange: (String) -> Unit = {},
    searchResults: List<OnlineSong> = emptyList(),
    searchFilter: String = "All",
    onSearchFilterChange: (String) -> Unit = {},
    isSearching: Boolean = false,
    liveSongs: List<OnlineSong> = emptyList(),
    onOnlineSongClick: (OnlineSong, List<OnlineSong>) -> Unit = { _, _ -> },
    onMoreClick: (String, String) -> Unit = { _, _ -> },
    onArtistClick: (String) -> Unit = {},
    onScrollMinimizeChange: (Boolean) -> Unit = {},
    onProfileClick: () -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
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

    val tokens = ThemeProvider.tokens
    val preset = tokens.preset
    val isAtelier = preset == ThemePreset.AURA_DEFAULT
    val isSpotify = preset == ThemePreset.SPOTIFY
    val isYtm = preset == ThemePreset.YOUTUBE_MUSIC
    val corner: Dp = if (isAtelier) 4.dp else if (isSpotify) 8.dp else 14.dp

    val categories = remember {
        listOf(
            "Pop" to listOf(Color(0xFF2E7CF6), Color(0xFF56CCF2)),
            "Hip-Hop" to listOf(Color(0xFFF5A623), Color(0xFFD06A12)),
            "Chill" to listOf(Color(0xFF11998E), Color(0xFF38EF7D)),
            "R&B" to listOf(Color(0xFF8E2DE2), Color(0xFFE94057)),
            "Electronic" to listOf(Color(0xFF00B4DB), Color(0xFF0083B0)),
            "Indie" to listOf(Color(0xFF654EA3), Color(0xFFEAAFC8)),
            "Workout" to listOf(Color(0xFFFF416C), Color(0xFFFF4B2B)),
            "Focus" to listOf(Color(0xFF2B5876), Color(0xFF4E4376))
        )
    }
    val filters = remember { listOf("All", "Songs", "Artists", "Albums") }
    val quickPicks = remember(liveSongs, searchFilter) {
        if (searchFilter == "Artists") {
            liveSongs.distinctBy { it.artist.lowercase() }.take(4)
        } else {
            liveSongs.take(4)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(tokens.background)
    ) {
        if (isAtelier && tokens.isDark) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(tokens.accent.copy(alpha = 0.14f), Color.Transparent)
                        )
                    )
            )
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(top = 12.dp, bottom = contentPadding.calculateBottomPadding()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "search-header") {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            if (isAtelier) {
                                AtelierSectionLabel(text = "ATELIER · ARCHIVE")
                            }
                            Text(
                                text = "Search",
                                color = tokens.primaryText,
                                fontSize = when {
                                    isYtm -> 24.sp
                                    isSpotify -> 24.sp
                                    isAtelier -> 30.sp
                                    else -> 34.sp
                                },
                                fontWeight = when {
                                    isSpotify -> FontWeight.ExtraBold
                                    isAtelier -> FontWeight.Medium
                                    else -> FontWeight.Bold
                                },
                                letterSpacing = (-0.6).sp
                            )
                        }
                        LevyraIconCircleButton(
                            icon = Icons.Rounded.Person,
                            contentDescription = "Profile",
                            onClick = onProfileClick
                        )
                    }

                    LevyraSearchField(
                        query = searchQuery,
                        onQueryChange = onSearchQueryChange,
                        placeholder = if (isSpotify) "What do you want to listen to?" else "Songs, artists, albums...",
                        tokens = tokens,
                        onSubmit = {
                            keyboardController?.hide()
                            focusManager.clearFocus()
                        }
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(filters) { filter ->
                            LevyraPillChip(
                                label = filter,
                                selected = searchFilter == filter,
                                onClick = { onSearchFilterChange(filter) }
                            )
                        }
                    }
                }
            }

            if (searchQuery.isBlank()) {
                if (quickPicks.isNotEmpty()) {
                    item(key = "search-trending-heading") {
                        LevyraSectionHeading(
                            title = when {
                                isYtm -> "Quick picks"
                                isSpotify -> "Trending now"
                                else -> "Trending Now"
                            },
                            eyebrow = if (isAtelier) "In Rotation" else null
                        )
                    }
                    item(key = "search-trending-list") {
                        Column(
                            modifier = if (isAtelier && tokens.isDark) {
                                Modifier
                                    .padding(horizontal = 20.dp)
                                    .fillMaxWidth()
                                    .atelierPanelSegment(top = true, bottom = true)
                                    .padding(vertical = 4.dp)
                            } else {
                                Modifier.fillMaxWidth()
                            }
                        ) {
                            quickPicks.forEach { song ->
                                if (searchFilter == "Artists") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onArtistClick(song.artist) }
                                            .padding(horizontal = if (isAtelier && tokens.isDark) 14.dp else 20.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        LevyraArtworkImage(
                                            artworkUrl = song.artworkUrl,
                                            contentDescription = song.artist,
                                            shape = CircleShape,
                                            showBorder = isAtelier,
                                            modifier = Modifier.size(44.dp)
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = song.artist,
                                                color = tokens.primaryText,
                                                fontSize = 14.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "Artist",
                                                color = tokens.secondaryText,
                                                fontSize = 12.sp
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                            contentDescription = null,
                                            tint = tokens.tertiaryText,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                } else {
                                    LevyraTrackRow(
                                        title = song.title,
                                        subtitle = song.artist,
                                        artworkUrl = song.artworkUrl,
                                        cornerRadius = if (isAtelier) 3.dp else 8.dp,
                                        horizontalPadding = if (isAtelier && tokens.isDark) 14.dp else 20.dp,
                                        onClick = { onOnlineSongClick(song, liveSongs) },
                                        onMoreClick = { onMoreClick(song.title, song.artist) }
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "search-browse-heading") {
                    LevyraSectionHeading(
                        title = if (isSpotify) "Browse all" else "Browse Categories",
                        eyebrow = if (isAtelier) "Index" else null
                    )
                }

                if (isAtelier && tokens.isDark) {
                    item(key = "search-atelier-index") {
                        Column(
                            modifier = Modifier
                                .padding(horizontal = 20.dp)
                                .fillMaxWidth()
                                .atelierPanelSegment(top = true, bottom = true)
                        ) {
                            categories.forEachIndexed { idx, (label, colors) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onCategoryClick(label, "Mood & Genre") }
                                        .padding(horizontal = 14.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(Brush.linearGradient(colors))
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = label.uppercase(),
                                        color = tokens.primaryText,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = 1.4.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = tokens.tertiaryText,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                if (idx < categories.lastIndex) {
                                    HorizontalDivider(
                                        color = AtelierTokens.Hairline,
                                        thickness = 0.6.dp,
                                        modifier = Modifier.padding(start = 36.dp, end = 14.dp)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    items(categories.chunked(2)) { pair ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { (label, colors) ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(84.dp)
                                        .clip(RoundedCornerShape(corner))
                                        .background(Brush.linearGradient(colors))
                                        .clickable { onCategoryClick(label, "Mood & Genre") }
                                        .padding(14.dp)
                                ) {
                                    Text(
                                        text = label,
                                        color = Color.White,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.align(Alignment.BottomStart)
                                    )
                                }
                            }
                            if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            } else if (isSearching && searchResults.isEmpty()) {
                item(key = "search-loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = tokens.accent,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            } else if (searchResults.isEmpty()) {
                item(key = "search-empty") {
                    Text(
                        text = "No results for \"$searchQuery\"",
                        color = tokens.secondaryText,
                        fontSize = 14.5.sp,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp)
                    )
                }
            } else {
                val displayResults = when (searchFilter) {
                    "Artists" -> searchResults.distinctBy { it.artist.lowercase() }
                    "Albums" -> searchResults.filter { it.album.isNotBlank() }.distinctBy { it.album.lowercase() }
                    else -> searchResults
                }
                itemsIndexed(displayResults, key = { idx, s -> "${s.id}_$idx" }) { _, song ->
                    if (searchFilter == "Artists") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onArtistClick(song.artist) }
                                .padding(horizontal = 20.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LevyraArtworkImage(
                                artworkUrl = song.artworkUrl,
                                contentDescription = song.artist,
                                shape = CircleShape,
                                showBorder = isAtelier,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = song.artist,
                                    color = tokens.primaryText,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Artist",
                                    color = tokens.secondaryText,
                                    fontSize = 12.5.sp
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = tokens.tertiaryText,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    } else if (searchFilter == "Albums") {
                        LevyraTrackRow(
                            title = song.album,
                            subtitle = "Album · ${song.artist}",
                            artworkUrl = song.artworkUrl,
                            cornerRadius = if (isAtelier) 3.dp else 8.dp,
                            onClick = { onCategoryClick(song.album, "Album") }
                        )
                    } else {
                        LevyraTrackRow(
                            title = song.title,
                            subtitle = song.artist,
                            artworkUrl = song.artworkUrl,
                            cornerRadius = if (isAtelier) 3.dp else 8.dp,
                            onClick = { onOnlineSongClick(song, searchResults) },
                            onMoreClick = { onMoreClick(song.title, song.artist) }
                        )
                    }
                }
            }
        }
    }
}

private fun filterSongsForMood(
    songs: List<OnlineSong>,
    mood: String
): List<OnlineSong> {
    if (songs.isEmpty() || mood == "All") return songs
    val keywords = when (mood) {
        "Energize" -> listOf("party", "dance", "remix", "hype", "fast", "club", "beat", "fire", "up")
        "Relax" -> listOf("chill", "lofi", "slow", "night", "acoustic", "calm", "soft", "rain", "sleep")
        "Focus" -> listOf("focus", "study", "instrumental", "piano", "ambient", "deep", "theme", "flow")
        "Workout" -> listOf("gym", "workout", "run", "power", "bass", "trap", "beast", "phonk", "hard")
        else -> emptyList()
    }
    if (keywords.isEmpty()) return songs
    val matched = songs.filter { song ->
        val haystack = "${song.title} ${song.artist}".lowercase()
        keywords.any { haystack.contains(it) }
    }
    if (matched.size >= 3) return matched
    val offset = when (mood) {
        "Energize" -> 1
        "Relax" -> 2
        "Focus" -> 3
        "Workout" -> 4
        else -> 0
    } % songs.size
    return songs.drop(offset) + songs.take(offset)
}
