package com.aman.auramusic.ui.applemusic

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.aman.auramusic.online.lyrics.model.SongLyrics
import com.aman.auramusic.online.model.OnlineSong
import com.aman.auramusic.ui.theme.engine.ThemeProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream

private const val LINE_LIMIT = 4
private const val PNG = "image/png"

internal fun studioLines(lyrics: SongLyrics?): List<String> {
    if (lyrics == null) return emptyList()
    val lines = lyrics.lines.map { it.lineText.trim() }.filter { it.isNotEmpty() }
    return lines.ifEmpty { lyrics.plainLyrics.orEmpty().lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList() }
}

internal fun toggleStudioLine(selected: List<Int>, index: Int): List<Int> = when {
    index in selected -> selected - index
    selected.size >= LINE_LIMIT -> selected
    else -> (selected + index).sorted()
}

internal enum class CardPalette(val label: String, val start: Int, val end: Int, val ink: Int = -1) {
    DUSK("Dusk", 0xff783657.toInt(), 0xff211831.toInt()),
    TIDE("Tide", 0xff08575f.toInt(), 0xff0c172e.toInt()),
    PAPER("Paper", 0xffffebcd.toInt(), 0xffffc7b3.toInt(), 0xff3c2027.toInt()),
    NOIR("Noir", 0xff313234.toInt(), 0xff09090a.toInt()),
    EMBER("Ember", 0xff8a2b1c.toInt(), 0xff1e0e14.toInt()),
    MOSS("Moss", 0xff1d4d3e.toInt(), 0xff0c1b18.toInt())
}

internal enum class CardFormat(val label: String, val widthPx: Int, val heightPx: Int) {
    SQUARE("Square 1:1", 1600, 1600),
    STORY("Story 9:16", 1080, 1920)
}

internal data class LyricCardSpec(
    val title: String,
    val artist: String,
    val quote: String,
    val palette: CardPalette,
    val serif: Boolean,
    val format: CardFormat = CardFormat.SQUARE,
    val centered: Boolean = false,
    val showBrand: Boolean = true
) : java.io.Serializable

@Composable
internal fun LyricsStudio(song: OnlineSong, lyrics: SongLyrics?, close: () -> Unit) {
    val context = LocalContext.current
    fun notify(message: String) = Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    var pending by rememberSaveable { mutableStateOf<LyricCardSpec?>(null) }
    var destination by rememberSaveable { mutableStateOf<Uri?>(null) }
    val requestClose = {
        if (destination == null) close() else notify("Saving lyric card…")
    }
    BackHandler(onBack = requestClose)
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(PNG)) { uri ->
        when {
            uri == null -> pending = null
            pending == null -> notify("Card unavailable. Please save again.")
            else -> destination = uri
        }
    }
    LaunchedEffect(destination) {
        val uri = destination ?: return@LaunchedEffect
        val card = pending
        if (card == null) {
            destination = null
            notify("Card unavailable. Please save again.")
            return@LaunchedEffect
        }
        try {
            require(uri.scheme == "content")
            val image = withContext(Dispatchers.Default) { checkNotNull(renderCard(card)) }
            withContext(Dispatchers.IO) {
                checkNotNull(context.contentResolver.openOutputStream(uri, "wt")).use { image.writeCard(it) }
            }
            notify("Lyric card saved")
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            notify("Could not save here. Choose another location.")
        }
        destination = null
        pending = null
    }
    val lines = remember(lyrics) { studioLines(lyrics) }
    key(song.source, song.id, song.title, song.artist, lines) {
        CardEditor(song, lines, requestClose, pending != null) { card ->
            if (pending == null) {
                pending = card
                try {
                    val suffix = if (card.format == CardFormat.STORY) "story" else "square"
                    save.launch("Aura-lyrics-$suffix.png")
                } catch (_: Exception) {
                    pending = null
                    notify("Could not open the file picker")
                }
            }
        }
    }
}

