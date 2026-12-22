package com.aman.auramusic.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aman.auramusic.ui.theme.AuraMotion
import com.aman.auramusic.ui.theme.auratokens.AuraTheme

/**
 * Skin-aware filter pill driven strictly by [AuraTheme.tokens].
 */
@Composable
fun AuraFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = AuraTheme.tokens
    val bg by animateColorAsState(
        targetValue = if (selected) tokens.activeTabAccent else tokens.elevatedSurface,
        animationSpec = tween(AuraMotion.Durations.Short),
        label = "aura-filter-pill-bg"
    )
    val content by animateColorAsState(
        targetValue = if (selected) tokens.primaryControlContent else tokens.primaryText,
        animationSpec = tween(AuraMotion.Durations.Short),
        label = "aura-filter-pill-fg"
    )
    val borderColor = if (selected) Color.Transparent else tokens.cardBorder

    Box(
        modifier = modifier
            .heightIn(min = 32.dp)
            .clip(tokens.capsuleShape)
            .background(bg)
            .then(
                if (tokens.cardBorderWidth > 0.dp && !selected) {
                    Modifier.border(tokens.cardBorderWidth, borderColor, tokens.capsuleShape)
                } else Modifier
            )
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = content,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
