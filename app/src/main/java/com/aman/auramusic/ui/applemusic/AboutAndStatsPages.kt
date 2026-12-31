package com.aman.auramusic.ui.applemusic

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.text.format.Formatter
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import com.aman.auramusic.ui.theme.engine.ThemeProvider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.imageLoader
import com.aman.auramusic.BuildConfig
import com.aman.auramusic.R
import com.aman.auramusic.online.model.OnlineSong
import com.aman.auramusic.online.player.CacheManager
import com.aman.auramusic.party.PartyRole
import com.aman.auramusic.party.PartyUiState
import com.aman.auramusic.ui.theme.engine.ThemeTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val BentoShape = RoundedCornerShape(24.dp)
private val BentoGap = 12.dp
private const val SOURCE_REPO_URL = "https://github.com/dev-aman-hear/AuraMusic"
private const val DEVELOPER_URL = "https://github.com/dev-aman-hear"
private const val LICENSE_URL = "https://www.gnu.org/licenses/gpl-3.0.html"

@Composable
internal fun StatsSettingsPage(
    tokens: ThemeTokens,
    contentPadding: PaddingValues,
    recentlyPlayedSongs: List<OnlineSong>,
    likedCount: Int,
    libraryCount: Int,
    downloadedCount: Int,
    onOpenDownloads: () -> Unit
) {
    val topArtists = remember(recentlyPlayedSongs) {
        recentlyPlayedSongs
            .map { it.artist.substringBefore(",").trim() }
            .filter { it.isNotBlank() }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(5)
    }
    val maxPlays = topArtists.firstOrNull()?.value?.coerceAtLeast(1) ?: 1

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, contentPadding.calculateBottomPadding() + 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item("stats_kpi") {
            Column(verticalArrangement = Arrangement.spacedBy(BentoGap)) {
                StatsBentoRow(0) {
                    StatsKpiTile(
                        icon = Icons.Rounded.History,
                        tint = Color(0xFF007AFF),
                        value = recentlyPlayedSongs.size.toString(),
                        label = "Recently Played",
                        tokens = tokens,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                    StatsKpiTile(
                        icon = Icons.Rounded.Favorite,
                        tint = Color(0xFFFF2D55),
                        value = likedCount.toString(),
                        label = "Liked Songs",
                        tokens = tokens,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                }
                StatsBentoRow(1) {
                    StatsKpiTile(
                        icon = Icons.Rounded.LibraryMusic,
                        tint = Color(0xFFAF52DE),
                        value = libraryCount.toString(),
                        label = "Library Songs",
                        tokens = tokens,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                    StatsKpiTile(
                        icon = Icons.Rounded.DownloadDone,
                        tint = Color(0xFF34C759),
                        value = downloadedCount.toString(),
                        label = "Offline Downloads",
                        tokens = tokens,
                        onClick = onOpenDownloads,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                }
            }
        }

        if (topArtists.isNotEmpty()) {
            item("stats_top_label") {
                AuraMusicSectionLabel("TOP ARTISTS", tokens)
            }
            item("stats_top_artists") {
                AuraMusicSettingsCard(tokens) {
                    topArtists.forEachIndexed { index, (artist, count) ->
                        if (index > 0) HorizontalDivider(Modifier.padding(start = 52.dp), color = tokens.divider)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(if (index == 0) tokens.accent.copy(alpha = 0.16f) else tokens.divider.copy(alpha = 0.6f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${index + 1}",
                                    color = if (index == 0) tokens.accent else tokens.secondaryText,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = artist,
                                        color = tokens.primaryText,
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                                    )
                                    Text(
                                        text = "$count ${if (count == 1) "play" else "plays"}",
                                        color = tokens.secondaryText,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(5.dp)
                                        .clip(CircleShape)
                                        .background(tokens.divider.copy(alpha = 0.7f))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth((count.toFloat() / maxPlays).coerceIn(0.08f, 1f))
                                            .fillMaxHeight()
                                            .clip(CircleShape)
                                            .background(if (index == 0) tokens.accent else tokens.accent.copy(alpha = 0.55f))
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            item("stats_empty") {
                AuraMusicSettingsCard(tokens) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AuraMusicSettingsGlyph(Icons.Rounded.BarChart, Color(0xFFFF9500))
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("No listening history yet", color = tokens.primaryText, fontSize = 15.5.sp, fontWeight = FontWeight.Medium)
                            Text("Play a few tracks to see your top artists here.", color = tokens.secondaryText, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatsKpiTile(
    icon: ImageVector,
    tint: Color,
    value: String,
    label: String,
    tokens: ThemeTokens,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .clip(BentoShape)
            .background(tokens.cardBackground)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .heightIn(min = 112.dp)
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        AuraMusicSettingsGlyph(icon, tint)
        Column(modifier = Modifier.padding(top = 12.dp)) {
            Text(
                text = value,
                color = tokens.primaryText,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Text(
                text = label,
                color = tokens.secondaryText,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun AboutSettingsPage(
    tokens: ThemeTokens,
    contentPadding: PaddingValues,
    localOnlyMode: Boolean,
    partyState: PartyUiState,
    downloadedBytes: Long,
    onOpenAudio: () -> Unit,
    onOpenStorage: () -> Unit,
    onOpenPartyMode: () -> Unit
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val outputName = rememberAppleOutputName()

    val installedOn = remember {
        runCatching {
            val installed = context.packageManager.getPackageInfo(context.packageName, 0).firstInstallTime
            SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(installed))
        }.getOrDefault("Unknown")
    }
    val device = remember { aboutDeviceName() }
    val androidVersion = remember { "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})" }
    val primaryAbi = remember { Build.SUPPORTED_ABIS.firstOrNull().orEmpty().ifBlank { "arm64-v8a" } }
    val buildLine = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · ${BuildConfig.FLAVOR} · ${BuildConfig.BUILD_TYPE}"

    val cacheBytes by produceState(initialValue = 0L, context) {
        value = withContext(Dispatchers.IO) {
            val audio = runCatching { CacheManager.getCacheUsageBytes(context) }.getOrDefault(0L)
            val artwork = runCatching {
                val loader = context.imageLoader
                (loader.diskCache?.size ?: 0L) + (loader.memoryCache?.size ?: 0)
            }.getOrDefault(0L)
            audio + artwork
        }
    }

    val totalStorage = downloadedBytes + cacheBytes
    val savedLabel = Formatter.formatShortFileSize(context, downloadedBytes)
    val cacheLabel = Formatter.formatShortFileSize(context, cacheBytes)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, contentPadding.calculateBottomPadding() + 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item("about_hero") {
            AboutHeroCard(tokens = tokens)
        }

        item("about_bento") {
            Column(verticalArrangement = Arrangement.spacedBy(BentoGap)) {
                StatsBentoRow(0) {
                    AboutBentoTile(
                        icon = Icons.Rounded.Info,
                        tint = Color(0xFF007AFF),
                        label = "Version",
                        value = BuildConfig.VERSION_NAME,
                        detail = "${BuildConfig.BUILD_TYPE.replaceFirstChar { it.uppercase() }} ${BuildConfig.FLAVOR.uppercase()}\nBuild ${BuildConfig.VERSION_CODE}",
                        tokens = tokens,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        onClick = {
                            Toast.makeText(context, "Aura Music $buildLine", Toast.LENGTH_SHORT).show()
                        }
                    )
                    AboutBentoTile(
                        icon = Icons.Rounded.GraphicEq,
                        tint = Color(0xFFFF3B30),
                        label = "Audio Engine",
                        value = "Media3 · LibVLC",
                        detail = "$outputName\nYouTube IFrame fallback",
                        tokens = tokens,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        onClick = onOpenAudio
                    )
                }

                StatsBentoRow(1) {
                    val activeSourcesValue = if (localOnlyMode) "Local Only" else "3 Active"
                    val activeSourcesDetail = if (localOnlyMode) {
                        "Device Audio (MediaStore)"
                    } else {
                        "YouTube Music, JioSaavn, Local Audio"
                    }
                    AboutBentoTile(
                        icon = Icons.Rounded.Radio,
                        tint = Color(0xFFAF52DE),
                        label = "Streaming Sources",
                        value = activeSourcesValue,
                        detail = activeSourcesDetail,
                        tokens = tokens,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        onClick = onOpenAudio
                    )
                    AboutBentoTile(
                        icon = Icons.Rounded.Storage,
                        tint = Color(0xFFFF9500),
                        label = "Storage",
                        value = Formatter.formatShortFileSize(context, totalStorage),
                        detail = "Saved $savedLabel · Cache $cacheLabel",
                        tokens = tokens,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        extra = {
                            val total = totalStorage.coerceAtLeast(1L).toFloat()
                            Row(
                                modifier = Modifier
                                    .padding(top = 10.dp)
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape)
                                    .background(tokens.divider.copy(alpha = 0.8f))
                            ) {
                                if (downloadedBytes > 0L) {
                                    Box(
                                        modifier = Modifier
                                            .weight((downloadedBytes / total).coerceAtLeast(0.04f))
                                            .fillMaxHeight()
                                            .background(tokens.accent)
                                    )
                                }
                                if (cacheBytes > 0L) {
                                    Box(
                                        modifier = Modifier
                                            .weight((cacheBytes / total).coerceAtLeast(0.04f))
                                            .fillMaxHeight()
                                            .background(Color(0xFFFF9500))
                                    )
                                }
                            }
                        },
                        onClick = onOpenStorage
                    )
                }

                StatsBentoRow(2) {
                    val (connectValue, connectDetail) = when {
                        localOnlyMode -> "Offline" to "Disable Local Only Mode"
                        partyState.connected -> {
                            val roleLabel = if (partyState.session?.role == PartyRole.HOST) "Hosting" else "Joined"
                            val code = partyState.session?.pairingCode.orEmpty()
                            roleLabel to "${partyState.members} connected${if (code.isNotBlank()) " · $code" else ""}"
                        }
                        partyState.connecting -> "Connecting…" to "Aura Connect"
                        else -> "Party Mode" to "Listen together over Wi-Fi or web"
                    }
                    AboutBentoTile(
                        icon = Icons.Rounded.Groups,
                        tint = Color(0xFF32ADE6),
                        label = "Aura Connect",
                        value = connectValue,
                        detail = connectDetail,
                        tokens = tokens,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        onClick = {
                            if (localOnlyMode) {
                                Toast.makeText(context, "Disable Local Only Mode to use Party Mode", Toast.LENGTH_SHORT).show()
                            } else {
                                onOpenPartyMode()
                            }
                        }
                    )
                    AboutBentoTile(
                        icon = Icons.Rounded.Build,
                        tint = Color(0xFF34C759),
                        label = "Build",
                        value = primaryAbi,
                        detail = "Kotlin ${KotlinVersion.CURRENT}\n${BuildConfig.FLAVOR} · ${BuildConfig.BUILD_TYPE}",
                        tokens = tokens,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        onClick = {
                            copyBuildInfo(context, buildLine, primaryAbi, androidVersion, device)
                        }
                    )
                }
            }
        }

        item("about_engines_label") {
            AuraMusicSectionLabel("AUDIO & STREAMING", tokens)
        }
        item("about_engines") {
            AuraMusicSettingsCard(tokens) {
                AboutSpecRow("Media3 ExoPlayer", "1.7.1 · Direct online streams & caching", tokens)
                HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = tokens.divider)
                AboutSpecRow("LibVLC", "4.0.0-eap29 · Local playback & codec fallback", tokens)
                HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = tokens.divider)
                AboutSpecRow("YouTube IFrame Player", "v13.0.0 · RiPlay embedded audio fallback", tokens)
                HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = tokens.divider)
                AboutSpecRow("Engine Strategies", "RiPlay · BitChord · DA-Tunes · Obsidian", tokens)
            }
        }

        item("about_device_label") {
            AuraMusicSectionLabel("APP & DEVICE", tokens)
        }
        item("about_device") {
            AuraMusicSettingsCard(tokens) {
                AboutSpecRow("App Name", "Aura Music", tokens)
                HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = tokens.divider)
                AboutSpecRow("Package Name", context.packageName, tokens)
                HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = tokens.divider)
                AboutSpecRow("Android Version", androidVersion, tokens)
                HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = tokens.divider)
                AboutSpecRow("Device", device, tokens)
                HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = tokens.divider)
                AboutSpecRow("Installed Date", installedOn, tokens)
                HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = tokens.divider)
                AboutSpecRow("Build", buildLine, tokens)
                HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = tokens.divider)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { copyBuildInfo(context, buildLine, primaryAbi, androidVersion, device) }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(19.dp))
                    Text("Copy build info", color = tokens.accent, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        item("about_project_label") {
            AuraMusicSectionLabel("PROJECT & DEVELOPER", tokens)
        }
        item("about_project") {
            AuraMusicSettingsCard(tokens) {
                AboutLinkRow(
                    icon = Icons.Rounded.Person,
                    tint = Color(0xFF007AFF),
                    title = "dev-aman-hear",
                    subtitle = "Lead developer",
                    tokens = tokens,
                    onClick = { safeOpenExternalUrl(context, uriHandler, DEVELOPER_URL) }
                )
                HorizontalDivider(Modifier.padding(start = 58.dp), color = tokens.divider)
                AboutLinkRow(
                    icon = Icons.Rounded.Code,
                    tint = Color(0xFF5856D6),
                    title = "Source Code",
                    subtitle = "github.com/dev-aman-hear/AuraMusic",
                    tokens = tokens,
                    onClick = { safeOpenExternalUrl(context, uriHandler, SOURCE_REPO_URL) }
                )
                HorizontalDivider(Modifier.padding(start = 58.dp), color = tokens.divider)
                AboutLinkRow(
                    icon = Icons.Rounded.Gavel,
                    tint = Color(0xFF8E8E93),
                    title = "License",
                    subtitle = "GNU General Public License v3.0 (GPL-3.0)",
                    tokens = tokens,
                    onClick = { safeOpenExternalUrl(context, uriHandler, LICENSE_URL) }
                )
            }
        }
    }
}

@Composable
private fun AboutHeroCard(tokens: ThemeTokens) {
    val shape = RoundedCornerShape(28.dp)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.98f else 1f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
        label = "about_hero_scale"
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF121024),
                        Color(0xFF1C132D),
                        Color(0xFF0E1422)
                    )
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.14f), shape)
            .clickable(interactionSource = interaction, indication = null, onClick = {})
            .padding(horizontal = 24.dp, vertical = 28.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(164.dp)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            tokens.accent.copy(alpha = 0.34f),
                            Color(0xFFAF52DE).copy(alpha = 0.14f),
                            Color.Transparent
                        )
                    )
                )
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Image(
                painter = painterResource(R.drawable.aura_logo),
                contentDescription = "Aura Music logo",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(18.dp))
            )
            Text(
                text = "Aura Music",
                color = Color.White,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp
            )
            Text(
                text = "Local & online music with synced lyrics",
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 13.5.sp
            )
            Spacer(Modifier.height(2.dp))
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.13f))
                    .border(0.8.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                    .padding(horizontal = 16.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Rounded.Bolt, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(14.dp))
                Text(
                    text = "v${BuildConfig.VERSION_NAME} · Build ${BuildConfig.VERSION_CODE}",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun StatsBentoRow(index: Int, content: @Composable RowScope.() -> Unit) {
    var shown by rememberSaveable { mutableStateOf(false) }
    val entry = remember { Animatable(if (shown) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (shown) return@LaunchedEffect
        shown = true
        entry.animateTo(1f, spring(dampingRatio = 0.86f, stiffness = (320f - 65f * index).coerceAtLeast(160f)))
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Max)
            .graphicsLayer {
                alpha = entry.value.coerceIn(0f, 1f)
                translationY = (1f - entry.value) * (24 + 12 * index).dp.toPx()
            },
        horizontalArrangement = Arrangement.spacedBy(BentoGap),
        content = content
    )
}

@Composable
private fun AboutBentoTile(
    icon: ImageVector,
    tint: Color,
    label: String,
    value: String,
    detail: String,
    tokens: ThemeTokens,
    modifier: Modifier = Modifier,
    extra: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(BentoShape)
            .background(tokens.cardBackground)
            .clickable(onClick = onClick)
            .heightIn(min = 132.dp)
            .padding(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(19.dp))
            Text(
                text = label,
                color = tokens.secondaryText,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.weight(1f).heightIn(min = 12.dp))
        Text(
            text = value,
            color = tokens.primaryText,
            fontSize = 17.5.sp,
            lineHeight = 21.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = detail,
            color = tokens.secondaryText,
            fontSize = 12.5.sp,
            lineHeight = 16.5.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 3.dp)
        )
        extra?.invoke()
    }
}

