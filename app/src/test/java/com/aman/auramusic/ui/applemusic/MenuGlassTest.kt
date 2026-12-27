package com.aman.auramusic.ui.applemusic

import com.aman.auramusic.ui.theme.AuraGlassConfig
import com.aman.auramusic.ui.theme.engine.AuraGlassStyle
import org.junit.Assert.*
import org.junit.Test

class MenuGlassTest {
    private fun style(config: AuraGlassConfig = AuraGlassConfig.Frosted, mode: Int = 0,
                      enabled: Boolean = true, refract: Boolean = true) =
        menuOptics(config, AuraGlassStyle(), enabled, mode, refract, 14, 18, true, true, 75)

    @Test fun liquidRespondsToSavedSettings() {
        val liquid = style()
        assertTrue(liquid.refraction && liquid.depthEffect && liquid.chromaticAberration)
        assertEquals(28f, liquid.lensAmountDp, .001f)
        assertEquals(.75f, liquid.backdropResolution!!, .001f)
        assertTrue(liquid.rimOpacity > style(AuraGlassConfig.Clear).rimOpacity)
        assertTrue(liquid.blurDp!! > style(AuraGlassConfig.Clear).blurDp!!)
    }
    @Test fun clearAndBlurKeepLegibilityWithoutLens() {
        assertFalse(style(mode = 1).refraction)
        assertFalse(style(refract = false).refraction)
        assertEquals(6f, style(mode = 2).blurDp!!, .001f)
    }
    @Test fun opaqueAndDisabledSkipOptics() {
        for (result in listOf(style(enabled = false), style(AuraGlassConfig.OpaqueFallback))) {
            assertFalse(result.refraction)
            assertEquals(0f, result.blurDp!!, .001f)
            assertEquals(0f, result.rimOpacity, .001f)
        }
    }
}
