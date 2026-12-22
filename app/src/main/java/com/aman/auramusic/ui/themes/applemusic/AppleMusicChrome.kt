// Adapted from Levyra DeepSound, skins/apple-music-style (GPL-3.0).
package com.aman.auramusic.ui.themes.applemusic

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.aman.auramusic.ui.applemusic.AppleMusicTab
import com.aman.auramusic.ui.theme.engine.LocalGlassBackdrop
import com.aman.auramusic.ui.theme.engine.glassFrost

@Composable
internal fun AppleMusicBottomTabs(
    selected: AppleMusicTab,
    onSelect: (AppleMusicTab) -> Unit
) {
    val ordered = AppleMusicTab.entries
    val pill = CircleShape
    val glass = LocalGlassBackdrop.current
    val dark = AppleMusicDesign.background.luminance() < 0.5f
    val film = if (dark) Color(0xFF1C1C20).copy(alpha = 0.32f) else Color(0xFFFAFAFA).copy(alpha = 0.50f)
    val fallback = if (dark) Color(0xFF1C1C20).copy(alpha = 0.90f) else Color(0xFFFAFAFA).copy(alpha = 0.94f)
    val sheen = Brush.verticalGradient(
        0f to Color.White.copy(alpha = if (dark) 0.18f else 0.46f),
        0.4f to Color.Transparent,
        1f to Color.Black.copy(alpha = if (dark) 0.08f else 0.03f)
    )
    Box(
        Modifier.fillMaxWidth().navigationBarsPadding()
            .padding(start = AppleMusicDesign.gutter, end = AppleMusicDesign.gutter, bottom = 6.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Row(
            Modifier.widthIn(max = 630.dp).fillMaxWidth().height(AppleMusicDesign.navHeight)
                .shadow(20.dp, pill, ambientColor = Color.Black.copy(alpha = 0.16f), spotColor = Color.Black.copy(alpha = 0.24f))
                .clip(pill)
                .then(
                    if (glass != null) {
                        Modifier.glassFrost(
                            state = glass,
                            blurRadius = 8.dp,
                            refractionShape = pill,
                            followsLook = true,
                            onDrawFrosted = { drawRect(film); drawRect(sheen) },
                            onDrawFallback = { drawRect(fallback); drawRect(sheen) }
                        )
                    } else {
                        Modifier.background(fallback)
                    }
                )
                .exhaleSpecularRim(pill, strength = if (dark) 0.60f else 0.48f, width = 0.85.dp)
                .selectableGroup()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ordered.forEach { entry ->
                val active = entry == selected
                val tint = if (active) AppleMusicDesign.accent else AppleMusicDesign.label
                Column(
                    Modifier.weight(1f).fillMaxHeight().clip(pill)
                        .selectable(active, role = Role.Tab, onClick = { onSelect(entry) }),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
                ) {
                    Icon(if (entry == AppleMusicTab.NEW) Icons.Rounded.GridView else entry.icon, null, tint = tint, modifier = Modifier.size(AppleMusicDesign.navIcon - 2.dp))
                    Spacer(Modifier.height(1.dp))
                    Text(
                        if (entry == AppleMusicTab.NEW) "Explore" else entry.label, maxLines = 1,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = tint, fontSize = 11.sp, lineHeight = 13.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                        )
                    )
                }
            }
        }
    }
}
