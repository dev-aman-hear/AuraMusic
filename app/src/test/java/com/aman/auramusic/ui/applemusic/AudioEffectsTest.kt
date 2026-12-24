package com.aman.auramusic.ui.applemusic
import com.aman.auramusic.online.player.StereoProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.C
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Test
import org.junit.Assert.*

class AudioEffectsTest {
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
