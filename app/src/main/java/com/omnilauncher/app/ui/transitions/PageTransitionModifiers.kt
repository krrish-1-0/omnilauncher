package com.omnilauncher.app.ui.transitions

import androidx.compose.foundation.pager.PagerState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.util.lerp
import kotlin.math.absoluteValue

enum class PageTransitionType(val displayName: String, val description: String) {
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
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: DEPTH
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
    val width = size.width

    translationX = 0f
    translationY = 0f
    scaleX = 1f
    scaleY = 1f
    rotationY = 0f
    rotationZ = 0f
    alpha = 1f
    cameraDistance = 12f * density
    transformOrigin = TransformOrigin.Center

    when (transitionType) {
        PageTransitionType.NONE -> Unit

        PageTransitionType.DEPTH -> {
            if (pageOffset >= 0f) {
                val sc = lerp(1f, 0.93f, eased)
                scaleX = sc
                scaleY = sc
                alpha = lerp(1f, 0.62f, eased)
            } else {
                val sc = lerp(0.84f, 1f, 1f - eased)
                scaleX = sc
                scaleY = sc
                alpha = lerp(0.30f, 1f, 1f - eased)
                translationX = width * pageOffset * 0.58f
            }
        }

        PageTransitionType.CUBE -> {
            cameraDistance = 16f * density
            transformOrigin = if (pageOffset >= 0f) TransformOrigin(1f, 0.5f) else TransformOrigin(0f, 0.5f)
            rotationY = (-58f * pageOffset).coerceIn(-58f, 58f)
            val sc = lerp(1f, 0.95f, eased)
            scaleX = sc
            scaleY = sc
            alpha = lerp(1f, 0.42f, eased)
        }

        PageTransitionType.ZOOM_OUT -> {
            val sc = lerp(1f, 0.85f, eased)
            scaleX = sc
            scaleY = sc
            translationY = lerp(0f, size.height * 0.025f, eased)
            alpha = lerp(1f, 0.50f, eased)
        }

        PageTransitionType.PARALLAX -> {
            val sc = lerp(1f, 0.92f, eased)
            scaleX = sc
            scaleY = sc
            alpha = lerp(1f, 0.58f, eased)
            translationX = -pageOffset * width * 0.26f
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
            alpha = lerp(1f, 0.52f, eased)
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
