package com.aman.auramusic.playback

import android.media.AudioDeviceInfo
import android.os.Build
import com.aman.auramusic.online.model.StreamingEngine
import com.aman.auramusic.online.player.ActiveAudioBackend
import com.aman.auramusic.online.player.AudioDeviceCandidate
import com.aman.auramusic.online.player.AudioRouteCandidate
import com.aman.auramusic.online.player.matchAudioDeviceForRoute
import com.aman.auramusic.online.player.matchRouteForDevice
import com.aman.auramusic.online.player.resolveActiveAudioBackend
import com.aman.auramusic.ui.applemusic.shouldRequestBluetoothConnectForDevice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioRoutingPolicyTest {

    @Test
    fun alignPcmBufferSizeAlwaysMatchesStereoFloatFrameBoundary() {
        assertEquals(32000, alignPcmBufferSize(minBytes = 1024, sampleRate = 48000, bytesPerFrame = 8))
        val aligned22050 = alignPcmBufferSize(minBytes = 1024, sampleRate = 22050, bytesPerFrame = 8)
        assertEquals(14704, aligned22050)
        assertEquals(0, aligned22050 % 8)
        assertEquals(8, alignPcmBufferSize(minBytes = 0, sampleRate = 0, bytesPerFrame = 8))
    }

    @Test
    fun shouldUseVlcPcmEnablesForExplicitDeviceAndStopsOnFailure() {
        assertTrue(
            shouldUseVlcPcm(
                normalize = false,
                rotate = false,
                auto8 = false,
                skipSilence = false,
                hasPreferredDevice = true,
                pcmAvailable = true,
                pcmFailed = false
            )
        )
        assertFalse(
            shouldUseVlcPcm(
                normalize = true,
                rotate = false,
                auto8 = false,
                skipSilence = false,
                hasPreferredDevice = true,
                pcmAvailable = true,
                pcmFailed = true
            )
        )
        assertFalse(
            shouldUseVlcPcm(
                normalize = false,
                rotate = false,
                auto8 = false,
                skipSilence = false,
                hasPreferredDevice = false,
                pcmAvailable = true,
                pcmFailed = false
            )
        )
        assertFalse(
            shouldUseVlcPcm(
                normalize = false,
                rotate = true,
                auto8 = false,
                skipSilence = false,
                hasPreferredDevice = true,
                pcmAvailable = false,
                pcmFailed = false
            )
        )
    }

    @Test
    fun resolveActiveAudioBackendDistinguishesOwners() {
        assertEquals(
            ActiveAudioBackend.IFRAME,
            resolveActiveAudioBackend(
                isUsingIFramePlayer = true,
                isUsingVlcPlayer = true,
                isServiceLocalActive = true,
                isVlcOwnerLocal = true,
                isVlcPlaying = true
            )
        )
        assertEquals(
            ActiveAudioBackend.VLC_LOCAL,
            resolveActiveAudioBackend(
                isUsingIFramePlayer = false,
                isUsingVlcPlayer = false,
                isServiceLocalActive = true,
                isVlcOwnerLocal = true,
                isVlcPlaying = false
            )
        )
        assertEquals(
            ActiveAudioBackend.VLC_ONLINE,
            resolveActiveAudioBackend(
                isUsingIFramePlayer = false,
                isUsingVlcPlayer = true,
                isServiceLocalActive = false,
                isVlcOwnerLocal = false,
                isVlcPlaying = true
            )
        )
        assertEquals(
            ActiveAudioBackend.EXO,
            resolveActiveAudioBackend(
                isUsingIFramePlayer = false,
                isUsingVlcPlayer = false,
                isServiceLocalActive = false,
                isVlcOwnerLocal = true,
                isVlcPlaying = false
            )
        )
    }

    @Test
    fun routeMatchingHandlesUniqueNameAndRejectsAmbiguity() {
        val speaker = AudioDeviceCandidate(id = 3, name = "Phone", address = "", type = AudioDeviceInfo.TYPE_BUILTIN_SPEAKER)
        val budsA = AudioDeviceCandidate(id = 10, name = "Buds Pro", address = "AA:BB", type = AudioDeviceInfo.TYPE_BLUETOOTH_A2DP)
        val budsB = AudioDeviceCandidate(id = 11, name = "Studio Cans", address = "CC:DD", type = AudioDeviceInfo.TYPE_BLUETOOTH_A2DP)
        val duplicateBuds = AudioDeviceCandidate(id = 12, name = "Buds Pro", address = "EE:FF", type = AudioDeviceInfo.TYPE_BLUETOOTH_A2DP)

        val speakerRoute = AudioRouteCandidate("r1", "Phone Speaker", AudioDeviceInfo.TYPE_BUILTIN_SPEAKER)
        val routeA = AudioRouteCandidate("r2", "Buds Pro", AudioDeviceInfo.TYPE_BLUETOOTH_A2DP)
        val routeB = AudioRouteCandidate("r3", "Studio Cans", AudioDeviceInfo.TYPE_BLUETOOTH_A2DP)
        val duplicateRoute = AudioRouteCandidate("r4", "Buds Pro", AudioDeviceInfo.TYPE_BLUETOOTH_A2DP)

        assertEquals(speakerRoute, matchRouteForDevice(listOf(speakerRoute, routeA), speaker))
        assertEquals(routeA, matchRouteForDevice(listOf(routeA, routeB), budsA))
        assertNull(matchRouteForDevice(listOf(routeA, duplicateRoute), budsA))

        assertEquals(budsB, matchAudioDeviceForRoute(listOf(budsA, budsB), routeB))
        assertNull(matchAudioDeviceForRoute(listOf(budsA, duplicateBuds), routeA))
        assertNull(matchAudioDeviceForRoute(listOf(speaker), routeA))
    }

    @Test
    fun streamingEngineCanonicalizesLegacyDaTunesAndPreservesExplicitChoices() {
        assertEquals(StreamingEngine.BITCHORD, StreamingEngine.fromStorage(null))
        assertEquals(StreamingEngine.BITCHORD, StreamingEngine.fromStorage("unknown"))
        assertEquals(StreamingEngine.BITCHORD, StreamingEngine.fromStorage("DA_TUNES"))
        assertEquals(StreamingEngine.BITCHORD, StreamingEngine.DA_TUNES.canonical())
        assertEquals(StreamingEngine.RIPLAY, StreamingEngine.fromStorage("RIPLAY"))
        assertEquals(StreamingEngine.OBSIDIAN, StreamingEngine.fromStorage("obsidian"))
    }

    @Test
    fun bluetoothPermissionPromptIsSkippedForSpeakerAndLegacySdk() {
        assertFalse(
            shouldRequestBluetoothConnectForDevice(
                sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
                targetType = AudioDeviceInfo.TYPE_BUILTIN_SPEAKER,
                hasConnectPermission = false
            )
        )
        assertFalse(
            shouldRequestBluetoothConnectForDevice(
                sdkInt = Build.VERSION_CODES.R,
                targetType = AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                hasConnectPermission = false
            )
        )
        assertTrue(
            shouldRequestBluetoothConnectForDevice(
                sdkInt = Build.VERSION_CODES.S,
                targetType = AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                hasConnectPermission = false
            )
        )
        assertFalse(
            shouldRequestBluetoothConnectForDevice(
                sdkInt = Build.VERSION_CODES.S,
                targetType = AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                hasConnectPermission = true
            )
        )
    }
}
