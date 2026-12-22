package com.aman.auramusic.ui.applemusic

import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.background
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.sp
import com.aman.auramusic.spotify.SpotifyAccount
import com.spotify.android.appremote.api.SpotifyAppRemote
import com.aman.auramusic.R
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.aman.auramusic.spotify.SpotifyLibraryDialog
import com.aman.auramusic.spotify.SpotifyManager
import com.aman.auramusic.spotify.SpotifyPlaylist
import com.aman.auramusic.ui.theme.engine.ThemeTokens

// Keep previously downloaded metadata accessible until the user removes it.
@Composable
internal fun SpotifyConnectionRow(tokens: ThemeTokens, offline: Boolean,
    onImportSpotifyPlaylist: (SpotifyPlaylist) -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { SpotifyManager.initialize(context) }
    val state by SpotifyManager.state.collectAsState()
    var browse by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    if (!offline && state.lastSyncedAtMs > 0) {
        HorizontalDivider(color = tokens.divider)
        ExhaleValueRow("Saved Spotify library", "Browse", tokens) { browse = true }
        if (browse) SpotifyLibraryDialog(state = state, tokens = tokens,
            onDismiss = { browse = false },
            onImportPlaylist = { browse = false; onImportSpotifyPlaylist(it) })
    }
    if (state.requiresReconnect || state.lastSyncedAtMs > 0) {
        HorizontalDivider(color = tokens.divider)
        ExhaleValueRow("Previous Spotify account", "Remove", tokens) { confirm = true }
        if (confirm) AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Remove Spotify account from Aura?") },
            text = { Text("This clears the old sign-in and cached Spotify library. Playlists already imported into Aura will stay.") },
            confirmButton = { TextButton(onClick = {
                confirm = false
                SpotifyManager.disconnect(context)
            }) { Text("Remove") } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } }
        )
    }
}


@Composable
internal fun SpotifyPage(
    tokens: ThemeTokens, padding: PaddingValues,
    importFile: () -> Unit, onImport: (SpotifyPlaylist) -> Unit
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
        .padding(bottom = padding.calculateBottomPadding() + 40.dp)) {
        Text("Spotify", Modifier.padding(18.dp, 22.dp, 18.dp, 24.dp), fontSize = 36.sp,
            fontWeight = FontWeight.Bold, color = tokens.primaryText)
        SpotifyDashboard(tokens, importFile, onImport)
    }
}

