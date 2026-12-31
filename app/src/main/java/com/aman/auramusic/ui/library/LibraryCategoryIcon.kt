package com.aman.auramusic.ui.library

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.ui.graphics.vector.ImageVector

internal val LibraryCategory.icon: ImageVector
    get() = when (this) {
        LibraryCategory.PLAYLISTS -> Icons.AutoMirrored.Rounded.QueueMusic
        LibraryCategory.LOCAL_SONGS -> Icons.Rounded.PhoneAndroid
        LibraryCategory.ARTISTS -> Icons.Rounded.Person
        LibraryCategory.ALBUMS -> Icons.Rounded.Album
        LibraryCategory.SONGS -> Icons.Rounded.MusicNote
        LibraryCategory.DOWNLOADED -> Icons.Rounded.DownloadDone
        LibraryCategory.MOST_PLAYED -> Icons.Rounded.BarChart
        LibraryCategory.HISTORY -> Icons.Rounded.History
    }
