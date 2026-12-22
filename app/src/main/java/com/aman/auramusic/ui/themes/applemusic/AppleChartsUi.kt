// Adapted from Levyra DeepSound (GPL-3.0): ExploreDailyTop100 and ExploreCityCharts.
package com.aman.auramusic.ui.themes.applemusic

import android.text.format.DateFormat
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aman.auramusic.online.model.OnlineSong
import com.aman.auramusic.online.network.apple.AppleChartPlaylist
import com.aman.auramusic.online.network.apple.AppleCityChart
import com.aman.auramusic.online.network.apple.AppleDailyChart
import kotlinx.coroutines.CancellationException
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

internal val Top100CoverSize = 164.dp
internal val Top100CoverCorner = 24.dp
private val Top100HeroSkylineHeight = 186.dp
private const val HUE_SLOTS = 12

sealed interface AuraChartRef {
    val playlistId: String
    val label: String
    val global: Boolean
    val storefrontHint: String

    data class Country(val chart: AppleDailyChart) : AuraChartRef {
        override val playlistId: String get() = chart.playlistId
        override val label: String get() = if (chart.global) "Global" else chart.label
        override val global: Boolean get() = chart.global
        override val storefrontHint: String get() = chart.storefrontHint
    }

    data class City(val chart: AppleCityChart) : AuraChartRef {
        override val playlistId: String get() = chart.playlistId
        override val label: String get() = chart.name
        override val global: Boolean get() = false
        override val storefrontHint: String get() = chart.storefront
    }
}

@Immutable
internal data class Top100Palette(
    val canvas: Color,
    val ink: Color,
    val accent: Color,
    val glyph: Color
)

internal fun dailyTop100HueSlots(ids: List<String>): List<Int> {
    val taken = HashSet<Int>()
    return ids.map { id ->
        var slot = Math.floorMod(id.hashCode(), HUE_SLOTS)
        if (taken.size < HUE_SLOTS) {
            while (!taken.add(slot)) slot = (slot + 1) % HUE_SLOTS
        }
        slot
    }
}

internal fun top100Palette(global: Boolean, slot: Int, dark: Boolean): Top100Palette {
    if (global) {
        return if (dark) {
            Top100Palette(
                canvas = Color(0xFFF2F2F7),
                ink = Color(0xFF111113),
                accent = Color(0xFFFA233B),
                glyph = Color(0x14000000)
            )
        } else {
            Top100Palette(
                canvas = Color(0xFF141418),
                ink = Color(0xFFFFFFFF),
                accent = Color(0xFFFF4558),
                glyph = Color(0x18FFFFFF)
            )
        }
    }
    val hue = ((slot * (360f / HUE_SLOTS)) + 16f) % 360f
    return Top100Palette(
        canvas = Color.hsv(hue, if (dark) 0.58f else 0.64f, if (dark) 0.42f else 0.50f),
        ink = Color(0xFFFAF9F7),
        accent = Color.hsv(hue, 0.28f, 0.96f),
        glyph = Color.hsv(hue, 0.50f, if (dark) 0.54f else 0.62f)
    )
}

@Composable
internal fun rememberTop100Date(): String = remember {
    val locale = Locale.getDefault()
    val pattern = runCatching { DateFormat.getBestDateTimePattern(locale, "dMMM") }.getOrDefault("d MMM")
    LocalDate.now().format(DateTimeFormatter.ofPattern(pattern, locale)).uppercase(locale)
}

