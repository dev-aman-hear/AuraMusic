package com.aman.auramusic.online.util

import com.aman.auramusic.online.model.AudioSource
import com.aman.auramusic.online.model.OnlineSong
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Test

class PersistedQueueTest {
    private val song = OnlineSong("1", "Song", "Artist")

    @Test fun serviceDefersLocalEntriesRegardlessOfIdPrefix() {
        val download = song.copy(id = "provider-id", source = AudioSource.LOCAL, extractorTier = "Offline Download")
        assertEquals(true, PersistedQueue.needsLibrary(listOf(song, download)))
        assertEquals(true, PersistedQueue.needsLibrary(listOf(download.copy(id = "local_42", extractorTier = "Device Storage"))))
        assertEquals(false, PersistedQueue.needsLibrary(listOf(song.copy(id = "local_42"))))
    }

    @Test fun windowUsesSourceAndFillsTail() {
        val local = song.copy(source = AudioSource.LOCAL)
        val queue = List(200) { song.copy(id = it.toString()) } + local
        assertEquals(queue.takeLast(100), PersistedQueue.window(queue, local))
        assertEquals(queue.take(100), PersistedQueue.window(queue, song))
        assertEquals(listOf(local), PersistedQueue.window(listOf(song), local))
    }

    @Test fun localOnlyRejectsRemoteTracksAndMissingDownloadUris() {
        val local = song.copy(source = AudioSource.LOCAL)
        val missing = song.copy(extractorTier = "Offline Download")
        val download = missing.copy(streamUrl = "content://media/audio/123")
        val queue = listOf(null, song, missing, local, download, local)
        assertEquals(listOf(local, download), PersistedQueue.restore(queue, true))
        assertEquals(listOf(song, local), PersistedQueue.restore(queue, false))
    }

    @Test fun incompleteGsonRecordsCannotPoisonTheQueue() {
        val records = Gson().fromJson(
            """[null,{}, {"id":"2","source":"UNKNOWN"}, {"id":"3","source":"LOCAL"}]""",
            Array<OnlineSong?>::class.java
        )
        val restored = PersistedQueue.restore(records.toList(), false).single()
        assertEquals("3", restored.id)
        assertEquals("", restored.streamUrl)
    }
}
