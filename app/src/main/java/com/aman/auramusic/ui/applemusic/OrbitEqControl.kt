package com.aman.auramusic.ui.applemusic

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.FilterCenterFocus
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aman.auramusic.online.player.EQ_BAND_FREQUENCIES_HZ
import com.aman.auramusic.ui.theme.engine.ThemeTokens
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

private const val ORBIT_CENTER_SNAP = 0.06f
private const val ORBIT_POLE_REACH = 0.75f
private const val ORBIT_NUDGE = 0.1f
private const val ORBIT_LABEL_GAP_DEGREES = 24f
private val ORBIT_GRAB_RADIUS = 40.dp
private val ORBIT_FIELD_INSET = 36.dp
private val AuraMusicOrbitPink = Color(0xFFFF4D8D)
private val AuraMusicOrbitCyan = Color(0xFF28D6F0)

internal data class OrbitPosition(val tilt: Float, val contour: Float) {
    val radius: Float get() = hypot(tilt, contour)

    fun clamped(): OrbitPosition {
        val safeTilt = if (tilt.isFinite()) tilt else 0f
        val safeContour = if (contour.isFinite()) contour else 0f
        val length = hypot(safeTilt, safeContour)
        return if (length <= 1f) OrbitPosition(safeTilt, safeContour) else OrbitPosition(safeTilt / length, safeContour / length)
    }

    fun quantized(): OrbitPosition = OrbitPosition(
        (tilt * OrbitEqMath.POSITION_STEPS).roundToInt() / OrbitEqMath.POSITION_STEPS,
        (contour * OrbitEqMath.POSITION_STEPS).roundToInt() / OrbitEqMath.POSITION_STEPS
    )

    companion object {
        val Center = OrbitPosition(0f, 0f)
    }
}

internal data class OrbitLayout(
    val poleAngles: List<Float> = OrbitEqMath.DEFAULT_POLE_ANGLES,
    val puck: OrbitPosition = OrbitPosition.Center
) {
    fun encoded(): String = poleAngles.joinToString(",") + ";" + puck.tilt + "," + puck.contour

    companion object {
        fun decode(text: String?): OrbitLayout? {
            val parts = text?.split(';')?.takeIf { it.size == 2 } ?: return null
            val angles = parts[0].split(',').map { it.toFloatOrNull()?.takeIf(Float::isFinite) ?: return null }
            val puck = parts[1].split(',').map { it.toFloatOrNull()?.takeIf(Float::isFinite) ?: return null }
            if (angles.size != OrbitEqMath.DEFAULT_POLE_ANGLES.size || puck.size != 2) return null
            return OrbitLayout(angles.map(OrbitEqMath::normalizedAngle), OrbitPosition(puck[0], puck[1]).clamped())
        }
    }
}

private enum class OrbitFilterType { PEAK, LOW_SHELF, HIGH_SHELF }

private data class OrbitFilterBand(
    val frequencyHz: Float,
    val gainDb: Float,
    val q: Float,
    val type: OrbitFilterType
)

internal data class OrbitShapeResult(
    val bandGains10: List<Int>,
    val preampDb: Float,
    val responseDb: FloatArray
)

internal object OrbitEqMath {
    const val DEPTH_DB = 7f
    const val SAFETY_MARGIN_DB = 0.3f
    const val POSITION_STEPS = 100f
    const val POLE_BLEND_DEGREES = 30f
    val DEFAULT_POLE_ANGLES = listOf(180f, 0f, 90f, 270f)

    private val frequencies = floatArrayOf(105f, 260f, 1_150f, 3_300f, 9_500f)
    private val qValues = floatArrayOf(0.71f, 0.9f, 0.75f, 1.0f, 0.71f)
    private val types = arrayOf(
        OrbitFilterType.LOW_SHELF,
        OrbitFilterType.PEAK,
        OrbitFilterType.PEAK,
        OrbitFilterType.PEAK,
        OrbitFilterType.HIGH_SHELF
    )
    private val tiltWeights = floatArrayOf(-1f, -0.45f, 0f, 0.55f, 1f)
    private val contourWeights = floatArrayOf(-0.45f, -0.1f, 0.85f, 0.55f, -0.4f)
    private val poleVectors = listOf(
        FloatArray(tiltWeights.size) { (-tiltWeights[it]).coerceAtLeast(0f) },
        FloatArray(tiltWeights.size) { tiltWeights[it].coerceAtLeast(0f) },
        FloatArray(contourWeights.size) { contourWeights[it].coerceAtLeast(0f) },
        FloatArray(contourWeights.size) { (-contourWeights[it]).coerceAtLeast(0f) }
    )
    private const val SAMPLE_RATE = 48_000
    val curveFrequencies = FloatArray(120) { index ->
        (20.0 * 10.0.pow(index / 119.0 * log10(20_000.0 / 20.0))).toFloat()
    }
    private val eqFrequencies = FloatArray(EQ_BAND_FREQUENCIES_HZ.size) { EQ_BAND_FREQUENCIES_HZ[it].toFloat() }

