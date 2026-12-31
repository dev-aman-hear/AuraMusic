package com.aman.auramusic.ui.applemusic

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.aman.auramusic.data.model.Song
import com.aman.auramusic.ui.theme.engine.ThemeProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun LocalTagEditor(song: Song, onDismiss: () -> Unit, onSaved: () -> Unit) {
    if (!song.canEditTags(LocalPlayerStudio.current.folderSelection)) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }
    key(song.tagIdentity()) { TagDialog(song, onDismiss, onSaved) }
}

@Composable
private fun TagDialog(song: Song, onDismiss: () -> Unit, onSaved: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = ThemeProvider.tokens
    var fields by rememberSaveable { mutableStateOf(HashMap(song.tagFields())) }
    var chosen by remember { mutableStateOf<Bitmap?>(null) }
    var embedded by remember { mutableStateOf<Bitmap?>(null) }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    var resetting by rememberSaveable { mutableStateOf(false) }
    val valid = fields[TagField.TITLE]?.isNotBlank() == true && fields.all { it.key.accepts(it.value) }

    fun perform(failure: String, action: suspend () -> Unit) {
        if (busy) return
        busy = true
        notice = null
        scope.launch {
            try {
                action()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                notice = failure
            } finally {
                busy = false
            }
        }
    }

    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        if (uri != null) perform("Cannot read that image. Choose a picture up to 12 MB.") {
            chosen = pickedCover(context, uri)
            notice = "Custom artwork selected. Save to apply it."
        }
    }
    AlertDialog(
        onDismissRequest = { if (!busy) { if (resetting) resetting = false else onDismiss() } },
        containerColor = colors.cardBackground,
        titleContentColor = colors.primaryText,
        textContentColor = colors.secondaryText,
        title = { Text(if (resetting) "Reset song details?" else "Edit song details") },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (resetting) {
                    Text("Remove all saved edits and custom artwork for this song? Aura will use the original file details again.")
                } else {
                    Text("Only Aura’s library changes. The audio file stays untouched.", style = MaterialTheme.typography.bodySmall)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val preview = Modifier.size(80.dp).clip(RoundedCornerShape(12.dp))
                        val image = chosen
                        if (image != null) Image(image.asImageBitmap(), "Selected artwork", preview, contentScale = ContentScale.Crop)
                        else AsyncImage(song.artworkUri, "Current artwork", preview, contentScale = ContentScale.Crop)
                        Column {
                            TextButton(enabled = !busy, onClick = {
                                try {
                                    picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
                                } catch (_: android.content.ActivityNotFoundException) {
                                    notice = "No photo picker is available."
                                }
                            }) { Text("Choose picture", color = colors.accent) }
                            if (embedded == null) TextButton(enabled = !busy, onClick = {
                                perform("Cannot read embedded artwork. Check the file and audio permission.") {
                                    embedded = embeddedCover(context, song)
                                    if (embedded == null) notice = "This file has no embedded artwork."
                                }
                            }) { Text("Inspect embedded", color = colors.accent) }
                        }
                    }
                    embedded?.let { cover ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(cover.asImageBitmap(), "Embedded artwork", Modifier.size(80.dp), contentScale = ContentScale.Fit)
                            TextButton(enabled = !busy, onClick = {
                                chosen = cover
                                notice = "Embedded artwork selected. Save to apply it."
                            }) { Text("Use embedded", color = colors.accent) }
                        }
                    }
                }
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = colors.accent)
                notice?.let { Text(it, color = colors.primaryText, style = MaterialTheme.typography.bodySmall) }
                if (!resetting) {
                    for (field in TagField.entries) {
                        val value = fields.getValue(field)
                        OutlinedTextField(
                            value = value,
                            onValueChange = { next ->
                                if (field.accepts(next) || next.length < value.length) fields = HashMap(fields).apply { put(field, next) }
                            },
                            modifier = Modifier.fillMaxWidth(), enabled = !busy, singleLine = true,
                            label = { Text(field.label) },
                            isError = !field.accepts(value) || (field == TagField.TITLE && value.isBlank()),
                            keyboardOptions = KeyboardOptions(keyboardType = if (field.numeric) KeyboardType.Number else KeyboardType.Text),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = colors.primaryText, unfocusedTextColor = colors.primaryText,
                                focusedLabelColor = colors.accent, unfocusedLabelColor = colors.secondaryText,
                                cursorColor = colors.accent, focusedBorderColor = colors.accent
                            )
                        )
                    }
                    TextButton(enabled = !busy, onClick = { notice = null; resetting = true }) {
                        Text("Reset to original", color = colors.accent)
                    }
                }
            }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = { if (resetting) resetting = false else onDismiss() }) {
                Text(if (resetting) "Back" else "Cancel", color = colors.secondaryText)
            }
        },
        confirmButton = {
            TextButton(enabled = !busy && (resetting || valid), onClick = {
                perform("Could not save changes. Check available storage and try again.") {
                    saveTagFields(context, song, if (resetting) null else fields.mapValues { it.value.trim() }, chosen)
                    onSaved()
                }
            }) { Text(if (resetting) "Reset" else "Save", color = colors.accent) }
        }
    )
}
