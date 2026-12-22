package com.aman.auramusic.spotify

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.aman.auramusic.ui.theme.engine.ThemeTokens

private val SpotifyGreen = Color(0xFF1DB954)

private enum class SpotifyLibraryTab(val label: String) {
    PLAYLISTS("Playlists"),
    LIKED("Liked"),
    ARTISTS("Artists"),
    RECENT("Recent")
}

@Composable
internal fun SpotifyLibraryDialog(
    state: SpotifyUiState,
    tokens: ThemeTokens,
    onDismiss: () -> Unit,
    onImportPlaylist: (SpotifyPlaylist) -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableStateOf(SpotifyLibraryTab.PLAYLISTS) }
    var openPlaylist by remember { mutableStateOf<SpotifyPlaylist?>(null) }

    Dialog(
        onDismissRequest = {
            if (openPlaylist != null) openPlaylist = null else onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.86f),
            shape = RoundedCornerShape(24.dp),
            color = tokens.surface,
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (openPlaylist != null) {
                        IconButton(onClick = { openPlaylist = null }) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = tokens.primaryText
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = openPlaylist?.name ?: "Spotify Library",
                            color = tokens.primaryText,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val subtitle = openPlaylist?.let {
                            val count = if (it.tracks.isNotEmpty()) it.tracks.size else it.trackCount
                            buildString {
                                append("$count tracks")
                                if (it.ownerName.isNotBlank()) append(" · ${it.ownerName}")
                            }
                        } ?: state.profile?.let {
                            buildString {
                                append(it.label)
                                if (it.subscriptionLabel.isNotBlank()) append(" · ${it.subscriptionLabel}")
                            }
                        }.orEmpty()
                        if (subtitle.isNotBlank()) {
                            Text(
                                text = subtitle,
                                color = tokens.secondaryText,
                                fontSize = 12.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                val playlist = openPlaylist
                if (playlist != null) {
                    HorizontalDivider(color = tokens.divider)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onImportPlaylist(playlist) },
                            enabled = playlist.tracks.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(containerColor = SpotifyGreen, contentColor = Color.Black),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Import to Aura", fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                        if (playlist.openUrl.isNotBlank()) {
                            OutlinedButton(
                                onClick = { SpotifyManager.openInSpotify(context, playlist.openUrl, "playlist") }
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Spotify", maxLines = 1)
                            }
                        }
                    }
                    HorizontalDivider(color = tokens.divider)
                    if (playlist.tracks.isEmpty()) {
                        EmptySpotifyState(
                            tokens = tokens,
                            icon = Icons.AutoMirrored.Rounded.QueueMusic,
                            message = if (playlist.tracksLoaded) {
                                "This playlist has no accessible tracks."
                            } else {
                                "No tracks were saved for this playlist."
                            }
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(vertical = 8.dp)
                        ) {
                            itemsIndexed(playlist.tracks, key = { index, track -> "${track.dedupeKey}_$index" }) { index, track ->
                                SpotifyTrackRow(
                                    index = index + 1,
                                    track = track,
                                    tokens = tokens,
                                    onOpenInSpotify = {
                                        SpotifyManager.openInSpotify(context, track.openUrl.ifBlank { track.uri }, "track")
                                    }
                                )
                            }
                        }
                    }
                } else {
                    ScrollableTabRow(
                        selectedTabIndex = selectedTab.ordinal,
                        containerColor = Color.Transparent,
                        contentColor = tokens.primaryText,
                        edgePadding = 12.dp,
                        divider = { HorizontalDivider(color = tokens.divider) }
                    ) {
                        SpotifyLibraryTab.entries.forEach { tab ->
                            val count = when (tab) {
                                SpotifyLibraryTab.PLAYLISTS -> state.library.playlists.size
                                SpotifyLibraryTab.LIKED -> state.library.likedSongs.size
                                SpotifyLibraryTab.ARTISTS -> state.library.followedArtists.size
                                SpotifyLibraryTab.RECENT -> state.library.recentlyPlayed.size
                            }
                            Tab(
                                selected = selectedTab == tab,
                                onClick = { selectedTab = tab },
                                text = {
                                    Text(
                                        text = if (count > 0) "${tab.label} ($count)" else tab.label,
                                        fontWeight = if (selectedTab == tab) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (selectedTab == tab) SpotifyGreen else tokens.secondaryText,
                                        maxLines = 1
                                    )
                                }
                            )
                        }
                    }

                    if (state.library.warnings.isNotEmpty()) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = tokens.accent.copy(alpha = 0.12f)
                        ) {
                            Text(
                                text = state.library.warnings.joinToString("\n"),
                                modifier = Modifier.padding(10.dp),
                                color = tokens.secondaryText,
                                fontSize = 12.sp
                            )
                        }
                    }

                    when (selectedTab) {
                        SpotifyLibraryTab.PLAYLISTS -> {
                            if (state.library.playlists.isEmpty()) {
                                EmptySpotifyState(
                                    tokens = tokens,
                                    icon = Icons.AutoMirrored.Rounded.QueueMusic,
                                    message = "No saved Spotify playlists."
                                )
                            } else {
                                LazyColumn(
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(vertical = 8.dp)
                                ) {
                                    items(state.library.playlists, key = { it.id }) { item ->
                                        SpotifyPlaylistRow(
                                            playlist = item,
                                            tokens = tokens,
                                            onClick = { openPlaylist = item },
                                            onImport = { onImportPlaylist(item) }
                                        )
                                    }
                                }
                            }
                        }
                        SpotifyLibraryTab.LIKED -> {
                            if (state.library.likedSongs.isEmpty()) {
                                EmptySpotifyState(
                                    tokens = tokens,
                                    icon = Icons.Rounded.Favorite,
                                    message = "No liked songs synced yet."
                                )
                            } else {
                                LazyColumn(
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(vertical = 8.dp)
                                ) {
                                    itemsIndexed(state.library.likedSongs, key = { index, track -> "${track.dedupeKey}_$index" }) { index, track ->
                                        SpotifyTrackRow(
                                            index = index + 1,
                                            track = track,
                                            tokens = tokens,
                                            onOpenInSpotify = {
                                                SpotifyManager.openInSpotify(context, track.openUrl.ifBlank { track.uri }, "track")
                                            }
                                        )
                                    }
                                }
                            }
                        }
                        SpotifyLibraryTab.ARTISTS -> {
                            if (state.library.followedArtists.isEmpty()) {
                                EmptySpotifyState(
                                    tokens = tokens,
                                    icon = Icons.Rounded.Person,
                                    message = "No followed artists synced yet."
                                )
                            } else {
                                LazyColumn(
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(vertical = 8.dp)
                                ) {
                                    items(state.library.followedArtists, key = { it.id }) { artist ->
                                        SpotifyArtistRow(
                                            artist = artist,
                                            tokens = tokens,
                                            onOpenInSpotify = {
                                                SpotifyManager.openInSpotify(context, artist.openUrl.ifBlank { artist.uri }, "artist")
                                            }
                                        )
                                    }
                                }
                            }
                        }
                        SpotifyLibraryTab.RECENT -> {
                            if (state.library.recentlyPlayed.isEmpty()) {
                                EmptySpotifyState(
                                    tokens = tokens,
                                    icon = Icons.Rounded.History,
                                    message = "Recently played tracks are empty or unavailable for this account."
                                )
                            } else {
                                LazyColumn(
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(vertical = 8.dp)
                                ) {
                                    itemsIndexed(state.library.recentlyPlayed, key = { index, track -> "${track.dedupeKey}_$index" }) { index, track ->
                                        SpotifyTrackRow(
                                            index = index + 1,
                                            track = track,
                                            tokens = tokens,
                                            onOpenInSpotify = {
                                                SpotifyManager.openInSpotify(context, track.openUrl.ifBlank { track.uri }, "track")
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = tokens.divider)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Playback opens in official Spotify app.",
                        color = tokens.tertiaryText,
                        fontSize = 11.5.sp,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onDismiss) {
                        Text("Close", color = tokens.primaryText)
                    }
                }
            }
        }
    }
}

