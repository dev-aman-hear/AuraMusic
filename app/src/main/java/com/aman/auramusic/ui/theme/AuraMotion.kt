package com.aman.auramusic.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Immutable

@Immutable
data class AuraSpring(
    val dampingRatio: Float,
    val stiffness: Float
) {
    fun <T> spec(): SpringSpec<T> = spring(dampingRatio = dampingRatio, stiffness = stiffness)

    fun <T> spec(visibilityThreshold: T): SpringSpec<T> =
        spring(dampingRatio = dampingRatio, stiffness = stiffness, visibilityThreshold = visibilityThreshold)
}

/**
 * Centralized easing curves, durations, and spring specs for Aura Music UI motion.
 * Zero external dependencies—pure Compose animation primitives.
 */
object AuraMotion {

    object Durations {
        const val Instant: Int = 90
        const val Quick: Int = 120
        const val Short: Int = 150
        const val Medium: Int = 200
        const val Long: Int = 320
        const val Palette: Int = 650
    }

    object Easings {
        val Emphasized: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
        val Standard: Easing = CubicBezierEasing(0.3f, 0f, 0.1f, 1f)
        val Decelerate: Easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
        val Accelerate: Easing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
    }

    object Springs {
        val Snappy = AuraSpring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMedium)
        val Soft = AuraSpring(dampingRatio = 0.90f, stiffness = Spring.StiffnessMediumLow)
        val FavoritePop = AuraSpring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium)
        val Sheet = AuraSpring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
    }
}
