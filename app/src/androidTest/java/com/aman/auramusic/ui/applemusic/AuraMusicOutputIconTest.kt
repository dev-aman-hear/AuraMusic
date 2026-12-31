package com.aman.auramusic.ui.applemusic

import android.media.AudioDeviceInfo
import android.media.AudioManager
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AuraMusicOutputIconTest {
    @Test fun builtInSpeakerOnDevice() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val outputs = context.getSystemService(AudioManager::class.java)
            .getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val speakers = outputs.filter { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
        assertTrue("Device must expose a built-in speaker", speakers.isNotEmpty())
        speakers.forEach {
            assertEquals(Icons.Rounded.PhoneAndroid, auraMusicOutputIcon(it.productName.toString(), it.type))
        }
    }

    @Test fun genericBluetoothUsesHeadphones() {
        assertEquals(Icons.Rounded.Headphones, auraMusicOutputIcon("Bluetooth Audio", AudioDeviceInfo.TYPE_BLUETOOTH_A2DP))
        assertEquals(Icons.Rounded.Headphones, auraMusicOutputIcon("Bluetooth Audio", AudioDeviceInfo.TYPE_BLE_HEADSET))
    }

    @Test fun brandedBudsTakePriorityOverHeadphoneBrands() {
        for (label in listOf("Nothing Ear (2)", "CMF Buds Pro", "boAt Airdopes", "Galaxy Buds2 Pro", "AirPods Pro")) {
            assertEquals(label, Icons.Rounded.Earbuds, auraMusicOutputIcon(label, AudioDeviceInfo.TYPE_BLUETOOTH_A2DP))
        }
    }

    @Test fun speakerTypeOverridesGenericLabel() {
        assertEquals(Icons.Rounded.Speaker, auraMusicOutputIcon("Bluetooth Audio", AudioDeviceInfo.TYPE_BLE_SPEAKER))
        assertEquals(Icons.Rounded.Speaker, auraMusicOutputIcon("Living Room Speaker", AudioDeviceInfo.TYPE_BLUETOOTH_A2DP))
    }

    @Test fun carAndUsbAndHdmi() {
        assertEquals(Icons.Rounded.DirectionsCar, auraMusicOutputIcon("Android Auto", AudioDeviceInfo.TYPE_BLUETOOTH_A2DP))
        assertEquals(Icons.Rounded.Headphones, auraMusicOutputIcon("USB Audio", AudioDeviceInfo.TYPE_USB_HEADSET))
        assertEquals(Icons.Rounded.Tv, auraMusicOutputIcon("HDMI Output", AudioDeviceInfo.TYPE_HDMI))
    }
}
