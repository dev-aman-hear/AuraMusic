package com.aman.auramusic.online.player

import com.aman.auramusic.online.model.AudioSource
import com.aman.auramusic.online.model.OnlineSong
import org.junit.Assert.*
import org.junit.Test

class SmartMatchTest {
    private val request = OnlineSong("remote", "Test Track", "Test Artist", album = "Test Album", durationSeconds = 180)
    private fun local(id: String = "1", format: String = "MP3") = request.copy(id = id, source = AudioSource.LOCAL,
        format = format, streamUrl = "content://media/external/audio/media/$id")
    private fun match(vararg tracks: OnlineSong) = SmartMatchIndex(tracks.toList()).candidates(request, true)

    @Test fun normalizesDisplayTextWithoutDiscardingVersion() {
        val song = local().copy(title = "TEST—track [Official Audio]", artist = "test ARTIST - Topic")
        assertEquals(listOf(song), match(song))
        for (version in listOf("Live", "Karaoke", "Radio Edit", "Remix", "Acoustic", "Slowed", "Remastered 2020", "Instrumental")) {
            assertTrue(match(local().copy(title = "Test Track ($version)")).isEmpty())
            assertTrue(match(local().copy(album = "Test Album ($version)")).isEmpty())
        }
    }

    @Test fun distinguishesRemasterYearsAndLiveVenues() {
        for ((a, b) in listOf("Remastered 2010" to "Remastered 2020", "Live at A" to "Live at B")) {
            val track = local().copy(album = a)
            val index = SmartMatchIndex(listOf(track))
            assertTrue(index.candidates(request.copy(album = b), true).isEmpty())
            assertEquals(listOf(track), index.candidates(request.copy(album = a), true))
        }
    }

    @Test fun preservesNonLatinTextAndWordOrder() {
        val song = local().copy(title = "नया गीत", artist = "अभय")
        val index = SmartMatchIndex(listOf(song))
        assertEquals(listOf(song), index.candidates(request.copy(title = song.title, artist = song.artist), true))
        assertTrue(match(local().copy(title = "Track Test")).isEmpty())
        assertTrue(match(local().copy(artist = "Another Artist")).isEmpty())
    }

    @Test fun rejectsUnknownAndOutOfRangeDurations() {
        for (duration in listOf(-1L, 0L, 177L, 183L, Long.MAX_VALUE)) assertTrue(match(local().copy(durationSeconds = duration)).isEmpty())
        for (duration in listOf(178L, 182L)) assertEquals(1, match(local().copy(durationSeconds = duration)).size)
        val unknown = local().copy(artist = "<unknown>")
        assertTrue(SmartMatchIndex(listOf(unknown)).candidates(request.copy(artist = unknown.artist), true).isEmpty())
    }

    @Test fun losslessPreferenceDoesNotTreatM4aAsConfirmedLossless() {
        val exact = local()
        val flac = local("2", "FLAC").copy(durationSeconds = 181)
        val m4a = local("3", "AAC / ALAC")
        val index = SmartMatchIndex(listOf(m4a, exact, flac))
        assertEquals(flac, index.candidates(request, true).first())
        assertEquals(exact, index.candidates(request, false).first())
        assertFalse(m4a.knownLossless())
        assertTrue(local("4", "ALAC").knownLossless())
    }

    @Test fun ambiguousAlbumsDoNotOverrideAnExactRecording() {
        val other = local("2", "FLAC").copy(album = "Compilation")
        assertEquals(listOf(local()), match(local(), other))
        assertTrue(match(other, local().copy(album = "A Different Album")).isEmpty())
    }

    @Test fun ignoresRemoteFilesAndExplicitLocalSelections() {
        assertTrue(match(request, local().copy(streamUrl = "https://example.org/song"), local().copy(streamUrl = "content://other/audio/4")).isEmpty())
        val index = SmartMatchIndex(listOf(local()))
        assertTrue(index.candidates(local(), true).isEmpty())
        assertTrue(index.candidates(request.copy(extractorTier = "Offline Download"), true).isEmpty())
        assertTrue(index.candidates(request.copy(source = AudioSource.ALL), true).isEmpty())
    }

    @Test fun skipsMissingCopiesAndProbesContainerBeforePreferringLossless() = kotlinx.coroutines.runBlocking {
        val missing = local("1", "FLAC")
        val compressed = local("2")
        val container = local("3", "AAC / ALAC")
        val files = listOf(missing, compressed, container)
        val preferred = selectReadableMatch(files, true) { when (it) {
            missing -> null
            container -> it.copy(format = "ALAC")
            else -> it
        } }
        assertEquals("ALAC", preferred?.format)
        assertEquals(compressed, selectReadableMatch(files, false) { it.takeUnless { it == missing } })
        assertNull(selectReadableMatch(files, true) { null })
    }

    @Test fun capsAttemptsAndDeduplicatesLocations() {
        val tracks = (1..15).map { local(it.toString()) }
        val result = SmartMatchIndex(tracks + tracks).candidates(request, true)
        assertEquals(5, result.size)
        assertEquals(5, result.map { it.streamUrl }.distinct().size)
    }
}
