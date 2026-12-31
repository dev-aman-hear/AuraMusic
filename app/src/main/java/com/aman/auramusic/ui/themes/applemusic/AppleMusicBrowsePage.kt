package com.aman.auramusic.ui.themes.applemusic

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.aman.auramusic.online.model.OnlinePlaylist
import com.aman.auramusic.online.model.OnlineSong
import com.aman.auramusic.online.network.piped.BrowseItemKind
import com.aman.auramusic.online.network.piped.BrowseSectionItem
import com.aman.auramusic.online.network.piped.BrowseShelf
import com.aman.auramusic.online.network.piped.CategoryBrowsePage
import com.aman.auramusic.online.network.piped.MoodGenreCategory
import com.aman.auramusic.ui.theme.MorphingGlassMenu
import com.aman.auramusic.ui.theme.MorphingGlassMenuItem
import com.aman.auramusic.ui.theme.engine.glassBackdropSource
import com.aman.auramusic.ui.theme.engine.rememberGlassBackdropState
import kotlinx.coroutines.CancellationException

internal val appleCategories = listOf(
    "Commute" to Color(0xff905839), "Relax" to Color(0xff206d89),
    "Feel Good" to Color(0xffde702c), "Chill" to Color(0xff207a70),
    "Party" to Color(0xffcb2950), "Workout" to Color(0xff4657c0),
    "Focus" to Color(0xff315470), "Late Night" to Color(0xff493468),
    "Spatial Audio" to Color(0xff4a2cb8), "Charts" to Color(0xffc9253c),
    "Pop" to Color(0xff1f66c2), "Hip-Hop" to Color(0xffc86919),
    "R&B" to Color(0xff7b2b9b), "Electronic" to Color(0xff0c7493),
    "Indie" to Color(0xff6b4e71), "Dance" to Color(0xffb72f3c)
)

internal data class AppleBrowse(
    val title: String,
    val album: OnlineSong? = null,
    val collection: OnlinePlaylist? = null,
    val browseId: String? = null,
    val params: String? = null,
    val tintColor: Color? = null
)

internal fun OnlineSong.albumPage() = AppleBrowse(releaseName().ifBlank { title }, this)

internal fun albumTracks(seed: OnlineSong, results: List<OnlineSong>): List<OnlineSong> {
    val name = seed.releaseName()
    if (name.isBlank()) return listOf(seed)
    val matches = results.filter { it.album.trim().equals(name, true) }
    val sameArtist = matches.filter { it.artist.equals(seed.artist, true) }
    return (listOf(seed) + sameArtist.ifEmpty { matches.filter { it.artist.substringBefore(",") == seed.artist.substringBefore(",") } })
        .distinctBy { it.title.trim().lowercase() }
}

