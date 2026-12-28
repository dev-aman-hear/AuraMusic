package com.aman.auramusic.ui.applemusic

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.aman.auramusic.online.model.OnlineSong
import com.aman.auramusic.ui.theme.engine.ThemeProvider
import com.aman.auramusic.ui.theme.engine.glassBackdropSource
import com.aman.auramusic.ui.theme.engine.rememberGlassBackdropState
import kotlinx.coroutines.launch

internal fun audioFolder(path: String): String =
    path.substringBeforeLast('/', "").ifBlank { "Unknown folder" }

internal fun filteredFolders(folders: Map<String, Int>, query: String) =
    folders.keys.filter { it.contains(query.trim(), ignoreCase = true) }

@Composable
internal fun FolderPicker(folders: Map<String, Int>, padding: PaddingValues, scan: () -> Unit) {
    val studio = LocalPlayerStudio.current
    val t = ThemeProvider.tokens
    var query by rememberSaveable { mutableStateOf("") }
    val paths = remember(folders, query) { filteredFolders(folders, query) }
    val visible = paths.count { it !in studio.hidden }
    Column(Modifier.fillMaxSize().imePadding().padding(horizontal = 16.dp)) {
        OutlinedTextField(query, { query = it }, singleLine = true,
            placeholder = { Text("Find an audio folder") }, modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp), textStyle = androidx.compose.ui.text.TextStyle(color = t.primaryText))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("$visible of ${paths.size} visible", Modifier.weight(1f), color = t.secondaryText, fontSize = 13.sp)
            TextButton({ studio.hide(studio.hidden - paths.toSet()) }) { Text("Show all", color = t.accent) }
            TextButton({ studio.hide(studio.hidden + paths) }) { Text("Hide all", color = t.accent) }
        }
        androidx.compose.foundation.lazy.LazyColumn(contentPadding = PaddingValues(bottom = padding.calculateBottomPadding() + 36.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Text("Choose which folders appear in your library. Files stay on your device. Show all and Hide all apply to the matching folders.",
                    color = t.secondaryText, fontSize = 13.sp)
            }
            items(paths.size, key = { paths[it] }) { index ->
                val path = paths[index]
                val checked = path !in studio.hidden
                val toggle: () -> Unit = { studio.hide(if (checked) studio.hidden + path else studio.hidden - path) }
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(t.cardBackground)
                    .clickable { toggle() }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Folder, null, tint = if (checked) t.accent else t.tertiaryText)
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(path.substringAfterLast('/'), fontWeight = FontWeight.SemiBold, color = t.primaryText)
                        Text("${folders[path]} tracks · $path", fontSize = 12.sp, color = t.secondaryText)
                    }
                    Switch(checked, { toggle() }, colors = SwitchDefaults.colors(checkedTrackColor = t.accent))
                }
            }
            if (paths.isEmpty()) item { Text(if (folders.isEmpty()) "No indexed audio found. Check music permissions." else "No matching folders.", color = t.secondaryText) }
            item { TextButton(scan) { Text("Scan device again", color = t.accent) } }
        }
    }
}

@Composable
private fun AuraMusicHeaderCircle(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    isDark: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(androidx.compose.foundation.shape.CircleShape)
            .background(if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.06f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription, tint = tint, modifier = Modifier.size(19.dp))
    }
}

