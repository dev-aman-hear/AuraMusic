package com.aman.auramusic.playback

import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioTrack

internal data class SignalOutput(val format: AudioFormat, val device: AudioDeviceInfo?, val proActive: Boolean)

internal fun AudioTrack.liveOutput(proActive: Boolean): SignalOutput? = try {
    if (state == AudioTrack.STATE_INITIALIZED && playState == AudioTrack.PLAYSTATE_PLAYING) {
        SignalOutput(format, routedDevice, proActive).takeIf { state == AudioTrack.STATE_INITIALIZED }
    } else null
} catch (_: IllegalStateException) {
    null
}
