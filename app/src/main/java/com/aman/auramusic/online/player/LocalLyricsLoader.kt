package com.aman.auramusic.online.player

import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import com.aman.auramusic.online.lyrics.model.LyricsLine
import com.aman.auramusic.online.lyrics.model.LyricsWord
import com.aman.auramusic.online.lyrics.model.SongLyrics
import com.aman.auramusic.online.lyrics.parser.DuetTtml
import com.aman.auramusic.online.lyrics.parser.LrcParser
import com.aman.auramusic.online.model.OnlineSong
import com.google.gson.Gson
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.nio.charset.Charset
import java.security.MessageDigest

data class LyricsCacheStats(
    val cachedFiles: Int,
    val cachedBytes: Long,
    val customFiles: Int,
    val customBytes: Long
)

internal object LocalLyricsLoader {
    private const val CACHE_DIR = "lyrics_cache"
    private const val CUSTOM_DIR = "lyrics_imported"
    private const val MAX_CACHE_FILES = 250
    private const val MAX_CUSTOM_FILES = 300
    private const val MAX_LRC_BYTES = 512 * 1024
    private const val MAX_CACHE_JSON_BYTES = 4 * 1024 * 1024
    private const val MAX_TAG_SCAN_BYTES = 2 * 1024 * 1024
    private const val MAX_TAG_TEXT_BYTES = 256 * 1024
    private val LRC_TIME_REGEX = Regex("\\[(\\d{1,3}):([0-5]\\d)(?:\\.(\\d{1,3}))?]")
    private val METADATA_TAG_REGEX = Regex("\\[[a-zA-Z]{2,}:.*]")
    private val gson = Gson()
    private val cacheLock = Any()
    private val customLock = Any()

    fun <T> withCustomLyricsLock(block: () -> T): T = synchronized(customLock) { block() }

    fun saveToDiskCache(context: Context?, cacheKey: String, lyrics: SongLyrics) {
        if (context == null || lyrics.isEmpty) return
        synchronized(cacheLock) {
            runCatching {
                val dir = File(context.filesDir, CACHE_DIR).apply { if (!exists()) mkdirs() }
                val file = File(dir, "${hashKey(cacheKey)}.json")
                if (!writeAtomic(file, gson.toJson(lyrics))) return
                val files = dir.listFiles { entry ->
                    entry.isFile && entry.name.endsWith(".json")
                } ?: return
                if (files.size > MAX_CACHE_FILES) {
                    files.sortedBy { it.lastModified() }
                        .take(files.size - MAX_CACHE_FILES)
                        .forEach { runCatching { it.delete() } }
                }
            }
        }
    }

    fun loadFromDiskCache(context: Context?, cacheKey: String): SongLyrics? {
        if (context == null) return null
        return synchronized(cacheLock) {
            val file = File(File(context.filesDir, CACHE_DIR), "${hashKey(cacheKey)}.json")
            readValidatedLyricsFile(file)
        }
    }

    fun cacheStats(context: Context?): LyricsCacheStats {
        if (context == null) return LyricsCacheStats(0, 0L, 0, 0L)
        val (cachedFiles, cachedBytes) = dirStats(File(context.filesDir, CACHE_DIR))
        val (customFiles, customBytes) = dirStats(File(context.filesDir, CUSTOM_DIR))
        return LyricsCacheStats(
            cachedFiles = cachedFiles,
            cachedBytes = cachedBytes,
            customFiles = customFiles,
            customBytes = customBytes
        )
    }

    fun clearDiskCache(context: Context?): Long {
        if (context == null) return 0L
        return synchronized(cacheLock) {
            clearDirectory(File(context.filesDir, CACHE_DIR))
        }
    }

    fun importCustomLyrics(context: Context?, cacheKey: String, rawText: String): SongLyrics? {
        if (context == null || cacheKey.isBlank() || rawText.isBlank()) return null
        if (rawText.length > MAX_LRC_BYTES || rawText.toByteArray(Charsets.UTF_8).size > MAX_LRC_BYTES) return null
        val parsed = parseLyricsText(rawText, title = "", artist = "", durationSeconds = 0L)
            ?.takeIf { !it.isEmpty }
            ?: return null
        return synchronized(customLock) {
            runCatching {
                val dir = File(context.filesDir, CUSTOM_DIR).apply { if (!exists()) mkdirs() }
                val file = File(dir, "${hashKey(cacheKey)}.json")
                if (!file.isFile) {
                    val count = dir.listFiles { entry ->
                        entry.isFile && entry.name.endsWith(".json")
                    }?.size ?: 0
                    if (count >= MAX_CUSTOM_FILES) return@runCatching null
                }
                if (writeAtomic(file, gson.toJson(parsed))) parsed else null
            }.getOrNull()
        }
    }

