// Adapted from Levyra DeepSound, skins/apple-music-style (GPL-3.0).
package com.aman.auramusic.ui.themes.applemusic

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.aman.auramusic.online.model.OnlinePlaylist
import com.aman.auramusic.online.model.OnlineSong

@Composable
internal fun AppleShelfScreen(
    title: String, padding: PaddingValues, songs: List<OnlineSong>, currentId: String?,
    artists: List<Pair<String, String?>>, playlists: List<OnlinePlaylist>, back: () -> Unit,
    play: (OnlineSong) -> Unit, more: (OnlineSong) -> Unit, artist: (String) -> Unit,
    playlist: (OnlinePlaylist) -> Unit
) {
    val state = rememberLazyGridState()
    val collapsed by remember { derivedStateOf { state.firstVisibleItemIndex > 0 } }
    val cards = when (title) {
        "Artists You Love" -> artists.mapIndexed { i, (name, image) ->
            AppleMusicCardModel("artist" + i, name, "", image.orEmpty(), circular = true) { artist(name) }
        }
        "Updated Playlists", "Trending Community Playlists" -> playlists.mapIndexed { i, item ->
            AppleMusicCardModel("playlist" + i, item.title, item.subtitle, item.artworkUrl) { playlist(item) }
        }
        "New Albums" -> playlists.map { entry ->
            AppleMusicCardModel(entry.id, entry.title, entry.subtitle, entry.artworkUrl) { playlist(entry) }
        }
        "Music Videos" -> songs.mapIndexed { i, song ->
            AppleMusicCardModel("video" + i, song.title, song.artist, song.artworkUrl) { play(song) }
        }
        else -> null
    }
    Box(Modifier.fillMaxSize().background(AppleMusicDesign.background)) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(if (cards == null) 1 else 2), state = state,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = AppleMusicDesign.gutter, end = AppleMusicDesign.gutter,
                top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 52.dp,
                bottom = padding.calculateBottomPadding() + 24.dp),
            horizontalArrangement = Arrangement.spacedBy(AppleMusicDesign.itemGap),
            verticalArrangement = Arrangement.spacedBy(if (cards == null) 0.dp else 20.dp)
        ) {
            item(key = "title", span = { GridItemSpan(maxLineSpan) }) {
                Text(title, style = MaterialTheme.typography.headlineLarge, color = AppleMusicDesign.label,
                    modifier = Modifier.padding(bottom = 12.dp))
            }
            if (cards != null) items(cards, key = { it.key }) { AppleMusicSquareCard(it) }
            else itemsIndexed(songs) { index, song ->
                AppleMusicSongRow(song, song.id == currentId, index < songs.lastIndex,
                    { play(song) }, { more(song) })
            }
        }
        AppleMusicNavigationBar(title, collapsed, back)
    }
}
