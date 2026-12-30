package com.aman.auramusic.playback

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Scale
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import android.media.session.MediaSession
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.media.app.NotificationCompat.MediaStyle
import com.aman.auramusic.MainActivity
import com.aman.auramusic.R
import com.aman.auramusic.data.model.Song

class PlaybackNotificationManager(private val context: Context) {

    private val notificationManager = NotificationManagerCompat.from(context)
    var isLyricActive: Boolean = true

    private var channelReady = false

    private fun ensureChannel() {
        if (channelReady) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.playback_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Aura Music playback controls"
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            setShowBadge(false)
        }
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(channel)
        channelReady = true
    }

    fun show(
        song: Song,
        isPlaying: Boolean,
        sessionToken: MediaSession.Token,
        customArtwork: Bitmap? = null,
        isLyricEnabled: Boolean = isLyricActive
    ) {
        val mediaNotification = createNotification(song, isPlaying, sessionToken, customArtwork, isLyricEnabled)
        try {
            notificationManager.notify(NOTIFICATION_ID, mediaNotification)
        } catch (e: SecurityException) {
            android.util.Log.w("AuraPlaybackDebug", "Media session notification unavailable", e)
        }
    }

    fun createNotification(
        song: Song,
        isPlaying: Boolean,
        sessionToken: MediaSession.Token,
        customArtwork: Bitmap? = null,
        isLyricEnabled: Boolean = isLyricActive
    ): android.app.Notification {
        ensureChannel()
        val artwork = customArtwork ?: loadArtworkFast(song)
        val contentIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java)
                .setAction(SystemLaunchAction.OPEN_PLAYER.action)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val playPauseIntent = actionIntent(PlaybackActionReceiver.ACTION_PLAY_PAUSE, 1)
        val previousIntent = actionIntent(PlaybackActionReceiver.ACTION_PREVIOUS, 2)
        val nextIntent = actionIntent(PlaybackActionReceiver.ACTION_NEXT, 3)
        val lyricIntent = actionIntent(PlaybackActionReceiver.ACTION_LYRIC, 4)

        val lyricIcon = if (isLyricEnabled) R.drawable.ic_notification_lyric_open else R.drawable.ic_notification_lyric

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.aura_launcher_fg)
            .setContentTitle(song.title)
            .setContentText(song.artist)
            .setLargeIcon(artwork)
            .setContentIntent(contentIntent)
            .setOnlyAlertOnce(true)
            .setOngoing(isPlaying)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(
                NotificationCompat.Action(
                    R.drawable.aura_music_player_ic_player_previous,
                    "Previous",
                    previousIntent
                )
            )
            .addAction(
                NotificationCompat.Action(
                    if (isPlaying) R.drawable.aura_music_player_ic_player_pause else R.drawable.aura_music_player_ic_player_play,
                    if (isPlaying) "Pause" else "Play",
                    playPauseIntent
                )
            )
            .addAction(
                NotificationCompat.Action(
                    R.drawable.aura_music_player_ic_player_next,
                    "Next",
                    nextIntent
                )
            )
            .addAction(
                NotificationCompat.Action(
                    lyricIcon,
                    "lyric",
                    lyricIntent
                )
            )
            .setStyle(
                MediaStyle()
                    .setMediaSession(android.support.v4.media.session.MediaSessionCompat.Token.fromToken(sessionToken))
                    .setShowActionsInCompactView(0, 1, 2)
            )

        return builder.build()
    }

    fun createResumeNotification(): android.app.Notification {
        ensureChannel()
        val contentIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java)
                .setAction(SystemLaunchAction.OPEN_PLAYER.action)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.aura_launcher_fg)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(context.getString(R.string.widget_resuming))
            .setContentIntent(contentIntent)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()
    }

    fun clear() {
        notificationManager.cancel(NOTIFICATION_ID)
    }

    private fun actionIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, PlaybackActionReceiver::class.java).apply { this.action = action }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private val artworkCache = object : android.util.LruCache<String, Bitmap>(6 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.allocationByteCount
    }
    private val artworkLocks = Array(8) { Mutex() }

    private fun artworkKey(song: Song) = song.artworkUri?.takeIf { it.isNotBlank() }
        ?: if (song.id == -1L) "embedded:${song.uri}" else null

    fun loadArtworkFast(song: Song): Bitmap? = artworkKey(song)?.let(artworkCache::get)

    fun trimArtwork() = artworkCache.evictAll()

    suspend fun loadArtwork(song: Song): Bitmap? {
        val key = artworkKey(song) ?: return null
        return artworkLocks[key.hashCode() and artworkLocks.lastIndex].withLock {
            artworkCache.get(key)?.let { return@withLock it }
            val bitmap = if (song.artworkUri.isNullOrBlank()) {
                com.aman.auramusic.util.ArtworkExtractor.getArtwork(context, song.uri)
            } else {
                val request = ImageRequest.Builder(context)
                    .data(song.artworkUri)
                    .size(512, 512)
                    .scale(Scale.FIT)
                    .allowHardware(false)
                    .memoryCachePolicy(CachePolicy.DISABLED)
                    .build()
                context.imageLoader.execute(request).drawable?.toBitmap()
            }
            bitmap?.also { artworkCache.put(key, it) }
        }
    }

    companion object {
        const val CHANNEL_ID = "aura_playback"
        const val NOTIFICATION_ID = 101
    }
}
