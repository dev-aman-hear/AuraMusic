package com.aman.auramusic.spotify

data class SpotifyAccountCapabilities(
    val isConnected: Boolean = false,
    val isPremium: Boolean = false,
    val canReadProfile: Boolean = false,
    val canReadPlaylists: Boolean = false,
    val canReadLikedSongs: Boolean = false,
    val canReadFollowedArtists: Boolean = false,
    val canReadRecentlyPlayed: Boolean = false,
    val canOpenInOfficialApp: Boolean = true,
    val grantedScopes: Set<String> = emptySet()
) {
    val tierLabel: String
        get() = when {
            !isConnected -> "Not connected"
            isPremium -> "Premium"
            else -> "Free"
        }

    companion object {
        fun from(profile: SpotifyUserProfile?, scopeString: String, isConnected: Boolean): SpotifyAccountCapabilities {
            if (!isConnected) return SpotifyAccountCapabilities()
            val scopes = scopeString.split(' ').map(String::trim).filter(String::isNotEmpty).toSet()
            val hasScopeInfo = scopes.isNotEmpty()
            return SpotifyAccountCapabilities(
                isConnected = true,
                isPremium = profile?.product.equals("premium", ignoreCase = true),
                canReadProfile = !hasScopeInfo || "user-read-private" in scopes,
                canReadPlaylists = !hasScopeInfo || "playlist-read-private" in scopes || "playlist-read-collaborative" in scopes,
                canReadLikedSongs = !hasScopeInfo || "user-library-read" in scopes,
                canReadFollowedArtists = !hasScopeInfo || "user-follow-read" in scopes,
                canReadRecentlyPlayed = !hasScopeInfo || "user-read-recently-played" in scopes,
                canOpenInOfficialApp = true,
                grantedScopes = scopes
            )
        }
    }
}
