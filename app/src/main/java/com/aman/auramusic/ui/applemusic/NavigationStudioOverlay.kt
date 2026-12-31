package com.aman.auramusic.ui.applemusic

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.aman.auramusic.online.lyrics.model.LyricsLine
import com.aman.auramusic.online.lyrics.model.SongLyrics
import com.aman.auramusic.ui.theme.engine.AuraNavDestination
import com.aman.auramusic.ui.theme.engine.AuraNavStyle
import com.aman.auramusic.ui.theme.engine.NavColorSource
import com.aman.auramusic.ui.theme.engine.NavIndicator
import com.aman.auramusic.ui.theme.engine.NavLabelMode
import com.aman.auramusic.ui.theme.engine.NavMotion
import com.aman.auramusic.ui.theme.engine.NavStyleSpec
import com.aman.auramusic.ui.theme.engine.NavSurfaceTone
import com.aman.auramusic.ui.theme.engine.NavTuning
import com.aman.auramusic.ui.theme.engine.NavigationStudioSettings
import com.aman.auramusic.ui.theme.engine.ThemePreset
import com.aman.auramusic.ui.theme.engine.ThemeProvider
import com.aman.auramusic.ui.theme.engine.ThemeTokens
import kotlin.math.roundToInt

private val NavStudioCardShape = RoundedCornerShape(22.dp)
private val NavStudioStageShape = RoundedCornerShape(28.dp)
private val NavDemoArtworkSeed = NavArtworkSeed(
    primary = Color(0xFFFF5F6D),
    secondary = Color(0xFF4A2545)
)
private val CustomAccentSwatches = listOf(
    Color(0xFFFA2D48),
    Color(0xFF1ED760),
    Color(0xFFFF0033),
    Color(0xFF5E8BFF),
    Color(0xFF9C6BFF),
    Color(0xFFFF9F1C),
    Color(0xFF00C2B2),
    Color(0xFFFFFFFF)
)

private fun navReorderStep(
    order: List<AuraNavDestination>,
    destination: AuraNavDestination,
    offset: Float,
    heights: Map<AuraNavDestination, Int>
): Pair<List<AuraNavDestination>, Float>? {
    val position = order.indexOf(destination)
    if (position < 0) return null
    val nextHeight = order.getOrNull(position + 1)?.let(heights::get)?.toFloat()
    val previousHeight = order.getOrNull(position - 1)?.let(heights::get)?.toFloat()
    return when {
        nextHeight != null && offset > nextHeight / 2f ->
            order.toMutableList().apply { add(position + 1, removeAt(position)) } to (offset - nextHeight)
        previousHeight != null && offset < -previousHeight / 2f ->
            order.toMutableList().apply { add(position - 1, removeAt(position)) } to (offset + previousHeight)
        else -> null
    }
}