    fun normalizedAngle(degrees: Float): Float = ((degrees % 360f) + 360f) % 360f

    fun poleDirection(degrees: Float): OrbitPosition {
        val radians = Math.toRadians(degrees.toDouble())
        return OrbitPosition(cardinal(cos(radians)), cardinal(sin(radians)))
    }

    private fun cardinal(value: Double): Float = if (abs(value) < 1e-9) 0f else value.toFloat()

    fun poleWeights(position: OrbitPosition, poleAngles: List<Float> = DEFAULT_POLE_ANGLES): FloatArray {
        val clamped = position.clamped()
        return FloatArray(poleVectors.size) { pole ->
            val direction = poleDirection(poleAngles[pole])
            (clamped.tilt * direction.tilt + clamped.contour * direction.contour).coerceAtLeast(0f)
        }
    }

    private fun poleShift(poleAngles: List<Float>): Float {
        val farthest = poleAngles.indices.maxOfOrNull { pole ->
            abs(((poleAngles[pole] - DEFAULT_POLE_ANGLES[pole]) % 360f + 540f) % 360f - 180f)
        } ?: 0f
        return (farthest / POLE_BLEND_DEGREES).coerceIn(0f, 1f)
    }

    private fun filterGains(position: OrbitPosition, poleAngles: List<Float>): FloatArray {
        val clamped = position.clamped()
        val legacy = FloatArray(frequencies.size) { index ->
            DEPTH_DB * (clamped.tilt * tiltWeights[index] + clamped.contour * contourWeights[index])
        }
        val blend = poleShift(poleAngles)
        if (blend == 0f) return legacy
        val weights = poleWeights(position, poleAngles)
        return FloatArray(frequencies.size) { index ->
            val boost = DEPTH_DB * poleVectors.indices.sumOf { pole ->
                (weights[pole] * poleVectors[pole][index]).toDouble()
            }.toFloat()
            (1f - blend) * legacy[index] + blend * boost
        }
    }

    private fun design(band: OrbitFilterBand, out: DoubleArray): Boolean {
        val freq = band.frequencyHz.toDouble()
        val q = band.q.toDouble()
        val amplitude = 10.0.pow(band.gainDb.toDouble() / 40.0)
        val omega = 2.0 * PI * freq / SAMPLE_RATE
        val cosine = cos(omega)
        val alpha = sin(omega) / (2.0 * q)
        when (band.type) {
            OrbitFilterType.PEAK -> {
                val a0 = 1.0 + alpha / amplitude
                out[0] = (1.0 + alpha * amplitude) / a0
                out[1] = -2.0 * cosine / a0
                out[2] = (1.0 - alpha * amplitude) / a0
                out[3] = -2.0 * cosine / a0
                out[4] = (1.0 - alpha / amplitude) / a0
            }
            OrbitFilterType.LOW_SHELF, OrbitFilterType.HIGH_SHELF -> {
                val sign = if (band.type == OrbitFilterType.HIGH_SHELF) 1.0 else -1.0
                val plus = amplitude + 1.0
                val minus = amplitude - 1.0
                val beta = 2.0 * sqrt(amplitude) * alpha
                val a0 = plus - sign * minus * cosine + beta
                out[0] = amplitude * (plus + sign * minus * cosine + beta) / a0
                out[1] = -sign * 2.0 * amplitude * (minus + sign * plus * cosine) / a0
                out[2] = amplitude * (plus + sign * minus * cosine - beta) / a0
                out[3] = sign * 2.0 * (minus - sign * plus * cosine) / a0
                out[4] = (plus - sign * minus * cosine - beta) / a0
            }
        }
        return out.all { it.isFinite() }
    }

