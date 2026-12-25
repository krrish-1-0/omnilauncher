package com.omnilauncher.app.ui.gestures

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.omnilauncher.app.themeengine.LocalOmniTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

enum class RadialQuickAction(val label: String, val icon: ImageVector) {
    CAMERA("Camera", Icons.Rounded.CameraAlt),
    NOTES("Notes", Icons.Rounded.EditNote),
    SEARCH("Search", Icons.Rounded.Search),
    FAVORITES("Favorites", Icons.Rounded.Star),
    SHORTCUTS("Shortcuts", Icons.Rounded.Bolt),
    VOICE("Voice", Icons.Rounded.Mic)
}

@Composable
fun EdgeRadialWheel(
    side: String = "RIGHT",
    onActionSelected: (RadialQuickAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalOmniTheme.current
    val haptic = LocalHapticFeedback.current
    var isOpen by remember { mutableStateOf(false) }
    val isRight = !side.equals("LEFT", ignoreCase = true)

    Box(modifier = modifier.fillMaxSize()) {
        // Invisible edge trigger handle
        Box(
            modifier = Modifier
                .align(if (isRight) Alignment.CenterEnd else Alignment.CenterStart)
                .width(20.dp)
                .height(160.dp)
                .systemGestureExclusion()
                .pointerInput(isRight) {
                    detectHorizontalDragGestures { _, dragAmount ->
                        if ((isRight && dragAmount < -18f) || (!isRight && dragAmount > 18f)) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            isOpen = true
                        }
                    }
                }
        )

        if (isOpen) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable { isOpen = false },
                contentAlignment = if (isRight) Alignment.CenterEnd else Alignment.CenterStart
            ) {
                val actions = RadialQuickAction.entries
                val radiusPx = with(LocalDensity.current) { 108.dp.toPx() }
                actions.forEachIndexed { idx, action ->
                    val fraction = idx.toFloat() / (actions.size - 1).coerceAtLeast(1)
                    val angleDeg = if (isRight) 115.0 + fraction * 130.0 else -65.0 + fraction * 130.0
                    val rad = angleDeg * PI / 180.0
                    val ox = (cos(rad) * radiusPx).roundToInt() + if (isRight) -48 else 48
                    val oy = (sin(rad) * radiusPx).roundToInt()

                    Box(
                        modifier = Modifier
                            .offset { IntOffset(ox, oy) }
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(theme.backgroundColor.copy(alpha = 0.92f))
                            .border(1.5.dp, theme.primaryAccentColor, CircleShape)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                isOpen = false
                                onActionSelected(action)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(action.icon, contentDescription = action.label, tint = theme.primaryAccentColor, modifier = Modifier.size(24.dp))
                    }
                }
            }
        }
    }
}
