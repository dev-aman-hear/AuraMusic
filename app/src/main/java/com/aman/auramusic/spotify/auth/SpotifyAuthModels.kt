/*
 * Adapted from Exhale (GPL-3.0). Copyright and license notices preserved.
 * Modified for Aura Music to use auramusic://callback and track granted OAuth scopes.
 */
package com.aman.auramusic.spotify.auth

import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

data class SpotifyTokens(
    val clientId: String,
    val accessToken: String,
    val refreshToken: String?,
    val expiresAtMillis: Long,
    val scope: String = "",
    val accountId: String = ""
) {
    init {
        require(clientId.matches(Regex("[a-fA-F0-9]{32}"))) { "Invalid Spotify client ID format" }
        require(accessToken.isNotBlank()) { "Access token must not be blank" }
        require(expiresAtMillis > 0) { "Expiry timestamp must be positive" }
    }

    fun isFresh(nowMillis: Long, marginMillis: Long = 60_000L): Boolean {
        require(marginMillis >= 0)
        return nowMillis >= 0 && nowMillis < expiresAtMillis && expiresAtMillis - nowMillis > marginMillis
    }

    override fun toString(): String =
        "SpotifyTokens(clientId=$clientId, expiresAtMillis=$expiresAtMillis, accountId=$accountId)"
}

data class SpotifyAuthorization(
    val state: String,
    val verifier: String,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val isReconnect: Boolean = false,
    val flow: String = "manager"
) {
    init {
        require(state.isNotBlank())
        require(verifier.matches(Regex("[A-Za-z0-9._~-]{43,128}")))
    }

    val challenge: String get() = challenge(verifier)

    override fun toString(): String = "SpotifyAuthorization"

    companion object {
        fun create(
            random: SecureRandom = SecureRandom(),
            createdAtMillis: Long = System.currentTimeMillis(),
            isReconnect: Boolean = false
        ): SpotifyAuthorization = SpotifyAuthorization(
            state = encode(ByteArray(32).also(random::nextBytes)),
            verifier = encode(ByteArray(64).also(random::nextBytes)),
            createdAtMillis = createdAtMillis,
            isReconnect = isReconnect
        )

        fun challenge(verifier: String): String =
            encode(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(StandardCharsets.US_ASCII)))

        private fun encode(bytes: ByteArray): String =
            Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }
}

data class SpotifyAuthorizationCallback(
    val code: String?,
    val error: String?
) {
    override fun toString(): String = "SpotifyAuthorizationCallback"
}

internal fun parseSpotifyAuthCallback(
    rawUri: String,
    expectedState: String,
    expectedScheme: String = "auramusic",
    expectedAuthority: String = "callback"
): SpotifyAuthorizationCallback? {
    if (expectedState.isBlank() || rawUri.length > 8192) return null
    val uri = runCatching { URI(rawUri) }.getOrNull() ?: return null
    if (uri.scheme != expectedScheme || uri.rawAuthority != expectedAuthority) return null
    val path = uri.rawPath.orEmpty()
    if ((path.isNotEmpty() && path != "/") || uri.rawFragment != null) return null

    val parameters = LinkedHashMap<String, String>()
    for (part in uri.rawQuery.orEmpty().split('&').filter(String::isNotEmpty)) {
        val pair = part.split('=', limit = 2)
        if (pair.size != 2) return null
        val name = runCatching { URLDecoder.decode(pair[0], "UTF-8") }.getOrNull() ?: return null
        val value = runCatching { URLDecoder.decode(pair[1], "UTF-8") }.getOrNull() ?: return null
        if (parameters.put(name, value) != null) return null
    }
    val state = parameters["state"] ?: return null
    if (!MessageDigest.isEqual(
            state.toByteArray(StandardCharsets.UTF_8),
            expectedState.toByteArray(StandardCharsets.UTF_8)
        )
    ) {
        return null
    }
    val code = parameters["code"]?.takeIf(String::isNotBlank)
    val error = parameters["error"]?.takeIf(String::isNotBlank)
    if ((code == null) == (error == null)) return null
    return SpotifyAuthorizationCallback(code = code, error = error)
}
