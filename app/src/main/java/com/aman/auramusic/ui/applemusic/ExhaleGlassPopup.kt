// Apple player popovers, adapted from Exhale AudioQualityCard and ExhaleSoundOutputPopup.
package com.aman.auramusic.ui.applemusic

import android.os.Build
import android.view.WindowManager
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.*
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.*
import com.aman.auramusic.R
import com.aman.auramusic.ui.theme.engine.AuraGlassStyle
import com.aman.auramusic.ui.theme.engine.GlassBackdropState
import com.aman.auramusic.ui.theme.engine.LocalAuraGlassStyle
import com.aman.auramusic.ui.theme.engine.ThemeProvider
import com.aman.auramusic.ui.theme.engine.glassFrost
import com.aman.auramusic.ui.themes.applemusic.exhaleSpecularRim
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val glassLight = Brush.verticalGradient(listOf(
    Color.White.copy(alpha = .14f), Color.White.copy(alpha = .03f), Color.White.copy(alpha = .06f)))

@Composable
private fun rememberExhaleOverlayGlassStyle(
    studio: PlayerStudio,
    enabled: Boolean,
    defaultBlurDp: Float,
    lensHeightDp: Float,
    lensAmountDp: Float
): AuraGlassStyle {
    val base = LocalAuraGlassStyle.current
    val config = com.aman.auramusic.ui.theme.LocalAuraGlassConfig.current
    val glassAllowed = com.aman.auramusic.ui.theme.auratokens.AuraTheme.tokens.isGlassEnabled && enabled && config.isTranslucent
    val refracts = glassAllowed && studio.get("g.style") == 0 && studio.flag("g.refraction", true)
    val blur = if (glassAllowed && studio.get("g.style") != 2) {
        maxOf(config.blurRadius.value, defaultBlurDp).coerceIn(8f, 30f)
    } else 0f
    return remember(base, config, glassAllowed, blur, refracts, lensHeightDp, lensAmountDp) {
        config.toGlassStyle(base, isGlassAllowed = glassAllowed).copy(
            blurDp = blur,
            refraction = refracts,
            lensHeightDp = lensHeightDp,
            lensAmountDp = lensAmountDp,
            backdropResolution = 0.5f
        )
    }
}

@Composable
private fun Modifier.exhaleOverlayGlass(
    shape: Shape,
    backdrop: GlassBackdropState?,
    isDark: Boolean,
    enabled: Boolean,
    blurDp: Dp,
    rimStrength: Float,
    isDialog: Boolean = false
): Modifier {
    val tokens = com.aman.auramusic.ui.theme.auratokens.AuraTheme.tokens
    val config = com.aman.auramusic.ui.theme.LocalAuraGlassConfig.current
    val useGlass = tokens.isGlassEnabled && enabled && config.isTranslucent
    if (!useGlass) {
        return this
            .clip(shape)
            .background(tokens.elevatedSurface.copy(alpha = 1f))
    }
    val transparentMode = LocalPlayerStudio.current.get("g.style") == 2
    val effectiveBlur = if (transparentMode) 0.dp else maxOf(config.blurRadius, blurDp).coerceAtMost(32.dp)
    val tintAlpha = if (transparentMode) {
        0.06f
    } else {
        (if (isDialog) maxOf(config.opacity, 0.44f) else maxOf(config.opacity, 0.36f)).coerceIn(0.18f, 0.88f)
    }
    val frostedFilm = if (isDark) {
        config.customTint.let { if (it.luminance() > 0.72f) Color(0xFF141418) else it }.copy(alpha = tintAlpha)
    } else {
        Color(0xFFFCFCFE).copy(alpha = if (transparentMode) 0.06f else maxOf(config.opacity, 0.46f))
    }
    val fallbackFilm = if (transparentMode) frostedFilm else if (isDark) {
        Color(0xFF18181D).copy(alpha = if (isDialog) 0.84f else 0.78f)
    } else {
        Color(0xFFF7F7FB).copy(alpha = 0.86f)
    }
    val depthSheen = if (isDark) {
        Brush.verticalGradient(
            0f to Color.White.copy(alpha = 0.10f),
            0.22f to Color.Transparent,
            0.84f to Color.Transparent,
            1f to Color.Black.copy(alpha = 0.14f)
        )
    } else {
        Brush.verticalGradient(
            0f to Color.White.copy(alpha = 0.32f),
            0.28f to Color.White.copy(alpha = 0.04f),
            1f to Color.Black.copy(alpha = 0.04f)
        )
    }
    val surface = if (backdrop != null && effectiveBlur > 0.dp) {
        Modifier.glassFrost(
            state = backdrop,
            blurRadius = effectiveBlur,
            refractionShape = shape,
            followsLook = false,
            allowOutsideThemePreset = true,
            onDrawFrosted = {
                drawRect(frostedFilm)
                drawRect(depthSheen)
            },
            onDrawFallback = {
                drawRect(fallbackFilm)
                drawRect(depthSheen)
            }
        )
    } else {
        Modifier
            .background(fallbackFilm)
            .background(depthSheen)
    }
    val resolvedRim = maxOf(config.borderAlpha, rimStrength * 0.65f).coerceIn(0f, 0.65f)
    return this
        .shadow(
            elevation = if (isDialog) 26.dp else 22.dp,
            shape = shape,
            ambientColor = Color.Black.copy(alpha = if (isDark) 0.28f else 0.12f),
            spotColor = Color.Black.copy(alpha = if (isDark) 0.42f else 0.18f)
        )
        .clip(shape)
        .then(surface)
        .then(
            if (resolvedRim > 0.01f) {
                Modifier.exhaleSpecularRim(
                    shape = shape,
                    strength = resolvedRim,
                    width = 0.85.dp
                )
            } else Modifier
        )
}

