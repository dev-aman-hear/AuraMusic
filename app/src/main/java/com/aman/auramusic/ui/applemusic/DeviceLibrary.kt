package com.aman.auramusic.ui.applemusic

import com.aman.auramusic.data.model.Song
import com.aman.auramusic.online.model.AudioSource
import com.aman.auramusic.online.model.OnlineSong
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

internal class DeviceLibrary(
    val visible: List<Song> = emptyList(),
    val tracks: List<OnlineSong> = emptyList(),
    val folders: Map<String, Int> = emptyMap(),
    val byTrack: Map<String, String> = emptyMap(),
    val locations: Set<String> = emptySet(),
    hiddenIds: Set<String> = emptySet(),
    hiddenSizes: Set<Long> = emptySet()
) {
    val references = DeviceReferences(tracks, hiddenIds, hiddenSizes)
    companion object { val Empty = DeviceLibrary() }
}

internal suspend fun projectDeviceLibrary(
    songs: List<Song>,
    selection: AudioFolderSelection,
    edit: suspend (List<Song>) -> List<Song> = { it }
): DeviceLibrary {
    if (songs.isEmpty()) return DeviceLibrary.Empty
    val allVisible = selection.legacyExclusionMode && selection.paths.isEmpty()
    val visible = ArrayList<Song>()
    val folders = HashMap<String, Int>()
    val byTrack = HashMap<String, String>()
    val locations = HashSet<String>()
    val hiddenIds = HashSet<String>()
    val hiddenSizes = HashSet<Long>()
    val context = currentCoroutineContext()
    for (song in songs) {
        context.ensureActive()
        val folder = audioFolder(song.filePath)
        folders[folder] = (folders[folder] ?: 0) + 1
        locations.add(song.uri)
        locations.add(song.filePath)
        if (!selection.isVisible(folder)) {
            hiddenIds.add("local_${song.id}")
            hiddenSizes.add(song.sizeBytes)
            continue
        }
        if (!allVisible) visible.add(song)
        byTrack["local_${song.id}"] = folder
    }
    val originals = if (allVisible) songs else visible
    val edited = edit(originals)
    val tracks = edited.mapIndexed { index, song ->
        context.ensureActive()
        val original = originals[index]
        val track = deviceTrack(song)
        if (song === original) track else track.copy(originalLocalTags = localTags(original.title, original.artist, original.album))
    }
    return DeviceLibrary(edited, tracks, folders.toSortedMap(), byTrack, locations, hiddenIds, hiddenSizes)
}

internal suspend fun projectDeviceLibrary(
    songs: List<Song>, hidden: Set<String>, edit: suspend (List<Song>) -> List<Song> = { it }
): DeviceLibrary = projectDeviceLibrary(
    songs = songs,
    selection = AudioFolderSelection(paths = hidden, legacyExclusionMode = true),
    edit = edit
)

private val nativeExtensions = setOf("dsf", "dff", "ape", "alac", "wma")

private fun deviceTrack(s: Song): OnlineSong {
    val ext = s.filePath.substringAfterLast('.', "").lowercase()
    val mime = s.mimeType.lowercase()
    val (fmt, codec, br) = when {
        ext in nativeExtensions -> Triple(ext.uppercase(), ext.uppercase(), "Local")
        mime.contains("alac") -> Triple("ALAC", "Apple Lossless (ALAC)", "Lossless")
        ext == "flac" || mime.contains("flac") -> Triple("FLAC", "Lossless FLAC", "Lossless")
        ext == "wav" || mime.contains("wav") -> Triple("WAV", "Hi-Res PCM", "Uncompressed")
        ext == "alac" || ext == "m4a" || mime.contains("mp4") -> Triple("AAC / ALAC", "M4A / ALAC", "Lossless / 256k")
        ext == "opus" || ext == "ogg" || mime.contains("ogg") || mime.contains("opus") -> Triple("OPUS", "Opus / OGG", "256 kbps")
        else -> Triple("MP3", "MP3 Audio", "320 kbps")
    }
    return OnlineSong(
        id = "local_${s.id}",
        title = s.title,
        artist = s.artist,
        album = s.album,
        artworkUrl = s.artworkUri.orEmpty(),
        durationSeconds = (s.duration / 1000L).coerceAtLeast(0L),
        source = AudioSource.LOCAL,
        streamUrl = s.uri.takeIf { it.startsWith("content://") } ?: s.filePath.ifBlank { s.uri },
        bitrate = br,
        format = fmt,
        extractorTier = "Device Storage",
        audioCodec = codec,
        genre = s.genre.takeIf { it.isNotBlank() },
        year = s.year.takeIf { it > 0 }?.toString().orEmpty(),
        localSizeBytes = s.sizeBytes,
        localDurationMs = s.duration,
        albumArtist = s.albumArtist.takeIf { it.isNotBlank() },
        discNumber = s.discNumber,
        trackNumber = s.trackNumber
    )
}

