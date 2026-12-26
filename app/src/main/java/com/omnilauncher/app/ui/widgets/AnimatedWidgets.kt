package com.omnilauncher.app.ui.widgets

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import android.view.KeyEvent
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.omnilauncher.app.core.glance.LiveWeatherSnapshot
import com.omnilauncher.app.core.glance.OpenMeteoWeatherClient
import com.omnilauncher.app.ui.design.LocalOmniTokens
import com.omnilauncher.app.ui.design.omniGlassSurface
import com.omnilauncher.app.ui.tour.FeatureHelpDot
import com.omnilauncher.app.ui.tour.FeatureHelpId
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.*

@Composable
private fun OmniWidgetCard(
    title: String,
    subtitle: String,
    showHelpDots: Boolean,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val tokens = LocalOmniTokens.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .omniGlassSurface(shape = RoundedCornerShape(22.dp), strong = true)
            .padding(16.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Text(title, style = tokens.typography.titleMedium, color = tokens.colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(subtitle, style = tokens.typography.labelSmall, color = tokens.colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.width(6.dp))
                FeatureHelpDot(FeatureHelpId.ANIMATED_WIDGETS, enabled = showHelpDots)
            }
            trailing?.invoke()
        }
        Spacer(Modifier.height(12.dp))
        content()
    }
}

// 1. 4-7-8 Breathing Ring
@Composable
fun AnimatedBreathingWidget(showHelpDots: Boolean = true, modifier: Modifier = Modifier) {
    val tokens = LocalOmniTokens.current
    var running by remember { mutableStateOf(false) }
    var isResumed by remember { mutableStateOf(true) }
    var phaseLabel by remember { mutableStateOf("Tap to Begin") }
    var secondsLeft by remember { mutableIntStateOf(0) }
    var progress by remember { mutableFloatStateOf(0f) }

    LifecycleResumeEffect(Unit) {
        isResumed = true
        onPauseOrDispose { isResumed = false }
    }

    LaunchedEffect(running, isResumed) {
        if (!running) {
            phaseLabel = "Tap to Begin"
            secondsLeft = 0
            progress = 0f
            return@LaunchedEffect
        }
        if (!isResumed) return@LaunchedEffect
        val start = withFrameNanos { it }
        val total = 19_000L
        while (running && isActive && isResumed) {
            withFrameNanos { now ->
                val elapsed = ((now - start) / 1_000_000L) % total
                when {
                    elapsed < 4_000L -> {
                        phaseLabel = "Inhale"
                        secondsLeft = ((4_000L - elapsed) / 1000L).toInt() + 1
                        progress = FastOutSlowInEasing.transform(elapsed / 4000f)
                    }
                    elapsed < 11_000L -> {
                        phaseLabel = "Hold"
                        secondsLeft = ((11_000L - elapsed) / 1000L).toInt() + 1
                        progress = 1f
                    }
                    else -> {
                        phaseLabel = "Exhale"
                        secondsLeft = ((total - elapsed) / 1000L).toInt() + 1
                        progress = 1f - FastOutSlowInEasing.transform((elapsed - 11_000L) / 8000f)
                    }
                }
            }
        }
    }

    val ringScale = if (running) 0.44f + progress * 0.54f else 0.50f
    OmniWidgetCard(
        title = "4-7-8 Calm Breathing",
        subtitle = if (running) "Cadence active" else "Stress reset guide",
        showHelpDots = showHelpDots,
        modifier = modifier.clickable { running = !running },
        trailing = {
            FilledTonalButton(onClick = { running = !running }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
                Text(if (running) "Stop" else "Start", fontSize = 11.sp)
            }
        }
    ) {
        Row(modifier = Modifier.fillMaxWidth().height(116.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(110.dp), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val c = Offset(size.width / 2f, size.height / 2f)
                    val baseR = (size.minDimension / 2f) * ringScale
                    drawCircle(tokens.colors.accent.copy(alpha = 0.22f), radius = baseR * 1.15f, center = c)
                    drawCircle(tokens.colors.accent.copy(alpha = 0.72f), radius = baseR, center = c, style = Stroke(3f))
                    drawCircle(tokens.colors.accentSecondary.copy(alpha = 0.55f), radius = baseR * 0.72f, center = c, style = Stroke(2f))
                }
                Text(if (running && secondsLeft > 0) "$secondsLeft" else "4·7·8", color = tokens.colors.textPrimary, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(phaseLabel, color = tokens.colors.accent, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = when (phaseLabel) {
                        "Inhale" -> "Breathe in gently through your nose."
                        "Hold" -> "Keep shoulders soft and relaxed."
                        "Exhale" -> "Release smoothly and slowly."
                        else -> "Tap anywhere on this card to start a calm cycle."
                    },
                    color = tokens.colors.textSecondary,
                    fontSize = 12.sp
                )
            }
        }
    }
}

