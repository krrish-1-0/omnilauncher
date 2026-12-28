package com.omnilauncher.app.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnilauncher.app.core.launcher.IconCache
import com.omnilauncher.app.core.layout.HomeGridPolicy
import com.omnilauncher.app.data.model.AppInfo
import com.omnilauncher.app.data.prefs.LauncherSettings
import com.omnilauncher.app.themeengine.LocalOmniTheme
import com.omnilauncher.app.ui.design.LocalOmniLayoutPolicy
import com.omnilauncher.app.ui.design.LocalOmniTokens
import com.omnilauncher.app.ui.design.components.OmniIconButton
import com.omnilauncher.app.ui.design.omniGlassSurface
import com.omnilauncher.app.ui.design.omniPressScale
import kotlin.math.abs

@Composable
fun AdaptiveDock(
    dockApps: List<AppInfo>,
    settings: LauncherSettings,
    iconCache: IconCache,
    batteryPercent: Int,
    onOpenDrawer: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenQuickControls: () -> Unit = {},
    onTapApp: (AppInfo) -> Unit,
    onLongPressApp: (AppInfo) -> Unit,
    onSwipeUpApp: (AppInfo) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalOmniTokens.current
    val layoutPolicy = LocalOmniLayoutPolicy.current
    val theme = LocalOmniTheme.current
    val density = LocalDensity.current
    val currentOnOpenDrawer by rememberUpdatedState(onOpenDrawer)
    val swipeUpThresholdPx = remember(density) { with(density) { 42.dp.toPx() } }

    val dockStyle = if (settings.dockStyleOverride.isNotBlank() && settings.dockStyleOverride != "THEME_DEFAULT") {
        settings.dockStyleOverride.uppercase()
    } else {
        theme.config.dockStyle.uppercase()
    }

    val effectiveDockCap = HomeGridPolicy.clampDockSlots(
        dockCount = settings.dockIconCount,
        isCompact = layoutPolicy.isCompact
    )
    val visibleDockApps = dockApps.take(effectiveDockCap)
    val isTaskbar = dockStyle == "DESKTOP_TASKBAR" || dockStyle == "TASKBAR"

    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .pointerInput(swipeUpThresholdPx) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
                    val startPos = down.position
                    var maxPointers = 1
                    var totalDx = 0f
                    var totalDy = 0f

                    do {
                        val event = awaitPointerEvent(PointerEventPass.Final)
                        val pressed = event.changes.count { it.pressed }
                        if (pressed > maxPointers) maxPointers = pressed
                        if (pressed == 1) {
                            val change = event.changes.first()
                            totalDx = change.position.x - startPos.x
                            totalDy = change.position.y - startPos.y
                        }
                    } while (event.changes.any { it.pressed })

                    if (maxPointers == 1 && totalDy < -swipeUpThresholdPx && abs(totalDy) > abs(totalDx) * 1.25f) {
                        currentOnOpenDrawer()
                    }
                }
            }
            .padding(horizontal = if (isTaskbar) 0.dp else layoutPolicy.horizontalMargin, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (!isTaskbar) {
            // Subtle tactile drawer handle pill hinting at swipe-up for App Drawer
            Box(
                modifier = Modifier
                    .width(38.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(tokens.colors.textSecondary.copy(alpha = 0.34f))
                    .clickable(role = Role.Button, onClick = onOpenDrawer)
            )
            // Zero-Scroll Tonal Dark Universal Search Capsule
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .omniGlassSurface(shape = CircleShape, strong = true, borderWidth = 1.dp)
                    .padding(start = 14.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = tokens.dimens.minTouchTarget)
                        .omniPressScale(0.98f, onClick = onOpenSearch)
                        .semantics { contentDescription = "Search apps, math, units, and actions" },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = tokens.colors.textSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Search apps, math, units…",
                        style = tokens.typography.bodyMedium.copy(letterSpacing = 0.15.sp),
                        color = tokens.colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OmniIconButton(
                    icon = Icons.Rounded.GridView,
                    contentDescription = "Open all apps drawer",
                    onClick = onOpenDrawer,
                    tint = tokens.colors.textSecondary,
                    tonal = false,
                    iconSize = 20.dp
                )
            }
        }

        AnimatedContent(
            targetState = dockStyle,
            transitionSpec = {
                fadeIn(tween(if (tokens.motion.reducedMotion) 80 else 200)) togetherWith
                    fadeOut(tween(if (tokens.motion.reducedMotion) 80 else 150))
            },
            label = "dockStyleTransition"
        ) { activeStyle ->
            when {
                activeStyle == "DESKTOP_TASKBAR" || activeStyle == "TASKBAR" -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 60.dp)
                            .omniGlassSurface(shape = RoundedCornerShape(0.dp), strong = true)
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            OmniIconButton(
                                icon = Icons.Rounded.GridView,
                                contentDescription = "Open app drawer",
                                onClick = onOpenDrawer,
                                tint = tokens.colors.accent,
                                tonal = true,
                                iconSize = 22.dp
                            )
                            OmniIconButton(
                                icon = Icons.Rounded.Search,
                                contentDescription = "Search",
                                onClick = onOpenSearch,
                                tint = tokens.colors.textPrimary,
                                tonal = true,
                                iconSize = 20.dp
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            visibleDockApps.take(4).forEach { app ->
                                AppIconTile(
                                    app = app,
                                    settings = settings,
                                    iconCache = iconCache,
                                    baseIconSize = 44.dp,
                                    showLabel = false,
                                    onTap = onTapApp,
                                    onLongPress = onLongPressApp,
                                    onSwipeUp = onSwipeUpApp
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .heightIn(min = tokens.dimens.minTouchTarget)
                                .clickable(role = Role.Button, onClick = onOpenQuickControls)
                                .semantics { contentDescription = "Open Quick Controls, battery $batteryPercent percent" }
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.Tune, contentDescription = null, tint = tokens.colors.textSecondary, modifier = Modifier.size(16.dp))
                            Text(
                                text = "$batteryPercent%",
                                style = tokens.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = tokens.colors.textPrimary
                            )
                        }
                    }
                }
                activeStyle == "MINIMAL_DOCK" -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        visibleDockApps.forEach { app ->
                            AppIconTile(
                                app = app,
                                settings = settings,
                                iconCache = iconCache,
                                baseIconSize = if (visibleDockApps.size > 5) 44.dp else 48.dp,
                                showLabel = false,
                                onTap = onTapApp,
                                onLongPress = onLongPressApp,
                                onSwipeUp = onSwipeUpApp
                            )
                        }
                    }
                }
                else -> {
                    val isAccentFramed = activeStyle == "FLOATING_NEON"
                    val shape = if (isAccentFramed) RoundedCornerShape(26.dp) else RoundedCornerShape(30.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .omniGlassSurface(
                                shape = shape,
                                strong = true,
                                borderWidth = 1.dp,
                                accentBorder = isAccentFramed
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        visibleDockApps.forEach { app ->
                            AppIconTile(
                                app = app,
                                settings = settings,
                                iconCache = iconCache,
                                baseIconSize = if (visibleDockApps.size > 5) 45.dp else 50.dp,
                                showLabel = false,
                                onTap = onTapApp,
                                onLongPress = onLongPressApp,
                                onSwipeUp = onSwipeUpApp
                            )
                        }
                    }
                }
            }
        }
    }
}
