package com.aman.auramusic.playback

import android.util.Log
import com.aman.auramusic.online.player.AUDIO_PRO_KEY
import com.aman.auramusic.online.player.audioPro
import com.aman.auramusic.online.player.EqPreviewState
import com.aman.auramusic.online.player.outputEq
import com.aman.auramusic.online.player.ReplayGainTags
import com.aman.auramusic.online.player.ReplayMode
import com.aman.auramusic.online.player.REPLAY_MODE
import com.aman.auramusic.online.player.REPLAY_TRIM
import com.aman.auramusic.online.player.REPLAY_PROTECT
import com.aman.auramusic.online.player.readLocalReplayGain
import com.aman.auramusic.online.player.replayDb
import com.aman.auramusic.online.player.replayMode
import com.aman.auramusic.online.player.vlcOutputScale
import com.aman.auramusic.online.player.losslessAudio
import com.aman.auramusic.online.player.playbackOptions
import com.aman.auramusic.online.player.equalizerGainAt
import kotlinx.coroutines.launch
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import androidx.core.net.toUri
import com.aman.auramusic.R
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import java.util.concurrent.CopyOnWriteArrayList

internal fun shouldUseVlcPcm(
    normalize: Boolean,
    rotate: Boolean,
    auto8: Boolean,
    skipSilence: Boolean,
    hasPreferredDevice: Boolean,
    pcmAvailable: Boolean,
    pcmFailed: Boolean,
    audioPro: Boolean = false
): Boolean = pcmAvailable && !pcmFailed &&
    (hasPreferredDevice || normalize || rotate || auto8 || skipSilence || audioPro)

class VlcPlayerManager(context: Context) {

    enum class Owner { ONLINE, LOCAL }

    interface PlayerListener {
        fun onProgress(position: Long, duration: Long)
        fun onPlaybackState(isPlaying: Boolean)
        fun onPlayingConfirmed() {}
        fun onFailure() {}
        fun onEnd()
    }

    private data class ScopedListener(val owner: Owner, val listener: PlayerListener)

    private val listeners = CopyOnWriteArrayList<ScopedListener>()
    @Volatile var activeOwner: Owner = Owner.LOCAL
        private set

    fun addListener(listener: PlayerListener) = addListener(Owner.LOCAL, listener)

    fun addListener(owner: Owner, listener: PlayerListener) {
        if (listeners.none { it.owner == owner && it.listener === listener }) {
            listeners.add(ScopedListener(owner, listener))
        }
    }

    fun removeListener(listener: PlayerListener) {
        listeners.removeAll { it.listener === listener }
    }

    private inline fun dispatchToActive(block: (PlayerListener) -> Unit) {
        val owner = activeOwner
        listeners.forEach { if (it.owner == owner) block(it.listener) }
    }

    private val appContext = context.applicationContext
    @Volatile private var _libVLC: LibVLC? = null
    @Volatile private var _mediaPlayer: MediaPlayer? = null
    @Volatile private var isReleasedFlag = false
    @Volatile private var preferredDevice: AudioDeviceInfo? = null
    @Volatile private var pcmFailedForMedia = false
    @Volatile private var currentVolume = 100
    @Volatile private var replayOutputScale = 1.0
    @Volatile private var sleepFadeMultiplier = 1f
    private val playerLock = Any()

    private val options = appContext.playbackOptions()
    @Volatile private var pcm: VlcPcm? = null
    private var mediaPath = ""

    private var proSettings = options.audioPro()
    private fun effectivePro() = proSettings.forTrack(losslessTrack, options.getBoolean(profilePrefix + "eq_bypass_lossless", false))

    private fun refreshPro() {
        val settings = effectivePro()
        pcm?.audioPro = settings
        if (pcm == null && settings.active && !pauseOnStart && !isTransitioning && isPlaying()) enableProcessing()
    }

    private fun needsPcm(hasDevice: Boolean = preferredDevice != null): Boolean = shouldUseVlcPcm(
        normalize = options.getBoolean("normalize", false),
        rotate = options.getBoolean("rotate", false),
        auto8 = options.getBoolean("auto8", false),
        skipSilence = options.getBoolean("skip_silence", false),
        hasPreferredDevice = hasDevice,
        pcmAvailable = VlcPcm.available,
        pcmFailed = pcmFailedForMedia,
        audioPro = effectivePro().active
    )

