package com.aman.auramusic.download

import android.content.Context
import com.aman.auramusic.download.data.DownloadDatabase
import com.aman.auramusic.download.data.DownloadEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class DownloadStateManager(context: Context) {

    private val dao = DownloadDatabase.getInstance(context).downloadDao()
    private val fileManager = DownloadFileManager(context)

    val allDownloads: Flow<List<DownloadEntity>> = dao.observeAll()

    val downloadsBySongId: Flow<Map<String, DownloadEntity>> =
        dao.observeAll().map { list -> list.associateBy { it.songId } }

    fun observeSongDownload(songId: String): Flow<DownloadEntity?> = dao.observeById(songId)

    suspend fun verifyCompletedFiles() = withContext(Dispatchers.IO) {
        val all = dao.getAll()
        for (entity in all) {
            if (entity.statusEnum() == DownloadStatus.COMPLETED && !fileManager.isLocalFilePresent(entity)) {
                dao.updateStatus(
                    entity.songId,
                    DownloadStatus.FILE_MISSING.name,
                    "Audio file was moved or deleted from storage."
                )
            }
        }
    }
}
