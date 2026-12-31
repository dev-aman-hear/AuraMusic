package com.aman.auramusic.online.player

import android.content.SharedPreferences
import android.media.AudioDeviceInfo
import org.junit.Assert.*
import org.junit.Test
import java.lang.reflect.Proxy

class DeviceEqTest {
    private val bluetooth = AudioDeviceCandidate(7, "Studio buds", "AA:BB:CC:DD:EE:01", AudioDeviceInfo.TYPE_BLUETOOTH_A2DP)
    private val speaker = AudioDeviceCandidate(4, "Phone", "", AudioDeviceInfo.TYPE_BUILTIN_SPEAKER)
    private val buds = requireNotNull(bluetooth.eqOutput())
    private val phone = requireNotNull(speaker.eqOutput())

    @Test fun bluetoothIdentitySurvivesReconnectAndRename() {
        val reconnected = bluetooth.copy(id = 88, name = "Renamed", address = bluetooth.address.lowercase())
        assertEquals(buds.key, reconnected.eqOutput()?.key)
        assertNotEquals(buds.key, bluetooth.copy(address = "AA:BB:CC:DD:EE:02").eqOutput()?.key)
        assertFalse(buds.shared)
        assertFalse(buds.toString().contains(bluetooth.address))
    }

    @Test fun anonymousBluetoothAndUsbFallbackToName() {
        val masked = bluetooth.copy(address = "02:00:00:00:00:00")
        val empty = masked.copy(id = 2, name = " studio BUDS ", address = "")
        assertTrue(masked.eqOutput()!!.shared)
        assertEquals(masked.eqOutput()?.key, empty.eqOutput()?.key)
        assertNotEquals(masked.eqOutput()?.key, masked.copy(name = "Portable speaker").eqOutput()?.key)
        val usb = empty.copy(type = AudioDeviceInfo.TYPE_USB_HEADSET)
        assertNotEquals(masked.eqOutput()?.key, usb.eqOutput()?.key)
        assertEquals(usb.eqOutput()?.key, usb.copy(address = "card=3;device=0").eqOutput()?.key)
    }

    @Test fun wiredAndSpeakerUseStableSeparateProfiles() {
        val wired = speaker.copy(type = AudioDeviceInfo.TYPE_WIRED_HEADPHONES).eqOutput()!!
        val headset = bluetooth.copy(type = AudioDeviceInfo.TYPE_WIRED_HEADSET).eqOutput()!!
        assertEquals(wired, headset)
        assertTrue(wired.shared)
        assertNotEquals(phone.key, wired.key)
        assertNull(speaker.copy(type = AudioDeviceInfo.TYPE_UNKNOWN).eqOutput())
    }

    @Test fun staleEditorsCannotTargetAnotherDefaultOrDeletedProfile() {
        val original = DeviceEqState(buds)
        assertFalse(original.sameTarget(DeviceEqState(phone)))
        assertFalse(original.sameTarget(null))
        val assigned = original.copy(saved = mapOf(buds.key to buds.label))
        assertFalse(assigned.sameTarget(original))
        assertTrue(assigned.sameTarget(assigned.copy(output = buds.copy(label = "Renamed"))))
    }

    @Test fun labelsNeverIncludeHardwareAddresses() {
        val output = bluetooth.copy(name = "Studio AA:BB:CC:DD:EE:01", address = "").eqOutput()!!
        assertEquals("Bluetooth · Studio", output.label)
        assertEquals("Bluetooth", bluetooth.copy(name = "AA-BB-CC-DD-EE-01").eqOutput()?.label)
    }

    @Test fun routeFallbackAndLimit() {
        val state = DeviceEqState(buds, mapOf(buds.key to buds.label))
        assertEquals(eqPrefix(buds.key), state.prefix)
        assertFalse(state.canCreate())
        assertEquals("", state.copy(output = null).prefix)
        assertEquals("", state.copy(output = phone).prefix)
        assertTrue(state.copy(output = phone).canCreate())
        assertFalse(state.copy(output = phone, saved = (1..24).associate { it.toString() to "test" }).canCreate())
    }

