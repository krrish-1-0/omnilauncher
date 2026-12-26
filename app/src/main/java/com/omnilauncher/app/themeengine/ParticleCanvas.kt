package com.omnilauncher.app.themeengine

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.omnilauncher.app.ui.design.LocalOmniTokens
import kotlinx.coroutines.isActive
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

private class CosmicParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val radius: Float,
    val phase: Float,
    val useSecondary: Boolean
)

@Composable
fun ParticleCanvas(
    modifier: Modifier = Modifier,
    particleCount: Int = 56
) {
    val theme = LocalOmniTheme.current
    val tokens = LocalOmniTokens.current
    val effect = theme.config.backgroundEffect
    val showParticles = effect.interactiveParticles || effect.type.equals("PARTICLES", ignoreCase = true)
    val showHudGrid = effect.assetName.contains("hud", ignoreCase = true)

    if ((!showParticles && !showHudGrid) || tokens.motion.reducedMotion) return

    val particles = remember(particleCount) {
        val rng = Random(42)
        List(particleCount) {
            CosmicParticle(
                x = rng.nextFloat(),
                y = rng.nextFloat(),
                vx = (rng.nextFloat() - 0.5f) * 0.0018f,
                vy = (rng.nextFloat() - 0.5f) * 0.0018f,
                radius = rng.nextFloat() * 3.5f + 1.5f,
                phase = rng.nextFloat() * 6.283f,
                useSecondary = rng.nextFloat() > 0.72f
            )
        }
    }

    var isResumed by remember { mutableStateOf(true) }
    LifecycleResumeEffect(Unit) {
        isResumed = true
        onPauseOrDispose { isResumed = false }
    }

    var touchPoint by remember { mutableStateOf<Offset?>(null) }
    var frameTick by remember { mutableLongStateOf(0L) }

    LaunchedEffect(showParticles, showHudGrid, isResumed) {
        if (!isResumed) return@LaunchedEffect
        while (isActive) {
            withFrameNanos { nanos ->
                frameTick = nanos
                if (showParticles) {
                    for (p in particles) {
                        p.x += p.vx
                        p.y += p.vy
                        if (p.x < 0f) p.x += 1f else if (p.x > 1f) p.x -= 1f
                        if (p.y < 0f) p.y += 1f else if (p.y > 1f) p.y -= 1f
                    }
                }
            }
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(showParticles) {
                if (!showParticles) return@pointerInput
                detectDragGestures(
                    onDragStart = { touchPoint = it },
                    onDragEnd = { touchPoint = null },
                    onDragCancel = { touchPoint = null },
                    onDrag = { change, _ -> touchPoint = change.position }
                )
            }
    ) {
        val timeSec = (frameTick % 60_000_000_000L) / 1_000_000_000f
        val primary = theme.primaryAccentColor
        val secondary = theme.secondaryAccentColor

        if (showHudGrid) {
            val step = 64f
            val pulseAlpha = 0.05f + 0.04f * ((sin(timeSec * 1.4f) + 1f) * 0.5f)
            val gridColor = primary.copy(alpha = pulseAlpha)
            var x = 0f
            while (x < size.width) {
                drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                x += step
            }
            var y = 0f
            while (y < size.height) {
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                y += step
            }
            drawCircle(
                color = primary.copy(alpha = pulseAlpha * 2f),
                radius = size.minDimension * 0.42f,
                center = Offset(size.width * 0.5f, size.height * 0.22f),
                style = Stroke(width = 1.5f)
            )
        }

        if (showParticles) {
            val pointer = touchPoint
            for (p in particles) {
                var px = p.x * size.width
                var py = p.y * size.height

                if (pointer != null) {
                    val dx = px - pointer.x
                    val dy = py - pointer.y
                    val dist = hypot(dx, dy).coerceAtLeast(1f)
                    if (dist < 280f) {
                        val swirl = (1f - dist / 280f) * 32f
                        px += (-dy / dist) * swirl + cos(timeSec + p.phase) * 6f
                        py += (dx / dist) * swirl + sin(timeSec + p.phase) * 6f
                    }
                }

                val c = if (p.useSecondary) secondary else primary
                val alpha = 0.35f + 0.45f * ((sin(timeSec * 2.1f + p.phase) + 1f) * 0.5f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(c.copy(alpha = alpha), Color.Transparent),
                        center = Offset(px, py),
                        radius = p.radius * 4.5f
                    ),
                    radius = p.radius * 4.5f,
                    center = Offset(px, py)
                )
                drawCircle(color = c.copy(alpha = alpha.coerceAtMost(0.9f)), radius = p.radius, center = Offset(px, py))
            }
        }
    }
}
