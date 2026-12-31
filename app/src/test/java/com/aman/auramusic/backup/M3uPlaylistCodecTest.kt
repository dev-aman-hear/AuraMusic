package com.aman.auramusic.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class M3uPlaylistCodecTest {
    @Test
    fun encodeAndDecodeRoundTripPreservesMetadata() {
        val entries = listOf(
            M3uEntry("Midnight City", "M83", 243L, "content://media/external/audio/media/10", "Hurry Up"),
            M3uEntry("Solo Track", "", 0L, "/storage/Music/solo.flac", "")
        )
        val encoded = M3uPlaylistCodec.encode("Night Drive", entries)
        assertTrue(encoded.startsWith("#EXTM3U\n#PLAYLIST:Night Drive\n"))

        val (name, decoded) = M3uPlaylistCodec.decode(encoded)
        assertEquals("Night Drive", name)
        assertEquals(2, decoded.size)
        assertEquals(entries[0], decoded[0])
        assertEquals("Solo Track", decoded[1].title)
        assertEquals(-1L, decoded[1].durationSeconds)
    }

    @Test
    fun encodeStripsControlCharactersToPreventHeaderInjection() {
        val entries = listOf(
            M3uEntry("Safe\r\n#EXTINF:1,Evil", "Art\u0007ist", 120L, "/music/a.mp3\n/music/b.mp3", "Alb\rum")
        )
        val encoded = M3uPlaylistCodec.encode("List\r\n#PLAYLIST:Injected", entries)
        assertEquals(1, encoded.lines().count { it.startsWith("#PLAYLIST:") })
        assertEquals(1, encoded.lines().count { it.startsWith("#EXTINF:") })
        assertFalse(encoded.contains("\r"))
    }

    @Test
    fun decodeHandlesBomCrlfMalformedLinesAndEntryCap() {
        val raw = "\uFEFF#EXTM3U\r\n#PLAYLIST:Mix\r\n#EXTINF:badNoComma\r\n#EXT-UNKNOWN:1\r\n/music/track_one.mp3\r\n\r\n/music/bare_file.flac\r\n"
        val (name, entries) = M3uPlaylistCodec.decode(raw)
        assertEquals("Mix", name)
        assertEquals(2, entries.size)
        assertEquals(-1L, entries[0].durationSeconds)
        assertEquals("track_one", entries[0].title)
        assertEquals("bare_file", entries[1].title)

        val (_, commaEntries) = M3uPlaylistCodec.decode("#EXTINF:bad,FallbackTitle\n/music/t.mp3\n")
        assertEquals(-1L, commaEntries[0].durationSeconds)
        assertEquals("FallbackTitle", commaEntries[0].title)

        val (emptyName, emptyEntries) = M3uPlaylistCodec.decode("")
        assertNull(emptyName)
        assertTrue(emptyEntries.isEmpty())

        val oversized = buildString {
            append("#EXTM3U\n")
            repeat(M3uPlaylistCodec.MAX_ENTRIES + 50) { i ->
                append("/music/track_").append(i).append(".mp3\n")
            }
        }
        assertEquals(M3uPlaylistCodec.MAX_ENTRIES, M3uPlaylistCodec.decode(oversized).second.size)
    }
}
