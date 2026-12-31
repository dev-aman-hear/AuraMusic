package com.aman.auramusic.ui.applemusic

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material.icons.rounded.Info
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import android.content.Context
import com.aman.auramusic.online.model.AudioSource
import com.aman.auramusic.online.model.OnlineSong
import org.json.JSONArray
import org.json.JSONObject

object AppleMusicLibraryStore {
    private const val PREFS = "apple_music_library_store"
    private const val SMART_RULES = "smart_playlist_rules_v1"

    internal fun loadSmartPlaylists(context: Context): List<SmartPlaylist> =
        decodeSmartPlaylists(prefs(context).getString(SMART_RULES, null) ?: "[]")

    internal fun saveSmartPlaylists(context: Context, rules: List<SmartPlaylist>) {
        prefs(context).edit().putString(SMART_RULES, encodeSmartPlaylists(rules)).apply()
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun saveSongs(context: Context, key: String, songs: List<OnlineSong>) {
        val json = songs.joinToString(",", "[", "]", transform = ::encodeLibrarySong)
        if (key.startsWith("custom_playlist_")) writePlaylist(context, key) { ImportCheckpoint(0, json) }
        else prefs(context).edit().putString(key, json).apply()
    }

    internal fun editablePlaylist(context: Context, title: String): String? {
        val store = prefs(context)
        val key = "custom_playlist_$title"
        if (store.getInt(playlistPartKey(key, 0), 0) != 0) return null
        return store.getString(key, null)?.takeUnless { it.isBlank() || it == "[]" }
    }

    internal fun applyPlaylistPreview(context: Context, edit: PlaylistEdit, preview: PlaylistPreview): Boolean {
        val store = prefs(context)
        if (edit.sources.any { (name, raw) -> editablePlaylist(context, name) != raw }) return false
        if (edit.merge) {
            val title = preview.payloads.keys.single()
            val key = "custom_playlist_$title"
            if (store.contains(key) || store.contains(playlistPartKey(key, 0)) || getImportedBrowseId(context, title) != null) return false
        }
        val editor = store.edit().putString("library_playlists", preview.pairs)
        preview.payloads.forEach { (title, raw) -> editor.putString("custom_playlist_$title", raw) }
        editor.apply()
        return true
    }

    internal fun beginImport(context: Context, title: String): ImportMatches? {
        val key = "custom_playlist_$title"
        val store = prefs(context)
        val base = store.getString(key, null)
        val parts = store.getInt(playlistPartKey(key, 0), 0)
        val matches = ImportMatches(base)
        return matches.takeIf { it.reconcile(base, parts) { loadPlaylistForEdit(context, title) } }
    }

    internal fun saveImport(context: Context, title: String, matches: ImportMatches, final: Boolean): Boolean {
        val key = "custom_playlist_$title"
        val store = prefs(context)
        val parts = store.getInt(playlistPartKey(key, 0), 0)
        if (!matches.reconcile(store.getString(key, null), parts) { loadPlaylistForEdit(context, title) }) return false
        writePlaylist(context, key) { matches.checkpoint(it, final) }
        return true
    }

    private fun writePlaylist(context: Context, key: String, update: (Int) -> ImportCheckpoint?) {
        val store = prefs(context)
        val counter = playlistPartKey(key, 0)
        val previous = store.getInt(counter, 0)
        val change = update(previous) ?: return
        val editor = store.edit()
        change.writeTo(key, previous) { name, value -> editor.putString(name, value) }
        if (change.parts == 0) editor.remove(counter) else editor.putInt(counter, change.parts)
        editor.apply()
    }

    fun loadSongs(context: Context, key: String): List<OnlineSong> = readSongs(context, key).orEmpty()

    internal fun loadPlaylistForEdit(context: Context, title: String): List<OnlineSong>? =
        readSongs(context, "custom_playlist_$title").also {
            if (it == null) android.widget.Toast.makeText(context, "Playlist data is incomplete. No changes saved.", android.widget.Toast.LENGTH_LONG).show()
        }

    private fun readSongs(context: Context, key: String): List<OnlineSong>? {
        val store = prefs(context)
        return runCatching {
            val parts = if (key.startsWith("custom_playlist_")) store.getInt(playlistPartKey(key, 0), 0) else 0
            val first = store.getString(key, null) ?: if (parts == 0) return emptyList() else return null
            val raw = readPlaylistParts(first, parts) {
                store.getString(playlistPartKey(key, it), null)
            }
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                val sourceName = o.optString("source")
                val resolvedSource = runCatching {
                    if (sourceName.isNotBlank()) AudioSource.valueOf(sourceName) else AudioSource.YOUTUBE
                }.getOrDefault(AudioSource.YOUTUBE)
                val song = OnlineSong(
                    id = o.optString("id"),
                    title = o.optString("title"),
                    artist = o.optString("artist"),
                    album = o.optString("album"),
                    artworkUrl = o.optString("artworkUrl"),
                    durationSeconds = o.optLong("durationSeconds", 0L),
                    source = resolvedSource,
                    streamUrl = o.optString("streamUrl"),
                    bitrate = o.optString("bitrate"),
                    format = o.optString("format"),
                    extractorTier = o.optString("extractorTier"),
                    audioCodec = o.optString("audioCodec"),
                    localSizeBytes = o.optLong("localSizeBytes", 0L),
                    localDurationMs = o.optLong("localDurationMs", 0L),
                    originalLocalTags = if (o.has("originalLocalTags")) o.optString("originalLocalTags") else null
                )
                ArtworkSmartCache.put("${song.title}|${song.artist}", song.artworkUrl)
                ArtworkSmartCache.put(song.title, song.artworkUrl)
                song
            }
        }.getOrNull()
    }

