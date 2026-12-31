package com.aman.auramusic.download

import org.json.JSONArray
import java.util.Locale

private const val PART_FILE_SUFFIX = ".audio.part"
private val CONTENT_RANGE_REGEX = Regex("""^bytes\s+(\d+)-(\d+)/(\d+|\*)$""", RegexOption.IGNORE_CASE)

object DownloadPriorityOrder {
    const val MAX_ITEMS = 200

    fun moveToFront(ids: List<String>, id: String): List<String> {
        val normalized = normalize(ids)
        if (id.isBlank()) return normalized
        return (listOf(id) + normalized.filterNot { it == id }).take(MAX_ITEMS)
    }

    fun moveUp(ids: List<String>, id: String): List<String> {
        val normalized = normalize(ids).toMutableList()
        if (id.isBlank()) return normalized
        val index = normalized.indexOf(id)
        if (index <= 0) return normalized
        val prev = normalized[index - 1]
        normalized[index - 1] = normalized[index]
        normalized[index] = prev
        return normalized
    }

    fun moveDown(ids: List<String>, id: String): List<String> {
        val normalized = normalize(ids).toMutableList()
        if (id.isBlank()) return normalized
        val index = normalized.indexOf(id)
        if (index < 0 || index >= normalized.lastIndex) return normalized
        val next = normalized[index + 1]
        normalized[index + 1] = normalized[index]
        normalized[index] = next
        return normalized
    }

    fun remove(ids: List<String>, id: String): List<String> {
        val normalized = normalize(ids)
        if (id.isBlank()) return normalized
        return normalized.filterNot { it == id }
    }

    fun <T> ordered(items: List<T>, priorityIds: List<String>, idOf: (T) -> String): List<T> {
        val rank = normalize(priorityIds).withIndex().associate { (index, id) -> id to index }
        if (rank.isEmpty()) return items
        return items.sortedBy { rank[idOf(it)] ?: Int.MAX_VALUE }
    }

    fun encode(ids: List<String>): String {
        val array = JSONArray()
        normalize(ids).forEach { array.put(it) }
        return array.toString()
    }

    fun decode(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        val array = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        val decoded = ArrayList<String>(minOf(array.length(), MAX_ITEMS))
        for (i in 0 until array.length()) {
            val value = array.opt(i) as? String ?: continue
            decoded.add(value)
        }
        return normalize(decoded)
    }

    private fun normalize(ids: List<String>): List<String> {
        val seen = LinkedHashSet<String>()
        for (id in ids) {
            if (id.isBlank()) continue
            seen.add(id)
            if (seen.size >= MAX_ITEMS) break
        }
        return seen.toList()
    }
}

sealed interface RangeCheck {
    data class Append(val expectedTotal: Long, val exactLength: Boolean) : RangeCheck
    data class Restart(val expectedTotal: Long, val exactLength: Boolean) : RangeCheck
    data class Reject(val reason: String) : RangeCheck
}

fun validateContentRange(
    statusCode: Int,
    contentRangeHeader: String?,
    bodyLength: Long,
    requestedOffset: Long
): RangeCheck {
    if (statusCode == 416) {
        return RangeCheck.Reject("HTTP 416 Range Not Satisfiable")
    }
    if (statusCode == 200) {
        return RangeCheck.Restart(expectedTotal = bodyLength, exactLength = false)
    }
    if (statusCode != 206) {
        return RangeCheck.Reject("HTTP $statusCode")
    }
    if (requestedOffset <= 0L) {
        return RangeCheck.Reject("Unexpected HTTP 206 without positive resume offset")
    }
    val header = contentRangeHeader?.trim().orEmpty()
    val match = CONTENT_RANGE_REGEX.matchEntire(header)
        ?: return RangeCheck.Reject("Invalid or missing Content-Range header: ${contentRangeHeader ?: "none"}")

    val start = match.groupValues[1].toLongOrNull()
        ?: return RangeCheck.Reject("Invalid Content-Range start: $header")
    val end = match.groupValues[2].toLongOrNull()
        ?: return RangeCheck.Reject("Invalid Content-Range end: $header")
    val totalToken = match.groupValues[3]

    if (start != requestedOffset) {
        return RangeCheck.Reject("Content-Range start $start does not match requested offset $requestedOffset")
    }
    if (end < start) {
        return RangeCheck.Reject("Content-Range end $end is less than start $start")
    }
    val span = end - start
    if (span == Long.MAX_VALUE) {
        return RangeCheck.Reject("Content-Range span overflow: $header")
    }
    val rangeLength = span + 1L

    if (totalToken != "*") {
        val total = totalToken.toLongOrNull()
            ?: return RangeCheck.Reject("Invalid Content-Range total: $header")
        if (total <= end) {
            return RangeCheck.Reject("Content-Range total $total must be greater than end $end")
        }
        if (bodyLength > 0L && bodyLength != rangeLength) {
            return RangeCheck.Reject("Response length $bodyLength does not match Content-Range length $rangeLength")
        }
        return RangeCheck.Append(expectedTotal = total, exactLength = true)
    }

    if (bodyLength > 0L && bodyLength != rangeLength) {
        return RangeCheck.Reject("Response length $bodyLength does not match Content-Range length $rangeLength")
    }
    val expectedTotal = if (bodyLength > 0L && requestedOffset <= Long.MAX_VALUE - bodyLength) {
        requestedOffset + bodyLength
    } else {
        -1L
    }
    return RangeCheck.Append(expectedTotal = expectedTotal, exactLength = false)
}

data class PartFileClassification(
    val orphaned: List<String>,
    val resumable: List<String>
)

fun classifyPartFiles(
    fileNames: List<String>,
    activeSanitizedIds: Set<String>
): PartFileClassification {
    val orphaned = mutableListOf<String>()
    val resumable = mutableListOf<String>()
    for (fileName in fileNames) {
        if (!fileName.endsWith(PART_FILE_SUFFIX)) continue
        val sanitizedId = fileName.removeSuffix(PART_FILE_SUFFIX)
        if (sanitizedId.isNotEmpty() && sanitizedId in activeSanitizedIds) {
            resumable.add(fileName)
        } else {
            orphaned.add(fileName)
        }
    }
    return PartFileClassification(orphaned = orphaned, resumable = resumable)
}

fun formatDownloadBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    if (bytes < 1024L) return "$bytes B"
    val mbBase = 1024L * 1024L
    if (bytes < mbBase) return "${bytes / 1024L} KB"
    val gbBase = mbBase * 1024L
    if (bytes < gbBase) return String.format(Locale.US, "%.1f MB", bytes / mbBase.toDouble())
    return String.format(Locale.US, "%.2f GB", bytes / gbBase.toDouble())
}
