package com.omnilauncher.app.ui.drawer

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnilauncher.app.themeengine.LocalOmniTheme

private val ALPHABET = ('A'..'Z').toList() + '#'

@Composable
fun AZScrubber(
    onLetterSelected: (Char) -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalOmniTheme.current
    val haptic = LocalHapticFeedback.current
    var heightPx by remember { mutableIntStateOf(1) }
    var activeLetter by remember { mutableStateOf<Char?>(null) }

    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        activeLetter?.let { letter ->
            Box(
                modifier = Modifier
                    .padding(end = 12.dp)
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(theme.primaryAccentColor),
                contentAlignment = Alignment.Center
            ) {
                Text(letter.toString(), color = theme.backgroundColor, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            }
        }

        Column(
            modifier = Modifier
                .width(22.dp)
                .fillMaxHeight()
                .onSizeChanged { heightPx = it.height.coerceAtLeast(1) }
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragEnd = { activeLetter = null },
                        onDragCancel = { activeLetter = null },
                        onVerticalDrag = { change, _ ->
                            val ratio = (change.position.y / heightPx).coerceIn(0f, 0.999f)
                            val letter = ALPHABET[(ratio * ALPHABET.size).toInt()]
                            if (letter != activeLetter) {
                                activeLetter = letter
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onLetterSelected(letter)
                            }
                        }
                    )
                },
            verticalArrangement = Arrangement.SpaceEvenly,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ALPHABET.forEach { ch ->
                Text(
                    text = ch.toString(),
                    color = if (activeLetter == ch) theme.primaryAccentColor else theme.textSecondaryColor,
                    fontSize = 9.sp,
                    fontWeight = if (activeLetter == ch) FontWeight.Bold else FontWeight.Medium
                )
            }
        }
    }
}
