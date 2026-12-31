package com.aman.auramusic.ui.theme.engine

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.aman.auramusic.data.model.ThemeMode
import com.aman.auramusic.ui.theme.AuraGlassConfig
import com.aman.auramusic.ui.theme.GlassStylePreset

/**
 * Persists selected [ThemePreset] and [ThemeMode] across app restarts,
 * activity recreation, and process death.
 */
object ThemeRepository {
    private const val PREFS_NAME = "aura_theme_engine_prefs"
    private const val LEGACY_PREFS_NAME = "aura_apple_music_ui"
    private const val KEY_PRESET = "theme_preset"
    private const val KEY_APPEARANCE_MODE = "theme_appearance_mode"
    private const val KEY_NAV_BAR_STYLE = "nav_bar_style"
    private const val KEY_NAV_STUDIO_SETTINGS = "nav_studio_settings_v1"
    private const val KEY_GLASS_LOOK = "glass_look_level"
    private const val KEY_GLASS_REFRACTION = "glass_refraction_enabled"
    private const val KEY_GLASS_PRESET = "aura_glass_preset"
    private const val KEY_GLASS_BLUR = "aura_glass_blur_dp"
    private const val KEY_GLASS_OPACITY = "aura_glass_opacity"
    private const val KEY_GLASS_SATURATION = "aura_glass_saturation"
    private const val KEY_GLASS_BORDER_ALPHA = "aura_glass_border_alpha"
    private const val KEY_GLASS_TINT = "aura_glass_tint_argb"
    private const val LEGACY_KEY_SKIN = "app_skin"

    fun loadPreset(context: Context): ThemePreset {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_PRESET, null)
        if (!saved.isNullOrBlank()) {
            return ThemePreset.fromKey(saved)
        }
        val legacy = context.getSharedPreferences(LEGACY_PREFS_NAME, Context.MODE_PRIVATE)
            .getString(LEGACY_KEY_SKIN, null)
        // Older builds could save only the compact theme selector.
        val fallback = if (legacy.isNullOrBlank()) {
            context.getSharedPreferences("aura_theme_tokens_prefs", Context.MODE_PRIVATE)
                .getString("active_theme_preset", null)
        } else legacy
        return ThemePreset.fromKey(fallback)
    }

    fun savePreset(context: Context, preset: ThemePreset) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PRESET, preset.name)
            .apply()
        context.getSharedPreferences(LEGACY_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(LEGACY_KEY_SKIN, preset.legacySkin.key)
            .apply()
    }

    fun loadThemeMode(context: Context): ThemeMode {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_APPEARANCE_MODE, ThemeMode.DARK.name)
        return runCatching { ThemeMode.valueOf(raw ?: ThemeMode.DARK.name) }
            .getOrDefault(ThemeMode.DARK)
    }

    fun saveThemeMode(context: Context, mode: ThemeMode) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_APPEARANCE_MODE, mode.name)
            .apply()
    }

    fun loadNavBarStyle(context: Context): NavBarStyle {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_NAV_BAR_STYLE, NavBarStyle.LIQUID_CAPSULE.key)
        return NavBarStyle.fromKey(raw)
    }

    fun saveNavBarStyle(context: Context, style: NavBarStyle) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_NAV_BAR_STYLE, style.key)
            .apply()
    }

    fun loadGlassLookLevel(context: Context): Int =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_GLASS_LOOK, AuraGlassLook.DEFAULT)
            .coerceIn(0, 100)

    fun saveGlassLookLevel(context: Context, level: Int) {
        val clamped = level.coerceIn(0, 100)
        AuraGlassLook.sync(clamped)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_GLASS_LOOK, clamped)
            .apply()
    }

    fun loadGlassRefraction(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_GLASS_REFRACTION, true)

    fun saveGlassRefraction(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_GLASS_REFRACTION, enabled)
            .apply()
    }

    internal fun migrateLegacyGlassPreset(config: AuraGlassConfig): AuraGlassConfig {
        val tintArgb = AuraGlassConfig.encodeTintArgb(config.customTint)
        val isLegacyClear = config.preset == GlassStylePreset.CLEAR &&
            kotlin.math.abs(config.blurRadius.value - 1f) < 0.001f &&
            kotlin.math.abs(config.opacity - 0.10f) < 0.001f &&
            kotlin.math.abs(config.saturation - 2.40f) < 0.001f &&
            kotlin.math.abs(config.borderAlpha - 0.05f) < 0.001f &&
            tintArgb == AuraGlassConfig.encodeTintArgb(Color(255, 255, 255))
        if (isLegacyClear) return AuraGlassConfig.Clear

        val isLegacyTinted = config.preset == GlassStylePreset.TINTED &&
            kotlin.math.abs(config.blurRadius.value - 28f) < 0.001f &&
            kotlin.math.abs(config.opacity - 0.38f) < 0.001f &&
            kotlin.math.abs(config.saturation - 2.10f) < 0.001f &&
            kotlin.math.abs(config.borderAlpha - 0.28f) < 0.001f &&
            tintArgb == AuraGlassConfig.encodeTintArgb(Color(250, 35, 59))
        if (isLegacyTinted) return AuraGlassConfig.Tinted

        return config.normalized()
    }

    fun loadAuraGlassConfig(context: Context): AuraGlassConfig {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val preset = GlassStylePreset.fromKey(prefs.getString(KEY_GLASS_PRESET, null))
        val fallback = AuraGlassConfig.forPreset(preset)
        return migrateLegacyGlassPreset(
            AuraGlassConfig(
                preset = preset,
                blurRadius = prefs.getFloat(KEY_GLASS_BLUR, fallback.blurRadius.value).dp,
                opacity = prefs.getFloat(KEY_GLASS_OPACITY, fallback.opacity),
                saturation = prefs.getFloat(KEY_GLASS_SATURATION, fallback.saturation),
                borderAlpha = prefs.getFloat(KEY_GLASS_BORDER_ALPHA, fallback.borderAlpha),
                customTint = if (prefs.contains(KEY_GLASS_TINT)) Color(prefs.getInt(KEY_GLASS_TINT, AuraGlassConfig.encodeTintArgb(fallback.customTint))) else fallback.customTint
            )
        )
    }

    fun saveAuraGlassConfig(context: Context, config: AuraGlassConfig) {
        val normalized = config.normalized()
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_GLASS_PRESET, normalized.preset.name)
            .putFloat(KEY_GLASS_BLUR, normalized.blurRadius.value)
            .putFloat(KEY_GLASS_OPACITY, normalized.opacity)
            .putFloat(KEY_GLASS_SATURATION, normalized.saturation)
            .putFloat(KEY_GLASS_BORDER_ALPHA, normalized.borderAlpha)
            .putInt(KEY_GLASS_TINT, AuraGlassConfig.encodeTintArgb(normalized.customTint))
            .apply()
    }

    fun loadNavStudioSettings(context: Context): NavigationStudioSettings {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_NAV_STUDIO_SETTINGS, null)
        if (!raw.isNullOrBlank()) {
            return NavigationStudioSettings.decode(raw)
        }
        return NavigationStudioSettings.fromLegacyStyle(loadNavBarStyle(context))
    }

    fun saveNavStudioSettings(context: Context, settings: NavigationStudioSettings) {
        val normalized = settings.normalized()
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_NAV_STUDIO_SETTINGS, normalized.encode())
            .putString(KEY_NAV_BAR_STYLE, normalized.toLegacyNavBarStyle().key)
            .apply()
    }
}