// 2. 12-Bar Animated Media Equalizer (lifecycle-aware + reducedMotion-safe)
@Composable
fun AnimatedMediaEqualizerWidget(showHelpDots: Boolean = true, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val tokens = LocalOmniTokens.current
    val audioManager = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
    var isPlaying by remember { mutableStateOf(audioManager?.isMusicActive == true) }
    var isResumed by remember { mutableStateOf(true) }
    var tSec by remember { mutableFloatStateOf(0f) }

    LifecycleResumeEffect(Unit) {
        isResumed = true
        isPlaying = audioManager?.isMusicActive == true
        onPauseOrDispose { isResumed = false }
    }

    LaunchedEffect(isPlaying, isResumed, tokens.motion.reducedMotion) {
        if (!isPlaying || !isResumed || tokens.motion.reducedMotion) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (isPlaying && isResumed && isActive) {
            withFrameNanos { now ->
                tSec += ((now - last).coerceAtLeast(0L)) / 1e9f
                last = now
            }
        }
    }

    val gain by animateFloatAsState(if (isPlaying) 1f else 0.16f, tween(300), label = "eqGain")

    fun sendMedia(code: Int) {
        val am = audioManager ?: return
        val now = SystemClock.uptimeMillis()
        am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, code, 0))
        am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, code, 0))
    }

    OmniWidgetCard(
        title = "Media Equalizer",
        subtitle = if (isPlaying) "12-band spectrum active" else "Tap play to control media",
        showHelpDots = showHelpDots,
        modifier = modifier
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(58.dp)) {
            val bars = 12
            val gap = 6.dp.toPx()
            val bw = ((size.width - gap * (bars - 1)) / bars).coerceAtLeast(2f)
            for (i in 0 until bars) {
                val wv = 0.5f * sin(tSec * (4.2f + (i % 4)) + i * 0.6f) + 0.5f * cos(tSec * 2.9f + i)
                val norm = ((wv + 1f) * 0.5f).coerceIn(0.12f, 1f)
                val h = size.height * (norm * gain).coerceIn(0.10f, 1f)
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(tokens.colors.accent, tokens.colors.accentSecondary.copy(alpha = 0.45f))),
                    topLeft = Offset(i * (bw + gap), size.height - h),
                    size = Size(bw, h),
                    cornerRadius = CornerRadius(bw / 2f, bw / 2f)
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { sendMedia(KeyEvent.KEYCODE_MEDIA_PREVIOUS) }) {
                Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = tokens.colors.textPrimary)
            }
            Spacer(Modifier.width(12.dp))
            FilledIconButton(
                onClick = { sendMedia(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE); isPlaying = !isPlaying },
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = tokens.colors.accent)
            ) {
                Icon(if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = "Play/Pause", tint = tokens.colors.onAccent)
            }
            Spacer(Modifier.width(12.dp))
            IconButton(onClick = { sendMedia(KeyEvent.KEYCODE_MEDIA_NEXT) }) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = tokens.colors.textPrimary)
            }
        }
    }
}

