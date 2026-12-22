package com.aman.auramusic.ui.theme

import com.aman.auramusic.ui.theme.auratokens.componentTokens
import com.aman.auramusic.ui.theme.engine.ThemePaletteFactory
import com.aman.auramusic.ui.theme.engine.ThemePreset
import org.junit.Assert.assertEquals
import org.junit.Test

class ThemeSwitchingTest {
    @Test fun currentAndLegacyKeysRestoreTheSameTheme() {
        for (preset in ThemePreset.entries) {
            assertEquals(preset, ThemePreset.fromKey(preset.name))
            assertEquals(preset, ThemePreset.fromKey(preset.legacySkin.key))
            assertEquals(preset, ThemePreset.fromLegacySkin(preset.legacySkin))
        }
        assertEquals(ThemePreset.AURA_DEFAULT, ThemePreset.fromKey(null))
        assertEquals(ThemePreset.AURA_DEFAULT, ThemePreset.fromKey("unknown"))
    }

    @Test fun componentsFollowEveryPaletteInBothAppearances() {
        for (dark in listOf(true, false)) {
            for (preset in ThemePreset.entries) {
                val palette = ThemePaletteFactory.tokensFor(preset, dark)
                val components = palette.componentTokens()
                assertEquals(preset, components.preset)
                assertEquals(palette.primaryText, components.primaryText)
                assertEquals(palette.background, components.background)
                assertEquals(palette.progressActive, components.progressBarAccent)
                assertEquals(palette.activeNavigation, components.activeTabAccent)
            }
        }
    }
}
