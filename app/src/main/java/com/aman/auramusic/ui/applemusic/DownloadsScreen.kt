package com.aman.auramusic.ui.applemusic

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aman.auramusic.download.DownloadStatus
import com.aman.auramusic.download.data.DownloadEntity

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024.0) "%.2f GB".format(mb / 1024.0) else "%.1f MB".format(mb)
}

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
    onPauseAll: () -> Unit,
    onResumeAll: () -> Unit,
    onRetryAllFailed: () -> Unit,
    onPickSafDirectory: (Uri?) -> Unit,
    modifier: Modifier = Modifier
) {
    val safPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) onPickSafDirectory(uri)
    }

    val downloading = downloads.filter { it.statusEnum() == DownloadStatus.DOWNLOADING }
    val queuedOrPaused = downloads.filter {
        it.statusEnum() == DownloadStatus.QUEUED || it.statusEnum() == DownloadStatus.PAUSED
    }
    val failedOrMissing = downloads.filter {
        it.statusEnum() == DownloadStatus.FAILED || it.statusEnum() == DownloadStatus.FILE_MISSING
    }
    val completed = downloads.filter { it.statusEnum() == DownloadStatus.COMPLETED }
    val totalStorageBytes = completed.sumOf { it.totalBytes.coerceAtLeast(it.downloadedBytes) }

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
        verticalArrangement = Arrangement.spacedBy(14.dp)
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
                LiquidGlassSurface(
                    shape = RoundedCornerShape(16.dp),
                    darkTint = true,
                    elevation = 0.dp,
                    modifier = Modifier.clickable { safPicker.launch(safDirectoryUri) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = AppleMusicTokens.AccentPink, modifier = Modifier.size(16.dp))
                        Text(
                            text = if (safDirectoryUri != null) "Custom Folder" else "Music/AuraMusic",
                            color = AppleMusicTokens.TextPrimary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        item {
            Column {
                Text(
                    text = "Downloads",
                    color = AppleMusicTokens.TextPrimary,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp
                )
                Text(
                    text = "${completed.size} offline songs • ${formatBytes(totalStorageBytes)} used",
                    color = AppleMusicTokens.TextSecondary,
                    fontSize = 13.5.sp
                )
            }
        }

        if (downloading.isNotEmpty() || queuedOrPaused.isNotEmpty() || failedOrMissing.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (downloading.isNotEmpty() || queuedOrPaused.any { it.statusEnum() == DownloadStatus.QUEUED }) {
                        DownloadActionPill("Pause All", onClick = onPauseAll, modifier = Modifier.weight(1f))
                    }
                    if (queuedOrPaused.any { it.statusEnum() == DownloadStatus.PAUSED }) {
                        DownloadActionPill("Resume All", onClick = onResumeAll, modifier = Modifier.weight(1f))
                    }
                    if (failedOrMissing.isNotEmpty()) {
                        DownloadActionPill("Retry Failed", onClick = onRetryAllFailed, modifier = Modifier.weight(1f), accent = true)
                    }
                }
            }
        }

        if (downloading.isNotEmpty()) {
            item { SectionLabel("Downloading") }
            items(downloading, key = { "dl_${it.songId}" }) { item ->
                DownloadRowCard(
                    entity = item,
                    onPlay = {},
                    onPause = { onPause(item.songId) },
                    onResume = {},
                    onRetry = {},
                    onDelete = { onDelete(item.songId) }
                )
            }
        }

        if (queuedOrPaused.isNotEmpty()) {
            item { SectionLabel("Queued & Paused") }
            items(queuedOrPaused, key = { "qp_${it.songId}" }) { item ->
                DownloadRowCard(
                    entity = item,
                    onPlay = {},
                    onPause = { onPause(item.songId) },
                    onResume = { onResume(item.songId) },
                    onRetry = {},
                    onDelete = { onDelete(item.songId) }
                )
            }
        }

        if (failedOrMissing.isNotEmpty()) {
            item { SectionLabel("Failed & Missing") }
            items(failedOrMissing, key = { "fm_${it.songId}" }) { item ->
                DownloadRowCard(
                    entity = item,
                    onPlay = {},
                    onPause = {},
                    onResume = {},
                    onRetry = { onRetry(item.songId) },
                    onDelete = { onDelete(item.songId) }
                )
            }
        }

        item { SectionLabel("Downloaded") }
        if (completed.isEmpty()) {
            item {
                Text(
                    text = "No verified offline downloads yet. Tap the Download option on supported tracks to save them here.",
                    color = AppleMusicTokens.TextSecondary,
                    fontSize = 13.5.sp
                )
            }
        } else {
            items(completed, key = { "done_${it.songId}" }) { item ->
                DownloadRowCard(
                    entity = item,
                    onPlay = { onPlayDownloaded(item, completed) },
                    onPause = {},
                    onResume = {},
                    onRetry = {},
                    onDelete = { onDelete(item.songId) }
                )
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        color = AppleMusicTokens.TextPrimary,
        fontSize = 18.sp,
        fontWeight = FontWeight.Bold
    )
}

