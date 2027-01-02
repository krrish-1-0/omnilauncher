package com.omnilauncher.app.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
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
    isEditMode: Boolean = false,
    onToggleDockEdit: () -> Unit = {},
    onAddDockApp: () -> Unit = {},
    onReplaceDockApp: (AppInfo) -> Unit = {},
    onRemoveDockApp: (AppInfo) -> Unit = {},
    onMoveDockApp: (AppInfo, Int) -> Unit = { _, _ -> },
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
        dockCount = settings.dockIconCount.coerceAtLeast(5),
        isCompact = layoutPolicy.isCompact
    )
    val visibleDockApps = dockApps.take(effectiveDockCap)
    val canAddMore = visibleDockApps.size < effectiveDockCap
    val isTaskbar = dockStyle == "DESKTOP_TASKBAR" || dockStyle == "TASKBAR"

    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .pointerInput(swipeUpThresholdPx, isEditMode) {
                if (isEditMode) return@pointerInput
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
        // Direct Dock Edit Mode Banner
        AnimatedVisibility(visible = isEditMode) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .omniGlassSurface(shape = CircleShape, strong = true, borderWidth = 1.dp)
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        tint = tokens.colors.accent,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Edit Dock (${visibleDockApps.size}/$effectiveDockCap) · Tap icon to swap",
                        color = tokens.colors.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(tokens.colors.accent.copy(alpha = 0.28f))
                        .border(0.8.dp, tokens.colors.accent, CircleShape)
                        .clickable(onClick = onToggleDockEdit)
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text("Done", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        if (!isTaskbar && !isEditMode) {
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
                    icon = Icons.Rounded.Tune,
                    contentDescription = "Edit bottom dock apps",
                    onClick = onToggleDockEdit,
                    tint = tokens.colors.textSecondary,
                    tonal = false,
                    iconSize = 19.dp
                )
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
                            visibleDockApps.take(4).forEachIndexed { idx, app ->
                                EditableDockSlot(
                                    app = app,
                                    index = idx,
                                    total = visibleDockApps.take(4).size,
                                    settings = settings,
                                    iconCache = iconCache,
                                    baseIconSize = 44.dp,
                                    isEditMode = isEditMode,
                                    onTapApp = onTapApp,
                                    onLongPressApp = onLongPressApp,
                                    onSwipeUpApp = onSwipeUpApp,
                                    onReplace = { onReplaceDockApp(app) },
                                    onRemove = { onRemoveDockApp(app) },
                                    onMoveLeft = { onMoveDockApp(app, -1) },
                                    onMoveRight = { onMoveDockApp(app, 1) }
                                )
                            }
                            if (isEditMode && visibleDockApps.size < 4) {
                                AddDockSlotButton(size = 44.dp, onClick = onAddDockApp)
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
                        val slotSize = if (visibleDockApps.size >= 5) 44.dp else 48.dp
                        visibleDockApps.forEachIndexed { idx, app ->
                            EditableDockSlot(
                                app = app,
                                index = idx,
                                total = visibleDockApps.size,
                                settings = settings,
                                iconCache = iconCache,
                                baseIconSize = slotSize,
                                isEditMode = isEditMode,
                                onTapApp = onTapApp,
                                onLongPressApp = onLongPressApp,
                                onSwipeUpApp = onSwipeUpApp,
                                onReplace = { onReplaceDockApp(app) },
                                onRemove = { onRemoveDockApp(app) },
                                onMoveLeft = { onMoveDockApp(app, -1) },
                                onMoveRight = { onMoveDockApp(app, 1) }
                            )
                        }
                        if (isEditMode && canAddMore) {
                            AddDockSlotButton(size = slotSize, onClick = onAddDockApp)
                        }
                    }
                }
                else -> {
                    val isAccentFramed = activeStyle == "FLOATING_NEON"
                    val shape = if (isAccentFramed) RoundedCornerShape(26.dp) else RoundedCornerShape(30.dp)
                    val slotSize = if (visibleDockApps.size >= 5) 45.dp else 50.dp
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .omniGlassSurface(
                                shape = shape,
                                strong = true,
                                borderWidth = 1.dp,
                                accentBorder = isAccentFramed || isEditMode
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        visibleDockApps.forEachIndexed { idx, app ->
                            EditableDockSlot(
                                app = app,
                                index = idx,
                                total = visibleDockApps.size,
                                settings = settings,
                                iconCache = iconCache,
                                baseIconSize = slotSize,
                                isEditMode = isEditMode,
                                onTapApp = onTapApp,
                                onLongPressApp = onLongPressApp,
                                onSwipeUpApp = onSwipeUpApp,
                                onReplace = { onReplaceDockApp(app) },
                                onRemove = { onRemoveDockApp(app) },
                                onMoveLeft = { onMoveDockApp(app, -1) },
                                onMoveRight = { onMoveDockApp(app, 1) }
                            )
                        }
                        if (isEditMode && canAddMore) {
                            AddDockSlotButton(size = slotSize, onClick = onAddDockApp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditableDockSlot(
    app: AppInfo,
    index: Int,
    total: Int,
    settings: LauncherSettings,
    iconCache: IconCache,
    baseIconSize: Dp,
    isEditMode: Boolean,
    onTapApp: (AppInfo) -> Unit,
    onLongPressApp: (AppInfo) -> Unit,
    onSwipeUpApp: (AppInfo) -> Unit,
    onReplace: () -> Unit,
    onRemove: () -> Unit,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            AppIconTile(
                app = app,
                settings = settings,
                iconCache = iconCache,
                baseIconSize = baseIconSize,
                showLabel = false,
                onTap = { if (isEditMode) onReplace() else onTapApp(it) },
                onLongPress = { onLongPressApp(it) },
                onSwipeUp = { if (!isEditMode) onSwipeUpApp(it) }
            )
            if (isEditMode) {
                Box(
                    modifier = Modifier
                        .offset(x = 4.dp, y = (-4).dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFEF4444))
                        .border(1.2.dp, Color.White, CircleShape)
                        .clickable(onClick = onRemove),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = "Remove ${app.displayLabel} from dock",
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }

        if (isEditMode && total > 1) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (index > 0) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.20f))
                            .clickable(onClick = onMoveLeft),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronLeft,
                            contentDescription = "Move left",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                if (index < total - 1) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.20f))
                            .clickable(onClick = onMoveRight),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Move right",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AddDockSlotButton(
    size: Dp,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.14f))
            .border(1.4.dp, Color.White.copy(alpha = 0.60f), RoundedCornerShape(16.dp))
            .omniPressScale(0.92f, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Add,
            contentDescription = "Add app to dock",
            tint = Color.White,
            modifier = Modifier.size(24.dp)
        )
    }
}
