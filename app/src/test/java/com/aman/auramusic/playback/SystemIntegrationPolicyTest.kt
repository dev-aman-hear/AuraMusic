package com.aman.auramusic.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SystemIntegrationPolicyTest {

    @Test
    fun systemLaunchActionResolvesKnownAndRejectsUnknown() {
        assertEquals(SystemLaunchAction.OPEN_PLAYER, SystemLaunchAction.fromAction("com.aman.auramusic.action.OPEN_PLAYER"))
        assertEquals(SystemLaunchAction.OPEN_SEARCH, SystemLaunchAction.fromAction("com.aman.auramusic.action.OPEN_SEARCH"))
        assertEquals(SystemLaunchAction.OPEN_LIBRARY, SystemLaunchAction.fromAction("com.aman.auramusic.action.OPEN_LIBRARY"))
        assertEquals(SystemLaunchAction.OPEN_LIKED, SystemLaunchAction.fromAction("com.aman.auramusic.action.OPEN_LIKED"))
        assertEquals(SystemLaunchAction.RESUME_LAST, SystemLaunchAction.fromAction("com.aman.auramusic.action.RESUME_LAST"))
        assertNull(SystemLaunchAction.fromAction(null))
        assertNull(SystemLaunchAction.fromAction(""))
        assertNull(SystemLaunchAction.fromAction("com.aman.auramusic.action.OTHER"))
    }

    @Test
    fun bluetoothMediaButtonModeResolvesKeysAndFallsBackToStandard() {
        assertEquals(BluetoothMediaButtonMode.STANDARD, BluetoothMediaButtonMode.fromKey(null))
        assertEquals(BluetoothMediaButtonMode.STANDARD, BluetoothMediaButtonMode.fromKey("unknown"))
        assertEquals(BluetoothMediaButtonMode.STANDARD, BluetoothMediaButtonMode.fromKey(BluetoothMediaButtonMode.STANDARD.key))
        assertEquals(BluetoothMediaButtonMode.SEEK_10S, BluetoothMediaButtonMode.fromKey(BluetoothMediaButtonMode.SEEK_10S.key))
        assertEquals(
            BluetoothMediaButtonMode.DOUBLE_TAP_NEXT_TRIPLE_PREV,
            BluetoothMediaButtonMode.fromKey(BluetoothMediaButtonMode.DOUBLE_TAP_NEXT_TRIPLE_PREV.key)
        )
        assertTrue(BluetoothMediaButtonMode.entries.all { it.label.isNotBlank() && it.description.isNotBlank() })
    }

    @Test
    fun sleepTimerPolicyPresetsAndFadeCurveAreBounded() {
        assertEquals(listOf(0, 5, 10, 15, 30, 45, 60, 90, 120, -1), SleepTimerPolicy.PRESET_MINUTES)
        assertEquals(10_000L, SleepTimerPolicy.FADE_DURATION_MS)
        assertEquals(1f, SleepTimerPolicy.fadeMultiplier(5_000L, fadeEnabled = false), 0.0001f)
        assertEquals(1f, SleepTimerPolicy.fadeMultiplier(0L, fadeEnabled = false), 0.0001f)
        assertEquals(1f, SleepTimerPolicy.fadeMultiplier(12_000L, fadeEnabled = true), 0.0001f)
        assertEquals(1f, SleepTimerPolicy.fadeMultiplier(10_000L, fadeEnabled = true), 0.0001f)
        assertEquals(0.5f, SleepTimerPolicy.fadeMultiplier(5_000L, fadeEnabled = true), 0.0001f)
        assertEquals(0f, SleepTimerPolicy.fadeMultiplier(0L, fadeEnabled = true), 0.0001f)
        assertEquals(0f, SleepTimerPolicy.fadeMultiplier(-2_000L, fadeEnabled = true), 0.0001f)
        assertEquals(1f, SleepTimerPolicy.fadeMultiplier(5_000L, fadeEnabled = true, fadeDurationMs = 0L), 0.0001f)
    }

    @Test
    fun sleepTimerPolicyEncodeDecodeRoundTripsAndRejectsInvalidPayloads() {
        val timed = SleepTimerState(endWallMs = 1_760_000_000_000L, atTrackEnd = false, fadeEnabled = true, lastMinutes = 30)
        assertEquals(timed, SleepTimerPolicy.decodeState(SleepTimerPolicy.encodeState(timed)))

        val trackEnd = SleepTimerState(endWallMs = null, atTrackEnd = true, fadeEnabled = false, lastMinutes = -1)
        assertEquals(trackEnd, SleepTimerPolicy.decodeState(SleepTimerPolicy.encodeState(trackEnd)))

        val normalizedTrackEnd = SleepTimerPolicy.encodeState(
            endWallMs = 999L,
            atTrackEnd = true,
            fadeEnabled = true,
            lastMinutes = -1
        )
        assertEquals(
            SleepTimerState(endWallMs = null, atTrackEnd = true, fadeEnabled = true, lastMinutes = -1),
            SleepTimerPolicy.decodeState(normalizedTrackEnd)
        )

        val idle = SleepTimerState(endWallMs = null, atTrackEnd = false, fadeEnabled = false, lastMinutes = 0)
        assertEquals(idle, SleepTimerPolicy.decodeState(SleepTimerPolicy.encodeState(idle)))

        assertNull(SleepTimerPolicy.decodeState(null))
        assertNull(SleepTimerPolicy.decodeState(""))
        assertNull(SleepTimerPolicy.decodeState("v2|1000|0|1|15"))
        assertNull(SleepTimerPolicy.decodeState("v1|bad|0|1|15"))
        assertNull(SleepTimerPolicy.decodeState("v1|-5|0|1|15"))
        assertNull(SleepTimerPolicy.decodeState("v1|1000|x|1|15"))
        assertNull(SleepTimerPolicy.decodeState("v1|1000|0|x|15"))
        assertNull(SleepTimerPolicy.decodeState("v1|1000|0|1|9999"))
        assertNull(SleepTimerPolicy.decodeState("v1|1000|0|1"))
    }

    @Test
    fun sleepTimerPolicyFormatsLabels() {
        assertEquals("End of track", SleepTimerPolicy.formatLabel(remainingMs = 0L, atTrackEnd = true))
        assertNull(SleepTimerPolicy.formatLabel(remainingMs = 0L, atTrackEnd = false))
        assertEquals("1 min left", SleepTimerPolicy.formatLabel(remainingMs = 5_000L, atTrackEnd = false))
        assertEquals("15 min left", SleepTimerPolicy.formatLabel(remainingMs = 15 * 60_000L, atTrackEnd = false))
        assertEquals("1h left", SleepTimerPolicy.formatLabel(remainingMs = 60 * 60_000L, atTrackEnd = false))
        assertEquals("1h 30m left", SleepTimerPolicy.formatLabel(remainingMs = 90 * 60_000L, atTrackEnd = false))
    }

    @Test
    fun widgetLayoutSizeResolvesCompactAndExpanded() {
        assertEquals(WidgetLayoutSize.COMPACT, resolveWidgetLayout(minWidthDp = 250, minHeightDp = 56))
        assertEquals(WidgetLayoutSize.COMPACT, resolveWidgetLayout(minWidthDp = 180, minHeightDp = 99))
        assertEquals(WidgetLayoutSize.EXPANDED, resolveWidgetLayout(minWidthDp = 250, minHeightDp = 100))
        assertEquals(WidgetLayoutSize.EXPANDED, resolveWidgetLayout(minWidthDp = 320, minHeightDp = 160))
    }
}
