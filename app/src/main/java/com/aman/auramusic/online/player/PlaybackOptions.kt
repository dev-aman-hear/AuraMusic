package com.aman.auramusic.online.player

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import kotlin.math.*

internal fun Context.playbackOptions() = getSharedPreferences("aura_playback_options", Context.MODE_PRIVATE)
internal fun AudioDeviceInfo.bluetoothOutput() = isSink && type in listOf(
    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_BLE_SPEAKER)
internal fun AudioManager.headphones() = getDevices(AudioManager.GET_DEVICES_OUTPUTS).any {
    it.bluetoothOutput() && it.type != AudioDeviceInfo.TYPE_BLE_SPEAKER ||
        it.type in listOf(AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_USB_HEADSET)
}

internal val EQ_BAND_FREQUENCIES_HZ = intArrayOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)

internal class StereoProcessor : BaseAudioProcessor() {
    @Volatile var normalize = false
    @Volatile var rotate = false
    @Volatile var depth = 65
    @Volatile var frequency = 10
    @Volatile var bass = 0
    @Volatile var middle = 0
    @Volatile var treble = 0
    @Volatile private var bandGainsDb: IntArray = IntArray(EQ_BAND_FREQUENCIES_HZ.size)
    @Volatile private var coeffsDirty = true

    fun setBands(gainsDb: IntArray) {
        val next = IntArray(EQ_BAND_FREQUENCIES_HZ.size) { i ->
            gainsDb.getOrElse(i) { 0 }.coerceIn(-12, 12)
        }
        bandGainsDb = next
        coeffsDirty = true
    }

    fun getBands(): IntArray = bandGainsDb.copyOf()

    private val low = DoubleArray(2)
    private val body = DoubleArray(2)
    private var phase = 0.0
    private var gain = 1.0

    // Per-band RBJ peaking biquad coefficients (b0, b1, b2, a1, a2) and delay states (z1, z2 per channel)
    private val numBands = EQ_BAND_FREQUENCIES_HZ.size
    private val b0 = DoubleArray(numBands) { 1.0 }
    private val b1 = DoubleArray(numBands)
    private val b2 = DoubleArray(numBands)
    private val a1 = DoubleArray(numBands)
    private val a2 = DoubleArray(numBands)
    private val z1 = Array(2) { DoubleArray(numBands) }
    private val z2 = Array(2) { DoubleArray(numBands) }
    private var lastSampleRate = 0

    private fun updateBiquadCoeffs(sampleRate: Int, gains: IntArray) {
        if (sampleRate <= 0) return
        val q = 1.414
        for (i in 0 until numBands) {
            val db = gains[i]
            if (db == 0) {
                b0[i] = 1.0; b1[i] = 0.0; b2[i] = 0.0; a1[i] = 0.0; a2[i] = 0.0
                continue
            }
            val a = 10.0.pow(db / 40.0)
            val freq = EQ_BAND_FREQUENCIES_HZ[i].toDouble().coerceAtMost(sampleRate * 0.45)
            val w0 = 2.0 * PI * freq / sampleRate
            val cosW0 = cos(w0)
            val alpha = sin(w0) / (2.0 * q)
            val a0 = 1.0 + alpha / a
            b0[i] = (1.0 + alpha * a) / a0
            b1[i] = (-2.0 * cosW0) / a0
            b2[i] = (1.0 - alpha * a) / a0
            a1[i] = (-2.0 * cosW0) / a0
            a2[i] = (1.0 - alpha / a) / a0
        }
        lastSampleRate = sampleRate
        coeffsDirty = false
    }

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat =
        if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT && inputAudioFormat.channelCount in 1..2)
            inputAudioFormat else AudioFormat.NOT_SET

    override fun onFlush() {
        gain = 1.0
        phase = 0.0
        low.fill(0.0)
        body.fill(0.0)
        z1[0].fill(0.0); z1[1].fill(0.0)
        z2[0].fill(0.0); z2[1].fill(0.0)
    }

    override fun queueInput(input: java.nio.ByteBuffer) {
        val out = replaceOutputBuffer(input.remaining())
        val stereo = inputAudioFormat.channelCount == 2
        val pan = rotate && stereo
        val level = normalize
        val bands = bandGainsDb
        val hasBandEq = bands.any { it != 0 }
        val legacyEq = !hasBandEq && (bass != 0 || middle != 0 || treble != 0)
        if (!pan && !level && !hasBandEq && !legacyEq) {
            out.put(input).flip()
            gain = 1.0
            return
        }
        if (hasBandEq && (coeffsDirty || lastSampleRate != inputAudioFormat.sampleRate)) {
            updateBiquadCoeffs(inputAudioFormat.sampleRate, bands)
        }
        val step = 2 * PI * frequency / (100.0 * inputAudioFormat.sampleRate)
        val width = depth / 100.0
        val release = 1.0 / inputAudioFormat.sampleRate
        val bassGain = 10.0.pow(bass / 20.0)
        val midGain = 10.0.pow(middle / 20.0)
        val highGain = 10.0.pow(treble / 20.0)
        val a = 1 - exp(-2 * PI * 240 / inputAudioFormat.sampleRate)
        val b = 1 - exp(-2 * PI * 4000 / inputAudioFormat.sampleRate)
        fun filtered(x: Int, channel: Int): Int {
            if (hasBandEq) {
                var s = x.toDouble()
                val sz1 = z1[channel]
                val sz2 = z2[channel]
                for (i in 0 until numBands) {
                    if (bands[i] == 0) continue
                    val y = b0[i] * s + sz1[i]
                    sz1[i] = b1[i] * s - a1[i] * y + sz2[i]
                    sz2[i] = b2[i] * s - a2[i] * y
                    s = y
                }
                return s.roundToInt().coerceIn(-32768, 32767)
            }
            if (!legacyEq) return x
            low[channel] += a * (x - low[channel])
            body[channel] += b * (x - body[channel])
            return (low[channel] * bassGain + (body[channel] - low[channel]) * midGain +
                (x - body[channel]) * highGain).roundToInt().coerceIn(-32768, 32767)
        }
        while (input.remaining() >= inputAudioFormat.bytesPerFrame) {
            val left = filtered(input.short.toInt(), 0)
            val right = if (stereo) filtered(input.short.toInt(), 1) else left
            val peak = max(abs(left), abs(right))
            gain = if (level) min(gain + release, min(1.0, 24000.0 / max(1, peak))) else 1.0
            val balance = if (pan) sin(phase) * width else 0.0
            if (pan) phase = (phase + step) % (2 * PI)
            out.putShort((left * gain * (1 - max(0.0, balance))).toInt().toShort())
            if (stereo) out.putShort((right * gain * (1 + min(0.0, balance))).toInt().toShort())
        }
        out.flip()
    }
}
