package com.aman.auramusic.backup

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.provider.OpenableColumns
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.aman.auramusic.BuildConfig
import com.aman.auramusic.data.model.Song
import com.aman.auramusic.data.repository.appDataStore
import com.aman.auramusic.online.model.AudioSource
import com.aman.auramusic.online.model.OnlineSong
import com.aman.auramusic.online.player.AUDIO_PRO_KEY
import com.aman.auramusic.online.player.LyricsOffsets
import com.aman.auramusic.online.player.decodeAudioPro
import com.aman.auramusic.ui.applemusic.AppleMusicLibraryStore
import com.aman.auramusic.ui.applemusic.ListenDetail
import com.aman.auramusic.ui.applemusic.ListenOutcome
import com.aman.auramusic.ui.applemusic.decodeListens
import com.aman.auramusic.ui.applemusic.decodeSmartPlaylists
import com.aman.auramusic.ui.applemusic.encodeLibrarySong
import com.aman.auramusic.ui.applemusic.encodeListens
import com.aman.auramusic.ui.applemusic.playlistPartKey
import com.aman.auramusic.ui.applemusic.readPlaylistParts
import com.aman.auramusic.ui.theme.engine.NavigationStudioSettings
import com.aman.auramusic.ui.theme.engine.PaletteLibrary
import com.aman.auramusic.ui.theme.engine.ThemePreset
import com.aman.auramusic.viewmodel.PlaylistImportIndex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Base64

data class LastBackupMeta(
    val timestampMs: Long,
    val itemCount: Int,
    val encrypted: Boolean
)

data class M3uImportResult(
    val playlistName: String,
    val matchedCount: Int,
    val totalEntries: Int
)

sealed class BackupInspectResult {
    data class Plain(val envelope: AuraBackupEnvelope, val summary: BackupSummary) : BackupInspectResult()
    data class Encrypted(val rawPayload: String) : BackupInspectResult()
    data class Failure(val error: BackupError) : BackupInspectResult()
}

class AuraBackupManager(context: Context) {
    private val app = context.applicationContext

    fun loadLastBackupMeta(): LastBackupMeta? {
        val prefs = app.getSharedPreferences(PREFS_BACKUP_META, Context.MODE_PRIVATE)
        val ts = prefs.getLong(KEY_LAST_BACKUP_AT, 0L)
        if (ts <= 0L) return null
        return LastBackupMeta(
            timestampMs = ts,
            itemCount = prefs.getInt(KEY_LAST_BACKUP_ITEMS, 0).coerceAtLeast(0),
            encrypted = prefs.getBoolean(KEY_LAST_BACKUP_ENCRYPTED, false)
        )
    }