    fun loadCustomLyrics(context: Context?, cacheKey: String): SongLyrics? {
        if (context == null || cacheKey.isBlank()) return null
        return synchronized(customLock) {
            val file = File(File(context.filesDir, CUSTOM_DIR), "${hashKey(cacheKey)}.json")
            readValidatedLyricsFile(file)
        }
    }

    fun hasCustomLyrics(context: Context?, cacheKey: String): Boolean {
        if (context == null || cacheKey.isBlank()) return false
        return File(File(context.filesDir, CUSTOM_DIR), "${hashKey(cacheKey)}.json").isFile
    }

    fun removeCustomLyrics(context: Context?, cacheKey: String): Boolean {
        if (context == null || cacheKey.isBlank()) return false
        return synchronized(customLock) {
            val file = File(File(context.filesDir, CUSTOM_DIR), "${hashKey(cacheKey)}.json")
            file.isFile && runCatching { file.delete() }.getOrDefault(false)
        }
    }

    fun clearCustomLyrics(context: Context?): Long {
        if (context == null) return 0L
        return synchronized(customLock) {
            clearDirectory(File(context.filesDir, CUSTOM_DIR))
        }
    }

    fun loadLocalLyrics(context: Context?, song: OnlineSong, cacheKey: String): SongLyrics? {
        song.syncedLyrics?.takeIf { !it.isEmpty }?.let { return it }
        song.lyrics?.takeIf { it.isNotBlank() }?.let { raw ->
            parseLyricsText(raw, song.title, song.artist, song.durationSeconds)?.let { return it }
        }
        if (context == null) return null

        loadCustomLyrics(context, cacheKey)?.let { return it }

        val source = song.streamUrl.trim()
        val resolvedPath = resolveFilePath(context, source)
        if (!resolvedPath.isNullOrBlank()) {
            readSidecarLrc(resolvedPath, song)?.let { return it }
        }
        loadFromDiskCache(context, cacheKey)?.let { return it }
        readEmbeddedLyrics(context, source, resolvedPath, song)?.let { return it }
        return null
    }

    fun parseLyricsText(
        raw: String,
        title: String,
        artist: String,
        durationSeconds: Long
    ): SongLyrics? {
        val cleaned = raw.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n').trim()
        if (cleaned.isBlank()) return null
        if (cleaned.startsWith("<") && cleaned.contains("<tt")) {
            return DuetTtml.parse(cleaned, title, artist, durationSeconds)
        }
        if (cleaned.contains(LRC_TIME_REGEX)) {
            val parsed = LrcParser.parse(cleaned, title, artist, durationSeconds)
            if (parsed.isSynced) return parsed
        }
        val plain = cleaned.lines()
            .filterNot { it.trim().matches(METADATA_TAG_REGEX) }
            .joinToString("\n")
            .trim()
        return if (plain.isBlank()) null else SongLyrics(
            trackName = title,
            artistName = artist,
            durationSeconds = durationSeconds,
            isSynced = false,
            plainLyrics = plain
        )
    }

    private fun readValidatedLyricsFile(file: File): SongLyrics? {
        if (!file.isFile || file.length() !in 1..MAX_CACHE_JSON_BYTES) return null
        return runCatching {
            val parsed = gson.fromJson(file.readText(Charsets.UTF_8), SongLyrics::class.java)
            val linesRaw = parsed?.lines as? List<*>
            val valid = parsed != null && linesRaw != null && linesRaw.all { item ->
                item is LyricsLine &&
                    @Suppress("SENSELESS_COMPARISON") (item.lineText != null) &&
                    (item.words as? List<*>)?.all { word ->
                        word is LyricsWord && @Suppress("SENSELESS_COMPARISON") (word.text != null)
                    } == true
            } && !parsed.isEmpty
            if (!valid) {
                runCatching { file.delete() }
                null
            } else {
                parsed
            }
        }.getOrNull()
    }

