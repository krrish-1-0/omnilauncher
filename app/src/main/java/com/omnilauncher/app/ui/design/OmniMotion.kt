package com.omnilauncher.app.ui.design

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Centralized flagship motion physics & reusable animation modifiers for OmniLauncher.
 * All springs and durations honor [LocalOmniTokens.current.motion.reducedMotion].
 */
object OmniMotion {
    val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
    val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)
    val StandardCurve = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)

    fun <T> snappySpring() = spring<T>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium
    )

    fun <T> fluidSpring() = spring<T>(
        dampingRatio = 0.82f,
        stiffness = 380f
    )

    fun <T> bouncyTapSpring() = spring<T>(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessMediumLow
    )

    fun <T> modalSpring() = spring<T>(
        dampingRatio = 0.84f,
        stiffness = 420f
    )
}

/**
 * Smooth staggered entrance animation for grid tiles, cards, or list rows.
 * Instantly settles when [OmniMotionTokens.reducedMotion] is enabled.
 */
fun Modifier.omniStaggeredEntrance(
    index: Int,
    maxStaggerItems: Int = 12,
    stepDelayMs: Long = 22L,
    slideOffsetPx: Float = 24f
): Modifier = composed {
    val tokens = LocalOmniTokens.current
    if (tokens.motion.reducedMotion) return@composed this

    val clampedIdx = index.coerceIn(0, maxStaggerItems)
    val alphaAnim = remember { Animatable(0f) }
    val offsetAnim = remember { Animatable(slideOffsetPx) }
    val scaleAnim = remember { Animatable(0.95f) }

    LaunchedEffect(Unit) {
        if (clampedIdx > 0) delay(clampedIdx * stepDelayMs)
        launch { alphaAnim.animateTo(1f, tween(220, easing = FastOutSlowInEasing)) }
        launch { offsetAnim.animateTo(0f, OmniMotion.fluidSpring()) }
        launch { scaleAnim.animateTo(1f, OmniMotion.fluidSpring()) }
    }

    this.graphicsLayer {
        alpha = alphaAnim.value
        translationY = offsetAnim.value
        scaleX = scaleAnim.value
        scaleY = scaleAnim.value
    }
}

/**
 * Subtle tactile edit-mode jiggle animation for Home grid tiles while rearranging.
 * Automatically disabled when [OmniMotionTokens.reducedMotion] is enabled or [enabled] is false.
 */
fun Modifier.omniEditJiggle(
    enabled: Boolean,
    seed: Int = 0
): Modifier = composed {
    val tokens = LocalOmniTokens.current
    if (!enabled || tokens.motion.reducedMotion) return@composed this

    val infinite = rememberInfiniteTransition(label = "editJiggle")
    val direction = if (seed % 2 == 0) 1f else -1f
    val duration = 155 + (seed % 4) * 14
    val angle by infinite.animateFloat(
        initialValue = -1.15f * direction,
        targetValue = 1.15f * direction,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = duration, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "jiggleAngle"
    )

    this.graphicsLayer {
        rotationZ = angle
    }
}
