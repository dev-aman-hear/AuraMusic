package com.aman.auramusic.online.lyrics.parser

import com.aman.auramusic.online.lyrics.model.LyricsLine
import com.aman.auramusic.online.lyrics.model.LyricsWord
import com.aman.auramusic.online.lyrics.model.SongLyrics
import java.util.regex.Pattern

/**
 * High-performance parser for Standard and Enhanced (Word-Synced) LRC formats.
 * Compatible with LRCLIB, Apple Music timed text, and Spotify-style enhanced LRC.
 */
object LrcParser {

    private const val MAX_ABS_OFFSET_MS = 60_000L
    private const val DEFAULT_WORD_DURATION_MS = 500L
    private const val DEFAULT_LAST_LINE_DURATION_MS = 5_000L

    private val OFFSET_TAG_REGEX = Pattern.compile("^\\[offset:\\s*([+-]?\\d+)\\s*\\]$", Pattern.CASE_INSENSITIVE)
    private val METADATA_TAG_REGEX = Pattern.compile("^\\[[a-zA-Z]{2,}:.*\\]$")
    private val LEADING_TIMESTAMPS_REGEX = Pattern.compile("^((?:\\[\\d{1,3}:[0-5]\\d(?:\\.\\d{1,3})?\\]\\s*)+)(.*)$")
    private val SINGLE_TIMESTAMP_REGEX = Pattern.compile("\\[(\\d{1,3}):([0-5]\\d)(?:\\.(\\d{1,3}))?\\]")
    private val WORD_TAG_REGEX = Pattern.compile("<(\\d{1,3}):([0-5]\\d)(?:\\.(\\d{1,3}))?>([^<]*)")
    private val STRIP_TAGS_REGEX = Regex("<[^>]+>")

    private data class DraftWord(
        val text: String,
        val rawStartMs: Long,
        val rawExplicitEndMs: Long? = null
    )

    private data class DraftLine(
        val startMs: Long,
        val lineDeltaMs: Long,
        val lineText: String,
        val words: List<DraftWord>,
        val singerPrefix: String?
    )

    fun parse(
        lrcContent: String,
        trackName: String = "",
        artistName: String = "",
        durationSeconds: Long = 0L,
        plainLyrics: String? = null
    ): SongLyrics {
        val normalized = lrcContent.removePrefix("\uFEFF")
        if (normalized.isBlank()) {
            return SongLyrics(
                trackName = trackName,
                artistName = artistName,
                durationSeconds = durationSeconds,
                lines = emptyList(),
                isSynced = false,
                isWordSynced = false,
                plainLyrics = plainLyrics
            )
        }

        val rawLines = normalized.lines()
        var offsetMs = 0L
        for (raw in rawLines) {
            val trimmed = raw.trim()
            val offsetMatcher = OFFSET_TAG_REGEX.matcher(trimmed)
            if (offsetMatcher.matches()) {
                val parsed = offsetMatcher.group(1)?.toLongOrNull()
                if (parsed != null && parsed in -MAX_ABS_OFFSET_MS..MAX_ABS_OFFSET_MS) {
                    offsetMs = parsed
                }
            }
        }

        val draftLines = mutableListOf<DraftLine>()
        var hasWordTimings = false

        for (raw in rawLines) {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) continue
            if (METADATA_TAG_REGEX.matcher(trimmed).matches()) continue

            val lineMatcher = LEADING_TIMESTAMPS_REGEX.matcher(trimmed)
            if (!lineMatcher.matches()) continue

            val timestampPrefix = lineMatcher.group(1) ?: continue
            val content = lineMatcher.group(2)?.trim() ?: ""

            val rawLineStarts = mutableListOf<Long>()
            val tsMatcher = SINGLE_TIMESTAMP_REGEX.matcher(timestampPrefix)
            while (tsMatcher.find()) {
                val startMs = toTimestampMs(
                    tsMatcher.group(1),
                    tsMatcher.group(2),
                    tsMatcher.group(3)
                )
                rawLineStarts.add(startMs)
            }
            if (rawLineStarts.isEmpty()) continue

            val wordMatcher = WORD_TAG_REGEX.matcher(content)
            val draftWords = mutableListOf<DraftWord>()
            while (wordMatcher.find()) {
                val wStartMs = toTimestampMs(
                    wordMatcher.group(1),
                    wordMatcher.group(2),
                    wordMatcher.group(3)
                )
                val wText = wordMatcher.group(4)?.trim() ?: ""
                if (wText.isNotBlank()) {
                    draftWords.add(DraftWord(text = wText, rawStartMs = wStartMs))
                } else if (draftWords.isNotEmpty() && draftWords.last().rawExplicitEndMs == null) {
                    val lastIdx = draftWords.lastIndex
                    draftWords[lastIdx] = draftWords[lastIdx].copy(rawExplicitEndMs = wStartMs)
                }
            }

            val baseRawLineStart = rawLineStarts.minOrNull() ?: continue
            val leadingText = if (draftWords.isEmpty()) "" else content.substringBefore('<').trim()
            val isPrefixTag = leadingText.isNotEmpty() && (leadingText.endsWith(":") || leadingText.endsWith("：") || leadingText.startsWith("["))
            val singerPrefix = leadingText.takeIf { isPrefixTag }
            val lineWords = if (draftWords.isNotEmpty() && leadingText.isNotEmpty() && !isPrefixTag) {
                listOf(DraftWord(text = leadingText, rawStartMs = baseRawLineStart)) + draftWords
            } else {
                draftWords
            }

            if (lineWords.isNotEmpty()) {
                hasWordTimings = true
            }

            val cleanedText = if (lineWords.isNotEmpty()) {
                lineWords.joinToString(" ") { it.text }
            } else {
                content.replace(STRIP_TAGS_REGEX, "").trim()
            }

            for (rawStart in rawLineStarts) {
                val adjustedStart = (rawStart - offsetMs).coerceAtLeast(0L)
                draftLines.add(
                    DraftLine(
                        startMs = adjustedStart,
                        lineDeltaMs = rawStart - baseRawLineStart,
                        lineText = cleanedText,
                        words = lineWords,
                        singerPrefix = singerPrefix
                    )
                )
            }
        }

