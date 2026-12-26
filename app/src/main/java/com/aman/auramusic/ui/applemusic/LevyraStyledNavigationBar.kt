package com.aman.auramusic.ui.applemusic

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import com.aman.auramusic.R
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.lerp as lerpDp
import androidx.compose.ui.unit.sp
import com.aman.auramusic.ui.theme.ExhaleDockGlassBox
import com.aman.auramusic.ui.theme.ExhaleDockGlassTone
import com.aman.auramusic.ui.theme.LocalAuraGlassConfig
import com.aman.auramusic.ui.theme.exhaleDockGlass
import com.aman.auramusic.ui.theme.rememberExhaleDockGlassStyle
import com.aman.auramusic.ui.theme.engine.LocalAuraGlassStyle
import com.aman.auramusic.ui.theme.engine.AuraNavDestination
import com.aman.auramusic.ui.theme.engine.AuraNavStyle
import com.aman.auramusic.ui.theme.engine.GlassBackdropState
import com.aman.auramusic.ui.theme.engine.LocalGlassBackdrop
import com.aman.auramusic.ui.theme.engine.NavBackground
import com.aman.auramusic.ui.theme.engine.NavColorSource
import com.aman.auramusic.ui.theme.engine.NavIndicator
import com.aman.auramusic.ui.theme.engine.NavIndicatorTone
import com.aman.auramusic.ui.theme.engine.NavLabelMode
import com.aman.auramusic.ui.theme.engine.NavMotion
import com.aman.auramusic.ui.theme.engine.NavSurfaceTone
import com.aman.auramusic.ui.theme.engine.NavTuning
import com.aman.auramusic.ui.theme.engine.NavigationStudioSettings
import com.aman.auramusic.ui.theme.engine.ThemePreset
import com.aman.auramusic.ui.theme.engine.ThemeProvider
import com.aman.auramusic.ui.theme.engine.ThemeTokens
import com.aman.auramusic.ui.theme.engine.glassFrost
import com.aman.auramusic.ui.themes.applemusic.exhaleSpecularRim
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private val DockCollapseDistance = 56.dp
private val DockExpandDistance = 24.dp
private val DockCompactRowSize = 54.dp
private val DockMorphGap = 8.dp

@Stable
class AuraDockScrollState internal constructor(
    private val collapseDistancePx: Float,
    private val expandDistancePx: Float
) : NestedScrollConnection {
    var compact by mutableStateOf(false)
        private set
    private var travelPx = 0f

    fun expand() {
        travelPx = 0f
        if (compact) compact = false
    }

    fun toggle() {
        travelPx = 0f
        compact = !compact
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (available.y > 0f) {
            expand()
            return Offset.Zero
        }
        val delta = consumed.y
        if (delta == 0f || !delta.isFinite()) return Offset.Zero
        if (travelPx != 0f && (travelPx > 0f != delta > 0f)) travelPx = 0f
        travelPx += delta
        if (!compact && travelPx <= -collapseDistancePx) {
            travelPx = 0f
            compact = true
        } else if (compact && travelPx >= expandDistancePx) {
            expand()
        }
        return Offset.Zero
    }
}

@Composable
fun rememberAuraDockScrollState(): AuraDockScrollState {
    val density = LocalDensity.current
    return remember(density) {
        with(density) { AuraDockScrollState(DockCollapseDistance.toPx(), DockExpandDistance.toPx()) }
    }
}

@Composable
fun AuraDockScrollState.animatedCompaction(): State<Float> =
    animateFloatAsState(
        targetValue = if (compact) 1f else 0f,
        animationSpec = if (compact) {
            spring(dampingRatio = 0.84f, stiffness = 320f)
        } else {
            spring(dampingRatio = 0.78f, stiffness = 280f)
        },
        label = "aura_dock_compaction"
    )

