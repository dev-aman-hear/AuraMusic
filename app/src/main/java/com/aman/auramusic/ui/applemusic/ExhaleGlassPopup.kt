// Apple player popovers, adapted from Exhale AudioQualityCard and ExhaleSoundOutputPopup.
package com.aman.auramusic.ui.applemusic

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.*
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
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
import com.aman.auramusic.online.player.OnlinePlaybackManagerHolder
import com.aman.auramusic.ui.theme.ExhaleDockGlassTone
import com.aman.auramusic.ui.theme.LocalAuraGlassConfig
import com.aman.auramusic.ui.theme.engine.AuraGlassStyle
import com.aman.auramusic.ui.theme.engine.GlassBackdropState
import com.aman.auramusic.ui.theme.engine.LocalAuraGlassStyle
import com.aman.auramusic.ui.theme.engine.ThemeProvider
import com.aman.auramusic.ui.theme.engine.glassFrost
import com.aman.auramusic.ui.theme.exhaleDockGlass
import com.aman.auramusic.ui.theme.rememberExhaleDockGlassStyle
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
    val transparentMode = studio.get("g.style") == 2
    val refracts = glassAllowed && !transparentMode && studio.get("g.style") == 0 && studio.flag("g.refraction", true)
    val blur = if (glassAllowed && !transparentMode) {
        maxOf(config.blurRadius.value, if (config.blurRadius.value < 6f) defaultBlurDp else config.blurRadius.value)
            .coerceIn(6f, 30f)
    } else 0f
    val vibrancy = if (glassAllowed) {
        ((config.saturation - 0.5f) / 0.5f).coerceIn(1.2f, 2.4f)
    } else 1f
    val resolvedRes = base.backdropResolution ?: 0.85f
    val resolvedLensHeight = if (refracts) maxOf(base.lensHeightDp, lensHeightDp) else 0f
    val resolvedLensAmount = if (refracts) maxOf(base.lensAmountDp, lensAmountDp) else 0f
    val resolvedRim = if (glassAllowed) maxOf(config.borderAlpha, 0.32f).coerceIn(0f, 0.72f) else 0f
    return remember(base, config, glassAllowed, blur, vibrancy, refracts, resolvedRes, resolvedLensHeight, resolvedLensAmount, resolvedRim) {
        base.copy(
            blurDp = blur,
            vibrancy = vibrancy,
            refraction = refracts,
            lensHeightDp = resolvedLensHeight,
            lensAmountDp = resolvedLensAmount,
            rimOpacity = resolvedRim,
            backdropResolution = resolvedRes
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
    isDialog: Boolean = false,
    minTintAlpha: Float? = null
): Modifier {
    val tokens = com.aman.auramusic.ui.theme.auratokens.AuraTheme.tokens
    val config = com.aman.auramusic.ui.theme.LocalAuraGlassConfig.current
    val useGlass = tokens.isGlassEnabled && enabled && config.isTranslucent
    if (!useGlass) {
        val opaqueFill = if (tokens.isGlassEnabled && config.preset == com.aman.auramusic.ui.theme.GlassStylePreset.OPAQUE_FALLBACK) {
            config.customTint.copy(alpha = 1f)
        } else {
            tokens.elevatedSurface.copy(alpha = 1f)
        }
        return this
            .clip(shape)
            .background(opaqueFill)
    }
    val transparentMode = LocalPlayerStudio.current.get("g.style") == 2
    val effectiveBlur = if (transparentMode) 0.dp else maxOf(config.blurRadius, blurDp.coerceAtLeast(6.dp)).coerceIn(6.dp, 30.dp)
    val isChromaticTint = (maxOf(config.customTint.red, config.customTint.green, config.customTint.blue) -
        minOf(config.customTint.red, config.customTint.green, config.customTint.blue)) > 0.08f
    val baseTint = when {
        isChromaticTint -> config.customTint
        isDark -> Color(0xFF121212)
        else -> Color(0xFFFAFAFA)
    }
    val defaultFloor = if (isDark) 0.40f else 0.56f
    val resolvedFloor = minTintAlpha ?: defaultFloor
    val topAlpha = if (transparentMode) {
        0.16f
    } else {
        maxOf(config.opacity, resolvedFloor).coerceIn(if (minTintAlpha != null) 0.16f else 0.32f, 0.88f)
    }
    val bottomAlpha = if (transparentMode) 0.12f else (topAlpha - 0.04f).coerceIn(0.14f, 0.84f)
    val depthSheen = Brush.verticalGradient(
        0f to Color.White.copy(alpha = if (isDark) 0.08f else 0.22f),
        0.45f to Color.Transparent,
        1f to Color.Black.copy(alpha = if (isDark) 0.12f else 0.04f)
    )
    val frostedFilm = Brush.verticalGradient(
        0f to baseTint.copy(alpha = topAlpha),
        1f to baseTint.copy(alpha = bottomAlpha)
    )
    val fallbackFilm = if (transparentMode) frostedFilm else Brush.verticalGradient(
        0f to baseTint.copy(alpha = (topAlpha + 0.18f).coerceAtMost(0.92f)),
        1f to baseTint.copy(alpha = (bottomAlpha + 0.16f).coerceAtMost(0.88f))
    )
    val surface = if (backdrop != null && effectiveBlur > 0.dp) {
        Modifier.glassFrost(
            state = backdrop,
            blurRadius = effectiveBlur,
            refractionShape = shape,
            followsLook = false,
            allowOutsideThemePreset = true,
            onDrawFrosted = {
                drawRect(frostedFilm)
                if (!transparentMode) drawRect(depthSheen)
            },
            onDrawFallback = {
                drawRect(fallbackFilm)
                if (!transparentMode) drawRect(depthSheen)
            }
        )
    } else {
        Modifier
            .background(if (effectiveBlur <= 0.dp) frostedFilm else fallbackFilm)
            .then(if (!transparentMode) Modifier.background(depthSheen) else Modifier)
    }
    val resolvedRim = maxOf(config.borderAlpha, rimStrength).coerceIn(0.32f, 0.65f)
    val elevation = if (transparentMode) 0.dp else if (isDialog) 22.dp else 18.dp
    return this
        .then(
            if (elevation > 0.dp) {
                Modifier.shadow(
                    elevation = elevation,
                    shape = shape,
                    ambientColor = Color.Black.copy(alpha = if (isDark) 0.28f else 0.12f),
                    spotColor = Color.Black.copy(alpha = if (isDark) 0.28f else 0.16f)
                )
            } else Modifier
        )
        .clip(shape)
        .then(surface)
        .then(
            if (resolvedRim > 0.01f) {
                Modifier.exhaleSpecularRim(
                    shape = shape,
                    strength = resolvedRim,
                    width = 0.8.dp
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
    val dismissOnClick: Boolean = true,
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
    showCloseButton: Boolean = false,
    exhaleQuickStyle: Boolean = false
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
    val cornerRadius = if (exhaleQuickStyle) 40.dp else studio.get("g.round", 30).coerceIn(22, 36).dp
    val shape = RoundedCornerShape(cornerRadius)
    val touched = remember { anchor ?: ExhaleMenuAnchor.lastTouch }
    val rimStrength = if (exhaleQuickStyle) 0.42f else ((studio.get("g.highlight", 42) / 100f) * 0.95f).coerceIn(0.32f, 0.56f)
    val glassStyle = rememberExhaleOverlayGlassStyle(
        studio = studio,
        enabled = enabled,
        defaultBlurDp = if (exhaleQuickStyle) 15f else 22f,
        lensHeightDp = 14f,
        lensAmountDp = if (exhaleQuickStyle) 28f else 22f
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
                if (exhaleQuickStyle) {
                    spring(dampingRatio = 0.68f, stiffness = 300f, visibilityThreshold = 0.001f)
                } else {
                    spring(dampingRatio = 0.72f, stiffness = 340f, visibilityThreshold = 0.001f)
                }
            )
        }
        fun dismissWithSpring() {
            if (closing) return
            closing = true
            scope.launch {
                if (exhaleQuickStyle) {
                    progress.animateTo(0f, spring(dampingRatio = 0.92f, stiffness = 700f, visibilityThreshold = 0.004f))
                } else {
                    progress.animateTo(0f, tween(135, easing = FastOutLinearInEasing))
                }
                onDismiss()
            }
        }
        androidx.activity.compose.BackHandler(onBack = ::dismissWithSpring)

        var panelSize by remember { mutableStateOf(IntSize.Zero) }
        var overlayOrigin by remember { mutableStateOf(Offset.Zero) }
        var showInfo by remember { mutableStateOf(false) }
        var showAllQuickItems by remember(items) { mutableStateOf(false) }
        val displayedItems = remember(items, exhaleQuickStyle, showAllQuickItems) {
            if (exhaleQuickStyle && !showAllQuickItems && items.size > 4) {
                items.take(3) + ExhaleGlassMenuItem(
                    label = "More options",
                    icon = Icons.Rounded.MoreHoriz,
                    dismissOnClick = false,
                    onClick = { showAllQuickItems = true }
                )
            } else {
                items
            }
        }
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
            val maxPanelHeight = with(density) { (safeBottom - safeTop).toDp() }
                .coerceAtMost(if (exhaleQuickStyle) 380.dp else 480.dp)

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
                        .then(
                            if (exhaleQuickStyle) {
                                Modifier.width(IntrinsicSize.Max).widthIn(min = 216.dp, max = 264.dp)
                            } else {
                                Modifier.widthIn(min = 236.dp, max = 282.dp)
                            }
                        )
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
                        .animateContentSize(
                            animationSpec = spring(dampingRatio = 0.82f, stiffness = 360f)
                        )
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = if (exhaleQuickStyle) 12.dp else 8.dp)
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

                displayedItems.forEachIndexed { index, item ->
                    if (!exhaleQuickStyle && item.dividerBefore && index > 0) {
                        HorizontalDivider(
                            color = hairline,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }
                    val tint = when {
                        item.destructive -> destructiveTint
                        !exhaleQuickStyle && item.selected -> accentTint
                        else -> primaryInk
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = if (exhaleQuickStyle) 42.dp else 44.dp)
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (item.dismissOnClick) onDismiss()
                                item.onClick()
                            }
                            .padding(
                                start = if (exhaleQuickStyle) 28.dp else 18.dp,
                                end = if (exhaleQuickStyle) 26.dp else 18.dp,
                                top = if (exhaleQuickStyle) 6.dp else 8.dp,
                                bottom = if (exhaleQuickStyle) 6.dp else 8.dp
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(if (exhaleQuickStyle) 15.dp else 13.dp)
                    ) {
                        if (item.icon != null && (exhaleQuickStyle || !rightAlignedIcons)) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                tint = tint.copy(alpha = if (item.destructive || item.selected || exhaleQuickStyle) 1f else 0.90f),
                                modifier = Modifier.size(if (exhaleQuickStyle) 19.dp else 19.dp)
                            )
                        }
                        Text(
                            text = item.label,
                            color = tint,
                            fontSize = if (exhaleQuickStyle) 14.sp else 14.5.sp,
                            lineHeight = if (exhaleQuickStyle) 20.sp else TextUnit.Unspecified,
                            fontWeight = if (!exhaleQuickStyle && (rightAlignedIcons || item.selected)) FontWeight.Medium else FontWeight.Normal,
                            letterSpacing = if (exhaleQuickStyle) (-0.3).sp else (-0.2).sp,
                            maxLines = if (exhaleQuickStyle) 3 else 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (item.selected && (exhaleQuickStyle || !rightAlignedIcons)) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = tint,
                                modifier = Modifier.size(if (exhaleQuickStyle) 16.dp else 17.dp)
                            )
                        } else if (!exhaleQuickStyle && item.icon != null && rightAlignedIcons) {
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

private data class ExhaleOutputDeviceItem(
    val id: String,
    val deviceId: Int,
    val label: String,
    val type: Int,
    val isActive: Boolean,
    val batteryLevel: Int? = null
)

private val USB_AUDIO_REGEX = Regex("""\busb[ -]?audio\b""")

@SuppressLint("MissingPermission")
private fun readBluetoothDisplayName(context: Context, info: AudioDeviceInfo): String {
    val product = info.productName?.toString()?.trim().orEmpty()
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return product
    if (ActivityCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) !=
        PackageManager.PERMISSION_GRANTED
    ) return product
    return runCatching {
        val bonded = context.getSystemService(BluetoothManager::class.java)?.adapter?.bondedDevices
        val device = bonded?.firstOrNull { it.address == info.address }
            ?: bonded?.firstOrNull { it.name.equals(product, ignoreCase = true) }
        device?.alias?.takeIf { it.isNotBlank() } ?: product
    }.getOrDefault(product)
}

@SuppressLint("MissingPermission")
private fun readBluetoothBatteryPercent(context: Context, deviceName: String): Int? {
    if (deviceName.isBlank()) return null
    return runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ActivityCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) !=
            PackageManager.PERMISSION_GRANTED
        ) return null
        val manager = context.getSystemService(BluetoothManager::class.java) ?: return null
        val device = manager.adapter?.bondedDevices?.firstOrNull {
            it.name.equals(deviceName, ignoreCase = true)
        } ?: return null
        val method = BluetoothDevice::class.java.getMethod("getBatteryLevel")
        (method.invoke(device) as? Int)?.takeIf { it in 0..100 }
    }.getOrNull()
}

