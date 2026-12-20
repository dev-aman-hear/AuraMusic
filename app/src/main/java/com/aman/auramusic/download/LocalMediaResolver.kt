package com.aman.auramusic.download

import android.content.Context
import android.net.Uri
import com.aman.auramusic.download.data.DownloadDatabase
import com.aman.auramusic.download.data.DownloadEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Single authoritative local media resolver for downloaded tracks.
 * Handles both File paths and SAF content:// URIs and detects FILE_MISSING.
 */
class LocalMediaResolver(context: Context) {

    private val dao = DownloadDatabase.getInstance(context).downloadDao()
    private val fileManager = DownloadFileManager(context)

    suspend fun resolveLocalUri(songId: String): Uri? = withContext(Dispatchers.IO) {
        val entity = dao.getById(songId) ?: return@withContext null
        if (entity.statusEnum() != DownloadStatus.COMPLETED) return@withContext null
        val uri = fileManager.resolvePlayableUri(entity)
        if (uri == null) {
            dao.updateStatus(songId, DownloadStatus.FILE_MISSING.name, "Downloaded audio file is missing on storage.")
        }
        uri
    }

    suspend fun verifyEntityFile(entity: DownloadEntity): Boolean = withContext(Dispatchers.IO) {
        if (entity.statusEnum() != DownloadStatus.COMPLETED) return@withContext false
        val ok = fileManager.isLocalFilePresent(entity)
        if (!ok) {
            dao.updateStatus(entity.songId, DownloadStatus.FILE_MISSING.name, "File missing or unreadable.")
        }
        ok
    }
}
