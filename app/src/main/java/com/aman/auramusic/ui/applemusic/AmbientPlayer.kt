package com.aman.auramusic.ui.applemusic

import android.content.Context
import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.aman.auramusic.online.lyrics.model.SongLyrics
import com.aman.auramusic.online.lyrics.model.activeLyricIndex
import com.aman.auramusic.online.model.OnlineSong
import com.aman.auramusic.online.model.PlaybackState
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.util.Date

internal enum class VisualMode { AMBIENT, CARDS, KARAOKE }

internal fun ambientLyric(lyrics: SongLyrics?, position: Long): String? {
    if (lyrics == null || !lyrics.isSynced) return null
    val index = lyrics.lines.activeLyricIndex(position, beforeFirst = -1)
    val line = lyrics.lines.getOrNull(index) ?: return null
    if (line.endMs > line.startMs && position >= line.endMs) return null
    return line.lineText.trim().ifBlank { null }
}

internal fun ambientShift(minute: Long): Pair<Int, Int> {
    val slot = Math.floorMod(minute, 8L).toInt()
    return when (slot) {
        0 -> -6 to -6
        1 -> 0 to -6
        2 -> 6 to -6
        3 -> 6 to 0
        4 -> 6 to 6
        5 -> 0 to 6
        6 -> -6 to 6
        else -> -6 to 0
    }
}

@Composable
internal fun VisualPlayer(
    mode: VisualMode, song: OnlineSong, lyrics: SongLyrics?, ticks: State<PlaybackState>,
    playing: Boolean, toggle: () -> Unit, previous: () -> Unit, next: () -> Unit,
    offsetMs: Long = 0L, onOffsetChange: (Long) -> Unit = {},
    change: (VisualMode?) -> Unit
) {
    var fromAmbient by rememberSaveable { mutableStateOf(false) }
    var fromKaraoke by rememberSaveable { mutableStateOf(false) }
    val close = {
        when {
            mode == VisualMode.CARDS && fromKaraoke -> {
                fromKaraoke = false
                change(VisualMode.KARAOKE)
            }
            mode == VisualMode.CARDS && fromAmbient -> {
                fromAmbient = false
                change(VisualMode.AMBIENT)
            }
            else -> change(null)
        }
    }
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false,
        decorFitsSystemWindows = false, dismissOnBackPress = mode == VisualMode.AMBIENT, dismissOnClickOutside = false)) {
        when (mode) {
            VisualMode.CARDS -> LyricsStudio(song, lyrics, close)
            VisualMode.KARAOKE -> KaraokePlayer(
                song = song,
                lyrics = lyrics,
                ticks = ticks,
                playing = playing,
                offsetMs = offsetMs,
                onOffsetChange = onOffsetChange,
                onTogglePlay = toggle,
                onPrevious = previous,
                onNext = next,
                onOpenCards = { fromKaraoke = true; change(VisualMode.CARDS) },
                onClose = close
            )
            VisualMode.AMBIENT -> AmbientPlayer(song, lyrics, ticks, playing, toggle, previous, next,
                offsetMs = offsetMs,
                cards = { fromAmbient = true; change(VisualMode.CARDS) }, close = close)
        }
    }
}

