package com.aman.auramusic.download

import android.content.Context
import android.net.Uri
import com.aman.auramusic.download.data.DownloadEntity
import com.aman.auramusic.online.model.OnlineSong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class DownloadCoordinator(context: Context) {

    private val repository = DownloadRepository(context)
    private val queueManager = DownloadQueueManager(context)
    val stateManager = DownloadStateManager(context)
    val localResolver by lazy { LocalMediaResolver(context) }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val allDownloads: Flow<List<DownloadEntity>> = stateManager.allDownloads
    val priorityOrder: StateFlow<List<String>> = queueManager.priorityOrder

    fun recoverAndVerifyOnStartup() {
        scope.launch {
            stateManager.verifyCompletedFiles()
            repository.fileManager.cleanupOrphanedPartFiles(activePartKeepIds())
            queueManager.recoverInterruptedDownloads()
        }
    }

    fun verifyAndRepairDownloads(
        onComplete: ((missingOrCorrupt: Int, orphansRemoved: Int, bytesFreed: Long) -> Unit)? = null
    ) {
        scope.launch {
            val missingOrCorrupt = stateManager.verifyCompletedFiles(checkIntegrity = true)
            val (orphansRemoved, bytesFreed) = repository.fileManager.cleanupOrphanedPartFiles(activePartKeepIds())
            onComplete?.invoke(missingOrCorrupt, orphansRemoved, bytesFreed)
        }
    }

    fun getPartDirUsage(): Pair<Int, Long> = repository.fileManager.getPartDirUsage()

    fun cleanOrphanedParts(onComplete: ((Int, Long) -> Unit)? = null) {
        scope.launch {
            val (deletedCount, bytesFreed) = repository.fileManager.cleanupOrphanedPartFiles(activePartKeepIds())
            onComplete?.invoke(deletedCount, bytesFreed)
        }
    }

    fun moveToFront(songId: String) {
        scope.launch { queueManager.moveToFront(songId) }
    }

    fun moveUp(songId: String) {
        queueManager.moveUp(songId)
    }

    fun moveDown(songId: String) {
        queueManager.moveDown(songId)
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
        queueManager.removePriority(songId)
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
        scope.launch { queueManager.resumeAll() }
    }

    fun retryAllFailed() {
        scope.launch { queueManager.retryAllFailed() }
    }

    fun setSafDownloadDirectory(treeUri: Uri?) {
        repository.fileManager.setSafDirectoryUri(treeUri)
    }

    fun getSafDownloadDirectory(): Uri? = repository.fileManager.getSafDirectoryUri()

    fun getSafDisplayName(): String? = repository.fileManager.getSafDisplayName()

    fun isSafWritable(): Boolean = repository.fileManager.isSafWritable()

    fun clearAllDownloads() {
        scope.launch {
            repository.getAll().forEach { item ->
                queueManager.cancel(item.songId)
                queueManager.removePriority(item.songId)
                repository.deleteDownload(item.songId)
            }
            queueManager.getPriorityOrder().forEach { id ->
                queueManager.removePriority(id)
            }
        }
    }

    private suspend fun activePartKeepIds(): Set<String> =
        repository.getAll()
            .filter { entity ->
                when (entity.statusEnum()) {
                    DownloadStatus.QUEUED,
                    DownloadStatus.DOWNLOADING,
                    DownloadStatus.PAUSED,
                    DownloadStatus.FAILED -> true
                    DownloadStatus.NONE,
                    DownloadStatus.COMPLETED,
                    DownloadStatus.FILE_MISSING -> false
                }
            }
            .map { it.songId }
            .toSet()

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
