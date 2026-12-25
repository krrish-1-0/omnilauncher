package com.omnilauncher.app.ui.transitions

import androidx.compose.foundation.pager.PagerState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.util.lerp
import kotlin.math.absoluteValue

enum class PageTransitionType(val displayName: String, val description: String) {
    NONE("None", "Standard flat horizontal slide"),
    DEPTH("Depth", "Incoming page rises cleanly from beneath"),
    CUBE("3D Cube", "Perspective 3D cube hinge rotation"),
    ZOOM_OUT("Zoom Out", "Pages gently shrink and fade while gliding"),
    PARALLAX("Parallax", "Layered counter-scroll motion"),
    STACK("Card Stack", "Pages peel away over the stacked card below");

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
    val width = size.width

    translationX = 0f
    translationY = 0f
    scaleX = 1f
    scaleY = 1f
    rotationY = 0f
    alpha = 1f
    cameraDistance = 8f * density
    transformOrigin = TransformOrigin.Center

    when (transitionType) {
        PageTransitionType.NONE -> Unit
        PageTransitionType.DEPTH -> {
            if (pageOffset >= 0f) {
                val sc = lerp(1f, 0.94f, absOffset)
                scaleX = sc; scaleY = sc; alpha = lerp(1f, 0.65f, absOffset)
            } else {
                val sc = lerp(0.86f, 1f, 1f - absOffset)
                scaleX = sc; scaleY = sc; alpha = lerp(0.35f, 1f, 1f - absOffset)
                translationX = width * pageOffset * 0.55f
            }
        }
        PageTransitionType.CUBE -> {
            cameraDistance = 14f * density
            transformOrigin = if (pageOffset >= 0f) TransformOrigin(1f, 0.5f) else TransformOrigin(0f, 0.5f)
            rotationY = (-65f * pageOffset).coerceIn(-65f, 65f)
            alpha = lerp(1f, 0.45f, absOffset)
        }
        PageTransitionType.ZOOM_OUT -> {
            val sc = lerp(1f, 0.86f, absOffset)
            scaleX = sc; scaleY = sc; alpha = lerp(1f, 0.55f, absOffset)
        }
        PageTransitionType.PARALLAX -> {
            val sc = lerp(1f, 0.93f, absOffset)
            scaleX = sc; scaleY = sc; alpha = lerp(1f, 0.60f, absOffset)
            translationX = -pageOffset * width * 0.28f
        }
        PageTransitionType.STACK -> {
            if (pageOffset >= 0f) {
                alpha = lerp(1f, 0.85f, absOffset)
            } else {
                translationX = width * pageOffset * 0.85f
                val sc = lerp(0.88f, 1f, 1f - absOffset)
                scaleX = sc; scaleY = sc; alpha = lerp(0.4f, 1f, 1f - absOffset)
            }
        }
    }
}