@Composable
private fun AboutSpecRow(label: String, value: String, tokens: ThemeTokens) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(label, color = tokens.secondaryText, fontSize = 12.5.sp)
        Text(value, color = tokens.primaryText, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun AboutLinkRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    tokens: ThemeTokens,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AuraMusicSettingsGlyph(icon, tint)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = tokens.primaryText, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = tokens.secondaryText, fontSize = 12.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Icon(
            imageVector = Icons.Rounded.OpenInNew,
            contentDescription = null,
            tint = tokens.tertiaryText,
            modifier = Modifier.size(16.dp)
        )
    }
}

private fun aboutDeviceName(): String {
    val maker = Build.MANUFACTURER.replaceFirstChar { it.titlecase(Locale.getDefault()) }
    return if (Build.MODEL.startsWith(Build.MANUFACTURER, ignoreCase = true)) Build.MODEL else "$maker ${Build.MODEL}"
}

private fun copyBuildInfo(
    context: Context,
    buildLine: String,
    abi: String,
    androidVersion: String,
    device: String
) {
    val info = buildString {
        appendLine("Aura Music $buildLine")
        appendLine("$abi · ${context.packageName}")
        appendLine(androidVersion)
        append(device)
    }
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("Aura Music build info", info))
    Toast.makeText(context, "Build info copied", Toast.LENGTH_SHORT).show()
}