    private fun writeAtomic(target: File, content: String): Boolean {
        val parent = target.parentFile ?: return false
        if (!parent.exists() && !parent.mkdirs()) return false
        val temp = File(parent, "${target.name}.${System.nanoTime()}.tmp")
        return try {
            temp.writeText(content, Charsets.UTF_8)
            if (temp.renameTo(target)) {
                true
            } else {
                val backup = if (target.exists()) File(parent, "${target.name}.bak") else null
                if (backup != null) {
                    runCatching { backup.delete() }
                    if (!target.renameTo(backup)) {
                        runCatching { temp.delete() }
                        return false
                    }
                }
                val moved = temp.renameTo(target)
                if (moved) {
                    backup?.let { runCatching { it.delete() } }
                } else {
                    backup?.renameTo(target)
                    runCatching { temp.delete() }
                }
                moved
            }
        } catch (_: Exception) {
            runCatching { temp.delete() }
            false
        }
    }

    private fun dirStats(dir: File): Pair<Int, Long> {
        if (!dir.isDirectory) return 0 to 0L
        var count = 0
        var bytes = 0L
        dir.listFiles()?.forEach { file ->
            if (file.isFile && file.name.endsWith(".json")) {
                count++
                bytes += file.length()
            }
        }
        return count to bytes
    }

    private fun clearDirectory(dir: File): Long {
        if (!dir.isDirectory) return 0L
        var freed = 0L
        dir.listFiles()?.forEach { file ->
            if (file.isFile) {
                val size = file.length()
                if (runCatching { file.delete() }.getOrDefault(false)) {
                    freed += size
                }
            }
        }
        return freed
    }

    private fun resolveFilePath(context: Context, source: String): String? {
        if (source.isBlank()) return null
        if (source.startsWith("file://")) return Uri.parse(source).path
        if (source.startsWith("/")) return source
        if (source.startsWith("content://")) {
            return runCatching {
                context.contentResolver.query(
                    Uri.parse(source),
                    arrayOf(MediaStore.Audio.Media.DATA),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }
            }.getOrNull()
        }
        return null
    }

    private fun readSidecarLrc(audioPath: String, song: OnlineSong): SongLyrics? {
        return runCatching {
            val audioFile = File(audioPath)
            val parent = audioFile.parentFile ?: return null
            val base = audioFile.nameWithoutExtension
            val candidates = listOf(
                File(parent, "$base.ttml"),
                File(parent, "$base.TTML"),
                File(parent, "$base.lrc"),
                File(parent, "$base.LRC"),
                File(parent, "$base.txt")
            )
            candidates.firstNotNullOfOrNull { file ->
                if (!file.isFile || file.length() !in 1..MAX_LRC_BYTES) null
                else runCatching {
                    parseLyricsText(file.readText(Charsets.UTF_8), song.title, song.artist, song.durationSeconds)
                }.getOrNull()
            }
        }.getOrNull()
    }

    private fun readEmbeddedLyrics(
        context: Context,
        source: String,
        resolvedPath: String?,
        song: OnlineSong
    ): SongLyrics? {
        val raw = runCatching {
            val stream: InputStream? = when {
                !resolvedPath.isNullOrBlank() && File(resolvedPath).let { it.exists() && it.canRead() } ->
                    File(resolvedPath).inputStream()
                source.startsWith("content://") ->
                    context.contentResolver.openInputStream(Uri.parse(source))
                else -> null
            }
            stream?.use { input ->
                val buffered = BufferedInputStream(input)
                val header = readUpTo(buffered, MAX_TAG_SCAN_BYTES)
                if (header.size < 16) null else extractEmbeddedText(header)
            }
        }.getOrNull() ?: return null
        return parseLyricsText(raw, song.title, song.artist, song.durationSeconds)
    }

    private fun extractEmbeddedText(bytes: ByteArray): String? {
        return when {
            bytes[0] == 'I'.code.toByte() && bytes[1] == 'D'.code.toByte() && bytes[2] == '3'.code.toByte() ->
                parseId3v2Lyrics(bytes)
            bytes[0] == 'f'.code.toByte() && bytes[1] == 'L'.code.toByte() && bytes[2] == 'a'.code.toByte() && bytes[3] == 'C'.code.toByte() ->
                parseFlacLyrics(bytes)
            bytes[0] == 'O'.code.toByte() && bytes[1] == 'g'.code.toByte() && bytes[2] == 'g'.code.toByte() && bytes[3] == 'S'.code.toByte() ->
                parseOggOrOpusLyrics(bytes)
            bytes.size >= 8 && bytes.copyOfRange(4, 8).contentEquals("ftyp".toByteArray(Charsets.US_ASCII)) ->
                parseMp4Lyrics(bytes)
            else -> null
        }
    }

