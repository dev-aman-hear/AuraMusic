package com.aman.auramusic.ui.applemusic

import com.aman.auramusic.online.player.EqPreviewState
import com.aman.auramusic.online.player.FLAT_EQ_PREVIEW
import com.aman.auramusic.online.player.resolveEffectiveEq
import com.aman.auramusic.party.isValidLocalPartyHost
import com.aman.auramusic.party.normalizeLocalPartyHost
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class P2FixesTest {

    @Test
    fun outputSelectionNeverChecksAutomaticAndDeviceTogether() {
        val devices = listOf(1, 10)
        assertEquals(null to true, resolveOutputSelection(devices, preferredDeviceId = null, activeDeviceId = 10))
        assertEquals(1 to false, resolveOutputSelection(devices, preferredDeviceId = 1, activeDeviceId = 10))
        assertEquals(null to true, resolveOutputSelection(devices, preferredDeviceId = 999, activeDeviceId = 10))
        assertEquals(1 to false, resolveOutputSelection(listOf(1), preferredDeviceId = null, activeDeviceId = 1))
    }

    @Test
    fun speakerDeviceNameRejectsGenericBluetoothAudioLabels() {
        assertFalse(isSpeakerDeviceName("Bluetooth Audio"))
        assertFalse(isSpeakerDeviceName("Soundcore Life Q30"))
        assertFalse(isSpeakerDeviceName("Sony Music Headset"))
        assertFalse(isSpeakerDeviceName("Boat Waves"))
        assertTrue(isSpeakerDeviceName("JBL PartyBox 110"))
        assertTrue(isSpeakerDeviceName("Living Room Speaker"))
        assertTrue(isSpeakerDeviceName("HomePod mini"))
        assertTrue(isSpeakerDeviceName("Samsung Soundbar"))
        assertTrue(isSpeakerDeviceName("Marshall Acton"))
    }

    @Test
    fun studioResetPredicateGroupsLyricStripGlassWithGlassOnly() {
        assertTrue(shouldResetStudioKey("g.blur", glass = true))
        assertTrue(shouldResetStudioKey("lyricStrip.glass", glass = true))
        assertFalse(shouldResetStudioKey("lyricStrip.glass", glass = false))
        assertFalse(shouldResetStudioKey("g.blur", glass = false))
        assertTrue(shouldResetStudioKey("deck.style", glass = false))
        assertFalse(shouldResetStudioKey("deck.style", glass = true))
        assertFalse(shouldResetStudioKey("grid", glass = false))
        assertFalse(shouldResetStudioKey("library.sort", glass = false))
        assertFalse(shouldResetStudioKey("grid", glass = true))
    }

    @Test
    fun eqPreviewOverridesStoredValuesOnlyWhenEnabledAndClampsRanges() {
        val stored = listOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10)
        val preview = EqPreviewState(listOf(-20, 0, 20, 3, 0, 0, 0, 0, 0, 0), preampDb = -20f)
        assertEquals(
            listOf(-12, 0, 12, 3, 0, 0, 0, 0, 0, 0) to -12f,
            resolveEffectiveEq(useEq = true, preview = preview, storedBands = stored, storedPreampDb = -2f)
        )
        assertEquals(
            stored to -2f,
            resolveEffectiveEq(useEq = true, preview = null, storedBands = stored, storedPreampDb = -2f)
        )
        assertEquals(
            List(10) { 0 } to 0f,
            resolveEffectiveEq(useEq = false, preview = preview, storedBands = stored, storedPreampDb = -2f)
        )
        assertEquals(List(10) { 0 }, FLAT_EQ_PREVIEW.normalizedBands)
        assertEquals(0f, FLAT_EQ_PREVIEW.normalizedPreampDb, 0.0001f)
    }

    @Test
    fun eqPreviewEqualityDeduplicatesNormalizedValues() {
        val a = EqPreviewState(listOf(20, -20, 1, 0, 0, 0, 0, 0, 0, 0), preampDb = 5f)
        val b = EqPreviewState(listOf(12, -12, 1, 0, 0, 0, 0, 0, 0, 0), preampDb = 0f)
        assertEquals(a, b)
        assertEquals(a.hashCode(), b.hashCode())
    }

    @Test
    fun customEqPresetsRoundTripOrbitLayoutLegacyAndSkipMalformedEntries() {
        val layout = OrbitLayout(
            poleAngles = listOf(165f, 15f, 95f, 260f),
            puck = OrbitPosition(-0.42f, 0.65f)
        )
        val shape = OrbitEqMath.shape(layout.puck, layout.poleAngles)
        val orbitPreset = AuraMusicEqPreset(
            name = "Warm;Late=Night",
            bands = shape.bandGains10,
            orbitLayout = layout,
            preampDb = shape.preampDb
        )
        val sliderPreset = AuraMusicEqPreset(
            name = "My Sliders",
            bands = listOf(2, 1, 0, -1, 0, 1, 2, 3, 2, 1)
        )
        val encoded = encodeCustomEqPresets(listOf(orbitPreset, sliderPreset))
        val mixed = "$encoded;Legacy=1,2,3,4,5,6,7,8,9,10;Broken=1,2,3;v2|bad|1,2;BadNum=1,x,3,4,5,6,7,8,9,10"
        val decoded = decodeCustomEqPresets(mixed)

        assertEquals(3, decoded.size)
        assertEquals("Warm;Late=Night", decoded[0].name)
        assertEquals(shape.bandGains10, decoded[0].bands)
        assertEquals(layout, decoded[0].orbitLayout)
        assertEquals(shape.preampDb, decoded[0].preampDb!!, 0.0001f)

        assertEquals("My Sliders", decoded[1].name)
        assertEquals(sliderPreset.bands, decoded[1].bands)
        assertNull(decoded[1].orbitLayout)
        assertNull(decoded[1].preampDb)

        assertEquals("Legacy", decoded[2].name)
        assertEquals(listOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10), decoded[2].bands)
        assertNull(decoded[2].orbitLayout)
    }

    @Test
    fun orbitMathCenterIsFlatAndPresetDecodingRejectsInvalidPreamp() {
        val center = OrbitEqMath.shape(OrbitPosition.Center)
        assertEquals(List(10) { 0 }, center.bandGains10)
        assertEquals(0f, center.preampDb, 0.0001f)

        val validName = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString("Bad".toByteArray(Charsets.UTF_8))
        val malformed = "v2|$validName|0,0,0,0,0,0,0,0,0,0|NaN|"
        assertTrue(decodeCustomEqPresets(malformed).isEmpty())
    }

    @Test
    fun sliderBandDraftClampsAndReusesListWhenUnchanged() {
        val base = List(10) { 0 }
        assertEquals(12, sliderBandDraft(base, 0, y = -20f, height = 100f)[0])
        assertEquals(-12, sliderBandDraft(base, 9, y = 200f, height = 100f)[9])
        assertEquals(base, sliderBandDraft(base, 3, y = 50f, height = 100f))
        assertEquals(base, sliderBandDraft(base, 99, y = 0f, height = 100f))
    }

    @Test
    fun localPartyHostValidationAllowsOnlyLocalIpv4AndLoopback() {
        assertEquals("192.168.1.10", normalizeLocalPartyHost("ws://192.168.1.10:8765/ws"))
        assertEquals("10.0.0.5", normalizeLocalPartyHost("http://10.0.0.5:8080"))
        assertTrue(isValidLocalPartyHost("127.0.0.1"))
        assertTrue(isValidLocalPartyHost("localhost"))
        assertTrue(isValidLocalPartyHost("192.168.43.1"))
        assertTrue(isValidLocalPartyHost("10.20.30.40"))
        assertTrue(isValidLocalPartyHost("172.16.0.5"))
        assertTrue(isValidLocalPartyHost("172.31.255.254"))
        assertTrue(isValidLocalPartyHost("169.254.10.2"))

        assertFalse(isValidLocalPartyHost("8.8.8.8"))
        assertFalse(isValidLocalPartyHost("172.15.0.1"))
        assertFalse(isValidLocalPartyHost("172.32.0.1"))
        assertFalse(isValidLocalPartyHost("192.169.1.1"))
        assertFalse(isValidLocalPartyHost("evil.example.com"))
        assertFalse(isValidLocalPartyHost("192.168.01.10"))
        assertFalse(isValidLocalPartyHost("999.168.1.1"))
        assertFalse(isValidLocalPartyHost(""))
    }
}
