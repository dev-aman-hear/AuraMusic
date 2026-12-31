package com.aman.auramusic.ui.applemusic

import com.aman.auramusic.online.model.OnlineSong
import org.json.JSONObject
import java.util.IdentityHashMap

internal fun encodeLibrarySong(s: OnlineSong): String = JSONObject().apply {
    put("id", s.id)
    put("title", s.title)
    put("artist", s.artist)
    put("album", s.album)
    put("artworkUrl", s.artworkUrl)
    put("durationSeconds", s.durationSeconds)
    put("source", s.source.name)
    put("streamUrl", s.streamUrl)
    put("bitrate", s.bitrate)
    put("format", s.format)
    put("extractorTier", s.extractorTier)
    put("audioCodec", s.audioCodec)
    if (s.localSizeBytes > 0 && s.localDurationMs > 0) {
        put("localSizeBytes", s.localSizeBytes)
        put("localDurationMs", s.localDurationMs)
        s.originalLocalTags?.let { put("originalLocalTags", it) }
    }
}.toString()

internal data class RecentHistory(
    val songs: List<OnlineSong>, val timestamps: Map<String, Long>,
    val details: Map<String, ListenDetail> = emptyMap()
) {
    fun encodeTimestamps(): String = JSONObject().apply {
        timestamps.forEach { (id, time) -> if (time > 0L) put(id, time) }
    }.toString()
}

internal class HistoryRows(private val serialize: (OnlineSong) -> String = ::encodeLibrarySong) {
    private var previous = IdentityHashMap<OnlineSong, String>()

    fun encode(songs: List<OnlineSong>): String {
        val current = IdentityHashMap<OnlineSong, String>(songs.size)
        val result = songs.joinToString(",", "[", "]") { song ->
            current.getOrPut(song) { previous[song] ?: serialize(song) }
        }
        previous = current
        return result
    }
}

internal class ImportMatches(private var base: String? = null) {
    private val songs = linkedMapOf<String, OnlineSong>()
    private val pending = mutableListOf<OnlineSong>()
    private val encoded = StringBuilder("[]")
    private var parts = 0
    private var merged = false
    private var replaceParts = false
    val size: Int get() = songs.size
    var firstArtwork = ""
        private set

    fun add(song: OnlineSong) {
        if (firstArtwork.isBlank() && song.artworkUrl.isNotBlank()) firstArtwork = song.artworkUrl
        if (songs.putIfAbsent(song.id, song) == null) pending.add(song)
    }

    private fun appendPending() {
        if (pending.isEmpty()) return
        encoded.setLength(encoded.length - 1)
        pending.forEach { song ->
            if (encoded.length > 1) encoded.append(',')
            encoded.append(encodeLibrarySong(song))
        }
        encoded.append(']')
        pending.clear()
    }

    fun encode(): String {
        appendPending()
        return encoded.toString()
    }

    fun reconcile(current: String?, storedParts: Int, load: () -> List<OnlineSong>?): Boolean {
        if (current == base && parts == storedParts) return true
        val edited = load() ?: return false
        val imported = songs.values.toList()
        songs.clear()
        pending.clear()
        encoded.setLength(0)
        encoded.append("[]")
        edited.forEach(::add)
        imported.forEach(::add)
        base = current
        parts = storedParts
        merged = true
        replaceParts = true
        return true
    }

    fun previewSongs(working: List<OnlineSong>): List<OnlineSong> {
        if (!merged) return working
        return buildList {
            addAll(songs.values)
            working.filterTo(this, ::isImportPendingSong)
        }
    }

    fun checkpoint(storedParts: Int, final: Boolean): ImportCheckpoint? {
        if (final) return ImportCheckpoint(0, encode())
        if (replaceParts || parts == 0 || parts != storedParts) {
            replaceParts = false
            parts = 1
            val json = encode()
            base = json
            return ImportCheckpoint(parts, json)
        }
        if (pending.isEmpty()) return null
        val start = encoded.length
        appendPending()
        parts++
        return ImportCheckpoint(parts, "[" + encoded.substring(start))
    }
}

internal data class ImportCheckpoint(val parts: Int, val json: String) {
    fun writeTo(key: String, previous: Int, put: (String, String?) -> Unit) {
        if (parts <= 1) {
            for (index in 2..previous) put(playlistPartKey(key, index), null)
            put(key, json)
        } else {
            put(playlistPartKey(key, parts), json)
        }
    }
}

internal fun playlistPartKey(key: String, part: Int) = "import_part_${part}_$key"

internal fun readPlaylistParts(first: String, parts: Int, read: (Int) -> String?): String {
    require(parts >= 0)
    if (parts == 0) return first
    require(first.length > 2 && first.first() == '[' && first.last() == ']')
    if (parts == 1) return first
    return buildString {
        append(first, 0, first.length - 1)
        for (index in 2..parts) {
            val part = checkNotNull(read(index)) { "Missing playlist batch $index" }
            require(part.length > 2 && part.first() == '[' && part.last() == ']')
            append(',')
            append(part, 1, part.length - 1)
        }
        append(']')
    }
}
