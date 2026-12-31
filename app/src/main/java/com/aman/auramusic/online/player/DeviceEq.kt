package com.aman.auramusic.online.player

import android.content.SharedPreferences
import android.media.AudioDeviceInfo
import java.security.MessageDigest
import java.util.Locale

internal const val EQ_DEVICES = "eq_devices_v1"
internal const val EQ_DEVICE_LIMIT = 24
internal data class EqOutput(val key: String, val label: String, val shared: Boolean)

private val hardwareAddress = Regex("(?i)(?:[0-9a-f]{2}[:-]){5}[0-9a-f]{2}|\\b[0-9a-f]{12}\\b")

internal fun AudioDeviceCandidate.eqOutput(): EqOutput? {
    val family = when (type) {
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, AudioDeviceInfo.TYPE_BUILTIN_SPEAKER_SAFE -> "Phone speaker"
        AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "Wired headphones"
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLE_HEADSET,
        AudioDeviceInfo.TYPE_BLE_SPEAKER, AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "Bluetooth"
        AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_ACCESSORY -> "USB audio"
        else -> return null
    }
    val fixed = family == "Phone speaker" || family == "Wired headphones"
    val product = name.replace(hardwareAddress, "").trim().take(80)
    val identifier = address.trim().lowercase(Locale.ROOT).takeIf {
        family == "Bluetooth" && it !in setOf("", "00:00:00:00:00:00", "02:00:00:00:00:00", "ff:ff:ff:ff:ff:ff")
    }
    val identity = when {
        fixed -> family
        identifier != null -> "$family:address:$identifier"
        else -> "$family:name:${product.lowercase(Locale.ROOT)}"
    }
    val digest = MessageDigest.getInstance("SHA-256").digest(identity.toByteArray())
    val key = digest.take(16).joinToString("") { (it.toInt() and 255).toString(16).padStart(2, '0') }
    val label = if (fixed || product.isBlank() || product.equals(address, true)) family else "$family · $product"
    return EqOutput(key, label, !fixed && identifier == null || family == "Wired headphones")
}

internal data class DeviceEqState(val output: EqOutput? = null, val saved: Map<String, String> = emptyMap()) {
    val prefix = output?.key?.takeIf { it in saved }?.let(::eqPrefix).orEmpty()
    fun sameTarget(other: DeviceEqState?) = other != null && other.output?.key == output?.key && other.prefix == prefix
    fun canCreate() = output != null && prefix.isEmpty() && saved.size < EQ_DEVICE_LIMIT
}

internal fun eqPrefix(id: String) = "device_eq_${id}_"
private val eqDeviceId = Regex("[a-f0-9]{32}")
internal fun SharedPreferences.deviceProfiles(): Map<String, String> =
    getStringSet(EQ_DEVICES, null).orEmpty().asSequence().filter { eqDeviceId.matches(it) }
        .take(EQ_DEVICE_LIMIT).associateWith { getString(eqPrefix(it) + "label", null) ?: "Audio output" }

internal fun SharedPreferences.createDeviceProfile(state: DeviceEqState) {
    val output = state.output ?: return
    if (!state.canCreate()) return
    val prefix = eqPrefix(output.key)
    val edit = edit().putStringSet(EQ_DEVICES, state.saved.keys + output.key)
        .putString(prefix + "label", output.label)
        .putBoolean(prefix + "equalizer", getBoolean("equalizer", false))
        .putBoolean(prefix + "eq_bypass_lossless", getBoolean("eq_bypass_lossless", false))
        .putString(prefix + "eq_view_mode", eqMode(this))
        .putString(prefix + "eq_bands", loadEqBands(this).joinToString(","))
        .putString(prefix + "orbit_layout", getString("orbit_layout", null))
        .putInt(prefix + "eq_circle_points", getInt("eq_circle_points", 7))
    for (mode in listOf("sliders", "circular", "orbit")) {
        edit.putString(prefix + "eq_profile_" + mode, getString("eq_profile_" + mode, null))
            .putFloat(prefix + "eq_preamp_" + mode, getFloat("eq_preamp_" + mode, 0f))
    }
    edit.apply()
}

internal fun SharedPreferences.removeDeviceProfile(id: String) {
    val ids = deviceProfiles().keys
    if (id !in ids) return
    val edit = edit().putStringSet(EQ_DEVICES, ids - id)
    val prefix = eqPrefix(id)
    all.keys.filter { it.startsWith(prefix) }.forEach { edit.remove(it) }
    edit.apply()
}
