package com.aman.auramusic.ui.themes.applemusic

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
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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

    val fallbackPool = remember(featuredSongs, latestReleaseSongs, liveSongs) {
        (featuredSongs + latestReleaseSongs + liveSongs).distinctBy { it.id }
    }
    val heroItems = remember(featuredSongs, exploreFeed.trackOfTheMoment, fallbackPool) {
        val seed = listOfNotNull(exploreFeed.trackOfTheMoment) + featuredSongs + fallbackPool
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
    val newReleasesPool = remember(exploreFeed.newReleases, latestReleaseSongs, fallbackPool) {
        exploreFeed.newReleases.ifEmpty { latestReleaseSongs }.ifEmpty { fallbackPool }.take(16)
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
                AppleMusicLargeTitle(
                    title = "New",
                    moreLabel = "Settings",
                    onMore = onProfileClick
                )
            }

            if (heroItems.isNotEmpty()) {
                item(key = "am-new-heroes") {
                    AppleMusicHeroCarousel(heroItems)
                }
            }

            if (newReleasesPool.isNotEmpty()) {
                item(key = "am-new-releases") {
                    Column {
                        AppleMusicSectionHeader(
                            title = "New Releases",
                            onSeeAll = { onSectionClick("New Releases") }
                        )
                        AppleMusicSongColumns(
                            tracks = newReleasesPool,
                            rows = 4,
                            currentId = currentTrackId,
                            onPlay = { song -> onOnlineSongClick(song, newReleasesPool) },
                            onMore = { song -> onMoreClick(song.title, song.artist) }
                        )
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
