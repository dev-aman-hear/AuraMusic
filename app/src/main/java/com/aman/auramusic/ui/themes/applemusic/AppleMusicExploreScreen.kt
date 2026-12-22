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
