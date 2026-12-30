package com.aman.auramusic.backup

import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AuraBackupValidatorTest {
    @Test
    fun summarizeAndWarningsDetectCrossDeviceFields() {
        val env = AuraBackupEnvelope(
            createdAt = 1234L,
            appVersion = "1.3.0",
            includedSections = setOf(
                BackupSection.LIBRARY,
                BackupSection.APPEARANCE,
                BackupSection.LOCAL_TAGS
            ),
            library = BackupLibraryData(
                likedSongs = listOf(BackupSong("1", "A", "B")),
                allowedLocalFolders = setOf("/sdcard/Music")
            ),
            appearance = BackupAppearanceData(
                playerStudioPrefs = mapOf("pinnedFolder" to TypedPrefValue.StringValue("/sdcard/Music/Rock"))
            ),
            localTags = listOf(BackupLocalTag("1.json", """{"TITLE":"A"}"""))
        )
        assertTrue(AuraBackupValidator.validate(env).isEmpty())
        val summary = AuraBackupValidator.summarize(env, encrypted = true)
        assertTrue(summary.encrypted)
        assertEquals(2, summary.sectionCounts[BackupSection.LIBRARY])
        assertEquals(1, summary.sectionCounts[BackupSection.LOCAL_TAGS])
        assertEquals(3, summary.warnings.size)
    }

    @Test
    fun mergeAndReplaceHelpersFollowDeterministicRules() {
        val a = BackupSong("1", "One", "A", source = "YOUTUBE", streamUrl = "https://x")
        val b = BackupSong("2", "Two", "B")
        val aUpdated = BackupSong("1", "One New", "A")
        assertEquals(listOf(a.copy(streamUrl = ""), b), AuraBackupValidator.mergeSongLists(listOf(a), listOf(aUpdated, b), RestoreMode.MERGE))
        assertEquals(listOf(aUpdated, b), AuraBackupValidator.mergeSongLists(listOf(a), listOf(aUpdated, b), RestoreMode.REPLACE))

        val p1 = "Road Trip" to "2 songs"
        val p2 = "road trip" to "5 songs"
        val p3 = "Focus" to "3 songs"
        assertEquals(listOf(p1, p3), AuraBackupValidator.mergePairLists(listOf(p1), listOf(p2, p3), RestoreMode.MERGE))
        assertEquals(listOf(p2, p3), AuraBackupValidator.mergePairLists(listOf(p1), listOf(p2, p3), RestoreMode.REPLACE))

        assertEquals(
            mapOf("a" to 7, "b" to 4, "c" to 2),
            AuraBackupValidator.mergePlayCounts(mapOf("a" to 7, "b" to 1), mapOf("a" to 3, "b" to 4, "c" to 2), RestoreMode.MERGE)
        )
        assertEquals(
            mapOf("a" to 3),
            AuraBackupValidator.mergePlayCounts(mapOf("a" to 7), mapOf("a" to 3, "bad" to -1), RestoreMode.REPLACE)
        )

        assertEquals(
            mapOf("k1" to "keep", "k2" to "added"),
            AuraBackupValidator.mergeStringMaps(mapOf("k1" to "keep"), mapOf("k1" to "new", "k2" to "added"), RestoreMode.MERGE)
        )
        assertEquals(
            mapOf("k1" to "new"),
            AuraBackupValidator.mergeStringMaps(mapOf("k1" to "keep", "k0" to "old"), mapOf("k1" to "new"), RestoreMode.REPLACE)
        )

        assertEquals(
            setOf("a", "b", "c"),
            AuraBackupValidator.mergeStringSets(setOf("a", "b"), setOf("b", "c"), RestoreMode.MERGE)
        )
        assertEquals(
            setOf("b", "c"),
            AuraBackupValidator.mergeStringSets(setOf("a", "b"), setOf("b", "c"), RestoreMode.REPLACE)
        )

        assertEquals(
            mapOf("s1" to 200L, "s2" to 150L),
            AuraBackupValidator.mergeTimestamps(mapOf("s1" to 200L, "s2" to 100L), mapOf("s1" to 120L, "s2" to 150L), RestoreMode.MERGE)
        )
    }

    @Test
    fun mergeSmartPlaylistsDeduplicatesByNormalizedName() {
        val existing = """[{"name":"Road Trip","sort":"TITLE"}]"""
        val incoming = """[{"name":" road trip ","sort":"PLAYS"},{"name":"Gym","sort":"RECENT"}]"""
        val merged = JSONArray(AuraBackupValidator.mergeSmartPlaylists(existing, incoming, RestoreMode.MERGE))
        assertEquals(2, merged.length())
        assertEquals("TITLE", merged.getJSONObject(0).getString("sort"))
        assertEquals("Gym", merged.getJSONObject(1).getString("name"))

        val replaced = JSONArray(AuraBackupValidator.mergeSmartPlaylists(existing, incoming, RestoreMode.REPLACE))
        assertEquals(2, replaced.length())
        assertEquals("PLAYS", replaced.getJSONObject(0).getString("sort"))
    }
}