@Composable
fun NavigationStudioOverlay(
    settings: NavigationStudioSettings,
    onUpdate: (NavigationStudioSettings) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = ThemeProvider.tokens
    val view = LocalView.current
    val latest by rememberUpdatedState(settings)
    var draft by remember { mutableStateOf<NavTuning?>(null) }
    var confirmRestore by remember { mutableStateOf(false) }
    var previewTab by remember { mutableStateOf(AppleMusicTab.HOME) }
    var previewCompact by remember { mutableStateOf(false) }

    val style = settings.style
    val spec = remember(style) { NavigationStudioSettings.spec(style) }
    val tuning = draft ?: settings.activeTuning()

    val commit: (NavTuning) -> Unit = { next ->
        val current = latest
        onUpdate(current.updateTuning(current.style) { next })
        draft = null
    }
    val preview: (NavTuning) -> Unit = { next -> draft = next.normalized(style) }

    var dragging by remember { mutableStateOf<AuraNavDestination?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var workingOrder by remember(style, tuning.order) { mutableStateOf(tuning.order) }
    val rowHeights = remember { mutableStateMapOf<AuraNavDestination, Int>() }

    fun destinationLabel(dest: AuraNavDestination): String = when (dest) {
        AuraNavDestination.NEW -> when (tokens.preset) {
            ThemePreset.YOUTUBE_MUSIC -> "Explore"
            ThemePreset.SPOTIFY -> "Browse"
            else -> "New"
        }
        else -> dest.defaultLabel
    }

    fun moveBy(dest: AuraNavDestination, delta: Int) {
        val index = workingOrder.indexOf(dest)
        val target = index + delta
        if (index < 0 || target !in workingOrder.indices) return
        val next = workingOrder.toMutableList().apply { add(target, removeAt(index)) }
        workingOrder = next
        commit(tuning.copy(order = next))
        if (tuning.haptics) view.performNavHaptic()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(tokens.background)
            .statusBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    onClick = onClose,
                    size = 40.dp,
                    iconSize = 22.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Navigation Studio",
                        color = tokens.primaryText,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = style.title,
                        color = tokens.accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                TextButton(
                    onClick = { confirmRestore = true },
                    enabled = settings != NavigationStudioSettings()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = null,
                        tint = if (settings != NavigationStudioSettings()) tokens.accent else tokens.tertiaryText,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Default",
                        color = if (settings != NavigationStudioSettings()) tokens.accent else tokens.tertiaryText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Pinned live interactive preview stage
            NavStudioStage(
                settings = settings.copy(
                    tunings = settings.tunings + (style to tuning)
                ),
                selectedTab = previewTab,
                previewCompact = previewCompact,
                tokens = tokens,
                onToggleCompact = { previewCompact = !previewCompact },
                onSelectTab = { previewTab = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 48.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "nav-style-label") {
                    Text(
                        text = "BAR STYLE",
                        color = tokens.secondaryText,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }

                item(key = "nav-styles-carousel") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(AuraNavStyle.studioOrder, key = { it.storageId }) { option ->
                            NavStylePreviewCard(
                                option = option,
                                selected = option == style,
                                optionSettings = NavigationStudioSettings(
                                    style = option,
                                    tunings = settings.tunings
                                ),
                                tokens = tokens,
                                onClick = {
                                    if (option != latest.style) {
                                        draft = null
                                        onUpdate(latest.withStyle(option))
                                        view.performNavHaptic()
                                    }
                                }
                            )
                        }
                    }
                }

                item(key = "nav-style-desc") {
                    Text(
                        text = "${style.title} · ${style.description}",
                        color = tokens.secondaryText,
                        fontSize = 12.5.sp,
                        lineHeight = 17.sp,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }

                // Destinations order & visibility
                item(key = "nav-dest-header") {
                    Column(modifier = Modifier.padding(top = 6.dp, start = 4.dp, end = 4.dp)) {
                        Text(
                            text = "DESTINATIONS",
                            color = tokens.secondaryText,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            text = "Hold the drag handle or tap arrows to reorder any tab. Home and Search are always shown.",
                            color = tokens.tertiaryText,
                            fontSize = 12.sp
                        )
                    }
                }

                items(workingOrder, key = { "dest-${it.storageId}" }) { dest ->
                    val index = workingOrder.indexOf(dest)
                    val isDragging = dragging == dest
                    val isEssential = dest in AuraNavDestination.essential
                    val isVisible = dest !in tuning.hidden

                    Row(
                        modifier = Modifier
                            .zIndex(if (isDragging) 1f else 0f)
                            .graphicsLayer {
                                translationY = if (isDragging) dragOffset else 0f
                                val s = if (isDragging) 1.02f else 1f
                                scaleX = s
                                scaleY = s
                            }
                            .onSizeChanged { rowHeights[dest] = it.height }
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (isDragging) tokens.elevatedSurface else tokens.cardBackground)
                            .border(
                                1.dp,
                                if (isDragging) tokens.accent.copy(alpha = 0.6f) else tokens.cardBorder,
                                RoundedCornerShape(18.dp)
                            )
                            .padding(start = 4.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .semantics { contentDescription = "Drag ${destinationLabel(dest)}" }
                                .pointerInput(dest) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = {
                                            dragging = dest
                                            dragOffset = 0f
                                            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS, HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING)
                                        },
                                        onDragEnd = {
                                            dragging = null
                                            dragOffset = 0f
                                            val current = latest.activeTuning()
                                            if (workingOrder != current.order) commit(current.copy(order = workingOrder))
                                        },
                                        onDragCancel = {
                                            dragging = null
                                            dragOffset = 0f
                                        },
                                        onDrag = { change, amount ->
                                            change.consume()
                                            dragOffset += amount.y
                                            navReorderStep(workingOrder, dest, dragOffset, rowHeights)?.let { (nextOrder, nextOffset) ->
                                                workingOrder = nextOrder
                                                dragOffset = nextOffset
                                                view.performNavHaptic(dragTick = true)
                                            }
                                        }
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DragIndicator,
                                contentDescription = null,
                                tint = tokens.secondaryText
                            )
                        }
                        Text(
                            text = destinationLabel(dest),
                            color = tokens.primaryText,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { moveBy(dest, -1) },
                            enabled = index > 0,
                            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowUpward,
                                contentDescription = "Move ${destinationLabel(dest)} up",
                                tint = if (index > 0) tokens.secondaryText else tokens.tertiaryText.copy(alpha = 0.4f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = { moveBy(dest, 1) },
                            enabled = index < workingOrder.lastIndex,
                            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowDownward,
                                contentDescription = "Move ${destinationLabel(dest)} down",
                                tint = if (index < workingOrder.lastIndex) tokens.secondaryText else tokens.tertiaryText.copy(alpha = 0.4f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        if (isEssential) {
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 6.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(tokens.inputBackground)
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Always on",
                                    color = tokens.secondaryText,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        } else {
                            Switch(
                                checked = isVisible,
                                onCheckedChange = { shown -> commit(tuning.withVisibility(dest, shown)) },
                                modifier = Modifier.semantics { contentDescription = "Show ${destinationLabel(dest)}" },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = tokens.onAccent,
                                    checkedTrackColor = tokens.accent
                                )
                            )
                        }
                    }
                }

                // All Aura Music Glass + Navigation Studio customization groups
                navStudioOptionGroups(style, tuning, spec, tokens, preview, commit)

                item(key = "nav-reset-current") {
                    val hasChanges = style in settings.normalized().tunings
                    OutlinedButton(
                        onClick = {
                            draft = null
                            onUpdate(latest.resetStyle(latest.style))
                            view.performNavHaptic()
                        },
                        enabled = hasChanges,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .navigationBarsPadding()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = null,
                            tint = if (hasChanges) tokens.accent else tokens.tertiaryText
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Reset ${style.title}",
                            color = if (hasChanges) tokens.accent else tokens.tertiaryText,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }

    if (confirmRestore) {
        AlertDialog(
            onDismissRequest = { confirmRestore = false },
            containerColor = tokens.dialogBackground,
            titleContentColor = tokens.primaryText,
            textContentColor = tokens.secondaryText,
            title = { Text("Restore default navigation?") },
            text = { Text("This resets the selected bar style and all custom tuning back to Glass Dock defaults.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        draft = null
                        onUpdate(NavigationStudioSettings())
                        confirmRestore = false
                    }
                ) {
                    Text("Restore", color = tokens.accent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmRestore = false }) {
                    Text("Cancel", color = tokens.secondaryText)
                }
            }
        )
    }
}

private fun LazyListScope.navStudioOptionGroups(
    style: AuraNavStyle,
    tuning: NavTuning,
    spec: NavStyleSpec,
    tokens: ThemeTokens,
    preview: (NavTuning) -> Unit,
    commit: (NavTuning) -> Unit
) {
    if (style.floating) {
        item(key = "group-capsule-options") {
            NavStudioGroupCard("Capsule Options", tokens) {
                NavStudioToggleRow(
                    title = "3D Depth Bend",
                    subtitle = "Radial corner lens curvature",
                    checked = tuning.depthEffect,
                    tokens = tokens,
                    onCheckedChange = { commit(tuning.copy(depthEffect = it)) }
                )
                NavStudioToggleRow(
                    title = "Lifted Glass Pill",
                    subtitle = "Active pill rises and stretches into glass on tap or drag",
                    checked = tuning.liftedPill,
                    tokens = tokens,
                    onCheckedChange = { commit(tuning.copy(liftedPill = it)) }
                )
                NavStudioToggleRow(
                    title = "Detached Search Orb",
                    subtitle = "Pair capsule with a separate floating circular Search button",
                    checked = tuning.separateSearchOrb,
                    tokens = tokens,
                    onCheckedChange = { commit(tuning.copy(separateSearchOrb = it)) }
                )
                val studio = LocalPlayerStudio.current
                NavStudioToggleRow(
                    title = "Collapse on Scroll",
                    subtitle = "Fold bar to Home · Player · Search while scrolling",
                    checked = studio.flag("g.collapse", tuning.scrollCollapse),
                    tokens = tokens,
                    onCheckedChange = {
                        studio.setFlag("g.collapse", it)
                        commit(tuning.copy(scrollCollapse = it))
                    }
                )
            }
        }
    }

    item(key = "group-indicator") {
        NavStudioGroupCard("Indicator", tokens) {
            NavChipRow(
                options = spec.indicators,
                selected = tuning.indicator,
                label = { it.label },
                tokens = tokens,
                onSelect = { commit(tuning.copy(indicator = it)) }
            )
            if (tuning.indicator != NavIndicator.None) {
                NavStudioSliderRow(
                    title = "Indicator Size",
                    value = tuning.indicatorScale,
                    range = NavTuning.INDICATOR_SCALE_RANGE,
                    unit = "%",
                    tokens = tokens,
                    onPreview = { preview(tuning.copy(indicatorScale = it)) },
                    onCommit = { commit(tuning.copy(indicatorScale = it)) }
                )
            }
        }
    }

    item(key = "group-icons-labels") {
        NavStudioGroupCard("Icons & Labels", tokens) {
            NavGroupCaption("Label Mode", tokens)
            NavChipRow(
                options = NavLabelMode.entries,
                selected = tuning.labels,
                label = { it.label },
                tokens = tokens,
                onSelect = { commit(tuning.copy(labels = it)) }
            )
            NavStudioSliderRow(
                title = "Icon Size",
                value = tuning.iconDp,
                range = NavTuning.ICON_RANGE,
                unit = "dp",
                tokens = tokens,
                onPreview = { preview(tuning.copy(iconDp = it)) },
                onCommit = { commit(tuning.copy(iconDp = it)) }
            )
            NavStudioSliderRow(
                title = "Inactive Opacity",
                value = tuning.inactiveAlpha,
                range = NavTuning.INACTIVE_RANGE,
                unit = "%",
                tokens = tokens,
                onPreview = { preview(tuning.copy(inactiveAlpha = it)) },
                onCommit = { commit(tuning.copy(inactiveAlpha = it)) }
            )
        }
    }

    item(key = "group-colors") {
        NavStudioGroupCard("Colors & Surface", tokens) {
            NavGroupCaption("Accent Source", tokens)
            NavChipRow(
                options = NavColorSource.entries,
                selected = tuning.colorSource,
                label = { it.label },
                tokens = tokens,
                singleRow = true,
                onSelect = { commit(tuning.copy(colorSource = it)) }
            )
            if (tuning.colorSource == NavColorSource.Artwork) {
                Text(
                    text = "Tints the bar dynamically using colors extracted from the currently playing song.",
                    color = tokens.tertiaryText,
                    fontSize = 11.5.sp
                )
            }
            if (tuning.colorSource == NavColorSource.Custom) {
                NavCustomColorPicker(
                    accentArgb = tuning.accent,
                    tokens = tokens,
                    onPreview = { preview(tuning.copy(accent = it)) },
                    onCommit = { commit(tuning.copy(accent = it)) }
                )
            }
            NavGroupCaption("Surface Tone", tokens)
            NavChipRow(
                options = NavSurfaceTone.entries,
                selected = tuning.surfaceTone,
                label = { it.label },
                tokens = tokens,
                onSelect = { commit(tuning.copy(surfaceTone = it)) }
            )
            if (spec.backgrounds.size > 1) {
                NavGroupCaption("Background Fill", tokens)
                NavChipRow(
                    options = spec.backgrounds,
                    selected = tuning.background,
                    label = { it.label },
                    tokens = tokens,
                    onSelect = { commit(tuning.copy(background = it)) }
                )
            }
            Text(
                text = "Contrast clamping automatically keeps icons and labels readable over any color.",
                color = tokens.tertiaryText,
                fontSize = 11.5.sp
            )
        }
    }

    item(key = "group-motion") {
        val view = LocalView.current
        NavStudioGroupCard(if (style.floating) "Motion & Haptics" else "Haptics", tokens) {
            if (style.floating) {
                NavStudioMotionSlider(
                    selected = tuning.motion,
                    tokens = tokens,
                    onSelect = { commit(tuning.copy(motion = it)) }
                )
            }
            val toggleHaptics: (Boolean) -> Unit = { enabled ->
                commit(tuning.copy(haptics = enabled))
                if (enabled) view.performNavHaptic()
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { toggleHaptics(!tuning.haptics) }
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Haptic Feedback",
                        color = tokens.primaryText,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Crisp tick when switching or dragging tabs",
                        color = tokens.secondaryText,
                        fontSize = 11.5.sp
                    )
                }
                Switch(
                    checked = tuning.haptics,
                    onCheckedChange = toggleHaptics,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = tokens.onAccent,
                        checkedTrackColor = tokens.accent
                    )
                )
            }
        }
    }
}

