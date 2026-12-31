package com.aman.auramusic.download

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.aman.auramusic.online.model.AudioSource
import com.aman.auramusic.online.model.OnlineSong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

class DownloadWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    private val repository = DownloadRepository(appContext)
    private val fileManager = repository.fileManager
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    override suspend fun doWork(): Result {
        val songId = inputData.getString(KEY_SONG_ID) ?: return Result.failure()
        val title = inputData.getString(KEY_TITLE).orEmpty()
        val artist = inputData.getString(KEY_ARTIST).orEmpty()
        val album = inputData.getString(KEY_ALBUM).orEmpty()
        val artwork = inputData.getString(KEY_ARTWORK).orEmpty()
        val sourceName = inputData.getString(KEY_SOURCE) ?: AudioSource.JIOSAAVN.name
        val encryptedUrl = inputData.getString(KEY_ENCRYPTED_URL).orEmpty()
        val streamUrl = inputData.getString(KEY_STREAM_URL).orEmpty()

        val existing = repository.getById(songId) ?: return Result.success()
        if (existing.statusEnum() == DownloadStatus.COMPLETED && fileManager.isLocalFilePresent(existing)) {
            return Result.success()
        }
        if (existing.statusEnum() == DownloadStatus.PAUSED) {
            return Result.success()
        }

        val song = OnlineSong(
            id = songId,
            title = title,
            artist = artist,
            album = album,
            artworkUrl = artwork,
            source = runCatching { AudioSource.valueOf(sourceName) }.getOrDefault(AudioSource.JIOSAAVN),
            encryptedMediaUrl = encryptedUrl,
            streamUrl = streamUrl
        )

        repository.updateStatus(songId, DownloadStatus.DOWNLOADING, null)

        val resolved = when (val src = repository.sourceResolver.resolveForDownload(song)) {
            is DownloadSourceResult.Authorized -> src
            is DownloadSourceResult.AlreadyLocal -> {
                repository.updateStatus(songId, DownloadStatus.FAILED, "Track is already stored locally on device.")
                return Result.failure()
            }
            is DownloadSourceResult.Unsupported -> {
                repository.updateStatus(songId, DownloadStatus.FAILED, src.reason)
                return Result.failure()
            }
            is DownloadSourceResult.Error -> {
                repository.updateStatus(songId, DownloadStatus.FAILED, src.reason)
                return Result.failure()
            }
        }

        val partFile = fileManager.getPartFile(songId)
        val backoffMs = listOf(0L, 1200L, 3000L)
        var lastError: String = "Download failed"

        for (waitMs in backoffMs) {
            if (isStopped) {
                return Result.success()
            }
            if (waitMs > 0L) delay(waitMs)

            val attempt = downloadWithRangeResume(
                songId = songId,
                url = resolved.streamUrl,
                fallbackMime = resolved.mimeType,
                partFile = partFile
            )
            if (attempt.isSuccess) {
                val (expectedLength, exactLength) = attempt.getOrThrow()
                val verification = fileManager.verifyDownloadedFile(
                    partFile = partFile,
                    expectedContentLength = expectedLength,
                    fallbackMimeType = resolved.mimeType,
                    exactLength = exactLength
                )
                if (verification.isFailure) {
                    fileManager.deletePartFile(songId)
                    val msg = verification.exceptionOrNull()?.localizedMessage ?: "Audio verification failed."
                    repository.updateStatus(songId, DownloadStatus.FAILED, msg)
                    return Result.failure()
                }
                val latest = repository.getById(songId)
                if (isStopped || latest == null || latest.statusEnum() == DownloadStatus.PAUSED) {
                    if (latest == null) fileManager.deletePartFile(songId)
                    return Result.success()
                }
                val info = verification.getOrThrow()
                val commit = fileManager.commitPartFile(
                    partFile = partFile,
                    artist = artist,
                    title = title,
                    songId = songId,
                    extension = resolved.extension,
                    mimeType = info.mimeType
                )
                if (commit.isFailure) {
                    val msg = commit.exceptionOrNull()?.localizedMessage ?: "Failed to save downloaded file."
                    repository.updateStatus(songId, DownloadStatus.FAILED, msg)
                    return Result.failure()
                }
                repository.markCompleted(
                    songId = songId,
                    localPathOrUri = commit.getOrThrow(),
                    extension = resolved.extension,
                    mimeType = info.mimeType,
                    sizeBytes = info.sizeBytes,
                    durationMs = info.durationMs
                )
                return Result.success()
            } else {
                lastError = attempt.exceptionOrNull()?.localizedMessage ?: "Network error"
            }
        }

        val currentStatus = repository.getById(songId)?.statusEnum()
        if (currentStatus != DownloadStatus.PAUSED) {
            repository.updateStatus(songId, DownloadStatus.FAILED, lastError)
        }
        return Result.failure()
    }

    private suspend fun downloadWithRangeResume(
        songId: String,
        url: String,
        fallbackMime: String,
        partFile: java.io.File
    ): kotlin.Result<Pair<Long, Boolean>> {
        return try {
            val existingBytes = if (partFile.exists()) partFile.length() else 0L
            val reqBuilder = Request.Builder().url(url).get()
            if (existingBytes > 0L) {
                reqBuilder.header("Range", "bytes=$existingBytes-")
            }
            val result = httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                val bodyLen = resp.body?.contentLength() ?: -1L
                val rangeCheck = validateContentRange(
                    statusCode = resp.code,
                    contentRangeHeader = resp.header("Content-Range"),
                    bodyLength = bodyLen,
                    requestedOffset = existingBytes
                )
                val append: Boolean
                val baseOffset: Long
                val totalExpected: Long
                val exactLength: Boolean
                when (rangeCheck) {
                    is RangeCheck.Reject -> {
                        if (partFile.exists() && (resp.code == 416 || (resp.code == 206 && existingBytes > 0L))) {
                            partFile.delete()
                        }
                        error(rangeCheck.reason)
                    }
                    is RangeCheck.Append -> {
                        append = true
                        baseOffset = existingBytes
                        totalExpected = rangeCheck.expectedTotal
                        exactLength = rangeCheck.exactLength
                    }
                    is RangeCheck.Restart -> {
                        append = false
                        baseOffset = 0L
                        totalExpected = rangeCheck.expectedTotal
                        exactLength = rangeCheck.exactLength
                    }
                }

                val contentType = resp.header("Content-Type")?.lowercase().orEmpty()
                if (contentType.contains("text/html") ||
                    contentType.contains("application/json") ||
                    contentType.contains("text/plain")
                ) {
                    error("Server returned $contentType instead of audio ($fallbackMime)")
                }

                val body = resp.body ?: error("Empty response body")

                var downloaded = baseOffset
                var lastReportedPct = -1
                FileOutputStream(partFile, append).use { out ->
                    val buffer = ByteArray(8192)
                    val input = body.byteStream()
                    while (true) {
                        if (isStopped) {
                            throw CancellationException("Download worker stopped")
                        }
                        val read = input.read(buffer)
                        if (read == -1) break
                        out.write(buffer, 0, read)
                        downloaded += read
                        val pct = if (totalExpected > 0L) {
                            ((downloaded * 100L) / totalExpected).toInt().coerceIn(0, 99)
                        } else 0
                        if (pct != lastReportedPct && (pct - lastReportedPct >= 3 || pct == 99)) {
                            lastReportedPct = pct
                            repository.updateProgress(songId, pct, downloaded, totalExpected.coerceAtLeast(0L))
                        }
                    }
                    out.flush()
                }
                totalExpected to exactLength
            }
            kotlin.Result.success(result)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            kotlin.Result.failure(t)
        }
    }

    companion object {
        const val KEY_SONG_ID = "song_id"
        const val KEY_TITLE = "title"
        const val KEY_ARTIST = "artist"
        const val KEY_ALBUM = "album"
        const val KEY_ARTWORK = "artwork"
        const val KEY_SOURCE = "source"
        const val KEY_ENCRYPTED_URL = "encrypted_url"
        const val KEY_STREAM_URL = "stream_url"
    }
}
