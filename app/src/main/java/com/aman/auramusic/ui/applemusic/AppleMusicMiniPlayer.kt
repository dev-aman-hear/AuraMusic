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
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
            morphFraction = { if (isCompact) 1f else 0f },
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
    val isClassicFlat = !isSpotify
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
    val shape = if (isSpotify) auraTokens.cardShape else RoundedCornerShape(0.dp)
    val horizontalInset = if (isSpotify) 8.dp else 0.dp
    val artworkCorner = if (isClassicFlat) 6.dp else auraTokens.thumbnailCornerRadius
    val containerColor = if (isSpotify) animatedContainer else tokens.miniPlayerBackground
    val studio = LocalPlayerStudio.current
    val showPrev = studio.flag("mini.prev", false)
    val showPlayPause = studio.flag("mini.playPause", true)
    val showNext = studio.flag("mini.next", true)
    val showProgress = studio.flag("mini.progress", false)

    val surfaceModifier = Modifier
        .clip(shape)
        .background(containerColor)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalInset)
            .height(AppleMusicTokens.MiniPlayerHeight)
            .then(surfaceModifier)
            .miniPlayerSwipe(track.title, onNext, onPrevious)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onExpand
            )
    ) {
        if (isClassicFlat) {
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
                modifier = Modifier.size(40.dp),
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
                    fontSize = 14.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.SemiBold,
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

            if (showPrev) {
                AuraSpringIconButton(
                    onClick = onPrevious,
                    contentDescription = "Previous",
                    modifier = Modifier.size(34.dp)
                ) {
                    androidx.compose.material3.Icon(
                        imageVector = Icons.Rounded.FastRewind,
                        contentDescription = null,
                        tint = auraTokens.iconTint,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }

            if (showPlayPause) {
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
            }

            if (showNext) {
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
        }

        if (showProgress) {
            // Bottom progress indicator line strictly from AuraTheme.tokens
            val progressColor = if (isSpotify || isYtm) auraTokens.progressBarAccent else tokens.accent
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = if (isSpotify) 12.dp else 0.dp)
                    .height(2.dp)
                    .background(auraTokens.divider)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(track.progress.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .background(progressColor)
                )
            }
        }
    }
}

@Composable
internal fun Modifier.miniPlayerSwipe(
    title: String,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onOffset: (Float) -> Unit = {}
): Modifier {
    val next by rememberUpdatedState(onNext)
    val previous by rememberUpdatedState(onPrevious)
    val offset by rememberUpdatedState(onOffset)
    val haptics = LocalHapticFeedback.current
    return pointerInput(title, haptics) {
        var distance = 0f
        fun reset() {
            distance = 0f
            offset(0f)
        }
        detectHorizontalDragGestures(
            onHorizontalDrag = { change, amount ->
                change.consume()
                distance = (distance + amount).coerceIn(-120f, 120f)
                offset(distance)
            },
            onDragEnd = {
                if (kotlin.math.abs(distance) >= 56f) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (distance < 0f) next() else previous()
                }
                reset()
            },
            onDragCancel = ::reset
        )
    }
}