    suspend fun createBackupToUri(
        uri: Uri,
        sections: Set<BackupSection>,
        passphrase: CharArray?
    ): Result<BackupSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val activeSections = sections.ifEmpty {
                error("Select at least one backup section.")
            }
            val envelope = buildEnvelope(activeSections)
            val validationErrors = AuraBackupValidator.validate(envelope)
            require(validationErrors.isEmpty()) { validationErrors.first() }
            val plainJson = AuraBackupCodec.encode(envelope)
            val encrypted = passphrase != null
            val payload = if (passphrase != null) {
                AuraBackupCrypto.encrypt(plainJson, passphrase)
            } else {
                plainJson
            }
            val bytes = payload.toByteArray(Charsets.UTF_8)
            val out = app.contentResolver.openOutputStream(uri, "wt")
                ?: app.contentResolver.openOutputStream(uri)
                ?: error("Unable to open destination file.")
            out.use { stream ->
                stream.write(bytes)
                stream.flush()
            }
            val summary = AuraBackupValidator.summarize(envelope, encrypted)
            val totalItems = summary.sectionCounts.values.sum()
            saveLastBackupMeta(envelope.createdAt, totalItems, encrypted)
            summary
        }
    }

    suspend fun inspectBackupUri(uri: Uri): BackupInspectResult = withContext(Dispatchers.IO) {
        val bytes = when (val read = readBoundedBytes(uri, AuraBackupCrypto.MAX_ENCRYPTED_BYTES)) {
            is ReadBytesResult.Success -> read.bytes
            is ReadBytesResult.Failure -> return@withContext BackupInspectResult.Failure(read.error)
        }
        val raw = String(bytes, Charsets.UTF_8)
        if (AuraBackupCrypto.isEncrypted(raw)) {
            return@withContext BackupInspectResult.Encrypted(raw)
        }
        if (bytes.size > AuraBackupCodec.MAX_BACKUP_BYTES) {
            return@withContext BackupInspectResult.Failure(
                BackupError.SizeLimitExceeded(AuraBackupCodec.MAX_BACKUP_BYTES.toLong())
            )
        }
        parsePlainEnvelope(raw, encrypted = false)
    }

    suspend fun decryptInspected(raw: String, passphrase: CharArray): BackupInspectResult =
        withContext(Dispatchers.IO) {
            when (val decrypted = AuraBackupCrypto.decrypt(raw, passphrase)) {
                is AuraBackupCrypto.DecryptResult.Success -> parsePlainEnvelope(decrypted.plaintext, encrypted = true)
                is AuraBackupCrypto.DecryptResult.Failure -> BackupInspectResult.Failure(decrypted.error)
            }
        }

    suspend fun restoreEnvelope(
        envelope: AuraBackupEnvelope,
        sections: Set<BackupSection>,
        mode: RestoreMode
    ): RestoreResult = withContext(Dispatchers.IO) {
        val targetSections = sections.intersect(envelope.includedSections)
        val restored = linkedSetOf<BackupSection>()
        val warnings = mutableListOf<String>()
        var itemsRestored = 0

        if (BackupSection.LIBRARY in targetSections) {
            envelope.library?.let { data ->
                itemsRestored += restoreLibrary(data, mode)
                restored.add(BackupSection.LIBRARY)
            }
        }
        if (BackupSection.PLAYLISTS in targetSections) {
            envelope.playlists?.let { data ->
                itemsRestored += restorePlaylists(data, mode)
                restored.add(BackupSection.PLAYLISTS)
            }
        }
        if (BackupSection.SMART_PLAYLISTS in targetSections) {
            envelope.smartPlaylistsJson?.let { raw ->
                val result = restoreSmartPlaylists(raw, mode, warnings)
                if (result != null) {
                    itemsRestored += result
                    restored.add(BackupSection.SMART_PLAYLISTS)
                }
            }
        }
        if (BackupSection.HISTORY_AND_COUNTS in targetSections) {
            envelope.history?.let { data ->
                itemsRestored += restoreHistory(data, mode)
                restored.add(BackupSection.HISTORY_AND_COUNTS)
            }
        }
        if (BackupSection.APPEARANCE in targetSections) {
            envelope.appearance?.let { data ->
                itemsRestored += restoreAppearance(data, mode, warnings)
                restored.add(BackupSection.APPEARANCE)
            }
        }
        if (BackupSection.AUDIO in targetSections) {
            envelope.audio?.let { data ->
                itemsRestored += restoreAudio(data, mode, warnings)
                restored.add(BackupSection.AUDIO)
            }
        }
        if (BackupSection.LYRICS_SYNC in targetSections) {
            envelope.lyricsSyncJson?.let { raw ->
                val result = restoreLyricsSync(raw, mode, warnings)
                if (result != null) {
                    itemsRestored += result
                    restored.add(BackupSection.LYRICS_SYNC)
                }
            }
        }
        if (BackupSection.IMPORTED_LYRICS in targetSections) {
            envelope.importedLyrics?.let { items ->
                itemsRestored += restoreImportedLyrics(items, mode, warnings)
                restored.add(BackupSection.IMPORTED_LYRICS)
            }
        }
        if (BackupSection.LOCAL_TAGS in targetSections) {
            envelope.localTags?.let { items ->
                itemsRestored += restoreLocalTags(items, mode, warnings)
                restored.add(BackupSection.LOCAL_TAGS)
            }
        }
        if (BackupSection.APP_SETTINGS in targetSections) {
            envelope.appSettings?.let { data ->
                itemsRestored += restoreAppSettings(data, mode)
                restored.add(BackupSection.APP_SETTINGS)
            }
        }

        RestoreResult(
            restoredSections = restored,
            itemsRestored = itemsRestored,
            warnings = warnings
        )
    }

    fun listExportablePlaylists(): List<String> =
        AppleMusicLibraryStore.loadPairs(app, KEY_LIBRARY_PLAYLISTS)
            .map { it.first }
            .filter { it.isNotBlank() }
            .distinct()

    suspend fun exportPlaylistM3u8(uri: Uri, playlistName: String): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val songs = AppleMusicLibraryStore.loadSongs(app, "$PLAYLIST_PREFIX$playlistName")
                val entries = songs.map { song ->
                    M3uEntry(
                        title = song.title,
                        artist = song.artist,
                        durationSeconds = song.durationSeconds,
                        pathOrUri = if (song.source == AudioSource.LOCAL) song.streamUrl.ifBlank { song.id } else song.id,
                        album = song.album
                    )
                }
                val encoded = M3uPlaylistCodec.encode(playlistName, entries)
                val out = app.contentResolver.openOutputStream(uri, "wt")
                    ?: app.contentResolver.openOutputStream(uri)
                    ?: error("Unable to open destination file.")
                out.use { stream ->
                    stream.write(encoded.toByteArray(Charsets.UTF_8))
                    stream.flush()
                }
                entries.count { it.pathOrUri.isNotBlank() }
            }
        }

    suspend fun importPlaylistM3u8(
        uri: Uri,
        localSongs: List<Song>,
        fallbackName: String = "Imported Playlist"
    ): Result<M3uImportResult> = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = when (val read = readBoundedBytes(uri, MAX_M3U_BYTES)) {
                is ReadBytesResult.Success -> read.bytes
                is ReadBytesResult.Failure -> error(read.error.message)
            }
            val raw = String(bytes, Charsets.UTF_8)
            val (decodedName, entries) = M3uPlaylistCodec.decode(raw)
            require(entries.isNotEmpty()) { "Playlist file contains no tracks." }

            val byUri = HashMap<String, Song>(localSongs.size)
            val byPath = HashMap<String, Song>(localSongs.size)
            val byId = HashMap<Long, Song>(localSongs.size)
            localSongs.forEach { song ->
                if (song.uri.isNotBlank()) byUri[song.uri] = song
                if (song.filePath.isNotBlank()) byPath[song.filePath] = song
                byId[song.id] = song
            }
            val index = PlaylistImportIndex(localSongs)
            val matched = linkedMapOf<Long, Song>()

            entries.forEach { entry ->
                val direct = byUri[entry.pathOrUri] ?: byPath[entry.pathOrUri]
                val resolved = direct ?: index.match(entry.title, entry.artist, -1L)?.let { byId[it] }
                if (resolved != null) {
                    matched.putIfAbsent(resolved.id, resolved)
                }
            }
            check(matched.isNotEmpty()) { "No matching tracks from this playlist were found on your device." }

            val existingPairs = AppleMusicLibraryStore.loadPairs(app, KEY_LIBRARY_PLAYLISTS)
            val baseName = decodedName?.trim().takeUnless { it.isNullOrBlank() }
                ?: queryDisplayName(uri)?.substringBeforeLast('.')?.trim().takeUnless { it.isNullOrBlank() }
                ?: fallbackName
            val finalName = uniquePlaylistName(baseName, existingPairs.map { it.first }.toSet())
            val converted = matched.values.map { it.toLocalOnlineSong() }
            val json = converted.joinToString(",", "[", "]", transform = ::encodeLibrarySong)
            val updatedPairs = existingPairs + (finalName to "${converted.size} songs")

            val prefs = app.getSharedPreferences(PREFS_LIBRARY, Context.MODE_PRIVATE)
            val key = "$PLAYLIST_PREFIX$finalName"
            val editor = prefs.edit()
            clearPlaylistPartKeysForKey(prefs, editor, key)
            editor.putString(key, json)
            editor.putString(KEY_LIBRARY_PLAYLISTS, encodePairsJson(updatedPairs))
            check(editor.commit()) { "Failed to save imported playlist." }

            M3uImportResult(
                playlistName = finalName,
                matchedCount = converted.size,
                totalEntries = entries.size
            )
        }
    }

    private fun parsePlainEnvelope(raw: String, encrypted: Boolean): BackupInspectResult {
        return when (val decoded = AuraBackupCodec.decode(raw)) {
            is AuraBackupCodec.DecodeResult.Success -> {
                val errors = AuraBackupValidator.validate(decoded.envelope)
                if (errors.isNotEmpty()) {
                    BackupInspectResult.Failure(BackupError.InvalidFormat(errors.first()))
                } else {
                    BackupInspectResult.Plain(
                        envelope = decoded.envelope,
                        summary = AuraBackupValidator.summarize(decoded.envelope, encrypted)
                    )
                }
            }
            is AuraBackupCodec.DecodeResult.Failure -> BackupInspectResult.Failure(decoded.error)
        }
    }

    private suspend fun buildEnvelope(sections: Set<BackupSection>): AuraBackupEnvelope {
        val libraryPrefs = app.getSharedPreferences(PREFS_LIBRARY, Context.MODE_PRIVATE)

        val libraryData = if (BackupSection.LIBRARY in sections) {
            BackupLibraryData(
                likedSongs = AppleMusicLibraryStore.loadSongs(app, KEY_LIKED_SONGS).map { it.toBackupSong() },
                librarySongs = AppleMusicLibraryStore.loadSongs(app, KEY_LIBRARY_SONGS).map { it.toBackupSong() },
                albums = AppleMusicLibraryStore.loadPairs(app, KEY_LIBRARY_ALBUMS),
                artists = AppleMusicLibraryStore.loadPairs(app, KEY_LIBRARY_ARTISTS),
                localOnlyMode = if (libraryPrefs.contains(KEY_LOCAL_ONLY)) {
                    libraryPrefs.getBoolean(KEY_LOCAL_ONLY, false)
                } else null,
                allowedLocalFolders = libraryPrefs.getStringSet(KEY_ALLOWED_LOCAL_FOLDERS, null)?.toSet()
            )
        } else null

        val playlistsData = if (BackupSection.PLAYLISTS in sections) {
            readPlaylistsData(libraryPrefs)
        } else null

        val smartPlaylistsJson = if (BackupSection.SMART_PLAYLISTS in sections) {
            val raw = libraryPrefs.getString(KEY_SMART_RULES, null)
            if (!raw.isNullOrBlank()) {
                runCatching { decodeSmartPlaylists(raw); raw }.getOrNull() ?: "[]"
            } else "[]"
        } else null

        val historyData = if (BackupSection.HISTORY_AND_COUNTS in sections) {
            val recentSongs = AppleMusicLibraryStore.loadSongs(app, KEY_RECENT_SONGS).take(MAX_HISTORY_SONGS)
            val ids = recentSongs.mapTo(hashSetOf()) { it.id }
            val timestamps = AppleMusicLibraryStore.loadRecentTimestamps(app).filterKeys { it in ids }
            val rawListens = libraryPrefs.getString(KEY_RECENT_LISTENS, null) ?: "{}"
            val listenDetails = decodeListens(rawListens, ids).mapValues { (_, d) ->
                BackupListenDetail(d.elapsedMs, d.outcome.name)
            }
            val countsPrefs = app.getSharedPreferences(PREFS_PLAY_COUNTS, Context.MODE_PRIVATE)
            val playCounts = buildMap {
                countsPrefs.all.forEach { (id, value) ->
                    if (id.isNotBlank() && value is Int && value >= 0) put(id, value)
                }
            }
            BackupHistoryData(
                recentSongs = recentSongs.map { it.toBackupSong() },
                timestamps = timestamps,
                listenDetails = listenDetails,
                playCounts = playCounts
            )
        } else null

        val appearanceData = if (BackupSection.APPEARANCE in sections) {
            val libAppearance = buildMap {
                APPEARANCE_LIBRARY_KEYS.forEach { key ->
                    if (libraryPrefs.contains(key)) {
                        toTypedPrefValue(libraryPrefs.all[key])?.let { put(key, it) }
                    }
                }
            }
            val themePrefs = readTypedSharedPrefs(app.getSharedPreferences(PREFS_THEME_ENGINE, Context.MODE_PRIVATE))
            val studioPrefs = readTypedSharedPrefs(app.getSharedPreferences(PREFS_PLAYER_STUDIO, Context.MODE_PRIVATE))
            BackupAppearanceData(
                libraryPrefs = libAppearance,
                themeEnginePrefs = themePrefs,
                playerStudioPrefs = studioPrefs
            )
        } else null

        val audioData = if (BackupSection.AUDIO in sections) {
            val bitrate = if (libraryPrefs.contains(KEY_AUDIO_QUALITY_BITRATE)) {
                libraryPrefs.getString(KEY_AUDIO_QUALITY_BITRATE, null)
            } else null
            val playbackPrefs = readTypedSharedPrefs(app.getSharedPreferences(PREFS_PLAYBACK_OPTIONS, Context.MODE_PRIVATE))
            val downloadPrefs = readTypedSharedPrefs(
                app.getSharedPreferences(PREFS_DOWNLOAD_STORAGE, Context.MODE_PRIVATE),
                allowedKeys = AuraBackupCodec.ALLOWED_DOWNLOAD_KEYS
            )
            BackupAudioData(
                audioQualityBitrate = bitrate,
                playbackOptions = playbackPrefs,
                downloadSettings = downloadPrefs
            )
        } else null

        val lyricsSyncJson = if (BackupSection.LYRICS_SYNC in sections) {
            val raw = app.getSharedPreferences(PREFS_LYRICS_SYNC, Context.MODE_PRIVATE)
                .getString(KEY_LYRICS_OFFSETS, null)
            if (raw.isNullOrBlank()) "{}" else LyricsOffsets.encode(LyricsOffsets.decode(raw))
        } else null

        val importedLyrics = if (BackupSection.IMPORTED_LYRICS in sections) {
            readImportedLyricsFiles()
        } else null

        val localTags = if (BackupSection.LOCAL_TAGS in sections) {
            readLocalTagFiles()
        } else null

        val appSettingsData = if (BackupSection.APP_SETTINGS in sections) {
            val displayPrefs = readTypedSharedPrefs(
                app.getSharedPreferences(PREFS_LIBRARY_DISPLAY, Context.MODE_PRIVATE),
                allowedKeys = setOf("pins", "hidden")
            )
            val dataStorePrefs = readDataStoreSnapshot()
            BackupAppSettingsData(
                libraryDisplayPrefs = displayPrefs,
                dataStorePrefs = dataStorePrefs
            )
        } else null

        return AuraBackupEnvelope(
            schemaVersion = AuraBackupCodec.SCHEMA_VERSION,
            createdAt = System.currentTimeMillis(),
            appVersion = BuildConfig.VERSION_NAME,
            includedSections = sections,
            library = libraryData,
            playlists = playlistsData,
            smartPlaylistsJson = smartPlaylistsJson,
            history = historyData,
            appearance = appearanceData,
            audio = audioData,
            lyricsSyncJson = lyricsSyncJson,
            importedLyrics = importedLyrics,
            localTags = localTags,
            appSettings = appSettingsData
        )
    }

    private fun readPlaylistsData(prefs: SharedPreferences): BackupPlaylistsData {
        val pairs = AppleMusicLibraryStore.loadPairs(app, KEY_LIBRARY_PLAYLISTS)
        val importedIdsObj = runCatching {
            val raw = prefs.getString(KEY_IMPORTED_IDS, null)
            if (raw.isNullOrBlank()) JSONObject() else JSONObject(raw)
        }.getOrDefault(JSONObject())
        val playlistNames = linkedSetOf<String>()
        pairs.forEach { (name, _) -> if (name.isNotBlank()) playlistNames.add(name) }
        prefs.all.keys.forEach { key ->
            if (key.startsWith(PLAYLIST_PREFIX)) {
                val name = key.removePrefix(PLAYLIST_PREFIX)
                if (name.isNotBlank()) playlistNames.add(name)
            }
        }
        val playlists = playlistNames.take(AuraBackupCodec.MAX_PLAYLIST_COUNT).mapNotNull { name ->
            val songs = readPlaylistSongsSafely(prefs, name) ?: return@mapNotNull null
            val browseId = importedIdsObj.optString(name.trim().lowercase(), "").takeIf { it.isNotBlank() }
            BackupPlaylist(
                name = name,
                songs = songs.map { it.toBackupSong() },
                browseId = browseId
            )
        }
        return BackupPlaylistsData(pairs = pairs, playlists = playlists)
    }

    private fun readPlaylistSongsSafely(prefs: SharedPreferences, name: String): List<OnlineSong>? {
        val key = "$PLAYLIST_PREFIX$name"
        return runCatching {
            val parts = prefs.getInt(playlistPartKey(key, 0), 0)
            val first = prefs.getString(key, null) ?: if (parts == 0) return emptyList() else return null
            val raw = readPlaylistParts(first, parts) { idx ->
                prefs.getString(playlistPartKey(key, idx), null)
            }
            decodeOnlineSongsJson(raw)
        }.getOrNull()
    }

    private fun restoreLibrary(data: BackupLibraryData, mode: RestoreMode): Int {
        val prefs = app.getSharedPreferences(PREFS_LIBRARY, Context.MODE_PRIVATE)
        val existingLiked = if (mode == RestoreMode.MERGE) {
            AppleMusicLibraryStore.loadSongs(app, KEY_LIKED_SONGS).map { it.toBackupSong() }
        } else emptyList()
        val existingLibrary = if (mode == RestoreMode.MERGE) {
            AppleMusicLibraryStore.loadSongs(app, KEY_LIBRARY_SONGS).map { it.toBackupSong() }
        } else emptyList()
        val existingAlbums = if (mode == RestoreMode.MERGE) {
            AppleMusicLibraryStore.loadPairs(app, KEY_LIBRARY_ALBUMS)
        } else emptyList()
        val existingArtists = if (mode == RestoreMode.MERGE) {
            AppleMusicLibraryStore.loadPairs(app, KEY_LIBRARY_ARTISTS)
        } else emptyList()

        val liked = AuraBackupValidator.mergeSongLists(existingLiked, data.likedSongs, mode)
        val library = AuraBackupValidator.mergeSongLists(existingLibrary, data.librarySongs, mode)
        val albums = AuraBackupValidator.mergePairLists(existingAlbums, data.albums, mode)
        val artists = AuraBackupValidator.mergePairLists(existingArtists, data.artists, mode)

        val editor = prefs.edit()
            .putString(KEY_LIKED_SONGS, encodeBackupSongsJson(liked))
            .putString(KEY_LIBRARY_SONGS, encodeBackupSongsJson(library))
            .putString(KEY_LIBRARY_ALBUMS, encodePairsJson(albums))
            .putString(KEY_LIBRARY_ARTISTS, encodePairsJson(artists))

        var count = liked.size + library.size + albums.size + artists.size
        data.localOnlyMode?.let { incomingLocalOnly ->
            if (mode == RestoreMode.REPLACE || !prefs.contains(KEY_LOCAL_ONLY)) {
                editor.putBoolean(KEY_LOCAL_ONLY, incomingLocalOnly)
                count++
            }
        }
        data.allowedLocalFolders?.let { incomingFolders ->
            val existingFolders = if (mode == RestoreMode.MERGE) {
                prefs.getStringSet(KEY_ALLOWED_LOCAL_FOLDERS, emptySet()).orEmpty().toSet()
            } else emptySet()
            val mergedFolders = AuraBackupValidator.mergeStringSets(existingFolders, incomingFolders, mode)
            editor.putStringSet(KEY_ALLOWED_LOCAL_FOLDERS, mergedFolders)
            count += mergedFolders.size
        }
        editor.commit()
        return count
    }

    private fun restorePlaylists(data: BackupPlaylistsData, mode: RestoreMode): Int {
        val prefs = app.getSharedPreferences(PREFS_LIBRARY, Context.MODE_PRIVATE)
        val existingPairs = if (mode == RestoreMode.MERGE) {
            AppleMusicLibraryStore.loadPairs(app, KEY_LIBRARY_PLAYLISTS)
        } else emptyList()
        val existingImported = if (mode == RestoreMode.MERGE) {
            runCatching {
                val raw = prefs.getString(KEY_IMPORTED_IDS, null)
                if (raw.isNullOrBlank()) JSONObject() else JSONObject(raw)
            }.getOrDefault(JSONObject())
        } else JSONObject()

        val mergedPlaylists = linkedMapOf<String, BackupPlaylist>()
        val unreadableExistingNames = hashSetOf<String>()
        if (mode == RestoreMode.MERGE) {
            prefs.all.keys.forEach { key ->
                if (key.startsWith(PLAYLIST_PREFIX)) {
                    val name = key.removePrefix(PLAYLIST_PREFIX)
                    val loaded = readPlaylistSongsSafely(prefs, name)
                    if (loaded == null) {
                        unreadableExistingNames.add(name)
                        return@forEach
                    }
                    val songs = loaded.map { it.toBackupSong() }
                    val browseId = existingImported.optString(name.trim().lowercase(java.util.Locale.ROOT), "").takeIf { it.isNotBlank() }
                    mergedPlaylists[name] = BackupPlaylist(name, songs, browseId)
                }
            }
        }

        data.playlists.forEach { incoming ->
            if (incoming.name.isBlank()) return@forEach
            if (mode == RestoreMode.MERGE && incoming.name in unreadableExistingNames) return@forEach
            val existing = mergedPlaylists[incoming.name]
            if (existing != null && mode == RestoreMode.MERGE) {
                mergedPlaylists[incoming.name] = BackupPlaylist(
                    name = incoming.name,
                    songs = AuraBackupValidator.mergeSongLists(existing.songs, incoming.songs, RestoreMode.MERGE),
                    browseId = existing.browseId ?: incoming.browseId
                )
            } else {
                mergedPlaylists[incoming.name] = incoming.copy(
                    songs = AuraBackupValidator.mergeSongLists(emptyList(), incoming.songs, RestoreMode.REPLACE)
                )
            }
        }

        val mergedPairs = AuraBackupValidator.mergePairLists(existingPairs, data.pairs, mode)
        val importedObj = JSONObject()
        if (mode == RestoreMode.MERGE) {
            existingImported.keys().forEach { k ->
                val v = existingImported.optString(k, "")
                if (v.isNotBlank()) importedObj.put(k, v)
            }
        }
        mergedPlaylists.values.forEach { playlist ->
            val key = playlist.name.trim().lowercase(java.util.Locale.ROOT)
            if (!playlist.browseId.isNullOrBlank() && (mode == RestoreMode.REPLACE || !importedObj.has(key))) {
                importedObj.put(key, playlist.browseId)
            }
        }

        val editor = prefs.edit()
        val protectedPartSuffixes = unreadableExistingNames.mapTo(hashSetOf()) { "$PLAYLIST_PREFIX$it" }
        prefs.all.keys.forEach { key ->
            if (key.startsWith("import_part_")) {
                val matchesProtected = protectedPartSuffixes.any { suffix -> key.endsWith("_$suffix") }
                if (!matchesProtected) editor.remove(key)
            }
            if (mode == RestoreMode.REPLACE && key.startsWith(PLAYLIST_PREFIX)) editor.remove(key)
        }
        if (mode == RestoreMode.REPLACE) {
            editor.remove(KEY_IMPORTED_IDS)
        }
        editor.putString(KEY_LIBRARY_PLAYLISTS, encodePairsJson(mergedPairs))
        mergedPlaylists.values.forEach { playlist ->
            editor.putString("$PLAYLIST_PREFIX${playlist.name}", encodeBackupSongsJson(playlist.songs))
        }
        if (importedObj.length() > 0) {
            editor.putString(KEY_IMPORTED_IDS, importedObj.toString())
        }
        editor.commit()
        return mergedPlaylists.size
    }

    private fun restoreSmartPlaylists(
        incomingRaw: String,
        mode: RestoreMode,
        warnings: MutableList<String>
    ): Int? {
        val validIncoming = runCatching { decodeSmartPlaylists(incomingRaw) }.getOrNull()
        if (validIncoming == null) {
            warnings.add("Smart playlists data was malformed and skipped.")
            return null
        }
        val prefs = app.getSharedPreferences(PREFS_LIBRARY, Context.MODE_PRIVATE)
        val existingRaw = prefs.getString(KEY_SMART_RULES, null) ?: "[]"
        val safeExisting = runCatching { decodeSmartPlaylists(existingRaw); existingRaw }.getOrDefault("[]")
        val mergedJson = AuraBackupValidator.mergeSmartPlaylists(safeExisting, incomingRaw, mode)
        val validatedMerged = runCatching { decodeSmartPlaylists(mergedJson) }.getOrNull()
        if (validatedMerged == null) {
            warnings.add("Merged smart playlists failed validation and were skipped.")
            return null
        }
        prefs.edit().putString(KEY_SMART_RULES, mergedJson).commit()
        return validatedMerged.size
    }

    private fun restoreHistory(data: BackupHistoryData, mode: RestoreMode): Int {
        val prefs = app.getSharedPreferences(PREFS_LIBRARY, Context.MODE_PRIVATE)
        val countsPrefs = app.getSharedPreferences(PREFS_PLAY_COUNTS, Context.MODE_PRIVATE)

        val existingSongs = if (mode == RestoreMode.MERGE) {
            AppleMusicLibraryStore.loadSongs(app, KEY_RECENT_SONGS).map { it.toBackupSong() }
        } else emptyList()
        val existingTimestamps = if (mode == RestoreMode.MERGE) {
            AppleMusicLibraryStore.loadRecentTimestamps(app)
        } else emptyMap()
        val existingDetails = if (mode == RestoreMode.MERGE) {
            val raw = prefs.getString(KEY_RECENT_LISTENS, null) ?: "{}"
            decodeListens(raw, existingSongs.mapTo(hashSetOf()) { it.id })
        } else emptyMap()
        val existingCounts = if (mode == RestoreMode.MERGE) {
            buildMap {
                countsPrefs.all.forEach { (id, v) -> if (v is Int && v >= 0) put(id, v) }
            }
        } else emptyMap()

        val mergedSongs = AuraBackupValidator.mergeSongLists(existingSongs, data.recentSongs, mode)
            .take(MAX_HISTORY_SONGS)
        val keptIds = mergedSongs.mapTo(hashSetOf()) { it.id }
        val mergedTimestamps = AuraBackupValidator.mergeTimestamps(existingTimestamps, data.timestamps, mode)
            .filterKeys { it in keptIds }
        val incomingDetails = buildMap<String, ListenDetail> {
            data.listenDetails.forEach { (id, detail) ->
                if (id !in keptIds || detail.ms < 0L) return@forEach
                val outcome = ListenOutcome.entries.firstOrNull { it.name == detail.outcome } ?: return@forEach
                put(id, ListenDetail(detail.ms, outcome))
            }
        }
        val mergedDetails = AuraBackupValidator.mergeStringMaps(existingDetails, incomingDetails, mode)
            .filterKeys { it in keptIds }
        val mergedCounts = AuraBackupValidator.mergePlayCounts(existingCounts, data.playCounts, mode)

        val tsObj = JSONObject().apply {
            mergedTimestamps.forEach { (id, ts) -> if (ts > 0L) put(id, ts) }
        }
        prefs.edit()
            .putString(KEY_RECENT_SONGS, encodeBackupSongsJson(mergedSongs))
            .putString(KEY_RECENT_LISTENS, encodeListens(mergedDetails))
            .putString(KEY_RECENT_TIMESTAMPS, tsObj.toString())
            .commit()

        val countsEditor = countsPrefs.edit()
        if (mode == RestoreMode.REPLACE) countsEditor.clear()
        mergedCounts.forEach { (id, count) -> countsEditor.putInt(id, count) }
        countsEditor.commit()

        return mergedSongs.size + mergedCounts.size
    }

    private fun restoreAppearance(
        data: BackupAppearanceData,
        mode: RestoreMode,
        warnings: MutableList<String>
    ): Int {
        var count = 0
        val libraryPrefs = app.getSharedPreferences(PREFS_LIBRARY, Context.MODE_PRIVATE)
        val libEditor = libraryPrefs.edit()
        val allowedLibIncoming = data.libraryPrefs.filterKeys { it in APPEARANCE_LIBRARY_KEYS }
        if (mode == RestoreMode.REPLACE) {
            APPEARANCE_LIBRARY_KEYS.forEach { libEditor.remove(it) }
        }
        allowedLibIncoming.forEach { (key, value) ->
            if (mode == RestoreMode.REPLACE || !libraryPrefs.contains(key)) {
                writeTypedPref(libEditor, key, value)
                count++
            }
        }
        libEditor.commit()

        val sanitizedThemeIncoming = sanitizeThemePrefs(data.themeEnginePrefs, warnings)
        val themePrefs = app.getSharedPreferences(PREFS_THEME_ENGINE, Context.MODE_PRIVATE)
        val themeEditor = themePrefs.edit()
        if (mode == RestoreMode.REPLACE) {
            themePrefs.all.keys.forEach { key ->
                if (!AuraBackupCodec.isForbiddenKey(key)) themeEditor.remove(key)
            }
        }
        sanitizedThemeIncoming.forEach { (key, value) ->
            if (mode == RestoreMode.REPLACE || !themePrefs.contains(key)) {
                writeTypedPref(themeEditor, key, value)
                count++
            }
        }
        themeEditor.commit()

        val restoredPreset = themePrefs.all[KEY_THEME_PRESET] as? String
        val restoredSkinKey = when {
            !restoredPreset.isNullOrBlank() -> ThemePreset.fromKey(restoredPreset).legacySkin.key
            else -> libraryPrefs.all[KEY_APP_SKIN] as? String
        }
        if (!restoredSkinKey.isNullOrBlank()) {
            app.getSharedPreferences(PREFS_LEGACY_UI, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_APP_SKIN, restoredSkinKey)
                .commit()
            if (!restoredPreset.isNullOrBlank()) {
                libraryPrefs.edit().putString(KEY_APP_SKIN, restoredSkinKey).commit()
            }
        }

        val studioPrefs = app.getSharedPreferences(PREFS_PLAYER_STUDIO, Context.MODE_PRIVATE)
        val studioEditor = studioPrefs.edit()
        if (mode == RestoreMode.REPLACE) {
            studioPrefs.all.keys.forEach { key ->
                if (!AuraBackupCodec.isForbiddenKey(key)) studioEditor.remove(key)
            }
        }
        data.playerStudioPrefs.forEach { (key, value) ->
            if (AuraBackupCodec.isForbiddenKey(key)) return@forEach
            if (mode == RestoreMode.REPLACE || !studioPrefs.contains(key)) {
                writeTypedPref(studioEditor, key, value)
                count++
            }
        }
        studioEditor.commit()
        return count
    }

    private fun sanitizeThemePrefs(
        incoming: Map<String, TypedPrefValue>,
        warnings: MutableList<String>
    ): Map<String, TypedPrefValue> = buildMap {
        incoming.forEach { (key, value) ->
            if (AuraBackupCodec.isForbiddenKey(key)) return@forEach
            when (key) {
                KEY_CUSTOM_COLORS -> {
                    val raw = (value as? TypedPrefValue.StringValue)?.value
                    val validObj = raw?.let { runCatching { JSONObject(it) }.getOrNull() }
                    if (validObj == null || validObj.optJSONObject("colors") == null) {
                        warnings.add("Custom color palettes were malformed and skipped.")
                    } else {
                        put(key, TypedPrefValue.StringValue(PaletteLibrary.decode(raw).encode()))
                    }
                }
                KEY_NAV_STUDIO -> {
                    val raw = (value as? TypedPrefValue.StringValue)?.value
                    val validObj = raw?.let { runCatching { JSONObject(it) }.getOrNull() }
                    if (validObj == null || !validObj.has("style")) {
                        warnings.add("Navigation Studio settings were malformed and skipped.")
                    } else {
                        put(key, TypedPrefValue.StringValue(NavigationStudioSettings.decode(raw).encode()))
                    }
                }
                else -> put(key, value)
            }
        }
    }

    private fun restoreAudio(
        data: BackupAudioData,
        mode: RestoreMode,
        warnings: MutableList<String>
    ): Int {
        var count = 0
        val libraryPrefs = app.getSharedPreferences(PREFS_LIBRARY, Context.MODE_PRIVATE)
        data.audioQualityBitrate?.let { bitrate ->
            if (mode == RestoreMode.REPLACE || !libraryPrefs.contains(KEY_AUDIO_QUALITY_BITRATE)) {
                libraryPrefs.edit().putString(KEY_AUDIO_QUALITY_BITRATE, bitrate).commit()
                count++
            }
        }

        val playbackPrefs = app.getSharedPreferences(PREFS_PLAYBACK_OPTIONS, Context.MODE_PRIVATE)
        val playbackEditor = playbackPrefs.edit()
        if (mode == RestoreMode.REPLACE) {
            playbackPrefs.all.keys.forEach { key ->
                if (!AuraBackupCodec.isForbiddenKey(key)) playbackEditor.remove(key)
            }
        }
        data.playbackOptions.forEach { (key, value) ->
            if (AuraBackupCodec.isForbiddenKey(key)) return@forEach
            if (key == AUDIO_PRO_KEY) {
                val raw = (value as? TypedPrefValue.StringValue)?.value
                if (raw == null || decodeAudioPro(raw) == null) {
                    warnings.add("Audio Pro DSP settings were malformed and skipped.")
                    return@forEach
                }
            }
            if (mode == RestoreMode.REPLACE || !playbackPrefs.contains(key)) {
                writeTypedPref(playbackEditor, key, value)
                count++
            }
        }
        playbackEditor.commit()

        val downloadPrefs = app.getSharedPreferences(PREFS_DOWNLOAD_STORAGE, Context.MODE_PRIVATE)
        val downloadEditor = downloadPrefs.edit()
        if (mode == RestoreMode.REPLACE) {
            AuraBackupCodec.ALLOWED_DOWNLOAD_KEYS.forEach { downloadEditor.remove(it) }
        }
        data.downloadSettings.forEach { (key, value) ->
            if (key !in AuraBackupCodec.ALLOWED_DOWNLOAD_KEYS) return@forEach
            if (mode == RestoreMode.REPLACE || !downloadPrefs.contains(key)) {
                writeTypedPref(downloadEditor, key, value)
                count++
            }
        }
        downloadEditor.commit()
        return count
    }

    private fun restoreLyricsSync(
        incomingRaw: String,
        mode: RestoreMode,
        warnings: MutableList<String>
    ): Int? {
        val parsedObj = runCatching { JSONObject(incomingRaw) }.getOrNull()
        if (parsedObj == null) {
            warnings.add("Lyrics sync offsets were malformed and skipped.")
            return null
        }
        val incomingMap = LyricsOffsets.decode(incomingRaw)
        val prefs = app.getSharedPreferences(PREFS_LYRICS_SYNC, Context.MODE_PRIVATE)
        val existingMap = if (mode == RestoreMode.MERGE) {
            LyricsOffsets.decode(prefs.getString(KEY_LYRICS_OFFSETS, null))
        } else LinkedHashMap()
        val merged = AuraBackupValidator.mergeStringMaps(existingMap, incomingMap, mode)
        val encoded = LyricsOffsets.encode(merged)
        val editor = prefs.edit()
        if (merged.isEmpty()) editor.remove(KEY_LYRICS_OFFSETS) else editor.putString(KEY_LYRICS_OFFSETS, encoded)
        editor.commit()
        return LyricsOffsets.decode(encoded).size
    }

    private fun readImportedLyricsFiles(): List<BackupImportedLyric> {
        val dir = File(app.filesDir, DIR_IMPORTED_LYRICS)
        if (!dir.isDirectory) return emptyList()
        val canonicalDir = dir.canonicalPath + File.separator
        val files = dir.listFiles()?.filter { it.isFile && AuraBackupCodec.isValidLyricFileName(it.name) }.orEmpty()
        return files.take(AuraBackupCodec.MAX_IMPORTED_LYRICS_COUNT).mapNotNull { file ->
            if (!file.canonicalPath.startsWith(canonicalDir)) return@mapNotNull null
            if (file.length() !in 1L..AuraBackupCodec.MAX_SINGLE_LYRIC_BYTES.toLong()) return@mapNotNull null
            val content = runCatching { file.readText(Charsets.UTF_8) }.getOrNull() ?: return@mapNotNull null
            if (runCatching { JSONObject(content) }.isFailure) return@mapNotNull null
            BackupImportedLyric(file.name, content)
        }
    }

    private fun restoreImportedLyrics(
        items: List<BackupImportedLyric>,
        mode: RestoreMode,
        warnings: MutableList<String>
    ): Int {
        val dir = File(app.filesDir, DIR_IMPORTED_LYRICS)
        if (!dir.isDirectory && !dir.mkdirs()) {
            warnings.add("Unable to create imported lyrics directory.")
            return 0
        }
        val canonicalDir = dir.canonicalPath + File.separator
        val writtenNames = hashSetOf<String>()
        var count = 0
        items.take(AuraBackupCodec.MAX_IMPORTED_LYRICS_COUNT).forEach { entry ->
            if (!AuraBackupCodec.isValidLyricFileName(entry.fileName)) {
                warnings.add("Skipped invalid imported lyric entry.")
                return@forEach
            }
            val target = File(dir, entry.fileName)
            if (!target.canonicalPath.startsWith(canonicalDir)) {
                warnings.add("Skipped unsafe imported lyric path.")
                return@forEach
            }
            if (mode == RestoreMode.MERGE && target.exists()) {
                writtenNames.add(entry.fileName)
                return@forEach
            }
            val bytes = entry.contentJson.toByteArray(Charsets.UTF_8)
            if (bytes.size !in 1..AuraBackupCodec.MAX_SINGLE_LYRIC_BYTES || runCatching { JSONObject(entry.contentJson) }.isFailure) {
                warnings.add("Skipped malformed imported lyric '${entry.fileName}'.")
                return@forEach
            }
            if (writeAtomicBytes(target, bytes)) {
                writtenNames.add(entry.fileName)
                count++
            }
        }
        if (mode == RestoreMode.REPLACE) {
            dir.listFiles()?.forEach { file ->
                if (file.isFile && AuraBackupCodec.isValidLyricFileName(file.name) && file.name !in writtenNames) {
                    if (file.canonicalPath.startsWith(canonicalDir)) {
                        runCatching { file.delete() }
                    }
                }
            }
        }
        return count
    }

    private fun readLocalTagFiles(): List<BackupLocalTag> {
        val dir = File(app.noBackupFilesDir, DIR_LOCAL_TAGS)
        if (!dir.isDirectory) return emptyList()
        val canonicalDir = dir.canonicalPath + File.separator
        val files = dir.listFiles()?.filter { it.isFile && AuraBackupCodec.isValidTagFileName(it.name) }.orEmpty()
        return files.take(AuraBackupCodec.MAX_LOCAL_TAGS_COUNT).mapNotNull { file ->
            if (!file.canonicalPath.startsWith(canonicalDir)) return@mapNotNull null
            if (file.length() !in 1L..AuraBackupCodec.MAX_TAG_JSON_BYTES.toLong()) return@mapNotNull null
            val content = runCatching { file.readText(Charsets.UTF_8) }.getOrNull() ?: return@mapNotNull null
            val json = runCatching { JSONObject(content) }.getOrNull() ?: return@mapNotNull null
            val coverName = json.optString("cover", "").takeIf { AuraBackupCodec.isValidCoverFileName(it) }
            var coverBase64: String? = null
            var validCoverName: String? = null
            if (coverName != null) {
                val coverFile = File(dir, coverName)
                if (coverFile.isFile && coverFile.canonicalPath.startsWith(canonicalDir) &&
                    coverFile.length() in 1L..AuraBackupCodec.MAX_COVER_BYTES.toLong()
                ) {
                    val coverBytes = runCatching { coverFile.readBytes() }.getOrNull()
                    if (coverBytes != null && coverBytes.size in 1..AuraBackupCodec.MAX_COVER_BYTES) {
                        validCoverName = coverName
                        coverBase64 = Base64.getEncoder().encodeToString(coverBytes)
                    }
                }
            }
            BackupLocalTag(file.name, content, validCoverName, coverBase64)
        }
    }

    private fun restoreLocalTags(
        items: List<BackupLocalTag>,
        mode: RestoreMode,
        warnings: MutableList<String>
    ): Int {
        val dir = File(app.noBackupFilesDir, DIR_LOCAL_TAGS)
        if (!dir.isDirectory && !dir.mkdirs()) {
            warnings.add("Unable to create local tags directory.")
            return 0
        }
        val canonicalDir = dir.canonicalPath + File.separator
        val keptTagNames = hashSetOf<String>()
        val keptCoverNames = hashSetOf<String>()
        var count = 0

        items.take(AuraBackupCodec.MAX_LOCAL_TAGS_COUNT).forEach { tag ->
            if (!AuraBackupCodec.isValidTagFileName(tag.fileName)) {
                warnings.add("Skipped invalid local tag filename.")
                return@forEach
            }
            val target = File(dir, tag.fileName)
            if (!target.canonicalPath.startsWith(canonicalDir)) {
                warnings.add("Skipped unsafe local tag path.")
                return@forEach
            }
            if (mode == RestoreMode.MERGE && target.exists()) {
                keptTagNames.add(tag.fileName)
                runCatching { JSONObject(target.readText(Charsets.UTF_8)).optString("cover", "") }.getOrNull()
                    ?.takeIf { AuraBackupCodec.isValidCoverFileName(it) }
                    ?.let(keptCoverNames::add)
                return@forEach
            }
            val tagBytes = tag.contentJson.toByteArray(Charsets.UTF_8)
            if (tagBytes.size !in 1..AuraBackupCodec.MAX_TAG_JSON_BYTES || runCatching { JSONObject(tag.contentJson) }.isFailure) {
                warnings.add("Skipped malformed local tag '${tag.fileName}'.")
                return@forEach
            }
            var wroteCover: File? = null
            val coverName = tag.coverFileName
            val coverB64 = tag.coverBase64
            if (coverName != null && coverB64 != null) {
                if (!AuraBackupCodec.isValidCoverFileName(coverName)) {
                    warnings.add("Skipped invalid cover filename for '${tag.fileName}'.")
                    return@forEach
                }
                val coverFile = File(dir, coverName)
                if (!coverFile.canonicalPath.startsWith(canonicalDir)) {
                    warnings.add("Skipped unsafe cover path for '${tag.fileName}'.")
                    return@forEach
                }
                val coverBytes = try {
                    Base64.getDecoder().decode(coverB64)
                } catch (_: IllegalArgumentException) {
                    null
                }
                if (coverBytes == null || coverBytes.size !in 1..AuraBackupCodec.MAX_COVER_BYTES) {
                    warnings.add("Skipped invalid cover image for '${tag.fileName}'.")
                    return@forEach
                }
                if (writeAtomicBytes(coverFile, coverBytes)) {
                    wroteCover = coverFile
                    keptCoverNames.add(coverName)
                }
            }
            if (writeAtomicBytes(target, tagBytes)) {
                keptTagNames.add(tag.fileName)
                count++
            } else {
                wroteCover?.let { runCatching { it.delete() } }
            }
        }

        if (mode == RestoreMode.REPLACE) {
            dir.listFiles()?.forEach { file ->
                if (!file.isFile || !file.canonicalPath.startsWith(canonicalDir)) return@forEach
                val staleTag = AuraBackupCodec.isValidTagFileName(file.name) && file.name !in keptTagNames
                val staleCover = AuraBackupCodec.isValidCoverFileName(file.name) && file.name !in keptCoverNames
                if (staleTag || staleCover) {
                    runCatching { file.delete() }
                }
            }
        }
        return count
    }

    private suspend fun readDataStoreSnapshot(): Map<String, TypedPrefValue> {
        val prefs = app.appDataStore.data.first()
        return buildMap {
            prefs.asMap().forEach { (key, value) ->
                if (AuraBackupCodec.isForbiddenKey(key.name)) return@forEach
                toTypedPrefValue(value)?.let { put(key.name, it) }
            }
        }
    }

    private suspend fun restoreAppSettings(data: BackupAppSettingsData, mode: RestoreMode): Int {
        var count = 0
        val displayPrefs = app.getSharedPreferences(PREFS_LIBRARY_DISPLAY, Context.MODE_PRIVATE)
        val displayEditor = displayPrefs.edit()
        val allowedDisplayKeys = setOf("pins", "hidden")
        if (mode == RestoreMode.REPLACE) {
            allowedDisplayKeys.forEach { displayEditor.remove(it) }
        }
        data.libraryDisplayPrefs.forEach { (key, value) ->
            if (key !in allowedDisplayKeys) return@forEach
            if (mode == RestoreMode.REPLACE || !displayPrefs.contains(key)) {
                writeTypedPref(displayEditor, key, value)
                count++
            }
        }
        displayEditor.commit()

        app.appDataStore.edit { mutable ->
            if (mode == RestoreMode.REPLACE) {
                val toRemove = mutable.asMap().keys.filter { !AuraBackupCodec.isForbiddenKey(it.name) }
                toRemove.forEach { mutable.remove(it) }
            }
            val existingEntries = mutable.asMap().entries.associate { it.key.name to it.value }
            data.dataStorePrefs.forEach { (key, value) ->
                if (AuraBackupCodec.isForbiddenKey(key)) return@forEach
                if (mode == RestoreMode.MERGE && key in existingEntries) return@forEach
                if (!matchesExpectedDataStoreType(key, value, existingEntries[key])) return@forEach
                writeDataStoreValue(mutable, key, value)
                count++
            }
        }
        return count
    }

    private fun saveLastBackupMeta(timestampMs: Long, itemCount: Int, encrypted: Boolean) {
        app.getSharedPreferences(PREFS_BACKUP_META, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_LAST_BACKUP_AT, timestampMs)
            .putInt(KEY_LAST_BACKUP_ITEMS, itemCount)
            .putBoolean(KEY_LAST_BACKUP_ENCRYPTED, encrypted)
            .commit()
    }

    private sealed class ReadBytesResult {
        data class Success(val bytes: ByteArray) : ReadBytesResult()
        data class Failure(val error: BackupError) : ReadBytesResult()
    }

    private fun readBoundedBytes(uri: Uri, maxBytes: Long): ReadBytesResult {
        val stream = try {
            app.contentResolver.openInputStream(uri)
        } catch (_: SecurityException) {
            return ReadBytesResult.Failure(BackupError.InvalidFormat("Cannot access selected file."))
        } ?: return ReadBytesResult.Failure(BackupError.InvalidFormat("Unable to open selected file."))

        return try {
            stream.use { input ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(16 * 1024)
                var total = 0L
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > maxBytes) {
                        return ReadBytesResult.Failure(BackupError.SizeLimitExceeded(maxBytes))
                    }
                    out.write(buffer, 0, read)
                }
                ReadBytesResult.Success(out.toByteArray())
            }
        } catch (_: Exception) {
            ReadBytesResult.Failure(BackupError.CorruptedBackup("Failed to read selected file."))
        }
    }

    private fun writeAtomicBytes(target: File, bytes: ByteArray): Boolean {
        val parent = target.parentFile ?: return false
        if (!parent.isDirectory && !parent.mkdirs()) return false
        val temp = File(parent, "${target.name}.${System.nanoTime()}.tmp")
        return try {
            temp.writeBytes(bytes)
            if (temp.renameTo(target)) {
                true
            } else {
                val backup = if (target.exists()) File(parent, "${target.name}.bak") else null
                if (backup != null) {
                    runCatching { backup.delete() }
                    if (!target.renameTo(backup)) {
                        runCatching { temp.delete() }
                        return false
                    }
                }
                val moved = temp.renameTo(target)
                if (moved) {
                    backup?.let { runCatching { it.delete() } }
                } else {
                    backup?.renameTo(target)
                    runCatching { temp.delete() }
                }
                moved
            }
        } catch (_: Exception) {
            runCatching { temp.delete() }
            false
        }
    }

    private fun clearPlaylistPartKeysForKey(
        prefs: SharedPreferences,
        editor: SharedPreferences.Editor,
        key: String
    ) {
        val parts = prefs.getInt(playlistPartKey(key, 0), 0)
        for (i in 2..parts) {
            editor.remove(playlistPartKey(key, i))
        }
        editor.remove(playlistPartKey(key, 0))
    }

    private fun uniquePlaylistName(base: String, existing: Set<String>): String {
        val lower = existing.mapTo(hashSetOf()) { it.trim().lowercase() }
        if (base.trim().lowercase() !in lower) return base.trim()
        var index = 2
        while ("${base.trim()} ($index)".lowercase() in lower) {
            index++
        }
        return "${base.trim()} ($index)"
    }

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) cursor.getString(idx) else null
            } else null
        }
    }.getOrNull()

    private fun readTypedSharedPrefs(
        prefs: SharedPreferences,
        allowedKeys: Set<String>? = null
    ): Map<String, TypedPrefValue> = buildMap {
        prefs.all.forEach { (key, value) ->
            if (AuraBackupCodec.isForbiddenKey(key)) return@forEach
            if (allowedKeys != null && key !in allowedKeys) return@forEach
            toTypedPrefValue(value)?.let { put(key, it) }
        }
    }

    private fun toTypedPrefValue(raw: Any?): TypedPrefValue? = when (raw) {
        is Boolean -> TypedPrefValue.BoolValue(raw)
        is Int -> TypedPrefValue.IntValue(raw)
        is Long -> TypedPrefValue.LongValue(raw)
        is Float -> if (raw.isFinite()) TypedPrefValue.FloatValue(raw) else null
        is String -> TypedPrefValue.StringValue(raw)
        is Set<*> -> {
            if (raw.all { it is String }) {
                TypedPrefValue.StringSetValue(raw.filterIsInstance<String>().toSet())
            } else null
        }
        else -> null
    }

    private fun writeTypedPref(editor: SharedPreferences.Editor, key: String, value: TypedPrefValue) {
        when (value) {
            is TypedPrefValue.BoolValue -> editor.putBoolean(key, value.value)
            is TypedPrefValue.IntValue -> editor.putInt(key, value.value)
            is TypedPrefValue.LongValue -> editor.putLong(key, value.value)
            is TypedPrefValue.FloatValue -> if (value.value.isFinite()) editor.putFloat(key, value.value)
            is TypedPrefValue.StringValue -> editor.putString(key, value.value)
            is TypedPrefValue.StringSetValue -> editor.putStringSet(key, value.value.toSet())
        }
    }

    private fun matchesExpectedDataStoreType(key: String, value: TypedPrefValue, existing: Any?): Boolean {
        val knownType = KNOWN_DATASTORE_TYPES[key]
        if (knownType != null) return value::class.java == knownType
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

    private fun writeDataStoreValue(
        prefs: androidx.datastore.preferences.core.MutablePreferences,
        key: String,
        value: TypedPrefValue
    ) {
        when (value) {
            is TypedPrefValue.BoolValue -> prefs[booleanPreferencesKey(key)] = value.value
            is TypedPrefValue.IntValue -> prefs[intPreferencesKey(key)] = value.value
            is TypedPrefValue.LongValue -> prefs[longPreferencesKey(key)] = value.value
            is TypedPrefValue.FloatValue -> if (value.value.isFinite()) {
                prefs[floatPreferencesKey(key)] = value.value
            }
            is TypedPrefValue.StringValue -> prefs[stringPreferencesKey(key)] = value.value
            is TypedPrefValue.StringSetValue -> prefs[stringSetPreferencesKey(key)] = value.value.toSet()
        }
    }

    private fun OnlineSong.toBackupSong(): BackupSong = AuraBackupCodec.sanitizeSong(
        BackupSong(
            id = id,
            title = title,
            artist = artist,
            album = album,
            artworkUrl = artworkUrl,
            durationSeconds = durationSeconds,
            source = source.name,
            streamUrl = streamUrl,
            bitrate = bitrate,
            format = format,
            extractorTier = extractorTier,
            audioCodec = audioCodec,
            localSizeBytes = localSizeBytes,
            localDurationMs = localDurationMs,
            originalLocalTags = originalLocalTags
        )
    )

    private fun BackupSong.toOnlineSong(): OnlineSong {
        val resolvedSource = runCatching { AudioSource.valueOf(source) }.getOrDefault(AudioSource.YOUTUBE)
        val safeStream = if (resolvedSource == AudioSource.LOCAL) streamUrl else ""
        return OnlineSong(
            id = id,
            title = title,
            artist = artist,
            album = album,
            artworkUrl = artworkUrl,
            durationSeconds = durationSeconds,
            source = resolvedSource,
            streamUrl = safeStream,
            bitrate = bitrate,
            format = format,
            extractorTier = extractorTier,
            audioCodec = audioCodec,
            localSizeBytes = localSizeBytes,
            localDurationMs = localDurationMs,
            originalLocalTags = originalLocalTags
        )
    }

    private fun Song.toLocalOnlineSong(): OnlineSong = OnlineSong(
        id = "local_$id",
        title = title,
        artist = artist,
        album = album,
        artworkUrl = artworkUri.orEmpty(),
        durationSeconds = (duration / 1000L).coerceAtLeast(0L),
        source = AudioSource.LOCAL,
        streamUrl = uri,
        bitrate = "",
        format = mimeType.orEmpty(),
        extractorTier = "Device",
        audioCodec = mimeType.orEmpty(),
        localSizeBytes = sizeBytes,
        localDurationMs = duration
    )

    private fun encodeBackupSongsJson(songs: List<BackupSong>): String =
        songs.joinToString(",", "[", "]") { encodeLibrarySong(it.toOnlineSong()) }

    private fun encodePairsJson(pairs: List<Pair<String, String>>): String = JSONArray().apply {
        pairs.forEach { (a, b) -> put(JSONObject().put("a", a).put("b", b)) }
    }.toString()

    private fun decodeOnlineSongsJson(raw: String): List<OnlineSong> {
        val arr = try {
            JSONArray(raw)
        } catch (_: JSONException) {
            return emptyList()
        }
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            val sourceName = o.optString("source")
            val resolvedSource = runCatching {
                if (sourceName.isNotBlank()) AudioSource.valueOf(sourceName) else AudioSource.YOUTUBE
            }.getOrDefault(AudioSource.YOUTUBE)
            OnlineSong(
                id = o.optString("id"),
                title = o.optString("title"),
                artist = o.optString("artist"),
                album = o.optString("album"),
                artworkUrl = o.optString("artworkUrl"),
                durationSeconds = o.optLong("durationSeconds", 0L),
                source = resolvedSource,
                streamUrl = if (resolvedSource == AudioSource.LOCAL) o.optString("streamUrl") else "",
                bitrate = o.optString("bitrate"),
                format = o.optString("format"),
                extractorTier = o.optString("extractorTier"),
                audioCodec = o.optString("audioCodec"),
                localSizeBytes = o.optLong("localSizeBytes", 0L),
                localDurationMs = o.optLong("localDurationMs", 0L),
                originalLocalTags = if (o.has("originalLocalTags")) o.optString("originalLocalTags") else null
            )
        }
    }

    private companion object {
        const val PREFS_LIBRARY = "apple_music_library_store"
        const val PREFS_PLAY_COUNTS = "library_play_counts"
        const val PREFS_THEME_ENGINE = "aura_theme_engine_prefs"
        const val PREFS_LEGACY_UI = "aura_apple_music_ui"
        const val PREFS_PLAYER_STUDIO = "aura_player_studio"
        const val PREFS_LIBRARY_DISPLAY = "aura_library_display"
        const val PREFS_PLAYBACK_OPTIONS = "aura_playback_options"
        const val PREFS_DOWNLOAD_STORAGE = "aura_download_storage"
        const val PREFS_LYRICS_SYNC = "aura_lyrics_sync"
        const val PREFS_BACKUP_META = "aura_backup_meta"

        const val KEY_LAST_BACKUP_AT = "last_backup_at"
        const val KEY_LAST_BACKUP_ITEMS = "last_backup_items"
        const val KEY_LAST_BACKUP_ENCRYPTED = "last_backup_encrypted"

        const val KEY_LIKED_SONGS = "liked_songs"
        const val KEY_LIBRARY_SONGS = "library_songs"
        const val KEY_LIBRARY_ALBUMS = "library_albums"
        const val KEY_LIBRARY_PLAYLISTS = "library_playlists"
        const val KEY_LIBRARY_ARTISTS = "library_artists"
        const val KEY_LOCAL_ONLY = "local_only_mode"
        const val KEY_ALLOWED_LOCAL_FOLDERS = "allowed_local_folders"
        const val KEY_SMART_RULES = "smart_playlist_rules_v1"
        const val KEY_RECENT_SONGS = "recent_songs"
        const val KEY_RECENT_TIMESTAMPS = "recent_songs_timestamps"
        const val KEY_RECENT_LISTENS = "recent_listens_v1"
        const val KEY_IMPORTED_IDS = "imported_ids"
        const val KEY_AUDIO_QUALITY_BITRATE = "audio_quality_bitrate"
        const val KEY_APP_SKIN = "app_skin"
        const val KEY_THEME_PRESET = "theme_preset"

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
        const val KEY_CUSTOM_COLORS = "custom_colors_v1"
        const val KEY_NAV_STUDIO = "nav_studio_settings_v1"
        const val KEY_LYRICS_OFFSETS = "offsets_v1"

        const val PLAYLIST_PREFIX = "custom_playlist_"
        const val DIR_IMPORTED_LYRICS = "lyrics_imported"
        const val DIR_LOCAL_TAGS = "library-tags"
        const val MAX_HISTORY_SONGS = 100
        const val MAX_M3U_BYTES = 8L * 1024L * 1024L

        val APPEARANCE_LIBRARY_KEYS = setOf(
            "dynamic_colors",
            "lyric_blur",
            "lyric_size",
            "app_skin",
            "apple_animated_artwork",
            "apple_square_artwork"
        )
    }
}
