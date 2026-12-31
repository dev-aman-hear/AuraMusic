package com.aman.auramusic.download

import android.content.Context
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.aman.auramusic.download.data.DownloadEntity
import com.aman.auramusic.online.model.AudioSource
import com.aman.auramusic.online.model.OnlineSong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class DownloadQueueManager(private val context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val workManager by lazy { WorkManager.getInstance(context) }
    private val repository = DownloadRepository(context)
    private val priorityLock = Any()
    private val stateMutex = Mutex()
    private val _priorityOrder = MutableStateFlow(loadPriorityOrder())

    val priorityOrder: StateFlow<List<String>> = _priorityOrder.asStateFlow()

    fun getPriorityOrder(): List<String> = _priorityOrder.value

    suspend fun moveToFront(songId: String) = withContext(Dispatchers.IO) {
        if (songId.isBlank()) return@withContext
        stateMutex.withLock {
            updatePriorityOrder { DownloadPriorityOrder.moveToFront(it, songId) }
            val entity = repository.getById(songId) ?: return@withLock
            if (entity.statusEnum() == DownloadStatus.QUEUED) {
                enqueue(entity.toOnlineSong(), policy = ExistingWorkPolicy.REPLACE)
            }
        }
    }

    fun moveUp(songId: String) {
        updatePriorityOrder { DownloadPriorityOrder.moveUp(it, songId) }
    }

    fun moveDown(songId: String) {
        updatePriorityOrder { DownloadPriorityOrder.moveDown(it, songId) }
    }

    fun removePriority(songId: String) {
        updatePriorityOrder { DownloadPriorityOrder.remove(it, songId) }
    }

    fun enqueue(song: OnlineSong, policy: ExistingWorkPolicy = ExistingWorkPolicy.KEEP) {
        if (song.id.isNotBlank()) {
            updatePriorityOrder { current ->
                if (song.id in current || current.size >= DownloadPriorityOrder.MAX_ITEMS) {
                    current
                } else {
                    current + song.id
                }
            }
        }

        val input = Data.Builder()
            .putString(DownloadWorker.KEY_SONG_ID, song.id)
            .putString(DownloadWorker.KEY_TITLE, song.title)
            .putString(DownloadWorker.KEY_ARTIST, song.artist)
            .putString(DownloadWorker.KEY_ALBUM, song.album)
            .putString(DownloadWorker.KEY_ARTWORK, song.artworkUrl)
            .putString(DownloadWorker.KEY_SOURCE, song.source.name)
            .putString(DownloadWorker.KEY_ENCRYPTED_URL, song.encryptedMediaUrl)
            .putString(DownloadWorker.KEY_STREAM_URL, song.streamUrl)
            .build()

        val request = OneTimeWorkRequestBuilder<DownloadWorker>()
            .setInputData(input)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(
                        if (prefs.getBoolean("unmetered", false)) NetworkType.UNMETERED else NetworkType.CONNECTED
                    )
                    .build()
            )
            .addTag(TAG_AURA_DOWNLOAD)
            .build()

        workManager.enqueueUniqueWork(
            uniqueWorkName(song.id),
            policy,
            request
        )
    }

    fun cancel(songId: String) {
        workManager.cancelUniqueWork(uniqueWorkName(songId))
    }

    suspend fun pause(songId: String) = withContext(Dispatchers.IO) {
        stateMutex.withLock {
            workManager.cancelUniqueWork(uniqueWorkName(songId))
            repository.updateStatus(songId, DownloadStatus.PAUSED, "Paused by user")
        }
    }

    suspend fun resume(songId: String) = withContext(Dispatchers.IO) {
        stateMutex.withLock {
            val entity = repository.getById(songId) ?: return@withLock
            repository.updateStatus(songId, DownloadStatus.QUEUED, null)
            enqueue(entity.toOnlineSong())
        }
    }

    suspend fun resumeAll() = withContext(Dispatchers.IO) {
        val paused = repository.getAll().filter { it.statusEnum() == DownloadStatus.PAUSED }
        DownloadPriorityOrder.ordered(paused, getPriorityOrder()) { it.songId }
            .forEach { resume(it.songId) }
    }

    suspend fun retryAllFailed() = withContext(Dispatchers.IO) {
        val failed = repository.getAll().filter {
            it.statusEnum() == DownloadStatus.FAILED ||
                it.statusEnum() == DownloadStatus.FILE_MISSING
        }
        DownloadPriorityOrder.ordered(failed, getPriorityOrder()) { it.songId }
            .forEach { resume(it.songId) }
    }

    suspend fun recoverInterruptedDownloads() = withContext(Dispatchers.IO) {
        val active = repository.getActiveOrQueued()
        DownloadPriorityOrder.ordered(active, getPriorityOrder()) { it.songId }
            .forEach { enqueue(it.toOnlineSong()) }
    }

    private fun loadPriorityOrder(): List<String> =
        DownloadPriorityOrder.decode(prefs.getString(KEY_PRIORITY_IDS, null))

    private fun updatePriorityOrder(transform: (List<String>) -> List<String>) {
        synchronized(priorityLock) {
            val current = _priorityOrder.value
            val updated = transform(current)
            if (updated == current) return
            val encoded = DownloadPriorityOrder.encode(updated)
            val normalized = DownloadPriorityOrder.decode(encoded)
            prefs.edit().putString(KEY_PRIORITY_IDS, encoded).apply()
            _priorityOrder.value = normalized
        }
    }

    private fun DownloadEntity.toOnlineSong(): OnlineSong = OnlineSong(
        id = songId,
        title = title,
        artist = artist,
        album = album,
        artworkUrl = artworkUrl,
        source = runCatching { AudioSource.valueOf(sourceName) }.getOrDefault(AudioSource.JIOSAAVN)
    )

    companion object {
        private const val PREFS_NAME = "aura_download_storage"
        const val KEY_PRIORITY_IDS = "priority_ids"
        const val TAG_AURA_DOWNLOAD = "aura_music_download"
        fun uniqueWorkName(songId: String) = "aura_dl_${DownloadFileManager.sanitizeId(songId)}"
    }
}
