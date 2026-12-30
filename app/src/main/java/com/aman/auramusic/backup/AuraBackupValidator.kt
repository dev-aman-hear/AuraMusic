package com.aman.auramusic.backup

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.util.Base64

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
                        val size = runCatching { Base64.getDecoder().decode(coverData).size }.getOrDefault(-1)
                        if (size !in 1..AuraBackupCodec.MAX_COVER_BYTES) {
                            add("Cover image for tag '${tag.fileName}' exceeds size limit.")
                        }
                    }
                }
            }
        }
    }

    fun warningsFor(envelope: AuraBackupEnvelope): List<String> = buildList {
        if (BackupSection.LIBRARY in envelope.includedSections &&
            !envelope.library?.allowedLocalFolders.isNullOrEmpty()
        ) {
            add("Allowed local folder paths may differ on another device and may need re-selecting.")
        }
        if (BackupSection.APPEARANCE in envelope.includedSections) {
            val studio = envelope.appearance?.playerStudioPrefs.orEmpty()
            val hasHidden = (studio["hidden"] as? TypedPrefValue.StringSetValue)?.value?.isNotEmpty() == true
            val hasPinned = (studio["pinnedFolder"] as? TypedPrefValue.StringValue)?.value?.isNotBlank() == true
            if (hasHidden || hasPinned) {
                add("Hidden folders and pinned folder paths from Player Studio are device-specific.")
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
