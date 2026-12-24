package com.aman.auramusic.ui.applemusic

import android.content.Context
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.aman.auramusic.ui.theme.engine.*
import kotlin.math.*

internal val LocalPlayerStudio = staticCompositionLocalOf<PlayerStudio> { error("Player studio unavailable") }

internal class PlayerStudio(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("aura_player_studio", Context.MODE_PRIVATE)
    private val values = mutableStateMapOf<String, Int>().apply {
        prefs.all.forEach { (key, value) -> if (value is Int) put(key, value) }
    }
    var hidden by mutableStateOf(prefs.getStringSet("hidden", emptySet()).orEmpty().toSet())
        private set
    fun hide(paths: Set<String>) {
        hidden = paths.toSet()
        prefs.edit().putStringSet("hidden", hidden).apply()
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
        values.keys.filter { it != "grid" && !it.startsWith("library") && it.startsWith("g.") == glass }.forEach {
            values.remove(it)
            editor.remove(it)
        }
        editor.apply()
    }
    fun glass(base: AuraGlassStyle): AuraGlassStyle {
        if (values.keys.none { it.startsWith("g.") }) return base
        return base.copy(
            blurDp = if (get("g.style") == 2) 0f else get("g.blur", 18).toFloat(),
            vibrancy = get("g.vibrancy", 100) / 100f,
            lensHeightDp = get("g.height", 22).toFloat(), lensAmountDp = get("g.lens", 14).toFloat(),
            refraction = get("g.style") == 0 && flag("g.refraction", base.refraction),
            depthEffect = flag("g.depth"), chromaticAberration = flag("g.prism"),
            backdropResolution = values["g.resolution"]?.div(100f),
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
    dynamic: Boolean, setDynamic: (Boolean) -> Unit, refraction: Boolean, setRefraction: (Boolean) -> Unit) {
    val t = ThemeProvider.tokens
    val s = LocalPlayerStudio.current
    val palette = rememberArtworkPalette(art, true, true)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
        .padding(16.dp, 6.dp, 16.dp, padding.calculateBottomPadding() + 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(24.dp)).background(palette.midBg)) {
            if (!glass) StudioBackdrop(art, palette, true)
            if (glass) {
                val enabled = s.flag("g.player",true) && s.get("g.style") != 2
                val source = rememberGlassBackdropState(enabled, allowOutsideThemePreset = true)
                val shape = RoundedCornerShape(32.dp)
                Box(Modifier.fillMaxSize().glassBackdropSource(source)) {
                    EmptyArtworkPlaceholder(Modifier.fillMaxSize(), art, 0.dp)
                }
                Box(Modifier.align(Alignment.Center).padding(24.dp).fillMaxWidth().height(66.dp)
                    .clip(shape).glassFrost(source, blurRadius = s.get("g.blur",18).dp,
                        refractionShape = shape, allowOutsideThemePreset = true,
                        onDrawFrosted = {}, onDrawFallback = {}).playerGlass(shape), contentAlignment = Alignment.Center) {
                    Text("Now playing", color = Color.White, fontWeight = FontWeight.Bold)
                }
            } else {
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
                Box(Modifier.align(Alignment.Center).then(if (square) Modifier.size((152f * s.get("scale",100) / 100f).dp) else Modifier.fillMaxSize())
                    .shadow(if (square && s.flag("shadow",true)) s.get("elevation",14).dp else 0.dp,
                        studioShape(s, if (square) s.get("radius",12).dp else 0.dp), clip = true)
                    .then(
                        if (s.get("shape") == 0 && square && s.get("cardStyle") == 1) {
                            Modifier.border(
                                0.85.dp,
                                Brush.linearGradient(
                                    listOf(Color.White.copy(alpha = 0.45f), Color.White.copy(alpha = 0.08f), Color.White.copy(alpha = 0.30f))
                                ),
                                RoundedCornerShape(s.get("radius", 12).dp)
                            )
                        } else Modifier
                    )) {
                    EmptyArtworkPlaceholder(Modifier.fillMaxSize().studioRotation(s, true), art, 0.dp)
                    if (s.get("shape") == 1) VinylOverlay()
                }
                Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(18.dp)) {
                    StudioTrack(s.get("slider"), .42f, Color.White)
                }
            }
        }
        if (!glass) {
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
            StudioBlock("Fullscreen lyric") {
                Toggle("player.lyricStrip", "Show live lyric above scrubber", true)
                if (s.flag("player.lyricStrip", true)) {
                    Toggle("player.lyricNext", "Show next line preview", false)
                    Toggle("player.lyricFade", "Smooth line transition", true)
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
            StudioBlock("Controls & mini player") {
                Text("Progress slider", color = t.secondaryText, fontSize = 13.sp)
                Choices("slider", sliders)
                Toggle("badge", "Audio quality badge", true)
                Toggle("volume", "Volume slider", true)
                Toggle("device", "Output device name", true)
                Toggle("next", "Show Up Next")
                Toggle("hideThumb", "Hide mini player artwork")
                Dial("thumbRadius", "Mini player corner radius", 8, 24)
            }
        } else {
            StudioBlock("Liquid glass") {
                Choices("g.style",listOf("Liquid","Blur","Transparent"))
                Dial("g.vibrancy","Vibrancy",100,200,"%")
                if (s.get("g.style") != 2) Dial("g.blur","Blur radius",18,32)
                if (s.get("g.style") != 2) Dial("g.resolution","Backdrop resolution",100,100,"%",30)
                if (s.get("g.style") == 0) {
                    StudioSwitch("Refraction",refraction,setRefraction)
                    if (refraction) {
                        Dial("g.height","Lens height",22,32)
                        Dial("g.lens","Lens amount",14,24)
                        Toggle("g.depth","Depth effect")
                        Toggle("g.prism","Chromatic aberration")
                        Text("Lens effects require Android 13 or newer.", color = t.secondaryText, fontSize = 13.sp)
                    }
                }
            }
            StudioBlock("Appearance") {
                Swatches("g.tint","Surface tint",hues[0])
                Dial("g.opacity","Surface opacity",32,100,"%")
                Swatches("g.puck","Selection colour",Color.White)
                Dial("g.puckOpacity","Selection opacity",25,100,"%")
                Swatches("g.rim","Highlight colour",Color.White)
                Dial("g.highlight","Highlight opacity",55,100,"%")
                Toggle("g.contrast","Adaptive contrast",true)
                if (!s.flag("g.contrast",true)) Swatches("g.text","Navigation text",Color.White)
            }
            StudioBlock("Glass surfaces") {
                Toggle("g.nav","Liquid navigation bar",true)
                Toggle("g.mini","Liquid mini player",true)
                Toggle("g.collapse","Collapse on scroll (Home · Player · Search)",true)
                Toggle("g.player","Player buttons",true)
                Toggle("g.popup","Player pop-ups",true)
                Dial("g.round","Pop-up corner radius",27,44)
            }
        }
        TextButton(onClick = {
            s.reset(glass)
            if (glass) setRefraction(true) else { setSquare(true); setMotion(true); setDynamic(false) }
        }) { Text("Reset " + if (glass) "glass settings" else "player design", color = t.accent) }
    }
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
    moveTo(w * .5f, h * .075f)
    cubicTo(w * .77f, -h * .14f, w * 1.14f, h * .23f, w * .925f, h * .5f)
    cubicTo(w * 1.14f, h * .77f, w * .77f, h * 1.14f, w * .5f, h * .925f)
    cubicTo(w * .23f, h * 1.14f, -w * .14f, h * .77f, w * .075f, h * .5f)
    cubicTo(-w * .14f, h * .23f, w * .23f, -h * .14f, w * .5f, h * .075f)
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
