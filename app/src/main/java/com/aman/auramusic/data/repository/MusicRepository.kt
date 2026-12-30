package com.aman.auramusic.data.repository

import android.content.ContentUris
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteException
import android.os.Build
import android.os.CancellationSignal
import android.provider.MediaStore
import android.provider.MediaStore.Audio.Media as Audio
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import androidx.core.net.toUri
import com.aman.auramusic.data.model.Song
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

class MusicRepository(private val context: Context) {

    private val scanLock = Mutex()
    private var versions = emptyMap<String, String>()
    private var index = emptyMap<Long, IndexedSong>()

    suspend fun getAllSongs(): List<Song> = scanSongs().orEmpty()

    internal suspend fun scanSongs(): List<Song>? = scanLock.withLock {
        val job = currentCoroutineContext()
        job.ensureActive()
        val signal = CancellationSignal()
        val snapshot = suspendCancellableCoroutine<Snapshot?> { continuation ->
            continuation.invokeOnCancellation { signal.cancel() }
            try {
                continuation.resume(scan(signal) { job.ensureActive() })
            } catch (failure: Exception) {
                continuation.resumeWithException(failure)
            }
        } ?: return@withLock null
        job.ensureActive()
        versions = snapshot.versions
        index = snapshot.index
        snapshot.songs
    }

    private data class Snapshot(
        val songs: List<Song>,
        val versions: Map<String, String> = emptyMap(),
        val index: Map<Long, IndexedSong> = emptyMap()
    )