    private fun magnitudeDb(c: DoubleArray, frequencyHz: Double): Double {
        val omega = 2.0 * PI * frequencyHz / SAMPLE_RATE
        val cos1 = cos(omega)
        val sin1 = sin(omega)
        val cos2 = cos(2.0 * omega)
        val sin2 = sin(2.0 * omega)
        val numR = c[0] + c[1] * cos1 + c[2] * cos2
        val numI = -(c[1] * sin1 + c[2] * sin2)
        val denR = 1.0 + c[3] * cos1 + c[4] * cos2
        val denI = -(c[3] * sin1 + c[4] * sin2)
        val num = numR * numR + numI * numI
        val den = denR * denR + denI * denI
        if (num <= 0.0 || den <= 0.0) return 0.0
        return 10.0 * log10(num / den)
    }

    fun shape(position: OrbitPosition, poleAngles: List<Float> = DEFAULT_POLE_ANGLES): OrbitShapeResult {
        val gains = filterGains(position, poleAngles)
        val filters = List(frequencies.size) { i ->
            OrbitFilterBand(frequencies[i], gains[i], qValues[i], types[i])
        }
        val coeff = DoubleArray(5)
        val response = FloatArray(curveFrequencies.size)
        val bandRaw = FloatArray(eqFrequencies.size)
        filters.forEach { band ->
            if (!design(band, coeff)) return@forEach
            for (i in curveFrequencies.indices) {
                response[i] += magnitudeDb(coeff, curveFrequencies[i].toDouble()).toFloat()
            }
            for (i in eqFrequencies.indices) {
                bandRaw[i] += magnitudeDb(coeff, eqFrequencies[i].toDouble()).toFloat()
            }
        }
        val peak = response.maxOrNull()?.coerceAtLeast(0f) ?: 0f
        val preamp = if (peak > 0f) (-(peak + SAFETY_MARGIN_DB)).coerceAtLeast(-12f) else 0f
        val bands10 = bandRaw.map { it.roundToInt().coerceIn(-12, 12) }
        return OrbitShapeResult(bands10, preamp, response)
    }
}

@Stable
private class OrbitEqState(initial: OrbitLayout) {
    private val satellite = Animatable(Offset(initial.puck.tilt, initial.puck.contour), Offset.VectorConverter)
    private var dragTarget by mutableStateOf<OrbitPosition?>(null)
    private var draggingPole by mutableStateOf(false)
    var poleAngles by mutableStateOf(initial.poleAngles)
        private set
    var dragging by mutableStateOf(false)
        private set
    var comparing by mutableStateOf(false)

    val moving: Boolean get() = dragging || draggingPole || satellite.isRunning

    fun positionNow(): OrbitPosition =
        (dragTarget ?: OrbitPosition(satellite.value.x, satellite.value.y)).clamped().quantized()

    fun layoutNow(): OrbitLayout = OrbitLayout(poleAngles, positionNow())

    fun beginPoleDrag(pole: Int) {
        if (pole in poleAngles.indices) draggingPole = true
    }

    fun movePole(pole: Int, degrees: Float) {
        if (pole !in poleAngles.indices) return
        poleAngles = poleAngles.toMutableList().also {
            it[pole] = OrbitEqMath.normalizedAngle(degrees.roundToInt().toFloat())
        }
    }

    fun endPoleDrag() {
        draggingPole = false
    }

    fun resetPoles() {
        poleAngles = OrbitEqMath.DEFAULT_POLE_ANGLES
    }

    suspend fun glideTo(position: OrbitPosition): OrbitPosition {
        val target = position.clamped()
        satellite.animateTo(
            Offset(target.tilt, target.contour),
            spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)
        )
        return target.quantized()
    }

    fun beginDrag() {
        dragging = true
    }

    suspend fun stopGlide() {
        satellite.stop()
    }

    fun dragTo(target: OrbitPosition): Boolean {
        val previous = dragTarget ?: OrbitPosition(satellite.value.x, satellite.value.y)
        val snapped = if (target.radius < ORBIT_CENTER_SNAP) OrbitPosition.Center else target
        dragTarget = snapped
        val enteredCenter = previous.radius >= ORBIT_CENTER_SNAP != snapped.radius >= ORBIT_CENTER_SNAP
        val reachedRim = previous.radius < 0.999f && snapped.radius >= 0.999f
        return enteredCenter || reachedRim
    }

    suspend fun cancelDrag() {
        satellite.stop()
        dragTarget = null
        dragging = false
        draggingPole = false
    }

    suspend fun endDrag(final: OrbitPosition) {
        satellite.snapTo(Offset(final.tilt, final.contour))
        dragTarget = null
        dragging = false
    }
}

