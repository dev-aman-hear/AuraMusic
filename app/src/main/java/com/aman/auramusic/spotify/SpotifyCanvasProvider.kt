package com.aman.auramusic.spotify

/**
 * Abstraction for optional looping visual artwork (Canvas).
 * Aura Music intentionally does not call undocumented Spotify internal endpoints
 * or impersonate official Spotify client User-Agents, so the default implementation
 * gracefully returns null.
 */
interface SpotifyCanvasProvider {
    val isSupported: Boolean
    suspend fun getCanvasUrl(title: String, artist: String): String?
}

class UnsupportedSpotifyCanvasProvider : SpotifyCanvasProvider {
    override val isSupported: Boolean = false
    override suspend fun getCanvasUrl(title: String, artist: String): String? = null
}
