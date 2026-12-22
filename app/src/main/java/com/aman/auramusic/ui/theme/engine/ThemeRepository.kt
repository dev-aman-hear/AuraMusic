package com.aman.auramusic.ui.theme.engine

import android.content.Context
import com.aman.auramusic.data.model.ThemeMode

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

    fun loadNavStudioSettings(context: Context): NavigationStudioSettings {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_NAV_STUDIO_SETTINGS, null)
        if (!raw.isNullOrBlank()) {
            return NavigationStudioSettings.decode(raw)
        }
        val legacy = NavigationStudioSettings.fromLegacyStyle(loadNavBarStyle(context))
        if (!prefs.contains(KEY_NAV_BAR_STYLE) && loadPreset(context) == ThemePreset.APPLE_MUSIC) {
            return legacy.withStyle(AuraNavStyle.LiquidGlass)
        }
        return legacy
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
