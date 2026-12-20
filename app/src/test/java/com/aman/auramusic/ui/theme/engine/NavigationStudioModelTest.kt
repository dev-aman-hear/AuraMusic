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
                        surfaceTone = NavSurfaceTone.Amoled,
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
        assertEquals(NavSurfaceTone.Amoled, tuning.surfaceTone)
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
}
