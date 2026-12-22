package com.aman.auramusic.ui.applemusic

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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aman.auramusic.party.PartyConnectionMode
import com.aman.auramusic.party.PartyRole
import com.aman.auramusic.party.PartySongRequest
import com.aman.auramusic.party.PartyUiState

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
    val clipboard = LocalClipboardManager.current
    var copiedCode by remember { mutableStateOf(false) }
    var selectedMode by remember { mutableStateOf(PartyConnectionMode.LOCAL_WIFI) }
    var displayName by remember { mutableStateOf("Aura Listener") }
    var hostIp by remember { mutableStateOf("") }
    var pairingCode by remember { mutableStateOf("") }
    var reqTitle by remember { mutableStateOf("") }
    var reqArtist by remember { mutableStateOf("") }

    DisposableEffect(selectedMode) {
        if (selectedMode == PartyConnectionMode.LOCAL_WIFI && partyState.session == null) {
            onStartDiscovery()
        }
        onDispose { onStopDiscovery() }
    }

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
        verticalArrangement = Arrangement.spacedBy(16.dp)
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
                if (partyState.connected) {
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(18.dp),
                        darkTint = false,
                        elevation = 0.dp,
                        modifier = Modifier.clickable { onLeaveParty() }
                    ) {
                        Text(
                            text = "Leave Party",
                            color = AppleMusicTokens.AccentPink,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }

        item {
            Column {
                Text(
                    text = "Party Mode",
                    color = AppleMusicTokens.TextPrimary,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = partyState.status,
                    color = AppleMusicTokens.TextSecondary,
                    fontSize = 14.sp
                )
            }
        }

        if (!partyState.error.isNullOrBlank()) {
            item {
                LiquidGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    darkTint = true,
                    elevation = 0.dp
                ) {
                    Text(
                        text = partyState.error,
                        color = Color(0xFFFF6B6B),
                        fontSize = 13.5.sp,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }

        val session = partyState.session
        if (session == null) {
            // Mode Switcher: Offline (Local Wi-Fi / Hotspot) vs Online (Internet)
            item {
                LiquidGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    darkTint = true,
                    elevation = 0.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(6.dp),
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
                                    .background(if (active) AppleMusicTokens.AccentPink.copy(alpha = 0.22f) else Color.Transparent)
                                    .clickable { selectedMode = mode }
                                    .padding(vertical = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = if (active) AppleMusicTokens.AccentPink else AppleMusicTokens.TextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = label,
                                    color = if (active) AppleMusicTokens.AccentPink else AppleMusicTokens.TextSecondary,
                                    fontSize = 13.5.sp,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }

            // Host / Join Controls
            item {
                LiquidGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    darkTint = true,
                    elevation = 0.dp
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = displayName,
                            onValueChange = { displayName = it },
                            label = { Text("Your Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (selectedMode == PartyConnectionMode.INTERNET && !isOnlineConfigured) {
                            Text(
                                text = "Internet Party backend URL is not configured; Local Wi-Fi mode works on the same network (online tracks only).",
                                color = AppleMusicTokens.TextTertiary,
                                fontSize = 12.5.sp
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .clip(RoundedCornerShape(23.dp))
                                .background(Color.White)
                                .clickable(enabled = !partyState.connecting) {
                                    onCreateParty(selectedMode, displayName)
                                },
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (partyState.connecting) {
                                CircularProgressIndicator(color = Color.Black, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Rounded.Groups, contentDescription = null, tint = Color.Black, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (selectedMode == PartyConnectionMode.LOCAL_WIFI) "Host Local Wi-Fi Party" else "Host Internet Party",
                                    color = Color.Black,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            // Join Existing Party
            item {
                LiquidGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    darkTint = true,
                    elevation = 0.dp
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Join a Party",
                            color = AppleMusicTokens.TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (selectedMode == PartyConnectionMode.LOCAL_WIFI) {
                            OutlinedTextField(
                                value = hostIp,
                                onValueChange = { hostIp = it },
                                label = { Text("Host IP (e.g. 192.168.x.x)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        OutlinedTextField(
                            value = pairingCode,
                            onValueChange = { pairingCode = it.uppercase() },
                            label = { Text("Party Code") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        LiquidGlassSurface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .clickable(enabled = !partyState.connecting) {
                                    onJoinParty(selectedMode, hostIp, pairingCode, displayName)
                                },
                            shape = RoundedCornerShape(22.dp),
                            darkTint = false,
                            elevation = 0.dp
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("Join Party", color = AppleMusicTokens.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            // Nearby Offline Parties
            if (selectedMode == PartyConnectionMode.LOCAL_WIFI && partyState.discoveredParties.isNotEmpty()) {
                item {
                    Text(
                        text = "Nearby Parties",
                        color = AppleMusicTokens.TextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(partyState.discoveredParties) { nearby ->
                    LiquidGlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                hostIp = nearby.hostAddress
                                pairingCode = nearby.pairingCode
                                onJoinParty(PartyConnectionMode.LOCAL_WIFI, nearby.hostAddress, nearby.pairingCode, displayName)
                            },
                        shape = RoundedCornerShape(16.dp),
                        darkTint = true,
                        elevation = 0.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(nearby.displayName.ifBlank { nearby.serviceName }, color = AppleMusicTokens.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                Text("${nearby.hostAddress} • Code ${nearby.pairingCode}", color = AppleMusicTokens.TextSecondary, fontSize = 12.5.sp)
                            }
                            Text("Join", color = AppleMusicTokens.AccentPink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        } else {
            // Active Party Session
            item {
                LiquidGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    darkTint = true,
                    elevation = 0.dp
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (session.role == PartyRole.HOST) "Hosting Party" else "Joined Party",
                                color = AppleMusicTokens.AccentPink,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${partyState.members} listening",
                                color = AppleMusicTokens.TextSecondary,
                                fontSize = 13.sp
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Code: ${session.pairingCode}",
                                color = AppleMusicTokens.TextPrimary,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Bold
                            )
                            GlassIconButton(
                                icon = if (copiedCode) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                contentDescription = "Copy Code",
                                onClick = {
                                    val share = if (!session.hostAddress.isNullOrBlank()) {
                                        "${session.hostAddress} | Code: ${session.pairingCode}"
                                    } else {
                                        session.pairingCode
                                    }
                                    clipboard.setText(AnnotatedString(share))
                                    copiedCode = true
                                },
                                size = 34.dp,
                                iconSize = 18.dp,
                                tint = if (copiedCode) AppleMusicTokens.AccentPink else AppleMusicTokens.TextPrimary
                            )
                        }
                        if (session.connectionMode == PartyConnectionMode.LOCAL_WIFI && !session.hostAddress.isNullOrBlank()) {
                            Text(
                                text = "Host IP: ${session.hostAddress}",
                                color = AppleMusicTokens.TextSecondary,
                                fontSize = 13.5.sp
                            )
                        }
                        if (session.role == PartyRole.HOST) {
                            Spacer(modifier = Modifier.height(4.dp))
                            LiquidGlassSurface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(40.dp)
                                    .clickable { onSyncCurrentSong() },
                                shape = RoundedCornerShape(20.dp),
                                darkTint = false,
                                elevation = 0.dp
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Sync, contentDescription = null, tint = AppleMusicTokens.TextPrimary, modifier = Modifier.size(17.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Sync Current Track", color = AppleMusicTokens.TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }

            partyState.playback?.takeIf { it.title.isNotBlank() }?.let { pb ->
                item {
                    LiquidGlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        darkTint = true,
                        elevation = 0.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            EmptyArtworkPlaceholder(
                                modifier = Modifier.size(52.dp),
                                artworkUrl = pb.artworkUrl,
                                cornerRadius = 10.dp,
                                iconSize = 24.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(pb.title, color = AppleMusicTokens.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${pb.artist} • ${if (pb.isPlaying) "Playing" else "Paused"}", color = AppleMusicTokens.TextSecondary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            if (session.role == PartyRole.GUEST) {
                item {
                    LiquidGlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        darkTint = true,
                        elevation = 0.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Request a Song", color = AppleMusicTokens.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            OutlinedTextField(value = reqTitle, onValueChange = { reqTitle = it }, label = { Text("Song Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = reqArtist, onValueChange = { reqArtist = it }, label = { Text("Artist") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            LiquidGlassSurface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(42.dp)
                                    .clickable {
                                        if (reqTitle.isNotBlank()) {
                                            onRequestSong(reqTitle.trim(), reqArtist.trim().ifBlank { "YouTube Music" })
                                            reqTitle = ""
                                            reqArtist = ""
                                        }
                                    },
                                shape = RoundedCornerShape(21.dp),
                                darkTint = false,
                                elevation = 0.dp
                            ) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text("Send Request", color = AppleMusicTokens.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            } else if (partyState.requests.isNotEmpty()) {
                item {
                    Text("Song Requests", color = AppleMusicTokens.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                items(partyState.requests) { req ->
                    LiquidGlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        darkTint = true,
                        elevation = 0.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(req.title, color = AppleMusicTokens.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${req.artist} • ${req.requester.ifBlank { "Guest" }}", color = AppleMusicTokens.TextSecondary, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            GlassIconButton(
                                icon = Icons.Rounded.Check,
                                contentDescription = "Approve",
                                onClick = { onRespondRequest(req, true) },
                                size = 34.dp,
                                iconSize = 18.dp,
                                tint = AppleMusicTokens.AccentPink
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            GlassIconButton(
                                icon = Icons.Rounded.Close,
                                contentDescription = "Decline",
                                onClick = { onRespondRequest(req, false) },
                                size = 34.dp,
                                iconSize = 18.dp
                            )
                        }
                    }
                }
            }
        }
    }
}
