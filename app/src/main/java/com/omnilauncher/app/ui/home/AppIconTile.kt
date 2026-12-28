package com.omnilauncher.app.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnilauncher.app.core.launcher.BuiltInIconPack
import com.omnilauncher.app.core.launcher.IconCache
import com.omnilauncher.app.data.model.AppInfo
import com.omnilauncher.app.data.prefs.LauncherSettings
import com.omnilauncher.app.themeengine.IconShapeMask
import com.omnilauncher.app.themeengine.LocalOmniTheme
import com.omnilauncher.app.themeengine.resolveIconShapeMask
import com.omnilauncher.app.ui.design.LocalOmniTokens
import com.omnilauncher.app.ui.design.OmniMotion

@Composable
fun AppIconTile(
    app: AppInfo,
    settings: LauncherSettings,
    iconCache: IconCache,
    modifier: Modifier = Modifier,
    baseIconSize: Dp = 54.dp,
    showLabel: Boolean? = null,
    onTap: (AppInfo) -> Unit,
    onLongPress: (AppInfo) -> Unit,
    onSwipeUp: (AppInfo) -> Unit = {}
) {
    val theme = LocalOmniTheme.current
    val tokens = LocalOmniTokens.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    val shape = remember(app.shapeOverride, settings.iconShape, settings.iconCornerRadiusDp, theme.config.icons.shapeMask) {
        resolveIconShape(app.shapeOverride ?: settings.iconShape, settings.iconCornerRadiusDp.toFloat(), theme.config.icons.shapeMask)
    }
    val scale = (settings.iconSizeScale * (app.scaleOverride ?: 1f)).coerceIn(0.65f, 1.35f)
    val iconSize = baseIconSize * scale
    val shouldShowLabel = showLabel ?: (!settings.hideIconLabels && theme.config.icons.showLabels)

    val isOriginalOrBorderless = settings.activeIconPackId == BuiltInIconPack.STOCK_ADAPTIVE.id ||
        settings.activeIconPackId == BuiltInIconPack.STEALTH_MINIMAL.id ||
        BuiltInIconPack.fromId(settings.activeIconPackId) == null

    val grayscale = settings.monochromeIcons ||
        theme.config.icons.tintMode.equals("MONOCHROME_LINE", ignoreCase = true) ||
        (settings.focusModeEnabled && app.isDistracting)

    val colorFilter = remember(grayscale, tokens.colors.accent) {
        if (grayscale) {
            val a = tokens.colors.accent
            val r = a.red
            val g = a.green
            val b = a.blue
            // Tonal monochrome tint: maps luminance to the active adaptive accent color
            val tintMatrix = ColorMatrix(
                floatArrayOf(
                    0.299f * r, 0.587f * r, 0.114f * r, 0f, r * 28f,
                    0.299f * g, 0.587f * g, 0.114f * g, 0f, g * 28f,
                    0.299f * b, 0.587f * b, 0.114f * b, 0f, b * 28f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            ColorFilter.colorMatrix(tintMatrix)
        } else null
    }

    val accentInt = tokens.colors.accent.toArgb()
    val iconBitmap by produceState<ImageBitmap?>(
        null,
        app.appKey,
        app.customIconPath,
        app.iconPackPkg,
        app.iconPackDrawable,
        settings.activeIconPackId,
        settings.iconShape,
        settings.iconPaddingScale,
        accentInt
    ) {
        value = iconCache.getIcon(
            app = app,
            globalPackId = settings.activeIconPackId,
            globalShape = settings.iconShape,
            paddingScale = settings.iconPaddingScale,
            accentColorInt = accentInt
        )
    }

    val swipeThresholdPx = with(density) { 36.dp.toPx() }
    var dragY by remember { mutableFloatStateOf(0f) }
    var triggered by remember { mutableStateOf(false) }
    var isPressed by remember { mutableStateOf(false) }

    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && tokens.motion.allowPressScale) 0.89f else 1f,
        animationSpec = OmniMotion.bouncyTapSpring(),
        label = "iconPressScale"
    )
    val pressElevationAlpha by animateFloatAsState(
        targetValue = if (isPressed && tokens.motion.allowPressScale) 0.22f else 0f,
        animationSpec = tween(120),
        label = "iconPressGlow"
    )

    val showUnreadBadge = app.unreadCount > 0 && !(settings.focusModeEnabled && app.isDistracting)
    val labelShadow = remember(tokens.colors.directWallpaperShadow) {
        Shadow(
            color = tokens.colors.directWallpaperShadow,
            offset = Offset(0f, 1.5f),
            blurRadius = 6f
        )
    }

    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .alpha(if (settings.focusModeEnabled && app.isDistracting) 0.42f else 1f)
            .pointerInput(app.appKey) {
                detectTapGestures(
                    onPress = {
                        isPressed = true
                        tryAwaitRelease()
                        isPressed = false
                    },
                    onTap = { onTap(app) },
                    onLongPress = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongPress(app)
                    }
                )
            }
            .then(
                if (!app.swipeUpActionJson.isNullOrBlank()) {
                    Modifier.pointerInput(app.appKey, app.swipeUpActionJson) {
                        detectVerticalDragGestures(
                            onDragStart = { dragY = 0f; triggered = false },
                            onDragEnd = { dragY = 0f; triggered = false },
                            onDragCancel = { dragY = 0f; triggered = false },
                            onVerticalDrag = { _, dragAmount ->
                                dragY += dragAmount
                                if (!triggered && dragY < -swipeThresholdPx) {
                                    triggered = true
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSwipeUp(app)
                                }
                            }
                        )
                    }
                } else Modifier
            )
            .padding(vertical = 4.dp, horizontal = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(contentAlignment = Alignment.Center) {
            val rimBrush = remember(tokens.colors.isDark, isOriginalOrBorderless) {
                if (tokens.colors.isDark) {
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (isOriginalOrBorderless) 0.24f else 0.34f),
                            Color.White.copy(alpha = 0.06f),
                            Color.Black.copy(alpha = 0.22f)
                        )
                    )
                } else {
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.78f),
                            Color.Black.copy(alpha = 0.10f)
                        )
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(iconSize)
                    .shadow(
                        elevation = if (isPressed) 2.dp else if (isOriginalOrBorderless) 4.dp else 6.dp,
                        shape = shape,
                        ambientColor = Color.Black.copy(alpha = 0.28f),
                        spotColor = Color.Black.copy(alpha = 0.36f)
                    )
                    .clip(shape)
                    .background(
                        if (grayscale) tokens.colors.surfaceSolid.copy(alpha = 0.88f)
                        else tokens.colors.surfaceSolid.copy(alpha = 0.22f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                val bmp = iconBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = app.displayLabel,
                        contentScale = ContentScale.Fit,
                        filterQuality = FilterQuality.High,
                        colorFilter = colorFilter,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(if (grayscale) 6.dp else 0.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Apps,
                        contentDescription = app.displayLabel,
                        tint = tokens.colors.accent,
                        modifier = Modifier.size(iconSize * 0.56f)
                    )
                }

                // Specular top sheen + crisp hairline rim + subtle press glow
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = if (isOriginalOrBorderless) 0.08f else 0.13f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.06f)
                                )
                            )
                        )
                        .background(tokens.colors.accent.copy(alpha = pressElevationAlpha))
                        .border(
                            width = if (isOriginalOrBorderless) 0.65.dp else 0.9.dp,
                            brush = rimBrush,
                            shape = shape
                        )
                )
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = showUnreadBadge,
                enter = scaleIn(OmniMotion.bouncyTapSpring()) + fadeIn(tween(140)),
                exit = scaleOut(tween(120)) + fadeOut(tween(120)),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 3.dp, y = (-3).dp)
            ) {
                val badgeText = if (app.unreadCount > 99) "99+" else app.unreadCount.toString()
                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 18.dp, minHeight = 18.dp)
                        .shadow(2.dp, CircleShape)
                        .clip(CircleShape)
                        .background(tokens.colors.accent)
                        .border(1.2.dp, tokens.colors.surfaceSolid, CircleShape)
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = badgeText,
                        color = tokens.colors.onAccent,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        maxLines = 1
                    )
                }
            }
        }

        if (shouldShowLabel) {
            Spacer(Modifier.height(5.dp))
            Text(
                text = app.displayLabel,
                color = tokens.colors.directWallpaperText,
                style = TextStyle(
                    fontSize = (11.5f * tokens.typography.fontScale).sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.08.sp,
                    shadow = labelShadow
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

fun resolveIconShape(shapeName: String, cornerRadiusDp: Float, fallbackMask: String): Shape {
    val effective = if (shapeName.isBlank()) fallbackMask else shapeName
    return when (effective.uppercase()) {
        IconShapeMask.CIRCLE -> CircleShape
        IconShapeMask.ROUNDED_SQUARE -> RoundedCornerShape(cornerRadiusDp.coerceIn(4f, 28f).dp)
        else -> resolveIconShapeMask(effective)
    }
}
