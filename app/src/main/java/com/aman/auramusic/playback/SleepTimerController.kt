package com.aman.auramusic.playback

import android.content.Context
import androidx.core.content.edit
import com.aman.auramusic.online.player.playbackOptions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class SleepTimerSnapshot(
    val endWallMs: Long? = null,
    val atTrackEnd: Boolean = false,
    val fadeEnabled: Boolean = true,
    val selectedMinutes: Int = 0
) {
    val isActive: Boolean
        get() = atTrackEnd || endWallMs != null
}

object SleepTimerController {
    @Volatile
    private var initialized = false

    private val _state = MutableStateFlow(SleepTimerSnapshot())
    val state: StateFlow<SleepTimerSnapshot> = _state.asStateFlow()

    fun ensureLoaded(context: Context, nowWallMs: Long = System.currentTimeMillis()): SleepTimerSnapshot =
        synchronized(this) {
            val appContext = context.applicationContext
            val prefs = appContext.playbackOptions()
            val fadeEnabled = prefs.getBoolean(SleepTimerPolicy.PREF_FADE_ENABLED_KEY, true)
            val decoded = SleepTimerPolicy.decodeState(prefs.getString(SleepTimerPolicy.PREF_STATE_KEY, null))
            val resolved = when {
                decoded == null -> SleepTimerSnapshot(fadeEnabled = fadeEnabled)
                decoded.atTrackEnd -> SleepTimerSnapshot(
                    endWallMs = null,
                    atTrackEnd = true,
                    fadeEnabled = prefs.getBoolean(SleepTimerPolicy.PREF_FADE_ENABLED_KEY, decoded.fadeEnabled),
                    selectedMinutes = SleepTimerPolicy.TRACK_END_SENTINEL
                )
                decoded.endWallMs != null && decoded.endWallMs > nowWallMs -> SleepTimerSnapshot(
                    endWallMs = decoded.endWallMs,
                    atTrackEnd = false,
                    fadeEnabled = prefs.getBoolean(SleepTimerPolicy.PREF_FADE_ENABLED_KEY, decoded.fadeEnabled),
                    selectedMinutes = decoded.lastMinutes.coerceAtLeast(0)
                )
                else -> SleepTimerSnapshot(
                    fadeEnabled = prefs.getBoolean(SleepTimerPolicy.PREF_FADE_ENABLED_KEY, decoded.fadeEnabled)
                ).also { persist(appContext, it) }
            }
            initialized = true
            _state.value = resolved
            resolved
        }

    fun current(context: Context? = null): SleepTimerSnapshot =
        if (context != null && !initialized) ensureLoaded(context) else _state.value

    fun remainingMs(
        snapshot: SleepTimerSnapshot = _state.value,
        nowWallMs: Long = System.currentTimeMillis()
    ): Long {
        if (snapshot.atTrackEnd) return 0L
        val end = snapshot.endWallMs ?: return 0L
        return (end - nowWallMs).coerceAtLeast(0L)
    }

    fun formatLabel(
        snapshot: SleepTimerSnapshot = _state.value,
        nowWallMs: Long = System.currentTimeMillis()
    ): String? = SleepTimerPolicy.formatLabel(remainingMs(snapshot, nowWallMs), snapshot.atTrackEnd)

    fun isFadeEnabled(context: Context): Boolean = synchronized(this) {
        if (!initialized) {
            ensureLoaded(context).fadeEnabled
        } else {
            context.applicationContext.playbackOptions()
                .getBoolean(SleepTimerPolicy.PREF_FADE_ENABLED_KEY, _state.value.fadeEnabled)
        }
    }

    fun setFadeEnabled(context: Context, enabled: Boolean): SleepTimerSnapshot = synchronized(this) {
        val base = if (!initialized) ensureLoaded(context) else _state.value
        val next = base.copy(fadeEnabled = enabled)
        persist(context.applicationContext, next)
        _state.value = next
        next
    }

    fun schedule(
        context: Context,
        minutes: Int,
        nowWallMs: Long = System.currentTimeMillis()
    ): SleepTimerSnapshot = synchronized(this) {
        val base = if (!initialized) ensureLoaded(context) else _state.value
        val next = when {
            minutes == SleepTimerPolicy.TRACK_END_SENTINEL -> SleepTimerSnapshot(
                endWallMs = null,
                atTrackEnd = true,
                fadeEnabled = base.fadeEnabled,
                selectedMinutes = SleepTimerPolicy.TRACK_END_SENTINEL
            )
            minutes > 0 -> {
                val boundedMinutes = minutes.coerceAtMost(SleepTimerPolicy.MAX_MINUTES)
                SleepTimerSnapshot(
                    endWallMs = nowWallMs + boundedMinutes * 60_000L,
                    atTrackEnd = false,
                    fadeEnabled = base.fadeEnabled,
                    selectedMinutes = boundedMinutes
                )
            }
            else -> SleepTimerSnapshot(
                endWallMs = null,
                atTrackEnd = false,
                fadeEnabled = base.fadeEnabled,
                selectedMinutes = 0
            )
        }
        persist(context.applicationContext, next)
        _state.value = next
        next
    }

    fun clear(context: Context): SleepTimerSnapshot = synchronized(this) {
        val base = if (!initialized) ensureLoaded(context) else _state.value
        val next = SleepTimerSnapshot(
            endWallMs = null,
            atTrackEnd = false,
            fadeEnabled = base.fadeEnabled,
            selectedMinutes = 0
        )
        persist(context.applicationContext, next)
        _state.value = next
        next
    }

    fun applyPreset(context: Context, minutes: Int): SleepTimerSnapshot {
        val service = PlaybackService.currentInstance
        return if (service != null) {
            if (minutes == 0) {
                service.cancelSleepTimer()
            } else {
                service.startSleepTimer(minutes)
            }
            _state.value
        } else {
            if (minutes == 0) clear(context) else schedule(context, minutes)
        }
    }

    private fun persist(appContext: Context, snapshot: SleepTimerSnapshot) {
        val encoded = SleepTimerPolicy.encodeState(
            endWallMs = snapshot.endWallMs,
            atTrackEnd = snapshot.atTrackEnd,
            fadeEnabled = snapshot.fadeEnabled,
            lastMinutes = snapshot.selectedMinutes
        )
        appContext.playbackOptions().edit {
            putString(SleepTimerPolicy.PREF_STATE_KEY, encoded)
            putBoolean(SleepTimerPolicy.PREF_FADE_ENABLED_KEY, snapshot.fadeEnabled)
        }
    }
}
