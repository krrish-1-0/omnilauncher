package com.omnilauncher.app.ui.controls

import android.media.AudioManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.omnilauncher.app.core.platform.ActionResult
import com.omnilauncher.app.core.system.DeviceControlManager
import com.omnilauncher.app.core.system.TorchState
import com.omnilauncher.app.ui.design.*
import java.util.Locale

/**
 * Redesigned Quick Control Deck (Spec Section 5.4).
 * Clearly separates:
 * 1. Direct Controls supported by the app (Flashlight via TorchCallback, Focus Mode, Audio sliders)
 * 2. Android-Managed System Panels (Internet, Bluetooth, Display, Battery, Sound — explicit OpenInNew rows)
 * 3. Read-Only Device Telemetry (Battery, RAM, Storage — with explicit Unavailable fallbacks)
 */
@Composable
fun QuickControlDeckScreen(
    deviceControlManager: DeviceControlManager,
    focusModeEnabled: Boolean,
    onToggleFocusMode: (Boolean) -> Unit,
    onOpenWellbeing: () -> Unit,
    onOpenWallpaperStudio: () -> Unit,
    onBack: () -> Unit
) {
    val colors = LocalOmniColors.current
    val torchState by deviceControlManager.torchState.collectAsStateWithLifecycle()
    var telemetry by remember { mutableStateOf(deviceControlManager.readTelemetry()) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        telemetry = deviceControlManager.readTelemetry()
    }

    fun handleActionResult(result: ActionResult<*>) {
        errorMessage = when (result) {
            is ActionResult.Success -> null
            is ActionResult.UnsupportedDevice -> result.reason
            is ActionResult.Unavailable -> result.reason
            is ActionResult.NeedsPermission -> result.message
            is ActionResult.Failed -> result.reason
            ActionResult.Cancelled -> null
        }
    }

    OmniScaffold(
        topBar = {
            OmniTopBar(
                title = "Quick Controls",
                subtitle = "Direct controls, Android panels & read-only telemetry",
                onBack = onBack,
                actions = {
                    IconButton(
                        onClick = { telemetry = deviceControlManager.readTelemetry() },
                        modifier = Modifier.size(OmniSpacing.minTouchTarget)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh telemetry",
                            tint = colors.textPrimary
                        )
                    }
                }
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
            errorMessage?.let { err ->
                item {
                    OmniErrorBanner(
                        message = err,
                        onDismiss = { errorMessage = null }
                    )
                }
            }

            // 0. Flagship 2x2 Quick Action Tiles Hero Grid
            item {
                val tokens = LocalOmniTokens.current
                val torchActive = torchState == TorchState.ON
                val torchEnabled = torchState == TorchState.ON || torchState == TorchState.OFF
                val torchSubtitle = when (torchState) {
                    TorchState.ON -> "Active"
                    TorchState.OFF -> "Off"
                    TorchState.UNSUPPORTED -> "Unsupported"
                    TorchState.UNAVAILABLE -> "In use"
                    TorchState.ERROR -> "Unavailable"
                }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuickHeroControlTile(
                            icon = if (torchActive) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                            title = "Flashlight",
                            status = torchSubtitle,
                            active = torchActive,
                            enabled = torchEnabled,
                            onClick = { handleActionResult(deviceControlManager.toggleFlashlightResult()) },
                            modifier = Modifier.weight(1f)
                        )
                        QuickHeroControlTile(
                            icon = Icons.Rounded.SelfImprovement,
                            title = "Focus Mode",
                            status = if (focusModeEnabled) "Active" else "Off",
                            active = focusModeEnabled,
                            enabled = true,
                            onClick = { onToggleFocusMode(!focusModeEnabled) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuickHeroControlTile(
                            icon = Icons.Rounded.Insights,
                            title = "Wellbeing",
                            status = "Screen time",
                            active = false,
                            enabled = true,
                            onClick = onOpenWellbeing,
                            modifier = Modifier.weight(1f)
                        )
                        QuickHeroControlTile(
                            icon = Icons.Rounded.Wallpaper,
                            title = "Wallpaper",
                            status = "Studio",
                            active = false,
                            enabled = true,
                            onClick = onOpenWallpaperStudio,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 1. Direct Controls supported by OmniLauncher
            item {
                OmniSectionHeader(title = "Direct Controls")
                OmniCard(variant = OmniCardVariant.Flat, contentPadding = PaddingValues(0.dp)) {
                    val (torchLabel, torchStatusState) = when (torchState) {
                        TorchState.ON -> "On" to OmniStatusState.Active
                        TorchState.OFF -> "Off" to OmniStatusState.Inactive
                        TorchState.UNSUPPORTED -> "Unsupported" to OmniStatusState.Unavailable
                        TorchState.UNAVAILABLE -> "In use" to OmniStatusState.Unavailable
                        TorchState.ERROR -> "Error" to OmniStatusState.Error
                    }
                    OmniPreferenceRow(
                        icon = if (torchState == TorchState.ON) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                        title = "Flashlight",
                        subtitle = "Rear camera LED torch synchronized with system state",
                        statusLabel = torchLabel,
                        statusState = torchStatusState,
                        onClick = { handleActionResult(deviceControlManager.toggleFlashlightResult()) },
                        trailing = {
                            Switch(
                                checked = torchState == TorchState.ON,
                                enabled = torchState == TorchState.ON || torchState == TorchState.OFF,
                                onCheckedChange = { handleActionResult(deviceControlManager.toggleFlashlightResult()) }
                            )
                        }
                    )
                    HorizontalDivider(color = colors.divider)
                    OmniPreferenceRow(
                        icon = Icons.Rounded.SelfImprovement,
                        title = "Focus Mode",
                        subtitle = "Dims distracting apps and hides their launcher badges (does not block app launches)",
                        statusLabel = if (focusModeEnabled) "Active" else "Off",
                        statusState = if (focusModeEnabled) OmniStatusState.Active else OmniStatusState.Inactive,
                        trailing = {
                            Switch(
                                checked = focusModeEnabled,
                                onCheckedChange = onToggleFocusMode
                            )
                        }
                    )
                    HorizontalDivider(color = colors.divider)
                    OmniSliderRow(
                        label = "Media Volume",
                        value = telemetry.mediaVolume.toFloat(),
                        valueRange = 0f..telemetry.mediaMaxVolume.toFloat(),
                        steps = (telemetry.mediaMaxVolume - 1).coerceAtLeast(0),
                        valueFormatter = { "${it.toInt()} / ${telemetry.mediaMaxVolume}" },
                        onCommit = { v ->
                            handleActionResult(deviceControlManager.setStreamVolume(AudioManager.STREAM_MUSIC, v.toInt()))
                            telemetry = deviceControlManager.readTelemetry()
                        }
                    )
                    OmniSliderRow(
                        label = "Ring Volume",
                        value = telemetry.ringVolume.toFloat(),
                        valueRange = 0f..telemetry.ringMaxVolume.toFloat(),
                        steps = (telemetry.ringMaxVolume - 1).coerceAtLeast(0),
                        valueFormatter = { "${it.toInt()} / ${telemetry.ringMaxVolume}" },
                        onCommit = { v ->
                            handleActionResult(deviceControlManager.setStreamVolume(AudioManager.STREAM_RING, v.toInt()))
                            telemetry = deviceControlManager.readTelemetry()
                        }
                    )
                    OmniSliderRow(
                        label = "Alarm Volume",
                        value = telemetry.alarmVolume.toFloat(),
                        valueRange = 0f..telemetry.alarmMaxVolume.toFloat(),
                        steps = (telemetry.alarmMaxVolume - 1).coerceAtLeast(0),
                        valueFormatter = { "${it.toInt()} / ${telemetry.alarmMaxVolume}" },
                        onCommit = { v ->
                            handleActionResult(deviceControlManager.setStreamVolume(AudioManager.STREAM_ALARM, v.toInt()))
                            telemetry = deviceControlManager.readTelemetry()
                        }
                    )
                }
            }

            // 2. Android-Managed System Panels (never disguised as direct toggles)
            item {
                OmniSectionHeader(title = "Android System Panels")
                OmniCard(variant = OmniCardVariant.Flat, contentPadding = PaddingValues(0.dp)) {
                    OmniPreferenceRow(
                        icon = Icons.Rounded.Wifi,
                        title = "Internet & Wi-Fi Settings",
                        subtitle = "Opens Android connectivity panel (Android 10+ manages Wi-Fi directly)",
                        isExternalPanel = true,
                        onClick = { handleActionResult(deviceControlManager.openInternetPanel()) }
                    )
                    HorizontalDivider(color = colors.divider)
                    OmniPreferenceRow(
                        icon = Icons.Rounded.Bluetooth,
                        title = "Manage Bluetooth Devices",
                        subtitle = "Opens Android Bluetooth settings",
                        isExternalPanel = true,
                        onClick = { handleActionResult(deviceControlManager.openBluetoothSettings()) }
                    )
                    HorizontalDivider(color = colors.divider)
                    OmniPreferenceRow(
                        icon = Icons.Rounded.Brightness6,
                        title = "Display Settings",
                        subtitle = "Opens Android brightness, dark mode, and display settings",
                        isExternalPanel = true,
                        onClick = { handleActionResult(deviceControlManager.openDisplaySettings()) }
                    )
                    HorizontalDivider(color = colors.divider)
                    OmniPreferenceRow(
                        icon = Icons.Rounded.BatteryStd,
                        title = "Battery Usage & Settings",
                        subtitle = "Opens Android battery settings",
                        isExternalPanel = true,
                        onClick = { handleActionResult(deviceControlManager.openBatterySettings()) }
                    )
                    HorizontalDivider(color = colors.divider)
                    OmniPreferenceRow(
                        icon = Icons.Rounded.VolumeUp,
                        title = "Sound & Vibration Settings",
                        subtitle = "Opens Android sound controls",
                        isExternalPanel = true,
                        onClick = { handleActionResult(deviceControlManager.openSoundSettings()) }
                    )
                    HorizontalDivider(color = colors.divider)
                    OmniPreferenceRow(
                        icon = Icons.Rounded.PhotoCamera,
                        title = "Camera",
                        subtitle = "Launch device camera",
                        isExternalPanel = true,
                        onClick = { handleActionResult(deviceControlManager.openCamera()) }
                    )
                }
            }

            // 3. Read-Only Device Telemetry
            item {
                OmniSectionHeader(title = "Device Telemetry (Read-Only)")
                OmniCard(variant = OmniCardVariant.Flat) {
                    val batteryText = telemetry.batteryPercent?.let { "$it% · ${telemetry.chargeSource}" } ?: "Unavailable"
                    val batteryExtra = listOfNotNull(
                        telemetry.batteryTempC?.let { String.format(Locale.US, "%.1f°C", it) },
                        telemetry.batteryVoltageMv?.let { "${it} mV" }
                    ).joinToString(" · ")
                    TelemetryLine(
                        label = "Battery",
                        value = batteryText,
                        caption = batteryExtra.ifBlank { "Read-only system battery status" }
                    )
                    Spacer(Modifier.height(OmniSpacing.sm))
                    HorizontalDivider(color = colors.divider)
                    Spacer(Modifier.height(OmniSpacing.sm))
                    val ramText = if (telemetry.ramUsedGb != null && telemetry.ramTotalGb != null) {
                        String.format(Locale.US, "%.1f / %.1f GB used", telemetry.ramUsedGb, telemetry.ramTotalGb)
                    } else {
                        "Unavailable"
                    }
                    TelemetryLine(
                        label = "System Memory (RAM)",
                        value = ramText,
                        caption = "Read-only ActivityManager estimate; Android manages memory automatically"
                    )
                    Spacer(Modifier.height(OmniSpacing.sm))
                    HorizontalDivider(color = colors.divider)
                    Spacer(Modifier.height(OmniSpacing.sm))
                    val storageText = if (telemetry.storageUsedGb != null && telemetry.storageTotalGb != null) {
                        String.format(Locale.US, "%.1f / %.1f GB used", telemetry.storageUsedGb, telemetry.storageTotalGb)
                    } else {
                        "Unavailable"
                    }
                    TelemetryLine(
                        label = "Internal Storage",
                        value = storageText,
                        caption = "Read-only StatFs estimate"
                    )
                }
            }

            // 4. Launcher Tools
            item {
                OmniSectionHeader(title = "Launcher Tools")
                OmniCard(variant = OmniCardVariant.Flat, contentPadding = PaddingValues(0.dp)) {
                    OmniPreferenceRow(
                        icon = Icons.Rounded.Insights,
                        title = "Digital Wellbeing",
                        subtitle = "View daily usage summary and Focus Mode options",
                        onClick = onOpenWellbeing
                    )
                    HorizontalDivider(color = colors.divider)
                    OmniPreferenceRow(
                        icon = Icons.Rounded.Wallpaper,
                        title = "Wallpaper Studio",
                        subtitle = "Set procedural or custom Home & Lock wallpapers",
                        onClick = onOpenWallpaperStudio
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickHeroControlTile(
    icon: ImageVector,
    title: String,
    status: String,
    active: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalOmniTokens.current
    val shape = RoundedCornerShape(22.dp)
    val bg = when {
        active -> tokens.colors.accent
        else -> tokens.colors.surfaceSolid
    }
    val fg = if (active) tokens.colors.onAccent else tokens.colors.textPrimary
    val subFg = if (active) tokens.colors.onAccent.copy(alpha = 0.82f) else tokens.colors.textSecondary
    val iconBadgeBg = if (active) tokens.colors.onAccent.copy(alpha = 0.16f) else tokens.colors.surfaceRaised
    val borderColor = if (active) tokens.colors.accent else tokens.colors.outlineSubtle

    Column(
        modifier = modifier
            .heightIn(min = 96.dp)
            .clip(shape)
            .background(bg)
            .border(1.dp, borderColor, shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(iconBadgeBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) tokens.colors.onAccent else tokens.colors.accent,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.height(10.dp))
        Column {
            Text(
                text = title,
                style = tokens.typography.titleMedium,
                color = if (enabled) fg else tokens.colors.textTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = status,
                style = tokens.typography.labelMedium,
                color = if (enabled) subFg else tokens.colors.textTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TelemetryLine(
    label: String,
    value: String,
    caption: String
) {
    val colors = LocalOmniColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = colors.textPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium
        )
        Text(
            text = value,
            color = colors.accentPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
    Spacer(Modifier.height(2.dp))
    Text(
        text = caption,
        color = colors.textTertiary,
        fontSize = 12.sp
    )
}
