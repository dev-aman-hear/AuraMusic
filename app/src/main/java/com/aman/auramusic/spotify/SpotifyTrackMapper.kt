/*
 * Adapted from Exhale (GPL-3.0). Copyright and license notices preserved.
 * Thread-safe bigram similarity + duration scoring for mapping Spotify tracks to Aura Music catalog.
 */
package com.aman.auramusic.spotify

import kotlin.math.abs

class SpotifyTrackMapper {
    private val featPattern = Regex("""\(feat\..*?\)""")
    private val ftPattern = Regex("""\(ft\..*?\)""")
    private val bracketPattern = Regex("""\[.*?]""")
    private val remasterPattern = Regex("""\(.*?remaster.*?\)""", RegexOption.IGNORE_CASE)
    private val remixPattern = Regex("""\(.*?remix.*?\)""", RegexOption.IGNORE_CASE)
    private val nonAlnumPattern = Regex("""[^a-z0-9\s]""")
    private val multiSpacePattern = Regex("""\s+""")

    private val cacheLock = Any()
    private val normalizeCache = object : LinkedHashMap<String, String>(CACHE_MAX_SIZE, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean =
            size > CACHE_MAX_SIZE
    }
    private val bigramCache = object : LinkedHashMap<String, Set<String>>(CACHE_MAX_SIZE, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Set<String>>?): Boolean =
            size > CACHE_MAX_SIZE
    }

    data class PrecomputedTrack(
        val normalizedTitle: String,
        val titleBigrams: Set<String>,
        val normalizedArtist: String,
        val artistBigrams: Set<String>,
        val durationMs: Long
    )

    fun buildSearchQuery(track: SpotifyTrack): String {
        val artist = track.artistNames.firstOrNull().orEmpty()
        return if (artist.isBlank()) track.name else "$artist ${track.name}"
    }

    fun precompute(title: String, artist: String, durationMs: Long): PrecomputedTrack {
        val normTitle = cachedNormalize(title)
        val normArtist = cachedNormalize(artist)
        return PrecomputedTrack(
            normalizedTitle = normTitle,
            titleBigrams = cachedBigrams(normTitle),
            normalizedArtist = normArtist,
            artistBigrams = cachedBigrams(normArtist),
            durationMs = durationMs
        )
    }

    fun matchScore(
        spotifyTitle: String,
        spotifyArtist: String,
        spotifyDurationMs: Long,
        candidateTitle: String,
        candidateArtist: String,
        candidateDurationSec: Long?
    ): Double = matchScorePrecomputed(
        precomputed = precompute(spotifyTitle, spotifyArtist, spotifyDurationMs),
        candidateTitle = candidateTitle,
        candidateArtist = candidateArtist,
        candidateDurationSec = candidateDurationSec
    )

    fun matchScorePrecomputed(
        precomputed: PrecomputedTrack,
        candidateTitle: String,
        candidateArtist: String,
        candidateDurationSec: Long?
    ): Double {
        val normCandidateTitle = cachedNormalize(candidateTitle)
        val normCandidateArtist = cachedNormalize(candidateArtist)
        val titleScore = bigramSimilarity(
            precomputed.normalizedTitle,
            precomputed.titleBigrams,
            normCandidateTitle,
            cachedBigrams(normCandidateTitle)
        )
        val artistScore = bigramSimilarity(
            precomputed.normalizedArtist,
            precomputed.artistBigrams,
            normCandidateArtist,
            cachedBigrams(normCandidateArtist)
        )
        val durScore = durationScore(precomputed.durationMs, candidateDurationSec)
        return titleScore * TITLE_WEIGHT + artistScore * ARTIST_WEIGHT + durScore * DURATION_WEIGHT
    }

    private fun durationScore(spotifyDurationMs: Long, candidateDurationSec: Long?): Double {
        if (spotifyDurationMs <= 0L || candidateDurationSec == null || candidateDurationSec <= 0L) return 0.5
        val diffSec = abs((spotifyDurationMs / 1000L) - candidateDurationSec)
        return when {
            diffSec <= 3 -> 1.0
            diffSec <= 10 -> 0.8
            diffSec <= 25 -> 0.5
            diffSec <= 45 -> 0.2
            else -> 0.0
        }
    }

    private fun cachedNormalize(input: String): String = synchronized(cacheLock) {
        normalizeCache[input] ?: normalize(input).also { normalizeCache[input] = it }
    }

    private fun cachedBigrams(normalized: String): Set<String> = synchronized(cacheLock) {
        bigramCache[normalized] ?: buildBigrams(normalized).also { bigramCache[normalized] = it }
    }

    private fun normalize(input: String): String = input.lowercase()
        .replace(featPattern, " ")
        .replace(ftPattern, " ")
        .replace(bracketPattern, " ")
        .replace(remasterPattern, " ")
        .replace(remixPattern, " ")
        .replace(nonAlnumPattern, " ")
        .replace(multiSpacePattern, " ")
        .trim()

    private fun buildBigrams(text: String): Set<String> {
        if (text.length < 2) return if (text.isEmpty()) emptySet() else setOf(text)
        val set = HashSet<String>(text.length)
        for (i in 0 until text.length - 1) {
            set.add(text.substring(i, i + 2))
        }
        return set
    }

    private fun bigramSimilarity(a: String, aBigrams: Set<String>, b: String, bBigrams: Set<String>): Double {
        if (a.isEmpty() || b.isEmpty()) return 0.0
        if (a == b) return 1.0
        if (aBigrams.isEmpty() || bBigrams.isEmpty()) return 0.0
        val intersection = aBigrams.count { it in bBigrams }
        return (2.0 * intersection) / (aBigrams.size + bBigrams.size).toDouble()
    }

    companion object {
        const val MIN_ACCEPTABLE_SCORE = 0.65
        const val EARLY_EXIT_THRESHOLD = 0.95
        private const val CACHE_MAX_SIZE = 256
        private const val TITLE_WEIGHT = 0.45
        private const val ARTIST_WEIGHT = 0.35
        private const val DURATION_WEIGHT = 0.20
    }
}
