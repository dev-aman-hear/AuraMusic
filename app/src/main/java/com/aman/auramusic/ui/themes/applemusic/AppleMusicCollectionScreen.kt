// Third-party adaptation; see NOTICE and LICENSE.
package com.aman.auramusic.ui.themes.applemusic

import androidx.compose.foundation.*
import com.aman.auramusic.online.network.repository.ArtistBioData
import com.aman.auramusic.online.network.repository.YouTubeArtist
import com.aman.auramusic.ui.applemusic.EditorialVideo
import com.aman.auramusic.ui.applemusic.EmptyArtworkPlaceholder
import com.aman.auramusic.ui.applemusic.rememberIsForeground
import com.aman.auramusic.ui.applemusic.coverDrift
import com.aman.auramusic.ui.applemusic.rememberCoverDrift
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.aman.auramusic.online.model.OnlineSong

import androidx.compose.foundation.lazy.*
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.*
import com.aman.auramusic.online.model.OnlinePlaylist
import com.aman.auramusic.ui.theme.MorphingGlassMenu
import com.aman.auramusic.ui.theme.MorphingGlassMenuItem
import com.aman.auramusic.ui.theme.engine.glassBackdropSource
import com.aman.auramusic.ui.theme.engine.rememberGlassBackdropState
import kotlinx.coroutines.launch

internal val LocalAppleDownloadedIds = compositionLocalOf<Set<String>> { emptySet() }

