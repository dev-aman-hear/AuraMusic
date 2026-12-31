package com.aman.auramusic.data.repository

import com.aman.auramusic.data.model.Song
import java.util.concurrent.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class MediaScanIndexTest {
    private fun row(id: Long, generation: Long = 1) = IndexedSong(
        MediaStamp(id, generation, 42, 123),
        Song(id, "title $id", "artist", "album", 100, uri = "uri/$id", filePath = "", artworkUri = null, mimeType = "audio/flac")
    )

    @Test fun reusesUnchangedSongsDropsRemovedAndRefreshesSameSecondEditsInProviderOrder() {
        val previous = (1L..3).associateWith { row(it) }
        val edited = row(2, 2)
        val added = row(4)
        val inventory = listOf(added.stamp, previous.getValue(1).stamp, edited.stamp)
        val result = reconcileMediaScan(previous, inventory, {}) { ids ->
            assertEquals(listOf(4L, 2L), ids)
            listOf(edited, added)
        }!!
        assertEquals(listOf(added, previous.getValue(1), edited), result)
        assertSame(previous.getValue(1).song, result[1].song)
    }

    @Test fun completeRemovalNeedsNoMetadataFetch() {
        assertEquals(emptyList<IndexedSong>(), reconcileMediaScan(mapOf(1L to row(1)), emptyList(), {}) { error("unexpected query") })
    }

    @Test fun missingOrChangedRowsInvalidateTheWholeRefresh() {
        val inventory = listOf(row(1).stamp)
        assertNull(reconcileMediaScan(emptyMap(), inventory, {}) { emptyList() })
        assertNull(reconcileMediaScan(emptyMap(), inventory, {}) { listOf(row(1, 2)) })
        assertNull(reconcileMediaScan(emptyMap(), inventory, {}) { null })
    }

    @Test fun missingGenerationIsNotReusedAndBatchesAreBounded() {
        val previous = (1L..901).associateWith { row(it, 0) }
        val batches = mutableListOf<Int>()
        val result = reconcileMediaScan(previous, previous.values.map { it.stamp }, {}) { ids ->
            batches.add(ids.size)
            ids.map { row(it, 0) }
        }
        assertEquals(901, result?.size)
        assertEquals(listOf(400, 400, 101), batches)
    }

    @Test(expected = CancellationException::class)
    fun cancellationStopsBeforeFetching() {
        reconcileMediaScan(emptyMap(), listOf(row(1).stamp), { throw CancellationException() }) { error("unexpected query") }
    }

    @Test fun parsesDiscAndTrackFractions() {
        assertEquals(3, "03/17".mediaNumber())
        assertEquals(0, "-1".mediaNumber())
        assertEquals(0, "unknown".mediaNumber())
        assertEquals(0, null.mediaNumber())
    }
}
