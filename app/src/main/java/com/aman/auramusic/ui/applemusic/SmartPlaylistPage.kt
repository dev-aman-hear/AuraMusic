package com.aman.auramusic.ui.applemusic

import android.content.SharedPreferences
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aman.auramusic.data.model.Song
import com.aman.auramusic.download.data.DownloadEntity
import com.aman.auramusic.online.model.OnlineSong
import com.aman.auramusic.ui.theme.engine.ThemeProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
internal fun SmartPlaylistShortcut(title: String, open: () -> Unit) {
    val colors = ThemeProvider.tokens
    Row(Modifier.fillMaxWidth().clickable(onClick = open).padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(when (title) {
            LIBRARY_EXPLORER -> Icons.Rounded.Folder
            FORGOTTEN_FAVORITES -> Icons.Rounded.History
            PLAYLIST_TOOLS -> Icons.AutoMirrored.Rounded.QueueMusic
            else -> Icons.Rounded.AutoAwesome
        }, null, tint = colors.accent)
        Text(title, Modifier.weight(1f), color = colors.primaryText, fontWeight = FontWeight.Medium)
        Icon(Icons.Rounded.ChevronRight, null, tint = colors.tertiaryText)
    }
}

@Composable
internal fun SmartPlaylistPage(
    padding: PaddingValues, offline: List<OnlineSong>, device: List<Song>, downloads: List<DownloadEntity>,
    saved: List<OnlineSong>, liked: List<OnlineSong>,
    recent: List<OnlineSong>, counts: SharedPreferences, localOnly: Boolean, playerExpanded: Boolean,
    forgotten: Boolean, timestamps: Map<String, Long>,
    back: () -> Unit, play: (OnlineSong, List<OnlineSong>) -> Unit
) {
    val context = LocalContext.current.applicationContext
    val colors = ThemeProvider.tokens
    if (forgotten) {
        ForgottenFavoritesPage(padding, offline, device, downloads, liked, recent, timestamps, localOnly, back, play)
        return
    }
    var rules by remember { mutableStateOf<List<SmartPlaylist>?>(null) }
    var selected by remember { mutableStateOf<SmartPlaylist?>(null) }
    var editing by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var revision by remember { mutableIntStateOf(0) }
    val current = selected
    val leave = { if (current == null) back() else selected = null }
    BackHandler(enabled = current != null && !playerExpanded, onBack = leave)
    LaunchedEffect(context) {
        try {
            rules = withContext(Dispatchers.IO) { AppleMusicLibraryStore.loadSmartPlaylists(context) }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            failed = true
        }
    }
    DisposableEffect(counts) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> revision++ }
        counts.registerOnSharedPreferenceChangeListener(listener)
        onDispose { counts.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    val library = if (current != null || editing) key(offline, device, localOnly) {
        val index by produceState<SmartLibrary?>(null, downloads, saved, liked, recent, revision) {
            value = withContext(Dispatchers.Default) {
                SmartLibrary(offline, saved, liked, recent, counts.all, localOnly, indexedDownloadIds(device, downloads))
            }
        }
        index
    } else null
    fun store(next: List<SmartPlaylist>) {
        AppleMusicLibraryStore.saveSmartPlaylists(context, next)
        rules = next
    }
    Column(Modifier.fillMaxSize().background(colors.background).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = leave) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = colors.primaryText) }
            Text(current?.name ?: SMART_PLAYLISTS, Modifier.weight(1f), style = ThemeProvider.typography.sectionTitle,
                fontWeight = FontWeight.Bold, color = colors.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (rules != null && (current != null || rules.orEmpty().size < SMART_LIMIT)) {
                TextButton({ editing = true }) { Text(if (current == null) "New" else "Edit", color = colors.accent) }
            }
        }
        if (current == null) {
            LazyColumn(contentPadding = padding) {
                item {
                    Text(when {
                        failed -> "Saved rules could not be read. No playlists have been changed."
                        rules == null -> "Loading playlists…"
                        rules.orEmpty().isEmpty() -> "Tap New to build a playlist that updates as your library changes. Try liked songs under 240 seconds."
                        else -> "These playlists update automatically. Tap a playlist to see its songs or edit its rules."
                    }, Modifier.padding(20.dp), color = colors.secondaryText)
                }
                items(rules.orEmpty(), key = { it.name }) { rule ->
                    Row(Modifier.fillMaxWidth().clickable { selected = rule }.padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AutoAwesome, null, tint = colors.accent)
                        Column(Modifier.weight(1f)) {
                            Text(rule.name, color = colors.primaryText, fontWeight = FontWeight.SemiBold)
                            Text(rule.describe(), color = colors.secondaryText, style = MaterialTheme.typography.bodySmall,
                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        Icon(Icons.Rounded.ChevronRight, null, tint = colors.tertiaryText)
                    }
                }
            }
        } else {
            val matches = smartMatches(library, current)
            MatchedTracks(padding, matches, play, onDelete = { deleting = true }) {
                Text(current.describe(), color = colors.secondaryText)
            }
        }
    }
    if (editing) SmartRuleEditor(current, rules.orEmpty(), library, localOnly, { editing = false }) { rule ->
        store(if (current == null) listOf(rule) + rules.orEmpty() else rules.orEmpty().map { if (it == current) rule else it })
        selected = rule
        editing = false
    }
    if (deleting && current != null) AlertDialog(onDismissRequest = { deleting = false },
        containerColor = colors.dialogBackground, titleContentColor = colors.primaryText, textContentColor = colors.secondaryText,
        title = { Text("Delete ${current.name}?") }, text = { Text("Only this rule set will be deleted. Your songs and regular playlists will stay unchanged.") },
        confirmButton = { TextButton({ store(rules.orEmpty() - current); deleting = false; selected = null }) { Text("Delete") } },
        dismissButton = { TextButton({ deleting = false }) { Text("Cancel") } })
}

