package com.aman.auramusic.download

import android.content.Context
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.aman.auramusic.online.model.AudioSource
import com.aman.auramusic.online.model.OnlineSong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class DownloadQueueManager(private val context: Context) {

    private val workManager = WorkManager.getInstance(context)
    private val repository = DownloadRepository(context)

    fun enqueue(song: OnlineSong) {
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
                    .setRequiredNetworkType(if (context.getSharedPreferences("aura_download_storage", Context.MODE_PRIVATE).getBoolean("unmetered",false)) NetworkType.UNMETERED else NetworkType.CONNECTED)
                    .build()
            )
            .addTag(TAG_AURA_DOWNLOAD)
            .build()

        workManager.enqueueUniqueWork(
            uniqueWorkName(song.id),
            ExistingWorkPolicy.KEEP,
            request
        )
    }

    fun cancel(songId: String) {
        workManager.cancelUniqueWork(uniqueWorkName(songId))
    }

    suspend fun pause(songId: String) = withContext(Dispatchers.IO) {
        workManager.cancelUniqueWork(uniqueWorkName(songId))
        repository.updateStatus(songId, DownloadStatus.PAUSED, "Paused by user")
    }

    suspend fun resume(songId: String) = withContext(Dispatchers.IO) {
        val entity = repository.getById(songId) ?: return@withContext
        val song = OnlineSong(
            id = entity.songId,
            title = entity.title,
            artist = entity.artist,
            album = entity.album,
            artworkUrl = entity.artworkUrl,
            source = runCatching { AudioSource.valueOf(entity.sourceName) }.getOrDefault(AudioSource.JIOSAAVN)
        )
        repository.updateStatus(songId, DownloadStatus.QUEUED, null)
        enqueue(song)
    }

    suspend fun recoverInterruptedDownloads() = withContext(Dispatchers.IO) {
        val active = repository.getActiveOrQueued()
        for (entity in active) {
            val song = OnlineSong(
                id = entity.songId,
                title = entity.title,
                artist = entity.artist,
                album = entity.album,
                artworkUrl = entity.artworkUrl,
                source = runCatching { AudioSource.valueOf(entity.sourceName) }.getOrDefault(AudioSource.JIOSAAVN)
            )
            enqueue(song)
        }
    }

    companion object {
        const val TAG_AURA_DOWNLOAD = "aura_music_download"
        fun uniqueWorkName(songId: String) = "aura_dl_${DownloadFileManager.sanitizeId(songId)}"
    }
}
