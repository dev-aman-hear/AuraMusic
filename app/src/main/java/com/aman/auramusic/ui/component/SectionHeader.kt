package com.aman.auramusic.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Compatibility wrapper: all app feeds now share AuraFeedSectionHeader styling. */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    eyebrow: String? = null,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    AuraFeedSectionHeader(
        title = title,
        modifier = modifier,
        eyebrow = eyebrow,
        actionText = actionText,
        onActionClick = onActionClick
    )
}