internal fun coverShapes(): List<Shape> = listOf(
    RoundedCornerShape(34.dp),
    CircleShape,
    GenericShape { size, _ ->
        val cx = size.width / 2f
        val cy = size.height / 2f
        val outer = size.minDimension * 0.5f
        val inner = outer * 0.72f
        val lobes = 8
        for (i in 0 until lobes * 2) {
            val angle = Math.PI * i / lobes
            val r = if (i % 2 == 0) outer else inner
            val x = cx + (cos(angle) * r).toFloat()
            val y = cy + (sin(angle) * r).toFloat()
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    },
    GenericShape { size, _ ->
        moveTo(size.width * 0.5f, 0f)
        lineTo(size.width, size.height * 0.5f)
        lineTo(size.width * 0.5f, size.height)
        lineTo(0f, size.height * 0.5f)
        close()
    }
)

@Composable
private fun fixedSp(value: Float): TextUnit = (value / LocalDensity.current.fontScale).sp

@Composable
private fun Top100Numeral(numeral: String, palette: Top100Palette, size: TextUnit) {
    Text(
        text = numeral,
        color = palette.ink,
        fontSize = size,
        lineHeight = size,
        fontWeight = FontWeight.Black,
        letterSpacing = (-0.04f * size.value).sp,
        style = MaterialTheme.typography.displayLarge.copy(fontFeatureSettings = "tnum"),
        maxLines = 1
    )
}

@Composable
private fun Top100Glyph(glyph: Shape, rotation: Float, color: Color, size: Dp, modifier: Modifier) {
    Box(modifier.size(size).rotate(rotation).clip(glyph).background(color))
}

@Composable
internal fun AppleDailyTop100Shelf(
    charts: List<AppleDailyChart>,
    onOpenChart: (AuraChartRef) -> Unit,
    onSeeAll: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (charts.isEmpty()) return
    val dark = AppleMusicDesign.background.luminance() < 0.5f
    val date = rememberTop100Date()
    val slots = remember(charts) { dailyTop100HueSlots(charts.map { it.playlistId }) }
    val shapes = remember { coverShapes() }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AppleMusicSectionHeader("Daily Top 100", onSeeAll)
        LazyRow(
            contentPadding = PaddingValues(horizontal = AppleMusicDesign.gutter),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(charts, key = { _, chart -> chart.playlistId }) { index, chart ->
                val label = if (chart.global) "Global" else chart.label
                val palette = top100Palette(chart.global, slots[index], dark)
                Top100Cover(
                    label = label,
                    date = date,
                    palette = palette,
                    glyph = shapes[slots[index] % shapes.size],
                    rotation = slots[index] * 15f,
                    modifier = Modifier
                        .size(Top100CoverSize)
                        .semantics(mergeDescendants = true) { contentDescription = "Daily Top 100, $label" }
                        .exhaleBounceClick(pressedScale = 0.96f) { onOpenChart(AuraChartRef.Country(chart)) }
                )
            }
        }
    }
}

@Composable
internal fun Top100Cover(
    label: String,
    date: String,
    palette: Top100Palette,
    glyph: Shape,
    rotation: Float,
    modifier: Modifier = Modifier
) {
    val largeText = LocalDensity.current.fontScale > 1.3f
    Box(modifier.clip(RoundedCornerShape(Top100CoverCorner)).background(palette.canvas)) {
        Top100Glyph(glyph, rotation, palette.glyph, 132.dp, Modifier.align(Alignment.TopEnd).offset(x = 44.dp, y = (-40).dp))
        Text(
            date,
            color = palette.accent,
            fontSize = fixedSp(11f),
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.2.sp,
            maxLines = 1,
            modifier = Modifier.align(Alignment.TopStart).padding(start = 14.dp, top = 14.dp)
        )
        Column(Modifier.align(Alignment.BottomStart).padding(start = 12.dp, end = 12.dp, bottom = 12.dp)) {
            Top100Numeral("100", palette, fixedSp(60f))
            Text(
                label,
                color = palette.ink,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = if (largeText) 1 else 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 2.dp)
            )
        }
    }
}

