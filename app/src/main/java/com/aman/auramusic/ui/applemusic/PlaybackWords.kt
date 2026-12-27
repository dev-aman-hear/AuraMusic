package com.aman.auramusic.ui.applemusic

private val lyricToken = Regex("""\S+""")

/** Preserve enhanced LRC cues. For line-only LRC, estimate syllable time within the line. */
internal fun LyricLine.withPlaybackWords(): LyricLine {
    if (words.isNotEmpty() || isInstrumental || endMs <= startMs) return this
    val tokens = lyricToken.findAll(text).map { it.value }.toList()
    if (tokens.isEmpty()) return this
    val weights = tokens.map { token ->
        val letters = token.count { it.isLetterOrDigit() }.coerceIn(1, 10)
        3 + letters + if (token.last() in ",;:!?…") 2 else 0
    }
    val total = weights.sum()
    // Avoid stretching the last line across a long instrumental outro.
    val span = endMs - startMs
    val estimated = maxOf(1800L, total * 110L)
    val length = if (span - estimated >= 5000L) estimated else span
    if (length < total) return this
    var cumulative = 0L
    var cursor = startMs
    val timed = tokens.mapIndexed { index, token ->
        cumulative += weights[index]
        val next = startMs + length * cumulative / total
        LyricWord(cursor, next, token).also { cursor = next }
    }
    return copy(words = timed)
}
