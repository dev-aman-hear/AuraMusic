package com.aman.auramusic.ui.applemusic

import android.content.ContentResolver
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aman.auramusic.online.player.AudioProSettings
import com.aman.auramusic.online.player.ProBand
import com.aman.auramusic.online.player.audioPro
import com.aman.auramusic.online.player.decodeAudioPro
import com.aman.auramusic.online.player.encodeAudioPro
import com.aman.auramusic.online.player.playbackOptions
import com.aman.auramusic.online.player.saveAudioPro
import com.aman.auramusic.ui.theme.engine.ThemeTokens
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

@Composable
internal fun AudioProCard(tokens: ThemeTokens) {
    val context = LocalContext.current
    val prefs = remember(context) { context.playbackOptions() }
    var settings by remember(prefs) { mutableStateOf(prefs.audioPro()) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable { mutableIntStateOf(0) }
    var revision by remember { mutableIntStateOf(0) }

    fun update(change: (AudioProSettings) -> AudioProSettings) {
        val next = change(prefs.audioPro())
        prefs.saveAudioPro(next)
        settings = next
    }
    fun replace(next: AudioProSettings) {
        revision++
        selected = 0
        update { next }
    }

    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Audio Pro", color = tokens.primaryText, fontWeight = FontWeight.SemiBold)
                Text("Global · 5 bands, tone & stereo", color = tokens.secondaryText, fontSize = 13.sp)
            }
            ProSwitch("Audio Pro", settings.enabled, tokens) { enabled -> update { it.copy(enabled = enabled) } }
        }
        Text("Works alongside EQ on supported ExoPlayer and VLC PCM audio, not iframe playback. Follows the active lossless EQ bypass.",
            color = tokens.secondaryText, fontSize = 13.sp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = { expanded = !expanded }) {
                Text(if (expanded) "Hide controls" else "Edit sound", color = tokens.accent)
            }
            if (expanded) TextButton(onClick = { replace(AudioProSettings()) }) { Text("Reset", color = tokens.secondaryText) }
        }
        if (expanded) key(revision) {
            val generation = revision
            fun commit(change: (AudioProSettings) -> AudioProSettings) {
                if (revision == generation) update(change)
            }
            ProHeading("Parametric EQ", tokens)
            Row(Modifier.fillMaxWidth().selectableGroup().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                settings.bands.forEachIndexed { index, band ->
                    val active = selected == index
                    Box(Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(14.dp))
                        .background(if (active) tokens.accent else tokens.chipUnselectedBackground)
                        .selectable(selected = active, role = Role.RadioButton) { selected = index }
                        .semantics { contentDescription = "Band ${index + 1}, ${band.hz} Hz" },
                        contentAlignment = Alignment.Center) {
                        Text("${index + 1}", color = if (active) tokens.onAccent else tokens.chipUnselectedText)
                    }
                }
            }
            key(selected) {
                val index = selected
                val band = settings.bands[index]
                fun edit(change: (ProBand) -> ProBand) {
                    if (selected == index) commit { current ->
                        val bands = current.bands.toMutableList()
                        bands[index] = change(bands[index])
                        current.copy(bands = bands)
                    }
                }
                ProSlider("Frequency", log10(band.hz / 20f), 0f..3f, tokens, { "${frequency(it)} Hz" }) { value ->
                    edit { it.copy(hz = frequency(value)) }
                }
                ProLevel("Gain", band.gain, tokens) { value -> edit { it.copy(gain = value) } }
                ProSlider("Q · bandwidth", band.q, 0.3f..10f, tokens, { qValue(it).toString() }) { value ->
                    edit { it.copy(q = qValue(value)) }
                }
            }
            ProHeading("Tone", tokens)
            ProLevel("Bass · 120 Hz shelf", settings.bass, tokens) { value -> commit { it.copy(bass = value) } }
            ProLevel("Treble · 6 kHz shelf", settings.treble, tokens) { value -> commit { it.copy(treble = value) } }
            ProHeading("Stereo", tokens)
            Text("These controls use the decoded stereo channels. VLC may expand mono to stereo.", Modifier.padding(bottom = 10.dp),
                color = tokens.secondaryText, fontSize = 13.sp)
            ProLevel("Left", settings.left, tokens, 100) { value -> commit { it.copy(left = value) } }
            ProLevel("Right", settings.right, tokens, 100) { value -> commit { it.copy(right = value) } }
            ProLevel("Width", settings.width, tokens, 160) { value -> commit { it.copy(width = value) } }
            ProLevel("Crossfeed · 700 Hz", settings.crossfeed, tokens, 50) { value -> commit { it.copy(crossfeed = value) } }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Linked peak limiter · 98%", Modifier.weight(1f), color = tokens.primaryText)
                ProSwitch("Linked peak limiter", settings.protect, tokens) { value -> commit { it.copy(protect = value) } }
            }
            HorizontalDivider(color = tokens.divider)
        }
        ProDocuments(expanded, tokens, { prefs.audioPro() }, ::replace)
    }
}

private fun frequency(value: Float) = (20f * 10f.pow(value)).roundToInt().coerceIn(20, 20000)
private fun qValue(value: Float) = (value * 10).roundToInt() / 10f
private fun db(value: Int) = if (value > 0) "+$value dB" else "$value dB"

