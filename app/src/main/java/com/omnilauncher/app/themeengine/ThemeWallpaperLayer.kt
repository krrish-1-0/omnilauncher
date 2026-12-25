package com.omnilauncher.app.themeengine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * Real-photo theme wallpaper store. Wallpapers are bundled in assets/wallpapers/<id>.jpg.
 * Decoded bitmaps are kept in a byte-bounded LruCache so the gallery grid stays light.
 */
object ThemeWallpaperStore {
    private val cache = object : LruCache<String, Bitmap>(44 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    fun peek(fileName: String, reqWidth: Int): Bitmap? = runCatching { cache.get("$fileName@$reqWidth") }.getOrNull()

    fun load(context: Context, fileName: String, reqWidth: Int): Bitmap? {
        val key = "$fileName@$reqWidth"
        cache.get(key)?.let { return it }
        val bmp = runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.assets.open("wallpapers/$fileName").use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0) return@runCatching null
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= reqWidth) sample *= 2
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            context.assets.open("wallpapers/$fileName").use { BitmapFactory.decodeStream(it, null, opts) }
        }.getOrNull() ?: return null
        cache.put(key, bmp)
        return bmp
    }
}

/**
 * Live photo wallpaper layer: real bundled artwork + slow Ken Burns drift + gyro parallax +
 * bespoke animated light overlay (storm bolts, reactor pulse, shield sheen, orbit, stars, rain...).
 */
@Composable
fun ThemeWallpaperBackdrop(
    fileName: String,
    overlayStyle: String,
    primary: Color,
    secondary: Color,
    backgroundColor: Color,
    timeProvider: () -> Float,
    tiltXProvider: () -> Float,
    tiltYProvider: () -> Float,
    modifier: Modifier = Modifier,
    isPreview: Boolean = false,
    animationSpeed: Float = 1f
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val reqWidth = if (isPreview) (380 * density.density).toInt().coerceAtMost(540) else 1080
    val speed = animationSpeed.coerceIn(0.3f, 2.2f)

    val zoom: Float
    val drift: Float
    if (isPreview) {
        zoom = 1.14f
        drift = 0f
    } else {
        val infinite = rememberInfiniteTransition(label = "wallpaperKenBurns")
        val z by infinite.animateFloat(
            initialValue = 1.11f,
            targetValue = 1.21f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = (24000 / speed).toInt(), easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "zoom"
        )
        val d by infinite.animateFloat(
            initialValue = -1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = (19000 / speed).toInt(), easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "drift"
        )
        zoom = z
        drift = d
    }

    Box(modifier = modifier.clipToBounds().background(backgroundColor)) {
        Crossfade(targetState = fileName, animationSpec = tween(420), label = "wallpaperCrossfade") { file ->
            val bitmap by produceState<ImageBitmap?>(
                initialValue = ThemeWallpaperStore.peek(file, reqWidth)?.asImageBitmap(),
                key1 = file,
                key2 = reqWidth
            ) {
                if (value == null) {
                    val appContext = context.applicationContext
                    value = withContext(Dispatchers.IO) {
                        ThemeWallpaperStore.load(appContext, file, reqWidth)?.asImageBitmap()
                    }
                }
            }
            val bmp = bitmap
            if (bmp != null) {
                Image(
                    bitmap = bmp,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = zoom
                            scaleY = zoom
                            if (!isPreview) {
                                translationX = tiltXProvider() * -26f + drift * 12f
                                translationY = tiltYProvider() * -16f + drift * -8f
                            }
                        }
                )
            }
        }

        // Gentle scrims so clock / labels always stay readable over photography
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = if (isPreview) 0.14f else 0.26f),
                        0.28f to Color.Transparent,
                        0.66f to Color.Transparent,
                        1f to Color.Black.copy(alpha = if (isPreview) 0.34f else 0.48f)
                    )
                )
        )

        ThemeLiveOverlay(
            style = overlayStyle,
            primary = primary,
            secondary = secondary,
            timeProvider = timeProvider,
            isPreview = isPreview,
            modifier = Modifier.fillMaxSize()
        )
    }
}

