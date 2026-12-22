package com.aman.auramusic.ui.components

import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp

private val MarqueeEdgeFade = 12.dp

private class AuraMarqueeOverflow {
    var value: Boolean = false
}

object AuraMarqueeSpec {
    const val ListIterations = 3
    const val ListDelayMillis = 2_000
    const val PlayerIterations = 3
    const val PlayerInitialDelayMillis = 2_000
    val Velocity: Dp = 25.dp
}

fun Modifier.auraMarquee(
    enabled: Boolean,
    repeatDelayMillis: Int = AuraMarqueeSpec.ListDelayMillis,
    edgeFade: Dp = MarqueeEdgeFade,
    initialDelayMillis: Int = repeatDelayMillis,
    iterations: Int = AuraMarqueeSpec.ListIterations,
    velocity: Dp = AuraMarqueeSpec.Velocity
): Modifier {
    if (!enabled) return this
    val overflow = AuraMarqueeOverflow()
    return this
        .layout { measurable, constraints ->
            val edgePx = edgeFade.roundToPx()
            overflow.value = constraints.hasBoundedWidth &&
                measurable.maxIntrinsicWidth(constraints.maxHeight) > constraints.maxWidth + edgePx * 2
            val placeable = measurable.measure(
                constraints.copy(
                    minWidth = if (constraints.minWidth > 0) constraints.minWidth + edgePx * 2 else 0,
                    maxWidth = if (constraints.hasBoundedWidth) constraints.maxWidth + edgePx * 2 else constraints.maxWidth
                )
            )
            val width = constraints.constrainWidth((placeable.width - edgePx * 2).coerceAtLeast(0))
            layout(width, placeable.height) {
                placeable.place(-edgePx, 0)
            }
        }
        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithCache {
            val edgeFraction = if (size.width > 0f) (edgeFade.toPx() / size.width).coerceIn(0f, 0.25f) else 0f
            val scrollingMask = Brush.horizontalGradient(
                0f to Color.Transparent,
                edgeFraction to Color.Black,
                1f - edgeFraction * 2f to Color.Black,
                1f - edgeFraction to Color.Transparent,
                1f to Color.Transparent
            )
            val fittingMask = Brush.horizontalGradient(
                0f to Color.Transparent,
                edgeFraction to Color.Black,
                1f - edgeFraction to Color.Black,
                1f to Color.Transparent
            )
            onDrawWithContent {
                drawContent()
                drawRect(brush = if (overflow.value) scrollingMask else fittingMask, blendMode = BlendMode.DstIn)
            }
        }
        .basicMarquee(
            iterations = iterations,
            repeatDelayMillis = repeatDelayMillis,
            initialDelayMillis = initialDelayMillis,
            velocity = velocity
        )
        .padding(horizontal = edgeFade)
}
