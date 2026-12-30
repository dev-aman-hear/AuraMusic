package com.aman.auramusic.online.player

internal class StreamRecovery {
    enum class Step { RECONNECT, REFRESH, STOP }

    private var reconnected = false
    private var refreshed = false

    fun next(networkInterruption: Boolean): Step = when {
        refreshed -> Step.STOP
        networkInterruption && !reconnected -> Step.RECONNECT.also { reconnected = true }
        else -> Step.REFRESH.also { refreshed = true }
    }
}

internal data class StreamAttempt(val generation: Long, val mediaId: String) {
    fun owns(active: StreamAttempt?, currentGeneration: Long, currentId: String?) =
        this === active && generation == currentGeneration && mediaId == currentId
}
