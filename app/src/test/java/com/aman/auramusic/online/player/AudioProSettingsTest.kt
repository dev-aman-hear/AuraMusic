package com.aman.auramusic.online.player

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import com.aman.auramusic.playback.shouldUseVlcPcm
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.*
import org.junit.Test

class AudioProSettingsTest {
    private val full = AudioProSettings(true, listOf(ProBand(20, -12, .3f), ProBand(20000, 12, 10f),
        ProBand(777, -3, 1.2f), ProBand(2200), ProBand(6000, 6)), 0, 77, 160, 50, -12, 12, false)

    @Test fun portablePresetIncludesAllFieldsAndStaysSmall() {
        for (preset in listOf(AUDIO_PRO_OFF, full, full.copy(enabled = false))) {
            val json = encodeAudioPro(preset)
            assertTrue(json.length < 4096)
            assertEquals(preset, decodeAudioPro(json))
        }
    }

    @Test fun rejectsOutOfRangeDuplicateIncompleteAndUntrustedFields() {
        val raw = encodeAudioPro(full)
        for (invalid in listOf("", "[]", "{}", raw.dropLast(1), raw + raw, raw + " ".repeat(4096),
            raw.replace("\"auraAudioPro\":1", "\"auraAudioPro\":2"), raw.replace("\"enabled\":true", "\"enabled\":\"true\""),
            raw.replace("\"width\":160", "\"width\":161"), raw.replace("\"width\":160", "\"width\":0,\"width\":80"),
            raw.replace("[20,-12,0.3]", "[19,-12,0.3]"), raw.replace("[20,-12,0.3]", "[20,-13,0.3]"),
            raw.replace("[20,-12,0.3]", "[20,-12,1e999]"), raw.replace("[20,-12,0.3],", ""),
            raw.replace("[20,-12,0.3]", "[20,-12,NaN]"), raw.replace("\"protect\"", "\"url\""))) {
            assertNull(invalid.take(200), decodeAudioPro(invalid))
        }
    }

    @Test fun losslessBypassDoesNotRewriteSettings() {
        assertFalse(AUDIO_PRO_OFF.active)
        assertFalse(full.forTrack(true, true).active)
        assertSame(full, full.forTrack(false, true))
        assertSame(full, full.forTrack(true, false))
        assertFalse(AudioProSettings(enabled = true, protect = false).active)
        assertTrue(AudioProSettings(enabled = true).active)
    }

    @Test fun decodedMimeTakesPrecedenceOverAmbiguousLocalLabels() {
        assertFalse(decodedLossless("audio/mp4a-latm", true))
        assertTrue(decodedLossless("audio/alac", false))
        assertTrue(decodedLossless("audio/flac", false))
        assertTrue(decodedLossless(null, true))
        assertFalse(decodedLossless("audio/mp4", false))
    }

    @Test fun vlcNeedsSupportedHealthyPcmForPro() {
        fun route(available: Boolean, failed: Boolean, active: Boolean) =
            shouldUseVlcPcm(false, false, false, false, false, available, failed, active)
        assertTrue(route(true, false, true))
        assertFalse(route(true, false, false))
        assertFalse(route(false, false, true))
        assertFalse(route(true, true, true))
    }

    @Test fun media3AppliesLiveTrimsAndReturnsToBitExactBypass() {
        val processor = StereoProcessor()
        processor.configure(AudioFormat(48000, 2, C.ENCODING_PCM_16BIT))
        processor.flush()
        fun frame(): Pair<Int, Int> {
            val input = ByteBuffer.allocateDirect(4).order(ByteOrder.nativeOrder())
            input.putShort(24000).putShort(-12000).flip()
            processor.queueInput(input)
            val output = processor.output
            return output.short.toInt() to output.short.toInt()
        }
        assertEquals(24000 to -12000, frame())
        processor.audioPro = AudioProSettings(enabled = true, left = 25, right = 0)
        assertEquals(6000 to 0, frame())
        processor.audioPro = AUDIO_PRO_OFF
        assertEquals(24000 to -12000, frame())
        processor.setReplayGain(12.0)
        processor.audioPro = AudioProSettings(enabled = true)
        val limited = frame()
        assertTrue(limited.first in 32111..32113)
        assertEquals(-limited.first / 2, limited.second)
    }
}
