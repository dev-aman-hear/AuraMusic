package com.aman.auramusic.ui.applemusic

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.aman.auramusic.ui.theme.engine.GlassBackdropState
import com.aman.auramusic.ui.theme.engine.glassFrost
import com.aman.auramusic.ui.themes.applemusic.auraMusicSpecularRim
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sign

/**
 * lifted selection pill physics (adapted from `GlassPillTabGroup.kt`):
 * - Flat pill fill at rest inside the selected tab cell.
 * - On tap or drag, lifts taller than the bar on two under-damped springs (X/Y overshoot).
 * - Velocity/acceleration squash & stretch (±12%) keeps travel organic.
 * - Material presence turns the pill into clear specular glass mid-flight, then hands back seamlessly.
 */
@Stable
internal class AuraMusicPillMotion(
    private val scope: CoroutineScope,
    initialIndex: Int
) {
    var position by mutableFloatStateOf(initialIndex.toFloat())
        private set
    var liftX by mutableFloatStateOf(0f)
        private set
    var liftY by mutableFloatStateOf(0f)
        private set
    var material by mutableFloatStateOf(0f)
        private set
    var deviation by mutableFloatStateOf(0f)
        private set
    var glassPresence by mutableFloatStateOf(0f)
        private set
    var isFlat by mutableStateOf(true)
        private set
    var index: Int = initialIndex
        private set
    var stepDp: Float = 0f
    var reduceMotion: Boolean = false

    private var travelPos = initialIndex.toDouble()
    private var travelVel = 0.0
    private var travelTarget = travelPos
    private var travelFrom = travelPos
    private var travelActive = false

    private var lifted = false
    private var liftXPos = 0.0
    private var liftXVel = 0.0
    private var liftYPos = 0.0
    private var liftYVel = 0.0
    private var liftPos = 0.0
    private var liftVel = 0.0

    private var dragging = false
    private var dragTarget = 0.0
    private var dragFollow = 0.0

    private var travelSign = 0.0
    private var travelSignEased = 0.0
    private var handover = 1.0
    private var squash = 0.0
    private val squashModel = AuraMusicPillSquashModel()

    private var running = false

    fun animateTo(next: Int) {
        if (next == index) return
        if (reduceMotion) {
            snapTo(next)
            return
        }
        index = next
        travelActive = true
        lifted = true
        travelFrom = travelPos
        travelTarget = next.toDouble()
        travelSign = signOfTravel(travelTarget - travelFrom)
        isFlat = false
        start()
    }

    fun snapTo(target: Int) {
        index = target
        travelPos = target.toDouble()
        travelTarget = travelPos
        travelFrom = travelPos
        travelVel = 0.0
        travelActive = false
        dragging = false
        lifted = false
        liftXPos = 0.0
        liftXVel = 0.0
        liftYPos = 0.0
        liftYVel = 0.0
        liftPos = 0.0
        liftVel = 0.0
        handover = 1.0
        squash = 0.0
        squashModel.stop()
        travelSign = 0.0
        travelSignEased = 0.0
        publish()
        isFlat = true
    }

    fun startDrag() {
        dragging = true
        travelActive = false
        lifted = !reduceMotion
        travelSign = 0.0
        dragFollow = travelPos
        dragTarget = travelPos
        travelVel = 0.0
        isFlat = false
        start()
    }

    fun dragTo(position: Float) {
        if (dragging) dragTarget = position.toDouble()
    }

    fun release(next: Int) {
        if (!dragging) return
        val from = dragFollow
        dragging = false
        index = next
        if (reduceMotion) {
            snapTo(next)
            return
        }
        travelActive = true
        travelPos = from
        travelVel = 0.0
        travelFrom = from
        travelTarget = next.toDouble()
        travelSign = signOfTravel(travelTarget - travelFrom)
        start()
    }

    private fun start() {
        if (running) return
        running = true
        scope.launch {
            var last = -1L
            try {
                while (true) {
                    val now = withFrameNanos { it }
                    val dt = if (last < 0) 0.0 else (now - last) / 1e9
                    last = now
                    if (!tick(dt.coerceAtMost(0.05), now / 1e9)) break
                }
            } finally {
                running = false
            }
        }
    }

    private fun tick(dt: Double, now: Double): Boolean {
        var travelSettled = true
        if (travelActive) {
            val r = springStep(travelPos, travelVel, travelTarget, dt, TRAVEL_STIFFNESS, TRAVEL_DAMPING)
            travelPos = r.first
            travelVel = r.second
            travelSettled = abs(travelPos - travelTarget) < 0.003 && abs(travelVel) < 0.05
            if (travelSettled) {
                travelPos = travelTarget
                travelVel = 0.0
            }
        }

        if (dragging) {
            dragFollow += if (reduceMotion) {
                dragTarget - dragFollow
            } else {
                (dragTarget - dragFollow) * (1 - exp(-dt / FOLLOW_TAU))
            }
        }

        if (!dragging && (travelSettled || travelProgress() >= HANDOVER_START)) {
            lifted = false
        }
        val liftTarget = if (lifted) 1.0 else 0.0
        stepLift(liftXPos, liftXVel, liftTarget, dt, LIFT_STIFFNESS, LIFT_DAMPING_X).let {
            liftXPos = it.first
            liftXVel = it.second
        }
        stepLift(liftYPos, liftYVel, liftTarget, dt, LIFT_STIFFNESS, LIFT_DAMPING_Y).let {
            liftYPos = it.first
            liftYVel = it.second
        }
        stepLift(liftPos, liftVel, liftTarget, dt, MATERIAL_STIFFNESS, MATERIAL_DAMPING).let {
            liftPos = it.first
            liftVel = it.second
        }
        val liftSettled = !lifted && liftXPos == 0.0 && liftYPos == 0.0 && liftPos == 0.0

        if (travelActive && travelSettled && liftSettled && !dragging) {
            travelActive = false
        }

        val frac = if (dragging) dragFollow else travelPos
        if (stepDp > 0f) {
            if (!squashModel.isTracking) squashModel.start()
            squash = squashModel.track(frac * stepDp, now, dt)
            if (travelSignEased == 0.0) {
                travelSignEased = travelSign
            } else if (travelSignEased != travelSign) {
                travelSignEased += (travelSign - travelSignEased) * (1 - exp(-dt / SIGN_TAU))
                if (abs(travelSign - travelSignEased) < 0.01) travelSignEased = travelSign
            }
            val key = travelSignEased
            if (key != 0.0) squash = squash * (1 - abs(key)) - key * abs(squash)
        }

        val handoverTarget = if (lifted) 0.0 else 1.0
        val tau = if (handoverTarget > handover) HANDOVER_TAU else GLASS_RETURN_TAU
        handover += (handoverTarget - handover) * (1 - exp(-dt / tau))
        if (abs(handoverTarget - handover) < 0.002) handover = handoverTarget

        val settled = !travelActive && !dragging && liftSettled &&
            abs(squash) < 0.0005 && handover >= 1.0
        if (settled) {
            squashModel.stop()
            squash = 0.0
            travelSign = 0.0
            travelSignEased = 0.0
        }
        publish()
        isFlat = settled
        return !settled
    }

    private fun publish() {
        position = (if (dragging) dragFollow else travelPos).toFloat()
        liftX = liftXPos.toFloat()
        liftY = liftYPos.toFloat()
        material = liftPos.coerceIn(0.0, 1.0).toFloat()
        deviation = squash.toFloat()
        glassPresence = (1 - handover).coerceIn(0.0, 1.0).toFloat()
    }

    private fun travelProgress(): Double {
        val span = abs(travelTarget - travelFrom)
        if (span < 1e-6) return 1.0
        return (1 - abs(travelTarget - travelPos) / span).coerceIn(0.0, 1.0)
    }

    private fun signOfTravel(span: Double): Double = if (abs(span) < 1e-6) 0.0 else sign(span)

    fun liveSize(rest: Size, lifted: Size): Size {
        val w = rest.width + (lifted.width - rest.width) * liftX
        val h = rest.height + (lifted.height - rest.height) * liftY
        return Size((w * (1 + deviation)).coerceAtLeast(1f), (h * (1 - deviation)).coerceAtLeast(1f))
    }

    private companion object {
        const val TRAVEL_STIFFNESS = 280.0
        const val TRAVEL_DAMPING = 31.4
        const val LIFT_STIFFNESS = 250.0
        const val LIFT_DAMPING_X = 19.0
        const val LIFT_DAMPING_Y = 22.1
        const val MATERIAL_STIFFNESS = 1000.0
        const val MATERIAL_DAMPING = 63.3
        const val HANDOVER_START = 0.92
        const val HANDOVER_TAU = 0.09
        const val GLASS_RETURN_TAU = 0.05
        const val FOLLOW_TAU = 0.05
        const val SIGN_TAU = 0.25

        fun springStep(
            x: Double,
            vel: Double,
            target: Double,
            dt: Double,
            stiffness: Double,
            damping: Double
        ): Pair<Double, Double> {
            var t = dt
            var px = x
            var pv = vel
            while (t > 0) {
                val step = if (t > 1 / 240.0) 1 / 240.0 else t
                val accel = -stiffness * (px - target) - damping * pv
                pv += accel * step
                px += pv * step
                t -= step
            }
            return px to pv
        }

        fun stepLift(
            x: Double,
            vel: Double,
            target: Double,
            dt: Double,
            stiffness: Double,
            damping: Double
        ): Pair<Double, Double> {
            val r = springStep(x, vel, target, dt, stiffness, damping)
            return if (abs(r.first - target) < 0.0008 && abs(r.second) < 0.01) target to 0.0 else r
        }
    }
}

