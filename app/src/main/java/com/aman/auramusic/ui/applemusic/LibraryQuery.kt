package com.aman.auramusic.ui.applemusic

import com.aman.auramusic.online.model.OnlineSong

internal fun OnlineSong.matchesLibraryQuery(query: String, folder: String): Boolean {
    val term = query.trim()
    return term.isEmpty() || title.contains(term, ignoreCase = true) ||
        artist.contains(term, ignoreCase = true) || album.contains(term, ignoreCase = true) ||
        folder.contains(term, ignoreCase = true)
}

internal fun matchingLibraryGroups(
    buckets: Map<String, List<OnlineSong>>,
    matches: (OnlineSong) -> Boolean
): List<OnlineSong> = buckets.toSortedMap(String.CASE_INSENSITIVE_ORDER.thenBy { it })
    .values.mapNotNull { members -> if (members.any(matches)) members.first() else null }

internal fun pinnedTracks(songs: List<OnlineSong>, folders: Map<String, String>, path: String?): List<OnlineSong> =
    if (path == null) emptyList() else songs.filter { folders[it.id] == path }
