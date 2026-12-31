package com.aman.auramusic.backup

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

object AuraBackupValidator {
    fun validate(envelope: AuraBackupEnvelope): List<String> = buildList {
        if (envelope.schemaVersion != AuraBackupCodec.SCHEMA_VERSION) {
            add("Unsupported backup schema version: ${envelope.schemaVersion}.")
        }
        if (envelope.createdAt < 0L) {
            add("Invalid backup creation timestamp.")
        }
        envelope.library?.let { lib ->
            if (lib.likedSongs.size > AuraBackupCodec.MAX_SONGS_PER_LIST) {
                add("Liked songs exceed maximum limit.")
            }
            if (lib.librarySongs.size > AuraBackupCodec.MAX_SONGS_PER_LIST) {
                add("Library songs exceed maximum limit.")
            }
        }
        envelope.playlists?.let { playlists ->
            if (playlists.playlists.size > AuraBackupCodec.MAX_PLAYLIST_COUNT) {
                add("Playlist count exceeds maximum limit.")
            }
            playlists.playlists.forEach { playlist ->
                if (playlist.songs.size > AuraBackupCodec.MAX_SONGS_PER_LIST) {
                    add("Playlist '${playlist.name}' exceeds song limit.")
                }
            }
        }
        envelope.history?.let { history ->
            if (history.recentSongs.size > AuraBackupCodec.MAX_SONGS_PER_LIST) {
                add("History songs exceed maximum limit.")
            }
        }
        envelope.importedLyrics?.let { lyrics ->
            if (lyrics.size > AuraBackupCodec.MAX_IMPORTED_LYRICS_COUNT) {
                add("Imported lyrics count exceeds maximum limit.")
            }
            lyrics.forEach { entry ->
                if (!AuraBackupCodec.isValidLyricFileName(entry.fileName)) {
                    add("Invalid imported lyric filename: ${entry.fileName}.")
                }
                if (entry.contentJson.toByteArray(Charsets.UTF_8).size !in 1..AuraBackupCodec.MAX_SINGLE_LYRIC_BYTES) {
                    add("Imported lyric '${entry.fileName}' exceeds size limit.")
                }
            }
        }
        envelope.localTags?.let { tags ->
            if (tags.size > AuraBackupCodec.MAX_LOCAL_TAGS_COUNT) {
                add("Local tags count exceeds maximum limit.")
            }
            tags.forEach { tag ->
                if (!AuraBackupCodec.isValidTagFileName(tag.fileName)) {
                    add("Invalid local tag filename: ${tag.fileName}.")
                }
                if (tag.contentJson.toByteArray(Charsets.UTF_8).size !in 1..AuraBackupCodec.MAX_TAG_JSON_BYTES) {
                    add("Local tag '${tag.fileName}' exceeds size limit.")
                }
                val coverName = tag.coverFileName
                val coverData = tag.coverBase64
                if (coverName != null || coverData != null) {
                    if (coverName == null || coverData == null || !AuraBackupCodec.isValidCoverFileName(coverName)) {
                        add("Invalid cover metadata for tag '${tag.fileName}'.")
                    } else {
                        val size = estimateDecodedBase64Size(coverData)
                        if (size !in 1..AuraBackupCodec.MAX_COVER_BYTES) {
                            add("Cover image for tag '${tag.fileName}' exceeds size limit.")
                        }
                    }
                }
            }
        }
    }

    private fun estimateDecodedBase64Size(encoded: String): Int {
        if (encoded.isEmpty()) return -1
        var len = encoded.length
        while (len > 0 && encoded[len - 1].isWhitespace()) len--
        var start = 0
        while (start < len && encoded[start].isWhitespace()) start++
        val trimmedLen = len - start
        if (trimmedLen <= 0 || trimmedLen % 4 != 0) return -1
        var padding = 0
        if (encoded[len - 1] == '=') padding++
        if (trimmedLen >= 2 && encoded[len - 2] == '=') padding++
        val dataEnd = len - padding
        for (i in start until dataEnd) {
            val c = encoded[i]
            val valid = (c in 'A'..'Z') || (c in 'a'..'z') || (c in '0'..'9') || c == '+' || c == '/'
            if (!valid) return -1
        }
        val decoded = (trimmedLen / 4) * 3 - padding
        return if (decoded > 0) decoded else -1
    }

