package com.aman.auramusic.ui.applemusic

import android.content.Context
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.aman.auramusic.ui.theme.engine.*
import kotlin.math.*

internal val LocalPlayerStudio = staticCompositionLocalOf<PlayerStudio> { error("Player studio unavailable") }

internal fun hasGlassOpticsOverride(keys: Set<String>): Boolean =
    keys.any { it.startsWith("g.") && it != MENU_CONTRAST_KEY }

internal fun shouldResetStudioKey(key: String, glass: Boolean): Boolean {
    if (key == "grid" || key.startsWith("library")) return false
    val isGlassKey = key.startsWith("g.") || key == "lyricStrip.glass"
    return isGlassKey == glass
}

internal class PlayerStudio(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("aura_player_studio", Context.MODE_PRIVATE)
    private val values = mutableStateMapOf<String, Int>().apply {
        prefs.all.forEach { (key, value) -> if (value is Int) put(key, value) }
    }
    var folderSelection by mutableStateOf(AudioFolderSelection.readFrom(prefs))
        private set
    var pinnedFolder by mutableStateOf(prefs.getString(AudioFolderSelection.KEY_PINNED_FOLDER, null))
        private set
    fun pinFolder(path: String?) {
        pinnedFolder = path?.takeUnless { !folderSelection.isVisible(it) }
        prefs.edit().putString(AudioFolderSelection.KEY_PINNED_FOLDER, pinnedFolder).apply()
    }
    fun setFoldersVisible(targetPaths: Collection<String>, visible: Boolean) {
        val updated = folderSelection.update(targetPaths, visible)
        folderSelection = updated
        updated.saveTo(prefs.edit()).apply()
    }
    fun get(key: String, default: Int = 0) = values[key] ?: default
    fun flag(key: String, default: Boolean = false) = get(key, if (default) 1 else 0) == 1
    fun set(key: String, value: Int) {
        values[key] = value
        prefs.edit().putInt(key, value).apply()
    }
    fun setFlag(key: String, value: Boolean) = set(key, if (value) 1 else 0)
    fun reset(glass: Boolean) {
        val editor = prefs.edit()
        values.keys.filter { shouldResetStudioKey(it, glass) }.forEach {
            values.remove(it)
            editor.remove(it)
        }
        editor.apply()
    }
    fun reload() {
        values.clear()
        prefs.all.forEach { (key, value) -> if (value is Int) values[key] = value }
        folderSelection = AudioFolderSelection.readFrom(prefs)
        pinnedFolder = prefs.getString(AudioFolderSelection.KEY_PINNED_FOLDER, null)
    }
    fun glass(base: AuraGlassStyle): AuraGlassStyle {
        if (!hasGlassOpticsOverride(values.keys)) return base
        return base.copy(
            blurDp = if (get("g.style") == 2) 0f else get("g.blur", 18).toFloat(),
            vibrancy = get("g.vibrancy", 100) / 100f,
            lensHeightDp = get("g.height", 14).toFloat(), lensAmountDp = get("g.lens", 18).toFloat(),
            refraction = get("g.style") == 0 && flag("g.refraction", true),
            depthEffect = flag("g.depth", true), chromaticAberration = flag("g.prism", true),
            backdropResolution = (values["g.resolution"] ?: 85) / 100f,
            rimOpacity = get("g.highlight", 55) / 100f
        )
    }
    fun color(key: String, fallback: Color) = values[key]?.let { Color(it) } ?: fallback
}

private val hues = listOf(0xff161722,0xff213654,0xff3b2364,0xff842c56,0xffae3948,0xffbb6429,
    0xff086958,0xff4e86e6,0xffb6abc9,0xffffffff,0xff000000).map { Color(it) }
private val designs = listOf("Card","Vinyl","Studio","Studio V2")
private val backdrops = listOf("Follow theme","Gradient","Blur","Animated glow","Studio","Live mesh","Fluid mesh","Solid","Custom gradient","Liquid glass")
private val sliders = listOf("Default","Wavy","Slim","Waveform")

