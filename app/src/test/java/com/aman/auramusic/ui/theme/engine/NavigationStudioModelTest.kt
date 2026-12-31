package com.aman.auramusic.ui.theme.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationStudioModelTest {

    @Test
    fun defaultStyleIsLiquidCapsuleWithAllTabsVisible() {
        val settings = NavigationStudioSettings()
        assertEquals(AuraNavStyle.LiquidCapsule, settings.style)
        assertTrue(settings.style.floating)
        assertTrue(settings.style.separatesSearch)
        assertEquals(AuraNavDestination.defaultOrder, settings.activeTuning().visibleOrder())
    }

    @Test
    fun essentialDestinationsCannotBeHidden() {
        val base = NavTuning()
        val attempted = base
            .withVisibility(AuraNavDestination.HOME, false)
            .withVisibility(AuraNavDestination.SEARCH, false)
            .withVisibility(AuraNavDestination.NEW, false)

        assertTrue(AuraNavDestination.HOME in attempted.visibleOrder())
        assertTrue(AuraNavDestination.SEARCH in attempted.visibleOrder())
        assertFalse(AuraNavDestination.NEW in attempted.visibleOrder())
    }

    @Test
    fun reorderAndEncodeDecodeRoundTripCleanly() {
        val updated = NavigationStudioSettings()
            .withStyle(AuraNavStyle.LiquidGlass)
            .updateTuning(AuraNavStyle.LiquidGlass) { tuning ->
                tuning
                    .moved(1, 2)
                    .withVisibility(AuraNavDestination.LIBRARY, false)
                    .copy(
                        labels = NavLabelMode.Expanding,
                        indicator = NavIndicator.Floating,
                        colorSource = NavColorSource.Artwork,
                        surfaceTone = NavSurfaceTone.Dark,
                        heightDp = 70,
                        cornerDp = 34,
                        iconDp = 25,
                        haptics = false
                    )
            }

        val encoded = updated.encode()
        val decoded = NavigationStudioSettings.decode(encoded)

        assertEquals(AuraNavStyle.LiquidGlass, decoded.style)
        val tuning = decoded.activeTuning()
        assertEquals(
            listOf(AuraNavDestination.HOME, AuraNavDestination.LIBRARY, AuraNavDestination.NEW, AuraNavDestination.SEARCH),
            tuning.order
        )
        assertFalse(AuraNavDestination.LIBRARY in tuning.visibleOrder())
        assertEquals(NavLabelMode.Expanding, tuning.labels)
        assertEquals(NavColorSource.Artwork, tuning.colorSource)
        assertEquals(NavSurfaceTone.Dark, tuning.surfaceTone)
        assertEquals(70, tuning.heightDp)
        assertEquals(34, tuning.cornerDp)
        assertEquals(25, tuning.iconDp)
        assertFalse(tuning.haptics)
    }

    @Test
    fun normalizedClampsOutOfRangeValuesAndUnsupportedIndicators() {
        val bad = NavTuning(
            iconDp = 99,
            heightDp = 200,
            cornerDp = 99,
            opacity = 10,
            inactiveAlpha = 200,
            indicator = NavIndicator.Floating,
            background = NavBackground.Translucent
        ).normalized(AuraNavStyle.YtMusic)

        assertEquals(NavTuning.ICON_RANGE.last, bad.iconDp)
        assertEquals(NavigationStudioSettings.spec(AuraNavStyle.YtMusic).height.last, bad.heightDp)
        assertEquals(0, bad.cornerDp)
        assertEquals(NavTuning.OPACITY_RANGE.first, bad.opacity)
        assertEquals(NavTuning.INACTIVE_RANGE.last, bad.inactiveAlpha)
        assertEquals(NavIndicator.None, bad.indicator)
        assertEquals(NavBackground.Solid, bad.background)
    }

    @Test
    fun legacyStyleMigrationMapsCorrectly() {
        assertEquals(
            AuraNavStyle.LiquidCapsule,
            NavigationStudioSettings.fromLegacyStyle(NavBarStyle.LIQUID_CAPSULE).style
        )
        assertEquals(
            AuraNavStyle.YtMusic,
            NavigationStudioSettings.fromLegacyStyle(NavBarStyle.DOCKED_CLASSIC).style
        )
    }

    @Test
    fun studioOrderContainsOnlyUniqueThreeStylesAndRemovedIdsFallback() {
        assertEquals(
            listOf(
                AuraNavStyle.LiquidCapsule,
                AuraNavStyle.LiquidGlass,
                AuraNavStyle.YtMusic
            ),
            AuraNavStyle.studioOrder
        )
        listOf("original", "connected_dock", "floating_dock", "super_expressive", "expressive_compact", "minimal", "split_dock").forEach { removed ->
            assertEquals(AuraNavStyle.LiquidCapsule, AuraNavStyle.from(removed))
        }
    }

    @Test
    fun auraMusicGlassDefaultsAndOpticsRoundTripAndClampCleanly() {
        val auraMusic = NavigationStudioSettings().withStyle(AuraNavStyle.AuraMusicGlass)
        val defaults = auraMusic.activeTuning()
        assertTrue(auraMusic.style.floating)
        assertTrue(defaults.liftedPill)
        assertTrue(defaults.separateSearchOrb)
        assertTrue(defaults.scrollCollapse)
        assertTrue(defaults.depthEffect)
        assertEquals(9, defaults.blurDp)
        assertEquals(180, defaults.vibrancy)

        val customized = auraMusic.updateTuning(AuraNavStyle.AuraMusicGlass) {
            it.copy(
                blurDp = 16,
                vibrancy = 195,
                lensHeight = 72,
                lensAmount = 84,
                rimOpacity = 70,
                puckOpacity = 32,
                chromaticAberration = true,
                depthEffect = false,
                liftedPill = false,
                separateSearchOrb = false,
                scrollCollapse = false
            )
        }
        val roundTripped = NavigationStudioSettings.decode(customized.encode())
        assertEquals(AuraNavStyle.AuraMusicGlass, roundTripped.style)
        val t = roundTripped.activeTuning()
        assertEquals(16, t.blurDp)
        assertEquals(195, t.vibrancy)
        assertEquals(72, t.lensHeight)
        assertEquals(84, t.lensAmount)
        assertEquals(70, t.rimOpacity)
        assertEquals(32, t.puckOpacity)
        assertTrue(t.chromaticAberration)
        assertFalse(t.depthEffect)
        assertFalse(t.liftedPill)
        assertFalse(t.separateSearchOrb)
        assertFalse(t.scrollCollapse)

        val clamped = NavTuning(
            blurDp = 999,
            vibrancy = -5,
            lensHeight = 140,
            lensAmount = -10,
            rimOpacity = 250,
            puckOpacity = 1,
            separateSearchOrb = true,
            scrollCollapse = true
        ).normalized(AuraNavStyle.YtMusic)
        assertEquals(NavTuning.BLUR_RANGE.last, clamped.blurDp)
        assertEquals(0, clamped.vibrancy)
        assertEquals(100, clamped.lensHeight)
        assertEquals(0, clamped.lensAmount)
        assertEquals(100, clamped.rimOpacity)
        assertEquals(NavTuning.PUCK_OPACITY_RANGE.first, clamped.puckOpacity)
        assertFalse(clamped.separateSearchOrb)
        assertFalse(clamped.scrollCollapse)
    }

    @Test
    fun legacyJsonWithoutAuraMusicFieldsDecodesWithDefaults() {
        val legacyJson = """{"version":1,"style":"liquid_glass","tunings":{"liquid_glass":{"height":68,"corner":32}}}"""
        val decoded = NavigationStudioSettings.decode(legacyJson)
        assertEquals(AuraNavStyle.LiquidGlass, decoded.style)
        assertEquals(68, decoded.activeTuning().heightDp)
        assertEquals(12, decoded.activeTuning().blurDp)
        assertTrue(decoded.activeTuning().liftedPill)
    }
}
