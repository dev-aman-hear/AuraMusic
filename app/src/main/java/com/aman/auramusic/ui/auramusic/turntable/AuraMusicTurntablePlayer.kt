package com.aman.auramusic.ui.auramusic.turntable

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SpeakerGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import com.aman.auramusic.ui.applemusic.AppleMusicTrackUi
import com.aman.auramusic.ui.applemusic.EmptyArtworkPlaceholder
import com.aman.auramusic.ui.applemusic.GlassIconButton
import com.aman.auramusic.ui.theme.engine.ThemeProvider
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun AuraMusicTurntableFullscreenPlayer(
    track: AppleMusicTrackUi,
    ambientTint: Color,
    isFavorite: Boolean,
    isShuffleEnabled: Boolean,
    isRepeatEnabled: Boolean,
    isRepeatOne: Boolean,
    onDismiss: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Float) -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenOutput: () -> Unit,
    onOpenQueue: () -> Unit,
    onArtistClick: (String) -> Unit,
    onMoreClick: () -> Unit
) {
    val tokens = ThemeProvider.tokens
    val density = LocalDensity.current.density
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubProgress by remember { mutableFloatStateOf(track.progress) }
    var showTurntable by remember { mutableStateOf(true) }
    val sliderValue = if (isScrubbing) scrubProgress else track.progress.coerceIn(0f, 1f)

    val flipAngle by animateFloatAsState(
        targetValue = if (showTurntable) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessLow),
        label = "aura_music_record_flip"
    )
    val playScale by animateFloatAsState(
        targetValue = if (track.isPlaying) 1.0f else 0.94f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMediumLow),
        label = "aura_music_play_scale"
    )
    val armAngle by animateFloatAsState(
        targetValue = if (track.isPlaying) 24f + sliderValue * 11f else 4f,
        animationSpec = spring(dampingRatio = 0.80f, stiffness = 120f),
        label = "aura_music_tonearm_angle"
    )
    val spinDegrees = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(track.isPlaying, showTurntable) {
        if (!track.isPlaying) return@LaunchedEffect
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last != 0L) {
                    val dt = (now - last) / 1_000_000_000f
                    spinDegrees.floatValue = (spinDegrees.floatValue + dt * 115f) % 360f
                }
                last = now
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        if (tokens.isDark) ambientTint.copy(alpha = 0.42f) else tokens.playerGradientTop,
                        tokens.playerBackground,
                        if (tokens.isDark) AuraMusicTokens.Room else tokens.playerBackground
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Header: Minimize | AURA MUSIC + Mode Flip | More
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassIconButton(
                icon = Icons.Rounded.KeyboardArrowDown,
                contentDescription = "Minimize",
                onClick = onDismiss,
                size = 38.dp,
                iconSize = 24.dp,
                tint = tokens.primaryText,
                showGlassBackground = false
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(AuraMusicTokens.CardCorner))
                    .clickable { showTurntable = !showTurntable }
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Album,
                        contentDescription = null,
                        tint = tokens.accentSecondary,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = if (showTurntable) "AURA MUSIC DECK" else "AURA MUSIC SLEEVE",
                        color = tokens.accentSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.9.sp
                    )
                }
                if (track.qualityBadge.isNotBlank()) {
                    Text(
                        text = "${track.qualityBadge.uppercase()} · TAP TO FLIP",
                        color = tokens.tertiaryText,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 1.2.sp
                    )
                }
            }
            GlassIconButton(
                icon = Icons.Rounded.MoreHoriz,
                contentDescription = "More",
                onClick = onMoreClick,
                size = 38.dp,
                iconSize = 22.dp,
                tint = tokens.primaryText,
                showGlassBackground = false
            )
        }

        Spacer(modifier = Modifier.weight(0.45f))

        // Interactive 3D Sleeve <-> Turntable Deck
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .graphicsLayer {
                    rotationY = flipAngle
                    cameraDistance = 14f * density
                }
                .clickable { showTurntable = !showTurntable },
            contentAlignment = Alignment.Center
        ) {
            if (flipAngle <= 90f) {
                // Front face: Crisp Framed Album Sleeve
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .shadow(
                            elevation = if (track.isPlaying) 22.dp else 10.dp,
                            shape = RoundedCornerShape(6.dp),
                            ambientColor = Color.Black.copy(alpha = 0.50f),
                            spotColor = Color.Black.copy(alpha = 0.60f)
                        )
                        .border(1.dp, AuraMusicTokens.HairlineStrong, RoundedCornerShape(6.dp))
                ) {
                    EmptyArtworkPlaceholder(
                        modifier = Modifier.fillMaxSize(),
                        artworkUrl = track.artworkUrl,
                        cornerRadius = 6.dp,
                        iconSize = 84.dp
                    )
                }
            } else {
                // Back face: Hi-Fi Turntable Deck + Spinning Grooved Vinyl + Strobe + Articulated Tonearm
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { rotationY = 180f }
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF18181D), Color(0xFF0E0E12), Color(0xFF151519))
                            )
                        )
                        .border(1.dp, AuraMusicTokens.HairlineStrong, RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AuraMusicTurntablePlatter(
                        artworkUrl = track.artworkUrl,
                        spinDegrees = spinDegrees.floatValue,
                        armAngle = armAngle,
                        accent = tokens.accent,
                        accentBright = tokens.accentSecondary,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        Spacer(modifier = Modifier.weight(0.55f))

        // Track Title + Artist + Favorite
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    color = tokens.primaryText,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = track.artist,
                    color = tokens.secondaryText,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable { onArtistClick(track.artist) }
                )
            }
            GlassIconButton(
                icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = "Favorite",
                onClick = onToggleFavorite,
                size = 42.dp,
                iconSize = 22.dp,
                tint = if (isFavorite) tokens.accent else tokens.secondaryText,
                showGlassBackground = false
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Minimal Hairline Scrubber
        Slider(
            value = sliderValue,
            onValueChange = {
                isScrubbing = true
                scrubProgress = it
            },
            onValueChangeFinished = {
                isScrubbing = false
                onSeek(scrubProgress)
            },
            colors = SliderDefaults.colors(
                thumbColor = tokens.accentSecondary,
                activeTrackColor = tokens.accent,
                inactiveTrackColor = tokens.progressTrack
            ),
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(track.currentFormatted, color = tokens.tertiaryText, fontSize = 11.5.sp)
            Text(track.durationFormatted, color = tokens.tertiaryText, fontSize = 11.5.sp)
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Transport Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(contentAlignment = Alignment.BottomCenter) {
                GlassIconButton(
                    icon = Icons.Rounded.Shuffle,
                    contentDescription = "Shuffle",
                    onClick = onToggleShuffle,
                    size = 42.dp,
                    iconSize = 22.dp,
                    tint = if (isShuffleEnabled) tokens.accent else tokens.tertiaryText,
                    showGlassBackground = false
                )
                if (isShuffleEnabled) {
                    Box(
                        modifier = Modifier
                            .padding(bottom = 2.dp)
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(tokens.accent)
                    )
                }
            }
            GlassIconButton(
                icon = Icons.Rounded.SkipPrevious,
                contentDescription = "Previous",
                onClick = onPrevious,
                size = 48.dp,
                iconSize = 34.dp,
                tint = tokens.playbackControlTint,
                showGlassBackground = false
            )
            Box(
                modifier = Modifier
                    .size(68.dp)
                    .scale(playScale)
                    .clip(CircleShape)
                    .background(tokens.playbackPrimaryButton)
                    .clickable(onClick = onTogglePlayPause),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (track.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (track.isPlaying) "Pause" else "Play",
                    tint = tokens.playbackPrimaryContent,
                    modifier = Modifier.size(32.dp)
                )
            }
            GlassIconButton(
                icon = Icons.Rounded.SkipNext,
                contentDescription = "Next",
                onClick = onNext,
                size = 48.dp,
                iconSize = 34.dp,
                tint = tokens.playbackControlTint,
                showGlassBackground = false
            )
            Box(contentAlignment = Alignment.BottomCenter) {
                GlassIconButton(
                    icon = if (isRepeatOne) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    contentDescription = "Repeat",
                    onClick = onToggleRepeat,
                    size = 42.dp,
                    iconSize = 22.dp,
                    tint = if (isRepeatEnabled || isRepeatOne) tokens.accent else tokens.tertiaryText,
                    showGlassBackground = false
                )
                if (isRepeatEnabled || isRepeatOne) {
                    Box(
                        modifier = Modifier
                            .padding(bottom = 2.dp)
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(tokens.accent)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.weight(0.4f))

        // Bottom Utility Row: Lyrics | Output | Queue
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 14.dp, top = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassIconButton(
                icon = Icons.Rounded.FormatQuote,
                contentDescription = "Lyrics",
                onClick = onOpenLyrics,
                size = 40.dp,
                iconSize = 20.dp,
                tint = tokens.secondaryText,
                showGlassBackground = false
            )
            GlassIconButton(
                icon = Icons.Rounded.SpeakerGroup,
                contentDescription = "Audio Output",
                onClick = onOpenOutput,
                size = 40.dp,
                iconSize = 20.dp,
                tint = tokens.secondaryText,
                showGlassBackground = false
            )
            GlassIconButton(
                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                contentDescription = "Queue",
                onClick = onOpenQueue,
                size = 40.dp,
                iconSize = 20.dp,
                tint = tokens.secondaryText,
                showGlassBackground = false
            )
        }
    }
}

@Composable
private fun AuraMusicTurntablePlatter(
    artworkUrl: String?,
    spinDegrees: Float,
    armAngle: Float,
    accent: Color,
    accentBright: Color,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val platterCenter = Offset(w * 0.45f, h * 0.52f)
            val recordRadius = minOf(w, h) * 0.44f

            // Strobe rim ring
            drawCircle(
                color = Color(0xFF2B2B32),
                radius = recordRadius + 6.dp.toPx(),
                center = platterCenter
            )
            val dotCount = 36
            val strobeR = recordRadius + 3.dp.toPx()
            repeat(dotCount) { i ->
                val rad = Math.toRadians((i * (360.0 / dotCount)) + spinDegrees * 0.4)
                val dx = (cos(rad) * strobeR).toFloat()
                val dy = (sin(rad) * strobeR).toFloat()
                drawCircle(
                    color = accentBright.copy(alpha = if (i % 3 == 0) 0.45f else 0.16f),
                    radius = 1.1.dp.toPx(),
                    center = platterCenter + Offset(dx, dy)
                )
            }

            // Rotating vinyl disc with grooves and specular wedge
            rotate(degrees = spinDegrees, pivot = platterCenter) {
                drawCircle(
                    color = Color(0xFF0A0A0D),
                    radius = recordRadius,
                    center = platterCenter
                )
                drawArc(
                    brush = Brush.sweepGradient(
                        0f to Color.Transparent,
                        0.08f to Color.White.copy(alpha = 0.08f),
                        0.16f to Color.Transparent,
                        0.56f to Color.White.copy(alpha = 0.07f),
                        0.66f to Color.Transparent,
                        1f to Color.Transparent,
                        center = platterCenter
                    ),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = true,
                    topLeft = Offset(platterCenter.x - recordRadius, platterCenter.y - recordRadius),
                    size = Size(recordRadius * 2f, recordRadius * 2f)
                )
                listOf(0.92f, 0.84f, 0.76f, 0.68f, 0.60f, 0.52f).forEachIndexed { idx, frac ->
                    drawCircle(
                        color = Color.White.copy(alpha = if (idx % 2 == 0) 0.08f else 0.045f),
                        radius = recordRadius * frac,
                        center = platterCenter,
                        style = Stroke(width = 0.7.dp.toPx())
                    )
                }
                // Label base ring
                drawCircle(
                    color = accent.copy(alpha = 0.85f),
                    radius = recordRadius * 0.38f,
                    center = platterCenter
                )
            }

            // Articulated tonearm assembly (top-right pivot)
            val pivot = Offset(w * 0.86f, h * 0.16f)
            val armLen = minOf(w, h) * 0.56f
            drawCircle(color = Color(0xFF2E2E36), radius = 14.dp.toPx(), center = pivot)
            drawCircle(color = Color(0xFF141418), radius = 9.dp.toPx(), center = pivot)
            drawCircle(color = accentBright.copy(alpha = 0.5f), radius = 3.dp.toPx(), center = pivot)

            rotate(degrees = armAngle, pivot = pivot) {
                val headPos = Offset(pivot.x, pivot.y + armLen)
                // Counterweight
                drawLine(
                    color = Color(0xFF3E3E48),
                    start = Offset(pivot.x, pivot.y - 16.dp.toPx()),
                    end = pivot,
                    strokeWidth = 6.dp.toPx(),
                    cap = StrokeCap.Round
                )
                // Tonearm shaft
                drawLine(
                    color = Color(0xFFC8C8D4),
                    start = pivot,
                    end = headPos,
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round
                )
                // Headshell cartridge
                drawRoundRect(
                    color = accent,
                    topLeft = Offset(headPos.x - 5.dp.toPx(), headPos.y - 4.dp.toPx()),
                    size = Size(10.dp.toPx(), 16.dp.toPx()),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx())
                )
            }
        }

        // Center cover-art label rotating smoothly on top of the vinyl platter
        Box(
            modifier = Modifier
                .fillMaxSize(0.31f)
                .graphicsLayer {
                    translationX = -size.width * 0.16f
                    translationY = size.height * 0.06f
                    rotationZ = spinDegrees
                }
                .clip(CircleShape)
                .border(2.dp, accent, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (!artworkUrl.isNullOrBlank()) {
                AsyncImage(
                    model = artworkUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.radialGradient(listOf(accentBright, accent)))
                )
            }
            // Spindle hole
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(AuraMusicTokens.Room)
                    .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
            )
        }
    }
}