@Composable
private fun StudioBlock(title: String, content: @Composable ColumnScope.() -> Unit) {
    val t = ThemeProvider.tokens
    Text(title, fontWeight = FontWeight.SemiBold, color = t.secondaryText, fontSize = 14.sp)
    Column(Modifier.fillMaxWidth().background(t.cardBackground, RoundedCornerShape(22.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
}

@Composable
private fun Choices(key: String, labels: List<String>, change: (Int) -> Unit = {}) {
    val studio = LocalPlayerStudio.current
    val t = ThemeProvider.tokens
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        labels.forEachIndexed { i, label ->
            val selected = studio.get(key) == i
            FilterChip(selected, { studio.set(key, i); change(i) }, label = {
                Text(label, color = if (selected) t.onAccent else t.primaryText)
            }, shape = CircleShape, colors = FilterChipDefaults.filterChipColors(selectedContainerColor = t.accent))
        }
    }
}

@Composable
private fun Toggle(key: String, label: String, default: Boolean = false) {
    val studio = LocalPlayerStudio.current
    val enabled = studio.flag(key, default)
    val t = ThemeProvider.tokens
    Row(Modifier.fillMaxWidth().clickable { studio.setFlag(key, !enabled) }, verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), color = t.primaryText)
        Switch(enabled, { studio.setFlag(key, it) }, colors = SwitchDefaults.colors(checkedTrackColor = t.accent))
    }
}

@Composable
private fun Dial(key: String, label: String, default: Int, max: Int, unit: String = " dp", min: Int = 0) {
    val studio = LocalPlayerStudio.current
    val t = ThemeProvider.tokens
    val value = studio.get(key, default).coerceIn(min,max)
    Row {
        Text(label, Modifier.weight(1f), color = t.primaryText)
        Text("$value$unit", color = t.accent)
    }
    Slider(value.toFloat(), { studio.set(key, it.roundToInt()) }, valueRange = min.toFloat()..max.toFloat(),
        colors = SliderDefaults.colors(thumbColor = t.accent, activeTrackColor = t.accent))
}

@Composable
private fun Swatches(key: String, title: String, fallback: Color) {
    val studio = LocalPlayerStudio.current
    val t = ThemeProvider.tokens
    val current = studio.color(key, fallback)
    var expanded by remember(key) { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), color = t.primaryText)
        TextButton(onClick = { expanded = !expanded }) {
            Box(Modifier.size(20.dp).clip(CircleShape).background(current).border(1.dp,t.divider,CircleShape))
            Text(if (expanded) "  Done" else "  Custom", color = t.accent)
        }
    }
    if (expanded) {
        listOf("Red","Green","Blue").forEachIndexed { i, channel ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(channel, Modifier.width(56.dp), color = t.secondaryText)
                Slider(listOf(current.red,current.green,current.blue)[i], { v ->
                    val updated = when(i) {
                        0 -> current.copy(red=v)
                        1 -> current.copy(green=v)
                        else -> current.copy(blue=v)
                    }
                    studio.set(key,updated.toArgb())
                })
            }
        }
    }
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        hues.forEach { c ->
            Box(Modifier.size(36.dp).clip(CircleShape).background(c)
                .border(if (c == studio.color(key, fallback)) 3.dp else 1.dp,
                    if (c == studio.color(key, fallback)) t.accent else t.divider, CircleShape)
                .clickable { studio.set(key, c.toArgb()) })
        }
    }
}

