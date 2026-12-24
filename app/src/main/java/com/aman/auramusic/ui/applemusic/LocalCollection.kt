package com.aman.auramusic.ui.applemusic

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.aman.auramusic.online.model.OnlineSong
import com.aman.auramusic.ui.theme.engine.ThemeProvider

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
internal fun LocalCollection(tab: AppleMusicTab, songs: List<OnlineSong>, currentId: String?, padding: PaddingValues,
    folderMap: Map<String,String> = emptyMap(), heading: String? = null, back: (() -> Unit)? = null, downloads: (() -> Unit)? = null,
    settings: () -> Unit, reload: () -> Unit, play: (OnlineSong, List<OnlineSong>) -> Unit) {
    val t = ThemeProvider.tokens
    val studio = LocalPlayerStudio.current
    var query by rememberSaveable(tab) { mutableStateOf("") }
    var group by rememberSaveable(tab) { mutableStateOf<String?>(null) }
    var mode by rememberSaveable(tab) { mutableStateOf(if (tab == AppleMusicTab.NEW) "Albums" else "Songs") }
    val search = tab == AppleMusicTab.SEARCH
    var finding by rememberSaveable(tab,heading) { mutableStateOf(false) }
    val order = studio.get("librarySort")
    val reversed = studio.flag("libraryReverse")
    var sorting by remember { mutableStateOf(false) }
    val labels = listOf("Original order","Title","Artist","Album","Duration")
    fun folder(song: OnlineSong) = folderMap[song.id] ?: "Aura downloads"
    val grid = studio.flag("grid", true)
    androidx.activity.compose.BackHandler(group != null) { group = null }
    val buckets = remember(songs, mode, folderMap) {
        when (mode) {
            "Folders" -> songs.groupBy { folder(it) }
            "Albums" -> songs.groupBy { it.album.ifBlank { "Unknown album" } }
            "Artists" -> songs.groupBy { it.artist.ifBlank { "Unknown artist" } }
            else -> emptyMap()
        }
    }
    val browsing = mode != "Songs" && group == null
    val rows = remember(songs, buckets, group, query, browsing, order, reversed, mode) {
        val source = if (browsing) buckets.toSortedMap(String.CASE_INSENSITIVE_ORDER.thenBy { it }).values.map { it.first() }
            else group?.let { buckets[it].orEmpty() } ?: songs
        val matches = source.filter { query.isBlank() || folder(it).contains(query,true) || it.title.contains(query, true) || it.artist.contains(query, true) || it.album.contains(query, true) }
        sortLibrarySongs(matches,order,reversed)
    }
    val totalMinutes = remember(songs) { (songs.sumOf { it.durationSeconds } / 60L).toInt() }
    val albumCount = remember(songs) { songs.map { it.album.ifBlank { "Unknown album" } }.distinct().size }
    val displayTitle = group?.substringAfterLast('/')
        ?: heading
        ?: if (search) "Search Offline" else if (tab == AppleMusicTab.HOME) "On This Device" else mode
    val subtitleText = if (browsing) {
        "${rows.size} ${mode.lowercase()}"
    } else {
        buildList {
            add("${rows.size} ${if (rows.size == 1) "track" else "tracks"}")
            if (group == null && !search && albumCount > 0) add("$albumCount albums")
            if (totalMinutes > 0 && query.isBlank() && group == null) add("$totalMinutes min")
        }.joinToString(" · ")
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(t.background)
            .statusBarsPadding()
            .imePadding()
    ) {
        // Exhale-style large header with compact utility controls
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 8.dp, bottom = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (group != null) {
                    IconButton({ group = null }, modifier = Modifier.size(36.dp).offset(x = (-8).dp)) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = t.accent)
                    }
                } else if (back != null) {
                    IconButton(back, modifier = Modifier.size(36.dp).offset(x = (-8).dp)) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = t.accent)
                    }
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
                IconButton({ studio.setFlag("grid", !grid) }, modifier = Modifier.size(36.dp)) {
                    Icon(
                        if (grid) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                        "Change layout",
                        tint = t.accent,
                        modifier = Modifier.size(21.dp)
                    )
                }
                if (!search) {
                    IconButton({ finding = !finding; if (!finding) query = "" }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.Search, "Search", tint = t.accent, modifier = Modifier.size(21.dp))
                    }
                }
                Box {
                    IconButton({ sorting = true }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.Sort, "Sort", tint = t.accent, modifier = Modifier.size(21.dp))
                    }
                    if (sorting) {
                        ExhaleGlassContextMenu(
                            title = "Sort library",
                            items = labels.mapIndexed { index, name ->
                                ExhaleGlassMenuItem(
                                    label = name,
                                    selected = index == order,
                                    onClick = { studio.set("librarySort", index) }
                                )
                            } + listOf(
                                ExhaleGlassMenuItem(
                                    label = if (reversed) "Original direction" else "Reverse order",
                                    icon = Icons.Rounded.SwapVert,
                                    onClick = { studio.setFlag("libraryReverse", !reversed) }
                                ),
                                ExhaleGlassMenuItem(
                                    label = "Scan device",
                                    icon = Icons.Rounded.Refresh,
                                    onClick = reload
                                )
                            ),
                            onDismiss = { sorting = false }
                        )
                    }
                }
                IconButton(settings, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Rounded.Settings, "Settings", tint = t.accent, modifier = Modifier.size(21.dp))
                }
            }
            Text(
                text = subtitleText,
                color = t.secondaryText,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium
            )
        }

        // Exhale-style pill search bar (no heavy outline)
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

        key(tab, group, mode, grid, query, order, reversed) {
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
                            .padding(bottom = 6.dp),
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
                            val selected = mode == choice
                            Box(
                                modifier = Modifier
                                    .clip(androidx.compose.foundation.shape.CircleShape)
                                    .background(if (selected) t.accent else t.cardBackground)
                                    .clickable { mode = choice }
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
                    }
                }

                // Exhale Play / Shuffle action pills when showing playable tracks
                if (!browsing && rows.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(t.cardBackground)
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
                        val count = buckets[title]?.size ?: 0
                        "$count ${if (count == 1) "track" else "tracks"}"
                    } else {
                        song.artist.ifBlank { "Unknown artist" }
                    }
                    val formatTag = if (!browsing) song.format.trim().uppercase().takeIf { it.isNotBlank() && it.length <= 5 } else null
                    val durationTag = if (!browsing && song.durationSeconds > 0) {
                        val m = song.durationSeconds / 60
                        val s = song.durationSeconds % 60
                        "%d:%02d".format(m, s)
                    } else null

                    if (grid) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { if (browsing) group = title else play(song, rows) }
                        ) {
                            Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
                                EmptyArtworkPlaceholder(Modifier.fillMaxSize(), song.artworkUrl, 16.dp)
                                if (formatTag != null) {
                                    Text(
                                        text = formatTag,
                                        color = androidx.compose.ui.graphics.Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(8.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.62f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(7.dp))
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
                                    cornerRadius = if (browsing && mode == "Artists") 26.dp else 10.dp,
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
                                } else if (browsing) {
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
}

internal fun sortLibrarySongs(input: List<OnlineSong>, order: Int, reverse: Boolean): List<OnlineSong> {
    val sorted = when(order) {
        1 -> input.sortedBy { it.title.lowercase() }
        2 -> input.sortedBy { it.artist.lowercase() }
        3 -> input.sortedBy { it.album.lowercase() }
        4 -> input.sortedByDescending { it.durationSeconds }
        else -> input
    }
    return if (reverse) sorted.asReversed() else sorted
}

@Composable
private fun LocalAccessCard(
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
        Text(
            text = "No local audio indexed",
            color = t.primaryText,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = "Grant media permission or enable visible folders in Settings → Library & Content → Audio folders.",
            color = t.secondaryText,
            fontSize = 13.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilledTonalButton(onClick = onScan) {
                Text("Scan device")
            }
            TextButton(onClick = onSettings) {
                Text("Open settings", color = t.accent)
            }
        }
    }
}