    @Test fun copyEditSwitchAndDeletePreserveDefaultsAndOtherOutput() {
        val prefs = preferences()
        prefs.edit().putBoolean("equalizer", true).putBoolean("eq_bypass_lossless", true)
            .putString("eq_view_mode", "orbit").putFloat("eq_preamp_orbit", -4f)
            .putString("eq_bands", "1,2,3,4,5,6,7,8,9,10").putString("eq_profile_sliders", "curve")
            .putString("orbit_layout", "layout").putInt("eq_circle_points", 5)
            .putString("eq_custom_presets", "shared").putBoolean("normalize", true).apply()
        fun select(output: EqOutput) = DeviceEqState(output, prefs.deviceProfiles())
        prefs.createDeviceProfile(select(buds))
        val key = select(buds).prefix
        assertNotEquals("", key)
        assertEquals(loadEqBands(prefs), loadEqBands(prefs, key))
        assertTrue(prefs.useEq(false, key))
        assertFalse(prefs.useEq(true, key))
        assertEquals(-4f, prefs.eqPreamp(key), 0f)
        assertEquals("layout", prefs.getString(key + "orbit_layout", null))
        assertEquals(5, prefs.getInt(key + "eq_circle_points", 0))
        assertEquals("curve", prefs.getString(key + "eq_profile_sliders", null))
        assertFalse(prefs.contains(key + "normalize"))
        assertFalse(prefs.contains(key + "eq_custom_presets"))
        prefs.edit().putBoolean(key + "equalizer", false).putString(key + "eq_bands", "0,0,0,0,0,0,0,0,0,0").apply()
        prefs.createDeviceProfile(select(phone))
        assertTrue(prefs.useEq(false, select(phone).prefix))
        assertFalse(prefs.useEq(false, select(buds).prefix))
        assertNotEquals(loadEqBands(prefs, key), loadEqBands(prefs))
        prefs.removeDeviceProfile(buds.key)
        assertFalse(prefs.all.keys.any { it.startsWith(key) })
        assertEquals("", select(buds).prefix)
        assertEquals(mapOf(phone.key to phone.label), prefs.deviceProfiles())
        assertEquals("shared", prefs.getString("eq_custom_presets", null))
        assertTrue(prefs.useEq(false))
    }

    @Test fun legacyBandsCopiedAndMalformedIdsIgnored() {
        val prefs = preferences()
        prefs.edit().putInt("bass", 5).putInt("treble", -3).putStringSet(EQ_DEVICES, setOf("bogus", "")).apply()
        assertTrue(prefs.deviceProfiles().isEmpty())
        prefs.createDeviceProfile(DeviceEqState(phone))
        assertEquals(loadEqBands(prefs), loadEqBands(prefs, eqPrefix(phone.key)))
        assertEquals(5, loadEqBands(prefs, eqPrefix(phone.key)).first())
    }

    @Test fun correctionOverridesOnlyAssignedOutputAndPreservesManualEq() {
        val prefs = preferences()
        prefs.edit().putBoolean("equalizer", true).putBoolean("eq_bypass_lossless", true)
            .putString("eq_bands", "1,2,3,4,5,6,7,8,9,10").apply()
        prefs.createDeviceProfile(DeviceEqState(buds))
        val key = eqPrefix(buds.key)
        val manual = prefs.outputEq(key, false, null)
        val curve = AutoEqCurve("Example", "Source", -3, List(10) { 2 })
        prefs.edit().putString(key + AUTO_EQ_KEY, curve.encode()).apply()
        assertEquals(curve.bands to -3f, prefs.outputEq(key, false, FLAT_EQ_PREVIEW))
        assertEquals(manual, prefs.outputEq("", false, null))
        assertEquals(List(10) { 0 } to 0f, prefs.outputEq(key, true, null))
        prefs.edit().putBoolean(key + "equalizer", false).apply()
        assertEquals(List(10) { 0 } to 0f, prefs.outputEq(key, false, null))
        prefs.edit().putBoolean(key + "equalizer", true).remove(key + AUTO_EQ_KEY).apply()
        assertEquals(manual, prefs.outputEq(key, false, null))
        prefs.edit().putString(key + AUTO_EQ_KEY, "broken").apply()
        assertEquals(manual, prefs.outputEq(key, false, null))
        prefs.removeDeviceProfile(buds.key)
        assertFalse(prefs.contains(key + AUTO_EQ_KEY))
    }

    private fun preferences(): SharedPreferences {
        val values = mutableMapOf<String, Any>()
        val loader = javaClass.classLoader
        val editor = Proxy.newProxyInstance(loader, arrayOf(SharedPreferences.Editor::class.java)) { self, method, args ->
            when (method.name) {
                "apply" -> null
                "remove" -> { values.remove(args!![0] as String); self }
                else -> {
                    check(method.name.startsWith("put"))
                    val key = args!![0] as String
                    val value = args[1]
                    if (value == null) values.remove(key) else values[key] = value
                    self
                }
            }
        }
        return Proxy.newProxyInstance(loader, arrayOf(SharedPreferences::class.java)) { _, method, args ->
            when (method.name) {
                "edit" -> editor
                "getAll" -> values.toMap()
                "contains" -> values.containsKey(args!![0] as String)
                else -> { check(method.name.startsWith("get")); values[args!![0] as String] ?: args[1] }
            }
        } as SharedPreferences
    }
}
