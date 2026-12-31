package com.aman.auramusic.ui.applemusic

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aman.auramusic.online.lyrics.model.activeLyricIndex
import com.aman.auramusic.online.lyrics.model.SongLyrics
import com.aman.auramusic.ui.theme.LocalAuraGlassConfig
import com.aman.auramusic.ui.theme.auraMusicDockGlass
import com.aman.auramusic.ui.theme.rememberAuraMusicDockGlassStyle
import com.aman.auramusic.ui.theme.engine.LocalAuraGlassStyle
import com.aman.auramusic.ui.theme.engine.LocalGlassBackdrop
import com.aman.auramusic.ui.theme.engine.ThemeProvider

/**
 * Compact live lyric pill rendered directly above the mini-player.
 * Controlled by PlayerStudio keys:
 * - `lyricStrip.enabled` (default false)
 * - `lyricStrip.hideWhenEmpty` (default true)
 * - `lyricStrip.showNextLine` (default false)
 * - `lyricStrip.glass` (default true)
 */
@Composable
internal fun LiveLyricStrip(
    lyrics: SongLyrics?,
    positionMs: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    sampleBackdrop: Boolean = true,
    isDockCollapsed: Boolean = false,
    offsetMs: Long = 0L
) {
    val studio = LocalPlayerStudio.current
    if (!studio.flag("lyricStrip.enabled", false)) return
    if (isDockCollapsed && !studio.flag("lyricStrip.showWhenCollapsed", false)) return
    val hideWhenEmpty = studio.flag("lyricStrip.hideWhenEmpty", true)
    val showNextLine = studio.flag("lyricStrip.showNextLine", false)
    val useGlass = studio.flag("lyricStrip.glass", true)

    val syncedLines = remember(lyrics) {
        lyrics?.lines.orEmpty().filter { it.lineText.isNotBlank() && it.startMs >= 0L }
    }
    if (syncedLines.isEmpty()) {
        if (hideWhenEmpty) return
    }

    val activeIndex = syncedLines.activeLyricIndex(
        com.aman.auramusic.online.player.LyricsOffsets.effectivePositionMs(positionMs + 120L, offsetMs)
    )
    val activeLine = if (activeIndex in syncedLines.indices) syncedLines[activeIndex] else null
    val currentText = activeLine?.lineText ?: "No synced lyrics"
    val nextText = if (showNextLine && activeIndex >= 0 && activeIndex + 1 < syncedLines.size) {
        syncedLines[activeIndex + 1].lineText
    } else null

    val tokens = ThemeProvider.tokens
    val glassConfig = LocalAuraGlassConfig.current
    val backdrop = if (sampleBackdrop) LocalGlassBackdrop.current else null
    val isDark = tokens.background.luminance() < 0.5f
    val isChromaticTint = (maxOf(glassConfig.customTint.red, glassConfig.customTint.green, glassConfig.customTint.blue) -
        minOf(glassConfig.customTint.red, glassConfig.customTint.green, glassConfig.customTint.blue)) > 0.08f
    val brightGlass = useGlass && isChromaticTint && glassConfig.customTint.luminance() > 0.72f && glassConfig.opacity >= 0.34f
    val shape = RoundedCornerShape(18.dp)
    val primaryColor = if (brightGlass) Color(0xFF111114) else if (isDark) Color.White else Color(0xFF111114)
    val secondaryColor = if (brightGlass) Color(0xFF45454E) else if (isDark) Color.White.copy(alpha = 0.60f) else Color(0xFF55555E)

    val stripGlassStyle = rememberAuraMusicDockGlassStyle(
        config = glassConfig,
        transparentMode = studio.get("g.style") == 2,
        refractEnabled = studio.get("g.style") == 0 && studio.flag("g.refraction", true),
        enabled = useGlass
    )
    val containerModifier = modifier
        .padding(horizontal = 16.dp, vertical = 4.dp)
        .fillMaxWidth()
        .then(
            if (useGlass) {
                Modifier.auraMusicDockGlass(
                    shape = shape,
                    backdrop = backdrop,
                    isDark = isDark,
                    config = glassConfig,
                    shadowElevation = 0.dp,
                    transparentMode = studio.get("g.style") == 2,
                    enabled = true
                )
            } else {
                Modifier.clip(shape)
            }
        )
        .clickable(onClick = onClick)
        .padding(horizontal = 14.dp, vertical = if (nextText != null) 8.dp else 9.dp)

    androidx.compose.runtime.CompositionLocalProvider(LocalAuraGlassStyle provides stripGlassStyle) {
    Row(
        modifier = containerModifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Lyrics,
            contentDescription = "Open lyrics",
            tint = tokens.accent,
            modifier = Modifier.size(16.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            if (activeLine != null && activeLine.words.isNotEmpty()) {
                val wordText = buildWordSweepText(
                    activeLine,
                    com.aman.auramusic.online.player.LyricsOffsets.effectivePositionMs(positionMs, offsetMs),
                    primaryColor,
                    secondaryColor
                )
                Text(
                    text = wordText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                AnimatedContent(
                    targetState = currentText,
                    transitionSpec = {
                        (slideInVertically(tween(220)) { it / 2 } + fadeIn(tween(200))) togetherWith
                            (slideOutVertically(tween(180)) { -it / 2 } + fadeOut(tween(160)))
                    },
                    label = "live-lyric-line"
                ) { line ->
                    Text(
                        text = line,
                        color = primaryColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (!nextText.isNullOrBlank()) {
                Text(
                    text = nextText,
                    color = secondaryColor,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
    }
}

internal fun buildWordSweepText(
    line: com.aman.auramusic.online.lyrics.model.LyricsLine,
    positionMs: Long,
    activeColor: Color,
    dimColor: Color
): androidx.compose.ui.text.AnnotatedString = androidx.compose.ui.text.buildAnnotatedString {
    line.words.forEachIndexed { i, word ->
        if (i > 0) append(" ")
        val progress = when {
            positionMs >= word.endMs -> 1f
            positionMs <= word.startMs -> 0f
            word.endMs > word.startMs -> ((positionMs - word.startMs).toFloat() / (word.endMs - word.startMs)).coerceIn(0f, 1f)
            else -> 1f
        }
        val tint = androidx.compose.ui.graphics.lerp(dimColor, activeColor, progress)
        pushStyle(androidx.compose.ui.text.SpanStyle(color = tint))
        append(word.text)
        pop()
    }
}
