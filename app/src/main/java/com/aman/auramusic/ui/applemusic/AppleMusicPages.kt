package com.aman.auramusic.ui.applemusic

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlin.math.abs
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import com.aman.auramusic.online.model.OnlineSong
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class AppleMusicTab(
    val label: String,
    val icon: ImageVector
) {
    HOME("Home", Icons.Rounded.Home),
    NEW("New", Icons.Rounded.AutoAwesome),
    LIBRARY("Library", Icons.Rounded.LibraryMusic),
    SEARCH("Search", Icons.Rounded.Search);

    fun labelFor(preset: com.aman.auramusic.ui.theme.engine.ThemePreset): String = when (this) {
        NEW -> when (preset) {
            com.aman.auramusic.ui.theme.engine.ThemePreset.YOUTUBE_MUSIC -> "Explore"
            com.aman.auramusic.ui.theme.engine.ThemePreset.SPOTIFY -> "Browse"
            com.aman.auramusic.ui.theme.engine.ThemePreset.AURA_DEFAULT,
            com.aman.auramusic.ui.theme.engine.ThemePreset.APPLE_MUSIC -> "New"
        }
        else -> label
    }
}

/**
 * Reusable iOS 26 Liquid Glass floating pill bottom navigation bar (Home, New & Library).
 */
