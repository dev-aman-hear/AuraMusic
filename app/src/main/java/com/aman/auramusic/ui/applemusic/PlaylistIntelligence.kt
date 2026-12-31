package com.aman.auramusic.ui.applemusic

import com.aman.auramusic.online.model.AudioSource
import com.aman.auramusic.online.model.OnlineSong
import org.json.JSONArray
import org.json.JSONObject

internal const val PLAYLIST_TOOLS = "Playlist Intelligence"
internal enum class PlaylistOrder(val label: String) {
    ORIGINAL("Original"), TITLE("Title"), ARTIST("Artist"), DURATION("Shortest first"), PLAYS("Most played")
}

internal data class PlaylistRow(
    val index: Int, val origin: String, val song: OnlineSong, val json: String,
    val identity: Pair<AudioSource, String>, val availability: String, val plays: Int
)

internal data class PlaylistEdit(val sources: Map<String, String>, val rows: List<PlaylistRow>, val merge: Boolean) {
    fun duplicates(removed: Set<Int>): Set<Int> {
        val kept = mutableMapOf<Pair<AudioSource, String>, PlaylistRow>()
        var previous: String? = null
        return buildSet {
            rows.forEach { row ->
                if (!merge && row.origin != previous) kept.clear()
                previous = row.origin
                if (row.index in removed) return@forEach
                val first = kept[row.identity]
                when {
                    first == null -> kept[row.identity] = row
                    first.availability == "Unavailable" && row.availability != "Unavailable" -> {
                        add(first.index)
                        kept[row.identity] = row
                    }
                    else -> add(row.index)
                }
            }
        }
    }

    fun ordered(order: PlaylistOrder): List<PlaylistRow> = when (order) {
        PlaylistOrder.ORIGINAL -> rows
        PlaylistOrder.TITLE -> rows.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.song.title })
        PlaylistOrder.ARTIST -> rows.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.song.artist })
        PlaylistOrder.DURATION -> rows.sortedBy { it.song.durationSeconds.takeIf { seconds -> seconds > 0 } ?: Long.MAX_VALUE }
        PlaylistOrder.PLAYS -> rows.sortedByDescending { it.plays }
    }

    fun preview(order: PlaylistOrder, removed: Set<Int>, name: String): Map<String, List<PlaylistRow>> {
        val kept = ordered(order).filterNot { it.index in removed }
        if (merge) {
            require(name.isNotBlank() && kept.isNotEmpty())
            return mapOf(name.trim() to kept)
        }
        val result = kept.groupBy { it.origin }
        require(result.keys == sources.keys) { "Keep at least one song in each playlist." }
        return result
    }
}

internal fun playlistEdit(
    sources: Map<String, String>, merge: Boolean, counts: Map<String, *>, aliases: Map<Pair<AudioSource, String>, String>,
    availability: (OnlineSong) -> String
): PlaylistEdit {
    require(sources.isNotEmpty() && (!merge || sources.size > 1))
    val rows = mutableListOf<PlaylistRow>()
    sources.forEach { (title, raw) ->
        val array = JSONArray(raw)
        require(array.length() > 0)
        repeat(array.length()) { i ->
            val obj = array.getJSONObject(i)
            val song = OnlineSong(id = obj.getString("id"), title = obj.getString("title"), artist = obj.optString("artist"),
                durationSeconds = obj.optLong("durationSeconds"), source = AudioSource.valueOf(obj.getString("source")),
                streamUrl = obj.optString("streamUrl"), extractorTier = obj.optString("extractorTier"))
            require(song.id.isNotBlank() && song.source != AudioSource.ALL && !isImportPendingSong(song))
            val alias = aliases[song.source to song.id]
            val identity = if (alias != null) AudioSource.LOCAL to alias else song.source to song.id
            rows.add(PlaylistRow(rows.size, title, song, obj.toString(), identity, availability(song),
                counts[song.id] as? Int ?: 0))
        }
    }
    return PlaylistEdit(sources, rows, merge)
}

internal fun playlistNameAllowed(name: String, taken: Collection<String>): Boolean {
    val title = name.trim()
    return title.isNotEmpty() && title.length <= 80 &&
        (taken + listOf("Liked Songs", "Songs", "Downloaded", "Recently Played", "Recently Added", "Heavy Rotation"))
            .none { it.trim().equals(title, true) }
}

internal data class PlaylistPreview(val groups: Map<String, List<PlaylistRow>>, val payloads: Map<String, String>,
    val library: List<Pair<String, String>>, val pairs: String)

internal fun buildPlaylistPreview(edit: PlaylistEdit, order: PlaylistOrder, removed: Set<Int>, name: String,
    library: List<Pair<String, String>>): PlaylistPreview {
    val groups = edit.preview(order, removed, name)
    val payloads = groups.mapValues { (_, rows) -> rows.joinToString(",", "[", "]") { it.json } }
    val changed = groups.mapValues { (title, rows) -> title to "Playlist · ${rows.size} tracks" }
    val updated = if (edit.merge) listOf(changed.values.single()) + library else library.map { changed[it.first] ?: it }
    val encoded = JSONArray()
    updated.forEach { (title, subtitle) -> encoded.put(JSONObject().put("a", title).put("b", subtitle)) }
    return PlaylistPreview(groups, payloads, updated, encoded.toString())
}