    private fun parseId3v2Lyrics(bytes: ByteArray): String? {
        if (bytes.size < 10) return null
        val version = bytes[3].toInt() and 0xFF
        val flags = bytes[5].toInt() and 0xFF
        val tagSize = synchsafeInt(bytes, 6)
        val end = (10 + tagSize).coerceAtMost(bytes.size)
        var pos = 10
        if ((flags and 0x40) != 0 && pos + 4 <= end) {
            val extSize = if (version == 4) synchsafeInt(bytes, pos) else bigEndianInt(bytes, pos)
            pos += extSize.coerceAtLeast(0)
        }
        val headerSize = if (version == 2) 6 else 10
        while (pos + headerSize <= end) {
            if (bytes[pos] == 0.toByte()) break
            val frameId = String(bytes, pos, if (version == 2) 3 else 4, Charsets.US_ASCII)
            val frameSize = when (version) {
                2 -> ((bytes[pos + 3].toInt() and 0xFF) shl 16) or
                    ((bytes[pos + 4].toInt() and 0xFF) shl 8) or
                    (bytes[pos + 5].toInt() and 0xFF)
                4 -> synchsafeInt(bytes, pos + 4)
                else -> bigEndianInt(bytes, pos + 4)
            }
            if (frameSize <= 0 || frameSize > MAX_TAG_TEXT_BYTES) break
            val bodyStart = pos + headerSize
            val bodyEnd = (bodyStart + frameSize).coerceAtMost(end)
            if (frameId == "USLT" || frameId == "ULT") {
                val decoded = decodeUsltFrame(bytes, bodyStart, bodyEnd)
                if (!decoded.isNullOrBlank()) return decoded
            }
            if (bodyEnd <= pos) break
            pos = bodyEnd
        }
        return null
    }

    private fun decodeUsltFrame(bytes: ByteArray, start: Int, end: Int): String? {
        if (start + 4 >= end) return null
        val encoding = bytes[start].toInt() and 0xFF
        var pos = start + 4
        val charset = when (encoding) {
            1 -> Charsets.UTF_16
            2 -> Charsets.UTF_16BE
            3 -> Charsets.UTF_8
            else -> Charsets.ISO_8859_1
        }
        val twoByteNull = encoding == 1 || encoding == 2
        if (twoByteNull) {
            while (pos + 1 < end) {
                if (bytes[pos] == 0.toByte() && bytes[pos + 1] == 0.toByte()) {
                    pos += 2
                    break
                }
                pos += 2
            }
        } else {
            while (pos < end) {
                if (bytes[pos] == 0.toByte()) {
                    pos += 1
                    break
                }
                pos += 1
            }
        }
        if (pos >= end) return null
        val textBytes = bytes.copyOfRange(pos, end)
        return String(textBytes, charset).trim('\u0000', ' ', '\n', '\r')
    }

    private fun parseFlacLyrics(bytes: ByteArray): String? {
        var pos = 4
        while (pos + 4 <= bytes.size) {
            val header = bytes[pos].toInt() and 0xFF
            val isLast = (header and 0x80) != 0
            val blockType = header and 0x7F
            val length = ((bytes[pos + 1].toInt() and 0xFF) shl 16) or
                ((bytes[pos + 2].toInt() and 0xFF) shl 8) or
                (bytes[pos + 3].toInt() and 0xFF)
            pos += 4
            if (length < 0 || pos + length > bytes.size) break
            if (blockType == 4) {
                parseVorbisComments(bytes, pos, pos + length)?.let { return it }
            }
            pos += length
            if (isLast) break
        }
        return null
    }

    private fun parseOggOrOpusLyrics(bytes: ByteArray): String? {
        val markers = listOf(
            "OpusTags".toByteArray(Charsets.US_ASCII),
            byteArrayOf(0x03, 'v'.code.toByte(), 'o'.code.toByte(), 'r'.code.toByte(), 'b'.code.toByte(), 'i'.code.toByte(), 's'.code.toByte())
        )
        for (marker in markers) {
            val idx = indexOf(bytes, marker, 0)
            if (idx >= 0) {
                val start = idx + marker.size
                parseVorbisComments(bytes, start, bytes.size)?.let { return it }
            }
        }
        return null
    }