@Composable
private fun NavStudioStage(
    settings: NavigationStudioSettings,
    selectedTab: AppleMusicTab,
    previewCompact: Boolean,
    tokens: ThemeTokens,
    onToggleCompact: () -> Unit,
    onSelectTab: (AppleMusicTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeArtwork = LocalNavArtworkSeed.current ?: NavDemoArtworkSeed
    Column(
        modifier = modifier
            .clip(NavStudioStageShape)
            .background(
                Brush.verticalGradient(
                    listOf(tokens.elevatedSurface, tokens.surface)
                )
            )
            .border(1.dp, tokens.cardBorder, NavStudioStageShape)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "LIVE PREVIEW · TAP TABS",
                color = tokens.tertiaryText,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.7.sp
            )
            val isCollapsibleStyle = settings.style.floating && settings.activeTuning().scrollCollapse
            if (isCollapsibleStyle) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (previewCompact) tokens.accent.copy(alpha = 0.2f) else tokens.inputBackground)
                        .clickable(onClick = onToggleCompact)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (previewCompact) "Compact" else "Expanded",
                        color = if (previewCompact) tokens.accent else tokens.secondaryText,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            listOf(activeArtwork.primary, tokens.accent, activeArtwork.secondary).forEachIndexed { idx, tint ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    tint.copy(alpha = 0.34f - idx * 0.05f),
                                    tokens.cardBackground.copy(alpha = 0.55f)
                                )
                            )
                        )
                )
            }
        }
        val demoLyrics = remember {
            SongLyrics(
                trackName = "Midnight Echoes",
                artistName = "Luna",
                lines = listOf(
                    LyricsLine("We drift beneath the neon glow", 0L, 4000L),
                    LyricsLine("Chasing rhythms soft and slow", 4000L, 8000L),
                    LyricsLine("Every heartbeat starts to fade", 8000L, 12000L)
                ),
                isSynced = true
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        val stageMorph by animateFloatAsState(
            targetValue = if (previewCompact) 1f else 0f,
            animationSpec = if (previewCompact) {
                spring(dampingRatio = 0.84f, stiffness = 320f)
            } else {
                spring(dampingRatio = 0.78f, stiffness = 280f)
            },
            label = "nav_studio_stage_morph"
        )
        val demoTrack = remember {
            AppleMusicTrackUi(
                title = "Midnight Echoes",
                artist = "Luna",
                progress = 0.42f,
                isPlaying = true
            )
        }
        CompositionLocalProvider(LocalNavArtworkSeed provides activeArtwork) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = if (settings.style.floating) 14.dp else 0.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                LiveLyricStrip(
                    lyrics = demoLyrics,
                    positionMs = 1500L,
                    onClick = {},
                    sampleBackdrop = false,
                    isDockCollapsed = settings.style.floating && settings.activeTuning().scrollCollapse && previewCompact
                )
                if (settings.style.floating) {
                    LiquidCapsuleDockMorphContainer(
                        settings = settings,
                        track = demoTrack,
                        selectedTab = selectedTab,
                        compactionFraction = if (settings.style.floating && settings.activeTuning().scrollCollapse) stageMorph else 0f,
                        onExpandDock = { if (previewCompact) onToggleCompact() },
                        onSelectTab = onSelectTab,
                        onExpandPlayer = {},
                        onTogglePlayPause = {},
                        onNext = {},
                        onPrevious = {},
                        applySystemInset = false,
                        glass = null
                    )
                } else {
                    AuraMusicStyledNavigationBar(
                        settings = settings,
                        selectedTab = selectedTab,
                        isMinimized = false,
                        onSelectTab = onSelectTab,
                        glass = null,
                        applySystemInset = false,
                        isConnectedToMiniPlayer = false
                    )
                }
            }
        }
    }
}

