package com.aman.auramusic.online.player

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.runInterruptible
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

private const val MAX_SCAN = 2 * 1024 * 1024
private const val MAX_FIELDS = 4096
private const val MAX_FIELD_BYTES = 1024

internal suspend fun readLocalReplayGain(context: Context, path: String): ReplayGainTags =
    runInterruptible(Dispatchers.IO) {
        try {
            val stream = when {
                path.startsWith("content://") -> context.contentResolver.openInputStream(Uri.parse(path))
                path.startsWith("file:///") -> Uri.parse(path).path?.let { File(it) }?.takeIf { it.isFile }?.inputStream()
                path.startsWith('/') -> File(path).takeIf { it.isFile }?.inputStream()
                else -> null
            }
            stream?.use { readReplayGainHeader(it) } ?: ReplayGainTags()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            ReplayGainTags()
        }
    }.also { currentCoroutineContext().ensureActive() }

internal fun readReplayGainHeader(input: InputStream): ReplayGainTags = try {
    HeaderReader(input).read()
} catch (_: IOException) {
    ReplayGainTags()
} catch (_: IllegalArgumentException) {
    ReplayGainTags()
}

private class HeaderReader(private val input: InputStream) {
    private var remaining = MAX_SCAN

    private fun bytes(count: Int): ByteArray {
        require(count in 0..remaining)
        remaining -= count
        val result = ByteArray(count)
        var offset = 0
        while (offset < count) {
            if (Thread.currentThread().isInterrupted) throw CancellationException()
            val size = input.read(result, offset, minOf(8192, count - offset))
            if (size <= 0) throw IOException("Truncated metadata")
            offset += size
        }
        return result
    }

    fun read(): ReplayGainTags {
        val magic = bytes(4)
        return when (String(magic, Charsets.ISO_8859_1)) {
            "fLaC" -> flac()
            "OggS" -> ogg()
            "ID3\u0003", "ID3\u0004" -> id3(magic[3].toInt())
            else -> ReplayGainTags()
        }
    }

    private fun flac(): ReplayGainTags {
        repeat(128) {
            val header = ByteBuffer.wrap(bytes(4)).int
            val length = header and 0xffffff
            if (((header ushr 24) and 127) == 4) return comments(bytes(length), 0)
            if (header < 0) return ReplayGainTags()
            require(length <= remaining)
            var left = length
            while (left > 0) left -= bytes(minOf(left, 8192)).size
        }
        return ReplayGainTags()
    }

    private fun ogg(): ReplayGainTags {
        val packet = ByteArrayOutputStream()
        var serial: Int? = null
        var marker: String? = null
        repeat(128) { page ->
            if (page != 0) require(String(bytes(4), Charsets.US_ASCII) == "OggS")
            val header = bytes(23)
            require(header[0].toInt() == 0 && (header[1].toInt() and 1 != 0) == (packet.size() > 0))
            val stream = ByteBuffer.wrap(header).getInt(10)
            require(serial == null || serial == stream)
            serial = stream
            val lengths = bytes(header[22].toInt() and 255)
            for (segment in lengths) {
                val size = segment.toInt() and 255
                packet.write(bytes(size))
                if (size == 255) continue
                val data = packet.toByteArray()
                val expected = marker
                if (expected != null) {
                    require(data.startsWithAscii(expected))
                    return comments(data, expected.length)
                }
                marker = when {
                    data.startsWithAscii("OpusHead") -> "OpusTags"
                    data.startsWithAscii("\u0001vorbis") -> "\u0003vorbis"
                    else -> return ReplayGainTags()
                }
                packet.reset()
            }
        }
        return ReplayGainTags()
    }

    private fun id3(version: Int): ReplayGainTags {
        val header = ByteBuffer.wrap(bytes(6))
        val flags = header.get(1).toInt()
        require(flags and 0x80 == 0)
        val tag = ByteBuffer.wrap(bytes(syncSafe(header.getInt(2))))
        if (flags and 0x40 != 0) {
            require(tag.remaining() >= 4)
            val size = tag.int
            val skip = if (version == 4) syncSafe(size) - 4 else size
            require(skip in 0..tag.remaining())
            tag.position(tag.position() + skip)
        }
        val fields = mutableListOf<Pair<String, String>>()
        for (index in 0 until MAX_FIELDS) {
            if (tag.remaining() < 10 || tag.get(tag.position()).toInt() == 0) break
            val id = tag.int
            val size = if (version == 4) syncSafe(tag.int) else tag.int
            val format = tag.short.toInt() and 255
            require(size in 1..tag.remaining())
            val start = tag.position()
            tag.position(start + size)
            if (id != 0x54585858 || format != 0 || size !in 3..MAX_FIELD_BYTES) continue
            val charset = when (tag.get(start).toInt()) {
                0 -> Charsets.ISO_8859_1
                1 -> Charsets.UTF_16
                2 -> Charsets.UTF_16BE
                3 -> Charsets.UTF_8
                else -> continue
            }
            val text = String(tag.array(), start + 1, size - 1, charset)
            val separator = text.indexOf('\u0000')
            if (separator > 0) {
                fields += text.take(separator) to text.substring(separator + 1).trimStart('\uFEFF').substringBefore('\u0000')
            }
        }
        return parseReplayGain(fields)
    }
}

private fun syncSafe(size: Int): Int {
    require(size and 0x80808080.toInt() == 0)
    return ((size ushr 24) shl 21) or (((size ushr 16) and 127) shl 14) or
        (((size ushr 8) and 127) shl 7) or (size and 127)
}

private fun ByteArray.startsWithAscii(prefix: String): Boolean =
    size >= prefix.length && prefix.indices.all { this[it].toInt() == prefix[it].code }

private fun comments(data: ByteArray, offset: Int): ReplayGainTags {
    val buffer = ByteBuffer.wrap(data, offset, data.size - offset).order(ByteOrder.LITTLE_ENDIAN)
    require(buffer.remaining() >= 8)
    val vendor = buffer.int
    require(vendor in 0..(buffer.remaining() - 4))
    buffer.position(buffer.position() + vendor)
    val count = buffer.int
    require(count in 0..MAX_FIELDS)
    val fields = mutableListOf<Pair<String, String>>()
    repeat(count) {
        require(buffer.remaining() >= 4)
        val length = buffer.int
        require(length in 0..buffer.remaining())
        if (length in 1..MAX_FIELD_BYTES) {
            val text = String(data, buffer.position(), length, Charsets.UTF_8)
            val separator = text.indexOf('=')
            if (separator > 0) fields += text.take(separator) to text.substring(separator + 1)
        }
        buffer.position(buffer.position() + length)
    }
    return parseReplayGain(fields)
}
