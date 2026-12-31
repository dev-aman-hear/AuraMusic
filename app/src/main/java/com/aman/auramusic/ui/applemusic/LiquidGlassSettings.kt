package com.aman.auramusic.ui.applemusic

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aman.auramusic.online.model.OnlineSong
import com.aman.auramusic.ui.auramusic.tabs.AuraMusicArtworkImage
import com.aman.auramusic.ui.auramusic.turntable.AuraMusicTurntableLabel
import com.aman.auramusic.ui.theme.AuraGlassConfig
import com.aman.auramusic.ui.theme.GlassStylePreset
import com.aman.auramusic.ui.theme.engine.LocalAuraGlassStyle
import com.aman.auramusic.ui.theme.engine.ThemeProvider
import com.aman.auramusic.ui.theme.engine.ThemeTokens
import com.aman.auramusic.ui.theme.engine.glassBackdropSource
import com.aman.auramusic.ui.theme.engine.rememberGlassBackdropState

internal val LiquidGlassMaxContentWidth = 520.dp
private val LiquidGlassLightBackground = Color(0xFFF2F2F7)
private val LiquidGlassLightCard = Color(0xFFFFFFFF)
private val LiquidGlassLightDivider = Color(0xFFE5E5EA)
private val LiquidGlassBlueLight = Color(0xFF007AFF)
private val LiquidGlassBlueDark = Color(0xFF0A84FF)

internal data class PreviewSleeve(
    val title: String,
    val subtitle: String,
    val artworkUrl: String?,
    val fallbackColors: List<Color>
)

private val FallbackPreviewSleeves = listOf(
    PreviewSleeve("Midnight Echoes", "Luna", null, listOf(Color(0xFF3A1C71), Color(0xFFD76D77))),
    PreviewSleeve("Glass Horizon", "Kaelen", null, listOf(Color(0xFF0F2027), Color(0xFF2C9C9A))),
    PreviewSleeve("Velvet Skies", "Solstice", null, listOf(Color(0xFF2E5FD8), Color(0xFF8E54E9)))
)

internal fun buildPreviewSleeves(
    songs: List<OnlineSong>,
    previewArtwork: String,
    localOnlyMode: Boolean
): List<PreviewSleeve> {
    val sanitizedUrl: (String?) -> String? = { raw ->
        val value = raw?.trim().orEmpty()
        when {
            value.isEmpty() -> null
            localOnlyMode && (value.startsWith("http://", true) || value.startsWith("https://", true)) -> null
            else -> value
        }
    }
    val real = songs.take(3).mapIndexed { index, song ->
        val fallback = FallbackPreviewSleeves[index % FallbackPreviewSleeves.size]
        PreviewSleeve(
            title = song.title.ifBlank { fallback.title },
            subtitle = song.artist.ifBlank { fallback.subtitle },
            artworkUrl = sanitizedUrl(song.artworkUrl),
            fallbackColors = fallback.fallbackColors
        )
    }
    if (real.size == 3) return real

    val fallbackUrl = sanitizedUrl(previewArtwork)
    return List(3) { index ->
        real.getOrNull(index) ?: FallbackPreviewSleeves[index].copy(
            artworkUrl = if (index == 0 && real.isEmpty()) fallbackUrl else null
        )
    }
}

internal data class LiquidGlassPalette(
    val pageBackground: Color,
    val groupBackground: Color,
    val divider: Color,
    val checkColor: Color,
    val cardBorder: Color
)

