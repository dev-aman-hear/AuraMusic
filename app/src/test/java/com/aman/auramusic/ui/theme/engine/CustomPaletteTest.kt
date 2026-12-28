package com.aman.auramusic.ui.theme.engine

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomPaletteTest {
    private val duo = CustomPalette(0xFF280B7A.toInt(), 0xFFFFD42B.toInt())

    @Test
    fun libraryRoundTripsAndResetIsPerSkin() {
        val aura = ThemePreset.AURA_DEFAULT
        val apple = ThemePreset.APPLE_MUSIC
        val saved = PaletteLibrary().save(aura, "  Dusk 🌙  ", duo).select(apple, "Dusk 🌙")
        assertEquals(saved, PaletteLibrary.decode(saved.encode()))
        assertEquals(saved, saved.save(aura, "dusk 🌙", duo.copy(accent = 0)))
        assertEquals(saved, saved.select(aura, "missing"))
        val reset = saved.select(apple, null)
        assertEquals(mapOf(aura to "Dusk 🌙"), reset.selections)
        assertEquals(saved.colors, reset.colors)
        assertEquals(PaletteLibrary(), saved.delete("Dusk 🌙"))
    }

    @Test
    fun invalidDataFallsBackToDefaults() {
        assertEquals(PaletteLibrary(), PaletteLibrary.decode("not JSON"))
        assertEquals(PaletteLibrary(), PaletteLibrary.decode("""{"colors":{"x":{}},"active":{"SPOTIFY":"x"}}"""))
    }

    @Test
    fun paletteMaintainsContrastAndSkinIdentityInBothModes() {
        for (skin in ThemePreset.entries) for (dark in listOf(true, false)) {
            val base = ThemePaletteFactory.tokensFor(skin, dark)
            assertSame(base, base.withPalette(null))
            for (palette in listOf(duo, CustomPalette(0, -1), CustomPalette(-1, 0))) {
                val tokens = base.withPalette(palette)
                assertEquals(skin, tokens.preset)
                assertEquals(base.background, tokens.background)
                assertEquals(base.usesDockedChrome, tokens.usesDockedChrome)
                assertEquals(base.supportsIosPlayerStyleToggle, tokens.supportsIosPlayerStyleToggle)
                for (surface in listOf(base.background, base.surface, base.elevatedSurface, base.cardBackground)) {
                    assertContrast(tokens.accent, surface)
                    assertContrast(tokens.accentSecondary, surface)
                }
                assertContrast(tokens.onAccent, tokens.accent)
                assertContrast(tokens.playbackPrimaryContent, tokens.playbackPrimaryButton)
                assertContrast(tokens.chipSelectedText, tokens.chipSelectedBackground)
                assertContrast(tokens.accentSecondary.contrastingInk(), tokens.accentSecondary)
            }
        }
    }

    private fun assertContrast(a: Color, b: Color) {
        val first = a.luminance() + 0.05f
        val second = b.luminance() + 0.05f
        assertTrue("$a on $b", maxOf(first, second) / minOf(first, second) >= 4.5f)
    }
}
