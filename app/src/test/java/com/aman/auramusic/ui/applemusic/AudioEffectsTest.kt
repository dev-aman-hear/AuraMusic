package com.aman.auramusic.ui.applemusic
import com.aman.auramusic.online.player.StereoProcessor
import com.aman.auramusic.online.player.equalizerGainAt
import com.aman.auramusic.online.player.losslessAudio
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.C
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Test
import org.junit.Assert.*

class AudioEffectsTest {
    @Test fun losslessBypassChecksCodecAndExtension() {
        assertTrue(losslessAudio("content://media/45", "Apple Lossless (ALAC)"))
        assertTrue(losslessAudio("file:///a.FLAC?source=local"))
        assertTrue(losslessAudio("content://media/46", "audio/x-wav"))
        assertFalse(losslessAudio("/lossless/title.m4a", "AAC"))
        assertFalse(losslessAudio("track.mp3", "320 kbps"))
    }
    @Test fun orbitHeadroomDoesNotAttenuateFlatAudio() {
        val processor = StereoProcessor().apply { preampDb = -6f }
        assertEquals(30000, samples(processor).first())
        processor.setBands(IntArray(10) { -1 })
        assertTrue(samples(processor).first() < 16000)
    }
    @Test fun vlcUsesOctaveSpacingAndClampsOutsideTheCurve() {
        val gains = listOf(-10, -8, -6, -4, -2, 0, 6, 8, 10, 12)
        assertEquals(-10f, equalizerGainAt(gains, 20f), .001f)
        assertEquals(0f, equalizerGainAt(gains, 1000f), .001f)
        assertEquals(3f, equalizerGainAt(gains, 1414.214f), .001f)
        assertEquals(12f, equalizerGainAt(gains, 20000f), .001f)
    }
    private fun samples(processor: StereoProcessor): List<Int> {
        processor.configure(AudioFormat(44100,2,C.ENCODING_PCM_16BIT))
        processor.flush()
        val input = ByteBuffer.allocateDirect(4096).order(ByteOrder.nativeOrder())
        repeat(1024) { input.putShort(30000).putShort(-30000) }
        input.flip()
        processor.queueInput(input)
        val output = processor.output
        assertEquals(4096,output.remaining())
        return List(2048) { output.short.toInt() }
    }
    @Test fun emptyInputBeforeFirstFrameIsIgnored() {
        val processor = StereoProcessor()
        processor.configure(AudioFormat(44100, 2, C.ENCODING_PCM_16BIT))
        processor.flush()
        processor.queueInput(androidx.media3.common.audio.AudioProcessor.EMPTY_BUFFER)
        assertFalse(processor.output.hasRemaining())
        assertEquals(30000, samples(processor).first())
    }
    @Test fun unchangedWhenOff() {
        assertTrue(samples(StereoProcessor()).chunked(2).all { it == listOf(30000,-30000) })
    }
    @Test fun capsPeaks() {
        assertTrue(samples(StereoProcessor().apply { normalize=true }).all { kotlin.math.abs(it) <= 24000 })
    }
    @Test fun movesStereoBalance() {
        val out = samples(StereoProcessor().apply { rotate=true })
        assertTrue(out[2046] < 30000)
        assertEquals(-30000,out.last())
    }
    @Test fun reducesBass() {
        val out = samples(StereoProcessor().apply { bass = -12 })
        assertTrue(out[2046] in 7000..8000)
    }
}
