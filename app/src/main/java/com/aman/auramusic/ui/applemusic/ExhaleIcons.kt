/** GPL-3.0. Third-party portions: see NOTICE. */
package com.aman.auramusic.ui.applemusic

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

// Player vectors from Exhale, PlayerIcons.kt.
internal object ExhaleIcons {

    private const val STROKE = 2.2f
    private val stroke = SolidColor(Color.Black)

    /** The quiet end of the volume bar: a speaker and one wave. */
    val SpeakerLow: ImageVector by lazy { speaker("player_speaker_low", left = 3.1f, waves = 1) }

    /** The loud end: the same speaker with all three. */
    val SpeakerHigh: ImageVector by lazy { speaker("player_speaker_high", left = 0.3f, waves = 3) }

    /** Three plain dots, drawn without a disc behind them. */
    val Ellipsis: ImageVector by lazy {
        ImageVector.Builder("player_ellipsis", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = stroke) {
                for (x in listOf(5.2f, 12f, 18.8f)) {
                    moveTo(x + 1.8f, 12f)
                    arcToRelative(1.8f, 1.8f, 0f, true, true, -3.6f, 0f)
                    arcToRelative(1.8f, 1.8f, 0f, true, true, 3.6f, 0f)
                    close()
                }
            }
        }.build()
    }

    private fun speaker(name: String, left: Float, waves: Int): ImageVector =
        ImageVector.Builder(name, 20.dp, 20.dp, 20f, 20f).apply {
            path(fill = stroke, stroke = stroke, strokeLineWidth = 1.6f, strokeLineJoin = StrokeJoin.Round) {
                moveTo(left + 0.8f, 7.35f)
                lineTo(left + 4.5f, 7.35f)
                lineTo(left + 8.9f, 3.8f)
                lineTo(left + 8.9f, 16.2f)
                lineTo(left + 4.5f, 12.65f)
                lineTo(left + 0.8f, 12.65f)
                close()
            }
            path(stroke = stroke, strokeLineWidth = 1.45f, strokeLineCap = StrokeCap.Round) {
                for (wave in 0 until waves) {
                    val x = left + 12.2f + 2.15f * wave
                    val reach = 2.9f + 2.1f * wave
                    moveTo(x, 10f - reach)
                    quadTo(x + 1.9f + 1.25f * wave, 10f, x, 10f + reach)
                }
            }
        }.build()

    /** Dots and bars of one weight. */
    val Queue: ImageVector by lazy {
        ImageVector.Builder("player_queue", 26.dp, 26.dp, 26f, 26f).apply {
            path(stroke = stroke, strokeLineWidth = 3f, strokeLineCap = StrokeCap.Round) {
                for (y in listOf(7.5f, 13f, 18.5f)) {
                    moveTo(8.2f, y)
                    lineTo(22.2f, y)
                }
            }
            path(fill = stroke) {
                for (y in listOf(7.5f, 13f, 18.5f)) {
                    moveTo(6.05f, y)
                    arcToRelative(1.9f, 1.9f, 0f, true, true, -3.8f, 0f)
                    arcToRelative(1.9f, 1.9f, 0f, true, true, 3.8f, 0f)
                    close()
                }
            }
        }.build()
    }

    /** A quotation bubble with its tail at the lower left. */
    val LyricsQuote: ImageVector by lazy {
        ImageVector.Builder("player_lyrics_quote", 26.dp, 26.dp, 26f, 26f).apply {
            path(
                stroke = stroke, strokeLineWidth = 2.5f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12.4f, 18.9f)
                lineTo(19.5f, 18.9f)
                curveTo(22.4f, 18.9f, 23.75f, 17.5f, 23.75f, 14.7f)
                lineTo(23.75f, 7.2f)
                curveTo(23.75f, 4.4f, 22.4f, 3f, 19.5f, 3f)
                lineTo(6.5f, 3f)
                curveTo(3.6f, 3f, 2.25f, 4.4f, 2.25f, 7.2f)
                lineTo(2.25f, 14.7f)
                curveTo(2.25f, 17.5f, 3.6f, 18.9f, 6.5f, 18.9f)
                lineTo(7.8f, 18.9f)
                lineTo(7.8f, 22.6f)
                close()
            }
            path(fill = stroke) {
                for (x in listOf(10.35f, 15.8f)) {
                    moveTo(x + 2.45f, 10.6f)
                    curveTo(x + 2.45f, 12.9f, x + 0.9f, 14.5f, x - 1f, 14.9f)
                    curveTo(x - 1.7f, 15f, x - 2f, 14f, x - 1.3f, 13.7f)
                    curveTo(x - 0.5f, 13.35f, x + 0.1f, 13f, x + 0.3f, 12.7f)
                    curveTo(x - 1.5f, 12.9f, x - 2.45f, 11.8f, x - 2.45f, 10.3f)
                    curveTo(x - 2.45f, 8.9f, x - 1.4f, 7.85f, x, 7.85f)
                    curveTo(x + 1.5f, 7.85f, x + 2.45f, 9f, x + 2.45f, 10.6f)
                    close()
                }
            }
        }.build()
    }
}