@Composable
internal fun StudioPage(glass: Boolean, padding: PaddingValues, art: String,
    square: Boolean, setSquare: (Boolean) -> Unit, motion: Boolean, setMotion: (Boolean) -> Unit,
    dynamic: Boolean, setDynamic: (Boolean) -> Unit, refraction: Boolean, setRefraction: (Boolean) -> Unit,
    glassConfig: com.aman.auramusic.ui.theme.AuraGlassConfig = com.aman.auramusic.ui.theme.LocalAuraGlassConfig.current,
    onGlassConfigChange: (com.aman.auramusic.ui.theme.AuraGlassConfig) -> Unit = {},
    previewSongs: List<com.aman.auramusic.online.model.OnlineSong> = emptyList(),
    localOnlyMode: Boolean = false) {
    val t = ThemeProvider.tokens
    val auraTokens = com.aman.auramusic.ui.theme.auratokens.AuraTheme.tokens
    val s = LocalPlayerStudio.current
    if (glass) {
        val glassPalette = rememberLiquidGlassPalette(t)
        val menuGlassEnabled = s.flag("g.popup", true) && glassConfig.isTranslucent
        val menuContrastEnabled = s.flag(MENU_CONTRAST_KEY, false)
        var advancedExpanded by rememberSaveable {
            mutableStateOf(shouldExpandAdvancedGlassInitially(glassConfig))
        }
        val selectPreset: (com.aman.auramusic.ui.theme.GlassStylePreset) -> Unit = { preset ->
            resolveGlassPresetSelection(glassConfig, preset)?.let(onGlassConfigChange)
        }
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val horizontalPadding = 18.dp
            val availableWidth = (maxWidth - horizontalPadding * 2).coerceAtLeast(160.dp)
            val contentWidth = minOf(availableWidth, LiquidGlassMaxContentWidth)
            val compactHeight = maxHeight < 500.dp
            val pinnedCardHeight = minOf(contentWidth * 0.62f, maxHeight * 0.39f).coerceIn(148.dp, 290.dp)
            val scrollCardHeight = (contentWidth * 0.62f).coerceIn(156.dp, 270.dp)
            val bottomPadding = padding.calculateBottomPadding() + 28.dp

            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                if (!compactHeight) {
                    Spacer(Modifier.height(10.dp))
                    LiquidGlassPreviewCard(
                        config = glassConfig,
                        studio = s,
                        refractionEnabled = refraction,
                        previewSongs = previewSongs,
                        previewArtwork = art,
                        localOnlyMode = localOnlyMode,
                        maxCardHeight = pinnedCardHeight,
                        modifier = Modifier.padding(horizontal = horizontalPadding)
                    )
                    Spacer(Modifier.height(22.dp))
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = horizontalPadding)
                        .padding(top = if (compactHeight) 8.dp else 0.dp, bottom = bottomPadding),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Column(
                        modifier = Modifier.widthIn(max = LiquidGlassMaxContentWidth).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        if (compactHeight) {
                            LiquidGlassPreviewCard(
                                config = glassConfig,
                                studio = s,
                                refractionEnabled = refraction,
                                previewSongs = previewSongs,
                                previewArtwork = art,
                                localOnlyMode = localOnlyMode,
                                maxCardHeight = scrollCardHeight
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            LiquidGlassPresetCard(
                                selectedPreset = glassConfig.preset,
                                palette = glassPalette,
                                tokens = t,
                                onSelect = selectPreset
                            )
                            Text(
                                text = "Clear shows more of the content behind the glass. Tinted adds opacity for more contrast.",
                                color = t.secondaryText,
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            )
                            if (!auraTokens.isGlassEnabled) {
                                Text(
                                    text = "These settings apply to three-dot menus in ${t.preset.title}. Other surfaces keep the theme's own style.",
                                    color = t.secondaryText,
                                    fontSize = 12.5.sp,
                                    lineHeight = 17.sp,
                                    modifier = Modifier.padding(horizontal = 14.dp)
                                )
                            }
                        }
                        LiquidGlassMenuContrastCard(
                            checked = menuContrastEnabled,
                            enabled = menuGlassEnabled,
                            subtitle = when {
                                !s.flag("g.popup", true) -> "Enable three-dot menu glass in Advanced to adjust."
                                !glassConfig.isTranslucent -> "Not used while Opaque is selected."
                                else -> "Makes three-dot menus easier to read."
                            },
                            palette = glassPalette,
                            tokens = t,
                            onCheckedChange = { s.setFlag(MENU_CONTRAST_KEY, it) }
                        )
                        LiquidGlassAdvancedSection(
                            expanded = advancedExpanded,
                            onToggleExpanded = { advancedExpanded = !advancedExpanded },
                            glassConfig = glassConfig,
                            palette = glassPalette,
                            tokens = t,
                            onSelectPreset = selectPreset
                        ) {
                            StudioBlock("Tuning") {
                                if (glassConfig.preset != com.aman.auramusic.ui.theme.GlassStylePreset.OPAQUE_FALLBACK) {
                                    GlassFloatDial(
                                        label = "Blur radius",
                                        value = glassConfig.blurRadius.value.coerceAtLeast(1f),
                                        range = 1f..40f,
                                        display = "${glassConfig.blurRadius.value.roundToInt().coerceAtLeast(1)}dp"
                                    ) { next ->
                                        onGlassConfigChange(glassConfig.copy(blurRadius = next.coerceAtLeast(1f).dp))
                                    }
                                    GlassFloatDial(
                                        label = "Opacity",
                                        value = glassConfig.opacity,
                                        range = 0.05f..1f,
                                        display = "%.2f".format(glassConfig.opacity)
                                    ) { next ->
                                        onGlassConfigChange(glassConfig.copy(opacity = next))
                                    }
                                    GlassFloatDial(
                                        label = "Backdrop saturation",
                                        value = glassConfig.saturation,
                                        range = 1f..2.4f,
                                        display = "${(glassConfig.saturation * 100f).roundToInt()}%"
                                    ) { next ->
                                        onGlassConfigChange(glassConfig.copy(saturation = next))
                                    }
                                    GlassFloatDial(
                                        label = "Specular border alpha",
                                        value = glassConfig.borderAlpha,
                                        range = 0f..0.6f,
                                        display = "%.2f".format(glassConfig.borderAlpha)
                                    ) { next ->
                                        onGlassConfigChange(glassConfig.copy(borderAlpha = next))
                                    }
                                }
                                val activeTintName = com.aman.auramusic.ui.theme.AuraGlassConfig.TintSwatches
                                    .firstOrNull { (_, sw) ->
                                        com.aman.auramusic.ui.theme.AuraGlassConfig.encodeTintArgb(glassConfig.customTint) ==
                                            com.aman.auramusic.ui.theme.AuraGlassConfig.encodeTintArgb(sw)
                                    }?.first ?: "Custom"
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        if (glassConfig.preset == com.aman.auramusic.ui.theme.GlassStylePreset.OPAQUE_FALLBACK) "Surface color" else "Glass tint color",
                                        color = t.primaryText,
                                        fontSize = 14.sp
                                    )
                                    Text(
                                        activeTintName,
                                        color = t.accent,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Row(
                                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    com.aman.auramusic.ui.theme.AuraGlassConfig.TintSwatches.forEach { (_, swatch) ->
                                        val selected = com.aman.auramusic.ui.theme.AuraGlassConfig.encodeTintArgb(glassConfig.customTint) ==
                                            com.aman.auramusic.ui.theme.AuraGlassConfig.encodeTintArgb(swatch)
                                        Box(
                                            Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .background(swatch)
                                                .border(
                                                    width = if (selected) 2.dp else 1.dp,
                                                    color = if (selected) t.primaryText else t.divider,
                                                    shape = CircleShape
                                                )
                                                .clickable { onGlassConfigChange(glassConfig.copy(customTint = swatch)) }
                                        )
                                    }
                                }
                            }
                            if (glassConfig.preset != com.aman.auramusic.ui.theme.GlassStylePreset.OPAQUE_FALLBACK) {
                                StudioBlock("Refraction & Lens") {
                                    Choices("g.style", listOf("Liquid", "Blur", "Transparent"))
                                    if (s.get("g.style") != 2) Dial("g.resolution", "Backdrop resolution", 85, 100, "%", 30)
                                    if (s.get("g.style") == 0) {
                                        StudioSwitch("Refraction", refraction, setRefraction)
                                        if (refraction) {
                                            Dial("g.height", "Lens height", 14, 32)
                                            Dial("g.lens", "Lens amount", 18, 24)
                                            Toggle("g.depth", "Depth effect", true)
                                            Toggle("g.prism", "Chromatic aberration", true)
                                            Text("Lens effects require Android 13 or newer.", color = t.secondaryText, fontSize = 13.sp)
                                        }
                                    }
                                }
                            }
                            StudioBlock("Glass surfaces") {
                                Toggle("g.nav", "Glass Dock / Navigation bar", true)
                                Toggle("g.mini", "Mini player bar", true)
                                Toggle("lyricStrip.glass", "Live lyric strip", true)
                                Toggle("g.player", "Player buttons", true)
                                Toggle("g.popup", "Three-dot menus and player pop-ups", true)
                                Toggle("g.output", "Sound output popup", true)
                                Dial("g.round", "Pop-up corner radius", 30, 36, min = 22)
                            }
                            TextButton(onClick = {
                                s.reset(true)
                                setRefraction(true)
                                onGlassConfigChange(com.aman.auramusic.ui.theme.AuraGlassConfig.Clear)
                            }) { Text("Reset glass settings", color = t.accent) }
                        }
                    }
                }
            }
        }
        return
    }
    val palette = rememberArtworkPalette(art, true, true)
    Column(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 10.dp)
                .height(258.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(palette.midBg)
                .border(0.6.dp, t.cardBorder, RoundedCornerShape(22.dp))
        ) {
            StudioBackdrop(art, palette, true)
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = s.get("dim", 32) / 100f)))
                if (s.get("shape") == 0 && square && s.get("cardStyle") == 1) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0f to Color.White.copy(alpha = 0.16f),
                                    0.5f to Color.White.copy(alpha = 0.04f),
                                    1f to Color.Black.copy(alpha = 0.24f)
                                )
                            )
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier
                            .width(32.dp)
                            .height(3.5.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.35f))
                    )
                    val artClipShape = studioShape(s, if (square) s.get("radius", 12).dp else 0.dp)
                    val artShadowShape = if (s.get("shape") == 2) CircleShape else artClipShape
                    Box(
                        Modifier
                            .then(
                                if (square) Modifier.size((98f * s.get("scale", 100) / 100f).dp)
                                else Modifier.fillMaxWidth(0.58f).height(88.dp)
                            )
                            .shadow(
                                if (square && s.flag("shadow", true)) s.get("elevation", 14).dp else 0.dp,
                                artShadowShape,
                                clip = false
                            )
                            .clip(artClipShape)
                            .then(
                                if (s.get("shape") == 0 && square && s.get("cardStyle") == 1) {
                                    Modifier.border(
                                        0.85.dp,
                                        Brush.linearGradient(
                                            listOf(
                                                Color.White.copy(alpha = 0.45f),
                                                Color.White.copy(alpha = 0.08f),
                                                Color.White.copy(alpha = 0.30f)
                                            )
                                        ),
                                        RoundedCornerShape(s.get("radius", 12).dp)
                                    )
                                } else Modifier
                            )
                    ) {
                        EmptyArtworkPlaceholder(Modifier.fillMaxSize().studioRotation(s, true), art, 0.dp)
                        if (s.get("shape") == 1) VinylOverlay()
                    }
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Midnight Echoes",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                                Text(
                                    text = "Luna",
                                    color = Color.White.copy(alpha = 0.7f),
                                    fontSize = 11.5.sp,
                                    maxLines = 1
                                )
                            }
                            if (s.flag("badge", true)) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color.White.copy(alpha = 0.16f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "LOSSLESS",
                                        color = Color.White,
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        if (s.flag("player.lyricStrip", true)) {
                            val pAlign = s.get("player.lyricAlign", 1).coerceIn(0, 2)
                            val colAlign = when (pAlign) { 0 -> Alignment.Start; 2 -> Alignment.End; else -> Alignment.CenterHorizontally }
                            val tAlign = when (pAlign) { 0 -> androidx.compose.ui.text.style.TextAlign.Start; 2 -> androidx.compose.ui.text.style.TextAlign.End; else -> androidx.compose.ui.text.style.TextAlign.Center }
                            Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = colAlign) {
                                Text(
                                    text = "We drift beneath the neon glow",
                                    color = Color.White.copy(alpha = 0.9f),
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = tAlign,
                                    maxLines = 1,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (s.flag("player.lyricNext", false)) {
                                    Text(
                                        text = "Chasing rhythms soft and slow",
                                        color = Color.White.copy(alpha = 0.45f),
                                        fontSize = 9.5.sp,
                                        textAlign = tAlign,
                                        maxLines = 1,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                        StudioTrack(s.get("slider"), .42f, Color.White)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipPrevious,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.88f),
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(Modifier.width(16.dp))
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.22f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Pause,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(Modifier.width(16.dp))
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.88f),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        if (s.flag("volume", true)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VolumeUp,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.6f),
                                    modifier = Modifier.size(11.dp)
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(2.5.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.24f))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.68f)
                                            .fillMaxHeight()
                                            .background(Color.White)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp, 4.dp, 16.dp, padding.calculateBottomPadding() + 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            val activeShape = s.get("shape")
            val cardStyle = s.get("cardStyle")
            val isExtended = activeShape == 0 && square && cardStyle == 1
            StudioBlock("Presets") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    listOf(
                        Triple(0, "Card", "Square"),
                        Triple(1, "Vinyl", "Spinning"),
                        Triple(2, "Clover", "Sculpted")
                    ).forEach { (shapeId, title, subtitle) ->
                        val selected = activeShape == shapeId
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(18.dp))
                                .background(if (selected) t.accent.copy(alpha = 0.16f) else t.background.copy(alpha = 0.55f))
                                .border(
                                    width = if (selected) 1.5.dp else 0.6.dp,
                                    color = if (selected) t.accent else t.divider,
                                    shape = RoundedCornerShape(18.dp)
                                )
                                .clickable {
                                    s.set("shape", shapeId)
                                    setSquare(true)
                                    when (shapeId) {
                                        0 -> {
                                            s.set("design", 0)
                                            if (s.get("cardStyle") == 0) s.set("background", 7)
                                        }
                                        1 -> {
                                            s.set("design", 1)
                                            s.set("background", 1)
                                            s.setFlag("spin", true)
                                        }
                                        2 -> {
                                            s.set("design", 2)
                                            s.set("background", 4)
                                        }
                                    }
                                }
                                .padding(vertical = 12.dp, horizontal = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val miniShape: Shape = when (shapeId) {
                                1 -> CircleShape
                                2 -> CloverShape
                                else -> RoundedCornerShape(10.dp)
                            }
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(miniShape)
                                    .background(if (selected) t.accent else t.divider)
                            ) {
                                if (shapeId == 1) VinylOverlay()
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    title,
                                    color = if (selected) t.accent else t.primaryText,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.5.sp
                                )
                                Text(
                                    subtitle,
                                    color = t.secondaryText,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }
            if (activeShape == 0) {
                StudioBlock("Card style") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            Triple(0, "Full bleed", "Edge to edge"),
                            Triple(1, "Square", "Plain bg"),
                            Triple(2, "Extended", "Glass effect")
                        ).forEach { (id, label, hint) ->
                            val selected = when (id) {
                                0 -> !square
                                1 -> square && cardStyle == 0
                                else -> square && cardStyle == 1
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (selected) t.accent else t.background.copy(alpha = 0.55f))
                                    .border(0.6.dp, if (selected) t.accent else t.divider, RoundedCornerShape(14.dp))
                                    .clickable {
                                        when (id) {
                                            0 -> {
                                                setSquare(false)
                                                s.set("design", 3)
                                                s.set("background", 5)
                                            }
                                            1 -> {
                                                setSquare(true)
                                                s.set("cardStyle", 0)
                                                s.set("design", 0)
                                                s.set("background", 7)
                                            }
                                            else -> {
                                                setSquare(true)
                                                s.set("cardStyle", 1)
                                                s.set("design", 2)
                                                s.set("background", 9)
                                            }
                                        }
                                    }
                                    .padding(vertical = 10.dp, horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    label,
                                    color = if (selected) t.onAccent else t.primaryText,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.5.sp
                                )
                                Text(
                                    hint,
                                    color = if (selected) t.onAccent.copy(alpha = 0.8f) else t.secondaryText,
                                    fontSize = 10.5.sp
                                )
                            }
                        }
                    }
                    if (isExtended) {
                        Text(
                            "Extended uses a translucent liquid glass backdrop with specular artwork edges.",
                            color = t.secondaryText,
                            fontSize = 12.sp
                        )
                    }
                }
            }
            StudioBlock("Artwork options") {
                if (square) {
                    Dial("scale", "Cover size", 100, 100, "%", 60)
                    if (activeShape == 0) Dial("radius", "Corner radius", 12, 64)
                    Toggle("shadow", "Artwork shadow", true)
                    if (s.flag("shadow", true)) Dial("elevation", "Shadow elevation", 14, 42)
                    Toggle("zoom", "Zoom on play and pause", true)
                    if (activeShape == 1) Toggle("spin", "Spin vinyl", true)
                }
                StudioSwitch("Animated artwork", motion, setMotion)
                if (motion) {
                    Toggle("drift", "Full-bleed movement", true)
                    Toggle("motion.canvas", "Canvas video loops", true)
                    if (s.flag("motion.canvas", true)) {
                        Toggle("motion.wifiOnly", "Canvas on Wi-Fi only", false)
                        Dial("motion.dim", "Canvas opacity", 100, 100, "%", 30)
                        Dial("motion.speed", "Canvas speed", 100, 125, "%", 50)
                    }
                }
            }
            StudioBlock("Background") {
                Choices("background", backdrops)
                when (s.get("background")) {
                    2, 9 -> Dial("backBlur", "Artwork blur", 32, 64)
                    7 -> Swatches("solid", "Background colour", hues[0])
                    8 -> {
                        Dial("stops", "Colour stops", 3, 5, "", 2)
                        repeat(s.get("stops", 3).coerceIn(2, 5)) { i ->
                            Swatches("stop$i", "Colour ${i + 1}", hues[i % hues.size])
                        }
                        val defaultAngle = listOf(90, 0, 45).getOrElse(s.get("direction")) { 90 }
                        Dial("angle", "Gradient angle", defaultAngle, 360, " degrees")
                    }
                }
                Dial("dim", "Backdrop shade", 32, 85, "%")
                StudioSwitch("Dynamic artwork colours", dynamic, setDynamic)
            }
            StudioBlock("Controls") {
                Text("Progress slider", color = t.secondaryText, fontSize = 13.sp)
                Choices("slider", sliders)
                Toggle("badge", "Audio quality badge", true)
                Toggle("volume", "Volume slider", true)
                Toggle("device", "Output device name", true)
                Toggle("next", "Show Up Next")
            }
        TextButton(onClick = {
            s.reset(false)
            setSquare(true); setMotion(true); setDynamic(false)
        }) { Text("Reset player design", color = t.accent) }
        }
    }
}