@Composable
internal fun OrbitEqualizerControl(
    initialLayout: OrbitLayout,
    enabled: Boolean,
    tokens: ThemeTokens,
    onApply: (bands10: List<Int>, layout: OrbitLayout) -> Unit,
    onPreview: (bands10: List<Int>, preampDb: Float) -> Unit = { _, _ -> },
    onClearPreview: () -> Unit = {},
    onAuditionFlat: (flat: Boolean) -> Unit,
    onSavePreset: (bands10: List<Int>, layout: OrbitLayout) -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val latestEnabled by rememberUpdatedState(enabled)
    val latestApply by rememberUpdatedState(onApply)
    val latestPreview by rememberUpdatedState(onPreview)
    val latestClearPreview by rememberUpdatedState(onClearPreview)
    val latestAuditionFlat by rememberUpdatedState(onAuditionFlat)
    val orbit = remember { OrbitEqState(initialLayout) }
    var glideJob by remember { mutableStateOf<Job?>(null) }

    fun cancelGlide() {
        glideJob?.cancel()
        glideJob = null
    }

    fun commit(position: OrbitPosition) {
        if (!latestEnabled) return
        val angles = orbit.poleAngles
        val result = OrbitEqMath.shape(position, angles)
        latestApply(result.bandGains10, OrbitLayout(angles, position))
    }

    fun glideTo(position: OrbitPosition) {
        if (!latestEnabled) return
        cancelGlide()
        glideJob = scope.launch {
            try {
                val landed = orbit.glideTo(position)
                if (latestEnabled) commit(landed)
            } catch (cancel: CancellationException) {
                throw cancel
            }
        }
    }

    LaunchedEffect(enabled) {
        if (!enabled) {
            cancelGlide()
            orbit.comparing = false
            orbit.cancelDrag()
            latestClearPreview()
        }
    }

    LaunchedEffect(orbit) {
        snapshotFlow { if (latestEnabled && orbit.moving) orbit.layoutNow() else null }
            .filterNotNull()
            .distinctUntilChanged()
            .collect { layout ->
                if (!orbit.comparing) {
                    val result = OrbitEqMath.shape(layout.puck, layout.poleAngles)
                    latestPreview(result.bandGains10, result.preampDb)
                }
            }
    }

    var hasAuditioned by remember { mutableStateOf(false) }
    LaunchedEffect(orbit.comparing, enabled) {
        if (enabled && orbit.comparing) {
            hasAuditioned = true
            latestAuditionFlat(true)
        } else if (hasAuditioned) {
            hasAuditioned = false
            latestAuditionFlat(false)
        }
    }

    DisposableEffect(orbit) {
        onDispose {
            cancelGlide()
            if (hasAuditioned || orbit.comparing) {
                hasAuditioned = false
                latestAuditionFlat(false)
            }
            latestClearPreview()
        }
    }

    val live = orbit.positionNow()
    val poleAngles = orbit.poleAngles
    val shape = remember(live, poleAngles) { OrbitEqMath.shape(live, poleAngles) }
    val accent = lerp(AuraMusicOrbitPink, AuraMusicOrbitCyan, ((live.tilt + 1f) / 2f).coerceIn(0f, 1f))
    val shaped = live != OrbitPosition.Center

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OrbitField(
            position = live,
            poleAngles = poleAngles,
            accent = accent,
            enabled = enabled,
            active = enabled || orbit.dragging,
            dragging = orbit.dragging,
            tokens = tokens,
            onPole = ::glideTo,
            onDragStart = {
                if (!latestEnabled) return@OrbitField
                cancelGlide()
                orbit.beginDrag()
                scope.launch { orbit.stopGlide() }
            },
            onDrag = { target ->
                if (!latestEnabled) return@OrbitField
                if (orbit.dragTo(target)) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            },
            onDragEnd = {
                val final = orbit.positionNow()
                if (latestEnabled) commit(final)
                scope.launch { orbit.endDrag(final) }
            },
            onDragCancel = {
                scope.launch { orbit.cancelDrag() }
                latestClearPreview()
            },
            onNudge = { dx, dy -> glideTo(OrbitPosition(live.tilt + dx, live.contour + dy)) },
            onPoleDragStart = { pole ->
                if (!latestEnabled) return@OrbitField
                cancelGlide()
                orbit.beginPoleDrag(pole)
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            },
            onPoleDrag = { pole, degrees ->
                if (latestEnabled) orbit.movePole(pole, degrees)
            },
            onPoleDragEnd = {
                orbit.endPoleDrag()
                if (latestEnabled) commit(orbit.positionNow())
            },
            onPoleDragCancel = {
                orbit.endPoleDrag()
                latestClearPreview()
            },
            onResetPoles = {
                if (!latestEnabled) return@OrbitField
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                orbit.resetPoles()
                commit(orbit.positionNow())
            }
        )

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Headroom",
                color = tokens.secondaryText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = String.format(Locale.ROOT, "%.1f dB", shape.preampDb).replace("-", "−"),
                color = tokens.primaryText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Black
            )
        }

        OrbitResponseCurve(
            responseDb = shape.responseDb,
            preampDb = shape.preampDb,
            accent = accent,
            tokens = tokens,
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp)
                .alpha(if (enabled || orbit.dragging) 1f else 0.45f)
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OrbitActionButton(
                label = "Center",
                icon = Icons.Rounded.FilterCenterFocus,
                accent = accent,
                tokens = tokens,
                enabled = enabled && shaped,
                active = false,
                modifier = Modifier.weight(1f),
                onClick = { glideTo(OrbitPosition.Center) }
            )
            OrbitCompareButton(
                label = "Compare",
                accent = accent,
                tokens = tokens,
                enabled = enabled && shaped,
                comparing = orbit.comparing,
                modifier = Modifier.weight(1f),
                onComparing = { if (latestEnabled) orbit.comparing = it }
            )
        }

        OrbitActionButton(
            label = "Save Orbit preset",
            icon = Icons.Rounded.BookmarkAdd,
            accent = accent,
            tokens = tokens,
            enabled = shaped,
            active = false,
            modifier = Modifier.fillMaxWidth(),
            onClick = { onSavePreset(shape.bandGains10, OrbitLayout(poleAngles, live)) }
        )

        Text(
            text = "Drag the puck to shape tone, tap a label to glide, or drag labels around the ring (long-press to reset).",
            color = tokens.secondaryText,
            fontSize = 11.5.sp,
            lineHeight = 15.sp
        )
    }
}

