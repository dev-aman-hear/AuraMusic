package com.aman.auramusic.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.media.MediaMetadataRetriever
import androidx.core.net.toUri

object ArtworkExtractor {

    fun getArtwork(
        context: Context,
        songUri: String
    ): Bitmap? {

        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, songUri.toUri())
            val bytes = retriever.embeddedPicture
            bytes?.let {
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(it, 0, it.size, options)
                options.inSampleSize = artworkSampleSize(options.outWidth, options.outHeight)
                options.inJustDecodeBounds = false
                BitmapFactory.decodeByteArray(it, 0, it.size, options)
            }
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    fun getDominantColor(
        context: Context,
        songUri: String
    ): Int? {
        val bitmap = getArtwork(context, songUri) ?: return null
        val scaled = Bitmap.createScaledBitmap(bitmap, 24, 24, true)
        var red = 0L
        var green = 0L
        var blue = 0L
        var count = 0L

        for (x in 0 until scaled.width) {
            for (y in 0 until scaled.height) {
                val pixel = scaled.getPixel(x, y)
                red += Color.red(pixel)
                green += Color.green(pixel)
                blue += Color.blue(pixel)
                count++
            }
        }

        return if (count == 0L) {
            null
        } else {
            Color.rgb(
                (red / count).toInt(),
                (green / count).toInt(),
                (blue / count).toInt()
            )
        }
    }
}

internal fun artworkSampleSize(width: Int, height: Int, maxEdge: Int = 512): Int {
    require(maxEdge >= 2)
    var sample = 1
    while (maxOf(width, height) > maxEdge.toLong() * sample) sample *= 2
    return sample
}
