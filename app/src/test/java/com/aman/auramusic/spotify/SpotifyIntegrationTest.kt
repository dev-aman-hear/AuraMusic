package com.aman.auramusic.spotify

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class SpotifyIntegrationTest {

    @Test
    fun pkceChallengeMatchesRfc7636Vector() {
        val verifier = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"
        val expectedChallenge = "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM"
        assertEquals(expectedChallenge, SpotifyPkce.deriveCodeChallenge(verifier))
    }

    @Test
    fun generatedVerifierAndStateAreUrlSafeAndUnique() {
        val v1 = SpotifyPkce.generateCodeVerifier()
        val v2 = SpotifyPkce.generateCodeVerifier()
        assertNotEquals(v1, v2)
        assertTrue(v1.length in 43..128)
        assertFalse(v1.contains("="))
        assertFalse(v1.contains("+"))
        assertFalse(v1.contains("/"))
    }

    @Test
    fun authorizeUrlContainsRequiredPkceParamsAndScopes() {
        val url = SpotifyPkce.buildAuthorizeUrl(
            clientId = "test-client",
            state = "state-123",
            codeChallenge = "challenge-456",
            showDialog = true
        )
        assertTrue(url.startsWith("https://accounts.spotify.com/authorize?"))
        assertTrue(url.contains("client_id=test-client"))
        assertTrue(url.contains("response_type=code"))
        assertTrue(url.contains("code_challenge_method=S256"))
        assertTrue(url.contains("code_challenge=challenge-456"))
        assertTrue(url.contains("state=state-123"))
        assertTrue(url.contains("show_dialog=true"))
        assertTrue(url.contains("playlist-read-private"))
        assertTrue(url.contains("user-library-read"))
        assertTrue(url.contains("user-follow-read"))
    }

    @Test
    fun callbackParsingHandlesValidErrorExpiredAndForeignUris() {
        val now = 1_000_000L
        assertEquals(
            SpotifyCallbackResult.Ignore,
            SpotifyPkce.parseCallback("https://example.com/callback?code=abc&state=s1", "s1", now - 1000L, now)
        )
        assertEquals(
            SpotifyCallbackResult.Success("auth-code-1"),
            SpotifyPkce.parseCallback("auramusic://callback?code=auth-code-1&state=s1", "s1", now - 5000L, now)
        )
        assertTrue(
            SpotifyPkce.parseCallback("auramusic://callback?code=abc&state=wrong", "s1", now - 1000L, now)
                is SpotifyCallbackResult.Error
        )
        assertTrue(
            SpotifyPkce.parseCallback("auramusic://callback?code=abc&state=s1", "s1", now - 700_000L, now)
                is SpotifyCallbackResult.Error
        )
        val denied = SpotifyPkce.parseCallback("auramusic://callback?error=access_denied&state=s1", "s1", now - 1000L, now)
        assertTrue(denied is SpotifyCallbackResult.Error)
        assertTrue((denied as SpotifyCallbackResult.Error).message.contains("cancelled", ignoreCase = true))
    }

    @Test
    fun tokenExpiryRespectsBuffer() {
        val now = 100_000L
        val valid = SpotifyAuthTokens("access", "refresh", now + 120_000L)
        val expiringSoon = SpotifyAuthTokens("access", "refresh", now + 30_000L)
        val emptyAccess = SpotifyAuthTokens("", "refresh", now + 120_000L)
        assertFalse(valid.isExpired(now))
        assertTrue(expiringSoon.isExpired(now))
        assertTrue(emptyAccess.isExpired(now))
    }

    @Test
    fun parseTokenResponseKeepsExistingRefreshWhenNotRotated() {
        val json = JSONObject("""{"access_token":"new-access","expires_in":3600,"scope":"user-read-private"}""")
        val tokens = SpotifyApiClient.parseTokenResponse(json, existingRefreshToken = "old-refresh", nowMs = 5000L)
        assertEquals("new-access", tokens.accessToken)
        assertEquals("old-refresh", tokens.refreshToken)
        assertEquals(5000L + 3_600_000L, tokens.expiresAtMs)
        assertEquals("user-read-private", tokens.scope)
    }

    @Test
    fun parseProfileHandlesFreeAndMissingDisplayName() {
        val json = JSONObject("""{"id":"user42","display_name":null,"product":"free","images":[{"url":"https://i.scdn.co/image/abc"}]}""")
        val profile = SpotifyApiClient.parseProfile(json)
        assertEquals("user42", profile.id)
        assertEquals("user42", profile.label)
        assertEquals("Free", profile.subscriptionLabel)
        assertEquals("https://i.scdn.co/image/abc", profile.imageUrl)
    }

    @Test
    fun parsePlaylistItemsSupports2026ItemAndLegacyTrackShapes() {
        val json = JSONObject(
            """
            {
              "total": 4,
              "next": "https://api.spotify.com/v1/playlists/p1/items?offset=100",
              "items": [
                {"item": {"id":"t1","type":"track","name":"First","duration_ms":180000,"is_playable":true,"artists":[{"name":"A"}],"album":{"name":"Alb","images":[{"url":"https://i.scdn.co/1"}]}}},
                {"track": {"id":"t2","type":"track","name":"Second","duration_ms":200000,"is_playable":false,"artists":[{"name":"B"}]}},
                {"item": {"id":"e1","type":"episode","name":"Podcast"}},
                {"item": null}
              ]
            }
            """.trimIndent()
        )
        val page = SpotifyApiClient.parsePlaylistItemsPage(json)
        assertEquals(listOf("First", "Second"), page.items.map { it.name })
        assertTrue(page.items[0].isPlayable)
        assertFalse(page.items[1].isPlayable)
        assertEquals("https://api.spotify.com/v1/playlists/p1/items?offset=100", page.nextUrl)
    }

    @Test
    fun parseFollowedArtistsExtractsAfterCursor() {
        val json = JSONObject(
            """
            {
              "artists": {
                "total": 2,
                "cursors": {"after": "artist1"},
                "items": [
                  {"id":"artist1","name":"Artist One","genres":["indie"],"followers":{"total":1200},"images":[{"url":"https://i.scdn.co/a1"}]}
                ]
              }
            }
            """.trimIndent()
        )
        val page = SpotifyApiClient.parseFollowedArtistsPage(json)
        assertEquals(1, page.items.size)
        assertEquals("artist1", page.nextCursor)
        assertEquals("Artist One", page.items.first().name)
        assertEquals(1200, page.items.first().followers)
    }

    @Test
    fun parseRecentlyPlayedDeduplicatesWhilePreservingOrder() {
        val json = JSONObject(
            """
            {
              "items": [
                {"track": {"id":"t1","type":"track","name":"One","artists":[{"name":"X"}]}},
                {"track": {"id":"t2","type":"track","name":"Two","artists":[{"name":"Y"}]}},
                {"track": {"id":"t1","type":"track","name":"One","artists":[{"name":"X"}]}}
              ]
            }
            """.trimIndent()
        )
        val tracks = SpotifyApiClient.parseRecentlyPlayed(json)
        assertEquals(listOf("t1", "t2"), tracks.map { it.id })
    }

    @Test
    fun toWebUrlAndApiGuardRejectUntrustedHosts() {
        assertEquals("https://open.spotify.com/track/4iV5W9uYEdYUVa79Axb7Rh", SpotifyPkce.toWebUrl("spotify:track:4iV5W9uYEdYUVa79Axb7Rh"))
        assertEquals("https://open.spotify.com/playlist/37i9dQZF1DXcBWIGoYBM5M", SpotifyPkce.toWebUrl("https://open.spotify.com/playlist/37i9dQZF1DXcBWIGoYBM5M"))
        assertEquals("", SpotifyPkce.toWebUrl("https://evil.example/track/123"))
        assertTrue(SpotifyApiClient.isValidSpotifyApiUrl("https://api.spotify.com/v1/me/playlists?offset=50"))
        assertFalse(SpotifyApiClient.isValidSpotifyApiUrl("https://evil.example/v1/me"))
    }
}
