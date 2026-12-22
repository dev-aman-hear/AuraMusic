package com.aman.auramusic.ui.applemusic.levyra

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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aman.auramusic.online.model.OnlinePlaylist
import com.aman.auramusic.online.model.OnlineSong
import com.aman.auramusic.ui.applemusic.ArtworkSmartCache
import com.aman.auramusic.ui.applemusic.atelier.AtelierLibraryRackBar
import com.aman.auramusic.ui.applemusic.atelier.AtelierSectionLabel
import com.aman.auramusic.ui.applemusic.atelier.atelierPanelSegment
import com.aman.auramusic.ui.theme.engine.ThemePreset
import com.aman.auramusic.ui.theme.engine.ThemeProvider

private data class LevyraLibraryCategory(
    val label: String,
    val icon: ImageVector
)

@Composable
fun LevyraLibraryTab(
    contentPadding: PaddingValues,
    onPlaylistClick: (title: String, subtitle: String) -> Unit,
    onCategoryClick: (String) -> Unit = {},
    likedSongs: List<OnlineSong> = emptyList(),
    onOpenLikedSongs: () -> Unit = {},
    recentlyAddedItems: List<Pair<String, String>> = emptyList(),
    onRemoveRecentlyAdded: (Pair<String, String>) -> Unit = {},
    recommendedItems: List<OnlinePlaylist> = emptyList(),
    onAddRecommended: (OnlinePlaylist) -> Unit = {},
    onImportSmartLink: (url: String, customTitle: String) -> Unit = { _, _ -> },
    onProfileClick: () -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier
) {
    val tokens = ThemeProvider.tokens
    val preset = tokens.preset
    val isAtelier = preset == ThemePreset.AURA_DEFAULT
    val isApple = preset == ThemePreset.APPLE_MUSIC
    val isSpotify = preset == ThemePreset.SPOTIFY
    val isYtm = preset == ThemePreset.YOUTUBE_MUSIC

    val corner: Dp = when {
        isAtelier -> 3.dp
        isSpotify -> 4.dp
        isYtm -> 2.dp
        else -> 10.dp
    }

    val categories = remember {
        listOf(
            LevyraLibraryCategory("Playlists", Icons.AutoMirrored.Rounded.QueueMusic),
            LevyraLibraryCategory("Artists", Icons.Rounded.Person),
            LevyraLibraryCategory("Albums", Icons.Rounded.Album),
            LevyraLibraryCategory("Songs", Icons.Rounded.MusicNote),
            LevyraLibraryCategory("Downloaded", Icons.Rounded.DownloadDone)
        )
    }

    var isEditing by remember { mutableStateOf(false) }
    var sortAZ by remember { mutableStateOf(false) }
    var isListLayout by remember(preset) { mutableStateOf(isSpotify || isYtm) }
    var showImportDialog by remember { mutableStateOf(false) }
    var importUrl by remember { mutableStateOf("") }
    var importTitle by remember { mutableStateOf("") }

    val sortedItems = remember(recentlyAddedItems, sortAZ) {
        if (sortAZ) recentlyAddedItems.sortedBy { it.first.lowercase() } else recentlyAddedItems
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
                            colors = listOf(tokens.accent.copy(alpha = 0.14f), Color.Transparent)
                        )
                    )
            )
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(top = 12.dp, bottom = contentPadding.calculateBottomPadding()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Theme-Specific Header
            item(key = "lib-header") {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            if (isAtelier) {
                                AtelierSectionLabel(text = "ATELIER · COLLECTION")
                            }
                            Text(
                                text = if (isSpotify) "Your Library" else "Library",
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
                                letterSpacing = (-0.6).sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (recentlyAddedItems.isNotEmpty() && isApple) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(tokens.elevatedSurface)
                                        .border(0.7.dp, tokens.cardBorder, CircleShape)
                                        .clickable { isEditing = !isEditing }
                                        .padding(horizontal = 12.dp, vertical = 7.dp)
                                ) {
                                    Text(
                                        text = if (isEditing) "Done" else "Edit",
                                        color = tokens.accent,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            LevyraIconCircleButton(
                                icon = Icons.Rounded.Add,
                                contentDescription = "Import playlist or album link",
                                onClick = { showImportDialog = true },
                                size = 36.dp,
                                iconSize = 20.dp
                            )
                            LevyraIconCircleButton(
                                icon = Icons.Rounded.Person,
                                contentDescription = "Profile",
                                onClick = onProfileClick,
                                size = 36.dp,
                                iconSize = 19.dp
                            )
                        }
                    }

                    // Atelier Hardware Record Rack
                    if (isAtelier) {
                        AtelierLibraryRackBar(
                            slots = listOf(
                                "Liked" to likedSongs.size,
                                "Added" to recentlyAddedItems.size,
                                "Picks" to recommendedItems.size
                            ),
                            onSlotClick = { slot ->
                                when (slot) {
                                    "Liked" -> onOpenLikedSongs()
                                    "Added" -> onCategoryClick("Playlists")
                                    else -> onCategoryClick("Albums")
                                }
                            }
                        )
                    }
                }
            }

            // 2. Category Chips (Spotify, YTM, Atelier)
            if (!isApple) {
                item(key = "lib-chips") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(categories) { category ->
                            LevyraPillChip(
                                label = category.label,
                                selected = false,
                                onClick = { onCategoryClick(category.label) }
                            )
                        }
                    }
                }
            }

            // 3. Apple Music Clean Minimal Vermilion Link Rows
            if (isApple) {
                item(key = "lib-apple-links") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                    ) {
                        categories.forEach { category ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onCategoryClick(category.label) }
                                    .padding(vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = category.icon,
                                    contentDescription = null,
                                    tint = tokens.accent,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = category.label,
                                    color = tokens.accent,
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.Normal,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = tokens.tertiaryText,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            HorizontalDivider(color = tokens.divider, thickness = 0.5.dp)
                        }
                    }
                }
            }

            // 4. Pinned Liked Songs / Liked Music Entry (bound per theme)
            item(key = "lib-liked") {
                val likedGradient = when (preset) {
                    ThemePreset.SPOTIFY -> listOf(Color(0xFF450AF5), Color(0xFFC4EFD9))
                    ThemePreset.YOUTUBE_MUSIC -> listOf(Color(0xFF7C4DFF), Color(0xFFFF2E93))
                    ThemePreset.AURA_DEFAULT -> listOf(tokens.accent, tokens.accentSecondary)
                    ThemePreset.APPLE_MUSIC -> listOf(Color(0xFFFA2D48), Color(0xFFFF6B81))
                }
                val likedTitle = if (isYtm) "Liked Music" else "Liked Songs"
                val likedIcon = if (isYtm) Icons.Rounded.ThumbUp else Icons.Rounded.Favorite

                val rowMod = if (isAtelier && tokens.isDark) {
                    Modifier
                        .padding(horizontal = 20.dp)
                        .fillMaxWidth()
                        .atelierPanelSegment(top = true, bottom = true)
                        .clickable { onOpenLikedSongs() }
                        .padding(14.dp)
                } else {
                    Modifier
                        .padding(horizontal = 20.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(if (isSpotify) 8.dp else 14.dp))
                        .background(if (isSpotify || isYtm) Color.Transparent else tokens.cardBackground)
                        .then(
                            if (!isSpotify && !isYtm) Modifier.border(0.7.dp, tokens.cardBorder, RoundedCornerShape(14.dp))
                            else Modifier
                        )
                        .clickable { onOpenLikedSongs() }
                        .padding(vertical = if (isSpotify || isYtm) 6.dp else 12.dp, horizontal = if (isSpotify || isYtm) 0.dp else 14.dp)
                }

                Row(modifier = rowMod, verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(corner))
                            .background(Brush.linearGradient(likedGradient)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = likedIcon,
                            contentDescription = likedTitle,
                            tint = Color.White,
                            modifier = Modifier.size(25.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isAtelier) likedTitle.uppercase() else likedTitle,
                            color = tokens.primaryText,
                            fontSize = if (isAtelier) 13.5.sp else 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = if (isAtelier) 1.2.sp else 0.sp
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (isSpotify) {
                                Icon(
                                    imageVector = Icons.Rounded.PushPin,
                                    contentDescription = null,
                                    tint = tokens.accent,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                            Text(
                                text = "Playlist • ${likedSongs.size} songs",
                                color = tokens.secondaryText,
                                fontSize = 12.5.sp
                            )
                        }
                    }
                    if (!isSpotify) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = tokens.tertiaryText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // 5. Sort & Layout Bar + Saved Items
            item(key = "lib-recent-header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isAtelier) {
                        AtelierSectionLabel(text = if (sortAZ) "COLLECTION · A–Z" else "RECENTLY ADDED")
                    } else {
                        Text(
                            text = if (sortAZ) "Alphabetical" else if (isYtm) "Recent activity" else "Recently Added",
                            color = tokens.primaryText,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(if (isAtelier) 4.dp else 16.dp))
                                .background(tokens.elevatedSurface)
                                .clickable { sortAZ = !sortAZ }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = if (sortAZ) "A–Z" else "Recent",
                                color = tokens.primaryText,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (recentlyAddedItems.isNotEmpty() && !isApple) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(if (isAtelier) 4.dp else 16.dp))
                                    .background(if (isEditing) tokens.accent.copy(alpha = 0.2f) else tokens.elevatedSurface)
                                    .clickable { isEditing = !isEditing }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = if (isEditing) "Done" else "Edit",
                                    color = if (isEditing) tokens.accent else tokens.primaryText,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        LevyraIconCircleButton(
                            icon = if (isListLayout) Icons.Rounded.GridView else Icons.AutoMirrored.Rounded.ViewList,
                            contentDescription = "Toggle layout",
                            onClick = { isListLayout = !isListLayout },
                            size = 32.dp,
                            iconSize = 17.dp,
                            showSurface = false
                        )
                    }
                }
            }

            if (sortedItems.isEmpty()) {
                item(key = "lib-empty") {
                    Text(
                        text = "No saved playlists or albums yet. Tap + to import a link or pick from recommendations below.",
                        color = tokens.secondaryText,
                        fontSize = 13.5.sp,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
            } else if (isListLayout) {
                items(sortedItems, key = { "lib_row_${it.first}_${it.second}" }) { itemPair ->
                    val (title, subtitle) = itemPair
                    val artUrl = ArtworkSmartCache.get("playlist:$title") ?: ArtworkSmartCache.get(title)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPlaylistClick(title, subtitle) }
                            .padding(horizontal = 20.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LevyraArtworkImage(
                            artworkUrl = artUrl,
                            contentDescription = title,
                            shape = RoundedCornerShape(corner),
                            showBorder = isAtelier,
                            modifier = Modifier.size(54.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                color = tokens.primaryText,
                                fontSize = 15.sp,
                                fontWeight = if (isAtelier) FontWeight.Medium else FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = subtitle,
                                color = tokens.secondaryText,
                                fontSize = 12.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isEditing) {
                            LevyraIconCircleButton(
                                icon = Icons.Rounded.Close,
                                contentDescription = "Remove",
                                onClick = { onRemoveRecentlyAdded(itemPair) },
                                size = 32.dp,
                                iconSize = 17.dp,
                                tint = tokens.accent
                            )
                        }
                    }
                }
            } else {
                items(sortedItems.chunked(2)) { pair ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        pair.forEach { itemPair ->
                            val (title, subtitle) = itemPair
                            val artUrl = ArtworkSmartCache.get("playlist:$title") ?: ArtworkSmartCache.get(title)
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onPlaylistClick(title, subtitle) }
                            ) {
                                Box(modifier = Modifier.fillMaxWidth().aspectRatio(1f)) {
                                    LevyraArtworkImage(
                                        artworkUrl = artUrl,
                                        contentDescription = title,
                                        shape = RoundedCornerShape(corner),
                                        showBorder = isAtelier,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    if (isEditing) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(8.dp)
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.72f))
                                                .clickable { onRemoveRecentlyAdded(itemPair) },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Remove",
                                                tint = Color.White,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = title,
                                    color = tokens.primaryText,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = subtitle,
                                    color = tokens.secondaryText,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }

            // 6. Recommended for Your Library
            if (recommendedItems.isNotEmpty()) {
                item(key = "lib-rec-header") {
                    LevyraSectionHeading(
                        title = "Recommended for You",
                        eyebrow = if (isAtelier) "Curated" else null
                    )
                }
                item(key = "lib-rec-row") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(recommendedItems.take(10), key = { it.id }) { rec ->
                            Column(
                                modifier = Modifier
                                    .width(148.dp)
                                    .clickable { onPlaylistClick(rec.title, rec.subtitle) }
                            ) {
                                Box(modifier = Modifier.size(148.dp)) {
                                    LevyraArtworkImage(
                                        artworkUrl = rec.artworkUrl.ifBlank { null },
                                        contentDescription = rec.title,
                                        shape = RoundedCornerShape(corner),
                                        showBorder = isAtelier,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(8.dp)
                                            .clip(RoundedCornerShape(if (isAtelier) 4.dp else 14.dp))
                                            .background(tokens.accent)
                                            .clickable { onAddRecommended(rec) }
                                            .padding(horizontal = 10.dp, vertical = 5.dp)
                                    ) {
                                        Text(
                                            text = if (isAtelier) "+ ADD" else "+ Add",
                                            color = tokens.onAccent,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = if (isAtelier) 1.sp else 0.sp
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = rec.title,
                                    color = tokens.primaryText,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = rec.subtitle.ifBlank { "Recommended" },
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
        }
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            containerColor = tokens.dialogBackground,
            titleContentColor = tokens.primaryText,
            textContentColor = tokens.secondaryText,
            title = { Text("Import Playlist or Album") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Paste a public Spotify playlist link or a YouTube Music playlist or album URL.",
                        fontSize = 13.sp
                    )
                    OutlinedTextField(
                        value = importUrl,
                        onValueChange = { importUrl = it },
                        label = { Text("URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = importTitle,
                        onValueChange = { importTitle = it },
                        label = { Text("Custom title (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (importUrl.isNotBlank()) {
                            onImportSmartLink(importUrl.trim(), importTitle.trim())
                            importUrl = ""
                            importTitle = ""
                            showImportDialog = false
                        }
                    }
                ) {
                    Text("Import", color = tokens.accent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) {
                    Text("Cancel", color = tokens.secondaryText)
                }
            }
        )
    }
}
