package com.aman.auramusic.auth

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.aman.auramusic.BuildConfig
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

data class AuraAuthState(
    val isSignedIn: Boolean = false,
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String = "",
    val isYouTubeConnected: Boolean = false,
    val youtubeAccessToken: String = "",
    val isLoading: Boolean = false,
    val statusMessage: String? = null
)

/**
 * Manages two completely separate auth layers:
 * 1. Public Google Sign-In (Android Credential Manager + Firebase Auth, basic openid/email/profile only).
 * 2. Explicit YouTube Data API v3 Authorization (youtube.readonly scope via AuthorizationClient).
 */
class AuraAuthManager(private val context: Context) {

    private val prefs = context.getSharedPreferences("aura_auth_prefs", Context.MODE_PRIVATE)
    private val credentialManager by lazy { CredentialManager.create(context) }

    private val _state = MutableStateFlow(loadInitialState())
    val state: StateFlow<AuraAuthState> = _state.asStateFlow()

    private fun isFirebaseReady(): Boolean =
        runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)

    private fun loadInitialState(): AuraAuthState {
        val firebaseUser = if (isFirebaseReady()) {
            runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
        } else null

        val signedIn = firebaseUser != null || prefs.getBoolean("is_signed_in", false)
        val name = firebaseUser?.displayName?.takeIf { it.isNotBlank() }
            ?: prefs.getString("display_name", "").orEmpty()
        val email = firebaseUser?.email?.takeIf { it.isNotBlank() }
            ?: prefs.getString("email", "").orEmpty()
        val photo = firebaseUser?.photoUrl?.toString()?.takeIf { it.isNotBlank() }
            ?: prefs.getString("photo_url", "").orEmpty()

        val ytConnected = prefs.getBoolean("yt_connected", false)
        val ytToken = prefs.getString("yt_access_token", "").orEmpty()
        val ytExpiresAt = prefs.getLong("yt_expires_at", 0L)
        val validYtToken = if (ytConnected && System.currentTimeMillis() < ytExpiresAt) ytToken else ""

        return AuraAuthState(
            isSignedIn = signedIn,
            displayName = name,
            email = email,
            photoUrl = photo,
            isYouTubeConnected = ytConnected,
            youtubeAccessToken = validYtToken
        )
    }

    suspend fun signInWithGoogle(activity: Activity, switchAccount: Boolean = false): Result<AuraAuthState> {
        _state.value = _state.value.copy(isLoading = true, statusMessage = null)
        return try {
            if (switchAccount) {
                runCatching { credentialManager.clearCredentialState(ClearCredentialStateRequest()) }
            }

            // Basic identity only: openid, email, profile (no YouTube scopes requested here)
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(BuildConfig.GOOGLE_WEB_CLIENT_ID)
                .setAutoSelectEnabled(!switchAccount)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val response = credentialManager.getCredential(
                request = request,
                context = activity
            )

            val credential = response.credential
            if (credential !is CustomCredential ||
                credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                throw IllegalStateException("Unexpected credential type received.")
            }

            val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
            val idToken = googleCred.idToken

            var finalName = googleCred.displayName.orEmpty().ifBlank { googleCred.id }
            var finalEmail = googleCred.id
            var finalPhoto = googleCred.profilePictureUri?.toString().orEmpty()

            if (isFirebaseReady()) {
                val authResult = withContext(Dispatchers.IO) {
                    FirebaseAuth.getInstance()
                        .signInWithCredential(GoogleAuthProvider.getCredential(idToken, null))
                        .await()
                }
                authResult.user?.let { fbUser ->
                    finalName = fbUser.displayName?.takeIf { it.isNotBlank() } ?: finalName
                    finalEmail = fbUser.email?.takeIf { it.isNotBlank() } ?: finalEmail
                    finalPhoto = fbUser.photoUrl?.toString()?.takeIf { it.isNotBlank() } ?: finalPhoto
                }
            }

            prefs.edit()
                .putBoolean("is_signed_in", true)
                .putString("display_name", finalName)
                .putString("email", finalEmail)
                .putString("photo_url", finalPhoto)
                .apply()

            val next = _state.value.copy(
                isSignedIn = true,
                displayName = finalName,
                email = finalEmail,
                photoUrl = finalPhoto,
                isLoading = false,
                statusMessage = "Signed in as $finalEmail"
            )
            _state.value = next
            Result.success(next)
        } catch (e: GetCredentialCancellationException) {
            _state.value = _state.value.copy(isLoading = false, statusMessage = "Sign-in cancelled.")
            Result.failure(e)
        } catch (e: NoCredentialException) {
            _state.value = _state.value.copy(
                isLoading = false,
                statusMessage = "No Google account found on device."
            )
            Result.failure(e)
        } catch (e: GetCredentialException) {
            _state.value = _state.value.copy(
                isLoading = false,
                statusMessage = e.errorMessage?.toString() ?: "Google sign-in failed."
            )
            Result.failure(e)
        } catch (e: Exception) {
            _state.value = _state.value.copy(
                isLoading = false,
                statusMessage = e.localizedMessage ?: "Google sign-in failed."
            )
            Result.failure(e)
        }
    }

    suspend fun signOut() {
        if (isFirebaseReady()) {
            runCatching { FirebaseAuth.getInstance().signOut() }
        }
        runCatching { credentialManager.clearCredentialState(ClearCredentialStateRequest()) }
        prefs.edit()
            .remove("is_signed_in")
            .remove("display_name")
            .remove("email")
            .remove("photo_url")
            .remove("yt_connected")
            .remove("yt_access_token")
            .remove("yt_expires_at")
            .apply()
        _state.value = AuraAuthState(statusMessage = "Signed out.")
    }

    /**
     * Separate YouTube Data API v3 authorization (youtube.readonly scope).
     * Never mixed with Firebase ID tokens.
     */
    fun authorizeYouTube(
        activity: Activity,
        onNeedsResolution: (AuthorizationResult) -> Unit,
        onTokenReady: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        _state.value = _state.value.copy(isLoading = true, statusMessage = null)
        val request = AuthorizationRequest.Builder()
            .setRequestedScopes(listOf(Scope("https://www.googleapis.com/auth/youtube.readonly")))
            .build()

        Identity.getAuthorizationClient(activity)
            .authorize(request)
            .addOnSuccessListener { result ->
                if (result.hasResolution() && result.pendingIntent != null) {
                    onNeedsResolution(result)
                } else {
                    val token = result.accessToken
                    if (!token.isNullOrBlank()) {
                        saveYouTubeToken(token)
                        onTokenReady(token)
                    } else {
                        _state.value = _state.value.copy(
                            isLoading = false,
                            statusMessage = "YouTube access token was empty."
                        )
                        onError("YouTube access token was empty.")
                    }
                }
            }
            .addOnFailureListener { e ->
                val msg = e.localizedMessage ?: "YouTube authorization failed."
                _state.value = _state.value.copy(isLoading = false, statusMessage = msg)
                onError(msg)
            }
    }

    fun handleYouTubeResolutionResult(
        activity: Activity,
        data: Intent?,
        onTokenReady: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        if (data == null) {
            _state.value = _state.value.copy(isLoading = false, statusMessage = "YouTube connection cancelled.")
            onError("YouTube connection cancelled.")
            return
        }
        runCatching {
            val authResult = Identity.getAuthorizationClient(activity)
                .getAuthorizationResultFromIntent(data)
            val token = authResult.accessToken
            if (!token.isNullOrBlank()) {
                saveYouTubeToken(token)
                onTokenReady(token)
            } else {
                _state.value = _state.value.copy(isLoading = false, statusMessage = "No YouTube access token returned.")
                onError("No YouTube access token returned.")
            }
        }.onFailure { e ->
            val msg = e.localizedMessage ?: "YouTube authorization failed."
            _state.value = _state.value.copy(isLoading = false, statusMessage = msg)
            onError(msg)
        }
    }

    private fun saveYouTubeToken(accessToken: String) {
        val expiresAt = System.currentTimeMillis() + (50L * 60_000L)
        prefs.edit()
            .putBoolean("yt_connected", true)
            .putString("yt_access_token", accessToken)
            .putLong("yt_expires_at", expiresAt)
            .apply()
        _state.value = _state.value.copy(
            isYouTubeConnected = true,
            youtubeAccessToken = accessToken,
            isLoading = false,
            statusMessage = "YouTube connected."
        )
    }

    fun disconnectYouTube() {
        prefs.edit()
            .remove("yt_connected")
            .remove("yt_access_token")
            .remove("yt_expires_at")
            .apply()
        _state.value = _state.value.copy(
            isYouTubeConnected = false,
            youtubeAccessToken = "",
            statusMessage = "YouTube account disconnected."
        )
    }

    fun hasValidYouTubeToken(): Boolean =
        _state.value.isYouTubeConnected &&
            _state.value.youtubeAccessToken.isNotBlank() &&
            System.currentTimeMillis() < prefs.getLong("yt_expires_at", 0L)
}
