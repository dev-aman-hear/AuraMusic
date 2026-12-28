package com.aman.auramusic.download

import android.content.Context
import com.aman.auramusic.download.data.DownloadDatabase
import com.aman.auramusic.download.data.DownloadEntity
import com.aman.auramusic.online.model.OnlineSong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class DownloadRepository(context: Context) {

    private val dao = DownloadDatabase.getInstance(context).downloadDao()
    val fileManager = DownloadFileManager(context)
    val sourceResolver by lazy {
        DownloadSourceResolver(bitrate = {
            context.getSharedPreferences("aura_download_storage", Context.MODE_PRIVATE).getInt("bitrate", 320).toString()
        })
    }

    suspend fun getById(songId: String): DownloadEntity? = withContext(Dispatchers.IO) {
        dao.getById(songId)
    }

    suspend fun getAll(): List<DownloadEntity> = withContext(Dispatchers.IO) {
        dao.getAll()
    }

    suspend fun getActiveOrQueued(): List<DownloadEntity> = withContext(Dispatchers.IO) {
        dao.getActiveOrQueued()
    }

    suspend fun markQueued(song: OnlineSong): DownloadEntity = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val entity = DownloadEntity(
            songId = song.id,
            title = song.title,
            artist = song.artist,
            album = song.album,
            artworkUrl = song.artworkUrl,
            sourceName = song.source.name,
            status = DownloadStatus.QUEUED.name,
            progressPercent = 0,
            downloadedBytes = 0L,
            totalBytes = 0L,
            errorMessage = null,
            createdAtMs = now,
            updatedAtMs = now
        )
        dao.upsert(entity)
        entity
    }

    suspend fun updateProgress(songId: String, progress: Int, downloadedBytes: Long, totalBytes: Long) =
        withContext(Dispatchers.IO) {
            dao.updateProgress(songId, progress, downloadedBytes, totalBytes)
        }

    suspend fun updateStatus(songId: String, status: DownloadStatus, errorMessage: String? = null) =
        withContext(Dispatchers.IO) {
            dao.updateStatus(songId, status.name, errorMessage)
        }

    suspend fun markCompleted(
        songId: String,
        localPathOrUri: String,
        extension: String,
        mimeType: String,
        sizeBytes: Long,
        durationMs: Long
    ) = withContext(Dispatchers.IO) {
        val existing = dao.getById(songId) ?: return@withContext
        val now = System.currentTimeMillis()
        dao.upsert(
            existing.copy(
                status = DownloadStatus.COMPLETED.name,
                progressPercent = 100,
                downloadedBytes = sizeBytes,
                totalBytes = sizeBytes,
                localPathOrUri = localPathOrUri,
                fileExtension = extension,
                mimeType = mimeType,
                durationMs = durationMs,
                completedAtMs = now,
                errorMessage = null,
                updatedAtMs = now
            )
        )
    }

    suspend fun deleteDownload(songId: String) = withContext(Dispatchers.IO) {
        val existing = dao.getById(songId)
        if (existing != null) {
            fileManager.deleteLocalFile(existing)
        }
        fileManager.deletePartFile(songId)
        dao.deleteById(songId)
    }
}