@Composable
private fun smartMatches(library: SmartLibrary?, rule: SmartPlaylist, preview: Boolean = false): List<OnlineSong>? {
    if (library == null) return null
    return key(rule) {
        val songs by produceState<List<OnlineSong>?>(null, library) {
            if (preview) delay(200)
            value = withContext(Dispatchers.Default) { library.matches(rule) }
        }
        songs
    }
}

@Composable
private fun SmartRuleEditor(original: SmartPlaylist?, rules: List<SmartPlaylist>, library: SmartLibrary?, localOnly: Boolean,
    cancel: () -> Unit, save: (SmartPlaylist) -> Unit) {
    var draft by remember { mutableStateOf(original ?: SmartPlaylist()) }
    val rule = draft.copy(name = draft.name.trim(), artist = draft.artist.trim(), album = draft.album.trim(), genre = draft.genre.trim())
    val issue = rule.problem(rules, original)
    val preview = smartMatches(library, rule.copy(name = ""), true)
    val dialogColors = ThemeProvider.tokens
    AlertDialog(onDismissRequest = cancel, containerColor = dialogColors.dialogBackground,
        titleContentColor = dialogColors.primaryText, textContentColor = dialogColors.secondaryText,
        title = { Text(if (original == null) "New Smart Playlist" else "Edit rules") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(draft.name, { draft = draft.copy(name = it.take(60)) }, label = { Text("Name") }, singleLine = true)
                Text("Match all selected rules. Leave fields blank for no limit. History covers up to 100 recent tracks.",
                    style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(draft.artist, { draft = draft.copy(artist = it.take(100)) }, label = { Text("Artist contains") }, singleLine = true)
                OutlinedTextField(draft.album, { draft = draft.copy(album = it.take(100)) }, label = { Text("Album contains") }, singleLine = true)
                OutlinedTextField(draft.genre, { draft = draft.copy(genre = it.take(100)) }, label = { Text("Genre contains") }, singleLine = true)
                RuleNumber("Minimum seconds", draft.minSeconds) { draft = draft.copy(minSeconds = it) }
                RuleNumber("Maximum seconds", draft.maxSeconds) { draft = draft.copy(maxSeconds = it) }
                RuleNumber("Minimum plays", draft.minPlays) { draft = draft.copy(minPlays = it) }
                RuleSwitch("Liked songs only", draft.likedOnly) { draft = draft.copy(likedOnly = it) }
                RuleSwitch("In recent history", draft.historyOnly) { draft = draft.copy(historyOnly = it) }
                RuleSwitch("On this device", draft.offlineOnly) { draft = draft.copy(offlineOnly = it) }
                Text("Sort by", fontWeight = FontWeight.SemiBold)
                SmartSort.entries.forEach { sort ->
                    Row(Modifier.fillMaxWidth().clickable { draft = draft.copy(sort = sort) }.heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(draft.sort == sort, onClick = null)
                        Text(sort.label, Modifier.padding(start = 12.dp))
                    }
                }
            }
        }, confirmButton = {
            TextButton({ save(rule) }, enabled = issue == null) { Text("Save") }
        }, dismissButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(when {
                    issue != null && draft.name.isNotBlank() -> issue
                    preview == null -> "Checking…"
                    else -> "${preview.size} matches" + if (localOnly) " offline" else ""
                }, Modifier.widthIn(max = 140.dp), style = MaterialTheme.typography.bodySmall)
                TextButton(cancel) { Text("Cancel") }
            }
        })
}

