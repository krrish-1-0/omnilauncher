package com.omnilauncher.app.ui.transitions

import androidx.compose.foundation.pager.PagerState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.util.lerp
import kotlin.math.PI
import kotlin.math.absoluteValue
import kotlin.math.sin

enum class PageTransitionType(val displayName: String, val description: String) {
    LIQUID_FLOW("Liquid Flow", "Spatial 3D arc with liquid scale, parallax drift, and silky fade"),
    NONE("None", "Standard flat horizontal slide"),
    DEPTH("Depth", "Incoming page rises smoothly from beneath"),
    CUBE("3D Cube", "Perspective 3D cube hinge rotation"),
    ZOOM_OUT("Zoom Out", "Pages shrink and glide with soft depth fade"),
    PARALLAX("Parallax", "Layered counter-scroll motion with depth"),
    STACK("Card Stack", "Pages peel away over the card below"),
    CAROUSEL("3D Carousel", "Curved 3D arc with gentle tilt & depth"),
    FLUID_SPRING("Fluid Spring", "Elastic scale, subtle tilt, and silky crossfade");

    companion object {
        fun fromName(raw: String?): PageTransitionType =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: LIQUID_FLOW
    }
}

fun Modifier.pagerPageTransition(
    pagerState: PagerState,
    page: Int,
    transitionType: String
): Modifier = pagerPageTransition(pagerState, page, PageTransitionType.fromName(transitionType))

fun Modifier.pagerPageTransition(
    pagerState: PagerState,
    page: Int,
    transitionType: PageTransitionType
): Modifier = this.graphicsLayer {
    val pageOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
    val absOffset = pageOffset.absoluteValue.coerceIn(0f, 1f)
    val eased = absOffset * absOffset * (3f - 2f * absOffset) // smoothstep
    val arc = sin(absOffset * PI).toFloat()
    val width = size.width

    translationX = 0f
    translationY = 0f
    scaleX = 1f
    scaleY = 1f
    rotationY = 0f
    rotationZ = 0f
    alpha = 1f
    cameraDistance = 14f * density
    transformOrigin = TransformOrigin.Center

    when (transitionType) {
        PageTransitionType.LIQUID_FLOW -> {
            cameraDistance = 20f * density
            val sc = lerp(1f, 0.89f, eased)
            scaleX = sc
            scaleY = sc
            rotationY = (-14f * pageOffset).coerceIn(-14f, 14f)
            translationX = -pageOffset * width * 0.14f
            translationY = lerp(0f, size.height * 0.022f, eased) - arc * (size.height * 0.01f)
            alpha = lerp(1f, 0.42f, eased)
        }

        PageTransitionType.NONE -> Unit

        PageTransitionType.DEPTH -> {
            if (pageOffset >= 0f) {
                val sc = lerp(1f, 0.92f, eased)
                scaleX = sc
                scaleY = sc
                alpha = lerp(1f, 0.58f, eased)
            } else {
                val sc = lerp(0.84f, 1f, 1f - eased)
                scaleX = sc
                scaleY = sc
                alpha = lerp(0.28f, 1f, 1f - eased)
                translationX = width * pageOffset * 0.58f
            }
        }

        PageTransitionType.CUBE -> {
            cameraDistance = 18f * density
            transformOrigin = if (pageOffset >= 0f) TransformOrigin(1f, 0.5f) else TransformOrigin(0f, 0.5f)
            rotationY = (-56f * pageOffset).coerceIn(-56f, 56f)
            val sc = lerp(1f, 0.94f, eased)
            scaleX = sc
            scaleY = sc
            alpha = lerp(1f, 0.40f, eased)
        }

        PageTransitionType.ZOOM_OUT -> {
            val sc = lerp(1f, 0.85f, eased)
            scaleX = sc
            scaleY = sc
            translationY = lerp(0f, size.height * 0.025f, eased)
            alpha = lerp(1f, 0.48f, eased)
        }

        PageTransitionType.PARALLAX -> {
            val sc = lerp(1f, 0.92f, eased)
            scaleX = sc
            scaleY = sc
            alpha = lerp(1f, 0.56f, eased)
            translationX = -pageOffset * width * 0.28f
        }

        PageTransitionType.STACK -> {
            if (pageOffset >= 0f) {
                alpha = lerp(1f, 0.88f, eased)
                translationX = -pageOffset * width * 0.06f
            } else {
                translationX = width * pageOffset * 0.86f
                val sc = lerp(0.86f, 1f, 1f - eased)
                scaleX = sc
                scaleY = sc
                alpha = lerp(0.35f, 1f, 1f - eased)
            }
        }

        PageTransitionType.CAROUSEL -> {
            cameraDistance = 18f * density
            val sc = lerp(1f, 0.84f, eased)
            scaleX = sc
            scaleY = sc
            rotationY = (-24f * pageOffset).coerceIn(-24f, 24f)
            translationY = lerp(0f, size.height * 0.035f, eased)
            alpha = lerp(1f, 0.50f, eased)
        }

        PageTransitionType.FLUID_SPRING -> {
            val sc = lerp(1f, 0.90f, eased)
            scaleX = sc
            scaleY = sc
            rotationZ = (-3.2f * pageOffset).coerceIn(-3.2f, 3.2f)
            translationY = lerp(0f, size.height * 0.02f, eased)
            alpha = lerp(1f, 0.55f, eased)
        }
    }
}
