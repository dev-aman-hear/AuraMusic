package com.aman.auramusic.ui.applemusic

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aman.auramusic.online.player.AUTO_EQ_CATALOG
import com.aman.auramusic.online.player.AutoEqCurve
import com.aman.auramusic.online.player.DeviceEqState
import com.aman.auramusic.online.player.EQ_BAND_FREQUENCIES_HZ
import com.aman.auramusic.online.player.autoEqSearchKey
import com.aman.auramusic.ui.theme.engine.ThemeTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

@Composable
internal fun AutoEqCard(device: DeviceEqState, current: AutoEqCurve?, enabled: Boolean, tokens: ThemeTokens,
    select: (AutoEqCurve?) -> Unit) {
    var choosing by remember { mutableStateOf(false) }
    val label = device.output?.label
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("AutoEQ · Headphone correction", color = tokens.primaryText, fontWeight = FontWeight.SemiBold)
        if (device.prefix.isEmpty() || label == null) {
            Text("Create a device profile above to choose a correction for your headphones.", color = tokens.secondaryText)
            return@Column
        }
        if (current != null) {
            Text(current.model, color = tokens.accent, fontWeight = FontWeight.Medium)
            Text("${current.source} · ${current.preamp} dB preamp", color = tokens.secondaryText)
            if (!enabled) Text("Turn on AutoEQ below to hear this correction.", color = tokens.secondaryText)
        } else {
            Text("Match the exact headphone model and listening mode. Your manual settings stay saved.", color = tokens.secondaryText)
        }
        FilledTonalButton(onClick = { choosing = true }) { Text(if (current == null) "Find headphones" else "Change model") }
        if (current != null) TextButton(onClick = { select(null) }) { Text("Use manual EQ") }
        if (choosing) AutoEqPicker(label, enabled, { choosing = false }) {
            select(it)
            choosing = false
        }
    }
}

private data class CatalogRow(val model: String, val source: String, val line: String) {
    val search = autoEqSearchKey(model)
}

@Composable
private fun AutoEqPicker(output: String, enabled: Boolean, close: () -> Unit, select: (AutoEqCurve) -> Unit) {
    val assets = LocalContext.current.assets
    var catalog by remember { mutableStateOf<List<CatalogRow>?>(null) }
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<AutoEqCurve?>(null) }
    val list = rememberLazyListState()
    LaunchedEffect(assets) {
        catalog = withContext(Dispatchers.IO) {
            try {
                assets.open(AUTO_EQ_CATALOG).bufferedReader().useLines { lines ->
                    lines.mapNotNull { line ->
                        val model = line.substringBefore('\t')
                        val source = line.substringAfter('\t').substringBefore('\t')
                        if (model.isBlank() || source.isBlank()) null else CatalogRow(model, source, line)
                    }.toList()
                }
            } catch (_: IOException) { emptyList() }
        }
    }
    val results = remember(query, catalog) {
        val key = autoEqSearchKey(query)
        if (key.isEmpty()) catalog.orEmpty() else catalog.orEmpty().filter { it.search.contains(key) }
    }
    LaunchedEffect(query) { list.scrollToItem(0) }
    val choice = selected
    AlertDialog(onDismissRequest = close, title = { Text(if (choice == null) "Find headphones" else "Confirm correction") },
        text = {
            if (choice == null) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = query, onValueChange = { query = it.take(90) }, singleLine = true,
                        label = { Text("Brand or model") }, modifier = Modifier.fillMaxWidth())
                    Text(when {
                        catalog == null -> "Loading offline catalog…"
                        catalog.isNullOrEmpty() -> "Could not open the AutoEq catalog."
                        results.isEmpty() -> "No matching profile. Try a shorter model name."
                        else -> "${results.size} profiles · AutoEq by Jaakko Pasanen"
                    }, style = MaterialTheme.typography.bodySmall)
                    LazyColumn(Modifier.heightIn(max = 360.dp), state = list) {
                        items(results, key = { it.model }) { row ->
                            Column(Modifier.fillMaxWidth().clickable { selected = AutoEqCurve.parse(row.line) }.padding(vertical = 12.dp)) {
                                Text(row.model, fontWeight = FontWeight.Medium)
                                Text(row.source, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            } else Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(choice.model, fontWeight = FontWeight.Bold)
                Text("For $output · Measured by ${choice.source}")
                Text("10-band approximation · ${choice.preamp} dB preamp")
                choice.bands.forEachIndexed { index, gain ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${EQ_BAND_FREQUENCIES_HZ[index]} Hz")
                        Text("${if (gain > 0) "+" else ""}$gain dB")
                    }
                }
                Text(if (enabled) "Replaces manual EQ on this output until you switch back." else "Saved for this output. Turn on AutoEQ to hear it.")
            }
        },
        confirmButton = { if (choice != null) Button(onClick = { select(choice) }) { Text(if (enabled) "Apply" else "Save") } },
        dismissButton = { TextButton(onClick = { if (choice != null) selected = null else close() }) { Text(if (choice == null) "Cancel" else "Back") } })
}
