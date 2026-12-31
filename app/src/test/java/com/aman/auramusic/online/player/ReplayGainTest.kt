package com.aman.auramusic.online.player

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import org.junit.Assert.*
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.pow

class ReplayGainTest {
    private val tags = ReplayGainTags(-6.0, .75, -3.0, .95)

    @Test fun parsesSignedTagValuesAndMixedCase() {
        assertEquals(tags, parseReplayGain(listOf(
            "ReplayGain_Track_Gain" to " -6.0 dB ", "REPLAYGAIN_TRACK_PEAK" to ".750",
            "replaygain_album_gain" to "-3DB", "REPLAYGAIN_ALBUM_PEAK" to "0.95000"
        )))
        assertEquals(2.3, parseReplayGain(listOf("REPLAYGAIN_TRACK_GAIN" to "+2.3 dB")).trackGain!!, .0001)
    }

    @Test fun ignoresMalformedTagsAndUsesLargestDuplicatePeak() {
        for (bad in listOf("NaN", "Infinity", "-100", "1.2junk", "1e20", "0x1.0p0", "1".repeat(200))) {
            assertEquals(ReplayGainTags(), parseReplayGain(listOf("REPLAYGAIN_TRACK_GAIN" to bad)))
        }
        val result = parseReplayGain(listOf("REPLAYGAIN_TRACK_PEAK" to "0", "REPLAYGAIN_TRACK_PEAK" to "1.03",
            "REPLAYGAIN_TRACK_PEAK" to "0.4", "R128_TRACK_GAIN" to "12"))
        assertEquals(ReplayGainTags(trackPeak = 1.03), result)
    }

    @Test fun offAndMissingGainNeverApplyTrim() {
        assertEquals(0.0, replayGainDb(tags, ReplayMode.OFF, 10, false), 0.0)
        assertEquals(0.0, replayGainDb(ReplayGainTags(), ReplayMode.ALBUM, 12, true), 0.0)
        assertEquals(0.0, replayGainDb(ReplayGainTags(albumGain = -5.0), ReplayMode.TRACK, 3, false), 0.0)
    }

    @Test fun albumPrefersAlbumGainAndFallsBackToTrack() {
        assertEquals(-3.0, replayGainDb(tags, ReplayMode.ALBUM, 0, true), .001)
        assertEquals(-6.0, replayGainDb(tags, ReplayMode.TRACK, 0, true), .001)
        assertEquals(-4.0, replayGainDb(tags.copy(albumGain = null), ReplayMode.ALBUM, 2, true), .001)
    }

    @Test fun protectionUsesLinearPeakAndNeverBoostsUnknownPeaks() {
        val quiet = ReplayGainTags(9.0, .5, 9.0, .8)
        assertEquals(6.0206, replayGainDb(quiet, ReplayMode.TRACK, 0, true), .001)
        assertEquals(1.9382, replayGainDb(quiet, ReplayMode.ALBUM, 0, true), .001)
        assertEquals(0.0, replayGainDb(quiet.copy(trackPeak = null), ReplayMode.TRACK, 2, true), .001)
        assertEquals(-6.0206, replayGainDb(quiet.copy(trackPeak = 2.0), ReplayMode.TRACK, 0, true), .001)
        assertEquals(11.0, replayGainDb(quiet, ReplayMode.TRACK, 2, false), .001)
    }

    @Test fun protectionCanAttenuateBeyondNativePreampRange() {
        val db = replayGainDb(ReplayGainTags(0.0, 16.0), ReplayMode.TRACK, 0, true)
        assertEquals(-24.0824, db, .0001)
        assertEquals(1.0, 16 * 10.0.pow(db / 20), .00001)
        val combined = db - 9.0
        val nativeScale = 10.0.pow(-20.0 / 20) * vlcOutputScale(combined.toFloat())
        assertEquals(10.0.pow(combined / 20), nativeScale, .00001)
        assertEquals(1.0, vlcOutputScale(-20f), .0)
        assertEquals(1.0, vlcOutputScale(6f), .0)
    }

    @Test fun extremeValuesAreBounded() {
        assertEquals(12.0, replayGainDb(ReplayGainTags(50.0), ReplayMode.TRACK, 500, false), .001)
        assertEquals(-20.0, replayGainDb(ReplayGainTags(-50.0), ReplayMode.TRACK, -500, false), .001)
        assertEquals(0.0, replayGainDb(ReplayGainTags(Double.NaN), ReplayMode.TRACK, 0, false), 0.0)
    }

    @Test fun pcmAttenuatesBoostsAndResetsWithoutChangingStereoBalance() {
        val processor = StereoProcessor()
        processor.configure(AudioFormat(48000, 2, C.ENCODING_PCM_16BIT))
        processor.flush()
        fun process(db: Double): List<Int> {
            processor.setReplayGain(db)
            val buffer = ByteBuffer.allocateDirect(8).order(ByteOrder.nativeOrder())
            buffer.putShort(12000).putShort(-6000).putShort(30000).putShort(-30000)
            buffer.flip()
            processor.queueInput(buffer)
            val output = processor.output
            return List(4) { output.short.toInt() }
        }
        assertEquals(listOf(6000, -3000, 15000, -15000), process(-6.0206))
        assertEquals(listOf(24000, -12000, 32767, -32768), process(6.0206))
        assertEquals(listOf(12000, -6000, 30000, -30000), process(0.0))
        processor.normalize = true
        assertTrue(process(12.0).all { kotlin.math.abs(it) <= 24000 })
    }
}
