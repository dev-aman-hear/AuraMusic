package com.aman.auramusic.ui.theme.auratokens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Preview(
    name = "Aura Music - 3 Themes Side by Side",
    showBackground = true,
    backgroundColor = 0xFF0A0A0D,
    widthDp = 1140,
    heightDp = 760
)
@Composable
fun AuraThemePresetsSideBySidePreview() {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0A0D))
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        AuraThemePreset.entries.forEach { preset ->
            ThemePreviewColumn(
                preset = preset,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }
    }
}

@Composable
private fun ThemePreviewColumn(
    preset: AuraThemePreset,
    modifier: Modifier = Modifier
) {
    // Provides the exact preset tokens directly so all presets render simultaneously
    val tokens = com.aman.auramusic.ui.theme.engine.ThemePaletteFactory.tokensFor(preset, true).componentTokens()

    CompositionLocalProvider(LocalAuraThemeTokens provides tokens) {
        Column(
            modifier = modifier
                .clip(RoundedCornerShape(24.dp))
                .background(tokens.background)
                .border(
                    width = tokens.cardBorderWidth,
                    color = tokens.cardBorder,
                    shape = RoundedCornerShape(24.dp)
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Header
            Column {
                Text(
                    text = preset.name.replace("_", " "),
                    color = tokens.primaryText,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (tokens.isGlassEnabled) {
                        "Glass Blur: ${tokens.backdropBlurRadius} | Artwork Glow: ON"
                    } else {
                        "Flat Surface | Blur: 0.dp"
                    },
                    color = tokens.secondaryText,
                    fontSize = 12.sp
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Sample Album Card
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(tokens.cardCornerRadius))
                        .background(tokens.elevatedSurface)
                        .border(
                            width = tokens.cardBorderWidth,
                            color = tokens.cardBorder,
                            shape = RoundedCornerShape(tokens.cardCornerRadius)
                        )
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(tokens.thumbnailCornerRadius))
                            .background(tokens.primaryAccent.copy(alpha = 0.25f))
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Midnight Drive",
                            color = tokens.primaryText,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Aura Artist",
                            color = tokens.secondaryText,
                            fontSize = 13.sp
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(tokens.primaryAccent)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Sample Progress Bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(tokens.hoverSurface)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.62f)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(tokens.progressBarAccent)
                    )
                }
            }

            // Bottom Mini Player + Nav Preview
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Mini Player
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(tokens.cardCornerRadius))
                        .background(tokens.elevatedSurface)
                        .border(
                            width = tokens.cardBorderWidth,
                            color = tokens.cardBorder,
                            shape = RoundedCornerShape(tokens.cardCornerRadius)
                        )
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Now Playing",
                            color = tokens.primaryText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Mini Player Surface",
                            color = tokens.secondaryText,
                            fontSize = 11.sp
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(tokens.primaryAccent)
                    )
                }

                // Bottom Navigation Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(if (tokens.isGlassEnabled) 28.dp else 0.dp))
                        .background(tokens.elevatedSurface)
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Text("Home", color = tokens.activeTabAccent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text("Search", color = tokens.secondaryText, fontSize = 12.sp)
                    Text("Library", color = tokens.secondaryText, fontSize = 12.sp)
                }
            }
        }
    }
}