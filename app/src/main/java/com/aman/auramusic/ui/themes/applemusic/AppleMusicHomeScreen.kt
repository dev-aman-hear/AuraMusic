package com.aman.auramusic.ui.themes.applemusic

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.aman.auramusic.online.model.AuraHomeFeed
import com.aman.auramusic.online.model.OnlineSong
import com.aman.auramusic.ui.applemusic.ArtworkSmartCache
import com.aman.auramusic.ui.applemusic.ScrollMinimizeEffect

@Composable
fun AppleMusicHomeScreen(
    contentPadding: PaddingValues,
    onHeroClick: (title: String, subtitle: String) -> Unit,
    onCardClick: (title: String, subtitle: String) -> Unit,
    liveSongs: List<OnlineSong> = emptyList(),
    recentlyPlayedSongs: List<OnlineSong> = emptyList(),
    liveArtists: List<Pair<String, String?>> = emptyList(),
    homeFeed: AuraHomeFeed = AuraHomeFeed(),
    currentTrackId: String? = null,
    onOnlineSongClick: (OnlineSong, List<OnlineSong>) -> Unit = { _, _ -> },
    onMoreClick: (String, String) -> Unit = { _, _ -> },
    onArtistClick: (String) -> Unit = {},
    onSectionClick: (String) -> Unit = {},
    onScrollMinimizeChange: (Boolean) -> Unit = {},
    onProfileClick: () -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier
) {
    ScrollMinimizeEffect(listState = listState, onScrollMinimizeChange = onScrollMinimizeChange)
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val year = homeFeed.year

    val fallbackPool = remember(liveSongs, recentlyPlayedSongs) {
        (liveSongs + recentlyPlayedSongs).distinctBy { it.id }
    }
    val recentPool = remember(recentlyPlayedSongs, fallbackPool) {
        recentlyPlayedSongs.ifEmpty { fallbackPool }.take(16)
    }
    val topSongsPool = remember(homeFeed.topSongsOfYear, homeFeed.trendingSongs, fallbackPool) {
        homeFeed.topSongsOfYear.ifEmpty { homeFeed.trendingSongs }.ifEmpty { fallbackPool }.take(16)
    }
    val newAlbumsPool = remember(homeFeed.newAlbums, fallbackPool) {
        homeFeed.newAlbums.ifEmpty { fallbackPool }.distinctBy { (it.album.ifBlank { it.title }).lowercase() }.take(12)
    }

    val heroItems = remember(fallbackPool, recentPool) {
        val picks = listOf(
            Triple("Made for You", "Heavy Rotation Mix", "Your most replayed songs, updated daily."),
            Triple("Personalized Mix", "Discovery Station", "Fresh daily cuts chosen around what you play."),
            Triple("Essential Mix", "Chill Mix", "Downtempo and late-night favorites."),
            Triple("Mood", "Get Up! Mix", "High-energy essentials to start your day.")
        )
        val backdrops = listOf(
            Color(0xFF8E1B30),
            Color(0xFF1E4984),
            Color(0xFF1B5746),
            Color(0xFF5D2970)
        )
        picks.mapIndexed { idx, (heading, title, description) ->
            val song = fallbackPool.getOrNull(idx) ?: recentPool.getOrNull(idx)
            val heroArt = ArtworkSmartCache.get("playlist:$title") ?: song?.artworkUrl.orEmpty()
            AppleMusicHeroModel(
                key = "am_ios27_hero_$idx",
                heading = heading,
                title = title,
                subtitle = song?.artist ?: "Curated for You",
                description = description,
                imageUrl = heroArt,
                coverUrl = song?.artworkUrl.orEmpty(),
                backgroundColor = backdrops[idx % backdrops.size],
                onClick = { onHeroClick(title, heading) }
            )
        }
    }

    val newAlbumCards = remember(newAlbumsPool) {
        newAlbumsPool.mapIndexed { idx, song ->
            AppleMusicCardModel(
                key = "am_ios27_alb_${song.id}_$idx",
                title = song.album.ifBlank { song.title },
                subtitle = song.artist,
                artworkUrl = song.artworkUrl,
                onClick = { onOnlineSongClick(song, newAlbumsPool) }
            )
        }
    }

    val updatedPlaylistCards = remember(homeFeed.updatedPlaylists, fallbackPool) {
        if (homeFeed.updatedPlaylists.isNotEmpty()) {
            homeFeed.updatedPlaylists.take(10).mapIndexed { idx, pl ->
                AppleMusicCardModel(
                    key = "am_ios27_pl_${pl.id}_$idx",
                    title = pl.title,
                    subtitle = pl.subtitle.ifBlank { "Updated playlist" },
                    artworkUrl = pl.artworkUrl.ifBlank { fallbackPool.getOrNull(idx)?.artworkUrl.orEmpty() },
                    onClick = { onCardClick(pl.title, pl.subtitle.ifBlank { "Updated Playlist" }) }
                )
            }
        } else {
            listOf(
                Triple("New Music Daily", "Updated today", listOf(Color(0xFFFA233B), Color(0xFFFF6B81))),
                Triple("Today's Hits", "Pop & Dance", listOf(Color(0xFF2E7CF6), Color(0xFF56CCF2))),
                Triple("R&B Now", "Smooth & Soulful", listOf(Color(0xFF8E2DE2), Color(0xFF4A00E0))),
                Triple("Rap Life", "Hip-Hop & Trap", listOf(Color(0xFFF5A623), Color(0xFFD06A12)))
            ).mapIndexed { idx, (title, subtitle, colors) ->
                AppleMusicCardModel(
                    key = "am_ios27_pl_fb_$idx",
                    title = title,
                    subtitle = subtitle,
                    artworkUrl = ArtworkSmartCache.get("playlist:$title") ?: fallbackPool.getOrNull(idx)?.artworkUrl.orEmpty(),
                    fallbackColors = colors,
                    onClick = { onCardClick(title, subtitle) }
                )
            }
        }
    }

    val chartCards = remember(homeFeed.cityCharts) {
        listOf(
            AppleMusicChartCardModel("am_ios27_global", "Top 100", "Global", "Top 100: Global", "Updated daily") { onSectionClick("Top 100: Global") },
            AppleMusicChartCardModel("am_ios27_india", "Top 100", "India", "Top 100: India", "Updated daily") { onSectionClick("City Charts: India") },
            AppleMusicChartCardModel("am_ios27_daily", "Daily", "Top 100", "Daily Top 100", "Most played today") { onSectionClick("Daily Top 100") }
        ) + homeFeed.cityCharts.take(4).map { city ->
            AppleMusicChartCardModel(
                key = "am_ios27_city_$city",
                badge = "City Chart",
                name = city,
                title = "Top 25: $city",
                subtitle = "Updated daily",
                onClick = { onSectionClick("City Charts: $city") }
            )
        }
    }

    val artistCards = remember(liveArtists) {
        val source = liveArtists.ifEmpty {
            listOf("The Weeknd", "Taylor Swift", "Dua Lipa", "Frank Ocean", "SZA").map { it to null }
        }
        source.mapIndexed { idx, (name, url) ->
            AppleMusicCardModel(
                key = "am_ios27_artist_${idx}_$name",
                title = name,
                subtitle = "",
                artworkUrl = url.orEmpty(),
                circular = true,
                onClick = { onArtistClick(name) }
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
            item(key = "am-home-title") {
                AppleMusicLargeTitle(
                    title = "Home",
                    moreLabel = "Settings",
                    onMore = onProfileClick
                )
            }

            item(key = "am-home-heroes") {
                AppleMusicHeroCarousel(heroItems)
            }

            if (recentPool.isNotEmpty()) {
                item(key = "am-home-recent") {
                    Column {
                        AppleMusicSectionHeader(
                            title = "Recently Played",
                            onSeeAll = { onSectionClick("Recently Played") }
                        )
                        AppleMusicSongColumns(
                            tracks = recentPool,
                            rows = 4,
                            currentId = currentTrackId,
                            onPlay = { song -> onOnlineSongClick(song, recentPool) },
                            onMore = { song -> onMoreClick(song.title, song.artist) }
                        )
                    }
                }
            }

            if (topSongsPool.isNotEmpty()) {
                item(key = "am-home-top-songs") {
                    Column {
                        AppleMusicSectionHeader(
                            title = "Top Songs of $year",
                            onSeeAll = { onSectionClick("Top Songs of $year") }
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

            if (newAlbumCards.isNotEmpty()) {
                item(key = "am-home-new-albums") {
                    Column {
                        AppleMusicSectionHeader(
                            title = "New Albums",
                            onSeeAll = { onSectionClick("New Albums") }
                        )
                        AppleMusicCardCarousel(newAlbumCards, rows = 1)
                    }
                }
            }

            item(key = "am-home-playlists") {
                Column {
                    AppleMusicSectionHeader(
                        title = "Updated Playlists",
                        onSeeAll = { onSectionClick("Updated Playlists") }
                    )
                    AppleMusicCardCarousel(updatedPlaylistCards, rows = 1)
                }
            }

            item(key = "am-home-charts") {
                Column {
                    AppleMusicSectionHeader(
                        title = "Daily Top 100",
                        onSeeAll = { onSectionClick("Top 100: Global") }
                    )
                    AppleMusicChartCarousel(chartCards)
                }
            }

            item(key = "am-home-artists") {
                Column {
                    AppleMusicSectionHeader(
                        title = "Artists You Love",
                        onSeeAll = { onSectionClick("Artists You Love") }
                    )
                    AppleMusicCardCarousel(artistCards, rows = 1)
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
