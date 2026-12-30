package com.aman.auramusic.playback

enum class RepeatMode {
    NONE, ONE, ALL
}

object PlaybackActionRegistry {
    var onSetPlaying: ((Boolean) -> Unit)? = null
    var onPlayPause: (() -> Unit)? = null
    var onStop: (() -> Unit)? = null
    var onNext: (() -> Unit)? = null
    var onPrevious: (() -> Unit)? = null
    var onFavorite: (() -> Unit)? = null
    var onSeekTo: ((Long) -> Unit)? = null
    var onSeekBy: ((Long) -> Unit)? = null
    var onLyricToggle: (() -> Unit)? = null
}
