// Adapted from Exhale's Android player for Aura Music's Apple theme.
package com.aman.auramusic.ui.applemusic

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import kotlin.math.roundToInt

@Composable
internal fun ExhaleQueue(
    songs: List<AppleMusicTrackUi>, current: Int, shuffle: Boolean, repeat: Boolean, one: Boolean,
    toggleShuffle: () -> Unit, toggleRepeat: () -> Unit, select: (Int) -> Unit,
    move: (Int, Int) -> Unit, clear: () -> Unit, reading: (Boolean) -> Unit
) {
    val muted = Color.White.copy(alpha = .65f)
    val list = rememberLazyListState()
    var history by remember { mutableStateOf(false) }
    val start = if (history) 0 else current + 1
    val end = if (history) current.coerceAtLeast(0) else songs.size
    val latestMove by rememberUpdatedState(move)
    LaunchedEffect(current, history) { list.scrollToItem(0) }
    LaunchedEffect(list.isScrollInProgress) {
        if (list.isScrollInProgress) reading(list.lastScrolledForward)
    }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 30.dp), state = list,
        contentPadding = PaddingValues(bottom = 28.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(shuffle, repeat || one, history).forEachIndexed { i, active ->
                    val shape = RoundedCornerShape(if (i == 0) 16.dp else 3.dp, if (i == 2) 16.dp else 3.dp,
                        if (i == 2) 16.dp else 3.dp, if (i == 0) 16.dp else 3.dp)
                    Box(Modifier.weight(1f).height(48.dp).clip(shape)
                        .background(Color.White.copy(alpha = if (active) .88f else .16f))
                        .clickable { when (i) { 0 -> toggleShuffle(); 1 -> toggleRepeat(); else -> history = !history } },
                        contentAlignment = Alignment.Center) {
                        Icon(when (i) {
                            0 -> Icons.Rounded.Shuffle
                            1 -> if (one) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat
                            else -> Icons.Rounded.History
                        }, listOf("Shuffle", "Repeat", "History")[i], tint = if (active) Color.Black else Color.White)
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (history) "History" else "Playing Next", color = Color.White, fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold, letterSpacing = (-.43).sp)
                    Text(if (end <= start) "No songs" else if (end - start == 1) "1 song" else "${end - start} songs",
                        color = muted, fontSize = 17.sp, lineHeight = 22.sp)
                }
                if (!history && current >= 0 && songs.size > 1) {
                    Text("Clear", Modifier.clickable(onClick = clear).padding(12.dp), fontSize = 17.sp, color = muted)
                }
            }
        }
        items((end - start).coerceAtLeast(0)) { offset ->
            val index = start + offset
            val song = songs[index]
            var dy by remember(index, song) { mutableFloatStateOf(0f) }
            Row(Modifier.fillMaxWidth().height(64.dp).zIndex(if (dy == 0f) 0f else 1f)
                .offset { IntOffset(0, dy.roundToInt()) }.clip(RoundedCornerShape(8.dp))
                .background(if (dy == 0f) Color.Transparent else Color(0xff353539))
                .clickable { select(index) }, verticalAlignment = Alignment.CenterVertically) {
                EmptyArtworkPlaceholder(Modifier.size(48.dp), song.artworkUrl, 8.dp, 22.dp)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(song.title, fontSize = 17.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(song.artist, fontSize = 14.sp, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Icon(Icons.Rounded.DragHandle, "Reorder song", Modifier.size(44.dp)
                    .pointerInput(index, song, start, end) {
                        val row = 64.dp.toPx()
                        detectVerticalDragGestures(onDragCancel = { dy = 0f }, onDragEnd = {
                            val target = (index + (dy / row).roundToInt()).coerceIn(start, end - 1)
                            dy = 0f
                            if (target != index) latestMove(index, target)
                        }) { change, delta ->
                            change.consume()
                            dy = (dy + delta).coerceIn((start - index) * row, (end - 1 - index) * row)
                        }
                    }.padding(10.dp), tint = muted)
            }
        }
    }
}
