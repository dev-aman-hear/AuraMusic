package com.aman.auramusic

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.aman.auramusic.playback.SystemLaunchAction
import com.aman.auramusic.ui.applemusic.AppleMusicShell
import com.aman.auramusic.viewmodel.MusicViewModel
import com.aman.auramusic.widget.AuraShortcuts
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val musicViewModel: MusicViewModel by viewModels()
    private val pendingLaunchAction = MutableStateFlow<SystemLaunchAction?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        handleIntent(intent)
        val lastPlayed = com.aman.auramusic.online.util.LastPlayedStore
        val hasLast = lastPlayed.getLastOnlineSong(this) != null || lastPlayed.getLastOfflineSongId(this) != -1L
        AuraShortcuts.updateDynamicShortcuts(this, hasLast)

        setContent {
            AppleMusicShell(
                pendingLaunchAction = pendingLaunchAction.asStateFlow(),
                onLaunchActionConsumed = { pendingLaunchAction.value = null }
            )
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            runCatching { coil.Coil.imageLoader(this).memoryCache?.clear() }
            runCatching {
                com.aman.auramusic.online.player.OnlinePlaybackManagerHolder.getIfCreated()
                    ?.trimMemory(aggressive = level >= android.content.ComponentCallbacks2.TRIM_MEMORY_BACKGROUND)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val launchAction = SystemLaunchAction.fromAction(intent?.action)
        if (launchAction != null) {
            pendingLaunchAction.value = launchAction
            intent?.action = null
            return
        }
        if (intent?.action == Intent.ACTION_VIEW) {
            intent.data?.let { uri ->
                if (uri.scheme == "auramusic") {
                    intent.data = null
                    val handledByManager = com.aman.auramusic.spotify.SpotifyManager.handleCallback(this, uri)
                    if (!handledByManager) {
                        com.aman.auramusic.spotify.SpotifyAccount.callback(this, uri)
                    }
                } else {
                    intent.data = null
                    musicViewModel.handleExternalUri(uri)
                }
            }
        }
    }
}
