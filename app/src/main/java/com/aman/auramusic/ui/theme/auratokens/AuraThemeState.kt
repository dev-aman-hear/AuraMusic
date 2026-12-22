package com.aman.auramusic.ui.theme.auratokens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import com.aman.auramusic.ui.theme.engine.ThemeTokens

val LocalAuraThemeTokens = staticCompositionLocalOf { AuraThemePresets.AppleMusic }

object AuraTheme {
    val tokens: AuraThemeTokens
        @Composable
        @ReadOnlyComposable
        get() = LocalAuraThemeTokens.current
}

// Keep component geometry in the preset and resolve colors from the active appearance.
fun ThemeTokens.componentTokens(): AuraThemeTokens =
    AuraThemePresets.tokensFor(preset).copy(
        background = background,
        surface = surface,
        elevatedSurface = elevatedSurface,
        hoverSurface = cardBackground,
        cardBorder = cardBorder,
        primaryAccent = accent,
        progressBarAccent = progressActive,
        activeTabAccent = activeNavigation,
        primaryControlFill = playbackPrimaryButton,
        primaryControlContent = playbackPrimaryContent,
        primaryText = primaryText,
        secondaryText = secondaryText,
        tertiaryText = tertiaryText,
        iconTint = playbackControlTint,
        inactiveIconTint = inactiveNavigation,
        divider = divider
    )