@Composable
internal fun AppleCollection(
    title: String, subtitle: String, artwork: String?, songs: List<OnlineSong>, loading: Boolean,
    padding: PaddingValues, back: () -> Unit, saved: Boolean, save: (() -> Unit)?,
    play: (OnlineSong, List<OnlineSong>) -> Unit, more: (String, String) -> Unit,
    modifier: Modifier, albums: List<OnlinePlaylist> = emptyList(),
    openAlbum: ((String, String) -> Unit)? = null, info: (() -> Unit)? = null,
    animatedArt: Boolean = false, currentArtistSong: OnlineSong? = null,
    artistPlaying: Boolean = false, toggleArtistPlayback: () -> Unit = {},
    artistBio: ArtistBioData? = null,
    artistAudience: String? = null,
    similarArtists: List<YouTubeArtist> = emptyList(),
    openArtist: ((String) -> Unit)? = null,
    onDownloadAll: ((List<OnlineSong>) -> Unit)? = null,
    matchingProgress: Float? = null
) {
    val state = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val dark = AppleMusicDesign.background.luminance() < 0.5f
    var trackFilter by remember(title) { mutableStateOf("") }
    val filteredSongs = remember(songs, trackFilter) {
        val q = trackFilter.trim()
        if (q.isEmpty()) songs
        else songs.filter {
            it.title.contains(q, ignoreCase = true) || it.artist.contains(q, ignoreCase = true)
        }
    }
    val collapsed by remember { derivedStateOf {
        state.firstVisibleItemIndex > 0 || state.firstVisibleItemScrollOffset > state.layoutInfo.viewportSize.height / 2
    } }
    val artist = info != null
    val studio = com.aman.auramusic.ui.applemusic.LocalPlayerStudio.current
    val dynamicBg = studio.flag("c.dynamicBg", true)
    val fullBleed = studio.flag("c.fullBleed", true)
    val showSubtitle = studio.flag("c.showSubtitle", true)
    val showMetadata = studio.flag("c.showMetadata", true)
    val showSearch = studio.flag("c.showSearch", true)
    val showShuffle = studio.flag("c.showShuffle", true)
    val showSave = studio.flag("c.showSave", true)
    val showMore = studio.flag("c.showMore", true)
    val showTrackArt = studio.flag("c.showTrackArt", true)
    val showTrackNumbers = studio.flag("c.showTrackNumbers", false)
    val coverForPalette = artwork?.takeIf { it.isNotBlank() } ?: songs.firstOrNull()?.artworkUrl
    val albumPalette = rememberAppleMusicAlbumPagePalette(coverForPalette, dynamicBackground = dynamicBg)
    val pageBackground = albumPalette.background
    val paletteDark = pageBackground.luminance() < 0.5f
    val view = androidx.compose.ui.platform.LocalView.current
    DisposableEffect(view, paletteDark) {
        val window = (view.context as? android.app.Activity)?.window
        val controller = window?.let { androidx.core.view.WindowCompat.getInsetsController(it, view) }
        val prev = controller?.isAppearanceLightStatusBars
        if (controller != null) {
            controller.isAppearanceLightStatusBars = !paletteDark
        }
        onDispose {
            if (controller != null && prev != null) {
                controller.isAppearanceLightStatusBars = prev
            }
        }
    }
    val hasBioSection = artist && (
        !artistBio?.description.isNullOrBlank() ||
            !artistBio?.origin.isNullOrBlank() ||
            !artistBio?.born.isNullOrBlank() ||
            !artistBio?.genre.isNullOrBlank() ||
            (!artistAudience.isNullOrBlank() &&
                !artistAudience.equals("YouTube Music", ignoreCase = true) &&
                !artistAudience.equals("YouTube Music Artist", ignoreCase = true))
        )
    val onArtist = currentArtistSong != null && (currentArtistSong.artist.equals(title, true) ||
        songs.any { it.id == currentArtistSong.id })
    val onInfoClick: () -> Unit = {
        scope.launch {
            val targetIndex = (state.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
            state.animateScrollToItem(targetIndex)
        }
    }
    val headerBackdrop = rememberGlassBackdropState(enabled = !collapsed)
    headerBackdrop.sampling = !collapsed
    Box(modifier.fillMaxSize().background(pageBackground)) {
        LazyColumn(Modifier.fillMaxSize().glassBackdropSource(headerBackdrop), state = state,
            contentPadding = PaddingValues(bottom = padding.calculateBottomPadding() + 28.dp)) {
            item(key = "hero") {
            if (artist) {
                    AppleMusicArtistHero(
                        name = title,
                        portrait = artwork,
                        audience = artistAudience,
                        list = state,
                        animated = animatedArt,
                        playing = onArtist && artistPlaying,
                        playable = onArtist || songs.isNotEmpty(),
                        saved = saved,
                        palette = albumPalette,
                        info = onInfoClick,
                        play = {
                            if (onArtist) toggleArtistPlayback()
                            else songs.firstOrNull()?.let { play(it, songs) }
                        },
                        save = { save?.invoke() }
                    )
                } else {
                    val minutes = songs.sumOf { it.durationSeconds } / 60
                    val kindLabel = if (subtitle.contains("Album", true) || subtitle.contains("Single", true)) "Album" else "Playlist"
                    val meta = buildList {
                        add(kindLabel)
                        if (songs.isNotEmpty()) {
                            add("${songs.size} tracks")
                            if (minutes > 0) add("$minutes min")
                        }
                    }.joinToString(" · ")
                    AppleMusicCollectionDetailHeader(
                        title = title,
                        subtitle = subtitle,
                        metadata = meta,
                        artworkUrl = coverForPalette,
                        palette = albumPalette,
                        playing = artistPlaying && songs.any { it.id == currentArtistSong?.id },
                        enabled = songs.isNotEmpty(),
                        saved = saved,
                        onPlay = { songs.firstOrNull()?.let { play(it, songs) } },
                        onShuffle = { val shuffled = songs.shuffled(); shuffled.firstOrNull()?.let { play(it, shuffled) } },
                        onSave = save,
                        onMore = { more(title, subtitle) },
                        searchQuery = if (showSearch && songs.size > 6) trackFilter else null,
                        onSearchQueryChange = if (showSearch && songs.size > 6) ({ trackFilter = it }) else null,
                        fullBleed = fullBleed,
                        showSubtitle = showSubtitle,
                        showMetadata = showMetadata,
                        showShuffle = showShuffle,
                        showSave = showSave,
                        showMore = showMore
                    )
                }
            }
            if (artist && (songs.isNotEmpty() || albums.isNotEmpty())) item(key = "featured") {
                val featured = albums.firstOrNull()
                AppleMusicFeaturedReleaseCard(
                    album = featured,
                    song = songs.firstOrNull(),
                    pageTint = pageBackground,
                    dark = paletteDark,
                    open = {
                        if (featured != null && openAlbum != null) openAlbum(featured.title, featured.subtitle.ifBlank { title })
                        else songs.firstOrNull()?.let { play(it, songs) }
                    }
                )
                if (songs.isNotEmpty()) Text(
                    "Top Songs",
                    color = albumPalette.onBackground,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 6.dp)
                )
            }
            if (matchingProgress != null) item(key = "matching_progress") {
                androidx.compose.material3.LinearProgressIndicator(
                    progress = { matchingProgress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp)
                        .height(3.dp)
                        .clip(CircleShape),
                    color = albumPalette.accent,
                    trackColor = albumPalette.onBackground.copy(alpha = 0.14f)
                )
            }
            if (filteredSongs.isEmpty()) item(key = "empty") {
                if (loading) {
                    CollectionTrackSkeleton(tint = albumPalette.onBackground, rows = 6)
                } else {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text(
                            if (trackFilter.isNotBlank()) "No matching tracks" else "No songs available",
                            color = albumPalette.onBackgroundVariant
                        )
                    }
                }
            }
            itemsIndexed(filteredSongs, key = { idx, song -> "song_${song.id}_$idx" }) { index, song ->
                Box(Modifier.padding(horizontal = 20.dp)) {
                    AppleMusicCollectionTrackRow(
                        track = song,
                        palette = albumPalette,
                        current = currentArtistSong?.id == song.id && artistPlaying,
                        divider = index != filteredSongs.lastIndex,
                        onPlay = { play(song, filteredSongs) },
                        onMore = { more(song.title, song.artist) },
                        showArtwork = showTrackArt,
                        trackNumber = if (showTrackNumbers) index + 1 else null,
                        showMore = showMore
                    )
                }
            }
            if (albums.isNotEmpty() && openAlbum != null) item(key = "albums") {
                Text(
                    "Albums",
                    color = albumPalette.onBackground,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 10.dp)
                )
                androidx.compose.foundation.lazy.LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    itemsIndexed(albums, key = { index, a -> "alb_${index}_${a.id}" }) { _, album ->
                        Column(
                            Modifier
                                .width(154.dp)
                                .clickable { openAlbum(album.title, album.subtitle.ifBlank { title }) }
                        ) {
                            AppleMusicArtworkFrame(
                                artworkUrl = album.artworkUrl,
                                contentDescription = album.title,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.size(154.dp)
                            )
                            Text(
                                text = album.title,
                                color = albumPalette.onBackground,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                            if (album.subtitle.isNotBlank()) {
                                Text(
                                    text = album.subtitle,
                                    color = albumPalette.onBackgroundVariant,
                                    fontSize = 13.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
            if (artist && similarArtists.isNotEmpty()) {
                item(key = "similar-header") {
                    Text(
                        "Similar Artists",
                        color = albumPalette.onBackground,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 4.dp)
                    )
                }
                items(similarArtists.take(5), key = { "similar_${it.id}_${it.name}" }) { related ->
                    AppleMusicRelatedArtistRow(
                        artist = related,
                        onClick = { openArtist?.invoke(related.name) },
                        dark = paletteDark
                    )
                }
            }
            if (!artist && songs.isNotEmpty()) {
                item(key = "about-collection") {
                    val minutes = songs.sumOf { it.durationSeconds } / 60
                    val kind = if (subtitle.contains("Album", true) || subtitle.contains("Single", true)) "Album" else "Playlist"
                    val artistsCount = songs.map { it.artist.trim().lowercase() }.filter { it.isNotBlank() }.distinct().size
                    val years = songs.mapNotNull { it.year.trim().take(4).toIntOrNull() }.distinct().sorted()
                    val yearSpan = when {
                        years.isEmpty() -> null
                        years.size == 1 -> "${years.first()}"
                        else -> "${years.first()}–${years.last()}"
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 18.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(albumPalette.onBackground.copy(alpha = 0.08f))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "About this $kind",
                            color = albumPalette.onBackground,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = buildList {
                                add("${songs.size} tracks")
                                if (minutes > 0) add("$minutes min")
                                if (artistsCount > 1) add("$artistsCount artists")
                                if (yearSpan != null) add(yearSpan)
                            }.joinToString(" · "),
                            color = albumPalette.onBackgroundVariant,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                        if (subtitle.isNotBlank()) {
                            Text(
                                text = subtitle,
                                color = albumPalette.onBackgroundVariant,
                                fontSize = 13.sp,
                                lineHeight = 19.sp
                            )
                        }
                    }
                }
            }
            if (artist) {
                item(key = "biography") {
                    if (hasBioSection) {
                        AppleMusicArtistBiographySection(
                            artistName = title,
                            bio = artistBio,
                            audience = artistAudience,
                            dark = paletteDark
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "About $title",
                                color = albumPalette.onBackground,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (loading) "Loading artist details…" else "No additional biography is available for this artist yet.",
                                color = albumPalette.onBackgroundVariant,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }
        }
        AppleMusicNavigationBar(
            title = title,
            collapsed = collapsed,
            onBack = back,
            glassBack = true,
            collapsedBackground = albumPalette.elevated,
            collapsedContent = albumPalette.onBackground,
            collapsedDivider = albumPalette.divider
        )
        if (!collapsed) {
            if (artist) {
                val artistMenuItems = buildList {
                    if (songs.isNotEmpty()) {
                        add(
                            MorphingGlassMenuItem("Shuffle", Icons.Rounded.Shuffle) {
                                val shuffled = songs.shuffled()
                                shuffled.firstOrNull()?.let { play(it, shuffled) }
                            }
                        )
                    }
                    if (save != null) {
                        add(
                            MorphingGlassMenuItem(
                                label = if (saved) "Remove from Library" else "Add to Library",
                                icon = if (saved) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                onClick = save
                            )
                        )
                    }
                    add(
                        MorphingGlassMenuItem("Share", Icons.Rounded.IosShare) {
                            val send = android.content.Intent(android.content.Intent.ACTION_SEND)
                                .setType("text/plain")
                                .putExtra(
                                    android.content.Intent.EXTRA_TEXT,
                                    "$title on YouTube Music: https://music.youtube.com/search?q=${android.net.Uri.encode(title)}"
                                )
                            context.startActivity(android.content.Intent.createChooser(send, "Share $title"))
                        }
                    )
                }
                if (artistMenuItems.isNotEmpty()) {
                    MorphingGlassMenu(
                        items = artistMenuItems,
                        backdrop = headerBackdrop,
                        collapsedIcon = Icons.Rounded.MoreHoriz,
                        contentDescription = "More",
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .statusBarsPadding()
                            .padding(end = 16.dp, top = 4.dp)
                    )
                }
            } else if (showMore) {
                val isAlbumCollection = subtitle.contains("Album", ignoreCase = true) ||
                    subtitle.contains("Single", ignoreCase = true)
                val artistTarget = songs.firstOrNull()?.artist.orEmpty()
                val collectionMenuItems = buildList {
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
                    if (isAlbumCollection && artistTarget.isNotBlank() && openArtist != null) {
                        add(
                            MorphingGlassMenuItem("Go to Artist", Icons.Rounded.Person) {
                                openArtist(artistTarget)
                            }
                        )
                    }
                    add(
                        MorphingGlassMenuItem("Share", Icons.Rounded.IosShare) {
                            val query = "$title $subtitle".trim()
                            val send = android.content.Intent(android.content.Intent.ACTION_SEND)
                                .setType("text/plain")
                                .putExtra(
                                    android.content.Intent.EXTRA_TEXT,
                                    "$title${if (subtitle.isNotBlank()) " • $subtitle" else ""} — https://music.youtube.com/search?q=${android.net.Uri.encode(query)}"
                                )
                            context.startActivity(android.content.Intent.createChooser(send, "Share $title"))
                        }
                    )
                }
                MorphingGlassMenu(
                    items = collectionMenuItems,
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
}

@Composable
internal fun AppleMusicNavigationBar(
    title: String,
    collapsed: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    glassBack: Boolean = false,
    collapsedBackground: Color? = null,
    collapsedContent: Color? = null,
    collapsedDivider: Color? = null
) {
    val barBg = if (collapsed) collapsedBackground ?: AppleMusicDesign.chrome else Color.Transparent
    val barContent = collapsedContent ?: AppleMusicDesign.label
    val barDivider = collapsedDivider ?: AppleMusicDesign.separator
    Column(modifier.fillMaxWidth().background(barBg)) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().height(52.dp).padding(horizontal = if (glassBack) 16.dp else 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (glassBack && !collapsed) {
                AuraMusicGlassCircleButton(
                    onClick = onBack,
                    contentDescription = "Back",
                    dark = true
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = Color.White, modifier = Modifier.size(21.dp))
                }
            } else {
                Box(
                    Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onBack),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        Modifier.size(36.dp).clip(CircleShape).background(AppleMusicDesign.raised.copy(alpha = if (collapsed) 0f else 0.92f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            "Back",
                            tint = if (collapsed && collapsedContent != null) barContent else AppleMusicDesign.accent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
            Text(
                if (collapsed) title else "", style = MaterialTheme.typography.titleMedium, color = barContent,
                textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.size(if (glassBack) 44.dp else 48.dp))
        }
        if (collapsed) HorizontalDivider(thickness = 0.5.dp, color = barDivider)
    }
}

@Composable
internal fun AppleMusicCollectionTrackRow(
    track: OnlineSong,
    palette: AppleMusicAlbumPagePalette,
    current: Boolean,
    divider: Boolean,
    onPlay: () -> Unit,
    onMore: () -> Unit,
    showArtwork: Boolean = true,
    trackNumber: Int? = null,
    showMore: Boolean = true
) {
    Box(Modifier.fillMaxWidth().height(AppleMusicDesign.songRow)) {
        Row(
            Modifier.fillMaxSize().clickable(role = Role.Button, onClick = onPlay),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (trackNumber != null) {
                Text(
                    text = trackNumber.toString(),
                    color = if (current) palette.accent else palette.onBackgroundVariant,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(if (showArtwork) 26.dp else 32.dp)
                )
            }
            if (showArtwork) {
                AppleMusicArtworkFrame(
                    artworkUrl = track.artworkUrl,
                    contentDescription = track.title,
                    shape = AppleMusicDesign.thumbShape,
                    modifier = Modifier.size(AppleMusicDesign.songArtwork)
                )
                Spacer(Modifier.width(AppleMusicDesign.itemGap))
            } else if (trackNumber != null) {
                Spacer(Modifier.width(8.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    track.title,
                    fontSize = 16.sp,
                    lineHeight = 20.sp,
                    color = if (current) palette.accent else palette.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (track.id in LocalAppleDownloadedIds.current) {
                        Icon(
                            imageVector = Icons.Rounded.DownloadDone,
                            contentDescription = "Downloaded",
                            tint = palette.accent,
                            modifier = Modifier.size(13.5.dp)
                        )
                    }
                    Text(
                        track.artist,
                        fontSize = 13.5.sp,
                        lineHeight = 17.sp,
                        color = palette.onBackgroundVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (showMore) {
                Box(
                    Modifier.size(width = 38.dp, height = 48.dp).clickable(role = Role.Button, onClick = onMore),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.MoreVert, null, tint = palette.onBackgroundVariant, modifier = Modifier.size(20.dp))
                }
            }
        }
        if (divider) {
            val indent = (if (showArtwork) AppleMusicDesign.songArtwork + AppleMusicDesign.itemGap else 0.dp) +
                (if (trackNumber != null) 26.dp else 0.dp)
            HorizontalDivider(
                Modifier.align(Alignment.BottomEnd).padding(start = indent),
                thickness = 0.5.dp,
                color = palette.divider
            )
        }
    }
}


// GPL-3.0. Copyright and license notices preserved; see NOTICE.
@Composable
private fun AppleMusicArtistHero(
    name: String, portrait: String?, audience: String?, list: LazyListState, animated: Boolean,
    playing: Boolean, playable: Boolean, saved: Boolean, palette: AppleMusicAlbumPagePalette, info: () -> Unit,
    play: () -> Unit, save: () -> Unit
) {
    val background = palette.background
    val ink = palette.onBackground
    val accent = palette.accent
    val heroDark = background.luminance() < 0.5f
    val foreground = rememberIsForeground()
    val live = animated && foreground && android.animation.ValueAnimator.areAnimatorsEnabled()
    val visible by remember(list) { derivedStateOf { list.firstVisibleItemIndex == 0 } }
    val drift = rememberCoverDrift(live && visible, visible)
    val cleanAudience = audience?.takeIf {
        it.isNotBlank() &&
            !it.equals("YouTube Music", ignoreCase = true) &&
            !it.equals("YouTube Music Artist", ignoreCase = true)
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val wide = maxWidth >= 600.dp && maxWidth > androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp.dp
        val side = if (wide) minOf(maxWidth * .42f, 360.dp) else maxWidth
        Box(Modifier.size(side, if (wide) side else side * 1.18f).clipToBounds()) {
            Box(Modifier.fillMaxSize().graphicsLayer {
                translationY = if (visible) list.firstVisibleItemScrollOffset * .28f else 0f
                if (live) coverDrift(drift.value, 1f)
            }) {
                EmptyArtworkPlaceholder(Modifier.fillMaxSize(), portrait, 0.dp, 80.dp)
            }
            EditorialVideo(name, enabled = live && visible)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                0f to Color.Black.copy(alpha = .32f), .27f to Color.Transparent,
                .55f to Color.Transparent, .76f to background.copy(alpha = .52f), 1f to background)))
            if (wide) Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(
                .58f to Color.Transparent, 1f to background)))
        }
        Column(Modifier.fillMaxWidth().padding(start = if (wide) side else 0.dp,
            top = if (wide) 84.dp else side * .93f, bottom = 16.dp)
            .padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(name, fontSize = 34.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center, color = ink, maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() })
            if (!cleanAudience.isNullOrBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    cleanAudience,
                    color = palette.onBackgroundVariant,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(18.dp))
            AppleMusicArtistActionRow(
                isPlaying = playing,
                playable = playable,
                isSaved = saved,
                pageTint = background,
                accentTint = accent,
                dark = heroDark,
                onInfo = info,
                onPlay = play,
                onToggleSave = save
            )
        }
    }
}
