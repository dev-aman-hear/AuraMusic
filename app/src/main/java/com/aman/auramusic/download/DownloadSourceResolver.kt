package com.aman.auramusic.download

import com.aman.auramusic.online.model.AudioSource
import com.aman.auramusic.online.model.OnlineSong
import com.aman.auramusic.online.network.repository.OnlineMusicRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface DownloadSourceResult {
    data class Authorized(
        val streamUrl: String,
        val mimeType: String,
        val extension: String,
        val resolvedSong: OnlineSong
    ) : DownloadSourceResult

    data object AlreadyLocal : DownloadSourceResult
    data class Unsupported(val reason: String) : DownloadSourceResult
    data class Error(val reason: String) : DownloadSourceResult
}

/**
 * Provider-aware download capability resolver.
 * Resolves authorized direct audio streams from JioSaavn (or matches YouTube/Spotify
 * track metadata to an authorized JioSaavn 320k stream when available).
 */
class DownloadSourceResolver(
    private val repository: OnlineMusicRepository = OnlineMusicRepository(),
    private val bitrate: () -> String = { "320" }
) {
    suspend fun resolveForDownload(song: OnlineSong): DownloadSourceResult = withContext(Dispatchers.IO) {
        when (song.source) {
            AudioSource.LOCAL -> DownloadSourceResult.AlreadyLocal

            AudioSource.JIOSAAVN -> resolveJioSaavnDirect(song)

            AudioSource.YOUTUBE, AudioSource.SPOTIFY, AudioSource.ALL -> {
                val query = "${song.title} ${song.artist}".trim()
                if (query.isBlank()) {
                    return@withContext DownloadSourceResult.Unsupported(
                        "Cannot resolve downloadable audio without track title."
                    )
                }
                val candidates = try {
                    repository.search(query, AudioSource.JIOSAAVN).ifEmpty {
                        val cleanedTitle = cleanSearchTitle(song.title)
                        if (cleanedTitle.isNotBlank() && cleanedTitle != query) {
                            repository.search(cleanedTitle, AudioSource.JIOSAAVN)
                        } else {
                            emptyList()
                        }
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Throwable) {
                    emptyList()
                }
                val normalizedTitle = cleanSearchTitle(song.title).lowercase()
                val bestMatch = candidates.firstOrNull { cand ->
                    val ct = cand.title.trim().lowercase()
                    ct == normalizedTitle || ct.contains(normalizedTitle) || normalizedTitle.contains(ct)
                } ?: candidates.firstOrNull()

                if (bestMatch == null) {
                    val directFallback = directHttpAudioFallback(song)
                    if (directFallback != null) return@withContext directFallback
                    return@withContext DownloadSourceResult.Unsupported(
                        "No authorized offline download available for \"${song.title}\"."
                    )
                }
                resolveJioSaavnDirect(bestMatch)
            }
        }
    }

    private suspend fun resolveJioSaavnDirect(song: OnlineSong): DownloadSourceResult {
        val resolved = try {
            repository.resolveStream(song, bitrate())
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            null
        } ?: return directHttpAudioFallback(song)
            ?: DownloadSourceResult.Error("Failed to resolve JioSaavn download stream.")

        val url = resolved.streamUrl.trim()
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            return directHttpAudioFallback(song)
                ?: DownloadSourceResult.Error("Provider did not return a valid HTTP audio URL.")
        }
        val (ext, mime) = inferFormat(url)
        return DownloadSourceResult.Authorized(
            streamUrl = url,
            mimeType = mime,
            extension = ext,
            resolvedSong = resolved
        )
    }

    private fun directHttpAudioFallback(song: OnlineSong): DownloadSourceResult.Authorized? {
        val rawUrl = song.streamUrl.trim()
        if (!rawUrl.startsWith("http://") && !rawUrl.startsWith("https://")) return null
        if (rawUrl.contains("youtube.com/watch", ignoreCase = true) ||
            rawUrl.contains("youtu.be/", ignoreCase = true)
        ) return null
        val looksLikeAudio = rawUrl.contains(".mp4", ignoreCase = true) ||
            rawUrl.contains(".m4a", ignoreCase = true) ||
            rawUrl.contains(".mp3", ignoreCase = true) ||
            rawUrl.contains(".aac", ignoreCase = true) ||
            rawUrl.contains(".flac", ignoreCase = true) ||
            rawUrl.contains("saavncdn.com", ignoreCase = true)
        if (!looksLikeAudio) return null
        val (ext, mime) = inferFormat(rawUrl)
        return DownloadSourceResult.Authorized(
            streamUrl = rawUrl,
            mimeType = mime,
            extension = ext,
            resolvedSong = song
        )
    }

    private fun inferFormat(url: String): Pair<String, String> = when {
        url.contains(".mp3", ignoreCase = true) -> "mp3" to "audio/mpeg"
        url.contains(".flac", ignoreCase = true) -> "flac" to "audio/flac"
        url.contains(".aac", ignoreCase = true) -> "aac" to "audio/aac"
        else -> "m4a" to "audio/mp4"
    }

    private fun cleanSearchTitle(title: String): String {
        return title
            .replace(TITLE_NOISE_REGEX, " ")
            .replace(WHITESPACE_REGEX, " ")
            .trim()
    }

    private companion object {
        val TITLE_NOISE_REGEX = Regex("\\s*[\\[(][^\\])]*(official|video|audio|lyrics|hd|4k|feat\\.?|ft\\.?)[^\\])]*[\\])]", RegexOption.IGNORE_CASE)
        val WHITESPACE_REGEX = Regex("\\s+")
    }
}
