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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aman.auramusic.backup.AuraBackupCrypto
import com.aman.auramusic.backup.AuraBackupEnvelope
import com.aman.auramusic.backup.AuraBackupManager
import com.aman.auramusic.backup.BackupInspectResult
import com.aman.auramusic.backup.BackupSection
import com.aman.auramusic.backup.BackupSummary
import com.aman.auramusic.backup.RestoreMode
import com.aman.auramusic.data.model.Song
import com.aman.auramusic.ui.theme.engine.ThemeProvider
import com.aman.auramusic.ui.theme.engine.ThemeTokens
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class StatusBanner(
    val message: String,
    val isError: Boolean = false,
    val details: List<String> = emptyList()
)

internal class PendingBackupSave(
    val sections: Set<BackupSection>,
    val encrypted: Boolean,
    val passphrase: CharArray?
) {
    fun clear() {
        passphrase?.fill('\u0000')
    }
}

internal sealed class PendingSaveResolution {
    data object Cancelled : PendingSaveResolution()
    data class Proceed(val sections: Set<BackupSection>, val passphrase: CharArray?) : PendingSaveResolution()
    data class Abort(val message: String) : PendingSaveResolution()
}

internal fun resolvePendingBackupSave(
    pending: PendingBackupSave?,
    uriPresent: Boolean
): PendingSaveResolution {
    if (!uriPresent) {
        pending?.clear()
        return PendingSaveResolution.Cancelled
    }
    if (pending == null) {
        return PendingSaveResolution.Abort(
            "Backup save request was reset when the screen reloaded. Tap Save Backup File again."
        )
    }
    if (pending.sections.isEmpty()) {
        pending.clear()
        return PendingSaveResolution.Abort("Select at least one backup section.")
    }
    if (pending.encrypted != (pending.passphrase != null)) {
        pending.clear()
        return PendingSaveResolution.Abort(
            "Backup encryption settings were reset. Tap Save Backup File again."
        )
    }
    return PendingSaveResolution.Proceed(pending.sections, pending.passphrase)
}

private data class PendingRestorePreview(
    val envelope: AuraBackupEnvelope,
    val summary: BackupSummary
)

