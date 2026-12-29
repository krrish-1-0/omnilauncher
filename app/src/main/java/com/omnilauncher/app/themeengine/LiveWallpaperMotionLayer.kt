package com.omnilauncher.app.themeengine

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.omnilauncher.app.data.prefs.LauncherPreferences
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class WallpaperMotionMode(val id: String, val label: String) {
    OFF("OFF", "Static"),
    CINEMA_KEN_BURNS("CINEMA_KEN_BURNS", "Cinema Pan"),
    COSMIC_STARDUST("COSMIC_STARDUST", "Stardust"),
    FLOATING_EMBERS("FLOATING_EMBERS", "Embers"),
    AURORA_BREATH("AURORA_BREATH", "Aurora"),
    SUBTLE_PULSE("SUBTLE_PULSE", "Breath");

    companion object {
        fun fromId(raw: String?): WallpaperMotionMode {
            val normalized = LauncherPreferences.normalizeWallpaperAnimationMode(raw)
            return entries.firstOrNull { it.id == normalized } ?: CINEMA_KEN_BURNS
        }
    }
}

private data class MotionParticle(
    val xFrac: Float,
    val yFrac: Float,
    val radiusDp: Float,
    val speed: Float,
    val phase: Float,
    val alpha: Float
)

/**
 * Lightweight, lifecycle-aware, draw-phase 60fps live wallpaper motion engine.
 * Animates ANY static, bundled 4K, gallery-imported, or URL-downloaded wallpaper
 * using GPU graphicsLayer transforms and zero-allocation Canvas particle/aurora passes.
 */