@Composable
private fun SpotifyDashboard(tokens: ThemeTokens, importFile: () -> Unit,
    onImport: (SpotifyPlaylist) -> Unit) {
    val context = LocalContext.current
    val feed by SpotifyAccount.feed.collectAsState()
    val installed = remember(context) { SpotifyAppRemote.isSpotifyInstalled(context) }
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf("") }
    var showClientIdDialog by remember { mutableStateOf(false) }
    var clientIdInput by remember { mutableStateOf(SpotifyManager.effectiveClientId(context)) }
    fun preview(playlist: SpotifyPlaylist) {
        if (pending) return
        pending = true
        failure = ""
        scope.launch {
            try {
                val tracks = SpotifyAccount.tracks(playlist)
                if (tracks.isEmpty()) onImport(playlist)
                else onImport(playlist.copy(tracks = tracks, tracksLoaded = true))
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { failure = "Spotify did not return this playlist. Open it in Spotify to listen." }
            finally { pending = false }
        }
    }
    Text("Spotify Account", Modifier.padding(start = 32.dp, bottom = 8.dp), color = tokens.secondaryText)
    var refresh by rememberSaveable { mutableIntStateOf(0) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).background(tokens.cardBackground, RoundedCornerShape(24.dp))
        .padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(R.drawable.aura_spotify_logo), null, Modifier.size(28.dp), tint = Color(0xff1ed760))
        Text(if (feed.connected) "Connected" else "Spotify", Modifier.weight(1f).padding(horizontal = 12.dp),
            color = tokens.accent, fontWeight = FontWeight.Bold)
        OutlinedButton(onClick = {
            failure = ""
            if (feed.connected) SpotifyAccount.logout(context) else SpotifyAccount.browser(context)
        }, enabled = !feed.busy) { Text(if (feed.connected) "Log out" else "Log in", color = tokens.primaryText) }
    }
    if (installed) TextButton(onClick = { failure = ""; SpotifyAccount.app(context) },
        enabled = !feed.busy, modifier = Modifier.padding(start = 12.dp)) {
        Text("Get recommendations from Spotify app", color = tokens.accent)
    }
    TextButton(onClick = {
        clientIdInput = SpotifyManager.effectiveClientId(context)
        showClientIdDialog = true
    }, modifier = Modifier.padding(start = 12.dp)) {
        Text("Configure Spotify Client ID", color = tokens.secondaryText, fontSize = 12.5.sp)
    }
    if (showClientIdDialog) {
        AlertDialog(
            onDismissRequest = { showClientIdDialog = false },
            title = { Text("Spotify Client ID") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Enter the 32-character Client ID from your Spotify Developer Dashboard app. Make sure the Redirect URI below is registered there.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = clientIdInput,
                        onValueChange = { clientIdInput = it.trim() },
                        label = { Text("Client ID") },
                        supportingText = { Text("Redirect URI: auramusic://callback") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    SpotifyManager.saveCustomClientId(context, clientIdInput)
                    showClientIdDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showClientIdDialog = false }) { Text("Cancel") }
            }
        )
    }
    if (feed.busy || pending) LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.dp))
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text("Made for you", Modifier.weight(1f), fontSize = 21.sp, color = tokens.primaryText, fontWeight = FontWeight.Bold)
        TextButton({ refresh++; failure = ""; if (feed.connected) SpotifyAccount.refresh(context) }, enabled = !feed.busy) {
            Text("Refresh playlists", color = tokens.primaryText)
        }
    }
    val notice = failure.ifBlank { feed.message }.ifBlank {
        if (feed.connected || feed.busy) "" else "Log in to see saved mixes, or use the Spotify app for recommendations."
    }
    if (notice.isNotBlank()) Text(notice, Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        color = tokens.secondaryText, style = MaterialTheme.typography.bodyMedium)
    if (feed.recommendations.isNotEmpty()) SpotifyShelf("From your Spotify account", feed.recommendations, tokens, ::preview)
    if (feed.library.isNotEmpty()) SpotifyShelf("Your Spotify playlists", feed.library, tokens, ::preview)
    PublicPicks(tokens, refresh, onImport)
    Text("Playlists", Modifier.padding(start = 32.dp, top = 20.dp, bottom = 8.dp), color = tokens.secondaryText)
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).background(tokens.cardBackground, RoundedCornerShape(22.dp))) {
    ExhaleValueRow("Import from Spotify", "Link or file", tokens, importFile)
    SpotifyConnectionRow(tokens, false, onImport)
    }
    Text("Import a public playlist link or select Playlist1.json or YourLibrary.json from your Spotify export. Review matched songs before saving.", Modifier.padding(20.dp), color = tokens.secondaryText, style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun PublicPicks(tokens: ThemeTokens, refresh: Int, onImport: (SpotifyPlaylist) -> Unit) {
    val picks = remember(refresh) { mutableStateListOf<Pair<SpotifyPlaylist, ImportList>>() }
    var complete by remember(refresh) { mutableStateOf(false) }
    LaunchedEffect(refresh) {
        listOf("37i9dQZF1DXcBWIGoYBM5M", "37i9dQZF1DX4WYpdgoIcn6", "37i9dQZF1DX4JAvHpjipBk", "37i9dQZF1DX0XUsuxWHRQd",
            "37i9dQZF1DX0XUfTFmNBRM", "37i9dQZF1DX1i3hvzHpcQV").chunked(3).forEach { batch ->
            batch.map { id -> async(Dispatchers.IO) {
                runCatching { SpotifyPlaylistSource.preview("spotify:playlist:" + id) }.getOrNull()?.let { preview ->
                    SpotifyPlaylist(id, name = preview.title, imageUrl = preview.artwork, trackCount = preview.tracks.size) to preview
                }
            } }.awaitAll().filterNotNull().forEach { picks.add(it) }
        }
        complete = true
    }
    if (picks.isNotEmpty()) SpotifyShelf("Public Spotify picks", picks.map { it.first }, tokens, onImport)
    else if (complete) Text("Spotify previews are unavailable. Tap Refresh playlists to retry.", Modifier.padding(16.dp), color = tokens.secondaryText)
    else LinearProgressIndicator(Modifier.fillMaxWidth().padding(16.dp))
}

@Composable
private fun SpotifyShelf(title: String, playlists: List<SpotifyPlaylist>, tokens: ThemeTokens,
    select: (SpotifyPlaylist) -> Unit) {
    Text(title, Modifier.padding(start = 16.dp, top = 12.dp), color = tokens.primaryText,
        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    LazyRow(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(playlists, key = { it.id }) { item ->
            Surface(onClick = { select(item) }, modifier = Modifier.width(148.dp),
                shape = RoundedCornerShape(18.dp), color = tokens.cardBackground) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AsyncImage(item.imageUrl, null, Modifier.fillMaxWidth().aspectRatio(1f)
                        .clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop)
                    Text(item.name, color = tokens.primaryText, fontWeight = FontWeight.SemiBold,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(item.ownerName.ifBlank { "Tap to import" }, color = tokens.secondaryText,
                        style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

