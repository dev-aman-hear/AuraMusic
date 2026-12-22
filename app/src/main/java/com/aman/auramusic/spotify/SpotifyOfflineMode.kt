/*
 * Adapted from Exhale (GPL-3.0). Copyright and license notices preserved.
 */
package com.aman.auramusic.spotify

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object SpotifyOfflineMode {
    enum class Reason { MANUAL, NO_SESSION, SLOW }

    private val _manual = MutableStateFlow(false)
    private val _noSession = MutableStateFlow(false)
    private val _slow = MutableStateFlow(false)

    private val _reason = MutableStateFlow<Reason?>(null)
    private val _active = MutableStateFlow(false)

    val reason: StateFlow<Reason?> = _reason.asStateFlow()
    val active: StateFlow<Boolean> = _active.asStateFlow()

    fun setManual(on: Boolean) {
        synchronized(this) {
            if (_manual.value == on) return
            _manual.value = on
            recomputeLocked()
        }
    }

    fun setNoSession(on: Boolean) {
        synchronized(this) {
            if (_noSession.value == on) return
            _noSession.value = on
            recomputeLocked()
        }
    }

    fun setSlow(on: Boolean) {
        synchronized(this) {
            if (_slow.value == on) return
            _slow.value = on
            recomputeLocked()
        }
    }

    private fun recomputeLocked() {
        val next = when {
            _manual.value -> Reason.MANUAL
            _noSession.value -> Reason.NO_SESSION
            _slow.value -> Reason.SLOW
            else -> null
        }
        if (_reason.value == next) return
        runCatching {
            android.util.Log.i(
                "SpotifyOffline",
                "offline reason: ${_reason.value} -> $next (manual=${_manual.value}, noSession=${_noSession.value}, slow=${_slow.value})"
            )
        }
        _reason.value = next
        _active.value = next != null
    }
}
