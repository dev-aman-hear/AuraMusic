package com.aman.auramusic.online

import com.aman.auramusic.online.lyrics.parser.LrcParser
import com.aman.auramusic.online.model.AudioSource
import com.aman.auramusic.online.model.OnlineSong
import com.aman.auramusic.online.network.extractor.DualTierStreamExtractor
import com.aman.auramusic.online.network.repository.OnlineMusicRepository
import com.aman.auramusic.online.player.LyricsManager
import com.aman.auramusic.online.player.OnlinePlaybackManager
import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OnlinePlaybackResilienceTest {

    private val sampleSong = OnlineSong(
        id = "abc123",
        title = "Night Drive",
        artist = "Test Artist",
        durationSeconds = 215L,
        source = AudioSource.YOUTUBE
    )

    @Test
    fun streamExpiryParsesExpireParamWithFiveMinuteSafetyMargin() {
        val nowMs = 1_700_000_000_000L
        val expireSec = (nowMs / 1000L) + 3600L
        val url = "https://rr1---sn.googlevideo.com/videoplayback?itag=251&expire=$expireSec&sig=xyz"

        val actual = OnlineMusicRepository.computeStreamExpiryMs(url, nowMs)
        val expected = expireSec * 1000L - 5L * 60L * 1000L

        assertEquals(expected, actual)
    }

    @Test
    fun streamExpiryFallsBackToFourHoursWhenMissingOrExpired() {
        val nowMs = 1_700_000_000_000L
        val missingUrl = "https://example.com/audio.mp4"
        val expiredUrl = "https://example.com/audio.mp4?expire=${(nowMs / 1000L) - 10L}"
        val expected = nowMs + 4L * 60L * 60L * 1000L

        assertEquals(expected, OnlineMusicRepository.computeStreamExpiryMs(missingUrl, nowMs))
        assertEquals(expected, OnlineMusicRepository.computeStreamExpiryMs(expiredUrl, nowMs))
    }

    @Test
    fun playerPayloadEscapesSpecialCharactersInVideoId() {
        val extractor = DualTierStreamExtractor()
        val profile = DualTierStreamExtractor.ClientProfile(
            name = "TEST",
            clientName = "WEB_REMIX",
            clientVersion = "1.20250601.01.00"
        )
        val rawId = "bad\"id\\with\nchars"
        val json = extractor.buildPlayerPayload(rawId, profile)
        val parsed = JsonParser.parseString(json).asJsonObject

        assertEquals(rawId, parsed.get("videoId").asString)
        assertEquals("WEB_REMIX", parsed.getAsJsonObject("context").getAsJsonObject("client").get("clientName").asString)
    }

    @Test
    fun parsePlayerResponseRejectsNonOkPlayabilityStatus() {
        val extractor = DualTierStreamExtractor()
        val body = """
            {
              "playabilityStatus": {"status": "LOGIN_REQUIRED"},
              "streamingData": {
                "adaptiveFormats": [
                  {"mimeType": "audio/webm; codecs=opus", "bitrate": 160000, "url": "https://cdn.example/a.webm"}
                ]
              }
            }
        """.trimIndent()

        assertNull(extractor.parsePlayerResponse(body, sampleSong, "IOS"))
    }

    @Test
    fun parsePlayerResponsePrefersOriginalAudioOverHigherBitrateAutoDubbed() {
        val extractor = DualTierStreamExtractor()
        val body = """
            {
              "playabilityStatus": {"status": "OK"},
              "streamingData": {
                "adaptiveFormats": [
                  {
                    "mimeType": "audio/webm; codecs=opus",
                    "bitrate": 256000,
                    "url": "https://cdn.example/dubbed.webm",
                    "audioTrack": {"isAutoDubbed": true}
                  },
                  {
                    "mimeType": "audio/webm; codecs=opus",
                    "bitrate": 160000,
                    "url": "https://cdn.example/original.webm",
                    "audioTrack": {"isAutoDubbed": false}
                  }
                ]
              }
            }
        """.trimIndent()

        val resolved = extractor.parsePlayerResponse(body, sampleSong, "ANDROID_VR")
        assertNotNull(resolved)
        assertEquals("https://cdn.example/original.webm", resolved!!.streamUrl)
        assertTrue(resolved.extractorTier.contains("ANDROID_VR"))
    }

    @Test
    fun lyricsCacheKeyBucketsDurationAndAvoidsRemixCollision() {
        val manager = LyricsManager()
        val original = sampleSong.copy(title = "  Night Drive ", artist = "Artist A", durationSeconds = 215L)
        val sameBucket = original.copy(title = "night drive", durationSeconds = 214L)
        val remix = original.copy(durationSeconds = 280L)

        assertEquals(manager.buildCacheKey(original), manager.buildCacheKey(sameBucket))
        assertNotEquals(manager.buildCacheKey(original), manager.buildCacheKey(remix))
    }

    @Test
    fun localCodecRoutingUsesExoPlayerForStandardAndVlcForExoticFormats() {
        assertTrue(OnlinePlaybackManager.shouldUseExoPlayerForLocal("MP3", "/music/track.mp3"))
        assertTrue(OnlinePlaybackManager.shouldUseExoPlayerForLocal("FLAC", "/music/lossless.flac"))
        assertTrue(OnlinePlaybackManager.shouldUseExoPlayerForLocal("OPUS", "/music/audio.opus"))
        assertTrue(OnlinePlaybackManager.shouldUseExoPlayerForLocal("AAC / ALAC", "/music/song.m4a"))
        assertFalse(OnlinePlaybackManager.shouldUseExoPlayerForLocal("WMA", "/music/old.wma"))
        assertFalse(OnlinePlaybackManager.shouldUseExoPlayerForLocal("APE", "/music/archive.ape"))
        assertFalse(OnlinePlaybackManager.shouldUseExoPlayerForLocal("DSF", "/music/sacd.dsf"))
        assertFalse(OnlinePlaybackManager.shouldUseExoPlayerForLocal("ALAC", "/music/master.alac"))
    }

    @Test
    fun extractorCircuitBreakerQuarantinesAfterRepeatedFailuresAndClearsOnSuccess() {
        val extractor = DualTierStreamExtractor()
        val now = 1_700_000_000_000L

        assertFalse(extractor.isQuarantined("IOS", now))
        extractor.recordStrategyFailure("IOS", now)
        assertFalse(extractor.isQuarantined("IOS", now))
        extractor.recordStrategyFailure("IOS", now)
        assertTrue(extractor.isQuarantined("IOS", now + 60_000L))
        assertFalse(extractor.isQuarantined("IOS", now + 6L * 60_000L))

        extractor.recordStrategySuccess("IOS")
        assertFalse(extractor.isQuarantined("IOS", now + 60_000L))
    }

    @Test
    fun lrcParserParsesSyncedTimestampsAndPlainFallback() {
        val parsed = LrcParser.parse(
            lrcContent = "[ti:Test]\n[00:12.50]First line\n[01:02.05]Second line",
            trackName = "Test",
            durationSeconds = 120L
        )
        assertTrue(parsed.isSynced)
        assertEquals(2, parsed.lines.size)
        assertEquals(12_500L, parsed.lines[0].startMs)
        assertEquals("First line", parsed.lines[0].lineText)
        assertEquals(62_050L, parsed.lines[1].startMs)

        val plain = LrcParser.parse(lrcContent = "", plainLyrics = "Line one\nLine two")
        assertFalse(plain.isSynced)
        assertEquals("Line one\nLine two", plain.plainLyrics)
    }
}