private fun isBluetoothOutputType(type: Int): Boolean = when (type) {
    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
    AudioDeviceInfo.TYPE_BLE_HEADSET,
    AudioDeviceInfo.TYPE_BLE_SPEAKER -> true
    else -> false
}

private fun isSpeakerDeviceName(name: String): Boolean {
    val lower = name.lowercase()
    return lower.contains("speaker") ||
        lower.contains("soundbar") ||
        lower.contains("homepod") ||
        lower.contains("echo") ||
        lower.contains("boombox") ||
        lower.contains("audio system") ||
        lower.contains("sound") ||
        lower.contains("audio") ||
        lower.contains("stereo") ||
        lower.contains("music") ||
        lower.contains("box") ||
        lower.contains("party") ||
        lower.contains("waves")
}

private fun outputTypeSortOrder(type: Int): Int = when (type) {
    AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> 0
    AudioDeviceInfo.TYPE_WIRED_HEADSET,
    AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> 1
    AudioDeviceInfo.TYPE_USB_DEVICE,
    AudioDeviceInfo.TYPE_USB_HEADSET,
    AudioDeviceInfo.TYPE_USB_ACCESSORY -> 2
    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
    AudioDeviceInfo.TYPE_BLE_HEADSET,
    AudioDeviceInfo.TYPE_BLE_SPEAKER -> 3
    else -> 4
}

