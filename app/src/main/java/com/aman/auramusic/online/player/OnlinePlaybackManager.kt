package com.aman.auramusic.online.player

import android.content.Context
import com.aman.auramusic.online.lyrics.model.activeLyricIndex
import android.media.AudioManager
import android.media.AudioDeviceInfo
import android.media.AudioDeviceCallback
import com.aman.auramusic.playback.PlaybackQueueCoordinator as Queue
import com.aman.auramusic.playback.SignalOutput
import com.aman.auramusic.playback.liveOutput
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.aman.auramusic.online.model.AudioSource
import com.aman.auramusic.online.model.OnlineSong
import com.aman.auramusic.online.model.PlaybackState
import com.aman.auramusic.online.model.StreamingEngine
import com.aman.auramusic.online.model.toOnlineSong
import com.aman.auramusic.online.network.repository.OnlineMusicRepository
import com.aman.auramusic.online.util.LastPlayedStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

internal class PlaybackCheckpoint {
    private var track: String? = null
    private var savedAt = 0L

    fun due(id: String, now: Long): Boolean {
        if (track != id) {
            track = id
            savedAt = now
            return false
        }
        if (now - savedAt < 5000L) return false
        savedAt = now
        return true
    }
}

internal enum class ActiveAudioBackend { EXO, VLC_ONLINE, VLC_LOCAL, IFRAME }

internal data class SignalPathSnapshot(
    val backend: ActiveAudioBackend?,
    val source: String?,
    val sourceRate: Int?,
    val output: SignalOutput?,
    val device: AudioDeviceInfo?,
    val vlcPcm: Boolean
)

internal data class AudioRouteCandidate(val id: String, val name: String, val type: Int)
internal data class AudioDeviceCandidate(val id: Int, val name: String, val address: String, val type: Int)

internal fun resolveActiveAudioBackend(
    isUsingIFramePlayer: Boolean,
    isUsingVlcPlayer: Boolean,
    isServiceLocalActive: Boolean,
    isVlcOwnerLocal: Boolean,
    isVlcPlaying: Boolean
): ActiveAudioBackend = when {
    isUsingIFramePlayer -> ActiveAudioBackend.IFRAME
    isVlcOwnerLocal && (isServiceLocalActive || isVlcPlaying) -> ActiveAudioBackend.VLC_LOCAL
    isUsingVlcPlayer -> ActiveAudioBackend.VLC_ONLINE
    else -> ActiveAudioBackend.EXO
}

internal fun matchRouteForDevice(
    routes: List<AudioRouteCandidate>,
    device: AudioDeviceCandidate
): AudioRouteCandidate? {
    val byType = routes.filter { it.type == device.type }
    if (byType.size == 1) return byType.first()
    if (byType.isEmpty() || device.name.isBlank()) return null
    val byName = byType.filter { it.name.equals(device.name, ignoreCase = true) }
    return byName.singleOrNull()
}

internal fun matchAudioDeviceForRoute(
    devices: List<AudioDeviceCandidate>,
    route: AudioRouteCandidate
): AudioDeviceCandidate? {
    val byType = devices.filter { it.type == route.type }
    if (byType.size == 1) return byType.first()
    if (byType.isEmpty() || route.name.isBlank()) return null
    val byName = byType.filter { it.name.equals(route.name, ignoreCase = true) }
    return byName.singleOrNull()
}

/**
 * Unified Online Audio Playback Engine orchestrating ExoPlayer and RiPlay IFrame Player.
 * - JioSaavn: Plays untouched high-fidelity 320kbps streams on AndroidX Media3 ExoPlayer with caching.
 * - YouTube Music: Offers 4 selectable engine strategies inspired by the research repositories:
 *     1. RiPlay (fast4x/RiPlay): Headless YouTube IFrame Player wrapper (100% zero-block, immune to scraper breakages).
 *     2. BitChord (kushagrasinghx/BitChord): InnerTubeX multi-client rotation.
 *     3. DA-Tunes (VikrantRuhela/DA-Tunes): Direct audio stream manifest resolver.
 *     4. Obsidian (cr7pt0gr4ph7/obsidian): Web stream controller.
 */