    private fun parseVorbisComments(bytes: ByteArray, start: Int, end: Int): String? {
        var pos = start
        if (pos + 4 > end) return null
        val vendorLen = littleEndianInt(bytes, pos)
        pos += 4
        if (vendorLen < 0 || pos + vendorLen + 4 > end) return null
        pos += vendorLen
        val commentCount = littleEndianInt(bytes, pos).coerceIn(0, 512)
        pos += 4
        var fallback: String? = null
        repeat(commentCount) {
            if (pos + 4 > end) return fallback
            val len = littleEndianInt(bytes, pos)
            pos += 4
            if (len < 0 || len > MAX_TAG_TEXT_BYTES || pos + len > end) return fallback
            val comment = String(bytes, pos, len, Charsets.UTF_8)
            pos += len
            val eq = comment.indexOf('=')
            if (eq > 0) {
                val key = comment.substring(0, eq).uppercase()
                val value = comment.substring(eq + 1).trim()
                if (value.isNotBlank()) {
                    when (key) {
                        "SYNCEDLYRICS" -> return value
                        "LYRICS" -> if (value.contains(LRC_TIME_REGEX)) return value else fallback = fallback ?: value
                        "UNSYNCEDLYRICS", "UNSYNCED LYRICS" -> fallback = fallback ?: value
                    }
                }
            }
        }
        return fallback
    }

    private fun parseMp4Lyrics(bytes: ByteArray): String? {
        val marker = byteArrayOf(0xA9.toByte(), 'l'.code.toByte(), 'y'.code.toByte(), 'r'.code.toByte())
        val dataTag = "data".toByteArray(Charsets.US_ASCII)
        var searchFrom = 0
        while (searchFrom < bytes.size - 16) {
            val lyrIdx = indexOf(bytes, marker, searchFrom)
            if (lyrIdx < 0) return null
            val dataIdx = indexOf(bytes, dataTag, lyrIdx + 4, (lyrIdx + 64).coerceAtMost(bytes.size))
            if (dataIdx >= 4 && dataIdx + 12 <= bytes.size) {
                val atomSize = bigEndianInt(bytes, dataIdx - 4)
                val payloadStart = dataIdx + 12
                val payloadEnd = (dataIdx - 4 + atomSize).coerceAtMost(bytes.size)
                if (atomSize in 16..MAX_TAG_TEXT_BYTES && payloadStart < payloadEnd) {
                    val dataType = bigEndianInt(bytes, dataIdx + 4)
                    val charset: Charset = if (dataType == 2) Charsets.UTF_16BE else Charsets.UTF_8
                    val text = String(bytes, payloadStart, payloadEnd - payloadStart, charset).trim()
                    if (text.isNotBlank()) return text
                }
            }
            searchFrom = lyrIdx + 4
        }
        return null
    }

    private fun readUpTo(input: InputStream, maxBytes: Int): ByteArray {
        val out = ByteArrayOutputStream(minOf(64 * 1024, maxBytes))
        val buffer = ByteArray(16 * 1024)
        var remaining = maxBytes
        while (remaining > 0) {
            val read = input.read(buffer, 0, minOf(buffer.size, remaining))
            if (read <= 0) break
            out.write(buffer, 0, read)
            remaining -= read
        }
        return out.toByteArray()
    }

    private fun indexOf(haystack: ByteArray, needle: ByteArray, start: Int, end: Int = haystack.size): Int {
        val limit = (end - needle.size).coerceAtMost(haystack.size - needle.size)
        var i = start.coerceAtLeast(0)
        while (i <= limit) {
            var matched = true
            for (j in needle.indices) {
                if (haystack[i + j] != needle[j]) {
                    matched = false
                    break
                }
            }
            if (matched) return i
            i++
        }
        return -1
    }

    private fun synchsafeInt(b: ByteArray, off: Int): Int =
        ((b[off].toInt() and 0x7F) shl 21) or
            ((b[off + 1].toInt() and 0x7F) shl 14) or
            ((b[off + 2].toInt() and 0x7F) shl 7) or
            (b[off + 3].toInt() and 0x7F)

    private fun bigEndianInt(b: ByteArray, off: Int): Int =
        ((b[off].toInt() and 0xFF) shl 24) or
            ((b[off + 1].toInt() and 0xFF) shl 16) or
            ((b[off + 2].toInt() and 0xFF) shl 8) or
            (b[off + 3].toInt() and 0xFF)

    private fun littleEndianInt(b: ByteArray, off: Int): Int =
        (b[off].toInt() and 0xFF) or
            ((b[off + 1].toInt() and 0xFF) shl 8) or
            ((b[off + 2].toInt() and 0xFF) shl 16) or
            ((b[off + 3].toInt() and 0xFF) shl 24)

    private fun hashKey(key: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(key.toByteArray(Charsets.UTF_8))
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }
}
