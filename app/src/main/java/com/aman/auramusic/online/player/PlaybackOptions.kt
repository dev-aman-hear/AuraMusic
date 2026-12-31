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

internal data class EqPreviewState(
    val bands: List<Int>,
    val preampDb: Float
) {
    val normalizedBands: List<Int> = List(EQ_BAND_FREQUENCIES_HZ.size) { i ->
        bands.getOrElse(i) { 0 }.coerceIn(-12, 12)
    }
    val normalizedPreampDb: Float = if (preampDb.isFinite()) preampDb.coerceIn(-12f, 0f) else 0f

    override fun equals(other: Any?): Boolean =
        other is EqPreviewState &&
            normalizedBands == other.normalizedBands &&
            normalizedPreampDb == other.normalizedPreampDb

    override fun hashCode(): Int = 31 * normalizedBands.hashCode() + normalizedPreampDb.hashCode()
}

internal val FLAT_EQ_PREVIEW = EqPreviewState(List(EQ_BAND_FREQUENCIES_HZ.size) { 0 }, 0f)

internal fun resolveEffectiveEq(
    useEq: Boolean,
    preview: EqPreviewState?,
    storedBands: List<Int>,
    storedPreampDb: Float
): Pair<List<Int>, Float> {
    if (!useEq) return List(EQ_BAND_FREQUENCIES_HZ.size) { 0 } to 0f
    return if (preview != null) {
        preview.normalizedBands to preview.normalizedPreampDb
    } else {
        val bands = List(EQ_BAND_FREQUENCIES_HZ.size) { i -> storedBands.getOrElse(i) { 0 }.coerceIn(-12, 12) }
        val preamp = if (storedPreampDb.isFinite()) storedPreampDb.coerceIn(-12f, 0f) else 0f
        bands to preamp
    }
}

internal fun eqMode(prefs: android.content.SharedPreferences, prefix: String = "") =
    prefs.getString(prefix + "eq_view_mode", null)?.takeIf { it in listOf("orbit", "sliders", "circular") }
        ?: if (prefs.getBoolean(prefix + "eq_circular_view", true)) "circular" else "sliders"

internal fun losslessAudio(path: String, description: String = ""): Boolean {
    val ext = path.substringBefore('?').substringAfterLast('.', "").lowercase()
    val codecs = setOf("flac", "alac", "wav", "wave", "aiff", "aif", "ape", "dsf", "dff", "wv", "pcm", "lossless")
    return ext in codecs || description.lowercase().split(Regex("[^a-z0-9]+")).any { it in codecs }
}

internal fun decodedLossless(mime: String?, fallback: Boolean): Boolean = when (mime?.lowercase()) {
    "audio/flac", "audio/x-flac", "audio/alac", "audio/x-alac", "audio/raw", "audio/wav", "audio/x-wav" -> true
    "audio/mp4a-latm", "audio/aac", "audio/opus", "audio/mpeg", "audio/vorbis" -> false
    else -> fallback
}

internal fun android.content.SharedPreferences.useEq(lossless: Boolean, prefix: String = "") =
    getBoolean(prefix + "equalizer", false) && !(lossless && getBoolean(prefix + "eq_bypass_lossless", false))

internal fun android.content.SharedPreferences.eqPreamp(prefix: String = "") =
    getFloat(prefix + "eq_preamp_" + eqMode(this, prefix), 0f).coerceIn(-12f, 0f)

internal fun loadEqBands(prefs: android.content.SharedPreferences, prefix: String = ""): List<Int> {
    val saved = prefs.getString(prefix + "eq_bands", null)?.split(",")
    if (saved?.size == EQ_BAND_FREQUENCIES_HZ.size) {
        val bands = saved.mapNotNull { it.trim().toIntOrNull()?.coerceIn(-12, 12) }
        if (bands.size == saved.size) return bands
    }
    val b = prefs.getInt(prefix + "bass", 0).coerceIn(-12, 12)
    val m = prefs.getInt(prefix + "middle", 0).coerceIn(-12, 12)
    val t = prefs.getInt(prefix + "treble", 0).coerceIn(-12, 12)
    return listOf(b, b, b, (b + m) / 2, m, m, (m + t) / 2, t, t, t)
}

// VLC uses different center frequencies. Interpolate by octave, not band index.
internal fun equalizerGainAt(bands: List<Int>, hz: Float): Float {
    val centers = EQ_BAND_FREQUENCIES_HZ
    val high = centers.indexOfFirst { it >= hz }
    if (high < 0) return bands.last().toFloat()
    if (high == 0) return bands.first().toFloat()
    val low = high - 1
    val fraction = kotlin.math.ln(hz / centers[low]) /
        kotlin.math.ln(centers[high].toFloat() / centers[low])
    return bands[low] + fraction * (bands[high] - bands[low])
}

internal class StereoProcessor : BaseAudioProcessor() {
    @Volatile var audioPro: AudioProSettings = AUDIO_PRO_OFF
    private val proDsp = AudioProDsp()
    private class Curve(val gains: IntArray, val preamp: Float, val correction: Boolean)
    @Volatile private var curve = Curve(IntArray(EQ_BAND_FREQUENCIES_HZ.size), 0f, false)
    var preampDb: Float
        get() = curve.preamp
        set(value) { curve = Curve(curve.gains, value, curve.correction) }
    @Volatile private var replayScale = 1.0
    fun setReplayGain(db: Double) {
        replayScale = if (db.isFinite()) 10.0.pow(db.coerceIn(-25.0, 12.0) / 20.0) else 1.0
    }
    @Volatile var normalize = false
    @Volatile var rotate = false
    @Volatile var depth = 65
    @Volatile var frequency = 10
    @Volatile var bass = 0
    @Volatile var middle = 0
    @Volatile var treble = 0
    private var appliedCurve: Curve? = null
    private val effectiveBands = IntArray(EQ_BAND_FREQUENCIES_HZ.size)

