package com.aman.auramusic.ui.applemusic

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.aman.auramusic.online.model.AuraExploreFeed
import com.aman.auramusic.online.model.OnlineSong
import com.aman.auramusic.ui.applemusic.atelier.AtelierChip
import com.aman.auramusic.ui.applemusic.atelier.AtelierSectionLabel
import com.aman.auramusic.ui.applemusic.atelier.AtelierTokens
import com.aman.auramusic.ui.applemusic.atelier.atelierPanelSegment
import com.aman.auramusic.ui.applemusic.levyra.LevyraArtworkImage
import com.aman.auramusic.ui.applemusic.levyra.LevyraEditorialCard
import com.aman.auramusic.ui.applemusic.levyra.LevyraIconCircleButton
import com.aman.auramusic.ui.theme.engine.ThemePreset
import com.aman.auramusic.ui.theme.engine.ThemeProvider
import com.aman.auramusic.ui.theme.engine.ThemeTokens

@Composable
fun LevyraExplorePage(
    contentPadding: PaddingValues,
    onSongClick: (title: String, artist: String) -> Unit,
    onPlaylistClick: (title: String, subtitle: String) -> Unit,
    liveSongs: List<OnlineSong> = emptyList(),
    featuredSongs: List<OnlineSong> = emptyList(),
    latestReleaseSongs: List<OnlineSong> = emptyList(),
    musicVideoSongs: List<OnlineSong> = emptyList(),
    exploreFeed: AuraExploreFeed = AuraExploreFeed(),
    onOnlineSongClick: (OnlineSong, List<OnlineSong>) -> Unit = { _, _ -> },
    onMoreClick: (String, String) -> Unit = { _, _ -> },
    onSectionClick: (String) -> Unit = {},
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

    val cardCorner: Dp = when {
        isAtelier -> 4.dp
        isSpotify -> 6.dp
        isYtm -> 4.dp
        else -> 10.dp
    }
    val screenTitle = when {
        isSpotify -> "Browse"
        isYtm || isAtelier -> "Explore"
        else -> "New"
    }

    val heroSong = remember(exploreFeed.trackOfTheMoment, featuredSongs, liveSongs) {
        exploreFeed.trackOfTheMoment ?: featuredSongs.firstOrNull() ?: liveSongs.firstOrNull()
    }
    val chartPool = remember(liveSongs, featuredSongs) {
        (liveSongs + featuredSongs).distinctBy { it.id }.take(6)
    }
    val releasePool = remember(latestReleaseSongs, liveSongs) {
        latestReleaseSongs.ifEmpty { liveSongs.drop(2) }.distinctBy { it.id }.take(8)
    }
    val videoPool = remember(musicVideoSongs, liveSongs) {
        musicVideoSongs.ifEmpty { liveSongs.takeLast(6) }.distinctBy { it.id }.take(6)
    }
    val moodItems = remember {
        listOf(
            "Feel Good" to listOf(Color(0xFFF7971E), Color(0xFFFFD200)),
            "Chill" to listOf(Color(0xFF11998E), Color(0xFF38EF7D)),
            "Party" to listOf(Color(0xFFFF416C), Color(0xFFFF4B2B)),
            "Workout" to listOf(Color(0xFF4776E6), Color(0xFF8E54E9)),
            "Focus" to listOf(Color(0xFF2B5876), Color(0xFF4E4376)),
            "Late Night" to listOf(Color(0xFF141E30), Color(0xFF243B55))
        )
    }
    val curatedPlaylists = remember {
        listOf(
            Triple("New Music Daily", "Editorial Selection", listOf(Color(0xFFFA2D48), Color(0xFFFF6B81))),
            Triple("Today's Hits", "Pop & Dance", listOf(Color(0xFF2E7CF6), Color(0xFF56CCF2))),
            Triple("R&B Now", "Smooth & Soulful", listOf(Color(0xFF8E2DE2), Color(0xFF4A00E0))),
            Triple("Rap Life", "Hip-Hop & Trap", listOf(Color(0xFFF5A623), Color(0xFFD06A12)))
        )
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
                            colors = listOf(
                                tokens.accent.copy(alpha = 0.14f),
                                Color.Transparent
                            )
                        )
                    )
            )
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(
                top = 12.dp,
                bottom = contentPadding.calculateBottomPadding()
            ),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // 1. Header & Theme-Specific Shortcut Strip
            item(key = "explore-header") {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (isAtelier) {
                            AtelierSectionLabel(text = "ATELIER · DISCOVERY")
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = screenTitle,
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
                            LevyraIconCircleButton(
                                icon = Icons.Rounded.Person,
                                contentDescription = "Profile",
                                onClick = onProfileClick,
                                size = 38.dp,
                                iconSize = 20.dp
                            )
                        }
                    }

                    ExploreShortcutStrip(
                        tokens = tokens,
                        onSectionClick = onSectionClick
                    )
                }
            }

            // 2. Editorial Featured Hero Card (3:2 aspect)
            item(key = "explore-hero") {
                ExploreHeroCard(
                    song = heroSong,
                    tokens = tokens,
                    cornerRadius = cardCorner,
                    onClick = {
                        if (heroSong != null) {
                            onOnlineSongClick(heroSong, featuredSongs.ifEmpty { liveSongs })
                        } else {
                            onPlaylistClick("New Music Friday", "Featured Release")
                        }
                    },
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }

            // 3. Daily Top 100 Ranked Editorial Chart
            item(key = "explore-charts") {
                ExploreDailyChartsSection(
                    songs = chartPool,
                    tokens = tokens,
                    cornerRadius = cardCorner,
                    onSongClick = { song -> onOnlineSongClick(song, chartPool) },
                    onFallbackClick = { title, artist -> onSongClick(title, artist) },
                    onMoreClick = onMoreClick,
                    onSeeAll = { onSectionClick("Top 100: Global") }
                )
            }

            // 4. Fresh Releases (2-row stacked horizontal release shelf)
            if (releasePool.isNotEmpty()) {
                item(key = "explore-fresh-releases") {
                    ExploreFreshReleasesShelf(
                        songs = releasePool,
                        tokens = tokens,
                        cornerRadius = cardCorner,
                        onSongClick = { song -> onOnlineSongClick(song, releasePool) },
                        onMoreClick = onMoreClick,
                        onSeeAll = { onSectionClick("Latest Releases") }
                    )
                }
            }

            // 5. Moods & Genres Artwork Journey
            item(key = "explore-moods") {
                ExploreMoodsSection(
                    moods = moodItems,
                    liveSongs = liveSongs,
                    tokens = tokens,
                    cornerRadius = cardCorner,
                    onMoodClick = { moodTitle -> onPlaylistClick(moodTitle, "Mood & Genre") },
                    onSeeAll = { onSectionClick("Moods & Genres") }
                )
            }

            // 6. Music Videos (16:9 widescreen shelf)
            if (videoPool.isNotEmpty()) {
                item(key = "explore-videos") {
                    ExploreVideosShelf(
                        videos = videoPool,
                        tokens = tokens,
                        cornerRadius = cardCorner,
                        onVideoClick = { song -> onOnlineSongClick(song, videoPool) },
                        onSeeAll = { onSectionClick("Music Videos") }
                    )
                }
            }

            // 7. Samples, Podcasts, Fresh Currents, Mood Journey (NO Live Radio / NO Unison)
            val samplesPool = exploreFeed.samples.ifEmpty { liveSongs.drop(1).take(10) }
            if (samplesPool.isNotEmpty()) {
                item(key = "explore-samples") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        ExploreSectionHeader(
                            title = "Samples",
                            tokens = tokens,
                            onClick = { onSectionClick("Samples") }
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(samplesPool, key = { "exp_smp_${it.id}" }) { song ->
                                Box(
                                    modifier = Modifier
                                        .width(156.dp)
                                        .height(228.dp)
                                        .clip(RoundedCornerShape(cardCorner))
                                        .background(tokens.elevatedSurface)
                                        .clickable { onOnlineSongClick(song, samplesPool) }
                                ) {
                                    if (song.artworkUrl.isNotBlank()) {
                                        AsyncImage(
                                            model = song.artworkUrl,
                                            contentDescription = song.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.verticalGradient(
                                                    0f to Color.Transparent,
                                                    0.55f to Color.Black.copy(alpha = 0.25f),
                                                    1f to Color.Black.copy(alpha = 0.85f)
                                                )
                                            )
                                    )
                                    Column(
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(12.dp)
                                    ) {
                                        Text("SAMPLE", color = tokens.accentSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                                        Text(song.title, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Text(song.artist, color = Color.White.copy(alpha = 0.8f), fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            val podcastsPool = exploreFeed.podcasts.ifEmpty { liveSongs.takeLast(8) }
            if (podcastsPool.isNotEmpty()) {
                item(key = "explore-podcasts") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        ExploreSectionHeader(
                            title = "Podcasts",
                            tokens = tokens,
                            onClick = { onSectionClick("Podcasts") }
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(podcastsPool.take(10), key = { "exp_pod_${it.id}" }) { ep ->
                                LevyraEditorialCard(
                                    title = ep.title,
                                    subtitle = ep.artist.ifBlank { "Podcast" },
                                    artworkUrl = ep.artworkUrl,
                                    cornerRadius = cardCorner,
                                    onClick = { onOnlineSongClick(ep, podcastsPool) }
                                )
                            }
                        }
                    }
                }
            }

            val freshPool = exploreFeed.freshCurrents.ifEmpty { liveSongs.drop(2).take(10) }
            if (freshPool.isNotEmpty()) {
                item(key = "explore-fresh-currents") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        ExploreSectionHeader(
                            title = "Fresh Currents",
                            tokens = tokens,
                            onClick = { onSectionClick("Fresh Currents") }
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(freshPool.take(10), key = { "exp_fresh_${it.id}" }) { song ->
                                LevyraEditorialCard(
                                    title = song.title,
                                    subtitle = song.artist,
                                    artworkUrl = song.artworkUrl,
                                    cornerRadius = cardCorner,
                                    onClick = { onOnlineSongClick(song, freshPool) }
                                )
                            }
                        }
                    }
                }
            }

            item(key = "explore-mood-journey") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ExploreSectionHeader(
                        title = "Mood Journey",
                        tokens = tokens,
                        onClick = { onSectionClick("Mood Journey: Morning Spark") }
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(exploreFeed.moodJourney, key = { it.id }) { stop ->
                            Box(
                                modifier = Modifier
                                    .width(210.dp)
                                    .height(118.dp)
                                    .clip(RoundedCornerShape(cardCorner))
                                    .background(Brush.linearGradient(listOf(Color(stop.startHex), Color(stop.endHex))))
                                    .clickable { onSectionClick("Mood Journey: ${stop.title}") }
                                    .padding(14.dp)
                            ) {
                                Text(stop.phase, color = Color.White.copy(alpha = 0.8f), fontSize = 10.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, modifier = Modifier.align(Alignment.TopStart))
                                Column(Modifier.align(Alignment.BottomStart)) {
                                    Text(if (isAtelier) stop.title.uppercase() else stop.title, color = Color.White, fontSize = if (isAtelier) 14.sp else 17.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                    Text(stop.subtitle, color = Color.White.copy(alpha = 0.85f), fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }

            // 8. Curated Playlists Shelf
            item(key = "explore-playlists") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ExploreSectionHeader(
                        title = "Updated Playlists",
                        tokens = tokens,
                        onClick = { onSectionClick("Updated Playlists") }
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        itemsIndexed(curatedPlaylists) { idx, (title, subtitle, colors) ->
                            val art = ArtworkSmartCache.get("playlist:$title")
                                ?: ArtworkSmartCache.get(title)
                                ?: liveSongs.getOrNull(idx)?.artworkUrl
                            LevyraEditorialCard(
                                title = title,
                                subtitle = subtitle,
                                artworkUrl = art,
                                fallbackColors = colors,
                                cornerRadius = cardCorner,
                                onClick = { onPlaylistClick(title, subtitle) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExploreShortcutStrip(
    tokens: ThemeTokens,
    onSectionClick: (String) -> Unit
) {
    val preset = tokens.preset
    val items = listOf(
        Triple("New releases", "Latest Releases", Icons.Rounded.NewReleases),
        Triple("Charts", "Top 100: Global", Icons.Rounded.Equalizer),
        Triple("Moods", "Moods & Genres", Icons.Rounded.AutoAwesome),
        Triple("Videos", "Music Videos", Icons.Rounded.GraphicEq)
    )
    if (preset == ThemePreset.AURA_DEFAULT) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(items) { (label, section, _) ->
                AtelierChip(
                    label = label,
                    active = false,
                    onClick = { onSectionClick(section) }
                )
            }
        }
    } else if (preset == ThemePreset.YOUTUBE_MUSIC) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items.take(3).forEach { (label, section, icon) ->
                ExploreYtmShortcutTile(
                    label = label,
                    icon = icon,
                    tokens = tokens,
                    onClick = { onSectionClick(section) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    } else {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(items) { (label, section, icon) ->
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(tokens.chipUnselectedBackground)
                        .border(0.7.dp, tokens.cardBorder, CircleShape)
                        .clickable { onSectionClick(section) }
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = tokens.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = label,
                        color = tokens.chipUnselectedText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun ExploreYtmShortcutTile(
    label: String,
    icon: ImageVector,
    tokens: ThemeTokens,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(tokens.elevatedSurface)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tokens.accent,
            modifier = Modifier.size(19.dp)
        )
        Text(
            text = label,
            color = tokens.primaryText,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ExploreSectionHeader(
    title: String,
    tokens: ThemeTokens,
    onClick: () -> Unit
) {
    val isAtelier = tokens.preset == ThemePreset.AURA_DEFAULT
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isAtelier) {
            AtelierSectionLabel(text = title)
        } else {
            Text(
                text = title,
                color = tokens.primaryText,
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.3).sp
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (isAtelier) {
                Text(
                    text = "SEE ALL",
                    color = tokens.accentSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.4.sp
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = if (isAtelier) tokens.accentSecondary else tokens.tertiaryText,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun ExploreHeroCard(
    song: OnlineSong?,
    tokens: ThemeTokens,
    cornerRadius: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isAtelier = tokens.preset == ThemePreset.AURA_DEFAULT
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(3f / 2f)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        tokens.accent.copy(alpha = 0.55f),
                        tokens.elevatedSurface
                    )
                )
            )
            .border(
                width = if (isAtelier) 1.dp else 0.7.dp,
                color = if (isAtelier) AtelierTokens.HairlineStrong else tokens.cardBorder,
                shape = shape
            )
            .clickable(onClick = onClick)
    ) {
        if (!song?.artworkUrl.isNullOrBlank()) {
            AsyncImage(
                model = song?.artworkUrl,
                contentDescription = song?.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.45f to Color.Black.copy(alpha = 0.35f),
                        1.0f to Color.Black.copy(alpha = 0.86f)
                    )
                )
        )
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(18.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isAtelier) "TRACK OF THE MOMENT · PRESSING" else "TRACK OF THE MOMENT",
                    color = tokens.accentSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.6.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = song?.title ?: "New Music Friday",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = if (isAtelier) FontWeight.Medium else FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = song?.artist ?: "Top picks refreshed daily",
                    color = Color.White.copy(alpha = 0.82f),
                    fontSize = 13.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(if (isAtelier) RoundedCornerShape(4.dp) else CircleShape)
                    .background(tokens.accent),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Play Featured",
                    tint = tokens.onAccent,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}

@Composable
private fun ExploreDailyChartsSection(
    songs: List<OnlineSong>,
    tokens: ThemeTokens,
    cornerRadius: Dp,
    onSongClick: (OnlineSong) -> Unit,
    onFallbackClick: (String, String) -> Unit,
    onMoreClick: (String, String) -> Unit,
    onSeeAll: () -> Unit
) {
    val isAtelier = tokens.preset == ThemePreset.AURA_DEFAULT
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ExploreSectionHeader(
            title = "Daily Top 100",
            tokens = tokens,
            onClick = onSeeAll
        )
        val containerMod = if (isAtelier && tokens.isDark) {
            Modifier
                .padding(horizontal = 20.dp)
                .fillMaxWidth()
                .atelierPanelSegment(top = true, bottom = true)
        } else {
            Modifier
                .padding(horizontal = 20.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(cornerRadius))
                .background(tokens.cardBackground)
                .border(0.7.dp, tokens.cardBorder, RoundedCornerShape(cornerRadius))
        }
        Column(modifier = containerMod.padding(vertical = 6.dp)) {
            if (songs.isNotEmpty()) {
                songs.forEachIndexed { idx, song ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSongClick(song) }
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = (idx + 1).toString().padStart(2, '0'),
                            color = if (idx < 3) tokens.accent else tokens.tertiaryText,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(28.dp)
                        )
                        LevyraArtworkImage(
                            artworkUrl = song.artworkUrl,
                            contentDescription = song.title,
                            shape = RoundedCornerShape(if (isAtelier) 3.dp else 8.dp),
                            showBorder = isAtelier,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = song.title,
                                color = tokens.primaryText,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = song.artist,
                                color = tokens.secondaryText,
                                fontSize = 12.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        LevyraIconCircleButton(
                            icon = Icons.Rounded.MoreHoriz,
                            contentDescription = "More",
                            onClick = { onMoreClick(song.title, song.artist) },
                            size = 34.dp,
                            iconSize = 18.dp,
                            tint = tokens.secondaryText,
                            showSurface = false
                        )
                    }
                    if (idx < songs.lastIndex) {
                        HorizontalDivider(
                            color = tokens.divider,
                            thickness = 0.6.dp,
                            modifier = Modifier.padding(start = 54.dp, end = 14.dp)
                        )
                    }
                }
            } else {
                listOf("Top Global Track" to "Charts loading...").forEachIndexed { idx, (t, a) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onFallbackClick(t, a) }
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "0${idx + 1}",
                            color = tokens.accent,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(28.dp)
                        )
                        Text(t, color = tokens.primaryText, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}

@Composable
private fun ExploreFreshReleasesShelf(
    songs: List<OnlineSong>,
    tokens: ThemeTokens,
    cornerRadius: Dp,
    onSongClick: (OnlineSong) -> Unit,
    onMoreClick: (String, String) -> Unit,
    onSeeAll: () -> Unit
) {
    val isAtelier = tokens.preset == ThemePreset.AURA_DEFAULT
    val columns = remember(songs) { songs.chunked(2) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ExploreSectionHeader(
            title = "Latest Releases",
            tokens = tokens,
            onClick = onSeeAll
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            items(columns) { pair ->
                Column(
                    modifier = Modifier.width(268.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    pair.forEach { song ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(cornerRadius))
                                .clickable { onSongClick(song) }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LevyraArtworkImage(
                                artworkUrl = song.artworkUrl,
                                contentDescription = song.title,
                                shape = RoundedCornerShape(if (isAtelier) 3.dp else 8.dp),
                                showBorder = isAtelier,
                                modifier = Modifier.size(56.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = song.title,
                                    color = tokens.primaryText,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = song.artist,
                                    color = tokens.secondaryText,
                                    fontSize = 12.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            LevyraIconCircleButton(
                                icon = Icons.Rounded.MoreHoriz,
                                contentDescription = "More",
                                onClick = { onMoreClick(song.title, song.artist) },
                                size = 34.dp,
                                iconSize = 18.dp,
                                tint = tokens.secondaryText,
                                showSurface = false
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExploreMoodsSection(
    moods: List<Pair<String, List<Color>>>,
    liveSongs: List<OnlineSong>,
    tokens: ThemeTokens,
    cornerRadius: Dp,
    onMoodClick: (String) -> Unit,
    onSeeAll: () -> Unit
) {
    val isAtelier = tokens.preset == ThemePreset.AURA_DEFAULT
    val isSpotify = tokens.preset == ThemePreset.SPOTIFY
    val rows = remember(moods) { moods.chunked(2) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ExploreSectionHeader(
            title = "Moods & Genres",
            tokens = tokens,
            onClick = onSeeAll
        )
        Column(
            modifier = Modifier.padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            rows.forEachIndexed { rowIdx, pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEachIndexed { colIdx, (label, colors) ->
                        val art = if (!isSpotify) {
                            liveSongs.getOrNull((rowIdx * 2 + colIdx) % liveSongs.size.coerceAtLeast(1))?.artworkUrl
                        } else null
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(78.dp)
                                .clip(RoundedCornerShape(cornerRadius))
                                .background(Brush.linearGradient(colors))
                                .border(
                                    width = if (isAtelier) 0.8.dp else 0.dp,
                                    color = if (isAtelier) AtelierTokens.Hairline else Color.Transparent,
                                    shape = RoundedCornerShape(cornerRadius)
                                )
                                .clickable { onMoodClick(label) }
                        ) {
                            if (!art.isNullOrBlank()) {
                                AsyncImage(
                                    model = art,
                                    contentDescription = label,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = 0.48f))
                                )
                            }
                            Text(
                                text = if (isAtelier) label.uppercase() else label,
                                color = Color.White,
                                fontSize = if (isAtelier) 12.sp else 15.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = if (isAtelier) 1.4.sp else 0.sp,
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(12.dp)
                            )
                        }
                    }
                    if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ExploreVideosShelf(
    videos: List<OnlineSong>,
    tokens: ThemeTokens,
    cornerRadius: Dp,
    onVideoClick: (OnlineSong) -> Unit,
    onSeeAll: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ExploreSectionHeader(
            title = "Music Videos",
            tokens = tokens,
            onClick = onSeeAll
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(videos) { video ->
                Column(
                    modifier = Modifier
                        .width(232.dp)
                        .clickable { onVideoClick(video) }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(cornerRadius))
                            .background(tokens.elevatedSurface)
                    ) {
                        LevyraArtworkImage(
                            artworkUrl = video.artworkUrl,
                            contentDescription = video.title,
                            shape = RoundedCornerShape(cornerRadius),
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(8.dp)
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.65f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Play Video",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = video.title,
                        color = tokens.primaryText,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = video.artist,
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
