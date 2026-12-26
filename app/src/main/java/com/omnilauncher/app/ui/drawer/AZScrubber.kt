package com.omnilauncher.app.ui.drawer

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnilauncher.app.ui.design.LocalOmniTokens
import com.omnilauncher.app.ui.design.OmniMotion
import com.omnilauncher.app.ui.design.omniGlassSurface
import kotlin.math.abs

private val ALPHABET = ('A'..'Z').toList() + '#'

@Composable
fun AZScrubber(
    onLetterSelected: (Char) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalOmniTokens.current
    val haptic = LocalHapticFeedback.current
    val currentOnLetterSelected by rememberUpdatedState(onLetterSelected)
    var heightPx by remember { mutableIntStateOf(1) }
    var activeIndex by remember { mutableIntStateOf(-1) }
    val activeLetter = ALPHABET.getOrNull(activeIndex)

    fun selectAtY(y: Float) {
        val ratio = (y / heightPx.coerceAtLeast(1)).coerceIn(0f, 0.999f)
        val idx = (ratio * ALPHABET.size).toInt().coerceIn(0, ALPHABET.lastIndex)
        if (idx != activeIndex) {
            activeIndex = idx
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            currentOnLetterSelected(ALPHABET[idx])
        }
    }

    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        AnimatedVisibility(
            visible = activeLetter != null,
            enter = scaleIn(OmniMotion.bouncyTapSpring(), initialScale = 0.72f) + fadeIn(),
            exit = scaleOut(targetScale = 0.78f) + fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .padding(end = 12.dp)
                    .size(54.dp)
                    .omniGlassSurface(shape = CircleShape, strong = true, accentBorder = true),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = activeLetter?.toString().orEmpty(),
                    color = tokens.colors.accent,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 22.sp
                )
            }
        }

        Column(
            modifier = Modifier
                .width(28.dp)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(tokens.colors.surfaceGlass.copy(alpha = if (activeIndex >= 0) 0.55f else 0.20f))
                .padding(vertical = 4.dp)
                .onSizeChanged { heightPx = it.height.coerceAtLeast(1) }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        selectAtY(down.position.y)
                        do {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull() ?: break
                            if (change.pressed) {
                                selectAtY(change.position.y)
                                change.consume()
                            }
                        } while (event.changes.any { it.pressed })
                        activeIndex = -1
                    }
                },
            verticalArrangement = Arrangement.SpaceEvenly,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ALPHABET.forEachIndexed { idx, ch ->
                val dist = if (activeIndex >= 0) abs(idx - activeIndex) else 99
                val waveShift by animateFloatAsState(
                    targetValue = when {
                        tokens.motion.reducedMotion || activeIndex < 0 -> 0f
                        dist == 0 -> -10f
                        dist == 1 -> -6f
                        dist == 2 -> -2.5f
                        else -> 0f
                    },
                    animationSpec = OmniMotion.snappySpring(),
                    label = "azWave"
                )
                val isSelected = idx == activeIndex
                Text(
                    text = ch.toString(),
                    color = if (isSelected) tokens.colors.accent else tokens.colors.textSecondary.copy(alpha = 0.85f),
                    fontSize = if (isSelected) 12.sp else 9.5.sp,
                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                    modifier = Modifier.graphicsLayer {
                        translationX = waveShift * density
                    }
                )
            }
        }
    }
}