@Composable
fun AppleMusicBottomBar(
    selectedTab: AppleMusicTab,
    isMinimized: Boolean,
    onSelectTab: (AppleMusicTab) -> Unit,
    onExpandFromMinimized: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val pillTabs = remember {
        listOf(AppleMusicTab.HOME, AppleMusicTab.NEW, AppleMusicTab.LIBRARY)
    }

    LiquidGlassSurface(
        modifier = modifier.height(AppleMusicTokens.BottomBarHeight),
        shape = RoundedCornerShape(AppleMusicTokens.CornerRadiusPill),
        darkTint = true,
        elevation = 16.dp
    ) {
        val minimizedTab = if (selectedTab in pillTabs) selectedTab else AppleMusicTab.HOME
        val density = LocalDensity.current
        val haptic = LocalHapticFeedback.current
        var containerWidthPx by remember { mutableFloatStateOf(0f) }
        var isDragging by remember { mutableStateOf(false) }
        var dragXPx by remember { mutableFloatStateOf(0f) }
        var hoverTab by remember { mutableStateOf(if (selectedTab in pillTabs) selectedTab else AppleMusicTab.HOME) }
        var lastSelectedMainTab by remember { mutableStateOf(if (selectedTab in pillTabs) selectedTab else AppleMusicTab.HOME) }

        LaunchedEffect(selectedTab) {
            if (selectedTab in pillTabs) {
                lastSelectedMainTab = selectedTab
                if (!isDragging) hoverTab = selectedTab
            }
        }
        val currentSelectedTab by rememberUpdatedState(selectedTab)
        val currentOnSelectTab by rememberUpdatedState(onSelectTab)

        fun findTabForX(xPx: Float): AppleMusicTab {
            val w = (containerWidthPx / pillTabs.size).coerceAtLeast(1f)
            return pillTabs[(xPx / w).toInt().coerceIn(0, pillTabs.lastIndex)]
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (isMinimized) 0.dp else 5.dp, vertical = if (isMinimized) 0.dp else 4.dp)
                .onGloballyPositioned { containerWidthPx = it.size.width.toFloat() }
                .then(
                    if (!isMinimized) {
                        Modifier.pointerInput(pillTabs) {
                            detectHorizontalDragGestures(
                                onDragStart = { offset ->
                                    isDragging = true
                                    dragXPx = offset.x.coerceIn(0f, containerWidthPx)
                                    val startTab = findTabForX(dragXPx)
                                    hoverTab = startTab
                                    if (startTab != currentSelectedTab) {
                                        currentOnSelectTab(startTab)
                                    }
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                },
                                onHorizontalDrag = { _, dragAmount ->
                                    dragXPx = (dragXPx + dragAmount).coerceIn(0f, containerWidthPx)
                                    val next = findTabForX(dragXPx)
                                    if (next != hoverTab) {
                                        hoverTab = next
                                        if (next != currentSelectedTab) {
                                            currentOnSelectTab(next)
                                        }
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                },
                                onDragEnd = {
                                    isDragging = false
                                    if (hoverTab != currentSelectedTab) {
                                        currentOnSelectTab(hoverTab)
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                },
                                onDragCancel = {
                                    isDragging = false
                                    hoverTab = if (currentSelectedTab in pillTabs) currentSelectedTab else lastSelectedMainTab
                                }
                            )
                        }
                    } else Modifier
                )
        ) {
            val totalWidthDp = maxWidth
            val slotWidth = if (!isMinimized) totalWidthDp / pillTabs.size else totalWidthDp
            val activeTab = if (isDragging) hoverTab else (if (selectedTab in pillTabs) selectedTab else lastSelectedMainTab)
            val activeIndex = pillTabs.indexOf(activeTab).coerceAtLeast(0)
            val isMainActive = !isMinimized && (isDragging || selectedTab in pillTabs)

            val basePillWidth = (slotWidth - 4.dp).coerceAtLeast(36.dp)
            val targetPillWidth = if (isDragging) (basePillWidth + 10.dp) else basePillWidth
            val targetPillLeft = if (isDragging) {
                val dragCenterDp = with(density) { dragXPx.toDp() }
                (dragCenterDp - targetPillWidth / 2).coerceIn(0.dp, (totalWidthDp - targetPillWidth).coerceAtLeast(0.dp))
            } else {
                slotWidth * activeIndex + (slotWidth - targetPillWidth) / 2
            }

            val animatedPillLeft by animateDpAsState(
                targetValue = targetPillLeft,
                animationSpec = if (isDragging) tween(20, easing = LinearEasing) else spring(0.74f, 380f),
                label = "ios27_goo_pill_left"
            )
            val travelDistanceDp = abs((targetPillLeft - animatedPillLeft).value)
            val stretchAmountDp = if (!isDragging) (travelDistanceDp * 0.14f).coerceAtMost(14f).dp else 0.dp
            val animatedPillWidth by animateDpAsState(
                targetValue = targetPillWidth + stretchAmountDp,
                animationSpec = if (isDragging) tween(35) else spring(0.80f, 360f),
                label = "ios27_goo_pill_width"
            )
            val clampedLeft = (animatedPillLeft - stretchAmountDp / 2).coerceIn(0.dp, (totalWidthDp - animatedPillWidth).coerceAtLeast(0.dp))
            val pillAlpha by animateFloatAsState(if (isMainActive) 1f else 0f, tween(200), label = "ios27_goo_alpha")
            val pillScale by animateFloatAsState(
                targetValue = if (isMainActive) (if (isDragging) 1.05f else 1f) else 0.88f,
                animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow),
                label = "ios27_goo_scale"
            )

            if (!isMinimized && pillAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .offset(x = clampedLeft)
                        .width(animatedPillWidth)
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = pillScale
                            scaleY = pillScale
                            alpha = pillAlpha
                        }
                        .clip(RoundedCornerShape(26.dp))
                        .background(
                            androidx.compose.ui.graphics.Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.24f),
                                    Color.White.copy(alpha = 0.11f)
                                )
                            )
                        )
                        .border(
                            width = 0.75.dp,
                            color = Color.White.copy(alpha = 0.30f),
                            shape = RoundedCornerShape(26.dp)
                        )
                )
            }

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                pillTabs.forEach { tab ->
                    val isSelected = tab == activeTab && (isDragging || selectedTab in pillTabs)
                    if (!isMinimized || tab == minimizedTab) {
                        val contentColor by animateColorAsState(
                            targetValue = if (isSelected) AppleMusicTokens.AccentPink else AppleMusicTokens.TextSecondary,
                            label = "tab_color"
                        )
                        val interactionSource = remember { MutableInteractionSource() }

                        Box(
                            modifier = Modifier
                                .then(if (isMinimized) Modifier.fillMaxSize() else Modifier.weight(1f).fillMaxSize())
                                .clip(RoundedCornerShape(26.dp))
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = null,
                                    onClick = {
                                        if (isMinimized) {
                                            onExpandFromMinimized()
                                        } else {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSelectTab(tab)
                                        }
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tab.label,
                                    tint = contentColor,
                                    modifier = Modifier.size(22.dp)
                                )
                                if (!isMinimized) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = tab.label,
                                        color = contentColor,
                                        fontSize = 11.sp,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * iOS 26-27 circular Liquid Glass Search button sitting beside the pill bottom bar.
 */
@Composable
fun AppleMusicSearchCircleButton(
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.90f else 1f,
        animationSpec = spring(
            dampingRatio = 0.70f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "search_circle_scale"
    )
    val iconTint by animateColorAsState(
        targetValue = if (isSelected) AppleMusicTokens.AccentPink else AppleMusicTokens.TextPrimary,
        label = "search_circle_tint"
    )

    LiquidGlassSurface(
        modifier = modifier
            .size(AppleMusicTokens.BottomBarHeight)
            .scale(scale)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        shape = CircleShape,
        darkTint = true,
        elevation = 16.dp
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = "Search",
                tint = iconTint,
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

/**
 * Full-width docked bottom navigation bar for YouTube Music, Spotify, and Classic Docked mode.
 */
@Composable
fun DockedSkinBottomBar(
    selectedTab: AppleMusicTab,
    onSelectTab: (AppleMusicTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val allTabs = remember {
        listOf(
            AppleMusicTab.HOME,
            AppleMusicTab.NEW,
            AppleMusicTab.LIBRARY,
            AppleMusicTab.SEARCH
        )
    }
    val auraTokens = com.aman.auramusic.ui.theme.auratokens.AuraTheme.tokens
    val isAppleCapsule = auraTokens.preset == com.aman.auramusic.ui.theme.auratokens.AuraThemePreset.APPLE_MUSIC
    val isSpotify = auraTokens.preset == com.aman.auramusic.ui.theme.auratokens.AuraThemePreset.SPOTIFY
    val isYtm = auraTokens.preset == com.aman.auramusic.ui.theme.auratokens.AuraThemePreset.YOUTUBE_MUSIC
    val barColor = if (isAppleCapsule) auraTokens.elevatedSurface else auraTokens.background
    val activeColor = auraTokens.activeTabAccent
    val inactiveColor = auraTokens.inactiveIconTint
    val haptic = LocalHapticFeedback.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isAppleCapsule) {
                    Modifier
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .clip(auraTokens.capsuleShape)
                        .background(barColor)
                        .border(auraTokens.cardBorderWidth, auraTokens.cardBorder, auraTokens.capsuleShape)
                } else {
                    Modifier
                        .background(barColor)
                        .navigationBarsPadding()
                }
            )
    ) {
        if (isYtm) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(auraTokens.divider)
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            allTabs.forEach { tab ->
                val isSelected = tab == selectedTab
                val contentColor by animateColorAsState(
                    targetValue = if (isSelected) activeColor else inactiveColor,
                    label = "docked_tab_color"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectTab(tab)
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isYtm && isSelected) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .width(28.dp)
                                .height(2.5.dp)
                                .clip(RoundedCornerShape(bottomStart = 2.dp, bottomEnd = 2.dp))
                                .background(auraTokens.activeTabAccent)
                        )
                    } else if (!isSpotify && !isYtm && isSelected) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .width(24.dp)
                                .height(2.5.dp)
                                .clip(RoundedCornerShape(bottomStart = 2.dp, bottomEnd = 2.dp))
                                .background(activeColor)
                        )
                    }
                    val labelPreset = com.aman.auramusic.ui.theme.engine.ThemeProvider.tokens.preset
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.labelFor(labelPreset),
                            tint = contentColor,
                            modifier = Modifier.size(23.dp)
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = tab.labelFor(labelPreset),
                            color = contentColor,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

/**
 * Reusable tab page scaffold with empty playlists and empty songs for UI-first phase.
 */
@Composable
fun ReusableBlankTabPage(
    title: String,
    sectionTitle: String,
    contentPadding: PaddingValues,
    onSongClick: (title: String, artist: String) -> Unit,
    onPlaylistClick: (title: String, subtitle: String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
    onProfileClick: () -> Unit = {}
) {
    val emptyPlaylists = remember(title) {
        List(5) { index -> "Empty Playlist ${index + 1}" to "$title Mix" }
    }
    val emptySongs = remember(title) {
        List(8) { index -> "Empty Track ${index + 1}" to "Artist ${index + 1}" }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 12.dp,
            bottom = contentPadding.calculateBottomPadding()
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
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

        item {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = sectionTitle,
                color = AppleMusicTokens.TextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
        }

        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(emptyPlaylists) { (playlistTitle, subtitle) ->
                    EmptyPlaylistCard(
                        title = playlistTitle,
                        subtitle = subtitle,
                        onClick = { onPlaylistClick(playlistTitle, subtitle) }
                    )
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Songs",
                color = AppleMusicTokens.TextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
        }

        items(emptySongs) { (songTitle, artist) ->
            EmptySongRow(
                title = songTitle,
                artist = artist,
                onClick = { onSongClick(songTitle, artist) }
            )
        }
    }
}

/**
 * Reusable Playlist Opening Page with Liquid Glass header, Play/Shuffle pills, and track list.
 */
@Composable
fun PlaylistDetailPage(
    title: String,
    subtitle: String,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onSongClick: (title: String, artist: String) -> Unit,
    liveSongs: List<OnlineSong> = emptyList(),
    liveAlbums: List<com.aman.auramusic.online.model.OnlinePlaylist> = emptyList(),
    isLoading: Boolean = false,
    isLibraryFolder: Boolean = false,
    isSavedInLibrary: Boolean = false,
    onToggleSaveInLibrary: (() -> Unit)? = null,
    onOnlineSongClick: (OnlineSong, List<OnlineSong>) -> Unit = { _, _ -> },
    onMoreClick: (String, String) -> Unit = { _, _ -> },
    onArtistClick: ((String) -> Unit)? = null,
    onDownloadAll: ((List<OnlineSong>) -> Unit)? = null,
    matchingProgress: Float? = null,
    modifier: Modifier = Modifier
) {
    val fallbackTracks = remember(title) {
        List(8) { index -> "$title Track ${index + 1}" to "Artist ${index + 1}" }
    }
    val heroArtwork = liveSongs.firstOrNull { it.artworkUrl.isNotBlank() }?.artworkUrl
        ?: ArtworkSmartCache.get("playlist:$title")?.takeIf { it.isNotBlank() }
        ?: ArtworkSmartCache.get(title)

    if (com.aman.auramusic.ui.theme.engine.ThemeProvider.tokens.preset == com.aman.auramusic.ui.theme.engine.ThemePreset.SPOTIFY) {
        com.aman.auramusic.ui.themes.spotify.SpotifyCollection(
            title, subtitle, heroArtwork, liveSongs, isLoading, contentPadding, onBack,
            isSavedInLibrary, onToggleSaveInLibrary, onOnlineSongClick, onMoreClick, modifier,
            matchingProgress = matchingProgress
        )
        return
    }
    com.aman.auramusic.ui.themes.applemusic.AppleCollection(
        title, subtitle, heroArtwork, liveSongs, isLoading, contentPadding, onBack,
        isSavedInLibrary, onToggleSaveInLibrary, onOnlineSongClick, onMoreClick, modifier,
        openArtist = onArtistClick,
        onDownloadAll = onDownloadAll,
        matchingProgress = matchingProgress
    )
    return
    @Suppress("UNREACHABLE_CODE")
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(AppleMusicTokens.BackgroundPrimary),
        contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            val playPlaylist: (Boolean) -> Unit = { shuffled ->
                val list = if (shuffled) liveSongs.shuffled() else liveSongs
                if (list.isNotEmpty()) onOnlineSongClick(list.first(), list)
                else onSongClick(fallbackTracks.first().first, fallbackTracks.first().second)
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(410.dp)
            ) {
                SeamlessMirrorHeroBackdrop(
                    artworkUrl = heroArtwork,
                    modifier = Modifier.fillMaxSize(),
                    topPadding = 0.dp,
                    bottomScrimColor = AppleMusicTokens.BackgroundPrimary,
                    bottomScrimAlpha = 0.96f
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            androidx.compose.ui.graphics.Brush.verticalGradient(
                                0.0f to Color.Black.copy(alpha = 0.28f),
                                0.42f to Color.Transparent,
                                0.74f to AppleMusicTokens.BackgroundPrimary.copy(alpha = 0.8f),
                                1.0f to AppleMusicTokens.BackgroundPrimary
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassIconButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        onClick = onBack,
                        size = 40.dp,
                        iconSize = 22.dp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (onToggleSaveInLibrary != null) {
                            GlassIconButton(
                                icon = if (isSavedInLibrary) Icons.Rounded.Check else Icons.Rounded.Add,
                                contentDescription = if (isSavedInLibrary) "In Library" else "Add to Library",
                                onClick = onToggleSaveInLibrary,
                                size = 40.dp,
                                iconSize = 20.dp,
                                tint = if (isSavedInLibrary) AppleMusicTokens.AccentPink else AppleMusicTokens.TextPrimary
                            )
                        }
                        GlassIconButton(
                            icon = Icons.Rounded.MoreHoriz,
                            contentDescription = "More",
                            onClick = { onMoreClick(title, subtitle) },
                            size = 40.dp,
                            iconSize = 20.dp
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalAlignment = if (AppleMusicTokens.usesDockedChrome) Alignment.Start else Alignment.CenterHorizontally
                ) {
                    Text(
                        text = title,
                        color = AppleMusicTokens.TextPrimary,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = subtitle,
                        color = if (AppleMusicTokens.activeSkin == AuraAppSkin.SPOTIFY) AppleMusicTokens.TextSecondary else AppleMusicTokens.AccentPink,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    when (AppleMusicTokens.activeSkin) {
                        AuraAppSkin.SPOTIFY -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (onToggleSaveInLibrary != null) {
                                        GlassIconButton(
                                            icon = if (isSavedInLibrary) Icons.Rounded.Check else Icons.Rounded.Add,
                                            contentDescription = if (isSavedInLibrary) "In Library" else "Add to Library",
                                            onClick = onToggleSaveInLibrary,
                                            size = 40.dp,
                                            iconSize = 22.dp,
                                            tint = if (isSavedInLibrary) AppleMusicTokens.AccentRed else AppleMusicTokens.TextPrimary
                                        )
                                    }
                                    GlassIconButton(
                                        icon = Icons.Rounded.Shuffle,
                                        contentDescription = "Shuffle",
                                        onClick = { playPlaylist(true) },
                                        size = 40.dp,
                                        iconSize = 22.dp,
                                        tint = AppleMusicTokens.AccentRed
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(CircleShape)
                                        .background(AppleMusicTokens.AccentRed)
                                        .clickable { playPlaylist(false) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Play", tint = Color.Black, modifier = Modifier.size(30.dp))
                                }
                            }
                        }
                        AuraAppSkin.YOUTUBE_MUSIC -> {
                            val ytTokens = com.aman.auramusic.ui.theme.engine.ThemeProvider.tokens
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp)
                                        .clip(RoundedCornerShape(21.dp))
                                        .background(ytTokens.buttonBackground)
                                        .clickable { playPlaylist(false) },
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Play", tint = ytTokens.buttonContent, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Play", color = ytTokens.buttonContent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                }
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp)
                                        .clip(RoundedCornerShape(21.dp))
                                        .background(ytTokens.elevatedSurface)
                                        .clickable { playPlaylist(true) },
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Shuffle, contentDescription = "Shuffle", tint = ytTokens.primaryText, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Shuffle", color = ytTokens.primaryText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                        else -> {
                            val appleTokens = com.aman.auramusic.ui.theme.engine.ThemeProvider.tokens
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                GlassIconButton(
                                    icon = Icons.Rounded.Shuffle,
                                    contentDescription = "Shuffle",
                                    onClick = { playPlaylist(true) },
                                    size = 44.dp,
                                    iconSize = 20.dp
                                )
                                Row(
                                    modifier = Modifier
                                        .height(46.dp)
                                        .clip(RoundedCornerShape(23.dp))
                                        .background(appleTokens.buttonBackground)
                                        .clickable { playPlaylist(false) }
                                        .padding(horizontal = 36.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Play", tint = appleTokens.buttonContent, modifier = Modifier.size(22.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Play", color = appleTokens.buttonContent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                }
                                if (onToggleSaveInLibrary != null) {
                                    GlassIconButton(
                                        icon = if (isSavedInLibrary) Icons.Rounded.Check else Icons.Rounded.Add,
                                        contentDescription = if (isSavedInLibrary) "In Library" else "Add to Library",
                                        onClick = onToggleSaveInLibrary,
                                        size = 44.dp,
                                        iconSize = 20.dp,
                                        tint = if (isSavedInLibrary) AppleMusicTokens.AccentPink else AppleMusicTokens.TextPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (isLoading && liveSongs.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = AppleMusicTokens.AccentPink, modifier = Modifier.size(28.dp))
                }
            }
        } else if (liveSongs.isNotEmpty()) {
            items(liveSongs) { song ->
                EmptySongRow(
                    title = song.title,
                    artist = song.artist,
                    artworkUrl = song.artworkUrl,
                    onClick = { onOnlineSongClick(song, liveSongs) },
                    onMoreClick = { onMoreClick(song.title, song.artist) },
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }
        } else if (isLibraryFolder) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No songs added yet",
                        color = AppleMusicTokens.TextTertiary,
                        fontSize = 15.sp
                    )
                }
            }
        } else {
            items(fallbackTracks) { (songTitle, artist) ->
                EmptySongRow(
                    title = songTitle,
                    artist = artist,
                    onClick = { onSongClick(songTitle, artist) },
                    onMoreClick = { onMoreClick(songTitle, artist) },
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }
        }
    }
}

/**
 * iOS 26-27 Apple Music Artist Page with full-bleed portrait, centered title,
 * (i) / Play / Star controls, Latest Release, Top Songs, and Albums.
 */
@Composable
fun ArtistDetailPage(
    artistName: String,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onSongClick: (title: String, artist: String) -> Unit,
    onPlaylistClick: (title: String, subtitle: String) -> Unit,
    artistPortraitUrl: String? = null,
    animatedArt: Boolean = true,
    currentArtistSong: OnlineSong? = null,
    artistPlaying: Boolean = false,
    toggleArtistPlayback: () -> Unit = {},
    isSavedArtist: Boolean = false,
    onToggleSaveArtist: () -> Unit = {},
    liveSongs: List<OnlineSong> = emptyList(),
    liveAlbums: List<com.aman.auramusic.online.model.OnlinePlaylist> = emptyList(),
    artistBio: com.aman.auramusic.online.network.repository.ArtistBioData? = null,
    artistAudience: String? = null,
    similarArtists: List<com.aman.auramusic.online.network.repository.YouTubeArtist> = emptyList(),
    onArtistClick: (String) -> Unit = {},
    isLoading: Boolean = false,
    onOnlineSongClick: (OnlineSong, List<OnlineSong>) -> Unit = { _, _ -> },
    onMoreClick: (String, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val fallbackSongs = remember(artistName) {
        List(5) { index -> "Top Song ${index + 1}" to artistName }
    }
    val displayAlbums = remember(artistName, liveAlbums, liveSongs) {
        if (liveAlbums.isNotEmpty()) {
            liveAlbums
        } else {
            liveSongs.filter { it.album.isNotBlank() }
                .distinctBy { it.album.lowercase() }
                .map {
                    com.aman.auramusic.online.model.OnlinePlaylist(
                        id = it.id,
                        title = it.album,
                        subtitle = artistName,
                        artworkUrl = it.artworkUrl,
                        source = it.source
                    )
                }
        }
    }
    val heroPortrait = artistPortraitUrl
        ?: liveSongs.firstOrNull()?.artworkUrl
        ?: ArtworkSmartCache.get("artist:$artistName")
        ?: ArtworkSmartCache.get(artistName)
    var showArtistInfo by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
    if (com.aman.auramusic.ui.theme.engine.ThemeProvider.tokens.preset == com.aman.auramusic.ui.theme.engine.ThemePreset.SPOTIFY) {
        com.aman.auramusic.ui.themes.spotify.SpotifyCollection(
            artistName, "Artist", heroPortrait, liveSongs, isLoading, contentPadding, onBack,
            isSavedArtist, onToggleSaveArtist, onOnlineSongClick, onMoreClick, Modifier,
            displayAlbums, onPlaylistClick, info = { showArtistInfo = true }
        )
    } else if (com.aman.auramusic.ui.theme.engine.ThemeProvider.tokens.preset == com.aman.auramusic.ui.theme.engine.ThemePreset.APPLE_MUSIC) {
        com.aman.auramusic.ui.themes.applemusic.AppleCollection(
            artistName, "Artist", heroPortrait, liveSongs, isLoading, contentPadding, onBack,
            isSavedArtist, onToggleSaveArtist, onOnlineSongClick, onMoreClick, Modifier,
            displayAlbums, onPlaylistClick, info = { showArtistInfo = true },
            animatedArt = animatedArt, currentArtistSong = currentArtistSong,
            artistPlaying = artistPlaying, toggleArtistPlayback = toggleArtistPlayback,
            artistBio = artistBio, artistAudience = artistAudience,
            similarArtists = similarArtists, openArtist = onArtistClick
        )
    } else LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AppleMusicTokens.BackgroundPrimary),
        contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Full-bleed iOS 27 Artist Hero Portrait + Controls
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(410.dp)
            ) {
                SeamlessMirrorHeroBackdrop(
                    artworkUrl = heroPortrait,
                    modifier = Modifier.fillMaxSize(),
                    topPadding = 0.dp,
                    bottomScrimColor = AppleMusicTokens.BackgroundPrimary,
                    bottomScrimAlpha = 0.96f
                )

                // Multi-stop smooth fade into dark background
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            androidx.compose.ui.graphics.Brush.verticalGradient(
                                0.0f to Color.Black.copy(alpha = 0.25f),
                                0.45f to Color.Transparent,
                                0.78f to AppleMusicTokens.BackgroundPrimary.copy(alpha = 0.8f),
                                1.0f to AppleMusicTokens.BackgroundPrimary
                            )
                        )
                )

                // Top Floating Glass Bar (< Back | Star & ...)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassIconButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        onClick = onBack,
                        size = 40.dp,
                        iconSize = 22.dp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GlassIconButton(
                            icon = if (isSavedArtist) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            contentDescription = "Favorite Artist",
                            onClick = onToggleSaveArtist,
                            size = 40.dp,
                            iconSize = 20.dp,
                            tint = if (isSavedArtist) AppleMusicTokens.AccentPink else AppleMusicTokens.TextPrimary
                        )
                        GlassIconButton(
                            icon = Icons.Rounded.MoreHoriz,
                            contentDescription = "More",
                            onClick = { onMoreClick(artistName, "Artist") },
                            size = 40.dp,
                            iconSize = 20.dp
                        )
                    }
                }

                // Centered Artist Name + Stats + Theme-Aware Controls
                val artistTokens = com.aman.auramusic.ui.theme.engine.ThemeProvider.tokens
                val artistPreset = artistTokens.preset
                val isAtelierArtist = artistPreset == com.aman.auramusic.ui.theme.engine.ThemePreset.AURA_DEFAULT
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalAlignment = if (artistTokens.usesDockedChrome || isAtelierArtist) Alignment.Start else Alignment.CenterHorizontally
                ) {
                    if (isAtelierArtist) {
                        com.aman.auramusic.ui.applemusic.atelier.AtelierSectionLabel(
                            text = "ATELIER · ARTIST"
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                    }
                    Text(
                        text = artistName,
                        color = artistTokens.primaryText,
                        fontSize = 32.sp,
                        fontWeight = if (isAtelierArtist) FontWeight.Medium else FontWeight.Bold,
                        letterSpacing = (-0.6).sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (liveSongs.isNotEmpty() || displayAlbums.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        val metaParts = buildList {
                            if (liveSongs.isNotEmpty()) add("${liveSongs.size} Tracks")
                            if (displayAlbums.isNotEmpty()) add("${displayAlbums.size} Releases")
                        }.joinToString(" • ")
                        Text(
                            text = if (isAtelierArtist) metaParts.uppercase() else metaParts,
                            color = artistTokens.secondaryText,
                            fontSize = if (isAtelierArtist) 10.5.sp else 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = if (isAtelierArtist) 1.4.sp else 0.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    val playTracks: (Boolean) -> Unit = { shuffled ->
                        val list = if (shuffled) liveSongs.shuffled() else liveSongs
                        if (list.isNotEmpty()) onOnlineSongClick(list.first(), list)
                        else onSongClick(fallbackSongs.first().first, artistName)
                    }
                    when (artistPreset) {
                        com.aman.auramusic.ui.theme.engine.ThemePreset.AURA_DEFAULT -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier
                                        .height(42.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(artistTokens.accent)
                                        .clickable { playTracks(false) }
                                        .padding(horizontal = 20.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "Play",
                                        tint = artistTokens.onAccent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "PLAY",
                                        color = artistTokens.onAccent,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = 1.4.sp
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .height(42.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(artistTokens.elevatedSurface)
                                        .border(1.dp, com.aman.auramusic.ui.applemusic.atelier.AtelierTokens.HairlineStrong, RoundedCornerShape(4.dp))
                                        .clickable { playTracks(true) }
                                        .padding(horizontal = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Shuffle,
                                        contentDescription = "Shuffle",
                                        tint = artistTokens.primaryText,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "SHUFFLE",
                                        color = artistTokens.primaryText,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = 1.2.sp
                                    )
                                }
                                Spacer(modifier = Modifier.weight(1f))
                                GlassIconButton(
                                    icon = Icons.Rounded.Info,
                                    contentDescription = "Artist Info",
                                    onClick = { showArtistInfo = true },
                                    size = 40.dp,
                                    iconSize = 20.dp,
                                    tint = artistTokens.secondaryText
                                )
                            }
                        }
                        com.aman.auramusic.ui.theme.engine.ThemePreset.SPOTIFY -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    GlassIconButton(
                                        icon = Icons.Rounded.Info,
                                        contentDescription = "Artist Info",
                                        onClick = { showArtistInfo = true },
                                        size = 40.dp,
                                        iconSize = 20.dp
                                    )
                                    GlassIconButton(
                                        icon = Icons.Rounded.Shuffle,
                                        contentDescription = "Shuffle Artist",
                                        onClick = { playTracks(true) },
                                        size = 40.dp,
                                        iconSize = 22.dp,
                                        tint = AppleMusicTokens.AccentRed
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(CircleShape)
                                        .background(AppleMusicTokens.AccentRed)
                                        .clickable { playTracks(false) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "Play",
                                        tint = Color.Black,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }
                        }
                        com.aman.auramusic.ui.theme.engine.ThemePreset.YOUTUBE_MUSIC -> {
                            val ytTokens = com.aman.auramusic.ui.theme.engine.ThemeProvider.tokens
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp)
                                        .clip(RoundedCornerShape(21.dp))
                                        .background(ytTokens.buttonBackground)
                                        .clickable { playTracks(false) },
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Play", tint = ytTokens.buttonContent, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Play", color = ytTokens.buttonContent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                }
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp)
                                        .clip(RoundedCornerShape(21.dp))
                                        .background(ytTokens.elevatedSurface)
                                        .clickable { playTracks(true) },
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Shuffle, contentDescription = "Shuffle Artist", tint = ytTokens.primaryText, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Shuffle", color = ytTokens.primaryText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                }
                                GlassIconButton(
                                    icon = Icons.Rounded.Info,
                                    contentDescription = "Artist Info",
                                    onClick = { showArtistInfo = true },
                                    size = 42.dp,
                                    iconSize = 20.dp
                                )
                            }
                        }
                        else -> {
                            val appleTokens = com.aman.auramusic.ui.theme.engine.ThemeProvider.tokens
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(18.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                GlassIconButton(
                                    icon = Icons.Rounded.Info,
                                    contentDescription = "Artist Info",
                                    onClick = { showArtistInfo = true },
                                    size = 44.dp,
                                    iconSize = 20.dp
                                )
                                Box(
                                    modifier = Modifier
                                        .size(58.dp)
                                        .clip(CircleShape)
                                        .background(appleTokens.buttonBackground)
                                        .clickable { playTracks(false) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "Play",
                                        tint = appleTokens.buttonContent,
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                                GlassIconButton(
                                    icon = Icons.Rounded.Shuffle,
                                    contentDescription = "Shuffle Artist",
                                    onClick = { playTracks(true) },
                                    size = 44.dp,
                                    iconSize = 20.dp
                                )
                            }
                        }
                    }
                }
            }
        }

        // Latest Release Compact Card (if live songs exist)
        liveSongs.firstOrNull()?.let { latest ->
            item {
                LiquidGlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .clickable { onOnlineSongClick(latest, liveSongs) },
                    shape = RoundedCornerShape(18.dp),
                    darkTint = true
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        EmptyArtworkPlaceholder(
                            modifier = Modifier.size(64.dp),
                            artworkUrl = latest.artworkUrl,
                            cornerRadius = 12.dp,
                            iconSize = 26.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "LATEST RELEASE",
                                color = AppleMusicTokens.TextTertiary,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp
                            )
                            Text(
                                text = latest.title,
                                color = AppleMusicTokens.TextPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                            Text(
                                text = latest.artist,
                                color = AppleMusicTokens.TextSecondary,
                                fontSize = 13.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        item {
            AppleMusicSectionHeader(
                title = "Top Songs",
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }

        if (isLoading && liveSongs.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = AppleMusicTokens.AccentPink, modifier = Modifier.size(28.dp))
                }
            }
        } else if (liveSongs.isNotEmpty()) {
            items(liveSongs) { song ->
                EmptySongRow(
                    title = song.title,
                    artist = song.artist,
                    artworkUrl = song.artworkUrl,
                    onClick = { onOnlineSongClick(song, liveSongs) },
                    onMoreClick = { onMoreClick(song.title, song.artist) },
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }
        } else {
            items(fallbackSongs) { (songTitle, artist) ->
                EmptySongRow(
                    title = songTitle,
                    artist = artist,
                    onClick = { onSongClick(songTitle, artist) },
                    onMoreClick = { onMoreClick(songTitle, artist) },
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }
        }

        if (displayAlbums.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(6.dp))
                AppleMusicSectionHeader(
                    title = "Albums",
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }

            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(displayAlbums) { album ->
                        BigSquareArtworkCard(
                            title = album.title,
                            subtitle = album.subtitle.ifBlank { artistName },
                            artworkUrl = album.artworkUrl.ifBlank { null },
                            onClick = { onPlaylistClick(album.title, album.subtitle.ifBlank { artistName }) }
                        )
                    }
                }
            }
        }
    }

        // Exhale-style frosted glass Artist Info Dialog
        if (showArtistInfo) {
            com.aman.auramusic.ui.themes.applemusic.ExhaleGlassAboutArtistDialog(
                artistName = artistName,
                portraitUrl = heroPortrait,
                bio = artistBio,
                audience = artistAudience,
                trackCount = liveSongs.size,
                albumCount = displayAlbums.size,
                isLoading = isLoading,
                accent = AppleMusicTokens.AccentPink,
                onDismiss = { showArtistInfo = false }
            )
        }
    }
}

