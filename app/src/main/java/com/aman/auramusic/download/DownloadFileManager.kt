package com.aman.auramusic.download

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Environment
import androidx.documentfile.provider.DocumentFile
import com.aman.auramusic.download.data.DownloadEntity
import java.io.File
import java.io.FileInputStream

data class VerifiedMediaInfo(
    val sizeBytes: Long,
    val durationMs: Long,
    val mimeType: String
)

/**
 * Manages safe filenames, .part temporary files, media signature/metadata verification,
 * app-private Music/AuraMusic/ storage, and optional SAF tree URIs.
 */
class DownloadFileManager(private val context: Context) {

    private val prefs = context.getSharedPreferences("aura_download_storage", Context.MODE_PRIVATE)

    fun getDefaultDownloadDir(): File {
        val base = context.getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: context.filesDir
        return File(base, "AuraMusic").apply { mkdirs() }
    }

    fun getPartFile(songId: String): File {
        val partDir = File(context.cacheDir, "download_parts").apply { mkdirs() }
        return File(partDir, "${sanitizeId(songId)}.audio.part")
    }

    fun listPartFiles(): List<File> {
        val partDir = File(context.cacheDir, "download_parts")
        if (!partDir.exists()) return emptyList()
        return partDir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".audio.part") }
            ?.sortedBy { it.name }
            .orEmpty()
    }

    fun getPartDirUsage(): Pair<Int, Long> {
        val files = listPartFiles()
        val totalBytes = files.sumOf { runCatching { it.length() }.getOrDefault(0L) }
        return files.size to totalBytes
    }

    fun cleanupOrphanedPartFiles(keepSongIds: Set<String>): Pair<Int, Long> {
        val files = listPartFiles()
        if (files.isEmpty()) return 0 to 0L
        val activeSanitizedIds = keepSongIds.map { sanitizeId(it) }.toSet()
        val byName = files.associateBy { it.name }
        val classification = classifyPartFiles(files.map { it.name }, activeSanitizedIds)
        var deletedCount = 0
        var bytesFreed = 0L
        for (name in classification.orphaned) {
            val file = byName[name] ?: continue
            val size = runCatching { file.length() }.getOrDefault(0L)
            if (runCatching { file.delete() }.getOrDefault(false)) {
                deletedCount++
                bytesFreed += size
            }
        }
        return deletedCount to bytesFreed
    }

    fun deletePartFile(songId: String) {
        runCatching { getPartFile(songId).delete() }
    }

    fun setSafDirectoryUri(treeUri: Uri?) {
        if (treeUri == null) {
            prefs.edit().remove("saf_tree_uri").apply()
            return
        }
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
        prefs.edit().putString("saf_tree_uri", treeUri.toString()).apply()
    }

    fun getSafDirectoryUri(): Uri? {
        val raw = prefs.getString("saf_tree_uri", null) ?: return null
        return runCatching { Uri.parse(raw) }.getOrNull()
    }

    fun getSafDisplayName(): String? {
        val safUri = getSafDirectoryUri() ?: return null
        val treeName = try {
            DocumentFile.fromTreeUri(context, safUri)?.name?.takeIf { it.isNotBlank() }
        } catch (_: SecurityException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
        if (treeName != null) return treeName
        return try {
            safUri.lastPathSegment?.takeIf { it.isNotBlank() }
        } catch (_: SecurityException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    fun isSafWritable(): Boolean {
        val safUri = getSafDirectoryUri() ?: return false
        return try {
            val tree = DocumentFile.fromTreeUri(context, safUri)
            tree != null && tree.exists() && tree.canWrite()
        } catch (_: SecurityException) {
            false
        } catch (_: IllegalArgumentException) {
            false
        }
    }

    fun buildSafeFilename(artist: String, title: String, songId: String, extension: String): String {
        val cleanArtist = sanitizeSegment(artist.ifBlank { "Unknown Artist" }, 40)
        val cleanTitle = sanitizeSegment(title.ifBlank { "Unknown Track" }, 60)
        val cleanId = sanitizeId(songId).take(24)
        val cleanExt = extension.trim().lowercase().replace(Regex("[^a-z0-9]"), "").ifBlank { "m4a" }
        return "$cleanArtist - $cleanTitle [$cleanId].$cleanExt"
    }

    /**
     * Verifies a downloaded .part file is non-empty, matches expected length (if known),
     * has a valid audio signature (not HTML/JSON/text), and can be parsed by MediaMetadataRetriever.
     */
    fun verifyDownloadedFile(
        partFile: File,
        expectedContentLength: Long,
        fallbackMimeType: String,
        exactLength: Boolean = false
    ): Result<VerifiedMediaInfo> {
        if (!partFile.exists() || !partFile.isFile) {
            return Result.failure(IllegalStateException("Downloaded temp file does not exist."))
        }
        val size = partFile.length()
        if (size <= 0L) {
            return Result.failure(IllegalStateException("Downloaded file is empty (0 bytes)."))
        }
        if (expectedContentLength > 0L) {
            if (exactLength && size != expectedContentLength) {
                return Result.failure(IllegalStateException("Downloaded size mismatch ($size / $expectedContentLength bytes)."))
            }
            if (!exactLength && size < expectedContentLength) {
                return Result.failure(IllegalStateException("Incomplete download ($size / $expectedContentLength bytes)."))
            }
        }
        if (!hasValidAudioSignature(partFile)) {
            return Result.failure(IllegalStateException("Downloaded content is not a valid audio file (e.g. HTML/JSON error page)."))
        }

        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(partFile.absolutePath)
            val hasAudio = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val detectedMime = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
                ?.takeIf { it.startsWith("audio/") || it.startsWith("video/mp4") }
                ?: fallbackMimeType

            if (hasAudio == null && durationMs <= 0L) {
                Result.failure(IllegalStateException("Media file failed audio track verification."))
            } else {
                Result.success(VerifiedMediaInfo(sizeBytes = size, durationMs = durationMs, mimeType = detectedMime))
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Invalid media container: ${e.localizedMessage ?: "unreadable"}"))
        } finally {
            runCatching { retriever.release() }
        }
    }

    /**
     * Atomically promotes the verified .part file to the final destination
     * (SAF tree URI if configured, otherwise app-private Music/AuraMusic/).
     */
    fun commitPartFile(
        partFile: File,
        artist: String,
        title: String,
        songId: String,
        extension: String,
        mimeType: String
    ): Result<String> {
        val fileName = buildSafeFilename(artist, title, songId, extension)
        val safUri = getSafDirectoryUri()
        if (safUri != null) {
            val tree = try {
                DocumentFile.fromTreeUri(context, safUri)
            } catch (_: SecurityException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }
            if (tree != null && tree.canWrite()) {
                val existingDoc = runCatching { tree.findFile(fileName) }.getOrNull()
                val doc = runCatching { tree.createFile(mimeType.ifBlank { "audio/mp4" }, fileName) }.getOrNull()
                if (doc != null) {
                    val copied = runCatching {
                        context.contentResolver.openOutputStream(doc.uri)?.use { out ->
                            partFile.inputStream().use { input -> input.copyTo(out) }
                        } ?: error("Cannot open SAF output stream")
                    }
                    if (copied.isSuccess) {
                        if (existingDoc != null && existingDoc.uri != doc.uri) {
                            runCatching { existingDoc.delete() }
                            runCatching { doc.renameTo(fileName) }
                        }
                        partFile.delete()
                        return Result.success(doc.uri.toString())
                    } else {
                        runCatching { doc.delete() }
                    }
                }
            }
        }

        val destDir = getDefaultDownloadDir()
        val destFile = File(destDir, fileName)
        if (destFile.exists()) destFile.delete()
        val moved = partFile.renameTo(destFile)
        if (!moved) {
            val copied = runCatching {
                partFile.inputStream().use { input ->
                    destFile.outputStream().use { output -> input.copyTo(output) }
                }
            }
            if (copied.isFailure) {
                runCatching { destFile.delete() }
                return Result.failure(
                    copied.exceptionOrNull() ?: IllegalStateException("Failed to copy downloaded file to destination.")
                )
            }
            partFile.delete()
        }
        return Result.success(destFile.absolutePath)
    }

    fun isLocalFilePresent(entity: DownloadEntity): Boolean {
        val path = entity.localPathOrUri
        if (path.isBlank()) return false
        return if (path.startsWith("content://")) {
            val uri = runCatching { Uri.parse(path) }.getOrNull() ?: return false
            try {
                val doc = DocumentFile.fromSingleUri(context, uri)
                doc != null && doc.exists() && doc.canRead()
            } catch (_: SecurityException) {
                false
            } catch (_: IllegalArgumentException) {
                false
            }
        } else {
            val file = File(path)
            file.exists() && file.isFile && file.canRead() && file.length() > 0L
        }
    }

    fun isLocalFileReadableAndValid(entity: DownloadEntity): Boolean {
        val path = entity.localPathOrUri
        if (path.isBlank()) return false
        return if (path.startsWith("content://")) {
            val uri = runCatching { Uri.parse(path) }.getOrNull() ?: return false
            try {
                context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                    if (afd.length == 0L) return false
                    val header = ByteArray(16)
                    val read = afd.createInputStream().use { it.read(header) }
                    hasValidAudioSignature(header, read)
                } ?: false
            } catch (_: Exception) {
                false
            }
        } else {
            val file = File(path)
            file.exists() && file.isFile && file.canRead() && file.length() > 0L &&
                hasValidAudioSignature(file)
        }
    }

    fun resolvePlayableUri(entity: DownloadEntity): Uri? {
        if (!isLocalFilePresent(entity)) return null
        val path = entity.localPathOrUri
        return if (path.startsWith("content://")) {
            Uri.parse(path)
        } else {
            Uri.fromFile(File(path))
        }
    }

    fun deleteLocalFile(entity: DownloadEntity): Boolean {
        val path = entity.localPathOrUri
        if (path.isBlank()) return true
        return if (path.startsWith("content://")) {
            val uri = runCatching { Uri.parse(path) }.getOrNull() ?: return false
            try {
                DocumentFile.fromSingleUri(context, uri)?.delete() ?: false
            } catch (_: SecurityException) {
                false
            } catch (_: IllegalArgumentException) {
                false
            }
        } else {
            val file = File(path)
            if (!file.exists()) true else file.delete()
        }
    }

    companion object {
        fun sanitizeId(id: String): String =
            id.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "track" }

        fun sanitizeSegment(raw: String, maxLen: Int): String =
            raw.replace(Regex("[\\\\/:*?\"<>|\\x00-\\x1F]"), "_")
                .replace("..", "_")
                .trim()
                .take(maxLen)
                .ifBlank { "Unknown" }

        fun hasValidAudioSignature(file: File): Boolean {
            val header = ByteArray(16)
            val read = runCatching {
                FileInputStream(file).use { it.read(header) }
            }.getOrDefault(0)
            return hasValidAudioSignature(header, read)
        }

        fun hasValidAudioSignature(header: ByteArray, read: Int): Boolean {
            if (read < 4 || header.size < 4) return false
            val count = minOf(read, header.size, 16)

            val textPrefix = String(header, 0, count, Charsets.US_ASCII).trimStart()
            if (textPrefix.startsWith("<") || textPrefix.startsWith("{") || textPrefix.startsWith("[")) {
                return false
            }

            // MP4 / M4A: ....ftyp
            if (count >= 8 && header[4] == 'f'.code.toByte() && header[5] == 't'.code.toByte() &&
                header[6] == 'y'.code.toByte() && header[7] == 'p'.code.toByte()
            ) return true

            // ID3 MP3
            if (header[0] == 'I'.code.toByte() && header[1] == 'D'.code.toByte() && header[2] == '3'.code.toByte()) return true
            // Raw MPEG frame sync (0xFF 0xE0+)
            if ((header[0].toInt() and 0xFF) == 0xFF && (header[1].toInt() and 0xE0) == 0xE0) return true
            // FLAC
            if (header[0] == 'f'.code.toByte() && header[1] == 'L'.code.toByte() &&
                header[2] == 'a'.code.toByte() && header[3] == 'C'.code.toByte()
            ) return true
            // OGG / OPUS
            if (header[0] == 'O'.code.toByte() && header[1] == 'g'.code.toByte() &&
                header[2] == 'g'.code.toByte() && header[3] == 'S'.code.toByte()
            ) return true
            // WAV (RIFF)
            if (header[0] == 'R'.code.toByte() && header[1] == 'I'.code.toByte() &&
                header[2] == 'F'.code.toByte() && header[3] == 'F'.code.toByte()
            ) return true

            return false
        }
    }
}
