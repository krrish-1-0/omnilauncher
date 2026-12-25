package com.omnilauncher.app.themeengine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Off-main-thread cached static thumbnail generator for Theme Hub, Quick Theme Strip,
 * and Icon Pack Studio. Eliminates running live AnimatedThemeBackground inside Lazy lists.
 */
object ThemeThumbnailCache {
    private const val THUMB_WIDTH = 360
    private const val THUMB_HEIGHT = 640

    private val memoryCache = LruCache<String, ImageBitmap>(48)
    private val decodeSemaphore = Semaphore(permits = 3)

    private fun cacheKey(theme: ThemePackConfig): String =
        "${theme.themeId}_${theme.backgroundEffect.wallpaper}_${theme.colors.primaryAccent}_${theme.colors.background}".hashCode().toString()

    suspend fun getThumbnail(context: Context, theme: ThemePackConfig): ImageBitmap? {
        val key = cacheKey(theme)
        memoryCache.get(key)?.let { return it }

        return decodeSemaphore.withPermit {
            memoryCache.get(key)?.let { return@withPermit it }
            withContext(Dispatchers.IO) {
                val diskDir = File(context.cacheDir, "theme_thumbs").apply { mkdirs() }
                val diskFile = File(diskDir, "${theme.themeId}_$key.webp")

                val bitmap = if (diskFile.exists()) {
                    runCatching { BitmapFactory.decodeFile(diskFile.absolutePath) }.getOrNull()
                } else {
                    null
                } ?: renderThumbnailBitmap(context, theme)?.also { rendered ->
                    runCatching {
                        FileOutputStream(diskFile).use { out ->
                            @Suppress("DEPRECATION")
                            rendered.compress(Bitmap.CompressFormat.WEBP, 82, out)
                        }
                    }
                }

                bitmap?.asImageBitmap()?.also { img ->
                    memoryCache.put(key, img)
                }
            }
        }
    }

    private fun renderThumbnailBitmap(context: Context, theme: ThemePackConfig): Bitmap? = runCatching {
        val wallpaperName = theme.backgroundEffect.wallpaper
        val decoded = if (wallpaperName.isNotBlank()) {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.assets.open("wallpapers/$wallpaperName").use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            var sample = 1
            while ((bounds.outWidth / sample) > THUMB_WIDTH * 2 && (bounds.outHeight / sample) > THUMB_HEIGHT * 2) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            context.assets.open("wallpapers/$wallpaperName").use {
                BitmapFactory.decodeStream(it, null, opts)
            }
        } else {
            null
        }

        if (decoded != null) {
            val scaled = Bitmap.createScaledBitmap(decoded, THUMB_WIDTH, THUMB_HEIGHT, true)
            if (scaled != decoded) decoded.recycle()
            scaled
        } else {
            // Procedural gradient thumbnail fallback for custom/non-wallpaper themes
            val bmp = Bitmap.createBitmap(THUMB_WIDTH, THUMB_HEIGHT, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, THUMB_WIDTH.toFloat(), THUMB_HEIGHT.toFloat(),
                    intArrayOf(
                        theme.colors.backgroundColor.toArgb(),
                        theme.colors.primaryAccentColor.copy(alpha = 0.45f).toArgb(),
                        theme.colors.secondaryAccentColor.copy(alpha = 0.35f).toArgb(),
                        theme.colors.backgroundColor.toArgb()
                    ),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, THUMB_WIDTH.toFloat(), THUMB_HEIGHT.toFloat(), paint)
            bmp
        }
    }.getOrNull()
}

@Composable
fun rememberThemeThumbnail(theme: ThemePackConfig): State<ImageBitmap?> {
    val context = LocalContext.current
    return produceState<ImageBitmap?>(
        initialValue = null,
        key1 = theme.themeId,
        key2 = theme.backgroundEffect.wallpaper
    ) {
        value = ThemeThumbnailCache.getThumbnail(context, theme)
    }
}