@Composable
fun LiquidCapsuleDockMorphContainer(
    settings: NavigationStudioSettings,
    track: AppleMusicTrackUi,
    selectedTab: AppleMusicTab,
    compactionFraction: Float,
    onExpandDock: () -> Unit,
    onSelectTab: (AppleMusicTab) -> Unit,
    onExpandPlayer: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    modifier: Modifier = Modifier,
    applySystemInset: Boolean = true,
    glass: GlassBackdropState? = LocalGlassBackdrop.current
) {
    val tokens = ThemeProvider.tokens
    val style = settings.style
    val tuning = settings.activeTuning()
    val colors = rememberStyledNavColors(style, tuning, tokens)
    val motion = remember(tuning.motion) { navMotionSpecFor(tuning.motion) }
    val visibleDestinations = remember(tuning.order, tuning.hidden) { tuning.visibleOrder() }
    val allEntries = remember(visibleDestinations, tokens.preset) {
        visibleDestinations.map { tabEntryFor(it, tokens.preset) }
    }
    if (allEntries.isEmpty()) return

    val morph = compactionFraction.coerceIn(0f, 1f)
    val separateSearch = style.floating && (tuning.separateSearchOrb || morph > 0.01f)
    val searchEntry = if (separateSearch) {
        allEntries.firstOrNull { it.destination == AuraNavDestination.SEARCH }
            ?: tabEntryFor(AuraNavDestination.SEARCH, tokens.preset)
    } else {
        null
    }
    val mainEntries = remember(allEntries, searchEntry) {
        if (searchEntry == null) allEntries else allEntries.filterNot { it.destination == AuraNavDestination.SEARCH }
    }
    val expandedHeight = tuning.heightDp.dp
    val compactHeight = DockCompactRowSize
    val barHeight = lerpDp(expandedHeight, compactHeight, morph)
    val outerCorner = minOf(tuning.cornerDp.dp, barHeight / 2)
    val topCorner = outerCorner
    val depth = tuning.intensity / 100f
    val insetModifier = if (applySystemInset) Modifier.navigationBarsPadding() else Modifier

    val activeMainEntry = mainEntries.firstOrNull { it.tab == selectedTab }
        ?: mainEntries.firstOrNull { it.tab == AppleMusicTab.HOME }
        ?: mainEntries.firstOrNull()
        ?: allEntries.first()

    val searchSelected = searchEntry != null && selectedTab == searchEntry.tab
    val detach by animateFloatAsState(
        targetValue = if (searchSelected) 1f else 0f,
        animationSpec = motion.position,
        label = "morph_split_detach"
    )
    val orbGap = LiquidCapsuleOrbGap
    val mainShape = RoundedCornerShape(topStart = topCorner, topEnd = topCorner, bottomStart = outerCorner, bottomEnd = outerCorner)
    val orbShape = CircleShape
    val gapBetweenRows = 10.dp

    val miniContent: @Composable () -> Unit = {
        LiquidCapsuleMiniPlayer(
            track = track,
            onExpand = onExpandPlayer,
            onTogglePlayPause = onTogglePlayPause,
            onNext = onNext,
            onPrevious = onPrevious,
            morphFraction = { morph }
        )
    }

    val leftCapsuleContent: @Composable () -> Unit = {
        val entriesForMain = if (separateSearch && mainEntries.isNotEmpty()) mainEntries else allEntries
        val barShape = if (morph > 0.72f) CircleShape else mainShape
        // Keep outer Box unclipped so Exhale's lifted selection pill can rise past the capsule edge.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight)
        ) {
            val studio = LocalPlayerStudio.current
            val dockTone = when (tuning.surfaceTone) {
                NavSurfaceTone.Light -> ExhaleDockGlassTone.LIGHT
                NavSurfaceTone.Dark -> ExhaleDockGlassTone.DARK
                NavSurfaceTone.Auto -> ExhaleDockGlassTone.AUTO
            }
            ExhaleDockGlassBox(
                shape = barShape,
                backdrop = glass,
                isDark = !colors.isLight,
                tone = dockTone,
                shadowElevation = (14f + 10f * depth).dp,
                transparentMode = studio.get("g.style") == 2,
                refractEnabled = studio.get("g.style") == 0 && studio.flag("g.refraction", true),
                enabled = studio.flag("g.nav", true),
                modifier = Modifier.matchParentSize()
            )
            if (morph < 0.96f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = (1f - morph * 1.65f).coerceIn(0f, 1f) }
                ) {
                    StyledTabContainer(
                        entries = entriesForMain,
                        selectedTab = selectedTab,
                        style = style,
                        tuning = tuning,
                        colors = colors,
                        motion = motion,
                        compaction = morph,
                        indicatorAlpha = if (separateSearch) 1f - detach.coerceIn(0f, 1f) else 1f,
                        enableDragScrub = morph < 0.1f,
                        glass = glass,
                        onSelectTab = { tab ->
                            if (morph > 0.4f) onExpandDock() else onSelectTab(tab)
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            if (morph > 0.15f) {
                val badgeAlpha = ((morph - 0.15f) / 0.55f).coerceIn(0f, 1f)
                val badgeScale = 0.72f + 0.28f * badgeAlpha
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onExpandDock
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    StyledTabGlyph(
                        entry = activeMainEntry,
                        selected = !searchSelected,
                        tint = if (searchSelected) colors.inactive else colors.mark,
                        modifier = Modifier
                            .size(tuning.iconDp.dp)
                            .graphicsLayer {
                                alpha = badgeAlpha
                                scaleX = badgeScale
                                scaleY = badgeScale
                            }
                    )
                }
            }
        }
    }

    val searchOrbContent: @Composable () -> Unit = {
        if (searchEntry != null) {
            StyledSearchOrb(
                entry = searchEntry,
                isSelected = searchSelected,
                size = barHeight,
                tuning = tuning,
                colors = colors,
                motion = motion,
                glass = glass,
                style = style,
                shape = orbShape,
                depth = depth,
                showSelectionCircle = morph < 0.5f,
                onClick = {
                    if (morph > 0.4f) onExpandDock()
                    onSelectTab(searchEntry.tab)
                }
            )
        }
    }

    val hasSearchOrb = searchEntry != null

    Layout(
        modifier = modifier
            .fillMaxWidth()
            .then(insetModifier)
            .padding(bottom = if (applySystemInset) StyledNavFloatingBottom else 0.dp),
        contents = listOf(miniContent, leftCapsuleContent, searchOrbContent)
    ) { (miniMeasurables, leftMeasurables, orbMeasurables), constraints ->
        val maxW = constraints.maxWidth
        val gutterPx = StyledNavFloatingGutter.roundToPx()
        val morphGapPx = DockMorphGap.roundToPx()
        val rowGapPx = gapBetweenRows.roundToPx()
        val orbGapPx = orbGap.roundToPx()
        val expandedBarPx = expandedHeight.roundToPx()
        val compactPx = compactHeight.roundToPx()
        val curBarPx = (expandedBarPx + (compactPx - expandedBarPx) * morph).roundToInt()

        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val orbW = if (hasSearchOrb) curBarPx else 0
        val orbReserveExpanded = if (hasSearchOrb) expandedBarPx + orbGapPx else 0
        val orbReserveCompact = if (hasSearchOrb) compactPx + morphGapPx else 0

        val expandedLeftW = (maxW - gutterPx * 2 - orbReserveExpanded).coerceAtLeast(compactPx)
        val compactLeftW = compactPx
        val leftW = (expandedLeftW + (compactLeftW - expandedLeftW) * morph).roundToInt()

        val leftPlaceable = leftMeasurables.first().measure(Constraints.fixed(leftW, curBarPx))
        val orbPlaceable = if (hasSearchOrb && orbMeasurables.isNotEmpty()) {
            orbMeasurables.first().measure(Constraints.fixed(orbW, curBarPx))
        } else null

        val miniExpandedW = maxW
        val miniCompactW = (maxW - gutterPx * 2 - compactLeftW - morphGapPx - orbReserveCompact).coerceAtLeast(0)
        val miniW = (miniExpandedW + (miniCompactW - miniExpandedW) * morph).roundToInt()
        val miniPlaceable = miniMeasurables.first().measure(loose.copy(minWidth = miniW, maxWidth = miniW))

        val miniH = miniPlaceable.height
        val expandedTotalH = miniH + rowGapPx + curBarPx
        val compactTotalH = curBarPx
        val totalH = (expandedTotalH + (compactTotalH - expandedTotalH) * morph).roundToInt()

        val miniStartX = (gutterPx + compactLeftW + morphGapPx)
        val miniX = (0 + (miniStartX - 0) * morph).roundToInt()
        val barY = totalH - curBarPx
        val miniYExpanded = 0
        val miniYCompact = barY + (curBarPx - miniH) / 2
        val miniY = (miniYExpanded + (miniYCompact - miniYExpanded) * morph).roundToInt()

        layout(maxW, constraints.constrainHeight(totalH)) {
            leftPlaceable.placeRelative(gutterPx, barY)
            orbPlaceable?.placeRelative(maxW - gutterPx - orbW, barY)
            miniPlaceable.placeRelative(miniX, miniY)
        }
    }
}

@Immutable
data class NavArtworkSeed(
    val primary: Color,
    val secondary: Color
)

val LocalNavArtworkSeed = compositionLocalOf<NavArtworkSeed?> { null }

private val StyledNavFloatingGutter = 16.dp
private val StyledNavFloatingBottom = 8.dp
private val StyledNavIconBox = 28.dp
private val LiquidCapsuleOrbGap = 10.dp
private val SplitOrbMarkInset = 5.dp
private val SplitOrbRingStroke = 2.dp
private const val SplitOrbTilt = -14f
private val DockLinkSeamCorner = 10.dp

private val NavLightSurface = Color(0xFFF6F6FA)
private val NavDarkSurface = Color(0xFF1B1B22)
private val NavLightContent = Color(0xFF141418)
private val NavDarkContent = Color(0xFFEAEAF0)
private val NavLightVariant = Color(0xFF52525B)
private val NavDarkVariant = Color(0xFFBEBECA)
private const val NavIconContrast = 3.0f
private const val NavTextContrast = 4.5f

@Immutable
private data class StyledTabEntry(
    val destination: AuraNavDestination,
    val tab: AppleMusicTab,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val drawableRes: Int? = null
)

@Composable
private fun StyledTabGlyph(
    entry: StyledTabEntry,
    selected: Boolean,
    tint: Color,
    modifier: Modifier = Modifier
) {
    if (entry.drawableRes != null) {
        Icon(
            painter = painterResource(entry.drawableRes),
            contentDescription = null,
            tint = tint,
            modifier = modifier
        )
    } else {
        Icon(
            imageVector = if (selected) entry.selectedIcon else entry.unselectedIcon,
            contentDescription = null,
            tint = tint,
            modifier = modifier
        )
    }
}

@Immutable
private data class StyledNavColors(
    val surface: Color,
    val raised: Color,
    val rim: Color,
    val indicator: Color,
    val onIndicator: Color,
    val mark: Color,
    val markText: Color,
    val inactive: Color,
    val inactiveText: Color,
    val accentWash: Color,
    val isLight: Boolean
)

@Immutable
private data class NavMotionSpec(
    val position: AnimationSpec<Float>,
    val tint: AnimationSpec<Color>,
    val fade: AnimationSpec<Float>,
    val scale: AnimationSpec<Float>,
    val pop: Float,
    val stretch: Float,
    val animated: Boolean
)

private val NavStaticMotion = NavMotionSpec(snap(), snap(), snap(), snap(), pop = 1f, stretch = 0f, animated = false)

@Immutable
private data class NavExpansionSpec(
    val grow: Float,
    val labelSize: TextUnit,
    val gap: Dp,
    val inset: Dp
)