@OptIn(UnstableApi::class)
class OnlinePlaybackManager(
    private val context: Context,
    repository: OnlineMusicRepository? = null
) {
    val sharedRepository by lazy { repository ?: OnlineMusicRepository() }

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var playJob: Job? = null
    private var playGeneration: Long = 0L
    private var progressJob: Job? = null
    private var lyricsJob: Job? = null
    private var preloadJob: Job? = null
    private var fadeInJob: Job? = null
    @Volatile
    private var crossfadeEnabled: Boolean = false
    @Volatile
    private var gaplessEnabled: Boolean = true
    private val lyricsManager by lazy { LyricsManager(httpClient = sharedRepository.httpClient, context = context) }
    private val _lyricsOffsetMs = MutableStateFlow(0L)
    internal val lyricsOffsetMs: StateFlow<Long> = _lyricsOffsetMs.asStateFlow()
    @Volatile private var activeLyricsOffsetMs: Long = 0L
    private var lyricsOffsetGeneration: Long = 0L

    private fun resetLyricsOffset() {
        lyricsOffsetGeneration++
        activeLyricsOffsetMs = 0L
        _lyricsOffsetMs.value = 0L
    }

    internal fun reloadLyricsOffset(song: OnlineSong): Long {
        val loaded = lyricsManager.getOffsetMs(song)
        val state = _playbackState.value
        if (state.currentSong?.id == song.id && state.currentSong.source == song.source) {
            lyricsOffsetGeneration++
            activeLyricsOffsetMs = loaded
            _lyricsOffsetMs.value = loaded
            val effectivePos = LyricsOffsets.effectivePositionMs(state.currentPositionMs, loaded)
            val newIdx = state.currentLyrics?.findActiveLineIndex(effectivePos) ?: -1
            _playbackState.update { it.copy(activeLyricsLineIndex = newIdx) }
        }
        return loaded
    }

    internal fun setLyricsOffsetMs(song: OnlineSong, offsetMs: Long): Long {
        val saved = lyricsManager.setOffsetMs(song, offsetMs)
        val state = _playbackState.value
        if (state.currentSong?.id == song.id && state.currentSong.source == song.source) {
            lyricsOffsetGeneration++
            activeLyricsOffsetMs = saved
            _lyricsOffsetMs.value = saved
            val effectivePos = LyricsOffsets.effectivePositionMs(state.currentPositionMs, saved)
            val newIdx = state.currentLyrics?.findActiveLineIndex(effectivePos) ?: -1
            _playbackState.update { it.copy(activeLyricsLineIndex = newIdx) }
        }
        return saved
    }

    internal suspend fun importLocalLyrics(
        song: OnlineSong,
        rawText: String
    ): com.aman.auramusic.online.lyrics.model.SongLyrics? {
        val parsed = kotlinx.coroutines.withContext(Dispatchers.IO) {
            lyricsManager.importLocalLyrics(song, rawText)
        } ?: return null
        val state = _playbackState.value
        if (state.currentSong?.id == song.id && state.currentSong.source == song.source) {
            val effectivePos = LyricsOffsets.effectivePositionMs(state.currentPositionMs, activeLyricsOffsetMs)
            val activeLine = parsed.findActiveLineIndex(effectivePos)
            _playbackState.update {
                it.copy(currentLyrics = parsed, activeLyricsLineIndex = activeLine, isLoadingLyrics = false)
            }
            dispatchLyricsLoaded(song, parsed)
        }
        return parsed
    }

    internal suspend fun removeLocalLyrics(song: OnlineSong): Boolean {
        val removed = kotlinx.coroutines.withContext(Dispatchers.IO) {
            lyricsManager.removeLocalLyrics(song)
        }
        val state = _playbackState.value
        if (removed && state.currentSong?.id == song.id && state.currentSong.source == song.source) {
            loadSongLyrics(song, preferCached = false)
        }
        return removed
    }

    internal suspend fun hasLocalLyrics(song: OnlineSong): Boolean =
        kotlinx.coroutines.withContext(Dispatchers.IO) { lyricsManager.hasLocalLyrics(song) }

    internal suspend fun lyricsCacheStats(): LyricsCacheStats =
        kotlinx.coroutines.withContext(Dispatchers.IO) { lyricsManager.cacheStats() }

    internal suspend fun clearLyricsCache(): Long =
        kotlinx.coroutines.withContext(Dispatchers.IO) { lyricsManager.clearCache() }

    private val _playbackState = MutableStateFlow(PlaybackState())
    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()
    private val section = SectionRepeat()
    internal val sectionRepeat = section.range

    private val _preferredDeviceId = MutableStateFlow<Int?>(null)
    val preferredDeviceIdFlow: StateFlow<Int?> = _preferredDeviceId.asStateFlow()
    val preferredDeviceId: Int? get() = _preferredDeviceId.value

    interface PlaybackEventListener {
        fun onSongChanged(song: OnlineSong) {}
        /** Return true to consume natural completion and prevent queue advancement. */
        fun onSongEnded(song: OnlineSong): Boolean = false
        fun onPlaybackStateChanged(song: OnlineSong, isPlaying: Boolean, positionMs: Long) {}
        fun onProgressUpdate(song: OnlineSong, positionMs: Long, durationMs: Long = 0L) {}
        fun onSeek(song: OnlineSong, positionMs: Long) {}
        fun onLyricsLoaded(song: OnlineSong, lyrics: com.aman.auramusic.online.lyrics.model.SongLyrics) {}
        fun onPlaybackStopped(song: OnlineSong?) {}
    }

    var eventListener: PlaybackEventListener? = null
    private val listeners = java.util.concurrent.CopyOnWriteArrayList<PlaybackEventListener>()

    fun addListener(listener: PlaybackEventListener) {
        if (!listeners.contains(listener)) {
            listeners.add(listener)
        }
    }

    fun removeListener(listener: PlaybackEventListener) {
        listeners.remove(listener)
    }

    private fun dispatchSongChanged(song: OnlineSong) {
        eventListener?.onSongChanged(song)
        listeners.forEach { runCatching { it.onSongChanged(song) } }
    }

    private fun dispatchPlaybackStateChanged(song: OnlineSong, isPlaying: Boolean, positionMs: Long) {
        if (!isUsingVlcPlayer || !isPlaying) listening.playback(song, isPlaying && !_playbackState.value.isBuffering)
        eventListener?.onPlaybackStateChanged(song, isPlaying, positionMs)
        listeners.forEach { runCatching { it.onPlaybackStateChanged(song, isPlaying, positionMs) } }
    }

    internal val listening = com.aman.auramusic.ui.applemusic.ListeningHistory(context)
    private val checkpoint = PlaybackCheckpoint()
    private val persistenceDispatcher = Dispatchers.IO.limitedParallelism(1)

    private fun persistPosition(song: OnlineSong, positionMs: Long) {
        scope.launch(persistenceDispatcher) {
            LastPlayedStore.updatePosition(context, positionMs, song)
        }
    }

    private fun dispatchProgressUpdate(song: OnlineSong, positionMs: Long, durationMs: Long = 0L) {
        if (positionMs > 0 && !isTransitioning && checkpoint.due(song.id, android.os.SystemClock.elapsedRealtime())) {
            listening.checkpoint()
            persistPosition(song, positionMs)
        }
        eventListener?.onProgressUpdate(song, positionMs, durationMs)
        listeners.forEach { runCatching { it.onProgressUpdate(song, positionMs, durationMs) } }
    }

    private fun dispatchSeek(song: OnlineSong, positionMs: Long) {
        eventListener?.onSeek(song, positionMs)
        listeners.forEach { runCatching { it.onSeek(song, positionMs) } }
    }

    private fun dispatchLyricsLoaded(song: OnlineSong, lyrics: com.aman.auramusic.online.lyrics.model.SongLyrics) {
        eventListener?.onLyricsLoaded(song, lyrics)
        listeners.forEach { runCatching { it.onLyricsLoaded(song, lyrics) } }
    }

    private fun dispatchPlaybackStopped(song: OnlineSong?) {
        eventListener?.onPlaybackStopped(song)
        listeners.forEach { runCatching { it.onPlaybackStopped(song) } }
    }

    private var isUsingIFramePlayer = false
    val isUsingIFramePlayerNow: Boolean get() = isUsingIFramePlayer
    private var isUsingVlcPlayer = false
    internal val vlcPlayerManager = com.aman.auramusic.playback.VlcPlayerManager(context)
    internal var localPlaybackActiveProvider: () -> Boolean = { false }
    private val localMediaResolver = com.aman.auramusic.download.LocalMediaResolver(context)
    private var hasStartedPlaybackForCurrentSong = false
    @Volatile var isTransitioning: Boolean = false
        private set
    private var lastEndHandledTimeMs: Long = 0L
    private var streamRecovery = StreamRecovery()
    private var muteMonitorJob: Job? = null
    private var routeRequestToken: Long = 0L
    private val engineSyncListener: (List<com.aman.auramusic.playback.QueueTrack>) -> Unit = { tracks ->
        val onlineTracks = tracks.mapNotNull { it.onlineSong ?: it.song.toOnlineSong() }
        val state = _playbackState.value
        val current = state.currentSong
        val newIdx = if (current != null) onlineTracks.indexOfFirst { it.id == current.id && it.source == current.source } else -1
        _playbackState.update { it.copy(queue = onlineTracks, queueIndex = newIdx) }
        val selected = Queue.currentTrack?.onlineSong
        if (current != null && newIdx >= 0 && selected != null && selected.id == current.id &&
            selected.source == current.source && !localPlaybackActiveProvider()
        ) {
            scope.launch(persistenceDispatcher) {
                LastPlayedStore.saveOnline(context, current, state.currentPositionMs, onlineTracks)
            }
        }
    }

    private val options = context.playbackOptions()
    private val stereo = StereoProcessor()
    private var proSettings = options.audioPro()
    private val matchEnabled = MutableStateFlow(options.getBoolean(SMART_MATCH, false))
    internal val smartMatchEnabled = matchEnabled.asStateFlow()
    @Volatile private var matchIndex: SmartMatchIndex? = null
    private var activeMatch: OnlineSong? = null
    private var recoveringMatch = false

    internal suspend fun setMatchLibrary(library: List<OnlineSong>) {
        matchIndex = null
        if (library.isEmpty() || !matchEnabled.value) return
        val index = kotlinx.coroutines.withContext(Dispatchers.Default) { SmartMatchIndex(library) }
        if (matchEnabled.value) matchIndex = index
    }

    private suspend fun findLocalMatch(song: OnlineSong): OnlineSong? {
        val index = matchIndex ?: return null
        val prefer = options.getBoolean(SMART_LOSSLESS, true)
        val match = kotlinx.coroutines.withContext(Dispatchers.IO) {
            selectReadableMatch(index.candidates(song, prefer), prefer) { track ->
                val uri = if (track.streamUrl.startsWith('/')) android.net.Uri.fromFile(java.io.File(track.streamUrl))
                    else android.net.Uri.parse(track.streamUrl)
                val readable = try {
                    context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length != 0L } == true
                } catch (_: java.io.IOException) { false }
                  catch (_: SecurityException) { false }
                  catch (_: IllegalArgumentException) { false }
                if (!readable) return@selectReadableMatch null
                if (track.format != "AAC / ALAC") return@selectReadableMatch track
                when (detectLocalAudioMime(uri)) {
                    "audio/alac", "audio/x-alac" -> track.copy(format = "ALAC", audioCodec = "ALAC", bitrate = "Lossless")
                    "audio/mp4a-latm", "audio/aac" -> track.copy(format = "AAC", audioCodec = "AAC", bitrate = "Local")
                    else -> track.copy(format = "M4A", audioCodec = "M4A", bitrate = "Local")
                }
            }
        }
        return match?.takeIf { matchIndex === index && !localOnly && matchEnabled.value }
    }

    @Volatile private var pausedByRequest = false
    internal val hasActivePlaybackRequest: Boolean
        get() = !pausedByRequest && playbackState.value.let { state ->
            state.errorMessage == null && (state.isPlaying || state.isBuffering || isTransitioning)
        }

    private fun stopPreviousRoute() {
        playGeneration++
        playJob?.cancel()
        fadeInJob?.cancel()
        stopProgressTracker()
        listening.pause()
        isTransitioning = true
        isUsingVlcPlayer = false
        vlcPlayerManager.retireOnlinePlayer()
        if (isUsingIFramePlayer) {
            isUsingIFramePlayer = false
            youTubeIFramePlayer.pause()
        }
        startedPlayer?.stop()
        startedPlayer?.clearMediaItems()
    }

    private fun recoverMatch(): Boolean {
        if (recoveringMatch) return true
        if (activeMatch == null || localOnly) return false
        val state = _playbackState.value
        val original = state.currentSong ?: return false
        activeMatch = null
        listening.pause()
        if (pausedByRequest) {
            hasStartedPlaybackForCurrentSong = false
            _playbackState.update { it.copy(isPlaying = false, matchedLocalFormat = null, isBuffering = false) }
            return true
        }
        recoveringMatch = true
        val generation = playGeneration
        val position = state.currentPositionMs.coerceAtLeast(0L)
        fadeInJob?.cancel()
        stopProgressTracker()
        losslessTrack = original.lossless()
        applyEffects()
        _playbackState.update { it.copy(matchedLocalFormat = null, isPlaying = false, isBuffering = true, errorMessage = null) }
        playJob = scope.launch {
            if (generation != playGeneration || localOnly || !recoveringMatch) return@launch
            isTransitioning = true
            isUsingVlcPlayer = false
            vlcPlayerManager.retireOnlinePlayer()
            startedPlayer?.stop()
            startedPlayer?.clearMediaItems()
            try {
                playProvider(original, position, generation)
            } finally {
                if (generation == playGeneration) recoveringMatch = false
            }
        }
        return true
    }
    private var replayTags = ReplayGainTags()
    private val audioRoutes = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var losslessTrack = false
    @Volatile private var eqPreview: EqPreviewState? = null
    private fun OnlineSong.lossless() = losslessAudio(streamUrl, listOf(format, audioCodec, bitrate)
        .filterNot { it.equals("AAC / ALAC", true) }.joinToString(" "))

    private val deviceEqState = MutableStateFlow(DeviceEqState(saved = options.deviceProfiles()))
    internal val deviceEq = deviceEqState.asStateFlow()
    private val routeHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var stopSystemEqObserver: (() -> Unit)? = null
    private val eqRouteListener = android.media.AudioRouting.OnRoutingChangedListener { scheduleEqRoute() }
    private val refreshRoute = Runnable { refreshEqOutput() }

    private fun scheduleEqRoute() {
        if (!scope.isActive) return
        routeHandler.removeCallbacks(refreshRoute)
        routeHandler.postDelayed(refreshRoute, 120L)
    }

    internal fun refreshEqOutput() {
        if (!scope.isActive) return
        val output = activeOutput()?.toCandidate()?.eqOutput()
        updateDeviceEq(deviceEq.value.copy(output = output))
    }

    private fun updateDeviceEq(next: DeviceEqState) {
        val previous = deviceEq.value
        if (next == previous) return
        deviceEqState.value = next
        if (previous.prefix != next.prefix || previous.output?.key != next.output?.key) {
            eqPreview = null
            vlcPlayerManager.setEqProfile(next.prefix)
            applyEqOnly()
        }
    }

    internal fun createOutputEq(expected: EqOutput) {
        refreshEqOutput()
        val current = deviceEq.value
        if (expected == current.output) options.createDeviceProfile(current)
    }

    internal fun removeOutputEq(id: String) = options.removeDeviceProfile(id)

    internal fun selectAutoEq(target: DeviceEqState, curve: AutoEqCurve?): Boolean {
        refreshEqOutput()
        if (target.prefix.isEmpty() || !target.sameTarget(deviceEq.value)) return false
        setEqPreview(null, target)
        options.edit().putString(target.prefix + AUTO_EQ_KEY, curve?.encode()).apply()
        return true
    }

    internal fun setEqPreview(preview: EqPreviewState?, target: DeviceEqState) {
        if (!target.sameTarget(deviceEq.value)) return
        val normalized = preview?.let { EqPreviewState(it.normalizedBands, it.normalizedPreampDb) }
        if (eqPreview == normalized) return
        eqPreview = normalized
        applyEqOnly()
        vlcPlayerManager.setEqPreview(normalized)
    }

    private fun applyEqOnly() {
        val prefix = deviceEq.value.prefix
        stereo.audioPro = proSettings.forTrack(losslessTrack, options.getBoolean(prefix + "eq_bypass_lossless", false))
        val correction = options.autoEq(prefix)
        val (bands, preamp) = options.outputEq(prefix, losslessTrack, eqPreview, correction)
        stereo.setBands(bands.toIntArray(), preamp, correction != null)
    }

    private fun applyEffects() {
        applyEqOnly()
        stereo.normalize = options.getBoolean("normalize",false)
        stereo.rotate = options.getBoolean("rotate",false) ||
            (options.getBoolean("auto8",false) && audioRoutes.headphones())
        stereo.depth = options.getInt("depth",65)
        stereo.frequency = options.getInt("frequency",10)
    }

    fun trimMemory(aggressive: Boolean = false) {
        if (aggressive || !isUsingIFramePlayer) {
            youTubeIFramePlayer.releaseWebFallback()
        }
    }
    private val preferenceListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == null || key == AUDIO_PRO_KEY) proSettings = options.audioPro()
        if (key == null || key == SMART_MATCH) {
            matchEnabled.value = options.getBoolean(SMART_MATCH, false)
            if (!matchEnabled.value) matchIndex = null
        }
        if (key == null || key == REPLAY_MODE || key == REPLAY_TRIM || key == REPLAY_PROTECT) {
            stereo.setReplayGain(options.replayDb(replayTags))
            if (key != null) return@OnSharedPreferenceChangeListener
        }
        if (key == EQ_DEVICES || key == null) updateDeviceEq(deviceEq.value.copy(saved = options.deviceProfiles()))
        if (key?.startsWith("device_eq_") == true) {
            val prefix = deviceEq.value.prefix
            if (prefix.isNotEmpty() && key.startsWith(prefix)) applyEqOnly()
            return@OnSharedPreferenceChangeListener
        }
        applyEffects()
        if (key == "remember" && options.getBoolean("remember",false)) saveModes()
        if (key == "mute") refreshMuteMonitor()
    }
    private fun saveModes() {
        if (options.getBoolean("remember",false)) options.edit()
            .putBoolean("shuffled",Queue.isShuffled).putString("repeatMode", Queue.repeatMode.name).apply()
    }
    private val routes = object : AudioDeviceCallback() {
        private var initialized = false
        override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>) {
            applyEffects()
            applyOutputRoute()
            if (initialized && added.any { it.bluetoothOutput() } && options.getBoolean("bluetooth",false) &&
                hasStartedPlaybackForCurrentSong && playbackState.value.currentSong != null &&
                !playbackState.value.isPlaying && !playbackState.value.isBuffering) setPlaying(true)
            initialized = true
        }
        override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>) {
            applyEffects()
            applyOutputRoute()
        }
    }

    @Volatile private var outputTrack = java.lang.ref.WeakReference<android.media.AudioTrack>(null)
    private var transferJob: Job? = null

    private fun activeBackend(): ActiveAudioBackend = resolveActiveAudioBackend(
        isUsingIFramePlayer = isUsingIFramePlayer,
        isUsingVlcPlayer = isUsingVlcPlayer,
        isServiceLocalActive = localPlaybackActiveProvider(),
        isVlcOwnerLocal = vlcPlayerManager.activeOwner == com.aman.auramusic.playback.VlcPlayerManager.Owner.LOCAL,
        isVlcPlaying = vlcPlayerManager.isPlaying()
    )

    internal suspend fun signalPathSnapshot(): SignalPathSnapshot {
        val backend = activeBackend()
        val exo = startedPlayer.takeIf { backend == ActiveAudioBackend.EXO }
        val playing = when (backend) {
            ActiveAudioBackend.EXO -> exo?.isPlaying == true
            ActiveAudioBackend.IFRAME -> playbackState.value.isPlaying
            else -> vlcPlayerManager.isPlaying()
        }
        val input = if (playing) exo?.audioFormat else null
        val state = playbackState.value
        val source = when {
            !playing -> null
            backend == ActiveAudioBackend.VLC_LOCAL -> "Device audio"
            state.currentSong?.extractorTier == "Offline Download" -> "Offline download"
            state.matchedLocalFormat != null -> "Local match"
            else -> state.currentSong?.source?.displayName?.removeSuffix(" 320k")
        }
        val vlcPcm = (backend == ActiveAudioBackend.VLC_LOCAL || backend == ActiveAudioBackend.VLC_ONLINE) &&
            vlcPlayerManager.isUsingPcm()
        val track = if (playing && exo != null) outputTrack.get() else null
        return kotlinx.coroutines.withContext(Dispatchers.IO) {
            val output = when {
                !playing -> null
                vlcPcm -> vlcPlayerManager.signalOutput()
                track != null -> track.liveOutput(stereo.audioPro.active)?.takeIf { outputTrack.get() === track }
                else -> null
            }
            SignalPathSnapshot(
                backend.takeIf { playing },
                listOfNotNull(source, input?.sampleMimeType).joinToString(" · ").ifEmpty { null },
                input?.sampleRate?.takeIf { it > 0 }, output, output?.device ?: systemOutput(), vlcPcm
            )
        }
    }

    internal fun activeOutput(): AudioDeviceInfo? {
        val backend = activeBackend()
        if (backend == ActiveAudioBackend.EXO) {
            val track = outputTrack.get()
            val routed = runCatching { track?.routedDevice }.getOrNull()
            if (routed != null && startedPlayer?.isPlaying == true) return routed
            if (startedPlayer?.isPlaying != true) {
                preferredDeviceId?.let { id ->
                    audioRoutes.getDevices(AudioManager.GET_DEVICES_OUTPUTS).find { it.id == id }?.let { return it }
                }
            }
        } else if (backend == ActiveAudioBackend.VLC_ONLINE || backend == ActiveAudioBackend.VLC_LOCAL) {
            val routed = vlcPlayerManager.routedAudioDevice()
            if (routed != null && vlcPlayerManager.isPlaying()) return routed
            if (!vlcPlayerManager.isPlaying()) {
                preferredDeviceId?.let { id ->
                    audioRoutes.getDevices(AudioManager.GET_DEVICES_OUTPUTS).find { it.id == id }?.let { return it }
                }
            }
        }
        return systemOutput()
    }

    private fun AudioDeviceInfo.toCandidate(): AudioDeviceCandidate = AudioDeviceCandidate(
        id = id,
        name = productName?.toString()?.trim().orEmpty(),
        address = if (android.os.Build.VERSION.SDK_INT >= 28) runCatching { address }.getOrDefault("") else "",
        type = type
    )

    private fun selectedSystemRouteCandidate(): AudioRouteCandidate? {
        if (android.os.Build.VERSION.SDK_INT < 30) return null
        return runCatching {
            val route = android.media.MediaRouter2.getInstance(context).systemController.selectedRoutes.firstOrNull()
                ?: return null
            AudioRouteCandidate(route.id, route.name.toString().trim(), route.type)
        }.getOrNull()
    }

    private fun systemOutput(): AudioDeviceInfo? {
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            runCatching {
                audioRoutes.getAudioDevicesForAttributes(android.media.AudioAttributes.Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC).build()).firstOrNull()
            }.getOrNull()?.let { return it }
        }
        val selectedRoute = selectedSystemRouteCandidate() ?: return null
        val outputs = audioRoutes.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val matched = matchAudioDeviceForRoute(outputs.map { it.toCandidate() }, selectedRoute) ?: return null
        return outputs.firstOrNull { it.id == matched.id }
    }

    private fun matchesSelectedSystemRoute(device: AudioDeviceInfo): Boolean {
        if (systemOutput()?.id == device.id) return true
        val selected = selectedSystemRouteCandidate() ?: return false
        if (selected.type != device.type) return false
        val targetName = device.productName?.toString()?.trim().orEmpty()
        return if (targetName.isNotBlank() && selected.name.isNotBlank()) {
            selected.name.equals(targetName, ignoreCase = true)
        } else {
            audioRoutes.getDevices(AudioManager.GET_DEVICES_OUTPUTS).count { it.type == device.type } == 1
        }
    }

    private fun applyOutputRoute() {
        val targetId = preferredDeviceId
        val chosen = targetId?.let { id ->
            audioRoutes.getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull { it.id == id }
        }
        if (targetId != null && chosen == null) _preferredDeviceId.value = null
        startedPlayer?.setPreferredAudioDevice(chosen)
        vlcPlayerManager.setPreferredAudioDevice(chosen)
        scheduleEqRoute()
    }

    private suspend fun transferSystemOutput(device: AudioDeviceInfo, requestToken: Long): Boolean {
        if (android.os.Build.VERSION.SDK_INT < 30) return false
        val router = android.media.MediaRouter2.getInstance(context)
        val callback = object : android.media.MediaRouter2.RouteCallback() {}
        val preference = android.media.RouteDiscoveryPreference.Builder(
            listOf(android.media.MediaRoute2Info.FEATURE_LIVE_AUDIO), false
        ).build()
        return try {
            router.registerRouteCallback(context.mainExecutor, callback, preference)
            repeat(6) {
                delay(150)
                if (requestToken != routeRequestToken) return false
                if (transferAvailableRoute(device)) return true
            }
            false
        } catch (e: SecurityException) {
            false
        } finally {
            runCatching { router.unregisterRouteCallback(callback) }
        }
    }

    private fun transferAvailableRoute(device: AudioDeviceInfo): Boolean {
        if (android.os.Build.VERSION.SDK_INT < 30) return false
        return runCatching {
            val router = android.media.MediaRouter2.getInstance(context)
            val routes = router.systemController.transferableRoutes
            val match = matchRouteForDevice(
                routes.map { AudioRouteCandidate(it.id, it.name.toString().trim(), it.type) },
                device.toCandidate()
            ) ?: return false
            val route = routes.firstOrNull { it.id == match.id } ?: return false
            router.transferTo(route)
            true
        }.getOrDefault(false)
    }

    fun setPreferredAudioDevice(deviceId: Int?, unavailable: () -> Unit = {}) {
        transferJob?.cancel()
        val requestToken = ++routeRequestToken
        val target = deviceId?.let { id ->
            audioRoutes.getDevices(AudioManager.GET_DEVICES_OUTPUTS).find { it.id == id }
        }
        if (deviceId != null && target == null) {
            _preferredDeviceId.value = null
            applyOutputRoute()
            unavailable()
            return
        }
        val backend = activeBackend()
        _preferredDeviceId.value = target?.id
        startedPlayer?.setPreferredAudioDevice(target)
        val vlcReopen = backend == ActiveAudioBackend.VLC_ONLINE || backend == ActiveAudioBackend.VLC_LOCAL
        val vlcApplied = vlcPlayerManager.setPreferredAudioDevice(target, reopenIfNeeded = vlcReopen)
        scheduleEqRoute()
        if (target == null) return
        transferJob = scope.launch {
            when (backend) {
                ActiveAudioBackend.EXO -> {
                    if (startedPlayer?.isPlaying != true) return@launch
                    delay(450)
                    if (requestToken != routeRequestToken || activeBackend() != backend) return@launch
                    if (outputTrack.get()?.routedDevice?.id == target.id) return@launch
                    if (exoPlayer.isPlaying && exoPlayer.mediaItemCount > 0) {
                        val position = exoPlayer.currentPosition
                        val index = exoPlayer.currentMediaItemIndex
                        val resume = exoPlayer.playWhenReady
                        exoPlayer.stop()
                        exoPlayer.seekTo(index, position)
                        exoPlayer.prepare()
                        exoPlayer.playWhenReady = resume
                        repeat(16) {
                            delay(150)
                            if (requestToken != routeRequestToken || activeBackend() != backend) return@launch
                            if (outputTrack.get()?.routedDevice?.id == target.id && exoPlayer.isPlaying) return@launch
                        }
                    }
                    if (startedPlayer?.isPlaying != true) return@launch
                    if (transferSystemOutput(target, requestToken)) {
                        repeat(12) {
                            delay(150)
                            if (requestToken != routeRequestToken) return@launch
                            if (matchesSelectedSystemRoute(target)) return@launch
                        }
                    }
                    if (requestToken != routeRequestToken) return@launch
                    _preferredDeviceId.value = null
                    applyOutputRoute()
                    unavailable()
                }
                ActiveAudioBackend.VLC_ONLINE, ActiveAudioBackend.VLC_LOCAL -> {
                    if (!vlcPlayerManager.isPlaying()) return@launch
                    if (vlcApplied && vlcPlayerManager.isUsingPcm()) {
                        repeat(12) {
                            delay(150)
                            if (requestToken != routeRequestToken || activeBackend() != backend) return@launch
                            if (vlcPlayerManager.routedAudioDevice()?.id == target.id) return@launch
                        }
                    }
                    if (transferSystemOutput(target, requestToken)) {
                        repeat(12) {
                            delay(150)
                            if (requestToken != routeRequestToken) return@launch
                            if (matchesSelectedSystemRoute(target)) return@launch
                        }
                    }
                    if (requestToken != routeRequestToken) return@launch
                    _preferredDeviceId.value = null
                    applyOutputRoute()
                    unavailable()
                }
                ActiveAudioBackend.IFRAME -> {
                    if (matchesSelectedSystemRoute(target)) return@launch
                    if (transferSystemOutput(target, requestToken)) {
                        repeat(12) {
                            delay(150)
                            if (requestToken != routeRequestToken || activeBackend() != backend) return@launch
                            if (matchesSelectedSystemRoute(target)) return@launch
                        }
                    }
                    if (requestToken != routeRequestToken) return@launch
                    _preferredDeviceId.value = null
                    applyOutputRoute()
                    unavailable()
                }
            }
        }
    }

    private val engine = lazy { createExoPlayer() }
    private val exoPlayer: ExoPlayer by engine
    private val startedPlayer: ExoPlayer? get() = if (engine.isInitialized()) engine.value else null
    private var skipSilenceEnabled = options.getBoolean("skip_silence", false)

    init {
        vlcPlayerManager.addListener(com.aman.auramusic.playback.VlcPlayerManager.Owner.ONLINE, object : com.aman.auramusic.playback.VlcPlayerManager.PlayerListener {
            override fun onProgress(position: Long, duration: Long) {
                if (!isUsingVlcPlayer) return
                if (consumeSectionProgress(position, duration)) return
                val state = _playbackState.value
                val lyrics = state.currentLyrics
                state.currentSong?.let { dispatchProgressUpdate(it, position, duration) }
                val effectivePos = LyricsOffsets.effectivePositionMs(position, activeLyricsOffsetMs)
                val newIdx = lyrics?.lines?.activeLyricIndex(effectivePos, beforeFirst = -1) ?: -1
                _playbackState.update {
                    it.copy(
                        currentPositionMs = position,
                        durationMs = if (duration > 0) duration else it.durationMs,
                        activeLyricsLineIndex = newIdx
                    )
                }
            }

            override fun onPlayingConfirmed() {
                if (isUsingVlcPlayer && !pausedByRequest) _playbackState.value.currentSong?.let { listening.playback(it, true) }
            }

            override fun onPlaybackState(isPlaying: Boolean) {
                refreshMuteMonitor()
                if (!isUsingVlcPlayer || (isPlaying && pausedByRequest)) return
                if (isPlaying || !vlcPlayerManager.isTransitioning) isTransitioning = false
                _playbackState.update { it.copy(isPlaying = isPlaying, isBuffering = false) }
                _playbackState.value.currentSong?.let { song ->
                    dispatchPlaybackStateChanged(song, isPlaying, _playbackState.value.currentPositionMs)
                }
            }

            override fun onFailure() {
                refreshMuteMonitor()
                if (!isUsingVlcPlayer) return
                if (recoverMatch()) return
                failPlayback("Unable to play this file. Check audio focus, storage access and format.")
            }

            override fun onEnd() {
                if (!isUsingVlcPlayer || isTransitioning || pausedByRequest) return
                val now = System.currentTimeMillis()
                if (now - lastEndHandledTimeMs < 800L) return
                val state = _playbackState.value
                val endedSong = state.currentSong
                val file = activeMatch ?: endedSong
                if (endedSong != null && file != null && state.repeatMode == com.aman.auramusic.playback.RepeatMode.ONE && file.streamUrl.isNotBlank()) {
                    if (!NaturalTrackEndGuard.shouldHandle(
                            nowMs = now,
                            lastHandledTimeMs = lastEndHandledTimeMs,
                            durationMs = state.durationMs,
                            positionMs = state.currentPositionMs
                        )
                    ) return
                    section.clear()
                    lastEndHandledTimeMs = now
                    listening.completed()
                    val consumed = (eventListener?.let { listener ->
                        runCatching { listener.onSongEnded(endedSong) }.getOrDefault(false)
                    } == true) || listeners.any { listener ->
                        runCatching { listener.onSongEnded(endedSong) }.getOrDefault(false)
                    }
                    if (!consumed) {
                        vlcPlayerManager.play(file.streamUrl, 0L, file.lossless(), com.aman.auramusic.playback.VlcPlayerManager.Owner.ONLINE)
                    }
                    return
                }
                handleSongEnded(isVerifiedEof = false)
            }
        })
    }

    private fun createExoPlayer(): ExoPlayer {
        // 1. AndroidX Media3 ExoPlayer for direct CDN streams via OkHttp (HTTP/2 + pooling)
        val networkFactory by lazy {
            val client = OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .retryOnConnectionFailure(true)
                .build()
            val http = OkHttpDataSource.Factory(client).setUserAgent(HTTP_USER_AGENT)
            CacheManager.buildCacheDataSourceFactory(context, http)
        }
        val sources = androidx.media3.datasource.DataSource.Factory { networkFactory.createDataSource() }
        val mediaSourceFactory = DefaultMediaSourceFactory(
            androidx.media3.datasource.DefaultDataSource.Factory(context, sources)
        )

        val renderers = object : androidx.media3.exoplayer.DefaultRenderersFactory(context) {
            override fun buildAudioSink(context: Context, enableFloatOutput: Boolean, enableAudioTrackPlaybackParams: Boolean) =
                androidx.media3.exoplayer.audio.DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioTrackProvider { config, attributes, session ->
                        androidx.media3.exoplayer.audio.DefaultAudioSink.AudioTrackProvider.DEFAULT
                            .getAudioTrack(config,attributes,session).also { track ->
                                outputTrack.get()?.removeOnRoutingChangedListener(eqRouteListener)
                                outputTrack = java.lang.ref.WeakReference(track)
                                track.addOnRoutingChangedListener(eqRouteListener, routeHandler)
                            }
                    }
                    .setAudioProcessors(arrayOf(stereo)).build()
        }
        return ExoPlayer.Builder(context, renderers)
            .setMediaSourceFactory(mediaSourceFactory)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            // Allow Media3 to manage the wake lock needed for reliable network audio playback.
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
            .apply {
                this.skipSilenceEnabled = this@OnlinePlaybackManager.skipSilenceEnabled
                repeatMode = if (Queue.repeatMode == com.aman.auramusic.playback.RepeatMode.ONE) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                preferredDeviceId?.let { id ->
                    setPreferredAudioDevice(audioRoutes.getDevices(AudioManager.GET_DEVICES_OUTPUTS).find { it.id == id })
                }
            }
    }

    private var activeAttempt: StreamAttempt? = null
    private var itemListener: Player.Listener? = null

    private fun installMediaItem(item: MediaItem) = with(exoPlayer) {
        itemListener?.let { removeListener(it) }
        val attempt = StreamAttempt(playGeneration, item.mediaId)
        activeAttempt = attempt
        val listener = object : Player.Listener {
            private fun ownsItem() = !isUsingIFramePlayer && !isUsingVlcPlayer &&
                attempt.owns(activeAttempt, playGeneration, _playbackState.value.currentSong?.id) &&
                currentMediaItem?.mediaId == attempt.mediaId

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (!ownsItem() || mediaItem?.mediaId != attempt.mediaId) return
                if (reason != Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT) {
                    replayTags = ReplayGainTags()
                    stereo.setReplayGain(0.0)
                }
                if (reason != Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT || isTransitioning ||
                    isUsingIFramePlayer || isUsingVlcPlayer) return
                val song = _playbackState.value.currentSong ?: return
                if (pausedByRequest) return
                section.clear()
                if (crossfadeEnabled) startCrossfadeFadeInIfEnabled()
                listening.completed()
                if (exoPlayer.isPlaying) listening.playback(song, true)
            }

            override fun onPlaybackStateChanged(state: Int) {
                if (!ownsItem()) return
                Log.d("AuraPlaybackDebug", "ExoPlayer onPlaybackStateChanged: state=$state")
                when (state) {
                    Player.STATE_BUFFERING -> {
                        listening.pause()
                        _playbackState.update { it.copy(isBuffering = true) }
                    }
                    Player.STATE_READY -> {
                        isTransitioning = false
                        _playbackState.update {
                            it.copy(
                                isBuffering = false,
                                durationMs = duration.coerceAtLeast(0L),
                                errorMessage = null
                            )
                        }
                    }
                    Player.STATE_ENDED -> {
                        if (isTransitioning || pausedByRequest) {
                            Log.d("AuraPlaybackDebug", "Suppressing stale ExoPlayer STATE_ENDED during transition")
                            return
                        }
                        Log.d("AuraPlaybackDebug", "ExoPlayer STATE_ENDED reached")
                        _playbackState.update { it.copy(isBuffering = false, isPlaying = false) }
                        handleSongEnded()
                    }
                    Player.STATE_IDLE -> {
                        _playbackState.update { it.copy(isBuffering = false) }
                    }
                }
            }

            override fun onTracksChanged(tracks: androidx.media3.common.Tracks) {
                if (!ownsItem()) return
                replayTags = tracks.replayGainTags()
                stereo.setReplayGain(options.replayDb(replayTags))
                val currentSong = _playbackState.value.currentSong
                val audioGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
                if (audioGroups.isNotEmpty() && audioGroups.none { it.isSupported } && recoverMatch()) {
                    activeAttempt = null
                    return
                }
                if (
                    currentSong != null &&
                    (currentSong.source == AudioSource.LOCAL || currentSong.extractorTier == "Offline Download") &&
                    currentSong.streamUrl.isNotBlank() &&
                    audioGroups.isNotEmpty() &&
                    audioGroups.none { it.isSupported }
                ) {
                    val unsupportedMime = audioGroups.firstOrNull()
                        ?.takeIf { it.length > 0 }
                        ?.getTrackFormat(0)
                        ?.sampleMimeType
                        ?: "unsupported codec"
                    fallbackToVlc(currentSong, "Unsupported audio track: $unsupportedMime")
                    return
                }
                val format = audioGroups.firstOrNull { it.isSelected }?.let { group ->
                    (0 until group.length).firstOrNull { group.isTrackSelected(it) }?.let { group.getTrackFormat(it) }
                } ?: exoPlayer.audioFormat
                if (format != null) {
                    val actualLossless = decodedLossless(format.sampleMimeType, losslessTrack)
                    if (actualLossless != losslessTrack) {
                        losslessTrack = actualLossless
                        applyEqOnly()
                    }
                    _playbackState.update {
                        it.copy(
                            measuredBitrate = if (format.bitrate != androidx.media3.common.Format.NO_VALUE) format.bitrate else null,
                            measuredSampleRate = if (format.sampleRate != androidx.media3.common.Format.NO_VALUE) format.sampleRate else null,
                            measuredMimeType = format.sampleMimeType ?: format.containerMimeType
                        )
                    }
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (!ownsItem() || (isPlaying && pausedByRequest)) return
                refreshMuteMonitor()
                Log.d("AuraPlaybackDebug", "ExoPlayer onIsPlayingChanged: isPlaying=$isPlaying, isTransitioning=$isTransitioning")
                _playbackState.update { it.copy(isPlaying = isPlaying) }
                if (isPlaying) {
                    isTransitioning = false
                    scheduleEqRoute()
                    startProgressTracker()
                } else {
                    stopProgressTracker()
                }
                _playbackState.value.currentSong?.let { song ->
                    if (!isPlaying && isTransitioning) {
                        Log.d("AuraPlaybackDebug", "Suppressing ExoPlayer onPlaybackStateChanged(false) for ${song.title} during track transition")
                    } else {
                        dispatchPlaybackStateChanged(song, isPlaying, exoPlayer.currentPosition.coerceAtLeast(0L))
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                if (!ownsItem()) return
                activeAttempt = null
                if (recoverMatch()) return
                val song = _playbackState.value.currentSong ?: return
                if (pausedByRequest) {
                    hasStartedPlaybackForCurrentSong = false
                    _playbackState.update { it.copy(isPlaying = false, isBuffering = false) }
                    return
                }
                if (song.isOfflinePlayable()) {
                    fallbackToVlc(song, classifyPlaybackError(error))
                    return
                }
                recoverStream(song, error, attempt.generation)
            }
        }
        itemListener = listener
        addListener(listener)
        setMediaItem(item)
    }

    private fun failPlayback(message: String) {
        stopProgressTracker()
        fadeInJob?.cancel()
        isTransitioning = false
        hasStartedPlaybackForCurrentSong = false
        pausedByRequest = true
        listening.failed()
        _playbackState.update { it.copy(isPlaying = false, isBuffering = false, errorMessage = message) }
        val state = _playbackState.value
        state.currentSong?.let { dispatchPlaybackStateChanged(it, false, state.currentPositionMs) }
    }

    private fun recoverStream(song: OnlineSong, error: PlaybackException, generation: Long) {
        val interrupted = error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
            error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT
        val step = streamRecovery.next(interrupted)
        stopProgressTracker()
        listening.pause()
        fun stillCurrent() = generation == playGeneration && !pausedByRequest && !localOnly &&
            !isUsingVlcPlayer && !isUsingIFramePlayer && _playbackState.value.currentSong?.id == song.id
        fun fail() {
            failPlayback("Playback failed (${classifyPlaybackError(error)}). Try again.")
        }
        if (!stillCurrent()) return
        if (step == StreamRecovery.Step.STOP) {
            fail()
            return
        }
        isTransitioning = true
        _playbackState.update { it.copy(isPlaying = false, isBuffering = true, errorMessage = null) }
        playJob = scope.launch {
            try {
                if (!stillCurrent()) return@launch
                val recovered = if (step == StreamRecovery.Step.RECONNECT) {
                    delay(1_000L)
                    song
                } else {
                    sharedRepository.invalidateStreamCache(song.id)
                    val bitrate = _playbackState.value.selectedBitrate.removeSuffix(" kbps").trim()
                    val rates = if (song.source == AudioSource.JIOSAAVN) listOf(bitrate, "160", "96").distinct()
                        else listOf(bitrate)
                    rates.firstNotNullOfOrNull { rate ->
                        if (!stillCurrent()) return@launch
                        try {
                            kotlinx.coroutines.withContext(Dispatchers.IO) { sharedRepository.resolveStream(song, rate) }
                                .takeIf { it.id == song.id && it.source == song.source &&
                                    it.streamUrl.isNotBlank() && it.streamUrl != song.streamUrl }
                        } catch (cancelled: kotlinx.coroutines.CancellationException) {
                            throw cancelled
                        } catch (failure: Exception) {
                            Log.w("AuraPlaybackDebug", "Stream refresh failed: ${failure.javaClass.simpleName}")
                            null
                        }
                    }
                }
                if (!stillCurrent()) return@launch
                val position = _playbackState.value.currentPositionMs.coerceAtLeast(0L)
                if (recovered != null) {
                    _playbackState.update { it.copy(currentSong = recovered) }
                    installMediaItem(MediaItem.Builder().setUri(recovered.streamUrl).setMediaId(recovered.id).build())
                    if (position > 0L) exoPlayer.seekTo(position)
                    exoPlayer.prepare()
                    exoPlayer.play()
                } else if (song.source == AudioSource.YOUTUBE && song.id.isNotBlank()) {
                    isUsingIFramePlayer = true
                    exoPlayer.stop()
                    _playbackState.update { it.copy(activePlayerType = "RiPlay IFrame (Failover)") }
                    youTubeIFramePlayer.loadAndPlay(song.id, forceWebController = false, startSeconds = position / 1000f)
                } else fail()
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                if (generation == playGeneration && !pausedByRequest) fail()
            }
        }
    }

    // 2. Headless YouTube IFrame Player (fast4x/RiPlay zero-block strategy)
    private val youTubeIFramePlayer: YouTubeIFramePlayer = YouTubeIFramePlayer(
        context = context,
        listener = object : YouTubeIFramePlayer.PlayerListener {
            override fun onPlaybackStateChanged(isPlaying: Boolean, isBuffering: Boolean) {
                refreshMuteMonitor()
                if (!isUsingIFramePlayer || pausedByRequest) return
                Log.d("AuraPlaybackDebug", "YouTubeIFrame onPlaybackStateChanged: isPlaying=$isPlaying, isBuffering=$isBuffering, isTransitioning=$isTransitioning")
                if (isPlaying) {
                    isTransitioning = false
                }
                _playbackState.update {
                    it.copy(
                        isPlaying = isPlaying,
                        isBuffering = isBuffering,
                        activePlayerType = "RiPlay IFrame"
                    )
                }
                _playbackState.value.currentSong?.let { song ->
                    if (!isPlaying && isTransitioning) {
                        Log.d("AuraPlaybackDebug", "Suppressing YouTube onPlaybackStateChanged(false) for ${song.title} during track transition")
                    } else {
                        dispatchPlaybackStateChanged(song, isPlaying, _playbackState.value.currentPositionMs)
                    }
                }
            }

            override fun onProgressUpdate(currentMs: Long, durationMs: Long) {
                if (!isUsingIFramePlayer || pausedByRequest) return
                if (consumeSectionProgress(currentMs, durationMs)) return
                val lyrics = _playbackState.value.currentLyrics
                val effectivePos = LyricsOffsets.effectivePositionMs(currentMs, activeLyricsOffsetMs)
                val activeLine = lyrics?.findActiveLineIndex(effectivePos) ?: -1
                val effectiveDur = if (durationMs > 0) durationMs else _playbackState.value.durationMs
                _playbackState.update {
                    val updatedSong = if (it.currentSong != null && it.currentSong.durationSeconds <= 0L && effectiveDur > 0L) {
                        it.currentSong.copy(durationSeconds = effectiveDur / 1000L)
                    } else it.currentSong
                    it.copy(
                        currentSong = updatedSong,
                        currentPositionMs = currentMs,
                        durationMs = effectiveDur,
                        activeLyricsLineIndex = activeLine,
                        bufferedPositionMs = (currentMs + 20000).coerceAtMost(effectiveDur)
                    )
                }
                _playbackState.value.currentSong?.let { song ->
                    dispatchProgressUpdate(song, currentMs, effectiveDur)
                }
            }

            override fun onSongEnded() {
                if (!isUsingIFramePlayer || pausedByRequest || isTransitioning) return
                Log.d("AuraPlaybackDebug", "YouTube onSongEnded received")
                handleSongEnded()
            }

            override fun onError(message: String) {
                if (!isUsingIFramePlayer || pausedByRequest) return
                failPlayback(message)
            }
        }
    )

    init {
        applyEffects()
        val storedEngine = StreamingEngine.fromStorage(options.getString("streaming_engine", null))
        _playbackState.update { it.copy(selectedEngine = storedEngine) }
        audioRoutes.registerAudioDeviceCallback(routes, routeHandler)
        vlcPlayerManager.outputChanged = ::scheduleEqRoute
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            val router = android.media.MediaRouter2.getInstance(context)
            val observer = object : android.media.MediaRouter2.ControllerCallback() {
                override fun onControllerUpdated(controller: android.media.MediaRouter2.RoutingController) = scheduleEqRoute()
            }
            val passive = object : android.media.MediaRouter2.RouteCallback() {
                override fun onRoutesChanged(routes: List<android.media.MediaRoute2Info>) = scheduleEqRoute()
                override fun onRoutesUpdated(routes: List<android.media.MediaRoute2Info>) = scheduleEqRoute()
            }
            val discovery = android.media.RouteDiscoveryPreference.Builder(
                listOf(android.media.MediaRoute2Info.FEATURE_LIVE_AUDIO), false
            ).build()
            val unregister: () -> Unit = {
                router.unregisterControllerCallback(observer)
                try {
                    router.unregisterRouteCallback(passive)
                } catch (_: SecurityException) {
                    Log.w("AuraEQ", "System route callback cleanup denied")
                }
            }
            router.registerControllerCallback(context.mainExecutor, observer)
            try {
                router.registerRouteCallback(context.mainExecutor, passive, discovery)
                stopSystemEqObserver = unregister
            } catch (_: SecurityException) {
                unregister()
                Log.w("AuraEQ", "System route observation unavailable; using device and audio track callbacks")
            }
        }
        refreshEqOutput()
        options.registerOnSharedPreferenceChangeListener(preferenceListener)
        if (options.getBoolean("remember",false)) {
            Queue.setShuffle(options.getBoolean("shuffled",false))
            Queue.setRepeatMode(com.aman.auramusic.playback.RepeatMode.values()
                .firstOrNull { it.name == options.getString("repeatMode","NONE") } ?: com.aman.auramusic.playback.RepeatMode.NONE)
        }
        scope.launch {
            playbackState.map { it.currentSong?.id to it.errorMessage }.distinctUntilChanged().collectLatest { (_,error) ->
                if (error.isNullOrBlank() || !options.getBoolean("skip",false)) return@collectLatest
                delay(1000)
                val state = playbackState.value
                if (!state.isPlaying && state.queueIndex in 0 until state.queue.lastIndex && options.getBoolean("skip",false))
                    playSong(state.queue[state.queueIndex+1])
            }
        }
        scope.launch {
            playbackState.map { it.currentSong?.id to it.queue.lastOrNull()?.id }.distinctUntilChanged().collectLatest {
                val snapshot = playbackState.value
                val seed = snapshot.currentSong ?: return@collectLatest
                if (!moreAllowed() || seed.source == AudioSource.LOCAL || seed.artist.isBlank() ||
                    snapshot.queueIndex < 0 || snapshot.queueIndex < snapshot.queue.lastIndex - 1) return@collectLatest
                delay(2000)
                if (!moreAllowed() || !playbackState.value.isPlaying) return@collectLatest
                val extra = runCatching { sharedRepository.search(seed.artist,seed.source) }.getOrNull().orEmpty()
                    .filter { candidate -> snapshot.queue.none { it.id == candidate.id } }.take(10)
                if (kotlinx.coroutines.currentCoroutineContext().isActive && moreAllowed() && playbackState.value.currentSong?.id == seed.id &&
                    playbackState.value.queue == snapshot.queue && extra.isNotEmpty())
                    Queue.addToQueue(extra.map { Queue.createTrack(it) })
            }
        }
        com.aman.auramusic.playback.PlaybackQueueCoordinator.addEngineSyncListener(engineSyncListener)
        scope.launch {
            com.aman.auramusic.playback.PlaybackQueueCoordinator.isShuffledFlow.collect { shuffled ->
                saveModes()
                _playbackState.update { it.copy(isShuffleEnabled = shuffled) }
            }
        }
        scope.launch {
            com.aman.auramusic.playback.PlaybackQueueCoordinator.repeatModeFlow.collect { mode ->
                saveModes()
                _playbackState.update {
                    it.copy(
                        repeatMode = mode,
                        isRepeatEnabled = (mode != com.aman.auramusic.playback.RepeatMode.NONE)
                    )
                }
                startedPlayer?.repeatMode = if (mode == com.aman.auramusic.playback.RepeatMode.ONE) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
            }
        }
    }

    private fun moreAllowed() = !localOnly && options.getBoolean("more",false) &&
        !(options.getBoolean("noRepeatMore",true) && Queue.repeatMode.name == "ALL")

    fun setStreamingEngine(engine: StreamingEngine) {
        val canonical = engine.canonical()
        options.edit().putString("streaming_engine", canonical.name).apply()
        _playbackState.update { it.copy(selectedEngine = canonical) }
    }

    internal fun notifyLocalPlaybackState(isPlaying: Boolean) {
        refreshMuteMonitor()
        if (!isPlaying) return
    }

    internal fun deactivateForLocalPlayback() {
        section.clear()
        resetLyricsOffset()
        activeMatch = null
        recoveringMatch = false
        listening.pause()
        routeRequestToken++
        transferJob?.cancel()
        playGeneration++
        playJob?.cancel()
        preloadJob?.cancel()
        fadeInJob?.cancel()
        lyricsJob?.cancel()
        stopProgressTracker()
        isTransitioning = false
        isUsingIFramePlayer = false
        isUsingVlcPlayer = false
        vlcPlayerManager.retireOnlinePlayer()
        runCatching { startedPlayer?.pause() }
        runCatching { youTubeIFramePlayer.pause() }
        _playbackState.update { it.copy(isPlaying = false, isBuffering = false, matchedLocalFormat = null) }
        refreshMuteMonitor()
    }

    private fun refreshMuteMonitor() {
        val anyPlaying = startedPlayer?.isPlaying == true || vlcPlayerManager.isPlaying() ||
            (isUsingIFramePlayer && _playbackState.value.isPlaying)
        if (!anyPlaying || !options.getBoolean("mute", false)) {
            muteMonitorJob?.cancel()
            muteMonitorJob = null
            return
        }
        if (muteMonitorJob?.isActive == true) return
        muteMonitorJob = scope.launch {
            while (isActive) {
                val playingNow = startedPlayer?.isPlaying == true || vlcPlayerManager.isPlaying() ||
                    (isUsingIFramePlayer && _playbackState.value.isPlaying)
                if (!playingNow || !options.getBoolean("mute", false)) break
                if (audioRoutes.getStreamVolume(AudioManager.STREAM_MUSIC) == 0) {
                    if (vlcPlayerManager.activeOwner == com.aman.auramusic.playback.VlcPlayerManager.Owner.LOCAL &&
                        vlcPlayerManager.isPlaying()
                    ) {
                        vlcPlayerManager.pause()
                    } else {
                        pause()
                    }
                    break
                }
                delay(250)
            }
        }
    }

    fun applyPlaybackSettings(skipSilence: Boolean, gapless: Boolean, crossfade: Boolean) {
        skipSilenceEnabled = skipSilence
        startedPlayer?.skipSilenceEnabled = skipSilence
        options.edit().putBoolean("skip_silence", skipSilence).apply()
        gaplessEnabled = gapless
        crossfadeEnabled = crossfade
        if (!crossfade) { fadeInJob?.cancel(); startedPlayer?.volume = 1f }
    }

    private fun fallbackToVlc(song: OnlineSong, reason: String) {
        if (isUsingVlcPlayer || song.streamUrl.isBlank()) return
        if (pausedByRequest) {
            hasStartedPlaybackForCurrentSong = false
            return
        }
        val resumePosMs = _playbackState.value.currentPositionMs.coerceAtLeast(0L)
        Log.w("AuraPlaybackDebug", "Falling back to VLC for local track ${song.title} ($reason)")
        fadeInJob?.cancel()
        stopProgressTracker()
        isUsingVlcPlayer = true
        isUsingIFramePlayer = false
        runCatching {
            startedPlayer?.stop()
            startedPlayer?.clearMediaItems()
        }
        val updatedSong = if (reason.contains("alac", ignoreCase = true)) {
            song.copy(format = "ALAC", audioCodec = "Apple Lossless (ALAC)", bitrate = "Lossless")
        } else song
        _playbackState.update {
            it.copy(
                currentSong = updatedSong,
                isBuffering = false,
                errorMessage = null,
                activePlayerType = "VLC (Fallback)"
            )
        }
        vlcPlayerManager.play(song.streamUrl, resumePosMs, updatedSong.lossless(), com.aman.auramusic.playback.VlcPlayerManager.Owner.ONLINE)
    }

    private suspend fun detectLocalAudioMime(uri: android.net.Uri): String? =
        kotlinx.coroutines.withContext(Dispatchers.IO) {
            val extractor = android.media.MediaExtractor()
            try {
                extractor.setDataSource(context, uri, null)
                for (i in 0 until extractor.trackCount) {
                    val fmt = extractor.getTrackFormat(i)
                    val mime = fmt.getString(android.media.MediaFormat.KEY_MIME)
                    if (mime?.startsWith("audio/") == true) {
                        return@withContext mime.lowercase()
                    }
                }
                null
            } catch (_: Exception) {
                null
            } finally {
                runCatching { extractor.release() }
            }
        }

    private fun startCrossfadeFadeInIfEnabled() {
        fadeInJob?.cancel()
        if (!crossfadeEnabled) {
            exoPlayer.volume = 1f
            return
        }
        exoPlayer.volume = 0.15f
        fadeInJob = scope.launch {
            val steps = 12
            val duration = playbackState.first { it.isPlaying }.durationMs
            val requestedMs = options.getInt("fade", 2).coerceIn(0, 12) * 1000L
            val stepDelayMs = (if (duration > 0) minOf(requestedMs, duration / 3) else requestedMs) / steps
            for (i in 1..steps) {
                do {
                    playbackState.first { it.isPlaying }
                    delay(stepDelayMs)
                } while (!exoPlayer.isPlaying && stepDelayMs > 0)
                exoPlayer.volume = (0.15f + 0.85f * (i.toFloat() / steps)).coerceAtMost(1f)
            }
            exoPlayer.volume = 1f
        }
    }

    /**
     * Prepares an online song from persistent storage so that it appears immediately in
     * the MiniPlayer, PlayerScreen, and Queue in a clean paused state ready to play.
     */
    private var localOnly = false

    private fun OnlineSong.isOfflinePlayable(): Boolean =
        source == AudioSource.LOCAL || (extractorTier == "Offline Download" && streamUrl.isNotBlank())

    fun setLocalOnly(enabled: Boolean) {
        if (localOnly == enabled) return
        localOnly = enabled
        if (!enabled) return
        youTubeIFramePlayer.releaseWebFallback()
        preloadJob?.cancel()
        lyricsJob?.cancel()
        val state = _playbackState.value
        val current = state.currentSong?.takeIf { it.isOfflinePlayable() }
        if (current == null) {
            section.clear()
            activeMatch = null
            recoveringMatch = false
            listening.select(null)
            playGeneration++
            playJob?.cancel()
            pause()
            startedPlayer?.stop()
            hasStartedPlaybackForCurrentSong = false
        }
        val queue = state.queue.filter { it.isOfflinePlayable() }
        com.aman.auramusic.playback.PlaybackQueueCoordinator.setQueueOnline(queue, current)
        _playbackState.update {
            if (current == null) it.copy(currentSong = null, matchedLocalFormat = null, queue = queue, queueIndex = -1,
                isPlaying = false, isBuffering = false, currentPositionMs = 0L, durationMs = 0L,
                currentLyrics = null, isLoadingLyrics = false)
            else it.copy(queue = queue, queueIndex = queue.indexOfFirst { track -> track.id == current.id }, isLoadingLyrics = false)
        }
    }

    fun prepareSong(song: OnlineSong, initialPositionMs: Long = 0L, initialQueue: List<OnlineSong> = emptyList()) {
        if (localOnly && !song.isOfflinePlayable()) return
        stopPreviousRoute()
        isTransitioning = false
        pausedByRequest = true
        section.clear()
        resetLyricsOffset()
        activeMatch = null
        recoveringMatch = false
        losslessTrack = song.lossless()
        applyEffects()
        listening.select(song.id)
        hasStartedPlaybackForCurrentSong = false
        isUsingIFramePlayer = (song.source == AudioSource.YOUTUBE && !song.isOfflinePlayable())
        val finalQueue = if (localOnly) initialQueue.filter { it.isOfflinePlayable() }.ifEmpty { listOf(song) } else if (initialQueue.isNotEmpty()) initialQueue else listOf(song)
        Queue.setQueueOnline(finalQueue, current = song)
        val index = finalQueue.indexOfFirst { it.id == song.id && it.source == song.source }.coerceAtLeast(0)

        _playbackState.update {
            it.copy(
                isBuffering = false,
                isPlaying = false,
                errorMessage = null,
                currentSong = song,
                matchedLocalFormat = null,
                currentLyrics = null,
                currentPositionMs = initialPositionMs,
                durationMs = (song.durationSeconds * 1000L).coerceAtLeast(0L),
                queue = finalQueue,
                queueIndex = index,
                isLoadingLyrics = true
            )
        }

        dispatchSongChanged(song)
        dispatchPlaybackStateChanged(song, false, initialPositionMs)

        loadSongLyrics(song, preferCached = false)
    }

    private fun loadSongLyrics(song: OnlineSong, preferCached: Boolean) {
        lyricsJob?.cancel()
        val expectedOffsetGen = lyricsOffsetGeneration
        lyricsJob = scope.launch {
            val (manager, savedOffset) = kotlinx.coroutines.withContext(Dispatchers.IO) {
                lyricsManager to lyricsManager.getOffsetMs(song)
            }
            val currentBefore = _playbackState.value.currentSong
            if (expectedOffsetGen == lyricsOffsetGeneration &&
                currentBefore?.id == song.id && currentBefore.source == song.source
            ) {
                activeLyricsOffsetMs = savedOffset
                _lyricsOffsetMs.value = savedOffset
            }
            val cached = if (preferCached) {
                song.syncedLyrics?.takeIf { !it.isEmpty }
                    ?: manager.getCachedLyrics(song)?.takeIf { !it.isEmpty }
            } else null
            val lyrics = cached ?: if (localOnly) {
                manager.getLocalLyrics(song)
            } else {
                manager.getOrFetchLyrics(song)
            }
            _playbackState.update {
                if (it.currentSong?.id == song.id && it.currentSong.source == song.source) {
                    val effectivePos = LyricsOffsets.effectivePositionMs(it.currentPositionMs, activeLyricsOffsetMs)
                    val activeLine = lyrics?.findActiveLineIndex(effectivePos) ?: -1
                    it.copy(currentLyrics = lyrics, activeLyricsLineIndex = activeLine, isLoadingLyrics = false)
                } else it
            }
            val current = _playbackState.value.currentSong
            if (lyrics != null && current?.id == song.id && current.source == song.source) {
                dispatchLyricsLoaded(song, lyrics)
            }
        }
    }

    fun playSong(song: OnlineSong, newQueue: List<OnlineSong> = emptyList(), startPositionMs: Long = 0L) {
        if (localOnly && !song.isOfflinePlayable()) return
        if (localOnly && newQueue.any { !it.isOfflinePlayable() }) {
            playSong(song, newQueue.filter { it.isOfflinePlayable() }.ifEmpty { listOf(song) }, startPositionMs)
            return
        }
        section.clear()
        resetLyricsOffset()
        activeMatch = null
        recoveringMatch = false
        losslessTrack = song.lossless()
        applyEffects()
        Log.d("AuraPlaybackDebug", "OnlinePlaybackManager.playSong: ${song.title} (${song.id}), source=${song.source}, startPositionMs=$startPositionMs")
        if (newQueue.isNotEmpty()) {
            com.aman.auramusic.playback.PlaybackQueueCoordinator.setQueueOnline(newQueue, current = song)
        } else {
            com.aman.auramusic.playback.PlaybackQueueCoordinator.setCurrentOnlineSong(song)
        }
        stopPreviousRoute()
        pausedByRequest = false
        listening.select(song.id, restart = startPositionMs == 0L)
        isTransitioning = true
        hasStartedPlaybackForCurrentSong = true
        streamRecovery = StreamRecovery()
        val currentGeneration = playGeneration
        playJob = scope.launch {
            val effectiveQueue = if (newQueue.isNotEmpty()) newQueue else if (!_playbackState.value.queue.contains(song)) _playbackState.value.queue + song else _playbackState.value.queue
            val queueSnapshot = effectiveQueue.toList()
            val isOfflineTarget = song.isOfflinePlayable()
            if (isOfflineTarget) {
                isUsingIFramePlayer = false
                youTubeIFramePlayer.pause()
                preloadJob?.cancel()
            }
            scope.launch(persistenceDispatcher) {
                LastPlayedStore.saveOnline(context, song, startPositionMs, queueSnapshot)
            }

            _playbackState.update {
                it.copy(
                    isBuffering = true,
                    errorMessage = null,
                    currentSong = song,
                    isPlaying = false,
                    durationMs = (song.durationSeconds * 1000L).coerceAtLeast(0L),
                    matchedLocalFormat = null,
                    currentPositionMs = startPositionMs,
                    currentLyrics = null,
                    activeLyricsLineIndex = -1,
                    isLoadingLyrics = true,
                    queue = effectiveQueue
                )
            }

            com.aman.auramusic.playback.PlaybackService.ensurePlaybackStarted(context)
            dispatchSongChanged(song)

            loadSongLyrics(song, preferCached = true)

            val currentQueue = _playbackState.value.queue
            val index = currentQueue.indexOfFirst { it.id == song.id && it.source == song.source }
            _playbackState.update { it.copy(queueIndex = index) }

            preloadJob?.cancel()
            val selectedEngineNow = _playbackState.value.selectedEngine
            if (gaplessEnabled && !localOnly && index != -1 && index + 1 < currentQueue.size) {
                val nextSong = currentQueue[index + 1]
                val nextUsesExoDirect = nextSong.source == AudioSource.JIOSAAVN ||
                    (nextSong.source == AudioSource.YOUTUBE &&
                        (selectedEngineNow == StreamingEngine.BITCHORD || selectedEngineNow == StreamingEngine.DA_TUNES))
                if (nextUsesExoDirect) {
                    preloadJob = scope.launch(Dispatchers.IO) {
                        if (!isActive) return@launch
                        if (matchIndex?.candidates(nextSong, false)?.isNotEmpty() == true) return@launch
                        val preparedNext = if (nextSong.streamUrl.isBlank()) {
                            runCatching { sharedRepository.resolveStream(nextSong) }.getOrDefault(nextSong)
                        } else {
                            nextSong
                        }
                        if (!isActive) return@launch
                        CacheManager.preloadUpcomingTrack(
                            context = context,
                            song = preparedNext,
                            scope = this,
                            userAgent = HTTP_USER_AGENT
                        )?.join()
                    }
                }
            }

            // ========================================================
            // PLAYBACK ROUTING: Downloaded Offline (ExoPlayer) vs Local Device (VLC) vs JioSaavn vs YouTube
            // ========================================================
            val downloadedUri = if (song.source != AudioSource.LOCAL || song.extractorTier == "Offline Download") {
                runCatching { localMediaResolver.resolveLocalUri(song.id) }.getOrNull()
                    ?: song.takeIf { it.extractorTier == "Offline Download" && it.streamUrl.isNotBlank() }?.let { s ->
                        if (s.streamUrl.startsWith("content://") || s.streamUrl.startsWith("file://")) {
                            runCatching { android.net.Uri.parse(s.streamUrl) }.getOrNull()
                        } else {
                            runCatching { android.net.Uri.fromFile(java.io.File(s.streamUrl)) }.getOrNull()
                        }
                    }
            } else null
            if (currentGeneration != playGeneration) return@launch

            val match = if (downloadedUri == null && !isOfflineTarget && !localOnly) findLocalMatch(song) else null
            if (currentGeneration != playGeneration) return@launch
            if (downloadedUri != null) {
                isUsingIFramePlayer = false
                isUsingVlcPlayer = false
                vlcPlayerManager.pauseIfOwner(com.aman.auramusic.playback.VlcPlayerManager.Owner.ONLINE)
                youTubeIFramePlayer.pause()

                val offlineSong = song.copy(
                    streamUrl = downloadedUri.toString(),
                    extractorTier = "Offline Download"
                )
                losslessTrack = offlineSong.lossless()
                applyEqOnly()
                _playbackState.update {
                    it.copy(
                        currentSong = offlineSong,
                        activePlayerType = "ExoPlayer (Offline)"
                    )
                }

                try {
                    val mediaItem = MediaItem.Builder()
                        .setUri(downloadedUri)
                        .setMediaId(song.id)
                        .build()

                    installMediaItem(mediaItem)
                    if (startPositionMs > 0L) {
                        exoPlayer.seekTo(startPositionMs)
                    }
                    fadeInJob?.cancel()
                    startCrossfadeFadeInIfEnabled()
                    exoPlayer.prepare()
                    exoPlayer.playWhenReady = true
                } catch (t: Throwable) {
                    Log.e("AuraPlaybackDebug", "ExoPlayer failed to start offline download ${song.title}", t)
                    fallbackToVlc(offlineSong, t.localizedMessage ?: "Offline playback error")
                }
            } else if (match != null || (song.source == AudioSource.LOCAL && song.streamUrl.isNotBlank())) {
                val file = match ?: song
                val localUri = if (file.streamUrl.startsWith("content://") || file.streamUrl.startsWith("file://")) {
                    android.net.Uri.parse(file.streamUrl)
                } else {
                    android.net.Uri.fromFile(java.io.File(file.streamUrl))
                }
                val initialUseExo = shouldUseExoPlayerForLocal(file.format, file.streamUrl)
                val needsCodecProbe = match == null && initialUseExo && (
                    file.format.contains("alac", ignoreCase = true) ||
                        file.format.equals("m4a", ignoreCase = true) ||
                        file.streamUrl.substringBefore('?').endsWith(".m4a", ignoreCase = true)
                    )
                val probedMime = if (needsCodecProbe) detectLocalAudioMime(localUri) else null
                if (currentGeneration != playGeneration) return@launch
                val isAlac = probedMime?.contains("alac") == true
                val effectiveSong = if (isAlac) {
                    file.copy(format = "ALAC", audioCodec = "Apple Lossless (ALAC)", bitrate = "Lossless")
                } else file
                activeMatch = match
                losslessTrack = effectiveSong.lossless()
                applyEffects()
                val useExo = initialUseExo && !isAlac
                Log.d("AuraPlaybackDebug", "Local track routing: title=${effectiveSong.title}, probedMime=$probedMime, useExo=$useExo")
                isUsingIFramePlayer = false
                youTubeIFramePlayer.pause()

                if (useExo) {
                    isUsingVlcPlayer = false
                    vlcPlayerManager.pauseIfOwner(com.aman.auramusic.playback.VlcPlayerManager.Owner.ONLINE)

                    _playbackState.update {
                        it.copy(
                            currentSong = if (match == null) effectiveSong else song,
                            matchedLocalFormat = match?.format,
                            durationMs = (effectiveSong.durationSeconds * 1000L).coerceAtLeast(0L),
                            activePlayerType = "ExoPlayer (Local ${effectiveSong.format})",
                            isBuffering = false
                        )
                    }
                    try {
                        installMediaItem(
                            MediaItem.Builder()
                                .setUri(localUri)
                                .setMediaId(song.id)
                                .build()
                        )
                        if (startPositionMs > 0L) {
                            exoPlayer.seekTo(startPositionMs)
                        }
                        startCrossfadeFadeInIfEnabled()
                        exoPlayer.prepare()
                        exoPlayer.playWhenReady = true
                    } catch (t: Throwable) {
                        Log.e("AuraPlaybackDebug", "ExoPlayer failed to start local track ${effectiveSong.title}", t)
                        if (!recoverMatch()) fallbackToVlc(effectiveSong, t.localizedMessage ?: "Local playback error")
                    }
                } else {
                    isUsingVlcPlayer = true
                    fadeInJob?.cancel()
                    stopProgressTracker()
                    runCatching {
                        startedPlayer?.stop()
                        startedPlayer?.clearMediaItems()
                    }

                    _playbackState.update {
                        it.copy(
                            currentSong = if (match == null) effectiveSong else song,
                            matchedLocalFormat = match?.format,
                            durationMs = (effectiveSong.durationSeconds * 1000L).coerceAtLeast(0L),
                            activePlayerType = "VLC (${effectiveSong.format})",
                            isBuffering = false
                        )
                    }

                    vlcPlayerManager.play(effectiveSong.streamUrl, startPositionMs, effectiveSong.lossless(), com.aman.auramusic.playback.VlcPlayerManager.Owner.ONLINE)
                }
            } else {
                playProvider(song, startPositionMs, currentGeneration)
            }
        }
    }

    private suspend fun playProvider(song: OnlineSong, startPositionMs: Long, currentGeneration: Long) {
        if (localOnly || currentGeneration != playGeneration) return
        try {
            startProvider(song, startPositionMs, currentGeneration)
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            if (currentGeneration != playGeneration) return
            failPlayback("Unable to start stream. Check your connection and try again.")
        }
    }

    private suspend fun startProvider(song: OnlineSong, startPositionMs: Long, currentGeneration: Long) {
        if (song.source == AudioSource.JIOSAAVN) {
            isUsingIFramePlayer = false
            isUsingVlcPlayer = false
            vlcPlayerManager.pauseIfOwner(com.aman.auramusic.playback.VlcPlayerManager.Owner.ONLINE)
            youTubeIFramePlayer.pause()

            val bitrate = _playbackState.value.selectedBitrate.replace(" kbps", "")
            val resolvedSong = kotlinx.coroutines.withContext(Dispatchers.IO) { sharedRepository.resolveStream(song, bitrate) }
            if (currentGeneration != playGeneration) return
            if (resolvedSong.streamUrl.isBlank()) {
                failPlayback("Failed to resolve JioSaavn stream for ${song.title}")
                return
            }

            _playbackState.update {
                it.copy(
                    currentSong = resolvedSong,
                    activePlayerType = "ExoPlayer (JioSaavn 320k)"
                )
            }

            val mediaItem = MediaItem.Builder()
                .setUri(resolvedSong.streamUrl)
                .setMediaId(resolvedSong.id)
                .build()

            installMediaItem(mediaItem)
            if (startPositionMs > 0L) {
                exoPlayer.seekTo(startPositionMs)
            }
            startCrossfadeFadeInIfEnabled()
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true

        } else {
            isUsingVlcPlayer = false
            vlcPlayerManager.pauseIfOwner(com.aman.auramusic.playback.VlcPlayerManager.Owner.ONLINE)
            val engine = _playbackState.value.selectedEngine.canonical()

            when (engine) {
                StreamingEngine.RIPLAY -> {
                    isUsingIFramePlayer = true
                    startedPlayer?.pause()
                    stopProgressTracker()

                    val resolvedSong = song.copy(
                        streamUrl = "https://www.youtube.com/watch?v=${song.id}",
                        extractorTier = "RiPlay Headless Player (v13.0.0)",
                        bitrate = "Official Stream",
                        format = "IFrame Audio"
                    )

                    _playbackState.update {
                        it.copy(
                            currentSong = resolvedSong,
                            activePlayerType = "RiPlay Headless Player"
                        )
                    }

                    val startSec = startPositionMs / 1000f
                    youTubeIFramePlayer.loadAndPlay(song.id, forceWebController = false, startSeconds = startSec)
                }

                StreamingEngine.OBSIDIAN -> {
                    isUsingIFramePlayer = true
                    startedPlayer?.pause()
                    stopProgressTracker()

                    val resolvedSong = song.copy(
                        streamUrl = "https://m.youtube.com/watch?v=${song.id}",
                        extractorTier = "Obsidian Direct Web Player (Unrestricted)",
                        bitrate = "Mobile Web Audio",
                        format = "HTML5 Audio"
                    )

                    _playbackState.update {
                        it.copy(
                            currentSong = resolvedSong,
                            activePlayerType = "Obsidian Web Controller"
                        )
                    }

                    val startSec = startPositionMs / 1000f
                    youTubeIFramePlayer.loadAndPlay(song.id, forceWebController = true, startSeconds = startSec)
                }

                StreamingEngine.BITCHORD, StreamingEngine.DA_TUNES -> {
                    val resolvedSong = kotlinx.coroutines.withContext(Dispatchers.IO) { sharedRepository.resolveStream(song) }
                    if (currentGeneration != playGeneration) return

                    if (resolvedSong.streamUrl.isNotBlank()) {
                        isUsingIFramePlayer = false
                        youTubeIFramePlayer.pause()

                        _playbackState.update {
                            it.copy(
                                currentSong = resolvedSong,
                                activePlayerType = "ExoPlayer (${engine.shortName})"
                            )
                        }

                        val mediaItem = MediaItem.Builder()
                            .setUri(resolvedSong.streamUrl)
                            .setMediaId(resolvedSong.id)
                            .build()

                        installMediaItem(mediaItem)
                        if (startPositionMs > 0L) {
                            exoPlayer.seekTo(startPositionMs)
                        }
                        fadeInJob?.cancel()
                        startCrossfadeFadeInIfEnabled()
                        exoPlayer.prepare()
                        exoPlayer.playWhenReady = true
                    } else {
                        isUsingIFramePlayer = true
                        startedPlayer?.pause()
                        stopProgressTracker()

                        val failoverSong = song.copy(
                            streamUrl = "https://www.youtube.com/watch?v=${song.id}",
                            extractorTier = "${engine.shortName} -> RiPlay Failover",
                            bitrate = "Official Stream",
                            format = "IFrame Audio"
                        )

                        _playbackState.update {
                            it.copy(
                                currentSong = failoverSong,
                                activePlayerType = "RiPlay (Failover)",
                                errorMessage = null
                            )
                        }

                        val startSec = startPositionMs / 1000f
                        youTubeIFramePlayer.loadAndPlay(song.id, forceWebController = false, startSeconds = startSec)
                    }
                }
            }
        }
    }

    fun togglePlayPause() {
        if (playJob?.isActive == true || (isUsingVlcPlayer && (vlcPlayerManager.isPlaying() || vlcPlayerManager.isTransitioning)) ||
            (activeMatch != null && (_playbackState.value.isPlaying || isTransitioning))) {
            pause()
            return
        }
        pausedByRequest = false
        val song = _playbackState.value.currentSong
        if (song != null && !hasStartedPlaybackForCurrentSong) {
            val targetPos = _playbackState.value.currentPositionMs.takeIf { it > 0 }
                ?: LastPlayedStore.getLastPosition(context)
            playSong(song, _playbackState.value.queue, targetPos)
            return
        }

        if (isUsingVlcPlayer) {
            vlcPlayerManager.togglePlayPause()
        } else if (isUsingIFramePlayer) {
            if (_playbackState.value.isPlaying) {
                pause()
            } else {
                youTubeIFramePlayer.play()
            }
        } else {
            if (exoPlayer.isPlaying || (exoPlayer.playWhenReady && exoPlayer.playbackState == Player.STATE_BUFFERING)) {
                pause()
            } else {
                if (exoPlayer.playbackState == Player.STATE_ENDED) {
                    exoPlayer.seekTo(0)
                }
                exoPlayer.play()
            }
        }
    }

    /**
     * Applies an explicit playback state. Unlike togglePlayPause(), this is idempotent
     * and safe to call for repeated Party Mode snapshots.
     */
    fun setPlaying(shouldPlay: Boolean) {
        if (shouldPlay) {
            pausedByRequest = false
            if (playJob?.isActive == true) return
            val song = _playbackState.value.currentSong
            if (song != null && !hasStartedPlaybackForCurrentSong) {
                val targetPos = _playbackState.value.currentPositionMs.takeIf { it > 0L }
                    ?: LastPlayedStore.getLastPosition(context)
                playSong(song, _playbackState.value.queue, targetPos)
                return
            }
            if (isUsingVlcPlayer) {
                if (!vlcPlayerManager.isPlaying() && !vlcPlayerManager.isTransitioning) vlcPlayerManager.togglePlayPause()
            } else if (isUsingIFramePlayer) {
                youTubeIFramePlayer.play()
            } else if (!exoPlayer.isPlaying) {
                if (exoPlayer.playbackState == Player.STATE_ENDED) exoPlayer.seekTo(0L)
                exoPlayer.play()
            }
        } else {
            pause()
        }
    }

    fun pause() {
        pausedByRequest = true
        if (playJob?.isActive == true || recoveringMatch) {
            playGeneration++
            playJob?.cancel()
            recoveringMatch = false
            hasStartedPlaybackForCurrentSong = false
            listening.pause()
            _playbackState.update { it.copy(isPlaying = false, isBuffering = false) }
        }
        isTransitioning = false
        if (isUsingVlcPlayer) {
            if (vlcPlayerManager.retireOnlinePlayer(startingOnly = true)) {
                isUsingVlcPlayer = false
                activeMatch = null
                hasStartedPlaybackForCurrentSong = false
                listening.pause()
                _playbackState.update { it.copy(isPlaying = false, isBuffering = false, matchedLocalFormat = null) }
            } else {
                vlcPlayerManager.pauseIfOwner(com.aman.auramusic.playback.VlcPlayerManager.Owner.ONLINE)
            }
        } else if (isUsingIFramePlayer) {
            _playbackState.update { it.copy(isPlaying = false, isBuffering = false) }
            youTubeIFramePlayer.pause()
        } else {
            startedPlayer?.pause()
        }
        val pausedState = _playbackState.value
        pausedState.currentSong?.let { persistPosition(it, pausedState.currentPositionMs) }
        _playbackState.value.currentSong?.let { song ->
            dispatchPlaybackStateChanged(song, false, _playbackState.value.currentPositionMs)
        }
    }

    internal fun startSectionRepeat(song: OnlineSong, range: LoopRange): Boolean {
        val state = _playbackState.value
        if (!hasStartedPlaybackForCurrentSong || isTransitioning || state.isBuffering || state.errorMessage != null) return false
        if (!section.start(song, state.currentSong, state.durationMs, range, android.os.SystemClock.elapsedRealtime())) return false
        performSeek(range.start, persist = true)
        return true
    }

    internal fun clearSectionRepeat() = section.clear()

    private fun consumeSectionProgress(position: Long, duration: Long): Boolean {
        if (sectionRepeat.value == null || isTransitioning) return false
        val state = _playbackState.value
        val target = section.rewind(position, duration, state.isPlaying && !state.isBuffering,
            android.os.SystemClock.elapsedRealtime()) ?: return section.awaitingSeek
        performSeek(target, persist = false)
        return true
    }

    fun seekTo(positionMs: Long) {
        section.manualSeek(positionMs)
        performSeek(positionMs, persist = true)
    }

    private fun performSeek(positionMs: Long, persist: Boolean) {
        _playbackState.update { it.copy(currentPositionMs = positionMs) }
        if (persist) _playbackState.value.currentSong?.let { persistPosition(it, positionMs) }
        _playbackState.value.currentSong?.let { song ->
            dispatchSeek(song, positionMs)
        }
        if (!hasStartedPlaybackForCurrentSong) {
            return
        }
        if (isUsingVlcPlayer) {
            vlcPlayerManager.seekTo(positionMs)
        } else if (isUsingIFramePlayer) {
            youTubeIFramePlayer.seekTo(positionMs)
        } else {
            exoPlayer.seekTo(positionMs.coerceIn(0L, exoPlayer.duration.coerceAtLeast(0L)))
        }
    }

    fun seekToFraction(fraction: Float) {
        val duration = _playbackState.value.durationMs
        val targetMs = (duration * fraction).toLong()
        seekTo(targetMs)
    }

    fun playNext(isManual: Boolean = false) {
        section.clear()
        val started = com.aman.auramusic.playback.PlaybackQueueCoordinator.playNextTrack(isManual)
        if (started) return

        val state = _playbackState.value
        val queue = state.queue
        if (queue.isEmpty()) {
            Log.d("AuraPlaybackDebug", "playNext: Online queue is empty")
            return
        }

        Log.d("AuraPlaybackDebug", "Online playNext: queueIndex=${state.queueIndex}, queueSize=${queue.size}, isShuffle=${state.isShuffleEnabled}, isRepeat=${state.isRepeatEnabled}, isManual=$isManual")

        if (!state.isShuffleEnabled && !state.isRepeatEnabled && !isManual && state.queueIndex >= queue.size - 1) {
            Log.d("AuraPlaybackDebug", "Online queue natural end reached with repeat disabled. Cleanly pausing.")
            isTransitioning = false
            pause()
            return
        }

        val nextIndex = if (state.isShuffleEnabled) {
            queue.indices.random()
        } else {
            (state.queueIndex + 1) % queue.size
        }

        playSong(queue[nextIndex])
    }

    fun playPrevious() {
        section.clear()
        val state = _playbackState.value
        if (state.currentPositionMs > 3000) {
            seekTo(0)
            return
        }

        val started = com.aman.auramusic.playback.PlaybackQueueCoordinator.playPreviousTrack()
        if (started) return

        val queue = state.queue
        if (queue.isEmpty()) return

        val prevIndex = if (state.queueIndex > 0) state.queueIndex - 1 else queue.size - 1
        playSong(queue[prevIndex])
    }

    fun toggleShuffle() {
        com.aman.auramusic.playback.PlaybackQueueCoordinator.toggleShuffle()
    }

    fun toggleRepeat() {
        com.aman.auramusic.playback.PlaybackQueueCoordinator.toggleRepeat()
    }

    fun setPreferredBitrate(bitrate: String) {
        val clean = bitrate.replace(" kbps", "").trim()
        if (clean in setOf("320", "160", "96")) {
            _playbackState.update { it.copy(selectedBitrate = "$clean kbps") }
        }
    }

    fun changeBitrate(bitrate: String) {
        val clean = bitrate.replace(" kbps", "").trim()
        _playbackState.update { it.copy(selectedBitrate = "$clean kbps") }
        val currentSong = _playbackState.value.currentSong
        if (currentSong != null && currentSong.source == AudioSource.JIOSAAVN && hasStartedPlaybackForCurrentSong) {
            val currentPos = _playbackState.value.currentPositionMs.coerceAtLeast(0L)
            playSong(currentSong, startPositionMs = currentPos)
        }
    }

    fun toggleLyricsMode() {
        _playbackState.update { it.copy(isLyricsMode = !it.isLyricsMode) }
    }

    fun addToQueue(song: OnlineSong) {
        if (localOnly && !song.isOfflinePlayable()) return
        com.aman.auramusic.playback.PlaybackQueueCoordinator.addToQueue(
            com.aman.auramusic.playback.PlaybackQueueCoordinator.createTrack(song)
        )
    }

    fun removeQueueItem(songId: String) {
        val target = _playbackState.value.queue.find { it.id == songId }
        val targetKey = if (target != null) "online:${target.source}:${target.id}" else "online:$songId"
        com.aman.auramusic.playback.PlaybackQueueCoordinator.removeTrack(targetKey)
    }

    fun clearQueueExceptCurrent() {
        com.aman.auramusic.playback.PlaybackQueueCoordinator.clearQueueExceptCurrent()
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        com.aman.auramusic.playback.PlaybackQueueCoordinator.moveTrack(fromIndex, toIndex)
    }

    private fun handleSongEnded(isVerifiedEof: Boolean = false) {
        if (isTransitioning) {
            Log.d("AuraPlaybackDebug", "handleSongEnded ignored during track transition")
            return
        }
        val now = System.currentTimeMillis()
        val state = _playbackState.value

        // Validate the completion before allowing the sleep timer to consume it. Some online
        // engines can emit transient/duplicate end callbacks during source transitions.
        val effectivePosMs = if (isVerifiedEof && state.durationMs > 0L) state.durationMs else state.currentPositionMs
        if (!NaturalTrackEndGuard.shouldHandle(
                nowMs = now,
                lastHandledTimeMs = lastEndHandledTimeMs,
                durationMs = state.durationMs,
                positionMs = effectivePosMs
            )
        ) {
            if (now - lastEndHandledTimeMs < 500L) {
                Log.d("AuraPlaybackDebug", "handleSongEnded debounced duplicate trigger within 500ms")
            } else {
                Log.w(
                    "AuraPlaybackDebug",
                    "handleSongEnded ignored: premature end event at pos=${state.currentPositionMs}ms (duration=${state.durationMs}ms)"
                )
            }
            return
        }

        // Record every accepted completion, including one consumed by the sleep timer, so a
        // second callback from the same track cannot advance the queue after the timer fires.
        section.clear()
        lastEndHandledTimeMs = now
        listening.completed()

        val endedSong = state.currentSong
        if (endedSong != null) {
            val consumed = (eventListener?.let { listener ->
                runCatching { listener.onSongEnded(endedSong) }.getOrDefault(false)
            } == true) || listeners.any { listener ->
                runCatching { listener.onSongEnded(endedSong) }.getOrDefault(false)
            }
            if (consumed) {
                Log.d("AuraPlaybackDebug", "Natural end consumed by sleep timer")
                return
            }
        }

        val currentRepeatMode = com.aman.auramusic.playback.PlaybackQueueCoordinator.repeatMode
        Log.d("AuraPlaybackDebug", "handleSongEnded triggered: repeatMode=$currentRepeatMode")

        val started = com.aman.auramusic.playback.PlaybackQueueCoordinator.playNextTrack(isManual = false)
        if (!started) {
            Log.d("AuraPlaybackDebug", "handleSongEnded: End of queue reached cleanly, pausing.")
            pause()
        }
    }

    internal var playerUiVisible = false
    internal var partyTiming = false

    private fun startProgressTracker() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                if (!isUsingIFramePlayer && !isUsingVlcPlayer) {
                    val currentPos = exoPlayer.currentPosition.coerceAtLeast(0L)
                    val lyrics = _playbackState.value.currentLyrics
                    val effectivePos = LyricsOffsets.effectivePositionMs(currentPos, activeLyricsOffsetMs)
                    val activeLine = lyrics?.findActiveLineIndex(effectivePos) ?: -1

                    val exoDur = exoPlayer.duration.coerceAtLeast(0L)
                    if (consumeSectionProgress(currentPos, exoDur)) {
                        delay(150)
                        continue
                    }
                    val fadeMs = if (crossfadeEnabled) options.getInt("fade", 2).coerceIn(0, 12) * 1000L else 0L
                    if (crossfadeEnabled && fadeInJob?.isActive != true && exoDur > 0L) {
                        val gain = if (sectionRepeat.value != null) 1f else fadeGain(currentPos, exoDur, fadeMs)
                        if (exoPlayer.volume != gain) exoPlayer.volume = gain
                    }
                    _playbackState.update {
                        val updatedSong = if (it.currentSong != null && it.currentSong.durationSeconds <= 0L && exoDur > 0L) {
                            it.currentSong.copy(durationSeconds = exoDur / 1000L)
                        } else it.currentSong
                        it.copy(
                            currentSong = updatedSong,
                            currentPositionMs = currentPos,
                            durationMs = exoDur,
                            bufferedPositionMs = exoPlayer.bufferedPosition.coerceAtLeast(0L),
                            activeLyricsLineIndex = activeLine
                        )
                    }
                    _playbackState.value.currentSong?.let { song ->
                        dispatchProgressUpdate(song, currentPos, exoDur)
                    }
                    delay(progressDelayMs(playerUiVisible, partyTiming, sectionRepeat.value != null, exoDur - currentPos, fadeMs))
                } else return@launch
            }
        }
    }

    private fun stopProgressTracker() {
        progressJob?.cancel()
        progressJob = null
    }

    fun release() {
        section.clear()
        matchIndex = null
        activeMatch = null
        recoveringMatch = false
        listening.close()
        eqPreview = null
        routeRequestToken++
        transferJob?.cancel()
        muteMonitorJob?.cancel()
        muteMonitorJob = null
        stopSystemEqObserver?.invoke()
        stopSystemEqObserver = null
        vlcPlayerManager.outputChanged = null
        outputTrack.get()?.removeOnRoutingChangedListener(eqRouteListener)
        routeHandler.removeCallbacks(refreshRoute)
        outputTrack.clear()
        localPlaybackActiveProvider = { false }
        com.aman.auramusic.playback.PlaybackQueueCoordinator.removeEngineSyncListener(engineSyncListener)
        options.unregisterOnSharedPreferenceChangeListener(preferenceListener)
        audioRoutes.unregisterAudioDeviceCallback(routes)
        Log.d("AuraPlaybackDebug", "OnlinePlaybackManager.release() called")
        isTransitioning = false
        playGeneration++
        playJob?.cancel()
        lyricsJob?.cancel()
        preloadJob?.cancel()
        fadeInJob?.cancel()
        isUsingIFramePlayer = false
        isUsingVlcPlayer = false
        pausedByRequest = true
        dispatchPlaybackStopped(_playbackState.value.currentSong)
        stopProgressTracker()
        startedPlayer?.release()
        vlcPlayerManager.release()
        youTubeIFramePlayer.release()
        scope.cancel()
    }

    internal companion object {
        val HTTP_USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AuraMusicPlayer/${com.aman.auramusic.BuildConfig.VERSION_NAME}"
        private val EXO_LOCAL_EXTENSIONS = setOf("mp3", "m4a", "aac", "flac", "wav", "ogg", "opus")
        private val VLC_ONLY_EXTENSIONS = setOf("wma", "ape", "dsf", "dff", "alac", "mkv", "avi")

        internal fun shouldUseExoPlayerForLocal(format: String, pathOrUri: String): Boolean {
            val ext = pathOrUri.substringBefore('?').substringAfterLast('.', "").lowercase()
            val normFormat = format.lowercase()
            if (ext in VLC_ONLY_EXTENSIONS || normFormat in setOf("wma", "ape", "dsf", "dff", "alac")) {
                return false
            }
            if (ext in EXO_LOCAL_EXTENSIONS) return true
            return normFormat in setOf("mp3", "m4a", "aac", "flac", "wav", "ogg", "opus", "aac / alac")
        }

        internal fun classifyPlaybackError(error: PlaybackException): String {
            return when (error.errorCode) {
                PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> "HTTP error"
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT -> "Network timeout"
                PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND -> "Stream expired or missing"
                PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
                PlaybackException.ERROR_CODE_DECODING_FAILED -> "Codec decode error"
                PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
                PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED -> "Stream format error"
                else -> "Code ${error.errorCode}"
            }
        }
    }
}


/**
 * Shares one online player between the UI and PlaybackService. The service releases it
 * only when the service itself is destroyed; Compose disposal must not stop audio.
 */
object OnlinePlaybackManagerHolder {
    @Volatile
    private var instance: OnlinePlaybackManager? = null
    private val _instanceFlow = MutableStateFlow<OnlinePlaybackManager?>(null)
    val instanceFlow: StateFlow<OnlinePlaybackManager?> = _instanceFlow.asStateFlow()

    @Synchronized
    fun get(context: Context): OnlinePlaybackManager {
        return instance ?: OnlinePlaybackManager(context.applicationContext).also {
            instance = it
            _instanceFlow.value = it
        }
    }

    @Synchronized
    fun getIfCreated(): OnlinePlaybackManager? = instance

    @Synchronized
    fun releaseIfCreated() {
        val current = instance ?: return
        instance = null
        _instanceFlow.value = null
        current.release()
    }
}
