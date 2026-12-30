package com.aman.auramusic.playback

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent
import com.aman.auramusic.MainActivity
import com.aman.auramusic.data.model.LyricLine
import com.aman.auramusic.data.model.Song
import com.aman.auramusic.data.repository.MusicRepository
import com.aman.auramusic.data.repository.UserPreferencesRepository
import com.aman.auramusic.widget.AuraPlaybackWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

import kotlinx.coroutines.withContext
import com.aman.auramusic.coloros.ColorOSLyricPayload
import com.aman.auramusic.data.repository.LyricsRepository
import com.aman.auramusic.online.player.OnlinePlaybackManager
import com.aman.auramusic.online.player.OnlinePlaybackManagerHolder
import com.aman.auramusic.online.model.OnlineSong
import com.aman.auramusic.online.model.toLyricLines
import com.aman.auramusic.online.model.toSong
import com.aman.auramusic.online.util.LastPlayedStore
import kotlinx.coroutines.flow.first

class PlaybackService : Service() {

    companion object {
        private const val START_PLAYBACK = "com.aman.auramusic.START_PLAYBACK"

        internal fun ensurePlaybackStarted(context: Context) {
            if (currentInstance?.isInForeground == true) return
            val intent = Intent(context, PlaybackService::class.java).setAction(START_PLAYBACK)
            try {
                androidx.core.content.ContextCompat.startForegroundService(context, intent)
            } catch (e: IllegalStateException) {
                Log.e("AuraPlaybackDebug", "Playback service start not permitted", e)
            } catch (e: SecurityException) {
                Log.e("AuraPlaybackDebug", "Playback service permission denied", e)
            }
        }

        @Volatile
        var currentInstance: PlaybackService? = null
            private set
    }

    private lateinit var playerManager: VlcPlayerManager
    private lateinit var notificationManager: PlaybackNotificationManager
    private lateinit var userRepository: UserPreferencesRepository
    private lateinit var onlinePlaybackManager: OnlinePlaybackManager
    private val lyricsRepository = LyricsRepository()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val binder = LocalBinder()
    
    var currentSong: Song? = null
    
    private val _queue = MutableStateFlow<List<Song>>(emptyList())
    val queueFlow = _queue.asStateFlow()
    var queue: List<Song>
        get() = _queue.value
        set(value) { _queue.value = value }

    private val _repeatMode = MutableStateFlow(RepeatMode.NONE)
    val repeatModeFlow = _repeatMode.asStateFlow()
    var repeatMode: RepeatMode
        get() = _repeatMode.value
        set(value) {
            _repeatMode.value = value
            PlaybackQueueCoordinator.setRepeatMode(value)
        }

    private val _isShuffled = MutableStateFlow(value = false)
    val isShuffledFlow = _isShuffled.asStateFlow()
    var isShuffled: Boolean
        get() = _isShuffled.value
        set(value) {
            _isShuffled.value = value
            PlaybackQueueCoordinator.setShuffle(value)
        }

    var currentPlaylistId: Long? = null
    private val queueSyncListener: (List<QueueTrack>) -> Unit = { tracks ->
        _queue.value = tracks.map { it.song }
    }

    private var isTaskRemoved = false
    @Volatile private var isInForeground = false
    private var detachJob: Job? = null
    private var localPlayerListener: VlcPlayerManager.PlayerListener? = null
    private var sleepTimerJob: Job? = null
    @Volatile private var sleepAtTrackEnd = false
    private val _sleepTimerEndTimeMs = MutableStateFlow<Long?>(null)
    val sleepTimerEndTimeMsFlow = _sleepTimerEndTimeMs.asStateFlow()
    private val _sleepAtTrackEndFlow = MutableStateFlow(false)
    val sleepAtTrackEndFlow = _sleepAtTrackEndFlow.asStateFlow()
    val sleepTimerSnapshotFlow = SleepTimerController.state

    var isOnlinePlaybackActive: Boolean = false
        private set
    var currentOnlineSong: OnlineSong? = null
        private set
    private var cachedOnlineLyrics: List<LyricLine> = emptyList()
    var isOnlinePlaying: Boolean = false
        private set
    private var currentOnlinePosition: Long = 0L
    private var currentOnlineDuration: Long = 0L

