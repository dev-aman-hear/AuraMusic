package com.aman.auramusic.ui.applemusic

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Alignment
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.*
import com.aman.auramusic.online.lyrics.model.SongLyrics

internal data class AppleLyricsSettings(val size: String, val appleBlurEnabled: Boolean, val dynamic: Boolean) {
    val progressiveKaraokeEnabled = true
    val romanizationEnabled = false
    val showOriginalLyrics = true
    val autoScrollEnabled = true
}

// LRC vocal markers carry the same singer distinction as Exhale's v1/v2 agents.
private val singerTag = Regex("""^(?:\[(v[12]|male|female)\]|(v[12]|male|female|m|f)\s*[:：])\s*""", RegexOption.IGNORE_CASE)

internal fun List<LyricLine>.withVocalLanes(): List<LyricLine> {
    var singer = LyricVocalRole.MAIN
    return mapNotNull { line ->
        val marker = singerTag.find(line.text)
        if (marker == null) return@mapNotNull if (singer == LyricVocalRole.MAIN) line else line.copy(role = singer)
        singer = when (marker.groupValues.drop(1).first { it.isNotEmpty() }.lowercase()) {
            "v2", "female", "f" -> LyricVocalRole.DUET_RIGHT
            else -> LyricVocalRole.DUET_LEFT
        }
        val body = line.text.drop(marker.value.length)
        if (body.isBlank()) return@mapNotNull null
        val words = line.words.mapIndexedNotNull { index, word ->
            if (index != 0) word else singerTag.replaceFirst(word.text, "").takeIf { it.isNotBlank() }?.let { word.copy(text = it) }
        }
        line.copy(text = body, role = singer, words = words)
    }
}

internal fun SongLyrics.appleLines(durationMs: Long): List<LyricLine> {
    if (lines.isEmpty()) return plainLyrics.orEmpty().lines().map { LyricLine(0L, 0L, it) }.withVocalLanes()
    return lines.mapIndexed { index, line ->
        val end = line.endMs.takeIf { it > line.startMs } ?: lines.getOrNull(index + 1)?.startMs ?: durationMs
        val prefix = line.singerPrefix?.takeIf { singerTag.matches(it) }.orEmpty()
        LyricLine(line.startMs, end.coerceAtLeast(line.startMs), prefix + line.lineText,
            words = line.words.map { LyricWord(it.startMs, it.endMs, it.text) })
    }.withVocalLanes()
}

@Composable
internal fun AuraAppleLyrics(
    track: AppleMusicTrackUi, lyrics: SongLyrics?, positionMs: Long, durationMs: Long,
    size: String, blur: Boolean, loading: Boolean, dynamic: Boolean,
    seekLine: (Long) -> Unit, seek: (Float) -> Unit, previous: () -> Unit, play: () -> Unit,
    next: () -> Unit, more: () -> Unit, close: () -> Unit
) {
    val lines = remember(lyrics, durationMs) { lyrics?.appleLines(durationMs).orEmpty() }
    val synced = lyrics?.isSynced == true && lyrics.lines.isNotEmpty()
    val current = rememberUpdatedState(positionMs)
    val labels = remember { AppleLyricsLabels("No Lyrics Available", "Loading lyrics…", "Options",
        "Close lyrics", "Translation", "Previous", "Play", "Pause", "Next") }
    AppleMusicLyricsScreen(track, lines, synced, loading, { current.value }, positionMs, 0L, durationMs,
        null, track.isPlaying, track.isBuffering, AppleLyricsSettings(size, blur, dynamic),
        showTranslation = false, translationAvailable = false, showSecondaryVoices = false,
        animations = android.animation.ValueAnimator.areAnimatorsEnabled(),
        heavyBlur = blur, selectionMode = false, isSelected = { false }, labels = labels,
        actions = AppleLyricsActions({ _, line -> if (synced) seekLine(line.startMs) },
            { _, _ -> more() }, seek, previous, play, next, {}, more, close))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppleSeekbar(
    positionMs: Long, durationMs: Long, onSeek: (Float) -> Unit, modifier: Modifier = Modifier,
    qualityLabel: String? = null, quality: () -> Unit = {}
) {
    fun time(ms: Long): String {
        val seconds = ms.coerceAtLeast(0L) / 1000
        return (seconds / 60).toString() + ":" + (seconds % 60).toString().padStart(2, '0')
    }
    var dragging by remember(durationMs) { mutableStateOf<Float?>(null) }
    val progress = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    val shown = dragging?.let { (durationMs * it).toLong() } ?: positionMs
    val color = if (dragging != null) AppleLyricsTokens.primary else AppleLyricsTokens.secondary
    val height by androidx.compose.animation.core.animateDpAsState(if (dragging != null) 11.dp else 7.dp, label = "apple-seek")
    Column(modifier.fillMaxWidth()) {
        Slider(value = dragging ?: progress, onValueChange = { dragging = it },
            onValueChangeFinished = { dragging?.let(onSeek); dragging = null },
            enabled = durationMs > 0, modifier = Modifier.fillMaxWidth().height(36.dp).semantics { contentDescription = "Seek" },
            thumb = { Spacer(Modifier.size(1.dp)) },
            track = { state ->
                Box(Modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(height / 2)).background(AppleLyricsTokens.tertiary)) {
                    Box(Modifier.fillMaxWidth(state.value.coerceIn(0f, 1f)).fillMaxHeight().background(AppleLyricsTokens.primary))
                }
            })
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(time(shown), color = color, fontSize = 12.sp)
            if (qualityLabel != null) Text(qualityLabel, Modifier.clip(RoundedCornerShape(5.dp))
                .background(AppleLyricsTokens.tertiary).clickable(onClick = quality).padding(horizontal = 8.dp, vertical = 2.dp),
                color = AppleLyricsTokens.primary, fontSize = 11.sp, maxLines = 1)
            Text(if (durationMs > 0) "-" + time(durationMs - shown) else "0:00", color = color, fontSize = 12.sp)
        }
    }
}