private fun safeOpenExternalUrl(context: Context, uriHandler: UriHandler, url: String) {
    runCatching { uriHandler.openUri(url) }
        .onFailure { Toast.makeText(context, "Unable to open link", Toast.LENGTH_SHORT).show() }
}

private data class SleepTimerUiSnapshot(
    val label: String?,
    val remainingMs: Long,
    val atTrackEnd: Boolean,
    val selectedMinutes: Int,
    val fadeEnabled: Boolean
)

@Composable
private fun rememberSleepTimerSnapshot(tickMs: Long = 15_000L): SleepTimerUiSnapshot {
    val context = LocalContext.current
    LaunchedEffect(context) {
        com.aman.auramusic.playback.SleepTimerController.ensureLoaded(context)
    }
    val raw by com.aman.auramusic.playback.SleepTimerController.state.collectAsState()
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(raw.endWallMs, tickMs) {
        nowMs = System.currentTimeMillis()
        while (raw.endWallMs != null && raw.endWallMs!! > nowMs) {
            kotlinx.coroutines.delay(tickMs)
            nowMs = System.currentTimeMillis()
        }
    }
    val remainingMs = com.aman.auramusic.playback.SleepTimerController.remainingMs(raw, nowMs)
    val label = com.aman.auramusic.playback.SleepTimerPolicy.formatLabel(remainingMs, raw.atTrackEnd)
    return SleepTimerUiSnapshot(
        label = label,
        remainingMs = remainingMs,
        atTrackEnd = raw.atTrackEnd,
        selectedMinutes = raw.selectedMinutes,
        fadeEnabled = raw.fadeEnabled
    )
}