    private var wakeLock: android.os.PowerManager.WakeLock? = null
    private var isRouteReceiverRegistered = false
    private val routeReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != android.media.AudioManager.ACTION_AUDIO_BECOMING_NOISY) return
            when {
                isOnlinePlaybackActive -> onlinePlaybackManager.pause()
                currentSong != null -> playerManager.pauseIfOwner(VlcPlayerManager.Owner.LOCAL)
            }
        }
    }

    private fun acquireWakeLock() {
        try {
            if (wakeLock == null) {
                val powerManager = getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
                wakeLock = powerManager?.newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "AuraMusic:PlaybackWakeLock")?.apply {
                    setReferenceCounted(false)
                }
            }
            if (wakeLock?.isHeld == false) {
                wakeLock?.acquire(24 * 60 * 60 * 1000L)
                Log.d("AuraPlaybackDebug", "PlaybackService: WakeLock acquired")
            }
        } catch (e: Exception) {
            Log.e("AuraPlaybackDebug", "Failed to acquire WakeLock", e)
        }
    }

    private fun releaseWakeLock() {
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
                Log.d("AuraPlaybackDebug", "PlaybackService: WakeLock released")
            }
        } catch (e: Exception) {
            Log.e("AuraPlaybackDebug", "Failed to release WakeLock", e)
        }
    }

    fun isAnyPlaybackActive(): Boolean {
        if (isTaskRemoved) return false
        if (isOnlinePlaybackActive) return ::onlinePlaybackManager.isInitialized && onlinePlaybackManager.hasActivePlaybackRequest
        return ::playerManager.isInitialized && (playerManager.isPlaying() || playerManager.isTransitioning)
    }

    private fun getOnlineDisplaySong(song: OnlineSong? = currentOnlineSong): Song? {
        val target = song ?: currentOnlineSong ?: return null
        val baseSong = target.toSong()
        return if (currentOnlineDuration > 0L) baseSong.copy(duration = currentOnlineDuration) else baseSong
    }

    private fun setupOnlineActions() {
        PlaybackActionRegistry.onSetPlaying = onlinePlaybackManager::setPlaying
        PlaybackActionRegistry.onPlayPause = { onlinePlaybackManager.togglePlayPause() }
        PlaybackActionRegistry.onStop = {
            onlinePlaybackManager.pause()
            stopAsForeground(removeNotification = false)
        }
        PlaybackActionRegistry.onNext = { PlaybackQueueCoordinator.playNextTrack(isManual = true) }
        PlaybackActionRegistry.onPrevious = { PlaybackQueueCoordinator.playPreviousTrack() }
        PlaybackActionRegistry.onSeekTo = { onlinePlaybackManager.seekTo(it) }
        PlaybackActionRegistry.onSeekBy = { delta ->
            val target = (currentOnlinePosition + delta).let {
                if (currentOnlineDuration > 0L) it.coerceIn(0L, currentOnlineDuration) else it.coerceAtLeast(0L)
            }
            onlinePlaybackManager.seekTo(target)
        }
    }

    private val onlinePlayerListener = object : OnlinePlaybackManager.PlaybackEventListener {
        override fun onSongEnded(song: OnlineSong): Boolean {
            if (!sleepAtTrackEnd) return false
            sleepAtTrackEnd = false
            cancelSleepTimer()
            pausePlaybackForSleepTimer()
            return true
        }

        override fun onSongChanged(song: OnlineSong) {
            if (isTaskRemoved) return
            Log.d("AuraPlaybackDebug", "PlaybackService onlinePlayerListener.onSongChanged: ${song.title}")
            isOnlinePlaybackActive = true
            currentSong = null
            PlaybackQueueCoordinator.setCurrentOnlineSong(song)
            currentOnlinePosition = 0L
            currentOnlineDuration = (song.durationSeconds * 1000L).coerceAtLeast(0L)
            cachedOnlineLyrics = emptyList()
            playerManager.pauseIfOwner(VlcPlayerManager.Owner.LOCAL)
            setupOnlineActions()
            val state = onlinePlaybackManager.playbackState.value
            updateOnlinePlaybackState(song, onlinePlaybackManager.hasActivePlaybackRequest, state.currentPositionMs, currentOnlineDuration)
        }

        override fun onPlaybackStateChanged(song: OnlineSong, isPlaying: Boolean, positionMs: Long) {
            if (isTaskRemoved || currentSong != null) return
            Log.d("AuraPlaybackDebug", "PlaybackService onlinePlayerListener.onPlaybackStateChanged: ${song.title}, isPlaying=$isPlaying, pos=$positionMs")
            isOnlinePlaybackActive = true
            currentOnlinePosition = positionMs
            setupOnlineActions()
            val active = onlinePlaybackManager.hasActivePlaybackRequest
            updateOnlinePlaybackState(song, active, positionMs, currentOnlineDuration)
        }

        override fun onProgressUpdate(song: OnlineSong, positionMs: Long, durationMs: Long) {
            if (isOnlinePlaybackActive) {
                updateOnlinePosition(positionMs, durationMs)
            }
        }

        override fun onSeek(song: OnlineSong, positionMs: Long) {
            if (isOnlinePlaybackActive) {
                onOnlineSeek(positionMs)
            }
        }

        override fun onLyricsLoaded(song: OnlineSong, lyrics: com.aman.auramusic.online.lyrics.model.SongLyrics) {
            if (isOnlinePlaybackActive && currentOnlineSong?.id == song.id) {
                updateOnlineLyrics(song, lyrics.toLyricLines())
            }
        }

        override fun onPlaybackStopped(song: OnlineSong?) {
            Log.d("AuraPlaybackDebug", "PlaybackService onlinePlayerListener.onPlaybackStopped")
            stopOnlinePlayback()
            if (isTaskRemoved) stopSelf()
        }
    }

    inner class LocalBinder : Binder() {
        fun getService(): PlaybackService = this@PlaybackService
    }

    override fun onCreate() {
        super.onCreate()
        currentInstance = this
        notificationManager = PlaybackNotificationManager(this)
        userRepository = UserPreferencesRepository(this)
        // Share the online player and its single VlcPlayerManager/MediaSession with the UI.
        onlinePlaybackManager = OnlinePlaybackManagerHolder.get(this)
        onlinePlaybackManager.localPlaybackActiveProvider = { currentSong != null && !isOnlinePlaybackActive }
        playerManager = onlinePlaybackManager.vlcPlayerManager
        val sessionIntent = Intent(this, MainActivity::class.java)
            .setAction(SystemLaunchAction.OPEN_PLAYER.action)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        playerManager.setSessionActivity(
            PendingIntent.getActivity(
                this,
                0,
                sessionIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        )
        onlinePlaybackManager.addListener(onlinePlayerListener)
        restoreSleepTimer()
        
        PlaybackQueueCoordinator.registerDispatcher(object : PlaybackDispatcher {
            override fun playLocal(song: Song) {
                this@PlaybackService.play(song)
            }
            override fun playOnline(onlineSong: OnlineSong, startPositionMs: Long) {
                this@PlaybackService.isOnlinePlaybackActive = true
                this@PlaybackService.currentSong = null
                this@PlaybackService.playerManager.pauseIfOwner(VlcPlayerManager.Owner.LOCAL)
                onlinePlaybackManager.playSong(onlineSong, startPositionMs = startPositionMs)
            }
            override fun pauseLocal() {
                this@PlaybackService.playerManager.pauseIfOwner(VlcPlayerManager.Owner.LOCAL)
            }
            override fun pauseOnline() {
                onlinePlaybackManager.pause()
            }
            override fun isOnlineActive(): Boolean {
                return this@PlaybackService.isOnlinePlaybackActive
            }
        })
        PlaybackQueueCoordinator.addEngineSyncListener(queueSyncListener)

        setupActions()

        try {
            val filter = android.content.IntentFilter(android.media.AudioManager.ACTION_AUDIO_BECOMING_NOISY)
            androidx.core.content.ContextCompat.registerReceiver(
                this, routeReceiver, filter, androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED
            )
            isRouteReceiverRegistered = true
        } catch (e: SecurityException) {
            Log.e("AuraPlaybackDebug", "Failed to register audio route receiver", e)
        }

        serviceScope.launch {
            userRepository.settingsFlow.collect { settings ->
                playerManager.smartAudioFocusEnabled = settings.smartAudioFocus
                playerManager.isLyricActive = settings.lockscreenLyricsEnabled
                notificationManager.isLyricActive = settings.lockscreenLyricsEnabled
            }
        }

        serviceScope.launch {
            onlinePlaybackManager.playbackState.collect { state ->
                if (state.errorMessage == null || !isOnlinePlaybackActive || !isOnlinePlaying) return@collect
                val song = state.currentSong ?: return@collect
                if (currentOnlineSong?.id == song.id && currentOnlineSong?.source == song.source) {
                    updateOnlinePlaybackState(song, false, state.currentPositionMs, state.durationMs)
                }
            }
        }

        serviceScope.launch {
            PlaybackQueueCoordinator.repeatModeFlow.collect { mode ->
                _repeatMode.value = mode
            }
        }

        serviceScope.launch {
            PlaybackQueueCoordinator.isShuffledFlow.collect { shuffled ->
                _isShuffled.value = shuffled
            }
        }

        val listener = object : VlcPlayerManager.PlayerListener {
            private val checkpoint = com.aman.auramusic.online.player.PlaybackCheckpoint()

            override fun onProgress(position: Long, duration: Long) {
                val song = currentSong ?: return
                if (!isOnlinePlaybackActive && checkpoint.due(song.id.toString(), android.os.SystemClock.elapsedRealtime())) {
                    onlinePlaybackManager.listening.checkpoint()
                }
            }

            override fun onPlayingConfirmed() {
                if (!isOnlinePlaybackActive) currentSong?.let { onlinePlaybackManager.listening.playback(it.historyTrack(), true) }
            }

            override fun onFailure() {
                if (!isOnlinePlaybackActive) onlinePlaybackManager.listening.failed()
            }

            override fun onPlaybackState(isPlaying: Boolean) {
                if (isTaskRemoved) return
                Log.d("AuraPlaybackDebug", "PlaybackService onPlaybackState: isPlaying=$isPlaying, isTransitioning=${playerManager.isTransitioning}, currentSong=${currentSong?.title}")
                if (!isOnlinePlaybackActive && !isPlaying) onlinePlaybackManager.listening.pause()
                onlinePlaybackManager.notifyLocalPlaybackState(isPlaying)
                if (isPlaying) {
                    acquireWakeLock()
                } else if (!isAnyPlaybackActive()) {
                    releaseWakeLock()
                }
                currentSong?.let { song ->
                    if (isPlaying) {
                        startAsForeground(song, true)
                    } else {
                        // Do not show paused notification or detach if actively transitioning to next song
                        if (!playerManager.isTransitioning) {
                            startAsForeground(song, false)
                        } else {
                            Log.d("AuraPlaybackDebug", "PlaybackService: Suppressing paused notification during transition")
                        }
                    }
                }
            }

            override fun onEnd() {
                Log.d("AuraPlaybackDebug", "PlaybackService onEnd: currentSong=${currentSong?.title}")
                handlePlaybackEnd()
            }
        }
        localPlayerListener = listener
        playerManager.addListener(VlcPlayerManager.Owner.LOCAL, listener)
    }

    private var retryJob: Job? = null
    private var notificationJob: Job? = null
    private var lastEndHandledTimeMs: Long = 0L

    private fun handlePlaybackEnd() {
        if (sleepAtTrackEnd) {
            if (!isOnlinePlaybackActive) onlinePlaybackManager.listening.completed()
            sleepAtTrackEnd = false
            cancelSleepTimer()
            pausePlaybackForSleepTimer()
            return
        }
        val now = System.currentTimeMillis()
        if (now - lastEndHandledTimeMs < 500) {
            Log.d("AuraPlaybackDebug", "handlePlaybackEnd debounced duplicate trigger within 500ms")
            return
        }
        lastEndHandledTimeMs = now
        if (!isOnlinePlaybackActive) onlinePlaybackManager.listening.completed()
        Log.d("AuraPlaybackDebug", "handlePlaybackEnd called. RepeatMode: $repeatMode, currentSong: ${currentSong?.title}")
        val started = PlaybackQueueCoordinator.playNextTrack(isManual = false)
        if (!started) {
            Log.d("AuraPlaybackDebug", "handlePlaybackEnd: End of queue reached cleanly, pausing.")
            playerManager.pause()
        }
    }

    fun playNext(isManual: Boolean = false) {
        val started = PlaybackQueueCoordinator.playNextTrack(isManual)
        if (!started && queue.isNotEmpty()) {
            val currentIndex = queue.indexOfFirst { it.id == currentSong?.id }
            val nextIndex = currentIndex + 1
            if (nextIndex < queue.size) {
                play(queue[nextIndex])
            }
        }
    }

    fun playPrevious() {
        val started = PlaybackQueueCoordinator.playPreviousTrack()
        if (!started && queue.isNotEmpty()) {
            val currentIndex = queue.indexOfFirst { it.id == currentSong?.id }
            val prevIndex = if (currentIndex <= 0) queue.size - 1 else currentIndex - 1
            play(queue[prevIndex])
        }
    }

    private fun Song.historyTrack() = OnlineSong(
        id = "local_$id", title = title, artist = artist, album = album,
        artworkUrl = artworkUri.orEmpty(), durationSeconds = duration.coerceAtLeast(0L) / 1000L,
        source = com.aman.auramusic.online.model.AudioSource.LOCAL,
        streamUrl = uri.takeIf { it.startsWith("content://") } ?: filePath.ifBlank { uri },
        bitrate = "Local", format = filePath.substringAfterLast('.', "").uppercase(),
        extractorTier = "Device Storage", audioCodec = mimeType
    )

    fun play(song: Song, startPositionMs: Long = 0L) {
        Log.d("AuraPlaybackDebug", "play() called for: ${song.title} (${song.id})")
        isOnlinePlaybackActive = false
        currentOnlineSong = null
        isOnlinePlaying = false
        if (::onlinePlaybackManager.isInitialized) {
            onlinePlaybackManager.deactivateForLocalPlayback()
            onlinePlaybackManager.listening.select("local_${song.id}", restart = true)
        }
        setupActions()
        currentSong = song
        PlaybackQueueCoordinator.setCurrentLocalSong(song)
        playerManager.play(
            song.filePath,
            startMs = startPositionMs,
            lossless = com.aman.auramusic.online.player.losslessAudio(song.filePath, song.mimeType),
            owner = VlcPlayerManager.Owner.LOCAL
        )
        startAsForeground(song, isAnyPlaybackActive())
    }

    fun prepare(song: Song, positionMs: Long) {
        isOnlinePlaybackActive = false
        currentOnlineSong = null
        isOnlinePlaying = false
        if (::onlinePlaybackManager.isInitialized) {
            onlinePlaybackManager.deactivateForLocalPlayback()
            onlinePlaybackManager.listening.select(null)
            onlinePlaybackManager.listening.select("local_${song.id}")
        }
        setupActions()
        currentSong = song
        playerManager.prepare(
            song.filePath,
            positionMs,
            com.aman.auramusic.online.player.losslessAudio(song.filePath, song.mimeType),
            owner = VlcPlayerManager.Owner.LOCAL
        )
    }

    fun updateOnlineLyrics(song: OnlineSong, lyrics: List<LyricLine>) {
        if (!isOnlinePlaybackActive || currentOnlineSong?.id != song.id) return
        cachedOnlineLyrics = lyrics
        val displaySong = getOnlineDisplaySong(song) ?: song.toSong()
        lyricsRepository.cacheLyrics(displaySong, lyrics)

        val lyricInfoJson = ColorOSLyricPayload.generateLyricInfoJson(displaySong, lyrics)

        retryJob?.cancel()
        serviceScope.launch {
            val artwork = withContext(Dispatchers.IO) { notificationManager.loadArtwork(displaySong) }
            if (currentOnlineSong?.id != song.id || cachedOnlineLyrics !== lyrics) return@launch
            playerManager.setMetadata(displaySong.title, displaySong.artist, displaySong.album, displaySong.duration, artwork, lyricInfoJson)

            if (lyricInfoJson.isNotBlank()) {
                retryJob = launch {
                    kotlinx.coroutines.delay(800)
                    if (currentOnlineSong?.id == song.id) {
                        val currentDisplay = getOnlineDisplaySong(song) ?: displaySong
                        playerManager.setMetadata(currentDisplay.title, currentDisplay.artist, currentDisplay.album, currentDisplay.duration, artwork, lyricInfoJson)
                    }
                }
            }
        }
    }

    fun updateOnlinePlaybackState(
        song: OnlineSong,
        isPlaying: Boolean,
        positionMs: Long = 0L,
        durationMs: Long = 0L
    ) {
        if (!isOnlinePlaybackActive || isTaskRemoved) return
        val songChanged = currentOnlineSong?.id != song.id || currentOnlineSong?.source != song.source
        val playStateChanged = isOnlinePlaying != isPlaying
        currentOnlineSong = song
        isOnlinePlaying = isPlaying
        currentOnlinePosition = positionMs

        var durationChanged = false
        if (durationMs > 0L && durationMs != currentOnlineDuration) {
            currentOnlineDuration = durationMs
            durationChanged = true
        } else if (songChanged) {
            currentOnlineDuration = (song.durationSeconds * 1000L).coerceAtLeast(0L)
        }

        playerManager.updateSessionPlaybackState(isPlaying, positionMs)
        if (songChanged) {
            val displaySong = getOnlineDisplaySong(song) ?: song.toSong()
            cachedOnlineLyrics = lyricsRepository.peekLyrics(displaySong)
            updateOnlineNotification(song, isPlaying)

            serviceScope.launch {
                val lyrics = if (cachedOnlineLyrics.isNotEmpty()) {
                    cachedOnlineLyrics
                } else {
                    withContext(Dispatchers.IO) { lyricsRepository.lyricsFor(displaySong) }
                }
                if (lyrics.isNotEmpty() && currentOnlineSong?.id == song.id) {
                    updateOnlineLyrics(song, lyrics)
                }
            }
        } else if (playStateChanged || durationChanged || (isPlaying && !isInForeground)) {
            updateOnlineNotification(song, isPlaying)
        }
    }

    private var lastSessionUpdate = 0L

    private fun updateOnlinePosition(positionMs: Long, durationMs: Long = 0L) {
        if (!isOnlinePlaybackActive) return
        currentOnlinePosition = positionMs
        var durationUpdated = false
        if (durationMs > 0L && (currentOnlineDuration <= 0L || Math.abs(durationMs - currentOnlineDuration) > 2000L)) {
            currentOnlineDuration = durationMs
            durationUpdated = true
        }
        if (currentOnlineSong == null) return
        val now = android.os.SystemClock.elapsedRealtime()
        if (durationUpdated || now - lastSessionUpdate >= 1000L) {
            playerManager.updateSessionPlaybackState(isOnlinePlaying, positionMs)
            lastSessionUpdate = now
        }
        if (durationUpdated) {
            currentOnlineSong?.let { updateOnlineNotification(it, isOnlinePlaying) }
        }
    }

    private fun onOnlineSeek(positionMs: Long) {
        if (!isOnlinePlaybackActive) return
        currentOnlinePosition = positionMs
        if (currentOnlineSong == null) return
        playerManager.updateSessionPlaybackState(isOnlinePlaying, positionMs)
    }

    private fun restoreSleepTimer() {
        val snapshot = SleepTimerController.ensureLoaded(this)
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        sleepAtTrackEnd = snapshot.atTrackEnd
        _sleepAtTrackEndFlow.value = snapshot.atTrackEnd
        _sleepTimerEndTimeMs.value = snapshot.endWallMs
        if (::playerManager.isInitialized) {
            playerManager.setSleepFadeMultiplier(1f)
        }
        val endWallMs = snapshot.endWallMs ?: return
        val remainingMs = SleepTimerController.remainingMs(snapshot)
        if (remainingMs > 0L) {
            launchSleepTimerCountdown(endWallMs)
        } else {
            cancelSleepTimer()
        }
    }

    private fun launchSleepTimerCountdown(endWallMs: Long) {
        val initialRemainingMs = (endWallMs - System.currentTimeMillis()).coerceAtLeast(0L)
        if (initialRemainingMs <= 0L) {
            pausePlaybackForSleepTimer()
            return
        }
        val deadlineElapsed = SystemClock.elapsedRealtime() + initialRemainingMs
        sleepTimerJob = serviceScope.launch {
            while (true) {
                val remainingMs = deadlineElapsed - SystemClock.elapsedRealtime()
                if (remainingMs <= 0L) {
                    pausePlaybackForSleepTimer()
                    break
                }
                val fadeEnabled = SleepTimerController.current(this@PlaybackService).fadeEnabled
                if (fadeEnabled && remainingMs <= SleepTimerPolicy.FADE_DURATION_MS) {
                    val multiplier = SleepTimerPolicy.fadeMultiplier(remainingMs, fadeEnabled = true)
                    if (!isOnlinePlaybackActive && playerManager.activeOwner == VlcPlayerManager.Owner.LOCAL) {
                        playerManager.setSleepFadeMultiplier(multiplier)
                    } else {
                        playerManager.setSleepFadeMultiplier(1f)
                    }
                    kotlinx.coroutines.delay(minOf(250L, remainingMs))
                } else {
                    playerManager.setSleepFadeMultiplier(1f)
                    val untilFade = remainingMs - if (fadeEnabled) SleepTimerPolicy.FADE_DURATION_MS else 0L
                    val maxStep = if (remainingMs <= 30_000L) 5_000L else 60_000L
                    kotlinx.coroutines.delay(untilFade.coerceIn(250L, maxStep))
                }
            }
            sleepTimerJob = null
        }
    }

    fun startSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        if (::playerManager.isInitialized) {
            playerManager.setSleepFadeMultiplier(1f)
        }
        val snapshot = SleepTimerController.schedule(this, minutes)
        sleepAtTrackEnd = snapshot.atTrackEnd
        _sleepAtTrackEndFlow.value = snapshot.atTrackEnd
        _sleepTimerEndTimeMs.value = snapshot.endWallMs
        val endWallMs = snapshot.endWallMs ?: return
        launchSleepTimerCountdown(endWallMs)
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        sleepAtTrackEnd = false
        _sleepAtTrackEndFlow.value = false
        _sleepTimerEndTimeMs.value = null
        if (::playerManager.isInitialized) {
            playerManager.setSleepFadeMultiplier(1f)
        }
        SleepTimerController.clear(this)
    }

    fun pausePlaybackForSleepTimer() {
        Log.d("AuraPlaybackDebug", "Sleep timer expired; pausing active playback")
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        sleepAtTrackEnd = false
        _sleepAtTrackEndFlow.value = false
        _sleepTimerEndTimeMs.value = null
        SleepTimerController.clear(this)
        if (::onlinePlaybackManager.isInitialized && isOnlinePlaybackActive) {
            onlinePlaybackManager.pause()
            currentOnlineSong?.let {
                updateOnlinePlaybackState(it, isPlaying = false, positionMs = currentOnlinePosition, durationMs = currentOnlineDuration)
            }
        }
        if (playerManager.activeOwner == VlcPlayerManager.Owner.LOCAL && (playerManager.isPlaying() || playerManager.isTransitioning)) {
            playerManager.pause()
        }
        if (::playerManager.isInitialized) {
            playerManager.setSleepFadeMultiplier(1f)
        }
        currentSong?.let { startAsForeground(it, false) }
    }

    fun stopOnlinePlayback() {
        if (!isOnlinePlaybackActive) return
        Log.d("AuraPlaybackDebug", "stopOnlinePlayback called")
        cancelSleepTimer()
        isOnlinePlaybackActive = false
        currentOnlineSong = null
        isOnlinePlaying = false
        currentOnlineDuration = 0L
        cachedOnlineLyrics = emptyList()
        currentOnlinePosition = 0L
        setupActions()
        if (currentSong == null) {
            playerManager.clearSession()
        }
        stopAsForeground(removeNotification = true)
    }

    private fun publishPlayback(song: Song, playing: Boolean, artwork: android.graphics.Bitmap?) {
        if (isTaskRemoved) return
        if (playing) {
            detachJob?.cancel()
            detachJob = null
            acquireWakeLock()
        } else if (!isAnyPlaybackActive()) {
            releaseWakeLock()
            if (isInForeground && detachJob?.isActive != true) {
                detachJob = serviceScope.launch {
                    kotlinx.coroutines.delay(10 * 60_000L)
                    if (isInForeground && !isAnyPlaybackActive()) stopAsForeground(removeNotification = false)
                }
            }
        }
        try {
            val token = playerManager.getSessionToken()
            if (playing && !isInForeground) {
                promoteToForeground(notificationManager.createNotification(song, true, token, artwork))
            } else {
                notificationManager.show(song, playing, token, artwork)
            }
        } catch (e: RuntimeException) {
            Log.e("AuraPlaybackDebug", "Unable to publish media notification", e)
        }
        AuraPlaybackWidgetProvider.requestUpdate(this, song, playing, artwork)
    }

    private fun updateOnlineNotification(
        onlineSong: OnlineSong,
        isPlaying: Boolean
    ) {
        val displaySong = getOnlineDisplaySong(onlineSong) ?: onlineSong.toSong()
        val isSameSong = currentOnlineSong?.id == onlineSong.id
        Log.d("AuraPlaybackDebug", "updateOnlineNotification: song=${onlineSong.title}, isPlaying=$isPlaying, isOnlinePlaying=$isOnlinePlaying")

        retryJob?.cancel()
        notificationJob?.cancel()

        // 1. Immediate fast notification to maintain foreground service state without network delay
        val fastArtwork = notificationManager.loadArtworkFast(displaySong)
        val initialLyrics = if (cachedOnlineLyrics.isNotEmpty()) {
            cachedOnlineLyrics
        } else {
            lyricsRepository.peekLyrics(displaySong).also { if (it.isNotEmpty()) cachedOnlineLyrics = it }
        }
        val initialLyricInfo = when {
            initialLyrics.isNotEmpty() -> ColorOSLyricPayload.generateLyricInfoJson(displaySong, initialLyrics)
            isSameSong -> null
            else -> ""
        }
        playerManager.setMetadata(
            displaySong.title,
            displaySong.artist,
            displaySong.album,
            displaySong.duration,
            fastArtwork,
            lyricInfoJson = initialLyricInfo
        )
        publishPlayback(displaySong, isPlaying, fastArtwork)

        // 2. Asynchronous high-resolution artwork & metadata update
        notificationJob = serviceScope.launch {
            val artwork = withContext(Dispatchers.IO) { notificationManager.loadArtwork(displaySong) }

            // Guard against stale track or state change during async artwork loading
            if (currentOnlineSong?.id != onlineSong.id || isOnlinePlaying != isPlaying) {
                Log.d("AuraPlaybackDebug", "updateOnlineNotification: state changed during async artwork load, aborting stale update")
                return@launch
            }

            val lyricInfoJson = ColorOSLyricPayload.generateLyricInfoJson(displaySong, cachedOnlineLyrics)
            playerManager.setMetadata(displaySong.title, displaySong.artist, displaySong.album, displaySong.duration, artwork ?: fastArtwork, lyricInfoJson)

            if (artwork != null && artwork !== fastArtwork) publishPlayback(displaySong, isPlaying, artwork)

            if (lyricInfoJson.isNotBlank()) {
                retryJob = launch {
                    kotlinx.coroutines.delay(800)
                    if (currentOnlineSong?.id == onlineSong.id) {
                        playerManager.setMetadata(displaySong.title, displaySong.artist, displaySong.album, displaySong.duration, artwork ?: fastArtwork, lyricInfoJson)
                    }
                }
            }
        }
    }

    private fun setupActions() {
        PlaybackActionRegistry.onSetPlaying = null
        PlaybackActionRegistry.onPlayPause = { playerManager.togglePlayPause() }
        PlaybackActionRegistry.onStop = {
            playerManager.pause()
            stopAsForeground(removeNotification = false)
        }
        PlaybackActionRegistry.onNext = { playNext(isManual = true) }
        PlaybackActionRegistry.onPrevious = { playPrevious() }
        PlaybackActionRegistry.onSeekTo = { playerManager.seekTo(it) }
        PlaybackActionRegistry.onSeekBy = { delta ->
            val dur = playerManager.duration()
            val target = (playerManager.position() + delta).let {
                if (dur > 0L) it.coerceIn(0L, dur) else it.coerceAtLeast(0L)
            }
            playerManager.seekTo(target)
        }
        PlaybackActionRegistry.onLyricToggle = {
            Log.d("AuraPlaybackDebug", "Lyric action triggered from notification or media session")
            serviceScope.launch {
                val next = !playerManager.isLyricActive
                playerManager.isLyricActive = next
                notificationManager.isLyricActive = next
                playerManager.updatePlaybackState()
                if (isOnlinePlaybackActive && currentOnlineSong != null) {
                    updateOnlineNotification(currentOnlineSong!!, isOnlinePlaying)
                } else if (currentSong != null) {
                    startAsForeground(currentSong!!, playerManager.isPlaying())
                }
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder = binder

    private sealed class ResumeTarget {
        data class Online(val song: OnlineSong, val queue: List<OnlineSong>, val positionMs: Long) : ResumeTarget()
        data class Local(val song: Song, val positionMs: Long) : ResumeTarget()
    }

    @Suppress("DEPRECATION")
    private fun extractKeyEvent(intent: Intent): KeyEvent? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
        } else {
            intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT)
        }

    private fun resumeLastPlayback(startId: Int): Boolean {
        if (isTaskRemoved) {
            runCatching { promoteToForeground(notificationManager.createResumeNotification()) }
            stopAsForeground(removeNotification = true)
            stopSelf(startId)
            return false
        }
        if (isOnlinePlaybackActive && currentOnlineSong != null) {
            if (!isInForeground) {
                val song = getOnlineDisplaySong() ?: currentOnlineSong!!.toSong()
                try {
                    promoteToForeground(notificationManager.createNotification(song, true, playerManager.getSessionToken()))
                } catch (e: RuntimeException) {
                    Log.e("AuraPlaybackDebug", "Unable to enter foreground for online resume", e)
                    stopSelf(startId)
                    return false
                }
            }
            onlinePlaybackManager.setPlaying(true)
            return true
        }
        val local = currentSong
        if (local != null) {
            if (!playerManager.isPlaying() && !playerManager.isTransitioning) {
                playerManager.togglePlayPause()
            }
            startAsForeground(local, true)
            return true
        }
        if (!isInForeground) {
            try {
                promoteToForeground(notificationManager.createResumeNotification())
            } catch (e: RuntimeException) {
                Log.e("AuraPlaybackDebug", "Unable to enter foreground for resume", e)
                stopSelf(startId)
                return false
            }
        }
        serviceScope.launch {
            val target = withContext(Dispatchers.IO) {
                val localOnly = getSharedPreferences("apple_music_library_store", MODE_PRIVATE)
                    .getBoolean("local_only_mode", false)
                val sourceType = LastPlayedStore.getLastSourceType(this@PlaybackService)
                if (sourceType == LastPlayedStore.SOURCE_ONLINE) {
                    val song = LastPlayedStore.getLastOnlineSong(this@PlaybackService) ?: return@withContext null
                    val queue = LastPlayedStore.getLastOnlineQueue(this@PlaybackService)
                    if (com.aman.auramusic.online.util.PersistedQueue.needsLibrary(queue)) return@withContext null
                    val isSongOffline = song.source == com.aman.auramusic.online.model.AudioSource.LOCAL ||
                        (song.extractorTier == "Offline Download" && song.streamUrl.isNotBlank())
                    if (localOnly && !isSongOffline) return@withContext null
                    val restored = queue.firstOrNull { it.id == song.id && it.source == song.source } ?: song
                    ResumeTarget.Online(restored, queue.ifEmpty { listOf(restored) }, LastPlayedStore.getLastPosition(this@PlaybackService))
                } else {
                    val songId = LastPlayedStore.getLastOfflineSongId(this@PlaybackService)
                    if (songId == -1L) return@withContext null
                    val found = runCatching {
                        MusicRepository(this@PlaybackService).getAllSongs().firstOrNull { it.id == songId }
                    }.getOrNull() ?: return@withContext null
                    ResumeTarget.Local(found, LastPlayedStore.getLastPosition(this@PlaybackService))
                }
            }
            if (isTaskRemoved) {
                stopAsForeground(removeNotification = true)
                stopSelf(startId)
                return@launch
            }
            when (target) {
                is ResumeTarget.Online -> {
                    isOnlinePlaybackActive = true
                    currentSong = null
                    playerManager.pauseIfOwner(VlcPlayerManager.Owner.LOCAL)
                    setupOnlineActions()
                    onlinePlaybackManager.playSong(target.song, target.queue, target.positionMs)
                }
                is ResumeTarget.Local -> {
                    play(target.song, target.positionMs)
                }
                null -> {
                    stopAsForeground(removeNotification = true)
                    stopSelf(startId)
                }
            }
        }
        return true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            START_PLAYBACK -> {
                if (isTaskRemoved) {
                    if (!isInForeground) runCatching { promoteToForeground(notificationManager.createResumeNotification()) }
                    stopAsForeground(removeNotification = true)
                    stopSelf(startId)
                    return START_NOT_STICKY
                }
                val state = onlinePlaybackManager.playbackState.value
                val song = state.currentSong
                if (!isInForeground && currentSong == null && song != null) {
                    val active = onlinePlaybackManager.hasActivePlaybackRequest
                    try {
                        promoteToForeground(notificationManager.createNotification(song.toSong(), active, playerManager.getSessionToken()))
                    } catch (e: RuntimeException) {
                        Log.e("AuraPlaybackDebug", "Unable to enter playback foreground", e)
                        stopSelf(startId)
                        return START_NOT_STICKY
                    }
                    onlinePlayerListener.onSongChanged(song)
                    if (!active) stopAsForeground(removeNotification = false)
                } else if (!isInForeground) {
                    val local = currentSong
                    if (local == null || !isAnyPlaybackActive()) {
                        runCatching { promoteToForeground(notificationManager.createResumeNotification()) }
                        stopAsForeground(removeNotification = true)
                        stopSelf(startId)
                        return START_NOT_STICKY
                    } else startAsForeground(local, true)
                }
            }
            SystemLaunchAction.RESUME_LAST.action -> {
                if (!resumeLastPlayback(startId)) return START_NOT_STICKY
            }
            Intent.ACTION_MEDIA_BUTTON -> {
                if (currentSong != null || currentOnlineSong != null) {
                    if (!isInForeground) {
                        val activeSong = currentSong ?: getOnlineDisplaySong()
                        if (activeSong != null) {
                            try {
                                promoteToForeground(notificationManager.createNotification(activeSong, isAnyPlaybackActive(), playerManager.getSessionToken()))
                            } catch (e: RuntimeException) {
                                Log.e("AuraPlaybackDebug", "Unable to enter foreground for media button", e)
                                stopSelf(startId)
                                return START_NOT_STICKY
                            }
                        }
                    }
                    playerManager.handleMediaButtonEvent(intent)
                } else {
                    val keyEvent = extractKeyEvent(intent)
                    val shouldResume = keyEvent != null &&
                        keyEvent.action == KeyEvent.ACTION_DOWN &&
                        keyEvent.repeatCount == 0 &&
                        (keyEvent.keyCode == KeyEvent.KEYCODE_MEDIA_PLAY ||
                            keyEvent.keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE ||
                            keyEvent.keyCode == KeyEvent.KEYCODE_HEADSETHOOK)
                    if (shouldResume) {
                        if (!resumeLastPlayback(startId)) return START_NOT_STICKY
                    } else {
                        if (!isInForeground) {
                            runCatching { promoteToForeground(notificationManager.createResumeNotification()) }
                        }
                        stopAsForeground(removeNotification = true)
                        stopSelf(startId)
                        return START_NOT_STICKY
                    }
                }
            }
            else -> if (intent != null && currentSong == null && currentOnlineSong == null) {
                onlinePlaybackManager.playbackState.value.currentSong?.let(onlinePlayerListener::onSongChanged)
            } else if (intent == null) {
                Log.d("AuraPlaybackDebug", "PlaybackService restarted with null intent (system recreation)")
                if (!isOnlinePlaybackActive && currentSong == null) {
                    serviceScope.launch {
                        val saved = withContext(Dispatchers.IO) {
                            if (LastPlayedStore.getLastSourceType(this@PlaybackService) != LastPlayedStore.SOURCE_ONLINE) return@withContext null
                            val song = LastPlayedStore.getLastOnlineSong(this@PlaybackService) ?: return@withContext null
                            val queue = LastPlayedStore.getLastOnlineQueue(this@PlaybackService)
                            if (com.aman.auramusic.online.util.PersistedQueue.needsLibrary(queue)) return@withContext null
                            val restored = queue.firstOrNull { it.id == song.id && it.source == song.source }
                                ?: return@withContext null
                            Triple(restored, LastPlayedStore.getLastPosition(this@PlaybackService), queue)
                        }
                        if (!isTaskRemoved && saved != null && currentSong == null && onlinePlaybackManager.playbackState.value.currentSong == null && !onlinePlaybackManager.isTransitioning) {
                            onlinePlaybackManager.prepareSong(saved.first, saved.second, saved.third)
                        }
                    }
                }
            }
        }
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        val stopOnDismiss = getSharedPreferences("aura_playback_options", MODE_PRIVATE).getBoolean("stop", true)
        if (!stopOnDismiss) {
            if (!isInForeground && isAnyPlaybackActive()) {
                if (isOnlinePlaybackActive) currentOnlineSong?.let { updateOnlineNotification(it, true) }
                else currentSong?.let { startAsForeground(it, true) }
            }
            return
        }
        isTaskRemoved = true

        Log.d("AuraPlaybackDebug", "Task removed; stopping online and local playback")
        cancelSleepTimer()
        if (::onlinePlaybackManager.isInitialized && isOnlinePlaybackActive) {
            onlinePlaybackManager.pause()
        }
        playerManager.pause()
        stopAsForeground(removeNotification = true)
        stopSelf()
    }

    fun getPlayerManager(): VlcPlayerManager = playerManager
    fun getNotificationManager(): PlaybackNotificationManager = notificationManager

    fun startAsForeground(song: Song, isPlaying: Boolean) {
        Log.d("AuraPlaybackDebug", "startAsForeground: song=${song.title}, isPlaying=$isPlaying")
        val isSameSong = currentSong?.id == song.id
        currentSong = song

        retryJob?.cancel()
        notificationJob?.cancel()

        // 1. Immediately create and attach foreground notification with cached/local artwork.
        // This guarantees the service is promoted to / kept in foreground instantly without
        // waiting for network I/O or LRCLIB fetching.
        val fastArtwork = notificationManager.loadArtworkFast(song)
        val cachedLyrics = lyricsRepository.peekLyrics(song)
        val initialLyricInfo = when {
            cachedLyrics.isNotEmpty() -> ColorOSLyricPayload.generateLyricInfoJson(song, cachedLyrics)
            isSameSong -> null
            else -> ""
        }
        playerManager.setMetadata(
            song.title,
            song.artist,
            song.album,
            song.duration,
            fastArtwork,
            lyricInfoJson = initialLyricInfo
        )
        publishPlayback(song, isPlaying, fastArtwork)

        // 2. Asynchronously load high-resolution artwork, lyrics, and metadata
        notificationJob = serviceScope.launch {
            val artwork = withContext(Dispatchers.IO) { notificationManager.loadArtwork(song) }
            val lyrics = if (cachedLyrics.isNotEmpty()) {
                cachedLyrics
            } else {
                withContext(Dispatchers.IO) { lyricsRepository.lyricsFor(song) }
            }

            // Guard against stale track if user or queue shifted during background load
            if (currentSong?.id != song.id || isOnlinePlaybackActive) {
                Log.d("AuraPlaybackDebug", "startAsForeground: song changed during async load, discarding stale update")
                return@launch
            }

            val lyricInfoJson = ColorOSLyricPayload.generateLyricInfoJson(song, lyrics)
            playerManager.setMetadata(song.title, song.artist, song.album, song.duration, artwork ?: fastArtwork, lyricInfoJson)

            if (artwork != null && artwork !== fastArtwork) publishPlayback(song, isPlaying, artwork)

            if (lyricInfoJson.isNotBlank()) {
                retryJob = launch {
                    kotlinx.coroutines.delay(800)
                    if (currentSong?.id == song.id) {
                        playerManager.setMetadata(song.title, song.artist, song.album, song.duration, artwork ?: fastArtwork, lyricInfoJson)
                    }
                }
            }
        }
    }

    private fun promoteToForeground(notification: android.app.Notification) {
        val type = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        } else 0
        androidx.core.app.ServiceCompat.startForeground(
            this,
            PlaybackNotificationManager.NOTIFICATION_ID,
            notification,
            type
        )
        isInForeground = true
    }

    fun stopAsForeground(removeNotification: Boolean) {
        Log.d("AuraPlaybackDebug", "stopAsForeground called: removeNotification=$removeNotification")
        detachJob?.cancel()
        detachJob = null
        if (removeNotification) {
            retryJob?.cancel()
            notificationJob?.cancel()
        }
        releaseWakeLock()
        stopForeground(if (removeNotification) STOP_FOREGROUND_REMOVE else STOP_FOREGROUND_DETACH)
        isInForeground = false
        if (removeNotification) {
            notificationManager.clear()
            AuraPlaybackWidgetProvider.requestUpdate(this, null, false, null)
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) notificationManager.trimArtwork()
    }

    override fun onDestroy() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        if (::playerManager.isInitialized) {
            playerManager.setSleepFadeMultiplier(1f)
        }
        Log.d("AuraPlaybackDebug", "PlaybackService onDestroy called")
        if (isRouteReceiverRegistered) {
            runCatching { unregisterReceiver(routeReceiver) }
            isRouteReceiverRegistered = false
        }
        releaseWakeLock()
        notificationJob?.cancel()
        retryJob?.cancel()
        serviceScope.cancel()
        localPlayerListener?.let {
            if (::playerManager.isInitialized) playerManager.removeListener(it)
            localPlayerListener = null
        }
        if (::onlinePlaybackManager.isInitialized) {
            onlinePlaybackManager.removeListener(onlinePlayerListener)
            onlinePlaybackManager.localPlaybackActiveProvider = { false }
            OnlinePlaybackManagerHolder.releaseIfCreated()
        }
        if (currentInstance == this) {
            PlaybackActionRegistry.onSetPlaying = null
            PlaybackActionRegistry.onPlayPause = null
            PlaybackActionRegistry.onStop = null
            PlaybackActionRegistry.onNext = null
            PlaybackActionRegistry.onPrevious = null
            PlaybackActionRegistry.onSeekTo = null
            PlaybackActionRegistry.onSeekBy = null
            PlaybackActionRegistry.onLyricToggle = null
        }
        PlaybackQueueCoordinator.unregisterDispatcher()
        PlaybackQueueCoordinator.removeEngineSyncListener(queueSyncListener)
        if (currentInstance == this) {
            currentInstance = null
        }
        super.onDestroy()
    }
}