@Composable
internal fun Modifier.playerGlass(shape: Shape): Modifier {
    val studio = LocalPlayerStudio.current
    if (!studio.flag("g.player",true)) return clip(shape)
    val opacity = if (studio.get("g.style")==2) .06f else studio.get("g.opacity",32) / 100f
    val tint = studio.color("g.tint",Color.Black).copy(alpha=opacity)
    val rim = studio.color("g.rim",Color.White).copy(alpha=studio.get("g.highlight",55)/100f)
    return clip(shape).background(tint).background(glassLight)
        .border(1.dp, Brush.linearGradient(listOf(rim, Color.Transparent, rim)), shape)
}

@Composable
internal fun ExhaleGlassPopup(
    track: AppleMusicTrackUi,
    devices: Boolean,
    accent: Color,
    backdrop: GlassBackdropState? = null,
    close: () -> Unit
) {
    val context = LocalContext.current
    val studio = LocalPlayerStudio.current
    val scope = rememberCoroutineScope()
    val enabled = studio.flag("g.popup", true)
    val blur = if (enabled && studio.get("g.style") != 2) studio.get("g.blur", 18) else 0
    val blurDp = if (enabled && studio.get("g.style") != 2) blur.coerceIn(6, 26).dp else 0.dp
    val rimStrength = ((studio.get("g.highlight", 42) / 100f) * 0.95f).coerceIn(0.32f, 0.56f)
    val glassStyle = rememberExhaleOverlayGlassStyle(
        studio = studio,
        enabled = enabled,
        defaultBlurDp = 26f,
        lensHeightDp = 16f,
        lensAmountDp = 18f
    )
    val muted = Color.White.copy(alpha = 0.66f)
    val hairline = Color.White.copy(alpha = 0.12f)
    val route = if (devices) rememberAppleOutputName() else null
    val shape = RoundedCornerShape(studio.get("g.round", 30).coerceIn(22, 36).dp)
    val configuration = LocalConfiguration.current
    val width = (minOf(configuration.screenWidthDp, configuration.screenHeightDp).dp *
        if (devices) .88f else .79f).coerceIn(272.dp, 396.dp)

    @Composable
    fun PopupContent() {
        val reveal = remember { Animatable(0f) }
        var closing by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) {
            reveal.animateTo(
                1f,
                spring(dampingRatio = 0.78f, stiffness = 420f, visibilityThreshold = 0.001f)
            )
        }
        fun dismissWithSpring() {
            if (closing) return
            closing = true
            scope.launch {
                reveal.animateTo(0f, tween(140, easing = FastOutLinearInEasing))
                close()
            }
        }
        androidx.activity.compose.BackHandler(onBack = ::dismissWithSpring)
        val p = reveal.value

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.20f * p.coerceIn(0f, 1f)))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = ::dismissWithSpring
                ),
            contentAlignment = Alignment.Center
        ) {
            CompositionLocalProvider(LocalAuraGlassStyle provides glassStyle) {
                Column(
                    modifier = Modifier
                        .width(width)
                        .graphicsLayer {
                            alpha = (p * 1.35f).coerceIn(0f, 1f)
                            scaleX = 0.90f + 0.10f * p
                            scaleY = scaleX
                        }
                        .exhaleOverlayGlass(
                            shape = shape,
                            backdrop = backdrop,
                            isDark = true,
                            enabled = enabled,
                            blurDp = blurDp,
                            rimStrength = rimStrength,
                            isDialog = true
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                        .verticalScroll(rememberScrollState())
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (devices) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            EmptyArtworkPlaceholder(Modifier.size(48.dp), track.artworkUrl, 10.dp)
                            Column(Modifier.weight(1f)) {
                                Text(
                                    track.title,
                                    color = Color.White,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    track.artist,
                                    color = muted,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.10f))
                                    .exhaleSpecularRim(CircleShape, strength = 0.28f, width = 0.6.dp)
                                    .clickable(onClick = ::dismissWithSpring),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.Close,
                                    "Close",
                                    tint = Color.White.copy(alpha = 0.82f),
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                        HorizontalDivider(color = hairline)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                when (route) {
                                    "Phone Speaker" -> Icons.Rounded.PhoneAndroid
                                    "Wired Headphones" -> Icons.Rounded.Headphones
                                    else -> Icons.Rounded.SpeakerGroup
                                },
                                null,
                                tint = Color.White
                            )
                            Text(
                                route ?: "Audio output",
                                Modifier.weight(1f).padding(horizontal = 12.dp),
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (route != null) {
                                Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(19.dp))
                            }
                        }
                        AppleDeckVolume(accent)
                    } else {
                        Spacer(Modifier.height(2.dp))
                        if (track.qualityBadge.contains("lossless", true) || track.qualityBadge.contains("hi-res", true)) {
                            Icon(
                                painterResource(R.drawable.exhale_lossless),
                                null,
                                Modifier.align(Alignment.CenterHorizontally).size(62.dp, 33.dp),
                                tint = Color.White.copy(alpha = 0.82f)
                            )
                        } else {
                            Icon(
                                Icons.Rounded.HighQuality,
                                null,
                                Modifier.align(Alignment.CenterHorizontally).size(40.dp),
                                tint = Color.White.copy(alpha = 0.82f)
                            )
                        }
                        Column(Modifier.padding(horizontal = 8.dp)) {
                            Text(track.qualityBadge, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                            Text(track.title, color = muted, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        HorizontalDivider(color = hairline)
                        val specs = track.qualityDetail.split('•').map { it.trim() }.filter { it.isNotEmpty() }
                        specs.forEachIndexed { index, value ->
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    when {
                                        index == specs.lastIndex && specs.size > 1 -> "Source"
                                        specs.size >= 3 && index == 1 -> "Quality"
                                        value.contains("bps", true) -> "Bitrate"
                                        else -> "Format"
                                    },
                                    color = muted,
                                    fontSize = 14.5.sp
                                )
                                Text(
                                    value,
                                    Modifier.weight(1f),
                                    color = Color.White,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.End
                                )
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 46.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                            .exhaleSpecularRim(CircleShape, strength = 0.34f, width = 0.7.dp)
                            .clickable {
                                if (devices) openAppleOutput(context) {
                                    android.widget.Toast.makeText(context, "Audio settings unavailable", android.widget.Toast.LENGTH_SHORT).show()
                                }
                                dismissWithSpring()
                            }
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            if (devices) "Manage devices" else "Done",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }

    if (backdrop != null) {
        PopupContent()
    } else {
        Dialog(
            onDismissRequest = close,
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            val window = (LocalView.current.parent as? DialogWindowProvider)?.window
            DisposableEffect(window, blur) {
                window?.setDimAmount(0f)
                if (Build.VERSION.SDK_INT >= 31 && window != null && blur > 0) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    window.attributes = window.attributes.apply {
                        blurBehindRadius = (blur * context.resources.displayMetrics.density).toInt()
                    }
                }
                onDispose { if (blur > 0) window?.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND) }
            }
            PopupContent()
        }
    }
}

internal object ExhaleMenuAnchor {
    var lastTouch: Offset = Offset.Unspecified
}

@Composable
internal fun Modifier.recordExhaleMenuAnchor(): Modifier {
    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    return this
        .onGloballyPositioned { rootOrigin = it.positionInWindow() }
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                ExhaleMenuAnchor.lastTouch = rootOrigin + down.position
            }
        }
}