@Composable
private fun GlassFloatDial(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    display: String,
    onChange: (Float) -> Unit
) {
    val t = ThemeProvider.tokens
    Row(Modifier.fillMaxWidth()) {
        Text(label, Modifier.weight(1f), color = t.primaryText)
        Text(display, color = t.secondaryText)
    }
    Slider(
        value = value.coerceIn(range.start, range.endInclusive),
        onValueChange = onChange,
        valueRange = range,
        colors = SliderDefaults.colors(thumbColor = t.accent, activeTrackColor = t.accent)
    )
}

@Composable
private fun StudioSwitch(title: String, value: Boolean, update: (Boolean) -> Unit) {
    val t = ThemeProvider.tokens
    Row(Modifier.fillMaxWidth().clickable { update(!value) }, verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), color = t.primaryText)
        Switch(value, update, colors = SwitchDefaults.colors(checkedTrackColor = t.accent))
    }
}

private val CloverShape: Shape = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return@GenericShape
    moveTo(w * .5f, h * .06f)
    cubicTo(w * .78f, 0f, w, h * .22f, w * .94f, h * .5f)
    cubicTo(w, h * .78f, w * .78f, h, w * .5f, h * .94f)
    cubicTo(w * .22f, h, 0f, h * .78f, w * .06f, h * .5f)
    cubicTo(0f, h * .22f, w * .22f, 0f, w * .5f, h * .06f)
    close()
}

