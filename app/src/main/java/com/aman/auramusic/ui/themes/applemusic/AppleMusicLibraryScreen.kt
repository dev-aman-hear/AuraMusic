package com.aman.auramusic.ui.themes.applemusic

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.*
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aman.auramusic.online.model.OnlinePlaylist
import com.aman.auramusic.online.model.OnlineSong
import com.aman.auramusic.ui.applemusic.ArtworkSmartCache

private data class AppleLibraryCategory(val label: String, val icon: ImageVector)

@Composable
fun AppleMusicLibraryScreen(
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
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val categories = remember {
        listOf(
            AppleLibraryCategory("Playlists", Icons.AutoMirrored.Rounded.QueueMusic),
            AppleLibraryCategory("Artists", Icons.Rounded.Person),
            AppleLibraryCategory("Albums", Icons.Rounded.Album),
            AppleLibraryCategory("Songs", Icons.Rounded.MusicNote),
            AppleLibraryCategory("Local Songs", Icons.Rounded.PhoneAndroid),
            AppleLibraryCategory("FLAC", Icons.Rounded.GraphicEq),
            AppleLibraryCategory("Downloaded", Icons.Rounded.DownloadDone),
            AppleLibraryCategory("Cached Audio", Icons.Rounded.Storage),
            AppleLibraryCategory("Recently Liked", Icons.Rounded.Favorite),
            AppleLibraryCategory("Most Played", Icons.Rounded.BarChart),
            AppleLibraryCategory("Top Artists", Icons.Rounded.Stars),
            AppleLibraryCategory("History", Icons.Rounded.History)
        )
    }

    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("aura_library_display",android.content.Context.MODE_PRIVATE) }
    var pins by remember { mutableStateOf(prefs.getStringSet("pins",emptySet()).orEmpty().toSet()) }
    var hidden by remember { mutableStateOf(prefs.getStringSet("hidden",emptySet()).orEmpty().toSet()) }
    val pinned = recentlyAddedItems.filter { it.first in pins }
    val recent = recentlyAddedItems.filterNot { it.first in pins }.take(12)
    var isEditing by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var importUrl by remember { mutableStateOf("") }
    var importTitle by remember { mutableStateOf("") }

    val auraTokens = com.aman.auramusic.ui.theme.auratokens.AuraTheme.tokens
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(auraTokens.background)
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
            item(key = "am-lib-title") {
                AppleMusicLargeTitle(
                    title = "Library",
                    moreLabel = "Settings",
                    onMore = onProfileClick,
                    trailingAction = {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (categories.isNotEmpty()) {
                                Text(
                                    text = if (isEditing) "Done" else "Edit",
                                    color = auraTokens.activeTabAccent,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Normal,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(auraTokens.thumbnailCornerRadius))
                                        .clickable { isEditing = !isEditing }
                                        .padding(horizontal = 8.dp, vertical = 6.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(auraTokens.elevatedSurface)
                                    .border(auraTokens.cardBorderWidth, auraTokens.cardBorder, CircleShape)
                                    .clickable { showImportDialog = true },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Import link",
                                    tint = AppleMusicDesign.accent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                )
            }

            item(key = "am-lib-links") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AppleMusicDesign.gutter)
                ) {
                    categories.filter { isEditing || it.label !in hidden }.forEach { category ->
                        AppleMusicLinkRow(
                            label = if (isEditing) (if (category.label in hidden) "Show " else "Hide ") + category.label else category.label,
                            icon = category.icon,
                            onClick = {
                                if (!isEditing) onCategoryClick(category.label) else {
                                    hidden = if (category.label in hidden) hidden - category.label else hidden + category.label
                                    prefs.edit().putStringSet("hidden",hidden).apply()
                                }
                            }
                        )
                    }
                }
            }

            item(key = "am-lib-liked") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AppleMusicDesign.gutter)
                        .clickable { onOpenLikedSongs() }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(AppleMusicDesign.cornerM))
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(0xFFFA233B), Color(0xFFFF6B81))
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Favorite,
                                contentDescription = "Liked Songs",
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "Liked Songs",
                                color = AppleMusicDesign.label,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Playlist · ${likedSongs.size} songs",
                                color = AppleMusicDesign.secondaryLabel,
                                fontSize = 13.sp
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForwardIos,
                            contentDescription = null,
                            tint = AppleMusicDesign.tertiaryLabel,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    HorizontalDivider(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(start = 70.dp),
                        thickness = 0.5.dp,
                        color = AppleMusicDesign.separator
                    )
                }
            }

            listOf("Pinned" to pinned,"Recently Added" to recent).forEach { (section, entries) ->
            if (entries.isNotEmpty() || (recentlyAddedItems.isEmpty() && section == "Recently Added")) {
            item(key = "am-lib-title-$section") {
                Text(
                    text = section,
                    color = AppleMusicDesign.label,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.3).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(
                        start = AppleMusicDesign.gutter,
                        end = AppleMusicDesign.gutter,
                        top = 4.dp
                    )
                )
            }

            if (recentlyAddedItems.isEmpty()) {
                item(key = "am-lib-empty") {
                    Text(
                        text = "No saved playlists or albums yet. Tap + to import a link or add from below.",
                        color = AppleMusicDesign.secondaryLabel,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(horizontal = AppleMusicDesign.gutter)
                    )
                }
            } else {
                items(
                    items = entries.chunked(if (section == "Pinned") 3 else 2),
                    key = { pair -> section + pair.first().first }
                ) { row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = AppleMusicDesign.gutter),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        row.forEach { itemPair ->
                            val (title, subtitle) = itemPair
                            val artUrl = ArtworkSmartCache.get("playlist:$title") ?: ArtworkSmartCache.get(title)
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onPlaylistClick(title, subtitle) },
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f)
                                ) {
                                    AppleMusicArtworkFrame(
                                        artworkUrl = artUrl,
                                        contentDescription = title,
                                        shape = RoundedCornerShape(AppleMusicDesign.cornerM),
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    if (isEditing) {
                                        Box(Modifier.align(Alignment.TopStart).padding(6.dp).size(36.dp)
                                            .clip(CircleShape).background(AppleMusicDesign.accent)
                                            .clickable {
                                                pins = if (title in pins) pins-title else pins+title
                                                prefs.edit().putStringSet("pins",pins).apply()
                                            }, contentAlignment = Alignment.Center) {
                                            Icon(if (title in pins) Icons.Rounded.Remove else Icons.Rounded.PushPin,
                                                if (title in pins) "Unpin" else "Pin",tint=Color.White,modifier=Modifier.size(18.dp))
                                        }
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(8.dp)
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(AppleMusicDesign.accent)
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
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = title,
                                    color = AppleMusicDesign.label,
                                    fontSize = 13.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = subtitle,
                                    color = AppleMusicDesign.secondaryLabel,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        repeat((if (section == "Pinned") 3 else 2) - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }

            }
            }
            if (recommendedItems.isNotEmpty()) {
                item(key = "am-lib-rec") {
                    Column {
                        AppleMusicSectionHeader(title = "Recommended for You")
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = AppleMusicDesign.gutter),
                            horizontalArrangement = Arrangement.spacedBy(AppleMusicDesign.itemGap)
                        ) {
                            items(recommendedItems.take(10), key = { it.id }) { rec ->
                                Column(
                                    modifier = Modifier
                                        .width(152.dp)
                                        .clickable { onPlaylistClick(rec.title, rec.subtitle) }
                                ) {
                                    Box(modifier = Modifier.size(152.dp)) {
                                        AppleMusicArtworkFrame(
                                            artworkUrl = rec.artworkUrl.ifBlank { null },
                                            contentDescription = rec.title,
                                            shape = RoundedCornerShape(AppleMusicDesign.cornerL),
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(8.dp)
                                                .clip(CircleShape)
                                                .background(AppleMusicDesign.accent)
                                                .clickable { onAddRecommended(rec) }
                                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                        ) {
                                            Text(
                                                text = "+ Add",
                                                color = Color.White,
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(5.dp))
                                    Text(
                                        text = rec.title,
                                        color = AppleMusicDesign.label,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = rec.subtitle.ifBlank { "Recommended" },
                                        color = AppleMusicDesign.secondaryLabel,
                                        fontSize = 13.sp,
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
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            containerColor = AppleMusicDesign.groupedBackground,
            titleContentColor = AppleMusicDesign.label,
            textContentColor = AppleMusicDesign.secondaryLabel,
            title = { Text("Import Playlist or Album") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Paste a public Spotify playlist link or a YouTube Music playlist or album URL.",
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
                    Text("Import", color = AppleMusicDesign.accent, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) {
                    Text("Cancel", color = AppleMusicDesign.secondaryLabel)
                }
            }
        )
    }
}