@Composable
private fun OrbitField(
    position: OrbitPosition,
    poleAngles: List<Float>,
    accent: Color,
    enabled: Boolean,
    active: Boolean,
    dragging: Boolean,
    tokens: ThemeTokens,
    onPole: (OrbitPosition) -> Unit,
    onDragStart: () -> Unit,
    onDrag: (OrbitPosition) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    onNudge: (Float, Float) -> Unit,
    onPoleDragStart: (Int) -> Unit,
    onPoleDrag: (Int, Float) -> Unit,
    onPoleDragEnd: () -> Unit,
    onPoleDragCancel: () -> Unit,
    onResetPoles: () -> Unit
) {
    val halo by animateFloatAsState(
        if (dragging) 1.35f else 1f,
        spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "orbit-halo"
    )
    val latestStart by rememberUpdatedState(onDragStart)
    val latestDrag by rememberUpdatedState(onDrag)
    val latestEnd by rememberUpdatedState(onDragEnd)
    val latestCancel by rememberUpdatedState(onDragCancel)
    val latestTap by rememberUpdatedState(onPole)
    val latestPosition by rememberUpdatedState(position)
    val latestAngles by rememberUpdatedState(poleAngles)
    val labels = listOf("Warm", "Bright", "Forward", "Open")
    val stateText = remember(position, poleAngles) {
        val weights = OrbitEqMath.poleWeights(position, poleAngles)
        labels.indices.joinToString(", ") { pole -> "${labels[pole]} ${(weights[pole] * 100).roundToInt()}%" }
    }

    fun poleTarget(angle: Float): OrbitPosition {
        val direction = OrbitEqMath.poleDirection(angle)
        return OrbitPosition(direction.tilt * ORBIT_POLE_REACH, direction.contour * ORBIT_POLE_REACH)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .wrapContentWidth(Alignment.CenterHorizontally)
            .widthIn(max = 360.dp)
            .fillMaxWidth()
            .aspectRatio(1f)
            .orbitPadGestures(
                enabled = enabled,
                position = { latestPosition },
                onTap = { latestTap(it) },
                onStart = { latestStart() },
                onDrag = { latestDrag(it) },
                onEnd = { latestEnd() },
                onCancel = { latestCancel() }
            )
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(ORBIT_FIELD_INSET)
                .alpha(if (active) 1f else 0.55f)
                .semantics {
                    contentDescription = "Orbit equalizer field"
                    stateDescription = stateText
                    if (enabled) {
                        customActions = labels.indices.map { pole ->
                            val dir = OrbitEqMath.poleDirection(poleAngles[pole])
                            CustomAccessibilityAction(labels[pole]) {
                                onNudge(dir.tilt * ORBIT_NUDGE, dir.contour * ORBIT_NUDGE)
                                true
                            }
                        } + listOf(
                            CustomAccessibilityAction("Center") { onPole(OrbitPosition.Center); true },
                            CustomAccessibilityAction("Reset poles") { onResetPoles(); true }
                        )
                    }
                }
        ) {
            drawOrbitField(
                position = position,
                poleAngles = poleAngles,
                accent = accent,
                halo = halo,
                hairline = tokens.divider.copy(alpha = 0.72f),
                muted = tokens.secondaryText,
                surface = tokens.cardBackground
            )
        }
        labels.forEachIndexed { pole, label ->
            val vertical = abs(OrbitEqMath.poleDirection(poleAngles[pole]).contour) > 0.7f
            OrbitPoleLabel(
                label = label,
                color = tokens.secondaryText,
                enabled = enabled,
                angle = { latestAngles[pole] },
                stack = { latestAngles.take(pole).count { orbitAngularGap(it, latestAngles[pole]) < ORBIT_LABEL_GAP_DEGREES } },
                maxWidth = if (vertical) 150.dp else 90.dp,
                resetLabel = "Reset poles",
                onTap = { onPole(poleTarget(poleAngles[pole])) },
                onReset = onResetPoles,
                onDragStart = { onPoleDragStart(pole) },
                onDrag = { degrees -> onPoleDrag(pole, degrees) },
                onDragEnd = onPoleDragEnd,
                onDragCancel = onPoleDragCancel
            )
        }
    }
}

