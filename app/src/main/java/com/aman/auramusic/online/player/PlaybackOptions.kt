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

internal class StereoProcessor : BaseAudioProcessor() {
    @Volatile var normalize = false
    @Volatile var rotate = false
    @Volatile var depth = 65
    @Volatile var frequency = 10
    @Volatile var bass = 0
    @Volatile var middle = 0
    @Volatile var treble = 0
    private val low = DoubleArray(2)
    private val body = DoubleArray(2)
    private var phase = 0.0
    private var gain = 1.0
    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat =
        if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT && inputAudioFormat.channelCount in 1..2)
            inputAudioFormat else AudioFormat.NOT_SET

    override fun onFlush() { gain = 1.0; phase = 0.0; low.fill(0.0); body.fill(0.0) }

    override fun queueInput(input: java.nio.ByteBuffer) {
        val out = replaceOutputBuffer(input.remaining())
        val stereo = inputAudioFormat.channelCount == 2
        val pan = rotate && stereo
        val level = normalize
        val eq = bass != 0 || middle != 0 || treble != 0
        if (!pan && !level && !eq) {
            out.put(input).flip()
            gain = 1.0
            return
        }
        val step = 2 * PI * frequency / (100.0 * inputAudioFormat.sampleRate)
        val width = depth / 100.0
        val release = 1.0 / inputAudioFormat.sampleRate
        val bassGain = 10.0.pow(bass/20.0)
        val midGain = 10.0.pow(middle/20.0)
        val highGain = 10.0.pow(treble/20.0)
        val a = 1 - exp(-2 * PI * 240 / inputAudioFormat.sampleRate)
        val b = 1 - exp(-2 * PI * 4000 / inputAudioFormat.sampleRate)
        fun filtered(x: Int, channel: Int): Int {
            if (!eq) return x
            low[channel] += a * (x - low[channel])
            body[channel] += b * (x - body[channel])
            return (low[channel]*bassGain + (body[channel]-low[channel])*midGain +
                (x-body[channel])*highGain).roundToInt().coerceIn(-32768,32767)
        }
        while (input.remaining() >= inputAudioFormat.bytesPerFrame) {
            val left = filtered(input.short.toInt(),0)
            val right = if (stereo) filtered(input.short.toInt(),1) else left
            val peak = max(abs(left),abs(right))
            gain = if (level) min(gain + release, min(1.0, 24000.0/max(1,peak))) else 1.0
            val balance = if (pan) sin(phase) * width else 0.0
            if (pan) phase = (phase + step) % (2 * PI)
            out.putShort((left * gain * (1 - max(0.0,balance))).toInt().toShort())
            if (stereo) out.putShort((right * gain * (1 + min(0.0,balance))).toInt().toShort())
        }
        out.flip()
    }
}
