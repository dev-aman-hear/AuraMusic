package com.aman.auramusic.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadPolicyTest {

    @Test
    fun `priority order moveToFront deduplicates rejects blanks and caps at max`() {
        assertEquals(emptyList<String>(), DownloadPriorityOrder.moveToFront(emptyList(), ""))
        assertEquals(listOf("b", "a", "c"), DownloadPriorityOrder.moveToFront(listOf("a", "", "b", " ", "a", "c"), "b"))
        assertEquals(listOf("d", "a", "b", "c"), DownloadPriorityOrder.moveToFront(listOf("a", "b", "c"), "d"))

        val full = (1..DownloadPriorityOrder.MAX_ITEMS).map { "id_$it" }
        val bumpedExisting = DownloadPriorityOrder.moveToFront(full, "id_200")
        assertEquals(DownloadPriorityOrder.MAX_ITEMS, bumpedExisting.size)
        assertEquals("id_200", bumpedExisting.first())
        assertEquals("id_199", bumpedExisting.last())

        val bumpedNew = DownloadPriorityOrder.moveToFront(full, "id_new")
        assertEquals(DownloadPriorityOrder.MAX_ITEMS, bumpedNew.size)
        assertEquals("id_new", bumpedNew.first())
        assertFalse(bumpedNew.contains("id_200"))
    }

    @Test
    fun `priority order moveUp moveDown and remove handle boundaries`() {
        val base = listOf("a", "b", "c")
        assertEquals(listOf("a", "b", "c"), DownloadPriorityOrder.moveUp(base, "a"))
        assertEquals(listOf("b", "a", "c"), DownloadPriorityOrder.moveUp(base, "b"))
        assertEquals(listOf("a", "c", "b"), DownloadPriorityOrder.moveUp(listOf("a", "b", "b", "c"), "c"))
        assertEquals(listOf("a", "b", "c"), DownloadPriorityOrder.moveUp(base, "missing"))

        assertEquals(listOf("a", "b", "c"), DownloadPriorityOrder.moveDown(base, "c"))
        assertEquals(listOf("b", "a", "c"), DownloadPriorityOrder.moveDown(base, "a"))
        assertEquals(listOf("a", "c", "b"), DownloadPriorityOrder.moveDown(base, "b"))
        assertEquals(listOf("a", "b", "c"), DownloadPriorityOrder.moveDown(base, "missing"))

        assertEquals(listOf("a", "c"), DownloadPriorityOrder.remove(listOf("a", "b", "b", "c", " "), "b"))
        assertEquals(listOf("a", "b", "c"), DownloadPriorityOrder.remove(base, ""))
    }

    @Test
    fun `priority order ordered preserves prioritized sequence and original tail order`() {
        data class Item(val id: String, val label: String)
        val items = listOf(
            Item("d", "D"),
            Item("b", "B"),
            Item("e", "E"),
            Item("a", "A"),
            Item("c", "C")
        )
        val sorted = DownloadPriorityOrder.ordered(items, listOf("c", "a", "c", " "), Item::id)
        assertEquals(listOf("c", "a", "d", "b", "e"), sorted.map(Item::id))
        assertEquals(items, DownloadPriorityOrder.ordered(items, emptyList(), Item::id))
    }

    @Test
    fun `priority order encode and decode round trip special ids safely and reject malformed input`() {
        val ids = listOf("a,b", "c\nd", "e\"f", "g", "g", "", "   ", "h\\i")
        val encoded = DownloadPriorityOrder.encode(ids)
        assertEquals(listOf("a,b", "c\nd", "e\"f", "g", "h\\i"), DownloadPriorityOrder.decode(encoded))

        assertEquals(emptyList<String>(), DownloadPriorityOrder.decode(null))
        assertEquals(emptyList<String>(), DownloadPriorityOrder.decode(""))
        assertEquals(emptyList<String>(), DownloadPriorityOrder.decode("not json"))
        assertEquals(listOf("x"), DownloadPriorityOrder.decode("""["x", null, 42, "", "x", {"a":1}]"""))

        val oversized = (1..250).map { "song_$it" }
        assertEquals(DownloadPriorityOrder.MAX_ITEMS, DownloadPriorityOrder.decode(DownloadPriorityOrder.encode(oversized)).size)
    }

    @Test
    fun `validateContentRange accepts matching 206 with exact total`() {
        val result = validateContentRange(
            statusCode = 206,
            contentRangeHeader = "bytes 500-999/1000",
            bodyLength = 500L,
            requestedOffset = 500L
        )
        assertEquals(RangeCheck.Append(expectedTotal = 1000L, exactLength = true), result)

        val unknownBodyLen = validateContentRange(
            statusCode = 206,
            contentRangeHeader = "BYTES 500-999/1000",
            bodyLength = -1L,
            requestedOffset = 500L
        )
        assertEquals(RangeCheck.Append(expectedTotal = 1000L, exactLength = true), unknownBodyLen)
    }

    @Test
    fun `validateContentRange handles wildcard total in 206`() {
        val withLength = validateContentRange(
            statusCode = 206,
            contentRangeHeader = "bytes 256-767/*",
            bodyLength = 512L,
            requestedOffset = 256L
        )
        assertEquals(RangeCheck.Append(expectedTotal = 768L, exactLength = false), withLength)

        val chunked = validateContentRange(
            statusCode = 206,
            contentRangeHeader = "bytes 256-767/*",
            bodyLength = -1L,
            requestedOffset = 256L
        )
        assertEquals(RangeCheck.Append(expectedTotal = -1L, exactLength = false), chunked)

        val mismatch = validateContentRange(
            statusCode = 206,
            contentRangeHeader = "bytes 256-767/*",
            bodyLength = 400L,
            requestedOffset = 256L
        )
        assertTrue(mismatch is RangeCheck.Reject)
    }

    @Test
    fun `validateContentRange rejects mismatched malformed or invalid 206 headers`() {
        assertTrue(validateContentRange(206, null, 500L, 500L) is RangeCheck.Reject)
        assertTrue(validateContentRange(206, "items 500-999/1000", 500L, 500L) is RangeCheck.Reject)
        assertTrue(validateContentRange(206, "bytes 0-999/1000", 1000L, 500L) is RangeCheck.Reject)
        assertTrue(validateContentRange(206, "bytes 600-500/1000", 100L, 600L) is RangeCheck.Reject)
        assertTrue(validateContentRange(206, "bytes 500-999/999", 500L, 500L) is RangeCheck.Reject)
        assertTrue(validateContentRange(206, "bytes 500-999/1000", 499L, 500L) is RangeCheck.Reject)
        assertTrue(validateContentRange(206, "bytes 0-499/1000", 500L, 0L) is RangeCheck.Reject)
    }

    @Test
    fun `validateContentRange handles 200 fallback 416 and other statuses`() {
        assertEquals(
            RangeCheck.Restart(expectedTotal = 2048L, exactLength = false),
            validateContentRange(200, null, 2048L, 512L)
        )
        assertEquals(
            RangeCheck.Restart(expectedTotal = -1L, exactLength = false),
            validateContentRange(200, null, -1L, 0L)
        )
        assertEquals(
            RangeCheck.Reject("HTTP 416 Range Not Satisfiable"),
            validateContentRange(416, "bytes */1000", 0L, 1000L)
        )
        assertEquals(
            RangeCheck.Reject("HTTP 503"),
            validateContentRange(503, null, -1L, 0L)
        )
        assertEquals(
            RangeCheck.Reject("HTTP 204"),
            validateContentRange(204, null, 0L, 0L)
        )
    }

    @Test
    fun `classifyPartFiles separates resumable and orphaned part files and ignores others`() {
        val classification = classifyPartFiles(
            fileNames = listOf(
                "active_1.audio.part",
                "orphan_1.audio.part",
                ".audio.part",
                "notes.txt",
                "active_2.audio.part",
                "active_1.m4a"
            ),
            activeSanitizedIds = setOf("active_1", "active_2", "")
        )
        assertEquals(listOf("active_1.audio.part", "active_2.audio.part"), classification.resumable)
        assertEquals(listOf("orphan_1.audio.part", ".audio.part"), classification.orphaned)
    }

    @Test
    fun `formatDownloadBytes formats zero bytes kb mb and gb with US locale`() {
        assertEquals("0 B", formatDownloadBytes(0L))
        assertEquals("0 B", formatDownloadBytes(-1024L))
        assertEquals("512 B", formatDownloadBytes(512L))
        assertEquals("1 KB", formatDownloadBytes(1024L))
        assertEquals("1023 KB", formatDownloadBytes(1024L * 1024L - 1L))
        assertEquals("1.0 MB", formatDownloadBytes(1024L * 1024L))
        assertEquals("1.5 MB", formatDownloadBytes(1536L * 1024L))
        assertEquals("1.00 GB", formatDownloadBytes(1024L * 1024L * 1024L))
        assertEquals("2.25 GB", formatDownloadBytes((2.25 * 1024 * 1024 * 1024).toLong()))
    }
}
