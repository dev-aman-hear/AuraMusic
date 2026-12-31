package com.aman.auramusic.data.repository

import com.aman.auramusic.data.model.Song

internal data class MediaStamp(val id: Long, val generation: Long, val size: Long, val modified: Long)
internal data class IndexedSong(val stamp: MediaStamp, val song: Song)

internal fun reconcileMediaScan(
    previous: Map<Long, IndexedSong>,
    inventory: List<MediaStamp>,
    checkActive: () -> Unit,
    fetch: (List<Long>) -> List<IndexedSong>?
): List<IndexedSong>? {
    val changed = ArrayList<Long>()
    for (stamp in inventory) {
        checkActive()
        if (stamp.generation <= 0 || previous[stamp.id]?.stamp != stamp) changed.add(stamp.id)
    }
    val updates = HashMap<Long, IndexedSong>()
    for (batch in changed.chunked(400)) {
        checkActive()
        val rows = fetch(batch) ?: return null
        if (rows.size != batch.size) return null
        rows.forEach { updates[it.stamp.id] = it }
    }
    return inventory.map { stamp ->
        checkActive()
        val row = updates[stamp.id] ?: previous[stamp.id]
        if (row == null || row.stamp != stamp || (stamp.generation <= 0 && stamp.id !in updates)) return null
        row
    }
}

internal fun String?.mediaNumber(): Int = this?.substringBefore('/')?.trim()?.toIntOrNull()?.coerceAtLeast(0) ?: 0