@Composable
private fun ProHeading(title: String, tokens: ThemeTokens) {
    HorizontalDivider(color = tokens.divider)
    Text(title, Modifier.padding(vertical = 10.dp), fontWeight = FontWeight.SemiBold, color = tokens.accent)
}

@Composable
private fun ProSwitch(label: String, checked: Boolean, tokens: ThemeTokens, change: (Boolean) -> Unit) {
    Switch(checked, change, modifier = Modifier.semantics { contentDescription = label },
        colors = SwitchDefaults.colors(checkedThumbColor = tokens.onAccent, checkedTrackColor = tokens.accent))
}

@Composable
private fun ProLevel(label: String, value: Int, tokens: ThemeTokens, percentMax: Int? = null, save: (Int) -> Unit) {
    val range = if (percentMax == null) -12f..12f else 0f..percentMax.toFloat()
    ProSlider(label, value.toFloat(), range, tokens, {
        if (percentMax == null) db(it.roundToInt()) else "${it.roundToInt()}%"
    }) { save(it.roundToInt()) }
}

@Composable
private fun ProSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, tokens: ThemeTokens,
    format: (Float) -> String, save: (Float) -> Unit) {
    var draft by remember(value) { mutableStateOf<Float?>(null) }
    val current = draft ?: value
    val display = format(current)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = tokens.primaryText, fontSize = 14.sp)
        Text(display, color = tokens.secondaryText, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
    Slider(value = current, onValueChange = { draft = it }, valueRange = range,
        modifier = Modifier.semantics { contentDescription = label; stateDescription = display },
        onValueChangeFinished = { draft?.let(save); draft = null },
        colors = SliderDefaults.colors(thumbColor = tokens.accent, activeTrackColor = tokens.accent,
            inactiveTrackColor = tokens.divider))
}

private const val MAX_PRO_BYTES = 4096

private fun ContentResolver.readProPreset(uri: Uri): AudioProSettings? {
    require(uri.scheme == ContentResolver.SCHEME_CONTENT)
    return openInputStream(uri)?.use { input ->
        val buffer = ByteArray(MAX_PRO_BYTES + 1)
        var size = 0
        while (size < buffer.size) {
            val count = input.read(buffer, size, buffer.size - size)
            if (count == -1) return@use decodeAudioPro(buffer.decodeToString(0, size, throwOnInvalidSequence = true))
            require(count > 0)
            size += count
        }
        null
    }
}

@Composable
private fun ProDocuments(expanded: Boolean, tokens: ThemeTokens, current: () -> AudioProSettings,
    applyPreset: (AudioProSettings) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var preview by remember { mutableStateOf<AudioProSettings?>(null) }
    var busy by remember { mutableStateOf(false) }
    fun notifyUser(message: String) = Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    fun transfer(uri: Uri?, exporting: Boolean) {
        if (uri == null || busy) return
        busy = true
        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    val resolver = context.contentResolver
                    if (exporting) {
                        require(uri.scheme == ContentResolver.SCHEME_CONTENT)
                        val bytes = encodeAudioPro(current()).encodeToByteArray()
                        require(bytes.size in 1..MAX_PRO_BYTES)
                        checkNotNull(resolver.openOutputStream(uri, "wt")).use { it.write(bytes) }
                        null
                    } else resolver.readProPreset(uri)
                }
                when {
                    exporting -> notifyUser("Audio Pro preset exported")
                    result == null -> notifyUser("Invalid Audio Pro preset or larger than 4 KB")
                    else -> preview = result
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                notifyUser(if (exporting) "Could not write preset" else "Could not read preset")
            } finally {
                busy = false
            }
        }
    }
    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { transfer(it, true) }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { transfer(it, false) }
    if (expanded) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        TextButton(enabled = !busy, onClick = { open.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }) {
            Text("Import", color = tokens.accent)
        }
        TextButton(enabled = !busy, onClick = { create.launch("Aura-Audio-Pro.json") }) { Text("Export", color = tokens.accent) }
    }
    preview?.let { preset ->
        AlertDialog(onDismissRequest = { preview = null },
            containerColor = tokens.dialogBackground,
            titleContentColor = tokens.primaryText,
            textContentColor = tokens.secondaryText,
            title = { Text("Replace Audio Pro settings?") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (preset.enabled) "Turns Audio Pro on globally" else "Turns Audio Pro off globally")
                    preset.bands.forEachIndexed { index, band -> Text("${index + 1}.  ${band.hz} Hz · ${db(band.gain)} · Q ${band.q}") }
                    Text("Bass ${db(preset.bass)} · Treble ${db(preset.treble)}")
                    Text("Left ${preset.left}% · Right ${preset.right}%")
                    Text("Width ${preset.width}% · Crossfeed ${preset.crossfeed}%")
                    Text(if (preset.protect) "Linked limiter on" else "Linked limiter off")
                }
            }, confirmButton = { TextButton(onClick = { applyPreset(preset); preview = null }) { Text("Apply") } },
            dismissButton = { TextButton(onClick = { preview = null }) { Text("Cancel") } })
    }
}
