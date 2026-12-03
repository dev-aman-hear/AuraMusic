package com.aman.auramusic.ui.applemusic

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun AppleMusicMiniPlayer(
    track: AppleMusicTrackUi,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    isCompact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val height = if (isCompact) AppleMusicTokens.BottomBarHeight else AppleMusicTokens.MiniPlayerHeight
    val cornerRadius = AppleMusicTokens.CornerRadiusPill

    LiquidGlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onExpand
            ),
        shape = RoundedCornerShape(cornerRadius),
        darkTint = true,
        elevation = 16.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = if (isCompact) 10.dp else 12.dp,
                    end = if (isCompact) 8.dp else 10.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            EmptyArtworkPlaceholder(
                modifier = Modifier.size(if (isCompact) 34.dp else 40.dp),
                artworkUrl = track.artworkUrl,
                cornerRadius = if (isCompact) 7.dp else AppleMusicTokens.CornerRadiusArtworkSmall,
                iconSize = if (isCompact) 16.dp else 20.dp
            )

            Spacer(modifier = Modifier.width(if (isCompact) 8.dp else 10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    color = AppleMusicTokens.TextPrimary,
                    fontSize = if (isCompact) 13.5.sp else 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
                )
                if (!isCompact && track.artist.isNotBlank()) {
                    Text(
                        text = track.artist,
                        color = AppleMusicTokens.TextSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
                    )
                }
            }

            GlassIconButton(
                icon = if (track.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (track.isPlaying) "Pause" else "Play",
                onClick = onTogglePlayPause,
                size = 34.dp,
                iconSize = 22.dp,
                showGlassBackground = false
            )

            if (!isCompact) {
                GlassIconButton(
                    icon = Icons.Rounded.FastForward,
                    contentDescription = "Next",
                    onClick = onNext,
                    size = 34.dp,
                    iconSize = 22.dp,
                    showGlassBackground = false
                )
            }
        }
    }
}
