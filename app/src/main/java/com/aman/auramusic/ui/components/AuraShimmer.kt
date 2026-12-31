package com.aman.auramusic.ui.components

import android.animation.ValueAnimator
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import com.aman.auramusic.ui.theme.auratokens.AuraTheme
import kotlin.math.abs

private const val PulseDurationMs = 1_150
private const val HoldDurationMs = 620
private val PulseEasing = CubicBezierEasing(0.25f, 0f, 0.2f, 1f)

object AuraShimmerDefaults {
    val Base: Color = Color.White.copy(alpha = 0.06f)
    val Highlight: Color = Color.White.copy(alpha = 0.08f)
}

@Composable
fun rememberAuraShimmerProgress(active: Boolean = true): State<Float>? {
    if (!active || !ValueAnimator.areAnimatorsEnabled()) return null
    val transition = rememberInfiniteTransition(label = "aura-shimmer")
    return transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = PulseDurationMs + HoldDurationMs
                0f at 0 using PulseEasing
                1f at PulseDurationMs
                1f at PulseDurationMs + HoldDurationMs
            }
        ),
        label = "aura-shimmer-progress"
    )
}

internal fun auraPulseStrength(progress: Float): Float =
    1f - abs(2f * progress.coerceIn(0f, 1f) - 1f)

fun Modifier.auraShimmerSweep(
    progress: State<Float>?,
    accent: Color? = null
): Modifier {
    if (progress == null) return this
    val highlight = accent?.copy(alpha = 0.09f) ?: AuraShimmerDefaults.Highlight
    return this.drawWithContent {
        drawContent()
        val strength = auraPulseStrength(progress.value)
        if (strength > 0f) drawRect(color = highlight, alpha = strength)
    }
}

@Composable
fun Modifier.auraShimmer(
    active: Boolean = true,
    accent: Color? = null
): Modifier {
    val effectiveAccent = accent ?: AuraTheme.tokens.primaryText
    return auraShimmerSweep(rememberAuraShimmerProgress(active), effectiveAccent)
}

@Composable
fun AuraSkeletonBlock(
    width: Dp,
    height: Dp,
    modifier: Modifier = Modifier,
    shape: Shape = AuraTheme.tokens.thumbnailShape,
    accent: Color? = null,
    progress: State<Float>? = rememberAuraShimmerProgress()
) {
    val effectiveAccent = accent ?: AuraTheme.tokens.primaryText
    val base = remember(effectiveAccent) { effectiveAccent.copy(alpha = 0.08f) }
    Box(
        modifier = modifier
            .width(width)
            .height(height)
            .clip(shape)
            .background(base)
            .auraShimmerSweep(progress, effectiveAccent)
    )
}
