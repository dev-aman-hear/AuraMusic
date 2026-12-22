package com.aman.auramusic.ui.theme.auratokens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.width
import com.aman.auramusic.ui.theme.engine.ThemePaletteFactory
import com.aman.auramusic.ui.theme.engine.ThemeProvider

@Composable
fun AuraThemeSelectorRow(
    activePreset: AuraThemePreset,
    onSelectPreset: (AuraThemePreset) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = AuraTheme.tokens

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(tokens.cardShape)
            .background(tokens.elevatedSurface)
            .then(
                if (tokens.cardBorderWidth > 0.dp) {
                    Modifier.border(tokens.cardBorderWidth, tokens.cardBorder, tokens.cardShape)
                } else Modifier
            )
            .padding(horizontal = tokens.horizontalGutter, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "App Theme",
                color = tokens.primaryText,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = activePreset.title,
                color = tokens.activeTabAccent,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AuraThemePreset.entries.forEach { preset ->
                val isSelected = preset == activePreset
                val presetTokens = ThemePaletteFactory.tokensFor(preset, ThemeProvider.tokens.isDark).componentTokens()

                Column(
                    modifier = Modifier
                        .width(148.dp)
                        .clip(presetTokens.cardShape)
                        .background(presetTokens.elevatedSurface)
                        .border(
                            width = if (isSelected) 1.5.dp else 0.75.dp,
                            color = if (isSelected) presetTokens.activeTabAccent else tokens.divider,
                            shape = presetTokens.cardShape
                        )
                        .clickable { onSelectPreset(preset) }
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(presetTokens.activeTabAccent)
                        )
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Selected",
                                tint = presetTokens.activeTabAccent,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }

                    Text(
                        text = preset.title,
                        color = presetTokens.primaryText,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Text(
                        text = preset.tagline,
                        color = presetTokens.secondaryText,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(0.dp))
    }
}