private data class RawOutputDevice(
    val deviceId: Int,
    val label: String,
    val type: Int,
    val batteryLevel: Int?
)

@Composable
private fun rememberExhaleOutputDevices(preferredDeviceId: Int?): List<ExhaleOutputDeviceItem> {
    val context = LocalContext.current
    var rawDevices by remember { mutableStateOf<List<RawOutputDevice>>(emptyList()) }
    DisposableEffect(context) {
        val audioManager = context.getSystemService(AudioManager::class.java)
        val handler = Handler(Looper.getMainLooper())
        fun reload() {
            val found = mutableListOf<RawOutputDevice>()
            val outputs = runCatching {
                audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS).orEmpty()
            }.getOrDefault(emptyArray())
            for (info in outputs) {
                val productName = info.productName?.toString()?.trim().orEmpty()
                val label = when (info.type) {
                    AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Phone Speaker"
                    AudioDeviceInfo.TYPE_WIRED_HEADSET,
                    AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "Wired Headphones"
                    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                    AudioDeviceInfo.TYPE_BLE_HEADSET,
                    AudioDeviceInfo.TYPE_BLE_SPEAKER -> readBluetoothDisplayName(context, info).ifBlank { "Bluetooth Audio" }
                    AudioDeviceInfo.TYPE_USB_DEVICE,
                    AudioDeviceInfo.TYPE_USB_HEADSET,
                    AudioDeviceInfo.TYPE_USB_ACCESSORY -> productName.ifBlank { "USB Audio" }
                    AudioDeviceInfo.TYPE_HDMI,
                    AudioDeviceInfo.TYPE_HDMI_ARC,
                    AudioDeviceInfo.TYPE_HDMI_EARC -> productName.ifBlank { "HDMI Output" }
                    AudioDeviceInfo.TYPE_HEARING_AID -> productName.ifBlank { "Hearing Aid" }
                    else -> continue
                }
                val battery = if (isBluetoothOutputType(info.type)) {
                    readBluetoothBatteryPercent(context, productName)
                } else null
                found.add(RawOutputDevice(info.id, label, info.type, battery))
            }
            val sorted = found
                .sortedWith(compareBy<RawOutputDevice> { outputTypeSortOrder(it.type) }.thenBy { it.label })
                .distinctBy { it.label.lowercase() }
            rawDevices = if (sorted.isEmpty()) {
                listOf(RawOutputDevice(-1, "Phone Speaker", AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, null))
            } else sorted
        }
        val callback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>) = reload()
            override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>) = reload()
        }
        val btReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                reload()
                handler.postDelayed({ reload() }, 1000L)
                handler.postDelayed({ reload() }, 2500L)
            }
        }
        val deviceReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) = reload()
        }
        reload()
        audioManager?.registerAudioDeviceCallback(callback, handler)
        runCatching {
            ContextCompat.registerReceiver(
                context,
                deviceReceiver,
                IntentFilter().apply {
                    addAction(AudioManager.ACTION_HEADSET_PLUG)
                    addAction(AudioManager.ACTION_HDMI_AUDIO_PLUG)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        addAction(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
                    }
                },
                ContextCompat.RECEIVER_EXPORTED
            )
            ContextCompat.registerReceiver(
                context,
                btReceiver,
                IntentFilter().apply {
                    addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
                    addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
                },
                ContextCompat.RECEIVER_EXPORTED
            )
        }
        onDispose {
            runCatching { audioManager?.unregisterAudioDeviceCallback(callback) }
            runCatching { context.unregisterReceiver(deviceReceiver) }
            runCatching { context.unregisterReceiver(btReceiver) }
            handler.removeCallbacksAndMessages(null)
        }
    }
    return remember(rawDevices, preferredDeviceId) {
        val activeId = preferredDeviceId?.let { id -> rawDevices.firstOrNull { it.deviceId == id }?.deviceId }
            ?: rawDevices.firstOrNull { isBluetoothOutputType(it.type) }?.deviceId
            ?: rawDevices.firstOrNull {
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES || it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET
            }?.deviceId
            ?: rawDevices.firstOrNull {
                it.type == AudioDeviceInfo.TYPE_USB_HEADSET || it.type == AudioDeviceInfo.TYPE_USB_DEVICE
            }?.deviceId
            ?: rawDevices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }?.deviceId
            ?: rawDevices.firstOrNull()?.deviceId
        rawDevices.map { dev ->
            ExhaleOutputDeviceItem(
                id = "${dev.deviceId}-${dev.type}-${dev.label}",
                deviceId = dev.deviceId,
                label = dev.label,
                type = dev.type,
                isActive = dev.deviceId == activeId,
                batteryLevel = dev.batteryLevel
            )
        }
    }
}

