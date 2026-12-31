package com.aman.auramusic.ui.theme.engine

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.aman.auramusic.ui.themes.defaultNavBindingFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeEngineTest {

    @Test
    fun allBasePresetsMeetWcagContrastInBothModes() {
        for (preset in ThemePreset.entries) {
            for (isDark in listOf(true, false)) {
                val t = ThemePaletteFactory.tokensFor(preset, isDark)
                val label = "${preset.name}/${if (isDark) "dark" else "light"}"
                for (surface in listOf(t.background, t.surface, t.elevatedSurface, t.cardBackground)) {
                    assertWcagAa("$label primaryText", t.primaryText, surface)
                    assertWcagAa("$label secondaryText", t.secondaryText, surface)
                    assertWcagAa("$label tertiaryText", t.tertiaryText, surface)
                    assertWcagAa("$label accent", t.accent, surface)
                    assertWcagAa("$label accentSecondary", t.accentSecondary, surface)
                }
                assertWcagAa("$label onAccent/accent", t.onAccent, t.accent)
                assertWcagAa("$label buttonContent/button", t.buttonContent, t.buttonBackground)
                assertWcagAa("$label playbackPrimary", t.playbackPrimaryContent, t.playbackPrimaryButton)
                assertWcagAa("$label chipSelected", t.chipSelectedText, t.chipSelectedBackground)
                val navBg = t.navBarBackground.compositeOver(t.background)
                assertWcagAa("$label activeNavigation", t.activeNavigation, navBg)
            }
        }
    }

    private fun assertWcagAa(label: String, fg: Color, bg: Color) {
        val compositedFg = if (fg.alpha < 1f) fg.compositeOver(bg) else fg
        val l1 = compositedFg.luminance() + 0.05f
        val l2 = bg.luminance() + 0.05f
        val ratio = maxOf(l1, l2) / minOf(l1, l2)
        assertTrue("$label contrast $ratio < 4.5 ($fg on $bg)", ratio >= 4.5f)
    }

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

    @Test
    fun appleMusicDefaultsToGlassDockBinding() {
        val binding = defaultNavBindingFor(ThemePreset.APPLE_MUSIC)
        assertEquals(NavBarStyle.LIQUID_CAPSULE, binding.navBarStyle)
        assertEquals(AuraNavStyle.LiquidCapsule, binding.auraNavStyle)
        assertEquals("Glass Dock", binding.auraNavStyle.title)
    }
}
