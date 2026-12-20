package com.aman.auramusic.ui.applemusic

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aman.auramusic.online.model.OnlineSong
import com.aman.auramusic.ui.theme.engine.ThemeProvider

/**
 * Dedicated YouTube Music–style UI components (no shared Apple Music glass/card components).
 * Proportions match Levyra's YouTubeMusicDesign (165.dp cards, 4.dp corners, 2.dp song thumbs).
 */
@Composable
fun YtmSectionHeader(
    title: String,
    actionLabel: String? = "More",
    onActionClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val tokens = ThemeProvider.tokens
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = tokens.primaryText,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.2).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (actionLabel != null) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .border(1.dp, tokens.divider, CircleShape)
                    .clickable(onClick = onActionClick)
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
                Text(
                    text = actionLabel,
                    color = tokens.primaryText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
fun YtmSquareCard(
    title: String,
    subtitle: String,
    artworkUrl: String?,
    gradientColors: List<Color>? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = ThemeProvider.tokens
    Column(
        modifier = modifier
            .width(165.dp)
            .clickable(onClick = onClick)
    ) {
        if (!artworkUrl.isNullOrBlank()) {
            EmptyArtworkPlaceholder(
                modifier = Modifier.size(165.dp),
                artworkUrl = artworkUrl,
                cornerRadius = 4.dp,
                iconSize = 44.dp
            )
        } else if (gradientColors != null) {
            Box(
                modifier = Modifier
                    .size(165.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Brush.linearGradient(gradientColors))
            )
        } else {
            EmptyArtworkPlaceholder(
                modifier = Modifier.size(165.dp),
                cornerRadius = 4.dp,
                iconSize = 44.dp
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = title,
            color = tokens.primaryText,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            color = tokens.secondaryText,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun YtmSongRow(
    song: OnlineSong,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = ThemeProvider.tokens
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        EmptyArtworkPlaceholder(
            modifier = Modifier.size(48.dp),
            artworkUrl = song.artworkUrl,
            cornerRadius = 2.dp,
            iconSize = 20.dp
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                color = tokens.primaryText,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = song.artist,
                color = tokens.secondaryText,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.Rounded.MoreVert,
            contentDescription = null,
            tint = tokens.secondaryText,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
fun YtmArtistShelf(
    artists: List<Pair<String, String?>>,
    onArtistClick: (String) -> Unit,
    onMoreClick: () -> Unit
) {
    val tokens = ThemeProvider.tokens
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        YtmSectionHeader(title = "Artists you might like", onActionClick = onMoreClick)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            items(artists) { (name, artworkUrl) ->
                Column(
                    modifier = Modifier
                        .width(120.dp)
                        .clickable { onArtistClick(name) },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    EmptyArtworkPlaceholder(
                        modifier = Modifier.size(120.dp),
                        artworkUrl = artworkUrl,
                        cornerRadius = 60.dp,
                        iconSize = 38.dp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = name,
                        color = tokens.primaryText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
