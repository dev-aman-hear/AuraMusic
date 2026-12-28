package com.aman.auramusic.ui.applemusic

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aman.auramusic.online.player.DeviceEqState
import com.aman.auramusic.online.player.EqOutput
import com.aman.auramusic.ui.theme.engine.ThemeTokens

@Composable
internal fun DeviceEqCard(state: DeviceEqState, tokens: ThemeTokens, create: (EqOutput) -> Unit, remove: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<String?>(null) }
    val output = state.output
    val assigned = state.prefix.isNotEmpty()
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(if (assigned) "Device EQ" else "Default EQ", color = tokens.accent, style = MaterialTheme.typography.labelLarge)
        Text(output?.label ?: "No recognized output", color = tokens.primaryText, fontWeight = FontWeight.SemiBold)
        val help = when {
            output == null -> "Using the default EQ. Start playback to detect the output. Some older Android devices cannot report the active route during VLC playback."
            assigned -> "Changes below apply to this output. Aura switches back automatically when you reconnect."
            !state.canCreate() -> "Remove a saved profile to add another."
            else -> "Create a separate copy of the default EQ for this output. Other devices keep their settings."
        }
        Text(help, color = tokens.secondaryText, style = MaterialTheme.typography.bodySmall)
        if (output?.shared == true) Text(if (output.label == "Wired headphones") "All analog wired headphones share this profile." else "Android identifies this output by name. Devices with the same name share a profile.", color = tokens.secondaryText, style = MaterialTheme.typography.bodySmall)
        if (output != null && state.canCreate()) {
            FilledTonalButton(onClick = { create(output) }) { Text("Create device profile") }
        }
        if (state.saved.isNotEmpty()) {
            TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Hide profiles" else "Manage profiles (${state.saved.size})") }
            if (expanded) state.saved.forEach { (id, label) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (id == output?.key) "$label · Active" else label, color = tokens.primaryText, modifier = Modifier.weight(1f))
                    TextButton(onClick = { deleting = id }) { Text("Remove") }
                }
            }
        }
    }
    deleting?.let { id ->
        val label = state.saved[id] ?: return@let
        AlertDialog(onDismissRequest = { deleting = null }, title = { Text("Remove device profile?") },
            text = { Text("$label will use the default EQ. Its separate settings will be deleted.") },
            confirmButton = { TextButton(onClick = { remove(id); deleting = null }) { Text("Remove") } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } })
    }
}
