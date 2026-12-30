package com.aman.auramusic.ui.applemusic

import com.aman.auramusic.data.model.Song
import com.aman.auramusic.download.DownloadStatus
import com.aman.auramusic.download.data.DownloadEntity
import com.aman.auramusic.online.model.AudioSource
import com.aman.auramusic.online.model.OnlineSong
import org.json.JSONArray
import org.json.JSONObject

internal const val SMART_PLAYLISTS = "Smart Playlists"
internal const val SMART_LIMIT = 40
internal const val FORGOTTEN_FAVORITES = "Forgotten Favorites"

internal data class ForgottenMatches(val songs: List<OnlineSong>, val lastPlayed: Map<String, Long>)

internal enum class SmartSort(val label: String) {
    TITLE("Song title"), ARTIST("Artist"), PLAYS("Most played"), RECENT("Recently played first")
}

internal data class SmartPlaylist(
    val name: String = "", val artist: String = "", val album: String = "",
    val minSeconds: Int = 0, val maxSeconds: Int = 0, val minPlays: Int = 0,
    val likedOnly: Boolean = false, val historyOnly: Boolean = false, val offlineOnly: Boolean = false,
    val sort: SmartSort = SmartSort.TITLE, val genre: String = ""
) {
    fun problem(existing: List<SmartPlaylist>, original: SmartPlaylist?): String? = when {
        name.isBlank() -> "Enter a playlist name."
        name.length > 60 || artist.length > 100 || album.length > 100 || genre.length > 100 -> "Shorten the name or search text."
        existing.any { it != original && it.name.equals(name.trim(), true) } -> "That name is already in use."
        minSeconds < 0 || maxSeconds < 0 || minPlays < 0 -> "Enter whole numbers only."
        maxSeconds != 0 && minSeconds > maxSeconds -> "Maximum duration must be at least the minimum."
        else -> null
    }

    fun describe(): String = buildList {
        if (artist.isNotBlank()) add("Artist: $artist")
        if (album.isNotBlank()) add("Album: $album")
        if (genre.isNotBlank()) add("Genre: $genre")
        if (likedOnly) add("Liked")
        if (historyOnly) add("In history")
        if (offlineOnly) add("On device")
        if (minSeconds > 0) add("≥ ${minSeconds}s")
        if (maxSeconds > 0) add("≤ ${maxSeconds}s")
        if (minPlays > 0) add("$minPlays+ plays")
        if (isEmpty()) add("All songs")
        add(sort.label)
    }.joinToString(" · ")
}

internal fun indexedDownloadIds(device: List<Song>, downloads: List<DownloadEntity>): Map<String, String> {
    val completed = downloads.filter { it.statusEnum() == DownloadStatus.COMPLETED && it.localPathOrUri.isNotBlank() }
    if (completed.isEmpty()) return emptyMap()
    val paths = buildMap {
        device.forEach { song ->
            val id = "local_${song.id}"
            if (song.uri.isNotBlank()) put(song.uri, id)
            if (song.filePath.isNotBlank()) put(song.filePath, id)
        }
    }
    return buildMap {
        completed.forEach { download ->
            paths[download.localPathOrUri]?.let { put(download.songId, it) }
        }
    }
}