// 3. Sweeping Telemetry Radar (Live Battery, RAM, Storage)
@Composable
fun AnimatedTelemetryRadarWidget(showHelpDots: Boolean = true, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val tokens = LocalOmniTokens.current
    var batteryPct by remember { mutableIntStateOf(100) }
    var ramPct by remember { mutableIntStateOf(0) }
    var storagePct by remember { mutableIntStateOf(0) }

    var isResumed by remember { mutableStateOf(true) }
    LifecycleResumeEffect(Unit) {
        isResumed = true
        onPauseOrDispose { isResumed = false }
    }

    LaunchedEffect(isResumed) {
        while (isResumed) {
            val bIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val lvl = bIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scl = bIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
            if (lvl >= 0 && scl > 0) batteryPct = ((lvl * 100f) / scl).roundToInt().coerceIn(0, 100)

            runCatching {
                val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                val memInfo = ActivityManager.MemoryInfo()
                am?.getMemoryInfo(memInfo)
                if (memInfo.totalMem > 0L) {
                    val usedMem = (memInfo.totalMem - memInfo.availMem).coerceAtLeast(0L)
                    ramPct = ((usedMem * 100f) / memInfo.totalMem).roundToInt().coerceIn(0, 100)
                }
            }

            runCatching {
                val stat = StatFs(Environment.getDataDirectory().path)
                val total = stat.totalBytes.coerceAtLeast(1L)
                val used = (total - stat.availableBytes).coerceAtLeast(0L)
                storagePct = ((used * 100f) / total).roundToInt().coerceIn(0, 100)
            }
            delay(3_000L)
        }
    }

    val sweep = if (tokens.motion.reducedMotion || !isResumed) {
        45f
    } else {
        val inf = rememberInfiniteTransition(label = "radar")
        val s by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(2800, easing = LinearEasing)), label = "sweep")
        s
    }

    OmniWidgetCard(title = "Telemetry Radar", subtitle = "Live Battery • RAM • Storage", showHelpDots = showHelpDots, modifier = modifier) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Canvas(modifier = Modifier.size(96.dp)) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val r = size.minDimension / 2f - 4f
                listOf(1f, 0.66f, 0.33f).forEach { f ->
                    drawCircle(tokens.colors.accent.copy(alpha = 0.25f), r * f, c, style = Stroke(1.5f))
                }
                rotate(sweep, c) {
                    drawArc(
                        brush = Brush.sweepGradient(listOf(Color.Transparent, tokens.colors.accent.copy(alpha = 0.5f)), c),
                        startAngle = 0f, sweepAngle = 90f, useCenter = true,
                        topLeft = Offset(c.x - r, c.y - r), size = Size(r * 2f, r * 2f)
                    )
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TelemetryBar("Battery", batteryPct, tokens.colors.accent)
                TelemetryBar("Device RAM", ramPct, tokens.colors.accentSecondary)
                TelemetryBar("Storage", storagePct, tokens.colors.warning)
            }
        }
    }
}

@Composable
private fun TelemetryBar(label: String, pct: Int, color: Color) {
    val tokens = LocalOmniTokens.current
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = tokens.colors.textSecondary, fontSize = 11.sp)
            Text("$pct%", color = tokens.colors.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        LinearProgressIndicator(
            progress = { (pct / 100f).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(4.dp)),
            color = color,
            trackColor = color.copy(alpha = 0.18f)
        )
    }
}

// 4. Animated Weather Card
private enum class PreviewWeather(val label: String, val temp: String, val aqi: String) {
    SUNNY("Clear Sunny", "28°", "AQI 32 • Good"),
    RAIN("Light Rain", "21°", "AQI 18 • Fresh"),
    NIGHT("Starlit Night", "19°", "AQI 24 • Clear"),
    CLOUDY("Soft Clouds", "24°", "AQI 40 • Good")
}

