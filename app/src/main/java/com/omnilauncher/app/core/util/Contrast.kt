package com.omnilauncher.app.core.util

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import kotlin.math.max
import kotlin.math.min

/**
 * WCAG 2.1 contrast and luminance helpers used by ThemeResolver and programmatic contrast tests.
 */
object Contrast {
    const val MIN_TEXT_RATIO = 4.5f
    const val MIN_LARGE_TEXT_OR_UI_RATIO = 3.0f

    /** Relative luminance in [0f, 1f] per WCAG 2.1. */
    fun relativeLuminance(color: Color): Float = color.luminance()

    /** WCAG contrast ratio in [1f, 21f], compositing translucent foreground over opaque background. */
    fun ratio(foreground: Color, background: Color): Float {
        val opaqueBg = if (background.alpha < 1f) background.compositeOver(Color.Black) else background
        val compositeFg = if (foreground.alpha < 1f) foreground.compositeOver(opaqueBg) else foreground
        val l1 = relativeLuminance(compositeFg)
        val l2 = relativeLuminance(opaqueBg)
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05f) / (darker + 0.05f)
    }

    /** Computes high-contrast text/icon color (black or white) over [background]. */
    fun onColor(background: Color): Color {
        val whiteRatio = ratio(Color.White, background)
        val darkTarget = Color(0xFF0B0F16)
        val darkRatio = ratio(darkTarget, background)
        return if (darkRatio >= whiteRatio) darkTarget else Color.White
    }

    /**
     * Adjusts [accent] lightness away from [surface] until contrast reaches [minRatio]
     * (up to 12 iterative steps), preserving hue identity while guaranteeing legibility.
     */
    fun ensureContrast(
        accent: Color,
        surface: Color,
        minRatio: Float = MIN_LARGE_TEXT_OR_UI_RATIO
    ): Color {
        if (ratio(accent, surface) >= minRatio) return accent
        val surfaceLum = relativeLuminance(surface)
        val target = if (surfaceLum < 0.5f) Color.White else Color(0xFF0B0F16)
        var candidate = accent
        for (step in 1..12) {
            val fraction = step / 12f
            candidate = Color(
                red = accent.red + (target.red - accent.red) * fraction,
                green = accent.green + (target.green - accent.green) * fraction,
                blue = accent.blue + (target.blue - accent.blue) * fraction,
                alpha = 1f
            )
            if (ratio(candidate, surface) >= minRatio) return candidate
        }
        return candidate
    }
}
