package com.aman.auramusic.ui.applemusic

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aman.auramusic.online.model.OnlineSong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal const val IMPORT_PENDING_PREFIX = "import_pending_"

internal fun isImportPendingSong(song: OnlineSong): Boolean =
    song.id.startsWith(IMPORT_PENDING_PREFIX)

private val YOUTUBE_RAW_ID_REGEX = Regex("^(PL|RDCLAK|VL|OLAK|MPREb_)[a-zA-Z0-9_-]{6,}$")

internal fun isYouTubeImportLink(url: String): Boolean {
    val trimmed = url.trim()
    val lower = trimmed.lowercase()
    return lower.contains("youtube.com/") || lower.contains("youtu.be/") || YOUTUBE_RAW_ID_REGEX.matches(trimmed)
}

internal fun isSpotifyImportLink(url: String): Boolean {
    val trimmed = url.trim()
    return trimmed.contains("spotify.com/", ignoreCase = true) ||
        trimmed.startsWith("spotify:", ignoreCase = true) ||
        trimmed.contains("spotify.link/", ignoreCase = true) ||
        SpotifyPlaylistSource.id(trimmed) != null
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SpotifyPlaylistImport(
    defaultApple: Boolean,
    initialLink: String = "",
    initialTitle: String = "",
    close: () -> Unit,
    onOpenLink: (url: String, customTitle: String) -> Unit,
    onOpenList: (list: ImportList, isApple: Boolean, customTitle: String) -> Unit
) {
    val provider = if (defaultApple) "Apple Music" else "Spotify"
    val accent = if (defaultApple) Color(0xFFFF6175) else Color(0xFF1ED760)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var link by remember { mutableStateOf(initialLink) }
    var customTitle by remember { mutableStateOf(initialTitle) }
    var error by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var choices by remember { mutableStateOf(emptyList<ImportList>()) }

    fun submitLink() {
        val url = link.trim()
        val recognized = applePlaylistLink(url) != null ||
            isSpotifyImportLink(url) ||
            isYouTubeImportLink(url)
        if (!recognized) {
            error = "Use a Spotify, Apple Music, or YouTube playlist link."
            return
        }
        val title = customTitle.trim()
        close()
        onOpenLink(url, title)
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        loading = true
        error = ""
        scope.launch {
            try {
                val loaded = withContext(Dispatchers.IO) {
                    if (defaultApple) {
                        listOf(checkNotNull(context.contentResolver.openInputStream(uri)).use { readAppleExport(it) })
                    } else {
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
                val single = loaded.singleOrNull()
                if (single != null) {
                    val requested = customTitle.trim()
                    close()
                    onOpenList(single, defaultApple, requested)
                } else if (loaded.isNotEmpty()) {
                    choices = loaded
                } else {
                    error = "No playlists found in that file."
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                error = if (defaultApple) {
                    "Couldn't read that file. Choose an Apple Music XML playlist export (up to 8 MB)."
                } else {
                    "Couldn't read that file. Choose Playlist1.json or YourLibrary.json from your Spotify export."
                }
            } finally {
                loading = false
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = close,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color(0xFF191919),
        contentColor = Color.White
    ) {
        if (choices.isNotEmpty()) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Choose a playlist", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Songs open inside the playlist view and match automatically.", color = Color.LightGray)
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(choices) { option ->
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    close()
                                    onOpenList(option, defaultApple, "")
                                }
                                .padding(vertical = 12.dp)
                        ) {
                            Text(option.title, fontWeight = FontWeight.SemiBold, color = Color.White)
                            Text("${option.tracks.size} tracks", style = MaterialTheme.typography.bodySmall, color = Color.LightGray)
                        }
                        HorizontalDivider(color = Color.DarkGray)
                    }
                }
                TextButton(close, Modifier.fillMaxWidth()) { Text("Cancel", color = Color.LightGray) }
            }
        } else {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("Open playlist from $provider", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                    "Paste a Spotify, Apple Music, or YouTube link. It opens like a normal playlist and matches songs automatically in the background.",
                    color = Color.LightGray
                )
                OutlinedTextField(
                    value = link,
                    onValueChange = { link = it; error = "" },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Playlist link") },
                    singleLine = true,
                    enabled = !loading,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedLabelColor = Color.White,
                        unfocusedLabelColor = Color.LightGray,
                        focusedBorderColor = accent
                    )
                )
                OutlinedTextField(
                    value = customTitle,
                    onValueChange = { customTitle = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Name (optional)") },
                    singleLine = true,
                    enabled = !loading,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedLabelColor = Color.White,
                        unfocusedLabelColor = Color.LightGray,
                        focusedBorderColor = accent
                    )
                )
                if (loading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = accent)
                if (error.isNotBlank()) Text(error, color = Color(0xFFFFB4AB))
                Button(
                    onClick = ::submitLink,
                    enabled = !loading && link.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = Color.Black,
                        disabledContainerColor = Color.DarkGray,
                        disabledContentColor = Color.LightGray
                    )
                ) {
                    Text("Open playlist", fontWeight = FontWeight.SemiBold)
                }
                HorizontalDivider(color = Color.DarkGray)
                Text(
                    if (defaultApple) {
                        "Or pick an XML playlist export from Music on Mac or iTunes."
                    } else {
                        "Or pick Playlist1.json / YourLibrary.json from your Spotify data export."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.LightGray
                )
                OutlinedButton(
                    onClick = { picker.launch(arrayOf("*/*")) },
                    enabled = !loading,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Choose $provider file", color = Color.White)
                }
                TextButton(close, Modifier.fillMaxWidth()) { Text("Cancel", color = Color.LightGray) }
            }
        }
    }
}