@Composable
private fun AmbientPlayer(
    song: OnlineSong, lyrics: SongLyrics?, ticks: State<PlaybackState>, playing: Boolean,
    toggle: () -> Unit, previous: () -> Unit, next: () -> Unit,
    offsetMs: Long = 0L, cards: () -> Unit, close: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("aura_playback_options", Context.MODE_PRIVATE) }
    var oled by remember { mutableStateOf(prefs.getBoolean("ambient_oled", false)) }
    var showLyrics by remember { mutableStateOf(prefs.getBoolean("ambient_lyrics", true)) }
    var controls by remember { mutableStateOf(true) }
    var interaction by remember { mutableIntStateOf(0) }
    val view = LocalView.current
    val owner = LocalLifecycleOwner.current
    val timeout = LocalAccessibilityManager.current?.calculateRecommendedTimeoutMillis(8000L,
        containsIcons = true, containsText = true, containsControls = true) ?: 8000L
    LaunchedEffect(controls, playing, interaction, timeout) {
        if (controls && playing) {
            delay(timeout)
            controls = false
        } else if (!playing) controls = true
    }
    DisposableEffect(view) {
        val window = (view.parent as? DialogWindowProvider)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val behavior = controller?.systemBarsBehavior
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
            if (behavior != null) controller.systemBarsBehavior = behavior
        }
    }
    DisposableEffect(view, playing) {
        val previousFlag = view.keepScreenOn
        view.keepScreenOn = playing
        onDispose { view.keepScreenOn = previousFlag }
    }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (isActive) {
                now = System.currentTimeMillis()
                delay(60_000L - now % 60_000L)
            }
        }
    }
    val shift = if (oled) ambientShift(now / 60_000L) else 0 to 0
    val foreground = if (oled) Color(0xFFB9BBC2) else Color.White
    val backdrop = if (oled) Modifier.background(Color.Black) else {
        val palette = rememberArtworkPalette(song.artworkUrl, true, true)
        Modifier.background(Brush.verticalGradient(listOf(palette.topBg, palette.midBg, palette.bottomBg)))
            .background(Color.Black.copy(alpha = .43f))
    }
    val currentLine by remember(lyrics, ticks, showLyrics, song.id, song.source, offsetMs) {
        derivedStateOf {
            val tick = ticks.value
            if (showLyrics && tick.currentSong?.id == song.id && tick.currentSong.source == song.source)
                ambientLyric(lyrics, com.aman.auramusic.online.player.LyricsOffsets.effectivePositionMs(tick.currentPositionMs, offsetMs)) else null
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().then(backdrop).clickable(
        interactionSource = remember { MutableInteractionSource() }, indication = null,
        onClickLabel = if (controls) "Hide controls" else "Show controls"
    ) { controls = !controls; interaction++ }.windowInsetsPadding(WindowInsets.displayCutout).padding(12.dp)) {
        val landscape = maxWidth > maxHeight
        val compact = maxHeight < 480.dp
        val cover = if (landscape) minOf(maxWidth * .35f, maxHeight * .52f, 360.dp) else minOf(maxWidth * .62f, maxHeight * .32f, 360.dp)
        val text: @Composable () -> Unit = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 10.dp)) {
                Text(DateFormat.getTimeFormat(context).format(Date(now)), color = foreground.copy(alpha = .72f),
                    fontWeight = FontWeight.Light, fontSize = if (compact) 22.sp else 34.sp, maxLines = 1)
                Text(song.title, color = foreground, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold,
                    fontSize = if (compact) 20.sp else 28.sp, lineHeight = if (compact) 24.sp else 32.sp,
                    maxLines = if (compact) 1 else 2, overflow = TextOverflow.Ellipsis)
                Text(song.artist, color = foreground.copy(alpha = .72f), fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                currentLine?.let { line ->
                    Text(line, color = foreground, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center,
                        fontSize = if (compact) 18.sp else 24.sp, lineHeight = if (compact) 22.sp else 30.sp,
                        maxLines = if (compact) 2 else 3, overflow = TextOverflow.Ellipsis)
                }
                AmbientProgress(ticks, foreground)
            }
        }
        Box(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = if (controls) 58.dp else 12.dp)
            .offset(shift.first.dp, shift.second.dp).verticalScroll(rememberScrollState()), contentAlignment = Alignment.Center) {
            when {
                oled -> text()
                landscape -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    EmptyArtworkPlaceholder(Modifier.size(cover), song.artworkUrl, 20.dp, 54.dp)
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { text() }
                }
                else -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    if (!compact) EmptyArtworkPlaceholder(Modifier.size(cover), song.artworkUrl, 20.dp, 54.dp)
                    text()
                }
            }
        }
        if (controls) {
            Row(Modifier.fillMaxWidth().align(Alignment.TopCenter), verticalAlignment = Alignment.CenterVertically) {
                AmbientAction(Icons.Rounded.Close, "Close Ambient Mode", foreground, close)
                Spacer(Modifier.weight(1f))
                TextButton({ interaction++; oled = !oled; prefs.edit().putBoolean("ambient_oled", oled).apply() }) {
                    Text(if (oled) "Artwork" else "OLED", color = foreground)
                }
                AmbientAction(Icons.Rounded.FormatQuote, if (showLyrics) "Hide lyrics" else "Show lyrics",
                    foreground.copy(alpha = if (showLyrics) 1f else .5f)) {
                    interaction++; showLyrics = !showLyrics; prefs.edit().putBoolean("ambient_lyrics", showLyrics).apply()
                }
                AmbientAction(Icons.Rounded.Share, "Lyrics Studio", foreground, cards)
            }
            Row(Modifier.align(Alignment.BottomCenter), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                AmbientAction(Icons.Rounded.SkipPrevious, "Previous", foreground) { interaction++; previous() }
                IconButton({ interaction++; toggle() }, Modifier.size(54.dp).background(foreground, CircleShape)) {
                    Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (playing) "Pause" else "Play", Modifier.size(32.dp), tint = Color.Black)
                }
                AmbientAction(Icons.Rounded.SkipNext, "Next", foreground) { interaction++; next() }
            }
        }
    }
}

@Composable
private fun AmbientAction(icon: ImageVector, label: String, color: Color, action: () -> Unit) {
    IconButton(action) { Icon(icon, label, Modifier.size(26.dp), tint = color) }
}

@Composable
private fun AmbientProgress(ticks: State<PlaybackState>, color: Color) {
    val progress by remember(ticks) { derivedStateOf { (ticks.value.progress * 100).toInt() } }
    LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.widthIn(max = 230.dp).fillMaxWidth(.75f).height(3.dp),
        color = color, trackColor = color.copy(alpha = .18f))
}
