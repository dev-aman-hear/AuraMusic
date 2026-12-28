package com.aman.auramusic.online.player

import com.aman.auramusic.online.model.AudioSource
import com.aman.auramusic.online.model.OnlineSong
import java.text.Normalizer
import kotlin.math.abs
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

internal const val SMART_MATCH = "smart_match"
internal const val SMART_LOSSLESS = "smart_match_lossless"

private val separators = Regex("[^\\p{L}\\p{N}\\p{M}]+")
private val presentation = Regex("(?i)\\s*[\\[(](?:official (?:music )?(?:video|audio)|lyrics?|lyric video|official lyric video|audio only)[\\])]\\s*$")
private val artistSuffix = Regex("(?i)\\s+-\\s+topic$")
private val variants = setOf("live", "remix", "acoustic", "instrumental", "karaoke", "remastered", "remaster", "mono", "demo", "cover", "slowed", "nightcore", "sped", "clean", "explicit", "unplugged", "edit", "reprise", "reimagined", "extended", "reverb")
private val unknown = setOf("", "unknown", "unknown artist", "unknown title", "various artists", "untitled", "unknown album")
private fun normalizeLabel(text: String) = Normalizer.normalize(text, Normalizer.Form.NFKC).lowercase()
    .replace(separators, " ").trim()

private data class MatchKey(val title: String, val artist: String)
private fun OnlineSong.matchKey(): MatchKey? {
    if (durationSeconds !in 1..86400 || title.length > 512 || artist.length > 512 || album.length > 512) return null
    val name = normalizeLabel(title.trim().replace(presentation, ""))
    val by = normalizeLabel(artist.trim().replace(artistSuffix, ""))
    if (name in unknown || by in unknown) return null
    return MatchKey(name, by)
}

private fun OnlineSong.localLocation() = streamUrl.startsWith("content://media/") || streamUrl.startsWith("file:///") || streamUrl.startsWith('/')
private fun OnlineSong.albumKey() = normalizeLabel(album).takeUnless { it in unknown }.orEmpty()
private fun String.recordingVersion() = takeIf { split(' ').any { it in variants } }
internal fun OnlineSong.knownLossless() = format.uppercase() in setOf("FLAC", "ALAC", "WAV", "AIFF", "APE", "WV")

internal suspend fun selectReadableMatch(
    candidates: List<OnlineSong>, preferLossless: Boolean, inspect: suspend (OnlineSong) -> OnlineSong?
): OnlineSong? {
    var fallback: OnlineSong? = null
    for (candidate in candidates) {
        currentCoroutineContext().ensureActive()
        val readable = inspect(candidate) ?: continue
        if (!preferLossless || readable.knownLossless()) return readable
        if (fallback == null) fallback = readable
    }
    return fallback
}

internal class SmartMatchIndex(library: List<OnlineSong>) {
    private val byIdentity = buildMap<MatchKey, MutableList<OnlineSong>> {
        for (track in library) {
            if (track.source != AudioSource.LOCAL || !track.localLocation()) continue
            val key = track.matchKey() ?: continue
            getOrPut(key) { mutableListOf() }.add(track)
        }
    }

    fun candidates(song: OnlineSong, preferLossless: Boolean): List<OnlineSong> {
        if (song.source !in setOf(AudioSource.JIOSAAVN, AudioSource.YOUTUBE, AudioSource.SPOTIFY) ||
            song.extractorTier == "Offline Download" || song.localLocation()) return emptyList()
        val key = song.matchKey() ?: return emptyList()
        val available = byIdentity[key] ?: return emptyList()
        val album = song.albumKey()
        val versions = album.recordingVersion()
        val choices = available.filter { local ->
            abs(local.durationSeconds - song.durationSeconds) <= 2 && local.albumKey().recordingVersion() == versions
        }
        val exact = choices.filter { album.isNotBlank() && album == it.albumKey() }
        val pool = exact.ifEmpty { choices }
        if (pool.map { it.albumKey() }.filter { it.isNotEmpty() }.distinct().size > 1) return emptyList()
        return pool.sortedWith(compareByDescending<OnlineSong> { preferLossless && it.knownLossless() }
            .thenBy { abs(it.durationSeconds - song.durationSeconds) }.thenBy { it.id })
            .distinctBy { it.streamUrl }.take(5)
    }
}
