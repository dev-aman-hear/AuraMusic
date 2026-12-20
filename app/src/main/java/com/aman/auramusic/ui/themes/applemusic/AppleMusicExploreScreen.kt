package com.aman.auramusic.ui.themes.applemusic

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aman.auramusic.online.model.AuraExploreFeed
import com.aman.auramusic.online.model.OnlineSong
import com.aman.auramusic.ui.applemusic.ArtworkSmartCache
import com.aman.auramusic.ui.applemusic.ScrollMinimizeEffect

@Composable
fun AppleMusicExploreScreen(
    contentPadding: PaddingValues,
    onSongClick: (title: String, artist: String) -> Unit,
    onPlaylistClick: (title: String, subtitle: String) -> Unit,
    liveSongs: List<OnlineSong> = emptyList(),
    featuredSongs: List<OnlineSong> = emptyList(),
    latestReleaseSongs: List<OnlineSong> = emptyList(),
    musicVideoSongs: List<OnlineSong> = emptyList(),
    exploreFeed: AuraExploreFeed = AuraExploreFeed(),
    currentTrackId: String? = null,
    onOnlineSongClick: (OnlineSong, List<OnlineSong>) -> Unit = { _, _ -> },
    onMoreClick: (String, String) -> Unit = { _, _ -> },
    onSectionClick: (String) -> Unit = {},
    onScrollMinimizeChange: (Boolean) -> Unit = {},
    onProfileClick: () -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier
) {
    ScrollMinimizeEffect(listState = listState, onScrollMinimizeChange = onScrollMinimizeChange)
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val effectiveExploreFeed = remember(exploreFeed, featuredSongs, latestReleaseSongs, liveSongs) {
        if (featuredSongs.isEmpty() && latestReleaseSongs.isEmpty() && liveSongs.isEmpty()) {
            com.aman.auramusic.online.model.AuraSeedCatalog.exploreFeedFallback(exploreFeed)
        } else exploreFeed
    }

    val fallbackPool = remember(featuredSongs, latestReleaseSongs, liveSongs, effectiveExploreFeed) {
        (featuredSongs + latestReleaseSongs + liveSongs + effectiveExploreFeed.newReleases).distinctBy { it.id }
    }
    val heroItems = remember(featuredSongs, effectiveExploreFeed.trackOfTheMoment, fallbackPool) {
        val seed = listOfNotNull(effectiveExploreFeed.trackOfTheMoment) + featuredSongs + fallbackPool
        val pool = seed.distinctBy { it.id }.take(4)
        val headings = listOf("Featured Release", "New Music", "Spatial Audio", "Spotlight")
        val descriptions = listOf(
            "Standout new music picked by editors.",
            "Fresh tracks turning heads this week.",
            "Immersive mixes crafted for headphones.",
            "A defining sound of the moment."
        )
        pool.mapIndexed { idx, song ->
            AppleMusicHeroModel(
                key = "am_new_ios27_hero_${song.id}_$idx",
                heading = headings[idx % headings.size],
                title = song.title,
                subtitle = song.artist,
                description = descriptions[idx % descriptions.size],
                imageUrl = song.artworkUrl,
                coverUrl = song.artworkUrl,
                backgroundColor = AppleMusicDesign.groupedBackground,
                onClick = { onOnlineSongClick(song, pool) }
            )
        }
    }
    val newReleasesPool = remember(effectiveExploreFeed.newReleases, latestReleaseSongs, fallbackPool) {
        effectiveExploreFeed.newReleases.ifEmpty { latestReleaseSongs }.ifEmpty { fallbackPool }.take(16)
    }
    val topSongsPool = remember(liveSongs, featuredSongs, fallbackPool) {
        (liveSongs + featuredSongs).distinctBy { it.id }.ifEmpty { fallbackPool }.take(16)
    }
    val videosPool = remember(musicVideoSongs, fallbackPool) {
        musicVideoSongs.ifEmpty { fallbackPool.takeLast(6) }.take(6)
    }
    val chartCards = remember {
        listOf(
            AppleMusicChartCardModel("am_new_ios27_c1", "Top 100", "Global", "Top 100: Global", "Updated daily") { onSectionClick("Top 100: Global") },
            AppleMusicChartCardModel("am_new_ios27_c2", "Daily", "Top 100", "Daily Top 100", "Most played today") { onSectionClick("Daily Top 100") },
            AppleMusicChartCardModel("am_new_ios27_c3", "Viral", "Hits", "Viral Hits", "Trending worldwide") { onSectionClick("Trending Songs") }
        )
    }
    val moodTiles = remember {
        listOf(
            "Feel Good" to Color(0xFFE07A1F),
            "Chill" to Color(0xFF1F7F6E),
            "Party" to Color(0xFFD62B54),
            "Workout" to Color(0xFF4757CC),
            "Focus" to Color(0xFF2D4D68),
            "Late Night" to Color(0xFF3E3563)
        )
    }
    val curatedPlaylists = remember(fallbackPool) {
        listOf(
            Triple("New Music Daily", "Updated today", listOf(Color(0xFFFA233B), Color(0xFFFF6B81))),
            Triple("Today's Hits", "Pop & Dance", listOf(Color(0xFF2E7CF6), Color(0xFF56CCF2))),
            Triple("R&B Now", "Smooth & Soulful", listOf(Color(0xFF8E2DE2), Color(0xFF4A00E0))),
            Triple("Rap Life", "Hip-Hop & Trap", listOf(Color(0xFFF5A623), Color(0xFFD06A12)))
        ).mapIndexed { idx, (title, subtitle, colors) ->
            AppleMusicCardModel(
                key = "am_new_ios27_pl_$idx",
                title = title,
                subtitle = subtitle,
                artworkUrl = ArtworkSmartCache.get("playlist:$title") ?: fallbackPool.getOrNull(idx)?.artworkUrl.orEmpty(),
                fallbackColors = colors,
                onClick = { onPlaylistClick(title, subtitle) }
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AppleMusicDesign.background)
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = statusBarTop + 8.dp,
                bottom = contentPadding.calculateBottomPadding()
            ),
            verticalArrangement = Arrangement.spacedBy(AppleMusicDesign.sectionGap)
        ) {
            item(key = "am-new-title") {
                Column(modifier = Modifier.padding(horizontal = AppleMusicDesign.gutter)) {
                    Text(
                        text = "Explore",
                        color = AppleMusicDesign.label,
                        fontSize = 34.sp,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Discover new music, trends and videos",
                        color = AppleMusicDesign.secondaryLabel,
                        fontSize = 14.sp
                    )
                }
            }

            item(key = "am-explore-links") {
                Column(modifier = Modifier.padding(horizontal = AppleMusicDesign.gutter)) {
                    listOf(
                        Triple("New releases", Icons.Rounded.AutoAwesome, "New Releases"),
                        Triple("Moods & genres", Icons.Rounded.Mood, "Moods & Genres"),
                        Triple("Charts", Icons.AutoMirrored.Rounded.TrendingUp, "Top 100: Global")
                    ).forEachIndexed { idx, (label, icon, dest) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSectionClick(dest) }
                                .padding(vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = AppleMusicDesign.accent,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(14.dp))
                            Text(
                                text = label,
                                color = AppleMusicDesign.accent,
                                fontSize = 18.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = AppleMusicDesign.tertiaryLabel,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        if (idx < 2) {
                            HorizontalDivider(color = AppleMusicDesign.separator, thickness = 0.5.dp)
                        }
                    }
                }
            }

            if (newReleasesPool.isNotEmpty()) {
                item(key = "am-fresh-currents") {
                    var selectedRegion by remember { mutableStateOf("USA") }
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = AppleMusicDesign.gutter),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Fresh currents",
                                color = AppleMusicDesign.label,
                                fontSize = 22.sp,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                            )
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(AppleMusicDesign.accent.copy(alpha = 0.16f))
                                    .clickable { onOnlineSongClick(newReleasesPool.first(), newReleasesPool) }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(AppleMusicDesign.accent),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(12.dp))
                                }
                                Text(
                                    text = "PLAY",
                                    color = AppleMusicDesign.label,
                                    fontSize = 11.5.sp,
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                                )
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = AppleMusicDesign.gutter),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("USA", "Worldwide").forEach { region ->
                                val active = selectedRegion == region
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(CircleShape)
                                        .background(if (active) AppleMusicDesign.accent else AppleMusicDesign.groupedBackground)
                                        .clickable { selectedRegion = region }
                                        .padding(vertical = 9.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = region,
                                        color = if (active) Color.White else AppleMusicDesign.secondaryLabel,
                                        fontSize = 13.5.sp,
                                        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                        if (heroItems.isNotEmpty()) {
                            val displayHeroes = remember(heroItems, selectedRegion) {
                                if (selectedRegion == "Worldwide" && heroItems.size > 1) {
                                    heroItems.reversed()
                                } else {
                                    heroItems
                                }
                            }
                            AppleMusicHeroCarousel(displayHeroes)
                        }
                    }
                }
            }

            if (topSongsPool.isNotEmpty()) {
                item(key = "am-tracks-of-moment") {
                    Column {
                        AppleMusicSectionHeader(
                            title = "Tracks of the moment",
                            onSeeAll = { onSectionClick("Trending Songs") }
                        )
                        AppleMusicSongColumns(
                            tracks = topSongsPool,
                            rows = 4,
                            currentId = currentTrackId,
                            onPlay = { song -> onOnlineSongClick(song, topSongsPool) },
                            onMore = { song -> onMoreClick(song.title, song.artist) }
                        )
                    }
                }
            }

            item(key = "am-mood-journey") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = AppleMusicDesign.gutter),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Mood Journey",
                                color = AppleMusicDesign.label,
                                fontSize = 22.sp,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                            )
                            Text(
                                text = "Draw how the music should feel over time",
                                color = AppleMusicDesign.secondaryLabel,
                                fontSize = 13.sp
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(AppleMusicDesign.groupedBackground)
                                .clickable { onSectionClick("Moods & Genres") },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = AppleMusicDesign.label, modifier = Modifier.size(18.dp))
                        }
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = AppleMusicDesign.gutter),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(
                            listOf(
                                Triple("Sunrise", listOf(Color(0xFFB37B56), Color(0xFF4F2B38)), "Morning energy"),
                                Triple("Wind down", listOf(Color(0xFF5354A6), Color(0xFF282852)), "Evening calm"),
                                Triple("Summit", listOf(Color(0xFF2C7F6C), Color(0xFF17453B)), "Peak focus")
                            )
                        ) { (title, colors, sub) ->
                            Column(
                                modifier = Modifier
                                    .width(156.dp)
                                    .clickable { onPlaylistClick(title, sub) }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(156.dp)
                                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
                                        .background(Brush.verticalGradient(colors))
                                        .padding(12.dp)
                                ) {
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        val w = size.width
                                        val h = size.height
                                        val path = androidx.compose.ui.graphics.Path().apply {
                                            when (title) {
                                                "Sunrise" -> {
                                                    moveTo(0f, h * 0.72f)
                                                    cubicTo(w * 0.35f, h * 0.65f, w * 0.65f, h * 0.48f, w, h * 0.35f)
                                                }
                                                "Wind down" -> {
                                                    moveTo(0f, h * 0.38f)
                                                    cubicTo(w * 0.35f, h * 0.48f, w * 0.65f, h * 0.65f, w, h * 0.74f)
                                                }
                                                else -> {
                                                    moveTo(0f, h * 0.72f)
                                                    cubicTo(w * 0.35f, h * 0.30f, w * 0.65f, h * 0.28f, w, h * 0.46f)
                                                }
                                            }
                                        }
                                        drawPath(
                                            path = path,
                                            color = Color.White.copy(alpha = 0.72f),
                                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3f)
                                        )
                                        val dotCenter = when (title) {
                                            "Sunrise" -> androidx.compose.ui.geometry.Offset(w * 0.76f, h * 0.24f)
                                            "Wind down" -> androidx.compose.ui.geometry.Offset(w * 0.22f, h * 0.26f)
                                            else -> androidx.compose.ui.geometry.Offset(w * 0.52f, h * 0.22f)
                                        }
                                        drawCircle(
                                            color = Color.White.copy(alpha = 0.90f),
                                            radius = 10f,
                                            center = dotCenter
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(Color.White),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, null, tint = Color.Black, modifier = Modifier.size(20.dp))
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(title, color = AppleMusicDesign.label, fontSize = 14.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            item(key = "am-new-charts") {
                Column {
                    AppleMusicSectionHeader(
                        title = "Daily Top 100",
                        onSeeAll = { onSectionClick("Top 100: Global") }
                    )
                    AppleMusicChartCarousel(chartCards)
                }
            }

            if (topSongsPool.isNotEmpty()) {
                item(key = "am-new-top-songs") {
                    Column {
                        AppleMusicSectionHeader(
                            title = "Top Songs",
                            onSeeAll = { onSectionClick("Top 100: Global") }
                        )
                        AppleMusicSongColumns(
                            tracks = topSongsPool,
                            rows = 4,
                            currentId = currentTrackId,
                            onPlay = { song -> onOnlineSongClick(song, topSongsPool) },
                            onMore = { song -> onMoreClick(song.title, song.artist) }
                        )
                    }
                }
            }

            item(key = "am-new-moods") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    AppleMusicSectionHeader(
                        title = "Moods & Genres",
                        onSeeAll = { onSectionClick("Moods & Genres") }
                    )
                    Column(
                        modifier = Modifier.padding(horizontal = AppleMusicDesign.gutter),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        moodTiles.chunked(2).forEachIndexed { rowIdx, pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                pair.forEachIndexed { colIdx, (label, tint) ->
                                    val art = fallbackPool.getOrNull((rowIdx * 2 + colIdx) % fallbackPool.size.coerceAtLeast(1))?.artworkUrl
                                    AppleMusicCategoryTile(
                                        label = label,
                                        artworkUrl = art,
                                        tint = tint,
                                        onClick = { onPlaylistClick(label, "Mood & Genre") },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            if (videosPool.isNotEmpty()) {
                item(key = "am-new-videos") {
                    Column {
                        AppleMusicSectionHeader(
                            title = "Music Videos",
                            onSeeAll = { onSectionClick("Music Videos") }
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = AppleMusicDesign.gutter),
                            horizontalArrangement = Arrangement.spacedBy(AppleMusicDesign.itemGap)
                        ) {
                            items(videosPool, key = { "am_vid_${it.id}" }) { video ->
                                Column(
                                    modifier = Modifier
                                        .width(232.dp)
                                        .clickable { onOnlineSongClick(video, videosPool) }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(16f / 9f)
                                    ) {
                                        AppleMusicArtworkFrame(
                                            artworkUrl = video.artworkUrl,
                                            contentDescription = video.title,
                                            shape = AppleMusicDesign.artworkShape,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(8.dp)
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.62f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.PlayArrow,
                                                contentDescription = "Play",
                                                tint = Color.White,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(5.dp))
                                    Text(
                                        text = video.title,
                                        color = AppleMusicDesign.label,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = video.artist,
                                        color = AppleMusicDesign.secondaryLabel,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "am-new-playlists") {
                Column {
                    AppleMusicSectionHeader(
                        title = "Updated Playlists",
                        onSeeAll = { onSectionClick("Updated Playlists") }
                    )
                    AppleMusicCardCarousel(curatedPlaylists, rows = 1)
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(statusBarTop + 12.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            AppleMusicDesign.background,
                            AppleMusicDesign.background.copy(alpha = 0.92f),
                            Color.Transparent
                        )
                    )
                )
        )
    }
}
