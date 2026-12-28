package com.aman.auramusic.online.player

import com.aman.auramusic.online.model.OnlineSong
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal data class LoopRange(val start: Long, val end: Long) {
    fun valid(duration: Long) = start >= 0 && end > start && end - start >= MIN_LENGTH &&
        duration >= MIN_LENGTH + END_MARGIN && end <= duration - END_MARGIN

    companion object {
        const val MIN_LENGTH = 2_000L
        const val END_MARGIN = 1_500L
    }
}

internal class SectionRepeat {
    private val active = MutableStateFlow<LoopRange?>(null)
    val range = active.asStateFlow()
    private var waitingSince: Long? = null
    val awaitingSeek: Boolean get() = waitingSince != null

    fun start(expected: OnlineSong, current: OnlineSong?, duration: Long, selection: LoopRange, now: Long): Boolean {
        if (current?.id != expected.id || current.source != expected.source || !selection.valid(duration)) return false
        waitingSince = now
        active.value = selection
        return true
    }

    fun clear() {
        active.value = null
        waitingSince = null
    }

    fun manualSeek(position: Long) {
        val loop = active.value ?: return
        if (position !in loop.start until loop.end) clear() else waitingSince = null
    }

    fun rewind(position: Long, duration: Long, playing: Boolean, now: Long): Long? {
        val loop = active.value ?: return null
        if (duration > 0 && !loop.valid(duration)) {
            clear()
            return null
        }
        if (position in loop.start until loop.end) {
            waitingSince = null
            return null
        }
        if (!playing) return null
        val pending = waitingSince
        if (pending != null) {
            if (now - pending >= 4_000L) clear()
            return null
        }
        if (position < loop.end) return null
        waitingSince = now
        return loop.start
    }
}