    private fun reopenForPcmIfNeeded(wantPcm: Boolean): Boolean {
        if (mediaPath.isBlank() || isReleasedFlag) return false
        val hasPcm = pcm != null
        if (wantPcm == hasPcm) return false
        if (wantPcm && pcmFailedForMedia) return false
        val resumePos = pendingSeekMs ?: position()
        val wasPlaying = isPlaying()
        val owner = activeOwner
        val lossless = losslessTrack
        if (wasPlaying) {
            play(mediaPath, resumePos, lossless, owner)
            return true
        }
        return false
    }

    private fun enableProcessing(): Boolean = reopenForPcmIfNeeded(needsPcm())

    private var losslessTrack = false
    private var equalizer: MediaPlayer.Equalizer? = null
    private var appliedCurve: Pair<List<Int>, Float>? = null
    private var replayTags: ReplayGainTags? = null
    private var tagRead: kotlinx.coroutines.Job? = null

    private fun loadReplayTags(mp: MediaPlayer, path: String) {
        if (options.replayMode() == ReplayMode.OFF || replayTags != null || tagRead?.isActive == true) return
        tagRead = releaseScope.launch(kotlinx.coroutines.Dispatchers.Main) {
            val result = readLocalReplayGain(appContext, path)
            synchronized(playerLock) {
                if (isReleasedFlag || _mediaPlayer !== mp || mediaPath != path) return@synchronized
                replayTags = result
                applyEqualizer(mp)
            }
        }
    }
    @Volatile private var eqPreview: EqPreviewState? = null
    private val eqHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val refreshEq = Runnable {
        synchronized(playerLock) {
            if (!isReleasedFlag) _mediaPlayer?.let { applyEqualizer(it) }
        }
    }

    @Volatile internal var outputChanged: (() -> Unit)? = null
    @Volatile private var profilePrefix = ""

    internal fun setEqProfile(prefix: String) {
        profilePrefix = prefix
        eqPreview = null
        refreshPro()
        eqHandler.removeCallbacks(refreshEq)
        eqHandler.post(refreshEq)
    }

