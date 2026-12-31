package com.aman.auramusic.online.player

import android.content.Context
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.round

internal object LyricsOffsets {
    const val MIN_OFFSET_MS = -15_000L
    const val MAX_OFFSET_MS = 15_000L
    const val MAX_ENTRIES = 500
    private const val MAX_JSON_CHARS = 512 * 1024

    fun clamp(offsetMs: Long): Long = offsetMs.coerceIn(MIN_OFFSET_MS, MAX_OFFSET_MS)

    fun step(currentMs: Long, deltaMs: Long): Long {
        val base = clamp(currentMs)
        val sum = try {
            Math.addExact(base, deltaMs)
        } catch (_: ArithmeticException) {
            if (deltaMs > 0L) MAX_OFFSET_MS else MIN_OFFSET_MS
        }
        return clamp(sum)
    }

    fun effectivePositionMs(playbackPositionMs: Long, shiftMs: Long): Long {
        val safePos = playbackPositionMs.coerceAtLeast(0L)
        val safeShift = clamp(shiftMs)
        return if (safeShift < 0L) {
            val advance = -safeShift
            if (safePos > Long.MAX_VALUE - advance) Long.MAX_VALUE else safePos + advance
        } else {
            (safePos - safeShift).coerceAtLeast(0L)
        }
    }

    fun formatOffsetShort(shiftMs: Long): String {
        val clamped = clamp(shiftMs)
        val tenths = round(clamped / 100.0).toLong()
        if (tenths == 0L) return "0.0s"
        val sign = if (tenths > 0L) "+" else "-"
        val magnitude = abs(tenths)
        return "$sign${magnitude / 10L}.${magnitude % 10L}s"
    }

    fun formatOffset(shiftMs: Long): String {
        val clamped = clamp(shiftMs)
        val tenths = round(clamped / 100.0).toLong()
        if (tenths == 0L) return "0.0s"
        val short = formatOffsetShort(clamped)
        return if (tenths < 0L) "$short (earlier)" else "$short (later)"
    }

    fun pruneAndPut(entries: Map<String, Long>, key: String, offsetMs: Long): Map<String, Long> {
        val result = LinkedHashMap<String, Long>(entries.size + 1)
        for ((k, v) in entries) {
            if (k.isBlank()) continue
            val clampedVal = clamp(v)
            if (clampedVal != 0L) {
                result[k] = clampedVal
            }
        }
        if (key.isNotBlank()) {
            val clamped = clamp(offsetMs)
            result.remove(key)
            if (clamped != 0L) {
                result[key] = clamped
            }
        }
        while (result.size > MAX_ENTRIES) {
            val oldest = result.keys.firstOrNull() ?: break
            result.remove(oldest)
        }
        return result
    }

    fun encode(entries: Map<String, Long>): String {
        val filtered = LinkedHashMap<String, Long>()
        for ((k, v) in entries) {
            if (k.isBlank()) continue
            val clamped = clamp(v)
            if (clamped != 0L) {
                filtered.remove(k)
                filtered[k] = clamped
            }
        }
        while (filtered.size > MAX_ENTRIES) {
            val oldest = filtered.keys.firstOrNull() ?: break
            filtered.remove(oldest)
        }
        val json = JSONObject()
        for ((k, v) in filtered) {
            json.put(k, v)
        }
        return json.toString()
    }

    fun decode(raw: String?): LinkedHashMap<String, Long> {
        val result = LinkedHashMap<String, Long>()
        if (raw.isNullOrBlank() || raw.length > MAX_JSON_CHARS) return result
        runCatching {
            val json = JSONObject(raw)
            val keys = json.keys()
            while (keys.hasNext()) {
                val key = keys.next() ?: continue
                if (key.isBlank()) continue
                val value = parseOffsetNumber(json.opt(key)) ?: continue
                val clamped = clamp(value)
                if (clamped == 0L) continue
                result.remove(key)
                result[key] = clamped
                while (result.size > MAX_ENTRIES) {
                    val oldest = result.keys.firstOrNull() ?: break
                    result.remove(oldest)
                }
            }
        }
        return result
    }

    private fun parseOffsetNumber(raw: Any?): Long? {
        return when (raw) {
            is Long -> raw
            is Int -> raw.toLong()
            is Short -> raw.toLong()
            is Byte -> raw.toLong()
            is Double -> if (raw.isFinite() && Math.rint(raw) == raw) raw.toLong() else null
            is Float -> if (raw.isFinite() && Math.rint(raw.toDouble()) == raw.toDouble()) raw.toLong() else null
            is Number -> {
                val asDouble = raw.toDouble()
                if (asDouble.isFinite() && Math.rint(asDouble) == asDouble) raw.toLong() else null
            }
            else -> null
        }
    }
}

internal object LyricsSyncStore {
    private const val PREFS_NAME = "aura_lyrics_sync"
    private const val KEY_OFFSETS = "offsets_v1"
    private val lock = Any()

    fun getOffsetMs(context: Context?, key: String): Long {
        if (context == null || key.isBlank()) return 0L
        return synchronized(lock) {
            readEntries(context)[key] ?: 0L
        }
    }

    fun setOffsetMs(context: Context?, key: String, offsetMs: Long): Long {
        val clamped = LyricsOffsets.clamp(offsetMs)
        if (context == null || key.isBlank()) return clamped
        synchronized(lock) {
            val updated = LyricsOffsets.pruneAndPut(readEntries(context), key, clamped)
            val editor = prefs(context).edit()
            if (updated.isEmpty()) {
                editor.remove(KEY_OFFSETS)
            } else {
                editor.putString(KEY_OFFSETS, LyricsOffsets.encode(updated))
            }
            editor.apply()
        }
        return clamped
    }

    fun clearAll(context: Context?) {
        if (context == null) return
        synchronized(lock) {
            prefs(context).edit().remove(KEY_OFFSETS).apply()
        }
    }

    fun count(context: Context?): Int {
        if (context == null) return 0
        return synchronized(lock) {
            readEntries(context).size
        }
    }

    private fun readEntries(context: Context): LinkedHashMap<String, Long> =
        LyricsOffsets.decode(prefs(context).getString(KEY_OFFSETS, null))

    private fun prefs(context: Context) =
        (context.applicationContext ?: context).getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
