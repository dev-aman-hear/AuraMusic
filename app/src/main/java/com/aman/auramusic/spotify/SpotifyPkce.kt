package com.aman.auramusic.spotify

import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

object SpotifyPkce {
    private val random = SecureRandom()

    fun base64UrlNoPadding(bytes: ByteArray): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)

    fun generateCodeVerifier(): String =
        base64UrlNoPadding(ByteArray(48).also(random::nextBytes))

    fun generateState(): String =
        base64UrlNoPadding(ByteArray(32).also(random::nextBytes))

    fun deriveCodeChallenge(verifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(verifier.toByteArray(StandardCharsets.US_ASCII))
        return base64UrlNoPadding(digest)
    }

    fun buildAuthorizeUrl(
        clientId: String,
        state: String,
        codeChallenge: String,
        redirectUri: String = SpotifyConfig.REDIRECT_URI,
        scope: String = SpotifyConfig.SCOPE_STRING,
        showDialog: Boolean = false
    ): String {
        val params = linkedMapOf(
            "client_id" to clientId,
            "response_type" to "code",
            "redirect_uri" to redirectUri,
            "state" to state,
            "code_challenge_method" to "S256",
            "code_challenge" to codeChallenge,
            "scope" to scope
        )
        if (showDialog) {
            params["show_dialog"] = "true"
        }
        val query = params.entries.joinToString("&") { (key, value) ->
            "${URLEncoder.encode(key, StandardCharsets.UTF_8.name())}=${URLEncoder.encode(value, StandardCharsets.UTF_8.name())}"
        }
        return "${SpotifyConfig.AUTHORIZE_ENDPOINT}?$query"
    }

    internal fun parseCallback(
        rawUri: String,
        expectedState: String?,
        createdAtMs: Long?,
        nowMs: Long = System.currentTimeMillis(),
        ttlMs: Long = SpotifyConfig.PENDING_AUTH_TTL_MS
    ): SpotifyCallbackResult {
        val parsed = runCatching { URI(rawUri) }.getOrNull() ?: return SpotifyCallbackResult.Ignore
        val scheme = parsed.scheme.orEmpty()
        val authority = parsed.rawAuthority.orEmpty()
        val path = parsed.path.orEmpty()
        if (scheme != SpotifyConfig.REDIRECT_SCHEME ||
            authority != SpotifyConfig.REDIRECT_HOST ||
            (path.isNotEmpty() && path != "/")
        ) {
            return SpotifyCallbackResult.Ignore
        }
        if (expectedState.isNullOrBlank() || createdAtMs == null) {
            return SpotifyCallbackResult.Error("No pending Spotify sign-in. Start again from Settings.")
        }
        val params = parseQueryParams(parsed.rawQuery)
        val returnedState = params["state"]?.singleOrNull()
        if (returnedState != expectedState) {
            return SpotifyCallbackResult.Error("This reply does not match the latest sign-in. Please retry.")
        }
        val ageMs = nowMs - createdAtMs
        if (ageMs !in 0L..ttlMs) {
            return SpotifyCallbackResult.Error("Spotify sign-in expired. Please try again.")
        }
        val error = params["error"]?.singleOrNull()
        if (!error.isNullOrBlank()) {
            val friendly = when (error) {
                "access_denied" -> "Spotify sign-in was cancelled."
                else -> "Spotify did not grant access ($error). Please try again."
            }
            return SpotifyCallbackResult.Error(friendly)
        }
        val code = params["code"]?.singleOrNull()
        if (code.isNullOrBlank()) {
            return SpotifyCallbackResult.Error("Spotify did not return an authorization code. Please try again.")
        }
        return SpotifyCallbackResult.Success(code)
    }

    internal fun parseQueryParams(rawQuery: String?): Map<String, List<String>> {
        if (rawQuery.isNullOrBlank()) return emptyMap()
        val result = linkedMapOf<String, MutableList<String>>()
        rawQuery.split('&').forEach { pair ->
            if (pair.isEmpty()) return@forEach
            val idx = pair.indexOf('=')
            val key = URLDecoder.decode(if (idx >= 0) pair.substring(0, idx) else pair, StandardCharsets.UTF_8.name())
            val value = if (idx >= 0) URLDecoder.decode(pair.substring(idx + 1), StandardCharsets.UTF_8.name()) else ""
            result.getOrPut(key) { mutableListOf() }.add(value)
        }
        return result
    }

    fun isSafeSpotifyWebUrl(url: String): Boolean =
        url.startsWith("https://open.spotify.com/")

    fun toWebUrl(uriOrUrl: String, fallbackType: String = "track"): String {
        val trimmed = uriOrUrl.trim()
        if (isSafeSpotifyWebUrl(trimmed)) return trimmed
        val uriMatch = Regex("""^spotify:(track|playlist|artist|album):([a-zA-Z0-9]+)$""").matchEntire(trimmed)
        if (uriMatch != null) {
            val type = uriMatch.groupValues[1]
            val id = uriMatch.groupValues[2]
            return "https://open.spotify.com/$type/$id"
        }
        if (trimmed.matches(Regex("""^[a-zA-Z0-9]{15,32}$"""))) {
            return "https://open.spotify.com/$fallbackType/$trimmed"
        }
        return ""
    }
}