internal const val LIBRARY_EXPLORER = "Library Explorer"

private fun localTags(title: String, artist: String, album: String): String {
    if (title.isBlank() || artist.isBlank() || title.equals("Untitled", true) || artist.equals("Unknown Artist", true)) return ""
    return "${title.length}:$title${artist.length}:$artist$album"
}
private fun OnlineSong.recordingTags() = originalLocalTags ?: localTags(title, artist, album)

internal class DeviceReferences(
    tracks: List<OnlineSong>, private val hiddenIds: Set<String> = emptySet(),
    private val hiddenSizes: Set<Long> = emptySet()
) {
    private val byId = tracks.associateBy { it.id }
    private val bySize = buildMap<Long, OnlineSong?> {
        for (track in tracks) {
            val size = track.localSizeBytes
            if (size > 0) put(size, if (containsKey(size)) null else track)
        }
    }

    fun deviceSong(song: Song): OnlineSong? = byId["local_${song.id}"]
    fun indexedDownload(localId: String): OnlineSong? = byId[localId]

    fun resolve(saved: OnlineSong): OnlineSong? {
        if (saved.source != AudioSource.LOCAL) return saved
        if (saved.id in hiddenIds) return null
        val current = byId[saved.id]
        if (saved.extractorTier == "Offline Download" || !saved.id.startsWith("local_")) return current
        if (current != null && (saved.localSizeBytes <= 0 || current.localSizeBytes == saved.localSizeBytes) &&
            (saved.localDurationMs <= 0 || current.localDurationMs == saved.localDurationMs)) return current
        if (saved.localSizeBytes <= 0 || saved.localSizeBytes in hiddenSizes || saved.localDurationMs <= 0 ||
            saved.recordingTags().isEmpty()) return null
        return bySize[saved.localSizeBytes]?.takeIf { candidate ->
            candidate.source == AudioSource.LOCAL && candidate.extractorTier == "Device Storage" &&
                candidate.localDurationMs == saved.localDurationMs && candidate.recordingTags() == saved.recordingTags() &&
                candidate.format == saved.format
        }
    }

    fun displaySong(song: OnlineSong): OnlineSong? =
        if (song.source == AudioSource.LOCAL && song.id.startsWith("local_") && song.extractorTier != "Offline Download")
            resolve(song) else song

    fun display(saved: List<OnlineSong>): List<OnlineSong> {
        var updated: ArrayList<OnlineSong>? = null
        for ((i, item) in saved.withIndex()) {
            val track = displaySong(item)
            if (track !== item && updated == null) updated = ArrayList(saved.subList(0, i))
            if (track != null) updated?.add(track)
        }
        return updated ?: saved
    }

    fun indexOf(saved: List<OnlineSong>, target: OnlineSong): Int = saved.indexOfFirst { item ->
        if (target.source == AudioSource.LOCAL || item.source == AudioSource.LOCAL) {
            item.source == target.source && displaySong(item)?.id == target.id
        } else item.id == target.id
    }
}

internal fun restoreVisibleQueue(saved: List<OnlineSong>, available: List<OnlineSong>): List<OnlineSong> {
    if (saved.none { it.source == AudioSource.LOCAL }) return saved
    val references = DeviceReferences(available)
    return saved.mapNotNull(references::resolve)
}

internal fun libraryArtistRows(saved: List<Pair<String, String>>, vararg lists: List<OnlineSong>): List<Pair<String, String>> {
    val rows = linkedMapOf<String, Pair<String, String>>()
    saved.forEach { rows.putIfAbsent(it.first.lowercase(), it) }
    val seen = hashSetOf<String>()
    for (songs in lists) for (song in songs) {
        if (!seen.add(song.artist)) continue
        for (part in song.artist.split(",", "&", "feat.", "Feat.", "ft.", "Ft.")) {
            val name = part.trim()
            val key = name.lowercase()
            if (key.isNotBlank() && key != "unknown artist" && key != "artist" && key !in rows) {
                rows[key] = name to "Library Artist"
            }
        }
    }
    return rows.values.toList()
}