private fun exhaleOutputIcon(label: String, type: Int): androidx.compose.ui.graphics.vector.ImageVector {
    val n = label.lowercase()
    fun has(vararg keys: String) = keys.any { it in n }
    val words = n.split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }.toSet()
    fun word(vararg keys: String) = keys.any { it in words }
    return when {
        type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> Icons.Rounded.PhoneAndroid
        USB_AUDIO_REGEX.containsMatchIn(n) -> if (has("speaker", "dock")) Icons.Rounded.Speaker else Icons.Rounded.Headphones
        has("android auto", "carplay", "vehicle") ||
            word("car", "toyota", "honda", "hyundai", "kia", "tata", "mahindra", "bmw", "audi", "mercedes", "ford") -> Icons.Rounded.DirectionsCar
        has("watch", "wear os", "pixel watch", "galaxy fit", "mi band", "smart band") -> Icons.Rounded.Watch
        has("tv", "bravia", "chromecast", "android tv", "fire tv", "mi box", "roku", "shield") -> Icons.Rounded.Tv
        has("soundbar", "sonos", "bose home", "boombox", "echo", "nest audio", "nest mini", "home mini") -> Icons.Rounded.SpeakerGroup
        has("buds", "earbud", "airpods", "pods", "ear (", "nothing ear", "cmf", "wf-", "tws", "earphone", "neckband", "bullets", "rockerz", "airdopes", "enco", "freebuds", "liberty") -> Icons.Rounded.Earbuds
        has("headphone", "headset", "wh-", "xm4", "xm5", "quietcomfort", "jabra", "soundcore", "boat", "px7") -> Icons.Rounded.Headphones
        isSpeakerDeviceName(label) -> Icons.Rounded.Speaker
        else -> when (type) {
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_BLE_HEADSET,
            AudioDeviceInfo.TYPE_BLE_SPEAKER,
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_USB_DEVICE,
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_USB_ACCESSORY -> Icons.Rounded.Headphones
            AudioDeviceInfo.TYPE_HDMI,
            AudioDeviceInfo.TYPE_HDMI_ARC,
            AudioDeviceInfo.TYPE_HDMI_EARC -> Icons.Rounded.Tv
            else -> Icons.Rounded.SpeakerGroup
        }
    }
}

