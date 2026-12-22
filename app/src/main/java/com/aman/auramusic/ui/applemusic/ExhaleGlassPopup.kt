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

internal fun Modifier.playerGlass(shape: Shape): Modifier =
    clip(shape).background(Color.Black.copy(alpha = .15f))
        .background(glassLight).border(1.dp, glassRim, shape)

@Composable
internal fun ExhaleGlassPopup(track: AppleMusicTrackUi, devices: Boolean, accent: Color, close: () -> Unit) {
    val context = LocalContext.current
    val muted = Color.White.copy(alpha = .68f)
    val route = if (devices) rememberAppleOutputName() else null
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        DisposableEffect(window) {
            window?.setDimAmount(.32f)
            if (Build.VERSION.SDK_INT >= 31 && window != null) {
                window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                window.attributes = window.attributes.apply { blurBehindRadius = 42 }
            }
            onDispose { }
        }
        val reveal = remember { Animatable(0f) }
        LaunchedEffect(Unit) { reveal.animateTo(1f, tween(210, easing = LinearOutSlowInEasing)) }
        val shape = RoundedCornerShape(27.dp)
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
            .background(glassLight).border(1.dp, glassRim, shape)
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
