package com.aman.auramusic.download

import com.aman.auramusic.online.model.AudioSource
import com.aman.auramusic.online.model.OnlineSong
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DownloadSubsystemTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `sanitizeSegment prevents path traversal and illegal characters`() {
        val cleaned = DownloadFileManager.sanitizeSegment("../../bad:name*?", 40)
        assertFalse(cleaned.contains(".."))
        assertFalse(cleaned.contains("/"))
        assertFalse(cleaned.contains("\\"))
        assertFalse(cleaned.contains(":"))
    }

    @Test
    fun `hasValidAudioSignature accepts valid audio headers and rejects html or json`() {
        val mp4 = tempFolder.newFile("valid.m4a").apply {
            writeBytes(byteArrayOf(0x00, 0x00, 0x00, 0x20, 'f'.code.toByte(), 't'.code.toByte(), 'y'.code.toByte(), 'p'.code.toByte()))
        }
        assertTrue(DownloadFileManager.hasValidAudioSignature(mp4))

        val mp3 = tempFolder.newFile("valid.mp3").apply {
            writeBytes(byteArrayOf('I'.code.toByte(), 'D'.code.toByte(), '3'.code.toByte(), 0x04, 0x00))
        }
        assertTrue(DownloadFileManager.hasValidAudioSignature(mp3))

        val html = tempFolder.newFile("error.html").apply {
            writeText("<html><body>403 Forbidden</body></html>")
        }
        assertFalse(DownloadFileManager.hasValidAudioSignature(html))

        val json = tempFolder.newFile("error.json").apply {
            writeText("""{"error":"unauthorized"}""")
        }
        assertFalse(DownloadFileManager.hasValidAudioSignature(json))

        val empty = tempFolder.newFile("empty.m4a")
        assertFalse(DownloadFileManager.hasValidAudioSignature(empty))
    }

    @Test
    fun `sourceResolver reports unsupported for blank metadata and already local for local tracks`() = runBlocking {
        val resolver = DownloadSourceResolver()
        val blankYt = OnlineSong(id = "dQw4w9WgXcQ", title = "", artist = "", source = AudioSource.YOUTUBE)
        val ytRes = resolver.resolveForDownload(blankYt)
        assertTrue(ytRes is DownloadSourceResult.Unsupported)

        val localSong = OnlineSong(id = "local_1", title = "Local", artist = "Artist", source = AudioSource.LOCAL)
        val localRes = resolver.resolveForDownload(localSong)
        assertEquals(DownloadSourceResult.AlreadyLocal, localRes)
    }
}
