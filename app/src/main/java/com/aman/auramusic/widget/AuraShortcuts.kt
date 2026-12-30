package com.aman.auramusic.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.DrawableCompat
import androidx.core.graphics.drawable.IconCompat
import com.aman.auramusic.MainActivity
import com.aman.auramusic.R
import com.aman.auramusic.playback.SystemLaunchAction

object AuraShortcuts {
    private const val SHORTCUT_SEARCH = "aura_search"
    private const val SHORTCUT_LIBRARY = "aura_library"
    private const val SHORTCUT_LIKED = "aura_liked"
    private const val SHORTCUT_RESUME = "aura_resume"
    private const val ICON_SIZE_PX = 96
    private const val GLYPH_PADDING_PX = 22
    private const val SURFACE_COLOR = 0xFF1A1A22.toInt()
    private const val ACCENT_COLOR = 0xFFFF375F.toInt()

    fun updateDynamicShortcuts(context: Context, hasLastPlayed: Boolean) {
        val appContext = context.applicationContext
        val shortcuts = buildList {
            if (hasLastPlayed) {
                add(
                    shortcut(
                        context = appContext,
                        id = SHORTCUT_RESUME,
                        shortLabelRes = R.string.shortcut_resume_short,
                        longLabelRes = R.string.shortcut_resume_long,
                        action = SystemLaunchAction.RESUME_LAST.action,
                        iconRes = R.drawable.aura_music_player_ic_player_play,
                        bgColor = ACCENT_COLOR,
                        rank = 0
                    )
                )
            }
            add(
                shortcut(
                    context = appContext,
                    id = SHORTCUT_SEARCH,
                    shortLabelRes = R.string.shortcut_search_short,
                    longLabelRes = R.string.shortcut_search_long,
                    action = SystemLaunchAction.OPEN_SEARCH.action,
                    iconRes = R.drawable.apple_music_tab_search,
                    bgColor = SURFACE_COLOR,
                    rank = 1
                )
            )
            add(
                shortcut(
                    context = appContext,
                    id = SHORTCUT_LIBRARY,
                    shortLabelRes = R.string.shortcut_library_short,
                    longLabelRes = R.string.shortcut_library_long,
                    action = SystemLaunchAction.OPEN_LIBRARY.action,
                    iconRes = R.drawable.apple_music_tab_library,
                    bgColor = SURFACE_COLOR,
                    rank = 2
                )
            )
            add(
                shortcut(
                    context = appContext,
                    id = SHORTCUT_LIKED,
                    shortLabelRes = R.string.shortcut_liked_short,
                    longLabelRes = R.string.shortcut_liked_long,
                    action = SystemLaunchAction.OPEN_LIKED.action,
                    iconRes = R.drawable.apple_music_tab_explore,
                    bgColor = ACCENT_COLOR,
                    rank = 3
                )
            )
        }
        runCatching {
            ShortcutManagerCompat.setDynamicShortcuts(appContext, shortcuts)
        }
    }

    private fun shortcut(
        context: Context,
        id: String,
        shortLabelRes: Int,
        longLabelRes: Int,
        action: String,
        @DrawableRes iconRes: Int,
        bgColor: Int,
        rank: Int
    ): ShortcutInfoCompat {
        val intent = Intent(context, MainActivity::class.java).setAction(action)
        return ShortcutInfoCompat.Builder(context, id)
            .setShortLabel(context.getString(shortLabelRes))
            .setLongLabel(context.getString(longLabelRes))
            .setIcon(buildShortcutIcon(context, iconRes, bgColor))
            .setIntent(intent)
            .setRank(rank)
            .build()
    }

    private fun buildShortcutIcon(
        context: Context,
        @DrawableRes drawableRes: Int,
        bgColor: Int
    ): IconCompat = runCatching {
        val drawable = ContextCompat.getDrawable(context, drawableRes)?.mutate()
            ?: return@runCatching IconCompat.createWithResource(context, R.mipmap.ic_launcher_round)
        val bitmap = Bitmap.createBitmap(ICON_SIZE_PX, ICON_SIZE_PX, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor }
        val radius = ICON_SIZE_PX / 2f
        canvas.drawCircle(radius, radius, radius, paint)
        DrawableCompat.setTint(drawable, Color.WHITE)
        drawable.setBounds(
            GLYPH_PADDING_PX,
            GLYPH_PADDING_PX,
            ICON_SIZE_PX - GLYPH_PADDING_PX,
            ICON_SIZE_PX - GLYPH_PADDING_PX
        )
        drawable.draw(canvas)
        IconCompat.createWithBitmap(bitmap)
    }.getOrElse {
        IconCompat.createWithResource(context, R.mipmap.ic_launcher_round)
    }
}