    fun savePairs(context: Context, key: String, pairs: List<Pair<String, String>>) {
        val arr = JSONArray()
        pairs.forEach { (a, b) ->
            arr.put(JSONObject().apply {
                put("a", a)
                put("b", b)
            })
        }
        prefs(context).edit().putString(key, arr.toString()).apply()
    }

    fun loadPairs(context: Context, key: String): List<Pair<String, String>> {
        val raw = prefs(context).getString(key, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                o.optString("a") to o.optString("b")
            }
        }.getOrDefault(emptyList())
    }

    fun saveDynamicColors(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("dynamic_colors", enabled).apply()
    }

    fun loadDynamicColors(context: Context): Boolean =
        prefs(context).getBoolean("dynamic_colors", true)

    fun saveLyricBlur(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("lyric_blur", enabled).apply()
    }

    fun loadLyricBlur(context: Context): Boolean =
        prefs(context).getBoolean("lyric_blur", true)

    fun saveAppSkin(context: Context, skin: AuraAppSkin) {
        prefs(context).edit().putString("app_skin", skin.key).apply()
    }

    fun loadAppSkin(context: Context): AuraAppSkin =
        AuraAppSkin.fromKey(prefs(context).getString("app_skin", AuraAppSkin.AURA.key))

    fun saveLyricSize(context: Context, size: String) {
        prefs(context).edit().putString("lyric_size", size).apply()
    }

    fun animatedArtwork(context: Context) = prefs(context).getBoolean("apple_animated_artwork", true)

    fun saveAnimatedArtwork(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("apple_animated_artwork", enabled).apply()
    }

    fun squareArtwork(context: Context) = prefs(context).getBoolean("apple_square_artwork", false)

    fun saveSquareArtwork(context: Context, square: Boolean) {
        prefs(context).edit().putBoolean("apple_square_artwork", square).apply()
    }

    fun loadLocalOnlyMode(context: Context): Boolean =
        prefs(context).getBoolean("local_only_mode", false)

    fun saveLocalOnlyMode(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("local_only_mode", enabled).apply()
    }

    fun loadAllowedLocalFolders(context: Context): Set<String> =
        prefs(context).getStringSet("allowed_local_folders", emptySet())?.toSet() ?: emptySet()

    fun saveAllowedLocalFolders(context: Context, folders: Set<String>) {
        prefs(context).edit().putStringSet("allowed_local_folders", folders).apply()
    }

    internal fun loadHistory(context: Context): RecentHistory {
        val songs = loadSongs(context, "recent_songs").take(100)
        val ids = songs.mapTo(hashSetOf()) { it.id }
        val raw = prefs(context).getString("recent_listens_v1", null) ?: "{}"
        return RecentHistory(songs, loadRecentTimestamps(context).filterKeys { it in ids }, decodeListens(raw, ids))
    }

    internal fun saveHistory(context: Context, history: RecentHistory, rows: HistoryRows, songsChanged: Boolean) {
        val editor = prefs(context).edit().putString("recent_listens_v1", encodeListens(history.details))
        if (songsChanged) {
            editor.putString("recent_songs", rows.encode(history.songs))
                .putString("recent_songs_timestamps", history.encodeTimestamps())
        }
        editor.apply()
    }

    fun loadRecentTimestamps(context: Context): Map<String, Long> {
        val raw = prefs(context).getString("recent_songs_timestamps", null) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val ts = obj.optLong(key, 0L)
                    if (ts > 0L) put(key, ts)
                }
            }
        }.getOrDefault(emptyMap())
    }

    fun loadLyricSize(context: Context): String =
        prefs(context).getString("lyric_size", "Medium") ?: "Medium"

    fun saveAudioQualityBitrate(context: Context, bitrate: String) {
        prefs(context).edit().putString("audio_quality_bitrate", bitrate.replace(" kbps", "").trim()).apply()
    }

    fun loadAudioQualityBitrate(context: Context): String =
        prefs(context).getString("audio_quality_bitrate", "320") ?: "320"

    fun saveYouTubeCookie(context: Context, cookie: String) {
        prefs(context).edit().putString("yt_cookie", cookie).apply()
    }

    fun loadYouTubeCookie(context: Context): String =
        prefs(context).getString("yt_cookie", "") ?: ""

    fun saveImportedBrowseId(context: Context, title: String, browseId: String) {
        val raw = prefs(context).getString("imported_ids", null)
        val obj = runCatching { if (raw != null) JSONObject(raw) else JSONObject() }.getOrDefault(JSONObject())
        obj.put(title.trim().lowercase(), browseId)
        prefs(context).edit().putString("imported_ids", obj.toString()).apply()
    }

    fun getImportedBrowseId(context: Context, title: String): String? {
        val raw = prefs(context).getString("imported_ids", null) ?: return null
        return runCatching {
            JSONObject(raw).optString(title.trim().lowercase()).takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    fun saveArtworkCache(context: Context, entries: Map<String, String>) {
        val obj = JSONObject()
        entries.forEach { (k, v) -> obj.put(k, v) }
        prefs(context).edit().putString("artwork_cache", obj.toString()).apply()
    }

    fun loadArtworkCache(context: Context): Map<String, String> {
        val raw = prefs(context).getString("artwork_cache", null) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                obj.keys().forEach { k -> put(k, obj.optString(k)) }
            }
        }.getOrDefault(emptyMap())
    }
}

