package com.aman.auramusic.spotify

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.browser.customtabs.CustomTabsIntent
import com.aman.auramusic.BuildConfig
import com.aman.auramusic.spotify.auth.EncryptedSpotifyCredentialStore
import com.aman.auramusic.spotify.auth.SpotifyAuthException
import com.aman.auramusic.spotify.auth.SpotifyAuthFailure
import com.aman.auramusic.spotify.auth.SpotifyAuthorization
import com.aman.auramusic.spotify.auth.SpotifyCredentialPurpose
import com.aman.auramusic.spotify.auth.SpotifyOAuthApi
import com.aman.auramusic.spotify.auth.SpotifySessionState
import com.aman.auramusic.spotify.auth.SpotifyTokenSession
import com.aman.auramusic.spotify.auth.parseSpotifyAuthCallback
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object SpotifyManager {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val oauthApi = SpotifyOAuthApi()
    private val apiClient = SpotifyApiClient()

    private val _state = MutableStateFlow(SpotifyUiState())
    val state: StateFlow<SpotifyUiState> = _state.asStateFlow()

    @Volatile
    private var credentialStore: EncryptedSpotifyCredentialStore? = null

    @Volatile
    private var catalogSession: SpotifyTokenSession? = null

    @Volatile
    private var libraryCache: SpotifyLibraryCache? = null

    private var activeSyncJob: Job? = null
    private var activeAuthJob: Job? = null

    private fun ensureComponents(context: Context): Triple<EncryptedSpotifyCredentialStore, SpotifyTokenSession, SpotifyLibraryCache> {
        val app = context.applicationContext
        val store = credentialStore ?: synchronized(this) {
            credentialStore ?: EncryptedSpotifyCredentialStore(app).also { credentialStore = it }
        }
        val session = catalogSession ?: synchronized(this) {
            catalogSession ?: SpotifyTokenSession(
                credentials = store,
                authorization = oauthApi,
                purpose = SpotifyCredentialPurpose.CATALOG
            ).also { catalogSession = it }
        }
        val cache = libraryCache ?: synchronized(this) {
            libraryCache ?: SpotifyLibraryCache(app).also { libraryCache = it }
        }
        return Triple(store, session, cache)
    }

    fun initialize(context: Context) {
        val (_, session, cache) = ensureComponents(context)
        if (_state.value.isInitialized) return
        scope.launch {
            val (sessionState, grantedScope, snapshot) = withContext(Dispatchers.IO) {
                runCatching { session.restore() }
                val st = session.state.value
                val sc = runCatching { session.currentScope() }.getOrDefault("")
                Triple(st, sc, cache.load())
            }
            val connected = sessionState is SpotifySessionState.SignedIn
            val storageFailed = sessionState is SpotifySessionState.Failed &&
                sessionState.reason == SpotifyAuthFailure.STORAGE
            SpotifyOfflineMode.setNoSession(!connected)
            val capabilities = SpotifyAccountCapabilities.from(snapshot.profile, grantedScope, connected)
            _state.update {
                it.copy(
                    isInitialized = true,
                    isConnected = connected,
                    requiresReconnect = storageFailed,
                    profile = snapshot.profile,
                    capabilities = capabilities,
                    library = snapshot,
                    lastSyncedAtMs = snapshot.lastSyncedAtMs,
                    errorMessage = if (storageFailed) {
                        "Saved Spotify session could not be unlocked. Please reconnect."
                    } else {
                        ""
                    },
                    statusMessage = when {
                        connected && snapshot.lastSyncedAtMs > 0L -> "Synced"
                        connected -> "Connected"
                        else -> ""
                    }
                )
            }
        }
    }

    fun effectiveClientId(context: Context): String {
        val (store, _, _) = ensureComponents(context)
        return store.readCustomClientId().ifBlank { BuildConfig.SPOTIFY_CLIENT_ID }.trim()
    }

    fun saveCustomClientId(context: Context, clientId: String) {
        val (store, _, _) = ensureComponents(context)
        store.saveCustomClientId(clientId)
    }

    fun startAuthorization(context: Context, reconnect: Boolean = false): Result<Unit> {
        val clientId = effectiveClientId(context)
        if (!clientId.matches(Regex("[a-fA-F0-9]{32}"))) {
            val msg = "Spotify Client ID is invalid. Enter a valid 32-character Client ID from your Spotify Developer Dashboard."
            _state.update { it.copy(isConnecting = false, errorMessage = msg) }
            return Result.failure(IllegalArgumentException(msg))
        }
        val (store, _, _) = ensureComponents(context)
        val authorization = SpotifyAuthorization.create(isReconnect = reconnect)
        val authorizeUrl = SpotifyPkce.buildAuthorizeUrl(
            clientId = clientId,
            state = authorization.state,
            codeChallenge = authorization.challenge,
            redirectUri = SpotifyConfig.REDIRECT_URI,
            scope = SpotifyConfig.SCOPE_STRING,
            showDialog = reconnect
        )
        store.savePendingAuthorization(authorization)
        val uri = Uri.parse(authorizeUrl)
        return runCatching {
            launchAuthUri(context, uri)
            _state.update { it.copy(errorMessage = "", statusMessage = "Opening Spotify sign-in…") }
        }.onFailure {
            store.deletePendingAuthorization()
            _state.update {
                it.copy(
                    isConnecting = false,
                    errorMessage = "Could not open Spotify sign-in. Check that a browser is installed."
                )
            }
        }
    }

    private fun launchAuthUri(context: Context, uri: Uri) {
        val customTabsOpened = runCatching {
            val customTabsIntent = CustomTabsIntent.Builder()
                .setShowTitle(true)
                .build()
            if (context !is android.app.Activity) {
                customTabsIntent.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            customTabsIntent.launchUrl(context, uri)
        }.isSuccess
        if (!customTabsOpened) {
            val browserIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
                if (context !is android.app.Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(browserIntent)
        }
    }

    fun handleCallback(context: Context, uri: Uri): Boolean {
        if (uri.scheme != SpotifyConfig.REDIRECT_SCHEME || uri.encodedAuthority != SpotifyConfig.REDIRECT_HOST) {
            return false
        }
        val (store, session, _) = ensureComponents(context)
        initialize(context)
        val pending = store.readPendingAuthorization() ?: return false
        if (pending.flow != "manager") return false
        val ageMs = System.currentTimeMillis() - pending.createdAtMillis
        if (ageMs !in 0L..SpotifyConfig.PENDING_AUTH_TTL_MS) {
            store.deletePendingAuthorization()
            _state.update {
                it.copy(
                    isConnecting = false,
                    errorMessage = "Spotify sign-in expired. Please try again."
                )
            }
            return true
        }
        val callback = parseSpotifyAuthCallback(uri.toString(), pending.state)
        if (callback == null) {
            _state.update {
                it.copy(
                    isConnecting = false,
                    errorMessage = "This reply does not match the latest sign-in. Please retry."
                )
            }
            return true
        }
        store.deletePendingAuthorization()
        if (!callback.error.isNullOrBlank()) {
            val friendly = when (callback.error) {
                "access_denied" -> "Spotify sign-in was cancelled."
                else -> "Spotify did not grant access (${callback.error}). Please try again."
            }
            _state.update {
                it.copy(isConnecting = false, errorMessage = friendly, statusMessage = "")
            }
            return true
        }
        val code = callback.code ?: return true
        if (activeAuthJob?.isActive == true) return true
        val app = context.applicationContext
        _state.update {
            it.copy(
                isConnecting = true,
                requiresReconnect = false,
                errorMessage = "",
                statusMessage = "Connecting to Spotify…"
            )
        }
        activeAuthJob = scope.launch {
            try {
                val activeClientId = effectiveClientId(app)
                val tokens = oauthApi.exchange(
                    clientId = activeClientId,
                    code = code,
                    verifier = pending.verifier,
                    redirectUri = SpotifyConfig.REDIRECT_URI
                )
                session.accept(tokens)
                SpotifyOfflineMode.setNoSession(false)
                _state.update {
                    it.copy(
                        isConnected = true,
                        isConnecting = false,
                        requiresReconnect = false,
                        capabilities = SpotifyAccountCapabilities.from(it.profile, tokens.scope, true),
                        errorMessage = "",
                        statusMessage = "Connected"
                    )
                }
                Toast.makeText(app, "Spotify connected", Toast.LENGTH_SHORT).show()
                syncLibrary(app)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: SpotifyAuthException) {
                val message = authFailureMessage(error.reason)
                _state.update {
                    it.copy(isConnecting = false, errorMessage = message, statusMessage = "")
                }
            } catch (_: Exception) {
                _state.update {
                    it.copy(
                        isConnecting = false,
                        errorMessage = "Authorization failed. Please try again.",
                        statusMessage = ""
                    )
                }
            }
        }
        return true
    }

    suspend fun getValidAccessToken(context: Context, forceRefresh: Boolean = false): String {
        val (_, session, _) = ensureComponents(context)
        return try {
            session.accessToken(forceRefresh = forceRefresh).also {
                SpotifyOfflineMode.setNoSession(false)
            }
        } catch (error: SpotifyAuthException) {
            if (error.reason == SpotifyAuthFailure.EXPIRED || error.reason == SpotifyAuthFailure.STORAGE) {
                SpotifyOfflineMode.setNoSession(true)
                _state.update {
                    it.copy(
                        requiresReconnect = true,
                        errorMessage = authFailureMessage(error.reason)
                    )
                }
            }
            throw SpotifyApiException(
                httpCode = 401,
                message = authFailureMessage(error.reason),
                isAuthError = true,
                isNetworkError = error.reason == SpotifyAuthFailure.CONNECTION
            )
        }
    }

    fun syncLibrary(context: Context) {
        if (activeSyncJob?.isActive == true) return
        val app = context.applicationContext
        val (_, session, cache) = ensureComponents(app)
        initialize(app)
        activeSyncJob = scope.launch {
            val warnings = mutableListOf<String>()
            _state.update {
                it.copy(
                    isSyncing = true,
                    errorMessage = "",
                    syncProgress = SpotifySyncProgress(SpotifySyncPhase.PROFILE, detail = "Fetching Spotify account…")
                )
            }
            try {
                val profile = withAuthRetry(app) { token ->
                    apiClient.getCurrentUserProfile(token)
                }
                val grantedScope = runCatching { session.currentScope() }.getOrDefault("")
                val capabilities = SpotifyAccountCapabilities.from(profile, grantedScope, true)
                _state.update {
                    it.copy(
                        isConnected = true,
                        requiresReconnect = false,
                        profile = profile,
                        capabilities = capabilities,
                        syncProgress = SpotifySyncProgress(SpotifySyncPhase.PLAYLISTS, detail = "Loading playlists…")
                    )
                }

                val playlistsRaw = if (!capabilities.canReadPlaylists) {
                    warnings.add("Playlists permission was not granted.")
                    emptyList()
                } else {
                    try {
                        withAuthRetry(app) { token ->
                            apiClient.getUserPlaylists(token) { loaded, total ->
                                _state.update { state ->
                                    state.copy(
                                        syncProgress = SpotifySyncProgress(
                                            phase = SpotifySyncPhase.PLAYLISTS,
                                            completed = loaded,
                                            total = total.coerceAtLeast(loaded),
                                            detail = "Loaded $loaded playlists"
                                        )
                                    )
                                }
                            }
                        }
                    } catch (error: SpotifyApiException) {
                        if (error.isForbidden) {
                            warnings.add("Playlists access was restricted by Spotify.")
                            _state.value.library.playlists
                        } else throw error
                    }
                }

                val playlists = mutableListOf<SpotifyPlaylist>()
                val previousById = _state.value.library.playlists.associateBy { it.id }
                playlistsRaw.forEachIndexed { index, playlist ->
                    _state.update { state ->
                        state.copy(
                            syncProgress = SpotifySyncProgress(
                                phase = SpotifySyncPhase.PLAYLISTS,
                                completed = index + 1,
                                total = playlistsRaw.size.coerceAtLeast(1),
                                detail = "Syncing ${playlist.name} (${index + 1}/${playlistsRaw.size})"
                            )
                        )
                    }
                    val previous = previousById[playlist.id]
                    val unchanged = previous != null &&
                        previous.tracksLoaded &&
                        playlist.snapshotId.isNotBlank() &&
                        previous.snapshotId == playlist.snapshotId
                    if (unchanged) {
                        playlists.add(playlist.copy(tracks = previous.tracks, tracksLoaded = true))
                    } else {
                        val tracksResult = runCatching {
                            withAuthRetry(app) { token ->
                                apiClient.getPlaylistTracks(token, playlist.id)
                            }
                        }
                        tracksResult.onSuccess { tracks ->
                            playlists.add(playlist.copy(tracks = tracks, tracksLoaded = true))
                        }.onFailure { err ->
                            if (err is CancellationException) throw err
                            playlists.add(
                                playlist.copy(
                                    tracks = previous?.tracks.orEmpty(),
                                    tracksLoaded = previous?.tracksLoaded == true
                                )
                            )
                            val label = if (err is SpotifyApiException && err.isForbidden) {
                                "Some tracks in \"${playlist.name}\" are restricted by Spotify."
                            } else {
                                "Could not sync tracks for \"${playlist.name}\"."
                            }
                            if (warnings.size < 3) warnings.add(label)
                        }
                    }
                }

                _state.update {
                    it.copy(syncProgress = SpotifySyncProgress(SpotifySyncPhase.LIKED_SONGS, detail = "Loading liked songs…"))
                }
                val likedSongs = if (!capabilities.canReadLikedSongs) {
                    warnings.add("Liked Songs permission was not granted.")
                    emptyList()
                } else {
                    try {
                        withAuthRetry(app) { token ->
                            apiClient.getLikedSongs(token) { loaded, total ->
                                _state.update { state ->
                                    state.copy(
                                        syncProgress = SpotifySyncProgress(
                                            phase = SpotifySyncPhase.LIKED_SONGS,
                                            completed = loaded,
                                            total = total.coerceAtLeast(loaded),
                                            detail = "Synced $loaded liked songs"
                                        )
                                    )
                                }
                            }
                        }
                    } catch (error: SpotifyApiException) {
                        if (error.isForbidden) {
                            warnings.add("Liked Songs access was restricted by Spotify.")
                            _state.value.library.likedSongs
                        } else throw error
                    }
                }

                _state.update {
                    it.copy(syncProgress = SpotifySyncProgress(SpotifySyncPhase.FOLLOWED_ARTISTS, detail = "Loading followed artists…"))
                }
                val followedArtists = if (!capabilities.canReadFollowedArtists) {
                    warnings.add("Followed Artists permission was not granted.")
                    emptyList()
                } else {
                    try {
                        withAuthRetry(app) { token ->
                            apiClient.getFollowedArtists(token) { loaded, total ->
                                _state.update { state ->
                                    state.copy(
                                        syncProgress = SpotifySyncProgress(
                                            phase = SpotifySyncPhase.FOLLOWED_ARTISTS,
                                            completed = loaded,
                                            total = total.coerceAtLeast(loaded),
                                            detail = "Synced $loaded artists"
                                        )
                                    )
                                }
                            }
                        }
                    } catch (error: SpotifyApiException) {
                        if (error.isForbidden) {
                            warnings.add("Followed Artists access was restricted by Spotify.")
                            _state.value.library.followedArtists
                        } else throw error
                    }
                }

                _state.update {
                    it.copy(syncProgress = SpotifySyncProgress(SpotifySyncPhase.RECENTLY_PLAYED, detail = "Loading recently played…"))
                }
                val recentlyPlayed = if (!capabilities.canReadRecentlyPlayed) {
                    warnings.add("Recently Played permission was not granted.")
                    emptyList()
                } else {
                    try {
                        withAuthRetry(app) { token ->
                            apiClient.getRecentlyPlayed(token)
                        }
                    } catch (error: SpotifyApiException) {
                        if (error.isForbidden) {
                            warnings.add("Recently Played is unavailable for this Spotify account or app scope.")
                            _state.value.library.recentlyPlayed
                        } else throw error
                    }
                }

                val now = System.currentTimeMillis()
                val snapshot = SpotifyLibrarySnapshot(
                    profile = profile,
                    playlists = playlists,
                    likedSongs = likedSongs,
                    followedArtists = followedArtists,
                    recentlyPlayed = recentlyPlayed,
                    lastSyncedAtMs = now,
                    warnings = warnings
                )
                _state.update {
                    it.copy(syncProgress = SpotifySyncProgress(SpotifySyncPhase.SAVING, 1, 1, "Saving library locally…"))
                }
                withContext(Dispatchers.IO) {
                    cache.save(snapshot)
                }
                _state.update {
                    it.copy(
                        isSyncing = false,
                        profile = profile,
                        capabilities = capabilities,
                        library = snapshot,
                        lastSyncedAtMs = now,
                        syncProgress = SpotifySyncProgress(
                            phase = SpotifySyncPhase.COMPLETE,
                            completed = 1,
                            total = 1,
                            detail = "${playlists.size} playlists · ${likedSongs.size} liked · ${followedArtists.size} artists"
                        ),
                        statusMessage = "Synced ${playlists.size} playlists · ${likedSongs.size} liked songs",
                        errorMessage = warnings.firstOrNull().orEmpty()
                    )
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: SpotifyApiException) {
                _state.update {
                    it.copy(
                        isSyncing = false,
                        requiresReconnect = it.requiresReconnect || error.isAuthError,
                        syncProgress = SpotifySyncProgress(SpotifySyncPhase.IDLE),
                        errorMessage = error.message
                    )
                }
            } catch (_: Exception) {
                _state.update {
                    it.copy(
                        isSyncing = false,
                        syncProgress = SpotifySyncProgress(SpotifySyncPhase.IDLE),
                        errorMessage = "Spotify sync failed. Please try again."
                    )
                }
            }
        }
    }

    private suspend fun <T> withAuthRetry(context: Context, block: suspend (String) -> T): T {
        val firstToken = getValidAccessToken(context, forceRefresh = false)
        return try {
            block(firstToken)
        } catch (error: SpotifyApiException) {
            if (error.isAuthError) {
                val refreshedToken = getValidAccessToken(context, forceRefresh = true)
                block(refreshedToken)
            } else {
                throw error
            }
        }
    }

    fun disconnect(context: Context) {
        activeSyncJob?.cancel()
        activeAuthJob?.cancel()
        activeSyncJob = null
        activeAuthJob = null
        val (store, session, cache) = ensureComponents(context)
        scope.launch {
            runCatching { session.signOut() }
            withContext(Dispatchers.IO) {
                store.clearAll()
                cache.clear()
            }
            SpotifyOfflineMode.setNoSession(true)
            _state.value = SpotifyUiState(
                isInitialized = true,
                isConnected = false,
                isConnecting = false,
                isSyncing = false,
                requiresReconnect = false
            )
        }
    }

    fun openInSpotify(context: Context, uriOrUrl: String, fallbackType: String = "track"): Boolean {
        val webUrl = SpotifyPkce.toWebUrl(uriOrUrl, fallbackType)
        if (webUrl.isBlank()) return false
        val uri = Uri.parse(webUrl)
        val appIntent = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage("com.spotify.music")
            if (context !is android.app.Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(appIntent) }.isSuccess) return true
        val browserIntent = Intent(Intent.ACTION_VIEW, uri).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            if (context !is android.app.Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(browserIntent) }.isSuccess
    }

    private fun authFailureMessage(reason: SpotifyAuthFailure): String = when (reason) {
        SpotifyAuthFailure.DENIED -> "Spotify sign-in was cancelled."
        SpotifyAuthFailure.EXPIRED -> "Spotify session expired. Please reconnect."
        SpotifyAuthFailure.CONNECTION -> "Could not reach Spotify. Check your internet connection."
        SpotifyAuthFailure.STORAGE -> "Could not access secure credential storage. Please reconnect."
        SpotifyAuthFailure.INVALID_RESPONSE -> "Spotify returned an unexpected authorization response."
        SpotifyAuthFailure.BUSY -> "Spotify authorization is busy. Please try again."
        SpotifyAuthFailure.TIMEOUT -> "Spotify authorization timed out. Please try again."
    }
}
