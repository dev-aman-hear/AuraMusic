package com.aman.auramusic.ui.applemusic

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aman.auramusic.ui.theme.engine.ThemeTokens
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

internal val CircularEqPointCounts = listOf(5, 7, 10)

internal fun circularEqBandIndices(pointCount: Int): List<Int> = when (pointCount) {
    5 -> listOf(0, 2, 5, 7, 9)
    7 -> listOf(0, 1, 3, 5, 7, 8, 9)
    else -> (0 until 10).toList()
}

internal fun applyCircularEqPoint(
    currentBands: List<Int>,
    bandIndices: List<Int>,
    pointIdx: Int,
    valueDb: Int
): List<Int> {
    val updated = currentBands.toMutableList()
    val clamped = valueDb.coerceIn(-12, 12)
    val targetBand = bandIndices[pointIdx]
    updated[targetBand] = clamped
    if (pointIdx > 0) {
        val prevBand = bandIndices[pointIdx - 1]
        val span = targetBand - prevBand
        if (span > 1) {
            val prevVal = updated[prevBand]
            for (i in 1 until span) {
                val t = i.toFloat() / span
                updated[prevBand + i] = (prevVal + (clamped - prevVal) * t).roundToInt().coerceIn(-12, 12)
            }
        }
    }
    if (pointIdx < bandIndices.lastIndex) {
        val nextBand = bandIndices[pointIdx + 1]
        val span = nextBand - targetBand
        if (span > 1) {
            val nextVal = updated[nextBand]
            for (i in 1 until span) {
                val t = i.toFloat() / span
                updated[targetBand + i] = (clamped + (nextVal - clamped) * t).roundToInt().coerceIn(-12, 12)
            }
        }
    }
    return updated
}