@Composable
internal fun AppleCityChartsShelf(
    cities: List<AppleCityChart>,
    onOpenChart: (AuraChartRef) -> Unit,
    onSeeAll: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (cities.isEmpty()) return
    val dark = AppleMusicDesign.background.luminance() < 0.5f
    val slots = remember(cities) { dailyTop100HueSlots(cities.map { it.playlistId }) }
    val markers = remember { coverShapes() }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AppleMusicSectionHeader("City Charts", onSeeAll)
        LazyRow(
            contentPadding = PaddingValues(horizontal = AppleMusicDesign.gutter),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(cities, key = { _, chart -> chart.playlistId }) { index, chart ->
                val palette = top100Palette(global = false, slot = slots[index], dark = dark)
                CityChartCover(
                    chart = chart,
                    palette = palette,
                    marker = markers[slots[index] % markers.size],
                    modifier = Modifier
                        .size(Top100CoverSize)
                        .semantics(mergeDescendants = true) { contentDescription = "City Charts, ${chart.name}" }
                        .exhaleBounceClick(pressedScale = 0.96f) { onOpenChart(AuraChartRef.City(chart)) }
                )
            }
        }
    }
}

@Composable
private fun CityChartCover(
    chart: AppleCityChart,
    palette: Top100Palette,
    marker: Shape,
    modifier: Modifier = Modifier
) {
    val seed = chart.name.hashCode()
    Column(modifier.clip(RoundedCornerShape(Top100CoverCorner)).background(palette.canvas)) {
        Column(Modifier.padding(start = 14.dp, top = 14.dp, end = 12.dp)) {
            Text(
                chart.badge,
                color = palette.accent,
                fontSize = fixedSp(12f),
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.4.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                chart.name,
                color = palette.ink,
                fontSize = fixedSp(21f),
                lineHeight = fixedSp(24f),
                fontWeight = FontWeight.Black,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        Spacer(Modifier.fillMaxWidth().weight(1f).padding(top = 6.dp).citySkyline(seed, palette, marker))
    }
}

private fun Modifier.citySkyline(seed: Int, palette: Top100Palette, marker: Shape): Modifier =
    drawWithCache {
        val random = Random(seed)
        val unit = 3.dp.toPx()
        val water = size.height * 0.12f
        val ground = size.height - water
        val back = Path()
        val front = Path()
        val windows = Path()
        skylineRow(back, null, random, size.width, ground, 0.45f, 0.85f, unit)
        skylineRow(front, windows, random, size.width, ground, 0.2f, 0.55f, unit)
        val sunSide = minOf(22.dp.toPx(), size.height * 0.32f)
        val sun = marker.createOutline(Size(sunSide, sunSide), layoutDirection, this)
        val sunLeft = size.width * (0.55f + random.nextFloat() * 0.25f)
        val backColor = lerp(palette.canvas, palette.accent, 0.3f)
        val frontColor = lerp(palette.canvas, Color.Black, 0.4f)
        val waterColor = lerp(palette.canvas, Color.Black, 0.22f)
        val ripple = palette.accent.copy(alpha = 0.32f)
        val rippleStroke = unit * 0.5f
        val ripples = List(2) { row ->
            val y = ground + water * (0.4f + row * 0.35f)
            val start = size.width * (0.08f + random.nextFloat() * 0.5f)
            Offset(start, y) to Offset(start + size.width * (0.15f + random.nextFloat() * 0.2f), y)
        }
        onDrawBehind {
            translate(sunLeft, unit * 0.5f) { drawOutline(sun, palette.accent) }
            drawPath(back, backColor)
            drawRect(waterColor, Offset(0f, ground), Size(size.width, water))
            ripples.forEach { (start, end) -> drawLine(ripple, start, end, rippleStroke, StrokeCap.Round) }
            drawPath(front, frontColor)
            drawPath(windows, palette.accent)
        }
    }

private fun skylineRow(
    path: Path,
    windows: Path?,
    random: Random,
    width: Float,
    ground: Float,
    minRise: Float,
    maxRise: Float,
    unit: Float
) {
    val room = ground - unit * 5f
    val roof = CornerRadius(unit * 0.8f)
    var x = -unit * 2f * random.nextFloat()
    while (x < width) {
        val w = unit * (5 + random.nextInt(5))
        val top = ground - room * (minRise + random.nextFloat() * (maxRise - minRise))
        val bodyTop = when (random.nextInt(4)) {
            0 -> {
                path.addRoundRect(RoundRect(x, top, x + w, ground, topLeftCornerRadius = roof, topRightCornerRadius = roof))
                top
            }
            1 -> {
                val step = unit * 3f
                val inset = w * 0.22f
                path.addRoundRect(RoundRect(x + inset, top, x + w - inset, top + step + roof.y, topLeftCornerRadius = roof, topRightCornerRadius = roof))
                path.addRoundRect(RoundRect(x, top + step, x + w, ground, topLeftCornerRadius = roof, topRightCornerRadius = roof))
                top + step
            }
            2 -> {
                val mast = unit * 0.35f
                path.addRoundRect(RoundRect(x + w / 2f - mast, top - unit * 4f, x + w / 2f + mast, top + roof.y, CornerRadius(mast)))
                path.addRoundRect(RoundRect(x, top, x + w, ground, topLeftCornerRadius = roof, topRightCornerRadius = roof))
                top
            }
            else -> {
                val dome = CornerRadius(w / 2f)
                path.addRoundRect(RoundRect(x, top, x + w, ground, topLeftCornerRadius = dome, topRightCornerRadius = dome))
                top + w / 2f
            }
        }
        if (windows != null && random.nextFloat() < 0.7f) {
            val cell = unit * 1.4f
            val pane = unit * 0.8f
            val glow = CornerRadius(unit * 0.25f)
            var wy = bodyTop + unit * 1.5f
            while (wy + pane < ground - unit) {
                var wx = x + unit * 1.2f
                while (wx + pane < x + w - unit) {
                    if (random.nextFloat() < 0.3f) windows.addRoundRect(RoundRect(wx, wy, wx + pane, wy + pane, glow))
                    wx += cell
                }
                wy += cell
            }
        }
        x += w + unit * 0.7f
    }
}

@Composable
internal fun AppleChartDetailScreen(
    chart: AuraChartRef,
    contentPadding: PaddingValues,
    loadPlaylist: suspend (AuraChartRef) -> AppleChartPlaylist?,
    onBack: () -> Unit,
    onPlayTrack: (OnlineSong) -> Unit,
    onMoreClick: (String, String) -> Unit
) {
    val dark = AppleMusicDesign.background.luminance() < 0.5f
    val slot = remember(chart.playlistId) { dailyTop100HueSlots(listOf(chart.playlistId)).first() }
    val palette = remember(chart.global, slot, dark) { top100Palette(chart.global, slot, dark) }
    val glyph = remember(slot) { coverShapes()[slot % coverShapes().size] }
    val date = rememberTop100Date()
    val city = (chart as? AuraChartRef.City)?.chart
    val numeral = city?.badge?.filter(Char::isDigit)?.ifEmpty { city.badge } ?: "100"
    val overline = if (city != null) "CITY CHARTS" else "DAILY TOP 100"

    var tracks by remember(chart.playlistId) { mutableStateOf<List<OnlineSong>>(emptyList()) }
    var loading by remember(chart.playlistId) { mutableStateOf(true) }
    var failed by remember(chart.playlistId) { mutableStateOf(false) }
    var retry by remember(chart.playlistId) { mutableIntStateOf(0) }

    LaunchedEffect(chart.playlistId, retry) {
        loading = true
        failed = false
        try {
            val playlist = loadPlaylist(chart)
            if (playlist != null && playlist.tracks.isNotEmpty()) {
                tracks = playlist.tracks
            } else {
                failed = true
            }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            failed = true
        } finally {
            loading = false
        }
    }

    Box(Modifier.fillMaxSize().background(AppleMusicDesign.background)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding() + 28.dp)
        ) {
            item(key = "chart-hero") {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
                        .background(palette.canvas)
                ) {
                    if (city != null) {
                        Spacer(
                            Modifier
                                .align(Alignment.TopCenter)
                                .statusBarsPadding()
                                .fillMaxWidth()
                                .height(Top100HeroSkylineHeight)
                                .citySkyline(city.name.hashCode(), palette, glyph)
                        )
                    } else {
                        Top100Glyph(
                            glyph, slot * 15f, palette.glyph, 260.dp,
                            Modifier.align(Alignment.TopEnd).offset(x = 72.dp, y = 8.dp)
                        )
                    }
                    Column(Modifier.statusBarsPadding().padding(start = 12.dp, end = 20.dp, bottom = 22.dp)) {
                        ExhaleGlassCircleButton(
                            onClick = onBack,
                            contentDescription = "Back",
                            dark = palette.canvas.luminance() < 0.5f,
                            modifier = Modifier.padding(top = 6.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = palette.ink, modifier = Modifier.size(21.dp))
                        }
                        if (city != null) Spacer(Modifier.height(Top100HeroSkylineHeight - 52.dp))
                        Column(Modifier.padding(start = 8.dp, top = 12.dp)) {
                            Text(
                                overline,
                                color = palette.accent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.6.sp
                            )
                            Top100Numeral(numeral, palette, fixedSp(116f))
                            Text(
                                chart.label,
                                color = palette.ink,
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                date,
                                color = palette.accent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.2.sp,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                            Spacer(Modifier.height(18.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Button(
                                    onClick = { tracks.firstOrNull()?.let(onPlayTrack) },
                                    enabled = tracks.isNotEmpty(),
                                    colors = ButtonDefaults.buttonColors(containerColor = palette.ink, contentColor = palette.canvas),
                                    shape = CircleShape,
                                    modifier = Modifier.weight(1f).heightIn(min = 50.dp)
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, null, Modifier.size(20.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Play All", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                FilledTonalButton(
                                    onClick = { tracks.shuffled().firstOrNull()?.let(onPlayTrack) },
                                    enabled = tracks.isNotEmpty(),
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = palette.ink.copy(alpha = 0.16f),
                                        contentColor = palette.ink
                                    ),
                                    shape = CircleShape,
                                    modifier = Modifier.weight(1f).heightIn(min = 50.dp)
                                ) {
                                    Icon(Icons.Rounded.Shuffle, null, Modifier.size(20.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Shuffle", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
            when {
                tracks.isNotEmpty() -> itemsIndexed(tracks, key = { index, track -> "${track.id}_$index" }) { index, track ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 66.dp)
                            .clickable(role = Role.Button) { onPlayTrack(track) }
                            .padding(start = 8.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            (index + 1).toString(),
                            color = if (index < 3) AppleMusicDesign.accent else AppleMusicDesign.secondaryLabel,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Black,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                            modifier = Modifier.widthIn(min = 42.dp)
                        )
                        AppleMusicArtworkFrame(
                            artworkUrl = track.artworkUrl,
                            contentDescription = track.title,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.size(50.dp)
                        )
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(
                                track.title,
                                color = AppleMusicDesign.label,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                track.artist,
                                color = AppleMusicDesign.secondaryLabel,
                                fontSize = 13.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { onMoreClick(track.title, track.artist) }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "More", tint = AppleMusicDesign.secondaryLabel)
                        }
                    }
                }
                loading -> item(key = "chart-loading") {
                    Box(Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = AppleMusicDesign.accent, modifier = Modifier.size(30.dp))
                    }
                }
                failed -> item(key = "chart-error") {
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 40.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Unable to load this chart right now.", color = AppleMusicDesign.secondaryLabel, textAlign = TextAlign.Center)
                        TextButton(onClick = { retry++ }) { Text("Retry", color = AppleMusicDesign.accent) }
                    }
                }
            }
        }
        Spacer(Modifier.fillMaxWidth().height(WindowInsets.statusBars.asPaddingValues().calculateTopPadding()).background(palette.canvas.copy(alpha = 0.01f)))
    }
}

/**
 * Full 2-column grid of all Daily Top 100 playlists opened when tapping "Daily Top 100 >".
 */
@Composable
internal fun AppleDailyTop100GridScreen(
    charts: List<AppleDailyChart>,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onOpenChart: (AuraChartRef) -> Unit
) {
    val dark = AppleMusicDesign.background.luminance() < 0.5f
    val date = rememberTop100Date()
    val slots = remember(charts) { dailyTop100HueSlots(charts.map { it.playlistId }) }
    val shapes = remember { coverShapes() }
    val gridState = rememberLazyGridState()
    val collapsed by remember { androidx.compose.runtime.derivedStateOf { gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 40 } }
    Box(Modifier.fillMaxSize().background(AppleMusicDesign.background)) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            state = gridState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = AppleMusicDesign.gutter,
                end = AppleMusicDesign.gutter,
                top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 60.dp,
                bottom = contentPadding.calculateBottomPadding() + 28.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "title", span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    "Daily Top 100",
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp,
                    color = AppleMusicDesign.label,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }
            if (charts.isEmpty()) {
                item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                    Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = AppleMusicDesign.accent, modifier = Modifier.size(28.dp))
                    }
                }
            } else {
                gridItemsIndexed(charts, key = { _, chart -> chart.playlistId }) { index, chart ->
                    val label = if (chart.global) "Global" else chart.label
                    val palette = top100Palette(chart.global, slots[index], dark)
                    Top100Cover(
                        label = label,
                        date = date,
                        palette = palette,
                        glyph = shapes[slots[index] % shapes.size],
                        rotation = slots[index] * 15f,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .semantics(mergeDescendants = true) { contentDescription = "Daily Top 100, $label" }
                            .exhaleBounceClick(pressedScale = 0.96f) { onOpenChart(AuraChartRef.Country(chart)) }
                    )
                }
            }
        }
        AppleMusicNavigationBar("Daily Top 100", collapsed, onBack, glassBack = true)
    }
}