@Composable
internal fun rememberLiquidGlassPalette(tokens: ThemeTokens): LiquidGlassPalette =
    remember(tokens) {
        if (tokens.isDark) {
            LiquidGlassPalette(
                pageBackground = tokens.background,
                groupBackground = tokens.cardBackground,
                divider = tokens.divider,
                checkColor = LiquidGlassBlueDark,
                cardBorder = tokens.cardBorder
            )
        } else {
            val invertStandardLight = tokens.background.luminance() > 0.96f &&
                tokens.cardBackground.luminance() < tokens.background.luminance()
            val bgChroma = maxOf(tokens.background.red, tokens.background.green, tokens.background.blue) -
                minOf(tokens.background.red, tokens.background.green, tokens.background.blue)
            val isNeutralLight = bgChroma < 0.04f && tokens.background.luminance() > 0.91f
            val pageBg = when {
                invertStandardLight -> tokens.cardBackground
                isNeutralLight -> LiquidGlassLightBackground
                else -> tokens.background
            }
            val groupBg = if (invertStandardLight) tokens.background else LiquidGlassLightCard
            val border = if (invertStandardLight || isNeutralLight) Color.Black.copy(alpha = 0.05f) else tokens.cardBorder
            LiquidGlassPalette(
                pageBackground = if (pageBg.luminance() > 0.95f) LiquidGlassLightBackground else pageBg,
                groupBackground = groupBg,
                divider = if (invertStandardLight || isNeutralLight) LiquidGlassLightDivider else tokens.divider,
                checkColor = LiquidGlassBlueLight,
                cardBorder = border
            )
        }
    }

internal fun resolveGlassPresetSelection(
    current: AuraGlassConfig,
    target: GlassStylePreset
): AuraGlassConfig? = if (current.preset == target) null else AuraGlassConfig.forPreset(target)

internal fun shouldExpandAdvancedGlassInitially(config: AuraGlassConfig): Boolean =
    config.preset == GlassStylePreset.FROSTED || config.preset == GlassStylePreset.OPAQUE_FALLBACK

@Composable
internal fun LiquidGlassHeader(
    showBack: Boolean,
    onBack: () -> Unit,
    tokens: ThemeTokens
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(48.dp),
            contentAlignment = Alignment.Center
        ) {
            if (showBack) {
                val circleFill = if (tokens.isDark) {
                    Color.White.copy(alpha = 0.10f)
                } else {
                    Color.White.copy(alpha = 0.94f)
                }
                val circleBorder = if (tokens.isDark) {
                    Color.White.copy(alpha = 0.14f)
                } else {
                    Color.Black.copy(alpha = 0.05f)
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onBack, role = Role.Button)
                        .semantics { contentDescription = "Back" },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .shadow(
                                elevation = if (tokens.isDark) 0.dp else 4.dp,
                                shape = CircleShape,
                                ambientColor = Color.Black.copy(alpha = 0.14f),
                                spotColor = Color.Black.copy(alpha = 0.14f)
                            )
                            .clip(CircleShape)
                            .background(circleFill)
                            .border(0.6.dp, circleBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = null,
                            tint = tokens.primaryText,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
        Text(
            text = "Liquid Glass",
            color = tokens.primaryText,
            fontSize = 17.5.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() }
        )
        Spacer(modifier = Modifier.size(48.dp))
    }
}

