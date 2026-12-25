package com.omnilauncher.app.ui.hub

import android.Manifest
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.omnilauncher.app.core.system.TorchState
import com.omnilauncher.app.core.widgets.WidgetHostViewContainer
import com.omnilauncher.app.core.widgets.WidgetManagerHelper
import com.omnilauncher.app.data.local.entity.QuickTaskEntity
import com.omnilauncher.app.ui.design.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Redesigned Focus Dashboard / Focus Hub (Spec Section 5.3).
 * - Persisted timestamp-based focus sessions (no hard-coded 35-minute baseline).
 * - Shared flashlight state from DeviceControlManager (unified hardware torch controller).
 * - Explicit weather city selection (no silent Ahmedabad default).
 * - Contextual permission cards shown only beside the feature that needs them.
 * - Persistent quick tasks with add, toggle, delete, and undo.
 */
@Composable
fun FocusWidgetHub(
    focusModeEnabled: Boolean,
    widgetManagerHelper: WidgetManagerHelper,
    stackedWidgetIds: List<Int>,
    quickTasksJson: String,
    onQuickTasksJsonChange: (String) -> Unit,
    onToggleFocusMode: (Boolean) -> Unit,
    onAddWidget: () -> Unit,
    onRemoveWidget: (Int) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenThemeHub: () -> Unit,
    showHelpDots: Boolean = false,
    modifier: Modifier = Modifier,
    viewModel: FocusViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val colors = LocalOmniColors.current
    val tokens = LocalOmniTokens.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var newTaskText by remember { mutableStateOf("") }
    var showCityPicker by remember { mutableStateOf(false) }
    var showCustomDurationDialog by remember { mutableStateOf(false) }
    var customMinutesInput by remember { mutableStateOf("30") }
    var pendingDeleteWidgetId by remember { mutableStateOf<Int?>(null) }

    val calendarPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshPermissions()
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshPermissions()
    }

    val todayLabel = remember {
        SimpleDateFormat("EEEE, MMM d", Locale.getDefault()).format(Date())
    }

    OmniScaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            OmniTopBar(
                title = "Focus",
                subtitle = todayLabel,
                actions = {
                    IconButton(
                        onClick = onOpenThemeHub,
                        modifier = Modifier.size(OmniSpacing.minTouchTarget)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = "Themes",
                            tint = colors.textPrimary
                        )
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.size(OmniSpacing.minTouchTarget)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Settings",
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
            contentPadding = PaddingValues(bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(OmniSpacing.md)
        ) {
            state.errorBanner?.let { err ->
                item {
                    OmniErrorBanner(
                        message = err,
                        onDismiss = viewModel::dismissError
                    )
                }
            }

            // 1. Focus Mode Status Card (honest launcher-only scope)
            item {
                OmniCard(variant = OmniCardVariant.Elevated) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(OmniSpacing.xs)
                            ) {
                                Text(
                                    text = "Focus Mode",
                                    color = colors.textPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                OmniStatusChip(
                                    label = if (focusModeEnabled) "Active" else "Off",
                                    state = if (focusModeEnabled) OmniStatusState.Active else OmniStatusState.Inactive
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Dims distracting apps and hides their launcher badges. Does not block app launches.",
                                color = colors.textSecondary,
                                fontSize = 12.sp,
                                lineHeight = 16.sp
                            )
                        }
                        Spacer(Modifier.width(OmniSpacing.sm))
                        Switch(
                            checked = focusModeEnabled,
                            onCheckedChange = onToggleFocusMode
                        )
                    }
                }
            }

            // 2. Persisted Timestamp-Based Focus Timer Card
            item {
                val mins = state.remainingSeconds / 60
                val secs = state.remainingSeconds % 60
                val formattedTime = String.format(Locale.US, "%02d:%02d", mins, secs)

                OmniCard(variant = OmniCardVariant.Elevated) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Focus Session",
                            color = colors.textSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        OmniStatusChip(
                            label = when {
                                state.isRunning -> "Running"
                                state.isPaused -> "Paused"
                                else -> "Ready"
                            },
                            state = when {
                                state.isRunning -> OmniStatusState.Active
                                state.isPaused -> OmniStatusState.NeedsPermission
                                else -> OmniStatusState.Inactive
                            }
                        )
                    }
                    Spacer(Modifier.height(OmniSpacing.md))
                    val totalSec = (state.settings.focusDefaultMinutes.coerceAtLeast(1) * 60).toFloat()
                    val progress = if (state.isRunning || state.isPaused) {
                        (1f - (state.remainingSeconds / totalSec)).coerceIn(0.03f, 1f)
                    } else 1f
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(modifier = Modifier.size(164.dp), contentAlignment = Alignment.Center) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val strokePx = 9.dp.toPx()
                                drawArc(
                                    color = tokens.colors.surfaceRaised,
                                    startAngle = 0f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = Stroke(width = strokePx)
                                )
                                drawArc(
                                    color = if (state.isRunning) tokens.colors.accent else tokens.colors.accent.copy(alpha = 0.45f),
                                    startAngle = -90f,
                                    sweepAngle = progress * 360f,
                                    useCenter = false,
                                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = formattedTime,
                                    style = tokens.typography.headlineLarge.copy(
                                        fontSize = 38.sp,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = tokens.colors.textPrimary
                                )
                                Text(
                                    text = if (state.isRunning) "In focus" else if (state.isPaused) "Paused" else "${state.settings.focusDefaultMinutes} min",
                                    style = tokens.typography.labelSmall,
                                    color = tokens.colors.textSecondary
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(OmniSpacing.sm))
                    Text(
                        text = if (state.todayCompletedCount == 0 && state.todayFocusMinutes == 0) {
                            "Today: No completed sessions yet"
                        } else {
                            "Today: ${state.todayFocusMinutes} min across ${state.todayCompletedCount} completed session${if (state.todayCompletedCount == 1) "" else "s"}"
                        },
                        color = colors.textSecondary,
                        fontSize = 13.sp
                    )
                    Spacer(Modifier.height(OmniSpacing.md))

                    // Preset duration pills when idle
                    if (!state.isRunning && !state.isPaused) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(OmniSpacing.xs),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            listOf(15, 25, 45).forEach { preset ->
                                FilterChip(
                                    selected = state.settings.focusDefaultMinutes == preset,
                                    onClick = { viewModel.startFocusSession(preset) },
                                    label = { Text("${preset}m") }
                                )
                            }
                            FilterChip(
                                selected = state.settings.focusDefaultMinutes !in listOf(15, 25, 45),
                                onClick = {
                                    customMinutesInput = state.settings.focusDefaultMinutes.coerceIn(1, 180).toString()
                                    showCustomDurationDialog = true
                                },
                                label = { Text("Custom") }
                            )
                        }
                        Spacer(Modifier.height(OmniSpacing.xs))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(OmniSpacing.xs)
                    ) {
                        when {
                            state.isRunning -> {
                                Button(
                                    onClick = viewModel::pauseFocusSession,
                                    shape = OmniShapes.control,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = OmniSpacing.minTouchTarget)
                                ) {
                                    Icon(Icons.Rounded.Pause, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Pause")
                                }
                                OutlinedButton(
                                    onClick = viewModel::completeFocusSession,
                                    shape = OmniShapes.control,
                                    modifier = Modifier.heightIn(min = OmniSpacing.minTouchTarget)
                                ) {
                                    Text("Complete")
                                }
                            }
                            state.isPaused -> {
                                Button(
                                    onClick = viewModel::resumeFocusSession,
                                    shape = OmniShapes.control,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = OmniSpacing.minTouchTarget)
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Resume")
                                }
                                OutlinedButton(
                                    onClick = viewModel::completeFocusSession,
                                    shape = OmniShapes.control,
                                    modifier = Modifier.heightIn(min = OmniSpacing.minTouchTarget)
                                ) {
                                    Text("Finish")
                                }
                            }
                            else -> {
                                Button(
                                    onClick = { viewModel.startFocusSession() },
                                    shape = OmniShapes.control,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = tokens.colors.accent,
                                        contentColor = tokens.colors.onAccent
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = OmniSpacing.minTouchTarget)
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Start Session")
                                }
                            }
                        }
                        if (state.isRunning || state.isPaused) {
                            IconButton(
                                onClick = viewModel::resetFocusSession,
                                modifier = Modifier.size(OmniSpacing.minTouchTarget)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Reset session",
                                    tint = colors.textSecondary
                                )
                            }
                        }
                    }
                }
            }

            // 3. Quick Actions (Shared Torch + Explicit Android System Panels)
            item {
                OmniSectionHeader(title = "Quick Actions")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(OmniSpacing.xs)
                ) {
                    val torchSub = when (state.torchState) {
                        TorchState.ON -> "On"
                        TorchState.OFF -> "Off"
                        TorchState.UNSUPPORTED -> "No flash"
                        TorchState.UNAVAILABLE -> "Busy"
                        TorchState.ERROR -> "Error"
                    }
                    OmniActionTile(
                        icon = if (state.torchState == TorchState.ON) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                        label = "Flashlight",
                        sublabel = torchSub,
                        selected = state.torchState == TorchState.ON,
                        enabled = state.torchState != TorchState.UNSUPPORTED,
                        onClick = viewModel::toggleFlashlight,
                        modifier = Modifier.weight(1f)
                    )
                    OmniActionTile(
                        icon = Icons.Rounded.Wifi,
                        label = "Internet",
                        sublabel = "Android panel",
                        isExternalPanel = true,
                        onClick = { viewModel.deviceControlManager.openInternetPanel() },
                        modifier = Modifier.weight(1f)
                    )
                    OmniActionTile(
                        icon = Icons.Rounded.Bluetooth,
                        label = "Bluetooth",
                        sublabel = "Settings",
                        isExternalPanel = true,
                        onClick = { viewModel.deviceControlManager.openBluetoothSettings() },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 4. Weather Glanceable (Explicit City Selection — Never Silent Ahmedabad Default)
            item {
                OmniSectionHeader(
                    title = "Weather",
                    actionLabel = if (state.weatherState is WeatherUiState.Live) "Change city" else "Set location",
                    onAction = { showCityPicker = true }
                )
                when (val w = state.weatherState) {
                    WeatherUiState.Unconfigured -> {
                        OmniCard(variant = OmniCardVariant.Flat, onClick = { showCityPicker = true }) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(OmniSpacing.sm)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocationOn,
                                    contentDescription = null,
                                    tint = colors.accentPrimary
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Weather location not set",
                                        color = colors.textPrimary,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = "Choose a city to show live Open-Meteo weather.",
                                        color = colors.textSecondary,
                                        fontSize = 12.sp
                                    )
                                }
                                Text(
                                    text = "Set",
                                    color = colors.accentPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                    WeatherUiState.Loading -> {
                        OmniCard(variant = OmniCardVariant.Flat) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(OmniSpacing.sm)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Text("Updating weather…", color = colors.textSecondary, fontSize = 14.sp)
                            }
                        }
                    }
                    is WeatherUiState.Live -> {
                        val updatedText = remember(w.snapshot.lastUpdatedMillis) {
                            SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(w.snapshot.lastUpdatedMillis))
                        }
                        OmniCard(variant = OmniCardVariant.Flat) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${w.snapshot.tempC}°C · ${w.snapshot.condition}",
                                        color = colors.textPrimary,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "${w.snapshot.cityLabel} · Wind ${w.snapshot.windKmh} km/h · Updated $updatedText",
                                        color = colors.textSecondary,
                                        fontSize = 12.sp
                                    )
                                }
                                IconButton(
                                    onClick = { viewModel.refreshWeather(forceRefresh = true) },
                                    modifier = Modifier.size(OmniSpacing.minTouchTarget)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "Refresh weather",
                                        tint = colors.textSecondary
                                    )
                                }
                            }
                        }
                    }
                    is WeatherUiState.Error -> {
                        OmniErrorBanner(
                            message = w.message,
                            retryLabel = "Retry",
                            onRetry = { viewModel.refreshWeather(forceRefresh = true) }
                        )
                    }
                }
            }

            // 5. Contextual Permissions (only shown when missing)
            if (!state.permissions.calendarGranted) {
                item {
                    OmniPermissionCard(
                        icon = Icons.Rounded.CalendarToday,
                        title = "Calendar Glance",
                        explanation = "Allow read-only Calendar access to show your next upcoming event on Home and Focus. Calendar data stays on your device.",
                        actionLabel = "Allow Calendar Access",
                        onGrantClick = { calendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR) }
                    )
                }
            }
            if (!state.permissions.notificationListenerEnabled) {
                item {
                    OmniPermissionCard(
                        icon = Icons.Rounded.NotificationsActive,
                        title = "Notification Badges & Media",
                        explanation = "Enable Notification Access in Android Settings to show unread counts and now-playing media controls in OmniLauncher.",
                        actionLabel = "Open Notification Access",
                        onGrantClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        }
                    )
                }
            }

            // 6. Persistent Quick Tasks
            item {
                OmniSectionHeader(title = "Quick Tasks")
                OmniCard(variant = OmniCardVariant.Flat) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(OmniSpacing.xs)
                    ) {
                        OutlinedTextField(
                            value = newTaskText,
                            onValueChange = { newTaskText = it },
                            placeholder = { Text("Add a task…", fontSize = 14.sp) },
                            singleLine = true,
                            shape = OmniShapes.control,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                if (newTaskText.isNotBlank()) {
                                    viewModel.addQuickTask(newTaskText)
                                    newTaskText = ""
                                }
                            },
                            shape = OmniShapes.control,
                            modifier = Modifier.heightIn(min = OmniSpacing.minTouchTarget)
                        ) {
                            Text("Add")
                        }
                    }

                    if (state.quickTasks.isEmpty()) {
                        Spacer(Modifier.height(OmniSpacing.sm))
                        Text(
                            text = "No tasks yet. Tasks added here are saved locally.",
                            color = colors.textTertiary,
                            fontSize = 13.sp
                        )
                    } else {
                        Spacer(Modifier.height(OmniSpacing.sm))
                        state.quickTasks.forEach { task ->
                            QuickTaskRow(
                                task = task,
                                onToggle = { viewModel.toggleQuickTask(task) },
                                onDelete = {
                                    viewModel.deleteQuickTask(task.taskId)
                                    scope.launch {
                                        val res = snackbarHostState.showSnackbar(
                                            message = "Task deleted",
                                            actionLabel = "Undo",
                                            duration = SnackbarDuration.Short
                                        )
                                        if (res == SnackbarResult.ActionPerformed) {
                                            viewModel.restoreQuickTask(task)
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // 7. Android Widget Stack
            item {
                OmniSectionHeader(
                    title = "Android Widgets",
                    actionLabel = "+ Add Widget",
                    onAction = onAddWidget
                )
                if (stackedWidgetIds.isEmpty()) {
                    OmniEmptyState(
                        icon = Icons.Rounded.Widgets,
                        title = "No widgets added",
                        message = "Pin Android app widgets here to keep your Focus workspace clean.",
                        actionLabel = "Add Widget",
                        onAction = onAddWidget
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(OmniSpacing.sm)) {
                        stackedWidgetIds.forEach { widgetId ->
                            OmniCard(variant = OmniCardVariant.Elevated) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Widget #$widgetId",
                                        color = colors.textSecondary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    IconButton(
                                        onClick = { pendingDeleteWidgetId = widgetId },
                                        modifier = Modifier.size(OmniSpacing.minTouchTarget)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Remove widget",
                                            tint = colors.textSecondary
                                        )
                                    }
                                }
                                WidgetHostViewContainer(
                                    appWidgetId = widgetId,
                                    widgetManagerHelper = widgetManagerHelper,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 140.dp, max = 260.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // City Picker Dialog for Weather
    if (showCityPicker) {
        AlertDialog(
            onDismissRequest = { showCityPicker = false },
            title = { Text("Choose Weather City") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(OmniSpacing.sm)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(OmniSpacing.xs)
                    ) {
                        OutlinedTextField(
                            value = state.citySearchQuery,
                            onValueChange = viewModel::onCityQueryChange,
                            placeholder = { Text("e.g. Mumbai, London, Tokyo") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = viewModel::searchCities,
                            modifier = Modifier.heightIn(min = OmniSpacing.minTouchTarget)
                        ) {
                            Text("Find")
                        }
                    }
                    if (state.citySearching) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    state.citySearchError?.let { err ->
                        OmniErrorBanner(message = err)
                    }
                    state.citySearchResults.forEach { city ->
                        Surface(
                            onClick = {
                                viewModel.selectWeatherCity(city)
                                showCityPicker = false
                            },
                            shape = OmniShapes.control,
                            color = colors.surfaceElevated,
                            border = BorderStroke(0.5.dp, colors.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = city.displayLabel,
                                color = colors.textPrimary,
                                fontSize = 14.sp,
                                modifier = Modifier.padding(OmniSpacing.sm)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCityPicker = false }) {
                    Text("Close")
                }
            },
            dismissButton = {
                if (state.weatherState !is WeatherUiState.Unconfigured) {
                    TextButton(
                        onClick = {
                            viewModel.clearWeatherLocation()
                            showCityPicker = false
                        }
                    ) {
                        Text("Clear Location")
                    }
                }
            }
        )
    }

    if (showCustomDurationDialog) {
        val parsed = customMinutesInput.trim().toIntOrNull()
        val isValid = parsed != null && parsed in 1..180
        AlertDialog(
            onDismissRequest = { showCustomDurationDialog = false },
            title = { Text("Custom Focus Session") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(OmniSpacing.xs)) {
                    Text(
                        text = "Enter a duration between 1 and 180 minutes.",
                        color = colors.textSecondary,
                        fontSize = 13.sp
                    )
                    OutlinedTextField(
                        value = customMinutesInput,
                        onValueChange = { input ->
                            customMinutesInput = input.filter { it.isDigit() }.take(3)
                        },
                        label = { Text("Minutes (1–180)") },
                        singleLine = true,
                        isError = customMinutesInput.isNotEmpty() && !isValid,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = isValid,
                    onClick = {
                        parsed?.let { mins ->
                            viewModel.startFocusSession(mins.coerceIn(1, 180))
                            showCustomDurationDialog = false
                        }
                    }
                ) {
                    Text("Start")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomDurationDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    pendingDeleteWidgetId?.let { idToRemove ->
        AlertDialog(
            onDismissRequest = { pendingDeleteWidgetId = null },
            title = { Text("Remove widget?") },
            text = { Text("This removes the widget from your Focus workspace. You can add it again anytime.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRemoveWidget(idToRemove)
                        pendingDeleteWidgetId = null
                    }
                ) {
                    Text("Remove", color = colors.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteWidgetId = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun QuickTaskRow(
    task: QuickTaskEntity,
    onToggle: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LocalOmniColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = OmniSpacing.minTouchTarget)
            .clickable(onClick = onToggle)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OmniSpacing.xs)
    ) {
        Checkbox(
            checked = task.isCompleted,
            onCheckedChange = { onToggle() }
        )
        Text(
            text = task.title,
            color = if (task.isCompleted) colors.textTertiary else colors.textPrimary,
            fontSize = 14.sp,
            textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        IconButton(
            onClick = onDelete,
            modifier = Modifier.size(OmniSpacing.minTouchTarget)
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Delete task",
                tint = colors.textTertiary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
