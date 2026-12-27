package com.aman.auramusic.ui.applemusic

import android.content.Context
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/** Cache singer placements only. Keep the local text, language and word clock. */
internal object VocalTiming {
    private val client by lazy {
        OkHttpClient.Builder().callTimeout(5, TimeUnit.SECONDS).build()
    }
    private fun canonical(s: String) = s.lowercase().replace(Regex("""[^\p{L}\p{N}]"""), "")
    private fun credits(s: String) =
        s.split(Regex("""(?i)\s*(?:[,;&•]|\s+(?:feat\.?|ft\.?|and|x)\s+)\s*"""))
            .map { it.trim() }.filter { it.isNotEmpty() }.distinct()

    internal fun parse(json: String, title: String, artist: String, seconds: Long): Map<Long, LyricVocalRole> {
        val root = JsonParser.parseString(json).asJsonObject
        val meta = root.getAsJsonObject("metadata") ?: return emptyMap()
        if (canonical(meta["title"]?.asString.orEmpty()) != canonical(title)) return emptyMap()
        val performers = credits(meta["artist"]?.asString.orEmpty()).map(::canonical)
        if (credits(artist).none { canonical(it) in performers }) return emptyMap()
        val duration = meta["totalDuration"]?.takeIf { it.isJsonPrimitive }?.asString
            ?.split(':')?.fold(0.0) { acc, part -> acc * 60 + (part.toDoubleOrNull() ?: return emptyMap()) }
        if (seconds > 0 && duration != null && abs(seconds - duration) > 3) return emptyMap()
        val types = mutableMapOf<String, String>()
        meta["agents"]?.takeIf { it.isJsonObject }?.asJsonObject?.entrySet()?.forEach { (id, entry) ->
            if (entry.isJsonObject) {
                val obj = entry.asJsonObject
                val type = obj["type"]?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
                types[id] = type
                obj["alias"]?.takeIf { it.isJsonPrimitive }?.asString?.let { types[it] = type }
            }
        }
        var previous: String? = null
        var right = false
        val result = linkedMapOf<Long, LyricVocalRole>()
        val rows = root.getAsJsonArray("lyrics") ?: return emptyMap()
        for (entry in rows.sortedBy { it.asJsonObject["time"]?.asLong ?: -1L }) {
            val row = entry.asJsonObject
            val start = row["time"]?.asLong ?: continue
            val element = row["element"] ?: continue
            val side = when {
                element.isJsonArray -> element.asJsonArray.any {
                    it.isJsonPrimitive && it.asString in listOf("opposite", "right")
                }
                element.isJsonObject -> {
                    val id = element.asJsonObject["singer"]?.takeIf { it.isJsonPrimitive }
                        ?.asString?.trim()?.takeIf { it.isNotEmpty() } ?: continue
                    // A shared phrase doesn't change which lead is answering.
                    if (id == "v1000" || types[id] == "group" || id.any { it in "+,&" }) {
                        result[start] = LyricVocalRole.SHARED
                        continue
                    }
                    if (previous == null) right = id == "v2000" || types[id] == "other"
                    else if (previous != id) right = !right
                    previous = id
                    right
                }
                else -> continue
            }
            result[start] = if (side) LyricVocalRole.DUET_RIGHT else LyricVocalRole.DUET_LEFT
        }
        return result.takeIf { LyricVocalRole.DUET_RIGHT in it.values && LyricVocalRole.DUET_LEFT in it.values }.orEmpty()
    }

    internal fun match(starts: List<Long>, timings: Map<Long, LyricVocalRole>): Map<Long, LyricVocalRole> {
        if (starts.isEmpty() || timings.isEmpty()) return emptyMap()
        val mapped = mutableMapOf<Long, LyricVocalRole>()
        val unused = timings.toMutableMap()
        for (start in starts) {
            val time = unused.keys.minByOrNull { abs(start - it) } ?: break
            if (abs(start - time) <= 550) mapped[start] = unused.remove(time)!!
        }
        if (mapped.size < .8 * maxOf(starts.size, timings.size)) return emptyMap()
        return mapped
    }

    suspend fun resolve(context: Context, title: String, artist: String, durationMs: Long,
        starts: List<Long>, offline: Boolean): Map<Long, LyricVocalRole> = withContext(Dispatchers.IO) {
        val seconds = (durationMs + 500) / 1000
        val key = canonical(title) + "|" + canonical(artist) + "|" + starts.hashCode()
        val prefs = context.getSharedPreferences("vocal_timing_v1", Context.MODE_PRIVATE)
        val cached = prefs.getStringSet(key, null)
        if (cached != null) return@withContext cached.mapNotNull {
            val time = it.substringBefore(':').toLongOrNull() ?: return@mapNotNull null
            val role = runCatching { LyricVocalRole.valueOf(it.substringAfter(':')) }.getOrNull() ?: return@mapNotNull null
            time to role
        }.toMap()
        if (offline || title.isBlank() || starts.size !in 2..1500 || seconds <= 0) return@withContext emptyMap()
        if (prefs.getLong("retry|" + key, 0) > System.currentTimeMillis()) return@withContext emptyMap()
        for (credit in credits(artist).take(4)) {
            currentCoroutineContext().ensureActive()
            if (AppleMusicLibraryStore.loadLocalOnlyMode(context)) return@withContext emptyMap()
            val url = "https://lyricsplus.binimum.org/v2/lyrics/get".toHttpUrl().newBuilder()
                .addQueryParameter("title", title).addQueryParameter("artist", credit)
                .addQueryParameter("duration", seconds.toString()).build()
            val matched = runCatching {
                client.newCall(Request.Builder().url(url).build()).execute().use { response ->
                    if (!response.isSuccessful) return@use emptyMap()
                    match(starts, parse(response.peekBody(1_000_000L).string(), title, artist, seconds))
                }
            }.getOrNull().orEmpty()
            if (matched.isNotEmpty()) {
                prefs.edit().putStringSet(key, matched.map { it.key.toString() + ":" + it.value.name }.toSet()).apply()
                return@withContext matched
            }
        }
        prefs.edit().putLong("retry|" + key, System.currentTimeMillis() + 900_000L).apply()
        emptyMap()
    }
}
