package com.aman.auramusic.ui.applemusic

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.aman.auramusic.R
import com.aman.auramusic.spotify.SpotifyAccount
import com.aman.auramusic.spotify.SpotifyLibraryDialog
import com.aman.auramusic.spotify.SpotifyManager
import com.aman.auramusic.spotify.SpotifyPlaylist
import com.aman.auramusic.ui.theme.engine.ThemeTokens
import com.spotify.android.appremote.api.SpotifyAppRemote
import kotlinx.coroutines.*

private val SpotifyGreen = Color(0xFF1ED760)

@Composable
internal fun SpotifyConnectionRow(
    tokens: ThemeTokens,
    offline: Boolean,
    onImportSpotifyPlaylist: (SpotifyPlaylist) -> Unit
) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { SpotifyManager.initialize(context) }
    val state by SpotifyManager.state.collectAsState()
    var browse by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    if (!offline && state.lastSyncedAtMs > 0) {
        HorizontalDivider(color = tokens.divider)
        AuraMusicValueRow("Saved Spotify library", "Browse", tokens) { browse = true }
        if (browse) {
            SpotifyLibraryDialog(
                state = state,
                tokens = tokens,
                onDismiss = { browse = false },
                onImportPlaylist = { browse = false; onImportSpotifyPlaylist(it) }
            )
        }
    }
    if (state.requiresReconnect || state.lastSyncedAtMs > 0) {
        HorizontalDivider(color = tokens.divider)
        AuraMusicValueRow("Previous Spotify account", "Remove", tokens) { confirm = true }
        if (confirm) {
            AlertDialog(
                onDismissRequest = { confirm = false },
                containerColor = tokens.cardBackground,
                titleContentColor = tokens.primaryText,
                textContentColor = tokens.secondaryText,
                title = { Text("Remove Spotify account from Aura?") },
                text = { Text("This clears the old sign-in and cached Spotify library. Playlists already imported into Aura will stay.") },
                confirmButton = {
                    TextButton(onClick = {
                        confirm = false
                        SpotifyManager.disconnect(context)
                    }) { Text("Remove", color = tokens.accent) }
                },
                dismissButton = {
                    TextButton(onClick = { confirm = false }) { Text("Cancel", color = tokens.secondaryText) }
                }
            )
        }
    }
}

@Composable
internal fun SpotifyPage(
    tokens: ThemeTokens,
    padding: PaddingValues,
    importFile: () -> Unit,
    onImport: (SpotifyPlaylist) -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = padding.calculateBottomPadding() + 40.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 4.dp)) {
            Text(
                text = "Spotify",
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
                color = tokens.primaryText
            )
            Text(
                text = "Connect to browse your library & import playlists",
                fontSize = 13.5.sp,
                color = tokens.secondaryText
            )
        }
        SpotifyDashboard(tokens, importFile, onImport)
    }
}

