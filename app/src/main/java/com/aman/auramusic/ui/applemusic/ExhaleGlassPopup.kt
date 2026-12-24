// Apple player popovers, adapted from Exhale AudioQualityCard and ExhaleSoundOutputPopup.
package com.aman.auramusic.ui.applemusic

import android.os.Build
import android.view.WindowManager
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.*
import com.aman.auramusic.R

private val glassRim = Brush.linearGradient(listOf(
    Color.White.copy(alpha = .48f), Color.White.copy(alpha = .08f), Color.White.copy(alpha = .25f)))
private val glassLight = Brush.verticalGradient(listOf(
    Color.White.copy(alpha = .19f), Color.White.copy(alpha = .055f), Color.White.copy(alpha = .11f)))

@Composable
internal fun Modifier.playerGlass(shape: Shape): Modifier {
    val studio = LocalPlayerStudio.current
    if (!studio.flag("g.player",true)) return clip(shape)
    val opacity = if (studio.get("g.style")==2) .06f else studio.get("g.opacity",32) / 100f
    val tint = studio.color("g.tint",Color.Black).copy(alpha=opacity)
    val rim = studio.color("g.rim",Color.White).copy(alpha=studio.get("g.highlight",55)/100f)
    return clip(shape).background(tint).background(glassLight)
        .border(1.dp, Brush.linearGradient(listOf(rim, Color.Transparent, rim)), shape)
}

