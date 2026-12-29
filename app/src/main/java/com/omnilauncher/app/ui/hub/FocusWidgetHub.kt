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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import android.net.Uri
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle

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
        SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date())
    }

    val mins = state.remainingSeconds / 60
    val secs = state.remainingSeconds % 60
    val formattedTime = String.format(Locale.US, "%02d:%02d", mins, secs)
    val totalSec = (state.settings.focusDefaultMinutes.coerceAtLeast(1) * 60).toFloat()
    val progress = if (state.isRunning || state.isPaused) {
        (state.remainingSeconds / totalSec).coerceIn(0.03f, 1f)
    } else 0.72f

    if (focusModeEnabled || state.isRunning) {
        val nowHour = remember { SimpleDateFormat("HH", Locale.getDefault()).format(Date()) }
        val nowMin = remember { SimpleDateFormat("mm", Locale.getDefault()).format(Date()) }
        val minsLeft = ((state.remainingSeconds + 59) / 60).coerceAtLeast(1)
        val subtitleLine = remember(state.quickTasks, todayLabel) {
            val nextTask = state.quickTasks.firstOrNull { !it.isCompleted }?.title
            if (!nextTask.isNullOrBlank()) "Notifications paused  ·  $nextTask"
            else "Notifications paused  ·  $todayLabel"
        }

        Box(
            modifier = modifier
                .fillMaxSize()
                .background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        listOf(
                            Color.Black.copy(alpha = 0.14f),
                            Color(0xFF141E22).copy(alpha = 0.32f),
                            Color(0xFF141E22).copy(alpha = 0.86f),
                            Color(0xFF0E1619).copy(alpha = 0.94f)
                        )
                    )
                )
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(top = 72.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.ExtraLight)) { append(nowHour) }
                        withStyle(SpanStyle(fontWeight = FontWeight.Light)) { append(":") }
                        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(nowMin) }
                    },
                    color = Color.White,
                    fontSize = 68.sp,
                    letterSpacing = (-1.8).sp
                )
                Row(
                    modifier = Modifier
                        .omniGlassSurface(shape = CircleShape, strong = false, borderWidth = 0.9.dp)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.25f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                        )
                    }
                    Text(
                        text = "Focus Active · $minsLeft min left",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                Text(
                    text = subtitleLine,
                    color = Color.White.copy(alpha = 0.80f),
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Centered Essential Apps List (Phone, Calendar, Notes, Maps)
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(top = 150.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                horizontalAlignment = Alignment.Start
            ) {
                val essentials = listOf(
                    Triple("Phone", Icons.Rounded.Phone) {
                        runCatching { context.startActivity(Intent(Intent.ACTION_DIAL).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        Unit
                    },
                    Triple("Calendar", Icons.Rounded.CalendarToday) {
                        runCatching {
                            val calIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(calIntent)
                        }
                        Unit
                    },
                    Triple("Notes", Icons.Rounded.Description) {
                        runCatching {
                            val noteIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MESSAGING).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(noteIntent)
                        }
                        Unit
                    },
                    Triple("Maps", Icons.Rounded.Map) {
                        runCatching {
                            val mapIntent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(mapIntent)
                        }
                        Unit
                    }
                )
                essentials.forEach { (label, icon, action) ->
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = action)
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = Color.White.copy(alpha = 0.88f),
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = label,
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Normal
                        )
                    }
                }
            }

            // Bottom Frosted "End Focus" Pill
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 14.dp)
                    .omniGlassSurface(shape = CircleShape, strong = false, borderWidth = 0.9.dp)
                    .omniPressScale(0.95f) {
                        viewModel.resetFocusSession()
                        onToggleFocusMode(false)
                    }
                    .padding(horizontal = 28.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "End Focus",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
        return
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    listOf(
                        Color(0xFF141E22).copy(alpha = 0.56f),
                        Color(0xFF141E22).copy(alpha = 0.68f),
                        Color(0xFF0E1619).copy(alpha = 0.86f)
                    )
                )
            )
    ) {
        // Subtle ambient luminous glow centered behind the focus ring
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(440.dp)
                .align(Alignment.TopCenter)
                .background(
                    androidx.compose.ui.graphics.Brush.radialGradient(
                        colors = listOf(
                            tokens.colors.accent.copy(alpha = if (state.isRunning) 0.24f else 0.14f),
                            Color.Transparent
                        ),
                        radius = 640f
                    )
                )
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = OmniSpacing.lg),
            contentPadding = PaddingValues(top = 8.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(OmniSpacing.lg)
        ) {
            // Centered Top Header with subtle Palette & Settings actions
            item {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Focus",
                            style = tokens.typography.titleMedium.copy(
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = tokens.colors.textPrimary
                        )
                        Text(
                            text = todayLabel,
                            style = tokens.typography.labelMedium,
                            color = tokens.colors.textSecondary
                        )
                    }
                    Row(
                        modifier = Modifier.align(Alignment.CenterEnd),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onOpenThemeHub,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Palette,
                                contentDescription = "Themes & Colors",
                                tint = tokens.colors.textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Settings",
                                tint = tokens.colors.textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            state.errorBanner?.let { err ->
                item {
                    OmniErrorBanner(
                        message = err,
                        onDismiss = viewModel::dismissError
                    )
                }
            }

            // 02 — UNIFIED FOCUS: Luminous Focus Ring, Duration Presets & Primary CTA
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(22.dp)
                ) {
                    // Ambient Luminous Circular Progress Ring
                    Box(
                        modifier = Modifier.size(226.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val trackStroke = 9.dp.toPx()
                            val glowStroke = 18.dp.toPx()
                            drawArc(
                                color = tokens.colors.surfaceRaised,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = trackStroke)
                            )
                            // Soft outer luminous halo
                            drawArc(
                                color = tokens.colors.accent.copy(alpha = if (state.isRunning) 0.30f else 0.18f),
                                startAngle = -90f,
                                sweepAngle = progress * 360f,
                                useCenter = false,
                                style = Stroke(width = glowStroke, cap = StrokeCap.Round)
                            )
                            // Crisp primary luminous arc
                            drawArc(
                                color = tokens.colors.accent,
                                startAngle = -90f,
                                sweepAngle = progress * 360f,
                                useCenter = false,
                                style = Stroke(width = trackStroke, cap = StrokeCap.Round)
                            )
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 24.dp)
                        ) {
                            Text(
                                text = formattedTime,
                                style = tokens.typography.displayHero.copy(
                                    fontSize = 44.sp,
                                    lineHeight = 48.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-1.0).sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = tokens.colors.textPrimary,
                                maxLines = 1
                            )
                            Text(
                                text = when {
                                    state.isRunning -> "Distracting apps dimmed\nStay in flow"
                                    state.isPaused -> "Session paused\nTap Resume to continue"
                                    else -> "Dims distracting apps\nautomatically"
                                },
                                style = tokens.typography.labelMedium.copy(
                                    fontSize = 11.5.sp,
                                    lineHeight = 15.sp
                                ),
                                color = tokens.colors.textSecondary,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }

                    // Duration Preset Pills (15m / 25m / 45m / Custom)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        listOf(15, 25, 45).forEach { preset ->
                            val isSelected = state.settings.focusDefaultMinutes == preset
                            Surface(
                                onClick = {
                                    if (!state.isRunning && !state.isPaused) {
                                        viewModel.selectDefaultDuration(preset)
                                    }
                                },
                                shape = CircleShape,
                                color = if (isSelected) tokens.colors.accent else tokens.colors.surfaceSolid,
                                border = if (isSelected) null else BorderStroke(1.dp, tokens.colors.outlineSubtle)
                            ) {
                                Text(
                                    text = "${preset}m",
                                    style = tokens.typography.labelMedium.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (isSelected) tokens.colors.onAccent else tokens.colors.textSecondary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                        }
                        val isCustomSelected = state.settings.focusDefaultMinutes !in listOf(15, 25, 45)
                        Surface(
                            onClick = {
                                customMinutesInput = state.settings.focusDefaultMinutes.coerceIn(1, 180).toString()
                                showCustomDurationDialog = true
                            },
                            shape = CircleShape,
                            color = if (isCustomSelected) tokens.colors.accent else tokens.colors.surfaceSolid,
                            border = if (isCustomSelected) null else BorderStroke(1.dp, tokens.colors.outlineSubtle)
                        ) {
                            Text(
                                text = if (isCustomSelected) "${state.settings.focusDefaultMinutes}m" else "Custom",
                                style = tokens.typography.labelMedium.copy(
                                    fontWeight = if (isCustomSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (isCustomSelected) tokens.colors.onAccent else tokens.colors.textSecondary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }

                    // Primary Pill CTA Button
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        when {
                            state.isRunning -> {
                                Button(
                                    onClick = viewModel::pauseFocusSession,
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = tokens.colors.accent,
                                        contentColor = tokens.colors.onAccent
                                    ),
                                    contentPadding = PaddingValues(horizontal = 28.dp, vertical = 14.dp),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Rounded.Pause, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Pause Focus", fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = {
                                        viewModel.completeFocusSession()
                                        onToggleFocusMode(false)
                                    },
                                    shape = CircleShape,
                                    border = BorderStroke(1.dp, tokens.colors.outlineSubtle),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Finish", color = tokens.colors.textPrimary)
                                }
                            }
                            state.isPaused -> {
                                Button(
                                    onClick = viewModel::resumeFocusSession,
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = tokens.colors.accent,
                                        contentColor = tokens.colors.onAccent
                                    ),
                                    contentPadding = PaddingValues(horizontal = 28.dp, vertical = 14.dp),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Resume Focus", fontWeight = FontWeight.Bold)
                                }
                                IconButton(
                                    onClick = {
                                        viewModel.resetFocusSession()
                                        onToggleFocusMode(false)
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "Reset session",
                                        tint = tokens.colors.textSecondary
                                    )
                                }
                            }
                            else -> {
                                Button(
                                    onClick = {
                                        viewModel.startFocusSession()
                                        if (!focusModeEnabled) onToggleFocusMode(true)
                                    },
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = tokens.colors.accent,
                                        contentColor = tokens.colors.onAccent
                                    ),
                                    contentPadding = PaddingValues(horizontal = 36.dp, vertical = 14.dp),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text(
                                        text = "Start Focus",
                                        style = tokens.typography.labelLarge.copy(
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                }
                            }
                        }
                    }

                    // Subtle Focus Dimming Toggle & Today's Session Summary
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(tokens.colors.surfaceSolid.copy(alpha = 0.72f))
                            .clickable { onToggleFocusMode(!focusModeEnabled) }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (focusModeEnabled) tokens.colors.accent else tokens.colors.textTertiary)
                        )
                        Text(
                            text = if (state.todayCompletedCount > 0) {
                                "Dimming ${if (focusModeEnabled) "On" else "Off"} · ${state.todayFocusMinutes}m today"
                            } else {
                                "App Dimming: ${if (focusModeEnabled) "Active" else "Off"}"
                            },
                            style = tokens.typography.labelSmall,
                            color = tokens.colors.textSecondary
                        )
                    }
                }
            }

            // 3. Bottom Quick Action Tiles (Flashlight · Internet · Bluetooth)
            item {
                val torchOn = state.torchState == TorchState.ON
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FocusQuickTile(
                        icon = if (torchOn) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                        label = "Flashlight",
                        selected = torchOn,
                        enabled = state.torchState != TorchState.UNSUPPORTED,
                        onClick = viewModel::toggleFlashlight,
                        modifier = Modifier.weight(1f)
                    )
                    FocusQuickTile(
                        icon = Icons.Rounded.Wifi,
                        label = "Internet",
                        selected = false,
                        enabled = true,
                        onClick = { viewModel.deviceControlManager.openInternetPanel() },
                        modifier = Modifier.weight(1f)
                    )
                    FocusQuickTile(
                        icon = Icons.Rounded.Bluetooth,
                        label = "Bluetooth",
                        selected = false,
                        enabled = true,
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

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
        )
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

@Composable
private fun FocusQuickTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalOmniTokens.current
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
        color = if (selected) tokens.colors.accent.copy(alpha = 0.20f) else tokens.colors.surfaceSolid,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) tokens.colors.accent.copy(alpha = 0.55f) else tokens.colors.outlineSubtle
        ),
        modifier = modifier.height(78.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) tokens.colors.accent else tokens.colors.textPrimary,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = label,
                style = tokens.typography.labelMedium.copy(
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = if (selected) tokens.colors.accent else tokens.colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
