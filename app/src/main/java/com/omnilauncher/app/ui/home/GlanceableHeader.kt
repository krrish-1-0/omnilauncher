package com.omnilauncher.app.ui.home

import android.view.KeyEvent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.omnilauncher.app.themeengine.LocalOmniTheme
import com.omnilauncher.app.ui.design.LocalOmniTokens
import com.omnilauncher.app.ui.design.OmniMotion
import com.omnilauncher.app.ui.design.components.OmniIconButton
import com.omnilauncher.app.ui.design.omniGlassSurface
import com.omnilauncher.app.ui.design.omniPressScale
import com.omnilauncher.app.ui.tour.FeatureHelpDot
import com.omnilauncher.app.ui.tour.FeatureHelpId
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun GlanceableHeader(
    batteryPercent: Int,
    nowPlaying: NowPlayingState?,
    nextEvent: CalendarEventState?,
    onMediaKey: (Int) -> Unit,
    clockStyleOverride: String = "THEME_DEFAULT",
    focusDefaultMinutes: Int = 25,
    focusModeEnabled: Boolean = false,
    showHelpDots: Boolean = true,
    onOpenSearch: (() -> Unit)? = null,
    onOpenFocus: (() -> Unit)? = null,
    onOpenThemes: (() -> Unit)? = null,
    onOpenControls: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val tokens = LocalOmniTokens.current
    val theme = LocalOmniTheme.current
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var isResumed by remember { mutableStateOf(true) }

    LifecycleResumeEffect(Unit) {
        isResumed = true
        nowMillis = System.currentTimeMillis()
        onPauseOrDispose { isResumed = false }
    }

    LaunchedEffect(isResumed) {
        while (isResumed) {
            nowMillis = System.currentTimeMillis()
            delay(15_000L)
        }
    }

    val colonAlpha = if (tokens.motion.reducedMotion || !isResumed) {
        1f
    } else {
        val pulse = rememberInfiniteTransition(label = "clockColonPulse")
        val a by pulse.animateFloat(
            initialValue = 1f,
            targetValue = 0.35f,
            animationSpec = infiniteRepeatable(
                animation = tween(1000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "colonAlpha"
        )
        a
    }

    val timeStr = remember(nowMillis) { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(nowMillis)) }
    val hourStr = remember(nowMillis) { SimpleDateFormat("HH", Locale.getDefault()).format(Date(nowMillis)) }
    val minStr = remember(nowMillis) { SimpleDateFormat("mm", Locale.getDefault()).format(Date(nowMillis)) }
    val dateStr = remember(nowMillis) { SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(nowMillis)) }
    val weekdayUpper = remember(nowMillis) { SimpleDateFormat("EEEE", Locale.getDefault()).format(Date(nowMillis)).uppercase(Locale.getDefault()) }
    val dayMonthUpper = remember(nowMillis) { SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(nowMillis)).uppercase(Locale.getDefault()) }

    val resolvedStyle = remember(clockStyleOverride, theme.config.typography.clockStyle) {
        if (clockStyleOverride.isNotBlank() && clockStyleOverride != "THEME_DEFAULT") clockStyleOverride.uppercase()
        else theme.config.typography.clockStyle.uppercase()
    }

    val clockShadow = remember(tokens.colors.directWallpaperShadow) {
        Shadow(
            color = tokens.colors.directWallpaperShadow,
            offset = Offset(0f, 2f),
            blurRadius = 10f
        )
    }

    Box(modifier = modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) {
        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            when (resolvedStyle) {
                "CONCENTRIC_HUD_DIAL", "STAR_COMPASS_DIAL" -> {
                    Box(modifier = Modifier.size(144.dp), contentAlignment = Alignment.Center) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawArc(tokens.colors.accent.copy(alpha = 0.22f), 0f, 360f, false, style = Stroke(5f))
                            drawArc(tokens.colors.accent, -90f, (batteryPercent / 100f) * 360f, false, style = Stroke(5.5f, cap = StrokeCap.Round))
                            drawCircle(tokens.colors.accentSecondary.copy(alpha = 0.42f), radius = size.minDimension * 0.40f, style = Stroke(1.8f))
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            AnimatedTimeText(
                                timeStr = timeStr,
                                reducedMotion = tokens.motion.reducedMotion,
                                style = tokens.typography.headlineLarge.copy(
                                    fontSize = (34f * tokens.typography.fontScale).sp,
                                    letterSpacing = (-1.2).sp,
                                    fontFeatureSettings = "tnum",
                                    shadow = clockShadow
                                ),
                                color = tokens.colors.directWallpaperText
                            )
                            Text(
                                text = "$dateStr · $batteryPercent%",
                                style = tokens.typography.labelMedium.copy(shadow = clockShadow),
                                color = tokens.colors.directWallpaperText.copy(alpha = 0.88f)
                            )
                        }
                    }
                }
                "STACKED_BOLD" -> {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = hourStr,
                            style = tokens.typography.displayHero.copy(
                                fontWeight = FontWeight.Black,
                                letterSpacing = (-2).sp,
                                shadow = clockShadow
                            ),
                            color = tokens.colors.directWallpaperText
                        )
                        Text(
                            text = minStr,
                            style = tokens.typography.displayHero.copy(
                                fontWeight = FontWeight.Black,
                                letterSpacing = (-2).sp,
                                shadow = clockShadow
                            ),
                            color = tokens.colors.accent
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "$dateStr · $batteryPercent%",
                            style = tokens.typography.labelMedium.copy(shadow = clockShadow),
                            color = tokens.colors.directWallpaperText.copy(alpha = 0.88f)
                        )
                    }
                }
                "ANALOG_CLASSIC" -> {
                    val cal = remember(nowMillis) { Calendar.getInstance().apply { timeInMillis = nowMillis } }
                    val minAng = cal.get(Calendar.MINUTE) * 6f
                    val hrAng = ((cal.get(Calendar.HOUR) % 12) + cal.get(Calendar.MINUTE) / 60f) * 30f
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        Canvas(modifier = Modifier.size(74.dp)) {
                            val c = Offset(size.width / 2f, size.height / 2f)
                            val r = size.minDimension / 2f - 3f
                            drawCircle(tokens.colors.accent.copy(alpha = 0.50f), r, c, style = Stroke(2.2f))
                            rotate(hrAng, c) { drawLine(tokens.colors.directWallpaperText, c, Offset(c.x, c.y - r * 0.48f), 4f, StrokeCap.Round) }
                            rotate(minAng, c) { drawLine(tokens.colors.accent, c, Offset(c.x, c.y - r * 0.74f), 2.8f, StrokeCap.Round) }
                            drawCircle(tokens.colors.accentSecondary, 3.5f, c)
                        }
                        Column {
                            AnimatedTimeText(
                                timeStr = timeStr,
                                reducedMotion = tokens.motion.reducedMotion,
                                style = tokens.typography.headlineLarge.copy(
                                    fontSize = (36f * tokens.typography.fontScale).sp,
                                    fontWeight = FontWeight.Light,
                                    letterSpacing = (-1.2).sp,
                                    fontFeatureSettings = "tnum",
                                    shadow = clockShadow
                                ),
                                color = tokens.colors.directWallpaperText
                            )
                            Text(
                                text = "$dateStr · $batteryPercent%",
                                style = tokens.typography.labelMedium.copy(shadow = clockShadow),
                                color = tokens.colors.directWallpaperText.copy(alpha = 0.88f)
                            )
                        }
                    }
                }
                "NEON_GLOW" -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .omniGlassSurface(shape = RoundedCornerShape(22.dp), strong = true, accentBorder = true)
                            .padding(horizontal = 24.dp, vertical = 12.dp)
                    ) {
                        AnimatedTimeText(
                            timeStr = timeStr,
                            reducedMotion = tokens.motion.reducedMotion,
                            style = tokens.typography.headlineLarge.copy(
                                fontSize = (42f * tokens.typography.fontScale).sp,
                                fontFamily = FontFamily.Monospace,
                                fontFeatureSettings = "tnum"
                            ),
                            color = tokens.colors.accent
                        )
                        Text(
                            text = "$dateStr · $batteryPercent%",
                            style = tokens.typography.labelMedium,
                            color = tokens.colors.textSecondary
                        )
                    }
                }
                "COMPACT_INLINE" -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AnimatedTimeText(
                            timeStr = timeStr,
                            reducedMotion = tokens.motion.reducedMotion,
                            style = tokens.typography.headlineLarge.copy(
                                fontSize = (34f * tokens.typography.fontScale).sp,
                                fontFeatureSettings = "tnum",
                                shadow = clockShadow
                            ),
                            color = tokens.colors.directWallpaperText
                        )
                        Text(
                            text = "$dateStr · $batteryPercent%",
                            style = tokens.typography.labelMedium.copy(shadow = clockShadow),
                            color = tokens.colors.directWallpaperText.copy(alpha = 0.88f)
                        )
                    }
                }
                "EDITORIAL_ATELIER" -> {
                    val styledClock = buildAnnotatedString {
                        withStyle(SpanStyle(color = tokens.colors.directWallpaperText, fontWeight = FontWeight.Light)) {
                            append(hourStr)
                        }
                        withStyle(SpanStyle(color = tokens.colors.accent.copy(alpha = colonAlpha), fontWeight = FontWeight.Normal)) {
                            append(":")
                        }
                        withStyle(SpanStyle(color = tokens.colors.directWallpaperText, fontWeight = FontWeight.SemiBold)) {
                            append(minStr)
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = styledClock,
                            style = tokens.typography.displayHero.copy(
                                fontSize = (54f * tokens.typography.fontScale).sp,
                                letterSpacing = (-2.2).sp,
                                fontFeatureSettings = "tnum",
                                shadow = clockShadow
                            ),
                            maxLines = 1
                        )

                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.semantics {
                                contentDescription = "$dateStr, battery $batteryPercent percent"
                            }
                        ) {
                            Text(
                                text = weekdayUpper,
                                style = tokens.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 1.6.sp,
                                    shadow = clockShadow
                                ),
                                color = tokens.colors.accent,
                                maxLines = 1
                            )
                            Text(
                                text = dayMonthUpper,
                                style = tokens.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Medium,
                                    letterSpacing = 0.6.sp,
                                    shadow = clockShadow
                                ),
                                color = tokens.colors.directWallpaperText,
                                maxLines = 1
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .omniGlassSurface(shape = CircleShape, strong = false, borderWidth = 0.7.dp)
                                    .padding(horizontal = 9.dp, vertical = 4.dp)
                            ) {
                                Canvas(modifier = Modifier.size(13.dp)) {
                                    drawArc(
                                        color = tokens.colors.textTertiary.copy(alpha = 0.35f),
                                        startAngle = 0f,
                                        sweepAngle = 360f,
                                        useCenter = false,
                                        style = Stroke(width = 2.2.dp.toPx())
                                    )
                                    drawArc(
                                        color = tokens.colors.accent,
                                        startAngle = -90f,
                                        sweepAngle = (batteryPercent.coerceIn(0, 100) / 100f) * 360f,
                                        useCenter = false,
                                        style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                                    )
                                }
                                Text(
                                    text = "$batteryPercent%",
                                    style = tokens.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = tokens.colors.textPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
                else -> {
                    // Reference Mineral Two-Weight Clock + Top-Right Frosted Focus Pill + Single-Line Glance
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 4.dp),
                        horizontalAlignment = Alignment.Start,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = buildAnnotatedString {
                                    withStyle(
                                        SpanStyle(
                                            fontWeight = FontWeight.ExtraLight,
                                            color = tokens.colors.directWallpaperText
                                        )
                                    ) { append(hourStr) }
                                    withStyle(
                                        SpanStyle(
                                            fontWeight = FontWeight.Light,
                                            color = tokens.colors.directWallpaperText.copy(alpha = colonAlpha)
                                        )
                                    ) { append(":") }
                                    withStyle(
                                        SpanStyle(
                                            fontWeight = FontWeight.SemiBold,
                                            color = tokens.colors.directWallpaperText
                                        )
                                    ) { append(minStr) }
                                },
                                style = tokens.typography.displayHero.copy(
                                    fontSize = (62f * tokens.typography.fontScale).sp,
                                    lineHeight = (66f * tokens.typography.fontScale).sp,
                                    letterSpacing = (-1.5).sp,
                                    fontFeatureSettings = "tnum",
                                    shadow = clockShadow
                                ),
                                maxLines = 1
                            )

                            if (onOpenFocus != null) {
                                Row(
                                    modifier = Modifier
                                        .omniGlassSurface(
                                            shape = CircleShape,
                                            strong = false,
                                            borderWidth = 0.9.dp,
                                            accentBorder = focusModeEnabled
                                        )
                                        .omniPressScale(0.95f, onClick = onOpenFocus)
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (focusModeEnabled) tokens.colors.accent.copy(alpha = 0.35f)
                                                else Color.White.copy(alpha = 0.22f)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (focusModeEnabled) tokens.colors.accent else Color.White
                                                )
                                        )
                                    }
                                    Text(
                                        text = if (focusModeEnabled) "Focus · ${focusDefaultMinutes}m" else "Focus",
                                        style = tokens.typography.labelLarge.copy(
                                            fontWeight = FontWeight.Medium,
                                            shadow = clockShadow
                                        ),
                                        color = tokens.colors.directWallpaperText,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = dateStr,
                                style = tokens.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.Medium,
                                    shadow = clockShadow
                                ),
                                color = tokens.colors.directWallpaperText.copy(alpha = 0.92f),
                                maxLines = 1
                            )
                            Text(
                                text = "·",
                                style = tokens.typography.bodyMedium.copy(shadow = clockShadow),
                                color = tokens.colors.directWallpaperText.copy(alpha = 0.70f)
                            )
                            Icon(
                                imageVector = Icons.Rounded.WbSunny,
                                contentDescription = null,
                                tint = tokens.colors.directWallpaperText.copy(alpha = 0.92f),
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "$batteryPercent%",
                                style = tokens.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.Medium,
                                    shadow = clockShadow
                                ),
                                color = tokens.colors.directWallpaperText.copy(alpha = 0.92f),
                                maxLines = 1
                            )
                            nextEvent?.let { ev ->
                                Text(
                                    text = "·",
                                    style = tokens.typography.bodyMedium.copy(shadow = clockShadow),
                                    color = tokens.colors.directWallpaperText.copy(alpha = 0.70f)
                                )
                                Icon(
                                    imageVector = Icons.Rounded.CalendarToday,
                                    contentDescription = null,
                                    tint = tokens.colors.directWallpaperText.copy(alpha = 0.90f),
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "${ev.timeLabel} ${ev.title}",
                                    style = tokens.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.Medium,
                                        shadow = clockShadow
                                    ),
                                    color = tokens.colors.directWallpaperText.copy(alpha = 0.92f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                            }
                        }
                    }
                }
            }

            // Smooth spring-animated Now Playing capsule with live 3-bar mini visualizer
            AnimatedVisibility(
                visible = nowPlaying != null,
                enter = fadeIn(tween(220)) + expandVertically(OmniMotion.fluidSpring()),
                exit = fadeOut(tween(160)) + shrinkVertically(tween(180))
            ) {
                nowPlaying?.let { media ->
                    Column {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 54.dp)
                                .omniGlassSurface(shape = CircleShape, strong = true, accentBorder = media.isPlaying)
                                .padding(start = 10.dp, end = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(tokens.colors.accent.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (media.isPlaying && !tokens.motion.reducedMotion && isResumed) {
                                    MiniMediaBars(color = tokens.colors.accent)
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.MusicNote,
                                        contentDescription = null,
                                        tint = tokens.colors.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = media.title,
                                style = tokens.typography.labelLarge,
                                color = tokens.colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            OmniIconButton(
                                icon = if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (media.isPlaying) "Pause media" else "Play media",
                                onClick = { onMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) },
                                tint = tokens.colors.accent,
                                tonal = true,
                                iconSize = 22.dp
                            )
                            OmniIconButton(
                                icon = Icons.Rounded.SkipNext,
                                contentDescription = "Next track",
                                onClick = { onMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT) },
                                tint = tokens.colors.textPrimary,
                                iconSize = 20.dp
                            )
                        }
                    }
                }
            }

            // Smooth spring-animated Next Calendar Event pill
            AnimatedVisibility(
                visible = nextEvent != null,
                enter = fadeIn(tween(220)) + expandVertically(OmniMotion.fluidSpring()),
                exit = fadeOut(tween(160)) + shrinkVertically(tween(180))
            ) {
                nextEvent?.let { event ->
                    Column {
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .omniGlassSurface(shape = CircleShape, strong = true)
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(tokens.colors.accentSecondary)
                            )
                            Text(
                                text = "${event.title} · ${event.timeLabel}",
                                style = tokens.typography.labelMedium,
                                color = tokens.colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            val showLegacyPillRow = resolvedStyle in setOf("CONCENTRIC_HUD_DIAL", "STAR_COMPASS_DIAL", "STACKED_BOLD", "ANALOG_CLASSIC", "NEON_GLOW", "COMPACT_INLINE", "EDITORIAL_ATELIER")
            if (showLegacyPillRow && (onOpenSearch != null || onOpenFocus != null || onOpenThemes != null || onOpenControls != null)) {
                Spacer(Modifier.height(12.dp))
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onOpenSearch != null) {
                        item {
                            UpperFeaturePill(
                                icon = Icons.Rounded.Search,
                                label = "Search",
                                onClick = onOpenSearch
                            )
                        }
                    }
                    if (onOpenFocus != null) {
                        item {
                            UpperFeaturePill(
                                icon = Icons.Rounded.SelfImprovement,
                                label = "Focus",
                                onClick = onOpenFocus
                            )
                        }
                    }
                    if (onOpenThemes != null) {
                        item {
                            UpperFeaturePill(
                                icon = Icons.Rounded.Palette,
                                label = "Themes",
                                onClick = onOpenThemes
                            )
                        }
                    }
                    if (onOpenControls != null) {
                        item {
                            UpperFeaturePill(
                                icon = Icons.Rounded.Tune,
                                label = "Controls",
                                onClick = onOpenControls
                            )
                        }
                    }
                }
            }
        }

        FeatureHelpDot(
            helpId = FeatureHelpId.HOME_CLOCK,
            enabled = showHelpDots,
            modifier = Modifier.align(Alignment.TopEnd)
        )
    }
}

