package com.aman.auramusic.ui.themes.applemusic

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Refresh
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
import com.aman.auramusic.online.network.piped.BrowseItemKind
import com.aman.auramusic.online.network.piped.BrowseSectionItem
import com.aman.auramusic.online.network.piped.BrowseShelf
import com.aman.auramusic.online.network.piped.CategoryBrowsePage
import com.aman.auramusic.online.network.piped.MoodGenreCategory
import com.aman.auramusic.ui.applemusic.ScrollMinimizeEffect

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppleMusicHomeScreen(
    contentPadding: PaddingValues,
    releaseAlbums: List<com.aman.auramusic.online.model.OnlinePlaylist> = emptyList(),
    community: List<com.aman.auramusic.online.model.OnlinePlaylist> = emptyList(),
    openCollection: (com.aman.auramusic.online.model.OnlinePlaylist) -> Unit = {},
    onHeroClick: (title: String, subtitle: String) -> Unit,
    onCardClick: (title: String, subtitle: String) -> Unit,
    liveSongs: List<OnlineSong> = emptyList(),
    recentlyPlayedSongs: List<OnlineSong> = emptyList(),
    liveArtists: List<Pair<String, String?>> = emptyList(),
    homeFeed: AuraHomeFeed = AuraHomeFeed(),
    currentTrackId: String? = null,
    nowPlayingArtworkUrl: String? = null,
    moodCategories: List<MoodGenreCategory> = emptyList(),
    moodArtwork: Map<String, String> = emptyMap(),
    onLoadMoodArtwork: (MoodGenreCategory) -> Unit = {},
    onMoodCategoryClick: ((MoodGenreCategory) -> Unit)? = null,
    profilePhotoUrl: String = "",
    homeResetTrigger: Int = 0,
    onLoadMoodSongs: suspend (String) -> List<OnlineSong> = { emptyList() },
    onLoadMoodCategoryPage: suspend (String, String?) -> CategoryBrowsePage = { _, _ -> CategoryBrowsePage("", emptyList()) },
    dailyCharts: List<com.aman.auramusic.online.network.apple.AppleDailyChart> = emptyList(),
    onOpenChart: (AuraChartRef) -> Unit = {},
    onOnlineSongClick: (OnlineSong, List<OnlineSong>) -> Unit = { _, _ -> },
    onMoreClick: (String, String) -> Unit = { _, _ -> },
    onArtistClick: (String) -> Unit = {},
    onSectionClick: (String) -> Unit = {},
    onScrollMinimizeChange: (Boolean) -> Unit = {},
    onProfileClick: () -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier
) {
    ScrollMinimizeEffect(listState, onScrollMinimizeChange)
    // Snapshot state lists may mutate without changing their identity.
    val history = recentlyPlayedSongs.toList()
    val live = liveSongs.toList()
    val feed = remember(homeFeed, live, history) { homePlan(homeFeed, live, history) }
    val chips = remember(moodCategories) {
        if (moodCategories.isNotEmpty()) {
            moodCategories.take(10).map { cat ->
                HomeMoodChip(
                    id = cat.cacheKey,
                    label = cat.title,
                    tint = Color(cat.colorArgb)
                )
            }
        } else {
            AppleMusicHomeMoodChips
        }
    }
    var selectedMood by remember { mutableStateOf<HomeMoodChip?>(null) }
    var moodShelves by remember { mutableStateOf<List<BrowseShelf>>(emptyList()) }
    var moodLoading by remember { mutableStateOf(false) }
    var moodReload by remember { mutableIntStateOf(0) }
    BackHandler(enabled = selectedMood != null) { selectedMood = null }
    LaunchedEffect(homeResetTrigger) {
        if (homeResetTrigger > 0) selectedMood = null
    }
    LaunchedEffect(selectedMood?.id, moodReload) {
        val chip = selectedMood
        if (chip == null) {
            moodShelves = emptyList()
            moodLoading = false
            return@LaunchedEffect
        }
        moodLoading = true
        val matched = moodCategories.firstOrNull {
            it.cacheKey == chip.id || it.title.equals(chip.label, ignoreCase = true)
        }
        val browse = if (matched != null) {
            runCatching { onLoadMoodCategoryPage(matched.browseId, matched.params) }.getOrNull()
        } else null
        val fallback = if (browse?.shelves?.any { it.items.isNotEmpty() } != true) {
            runCatching { onLoadMoodSongs("${chip.label} music hits") }.getOrDefault(emptyList())
        } else emptyList()
        moodShelves = resolveChipShelves(chip.label, browse, fallback)
        moodLoading = false
    }
    val openMoodItem: (BrowseSectionItem, List<BrowseSectionItem>) -> Unit = { item, shelfItems ->
        when (item.kind) {
            BrowseItemKind.SONG -> {
                val queue = shelfItems.mapNotNull { it.song }
                val target = item.song
                if (target != null) onOnlineSongClick(target, queue.ifEmpty { listOf(target) })
            }
            BrowseItemKind.ALBUM, BrowseItemKind.PLAYLIST -> {
                item.playlist?.let(openCollection)
            }
            BrowseItemKind.ARTIST -> onArtistClick(item.title)
        }
    }
    val portraits = liveArtists.toList()
    val artists = remember(portraits) {
        AuraArtistSanitizer.filterAndDedupe(portraits, limit = 16)
    }
    val inset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val scrolledPx: () -> Float = remember(listState) {
        {
            if (listState.firstVisibleItemIndex == 0) listState.firstVisibleItemScrollOffset.toFloat()
            else 1200f
        }
    }
    val pageBackground = AppleMusicDesign.background
    Box(modifier.fillMaxSize().background(pageBackground)) {
        AppleMusicHomeAmbientArtwork(
            artworkUrl = nowPlayingArtworkUrl,
            pageBackground = pageBackground,
            scrolledPx = scrolledPx
        )
        AppleMusicHomeChipBackdrop(
            chip = selectedMood,
            pageBackground = pageBackground,
            scrolledPx = scrolledPx
        )
        LazyColumn(Modifier.fillMaxSize(), state = listState,
            contentPadding = PaddingValues(top = inset + 8.dp, bottom = contentPadding.calculateBottomPadding() + 24.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)) {
            item("title") {
                val active = selectedMood
                if (active != null) {
                    AppleMusicLargeTitle(
                        title = active.label,
                        moreLabel = "Settings",
                        onMore = onProfileClick,
                        useProfileAvatar = true,
                        profilePhotoUrl = profilePhotoUrl,
                        leadingAction = {
                            IconButton(
                                onClick = { selectedMood = null },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back to Home",
                                    tint = AppleMusicDesign.label,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    )
                } else {
                    AppleMusicLargeTitle(
                        title = "Home",
                        moreLabel = "Settings",
                        onMore = onProfileClick,
                        useProfileAvatar = true,
                        profilePhotoUrl = profilePhotoUrl
                    )
                }
            }
            val activeMood = selectedMood
            if (activeMood != null) {
                if (moodLoading) {
                    item("mood-loading") {
                        Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(Modifier.size(28.dp), color = AppleMusicDesign.accent)
                        }
                    }
                } else if (moodShelves.isEmpty()) {
                    item("mood-empty") {
                        Text(
                            "No picks found for ${activeMood.label}.",
                            color = AppleMusicDesign.secondaryLabel,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp)
                        )
                    }
                } else {
                    // AuraMusic-style multi-shelf chip feed (matching Search category pages):
                    // shelf 0 renders as editorial wide cards; shelves 1+ render as titled horizontal carousels.
                    moodShelves.forEachIndexed { index, shelf ->
                        if (index == 0) {
                            item(key = "mood-hero-${activeMood.id}") {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    if (shelf.title.isNotBlank()) {
                                        AppleMusicSectionHeader(shelf.title)
                                    }
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 20.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        items(shelf.items, key = { "mh_${it.kind}_${it.id}" }) { item ->
                                            AppleMusicEditorialBrowseCard(
                                                item = item,
                                                onClick = { openMoodItem(item, shelf.items) },
                                                onMore = item.song?.let { s -> { onMoreClick(s.title, s.artist) } }
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            item(key = "mood-shelf-${activeMood.id}-$index") {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    if (shelf.title.isNotBlank()) {
                                        Text(
                                            text = shelf.title,
                                            fontSize = 22.sp,
                                            lineHeight = 28.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = (-0.26).sp,
                                            color = AppleMusicDesign.label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 20.dp)
                                        )
                                    }
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 20.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        items(shelf.items, key = { "ms${index}_${it.kind}_${it.id}" }) { item ->
                                            AppleMusicShelfBrowseCard(
                                                item = item,
                                                onClick = { openMoodItem(item, shelf.items) },
                                                onMore = item.song?.let { s -> { onMoreClick(s.title, s.artist) } }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                if (chips.isNotEmpty()) item("picks") {
                    HomeRail("Moods & Mixes", gap = 10.dp) {
                        itemsIndexed(chips, key = { _, chip -> "mood_pick_${chip.id}" }) { _, chip ->
                            val matchedCat = moodCategories.firstOrNull {
                                it.cacheKey == chip.id || it.title.equals(chip.label, ignoreCase = true)
                            }
                            if (matchedCat != null) {
                                LaunchedEffect(matchedCat.cacheKey) { onLoadMoodArtwork(matchedCat) }
                            }
                            val catArt = matchedCat?.let { moodArtwork[it.cacheKey] }?.takeIf { it.isNotBlank() }
                            val fallbackArt = catArt
                                ?: nowPlayingArtworkUrl?.takeIf { it.isNotBlank() }
                                ?: feed.picks.firstOrNull()?.artworkUrl.orEmpty()
                            MoodTopPickCard(
                                chip = chip,
                                artworkUrl = fallbackArt,
                                onClick = {
                                    if (matchedCat != null && onMoodCategoryClick != null) {
                                        onMoodCategoryClick(matchedCat)
                                    } else {
                                        selectedMood = chip
                                    }
                                }
                            )
                        }
                    }
                }
                if (artists.isNotEmpty()) item("artists") {
                    HomeRail("Artists You Love", if (portraits.isEmpty()) null else ({ onSectionClick("Artists You Love") })) {
                        items(artists, key = { it.first }) { (name, image) ->
                            Column(Modifier.width(112.dp).clickable { onArtistClick(name) },
                                horizontalAlignment = Alignment.CenterHorizontally) {
                                AppleMusicArtworkFrame(image, name, CircleShape, Modifier.size(112.dp))
                                Text(name, Modifier.padding(top = 7.dp), fontSize = 14.sp, color = AppleMusicDesign.label,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                item("songs-of-year") {
                    SongsOfYearShelf(
                        year = homeFeed.year,
                        dailyCharts = dailyCharts,
                        artworks = (feed.picks + feed.trending + live).mapNotNull {
                            it.artworkUrl.takeIf { url -> url.isNotBlank() }
                        }.distinct(),
                        onOpenChart = onOpenChart,
                        onOpenPlaylist = onCardClick,
                        onSeeAll = { onSectionClick("Top Songs of ${homeFeed.year}") }
                    )
                }
                fun LazyListScope.songRail(key: String, title: String, songs: List<OnlineSong>) {
                    if (songs.isEmpty()) return
                    item(key) {
                        HomeRail(title, { onSectionClick(title) }) {
                            items(songs, key = { it.id.ifBlank { it.title + it.artist } }) { song ->
                                val caption = song.title
                                Column(Modifier.width(154.dp).combinedClickable(
                                    onClick = { onOnlineSongClick(song, songs) },
                                    onLongClick = { onMoreClick(song.title, song.artist) })) {
                                    AppleMusicArtworkFrame(song.artworkUrl, caption, RoundedCornerShape(10.dp), Modifier.size(154.dp))
                                    Text(caption, Modifier.padding(top = 6.dp), fontSize = 15.sp, fontWeight = FontWeight.Medium,
                                        color = if (song.id == currentTrackId) AppleMusicDesign.accent else AppleMusicDesign.label,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(song.artist, fontSize = 14.sp, color = AppleMusicDesign.secondaryLabel,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
                songRail("recent", "Recently Played", feed.recent)
                fun LazyListScope.collections(title: String, entries: List<com.aman.auramusic.online.model.OnlinePlaylist>) {
                    if (entries.isEmpty()) return
                    item(title) {
                        HomeRail(title, { onSectionClick(title) }) {
                            items(entries.take(12), key = { it.id }) { entry ->
                                Box(Modifier.width(154.dp)) {
                                    AppleMusicSquareCard(AppleMusicCardModel(entry.id, entry.title, entry.subtitle, entry.artworkUrl) {
                                        openCollection(entry)
                                    })
                                }
                            }
                        }
                    }
                }
                collections("New Albums", releaseAlbums)
                collections("Trending Community Playlists", community)
                if (feed.trending.isNotEmpty()) item("trending") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppleMusicSectionHeader("Trending Songs", { onSectionClick("Trending Songs") })
                        AppleMusicSongColumns(feed.trending, rows = 4, currentId = currentTrackId,
                            onPlay = { onOnlineSongClick(it, feed.trending) }, onMore = { onMoreClick(it.title, it.artist) })
                    }
                }
                if (feed.playlists.isNotEmpty()) item("playlists") {
                    HomeRail("Updated Playlists", { onSectionClick("Updated Playlists") }) {
                        itemsIndexed(feed.playlists, key = { _, it -> it.title }) { _, playlist ->
                            AppleMusicSquareCard(AppleMusicCardModel(playlist.id, playlist.title, playlist.subtitle, playlist.artworkUrl) {
                                onCardClick(playlist.title, playlist.subtitle)
                            }, Modifier.width(154.dp))
                        }
                    }
                }
                songRail("year", "Top Songs of ${homeFeed.year}", feed.popular)
            }
        }
    }
}

@Composable
private fun HomeRail(title: String, more: (() -> Unit)? = null, gap: Dp = 14.dp, content: LazyListScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AppleMusicSectionHeader(title, more)
        LazyRow(contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(gap), content = content)
    }
}

@Composable
private fun MoodTopPickCard(
    chip: HomeMoodChip,
    artworkUrl: String,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    val width = minOf(242.dp, appleMusicViewportWidth() - 56.dp).coerceAtLeast(160.dp)
    Column(
        Modifier
            .width(width)
            .shadow(10.dp, shape, spotColor = Color.Black.copy(alpha = .16f))
            .clip(shape)
            .background(chip.tint)
            .clickable(onClick = onClick)
    ) {
        Box(Modifier.size(width)) {
            if (artworkUrl.isNotBlank()) {
                AppleMusicArtworkFrame(artworkUrl, chip.label, androidx.compose.ui.graphics.RectangleShape, Modifier.fillMaxSize())
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to chip.tint.copy(alpha = if (artworkUrl.isNotBlank()) 0.38f else 0.92f),
                            0.65f to chip.tint.copy(alpha = if (artworkUrl.isNotBlank()) 0.56f else 1f),
                            1f to chip.tint.copy(alpha = 0.88f)
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "MOOD MIX",
                    color = Color.White.copy(alpha = 0.82f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.8.sp,
                    maxLines = 1
                )
                Text(
                    text = chip.label,
                    color = Color.White,
                    fontSize = 26.sp,
                    lineHeight = 30.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Box(Modifier.fillMaxWidth().height(81.dp).clipToBounds(), contentAlignment = Alignment.Center) {
            if (artworkUrl.isNotBlank()) {
                AppleMusicArtworkFrame(
                    artworkUrl,
                    null,
                    androidx.compose.ui.graphics.RectangleShape,
                    Modifier.matchParentSize().scale(1.25f, -1.25f).blur(20.dp)
                )
            }
            Box(
                Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                chip.tint.copy(alpha = 0.62f),
                                Color.Black.copy(alpha = 0.56f)
                            )
                        )
                    )
            )
            Column(Modifier.padding(horizontal = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    chip.label,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    lineHeight = 20.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "Curated mood feed",
                    color = Color.White.copy(alpha = .86f),
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "Tap to explore",
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                    color = Color.White.copy(alpha = .72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

// AuraMusic HomeFigmaContent's 242 x 323 top pick with a reflected artwork footer.
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TopPick(song: OnlineSong, current: Boolean, play: () -> Unit, more: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    val width = minOf(242.dp, appleMusicViewportWidth() - 56.dp).coerceAtLeast(160.dp)
    Column(Modifier.width(width).shadow(10.dp, shape, spotColor = Color.Black.copy(alpha = .16f))
        .clip(shape).background(Color(0xff24242a)).combinedClickable(onClick = play, onLongClick = more)) {
        AppleMusicArtworkFrame(song.artworkUrl, song.title, androidx.compose.ui.graphics.RectangleShape, Modifier.size(width))
        Box(Modifier.fillMaxWidth().height(81.dp).clipToBounds(), contentAlignment = Alignment.Center) {
            AppleMusicArtworkFrame(song.artworkUrl, null, androidx.compose.ui.graphics.RectangleShape,
                Modifier.matchParentSize().scale(1.25f, -1.25f).blur(20.dp))
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = .42f),
                Color.Black.copy(alpha = .6f)))))
            Column(Modifier.padding(horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(song.title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp,
                    lineHeight = 20.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(song.artist, color = Color.White.copy(alpha = .86f), fontSize = 13.sp, lineHeight = 18.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                val detail = if (current) "Now Playing" else song.releaseName().ifBlank { song.year }
                if (detail.isNotBlank()) Text(detail, fontSize = 13.sp, lineHeight = 18.sp,
                    color = Color.White.copy(alpha = .72f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