object ArtworkSmartCache {
    private const val MAX_SIZE = 250
    private val map = object : LinkedHashMap<String, String>(MAX_SIZE, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean = size > MAX_SIZE
    }

    @Synchronized
    fun put(key: String, url: String?) {
        if (key.isNotBlank() && !url.isNullOrBlank()) {
            map[key.trim().lowercase()] = url
        }
    }

    @Synchronized
    fun get(key: String): String? = map[key.trim().lowercase()]

    @Synchronized
    fun loadFrom(entries: Map<String, String>) {
        entries.forEach { (k, v) -> put(k, v) }
    }

    @Synchronized
    fun snapshot(): Map<String, String> = map.toMap()
}

/**
 * Reusable Liquid Glass container.
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(AppleMusicTokens.CornerRadiusCard),
    darkTint: Boolean = true,
    elevation: Dp = 12.dp,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier.liquidGlass(
            shape = shape,
            darkTint = darkTint,
            elevation = elevation
        ),
        content = content
    )
}

/**
 * Reusable circular/pill glass icon button used across MiniPlayer, Fullscreen Player, and headers.
 */
@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconSize: Dp = 22.dp,
    tint: Color = AppleMusicTokens.TextPrimary,
    showGlassBackground: Boolean = true
) {
    val interactionSource = remember { MutableInteractionSource() }
    val baseModifier = if (showGlassBackground) {
        modifier
            .size(size)
            .liquidGlass(shape = CircleShape, darkTint = false, elevation = 0.dp)
    } else {
        modifier
            .size(size)
            .clip(CircleShape)
    }

    Box(
        modifier = baseModifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick
        ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Reusable empty/placeholder album artwork used in MiniPlayer, Fullscreen Player, and Queue rows.
 */
@Composable
fun SeamlessMirrorHeroBackdrop(
    artworkUrl: String?,
    modifier: Modifier = Modifier,
    topPadding: Dp = 44.dp,
    bottomScrimColor: Color = Color.Black,
    bottomScrimAlpha: Float = 0.68f
) {
    Box(modifier = modifier) {
        EmptyArtworkPlaceholder(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { scaleY = -1f }
                .blur(32.dp),
            artworkUrl = artworkUrl,
            cornerRadius = 0.dp,
            iconSize = 84.dp
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to bottomScrimColor.copy(alpha = 0.14f),
                        0.55f to bottomScrimColor.copy(alpha = 0.28f),
                        1.0f to bottomScrimColor.copy(alpha = bottomScrimAlpha)
                    )
                )
        )
        EmptyArtworkPlaceholder(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = topPadding)
                .aspectRatio(1f)
                .align(Alignment.TopCenter)
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(
                        brush = Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.10f to Color.Black,
                            0.86f to Color.Black,
                            1.0f to Color.Transparent
                        ),
                        blendMode = BlendMode.DstIn
                    )
                },
            artworkUrl = artworkUrl,
            cornerRadius = 0.dp,
            iconSize = 84.dp
        )
    }
}

