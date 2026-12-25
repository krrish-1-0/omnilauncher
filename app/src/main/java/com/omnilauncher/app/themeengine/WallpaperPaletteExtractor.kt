package com.omnilauncher.app.themeengine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Sampled brightness statistics for a wallpaper asset or custom URI.
 * Values are normalized relative luminance in [0f, 1f].
 */
@Immutable
data class WallpaperLuminance(
    val topLuminance: Float,
    val bottomLuminance: Float,
    val averageLuminance: Float
) {
    val isTopBright: Boolean get() = topLuminance > 0.52f
    val isBottomBright: Boolean get() = bottomLuminance > 0.52f

    companion object {
        fun fromFallbackColor(color: Color): WallpaperLuminance {
            val lum = (0.2126f * color.red + 0.7152f * color.green + 0.0722f * color.blue).coerceIn(0f, 1f)
            return WallpaperLuminance(lum, lum, lum)
        }
    }
}

/**
 * Low-resolution wallpaper luminance sampler with in-memory LRU caching.
 * Always runs on [Dispatchers.IO] and never holds full-resolution bitmaps in memory.
 */
object WallpaperPaletteExtractor {
    private val cache = LruCache<String, WallpaperLuminance>(64)

    suspend fun extract(
        context: Context,
        theme: ThemePackConfig,
        customWallpaperUri: String = ""
    ): WallpaperLuminance {
        val key = if (customWallpaperUri.isNotBlank()) {
            "uri:$customWallpaperUri"
        } else {
            "theme:${theme.themeId}:${theme.backgroundEffect.wallpaper}"
        }
        cache.get(key)?.let { return it }

        val computed = withContext(Dispatchers.IO) {
            val bitmap = decodeSampledBitmap(context, theme.backgroundEffect.wallpaper, customWallpaperUri)
            if (bitmap != null) {
                try {
                    computeLuminance(bitmap)
                } finally {
                    bitmap.recycle()
                }
            } else {
                WallpaperLuminance.fromFallbackColor(theme.colors.backgroundColor)
            }
        }
        cache.put(key, computed)
        return computed
    }

    private fun decodeSampledBitmap(
        context: Context,
        wallpaperName: String,
        customWallpaperUri: String
    ): Bitmap? = runCatching {
        val opts = BitmapFactory.Options().apply {
            inSampleSize = 16
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        if (customWallpaperUri.isNotBlank()) {
            context.contentResolver.openInputStream(Uri.parse(customWallpaperUri))?.use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)
            }
        } else if (wallpaperName.isNotBlank()) {
            context.assets.open("wallpapers/$wallpaperName").use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)
            }
        } else {
            null
        }
    }.getOrNull()

    internal fun computeLuminance(bitmap: Bitmap): WallpaperLuminance {
        val w = bitmap.width.coerceAtLeast(1)
        val h = bitmap.height.coerceAtLeast(1)
        val stepX = (w / 12).coerceAtLeast(1)
        val stepY = (h / 16).coerceAtLeast(1)

        var topSum = 0.0
        var topCount = 0
        var bottomSum = 0.0
        var bottomCount = 0
        var allSum = 0.0
        var allCount = 0

        val topLimit = (h * 0.28f).toInt().coerceAtLeast(1)
        val bottomStart = (h * 0.60f).toInt().coerceAtMost(h - 1)

        var y = 0
        while (y < h) {
            var x = 0
            while (x < w) {
                val pixel = bitmap.getPixel(x, y)
                val r = ((pixel shr 16) and 0xFF) / 255.0
                val g = ((pixel shr 8) and 0xFF) / 255.0
                val b = (pixel and 0xFF) / 255.0
                val lum = 0.2126 * r + 0.7152 * g + 0.0722 * b
                allSum += lum
                allCount++
                if (y <= topLimit) {
                    topSum += lum
                    topCount++
                }
                if (y >= bottomStart) {
                    bottomSum += lum
                    bottomCount++
                }
                x += stepX
            }
            y += stepY
        }

        val avg = if (allCount > 0) (allSum / allCount).toFloat() else 0.2f
        val top = if (topCount > 0) (topSum / topCount).toFloat() else avg
        val bottom = if (bottomCount > 0) (bottomSum / bottomCount).toFloat() else avg
        return WallpaperLuminance(
            topLuminance = top.coerceIn(0f, 1f),
            bottomLuminance = bottom.coerceIn(0f, 1f),
            averageLuminance = avg.coerceIn(0f, 1f)
        )
    }
}