@Composable
private fun DownloadActionPill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Boolean = false
) {
    LiquidGlassSurface(
        shape = RoundedCornerShape(14.dp),
        darkTint = true,
        elevation = 0.dp,
        modifier = modifier.clickable { onClick() }
    ) {
        Box(
            modifier = Modifier.padding(vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = if (accent) AppleMusicTokens.AccentPink else AppleMusicTokens.TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun DownloadRowCard(
    entity: DownloadEntity,
    onPlay: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onDelete: () -> Unit
) {
    val status = entity.statusEnum()
    LiquidGlassSurface(
        shape = RoundedCornerShape(16.dp),
        darkTint = true,
        elevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = status == DownloadStatus.COMPLETED) { onPlay() }
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                        color = AppleMusicTokens.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitle = when (status) {
                        DownloadStatus.COMPLETED -> "${entity.artist} • ${formatBytes(entity.totalBytes)} • ${entity.fileExtension.uppercase()}"
                        DownloadStatus.DOWNLOADING -> "${entity.artist} • ${entity.progressPercent}%"
                        DownloadStatus.QUEUED -> "${entity.artist} • Queued"
                        DownloadStatus.PAUSED -> "${entity.artist} • Paused"
                        DownloadStatus.FILE_MISSING -> "File missing • Tap retry"
                        DownloadStatus.FAILED -> entity.errorMessage ?: "Download failed"
                        DownloadStatus.NONE -> entity.artist
                    }
                    Text(
                        text = subtitle,
                        color = if (status == DownloadStatus.FAILED || status == DownloadStatus.FILE_MISSING) {
                            AppleMusicTokens.AccentPink
                        } else {
                            AppleMusicTokens.TextSecondary
                        },
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                when (status) {
                    DownloadStatus.DOWNLOADING -> GlassIconButton(
                        icon = Icons.Rounded.Pause,
                        contentDescription = "Pause",
                        onClick = onPause,
                        size = 34.dp,
                        iconSize = 18.dp
                    )
                    DownloadStatus.PAUSED -> GlassIconButton(
                        icon = Icons.Rounded.PlayArrow,
                        contentDescription = "Resume",
                        onClick = onResume,
                        size = 34.dp,
                        iconSize = 18.dp
                    )
                    DownloadStatus.FAILED, DownloadStatus.FILE_MISSING -> GlassIconButton(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = "Retry",
                        onClick = onRetry,
                        size = 34.dp,
                        iconSize = 18.dp
                    )
                    else -> Unit
                }
                Spacer(modifier = Modifier.width(6.dp))
                GlassIconButton(
                    icon = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete",
                    onClick = onDelete,
                    size = 34.dp,
                    iconSize = 18.dp
                )
            }
            if (status == DownloadStatus.DOWNLOADING) {
                LinearProgressIndicator(
                    progress = { (entity.progressPercent / 100f).coerceIn(0f, 1f) },
                    color = AppleMusicTokens.AccentPink,
                    trackColor = Color.White.copy(alpha = 0.12f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                )
            }
        }
    }
}
