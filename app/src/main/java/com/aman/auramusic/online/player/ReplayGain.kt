package com.aman.auramusic.online.player

import android.content.SharedPreferences
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.metadata.flac.VorbisComment
import androidx.media3.extractor.metadata.id3.TextInformationFrame
import kotlin.math.log10
import kotlin.math.min
import kotlin.math.pow

internal const val REPLAY_MODE = "replay_gain_mode"
internal const val REPLAY_TRIM = "replay_gain_trim"
internal const val REPLAY_PROTECT = "replay_gain_protect"
internal enum class ReplayMode(val label: String) { OFF("Off"), TRACK("Track"), ALBUM("Album") }

internal data class ReplayGainTags(
    val trackGain: Double? = null,
    val trackPeak: Double? = null,
    val albumGain: Double? = null,
    val albumPeak: Double? = null
)

private val decimalTag = Regex("[+-]?(?:[0-9]+(?:\\.[0-9]*)?|\\.[0-9]+)")

internal fun parseReplayGain(entries: Iterable<Pair<String, String>>): ReplayGainTags {
    var tags = ReplayGainTags()
    for ((rawKey, rawValue) in entries) {
        if (rawKey.length > 64 || rawValue.length > 64) continue
        val key = rawKey.trim().uppercase()
        if (!key.startsWith("REPLAYGAIN_")) continue
        val text = rawValue.trim()
        val value = if (key.endsWith("_GAIN") && text.endsWith("dB", true)) text.dropLast(2).trimEnd() else text
        if (!decimalTag.matches(value)) continue
        val db = value.toDoubleOrNull() ?: continue
        tags = when (key) {
            "REPLAYGAIN_TRACK_GAIN" -> if (db in -60.0..60.0) tags.copy(trackGain = tags.trackGain ?: db) else tags
            "REPLAYGAIN_ALBUM_GAIN" -> if (db in -60.0..60.0) tags.copy(albumGain = tags.albumGain ?: db) else tags
            "REPLAYGAIN_TRACK_PEAK" -> if (db > 0 && db <= 16) tags.copy(trackPeak = maxOf(tags.trackPeak ?: 0.0, db)) else tags
            "REPLAYGAIN_ALBUM_PEAK" -> if (db > 0 && db <= 16) tags.copy(albumPeak = maxOf(tags.albumPeak ?: 0.0, db)) else tags
            else -> tags
        }
    }
    return tags
}

@OptIn(UnstableApi::class)
@Suppress("DEPRECATION")
internal fun Tracks.replayGainTags(): ReplayGainTags {
    for (group in groups) {
        if (group.type != C.TRACK_TYPE_AUDIO || !group.isSelected) continue
        for (i in 0 until group.length) {
            if (!group.isTrackSelected(i)) continue
            val data = group.getTrackFormat(i).metadata ?: continue
            val entries = buildList {
                for (j in 0 until data.length().coerceAtMost(512)) {
                    when (val entry = data[j]) {
                        is VorbisComment -> add(entry.key to entry.value)
                        is TextInformationFrame -> if (entry.id == "TXXX" || entry.id == "TXX") {
                            val key = entry.description ?: continue
                            entry.values.firstOrNull()?.let { add(key to it) }
                        }
                    }
                }
            }
            return parseReplayGain(entries)
        }
    }
    return ReplayGainTags()
}

internal fun SharedPreferences.replayMode(): ReplayMode {
    val stored = getString(REPLAY_MODE, null)
    return ReplayMode.entries.firstOrNull { it.name == stored } ?: ReplayMode.OFF
}

internal fun SharedPreferences.replayDb(tags: ReplayGainTags): Double =
    replayGainDb(tags, replayMode(), getInt(REPLAY_TRIM, 0), getBoolean(REPLAY_PROTECT, true))

internal fun replayGainDb(tags: ReplayGainTags, mode: ReplayMode, trim: Int, protect: Boolean): Double {
    if (mode == ReplayMode.OFF) return 0.0
    val album = mode == ReplayMode.ALBUM && tags.albumGain != null
    val gain = (if (album) tags.albumGain else tags.trackGain) ?: return 0.0
    if (!gain.isFinite()) return 0.0
    val adjusted = (gain + trim.coerceIn(-12, 12)).coerceIn(-20.0, 12.0)
    if (!protect) return adjusted
    val peak = if (album) maxOf(tags.albumPeak ?: 0.0, tags.trackPeak ?: 0.0) else tags.trackPeak ?: 0.0
    val ceiling = if (peak.isFinite() && peak > 0.0) -20 * log10(peak) else 0.0
    return min(adjusted, ceiling).coerceAtLeast(-25.0)
}

internal fun vlcOutputScale(combinedDb: Float): Double =
    if (combinedDb < -20f) 10.0.pow((combinedDb + 20.0) / 20.0) else 1.0
