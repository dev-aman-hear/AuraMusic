package com.aman.auramusic.ui.theme.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeEngineTest {

    @Test
    fun allPresetsProduceDistinctDarkAndLightTokens() {
        for (preset in ThemePreset.entries) {
            val dark = ThemePaletteFactory.tokensFor(preset, isDark = true)
            val light = ThemePaletteFactory.tokensFor(preset, isDark = false)

            assertTrue(dark.isDark)
            assertFalse(light.isDark)
            assertNotEquals(dark.background, light.background)
            assertNotEquals(dark.primaryText, dark.background)
            assertNotEquals(light.primaryText, light.background)
        }
    }

    @Test
    fun iosPlayerStyleToggleOnlyEnabledForAuraAndAppleMusic() {
        assertTrue(ThemePaletteFactory.tokensFor(ThemePreset.AURA_DEFAULT, true).supportsIosPlayerStyleToggle)
        assertTrue(ThemePaletteFactory.tokensFor(ThemePreset.APPLE_MUSIC, true).supportsIosPlayerStyleToggle)
        assertFalse(ThemePaletteFactory.tokensFor(ThemePreset.YOUTUBE_MUSIC, true).supportsIosPlayerStyleToggle)
        assertFalse(ThemePaletteFactory.tokensFor(ThemePreset.SPOTIFY, true).supportsIosPlayerStyleToggle)
    }

    @Test
    fun presetKeyRoundTripsCleanly() {
        for (preset in ThemePreset.entries) {
            assertEquals(preset, ThemePreset.fromKey(preset.name))
            assertEquals(preset, ThemePreset.fromKey(preset.legacySkin.name))
            assertEquals(preset, ThemePreset.fromLegacySkin(preset.legacySkin))
            assertTrue(preset.description.isNotBlank())
        }
    }

    @Test
    fun navBarStyleResolvesLiquidCapsuleCorrectly() {
        val appleTokens = ThemePaletteFactory.tokensFor(ThemePreset.APPLE_MUSIC, isDark = true)
        val spotifyTokens = ThemePaletteFactory.tokensFor(ThemePreset.SPOTIFY, isDark = true)
        val ytmTokens = ThemePaletteFactory.tokensFor(ThemePreset.YOUTUBE_MUSIC, isDark = true)

        // LIQUID_CAPSULE enables Liquid Capsule chrome on every theme including Spotify and YouTube Music
        assertTrue(resolveUsesLiquidCapsule(NavBarStyle.LIQUID_CAPSULE, appleTokens))
        assertTrue(resolveUsesLiquidCapsule(NavBarStyle.LIQUID_CAPSULE, spotifyTokens))
        assertTrue(resolveUsesLiquidCapsule(NavBarStyle.LIQUID_CAPSULE, ytmTokens))

        // DOCKED_CLASSIC disables Liquid Capsule across every theme
        assertFalse(resolveUsesLiquidCapsule(NavBarStyle.DOCKED_CLASSIC, appleTokens))
        assertFalse(resolveUsesLiquidCapsule(NavBarStyle.DOCKED_CLASSIC, spotifyTokens))
        assertEquals(NavBarStyle.LIQUID_CAPSULE, NavBarStyle.fromKey("match_theme"))
    }

    @Test
    fun navBarStyleRoundTripsAndDefaultsToLiquidCapsule() {
        for (style in NavBarStyle.entries) {
            assertEquals(style, NavBarStyle.fromKey(style.key))
            assertEquals(style, NavBarStyle.fromKey(style.name))
        }
        assertEquals(NavBarStyle.LIQUID_CAPSULE, NavBarStyle.fromKey(null))
        assertEquals(NavBarStyle.LIQUID_CAPSULE, NavBarStyle.fromKey("unknown_style"))
    }
}