@Composable
internal fun AppleBrowsePage(
    page: AppleBrowse,
    padding: PaddingValues,
    currentId: String?,
    loadCollection: suspend (OnlinePlaylist) -> List<OnlineSong>,
    images: List<OnlineSong>,
    loadAlbum: suspend (OnlineSong) -> List<OnlineSong>,
    search: suspend (String) -> List<OnlineSong>,
    loadCategoryPage: suspend (String, String?) -> CategoryBrowsePage = { _, _ -> CategoryBrowsePage("", emptyList()) },
    moodCategories: List<MoodGenreCategory> = emptyList(),
    categoryArtwork: Map<String, String> = emptyMap(),
    onLoadCategoryArtwork: (MoodGenreCategory) -> Unit = {},
    openCollection: (OnlinePlaylist) -> Unit = {},
    openArtist: (String) -> Unit = {},
    onMoodCategoryClick: (MoodGenreCategory) -> Unit = {},
    back: () -> Unit,
    category: (String) -> Unit,
    play: (OnlineSong, List<OnlineSong>) -> Unit,
    more: (OnlineSong) -> Unit,
    saved: Boolean = false,
    onToggleSave: (() -> Unit)? = null,
    onMoreCollection: ((String, String) -> Unit)? = null,
    onMoreCollectionSongs: ((String, String, List<OnlineSong>) -> Unit)? = null,
    onDownloadAll: ((List<OnlineSong>) -> Unit)? = null,
    onProfileClick: () -> Unit = {}
) = key(page) {
    val album = page.album
    val collection = page.collection
    val release = album != null || collection != null
    val isMoodCategory = !release && !page.browseId.isNullOrBlank()
    val directory = page.title == "Moods & Genres" && !release && !isMoodCategory
    val tint = page.tintColor
        ?: appleCategories.firstOrNull { it.first == page.title }?.second
        ?: AppleMusicDesign.accent
    val state = rememberLazyListState()
    var songs by remember { mutableStateOf(listOfNotNull(album)) }
    var shelves by remember { mutableStateOf<List<BrowseShelf>>(emptyList()) }
    var pageTitle by remember { mutableStateOf(page.title) }
    var loading by remember { mutableStateOf(!directory) }
    var failed by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }

    LaunchedEffect(retry) {
        if (directory) return@LaunchedEffect
        loading = true
        failed = false
        try {
            if (isMoodCategory) {
                val browse = loadCategoryPage(requireNotNull(page.browseId), page.params)
                if (browse.title.isNotBlank()) pageTitle = browse.title
                if (browse.shelves.isNotEmpty()) {
                    shelves = browse.shelves
                    songs = emptyList()
                } else {
                    shelves = emptyList()
                    songs = search("${page.title} music hits")
                        .distinctBy { it.title.lowercase() to it.artist.lowercase() }
                }
            } else {
                val query = when {
                    album != null -> page.title + " " + album.artist
                    page.title == "Commute" -> "morning commute feel good driving songs"
                    page.title == "Charts" -> "global top chart hits"
                    page.title == "Focus" -> "instrumental focus study music"
                    page.title == "Late Night" -> "late night mellow R&B"
                    else -> page.title + " music hits"
                }
                songs = if (collection != null) loadCollection(collection) else if (album != null) {
                    loadAlbum(album).ifEmpty { albumTracks(album, search(query)) }
                } else search(query).distinctBy { it.title.lowercase() to it.artist.lowercase() }
            }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            failed = true
            songs = listOfNotNull(album)
        } finally {
            loading = false
        }
    }

    val openBrowseItem: (BrowseSectionItem, List<BrowseSectionItem>) -> Unit = { item, shelfItems ->
        when (item.kind) {
            BrowseItemKind.SONG -> {
                val queue = shelfItems.mapNotNull { it.song }
                val target = item.song
                if (target != null) play(target, queue.ifEmpty { listOf(target) })
            }
            BrowseItemKind.ALBUM, BrowseItemKind.PLAYLIST -> {
                item.playlist?.let(openCollection)
            }
            BrowseItemKind.ARTIST -> openArtist(item.title)
        }
    }

    val studio = com.aman.auramusic.ui.applemusic.LocalPlayerStudio.current
    val dynamicBg = studio.flag("c.dynamicBg", true)
    val fullBleed = studio.flag("c.fullBleed", true)
    val showSubtitle = studio.flag("c.showSubtitle", true)
    val showMetadata = studio.flag("c.showMetadata", true)
    val showShuffle = studio.flag("c.showShuffle", true)
    val showSave = studio.flag("c.showSave", true)
    val showMore = studio.flag("c.showMore", true)
    val collapsed by remember { derivedStateOf { state.firstVisibleItemIndex > 0 || state.firstVisibleItemScrollOffset > 40 } }
    val coverForPalette = (collection?.artworkUrl ?: songs.firstOrNull()?.artworkUrl)?.takeIf { it.isNotBlank() }
    val albumPalette = if (release) rememberAppleMusicAlbumPagePalette(coverForPalette, dynamicBackground = dynamicBg) else null
    val pageBackground = albumPalette?.background ?: AppleMusicDesign.background
    val context = LocalContext.current
    val headerBackdrop = rememberGlassBackdropState(enabled = release && !collapsed)
    headerBackdrop.sampling = release && !collapsed
    Box(Modifier.fillMaxSize().background(pageBackground)) {
        LazyColumn(
            Modifier.fillMaxSize().then(if (release) Modifier.glassBackdropSource(headerBackdrop) else Modifier),
            state = state,
            contentPadding = PaddingValues(bottom = padding.calculateBottomPadding() + 32.dp)
        ) {
            if (isMoodCategory || directory) {
                item(key = "header") {
                    Column(
                        Modifier.fillMaxWidth()
                            .background(Brush.verticalGradient(listOf(tint.copy(alpha = 0.24f), Color.Transparent)))
                            .statusBarsPadding()
                            .padding(start = 16.dp, end = 16.dp, top = 56.dp, bottom = 12.dp)
                    ) {
                        Text(
                            pageTitle,
                            fontSize = 34.sp,
                            lineHeight = 41.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.6).sp,
                            color = AppleMusicDesign.label,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else if (release) {
                item(key = "aura-music-release-header") {
                    val coverUrl = collection?.artworkUrl?.ifBlank { songs.firstOrNull()?.artworkUrl.orEmpty() }
                        ?: songs.firstOrNull()?.artworkUrl.orEmpty()
                    val minutes = songs.sumOf { it.durationSeconds } / 60
                    val meta = buildList {
                        add(if (album != null) "Album" else "Playlist")
                        if (!loading && songs.isNotEmpty()) {
                            add("${songs.size} tracks")
                            if (minutes > 0) add("$minutes min")
                        }
                    }.joinToString(" · ")
                    AppleMusicCollectionDetailHeader(
                        title = pageTitle,
                        subtitle = collection?.subtitle ?: album?.artist.orEmpty(),
                        metadata = meta,
                        artworkUrl = coverUrl,
                        palette = requireNotNull(albumPalette),
                        playing = false,
                        enabled = !loading && songs.isNotEmpty(),
                        onPlay = { songs.firstOrNull()?.let { play(it, songs) } },
                        onShuffle = { val q = songs.shuffled(); q.firstOrNull()?.let { play(it, q) } },
                        onSave = onToggleSave,
                        onMore = {
                            val sub = collection?.subtitle ?: album?.artist.orEmpty()
                            if (onMoreCollectionSongs != null) onMoreCollectionSongs(pageTitle, sub, songs)
                            else if (onMoreCollection != null) onMoreCollection(pageTitle, sub)
                            else songs.firstOrNull()?.let(more)
                        },
                        saved = saved,
                        fullBleed = fullBleed,
                        showSubtitle = showSubtitle,
                        showMetadata = showMetadata,
                        showShuffle = showShuffle,
                        showSave = showSave,
                        showMore = showMore
                    )
                }
            } else {
                item(key = "browse-header") {
                    Column(
                        Modifier.fillMaxWidth()
                            .background(Brush.verticalGradient(listOf(tint.copy(alpha = .36f), Color.Transparent)))
                            .statusBarsPadding()
                            .padding(start = 20.dp, end = 20.dp, top = 60.dp, bottom = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(pageTitle, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = AppleMusicDesign.label)
                    }
                }
            }

            if (directory) {
                if (moodCategories.isNotEmpty()) {
                    itemsIndexed(moodCategories.chunked(2), key = { i, _ -> "dir-$i" }) { _, pair ->
                        Row(
                            Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { item ->
                                LaunchedEffect(item.cacheKey) { onLoadCategoryArtwork(item) }
                                AppleMusicCategoryTile(
                                    label = item.title,
                                    artworkUrl = categoryArtwork[item.cacheKey],
                                    tint = Color(item.colorArgb),
                                    onClick = { onMoodCategoryClick(item) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(2 - pair.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                } else {
                    itemsIndexed(appleCategories.chunked(2), key = { i, _ -> "fallback-dir-$i" }) { i, pair ->
                        Row(
                            Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEachIndexed { j, (name, color) ->
                                AppleMusicCategoryTile(
                                    name,
                                    images.getOrNull(i * 2 + j)?.artworkUrl,
                                    color,
                                    { category(name) },
                                    Modifier.weight(1f)
                                )
                            }
                            repeat(2 - pair.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            } else if (loading) {
                item(key = "loading") {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(26.dp), color = AppleMusicDesign.accent)
                    }
                }
            } else if (shelves.isNotEmpty()) {
                shelves.forEachIndexed { index, shelf ->
                    if (index == 0) {
                        item(key = "hero-shelf") {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
                            ) {
                                items(shelf.items, key = { "hero_${it.kind}_${it.id}" }) { item ->
                                    AppleMusicEditorialBrowseCard(
                                        item = item,
                                        onClick = { openBrowseItem(item, shelf.items) },
                                        onMore = item.song?.let { song -> { more(song) } }
                                    )
                                }
                            }
                        }
                    } else {
                        if (shelf.title.isNotBlank()) {
                            item(key = "shelf-title-$index") {
                                Text(
                                    text = shelf.title,
                                    fontSize = 22.sp,
                                    lineHeight = 28.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.26).sp,
                                    color = AppleMusicDesign.label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 10.dp)
                                )
                            }
                        }
                        item(key = "shelf-row-$index") {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(shelf.items, key = { "s${index}_${it.kind}_${it.id}" }) { item ->
                                    AppleMusicShelfBrowseCard(
                                        item = item,
                                        onClick = { openBrowseItem(item, shelf.items) },
                                        onMore = item.song?.let { song -> { more(song) } }
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (songs.isNotEmpty()) {
                item(key = "songs-heading") {
                    Text(
                        if (release) "Tracks" else "$pageTitle Essentials",
                        Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                        color = albumPalette?.onBackground ?: AppleMusicDesign.label,
                        fontWeight = FontWeight.Bold,
                        fontSize = 21.sp
                    )
                }
                itemsIndexed(songs) { i, song ->
                    Box(Modifier.padding(horizontal = 20.dp)) {
                        if (albumPalette != null) {
                            AppleMusicCollectionTrackRow(song, albumPalette, song.id == currentId, i < songs.lastIndex, { play(song, songs) }, { more(song) })
                        } else {
                            AppleMusicSongRow(song, song.id == currentId, i < songs.lastIndex, { play(song, songs) }, { more(song) })
                        }
                    }
                }
            } else {
                item(key = "empty") {
                    Column(
                        Modifier.fillMaxWidth().padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            if (failed) "Couldn't load this category" else "No tracks found",
                            color = AppleMusicDesign.secondaryLabel
                        )
                        TextButton({ retry++ }) { Text("Retry", color = AppleMusicDesign.accent) }
                    }
                }
            }
        }
        AppleMusicNavigationBar(
            title = pageTitle,
            collapsed = collapsed,
            onBack = back,
            glassBack = release,
            collapsedBackground = albumPalette?.elevated,
            collapsedContent = albumPalette?.onBackground,
            collapsedDivider = albumPalette?.divider
        )
        if (isMoodCategory && !collapsed) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(end = 10.dp, top = 2.dp)
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onProfileClick),
                contentAlignment = Alignment.Center
            ) {
                AuraProfileAvatarCircle(
                    photoUrl = LocalAuraProfilePhoto.current,
                    contentDescription = "Settings"
                )
            }
        }
        if (release && !collapsed && showMore) {
            val sub = collection?.subtitle ?: album?.artist.orEmpty()
            val isAlbumRelease = album != null ||
                sub.contains("Album", ignoreCase = true) ||
                sub.contains("Single", ignoreCase = true)
            val artistTarget = album?.artist.orEmpty()
                .ifBlank { songs.firstOrNull()?.artist.orEmpty() }
            val menuItems = buildList {
                if (onDownloadAll != null) {
                    add(
                        MorphingGlassMenuItem("Download", Icons.Rounded.Download) {
                            if (songs.isNotEmpty()) {
                                onDownloadAll(songs)
                            } else {
                                android.widget.Toast.makeText(
                                    context,
                                    if (loading) "Tracks are still loading…" else "No tracks to download",
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    )
                }
                if (isAlbumRelease && artistTarget.isNotBlank()) {
                    add(
                        MorphingGlassMenuItem("Go to Artist", Icons.Rounded.Person) {
                            openArtist(artistTarget)
                        }
                    )
                }
                add(
                    MorphingGlassMenuItem("Share", Icons.Rounded.IosShare) {
                        val query = "$pageTitle $sub".trim()
                        val send = android.content.Intent(android.content.Intent.ACTION_SEND)
                            .setType("text/plain")
                            .putExtra(
                                android.content.Intent.EXTRA_TEXT,
                                "$pageTitle${if (sub.isNotBlank()) " • $sub" else ""} — https://music.youtube.com/search?q=${android.net.Uri.encode(query)}"
                            )
                        context.startActivity(android.content.Intent.createChooser(send, "Share $pageTitle"))
                    }
                )
            }
            MorphingGlassMenu(
                items = menuItems,
                backdrop = headerBackdrop,
                collapsedIcon = Icons.Rounded.MoreHoriz,
                contentDescription = "More options",
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(end = 16.dp, top = 4.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun AppleMusicEditorialBrowseCard(
    item: BrowseSectionItem,
    onClick: () -> Unit,
    onMore: (() -> Unit)?
) {
    val width = (LocalConfiguration.current.screenWidthDp * 0.88f).dp.coerceAtMost(360.dp)
    val eyebrow = when (item.kind) {
        BrowseItemKind.SONG -> "SONG"
        BrowseItemKind.ALBUM -> "ALBUM"
        BrowseItemKind.PLAYLIST -> "PLAYLIST"
        BrowseItemKind.ARTIST -> "ARTIST"
    }
    Column(
        Modifier.width(width).combinedClickable(onClick = onClick, onLongClick = onMore)
    ) {
        Text(
            text = eyebrow,
            fontSize = 11.sp,
            lineHeight = 13.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.06.sp,
            color = AppleMusicDesign.secondaryLabel,
            maxLines = 1
        )
        Text(
            text = item.title,
            fontSize = 20.sp,
            lineHeight = 25.sp,
            letterSpacing = (-0.45).sp,
            color = AppleMusicDesign.label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = item.subtitle,
            fontSize = 20.sp,
            lineHeight = 25.sp,
            letterSpacing = (-0.45).sp,
            color = AppleMusicDesign.secondaryLabel,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(8.dp))
        AppleMusicArtworkFrame(
            artworkUrl = item.artworkUrl,
            contentDescription = item.title,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().aspectRatio(1.5f)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun AppleMusicShelfBrowseCard(
    item: BrowseSectionItem,
    onClick: () -> Unit,
    onMore: (() -> Unit)?
) {
    val shape = if (item.kind == BrowseItemKind.ARTIST) CircleShape else RoundedCornerShape(10.dp)
    Column(
        Modifier.width(154.dp).combinedClickable(onClick = onClick, onLongClick = onMore)
    ) {
        AppleMusicArtworkFrame(
            artworkUrl = item.artworkUrl,
            contentDescription = item.title,
            shape = shape,
            modifier = Modifier.size(154.dp)
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = item.title,
            fontSize = 15.sp,
            lineHeight = 20.sp,
            letterSpacing = (-0.23).sp,
            color = AppleMusicDesign.label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (item.subtitle.isNotBlank()) {
            Text(
                text = item.subtitle,
                fontSize = 15.sp,
                lineHeight = 20.sp,
                letterSpacing = (-0.23).sp,
                color = AppleMusicDesign.secondaryLabel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
