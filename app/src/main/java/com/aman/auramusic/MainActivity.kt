package com.aman.auramusic

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.aman.auramusic.ui.applemusic.AppleMusicShell
import com.aman.auramusic.viewmodel.MusicViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val musicViewModel: MusicViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIntent(intent)

        setContent {
            AppleMusicShell()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            intent.data?.let { uri ->
                if (uri.scheme == "auramusic") {
                    intent.data = null
                    val handledByManager = com.aman.auramusic.spotify.SpotifyManager.handleCallback(this, uri)
                    if (!handledByManager) {
                        com.aman.auramusic.spotify.SpotifyAccount.callback(this, uri)
                    }
                } else musicViewModel.handleExternalUri(uri)
            }
        }
    }
}
