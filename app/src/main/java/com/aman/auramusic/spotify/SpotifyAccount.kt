package com.aman.auramusic.spotify

import android.content.Context
import android.net.Uri
import androidx.browser.customtabs.CustomTabsClient
import androidx.browser.customtabs.CustomTabsIntent
import com.aman.auramusic.BuildConfig
import com.aman.auramusic.spotify.auth.EncryptedSpotifyCredentialStore
import com.aman.auramusic.spotify.auth.SpotifyAuthorization
import com.aman.auramusic.ui.applemusic.AppleMusicLibraryStore
import com.spotify.android.appremote.api.ConnectionParams
import com.spotify.android.appremote.api.Connector
import com.spotify.android.appremote.api.ContentApi
import com.spotify.android.appremote.api.SpotifyAppRemote
import com.spotify.protocol.client.CallResult
import com.spotify.protocol.types.ListItems
import com.spotify.protocol.types.ListItem
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal data class SpotifyFeed(
    val connected: Boolean = false,
    val busy: Boolean = false,
    val message: String = "",
    val recommendations: List<SpotifyPlaylist> = emptyList(),
    val library: List<SpotifyPlaylist> = emptyList()
)

internal fun SpotifyPlaylist.isSavedMix(): Boolean =
    ownerId == "spotify" && (name in setOf("Discover Weekly", "Release Radar", "On Repeat", "Repeat Rewind", "Daylist")
        || name.matches(Regex("Daily Mix [0-9]+")) || name.endsWith(" Mix") && description.contains("made for you", true))

internal object SpotifyAccount {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val clientId = BuildConfig.SPOTIFY_CLIENT_ID
    private val api by lazy { SpotifyApiClient() }
    private val state = MutableStateFlow(SpotifyFeed())
    val feed = state.asStateFlow()
    private val back = MutableStateFlow(false)
    val returned = back.asStateFlow()
    fun consumeReturn() { back.value = false }
    private var auth: SpotifyAuthTokens? = null
    private var job: Job? = null

    fun logout(context: Context) {
        job?.cancel()
        auth = null
        EncryptedSpotifyCredentialStore(context).deletePendingAuthorization()
        state.value = SpotifyFeed()
    }

    fun browser(context: Context) {
        if (AppleMusicLibraryStore.loadLocalOnlyMode(context)) return
        val activeClientId = SpotifyManager.effectiveClientId(context)
        if (!activeClientId.matches(Regex("[a-fA-F0-9]{32}"))) {
            state.value = state.value.copy(
                message = "Spotify Client ID is invalid. Tap Client ID below and enter a valid 32-character ID from your Spotify Developer Dashboard."
            )
            return
        }
        val store = EncryptedSpotifyCredentialStore(context)
        val pending = SpotifyAuthorization.create(isReconnect = true).copy(flow = "account")
        runCatching {
            store.savePendingAuthorization(pending)
            val url = SpotifyPkce.buildAuthorizeUrl(activeClientId, pending.state,
                pending.challenge, scope = "playlist-read-private", showDialog = true)
            val tab = CustomTabsIntent.Builder()
                .setInitialActivityHeightPx(context.resources.displayMetrics.heightPixels * 7 / 10,
                    CustomTabsIntent.ACTIVITY_HEIGHT_ADJUSTABLE)
                .setToolbarCornerRadiusDp(16).setColorScheme(CustomTabsIntent.COLOR_SCHEME_DARK)
                .setShowTitle(true).setShareState(CustomTabsIntent.SHARE_STATE_OFF).build()
            CustomTabsClient.getPackageName(context, null)?.let { tab.intent.setPackage(it) }
            tab.launchUrl(context, Uri.parse(url))
        }.onFailure {
            store.deletePendingAuthorization()
            state.value = state.value.copy(message = "Could not open the Spotify sign-in page.")
        }
    }

    fun callback(context: Context, uri: Uri) {
        val store = EncryptedSpotifyCredentialStore(context)
        val pending = store.readPendingAuthorization() ?: return
        if (!uri.isHierarchical || uri.getQueryParameters("state") != listOf(pending.state)) return
        val result = SpotifyPkce.parseCallback(uri.toString(), pending.state, pending.createdAtMillis)
        if (result == SpotifyCallbackResult.Ignore) return
        store.deletePendingAuthorization()
        if (AppleMusicLibraryStore.loadLocalOnlyMode(context)) return
        back.value = true
        if (result !is SpotifyCallbackResult.Success) {
            state.value = state.value.copy(message = "Spotify sign-in was cancelled or expired.")
            return
        }
        job?.cancel()
        state.value = SpotifyFeed(busy = true)
        job = scope.launch {
            try {
                val activeClientId = SpotifyManager.effectiveClientId(context)
                auth = api.exchangeAuthorizationCode(activeClientId, result.code, pending.verifier)
                loadSaved(activeClientId)
            } catch (e: CancellationException) { throw e }
            catch (e: SpotifyApiException) {
                state.value = SpotifyFeed(message = e.message.ifBlank { "Spotify sign-in failed. Try again." })
            }
            catch (_: Exception) { state.value = SpotifyFeed(message = "Spotify sign-in failed. Try again.") }
        }
    }

