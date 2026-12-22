/*
 * Adapted from Exhale (GPL-3.0). Copyright and license notices preserved.
 * Uses Aura Music's OkHttpClient with followRedirects disabled and strict Bearer validation.
 */
package com.aman.auramusic.spotify.auth

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

class SpotifyOAuthApi(
    baseClient: OkHttpClient = OkHttpClient(),
    private val tokenUrl: String = "https://accounts.spotify.com/api/token",
    private val nowMillis: () -> Long = System::currentTimeMillis
) : SpotifyAuthorizationService {

    private val client: OkHttpClient = baseClient.newBuilder()
        .followRedirects(false)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .callTimeout(20, TimeUnit.SECONDS)
        .build()

    override suspend fun exchange(
        clientId: String,
        code: String,
        verifier: String,
        redirectUri: String
    ): SpotifyTokens = request(
        clientId = clientId,
        form = FormBody.Builder()
            .add("grant_type", "authorization_code")
            .add("client_id", clientId)
            .add("code", code)
            .add("code_verifier", verifier)
            .add("redirect_uri", redirectUri)
            .build(),
        existingRefresh = null,
        existingScope = "",
        existingAccountId = ""
    )

    override suspend fun refresh(tokens: SpotifyTokens): SpotifyTokens {
        val refreshToken = tokens.refreshToken?.takeIf(String::isNotBlank)
            ?: throw SpotifyAuthException(SpotifyAuthFailure.EXPIRED)
        return request(
            clientId = tokens.clientId,
            form = FormBody.Builder()
                .add("grant_type", "refresh_token")
                .add("refresh_token", refreshToken)
                .add("client_id", tokens.clientId)
                .build(),
            existingRefresh = refreshToken,
            existingScope = tokens.scope,
            existingAccountId = tokens.accountId
        )
    }

    private suspend fun request(
        clientId: String,
        form: FormBody,
        existingRefresh: String?,
        existingScope: String,
        existingAccountId: String
    ): SpotifyTokens {
        try {
            val (statusCode, body) = withContext(Dispatchers.IO) {
                val req = Request.Builder().url(tokenUrl).post(form).build()
                client.newCall(req).execute().use { response ->
                    response.code to response.body?.string().orEmpty()
                }
            }
            if (body.length > 65_536) {
                throw SpotifyAuthException(SpotifyAuthFailure.INVALID_RESPONSE)
            }
            val json = JSONObject(body)
            if (statusCode !in 200..299) {
                val reason = when (json.optString("error")) {
                    "invalid_grant" -> SpotifyAuthFailure.EXPIRED
                    "access_denied" -> SpotifyAuthFailure.DENIED
                    else -> if (statusCode >= 500 || statusCode == 429) {
                        SpotifyAuthFailure.CONNECTION
                    } else {
                        SpotifyAuthFailure.INVALID_RESPONSE
                    }
                }
                throw SpotifyAuthException(reason)
            }
            val access = json.optString("access_token").takeIf(String::isNotBlank)
                ?: throw SpotifyAuthException(SpotifyAuthFailure.INVALID_RESPONSE)
            if (!json.optString("token_type").equals("Bearer", ignoreCase = true)) {
                throw SpotifyAuthException(SpotifyAuthFailure.INVALID_RESPONSE)
            }
            val expires = json.optLong("expires_in", -1L).takeIf { it in 1L..86_400L }
                ?: throw SpotifyAuthException(SpotifyAuthFailure.INVALID_RESPONSE)
            val now = nowMillis()
            if (now <= 0L || now > Long.MAX_VALUE - expires * 1000L) {
                throw SpotifyAuthException(SpotifyAuthFailure.INVALID_RESPONSE)
            }
            val returnedRefresh = json.optString("refresh_token").takeIf { it.isNotBlank() && it != "null" }
            val scope = json.optString("scope").takeIf { it.isNotBlank() && it != "null" } ?: existingScope
            return SpotifyTokens(
                clientId = clientId,
                accessToken = access,
                refreshToken = returnedRefresh ?: existingRefresh,
                expiresAtMillis = now + expires * 1000L,
                scope = scope,
                accountId = existingAccountId
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: SpotifyAuthException) {
            throw error
        } catch (_: IOException) {
            throw SpotifyAuthException(SpotifyAuthFailure.CONNECTION)
        } catch (_: Exception) {
            throw SpotifyAuthException(SpotifyAuthFailure.INVALID_RESPONSE)
        }
    }
}