private fun navExpansionFor(style: AuraNavStyle): NavExpansionSpec = when (style) {
    AuraNavStyle.ExhaleGlass, AuraNavStyle.LiquidGlass, AuraNavStyle.LiquidCapsule -> NavExpansionSpec(0.95f, 11.5.sp, 6.dp, 4.dp)
    AuraNavStyle.YtMusic -> NavExpansionSpec(0.80f, 11.5.sp, 5.dp, 4.dp)
}

private fun destinationToTab(destination: AuraNavDestination): AppleMusicTab = when (destination) {
    AuraNavDestination.HOME -> AppleMusicTab.HOME
    AuraNavDestination.NEW -> AppleMusicTab.NEW
    AuraNavDestination.LIBRARY -> AppleMusicTab.LIBRARY
    AuraNavDestination.SEARCH -> AppleMusicTab.SEARCH
}

private fun tabEntryFor(destination: AuraNavDestination, preset: ThemePreset): StyledTabEntry = when (destination) {
    AuraNavDestination.HOME -> StyledTabEntry(
        destination = destination,
        tab = AppleMusicTab.HOME,
        label = "Home",
        selectedIcon = Icons.Rounded.Home,
        unselectedIcon = Icons.Outlined.Home,
        drawableRes = if (preset == ThemePreset.APPLE_MUSIC) R.drawable.exhale_tab_home else null
    )
    AuraNavDestination.NEW -> StyledTabEntry(
        destination = destination,
        tab = AppleMusicTab.NEW,
        label = when (preset) {
            ThemePreset.YOUTUBE_MUSIC -> "Explore"
            ThemePreset.AURA_DEFAULT -> "Explore"
            ThemePreset.SPOTIFY -> "Browse"
            ThemePreset.APPLE_MUSIC -> "New"
        },
        selectedIcon = when (preset) {
            ThemePreset.APPLE_MUSIC, ThemePreset.SPOTIFY -> Icons.Rounded.GridView
            ThemePreset.YOUTUBE_MUSIC, ThemePreset.AURA_DEFAULT -> Icons.Rounded.Explore
        },
        unselectedIcon = when (preset) {
            ThemePreset.APPLE_MUSIC, ThemePreset.SPOTIFY -> Icons.Outlined.GridView
            ThemePreset.YOUTUBE_MUSIC, ThemePreset.AURA_DEFAULT -> Icons.Outlined.Explore
        },
        drawableRes = if (preset == ThemePreset.APPLE_MUSIC) R.drawable.exhale_tab_explore else null
    )
    AuraNavDestination.LIBRARY -> StyledTabEntry(
        destination = destination,
        tab = AppleMusicTab.LIBRARY,
        label = "Library",
        selectedIcon = Icons.Rounded.LibraryMusic,
        unselectedIcon = Icons.Outlined.LibraryMusic,
        drawableRes = if (preset == ThemePreset.APPLE_MUSIC) R.drawable.exhale_tab_library else null
    )
    AuraNavDestination.SEARCH -> StyledTabEntry(
        destination = destination,
        tab = AppleMusicTab.SEARCH,
        label = "Search",
        selectedIcon = Icons.Rounded.Search,
        unselectedIcon = Icons.Outlined.Search,
        drawableRes = if (preset == ThemePreset.APPLE_MUSIC) R.drawable.exhale_tab_search else null
    )
}

private fun relativeLuminance(c: Color): Float = c.luminance()

private fun navContrastRatio(fg: Color, bg: Color): Float {
    val blendedFg = if (fg.alpha < 1f) lerpColor(bg, fg.copy(alpha = 1f), fg.alpha) else fg
    val l1 = max(relativeLuminance(blendedFg), relativeLuminance(bg))
    val l2 = min(relativeLuminance(blendedFg), relativeLuminance(bg))
    return (l1 + 0.05f) / (l2 + 0.05f)
}

private fun Color.navReadableOn(background: Color, minimum: Float): Color {
    if (navContrastRatio(this, background) >= minimum) return this
    val target = if (navContrastRatio(Color.White, background) >= navContrastRatio(Color.Black, background)) {
        Color.White
    } else {
        Color.Black
    }
    var low = 0f
    var high = 1f
    var best = target
    repeat(8) {
        val mid = (low + high) / 2f
        val candidate = lerpColor(this, target, mid)
        if (navContrastRatio(candidate, background) >= minimum) {
            best = candidate
            high = mid
        } else {
            low = mid
        }
    }
    return best
}

private fun Color.navAlphaReadableOn(background: Color, alpha: Float, minimum: Float): Color {
    var level = alpha.coerceIn(0f, 1f)
    while (level < 1f && navContrastRatio(copy(alpha = level), background) < minimum) {
        level = (level + 0.06f).coerceAtMost(1f)
    }
    val candidate = copy(alpha = level)
    return if (navContrastRatio(candidate, background) >= minimum) candidate else navReadableOn(background, minimum)
}

