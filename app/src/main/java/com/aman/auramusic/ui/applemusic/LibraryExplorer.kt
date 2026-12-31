package com.aman.auramusic.ui.applemusic

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aman.auramusic.data.model.Song
import com.aman.auramusic.ui.theme.engine.ThemeProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
internal fun LibraryExplorer(
    songs: List<Song>,
    padding: PaddingValues,
    loading: Boolean,
    onBack: () -> Unit,
    onScan: () -> Unit,
    onPlay: (Song, List<Song>) -> Unit,
    onEdit: (Song) -> Unit,
    playerExpanded: Boolean = false
) {
    val t = ThemeProvider.tokens
    val focus = LocalFocusManager.current
    var category by rememberSaveable { mutableStateOf(ExplorerCategory.Folders) }
    var selection by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    val tab = category
    val generation = remember(songs, tab) { Any() }
    val index by key(generation) {
        produceState<LibraryExplorerIndex?>(null) {
            value = withContext(Dispatchers.Default) { LibraryExplorerIndex.build(songs, tab) }
        }
    }
    val active = index
    val path = selection
    val search = query
    val page by key(active, path, search) {
        produceState<ExplorerPage?>(null) {
            if (active != null) {
                if (search.isNotBlank()) delay(120)
                value = withContext(Dispatchers.Default) { active.page(path, search) }
            }
        }
    }
    fun navigate(target: String) {
        focus.clearFocus()
        selection = target
        query = ""
    }
    fun back() {
        when {
            query.isNotEmpty() -> navigate(selection)
            selection.isEmpty() -> onBack()
            category == ExplorerCategory.Folders -> navigate(parentFolder(selection))
            else -> navigate("")
        }
    }
    BackHandler(enabled = !playerExpanded && (selection.isNotEmpty() || query.isNotEmpty())) { back() }
    Column(Modifier.fillMaxSize().background(t.background).statusBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { back() }) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = t.primaryText)
            }
            Text("Explore library", Modifier.weight(1f), color = t.primaryText,
                style = ThemeProvider.typography.sectionTitle, fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            IconButton(onClick = onScan, enabled = !loading) {
                Icon(Icons.Rounded.Refresh, "Scan device again", tint = if (loading) t.tertiaryText else t.accent)
            }
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(ExplorerCategory.entries, key = { it.name }) { tab ->
                val selected = tab == category
                Box(Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(24.dp))
                    .selectable(selected) { category = tab; navigate("") }, contentAlignment = Alignment.Center) {
                    Text(tab.label, Modifier.background(if (selected) t.chipSelectedBackground else t.chipUnselectedBackground,
                        RoundedCornerShape(20.dp)).padding(horizontal = 16.dp, vertical = 9.dp),
                        color = if (selected) t.chipSelectedText else t.chipUnselectedText,
                        fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        val hint = when {
            category == ExplorerCategory.Folders -> "Search folders and songs"
            selection.isNotEmpty() -> "Search songs"
            category == ExplorerCategory.Duplicates -> "Search titles and artists"
            else -> "Search ${category.label.lowercase()}"
        }
        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth().heightIn(min = 48.dp)
            .background(t.inputBackground, RoundedCornerShape(16.dp)).padding(start = 14.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Search, null, tint = t.secondaryText, modifier = Modifier.size(21.dp))
            BasicTextField(query, { query = it }, Modifier.weight(1f).semantics { contentDescription = hint }
                .padding(horizontal = 10.dp, vertical = 12.dp), singleLine = true,
                textStyle = TextStyle(color = t.primaryText, fontSize = 16.sp), cursorBrush = SolidColor(t.accent),
                decorationBox = { field ->
                    Box {
                        if (query.isEmpty()) Text(hint, color = t.secondaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        field()
                    }
                })
            if (query.isNotEmpty()) IconButton(onClick = { query = "" }) {
                Icon(Icons.Rounded.Close, "Clear search", tint = t.secondaryText)
            }
        }
        val result = page
        if (loading || result == null) LinearProgressIndicator(Modifier.fillMaxWidth(), color = t.accent, trackColor = t.divider)
        if (result != null) key(category, path, search) {
            LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp,
                bottom = padding.calculateBottomPadding() + 28.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                result.selected?.let { group ->
                    item {
                        Column(Modifier.padding(vertical = 8.dp)) {
                            Text(group.title, color = t.primaryText, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                            if (group.subtitle.isNotEmpty()) Text(group.subtitle, color = t.secondaryText, fontSize = 13.sp)
                        }
                    }
                }
                if (category == ExplorerCategory.Duplicates) item {
                    Text("Possible duplicates share a title, artist, duration and file size. Compare the files before deciding which to keep. Nothing is deleted here.",
                        Modifier.padding(vertical = 8.dp), color = t.secondaryText, fontSize = 14.sp)
                }
                items(result.groups, key = { "group:${it.key}" }, contentType = { "group" }) { group ->
                    ExplorerGroupRow(group, category == ExplorerCategory.Folders, search.isNotBlank()) { navigate(group.key) }
                }
                items(result.songs, key = { it.id }, contentType = { "track" }) { song ->
                    ExplorerSongRow(song, category, { onPlay(song, result.songs) }, { onEdit(song) })
                }
                if (!loading && result.groups.isEmpty() && result.songs.isEmpty()) item {
                    val message = when {
                        search.isNotBlank() -> "No matches. Try a different search."
                        songs.isEmpty() -> "No device music found. Check music access and scan again."
                        path.isNotEmpty() -> "This group is no longer available. Go back to browse the updated library."
                        category == ExplorerCategory.Duplicates -> "No potential duplicates found."
                        else -> "No tracks to show."
                    }
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 40.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (search.isNotBlank()) Icons.Rounded.Search else Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = t.tertiaryText,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = message,
                            color = t.secondaryText,
                            style = ThemeProvider.typography.cardSubtitle,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExplorerGroupRow(group: ExplorerGroup, folder: Boolean, searching: Boolean, onClick: () -> Unit) {
    val t = ThemeProvider.tokens
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(t.cardBackground)
        .clickable(onClick = onClick).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).background(t.accent.copy(alpha = .12f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center) {
            Icon(if (folder) Icons.Rounded.Folder else Icons.Rounded.MusicNote, null, tint = t.accent)
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(group.title, color = t.primaryText, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val count = if (group.count == 1) "1 song" else "${group.count} songs"
            val detail = if (group.subtitle.isBlank() || (folder && !searching)) count else "$count · ${group.subtitle}"
            Text(detail, color = t.secondaryText, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = t.secondaryText)
    }
}

@Composable
private fun ExplorerSongRow(song: Song, category: ExplorerCategory, play: () -> Unit, edit: () -> Unit) {
    val t = ThemeProvider.tokens
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClickLabel = "Play", onClick = play)
        .padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.padding(end = 12.dp).size(44.dp).clip(RoundedCornerShape(10.dp)).background(t.cardBackground),
            contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.PlayArrow, null, tint = t.accent)
            coil.compose.AsyncImage(song.artworkUri, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
        }
        Column(Modifier.weight(1f)) {
            Text(song.title, color = t.primaryText, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val detail = buildList {
                if (category == ExplorerCategory.Albums) {
                    if (song.discNumber > 0) add("Disc ${song.discNumber}")
                    if (song.trackNumber > 0) add("Track ${song.trackNumber}")
                }
                add(song.artist)
                if (category != ExplorerCategory.Albums) add(song.album)
            }.joinToString(" · ")
            Text(detail, color = t.secondaryText, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (category == ExplorerCategory.Duplicates || category == ExplorerCategory.Folders) {
                Text(song.filePath, color = t.secondaryText, fontSize = 12.sp)
            }
        }
        TextButton(onClick = edit, modifier = Modifier.semantics { contentDescription = "Edit ${song.title}" }) {
            Text("Edit", color = t.accent)
        }
    }
}