@Composable
private fun CardEditor(
    song: OnlineSong, lines: List<String>, close: () -> Unit, saving: Boolean, save: (LyricCardSpec) -> Unit
) {
    val colors = ThemeProvider.tokens
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var selected by remember { mutableStateOf(if (lines.isEmpty()) emptyList<Int>() else listOf(0)) }
    var palette by remember { mutableStateOf(CardPalette.DUSK) }
    var format by remember { mutableStateOf(CardFormat.SQUARE) }
    var serif by remember { mutableStateOf(false) }
    var centered by remember { mutableStateOf(false) }
    var showBrand by remember { mutableStateOf(true) }
    val quote = selected.joinToString("\n") { lines[it] }
    var sharing by remember { mutableStateOf(false) }
    val busy = sharing || saving
    val card = LyricCardSpec(song.title.take(512), song.artist.take(512), quote, palette, serif, format, centered, showBrand)
    var bitmap by remember(card) { mutableStateOf<Bitmap?>(null) }
    var error by remember(card) { mutableStateOf<String?>(null) }
    LaunchedEffect(card) {
        if (quote.isEmpty()) return@LaunchedEffect
        try {
            bitmap = withContext(Dispatchers.Default) { renderCard(card) }
            if (bitmap == null) error = "Too much text. Choose shorter lines."
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            error = "Could not draw this card. Try another selection."
        }
    }
    val context = LocalContext.current
    fun notify(message: String) = Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    fun share(image: Bitmap) {
        sharing = true
        scope.launch {
            try {
                val uri = withContext(Dispatchers.IO) { shareCardUri(context, image) }
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = PNG
                    putExtra(Intent.EXTRA_STREAM, uri)
                    clipData = ClipData.newRawUri("Lyric card", uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(intent, "Share lyric card"))
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                notify("Could not share this card")
            } finally {
                sharing = false
            }
        }
    }
    val preview = bitmap
    Surface(Modifier.fillMaxSize(), color = colors.background.copy(alpha = 1f), contentColor = colors.primaryText) {
        Column(Modifier.safeDrawingPadding().padding(horizontal = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                IconButton(onClick = close) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Close lyrics studio") }
                Text("Lyrics Studio", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                TextButton(onClick = { scope.launch { list.animateScrollToItem(0) } }) {
                    Text("Preview", color = colors.accent)
                }
            }
            if (lines.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("No lyrics available for this song") }
                return@Column
            }
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = list, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    val ratio = format.widthPx.toFloat() / format.heightPx.toFloat()
                    Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                        Box(Modifier.widthIn(max = if (format == CardFormat.STORY) 210.dp else 316.dp).fillMaxWidth().aspectRatio(ratio)
                            .clip(RoundedCornerShape(22.dp)).background(colors.cardBackground),
                            contentAlignment = Alignment.Center) {
                            when {
                                preview != null -> Image(preview.asImageBitmap(), "$quote — ${song.title}, ${song.artist}", Modifier.fillMaxSize())
                                quote.isEmpty() -> Text("Choose up to four lines below")
                                error != null -> Text(error.orEmpty(), Modifier.padding(24.dp))
                                else -> CircularProgressIndicator(color = colors.accent)
                            }
                        }
                    }
                }
                item {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CardFormat.entries.forEach { option ->
                            FilterChip(format == option, { format = option }, enabled = !busy, label = { Text(option.label) })
                        }
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CardPalette.entries.forEach { option ->
                            FilterChip(palette == option, { palette = option }, enabled = !busy,
                                leadingIcon = { Box(Modifier.size(16.dp).background(Color(option.start), CircleShape)) },
                                label = { Text(option.label) })
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Serif lettering", Modifier.weight(1f), fontWeight = FontWeight.Medium)
                        Switch(serif, { serif = it }, enabled = !busy)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Center align text", Modifier.weight(1f), fontWeight = FontWeight.Medium)
                        Switch(centered, { centered = it }, enabled = !busy)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Aura Music watermark", Modifier.weight(1f), fontWeight = FontWeight.Medium)
                        Switch(showBrand, { showBrand = it }, enabled = !busy)
                    }
                    Text("Choose up to four lines", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(vertical = 8.dp))
                }
                itemsIndexed(lines) { index, text ->
                    val checked = index in selected
                    val enabled = !busy && (checked || selected.size < LINE_LIMIT)
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        .background(if (checked) colors.accent.copy(alpha = .15f) else colors.cardBackground)
                        .toggleable(checked, enabled = enabled, role = Role.Checkbox) { selected = toggleStudioLine(selected, index) }
                        .heightIn(min = 52.dp).padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Checkbox(checked, onCheckedChange = null, enabled = enabled, colors = CheckboxDefaults.colors(checkedColor = colors.accent, checkmarkColor = colors.onAccent))
                        Text(text, color = if (enabled) colors.primaryText else colors.secondaryText)
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${selected.size} / $LINE_LIMIT", color = colors.secondaryText)
                OutlinedButton(enabled = preview != null && !busy, modifier = Modifier.weight(1f), onClick = {
                    save(card)
                }) { Text("Save PNG", color = if (preview != null && !busy) colors.accent else colors.secondaryText) }
                Button(enabled = preview != null && !busy, modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                    onClick = { preview?.let { share(it) } }) { Text("Share") }
            }
        }
    }
}

