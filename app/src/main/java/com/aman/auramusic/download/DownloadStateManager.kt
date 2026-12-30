package com.aman.auramusic.download

import android.content.Context
import com.aman.auramusic.download.data.DownloadDatabase
import com.aman.auramusic.download.data.DownloadEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class DownloadStateManager(context: Context) {

    private val dao = DownloadDatabase.getInstance(context).downloadDao()
    private val fileManager = DownloadFileManager(context)

    val allDownloads: Flow<List<DownloadEntity>> = dao.observeAll()

    fun observeSongDownload(songId: String): Flow<DownloadEntity?> = dao.observeById(songId)

    suspend fun verifyCompletedFiles(checkIntegrity: Boolean = false): Int = withContext(Dispatchers.IO) {
        val all = dao.getAll()
        var flaggedCount = 0
        for (entity in all) {
            if (entity.statusEnum() != DownloadStatus.COMPLETED) continue
            if (!fileManager.isLocalFilePresent(entity)) {
                dao.updateStatus(
                    entity.songId,
                    DownloadStatus.FILE_MISSING.name,
                    "Audio file was moved or deleted from storage."
                )
                flaggedCount++
            } else if (checkIntegrity && !fileManager.isLocalFileReadableAndValid(entity)) {
                dao.updateStatus(
                    entity.songId,
                    DownloadStatus.FILE_MISSING.name,
                    "Audio file is corrupted or incomplete — tap retry."
                )
                flaggedCount++
            }
        }
        flaggedCount
    }
}
