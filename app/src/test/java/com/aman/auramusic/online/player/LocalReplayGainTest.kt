package com.aman.auramusic.online.player

import org.junit.Assert.assertEquals
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class LocalReplayGainTest {
    private fun int(value: Int) = ByteBuffer.allocate(4).putInt(value).array()
    private fun little(value: Int) = int(value).reversedArray()
    private fun read(bytes: ByteArray) = readReplayGainHeader(bytes.inputStream())
    private val field = "REPLAYGAIN_TRACK_GAIN=-6.25 dB".toByteArray()
    private val comments = little(0) + little(1) + little(field.size) + field

    @Test fun flacSkipsStreamInfoAndStopsBeforeAudio() {
        val data = "fLaC".toByteArray() + int(34) + ByteArray(34) + int(0x84000000.toInt() or comments.size) + comments
        val stream = (data + ByteArray(200)).inputStream()
        assertEquals(ReplayGainTags(trackGain = -6.25), readReplayGainHeader(stream))
        assertEquals(200, stream.available())
        for (length in data.indices) assertEquals(ReplayGainTags(), read(data.copyOf(length)))
    }

    private fun page(flags: Int, vararg segments: ByteArray): ByteArray {
        val header = ByteBuffer.allocate(27).order(ByteOrder.LITTLE_ENDIAN)
            .put("OggS".toByteArray()).put(0).put(flags.toByte()).putLong(0).putInt(1)
            .putInt(0).putInt(0).put(segments.size.toByte()).array()
        return header + segments.map { it.size.toByte() }.toByteArray() + segments.reduce { a, b -> a + b }
    }

    @Test fun opusCommentSpansPagesAndVorbisSharesPage() {
        val opus = "OpusTags".toByteArray() + little(260) + ByteArray(260) + comments.copyOfRange(4, comments.size)
        val data = page(2, "OpusHead".toByteArray(), opus.copyOf(255)) + page(1, opus.copyOfRange(255, opus.size))
        assertEquals(ReplayGainTags(trackGain = -6.25), read(data))
        val vorbis = page(2, "\u0001vorbis".toByteArray(), "\u0003vorbis".toByteArray() + comments)
        assertEquals(ReplayGainTags(trackGain = -6.25), read(vorbis))
    }

    @Test fun readsId3UserTextAfterArtworkInBothVersions() {
        for (version in 3..4) {
            fun size(n: Int) = int((n shr 7 shl 8) or (n and 127))
            fun frame(id: String, bytes: ByteArray): ByteArray {
                val length = if (version == 4) size(bytes.size) else int(bytes.size)
                return id.toByteArray() + length + byteArrayOf(0, 0) + bytes
            }
            val peak = byteArrayOf(1) + "REPLAYGAIN_ALBUM_PEAK\u0000\uFEFF0.98\u0000".toByteArray(Charsets.UTF_16)
            val gain = byteArrayOf(3) + "replaygain_track_gain\u0000-6.25 dB".toByteArray()
            val frames = frame("APIC", ByteArray(300)) + frame("TXXX", peak) + frame("TXXX", gain)
            val data = "ID3".toByteArray() + byteArrayOf(version.toByte(), 0, 0) + size(frames.size) + frames
            assertEquals(ReplayGainTags(trackGain = -6.25, albumPeak = 0.98), read(data))
        }
    }

    @Test fun rejectsInvalidLengthsAndFakeCommentMarkers() {
        assertEquals(ReplayGainTags(), read("fLaC".toByteArray() + int(0x04ffffff)))
        assertEquals(ReplayGainTags(), read("fLaC".toByteArray() + int(0x04000008) + little(Int.MAX_VALUE) + little(1)))
        assertEquals(ReplayGainTags(), read("ID3\u0004".toByteArray() + byteArrayOf(0, 0) + int(-1)))
        assertEquals(ReplayGainTags(), read(page(2, "OpusHead".toByteArray(), "junkOpusTags".toByteArray() + comments)))
    }
}
