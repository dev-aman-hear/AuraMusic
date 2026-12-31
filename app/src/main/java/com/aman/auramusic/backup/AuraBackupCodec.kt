package com.aman.auramusic.backup

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.util.Base64

object AuraBackupCodec {
    const val FORMAT_PLAIN = "aura-backup"
    const val SCHEMA_VERSION = 1
    const val MAX_BACKUP_BYTES = 32 * 1024 * 1024
    const val MAX_SINGLE_LYRIC_BYTES = 4 * 1024 * 1024
    const val MAX_TAG_JSON_BYTES = 64 * 1024
    const val MAX_COVER_BYTES = 2 * 1024 * 1024
    const val MAX_IMPORTED_LYRICS_COUNT = 500
    const val MAX_LOCAL_TAGS_COUNT = 5_000
    const val MAX_PLAYLIST_COUNT = 500
    const val MAX_SONGS_PER_LIST = 20_000

    val ALLOWED_DOWNLOAD_KEYS: Set<String> = setOf("bitrate", "unmetered", "cacheMb")

    private val LYRIC_FILE_REGEX = Regex("^[a-f0-9]{24}\\.json$")
    private val TAG_FILE_REGEX = Regex("^\\d+\\.json$")
    private val COVER_FILE_REGEX = Regex("^[0-9a-f-]{36}\\.jpg$")

    private val EXACT_FORBIDDEN_KEYS = setOf(
        "yt_cookie",
        "yt_access_token",
        "aura_auth_prefs",
        "spotify_provider_credentials",
        "spotify_library_cache",
        "saf_tree_uri",
        "priority_ids",
        "artwork_cache",
        "aura_downloads.db",
        "playback_state",
        "vocal_timing_v1",
        "aura_backup_meta",
        "sleep_timer_state_v1"
    )

    private val FORBIDDEN_SUBSTRINGS = listOf(
        "token",
        "secret",
        "credential",
        "cookie",
        "password",
        "oauth",
        "apikey",
        "api_key",
        "bearer",
        "private_key"
    )

    private val VALID_OUTCOMES = setOf("PARTIAL", "COMPLETED", "SKIPPED")

    private val ONLINE_SONG_JSON_DATASTORE_KEYS = setOf(
        "favorite_online_songs",
        "playlists",
        "saved_online_playlists",
        "saved_online_albums",
        "playback_history"
    )

    sealed class DecodeResult {
        data class Success(val envelope: AuraBackupEnvelope) : DecodeResult()
        data class Failure(val error: BackupError) : DecodeResult()
    }

    fun isForbiddenKey(key: String): Boolean {
        val normalized = key.trim().lowercase(java.util.Locale.ROOT)
        if (normalized.isEmpty()) return true
        if (normalized in EXACT_FORBIDDEN_KEYS) return true
        if (normalized.startsWith("import_part_")) return true
        return FORBIDDEN_SUBSTRINGS.any { normalized.contains(it) }
    }

    fun isValidLyricFileName(name: String): Boolean = LYRIC_FILE_REGEX.matches(name)

    fun isValidTagFileName(name: String): Boolean = TAG_FILE_REGEX.matches(name)

    fun isValidCoverFileName(name: String): Boolean = COVER_FILE_REGEX.matches(name)

    fun sanitizeSong(song: BackupSong): BackupSong =
        if (song.source.equals("LOCAL", ignoreCase = true)) song else song.copy(streamUrl = "")