/**
 * Full 2-column grid of all City Charts playlists opened when tapping "City Charts >".
 */
@Composable
internal fun AppleCityChartsGridScreen(
    cities: List<AppleCityChart>,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onOpenChart: (AuraChartRef) -> Unit
) {
    val dark = AppleMusicDesign.background.luminance() < 0.5f
    val slots = remember(cities) { dailyTop100HueSlots(cities.map { it.playlistId }) }
    val markers = remember { coverShapes() }
    val gridState = rememberLazyGridState()
    val collapsed by remember { androidx.compose.runtime.derivedStateOf { gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 40 } }
    Box(Modifier.fillMaxSize().background(AppleMusicDesign.background)) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            state = gridState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = AppleMusicDesign.gutter,
                end = AppleMusicDesign.gutter,
                top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 60.dp,
                bottom = contentPadding.calculateBottomPadding() + 28.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "title", span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    "City Charts",
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp,
                    color = AppleMusicDesign.label,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }
            gridItemsIndexed(cities, key = { _, chart -> chart.playlistId }) { index, chart ->
                val palette = top100Palette(global = false, slot = slots[index], dark = dark)
                CityChartCover(
                    chart = chart,
                    palette = palette,
                    marker = markers[slots[index] % markers.size],
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .semantics(mergeDescendants = true) { contentDescription = "City Charts, ${chart.name}" }
                        .exhaleBounceClick(pressedScale = 0.96f) { onOpenChart(AuraChartRef.City(chart)) }
                )
            }
        }
        AppleMusicNavigationBar("City Charts", collapsed, onBack, glassBack = true)
    }
}