    fun matchesPrefValueType(prefStore: String, key: String, value: TypedPrefValue): Boolean =
        when (prefStore) {
            "apple_music_library_store" -> when (key) {
                "dynamic_colors", "lyric_blur", "apple_animated_artwork", "apple_square_artwork" ->
                    value is TypedPrefValue.BoolValue
                "lyric_size", "app_skin" ->
                    value is TypedPrefValue.StringValue
                else -> false
            }
            "aura_theme_engine_prefs" -> when (key) {
                "theme_preset", "theme_appearance_mode", "nav_bar_style",
                "nav_studio_settings_v1", "custom_colors_v1", "aura_glass_preset" ->
                    value is TypedPrefValue.StringValue
                "glass_look_level", "aura_glass_tint_argb" ->
                    value is TypedPrefValue.IntValue
                "glass_refraction_enabled" ->
                    value is TypedPrefValue.BoolValue
                "aura_glass_blur_dp", "aura_glass_opacity",
                "aura_glass_saturation", "aura_glass_border_alpha" ->
                    value is TypedPrefValue.FloatValue && value.value.isFinite()
                else -> true
            }
            "aura_player_studio" -> when (key) {
                "hidden", "selectedFolders" -> value is TypedPrefValue.StringSetValue
                "pinnedFolder" -> value is TypedPrefValue.StringValue
                else -> value is TypedPrefValue.IntValue
            }
            "aura_download_storage" -> when (key) {
                "bitrate", "cacheMb" -> value is TypedPrefValue.IntValue
                "unmetered" -> value is TypedPrefValue.BoolValue
                else -> false
            }
            "aura_library_display" -> when (key) {
                "pins", "hidden" -> value is TypedPrefValue.StringSetValue
                else -> false
            }
            "aura_playback_options" -> matchesPlaybackOptionType(key, value)
            else -> true
        }

    private fun matchesPlaybackOptionType(key: String, value: TypedPrefValue): Boolean {
        if (key == "audio_pro") return value is TypedPrefValue.StringValue
        if (key.contains("eq_preamp_")) return value is TypedPrefValue.FloatValue && value.value.isFinite()
        if (key.contains("eq_profile_")) return value is TypedPrefValue.StringValue
        val boolSuffixes = setOf(
            "equalizer", "eq_bypass_lossless", "eq_circular_view", "normalize", "rotate",
            "ambient_lyrics", "ambient_oled", "ask", "auto8", "bluetooth", "download",
            "keepShuffle", "more", "mute", "noRepeatMore", "persistent", "remember",
            "screen", "searchSingle", "shuffled", "skip", "skip_silence", "stop", "total"
        )
        val intSuffixes = setOf(
            "bass", "middle", "treble", "depth", "fade", "frequency", "eq_circle_points"
        )
        val stringSuffixes = setOf(
            "eq_bands", "eq_view_mode", "eq_custom_presets", "orbit_layout",
            "lyricInfo", "repeatMode", "streaming_engine"
        )
        val matchesSuffix: (Set<String>) -> Boolean = { suffixes ->
            key in suffixes || suffixes.any { key.endsWith("_$it") }
        }
        return when {
            matchesSuffix(boolSuffixes) -> value is TypedPrefValue.BoolValue
            matchesSuffix(intSuffixes) -> value is TypedPrefValue.IntValue
            matchesSuffix(stringSuffixes) -> value is TypedPrefValue.StringValue
            else -> true
        }
    }

