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
    @Volatile private var _libVLC: LibVLC? = null
    @Volatile private var _mediaPlayer: MediaPlayer? = null
    @Volatile private var isReleasedFlag = false
    @Volatile private var preferredDeviceId: Int? = null
    private val playerLock = Any()

    private fun ensureLibVlc(): LibVLC = synchronized(playerLock) {
        _libVLC?.takeIf { !isReleasedFlag } ?: LibVLC(appContext).also { _libVLC = it }
    }

    private fun ensurePlayer(): MediaPlayer = synchronized(playerLock) {
        val existing = _mediaPlayer
        if (existing != null && !existing.isReleased) return existing
        val vlc = ensureLibVlc()
        MediaPlayer(vlc).also { mp ->
            applyPreferredDevice(mp)
            attachEventListener(mp)
            _mediaPlayer = mp
        }
    }

    private fun applyPreferredDevice(mp: MediaPlayer) {
        val target = preferredDeviceId?.takeIf { it >= 0 }?.toString()
        val ok = runCatching { mp.setAudioOutputDevice(target) }.getOrDefault(false)
        Log.d("AuraAudioRoute", "VlcPlayerManager.applyPreferredDevice target=$target ok=$ok")
    }

    fun setPreferredAudioDevice(deviceId: Int?) {
        preferredDeviceId = deviceId?.takeIf { it >= 0 }
        val mp = _mediaPlayer ?: return
        if (mp.isReleased) return
        applyPreferredDevice(mp)
    }

    private var activePfd: android.os.ParcelFileDescriptor? = null
    private val mediaSession = MediaSession(context, "AuraMusicSession")
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var audioFocusRequest: AudioFocusRequest? = null
    
    private var pendingSeekMs: Long? = null
    private var shouldResumeOnFocusGain = false
    var smartAudioFocusEnabled = true
    var isLyricActive: Boolean = true
    @Volatile var isTransitioning: Boolean = false
        private set
    @Volatile private var hasStartedCurrentMedia: Boolean = false

    private val audioFocusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        Log.d("AuraPlaybackDebug", "Audio focus changed: $focusChange")
        val mp = _mediaPlayer ?: return@OnAudioFocusChangeListener
        if (!smartAudioFocusEnabled || isReleasedFlag || mp.isReleased) return@OnAudioFocusChangeListener
        
        try {
            when (focusChange) {
                AudioManager.AUDIOFOCUS_GAIN -> {
                    Log.d("AuraPlaybackDebug", "Audio focus gained, shouldResume: $shouldResumeOnFocusGain")
                    if (shouldResumeOnFocusGain) {
                        mp.play()
                        shouldResumeOnFocusGain = false
                    }
                    mp.volume = 100
                }
                AudioManager.AUDIOFOCUS_LOSS -> {
                    Log.d("AuraPlaybackDebug", "Audio focus lost permanently")
                    shouldResumeOnFocusGain = false
                    if (mp.isPlaying) {
                        mp.pause()
                    }
                    abandonAudioFocus()
                }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK,
                -> {
                    Log.d("AuraPlaybackDebug", "Audio focus lost transiently")
                    if (mp.isPlaying) {
                        shouldResumeOnFocusGain = true
                        if (focusChange == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                            mp.pause()
                        } else {
                            mp.volume = 20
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
    }

    private fun attachEventListener(mp: MediaPlayer) {
        mp.setEventListener { event ->
            if (_mediaPlayer !== mp || mp.isReleased) return@setEventListener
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
                    hasStartedCurrentMedia = true
                    listeners.forEach { it.onPlaybackState(true) }
                    updatePlaybackState()
                    // Apply pending seek if any
                    pendingSeekMs?.let {
                        mp.time = it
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
                    if (isTransitioning || !hasStartedCurrentMedia) {
                        Log.d("AuraPlaybackDebug", "Suppressing stale VLC Event.EndReached (transitioning=$isTransitioning, started=$hasStartedCurrentMedia)")
                        return@setEventListener
                    }
                    Log.d("AuraPlaybackDebug", "VLC Event.EndReached")
                    hasStartedCurrentMedia = false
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
            val mp = _mediaPlayer
            if (mp == null || mp.isReleased) PlaybackState.STATE_NONE
            else if (mp.isPlaying) PlaybackState.STATE_PLAYING 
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
        if (isReleasedFlag) return
        try {
            val mp = ensurePlayer()
            val media = createMedia(path)
            try { mp.media = media } finally { media.release() }
            pendingSeekMs = if (positionMs > 0) positionMs else null
        } catch (t: Throwable) {
            Log.e("AuraPlaybackDebug", "VLC prepare failed for $path", t)
            listeners.forEach { it.onFailure() }
        }
    }

    fun play(path: String, startMs: Long = 0L) {
        if (isReleasedFlag) return
        Log.d("AuraPlaybackDebug", "VlcPlayerManager.play() called: $path")
        isTransitioning = true
        hasStartedCurrentMedia = false
        pendingSeekMs = startMs.takeIf { it > 0L }
        shouldResumeOnFocusGain = false

        if (smartAudioFocusEnabled) {
            runCatching { requestAudioFocus() }
        }

        val oldMp: MediaPlayer?
        val oldPfd: android.os.ParcelFileDescriptor?
        synchronized(playerLock) {
            oldMp = _mediaPlayer
            _mediaPlayer = null
            oldPfd = activePfd
            activePfd = null
        }

        if (oldMp != null || oldPfd != null) {
            runCatching { oldMp?.setEventListener(null) }
            runCatching { oldMp?.stop() }
            runCatching { oldPfd?.close() }
            if (oldMp != null) {
                Thread({
                    runCatching { oldMp.release() }
                }, "vlc-release-old").apply { isDaemon = true }.start()
            }
        }

        val mp = try {
            synchronized(playerLock) {
                if (isReleasedFlag) return
                val vlc = ensureLibVlc()
                MediaPlayer(vlc).also { fresh ->
                    _mediaPlayer = fresh
                    applyPreferredDevice(fresh)
                    attachEventListener(fresh)
                }
            }
        } catch (t: Throwable) {
            isTransitioning = false
            hasStartedCurrentMedia = false
            Log.e("AuraPlaybackDebug", "VLC initialization failed", t)
            listeners.forEach { it.onFailure() }
            return
        }

        try {
            val media = createMedia(path)
            try { mp.media = media } finally { media.release() }
            mp.volume = 100
            mp.play()
        } catch (t: Throwable) {
            isTransitioning = false
            hasStartedCurrentMedia = false
            Log.e("AuraPlaybackDebug", "VLC could not open media", t)
            listeners.forEach { it.onFailure() }
        }
    }

    private fun createMedia(path: String): Media {
        val vlc = ensureLibVlc()
        runCatching { activePfd?.close() }
        activePfd = null
        return when {
            path.startsWith("content://") -> {
                val pfd = appContext.contentResolver.openFileDescriptor(path.toUri(), "r")
                if (pfd != null) {
                    activePfd = pfd
                    Media(vlc, pfd.fileDescriptor)
                } else {
                    Media(vlc, path.toUri())
                }
            }
            path.startsWith("file://") -> {
                val localPath = path.toUri().path ?: path.removePrefix("file://")
                Media(vlc, localPath)
            }
            else -> Media(vlc, path)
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
        val mp = _mediaPlayer ?: return
        if (isPlaying()) {
            shouldResumeOnFocusGain = false
            runCatching { mp.pause() }
            abandonAudioFocus()
            listeners.forEach { it.onPlaybackState(false) }
            updatePlaybackState()
        }
    }

    fun togglePlayPause() {
        val mp = _mediaPlayer ?: return
        try {
            Log.d("AuraPlaybackDebug", "VlcPlayerManager.togglePlayPause() called, currently isPlaying=${mp.isPlaying}")
            isTransitioning = false
            if (mp.isPlaying) {
                shouldResumeOnFocusGain = false
                mp.pause()
                abandonAudioFocus()
                listeners.forEach { it.onPlaybackState(false) }
            } else {
                if (smartAudioFocusEnabled) requestAudioFocus()
                mp.volume = 100
                mp.play()
                listeners.forEach { it.onPlaybackState(true) }
            }
            updatePlaybackState()
        } catch (t: Throwable) {
            Log.e("AuraPlaybackDebug", "VLC togglePlayPause failed", t)
            listeners.forEach { it.onFailure() }
        }
    }

    fun isPlaying(): Boolean {
        return try {
            val mp = _mediaPlayer ?: return false
            if (mp.isReleased) false else mp.isPlaying
        } catch (e: Exception) {
            false
        }
    }

    fun position(): Long {
        return try {
            val mp = _mediaPlayer ?: return 0L
            if (mp.isReleased) 0L else mp.time.coerceAtLeast(0L)
        } catch (e: Exception) {
            0L
        }
    }

    fun duration(): Long {
        return try {
            val mp = _mediaPlayer ?: return 0L
            if (mp.isReleased) 0L else mp.length.coerceAtLeast(0L)
        } catch (e: Exception) {
            0L
        }
    }

    fun seekTo(positionMs: Long) {
        val mp = _mediaPlayer ?: return
        if (isTransitioning) pendingSeekMs = positionMs.coerceAtLeast(0L)
        else mp.time = positionMs.coerceAtLeast(0L)
    }

    fun setVolume(volume: Int) {
        _mediaPlayer?.volume = volume.coerceIn(0, 100)
    }

    fun release() {
        Log.d("AuraPlaybackDebug", "VlcPlayerManager.release() called")
        isTransitioning = false
        val mpToRelease: MediaPlayer?
        val vlcToRelease: LibVLC?
        synchronized(playerLock) {
            isReleasedFlag = true
            mpToRelease = _mediaPlayer
            vlcToRelease = _libVLC
            _mediaPlayer = null
            _libVLC = null
        }
        runCatching { activePfd?.close() }
        activePfd = null
        runCatching { mediaSession.release() }
        if (mpToRelease != null || vlcToRelease != null) {
            Thread({
                runCatching {
                    mpToRelease?.setEventListener(null)
                    mpToRelease?.stop()
                    mpToRelease?.release()
                }
                runCatching { vlcToRelease?.release() }
            }, "vlc-release").apply { isDaemon = true }.start()
        }
    }

}