internal fun studioShape(s: PlayerStudio, radius: Dp): Shape = when (s.get("shape")) {
    1 -> CircleShape
    2 -> CloverShape
    else -> RoundedCornerShape(radius)
}

@Composable
internal fun Modifier.studioRotation(s: PlayerStudio, playing: Boolean): Modifier {
    val shouldSpin = s.get("shape") == 1 && s.flag("spin", true)
    val angle = remember { Animatable(0f) }
    LaunchedEffect(playing, shouldSpin) {
        if (!shouldSpin) {
            angle.snapTo(0f)
        } else if (playing && android.animation.ValueAnimator.areAnimatorsEnabled()) {
            val start = angle.value % 360f
            angle.snapTo(start)
            angle.animateTo(
                start + 360f,
                infiniteRepeatable(tween(20000, easing = LinearEasing))
            )
        }
    }
    return graphicsLayer {
        rotationZ = if (shouldSpin) angle.value else 0f
    }
}

@Composable
internal fun VinylOverlay() {
    Canvas(Modifier.fillMaxSize()) {
        val r = size.minDimension / 2
        drawCircle(Color.Black.copy(alpha = .6f), r*.6f, style = androidx.compose.ui.graphics.drawscope.Stroke(r*.8f))
        repeat(18) { drawCircle(Color.White.copy(alpha = .14f), r*(.43f + it*.03f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(1f)) }
        drawCircle(Color.Black, r*.048f)
    }
}

@Composable
internal fun StudioBackdrop(art: String, palette: ArtworkPaletteColors, playing: Boolean) {
    val s = LocalPlayerStudio.current
    val bg = s.get("background")
    val colors = listOf(palette.topBg, palette.midBg, palette.bottomBg)
    when (bg) {
        0 -> Unit
        1 -> Box(Modifier.fillMaxSize().background(Brush.verticalGradient(colors)))
        2, 9 -> {
            EmptyArtworkPlaceholder(Modifier.fillMaxSize().scale(1.16f).blur(s.get("backBlur",32).dp),art,0.dp)
            if (bg == 9) Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(
                Color.White.copy(alpha=.24f), Color.Transparent, Color.Black.copy(alpha=.52f)))))
        }
        4 -> Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(palette.glow,palette.midBg,Color.Black))))
        7 -> Box(Modifier.fillMaxSize().background(s.color("solid",hues[0])))
        8 -> {
            val stops = List(s.get("stops",3)) { s.color("stop$it", hues[it]) }
            val radians = s.get("angle",listOf(90,0,45)[s.get("direction")]) * PI.toFloat() / 180f
            Canvas(Modifier.fillMaxSize()) {
                val unit = Offset(cos(radians), sin(radians))
                val span = unit * (abs(unit.x)*center.x + abs(unit.y)*center.y)
                drawRect(Brush.linearGradient(stops, center-span, center+span))
            }
        }
        else -> {
            val phase = if (playing && android.animation.ValueAnimator.areAnimatorsEnabled())
                rememberInfiniteTransition(label="ambient").animateFloat(0f, 6.283f,
                    infiniteRepeatable(tween(18000,easing=LinearEasing)),label="mesh")
            else remember { mutableFloatStateOf(0f) }
            Canvas(Modifier.fillMaxSize()) {
                drawRect(palette.bottomBg)
                val n = if (bg == 3) 1 else 4
                repeat(n) { i ->
                    val angle = phase.value * (if (bg == 6) i + 1f else 1f) + i * 1.57f
                    val origin = Offset(size.width*(.5f+.33f*cos(angle)),size.height*(.5f+.38f*sin(angle)))
                    val c = listOf(palette.accent,palette.topBg,palette.glow,palette.midBg)[i]
                    drawRect(Brush.radialGradient(listOf(c,c.copy(alpha=0f)),origin,size.maxDimension*.84f))
                }
            }
        }
    }
}

