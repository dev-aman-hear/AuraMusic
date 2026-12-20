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
    val newAlbumsPool = remember(homeFeed.newAlbums, homeFeed.recentReleases) {
        homeFeed.newAlbums.ifEmpty { homeFeed.recentReleases }
            .distinctBy { (it.album.ifBlank { it.title }).trim().lowercase() }
            .take(12)
    }

    // Build the editorial hero from real feed entries; never invent mix names
    // or attach unrelated artwork when the feed is empty.
    val heroPool = remember(
        homeFeed.bestNewSongs,
        homeFeed.newThisWeek,
        homeFeed.trendingSongs,
        liveSongs,
        recentlyPlayedSongs
    ) {
        (homeFeed.bestNewSongs + homeFeed.newThisWeek + homeFeed.trendingSongs + liveSongs + recentlyPlayedSongs)
            .distinctBy { it.id }
            .take(5)
    }
    val heroItems = remember(heroPool) {
        heroPool.mapIndexed { idx, song ->
            AppleMusicHeroModel(
                key = "am_live_hero_${song.id}",
                heading = when (idx) {
                    0 -> "FEATURED FOR YOU"
                    1 -> "NEW MUSIC"
                    else -> "TRENDING NOW"
                },
                title = song.title,
                subtitle = song.artist,
                description = song.album.takeIf { it.isNotBlank() } ?: "Listen now",
                imageUrl = song.artworkUrl,
                coverUrl = song.artworkUrl,
                backgroundColor = null,
                onClick = { onOnlineSongClick(song, heroPool) }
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

    val updatedPlaylistCards = remember(homeFeed.updatedPlaylists) {
        homeFeed.updatedPlaylists.take(10).mapIndexed { idx, playlist ->
            AppleMusicCardModel(
                key = "am_live_playlist_${playlist.id}_$idx",
                title = playlist.title,
                subtitle = playlist.subtitle,
                artworkUrl = playlist.artworkUrl,
                onClick = { onCardClick(playlist.title, playlist.subtitle) }
            )
        }
    }

    val dailyTopSongs = remember(homeFeed.dailyTop100, homeFeed.topSongsOfYear) {
        homeFeed.dailyTop100.ifEmpty { homeFeed.topSongsOfYear }.distinctBy { it.id }.take(20)
    }

    val artistCards = remember(liveArtists) {
        liveArtists.distinctBy { it.first.trim().lowercase() }.mapIndexed { idx, (name, url) ->
            AppleMusicCardModel(
                key = "am_live_artist_${idx}_$name",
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

            if (updatedPlaylistCards.isNotEmpty()) {
                item(key = "am-home-playlists") {
                    Column {
                        AppleMusicSectionHeader(
                            title = "Updated Playlists",
                            onSeeAll = { onSectionClick("Updated Playlists") }
                        )
                        AppleMusicCardCarousel(updatedPlaylistCards, rows = 1)
                    }
                }
            }

            if (dailyTopSongs.isNotEmpty()) {
                item(key = "am-home-charts") {
                    Column {
                        AppleMusicSectionHeader(
                            title = "Daily Top 100",
                            onSeeAll = { onSectionClick("Top 100: Global") }
                        )
                        AppleMusicSongColumns(
                            tracks = dailyTopSongs,
                            rows = 4,
                            currentId = currentTrackId,
                            onPlay = { song -> onOnlineSongClick(song, dailyTopSongs) },
                            onMore = { song -> onMoreClick(song.title, song.artist) }
                        )
                    }
                }
            }

            if (artistCards.isNotEmpty()) {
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
