package com.aman.auramusic.online.player

import android.content.SharedPreferences
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import java.io.StringReader

internal const val AUDIO_PRO_KEY = "audio_pro_v1"
internal data class ProBand(val hz: Int, val gain: Int = 0, val q: Float = 1f)

internal data class AudioProSettings(
    val enabled: Boolean = false,
    val bands: List<ProBand> = listOf(80, 250, 1000, 4000, 12000).map { ProBand(it) },
    val left: Int = 100,
    val right: Int = 100,
    val width: Int = 100,
    val crossfeed: Int = 0,
    val bass: Int = 0,
    val treble: Int = 0,
    val protect: Boolean = true
) {
    init {
        require(bands.size == 5 && bands.all { it.hz in 20..20000 && it.gain in -12..12 && it.q in .3f..10f })
        require(left in 0..100 && right in 0..100 && width in 0..160 && crossfeed in 0..50)
        require(bass in -12..12 && treble in -12..12)
    }

    val active = enabled && (protect || left != 100 || right != 100 || width != 100 || crossfeed != 0 ||
        bass != 0 || treble != 0 || bands.any { it.gain != 0 })

    fun forTrack(lossless: Boolean, bypassLossless: Boolean) =
        if (lossless && bypassLossless) AUDIO_PRO_OFF else this
}

internal val AUDIO_PRO_OFF = AudioProSettings()

internal fun encodeAudioPro(settings: AudioProSettings): String = with(settings) {
    val filters = bands.joinToString(",") { "[${it.hz},${it.gain},${it.q}]" }
    """{"auraAudioPro":1,"enabled":$enabled,"bands":[$filters],"left":$left,"right":$right,"width":$width,"crossfeed":$crossfeed,"bass":$bass,"treble":$treble,"protect":$protect}"""
}

internal fun decodeAudioPro(raw: String): AudioProSettings? {
    if (raw.length !in 1..4096 || raw.toByteArray().size > 4096) return null
    return try {
        JsonReader(StringReader(raw)).use { reader ->
            fun number(): String {
                require(reader.peek() == JsonToken.NUMBER)
                return reader.nextString()
            }
            fun flag(): Boolean {
                require(reader.peek() == JsonToken.BOOLEAN)
                return reader.nextBoolean()
            }
            var bands: List<ProBand>? = null
            var enabled: Boolean? = null
            var protect: Boolean? = null
            val levels = mutableMapOf<String, Int>()
            val seen = mutableSetOf<String>()
            reader.beginObject()
            while (reader.hasNext()) {
                val field = reader.nextName()
                require(seen.add(field))
                when (field) {
                    "auraAudioPro" -> require(number() == "1")
                    "enabled" -> enabled = flag()
                    "protect" -> protect = flag()
                    "left", "right", "width", "crossfeed", "bass", "treble" -> levels[field] = number().toInt()
                    "bands" -> {
                        reader.beginArray()
                        bands = List(5) {
                            reader.beginArray()
                            val filter = ProBand(number().toInt(), number().toInt(), number().toFloat())
                            reader.endArray()
                            filter
                        }
                        reader.endArray()
                    }
                    else -> return null
                }
            }
            reader.endObject()
            require(seen.size == 10 && reader.peek() == JsonToken.END_DOCUMENT)
            AudioProSettings(requireNotNull(enabled), requireNotNull(bands), levels.getValue("left"), levels.getValue("right"),
                levels.getValue("width"), levels.getValue("crossfeed"), levels.getValue("bass"), levels.getValue("treble"), requireNotNull(protect))
        }
    } catch (_: java.io.IOException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    } catch (_: IllegalStateException) {
        null
    }
}

internal fun SharedPreferences.audioPro(): AudioProSettings =
    getString(AUDIO_PRO_KEY, null)?.let(::decodeAudioPro) ?: AUDIO_PRO_OFF

internal fun SharedPreferences.saveAudioPro(settings: AudioProSettings) {
    edit().putString(AUDIO_PRO_KEY, encodeAudioPro(settings)).apply()
}
