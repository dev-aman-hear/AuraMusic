package com.aman.auramusic.ui.applemusic

import android.content.SharedPreferences
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aman.auramusic.data.model.Song
import com.aman.auramusic.download.data.DownloadEntity
import com.aman.auramusic.ui.theme.engine.ThemeProvider
import com.aman.auramusic.online.model.AudioSource
import com.aman.auramusic.online.model.OnlineSong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun PlaylistToolsPage(
    library: List<Pair<String, String>>, albums: List<Pair<String, String>>, device: List<Song>,
    offline: List<OnlineSong>, folders: Map<String, String>, downloads: List<DownloadEntity>, counts: SharedPreferences, importing: Boolean, playerExpanded: Boolean,
    padding: PaddingValues, back: () -> Unit, saved: (List<Pair<String, String>>) -> Unit
) {
    val context = LocalContext.current.applicationContext
    val colors = ThemeProvider.tokens
    val scope = rememberCoroutineScope()
    var selected by remember { mutableStateOf(listOf<String>()) }
    var edit by remember { mutableStateOf<PlaylistEdit?>(null) }
    var preview by remember { mutableStateOf<PlaylistPreview?>(null) }
    var baseline by remember { mutableStateOf(library) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var order by remember { mutableStateOf(PlaylistOrder.ORIGINAL) }
    var removed by remember { mutableStateOf(emptySet<Int>()) }
    var name by remember { mutableStateOf("") }
    val session = edit
    val plan = preview
    val reserved = remember(offline, folders) { offlinePlaylistNames(offline, folders) }
    val taken = remember(library, albums, reserved) { (library + albums).map { it.first } + reserved }
    val eligible = remember(library, importing) {
        library.map { it.first }.filter { AppleMusicLibraryStore.editablePlaylist(context, it) != null }.distinct()
    }
    fun leave() {
        message = null
        when {
            plan != null -> preview = null
            session != null -> edit = null
            else -> back()
        }
    }
    BackHandler(enabled = !playerExpanded && session != null) { if (!busy) leave() else back() }
    fun prepare(merge: Boolean) {
        if (busy || importing || selected.isEmpty()) return
        baseline = library
        busy = true
        message = null
        val names = selected
        scope.launch {
            try {
                edit = withContext(Dispatchers.IO) {
                    val sources = names.associateWith { requireNotNull(AppleMusicLibraryStore.editablePlaylist(context, it)) }
                    val files = downloads.associateBy { it.songId }
                    val indexed = indexedDownloadIds(device, downloads)
                    val aliases = buildMap {
                        for ((id, local) in indexed) {
                            val provider = AudioSource.entries.firstOrNull { it.name == files[id]?.sourceName } ?: continue
                            put(provider to id, local)
                            put(AudioSource.LOCAL to id, local)
                        }
                    }
                    playlistEdit(sources, merge, counts.all, aliases) { song ->
                        ensureActive()
                        val download = files[song.id]?.takeIf { song.source == AudioSource.LOCAL || it.sourceName == song.source.name }
                        trackAvailability(song, download, context::readableAudio)
                    }
                }
                order = PlaylistOrder.ORIGINAL
                removed = emptySet()
                name = ""
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                message = "A selected playlist could not be read. No changes were made."
            } finally {
                busy = false
            }
        }
    }
    val stale = session != null && library != baseline
    val problem = when {
        importing -> "Wait for the current import to finish before editing."
        stale -> "Your library changed. Go back and select the playlists again."
        else -> message
    }
    Column(Modifier.fillMaxSize().background(colors.background).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (busy) back() else leave() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = colors.primaryText) }
            Text(when { plan != null -> "Preview changes"; session == null -> PLAYLIST_TOOLS; session.merge -> "Merge playlists"; else -> "Edit playlists" },
                style = MaterialTheme.typography.titleLarge, color = colors.primaryText, fontWeight = FontWeight.Bold)
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (problem != null) Text(problem, Modifier.padding(horizontal = 18.dp, vertical = 6.dp), color = MaterialTheme.colorScheme.error)
        when {
            session == null -> LazyColumn(contentPadding = padding) {
                item {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Select saved playlists to edit together, or merge them in selection order. Online-only lists and unfinished imports are excluded.", color = colors.secondaryText)
                        if (eligible.isEmpty()) Text("No editable playlists yet. Save a playlist with songs first.", color = colors.primaryText)
                        else {
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button({ prepare(false) }, enabled = !busy && !importing && selected.isNotEmpty()) { Text("Edit (${selected.size})") }
                                OutlinedButton({ prepare(true) }, enabled = !busy && !importing && selected.size > 1) { Text("Merge") }
                                TextButton({ selected = if (selected.size == eligible.size) emptyList() else eligible }, enabled = !busy) {
                                    Text(if (selected.size == eligible.size) "Clear" else "Select all")
                                }
                            }
                        }
                    }
                }
                items(eligible, key = { it }) { title ->
                    val index = selected.indexOf(title)
                    Row(Modifier.fillMaxWidth().toggleable(index >= 0, enabled = !busy, role = Role.Checkbox) {
                        selected = if (it) selected + title else selected - title
                    }.padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(index >= 0, null)
                        Text(title, Modifier.weight(1f).padding(horizontal = 12.dp), color = colors.primaryText)
                        if (index >= 0) Text("${index + 1}", color = colors.accent)
                    }
                }
            }
            plan != null -> {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton({ leave() }) { Text("Revise", color = colors.accent) }
                    Spacer(Modifier.weight(1f))
                    Button(onClick = {
                        if (session.merge && !playlistNameAllowed(name, taken) || !AppleMusicLibraryStore.applyPlaylistPreview(context, session, plan)) {
                            message = "Playlist changed or name already exists. Go back and review again."
                        } else {
                            saved(plan.library)
                            Toast.makeText(context, "Playlist changes saved", Toast.LENGTH_SHORT).show()
                            back()
                        }
                    }, enabled = !stale && !importing) { Text(if (session.merge) "Create playlist" else "Apply changes") }
                }
                LazyColumn(contentPadding = padding) {
                    item {
                        Text(if (session.merge) "${removed.size} excluded. Original playlists stay unchanged."
                            else "${removed.size} tracks will be removed from ${plan.groups.size} playlist(s). Audio files stay untouched.",
                            Modifier.padding(18.dp), color = colors.secondaryText)
                    }
                    plan.groups.forEach { (title, rows) ->
                        item { Text("$title · ${rows.size} tracks", Modifier.padding(18.dp), color = colors.primaryText, fontWeight = FontWeight.Bold) }
                        items(rows, key = { it.index }) { PlaylistToolRow(it, null, null) }
                    }
                }
            }
            else -> {
                val duplicates = remember(session, removed) { session.duplicates(removed) }
                val unavailable = remember(session) { session.rows.filter { it.availability == "Unavailable" }.mapTo(hashSetOf()) { it.index } }
                val nameOk = !session.merge || playlistNameAllowed(name, taken)
                val changed = session.merge || order != PlaylistOrder.ORIGINAL || removed.isNotEmpty()
                Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${session.rows.size - removed.size} kept · ${removed.size} excluded", Modifier.weight(1f), color = colors.primaryText)
                    Button(onClick = {
                        busy = true
                        message = null
                        val chosen = removed
                        val title = name
                        val sorting = order
                        val base = baseline
                        scope.launch {
                            try {
                                preview = withContext(Dispatchers.Default) { buildPlaylistPreview(session, sorting, chosen, title, base) }
                            } catch (_: IllegalArgumentException) {
                                message = "Keep at least one track in each resulting playlist."
                            } finally { busy = false }
                        }
                    }, enabled = changed && !busy && !importing && !stale && nameOk) { Text("Preview") }
                }
                LazyColumn(contentPadding = padding, modifier = Modifier.imePadding()) {
                    item {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (session.merge) OutlinedTextField(name, { name = it.take(80) }, enabled = !busy, singleLine = true,
                                label = { Text("New playlist name") }, isError = name.isNotBlank() && !nameOk,
                                supportingText = { Text(if (name.isNotBlank() && !nameOk) "Choose another name" else "Originals stay unchanged") })
                            Text("Sort each result by", color = colors.primaryText, fontWeight = FontWeight.Medium)
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                PlaylistOrder.entries.forEach { sort -> FilterChip(order == sort, { order = sort }, { Text(sort.label) }, enabled = !busy) }
                            }
                            Text("Check tracks to exclude. Online availability is not verified. Only local files are checked.", color = colors.secondaryText)
                            Row(Modifier.horizontalScroll(rememberScrollState())) {
                                TextButton({ removed = removed + duplicates }, enabled = !busy && duplicates.isNotEmpty()) { Text("Duplicates (${duplicates.size})") }
                                TextButton({ removed = removed + unavailable }, enabled = !busy && unavailable.isNotEmpty()) { Text("Unavailable (${unavailable.size})") }
                                TextButton({ removed = emptySet() }, enabled = !busy && removed.isNotEmpty()) { Text("Reset") }
                            }
                        }
                    }
                    items(session.rows, key = { it.index }) { row ->
                        PlaylistToolRow(row, row.index in removed, if (busy) null else { checked ->
                            removed = if (checked) removed + row.index else removed - row.index
                        }, row.index in duplicates)
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaylistToolRow(row: PlaylistRow, checked: Boolean?, change: ((Boolean) -> Unit)?, duplicate: Boolean = false) {
    val colors = ThemeProvider.tokens
    val selection = if (change != null && checked != null) Modifier.toggleable(checked, role = Role.Checkbox, onValueChange = change) else Modifier
    Row(Modifier.fillMaxWidth().then(selection).padding(horizontal = 18.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        if (checked != null) Checkbox(checked, null)
        Column(Modifier.weight(1f)) {
            Text(row.song.title, color = colors.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${row.song.artist} · ${row.origin}", color = colors.secondaryText, style = MaterialTheme.typography.bodySmall)
            Text(listOfNotNull(if (duplicate) "Duplicate" else null, row.availability,
                "${row.plays} plays").joinToString(" · "), color = if (row.availability == "Unavailable") MaterialTheme.colorScheme.error else colors.secondaryText,
                style = MaterialTheme.typography.bodySmall)
        }
        Text(row.song.durationFormatted, color = colors.secondaryText, style = MaterialTheme.typography.bodySmall)
    }
}
