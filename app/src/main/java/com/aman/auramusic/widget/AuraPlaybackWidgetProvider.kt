package com.aman.auramusic.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.widget.RemoteViews
import com.aman.auramusic.MainActivity
import com.aman.auramusic.R
import com.aman.auramusic.data.model.Song
import com.aman.auramusic.online.util.LastPlayedStore
import com.aman.auramusic.playback.PlaybackActionReceiver
import com.aman.auramusic.playback.SystemLaunchAction
import com.aman.auramusic.playback.WidgetLayoutSize
import com.aman.auramusic.playback.resolveWidgetLayout
import java.util.concurrent.Executors
import kotlin.math.max
import kotlin.math.roundToInt

class AuraPlaybackWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        if (appWidgetIds.isEmpty()) return
        val appContext = context.applicationContext
        if (hasSnapshot) {
            pushViews(
                appContext,
                appWidgetManager,
                appWidgetIds,
                lastTitle,
                lastArtist,
                lastIsPlaying,
                lastArtwork
            )
            return
        }
        val pendingResult = goAsync()
        executor.execute {
            try {
                val fallbackSong = runCatching { LastPlayedStore.getLastOnlineSong(appContext) }.getOrNull()
                val title = if (hasSnapshot) lastTitle else fallbackSong?.title
                val artist = if (hasSnapshot) lastArtist else fallbackSong?.artist
                val playing = if (hasSnapshot) lastIsPlaying else false
                val artwork = if (hasSnapshot) lastArtwork else null
                pushViews(appContext, appWidgetManager, appWidgetIds, title, artist, playing, artwork)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        val appContext = context.applicationContext
        val minWidth = newOptions.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250)
        val minHeight = newOptions.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 56)
        val layoutSize = resolveWidgetLayout(minWidth, minHeight)
        runCatching {
            appWidgetManager.updateAppWidget(
                appWidgetId,
                buildRemoteViews(
                    appContext,
                    layoutSize,
                    lastTitle,
                    lastArtist,
                    lastIsPlaying,
                    lastArtwork
                )
            )
        }
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        lastArtwork = null
        lastArtworkKey = null
    }

    companion object {
        private const val MAX_WIDGET_ARTWORK_PX = 256
        private const val REQUEST_OPEN_PLAYER = 200
        private const val REQUEST_PREV = 201
        private const val REQUEST_PLAY_PAUSE = 202
        private const val REQUEST_NEXT = 203

        private val executor = Executors.newSingleThreadExecutor()

        @Volatile private var hasSnapshot = false
        @Volatile private var lastTitle: String? = null
        @Volatile private var lastArtist: String? = null
        @Volatile private var lastIsPlaying: Boolean = false
        @Volatile private var lastArtworkKey: String? = null
        @Volatile private var lastArtwork: Bitmap? = null
        private val snapshotVersion = java.util.concurrent.atomic.AtomicLong(0L)

        fun requestUpdate(
            context: Context,
            song: Song?,
            isPlaying: Boolean,
            artwork: Bitmap?
        ) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext) ?: return
            val ids = try {
                manager.getAppWidgetIds(ComponentName(appContext, AuraPlaybackWidgetProvider::class.java))
            } catch (_: Exception) {
                return
            }
            val title = song?.title?.takeIf { it.isNotBlank() }
            val artist = song?.artist?.takeIf { it.isNotBlank() }
            val artworkKey = when {
                song == null || artwork == null || artwork.isRecycled -> null
                !song.artworkUri.isNullOrBlank() -> song.artworkUri
                else -> "${song.id}:${song.uri}:${artwork.generationId}"
            }

            hasSnapshot = true
            lastTitle = title
            lastArtist = artist
            lastIsPlaying = isPlaying
            val version = snapshotVersion.incrementAndGet()

            if (ids.isEmpty()) {
                if (song == null) {
                    lastArtworkKey = null
                    lastArtwork = null
                }
                return
            }

            val sourceArtwork = artwork
            if (sourceArtwork == null || artworkKey == null) {
                lastArtworkKey = null
                lastArtwork = null
                pushViews(appContext, manager, ids, title, artist, isPlaying, null)
                return
            }

            if (artworkKey == lastArtworkKey && lastArtwork?.isRecycled == false) {
                pushViews(appContext, manager, ids, title, artist, isPlaying, lastArtwork)
                return
            }

            executor.execute {
                val scaled = scaleDownBitmap(sourceArtwork, MAX_WIDGET_ARTWORK_PX)
                if (version != snapshotVersion.get()) return@execute
                lastArtworkKey = artworkKey
                lastArtwork = scaled
                val currentIds = try {
                    manager.getAppWidgetIds(ComponentName(appContext, AuraPlaybackWidgetProvider::class.java))
                } catch (_: Exception) {
                    return@execute
                }
                if (currentIds.isEmpty()) return@execute
                pushViews(appContext, manager, currentIds, title, artist, isPlaying, scaled)
            }
        }

        private fun pushViews(
            context: Context,
            manager: AppWidgetManager,
            appWidgetIds: IntArray,
            title: String?,
            artist: String?,
            isPlaying: Boolean,
            artwork: Bitmap?
        ) {
            for (appWidgetId in appWidgetIds) {
                try {
                    val options = manager.getAppWidgetOptions(appWidgetId)
                    val minWidth = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250) ?: 250
                    val minHeight = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 56) ?: 56
                    val layoutSize = resolveWidgetLayout(minWidth, minHeight)
                    val views = buildRemoteViews(context, layoutSize, title, artist, isPlaying, artwork)
                    manager.updateAppWidget(appWidgetId, views)
                } catch (_: SecurityException) {
                } catch (_: Exception) {
                }
            }
        }

        private fun buildRemoteViews(
            context: Context,
            layoutSize: WidgetLayoutSize,
            title: String?,
            artist: String?,
            isPlaying: Boolean,
            artwork: Bitmap?
        ): RemoteViews {
            val layoutRes = if (layoutSize == WidgetLayoutSize.EXPANDED) {
                R.layout.widget_aura_playback_expanded
            } else {
                R.layout.widget_aura_playback
            }
            val views = RemoteViews(context.packageName, layoutRes)

            val displayTitle = title?.takeIf { it.isNotBlank() }
                ?: context.getString(R.string.widget_idle_title)
            val displayArtist = artist?.takeIf { it.isNotBlank() }
                ?: context.getString(R.string.widget_idle_subtitle)

            views.setTextViewText(R.id.widget_title, displayTitle)
            views.setTextViewText(R.id.widget_artist, displayArtist)

            if (layoutSize == WidgetLayoutSize.EXPANDED) {
                val statusRes = when {
                    isPlaying -> R.string.widget_status_playing
                    !title.isNullOrBlank() -> R.string.widget_status_paused
                    else -> R.string.widget_status_ready
                }
                views.setTextViewText(R.id.widget_status, context.getString(statusRes))
            }

            if (artwork != null && !artwork.isRecycled) {
                views.setImageViewBitmap(R.id.widget_artwork, artwork)
            } else {
                views.setImageViewResource(R.id.widget_artwork, R.drawable.aura_launcher_fg)
            }

            val playPauseIcon = if (isPlaying) {
                R.drawable.aura_music_player_ic_player_pause
            } else {
                R.drawable.aura_music_player_ic_player_play
            }
            val playPauseDesc = context.getString(
                if (isPlaying) R.string.widget_action_pause else R.string.widget_action_play
            )
            views.setImageViewResource(R.id.widget_btn_play_pause, playPauseIcon)
            views.setContentDescription(R.id.widget_btn_play_pause, playPauseDesc)

            val openIntent = PendingIntent.getActivity(
                context,
                REQUEST_OPEN_PLAYER,
                Intent(context, MainActivity::class.java)
                    .setAction(SystemLaunchAction.OPEN_PLAYER.action)
                    .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, openIntent)
            views.setOnClickPendingIntent(R.id.widget_btn_prev, actionIntent(context, PlaybackActionReceiver.ACTION_PREVIOUS, REQUEST_PREV))
            views.setOnClickPendingIntent(R.id.widget_btn_play_pause, actionIntent(context, PlaybackActionReceiver.ACTION_PLAY_PAUSE, REQUEST_PLAY_PAUSE))
            views.setOnClickPendingIntent(R.id.widget_btn_next, actionIntent(context, PlaybackActionReceiver.ACTION_NEXT, REQUEST_NEXT))

            return views
        }

        private fun actionIntent(context: Context, action: String, requestCode: Int): PendingIntent {
            val intent = Intent(context, PlaybackActionReceiver::class.java).setAction(action)
            return PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun scaleDownBitmap(source: Bitmap, maxEdgePx: Int): Bitmap? {
            if (source.isRecycled || source.width <= 0 || source.height <= 0) return null
            return try {
                val safeSource = if (source.config == Bitmap.Config.HARDWARE) {
                    source.copy(Bitmap.Config.ARGB_8888, false) ?: return null
                } else {
                    source
                }
                val maxSide = max(safeSource.width, safeSource.height)
                if (maxSide <= maxEdgePx) {
                    if (safeSource !== source) {
                        safeSource
                    } else {
                        val config = safeSource.config ?: Bitmap.Config.ARGB_8888
                        safeSource.copy(config, false) ?: safeSource
                    }
                } else {
                    val ratio = maxEdgePx.toFloat() / maxSide.toFloat()
                    val width = (safeSource.width * ratio).roundToInt().coerceAtLeast(1)
                    val height = (safeSource.height * ratio).roundToInt().coerceAtLeast(1)
                    Bitmap.createScaledBitmap(safeSource, width, height, true).also {
                        if (safeSource !== source && it !== safeSource) safeSource.recycle()
                    }
                }
            } catch (_: Exception) {
                null
            }
        }
    }
}
