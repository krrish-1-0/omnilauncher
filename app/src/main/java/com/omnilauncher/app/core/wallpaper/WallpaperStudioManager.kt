package com.omnilauncher.app.core.wallpaper

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.Build
import android.view.WindowManager
import androidx.palette.graphics.Palette
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.cos
import kotlin.math.sin

data class WallpaperColorPalette(
    val primaryArgb: Int,
    val secondaryArgb: Int,
    val tertiaryArgb: Int,
    val supportsDarkText: Boolean = false,
    val sourceLabel: String = "System Wallpaper"
)

enum class WallpaperTarget(val label: String, val flag: Int) {
    HOME("Home Screen", WallpaperManager.FLAG_SYSTEM),
    LOCK("Lock Screen", WallpaperManager.FLAG_LOCK),
    BOTH("Home & Lock", WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK)
}

/**
 * Android 8–15 (API 26–35) safe Wallpaper Studio & Dynamic Color Extractor.
 * - Uses WallpaperManager.getWallpaperColors(FLAG_SYSTEM) on API 27+ (zero SecurityException on API 33–35)
 * - Uses Palette.from(bitmap) only on app-owned bitmaps (never wm.drawable on API 33+!)
 * - Renders display-capped procedural 3D theme wallpapers on Dispatchers.IO and applies via setBitmap
 */
