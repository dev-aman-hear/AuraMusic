package com.aman.auramusic.download

import android.content.Context
import android.net.Uri
import com.aman.auramusic.download.data.DownloadEntity
import com.aman.auramusic.online.model.OnlineSong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

class DownloadCoordinator(context: Context) {

    private val repository = DownloadRepository(context)
    private val queueManager = DownloadQueueManager(context)
    val stateManager = DownloadStateManager(context)
    val localResolver = LocalMediaResolver(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val allDownloads: Flow<List<DownloadEntity>> = stateManager.allDownloads
    val downloadsBySongId: Flow<Map<String, DownloadEntity>> = stateManager.downloadsBySongId

    fun recoverAndVerifyOnStartup() {
        scope.launch {
            stateManager.verifyCompletedFiles()
            queueManager.recoverInterruptedDownloads()
        }
    }

    suspend fun requestDownload(song: OnlineSong): kotlin.Result<String> {
        val existing = repository.getById(song.id)
        if (existing != null) {
            when (existing.statusEnum()) {
                DownloadStatus.COMPLETED -> {
                    if (repository.fileManager.isLocalFilePresent(existing)) {
                        return kotlin.Result.success("Already downloaded")
                    }
                }
                DownloadStatus.QUEUED, DownloadStatus.DOWNLOADING -> {
                    return kotlin.Result.success("Already in download queue")
                }
                else -> Unit
            }
        }

        // Check source authorization up front so unsupported sources (e.g. YouTube Music)
        // get an honest message immediately instead of queueing a doomed job.
        return when (val src = repository.sourceResolver.resolveForDownload(song)) {
            is DownloadSourceResult.Authorized -> {
                repository.markQueued(song)
                queueManager.enqueue(song)
                kotlin.Result.success("Queued ${song.title} for download")
            }
            is DownloadSourceResult.AlreadyLocal -> {
                kotlin.Result.failure(IllegalStateException("Track is already on your device."))
            }
            is DownloadSourceResult.Unsupported -> {
                kotlin.Result.failure(IllegalStateException(src.reason))
            }
            is DownloadSourceResult.Error -> {
                kotlin.Result.failure(IllegalStateException(src.reason))
            }
        }
    }

    fun pauseDownload(songId: String) {
        scope.launch { queueManager.pause(songId) }
    }

    fun resumeDownload(songId: String) {
        scope.launch { queueManager.resume(songId) }
    }

    fun cancelAndDelete(songId: String) {
        queueManager.cancel(songId)
        scope.launch { repository.deleteDownload(songId) }
    }

    fun retryDownload(songId: String) {
        scope.launch { queueManager.resume(songId) }
    }

    fun pauseAll() {
        scope.launch {
            repository.getActiveOrQueued().forEach { queueManager.pause(it.songId) }
        }
    }

    fun resumeAll() {
        scope.launch {
            repository.getAll()
                .filter { it.statusEnum() == DownloadStatus.PAUSED }
                .forEach { queueManager.resume(it.songId) }
        }
    }

    fun retryAllFailed() {
        scope.launch {
            repository.getAll()
                .filter {
                    it.statusEnum() == DownloadStatus.FAILED ||
                        it.statusEnum() == DownloadStatus.FILE_MISSING
                }
                .forEach { queueManager.resume(it.songId) }
        }
    }

    fun setSafDownloadDirectory(treeUri: Uri?) {
        repository.fileManager.setSafDirectoryUri(treeUri)
    }

    fun getSafDownloadDirectory(): Uri? = repository.fileManager.getSafDirectoryUri()

    fun clearAllDownloads() {
        scope.launch {
            repository.getAll().forEach { item ->
                queueManager.cancel(item.songId)
                repository.deleteDownload(item.songId)
            }
        }
    }

    /**
     * Queues every track in [songs] on the coordinator's own background scope so
     * leaving the album/playlist screen never cancels the batch download.
     */
    fun enqueueAll(
        songs: List<OnlineSong>,
        onComplete: ((queued: Int, skipped: Int) -> Unit)? = null
    ) {
        if (songs.isEmpty()) {
            onComplete?.invoke(0, 0)
            return
        }
        val snapshot = songs.toList()
        scope.launch {
            var queued = 0
            var skipped = 0
            for (song in snapshot) {
                val res = requestDownload(song)
                if (res.isSuccess) queued++ else skipped++
            }
            onComplete?.invoke(queued, skipped)
        }
    }
}
