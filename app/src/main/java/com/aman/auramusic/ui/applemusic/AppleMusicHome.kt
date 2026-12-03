package com.aman.auramusic.ui.applemusic

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aman.auramusic.online.model.OnlineSong

private data class MadeForYouDemo(
    val title: String,
    val artists: String,
    val colors: List<Color>
)

private data class SquareCardDemo(
    val title: String,
    val subtitle: String,
    val colors: List<Color>
)

/**
 * Rich Apple Music–style Home UI with scrollable sections matching the iOS 26 reference.
 */
@Composable
fun AppleMusicHomePage(
    contentPadding: PaddingValues,
    onHeroClick: (title: String, subtitle: String) -> Unit,
    onCardClick: (title: String, subtitle: String) -> Unit,
    liveSongs: List<OnlineSong> = emptyList(),
    recentlyPlayedSongs: List<OnlineSong> = emptyList(),
    liveArtists: List<Pair<String, String?>> = emptyList(),
    onOnlineSongClick: (OnlineSong, List<OnlineSong>) -> Unit = { _, _ -> },
    onArtistClick: (String) -> Unit = {},
    onSectionClick: (String) -> Unit = {},
    onScrollMinimizeChange: (Boolean) -> Unit = {},
    onProfileClick: () -> Unit = {},
    listState: androidx.compose.foundation.lazy.LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier
) {
    ScrollMinimizeEffect(
        listState = listState,
        onScrollMinimizeChange = onScrollMinimizeChange
    )
    val playlistsMadeForYou = remember {
        listOf(
            MadeForYouDemo(
                "Friends",
                "Taylor Swift, LANY, Charli XCX, Justin Bieber, and more",
                listOf(Color(0xFF2E7CF6), Color(0xFF15459E))
            ),
            MadeForYouDemo(
                "Heavy\nRotation",
                "The Weeknd, Sabrina Carpenter, Travis Scott, and more",
                listOf(Color(0xFFF5A623), Color(0xFFD06A12))
            ),
            MadeForYouDemo(
                "Chill\nMix",
                "Frank Ocean, SZA, Daniel Caesar, Lana Del Rey, and more",
                listOf(Color(0xFF43B581), Color(0xFF1B5E42))
            ),
            MadeForYouDemo(
                "Get Up!\nMix",
                "Dua Lipa, Calvin Harris, Fred again.., and more",
                listOf(Color(0xFFE94057), Color(0xFF8A2387))
            )
        )
    }

    val stationsForYou = remember {
        listOf(
            SquareCardDemo("Aura Station", "Personalized Radio", listOf(Color(0xFFFF416C), Color(0xFFFF4B2B))),
            SquareCardDemo("Discovery Station", "New Music Daily", listOf(Color(0xFF4776E6), Color(0xFF8E54E9))),
            SquareCardDemo("Late Night Radio", "Ambient & Downtempo", listOf(Color(0xFF232526), Color(0xFF414345))),
            SquareCardDemo("Pure Focus", "Instrumental", listOf(Color(0xFF11998E), Color(0xFF38EF7D)))
        )
    }

    val recentlyPlayed = remember {
        listOf(
            SquareCardDemo("Midnight Echoes", "Luna", listOf(Color(0xFF3A1C71), Color(0xFFD76D77))),
            SquareCardDemo("Glass Horizon", "Kaelen", listOf(Color(0xFF0F2027), Color(0xFF2C5364))),
            SquareCardDemo("Velvet Skies", "Solstice", listOf(Color(0xFF614385), Color(0xFF516395))),
            SquareCardDemo("Neon Drift", "Vesper", listOf(Color(0xFFC31432), Color(0xFF240B36))),
            SquareCardDemo("After Hours", "The Weeknd", listOf(Color(0xFF8E0E00), Color(0xFF1F1C18)))
        )
    }

    val albumsWeLove = remember {
        listOf(
            SquareCardDemo("Golden Hour", "Kacey Musgraves", listOf(Color(0xFFF7971E), Color(0xFFFFD200))),
            SquareCardDemo("Blonde", "Frank Ocean", listOf(Color(0xFF56AB2F), Color(0xFFA8E063))),
            SquareCardDemo("Currents", "Tame Impala", listOf(Color(0xFF4A00E0), Color(0xFF8E2DE2))),
            SquareCardDemo("Melodrama", "Lorde", listOf(Color(0xFF1A2980), Color(0xFF26D0CE)))
        )
    }

    val artistsYouLove = remember(liveArtists) {
        if (liveArtists.isNotEmpty()) liveArtists
        else listOf("Justin Bieber", "Taylor Swift", "The Weeknd", "Dua Lipa", "Frank Ocean", "SZA").map { it to null }
    }

    Box(
        modifier = modifier.fillMaxSize()
    ) {
        // Subtle iOS 27 ambient top glow
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(240.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0x33FA2D48),
                            Color(0x142E7CF6),
                            Color.Transparent
                        )
                    )
                )
        )

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(
                top = 12.dp,
                bottom = contentPadding.calculateBottomPadding()
            ),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
        // Large iOS Home Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Home",
                    color = AppleMusicTokens.TextPrimary,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp
                )
                GlassIconButton(
                    icon = Icons.Rounded.Person,
                    contentDescription = "Profile",
                    onClick = onProfileClick,
                    size = 38.dp,
                    iconSize = 20.dp
                )
            }
        }

        // Playlists Made for You (Tall vertical Apple Music cards like reference image)
        item {
            Column {
                AppleMusicSectionHeader(
                    title = "Playlists Made for You",
                    onClick = { onSectionClick("Playlists Made for You") },
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(playlistsMadeForYou) { item ->
                        MadeForYouTallCard(
                            title = item.title,
                            artists = item.artists,
                            colors = item.colors,
                            onClick = { onHeroClick(item.title.replace("\n", " "), "Made for You") }
                        )
                    }
                }
            }
        }

        // Stations for You
        item {
            Column {
                AppleMusicSectionHeader(
                    title = "Stations for You",
                    onClick = { onSectionClick("Stations for You") },
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(stationsForYou) { item ->
                        BigSquareArtworkCard(
                            title = item.title,
                            subtitle = item.subtitle,
                            gradientColors = item.colors,
                            onClick = { onCardClick(item.title, item.subtitle) }
                        )
                    }
                }
            }
        }

        // Recently Played
        item {
            Column {
                AppleMusicSectionHeader(
                    title = "Recently Played",
                    onClick = { onSectionClick("Recently Played") },
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    val recentDisplay = if (recentlyPlayedSongs.isNotEmpty()) recentlyPlayedSongs else liveSongs
                    if (recentDisplay.isNotEmpty()) {
                        items(recentDisplay.take(8)) { song ->
                            BigSquareArtworkCard(
                                title = song.title,
                                subtitle = song.artist,
                                artworkUrl = song.artworkUrl,
                                onClick = { onOnlineSongClick(song, recentDisplay) }
                            )
                        }
                    } else {
                        items(recentlyPlayed) { item ->
                            BigSquareArtworkCard(
                                title = item.title,
                                subtitle = item.subtitle,
                                gradientColors = item.colors,
                                onClick = { onCardClick(item.title, item.subtitle) }
                            )
                        }
                    }
                }
            }
        }

        // Artists You Love
        item {
            Column {
                AppleMusicSectionHeader(
                    title = "Artists You Love",
                    onClick = { onSectionClick("Artists You Love") },
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(artistsYouLove) { (artistName, artworkUrl) ->
                        Column(
                            modifier = Modifier
                                .width(114.dp)
                                .clickable { onArtistClick(artistName) },
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            EmptyArtworkPlaceholder(
                                modifier = Modifier.size(114.dp),
                                artworkUrl = artworkUrl,
                                cornerRadius = 57.dp,
                                iconSize = 40.dp
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = artistName,
                                color = AppleMusicTokens.TextPrimary,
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

        // Playlists We Love
        item {
            Column {
                AppleMusicSectionHeader(
                    title = "Playlists We Love",
                    onClick = { onSectionClick("Playlists We Love") },
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(albumsWeLove) { item ->
                        BigSquareArtworkCard(
                            title = item.title,
                            subtitle = item.subtitle,
                            gradientColors = item.colors,
                            onClick = { onCardClick(item.title, item.subtitle) }
                        )
                    }
                }
            }
        }
    }
    }
}

@Composable
fun AppleMusicSectionHeader(
    title: String,
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = AppleMusicTokens.TextPrimary,
            fontSize = 21.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.3).sp
        )
        Spacer(modifier = Modifier.width(2.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = AppleMusicTokens.TextTertiary,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
fun MadeForYouTallCard(
    title: String,
    artists: String,
    colors: List<Color>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "made_for_you_scale"
    )

    Box(
        modifier = modifier
            .width(168.dp)
            .height(226.dp)
            .scale(scale)
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.linearGradient(colors))
            .border(0.8.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(16.dp)
    ) {
        Text(
            text = "Aura Music",
            color = Color.White.copy(alpha = 0.85f),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.align(Alignment.TopEnd)
        )

        Text(
            text = title,
            color = Color.White,
            fontSize = 28.sp,
            lineHeight = 30.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.CenterStart)
        )

        Text(
            text = artists,
            color = Color.White.copy(alpha = 0.85f),
            fontSize = 11.5.sp,
            lineHeight = 14.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.BottomStart)
        )
    }
}

@Composable
fun BigHeroArtworkCard(
    badge: String,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "hero_scale"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(340.dp)
            .scale(scale)
            .clip(RoundedCornerShape(26.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    ) {
        EmptyArtworkPlaceholder(
            modifier = Modifier.fillMaxSize(),
            cornerRadius = 26.dp,
            iconSize = 84.dp
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.25f),
                            Color.Black.copy(alpha = 0.82f)
                        )
                    )
                )
        )

        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = badge,
                    color = AppleMusicTokens.AccentPink,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = title,
                    color = AppleMusicTokens.TextPrimary,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    color = AppleMusicTokens.TextSecondary,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Box(
                modifier = Modifier
                    .size(46.dp)
                    .liquidGlass(shape = CircleShape, darkTint = false, elevation = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Play",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}

@Composable
fun BigSquareArtworkCard(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    artworkUrl: String? = null,
    gradientColors: List<Color>? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "big_card_scale"
    )

    Column(
        modifier = modifier
            .width(168.dp)
            .scale(scale)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    ) {
        if (!artworkUrl.isNullOrBlank()) {
            EmptyArtworkPlaceholder(
                modifier = Modifier.size(168.dp),
                artworkUrl = artworkUrl,
                cornerRadius = 12.dp,
                iconSize = 50.dp
            )
        } else if (gradientColors != null) {
            Box(
                modifier = Modifier
                    .size(168.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.linearGradient(gradientColors))
                    .border(0.8.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(12.dp))
            ) {
                Text(
                    text = "Aura Music",
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                )
            }
        } else {
            EmptyArtworkPlaceholder(
                modifier = Modifier.size(168.dp),
                cornerRadius = 12.dp,
                iconSize = 50.dp
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = title,
            color = AppleMusicTokens.TextPrimary,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            color = AppleMusicTokens.TextSecondary,
            fontSize = 12.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
