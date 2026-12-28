package com.aman.auramusic.playback

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import kotlinx.coroutines.CompletableDeferred
import android.os.PowerManager
import android.os.SystemClock
import com.aman.auramusic.online.player.CacheManager
import androidx.test.platform.app.InstrumentationRegistry
import com.aman.auramusic.MainActivity
import com.aman.auramusic.online.model.AudioSource
import com.aman.auramusic.online.model.OnlineSong
import com.aman.auramusic.online.player.OnlinePlaybackManagerHolder
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

class BackgroundPlaybackTest {
    @Test fun sixLocalTracksAdvanceInBackground() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val args = InstrumentationRegistry.getArguments()
        val locked = args.getString("screenOff") == "true"
        val extended = args.getString("extended") == "true"
        val minutes = args.getString("minutes")?.toInt() ?: 30
        require(minutes == 15 || minutes == 30)
        val online = extended && args.getString("localOnly") != "true"
        val runId = SystemClock.elapsedRealtime()
        fun report(message: String) {
            android.util.Log.i("AuraQueueTest", message)
            instrumentation.sendStatus(2, android.os.Bundle().apply { putString("stream", "\n$message") })
        }
        val power = context.getSystemService(PowerManager::class.java)
        val services = context.getSystemService(ActivityManager::class.java)
        val activity = instrumentation.startActivitySync(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        val file = File.createTempFile("queue", ".wav", context.cacheDir)
        val seconds = if (extended) 180 else 5
        val bytes = 16000 * seconds
        val wav = ByteBuffer.allocate(44 + bytes).order(ByteOrder.LITTLE_ENDIAN)
        wav.put("RIFF".toByteArray()).putInt(36 + bytes).put("WAVEfmt ".toByteArray())
            .putInt(16).putShort(1).putShort(1).putInt(8000).putInt(16000).putShort(2).putShort(16)
            .put("data".toByteArray()).putInt(bytes)
        file.writeBytes(wav.array())
        val localCount = if (extended) (minutes - if (online) 6 else 0) / 3 else 6
        val localQueue = (1..localCount).map { index ->
            OnlineSong("probe-$index", "Silent test $index", "Aura test", source = AudioSource.LOCAL,
                streamUrl = file.absolutePath, format = "WAV", durationSeconds = seconds.toLong())
        }
        val streams = if (!online) emptyList() else (1..6).map { index ->
            OnlineSong("silent-$runId-$index", "HTTPS silence $index", "Anar Software - blank-audio",
                source = AudioSource.JIOSAAVN, durationSeconds = 60, format = "MP3",
                streamUrl = "https://raw.githubusercontent.com/anars/blank-audio/master/1-minute-of-silence.mp3?test=$runId-$index")
        }
        val queue = streams.take(3) + localQueue.take(2) + streams.drop(3) + localQueue.drop(2)
        val screenOff = CompletableDeferred<Unit>()
        val screenWoke = java.util.concurrent.atomic.AtomicBoolean()
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.action == Intent.ACTION_SCREEN_OFF) screenOff.complete(Unit)
                if (intent.action == Intent.ACTION_SCREEN_ON && screenOff.isCompleted) screenWoke.set(true)
            }
        }
        if (locked) context.registerReceiver(receiver, IntentFilter(Intent.ACTION_SCREEN_OFF).apply { addAction(Intent.ACTION_SCREEN_ON) })
        try {
            instrumentation.runOnMainSync {
                val manager = OnlinePlaybackManagerHolder.get(context)
                manager.setLocalOnly(!online)
                PlaybackQueueCoordinator.setShuffle(false)
                manager.applyPlaybackSettings(false, false, false)
                if (locked) {
                    PlaybackQueueCoordinator.setRepeatMode(RepeatMode.ONE)
                    manager.playSong(localQueue.first().copy(id = "warmup"))
                } else {
                    PlaybackQueueCoordinator.setRepeatMode(RepeatMode.NONE)
                    manager.playSong(queue.first(), queue)
                }
            }
            val manager = checkNotNull(OnlinePlaybackManagerHolder.getIfCreated())
            runBlocking {
                if (locked) {
                    withTimeout(20000L) { manager.playbackState.first { it.isPlaying && it.currentSong?.id == "warmup" } }
                    instrumentation.runOnMainSync { assertTrue(activity.moveTaskToBack(true)) }
                    if (power.isInteractive) withTimeout(120000L) { screenOff.await() } else screenOff.complete(Unit)
                    instrumentation.runOnMainSync {
                        PlaybackQueueCoordinator.setRepeatMode(RepeatMode.NONE)
                        manager.playSong(queue.first(), queue)
                    }
                }
                val start = SystemClock.elapsedRealtime()
                for ((i, song) in queue.withIndex()) {
                    val end = if (extended) song.durationSeconds * 1000L - 1200 else 650L
                    var position = 0L
                    do {
                        val target = if (position == 0L) 650L else minOf(position + 15000L, end)
                        val state = withTimeoutOrNull(45000L) {
                            manager.playbackState.first {
                                check(it.errorMessage.isNullOrBlank()) { "Player error on track ${i+1}: ${it.errorMessage?.substringBefore(":")?.take(55)}" }
                                it.currentSong?.id == song.id && it.isPlaying && it.currentPositionMs >= target
                            }
                        }
                            ?: manager.playbackState.value.let { last ->
                                error("Timeout expected=${i+1} target=$target current=${last.queueIndex+1} size=${last.queue.size} pos=${last.currentPositionMs} duration=${last.durationMs} buffered=${last.bufferedPositionMs} playing=${last.isPlaying} buffering=${last.isBuffering} transition=${manager.isTransitioning} screenOn=${power.isInteractive}")
                            }
                        if (!locked && i == 0 && position == 0L) instrumentation.runOnMainSync { assertTrue(activity.moveTaskToBack(true)) }
                        position = state.currentPositionMs
                        @Suppress("DEPRECATION")
                        val foreground = services.getRunningServices(100).any { it.service.className == PlaybackService::class.java.name && it.foreground }
                        assertTrue("Playback service not foreground on track ${i+1}", foreground)
                        if (locked) assertTrue("Screen on at track ${i+1}", !power.isInteractive && !screenWoke.get())
                        val remote = song.source != AudioSource.LOCAL
                        val cached = if (remote) CacheManager.getCache(context).getCachedBytes(song.streamUrl, 0, Long.MAX_VALUE) else 0L
                        if (remote && position >= end) assertTrue("Missing network data for track ${i+1}", cached > 0L)
                        report("run=$runId elapsed=${SystemClock.elapsedRealtime()-start} track=${i+1} pos=$position remote=$remote bytes=$cached foreground=$foreground screenOn=${power.isInteractive} pssKiB=${android.os.Debug.getPss()}")
                    } while (position < end)
                }
                if (extended) assertTrue("Queue completed too soon", SystemClock.elapsedRealtime() - start >= minutes * 60000L - 2000L)
            }
        } finally {
            if (locked) context.unregisterReceiver(receiver)
            instrumentation.runOnMainSync {
                if (locked) PlaybackQueueCoordinator.setRepeatMode(RepeatMode.NONE)
                OnlinePlaybackManagerHolder.getIfCreated()?.pause()
                context.stopService(Intent(context, PlaybackService::class.java))
                activity.finish()
            }
            streams.forEach { CacheManager.removeCacheKey(context, it.streamUrl) }
            file.delete()
        }
    }
}
