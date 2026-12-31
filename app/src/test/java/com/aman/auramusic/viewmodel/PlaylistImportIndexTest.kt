package com.aman.auramusic.viewmodel

import com.aman.auramusic.data.model.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlaylistImportIndexTest {
    private fun song(id: Long, artist: String) = Song(
        id, "  Intro ", artist, "Album", 123L, uri = "content://audio/$id",
        filePath = "", artworkUri = null, mimeType = "audio/mpeg"
    )

    private val index = PlaylistImportIndex(listOf(song(1, "A & B"), song(2, " A "), song(3, "A")))

    @Test fun exactArtistPrecedesPartialAndIdAndKeepsFirstMatch() {
        assertEquals(2L, index.match("INTRO", "a", 1))
    }

    @Test fun partialAndBlankArtistUseLibraryOrder() {
        assertEquals(1L, index.match("intro", "b", 2))
        assertEquals(1L, index.match("Intro", "", -1))
        assertEquals(2L, index.match("intro", "A & C", 3))
    }

    @Test fun indexingPreservesMatchPriorityAndFallbacks() {
        repeat(8) {
            assertEquals(2L, index.match("INTRO", "a", 1))
            assertEquals(1L, index.match("intro", "b", -1))
            assertEquals(3L, index.match("other", "b", 3))
            assertNull(index.existingId(42))
        }
    }

    @Test fun missingMetadataFallsBackOnlyToKnownIds() {
        assertEquals(3L, index.match("Other", "A", 3))
        assertNull(index.match("Intro", "X", -1))
        assertNull(index.existingId(4))
    }
}
