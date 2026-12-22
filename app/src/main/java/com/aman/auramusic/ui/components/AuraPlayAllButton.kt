package com.aman.auramusic.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aman.auramusic.ui.theme.auratokens.AuraTheme

/**
 * Skin-aware Play All pill button driven strictly by [AuraTheme.tokens].
 */
@Composable
fun AuraPlayAllButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String = "Play"
) {
    val tokens = AuraTheme.tokens
    AuraSpringIconButton(
        onClick = onClick,
        pressedScale = 0.94f,
        contentDescription = label,
        modifier = modifier
            .height(42.dp)
            .clip(tokens.buttonShape)
            .background(tokens.primaryControlFill)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = tokens.primaryControlContent,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                color = tokens.primaryControlContent,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
