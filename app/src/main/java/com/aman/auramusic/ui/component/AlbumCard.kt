package com.aman.auramusic.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Album/playlist tile backed by the shared feed card so all discovery feeds stay consistent. */
@Composable
fun AlbumCard(
    title: String,
    subtitle: String,
    artworkModel: Any?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 148.dp,
    elevation: Dp = 2.dp
) {
    AuraFeedArtworkCard(
        title = title,
        subtitle = subtitle,
        artworkModel = artworkModel,
        onClick = onClick,
        modifier = modifier,
        size = size,
        cornerRadius = 15.dp,
        elevation = elevation
    )
}
