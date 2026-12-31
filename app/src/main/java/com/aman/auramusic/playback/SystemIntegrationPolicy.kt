package com.aman.auramusic.playback

enum class SystemLaunchAction(val action: String) {
    OPEN_PLAYER("com.aman.auramusic.action.OPEN_PLAYER"),
    OPEN_SEARCH("com.aman.auramusic.action.OPEN_SEARCH"),
    OPEN_LIBRARY("com.aman.auramusic.action.OPEN_LIBRARY"),
    OPEN_LIKED("com.aman.auramusic.action.OPEN_LIKED"),
    RESUME_LAST("com.aman.auramusic.action.RESUME_LAST");

    companion object {
        fun fromAction(action: String?): SystemLaunchAction? =
            entries.firstOrNull { it.action == action }
    }
}

enum class BluetoothMediaButtonMode(
    val key: String,
    val label: String,
    val description: String
) {
    STANDARD(
        key = "standard",
        label = "Standard",
        description = "Next and previous skip tracks; headset button toggles playback"
    ),
    SEEK_10S(
        key = "seek_10s",
        label = "Seek 10s",
        description = "Next and previous skip forward or back by 10 seconds"
    ),
    DOUBLE_TAP_NEXT_TRIPLE_PREV(
        key = "double_tap_next_triple_prev",
        label = "Multi-tap",
        description = "Double-tap headset button for next, triple-tap for previous"
    );

    companion object {
        const val PREF_KEY = "bt_media_button_mode"

        fun fromKey(key: String?): BluetoothMediaButtonMode =
            entries.firstOrNull { it.key == key } ?: STANDARD
    }
}

data class SleepTimerState(
    val endWallMs: Long? = null,
    val atTrackEnd: Boolean = false,
    val fadeEnabled: Boolean = true,
    val lastMinutes: Int = 0
)

object SleepTimerPolicy {
    const val PREF_STATE_KEY = "sleep_timer_state_v1"
    const val PREF_FADE_ENABLED_KEY = "sleep_timer_fade_enabled"
    const val TRACK_END_SENTINEL = -1
    const val FADE_DURATION_MS = 10_000L
    const val MAX_MINUTES = 1_440
    val PRESET_MINUTES = listOf(0, 5, 10, 15, 30, 45, 60, 90, 120, -1)

    private const val FORMAT_VERSION = "v1"

    fun fadeMultiplier(
        remainingMs: Long,
        fadeEnabled: Boolean,
        fadeDurationMs: Long = FADE_DURATION_MS
    ): Float {
        if (!fadeEnabled || fadeDurationMs <= 0L) return 1f
        if (remainingMs <= 0L) return 0f
        if (remainingMs >= fadeDurationMs) return 1f
        return (remainingMs.toFloat() / fadeDurationMs.toFloat()).coerceIn(0f, 1f)
    }

    fun encodeState(state: SleepTimerState): String {
        val normalizedEnd = if (state.atTrackEnd) null else state.endWallMs?.takeIf { it > 0L }
        val normalizedMinutes = state.lastMinutes.coerceIn(TRACK_END_SENTINEL, MAX_MINUTES)
        val endToken = normalizedEnd?.toString().orEmpty()
        val trackEndToken = if (state.atTrackEnd) "1" else "0"
        val fadeToken = if (state.fadeEnabled) "1" else "0"
        return "$FORMAT_VERSION|$endToken|$trackEndToken|$fadeToken|$normalizedMinutes"
    }

    fun encodeState(
        endWallMs: Long?,
        atTrackEnd: Boolean,
        fadeEnabled: Boolean,
        lastMinutes: Int
    ): String = encodeState(
        SleepTimerState(
            endWallMs = endWallMs,
            atTrackEnd = atTrackEnd,
            fadeEnabled = fadeEnabled,
            lastMinutes = lastMinutes
        )
    )

    fun decodeState(raw: String?): SleepTimerState? {
        if (raw.isNullOrBlank()) return null
        val parts = raw.split('|')
        if (parts.size != 5 || parts[0] != FORMAT_VERSION) return null
        val endWallMs = if (parts[1].isEmpty()) {
            null
        } else {
            parts[1].toLongOrNull()?.takeIf { it > 0L } ?: return null
        }
        val atTrackEnd = when (parts[2]) {
            "1" -> true
            "0" -> false
            else -> return null
        }
        val fadeEnabled = when (parts[3]) {
            "1" -> true
            "0" -> false
            else -> return null
        }
        val lastMinutes = parts[4].toIntOrNull()?.takeIf { it in TRACK_END_SENTINEL..MAX_MINUTES }
            ?: return null
        return SleepTimerState(
            endWallMs = if (atTrackEnd) null else endWallMs,
            atTrackEnd = atTrackEnd,
            fadeEnabled = fadeEnabled,
            lastMinutes = lastMinutes
        )
    }

    fun formatLabel(remainingMs: Long, atTrackEnd: Boolean): String? {
        if (atTrackEnd) return "End of track"
        if (remainingMs <= 0L) return null
        val remainingMin = (remainingMs + 59_999L) / 60_000L
        return if (remainingMin >= 60L) {
            val hours = remainingMin / 60L
            val minutes = remainingMin % 60L
            if (minutes == 0L) "${hours}h left" else "${hours}h ${minutes}m left"
        } else {
            "$remainingMin min left"
        }
    }
}

enum class WidgetLayoutSize {
    COMPACT,
    EXPANDED
}

fun resolveWidgetLayout(minWidthDp: Int, minHeightDp: Int): WidgetLayoutSize =
    if (minHeightDp >= 100 && minWidthDp >= 0) WidgetLayoutSize.EXPANDED else WidgetLayoutSize.COMPACT