@Composable
private fun NavStylePreviewCard(
    option: AuraNavStyle,
    selected: Boolean,
    optionSettings: NavigationStudioSettings,
    tokens: ThemeTokens,
    onClick: () -> Unit
) {
    val activeArtwork = LocalNavArtworkSeed.current ?: NavDemoArtworkSeed
    Column(
        modifier = Modifier
            .width(176.dp)
            .clip(NavStudioCardShape)
            .background(tokens.cardBackground)
            .border(
                width = if (selected) 2.2.dp else 1.dp,
                color = if (selected) tokens.accent else tokens.cardBorder,
                shape = NavStudioCardShape
            )
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics {
                this.selected = selected
                contentDescription = option.title
            }
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(tokens.background),
            contentAlignment = Alignment.BottomCenter
        ) {
            CompositionLocalProvider(LocalNavArtworkSeed provides activeArtwork) {
                Box(
                    modifier = Modifier
                        .requiredWidth(356.dp)
                        .padding(bottom = if (option.floating) 8.dp else 0.dp)
                        .graphicsLayer {
                            scaleX = 0.44f
                            scaleY = 0.44f
                            transformOrigin = TransformOrigin(0.5f, 1f)
                        }
                ) {
                    AuraMusicStyledNavigationBar(
                        settings = optionSettings,
                        selectedTab = AppleMusicTab.HOME,
                        isMinimized = false,
                        onSelectTab = {},
                        glass = null,
                        applySystemInset = false
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = option.title,
                    color = tokens.primaryText,
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(tokens.accent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = tokens.onAccent,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun NavStudioGroupCard(
    title: String,
    tokens: ThemeTokens,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(NavStudioCardShape)
            .background(tokens.cardBackground)
            .border(1.dp, tokens.cardBorder, NavStudioCardShape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = title.uppercase(),
            color = tokens.secondaryText,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp
        )
        content()
    }
}

@Composable
private fun NavGroupCaption(text: String, tokens: ThemeTokens) {
    Text(
        text = text,
        color = tokens.primaryText,
        fontSize = 13.5.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(top = 4.dp)
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> NavChipRow(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    tokens: ThemeTokens,
    singleRow: Boolean = false,
    onSelect: (T) -> Unit
) {
    val chips: @Composable () -> Unit = {
        options.forEach { option ->
            val active = option == selected
            FilterChip(
                selected = active,
                onClick = { onSelect(option) },
                label = {
                    Text(
                        text = label(option),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontSize = 12.5.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                    )
                },
                leadingIcon = if (active) {
                    {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(FilterChipDefaults.IconSize)
                        )
                    }
                } else {
                    null
                },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = tokens.inputBackground,
                    labelColor = tokens.primaryText,
                    selectedContainerColor = tokens.accent.copy(alpha = 0.22f),
                    selectedLabelColor = tokens.accent,
                    selectedLeadingIconColor = tokens.accent
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = active,
                    borderColor = tokens.divider,
                    selectedBorderColor = tokens.accent
                ),
                shape = RoundedCornerShape(12.dp)
            )
        }
    }
    if (singleRow) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) { chips() }
    } else {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) { chips() }
    }
}

@Composable
private fun NavStudioMotionSlider(
    selected: NavMotion,
    tokens: ThemeTokens,
    onSelect: (NavMotion) -> Unit
) {
    val options = NavMotion.entries
    val selectedIndex = options.indexOf(selected).coerceAtLeast(0)
    var sliderPos by remember(selectedIndex) { mutableFloatStateOf(selectedIndex.toFloat()) }
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Slide Speed",
                color = tokens.primaryText,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = selected.label,
                color = tokens.accent,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Slider(
            value = sliderPos,
            onValueChange = {
                sliderPos = it
                val next = options[it.roundToInt().coerceIn(0, options.lastIndex)]
                if (next != selected) onSelect(next)
            },
            onValueChangeFinished = {
                val snapped = options[sliderPos.roundToInt().coerceIn(0, options.lastIndex)]
                sliderPos = options.indexOf(snapped).toFloat()
                if (snapped != selected) onSelect(snapped)
            },
            valueRange = 0f..options.lastIndex.toFloat(),
            steps = (options.size - 2).coerceAtLeast(0),
            modifier = Modifier.semantics {
                contentDescription = "Slide Speed"
                stateDescription = selected.label
            },
            colors = SliderDefaults.colors(
                thumbColor = tokens.accent,
                activeTrackColor = tokens.accent,
                inactiveTrackColor = tokens.progressTrack
            )
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            options.forEach { option ->
                val active = option == selected
                Text(
                    text = option.label,
                    color = if (active) tokens.accent else tokens.secondaryText,
                    fontSize = 11.5.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    modifier = Modifier
                        .clickable { onSelect(option) }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun NavStudioSliderRow(
    title: String,
    value: Int,
    range: IntRange,
    unit: String,
    tokens: ThemeTokens,
    onPreview: (Int) -> Unit,
    onCommit: (Int) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                color = tokens.primaryText,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = "$value$unit",
                color = tokens.accent,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold
            )
        }
        var current by remember(value) { mutableFloatStateOf(value.toFloat()) }
        Slider(
            value = current,
            onValueChange = {
                current = it
                onPreview(it.roundToInt().coerceIn(range))
            },
            onValueChangeFinished = {
                onCommit(current.roundToInt().coerceIn(range))
            },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            modifier = Modifier.semantics {
                contentDescription = title
                stateDescription = "${current.roundToInt().coerceIn(range)}$unit"
            },
            colors = SliderDefaults.colors(
                thumbColor = tokens.accent,
                activeTrackColor = tokens.accent,
                inactiveTrackColor = tokens.progressTrack
            )
        )
    }
}

@Composable
private fun NavCustomColorPicker(
    accentArgb: Int,
    tokens: ThemeTokens,
    onPreview: (Int) -> Unit,
    onCommit: (Int) -> Unit
) {
    val hsv = remember(accentArgb) {
        FloatArray(3).also { android.graphics.Color.colorToHSV(accentArgb, it) }
    }
    var hue by remember(accentArgb) { mutableFloatStateOf(hsv[0]) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CustomAccentSwatches.forEachIndexed { idx, swatch ->
                val isSelected = swatch.toArgb() == (accentArgb or 0xFF000000.toInt())
                Box(
                    modifier = Modifier
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .clip(CircleShape)
                        .selectable(selected = isSelected, role = Role.RadioButton) { onCommit(swatch.toArgb()) }
                        .semantics {
                            contentDescription = "Accent swatch ${idx + 1}"
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(swatch)
                            .border(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = if (isSelected) tokens.primaryText else tokens.secondaryText.copy(alpha = 0.45f),
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = if (swatch.luminance() > 0.45f) Color.Black else Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Custom Hue", color = tokens.secondaryText, fontSize = 12.sp)
            Text("${hue.roundToInt()}°", color = tokens.primaryText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = hue,
            onValueChange = {
                hue = it
                onPreview(android.graphics.Color.HSVToColor(floatArrayOf(it, 0.85f, 0.96f)))
            },
            onValueChangeFinished = {
                onCommit(android.graphics.Color.HSVToColor(floatArrayOf(hue, 0.85f, 0.96f)))
            },
            valueRange = 0f..360f,
            modifier = Modifier.semantics {
                contentDescription = "Custom Hue"
                stateDescription = "${hue.roundToInt()} degrees"
            },
            colors = SliderDefaults.colors(
                thumbColor = Color(accentArgb),
                activeTrackColor = Color(accentArgb),
                inactiveTrackColor = tokens.progressTrack
            )
        )
    }
}

@Composable
private fun NavStudioToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    tokens: ThemeTokens,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(
                text = title,
                color = tokens.primaryText,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                color = tokens.secondaryText,
                fontSize = 11.5.sp
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.semantics { contentDescription = title },
            colors = SwitchDefaults.colors(
                checkedThumbColor = tokens.onAccent,
                checkedTrackColor = tokens.accent
            )
        )
    }
}
