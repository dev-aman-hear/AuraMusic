package com.aman.auramusic.ui.applemusic

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.aman.auramusic.online.model.OnlineSong
import com.aman.auramusic.ui.theme.AuraGlassConfig
import com.aman.auramusic.ui.theme.GlassStylePreset
import com.aman.auramusic.ui.theme.engine.ThemeRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiquidGlassSettingsTest {
    @Test
    fun clearAndTintedUseBalancedNeutralDefaults() {
        assertEquals(AuraGlassConfig(), AuraGlassConfig.Clear)
        assertEquals(8.dp, AuraGlassConfig.Clear.blurRadius)
        assertEquals(0.16f, AuraGlassConfig.Clear.opacity, 0.001f)
        assertEquals(1.40f, AuraGlassConfig.Clear.saturation, 0.001f)
        assertEquals(0.18f, AuraGlassConfig.Clear.borderAlpha, 0.001f)
        assertEquals(Color(255, 255, 255), AuraGlassConfig.Clear.customTint)

        assertEquals(22.dp, AuraGlassConfig.Tinted.blurRadius)
        assertEquals(0.58f, AuraGlassConfig.Tinted.opacity, 0.001f)
        assertEquals(1.15f, AuraGlassConfig.Tinted.saturation, 0.001f)
        assertEquals(0.24f, AuraGlassConfig.Tinted.borderAlpha, 0.001f)
        assertEquals(Color(255, 255, 255), AuraGlassConfig.Tinted.customTint)
    }

    @Test
    fun migratesOnlyExactLegacyClearAndTintedTuples() {
        val oldClear = AuraGlassConfig(
            preset = GlassStylePreset.CLEAR,
            blurRadius = 1.dp,
            opacity = 0.10f,
            saturation = 2.40f,
            borderAlpha = 0.05f,
            customTint = Color(255, 255, 255)
        )
        val oldTinted = AuraGlassConfig(
            preset = GlassStylePreset.TINTED,
            blurRadius = 28.dp,
            opacity = 0.38f,
            saturation = 2.10f,
            borderAlpha = 0.28f,
            customTint = Color(250, 35, 59)
        )
        val customizedOldClear = oldClear.copy(opacity = 0.14f)
        val customizedOldTinted = oldTinted.copy(customTint = Color(0, 112, 243))

        assertEquals(AuraGlassConfig.Clear, ThemeRepository.migrateLegacyGlassPreset(oldClear))
        assertEquals(AuraGlassConfig.Tinted, ThemeRepository.migrateLegacyGlassPreset(oldTinted))
        assertEquals(customizedOldClear, ThemeRepository.migrateLegacyGlassPreset(customizedOldClear))
        assertEquals(customizedOldTinted, ThemeRepository.migrateLegacyGlassPreset(customizedOldTinted))
        assertEquals(AuraGlassConfig.Frosted, ThemeRepository.migrateLegacyGlassPreset(AuraGlassConfig.Frosted))
        assertEquals(AuraGlassConfig.OpaqueFallback, ThemeRepository.migrateLegacyGlassPreset(AuraGlassConfig.OpaqueFallback))
    }

    @Test
    fun reselectingActivePresetPreservesCustomAdjustments() {
        val customized = AuraGlassConfig.Clear.copy(
            blurRadius = 14.dp,
            opacity = 0.42f,
            customTint = Color(6, 182, 212)
        )
        assertNull(resolveGlassPresetSelection(customized, GlassStylePreset.CLEAR))
    }

    @Test
    fun selectingDifferentPresetReturnsPresetConfig() {
        assertEquals(AuraGlassConfig.Tinted, resolveGlassPresetSelection(AuraGlassConfig.Clear, GlassStylePreset.TINTED))
        assertEquals(AuraGlassConfig.Frosted, resolveGlassPresetSelection(AuraGlassConfig.Tinted, GlassStylePreset.FROSTED))
        assertEquals(AuraGlassConfig.OpaqueFallback, resolveGlassPresetSelection(AuraGlassConfig.Frosted, GlassStylePreset.OPAQUE_FALLBACK))
    }

    @Test
    fun advancedStartsExpandedOnlyForSecondaryPresets() {
        assertFalse(shouldExpandAdvancedGlassInitially(AuraGlassConfig.Clear))
        assertFalse(shouldExpandAdvancedGlassInitially(AuraGlassConfig.Tinted))
        assertTrue(shouldExpandAdvancedGlassInitially(AuraGlassConfig.Frosted))
        assertTrue(shouldExpandAdvancedGlassInitially(AuraGlassConfig.OpaqueFallback))
    }

    @Test
    fun menuContrastKeyDoesNotTriggerLegacyOpticsOrLeakOutOfGlassReset() {
        assertFalse(hasGlassOpticsOverride(emptySet()))
        assertFalse(hasGlassOpticsOverride(setOf(MENU_CONTRAST_KEY)))
        assertTrue(hasGlassOpticsOverride(setOf(MENU_CONTRAST_KEY, "g.blur")))
        assertTrue(shouldResetStudioKey(MENU_CONTRAST_KEY, glass = true))
        assertFalse(shouldResetStudioKey(MENU_CONTRAST_KEY, glass = false))
    }

    @Test
    fun previewSleevesDropRemoteUrlsInLocalOnlyMode() {
        val songs = listOf(
            OnlineSong(id = "1", title = "Song A", artist = "Artist A", artworkUrl = "https://example.com/a.jpg"),
            OnlineSong(id = "2", title = "Song B", artist = "Artist B", artworkUrl = "content://media/2")
        )
        val online = buildPreviewSleeves(songs, previewArtwork = "https://example.com/p.jpg", localOnlyMode = false)
        assertEquals("https://example.com/a.jpg", online[0].artworkUrl)
        assertEquals("content://media/2", online[1].artworkUrl)
        assertNull(online[2].artworkUrl)

        val local = buildPreviewSleeves(songs, previewArtwork = "https://example.com/p.jpg", localOnlyMode = true)
        assertNull(local[0].artworkUrl)
        assertEquals("content://media/2", local[1].artworkUrl)
        assertNull(local[2].artworkUrl)
    }
}