@Composable
internal fun BackupRestoreSettingsPage(
    contentPadding: PaddingValues,
    localSongs: List<Song>,
    onRestored: (Set<BackupSection>) -> Unit,
    modifier: Modifier = Modifier,
    tokens: ThemeTokens = ThemeProvider.tokens
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val manager = remember(context) { AuraBackupManager(context) }
    val dangerColor = MaterialTheme.colorScheme.error
    val successColor = if (tokens.isDark) Color(0xFF30D158) else Color(0xFF116932)

    var lastBackup by remember { mutableStateOf(manager.loadLastBackupMeta()) }
    var selectedBackupSections by remember {
        mutableStateOf(BackupSection.entries.filter { it.defaultIncluded }.toSet())
    }
    var encryptEnabled by remember { mutableStateOf(false) }
    var backupPassphrase by remember { mutableStateOf("") }
    var confirmPassphrase by remember { mutableStateOf("") }
    var pendingSave by remember { mutableStateOf<PendingBackupSave?>(null) }

    var busy by remember { mutableStateOf(false) }
    var statusBanner by remember { mutableStateOf<StatusBanner?>(null) }

    var encryptedPayloadPending by remember { mutableStateOf<String?>(null) }
    var unlockPassphrase by remember { mutableStateOf("") }
    var unlockError by remember { mutableStateOf<String?>(null) }

    var restorePreview by remember { mutableStateOf<PendingRestorePreview?>(null) }
    var restoreSections by remember { mutableStateOf<Set<BackupSection>>(emptySet()) }
    var restoreMode by remember { mutableStateOf(RestoreMode.MERGE) }

    var showExportPlaylistPicker by remember { mutableStateOf(false) }
    var exportablePlaylists by remember { mutableStateOf<List<String>>(emptyList()) }
    var pendingExportPlaylist by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            pendingSave?.clear()
            pendingSave = null
            backupPassphrase = ""
            confirmPassphrase = ""
            unlockPassphrase = ""
        }
    }

    val saveBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri: Uri? ->
        val snapshot = pendingSave
        pendingSave = null
        val resolution = resolvePendingBackupSave(snapshot, uri != null)
        if (resolution is PendingSaveResolution.Cancelled) {
            return@rememberLauncherForActivityResult
        }
        if (resolution is PendingSaveResolution.Abort) {
            statusBanner = StatusBanner(message = resolution.message, isError = true)
            return@rememberLauncherForActivityResult
        }
        val proceed = resolution as PendingSaveResolution.Proceed
        val targetUri = uri ?: return@rememberLauncherForActivityResult
        val sections = proceed.sections
        val pass = proceed.passphrase
        busy = true
        statusBanner = null
        scope.launch {
            try {
                val result = manager.createBackupToUri(targetUri, sections, pass)
                result.onSuccess { summary ->
                    lastBackup = manager.loadLastBackupMeta()
                    val total = summary.sectionCounts.values.sum()
                    statusBanner = StatusBanner(
                        message = if (summary.encrypted) {
                            "Encrypted backup saved ($total items)."
                        } else {
                            "Backup saved ($total items)."
                        },
                        details = summary.warnings
                    )
                    backupPassphrase = ""
                    confirmPassphrase = ""
                }.onFailure { error ->
                    statusBanner = StatusBanner(
                        message = error.message ?: "Failed to save backup.",
                        isError = true
                    )
                }
            } finally {
                pass?.fill('\u0000')
                busy = false
            }
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        statusBanner = null
        scope.launch {
            try {
                when (val inspected = manager.inspectBackupUri(uri)) {
                    is BackupInspectResult.Encrypted -> {
                        unlockPassphrase = ""
                        unlockError = null
                        encryptedPayloadPending = inspected.rawPayload
                    }
                    is BackupInspectResult.Plain -> {
                        restorePreview = PendingRestorePreview(inspected.envelope, inspected.summary)
                        restoreSections = inspected.envelope.includedSections.filter { it.defaultIncluded }.toSet()
                        restoreMode = RestoreMode.MERGE
                    }
                    is BackupInspectResult.Failure -> {
                        statusBanner = StatusBanner(inspected.error.message, isError = true)
                    }
                }
            } finally {
                busy = false
            }
        }
    }

    val exportM3uLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("audio/x-mpegurl")
    ) { uri: Uri? ->
        val playlistName = pendingExportPlaylist
        pendingExportPlaylist = null
        if (uri == null || playlistName.isNullOrBlank()) return@rememberLauncherForActivityResult
        busy = true
        statusBanner = null
        scope.launch {
            try {
                manager.exportPlaylistM3u8(uri, playlistName)
                    .onSuccess { count ->
                        statusBanner = StatusBanner("Exported \"$playlistName\" ($count tracks) to .m3u8.")
                    }
                    .onFailure { error ->
                        statusBanner = StatusBanner(
                            error.message ?: "Failed to export playlist.",
                            isError = true
                        )
                    }
            } finally {
                busy = false
            }
        }
    }

    val importM3uLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        statusBanner = null
        scope.launch {
            try {
                manager.importPlaylistM3u8(uri, localSongs)
                    .onSuccess { imported ->
                        onRestored(setOf(BackupSection.PLAYLISTS))
                        statusBanner = StatusBanner(
                            "Imported ${imported.matchedCount} of ${imported.totalEntries} tracks into \"${imported.playlistName}\"."
                        )
                    }
                    .onFailure { error ->
                        statusBanner = StatusBanner(
                            error.message ?: "Failed to import .m3u8 playlist.",
                            isError = true
                        )
                    }
            } finally {
                busy = false
            }
        }
    }

    val passphraseValid = !encryptEnabled || (
        backupPassphrase.length in AuraBackupCrypto.MIN_PASSPHRASE_LENGTH..AuraBackupCrypto.MAX_PASSPHRASE_LENGTH &&
            backupPassphrase == confirmPassphrase
        )
    val passphraseHelper = when {
        !encryptEnabled -> null
        backupPassphrase.isEmpty() -> "Enter at least ${AuraBackupCrypto.MIN_PASSPHRASE_LENGTH} characters."
        backupPassphrase.length < AuraBackupCrypto.MIN_PASSPHRASE_LENGTH ->
            "Passphrase must be at least ${AuraBackupCrypto.MIN_PASSPHRASE_LENGTH} characters."
        backupPassphrase.length > AuraBackupCrypto.MAX_PASSPHRASE_LENGTH ->
            "Passphrase must be at most ${AuraBackupCrypto.MAX_PASSPHRASE_LENGTH} characters."
        confirmPassphrase.isNotEmpty() && backupPassphrase != confirmPassphrase -> "Passphrases do not match."
        confirmPassphrase.isEmpty() -> "Confirm your passphrase."
        else -> null
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, contentPadding.calculateBottomPadding() + 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "backup_status") {
            AuraMusicSettingsCard(tokens) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AuraMusicSettingsGlyph(Icons.Rounded.History, Color(0xFF007AFF))
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        val meta = lastBackup
                        Text(
                            text = if (meta != null) {
                                "Last backup: ${formatBackupDate(meta.timestampMs)}"
                            } else {
                                "No backup created yet"
                            },
                            color = tokens.primaryText,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (meta != null) {
                                val encryption = if (meta.encrypted) "Encrypted" else "Unencrypted"
                                "${meta.itemCount} items · $encryption"
                            } else {
                                "Credentials, cookies, tokens, and caches are always excluded."
                            },
                            color = tokens.secondaryText,
                            fontSize = 12.5.sp
                        )
                    }
                    if (busy) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .size(22.dp)
                                .semantics { contentDescription = "Backup operation in progress" },
                            strokeWidth = 2.4.dp,
                            color = tokens.accent
                        )
                    }
                }
            }
        }

        statusBanner?.let { banner ->
            item(key = "backup_banner") {
                val accent = if (banner.isError) dangerColor else successColor
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(accent.copy(alpha = 0.14f))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (banner.isError) Icons.Rounded.ErrorOutline else Icons.Rounded.Check,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = banner.message,
                            color = tokens.primaryText,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    banner.details.forEach { warning ->
                        Text(
                            text = "• $warning",
                            color = tokens.secondaryText,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        item(key = "create_backup_label") {
            AuraMusicSectionLabel("CREATE BACKUP", tokens)
        }

        item(key = "create_backup_card") {
            AuraMusicSettingsCard(tokens) {
                BackupSection.entries.forEachIndexed { index, section ->
                    val checked = section in selectedBackupSections
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable(
                                enabled = !busy,
                                role = Role.Checkbox
                            ) {
                                selectedBackupSections = if (checked) {
                                    selectedBackupSections - section
                                } else {
                                    selectedBackupSections + section
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { isChecked ->
                                selectedBackupSections = if (isChecked) {
                                    selectedBackupSections + section
                                } else {
                                    selectedBackupSections - section
                                }
                            },
                            enabled = !busy,
                            colors = CheckboxDefaults.colors(
                                checkedColor = tokens.accent,
                                checkmarkColor = tokens.onAccent
                            ),
                            modifier = Modifier.semantics { contentDescription = "Include ${section.label}" }
                        )
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = section.label,
                                color = tokens.primaryText,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = section.description,
                                color = tokens.secondaryText,
                                fontSize = 12.sp
                            )
                        }
                    }
                    if (index < BackupSection.entries.lastIndex) {
                        HorizontalDivider(color = tokens.divider, modifier = Modifier.padding(start = 52.dp))
                    }
                }

                HorizontalDivider(color = tokens.divider)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clickable(enabled = !busy, role = Role.Switch) {
                            encryptEnabled = !encryptEnabled
                            if (!encryptEnabled) {
                                backupPassphrase = ""
                                confirmPassphrase = ""
                            }
                        }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AuraMusicSettingsGlyph(Icons.Rounded.Lock, Color(0xFF5856D6))
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = "Encrypt with passphrase",
                            color = tokens.primaryText,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "AES-256-GCM with PBKDF2 key derivation",
                            color = tokens.secondaryText,
                            fontSize = 12.sp
                        )
                    }
                    Switch(
                        checked = encryptEnabled,
                        onCheckedChange = { enabled ->
                            encryptEnabled = enabled
                            if (!enabled) {
                                backupPassphrase = ""
                                confirmPassphrase = ""
                            }
                        },
                        enabled = !busy,
                        colors = SwitchDefaults.colors(checkedTrackColor = tokens.accent),
                        modifier = Modifier.semantics { contentDescription = "Encrypt backup with passphrase" }
                    )
                }

                if (encryptEnabled) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = backupPassphrase,
                            onValueChange = { backupPassphrase = it },
                            label = { Text("Passphrase") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            enabled = !busy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics { contentDescription = "Backup encryption passphrase" }
                        )
                        OutlinedTextField(
                            value = confirmPassphrase,
                            onValueChange = { confirmPassphrase = it },
                            label = { Text("Confirm passphrase") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            enabled = !busy,
                            isError = passphraseHelper != null && confirmPassphrase.isNotEmpty() && backupPassphrase != confirmPassphrase,
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics { contentDescription = "Confirm backup encryption passphrase" }
                        )
                        if (passphraseHelper != null) {
                            Text(
                                text = passphraseHelper,
                                color = if (backupPassphrase.isNotEmpty() && confirmPassphrase.isNotEmpty() && backupPassphrase != confirmPassphrase) {
                                    dangerColor
                                } else {
                                    tokens.secondaryText
                                },
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Button(
                        onClick = {
                            val stamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
                            val extension = if (encryptEnabled) "aurabackup" else "json"
                            pendingSave?.clear()
                            val pass = if (encryptEnabled) backupPassphrase.toCharArray() else null
                            val snapshot = PendingBackupSave(
                                sections = selectedBackupSections.toSet(),
                                encrypted = encryptEnabled,
                                passphrase = pass
                            )
                            backupPassphrase = ""
                            confirmPassphrase = ""
                            pendingSave = snapshot
                            saveBackupLauncher.launch("aura-music-backup-$stamp.$extension")
                        },
                        enabled = !busy && selectedBackupSections.isNotEmpty() && passphraseValid,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = tokens.accent,
                            contentColor = tokens.onAccent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .semantics { contentDescription = "Save backup file" }
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Save Backup File", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        item(key = "restore_backup_label") {
            AuraMusicSectionLabel("RESTORE BACKUP", tokens)
        }

        item(key = "restore_backup_card") {
            AuraMusicSettingsCard(tokens) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 58.dp)
                        .clickable(enabled = !busy, role = Role.Button) {
                            openBackupLauncher.launch(
                                arrayOf("application/octet-stream", "application/json", "text/plain", "*/*")
                            )
                        }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AuraMusicSettingsGlyph(Icons.Rounded.FolderOpen, Color(0xFFFF9500))
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Choose Backup File",
                            color = tokens.primaryText,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Supports .aurabackup and unencrypted .json exports",
                            color = tokens.secondaryText,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        item(key = "portability_label") {
            AuraMusicSectionLabel("PLAYLIST PORTABILITY (.M3U8)", tokens)
        }

        item(key = "portability_card") {
            AuraMusicSettingsCard(tokens) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clickable(enabled = !busy, role = Role.Button) {
                            val names = manager.listExportablePlaylists()
                            if (names.isEmpty()) {
                                statusBanner = StatusBanner("No saved playlists available to export.", isError = true)
                            } else {
                                exportablePlaylists = names
                                showExportPlaylistPicker = true
                            }
                        }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AuraMusicSettingsGlyph(Icons.AutoMirrored.Rounded.PlaylistPlay, Color(0xFF34C759))
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Export Playlist to .m3u8",
                            color = tokens.primaryText,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Save a standard M3U8 playlist file for other players",
                            color = tokens.secondaryText,
                            fontSize = 12.sp
                        )
                    }
                    Icon(Icons.Rounded.IosShare, contentDescription = null, tint = tokens.secondaryText, modifier = Modifier.size(18.dp))
                }
                HorizontalDivider(color = tokens.divider, modifier = Modifier.padding(start = 58.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clickable(enabled = !busy, role = Role.Button) {
                            importM3uLauncher.launch(
                                arrayOf(
                                    "audio/x-mpegurl",
                                    "audio/mpegurl",
                                    "application/vnd.apple.mpegurl",
                                    "text/plain",
                                    "*/*"
                                )
                            )
                        }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AuraMusicSettingsGlyph(Icons.AutoMirrored.Rounded.PlaylistAdd, Color(0xFFFF2D55))
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Import .m3u8 Playlist",
                            color = tokens.primaryText,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Matches tracks against audio files on this device",
                            color = tokens.secondaryText,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }

    encryptedPayloadPending?.let { rawPayload ->
        AlertDialog(
            onDismissRequest = {
                if (!busy) {
                    encryptedPayloadPending = null
                    unlockPassphrase = ""
                    unlockError = null
                }
            },
            containerColor = tokens.dialogBackground,
            title = { Text("Decrypt Backup", color = tokens.primaryText, fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Enter the passphrase used to encrypt this backup.",
                        color = tokens.secondaryText,
                        fontSize = 13.sp
                    )
                    OutlinedTextField(
                        value = unlockPassphrase,
                        onValueChange = {
                            unlockPassphrase = it
                            unlockError = null
                        },
                        label = { Text("Passphrase") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        enabled = !busy,
                        isError = unlockError != null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { contentDescription = "Backup decryption passphrase" }
                    )
                    unlockError?.let { error ->
                        Text(error, color = dangerColor, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !busy && unlockPassphrase.isNotEmpty(),
                    onClick = {
                        val chars = unlockPassphrase.toCharArray()
                        busy = true
                        unlockError = null
                        scope.launch {
                            try {
                                when (val result = manager.decryptInspected(rawPayload, chars)) {
                                    is BackupInspectResult.Plain -> {
                                        encryptedPayloadPending = null
                                        unlockPassphrase = ""
                                        restorePreview = PendingRestorePreview(result.envelope, result.summary)
                                        restoreSections = result.envelope.includedSections
                                            .filter { it.defaultIncluded }
                                            .toSet()
                                        restoreMode = RestoreMode.MERGE
                                    }
                                    is BackupInspectResult.Failure -> {
                                        unlockError = result.error.message
                                    }
                                    is BackupInspectResult.Encrypted -> {
                                        unlockError = "Backup could not be decrypted."
                                    }
                                }
                            } finally {
                                chars.fill('\u0000')
                                busy = false
                            }
                        }
                    }
                ) {
                    Text("Unlock", color = tokens.accent, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !busy,
                    onClick = {
                        encryptedPayloadPending = null
                        unlockPassphrase = ""
                        unlockError = null
                    }
                ) {
                    Text("Cancel", color = tokens.secondaryText)
                }
            }
        )
    }

    restorePreview?.let { preview ->
        val summary = preview.summary
        val availableSections = preview.envelope.includedSections
        AlertDialog(
            onDismissRequest = { if (!busy) restorePreview = null },
            containerColor = tokens.dialogBackground,
            title = { Text("Restore Backup", color = tokens.primaryText, fontWeight = FontWeight.SemiBold) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = buildString {
                            append("Created ${formatBackupDate(summary.createdAt)}")
                            if (summary.appVersion.isNotBlank()) append(" · v${summary.appVersion}")
                            append(" · Schema ${summary.schemaVersion}")
                            if (summary.encrypted) append(" · Encrypted")
                        },
                        color = tokens.secondaryText,
                        fontSize = 12.5.sp
                    )
                    if (summary.warnings.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(dangerColor.copy(alpha = 0.12f))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            summary.warnings.forEach { warning ->
                                Row(verticalAlignment = Alignment.Top) {
                                    Icon(
                                        Icons.Rounded.Warning,
                                        contentDescription = null,
                                        tint = dangerColor,
                                        modifier = Modifier.size(15.dp).padding(top = 2.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(warning, color = tokens.primaryText, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = restoreMode == RestoreMode.MERGE,
                            onClick = { restoreMode = RestoreMode.MERGE },
                            label = { Text("Merge") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = tokens.accent,
                                selectedLabelColor = tokens.onAccent
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                        FilterChip(
                            selected = restoreMode == RestoreMode.REPLACE,
                            onClick = { restoreMode = RestoreMode.REPLACE },
                            label = { Text("Replace") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = dangerColor,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                    Text(
                        text = if (restoreMode == RestoreMode.MERGE) {
                            "Merge keeps existing items and adds missing ones from the backup."
                        } else {
                            "Replace overwrites selected sections with the contents of this backup."
                        },
                        color = if (restoreMode == RestoreMode.REPLACE) dangerColor else tokens.secondaryText,
                        fontSize = 12.sp
                    )
                    HorizontalDivider(color = tokens.divider)
                    BackupSection.entries.filter { it in availableSections }.forEach { section ->
                        val checked = section in restoreSections
                        val itemCount = summary.sectionCounts[section] ?: 0
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable(role = Role.Checkbox) {
                                    restoreSections = if (checked) restoreSections - section else restoreSections + section
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    restoreSections = if (isChecked) restoreSections + section else restoreSections - section
                                },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = if (restoreMode == RestoreMode.REPLACE) dangerColor else tokens.accent,
                                    checkmarkColor = Color.White
                                )
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = section.label,
                                    color = tokens.primaryText,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "$itemCount items",
                                    color = tokens.secondaryText,
                                    fontSize = 11.5.sp
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !busy && restoreSections.isNotEmpty(),
                    onClick = {
                        val chosenSections = restoreSections
                        val chosenMode = restoreMode
                        busy = true
                        scope.launch {
                            try {
                                val result = manager.restoreEnvelope(preview.envelope, chosenSections, chosenMode)
                                restorePreview = null
                                onRestored(result.restoredSections)
                                val allRestored = result.restoredSections.size == chosenSections.size
                                val noneRestored = result.restoredSections.isEmpty()
                                statusBanner = StatusBanner(
                                    message = when {
                                        noneRestored && result.warnings.isNotEmpty() ->
                                            "Restore failed. No sections were updated."
                                        !allRestored ->
                                            "Partially restored ${result.itemsRestored} items across ${result.restoredSections.size} of ${chosenSections.size} sections."
                                        else ->
                                            "Restored ${result.itemsRestored} items across ${result.restoredSections.size} sections."
                                    },
                                    isError = !allRestored || (noneRestored && result.warnings.isNotEmpty()),
                                    details = result.warnings
                                )
                            } finally {
                                busy = false
                            }
                        }
                    }
                ) {
                    Text(
                        text = if (restoreMode == RestoreMode.REPLACE) "Replace & Restore" else "Merge & Restore",
                        color = if (restoreMode == RestoreMode.REPLACE) dangerColor else tokens.accent,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            dismissButton = {
                TextButton(enabled = !busy, onClick = { restorePreview = null }) {
                    Text("Cancel", color = tokens.secondaryText)
                }
            }
        )
    }

    if (showExportPlaylistPicker) {
        AlertDialog(
            onDismissRequest = { showExportPlaylistPicker = false },
            containerColor = tokens.dialogBackground,
            title = { Text("Export Playlist", color = tokens.primaryText, fontWeight = FontWeight.SemiBold) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    exportablePlaylists.forEach { name ->
                        OutlinedButton(
                            onClick = {
                                showExportPlaylistPicker = false
                                pendingExportPlaylist = name
                                exportM3uLauncher.launch("${sanitizeFileName(name)}.m3u8")
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text(
                                text = name,
                                color = tokens.primaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showExportPlaylistPicker = false }) {
                    Text("Cancel", color = tokens.secondaryText)
                }
            }
        )
    }
}

private fun formatBackupDate(timestampMs: Long): String =
    SimpleDateFormat("MMM d, yyyy · h:mm a", Locale.getDefault()).format(Date(timestampMs))

private fun sanitizeFileName(name: String): String =
    name.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_").trim().ifBlank { "playlist" }.take(64)