@Composable
fun EmptyArtworkPlaceholder(
    modifier: Modifier = Modifier,
    artworkUrl: String? = null,
    cornerRadius: Dp = AppleMusicTokens.CornerRadiusArtworkLarge,
    iconSize: Dp = 48.dp
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF23232B),
                        Color(0xFF17171D)
                    )
                )
            )
            .then(
                if (cornerRadius > 0.dp) {
                    Modifier.liquidGlass(shape = shape, darkTint = true, elevation = 6.dp)
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.foundation.Image(
            painter = androidx.compose.ui.res.painterResource(com.aman.auramusic.R.drawable.aura_logo),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = 0.88f,
            modifier = Modifier
                .size(iconSize.coerceAtLeast(36.dp))
                .clip(CircleShape)
        )
        if (!artworkUrl.isNullOrBlank()) {
            val context = LocalContext.current
            AsyncImage(
                model = remember(artworkUrl) {
                    ImageRequest.Builder(context)
                        .data(artworkUrl)
                        .crossfade(true)
                        .memoryCachePolicy(CachePolicy.ENABLED)
                        .diskCachePolicy(CachePolicy.ENABLED)
                        .build()
                },
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
        }
    }
}

/**
 * Reusable empty playlist card with iOS-style spring press animation.
 */
@Composable
fun EmptyPlaylistCard(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "playlist_card_scale"
    )

    Column(
        modifier = modifier
            .width(152.dp)
            .scale(scale)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    ) {
        EmptyArtworkPlaceholder(
            modifier = Modifier.size(152.dp),
            cornerRadius = 18.dp,
            iconSize = 44.dp
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = title,
            color = AppleMusicTokens.TextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            color = AppleMusicTokens.TextSecondary,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Reusable empty song row with iOS-style spring press animation.
 */
@Composable
fun EmptySongRow(
    title: String,
    artist: String,
    onClick: () -> Unit,
    artworkUrl: String? = null,
    onMoreClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = spring(
            dampingRatio = 0.75f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "song_row_scale"
    )

    LiquidGlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .scale(scale)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        shape = RoundedCornerShape(16.dp),
        darkTint = true,
        elevation = 4.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            EmptyArtworkPlaceholder(
                modifier = Modifier.size(48.dp),
                artworkUrl = artworkUrl,
                cornerRadius = 10.dp,
                iconSize = 22.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = AppleMusicTokens.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = artist,
                    color = AppleMusicTokens.TextSecondary,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            GlassIconButton(
                icon = Icons.Rounded.MoreHoriz,
                contentDescription = "More",
                onClick = onMoreClick,
                size = 32.dp,
                iconSize = 20.dp,
                tint = AppleMusicTokens.TextTertiary,
                showGlassBackground = false
            )
        }
    }
}

/**
 * Reusable iOS 26 scroll-to-minimize observer for LazyColumn tabs.
 */
@Composable
fun ScrollMinimizeEffect(
    listState: LazyListState,
    onScrollMinimizeChange: (Boolean) -> Unit
) {
    LaunchedEffect(listState) {
        var prevIndex = 0
        var prevOffset = 0
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .collect { (index, offset) ->
                val scrollingDown = index > prevIndex || (index == prevIndex && offset > prevOffset + 24)
                val scrollingUp = index < prevIndex || (index == prevIndex && offset < prevOffset - 24)
                if (scrollingDown && index > 0) {
                    onScrollMinimizeChange(true)
                } else if (scrollingUp || (index == 0 && offset < 20)) {
                    onScrollMinimizeChange(false)
                }
                prevIndex = index
                prevOffset = offset
            }
    }
}

/**
 * Reusable iOS 27 Liquid Glass 3-dot Track Options modal overlay.
 */
@Composable
fun AppleMusicTrackOptionsSheet(
    title: String,
    artist: String,
    isInSongs: Boolean = false,
    isLiked: Boolean = false,
    isDownloaded: Boolean = false,
    downloadLabel: String = if (isDownloaded) "Remove Download" else "Download",
    showQueueActions: Boolean = true,
    artworkSelector: (@Composable () -> Unit)? = null,
    showAddToSongs: Boolean = true,
    showGoToArtist: Boolean = true,
    sourceDetail: String = "YouTube Music",
    sleepTimerLabel: String? = null,
    onSleepTimerClick: (() -> Unit)? = null,
    loopLabel: String = "A–B repeat",
    onLoop: (() -> Unit)? = null,
    onAmbient: (() -> Unit)? = null,
    onLyricCards: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onToggleInSongs: () -> Unit = {},
    onToggleLiked: () -> Unit = {},
    onToggleDownload: () -> Unit = {},
    onGoToArtist: () -> Unit,
    modifier: Modifier = Modifier,
    menuBackdrop: com.aman.auramusic.ui.theme.engine.GlassBackdropState? = null
) {
    val studio = LocalPlayerStudio.current
    val reveal = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) {
        reveal.animateTo(1f, androidx.compose.animation.core.tween(210, easing = androidx.compose.animation.core.LinearOutSlowInEasing))
    }
    val sheetShape = RoundedCornerShape(studio.get("g.round", 30).coerceIn(22, 36).dp)
    val menuStyle = rememberMenuGlassStyle(studio, studio.flag("g.popup", true))
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.52f * reveal.value))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.BottomCenter
    ) {
        androidx.compose.runtime.CompositionLocalProvider(com.aman.auramusic.ui.theme.engine.LocalAuraGlassStyle provides menuStyle) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .graphicsLayer {
                    alpha = reveal.value
                    scaleX = 0.94f + 0.06f * reveal.value
                    scaleY = scaleX
                    translationY = (1f - reveal.value) * 48f
                }
                .menuGlassPane(sheetShape, menuBackdrop, AppleMusicTokens.isDarkMode)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp)
            ) {
                var showInfo by remember { mutableStateOf(false) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    EmptyArtworkPlaceholder(
                        modifier = Modifier.size(48.dp),
                        artworkUrl = ArtworkSmartCache.get("$title|$artist") ?: ArtworkSmartCache.get(title),
                        cornerRadius = 10.dp,
                        iconSize = 22.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            color = AppleMusicTokens.TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = artist,
                            color = AppleMusicTokens.TextSecondary,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    GlassIconButton(
                        icon = Icons.Rounded.Info,
                        contentDescription = "Track Info",
                        onClick = { showInfo = !showInfo },
                        size = 34.dp,
                        iconSize = 18.dp
                    )
                }

                if (showInfo) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("Title: $title", color = AppleMusicTokens.TextPrimary, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("Artist: $artist", color = AppleMusicTokens.TextSecondary, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("Source: $sourceDetail", color = AppleMusicTokens.TextTertiary, fontSize = 12.sp)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                artworkSelector?.invoke()
                val options = buildList {
                    if (showQueueActions) {
                        add("Play Next" to onPlayNext)
                        add("Add to Queue" to onAddToQueue)
                    }
                    if (showAddToSongs) add((if (isInSongs) "Remove from Songs" else "Add to Songs") to onToggleInSongs)
                    add((if (isLiked) "Remove from Liked Songs" else "Add to Liked Songs") to onToggleLiked)
                    add(downloadLabel to onToggleDownload)
                    if (onLoop != null) add(loopLabel to onLoop)
                    if (onAmbient != null) add("Ambient Mode" to onAmbient)
                    if (onLyricCards != null) add("Lyrics Studio" to onLyricCards)
                    if (onSleepTimerClick != null) {
                        val timerTitle = if (sleepTimerLabel.isNullOrBlank()) "Sleep Timer" else "Sleep Timer · $sleepTimerLabel"
                        add(timerTitle to onSleepTimerClick)
                    }
                    if (showGoToArtist) add("Go to Artist" to onGoToArtist)
                }
                options.forEach { (label, action) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                action()
                                onDismiss()
                            }
                            .padding(horizontal = 10.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = label,
                            color = AppleMusicTokens.TextPrimary,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
        }
    }
}
