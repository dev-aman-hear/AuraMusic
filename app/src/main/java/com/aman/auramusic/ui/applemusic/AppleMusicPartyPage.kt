package com.aman.auramusic.ui.applemusic

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import com.aman.auramusic.party.LocalPartyServer
import com.aman.auramusic.party.PartyConnectionMode
import com.aman.auramusic.party.PartyPlayback
import com.aman.auramusic.party.PartyQrHelper
import com.aman.auramusic.party.PartyRole
import com.aman.auramusic.party.PartySession
import com.aman.auramusic.party.PartySongRequest
import com.aman.auramusic.party.PartyUiState
import com.aman.auramusic.party.ScannedParty
import com.aman.auramusic.ui.theme.engine.ThemeProvider
import com.aman.auramusic.ui.theme.engine.ThemeTokens
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AppleMusicPartyPage(
    partyState: PartyUiState,
    isOnlineConfigured: Boolean,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onStartDiscovery: () -> Unit,
    onStopDiscovery: () -> Unit,
    onCreateParty: (mode: PartyConnectionMode, displayName: String) -> Unit,
    onJoinParty: (mode: PartyConnectionMode, hostAddress: String, pairingCode: String, displayName: String) -> Unit,
    onLeaveParty: () -> Unit,
    onRequestSong: (title: String, artist: String) -> Unit,
    onRespondRequest: (PartySongRequest, Boolean) -> Unit,
    onSyncCurrentSong: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val tokens = ThemeProvider.tokens
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var copiedCode by remember { mutableStateOf(false) }
    var showQrDialog by remember { mutableStateOf(false) }
    var selectedMode by remember { mutableStateOf(PartyConnectionMode.LOCAL_WIFI) }
    var displayName by remember { mutableStateOf("Aura Listener") }
    var hostIp by remember { mutableStateOf("") }
    var pairingCode by remember { mutableStateOf("") }
    var reqTitle by remember { mutableStateOf("") }
    var reqArtist by remember { mutableStateOf("") }

    LaunchedEffect(copiedCode) {
        if (copiedCode) {
            delay(2000L)
            copiedCode = false
        }
    }

    fun handleScannedQr(raw: String) {
        when (val parsed = PartyQrHelper.parsePartyQr(raw)) {
            is ScannedParty.Local -> {
                selectedMode = PartyConnectionMode.LOCAL_WIFI
                hostIp = parsed.host
                pairingCode = parsed.code
                onJoinParty(PartyConnectionMode.LOCAL_WIFI, parsed.host, parsed.code, displayName.trim().ifBlank { "Aura Listener" })
            }
            is ScannedParty.Internet -> {
                selectedMode = PartyConnectionMode.INTERNET
                pairingCode = parsed.code
                onJoinParty(PartyConnectionMode.INTERNET, "", parsed.code, displayName.trim().ifBlank { "Aura Listener" })
            }
            null -> Toast.makeText(context, "Not a valid Aura Party QR code", Toast.LENGTH_SHORT).show()
        }
    }

    val qrScannerLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
        val contents = result.contents
        if (!contents.isNullOrBlank()) handleScannedQr(contents)
    }

    fun launchScanner() {
        val options = ScanOptions()
            .setDesiredBarcodeFormats(ScanOptions.QR_CODE)
            .setPrompt("Scan an Aura Party QR code")
            .setBeepEnabled(false)
            .setOrientationLocked(true)
        runCatching { qrScannerLauncher.launch(options) }
            .onFailure { Toast.makeText(context, "Camera scanner unavailable", Toast.LENGTH_SHORT).show() }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) launchScanner()
        else Toast.makeText(context, "Camera permission is needed to scan QR codes", Toast.LENGTH_SHORT).show()
    }

    fun requestQrScan() {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) launchScanner() else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
    }

    val galleryQrLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val decoded = withContext(Dispatchers.IO) { PartyQrHelper.decodeQrFromUri(context, uri) }
                if (!decoded.isNullOrBlank()) handleScannedQr(decoded)
                else Toast.makeText(context, "No QR code found in that image", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val session = partyState.session
    DisposableEffect(selectedMode, session?.partyId) {
        if (selectedMode == PartyConnectionMode.LOCAL_WIFI && session == null) {
            onStartDiscovery()
        }
        onDispose { onStopDiscovery() }
    }

    if (showQrDialog && session != null) {
        PartyQrDialog(
            session = session,
            tokens = tokens,
            onDismiss = { showQrDialog = false }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(tokens.background)
            .statusBarsPadding()
            .imePadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(tokens.cardBackground)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = tokens.primaryText,
                    modifier = Modifier.size(21.dp)
                )
            }
            Text(
                text = "Party Mode",
                color = tokens.primaryText,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.3).sp,
                modifier = Modifier.weight(1f)
            )
            if (session != null) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0xFFFF3B30).copy(alpha = 0.14f))
                        .clickable(onClick = onLeaveParty)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Leave",
                        color = Color(0xFFFF3B30),
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 4.dp,
                bottom = contentPadding.calculateBottomPadding() + 28.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item("error") {
                AnimatedVisibility(
                    visible = !partyState.error.isNullOrBlank(),
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFFFF453A).copy(alpha = 0.13f))
                            .border(0.8.dp, Color(0xFFFF453A).copy(alpha = 0.28f), RoundedCornerShape(16.dp))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = Color(0xFFFF453A), modifier = Modifier.size(19.dp))
                        Text(
                            text = partyState.error.orEmpty(),
                            color = Color(0xFFFF453A),
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (session == null) {
                item("hero") {
                    PartySetupHeroCard(
                        selectedMode = selectedMode,
                        connecting = partyState.connecting,
                        nearbyCount = partyState.discoveredParties.size,
                        tokens = tokens
                    )
                }

                item("mode_switcher") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PartyModeSegmentedSwitch(
                            selectedMode = selectedMode,
                            tokens = tokens,
                            onSelect = { selectedMode = it }
                        )
                        Text(
                            text = if (selectedMode == PartyConnectionMode.LOCAL_WIFI) {
                                "Best for rooms on the same Wi-Fi or hotspot. No internet server required for pairing."
                            } else {
                                "Sync listening across the internet. Online tracks only (YouTube Music & JioSaavn)."
                            },
                            color = tokens.secondaryText,
                            fontSize = 12.5.sp,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                    }
                }

                item("host_card") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AuraMusicSectionLabel("HOST A SESSION", tokens)
                        AuraMusicSettingsCard(tokens) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                PartyInputField(
                                    value = displayName,
                                    onValueChange = { displayName = it },
                                    placeholder = "Your display name",
                                    leadingIcon = Icons.Rounded.Person,
                                    tokens = tokens,
                                    capitalization = KeyboardCapitalization.Words
                                )
                                if (selectedMode == PartyConnectionMode.INTERNET && !isOnlineConfigured) {
                                    Text(
                                        text = "Internet backend is not configured. Switch to Local Wi-Fi to host on your network.",
                                        color = tokens.secondaryText,
                                        fontSize = 12.5.sp,
                                        modifier = Modifier.padding(horizontal = 4.dp)
                                    )
                                }
                                PartyPrimaryButton(
                                    label = if (selectedMode == PartyConnectionMode.LOCAL_WIFI) "Start Local Wi-Fi Party" else "Start Internet Party",
                                    icon = Icons.Rounded.Groups,
                                    loading = partyState.connecting,
                                    enabled = !partyState.connecting && (selectedMode == PartyConnectionMode.LOCAL_WIFI || isOnlineConfigured),
                                    tokens = tokens,
                                    onClick = { onCreateParty(selectedMode, displayName.trim().ifBlank { "Aura Listener" }) }
                                )
                            }
                        }
                    }
                }

                item("join_card") {
                    val canJoin = !partyState.connecting &&
                        pairingCode.trim().length >= 4 &&
                        (selectedMode == PartyConnectionMode.INTERNET || hostIp.trim().isNotBlank())
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AuraMusicSectionLabel("JOIN A SESSION", tokens)
                        AuraMusicSettingsCard(tokens) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (selectedMode == PartyConnectionMode.LOCAL_WIFI) {
                                    PartyInputField(
                                        value = hostIp,
                                        onValueChange = { hostIp = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ':' } },
                                        placeholder = "Host IP (e.g. 192.168.1.24)",
                                        leadingIcon = Icons.Rounded.Wifi,
                                        tokens = tokens,
                                        keyboardType = KeyboardType.Decimal
                                    )
                                }
                                PartyInputField(
                                    value = pairingCode,
                                    onValueChange = { pairingCode = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(12) },
                                    placeholder = "Party code",
                                    leadingIcon = Icons.Rounded.QrCode2,
                                    tokens = tokens,
                                    capitalization = KeyboardCapitalization.Characters
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    PartySecondaryButton(
                                        label = "Scan QR",
                                        icon = Icons.Rounded.QrCodeScanner,
                                        tokens = tokens,
                                        modifier = Modifier.weight(1f),
                                        onClick = ::requestQrScan
                                    )
                                    PartySecondaryButton(
                                        label = "From Gallery",
                                        icon = Icons.Rounded.PhotoLibrary,
                                        tokens = tokens,
                                        modifier = Modifier.weight(1f),
                                        onClick = { galleryQrLauncher.launch("image/*") }
                                    )
                                }
                                Spacer(Modifier.height(2.dp))
                                PartyPrimaryButton(
                                    label = "Join Party",
                                    icon = if (selectedMode == PartyConnectionMode.LOCAL_WIFI) Icons.Rounded.Wifi else Icons.Rounded.Public,
                                    loading = partyState.connecting,
                                    enabled = canJoin,
                                    tokens = tokens,
                                    tinted = true,
                                    onClick = {
                                        onJoinParty(
                                            selectedMode,
                                            hostIp.trim(),
                                            pairingCode.trim(),
                                            displayName.trim().ifBlank { "Aura Listener" }
                                        )
                                    }
                                )
                            }
                        }
                    }
                }

                if (selectedMode == PartyConnectionMode.LOCAL_WIFI) {
                    item("nearby_section") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(end = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AuraMusicSectionLabel("NEARBY PARTIES", tokens)
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable {
                                            onStopDiscovery()
                                            onStartDiscovery()
                                        }
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = tokens.accent, modifier = Modifier.size(15.dp))
                                    Text("Rescan", color = tokens.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            AuraMusicSettingsCard(tokens) {
                                if (partyState.discoveredParties.isEmpty()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = tokens.accent
                                        )
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text("Looking for nearby parties…", color = tokens.primaryText, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
                                            Text("Keep both devices on the same Wi-Fi or hotspot.", color = tokens.secondaryText, fontSize = 12.5.sp)
                                        }
                                    }
                                } else {
                                    partyState.discoveredParties.forEachIndexed { index, nearby ->
                                        if (index > 0) HorizontalDivider(Modifier.padding(start = 58.dp), color = tokens.divider)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    hostIp = nearby.hostAddress
                                                    pairingCode = nearby.pairingCode
                                                    onJoinParty(
                                                        PartyConnectionMode.LOCAL_WIFI,
                                                        nearby.hostAddress,
                                                        nearby.pairingCode,
                                                        displayName.trim().ifBlank { "Aura Listener" }
                                                    )
                                                }
                                                .padding(horizontal = 16.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            AuraMusicSettingsGlyph(Icons.Rounded.Wifi, Color(0xFF32ADE6))
                                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    text = nearby.displayName.ifBlank { nearby.serviceName },
                                                    color = tokens.primaryText,
                                                    fontSize = 15.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${nearby.hostAddress} · Code ${nearby.pairingCode}",
                                                    color = tokens.secondaryText,
                                                    fontSize = 12.5.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(tokens.accent.copy(alpha = 0.14f))
                                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                            ) {
                                                Text("Join", color = tokens.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                item("session_hero") {
                    PartyActiveSessionCard(
                        session = session,
                        connected = partyState.connected,
                        connecting = partyState.connecting,
                        members = partyState.members,
                        status = partyState.status,
                        copiedCode = copiedCode,
                        tokens = tokens,
                        onCopy = {
                            val text = sharePayload(session)
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Aura Party invite", text))
                            copiedCode = true
                            Toast.makeText(context, "Party details copied", Toast.LENGTH_SHORT).show()
                        },
                        onShare = {
                            val send = Intent(Intent.ACTION_SEND)
                                .setType("text/plain")
                                .putExtra(Intent.EXTRA_TEXT, "Join my Aura Music party!\n${sharePayload(session)}")
                            runCatching { context.startActivity(Intent.createChooser(send, "Share Party")) }
                        },
                        onShowQr = { showQrDialog = true }
                    )
                }

                item("now_playing") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AuraMusicSectionLabel("NOW PLAYING", tokens)
                        PartyNowPlayingCard(
                            playback = partyState.playback,
                            isHost = session.role == PartyRole.HOST,
                            tokens = tokens,
                            onSyncCurrentSong = onSyncCurrentSong
                        )
                    }
                }

                if (!partyState.decisionMessage.isNullOrBlank()) {
                    item("decision") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(tokens.cardBackground)
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(18.dp))
                            Text(partyState.decisionMessage, color = tokens.primaryText, fontSize = 13.5.sp)
                        }
                    }
                }

                if (session.role == PartyRole.GUEST) {
                    item("guest_request") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            AuraMusicSectionLabel("REQUEST A SONG", tokens)
                            AuraMusicSettingsCard(tokens) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    PartyInputField(
                                        value = reqTitle,
                                        onValueChange = { reqTitle = it },
                                        placeholder = "Song title",
                                        leadingIcon = Icons.Rounded.PlayArrow,
                                        tokens = tokens,
                                        capitalization = KeyboardCapitalization.Words
                                    )
                                    PartyInputField(
                                        value = reqArtist,
                                        onValueChange = { reqArtist = it },
                                        placeholder = "Artist (optional)",
                                        leadingIcon = Icons.Rounded.Person,
                                        tokens = tokens,
                                        capitalization = KeyboardCapitalization.Words
                                    )
                                    PartyPrimaryButton(
                                        label = "Send Request",
                                        icon = Icons.AutoMirrored.Rounded.Send,
                                        loading = false,
                                        enabled = reqTitle.isNotBlank(),
                                        tokens = tokens,
                                        onClick = {
                                            onRequestSong(reqTitle.trim(), reqArtist.trim().ifBlank { "YouTube Music" })
                                            reqTitle = ""
                                            reqArtist = ""
                                            Toast.makeText(context, "Request sent to host", Toast.LENGTH_SHORT).show()
                                        }
                                    )
                                }
                            }
                        }
                    }
                } else {
                    item("host_requests") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            AuraMusicSectionLabel(
                                if (partyState.requests.isEmpty()) "SONG REQUESTS" else "SONG REQUESTS (${partyState.requests.size})",
                                tokens
                            )
                            AuraMusicSettingsCard(tokens) {
                                if (partyState.requests.isEmpty()) {
                                    Text(
                                        text = "No requests yet. Guests can suggest online songs to play next.",
                                        color = tokens.secondaryText,
                                        fontSize = 13.5.sp,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)
                                    )
                                } else {
                                    partyState.requests.forEachIndexed { index, req ->
                                        if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = tokens.divider)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    text = req.title,
                                                    color = tokens.primaryText,
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${req.artist} · ${req.requester.ifBlank { "Guest" }}",
                                                    color = tokens.secondaryText,
                                                    fontSize = 12.5.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(0xFF34C759).copy(alpha = 0.16f))
                                                    .clickable { onRespondRequest(req, true) },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(Icons.Rounded.Check, contentDescription = "Approve", tint = Color(0xFF34C759), modifier = Modifier.size(18.dp))
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(0xFFFF453A).copy(alpha = 0.14f))
                                                    .clickable { onRespondRequest(req, false) },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(Icons.Rounded.Close, contentDescription = "Decline", tint = Color(0xFFFF453A), modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PartySetupHeroCard(
    selectedMode: PartyConnectionMode,
    connecting: Boolean,
    nearbyCount: Int,
    tokens: ThemeTokens
) {
    val shape = RoundedCornerShape(26.dp)
    val pulse by rememberInfiniteTransition(label = "party_pulse").animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "party_dot_alpha"
    )
    val statusText = when {
        connecting -> "Connecting…"
        selectedMode == PartyConnectionMode.LOCAL_WIFI && nearbyCount > 0 -> "$nearbyCount nearby ${if (nearbyCount == 1) "party" else "parties"}"
        selectedMode == PartyConnectionMode.LOCAL_WIFI -> "Scanning Wi-Fi"
        else -> "Ready online"
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF101829), Color(0xFF17132B), Color(0xFF10202C))
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.13f), shape)
            .padding(22.dp)
    ) {
        Box(
            modifier = Modifier
                .size(140.dp)
                .align(Alignment.TopEnd)
                .background(
                    Brush.radialGradient(
                        listOf(Color(0xFF32ADE6).copy(alpha = 0.30f), Color.Transparent)
                    )
                )
        )
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.linearGradient(listOf(Color(0xFF32ADE6), tokens.accent))
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Groups, contentDescription = null, tint = Color.White, modifier = Modifier.size(25.dp))
                }
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .padding(horizontal = 11.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(
                                (if (connecting) Color(0xFFFFD60A) else Color(0xFF30D158)).copy(alpha = pulse)
                            )
                    )
                    Text(statusText, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "Aura Connect",
                    color = Color.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp
                )
                Text(
                    text = "Listen together in sync. Metadata and controls are shared; each device plays the track.",
                    color = Color.White.copy(alpha = 0.70f),
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
            }
        }
    }
}