@Composable
internal fun StudioTrack(style: Int, fraction: Float, accent: Color) {
    Canvas(Modifier.fillMaxWidth().height(22.dp)) {
        val pivot = fraction * size.width
        val inactive = Color.White.copy(alpha=.28f)
        if (style == 3) {
            val count = (size.width / 4.dp.toPx()).toInt().coerceAtLeast(1)
            repeat(count) { i ->
                val x = size.width * (i + .5f) / count
                val dy = size.height * (.1f + .31f * abs(sin(i*1.42f)*cos(i*.28f)))
                drawLine(if (x <= pivot) accent else inactive, Offset(x,center.y-dy),Offset(x,center.y+dy),2.dp.toPx(), StrokeCap.Round)
            }
        } else if (style == 1) {
            var prev = Offset(0f,center.y)
            repeat(180) { i ->
                val x = (i+1)*size.width/180
                val next = Offset(x,center.y+sin((i+1)*.56f)*size.height*.20f)
                drawLine(if (x <= pivot) accent else inactive, prev,next,2.dp.toPx(),StrokeCap.Round)
                prev = next
            }
        } else {
            val width = if (style == 2) 2.dp.toPx() else 6.dp.toPx()
            drawLine(inactive,Offset(0f,center.y),Offset(size.width,center.y),width,StrokeCap.Round)
            drawLine(accent,Offset(0f,center.y),Offset(pivot,center.y),width,StrokeCap.Round)
        }
        drawCircle(Color.White,4.dp.toPx(), Offset(pivot,center.y))
    }
}
