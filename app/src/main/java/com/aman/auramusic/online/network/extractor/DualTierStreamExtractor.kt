package com.aman.auramusic.online.network.extractor

import com.aman.auramusic.online.model.AudioSource
import com.aman.auramusic.online.model.OnlineSong
import com.aman.auramusic.online.network.piped.PipedService
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

/**
 * Dual-Tier Audio Stream Extraction Engine inspired by BitChord and InnerTubeX.
 *
 * Tier 1: Direct YouTube InnerTube Player API with rotated client signatures
 *         (ANDROID_VR Quest 3, ANDROID_MUSIC, IOS, WEB_REMIX) extracting direct Opus & AAC CDN streams.
 * Tier 2: Distributed failover stream resolvers (Piped/Invidious) when signature deciphering is required.
 */
class DualTierStreamExtractor(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build(),
    private val pipedFallback: PipedService = PipedService(client)
) {
    private val clientContexts = listOf(
        ClientProfile(
            name = "ANDROID_VR",
            clientName = "ANDROID_VR",
            clientVersion = "1.60.19",
            deviceModel = "Quest 3",
            extraHeaders = mapOf(
                "User-Agent" to "Mozilla/5.0 (Android 12; Mobile VR; Quest 3) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
            )
        ),
        ClientProfile(
            name = "ANDROID_MUSIC",
            clientName = "ANDROID_MUSIC",
            clientVersion = "6.20.51",
            extraHeaders = mapOf(
                "User-Agent" to "com.google.android.apps.youtube.music/6.20.51 (Linux; U; Android 13; en_US; Pixel 7)"
            )
        ),
        ClientProfile(
            name = "IOS",
            clientName = "IOS",
            clientVersion = "19.29.1",
            deviceModel = "iPhone16,2",
            extraHeaders = mapOf(
                "User-Agent" to "com.google.ios.youtube/19.29.1 (iPhone16,2; U; CPU iOS 17_5_1 like Mac OS X; en_US)"
            )
        ),
        ClientProfile(
            name = "WEB_REMIX",
            clientName = "WEB_REMIX",
            clientVersion = "1.20250601.01.00",
            extraHeaders = mapOf(
                "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36",
                "Referer" to "https://music.youtube.com/"
            )
        )
    )

    data class ClientProfile(
        val name: String,
        val clientName: String,
        val clientVersion: String,
        val deviceModel: String? = null,
        val extraHeaders: Map<String, String> = emptyMap()
    )

    private class StrategyHealth(
        var consecutiveFailures: Int = 0,
        var quarantinedUntilMs: Long = 0L
    )

    private val strategyHealthMap = ConcurrentHashMap<String, StrategyHealth>()

    internal fun isQuarantined(name: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        val health = strategyHealthMap[name] ?: return false
        return nowMs < health.quarantinedUntilMs
    }

    internal fun recordStrategySuccess(name: String) {
        strategyHealthMap.remove(name)
    }

    internal fun recordStrategyFailure(name: String, nowMs: Long = System.currentTimeMillis()) {
        val current = strategyHealthMap.getOrPut(name) { StrategyHealth() }
        synchronized(current) {
            current.consecutiveFailures += 1
            if (current.consecutiveFailures >= FAILURE_THRESHOLD) {
                val backoffMs = when {
                    current.consecutiveFailures >= 6 -> QUARANTINE_MAX_MS
                    current.consecutiveFailures >= 4 -> QUARANTINE_MID_MS
                    else -> QUARANTINE_BASE_MS
                }
                current.quarantinedUntilMs = nowMs + backoffMs
            }
        }
    }

    suspend fun resolveStream(song: OnlineSong): OnlineSong = withContext(Dispatchers.IO) {
        if (song.streamUrl.isNotBlank()) return@withContext song

        val healthyProfiles = clientContexts.filterNot { isQuarantined(it.name) }
        val orderedProfiles = healthyProfiles.ifEmpty { clientContexts }

        val hedgedResult = resolveHedged(song, orderedProfiles)
        if (hedgedResult != null && hedgedResult.streamUrl.isNotBlank()) {
            return@withContext hedgedResult
        }

        val tier2Result = pipedFallback.resolveAudioStream(song)
        if (tier2Result.streamUrl.isNotBlank()) {
            return@withContext tier2Result.copy(
                extractorTier = "Tier 2: Distributed Resolver",
                audioCodec = if (tier2Result.format.contains("Opus")) "Opus (160k)" else "AAC (128k)"
            )
        }

        song
    }

    private suspend fun resolveHedged(song: OnlineSong, profiles: List<ClientProfile>): OnlineSong? = coroutineScope {
        if (profiles.isEmpty()) return@coroutineScope null
        val results = Channel<OnlineSong?>(capacity = profiles.size)
        val jobs = profiles.mapIndexed { index, profile ->
            launch {
                if (index > 0) delay(index * HEDGE_STAGGER_MS)
                val res = queryInnerTubePlayer(song, profile)
                if (res != null && res.streamUrl.isNotBlank()) {
                    recordStrategySuccess(profile.name)
                } else {
                    recordStrategyFailure(profile.name)
                }
                results.trySend(res)
            }
        }
        var winner: OnlineSong? = null
        try {
            var received = 0
            while (received < profiles.size && winner == null) {
                val candidate = results.receive()
                received++
                if (candidate != null && candidate.streamUrl.isNotBlank()) {
                    winner = candidate
                }
            }
        } finally {
            jobs.forEach { it.cancel() }
            results.close()
        }
        winner
    }

    private companion object {
        const val FAILURE_THRESHOLD = 2
        const val QUARANTINE_BASE_MS = 5L * 60L * 1000L
        const val QUARANTINE_MID_MS = 15L * 60L * 1000L
        const val QUARANTINE_MAX_MS = 30L * 60L * 1000L
        const val HEDGE_STAGGER_MS = 450L
    }

    internal fun buildPlayerPayload(videoId: String, profile: ClientProfile): String {
        val clientObj = JsonObject().apply {
            addProperty("clientName", profile.clientName)
            addProperty("clientVersion", profile.clientVersion)
            addProperty("hl", "en")
            addProperty("gl", "US")
            if (profile.deviceModel != null) {
                addProperty("deviceModel", profile.deviceModel)
            }
        }
        val contextObj = JsonObject().apply {
            add("client", clientObj)
        }
        return JsonObject().apply {
            add("context", contextObj)
            addProperty("videoId", videoId)
        }.toString()
    }

    private suspend fun queryInnerTubePlayer(song: OnlineSong, profile: ClientProfile): OnlineSong? {
        val body = buildPlayerPayload(song.id, profile)
            .toRequestBody("application/json; charset=utf-8".toMediaTypeOrNull())
        val requestBuilder = Request.Builder()
            .url("https://music.youtube.com/youtubei/v1/player?prettyPrint=false")
            .post(body)
            .header("Content-Type", "application/json")

        profile.extraHeaders.forEach { (k, v) -> requestBuilder.header(k, v) }
        val call = client.newCall(requestBuilder.build())

        return suspendCancellableCoroutine { cont ->
            cont.invokeOnCancellation { runCatching { call.cancel() } }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (cont.isActive) cont.resume(null)
                }

                override fun onResponse(call: Call, response: Response) {
                    val parsed = response.use { resp ->
                        if (!resp.isSuccessful) {
                            if (resp.code == 403 || resp.code == 429) {
                                recordStrategyFailure(profile.name)
                            }
                            return@use null
                        }
                        val jsonString = resp.body?.string() ?: return@use null
                        parsePlayerResponse(jsonString, song, profile.name)
                    }
                    if (cont.isActive) cont.resume(parsed)
                }
            })
        }
    }

    internal fun parsePlayerResponse(jsonString: String, song: OnlineSong, clientName: String): OnlineSong? {
        return try {
            val root = JsonParser.parseString(jsonString).asJsonObject
            val playabilityStatus = root.getAsJsonObject("playabilityStatus")?.get("status")?.asString
            if (playabilityStatus != null && !playabilityStatus.equals("OK", ignoreCase = true)) {
                return null
            }
            val streamingData = root.getAsJsonObject("streamingData") ?: return null
            val adaptiveFormats = streamingData.getAsJsonArray("adaptiveFormats") ?: return null

            var bestUrl = ""
            var bestBitrate = 0
            var mime = "audio/webm"
            var formatLabel = "Opus"
            var bestIsOriginal = false

            for (elem in adaptiveFormats) {
                val format = elem.asJsonObject
                val mimeType = format.get("mimeType")?.asString ?: ""
                if (mimeType.startsWith("audio/")) {
                    val url = format.get("url")?.asString ?: ""
                    val bitrate = format.get("bitrate")?.asInt ?: 0
                    val audioTrack = format.getAsJsonObject("audioTrack")
                    val isAutoDubbed = audioTrack?.get("isAutoDubbed")?.asBoolean == true
                    val isOriginal = !isAutoDubbed

                    val betterTrack = (isOriginal && !bestIsOriginal) ||
                        (isOriginal == bestIsOriginal && bitrate > bestBitrate)
                    if (url.isNotBlank() && betterTrack) {
                        bestIsOriginal = isOriginal
                        bestBitrate = bitrate
                        bestUrl = url
                        mime = mimeType
                        formatLabel = if (mimeType.contains("webm")) "WebM/Opus" else "M4A/AAC"
                    }
                }
            }

            if (bestUrl.isNotBlank()) {
                val bitrateKbps = if (bestBitrate > 0) "${bestBitrate / 1000} kbps" else "160 kbps"
                song.copy(
                    streamUrl = bestUrl,
                    bitrate = bitrateKbps,
                    format = formatLabel,
                    extractorTier = "Tier 1: InnerTube ($clientName)",
                    audioCodec = if (formatLabel.contains("Opus")) "Opus ($bitrateKbps)" else "AAC ($bitrateKbps)"
                )
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }
}
