package com.aman.auramusic.spotify

import com.aman.auramusic.spotify.auth.SpotifyAuthException
import com.aman.auramusic.spotify.auth.SpotifyAuthFailure
import com.aman.auramusic.spotify.auth.SpotifyAuthorization
import com.aman.auramusic.spotify.auth.SpotifyAuthorizationService
import com.aman.auramusic.spotify.auth.SpotifyCredentialPurpose
import com.aman.auramusic.spotify.auth.SpotifyCredentialStore
import com.aman.auramusic.spotify.auth.SpotifySessionState
import com.aman.auramusic.spotify.auth.SpotifyTokenSession
import com.aman.auramusic.spotify.auth.SpotifyTokens
import com.aman.auramusic.spotify.auth.parseSpotifyAuthCallback
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class SpotifyAuthSessionTest {

    private val validClientId = "729b9eedc1be4579be5b0da073194463"

    private class FakeStore : SpotifyCredentialStore {
        val map = mutableMapOf<SpotifyCredentialPurpose, SpotifyTokens>()
        override suspend fun read(purpose: SpotifyCredentialPurpose): SpotifyTokens? = map[purpose]
        override suspend fun save(purpose: SpotifyCredentialPurpose, tokens: SpotifyTokens) { map[purpose] = tokens }
        override suspend fun clear(purpose: SpotifyCredentialPurpose) { map.remove(purpose) }
        override suspend fun clearAll() { map.clear() }
    }

    @Test
    fun tokensToStringRedactsSecrets() {
        val tokens = SpotifyTokens(
            clientId = validClientId,
            accessToken = "super-secret-access",
            refreshToken = "super-secret-refresh",
            expiresAtMillis = 999_999L
        )
        val rendered = tokens.toString()
        assertFalse(rendered.contains("super-secret-access"))
        assertFalse(rendered.contains("super-secret-refresh"))
    }

    @Test
    fun authorizationCallbackRejectsDuplicatesAndInvalidStates() {
        val auth = SpotifyAuthorization.create()
        val ok = parseSpotifyAuthCallback("auramusic://callback?code=abc&state=${auth.state}", auth.state)
        assertEquals("abc", ok?.code)
        assertNull(ok?.error)

        assertNull(parseSpotifyAuthCallback("auramusic://callback?code=abc&code=def&state=${auth.state}", auth.state))
        assertNull(parseSpotifyAuthCallback("auramusic://callback?code=abc&state=wrong", auth.state))
        assertNull(parseSpotifyAuthCallback("auramusic://callback?code=abc&error=denied&state=${auth.state}", auth.state))
        assertNull(parseSpotifyAuthCallback("https://other.example/callback?code=abc&state=${auth.state}", auth.state))
    }

    @Test
    fun tokenSessionCoalescesConcurrentRefreshes() = runBlocking {
        var now = 100_000L
        val store = FakeStore()
        val refreshCount = AtomicInteger(0)
        val authService = object : SpotifyAuthorizationService {
            override suspend fun exchange(clientId: String, code: String, verifier: String, redirectUri: String) =
                error("unused")

            override suspend fun refresh(tokens: SpotifyTokens): SpotifyTokens {
                refreshCount.incrementAndGet()
                delay(50)
                return tokens.copy(accessToken = "refreshed-token", expiresAtMillis = now + 3_600_000L)
            }
        }
        val session = SpotifyTokenSession(store, authService, SpotifyCredentialPurpose.CATALOG, nowMillis = { now })
        session.accept(SpotifyTokens(validClientId, "old-token", "refresh-1", now + 10_000L, scope = "user-read-private"))

        val results = (1..5).map {
            async { session.accessToken(forceRefresh = true) }
        }.awaitAll()

        assertEquals(listOf("refreshed-token", "refreshed-token", "refreshed-token", "refreshed-token", "refreshed-token"), results)
        assertEquals(1, refreshCount.get())
    }

    @Test
    fun tokenSessionClearsCredentialsWhenRefreshExpired() = runBlocking {
        val now = 100_000L
        val store = FakeStore()
        val authService = object : SpotifyAuthorizationService {
            override suspend fun exchange(clientId: String, code: String, verifier: String, redirectUri: String) =
                error("unused")

            override suspend fun refresh(tokens: SpotifyTokens): SpotifyTokens {
                throw SpotifyAuthException(SpotifyAuthFailure.EXPIRED)
            }
        }
        val session = SpotifyTokenSession(store, authService, SpotifyCredentialPurpose.CATALOG, nowMillis = { now })
        session.accept(SpotifyTokens(validClientId, "old-token", "refresh-1", now + 5_000L))

        val error = try {
            session.accessToken(forceRefresh = false)
            null
        } catch (e: SpotifyAuthException) {
            e
        }
        assertEquals(SpotifyAuthFailure.EXPIRED, error?.reason)
        assertTrue(session.state.value is SpotifySessionState.SignedOut)
        assertNull(store.read(SpotifyCredentialPurpose.CATALOG))
    }

    @Test
    fun trackMapperScoresExactMatchHigherThanWrongTrack() {
        val mapper = SpotifyTrackMapper()
        val exact = mapper.matchScore(
            spotifyTitle = "Blinding Lights (Remastered)",
            spotifyArtist = "The Weeknd",
            spotifyDurationMs = 200_000L,
            candidateTitle = "Blinding Lights",
            candidateArtist = "The Weeknd",
            candidateDurationSec = 201L
        )
        val wrong = mapper.matchScore(
            spotifyTitle = "Blinding Lights",
            spotifyArtist = "The Weeknd",
            spotifyDurationMs = 200_000L,
            candidateTitle = "Completely Different Song",
            candidateArtist = "Other Artist",
            candidateDurationSec = 310L
        )
        assertTrue("Expected exact score ($exact) >= 0.9", exact >= 0.9)
        assertTrue("Expected wrong score ($wrong) < 0.3", wrong < 0.3)
    }

    @Test
    fun offlineModeRespectsReasonPrecedence() {
        SpotifyOfflineMode.setManual(false)
        SpotifyOfflineMode.setNoSession(false)
        SpotifyOfflineMode.setSlow(false)
        assertNull(SpotifyOfflineMode.reason.value)
        assertFalse(SpotifyOfflineMode.active.value)

        SpotifyOfflineMode.setSlow(true)
        assertEquals(SpotifyOfflineMode.Reason.SLOW, SpotifyOfflineMode.reason.value)

        SpotifyOfflineMode.setNoSession(true)
        assertEquals(SpotifyOfflineMode.Reason.NO_SESSION, SpotifyOfflineMode.reason.value)

        SpotifyOfflineMode.setManual(true)
        assertEquals(SpotifyOfflineMode.Reason.MANUAL, SpotifyOfflineMode.reason.value)

        SpotifyOfflineMode.setManual(false)
        SpotifyOfflineMode.setNoSession(false)
        SpotifyOfflineMode.setSlow(false)
        assertFalse(SpotifyOfflineMode.active.value)
    }

    @Test
    fun accountCapabilitiesReflectFreeAndGrantedScopes() {
        val freeProfile = SpotifyUserProfile(id = "u1", displayName = "Alex", product = "free")
        val caps = SpotifyAccountCapabilities.from(freeProfile, "user-read-private playlist-read-private", isConnected = true)
        assertTrue(caps.isConnected)
        assertFalse(caps.isPremium)
        assertEquals("Free", caps.tierLabel)
        assertTrue(caps.canReadPlaylists)
        assertFalse(caps.canReadLikedSongs)
        assertFalse(caps.canReadFollowedArtists)
        assertTrue(caps.canOpenInOfficialApp)
    }
}