private suspend fun renderCard(card: LyricCardSpec): Bitmap? {
    val (title, artist, quote, palette, serif, format, centered, showBrand) = card
    if (quote.length > 1200) return null
    val w = format.widthPx
    val h = format.heightPx
    val story = format == CardFormat.STORY
    val padX = if (story) 108 else 150
    val contentW = w - padX * 2
    val maxQuoteH = if (story) 1100 else 930
    val font = if (serif) Typeface.SERIF else Typeface.SANS_SERIF
    val align = if (centered) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL
    fun layout(text: String, size: Float, face: Typeface, maxLines: Int = Int.MAX_VALUE): StaticLayout {
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            typeface = face
            color = palette.ink
        }
        val builder = StaticLayout.Builder.obtain(text, 0, text.length, paint, contentW)
            .setAlignment(align)
            .setLineSpacing(0f, 1.06f)
        if (maxLines != Int.MAX_VALUE) builder.setMaxLines(maxLines).setEllipsize(TextUtils.TruncateAt.END)
        return builder.build()
    }
    val bold = Typeface.create(font, Typeface.BOLD)
    val startSize = if (story) 100 else 116
    val body = (startSize downTo 40 step 4).asSequence().map { layout(quote, it.toFloat(), bold) }
        .firstOrNull { it.height <= maxQuoteH } ?: return null
    currentCoroutineContext().ensureActive()
    val image = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(image)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(0f, 0f, w * 0.8f, h.toFloat(), palette.start, palette.end, Shader.TileMode.CLAMP)
    }
    canvas.drawPaint(paint)
    paint.shader = null
    paint.color = palette.ink
    paint.alpha = 20
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = 3f
    repeat(8) { canvas.drawCircle(w - 70f, 55f, 180f + it * 42f, paint) }
    paint.style = Paint.Style.FILL
    paint.alpha = 230
    if (showBrand) {
        paint.typeface = Typeface.DEFAULT_BOLD
        paint.textSize = if (story) 32f else 38f
        paint.letterSpacing = .15f
        paint.textAlign = if (centered) Paint.Align.CENTER else Paint.Align.LEFT
        canvas.drawText("AURA MUSIC", if (centered) w / 2f else padX.toFloat(), if (story) 210f else 176f, paint)
    }
    fun draw(block: StaticLayout, y: Float) {
        canvas.save()
        canvas.translate(padX.toFloat(), y)
        block.draw(canvas)
        canvas.restore()
    }
    val centerY = if (story) h * 0.46f else 745f
    draw(body, centerY - body.height / 2f)
    val ruleY = if (story) 1530f else 1280f
    val ruleLeft = if (centered) (w - 88f) / 2f else padX.toFloat()
    canvas.drawRoundRect(ruleLeft, ruleY, ruleLeft + 88f, ruleY + 8f, 4f, 4f, paint)
    draw(layout(title.replace('\n', ' '), if (story) 48f else 54f, Typeface.DEFAULT_BOLD, 1), ruleY + 42f)
    draw(layout(artist.replace('\n', ' '), if (story) 38f else 43f, Typeface.SANS_SERIF, 1), ruleY + (if (story) 114f else 125f))
    return image
}

private fun Bitmap.writeCard(output: OutputStream) {
    check(compress(Bitmap.CompressFormat.PNG, 100, output))
}

@Synchronized
private fun shareCardUri(context: Context, image: Bitmap): Uri {
    val directory = File(context.cacheDir, "lyric-cards")
    check(directory.isDirectory || directory.mkdirs())
    val files = checkNotNull(directory.listFiles()).sortedByDescending { it.lastModified() }
    files.drop(5).forEach { check(it.delete()) }
    val file = File.createTempFile("Aura-", ".png", directory)
    try {
        file.outputStream().buffered().use { image.writeCard(it) }
        return FileProvider.getUriForFile(context, "${context.packageName}.lyriccards", file)
    } catch (failure: Exception) {
        file.delete()
        throw failure
    }
}
