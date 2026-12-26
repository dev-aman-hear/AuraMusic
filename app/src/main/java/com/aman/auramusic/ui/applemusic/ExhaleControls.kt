// Adapted from Exhale's PlayerControls and AudioQualityBadge (GPL-3.0).
package com.aman.auramusic.ui.applemusic

import android.content.Context
import android.content.Intent
import android.media.MediaRouter2
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.aman.auramusic.R
import kotlin.math.roundToLong

@Composable
internal fun ArtworkSelector(square: Boolean, select: (Boolean) -> Unit, forceDark: Boolean = false) {
    val labelColor = if (forceDark) Color.White else AppleMusicTokens.TextPrimary
    val mutedColor = if (forceDark) Color.White.copy(alpha = 0.72f) else AppleMusicTokens.TextSecondary
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text("Player artwork", color = labelColor, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
        Row(Modifier.fillMaxWidth().padding(top = 6.dp).clip(RoundedCornerShape(14.dp))
            .background(mutedColor.copy(alpha = .14f)).padding(3.dp)) {
            listOf(true, false).forEach { option ->
                val selected = square == option
                val tint = if (selected) Color.White else mutedColor
                Row(Modifier.weight(1f).clip(RoundedCornerShape(11.dp))
                    .background(if (selected) Color(0xffcf2445) else Color.Transparent)
                    .selectable(selected, role = Role.RadioButton) { select(option) }
                    .heightIn(min = 38.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center) {
                    Box(Modifier.size(14.dp, 20.dp).border(1.dp, tint, RoundedCornerShape(3.dp)), contentAlignment = Alignment.TopCenter) {
                        Box(Modifier.padding(if (option) 2.5.dp else 1.dp).size(if (option) 9.dp else 12.dp)
                            .background(tint, RoundedCornerShape(2.dp)))
                    }
                    Spacer(Modifier.width(7.dp))
                    Text(if (option) "Square" else "Full bleed", color = tint, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

internal fun openAppleOutput(context: Context, fallback: () -> Unit) {
    val opened = runCatching {
        Build.VERSION.SDK_INT >= 34 && MediaRouter2.getInstance(context).showSystemOutputSwitcher()
    }.getOrDefault(false)
    if (!opened) {
        val action = if (Build.VERSION.SDK_INT >= 29) Settings.Panel.ACTION_VOLUME else Settings.ACTION_SOUND_SETTINGS
        runCatching { context.startActivity(Intent(action)) }.onFailure { fallback() }
    }
}

@Composable
internal fun ExhaleOutput(route: String, click: () -> Unit) {
    IconButton(click, Modifier.semantics { contentDescription = "Audio output" }) {
        if (route == "Phone Speaker" || route == "Wired Headphones") {
            Icon(if (route == "Phone Speaker") Icons.Rounded.PhoneAndroid else Icons.Rounded.Headphones,
                null, Modifier.size(24.dp), tint = Color.White.copy(alpha = .82f))
        } else Canvas(Modifier.size(24.dp)) {
            val ink = Color.White.copy(alpha = .8f)
            val unit = size.width / 24f
            for (r in listOf(4f, 7.5f, 11f)) {
                val radius = unit * r
                drawArc(ink, 130f, 280f, false, center - Offset(radius, radius),
                    androidx.compose.ui.geometry.Size(radius * 2, radius * 2), style = Stroke(1.7f * unit, cap = StrokeCap.Round))
            }
            drawPath(Path().apply {
                moveTo(12f * unit, 11f * unit)
                lineTo(5.8f * unit, 23f * unit)
                lineTo(18.2f * unit, 23f * unit)
                close()
            }, ink)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ExhaleBar(value: Float, accent: Color, label: String, onChange: (Float) -> Unit,
    modifier: Modifier = Modifier, volume: Boolean = false, enabled: Boolean = true, commit: (() -> Unit)? = null) {
    val interaction = remember { MutableInteractionSource() }
    val dragging by interaction.collectIsDraggedAsState()
    val pressed by interaction.collectIsPressedAsState()
    val thickness by animateDpAsState(if (dragging || pressed) {
        if (volume) 10.dp else 12.dp
    } else if (volume) 6.dp else 7.dp, tween(150), label = "bar-height")
    Slider(value.coerceIn(0f, 1f), onValueChange = onChange, interactionSource = interaction,
        modifier = modifier.fillMaxWidth().height(if (volume) 32.dp else 34.dp).semantics { contentDescription = label },
        enabled = enabled, onValueChangeFinished = commit, thumb = { Spacer(Modifier.size(1.dp)) },
        track = { state ->
            val style = LocalPlayerStudio.current.get("slider")
            if (!volume && style != 0) StudioTrack(style, state.value.coerceIn(0f,1f), accent)
            else Box(Modifier.fillMaxWidth().height(thickness).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = .26f))) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(state.value.coerceIn(0f, 1f)).background(
                    Brush.horizontalGradient(listOf(Color.White, lerp(accent, Color.White, .27f)))))
            }
        })
}

@Composable
internal fun ExhaleScrubber(track: AppleMusicTrackUi, position: Long, duration: Long,
    seek: (Float) -> Unit, accent: Color, quality: () -> Unit, playhead: State<Long>?) {
    var preview by remember(track.title, track.artist, duration) { mutableStateOf<Float?>(null) }
    val fraction = preview ?: if (duration > 0) ((playhead?.value ?: position).toFloat() / duration).coerceIn(0f, 1f) else 0f
    val settingsContext = androidx.compose.ui.platform.LocalContext.current
    val showTotal = remember(settingsContext) { settingsContext.getSharedPreferences("aura_playback_options",android.content.Context.MODE_PRIVATE).getBoolean("total",false) }
    val elapsed = (fraction.toDouble() * duration).roundToLong()
    fun time(ms: Long): String {
        val s = ms.coerceAtLeast(0) / 1000
        return (s / 60).toString() + ":" + (s % 60).toString().padStart(2, '0')
    }
    ExhaleBar(fraction, accent, "Seek", { preview = it }, enabled = duration > 0,
        commit = { preview?.let(seek); preview = null })
    Box(Modifier.fillMaxWidth().height(16.dp).offset(y = (-9).dp)) {
        val ink = Color.White.copy(alpha = if (preview == null) .55f else 1f)
        Text(time(elapsed), Modifier.align(Alignment.CenterStart), fontSize = 12.sp, color = ink)
        Text(if (showTotal) time(duration) else if (duration > 0) "−" + time(duration - elapsed) else "0:00",
            Modifier.align(Alignment.CenterEnd), fontSize = 12.sp, color = ink)
        val label = track.qualityBadge
        val lossless = label.contains("lossless", true) || label.contains("hi-res", true)
        if (LocalPlayerStudio.current.flag("badge",true)) Row(Modifier.align(Alignment.Center).padding(horizontal = 48.dp).clickable(onClickLabel = "Audio quality", onClick = quality)
            .padding(horizontal = 6.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            if (lossless) {
                Icon(painterResource(R.drawable.exhale_lossless), null, Modifier.size(15.dp, 8.dp), tint = Color.White.copy(alpha = .7f))
                Spacer(Modifier.width(4.dp))
            }
            val shimmer = if (lossless && track.isPlaying && android.animation.ValueAnimator.areAnimatorsEnabled()) {
                val phase = rememberInfiniteTransition(label = "quality").animateFloat(0f, 1f,
                    infiniteRepeatable(tween(3000, easing = LinearEasing)), label = "quality-light")
                Modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
                    drawContent()
                    val band = size.width * .6f
                    val centerX = -band + phase.value * (size.width + 2 * band)
                    drawRect(Brush.linearGradient(listOf(ink, Color.White, ink), Offset(centerX - band, 0f),
                        Offset(centerX + band, 0f)), blendMode = BlendMode.SrcIn)
                }
            } else Modifier
            Text(label, shimmer, fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium,
                maxLines = 1, overflow = TextOverflow.Ellipsis, color = if (lossless) Color.White else ink)
        }
    }
}
