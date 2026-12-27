package com.aman.auramusic.spotify

object SpotifyConfig {
    const val REDIRECT_URI = "auramusic://callback"
    const val REDIRECT_SCHEME = "auramusic"
    const val REDIRECT_HOST = "callback"
    const val AUTHORIZE_ENDPOINT = "https://accounts.spotify.com/authorize"
    const val TOKEN_ENDPOINT = "https://accounts.spotify.com/api/token"
    const val API_BASE_URL = "https://api.spotify.com/v1"
    const val PENDING_AUTH_TTL_MS = 10 * 60 * 1000L
    const val TOKEN_EXPIRY_BUFFER_MS = 60 * 1000L
    const val MAX_PLAYLIST_PAGES = 20
    const val MAX_TRACK_PAGES = 20
    const val MAX_ARTIST_PAGES = 10
    const val MAX_RATE_LIMIT_RETRIES = 2
    const val MAX_RETRY_AFTER_SECONDS = 15L

    val SCOPES: List<String> = listOf(
        "user-read-private",
        "playlist-read-private",
        "playlist-read-collaborative",
        "user-library-read",
        "user-follow-read",
        "user-read-recently-played"
    )

    val SCOPE_STRING: String = SCOPES.joinToString(" ")
}

data class SpotifyAuthTokens(
    val accessToken: String,
    val refreshToken: String,
    val expiresAtMs: Long,
    val scope: String = ""
) {
    fun isExpired(nowMs: Long = System.currentTimeMillis(), bufferMs: Long = SpotifyConfig.TOKEN_EXPIRY_BUFFER_MS): Boolean {
        if (accessToken.isBlank()) return true
        if (expiresAtMs <= 0L) return true
        return nowMs >= (expiresAtMs - bufferMs)
    }
}

data class SpotifyUserProfile(
    val id: String,
    val displayName: String,
    val imageUrl: String = "",
    val product: String = "",
    val country: String = "",
    val uri: String = ""
) {
    val label: String get() = displayName.ifBlank { id.ifBlank { "Spotify User" } }
    val subscriptionLabel: String
        get() = when (product.lowercase()) {
            "premium" -> "Premium"
            "free", "open" -> "Free"
            "" -> ""
            else -> product.replaceFirstChar { it.uppercase() }
        }
}

data class SpotifyTrack(
    val id: String,
    val uri: String = "",
    val name: String,
    val artistNames: List<String> = emptyList(),
    val albumName: String = "",
    val imageUrl: String = "",
    val durationMs: Long = 0L,
    val isLocal: Boolean = false,
    val isPlayable: Boolean = true,
    val externalUrl: String = ""
) {
    val artistText: String get() = artistNames.joinToString(", ").ifBlank { "Unknown Artist" }
    val durationSeconds: Long get() = (durationMs / 1000L).coerceAtLeast(0L)
    val dedupeKey: String
        get() = when {
            id.isNotBlank() -> "id:$id"
            uri.isNotBlank() -> "uri:$uri"
            else -> "meta:${name.lowercase()}|${artistText.lowercase()}|${durationSeconds}"
        }
    val openUrl: String
        get() = when {
            externalUrl.startsWith("https://open.spotify.com/") -> externalUrl
            id.isNotBlank() -> "https://open.spotify.com/track/$id"
            else -> ""
        }
}

data class SpotifyPlaylist(
    val id: String,
    val uri: String = "",
    val name: String,
    val description: String = "",
    val imageUrl: String = "",
    val ownerName: String = "",
    val trackCount: Int = 0,
    val isPublic: Boolean = false,
    val externalUrl: String = "",
    val snapshotId: String = "",
    val tracks: List<SpotifyTrack> = emptyList(),
    val tracksLoaded: Boolean = false,
    val ownerId: String = ""
) {
    val openUrl: String
        get() = when {
            externalUrl.startsWith("https://open.spotify.com/") -> externalUrl
            id.isNotBlank() -> "https://open.spotify.com/playlist/$id"
            else -> ""
        }
}

data class SpotifyArtist(
    val id: String,
    val uri: String = "",
    val name: String,
    val imageUrl: String = "",
    val genres: List<String> = emptyList(),
    val followers: Int = 0,
    val externalUrl: String = ""
) {
    val openUrl: String
        get() = when {
            externalUrl.startsWith("https://open.spotify.com/") -> externalUrl
            id.isNotBlank() -> "https://open.spotify.com/artist/$id"
            else -> ""
        }
}

data class SpotifyLibrarySnapshot(
    val profile: SpotifyUserProfile? = null,
    val playlists: List<SpotifyPlaylist> = emptyList(),
    val likedSongs: List<SpotifyTrack> = emptyList(),
    val followedArtists: List<SpotifyArtist> = emptyList(),
    val recentlyPlayed: List<SpotifyTrack> = emptyList(),
    val lastSyncedAtMs: Long = 0L,
    val warnings: List<String> = emptyList()
)

enum class SpotifySyncPhase(val label: String) {
    IDLE("Idle"),
    PROFILE("Loading profile…"),
    PLAYLISTS("Syncing playlists…"),
    LIKED_SONGS("Syncing liked songs…"),
    FOLLOWED_ARTISTS("Syncing followed artists…"),
    RECENTLY_PLAYED("Syncing recently played…"),
    SAVING("Saving library…"),
    COMPLETE("Up to date")
}

data class SpotifySyncProgress(
    val phase: SpotifySyncPhase = SpotifySyncPhase.IDLE,
    val completed: Int = 0,
    val total: Int = 0,
    val detail: String = ""
) {
    val fraction: Float
        get() = if (total > 0) (completed.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
}

data class SpotifyUiState(
    val isInitialized: Boolean = false,
    val isConnected: Boolean = false,
    val isConnecting: Boolean = false,
    val isSyncing: Boolean = false,
    val requiresReconnect: Boolean = false,
    val profile: SpotifyUserProfile? = null,
    val capabilities: SpotifyAccountCapabilities = SpotifyAccountCapabilities(),
    val library: SpotifyLibrarySnapshot = SpotifyLibrarySnapshot(),
    val syncProgress: SpotifySyncProgress = SpotifySyncProgress(),
    val statusMessage: String = "",
    val errorMessage: String = "",
    val lastSyncedAtMs: Long = 0L
)

class SpotifyApiException(
    val httpCode: Int,
    override val message: String,
    val retryAfterSeconds: Long = 0L,
    val isAuthError: Boolean = httpCode == 401,
    val isForbidden: Boolean = httpCode == 403,
    val isRateLimited: Boolean = httpCode == 429,
    val isNetworkError: Boolean = false
) : Exception(message)

internal sealed interface SpotifyCallbackResult {
    data class Success(val code: String) : SpotifyCallbackResult
    data class Error(val message: String) : SpotifyCallbackResult
    data object Ignore : SpotifyCallbackResult
}
