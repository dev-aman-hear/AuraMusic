package com.aman.auramusic.ui.theme

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.aman.auramusic.ui.applemusic.menuGlassPane
import com.aman.auramusic.ui.applemusic.rememberMenuGlassStyle
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aman.auramusic.data.model.ThemeMode
import com.aman.auramusic.ui.theme.auratokens.AuraTheme
import com.aman.auramusic.ui.theme.engine.AuraThemeProvider
import com.aman.auramusic.ui.theme.engine.GlassBackdropState
import com.aman.auramusic.ui.theme.engine.LocalAuraGlassStyle
import com.aman.auramusic.ui.theme.engine.LocalGlassBackdrop
import com.aman.auramusic.ui.theme.engine.ThemePreset
import com.aman.auramusic.ui.applemusic.LocalPlayerStudio

@Immutable
data class MorphingGlassMenuItem(
    val label: String,
    val icon: ImageVector,
    val tint: Color? = null,
    val destructive: Boolean = false,
    val onClick: () -> Unit
)

@Composable
fun MorphingGlassMenu(
    items: List<MorphingGlassMenuItem>,
    modifier: Modifier = Modifier,
    title: String = "OPTIONS",
    expanded: Boolean? = null,
    onExpandedChange: ((Boolean) -> Unit)? = null,
    collapsedSize: Dp = 44.dp,
    expandedWidth: Dp = 250.dp,
    config: AuraGlassConfig = LocalAuraGlassConfig.current,
    backdrop: GlassBackdropState? = LocalGlassBackdrop.current,
    collapsedIcon: ImageVector = Icons.Rounded.MoreVert,
    collapsedIconSize: Dp = 21.dp,
    collapsedIconTint: Color? = null,
    showCollapsedSurface: Boolean = true,
    forceDark: Boolean = false,
    contentDescription: String = "More options"
) {
    val haptics = LocalHapticFeedback.current
    var internalExpanded by remember { mutableStateOf(false) }
    val isExpanded = expanded ?: internalExpanded
    val setExpanded: (Boolean) -> Unit = { next ->
        if (onExpandedChange != null) onExpandedChange(next)
        else internalExpanded = next
    }

    val tokens = AuraTheme.tokens
    val studio = LocalPlayerStudio.current
    val useGlass = tokens.isGlassEnabled && config.isTranslucent
    val popupGlass = studio.flag("g.popup", true)
    val effectiveDark = forceDark || tokens.background.luminance() < 0.5f
    val isLightSurface = useGlass && !effectiveDark && config.customTint.luminance() > 0.72f
    val ink = if (forceDark) Color.White else if (useGlass) {
        if (isLightSurface || !effectiveDark) Color(0xFF141418) else Color.White.copy(alpha = 0.94f)
    } else {
        tokens.primaryText
    }
    val transparentMode = studio.get("g.style") == 2
    val refractEnabled = studio.get("g.style") == 0 && studio.flag("g.refraction", true)
    val morphGlassStyle = rememberAuraMusicDockGlassStyle(
        config = config,
        transparentMode = transparentMode,
        refractEnabled = refractEnabled,
        enabled = useGlass
    )
    val mutedInk = ink.copy(alpha = 0.76f)
    val dividerColor = ink.copy(alpha = 0.17f)

    val rowCount = items.size.coerceAtLeast(1)
    val targetHeight = (50 + rowCount * 44).dp

    val morphSpring = spring<Dp>(dampingRatio = 0.72f, stiffness = 340f)
    val width by animateDpAsState(if (isExpanded) expandedWidth else collapsedSize, morphSpring, label = "morph_w")
    val height by animateDpAsState(if (isExpanded) targetHeight else collapsedSize, morphSpring, label = "morph_h")
    val corner by animateDpAsState(if (isExpanded) studio.get("g.round",30).dp else collapsedSize / 2, morphSpring, label = "morph_r")

    val iconAlpha by animateFloatAsState(
        targetValue = if (isExpanded) 0f else 1f,
        animationSpec = tween(if (isExpanded) 130 else 200, easing = FastOutSlowInEasing),
        label = "morph_icon_a"
    )
    val iconRotate by animateFloatAsState(
        targetValue = if (isExpanded) 45f else 0f,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "morph_icon_r"
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (isExpanded) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (isExpanded) 200 else 110,
            delayMillis = if (isExpanded) 70 else 0,
            easing = FastOutSlowInEasing
        ),
        label = "morph_content_a"
    )
    val contentScale by animateFloatAsState(
        targetValue = if (isExpanded) 1f else 0.92f,
        animationSpec = spring(dampingRatio = 0.76f, stiffness = 380f),
        label = "morph_content_s"
    )

    val surfaceAlpha by animateFloatAsState(
        targetValue = if (isExpanded || showCollapsedSurface) 1f else 0f,
        animationSpec = tween(if (isExpanded) 180 else 160, easing = FastOutSlowInEasing),
        label = "morph_surface_a"
    )
    val pressSource = remember { MutableInteractionSource() }
    val pressed by pressSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (!isExpanded && pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 600f),
        label = "morph_press"
    )

    val shape = RoundedCornerShape(corner)

    Box(modifier = modifier, contentAlignment = Alignment.TopEnd) {
        Box(
            modifier = Modifier
                .size(width, height)
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                    transformOrigin = TransformOrigin(1f, 0f)
                }
                .then(
                    if (!isExpanded) {
                        Modifier.clickable(
                            interactionSource = pressSource,
                            indication = null,
                            onClickLabel = contentDescription
                        ) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            setExpanded(true)
                        }
                    } else Modifier
                )
        ) {
            if (surfaceAlpha > 0.01f) {
                val pane = isExpanded || contentAlpha > .01f
                val style = if (pane) rememberMenuGlassStyle(studio,popupGlass) else morphGlassStyle
                CompositionLocalProvider(LocalAuraGlassStyle provides style) {
                    val surface = if (pane) Modifier.menuGlassPane(shape, backdrop, effectiveDark, forceDark) else Modifier.auraMusicDockGlass(
                        shape = shape, backdrop = backdrop, isDark = effectiveDark,
                        config = config, shadowElevation = 10.dp,
                        transparentMode = transparentMode, enabled = useGlass
                    )
                    Box(Modifier.matchParentSize().graphicsLayer { alpha = surfaceAlpha }.then(surface))
                }
            }
            if (iconAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(collapsedSize)
                        .graphicsLayer {
                            alpha = iconAlpha
                            scaleX = 0.6f + 0.4f * iconAlpha
                            scaleY = scaleX
                            rotationZ = iconRotate
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = collapsedIcon,
                        contentDescription = contentDescription,
                        tint = collapsedIconTint ?: ink,
                        modifier = Modifier.size(collapsedIconSize)
                    )
                }
            }

            if (contentAlpha > 0.01f) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .width(expandedWidth)
                        .clip(shape)
                        .verticalScroll(rememberScrollState())
                        .graphicsLayer {
                            alpha = contentAlpha
                            scaleX = contentScale
                            scaleY = contentScale
                            translationY = -6f * (1f - contentAlpha)
                            transformOrigin = TransformOrigin(1f, 0f)
                        }
                        .padding(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 10.dp, end = 2.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = title,
                            color = mutedInk,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.8.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    setExpanded(false)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close",
                                tint = mutedInk,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                    HorizontalDivider(color = dividerColor, modifier = Modifier.padding(bottom = 4.dp))
                    items.forEach { item ->
                        val itemTint = when {
                            item.destructive -> if (effectiveDark) Color(0xFFFF8582) else Color(0xFFB51B26)
                            item.tint != null -> item.tint
                            else -> ink
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    setExpanded(false)
                                    item.onClick()
                                }
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = item.label,
                                color = itemTint,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                tint = itemTint.copy(alpha = 0.94f),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview(name = "Aura Liquid Glass System", widthDp = 920, heightDp = 520, showBackground = true, backgroundColor = 0xFF070709)
@Composable
fun AuraGlassSystemPreview() {
    val sampleItems = remember {
        listOf(
            MorphingGlassMenuItem("Shuffle", Icons.Rounded.Shuffle) {},
            MorphingGlassMenuItem("Add to Library", Icons.Rounded.Star) {},
            MorphingGlassMenuItem("Add to Playlist", Icons.Rounded.Add) {},
            MorphingGlassMenuItem("Share", Icons.Rounded.Share) {}
        )
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0C0C10))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color(0xCCFA233B), Color.Transparent),
                    center = Offset(size.width * 0.16f, size.height * 0.28f),
                    radius = size.height * 0.58f
                )
            )
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color(0xBB7928CA), Color.Transparent),
                    center = Offset(size.width * 0.58f, size.height * 0.62f),
                    radius = size.height * 0.65f
                )
            )
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color(0xAA00C6FF), Color.Transparent),
                    center = Offset(size.width * 0.88f, size.height * 0.26f),
                    radius = size.height * 0.52f
                )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                listOf(
                    "Frosted" to (ThemePreset.APPLE_MUSIC to AuraGlassConfig.Frosted),
                    "Clear" to (ThemePreset.APPLE_MUSIC to AuraGlassConfig.Clear),
                    "Tinted" to (ThemePreset.APPLE_MUSIC to AuraGlassConfig.Tinted),
                    "Opaque (Fallback)" to (ThemePreset.SPOTIFY to AuraGlassConfig.OpaqueFallback)
                ).forEach { (label, pair) ->
                    val (preset, cfg) = pair
                    AuraThemeProvider(
                        preset = preset,
                        themeMode = ThemeMode.DARK,
                        glassConfig = cfg
                    ) {
                        AuraGlassSurface(
                            shape = RoundedCornerShape(22.dp),
                            config = cfg,
                            modifier = Modifier
                                .weight(1f)
                                .height(132.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = label,
                                    color = if (cfg.preset == GlassStylePreset.CLEAR) Color.White else Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "blur ${cfg.blurRadius.value.toInt()}dp · α ${"%.2f".format(cfg.opacity)}",
                                    color = Color.White.copy(alpha = 0.72f),
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }

            AuraThemeProvider(
                preset = ThemePreset.APPLE_MUSIC,
                themeMode = ThemeMode.DARK,
                glassConfig = AuraGlassConfig.Frosted
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Collapsed", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                        MorphingGlassMenu(items = sampleItems, expanded = false, onExpandedChange = {})
                    }
                    Column(horizontalAlignment = Alignment.Start, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Expanded", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                        MorphingGlassMenu(items = sampleItems, expanded = true, onExpandedChange = {})
                    }
                }
            }
        }
    }
}