@Composable
private fun Modifier.exhaleOutputCardSurface(
    shape: Shape,
    backdrop: GlassBackdropState?,
    glassEnabled: Boolean,
    glassConfig: com.aman.auramusic.ui.theme.AuraGlassConfig,
    transparentMode: Boolean,
    shadowElevation: Dp = 10.dp
): Modifier {
    val tokens = com.aman.auramusic.ui.theme.auratokens.AuraTheme.tokens
    val useGlass = tokens.isGlassEnabled && glassEnabled && glassConfig.isTranslucent
    return if (useGlass) {
        this.exhaleDockGlass(
            shape = shape,
            backdrop = backdrop,
            isDark = true,
            tone = ExhaleDockGlassTone.AUTO,
            config = glassConfig,
            shadowElevation = shadowElevation,
            transparentMode = transparentMode,
            enabled = true
        )
    } else {
        val opaqueFill = if (tokens.isGlassEnabled && glassEnabled &&
            glassConfig.preset == com.aman.auramusic.ui.theme.GlassStylePreset.OPAQUE_FALLBACK &&
            glassConfig.customTint.luminance() < 0.45f
        ) {
            glassConfig.customTint.copy(alpha = 1f)
        } else {
            Color(0xFF1C1C1E)
        }
        this
            .shadow(
                elevation = shadowElevation,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.28f),
                spotColor = Color.Black.copy(alpha = 0.34f)
            )
            .clip(shape)
            .background(opaqueFill)
            .exhaleSpecularRim(shape = shape, strength = 0.22f, width = 0.75.dp)
    }
}

