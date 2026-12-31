package com.aman.auramusic.ui.applemusic

import com.aman.auramusic.online.model.OnlineSong

internal fun OnlineSong.matchesLibraryQuery(query: String, folder: String): Boolean {
    val term = query.trim()
    return term.isEmpty() || title.contains(term, ignoreCase = true) ||
        artist.contains(term, ignoreCase = true) || album.contains(term, ignoreCase = true) ||
        folder.contains(term, ignoreCase = true)
}

internal fun sameQueueOrder(active: List<OnlineSong>, selected: List<OnlineSong>): Boolean {
    if (active === selected) return true
    if (active.size != selected.size) return false
    val current = active.iterator()
    return selected.all { current.next().id == it.id }
}

internal fun orderedLibraryGroups(buckets: Map<String, List<OnlineSong>>) =
    buckets.toSortedMap(String.CASE_INSENSITIVE_ORDER.thenBy { it }).values.toList()

internal fun matchingLibraryGroups(
    buckets: Map<String, List<OnlineSong>>,
    matches: (OnlineSong) -> Boolean
): List<OnlineSong> = matchingLibraryGroups(orderedLibraryGroups(buckets), matches)

internal fun matchingLibraryGroups(
    groups: List<List<OnlineSong>>,
    matches: (OnlineSong) -> Boolean
): List<OnlineSong> = groups.mapNotNull { members -> if (members.any(matches)) members.first() else null }

internal fun pinnedTracks(songs: List<OnlineSong>, folders: Map<String, String>, path: String?): List<OnlineSong> =
    if (path == null) emptyList() else songs.filter { folders[it.id] == path }
