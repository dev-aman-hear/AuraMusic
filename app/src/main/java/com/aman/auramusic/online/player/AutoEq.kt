package com.aman.auramusic.online.player

import android.content.SharedPreferences

internal const val AUTO_EQ_KEY = "autoeq_v1"
internal const val AUTO_EQ_CATALOG = "autoeq/profiles.tsv"

internal data class AutoEqCurve(val model: String, val source: String, val preamp: Int, val bands: List<Int>) {
    fun encode() = "$model\t$source\t$preamp\t${bands.joinToString(",")}"

    companion object {
        fun parse(line: String?): AutoEqCurve? {
            if (line == null || line.length !in 1..300) return null
            val fields = line.split('\t')
            if (fields.size != 4 || fields.take(2).any { it.isBlank() || it.any(Char::isISOControl) }) return null
            val preamp = fields[2].toIntOrNull()?.takeIf { it in -12..0 } ?: return null
            val gains = fields[3].split(',')
            if (gains.size != EQ_BAND_FREQUENCIES_HZ.size) return null
            val bands = gains.map { value -> value.toIntOrNull()?.takeIf { it in -12..-preamp } ?: return null }
            return AutoEqCurve(fields[0], fields[1], preamp, bands)
        }
    }
}

internal fun autoEqSearchKey(text: String) = text.filter(Char::isLetterOrDigit).lowercase()

internal fun SharedPreferences.autoEq(prefix: String): AutoEqCurve? =
    if (prefix.isEmpty()) null else AutoEqCurve.parse(getString(prefix + AUTO_EQ_KEY, null))

internal fun SharedPreferences.outputEq(prefix: String, lossless: Boolean, preview: EqPreviewState?,
    correction: AutoEqCurve? = autoEq(prefix)): Pair<List<Int>, Float> {
    val enabled = useEq(lossless, prefix)
    if (enabled && correction != null) return correction.bands to correction.preamp.toFloat()
    return resolveEffectiveEq(enabled, preview, loadEqBands(this, prefix), eqPreamp(prefix))
}