    fun encode(envelope: AuraBackupEnvelope): String {
        require(envelope.schemaVersion == SCHEMA_VERSION) {
            "Unsupported backup schema version: ${envelope.schemaVersion}"
        }
        val root = JSONObject()
            .put("format", FORMAT_PLAIN)
            .put("schemaVersion", envelope.schemaVersion)
            .put("createdAt", envelope.createdAt)
            .put("appVersion", envelope.appVersion)
            .put("includedSections", JSONArray(envelope.includedSections.map { it.name }))

        val sections = JSONObject()
        val included = envelope.includedSections

        if (BackupSection.LIBRARY in included) {
            envelope.library?.let { sections.put(BackupSection.LIBRARY.name, encodeLibrary(it)) }
        }
        if (BackupSection.PLAYLISTS in included) {
            envelope.playlists?.let { sections.put(BackupSection.PLAYLISTS.name, encodePlaylists(it)) }
        }
        if (BackupSection.SMART_PLAYLISTS in included) {
            envelope.smartPlaylistsJson?.let { sections.put(BackupSection.SMART_PLAYLISTS.name, it) }
        }
        if (BackupSection.HISTORY_AND_COUNTS in included) {
            envelope.history?.let { sections.put(BackupSection.HISTORY_AND_COUNTS.name, encodeHistory(it)) }
        }
        if (BackupSection.APPEARANCE in included) {
            envelope.appearance?.let { sections.put(BackupSection.APPEARANCE.name, encodeAppearance(it)) }
        }
        if (BackupSection.AUDIO in included) {
            envelope.audio?.let { sections.put(BackupSection.AUDIO.name, encodeAudio(it)) }
        }
        if (BackupSection.LYRICS_SYNC in included) {
            envelope.lyricsSyncJson?.let { sections.put(BackupSection.LYRICS_SYNC.name, it) }
        }
        if (BackupSection.IMPORTED_LYRICS in included) {
            envelope.importedLyrics?.let {
                sections.put(BackupSection.IMPORTED_LYRICS.name, encodeImportedLyrics(it))
            }
        }
        if (BackupSection.LOCAL_TAGS in included) {
            envelope.localTags?.let {
                sections.put(BackupSection.LOCAL_TAGS.name, encodeLocalTags(it))
            }
        }
        if (BackupSection.APP_SETTINGS in included) {
            envelope.appSettings?.let {
                sections.put(BackupSection.APP_SETTINGS.name, encodeAppSettings(it))
            }
        }

        root.put("sections", sections)
        val encoded = root.toString()
        require(encoded.toByteArray(Charsets.UTF_8).size <= MAX_BACKUP_BYTES) {
            "Backup exceeds maximum allowed size of $MAX_BACKUP_BYTES bytes."
        }
        return encoded
    }

