package com.aman.auramusic.ui.applemusic

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.aman.auramusic.data.model.ThemeMode
import com.aman.auramusic.online.model.OnlineSong
import com.aman.auramusic.ui.theme.engine.ThemeProvider
import com.aman.auramusic.ui.theme.engine.ThemeTokens

@Composable
internal fun AppearancePreview(mode: ThemeMode, change: (ThemeMode) -> Unit, colors: ThemeTokens) {
    val view = LocalView.current
    val options = listOf(
        Triple(ThemeMode.SYSTEM, "Auto", Icons.Rounded.BrightnessAuto),
        Triple(ThemeMode.LIGHT, "Light", Icons.Rounded.LightMode),
        Triple(ThemeMode.DARK, "Dark", Icons.Rounded.DarkMode)
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.inputBackground)
            .border(1.dp, colors.cardBorder, RoundedCornerShape(14.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        options.forEach { (choice, label, icon) ->
            val isSelected = mode == choice
            val bg by animateColorAsState(
                targetValue = if (isSelected) colors.accent else Color.Transparent,
                animationSpec = tween(180),
                label = "theme_mode_bg"
            )
            val fg by animateColorAsState(
                targetValue = if (isSelected) colors.onAccent else colors.secondaryText,
                animationSpec = tween(180),
                label = "theme_mode_fg"
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(11.dp))
                    .background(bg)
                    .semantics { selected = isSelected }
                    .clickable(role = Role.RadioButton) {
                        if (!isSelected) {
                            view.performNavHaptic()
                            change(choice)
                        }
                    },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = label,
                    color = fg,
                    fontSize = 13.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
internal fun LyricSettingsPreview(size: String, blur: Boolean, colors: ThemeTokens) {
    val font = when (size.lowercase()) { "small" -> 24; "large" -> 38; else -> 34 }
    Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(colors.accent, Color(0xff32234e))),
        RoundedCornerShape(22.dp)).padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf("Lights fade", "We sing along", "Into the night").forEachIndexed { i, line ->
            Text(line, Modifier.blur(if (blur && i != 1) 1.dp else 0.dp),
                color = Color.White.copy(alpha = if (i == 1) 1f else .64f),
                fontWeight = FontWeight.ExtraBold, fontSize = font.sp, lineHeight = (font + 7).sp)
        }
    }
}

@Composable
internal fun LocalMusicPage(tab: AppleMusicTab, songs: List<OnlineSong>, currentId: String?, padding: PaddingValues,
    settings: () -> Unit, reload: () -> Unit, play: (OnlineSong, List<OnlineSong>) -> Unit) {
    LocalCollection(tab, songs, currentId, padding, settings=settings, reload=reload, play=play)
}
