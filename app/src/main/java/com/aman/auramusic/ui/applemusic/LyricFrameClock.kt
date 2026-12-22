package com.aman.auramusic.ui.applemusic

import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.TextLayoutResult
import kotlin.math.abs

// Advance between Media3 samples, settling small clock errors without replaying a seek.
internal class LyricFrameClock(private var position: Double) {
    private var sinceSample = 0.0
    private var correction = 0.0
    fun sample(ms: Long) {
        sinceSample = 0.0
        val delta = ms - position
        if (abs(delta) > 220) {
            position = ms.toDouble()
            correction = 0.0
        } else correction = delta
    }
    fun frame(elapsedMs: Double): Long {
        val dt = elapsedMs.coerceIn(0.0, (360.0 - sinceSample).coerceAtLeast(0.0))
        val adjustment = (correction * dt / 110.0).coerceIn(-dt * .35, dt * .35)
        correction -= adjustment
        sinceSample += dt
        position += dt + adjustment
        return position.toLong()
    }
}

@Composable
internal fun rememberLyricClock(position: Long, running: Boolean, track: Any?): LongState {
    val time = remember(track) { mutableLongStateOf(position) }
    val sample by rememberUpdatedState(position)
    LaunchedEffect(track, running) {
        if (!running) {
            snapshotFlow { sample }.collect { time.longValue = it }
            return@LaunchedEffect
        }
        var lastSample = sample
        val clock = LyricFrameClock(lastSample.toDouble())
        time.longValue = lastSample
        var last = withFrameNanos { it }
        while (true) {
            withFrameNanos { frame ->
                val elapsed = (frame - last) / 1_000_000.0
                last = frame
                val latest = sample
                val projected = clock.frame(elapsed)
                if (latest != lastSample) {
                    lastSample = latest
                    clock.sample(latest)
                    time.longValue = clock.frame(0.0)
                } else time.longValue = projected
            }
        }
    }
    return time
}

internal fun lyricFocus(lines: List<LyricLine>, position: Long): Int {
    var low = 0
    var high = lines.size
    while (low < high) {
        val mid = (low + high) ushr 1
        if (lines[mid].startMs <= position) low = mid + 1 else high = mid
    }
    if (low == 0) return -1
    var index = low - 1
    while (index > 0 && lines[index-1].startMs == lines[index].startMs) index--
    return index
}

private data class Sweep(val start: Long, val end: Long, val left: Float, val right: Float,
    val top: Float, val bottom: Float, val rtl: Boolean)

// Text shaping and word bounds change only when the line or its layout changes.
internal fun Modifier.wordSweep(line: LyricLine, layout: TextLayoutResult?, clock: LongState): Modifier {
    if (layout == null || layout.layoutInput.text.text != line.text || line.words.isEmpty()) return this
    return graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithCache {
        val runs = mutableListOf<Sweep>()
        var from = 0
        for (word in line.words) {
            val token = word.text.trim()
            if (token.isEmpty()) continue
            val first = line.text.indexOf(token, from, ignoreCase = true)
            if (first < 0) continue
            from = first + token.length
            var start = first
            val duration = (word.endMs - word.startMs).coerceAtLeast(1)
            while (start < from) {
                val row = layout.getLineForOffset(start)
                val end = minOf(from, layout.getLineEnd(row)).coerceAtLeast(start + 1)
                val head = layout.getBoundingBox(start)
                val tail = layout.getBoundingBox(end - 1)
                runs.add(Sweep(word.startMs + duration * (start-first) / token.length,
                    word.startMs + duration * (end-first) / token.length,
                    minOf(head.left, tail.left), maxOf(head.right, tail.right),
                    layout.getLineTop(row), layout.getLineBottom(row),
                    layout.getBidiRunDirection(start) == androidx.compose.ui.text.style.ResolvedTextDirection.Rtl))
                start = end
            }
        }
        val dim = Color.Black.copy(alpha = .45f)
        onDrawWithContent {
            drawContent()
            val now = clock.longValue
            for (run in runs) {
                val width = run.right - run.left
                if (now >= run.end || width <= 0f) continue
                val origin = Offset(run.left, run.top)
                val bounds = Size(width, run.bottom - run.top)
                if (now < run.start) {
                    drawRect(dim, origin, bounds, blendMode = BlendMode.DstIn)
                } else {
                    val fraction = (now - run.start).toFloat() / (run.end - run.start).coerceAtLeast(1)
                    val feather = minOf(width * .25f, 14f * density)
                    val advance = (width + 2 * feather) * fraction - feather
                    val x = if (run.rtl) run.right - advance else run.left + advance
                    val direction = if (run.rtl) -feather else feather
                    drawRect(Brush.horizontalGradient(listOf(Color.Black, dim), x - direction, x + direction),
                        origin, bounds, blendMode = BlendMode.DstIn)
                }
            }
        }
    }
}
