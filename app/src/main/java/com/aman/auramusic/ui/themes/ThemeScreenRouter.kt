package com.aman.auramusic.ui.themes

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.aman.auramusic.online.model.AuraExploreFeed
import com.aman.auramusic.online.model.AuraHomeFeed
import com.aman.auramusic.online.model.OnlinePlaylist
import com.aman.auramusic.online.model.OnlineSong
import com.aman.auramusic.ui.theme.engine.AuraNavStyle
import com.aman.auramusic.ui.theme.engine.NavBarStyle
import com.aman.auramusic.ui.theme.engine.ThemePreset
import com.aman.auramusic.ui.theme.engine.ThemeProvider
import com.aman.auramusic.ui.themes.applemusic.AppleMusicExploreScreen
import com.aman.auramusic.ui.themes.applemusic.AppleMusicHomeScreen
import com.aman.auramusic.ui.themes.applemusic.AppleMusicLibraryScreen
import com.aman.auramusic.ui.themes.applemusic.AppleMusicSearchScreen
import com.aman.auramusic.ui.themes.atelier.AtelierExploreScreen
import com.aman.auramusic.ui.themes.atelier.AtelierHomeScreen
import com.aman.auramusic.ui.themes.atelier.AtelierLibraryScreen
import com.aman.auramusic.ui.themes.atelier.AtelierSearchScreen
import com.aman.auramusic.ui.themes.spotify.SpotifyExploreScreen
import com.aman.auramusic.ui.themes.spotify.SpotifyHomeScreen
import com.aman.auramusic.ui.themes.spotify.SpotifyLibraryScreen
import com.aman.auramusic.ui.themes.spotify.SpotifySearchScreen
import com.aman.auramusic.ui.themes.youtubemusic.YouTubeMusicExploreScreen
import com.aman.auramusic.ui.themes.youtubemusic.YouTubeMusicHomeScreen
import com.aman.auramusic.ui.themes.youtubemusic.YouTubeMusicLibraryScreen
import com.aman.auramusic.ui.themes.youtubemusic.YouTubeMusicSearchScreen

data class ThemeNavBinding(
    val navBarStyle: NavBarStyle,
    val auraNavStyle: AuraNavStyle
)

fun defaultNavBindingFor(preset: ThemePreset): ThemeNavBinding = when (preset) {
    ThemePreset.APPLE_MUSIC -> ThemeNavBinding(
        navBarStyle = NavBarStyle.LIQUID_CAPSULE,
        auraNavStyle = AuraNavStyle.LiquidGlass
    )
    ThemePreset.AURA_DEFAULT -> ThemeNavBinding(
        navBarStyle = NavBarStyle.LIQUID_CAPSULE,
        auraNavStyle = AuraNavStyle.LiquidCapsule
    )
    ThemePreset.SPOTIFY -> ThemeNavBinding(
        navBarStyle = NavBarStyle.DOCKED_CLASSIC,
        auraNavStyle = AuraNavStyle.YtMusic
    )
    ThemePreset.YOUTUBE_MUSIC -> ThemeNavBinding(
        navBarStyle = NavBarStyle.DOCKED_CLASSIC,
        auraNavStyle = AuraNavStyle.YtMusic
    )
}