private class AuraMusicPillSquashModel {
    private val history = ArrayList<Pair<Double, Double>>()
    var isTracking = false
        private set
    private var value = 0.0

    fun start() {
        history.clear()
        value = 0.0
        isTracking = true
    }

    fun stop() {
        isTracking = false
        history.clear()
        value = 0.0
    }

    fun track(x: Double, now: Double, dt: Double): Double {
        if (!isTracking) return value
        history.add(x to now)
        val cutoff = now - SAMPLE_WINDOW
        history.removeAll { it.second < cutoff }
        val raw = (averageAcceleration() * SENSITIVITY).coerceIn(-MAX_DEFORMATION, MAX_DEFORMATION)
        val ease = (dt / RESPONSE_TIME).coerceIn(0.0, 1.0)
        value += (raw - value) * ease
        return value
    }

    private fun averageAcceleration(): Double {
        if (history.size < 3) return 0.0
        val velocities = ArrayList<Pair<Double, Double>>(history.size)
        for (i in 1 until history.size) {
            val dt = history[i].second - history[i - 1].second
            if (dt <= 0) continue
            velocities.add(
                (history[i].first - history[i - 1].first) / dt to
                    (history[i].second + history[i - 1].second) / 2
            )
        }
        if (velocities.size < 2) return 0.0
        var total = 0.0
        var count = 0
        for (i in 1 until velocities.size) {
            val dt = velocities[i].second - velocities[i - 1].second
            if (dt <= 0) continue
            total += (velocities[i].first - velocities[i - 1].first) / dt
            count++
        }
        return if (count == 0) 0.0 else total / count
    }