    internal fun setEqPreview(preview: EqPreviewState?) {
        val normalized = preview?.let { EqPreviewState(it.normalizedBands, it.normalizedPreampDb) }
        if (eqPreview == normalized) return
        eqPreview = normalized
        eqHandler.removeCallbacks(refreshEq)
        eqHandler.postDelayed(refreshEq, if (normalized == null) 0L else 50L)
    }
    private val eqListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == null || key == AUDIO_PRO_KEY) proSettings = options.audioPro()
        if (key == null || key == AUDIO_PRO_KEY || key == profilePrefix + "eq_bypass_lossless") refreshPro()
        if (key == REPLAY_MODE || key == REPLAY_TRIM || key == REPLAY_PROTECT) {
            synchronized(playerLock) {
                if (!isReleasedFlag) _mediaPlayer?.let { loadReplayTags(it, mediaPath) }
            }
            eqHandler.removeCallbacks(refreshEq)
            eqHandler.postDelayed(refreshEq, 75L)
        }
        if (key in listOf("normalize", "rotate", "auto8", "skip_silence")) {
            eqHandler.post {
                if (isReleasedFlag) return@post
                val wantPcm = needsPcm()
                if (wantPcm && pcm == null && isPlaying()) {
                    reopenForPcmIfNeeded(true)
                } else if (!wantPcm && pcm != null && !isPlaying() && mediaPath.isNotBlank()) {
                    prepare(mediaPath, pendingSeekMs ?: position(), losslessTrack, activeOwner)
                }
            }
        }
        if (key == null || (profilePrefix.isNotEmpty() && key.startsWith(profilePrefix)) || key == "equalizer" || key == "eq_bands" || key == "eq_view_mode" || key == "eq_bypass_lossless" || key?.startsWith("eq_preamp_") == true ||
            (key in listOf("bass", "middle", "treble") && !options.contains("eq_bands"))) {
            // Each VLC filter replacement restarts its audio output. Coalesce drag events.
            eqHandler.removeCallbacks(refreshEq)
            eqHandler.postDelayed(refreshEq, 75L)
        }
    }

    init {
        options.registerOnSharedPreferenceChangeListener(eqListener)
    }

    private fun applyEqualizer(mp: MediaPlayer) {
        val prefix = profilePrefix
        val (effectiveBands, effectivePreamp) = options.outputEq(prefix, losslessTrack, eqPreview)
        val replay = replayTags?.let { options.replayDb(it) } ?: 0.0
        val hasCurve = effectiveBands.any { it != 0 }
        val preamp = (replay + if (hasCurve) effectivePreamp.toDouble() else 0.0).toFloat()
        val bands = effectiveBands.takeIf { hasCurve || preamp != 0f }
        val target = bands?.let { it to preamp }
        if (target == appliedCurve) return
        runCatching {
            val filter = if (bands == null) {
                if (equalizer == null) return
                null
            } else {
                val eq = equalizer ?: checkNotNull(MediaPlayer.Equalizer.create()).also { equalizer = it }
                check(eq.setPreAmp(preamp.coerceIn(-20f, 20f)))
                for (i in 0 until MediaPlayer.Equalizer.getBandCount()) {
                    check(eq.setAmp(i, equalizerGainAt(bands, MediaPlayer.Equalizer.getBandFrequency(i))))
                }
                eq
            }
            check(mp.setEqualizer(filter))
            appliedCurve = target
            val nextScale = vlcOutputScale(preamp)
            if (nextScale != replayOutputScale) {
                replayOutputScale = nextScale
                applyOutputVolume()
            }
            Log.d("AuraEQ", if (filter == null) "VLC bypass" else "VLC curve applied")
        }.onFailure { Log.w("AuraEQ", "VLC equalizer unavailable", it) }
    }

    // VLC 4 nativeStop can wait for the decoder. A retired player must never
    // block the UI, the next player, or close a descriptor still in native use.
    private val cleanup = kotlinx.coroutines.SupervisorJob()
    private val releaseScope = kotlinx.coroutines.CoroutineScope(cleanup + kotlinx.coroutines.Dispatchers.IO)

    private fun retirePlayer(mp: MediaPlayer?, descriptor: android.os.ParcelFileDescriptor?) {
        tagRead?.cancel()
        tagRead = null
        replayTags = null
        replayOutputScale = 1.0
        appliedCurve = null
        val retiredPcm = pcm
        pcm = null
        retiredPcm?.retire()
        if (mp == null && descriptor == null && retiredPcm == null) return
        releaseScope.launch {
            try {
                if (mp != null && !mp.isReleased) {
                    runCatching { mp.setEventListener(null) }
                    runCatching { mp.stop() }.onFailure { Log.w("AuraPlaybackDebug", "VLC stop failed", it) }
                    runCatching { mp.release() }.onFailure { Log.w("AuraPlaybackDebug", "VLC release failed", it) }
                }
            } finally {
                runCatching { retiredPcm?.release() }
                runCatching { descriptor?.close() }
            }
        }
    }

    private fun ensureLibVlc(): LibVLC = synchronized(playerLock) {
        _libVLC?.takeIf { !isReleasedFlag } ?: // Avoid AAudio teardown hangs on the A059P when replacing a lossless stream.
            LibVLC(appContext, arrayListOf("--aout=android_audiotrack,any")).also { _libVLC = it }
    }

    private fun ensurePlayer(): MediaPlayer = synchronized(playerLock) {
        val existing = _mediaPlayer
        if (existing != null && !existing.isReleased) return existing
        val vlc = ensureLibVlc()
        MediaPlayer(vlc).also { mp ->
            applyEqualizer(mp)
            attachEventListener(mp)
            _mediaPlayer = mp
        }
    }

    private fun openPcmIfNeeded(mp: MediaPlayer): VlcPcm? {
        if (!needsPcm()) return null
        val failedPath = mediaPath
        val sink = VlcPcm.open(appContext, mp, preferredDevice, onRouteChanged = { outputChanged?.invoke() }) {
            if (mediaPath == failedPath) pcmFailedForMedia = true
        }
        if (sink == null) {
            pcmFailedForMedia = true
            return null
        }
        sink.audioPro = effectivePro()
        sink.volume = currentVolume
        return sink
    }

    fun routedAudioDevice(): AudioDeviceInfo? = pcm?.routedDevice()

    internal fun signalOutput(): SignalOutput? = pcm?.signalOutput()

    fun isUsingPcm(): Boolean = pcm != null

    fun setPreferredAudioDevice(device: AudioDeviceInfo?, reopenIfNeeded: Boolean = true): Boolean {
        preferredDevice = device
        val currentPcm = pcm
        if (currentPcm != null) {
            return currentPcm.setPreferredDevice(device)
        }
        if (!reopenIfNeeded || device == null || isReleasedFlag || mediaPath.isBlank()) return true
        if (!needsPcm(hasDevice = true)) return false
        val resumePos = pendingSeekMs ?: position()
        val wasPlaying = isPlaying()
        val owner = activeOwner
        val lossless = losslessTrack
        if (wasPlaying) {
            play(mediaPath, resumePos, lossless, owner)
        } else {
            prepare(mediaPath, resumePos, lossless, owner)
        }
        return pcm != null
    }

    private var activePfd: android.os.ParcelFileDescriptor? = null
    private val mediaSession = MediaSession(context, "AuraMusicSession")
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var audioFocusRequest: AudioFocusRequest? = null
    
    private var pendingSeekMs: Long? = null
    private var shouldResumeOnFocusGain = false
    private var pauseOnStart = false
    var smartAudioFocusEnabled = true
    var isLyricActive: Boolean = true
    @Volatile var isTransitioning: Boolean = false
        private set
    @Volatile private var hasStartedCurrentMedia: Boolean = false

    private val audioFocusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        Log.d("AuraPlaybackDebug", "Audio focus changed: $focusChange")
        val mp = _mediaPlayer ?: return@OnAudioFocusChangeListener
        if (audioFocusRequest == null || !smartAudioFocusEnabled || isReleasedFlag || mp.isReleased) return@OnAudioFocusChangeListener
        
        try {
            when (focusChange) {
                AudioManager.AUDIOFOCUS_GAIN -> {
                    Log.d("AuraPlaybackDebug", "Audio focus gained, shouldResume: $shouldResumeOnFocusGain")
                    if (shouldResumeOnFocusGain) {
                        mp.play()
                        shouldResumeOnFocusGain = false
                    }
                    setVolume(100)
                }
                AudioManager.AUDIOFOCUS_LOSS -> {
                    Log.d("AuraPlaybackDebug", "Audio focus lost permanently")
                    shouldResumeOnFocusGain = false
                    pause()
                }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK,
                -> {
                    Log.d("AuraPlaybackDebug", "Audio focus lost transiently")
                    if (isTransitioning && !mp.isPlaying) {
                        pause()
                    } else if (mp.isPlaying) {
                        if (focusChange == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                            shouldResumeOnFocusGain = true
                            mp.pause()
                        } else {
                            setVolume(20)
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("AuraPlaybackDebug", "Error handling focus change", e)
        }
    }

    private val mediaButtonHandler = Handler(Looper.getMainLooper())
    private var headsetTapCount = 0
    private val headsetTapRunnable = Runnable {
        val count = headsetTapCount
        headsetTapCount = 0
        when (count) {
            1 -> triggerPlayPause()
            2 -> PlaybackActionRegistry.onNext?.invoke()
            in 3..Int.MAX_VALUE -> PlaybackActionRegistry.onPrevious?.invoke()
        }
    }

    init {
        mediaSession.setCallback(object : MediaSession.Callback() {
            override fun onPlay() { triggerPlay() }
            override fun onPause() { triggerPause() }
            override fun onStop() { triggerStop() }
            override fun onSkipToNext() { PlaybackActionRegistry.onNext?.invoke() }
            override fun onSkipToPrevious() { PlaybackActionRegistry.onPrevious?.invoke() }
            override fun onFastForward() { triggerSeekBy(SEEK_STEP_MS) }
            override fun onRewind() { triggerSeekBy(-SEEK_STEP_MS) }
            override fun onSeekTo(pos: Long) { PlaybackActionRegistry.onSeekTo?.invoke(pos) ?: seekTo(pos) }
            override fun onMediaButtonEvent(mediaButtonIntent: Intent): Boolean {
                return if (handleMediaButtonEvent(mediaButtonIntent)) true
                else super.onMediaButtonEvent(mediaButtonIntent)
            }
            override fun onCustomAction(action: String, extras: android.os.Bundle?) {
                if (action.equals("lyric", ignoreCase = true)) {
                    PlaybackActionRegistry.onLyricToggle?.invoke()
                }
            }
        })
        mediaSession.isActive = false
    }

    private fun triggerPlay() {
        val setPlaying = PlaybackActionRegistry.onSetPlaying
        if (setPlaying != null) setPlaying(true)
        else if (!isPlaying() && !isTransitioning) PlaybackActionRegistry.onPlayPause?.invoke() ?: togglePlayPause()
    }

    private fun triggerPause() {
        PlaybackActionRegistry.onSetPlaying?.invoke(false) ?: pause()
    }

    private fun triggerPlayPause() {
        PlaybackActionRegistry.onPlayPause?.invoke() ?: togglePlayPause()
    }

    private fun triggerStop() {
        PlaybackActionRegistry.onStop?.invoke() ?: (PlaybackActionRegistry.onSetPlaying?.invoke(false) ?: pause())
    }

    private fun triggerSeekBy(deltaMs: Long) {
        val seekBy = PlaybackActionRegistry.onSeekBy
        if (seekBy != null) {
            seekBy(deltaMs)
            return
        }
        val dur = duration()
        val target = (position() + deltaMs).let {
            if (dur > 0L) it.coerceIn(0L, dur) else it.coerceAtLeast(0L)
        }
        PlaybackActionRegistry.onSeekTo?.invoke(target) ?: seekTo(target)
    }

    private fun handleHeadsetMultiTap() {
        val update = Runnable {
            mediaButtonHandler.removeCallbacks(headsetTapRunnable)
            headsetTapCount += 1
            if (headsetTapCount >= 3) {
                headsetTapCount = 0
                PlaybackActionRegistry.onPrevious?.invoke()
            } else {
                mediaButtonHandler.postDelayed(headsetTapRunnable, HEADSET_TAP_WINDOW_MS)
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            update.run()
        } else {
            mediaButtonHandler.post(update)
        }
    }

    fun handleMediaButtonEvent(intent: Intent?): Boolean {
        if (intent == null || intent.action != Intent.ACTION_MEDIA_BUTTON) return false
        val keyEvent = extractKeyEvent(intent) ?: return false
        val keyCode = keyEvent.keyCode
        val supported = when (keyCode) {
            KeyEvent.KEYCODE_MEDIA_PLAY,
            KeyEvent.KEYCODE_MEDIA_PAUSE,
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
            KeyEvent.KEYCODE_MEDIA_STOP,
            KeyEvent.KEYCODE_MEDIA_NEXT,
            KeyEvent.KEYCODE_MEDIA_PREVIOUS,
            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD,
            KeyEvent.KEYCODE_MEDIA_REWIND,
            KeyEvent.KEYCODE_HEADSETHOOK -> true
            else -> false
        }
        if (!supported) return false
        if (keyEvent.action != KeyEvent.ACTION_DOWN || keyEvent.repeatCount > 0) return true

        val mode = BluetoothMediaButtonMode.fromKey(options.getString(BluetoothMediaButtonMode.PREF_KEY, null))
        when (keyCode) {
            KeyEvent.KEYCODE_MEDIA_PLAY -> triggerPlay()
            KeyEvent.KEYCODE_MEDIA_PAUSE -> triggerPause()
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> triggerPlayPause()
            KeyEvent.KEYCODE_MEDIA_STOP -> triggerStop()
            KeyEvent.KEYCODE_MEDIA_NEXT -> {
                if (mode == BluetoothMediaButtonMode.SEEK_10S) triggerSeekBy(SEEK_STEP_MS)
                else PlaybackActionRegistry.onNext?.invoke()
            }
            KeyEvent.KEYCODE_MEDIA_PREVIOUS -> {
                if (mode == BluetoothMediaButtonMode.SEEK_10S) triggerSeekBy(-SEEK_STEP_MS)
                else PlaybackActionRegistry.onPrevious?.invoke()
            }
            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> triggerSeekBy(SEEK_STEP_MS)
            KeyEvent.KEYCODE_MEDIA_REWIND -> triggerSeekBy(-SEEK_STEP_MS)
            KeyEvent.KEYCODE_HEADSETHOOK -> {
                if (mode == BluetoothMediaButtonMode.DOUBLE_TAP_NEXT_TRIPLE_PREV) handleHeadsetMultiTap()
                else triggerPlayPause()
            }
        }
        return true
    }

    @Suppress("DEPRECATION")
    private fun extractKeyEvent(intent: Intent): KeyEvent? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
        } else {
            intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT)
        }

    fun setSessionActivity(pendingIntent: PendingIntent?) {
        if (isReleasedFlag) return
        runCatching { mediaSession.setSessionActivity(pendingIntent) }
    }

    fun clearSession() {
        sleepFadeMultiplier = 1f
        applyOutputVolume()
        currentLyricInfoJson = null
        mediaButtonHandler.removeCallbacks(headsetTapRunnable)
        headsetTapCount = 0
        if (!isReleasedFlag) {
            runCatching {
                mediaSession.setPlaybackState(
                    PlaybackState.Builder()
                        .setState(PlaybackState.STATE_NONE, 0L, 0f)
                        .setActions(0L)
                        .build()
                )
                mediaSession.isActive = false
            }
        }
    }

    private fun attachEventListener(mp: MediaPlayer) {
        pcm = openPcmIfNeeded(mp)
        mp.setEventListener { event ->
            if (_mediaPlayer !== mp || mp.isReleased) return@setEventListener
            when (event.type) {
                MediaPlayer.Event.PositionChanged -> {
                    val pos = position()
                    val dur = duration()
                    dispatchToActive { it.onProgress(pos, dur) }
                    updatePlaybackState()
                }
                MediaPlayer.Event.Playing -> {
                    Log.d("AuraPlaybackDebug", "VLC Event.Playing (was transitioning: $isTransitioning)")
                    isTransitioning = false
                    hasStartedCurrentMedia = true
                    if (pauseOnStart) {
                        mp.pause()
                        return@setEventListener
                    }
                    if (pcm == null && effectivePro().active && !pcmFailedForMedia) {
                        eqHandler.post { if (_mediaPlayer === mp && !isReleasedFlag) refreshPro() }
                    }
                    outputChanged?.invoke()
                    dispatchToActive {
                        it.onPlayingConfirmed()
                        it.onPlaybackState(true)
                    }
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
                        dispatchToActive { it.onPlaybackState(false) }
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
                    dispatchToActive { it.onEnd() }
                }
                MediaPlayer.Event.EncounteredError -> {
                    abandonAudioFocus()
                    Log.e("AuraPlaybackDebug", "VLC Error encountered")
                    dispatchToActive { it.onFailure() }
                    isTransitioning = false
                    dispatchToActive { it.onPlaybackState(false) }
                }
            }
        }
    }

    fun getSessionToken(): MediaSession.Token = mediaSession.sessionToken

    private fun buildPlaybackStateActions(): Long =
        PlaybackState.ACTION_PLAY or
            PlaybackState.ACTION_PAUSE or
            PlaybackState.ACTION_PLAY_PAUSE or
            PlaybackState.ACTION_STOP or
            PlaybackState.ACTION_SKIP_TO_NEXT or
            PlaybackState.ACTION_SKIP_TO_PREVIOUS or
            PlaybackState.ACTION_FAST_FORWARD or
            PlaybackState.ACTION_REWIND or
            PlaybackState.ACTION_SEEK_TO

    private fun pushPlaybackState(state: Int, positionMs: Long) {
        if (isReleasedFlag) return
        val speed = if (state == PlaybackState.STATE_PLAYING) 1f else 0f
        val lyricAction = PlaybackState.CustomAction.Builder(
            "lyric",
            "Lyric",
            if (isLyricActive) R.drawable.ic_notification_lyric_open else R.drawable.ic_notification_lyric
        ).build()

        val playbackState = PlaybackState.Builder()
            .setState(state, positionMs.coerceAtLeast(0L), speed)
            .setActions(buildPlaybackStateActions())
            .addCustomAction(lyricAction)
            .build()
        mediaSession.setPlaybackState(playbackState)
    }

    fun updatePlaybackState() {
        val state = try {
            val mp = _mediaPlayer
            if (mp == null || mp.isReleased) PlaybackState.STATE_NONE
            else if (mp.isPlaying) PlaybackState.STATE_PLAYING
            else PlaybackState.STATE_PAUSED
        } catch (_: Exception) {
            PlaybackState.STATE_NONE
        }
        pushPlaybackState(state, position())
    }

    fun updateSessionPlaybackState(isPlaying: Boolean, positionMs: Long) {
        if (!isReleasedFlag) mediaSession.isActive = true
        val state = if (isPlaying) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED
        pushPlaybackState(state, positionMs)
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
        if (!isReleasedFlag) {
            mediaSession.isActive = true
            mediaSession.setMetadata(metadata)
        }
    }

    fun prepare(path: String, positionMs: Long = 0L, lossless: Boolean = losslessAudio(path), owner: Owner = Owner.LOCAL) {
        if (isReleasedFlag) return
        try {
            if (mediaPath != path) pcmFailedForMedia = false
            activeOwner = owner
            pauseOnStart = false
            isTransitioning = false
            shouldResumeOnFocusGain = false
            mediaPath = path
            losslessTrack = lossless
            hasStartedCurrentMedia = false
            synchronized(playerLock) {
                if (isReleasedFlag) return
                val oldMp = _mediaPlayer
                _mediaPlayer = null
                val oldPfd = activePfd
                activePfd = null
                retirePlayer(oldMp, oldPfd)
            }
            val mp = synchronized(playerLock) {
                if (isReleasedFlag) return
                val vlc = ensureLibVlc()
                MediaPlayer(vlc).also { fresh ->
                    _mediaPlayer = fresh
                    applyEqualizer(fresh)
                    attachEventListener(fresh)
                    loadReplayTags(fresh, path)
                }
            }
            val media = createMedia(path)
            try { mp.media = media } finally { media.release() }
            mediaSession.isActive = true
            setVolume(currentVolume)
            pendingSeekMs = if (positionMs > 0) positionMs else null
        } catch (t: Throwable) {
            Log.e("AuraPlaybackDebug", "VLC prepare failed for $path", t)
            dispatchToActive { it.onFailure() }
        }
    }

    fun play(path: String, startMs: Long = 0L, lossless: Boolean = losslessAudio(path), owner: Owner = Owner.LOCAL) {
        if (isReleasedFlag) return
        if (mediaPath != path) pcmFailedForMedia = false
        activeOwner = owner
        pauseOnStart = false
        mediaPath = path
        losslessTrack = lossless
        Log.d("AuraPlaybackDebug", "VlcPlayerManager.play() called: $path (owner=$owner)")
        isTransitioning = true
        hasStartedCurrentMedia = false
        pendingSeekMs = startMs.takeIf { it > 0L }
        shouldResumeOnFocusGain = false

        abandonAudioFocus()

        synchronized(playerLock) {
            if (isReleasedFlag) return
            val oldMp = _mediaPlayer
            _mediaPlayer = null
            val oldPfd = activePfd
            activePfd = null
            retirePlayer(oldMp, oldPfd)
        }

        val mp = try {
            synchronized(playerLock) {
                if (isReleasedFlag) return
                val vlc = ensureLibVlc()
                MediaPlayer(vlc).also { fresh ->
                    _mediaPlayer = fresh
                    applyEqualizer(fresh)
                    attachEventListener(fresh)
                    loadReplayTags(fresh, path)
                }
            }
        } catch (t: Throwable) {
            isTransitioning = false
            hasStartedCurrentMedia = false
            Log.e("AuraPlaybackDebug", "VLC initialization failed", t)
            dispatchToActive { it.onFailure() }
            return
        }

        try {
            val media = createMedia(path)
            try { mp.media = media } finally { media.release() }
            if (smartAudioFocusEnabled && !requestAudioFocus()) {
                isTransitioning = false
                dispatchToActive { it.onFailure() }
                return
            }
            mediaSession.isActive = true
            setVolume(100)
            mp.play()
        } catch (t: Throwable) {
            isTransitioning = false
            hasStartedCurrentMedia = false
            Log.e("AuraPlaybackDebug", "VLC could not open media", t)
            dispatchToActive { it.onFailure() }
        }
    }

    private fun createMedia(path: String): Media {
        val vlc = ensureLibVlc()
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
            .setAcceptsDelayedFocusGain(false)
            .setOnAudioFocusChangeListener(audioFocusChangeListener)
            .build()
        val granted = audioManager.requestAudioFocus(audioFocusRequest!!) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        if (!granted) audioFocusRequest = null
        return granted
    }

    private fun abandonAudioFocus() {
        val request = audioFocusRequest ?: return
        audioFocusRequest = null
        audioManager.abandonAudioFocusRequest(request)
    }

    internal fun retireOnlinePlayer(startingOnly: Boolean = false): Boolean {
        synchronized(playerLock) {
            if (isReleasedFlag || activeOwner != Owner.ONLINE || (startingOnly && hasStartedCurrentMedia)) return false
            val player = _mediaPlayer ?: return false
            _mediaPlayer = null
            shouldResumeOnFocusGain = false
            pendingSeekMs = null
            isTransitioning = false
            hasStartedCurrentMedia = false
            retirePlayer(player, activePfd)
            activePfd = null
        }
        abandonAudioFocus()
        return true
    }

    fun pauseIfOwner(owner: Owner) {
        if (activeOwner == owner) pause()
    }

    fun pause() {
        Log.d("AuraPlaybackDebug", "VlcPlayerManager.pause() called")
        shouldResumeOnFocusGain = false
        pauseOnStart = true
        val starting = isTransitioning
        isTransitioning = false
        val mp = _mediaPlayer
        if (mp == null) {
            sleepFadeMultiplier = 1f
            return
        }
        abandonAudioFocus()
        if (isPlaying() || starting) {
            runCatching { mp.pause() }.onFailure { Log.w("AuraPlaybackDebug", "VLC pause failed", it) }
            dispatchToActive { it.onPlaybackState(false) }
            updatePlaybackState()
        }
        sleepFadeMultiplier = 1f
        applyOutputVolume()
    }

    fun togglePlayPause() {
        val mp = _mediaPlayer ?: return
        try {
            Log.d("AuraPlaybackDebug", "VlcPlayerManager.togglePlayPause() called, currently isPlaying=${mp.isPlaying}")
            if (mp.isPlaying || isTransitioning) {
                pause()
                return
            } else {
                pauseOnStart = false
                shouldResumeOnFocusGain = false
                val wantPcm = needsPcm()
                if (wantPcm != (pcm != null) && mediaPath.isNotBlank()) {
                    play(mediaPath, pendingSeekMs ?: position(), losslessTrack, activeOwner)
                    return
                }
                if (smartAudioFocusEnabled && !requestAudioFocus()) {
                    dispatchToActive { it.onFailure() }
                    return
                }
                setVolume(100)
                mp.play()
                dispatchToActive { it.onPlaybackState(true) }
            }
            updatePlaybackState()
        } catch (t: Throwable) {
            Log.e("AuraPlaybackDebug", "VLC togglePlayPause failed", t)
            dispatchToActive { it.onFailure() }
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
        if (isTransitioning || !hasStartedCurrentMedia) pendingSeekMs = positionMs.coerceAtLeast(0L)
        else mp.time = positionMs.coerceAtLeast(0L)
    }

    fun setSleepFadeMultiplier(multiplier: Float) {
        val clamped = if (multiplier.isFinite()) multiplier.coerceIn(0f, 1f) else 1f
        if (sleepFadeMultiplier == clamped) return
        sleepFadeMultiplier = clamped
        applyOutputVolume()
    }

    fun setVolume(volume: Int) {
        currentVolume = volume.coerceIn(0, 100)
        applyOutputVolume()
    }

    private fun applyOutputVolume() {
        val scaled = (currentVolume * replayOutputScale * sleepFadeMultiplier).toInt().coerceIn(0, 100)
        val sink = pcm
        if (sink != null) sink.volume = scaled
        else _mediaPlayer?.volume = scaled
    }

    fun release() {
        Log.d("AuraPlaybackDebug", "VlcPlayerManager.release() called")
        isTransitioning = false
        sleepFadeMultiplier = 1f
        mediaButtonHandler.removeCallbacks(headsetTapRunnable)
        headsetTapCount = 0
        abandonAudioFocus()
        val vlcToRelease = synchronized(playerLock) {
            if (isReleasedFlag) return
            isReleasedFlag = true
            options.unregisterOnSharedPreferenceChangeListener(eqListener)
            eqHandler.removeCallbacks(refreshEq)
            equalizer = null
            val oldMp = _mediaPlayer
            _mediaPlayer = null
            retirePlayer(oldMp, activePfd)
            activePfd = null
            _libVLC.also { _libVLC = null }
        }
        runCatching {
            mediaSession.isActive = false
            mediaSession.release()
        }
        // Release the shared engine only after all its native players are done.
        if (vlcToRelease != null) {
            cleanup.invokeOnCompletion {
                kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                    runCatching { vlcToRelease.release() }
                }
            }
        }
        cleanup.complete()
    }

    companion object {
        private const val SEEK_STEP_MS = 10_000L
        private const val HEADSET_TAP_WINDOW_MS = 450L
    }
}