    val KNOWN_DATASTORE_TYPES: Map<String, Class<out TypedPrefValue>> = mapOf(
        "username" to TypedPrefValue.StringValue::class.java,
        "karaoke_mode" to TypedPrefValue.BoolValue::class.java,
        "lyric_font_scale" to TypedPrefValue.FloatValue::class.java,
        "lyric_blur_strength" to TypedPrefValue.FloatValue::class.java,
        "crossfade_enabled" to TypedPrefValue.BoolValue::class.java,
        "gapless_enabled" to TypedPrefValue.BoolValue::class.java,
        "skip_silence" to TypedPrefValue.BoolValue::class.java,
        "smart_audio_focus" to TypedPrefValue.BoolValue::class.java,
        "playlist_grid_columns" to TypedPrefValue.IntValue::class.java,
        "dynamic_artwork_colors" to TypedPrefValue.BoolValue::class.java,
        "color_preset" to TypedPrefValue.StringValue::class.java,
        "custom_palette_hexes" to TypedPrefValue.StringValue::class.java,
        "player_theme_mode" to TypedPrefValue.StringValue::class.java,
        "enable_player_color" to TypedPrefValue.BoolValue::class.java,
        "enable_mini_player_color" to TypedPrefValue.BoolValue::class.java,
        "enable_full_app_dynamic_theme" to TypedPrefValue.BoolValue::class.java,
        "app_palette_mode" to TypedPrefValue.StringValue::class.java,
        "app_color_preset" to TypedPrefValue.StringValue::class.java,
        "app_custom_palette_hexes" to TypedPrefValue.StringValue::class.java,
        "change_theme_enabled" to TypedPrefValue.BoolValue::class.java,
        "theme_scope" to TypedPrefValue.StringValue::class.java,
        "theme_color_style" to TypedPrefValue.StringValue::class.java,
        "lockscreen_lyrics_enabled" to TypedPrefValue.BoolValue::class.java,
        "rgb_mode_enabled" to TypedPrefValue.BoolValue::class.java,
        "theme_home_enabled" to TypedPrefValue.BoolValue::class.java,
        "theme_explore_enabled" to TypedPrefValue.BoolValue::class.java,
        "theme_library_enabled" to TypedPrefValue.BoolValue::class.java,
        "theme_album_detail_enabled" to TypedPrefValue.BoolValue::class.java,
        "theme_artist_detail_enabled" to TypedPrefValue.BoolValue::class.java,
        "theme_playlist_detail_enabled" to TypedPrefValue.BoolValue::class.java,
        "theme_mode" to TypedPrefValue.StringValue::class.java,
        "favorite_ids" to TypedPrefValue.StringValue::class.java,
        "favorite_online_songs" to TypedPrefValue.StringValue::class.java,
        "recent_searches" to TypedPrefValue.StringValue::class.java,
        "playback_history" to TypedPrefValue.StringValue::class.java,
        "playlists" to TypedPrefValue.StringValue::class.java,
        "saved_online_playlists" to TypedPrefValue.StringValue::class.java,
        "saved_online_artists" to TypedPrefValue.StringValue::class.java,
        "saved_online_albums" to TypedPrefValue.StringValue::class.java
    )

    fun matchesDataStoreValueType(key: String, value: TypedPrefValue, existing: Any?): Boolean {
        val knownType = KNOWN_DATASTORE_TYPES[key]
        if (knownType != null) {
            if (value is TypedPrefValue.FloatValue && !value.value.isFinite()) return false
            return value::class.java == knownType
        }
        if (value is TypedPrefValue.FloatValue && !value.value.isFinite()) return false
        return when (existing) {
            null -> true
            is Boolean -> value is TypedPrefValue.BoolValue
            is Int -> value is TypedPrefValue.IntValue
            is Long -> value is TypedPrefValue.LongValue
            is Float -> value is TypedPrefValue.FloatValue
            is String -> value is TypedPrefValue.StringValue
            is Set<*> -> value is TypedPrefValue.StringSetValue
            else -> false
        }
    }

    fun findInvalidPrefKeys(prefStore: String, entries: Map<String, TypedPrefValue>): List<String> =
        entries.entries.mapNotNull { (key, value) ->
            if (!AuraBackupCodec.isForbiddenKey(key) && !matchesPrefValueType(prefStore, key, value)) key else null
        }

