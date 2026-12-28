package com.aman.auramusic.ui.applemusic

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aman.auramusic.ui.theme.engine.ThemeProvider

@Composable
internal fun PinnedFolderShortcut(path: String, available: Boolean, open: () -> Unit, remove: () -> Unit) {
    val colors = ThemeProvider.tokens
    Row(Modifier.fillMaxWidth().clickable(onClick = open).padding(horizontal = 20.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(Icons.Rounded.Folder, null, tint = colors.accent)
        Column(Modifier.weight(1f)) {
            Text(path.substringAfterLast('/'), color = colors.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(if (available) "Pinned folder" else "Folder unavailable · Tap to rescan", color = colors.secondaryText,
                style = MaterialTheme.typography.bodySmall)
        }
        IconButton(onClick = remove) { Icon(Icons.Rounded.Close, "Unpin folder", tint = colors.secondaryText) }
    }
}