    fun setBands(gainsDb: IntArray, preamp: Float = preampDb, correction: Boolean = false) {
        val next = IntArray(EQ_BAND_FREQUENCIES_HZ.size) { i ->
            gainsDb.getOrElse(i) { 0 }.coerceIn(-12, 12)
        }
        val previous = curve
        if (previous.gains.contentEquals(next) && previous.preamp == preamp && previous.correction == correction) return
        curve = Curve(next, preamp, correction)
    }

    fun getBands(): IntArray = curve.gains.copyOf()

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
    }

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat =
        if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT && inputAudioFormat.channelCount in 1..2)
            inputAudioFormat else AudioFormat.NOT_SET

    override fun onFlush() {
        proDsp.reset()
        gain = 1.0
        phase = 0.0
        low.fill(0.0)
        body.fill(0.0)
        z1[0].fill(0.0); z1[1].fill(0.0)
        z2[0].fill(0.0); z2[1].fill(0.0)
    }

    override fun queueInput(input: java.nio.ByteBuffer) {
        // Media3 can pass its shared empty buffer while draining the pipeline.
        if (!input.hasRemaining()) return
        val out = replaceOutputBuffer(input.remaining())
        val stereo = inputAudioFormat.channelCount == 2
        val pan = rotate && stereo
        val level = normalize
        val replay = replayScale
        val current = curve
        val sampleRate = inputAudioFormat.sampleRate
        val pro = audioPro
        proDsp.configure(pro, sampleRate)
        val bands = effectiveBands
        if (appliedCurve !== current || lastSampleRate != sampleRate) {
            for (i in bands.indices) {
                val next = if (current.correction && EQ_BAND_FREQUENCIES_HZ[i] > sampleRate * .45) 0 else current.gains[i]
                if (next != bands[i] && (current.correction || appliedCurve?.correction == true)) {
                    for (channel in 0..1) {
                        z1[channel][i] = 0.0
                        z2[channel][i] = 0.0
                    }
                }
                bands[i] = next
            }
            updateBiquadCoeffs(sampleRate, bands)
            appliedCurve = current
        }
        val hasBandEq = bands.any { it != 0 }
        val legacyEq = !hasBandEq && (bass != 0 || middle != 0 || treble != 0)
        if (!pro.active && replay == 1.0 && !pan && !level && !hasBandEq && !legacyEq) {
            out.put(input).flip()
            gain = 1.0
            return
        }
        val preamp = if (hasBandEq) replay * 10.0.pow(current.preamp / 20.0) else replay
        val step = 2 * PI * frequency / (100.0 * inputAudioFormat.sampleRate)
        val width = depth / 100.0
        val release = 1.0 / inputAudioFormat.sampleRate
        val bassGain = 10.0.pow(bass / 20.0)
        val midGain = 10.0.pow(middle / 20.0)
        val highGain = 10.0.pow(treble / 20.0)
        val a = 1 - exp(-2 * PI * 240 / inputAudioFormat.sampleRate)
        val b = 1 - exp(-2 * PI * 4000 / inputAudioFormat.sampleRate)
        fun quantize(value: Double) = if (pro.active) value else value.roundToInt().coerceIn(-32768, 32767).toDouble()
        fun filtered(x: Int, channel: Int): Double {
            if (hasBandEq) {
                var s = x * preamp
                val sz1 = z1[channel]
                val sz2 = z2[channel]
                for (i in 0 until numBands) {
                    if (bands[i] == 0) continue
                    val y = b0[i] * s + sz1[i]
                    sz1[i] = b1[i] * s - a1[i] * y + sz2[i]
                    sz2[i] = b2[i] * s - a2[i] * y
                    s = y
                }
                return quantize(s)
            }
            if (!legacyEq) return if (replay == 1.0) x.toDouble() else quantize(x * replay)
            low[channel] += a * (x - low[channel])
            body[channel] += b * (x - body[channel])
            return quantize(replay * (low[channel] * bassGain + (body[channel] - low[channel]) * midGain +
                (x - body[channel]) * highGain))
        }
        while (input.remaining() >= inputAudioFormat.bytesPerFrame) {
            var left = filtered(input.short.toInt(), 0)
            var right = if (stereo) filtered(input.short.toInt(), 1) else left
            if (pro.active) {
                proDsp.process(left / 32768.0, right / 32768.0, stereo)
                left = (proDsp.left * 32768.0).coerceIn(-32768.0, 32767.0)
                right = (proDsp.right * 32768.0).coerceIn(-32768.0, 32767.0)
            }
            val peak = max(abs(left), abs(right))
            gain = if (level) min(gain + release, min(1.0, 24000.0 / max(1.0, peak))) else 1.0
            val balance = if (pan) sin(phase) * width else 0.0
            if (pan) phase = (phase + step) % (2 * PI)
            out.putShort((left * gain * (1 - max(0.0, balance))).toInt().toShort())
            if (stereo) out.putShort((right * gain * (1 + min(0.0, balance))).toInt().toShort())
        }
        out.flip()
    }
}
