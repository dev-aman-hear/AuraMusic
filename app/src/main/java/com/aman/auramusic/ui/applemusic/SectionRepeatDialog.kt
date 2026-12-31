package com.aman.auramusic.ui.applemusic

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.aman.auramusic.online.model.OnlineSong
import com.aman.auramusic.online.model.PlaybackState
import com.aman.auramusic.online.player.LoopRange
import com.aman.auramusic.online.player.OnlinePlaybackManager

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SectionRepeatDialog(song: OnlineSong, ticks: State<PlaybackState>, manager: OnlinePlaybackManager,
    active: LoopRange?, close: () -> Unit) {
    val state = ticks.value
    val maxEnd = state.durationMs - LoopRange.END_MARGIN
    val available = maxEnd >= LoopRange.MIN_LENGTH
    val position = state.currentPositionMs.coerceAtLeast(0L)
    var draft by remember(active, available) {
        val start = position.coerceAtMost((maxEnd - LoopRange.MIN_LENGTH).coerceAtLeast(0L))
        mutableStateOf(active ?: LoopRange(start, minOf(start + 15_000L, maxEnd)))
    }
    var failed by remember { mutableStateOf(false) }
    fun time(ms: Long) = PlaybackState.formatTimeMs(ms) + "." + ms % 1000 / 100
    AlertDialog(onDismissRequest = close, title = { Text("A–B repeat") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(song.title, maxLines = 2, style = MaterialTheme.typography.titleMedium)
            if (available) {
                Text("Playing position: ${time(position)}")
                Text("A  ${time(draft.start)}     B  ${time(draft.end)}", color = MaterialTheme.colorScheme.primary)
                RangeSlider(value = draft.start.coerceIn(0L, maxEnd).toFloat()..draft.end.coerceIn(0L, maxEnd).toFloat(),
                    valueRange = 0f..maxEnd.toFloat(), onValueChange = {
                        draft = LoopRange(it.start.toLong(), it.endInclusive.toLong())
                    })
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(modifier = Modifier.weight(1f), enabled = position <= maxEnd - LoopRange.MIN_LENGTH,
                        onClick = { draft = LoopRange(position, draft.end.coerceIn(position + LoopRange.MIN_LENGTH, maxEnd)) }) { Text("Set A here") }
                    OutlinedButton(modifier = Modifier.weight(1f), enabled = position in (draft.start + LoopRange.MIN_LENGTH)..maxEnd,
                        onClick = { draft = draft.copy(end = position) }) { Text("Set B here") }
                }
                Text("Choose at least 2 seconds. The last 1.5 seconds are reserved for track changes. Seeking outside the loop ends it.", style = MaterialTheme.typography.bodySmall)
                if (failed) Text("Start playback and wait for the track to load, then try again.", color = MaterialTheme.colorScheme.error)
            } else Text(if (state.durationMs <= 0L) "Waiting for track duration." else "This track is too short to loop.")
            if (active != null) TextButton(onClick = { manager.clearSectionRepeat(); close() }) { Text("Stop repeating") }
        }
    }, confirmButton = {
        Button(enabled = draft.valid(state.durationMs) && !state.isBuffering, onClick = {
            if (manager.startSectionRepeat(song, draft)) close() else failed = true
        }) { Text(if (active == null) "Start loop" else "Apply loop") }
    }, dismissButton = { TextButton(onClick = close) { Text("Cancel") } })
}