    fun decode(raw: String): DecodeResult {
        val rawBytes = raw.toByteArray(Charsets.UTF_8).size
        if (rawBytes > MAX_BACKUP_BYTES) {
            return DecodeResult.Failure(BackupError.SizeLimitExceeded(MAX_BACKUP_BYTES.toLong()))
        }
        if (raw.isBlank()) {
            return DecodeResult.Failure(BackupError.InvalidFormat())
        }
        val root = try {
            JSONObject(raw)
        } catch (_: JSONException) {
            return DecodeResult.Failure(BackupError.CorruptedBackup())
        }
        val format = root.optString("format", "")
        if (format != FORMAT_PLAIN) {
            return DecodeResult.Failure(BackupError.InvalidFormat())
        }
        val versionValue = root.opt("schemaVersion")
        val schemaVersion = (versionValue as? Number)?.toInt()
            ?: return DecodeResult.Failure(BackupError.InvalidFormat())
        if (schemaVersion != SCHEMA_VERSION) {
            return DecodeResult.Failure(BackupError.UnsupportedVersion(schemaVersion))
        }
        val createdAt = (root.opt("createdAt") as? Number)?.toLong()
            ?: return DecodeResult.Failure(BackupError.CorruptedBackup())
        if (createdAt < 0L) {
            return DecodeResult.Failure(BackupError.CorruptedBackup())
        }
        val appVersion = root.optString("appVersion", "")
        val sectionsObj = root.optJSONObject("sections")
            ?: return DecodeResult.Failure(BackupError.CorruptedBackup())

        val included = buildSet {
            val arr = root.optJSONArray("includedSections")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val name = arr.optString(i)
                    BackupSection.entries.firstOrNull { it.name == name }?.let { add(it) }
                }
            }
        }

        return try {
            val library = if (BackupSection.LIBRARY in included) {
                sectionsObj.optJSONObject(BackupSection.LIBRARY.name)?.let(::decodeLibrary)
            } else null
            val playlists = if (BackupSection.PLAYLISTS in included) {
                sectionsObj.optJSONObject(BackupSection.PLAYLISTS.name)?.let(::decodePlaylists)
            } else null
            val smartPlaylistsJson = if (BackupSection.SMART_PLAYLISTS in included &&
                sectionsObj.has(BackupSection.SMART_PLAYLISTS.name) &&
                !sectionsObj.isNull(BackupSection.SMART_PLAYLISTS.name)
            ) {
                sectionsObj.optString(BackupSection.SMART_PLAYLISTS.name)
            } else null
            val history = if (BackupSection.HISTORY_AND_COUNTS in included) {
                sectionsObj.optJSONObject(BackupSection.HISTORY_AND_COUNTS.name)?.let(::decodeHistory)
            } else null
            val appearance = if (BackupSection.APPEARANCE in included) {
                sectionsObj.optJSONObject(BackupSection.APPEARANCE.name)?.let(::decodeAppearance)
            } else null
            val audio = if (BackupSection.AUDIO in included) {
                sectionsObj.optJSONObject(BackupSection.AUDIO.name)?.let(::decodeAudio)
            } else null
            val lyricsSyncJson = if (BackupSection.LYRICS_SYNC in included &&
                sectionsObj.has(BackupSection.LYRICS_SYNC.name) &&
                !sectionsObj.isNull(BackupSection.LYRICS_SYNC.name)
            ) {
                sectionsObj.optString(BackupSection.LYRICS_SYNC.name)
            } else null
            val importedLyrics = if (BackupSection.IMPORTED_LYRICS in included) {
                sectionsObj.optJSONArray(BackupSection.IMPORTED_LYRICS.name)?.let(::decodeImportedLyrics)
            } else null
            val localTags = if (BackupSection.LOCAL_TAGS in included) {
                sectionsObj.optJSONArray(BackupSection.LOCAL_TAGS.name)?.let(::decodeLocalTags)
            } else null
            val appSettings = if (BackupSection.APP_SETTINGS in included) {
                sectionsObj.optJSONObject(BackupSection.APP_SETTINGS.name)?.let(::decodeAppSettings)
            } else null

            DecodeResult.Success(
                AuraBackupEnvelope(
                    schemaVersion = schemaVersion,
                    createdAt = createdAt,
                    appVersion = appVersion,
                    includedSections = included,
                    library = library,
                    playlists = playlists,
                    smartPlaylistsJson = smartPlaylistsJson,
                    history = history,
                    appearance = appearance,
                    audio = audio,
                    lyricsSyncJson = lyricsSyncJson,
                    importedLyrics = importedLyrics,
                    localTags = localTags,
                    appSettings = appSettings
                )
            )
        } catch (e: BackupDecodeException) {
            DecodeResult.Failure(e.error)
        } catch (_: JSONException) {
            DecodeResult.Failure(BackupError.CorruptedBackup())
        }
    }

    private class BackupDecodeException(val error: BackupError) : RuntimeException(error.message)

    private fun encodeSong(raw: BackupSong): JSONObject {
        val song = sanitizeSong(raw)
        return JSONObject().apply {
            put("id", song.id)
            put("title", song.title)
            put("artist", song.artist)
            put("album", song.album)
            put("artworkUrl", song.artworkUrl)
            put("durationSeconds", song.durationSeconds)
            put("source", song.source)
            put("streamUrl", song.streamUrl)
            put("bitrate", song.bitrate)
            put("format", song.format)
            put("extractorTier", song.extractorTier)
            put("audioCodec", song.audioCodec)
            if (song.localSizeBytes > 0L && song.localDurationMs > 0L) {
                put("localSizeBytes", song.localSizeBytes)
                put("localDurationMs", song.localDurationMs)
                song.originalLocalTags?.let { put("originalLocalTags", it) }
            }
        }
    }

    private fun decodeSong(obj: JSONObject): BackupSong {
        val source = obj.optString("source", "YOUTUBE").ifBlank { "YOUTUBE" }
        val raw = BackupSong(
            id = obj.optString("id", ""),
            title = obj.optString("title", ""),
            artist = obj.optString("artist", ""),
            album = obj.optString("album", ""),
            artworkUrl = obj.optString("artworkUrl", ""),
            durationSeconds = obj.optLong("durationSeconds", 0L).coerceAtLeast(0L),
            source = source,
            streamUrl = obj.optString("streamUrl", ""),
            bitrate = obj.optString("bitrate", ""),
            format = obj.optString("format", ""),
            extractorTier = obj.optString("extractorTier", ""),
            audioCodec = obj.optString("audioCodec", ""),
            localSizeBytes = obj.optLong("localSizeBytes", 0L).coerceAtLeast(0L),
            localDurationMs = obj.optLong("localDurationMs", 0L).coerceAtLeast(0L),
            originalLocalTags = if (obj.has("originalLocalTags") && !obj.isNull("originalLocalTags")) {
                obj.optString("originalLocalTags")
            } else null
        )
        return sanitizeSong(raw)
    }

    private fun encodeSongs(songs: List<BackupSong>): JSONArray = JSONArray().apply {
        songs.take(MAX_SONGS_PER_LIST).forEach { song ->
            if (song.id.isNotBlank()) put(encodeSong(song))
        }
    }

    private fun decodeSongs(arr: JSONArray?): List<BackupSong> {
        if (arr == null) return emptyList()
        if (arr.length() > MAX_SONGS_PER_LIST) {
            throw BackupDecodeException(BackupError.SizeLimitExceeded(MAX_SONGS_PER_LIST.toLong(), "Song list exceeds maximum entry count."))
        }
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val song = decodeSong(obj)
                if (song.id.isNotBlank()) add(song)
            }
        }
    }

    private fun encodePairs(pairs: List<Pair<String, String>>): JSONArray = JSONArray().apply {
        pairs.take(MAX_SONGS_PER_LIST).forEach { (a, b) ->
            put(JSONObject().put("a", a).put("b", b))
        }
    }

    private fun decodePairs(arr: JSONArray?): List<Pair<String, String>> {
        if (arr == null) return emptyList()
        if (arr.length() > MAX_SONGS_PER_LIST) {
            throw BackupDecodeException(BackupError.SizeLimitExceeded(MAX_SONGS_PER_LIST.toLong(), "Pair list exceeds maximum entry count."))
        }
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val a = obj.optString("a", "")
                if (a.isNotBlank()) add(a to obj.optString("b", ""))
            }
        }
    }

    private fun encodeTypedMap(
        map: Map<String, TypedPrefValue>,
        allowedKeys: Set<String>? = null
    ): JSONObject = JSONObject().apply {
        map.forEach { (key, prefValue) ->
            if (isForbiddenKey(key)) return@forEach
            if (allowedKeys != null && key !in allowedKeys) return@forEach
            val entry = when (prefValue) {
                is TypedPrefValue.BoolValue -> JSONObject().put("t", "bool").put("v", prefValue.value)
                is TypedPrefValue.IntValue -> JSONObject().put("t", "int").put("v", prefValue.value)
                is TypedPrefValue.LongValue -> JSONObject().put("t", "long").put("v", prefValue.value)
                is TypedPrefValue.FloatValue -> {
                    if (!prefValue.value.isFinite()) return@forEach
                    JSONObject().put("t", "float").put("v", prefValue.value.toDouble())
                }
                is TypedPrefValue.StringValue -> JSONObject().put("t", "string").put("v", sanitizeDataStoreString(key, prefValue.value))
                is TypedPrefValue.StringSetValue -> JSONObject().put("t", "stringSet").put("v", JSONArray(prefValue.value.toList()))
            }
            put(key, entry)
        }
    }

    private fun decodeTypedMap(
        obj: JSONObject?,
        allowedKeys: Set<String>? = null
    ): Map<String, TypedPrefValue> {
        if (obj == null) return emptyMap()
        return buildMap {
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next() ?: continue
                if (isForbiddenKey(key)) continue
                if (allowedKeys != null && key !in allowedKeys) continue
                val entry = obj.optJSONObject(key) ?: continue
                val type = entry.optString("t", "")
                if (!entry.has("v")) continue
                val raw = entry.opt("v")
                val typed = when (type) {
                    "bool" -> (raw as? Boolean)?.let(TypedPrefValue::BoolValue)
                    "int" -> (raw as? Number)?.toInt()?.let(TypedPrefValue::IntValue)
                    "long" -> (raw as? Number)?.toLong()?.let(TypedPrefValue::LongValue)
                    "float" -> (raw as? Number)?.toFloat()?.takeIf { it.isFinite() }?.let(TypedPrefValue::FloatValue)
                    "string" -> (raw as? String)?.let { TypedPrefValue.StringValue(sanitizeDataStoreString(key, it)) }
                    "stringSet" -> (raw as? JSONArray)?.let { arr ->
                        val items = buildSet {
                            for (i in 0 until arr.length()) {
                                val item = arr.opt(i)
                                if (item is String) add(item)
                            }
                        }
                        TypedPrefValue.StringSetValue(items)
                    }
                    else -> null
                }
                if (typed != null) put(key, typed)
            }
        }
    }

    private fun sanitizeDataStoreString(key: String, value: String): String {
        if (key !in ONLINE_SONG_JSON_DATASTORE_KEYS || value.isBlank()) return value
        return runCatching {
            val arr = JSONArray(value)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                stripOnlineStreamUrls(obj)
                if (key == "playback_history" && obj.has("onlineSongJson") && !obj.isNull("onlineSongJson")) {
                    val nestedRaw = obj.optString("onlineSongJson")
                    runCatching {
                        val nestedObj = JSONObject(nestedRaw)
                        stripOnlineStreamUrls(nestedObj)
                        obj.put("onlineSongJson", nestedObj.toString())
                    }.onFailure {
                        obj.put("onlineSongJson", "")
                    }
                }
                obj.optJSONArray("onlineSongs")?.let { songs ->
                    for (j in 0 until songs.length()) {
                        songs.optJSONObject(j)?.let(::stripOnlineStreamUrls)
                    }
                }
                obj.optJSONArray("songs")?.let { songs ->
                    for (j in 0 until songs.length()) {
                        songs.optJSONObject(j)?.let(::stripOnlineStreamUrls)
                    }
                }
            }
            arr.toString()
        }.getOrElse { "[]" }
    }

    private fun stripOnlineStreamUrls(obj: JSONObject) {
        val source = obj.optString("source", "")
        if (!source.equals("LOCAL", ignoreCase = true) && obj.has("streamUrl")) {
            obj.put("streamUrl", "")
        }
    }

    private fun encodeLibrary(data: BackupLibraryData): JSONObject = JSONObject().apply {
        put("likedSongs", encodeSongs(data.likedSongs))
        put("librarySongs", encodeSongs(data.librarySongs))
        put("albums", encodePairs(data.albums))
        put("artists", encodePairs(data.artists))
        data.localOnlyMode?.let { put("localOnlyMode", it) }
        data.allowedLocalFolders?.let { put("allowedLocalFolders", JSONArray(it.toList())) }
    }

    private fun decodeLibrary(obj: JSONObject): BackupLibraryData {
        val folders = obj.optJSONArray("allowedLocalFolders")?.let { arr ->
            buildSet {
                for (i in 0 until arr.length()) {
                    val item = arr.opt(i)
                    if (item is String && item.isNotBlank()) add(item)
                }
            }
        }
        return BackupLibraryData(
            likedSongs = decodeSongs(obj.optJSONArray("likedSongs")),
            librarySongs = decodeSongs(obj.optJSONArray("librarySongs")),
            albums = decodePairs(obj.optJSONArray("albums")),
            artists = decodePairs(obj.optJSONArray("artists")),
            localOnlyMode = if (obj.has("localOnlyMode") && obj.opt("localOnlyMode") is Boolean) {
                obj.optBoolean("localOnlyMode")
            } else null,
            allowedLocalFolders = folders
        )
    }

    private fun encodePlaylists(data: BackupPlaylistsData): JSONObject = JSONObject().apply {
        put("pairs", encodePairs(data.pairs))
        val items = JSONArray()
        data.playlists.take(MAX_PLAYLIST_COUNT).forEach { playlist ->
            if (playlist.name.isBlank()) return@forEach
            val row = JSONObject()
                .put("name", playlist.name)
                .put("songs", encodeSongs(playlist.songs))
            playlist.browseId?.takeIf { it.isNotBlank() }?.let { row.put("browseId", it) }
            items.put(row)
        }
        put("playlists", items)
    }

    private fun decodePlaylists(obj: JSONObject): BackupPlaylistsData {
        val arr = obj.optJSONArray("playlists")
        if (arr != null && arr.length() > MAX_PLAYLIST_COUNT) {
            throw BackupDecodeException(BackupError.SizeLimitExceeded(MAX_PLAYLIST_COUNT.toLong(), "Playlist count exceeds limit."))
        }
        val playlists = buildList {
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val row = arr.optJSONObject(i) ?: continue
                    val name = row.optString("name", "")
                    if (name.isBlank()) continue
                    val browseId = row.optString("browseId", "").takeIf { it.isNotBlank() }
                    add(
                        BackupPlaylist(
                            name = name,
                            songs = decodeSongs(row.optJSONArray("songs")),
                            browseId = browseId
                        )
                    )
                }
            }
        }
        return BackupPlaylistsData(
            pairs = decodePairs(obj.optJSONArray("pairs")),
            playlists = playlists
        )
    }

    private fun encodeHistory(data: BackupHistoryData): JSONObject = JSONObject().apply {
        put("recentSongs", encodeSongs(data.recentSongs))
        val timestamps = JSONObject()
        data.timestamps.forEach { (id, ts) ->
            if (id.isNotBlank() && ts > 0L) timestamps.put(id, ts)
        }
        put("timestamps", timestamps)
        val details = JSONObject()
        data.listenDetails.forEach { (id, detail) ->
            if (id.isNotBlank() && detail.ms >= 0L && detail.outcome in VALID_OUTCOMES) {
                details.put(id, JSONObject().put("ms", detail.ms).put("outcome", detail.outcome))
            }
        }
        put("listenDetails", details)
        val counts = JSONObject()
        data.playCounts.forEach { (id, count) ->
            if (id.isNotBlank() && count >= 0) counts.put(id, count)
        }
        put("playCounts", counts)
    }

    private fun decodeHistory(obj: JSONObject): BackupHistoryData {
        val timestamps = buildMap {
            val tsObj = obj.optJSONObject("timestamps") ?: return@buildMap
            val keys = tsObj.keys()
            while (keys.hasNext()) {
                val id = keys.next() ?: continue
                val ts = (tsObj.opt(id) as? Number)?.toLong() ?: continue
                if (id.isNotBlank() && ts > 0L) put(id, ts)
            }
        }
        val listenDetails = buildMap {
            val detailsObj = obj.optJSONObject("listenDetails") ?: return@buildMap
            val keys = detailsObj.keys()
            while (keys.hasNext()) {
                val id = keys.next() ?: continue
                val row = detailsObj.optJSONObject(id) ?: continue
                val ms = (row.opt("ms") as? Number)?.toLong() ?: continue
                val outcome = row.optString("outcome", "")
                if (id.isNotBlank() && ms >= 0L && outcome in VALID_OUTCOMES) {
                    put(id, BackupListenDetail(ms, outcome))
                }
            }
        }
        val playCounts = buildMap {
            val countsObj = obj.optJSONObject("playCounts") ?: return@buildMap
            val keys = countsObj.keys()
            while (keys.hasNext()) {
                val id = keys.next() ?: continue
                val count = (countsObj.opt(id) as? Number)?.toInt() ?: continue
                if (id.isNotBlank() && count >= 0) put(id, count)
            }
        }
        return BackupHistoryData(
            recentSongs = decodeSongs(obj.optJSONArray("recentSongs")),
            timestamps = timestamps,
            listenDetails = listenDetails,
            playCounts = playCounts
        )
    }

    private fun encodeAppearance(data: BackupAppearanceData): JSONObject = JSONObject().apply {
        put("libraryPrefs", encodeTypedMap(data.libraryPrefs))
        put("themeEnginePrefs", encodeTypedMap(data.themeEnginePrefs))
        put("playerStudioPrefs", encodeTypedMap(data.playerStudioPrefs))
    }

    private fun decodeAppearance(obj: JSONObject): BackupAppearanceData = BackupAppearanceData(
        libraryPrefs = decodeTypedMap(obj.optJSONObject("libraryPrefs")),
        themeEnginePrefs = decodeTypedMap(obj.optJSONObject("themeEnginePrefs")),
        playerStudioPrefs = decodeTypedMap(obj.optJSONObject("playerStudioPrefs"))
    )

    private fun encodeAudio(data: BackupAudioData): JSONObject = JSONObject().apply {
        data.audioQualityBitrate?.let { put("audioQualityBitrate", it) }
        put("playbackOptions", encodeTypedMap(data.playbackOptions))
        put("downloadSettings", encodeTypedMap(data.downloadSettings, ALLOWED_DOWNLOAD_KEYS))
    }

    private fun decodeAudio(obj: JSONObject): BackupAudioData = BackupAudioData(
        audioQualityBitrate = if (obj.has("audioQualityBitrate") && obj.opt("audioQualityBitrate") is String) {
            obj.optString("audioQualityBitrate")
        } else null,
        playbackOptions = decodeTypedMap(obj.optJSONObject("playbackOptions")),
        downloadSettings = decodeTypedMap(obj.optJSONObject("downloadSettings"), ALLOWED_DOWNLOAD_KEYS)
    )

    private fun encodeAppSettings(data: BackupAppSettingsData): JSONObject = JSONObject().apply {
        put("libraryDisplayPrefs", encodeTypedMap(data.libraryDisplayPrefs))
        put("dataStorePrefs", encodeTypedMap(data.dataStorePrefs))
    }

    private fun decodeAppSettings(obj: JSONObject): BackupAppSettingsData = BackupAppSettingsData(
        libraryDisplayPrefs = decodeTypedMap(obj.optJSONObject("libraryDisplayPrefs")),
        dataStorePrefs = decodeTypedMap(obj.optJSONObject("dataStorePrefs"))
    )

    private fun encodeImportedLyrics(items: List<BackupImportedLyric>): JSONArray = JSONArray().apply {
        items.take(MAX_IMPORTED_LYRICS_COUNT).forEach { lyric ->
            if (!isValidLyricFileName(lyric.fileName)) return@forEach
            val bytes = lyric.contentJson.toByteArray(Charsets.UTF_8).size
            if (bytes !in 1..MAX_SINGLE_LYRIC_BYTES) return@forEach
            put(
                JSONObject()
                    .put("fileName", lyric.fileName)
                    .put("contentJson", lyric.contentJson)
            )
        }
    }

    private fun decodeImportedLyrics(arr: JSONArray): List<BackupImportedLyric> {
        if (arr.length() > MAX_IMPORTED_LYRICS_COUNT) {
            throw BackupDecodeException(
                BackupError.SizeLimitExceeded(MAX_IMPORTED_LYRICS_COUNT.toLong(), "Too many imported lyrics files.")
            )
        }
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val fileName = obj.optString("fileName", "")
                if (!isValidLyricFileName(fileName)) {
                    throw BackupDecodeException(BackupError.InvalidFormat("Invalid lyrics filename in backup."))
                }
                val contentJson = obj.optString("contentJson", "")
                val byteSize = contentJson.toByteArray(Charsets.UTF_8).size
                if (byteSize !in 1..MAX_SINGLE_LYRIC_BYTES) {
                    throw BackupDecodeException(BackupError.SizeLimitExceeded(MAX_SINGLE_LYRIC_BYTES.toLong(), "Imported lyrics entry exceeds size limit."))
                }
                try {
                    JSONObject(contentJson)
                } catch (_: JSONException) {
                    throw BackupDecodeException(BackupError.CorruptedBackup("Imported lyrics payload is not valid JSON."))
                }
                add(BackupImportedLyric(fileName, contentJson))
            }
        }
    }

    private fun encodeLocalTags(items: List<BackupLocalTag>): JSONArray = JSONArray().apply {
        items.take(MAX_LOCAL_TAGS_COUNT).forEach { tag ->
            if (!isValidTagFileName(tag.fileName)) return@forEach
            val tagBytes = tag.contentJson.toByteArray(Charsets.UTF_8).size
            if (tagBytes !in 1..MAX_TAG_JSON_BYTES) return@forEach
            val obj = JSONObject()
                .put("fileName", tag.fileName)
                .put("contentJson", tag.contentJson)
            val coverName = tag.coverFileName
            val coverB64 = tag.coverBase64
            if (coverName != null && coverB64 != null && isValidCoverFileName(coverName)) {
                val decoded = try {
                    Base64.getDecoder().decode(coverB64)
                } catch (_: IllegalArgumentException) {
                    null
                }
                if (decoded != null && decoded.size in 1..MAX_COVER_BYTES) {
                    obj.put("coverFileName", coverName)
                    obj.put("coverBase64", coverB64)
                }
            }
            put(obj)
        }
    }

    private fun decodeLocalTags(arr: JSONArray): List<BackupLocalTag> {
        if (arr.length() > MAX_LOCAL_TAGS_COUNT) {
            throw BackupDecodeException(
                BackupError.SizeLimitExceeded(MAX_LOCAL_TAGS_COUNT.toLong(), "Too many local tag overrides.")
            )
        }
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val fileName = obj.optString("fileName", "")
                if (!isValidTagFileName(fileName)) {
                    throw BackupDecodeException(BackupError.InvalidFormat("Invalid local tag filename in backup."))
                }
                val contentJson = obj.optString("contentJson", "")
                val tagBytes = contentJson.toByteArray(Charsets.UTF_8).size
                if (tagBytes !in 1..MAX_TAG_JSON_BYTES) {
                    throw BackupDecodeException(BackupError.SizeLimitExceeded(MAX_TAG_JSON_BYTES.toLong(), "Local tag entry exceeds size limit."))
                }
                try {
                    JSONObject(contentJson)
                } catch (_: JSONException) {
                    throw BackupDecodeException(BackupError.CorruptedBackup("Local tag payload is not valid JSON."))
                }
                val hasCoverName = obj.has("coverFileName") && !obj.isNull("coverFileName")
                val hasCoverData = obj.has("coverBase64") && !obj.isNull("coverBase64")
                var coverFileName: String? = null
                var coverBase64: String? = null
                if (hasCoverName || hasCoverData) {
                    val name = obj.optString("coverFileName", "")
                    val b64 = obj.optString("coverBase64", "")
                    if (!isValidCoverFileName(name)) {
                        throw BackupDecodeException(BackupError.InvalidFormat("Invalid cover filename in backup."))
                    }
                    val decoded = try {
                        Base64.getDecoder().decode(b64)
                    } catch (_: IllegalArgumentException) {
                        throw BackupDecodeException(BackupError.CorruptedBackup("Invalid cover image encoding."))
                    }
                    if (decoded.size !in 1..MAX_COVER_BYTES) {
                        throw BackupDecodeException(BackupError.SizeLimitExceeded(MAX_COVER_BYTES.toLong(), "Cover image exceeds size limit."))
                    }
                    coverFileName = name
                    coverBase64 = b64
                }
                add(BackupLocalTag(fileName, contentJson, coverFileName, coverBase64))
            }
        }
    }
}