@Composable
internal fun CircularEqControl(
    bands: List<Int>,
    labels: List<String>,
    pointCount: Int,
    enabled: Boolean,
    tokens: ThemeTokens,
    onPointChange: (pointIdx: Int, valueDb: Int) -> Unit,
    onCommit: () -> Unit,
    onCancel: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val indices = remember(pointCount) { circularEqBandIndices(pointCount) }
    val count = indices.size
    val angles = remember(count) {
        DoubleArray(count) { i -> -PI / 2.0 + (2.0 * PI * i) / count }
    }
    val textMeasurer = rememberTextMeasurer()
    val haptics = LocalHapticFeedback.current
    var activeAxis by remember { mutableIntStateOf(-1) }
    var lastHapticDb by remember { mutableIntStateOf(Int.MIN_VALUE) }
    val latestPointChange by rememberUpdatedState(onPointChange)
    val latestCommit by rememberUpdatedState(onCommit)
    val latestCancel by rememberUpdatedState(onCancel)
    val latestEnabled by rememberUpdatedState(enabled)

    val labelStyle = remember(tokens.secondaryText) {
        TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Medium, color = tokens.secondaryText)
    }
    val activeLabelStyle = remember(tokens.accent) {
        TextStyle(fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = tokens.accent)
    }
    val valueStyle = remember(tokens.primaryText) {
        TextStyle(fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = tokens.primaryText)
    }
    val centerFreqStyle = remember(tokens.primaryText) {
        TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = tokens.primaryText)
    }
    val centerSubStyle = remember(tokens.accent) {
        TextStyle(fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = tokens.accent)
    }
    val centerIdleStyle = remember(tokens.secondaryText) {
        TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Medium, color = tokens.secondaryText)
    }

    fun valueForPosition(pos: Offset, w: Float, h: Float, axisIdx: Int): Int {
        val cx = w / 2f
        val cy = h / 2f
        val dialR = minOf(w, h) * 0.375f
        val baseR = dialR * 0.56f
        val maxOffset = dialR * 0.36f
        val angle = angles[axisIdx]
        val dot = (pos.x - cx) * cos(angle).toFloat() + (pos.y - cy) * sin(angle).toFloat()
        return (((dot - baseR) / maxOffset) * 12f).roundToInt().coerceIn(-12, 12)
    }

    fun nearestAxis(pos: Offset, w: Float, h: Float): Int {
        val cx = w / 2f
        val cy = h / 2f
        val dialR = minOf(w, h) * 0.375f
        val dist = hypot((pos.x - cx).toDouble(), (pos.y - cy).toDouble())
        if (dist > dialR * 1.18f || dist < dialR * 0.14f) return -1
        val touchAngle = atan2((pos.y - cy).toDouble(), (pos.x - cx).toDouble())
        var bestIdx = 0
        var bestDiff = Double.MAX_VALUE
        for (i in 0 until count) {
            val diff = abs(atan2(sin(touchAngle - angles[i]), cos(touchAngle - angles[i])))
            if (diff < bestDiff) {
                bestDiff = diff
                bestIdx = i
            }
        }
        return bestIdx
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 340.dp)
            .aspectRatio(1f)
            .pointerInput(count, enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val axis = nearestAxis(down.position, size.width.toFloat(), size.height.toFloat())
                    if (axis < 0) return@awaitEachGesture
                    down.consume()
                    activeAxis = axis
                    val initialDb = valueForPosition(down.position, size.width.toFloat(), size.height.toFloat(), axis)
                    lastHapticDb = initialDb
                    latestPointChange(axis, initialDb)
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    var cancelled = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null) {
                            cancelled = true
                            break
                        }
                        if (!change.pressed) {
                            if (change.isConsumed) cancelled = true else change.consume()
                            break
                        }
                        change.consume()
                        if (!latestEnabled) {
                            cancelled = true
                            break
                        }
                        val nextDb = valueForPosition(change.position, size.width.toFloat(), size.height.toFloat(), axis)
                        if (nextDb != lastHapticDb) {
                            lastHapticDb = nextDb
                            latestPointChange(axis, nextDb)
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    }
                    activeAxis = -1
                    lastHapticDb = Int.MIN_VALUE
                    if (cancelled) latestCancel() else latestCommit()
                }
            }
    ) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val dialR = minOf(size.width, size.height) * 0.375f
        val baseR = dialR * 0.56f
        val maxOffset = dialR * 0.36f
        val labelR = dialR + 22.dp.toPx()
        val dim = if (enabled) 1f else 0.42f
        val activeAccent = tokens.accent.copy(alpha = dim)

        drawCircle(
            color = tokens.divider.copy(alpha = 0.22f),
            radius = dialR,
            center = Offset(cx, cy)
        )
        drawCircle(
            color = tokens.divider.copy(alpha = 0.65f),
            radius = dialR,
            center = Offset(cx, cy),
            style = Stroke(width = 1.dp.toPx())
        )
        drawCircle(
            color = tokens.secondaryText.copy(alpha = 0.22f),
            radius = baseR,
            center = Offset(cx, cy),
            style = Stroke(
                width = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
            )
        )

        val sectorAngle = 2.0 * PI / count
        val axisValues = IntArray(count) { i -> bands.getOrElse(indices[i]) { 0 }.coerceIn(-12, 12) }

        for (i in 0 until count) {
            val cosA = cos(angles[i]).toFloat()
            val sinA = sin(angles[i]).toFloat()
            val innerStart = baseR - maxOffset
            val outerEnd = baseR + maxOffset
            drawLine(
                color = if (activeAxis == i) activeAccent.copy(alpha = 0.55f) else tokens.secondaryText.copy(alpha = 0.14f),
                start = Offset(cx + innerStart * cosA, cy + innerStart * sinA),
                end = Offset(cx + outerEnd * cosA, cy + outerEnd * sinA),
                strokeWidth = if (activeAxis == i) 1.5.dp.toPx() else 0.8.dp.toPx()
            )
            for (step in 0..6) {
                val t = step / 6f
                val dr = innerStart + (outerEnd - innerStart) * t
                val isCenter = step == 3
                drawCircle(
                    color = tokens.secondaryText.copy(alpha = if (isCenter) 0.45f else 0.24f),
                    radius = if (isCenter) 2.dp.toPx() else 1.25.dp.toPx(),
                    center = Offset(cx + dr * cosA, cy + dr * sinA)
                )
            }
        }

        val segments = 120
        val wavePath = Path()
        for (s in 0..segments) {
            val segAngle = (s.toDouble() / segments) * 2.0 * PI - PI / 2.0
            var deltaR = 0f
            for (i in 0 until count) {
                val wrap = atan2(sin(segAngle - angles[i]), cos(segAngle - angles[i]))
                if (abs(wrap) < sectorAngle) {
                    val weight = ((1.0 + cos(wrap * count / 2.0)) * 0.5).toFloat()
                    deltaR += (axisValues[i] / 12f) * maxOffset * weight
                }
            }
            val r = (baseR + deltaR).coerceIn(baseR - maxOffset, baseR + maxOffset)
            val px = cx + r * cos(segAngle).toFloat()
            val py = cy + r * sin(segAngle).toFloat()
            if (s == 0) wavePath.moveTo(px, py) else wavePath.lineTo(px, py)
        }
        wavePath.close()

        drawPath(
            path = wavePath,
            brush = Brush.radialGradient(
                0f to activeAccent.copy(alpha = 0.06f),
                0.7f to activeAccent.copy(alpha = 0.20f),
                1f to activeAccent.copy(alpha = 0.34f),
                center = Offset(cx, cy),
                radius = dialR
            )
        )
        drawPath(
            path = wavePath,
            color = activeAccent.copy(alpha = 0.82f),
            style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
        )

        val hubR = (baseR - maxOffset) * 0.88f
        drawCircle(
            color = tokens.cardBackground,
            radius = hubR,
            center = Offset(cx, cy)
        )
        drawCircle(
            color = if (activeAxis >= 0) activeAccent.copy(alpha = 0.55f) else tokens.divider.copy(alpha = 0.5f),
            radius = hubR,
            center = Offset(cx, cy),
            style = Stroke(width = 1.dp.toPx())
        )

        if (activeAxis in 0 until count) {
            val db = axisValues[activeAxis]
            val freqLabel = labels.getOrElse(indices[activeAxis]) { "" }
            val signed = if (db > 0) "+$db dB" else "$db dB"
            val freqLayout = textMeasurer.measure(freqLabel, centerFreqStyle)
            val dbLayout = textMeasurer.measure(signed, centerSubStyle)
            drawText(freqLayout, topLeft = Offset(cx - freqLayout.size.width / 2f, cy - freqLayout.size.height + 1.dp.toPx()))
            drawText(dbLayout, topLeft = Offset(cx - dbLayout.size.width / 2f, cy + 1.dp.toPx()))
        } else {
            val idleLayout = textMeasurer.measure("${count}pt EQ", centerIdleStyle)
            drawText(idleLayout, topLeft = Offset(cx - idleLayout.size.width / 2f, cy - idleLayout.size.height / 2f))
        }

        for (i in 0 until count) {
            val cosA = cos(angles[i]).toFloat()
            val sinA = sin(angles[i]).toFloat()
            val r = baseR + (axisValues[i] / 12f) * maxOffset
            val pt = Offset(cx + r * cosA, cy + r * sinA)
            val isActive = activeAxis == i
            drawCircle(
                color = activeAccent.copy(alpha = if (isActive) 0.28f else 0.14f),
                radius = if (isActive) 15.dp.toPx() else 10.dp.toPx(),
                center = pt
            )
            drawCircle(
                color = if (isActive) activeAccent else Color.White.copy(alpha = dim),
                radius = if (isActive) 8.dp.toPx() else 5.8.dp.toPx(),
                center = pt
            )
            drawCircle(
                color = if (isActive) Color.White else activeAccent,
                radius = if (isActive) 3.4.dp.toPx() else 3.2.dp.toPx(),
                center = pt
            )

            val db = axisValues[i]
            val signed = if (db > 0) "+$db" else "$db"
            val freqText = labels.getOrElse(indices[i]) { "" }
            val freqLayout = textMeasurer.measure(freqText, if (isActive) activeLabelStyle else labelStyle)
            val valLayout = textMeasurer.measure(signed, valueStyle)
            val lx = cx + labelR * cosA
            val ly = cy + labelR * sinA
            drawText(
                freqLayout,
                topLeft = Offset(lx - freqLayout.size.width / 2f, ly - freqLayout.size.height + 1.dp.toPx())
            )
            drawText(
                valLayout,
                topLeft = Offset(lx - valLayout.size.width / 2f, ly)
            )
        }
    }
}
