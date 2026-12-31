package com.aman.auramusic.ui.applemusic

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.aman.auramusic.download.DownloadStatus
import com.aman.auramusic.download.data.DownloadDatabase
import com.aman.auramusic.download.data.DownloadEntity
import com.aman.auramusic.online.model.AudioSource
import com.aman.auramusic.online.model.OnlineSong
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withContext

private val OnlineSong.isDeviceTrack: Boolean
    get() = source == AudioSource.LOCAL && extractorTier != "Offline Download"

internal fun trackAvailability(song: OnlineSong, download: DownloadEntity?, readable: (String) -> Boolean): String {
    if (song.isDeviceTrack) return if (readable(song.streamUrl)) "On device" else "Unavailable"
    if (download != null && song.id.isNotBlank() && download.songId == song.id &&
        download.statusEnum() == DownloadStatus.COMPLETED && readable(download.localPathOrUri)
    ) return "Downloaded"
    if (song.extractorTier == "Offline Download" && readable(song.streamUrl)) return "Downloaded"
    return if (song.source == AudioSource.LOCAL) "Unavailable" else "Online"
}

internal fun Context.readableAudio(location: String): Boolean = try {
    when {
        location.startsWith("content://") -> contentResolver.openInputStream(Uri.parse(location))?.use { it.read() != -1 } == true
        location.startsWith("file://") -> Uri.parse(location).path?.let { readableFile(File(it)) } == true
        else -> readableFile(File(location))
    }
} catch (_: IOException) {
    false
} catch (_: SecurityException) {
    false
} catch (_: IllegalArgumentException) {
    false
}

private fun readableFile(file: File) = file.isAbsolute && file.isFile && file.canRead() && file.length() > 0

@Composable
internal fun rememberTrackAvailability(song: OnlineSong): String {
    val context = LocalContext.current.applicationContext
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    return key(song.id, song.source, song.extractorTier, song.streamUrl) {
        produceState("Checking…", lifecycle, context) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                value = "Checking…"
                val downloads = if (song.isDeviceTrack || song.id.isBlank()) flowOf(null)
                    else DownloadDatabase.getInstance(context).downloadDao().observeById(song.id)
                downloads.collectLatest { entity ->
                    value = withContext(Dispatchers.IO) { trackAvailability(song, entity, context::readableAudio) }
                }
            }
        }.value
    }
}
