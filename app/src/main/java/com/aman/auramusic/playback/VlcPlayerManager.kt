package com.aman.auramusic.playback

import android.util.Log
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.session.MediaSession
import android.media.session.PlaybackState
import androidx.core.net.toUri
import com.aman.auramusic.R
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer

class VlcPlayerManager(context: Context) {

    interface PlayerListener {
        fun onProgress(position: Long, duration: Long)
        fun onPlaybackState(isPlaying: Boolean)
        fun onFailure() {}
        fun onEnd()
    }

    private val listeners = mutableListOf<PlayerListener>()
    
    fun addListener(listener: PlayerListener) {
        if (!listeners.contains(listener)) listeners.add(listener)
    }

    fun removeListener(listener: PlayerListener) {
        listeners.remove(listener)
    }

    private val appContext = context.applicationContext
    private val libVLC = LibVLC(context)
    private val mediaPlayer = MediaPlayer(libVLC)
    private var activePfd: android.os.ParcelFileDescriptor? = null
    private val mediaSession = MediaSession(context, "AuraMusicSession")
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var audioFocusRequest: AudioFocusRequest? = null
    
    private var pendingSeekMs: Long? = null
    private var shouldResumeOnFocusGain = false
    var smartAudioFocusEnabled = true
    var isLyricActive: Boolean = true
    var isTransitioning: Boolean = false
        private set

    private val audioFocusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        Log.d("AuraPlaybackDebug", "Audio focus changed: $focusChange")
        if (!smartAudioFocusEnabled || mediaPlayer.isReleased) return@OnAudioFocusChangeListener
        