@Composable
private fun rememberStyledNavColors(
    style: AuraNavStyle,
    tuning: NavTuning,
    tokens: ThemeTokens
): StyledNavColors {
    val artworkTarget = if (tuning.colorSource == NavColorSource.Artwork) LocalNavArtworkSeed.current else null
    val artworkPrimary by animateColorAsState(
        targetValue = artworkTarget?.primary ?: tokens.accent,
        animationSpec = tween(420),
        label = "nav_art_primary"
    )
    val artworkSecondary by animateColorAsState(
        targetValue = artworkTarget?.secondary ?: tokens.elevatedSurface,
        animationSpec = tween(420),
        label = "nav_art_secondary"
    )

    val base = remember(
        style,
        tuning.colorSource,
        tuning.accent,
        tuning.surfaceTone,
        tuning.indicatorTone,
        tuning.inactiveAlpha,
        tuning.puckOpacity,
        tuning.indicator,
        tokens,
        artworkPrimary,
        artworkSecondary,
        artworkTarget != null
    ) {
        val resolvedTone = when (tuning.surfaceTone) {
            NavSurfaceTone.Auto -> if (tokens.isDark) NavSurfaceTone.Dark else NavSurfaceTone.Light
            else -> tuning.surfaceTone
        }
        val baseSurface = when (resolvedTone) {
            NavSurfaceTone.Light -> NavLightSurface
            NavSurfaceTone.Dark, NavSurfaceTone.Auto -> Color.Black
        }
        val baseIsLight = baseSurface.luminance() > 0.5f
        val baseContent = if (baseIsLight) NavLightContent else NavDarkContent
        val baseVariant = if (baseIsLight) NavLightVariant else NavDarkVariant
        val isPitchBlack = resolvedTone == NavSurfaceTone.Dark
        val tintedSurface = if (artworkTarget != null && !isPitchBlack) {
            lerpColor(baseSurface, artworkSecondary, if (baseIsLight) 0.08f else 0.14f)
        } else {
            baseSurface
        }
        val isLight = tintedSurface.luminance() > 0.5f
        val raised = lerpColor(tintedSurface, baseContent, 0.07f)

        val accent = when (tuning.colorSource) {
            NavColorSource.Custom -> Color(tuning.accent)
            NavColorSource.Artwork -> if (artworkTarget != null) artworkPrimary else tokens.accent
            NavColorSource.Theme -> when {
                tokens.preset == ThemePreset.SPOTIFY -> if (isLight) Color(0xFF169C46) else Color(0xFF1ED760)
                tokens.preset == ThemePreset.YOUTUBE_MUSIC -> if (isLight) Color(0xFFFF0033) else Color(0xFFFF4E45)
                else -> tokens.accent
            }
        }

        val puckAlpha = (tuning.puckOpacity.coerceIn(10, 100) / 100f)
        val (indicator, onIndicatorSeed) = when (tuning.indicatorTone) {
            NavIndicatorTone.Tonal -> {
                val fill = lerpColor(tintedSurface, accent, if (isLight) (puckAlpha * 0.85f).coerceIn(0.10f, 0.55f) else (puckAlpha * 1.1f).coerceIn(0.12f, 0.65f))
                fill to lerpColor(accent, baseContent, 0.35f)
            }
            NavIndicatorTone.Vivid -> accent.copy(alpha = (0.65f + 0.35f * puckAlpha).coerceIn(0.65f, 1f)) to (if (navContrastRatio(Color.Black, accent) > navContrastRatio(Color.White, accent)) Color.Black else Color.White)
            NavIndicatorTone.Neutral -> {
                val fill = if (isLight) {
                    Color.Black.copy(alpha = (0.065f + 0.045f * puckAlpha).coerceIn(0.065f, 0.11f))
                } else {
                    Color.White.copy(alpha = puckAlpha.coerceIn(0.12f, 0.42f))
                }
                val solidUnder = lerpColor(tintedSurface, fill.copy(alpha = 1f), fill.alpha)
                fill to (if (style == AuraNavStyle.LiquidCapsule || style == AuraNavStyle.ExhaleGlass) accent else baseContent).navReadableOn(solidUnder, NavIconContrast)
            }
        }

        val mark = accent.navReadableOn(tintedSurface, NavIconContrast)
        val inactiveBase = if (tuning.indicator == NavIndicator.None) baseContent else baseVariant
        val inactive = inactiveBase.navAlphaReadableOn(tintedSurface, tuning.inactiveAlpha / 100f, NavIconContrast)

        val effectiveIndicatorBg = lerpColor(tintedSurface, indicator.copy(alpha = 1f), indicator.alpha)
        StyledNavColors(
            surface = tintedSurface,
            raised = raised,
            rim = if (artworkTarget != null) {
                artworkPrimary.copy(alpha = if (isLight) 0.22f else 0.28f)
            } else if (isLight) {
                Color.Black.copy(alpha = 0.09f)
            } else {
                Color.White.copy(alpha = 0.14f)
            },
            indicator = indicator,
            onIndicator = onIndicatorSeed.navReadableOn(effectiveIndicatorBg, NavTextContrast),
            mark = mark,
            markText = mark.navReadableOn(tintedSurface, NavTextContrast),
            inactive = inactive,
            inactiveText = inactive.navAlphaReadableOn(tintedSurface, inactive.alpha, NavTextContrast),
            accentWash = accent.copy(alpha = if (isLight) 0.12f else 0.18f),
            isLight = isLight
        )
    }
    if (!style.floating) return base
    val studio = LocalPlayerStudio.current
    val rawPuck = studio.color("g.puck", base.indicator)
    val rawPuckAlpha = studio.get("g.puckOpacity", (base.indicator.alpha * 100).toInt()) / 100f
    val softPuckColor = if (base.isLight && rawPuck.luminance() > 0.72f) {
        Color.Black
    } else if (base.isLight && rawPuck.luminance() < 0.35f) {
        rawPuck
    } else {
        rawPuck
    }
    val finalIndicator = softPuckColor.copy(
        alpha = if (base.isLight) {
            if (rawPuck.luminance() > 0.72f) 0.08f else rawPuckAlpha.coerceIn(0.08f, 0.16f)
        } else {
            rawPuckAlpha.coerceAtMost(0.24f)
        }
    )
    val adaptive = studio.flag("g.contrast", true)
    val customInk = if (adaptive) null else studio.color("g.text", if (base.isLight) Color.Black else Color.White)
    return base.copy(
        indicator = finalIndicator,
        onIndicator = customInk ?: base.onIndicator,
        mark = customInk ?: base.mark,
        markText = customInk ?: base.markText,
        inactive = customInk?.copy(alpha = 0.74f) ?: base.inactive,
        inactiveText = customInk?.copy(alpha = 0.74f) ?: base.inactiveText
    )
}

private fun navMotionSpecFor(motion: NavMotion): NavMotionSpec = when (motion) {
    NavMotion.Off -> NavStaticMotion
    NavMotion.Slow -> NavMotionSpec(
        position = tween(420, easing = FastOutSlowInEasing),
        tint = tween(360),
        fade = tween(360),
        scale = tween(320, easing = FastOutSlowInEasing),
        pop = 1.08f,
        stretch = 0.50f,
        animated = true
    )
    NavMotion.Fast -> NavMotionSpec(
        position = tween(140, easing = FastOutSlowInEasing),
        tint = tween(120),
        fade = tween(120),
        scale = tween(130, easing = FastOutSlowInEasing),
        pop = 1.04f,
        stretch = 0.22f,
        animated = true
    )
}

@Composable
private fun Modifier.navSurfaceMaterial(
    style: AuraNavStyle,
    tuning: NavTuning,
    colors: StyledNavColors,
    glass: GlassBackdropState?,
    shape: Shape,
    depth: Float
): Modifier {
    val liquid = style.floating
    if (liquid) {
        val studio = LocalPlayerStudio.current
        val tone = when (tuning.surfaceTone) {
            NavSurfaceTone.Light -> ExhaleDockGlassTone.LIGHT
            NavSurfaceTone.Dark -> ExhaleDockGlassTone.DARK
            NavSurfaceTone.Auto -> ExhaleDockGlassTone.AUTO
        }
        return this.exhaleDockGlass(
            shape = shape,
            backdrop = glass,
            isDark = !colors.isLight,
            tone = tone,
            shadowElevation = (14f + 10f * depth).dp,
            transparentMode = studio.get("g.style") == 2,
            enabled = studio.flag("g.nav", true)
        )
    }
    val opacity = tuning.opacity.coerceIn(50, 100) / 100f
    val elevation = 0.dp
    val rimStrength = (tuning.rimOpacity.coerceIn(0, 100) / 100f) * (if (colors.isLight) 0.85f else 1.12f)

    val shadowMod = Modifier

    val fillMod = when (tuning.background) {
        NavBackground.Solid -> Modifier.background(colors.surface)
        NavBackground.Gradient -> Modifier.background(
            Brush.verticalGradient(listOf(colors.raised, colors.surface))
        )
        NavBackground.Translucent -> {
            val frosted = colors.surface.copy(alpha = opacity * 0.82f)
            val fallback = colors.surface.copy(alpha = maxOf(opacity, 0.90f))
            if (glass != null) {
                Modifier.glassFrost(
                    state = glass,
                    blurRadius = 24.dp + 28.dp * (1f - opacity).coerceIn(0f, 1f),
                    refractionShape = null,
                    followsLook = false,
                    onDrawFrosted = { drawRect(frosted) },
                    onDrawFallback = { drawRect(fallback) }
                )
            } else {
                Modifier.background(fallback)
            }
        }
    }

    val borderMod = when {
        style == AuraNavStyle.YtMusic -> Modifier
        else -> Modifier.drawBehind {
            drawLine(
                color = colors.rim,
                start = Offset(0f, 0f),
                end = Offset(size.width, 0f),
                strokeWidth = 0.6.dp.toPx()
            )
        }
    }

    return this
        .then(shadowMod)
        .clip(shape)
        .then(fillMod)
        .then(borderMod)
}

