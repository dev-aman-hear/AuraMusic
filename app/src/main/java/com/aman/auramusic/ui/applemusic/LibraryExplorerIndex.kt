package com.aman.auramusic.ui.applemusic

import com.aman.auramusic.data.model.Song
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

internal enum class ExplorerCategory(val label: String) {
    Folders("Folders"), Albums("Albums"), Genres("Genres"), Years("Years"),
    Composers("Composers"), Duplicates("Duplicates")
}

internal class ExplorerGroup(
    val key: String,
    val title: String,
    val subtitle: String,
    val count: Int,
    val songs: List<Song>
)

internal class ExplorerPage(
    val selected: ExplorerGroup?,
    val groups: List<ExplorerGroup>,
    val songs: List<Song>
)

private fun String.tag(fallback: String) = trim().takeUnless {
    it.isEmpty() || it.equals("<unknown>", ignoreCase = true)
} ?: fallback

private fun Song.groupLabel(category: ExplorerCategory): Pair<String, String>? = when (category) {
    ExplorerCategory.Genres -> genre.tag("Unknown genre") to ""
    ExplorerCategory.Years -> (year.takeIf { it > 0 }?.toString() ?: "Unknown year") to ""
    ExplorerCategory.Composers -> composer.tag("Unknown composer") to ""
    ExplorerCategory.Albums -> album.tag("Unknown album") to albumArtist.tag(artist.tag("Unknown artist"))
    ExplorerCategory.Duplicates -> {
        val name = title.tag("")
        val performer = artist.tag("")
        if (sizeBytes <= 0 || duration <= 0 || filePath.isBlank() || name.isEmpty() || performer.isEmpty() ||
            name.equals("Untitled", true) || performer.equals("Unknown artist", true)) null
        else name to performer
    }
    ExplorerCategory.Folders -> error("Folders use path keys")
}

private val trackOrder = compareBy<Song, String>(String.CASE_INSENSITIVE_ORDER) { it.title }.thenBy { it.id }
private val albumOrder = compareBy<Song> { it.discNumber.coerceAtLeast(1) }
    .thenBy { it.trackNumber.takeIf { track -> track > 0 } ?: Int.MAX_VALUE }.then(trackOrder)

internal fun parentFolder(path: String) = path.substringBeforeLast('/', "")

private fun Song.directory(): String {
    val path = filePath.replace('\\', '/')
    if ('/' !in path) return "Unknown folder"
    return parentFolder(path).trimEnd('/').ifEmpty { "/" }
}

internal class LibraryExplorerIndex private constructor(
    private val category: ExplorerCategory,
    private val groups: Map<String, ExplorerGroup>,
    private val children: Map<String, List<ExplorerGroup>>
) {
    companion object {
        suspend fun build(songs: List<Song>, category: ExplorerCategory): LibraryExplorerIndex {
            val context = currentCoroutineContext()
            val buckets = mutableMapOf<String, MutableList<Song>>()
            val counts = mutableMapOf<String, Int>()
            for (song in songs) {
                context.ensureActive()
                if (song.isOnline) continue
                val key = if (category == ExplorerCategory.Folders) song.directory() else {
                    val (title, artist) = song.groupLabel(category) ?: continue
                    val suffix = if (category == ExplorerCategory.Duplicates) ":${song.duration}:${song.sizeBytes}" else ""
                    "${title.length}:$title$artist$suffix".lowercase()
                }
                buckets.getOrPut(key) { mutableListOf() }.add(song)
            }
            if (category == ExplorerCategory.Folders) {
                for ((path, tracks) in buckets) {
                    context.ensureActive()
                    var folder = path
                    while (folder.isNotEmpty()) {
                        counts[folder] = counts.getOrDefault(folder, 0) + tracks.size
                        folder = parentFolder(folder)
                    }
                }
                counts.keys.forEach { buckets.putIfAbsent(it, mutableListOf()) }
            }
            val ordered = buckets.mapNotNull { (key, bucket) ->
                context.ensureActive()
                val tracks = if (category == ExplorerCategory.Duplicates) {
                    if (bucket.size < 2) return@mapNotNull null
                    bucket.distinctBy { it.filePath }.distinctBy { it.uri.ifBlank { it.filePath } }
                        .takeIf { it.size > 1 } ?: return@mapNotNull null
                } else bucket
                val (title, subtitle) = if (category == ExplorerCategory.Folders) {
                    key.substringAfterLast('/').ifBlank { key } to key
                } else checkNotNull(tracks.first().groupLabel(category))
                ExplorerGroup(key, title, subtitle, counts[key] ?: tracks.size,
                    tracks.sortedWith(if (category == ExplorerCategory.Albums) albumOrder else trackOrder))
            }.sortedWith(if (category == ExplorerCategory.Years) compareByDescending { it.title.toIntOrNull() }
                else compareBy<ExplorerGroup, String>(String.CASE_INSENSITIVE_ORDER) { it.title }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.subtitle })
            val children = if (category == ExplorerCategory.Folders) ordered.groupBy { parentFolder(it.key) }
                else mapOf("" to ordered)
            return LibraryExplorerIndex(category, ordered.associateBy { it.key }, children)
        }
    }

    suspend fun page(key: String, query: String): ExplorerPage {
        val selected = groups[key]
        val term = query.trim()
        val direct = children[key].orEmpty()
        if (term.isEmpty()) return ExplorerPage(selected, direct, selected?.songs.orEmpty())
        val context = currentCoroutineContext()
        val folders = category == ExplorerCategory.Folders
        val matches = mutableListOf<ExplorerGroup>()
        val songs = mutableListOf<Song>()
        val prefix = "$key/"
        for (group in groups.values) {
            context.ensureActive()
            if (key.isNotEmpty() && group.key != key && !(folders && group.key.startsWith(prefix))) continue
            if (group !== selected && (group.title.contains(term, true) || group.subtitle.contains(term, true))) {
                matches += group
            }
            if (folders || group === selected) {
                for (song in group.songs) {
                    context.ensureActive()
                    if (song.title.contains(term, true) || song.artist.contains(term, true) ||
                        song.album.contains(term, true) || song.filePath.substringAfterLast('/').contains(term, true)) songs += song
                }
            }
        }
        if (folders) songs.sortWith(trackOrder)
        return ExplorerPage(selected, matches, songs)
    }
}
