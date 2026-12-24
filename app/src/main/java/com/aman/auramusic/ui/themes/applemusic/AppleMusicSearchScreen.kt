package com.aman.auramusic.ui.themes.applemusic

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aman.auramusic.online.model.OnlinePlaylist
import com.aman.auramusic.online.model.OnlineSong
import com.aman.auramusic.online.network.piped.MoodGenreCategory
import com.aman.auramusic.ui.applemusic.ScrollMinimizeEffect

private val AppleSearchTitleBarHeight = 55.dp
private val AppleSearchFieldHeight = 48.dp
private val AppleSearchFieldPadding = 10.dp
private val AppleSearchActiveTop = 16.dp
private val AppleSearchGridTop = 16.dp
private val AppleSearchGridGap = 8.dp
private val AppleResultArtwork = 56.dp
private val AppleResultInset = 16.dp
private val AppleResultTextGap = 10.dp
private val AppleTabHeight = 48.dp
private val AppleTabPadding = 12.dp
private const val AppleSearchModeMs = 250
private const val AppleTabIndicatorMs = 250

private fun Modifier.appleGutterBleed(gutter: Dp = AppleMusicDesign.gutter): Modifier =
    layout { measurable, constraints ->
        val bleed = gutter.roundToPx()
        val width = constraints.maxWidth + bleed * 2
        val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
        layout(constraints.maxWidth, placeable.height) { placeable.place(-bleed, 0) }
    }

