package com.aman.auramusic.ui.applemusic

import com.aman.auramusic.data.model.Song
import org.junit.Assert.*
import org.junit.Test

class LocalTagStoreTest {
    private val song = Song(
        id = 17, title = "Test", artist = "Artist", album = "Album", duration = 123000, dateAdded = 44,
        uri = "content://media/external/audio/media/17", filePath = "/Music/Test.flac",
        artworkUri = null, mimeType = "audio/flac", sizeBytes = 45000, modifiedSeconds = 80
    )

    @Test fun editsRoundTripWithoutChangingPlaybackOrIdentity() {
        val edited = song.copy(title = "New", artist = "Other", album = "Other album", albumArtist = "Ensemble",
            genre = "Jazz", composer = "Composer", year = 2026, discNumber = 3, trackNumber = 10)
        assertEquals(edited, song.withTagFields(edited.tagFields()))
        assertEquals(song.tagIdentity(), edited.tagIdentity())
        assertEquals(song, edited.withTagFields(song.tagFields()))
    }

    @Test fun recycledMediaIdsDoNotInheritEdits() {
        for (other in listOf(song.copy(filePath = "/Other/Test.flac"), song.copy(dateAdded = 45),
            song.copy(duration = 124000), song.copy(sizeBytes = 45001), song.copy(modifiedSeconds = 82))) {
            assertNotEquals(song.tagIdentity(), other.tagIdentity())
        }
    }

    @Test fun onlyVisibleIndexedAudioCanBeEdited() {
        assertTrue(song.canEditTags(emptySet()))
        assertFalse(song.canEditTags(setOf("/Music")))
        assertFalse(song.copy(isOnline = true).canEditTags(emptySet()))
        assertFalse(song.copy(uri = "content://other/audio/17").canEditTags(emptySet()))
        assertFalse(song.copy(id = 18).canEditTags(emptySet()))
    }

    @Test fun invalidFieldsAndOversizedDimensionsAreRejected() {
        assertFalse(TagField.YEAR.accepts("-1"))
        assertFalse(TagField.DISC.accepts("12345"))
        assertFalse(TagField.ARTIST.accepts("x".repeat(513)))
        assertTrue(runCatching { song.withTagFields(song.tagFields() + (TagField.TITLE to " ")) }.isFailure)
        assertEquals(1, artworkSample(1536, 768))
        assertEquals(4, artworkSample(800, 4096))
        assertTrue(runCatching { artworkSample(-1, 0) }.isFailure)
        assertTrue(runCatching { artworkSample(Int.MAX_VALUE, 1) }.isFailure)
    }
}
