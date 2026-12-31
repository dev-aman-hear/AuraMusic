package com.aman.auramusic.backup

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class AuraBackupCodecTest {
    private fun sampleEnvelope(): AuraBackupEnvelope = AuraBackupEnvelope(
        schemaVersion = AuraBackupCodec.SCHEMA_VERSION,
        createdAt = 1_700_000_000_000L,
        appVersion = "1.3.0",
        includedSections = BackupSection.entries.toSet(),
        library = BackupLibraryData(
            likedSongs = listOf(
                BackupSong("yt1", "Song One", "Artist A", source = "YOUTUBE", streamUrl = "https://expire.example/a"),
                BackupSong("local_42", "Local Track", "Artist B", source = "LOCAL", streamUrl = "content://media/external/audio/media/42")
            ),
            librarySongs = listOf(BackupSong("js1", "Saavn Track", "Artist C", source = "JIOSAAVN", streamUrl = "https://expire.example/b")),
            albums = listOf("Album X" to "Artist A"),
            artists = listOf("Artist A" to "12 songs"),
            localOnlyMode = false,
            allowedLocalFolders = setOf("/storage/emulated/0/Music")
        ),
        playlists = BackupPlaylistsData(
            pairs = listOf("Favorites" to "1 song"),
            playlists = listOf(
                BackupPlaylist(
                    name = "Favorites",
                    songs = listOf(BackupSong("yt1", "Song One", "Artist A", source = "YOUTUBE", streamUrl = "https://expire.example/c")),
                    browseId = "PL123"
                )
            )
        ),
        smartPlaylistsJson = """[{"name":"Chill","artist":"","album":"","min":0,"max":0,"plays":0,"liked":true,"history":false,"offline":false,"sort":"TITLE","genre":""}]""",
        history = BackupHistoryData(
            recentSongs = listOf(BackupSong("yt1", "Song One", "Artist A", source = "YOUTUBE", streamUrl = "https://expire.example/d")),
            timestamps = mapOf("yt1" to 1_700_000_001_000L),
            listenDetails = mapOf("yt1" to BackupListenDetail(12_345L, "COMPLETED")),
            playCounts = mapOf("yt1" to 5)
        ),
        appearance = BackupAppearanceData(
            libraryPrefs = mapOf("lyric_blur" to TypedPrefValue.BoolValue(true), "yt_cookie" to TypedPrefValue.StringValue("bad")),
            themeEnginePrefs = mapOf("theme_preset" to TypedPrefValue.StringValue("APPLE_MUSIC"), "oauth_token" to TypedPrefValue.StringValue("bad")),
            playerStudioPrefs = mapOf("radius" to TypedPrefValue.IntValue(16), "hidden" to TypedPrefValue.StringSetValue(setOf("/hidden")))
        ),
        audio = BackupAudioData(
            audioQualityBitrate = "320",
            playbackOptions = mapOf("equalizer" to TypedPrefValue.BoolValue(true), "session_secret" to TypedPrefValue.StringValue("bad")),
            downloadSettings = mapOf(
                "bitrate" to TypedPrefValue.IntValue(320),
                "unmetered" to TypedPrefValue.BoolValue(true),
                "cacheMb" to TypedPrefValue.IntValue(128),
                "saf_tree_uri" to TypedPrefValue.StringValue("content://tree"),
                "priority_ids" to TypedPrefValue.StringValue("a,b")
            )
        ),
        lyricsSyncJson = """{"yt1":500}""",
        importedLyrics = listOf(BackupImportedLyric("0123456789abcdef01234567.json", """{"trackName":"Song One","plainLyrics":"hi"}""")),
        localTags = listOf(
            BackupLocalTag(
                fileName = "42.json",
                contentJson = """{"identity":"x","TITLE":"Song"}""",
                coverFileName = "12345678-1234-1234-1234-123456789abc.jpg",
                coverBase64 = Base64.getEncoder().encodeToString(byteArrayOf(1, 2, 3, 4))
            )
        ),
        appSettings = BackupAppSettingsData(
            libraryDisplayPrefs = mapOf("pins" to TypedPrefValue.StringSetValue(setOf("Favorites"))),
            dataStorePrefs = mapOf(
                "username" to TypedPrefValue.StringValue("Alice"),
                "api_cookie_jar" to TypedPrefValue.StringValue("bad"),
                "playback_history" to TypedPrefValue.StringValue(
                    JSONArray().put(
                        JSONObject()
                            .put("songId", 1L)
                            .put("playedAt", 100L)
                            .put("playCount", 2)
                            .put("onlineSongJson", JSONObject().put("id", "yt1").put("source", "YOUTUBE").put("streamUrl", "https://secret.example/s").toString())
                    ).toString()
                )
            )
        )
    )

    @Test
    fun roundTripPreservesValidDataAndStripsSecretsAndExpiringStreamUrls() {
        val encoded = AuraBackupCodec.encode(sampleEnvelope())
        assertFalse(encoded.contains("yt_cookie"))
        assertFalse(encoded.contains("oauth_token"))
        assertFalse(encoded.contains("session_secret"))
        assertFalse(encoded.contains("api_cookie_jar"))
        assertFalse(encoded.contains("saf_tree_uri"))
        assertFalse(encoded.contains("priority_ids"))
        assertFalse(encoded.contains("https://expire.example"))
        assertFalse(encoded.contains("https://secret.example"))

        val decoded = AuraBackupCodec.decode(encoded)
        assertTrue(decoded is AuraBackupCodec.DecodeResult.Success)
        val env = (decoded as AuraBackupCodec.DecodeResult.Success).envelope
        assertEquals(AuraBackupCodec.SCHEMA_VERSION, env.schemaVersion)
        assertEquals("1.3.0", env.appVersion)
        assertEquals("", env.library!!.likedSongs[0].streamUrl)
        assertEquals("content://media/external/audio/media/42", env.library!!.likedSongs[1].streamUrl)
        assertEquals(setOf("bitrate", "unmetered", "cacheMb"), env.audio!!.downloadSettings.keys)
        assertEquals(TypedPrefValue.IntValue(16), env.appearance!!.playerStudioPrefs["radius"])
        assertEquals(1, env.importedLyrics!!.size)
        assertEquals(1, env.localTags!!.size)
        assertEquals("12345678-1234-1234-1234-123456789abc.jpg", env.localTags!![0].coverFileName)
        assertNull(env.appearance!!.libraryPrefs["yt_cookie"])
        assertNotNull(env.appSettings!!.dataStorePrefs["username"])
    }

    @Test
    fun forbiddenKeyDenylistMatchesAllSensitivePatterns() {
        val forbidden = listOf(
            "yt_cookie", "yt_access_token", "aura_auth_prefs", "spotify_provider_credentials",
            "spotify_library_cache", "saf_tree_uri", "priority_ids", "artwork_cache",
            "aura_downloads.db", "playback_state", "vocal_timing_v1", "aura_backup_meta",
            "import_part_0_custom_playlist_x", "refreshToken", "client_secret", "myCredential", "sessionCookie"
        )
        forbidden.forEach { assertTrue("Expected forbidden: $it", AuraBackupCodec.isForbiddenKey(it)) }
        assertTrue(AuraBackupCodec.isForbiddenKey("sleep_timer_state_v1"))
        val prevLocale = java.util.Locale.getDefault()
        try {
            java.util.Locale.setDefault(java.util.Locale.forLanguageTag("tr-TR"))
            assertTrue(AuraBackupCodec.isForbiddenKey("IMPORT_PART_1"))
            assertTrue(AuraBackupCodec.isForbiddenKey("CREDENTIAL_DATA"))
            assertTrue(AuraBackupCodec.isForbiddenKey("PRIORITY_IDS"))
            assertTrue(AuraBackupCodec.isForbiddenKey("SAF_TREE_URI"))
        } finally {
            java.util.Locale.setDefault(prevLocale)
        }
        assertFalse(AuraBackupCodec.isForbiddenKey("theme_preset"))
        assertFalse(AuraBackupCodec.isForbiddenKey("equalizer"))
    }

    @Test
    fun filenameValidatorsBlockPathTraversalOnEncodeAndDecode() {
        assertTrue(AuraBackupCodec.isValidLyricFileName("abcdef0123456789abcdef01.json"))
        assertFalse(AuraBackupCodec.isValidLyricFileName("abcdef012345.json"))
        assertFalse(AuraBackupCodec.isValidLyricFileName("../abcdef0123456789abcdef01.json"))
        assertFalse(AuraBackupCodec.isValidLyricFileName("ABCDEF0123456789ABCDEF01.json"))
        assertTrue(AuraBackupCodec.isValidTagFileName("12345.json"))
        assertFalse(AuraBackupCodec.isValidTagFileName("123/45.json"))
        assertTrue(AuraBackupCodec.isValidCoverFileName("00112233-4455-6677-8899-aabbccddeeff.jpg"))
        assertFalse(AuraBackupCodec.isValidCoverFileName("../00112233-4455-6677-8899-aabbccddeeff.jpg"))

        val unsafe = sampleEnvelope().copy(
            importedLyrics = listOf(BackupImportedLyric("../evil.json", """{"a":1}""")),
            localTags = listOf(BackupLocalTag("../1.json", """{"a":1}"""))
        )
        val encoded = AuraBackupCodec.encode(unsafe)
        assertFalse(encoded.contains("../evil.json"))
        assertFalse(encoded.contains("../1.json"))

        val tampered = JSONObject(encoded).apply {
            getJSONObject("sections").put(
                BackupSection.IMPORTED_LYRICS.name,
                JSONArray().put(JSONObject().put("fileName", "../evil.json").put("contentJson", """{"a":1}"""))
            )
        }.toString()
        val result = AuraBackupCodec.decode(tampered)
        assertTrue(result is AuraBackupCodec.DecodeResult.Failure)
        assertTrue((result as AuraBackupCodec.DecodeResult.Failure).error is BackupError.InvalidFormat)
    }

    @Test
    fun decodeStripsInjectedForbiddenKeysAndRejectsUnsupportedVersions() {
        val encoded = AuraBackupCodec.encode(sampleEnvelope())
        val tampered = JSONObject(encoded).apply {
            getJSONObject("sections").getJSONObject(BackupSection.APPEARANCE.name)
                .getJSONObject("themeEnginePrefs")
                .put("yt_access_token", JSONObject().put("t", "string").put("v", "leaked"))
        }.toString()
        val decoded = AuraBackupCodec.decode(tampered) as AuraBackupCodec.DecodeResult.Success
        assertNull(decoded.envelope.appearance!!.themeEnginePrefs["yt_access_token"])

        val future = JSONObject(encoded).put("schemaVersion", 99).toString()
        val futureRes = AuraBackupCodec.decode(future)
        assertTrue(futureRes is AuraBackupCodec.DecodeResult.Failure)
        assertTrue((futureRes as AuraBackupCodec.DecodeResult.Failure).error is BackupError.UnsupportedVersion)

        val badJson = AuraBackupCodec.decode("{not-json")
        assertTrue(badJson is AuraBackupCodec.DecodeResult.Failure)
        assertTrue((badJson as AuraBackupCodec.DecodeResult.Failure).error is BackupError.CorruptedBackup)
    }
}
