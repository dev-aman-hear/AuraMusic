package com.aman.auramusic.download.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.aman.auramusic.download.DownloadStatus

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey val songId: String,
    val title: String,
    val artist: String,
    val album: String,
    val artworkUrl: String,
    val sourceName: String,
    val status: String = DownloadStatus.NONE.name,
    val progressPercent: Int = 0,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val localPathOrUri: String = "",
    val fileExtension: String = "",
    val mimeType: String = "",
    val durationMs: Long = 0L,
    val completedAtMs: Long = 0L,
    val errorMessage: String? = null,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
) {
    fun statusEnum(): DownloadStatus =
        runCatching { DownloadStatus.valueOf(status) }.getOrDefault(DownloadStatus.NONE)
}