    fun findInvalidDataStoreKeys(
        entries: Map<String, TypedPrefValue>,
        existingEntries: Map<String, Any>
    ): List<String> = entries.entries.mapNotNull { (key, value) ->
        if (!AuraBackupCodec.isForbiddenKey(key) && !matchesDataStoreValueType(key, value, existingEntries[key])) key else null
    }

    fun warningsFor(envelope: AuraBackupEnvelope): List<String> = buildList {
        if (BackupSection.LIBRARY in envelope.includedSections &&
            !envelope.library?.allowedLocalFolders.isNullOrEmpty()
        ) {
            add("Allowed local folder paths may differ on another device and may need re-selecting.")
        }
        if (BackupSection.APPEARANCE in envelope.includedSections) {
            val studio = envelope.appearance?.playerStudioPrefs.orEmpty()
            val hasSelected = (studio["selectedFolders"] as? TypedPrefValue.StringSetValue)?.value?.isNotEmpty() == true
            val hasHidden = (studio["hidden"] as? TypedPrefValue.StringSetValue)?.value?.isNotEmpty() == true
            val hasPinned = (studio["pinnedFolder"] as? TypedPrefValue.StringValue)?.value?.isNotBlank() == true
            if (hasSelected || hasHidden || hasPinned) {
                add("Folder selection and pinned folder paths from Player Studio are device-specific.")
            }
        }
        if (BackupSection.LOCAL_TAGS in envelope.includedSections && !envelope.localTags.isNullOrEmpty()) {
            add("Local tag overrides are bound to MediaStore IDs and exact file metadata from the original device.")
        }
    }

    fun summarize(envelope: AuraBackupEnvelope, encrypted: Boolean): BackupSummary {
        val counts = linkedMapOf<BackupSection, Int>()
        envelope.includedSections.forEach { section ->
            val count = when (section) {
                BackupSection.LIBRARY -> envelope.library?.let {
                    it.likedSongs.size + it.librarySongs.size + it.albums.size + it.artists.size +
                        (if (it.localOnlyMode != null) 1 else 0) +
                        (it.allowedLocalFolders?.size ?: 0)
                } ?: 0
                BackupSection.PLAYLISTS -> envelope.playlists?.let {
                    maxOf(it.pairs.size, it.playlists.size)
                } ?: 0
                BackupSection.SMART_PLAYLISTS -> countJsonArray(envelope.smartPlaylistsJson)
                BackupSection.HISTORY_AND_COUNTS -> envelope.history?.let {
                    it.recentSongs.size + it.playCounts.size
                } ?: 0
                BackupSection.APPEARANCE -> envelope.appearance?.let {
                    it.libraryPrefs.size + it.themeEnginePrefs.size + it.playerStudioPrefs.size
                } ?: 0
                BackupSection.AUDIO -> envelope.audio?.let {
                    (if (it.audioQualityBitrate != null) 1 else 0) +
                        it.playbackOptions.size +
                        it.downloadSettings.size
                } ?: 0
                BackupSection.LYRICS_SYNC -> countJsonObject(envelope.lyricsSyncJson)
                BackupSection.IMPORTED_LYRICS -> envelope.importedLyrics?.size ?: 0
                BackupSection.LOCAL_TAGS -> envelope.localTags?.size ?: 0
                BackupSection.APP_SETTINGS -> envelope.appSettings?.let {
                    it.libraryDisplayPrefs.size + it.dataStorePrefs.size
                } ?: 0
            }
            counts[section] = count
        }
        return BackupSummary(
            createdAt = envelope.createdAt,
            appVersion = envelope.appVersion,
            schemaVersion = envelope.schemaVersion,
            encrypted = encrypted,
            sectionCounts = counts,
            warnings = warningsFor(envelope)
        )
    }

    fun mergeSongLists(
        existing: List<BackupSong>,
        incoming: List<BackupSong>,
        mode: RestoreMode
    ): List<BackupSong> {
        val cleanIncoming = incoming.filter { it.id.isNotBlank() }.map(AuraBackupCodec::sanitizeSong)
        if (mode == RestoreMode.REPLACE) {
            return cleanIncoming.distinctBy { it.id }
        }
        val cleanExisting = existing.filter { it.id.isNotBlank() }.map(AuraBackupCodec::sanitizeSong)
        return (cleanExisting + cleanIncoming).distinctBy { it.id }
    }