@Composable
fun ThemedHomeScreen(
    contentPadding: PaddingValues,
    releaseAlbums: List<com.aman.auramusic.online.model.OnlinePlaylist> = emptyList(),
    community: List<com.aman.auramusic.online.model.OnlinePlaylist> = emptyList(),
    openCollection: (com.aman.auramusic.online.model.OnlinePlaylist) -> Unit = {},
    onHeroClick: (title: String, subtitle: String) -> Unit,
    onCardClick: (title: String, subtitle: String) -> Unit,
    liveSongs: List<OnlineSong> = emptyList(),
    recentlyPlayedSongs: List<OnlineSong> = emptyList(),
    liveArtists: List<Pair<String, String?>> = emptyList(),
    homeFeed: AuraHomeFeed = AuraHomeFeed(),
    currentTrackId: String? = null,
    nowPlayingArtworkUrl: String? = null,
    moodCategories: List<com.aman.auramusic.online.network.piped.MoodGenreCategory> = emptyList(),
    moodArtwork: Map<String, String> = emptyMap(),
    onLoadMoodArtwork: (com.aman.auramusic.online.network.piped.MoodGenreCategory) -> Unit = {},
    onMoodCategoryClick: ((com.aman.auramusic.online.network.piped.MoodGenreCategory) -> Unit)? = null,
    profilePhotoUrl: String = "",
    homeResetTrigger: Int = 0,
    onLoadMoodSongs: suspend (String) -> List<OnlineSong> = { emptyList() },
    onLoadMoodCategoryPage: suspend (String, String?) -> com.aman.auramusic.online.network.piped.CategoryBrowsePage = { _, _ ->
        com.aman.auramusic.online.network.piped.CategoryBrowsePage("", emptyList())
    },
    dailyCharts: List<com.aman.auramusic.online.network.apple.AppleDailyChart> = emptyList(),
    onOpenChart: (com.aman.auramusic.ui.themes.applemusic.AuraChartRef) -> Unit = {},
    onOnlineSongClick: (OnlineSong, List<OnlineSong>) -> Unit = { _, _ -> },
    onMoreClick: (String, String) -> Unit = { _, _ -> },
    onArtistClick: (String) -> Unit = {},
    onSectionClick: (String) -> Unit = {},
    onScrollMinimizeChange: (Boolean) -> Unit = {},
    onProfileClick: () -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier
) = when (ThemeProvider.tokens.preset) {
    ThemePreset.APPLE_MUSIC -> AppleMusicHomeScreen(
        releaseAlbums = releaseAlbums, community = community, openCollection = openCollection,
        contentPadding = contentPadding,
        onHeroClick = onHeroClick,
        onCardClick = onCardClick,
        liveSongs = liveSongs,
        recentlyPlayedSongs = recentlyPlayedSongs,
        liveArtists = liveArtists,
        homeFeed = homeFeed,
        currentTrackId = currentTrackId,
        nowPlayingArtworkUrl = nowPlayingArtworkUrl,
        moodCategories = moodCategories,
        moodArtwork = moodArtwork,
        onLoadMoodArtwork = onLoadMoodArtwork,
        onMoodCategoryClick = onMoodCategoryClick,
        profilePhotoUrl = profilePhotoUrl,
        homeResetTrigger = homeResetTrigger,
        onLoadMoodSongs = onLoadMoodSongs,
        onLoadMoodCategoryPage = onLoadMoodCategoryPage,
        dailyCharts = dailyCharts,
        onOpenChart = onOpenChart,
        onOnlineSongClick = onOnlineSongClick,
        onMoreClick = onMoreClick,
        onArtistClick = onArtistClick,
        onSectionClick = onSectionClick,
        onScrollMinimizeChange = onScrollMinimizeChange,
        onProfileClick = onProfileClick,
        listState = listState,
        modifier = modifier
    )
    ThemePreset.SPOTIFY -> SpotifyHomeScreen(
        onMoreClick = onMoreClick,
        contentPadding = contentPadding,
        onHeroClick = onHeroClick,
        onCardClick = onCardClick,
        liveSongs = liveSongs,
        recentlyPlayedSongs = recentlyPlayedSongs,
        liveArtists = liveArtists,
        homeFeed = homeFeed,
        onOnlineSongClick = onOnlineSongClick,
        onArtistClick = onArtistClick,
        onSectionClick = onSectionClick,
        onScrollMinimizeChange = onScrollMinimizeChange,
        onProfileClick = onProfileClick,
        listState = listState,
        modifier = modifier
    )
    ThemePreset.YOUTUBE_MUSIC -> YouTubeMusicHomeScreen(
        contentPadding = contentPadding,
        onHeroClick = onHeroClick,
        onCardClick = onCardClick,
        liveSongs = liveSongs,
        recentlyPlayedSongs = recentlyPlayedSongs,
        liveArtists = liveArtists,
        homeFeed = homeFeed,
        onOnlineSongClick = onOnlineSongClick,
        onArtistClick = onArtistClick,
        onSectionClick = onSectionClick,
        onScrollMinimizeChange = onScrollMinimizeChange,
        onProfileClick = onProfileClick,
        listState = listState,
        modifier = modifier
    )
    ThemePreset.AURA_DEFAULT -> AtelierHomeScreen(
        contentPadding = contentPadding,
        onHeroClick = onHeroClick,
        onCardClick = onCardClick,
        liveSongs = liveSongs,
        recentlyPlayedSongs = recentlyPlayedSongs,
        liveArtists = liveArtists,
        homeFeed = homeFeed,
        onOnlineSongClick = onOnlineSongClick,
        onArtistClick = onArtistClick,
        onSectionClick = onSectionClick,
        onScrollMinimizeChange = onScrollMinimizeChange,
        onProfileClick = onProfileClick,
        listState = listState,
        modifier = modifier
    )
}

