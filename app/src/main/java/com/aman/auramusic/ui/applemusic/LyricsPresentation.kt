package com.aman.auramusic.ui.applemusic

import androidx.compose.ui.text.font.FontFamily

internal enum class LyricFontStyle(val label: String) {
    SANS("Sans"),
    SERIF("Serif"),
    MONO("Mono");

    fun fontFamily(): FontFamily = when (this) {
        SANS -> FontFamily.SansSerif
        SERIF -> FontFamily.Serif
        MONO -> FontFamily.Monospace
    }

    companion object {
        fun fromIndex(index: Int): LyricFontStyle = entries.getOrElse(index) { SANS }
    }
}

internal enum class LyricMotionStyle(val label: String, val focusMs: Int, val allowBlur: Boolean, val allowScale: Boolean) {
    SMOOTH("Smooth", 400, true, true),
    SNAPPY("Snappy", 180, true, true),
    REDUCED("Reduced", 0, false, false);

    companion object {
        fun fromIndex(index: Int): LyricMotionStyle = entries.getOrElse(index) { SMOOTH }
    }
}

internal fun resolveLyricFont(studio: PlayerStudio): LyricFontStyle =
    LyricFontStyle.fromIndex(studio.get("lyrics.font", 0))

internal fun resolveLyricMotion(studio: PlayerStudio): LyricMotionStyle =
    LyricMotionStyle.fromIndex(studio.get("lyrics.motion", 0))

internal fun resolveLyricWordSweep(studio: PlayerStudio): Boolean =
    studio.flag("lyrics.wordSweep", true)
