package com.aman.auramusic.online.player

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class AutoEqTest {
    private val line = "Example\tFixture\t-5\t0,1,2,3,4,5,0,-1,-2,-3"

    @Test fun catalogIsUniqueAndFitsBothPlayers() {
        val file = File("src/main/assets/$AUTO_EQ_CATALOG")
        val models = mutableSetOf<String>()
        file.forEachLine { text ->
            val curve = requireNotNull(AutoEqCurve.parse(text)) { text }
            assertTrue(models.add(curve.model))
            assertEquals(text, curve.encode())
            assertTrue(curve.bands.any { it != 0 })
            assertTrue(curve.bands.max() + curve.preamp <= 0)
        }
        assertEquals(6033, models.size)
        assertTrue(models.containsAll(listOf("Sony WH-1000XM4", "Sennheiser HD 600")))
    }

    @Test fun rejectsOversizedMalformedAndUnsafeProfiles() {
        for (bad in listOf(null, "", line.repeat(20), line.dropLast(3), line.replace("-5", "-4"),
            line.replace("-5", "1"), line.replace("-3", "-13"), line.replace("-3", "NaN"), line.replace("Fixture", ""))) {
            assertNull(AutoEqCurve.parse(bad))
        }
        assertEquals(line, AutoEqCurve.parse(line)?.encode())
    }

    @Test fun lowRateCorrectionDoesNotStackUltrasonicBandsAtTheCutoff() {
        val processor = StereoProcessor()
        val curve = IntArray(10) { if (it >= 8) 9 else 0 }
        processor.setBands(curve, -10f, correction = true)
        fun firstSample(rate: Int): Int {
            processor.configure(AudioFormat(rate, 1, C.ENCODING_PCM_16BIT))
            processor.flush()
            val input = ByteBuffer.allocateDirect(256).order(ByteOrder.nativeOrder())
            repeat(128) { input.putShort(12000) }
            processor.queueInput(input.flip() as ByteBuffer)
            return processor.output.short.toInt()
        }
        assertEquals(12000, firstSample(16000))
        assertTrue(firstSample(48000) < 12000)
        assertEquals(12000, firstSample(16000))
        processor.setBands(curve, -10f, correction = false)
        assertNotEquals(12000, firstSample(16000))
    }

    @Test fun modelSearchIgnoresPunctuationAndCase() {
        assertTrue(autoEqSearchKey("Sony WH-1000XM4 (ANC Off)").contains(autoEqSearchKey("WH 1000xm4")))
        assertNotEquals(autoEqSearchKey("XM4"), autoEqSearchKey("XM5"))
    }
}
