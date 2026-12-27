package com.aman.auramusic.download.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DownloadEntity)

    @Query("SELECT * FROM downloads ORDER BY createdAtMs DESC")
    fun observeAll(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads ORDER BY createdAtMs DESC")
    suspend fun getAll(): List<DownloadEntity>

    @Query("SELECT * FROM downloads WHERE songId = :songId LIMIT 1")
    suspend fun getById(songId: String): DownloadEntity?

    @Query("SELECT * FROM downloads WHERE songId = :songId LIMIT 1")
    fun observeById(songId: String): Flow<DownloadEntity?>

    @Query("SELECT * FROM downloads WHERE status IN ('QUEUED', 'DOWNLOADING')")
    suspend fun getActiveOrQueued(): List<DownloadEntity>

    @Query("UPDATE downloads SET status = :status, errorMessage = :errorMessage, updatedAtMs = :updatedAtMs WHERE songId = :songId")
    suspend fun updateStatus(songId: String, status: String, errorMessage: String?, updatedAtMs: Long = System.currentTimeMillis())

    @Query("UPDATE downloads SET status = 'DOWNLOADING', progressPercent = :progress, downloadedBytes = :downloadedBytes, totalBytes = :totalBytes, updatedAtMs = :updatedAtMs WHERE songId = :songId")
    suspend fun updateProgress(songId: String, progress: Int, downloadedBytes: Long, totalBytes: Long, updatedAtMs: Long = System.currentTimeMillis())

    @Query("DELETE FROM downloads WHERE songId = :songId")
    suspend fun deleteById(songId: String)
}