@Composable
private fun RuleNumber(label: String, number: Int, change: (Int) -> Unit) {
    OutlinedTextField(if (number == 0) "" else number.toString(), { raw ->
        if (raw.length <= 7 && raw.all { it in '0'..'9' }) change(raw.toIntOrNull() ?: 0)
    }, label = { Text(label) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
}

@Composable
private fun RuleSwitch(label: String, checked: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { change(!checked) }.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked, onCheckedChange = null)
        Text(label, Modifier.padding(start = 12.dp))
    }
}

@Composable
private fun ForgottenFavoritesPage(
    padding: PaddingValues, offline: List<OnlineSong>, device: List<Song>, downloads: List<DownloadEntity>,
    liked: List<OnlineSong>, recent: List<OnlineSong>, timestamps: Map<String, Long>, localOnly: Boolean,
    back: () -> Unit, play: (OnlineSong, List<OnlineSong>) -> Unit
) {
    val colors = ThemeProvider.tokens
    var days by rememberSaveable { mutableIntStateOf(30) }
    var resumeRevision by remember { mutableIntStateOf(0) }
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
        resumeRevision++
    }
    val result = key(offline, device, localOnly, days) {
        val matches by produceState<ForgottenMatches?>(null, downloads, liked, recent, timestamps, resumeRevision) {
            value = withContext(Dispatchers.Default) {
                val index = SmartLibrary(offline, emptyList(), liked, recent, emptyMap<String, Int>(),
                    localOnly, indexedDownloadIds(device, downloads))
                index.forgotten(timestamps, days, System.currentTimeMillis())
            }
        }
        matches
    }
    val date = remember { java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM) }
    Column(Modifier.fillMaxSize().background(colors.background).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = back) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = colors.primaryText) }
            Text(FORGOTTEN_FAVORITES, style = ThemeProvider.typography.sectionTitle, fontWeight = FontWeight.Bold,
                color = colors.primaryText)
        }
        val empty = when {
            liked.isEmpty() -> "Like a song to add it to your favorites."
            localOnly -> "No matching favorites on this device. Try a shorter period or turn off Local Only mode."
            else -> "No matching favorites. Try a shorter period or like more songs."
        }
        MatchedTracks(padding, result?.songs, play, emptyMessage = empty, subtitle = { song ->
            result?.lastPlayed?.get(song.id)?.let { "Last played " + date.format(java.util.Date(it)) }
                ?: "No recent record"
        }) {
            Text("Liked songs last played at least $days days ago, oldest first. Songs outside your 100-track history appear last with no date.",
                color = colors.secondaryText)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(7, 30, 90).forEach { period ->
                    FilterChip(selected = days == period, onClick = { days = period }, label = { Text("$period days") },
                        colors = FilterChipDefaults.filterChipColors(labelColor = colors.primaryText,
                            selectedContainerColor = colors.accent, selectedLabelColor = colors.onAccent))
                }
            }
        }
    }
}

@Composable
private fun MatchedTracks(
    padding: PaddingValues, matches: List<OnlineSong>?, play: (OnlineSong, List<OnlineSong>) -> Unit,
    onDelete: (() -> Unit)? = null, emptyMessage: String = "No matching songs. Edit the rules or add music to your library.",
    subtitle: ((OnlineSong) -> String)? = null, header: @Composable () -> Unit
) {
    val colors = ThemeProvider.tokens
    LazyColumn(contentPadding = padding) {
        item {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                header()
                if (matches == null) LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 16.dp))
                else if (matches.isEmpty()) Text(emptyMessage,
                    Modifier.padding(vertical = 12.dp), color = colors.primaryText)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!matches.isNullOrEmpty()) {
                        Button({ play(matches.first(), matches) }, colors = ButtonDefaults.buttonColors(colors.accent, colors.onAccent)) {
                            Text("Play · ${matches.size}")
                        }
                        TextButton({ val queue = matches.shuffled(); play(queue.first(), queue) }) { Text("Shuffle", color = colors.accent) }
                    }
                    Spacer(Modifier.weight(1f))
                    if (onDelete != null) TextButton(onDelete) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                }
            }
        }
        if (matches != null) items(matches, key = { it.id }) { song ->
            Row(Modifier.fillMaxWidth().clickable { play(song, matches) }.padding(horizontal = 20.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                EmptyArtworkPlaceholder(Modifier.size(48.dp), song.artworkUrl, 8.dp, 22.dp)
                Column(Modifier.weight(1f)) {
                    Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis, color = colors.primaryText)
                    Text(song.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, color = colors.secondaryText,
                        style = MaterialTheme.typography.bodySmall)
                    if (subtitle != null) Text(subtitle(song), color = colors.secondaryText, style = MaterialTheme.typography.bodySmall)
                }
                Text(song.durationFormatted, color = colors.secondaryText, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