@Composable
fun LevyraStyledNavigationBar(
    settings: NavigationStudioSettings,
    selectedTab: AppleMusicTab,
    isMinimized: Boolean,
    onSelectTab: (AppleMusicTab) -> Unit,
    modifier: Modifier = Modifier,
    onExpandFromMinimized: () -> Unit = {},
    glass: GlassBackdropState? = LocalGlassBackdrop.current,
    applySystemInset: Boolean = true,
    isConnectedToMiniPlayer: Boolean = false
) {
    val tokens = ThemeProvider.tokens
    val style = settings.style
    val tuning = settings.activeTuning()
    val colors = rememberStyledNavColors(style, tuning, tokens)
    val motion = remember(tuning.motion) {
        navMotionSpecFor(tuning.motion)
    }

    val visibleDestinations = remember(tuning.order, tuning.hidden) { tuning.visibleOrder() }
    val allEntries = remember(visibleDestinations, tokens.preset) {
        visibleDestinations.map { tabEntryFor(it, tokens.preset) }
    }
    if (allEntries.isEmpty()) return

    val separateSearch = style.floating && tuning.separateSearchOrb
    val searchEntry = if (separateSearch) {
        allEntries.firstOrNull { it.destination == AuraNavDestination.SEARCH }
            ?: tabEntryFor(AuraNavDestination.SEARCH, tokens.preset)
    } else {
        null
    }
    val mainEntries = remember(allEntries, searchEntry) {
        if (searchEntry == null) allEntries else allEntries.filterNot { it.destination == AuraNavDestination.SEARCH }
    }

    val collapsible = style.floating && tuning.scrollCollapse
    val targetHeight = if (isMinimized && collapsible) {
        (tuning.heightDp - 12).coerceAtLeast(48).dp
    } else {
        tuning.heightDp.dp
    }
    val barHeight by animateDpAsState(
        targetValue = targetHeight,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "styled_nav_height"
    )
    val compaction by animateFloatAsState(
        targetValue = if (isMinimized && collapsible) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
        label = "styled_nav_compaction"
    )
    val depth = tuning.intensity / 100f
    val outerCorner = minOf(tuning.cornerDp.dp, barHeight / 2)
    val topCorner = outerCorner

    val insetModifier = if (applySystemInset) Modifier.navigationBarsPadding() else Modifier

    if (separateSearch && searchEntry != null && mainEntries.isNotEmpty()) {
        val searchSelected = selectedTab == searchEntry.tab
        val detach by animateFloatAsState(
            targetValue = if (searchSelected) 1f else 0f,
            animationSpec = motion.position,
            label = "split_detach"
        )
        val orbGap = LiquidCapsuleOrbGap
        val mainShape = RoundedCornerShape(outerCorner)
        val orbShape = CircleShape
        Row(
            modifier = modifier
                .fillMaxWidth()
                .then(insetModifier)
                .padding(
                    start = StyledNavFloatingGutter,
                    end = StyledNavFloatingGutter,
                    bottom = if (applySystemInset) StyledNavFloatingBottom else 0.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(barHeight)
            ) {
                val studio = LocalPlayerStudio.current
                val dockTone = when (tuning.surfaceTone) {
                    NavSurfaceTone.Light -> ExhaleDockGlassTone.LIGHT
                    NavSurfaceTone.Dark -> ExhaleDockGlassTone.DARK
                    NavSurfaceTone.Auto -> ExhaleDockGlassTone.AUTO
                }
                ExhaleDockGlassBox(
                    shape = mainShape,
                    backdrop = glass,
                    isDark = !colors.isLight,
                    tone = dockTone,
                    shadowElevation = (14f + 10f * depth).dp,
                    transparentMode = studio.get("g.style") == 2,
                    refractEnabled = studio.get("g.style") == 0 && studio.flag("g.refraction", true),
                    enabled = studio.flag("g.nav", true),
                    modifier = Modifier.matchParentSize()
                )
                StyledTabContainer(
                    entries = mainEntries,
                    selectedTab = selectedTab,
                    style = style,
                    tuning = tuning,
                    colors = colors,
                    motion = motion,
                    compaction = compaction,
                    indicatorAlpha = 1f - detach.coerceIn(0f, 1f),
                    enableDragScrub = true,
                    glass = glass,
                    onSelectTab = { tab ->
                        if (isMinimized) onExpandFromMinimized()
                        onSelectTab(tab)
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
            Spacer(modifier = Modifier.width(orbGap))
            StyledSearchOrb(
                entry = searchEntry,
                isSelected = searchSelected,
                size = barHeight,
                tuning = tuning,
                colors = colors,
                motion = motion,
                glass = glass,
                style = style,
                shape = orbShape,
                depth = depth,
                showSelectionCircle = compaction < 0.5f,
                onClick = {
                    if (isMinimized) onExpandFromMinimized()
                    onSelectTab(searchEntry.tab)
                }
            )
        }
    } else {
        val barShape = if (style.floating) {
            RoundedCornerShape(topStart = topCorner, topEnd = topCorner, bottomStart = outerCorner, bottomEnd = outerCorner)
        } else {
            RoundedCornerShape(topStart = tuning.cornerDp.dp, topEnd = tuning.cornerDp.dp)
        }
        val outerPaddingMod = if (style.floating) {
            Modifier.padding(
                start = StyledNavFloatingGutter,
                end = StyledNavFloatingGutter,
                bottom = if (applySystemInset) StyledNavFloatingBottom else 0.dp
            )
        } else {
            Modifier
        }
        if (style.floating) {
            val studio = LocalPlayerStudio.current
            val dockTone = when (tuning.surfaceTone) {
                NavSurfaceTone.Light -> ExhaleDockGlassTone.LIGHT
                NavSurfaceTone.Dark -> ExhaleDockGlassTone.DARK
                NavSurfaceTone.Auto -> ExhaleDockGlassTone.AUTO
            }
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .then(insetModifier.then(outerPaddingMod))
            ) {
                ExhaleDockGlassBox(
                    shape = barShape,
                    backdrop = glass,
                    isDark = !colors.isLight,
                    tone = dockTone,
                    shadowElevation = (14f + 10f * depth).dp,
                    transparentMode = studio.get("g.style") == 2,
                    refractEnabled = studio.get("g.style") == 0 && studio.flag("g.refraction", true),
                    enabled = studio.flag("g.nav", true),
                    modifier = Modifier.matchParentSize()
                )
                StyledTabContainer(
                    entries = allEntries,
                    selectedTab = selectedTab,
                    style = style,
                    tuning = tuning,
                    colors = colors,
                    motion = motion,
                    compaction = compaction,
                    indicatorAlpha = 1f,
                    enableDragScrub = true,
                    glass = glass,
                    onSelectTab = { tab ->
                        if (isMinimized) onExpandFromMinimized()
                        onSelectTab(tab)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(barHeight)
                )
            }
        } else {
            val surfaceModifier = Modifier.navSurfaceMaterial(style, tuning, colors, glass, barShape, depth)
            Box(
                modifier = modifier
                    .fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .then(surfaceModifier)
                )
                StyledTabContainer(
                    entries = allEntries,
                    selectedTab = selectedTab,
                    style = style,
                    tuning = tuning,
                    colors = colors,
                    motion = motion,
                    compaction = compaction,
                    indicatorAlpha = 1f,
                    enableDragScrub = false,
                    glass = glass,
                    onSelectTab = { tab ->
                        if (isMinimized) onExpandFromMinimized()
                        onSelectTab(tab)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(insetModifier)
                        .height(barHeight)
                )
            }
        }
    }
}

internal fun View.performNavHaptic(dragTick: Boolean = false) {
    val constant = if (dragTick) HapticFeedbackConstants.CLOCK_TICK else HapticFeedbackConstants.VIRTUAL_KEY
    val fired = performHapticFeedback(constant, HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING)
    if (!fired && dragTick) {
        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY, HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING)
    }
}

@Composable
private fun StyledTabContainer(
    entries: List<StyledTabEntry>,
    selectedTab: AppleMusicTab,
    style: AuraNavStyle,
    tuning: NavTuning,
    colors: StyledNavColors,
    motion: NavMotionSpec,
    compaction: Float,
    indicatorAlpha: Float,
    enableDragScrub: Boolean,
    glass: GlassBackdropState?,
    onSelectTab: (AppleMusicTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val density = LocalDensity.current
    val isRtl = androidx.compose.ui.platform.LocalLayoutDirection.current == LayoutDirection.Rtl
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val selectedIndex = entries.indexOfFirst { it.tab == selectedTab }
    var parkedIndex by remember { mutableIntStateOf(0) }
    if (selectedIndex >= 0) {
        SideEffect { parkedIndex = selectedIndex }
    }
    val restingIndex = if (selectedIndex >= 0) selectedIndex else parkedIndex.coerceIn(0, entries.lastIndex)

    val useExhaleLiftedPill = style.floating &&
        tuning.liftedPill &&
        (tuning.indicator == NavIndicator.Floating || tuning.indicator == NavIndicator.Pill || tuning.indicator == NavIndicator.Morph)
    val exhalePill = remember(scope) { ExhalePillMotion(scope, restingIndex) }
    exhalePill.reduceMotion = !motion.animated || !android.animation.ValueAnimator.areAnimatorsEnabled()
    androidx.compose.runtime.LaunchedEffect(restingIndex, useExhaleLiftedPill) {
        if (useExhaleLiftedPill) {
            exhalePill.animateTo(restingIndex)
        } else {
            exhalePill.snapTo(restingIndex)
        }
    }

    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(restingIndex.toFloat()) }

    val animatedPosition by animateFloatAsState(
        targetValue = if (isDragging) dragFraction else restingIndex.toFloat(),
        animationSpec = motion.position,
        label = "styled_nav_pos"
    )
    val dragLift by animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
        label = "styled_nav_drag_lift"
    )
    val displayPos = if (isDragging) dragFraction else animatedPosition

    val useExpanding = tuning.labels == NavLabelMode.Expanding && compaction < 0.6f
    val pad = tuning.paddingDp.dp
    val gap = tuning.spacingDp.dp

    val dragModifier = if (enableDragScrub && !useExpanding && entries.size > 1) {
        Modifier.pointerInput(entries, selectedTab, tuning.haptics, useExhaleLiftedPill) {
            var lastDragIdx = -1
            detectHorizontalDragGestures(
                onDragStart = { start ->
                    isDragging = true
                    val slot = (size.width / entries.size.toFloat()).coerceAtLeast(1f)
                    val initial = ((start.x / slot) - 0.5f).coerceIn(0f, entries.lastIndex.toFloat())
                    dragFraction = initial
                    lastDragIdx = initial.roundToInt().coerceIn(0, entries.lastIndex)
                    if (useExhaleLiftedPill) {
                        exhalePill.startDrag()
                        exhalePill.dragTo(initial)
                    }
                },
                onHorizontalDrag = { change, _ ->
                    change.consume()
                    val slot = (size.width / entries.size.toFloat()).coerceAtLeast(1f)
                    val next = ((change.position.x / slot) - 0.5f).coerceIn(0f, entries.lastIndex.toFloat())
                    dragFraction = next
                    val idx = next.roundToInt().coerceIn(0, entries.lastIndex)
                    if (tuning.haptics && idx != lastDragIdx) {
                        lastDragIdx = idx
                        view.performNavHaptic(dragTick = true)
                    }
                    if (useExhaleLiftedPill) exhalePill.dragTo(next)
                },
                onDragEnd = {
                    val idx = dragFraction.roundToInt().coerceIn(0, entries.lastIndex)
                    isDragging = false
                    lastDragIdx = -1
                    if (useExhaleLiftedPill) exhalePill.release(idx)
                    val picked = entries[idx].tab
                    if (picked != selectedTab && tuning.haptics) {
                        view.performNavHaptic()
                    }
                    onSelectTab(picked)
                },
                onDragCancel = {
                    isDragging = false
                    lastDragIdx = -1
                    if (useExhaleLiftedPill) exhalePill.release(restingIndex)
                }
            )
        }
    } else {
        Modifier
    }

    BoxWithConstraints(modifier = modifier.then(dragModifier)) {
        if (useExpanding) {
            StyledExpandingTabRow(
                entries = entries,
                selectedTab = selectedTab,
                style = style,
                tuning = tuning,
                colors = colors,
                motion = motion,
                indicatorAlpha = indicatorAlpha,
                onSelectTab = onSelectTab
            )
        } else {
            val slotWidth = ((maxWidth - pad * 2 - gap * (entries.size - 1)) / entries.size).coerceAtLeast(0.dp)
            if (useExhaleLiftedPill) {
                val barHeightPx = with(density) { maxHeight.toPx() }
                val padPx = with(density) { pad.toPx() }
                val gapPx = with(density) { gap.toPx() }
                val slotPx = with(density) { slotWidth.toPx() }
                val (insetPx, restW, restH) = with(density) {
                    val inset = 4.dp.toPx()
                    val scale = tuning.indicatorScale / 100f
                    val w = (slotPx - 4.dp.toPx()).coerceAtLeast(38.dp.toPx()) * (0.90f + 0.10f * scale)
                    val h = (barHeightPx - inset * 2f).coerceAtLeast(28.dp.toPx())
                    Triple(inset, w, h)
                }
                val liftedH = barHeightPx + with(density) { ExhalePillLiftGrow.toPx() }
                val liftedW = if (restH > 0f) liftedH * (restW / restH) else restW
                exhalePill.stepDp = (slotPx + gapPx) / density.density
                val restSize = Size(restW, restH)
                val liftedSize = Size(liftedW, liftedH)
                val centerFor: (Float) -> Offset = { pos ->
                    val visual = if (isRtl) entries.lastIndex - pos else pos
                    val cx = padPx + visual * (slotPx + gapPx) + slotPx / 2f
                    Offset(cx, barHeightPx / 2f)
                }
                if (indicatorAlpha > 0.01f) {
                    ExhaleSelectionLensPill(
                        motion = exhalePill,
                        fillColor = colors.indicator,
                        isLightBar = colors.isLight,
                        rimOpacity = tuning.rimOpacity / 100f,
                        glass = glass,
                        modifier = Modifier
                            .matchParentSize()
                            .graphicsLayer { alpha = indicatorAlpha }
                            .exhalePillPlacement(
                                center = { centerFor(exhalePill.position) },
                                size = { exhalePill.liveSize(restSize, liftedSize) }
                            )
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = pad)
                        .selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(gap),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    entries.forEachIndexed { index, entry ->
                        val isSelected = if (isDragging) {
                            dragFraction.roundToInt().coerceIn(0, entries.lastIndex) == index
                        } else {
                            entry.tab == selectedTab
                        }
                        StyledTabButton(
                            entry = entry,
                            isSelected = isSelected,
                            tuning = tuning,
                            colors = colors,
                            motion = motion,
                            compaction = compaction,
                            onClick = {
                                if (entry.tab != selectedTab && tuning.haptics) {
                                    view.performNavHaptic()
                                }
                                exhalePill.animateTo(index)
                                onSelectTab(entry.tab)
                            }
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = indicatorAlpha }
                        .drawBehind {
                            drawStyledIndicator(
                                tuning = tuning,
                                floating = style.floating,
                                startPx = pad.toPx(),
                                slotPx = slotWidth.toPx(),
                                gapPx = gap.toPx(),
                                position = displayPos,
                                restingIndex = restingIndex,
                                lastIndex = entries.lastIndex,
                                stretch = motion.stretch + dragLift * 0.14f,
                                colors = colors
                            )
                        }
                )
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = pad)
                        .selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(gap),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    entries.forEachIndexed { index, entry ->
                        val isSelected = if (isDragging) {
                            dragFraction.roundToInt().coerceIn(0, entries.lastIndex) == index
                        } else {
                            entry.tab == selectedTab
                        }
                        StyledTabButton(
                            entry = entry,
                            isSelected = isSelected,
                            tuning = tuning,
                            colors = colors,
                            motion = motion,
                            compaction = compaction,
                            onClick = {
                                if (entry.tab != selectedTab && tuning.haptics) {
                                    view.performNavHaptic()
                                }
                                onSelectTab(entry.tab)
                            }
                        )
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawStyledIndicator(
    tuning: NavTuning,
    floating: Boolean,
    startPx: Float,
    slotPx: Float,
    gapPx: Float,
    position: Float,
    restingIndex: Int,
    lastIndex: Int,
    stretch: Float,
    colors: StyledNavColors
) {
    val visual = if (layoutDirection == LayoutDirection.Rtl) lastIndex - position else position
    val centerX = startPx + visual * (slotPx + gapPx) + slotPx / 2f
    val centerY = size.height / 2f
    val scale = tuning.indicatorScale / 100f
    val travel = abs(position - restingIndex).coerceAtMost(1f)
    val bend = travel * stretch

    when (tuning.indicator) {
        NavIndicator.Pill, NavIndicator.Morph -> {
            val morphFactor = if (tuning.indicator == NavIndicator.Morph) bend else 0f
            val baseW = (slotPx - 14.dp.toPx()).coerceIn(42.dp.toPx(), 72.dp.toPx()) * scale
            val pillW = baseW + slotPx * 0.65f * morphFactor
            val pillH = minOf(size.height - 14.dp.toPx(), 34.dp.toPx()) * scale * (1f - 0.14f * morphFactor)
            drawRoundRect(
                color = colors.indicator,
                topLeft = Offset(centerX - pillW / 2f, centerY - pillH / 2f),
                size = Size(pillW, pillH),
                cornerRadius = CornerRadius(pillH / 2f)
            )
        }
        NavIndicator.Circle -> {
            val r = (minOf(size.height, slotPx) * 0.34f * scale).coerceAtLeast(14.dp.toPx())
            drawCircle(
                color = colors.indicator,
                radius = r * (1f - 0.08f * bend),
                center = Offset(centerX, centerY)
            )
        }
        NavIndicator.Floating -> {
            val inset = if (floating) 5.dp.toPx() else 6.dp.toPx()
            val pillH = (size.height - inset * 2f).coerceAtLeast(28.dp.toPx())
            val width = (slotPx - 4.dp.toPx()).coerceAtLeast(38.dp.toPx()) * (0.88f + 0.12f * scale) + slotPx * 0.22f * bend
            val radius = minOf((tuning.cornerDp.dp.toPx() - inset).coerceAtLeast(10.dp.toPx()), pillH / 2f)
            val topLeft = Offset(centerX - width / 2f, inset)
            val pillSize = Size(width, pillH)
            drawRoundRect(
                color = Color.Black.copy(alpha = if (colors.isLight) 0.09f else 0.24f),
                topLeft = topLeft + Offset(0f, 2.dp.toPx() * scale),
                size = pillSize,
                cornerRadius = CornerRadius(radius)
            )
            drawRoundRect(
                color = colors.indicator,
                topLeft = topLeft,
                size = pillSize,
                cornerRadius = CornerRadius(radius)
            )
            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = if (colors.isLight) 0.34f else 0.14f), Color.Transparent),
                    startY = topLeft.y,
                    endY = topLeft.y + pillH * 0.62f
                ),
                topLeft = topLeft,
                size = pillSize,
                cornerRadius = CornerRadius(radius)
            )
        }
        NavIndicator.Dot -> {
            drawCircle(
                color = colors.mark,
                radius = 2.6.dp.toPx() * scale,
                center = Offset(centerX, size.height - 6.dp.toPx())
            )
        }
        NavIndicator.Line -> {
            val width = (24.dp.toPx() + 18.dp.toPx() * bend) * scale
            val lineH = 3.dp.toPx()
            val y = if (floating) size.height - lineH - 4.dp.toPx() else 0f
            drawRoundRect(
                color = colors.mark,
                topLeft = Offset(centerX - width / 2f, y),
                size = Size(width, lineH),
                cornerRadius = CornerRadius(lineH / 2f)
            )
        }
        NavIndicator.None -> Unit
    }
}

@Composable
private fun RowScope.StyledTabButton(
    entry: StyledTabEntry,
    isSelected: Boolean,
    tuning: NavTuning,
    colors: StyledNavColors,
    motion: NavMotionSpec,
    compaction: Float,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val iconTint by animateColorAsState(
        targetValue = when {
            !isSelected -> colors.inactive
            tuning.indicator.filled -> colors.onIndicator
            else -> colors.mark
        },
        animationSpec = motion.tint,
        label = "styled_tab_icon_tint"
    )
    val textTint by animateColorAsState(
        targetValue = when {
            !isSelected -> colors.inactiveText
            tuning.indicator == NavIndicator.Floating -> colors.onIndicator
            else -> colors.markText
        },
        animationSpec = motion.tint,
        label = "styled_tab_text_tint"
    )
    val scale by animateFloatAsState(
        targetValue = when {
            pressed && motion.animated -> 0.89f
            isSelected -> motion.pop
            else -> 1f
        },
        animationSpec = motion.scale,
        label = "styled_tab_scale"
    )
    val labelVisible = compaction < 0.62f && when (tuning.labels) {
        NavLabelMode.Always -> true
        NavLabelMode.ActiveOnly -> isSelected
        NavLabelMode.Never, NavLabelMode.Expanding -> false
    }
    val labelAlpha by animateFloatAsState(
        targetValue = if (labelVisible) 1f else 0f,
        animationSpec = motion.fade,
        label = "styled_tab_label_alpha"
    )

    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .semantics(mergeDescendants = true) {
                role = Role.Tab
                selected = isSelected
                contentDescription = entry.label
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
        ) {
            StyledTabGlyph(
                entry = entry,
                selected = isSelected,
                tint = iconTint,
                modifier = Modifier.size(tuning.iconDp.dp)
            )
            if (labelVisible || labelAlpha > 0.02f) {
                Text(
                    text = entry.label,
                    color = textTint,
                    fontSize = 10.8.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)),
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .graphicsLayer { alpha = labelAlpha }
                )
            }
        }
    }
}