        if (draftLines.none { it.lineText.isNotBlank() }) {
            return SongLyrics(
                trackName = trackName,
                artistName = artistName,
                durationSeconds = durationSeconds,
                lines = emptyList(),
                isSynced = false,
                isWordSynced = false,
                plainLyrics = plainLyrics
            )
        }

        draftLines.sortBy { it.startMs }

        val finalizedLines = ArrayList<LyricsLine>(draftLines.size)
        for (i in draftLines.indices) {
            val current = draftLines[i]
            val endMs = if (i < draftLines.lastIndex) {
                draftLines[i + 1].startMs.coerceAtLeast(current.startMs)
            } else if (durationSeconds > 0L) {
                (durationSeconds * 1000L).coerceAtLeast(current.startMs)
            } else {
                current.startMs + DEFAULT_LAST_LINE_DURATION_MS
            }

            val words = if (current.words.isEmpty()) {
                emptyList()
            } else {
                buildFinalizedWords(current.words, current.lineDeltaMs, offsetMs, endMs)
            }

            finalizedLines.add(
                LyricsLine(
                    lineText = current.lineText,
                    startMs = current.startMs,
                    endMs = endMs,
                    words = words,
                    singerPrefix = current.singerPrefix
                )
            )
        }

        return SongLyrics(
            trackName = trackName,
            artistName = artistName,
            durationSeconds = durationSeconds,
            lines = finalizedLines,
            isSynced = finalizedLines.isNotEmpty(),
            isWordSynced = hasWordTimings,
            plainLyrics = plainLyrics
        )
    }

    private fun buildFinalizedWords(
        draftWords: List<DraftWord>,
        lineDeltaMs: Long,
        offsetMs: Long,
        lineEndMs: Long
    ): List<LyricsWord> {
        val result = ArrayList<LyricsWord>(draftWords.size)
        for (i in draftWords.indices) {
            val word = draftWords[i]
            val adjStart = (word.rawStartMs + lineDeltaMs - offsetMs).coerceAtLeast(0L)
            val adjExplicitEnd = word.rawExplicitEndMs?.let { (it + lineDeltaMs - offsetMs).coerceAtLeast(0L) }
            val adjEnd = if (i < draftWords.lastIndex) {
                val nextStart = (draftWords[i + 1].rawStartMs + lineDeltaMs - offsetMs).coerceAtLeast(0L)
                val candidate = adjExplicitEnd ?: nextStart
                if (nextStart > adjStart) candidate.coerceIn(adjStart + 1L, nextStart) else adjStart + 1L
            } else {
                val candidate = adjExplicitEnd ?: (adjStart + DEFAULT_WORD_DURATION_MS).coerceAtMost(lineEndMs)
                candidate.coerceAtLeast(adjStart + 1L)
            }
            result.add(LyricsWord(text = word.text, startMs = adjStart, endMs = adjEnd))
        }
        return result
    }

    private fun toTimestampMs(minRaw: String?, secRaw: String?, millisRaw: String?): Long {
        val min = minRaw?.toLongOrNull() ?: 0L
        val sec = secRaw?.toLongOrNull() ?: 0L
        val millis = parseMillis(millisRaw)
        return (min * 60L + sec) * 1000L + millis
    }

    private fun parseMillis(raw: String?): Long {
        if (raw.isNullOrEmpty()) return 0L
        val value = raw.take(3).toLongOrNull() ?: return 0L
        return when (raw.length) {
            1 -> value * 100L
            2 -> value * 10L
            else -> value
        }
    }
}