private fun Modifier.orbitPadGestures(
    enabled: Boolean,
    position: () -> OrbitPosition,
    onTap: (OrbitPosition) -> Unit,
    onStart: () -> Unit,
    onDrag: (OrbitPosition) -> Unit,
    onEnd: () -> Unit,
    onCancel: () -> Unit
): Modifier = pointerInput(enabled) {
    if (!enabled) return@pointerInput
    awaitEachGesture {
        val down = awaitFirstDown()
        val inset = ORBIT_FIELD_INSET.toPx()
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = (size.width / 2f - inset).coerceAtLeast(1f)
        fun unit(point: Offset) = OrbitPosition(
            (point.x - center.x) / radius,
            (center.y - point.y) / radius
        ).clamped()
        val current = position()
        val handle = Offset(center.x + current.tilt * radius, center.y - current.contour * radius)
        if ((down.position - handle).getDistance() > ORBIT_GRAB_RADIUS.toPx()) {
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
                if (change.isConsumed || (change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                    return@awaitEachGesture
                }
                if (!change.pressed) {
                    change.consume()
                    if ((down.position - center).getDistance() <= radius + viewConfiguration.touchSlop) {
                        onTap(unit(down.position))
                    }
                    return@awaitEachGesture
                }
            }
        }
        down.consume()
        onStart()
        var cancelled = false
        while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == down.id }
            if (change == null) {
                cancelled = true
                break
            }
            if (!change.pressed) {
                if (change.isConsumed) cancelled = true
                break
            }
            change.consume()
            onDrag(unit(change.position))
        }
        if (cancelled) onCancel() else onEnd()
    }
}

