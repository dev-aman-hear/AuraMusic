package com.aman.auramusic.ui.applemusic

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aman.auramusic.ui.components.AuraPlayPauseGlyph
import com.aman.auramusic.ui.components.AuraSpringIconButton

@Composable
fun AppleMusicMiniPlayer(
    track: AppleMusicTrackUi,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit = {},
    isCompact: Boolean = false,
    modifier: Modifier = Modifier
) {
    if (com.aman.auramusic.ui.theme.engine.ThemeProvider.usesLiquidCapsule) {
        LiquidCapsuleMiniPlayer(
            track = track,
            onExpand = onExpand,
            onTogglePlayPause = onTogglePlayPause,
            onNext = onNext,
            onPrevious = onPrevious,
            modifier = modifier
        )
        return
    }

    DockedSkinMiniPlayer(
        track = track,
        onExpand = onExpand,
        onTogglePlayPause = onTogglePlayPause,
        onNext = onNext,
        onPrevious = onPrevious,
        modifier = modifier
    )
}

@Composable
private fun DockedSkinMiniPlayer(
    track: AppleMusicTrackUi,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val tokens = com.aman.auramusic.ui.theme.engine.ThemeProvider.tokens
    val isSpotify = tokens.preset == com.aman.auramusic.ui.theme.engine.ThemePreset.SPOTIFY
    val isYtm = tokens.preset == com.aman.auramusic.ui.theme.engine.ThemePreset.YOUTUBE_MUSIC
    val isApple = tokens.preset == com.aman.auramusic.ui.theme.engine.ThemePreset.APPLE_MUSIC
    val palette = rememberArtworkPalette(
        artworkUrl = track.artworkUrl,
        dynamicColorsEnabled = isSpotify && !track.artworkUrl.isNullOrBlank(),
        isDarkTheme = tokens.isDark
    )
    val animatedContainer by animateColorAsState(
        targetValue = if (isSpotify && !track.artworkUrl.isNullOrBlank()) {
            lerp(tokens.miniPlayerBackground, palette.topBg, if (tokens.isDark) 0.65f else 0.25f)
        } else {
            tokens.miniPlayerBackground
        },
        animationSpec = tween(400),
        label = "docked_mini_bg"
    )
    val auraTokens = com.aman.auramusic.ui.theme.auratokens.AuraTheme.tokens
    val shape = when {
        isApple -> auraTokens.capsuleShape
        isSpotify -> auraTokens.cardShape
        else -> RoundedCornerShape(0.dp)
    }
    val horizontalInset = when {
        isApple -> 20.dp
        isSpotify -> 8.dp
        else -> 0.dp
    }
    val artworkCorner = if (isApple) 5.dp else auraTokens.thumbnailCornerRadius
    val containerColor = when {
        isApple -> com.aman.auramusic.ui.themes.applemusic.AppleMusicDesign.chrome
        isSpotify -> animatedContainer
        else -> tokens.miniPlayerBackground
    }
    val haptics = LocalHapticFeedback.current
    var dragOffsetX by remember(track.title) { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalInset)
            .height(if (isApple) 48.dp else AppleMusicTokens.MiniPlayerHeight)
            .then(
                if (auraTokens.cardElevation > 0.dp) {
                    Modifier.shadow(auraTokens.cardElevation, shape)
                } else Modifier
            )
            .clip(shape)
            .background(containerColor)
            .then(
                if (auraTokens.cardBorderWidth > 0.dp && isApple) {
                    Modifier.border(0.5.dp, com.aman.auramusic.ui.themes.applemusic.AppleMusicDesign.chromeStroke, shape)
                } else Modifier
            )
            .pointerInput(track.title) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        dragOffsetX = (dragOffsetX + dragAmount).coerceIn(-120f, 120f)
                    },
                    onDragEnd = {
                        when {
                            dragOffsetX <= -56f -> {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onNext()
                            }
                            dragOffsetX >= 56f -> {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onPrevious()
                            }
                        }
                        dragOffsetX = 0f
                    },
                    onDragCancel = { dragOffsetX = 0f }
                )
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onExpand
            )
    ) {
        if (isYtm) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(0.6.dp)
                    .background(auraTokens.divider)
            )
        }
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!LocalPlayerStudio.current.flag("hideThumb")) {
            EmptyArtworkPlaceholder(
                modifier = Modifier.size(if (isApple) 36.dp else 40.dp),
                artworkUrl = track.artworkUrl,
                cornerRadius = LocalPlayerStudio.current.get("thumbRadius", artworkCorner.value.toInt()).dp,
                iconSize = 20.dp
            )

            Spacer(modifier = Modifier.width(10.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    color = auraTokens.primaryText,
                    fontSize = if (isApple) 12.sp else 14.sp,
                    lineHeight = 16.sp,
                    fontWeight = if (isApple) FontWeight.Medium else FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
                )
                if (track.artist.isNotBlank()) {
                    Text(
                        text = track.artist,
                        color = auraTokens.secondaryText,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
                    )
                }
            }

            AuraSpringIconButton(
                onClick = onTogglePlayPause,
                contentDescription = if (track.isPlaying) "Pause" else "Play",
                modifier = Modifier.size(36.dp)
            ) {
                AuraPlayPauseGlyph(
                    playing = track.isPlaying,
                    color = auraTokens.iconTint,
                    modifier = Modifier.size(24.dp)
                )
            }

            AuraSpringIconButton(
                onClick = onNext,
                contentDescription = "Next",
                modifier = Modifier.size(36.dp)
            ) {
                androidx.compose.material3.Icon(
                    imageVector = Icons.Rounded.FastForward,
                    contentDescription = null,
                    tint = auraTokens.iconTint,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        // Bottom progress indicator line strictly from AuraTheme.tokens
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = if (isSpotify || isApple) 12.dp else 0.dp)
                .height(2.dp)
                .background(auraTokens.divider)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(track.progress.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .background(auraTokens.progressBarAccent)
            )
        }
    }
}