        try {
            when (focusChange) {
                AudioManager.AUDIOFOCUS_GAIN -> {
                    Log.d("AuraPlaybackDebug", "Audio focus gained, shouldResume: $shouldResumeOnFocusGain")
                    if (shouldResumeOnFocusGain) {
                        mediaPlayer.play()
                        shouldResumeOnFocusGain = false
                    }
                    mediaPlayer.volume = 100
                }
                AudioManager.AUDIOFOCUS_LOSS -> {
                    Log.d("AuraPlaybackDebug", "Audio focus lost permanently")
                    shouldResumeOnFocusGain = false
                    if (mediaPlayer.isPlaying) {
                        mediaPlayer.pause()
                    }
                    abandonAudioFocus()
                }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK,
                -> {
                    Log.d("AuraPlaybackDebug", "Audio focus lost transiently")
                    if (mediaPlayer.isPlaying) {
                        shouldResumeOnFocusGain = true
                        if (focusChange == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                            mediaPlayer.pause()
                        } else {
                            mediaPlayer.volume = 20
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("AuraPlaybackDebug", "Error handling focus change", e)
        }
    }

    init {
        mediaSession.setCallback(object : MediaSession.Callback() {
            override fun onPlay() { PlaybackActionRegistry.onPlayPause?.invoke() ?: togglePlayPause() }
            override fun onPause() { PlaybackActionRegistry.onPlayPause?.invoke() ?: togglePlayPause() }
            override fun onSkipToNext() { PlaybackActionRegistry.onNext?.invoke() }
            override fun onSkipToPrevious() { PlaybackActionRegistry.onPrevious?.invoke() }
            override fun onSeekTo(pos: Long) { PlaybackActionRegistry.onSeekTo?.invoke(pos) ?: seekTo(pos) }
            override fun onCustomAction(action: String, extras: android.os.Bundle?) {
                if (action.equals("lyric", ignoreCase = true)) {
                    PlaybackActionRegistry.onLyricToggle?.invoke()
                }
            }
        })
        mediaSession.isActive = true

        mediaPlayer.setEventListener { event ->
            when (event.type) {
                MediaPlayer.Event.PositionChanged -> {
                    val pos = position()
                    val dur = duration()
                    listeners.forEach { it.onProgress(pos, dur) }
                    updatePlaybackState()
                }
                MediaPlayer.Event.Playing -> {
                    Log.d("AuraPlaybackDebug", "VLC Event.Playing (was transitioning: $isTransitioning)")
                    isTransitioning = false
                    listeners.forEach { it.onPlaybackState(true) }
                    updatePlaybackState()
                    // Apply pending seek if any
                    pendingSeekMs?.let {
                        mediaPlayer.time = it
                        pendingSeekMs = null
                    }
                }
                MediaPlayer.Event.Paused, MediaPlayer.Event.Stopped -> {
                    val eventName = if (event.type == MediaPlayer.Event.Paused) "Paused" else "Stopped"
                    Log.d("AuraPlaybackDebug", "VLC Event.$eventName (isTransitioning: $isTransitioning)")
                    if (!isTransitioning) {
                        listeners.forEach { it.onPlaybackState(false) }
                        updatePlaybackState()
                    } else {
                        Log.d("AuraPlaybackDebug", "Suppressing $eventName callback during track transition")
                    }
                }
                MediaPlayer.Event.EndReached -> {
                    Log.d("AuraPlaybackDebug", "VLC Event.EndReached")
                    isTransitioning = true
                    listeners.forEach { it.onEnd() }
                }
                MediaPlayer.Event.EncounteredError -> {
                    Log.e("AuraPlaybackDebug", "VLC Error encountered")
                    listeners.forEach { it.onFailure() }
                    isTransitioning = false
                    listeners.forEach { it.onPlaybackState(false) }
                }
            }
        }
    }

    fun getSessionToken(): MediaSession.Token = mediaSession.sessionToken

    fun updatePlaybackState() {
        val state = try {
            if (mediaPlayer.isReleased) PlaybackState.STATE_NONE
            else if (mediaPlayer.isPlaying) PlaybackState.STATE_PLAYING 
            else PlaybackState.STATE_PAUSED
        } catch (_: Exception) {
            PlaybackState.STATE_NONE
        }
        
        val lyricAction = PlaybackState.CustomAction.Builder(
            "lyric",
            "Lyric",
            if (isLyricActive) R.drawable.ic_notification_lyric_open else R.drawable.ic_notification_lyric
        ).build()

        val playbackState = PlaybackState.Builder()
            .setState(state, position(), 1f)
            .setActions(
                PlaybackState.ACTION_PLAY or
                PlaybackState.ACTION_PAUSE or
                PlaybackState.ACTION_PLAY_PAUSE or
                PlaybackState.ACTION_SKIP_TO_NEXT or
                PlaybackState.ACTION_SKIP_TO_PREVIOUS or
                PlaybackState.ACTION_SEEK_TO
            )
            .addCustomAction(lyricAction)
            .build()
        mediaSession.setPlaybackState(playbackState)
    }

    fun updateSessionPlaybackState(isPlaying: Boolean, positionMs: Long) {
        val state = if (isPlaying) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED
        val lyricAction = PlaybackState.CustomAction.Builder(
            "lyric",
            "Lyric",
            if (isLyricActive) R.drawable.ic_notification_lyric_open else R.drawable.ic_notification_lyric
        ).build()

        val playbackState = PlaybackState.Builder()
            .setState(state, positionMs.coerceAtLeast(0L), 1f)
            .setActions(
                PlaybackState.ACTION_PLAY or
                PlaybackState.ACTION_PAUSE or
                PlaybackState.ACTION_PLAY_PAUSE or
                PlaybackState.ACTION_SKIP_TO_NEXT or
                PlaybackState.ACTION_SKIP_TO_PREVIOUS or
                PlaybackState.ACTION_SEEK_TO
            )
            .addCustomAction(lyricAction)
            .build()
        mediaSession.setPlaybackState(playbackState)
    }

    private var currentLyricInfoJson: String? = null

    fun setMetadata(title: String, artist: String, album: String, duration: Long, artwork: android.graphics.Bitmap?, lyricInfoJson: String? = null) {
        if (lyricInfoJson != null) {
            currentLyricInfoJson = lyricInfoJson
        }
        val builder = android.media.MediaMetadata.Builder()
            .putString(android.media.MediaMetadata.METADATA_KEY_TITLE, title)
            .putString(android.media.MediaMetadata.METADATA_KEY_ARTIST, artist)
            .putString(android.media.MediaMetadata.METADATA_KEY_ALBUM, album)
            .putLong(android.media.MediaMetadata.METADATA_KEY_DURATION, duration)
            .putBitmap(android.media.MediaMetadata.METADATA_KEY_ALBUM_ART, artwork)

        val jsonToSet = if (lyricInfoJson != null) lyricInfoJson else currentLyricInfoJson
        if (!jsonToSet.isNullOrBlank()) {
            builder.putString("lyricInfo", jsonToSet)
            try {
                val json = org.json.JSONObject(jsonToSet)
                val lrc = json.optString("lyric", "")
                if (lrc.isNotBlank()) {
                    builder.putString("ucar.media.metadata.LYRICS_WHOLE", lrc)
                    builder.putLong("ucar.media.metadata.LYRICS_STATUS", 101L)
                } else {
                    builder.putLong("ucar.media.metadata.LYRICS_STATUS", 102L)
                }
            } catch (_: Throwable) {
            }
        }
        builder.putString("ucar.media.metadata.UCAR_TITLE", title)
        builder.putString("ucar.media.metadata.UCAR_ARTIST", artist)

        val metadata = builder.build()
        mediaSession.setMetadata(metadata)
    }

    fun prepare(path: String, positionMs: Long = 0L) {
        val media = createMedia(path)
        mediaPlayer.media = media
        media.release()
        pendingSeekMs = if (positionMs > 0) positionMs else null
    }

    fun play(path: String, startMs: Long = 0L) {
        Log.d("AuraPlaybackDebug", "VlcPlayerManager.play() called: $path")
        isTransitioning = true
        pendingSeekMs = startMs.takeIf { it > 0L }
        shouldResumeOnFocusGain = false

        if (smartAudioFocusEnabled) {
            requestAudioFocus()
        }

        try {
            mediaPlayer.stop()
        } catch (e: Exception) {
            Log.e("AuraPlaybackDebug", "Error stopping active media before transition", e)
        }

        try {
            val media = createMedia(path)
            try { mediaPlayer.media = media } finally { media.release() }
            mediaPlayer.volume = 100
            mediaPlayer.play()
        } catch (error: Exception) {
            isTransitioning = false
            Log.e("AuraPlaybackDebug", "VLC could not open media", error)
            listeners.forEach { it.onFailure() }
        }
    }

    private fun createMedia(path: String): Media {
        runCatching { activePfd?.close() }
        activePfd = null
        return when {
            path.startsWith("content://") -> {
                val pfd = appContext.contentResolver.openFileDescriptor(path.toUri(), "r")
                if (pfd != null) {
                    activePfd = pfd
                    Media(libVLC, pfd.fileDescriptor)
                } else {
                    Media(libVLC, path.toUri())
                }
            }
            path.startsWith("file://") -> {
                val localPath = path.toUri().path ?: path.removePrefix("file://")
                Media(libVLC, localPath)
            }
            else -> Media(libVLC, path)
        }
    }

    private fun requestAudioFocus(): Boolean {
        val playbackAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        audioFocusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(playbackAttributes)
            .setAcceptsDelayedFocusGain(true)
            .setOnAudioFocusChangeListener(audioFocusChangeListener)
            .build()
        return audioManager.requestAudioFocus(audioFocusRequest!!) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    private fun abandonAudioFocus() {
        audioFocusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
    }

    fun pause() {
        Log.d("AuraPlaybackDebug", "VlcPlayerManager.pause() called")
        isTransitioning = false
        if (isPlaying()) {
            shouldResumeOnFocusGain = false
            mediaPlayer.pause()
            abandonAudioFocus()
            listeners.forEach { it.onPlaybackState(false) }
            updatePlaybackState()
        }
    }

    fun togglePlayPause() {
        Log.d("AuraPlaybackDebug", "VlcPlayerManager.togglePlayPause() called, currently isPlaying=${mediaPlayer.isPlaying}")
        isTransitioning = false
        if (mediaPlayer.isPlaying) {
            shouldResumeOnFocusGain = false
            mediaPlayer.pause()
            abandonAudioFocus()
            listeners.forEach { it.onPlaybackState(false) } // Notify immediately
        } else {
            if (smartAudioFocusEnabled) requestAudioFocus()
            mediaPlayer.volume = 100
            mediaPlayer.play()
            listeners.forEach { it.onPlaybackState(true) } // Notify immediately
        }
        updatePlaybackState()
    }

    fun isPlaying(): Boolean {
        return try {
            if (mediaPlayer.isReleased) false else mediaPlayer.isPlaying
        } catch (e: Exception) {
            false
        }
    }

    fun position(): Long {
        return try {
            if (mediaPlayer.isReleased) 0L else mediaPlayer.time.coerceAtLeast(0L)
        } catch (e: Exception) {
            0L
        }
    }

    fun duration(): Long {
        return try {
            if (mediaPlayer.isReleased) 0L else mediaPlayer.length.coerceAtLeast(0L)
        } catch (e: Exception) {
            0L
        }
    }

    fun seekTo(positionMs: Long) {
        if (isTransitioning) pendingSeekMs = positionMs.coerceAtLeast(0L)
        else mediaPlayer.time = positionMs.coerceAtLeast(0L)
    }

    fun setVolume(volume: Int) {
        mediaPlayer.volume = volume.coerceIn(0, 100)
    }

    fun release() {
        Log.d("AuraPlaybackDebug", "VlcPlayerManager.release() called")
        isTransitioning = false
        runCatching { activePfd?.close() }
        activePfd = null
        mediaSession.release()
        mediaPlayer.release()
        libVLC.release()
    }

}