@Composable
fun ThemedExploreScreen(
    appleHomeFeed: AuraHomeFeed = AuraHomeFeed(),
    appleHomeHistory: List<OnlineSong> = emptyList(),
    contentPadding: PaddingValues,
    onSongClick: (title: String, artist: String) -> Unit,
    onPlaylistClick: (title: String, subtitle: String) -> Unit,
    liveSongs: List<OnlineSong> = emptyList(),
    featuredSongs: List<OnlineSong> = emptyList(),
    latestReleaseSongs: List<OnlineSong> = emptyList(),
    musicVideoSongs: List<OnlineSong> = emptyList(),
    exploreFeed: AuraExploreFeed = AuraExploreFeed(),
    dailyCharts: List<com.aman.auramusic.online.network.apple.AppleDailyChart> = emptyList(),
    cityCharts: List<com.aman.auramusic.online.network.apple.AppleCityChart> = emptyList(),
    onOpenChart: (com.aman.auramusic.ui.themes.applemusic.AuraChartRef) -> Unit = {},
    currentTrackId: String? = null,
    onOnlineSongClick: (OnlineSong, List<OnlineSong>) -> Unit = { _, _ -> },
    onMoreClick: (String, String) -> Unit = { _, _ -> },
    onSectionClick: (String) -> Unit = {},
    onScrollMinimizeChange: (Boolean) -> Unit = {},
    onProfileClick: () -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier
) = when (ThemeProvider.tokens.preset) {
    ThemePreset.APPLE_MUSIC -> AppleMusicExploreScreen(
        homeFeed = appleHomeFeed,
        homeHistory = appleHomeHistory,
        contentPadding = contentPadding,
        onSongClick = onSongClick,
        onPlaylistClick = onPlaylistClick,
        liveSongs = liveSongs,
        featuredSongs = featuredSongs,
        latestReleaseSongs = latestReleaseSongs,
        musicVideoSongs = musicVideoSongs,
        exploreFeed = exploreFeed,
        dailyCharts = dailyCharts,
        cityCharts = cityCharts,
        onOpenChart = onOpenChart,
        currentTrackId = currentTrackId,
        onOnlineSongClick = onOnlineSongClick,
        onMoreClick = onMoreClick,
        onSectionClick = onSectionClick,
        onScrollMinimizeChange = onScrollMinimizeChange,
        onProfileClick = onProfileClick,
        listState = listState,
        modifier = modifier
    )
    ThemePreset.SPOTIFY -> SpotifyExploreScreen(
        contentPadding = contentPadding,
        onSongClick = onSongClick,
        onPlaylistClick = onPlaylistClick,
        liveSongs = liveSongs,
        featuredSongs = featuredSongs,
        latestReleaseSongs = latestReleaseSongs,
        musicVideoSongs = musicVideoSongs,
        exploreFeed = exploreFeed,
        onOnlineSongClick = onOnlineSongClick,
        onMoreClick = onMoreClick,
        onSectionClick = onSectionClick,
        onScrollMinimizeChange = onScrollMinimizeChange,
        onProfileClick = onProfileClick,
        listState = listState,
        modifier = modifier
    )
    ThemePreset.YOUTUBE_MUSIC -> YouTubeMusicExploreScreen(
        contentPadding = contentPadding,
        onSongClick = onSongClick,
        onPlaylistClick = onPlaylistClick,
        liveSongs = liveSongs,
        featuredSongs = featuredSongs,
        latestReleaseSongs = latestReleaseSongs,
        musicVideoSongs = musicVideoSongs,
        exploreFeed = exploreFeed,
        onOnlineSongClick = onOnlineSongClick,
        onMoreClick = onMoreClick,
        onSectionClick = onSectionClick,
        onScrollMinimizeChange = onScrollMinimizeChange,
        onProfileClick = onProfileClick,
        listState = listState,
        modifier = modifier
    )
    ThemePreset.AURA_DEFAULT -> AtelierExploreScreen(
        contentPadding = contentPadding,
        onSongClick = onSongClick,
        onPlaylistClick = onPlaylistClick,
        liveSongs = liveSongs,
        featuredSongs = featuredSongs,
        latestReleaseSongs = latestReleaseSongs,
        musicVideoSongs = musicVideoSongs,
        exploreFeed = exploreFeed,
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
fun ThemedLibraryScreen(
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
    onProfileClick: () -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier
) = when (ThemeProvider.tokens.preset) {
    ThemePreset.APPLE_MUSIC -> AppleMusicLibraryScreen(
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
    ThemePreset.SPOTIFY -> SpotifyLibraryScreen(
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
    ThemePreset.YOUTUBE_MUSIC -> YouTubeMusicLibraryScreen(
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
    ThemePreset.AURA_DEFAULT -> AtelierLibraryScreen(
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
fun ThemedSearchScreen(
    onAlbumClick: (OnlineSong) -> Unit = {},
    albumResults: List<OnlinePlaylist> = emptyList(),
    onAlbumCollectionClick: (OnlinePlaylist) -> Unit = {},
    contentPadding: PaddingValues,
    onCategoryClick: (title: String, subtitle: String) -> Unit,
    moodCategories: List<com.aman.auramusic.online.network.piped.MoodGenreCategory> = emptyList(),
    categoryArtwork: Map<String, String> = emptyMap(),
    onLoadCategoryArtwork: (com.aman.auramusic.online.network.piped.MoodGenreCategory) -> Unit = {},
    onMoodCategoryClick: (com.aman.auramusic.online.network.piped.MoodGenreCategory) -> Unit = { onCategoryClick(it.title, "Mood & Genre") },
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
) = when (ThemeProvider.tokens.preset) {
    ThemePreset.APPLE_MUSIC -> AppleMusicSearchScreen(
        onAlbumClick = onAlbumClick,
        albumResults = albumResults,
        onAlbumCollectionClick = onAlbumCollectionClick,
        contentPadding = contentPadding,
        onCategoryClick = onCategoryClick,
        moodCategories = moodCategories,
        categoryArtwork = categoryArtwork,
        onLoadCategoryArtwork = onLoadCategoryArtwork,
        onMoodCategoryClick = onMoodCategoryClick,
        searchQuery = searchQuery,
        onSearchQueryChange = onSearchQueryChange,
        searchResults = searchResults,
        searchFilter = searchFilter,
        onSearchFilterChange = onSearchFilterChange,
        isSearching = isSearching,
        liveSongs = liveSongs,
        currentTrackId = currentTrackId,
        onOnlineSongClick = onOnlineSongClick,
        onMoreClick = onMoreClick,
        onArtistClick = onArtistClick,
        onScrollMinimizeChange = onScrollMinimizeChange,
        onProfileClick = onProfileClick,
        listState = listState,
        modifier = modifier
    )
    ThemePreset.SPOTIFY -> SpotifySearchScreen(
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
    ThemePreset.YOUTUBE_MUSIC -> YouTubeMusicSearchScreen(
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
    ThemePreset.AURA_DEFAULT -> AtelierSearchScreen(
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