internal class SmartLibrary(
    offline: List<OnlineSong>, saved: List<OnlineSong>, liked: List<OnlineSong>, recent: List<OnlineSong>,
    private val counts: Map<String, *>, localOnly: Boolean, indexed: Map<String, String> = emptyMap()
) {
    private val onDevice = offline.mapTo(hashSetOf()) { it.id }
    private val aliases = indexed.filter { (id, local) -> local in onDevice && id !in onDevice }
    private fun key(song: OnlineSong) = aliases[song.id] ?: song.id
    private val favorites = liked.mapTo(hashSetOf(), ::key)
    private val history = buildMap<String, Int> { recent.forEachIndexed { index, song -> putIfAbsent(key(song), index) } }
    private val downloadedPlays = aliases.entries.groupBy { it.value }.mapValues { (_, entries) ->
        entries.sumOf { (counts[it.key] as? Int ?: 0).toLong() }
    }
    private val songs = (offline.asSequence() + if (localOnly) emptySequence() else
        (saved.asSequence() + liked + recent).filter { it.source != AudioSource.LOCAL && it.extractorTier != "Offline Download" })
        .filter { it.id.isNotBlank() && !isImportPendingSong(it) }.distinctBy(::key).toList()

    private fun plays(song: OnlineSong) = (counts[song.id] as? Int ?: 0) + (downloadedPlays[song.id] ?: 0L)

    fun forgotten(timestamps: Map<String, Long>, days: Int, now: Long): ForgottenMatches {
        require(days > 0)
        val cutoff = now - days * 86_400_000L
        val latest = mutableMapOf<String, Long>()
        timestamps.forEach { (id, time) ->
            val key = aliases[id] ?: id
            if (key in favorites && time > (latest[key] ?: 0L)) latest[key] = time
        }
        val result = songs.filter { song ->
            song.id in favorites && (latest[song.id]?.let { it <= cutoff } ?: (song.id !in history))
        }.sortedWith(compareBy<OnlineSong> { latest[it.id] ?: Long.MAX_VALUE }
            .thenBy(String.CASE_INSENSITIVE_ORDER, OnlineSong::title).thenBy { it.id })
        return ForgottenMatches(result, latest)
    }

    fun matches(rule: SmartPlaylist): List<OnlineSong> {
        val order = when (rule.sort) {
            SmartSort.TITLE -> compareBy(String.CASE_INSENSITIVE_ORDER, OnlineSong::title)
            SmartSort.ARTIST -> compareBy(String.CASE_INSENSITIVE_ORDER, OnlineSong::artist)
            SmartSort.PLAYS -> compareByDescending<OnlineSong>(::plays)
            SmartSort.RECENT -> compareBy<OnlineSong> { history[it.id] ?: Int.MAX_VALUE }
        }.thenBy(String.CASE_INSENSITIVE_ORDER, OnlineSong::title).thenBy { it.id }
        return songs.filter { song ->
            (!rule.likedOnly || song.id in favorites) && (!rule.historyOnly || song.id in history) &&
                (!rule.offlineOnly || song.id in onDevice) &&
                (rule.minPlays == 0 || plays(song) >= rule.minPlays) &&
                (rule.minSeconds == 0 || song.durationSeconds >= rule.minSeconds) &&
                (rule.maxSeconds == 0 || song.durationSeconds in 1L..rule.maxSeconds.toLong()) &&
                song.artist.contains(rule.artist, ignoreCase = true) && song.album.contains(rule.album, ignoreCase = true) &&
                song.genre.orEmpty().contains(rule.genre, ignoreCase = true)
        }.sortedWith(order)
    }
}

internal fun encodeSmartPlaylists(rules: List<SmartPlaylist>): String {
    require(rules.size <= SMART_LIMIT)
    val rows = JSONArray()
    rules.forEachIndexed { index, rule ->
        require(rule.problem(rules.subList(0, index), null) == null)
        rows.put(JSONObject().put("name", rule.name).put("artist", rule.artist).put("album", rule.album)
            .put("min", rule.minSeconds).put("max", rule.maxSeconds).put("plays", rule.minPlays)
            .put("liked", rule.likedOnly).put("history", rule.historyOnly).put("offline", rule.offlineOnly)
            .put("sort", rule.sort.name).put("genre", rule.genre))
    }
    return rows.toString()
}

internal fun decodeSmartPlaylists(raw: String): List<SmartPlaylist> {
    val rows = JSONArray(raw)
    require(rows.length() <= SMART_LIMIT)
    return buildList {
        repeat(rows.length()) { index ->
            val row = rows.getJSONObject(index)
            val rule = SmartPlaylist(row.getString("name"), row.getString("artist"), row.getString("album"),
                row.getInt("min"), row.getInt("max"), row.getInt("plays"), row.getBoolean("liked"),
                row.getBoolean("history"), row.getBoolean("offline"), SmartSort.valueOf(row.getString("sort")),
                genre = if (row.has("genre")) row.getString("genre") else "")
            require(rule.problem(this, null) == null)
            add(rule)
        }
    }
}