@Composable
fun LiveWallpaperMotionLayer(
    modeId: String,
    accentColor: Color,
    secondaryColor: Color,
    reducedMotion: Boolean = false,
    speedMultiplier: Float = 1f,
    modifier: Modifier = Modifier,
    wallpaperContent: @Composable BoxScope.() -> Unit
) {
    val mode = remember(modeId) { WallpaperMotionMode.fromId(modeId) }
    val lifecycleOwner = LocalLifecycleOwner.current
    var isResumed by remember { mutableStateOf(true) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isResumed = true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> isResumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val shouldAnimate = !reducedMotion && isResumed && mode != WallpaperMotionMode.OFF
    var timeSec by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(shouldAnimate, mode, speedMultiplier) {
        if (!shouldAnimate) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    timeSec = (timeSec + dt * speedMultiplier.coerceIn(0.4f, 2f)) % 3600f
                }
                lastNanos = now
            }
        }
    }

    val particles = remember {
        List(38) { i ->
            val seed = (i * 7919 + 104729) % 1000
            val seed2 = (i * 3571 + 49157) % 1000
            MotionParticle(
                xFrac = seed / 1000f,
                yFrac = seed2 / 1000f,
                radiusDp = 1.1f + (i % 5) * 0.55f,
                speed = 0.018f + (i % 7) * 0.008f,
                phase = (i * 0.63f) % (2f * PI.toFloat()),
                alpha = 0.25f + (i % 4) * 0.16f
            )
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Wallpaper image layer with GPU draw-phase Ken Burns / Breath transform
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    if (!shouldAnimate) return@graphicsLayer
                    when (mode) {
                        WallpaperMotionMode.CINEMA_KEN_BURNS -> {
                            val zoom = 1.06f + 0.045f * (0.5f + 0.5f * sin(timeSec * 0.22f))
                            val panX = sin(timeSec * 0.17f) * size.width * 0.022f
                            val panY = cos(timeSec * 0.13f) * size.height * 0.016f
                            scaleX = zoom
                            scaleY = zoom
                            translationX = panX
                            translationY = panY
                        }
                        WallpaperMotionMode.SUBTLE_PULSE -> {
                            val pulse = 1.02f + 0.028f * (0.5f + 0.5f * sin(timeSec * 0.55f))
                            scaleX = pulse
                            scaleY = pulse
                        }
                        WallpaperMotionMode.COSMIC_STARDUST,
                        WallpaperMotionMode.FLOATING_EMBERS,
                        WallpaperMotionMode.AURORA_BREATH -> {
                            val drift = 1.03f + 0.018f * (0.5f + 0.5f * sin(timeSec * 0.25f))
                            scaleX = drift
                            scaleY = drift
                        }
                        WallpaperMotionMode.OFF -> Unit
                    }
                },
            content = wallpaperContent
        )

        // Overlay particle / aurora canvas pass (draw-phase only, zero recomposition)
        if (shouldAnimate && mode != WallpaperMotionMode.CINEMA_KEN_BURNS) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                when (mode) {
                    WallpaperMotionMode.COSMIC_STARDUST -> {
                        particles.forEach { p ->
                            val y = ((p.yFrac - timeSec * p.speed * 0.45f) % 1f + 1f) % 1f
                            val x = ((p.xFrac + sin(timeSec * 0.5f + p.phase) * 0.015f) % 1f + 1f) % 1f
                            val twinkle = 0.35f + 0.65f * (0.5f + 0.5f * sin(timeSec * 1.8f + p.phase))
                            val r = p.radiusDp * density
                            drawCircle(
                                color = Color.White.copy(alpha = (p.alpha * twinkle).coerceIn(0f, 0.9f)),
                                radius = r,
                                center = Offset(x * w, y * h)
                            )
                            if (r > 2.2f * density) {
                                drawCircle(
                                    color = accentColor.copy(alpha = (p.alpha * twinkle * 0.32f).coerceIn(0f, 0.4f)),
                                    radius = r * 2.8f,
                                    center = Offset(x * w, y * h),
                                    blendMode = BlendMode.Screen
                                )
                            }
                        }
                    }
                    WallpaperMotionMode.FLOATING_EMBERS -> {
                        val emberCore = Color(0xFFFFB454)
                        val emberGlow = Color(0xFFFF5E3A)
                        particles.take(30).forEach { p ->
                            val y = ((p.yFrac - timeSec * p.speed * 1.35f) % 1f + 1f) % 1f
                            val sway = sin(timeSec * 1.1f + p.phase) * 0.028f
                            val x = ((p.xFrac + sway) % 1f + 1f) % 1f
                            val fadeEdge = (sin(y * PI.toFloat())).coerceIn(0f, 1f)
                            val r = p.radiusDp * density
                            drawCircle(
                                color = emberGlow.copy(alpha = (p.alpha * fadeEdge * 0.42f).coerceIn(0f, 0.5f)),
                                radius = r * 3.1f,
                                center = Offset(x * w, y * h),
                                blendMode = BlendMode.Screen
                            )
                            drawCircle(
                                color = emberCore.copy(alpha = (p.alpha * fadeEdge * 0.95f).coerceIn(0f, 0.95f)),
                                radius = r,
                                center = Offset(x * w, y * h)
                            )
                        }
                    }
                    WallpaperMotionMode.AURORA_BREATH -> {
                        val cx1 = w * (0.28f + 0.22f * sin(timeSec * 0.24f))
                        val cy1 = h * (0.24f + 0.09f * cos(timeSec * 0.19f))
                        val cx2 = w * (0.72f + 0.20f * cos(timeSec * 0.21f))
                        val cy2 = h * (0.68f + 0.10f * sin(timeSec * 0.16f))
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(accentColor.copy(alpha = 0.26f), Color.Transparent),
                                center = Offset(cx1, cy1),
                                radius = w * 0.85f
                            ),
                            center = Offset(cx1, cy1),
                            radius = w * 0.85f,
                            blendMode = BlendMode.Screen
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(secondaryColor.copy(alpha = 0.22f), Color.Transparent),
                                center = Offset(cx2, cy2),
                                radius = w * 0.80f
                            ),
                            center = Offset(cx2, cy2),
                            radius = w * 0.80f,
                            blendMode = BlendMode.Screen
                        )
                    }
                    WallpaperMotionMode.SUBTLE_PULSE -> {
                        val glowAlpha = 0.05f + 0.10f * (0.5f + 0.5f * sin(timeSec * 0.55f))
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(accentColor.copy(alpha = glowAlpha), Color.Transparent),
                                center = Offset(w * 0.5f, h * 0.36f),
                                radius = w * 0.9f
                            ),
                            center = Offset(w * 0.5f, h * 0.36f),
                            radius = w * 0.9f,
                            blendMode = BlendMode.Screen
                        )
                    }
                    else -> Unit
                }
            }
        }
    }
}
