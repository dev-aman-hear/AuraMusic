package com.aman.auramusic.ui.applemusic

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.semantics.Role
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aman.auramusic.download.DownloadPriorityOrder
import com.aman.auramusic.download.DownloadStatus
import com.aman.auramusic.download.data.DownloadEntity
import com.aman.auramusic.download.formatDownloadBytes
import com.aman.auramusic.ui.theme.engine.ThemeProvider
import com.aman.auramusic.ui.theme.engine.ThemeTokens

private fun formatBytes(bytes: Long): String = formatDownloadBytes(bytes)

@Composable
fun AuraDownloadsPage(
    downloads: List<DownloadEntity>,
    safDirectoryUri: Uri?,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onPlayDownloaded: (DownloadEntity, List<DownloadEntity>) -> Unit,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onRetry: (String) -> Unit,
    onDelete: (String) -> Unit,
    onClearAll: () -> Unit = {},
    onPauseAll: () -> Unit,
    onResumeAll: () -> Unit,
    onRetryAllFailed: () -> Unit,
    onPickSafDirectory: (Uri?) -> Unit,
    modifier: Modifier = Modifier,
    safDisplayName: String? = null,
    safWritable: Boolean = true,
    priorityOrder: List<String> = emptyList(),
    onMoveToFront: (String) -> Unit = {},
    onMoveUp: (String) -> Unit = {},
    onMoveDown: (String) -> Unit = {},
    onVerifyFiles: () -> Unit = {}
) {
    val tokens = ThemeProvider.tokens
    val safPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) onPickSafDirectory(uri)
    }

    val downloading = downloads.filter { it.statusEnum() == DownloadStatus.DOWNLOADING }
    val queuedOrPaused = remember(downloads, priorityOrder) {
        DownloadPriorityOrder.ordered(
            downloads.filter {
                it.statusEnum() == DownloadStatus.QUEUED || it.statusEnum() == DownloadStatus.PAUSED
            },
            priorityOrder
        ) { it.songId }
    }
    val failedOrMissing = downloads.filter {
        it.statusEnum() == DownloadStatus.FAILED || it.statusEnum() == DownloadStatus.FILE_MISSING
    }
    val library = downloads.filter { it.statusEnum() == DownloadStatus.COMPLETED }
    var query by rememberSaveable { mutableStateOf("") }
    val studio = LocalPlayerStudio.current
    val sort = studio.get("libraryDownloads")
    val completed = remember(library, query, sort) { sortedDownloads(library, query, sort) }
    var removing by remember { mutableStateOf<DownloadEntity?>(null) }
    var confirmClearAll by remember { mutableStateOf(false) }
    var folderMenuOpen by remember { mutableStateOf(false) }

    if (folderMenuOpen) {
        AlertDialog(
            onDismissRequest = { folderMenuOpen = false },
            containerColor = tokens.cardBackground,
            titleContentColor = tokens.primaryText,
            textContentColor = tokens.secondaryText,
            title = { Text("Download storage") },
            text = {
                Text(
                    if (safDirectoryUri != null && !safWritable) {
                        "Your selected folder is no longer writable. Choose a new folder or switch back to Music/AuraMusic."
                    } else if (safDirectoryUri != null) {
                        "Currently saving to ${safDisplayName ?: "custom folder"}. Existing downloads keep their current location."
                    } else {
                        "Currently saving to Music/AuraMusic (app storage)."
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = { folderMenuOpen = false; safPicker.launch(safDirectoryUri) }) {
                    Text("Choose folder", color = tokens.accent, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                if (safDirectoryUri != null) {
                    TextButton(onClick = { folderMenuOpen = false; onPickSafDirectory(null) }) {
                        Text("Use default", color = tokens.secondaryText)
                    }
                } else {
                    TextButton(onClick = { folderMenuOpen = false }) {
                        Text("Cancel", color = tokens.secondaryText)
                    }
                }
            }
        )
    }

    removing?.let { target ->
        AlertDialog(
            onDismissRequest = { removing = null },
            containerColor = tokens.cardBackground,
            titleContentColor = tokens.primaryText,
            textContentColor = tokens.secondaryText,
            title = { Text("Remove download?") },
            text = { Text("Remove ${target.title} from device storage?") },
            confirmButton = {
                TextButton(onClick = { removing = null; onDelete(target.songId) }) {
                    Text("Remove", color = tokens.accent, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { removing = null }) {
                    Text("Cancel", color = tokens.secondaryText)
                }
            }
        )
    }

    if (confirmClearAll) {
        AlertDialog(
            onDismissRequest = { confirmClearAll = false },
            containerColor = tokens.cardBackground,
            titleContentColor = tokens.primaryText,
            textContentColor = tokens.secondaryText,
            title = { Text("Clear all downloads?") },
            text = { Text("All downloaded songs and active download queue entries will be removed from Aura Music.") },
            confirmButton = {
                TextButton(onClick = { confirmClearAll = false; onClearAll() }) {
                    Text("Clear all", color = tokens.accent, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearAll = false }) {
                    Text("Cancel", color = tokens.secondaryText)
                }
            }
        )
    }

    val totalStorageBytes = library.sumOf { it.totalBytes.coerceAtLeast(it.downloadedBytes) }
    val hasQueueActivity = downloading.isNotEmpty() || queuedOrPaused.isNotEmpty() || failedOrMissing.isNotEmpty()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(tokens.background)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(
                start = 18.dp,
                end = 18.dp,
                top = 10.dp,
                bottom = contentPadding.calculateBottomPadding() + 28.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "topbar") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassIconButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        onClick = onBack,
                        size = 48.dp,
                        iconSize = 20.dp
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .widthIn(max = 172.dp)
                                .clip(CircleShape)
                                .background(tokens.cardBackground)
                                .border(0.5.dp, tokens.divider, CircleShape)
                                .clickable {
                                    if (safDirectoryUri != null) folderMenuOpen = true
                                    else safPicker.launch(null)
                                }
                                .padding(horizontal = 13.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Rounded.FolderOpen,
                                contentDescription = null,
                                tint = if (safDirectoryUri != null && !safWritable) {
                                    if (tokens.isDark) androidx.compose.ui.graphics.Color(0xFFFFB340) else androidx.compose.ui.graphics.Color(0xFFB45309)
                                } else tokens.accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = when {
                                    safDirectoryUri != null && !safWritable -> "Folder Issue"
                                    safDirectoryUri != null -> safDisplayName?.take(18) ?: "Custom Folder"
                                    else -> "Music/AuraMusic"
                                },
                                color = tokens.primaryText,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (downloads.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                    .clip(CircleShape)
                                    .background(tokens.cardBackground)
                                    .border(0.5.dp, tokens.divider, CircleShape)
                                    .clickable { confirmClearAll = true },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.DeleteSweep,
                                    contentDescription = "Clear all downloads",
                                    tint = tokens.secondaryText,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            item(key = "title") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Downloaded",
                        color = tokens.primaryText,
                        style = ThemeProvider.typography.screenHeader
                    )
                    Text(
                        text = "${library.size} offline songs · ${formatBytes(totalStorageBytes)} used",
                        color = tokens.secondaryText,
                        fontSize = 14.sp
                    )
                }
            }

            if (library.isNotEmpty() || hasQueueActivity) {
                item(key = "summary") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(tokens.cardBackground)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            DownloadStatPill("Offline", library.size.toString(), tokens, Modifier.weight(1f))
                            DownloadStatPill("Active", downloading.size.toString(), tokens, Modifier.weight(1f))
                            DownloadStatPill("Queued", queuedOrPaused.size.toString(), tokens, Modifier.weight(1f))
                            DownloadStatPill("Failed", failedOrMissing.size.toString(), tokens, Modifier.weight(1f))
                        }
                        if (hasQueueActivity) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (downloading.isNotEmpty() || queuedOrPaused.any { it.statusEnum() == DownloadStatus.QUEUED }) {
                                    DownloadActionPill("Pause All", onClick = onPauseAll, tokens = tokens, modifier = Modifier.weight(1f))
                                }
                                if (queuedOrPaused.any { it.statusEnum() == DownloadStatus.PAUSED }) {
                                    DownloadActionPill("Resume All", onClick = onResumeAll, tokens = tokens, modifier = Modifier.weight(1f))
                                }
                                if (failedOrMissing.isNotEmpty()) {
                                    DownloadActionPill("Retry Failed", onClick = onRetryAllFailed, tokens = tokens, modifier = Modifier.weight(1f), accent = true)
                                }
                            }
                        }
                        if (library.isNotEmpty() || hasQueueActivity) {
                            DownloadActionPill("Verify Files & Clean Partials", onClick = onVerifyFiles, tokens = tokens, modifier = Modifier.fillMaxWidth())
                        }
                        if (completed.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .clip(CircleShape)
                                        .background(tokens.accent)
                                        .clickable { onPlayDownloaded(completed.first(), completed) },
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, null, tint = tokens.onAccent, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Play", color = tokens.onAccent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                }
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .clip(CircleShape)
                                        .background(tokens.background.copy(alpha = 0.65f))
                                        .border(0.5.dp, tokens.divider, CircleShape)
                                        .clickable {
                                            val queue = completed.shuffled()
                                            onPlayDownloaded(queue.first(), queue)
                                        },
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(Icons.Rounded.Shuffle, null, tint = tokens.accent, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Shuffle", color = tokens.primaryText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }

            if (downloading.isNotEmpty()) {
                item(key = "sec_dl") { SectionLabel("DOWNLOADING", tokens) }
                item(key = "grp_dl") {
                    DownloadGroupCard(tokens) {
                        downloading.forEachIndexed { idx, item ->
                            if (idx > 0) HorizontalDivider(Modifier.padding(start = 74.dp), color = tokens.divider)
                            DownloadRowItem(
                                entity = item,
                                tokens = tokens,
                                onPlay = {},
                                onPause = { onPause(item.songId) },
                                onResume = {},
                                onRetry = {},
                                onDelete = { removing = item }
                            )
                        }
                    }
                }
            }

            if (queuedOrPaused.isNotEmpty()) {
                item(key = "sec_qp") { SectionLabel("QUEUED & PAUSED", tokens) }
                item(key = "grp_qp") {
                    DownloadGroupCard(tokens) {
                        queuedOrPaused.forEachIndexed { idx, item ->
                            if (idx > 0) HorizontalDivider(Modifier.padding(start = 74.dp), color = tokens.divider)
                            DownloadRowItem(
                                entity = item,
                                tokens = tokens,
                                onPlay = {},
                                onPause = { onPause(item.songId) },
                                onResume = { onResume(item.songId) },
                                onRetry = {},
                                onDelete = { removing = item },
                                queuePosition = idx + 1,
                                onMoveToFront = if (idx > 0) ({ onMoveToFront(item.songId) }) else null,
                                onMoveDown = if (idx < queuedOrPaused.lastIndex) ({ onMoveDown(item.songId) }) else null
                            )
                        }
                    }
                }
            }

            if (failedOrMissing.isNotEmpty()) {
                item(key = "sec_fm") { SectionLabel("FAILED & MISSING", tokens) }
                item(key = "grp_fm") {
                    DownloadGroupCard(tokens) {
                        failedOrMissing.forEachIndexed { idx, item ->
                            if (idx > 0) HorizontalDivider(Modifier.padding(start = 74.dp), color = tokens.divider)
                            DownloadRowItem(
                                entity = item,
                                tokens = tokens,
                                onPlay = {},
                                onPause = {},
                                onResume = {},
                                onRetry = { onRetry(item.songId) },
                                onDelete = { removing = item }
                            )
                        }
                    }
                }
            }

            item(key = "sec_done") { SectionLabel("OFFLINE LIBRARY", tokens) }

            if (library.isNotEmpty()) {
                item(key = "controls") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            cursorBrush = SolidColor(tokens.accent),
                            textStyle = TextStyle(color = tokens.primaryText, fontSize = 15.5.sp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(tokens.cardBackground)
                                .heightIn(min = 44.dp)
                                .padding(horizontal = 12.dp),
                            decorationBox = { inner ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Search, null, tint = tokens.secondaryText, modifier = Modifier.size(19.dp))
                                    Box(Modifier.weight(1f).padding(start = 8.dp)) {
                                        if (query.isEmpty()) {
                                            Text("Search downloads", color = tokens.secondaryText, fontSize = 15.5.sp)
                                        }
                                        inner()
                                    }
                                    if (query.isNotEmpty()) {
                                        IconButton(onClick = { query = "" }, modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)) {
                                            Icon(Icons.Rounded.Cancel, "Clear search", tint = tokens.secondaryText, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()).selectableGroup(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("Newest", "Title", "Artist", "Size", "Duration").forEachIndexed { i, label ->
                                val selected = sort == i
                                Box(
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clip(CircleShape)
                                        .selectable(selected = selected, role = Role.RadioButton) { studio.set("libraryDownloads", i) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(if (selected) tokens.accent else tokens.cardBackground)
                                            .border(0.5.dp, if (selected) tokens.accent else tokens.divider, CircleShape)
                                            .padding(horizontal = 14.dp, vertical = 7.dp)
                                    ) {
                                        Text(
                                            text = label,
                                            color = if (selected) tokens.onAccent else tokens.primaryText,
                                            fontSize = 13.sp,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (completed.isEmpty()) {
                item(key = "empty") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(tokens.cardBackground)
                            .padding(horizontal = 24.dp, vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(tokens.accent.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.DownloadDone,
                                contentDescription = null,
                                tint = tokens.accent,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Text(
                            text = if (query.isNotBlank()) "No matching downloads" else "No downloads yet",
                            color = tokens.primaryText,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (query.isNotBlank()) {
                                "Try a different title, artist, or album search."
                            } else {
                                "Songs you download appear here. On-device audio files stay in Local Songs."
                            },
                            color = tokens.secondaryText,
                            fontSize = 13.5.sp
                        )
                    }
                }
            } else {
                item(key = "done_group") {
                    DownloadGroupCard(tokens) {
                        completed.forEachIndexed { idx, item ->
                            if (idx > 0) HorizontalDivider(Modifier.padding(start = 74.dp), color = tokens.divider)
                            DownloadRowItem(
                                entity = item,
                                tokens = tokens,
                                onPlay = { onPlayDownloaded(item, completed) },
                                onPause = {},
                                onResume = {},
                                onRetry = {},
                                onDelete = { removing = item }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String, tokens: ThemeTokens) {
    Text(
        text = text,
        color = tokens.secondaryText,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.6.sp,
        modifier = Modifier.padding(horizontal = 6.dp)
    )
}

@Composable
private fun DownloadGroupCard(tokens: ThemeTokens, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(tokens.cardBackground)
    ) {
        content()
    }
}

@Composable
private fun DownloadStatPill(label: String, value: String, tokens: ThemeTokens, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = tokens.primaryText, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text(label, color = tokens.secondaryText, fontSize = 11.5.sp)
    }
}

@Composable
private fun DownloadActionPill(
    label: String,
    onClick: () -> Unit,
    tokens: ThemeTokens,
    modifier: Modifier = Modifier,
    accent: Boolean = false
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(if (accent) tokens.accent.copy(alpha = 0.16f) else tokens.background.copy(alpha = 0.65f))
            .border(0.5.dp, if (accent) tokens.accent.copy(alpha = 0.45f) else tokens.divider, CircleShape)
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (accent) tokens.accent else tokens.primaryText,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun DownloadRowItem(
    entity: DownloadEntity,
    tokens: ThemeTokens,
    onPlay: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onDelete: () -> Unit,
    queuePosition: Int? = null,
    onMoveToFront: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null
) {
    val status = entity.statusEnum()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = status == DownloadStatus.COMPLETED) { onPlay() }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            EmptyArtworkPlaceholder(
                modifier = Modifier.size(48.dp),
                artworkUrl = entity.artworkUrl.ifBlank { null },
                cornerRadius = 10.dp,
                iconSize = 22.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entity.title,
                    color = tokens.primaryText,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subtitle = when (status) {
                    DownloadStatus.COMPLETED -> buildList {
                        if (entity.artist.isNotBlank()) add(entity.artist)
                        add(formatBytes(entity.totalBytes.coerceAtLeast(entity.downloadedBytes)))
                        if (entity.fileExtension.isNotBlank()) add(entity.fileExtension.uppercase())
                    }.joinToString(" · ")
                    DownloadStatus.DOWNLOADING -> buildList {
                        if (entity.artist.isNotBlank()) add(entity.artist)
                        add("${entity.progressPercent}%")
                        if (entity.totalBytes > 0L) add("${formatBytes(entity.downloadedBytes)} / ${formatBytes(entity.totalBytes)}")
                        else if (entity.downloadedBytes > 0L) add(formatBytes(entity.downloadedBytes))
                    }.joinToString(" · ")
                    DownloadStatus.QUEUED -> buildList {
                        if (queuePosition != null) add("#$queuePosition")
                        if (entity.artist.isNotBlank()) add(entity.artist)
                        add("Queued")
                    }.joinToString(" · ")
                    DownloadStatus.PAUSED -> buildList {
                        if (queuePosition != null) add("#$queuePosition")
                        if (entity.artist.isNotBlank()) add(entity.artist)
                        add("Paused")
                        if (entity.downloadedBytes > 0L && entity.totalBytes > 0L) {
                            add("${formatBytes(entity.downloadedBytes)} / ${formatBytes(entity.totalBytes)}")
                        }
                    }.joinToString(" · ")
                    DownloadStatus.FILE_MISSING -> entity.errorMessage ?: "File missing · Tap retry"
                    DownloadStatus.FAILED -> entity.errorMessage ?: "Download failed"
                    DownloadStatus.NONE -> entity.artist
                }
                Text(
                    text = subtitle,
                    color = if (status == DownloadStatus.FAILED || status == DownloadStatus.FILE_MISSING) {
                        tokens.accent
                    } else {
                        tokens.secondaryText
                    },
                    fontSize = 12.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (onMoveToFront != null) {
                IconButton(onClick = onMoveToFront, modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)) {
                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move to front", tint = tokens.accent, modifier = Modifier.size(18.dp))
                }
            }
            if (onMoveDown != null && onMoveToFront == null) {
                IconButton(onClick = onMoveDown, modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)) {
                    Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down", tint = tokens.secondaryText, modifier = Modifier.size(18.dp))
                }
            }
            when (status) {
                DownloadStatus.DOWNLOADING -> IconButton(onClick = onPause, modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)) {
                    Icon(Icons.Rounded.Pause, contentDescription = "Pause", tint = tokens.primaryText, modifier = Modifier.size(20.dp))
                }
                DownloadStatus.PAUSED -> IconButton(onClick = onResume, modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Resume", tint = tokens.accent, modifier = Modifier.size(20.dp))
                }
                DownloadStatus.FAILED, DownloadStatus.FILE_MISSING -> IconButton(onClick = onRetry, modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Retry", tint = tokens.accent, modifier = Modifier.size(20.dp))
                }
                else -> Unit
            }
            IconButton(onClick = onDelete, modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = tokens.tertiaryText, modifier = Modifier.size(19.dp))
            }
        }
        if (status == DownloadStatus.DOWNLOADING || (status == DownloadStatus.PAUSED && entity.progressPercent > 0)) {
            LinearProgressIndicator(
                progress = { (entity.progressPercent / 100f).coerceIn(0f, 1f) },
                color = if (status == DownloadStatus.PAUSED) tokens.secondaryText else tokens.accent,
                trackColor = tokens.divider,
                strokeCap = StrokeCap.Round,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.5.dp)
                    .clip(RoundedCornerShape(2.dp))
            )
        }
    }
}

internal fun sortedDownloads(items: List<DownloadEntity>, query: String, sort: Int): List<DownloadEntity> {
    val matches = items.filter { d -> listOf(d.title, d.artist, d.album).any { it.contains(query.trim(), true) } }
    return when (sort) {
        1 -> matches.sortedBy { it.title.lowercase() }
        2 -> matches.sortedBy { it.artist.lowercase() }
        3 -> matches.sortedByDescending { maxOf(it.totalBytes, it.downloadedBytes) }
        4 -> matches.sortedByDescending { it.durationMs }
        else -> matches.sortedByDescending { it.completedAtMs }
    }
}