    private companion object {
        const val SAMPLE_WINDOW = 0.3
        const val SENSITIVITY = 0.00007
        const val MAX_DEFORMATION = 0.12
        const val RESPONSE_TIME = 0.18
    }
}

internal val AuraMusicPillLiftGrow = 9.dp

internal fun Modifier.auraMusicPillPlacement(center: () -> Offset, size: () -> Size): Modifier =
    layout { measurable, constraints ->
        val s = size()
        val w = s.width.roundToInt().coerceAtLeast(1)
        val h = s.height.roundToInt().coerceAtLeast(1)
        val placeable = measurable.measure(Constraints.fixed(w, h))
        layout(constraints.minWidth, constraints.minHeight) {
            val c = center()
            placeable.place((c.x - w / 2f).roundToInt(), (c.y - h / 2f).roundToInt())
        }
    }

/**
 * Renders either the resting flat pill fill or the lifted AuraMusic specular glass lens pill
 * that rides above the bar while travelling or held under a finger.
 */
@Composable
internal fun AuraMusicSelectionLensPill(
    motion: AuraMusicPillMotion,
    fillColor: Color,
    isLightBar: Boolean,
    rimOpacity: Float,
    glass: GlassBackdropState?,
    modifier: Modifier = Modifier
) {
    val shape = remember { RoundedCornerShape(percent = 50) }
    val mat = motion.material.coerceIn(0f, 1f)
    val presence = motion.glassPresence.coerceIn(0f, 1f)
    val rimFade = ((presence - 0.45f) / 0.55f).coerceIn(0f, 1f)
    val rimStrength = (mat * rimFade * (rimOpacity / 0.55f).coerceIn(0f, 2f) * 0.85f).coerceIn(0f, 1f)
    val restingAlpha = (fillColor.alpha * (1f - mat * 0.72f).coerceIn(0.18f, 1f))
        .coerceAtMost(if (isLightBar) 0.58f else 0.32f)
    val sheen = remember(isLightBar, mat) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = (if (isLightBar) 0.62f else 0.28f) * (0.45f + 0.55f * mat)),
                Color.White.copy(alpha = (if (isLightBar) 0.16f else 0.06f) * (0.45f + 0.55f * mat)),
                Color.White.copy(alpha = (if (isLightBar) 0.06f else 0.02f) * mat)
            )
        )
    }

    val shadowDp = (10f * mat * rimFade).dp
    val surfaceMod = if (glass != null && !motion.isFlat && mat > 0.08f) {
        Modifier.glassFrost(
            state = glass,
            blurRadius = 2.dp,
            refractionShape = shape,
            followsLook = false,
            allowOutsideThemePreset = true,
            onDrawFrosted = {
                drawRect(fillColor.copy(alpha = restingAlpha * 0.55f))
                drawRect(sheen)
            },
            onDrawFallback = {
                drawRect(fillColor.copy(alpha = restingAlpha))
                drawRect(sheen)
            }
        )
    } else {
        Modifier
            .background(fillColor.copy(alpha = restingAlpha), shape)
            .background(sheen, shape)
    }

    Box(
        modifier = modifier
            .then(
                if (shadowDp > 0.5.dp) {
                    Modifier.shadow(
                        elevation = shadowDp,
                        shape = shape,
                        ambientColor = Color.Black.copy(alpha = 0.26f * mat),
                        spotColor = Color.Black.copy(alpha = 0.34f * mat)
                    )
                } else Modifier
            )
            .clip(shape)
            .then(surfaceMod)
            .then(
                if (rimStrength > 0.02f) {
                    Modifier.auraMusicSpecularRim(shape, strength = rimStrength, width = 1.dp)
                } else Modifier
            )
    )
}