@Composable
internal fun ExhaleGlassPopup(track: AppleMusicTrackUi, devices: Boolean, accent: Color, close: () -> Unit) {
    val context = LocalContext.current
    val studio = LocalPlayerStudio.current
    val enabled = studio.flag("g.popup",true)
    val blur = if (enabled && studio.get("g.style") != 2) studio.get("g.blur",18) else 0
    val muted = Color.White.copy(alpha = .68f)
    val route = if (devices) rememberAppleOutputName() else null
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        DisposableEffect(window, blur) {
            window?.setDimAmount(.32f)
            if (Build.VERSION.SDK_INT >= 31 && window != null && blur > 0) {
                window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                window.attributes = window.attributes.apply { blurBehindRadius = (blur * context.resources.displayMetrics.density).toInt() }
            }
            onDispose { if (blur > 0) window?.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND) }
        }
        val reveal = remember { Animatable(0f) }
        LaunchedEffect(Unit) { reveal.animateTo(1f, tween(210, easing = LinearOutSlowInEasing)) }
        val shape = RoundedCornerShape(studio.get("g.round",27).dp)
        val configuration = LocalConfiguration.current
        val width = (minOf(configuration.screenWidthDp, configuration.screenHeightDp).dp *
            if (devices) .89f else .79f).coerceIn(270.dp, 410.dp)
        Column(Modifier.width(width).graphicsLayer {
            alpha = reveal.value
            scaleX = .91f + .09f * reveal.value
            scaleY = scaleX
        }.clip(shape)
            .background(Brush.linearGradient(listOf(
                lerp(Color(0xff33343a), accent, .18f).copy(alpha = .89f),
                Color(0xe61a1b20), Color(0xec28282e))))
            .then(if (enabled) Modifier.background(studio.color("g.tint",Color.Transparent).let { it.copy(alpha = it.alpha * studio.get("g.opacity",32)/100f) }).background(glassLight).border(1.dp, studio.color("g.rim", Color.White).copy(alpha=studio.get("g.highlight",55)/100f), shape) else Modifier.background(Color(0xff252529)))
            .verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (devices) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    EmptyArtworkPlaceholder(Modifier.size(50.dp), track.artworkUrl, 9.dp)
                    Column(Modifier.weight(1f)) {
                        Text(track.title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(track.artist, color = muted, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(close) { Icon(Icons.Rounded.Close, "Close", tint = muted) }
                }
                HorizontalDivider(color = Color.White.copy(alpha = .16f))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(when (route) {
                        "Phone Speaker" -> Icons.Rounded.PhoneAndroid
                        "Wired Headphones" -> Icons.Rounded.Headphones
                        else -> Icons.Rounded.SpeakerGroup
                    }, null, tint = Color.White)
                    Text(route ?: "Audio output", Modifier.weight(1f).padding(horizontal = 12.dp),
                        color = Color.White, fontSize = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (route != null) Icon(Icons.Rounded.Check, null, tint = Color.White)
                }
                AppleDeckVolume(accent)
            } else {
                Spacer(Modifier.height(2.dp))
                if (track.qualityBadge.contains("lossless", true) || track.qualityBadge.contains("hi-res", true)) {
                    Icon(painterResource(R.drawable.exhale_lossless), null,
                        Modifier.align(Alignment.CenterHorizontally).size(62.dp, 33.dp), tint = muted)
                } else {
                    Icon(Icons.Rounded.HighQuality, null, Modifier.align(Alignment.CenterHorizontally).size(40.dp), tint = muted)
                }
                Column(Modifier.padding(horizontal = 10.dp)) {
                    Text(track.qualityBadge, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    Text(track.title, color = muted, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                HorizontalDivider(color = Color.White.copy(alpha = .16f))
                val specs = track.qualityDetail.split('•').map { it.trim() }.filter { it.isNotEmpty() }
                specs.forEachIndexed { index, value ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(when {
                            index == specs.lastIndex && specs.size > 1 -> "Source"
                            specs.size >= 3 && index == 1 -> "Quality"
                            value.contains("bps", true) -> "Bitrate"
                            else -> "Format"
                        }, color = muted, fontSize = 15.sp)
                        Text(value, Modifier.weight(1f), color = Color.White, fontSize = 15.sp,
                            textAlign = androidx.compose.ui.text.style.TextAlign.End)
                    }
                }
            }
            Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(50))
                .playerGlass(RoundedCornerShape(18.dp)).clickable {
                    if (devices) openAppleOutput(context) {
                        android.widget.Toast.makeText(context, "Audio settings unavailable", android.widget.Toast.LENGTH_SHORT).show()
                    }
                    close()
                }.padding(10.dp), contentAlignment = Alignment.Center) {
                Text(if (devices) "Manage devices" else "Done", color = Color.White, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

internal data class ExhaleGlassMenuItem(
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    val selected: Boolean = false,
    val destructive: Boolean = false,
    val onClick: () -> Unit
)

@Composable
internal fun ExhaleGlassContextMenu(
    title: String? = null,
    items: List<ExhaleGlassMenuItem>,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val studio = LocalPlayerStudio.current
    val enabled = studio.flag("g.popup", true)
    val blur = if (enabled && studio.get("g.style") != 2) studio.get("g.blur", 18) else 0
    val shape = RoundedCornerShape(studio.get("g.round", 24).coerceIn(16, 28).dp)
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        DisposableEffect(window, blur) {
            window?.setDimAmount(0.28f)
            if (Build.VERSION.SDK_INT >= 31 && window != null && blur > 0) {
                window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                window.attributes = window.attributes.apply {
                    blurBehindRadius = (blur * context.resources.displayMetrics.density).toInt()
                }
            }
            onDispose { if (blur > 0) window?.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND) }
        }
        val reveal = remember { Animatable(0f) }
        LaunchedEffect(Unit) { reveal.animateTo(1f, tween(180, easing = LinearOutSlowInEasing)) }
        Column(
            modifier = Modifier
                .widthIn(min = 240.dp, max = 320.dp)
                .graphicsLayer {
                    alpha = reveal.value
                    scaleX = 0.92f + 0.08f * reveal.value
                    scaleY = scaleX
                }
                .clip(shape)
                .background(
                    if (enabled) {
                        Brush.verticalGradient(
                            listOf(
                                Color(0xE82A2A30),
                                Color(0xEC1B1B20)
                            )
                        )
                    } else {
                        Brush.verticalGradient(listOf(Color(0xFF25252A), Color(0xFF25252A)))
                    }
                )
                .then(
                    if (enabled) {
                        Modifier
                            .background(glassLight)
                            .border(
                                1.dp,
                                studio.color("g.rim", Color.White).copy(
                                    alpha = (studio.get("g.highlight", 55) / 100f).coerceIn(0.18f, 0.7f)
                                ),
                                shape
                            )
                    } else Modifier
                )
                .padding(vertical = 6.dp)
        ) {
            if (!title.isNullOrBlank()) {
                Text(
                    text = title,
                    color = Color.White.copy(alpha = 0.62f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
                HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
            }
            items.forEachIndexed { index, item ->
                val tint = when {
                    item.destructive -> Color(0xFFFF453A)
                    item.selected -> Color(0xFFFF375F)
                    else -> Color.White
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onDismiss()
                            item.onClick()
                        }
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = item.label,
                        color = tint,
                        fontSize = 16.sp,
                        fontWeight = if (item.selected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (item.selected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(18.dp)
                        )
                    } else if (item.icon != null) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = null,
                            tint = tint.copy(alpha = 0.85f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                if (index < items.lastIndex) {
                    HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
                }
            }
        }
    }
}
