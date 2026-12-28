package com.aman.auramusic.ui.library

import com.aman.auramusic.ui.theme.engine.ThemePreset
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryCategoryTest {
    @Test fun everyThemePreservesLibraryOrderLabelsAndPersistedIds() {
        val shared = listOf("Playlists", "Local Songs", "Artists", "Albums", "Songs", "Downloaded")
        for (theme in ThemePreset.entries) {
            val expected = when (theme) {
                ThemePreset.AURA_DEFAULT, ThemePreset.YOUTUBE_MUSIC -> shared
                ThemePreset.SPOTIFY -> listOf("Playlists", "Local Songs", "Albums", "Artists", "Songs", "Downloaded")
                ThemePreset.APPLE_MUSIC -> listOf(
                    "Playlists", "Artists", "Albums", "Songs", "Local Songs", "Downloaded", "Most Played", "History"
                )
            }
            val categories = LibraryCategory.forTheme(theme)
            assertEquals(theme.name, expected, categories.map { it.id })
            assertEquals(theme.name, expected, categories.map { it.label })
        }
    }

    @Test fun spotifyChipsDispatchStableIdsInDisplayOrder() {
        val categories = LibraryCategory.forTheme(ThemePreset.SPOTIFY)
        assertEquals(categories.map { it.label }, LibraryCategory.spotifyLabels)
        assertEquals(categories.map { it.id }, LibraryCategory.spotifyLabels.map { LibraryCategory.spotifyId(it) })
    }
}