private fun rnd(i: Int, salt: Int = 0): Float {
    val x = sin((i * 127.1 + salt * 311.7)) * 43758.5453
    return (x - floor(x)).toFloat().let { if (it < 0f) it + 1f else it }
}

private fun DrawScope.softGlow(center: Offset, radius: Float, color: Color, alpha: Float) {
    if (radius <= 0f || alpha <= 0.003f) return
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(color.copy(alpha = alpha.coerceIn(0f, 1f)), color.copy(alpha = alpha * 0.35f), Color.Transparent),
            center = center,
            radius = radius
        ),
        radius = radius,
        center = center
    )
}

private fun DrawScope.drawBolt(
    from: Offset,
    to: Offset,
    seed: Int,
    amp: Float,
    alpha: Float,
    glowColor: Color,
    core: Color
) {
    if (alpha <= 0.01f) return
    val steps = 13
    val path = Path()
    var onion = 0f
    val dx = to.x - from.x
    val dy = to.y - from.y
    for (i in 0..steps) {
        val t = i / steps.toFloat()
        val env = sin(t * PI).toFloat()
        val jitter = (rnd(seed * 31 + i, 7) - 0.5f) * 2f * amp * env
        val len = kotlin.math.sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
        val px = from.x + dx * t + (-dy / len) * jitter
        val py = from.y + dy * t + (dx / len) * jitter
        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        onion = px
    }
    drawPath(path, color = glowColor.copy(alpha = 0.28f * alpha), style = Stroke(width = amp * 0.55f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(path, color = core.copy(alpha = 0.55f * alpha), style = Stroke(width = amp * 0.22f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(path, color = Color.White.copy(alpha = 0.95f * alpha), style = Stroke(width = (amp * 0.07f).coerceAtLeast(1.4f), cap = StrokeCap.Round, join = StrokeJoin.Round))
    // side branch
    val bIdx = 4 + (rnd(seed, 5) * 4f).toInt()
    val bt = bIdx / steps.toFloat()
    val bx = from.x + dx * bt
    val by = from.y + dy * bt
    val bAng = (rnd(seed, 9) - 0.5f) * 1.8f + (if (dx >= 0) 0.9f else -0.9f)
    val bLen = amp * (2.4f + rnd(seed, 11) * 2.2f)
    val bPath = Path()
    bPath.moveTo(bx, by)
    var cx = bx
    var cy = by
    for (k in 1..4) {
        cx += cos(bAng + (rnd(seed + k, 3) - 0.5f) * 0.9f) * bLen / 4f
        cy += sin(bAng + (rnd(seed + k, 4) - 0.5f) * 0.9f) * bLen / 4f
        bPath.lineTo(cx, cy)
    }
    drawPath(bPath, color = core.copy(alpha = 0.65f * alpha), style = Stroke(width = (amp * 0.10f).coerceAtLeast(1.2f), cap = StrokeCap.Round))
    if (onion == 0f) return
}

/**
 * Animated light overlay drawn above the real wallpaper photo. Pure draw-phase Canvas:
 * zero recomposition, zero allocations per frame beyond Path objects.
 */
@Composable
fun ThemeLiveOverlay(
    style: String,
    primary: Color,
    secondary: Color,
    timeProvider: () -> Float,
    modifier: Modifier = Modifier,
    isPreview: Boolean = false
) {
    val s = style.uppercase()
    if (s.isBlank() || s == "NONE" || s == "AUTO") return
    Canvas(modifier = modifier) {
        val t = timeProvider()
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@Canvas
        val unit = w / 400f
        when (s) {
            "STORM" -> drawStorm(t, w, h, unit, primary, secondary, isPreview)
            "ARC" -> drawArcPulse(t, w, h, primary, secondary)
            "SHIELD" -> drawShieldSheen(t, w, h, primary, secondary)
            "ORBIT" -> drawOrbit(t, w, h, unit, primary, secondary)
            "COSMIC" -> drawCosmic(t, w, h, unit, primary, secondary)
            "NEBULA" -> drawNebula(t, w, h, unit, primary, secondary)
            "PULSE" -> drawPulse(t, w, h, primary, secondary)
            "WARP" -> drawWarp(t, w, h, unit, primary, secondary)
            "RAIN" -> drawRain(t, w, h, unit)
            "SNOW" -> drawSnow(t, w, h, unit)
            "DUST" -> drawDust(t, w, h, unit, primary, secondary)
            "EMBER" -> drawEmber(t, w, h, unit)
            "AURORA" -> drawAurora(t, w, h, primary, secondary)
            "MATRIX" -> drawMatrix(t, w, h, unit)
            "BUBBLE" -> drawBubble(t, w, h, unit)
            "FIREFLY" -> drawFirefly(t, w, h, unit, primary, secondary)
            else -> Unit
        }
    }
}

private fun DrawScope.drawStorm(t: Float, w: Float, h: Float, unit: Float, primary: Color, secondary: Color, still: Boolean) {
    val cycle = 5.2f
    val local = if (still) 0.32f else (t % cycle)
    if (local < 0.62f) {
        val k = sin((local / 0.62f) * PI).toFloat().coerceIn(0f, 1f)
        softGlow(Offset(w * 0.60f, h * 0.16f), w * 0.95f, Color(0xFFBFDBFE), 0.30f * k)
        val seed = if (still) 3 else (t / cycle).toInt()
        drawBolt(Offset(w * 0.62f, h * 0.10f), Offset(w * 0.50f, h * 0.50f), seed * 7 + 1, w * 0.065f, k, secondary, Color(0xFFE0F2FE))
        drawBolt(Offset(w * 0.70f, h * 0.10f), Offset(w * 0.84f, h * 0.46f), seed * 5 + 11, w * 0.045f, k * 0.8f, primary, Color(0xFFDBEAFE))
        drawBolt(Offset(w * 0.14f, h * 0.08f), Offset(w * 0.22f, h * 0.38f), seed * 3 + 23, w * 0.035f, k * 0.55f, primary, Color(0xFFDBEAFE))
    }
}

private fun DrawScope.drawArcPulse(t: Float, w: Float, h: Float, primary: Color, secondary: Color) {
    val c = Offset(w * 0.5f, h * 0.42f)
    val pulse = 0.5f + 0.5f * sin(t * 2.1f)
    softGlow(c, w * 0.80f, primary, 0.14f + 0.16f * pulse)
    for (i in 0..2) {
        val p = ((t * 0.30f + i / 3f) % 1f)
        val r = w * (0.16f + p * 0.62f)
        drawCircle(color = primary.copy(alpha = (1f - p) * 0.34f), radius = r, center = c, style = Stroke(width = (1f - p) * w * 0.012f + 1.5f))
    }
    val box = w * 0.30f
    val start = (t * 48f) % 360f
    drawArc(
        color = secondary.copy(alpha = 0.55f), startAngle = start, sweepAngle = 64f, useCenter = false,
        topLeft = Offset(c.x - box, c.y - box), size = Size(box * 2, box * 2),
        style = Stroke(width = w * 0.018f, cap = StrokeCap.Round)
    )
    drawArc(
        color = primary.copy(alpha = 0.60f), startAngle = start + 180f, sweepAngle = 96f, useCenter = false,
        topLeft = Offset(c.x - box * 1.45f, c.y - box * 1.45f), size = Size(box * 2.9f, box * 2.9f),
        style = Stroke(width = w * 0.010f, cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawShieldSheen(t: Float, w: Float, h: Float, primary: Color, secondary: Color) {
    val c = Offset(w * 0.5f, h * 0.42f)
    val a = (t * 42f) % 360f
    val R1 = w * 0.365f
    drawArc(
        brush = Brush.sweepGradient(
            colors = listOf(Color.Transparent, primary.copy(alpha = 0.0f), primary.copy(alpha = 0.50f), Color.White.copy(alpha = 0.85f), primary.copy(alpha = 0.35f), Color.Transparent, Color.Transparent),
            center = c
        ),
        startAngle = a, sweepAngle = 110f, useCenter = false,
        topLeft = Offset(c.x - R1, c.y - R1), size = Size(R1 * 2, R1 * 2),
        style = Stroke(width = w * 0.052f, cap = StrokeCap.Round)
    )
    val R2 = w * 0.245f
    drawArc(
        brush = Brush.sweepGradient(
            colors = listOf(Color.Transparent, secondary.copy(alpha = 0.0f), secondary.copy(alpha = 0.45f), Color.White.copy(alpha = 0.75f), secondary.copy(alpha = 0.30f), Color.Transparent, Color.Transparent),
            center = c
        ),
        startAngle = a + 150f, sweepAngle = 95f, useCenter = false,
        topLeft = Offset(c.x - R2, c.y - R2), size = Size(R2 * 2, R2 * 2),
        style = Stroke(width = w * 0.036f, cap = StrokeCap.Round)
    )
    softGlow(c, w * 0.36f, Color.White, 0.06f + 0.05f * sin(t * 1.4f))
}

private fun DrawScope.drawOrbit(t: Float, w: Float, h: Float, unit: Float, primary: Color, secondary: Color) {
    val c = Offset(w * 0.5f, h * 0.42f)
    // twinkling stars
    for (i in 0 until 34) {
        val x = rnd(i, 1) * w
        val y = (0.04f + rnd(i, 2) * 0.92f) * h
        val tw = 0.35f + 0.65f * (0.5f + 0.5f * sin(t * (0.8f + rnd(i, 3) * 2f) + i))
        drawCircle(Color.White.copy(alpha = 0.60f * tw), radius = (0.9f + rnd(i, 4) * 1.7f) * unit, center = Offset(x, y))
    }
    // orbit rails
    val dash = PathEffect.dashPathEffect(floatArrayOf(10f * unit, 9f * unit), 0f)
    for (i in 0..1) {
        val rx = w * (0.47f - i * 0.10f)
        val ry = w * (0.145f - i * 0.028f)
        drawOval(
            color = (if (i == 0) primary else secondary).copy(alpha = 0.30f),
            topLeft = Offset(c.x - rx, c.y - ry), size = Size(rx * 2, ry * 2),
            style = Stroke(width = 1.4f * unit, pathEffect = dash)
        )
    }
    // orbiting satellites
    for (i in 0..2) {
        val ang = t * (0.55f + i * 0.18f) * (if (i == 1) -1f else 1f) + i * 2.094f
        val rx = w * (0.47f - (i % 2) * 0.10f)
        val ry = w * (0.145f - (i % 2) * 0.028f)
        val pos = Offset(c.x + cos(ang) * rx, c.y + sin(ang) * ry)
        val col = if (i == 0) primary else secondary
        softGlow(pos, w * 0.09f, col, 0.85f)
        drawCircle(Color.White, radius = 2.6f * unit, center = pos)
    }
}

private fun DrawScope.drawCosmic(t: Float, w: Float, h: Float, unit: Float, primary: Color, secondary: Color) {
    for (i in 0 until 70) {
        val x = rnd(i, 11) * w
        val y = rnd(i, 12) * h
        val tw = 0.30f + 0.70f * (0.5f + 0.5f * sin(t * (0.6f + rnd(i, 13) * 2.4f) + i * 1.3f))
        val rad = (0.8f + rnd(i, 14) * 2.2f) * unit
        drawCircle(Color.White.copy(alpha = 0.7f * tw), radius = rad, center = Offset(x, y))
        if (rnd(i, 15) > 0.84f) softGlow(Offset(x, y), rad * 7f, if (i % 2 == 0) primary else secondary, 0.30f * tw)
    }
    // shooting star every ~5.5s
    val cycle = 5.5f
    val ph = (t % cycle) / 1.1f
    if (ph <= 1f) {
        val seed = (t / cycle).toInt()
        val sx = w * (0.15f + rnd(seed, 21) * 0.6f) + ph * w * 0.55f
        val sy = h * (0.08f + rnd(seed, 22) * 0.38f) + ph * h * 0.20f
        val len = w * 0.16f
        val a = (1f - ph).coerceIn(0f, 1f)
        drawLine(
            brush = Brush.linearGradient(
                listOf(Color.White.copy(alpha = 0.9f * a), Color.White.copy(alpha = 0f)),
                start = Offset(sx, sy), end = Offset(sx - len, sy - len * 0.36f)
            ),
            start = Offset(sx, sy), end = Offset(sx - len, sy - len * 0.36f),
            strokeWidth = 2.2f * unit, cap = StrokeCap.Round
        )
        softGlow(Offset(sx, sy), 20f * unit, Color.White, 0.8f * a)
    }
}

private fun DrawScope.drawNebula(t: Float, w: Float, h: Float, unit: Float, primary: Color, secondary: Color) {
    val blobs = listOf(
        Triple(0.30f + 0.10f * sin(t * 0.21f), 0.34f + 0.05f * cos(t * 0.17f), primary),
        Triple(0.70f + 0.09f * cos(t * 0.18f + 1f), 0.50f + 0.06f * sin(t * 0.22f), secondary),
        Triple(0.48f + 0.12f * sin(t * 0.14f + 2.4f), 0.24f + 0.04f * sin(t * 0.19f), Color(0xFFF472B6))
    )
    for ((fx, fy, col) in blobs) softGlow(Offset(w * fx, h * fy), w * 0.56f, col, 0.17f)
    for (i in 0 until 34) {
        val x = rnd(i, 31) * w
        val y = rnd(i, 32) * h
        val tw = 0.3f + 0.7f * (0.5f + 0.5f * sin(t * (0.7f + rnd(i, 33) * 2f) + i))
        drawCircle(Color.White.copy(alpha = 0.7f * tw), radius = (0.8f + rnd(i, 34) * 1.8f) * unit, center = Offset(x, y))
    }
}

private fun DrawScope.drawPulse(t: Float, w: Float, h: Float, primary: Color, secondary: Color) {
    val c = Offset(w * 0.5f, h * 0.40f)
    val k = 0.5f + 0.5f * sin(t * 1.5f)
    softGlow(c, w * (0.50f + 0.16f * k), primary, 0.10f + 0.16f * k)
    val p = (t * 0.36f) % 1f
    drawCircle(color = primary.copy(alpha = (1f - p) * 0.34f), radius = w * (0.10f + 0.56f * p), center = c, style = Stroke(width = (1f - p) * w * 0.010f + 1.5f))
    val p2 = ((t * 0.36f) + 0.5f) % 1f
    drawCircle(color = secondary.copy(alpha = (1f - p2) * 0.22f), radius = w * (0.10f + 0.56f * p2), center = c, style = Stroke(width = 1.6f))
}

private fun DrawScope.drawWarp(t: Float, w: Float, h: Float, unit: Float, primary: Color, secondary: Color) {
    val c = Offset(w * 0.5f, h * 0.42f)
    softGlow(c, w * 0.5f, Color.White, 0.16f + 0.05f * sin(t * 2f))
    val maxR = w * 1.05f
    for (i in 0 until 48) {
        val ang = rnd(i, 41) * (2f * PI.toFloat())
        val sp = 0.35f + rnd(i, 42) * 0.55f
        val p = ((t * sp * 0.42f + rnd(i, 43)) % 1f)
        val r0 = (0.05f + p * 0.95f) * maxR
        val r1 = r0 + (0.02f + p * 0.10f) * maxR
        val col = if (i % 3 == 0) Color.White else if (i % 2 == 0) primary else secondary
        drawLine(
            color = col.copy(alpha = (0.10f + p * 0.62f)),
            start = Offset(c.x + cos(ang) * r0, c.y + sin(ang) * r0),
            end = Offset(c.x + cos(ang) * r1, c.y + sin(ang) * r1),
            strokeWidth = (0.8f + p * 2.8f) * unit, cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawRain(t: Float, w: Float, h: Float, unit: Float) {
    for (i in 0 until 74) {
        val sp = 0.6f + rnd(i, 52) * 0.7f
        val p = ((t * sp * 0.75f + rnd(i, 51)) % 1f)
        val x = rnd(i, 53) * w * 1.08f
        val y = p * (h * 1.12f) - h * 0.06f
        val len = (0.035f + rnd(i, 54) * 0.05f) * h
        drawLine(
            color = Color(0xFFDCEBFF).copy(alpha = 0.10f + rnd(i, 55) * 0.16f),
            start = Offset(x, y), end = Offset(x - len * 0.14f, y + len),
            strokeWidth = (0.9f + rnd(i, 56) * 1.1f) * unit, cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawSnow(t: Float, w: Float, h: Float, unit: Float) {
    for (i in 0 until 64) {
        val sp = 0.022f + rnd(i, 62) * 0.036f
        val p = ((t * sp + rnd(i, 61)) % 1f)
        val x = rnd(i, 63) * w + sin(t * (0.35f + rnd(i, 64) * 0.5f) + i) * w * 0.035f
        val y = p * h
        val rad = (1.1f + rnd(i, 65) * 2.8f) * unit
        drawCircle(Color.White.copy(alpha = 0.34f + rnd(i, 66) * 0.5f), radius = rad, center = Offset(x, y))
    }
}

private fun DrawScope.drawDust(t: Float, w: Float, h: Float, unit: Float, primary: Color, secondary: Color) {
    for (i in 0 until 48) {
        val sp = 0.016f + rnd(i, 72) * 0.03f
        val p = ((t * sp + rnd(i, 71)) % 1f)
        val x = rnd(i, 73) * w + sin(t * 0.26f + i * 1.7f) * w * 0.045f
        val y = (1f - p) * h
        val rad = (1.2f + rnd(i, 74) * 2.4f) * unit
        val tw = 0.4f + 0.6f * (0.5f + 0.5f * sin(t * (0.7f + rnd(i, 75) * 1.2f) + i))
        val col = when (i % 3) { 0 -> primary; 1 -> secondary; else -> Color(0xFFFFF3D6) }
        softGlow(Offset(x, y), rad * 7f, col, 0.40f * tw)
        drawCircle(col.copy(alpha = 0.75f * tw), radius = rad, center = Offset(x, y))
    }
}

private fun DrawScope.drawEmber(t: Float, w: Float, h: Float, unit: Float) {
    for (i in 0 until 54) {
        val sp = 0.035f + rnd(i, 82) * 0.06f
        val p = ((t * sp + rnd(i, 81)) % 1f)
        val x = rnd(i, 83) * w + sin(t * 0.9f + i * 2.1f) * w * 0.03f * p
        val y = h * (1.02f - p * 0.95f)
        val rad = (1.0f + rnd(i, 84) * 2.4f) * unit
        val fade = (1f - p).coerceIn(0f, 1f)
        val flick = 0.55f + 0.45f * sin(t * (3f + rnd(i, 85) * 3f) + i)
        val col = if (i % 4 == 0) Color(0xFFFFD27A) else Color(0xFFFF8A3C)
        softGlow(Offset(x, y), rad * 8f, col, 0.55f * fade * flick)
        drawCircle(col.copy(alpha = 0.85f * fade * flick), radius = rad, center = Offset(x, y))
    }
}

private fun DrawScope.drawAurora(t: Float, w: Float, h: Float, primary: Color, secondary: Color) {
    val cols = listOf(primary, secondary, Color(0xFF8B5CF6))
    for (b in 0 until 3) {
        val baseY = h * (0.24f + b * 0.085f)
        val path = Path()
        val steps = 26
        for (i in 0..steps) {
            val fx = i / steps.toFloat()
            val x = fx * w
            val y = baseY +
                sin(fx * 4.4f + t * (0.36f + b * 0.11f) + b * 1.7f) * h * 0.048f +
                sin(fx * 9.2f + t * 0.55f + b * 0.8f) * h * 0.016f
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        val brush = Brush.horizontalGradient(
            0f to Color.Transparent,
            0.2f to cols[b].copy(alpha = 0.24f),
            0.5f to cols[b].copy(alpha = 0.42f),
            0.8f to cols[(b + 1) % 3].copy(alpha = 0.24f),
            1f to Color.Transparent
        )
        drawPath(path, brush = brush, style = Stroke(width = w * 0.070f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(path, brush = brush, style = Stroke(width = w * 0.020f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

private fun DrawScope.drawMatrix(t: Float, w: Float, h: Float, unit: Float) {
    val cols = 22
    val cw = w / cols
    for (i in 0 until cols) {
        val sp = 0.55f + rnd(i, 92) * 0.9f
        val p = ((t * sp * 0.20f + rnd(i, 91)) % 1.25f)
        val headY = p * h * 1.1f - h * 0.08f
        val seg = h * 0.022f
        for (k in 0 until 8) {
            val y = headY - k * seg
            if (y < -seg || y > h) continue
            val a = (1f - k / 8f)
            val col = if (k == 0) Color(0xFFE6FFF2).copy(alpha = 0.85f) else Color(0xFF34D399).copy(alpha = 0.55f * a)
            drawRect(color = col, topLeft = Offset(i * cw + cw * 0.32f, y), size = Size(cw * 0.34f, seg * 0.48f))
        }
    }
}

private fun DrawScope.drawBubble(t: Float, w: Float, h: Float, unit: Float) {
    for (i in 0 until 32) {
        val sp = 0.028f + rnd(i, 102) * 0.05f
        val p = ((t * sp + rnd(i, 101)) % 1f)
        val x = rnd(i, 103) * w + sin(t * 0.8f + i * 1.4f) * w * 0.025f
        val y = (1f - p) * h
        val rad = (1.6f + rnd(i, 104) * 8f) * unit
        val al = (0.20f + rnd(i, 105) * 0.35f) * (1f - p * 0.5f)
        drawCircle(Color(0xFFBFF3FF).copy(alpha = al * 0.35f), radius = rad, center = Offset(x, y))
        drawCircle(Color.White.copy(alpha = al), radius = rad, center = Offset(x, y), style = Stroke(width = (0.9f + rad * 0.06f)))
        drawCircle(Color.White.copy(alpha = al * 0.95f), radius = (rad * 0.22f).coerceAtLeast(0.8f), center = Offset(x - rad * 0.34f, y - rad * 0.34f))
    }
}

private fun DrawScope.drawFirefly(t: Float, w: Float, h: Float, unit: Float, primary: Color, secondary: Color) {
    for (i in 0 until 28) {
        val x = w * (0.05f + rnd(i, 111) * 0.9f) + sin(t * (0.4f + rnd(i, 112) * 0.4f) + i * 1.3f) * w * 0.06f
        val y = h * (0.22f + rnd(i, 113) * 0.72f) + cos(t * (0.32f + rnd(i, 114) * 0.35f) + i * 2.1f) * h * 0.035f
        val tw = (0.5f + 0.5f * sin(t * (1.1f + rnd(i, 115) * 1.6f) + i * 2.7f)).coerceIn(0f, 1f)
        val col = if (i % 3 == 0) primary else if (i % 3 == 1) Color(0xFFFDE68A) else secondary
        softGlow(Offset(x, y), (10f + tw * 12f) * unit, col, 0.25f + 0.55f * tw)
        drawCircle(Color.White.copy(alpha = 0.45f + 0.5f * tw), radius = 1.5f * unit, center = Offset(x, y))
    }
}