@Composable
fun AppleMusicSearchScreen(
    contentPadding: PaddingValues,
    onAlbumClick: (OnlineSong) -> Unit,
    albumResults: List<OnlinePlaylist> = emptyList(),
    onAlbumCollectionClick: (OnlinePlaylist) -> Unit = {},
    onCategoryClick: (title: String, subtitle: String) -> Unit,
    moodCategories: List<MoodGenreCategory> = emptyList(),
    categoryArtwork: Map<String, String> = emptyMap(),
    onLoadCategoryArtwork: (MoodGenreCategory) -> Unit = {},
    onMoodCategoryClick: (MoodGenreCategory) -> Unit = { onCategoryClick(it.title, "Mood & Genre") },
    searchQuery: String = "",
    onSearchQueryChange: (String) -> Unit = {},
    searchResults: List<OnlineSong> = emptyList(),
    searchFilter: String = "All",
    onSearchFilterChange: (String) -> Unit = {},
    isSearching: Boolean = false,
    liveSongs: List<OnlineSong> = emptyList(),
    currentTrackId: String? = null,
    onOnlineSongClick: (OnlineSong, List<OnlineSong>) -> Unit = { _, _ -> },
    onMoreClick: (String, String) -> Unit = { _, _ -> },
    onArtistClick: (String) -> Unit = {},
    onScrollMinimizeChange: (Boolean) -> Unit = {},
    onProfileClick: () -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) {
            keyboardController?.hide()
            focusManager.clearFocus()
        }
    }
    ScrollMinimizeEffect(listState = listState, onScrollMinimizeChange = onScrollMinimizeChange)

    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val active = focused || searchQuery.isNotEmpty()

    val titleHeight by animateDpAsState(
        targetValue = if (active) AppleSearchActiveTop else AppleSearchTitleBarHeight + 1.dp,
        animationSpec = tween(AppleSearchModeMs),
        label = "apple-search-title-height"
    )
    val titleAlpha by animateFloatAsState(
        targetValue = if (active) 0f else 1f,
        animationSpec = tween(AppleSearchModeMs),
        label = "apple-search-title-alpha"
    )

    val categories = appleCategories
    val filters = remember { listOf("All", "Songs", "Artists", "Albums") }
    val displayResults = remember(searchResults, searchFilter) {
        when (searchFilter) {
            "Artists" -> searchResults.distinctBy { it.artist.lowercase() }
            "Albums" -> searchResults.filter { it.releaseName().isNotBlank() }.distinctBy { it.album.lowercase() to it.artist.lowercase() }
            else -> searchResults
        }
    }

    val auraTokens = com.aman.auramusic.ui.theme.auratokens.AuraTheme.tokens
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(auraTokens.background)
    ) {
        val gridColumns = maxOf(2, ((maxWidth - 24.dp) / 189.dp).toInt())
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = auraTokens.horizontalGutter),
            contentPadding = PaddingValues(
                top = statusBarTop + 4.dp,
                bottom = contentPadding.calculateBottomPadding()
            )
        ) {
            item(key = "am-search-header") {
                Column(Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(titleHeight)
                            .clipToBounds()
                            .alpha(titleAlpha)
                    ) {
                        Box(Modifier.fillMaxWidth().height(AppleSearchTitleBarHeight)) {
                            Text(
                                text = "Search",
                                color = AppleMusicDesign.label,
                                fontSize = 34.sp,
                                lineHeight = 41.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.6).sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .padding(end = 48.dp)
                                    .semantics { heading() }
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable(onClick = onProfileClick),
                                contentAlignment = Alignment.Center
                            ) {
                                AuraProfileAvatarCircle(
                                    photoUrl = LocalAuraProfilePhoto.current,
                                    contentDescription = "Settings"
                                )
                            }
                        }
                        HorizontalDivider(
                            modifier = Modifier.appleGutterBleed(),
                            thickness = 1.dp,
                            color = AppleMusicDesign.opaqueSeparator
                        )
                    }

                    Row(
                        modifier = Modifier
                            .padding(vertical = AppleSearchFieldPadding)
                            .fillMaxWidth()
                            .height(AppleSearchFieldHeight)
                            .clip(auraTokens.cardShape)
                            .background(auraTokens.elevatedSurface),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (active) {
                            IconButton(
                                onClick = {
                                    onSearchQueryChange("")
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                },
                                modifier = Modifier
                                    .size(AppleSearchFieldHeight)
                                    .focusProperties { canFocus = false }
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back",
                                    tint = AppleMusicDesign.accent
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = if (active) 4.dp else 16.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = "Artists, Songs, Lyrics & More",
                                    color = AppleMusicDesign.label.copy(alpha = 0.6f),
                                    fontSize = 17.sp,
                                    lineHeight = 22.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = onSearchQueryChange,
                                singleLine = true,
                                interactionSource = interaction,
                                textStyle = TextStyle(
                                    color = AppleMusicDesign.label,
                                    fontSize = 17.sp,
                                    lineHeight = 22.sp
                                ),
                                cursorBrush = SolidColor(AppleMusicDesign.accent),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(
                                    onSearch = {
                                        focusManager.clearFocus()
                                        keyboardController?.hide()
                                    }
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { onSearchQueryChange("") },
                                modifier = Modifier
                                    .size(AppleSearchFieldHeight)
                                    .focusProperties { canFocus = false }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear",
                                    tint = AppleMusicDesign.mutedText
                                )
                            }
                        }
                    }
                }
            }

            if (searchQuery.isBlank()) {
                if (moodCategories.isNotEmpty()) {
                    itemsIndexed(
                        items = moodCategories.chunked(gridColumns),
                        key = { index, row -> "am-mood-cat-$index-${row.first().cacheKey}" }
                    ) { index, row ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    top = if (index == 0) AppleSearchGridTop else AppleSearchGridGap
                                ),
                            horizontalArrangement = Arrangement.spacedBy(AppleSearchGridGap)
                        ) {
                            row.forEach { cat ->
                                LaunchedEffect(cat.cacheKey) { onLoadCategoryArtwork(cat) }
                                AppleMusicCategoryTile(
                                    label = cat.title,
                                    artworkUrl = categoryArtwork[cat.cacheKey],
                                    tint = Color(cat.colorArgb),
                                    onClick = { onMoodCategoryClick(cat) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(gridColumns - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                } else {
                    itemsIndexed(
                        items = categories.chunked(gridColumns),
                        key = { index, _ -> "am-search-cat-$index" }
                    ) { index, row ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    top = if (index == 0) AppleSearchGridTop else AppleSearchGridGap
                                ),
                            horizontalArrangement = Arrangement.spacedBy(AppleSearchGridGap)
                        ) {
                            row.forEachIndexed { colIdx, (label, tint) ->
                                val art = liveSongs.getOrNull((index * gridColumns + colIdx) % liveSongs.size.coerceAtLeast(1))?.artworkUrl
                                AppleMusicCategoryTile(
                                    label = label,
                                    artworkUrl = art,
                                    tint = tint,
                                    onClick = { onCategoryClick(label, "Mood & Genre") },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(gridColumns - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            } else {
                item(key = "am-search-tabs") {
                    AppleSearchTabs(
                        filters = filters,
                        selected = searchFilter,
                        onSelect = onSearchFilterChange
                    )
                }

                val showingDirectAlbums = searchFilter == "Albums" && albumResults.isNotEmpty()
                if (isSearching && displayResults.isEmpty() && !showingDirectAlbums) {
                    item(key = "am-search-loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = AppleMusicDesign.accent)
                        }
                    }
                } else if (showingDirectAlbums) {
                    itemsIndexed(
                        items = albumResults,
                        key = { idx, a -> "am_alb_${a.id}_$idx" }
                    ) { _, album ->
                        AppleSearchResultRow(
                            title = album.title,
                            subtitle = album.subtitle.ifBlank { "Album" },
                            artworkUrl = album.artworkUrl,
                            circular = false,
                            current = false,
                            onClick = { onAlbumCollectionClick(album) },
                            onMore = null
                        )
                    }
                } else if (displayResults.isEmpty()) {
                    item(key = "am-search-empty") {
                        Text(
                            text = "No results for \"$searchQuery\"",
                            color = AppleMusicDesign.mutedText,
                            fontSize = 15.sp,
                            modifier = Modifier.padding(vertical = 28.dp)
                        )
                    }
                } else {
                    itemsIndexed(
                        items = displayResults,
                        key = { idx, s -> "am_res_${s.id}_$idx" }
                    ) { _, song ->
                        val isArtistRow = searchFilter == "Artists"
                        val isAlbumRow = searchFilter == "Albums"
                        AppleSearchResultRow(
                            title = when {
                                isArtistRow -> song.artist
                                isAlbumRow -> song.album
                                else -> song.title
                            },
                            subtitle = when {
                                isArtistRow -> "Artist"
                                isAlbumRow -> "Album · ${song.artist}"
                                else -> "Song · ${song.artist}"
                            },
                            artworkUrl = song.artworkUrl,
                            circular = isArtistRow,
                            current = !isArtistRow && !isAlbumRow && song.id == currentTrackId,
                            onClick = {
                                when {
                                    isArtistRow -> onArtistClick(song.artist)
                                    isAlbumRow -> onAlbumClick(song)
                                    else -> onOnlineSongClick(song, searchResults)
                                }
                            },
                            onMore = if (isArtistRow || isAlbumRow) null else {
                                { onMoreClick(song.title, song.artist) }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppleSearchTabs(
    filters: List<String>,
    selected: String,
    onSelect: (String) -> Unit
) {
    val bounds = remember { mutableStateMapOf<String, Pair<Dp, Dp>>() }
    val density = LocalDensity.current
    val target = bounds[selected]
    val indicatorStart by animateDpAsState(
        targetValue = target?.first ?: 0.dp,
        animationSpec = tween(AppleTabIndicatorMs),
        label = "apple-tab-start"
    )
    val indicatorWidth by animateDpAsState(
        targetValue = target?.second ?: 0.dp,
        animationSpec = tween(AppleTabIndicatorMs),
        label = "apple-tab-width"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .appleGutterBleed()
            .padding(top = 6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            Row(Modifier.padding(horizontal = AppleMusicDesign.gutter)) {
                filters.forEach { filter ->
                    val active = filter == selected
                    val displayLabel = if (filter == "All") "TOP RESULTS" else filter.uppercase()
                    val color by animateColorAsState(
                        targetValue = if (active) AppleMusicDesign.accent else AppleMusicDesign.mutedText,
                        animationSpec = tween(AppleTabIndicatorMs),
                        label = "apple-tab-color"
                    )
                    Box(
                        modifier = Modifier
                            .height(AppleTabHeight)
                            .semantics { this.selected = active }
                            .onGloballyPositioned { coordinates ->
                                with(density) {
                                    bounds[filter] =
                                        coordinates.positionInParent().x.toDp() + AppleMusicDesign.gutter to
                                            coordinates.size.width.toDp()
                                }
                            }
                            .clickable(role = Role.Tab) { onSelect(filter) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = displayLabel,
                            maxLines = 1,
                            color = color,
                            fontSize = 15.sp,
                            lineHeight = 20.sp,
                            modifier = Modifier.padding(horizontal = AppleTabPadding)
                        )
                    }
                }
            }
            if (target != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .offset(x = indicatorStart)
                        .width(indicatorWidth)
                        .height(2.dp)
                        .background(AppleMusicDesign.accent)
                )
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = AppleMusicDesign.opaqueSeparator)
    }
}

@Composable
private fun AppleSearchResultRow(
    title: String,
    subtitle: String,
    artworkUrl: String?,
    circular: Boolean,
    current: Boolean,
    onClick: () -> Unit,
    onMore: (() -> Unit)?
) {
    val shape = if (circular) CircleShape else AppleMusicDesign.thumbShape
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .appleGutterBleed()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onClick)
                .padding(start = AppleResultInset, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppleMusicArtworkFrame(
                artworkUrl = artworkUrl,
                contentDescription = title,
                shape = shape,
                modifier = Modifier.size(AppleResultArtwork)
            )
            Spacer(Modifier.width(AppleResultTextGap))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = if (current) AppleMusicDesign.accent else AppleMusicDesign.label,
                    fontSize = 17.sp,
                    lineHeight = 22.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    color = AppleMusicDesign.mutedText,
                    fontSize = 15.sp,
                    lineHeight = 20.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (onMore != null) {
                Box(
                    modifier = Modifier
                        .size(width = 44.dp, height = AppleResultArtwork)
                        .clickable(role = Role.Button, onClick = onMore),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "More",
                        tint = AppleMusicDesign.label,
                        modifier = Modifier.size(22.dp)
                    )
                }
            } else {
                Spacer(Modifier.width(44.dp))
            }
        }
        HorizontalDivider(
            modifier = Modifier.padding(start = AppleResultInset),
            thickness = 0.5.dp,
            color = AppleMusicDesign.opaqueSeparator
        )
    }
}
