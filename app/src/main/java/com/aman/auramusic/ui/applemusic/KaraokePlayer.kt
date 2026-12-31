package com.aman.auramusic.ui.applemusic

import android.animation.ValueAnimator
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.aman.auramusic.online.lyrics.model.SongLyrics
import com.aman.auramusic.online.model.OnlineSong
import com.aman.auramusic.online.model.PlaybackState
import com.aman.auramusic.online.player.LyricsOffsets
import kotlinx.coroutines.delay

@Composable
internal fun KaraokePlayer(
    song: OnlineSong,
    lyrics: SongLyrics?,
    ticks: State<PlaybackState>,
    playing: Boolean,
    offsetMs: Long,
    onOffsetChange: (Long) -> Unit,
    onTogglePlay: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onOpenCards: () -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    val studio = LocalPlayerStudio.current
    val fontStyle = resolveLyricFont(studio)
    val motion = resolveLyricMotion(studio)
    val sweepEnabled = resolveLyricWordSweep(studio)
    val view = LocalView.current
    var controlsVisible by remember { mutableStateOf(true) }
    var interaction by remember { mutableIntStateOf(0) }
    val timeout = LocalAccessibilityManager.current?.calculateRecommendedTimeoutMillis(
        6000L, containsIcons = true, containsText = true, containsControls = true
    ) ?: 6000L

    DisposableEffect(view, playing) {
        val previousFlag = view.keepScreenOn
        view.keepScreenOn = playing
        onDispose { view.keepScreenOn = previousFlag }
    }

    LaunchedEffect(controlsVisible, playing, interaction, timeout) {
        if (controlsVisible && playing) {
            delay(timeout)
            controlsVisible = false
        } else if (!playing) {
            controlsVisible = true
        }
    }

    DisposableEffect(view) {
        val window = (view.parent as? DialogWindowProvider)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val previousBehavior = controller?.systemBarsBehavior
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
            if (previousBehavior != null) controller.systemBarsBehavior = previousBehavior
        }
    }

    val durationMs = ticks.value.durationMs.coerceAtLeast(song.durationSeconds * 1000L)
    val synced = lyrics?.isSynced == true && lyrics.lines.isNotEmpty()
    val lines = remember(lyrics, durationMs) {
        val source = lyrics?.appleLines(durationMs).orEmpty().filter { it.text.isNotBlank() }
        buildList {
            var end = 0L
            for (raw in source) {
                val line = if (synced) raw.withPlaybackWords() else raw
                if (synced && line.startMs - end >= 5000L) {
                    add(LyricLine(end, line.startMs, "", isInstrumental = true))
                }
                add(line)
                end = maxOf(end, line.words.lastOrNull()?.endMs?.takeIf { it > line.startMs } ?: line.endMs)
            }
        }
    }
    val adjustedPos = LyricsOffsets.effectivePositionMs(ticks.value.currentPositionMs, offsetMs)
    val clock = rememberLyricClock(adjustedPos, playing && synced && rememberIsForeground(), lyrics)
    val focus by remember(lines, synced, clock) {
        derivedStateOf { if (synced) lyricFocus(lines, clock.longValue) else -1 }
    }
    val currentLine = lines.getOrNull(focus)
    val prevLine = if (focus > 0) lines.getOrNull(focus - 1)?.takeUnless { it.isInstrumental } else null
    val nextLine = if (focus >= 0) lines.drop(focus + 1).firstOrNull { !it.isInstrumental } else lines.firstOrNull { !it.isInstrumental }

    val backgroundBrush = remember {
        Brush.verticalGradient(
            listOf(Color(0xFF0A0A12), Color(0xFF1A1024), Color(0xFF08080E))
        )
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundBrush)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                controlsVisible = !controlsVisible
                interaction++
            }
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 16.dp)
    ) {
        Column(
            modifier = Modifier.align(Alignment.Center).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            if (!synced) {
                Text(
                    text = if (lyrics?.isEmpty != false) "No lyrics available for karaoke"
                    else "Synced lyrics required for karaoke",
                    color = Color.White.copy(alpha = 0.85f),
                    fontFamily = fontStyle.fontFamily(),
                    fontSize = 24.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
            } else if (currentLine == null) {
                Text(
                    text = song.title,
                    color = Color.White,
                    fontFamily = fontStyle.fontFamily(),
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = song.artist,
                    color = Color.White.copy(alpha = 0.55f),
                    fontFamily = fontStyle.fontFamily(),
                    fontSize = 18.sp,
                    textAlign = TextAlign.Center
                )
            } else {
                prevLine?.let { line ->
                    Text(
                        text = line.text,
                        color = Color.White.copy(alpha = 0.48f),
                        fontFamily = fontStyle.fontFamily(),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (currentLine.isInstrumental) {
                    Canvas(Modifier.width(96.dp).height(44.dp).semantics { contentDescription = "Instrumental break" }) {
                        val span = (currentLine.endMs - currentLine.startMs).coerceAtLeast(1L)
                        val fraction = ((clock.longValue - currentLine.startMs).toFloat() / span).coerceIn(0f, 1f)
                        repeat(3) { dot ->
                            val lit = (fraction * 3f - dot).coerceIn(0f, 1f)
                            drawCircle(
                                color = Color.White.copy(alpha = 0.28f + 0.72f * lit),
                                radius = (6f + 2.5f * lit).dp.toPx(),
                                center = Offset(size.width * (0.25f + dot * 0.25f), size.height / 2f)
                            )
                        }
                    }
                } else {
                    var layout by remember(currentLine.text, fontStyle) { mutableStateOf<TextLayoutResult?>(null) }
                    Text(
                        text = currentLine.text,
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (sweepEnabled) Modifier.wordSweep(currentLine, layout, clock) else Modifier),
                        color = Color.White,
                        fontFamily = fontStyle.fontFamily(),
                        fontSize = 36.sp,
                        lineHeight = 44.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center,
                        onTextLayout = { layout = it }
                    )
                }
                nextLine?.let { line ->
                    Text(
                        text = line.text,
                        color = Color.White.copy(alpha = 0.45f),
                        fontFamily = fontStyle.fontFamily(),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = controlsVisible,
            modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
            enter = fadeIn(tween(if (ValueAnimator.areAnimatorsEnabled()) motion.focusMs.coerceAtLeast(120) else 0)),
            exit = fadeOut(tween(if (ValueAnimator.areAnimatorsEnabled()) motion.focusMs.coerceAtLeast(120) else 0))
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = onClose, modifier = Modifier.semantics { contentDescription = "Close karaoke mode" }) {
                    Icon(Icons.Rounded.Close, null, tint = Color.White)
                }
                Column(Modifier.weight(1f)) {
                    Text(song.title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(song.artist, color = Color.White.copy(alpha = 0.6f), fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = { interaction++; onOpenCards() }, modifier = Modifier.semantics { contentDescription = "Open Lyrics Studio" }) {
                    Icon(Icons.Rounded.FormatQuote, null, tint = Color.White)
                }
            }
        }

        AnimatedVisibility(
            visible = controlsVisible,
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
            enter = fadeIn(tween(if (ValueAnimator.areAnimatorsEnabled()) motion.focusMs.coerceAtLeast(120) else 0)),
            exit = fadeOut(tween(if (ValueAnimator.areAnimatorsEnabled()) motion.focusMs.coerceAtLeast(120) else 0))
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (synced) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(24.dp))
                            .background(Color.White.copy(alpha = 0.12f))
                            .border(0.5.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(24.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TextButton(onClick = {
                            interaction++
                            onOffsetChange(LyricsOffsets.step(offsetMs, -200L))
                        }) { Text("-0.2s", color = Color.White) }
                        TextButton(onClick = {
                            interaction++
                            onOffsetChange(0L)
                        }) {
                            Text(LyricsOffsets.formatOffset(offsetMs), color = Color.White.copy(alpha = 0.9f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                        TextButton(onClick = {
                            interaction++
                            onOffsetChange(LyricsOffsets.step(offsetMs, 200L))
                        }) { Text("+0.2s", color = Color.White) }
                    }
                }
                Row(
                    modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.12f)).padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { interaction++; onPrevious() }) {
                        Icon(Icons.Rounded.SkipPrevious, "Previous", tint = Color.White, modifier = Modifier.size(30.dp))
                    }
                    IconButton(onClick = { interaction++; onTogglePlay() }) {
                        Icon(
                            if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            if (playing) "Pause" else "Play",
                            tint = Color.White,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                    IconButton(onClick = { interaction++; onNext() }) {
                        Icon(Icons.Rounded.SkipNext, "Next", tint = Color.White, modifier = Modifier.size(30.dp))
                    }
                }
            }
        }
    }
}
