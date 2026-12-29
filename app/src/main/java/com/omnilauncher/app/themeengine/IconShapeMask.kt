package com.omnilauncher.app.themeengine

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object IconShapeMask {
    const val CIRCLE = "CIRCLE"
    const val SQUIRCLE = "SQUIRCLE"
    const val ROUNDED_SQUARE = "ROUNDED_SQUARE"
    const val HEXAGON = "HEXAGON"
    const val SHIELD = "SHIELD"
    const val TEARDROP = "TEARDROP"
    const val CHAMFER = "CHAMFER"
    const val OCTAGON = "OCTAGON"
    const val DIAMOND = "DIAMOND"
    const val STAR = "STAR"
    const val LEAF = "LEAF"

    val ALL = listOf(SQUIRCLE, CHAMFER, CIRCLE, ROUNDED_SQUARE, HEXAGON, SHIELD, TEARDROP, OCTAGON, DIAMOND, STAR, LEAF)

    private fun polygonShape(sides: Int, startDeg: Double, innerRatio: Float = 0f): Shape = GenericShape { size, _ ->
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = minOf(cx, cy)
        val count = if (innerRatio > 0f) sides * 2 else sides
        for (i in 0 until count) {
            val angle = Math.toRadians(startDeg + i * (360.0 / count))
            val rr = if (innerRatio > 0f && i % 2 == 1) r * innerRatio else r
            val x = cx + (rr * cos(angle)).toFloat()
            val y = cy + (rr * sin(angle)).toFloat()
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }

    val ChamferShape: Shape = GenericShape { size, _ ->
        val w = size.width
        val h = size.height
        val c = minOf(w, h) * 0.22f
        moveTo(c, 0f)
        lineTo(w - c, 0f)
        lineTo(w, c)
        lineTo(w, h - c)
        lineTo(w - c, h)
        lineTo(c, h)
        lineTo(0f, h - c)
        lineTo(0f, c)
        close()
    }

    val OctagonShape: Shape = polygonShape(8, 22.5)
    val DiamondShape: Shape = polygonShape(4, -90.0)
    val StarShape: Shape = polygonShape(5, -90.0, 0.48f)

    val LeafShape: Shape = GenericShape { size, _ ->
        val w = size.width
        val h = size.height
        moveTo(w * 0.5f, 0f)
        cubicTo(w * 0.94f, h * 0.12f, w, h * 0.64f, w * 0.5f, h)
        cubicTo(w * 0.08f, h * 0.74f, w * 0.02f, h * 0.24f, w * 0.5f, 0f)
        close()
    }

    val SquircleShape: Shape = GenericShape { size, _ ->
        val w = size.width
        val h = size.height
        val c = 0.14f
        moveTo(w * 0.5f, 0f)
        cubicTo(w * (1f - c), 0f, w, h * c, w, h * 0.5f)
        cubicTo(w, h * (1f - c), w * (1f - c), h, w * 0.5f, h)
        cubicTo(w * c, h, 0f, h * (1f - c), 0f, h * 0.5f)
        cubicTo(0f, h * c, w * c, 0f, w * 0.5f, 0f)
        close()
    }

    val HexagonShape: Shape = GenericShape { size, _ ->
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = minOf(cx, cy)
        for (i in 0 until 6) {
            val angle = (PI / 3.0) * i - (PI / 2.0)
            val x = cx + (r * cos(angle)).toFloat()
            val y = cy + (r * sin(angle)).toFloat()
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }

    val ShieldShape: Shape = GenericShape { size, _ ->
        val w = size.width
        val h = size.height
        moveTo(w * 0.5f, 0f)
        lineTo(w * 0.94f, h * 0.16f)
        lineTo(w * 0.88f, h * 0.60f)
        quadraticTo(w * 0.78f, h * 0.86f, w * 0.5f, h)
        quadraticTo(w * 0.22f, h * 0.86f, w * 0.12f, h * 0.60f)
        lineTo(w * 0.06f, h * 0.16f)
        close()
    }

    val TeardropShape: Shape = RoundedCornerShape(
        topStartPercent = 50,
        topEndPercent = 50,
        bottomStartPercent = 50,
        bottomEndPercent = 14
    )
}

fun resolveIconShapeMask(name: String?): Shape = when (name?.uppercase()) {
    IconShapeMask.CIRCLE -> CircleShape
    IconShapeMask.ROUNDED_SQUARE -> RoundedCornerShape(14.dp)
    IconShapeMask.HEXAGON -> IconShapeMask.HexagonShape
    IconShapeMask.SHIELD -> IconShapeMask.ShieldShape
    IconShapeMask.TEARDROP -> IconShapeMask.TeardropShape
    IconShapeMask.CHAMFER -> IconShapeMask.ChamferShape
    IconShapeMask.OCTAGON -> IconShapeMask.OctagonShape
    IconShapeMask.DIAMOND -> IconShapeMask.DiamondShape
    IconShapeMask.STAR -> IconShapeMask.StarShape
    IconShapeMask.LEAF -> IconShapeMask.LeafShape
    else -> IconShapeMask.SquircleShape
}
