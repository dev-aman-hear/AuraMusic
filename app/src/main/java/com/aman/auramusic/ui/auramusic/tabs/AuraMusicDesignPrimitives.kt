package com.aman.auramusic.ui.auramusic.tabs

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.aman.auramusic.ui.theme.engine.ThemePreset
import com.aman.auramusic.ui.theme.engine.ThemeProvider
import com.aman.auramusic.ui.theme.engine.ThemeTokens

@Composable
fun AuraMusicArtworkImage(
    artworkUrl: String?,
    contentDescription: String?,
    shape: Shape,
    modifier: Modifier = Modifier,
    fallbackColors: List<Color> = emptyList(),
    showBorder: Boolean = false
) {
    val tokens = ThemeProvider.tokens
    val borderColor = if (tokens.preset == ThemePreset.AURA_DEFAULT) {
        Color.White.copy(alpha = 0.16f)
    } else {
        tokens.cardBorder
    }
    val baseGradient = if (fallbackColors.size >= 2) {
        Brush.linearGradient(fallbackColors)
    } else {
        Brush.linearGradient(listOf(tokens.elevatedSurface, tokens.surface))
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(baseGradient)
            .then(if (showBorder) Modifier.border(0.8.dp, borderColor, shape) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = tokens.tertiaryText.copy(alpha = 0.55f),
            modifier = Modifier.size(22.dp)
        )
        if (!artworkUrl.isNullOrBlank()) {
            AsyncImage(
                model = artworkUrl,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
fun AuraMusicSectionHeading(
    title: String,
    modifier: Modifier = Modifier,
    eyebrow: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    val tokens = ThemeProvider.tokens
    val preset = tokens.preset
    val isAuraMusic = preset == ThemePreset.AURA_DEFAULT
    val isYtm = preset == ThemePreset.YOUTUBE_MUSIC

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onActionClick != null) Modifier.clickable(onClick = onActionClick) else Modifier)
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        Column(modifier = Modifier.weight(1f)) {
            if (isAuraMusic && !eyebrow.isNullOrBlank()) {
                Text(
                    text = eyebrow.uppercase(),
                    color = tokens.tertiaryText,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.8.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
            }
            Text(
                text = if (isAuraMusic) title.uppercase() else title,
                color = tokens.primaryText,
                fontSize = if (isAuraMusic) 13.sp else if (isYtm) 20.sp else 22.sp,
                fontWeight = if (isAuraMusic) FontWeight.SemiBold else FontWeight.Bold,
                letterSpacing = if (isAuraMusic) 1.5.sp else (-0.4).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (onActionClick != null) {
            when {
                isYtm -> {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .border(0.8.dp, tokens.cardBorder, CircleShape)
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "More",
                            color = tokens.primaryText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                isAuraMusic -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "SEE ALL",
                            color = tokens.accentSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.4.sp
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = tokens.accentSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                else -> {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = if (preset == ThemePreset.APPLE_MUSIC) tokens.accent else tokens.tertiaryText,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun AuraMusicEditorialCard(
    title: String,
    subtitle: String,
    artworkUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fallbackColors: List<Color> = emptyList(),
    cardWidth: Dp = 158.dp,
    cornerRadius: Dp = 10.dp
) {
    val tokens = ThemeProvider.tokens
    val isAuraMusic = tokens.preset == ThemePreset.AURA_DEFAULT
    val shape = RoundedCornerShape(cornerRadius)
    Column(
        modifier = modifier
            .width(cardWidth)
            .clickable(onClick = onClick)
    ) {
        AuraMusicArtworkImage(
            artworkUrl = artworkUrl,
            contentDescription = title,
            shape = shape,
            fallbackColors = fallbackColors,
            showBorder = isAuraMusic,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = title.replace("\n", " "),
            color = tokens.primaryText,
            fontSize = if (isAuraMusic) 13.5.sp else 14.sp,
            fontWeight = if (isAuraMusic) FontWeight.Medium else FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (subtitle.isNotBlank()) {
            Text(
                text = subtitle,
                color = tokens.secondaryText,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun AuraMusicTallHeroCard(
    badge: String,
    title: String,
    subtitle: String,
    artworkUrl: String?,
    fallbackColors: List<Color>,
    cornerRadius: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = ThemeProvider.tokens
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .width(214.dp)
            .height(268.dp)
            .clip(shape)
            .background(
                if (fallbackColors.size >= 2) Brush.linearGradient(fallbackColors)
                else Brush.linearGradient(listOf(tokens.accent, tokens.elevatedSurface))
            )
            .border(0.8.dp, tokens.cardBorder, shape)
            .clickable(onClick = onClick)
    ) {
        if (!artworkUrl.isNullOrBlank()) {
            AsyncImage(
                model = artworkUrl,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.14f),
                        0.45f to Color.Black.copy(alpha = 0.25f),
                        1f to Color.Black.copy(alpha = 0.86f)
                    )
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Text(
                text = badge.uppercase(),
                color = Color.White.copy(alpha = 0.78f),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = title.replace("\n", " "),
                color = Color.White,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 22.sp
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = Color.White.copy(alpha = 0.80f),
                fontSize = 12.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(12.dp)
                .size(32.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.48f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = "Play",
                tint = Color.White,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@Composable
fun AuraMusicTrackRow(
    title: String,
    subtitle: String,
    artworkUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    rank: Int? = null,
    cornerRadius: Dp = 6.dp,
    horizontalPadding: Dp = 20.dp,
    onMoreClick: (() -> Unit)? = null
) {
    val tokens = ThemeProvider.tokens
    val isAuraMusic = tokens.preset == ThemePreset.AURA_DEFAULT
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = horizontalPadding, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (rank != null) {
            Text(
                text = rank.toString().padStart(2, '0'),
                color = if (rank <= 3) tokens.accent else tokens.tertiaryText,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.width(26.dp)
            )
        }
        AuraMusicArtworkImage(
            artworkUrl = artworkUrl,
            contentDescription = title,
            shape = RoundedCornerShape(cornerRadius),
            showBorder = isAuraMusic,
            modifier = Modifier.size(48.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = tokens.primaryText,
                fontSize = 14.5.sp,
                fontWeight = if (isAuraMusic) FontWeight.Medium else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = tokens.secondaryText,
                fontSize = 12.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (onMoreClick != null) {
            IconButton(
                onClick = onMoreClick,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "More",
                    tint = tokens.secondaryText,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun AuraMusicPillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = ThemeProvider.tokens
    val isAuraMusic = tokens.preset == ThemePreset.AURA_DEFAULT
    val shape = RoundedCornerShape(if (isAuraMusic) 4.dp else 20.dp)
    val bg = if (selected) tokens.chipSelectedBackground else tokens.chipUnselectedBackground
    val fg = if (selected) tokens.chipSelectedText else tokens.chipUnselectedText
    Box(
        modifier = modifier
            .height(34.dp)
            .clip(shape)
            .background(bg)
            .border(
                width = if (isAuraMusic) 1.dp else 0.7.dp,
                color = if (selected) tokens.accent.copy(alpha = 0.65f) else tokens.cardBorder,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (isAuraMusic) label.uppercase() else label,
            color = fg,
            fontSize = if (isAuraMusic) 10.5.sp else 13.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = if (isAuraMusic) 1.2.sp else 0.sp,
            maxLines = 1
        )
    }
}

@Composable
fun AuraMusicSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    tokens: ThemeTokens,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isAuraMusic = tokens.preset == ThemePreset.AURA_DEFAULT
    val isSpotify = tokens.preset == ThemePreset.SPOTIFY
    val shape = RoundedCornerShape(if (isAuraMusic) 6.dp else if (isSpotify) 8.dp else 24.dp)
    val containerColor = when {
        isSpotify && !tokens.isDark -> Color(0xFFECECEE)
        isSpotify -> Color.White
        isAuraMusic && tokens.isDark -> Color(0xFF151518)
        else -> tokens.inputBackground
    }
    val contentColor = if (isSpotify && tokens.isDark) Color(0xFF121212) else tokens.primaryText
    val hintColor = if (isSpotify && tokens.isDark) Color(0xFF535353) else tokens.tertiaryText

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(shape)
            .background(containerColor)
            .border(
                width = if (isAuraMusic) 1.dp else 0.6.dp,
                color = if (isAuraMusic) Color.White.copy(alpha = 0.16f) else tokens.cardBorder,
                shape = shape
            )
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = hintColor,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text(
                    text = placeholder,
                    color = hintColor,
                    fontSize = 14.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(
                    color = contentColor,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                ),
                cursorBrush = SolidColor(if (isSpotify && tokens.isDark) Color(0xFF121212) else tokens.accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (query.isNotEmpty()) {
            IconButton(
                onClick = { onQueryChange("") },
                modifier = Modifier.size(30.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Clear",
                    tint = hintColor,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun AuraMusicIconCircleButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp,
    iconSize: Dp = 20.dp,
    tint: Color = ThemeProvider.tokens.primaryText,
    showSurface: Boolean = true
) {
    val tokens = ThemeProvider.tokens
    val isAuraMusic = tokens.preset == ThemePreset.AURA_DEFAULT
    val shape = if (isAuraMusic && showSurface) RoundedCornerShape(6.dp) else CircleShape
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .then(
                if (showSurface) {
                    Modifier
                        .background(if (isAuraMusic && tokens.isDark) Color(0xFF151518) else tokens.elevatedSurface)
                        .border(
                            width = 0.8.dp,
                            color = if (isAuraMusic && tokens.isDark) Color.White.copy(alpha = 0.16f) else tokens.cardBorder,
                            shape = shape
                        )
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}
