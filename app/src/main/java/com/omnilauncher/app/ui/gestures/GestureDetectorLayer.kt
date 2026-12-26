package com.omnilauncher.app.ui.gestures

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.abs

@Composable
fun GestureDetectorLayer(
    modifier: Modifier = Modifier,
    onSwipeUp: () -> Unit,
    onSwipeDown: () -> Unit,
    onDoubleTap: () -> Unit,
    onPinchIn: () -> Unit,
    content: @Composable () -> Unit
) {
    val currentSwipeUp by rememberUpdatedState(onSwipeUp)
    val currentSwipeDown by rememberUpdatedState(onSwipeDown)
    val currentDoubleTap by rememberUpdatedState(onDoubleTap)
    val currentPinchIn by rememberUpdatedState(onPinchIn)
    val density = LocalDensity.current
    val swipeUpThresholdPx = remember(density) { with(density) { 54.dp.toPx() } }
    val swipeDownThresholdPx = remember(density) { with(density) { 58.dp.toPx() } }
    val tapSlopPx = remember(density) { with(density) { 14.dp.toPx() } }
    var lastTapTime by remember { mutableLongStateOf(0L) }

    Box(
        modifier = modifier.pointerInput(swipeUpThresholdPx, swipeDownThresholdPx, tapSlopPx) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
                val startPos = down.position
                var maxPointers = 1
                var pinchTriggered = false
                var totalDy = 0f
                var totalDx = 0f
                var anyConsumed = false

                do {
                    val event = awaitPointerEvent(PointerEventPass.Final)
                    val pressed = event.changes.count { it.pressed }
                    if (pressed > maxPointers) maxPointers = pressed
                    if (event.changes.any { it.isConsumed }) anyConsumed = true

                    if (pressed >= 2 && !pinchTriggered) {
                        val zoom = event.calculateZoom()
                        if (zoom < 0.85f) {
                            pinchTriggered = true
                            currentPinchIn()
                        }
                    } else if (pressed == 1) {
                        val change = event.changes.first()
                        totalDx = change.position.x - startPos.x
                        totalDy = change.position.y - startPos.y
                    }
                } while (event.changes.any { it.pressed })

                if (maxPointers == 1 && !pinchTriggered) {
                    val absY = abs(totalDy)
                    val absX = abs(totalDx)
                    when {
                        // Density-aware vertical swipe opens App Drawer or Search without misfiring on horizontal swipes
                        !anyConsumed && absY > swipeUpThresholdPx && absY > absX * 1.35f && totalDy < 0f -> currentSwipeUp()
                        !anyConsumed && absY > swipeDownThresholdPx && absY > absX * 1.35f && totalDy > 0f -> currentSwipeDown()
                        !anyConsumed && absY < tapSlopPx && absX < tapSlopPx -> {
                            val now = System.currentTimeMillis()
                            if (now - lastTapTime in 50L..320L) {
                                lastTapTime = 0L
                                currentDoubleTap()
                            } else {
                                lastTapTime = now
                            }
                        }
                    }
                }
            }
        }
    ) {
        content()
    }
}