@Singleton
class WallpaperStudioManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    suspend fun extractSystemWallpaperPalette(
        fallbackPrimary: Int = 0xFFE6C79C.toInt(),
        fallbackSecondary: Int = 0xFF7C4DFF.toInt(),
        fallbackTertiary: Int = 0xFF0A0F1C.toInt()
    ): WallpaperColorPalette = withContext(Dispatchers.Default) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            val wm = WallpaperManager.getInstance(context)
            val wc = runCatching { wm.getWallpaperColors(WallpaperManager.FLAG_SYSTEM) }.getOrNull()
            if (wc != null) {
                val darkText = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    (wc.colorHints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT) != 0
                } else false
                return@withContext WallpaperColorPalette(
                    primaryArgb = wc.primaryColor.toArgb(),
                    secondaryArgb = wc.secondaryColor?.toArgb() ?: fallbackSecondary,
                    tertiaryArgb = wc.tertiaryColor?.toArgb() ?: fallbackTertiary,
                    supportsDarkText = darkText,
                    sourceLabel = "Live System Wallpaper"
                )
            }
        }
        WallpaperColorPalette(
            primaryArgb = fallbackPrimary,
            secondaryArgb = fallbackSecondary,
            tertiaryArgb = fallbackTertiary,
            supportsDarkText = false,
            sourceLabel = "Active Omni Theme"
        )
    }

    suspend fun extractPaletteFromBitmap(
        bitmap: Bitmap,
        fallbackPrimary: Int = 0xFFE6C79C.toInt()
    ): WallpaperColorPalette = withContext(Dispatchers.Default) {
        val palette = Palette.from(bitmap).generate()
        WallpaperColorPalette(
            primaryArgb = palette.vibrantSwatch?.rgb ?: palette.getDominantColor(fallbackPrimary),
            secondaryArgb = palette.lightVibrantSwatch?.rgb ?: palette.mutedSwatch?.rgb ?: fallbackPrimary,
            tertiaryArgb = palette.darkVibrantSwatch?.rgb ?: palette.darkMutedSwatch?.rgb ?: 0xFF0A0F1C.toInt(),
            sourceLabel = "Extracted Bitmap"
        )
    }

    /**
     * Renders a crisp, display-resolution procedural wallpaper from any OmniLauncher 3D theme
     * and applies it safely via WallpaperManager.setBitmap on Dispatchers.IO.
     */
    suspend fun applyProceduralThemeWallpaper(
        bgArgb: Int,
        primaryArgb: Int,
        secondaryArgb: Int,
        seed: Int,
        target: WallpaperTarget = WallpaperTarget.BOTH
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val wm = WallpaperManager.getInstance(context)
            check(wm.isWallpaperSupported && wm.isSetWallpaperAllowed) {
                "Wallpaper changes are restricted by device policy."
            }
            val (reqW, reqH) = getCappedDisplayResolution()
            val bmp = renderProceduralWallpaperBitmap(reqW, reqH, bgArgb, primaryArgb, secondaryArgb, seed)
            try {
                val id = wm.setBitmap(bmp, null, true, target.flag)
                check(id > 0) { "WallpaperManager returned 0" }
                id
            } finally {
                if (!bmp.isRecycled) bmp.recycle()
            }
        }
    }

    private fun getCappedDisplayResolution(): Pair<Int, Int> {
        val dm = context.resources.displayMetrics
        val rawW = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
                wm.currentWindowMetrics.bounds.width()
            }.getOrDefault(dm.widthPixels)
        } else dm.widthPixels

        val rawH = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
                wm.currentWindowMetrics.bounds.height()
            }.getOrDefault(dm.heightPixels)
        } else dm.heightPixels

        // Cap at 1440x3200 to prevent OOM while remaining razor sharp on QHD+ panels
        val w = rawW.coerceIn(720, 1440)
        val h = rawH.coerceIn(1280, 3200)
        return w to h
    }

    private fun renderProceduralWallpaperBitmap(
        width: Int,
        height: Int,
        bgArgb: Int,
        primaryArgb: Int,
        secondaryArgb: Int,
        seed: Int
    ): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Base deep gradient
        paint.shader = LinearGradient(
            0f, 0f, width.toFloat(), height.toFloat(),
            intArrayOf(bgArgb, blendArgb(bgArgb, secondaryArgb, 0.24f), bgArgb),
            floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)

        // Volumetric 3D orbital bloom orbs
        val cx1 = width * (0.28f + ((seed * 17) % 45) / 100f)
        val cy1 = height * (0.26f + ((seed * 23) % 30) / 100f)
        paint.shader = RadialGradient(
            cx1, cy1, width * 0.72f,
            intArrayOf(withAlpha(primaryArgb, 0xA8), withAlpha(primaryArgb, 0x26), 0x00000000),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx1, cy1, width * 0.72f, paint)

        val cx2 = width * (0.76f - ((seed * 13) % 35) / 100f)
        val cy2 = height * (0.68f - ((seed * 19) % 25) / 100f)
        paint.shader = RadialGradient(
            cx2, cy2, width * 0.68f,
            intArrayOf(withAlpha(secondaryArgb, 0x99), withAlpha(secondaryArgb, 0x22), 0x00000000),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx2, cy2, width * 0.68f, paint)

        // Subtle geometric orbital rings
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = width * 0.0025f
        val ringCx = width * 0.5f
        val ringCy = height * 0.44f
        for (i in 1..4) {
            paint.color = withAlpha(if (i % 2 == 0) primaryArgb else secondaryArgb, 0x30)
            canvas.drawCircle(ringCx, ringCy, width * (0.18f * i), paint)
        }

        // Crisp starlight/prism specks
        paint.style = Paint.Style.FILL
        for (i in 0 until 60) {
            val angle = (i * 137.508 + seed * 31) * Math.PI / 180.0
            val dist = ((i * 73 + seed * 19) % 100) / 100f
            val sx = (width * 0.5f + cos(angle).toFloat() * width * 0.48f * dist).coerceIn(8f, width - 8f)
            val sy = (height * 0.5f + sin(angle).toFloat() * height * 0.48f * dist).coerceIn(8f, height - 8f)
            paint.color = withAlpha(0xFFFFFFFF.toInt(), 0x35 + (i % 5) * 0x15)
            canvas.drawCircle(sx, sy, (width * 0.0022f) * (1f + (i % 3) * 0.5f), paint)
        }

        return bmp
    }

    private fun withAlpha(argb: Int, alpha: Int): Int = (argb and 0x00FFFFFF) or ((alpha and 0xFF) shl 24)

    private fun blendArgb(c1: Int, c2: Int, ratio: Float): Int {
        val inv = 1f - ratio
        val r = (((c1 shr 16) and 0xFF) * inv + ((c2 shr 16) and 0xFF) * ratio).toInt()
        val g = (((c1 shr 8) and 0xFF) * inv + ((c2 shr 8) and 0xFF) * ratio).toInt()
        val b = ((c1 and 0xFF) * inv + (c2 and 0xFF) * ratio).toInt()
        return (0xFF shl 24) or ((r and 0xFF) shl 16) or ((g and 0xFF) shl 8) or (b and 0xFF)
    }
}
