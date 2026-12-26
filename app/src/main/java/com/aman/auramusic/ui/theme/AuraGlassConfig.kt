package com.aman.auramusic.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aman.auramusic.ui.theme.engine.AuraGlassStyle
import kotlin.math.roundToInt

enum class GlassStylePreset(val label: String) {
    FROSTED("Frosted"),
    CLEAR("Clear"),
    TINTED("Tinted"),
    OPAQUE_FALLBACK("Opaque");

    companion object {
        fun fromKey(key: String?): GlassStylePreset = entries.firstOrNull {
            it.name.equals(key, ignoreCase = true)
        } ?: CLEAR
    }
}

@Immutable
data class AuraGlassConfig(
    val preset: GlassStylePreset = GlassStylePreset.CLEAR,
    val blurRadius: Dp = 1.dp,
    val opacity: Float = 0.10f,
    val saturation: Float = 2.40f,
    val borderAlpha: Float = 0.05f,
    val customTint: Color = Color(255, 255, 255)
) {
    val isTranslucent: Boolean
        get() = preset != GlassStylePreset.OPAQUE_FALLBACK

    fun normalized(): AuraGlassConfig = copy(
        blurRadius = if (preset == GlassStylePreset.OPAQUE_FALLBACK) 0.dp else blurRadius.value.coerceIn(1f, 40f).dp,
        opacity = opacity.coerceIn(0.05f, 1f),
        saturation = saturation.coerceIn(1f, 2.4f),
        borderAlpha = borderAlpha.coerceIn(0f, 0.6f)
    )

    fun toGlassStyle(
        base: AuraGlassStyle = AuraGlassStyle(),
        isGlassAllowed: Boolean = true
    ): AuraGlassStyle {
        if (!isGlassAllowed || !isTranslucent) {
            return base.copy(
                blurDp = 0f,
                vibrancy = 1f,
                refraction = false,
                lensHeightDp = 0f,
                lensAmountDp = 0f,
                rimOpacity = 0f
            )
        }
        val mappedVibrancy = ((saturation - 0.5f) / 0.5f).coerceIn(0.5f, 2.4f)
        val transparentMode = base.blurDp == 0f
        return base.copy(
            blurDp = if (transparentMode) 0f else blurRadius.value.coerceIn(0f, 32f),
            vibrancy = mappedVibrancy,
            refraction = if (transparentMode) false else base.refraction,
            rimOpacity = borderAlpha.coerceIn(0f, 1f),
            backdropResolution = base.backdropResolution
        )
    }

    companion object {
        val Frosted = AuraGlassConfig(
            preset = GlassStylePreset.FROSTED,
            blurRadius = 24.dp,
            opacity = 0.42f,
            saturation = 1.80f,
            borderAlpha = 0.24f,
            customTint = Color(28, 28, 34)
        )

        val Clear = AuraGlassConfig(
            preset = GlassStylePreset.CLEAR,
            blurRadius = 1.dp,
            opacity = 0.10f,
            saturation = 2.40f,
            borderAlpha = 0.05f,
            customTint = Color(255, 255, 255)
        )

        val Tinted = AuraGlassConfig(
            preset = GlassStylePreset.TINTED,
            blurRadius = 28.dp,
            opacity = 0.38f,
            saturation = 2.10f,
            borderAlpha = 0.28f,
            customTint = Color(250, 35, 59)
        )

        val OpaqueFallback = AuraGlassConfig(
            preset = GlassStylePreset.OPAQUE_FALLBACK,
            blurRadius = 0.dp,
            opacity = 1.00f,
            saturation = 1.00f,
            borderAlpha = 0.08f,
            customTint = Color(24, 24, 28)
        )

        fun forPreset(preset: GlassStylePreset): AuraGlassConfig = when (preset) {
            GlassStylePreset.FROSTED -> Frosted
            GlassStylePreset.CLEAR -> Clear
            GlassStylePreset.TINTED -> Tinted
            GlassStylePreset.OPAQUE_FALLBACK -> OpaqueFallback
        }

        val TintSwatches: List<Pair<String, Color>> = listOf(
            "Neutral Dark" to Color(28, 28, 34),
            "Pure Frost" to Color(255, 255, 255),
            "Apple Pink" to Color(250, 35, 59),
            "Deep Purple" to Color(121, 40, 202),
            "Electric Blue" to Color(0, 112, 243),
            "Cyan" to Color(6, 182, 212)
        )

        fun encodeTintArgb(color: Color): Int =
            ((color.alpha * 255f).roundToInt().coerceIn(0, 255) shl 24) or
                ((color.red * 255f).roundToInt().coerceIn(0, 255) shl 16) or
                ((color.green * 255f).roundToInt().coerceIn(0, 255) shl 8) or
                (color.blue * 255f).roundToInt().coerceIn(0, 255)
    }
}

val LocalAuraGlassConfig = staticCompositionLocalOf { AuraGlassConfig.Clear }
