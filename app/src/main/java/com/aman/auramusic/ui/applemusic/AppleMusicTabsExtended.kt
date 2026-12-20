package com.aman.auramusic.ui.applemusic

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.aman.auramusic.online.model.OnlinePlaylist
import com.aman.auramusic.online.model.OnlineSong
import com.aman.auramusic.ui.applemusic.levyra.LevyraLibraryTab
import com.aman.auramusic.ui.applemusic.levyra.LevyraSearchTab

@Composable
fun AppleMusicNewPage(
    contentPadding: PaddingValues,
    onSongClick: (title: String, artist: String) -> Unit,
    onPlaylistClick: (title: String, subtitle: String) -> Unit,
    liveSongs: List<OnlineSong> = emptyList(),
    featuredSongs: List<OnlineSong> = emptyList(),
    latestReleaseSongs: List<OnlineSong> = emptyList(),
    musicVideoSongs: List<OnlineSong> = emptyList(),
    onOnlineSongClick: (OnlineSong, List<OnlineSong>) -> Unit = { _, _ -> },
    onMoreClick: (String, String) -> Unit = { _, _ -> },
    onSectionClick: (String) -> Unit = {},
    onScrollMinimizeChange: (Boolean) -> Unit = {},
    onProfileClick: () -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier
) {
    LevyraExplorePage(
        contentPadding = contentPadding,
        onSongClick = onSongClick,
        onPlaylistClick = onPlaylistClick,
        liveSongs = liveSongs,
        featuredSongs = featuredSongs,
        latestReleaseSongs = latestReleaseSongs,
        musicVideoSongs = musicVideoSongs,
        onOnlineSongClick = onOnlineSongClick,
        onMoreClick = onMoreClick,
        onSectionClick = onSectionClick,
        onScrollMinimizeChange = onScrollMinimizeChange,
        onProfileClick = onProfileClick,
        listState = listState,
        modifier = modifier
    )
}

@Composable
fun AppleMusicLibraryPage(
    contentPadding: PaddingValues,
    onPlaylistClick: (title: String, subtitle: String) -> Unit,
    onCategoryClick: (String) -> Unit = {},
    likedSongs: List<OnlineSong> = emptyList(),
    onOpenLikedSongs: () -> Unit = {},
    recentlyAddedItems: List<Pair<String, String>> = emptyList(),
    onRemoveRecentlyAdded: (Pair<String, String>) -> Unit = {},
    recommendedItems: List<OnlinePlaylist> = emptyList(),
    onAddRecommended: (OnlinePlaylist) -> Unit = {},
    onImportSmartLink: (url: String, customTitle: String) -> Unit = { _, _ -> },
    onScrollMinimizeChange: (Boolean) -> Unit = {},
    onProfileClick: () -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier
) {
    ScrollMinimizeEffect(listState = listState, onScrollMinimizeChange = onScrollMinimizeChange)
    LevyraLibraryTab(
        contentPadding = contentPadding,
        onPlaylistClick = onPlaylistClick,
        onCategoryClick = onCategoryClick,
        likedSongs = likedSongs,
        onOpenLikedSongs = onOpenLikedSongs,
        recentlyAddedItems = recentlyAddedItems,
        onRemoveRecentlyAdded = onRemoveRecentlyAdded,
        recommendedItems = recommendedItems,
        onAddRecommended = onAddRecommended,
        onImportSmartLink = onImportSmartLink,
        onProfileClick = onProfileClick,
        listState = listState,
        modifier = modifier
    )
}

@Composable
fun AppleMusicSearchPage(
    contentPadding: PaddingValues,
    onCategoryClick: (title: String, subtitle: String) -> Unit,
    searchQuery: String = "",
    onSearchQueryChange: (String) -> Unit = {},
    searchResults: List<OnlineSong> = emptyList(),
    searchFilter: String = "All",
    onSearchFilterChange: (String) -> Unit = {},
    isSearching: Boolean = false,
    liveSongs: List<OnlineSong> = emptyList(),
    onOnlineSongClick: (OnlineSong, List<OnlineSong>) -> Unit = { _, _ -> },
    onMoreClick: (String, String) -> Unit = { _, _ -> },
    onArtistClick: (String) -> Unit = {},
    onScrollMinimizeChange: (Boolean) -> Unit = {},
    onProfileClick: () -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier
) {
    LevyraSearchTab(
        contentPadding = contentPadding,
        onCategoryClick = onCategoryClick,
        searchQuery = searchQuery,
        onSearchQueryChange = onSearchQueryChange,
        searchResults = searchResults,
        searchFilter = searchFilter,
        onSearchFilterChange = onSearchFilterChange,
        isSearching = isSearching,
        liveSongs = liveSongs,
        onOnlineSongClick = onOnlineSongClick,
        onMoreClick = onMoreClick,
        onArtistClick = onArtistClick,
        onScrollMinimizeChange = onScrollMinimizeChange,
        onProfileClick = onProfileClick,
        listState = listState,
        modifier = modifier
    )
}