    private fun scan(signal: CancellationSignal, checkActive: () -> Unit): Snapshot? {
        val base = arrayOf(Audio._ID, Audio.SIZE, Audio.DATE_MODIFIED, Audio.TITLE, Audio.ARTIST,
            Audio.ALBUM, Audio.ALBUM_ID, Audio.DURATION, Audio.DATE_ADDED, Audio.MIME_TYPE, Audio.DATA,
            Audio.YEAR, Audio.COMPOSER, Audio.TRACK)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val rich = base + arrayOf(Audio.GENRE, Audio.ALBUM_ARTIST, Audio.DISC_NUMBER, Audio.CD_TRACK_NUMBER)
            val incremental = ifSupported {
                fun volumeState() = MediaStore.getExternalVolumeNames(context).associateWith {
                    checkActive()
                    MediaStore.getVersion(context, it) to MediaStore.getGeneration(context, it)
                }
                val initial = volumeState()
                val current = initial.mapValues { it.value.first }
                if (current.isEmpty()) return@ifSupported null
                val projection = rich + Audio.GENERATION_MODIFIED
                val rows = if (current == versions && index.isNotEmpty()) {
                    val keys = arrayOf(Audio._ID, Audio.SIZE, Audio.DATE_MODIFIED, Audio.GENERATION_MODIFIED)
                    val inventory = query(keys, null, signal, checkActive) { cursor, col ->
                        cursor.stamp(col)
                    } ?: return@ifSupported null
                    reconcileMediaScan(index, inventory, checkActive) { ids ->
                        readRows(projection, ids, signal, checkActive)
                    }
                } else readRows(projection, null, signal, checkActive)
                if (rows == null || initial != volumeState()) return@ifSupported null
                Snapshot(rows.map { it.song }, current, rows.associateBy { it.song.id })
            }
            if (incremental != null) return incremental
            checkActive()
            ifSupported { readRows(rich, null, signal, checkActive) }?.let { rows ->
                return Snapshot(rows.map { it.song })
            }
        }
        checkActive()
        return readRows(base, null, signal, checkActive)?.let { rows -> Snapshot(rows.map { it.song }) }
    }

    private inline fun <T> ifSupported(block: () -> T?): T? = try {
        block()
    } catch (failure: CancellationException) {
        throw failure
    } catch (_: IllegalArgumentException) {
        null
    } catch (_: UnsupportedOperationException) {
        null
    } catch (_: SQLiteException) {
        null
    }

    private fun <T> query(
        columns: Array<String>, ids: List<Long>?, signal: CancellationSignal,
        checkActive: () -> Unit, read: (Cursor, Map<String, Int>) -> T
    ): List<T>? {
        checkActive()
        val selection = ids?.joinToString(prefix = "${Audio._ID} IN (", postfix = ")") { "?" }
        val args = ids?.map { it.toString() }?.toTypedArray()
        return context.contentResolver.query(Audio.EXTERNAL_CONTENT_URI, columns, selection, args,
            "${Audio.TITLE} ASC, ${Audio._ID} ASC", signal)?.use { cursor ->
            val positions = columns.associateWith { cursor.getColumnIndexOrThrow(it) }
            val rows = ArrayList<T>(cursor.count)
            while (cursor.moveToNext()) {
                checkActive()
                rows.add(read(cursor, positions))
            }
            rows
        }
    }

    private fun Cursor.stamp(col: Map<String, Int>) = MediaStamp(
        getLong(col.getValue(Audio._ID)), col[Audio.GENERATION_MODIFIED]?.let { getLong(it) } ?: 0L,
        getLong(col.getValue(Audio.SIZE)), getLong(col.getValue(Audio.DATE_MODIFIED))
    )

    private fun readRows(
        columns: Array<String>, ids: List<Long>?, signal: CancellationSignal, checkActive: () -> Unit
    ): List<IndexedSong>? {
        val artBase = "content://media/external/audio/albumart".toUri()
        val artwork = HashMap<Long, String>()
        return query(columns, ids, signal, checkActive) { cursor, col ->
            fun text(name: String) = col[name]?.let { cursor.getString(it) }
            fun number(name: String) = cursor.getLong(col.getValue(name))
            val stamp = cursor.stamp(col)
            val albumId = number(Audio.ALBUM_ID)
            val packed = number(Audio.TRACK).toInt().coerceAtLeast(0)
            IndexedSong(stamp, Song(
                id = stamp.id,
                title = text(Audio.TITLE).orUnknown("Untitled"),
                artist = text(Audio.ARTIST).orUnknown("Unknown Artist"),
                album = text(Audio.ALBUM).orUnknown("Unknown Album"),
                duration = number(Audio.DURATION),
                dateAdded = number(Audio.DATE_ADDED),
                uri = ContentUris.withAppendedId(Audio.EXTERNAL_CONTENT_URI, stamp.id).toString(),
                filePath = text(Audio.DATA).orEmpty(),
                artworkUri = artwork.getOrPut(albumId) { ContentUris.withAppendedId(artBase, albumId).toString() },
                mimeType = text(Audio.MIME_TYPE).orUnknownAudioType(),
                genre = text(Audio.GENRE).orUnknown(""),
                year = number(Audio.YEAR).toInt().coerceAtLeast(0),
                composer = text(Audio.COMPOSER).orUnknown(""),
                albumArtist = text(Audio.ALBUM_ARTIST).orUnknown(""),
                discNumber = text(Audio.DISC_NUMBER).mediaNumber().takeIf { it > 0 } ?: (packed / 1000),
                trackNumber = text(Audio.CD_TRACK_NUMBER).mediaNumber().takeIf { it > 0 } ?: (packed % 1000),
                sizeBytes = stamp.size,
                modifiedSeconds = stamp.modified
            ))
        }
    }

    fun getSongFromUri(uri: android.net.Uri): Song? {
        if (uri.scheme == "content") {
            val projection = arrayOf(
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.ALBUM,
                MediaStore.Audio.Media.ALBUM_ID,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.MIME_TYPE,
                MediaStore.Audio.Media.DATA
            )

            try {
                context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idCol = cursor.getColumnIndex(MediaStore.Audio.Media._ID)
                        val albumIdCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM_ID)
                        val titleCol = cursor.getColumnIndex(MediaStore.Audio.Media.TITLE)
                        val artistCol = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST)
                        val albumCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM)
                        val durationCol = cursor.getColumnIndex(MediaStore.Audio.Media.DURATION)
                        val mimeTypeCol = cursor.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
                        val pathCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)

                        val id = if (idCol != -1) cursor.getLong(idCol) else -1L
                        val albumId = if (albumIdCol != -1) cursor.getLong(albumIdCol) else -1L
                        var title = if (titleCol != -1) cursor.getString(titleCol) else null
                        var artist = if (artistCol != -1) cursor.getString(artistCol) else null
                        var album = if (albumCol != -1) cursor.getString(albumCol) else null
                        val duration = if (durationCol != -1) cursor.getLong(durationCol) else 0L
                        val mimeType = if (mimeTypeCol != -1) cursor.getString(mimeTypeCol) else "audio/*"
                        val path = (if (pathCol != -1) cursor.getString(pathCol) else null) ?: uri.toString()

                        // If basic MediaStore query lacks info, try retriever
                        if (title.isNullOrBlank() || artist.isNullOrBlank() || artist == "<unknown>") {
                            val meta = getMetadataFromUri(uri)
                            if (title.isNullOrBlank()) title = meta.first
                            if (artist.isNullOrBlank() || artist == "<unknown>") artist = meta.second
                            if (album.isNullOrBlank() || album == "<unknown>") album = meta.third
                        }

                        return Song(
                            id = id,
                            title = title.orUnknown("Untitled"),
                            artist = artist.orUnknown("Unknown Artist"),
                            album = album.orUnknown("Unknown Album"),
                            duration = duration,
                            uri = uri.toString(),
                            filePath = path,
                            artworkUri = if (albumId != -1L) {
                                ContentUris.withAppendedId(
                                    "content://media/external/audio/albumart".toUri(),
                                    albumId
                                ).toString()
                            } else null,
                            mimeType = mimeType.orUnknownAudioType()
                        )
                    }
                }
            } catch (_: Exception) { }

            val meta = getMetadataFromUri(uri)
            return Song(
                id = -1,
                title = meta.first ?: uri.lastPathSegment ?: "External Audio",
                artist = meta.second.orUnknown("Unknown Artist"),
                album = meta.third.orUnknown("Unknown Album"),
                duration = 0,
                uri = uri.toString(),
                filePath = uri.toString(),
                artworkUri = null,
                mimeType = "audio/*"
            )
        } else if (uri.scheme == "file") {
            val meta = getMetadataFromUri(uri)
            return Song(
                id = -1,
                title = meta.first ?: uri.lastPathSegment ?: "Untitled",
                artist = meta.second.orUnknown("Unknown Artist"),
                album = meta.third.orUnknown("Unknown Album"),
                duration = 0,
                uri = uri.toString(),
                filePath = uri.path ?: uri.toString(),
                artworkUri = null,
                mimeType = "audio/*"
            )
        }
        return null
    }

    private fun getMetadataFromUri(uri: android.net.Uri): Triple<String?, String?, String?> {
        val retriever = android.media.MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val title = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_TITLE)
            val artist = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?: retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST)
            val album = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_ALBUM)
            Triple(title, artist, album)
        } catch (_: Exception) {
            Triple(null, null, null)
        } finally {
            try { retriever.release() } catch (_: Exception) {}
        }
    }

    private fun String?.orUnknownAudioType(): String {
        return this ?: "audio/*"
    }

    private fun String?.orUnknown(fallback: String): String {
        return if ((this.isNullOrBlank()) || this == "<unknown>") fallback else this
    }
}
