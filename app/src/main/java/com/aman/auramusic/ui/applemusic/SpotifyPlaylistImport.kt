package com.aman.auramusic.ui.applemusic

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aman.auramusic.online.model.OnlineSong
import kotlinx.coroutines.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SpotifyPlaylistImport(input: String, customTitle: String, close: () -> Unit,
    search: suspend (String) -> List<OnlineSong>, fallback: suspend (String) -> List<OnlineSong>, playlists: List<Pair<String, String>>,
    save: (String, List<OnlineSong>, Boolean) -> Unit,
    apple: com.aman.auramusic.online.network.apple.AppleChartsRepository? = null,
    preloaded: ImportList? = null) {
    val provider = if (apple != null) "Apple Music" else "Spotify"
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var link by remember { mutableStateOf(input) }
    var title by remember { mutableStateOf(customTitle) }
    var error by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var choices by remember { mutableStateOf(emptyList<ImportList>()) }
    var selected by remember { mutableStateOf<ImportList?>(null) }
    var matching by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf(false) }
    val results = remember { mutableStateMapOf<Int, OnlineSong?>() }
    val excluded = remember { mutableStateMapOf<Int, Boolean>() }
    val keep = remember { derivedStateOf {
        results.keys.sorted().mapNotNull { i -> results[i]?.takeUnless { excluded[i] == true } }.distinctBy { it.id }
    } }
    fun choose(item: ImportList) {
        selected = item
        title = customTitle.ifBlank { item.title }
        results.clear()
        excluded.clear()
        done = false
    }
    fun load(block: suspend () -> List<ImportList>) {
        loading = true
        error = ""
        scope.launch {
            try {
                choices = withContext(Dispatchers.IO) { block() }
                choices.singleOrNull()?.let { choose(it) }
            } catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) {
                error = if (apple != null) "No tracks found. Check that the playlist is public or choose an Apple Music XML playlist export (up to 8 MB)." else "No readable playlist. Try a public Spotify playlist URL or choose Playlist1.json or YourLibrary.json from your Spotify data export."
            } finally { loading = false }
        }
    }
    fun preview() {
        val url = link.trim()
        if (apple != null) {
            val parsed = applePlaylistLink(url)
            if (parsed == null) error = "Use a music.apple.com playlist link."
            else load {
                val page = requireNotNull(apple.fetchChartPlaylist(parsed.first,parsed.second))
                require(page.tracks.isNotEmpty())
                listOf(ImportList(page.title.ifBlank { "Apple Music playlist" }, page.tracks.map {
                    ImportTrack(it.title,it.artist,it.durationSeconds)
                },0,true,page.artworkUrl))
            }
        } else if (SpotifyPlaylistSource.id(url) == null) {
            error = "Use an open.spotify.com/playlist link or Spotify playlist URI."
        } else load { listOf(SpotifyPlaylistSource.preview(url)) }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) load {
            if (apple != null) return@load listOf(checkNotNull(context.contentResolver.openInputStream(uri)).use { readAppleExport(it) })
            val json = checkNotNull(context.contentResolver.openInputStream(uri)).bufferedReader().use {
                val out = StringBuilder()
                val buffer = CharArray(8192)
                while (true) {
                    val count = it.read(buffer)
                    if (count < 0) break
                    require(out.length + count <= 12_000_000)
                    out.append(buffer, 0, count)
                }
                out.toString()
            }
            SpotifyPlaylistSource.exported(json)
        }
    }
    LaunchedEffect(Unit) {
        if (preloaded != null) {
            choose(preloaded)
        } else if (input.isNotBlank()) {
            preview()
        }
    }
    var confirmUpdate by remember { mutableStateOf(false) }
    val previous = if (apple != null) null else SpotifyPlaylistSource.previousImport(title, playlists)
    if (confirmUpdate && previous != null) {
        AlertDialog(
            onDismissRequest = { confirmUpdate = false },
            title = { Text("Update “" + previous + "”?") },
            text = { Text("Replacing this playlist keeps only the " + keep.value.size +
                " selected matches. Local edits and missing tracks will be removed. Save a copy to keep both versions.") },
            confirmButton = { TextButton({ save(previous, keep.value, true) }) { Text("Replace playlist") } },
            dismissButton = {
                Column {
                    TextButton({ save(title.trim(), keep.value, false) }) { Text("Save a copy") }
                    TextButton({ confirmUpdate = false }) { Text("Cancel") }
                }
            }
        )
        return
    }
    val list = selected
    if (list == null && choices.isEmpty()) {
        ModalBottomSheet(onDismissRequest = close,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Color(0xff191919), contentColor = Color.White) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Import from $provider", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Copy a playlist into Aura without signing in. Changes on $provider won’t sync automatically.")
                OutlinedTextField(link, { link = it; error = "" }, modifier = Modifier.fillMaxWidth(),
                    label = { Text("Public playlist link") }, singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                        focusedLabelColor = Color.White, unfocusedLabelColor = Color.LightGray, focusedBorderColor = if (apple != null) Color(0xffff6175) else Color(0xff1ed760)),
                    enabled = !loading)
                if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (error.isNotBlank()) Text(error, color = Color(0xffffb4ab))
                Button({ preview() }, enabled = !loading && link.isNotBlank(), modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = if (apple != null) Color(0xffff6175) else Color(0xff1ed760), contentColor = Color.Black,
                        disabledContainerColor = Color.DarkGray, disabledContentColor = Color.LightGray)) { Text("Preview playlist") }
                HorizontalDivider(color = Color.DarkGray)
                Text(if (apple != null) "Choose a playlist exported as XML from Music on Mac or iTunes." else "From your Spotify export, choose Playlist1.json for playlists or YourLibrary.json for Liked Songs.", style = MaterialTheme.typography.bodyMedium)
                OutlinedButton({ picker.launch(arrayOf("*/*")) }, enabled = !loading, modifier = Modifier.fillMaxWidth()) {
                    Text("Choose $provider file", color = Color.White)
                }
                TextButton(close, Modifier.fillMaxWidth()) { Text("Cancel", color = Color.LightGray) }
            }
        }
        return
    }
    AlertDialog(onDismissRequest = close,
        title = { Text("Import from $provider", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when {
                    loading -> LinearProgressIndicator(Modifier.fillMaxWidth())
                    list != null -> {
                        OutlinedTextField(title, { title = it }, label = { Text("Playlist name") },
                            modifier = Modifier.fillMaxWidth(), singleLine = true)
                        Text(when {
                            matching -> "Matching " + results.size + " of " + list.tracks.size
                            done -> keep.value.size.toString() + " selected · " + results.values.count { it == null } + " unmatched"
                            list.preview -> "Public preview · " + list.tracks.size + " tracks. Use an export if songs are missing."
                            else -> list.tracks.size.toString() + " tracks · " + list.skipped + " unsupported items"
                        })
                        if (!matching && !done) Text("Matching searches YouTube Music, then JioSaavn if needed, by song and artist. Only selected matches are saved.")
                        if (matching) LinearProgressIndicator(Modifier.fillMaxWidth())
                        LazyColumn(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(list.tracks) { i, track ->
                                val song = results[i]
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(track.title, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Text(track.artist, style = MaterialTheme.typography.bodySmall)
                                        if (results.containsKey(i)) Text(if (song == null) "No match" else "♫ " + song.title + " · " + song.artist,
                                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                    if (song != null) Checkbox(excluded[i] != true, { excluded[i] = !it })
                                }
                                HorizontalDivider()
                            }
                        }
                    }
                    choices.isNotEmpty() -> LazyColumn(Modifier.weight(1f, fill = false)) {
                        items(choices) { option ->
                            Text(option.title + " · " + option.tracks.size, Modifier.fillMaxWidth()
                                .clickable { choose(option) }.padding(vertical = 14.dp))
                        }
                    }
                }
            }
        },
        dismissButton = { TextButton(close) { Text("Cancel") } },
        confirmButton = {
            when {
                loading || matching -> Unit
                list == null -> Unit
                done && keep.value.isNotEmpty() -> TextButton({
                    if (previous == null) save(title.trim(), keep.value, false) else confirmUpdate = true
                }, enabled = title.isNotBlank()) {
                    Text("Save " + keep.value.size)
                }
                else -> TextButton({
                    matching = true
                    scope.launch {
                        try {
                            list.tracks.indices.chunked(3).forEach { batch ->
                                batch.map { i -> async {
                                    val track = list.tracks[i]
                                    results[i] = try {
                                        val query = track.title + " " + track.artist.substringBefore(',').substringBefore(';')
                                        SpotifyPlaylistSource.match(track, search(query))
                                            ?: SpotifyPlaylistSource.match(track, fallback(query))
                                    } catch (cancel: CancellationException) { throw cancel }
                                    catch (_: Exception) { null }
                                } }.awaitAll()
                            }
                            done = true
                        } finally { matching = false }
                    }
                }) { Text(if (done) "Retry" else "Match songs") }
            }
        })
}