@Composable
private fun PartyActiveSessionCard(
    session: PartySession,
    connected: Boolean,
    connecting: Boolean,
    members: Int,
    status: String,
    copiedCode: Boolean,
    tokens: ThemeTokens,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onShowQr: () -> Unit
) {
    val shape = RoundedCornerShape(26.dp)
    val dotColor = when {
        connected -> Color(0xFF30D158)
        connecting -> Color(0xFFFFD60A)
        else -> Color(0xFFFF453A)
    }
    val spacedCode = remember(session.pairingCode) {
        session.pairingCode.uppercase().toCharArray().joinToString(" ")
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF11192A), Color(0xFF1B1330), Color(0xFF10222E))
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.14f), shape)
            .padding(20.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    HeroChip(
                        text = if (session.role == PartyRole.HOST) "HOST" else "GUEST",
                        background = tokens.accent.copy(alpha = 0.28f),
                        textColor = Color.White
                    )
                    HeroChip(
                        text = if (session.connectionMode == PartyConnectionMode.LOCAL_WIFI) "WI-FI" else "INTERNET",
                        background = Color.White.copy(alpha = 0.12f),
                        textColor = Color.White.copy(alpha = 0.88f)
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(dotColor))
                    Text(
                        text = "$members listening",
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("PARTY CODE", color = Color.White.copy(alpha = 0.55f), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.4.sp)
                Text(
                    text = spacedCode,
                    color = Color.White,
                    fontSize = 31.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                    textAlign = TextAlign.Center
                )
                if (session.connectionMode == PartyConnectionMode.LOCAL_WIFI && !session.hostAddress.isNullOrBlank()) {
                    Text(
                        text = "${session.hostAddress}:${LocalPartyServer.DEFAULT_PORT}",
                        color = Color.White.copy(alpha = 0.68f),
                        fontSize = 13.sp
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HeroActionButton(
                    icon = if (copiedCode) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                    label = if (copiedCode) "Copied" else "Copy",
                    modifier = Modifier.weight(1f),
                    onClick = onCopy
                )
                HeroActionButton(
                    icon = Icons.Rounded.QrCode2,
                    label = "QR Code",
                    modifier = Modifier.weight(1f),
                    onClick = onShowQr
                )
                HeroActionButton(
                    icon = Icons.Rounded.Share,
                    label = "Share",
                    modifier = Modifier.weight(1f),
                    onClick = onShare
                )
            }

            Text(
                text = status,
                color = Color.White.copy(alpha = 0.64f),
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PartyNowPlayingCard(
    playback: PartyPlayback?,
    isHost: Boolean,
    tokens: ThemeTokens,
    onSyncCurrentSong: () -> Unit
) {
    AuraMusicSettingsCard(tokens) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (playback != null && playback.title.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    EmptyArtworkPlaceholder(
                        modifier = Modifier.size(52.dp),
                        artworkUrl = playback.artworkUrl,
                        cornerRadius = 12.dp,
                        iconSize = 24.dp
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = playback.title,
                            color = tokens.primaryText,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = playback.artist,
                            color = tokens.secondaryText,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (playback.isPlaying) tokens.accent.copy(alpha = 0.14f) else tokens.divider.copy(alpha = 0.6f))
                            .padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = if (playback.isPlaying) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            contentDescription = null,
                            tint = if (playback.isPlaying) tokens.accent else tokens.secondaryText,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (playback.isPlaying) "Live" else "Paused",
                            color = if (playback.isPlaying) tokens.accent else tokens.secondaryText,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            } else {
                Text(
                    text = if (isHost) "Play an online song on YouTube Music or JioSaavn, then tap Sync." else "Waiting for the host to start a song…",
                    color = tokens.secondaryText,
                    fontSize = 13.5.sp
                )
            }

            if (isHost) {
                PartySecondaryButton(
                    label = "Sync Current Track",
                    icon = Icons.Rounded.Sync,
                    tokens = tokens,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onSyncCurrentSong
                )
            }
        }
    }
}

@Composable
private fun PartyModeSegmentedSwitch(
    selectedMode: PartyConnectionMode,
    tokens: ThemeTokens,
    onSelect: (PartyConnectionMode) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(tokens.cardBackground)
            .padding(5.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        val modes = listOf(
            Triple(PartyConnectionMode.LOCAL_WIFI, "Local Wi-Fi", Icons.Rounded.Wifi),
            Triple(PartyConnectionMode.INTERNET, "Internet", Icons.Rounded.Public)
        )
        modes.forEach { (mode, label, icon) ->
            val active = selectedMode == mode
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (active) tokens.accent.copy(alpha = 0.16f) else Color.Transparent)
                    .clickable { onSelect(mode) }
                    .padding(vertical = 11.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (active) tokens.accent else tokens.secondaryText,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = label,
                    color = if (active) tokens.accent else tokens.secondaryText,
                    fontSize = 14.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun PartyInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    leadingIcon: ImageVector,
    tokens: ThemeTokens,
    keyboardType: KeyboardType = KeyboardType.Text,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.None
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(tokens.background.copy(alpha = 0.72f))
            .border(0.7.dp, tokens.divider, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(leadingIcon, contentDescription = null, tint = tokens.secondaryText, modifier = Modifier.size(18.dp))
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) {
                Text(placeholder, color = tokens.tertiaryText, fontSize = 14.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(color = tokens.primaryText, fontSize = 15.sp, fontWeight = FontWeight.Medium),
                cursorBrush = SolidColor(tokens.accent),
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType, capitalization = capitalization),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (value.isNotEmpty()) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Clear",
                tint = tokens.tertiaryText,
                modifier = Modifier.size(17.dp).clickable { onValueChange("") }
            )
        }
    }
}

@Composable
private fun PartyPrimaryButton(
    label: String,
    icon: ImageVector,
    loading: Boolean,
    enabled: Boolean,
    tokens: ThemeTokens,
    tinted: Boolean = false,
    onClick: () -> Unit
) {
    val bg = when {
        !enabled -> tokens.divider
        tinted -> tokens.accent.copy(alpha = 0.16f)
        else -> tokens.accent
    }
    val fg = when {
        !enabled -> tokens.tertiaryText
        tinted -> tokens.accent
        else -> tokens.onAccent
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .clickable(enabled = enabled, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (loading) {
            CircularProgressIndicator(color = fg, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
        } else {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(8.dp))
            Text(label, color = fg, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun PartySecondaryButton(
    label: String,
    icon: ImageVector,
    tokens: ThemeTokens,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(tokens.background.copy(alpha = 0.72f))
            .border(0.7.dp, tokens.divider, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tokens.primaryText, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = tokens.primaryText, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun HeroChip(text: String, background: Color, textColor: Color) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(background)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(text, color = textColor, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
    }
}

@Composable
private fun HeroActionButton(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.14f))
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(5.dp))
        Text(label, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun PartyQrDialog(
    session: PartySession,
    tokens: ThemeTokens,
    onDismiss: () -> Unit
) {
    val qrPayload = remember(session.connectionMode, session.hostAddress, session.pairingCode) {
        if (session.connectionMode == PartyConnectionMode.LOCAL_WIFI && !session.hostAddress.isNullOrBlank()) {
            PartyQrHelper.createLocalPayload(session.hostAddress, LocalPartyServer.DEFAULT_PORT, session.pairingCode)
        } else {
            PartyQrHelper.createInternetPayload(session.pairingCode)
        }
    }
    val qrBitmap by produceState<Bitmap?>(initialValue = null, qrPayload) {
        value = withContext(Dispatchers.Default) {
            PartyQrHelper.generateQrBitmap(qrPayload, sizePx = 640)
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(tokens.cardBackground)
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Scan to Join Party", color = tokens.primaryText, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Box(
                modifier = Modifier
                    .size(216.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.White)
                    .padding(10.dp),
                contentAlignment = Alignment.Center
            ) {
                val bmp = qrBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Party QR code",
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    CircularProgressIndicator(color = Color.Black, strokeWidth = 2.dp)
                }
            }
            Text(
                text = session.pairingCode.uppercase().toCharArray().joinToString(" "),
                color = tokens.primaryText,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp
            )
            if (session.connectionMode == PartyConnectionMode.LOCAL_WIFI && !session.hostAddress.isNullOrBlank()) {
                Text(
                    text = "${session.hostAddress}:${LocalPartyServer.DEFAULT_PORT}",
                    color = tokens.secondaryText,
                    fontSize = 13.sp
                )
            }
            TextButton(onClick = onDismiss) {
                Text("Done", color = tokens.accent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

private fun sharePayload(session: PartySession): String =
    if (session.connectionMode == PartyConnectionMode.LOCAL_WIFI && !session.hostAddress.isNullOrBlank()) {
        "Host: ${session.hostAddress}:${LocalPartyServer.DEFAULT_PORT} | Code: ${session.pairingCode}"
    } else {
        "Party Code: ${session.pairingCode}"
    }