@Composable
internal fun rememberSleepTimerLabel(): String? = rememberSleepTimerSnapshot().label

@Composable
internal fun SleepTimerOverlay(
    useGlassMenu: Boolean,
    forceDark: Boolean,
    backdrop: com.aman.auramusic.ui.theme.engine.GlassBackdropState?,
    selectedPreset: Int,
    onSelectPreset: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val snapshot = rememberSleepTimerSnapshot(tickMs = 1_000L)
    val presets = remember {
        com.aman.auramusic.playback.SleepTimerPolicy.PRESET_MINUTES.map { minutes ->
            minutes to when (minutes) {
                0 -> "Off"
                com.aman.auramusic.playback.SleepTimerPolicy.TRACK_END_SENTINEL -> "End of track"
                else -> "$minutes minutes"
            }
        }
    }
    val applyPreset: (Int) -> Unit = { minutes ->
        com.aman.auramusic.playback.SleepTimerController.applyPreset(context, minutes)
        onSelectPreset(minutes)
        val msg = when (minutes) {
            0 -> "Sleep timer off"
            com.aman.auramusic.playback.SleepTimerPolicy.TRACK_END_SENTINEL -> "Sleep at end of track"
            else -> "Sleep timer set for $minutes min"
        }
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        onDismiss()
    }
    val toggleFade: () -> Unit = {
        val next = !snapshot.fadeEnabled
        com.aman.auramusic.playback.SleepTimerController.setFadeEnabled(context, next)
        Toast.makeText(
            context,
            if (next) "10s fade-out enabled (local playback)" else "Sleep fade-out disabled",
            Toast.LENGTH_SHORT
        ).show()
    }
    fun isPresetSelected(minutes: Int): Boolean = when (minutes) {
        0 -> snapshot.label == null
        com.aman.auramusic.playback.SleepTimerPolicy.TRACK_END_SENTINEL -> snapshot.atTrackEnd
        else -> snapshot.remainingMs > 0L && (snapshot.selectedMinutes == minutes || selectedPreset == minutes)
    }

    if (useGlassMenu) {
        AuraMusicGlassContextMenu(
            title = if (snapshot.label != null) "SLEEP TIMER · ${snapshot.label.uppercase(Locale.getDefault())}" else "SLEEP TIMER",
            items = presets.mapIndexed { idx, (minutes, label) ->
                val isSelected = isPresetSelected(minutes)
                AuraMusicGlassMenuItem(
                    label = label,
                    icon = if (isSelected) Icons.Rounded.Check else if (minutes == -1) Icons.Rounded.MusicNote else Icons.Rounded.Bedtime,
                    selected = isSelected,
                    dividerBefore = idx == 1 || minutes == -1,
                    onClick = { applyPreset(minutes) }
                )
            } + AuraMusicGlassMenuItem(
                label = if (snapshot.fadeEnabled) "Fade out (10s local) · On" else "Fade out (10s local) · Off",
                icon = if (snapshot.fadeEnabled) Icons.Rounded.Check else Icons.Rounded.Bedtime,
                selected = snapshot.fadeEnabled,
                dividerBefore = true,
                dismissOnClick = false,
                onClick = toggleFade
            ),
            forceDark = forceDark,
            backdrop = backdrop,
            rightAlignedIcons = true,
            showCloseButton = true,
            onDismiss = onDismiss
        )
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = ThemeProvider.tokens.dialogBackground,
            titleContentColor = ThemeProvider.tokens.primaryText,
            textContentColor = ThemeProvider.tokens.secondaryText,
            title = { Text(if (snapshot.label != null) "Sleep Timer (${snapshot.label})" else "Sleep Timer") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    presets.forEach { (minutes, label) ->
                        val isSelected = isPresetSelected(minutes)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable { applyPreset(minutes) }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(label, fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal)
                            if (isSelected) Icon(Icons.Rounded.Check, contentDescription = null)
                        }
                    }
                    HorizontalDivider(color = ThemeProvider.tokens.divider, modifier = Modifier.padding(vertical = 4.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable(onClick = toggleFade)
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("Fade out (10s)", fontWeight = FontWeight.Medium)
                            Text("Applies to local VLC playback", fontSize = 12.sp, color = ThemeProvider.tokens.secondaryText)
                        }
                        androidx.compose.material3.Switch(
                            checked = snapshot.fadeEnabled,
                            onCheckedChange = { toggleFade() }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onDismiss) {
                    Text("Close")
                }
            }
        )
    }
}
