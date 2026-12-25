package com.omnilauncher.app.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.omnilauncher.app.core.security.LockAccessibilityService
import com.omnilauncher.app.core.security.LockServiceState
import com.omnilauncher.app.data.prefs.LauncherSettings
import com.omnilauncher.app.ui.design.*

private data class SwipeDownChoice(
    val id: String,
    val title: String,
    val subtitle: String
)

private val SUPPORTED_SWIPE_DOWN_CHOICES = listOf(
    SwipeDownChoice("SEARCH", "Universal Search", "Open app, shortcut, math & contact search"),
    SwipeDownChoice("CONTROLS", "Quick Control Deck", "Open flashlight, audio sliders & Android panels"),
    SwipeDownChoice("FLASHLIGHT", "Toggle Flashlight", "Turn rear camera torch on or off"),
    SwipeDownChoice("NONE", "Disabled", "Leave swipe-down unassigned")
)

/**
 * Redesigned Gesture Studio (Spec Section 5.7).
 * - Removes unreliable private-API Notification Shade reflection option.
 * - Shows live Accessibility Service status & setup CTA for Double-Tap Lock.
 * - Exposes explicit LEFT / RIGHT / OFF selector for Edge Radial Wheel.
 */
@Composable
fun GestureStudioScreen(
    settings: LauncherSettings,
    onUpdateSwipeDownAction: (String) -> Unit,
    onToggleDoubleTapLock: (Boolean) -> Unit,
    onToggleEdgeRadial: (Boolean) -> Unit,
    onToggleGyroParallax: (Boolean) -> Unit,
    onTestFlashlight: () -> Unit,
    onTestQuickControls: () -> Unit,
    onBack: () -> Unit,
    onUpdateEdgeWheelSide: ((String) -> Unit)? = null
) {
    val context = LocalContext.current
    val colors = LocalOmniColors.current
    var lockServiceState by remember { mutableStateOf(LockAccessibilityService.getServiceState(context)) }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        lockServiceState = LockAccessibilityService.getServiceState(context)
    }

    OmniScaffold(
        topBar = {
            OmniTopBar(
                title = "Gestures & Navigation",
                subtitle = "Configure Home gestures and verify permissions",
                onBack = onBack
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = OmniSpacing.md),
            contentPadding = PaddingValues(bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(OmniSpacing.md)
        ) {
            feedbackMessage?.let { msg ->
                item {
                    OmniErrorBanner(
                        message = msg,
                        onDismiss = { feedbackMessage = null }
                    )
                }
            }

            // 1. Swipe-Down Action (supported public actions only)
            item {
                OmniSectionHeader(title = "Swipe Down on Home")
                OmniCard(variant = OmniCardVariant.Flat, contentPadding = PaddingValues(0.dp)) {
                    SUPPORTED_SWIPE_DOWN_CHOICES.forEachIndexed { idx, choice ->
                        val selected = settings.swipeDownAction.equals(choice.id, ignoreCase = true)
                        OmniPreferenceRow(
                            title = choice.title,
                            subtitle = choice.subtitle,
                            onClick = { onUpdateSwipeDownAction(choice.id) },
                            trailing = {
                                RadioButton(
                                    selected = selected,
                                    onClick = { onUpdateSwipeDownAction(choice.id) }
                                )
                            }
                        )
                        if (idx < SUPPORTED_SWIPE_DOWN_CHOICES.lastIndex) {
                            HorizontalDivider(color = colors.divider)
                        }
                    }
                }
                Spacer(Modifier.height(OmniSpacing.xs))
                Text(
                    text = "Tip: Android's system notification shade remains accessible by swiping from the top status bar.",
                    color = colors.textTertiary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            // 2. Double-Tap Screen Lock + Accessibility Service Permission UX
            item {
                OmniSectionHeader(title = "Double-Tap Screen Lock")
                OmniCard(variant = OmniCardVariant.Flat, contentPadding = PaddingValues(0.dp)) {
                    val (statusLabel, statusState) = when (lockServiceState) {
                        LockServiceState.READY -> "Service active" to OmniStatusState.Active
                        LockServiceState.ENABLED_CONNECTING -> "Connecting" to OmniStatusState.NeedsPermission
                        LockServiceState.DISABLED -> "Service off" to OmniStatusState.NeedsPermission
                        LockServiceState.UNSUPPORTED_API -> "Requires Android 9+" to OmniStatusState.Unavailable
                    }
                    OmniPreferenceRow(
                        icon = Icons.Rounded.TouchApp,
                        title = "Double-tap empty space to lock",
                        subtitle = "Uses Android's Accessibility Service lock action without wiping biometric unlock",
                        statusLabel = statusLabel,
                        statusState = statusState,
                        trailing = {
                            Switch(
                                checked = settings.doubleTapLockEnabled,
                                enabled = lockServiceState != LockServiceState.UNSUPPORTED_API,
                                onCheckedChange = { enabled ->
                                    onToggleDoubleTapLock(enabled)
                                    if (enabled && lockServiceState == LockServiceState.DISABLED) {
                                        feedbackMessage = "Enable OmniLauncher Screen Lock in Accessibility Settings for double-tap lock to work."
                                    }
                                }
                            )
                        }
                    )
                }

                if (lockServiceState == LockServiceState.DISABLED) {
                    Spacer(Modifier.height(OmniSpacing.sm))
                    OmniPermissionCard(
                        icon = Icons.Rounded.AccessibilityNew,
                        title = "Accessibility Service Required",
                        explanation = "OmniLauncher uses Accessibility solely to trigger Android's global lock-screen action on double-tap. It does not read screen content or keystrokes.",
                        actionLabel = "Open Accessibility Settings",
                        onGrantClick = {
                            LockAccessibilityService.openAccessibilitySettings(context)
                        }
                    )
                }
            }

            // 3. Edge Radial Wheel (Explicit LEFT / RIGHT / OFF)
            item {
                OmniSectionHeader(title = "Edge Radial Wheel")
                OmniCard(variant = OmniCardVariant.Flat) {
                    Text(
                        text = "Quick-access arc handle on the Home screen edge.",
                        color = colors.textSecondary,
                        fontSize = 13.sp
                    )
                    Spacer(Modifier.height(OmniSpacing.sm))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(OmniSpacing.xs)
                    ) {
                        listOf("OFF" to "Off", "LEFT" to "Left Edge", "RIGHT" to "Right Edge").forEach { (value, label) ->
                            val selected = settings.edgeWheelSide.equals(value, ignoreCase = true)
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    if (onUpdateEdgeWheelSide != null) {
                                        onUpdateEdgeWheelSide(value)
                                    } else {
                                        onToggleEdgeRadial(value != "OFF")
                                    }
                                },
                                label = { Text(label) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // 4. Motion & Sandbox Test
            item {
                OmniSectionHeader(title = "Motion & Quick Test")
                OmniCard(variant = OmniCardVariant.Flat, contentPadding = PaddingValues(0.dp)) {
                    OmniPreferenceRow(
                        icon = Icons.Rounded.ScreenRotation,
                        title = "Gyro Parallax Background",
                        subtitle = "Subtle tilt effect on live backgrounds (disabled automatically when Reduced Motion is on)",
                        trailing = {
                            Switch(
                                checked = settings.gyroParallaxEnabled && !settings.reducedMotionEnabled,
                                enabled = !settings.reducedMotionEnabled,
                                onCheckedChange = onToggleGyroParallax
                            )
                        }
                    )
                    HorizontalDivider(color = colors.divider)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(OmniSpacing.md),
                        horizontalArrangement = Arrangement.spacedBy(OmniSpacing.xs)
                    ) {
                        OutlinedButton(
                            onClick = onTestFlashlight,
                            shape = OmniShapes.control,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = OmniSpacing.minTouchTarget)
                        ) {
                            Text("Test Flashlight")
                        }
                        OutlinedButton(
                            onClick = onTestQuickControls,
                            shape = OmniShapes.control,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = OmniSpacing.minTouchTarget)
                        ) {
                            Text("Test Controls")
                        }
                    }
                }
            }
        }
    }
}
