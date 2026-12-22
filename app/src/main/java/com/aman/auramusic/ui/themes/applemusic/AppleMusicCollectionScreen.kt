// Adapted from Levyra DeepSound, skins/apple-music-style (GPL-3.0).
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
import kotlinx.coroutines.launch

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
    openArtist: ((String) -> Unit)? = null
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
    val coverForPalette = artwork?.takeIf { it.isNotBlank() } ?: songs.firstOrNull()?.artworkUrl
    val albumPalette = if (!artist) rememberExhaleAlbumPagePalette(coverForPalette) else null
    val pageBackground = albumPalette?.background ?: AppleMusicDesign.background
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
        if (hasBioSection) {
            scope.launch {
                val targetIndex = (state.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                state.animateScrollToItem(targetIndex)
            }
        } else {
            info?.invoke()
        }
    }
    Box(modifier.fillMaxSize().background(pageBackground)) {
        LazyColumn(Modifier.fillMaxSize(), state = state,
            contentPadding = PaddingValues(bottom = padding.calculateBottomPadding() + 28.dp)) {
            item(key = "hero") {
                if (artist) {
                    ExhaleArtistHero(
                        name = title,
                        portrait = artwork,
                        audience = artistAudience,
                        list = state,
                        animated = animatedArt,
                        playing = onArtist && artistPlaying,
                        playable = onArtist || songs.isNotEmpty(),
                        saved = saved,
                        dark = dark,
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
                    ExhaleCollectionDetailHeader(
                        title = title,
                        subtitle = subtitle,
                        metadata = meta,
                        artworkUrl = coverForPalette,
                        palette = requireNotNull(albumPalette),
                        playing = artistPlaying && songs.any { it.id == currentArtistSong?.id },
                        enabled = songs.isNotEmpty(),
                        saved = saved,
                        onPlay = { songs.firstOrNull()?.let { play(it, songs) } },
                        onShuffle = { val shuffled = songs.shuffled(); shuffled.firstOrNull()?.let { play(it, shuffled) } },
                        onSave = save,
                        onMore = { more(title, subtitle) },
                        searchQuery = if (songs.size > 6) trackFilter else null,
                        onSearchQueryChange = if (songs.size > 6) ({ trackFilter = it }) else null
                    )
                }
            }
            if (artist && (songs.isNotEmpty() || albums.isNotEmpty())) item(key = "featured") {
                val featured = albums.firstOrNull()
                ExhaleFeaturedReleaseCard(
                    album = featured,
                    song = songs.firstOrNull(),
                    pageTint = AppleMusicDesign.background,
                    dark = dark,
                    open = {
                        if (featured != null && openAlbum != null) openAlbum(featured.title, featured.subtitle.ifBlank { title })
                        else songs.firstOrNull()?.let { play(it, songs) }
                    }
                )
                if (songs.isNotEmpty()) AppleMusicSectionHeader("Top Songs", modifier = Modifier.padding(top = 18.dp, bottom = 6.dp))
            }
            if (filteredSongs.isEmpty()) item(key = "empty") {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    if (loading) CircularProgressIndicator(Modifier.size(28.dp), color = albumPalette?.accent ?: AppleMusicDesign.accent)
                    else Text(
                        if (trackFilter.isNotBlank()) "No matching tracks" else "No songs available",
                        color = albumPalette?.onBackgroundVariant ?: AppleMusicDesign.secondaryLabel
                    )
                }
            }
            itemsIndexed(filteredSongs, key = { idx, song -> "song_${song.id}_$idx" }) { index, song ->
                Box(Modifier.padding(horizontal = 20.dp)) {
                    if (albumPalette != null) {
                        ExhaleCollectionTrackRow(
                            track = song,
                            palette = albumPalette,
                            current = currentArtistSong?.id == song.id && artistPlaying,
                            divider = index != filteredSongs.lastIndex,
                            onPlay = { play(song, filteredSongs) },
                            onMore = { more(song.title, song.artist) }
                        )
                    } else {
                        AppleMusicSongRow(song, currentArtistSong?.id == song.id && artistPlaying, index != filteredSongs.lastIndex, { play(song, filteredSongs) },
                            { more(song.title, song.artist) })
                    }
                }
            }
            if (albums.isNotEmpty() && openAlbum != null) item(key = "albums") {
                AppleMusicSectionHeader("Albums", modifier = Modifier.padding(top = 18.dp, bottom = 10.dp))
                AppleMusicCardCarousel(albums.mapIndexed { index, album ->
                    AppleMusicCardModel(index.toString() + album.id, album.title, album.subtitle, album.artworkUrl) {
                        openAlbum(album.title, album.subtitle.ifBlank { title })
                    }
                })
            }
            if (artist && similarArtists.isNotEmpty()) {
                item(key = "similar-header") {
                    AppleMusicSectionHeader("Similar Artists", modifier = Modifier.padding(top = 20.dp, bottom = 4.dp))
                }
                items(similarArtists.take(5), key = { "similar_${it.id}_${it.name}" }) { related ->
                    ExhaleRelatedArtistRow(
                        artist = related,
                        onClick = { openArtist?.invoke(related.name) }
                    )
                }
            }
            if (artist && hasBioSection) {
                item(key = "biography") {
                    ExhaleArtistBiographySection(
                        artistName = title,
                        bio = artistBio,
                        audience = artistAudience,
                        dark = dark
                    )
                }
            }
        }
        AppleMusicNavigationBar(
            title = title,
            collapsed = collapsed,
            onBack = back,
            glassBack = true,
            collapsedBackground = albumPalette?.elevated,
            collapsedContent = albumPalette?.onBackground,
            collapsedDivider = albumPalette?.divider
        )
        if (!collapsed) {
            if (artist) {
                ExhaleGlassPillRow(
                    dark = dark || true,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(end = 16.dp, top = 4.dp)
                ) {
                    IconButton(
                        onClick = { more(title, "Artist") },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(Icons.Rounded.MoreHoriz, "More", tint = Color.White, modifier = Modifier.size(21.dp))
                    }
                    IconButton(
                        onClick = {
                            val send = android.content.Intent(android.content.Intent.ACTION_SEND)
                                .setType("text/plain")
                                .putExtra(
                                    android.content.Intent.EXTRA_TEXT,
                                    "$title on YouTube Music: https://music.youtube.com/search?q=${android.net.Uri.encode(title)}"
                                )
                            context.startActivity(android.content.Intent.createChooser(send, "Share $title"))
                        },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(Icons.Rounded.IosShare, "Share", tint = Color.White, modifier = Modifier.size(19.dp))
                    }
                }
            } else if (save != null) {
                ExhaleGlassCircleButton(
                    onClick = save,
                    contentDescription = if (saved) "Remove from library" else "Add to library",
                    dark = dark,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(end = 16.dp, top = 4.dp)
                ) {
                    Icon(
                        if (saved) Icons.Rounded.CheckCircle else Icons.Rounded.AddCircle,
                        contentDescription = null,
                        tint = AppleMusicDesign.accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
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
                ExhaleGlassCircleButton(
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
internal fun ExhaleCollectionTrackRow(
    track: OnlineSong,
    palette: ExhaleAlbumPagePalette,
    current: Boolean,
    divider: Boolean,
    onPlay: () -> Unit,
    onMore: () -> Unit
) {
    Box(Modifier.fillMaxWidth().height(AppleMusicDesign.songRow)) {
        Row(
            Modifier.fillMaxSize().clickable(role = Role.Button, onClick = onPlay),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppleMusicArtworkFrame(
                artworkUrl = track.artworkUrl,
                contentDescription = track.title,
                shape = AppleMusicDesign.thumbShape,
                modifier = Modifier.size(AppleMusicDesign.songArtwork)
            )
            Spacer(Modifier.width(AppleMusicDesign.itemGap))
            Column(Modifier.weight(1f)) {
                Text(
                    track.title,
                    fontSize = 16.sp,
                    lineHeight = 20.sp,
                    color = if (current) palette.accent else palette.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    track.artist,
                    fontSize = 13.5.sp,
                    lineHeight = 17.sp,
                    color = palette.onBackgroundVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                Modifier.size(width = 38.dp, height = 48.dp).clickable(role = Role.Button, onClick = onMore),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.MoreVert, null, tint = palette.onBackgroundVariant, modifier = Modifier.size(20.dp))
            }
        }
        if (divider) {
            HorizontalDivider(
                Modifier.align(Alignment.BottomEnd).padding(start = AppleMusicDesign.songArtwork + AppleMusicDesign.itemGap),
                thickness = 0.5.dp,
                color = palette.divider
            )
        }
    }
}


// Adapted from Exhale Android ArtistScreen and ArtistHero (GPL-3.0).
@Composable
private fun ExhaleArtistHero(
    name: String, portrait: String?, audience: String?, list: LazyListState, animated: Boolean,
    playing: Boolean, playable: Boolean, saved: Boolean, dark: Boolean, info: () -> Unit,
    play: () -> Unit, save: () -> Unit
) {
    val background = AppleMusicDesign.background
    val ink = AppleMusicDesign.label
    val accent = AppleMusicDesign.accent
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
                    color = AppleMusicDesign.secondaryLabel,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(18.dp))
            ExhaleArtistActionRow(
                isPlaying = playing,
                playable = playable,
                isSaved = saved,
                pageTint = background,
                accentTint = accent,
                dark = dark,
                onInfo = info,
                onPlay = play,
                onToggleSave = save
            )
        }
    }
}