@Composable
private fun SpotifyPlaylistRow(
    playlist: SpotifyPlaylist,
    tokens: ThemeTokens,
    onClick: () -> Unit,
    onImport: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (playlist.imageUrl.isNotBlank()) {
            AsyncImage(
                model = playlist.imageUrl,
                contentDescription = playlist.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp))
            )
        } else {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(SpotifyGreen.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Album, contentDescription = null, tint = SpotifyGreen)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = playlist.name,
                color = tokens.primaryText,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val count = if (playlist.tracks.isNotEmpty()) playlist.tracks.size else playlist.trackCount
            Text(
                text = buildString {
                    append("$count tracks")
                    if (playlist.ownerName.isNotBlank()) append(" · ${playlist.ownerName}")
                },
                color = tokens.secondaryText,
                fontSize = 12.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (playlist.tracks.isNotEmpty()) {
            IconButton(onClick = onImport) {
                Icon(
                    Icons.Rounded.Download,
                    contentDescription = "Import ${playlist.name} to Aura",
                    tint = SpotifyGreen
                )
            }
        }
    }
}

@Composable
private fun SpotifyTrackRow(
    index: Int,
    track: SpotifyTrack,
    tokens: ThemeTokens,
    onOpenInSpotify: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = track.openUrl.isNotBlank() || track.uri.isNotBlank(), onClick = onOpenInSpotify)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = index.toString(),
            color = tokens.tertiaryText,
            fontSize = 12.sp,
            modifier = Modifier.width(24.dp)
        )
        if (track.imageUrl.isNotBlank()) {
            AsyncImage(
                model = track.imageUrl,
                contentDescription = track.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(6.dp))
            )
        } else {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(tokens.divider),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = tokens.secondaryText, modifier = Modifier.size(18.dp))
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.name,
                color = if (track.isPlayable) tokens.primaryText else tokens.secondaryText,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val meta = buildString {
                append(track.artistText)
                if (track.durationSeconds > 0) {
                    val m = track.durationSeconds / 60
                    val s = track.durationSeconds % 60
                    append(" · $m:${s.toString().padStart(2, '0')}")
                }
                if (track.isLocal) append(" · Local")
                else if (!track.isPlayable) append(" · Unavailable")
            }
            Text(
                text = meta,
                color = tokens.secondaryText,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (track.openUrl.isNotBlank() || track.uri.isNotBlank()) {
            IconButton(onClick = onOpenInSpotify) {
                Icon(
                    Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = "Open in Spotify",
                    tint = SpotifyGreen,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun SpotifyArtistRow(
    artist: SpotifyArtist,
    tokens: ThemeTokens,
    onOpenInSpotify: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = artist.openUrl.isNotBlank() || artist.uri.isNotBlank(), onClick = onOpenInSpotify)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (artist.imageUrl.isNotBlank()) {
            AsyncImage(
                model = artist.imageUrl,
                contentDescription = artist.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(44.dp).clip(CircleShape)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(SpotifyGreen.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Person, contentDescription = null, tint = SpotifyGreen)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = artist.name,
                color = tokens.primaryText,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val subtitle = buildString {
                if (artist.genres.isNotEmpty()) append(artist.genres.take(2).joinToString(" · "))
                if (artist.followers > 0) {
                    if (isNotEmpty()) append(" · ")
                    append("${artist.followers} followers")
                }
            }
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    color = tokens.secondaryText,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (artist.openUrl.isNotBlank() || artist.uri.isNotBlank()) {
            IconButton(onClick = onOpenInSpotify) {
                Icon(
                    Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = "Open artist in Spotify",
                    tint = SpotifyGreen,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun EmptySpotifyState(
    tokens: ThemeTokens,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    message: String
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(icon, contentDescription = null, tint = tokens.tertiaryText, modifier = Modifier.size(36.dp))
            Text(message, color = tokens.secondaryText, fontSize = 13.5.sp)
        }
    }
}
