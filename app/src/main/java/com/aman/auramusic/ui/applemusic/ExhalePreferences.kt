package com.aman.auramusic.ui.applemusic

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.aman.auramusic.data.model.ThemeMode
import com.aman.auramusic.online.model.OnlineSong
import com.aman.auramusic.ui.theme.engine.ThemeProvider
import com.aman.auramusic.ui.theme.engine.ThemeTokens

@Composable
internal fun AppearancePreview(mode: ThemeMode, change: (ThemeMode) -> Unit, colors: ThemeTokens) {
    Row(Modifier.fillMaxWidth().background(colors.cardBackground, RoundedCornerShape(22.dp)).padding(12.dp)) {
        ThemeMode.entries.forEach { choice ->
            val selected = mode == choice
            val dark = choice == ThemeMode.DARK || (choice == ThemeMode.SYSTEM && isSystemInDarkTheme())
            val ink = if (dark) Color.White else Color.Black
            Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable { change(choice) }.padding(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Column(Modifier.width(74.dp).height(112.dp).clip(RoundedCornerShape(14.dp))
                    .background(if (dark) Color(0xff17171a) else Color(0xfffafafa))
                    .border(if (selected) 2.dp else 1.dp, if (selected) colors.accent else colors.divider, RoundedCornerShape(14.dp))
                    .padding(8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(Modifier.align(Alignment.CenterHorizontally).size(20.dp, 4.dp).background(ink, RoundedCornerShape(4.dp)))
                    Box(Modifier.fillMaxWidth().height(48.dp).background(Brush.linearGradient(listOf(colors.accent, Color(0xff63399c))), RoundedCornerShape(7.dp)))
                    repeat(2) { Box(Modifier.fillMaxWidth(if (it == 0) .9f else .6f).height(4.dp).background(ink.copy(alpha = .45f))) }
                    Box(Modifier.fillMaxWidth().height(9.dp).background(ink.copy(alpha = .14f), RoundedCornerShape(6.dp)))
                }
                Text(choice.name.lowercase().replaceFirstChar { it.uppercase() }, color = colors.primaryText, fontSize = 14.sp)
                Icon(if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null,
                    Modifier.size(21.dp), tint = if (selected) colors.accent else colors.secondaryText)
            }
        }
    }
}

@Composable
internal fun LyricSettingsPreview(size: String, blur: Boolean, colors: ThemeTokens) {
    val font = when (size.lowercase()) { "small" -> 24; "large" -> 38; else -> 34 }
    Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(colors.accent, Color(0xff32234e))),
        RoundedCornerShape(22.dp)).padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf("Lights fade", "We sing along", "Into the night").forEachIndexed { i, line ->
            Text(line, Modifier.blur(if (blur && i != 1) 1.dp else 0.dp),
                color = Color.White.copy(alpha = if (i == 1) 1f else .64f),
                fontWeight = FontWeight.ExtraBold, fontSize = font.sp, lineHeight = (font + 7).sp)
        }
    }
}

@Composable
internal fun LocalMusicPage(tab: AppleMusicTab, songs: List<OnlineSong>, currentId: String?, padding: PaddingValues,
    settings: () -> Unit, reload: () -> Unit, play: (OnlineSong, List<OnlineSong>) -> Unit) {
    val colors = ThemeProvider.tokens
    var query by rememberSaveable(tab) { mutableStateOf("") }
    var album by rememberSaveable(tab) { mutableStateOf<String?>(null) }
    val albums = tab == AppleMusicTab.NEW
    androidx.activity.compose.BackHandler(album != null) { album = null }
    val rows = remember(songs, query, album, tab) {
        when {
            album != null -> songs.filter { it.album == album }
            albums -> songs.distinctBy { it.album }.sortedBy { it.album.lowercase() }
            tab == AppleMusicTab.SEARCH -> songs.filter { it.title.contains(query, true) || it.artist.contains(query, true) || it.album.contains(query, true) }
            tab == AppleMusicTab.LIBRARY -> songs.sortedBy { it.title.lowercase() }
            else -> songs
        }
    }
    val title = album?.ifBlank { "Unknown album" } ?: when (tab) {
        AppleMusicTab.HOME -> "On this device"
        AppleMusicTab.NEW -> "Albums"
        AppleMusicTab.LIBRARY -> "Songs"
        AppleMusicTab.SEARCH -> "Search"
    }
    Column(Modifier.fillMaxSize().background(colors.background).statusBarsPadding().padding(horizontal = 18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (album != null) IconButton({ album = null }) { Icon(Icons.Rounded.ArrowBack, "Albums", tint = colors.primaryText) }
            Text(title, Modifier.weight(1f), color = colors.primaryText, fontWeight = FontWeight.Bold,
                fontSize = 27.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            IconButton(reload) { Icon(Icons.Rounded.Refresh, "Refresh music", tint = colors.accent) }
            IconButton(settings) { Icon(Icons.Rounded.Settings, "Settings", tint = colors.accent) }
        }
        if (tab == AppleMusicTab.SEARCH) OutlinedTextField(query, { query = it },
            Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("Songs, artists or albums") },
            shape = RoundedCornerShape(18.dp), textStyle = androidx.compose.ui.text.TextStyle(color = colors.primaryText))
        Text("Local only · " + rows.size + when {
            albums && album == null -> if (rows.size == 1) " album" else " albums"
            rows.size == 1 -> " song"
            else -> " songs"
        },
            Modifier.padding(vertical = 12.dp), color = colors.secondaryText)
        if (songs.isEmpty()) TextButton(reload) { Text("Check music access and scan again", color = colors.accent) }
        else if (rows.isEmpty()) Text("No matching songs", color = colors.secondaryText)
        key(tab, album, query) {
            LazyColumn(contentPadding = PaddingValues(bottom = padding.calculateBottomPadding() + 32.dp)) {
                items(rows) { song ->
                    val folder = albums && album == null
                    Row(Modifier.fillMaxWidth().clickable { if (folder) album = song.album else play(song, rows) }
                        .padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        EmptyArtworkPlaceholder(Modifier.size(52.dp), song.artworkUrl, 9.dp)
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(if (folder) song.album.ifBlank { "Unknown album" } else song.title,
                                maxLines = 1, overflow = TextOverflow.Ellipsis, color = if (!folder && currentId == song.id) colors.accent else colors.primaryText)
                            Text(song.artist, color = colors.secondaryText, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.sp)
                        }
                        if (folder) Icon(Icons.Rounded.ChevronRight, null, tint = colors.secondaryText)
                    }
                    HorizontalDivider(color = colors.divider)
                }
            }
        }
    }
}