private fun DrawScope.drawOrbitField(
    position: OrbitPosition,
    poleAngles: List<Float>,
    accent: Color,
    halo: Float,
    hairline: Color,
    muted: Color,
    surface: Color
) {
    val radius = size.minDimension / 2f
    val center = Offset(size.width / 2f, size.height / 2f)
    val point = Offset(center.x + position.tilt * radius, center.y - position.contour * radius)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(accent.copy(alpha = 0.12f + 0.24f * position.radius), Color.Transparent),
            center = point,
            radius = radius * 1.25f
        ),
        radius = radius,
        center = center
    )
    listOf(1f / 3f, 2f / 3f).forEach { fraction ->
        drawCircle(hairline, radius = radius * fraction, center = center, style = Stroke(1.dp.toPx()))
    }
    drawCircle(accent.copy(alpha = 0.58f), radius = radius, center = center, style = Stroke(1.5.dp.toPx()))
    drawLine(hairline, Offset(center.x - radius, center.y), Offset(center.x + radius, center.y), 1.dp.toPx())
    drawLine(hairline, Offset(center.x, center.y - radius), Offset(center.x, center.y + radius), 1.dp.toPx())
    poleAngles.forEach { angle ->
        val dir = OrbitEqMath.poleDirection(angle)
        val anchor = Offset(center.x + dir.tilt * radius, center.y - dir.contour * radius)
        drawCircle(surface, radius = 5.dp.toPx(), center = anchor)
        drawCircle(accent.copy(alpha = 0.72f), radius = 3.5.dp.toPx(), center = anchor)
    }
    drawLine(
        brush = Brush.linearGradient(listOf(accent.copy(alpha = 0.06f), accent.copy(alpha = 0.78f)), center, point),
        start = center,
        end = point,
        strokeWidth = 2.dp.toPx(),
        cap = StrokeCap.Round
    )
    drawCircle(muted, radius = 2.5.dp.toPx(), center = center)
    drawCircle(accent.copy(alpha = 0.22f), radius = 20.dp.toPx() * halo, center = point)
    drawCircle(surface, radius = 11.dp.toPx(), center = point)
    drawCircle(accent, radius = 8.dp.toPx(), center = point)
}

