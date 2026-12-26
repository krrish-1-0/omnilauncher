package com.omnilauncher.app.ui.gestures

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnilauncher.app.ui.design.LocalOmniTokens
import com.omnilauncher.app.ui.design.omniGlassSurface
import com.omnilauncher.app.ui.design.omniPressScale
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

enum class RadialQuickAction(val label: String, val icon: ImageVector) {
    CAMERA("Camera", Icons.Rounded.CameraAlt),
    NOTES("Notes", Icons.Rounded.EditNote),
    SEARCH("Search", Icons.Rounded.Search),
    FAVORITES("Favorites", Icons.Rounded.Star),
    SHORTCUTS("Layout", Icons.Rounded.Bolt),
    VOICE("Voice", Icons.Rounded.Mic)
}

@Composable
fun EdgeRadialWheel(
    side: String = "RIGHT",
    onActionSelected: (RadialQuickAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalOmniTokens.current
    val haptic = LocalHapticFeedback.current
    var isOpen by remember { mutableStateOf(false) }
    val isRight = !side.equals("LEFT", ignoreCase = true)

    val handleAlpha by animateFloatAsState(
        targetValue = if (isOpen) 0f else 0.55f,
        animationSpec = tween(220),
        label = "edgeHandleAlpha"
    )

    Box(modifier = modifier.fillMaxSize()) {
        // Subtle tactile edge handle with system gesture exclusion
        Box(
            modifier = Modifier
                .align(if (isRight) Alignment.CenterEnd else Alignment.CenterStart)
                .width(24.dp)
                .height(148.dp)
                .systemGestureExclusion()
                .pointerInput(isRight) {
                    detectHorizontalDragGestures { _, dragAmount ->
                        if (!isOpen && ((isRight && dragAmount < -14f) || (!isRight && dragAmount > 14f))) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            isOpen = true
                        }
                    }
                },
            contentAlignment = if (isRight) Alignment.CenterEnd else Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .padding(horizontal = 3.dp)
                    .width(4.dp)
                    .height(54.dp)
                    .graphicsLayer { alpha = handleAlpha }
                    .clip(CircleShape)
                    .background(tokens.colors.accent.copy(alpha = 0.72f))
            )
        }

        AnimatedVisibility(
            visible = isOpen,
            enter = fadeIn(tween(if (tokens.motion.reducedMotion) 80 else 180)),
            exit = fadeOut(tween(if (tokens.motion.reducedMotion) 80 else 150))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(tokens.colors.scrim)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { isOpen = false }
                    ),
                contentAlignment = if (isRight) Alignment.CenterEnd else Alignment.CenterStart
            ) {
                val actions = RadialQuickAction.entries
                val radiusPx = with(LocalDensity.current) { 114.dp.toPx() }
                val edgeInsetPx = with(LocalDensity.current) { 26.dp.toPx() }

                actions.forEachIndexed { idx, action ->
                    val fraction = idx.toFloat() / (actions.size - 1).coerceAtLeast(1)
                    val angleDeg = if (isRight) 115.0 + fraction * 130.0 else -65.0 + fraction * 130.0
                    val rad = angleDeg * PI / 180.0

                    val progress = remember { Animatable(if (tokens.motion.reducedMotion) 1f else 0f) }
                    LaunchedEffect(Unit) {
                        if (!tokens.motion.reducedMotion) {
                            delay(idx * 28L)
                            progress.animateTo(
                                targetValue = 1f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            )
                        }
                    }

                    val p = progress.value
                    val ox = (cos(rad) * radiusPx * p).roundToInt() +
                        if (isRight) -edgeInsetPx.roundToInt() else edgeInsetPx.roundToInt()
                    val oy = (sin(rad) * radiusPx * p).roundToInt()

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .offset { IntOffset(ox, oy) }
                            .graphicsLayer {
                                val sc = 0.55f + 0.45f * p
                                scaleX = sc
                                scaleY = sc
                                alpha = p.coerceIn(0f, 1f)
                            }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .shadow(10.dp, CircleShape)
                                .omniGlassSurface(
                                    shape = CircleShape,
                                    strong = true,
                                    borderWidth = 1.2.dp,
                                    accentBorder = true
                                )
                                .omniPressScale(0.90f) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    isOpen = false
                                    onActionSelected(action)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = action.icon,
                                contentDescription = action.label,
                                tint = tokens.colors.accent,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(tokens.colors.surfaceSolid.copy(alpha = 0.88f))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = action.label,
                                style = tokens.typography.labelSmall.copy(fontSize = 10.sp),
                                color = tokens.colors.textPrimary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}
