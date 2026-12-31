package com.aman.auramusic.ui.library

import com.aman.auramusic.ui.theme.engine.ThemePreset

internal enum class LibraryCategory(val id: String, val label: String = id) {
    PLAYLISTS("Playlists"),
    LOCAL_SONGS("Local Songs"),
    ARTISTS("Artists"),
    ALBUMS("Albums"),
    SONGS("Songs"),
    DOWNLOADED("Downloaded"),
    MOST_PLAYED("Most Played"),
    HISTORY("History");

    companion object {
        private val aura = listOf(PLAYLISTS, LOCAL_SONGS, ARTISTS, ALBUMS, SONGS, DOWNLOADED)
        private val apple = listOf(PLAYLISTS, ARTISTS, ALBUMS, SONGS, LOCAL_SONGS, DOWNLOADED, MOST_PLAYED, HISTORY)
        private val spotify = listOf(PLAYLISTS, LOCAL_SONGS, ALBUMS, ARTISTS, SONGS, DOWNLOADED)

        fun forTheme(preset: ThemePreset): List<LibraryCategory> = when (preset) {
            ThemePreset.AURA_DEFAULT, ThemePreset.YOUTUBE_MUSIC -> aura
            ThemePreset.APPLE_MUSIC -> apple
            ThemePreset.SPOTIFY -> spotify
        }

        val spotifyLabels = spotify.map { it.label }
        fun spotifyId(label: String): String = spotify.single { it.label == label }.id
    }
}
