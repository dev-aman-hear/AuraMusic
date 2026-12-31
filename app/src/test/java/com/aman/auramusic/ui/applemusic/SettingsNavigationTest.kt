package com.aman.auramusic.ui.applemusic

import org.junit.Assert.*
import org.junit.Test

class SettingsNavigationTest {
    @Test fun foldersKeepSeparatePathsAndSearchIgnoresCase() {
        val paths = listOf("/storage/a/Music/song.mp3", "/storage/b/Music/song.mp3", "/storage/a/Voice/clip.wav")
        val counts = paths.groupingBy(::audioFolder).eachCount()
        assertEquals(3, filteredFolders(counts, "").size)
        assertEquals(listOf("/storage/a/Music", "/storage/b/Music"), filteredFolders(counts, " music "))
        assertEquals("Unknown folder", audioFolder("clip.wav"))
    }

    @Test fun spotifyIsSearchableButNotDuplicatedAtRoot() {
        val links = settingsLinks(false)
        assertFalse(settingsGroups(links, "").flatten().any { it.route == AuraMusicSettingsRoute.SPOTIFY })
        assertTrue(settingsGroups(links, "spotify").flatten().any { it.route == AuraMusicSettingsRoute.SPOTIFY })
    }

    @Test fun splitAtAuraMusicBreakpoints() {
        assertFalse(usesSettingsSidebar(599, 390))
        assertTrue(usesSettingsSidebar(600, 390))
        assertFalse(usesSettingsSidebar(839, 1100))
        assertTrue(usesSettingsSidebar(840, 1100))
    }

    @Test fun searchMatchesAllTermsAcrossCategoryAndAliases() {
        val links = settingsLinks(false)
        assertEquals("Audio Quality", settingsGroups(links, "  KBPS   playback ").flatten().single().title)
        assertEquals(AuraMusicSettingsRoute.LYRICS, settingsGroups(links, "blur lyrics").flatten().single().route)
        assertTrue(settingsGroups(links, "not-a-setting").isEmpty())
        assertFalse(settingsGroups(links, "").flatten().any { it.searchOnly })
    }

    @Test fun localModeHidesOnlineDestinations() {
        val entries = settingsLinks(true).flatten()
        assertFalse(entries.any { it.route == AuraMusicSettingsRoute.SPOTIFY || it.route == AuraMusicSettingsRoute.PARTY })
        assertTrue(entries.any { it.route == AuraMusicSettingsRoute.LOCAL })
        assertTrue(entries.any { it.route == AuraMusicSettingsRoute.BACKUP })
    }

    @Test fun backupIsVisibleAndSearchableInBothModes() {
        for (local in listOf(false, true)) {
            val links = settingsLinks(local)
            assertTrue(settingsGroups(links, "").flatten().any { it.route == AuraMusicSettingsRoute.BACKUP })
            assertTrue(settingsGroups(links, "backup encrypt").flatten().any { it.route == AuraMusicSettingsRoute.BACKUP })
            assertTrue(settingsGroups(links, "m3u playlist").flatten().any { it.route == AuraMusicSettingsRoute.BACKUP })
        }
    }

    @Test fun liquidGlassIsSearchableInBothModes() {
        for (local in listOf(false, true)) {
            val links = settingsLinks(local)
            assertTrue(settingsGroups(links, "liquid glass").flatten().any { it.route == AuraMusicSettingsRoute.GLASS })
            assertTrue(settingsGroups(links, "clear tinted").flatten().any { it.route == AuraMusicSettingsRoute.GLASS })
            assertTrue(settingsGroups(links, "frosted opaque").flatten().any { it.route == AuraMusicSettingsRoute.GLASS })
        }
    }
}