    fun mergePairLists(
        existing: List<Pair<String, String>>,
        incoming: List<Pair<String, String>>,
        mode: RestoreMode
    ): List<Pair<String, String>> {
        fun key(pair: Pair<String, String>) = pair.first.trim().lowercase()
        val cleanIncoming = incoming.filter { it.first.isNotBlank() }.distinctBy(::key)
        if (mode == RestoreMode.REPLACE) return cleanIncoming
        val result = existing.filter { it.first.isNotBlank() }.distinctBy(::key).toMutableList()
        val seen = result.mapTo(hashSetOf(), ::key)
        cleanIncoming.forEach { pair ->
            if (seen.add(key(pair))) result.add(pair)
        }
        return result
    }

    fun mergePlayCounts(
        existing: Map<String, Int>,
        incoming: Map<String, Int>,
        mode: RestoreMode
    ): Map<String, Int> {
        val cleanIncoming = incoming.filter { (k, v) -> k.isNotBlank() && v >= 0 }
        if (mode == RestoreMode.REPLACE) return cleanIncoming
        val result = existing.filter { (k, v) -> k.isNotBlank() && v >= 0 }.toMutableMap()
        cleanIncoming.forEach { (id, count) ->
            result[id] = maxOf(result[id] ?: 0, count)
        }
        return result
    }

    fun <V> mergeStringMaps(
        existing: Map<String, V>,
        incoming: Map<String, V>,
        mode: RestoreMode
    ): Map<String, V> = if (mode == RestoreMode.REPLACE) {
        incoming.toMap()
    } else {
        incoming + existing
    }

    fun mergeStringSets(
        existing: Set<String>,
        incoming: Set<String>,
        mode: RestoreMode
    ): Set<String> = if (mode == RestoreMode.REPLACE) {
        incoming.toSet()
    } else {
        existing + incoming
    }

    fun mergeTimestamps(
        existing: Map<String, Long>,
        incoming: Map<String, Long>,
        mode: RestoreMode
    ): Map<String, Long> {
        val cleanIncoming = incoming.filter { (k, v) -> k.isNotBlank() && v > 0L }
        if (mode == RestoreMode.REPLACE) return cleanIncoming
        val result = existing.filter { (k, v) -> k.isNotBlank() && v > 0L }.toMutableMap()
        cleanIncoming.forEach { (id, ts) ->
            result[id] = maxOf(result[id] ?: 0L, ts)
        }
        return result
    }

    fun mergeSmartPlaylists(
        existingJson: String,
        incomingJson: String,
        mode: RestoreMode,
        limit: Int = 40
    ): String {
        val parsedExisting = parseSmartPlaylistObjects(existingJson)
        val parsedIncoming = parseSmartPlaylistObjects(incomingJson)
        val merged = JSONArray()
        val seenNames = hashSetOf<String>()
        val source = if (mode == RestoreMode.REPLACE) parsedIncoming else parsedExisting + parsedIncoming
        for (obj in source) {
            if (merged.length() >= limit) break
            val name = obj.optString("name", "").trim()
            if (name.isBlank()) continue
            if (seenNames.add(name.lowercase())) {
                merged.put(obj)
            }
        }
        return merged.toString()
    }

    private fun parseSmartPlaylistObjects(raw: String): List<JSONObject> {
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let(::add)
                }
            }
        } catch (_: JSONException) {
            emptyList()
        }
    }

    private fun countJsonArray(raw: String?): Int {
        if (raw.isNullOrBlank()) return 0
        return try {
            JSONArray(raw).length()
        } catch (_: JSONException) {
            0
        }
    }

    private fun countJsonObject(raw: String?): Int {
        if (raw.isNullOrBlank()) return 0
        return try {
            JSONObject(raw).length()
        } catch (_: JSONException) {
            0
        }
    }
}