/**
 * Reusable Library Collection Page for saved Albums, Playlists, and Artists.
 */
@Composable
fun LibraryCollectionPage(
    title: String,
    itemsList: List<Pair<String, String>>,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onItemClick: (String, String) -> Unit,
    onRemoveItem: (Pair<String, String>) -> Unit,
    isArtistCollection: Boolean = false,
    onImportLink: ((url: String, customTitle: String) -> Unit)? = null,
    listState: androidx.compose.foundation.lazy.LazyListState = androidx.compose.foundation.lazy.rememberLazyListState(),
    modifier: Modifier = Modifier
) {
    if (com.aman.auramusic.ui.theme.engine.ThemeProvider.tokens.preset == com.aman.auramusic.ui.theme.engine.ThemePreset.SPOTIFY) {
        com.aman.auramusic.ui.themes.spotify.SpotifyFolder(title, itemsList, contentPadding, onBack, onItemClick,
            onRemoveItem, isArtistCollection, onImportLink, listState, modifier)
        return
    }
    val rows = remember(itemsList) { itemsList.chunked(2) }
    var showImportDialog by remember { mutableStateOf(false) }
    var importUrl by remember { mutableStateOf("") }
    var importTitle by remember { mutableStateOf("") }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 12.dp,
            bottom = contentPadding.calculateBottomPadding()
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    onClick = onBack,
                    size = 40.dp,
                    iconSize = 22.dp
                )
                if (onImportLink != null) {
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(20.dp),
                        darkTint = false,
                        elevation = 0.dp,
                        modifier = Modifier.clickable { showImportDialog = !showImportDialog }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = AppleMusicTokens.TextPrimary, modifier = Modifier.size(18.dp))
                            Text("Import Link", color = AppleMusicTokens.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = title,
                color = AppleMusicTokens.TextPrimary,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold
            )
        }

        if (showImportDialog && onImportLink != null) {
            item {
                LiquidGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    darkTint = true,
                    elevation = 0.dp
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Import playlist or album",
                            color = AppleMusicTokens.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        androidx.compose.material3.OutlinedTextField(
                            value = importUrl,
                            onValueChange = { importUrl = it },
                            placeholder = { Text("Spotify, Apple Music, or YouTube link", fontSize = 13.sp) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        androidx.compose.material3.OutlinedTextField(
                            value = importTitle,
                            onValueChange = { importTitle = it },
                            placeholder = { Text("Name (optional)", fontSize = 13.sp) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Cancel",
                                color = AppleMusicTokens.TextSecondary,
                                fontSize = 14.sp,
                                modifier = Modifier
                                    .clickable { showImportDialog = false }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                            LiquidGlassSurface(
                                shape = RoundedCornerShape(16.dp),
                                darkTint = false,
                                elevation = 0.dp,
                                modifier = Modifier.clickable {
                                    if (importUrl.isNotBlank()) {
                                        onImportLink(importUrl.trim(), importTitle.trim())
                                        importUrl = ""
                                        importTitle = ""
                                        showImportDialog = false
                                    }
                                }
                            ) {
                                Text(
                                    text = "Import",
                                    color = AppleMusicTokens.TextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (itemsList.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No $title added yet",
                        color = AppleMusicTokens.TextTertiary,
                        fontSize = 15.sp
                    )
                }
            }
        } else {
            items(rows) { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    pair.forEach { itemPair ->
                        val (itemTitle, itemSub) = itemPair
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onItemClick(itemTitle, itemSub) },
                            horizontalAlignment = if (isArtistCollection) Alignment.CenterHorizontally else Alignment.Start
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                            ) {
                                EmptyArtworkPlaceholder(
                                    modifier = Modifier.fillMaxSize(),
                                    artworkUrl = (if (isArtistCollection) itemSub.takeIf { it.startsWith("http") } else null)
                                        ?: ArtworkSmartCache.get(if (isArtistCollection) "artist:$itemTitle" else "playlist:$itemTitle")
                                        ?: ArtworkSmartCache.get(itemTitle),
                                    cornerRadius = if (isArtistCollection) 100.dp else 12.dp,
                                    iconSize = 48.dp
                                )
                                GlassIconButton(
                                    icon = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Remove",
                                    onClick = { onRemoveItem(itemPair) },
                                    size = 32.dp,
                                    iconSize = 17.dp,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = itemTitle,
                                color = AppleMusicTokens.TextPrimary,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                            if (!isArtistCollection) {
                                Text(
                                    text = itemSub,
                                    color = AppleMusicTokens.TextSecondary,
                                    fontSize = 12.5.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/**
 * Reusable Apple Music "See All" Page opened when tapping any `>` section header.
 */
@Composable
fun SectionSeeAllPage(
    sectionTitle: String,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onItemClick: (title: String, subtitle: String) -> Unit,
    liveSongs: List<OnlineSong> = emptyList(),
    liveArtists: List<Pair<String, String?>> = emptyList(),
    onOnlineSongClick: (OnlineSong, List<OnlineSong>) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val isArtistSection = sectionTitle.contains("Artist", ignoreCase = true)
    val isPlaylistSection = sectionTitle.contains("Playlist", ignoreCase = true) ||
        sectionTitle.contains("Station", ignoreCase = true) ||
        sectionTitle.contains("Mood", ignoreCase = true)
    val displayItems: List<Triple<String, String, String?>> = remember(sectionTitle, liveSongs, liveArtists) {
        when {
            isArtistSection && liveArtists.isNotEmpty() ->
                liveArtists.map { (name, url) -> Triple(name, "Artist", url) }
            isPlaylistSection -> {
                val playlistTitles = when {
                    sectionTitle.contains("Made for You", ignoreCase = true) -> listOf(
                        "Chill Mix", "Favorites Mix", "New Music Mix", "Get Up! Mix",
                        "Focus Flow", "Late Night Vibes", "Acoustic Mornings", "Feel Good Mix",
                        "Deep Cuts", "Weekend Replay"
                    )
                    sectionTitle.contains("Station", ignoreCase = true) -> listOf(
                        "Pop Hits Radio", "Chillwave Radio", "Hip-Hop Beats Radio", "Indie Rock Radio",
                        "Lo-Fi Study Radio", "Workout Energy Radio", "90s Throwback Radio", "R&B Soul Radio",
                        "Electronic Dance Radio", "Acoustic Cafe Radio"
                    )
                    sectionTitle.contains("Updated", ignoreCase = true) -> listOf(
                        "Today's Hits", "New Music Daily", "Viral Hits", "A-List Pop",
                        "Rap Life", "R&B Now", "Alpha", "alt.ctrl",
                        "danceXL", "Pure Throwback"
                    )
                    sectionTitle.contains("Mood", ignoreCase = true) -> listOf(
                        "Chill", "Focus", "Workout", "Party",
                        "Sleep", "Romance", "Feel Good", "Commute",
                        "Sad", "Energize"
                    )
                    else -> listOf(
                        "Essential Pop", "Midnight Drive", "Pure Focus", "Golden Hour",
                        "Sunday Morning", "Gym Motivation", "Indie Essentials", "Classic Rock",
                        "Acoustic Sessions", "Summer Anthems"
                    )
                }
                val subtitleLabel = when {
                    sectionTitle.contains("Station", ignoreCase = true) -> "Station \u2022 YouTube Music"
                    sectionTitle.contains("Mood", ignoreCase = true) -> "Mood & Genre \u2022 YouTube Music"
                    else -> "Playlist \u2022 YouTube Music"
                }
                playlistTitles.mapIndexed { index, name ->
                    val art = liveSongs.getOrNull(index)?.artworkUrl
                    Triple(name, subtitleLabel, art)
                }
            }
            !isArtistSection && liveSongs.isNotEmpty() ->
                liveSongs.map { song -> Triple(song.title, song.artist, song.artworkUrl) }
            else -> List(10) { index ->
                if (isArtistSection) Triple("Artist ${index + 1}", "Artist", null)
                else Triple("$sectionTitle ${index + 1}", "Apple Music", null)
            }
        }
    }
    val rows = remember(displayItems) { displayItems.chunked(2) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 12.dp,
            bottom = contentPadding.calculateBottomPadding()
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    onClick = onBack,
                    size = 40.dp,
                    iconSize = 22.dp
                )
            }
        }

        item {
            Text(
                text = sectionTitle,
                color = AppleMusicTokens.TextPrimary,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.4).sp
            )
        }

        items(rows) { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                pair.forEach { (title, subtitle, artworkUrl) ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                val matchedSong = if (!isArtistSection && !isPlaylistSection) {
                                    liveSongs.firstOrNull { it.title == title && it.artist == subtitle }
                                } else null
                                if (matchedSong != null) {
                                    onOnlineSongClick(matchedSong, liveSongs)
                                } else {
                                    onItemClick(title, subtitle)
                                }
                            },
                        horizontalAlignment = if (isArtistSection) Alignment.CenterHorizontally else Alignment.Start
                    ) {
                        EmptyArtworkPlaceholder(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f),
                            artworkUrl = artworkUrl,
                            cornerRadius = if (isArtistSection) 100.dp else 12.dp,
                            iconSize = 48.dp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = title,
                            color = AppleMusicTokens.TextPrimary,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                        if (!isArtistSection) {
                            Text(
                                text = subtitle,
                                color = AppleMusicTokens.TextSecondary,
                                fontSize = 12.5.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
                if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
fun AppleMusicSettingsPage(
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    dynamicColorsEnabled: Boolean = true,
    squareArtwork: Boolean = false,
    onSquareArtworkChange: (Boolean) -> Unit = {},
    animatedArt: Boolean = true,
    onAnimatedArtChange: (Boolean) -> Unit = {},
    onDynamicColorsChange: (Boolean) -> Unit = {},
    lyricBlurEnabled: Boolean = true,
    onLyricBlurChange: (Boolean) -> Unit = {},
    lyricSize: String = "Medium",
    onLyricSizeChange: (String) -> Unit = {},
    appSkin: AuraAppSkin = AuraAppSkin.AURA,
    onAppSkinChange: (AuraAppSkin) -> Unit = {},
    themeMode: com.aman.auramusic.data.model.ThemeMode = com.aman.auramusic.data.model.ThemeMode.DARK,
    onThemeModeChange: (com.aman.auramusic.data.model.ThemeMode) -> Unit = {},
    navBarStyle: com.aman.auramusic.ui.theme.engine.NavBarStyle = com.aman.auramusic.ui.theme.engine.NavBarStyle.LIQUID_CAPSULE,
    onNavBarStyleChange: (com.aman.auramusic.ui.theme.engine.NavBarStyle) -> Unit = {},
    navStudioSettings: com.aman.auramusic.ui.theme.engine.NavigationStudioSettings = com.aman.auramusic.ui.theme.engine.NavigationStudioSettings(),
    onSelectAuraNavStyle: (com.aman.auramusic.ui.theme.engine.AuraNavStyle) -> Unit = {},
    onOpenNavigationStudio: () -> Unit = {},
    glassLookLevel: Int = com.aman.auramusic.ui.theme.engine.AuraGlassLook.DEFAULT,
    onGlassLookLevelChange: (Int) -> Unit = {},
    glassRefractionEnabled: Boolean = true,
    onGlassRefractionChange: (Boolean) -> Unit = {},
    authState: com.aman.auramusic.auth.AuraAuthState = com.aman.auramusic.auth.AuraAuthState(),
    onContinueWithGoogle: () -> Unit = {},
    onSwitchAccount: () -> Unit = {},
    onSignOut: () -> Unit = {},
    onConnectYouTube: () -> Unit = {},
    onDisconnectYouTube: () -> Unit = {},
    onOpenPartyMode: () -> Unit = {},
    audioQualityBitrate: String = "320 kbps",
    onAudioQualityBitrateChange: (String) -> Unit = {},
    crossfadeEnabled: Boolean = false,
    onCrossfadeChange: (Boolean) -> Unit = {},
    gaplessEnabled: Boolean = true,
    onGaplessChange: (Boolean) -> Unit = {},
    skipSilenceEnabled: Boolean = false,
    onSkipSilenceChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val themeTokens = com.aman.auramusic.ui.theme.engine.ThemeProvider.tokens

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 12.dp,
            bottom = contentPadding.calculateBottomPadding()
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    onClick = onBack,
                    size = 40.dp,
                    iconSize = 22.dp
                )
            }
        }

        item {
            val isAtelierSettings = themeTokens.preset == com.aman.auramusic.ui.theme.engine.ThemePreset.AURA_DEFAULT
            val isSpotifySettings = themeTokens.preset == com.aman.auramusic.ui.theme.engine.ThemePreset.SPOTIFY
            val isYtmSettings = themeTokens.preset == com.aman.auramusic.ui.theme.engine.ThemePreset.YOUTUBE_MUSIC
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (isAtelierSettings) {
                    com.aman.auramusic.ui.applemusic.atelier.AtelierSectionLabel(
                        text = "ATELIER · CONSOLE"
                    )
                }
                Text(
                    text = "Settings",
                    color = themeTokens.primaryText,
                    fontSize = when {
                        isYtmSettings -> 24.sp
                        isSpotifySettings -> 28.sp
                        isAtelierSettings -> 30.sp
                        else -> 34.sp
                    },
                    fontWeight = when {
                        isSpotifySettings -> FontWeight.ExtraBold
                        isAtelierSettings -> FontWeight.Medium
                        else -> FontWeight.Bold
                    },
                    letterSpacing = if (isAtelierSettings) (-0.4).sp else (-0.5).sp
                )
            }
        }

        // Account Profile & Separate YouTube Authorization


        item {
            val isAtelierSettings = themeTokens.preset == com.aman.auramusic.ui.theme.engine.ThemePreset.AURA_DEFAULT
            ThemeSettingsCard(
                tokens = themeTokens,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (isAtelierSettings) {
                            com.aman.auramusic.ui.applemusic.atelier.AtelierSettingsKey(
                                icon = Icons.Rounded.Person,
                                size = 34.dp
                            )
                            com.aman.auramusic.ui.applemusic.atelier.AtelierSectionLabel(text = "Account")
                        } else {
                            Text(
                                text = "Account",
                                color = themeTokens.secondaryText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    if (!authState.isSignedIn) {
                        Text(
                            text = "Sign in with any Google account to personalize Aura Music.",
                            color = themeTokens.secondaryText,
                            fontSize = 13.5.sp
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .clip(RoundedCornerShape(if (isAtelierSettings) 6.dp else 23.dp))
                                .background(themeTokens.buttonBackground)
                                .clickable(enabled = !authState.isLoading) { onContinueWithGoogle() },
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (authState.isLoading) {
                                CircularProgressIndicator(color = themeTokens.buttonContent, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Rounded.Person, contentDescription = null, tint = themeTokens.buttonContent, modifier = Modifier.size(19.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Continue with Google", color = themeTokens.buttonContent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            EmptyArtworkPlaceholder(
                                modifier = Modifier.size(48.dp),
                                artworkUrl = authState.photoUrl.ifBlank { null },
                                cornerRadius = 24.dp,
                                iconSize = 22.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = authState.displayName.ifBlank { "Google User" },
                                    color = AppleMusicTokens.TextPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = authState.email,
                                    color = AppleMusicTokens.TextSecondary,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "Switch",
                                color = AppleMusicTokens.TextSecondary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier
                                    .clickable(enabled = !authState.isLoading) { onSwitchAccount() }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .clip(RoundedCornerShape(if (isAtelierSettings) 6.dp else 23.dp))
                                .background(themeTokens.accentSecondary.copy(alpha = 0.16f))
                                .border(0.8.dp, themeTokens.accentSecondary.copy(alpha = 0.45f), RoundedCornerShape(if (isAtelierSettings) 6.dp else 23.dp))
                                .clickable { onSignOut() },
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Sign Out", color = themeTokens.accentSecondary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(themeTokens.divider))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("YouTube Account", color = AppleMusicTokens.TextPrimary, fontSize = 15.5.sp, fontWeight = FontWeight.Medium)
                            Text(
                                text = if (authState.isYouTubeConnected) "Connected \u2022 Private playlists & likes" else "Optional \u2022 Sync playlists & liked music",
                                color = AppleMusicTokens.TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                        if (authState.isYouTubeConnected) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Sync",
                                    color = themeTokens.accentSecondary,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .clickable { onConnectYouTube() }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                                Text(
                                    text = "Disconnect",
                                    color = themeTokens.secondaryText,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier
                                        .clickable { onDisconnectYouTube() }
                                        .padding(horizontal = 4.dp, vertical = 4.dp)
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(if (isAtelierSettings) 6.dp else 16.dp))
                                    .background(themeTokens.accentSecondary.copy(alpha = 0.14f))
                                    .border(
                                        0.7.dp,
                                        themeTokens.accentSecondary.copy(alpha = 0.35f),
                                        RoundedCornerShape(if (isAtelierSettings) 6.dp else 16.dp)
                                    )
                                    .clickable(enabled = !authState.isLoading) { onConnectYouTube() }
                            ) {
                                Text(
                                    text = "Connect YouTube",
                                    color = themeTokens.accentSecondary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }

                    if (!authState.statusMessage.isNullOrBlank()) {
                        Text(
                            text = authState.statusMessage,
                            color = AppleMusicTokens.TextTertiary,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }



        item {
            ThemeSettingsCard(
                tokens = themeTokens,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Playback",
                        color = themeTokens.secondaryText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val next = when (audioQualityBitrate.replace(" kbps", "").trim()) {
                                    "320" -> "160"
                                    "160" -> "96"
                                    else -> "320"
                                }
                                onAudioQualityBitrateChange(next)
                            }
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Audio Quality", color = AppleMusicTokens.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        Text("${audioQualityBitrate.replace(" kbps", "").trim()} kbps AAC", color = AppleMusicTokens.TextSecondary, fontSize = 14.sp)
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(themeTokens.divider))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onGaplessChange(!gaplessEnabled) }
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Gapless Playback", color = AppleMusicTokens.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        Text(if (gaplessEnabled) "On" else "Off", color = AppleMusicTokens.TextSecondary, fontSize = 14.sp)
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(themeTokens.divider))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSkipSilenceChange(!skipSilenceEnabled) }
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Skip Silence", color = AppleMusicTokens.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        Text(if (skipSilenceEnabled) "On" else "Off", color = AppleMusicTokens.TextSecondary, fontSize = 14.sp)
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(themeTokens.divider))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onCrossfadeChange(!crossfadeEnabled) }
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Crossfade", color = AppleMusicTokens.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        Text(if (crossfadeEnabled) "On" else "Off", color = AppleMusicTokens.TextSecondary, fontSize = 14.sp)
                    }
                }
            }
        }



        item {
            ThemeSettingsCard(
                tokens = themeTokens,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Appearance & Streaming",
                        color = themeTokens.secondaryText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onAnimatedArtChange(!animatedArt) }
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Animated Cover Art", color = AppleMusicTokens.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        Text(if (animatedArt) "On" else "Off", color = AppleMusicTokens.TextSecondary, fontSize = 14.sp)
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(themeTokens.divider))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Theme & Navigation Studio",
                                color = AppleMusicTokens.TextPrimary,
                                fontSize = 16.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${appSkin.displayName} • ${navBarStyle.title}",
                                color = themeTokens.accentSecondary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        ThemeChangerDeck(
                            selectedPreset = com.aman.auramusic.ui.theme.engine.ThemePreset.fromLegacySkin(appSkin),
                            themeMode = themeMode,
                            navBarStyle = navBarStyle,
                            navStudioSettings = navStudioSettings,
                            onSelectPreset = { preset -> onAppSkinChange(preset.legacySkin) },
                            onThemeModeChange = onThemeModeChange,
                            onNavBarStyleChange = onNavBarStyleChange,
                            onSelectAuraNavStyle = onSelectAuraNavStyle,
                            onOpenNavigationStudio = onOpenNavigationStudio,
                            glassLookLevel = glassLookLevel,
                            onGlassLookLevelChange = onGlassLookLevelChange,
                            glassRefractionEnabled = glassRefractionEnabled,
                            onGlassRefractionChange = onGlassRefractionChange
                        )
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(themeTokens.divider))
                    if (themeTokens.preset == com.aman.auramusic.ui.theme.engine.ThemePreset.APPLE_MUSIC) {
                        ArtworkSelector(squareArtwork, onSquareArtworkChange)
                        Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(themeTokens.divider))
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onDynamicColorsChange(!dynamicColorsEnabled) }
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Dynamic Artwork Colors", color = AppleMusicTokens.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        Text(if (dynamicColorsEnabled) "On" else "Off", color = AppleMusicTokens.TextSecondary, fontSize = 14.sp)
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(themeTokens.divider))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onLyricBlurChange(!lyricBlurEnabled) }
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Lyric Blur", color = AppleMusicTokens.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        Text(if (lyricBlurEnabled) "On" else "Off", color = AppleMusicTokens.TextSecondary, fontSize = 14.sp)
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(themeTokens.divider))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val next = when (lyricSize) {
                                    "Small" -> "Medium"
                                    "Medium" -> "Large"
                                    else -> "Small"
                                }
                                onLyricSizeChange(next)
                            }
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Lyric Display Size", color = themeTokens.primaryText, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        Text(lyricSize, color = themeTokens.accentSecondary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(themeTokens.divider))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenPartyMode() }
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Party Mode", color = themeTokens.primaryText, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        Text("Local Wi-Fi & Online \u203A", color = themeTokens.accentSecondary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(themeTokens.divider))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Streaming Source", color = AppleMusicTokens.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        Text("YouTube Music", color = AppleMusicTokens.TextSecondary, fontSize = 14.sp)
                    }
                }
            }
        }



        item {
            ThemeSettingsCard(
                tokens = themeTokens,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "About",
                        color = themeTokens.secondaryText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("App", color = themeTokens.primaryText, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        Text("Aura Music", color = themeTokens.secondaryText, fontSize = 14.sp)
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(themeTokens.divider))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Version", color = themeTokens.primaryText, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        Text(com.aman.auramusic.BuildConfig.VERSION_NAME, color = themeTokens.secondaryText, fontSize = 14.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeSettingsCard(
    tokens: com.aman.auramusic.ui.theme.engine.ThemeTokens,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    when (tokens.preset) {
        com.aman.auramusic.ui.theme.engine.ThemePreset.AURA_DEFAULT -> {
            if (tokens.isDark) {
                Box(
                    modifier = modifier
                        .let { m ->
                            with(com.aman.auramusic.ui.applemusic.atelier.AtelierTokens) {
                                m
                                    .clip(RoundedCornerShape(PanelCorner))
                                    .background(Panel)
                                    .border(0.6.dp, Hairline, RoundedCornerShape(PanelCorner))
                            }
                        }
                ) {
                    content()
                }
            } else {
                val shape = RoundedCornerShape(10.dp)
                Box(
                    modifier = modifier
                        .clip(shape)
                        .background(tokens.cardBackground)
                        .border(0.8.dp, tokens.cardBorder, shape)
                ) {
                    content()
                }
            }
        }
        com.aman.auramusic.ui.theme.engine.ThemePreset.SPOTIFY -> {
            val shape = RoundedCornerShape(12.dp)
            Box(
                modifier = modifier
                    .clip(shape)
                    .background(tokens.cardBackground)
                    .border(0.6.dp, tokens.divider, shape)
            ) {
                content()
            }
        }
        com.aman.auramusic.ui.theme.engine.ThemePreset.YOUTUBE_MUSIC -> {
            val shape = RoundedCornerShape(8.dp)
            Box(
                modifier = modifier
                    .clip(shape)
                    .background(tokens.cardBackground)
                    .border(0.7.dp, tokens.divider, shape)
            ) {
                content()
            }
        }
        com.aman.auramusic.ui.theme.engine.ThemePreset.APPLE_MUSIC -> {
            LiquidGlassSurface(
                modifier = modifier,
                shape = RoundedCornerShape(18.dp)
            ) {
                content()
            }
        }
    }
}
