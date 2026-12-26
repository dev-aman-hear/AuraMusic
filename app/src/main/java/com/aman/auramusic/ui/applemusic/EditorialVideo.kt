package com.aman.auramusic.ui.applemusic

import android.content.Context
import android.graphics.Matrix
import android.net.ConnectivityManager
import android.view.TextureView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.*
import androidx.media3.exoplayer.ExoPlayer
import kotlin.math.max
import kotlinx.coroutines.delay

/**
 * Silent, centre-cropped Canvas video preview rendered over the static artwork.
 * Controlled by PlayerStudio keys: `motion.canvas`, `motion.wifiOnly`, `motion.dim`, `motion.speed`.
 */
@Composable
internal fun EditorialVideo(
    artist: String,
    title: String? = null,
    album: String = "",
    enabled: Boolean,
    playing: Boolean = true
) {
    val studio = LocalPlayerStudio.current
    val canvasEnabled = studio.flag("motion.canvas", true)
    val wifiOnly = studio.flag("motion.wifiOnly", false)
    val dimPercent = studio.get("motion.dim", 100).coerceIn(30, 100)
    val speedPercent = studio.get("motion.speed", 100).coerceIn(50, 125)
    val context = LocalContext.current

    if (!enabled || !canvasEnabled || artist.isBlank() || !rememberIsForeground()) return
    if (wifiOnly && isNetworkMetered(context)) return

    key(artist, title, album) {
        var source by remember { mutableStateOf<String?>(null) }
        LaunchedEffect(Unit) {
            delay(350)
            source = MotionPreview.resolve(artist, title, album)
                ?: if (title != null && album.isNotBlank()) MotionPreview.resolve(artist, title) else null
        }
        source?.let {
            PreviewSurface(
                url = it,
                opacityScale = dimPercent / 100f,
                playbackSpeed = speedPercent / 100f,
                playing = playing
            )
        }
    }
}

private fun isNetworkMetered(context: Context): Boolean = runCatching {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    cm?.isActiveNetworkMetered == true
}.getOrDefault(false)

@Composable
private fun PreviewSurface(
    url: String,
    opacityScale: Float = 1f,
    playbackSpeed: Float = 1f,
    playing: Boolean = true
) {
    val context = LocalContext.current
    val texture = remember { TextureView(context).apply { isOpaque = false } }
    var ready by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    if (failed) return
    var aspect by remember { mutableFloatStateOf(1f) }
    fun crop() {
        if (texture.width <= 0 || texture.height <= 0) return
        val ratio = aspect * texture.height / texture.width
        texture.setTransform(Matrix().apply {
            setScale(max(1f, ratio), max(1f, 1f / ratio), texture.width / 2f, texture.height / 2f)
        })
    }
    val opacity = animateFloatAsState(
        targetValue = if (ready) opacityScale else 0f,
        animationSpec = tween(420),
        label = "motion-fade"
    )
    AndroidView(
        factory = { texture },
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = opacity.value }
    )
    val playerRef = remember { mutableStateOf<ExoPlayer?>(null) }
    val currentPlaying by rememberUpdatedState(playing)
    LaunchedEffect(playbackSpeed, playerRef.value) {
        playerRef.value?.setPlaybackSpeed(playbackSpeed)
    }
    LaunchedEffect(playing, playerRef.value) {
        playerRef.value?.playWhenReady = playing
    }
    DisposableEffect(url) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                ready = true
            }
            override fun onVideoSizeChanged(size: VideoSize) {
                if (size.width > 0 && size.height > 0) {
                    aspect = size.width * size.pixelWidthHeightRatio / size.height
                    crop()
                }
            }
            override fun onPlayerError(error: PlaybackException) {
                failed = true
            }
        }
        val layout = android.view.View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> crop() }
        texture.addOnLayoutChangeListener(layout)
        val video = ExoPlayer.Builder(context.applicationContext).build()
        playerRef.value = video
        video.volume = 0f
        video.setPlaybackSpeed(playbackSpeed)
        video.trackSelectionParameters = video.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
            .setMaxVideoSize(1080, 1080).build()
        video.repeatMode = Player.REPEAT_MODE_ONE
        video.addListener(listener)
        video.setVideoTextureView(texture)
        video.setMediaItem(MediaItem.fromUri(url))
        video.playWhenReady = currentPlaying
        video.prepare()
        onDispose {
            playerRef.value = null
            texture.removeOnLayoutChangeListener(layout)
            video.removeListener(listener)
            video.clearVideoTextureView(texture)
            video.release()
        }
    }
}
