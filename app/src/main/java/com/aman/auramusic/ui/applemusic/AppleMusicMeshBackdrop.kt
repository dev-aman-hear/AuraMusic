package com.aman.auramusic.ui.applemusic

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import kotlin.math.cos
import kotlin.math.sin

/**
 * Lightweight animated 4-point artwork mesh gradient (AuraMusic ArtworkMesh / MeshGradientBackground style).
 * Zero extra bitmaps or WebViews; smoothly drifts while [playing].
 */
@Composable
internal fun AppleMusicMeshBackdrop(
    primary: Color,
    secondary: Color,
    playing: Boolean,
    modifier: Modifier = Modifier
) {
    val c1 by animateColorAsState(primary, tween(700), label = "mesh-c1")
    val c2 by animateColorAsState(secondary, tween(700), label = "mesh-c2")
    val c3 = lerp(c1, Color(0xFF0A0A10), 0.55f)
    val c4 = lerp(c2, Color(0xFF1A1624), 0.45f)

    val phase = if (playing && rememberIsForeground()) {
        val transition = rememberInfiniteTransition(label = "mesh-drift")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * Math.PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 18_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "mesh-phase"
        )
        value
    } else 0f

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val baseRadius = maxOf(w, h) * 0.78f

        drawRect(color = lerp(c3, Color.Black, 0.35f))

        val p1 = Offset(w * (0.28f + 0.14f * sin(phase)), h * (0.22f + 0.10f * cos(phase)))
        val p2 = Offset(w * (0.76f + 0.12f * cos(phase + 1.4f)), h * (0.34f + 0.14f * sin(phase + 0.8f)))
        val p3 = Offset(w * (0.32f + 0.16f * cos(phase + 2.6f)), h * (0.78f + 0.10f * sin(phase + 1.9f)))
        val p4 = Offset(w * (0.74f + 0.12f * sin(phase + 3.7f)), h * (0.72f + 0.12f * cos(phase + 2.2f)))

        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(c1.copy(alpha = 0.72f), Color.Transparent),
                center = p1,
                radius = baseRadius
            )
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(c2.copy(alpha = 0.62f), Color.Transparent),
                center = p2,
                radius = baseRadius * 0.92f
            )
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(c4.copy(alpha = 0.58f), Color.Transparent),
                center = p3,
                radius = baseRadius * 0.88f
            )
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(lerp(c1, c2, 0.5f).copy(alpha = 0.45f), Color.Transparent),
                center = p4,
                radius = baseRadius * 0.82f
            )
        )
    }
}
