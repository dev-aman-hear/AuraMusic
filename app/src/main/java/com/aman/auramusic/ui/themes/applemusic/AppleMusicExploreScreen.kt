package com.aman.auramusic.ui.themes.applemusic

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.aman.auramusic.online.model.*
import com.aman.auramusic.online.network.apple.AppleCityChart
import com.aman.auramusic.online.network.apple.AppleDailyChart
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
    homeFeed: AuraHomeFeed = AuraHomeFeed(),
    homeHistory: List<OnlineSong> = emptyList(),
    exploreFeed: AuraExploreFeed = AuraExploreFeed(),
    dailyCharts: List<AppleDailyChart> = emptyList(),
    cityCharts: List<AppleCityChart> = emptyList(),
    onOpenChart: (AuraChartRef) -> Unit = {},
    currentTrackId: String? = null,
    onOnlineSongClick: (OnlineSong, List<OnlineSong>) -> Unit = { _, _ -> },
    onMoreClick: (String, String) -> Unit = { _, _ -> },
    onSectionClick: (String) -> Unit = {},
    onScrollMinimizeChange: (Boolean) -> Unit = {},
    onProfileClick: () -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier
) {
    ScrollMinimizeEffect(listState, onScrollMinimizeChange)
    val live = liveSongs.toList()
    val featured = featuredSongs.toList()
    val latest = latestReleaseSongs.toList()
    val videos = musicVideoSongs.toList()
    val history = homeHistory.toList()
    val plan = remember(exploreFeed, live, featured, latest, videos, homeFeed, history) {
        explorePlan(exploreFeed, live, featured, latest, videos, homePlan(homeFeed, live, history))
    }
    val inset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val heroes = plan.heroes.mapIndexed { i, song ->
        AppleMusicHeroModel("story-$i-${song.id}",
            listOf("TRACK OF THE MOMENT", "NEW MUSIC", "IN THE SPOTLIGHT", "FRESH CURRENTS")[i],
            song.title, song.artist, song.releaseName().ifBlank { song.year },
            song.artworkUrl, song.artworkUrl) { onOnlineSongClick(song, plan.heroes) }
    }
    val fallbackCharts = listOf(
        AppleMusicChartCardModel("global", "Top 100", "Global", "Top 100: Global", "Updated daily") { onSectionClick("Top 100: Global") },
        AppleMusicChartCardModel("viral", "Viral", "Hits", "Trending Songs", "Trending now") { onSectionClick("Trending Songs") },
        AppleMusicChartCardModel("year", "Top Songs", homeFeed.year.toString(), "Top Songs of ${homeFeed.year}", "Year in music") {
            onSectionClick("Top Songs of ${homeFeed.year}")
        }
    )
    LazyColumn(modifier.fillMaxSize().background(AppleMusicDesign.background), state = listState,
        contentPadding = PaddingValues(top = inset + 8.dp, bottom = contentPadding.calculateBottomPadding() + 24.dp),
        verticalArrangement = Arrangement.spacedBy(AppleMusicDesign.sectionGap)) {
        item("title") { AppleMusicLargeTitle("New", "Settings", onProfileClick) }
        if (heroes.isNotEmpty()) item("editorial") { AppleMusicHeroCarousel(heroes) }

        fun LazyListScope.songs(title: String, queue: List<OnlineSong>) {
            if (queue.isEmpty()) return
            item(title) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppleMusicSectionHeader(title, { onSectionClick(title) })
                    AppleMusicSongColumns(queue, currentId = currentTrackId,
                        onPlay = { onOnlineSongClick(it, queue) }, onMore = { onMoreClick(it.title, it.artist) })
                }
            }
        }
        fun LazyListScope.covers(title: String, queue: List<OnlineSong>) {
            if (queue.isEmpty()) return
            item(title) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AppleMusicSectionHeader(title, { onSectionClick(title) })
                    AppleMusicCardCarousel(queue.mapIndexed { index, song ->
                        AppleMusicCardModel("$title-$index", song.title, song.artist, song.artworkUrl) {
                            onOnlineSongClick(song, queue)
                        }
                    })
                }
            }
        }
        songs("New Releases", plan.newSongs)
        covers("Fresh Currents", plan.currents)
        if (dailyCharts.isNotEmpty()) {
            item("daily-top-100") {
                AppleDailyTop100Shelf(
                    charts = dailyCharts,
                    onOpenChart = onOpenChart,
                    onSeeAll = { onSectionClick("Daily Top 100") }
                )
            }
        } else {
            item("charts") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AppleMusicSectionHeader("Charts", { onSectionClick("Top 100: Global") })
                    AppleMusicChartCarousel(fallbackCharts)
                }
            }
        }
        if (cityCharts.isNotEmpty()) {
            item("city-charts") {
                AppleCityChartsShelf(
                    cities = cityCharts,
                    onOpenChart = onOpenChart,
                    onSeeAll = { onSectionClick("City Charts") }
                )
            }
        }
        songs("Fresh Finds", plan.samples)
        covers("Music Videos", plan.videos)
        if (plan.newSongs.isEmpty()) item("new-link") {
            AppleMusicSectionHeader("New Releases", { onSectionClick("New Releases") })
        }
        item("moods") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AppleMusicSectionHeader("Moods & Genres", { onSectionClick("Moods & Genres") })
                val moods = appleCategories.take(8)
                val images = (exploreFeed.samples + live + latest).distinctBy { it.artworkUrl }
                moods.chunked(2).forEachIndexed { row, pair ->
                    Row(Modifier.padding(horizontal = AppleMusicDesign.gutter), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        pair.forEachIndexed { column, (title, color) ->
                            AppleMusicCategoryTile(title, images.getOrNull(row * 2 + column)?.artworkUrl, color,
                                { onPlaylistClick(title, "Mood & Genre") }, Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

private data class YearChartCardSpec(
    val id: String,
    val eyebrow: String,
    val title: String,
    val subtitle: String,
    val playlistTitle: String,
    val playlistSubtitle: String,
    val gradient: List<Color>,
    val chartMatcher: ((AppleDailyChart) -> Boolean)? = null
)

@Composable
internal fun SongsOfYearShelf(
    year: Int,
    dailyCharts: List<AppleDailyChart>,
    artworks: List<String>,
    onOpenChart: (AuraChartRef) -> Unit,
    onOpenPlaylist: (String, String) -> Unit,
    onSeeAll: () -> Unit
) {
    val cards = remember(year) {
        listOf(
            YearChartCardSpec(
                id = "global",
                eyebrow = "TOP 100",
                title = "Global",
                subtitle = "Worldwide daily hits",
                playlistTitle = "Top 100: Global",
                playlistSubtitle = "Global Top 100 • $year",
                gradient = listOf(Color(0xFFFA2D55), Color(0xFF8C1446)),
                chartMatcher = { it.global }
            ),
            YearChartCardSpec(
                id = "india",
                eyebrow = "TOP 100",
                title = "India",
                subtitle = "India's biggest tracks",
                playlistTitle = "Top 100: India",
                playlistSubtitle = "India Top 100 • $year",
                gradient = listOf(Color(0xFFFF6B35), Color(0xFF9E2A2B)),
                chartMatcher = { it.label.contains("India", ignoreCase = true) }
            ),
            YearChartCardSpec(
                id = "shazam",
                eyebrow = "SHAZAM",
                title = "Top 200",
                subtitle = "Most Shazamed now",
                playlistTitle = "Shazam Top 200 Global $year",
                playlistSubtitle = "Shazam • Global Chart",
                gradient = listOf(Color(0xFF0088FF), Color(0xFF1D358F))
            ),
            YearChartCardSpec(
                id = "shazam_discovery",
                eyebrow = "SHAZAM",
                title = "Discovery",
                subtitle = "Rising songs to know",
                playlistTitle = "Shazam Discovery Top 50 $year",
                playlistSubtitle = "Shazam • Discovery",
                gradient = listOf(Color(0xFF00B4D8), Color(0xFF023E8A))
            ),
            YearChartCardSpec(
                id = "viral",
                eyebrow = "VIRAL 50",
                title = "Viral Hits",
                subtitle = "Blowing up everywhere",
                playlistTitle = "Viral Hits $year",
                playlistSubtitle = "Trending Playlist • $year",
                gradient = listOf(Color(0xFF9D4EDD), Color(0xFF5A189A))
            ),
            YearChartCardSpec(
                id = "todays_hits",
                eyebrow = "PLAYLIST",
                title = "Today's Hits",
                subtitle = "Fresh chart essentials",
                playlistTitle = "Today's Hits $year",
                playlistSubtitle = "Editorial Mix • $year",
                gradient = listOf(Color(0xFF2EC4B6), Color(0xFF0B525B))
            ),
            YearChartCardSpec(
                id = "bollywood",
                eyebrow = "INDIA",
                title = "Bollywood",
                subtitle = "Top Hindi hits of $year",
                playlistTitle = "Top Bollywood Songs $year",
                playlistSubtitle = "Bollywood • $year",
                gradient = listOf(Color(0xFFE07A5F), Color(0xFF7F1D1D))
            ),
            YearChartCardSpec(
                id = "best_of_year",
                eyebrow = "BEST OF",
                title = "$year",
                subtitle = "Defining tracks of $year",
                playlistTitle = "Top Songs of $year",
                playlistSubtitle = "Year in Music • $year",
                gradient = listOf(Color(0xFF3A3A44), Color(0xFF141418))
            )
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AppleMusicSectionHeader("Songs of $year", onSeeAll)
        LazyRow(
            contentPadding = PaddingValues(horizontal = AppleMusicDesign.gutter),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(cards, key = { _, c -> "y26_${c.id}" }) { index, card ->
                val bgArt = artworks.getOrNull(index)
                val shape = RoundedCornerShape(14.dp)
                Column(
                    modifier = Modifier
                        .width(164.dp)
                        .clickable {
                            val matchedChart = card.chartMatcher?.let { matcher -> dailyCharts.firstOrNull(matcher) }
                            if (matchedChart != null) {
                                onOpenChart(AuraChartRef.Country(matchedChart))
                            } else {
                                onOpenPlaylist(card.playlistTitle, card.playlistSubtitle)
                            }
                        }
                ) {
                    Box(
                        modifier = Modifier
                            .size(164.dp)
                            .clip(shape)
                            .background(Brush.linearGradient(card.gradient))
                            .border(0.5.dp, Color.White.copy(alpha = 0.16f), shape)
                    ) {
                        if (!bgArt.isNullOrBlank()) {
                            AppleMusicArtworkFrame(
                                artworkUrl = bgArt,
                                contentDescription = null,
                                shape = shape,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .alpha(0.28f)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        0f to card.gradient.first().copy(alpha = 0.42f),
                                        0.55f to card.gradient.last().copy(alpha = 0.68f),
                                        1f to Color.Black.copy(alpha = 0.56f)
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = card.eyebrow,
                                color = Color.White.copy(alpha = 0.86f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.1.sp,
                                maxLines = 1
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = card.title,
                                    color = Color.White,
                                    fontSize = 24.sp,
                                    lineHeight = 27.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.4).sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "$year",
                                    color = Color.White.copy(alpha = 0.78f),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${card.eyebrow.lowercase().replaceFirstChar { it.uppercase() }} • ${card.title}",
                        color = AppleMusicDesign.label,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = card.subtitle,
                        color = AppleMusicDesign.secondaryLabel,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
