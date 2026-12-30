package com.aman.auramusic.ui.theme.engine

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

@Composable
internal fun CustomColorBuilder() {
    val store = LocalPaletteStore.current ?: return
    val library = store.library
    val tokens = ThemeProvider.tokens
    val skin = tokens.preset
    val selected = library.selections[skin]
    val active = selected?.let(library.colors::get)
    var expanded by rememberSaveable { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button) { expanded = !expanded }.padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text("Custom colors", fontWeight = FontWeight.SemiBold, color = tokens.primaryText)
            Text(selected ?: "${skin.title} defaults", style = MaterialTheme.typography.bodySmall, color = tokens.secondaryText)
        }
        Swatch(tokens.accent)
        Swatch(tokens.accentSecondary)
        Text(if (expanded) "Close" else "Edit", color = tokens.accent)
    }
    if (!expanded) return

    var accent by rememberSaveable(skin, selected) { mutableIntStateOf(active?.accent ?: tokens.accent.toArgb()) }
    var secondary by rememberSaveable(skin, selected) { mutableIntStateOf(active?.secondary ?: tokens.accentSecondary.toArgb()) }
    var editSecondary by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable(skin, selected) { mutableStateOf("") }
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }
    val draft = CustomPalette(accent, secondary)
    val preview = remember(tokens, draft) { tokens.withPalette(draft) }
    val key = name.trim()
    Column(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().background(preview.surface, RoundedCornerShape(16.dp)).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Text("Now playing", color = preview.accentSecondary, style = MaterialTheme.typography.labelMedium)
                Text(key.ifEmpty { "Color preview" }, color = preview.primaryText, fontWeight = FontWeight.Bold)
            }
            Text("Play", color = preview.onAccent, modifier = Modifier.background(preview.accent, CircleShape).padding(16.dp, 8.dp))
        }
        Text("Colors adapt for contrast in light and dark modes.", style = MaterialTheme.typography.bodySmall, color = tokens.secondaryText)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !editSecondary, onClick = { editSecondary = false },
                label = { Text("Accent") }, leadingIcon = { Swatch(Color(accent)) })
            FilterChip(selected = editSecondary, onClick = { editSecondary = true },
                label = { Text("Secondary") }, leadingIcon = { Swatch(Color(secondary)) })
        }
        val rgb = if (editSecondary) secondary else accent
        val label = if (editSecondary) "Secondary" else "Accent"
        listOf("Red", "Green", "Blue").forEachIndexed { index, channel ->
            val shift = (2 - index) * 8
            val value = (rgb ushr shift) and 255
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(channel, color = tokens.primaryText, modifier = Modifier.weight(1f))
                Slider(
                    value = value.toFloat(), valueRange = 0f..255f,
                    onValueChange = { newValue ->
                        val updated = (rgb and (255 shl shift).inv()) or (newValue.roundToInt() shl shift)
                        if (editSecondary) secondary = updated else accent = updated
                    },
                    modifier = Modifier.weight(3f).semantics {
                        contentDescription = "$label $channel"
                        stateDescription = value.toString()
                    }
                )
                Text(value.toString(), color = tokens.primaryText)
            }
        }
        OutlinedTextField(
            value = name, onValueChange = { name = it.take(32) }, singleLine = true,
            label = { Text("Palette name") }, modifier = Modifier.fillMaxWidth(),
            isError = key.isNotEmpty() && !library.canSave(key)
        )
        if (library.colors.size >= 24 || (key.isNotEmpty() && !library.canSave(key))) {
            Text(if (library.colors.size >= 24) "Delete a palette to save another." else "Choose a different name.", color = tokens.primaryText)
        }
        Button(
            onClick = { store.update(library.save(skin, key, draft)) },
            enabled = library.canSave(key), modifier = Modifier.fillMaxWidth()
        ) { Text("Save and apply to ${skin.title}") }
        TextButton(onClick = {
            val defaults = ThemePaletteFactory.tokensFor(skin, tokens.isDark)
            accent = defaults.accent.toArgb()
            secondary = defaults.accentSecondary.toArgb()
            name = ""
            store.update(library.select(skin, null))
        }) { Text("Reset to ${skin.title} colors") }
        if (library.colors.isNotEmpty()) Text("Saved palettes", fontWeight = FontWeight.SemiBold, color = tokens.primaryText)
        library.colors.forEach { (title, palette) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Swatch(Color(palette.accent))
                Swatch(Color(palette.secondary))
                Text(title, color = tokens.primaryText, modifier = Modifier.weight(1f))
                TextButton(
                    onClick = {
                        accent = palette.accent
                        secondary = palette.secondary
                        name = ""
                        store.update(library.select(skin, title))
                    },
                    modifier = Modifier.semantics { contentDescription = if (selected == title) "$title active" else "Apply $title" }
                ) { Text(if (selected == title) "Active" else "Apply") }
                TextButton(
                    onClick = { deleting = title },
                    modifier = Modifier.semantics { contentDescription = "Delete $title" }
                ) { Text("Delete") }
            }
        }
    }
    deleting?.let { title ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            containerColor = tokens.dialogBackground,
            titleContentColor = tokens.primaryText,
            textContentColor = tokens.secondaryText,
            title = { Text("Delete $title?") },
            text = { Text("Any skin using this palette will return to its default colors.") },
            confirmButton = { TextButton(onClick = {
                store.update(library.delete(title))
                deleting = null
            }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun Swatch(color: Color) {
    Box(Modifier.size(18.dp).background(color, CircleShape))
}
