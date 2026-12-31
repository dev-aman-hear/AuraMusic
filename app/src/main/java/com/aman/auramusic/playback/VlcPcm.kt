package com.aman.auramusic.playback

import com.aman.auramusic.online.player.AUDIO_PRO_OFF
import com.aman.auramusic.online.player.AudioProDsp
import android.content.Context
import android.media.*
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.annotation.Keep
import com.aman.auramusic.online.player.headphones
import com.aman.auramusic.online.player.playbackOptions
import org.videolan.libvlc.MediaPlayer
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.*

internal fun alignPcmBufferSize(minBytes: Int, sampleRate: Int, bytesPerFrame: Int = 8): Int {
    val frame = bytesPerFrame.coerceAtLeast(1)
    val raw = max(minBytes, sampleRate * frame / 12)
    val rem = raw % frame
    val aligned = if (rem == 0) raw else raw + (frame - rem)
    return max(aligned, frame)
}

@Keep
internal class VlcPcm(
    context: Context,
    private val player: MediaPlayer,
    initialDevice: AudioDeviceInfo? = null,
    private val onRouteChanged: () -> Unit = {},
    private val onSetupFailed: () -> Unit = {}
) {
    companion object {
        private val streams = ConcurrentHashMap<Long, VlcPcm>()
        private val ids = AtomicLong()
        internal val available by lazy { runCatching { System.loadLibrary("aura_pcm") }.isSuccess }
        @JvmStatic private external fun install(player: Long, id: Long): Boolean
        @JvmStatic @Synchronized fun open(
            context: Context,
            player: MediaPlayer,
            initialDevice: AudioDeviceInfo? = null,
            onRouteChanged: () -> Unit = {},
            onSetupFailed: () -> Unit = {}
        ): VlcPcm? {
            if (!available) return null
            val sink = VlcPcm(context, player, initialDevice, onRouteChanged, onSetupFailed)
            if (!install(player.instance, sink.id)) return null
            streams[sink.id] = sink
            return sink
        }

        @JvmStatic fun dispatch(id: Long, op: Int, data: ByteBuffer?, count: Int): Int {
            val stream = streams[id] ?: return 0
            return runCatching { stream.event(op, data, count) }.getOrElse {
                Log.w("AuraPCM", "Output callback failed", it)
                0
            }
        }
    }

    private val id = ids.incrementAndGet()
    private val prefs = context.playbackOptions()
    private val manager = context.getSystemService(AudioManager::class.java)
    private val main = Handler(Looper.getMainLooper())
    private val trackLock = Object()
    @Volatile private var track: AudioTrack? = null
    @Volatile private var preferredDevice: AudioDeviceInfo? = initialDevice
    @Volatile private var closed = false
    @Volatile private var fast = false
    private var inFlight = 0
    private var releaseRequested = false
    private val staleTracks = mutableListOf<AudioTrack>()
    private var quiet = 0L
    private var phase = 0.0
    private var gain = 1.0
    @Volatile var audioPro = AUDIO_PRO_OFF
    private val proDsp = AudioProDsp()
    @Volatile private var resetPro = true
    private var samples = FloatArray(0)
    private var checkedAt = 0L
    private var headphones = false
    @Volatile var volume = 100
        set(value) {
            field = value
            val out = acquireTrack() ?: return
            try {
                runCatching { out.setVolume(value / 100f) }
            } finally {
                finishTrack()
            }
        }

    private fun acquireTrack(): AudioTrack? = synchronized(trackLock) {
        if (closed) return null
        val out = track ?: return null
        inFlight++
        out
    }

    private fun finishTrack() {
        val toRelease: List<AudioTrack>
        synchronized(trackLock) {
            inFlight--
            toRelease = if (inFlight == 0) {
                buildList {
                    if (releaseRequested || closed) {
                        track?.let { add(it); track = null }
                    }
                    if (staleTracks.isNotEmpty()) {
                        addAll(staleTracks)
                        staleTracks.clear()
                    }
                }
            } else emptyList()
            if (inFlight == 0) trackLock.notifyAll()
        }
        toRelease.forEach { runCatching { it.release() } }
    }

    fun setPreferredDevice(device: AudioDeviceInfo?): Boolean {
        preferredDevice = device
        val out = acquireTrack() ?: return true
        return try {
            val ok = runCatching { out.setPreferredDevice(device) }.getOrDefault(false)
            Log.i("AuraPCM", "setPreferredDevice id=${device?.id} type=${device?.type} ok=$ok")
            ok
        } finally {
            finishTrack()
        }
    }

    internal fun signalOutput(): SignalOutput? {
        val out = acquireTrack() ?: return null
        return try {
            out.liveOutput(audioPro.active)
        } finally {
            finishTrack()
        }
    }

    fun routedDevice(): AudioDeviceInfo? {
        val out = acquireTrack() ?: return null
        return try {
            runCatching {
                if (out.playState == AudioTrack.PLAYSTATE_PLAYING) out.routedDevice else null
            }.getOrNull()
        } finally {
            finishTrack()
        }
    }

    private fun speed(skip: Boolean) {
        if (fast == skip) return
        fast = skip
        main.post {
            if (!closed && fast == skip && !player.isReleased) player.rate = if (skip) 4f else 1f
        }
    }

    private fun event(op: Int, data: ByteBuffer?, count: Int): Int {
        if (closed) return 0
        if (op == 0) {
            val mask = AudioFormat.CHANNEL_OUT_STEREO
            val encoding = AudioFormat.ENCODING_PCM_FLOAT
            for (rate in listOf(count, 48000).distinct()) {
                val min = AudioTrack.getMinBufferSize(rate, mask, encoding)
                if (min <= 0) continue
                val output = runCatching {
                    AudioTrack.Builder().setAudioAttributes(AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                        .setAudioFormat(AudioFormat.Builder().setEncoding(encoding).setSampleRate(rate)
                            .setChannelMask(mask).build())
                        .setBufferSizeInBytes(alignPcmBufferSize(min, rate, 8)).build()
                }.getOrNull() ?: continue
                var replaced: AudioTrack? = null
                synchronized(trackLock) {
                    if (closed) {
                        runCatching { output.release() }
                        return 0
                    }
                    val previous = track
                    if (previous != null) {
                        if (inFlight == 0) replaced = previous else staleTracks.add(previous)
                    }
                    releaseRequested = false
                    resetPro = true
                    track = output
                    output.addOnRoutingChangedListener(AudioRouting.OnRoutingChangedListener {
                        if (!closed && track === output) onRouteChanged()
                    }, main)
                    preferredDevice?.let { target ->
                        runCatching { output.setPreferredDevice(target) }
                    }
                    runCatching { output.setVolume(volume / 100f) }
                    runCatching { output.play() }
                }
                replaced?.let { runCatching { it.release() } }
                Log.i("AuraPCM", "Stereo float output at $rate (pref=${preferredDevice?.id})")
                return rate
            }
            onSetupFailed()
            return 0
        }
        if (op == 6) {
            val toRelease: AudioTrack?
            synchronized(trackLock) {
                releaseRequested = true
                toRelease = if (inFlight == 0) track.also { track = null } else null
            }
            toRelease?.let { runCatching { it.release() } }
            return 1
        }
        val out = acquireTrack() ?: return 0
        try {
            when (op) {
                1 -> {
                    if (count <= 0 || data == null) return 0
                    val size = count * 2
                    if (samples.size < size) samples = FloatArray(size)
                    data.order(ByteOrder.nativeOrder()).asFloatBuffer().get(samples, 0, size)
                    val now = android.os.SystemClock.elapsedRealtime()
                    if (now - checkedAt > 400) {
                        checkedAt = now
                        headphones = manager.headphones()
                    }
                    val rotate = prefs.getBoolean("rotate", false) || (headphones && prefs.getBoolean("auto8", false))
                    val normalize = prefs.getBoolean("normalize", false)
                    val skip = prefs.getBoolean("skip_silence", false)
                    val width = prefs.getInt("depth", 65).coerceIn(5, 100) / 100.0
                    val step = 2 * PI * prefs.getInt("frequency", 10).coerceIn(1, 50) / (100.0 * out.sampleRate)
                    val release = 1.0 / out.sampleRate
                    val pro = audioPro
                    if (resetPro) {
                        resetPro = false
                        proDsp.reset()
                    }
                    proDsp.configure(pro, out.sampleRate)
                    var silent = skip
                    for (i in 0 until size step 2) {
                        if (silent && max(abs(samples[i]), abs(samples[i + 1])) > .003f) silent = false
                        if (pro.active) {
                            proDsp.process(samples[i].toDouble(), samples[i + 1].toDouble(), true)
                            samples[i] = proDsp.left.coerceIn(-1.0, 1.0).toFloat()
                            samples[i + 1] = proDsp.right.coerceIn(-1.0, 1.0).toFloat()
                        }
                        val peak = max(abs(samples[i]), abs(samples[i + 1]))
                        gain = if (normalize) min(gain + release, .732421875 / max(.732421875, peak.toDouble())) else 1.0
                        val pan = if (rotate) sin(phase) * width else 0.0
                        if (rotate) phase = (phase + step) % (2 * PI)
                        samples[i] = (samples[i] * gain * (1 - max(0.0, pan))).toFloat()
                        samples[i + 1] = (samples[i + 1] * gain * (1 + min(0.0, pan))).toFloat()
                    }
                    quiet = if (silent) quiet + count else 0
                    speed(quiet > out.sampleRate / 5)
                    var offset = 0
                    while (!closed && offset < size && out.playState == AudioTrack.PLAYSTATE_PLAYING) {
                        val written = out.write(samples, offset, size - offset, AudioTrack.WRITE_BLOCKING)
                        if (written <= 0) break
                        offset += written
                    }
                }
                2 -> runCatching { out.pause() }
                3 -> runCatching { out.play() }
                4 -> {
                    val playing = out.playState == AudioTrack.PLAYSTATE_PLAYING
                    runCatching { out.pause(); out.flush() }
                    resetPro = true
                    quiet = 0
                    speed(false)
                    if (playing && !closed) runCatching { out.play() }
                }
                5 -> runCatching { out.stop() }
            }
        } finally {
            finishTrack()
        }
        return 1
    }

    fun retire() {
        val current: AudioTrack?
        synchronized(trackLock) {
            closed = true
            releaseRequested = true
            current = track
        }
        streams.remove(id)
        current?.let { runCatching { it.pause(); it.flush() } }
    }

    fun release() {
        val toRelease: List<AudioTrack>
        synchronized(trackLock) {
            closed = true
            releaseRequested = true
            val deadline = System.currentTimeMillis() + 2000L
            while (inFlight > 0) {
                val remaining = deadline - System.currentTimeMillis()
                if (remaining <= 0L) break
                runCatching { trackLock.wait(remaining) }
            }
            toRelease = if (inFlight == 0) {
                buildList {
                    track?.let { add(it); track = null }
                    if (staleTracks.isNotEmpty()) {
                        addAll(staleTracks)
                        staleTracks.clear()
                    }
                }
            } else emptyList()
        }
        streams.remove(id)
        toRelease.forEach { runCatching { it.release() } }
    }
}