@Composable
internal fun LiquidGlassPreviewCard(
    config: AuraGlassConfig,
    studio: PlayerStudio,
    refractionEnabled: Boolean,
    previewSongs: List<OnlineSong>,
    previewArtwork: String,
    localOnlyMode: Boolean,
    maxCardHeight: Dp,
    modifier: Modifier = Modifier
) {
    val tokens = ThemeProvider.tokens
    val popupEnabled = studio.flag("g.popup", true)
    val backdrop = rememberGlassBackdropState(
        enabled = popupEnabled && config.isTranslucent,
        allowOutsideThemePreset = true
    )
    val sleeves = remember(previewSongs, previewArtwork, localOnlyMode) {
        buildPreviewSleeves(previewSongs, previewArtwork, localOnlyMode)
    }
    val cardShape = RoundedCornerShape(24.dp)
    val borderColor = if (tokens.isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f)
    val density = LocalDensity.current
    val previewDensity = remember(density) {
        Density(density = density.density, fontScale = density.fontScale.coerceAtMost(1.05f))
    }

    CompositionLocalProvider(LocalDensity provides previewDensity) {
        BoxWithConstraints(
            modifier = modifier
                .widthIn(max = LiquidGlassMaxContentWidth)
                .fillMaxWidth()
                .height(maxCardHeight)
                .clip(cardShape)
                .background(tokens.background)
                .border(0.8.dp, borderColor, cardShape)
                .clearAndSetSemantics {
                    contentDescription = "Aura Music menu glass preview"
                }
        ) {
            val compact = maxHeight < 185.dp
            val menuWidth = (maxWidth * 0.51f).coerceIn(156.dp, 224.dp)
            val menuRadius = (studio.get("g.round", 40).coerceIn(22, 40) * 0.72f).dp

            AuraHomePreviewBackdrop(
                tokens = tokens,
                sleeves = sleeves,
                compact = compact,
                modifier = Modifier
                    .fillMaxSize()
                    .glassBackdropSource(backdrop)
            )

            val menuShape = RoundedCornerShape(menuRadius)
            val primaryInk = if (tokens.isDark) Color.White else Color(0xFF111114)
            val hairline = if (tokens.isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.09f)

            CompositionLocalProvider(
                LocalMenuConfig provides config,
                LocalMenuRefraction provides refractionEnabled
            ) {
                val menuStyle = rememberMenuGlassStyle(studio, popupEnabled)
                CompositionLocalProvider(LocalAuraGlassStyle provides menuStyle) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = if (compact) 12.dp else 16.dp, top = if (compact) 8.dp else 14.dp)
                            .width(menuWidth)
                            .menuGlassPane(menuShape, backdrop, tokens.isDark)
                            .padding(vertical = if (compact) 6.dp else 8.dp)
                    ) {
                        PreviewMenuRow(
                            icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                            label = "Play Next",
                            tint = primaryInk,
                            compact = compact
                        )
                        PreviewMenuRow(
                            icon = Icons.AutoMirrored.Rounded.QueueMusic,
                            label = "Add to Queue",
                            tint = primaryInk,
                            compact = compact
                        )
                        HorizontalDivider(
                            color = hairline,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 3.dp)
                        )
                        PreviewMenuRow(
                            icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                            label = "Add to Playlist",
                            tint = primaryInk,
                            compact = compact
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AuraHomePreviewBackdrop(
    tokens: ThemeTokens,
    sleeves: List<PreviewSleeve>,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    val accentTopAlpha = if (tokens.isDark) 0.28f else 0.14f
    Box(modifier = modifier.background(tokens.background)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to tokens.accent.copy(alpha = accentTopAlpha),
                        0.48f to tokens.accentSecondary.copy(alpha = accentTopAlpha * 0.35f),
                        1f to Color.Transparent
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (compact) 12.dp else 16.dp, vertical = if (compact) 10.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    AuraMusicTurntableLabel(
                        text = "AURA MUSIC · LISTENING ROOM",
                        modifier = Modifier.alpha(0.9f)
                    )
                    Text(
                        text = "Home",
                        color = tokens.primaryText,
                        fontSize = if (compact) 19.sp else 23.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
                Box(
                    modifier = Modifier
                        .size(if (compact) 26.dp else 30.dp)
                        .clip(CircleShape)
                        .background(tokens.accent.copy(alpha = if (tokens.isDark) 0.24f else 0.16f))
                        .border(0.6.dp, tokens.cardBorder, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        tint = tokens.accent,
                        modifier = Modifier.size(if (compact) 14.dp else 16.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 7.dp)) {
                Text(
                    text = "RECENTLY PLAYED",
                    color = tokens.secondaryText,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.2.sp,
                    maxLines = 1
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp)
                ) {
                    sleeves.forEach { sleeve ->
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            AuraMusicArtworkImage(
                                artworkUrl = sleeve.artworkUrl,
                                contentDescription = null,
                                shape = RoundedCornerShape(10.dp),
                                fallbackColors = sleeve.fallbackColors,
                                showBorder = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                            )
                            Text(
                                text = sleeve.title,
                                color = tokens.primaryText,
                                fontSize = if (compact) 9.5.sp else 10.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = sleeve.subtitle,
                                color = tokens.secondaryText,
                                fontSize = if (compact) 8.5.sp else 9.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewMenuRow(
    icon: ImageVector,
    label: String,
    tint: Color,
    compact: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = if (compact) 12.dp else 14.dp,
                vertical = if (compact) 6.dp else 8.dp
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 9.dp else 11.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint.copy(alpha = 0.92f),
            modifier = Modifier.size(if (compact) 15.dp else 17.dp)
        )
        Text(
            text = label,
            color = tint,
            fontSize = if (compact) 11.5.sp else 13.sp,
            fontWeight = FontWeight.Normal,
            letterSpacing = (-0.2).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun LiquidGlassPresetCard(
    selectedPreset: GlassStylePreset,
    palette: LiquidGlassPalette,
    tokens: ThemeTokens,
    onSelect: (GlassStylePreset) -> Unit
) {
    val cardShape = RoundedCornerShape(22.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(palette.groupBackground)
            .border(0.6.dp, palette.cardBorder, cardShape)
            .selectableGroup()
    ) {
        val options = listOf(GlassStylePreset.CLEAR, GlassStylePreset.TINTED)
        options.forEachIndexed { index, preset ->
            if (index > 0) {
                HorizontalDivider(
                    modifier = Modifier.padding(start = 18.dp),
                    thickness = 0.6.dp,
                    color = palette.divider
                )
            }
            val selected = selectedPreset == preset
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .selectable(
                        selected = selected,
                        role = Role.RadioButton,
                        onClick = { onSelect(preset) }
                    )
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = preset.label,
                    color = tokens.primaryText,
                    fontSize = 16.5.sp,
                    fontWeight = FontWeight.Normal,
                    modifier = Modifier.weight(1f)
                )
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = palette.checkColor,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun LiquidGlassMenuContrastCard(
    checked: Boolean,
    enabled: Boolean,
    subtitle: String,
    palette: LiquidGlassPalette,
    tokens: ThemeTokens,
    onCheckedChange: (Boolean) -> Unit
) {
    val cardShape = RoundedCornerShape(22.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(palette.groupBackground)
            .border(0.6.dp, palette.cardBorder, cardShape)
            .heightIn(min = 56.dp)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .padding(horizontal = 18.dp, vertical = 12.dp)
            .alpha(if (enabled) 1f else 0.56f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "Increase menu contrast",
                color = tokens.primaryText,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                color = tokens.secondaryText,
                fontSize = 12.5.sp,
                lineHeight = 16.5.sp
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = palette.checkColor
            )
        )
    }
}

@Composable
internal fun LiquidGlassAdvancedSection(
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    glassConfig: AuraGlassConfig,
    palette: LiquidGlassPalette,
    tokens: ThemeTokens,
    onSelectPreset: (GlassStylePreset) -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val cardShape = RoundedCornerShape(22.dp)
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        label = "advanced_glass_chevron"
    )
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(palette.groupBackground)
                .border(0.6.dp, palette.cardBorder, cardShape)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clickable(onClick = onToggleExpanded, role = Role.Button)
                    .semantics {
                        stateDescription = if (expanded) "Expanded" else "Collapsed"
                    }
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Advanced",
                    color = tokens.primaryText,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = glassConfig.preset.label,
                    color = tokens.secondaryText,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(end = 6.dp)
                )
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = tokens.tertiaryText,
                    modifier = Modifier
                        .size(20.dp)
                        .rotate(chevronRotation)
                )
            }
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(palette.groupBackground)
                        .border(0.6.dp, palette.cardBorder, cardShape)
                        .selectableGroup()
                ) {
                    val extraPresets = listOf(GlassStylePreset.FROSTED, GlassStylePreset.OPAQUE_FALLBACK)
                    extraPresets.forEachIndexed { index, preset ->
                        if (index > 0) {
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 18.dp),
                                thickness = 0.6.dp,
                                color = palette.divider
                            )
                        }
                        val selected = glassConfig.preset == preset
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .selectable(
                                    selected = selected,
                                    role = Role.RadioButton,
                                    onClick = { onSelectPreset(preset) }
                                )
                                .padding(horizontal = 18.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = preset.label,
                                color = tokens.primaryText,
                                fontSize = 15.5.sp,
                                modifier = Modifier.weight(1f)
                            )
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = palette.checkColor,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
                content()
            }
        }
    }
}
