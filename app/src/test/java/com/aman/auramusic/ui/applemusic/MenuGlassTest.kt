package com.aman.auramusic.ui.applemusic

import androidx.compose.ui.graphics.Color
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
    @Test fun menuFilmDistinguishesPresetsAndRespectsContrast() {
        val neutralDark = Color(0xFF17171C)
        val neutralLight = Color(0xFFF2F2F7)

        val clearDark = computeMenuGlassFilm(AuraGlassConfig.Clear, neutralDark, dark = true, overPlayer = false, increasedContrast = false, isGlassActive = true)
        val tintedDark = computeMenuGlassFilm(AuraGlassConfig.Tinted, neutralDark, dark = true, overPlayer = false, increasedContrast = false, isGlassActive = true)
        val contrastDark = computeMenuGlassFilm(AuraGlassConfig.Clear, neutralDark, dark = true, overPlayer = false, increasedContrast = true, isGlassActive = true)
        val clearLight = computeMenuGlassFilm(AuraGlassConfig.Clear, neutralLight, dark = false, overPlayer = false, increasedContrast = false, isGlassActive = true)
        val tintedLight = computeMenuGlassFilm(AuraGlassConfig.Tinted, neutralLight, dark = false, overPlayer = false, increasedContrast = false, isGlassActive = true)
        val overPlayerClear = computeMenuGlassFilm(AuraGlassConfig.Clear, neutralDark, dark = true, overPlayer = true, increasedContrast = false, isGlassActive = true)

        assertFalse(clearDark.isOpaque)
        assertEquals(neutralDark, tintedDark.pigment)
        assertEquals(neutralLight, tintedLight.pigment)
        assertTrue(tintedDark.liveTopAlpha > clearDark.liveTopAlpha + 0.18f)
        assertTrue(tintedLight.liveTopAlpha > clearLight.liveTopAlpha + 0.18f)
        assertTrue(contrastDark.liveTopAlpha > clearDark.liveTopAlpha + 0.08f)
        assertTrue(contrastDark.fallbackTopAlpha > clearDark.fallbackTopAlpha)
        assertTrue(tintedLight.fallbackTopAlpha > clearLight.fallbackTopAlpha)
        assertTrue(overPlayerClear.liveTopAlpha > clearDark.liveTopAlpha)
    }
    @Test fun menuFilmIsOpaqueWhenDisabledOrOpaquePreset() {
        val neutral = Color(0xFF17171C)
        val disabled = computeMenuGlassFilm(AuraGlassConfig.Clear, neutral, dark = true, overPlayer = false, increasedContrast = false, isGlassActive = false)
        val opaque = computeMenuGlassFilm(AuraGlassConfig.OpaqueFallback, neutral, dark = true, overPlayer = false, increasedContrast = true, isGlassActive = true)

        assertTrue(disabled.isOpaque)
        assertEquals(1f, disabled.liveTopAlpha, .001f)
        assertEquals(neutral, disabled.pigment)
        assertTrue(opaque.isOpaque)
        assertEquals(1f, opaque.fallbackTopAlpha, .001f)
        assertEquals(neutral, opaque.pigment)
    }
    @Test fun chromaticTintBlendsGentlyIntoMenuNeutral() {
        val neutral = Color(0xFF17171C)
        val pink = Color(250, 35, 59)
        val film = computeMenuGlassFilm(AuraGlassConfig.Clear.copy(customTint = pink), neutral, dark = true, overPlayer = false, increasedContrast = false, isGlassActive = true)
        assertTrue(film.pigment.red > neutral.red)
        assertTrue(film.pigment.red < pink.red * 0.5f)
    }
}