internal data class ExhaleGlassMenuItem(
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    val selected: Boolean = false,
    val destructive: Boolean = false,
    val dividerBefore: Boolean = false,
    val onClick: () -> Unit
)

internal data class ExhaleGlassMenuHeader(
    val title: String,
    val subtitle: String = "",
    val artworkUrl: String? = null,
    val infoRows: List<Pair<String, String>> = emptyList()
)

@Composable
internal fun ExhaleGlassContextMenu(
    title: String? = null,
    items: List<ExhaleGlassMenuItem>,
    onDismiss: () -> Unit,
    header: ExhaleGlassMenuHeader? = null,
    quickActions: List<ExhaleGlassMenuItem> = emptyList(),
    customContent: (@Composable () -> Unit)? = null,
    forceDark: Boolean = false,
    anchor: Offset? = null,
    backdrop: GlassBackdropState? = null,
    rightAlignedIcons: Boolean = false,
    showCloseButton: Boolean = false
) {
    val context = LocalContext.current
    val studio = LocalPlayerStudio.current
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val isDark = forceDark || ThemeProvider.tokens.isDark
    val enabled = studio.flag("g.popup", true)
    val blur = if (enabled && studio.get("g.style") != 2) studio.get("g.blur", 15) else 0
    val blurDp = if (enabled && studio.get("g.style") != 2) blur.coerceIn(6, 26).dp else 0.dp
    val cornerRadius = studio.get("g.round", 30).coerceIn(22, 36).dp
    val shape = RoundedCornerShape(cornerRadius)
    val touched = remember { anchor ?: ExhaleMenuAnchor.lastTouch }
    val rimStrength = ((studio.get("g.highlight", 42) / 100f) * 0.95f).coerceIn(0.32f, 0.56f)
    val glassStyle = rememberExhaleOverlayGlassStyle(
        studio = studio,
        enabled = enabled,
        defaultBlurDp = 22f,
        lensHeightDp = 14f,
        lensAmountDp = 22f
    )

    val primaryInk = if (isDark) Color.White else Color(0xFF111114)
    val secondaryInk = if (isDark) Color.White.copy(alpha = 0.66f) else Color(0xFF111114).copy(alpha = 0.62f)
    val hairline = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f)
    val accentTint = if (isDark) Color(0xFFFF375F) else Color(0xFFFA2D48)
    val destructiveTint = Color(0xFFFF453A)

    val scrimColor = Color.Black.copy(alpha = if (isDark) 0.12f else 0.06f)

    @Composable
    fun MenuHostContent(onBack: () -> Unit) {
        val progress = remember { Animatable(0f) }
        var closing by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) {
            progress.animateTo(
                1f,
                spring(dampingRatio = 0.72f, stiffness = 340f, visibilityThreshold = 0.001f)
            )
        }
        fun dismissWithSpring() {
            if (closing) return
            closing = true
            scope.launch {
                progress.animateTo(0f, tween(135, easing = FastOutLinearInEasing))
                onDismiss()
            }
        }
        androidx.activity.compose.BackHandler(onBack = ::dismissWithSpring)

        var panelSize by remember { mutableStateOf(IntSize.Zero) }
        var overlayOrigin by remember { mutableStateOf(Offset.Zero) }
        var showInfo by remember { mutableStateOf(false) }
        val p = progress.value

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { overlayOrigin = it.positionInWindow() }
                .background(scrimColor.copy(alpha = scrimColor.alpha * p.coerceIn(0f, 1f)))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = ::dismissWithSpring
                )
        ) {
            val screenW = with(density) { maxWidth.toPx() }
            val screenH = with(density) { maxHeight.toPx() }
            val margin = with(density) { 16.dp.toPx() }
            val safeTop = WindowInsets.safeDrawing.getTop(density) + margin
            val safeBottom = screenH - WindowInsets.safeDrawing.getBottom(density) - margin
            val reach = with(density) { 22.dp.toPx() }
            val maxPanelHeight = with(density) { (safeBottom - safeTop).toDp() }.coerceAtMost(480.dp)

            val localTouch = if (touched.isSpecified) touched - overlayOrigin else Offset.Unspecified
            val hasTouch = localTouch.isSpecified && localTouch.x > 0f && localTouch.y > 0f
            val anchorPoint = if (hasTouch) localTouch else Offset(screenW - margin, safeTop + reach)
            val panelW = panelSize.width.toFloat().coerceAtLeast(with(density) { 248.dp.toPx() })
            val panelH = panelSize.height.toFloat().coerceAtLeast(with(density) { 120.dp.toPx() })
            val alignRight = anchorPoint.x >= screenW * 0.42f
            val openUp = anchorPoint.y > screenH * 0.62f && (anchorPoint.y - panelH) >= safeTop

            val targetLeft = if (alignRight) {
                (anchorPoint.x + reach - panelW).coerceIn(margin, (screenW - panelW - margin).coerceAtLeast(margin))
            } else {
                (anchorPoint.x - reach).coerceIn(margin, (screenW - panelW - margin).coerceAtLeast(margin))
            }
            val targetTop = if (openUp) {
                (anchorPoint.y - panelH + reach).coerceIn(safeTop, (safeBottom - panelH).coerceAtLeast(safeTop))
            } else {
                (anchorPoint.y - reach).coerceIn(safeTop, (safeBottom - panelH).coerceAtLeast(safeTop))
            }
            val originX = if (panelSize.width > 0) {
                ((anchorPoint.x - targetLeft) / panelSize.width).coerceIn(0f, 1f)
            } else if (alignRight) 1f else 0f
            val originY = if (panelSize.height > 0) {
                ((anchorPoint.y - targetTop) / panelSize.height).coerceIn(0f, 1f)
            } else if (openUp) 1f else 0f

            val revealScale = 0.78f + 0.22f * p

            CompositionLocalProvider(LocalAuraGlassStyle provides glassStyle) {
                Column(
                    modifier = Modifier
                        .offset { IntOffset(targetLeft.roundToInt(), targetTop.roundToInt()) }
                        .onSizeChanged { panelSize = it }
                        .widthIn(min = 236.dp, max = 282.dp)
                        .heightIn(max = maxPanelHeight)
                        .graphicsLayer {
                            alpha = (p * 1.45f).coerceIn(0f, 1f)
                            scaleX = revealScale
                            scaleY = revealScale
                            transformOrigin = TransformOrigin(originX, originY)
                        }
                        .exhaleOverlayGlass(
                            shape = shape,
                            backdrop = backdrop,
                            isDark = isDark,
                            enabled = enabled,
                            blurDp = blurDp,
                            rimStrength = if (isDark) rimStrength else (rimStrength * 0.85f).coerceIn(0.30f, 0.52f),
                            isDialog = false
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 8.dp)
                ) {
                if (header != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = 16.dp,
                                end = if (header.infoRows.isNotEmpty()) 10.dp else 16.dp,
                                top = 6.dp,
                                bottom = 8.dp
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (!header.artworkUrl.isNullOrBlank()) {
                            EmptyArtworkPlaceholder(
                                modifier = Modifier.size(40.dp),
                                artworkUrl = header.artworkUrl,
                                cornerRadius = 8.dp,
                                iconSize = 18.dp
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = header.title,
                                color = primaryInk,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (header.subtitle.isNotBlank()) {
                                Text(
                                    text = header.subtitle,
                                    color = secondaryInk,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (header.infoRows.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f))
                                    .clickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        showInfo = !showInfo
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Info,
                                    contentDescription = "Info",
                                    tint = primaryInk.copy(alpha = 0.88f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                    if (showInfo && header.infoRows.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.06f))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            header.infoRows.forEach { (k, v) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(k, color = secondaryInk, fontSize = 11.5.sp)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        v,
                                        color = primaryInk,
                                        fontSize = 11.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = hairline, modifier = Modifier.padding(top = 4.dp))
                } else if (!title.isNullOrBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = if (showCloseButton) 10.dp else 18.dp, top = 4.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = title,
                            color = secondaryInk,
                            fontSize = if (showCloseButton) 11.5.sp else 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = if (showCloseButton) 0.8.sp else 0.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (showCloseButton) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .clickable(onClick = ::dismissWithSpring),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close",
                                    tint = secondaryInk,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = hairline)
                }

                if (quickActions.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        quickActions.forEach { action ->
                            val qTint = when {
                                action.destructive -> destructiveTint
                                action.selected -> accentTint
                                else -> primaryInk
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (action.selected) accentTint.copy(alpha = if (isDark) 0.22f else 0.14f)
                                        else if (isDark) Color.White.copy(alpha = 0.08f)
                                        else Color.Black.copy(alpha = 0.05f)
                                    )
                                    .exhaleSpecularRim(
                                        RoundedCornerShape(14.dp),
                                        strength = if (isDark) 0.22f else 0.14f,
                                        width = 0.55.dp
                                    )
                                    .clickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onDismiss()
                                        action.onClick()
                                    }
                                    .padding(vertical = 9.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (action.icon != null) {
                                    Icon(
                                        imageVector = action.icon,
                                        contentDescription = action.label,
                                        tint = qTint,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                Text(
                                    text = action.label,
                                    color = qTint,
                                    fontSize = 11.sp,
                                    fontWeight = if (action.selected) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = hairline)
                }

                if (customContent != null) {
                    Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) {
                        customContent()
                    }
                    HorizontalDivider(color = hairline)
                }

                items.forEachIndexed { index, item ->
                    if (item.dividerBefore && index > 0) {
                        HorizontalDivider(
                            color = hairline,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }
                    val tint = when {
                        item.destructive -> destructiveTint
                        item.selected -> accentTint
                        else -> primaryInk
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp)
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onDismiss()
                                item.onClick()
                            }
                            .padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(13.dp)
                    ) {
                        if (item.icon != null && !rightAlignedIcons) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                tint = tint.copy(alpha = if (item.destructive || item.selected) 1f else 0.90f),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Text(
                            text = item.label,
                            color = tint,
                            fontSize = 14.5.sp,
                            fontWeight = if (rightAlignedIcons || item.selected) FontWeight.Medium else FontWeight.Normal,
                            letterSpacing = (-0.2).sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (item.selected && !rightAlignedIcons) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = tint,
                                modifier = Modifier.size(17.dp)
                            )
                        } else if (item.icon != null && rightAlignedIcons) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                tint = tint.copy(alpha = if (item.destructive || item.selected) 1f else 0.80f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
            }
        }
    }

    if (backdrop != null) {
        MenuHostContent(onBack = onDismiss)
    } else {
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            val window = (LocalView.current.parent as? DialogWindowProvider)?.window
            DisposableEffect(window, blur, isDark) {
                window?.setDimAmount(0f)
                if (Build.VERSION.SDK_INT >= 31 && window != null && blur > 0) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    window.attributes = window.attributes.apply {
                        blurBehindRadius = (blur * context.resources.displayMetrics.density).toInt()
                    }
                }
                onDispose {
                    if (blur > 0) window?.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                }
            }
            MenuHostContent(onBack = onDismiss)
        }
    }
}
