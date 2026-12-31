package com.aman.auramusic.ui.applemusic

import android.media.AudioDeviceInfo
import android.media.AudioFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.aman.auramusic.online.player.ActiveAudioBackend
import com.aman.auramusic.online.player.OnlinePlaybackManager
import com.aman.auramusic.online.player.SignalPathSnapshot
import com.aman.auramusic.ui.theme.engine.ThemeTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

@Composable
internal fun SignalPathCard(manager: OnlinePlaybackManager?, tokens: ThemeTokens) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val path by produceState<SignalPathSnapshot?>(null, manager, lifecycle) {
        value = null
        if (manager != null) lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (isActive) {
                value = manager.signalPathSnapshot()
                delay(1500)
            }
        }
    }
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Signal path", color = tokens.primaryText, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        val snapshot = path
        if (snapshot?.backend == null) {
            Text("Play a track to inspect its audio path.", color = tokens.secondaryText, fontSize = 13.sp)
        } else {
            val output = snapshot.output
            val format = output?.format
            val engine = when (snapshot.backend) {
                ActiveAudioBackend.EXO -> "Media3"
                ActiveAudioBackend.IFRAME -> "YouTube IFrame"
                else -> if (snapshot.vlcPcm) "VLC · Aura PCM" else "VLC · native output"
            }
            val input = listOfNotNull(snapshot.source, snapshot.sourceRate?.let(::signalRate)).joinToString(" · ")
            SignalRow("Source", input.ifEmpty { "Unknown" }, tokens)
            SignalRow("Player", engine, tokens)
            val pro = when {
                format == null -> "Not observable"
                snapshot.backend == ActiveAudioBackend.EXO &&
                    (format.encoding != AudioFormat.ENCODING_PCM_16BIT || format.channelCount !in 1..2) -> "Unsupported format"
                output.proActive -> "Active"
                else -> "Bypassed"
            }
            SignalRow("Audio Pro", pro, tokens)
            SignalRow("AudioTrack", format?.let { trackDescription(it.sampleRate, it.encoding, it.channelCount) }
                ?: "Format unavailable", tokens)
        }
        val device = snapshot?.device
        if (device != null) {
            val name = when (device.type) {
                AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, AudioDeviceInfo.TYPE_BUILTIN_SPEAKER_SAFE -> "Phone speaker"
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Wired headphones"
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
                AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_BLE_SPEAKER -> "Bluetooth audio"
                AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_ACCESSORY -> "USB audio"
                AudioDeviceInfo.TYPE_HDMI, AudioDeviceInfo.TYPE_HDMI_ARC, AudioDeviceInfo.TYPE_HDMI_EARC -> "HDMI audio"
                else -> "Audio device"
            }
            SignalRow(if (snapshot.output?.device != null) "Routed to" else "System route", name, tokens)
            SignalRow("Advertised", advertisedFormats(device.sampleRates, device.encodings), tokens)
        } else if (snapshot?.backend != null) {
            SignalRow("Output", "Device not reported", tokens)
        }
        Text("AudioTrack shows the app’s negotiated format. Device rates and depths are advertised separately, not proof of bit-perfect playback.",
            color = tokens.secondaryText, fontSize = 12.sp, lineHeight = 16.sp)
    }
}

@Composable
private fun SignalRow(label: String, detail: String, tokens: ThemeTokens) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, Modifier.weight(1f), color = tokens.secondaryText, fontSize = 13.sp)
        Text(detail, Modifier.weight(2f), color = tokens.primaryText, fontSize = 13.sp)
    }
}