@Composable
internal fun ExhaleSoundOutputPopupSheet(
    track: AppleMusicTrackUi,
    backdrop: GlassBackdropState? = null,
    onMoreOutputs: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val studio = LocalPlayerStudio.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val glassConfig = LocalAuraGlassConfig.current
    val glassEnabled = studio.flag("g.output", true)
    val transparentMode = studio.get("g.style") == 2
    val refractEnabled = studio.get("g.style") == 0 && studio.flag("g.refraction", true)
    val blur = if (glassEnabled && !transparentMode && glassConfig.isTranslucent) {
        glassConfig.blurRadius.value.roundToInt().coerceIn(0, 32)
    } else 0
    val cardShape = RoundedCornerShape(46.dp)
    val playbackManager = remember(context) { OnlinePlaybackManagerHolder.getIfCreated() }
    val preferredDeviceId by (playbackManager?.preferredDeviceIdFlow?.collectAsState()
        ?: remember { mutableStateOf<Int?>(null) })
    val devices = rememberExhaleOutputDevices(preferredDeviceId)
    val glassStyle = rememberExhaleDockGlassStyle(
        config = glassConfig,
        transparentMode = transparentMode,
        refractEnabled = refractEnabled,
        enabled = glassEnabled
    )

    @Composable
    fun SheetContent() {
        val offset = remember { Animatable(1f) }
        var travel by remember { mutableFloatStateOf(1f) }
        var closing by remember { mutableStateOf(false) }

        LaunchedEffect(Unit) {
            offset.animateTo(
                0f,
                spring(dampingRatio = 0.80f, stiffness = 360f, visibilityThreshold = 0.001f)
            )
        }

        fun dismissWithSpring(afterDismiss: (() -> Unit)? = null) {
            if (closing) return
            closing = true
            scope.launch {
                offset.animateTo(
                    1f,
                    spring(dampingRatio = 0.92f, stiffness = 620f, visibilityThreshold = 0.004f)
                )
                onDismiss()
                afterDismiss?.invoke()
            }
        }

        androidx.activity.compose.BackHandler { dismissWithSpring() }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = (0.14f * (1f - offset.value)).coerceIn(0f, 0.14f)))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { dismissWithSpring() }
                ),
            contentAlignment = Alignment.BottomCenter
        ) {
            CompositionLocalProvider(LocalAuraGlassStyle provides glassStyle) {
                Column(
                    modifier = Modifier
                        .onSizeChanged { travel = it.height.toFloat().coerceAtLeast(1f) }
                        .graphicsLayer { translationY = offset.value * travel }
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 8.dp)
                        .widthIn(max = 420.dp)
                        .fillMaxWidth()
                        .draggable(
                            state = rememberDraggableState { delta ->
                                scope.launch {
                                    offset.snapTo((offset.value + delta / travel).coerceAtLeast(0f))
                                }
                            },
                            orientation = Orientation.Vertical,
                            onDragStopped = { velocity ->
                                if (velocity > 1400f || offset.value > 0.3f) {
                                    dismissWithSpring()
                                } else {
                                    offset.animateTo(
                                        0f,
                                        spring(dampingRatio = 0.80f, stiffness = 360f, visibilityThreshold = 0.001f),
                                        velocity / travel
                                    )
                                }
                            }
                        )
                        .exhaleOutputCardSurface(
                            shape = cardShape,
                            backdrop = backdrop,
                            glassEnabled = glassEnabled,
                            glassConfig = glassConfig,
                            transparentMode = transparentMode,
                            shadowElevation = 10.dp
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                        .padding(horizontal = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .size(width = 36.dp, height = 5.dp)
                            .background(Color.White.copy(alpha = 0.36f), CircleShape)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 8.dp, end = 9.dp, top = 26.dp, bottom = 18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val artShape = RoundedCornerShape(8.dp)
                        EmptyArtworkPlaceholder(
                            modifier = Modifier
                                .size(77.dp)
                                .shadow(8.dp, artShape),
                            artworkUrl = track.artworkUrl,
                            cornerRadius = 8.dp,
                            iconSize = 28.dp
                        )
                        Column(
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .weight(1f)
                        ) {
                            Text(
                                text = track.title,
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.3).sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = track.artist,
                                color = Color.White.copy(alpha = 0.60f),
                                fontSize = 15.sp,
                                letterSpacing = (-0.3).sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.60f),
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Column(
                        modifier = Modifier
                            .heightIn(min = 120.dp, max = 330.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        devices.forEach { device ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(51.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = if (device.isActive) 0.12f else 0.06f))
                                    .clickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        if (device.deviceId >= 0) {
                                            playbackManager?.setPreferredAudioDevice(device.deviceId)
                                        } else {
                                            openAppleOutput(context) {
                                                android.widget.Toast.makeText(
                                                    context,
                                                    "Audio settings unavailable",
                                                    android.widget.Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        }
                                        dismissWithSpring()
                                    }
                                    .padding(horizontal = 18.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(modifier = Modifier.width(35.dp)) {
                                    Icon(
                                        imageVector = exhaleOutputIcon(device.label, device.type),
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                                Text(
                                    text = device.label,
                                    color = Color.White,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Medium,
                                    letterSpacing = (-0.3).sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                device.batteryLevel?.let { level ->
                                    Text(
                                        text = "$level%",
                                        color = Color.White.copy(alpha = 0.60f),
                                        fontSize = 14.sp,
                                        modifier = Modifier.padding(end = 10.dp)
                                    )
                                }
                                if (device.isActive) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                        if (devices.size > 1) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(51.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = if (preferredDeviceId == null) 0.12f else 0.06f))
                                    .clickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        playbackManager?.setPreferredAudioDevice(null)
                                        dismissWithSpring()
                                    }
                                    .padding(horizontal = 18.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(modifier = Modifier.width(35.dp)) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                                Text(
                                    text = "Automatic",
                                    color = Color.White,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Medium,
                                    letterSpacing = (-0.3).sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (preferredDeviceId == null) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = "More outputs",
                            color = Color.White.copy(alpha = 0.60f),
                            fontSize = 15.sp,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    if (onMoreOutputs != null) {
                                        dismissWithSpring(afterDismiss = onMoreOutputs)
                                    } else {
                                        openAppleOutput(context) {
                                            android.widget.Toast.makeText(
                                                context,
                                                "Audio settings unavailable",
                                                android.widget.Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                        dismissWithSpring()
                                    }
                                }
                                .padding(horizontal = 18.dp, vertical = 10.dp)
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                }
            }
        }
    }

    if (backdrop != null) {
        SheetContent()
    } else {
        Dialog(
            onDismissRequest = onDismiss,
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
                onDispose {
                    if (blur > 0) window?.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                }
            }
            SheetContent()
        }
    }
}

@Composable
internal fun ExhaleAudioDeviceMenuSheet(
    accent: Color,
    backdrop: GlassBackdropState? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val studio = LocalPlayerStudio.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val glassConfig = LocalAuraGlassConfig.current
    val glassEnabled = studio.flag("g.output", true)
    val transparentMode = studio.get("g.style") == 2
    val refractEnabled = studio.get("g.style") == 0 && studio.flag("g.refraction", true)
    val blur = if (glassEnabled && !transparentMode && glassConfig.isTranslucent) {
        glassConfig.blurRadius.value.roundToInt().coerceIn(0, 32)
    } else 0
    val glassStyle = rememberExhaleDockGlassStyle(
        config = glassConfig,
        transparentMode = transparentMode,
        refractEnabled = refractEnabled,
        enabled = glassEnabled
    )
    val playbackManager = remember(context) { OnlinePlaybackManagerHolder.getIfCreated() }
    val preferredDeviceId by (playbackManager?.preferredDeviceIdFlow?.collectAsState()
        ?: remember { mutableStateOf<Int?>(null) })
    val devices = rememberExhaleOutputDevices(preferredDeviceId)
    val activeDevice = devices.firstOrNull { it.isActive } ?: devices.firstOrNull()
    val hasMultipleOrBt = devices.size > 1 || devices.any { isBluetoothOutputType(it.type) }

    val audioManager = remember(context) { context.getSystemService(AudioManager::class.java) }
    val maxVolume = remember(audioManager) {
        (audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15).coerceAtLeast(1)
    }
    var currentVolume by remember(audioManager) {
        mutableFloatStateOf((audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0).toFloat())
    }
    var isDraggingVolume by remember { mutableStateOf(false) }
    var showDeviceList by remember { mutableStateOf(false) }

    DisposableEffect(context, audioManager) {
        val volumeReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                if (intent.action == "android.media.VOLUME_CHANGED_ACTION") {
                    val stream = intent.getIntExtra("android.media.EXTRA_VOLUME_STREAM_TYPE", -1)
                    if (stream == AudioManager.STREAM_MUSIC && !isDraggingVolume) {
                        currentVolume = (audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0).toFloat()
                    }
                }
            }
        }
        runCatching {
            ContextCompat.registerReceiver(
                context,
                volumeReceiver,
                IntentFilter("android.media.VOLUME_CHANGED_ACTION"),
                ContextCompat.RECEIVER_EXPORTED
            )
        }
        onDispose {
            runCatching { context.unregisterReceiver(volumeReceiver) }
        }
    }

    @Composable
    fun MenuContent() {
        val reveal = remember { Animatable(0f) }
        var closing by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) {
            reveal.animateTo(
                1f,
                spring(dampingRatio = 0.80f, stiffness = 400f, visibilityThreshold = 0.001f)
            )
        }
        fun dismissWithSpring() {
            if (closing) return
            closing = true
            scope.launch {
                reveal.animateTo(0f, tween(140, easing = FastOutLinearInEasing))
                onDismiss()
            }
        }
        androidx.activity.compose.BackHandler(onBack = ::dismissWithSpring)
        val p = reveal.value
        val cardShape = RoundedCornerShape(30.dp)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.24f * p.coerceIn(0f, 1f)))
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
                        .padding(horizontal = 20.dp)
                        .widthIn(max = 460.dp)
                        .fillMaxWidth()
                        .heightIn(max = 640.dp)
                        .graphicsLayer {
                            alpha = (p * 1.35f).coerceIn(0f, 1f)
                            scaleX = 0.92f + 0.08f * p
                            scaleY = scaleX
                        }
                        .exhaleOutputCardSurface(
                            shape = cardShape,
                            backdrop = backdrop,
                            glassEnabled = glassEnabled,
                            glassConfig = glassConfig,
                            transparentMode = transparentMode,
                            shadowElevation = 10.dp
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp)
                        .animateContentSize(spring(dampingRatio = 0.82f, stiffness = 360f))
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Audio devices",
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.3).sp,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "Done",
                            color = accent,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(onClick = ::dismissWithSpring)
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }

                    Spacer(Modifier.height(16.dp))

                    activeDevice?.let { device ->
                        val volumePercent = ((currentVolume / maxVolume.toFloat()) * 100f)
                            .roundToInt()
                            .coerceIn(0, 100)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.12f))
                                    .clickable {
                                        if (hasMultipleOrBt) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            showDeviceList = !showDeviceList
                                        } else {
                                            openAppleOutput(context) {
                                                android.widget.Toast.makeText(
                                                    context,
                                                    "Audio settings unavailable",
                                                    android.widget.Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        }
                                    }
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(50.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = exhaleOutputIcon(device.label, device.type),
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = device.label,
                                        color = Color.White,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.10f))
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = "Connected",
                                            color = Color.White.copy(alpha = 0.88f),
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.padding(end = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.VolumeUp,
                                        contentDescription = "Volume level",
                                        tint = Color.White.copy(alpha = 0.82f),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "$volumePercent%",
                                        color = Color.White.copy(alpha = 0.88f),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                            if (hasMultipleOrBt) {
                                val chevronRotation by animateFloatAsState(
                                    targetValue = if (showDeviceList) 180f else 0f,
                                    animationSpec = tween(260),
                                    label = "outputChevron"
                                )
                                Box(
                                    modifier = Modifier
                                        .padding(start = 10.dp)
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.14f))
                                        .clickable {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            showDeviceList = !showDeviceList
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ExpandMore,
                                        contentDescription = "Toggle devices",
                                        tint = Color.White,
                                        modifier = Modifier
                                            .size(22.dp)
                                            .graphicsLayer { rotationZ = chevronRotation }
                                    )
                                }
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = hasMultipleOrBt && showDeviceList,
                        enter = expandVertically(tween(260, easing = FastOutSlowInEasing)) + fadeIn(tween(180)),
                        exit = shrinkVertically(tween(220, easing = FastOutSlowInEasing)) + fadeOut(tween(140))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 14.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(Color.White.copy(alpha = 0.06f))
                                .padding(10.dp)
                        ) {
                            Text(
                                text = "Available outputs",
                                color = accent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                            devices.forEachIndexed { index, dev ->
                                val itemShape = when {
                                    devices.size == 1 -> RoundedCornerShape(20.dp)
                                    index == 0 -> RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
                                    index == devices.lastIndex -> RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 20.dp, bottomEnd = 20.dp)
                                    else -> RoundedCornerShape(6.dp)
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 1.dp)
                                        .clip(itemShape)
                                        .background(Color.White.copy(alpha = if (dev.isActive) 0.16f else 0.06f))
                                        .clickable {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            if (dev.deviceId >= 0) {
                                                playbackManager?.setPreferredAudioDevice(dev.deviceId)
                                            } else {
                                                openAppleOutput(context) {
                                                    android.widget.Toast.makeText(
                                                        context,
                                                        "Audio settings unavailable",
                                                        android.widget.Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            }
                                            showDeviceList = false
                                        }
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Icon(
                                        imageVector = exhaleOutputIcon(dev.label, dev.type),
                                        contentDescription = null,
                                        tint = Color.White.copy(alpha = if (dev.isActive) 1f else 0.78f),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = dev.label,
                                        color = Color.White,
                                        fontSize = 15.sp,
                                        fontWeight = if (dev.isActive) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    dev.batteryLevel?.let { level ->
                                        Text(
                                            text = "$level%",
                                            color = Color.White.copy(alpha = 0.60f),
                                            fontSize = 13.sp
                                        )
                                    }
                                    if (dev.isActive) {
                                        Icon(
                                            imageVector = Icons.Rounded.GraphicEq,
                                            contentDescription = null,
                                            tint = accent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    val animatedFraction by animateFloatAsState(
                        targetValue = (currentVolume / maxVolume.toFloat()).coerceIn(0f, 1f),
                        animationSpec = spring(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow),
                        label = "outputVolumeBar"
                    )
                    var barWidth by remember { mutableFloatStateOf(1f) }
                    fun applyVolumeAt(x: Float) {
                        val fraction = (x / barWidth.coerceAtLeast(1f)).coerceIn(0f, 1f)
                        val step = (fraction * maxVolume).roundToInt().coerceIn(0, maxVolume)
                        currentVolume = fraction * maxVolume
                        runCatching {
                            audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, step, 0)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.10f))
                            .onSizeChanged { barWidth = it.width.toFloat().coerceAtLeast(1f) }
                            .pointerInput(maxVolume) {
                                detectTapGestures { offset -> applyVolumeAt(offset.x) }
                            }
                            .pointerInput(maxVolume) {
                                detectDragGestures(
                                    onDragStart = { isDraggingVolume = true },
                                    onDragEnd = { isDraggingVolume = false },
                                    onDragCancel = { isDraggingVolume = false }
                                ) { change, _ ->
                                    change.consume()
                                    applyVolumeAt(change.position.x)
                                }
                            },
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(animatedFraction)
                                .background(accent.copy(alpha = 0.72f))
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 22.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = if (currentVolume > 0.01f) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = "Media volume",
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .background(
                                        color = if (animatedFraction > 0.95f) Color.White else Color.White.copy(alpha = 0.45f),
                                        shape = CircleShape
                                    )
                            )
                        }
                    }

                    Spacer(Modifier.height(20.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val btBattery = activeDevice?.takeIf { isBluetoothOutputType(it.type) }?.batteryLevel
                        if (btBattery != null) {
                            Box(
                                modifier = Modifier.size(52.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    progress = { (btBattery / 100f).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxSize(),
                                    color = accent,
                                    trackColor = Color.White.copy(alpha = 0.16f),
                                    strokeWidth = 4.dp
                                )
                                Text(
                                    text = "$btBattery%",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.10f))
                                    .clickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        openAppleOutput(context) {
                                            android.widget.Toast.makeText(
                                                context,
                                                "Audio settings unavailable",
                                                android.widget.Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                        dismissWithSpring()
                                    }
                                    .padding(horizontal = 16.dp, vertical = 11.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "System switcher",
                                    color = Color.White.copy(alpha = 0.90f),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(accent)
                                .clickable { dismissWithSpring() }
                                .padding(horizontal = 24.dp, vertical = 11.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Done",
                                color = Color.White,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }

    if (backdrop != null) {
        MenuContent()
    } else {
        Dialog(
            onDismissRequest = onDismiss,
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
                onDispose {
                    if (blur > 0) window?.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                }
            }
            MenuContent()
        }
    }
}