@Composable
private fun OrbitResponseCurve(
    responseDb: FloatArray,
    preampDb: Float,
    accent: Color,
    tokens: ThemeTokens,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(tokens.divider.copy(alpha = 0.22f))
            .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
        val midY = size.height / 2f
        drawLine(
            color = tokens.secondaryText.copy(alpha = 0.28f),
            start = Offset(0f, midY),
            end = Offset(size.width, midY),
            strokeWidth = 1.dp.toPx()
        )
        val maxDb = 12f
        val line = Path()
        val fill = Path()
        for (i in responseDb.indices) {
            val x = if (responseDb.size > 1) i.toFloat() / (responseDb.size - 1) * size.width else 0f
            val db = (responseDb[i] + preampDb).coerceIn(-maxDb, maxDb)
            val y = midY - (db / maxDb) * (size.height * 0.44f)
            if (i == 0) {
                line.moveTo(x, y)
                fill.moveTo(x, midY)
                fill.lineTo(x, y)
            } else {
                line.lineTo(x, y)
                fill.lineTo(x, y)
            }
        }
        fill.lineTo(size.width, midY)
        fill.close()
        drawPath(
            path = fill,
            brush = Brush.verticalGradient(
                listOf(accent.copy(alpha = 0.28f), Color.Transparent)
            )
        )
        drawPath(
            path = line,
            color = accent,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

private class OrbitRingSlot {
    var x = 0
    var y = 0
    var fieldWidth = 0
    var fieldHeight = 0

    fun fieldOffset(local: Offset): Offset = Offset(x + local.x - fieldWidth / 2f, fieldHeight / 2f - (y + local.y))
}

private fun orbitDraggedPoleAngle(startPole: Float, startFinger: Offset, finger: Offset): Float =
    OrbitEqMath.normalizedAngle(startPole + orbitFingerDegrees(finger) - orbitFingerDegrees(startFinger))

private fun orbitFingerDegrees(point: Offset): Float =
    Math.toDegrees(atan2(point.y.toDouble(), point.x.toDouble())).toFloat()

private fun orbitAngularGap(first: Float, second: Float): Float =
    abs(((first - second) % 360f + 540f) % 360f - 180f)

private fun Modifier.orbitRingAnchor(angle: () -> Float, stack: () -> Int, slot: OrbitRingSlot): Modifier =
    layout { measurable, constraints ->
        val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        layout(width, height) {
            val dir = OrbitEqMath.poleDirection(angle())
            val distance = width / 2f - ORBIT_FIELD_INSET.toPx() / 2f
            val x = (width / 2f + dir.tilt * distance - placeable.width / 2f).roundToInt()
            val lift = stack() * placeable.height * if (dir.contour >= 0f) 1 else -1
            val y = (height / 2f - dir.contour * distance - placeable.height / 2f).roundToInt() + lift
            slot.x = x.coerceIn(0, (width - placeable.width).coerceAtLeast(0))
            slot.y = y.coerceIn(0, (height - placeable.height).coerceAtLeast(0))
            slot.fieldWidth = width
            slot.fieldHeight = height
            placeable.place(slot.x, slot.y)
        }
    }

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun OrbitPoleLabel(
    label: String,
    color: Color,
    enabled: Boolean,
    angle: () -> Float,
    stack: () -> Int,
    maxWidth: Dp,
    resetLabel: String,
    onTap: () -> Unit,
    onReset: () -> Unit,
    onDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit
) {
    val slot = remember { OrbitRingSlot() }
    val latestDragStart by rememberUpdatedState(onDragStart)
    val latestDrag by rememberUpdatedState(onDrag)
    val latestDragEnd by rememberUpdatedState(onDragEnd)
    val latestDragCancel by rememberUpdatedState(onDragCancel)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .orbitRingAnchor(angle, stack, slot)
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp, maxWidth = maxWidth)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                var startPole = 0f
                var startFinger = Offset.Zero
                detectDragGestures(
                    onDragStart = { start ->
                        startPole = angle()
                        startFinger = slot.fieldOffset(start)
                        latestDragStart()
                    },
                    onDragEnd = { latestDragEnd() },
                    onDragCancel = { latestDragCancel() }
                ) { change, _ ->
                    change.consume()
                    latestDrag(orbitDraggedPoleAngle(startPole, startFinger, slot.fieldOffset(change.position)))
                }
            }
            .combinedClickable(
                enabled = enabled,
                role = Role.Button,
                onLongClickLabel = resetLabel,
                onLongClick = onReset,
                onClick = onTap
            )
            .semantics {
                val degrees = angle()
                progressBarRangeInfo = ProgressBarRangeInfo(degrees, 0f..360f)
                stateDescription = "${degrees.roundToInt()}°"
                if (enabled) {
                    setProgress { target ->
                        latestDragStart()
                        latestDrag(target)
                        latestDragEnd()
                        true
                    }
                }
            }
    ) {
        Text(
            text = label,
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.Black,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun OrbitActionButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    tokens: ThemeTokens,
    enabled: Boolean,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        color = if (active) accent.copy(alpha = 0.16f) else tokens.divider.copy(alpha = 0.25f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (active) accent.copy(alpha = 0.55f) else tokens.divider.copy(alpha = 0.65f)),
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .heightIn(min = 46.dp)
            .alpha(if (enabled) 1f else 0.45f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            Text(
                text = label,
                color = tokens.primaryText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 7.dp)
            )
        }
    }
}

@Composable
private fun OrbitCompareButton(
    label: String,
    accent: Color,
    tokens: ThemeTokens,
    enabled: Boolean,
    comparing: Boolean,
    modifier: Modifier = Modifier,
    onComparing: (Boolean) -> Unit
) {
    val latest by rememberUpdatedState(onComparing)
    Surface(
        color = if (comparing) accent.copy(alpha = 0.16f) else tokens.divider.copy(alpha = 0.25f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (comparing) accent.copy(alpha = 0.55f) else tokens.divider.copy(alpha = 0.65f)),
        modifier = modifier
            .heightIn(min = 46.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .semantics {
                role = Role.Button
                selected = comparing
                if (enabled) onClick { latest(!comparing); true }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures(onPress = {
                    latest(true)
                    tryAwaitRelease()
                    latest(false)
                })
            }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(Icons.AutoMirrored.Rounded.CompareArrows, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            Text(
                text = label,
                color = tokens.primaryText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 7.dp)
            )
        }
    }
}
