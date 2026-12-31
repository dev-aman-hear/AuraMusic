package com.aman.auramusic.ui.theme.engine

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import org.json.JSONException
import org.json.JSONObject

internal data class CustomPalette(val accent: Int, val secondary: Int)

internal data class PaletteLibrary(
    val colors: Map<String, CustomPalette> = emptyMap(),
    val selections: Map<ThemePreset, String> = emptyMap()
) {
    fun canSave(name: String) = name.isNotBlank() && name.length <= 32 && colors.size < 24 &&
        colors.keys.none { it.equals(name, ignoreCase = true) }

    fun save(skin: ThemePreset, name: String, palette: CustomPalette): PaletteLibrary {
        val key = name.trim()
        if (!canSave(key)) return this
        return copy(colors = colors + (key to palette)).select(skin, key)
    }

    fun select(skin: ThemePreset, name: String?): PaletteLibrary = when {
        name == null -> copy(selections = selections - skin)
        name in colors -> copy(selections = selections + (skin to name))
        else -> this
    }

    fun delete(name: String) = copy(
        colors = colors - name,
        selections = selections.filterValues { it != name }
    )

    fun encode(): String {
        val palettes = JSONObject()
        colors.forEach { (name, pair) ->
            palettes.put(name, JSONObject().put("accent", pair.accent).put("secondary", pair.secondary))
        }
        val active = JSONObject()
        selections.forEach { (skin, name) -> active.put(skin.name, name) }
        return JSONObject().put("colors", palettes).put("active", active).toString()
    }

    companion object {
        fun decode(raw: String?): PaletteLibrary {
            if (raw.isNullOrBlank()) return PaletteLibrary()
            val root = try {
                JSONObject(raw)
            } catch (_: JSONException) {
                return PaletteLibrary()
            }
            val palettes = root.optJSONObject("colors") ?: return PaletteLibrary()
            val colors = buildMap {
                for (name in palettes.keys()) {
                    if (size >= 24) break
                    if (name.isBlank() || name.length > 32) continue
                    val pair = palettes.optJSONObject(name) ?: continue
                    val accent = pair.opt("accent") as? Int ?: continue
                    val secondary = pair.opt("secondary") as? Int ?: continue
                    put(name, CustomPalette(accent, secondary))
                }
            }
            val active = root.optJSONObject("active")
            val selections = ThemePreset.entries.mapNotNull { skin ->
                val name = active?.opt(skin.name) as? String ?: return@mapNotNull null
                if (name in colors) skin to name else null
            }.toMap()
            return PaletteLibrary(colors, selections)
        }
    }
}

internal class PaletteStore(context: Context) {
    private val prefs = context.getSharedPreferences("aura_theme_engine_prefs", Context.MODE_PRIVATE)
    private val key = "custom_colors_v1"
    var library by mutableStateOf(PaletteLibrary.decode(prefs.getString(key, null)))
        private set

    fun update(value: PaletteLibrary) {
        prefs.edit().putString(key, value.encode()).apply()
        library = value
    }

    fun reload() {
        library = PaletteLibrary.decode(prefs.getString(key, null))
    }
}

internal val LocalPaletteStore = staticCompositionLocalOf<PaletteStore?> { null }

@Composable
internal fun rememberPaletteStore(): PaletteStore {
    val context = LocalContext.current.applicationContext
    return LocalPaletteStore.current ?: remember(context) { PaletteStore(context) }
}

internal fun Color.contrastingInk(): Color = if (luminance() > 0.17913f) Color.Black else Color.White

internal fun ThemeTokens.withPalette(palette: CustomPalette?): ThemeTokens {
    if (palette == null) return this
    val surfaces = listOf(background, surface, elevatedSurface, cardBackground, dialogBackground, navBarBackground)
    val limit = if (isDark) surfaces.maxOf { it.luminance() } else surfaces.minOf { it.luminance() }
    val target = if (isDark) (limit + 0.05f) * 4.5f - 0.05f else (limit + 0.05f) / 4.5f - 0.05f
    fun readable(rgb: Int): Color {
        val source = Color(rgb or 0xFF000000.toInt())
        fun passes(color: Color) = if (isDark) color.luminance() >= target else color.luminance() <= target
        if (passes(source)) return source
        val end = if (isDark) 1f else 0f
        var low = 0f
        var high = 1f
        var result = if (isDark) Color.White else Color.Black
        repeat(10) {
            val amount = (low + high) / 2f
            fun mix(channel: Float) = channel + (end - channel) * amount
            val candidate = Color(mix(source.red), mix(source.green), mix(source.blue))
            if (passes(candidate)) {
                result = candidate
                high = amount
            } else low = amount
        }
        return result
    }
    val primary = readable(palette.accent)
    val secondary = readable(palette.secondary)
    val ink = primary.contrastingInk()
    return copy(
        accent = primary, accentSecondary = secondary, onAccent = ink,
        buttonBackground = primary, buttonContent = ink,
        playbackPrimaryButton = primary, playbackPrimaryContent = ink,
        chipSelectedBackground = primary, chipSelectedText = ink,
        activeNavigation = secondary, progressActive = secondary
    )
}
