package com.aman.auramusic.backup

data class M3uEntry(
    val title: String,
    val artist: String,
    val durationSeconds: Long,
    val pathOrUri: String,
    val album: String = ""
)

object M3uPlaylistCodec {
    const val MAX_ENTRIES = 10_000

    fun encode(name: String, entries: List<M3uEntry>): String = buildString {
        append("#EXTM3U\n")
        val cleanName = sanitizeHeader(name)
        if (cleanName.isNotBlank()) {
            append("#PLAYLIST:").append(cleanName).append('\n')
        }
        entries.take(MAX_ENTRIES).forEach { entry ->
            val path = sanitizeHeader(entry.pathOrUri)
            if (path.isBlank()) return@forEach
            val duration = if (entry.durationSeconds > 0L) entry.durationSeconds else -1L
            val artist = sanitizeHeader(entry.artist)
            val title = sanitizeHeader(entry.title)
            val display = when {
                artist.isNotBlank() && title.isNotBlank() -> "$artist - $title"
                title.isNotBlank() -> title
                artist.isNotBlank() -> artist
                else -> "Unknown"
            }
            append("#EXTINF:").append(duration).append(',').append(display).append('\n')
            val album = sanitizeHeader(entry.album)
            if (album.isNotBlank()) {
                append("#EXTALB:").append(album).append('\n')
            }
            append(path).append('\n')
        }
    }

    fun decode(raw: String): Pair<String?, List<M3uEntry>> {
        val cleaned = raw.removePrefix("\uFEFF")
        val lines = cleaned.split(Regex("\\r\\n|\\n|\\r"))
        var playlistName: String? = null
        var pendingDuration = -1L
        var pendingArtist = ""
        var pendingTitle = ""
        var pendingAlbum = ""
        var hasPendingMeta = false
        val entries = mutableListOf<M3uEntry>()

        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            when {
                line.startsWith("#PLAYLIST:", ignoreCase = true) -> {
                    val value = sanitizeHeader(line.substringAfter(':'))
                    if (playlistName == null && value.isNotBlank()) {
                        playlistName = value
                    }
                }
                line.startsWith("#EXTINF:", ignoreCase = true) -> {
                    val payload = line.substringAfter(':')
                    val commaIndex = payload.indexOf(',')
                    val durationPart = if (commaIndex >= 0) payload.substring(0, commaIndex) else payload
                    val parsedDuration = durationPart.trim().toLongOrNull()
                    pendingDuration = if (parsedDuration != null && parsedDuration >= 0L) parsedDuration else -1L
                    val meta = if (commaIndex >= 0) sanitizeHeader(payload.substring(commaIndex + 1)) else ""
                    val sep = meta.indexOf(" - ")
                    if (sep > 0) {
                        pendingArtist = meta.substring(0, sep).trim()
                        pendingTitle = meta.substring(sep + 3).trim()
                    } else {
                        pendingArtist = ""
                        pendingTitle = meta
                    }
                    hasPendingMeta = true
                }
                line.startsWith("#EXTALB:", ignoreCase = true) -> {
                    pendingAlbum = sanitizeHeader(line.substringAfter(':'))
                }
                line.startsWith("#") -> continue
                else -> {
                    if (entries.size >= MAX_ENTRIES) break
                    val path = sanitizeHeader(line)
                    if (path.isNotBlank()) {
                        val fallbackTitle = path
                            .substringBefore('?')
                            .substringAfterLast('/')
                            .substringAfterLast('\\')
                            .substringBeforeLast('.')
                        val title = when {
                            hasPendingMeta && pendingTitle.isNotBlank() -> pendingTitle
                            fallbackTitle.isNotBlank() -> fallbackTitle
                            else -> path
                        }
                        entries.add(
                            M3uEntry(
                                title = title,
                                artist = if (hasPendingMeta) pendingArtist else "",
                                durationSeconds = if (hasPendingMeta) pendingDuration else -1L,
                                pathOrUri = path,
                                album = pendingAlbum
                            )
                        )
                    }
                    pendingDuration = -1L
                    pendingArtist = ""
                    pendingTitle = ""
                    pendingAlbum = ""
                    hasPendingMeta = false
                }
            }
        }
        return playlistName to entries
    }

    private fun sanitizeHeader(value: String): String = buildString(value.length) {
        for (ch in value) {
            if (ch >= ' ' && ch != '\u007F') append(ch)
        }
    }.trim()
}