@Composable
private fun SpotifyDashboard(
    tokens: ThemeTokens,
    importFile: () -> Unit,
    onImport: (SpotifyPlaylist) -> Unit
) {
    val context = LocalContext.current
    val feed by SpotifyAccount.feed.collectAsState()
    val installed = remember(context) { SpotifyAppRemote.isSpotifyInstalled(context) }
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf("") }
    var showClientIdDialog by remember { mutableStateOf(false) }
    var clientIdInput by remember { mutableStateOf(SpotifyManager.effectiveClientId(context)) }
    var refresh by rememberSaveable { mutableIntStateOf(0) }

    val busy = feed.busy || pending
    val spinTransition = rememberInfiniteTransition(label = "spotify-refresh-spin")
    val refreshAngle by spinTransition.animateFloat(
        initialValue = 0f,
        targetValue = if (busy) 360f else 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spotify-refresh-angle"
    )

    fun preview(playlist: SpotifyPlaylist) {
        if (pending) return
        pending = true
        failure = ""
        scope.launch {
            try {
                val tracks = SpotifyAccount.tracks(playlist)
                if (tracks.isEmpty()) onImport(playlist)
                else onImport(playlist.copy(tracks = tracks, tracksLoaded = true))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failure = "Spotify did not return this playlist. Try importing via link or export file."
            } finally {
                pending = false
            }
        }
    }

    // Account section (AuraMusic IosSettingsGroup style)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "SPOTIFY ACCOUNT",
            modifier = Modifier.padding(horizontal = 24.dp),
            color = tokens.secondaryText,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.6.sp
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(tokens.cardBackground)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(SpotifyGreen.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.aura_spotify_logo),
                        contentDescription = null,
                        modifier = Modifier.size(26.dp),
                        tint = SpotifyGreen
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (feed.connected) "Spotify Connected" else "Connect Spotify",
                        color = if (feed.connected) SpotifyGreen else tokens.primaryText,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when {
                            busy -> "Syncing with Spotify…"
                            feed.connected -> "Ready to import playlists"
                            else -> "Not connected · Playlist import only"
                        },
                        color = tokens.secondaryText,
                        fontSize = 12.5.sp,
                        maxLines = 2
                    )
                }
                Button(
                    onClick = {
                        failure = ""
                        if (feed.connected) SpotifyAccount.logout(context)
                        else SpotifyAccount.browser(context)
                    },
                    enabled = !feed.busy,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (feed.connected) tokens.background.copy(alpha = 0.7f) else SpotifyGreen,
                        contentColor = if (feed.connected) tokens.primaryText else Color.Black
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = if (feed.connected) "Log out" else "Log in",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.5.sp
                    )
                }
            }
            if (installed) {
                HorizontalDivider(Modifier.padding(start = 72.dp), color = tokens.divider)
                AuraMusicValueRow(
                    title = "Connect via Spotify app",
                    value = "Recommendations  ›",
                    tokens = tokens
                ) {
                    failure = ""
                    SpotifyAccount.app(context)
                }
            }
        }
        if (busy) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .clip(CircleShape),
                color = SpotifyGreen,
                trackColor = tokens.divider
            )
        }
    }

    val notice = failure.ifBlank { feed.message }
    if (notice.isNotBlank()) {
        Text(
            text = notice,
            modifier = Modifier.padding(horizontal = 20.dp),
            color = if (failure.isNotBlank()) tokens.accent else tokens.secondaryText,
            fontSize = 13.sp
        )
    }

    // Playlists & Actions group (AuraMusic style)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "PLAYLISTS & IMPORT",
            modifier = Modifier.padding(horizontal = 24.dp),
            color = tokens.secondaryText,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.6.sp
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(tokens.cardBackground)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = importFile)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Rounded.Link, null, tint = SpotifyGreen, modifier = Modifier.size(22.dp))
                Column(Modifier.weight(1f)) {
                    Text("Import from Spotify", color = tokens.primaryText, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    Text("Paste playlist link or select JSON export", color = tokens.secondaryText, fontSize = 12.5.sp)
                }
                Text("Open  ›", color = tokens.secondaryText, fontSize = 13.5.sp)
            }
            HorizontalDivider(Modifier.padding(start = 50.dp), color = tokens.divider)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !busy) {
                        refresh++
                        failure = ""
                        if (feed.connected) SpotifyAccount.refresh(context)
                    }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    tint = tokens.primaryText,
                    modifier = Modifier
                        .size(22.dp)
                        .graphicsLayer { rotationZ = if (busy) refreshAngle else 0f }
                )
                Text(
                    text = "Refresh playlists",
                    color = tokens.primaryText,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f)
                )
                if (feed.library.isNotEmpty()) {
                    Text("${feed.library.size} found", color = tokens.secondaryText, fontSize = 13.sp)
                }
            }
            HorizontalDivider(Modifier.padding(start = 50.dp), color = tokens.divider)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        clientIdInput = SpotifyManager.effectiveClientId(context)
                        showClientIdDialog = true
                    }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Rounded.Settings, null, tint = tokens.secondaryText, modifier = Modifier.size(22.dp))
                Text(
                    text = "Configure Client ID",
                    color = tokens.primaryText,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f)
                )
                Text("Developer  ›", color = tokens.secondaryText, fontSize = 13.sp)
            }
            SpotifyConnectionRow(tokens, false, onImport)
        }
    }

    if (feed.recommendations.isNotEmpty()) {
        SpotifyShelf("From your Spotify account", feed.recommendations, tokens, ::preview)
    }
    if (feed.library.isNotEmpty()) {
        SpotifyShelf("Your Spotify playlists", feed.library, tokens, ::preview)
    }
    PublicPicks(tokens, refresh, onImport)

    // AuraMusic-style info note explaining import-only behavior
    Row(
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = Icons.Rounded.Info,
            contentDescription = null,
            tint = tokens.secondaryText,
            modifier = Modifier.padding(top = 2.dp).size(18.dp)
        )
        Text(
            text = "Aura Music does not stream audio from Spotify. Connecting lets you showcase your account, browse playlists, and import tracks to play through Aura Music.",
            color = tokens.secondaryText,
            fontSize = 12.5.sp,
            lineHeight = 18.sp
        )
    }

    if (showClientIdDialog) {
        AlertDialog(
            onDismissRequest = { showClientIdDialog = false },
            containerColor = tokens.cardBackground,
            titleContentColor = tokens.primaryText,
            textContentColor = tokens.secondaryText,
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
                }) { Text("Save", color = SpotifyGreen) }
            },
            dismissButton = {
                TextButton(onClick = { showClientIdDialog = false }) {
                    Text("Cancel", color = tokens.secondaryText)
                }
            }
        )
    }
}