@Composable
private fun AnimatedTimeText(
    timeStr: String,
    reducedMotion: Boolean,
    style: androidx.compose.ui.text.TextStyle,
    color: Color
) {
    if (reducedMotion) {
        Text(text = timeStr, style = style, color = color, maxLines = 1)
    } else {
        AnimatedContent(
            targetState = timeStr,
            transitionSpec = {
                (fadeIn(tween(240)) + slideInVertically(tween(240)) { it / 4 }) togetherWith
                    (fadeOut(tween(180)) + slideOutVertically(tween(180)) { -it / 4 })
            },
            label = "clockTimeSlide"
        ) { target ->
            Text(text = target, style = style, color = color, maxLines = 1)
        }
    }
}

@Composable
private fun MiniMediaBars(color: Color) {
    val inf = rememberInfiniteTransition(label = "miniEq")
    val b1 by inf.animateFloat(0.25f, 1.0f, infiniteRepeatable(tween(420, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "b1")
    val b2 by inf.animateFloat(0.95f, 0.30f, infiniteRepeatable(tween(340, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "b2")
    val b3 by inf.animateFloat(0.35f, 0.88f, infiniteRepeatable(tween(490, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "b3")

    Canvas(modifier = Modifier.size(16.dp)) {
        val barW = size.width / 5f
        val heights = floatArrayOf(b1, b2, b3)
        for (i in 0..2) {
            val h = size.height * heights[i]
            drawRoundRect(
                color = color,
                topLeft = Offset(i * barW * 1.8f + barW * 0.2f, size.height - h),
                size = Size(barW, h),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f)
            )
        }
    }
}

@Composable
private fun UpperFeaturePill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    val tokens = LocalOmniTokens.current
    Row(
        modifier = Modifier
            .heightIn(min = 42.dp)
            .omniGlassSurface(shape = CircleShape, strong = true, borderWidth = 0.9.dp)
            .omniPressScale(0.94f, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tokens.colors.accent,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            style = tokens.typography.labelLarge,
            color = tokens.colors.textPrimary,
            maxLines = 1
        )
    }
}
