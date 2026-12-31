package com.aman.auramusic.playback

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.aman.auramusic.MainActivity

class PlaybackActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_PLAY_PAUSE -> {
                val callback = PlaybackActionRegistry.onPlayPause
                if (callback != null) callback() else launchResumeOrActivity(context, SystemLaunchAction.RESUME_LAST.action)
            }
            ACTION_NEXT -> {
                val callback = PlaybackActionRegistry.onNext
                if (callback != null) callback() else launchResumeOrActivity(context, SystemLaunchAction.RESUME_LAST.action)
            }
            ACTION_PREVIOUS -> {
                val callback = PlaybackActionRegistry.onPrevious
                if (callback != null) callback() else launchResumeOrActivity(context, SystemLaunchAction.RESUME_LAST.action)
            }
            ACTION_FAVORITE -> {
                val callback = PlaybackActionRegistry.onFavorite
                if (callback != null) callback() else openMainActivity(context, SystemLaunchAction.OPEN_PLAYER.action)
            }
            ACTION_LYRIC -> {
                val callback = PlaybackActionRegistry.onLyricToggle
                if (callback != null) callback() else openMainActivity(context, SystemLaunchAction.OPEN_PLAYER.action)
            }
        }
    }

    private fun launchResumeOrActivity(context: Context, fallbackActivityAction: String) {
        val serviceIntent = Intent(context, PlaybackService::class.java)
            .setAction(SystemLaunchAction.RESUME_LAST.action)
        try {
            ContextCompat.startForegroundService(context, serviceIntent)
        } catch (_: IllegalStateException) {
            openMainActivity(context, fallbackActivityAction)
        } catch (_: SecurityException) {
            openMainActivity(context, fallbackActivityAction)
        }
    }

    private fun openMainActivity(context: Context, action: String) {
        val activityIntent = Intent(context, MainActivity::class.java)
            .setAction(action)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        runCatching { context.startActivity(activityIntent) }
    }

    companion object {
        const val ACTION_PLAY_PAUSE = "com.aman.auramusic.action.PLAY_PAUSE"
        const val ACTION_NEXT = "com.aman.auramusic.action.NEXT"
        const val ACTION_PREVIOUS = "com.aman.auramusic.action.PREVIOUS"
        const val ACTION_FAVORITE = "com.aman.auramusic.action.FAVORITE"
        const val ACTION_LYRIC = "com.aman.auramusic.action.LYRIC"
    }
}