@Composable
fun AnimatedWeatherCardWidget(showHelpDots: Boolean = true, modifier: Modifier = Modifier) {
    val tokens = LocalOmniTokens.current
    var refreshTick by remember { mutableIntStateOf(0) }
    var liveWeather by remember { mutableStateOf<LiveWeatherSnapshot?>(null) }
    var isResumed by remember { mutableStateOf(true) }

    LifecycleResumeEffect(Unit) {
        isResumed = true
        onPauseOrDispose { isResumed = false }
    }

    LaunchedEffect(refreshTick) {
        liveWeather = (OpenMeteoWeatherClient.fetchCurrentWeather(location = null, forceRefresh = refreshTick > 0) as? com.omnilauncher.app.core.platform.ActionResult.Success)?.value
    }

    val weather = remember(liveWeather) {
        val w = liveWeather
        when {
            w == null -> PreviewWeather.SUNNY
            !w.isDay -> PreviewWeather.NIGHT
            w.condition.contains("Rain", true) || w.condition.contains("Thunder", true) -> PreviewWeather.RAIN
            w.condition.contains("Cloud", true) || w.condition.contains("Overcast", true) || w.condition.contains("Fog", true) -> PreviewWeather.CLOUDY
            else -> PreviewWeather.SUNNY
        }
    }

    val phase = if (tokens.motion.reducedMotion || !isResumed) {
        0f
    } else {
        val inf = rememberInfiniteTransition(label = "weather")
        val p by inf.animateFloat(0f, 6.2831855f, infiniteRepeatable(tween(4200, easing = LinearEasing)), label = "wPhase")
        p
    }

    OmniWidgetCard(
        title = if (liveWeather?.isLive == true) "Live Weather" else "Animated Weather",
        subtitle = if (liveWeather?.isLive == true) "Open-Meteo live • Tap to refresh" else "Tap card to refresh live weather",
        showHelpDots = showHelpDots,
        modifier = modifier.clickable { refreshTick++ }
    ) {
        Row(modifier = Modifier.fillMaxWidth().height(84.dp), verticalAlignment = Alignment.CenterVertically) {
            Canvas(modifier = Modifier.size(84.dp)) {
                val cx = size.width / 2f; val cy = size.height / 2f
                when (weather) {
                    PreviewWeather.SUNNY -> {
                        drawCircle(Color(0xFFFBBF24), radius = 22f, center = Offset(cx, cy))
                        for (i in 0 until 8) {
                            val a = phase + i * (PI / 4.0).toFloat()
                            drawLine(Color(0xFFFDE047), Offset(cx + cos(a) * 28f, cy + sin(a) * 28f), Offset(cx + cos(a) * 38f, cy + sin(a) * 38f), 3f, StrokeCap.Round)
                        }
                    }
                    PreviewWeather.RAIN -> {
                        drawRoundRect(Color(0xFF94A3B8), Offset(cx - 28f, cy - 22f), Size(56f, 24f), CornerRadius(12f, 12f))
                        for (i in 0 until 4) {
                            val dropY = ((phase * 14f + i * 11f) % 28f) + cy + 6f
                            drawLine(Color(0xFF38BDF8), Offset(cx - 18f + i * 12f, dropY), Offset(cx - 21f + i * 12f, dropY + 10f), 3f, StrokeCap.Round)
                        }
                    }
                    PreviewWeather.NIGHT -> {
                        drawCircle(Color(0xFFE2E8F0), radius = 18f, center = Offset(cx - 4f, cy))
                        drawCircle(tokens.colors.surfaceSolid, radius = 15f, center = Offset(cx + 4f, cy - 4f))
                        for (i in 0 until 5) {
                            val alpha = 0.35f + 0.65f * ((sin(phase * 2f + i * 1.4f) + 1f) * 0.5f)
                            drawCircle(Color.White.copy(alpha = alpha), radius = 2.6f, center = Offset(14f + i * 15f, 14f + (i % 2) * 44f))
                        }
                    }
                    PreviewWeather.CLOUDY -> {
                        val dx = sin(phase) * 7f
                        drawRoundRect(Color(0xFFCBD5E1).copy(alpha = 0.85f), Offset(cx - 28f + dx, cy - 8f), Size(56f, 24f), CornerRadius(12f, 12f))
                        drawCircle(Color(0xFFE2E8F0), radius = 15f, center = Offset(cx - 8f + dx, cy - 10f))
                        drawCircle(Color(0xFFF1F5F9), radius = 12f, center = Offset(cx + 10f + dx, cy - 6f))
                    }
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(liveWeather?.let { "${it.tempC}°" } ?: weather.temp, color = tokens.colors.textPrimary, fontSize = 32.sp, fontWeight = FontWeight.Bold)
                Text(liveWeather?.condition ?: weather.label, color = tokens.colors.accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(liveWeather?.let { "Wind ${it.windKmh} km/h • ${it.cityLabel}" } ?: weather.aqi, color = tokens.colors.textSecondary, fontSize = 11.sp)
            }
        }
    }
}

// 5. Interactive Quick Checklist (DataStore JSON backed)
@Serializable
data class QuickTaskItem(val id: String, val text: String, val done: Boolean = false)

private val checklistJson = Json { ignoreUnknownKeys = true }

@Composable
fun InteractiveQuickChecklistWidget(
    tasksJson: String,
    onTasksJsonChange: (String) -> Unit,
    showHelpDots: Boolean = true,
    modifier: Modifier = Modifier
) {
    val tokens = LocalOmniTokens.current
    val tasks = remember(tasksJson) {
        runCatching { checklistJson.decodeFromString<List<QuickTaskItem>>(tasksJson) }
            .getOrDefault(emptyList())
    }
    var draft by remember { mutableStateOf("") }

    fun save(updated: List<QuickTaskItem>) {
        onTasksJsonChange(checklistJson.encodeToString(updated))
    }

    fun addTask() {
        val clean = draft.trim()
        if (clean.isNotEmpty()) {
            save(tasks + QuickTaskItem(UUID.randomUUID().toString(), clean, false))
            draft = ""
        }
    }

    OmniWidgetCard(
        title = "Quick Checklist",
        subtitle = "${tasks.count { it.done }}/${tasks.size} completed",
        showHelpDots = showHelpDots,
        modifier = modifier
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = { Text("Add a quick task…", fontSize = 13.sp) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { addTask() }),
                modifier = Modifier.weight(1f)
            )
            FilledIconButton(
                onClick = ::addTask,
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = tokens.colors.accent)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add Task", tint = tokens.colors.onAccent)
            }
        }
        if (tasks.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                tasks.forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(tokens.colors.surfaceRaised)
                            .clickable {
                                save(tasks.map { if (it.id == item.id) it.copy(done = !it.done) else it })
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (item.done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (item.done) tokens.colors.accent else tokens.colors.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = item.text,
                            color = if (item.done) tokens.colors.textSecondary else tokens.colors.textPrimary,
                            textDecoration = if (item.done) TextDecoration.LineThrough else TextDecoration.None,
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { save(tasks.filterNot { it.id == item.id }) },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Delete", tint = tokens.colors.textSecondary, modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }
        }
    }
}

// 6. Sweeping Analog + Digital Hybrid Clock (lifecycle-aware + reducedMotion-safe)
@Composable
fun AnimatedHybridClockWidget(showHelpDots: Boolean = true, modifier: Modifier = Modifier) {
    val tokens = LocalOmniTokens.current
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var isResumed by remember { mutableStateOf(true) }

    LifecycleResumeEffect(Unit) {
        isResumed = true
        nowMs = System.currentTimeMillis()
        onPauseOrDispose { isResumed = false }
    }

    LaunchedEffect(isResumed, tokens.motion.reducedMotion) {
        if (!isResumed) return@LaunchedEffect
        if (tokens.motion.reducedMotion) {
            while (isResumed && isActive) {
                nowMs = System.currentTimeMillis()
                delay(1000L)
            }
        } else {
            while (isResumed && isActive) {
                withFrameNanos { nowMs = System.currentTimeMillis() }
            }
        }
    }

    val cal = remember(nowMs / 1000L) { Calendar.getInstance().apply { timeInMillis = nowMs } }
    val secSmooth = if (tokens.motion.reducedMotion) {
        cal.get(Calendar.SECOND).toFloat()
    } else {
        cal.get(Calendar.SECOND) + (nowMs % 1000L) / 1000f
    }
    val minAngle = (cal.get(Calendar.MINUTE) + secSmooth / 60f) * 6f
    val hourAngle = ((cal.get(Calendar.HOUR) % 12) + cal.get(Calendar.MINUTE) / 60f) * 30f
    val digitalStr = remember(nowMs / 1000L) { SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(nowMs)) }
    val dateStr = remember(nowMs / 60_000L) { SimpleDateFormat("EEEE, MMM d", Locale.US).format(Date(nowMs)) }

    OmniWidgetCard(
        title = "Hybrid Chronometer",
        subtitle = if (tokens.motion.reducedMotion) "Analog + digital clock" else "Smooth sweeping analog + digital",
        showHelpDots = showHelpDots,
        modifier = modifier
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Canvas(modifier = Modifier.size(92.dp)) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val r = size.minDimension / 2f - 4f
                drawCircle(tokens.colors.outlineSubtle, r, c, style = Stroke(2.5f))
                for (i in 0 until 12) {
                    val a = (i * 30f - 90f) * 0.017453292f
                    drawLine(
                        tokens.colors.textSecondary.copy(alpha = 0.6f),
                        Offset(c.x + cos(a) * (r - 8f), c.y + sin(a) * (r - 8f)),
                        Offset(c.x + cos(a) * (r - 2f), c.y + sin(a) * (r - 2f)),
                        2f
                    )
                }
                rotate(hourAngle, c) { drawLine(tokens.colors.textPrimary, c, Offset(c.x, c.y - r * 0.48f), 4f, StrokeCap.Round) }
                rotate(minAngle, c) { drawLine(tokens.colors.accent, c, Offset(c.x, c.y - r * 0.72f), 3f, StrokeCap.Round) }
                rotate(secSmooth * 6f, c) { drawLine(tokens.colors.accentSecondary, c, Offset(c.x, c.y - r * 0.82f), 1.8f, StrokeCap.Round) }
                drawCircle(tokens.colors.accent, 4f, c)
            }
            Spacer(Modifier.width(16.dp))
            Column {
                Text(digitalStr, color = tokens.colors.textPrimary, fontSize = 26.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                Text(dateStr, color = tokens.colors.textSecondary, fontSize = 12.sp)
            }
        }
    }
}
