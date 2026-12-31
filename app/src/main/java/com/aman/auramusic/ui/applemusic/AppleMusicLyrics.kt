// Third-party adaptation; see NOTICE and LICENSE.
package com.aman.auramusic.ui.applemusic

import androidx.compose.animation.core.*
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.*
import com.aman.auramusic.online.lyrics.model.SongLyrics
import kotlin.math.abs
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.input.nestedscroll.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.animation.*

private val lyricInk = floatArrayOf(1f, .74f, .6f, .48f, .4f, .34f)
private val lyricBlur = floatArrayOf(0f, 1f, 1f, 1.7f, 2.4f)
private val lyricEase = CubicBezierEasing(.41f, 0f, .12f, .99f)

@Composable
internal fun AppleMusicLyrics(
    lyrics: SongLyrics?, duration: Long, position: Long, playing: Boolean, size: String, blur: Boolean, loading: Boolean,
    seek: (Long) -> Unit, reading: (Boolean) -> Unit, title: String, artist: String,
    offsetMs: Long = 0L
) {
    val studio = LocalPlayerStudio.current
    val fontStyle = resolveLyricFont(studio)
    val motion = resolveLyricMotion(studio)
    val wordSweepEnabled = resolveLyricWordSweep(studio)
    val sourceLines = remember(lyrics, duration) {
        val source = lyrics?.appleLines(duration).orEmpty().filter { it.text.isNotBlank() }
        buildList {
            var end = 0L
            for (raw in source) {
                val line = if (lyrics?.isSynced == true) raw.withPlaybackWords() else raw
                if (lyrics?.isSynced == true && line.startMs - end >= 5000L) {
                    add(LyricLine(end, line.startMs, "", isInstrumental = true))
                }
                add(line)
                end = maxOf(end, line.words.lastOrNull()?.endMs?.takeIf { it > line.startMs } ?: line.endMs)
            }
        }
    }
    val split = LocalPlayerStudio.current.flag("lyrics.duet", true)
    val context = androidx.compose.ui.platform.LocalContext.current.applicationContext
    val offline = remember(context, title, artist) { AppleMusicLibraryStore.loadLocalOnlyMode(context) }
    val placements by produceState<Map<Long, LyricVocalRole>>(emptyMap(), sourceLines, split, offline, title, artist) {
        value = emptyMap()
        if (split && lyrics?.isSynced == true && sourceLines.none { it.role != LyricVocalRole.MAIN }) {
            value = VocalTiming.resolve(context, title, artist, duration,
                sourceLines.filterNot { it.isInstrumental }.map { it.startMs }, offline)
        }
    }
    val lines = remember(sourceLines, placements) {
        if (placements.isEmpty()) sourceLines else sourceLines.map { line ->
            placements[line.startMs]?.let { line.copy(role = it) } ?: line
        }
    }
    if (lines.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (loading) CircularProgressIndicator(color = Color.White)
            else Text("No lyrics available", color = Color.White.copy(alpha = .75f))
        }
        return
    }
    val synced = lyrics?.isSynced == true && lyrics.lines.isNotEmpty()
    val adjustedPosition = com.aman.auramusic.online.player.LyricsOffsets.effectivePositionMs(position, offsetMs)
    val clock = rememberLyricClock(adjustedPosition, playing && synced && rememberIsForeground(), lyrics)
    val focus by remember(lines, synced, clock) {
        derivedStateOf { if (synced) lyricFocus(lines, clock.longValue) else -1 }
    }
    val list = rememberLazyListState()
    val updateControls by rememberUpdatedState(reading)
    val threshold = with(LocalDensity.current) { 20.dp.toPx() }
    val scroll = remember(threshold) {
        object : NestedScrollConnection {
            var travel = 0f
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || available.y == 0f) return Offset.Zero
                if (travel * available.y < 0) travel = 0f
                travel += available.y
                if (abs(travel) >= threshold) {
                    updateControls(travel < 0)
                    travel = 0f
                }
                return Offset.Zero
            }
        }
    }
    val resetTravel = Modifier.pointerInput(scroll) {
        awaitEachGesture {
            awaitFirstDown(false, PointerEventPass.Initial)
            scroll.travel = 0f
        }
    }
    val anchor = focus.coerceAtLeast(0)
    val dragged by list.interactionSource.collectIsDraggedAsState()
    var manual by remember(lyrics) { mutableStateOf(false) }
    LaunchedEffect(dragged, synced) {
        if (dragged && synced) manual = true
    }
    // A deliberate scroll stays put until the listener asks to follow playback again.
    LaunchedEffect(lyrics, anchor, manual, synced) {
        if (synced && !manual) {
            if (abs(list.firstVisibleItemIndex - anchor) > 8) list.scrollToItem(anchor)
            else list.animateScrollToItem(anchor)
        }
    }
    val duet = split && remember(lines) { lines.any { it.role == LyricVocalRole.DUET_RIGHT } }
    val font = when (size.lowercase()) { "small" -> 24; "large" -> 38; else -> if (synced) 34 else 30 }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val h = maxHeight
        LazyColumn(Modifier.fillMaxSize().nestedScroll(scroll).then(resetTravel), state = list, contentPadding = PaddingValues(
                top = h * (if (synced) .22f else .08f), bottom = h * (if (synced) .7f else .15f))) {
            itemsIndexed(lines) { index, line ->
                val active = focus >= 0 && line.startMs == lines[focus].startMs
                if (line.isInstrumental) {
                    Canvas(Modifier.fillMaxWidth().padding(horizontal = 30.dp).height(48.dp)) {
                        val fraction = if (active) ((clock.longValue - line.startMs).toFloat() / (line.endMs - line.startMs)).coerceIn(0f, 1f) else 0f
                        repeat(3) { dot ->
                            val lit = (fraction * 3f - dot).coerceIn(0f, 1f)
                            drawCircle(Color.White.copy(alpha = if (active) .32f + .68f * lit else .18f),
                                (4f + 1.5f * lit).dp.toPx(),
                                androidx.compose.ui.geometry.Offset((6 + dot * 18).dp.toPx(), this.size.height / 2))
                        }
                    }
                    return@itemsIndexed
                }
                val right = duet && line.role == LyricVocalRole.DUET_RIGHT
                val shared = split && (line.role == LyricVocalRole.SHARED || line.role == LyricVocalRole.BACKGROUND)
                val clear = manual || !synced || focus < 0
                val distance = abs(index - focus)
                val radius by animateFloatAsState(
                    if (clear || active || !blur || !motion.allowBlur) 0f else lyricBlur[distance.coerceAtMost(lyricBlur.lastIndex)],
                    tween(motion.focusMs, easing = lyricEase), label = "lyric-blur")
                val opacity by animateFloatAsState(when {
                    !synced -> .95f
                    active -> 1f
                    clear -> .8f
                    else -> lyricInk[distance.coerceAtMost(lyricInk.lastIndex)]
                }, tween(motion.focusMs, easing = lyricEase), label = "lyric-ink")
                val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                val pressed by interaction.collectIsPressedAsState()
                val scale by animateFloatAsState(when {
                    !motion.allowScale -> 1f
                    pressed -> .96f
                    active -> 1f
                    else -> .98f
                }, tween(if (pressed) 120 else motion.focusMs, easing = lyricEase), label = "lyric-focus")
                var layout by remember(line.text, fontStyle) { mutableStateOf<TextLayoutResult?>(null) }
                Text(line.text, Modifier.fillMaxWidth().clickable(interactionSource = interaction, indication = null, enabled = synced) {
                    manual = false
                    reading(false)
                    seek((line.startMs + offsetMs).coerceAtLeast(0L))
                }.padding(start = if (right) 74.dp else 30.dp, end = if (duet && !right && !shared) 74.dp else 30.dp,
                    top = 10.dp, bottom = 10.dp)
                    .then(if (radius > 0f) Modifier.blur(radius.dp, BlurredEdgeTreatment.Unbounded) else Modifier)
                    .graphicsLayer {
                    val viewport = list.layoutInfo
                    val item = viewport.visibleItemsInfo.firstOrNull { it.index == index }
                    val fade = if (item == null || active) 1f else {
                        val visible = minOf(item.offset + item.size - viewport.viewportStartOffset,
                            viewport.viewportEndOffset - item.offset)
                        (visible / item.size.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                    }
                    alpha = opacity * fade
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin(if (shared) .5f else if (right) 1f else 0f, .5f)
                }.then(if (active && !manual && wordSweepEnabled) Modifier.wordSweep(line, layout, clock) else Modifier),
                    textAlign = when {
                        shared -> androidx.compose.ui.text.style.TextAlign.Center
                        right -> androidx.compose.ui.text.style.TextAlign.Right
                        duet -> androidx.compose.ui.text.style.TextAlign.Left
                        else -> androidx.compose.ui.text.style.TextAlign.Start
                    },
                    onTextLayout = { layout = it }, fontFamily = fontStyle.fontFamily(), fontSize = font.sp, lineHeight = (font * (if (synced) 41f / 34 else 38f / 30)).sp,
                    fontWeight = FontWeight.ExtraBold, color = Color.White)
            }
        }
        androidx.compose.animation.AnimatedVisibility(
            visible = manual && synced && !dragged,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp),
            enter = androidx.compose.animation.fadeIn(tween(140)) + scaleIn(initialScale = .7f) + slideInVertically { it / 2 },
            exit = androidx.compose.animation.fadeOut(tween(100)) + scaleOut(targetScale = .8f) + slideOutVertically { it / 2 }
        ) {
            Surface(
                onClick = { manual = false },
                shape = androidx.compose.foundation.shape.CircleShape,
                color = Color.Black.copy(alpha = .42f),
                contentColor = Color.White,
                shadowElevation = 5.dp
            ) {
                Row(Modifier.playerGlass(androidx.compose.foundation.shape.CircleShape).height(44.dp).padding(start = 15.dp, end = 19.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val above by remember(list, anchor) { derivedStateOf { anchor < list.firstVisibleItemIndex } }
                    val turn by animateFloatAsState(if (above) 180f else 0f, label = "follow-direction")
                    Icon(Icons.Rounded.ArrowDownward, null, Modifier.size(15.dp).rotate(turn))
                    Text("Auto-scroll", fontSize = 15.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}