    private suspend fun loadSaved(activeClientId: String = clientId) {
        var tokens = auth ?: return
        try {
            if (tokens.isExpired()) {
                tokens = api.refreshAccessToken(activeClientId, tokens.refreshToken)
                auth = tokens
            }
            val (mixes, other) = api.getUserPlaylists(tokens.accessToken).partition { it.isSavedMix() }
            state.value = SpotifyFeed(connected = true, recommendations = mixes, library = other,
                message = if (mixes.isEmpty()) "No saved Spotify mixes found. Try recommendations from the Spotify app." else "")
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) {
            val forbidden = (e as? SpotifyApiException)?.isForbidden == true
            state.value = SpotifyFeed(connected = true, message = if (forbidden)
                "Signed in. Spotify denied playlist access. Try the Spotify app for recommendations."
                else "Could not load your saved playlists. Refresh or sign in again.")
        }
    }

    suspend fun tracks(playlist: SpotifyPlaylist): List<SpotifyTrack> {
        val saved = auth ?: return emptyList()
        val tracks = api.getPlaylistTracks(saved.accessToken, playlist.id)
        check(saved === auth)
        return tracks
    }

    fun refresh(context: Context) {
        if (state.value.busy || AppleMusicLibraryStore.loadLocalOnlyMode(context)) return
        if (auth == null) app(context) else {
            state.value = state.value.copy(busy = true)
            job = scope.launch { loadSaved() }
        }
    }

    fun app(context: Context) {
        if (state.value.busy || AppleMusicLibraryStore.loadLocalOnlyMode(context)) return
        val previous = state.value
        EncryptedSpotifyCredentialStore(context).deletePendingAuthorization()
        state.value = previous.copy(busy = true, message = "Connecting to Spotify…")
        job = scope.launch {
            var remote: SpotifyAppRemote? = null
            try {
                val playlists = withTimeoutOrNull(60000) {
                    val connection = connect(context)
                    remote = connection
                    val content = connection.contentApi
                    val items = content.getRecommendedContentItems(ContentApi.ContentType.DEFAULT).awaitItems()
                    val cards = items.mapNotNull { it.playlist() }.toMutableList()
                    for (group in items.filter { it.hasChildren && it.playlist() == null }.take(8)) {
                        val children = try { content.getChildrenOfItem(group, 20, 0).awaitItems() }
                            catch (e: CancellationException) { throw e }
                            catch (_: Exception) { emptyList() }
                        cards.addAll(children.mapNotNull { it.playlist() })
                    }
                    cards.distinctBy { it.id }
                } ?: error("Timed out")
                auth = null
                state.value = SpotifyFeed(connected = true, recommendations = playlists,
                    message = if (playlists.isEmpty()) "Spotify returned no recommended playlists." else "")
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                state.value = previous.copy(message = "Spotify app recommendations are unavailable. Try browser sign-in for saved mixes.")
            } finally {
                remote?.let { SpotifyAppRemote.disconnect(it) }
            }
        }
    }

    private suspend fun connect(context: Context): SpotifyAppRemote = suspendCancellableCoroutine { cont ->
        val params = ConnectionParams.Builder(SpotifyManager.effectiveClientId(context)).setRedirectUri(SpotifyConfig.REDIRECT_URI)
            .showAuthView(true).build()
        SpotifyAppRemote.connect(context, params, object : Connector.ConnectionListener {
            override fun onConnected(remote: SpotifyAppRemote) {
                if (cont.isActive) cont.resume(remote) else SpotifyAppRemote.disconnect(remote)
            }
            override fun onFailure(error: Throwable) {
                if (cont.isActive) cont.resumeWithException(error)
            }
        })
    }

    private suspend fun CallResult<ListItems>.awaitItems(): List<ListItem> = suspendCancellableCoroutine { cont ->
        setErrorCallback { if (cont.isActive) cont.resumeWithException(it) }
        setResultCallback { if (cont.isActive) cont.resume(it.items?.toList().orEmpty()) }
    }

    private fun ListItem.playlist(): SpotifyPlaylist? {
        val key = uri?.substringAfter("spotify:playlist:", "") ?: return null
        if (!key.matches(Regex("[a-zA-Z0-9]{22}")) || title.isNullOrBlank()) return null
        val image = imageUri?.raw.orEmpty()
        val cover = when {
            image.startsWith("spotify:image:") -> "https://i.scdn.co/image/" + image.substringAfterLast(':')
            image.startsWith("https://") -> image
            else -> ""
        }
        return SpotifyPlaylist(key, uri = uri, name = title, imageUrl = cover)
    }
}
