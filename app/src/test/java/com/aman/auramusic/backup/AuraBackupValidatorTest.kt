package com.aman.auramusic.backup

import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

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
        val selectedOnlyEnv = env.copy(
            includedSections = setOf(BackupSection.APPEARANCE),
            appearance = BackupAppearanceData(
                playerStudioPrefs = mapOf("selectedFolders" to TypedPrefValue.StringSetValue(setOf("/sdcard/Music")))
            )
        )
        assertEquals(1, AuraBackupValidator.warningsFor(selectedOnlyEnv).size)
        assertTrue(AuraBackupValidator.warningsFor(selectedOnlyEnv).single().contains("Folder selection"))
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

    @Test
    fun matchesPrefValueTypeRejectsIncompatibleTypesAndNonFiniteFloats() {
        assertTrue(AuraBackupValidator.matchesPrefValueType("aura_download_storage", "bitrate", TypedPrefValue.IntValue(320)))
        assertFalse(AuraBackupValidator.matchesPrefValueType("aura_download_storage", "bitrate", TypedPrefValue.StringValue("320")))
        assertTrue(AuraBackupValidator.matchesPrefValueType("aura_download_storage", "unmetered", TypedPrefValue.BoolValue(true)))
        assertFalse(AuraBackupValidator.matchesPrefValueType("aura_download_storage", "unmetered", TypedPrefValue.IntValue(1)))
        assertFalse(AuraBackupValidator.matchesPrefValueType("aura_download_storage", "unknown", TypedPrefValue.IntValue(1)))

        assertTrue(AuraBackupValidator.matchesPrefValueType("aura_library_display", "pins", TypedPrefValue.StringSetValue(setOf("Fav"))))
        assertFalse(AuraBackupValidator.matchesPrefValueType("aura_library_display", "pins", TypedPrefValue.StringValue("Fav")))
        assertFalse(AuraBackupValidator.matchesPrefValueType("aura_library_display", "hidden", TypedPrefValue.BoolValue(false)))

        assertTrue(AuraBackupValidator.matchesPrefValueType("aura_player_studio", "hidden", TypedPrefValue.StringSetValue(setOf("/x"))))
        assertFalse(AuraBackupValidator.matchesPrefValueType("aura_player_studio", "hidden", TypedPrefValue.StringValue("/x")))
        assertTrue(AuraBackupValidator.matchesPrefValueType("aura_player_studio", "selectedFolders", TypedPrefValue.StringSetValue(setOf("/music"))))
        assertTrue(AuraBackupValidator.matchesPrefValueType("aura_player_studio", "selectedFolders", TypedPrefValue.StringSetValue(emptySet())))
        assertFalse(AuraBackupValidator.matchesPrefValueType("aura_player_studio", "selectedFolders", TypedPrefValue.StringValue("/music")))
        assertTrue(AuraBackupValidator.matchesPrefValueType("aura_player_studio", "pinnedFolder", TypedPrefValue.StringValue("/music")))
        assertFalse(AuraBackupValidator.matchesPrefValueType("aura_player_studio", "pinnedFolder", TypedPrefValue.IntValue(1)))
        assertTrue(AuraBackupValidator.matchesPrefValueType("aura_player_studio", "radius", TypedPrefValue.IntValue(12)))
        assertFalse(AuraBackupValidator.matchesPrefValueType("aura_player_studio", "radius", TypedPrefValue.StringValue("12")))

        assertTrue(AuraBackupValidator.matchesPrefValueType("aura_theme_engine_prefs", "glass_look_level", TypedPrefValue.IntValue(50)))
        assertFalse(AuraBackupValidator.matchesPrefValueType("aura_theme_engine_prefs", "glass_look_level", TypedPrefValue.FloatValue(50f)))
        assertTrue(AuraBackupValidator.matchesPrefValueType("aura_theme_engine_prefs", "glass_refraction_enabled", TypedPrefValue.BoolValue(true)))
        assertFalse(AuraBackupValidator.matchesPrefValueType("aura_theme_engine_prefs", "glass_refraction_enabled", TypedPrefValue.IntValue(1)))
        assertTrue(AuraBackupValidator.matchesPrefValueType("aura_theme_engine_prefs", "aura_glass_blur_dp", TypedPrefValue.FloatValue(16f)))
        assertFalse(AuraBackupValidator.matchesPrefValueType("aura_theme_engine_prefs", "aura_glass_blur_dp", TypedPrefValue.FloatValue(Float.NaN)))
        assertFalse(AuraBackupValidator.matchesPrefValueType("aura_theme_engine_prefs", "aura_glass_tint_argb", TypedPrefValue.StringValue("#fff")))

        assertTrue(AuraBackupValidator.matchesPrefValueType("apple_music_library_store", "dynamic_colors", TypedPrefValue.BoolValue(true)))
        assertFalse(AuraBackupValidator.matchesPrefValueType("apple_music_library_store", "dynamic_colors", TypedPrefValue.StringValue("true")))
        assertTrue(AuraBackupValidator.matchesPrefValueType("apple_music_library_store", "app_skin", TypedPrefValue.StringValue("aura")))
        assertFalse(AuraBackupValidator.matchesPrefValueType("apple_music_library_store", "other_key", TypedPrefValue.StringValue("x")))

        assertTrue(AuraBackupValidator.matchesPrefValueType("aura_playback_options", "equalizer", TypedPrefValue.BoolValue(true)))
        assertFalse(AuraBackupValidator.matchesPrefValueType("aura_playback_options", "equalizer", TypedPrefValue.IntValue(1)))
        assertTrue(AuraBackupValidator.matchesPrefValueType("aura_playback_options", "dev_1_eq_preamp_orbit", TypedPrefValue.FloatValue(-3.0f)))
        assertFalse(AuraBackupValidator.matchesPrefValueType("aura_playback_options", "dev_1_eq_preamp_orbit", TypedPrefValue.FloatValue(Float.POSITIVE_INFINITY)))
        assertFalse(AuraBackupValidator.matchesPrefValueType("aura_playback_options", "dev_1_eq_preamp_orbit", TypedPrefValue.StringValue("-3")))
        assertTrue(AuraBackupValidator.matchesPrefValueType("aura_playback_options", "dev_1_eq_profile_orbit", TypedPrefValue.StringValue("0,0,0")))
        assertFalse(AuraBackupValidator.matchesPrefValueType("aura_playback_options", "dev_1_eq_profile_orbit", TypedPrefValue.IntValue(0)))
        assertTrue(AuraBackupValidator.matchesPrefValueType("aura_playback_options", "dev_1_bass", TypedPrefValue.IntValue(2)))
        assertFalse(AuraBackupValidator.matchesPrefValueType("aura_playback_options", "dev_1_bass", TypedPrefValue.BoolValue(true)))
        assertTrue(AuraBackupValidator.matchesPrefValueType("aura_playback_options", "audio_pro", TypedPrefValue.StringValue("{}")))
        assertFalse(AuraBackupValidator.matchesPrefValueType("aura_playback_options", "audio_pro", TypedPrefValue.IntValue(1)))
    }

    @Test
    fun validateLocalTagCoverSizeWithoutFullDecode() {
        val coverName = "12345678-1234-1234-1234-123456789abc.jpg"
        val valid = AuraBackupEnvelope(
            createdAt = 1L,
            appVersion = "1.3.0",
            includedSections = setOf(BackupSection.LOCAL_TAGS),
            localTags = listOf(
                BackupLocalTag(
                    fileName = "1.json",
                    contentJson = """{"TITLE":"A"}""",
                    coverFileName = coverName,
                    coverBase64 = Base64.getEncoder().encodeToString(byteArrayOf(1, 2, 3))
                )
            )
        )
        assertTrue(AuraBackupValidator.validate(valid).isEmpty())

        val badLen = valid.copy(
            localTags = listOf(valid.localTags!!.single().copy(coverBase64 = "abc"))
        )
        assertTrue(AuraBackupValidator.validate(badLen).isNotEmpty())

        val badChars = valid.copy(
            localTags = listOf(valid.localTags!!.single().copy(coverBase64 = "!!!!"))
        )
        assertTrue(AuraBackupValidator.validate(badChars).isNotEmpty())

        val badPad = valid.copy(
            localTags = listOf(valid.localTags!!.single().copy(coverBase64 = "===="))
        )
        assertTrue(AuraBackupValidator.validate(badPad).isNotEmpty())

        val oversized = valid.copy(
            localTags = listOf(
                valid.localTags!!.single().copy(
                    coverBase64 = "A".repeat((((AuraBackupCodec.MAX_COVER_BYTES + 3) / 3) * 4))
                )
            )
        )
        assertTrue(AuraBackupValidator.validate(oversized).isNotEmpty())
    }

    @Test
    fun preflightDetectsInvalidSharedPrefAndDataStoreTypes() {
        assertEquals(
            listOf("bitrate", "unmetered"),
            AuraBackupValidator.findInvalidPrefKeys(
                "aura_download_storage",
                mapOf(
                    "bitrate" to TypedPrefValue.StringValue("320"),
                    "unmetered" to TypedPrefValue.IntValue(1),
                    "cacheMb" to TypedPrefValue.IntValue(256)
                )
            )
        )
        assertEquals(
            listOf("playlist_grid_columns", "lyric_font_scale", "custom_existing"),
            AuraBackupValidator.findInvalidDataStoreKeys(
                entries = mapOf(
                    "username" to TypedPrefValue.StringValue("Ada"),
                    "playlist_grid_columns" to TypedPrefValue.StringValue("3"),
                    "lyric_font_scale" to TypedPrefValue.FloatValue(Float.NaN),
                    "custom_existing" to TypedPrefValue.BoolValue(true)
                ),
                existingEntries = mapOf("custom_existing" to 42)
            )
        )
    }
}