@Composable
private fun PublicPicks(tokens: ThemeTokens, refresh: Int, onImport: (SpotifyPlaylist) -> Unit) {
    val picks = remember(refresh) { mutableStateListOf<Pair<SpotifyPlaylist, ImportList>>() }
    var complete by remember(refresh) { mutableStateOf(false) }
    LaunchedEffect(refresh) {
        listOf(
            "37i9dQZF1DXcBWIGoYBM5M", "37i9dQZF1DX4WYpdgoIcn6", "37i9dQZF1DX4JAvHpjipBk",
            "37i9dQZF1DX0XUsuxWHRQd", "37i9dQZF1DX0XUfTFmNBRM", "37i9dQZF1DX1i3hvzHpcQV"
        ).chunked(3).forEach { batch ->
            batch.map { id ->
                async(Dispatchers.IO) {
                    runCatching { SpotifyPlaylistSource.preview("spotify:playlist:$id") }.getOrNull()?.let { preview ->
                        SpotifyPlaylist(id, name = preview.title, imageUrl = preview.artwork, trackCount = preview.tracks.size) to preview
                    }
                }
            }.awaitAll().filterNotNull().forEach { picks.add(it) }
        }
        complete = true
    }
    if (picks.isNotEmpty()) {
        SpotifyShelf("Public Spotify picks", picks.map { it.first }, tokens, onImport)
    } else if (complete) {
        Text(
            "Spotify previews are unavailable. Tap Refresh playlists to retry.",
            Modifier.padding(horizontal = 20.dp),
            color = tokens.secondaryText,
            fontSize = 13.sp
        )
    } else {
        LinearProgressIndicator(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).clip(CircleShape),
            color = SpotifyGreen,
            trackColor = tokens.divider
        )
    }
}

@Composable
private fun SpotifyShelf(
    title: String,
    playlists: List<SpotifyPlaylist>,
    tokens: ThemeTokens,
    select: (SpotifyPlaylist) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            modifier = Modifier.padding(horizontal = 20.dp),
            color = tokens.primaryText,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(playlists, key = { it.id }) { item ->
                Surface(
                    onClick = { select(item) },
                    modifier = Modifier.width(150.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = tokens.cardBackground
                ) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AsyncImage(
                            model = item.imageUrl,
                            contentDescription = item.name,
                            modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(12.dp)),
                            contentScale = ContentScale.Crop
                        )
                        Text(
                            text = item.name,
                            color = tokens.primaryText,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = item.ownerName.ifBlank { "Tap to import" },
                            color = tokens.secondaryText,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
