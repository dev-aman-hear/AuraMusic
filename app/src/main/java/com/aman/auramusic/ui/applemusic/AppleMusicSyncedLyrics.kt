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

private val singerTag = Regex(
    """(?i)^\s*(?:\[(?:verse\s*\d*:\s*|chorus:\s*|bridge:\s*|singer:\s*)?([^\]]{1,90})\]\s*[:：]?|([^:：]{1,80})\s*[:：])\s*"""
)
private val voiceId = Regex("""v(\d+)""")
private val groupId = Regex("""v\d+(?:\s*[+,&]\s*v\d+)+""")
private val sectionTag = Regex("""(?i)^\s*\[(?:verse\s*\d*|chorus|bridge|singer):""")

internal fun List<LyricLine>.withVocalLanes(artist: String = ""): List<LyricLine> {
    val names = artist.lowercase().split(Regex("""\s*(?:[,;&]|\s+(?:feat\.?|ft\.?|and|x)\s+)\s*"""))
        .map { it.trim() }.filter { it.isNotEmpty() }
    val named = mutableMapOf<String, LyricVocalRole>()
    var singer = LyricVocalRole.MAIN
    return mapNotNull { line ->
        if (line.role != LyricVocalRole.MAIN) return@mapNotNull line
        val marker = singerTag.find(line.text)
        val key = marker?.groupValues?.drop(1)?.firstOrNull { it.isNotBlank() }?.trim()?.lowercase().orEmpty()
        val number = voiceId.matchEntire(key)?.groupValues?.get(1)?.toIntOrNull()
        val role = when {
            key.isBlank() -> null
            key in listOf("both", "all", "together", "group", "duet", "v1000", "m+f", "f+m") ||
                groupId.matches(key) -> LyricVocalRole.SHARED
            key in listOf("bg", "background", "backing") -> LyricVocalRole.BACKGROUND
            number != null -> if (number % 2 == 0) LyricVocalRole.DUET_RIGHT else LyricVocalRole.DUET_LEFT
            key in listOf("m", "male", "singer 1", "voice 1") -> LyricVocalRole.DUET_LEFT
            key in listOf("f", "female", "singer 2", "voice 2") -> LyricVocalRole.DUET_RIGHT
            key in names || key in named || sectionTag.containsMatchIn(line.text) -> named.getOrPut(key) {
                if (named.size % 2 == 0) LyricVocalRole.DUET_LEFT else LyricVocalRole.DUET_RIGHT
            }
            else -> null
        }
        if (marker == null || role == null) return@mapNotNull line.copy(role = singer)
        val body = line.text.drop(marker.value.length)
        if (body.isBlank() || role == LyricVocalRole.DUET_LEFT || role == LyricVocalRole.DUET_RIGHT) singer = role
        if (body.isBlank()) return@mapNotNull null
        // A provider may place a label before the word timestamps or inside them.
        var remove = if (line.words.joinToString(" ") { it.text } == line.text) marker.value.length else 0
        val words = line.words.mapNotNull { word ->
            if (remove == 0) return@mapNotNull word
            val text = word.text.drop(remove)
            remove = (remove - word.text.length - 1).coerceAtLeast(0)
            text.takeIf { it.isNotBlank() }?.let { word.copy(text = it) }
        }
        line.copy(text = body, role = role, words = words)
    }
}

internal fun SongLyrics.appleLines(durationMs: Long): List<LyricLine> {
    if (lines.isEmpty()) return plainLyrics.orEmpty().lines().map { LyricLine(0L, 0L, it) }.withVocalLanes(artistName)
    return lines.mapIndexed { index, line ->
        val end = line.endMs.takeIf { it > line.startMs } ?: lines.getOrNull(index + 1)?.startMs ?: durationMs
        val prefix = line.singerPrefix?.takeIf { singerTag.matches(it) }.orEmpty()
        LyricLine(line.startMs, end.coerceAtLeast(line.startMs), prefix + line.lineText,
            words = line.words.map { LyricWord(it.startMs, it.endMs, it.text) })
    }.withVocalLanes(artistName)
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
