package com.aman.auramusic.viewmodel

import com.aman.auramusic.data.model.Song

internal class PlaylistImportIndex(private val songs: List<Song>) {
    private var titleQueries = 0
    private var idQueries = 0
    private val ids by lazy(LazyThreadSafetyMode.NONE) { songs.mapTo(HashSet()) { it.id } }
    private val byTitle by lazy(LazyThreadSafetyMode.NONE) {
        songs.groupByTo(sortedMapOf<String, MutableList<Song>>(String.CASE_INSENSITIVE_ORDER)) { it.title.trim() }
    }

    fun existingId(id: Long): Long? = if (++idQueries <= 3) songs.firstOrNull { it.id == id }?.id else id.takeIf { it in ids }

    fun match(title: String, artist: String, originalId: Long): Long? {
        val indexed = ++titleQueries > 3
        val candidates = if (indexed) byTitle[title].orEmpty() else songs
        fun matchesTitle(song: Song) = indexed || song.title.trim().equals(title, ignoreCase = true)
        candidates.firstOrNull { matchesTitle(it) && it.artist.trim().equals(artist, ignoreCase = true) }?.let { return it.id }
        val target = artist.lowercase()
        return candidates.firstOrNull {
            if (!matchesTitle(it)) return@firstOrNull false
            val local = it.artist.trim().lowercase()
            target.isBlank() || local.contains(target) || target.contains(local)
        }?.id ?: if (originalId != -1L) existingId(originalId) else null
    }
}
