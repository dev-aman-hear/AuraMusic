/*
 * Adapted from Exhale (GPL-3.0). Copyright and license notices preserved.
 * Uses Android Keystore AES-256-GCM with AAD bound to credential purpose,
 * JSON serialization via org.json (no extra runtime dependency), and
 * corrupted-credential recovery.
 */
package com.aman.auramusic.spotify.auth

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class EncryptedSpotifyCredentialStore(context: Context) : SpotifyCredentialStore {
    private val appContext = context.applicationContext
    private val preferences by lazy {
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }
    private val pendingFile by lazy {
        File(appContext.noBackupFilesDir, PENDING_FILE_NAME)
    }
    private val mutex = Mutex()

    override suspend fun read(purpose: SpotifyCredentialPurpose): SpotifyTokens? =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val saved = preferences.getString(purpose.name, null) ?: return@withLock null
                try {
                    val payload = Base64.decode(saved, Base64.NO_WRAP)
                    require(payload.size in 28..65_536)
                    val cipher = Cipher.getInstance(TRANSFORMATION)
                    cipher.init(
                        Cipher.DECRYPT_MODE,
                        key(),
                        GCMParameterSpec(128, payload.copyOfRange(0, 12))
                    )
                    cipher.updateAAD(purpose.name.toByteArray(Charsets.UTF_8))
                    val decoded = cipher.doFinal(payload, 12, payload.size - 12).toString(Charsets.UTF_8)
                    val obj = JSONObject(decoded)
                    val refresh = obj.optString("refreshToken").takeIf { it.isNotBlank() && it != "null" }
                    SpotifyTokens(
                        clientId = obj.getString("clientId"),
                        accessToken = obj.getString("accessToken"),
                        refreshToken = refresh,
                        expiresAtMillis = obj.getLong("expiresAtMillis"),
                        scope = obj.optString("scope"),
                        accountId = obj.optString("accountId")
                    )
                } catch (_: Exception) {
                    // Corrupted or Keystore-invalidated payload: remove safely so user can reconnect cleanly.
                    preferences.edit().remove(purpose.name).commit()
                    throw SpotifyAuthException(SpotifyAuthFailure.STORAGE)
                }
            }
        }

    override suspend fun save(purpose: SpotifyCredentialPurpose, tokens: SpotifyTokens) =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                protect {
                    val obj = JSONObject().apply {
                        put("clientId", tokens.clientId)
                        put("accessToken", tokens.accessToken)
                        if (tokens.refreshToken != null) {
                            put("refreshToken", tokens.refreshToken)
                        }
                        put("expiresAtMillis", tokens.expiresAtMillis)
                        put("scope", tokens.scope)
                        put("accountId", tokens.accountId)
                    }
                    val plaintext = obj.toString().toByteArray(Charsets.UTF_8)
                    require(plaintext.size <= 48_000)
                    val cipher = Cipher.getInstance(TRANSFORMATION)
                    cipher.init(Cipher.ENCRYPT_MODE, key())
                    cipher.updateAAD(purpose.name.toByteArray(Charsets.UTF_8))
                    val encoded = Base64.encodeToString(cipher.iv + cipher.doFinal(plaintext), Base64.NO_WRAP)
                    check(preferences.edit().putString(purpose.name, encoded).commit())
                }
            }
        }

    override suspend fun clear(purpose: SpotifyCredentialPurpose) = withContext(Dispatchers.IO) {
        mutex.withLock {
            protect {
                check(preferences.edit().remove(purpose.name).commit())
            }
        }
    }

    override suspend fun clearAll() = withContext(Dispatchers.IO) {
        mutex.withLock {
            runCatching { pendingFile.delete() }
            protect {
                check(preferences.edit().clear().commit())
            }
        }
    }

    fun savePendingAuthorization(authorization: SpotifyAuthorization) {
        pendingFile.parentFile?.mkdirs()
        pendingFile.writeText(
            listOf(
                authorization.state,
                authorization.verifier,
                authorization.createdAtMillis.toString(),
                authorization.isReconnect.toString(),
                authorization.flow
            ).joinToString("\n")
        )
    }

    fun readPendingAuthorization(): SpotifyAuthorization? {
        val lines = runCatching { pendingFile.readLines() }.getOrNull() ?: return null
        if (lines.size < 3) return null
        val createdAt = lines[2].toLongOrNull() ?: return null
        val reconnect = lines.getOrNull(3)?.toBooleanStrictOrNull() ?: false
        val flow = lines.getOrNull(4)?.takeIf { it.isNotBlank() } ?: "manager"
        return runCatching {
            SpotifyAuthorization(
                state = lines[0],
                verifier = lines[1],
                createdAtMillis = createdAt,
                isReconnect = reconnect,
                flow = flow
            )
        }.getOrNull()
    }

    fun deletePendingAuthorization() {
        runCatching { pendingFile.delete() }
    }

    fun readCustomClientId(): String =
        preferences.getString(KEY_CUSTOM_CLIENT_ID, "").orEmpty().trim()

    fun saveCustomClientId(clientId: String) {
        val trimmed = clientId.trim()
        val editor = preferences.edit()
        if (trimmed.isEmpty()) editor.remove(KEY_CUSTOM_CLIENT_ID) else editor.putString(KEY_CUSTOM_CLIENT_ID, trimmed)
        editor.apply()
    }

    private fun <T> protect(block: () -> T): T = try {
        block()
    } catch (_: Exception) {
        throw SpotifyAuthException(SpotifyAuthFailure.STORAGE)
    }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER).apply {
            init(
                KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
            )
        }.generateKey()
    }

    companion object {
        const val PREFS_NAME = "spotify_provider_credentials"
        private const val PENDING_FILE_NAME = "spotify-pending-pkce"
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val KEY_ALIAS = "aura.spotify-provider.v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val KEY_CUSTOM_CLIENT_ID = "custom_client_id"
    }
}