@Composable
internal fun LocalCollection(
    tab: AppleMusicTab,
    songs: List<OnlineSong>,
    currentId: String?,
    padding: PaddingValues,
    folderMap: Map<String, String> = emptyMap(),
    heading: String? = null,
    back: (() -> Unit)? = null,
    downloads: (() -> Unit)? = null,
    access: DeviceAccess? = null,
    onRemovePin: (() -> Unit)? = null,
    reviewFolders: () -> Unit = {},
    onPlayNext: ((OnlineSong) -> Unit)? = null,
    onAddToQueue: ((OnlineSong) -> Unit)? = null,
    settings: () -> Unit,
    reload: () -> Unit,
    play: (OnlineSong, List<OnlineSong>) -> Unit
) {
    val t = ThemeProvider.tokens
    val studio = LocalPlayerStudio.current
    val localBackdrop = rememberGlassBackdropState()
    var query by rememberSaveable(tab) { mutableStateOf("") }
    var group by rememberSaveable(tab) { mutableStateOf<String?>(null) }
    var mode by rememberSaveable(tab) { mutableStateOf(if (tab == AppleMusicTab.NEW) "Albums" else "Songs") }
    var flacOnly by rememberSaveable(tab) { mutableStateOf(false) }
    var menuSong by remember { mutableStateOf<OnlineSong?>(null) }
    val search = tab == AppleMusicTab.SEARCH
    var finding by rememberSaveable(tab, heading) { mutableStateOf(false) }
    val order = studio.get("librarySort")
    val reversed = studio.flag("libraryReverse")
    var sorting by remember { mutableStateOf(false) }
    val labels = listOf("Original order", "Title", "Artist", "Album", "Duration")
    fun folder(song: OnlineSong) = folderMap[song.id] ?: "Aura downloads"
    val grid = studio.flag("grid", true)
    androidx.activity.compose.BackHandler(group != null) { group = null }
    val filteredSource = remember(songs, flacOnly) {
        if (flacOnly) songs.filter { it.format.equals("flac", ignoreCase = true) } else songs
    }
    val buckets = remember(filteredSource, mode, folderMap) {
        when (mode) {
            "Folders" -> filteredSource.groupBy { folder(it) }
            "Albums" -> filteredSource.groupBy { it.album.ifBlank { "Unknown album" } }
            "Artists" -> filteredSource.groupBy { it.artist.ifBlank { "Unknown artist" } }
            else -> emptyMap()
        }
    }
    val browsing = mode != "Songs" && group == null
    val groups = if (browsing) remember(buckets) { orderedLibraryGroups(buckets) } else emptyList()
    val rows = remember(filteredSource, buckets, group, query, browsing, order, reversed, mode, folderMap) {
        val term = query.trim()
        fun matches(song: OnlineSong) = term.isEmpty() || song.matchesLibraryQuery(term, folder(song))
        val matchingRows = if (browsing) {
            matchingLibraryGroups(groups, ::matches)
        } else {
            val source = group?.let { buckets[it].orEmpty() } ?: filteredSource
            if (term.isEmpty()) source else source.filter(::matches)
        }
        sortLibrarySongs(matchingRows, order, reversed)
    }
    val totalMinutes = remember(songs) { (songs.sumOf { it.durationSeconds } / 60L).toInt() }
    val albumCount = remember(songs) { songs.mapTo(HashSet()) { it.album.ifBlank { "Unknown album" } }.size }
    val artistCount = remember(songs) { songs.mapTo(HashSet()) { it.artist.ifBlank { "Unknown artist" } }.size }
    val flacCount = remember(songs) { songs.count { it.format.equals("flac", ignoreCase = true) } }
    val quickPlay = remember(songs) { songs.take(10) }
    val displayTitle = group?.substringAfterLast('/')
        ?: heading
        ?: if (search) "Search Offline" else if (tab == AppleMusicTab.HOME) "Offline" else mode
    val subtitleText = if (browsing) {
        "${rows.size} ${mode.lowercase()}"
    } else {
        buildList {
            if (flacOnly) add("FLAC")
            add("${rows.size} ${if (rows.size == 1) "track" else "tracks"}")
            if (group == null && !search && albumCount > 0 && !flacOnly) add("$albumCount albums")
            if (totalMinutes > 0 && query.isBlank() && group == null && !flacOnly) add("$totalMinutes min")
        }.joinToString(" · ")
    }

    Box(Modifier.fillMaxSize()) {
    Column(
        Modifier
            .fillMaxSize()
            .glassBackdropSource(localBackdrop)
            .background(t.background)
            .statusBarsPadding()
            .imePadding()
    ) {
        // AuraMusic-style large header with soft circular utility controls
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 10.dp, bottom = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (group != null) {
                    AuraMusicHeaderCircle(Icons.AutoMirrored.Rounded.ArrowBack, "Back", t.primaryText, t.isDark) { group = null }
                } else if (back != null) {
                    AuraMusicHeaderCircle(Icons.AutoMirrored.Rounded.ArrowBack, "Back", t.primaryText, t.isDark, back)
                }
                Text(
                    text = displayTitle,
                    modifier = Modifier.weight(1f),
                    color = t.primaryText,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (group != null || back != null) 24.sp else 32.sp,
                    letterSpacing = (-0.5).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                AuraMusicHeaderCircle(
                    icon = if (grid) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                    contentDescription = "Change layout",
                    tint = t.primaryText,
                    isDark = t.isDark
                ) { studio.setFlag("grid", !grid) }
                if (!search) {
                    AuraMusicHeaderCircle(
                        icon = if (finding) Icons.Rounded.Close else Icons.Rounded.Search,
                        contentDescription = "Search",
                        tint = if (finding) t.accent else t.primaryText,
                        isDark = t.isDark
                    ) { finding = !finding; if (!finding) query = "" }
                }
                AuraMusicHeaderCircle(
                    icon = Icons.AutoMirrored.Rounded.Sort,
                    contentDescription = "Sort",
                    tint = t.primaryText,
                    isDark = t.isDark
                ) { sorting = true }
                AuraMusicHeaderCircle(
                    icon = Icons.Rounded.Settings,
                    contentDescription = "Settings",
                    tint = t.primaryText,
                    isDark = t.isDark,
                    onClick = settings
                )
            }
            Text(
                text = subtitleText,
                color = t.secondaryText,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium
            )
        }

        if (onRemovePin != null) {
            TextButton(onClick = onRemovePin) { Text("Remove folder shortcut", color = t.accent) }
        } else if (access != null && mode == "Folders" && group != null && group in buckets) {
            val path = group
            val pinned = studio.pinnedFolder == path
            TextButton(onClick = { studio.pinFolder(if (pinned) null else path) }) {
                Icon(Icons.Rounded.PushPin, null, tint = t.accent)
                Text(if (pinned) "Unpin folder" else if (studio.pinnedFolder == null) "Pin folder to Library" else "Replace pinned folder", color = t.accent)
            }
        }
        // AuraMusic-style pill search bar (no heavy outline)
        if (search || finding) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(t.cardBackground)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Search, null, tint = t.secondaryText, modifier = Modifier.size(18.dp))
                androidx.compose.foundation.text.BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(color = t.primaryText, fontSize = 15.sp),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(t.accent),
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner ->
                        if (query.isEmpty()) Text("Songs, artists, albums or folders", color = t.tertiaryText, fontSize = 15.sp)
                        inner()
                    }
                )
                if (query.isNotEmpty()) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Clear",
                        tint = t.secondaryText,
                        modifier = Modifier.size(18.dp).clickable { query = "" }
                    )
                }
            }
        }

        key(tab, group, mode, grid, query, order, reversed, flacOnly) {
            LazyVerticalGrid(
                columns = if (grid) GridCells.Adaptive(154.dp) else GridCells.Fixed(1),
                horizontalArrangement = Arrangement.spacedBy(if (grid) 14.dp else 0.dp),
                verticalArrangement = Arrangement.spacedBy(if (grid) 16.dp else 0.dp),
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = 8.dp,
                    bottom = padding.calculateBottomPadding() + 36.dp
                )
            ) {
                // Category pill rail
                if (!search && group == null) item(span = { GridItemSpan(maxLineSpan) }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(bottom = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (downloads != null) {
                            Row(
                                modifier = Modifier
                                    .clip(androidx.compose.foundation.shape.CircleShape)
                                    .background(t.accent.copy(alpha = 0.14f))
                                    .clickable(onClick = downloads)
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.DownloadDone, null, tint = t.accent, modifier = Modifier.size(16.dp))
                                Text("Downloads", color = t.accent, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        (listOf("Songs", "Albums", "Artists") + if (folderMap.isNotEmpty()) listOf("Folders") else emptyList()).forEach { choice ->
                            val selected = mode == choice && !flacOnly
                            Box(
                                modifier = Modifier
                                    .clip(androidx.compose.foundation.shape.CircleShape)
                                    .background(if (selected) t.accent else t.cardBackground)
                                    .clickable { flacOnly = false; mode = choice }
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = choice,
                                    color = if (selected) t.onAccent else t.primaryText,
                                    fontSize = 13.5.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                )
                            }
                        }
                        if (flacCount > 0) {
                            Box(
                                modifier = Modifier
                                    .clip(androidx.compose.foundation.shape.CircleShape)
                                    .background(if (flacOnly) t.accent else t.cardBackground)
                                    .clickable { flacOnly = !flacOnly; mode = "Songs" }
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "FLAC · $flacCount",
                                    color = if (flacOnly) t.onAccent else t.primaryText,
                                    fontSize = 13.5.sp,
                                    fontWeight = if (flacOnly) FontWeight.SemiBold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                // AuraMusic-style offline Home quick summary & horizontal carousel
                if (tab == AppleMusicTab.HOME && !search && group == null && query.isBlank() && !flacOnly && songs.isNotEmpty() && mode == "Songs") {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(
                                    Triple("${songs.size}", "Tracks", "Songs"),
                                    Triple("$albumCount", "Albums", "Albums"),
                                    Triple("$artistCount", "Artists", "Artists")
                                ).forEach { (count, label, targetMode) ->
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(t.cardBackground)
                                            .clickable { mode = targetMode }
                                            .padding(horizontal = 12.dp, vertical = 10.dp)
                                    ) {
                                        Text(count, color = t.primaryText, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                        Text(label, color = t.secondaryText, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                                    }
                                }
                            }
                            Text(
                                text = "Quick Play",
                                color = t.primaryText,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                quickPlay.forEach { song ->
                                    val fmt = song.format.trim().uppercase().takeIf { it.isNotBlank() && it.length <= 5 }
                                    Column(
                                        modifier = Modifier
                                            .width(128.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable { play(song, songs) }
                                    ) {
                                        Box(Modifier.size(128.dp)) {
                                            EmptyArtworkPlaceholder(Modifier.fillMaxSize(), song.artworkUrl, 14.dp)
                                            if (fmt != null) {
                                                Text(
                                                    text = fmt,
                                                    color = Color.White,
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier
                                                        .align(Alignment.BottomEnd)
                                                        .padding(7.dp)
                                                        .clip(RoundedCornerShape(5.dp))
                                                        .background(Color.Black.copy(alpha = 0.62f))
                                                        .padding(horizontal = 5.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = song.title,
                                            color = if (song.id == currentId) t.accent else t.primaryText,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = song.artist.ifBlank { "Unknown artist" },
                                            color = t.secondaryText,
                                            fontSize = 11.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // AuraMusic Play / Shuffle action pills when showing playable tracks
                if (!browsing && rows.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(t.accent.copy(alpha = 0.14f))
                                .clickable { play(rows.first(), rows) },
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.PlayArrow, null, tint = t.accent, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Play", color = t.accent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(t.cardBackground)
                                .clickable {
                                    val shuffled = rows.shuffled()
                                    play(shuffled.first(), shuffled)
                                },
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Shuffle, null, tint = t.accent, modifier = Modifier.size(19.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Shuffle", color = t.accent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                if (rows.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                    if (songs.isEmpty()) {
                        LocalAccessCard(
                            access = access,
                            onFolders = reviewFolders,
                            onScan = reload,
                            onSettings = settings
                        )
                    } else {
                        Box(Modifier.fillMaxWidth().padding(vertical = 36.dp), contentAlignment = Alignment.Center) {
                            Text("No matching tracks.", color = t.secondaryText, fontSize = 15.sp)
                        }
                    }
                }

                items(rows.size) { index ->
                    val song = rows[index]
                    val title = when {
                        !browsing -> song.title
                        mode == "Folders" -> folder(song)
                        mode == "Albums" -> song.album.ifBlank { "Unknown album" }
                        else -> song.artist.ifBlank { "Unknown artist" }
                    }
                    val displayName = if (browsing && mode == "Folders") title.substringAfterLast('/') else title
                    val active = !browsing && song.id == currentId
                    val subtitle = if (browsing) {
                        val list = buckets[title].orEmpty()
                        val count = list.size
                        val trackWord = if (count == 1) "track" else "tracks"
                        when (mode) {
                            "Albums" -> listOfNotNull(
                                song.artist.takeIf { it.isNotBlank() },
                                "$count $trackWord"
                            ).joinToString(" · ")
                            "Artists" -> {
                                val aCount = remember(list) { list.mapTo(HashSet()) { it.album.ifBlank { "Unknown album" } }.size }
                                if (aCount > 1) "$aCount albums · $count $trackWord" else "$count $trackWord"
                            }
                            else -> "$count $trackWord"
                        }
                    } else {
                        song.artist.ifBlank { "Unknown artist" }
                    }
                    val formatTag = if (!browsing) song.format.trim().uppercase().takeIf { it.isNotBlank() && it.length <= 5 } else null
                    val durationTag = if (!browsing && song.durationSeconds > 0) {
                        song.durationFormatted
                    } else null
                    val isArtistCard = browsing && mode == "Artists"

                    if (grid) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { if (browsing) group = title else play(song, rows) }
                        ) {
                            Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
                                EmptyArtworkPlaceholder(
                                    modifier = Modifier.fillMaxSize(),
                                    artworkUrl = song.artworkUrl,
                                    cornerRadius = if (isArtistCard) 999.dp else 16.dp
                                )
                                if (formatTag != null) {
                                    Text(
                                        text = formatTag,
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(8.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color.Black.copy(alpha = 0.62f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(7.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = displayName,
                                        color = if (active) t.accent else t.primaryText,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = subtitle,
                                        color = t.secondaryText,
                                        fontSize = 12.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (!browsing) {
                                    IconButton(onClick = { menuSong = song }, modifier = Modifier.size(30.dp)) {
                                        Icon(Icons.Rounded.MoreVert, "More", tint = t.secondaryText, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { if (browsing) group = title else play(song, rows) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                EmptyArtworkPlaceholder(
                                    modifier = Modifier.size(52.dp),
                                    artworkUrl = song.artworkUrl,
                                    cornerRadius = if (isArtistCard) 26.dp else 10.dp,
                                    iconSize = 26.dp
                                )
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = displayName,
                                        color = if (active) t.accent else t.primaryText,
                                        fontSize = 16.sp,
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = subtitle,
                                            color = t.secondaryText,
                                            fontSize = 13.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (formatTag != null) {
                                            Text(
                                                text = formatTag,
                                                color = t.accent,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(5.dp))
                                                    .background(t.accent.copy(alpha = 0.12f))
                                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                                if (durationTag != null) {
                                    Text(
                                        text = durationTag,
                                        color = t.tertiaryText,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                if (!browsing) {
                                    IconButton(onClick = { menuSong = song }, modifier = Modifier.size(32.dp)) {
                                        Icon(Icons.Rounded.MoreVert, "More", tint = t.secondaryText, modifier = Modifier.size(19.dp))
                                    }
                                } else {
                                    Icon(
                                        Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = t.tertiaryText,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            if (index < rows.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(start = 64.dp),
                                    thickness = 0.5.dp,
                                    color = t.divider.copy(alpha = 0.65f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (sorting) {
        AuraMusicGlassContextMenu(
            title = "Sort library",
            items = labels.mapIndexed { index, name ->
                AuraMusicGlassMenuItem(
                    label = name,
                    selected = index == order,
                    onClick = { studio.set("librarySort", index) }
                )
            } + listOf(
                AuraMusicGlassMenuItem(
                    label = if (reversed) "Original direction" else "Reverse order",
                    icon = Icons.Rounded.SwapVert,
                    onClick = { studio.setFlag("libraryReverse", !reversed) }
                ),
                AuraMusicGlassMenuItem(
                    label = "Scan device",
                    icon = Icons.Rounded.Refresh,
                    onClick = reload
                )
            ),
            backdrop = localBackdrop,
            onDismiss = { sorting = false }
        )
    }

    val picked = menuSong
    if (picked != null) {
        AuraMusicGlassContextMenu(
            items = buildList {
                add(AuraMusicGlassMenuItem("Play", Icons.Rounded.PlayArrow) { play(picked, rows) })
                if (onPlayNext != null) {
                    add(AuraMusicGlassMenuItem("Play Next", Icons.AutoMirrored.Rounded.PlaylistPlay) { onPlayNext(picked) })
                }
                if (onAddToQueue != null) {
                    add(AuraMusicGlassMenuItem("Add to Queue", Icons.AutoMirrored.Rounded.QueueMusic) { onAddToQueue(picked) })
                }
                if (picked.artist.isNotBlank()) {
                    add(AuraMusicGlassMenuItem("Show Artist", Icons.Rounded.Person) {
                        flacOnly = false
                        mode = "Artists"
                        group = picked.artist
                    })
                }
                if (picked.album.isNotBlank()) {
                    add(AuraMusicGlassMenuItem("Show Album", Icons.Rounded.Album) {
                        flacOnly = false
                        mode = "Albums"
                        group = picked.album
                    })
                }
            },
            backdrop = localBackdrop,
            auraMusicQuickStyle = true,
            onDismiss = { menuSong = null }
        )
    }
    }
}

internal fun rankLibraryTracks(
    tracks: List<OnlineSong>,
    artists: Boolean,
    count: (String) -> Int
): List<OnlineSong> {
    val ranked = tracks.asSequence().distinctBy { it.id }
        .map { it to count(it.id) }
        .filter { artists || it.second > 0 }
        .sortedByDescending { it.second }
        .map { it.first }
    return if (artists) ranked.distinctBy { it.artist.trim().lowercase() }.toList() else ranked.toList()
}

internal fun sortLibrarySongs(input: List<OnlineSong>, order: Int, reverse: Boolean): List<OnlineSong> {
    val sorted = when(order) {
        in 1..3 -> input.map { song ->
            val field = when (order) {
                1 -> song.title
                2 -> song.artist
                else -> song.album
            }
            field.lowercase() to song
        }.sortedBy { it.first }.map { it.second }
        4 -> input.sortedByDescending { it.durationSeconds }
        else -> input
    }
    return if (reverse) sorted.asReversed() else sorted
}

@Composable
private fun LocalAccessCard(
    access: DeviceAccess?,
    onFolders: () -> Unit,
    onScan: () -> Unit,
    onSettings: () -> Unit
) {
    val t = ThemeProvider.tokens
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(t.cardBackground)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.LibraryMusic,
            contentDescription = null,
            tint = t.accent,
            modifier = Modifier.size(34.dp)
        )
        val context = androidx.compose.ui.platform.LocalContext.current
        Text(access?.title ?: "No songs here yet", color = t.primaryText, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        Text(access?.hint ?: "Scan your device or check your library settings.", color = t.secondaryText,
            fontSize = 13.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        if (access == DeviceAccess.SCANNING) {
            CircularProgressIndicator(color = t.accent)
        } else {
            FilledTonalButton(onClick = if (access == DeviceAccess.HIDDEN) onFolders else onScan) {
                Text(access?.action ?: "Scan device")
            }
            if (access == DeviceAccess.PERMISSION) {
                TextButton(onClick = {
                    context.startActivity(android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        android.net.Uri.fromParts("package", context.packageName, null)))
                }) { Text("App permissions", color = t.accent) }
            } else {
                TextButton(onClick = if (access == DeviceAccess.HIDDEN) onScan else onSettings) {
                    Text(if (access == DeviceAccess.HIDDEN) "Scan again" else "Open settings", color = t.accent)
                }
            }
        }
    }
}

@Composable
internal fun AudioCacheBrowserPage(
    padding: PaddingValues,
    knownTracks: List<OnlineSong> = emptyList(),
    onPlayTrack: (OnlineSong) -> Unit = {},
    onBack: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val t = ThemeProvider.tokens
    var entries by remember { mutableStateOf<List<com.aman.auramusic.online.player.CacheManager.CachedAudioEntry>>(emptyList()) }
    var totalLabel by remember { mutableStateOf("0 KB") }
    var loading by remember { mutableStateOf(true) }

    fun matchTrack(key: String): OnlineSong? = knownTracks.firstOrNull { song ->
        (song.streamUrl.isNotBlank() && (key == song.streamUrl || key.contains(song.streamUrl.substringBefore('?')) || song.streamUrl.contains(key))) ||
            (song.id.isNotBlank() && key.contains(song.id))
    }

    fun refresh() {
        loading = true
        scope.launch {
            val loaded = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                com.aman.auramusic.online.player.CacheManager.getCachedEntries(context) to
                    com.aman.auramusic.online.player.CacheManager.getFormattedCacheUsage(context)
            }
            entries = loaded.first
            totalLabel = loaded.second
            loading = false
        }
    }

    LaunchedEffect(Unit) { refresh() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(t.background)
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(36.dp).offset(x = (-8).dp)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = t.accent)
            }
            Column(Modifier.weight(1f)) {
                Text(
                    "Cached Audio",
                    color = t.primaryText,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Text(
                    "${entries.size} segments · $totalLabel",
                    color = t.secondaryText,
                    fontSize = 13.sp
                )
            }
            if (entries.isNotEmpty()) {
                TextButton(onClick = {
                    scope.launch {
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            com.aman.auramusic.online.player.CacheManager.clearCache(context)
                        }
                        refresh()
                    }
                }) {
                    Text("Clear All", color = t.accent, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        if (loading) {
            Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(Modifier.size(28.dp), color = t.accent)
            }
        } else if (entries.isEmpty()) {
            Box(Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Storage, null, tint = t.tertiaryText, modifier = Modifier.size(36.dp))
                    Text("Audio cache is empty", color = t.primaryText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Streamed songs will automatically cache here for smoother replay.",
                        color = t.secondaryText,
                        fontSize = 13.sp,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        } else {
            androidx.compose.foundation.lazy.LazyColumn(
                contentPadding = PaddingValues(top = 8.dp, bottom = padding.calculateBottomPadding() + 36.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(entries.size, key = { entries[it].key }) { idx ->
                    val entry = entries[idx]
                    val sizeMb = entry.sizeBytes.toDouble() / (1024.0 * 1024.0)
                    val sizeText = if (sizeMb < 1.0) "%.0f KB".format(entry.sizeBytes / 1024.0) else "%.1f MB".format(sizeMb)
                    val matched = remember(entry.key, knownTracks) { matchTrack(entry.key) }
                    val label = matched?.title?.takeIf { it.isNotBlank() }
                        ?: entry.key.substringAfterLast('/').substringBefore('?').ifBlank { "Cached Stream #${idx + 1}" }
                    val subLabel = matched?.artist?.takeIf { it.isNotBlank() }?.let { "$it · $sizeText" } ?: sizeText
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(t.cardBackground)
                            .then(if (matched != null) Modifier.clickable { onPlayTrack(matched) } else Modifier)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (matched != null) {
                            EmptyArtworkPlaceholder(
                                modifier = Modifier.size(44.dp),
                                artworkUrl = matched.artworkUrl,
                                cornerRadius = 9.dp,
                                iconSize = 20.dp
                            )
                        } else {
                            Icon(Icons.Rounded.GraphicEq, null, tint = t.accent, modifier = Modifier.size(22.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            Text(label, color = t.primaryText, fontSize = 14.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(subLabel, color = t.secondaryText, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = {
                            scope.launch {
                                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                    com.aman.auramusic.online.player.CacheManager.removeCacheKey(context, entry.key)
                                }
                                refresh()
                            }
                        }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.DeleteOutline, "Remove", tint = t.secondaryText, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}