@Composable
private fun StyledExpandingTabRow(
    entries: List<StyledTabEntry>,
    selectedTab: AppleMusicTab,
    style: AuraNavStyle,
    tuning: NavTuning,
    colors: StyledNavColors,
    motion: NavMotionSpec,
    indicatorAlpha: Float,
    onSelectTab: (AppleMusicTab) -> Unit
) {
    val view = LocalView.current
    val expansion = remember(style) { navExpansionFor(style) }
    val fractions = entries.map { entry ->
        key(entry.destination) {
            animateFloatAsState(
                targetValue = if (entry.tab == selectedTab) 1f else 0f,
                animationSpec = motion.position,
                label = "nav_expand_frac"
            )
        }
    }
    val gap = tuning.spacingDp.dp
    val pad = tuning.paddingDp.dp
    Layout(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = pad)
            .selectableGroup(),
        content = {
            entries.forEachIndexed { index, entry ->
                key(entry.destination) {
                    val isSelected = entry.tab == selectedTab
                    val fraction = fractions[index]
                    val interactionSource = remember { MutableInteractionSource() }
                    val pressed by interactionSource.collectIsPressedAsState()
                    val tint by animateColorAsState(
                        targetValue = when {
                            !isSelected -> colors.inactive
                            tuning.indicator.filled -> colors.onIndicator
                            else -> colors.mark
                        },
                        animationSpec = motion.tint,
                        label = "exp_tint"
                    )
                    val scale by animateFloatAsState(
                        targetValue = if (pressed && motion.animated) 0.94f else 1f,
                        animationSpec = motion.scale,
                        label = "exp_scale"
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .semantics(mergeDescendants = true) {
                                role = Role.Tab
                                selected = isSelected
                                contentDescription = entry.label
                            }
                            .drawBehind {
                                val f = fraction.value.coerceIn(0f, 1.15f)
                                if (f <= 0.01f || indicatorAlpha <= 0.01f) return@drawBehind
                                val pillScale = tuning.indicatorScale / 100f
                                val inset = if (style.floating) 5.dp.toPx() else 8.dp.toPx()
                                val pillH = (size.height - inset * 2f).coerceAtLeast(30.dp.toPx()) * (0.85f + 0.15f * pillScale).coerceAtMost(1f)
                                val topY = (size.height - pillH) / 2f
                                val w = size.width * f.coerceAtMost(1f)
                                val x = (size.width - w) / 2f
                                when {
                                    tuning.indicator.filled -> {
                                        drawRoundRect(
                                            color = colors.indicator,
                                            topLeft = Offset(x, topY),
                                            size = Size(w, pillH),
                                            cornerRadius = CornerRadius(pillH / 2f),
                                            alpha = indicatorAlpha * f.coerceAtMost(1f)
                                        )
                                        if (tuning.indicator == NavIndicator.Floating) {
                                            drawRoundRect(
                                                brush = Brush.verticalGradient(
                                                    listOf(Color.White.copy(alpha = if (colors.isLight) 0.30f else 0.12f), Color.Transparent),
                                                    startY = topY,
                                                    endY = topY + pillH * 0.6f
                                                ),
                                                topLeft = Offset(x, topY),
                                                size = Size(w, pillH),
                                                cornerRadius = CornerRadius(pillH / 2f),
                                                alpha = indicatorAlpha * f.coerceAtMost(1f)
                                            )
                                        }
                                    }
                                    tuning.indicator == NavIndicator.Line -> {
                                        val lineW = (24.dp.toPx() * f).coerceAtLeast(6.dp.toPx())
                                        drawRoundRect(
                                            color = colors.mark,
                                            topLeft = Offset(size.width / 2f - lineW / 2f, size.height - 5.dp.toPx()),
                                            size = Size(lineW, 3.dp.toPx()),
                                            cornerRadius = CornerRadius(2.dp.toPx()),
                                            alpha = indicatorAlpha
                                        )
                                    }
                                    tuning.indicator == NavIndicator.Dot -> {
                                        drawCircle(
                                            color = colors.mark,
                                            radius = 2.5.dp.toPx() * f,
                                            center = Offset(size.width / 2f, size.height - 6.dp.toPx()),
                                            alpha = indicatorAlpha
                                        )
                                    }
                                    else -> Unit
                                }
                            }
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                onClick = {
                                    if (!isSelected && tuning.haptics) {
                                        view.performNavHaptic()
                                    }
                                    onSelectTab(entry.tab)
                                }
                            )
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = expansion.inset + 4.dp)
                        ) {
                            StyledTabGlyph(
                                entry = entry,
                                selected = isSelected,
                                tint = tint,
                                modifier = Modifier.size(tuning.iconDp.dp)
                            )
                            val reveal = fraction.value.coerceIn(0f, 1f)
                            if (reveal > 0.04f) {
                                Spacer(modifier = Modifier.width(expansion.gap * reveal))
                                Text(
                                    text = entry.label,
                                    color = tint,
                                    fontSize = expansion.labelSize,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .layout { measurable, constraints ->
                                            val placeable = measurable.measure(constraints.copy(minWidth = 0))
                                            val revealedW = (placeable.width * reveal).roundToInt()
                                            layout(revealedW, placeable.height) { placeable.placeRelative(0, 0) }
                                        }
                                        .clipToBounds()
                                        .graphicsLayer { alpha = reveal * reveal }
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { measurables, constraints ->
        val gapPx = gap.roundToPx()
        val width = constraints.maxWidth
        val available = (width - gapPx * (measurables.size - 1)).coerceAtLeast(0)
        val weights = fractions.map { 1f + expansion.grow * it.value.coerceIn(0f, 1.15f) }
        val total = weights.sum().coerceAtLeast(1f)
        var assigned = 0
        val placeables = measurables.mapIndexed { index, measurable ->
            val slot = if (index == measurables.lastIndex) {
                available - assigned
            } else {
                (available * weights[index] / total).roundToInt()
            }.coerceAtLeast(0)
            assigned += slot
            measurable.measure(Constraints.fixed(slot, constraints.maxHeight))
        }
        layout(width, constraints.maxHeight) {
            var x = 0
            placeables.forEach { placeable ->
                placeable.placeRelative(x, 0)
                x += placeable.width + gapPx
            }
        }
    }
}

@Composable
private fun StyledSearchOrb(
    entry: StyledTabEntry,
    isSelected: Boolean,
    size: Dp,
    tuning: NavTuning,
    colors: StyledNavColors,
    motion: NavMotionSpec,
    glass: GlassBackdropState?,
    style: AuraNavStyle,
    shape: Shape,
    depth: Float,
    showSelectionCircle: Boolean = true,
    onClick: () -> Unit
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val tint by animateColorAsState(
        targetValue = when {
            !isSelected -> colors.inactive
            !showSelectionCircle -> colors.mark
            tuning.indicator.filled -> colors.onIndicator
            else -> colors.mark
        },
        animationSpec = motion.tint,
        label = "orb_icon_tint"
    )
    val scale by animateFloatAsState(
        targetValue = when {
            pressed && motion.animated -> 0.90f
            isSelected -> motion.pop
            else -> 1f
        },
        animationSpec = motion.scale,
        label = "orb_scale"
    )
    val tilt by animateFloatAsState(
        targetValue = if (isSelected && motion.animated) SplitOrbTilt else 0f,
        animationSpec = motion.scale,
        label = "orb_tilt"
    )
    val bloom by animateFloatAsState(
        targetValue = if (isSelected && showSelectionCircle) 1f else 0f,
        animationSpec = motion.scale,
        label = "orb_bloom"
    )
    val filled = tuning.indicator.filled

    val dockStudio = LocalPlayerStudio.current
    val orbGlassStyle = rememberExhaleDockGlassStyle(
        transparentMode = dockStudio.get("g.style") == 2,
        refractEnabled = dockStudio.get("g.style") == 0 && dockStudio.flag("g.refraction", true),
        enabled = style.floating && dockStudio.flag("g.nav", true)
    )
    androidx.compose.runtime.CompositionLocalProvider(LocalAuraGlassStyle provides orbGlassStyle) {
    Box(
        modifier = Modifier
            .size(size)
            .semantics(mergeDescendants = true) {
                role = Role.Tab
                selected = isSelected
                contentDescription = entry.label
            }
            .navSurfaceMaterial(style, tuning, colors, glass, shape, depth)
            .drawBehind {
                val presence = bloom.coerceIn(0f, 1f)
                val radius = this.size.minDimension / 2f - SplitOrbMarkInset.toPx()
                if (presence <= 0.01f || radius <= 0f) return@drawBehind
                if (filled) {
                    val markRadius = radius * (0.58f + 0.42f * presence)
                    drawCircle(color = colors.indicator, radius = markRadius, alpha = presence)
                    drawCircle(
                        brush = Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = if (colors.isLight) 0.30f else 0.12f), Color.Transparent),
                            startY = center.y - markRadius,
                            endY = center.y + markRadius * 0.25f
                        ),
                        radius = markRadius,
                        alpha = presence
                    )
                } else if (tuning.indicator != NavIndicator.None) {
                    val stroke = SplitOrbRingStroke.toPx()
                    drawCircle(
                        color = colors.mark,
                        radius = radius - stroke / 2f,
                        alpha = presence,
                        style = Stroke(width = stroke)
                    )
                }
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    if (!isSelected && tuning.haptics) {
                        view.performNavHaptic()
                    }
                    onClick()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        StyledTabGlyph(
            entry = entry,
            selected = isSelected,
            tint = tint,
            modifier = Modifier
                .size(tuning.iconDp.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    rotationZ = tilt
                }
        )
    }
    }
}
